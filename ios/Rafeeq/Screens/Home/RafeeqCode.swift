import SwiftUI

/// The QR code of rafeeq.teamsazen.com, its three eyes as round as the cards and its squares
/// joined with round ends. From [progress] 0 to 1 it draws itself: the eyes are traced, then the
/// squares pop in from the top leading eye outward.
struct RafeeqCode: View, Animatable {
    var progress: Double

    nonisolated var animatableData: Double {
        get { progress }
        set { progress = newValue }
    }

    var ink = Self.dark

    static let dark = Color(hex: 0x0B3F3E)
    /// On a dark card.
    static let light = Color(hex: 0xF2F7F6)

    var body: some View {
        Canvas { context, size in
            let u = size.width / CGFloat(Self.count)
            if progress >= 1 {
                var all = Path()
                for cell in Self.cells { all.addPath(cell.path(u, 1)) }
                context.fill(all, with: .color(ink))
            } else {
                for cell in Self.cells {
                    let t = min(max((progress - cell.start) / 0.16, 0), 1)
                    guard t > 0 else { continue }
                    // Out past its size and back, and lighter until it has settled.
                    let back = 1 + 2.7 * pow(t - 1, 3) + 1.7 * pow(t - 1, 2)
                    context.fill(cell.path(u, back), with: .color(ink.opacity(0.35 + 0.65 * t)))
                }
            }
            for (i, eye) in Self.eyes.enumerated() {
                let t = min(max((progress - Double(i) * 0.09) / 0.34, 0), 1)
                guard t > 0 else { continue }
                let eased = 1 - pow(1 - t, 3)
                let x = eye.x * u, y = eye.y * u
                let ring = RoundedRectangle(cornerRadius: 2.3 * u, style: .circular).path(in: CGRect(x: x + u / 2, y: y + u / 2, width: 6 * u, height: 6 * u))
                context.stroke(t < 1 ? ring.trimmedPath(from: 0, to: eased) : ring, with: .color(ink), style: StrokeStyle(lineWidth: u, lineCap: .round))
                let grow = min(max((t - 0.45) / 0.55, 0), 1)
                let k = 3 * u * (1 + 2.7 * pow(grow - 1, 3) + 1.7 * pow(grow - 1, 2))
                if grow > 0 {
                    context.fill(RoundedRectangle(cornerRadius: k * 0.34, style: .circular).path(in: CGRect(x: x + 3.5 * u - k / 2, y: y + 3.5 * u - k / 2, width: k, height: k)), with: .color(ink))
                }
            }
        }
        // As a code, never mirrored.
        .environment(\.layoutDirection, .leftToRight)
    }

    private static let count = 25
    private static let eyes = [CGPoint(x: 0, y: 0), CGPoint(x: 18, y: 0), CGPoint(x: 18, y: 18)]

    private struct Cell {
        let x: Int
        let y: Int
        let up: Bool, down: Bool, left: Bool, right: Bool
        /// When it starts to appear, of the whole drawing.
        let start: Double

        func path(_ u: CGFloat, _ scale: CGFloat) -> Path {
            // Joined to its neighbours, a hair over them so no seam shows.
            let w = u + (right ? 0.12 : 0), h = u + (down ? 0.12 : 0)
            let cx = (CGFloat(x) + 0.5) * u, cy = (CGFloat(y) + 0.5) * u
            let rect = CGRect(x: cx - u / 2 * scale, y: cy - u / 2 * scale, width: w * scale, height: h * scale)
            let r = u * 0.46 * scale
            return Path(roundedRect: rect, cornerRadii: RectangleCornerRadii(
                topLeading: up || left ? 0 : r, bottomLeading: down || left ? 0 : r,
                bottomTrailing: down || right ? 0 : r, topTrailing: up || right ? 0 : r
            ), style: .circular)
        }
    }

    /// HTTPS://RAFEEQ.TEAMSAZEN.COM at error correction Q, a row of 25 bits a line, turned a
    /// quarter so its eyes sit at the top left, the top right and the bottom right.
    private static let bits: [UInt32] = [
        0x1FD3A7F, 0x1050541, 0x175D85D, 0x174D65D, 0x1758F5D,
        0x1050C41, 0x1FD557F, 0x001DA00, 0x093F574, 0x0634610,
        0x08199CB, 0x1C624B7, 0x02921DE, 0x16513A4, 0x07632F1,
        0x0B2FC91, 0x0FF7B5B, 0x0D12500, 0x1D5CA7F, 0x1D1B141,
        0x03F6F5D, 0x073E25D, 0x0478D5D, 0x0DE4841, 0x1A9487F,
    ]

    private static let cells: [Cell] = {
        func on(_ x: Int, _ y: Int) -> Bool {
            guard (0..<count).contains(x), (0..<count).contains(y) else { return false }
            if (x < 7 && y < 7) || (x >= 18 && y < 7) || (x >= 18 && y >= 18) { return false }
            return bits[y] >> UInt32(count - 1 - x) & 1 == 1
        }
        return (0..<count).flatMap { y in
            (0..<count).compactMap { x in
                guard on(x, y) else { return nil }
                // A little out of step with each other, the same every time.
                let jitter = Double((x * 73 + y * 151) % 17) / 17 * 0.1
                let start = 0.18 + 0.54 * hypot(Double(x), Double(y)) / hypot(24, 24) + jitter
                return Cell(x: x, y: y, up: on(x, y - 1), down: on(x, y + 1), left: on(x - 1, y), right: on(x + 1, y), start: start)
            }
        }
    }()
}
