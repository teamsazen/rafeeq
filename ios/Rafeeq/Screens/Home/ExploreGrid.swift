import RafeeqCore
import SwiftUI

/// Explore: what the app holds, in rows of two and three cards. Hold a card and drag it onto
/// another, and the two change places; every place keeps its size.
struct ExploreGrid: View {
    let date: LocalDate
    @Environment(Navigator.self) private var nav
    @Environment(\.layoutDirection) private var direction
    @Environment(\.accessibilityReduceMotion) private var still
    @ScaledMetric(relativeTo: .callout) private var scale: CGFloat = 1
    @State private var shown = false
    @State private var held: Held?
    /// The card held last stays over the others while it settles into its place.
    @State private var top: String?
    @State private var released = Date.distantPast

    /// The card under the finger: the order before it was lifted, where it came from, the place it
    /// is over now, and its middle.
    private struct Held {
        let id: String
        let before: [String]
        let from: Int
        var over: Int
        let grab: CGSize
        var middle: CGPoint

        var order: [String] {
            var order = before
            order.swapAt(from, over)
            return order
        }
    }

    var body: some View {
        let ids = exploreCatalog().map(\.id)
        let order = held?.order ?? HomeLayout.shared.arranged(ids)
        let tall = max(1, min(scale, 1.4))
        GeometryReader { geo in
            let places = Self.places(geo.size.width, tall)
            ZStack(alignment: .topLeading) {
                ForEach(ids, id: \.self) { id in
                    let at = order.firstIndex(of: id) ?? 0
                    card(id, at: at, place: places[at])
                }
            }
            .background {
                HoldToDrag { state, point in
                    // From the leading side, as the places are.
                    let x = direction == .rightToLeft ? geo.size.width - point.x : point.x
                    drag(state, CGPoint(x: x, y: point.y), places, order)
                }
            }
        }
        .frame(height: Self.places(0, tall).last?.maxY)
        // The pictures stand up one after another the first time Explore is reached.
        .onHomeScroll(share: 0.25) { if $0 { shown = true } }
        .haptic(.impact(weight: .medium), trigger: held?.id) { _, now in now != nil }
        .haptic(.selection, trigger: held?.over) { old, now in old != nil && now != nil }
    }

    private func card(_ id: String, at: Int, place: CGRect) -> some View {
        let lifted = held?.id == id
        let move: Animation = still ? .smooth(duration: 0.2) : .spring(response: 0.38, dampingFraction: 0.8)
        return ExploreCard(id: id, subtitle: subtitle(id), wide: Self.wide(at), held: lifted, shown: shown, delay: Double(at) * 0.05) { open(id) }
            .frame(width: place.width, height: place.height)
            .scaleEffect(lifted ? 1.05 : 1)
            .shadow(color: .black.opacity(lifted ? 0.22 : 0), radius: 18, y: 10)
            .animation(move, value: Spot(at: at, lifted: lifted))
            // Under the finger it moves with it; let go, it glides to its place as the others do.
            .position(lifted ? held?.middle ?? .zero : CGPoint(x: place.midX, y: place.midY))
            .animation(lifted ? nil : move, value: Spot(at: at, lifted: lifted))
            .zIndex(top == id ? 1 : 0)
            .accessibilitySortPriority(Double(-at))
    }

    private struct Spot: Equatable {
        let at: Int
        let lifted: Bool
    }

    private func drag(_ state: UIGestureRecognizer.State, _ point: CGPoint, _ places: [CGRect], _ order: [String]) {
        let under = places.firstIndex { $0.contains(point) }
        switch state {
        case .began:
            guard let under else { return }
            let place = places[under]
            top = order[under]
            held = Held(id: order[under], before: order, from: under, over: under,
                        grab: CGSize(width: place.midX - point.x, height: place.midY - point.y), middle: CGPoint(x: place.midX, y: place.midY))
        case .changed:
            guard let held else { return }
            let over = under ?? held.over
            if over != held.over { self.held?.over = over }
            // It stays within Explore, even if the finger does not.
            let half = CGSize(width: places[over].width / 2, height: places[over].height / 2)
            let width = places.map(\.maxX).max() ?? 0, height = places.map(\.maxY).max() ?? 0
            self.held?.middle = CGPoint(x: min(max(point.x + held.grab.width, half.width), width - half.width),
                                        y: min(max(point.y + held.grab.height, half.height), height - half.height))
        default:
            guard let held else { return }
            HomeLayout.shared.arrange(held.order)
            self.held = nil
            released = Date()
        }
    }

