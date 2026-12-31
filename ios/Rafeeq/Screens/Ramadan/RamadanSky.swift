import SwiftUI

/// Ramadan's dusk behind the top of its page, laid under the day's card from the card's own top:
/// stars, a mosque standing where the card begins, and two lanterns that swing a little as the
/// page opens. The same on Android.
struct RamadanSky: View {
    let width: CGFloat
    /// From the screen's top to the card's.
    let above: CGFloat
    @State private var swing = 7.0
    @Environment(\.accessibilityReduceMotion) private var still

    /// More sky over the screen's top, for when the page is pulled down.
    private static let more: CGFloat = 500
    /// How far under the card's top the mosque stands, and the sky ends.
    private static let stand: CGFloat = 61, foot: CGFloat = 107
    private static let ground = Color(hex: 0x1C0F3C)

    var body: some View {
        let height = Self.more + above + Self.foot
        Canvas { c, size in draw(c, size) }
            .overlay(alignment: .topTrailing) { lantern(38, above - 182, 0.95, 1) }
            .overlay(alignment: .topTrailing) { lantern(76, above - 232, 0.62, -0.7) }
            .frame(width: width, height: height)
            .offset(y: Self.foot - height)
            // Under the card's middle, however wide the screen: its place is the card's.
            .frame(width: 1, height: 1, alignment: .top)
            .allowsHitTesting(false)
            .accessibilityHidden(true)
            .onAppear { withAnimation(still ? nil : .spring(response: 1.9, dampingFraction: 0.14)) { swing = 0 } }
    }

    private func draw(_ c: GraphicsContext, _ size: CGSize) {
        let from = Self.more, card = Self.more + above, stand = card + Self.stand, mid = size.width / 2
        c.fill(Path(CGRect(origin: .zero, size: size)), with: .linearGradient(
            Gradient(colors: [Color(hex: 0x120B38), Color(hex: 0x3B1F6B), Color(hex: 0x8A3F7C), Color(hex: 0xE08A7A)]),
            startPoint: CGPoint(x: 0, y: from), endPoint: CGPoint(x: 0, y: size.height)))
        // None behind the name and the years.
        var sky = c
        sky.translateBy(x: 0, y: from)
        sky.stars(110, in: CGSize(width: size.width, height: above)) { (abs($0.x - mid) < 150 && $0.y > 78) || $0.y > above - 156 }
        func mosque(_ x: CGFloat, _ scale: CGFloat, _ alpha: Double) {
            var c = c
            c.translateBy(x: x, y: stand)
            c.scaleBy(x: scale, y: scale)
            c.fill(FilmArt.mosque, with: .color(Self.ground.opacity(alpha)))
        }
        mosque(mid - 156, 1.05, 0.35)
        mosque(mid + 166, 1.1, 0.35)
        mosque(mid, 1.32, 1)
        c.fill(Path(CGRect(x: 0, y: stand - 1, width: size.width, height: size.height - stand + 1)), with: .color(Self.ground))
    }

    /// A lantern [y] under the screen's top and [x] from the end, turning about where its rope leaves the screen.
    private func lantern(_ x: CGFloat, _ y: CGFloat, _ scale: CGFloat, _ turn: Double) -> some View {
        let wide: CGFloat = 90, tall = max(Self.more + y + 45, 1)
        return Canvas { c, _ in c.lantern(CGPoint(x: wide / 2, y: Self.more + y), scale) }
            .frame(width: wide, height: tall)
            .rotationEffect(.degrees(swing * turn), anchor: UnitPoint(x: 0.5, y: Self.more / tall))
            .offset(x: wide / 2 - x)
    }
}
