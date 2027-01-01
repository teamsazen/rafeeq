import RafeeqCore
import SwiftUI

/// The string of beads, hanging across the page or down it. The beads at the thumb are close, the
/// ones away from it smaller; brass marks where a phrase ends, and a tassel where the round does.
struct TasbihCord: View {
    let dhikr: TasbihDhikr
    let goal: Int
    let stone: BeadStone
    let set: BeadSet?
    let vertical: Bool
    /// The thumb's place on the page, as shares of it.
    let thumb: UnitPoint
    let motion: CordMotion
    @Environment(\.palette) private var p

    static func diameter(vertical: Bool) -> CGFloat { vertical ? 70 : 78 }
    /// How far a finger moves one bead.
    static func step(vertical: Bool) -> CGFloat { diameter(vertical: vertical) * 1.5 }

    var body: some View {
        let value = motion.value, swing = motion.swing, entered = motion.entered, light = motion.light
        Canvas { context, size in
            draw(context, size, value: value, swing: swing, drop: 1 - Self.settle(entered), light: light)
        }
        .accessibilityHidden(true)
    }

    private func draw(_ context: GraphicsContext, _ size: CGSize, value: Double, swing: Double, drop: Double, light: Double) {
        let diameter = Self.diameter(vertical: vertical)
        // How many beads it takes to get noticeably smaller.
        let depth = vertical ? 11.0 : 7
        let curve: any CordCurve = vertical
            ? HungCurve(thumb: CGPoint(x: size.width * thumb.x, y: size.height * (thumb.y - drop * 1.1)), top: size.height * thumb.y, swing: swing * 7)
            : DrapeCurve(low: CGPoint(x: size.width * thumb.x + swing * 5, y: size.height * (thumb.y - 0.5 * drop) + abs(swing) * 3),
                         half: size.width * 0.56, sag: min(size.height * 0.17, size.width * 0.38) * (1 - 0.6 * drop) + abs(swing) * 4)
        let reach = curve.reach(size)

        var cord = Path()
        cord.addLines(stride(from: -reach.down, through: reach.up, by: 7).map { curve.point(at: $0) })
        // Two strands twisted together.
        context.stroke(cord, with: .color(Color(hex: p.dark ? 0x8D6F3F : 0x7A5A2C)), style: StrokeStyle(lineWidth: 3.4, lineCap: .round))
        context.stroke(cord, with: .color(Color(hex: p.dark ? 0xE3C88E : 0xCDA766)), style: StrokeStyle(lineWidth: 2, lineCap: .butt, dash: [3.5, 3]))

        guard let set else { return }
        let beads = set.images.map { context.resolve(Image(decorative: $0, scale: 1)) }
        let shadow = context.resolve(Image(decorative: set.shadow, scale: 1))
        // Far beads first, so the near ones lie over them.
        let nearest = Int(value.rounded())
        let order = (max(0, nearest - 14)...(nearest + 14)).sorted { abs(Double($0) + 0.5 - value) > abs(Double($1) + 0.5 - value) }
        for index in order {
            let distance = Double(index) - value
            let along = Self.offset(distance, diameter, depth)
            guard along < reach.up + diameter, along > -reach.down - diameter else { continue }
            let wide = diameter * exp(-max(0, distance, -distance - 1) / depth)
            let center = curve.point(at: along)
            var soft = context
            soft.opacity = p.dark ? 0.5 : 0.32
            soft.draw(shadow, in: Self.square(CGPoint(x: center.x + wide * 0.13, y: center.y + wide * 0.2), wide * 1.35))
            context.draw(beads[set.image(at: index)], in: Self.square(center, wide))
            if light < 1 {
                // It runs from the thumb along the beads, and fades.
                let near = exp(-pow(abs(distance + 0.5) - light * 9, 2) / 1.6) * (1 - light) * 0.5
                var lit = context
                lit.blendMode = .plusLighter
                lit.opacity = near
                if near > 0.01 { lit.fill(Path(ellipseIn: Self.square(center, wide * 0.96)), with: .color(Color(hex: 0xFFF1CF))) }
            }
            let signal = TasbihPlace(dhikr, goal: goal, total: index + 1).signal
            guard signal != .tick else { continue }
            let spot = along + wide * 0.56
            let at = curve.point(at: spot), turn = curve.angle(at: spot)
            if signal == .round { tassel(context, at, wide, swing) }
            brass(context, at, turn, width: wide * (signal == .round ? 0.34 : 0.2), height: wide * (signal == .round ? 0.66 : 0.5))
        }
    }

    /// A turned brass piece on the cord, lit from above like the beads.
    private func brass(_ context: GraphicsContext, _ at: CGPoint, _ turn: Angle, width: CGFloat, height: CGFloat) {
        var c = context
        c.translateBy(x: at.x, y: at.y)
        c.rotate(by: turn)
        let shine = Gradient(stops: [.init(color: Color(hex: 0xA87B2A), location: 0), .init(color: Color(hex: 0xFFEDB8), location: 0.26),
                                     .init(color: Color(hex: 0xD3A345), location: 0.52), .init(color: Color(hex: 0x74511A), location: 1)])
        func piece(_ w: CGFloat, _ h: CGFloat) {
            c.fill(Path(roundedRect: CGRect(x: -w / 2, y: -h / 2, width: w, height: h), cornerRadius: min(w, h) * 0.42),
                   with: .linearGradient(shine, startPoint: CGPoint(x: 0, y: -h / 2), endPoint: CGPoint(x: 0, y: h / 2)))
        }
        piece(width, height * 0.72)
        piece(width * 0.44, height)
    }

