import RafeeqCore
import SwiftUI

/// The name of the day, large on a soft light. The first time it is seen in a day it is a cloud of
/// dust that gathers into the name, on its own or at once from under a finger; after that it fades
/// in. A tap sends a wave of dust through it and opens the name's page; held, or under a Mac's or
/// an iPad's pointer, the card leans with it, its light follows, and the name turns to dust there.
struct NameOfDayCard: View {
    let item: AsmaName
    let open: () -> Void
    @State private var motion: NameMotion
    @State private var dust: NameDust?
    @State private var width: CGFloat = 0
    @State private var taps = 0
    @State private var holds = 0
    /// When a hold began, and when it was let go.
    @State private var hold: (from: Date, to: Date?)?
    @Environment(\.palette) private var p
    @Environment(\.appLanguage) private var language
    @Environment(\.layoutDirection) private var direction

    init(item: AsmaName, date: LocalDate, open: @escaping () -> Void) {
        self.item = item
        self.open = open
        _motion = State(initialValue: NameMotion(still: UIAccessibility.isReduceMotionEnabled, first: !NameOfDay.shared.revealed(date)) { NameOfDay.shared.setRevealed(date) })
    }

    var body: some View {
        let ink = p.name.ink
        let name = NameOutline.of(item.name).fit(CGRect(x: (width - 264) / 2, y: NameMotion.middle - 64, width: 264, height: 128), largest: 118)
        ZStack {
            NameAurora(motion: motion, dark: p.dark)
            NameLight(motion: motion, name: name, ink: ink, shine: .white.opacity(p.dark ? 0.85 : 0.7))
            Canvas { context, _ in
                _ = motion.tick
                context.translateBy(x: motion.leanY.at * 1.1, y: -motion.leanX.at * 1.1)
                dust?.draw(context, motion, ink)
            }
        }
        // Points and pictures are counted from the left in every language.
        .environment(\.layoutDirection, .leftToRight)
        .frame(height: NameMotion.card)
        .contentShape(.rect)
        .onTapGesture(coordinateSpace: .local) { at in
            // A hold that is let go is not a tap.
            if let hold, (hold.to ?? .now).timeIntervalSince(hold.from) > 0.3, hold.to.map({ Date.now.timeIntervalSince($0) < 0.2 }) ?? true { return }
            motion.release()
            if !motion.openNow(at) { motion.wave(at) }
            taps += 1
            open()
        }
        .onContinuousHover(coordinateSpace: .local) { phase in
            guard hold == nil || hold?.to != nil else { return }
            switch phase {
            case .active(let at): if !motion.gathering { motion.hold(at) }
            case .ended: motion.release()
            }
        }
        .onDisappear { motion.release() }
        .background { HoldToDrag(after: 0.15, scrolls: false) { held($0, $1) } }
        .overlay { words(ink) }
        .accessibilityElement(children: .contain)
        .clipShape(.rect(cornerRadius: 28, style: .continuous))
        .modifier(NameLean(motion: motion))
        .onGeometryChange(for: CGFloat.self) { $0.size.width } action: {
            width = $0
            motion.width = $0
        }
        .onHomeScroll(share: 0.55) { motion.seen($0) }
        .task(id: "\(item.number)/\(width)") {
            guard width > 0 else { return }
            let width = width
            let made = await Task.detached { NameDust(name, width: width) }.value
            // A newer width may have asked for its own since.
            if !Task.isCancelled { dust = made }
        }
        .haptic(.impact(flexibility: .soft, intensity: 0.7), trigger: taps)
        .haptic(.impact(weight: .medium), trigger: holds)
    }

    private func words(_ ink: Color) -> some View {
        let urdu = language == .urdu
        let kept = RafeeqCore.Settings.shared.isAsmaFavourite(item.ref)
        let soft = p.dark ? Color.white : ink
        return VStack(spacing: 0) {
            HStack {
                Text(numberTitle(item.number))
                    .homeFont(15, urdu: 18, .semibold, relativeTo: .subheadline)
                    .foregroundStyle(ink)
                    .allowsHitTesting(false)
                Spacer()
                Button { RafeeqCore.Settings.shared.toggleAsmaFavourite(item.ref) } label: {
                    Image(systemName: kept ? "heart.fill" : "heart")
                        .font(.system(size: 18, weight: .medium))
                        .foregroundStyle(ink)
                        .symbolEffect(.bounce, value: kept)
                        .frame(width: 44, height: 44)
                        .contentShape(.rect)
                }
                .buttonStyle(HomePress(scale: 0.85))
                .accessibilityLabel(tr("asmaFavourite"))
                .accessibilityAddTraits(kept ? .isSelected : [])
                .haptic(trigger: kept) { _, now in now ? .impact(weight: .medium) : .selection }
            }
            .padding(.leading, 18)
            .padding(.trailing, 6)
            .padding(.top, 3)
            Spacer()
            HStack(alignment: .firstTextBaseline, spacing: 14) {
                Text(item.transliteration)
                    .font(.system(size: 21, weight: .bold))
                    .foregroundStyle(soft)
                    .layoutPriority(1)
                Text(item.meaning(urdu: urdu))
                    .homeFont(17, urdu: 20, relativeTo: .body)
                    .foregroundStyle(soft.opacity(0.8))
                    .minimumScaleFactor(0.6)
                    .frame(maxWidth: .infinity, alignment: .trailing)
            }
            .padding(.horizontal, 18)
            .padding(.bottom, 16)
            .modifier(NameWords(motion: motion))
            .accessibilityElement(children: .ignore)
            .accessibilityLabel("\(item.name), \(item.transliteration), \(item.meaning(urdu: urdu))")
            .accessibilityAddTraits(.isButton)
            .accessibilityAction { open() }
            .allowsHitTesting(false)
        }
        .lineLimit(1)
        .dynamicTypeSize(...DynamicTypeSize.xLarge)
    }

