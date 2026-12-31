import SwiftUI

/// Ramadan's dusk behind the top of its page, laid under the day's card from the card's own top:
/// stars, a mosque standing where the card begins, and two lanterns. They come in and move with
/// the page's [motion], the farther the slower. The same on Android.
struct RamadanSky: View {
    let width: CGFloat
    /// From the screen's top to the card's.
    let above: CGFloat
    let motion: RamadanMotion

    /// More sky over the screen's top, for when the page is pulled down.
    fileprivate static let more: CGFloat = 500
    /// How far under the card's top the mosque stands, and the sky ends.
    fileprivate static let stand: CGFloat = 61, foot: CGFloat = 107
    fileprivate static let ground = Color(hex: 0x1C0F3C)

    var body: some View {
        let height = Self.more + above + Self.foot
        ZStack(alignment: .bottom) {
            LinearGradient(colors: [Color(hex: 0x120B38), Color(hex: 0x3B1F6B), Color(hex: 0x8A3F7C), Color(hex: 0xE08A7A)],
                           startPoint: UnitPoint(x: 0.5, y: Self.more / height), endPoint: .bottom)
            Stars(above: above)
                .opacity(motion.open ? 1 : 0)
                .animation(come(0, 0.8), value: motion.open)
                .modifier(Behind(part: 0.5, motion: motion))
            Mosques(near: false).modifier(Rise(wait: 0.2, part: 0.24, motion: motion))
            Mosques(near: true).modifier(Rise(wait: 0.04, part: 0.1, motion: motion))
            Self.ground.frame(height: Self.foot - Self.stand + 1)
        }
        .overlay(alignment: .topTrailing) { hang(38, above - 182, 0.95, 1, wait: 0.3) }
        .overlay(alignment: .topTrailing) { hang(76, above - 232, 0.62, -0.7, wait: 0.5) }
        .frame(width: width, height: height)
        .clipped()
        .offset(y: Self.foot - height)
        // Under the card's middle, however wide the screen: its place is the card's.
        .frame(width: 1, height: 1, alignment: .top)
        .allowsHitTesting(false)
        .accessibilityHidden(true)
    }

    private func come(_ wait: Double, _ long: Double) -> Animation? { motion.still ? nil : .smooth(duration: long).delay(wait) }

    /// A lantern [y] under the screen's top and [x] from the end, let down as the page opens and
    /// turning about where its rope leaves the screen.
    private func hang(_ x: CGFloat, _ y: CGFloat, _ scale: CGFloat, _ turn: Double, wait: Double) -> some View {
        let tall = max(Self.more + y + 45, 1)
        return Lantern(y: Self.more + y, scale: scale)
            .frame(width: Lantern.wide, height: tall)
            .offset(y: motion.open ? 0 : -y - 60)
            .animation(come(wait, 0.9), value: motion.open)
            .modifier(Behind(part: 0.3, motion: motion))
            .rotationEffect(.degrees(motion.swing * turn), anchor: UnitPoint(x: 0.5, y: Self.more / tall))
            .offset(x: Lantern.wide / 2 - x)
    }

    /// Up from under the ground as the page opens.
    private struct Rise: ViewModifier {
        let wait: Double, part: CGFloat
        let motion: RamadanMotion

        func body(content: Content) -> some View {
            content
                .offset(y: motion.open ? 0 : 120)
                .animation(motion.still ? nil : .smooth(duration: 0.9).delay(wait), value: motion.open)
                .modifier(Behind(part: part, motion: motion))
        }
    }
}

private struct Stars: View {
    let above: CGFloat

    var body: some View {
        Canvas { c, size in
            let mid = size.width / 2
            c.translateBy(x: 0, y: RamadanSky.more)
            // None behind the name and the years.
            c.stars(110, in: CGSize(width: size.width, height: above)) { (abs($0.x - mid) < 150 && $0.y > 78) || $0.y > above - 156 }
        }
    }
}

/// The mosque before the sky, or the two faint ones behind it.
private struct Mosques: View {
    let near: Bool

    var body: some View {
        Canvas { c, size in
            let mid = size.width / 2, stand = size.height - RamadanSky.foot + RamadanSky.stand
            func mosque(_ x: CGFloat, _ scale: CGFloat, _ alpha: Double) {
                var c = c
                c.translateBy(x: x, y: stand)
                c.scaleBy(x: scale, y: scale)
                c.fill(FilmArt.mosque, with: .color(RamadanSky.ground.opacity(alpha)))
            }
            if near {
                mosque(mid, 1.32, 1)
            } else {
                mosque(mid - 156, 1.05, 0.35)
                mosque(mid + 166, 1.1, 0.35)
            }
        }
    }
}

private struct Lantern: View {
    let y: CGFloat, scale: CGFloat
    static let wide: CGFloat = 90

    var body: some View {
        Canvas { c, _ in c.lantern(CGPoint(x: Self.wide / 2, y: y), scale, glow: false) }
    }
}