    /// Silk threads under the round's end, in the stone's own colour; they lag a little behind the cord.
    private func tassel(_ context: GraphicsContext, _ at: CGPoint, _ wide: CGFloat, _ swing: Double) {
        let long = wide * 1.15, away: CGFloat = vertical ? wide * 0.62 : 0
        let top = CGPoint(x: at.x + away, y: at.y + wide * (vertical ? 0.2 : 0.34))
        if vertical {
            var loop = Path()
            loop.move(to: at)
            loop.addQuadCurve(to: top, control: CGPoint(x: at.x + away, y: at.y - wide * 0.06))
            context.stroke(loop, with: .color(Color(hex: 0xC79A3E)), lineWidth: 2)
        }
        let silk = Color(hex: stone.tint)
        for i in 0..<13 {
            let t = Double(i) / 12 - 0.5
            var thread = Path()
            thread.move(to: CGPoint(x: top.x + t * wide * 0.12, y: top.y + wide * 0.1))
            thread.addQuadCurve(to: CGPoint(x: top.x + t * wide * 0.46 - swing * 5, y: top.y + long * (1 - abs(t) * 0.12)),
                                control: CGPoint(x: top.x + t * wide * 0.42, y: top.y + long * 0.45))
            context.stroke(thread, with: .color(i.isMultiple(of: 2) ? silk.mix(.black, 0.18) : silk.mix(.white, 0.22)), style: StrokeStyle(lineWidth: wide * 0.036, lineCap: .round))
        }
        brass(context, CGPoint(x: top.x, y: top.y + wide * 0.08), .degrees(0), width: wide * 0.25, height: wide * 0.2)
    }

    private static func square(_ center: CGPoint, _ side: CGFloat) -> CGRect {
        CGRect(x: center.x - side / 2, y: center.y - side / 2, width: side, height: side)
    }

    /// Length along the cord from the thumb to a bead [distance] beads from being counted.
    private static func offset(_ distance: Double, _ diameter: Double, _ depth: Double) -> Double {
        let gap = diameter * 1.5
        // Adds up the shrinking beads in between.
        func length(_ beads: Double) -> Double { diameter * depth * (1 - exp(-beads / depth)) }
        if distance >= 0 { return gap / 2 + length(distance) }
        if distance <= -1 { return -gap / 2 - length(-distance - 1) }
        let t = -distance
        return gap / 2 - gap * t * t * (3 - 2 * t)
    }

    private static func settle(_ t: Double) -> Double {
        t >= 1 ? 1 : 1 - exp(-6 * t) * cos(7 * t) * (1 - t * t * t)
    }
}

/// The line of a cord, by its length from the thumb: more is yet to be counted, less is counted.
protocol CordCurve {
    func point(at length: Double) -> CGPoint
    func angle(at length: Double) -> Angle
    func reach(_ size: CGSize) -> (up: Double, down: Double)
}

/// Held up at both sides.
struct DrapeCurve: CordCurve {
    private let half, sag: Double
    private let low: CGPoint
    /// Length along the cord for evenly spaced steps to the side.
    private let lengths: [Double]
    private static let steps = 60

    init(low: CGPoint, half: Double, sag: Double) {
        self.low = low
        self.half = half
        self.sag = sag
        var lengths = [0.0]
        for step in 1...Self.steps {
            let a = Double(step - 1) / Double(Self.steps), b = Double(step) / Double(Self.steps)
            lengths.append(lengths[step - 1] + hypot(half * (b - a), sag * (b * b - a * a)))
        }
        self.lengths = lengths
    }

    func reach(_ size: CGSize) -> (up: Double, down: Double) { (lengths[Self.steps], lengths[Self.steps]) }

    func point(at length: Double) -> CGPoint {
        let along = abs(length)
        let x: Double
        if let step = lengths.firstIndex(where: { $0 >= along }), step > 0 {
            x = half * (Double(step - 1) + (along - lengths[step - 1]) / (lengths[step] - lengths[step - 1])) / Double(Self.steps)
        } else {
            x = along == 0 ? 0 : half + along - lengths[Self.steps]
        }
        return CGPoint(x: low.x + (length < 0 ? -x : x), y: low.y - sag * (x / half) * (x / half))
    }

    func angle(at length: Double) -> Angle {
        let x = point(at: length).x - low.x
        return .radians(-atan(2 * sag * x / (half * half)))
    }
}

/// Held up over the page, and swinging more the lower it is.
struct HungCurve: CordCurve {
    let thumb: CGPoint
    /// From the thumb to the page's top.
    let top: Double
    let swing: Double

    func reach(_ size: CGSize) -> (up: Double, down: Double) { (top + 60, size.height - thumb.y + 60) }

    private func aside(_ length: Double) -> Double {
        let low = max(0, 1 - length / max(top, 1))
        return swing * low * low
    }

    func point(at length: Double) -> CGPoint { CGPoint(x: thumb.x + aside(length), y: thumb.y - length) }
    func angle(at length: Double) -> Angle { .radians(.pi / 2 + atan((aside(length + 1) - aside(length - 1)) / 2)) }
}
