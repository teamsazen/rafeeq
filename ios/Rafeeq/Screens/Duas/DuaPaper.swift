import RafeeqCore
import SwiftUI

/// What the bar over the paper says and asks of it.
@MainActor @Observable
final class DuaPaperHand {
    fileprivate(set) var title = ""
    fileprivate(set) var place = ""
    @ObservationIgnored fileprivate(set) var close: () -> Void = {}
}

struct DuaPaperTitle: View {
    let hand: DuaPaperHand

    var body: some View {
        VStack(spacing: 0) {
            Text(hand.title).homeFont(17, urdu: 20, .semibold, relativeTo: .headline).minimumScaleFactor(0.7)
            if !hand.place.isEmpty { Text(hand.place).homeFont(13, urdu: 14, relativeTo: .caption).monospacedDigit().opacity(0.7) }
        }
        .lineLimit(1)
        .foregroundStyle(.white)
        .contentTransition(.opacity)
        .animation(.easeOut(duration: 0.2), value: hand.title)
        .dynamicTypeSize(...DynamicTypeSize.large)
    }
}

/// The paper's pictures: its upper roll, the sheet between them and the lower roll, all as wide as
/// the screen; and the wood it lies on.
private struct PaperPictures {
    let top, sheet, foot, wood: UIImage
    static let wide: CGFloat = 1170

    static func read() async -> PaperPictures? {
        async let top = DuaHouse.picture("paper_top")
        async let sheet = DuaHouse.picture("paper_sheet")
        async let foot = DuaHouse.picture("paper_foot")
        async let wood = DuaHouse.picture("wood")
        guard let top = await top, let sheet = await sheet, let foot = await foot, let wood = await wood else { return nil }
        return PaperPictures(top: top, sheet: sheet, foot: foot, wood: wood)
    }
}

/// A dua on a paper that unrolls from its upper roll. The next one comes when this has been rolled
/// up; a swipe turns to it too. A long one is moved up and down between the hands.
struct DuaPaper: View {
    @State private var duas: [Dua]
    @State private var index: Int
    let hand: DuaPaperHand
    let onClose: () -> Void

    @State private var store = DuaStore.shared
    @State private var pictures: PaperPictures?
    @State private var laid = false
    @State private var open: CGFloat = 0
    @State private var busy = false
    @Environment(\.palette) private var p
    @Environment(\.appLanguage) private var language
    @Environment(\.accessibilityReduceMotion) private var still

    init(duas: [Dua], first: Dua, hand: DuaPaperHand, onClose: @escaping () -> Void) {
        _duas = State(initialValue: duas)
        _index = State(initialValue: duas.firstIndex(of: first) ?? 0)
        self.hand = hand
        self.onClose = onClose
    }

    private var urdu: Bool { language.rtl }
    private var dua: Dua { duas[index] }

    var body: some View {
        VStack(spacing: 0) {
            GeometryReader { geo in
                let wide = min(geo.size.width, 560), k = wide / PaperPictures.wide
                ScrollViewReader { proxy in
                    ScrollView {
                        DuaWords(dua: dua, urdu: urdu)
                            .id(dua.id)
                            .padding(.horizontal, k * 146)
                            .padding(.top, k * 236)
                            .padding(.bottom, k * 240)
                            .frame(width: wide)
                            .frame(minHeight: geo.size.height, alignment: .top)
                            .modifier(Unrolling(open: open, pictures: pictures, scale: k, seen: geo.size.height, dim: p.dark))
                            .frame(maxWidth: .infinity)
                            .id("paper")
                    }
                    .scrollIndicators(.hidden)
                    .plainScrollEdge()
                    .clipped()
                    // The next one is read from its beginning.
                    .onChange(of: index) { proxy.scrollTo("paper", anchor: .top) }
                }
                .simultaneousGesture(DragGesture(minimumDistance: 24).onEnded { drag in
                    let by = drag.translation.width
                    if abs(by) > 56, abs(by) > abs(drag.translation.height) * 1.6 { turn(by < 0 ? 1 : -1) }
                })
            }
            foot
        }
        .background {
            if let wood = pictures?.wood { Image(uiImage: wood).resizable().scaledToFill().ignoresSafeArea() } else { Color(hex: 0x1B2D29).ignoresSafeArea() }
        }
        .environment(\.colorScheme, .light)
        .opacity(laid ? 1 : 0)
        .task {
            hand.close = close
            tell()
            pictures = await PaperPictures.read()
            withAnimation(still ? nil : .easeOut(duration: 0.24)) { laid = true }
            try? await Task.sleep(for: .milliseconds(still ? 0 : 200))
            unroll()
        }
        .onChange(of: index) { tell() }
        .haptic(.impact(flexibility: .soft, intensity: 0.45), trigger: index)
    }

