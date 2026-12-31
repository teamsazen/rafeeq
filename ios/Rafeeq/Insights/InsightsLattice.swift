import SwiftUI

/// Eight-pointed stars, seven in a row, touching one another as in a carved screen; [levels] are
/// their brightness from 0 to 3. A tap on one chooses it.
struct InsightsLattice: View {
    let levels: [Int]
    @Binding var chosen: Int
    @Environment(\.layoutDirection) private var direction

    /// The stars from no time to the most, on dark green.
    private static let tones = [Color(hex: 0x0F4540), Color(hex: 0x7A5E20), Color(hex: 0xC8952B), Color(hex: 0xFFDF8E)]

    var body: some View {
        let rtl = direction == .rightToLeft
        let rows = levels.count / 7
        Canvas { c, size in
            let side = size.width / 7
            func star(_ i: Int) -> Path {
                let mid = CGPoint(x: (CGFloat(rtl ? 6 - i % 7 : i % 7) + 0.5) * side, y: (CGFloat(i / 7) + 0.5) * side)
                var path = Path()
                path.addLines((0..<16).map { k in
                    let r = side / 2 * (k % 2 == 1 ? 0.77 : 1), a = CGFloat(k) * .pi / 8 - .pi / 2
                    return CGPoint(x: mid.x + r * cos(a), y: mid.y + r * sin(a))
                })
                path.closeSubpath()
                return path
            }
            for (i, level) in levels.enumerated() {
                c.fill(star(i), with: .color(Self.tones[level]))
                c.stroke(star(i), with: .color(Self.tones[2]), lineWidth: 0.8)
            }
            c.stroke(star(chosen), with: .color(.white), lineWidth: 2.2)
        }
        .aspectRatio(7 / CGFloat(rows), contentMode: .fit)
        .environment(\.layoutDirection, .leftToRight)
        .overlay {
            GeometryReader { geo in
                Color.clear
                    .contentShape(.rect)
                    .onTapGesture { at in
                        let side = geo.size.width / 7
                        let column = min(max(Int(at.x / side), 0), 6)
                        chosen = min(max(Int(at.y / side) * 7 + (rtl ? 6 - column : column), 0), levels.count - 1)
                    }
            }
            .environment(\.layoutDirection, .leftToRight)
        }
        .accessibilityElement()
        .accessibilityAdjustableAction { way in
            chosen = min(max(chosen + (way == .increment ? 1 : -1), 0), levels.count - 1)
        }
    }
}
