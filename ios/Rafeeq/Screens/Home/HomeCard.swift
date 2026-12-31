import SwiftUI

/// Home's measures: the cards' corners and the gaps between them.
enum HomeStyle {
    static let corner: CGFloat = 24
    static let gap: CGFloat = 8
    static let side: CGFloat = 10
    /// A single column, this wide at most on an iPad or a Mac.
    static let width: CGFloat = 820
    /// The night under the Ramadan and Eid countdown, and its gold and cream.
    static let night = Color(hex: 0x1B2350)
    static let gold = Color(hex: 0xF4CC7A)
    static let cream = Color(hex: 0xFFF3D6)
    static let track = Color(uiColor: .tertiarySystemFill)
    static let card = Color(uiColor: .secondarySystemGroupedBackground)
}

extension View {
    /// One of Home's cards: the colour of a list's rows, with round corners.
    func homeCard(_ corner: CGFloat = HomeStyle.corner) -> some View {
        background(HomeStyle.card)
            .clipShape(.rect(cornerRadius: corner, style: .continuous))
            .contentShape(.rect(cornerRadius: corner, style: .continuous))
    }

    /// Tells [action] as this comes into view while Home scrolls (at least [share] of it), and as
    /// it has gone out again.
    func onHomeScroll(share: CGFloat = 0.6, _ action: @escaping (Bool) -> Void) -> some View {
        onGeometryChange(for: Int.self) { geo in
            guard let window = geo.bounds(of: .scrollView), geo.size.height > 0 else { return 0 }
            let seen = min(window.maxY, geo.size.height) - max(window.minY, 0)
            return seen >= geo.size.height * share ? 2 : seen > 0 ? 1 : 0
        } action: { state in
            if state == 2 { action(true) } else if state == 0 { action(false) }
        }
    }
}

extension View {
    /// Home's text sizes: the system's font at [size], or in Urdu Jameel Noori at [urdu], its
    /// tall lines drawn in, so a card in Urdu stays as compact as in English.
    func homeFont(_ size: CGFloat, urdu: CGFloat, _ weight: Font.Weight = .regular, relativeTo style: Font.TextStyle) -> some View {
        modifier(HomeFont(size: size, urdu: urdu, weight: weight, style: style))
    }

    /// Rises into place as the app opens, each [step] a moment after the one above it.
    func homeRise(_ step: Int) -> some View { modifier(HomeRise(step: step)) }
}

private struct HomeFont: ViewModifier {
    let urdu: CGFloat
    let weight: Font.Weight
    @ScaledMetric private var size: CGFloat
    @ScaledMetric private var trim: CGFloat
    private let style: Font.TextStyle
    @Environment(\.appLanguage) private var language
    @Environment(\.textZoom) private var zoom

    init(size: CGFloat, urdu: CGFloat, weight: Font.Weight, style: Font.TextStyle) {
        _size = ScaledMetric(wrappedValue: size, relativeTo: style)
        _trim = ScaledMetric(wrappedValue: urdu * -0.2, relativeTo: style)
        self.urdu = urdu
        self.weight = weight
        self.style = style
    }

    func body(content: Content) -> some View {
        if language == .urdu {
            content.font(.custom("Jameel Noori Nastaleeq", size: urdu * zoom, relativeTo: style)).fontWeight(weight).padding(.vertical, trim * zoom)
        } else {
            content.font(.system(size: size * zoom, weight: weight))
        }
    }
}

private struct HomeRise: ViewModifier {
    let step: Int
    @Environment(\.accessibilityReduceMotion) private var still
    @State private var up = HomeIntro.shared.played

    func body(content: Content) -> some View {
        content
            .opacity(up || still ? 1 : 0)
            .offset(y: up || still ? 0 : 22)
            .animation(still ? nil : .spring(response: 0.6, dampingFraction: 0.82).delay(0.08 * Double(step)), value: up)
            .task {
                up = true
                try? await Task.sleep(for: .seconds(1))
                HomeIntro.shared.played = true
            }
    }
}

/// A section's title on Home.
struct HomeSectionTitle: View {
    let title: String
    var top: CGFloat = 28
    /// Where a tap leads, if anywhere; a chevron at the far end says so.
    var action: (() -> Void)?

    var body: some View {
        Group {
            if let action {
                Button(action: action) {
                    HStack(spacing: 8) {
                        text
                        Spacer(minLength: 0)
                        Image(systemName: "chevron.forward")
                            .font(.system(size: 14, weight: .semibold))
                            .foregroundStyle(Color(uiColor: .tertiaryLabel))
                    }
                    .contentShape(.rect)
                }
                .buttonStyle(HomePress(scale: 0.98))
            } else {
                text
            }
        }
            .frame(maxWidth: .infinity, alignment: .leading)
            .padding(.horizontal, 8)
            .padding(.top, top)
            .padding(.bottom, 12)
    }

    private var text: some View {
        Text(title)
            .settingsFont(.title2)
            .bold()
            .lineLimit(1)
            .foregroundStyle(Color.primary)
            .accessibilityAddTraits(.isHeader)
    }
}

/// A thin bar of how far along something is; it fills from the start the first time it shows.
struct HomeProgressBar: View {
    let value: Double
    var height: CGFloat = 6
    /// Its colours, when not the app's.
    var color: Color?
    var track = HomeStyle.track
    @Environment(\.palette) private var p
    @Environment(\.accessibilityReduceMotion) private var still
    @State private var filled = false

    var body: some View {
        Capsule()
            .fill(track)
            .overlay {
                GeometryReader { geo in
                    Capsule()
                        .fill(color ?? p.accent)
                        .frame(width: max(height, geo.size.width * (filled || still ? min(max(value, 0), 1) : 0)))
                }
            }
            .frame(height: height)
            .animation(still ? nil : .smooth(duration: 0.9), value: filled)
            .animation(still ? nil : .smooth(duration: 0.5), value: value)
            .onAppear { filled = true }
            .accessibilityHidden(true)
    }
}
