import RafeeqCore
import SwiftUI

/*
 * The sky over Prayer times and the Hijri calendar, as the Android app's SkyArt.kt: a mosque's
 * outline, the sun or the moon on its way over it, and the moon as it stands on a given night.
 */

/// The moon's age on the evening of [date], from 0 (new) through a half (full) to 1, counted from a known new moon.
func moonPhase(_ date: LocalDate) -> Double {
    let evening = Double(date.atTime(19, 0).epochMillis()) / 86_400_000
    // 6 January 2000, 18:14 UTC.
    let months = (evening - 10_962.759722) / 29.530588853
    return months - months.rounded(.down)
}

extension GraphicsContext {
    /// A mosque's outline standing on [at], drawn at [scale] of its own 184 across.
    func mosque(_ at: CGPoint, _ scale: CGFloat, _ color: Color) {
        var c = self
        c.translateBy(x: at.x, y: at.y)
        c.scaleBy(x: scale, y: scale)
        let fill = GraphicsContext.Shading.color(color)
        func rect(_ x: CGFloat, _ y: CGFloat, _ w: CGFloat, _ h: CGFloat, round: CGFloat = 0) {
            c.fill(Path(roundedRect: CGRect(x: x, y: y, width: w, height: h), cornerRadius: round), with: fill)
        }
        func dome(_ x: CGFloat, _ y: CGFloat, _ r: CGFloat) {
            var path = Path()
            path.move(to: CGPoint(x: x - r, y: y))
            path.addCurve(to: CGPoint(x: x, y: y - r * 1.62), control1: CGPoint(x: x - r * 1.18, y: y - r * 0.75), control2: CGPoint(x: x - r * 0.35, y: y - r * 1.05))
            path.addCurve(to: CGPoint(x: x + r, y: y), control1: CGPoint(x: x + r * 0.35, y: y - r * 1.05), control2: CGPoint(x: x + r * 1.18, y: y - r * 0.75))
            path.closeSubpath()
            c.fill(path, with: fill)
            rect(x - 0.7, y - r * 1.95, 1.4, r * 0.4)
            c.fill(Path(circle: CGPoint(x: x, y: y - r * 2), r * 0.07 + 0.8), with: fill)
        }
        func minaret(_ x: CGFloat, _ h: CGFloat, _ w: CGFloat) {
            var path = Path()
            path.addLines([CGPoint(x: x - w, y: 0), CGPoint(x: x - w * 0.72, y: -h), CGPoint(x: x + w * 0.72, y: -h), CGPoint(x: x + w, y: 0)])
            path.closeSubpath()
            c.fill(path, with: fill)
            rect(x - w * 1.5, -h * 0.98, w * 3, w * 0.7, round: 1)
            rect(x - w * 1.4, -h * 0.55, w * 2.8, w * 0.6, round: 1)
            rect(x - w * 0.55, -h - w * 2.6, w * 1.1, w * 2.6)
            dome(x, -h - w * 2.4, w * 0.95)
        }
        minaret(-92, 92, 5); minaret(92, 92, 5); minaret(-58, 66, 3.6); minaret(58, 66, 3.6)
        rect(-80, -24, 160, 26)
        rect(-34, -42, 68, 44)
        dome(0, -42, 30); dome(-44, -24, 14); dome(44, -24, 14)
    }

    /// The moon at its [phase], with its seas, its dark side just seen.
    func moon(_ c: CGPoint, _ r: CGFloat, _ phase: Double) {
        fill(Path(circle: c, r), with: .color(.white.opacity(0.07)))
        var lit = self
        lit.clip(to: .lit(c, r, phase))
        lit.fill(Path(circle: c, r), with: .radialGradient(
            Gradient(stops: [.init(color: Color(hex: 0xFFFBEE), location: 0), .init(color: Color(hex: 0xF1E6C8), location: 0.6), .init(color: Color(hex: 0xC9B988), location: 1)]),
            center: CGPoint(x: c.x - 0.16 * r, y: c.y - 0.28 * r), startRadius: 0, endRadius: r * 1.44))
        let seas: [(CGFloat, CGFloat, CGFloat)] = [
            (-0.35, -0.3, 0.22), (0.1, -0.45, 0.13), (0.35, -0.1, 0.2), (-0.1, 0.15, 0.28), (0.28, 0.4, 0.15),
            (-0.45, 0.35, 0.12), (0.5, 0.25, 0.08), (-0.2, 0.62, 0.12), (0.05, -0.12, 0.09),
        ]
        let sea = Color(hex: 0x9C8A5E)
        for (x, y, s) in seas {
            let at = CGPoint(x: c.x + x * r, y: c.y + y * r)
            lit.fill(Path(circle: at, s * r * 1.15), with: .radialGradient(
                Gradient(stops: [.init(color: sea.opacity(0.3), location: 0.55), .init(color: sea.opacity(0), location: 1)]), center: at, startRadius: 0, endRadius: s * r * 1.15))
        }
    }