    private var foot: some View {
        let saved = store.saved.contains(dua.id), last = index == duas.count - 1
        return HStack(spacing: 10) {
            round(saved ? "duasUnsave" : "duasSave", saved ? "heart.fill" : "heart") { store.save(dua.id, !saved) }
                .haptic(.impact(flexibility: .rigid, intensity: 0.6), trigger: store.saved)
            round("share", "square.and.arrow.up") { ShareAyah.open(dua) }
            Button { last ? close() : turn(1) } label: {
                Text(tr(last ? "duasDone" : "duasNext")).homeFont(16, urdu: 19, .semibold, relativeTo: .body)
                    .frame(maxWidth: .infinity)
                    .frame(height: 50)
                    .background(Color(hex: 0x125E5C), in: .capsule)
                    .contentShape(.capsule)
            }
            .buttonStyle(HomePress())
        }
        .foregroundStyle(.white)
        .frame(maxWidth: 560)
        .padding(.horizontal, 14)
        .padding(.vertical, 10)
        .environment(\.colorScheme, .dark)
        .dynamicTypeSize(...DynamicTypeSize.xLarge)
    }

    private func round(_ label: String, _ symbol: String, _ action: @escaping () -> Void) -> some View {
        Button(action: action) {
            Image(systemName: symbol).font(.system(size: 20, weight: .medium)).contentTransition(.symbolEffect(.replace))
                .frame(width: 50, height: 50)
                .clearGlass(Circle())
                .contentShape(.circle)
        }
        .buttonStyle(HomePress(scale: 0.9))
        .accessibilityLabel(tr(label))
    }

    // MARK: - Rolling

    private func tell() {
        hand.title = dua.title(urdu: urdu)
        hand.place = duas.count > 1 ? tr("duasPlace", localNumber(index + 1), localNumber(duas.count)) : ""
    }

    private func unroll() { withAnimation(still ? nil : .timingCurve(0.3, 0.1, 0.12, 1, duration: 0.9)) { open = 1 } }

    private func turn(_ by: Int) {
        guard !busy, duas.indices.contains(index + by) else { return }
        busy = true
        withAnimation(still ? nil : .timingCurve(0.4, 0, 1, 1, duration: 0.34)) { open = 0 } completion: {
            index += by
            busy = false
            // The new words are laid out before they are shown.
            Task { @MainActor in unroll() }
        }
    }

    private func close() {
        guard !busy else { return }
        busy = true
        withAnimation(still ? nil : .timingCurve(0.4, 0, 1, 1, duration: 0.3)) { open = 0 } completion: {
            withAnimation(still ? nil : .easeOut(duration: 0.18)) { laid = false } completion: { onClose() }
        }
    }
}

private extension View {
    /// The bar has the wood behind it: no blur where the paper goes under.
    @ViewBuilder
    func plainScrollEdge() -> some View {
        if #available(iOS 26, macCatalyst 26, *) { scrollEdgeEffectHidden(true, for: .all) } else { self }
    }
}

/// The paper behind the words and the two rolls over them: [open] of it is unrolled.
private struct Unrolling: ViewModifier, Animatable {
    var open: CGFloat
    let pictures: PaperPictures?
    let scale: CGFloat
    let seen: CGFloat
    let dim: Bool
    @State private var tall: CGFloat = 0

    nonisolated var animatableData: CGFloat {
        get { open }
        set { open = newValue }
    }

    func body(content: Content) -> some View {
        if let pictures {
            let top = pictures.top.size.height * scale, foot = pictures.foot.size.height * scale
            // A long one unrolls as far as is seen, and is open to its end.
            let whole = open < 1 ? min(tall, seen + foot) : tall
            let end = top + (whole - top) * open
            content
                .background(alignment: .top) { sheet(pictures, top: top, foot: foot) }
                .onGeometryChange(for: CGFloat.self) { $0.size.height } action: { tall = $0 }
                .mask(alignment: .top) { Rectangle().frame(height: max(end - foot * 0.5, top * 0.5)) }
                .overlay(alignment: .top) { piece(pictures.top) }
                .overlay(alignment: .top) { piece(pictures.foot).offset(y: end - foot) }
        } else {
            content.hidden()
        }
    }

    /// As long as it is needed: every other piece upside down, so that they meet.
    private func sheet(_ pictures: PaperPictures, top: CGFloat, foot: CGFloat) -> some View {
        let each = pictures.sheet.size.height * scale - 1
        let count = max(1, Int(((tall - top * 0.5 - foot * 0.3) / each).rounded(.up)))
        return VStack(spacing: -1) {
            ForEach(0..<count, id: \.self) { i in piece(pictures.sheet).scaleEffect(y: i.isMultiple(of: 2) ? 1 : -1) }
        }
        .fixedSize()
        .offset(y: top * 0.5)
        .frame(height: tall, alignment: .top)
    }

    private func piece(_ image: UIImage) -> some View {
        Image(uiImage: image).resizable().interpolation(.high)
            .frame(width: image.size.width * scale, height: image.size.height * scale)
            .colorMultiply(dim ? Color(hex: 0xD9D4CB) : .white)
            .allowsHitTesting(false)
            .accessibilityHidden(true)
    }
}

/// What is on the paper.
private struct DuaWords: View {
    let dua: Dua
    let urdu: Bool
    @State private var store = DuaStore.shared

    private static let ink = Color(hex: 0x0A3F3B)
    private static let words = Color(hex: 0x2B3431)
    private static let faint = Color(hex: 0x6F6145)