    private func held(_ state: UIGestureRecognizer.State, _ at: CGPoint) {
        switch state {
        case .began:
            // The heart in the corner has its own tap.
            let end = direction == .rightToLeft ? at.x : width - at.x
            guard end > 52 || at.y > 50, !motion.openNow(at) else { return }
            motion.hold(at)
            hold = (.now, nil)
            holds += 1
        case .changed: if motion.holding { motion.finger = CGPoint(x: min(max(at.x, 0), width), y: min(max(at.y, 0), NameMotion.card)) }
        default:
            motion.release()
            hold?.to = .now
        }
    }
}

/// The card leaning with the finger.
private struct NameLean: ViewModifier {
    let motion: NameMotion

    func body(content: Content) -> some View {
        _ = motion.tick
        return content
            .rotation3DEffect(.degrees(motion.leanX.at), axis: (1, 0, 0), perspective: 0.35)
            .rotation3DEffect(.degrees(motion.leanY.at), axis: (0, 1, 0), perspective: 0.35)
            .scaleEffect(motion.press.at)
    }
}

/// The words under the name, rising in after it.
private struct NameWords: ViewModifier {
    let motion: NameMotion

    func body(content: Content) -> some View {
        _ = motion.tick
        return content.opacity(motion.words).offset(y: (1 - motion.words) * 10)
    }
}

/// The name in ink, its light passing over it, open where the finger is.
private struct NameLight: View {
    let motion: NameMotion
    let name: Path
    let ink: Color
    let shine: Color

    var body: some View {
        _ = motion.tick
        return Canvas { context, size in
            // Read in here too, or the drawing would not follow it.
            _ = motion.tick
            context.fill(name, with: .color(ink))
            let sweep = motion.sweep
            if sweep > 0 && sweep < 1 {
                let x = -90 + sweep * (size.width + 90)
                context.fill(name, with: .linearGradient(Gradient(colors: [shine.opacity(0), shine, shine.opacity(0)]), startPoint: CGPoint(x: x, y: 0), endPoint: CGPoint(x: x + 90, y: 30)))
            }
            let r = motion.parted
            if r > 1 {
                context.blendMode = .destinationOut
                context.fill(Path(ellipseIn: CGRect(x: motion.finger.x - r, y: motion.finger.y - r, width: 2 * r, height: 2 * r)), with: .radialGradient(Gradient(stops: [.init(color: .black, location: 0.3), .init(color: .black.opacity(0), location: 1)]), center: motion.finger, startRadius: 0, endRadius: r))
            }
        }
        .blur(radius: (1 - motion.ink) * 5)
        .opacity(motion.ink)
        .scaleEffect(motion.grown)
        .offset(x: motion.leanY.at * 1.1, y: -motion.leanX.at * 1.1)
    }
}

/// The card's light: soft greens that drift a little, and a glow under a held finger.
private struct NameAurora: View {
    let motion: NameMotion
    let dark: Bool

    var body: some View {
        _ = motion.tick
        return Canvas { context, size in
            // Read in here too, or the drawing would not follow it.
            _ = motion.tick
            context.fill(Path(CGRect(origin: .zero, size: size)), with: .color(Color(hex: dark ? 0x161C1E : 0xCFECEE)))
            let lights: [(color: UInt32, x: CGFloat, y: CGFloat, w: CGFloat, h: CGFloat)] = dark
                ? [(0x0E3B37, 1, 0, 0.72, 0.9), (0x0E3B37, 0, 1, 0.62, 0.72)]
                : [(0xBFE9DF, 1, 0, 0.64, 0.8), (0xEDF4D6, 0, 1, 0.68, 0.76), (0xFFFFFF, 0, 0, 0.6, 0.78)]
            for (i, light) in lights.enumerated() {
                // An ellipse of colour round a point, both of them shares of the card.
                let seed = CGFloat(i)
                let at = CGPoint(
                    x: size.width * light.x + sin(motion.clock / 3.8 + seed * 1.7) * 22 + motion.leanY.at * 2.5,
                    y: size.height * light.y + cos(motion.clock / 4.6 + seed * 2.3) * 16 - motion.leanX.at * 2.5
                )
                let rx = size.width * light.w, color = Color(hex: light.color)
                var on = context
                on.translateBy(x: at.x, y: at.y)
                on.scaleBy(x: 1, y: size.height * light.h / rx)
                on.fill(Path(ellipseIn: CGRect(x: -rx, y: -rx, width: 2 * rx, height: 2 * rx)), with: .radialGradient(Gradient(colors: [color, color.opacity(0)]), center: .zero, startRadius: 0, endRadius: rx))
            }
            let held = min(max(motion.held.at, 0), 1)
            if held > 0.01 {
                let glow = Color.white.opacity((dark ? 0.13 : 0.6) * held)
                context.fill(Path(ellipseIn: CGRect(x: motion.finger.x - 150, y: motion.finger.y - 150, width: 300, height: 300)), with: .radialGradient(Gradient(colors: [glow, glow.opacity(0)]), center: motion.finger, startRadius: 0, endRadius: 150))
            }
        }
    }
}