    /// Small stars scattered over [size]'s sky, always the same ones, and none where [words] are written.
    func stars(_ count: Int, in size: CGSize, words: (CGPoint) -> Bool) {
        var q = 7
        func next() -> CGFloat {
            q = q * 16_807 % 2_147_483_647
            return CGFloat(q % 10_007) / 10_007
        }
        for _ in 0..<count {
            let alpha = 0.22 + 0.6 * next(), r = 0.5 + 0.8 * next()
            let at = CGPoint(x: next() * size.width, y: next() * size.height)
            if !words(at) { fill(Path(circle: at, r), with: .color(.white.opacity(alpha))) }
        }
    }

    /// A soft light about [at], gone at [r].
    func glow(_ at: CGPoint, _ r: CGFloat, _ color: Color) {
        fill(Path(circle: at, r), with: .radialGradient(Gradient(colors: [color, color.opacity(0)]), center: at, startRadius: 0, endRadius: r))
    }
}

extension Path {
    init(circle c: CGPoint, _ r: CGFloat) { self.init(ellipseIn: CGRect(x: c.x - r, y: c.y - r, width: 2 * r, height: 2 * r)) }

    /// The lit part of a moon of radius [r]: from the right while it grows, on the left as it wanes.
    static func lit(_ c: CGPoint, _ r: CGFloat, _ phase: Double) -> Path {
        let side: CGFloat = phase < 0.5 ? 1 : -1
        let x = r * cos(2 * .pi * phase) * side
        // Half an ellipse as two curves: from the top, by [w] to its side, to the foot.
        let k = 0.5522847 as CGFloat
        var path = Path()
        path.move(to: CGPoint(x: c.x, y: c.y - r))
        path.addCurve(to: CGPoint(x: c.x + side * r, y: c.y), control1: CGPoint(x: c.x + side * r * k, y: c.y - r), control2: CGPoint(x: c.x + side * r, y: c.y - r * k))
        path.addCurve(to: CGPoint(x: c.x, y: c.y + r), control1: CGPoint(x: c.x + side * r, y: c.y + r * k), control2: CGPoint(x: c.x + side * r * k, y: c.y + r))
        path.addCurve(to: CGPoint(x: c.x + x, y: c.y), control1: CGPoint(x: c.x + x * k, y: c.y + r), control2: CGPoint(x: c.x + x, y: c.y + r * k))
        path.addCurve(to: CGPoint(x: c.x, y: c.y - r), control1: CGPoint(x: c.x + x, y: c.y - r * k), control2: CGPoint(x: c.x + x * k, y: c.y - r))
        path.closeSubpath()
        return path
    }
}

/// A sky's colours, from its top to the ground, and the mosques' before it.
private struct SkyTone {
    var top, high, low, ground, near, far: UInt32

    static let day = SkyTone(top: 0x2F74BB, high: 0x7FB2DD, low: 0xCFE4F0, ground: 0xF3E3C4, near: 0x3D5470, far: 0x7E9AB2)
    static let afternoon = SkyTone(top: 0x3E7FC0, high: 0x8FBCE0, low: 0xFBD9A6, ground: 0xF3A66B, near: 0x5B3740, far: 0xC08B74)
    static let dusk = SkyTone(top: 0x2C2F6B, high: 0x8D5C93, low: 0xF0956B, ground: 0xFAC98A, near: 0x38223C, far: 0x8A5266)
    static let dawn = SkyTone(top: 0x24366F, high: 0x7C7DB4, low: 0xF0B7A0, ground: 0xFBE0B5, near: 0x3B2F4F, far: 0x8C7391)
    static let night = SkyTone(top: 0x0C1330, high: 0x1B2757, low: 0x33407A, ground: 0x4C5490, near: 0x0B1028, far: 0x232C58)

