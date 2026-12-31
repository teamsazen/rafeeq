import RafeeqCore
import SwiftUI

/// A main day's picture: its sky with the moon as it will stand that night, over a mosque, hills
/// or the tents of Mina. As the Android app's (UpcomingDays.kt).
struct EventScene: View {
    let day: UpcomingDay

    var body: some View {
        // A new month's moon is always the thin one just seen, whatever the hour's sum says.
        let phase = day.day == 1 ? 0.1 : seenPhase(moonPhase(day.date))
        Canvas { c, size in Self.draw(c, size, day.kind, phase) }
            .accessibilityHidden(true)
    }

    private static func draw(_ c: GraphicsContext, _ size: CGSize, _ kind: IslamicDay, _ phase: Double) {
        let w = size.width, h = size.height, wide = w > 250
        let s = min(w / 182, 1.25), mid = wide ? 0.7 : 0.5
        func sky(_ colors: UInt32...) {
            c.fill(Path(CGRect(origin: .zero, size: size)), with: .linearGradient(Gradient(colors: colors.map { Color(hex: $0) }), startPoint: .zero, endPoint: CGPoint(x: 0, y: h)))
        }
        func stars(_ count: Int, _ share: CGFloat) { c.stars(count, in: CGSize(width: w, height: h * share)) { _ in false } }
        func circle(_ x: CGFloat, _ y: CGFloat, _ r: CGFloat, _ color: Color) { c.fill(Path(circle: CGPoint(x: x, y: y), r), with: .color(color)) }
        func moon(_ x: CGFloat, _ y: CGFloat, _ r: CGFloat) {
            c.glow(CGPoint(x: x, y: y), r * 2.2, Color(hex: 0xFFEFC0).opacity(0.34))
            c.moon(CGPoint(x: x, y: y), r, phase)
        }
        func ground(_ scale: CGFloat, _ color: UInt32) {
            c.mosque(CGPoint(x: w * mid, y: h - 3), wide ? s * scale : 0.86, Color(hex: color))
            c.fill(Path(CGRect(x: 0, y: h - 4, width: w, height: 5)), with: .color(Color(hex: color)))
        }
        func hills(_ y: CGFloat, _ rise: CGFloat, _ color: UInt32) {
            var path = Path()
            path.move(to: CGPoint(x: -5, y: h + 5))
            path.addLine(to: CGPoint(x: -5, y: y + rise * 0.4))
            path.addCurve(to: CGPoint(x: w * 0.7, y: y - rise * 0.2), control1: CGPoint(x: w * 0.25, y: y - rise), control2: CGPoint(x: w * 0.45, y: y + rise))
            path.addCurve(to: CGPoint(x: w + 5, y: y), control1: CGPoint(x: w * 0.95, y: y - rise * 1.4), control2: CGPoint(x: w, y: y - rise * 0.6))
            path.addLine(to: CGPoint(x: w + 5, y: h + 5))
            path.closeSubpath()
            c.fill(path, with: .color(Color(hex: color)))
        }
        switch kind {
        case .shabeBarat:
            sky(0x0A1130, 0x2A3A78, 0x5C63A8); stars(40, 0.6)
            if wide { moon(w * mid, h * 0.42, 44) } else { moon(w * 0.68, h * 0.3, 25 * s) }
            ground(0.9, 0x0A1030)
        case .ramadan:
            sky(0x231650, 0x6A3B86, 0xE58F7C); stars(30, 0.5)
            moon(w * (wide ? 0.38 : 0.5), h * (wide ? 0.26 : 0.2), 13 * s)
            c.lantern(CGPoint(x: w * (wide ? 0.12 : 0.74), y: h * 0.36), 1.1 * s)
            c.lantern(CGPoint(x: w * (wide ? 0.24 : 0.9), y: h * 0.22), 0.75 * s)
            ground(0.9, 0x2A1440)
        case .eidUlFitr:
            sky(0x5FB0D8, 0xBFE3EC, 0xFFE7B8)
            circle(w * mid, h * 0.62, 52 * s, Color(hex: 0xFFE08A).opacity(0.35))
            circle(w * mid, h * 0.62, 32 * s, Color(hex: 0xFFD667))
            ground(0.95, 0x1D7A6A)
        case .arafah:
            sky(0xF6C27A, 0xFBE0AE, 0xF3C689)
            circle(w * 0.72, h * 0.27, 20 * s, .white.opacity(0.85))
            hills(h * 0.62, 26 * s, 0xD99A55)
            for (i, x) in [0.14, 0.3, 0.46, 0.63, 0.8].enumerated() {
                let foot = CGPoint(x: w * x, y: h * 0.64 + CGFloat(i % 2) * 8 * s)
                c.shape(.white.opacity(0.95), [foot, CGPoint(x: foot.x + 11 * s, y: foot.y - 13 * s), CGPoint(x: foot.x + 22 * s, y: foot.y)])
            }
            hills(h * 0.86, 8 * s, 0xB97A3C)
        case .eidUlAdha:
            sky(0x0F6A5C, 0x4FAE8C, 0xE9E3A9)
            circle(w * mid, h * 0.6, 44 * s, Color(hex: 0xFFF3C0).opacity(0.5))
            ground(0.95, 0x083E37)
            c.lantern(CGPoint(x: w * (wide ? 0.12 : 0.6), y: h * 0.2), 0.7 * s)
            c.lantern(CGPoint(x: w * (wide ? 0.25 : 0.83), y: h * 0.3), 0.95 * s)
        case .newYear:
            sky(0x06262E, 0x0F5E6B, 0x5FB3B0); stars(40, 0.6)
            moon(w * 0.68, h * 0.28, 24 * s)
            hills(h * 0.72, 18 * s, 0x0A3F48); hills(h * 0.86, 12 * s, 0x062A31)
        case .ashura:
            sky(0x2B1E3F, 0x7C3F55, 0xD98A6A)
            moon(w * 0.7, h * 0.28, 20 * s)
            hills(h * 0.7, 20 * s, 0x5A2C3E); hills(h * 0.85, 12 * s, 0x331A2B)
        case .rabiulAwwal:
            sky(0x0B3A2E, 0x1F7A57, 0xBFE0A0); stars(24, 0.4)
            moon(w * 0.28, h * 0.26, 18 * s)
            ground(0.9, 0x062A20)
        }
    }
}