    var body: some View {
        let z = store.size / 100, long = dua.arabic.count
        let arabic = (long < 90 ? 33 : long < 260 ? 29 : 26) * z
        VStack(spacing: 0) {
            // Each surah of several is on its own.
            VStack(spacing: 14) {
                ForEach(Array(dua.arabic.split(separator: "\n").enumerated()), id: \.offset) { _, text in
                    Text(verbatim: String(text)).font(AppFont.khatt(arabic)).lineSpacing(arabic * 0.15).foregroundStyle(Self.ink)
                }
            }
            .environment(\.layoutDirection, .rightToLeft)
            if dua.times > 1 { DuaTimes(times: dua.times).padding(.top, 12) }
            if !urdu {
                Text(verbatim: dua.transliteration).font(AppFont.sans(15 * z)).italic().lineSpacing(4).foregroundStyle(Self.faint).padding(.top, 14)
                    .environment(\.layoutDirection, .leftToRight)
            }
            if let meaning = dua.meaning(urdu: urdu) {
                Text(verbatim: meaning).font(urdu ? AppFont.urdu(22 * z) : AppFont.sans(17 * z)).lineSpacing(urdu ? 5 : 4).foregroundStyle(Self.words).padding(.top, 14)
            } else {
                Text(tr("duasNoUrdu")).font(AppFont.urdu(17 * z)).foregroundStyle(Self.faint).padding(.top, 14)
            }
            if !urdu, let hint = dua.hint { Text(verbatim: hint).homeFont(14, urdu: 16, relativeTo: .footnote).foregroundStyle(Self.faint).padding(.top, 12) }
            Text(verbatim: dua.reference(urdu: urdu)).homeFont(13, urdu: 16, .semibold, relativeTo: .footnote).foregroundStyle(Self.faint).padding(.top, 14)
            if let note = dua.note(urdu: urdu) { Text(verbatim: note).homeFont(13, urdu: 16, relativeTo: .footnote).foregroundStyle(Self.faint).padding(.top, 4) }
            if urdu, let source = dua.source { Text(tr(Self.credit(source))).homeFont(12, urdu: 14, relativeTo: .caption).foregroundStyle(Self.faint.opacity(0.85)).padding(.top, 4) }
        }
        .multilineTextAlignment(.center)
        .fixedSize(horizontal: false, vertical: true)
        .frame(maxWidth: .infinity)
        .dynamicTypeSize(...DynamicTypeSize.accessibility1)
    }

    private static func credit(_ source: DuaSource) -> String {
        switch source {
        case .islamhouse: "duasByIslamHouse"
        case .jalandhari: "duasByJalandhari"
        case .hadeethenc: "duasByHadeethEnc"
        }
    }
}

/// How many times it is said; each tap counts one.
private struct DuaTimes: View {
    let times: Int
    @State private var said = 0

    var body: some View {
        let done = said >= times, teal = Color(hex: 0x125E5C)
        Button { said = done ? 0 : said + 1 } label: {
            HStack(spacing: 7) {
                if done { Image(systemName: "checkmark").font(.system(size: 14, weight: .bold)) }
                Group {
                    if said == 0 { Text(tr("duasTimes", localNumber(times))) } else { Text(verbatim: "\(localNumber(said)) / \(localNumber(times))").contentTransition(.numericText(value: Double(said))) }
                }
                .homeFont(15, urdu: said == 0 ? 18 : 16, .semibold, relativeTo: .subheadline)
                .monospacedDigit()
            }
            .foregroundStyle(done ? .white : teal)
            .padding(.horizontal, 18)
            .frame(height: 44)
            .background(done ? teal : teal.opacity(0.1), in: .capsule)
            .contentShape(.capsule)
            .animation(.snappy(duration: 0.2), value: said)
        }
        .buttonStyle(HomePress(scale: 0.94))
        .haptic(trigger: said) { _, now in now == 0 ? .impact(flexibility: .soft, intensity: 0.5) : now == times ? .success : .impact(flexibility: .rigid, intensity: 0.55) }
        .accessibilityLabel(tr("duasCount"))
        .accessibilityValue(tr("duasPlace", localNumber(said), localNumber(times)))
    }
}

struct DuaSizeSheet: View {
    @State private var store = DuaStore.shared

    var body: some View {
        VStack(alignment: .leading, spacing: 18) {
            HStack {
                Text(tr("duasTextSize")).homeFont(20, urdu: 23, .bold, relativeTo: .title3).accessibilityAddTraits(.isHeader)
                Spacer()
                Text(verbatim: "\(localNumber(Int(store.size)))%").homeFont(16, urdu: 16, relativeTo: .body).monospacedDigit().foregroundStyle(.secondary)
            }
            Slider(value: $store.size, in: DuaStore.sizes, step: 10) { Text(tr("duasTextSize")) }
        }
        .padding(.horizontal, 20)
        .padding(.top, 28)
        .frame(maxHeight: .infinity, alignment: .top)
        .presentationDetents([.height(150)])
        .presentationDragIndicator(.visible)
        .haptic(.selection, trigger: store.size)
        .followsAppSettings()
    }
}