    /// Where the eleven cards go, from the leading top corner: two, three, three and three in a row.
    static func places(_ width: CGFloat, _ tall: CGFloat) -> [CGRect] {
        var y: CGFloat = 0
        return [(2, 136), (3, 160), (3, 160), (3, 160)].flatMap { (count: Int, height: CGFloat) in
            let each = max(0, (width - HomeStyle.gap * CGFloat(count - 1)) / CGFloat(count))
            defer { y += height * tall + HomeStyle.gap }
            return (0..<count).map { CGRect(x: CGFloat($0) * (each + HomeStyle.gap), y: y, width: each, height: height * tall) }
        }
    }

    /// The places in the rows of two; the others are narrow.
    private static func wide(_ at: Int) -> Bool { at < 2 }

    private func subtitle(_ id: String) -> String {
        switch id {
        case "quran": tr("exploreSurahs", localNumber(114))
        case "sixteenLineQuran": tr("explorePageByPage")
        case "dailyPrayerLabel": tr("exploreStepByStep")
        case "homeCalendar": RafeeqCore.Settings.shared.hijriCorrection.hijri(date).map { "\(localNumber($0.day)) \(hijriMonth($0.month))" } ?? ""
        case "homeAllahsNames": tr("exploreNames", localNumber(99))
        case "prayerTimes": tr("exploreFajrToIsha")
        case "ramadan": tr("exploreSuhoorAndIftar")
        case "tasbih": tr("exploreCountDhikr")
        case "prayerTracker": tr("prayerOfFiveToday", localNumber(PrayerTrackerStore.shared.log.count(on: PrayerTrackerStore.shared.today)))
        case "fastTracker": fasting
        default: tr("exploreMakeAndShare")
        }
    }

    private var fasting: String {
        let store = FastStore.shared
        guard let month = RamadanMonth(RamadanMonth.coming(date)) else { return "" }
        if month.contains(date) { return tr("fastKeptOf", localNumber(store.kept(month).kept), localNumber(store.kept(month).of)) }
        return trCount("fastInDays", month.first.epochDay - date.epochDay)
    }

    private func open(_ id: String) {
        // Letting a card go is not a tap on it.
        guard held == nil, Date().timeIntervalSince(released) > 0.3 else { return }
        if let route = exploreRoute(id) { nav.open(route) } else { nav.tab = .quran }
    }
}

/// An Explore card: its name and a line on it, over a white that fades down into the card's own
/// light colour, with its picture standing at the end. Under a finger the colour rises, the card
/// gives and the picture leans out of it.
struct ExploreCard: View {
    let id: String
    let subtitle: String
    let wide: Bool
    let held: Bool
    let shown: Bool
    let delay: Double
    let action: () -> Void

    var body: some View {
        Button(action: action) {
            VStack(alignment: .leading, spacing: 2) {
                Text(tr(exploreTitleKey(id)))
                    .homeFont(16, urdu: 18, .semibold, relativeTo: .callout)
                    .foregroundStyle(Color.primary)
                    .lineLimit(1)
                Text(subtitle)
                    .homeFont(14, urdu: 14.5, relativeTo: .subheadline)
                    .foregroundStyle(Color.secondary)
                    .lineLimit(1)
            }
            .minimumScaleFactor(0.8)
            .multilineTextAlignment(.leading)
            .padding(.leading, wide ? 16 : 14)
            .padding(.trailing, 8)
            .padding(.top, 14)
            .frame(maxWidth: .infinity, maxHeight: .infinity, alignment: .topLeading)
        }
        .buttonStyle(ExplorePress(art: ExploreArt.of(id), held: held, shown: shown, delay: delay))
    }
}

/// An Explore card's picture and colour, and where the picture stands from the card's bottom
/// trailing corner (below zero: past the edge, where the card crops it).
struct ExploreArt {
    let image: ImageResource?
    let trailing: CGFloat
    /// The same in Urdu, where the picture stands at the left, as it is not alike on both sides.
    let mirrored: CGFloat
    let bottom: CGFloat
    let light: UInt32
    let deep: UInt32