extension GraphicsContext {
    func shape(_ color: Color, _ points: [CGPoint]) {
        var path = Path()
        path.addLines(points)
        path.closeSubpath()
        fill(path, with: .color(color))
    }

    /// A brass lantern hanging from the picture's top, lit, its light on the air about it with [glow].
    func lantern(_ at: CGPoint, _ scale: CGFloat, glow: Bool = true) {
        var c = self
        c.translateBy(x: at.x, y: at.y)
        c.scaleBy(x: scale, y: scale)
        let brass = Color(hex: 0xB7822C), bright = Color(hex: 0xF1D48E)
        func line(_ a: (CGFloat, CGFloat), _ b: (CGFloat, CGFloat), _ color: Color, _ width: CGFloat) {
            var path = Path()
            path.addLines([CGPoint(x: a.0, y: a.1), CGPoint(x: b.0, y: b.1)])
            c.stroke(path, with: .color(color), style: StrokeStyle(lineWidth: width, lineCap: width > 2 ? .round : .butt))
        }
        func shape(_ color: Color, _ points: [(CGFloat, CGFloat)]) { c.shape(color, points.map { CGPoint(x: $0.0, y: $0.1) }) }
        line((0, -at.y / scale), (0, -22), Color(hex: 0xE3BE6A), 1.4)
        if glow { c.fill(Path(circle: .zero, 30), with: .color(Color(hex: 0xFFD98A).opacity(0.16))) }
        var cap = Path()
        cap.move(to: CGPoint(x: -6, y: -17))
        cap.addQuadCurve(to: CGPoint(x: 6, y: -17), control: CGPoint(x: 0, y: -27))
        cap.closeSubpath()
        c.fill(cap, with: .color(Color(hex: 0xD2A650)))
        shape(brass, [(-10, -14), (-13, 8), (-8, 18), (8, 18), (13, 8), (10, -14)])
        shape(Color(hex: 0xFFE9AE), [(-7, -11), (-9, 7), (-5, 14), (5, 14), (9, 7), (7, -11)])
        line((0, -11), (0, 14), brass, 1.5)
        line((-9, 2), (9, 2), brass, 1.5)
        line((-10, -14), (10, -14), bright, 2.6)
        line((-8, 18), (8, 18), bright, 2.6)
    }
}