    func mix(_ o: SkyTone, _ t: Double) -> SkyTone {
        func m(_ a: UInt32, _ b: UInt32) -> UInt32 {
            func part(_ s: UInt32) -> UInt32 { UInt32((Double(a >> s & 255) * (1 - t) + Double(b >> s & 255) * t).rounded()) << s }
            return part(16) | part(8) | part(0)
        }
        return SkyTone(top: m(top, o.top), high: m(high, o.high), low: m(low, o.low), ground: m(ground, o.ground), near: m(near, o.near), far: m(far, o.far))
    }
}

/// Where the light is on its way: [at] from 0 to 1 along the arc, in the [day] from Fajr to
/// Maghrib (the sun) or in the night from Maghrib to Fajr (the moon at its [phase]); [marks] are
/// the prayers' places on the arc. The way goes from left to right in Urdu too, as in the sky.
struct SkyPlace: Equatable {
    let day: Bool
    let at: Double
    let marks: [Double]
    var phase = 0.0
}

/// The sky at a time of the day, over a mosque.
struct SkyScene: View {
    let place: SkyPlace

    var body: some View {
        Canvas { c, size in draw(c, size) }
            .accessibilityHidden(true)
    }

    private var tone: SkyTone {
        guard place.day else { return .night }
        let at = place.at
        if at < 0.12 { return .dawn.mix(.day, min(max(at / 0.12 - 0.4, 0), 1)) }
        if at < 0.62 { return .day }
        if at < 0.8 { return .day.mix(.afternoon, (at - 0.62) / 0.18) }
        return .afternoon.mix(.dusk, min((at - 0.8) / 0.2, 1))
    }

    private func draw(_ c: GraphicsContext, _ size: CGSize) {
        let tone = tone
        c.fill(Path(CGRect(origin: .zero, size: size)), with: .linearGradient(
            Gradient(stops: [.init(color: Color(hex: tone.top), location: 0), .init(color: Color(hex: tone.high), location: 0.45),
                             .init(color: Color(hex: tone.low), location: 0.78), .init(color: Color(hex: tone.ground), location: 1)]),
            startPoint: .zero, endPoint: CGPoint(x: 0, y: size.height)))
        if place.day {
            // Low clouds, thin and soft.
            for (x, y, w) in [(0.18, 0.45, 0.2), (0.82, 0.36, 0.22), (0.52, 0.6, 0.4)] {
                var cloud = c
                cloud.translateBy(x: size.width * x, y: size.height * y)
                cloud.scaleBy(x: 1, y: 0.11)
                cloud.glow(.zero, size.width * w, .white.opacity(0.5))
            }
        } else {
            c.stars(90, in: CGSize(width: size.width, height: size.height * 0.72)) { $0.y < 88 && ($0.x < size.width * 0.42 || $0.x > size.width * 0.56) }
        }
        let foot = size.height - 74, rise = size.height - 156
        func on(_ t: Double) -> CGPoint { CGPoint(x: 26 + (size.width - 52) * t, y: foot - rise * sin(.pi * t)) }
        var way = Path()
        way.addLines((0...60).map { on(Double($0) / 60) })
        c.stroke(way, with: .color(.white.opacity(0.6)), style: StrokeStyle(lineWidth: 1.6, lineCap: .round, dash: [0.1, 7]))
        let light = on(min(max(place.at, 0), 1))
        for mark in place.marks where abs(mark - place.at) > 0.045 { c.fill(Path(circle: on(mark), 4), with: .color(.white)) }
        if place.day {
            c.glow(light, 58, Color(hex: 0xFFE9AE).opacity(0.8))
            c.fill(Path(circle: light, 14), with: .radialGradient(Gradient(stops: [.init(color: .white, location: 0.55), .init(color: Color(hex: 0xFFF3CC), location: 1)]), center: light, startRadius: 0, endRadius: 14))
        } else {
            c.glow(light, 46, Color(hex: 0xFFEFC0).opacity(0.3))
            c.moon(light, 17, place.phase)
        }
        c.mosque(CGPoint(x: size.width * 0.17, y: size.height + 4), 0.5, Color(hex: tone.far).opacity(0.55))
        c.mosque(CGPoint(x: size.width * 0.87, y: size.height + 4), 0.55, Color(hex: tone.far).opacity(0.55))
        c.mosque(CGPoint(x: size.width / 2, y: size.height + 2), 0.86, Color(hex: tone.near))
    }
}