    static func of(_ id: String) -> ExploreArt {
        switch id {
        case "quran": ExploreArt(image: .exploreQuran, trailing: -24, mirrored: -29, bottom: -20, light: 0xFFEFC9, deep: 0xC8952B)
        case "sixteenLineQuran": ExploreArt(image: .exploreMushaf, trailing: -14, mirrored: -32, bottom: -30, light: 0xDCEBFA, deep: 0x2766A8)
        case "dailyPrayerLabel": ExploreArt(image: .exploreRug, trailing: -10, mirrored: -10, bottom: -26, light: 0xF9DEDB, deep: 0xB5433C)
        case "homeCalendar": ExploreArt(image: .exploreCalendar, trailing: -8, mirrored: -10, bottom: -24, light: 0xE6E3FA, deep: 0x5A4BC0)
        // The name of Allah, from the app's own icons.
        case "homeAllahsNames": ExploreArt(image: nil, trailing: 8, mirrored: 8, bottom: 8, light: 0xD9F0E4, deep: 0x1D7A5A)
        case "prayerTimes": ExploreArt(image: .exploreMosque, trailing: -16, mirrored: -50, bottom: -16, light: 0xFDE3CC, deep: 0xE0823A)
        case "ramadan": ExploreArt(image: .exploreLantern, trailing: -10, mirrored: -10, bottom: -22, light: 0xF6DDEC, deep: 0x8A3F7C)
        case "tasbih": ExploreArt(image: .exploreTasbih, trailing: 6, mirrored: 6, bottom: -20, light: 0xE8EBCF, deep: 0x6E7A24)
        case "prayerTracker": ExploreArt(image: .exploreSlabs, trailing: -14, mirrored: -14, bottom: -14, light: 0xD5EBE4, deep: 0x0E6656)
        case "fastTracker": ExploreArt(image: .exploreLanterns, trailing: -2, mirrored: -2, bottom: -4, light: 0xDCE4F8, deep: 0x24407F)
        default: ExploreArt(image: .explorePicture, trailing: -12, mirrored: -23, bottom: -26, light: 0xD8EFF3, deep: 0x1D7F93)
        }
    }

    /// The card's colour at its foot: its light one, or in the dark a deep shade of it.
    func tint(dark: Bool) -> Color {
        dark ? Color(hex: deep).mix(.black, 0.45) : Color(hex: light)
    }
}

private struct ExplorePress: ButtonStyle {
    let art: ExploreArt
    let held: Bool
    let shown: Bool
    let delay: Double

    func makeBody(configuration: Configuration) -> some View {
        Pressed(art: art, shown: shown, delay: delay, pressed: configuration.isPressed && !held, label: configuration.label)
    }

    private struct Pressed<Label: View>: View {
        let art: ExploreArt
        let shown: Bool
        let delay: Double
        let pressed: Bool
        let label: Label
        /// Held a moment after a quick tap, so every tap is seen.
        @State private var down = false
        @State private var since = Date.distantPast
        @Environment(\.palette) private var p
        @Environment(\.layoutDirection) private var direction
        @Environment(\.accessibilityReduceMotion) private var still

        var body: some View {
            let tint = art.tint(dark: p.dark)
            let standing = shown || still
            let rtl = direction == .rightToLeft
            label
                .background(alignment: .bottomTrailing) {
                    picture
                        .scaleEffect(down && !still ? 1.12 : 1, anchor: .bottom)
                        .rotationEffect(.degrees(down && !still ? (rtl ? 5 : -5) : 0), anchor: .bottom)
                        .scaleEffect(standing ? 1 : 0.7, anchor: .bottom)
                        .offset(x: -(rtl ? art.mirrored : art.trailing), y: -art.bottom + (standing ? 0 : 36))
                        .opacity(standing ? 1 : 0)
                        .animation(still ? nil : .spring(response: 0.55, dampingFraction: 0.62).delay(delay), value: standing)
                }
                .background {
                    ZStack {
                        HomeStyle.card
                        LinearGradient(stops: [.init(color: tint.opacity(0), location: 0.3), .init(color: tint, location: 1)], startPoint: .top, endPoint: .bottom)
                        // The colour rises under the finger.
                        LinearGradient(colors: [tint.opacity(0.55), tint], startPoint: .top, endPoint: .bottom)
                            .opacity(down ? 1 : 0)
                    }
                }
                .clipShape(.rect(cornerRadius: HomeStyle.corner, style: .continuous))
                .contentShape(.rect(cornerRadius: HomeStyle.corner, style: .continuous))
                .scaleEffect(down && !still ? 0.95 : 1)
                .animation(down ? .spring(response: 0.22, dampingFraction: 0.75) : .spring(response: 0.42, dampingFraction: 0.52), value: down)
                .haptic(.impact(weight: .light, intensity: 0.7), trigger: down) { _, now in now }
                .onChange(of: pressed) { _, now in
                    if now {
                        since = Date()
                        down = true
                    } else {
                        let rest = max(0, 0.13 - Date().timeIntervalSince(since))
                        Task {
                            try? await Task.sleep(for: .seconds(rest))
                            down = false
                        }
                    }
                }
        }

        @ViewBuilder private var picture: some View {
            if let image = art.image {
                Image(image).accessibilityHidden(true)
            } else {
                Icon(.allahSolid, Color(hex: art.deep), 72).accessibilityHidden(true)
            }
        }
    }
}
