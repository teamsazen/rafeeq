import CoreLocation
import RafeeqCore
import SwiftUI

/// Your place in the rows. From above: the Kaaba, the people walking round it, the rows of
/// everyone who turns to it, and you in one of them. The whole of it swings round you as you turn,
/// and when you face the Kaaba light spreads from you through the rows and up to it.
struct QiblaSaf: View {
    let location: UserLocation
    let heading: Double
    let bearing: Double
    let facing: Bool
    /// The heading, counted on past 360 and below 0, so going over North never swings it all round.
    @State private var turned: Double?
    @Environment(\.accessibilityReduceMotion) private var still

    var body: some View {
        GeometryReader { geo in
            let scene = max(geo.size.height - 190, geo.size.height * 0.56)
            VStack(spacing: 0) {
                TimelineView(.animation(minimumInterval: 1 / 30, paused: still)) { time in
                    SafScene(
                        off: bearing - (turned ?? heading),
                        lit: facing ? 1 : 0,
                        seconds: time.date.timeIntervalSinceReferenceDate,
                        side: SafScene.side(of: location),
                        size: CGSize(width: geo.size.width, height: scene)
                    )
                    .animation(still ? nil : .interactiveSpring(response: 0.26, dampingFraction: 0.92), value: turned)
                    .animation(.easeInOut(duration: facing ? 1.5 : 0.45), value: facing)
                }
                .frame(width: geo.size.width, height: scene)
                QiblaReading(off: gap(heading, bearing), facing: facing, tall: false, ink: .primary)
                Spacer(minLength: 0)
                QiblaFacts(location: location, bearing: bearing)
                    .padding(.horizontal, 20)
                    .padding(.bottom, 18)
            }
        }
        .homeCard(28)
        .onChange(of: heading, initial: true) { _, now in
            let last = turned ?? now
            turned = last + gap(last, now)
        }
    }
}

private struct SafScene: View, Animatable {
    /// Degrees from straight ahead to the Kaaba, clockwise; may be past a whole turn.
    var off: Double
    /// How far the light has spread through the rows, 0 to 1.
    var lit: Double
    let seconds: Double
    /// Which way you lie from the Kaaba, in degrees from North: the wall you face is the true one.
    let side: Double
    let size: CGSize
    @Environment(\.palette) private var p

    nonisolated var animatableData: AnimatablePair<Double, Double> {
        get { AnimatablePair(off, lit) }
        set { off = newValue.first; lit = newValue.second }
    }

    static func side(of location: UserLocation) -> Double {
        let rad = Double.pi / 180
        let from = 21.422487 * rad, to = location.latitude * rad, dl = (location.longitude - 39.826206) * rad
        return atan2(sin(dl) * cos(to), cos(from) * sin(to) - sin(from) * cos(to) * cos(dl)) / rad
    }

    var body: some View {
        let you = CGPoint(x: size.width / 2, y: size.height * 0.72)
        let far = (min(you.y - 96, size.width * 0.6)).rounded()
        let crowd = SafCrowd.at(far)
        let look = SafLook(dark: p.dark)
        Canvas { context, size in
            let turn = off * .pi / 180
            let kaaba = CGPoint(x: you.x + far * sin(turn), y: you.y - far * cos(turn))
            var world = context
            world.translateBy(x: kaaba.x, y: kaaba.y)
            world.rotate(by: .radians(turn))

            floor(context, kaaba: kaaba, look: look)
            let inView = CGRect(origin: .zero, size: size)
            func people(_ context: GraphicsContext, body: Color, head: Color) {
                for group in crowd.rows {
                    let x = group.middle.x * cos(turn) - group.middle.y * sin(turn) + kaaba.x
                    let y = group.middle.x * sin(turn) + group.middle.y * cos(turn) + kaaba.y
                    guard inView.insetBy(dx: -group.reach, dy: -group.reach).contains(CGPoint(x: x, y: y)) else { continue }
                    context.fill(group.bodies, with: .color(body))
                    context.fill(group.heads, with: .color(head))
                }
                // Round the Kaaba they go with it on their left.
                for ring in crowd.walkers {
                    var walking = context
                    walking.rotate(by: .radians(-(seconds * 7 / ring.radius).truncatingRemainder(dividingBy: 2 * .pi)))
                    walking.fill(ring.bodies, with: .color(body))
                    walking.fill(ring.heads, with: .color(head))
                }
            }
            people(world, body: look.body, head: look.head)

            // Straight ahead of you.
            ahead(context, from: you, look: look)

            // The light, spreading from where you stand.
            if lit > 0.001 {
                let reach = lit * hypot(size.width, size.height)
                let spread = Path(ellipseIn: CGRect(x: you.x - reach, y: you.y - reach, width: reach * 2, height: reach * 2))
                var bright = context
                bright.clip(to: spread)
                bright.fill(spread, with: .radialGradient(Gradient(colors: [look.warm, look.warm.opacity(0.25)]), center: kaaba, startRadius: 40, endRadius: 420))
                var brightWorld = bright
                brightWorld.translateBy(x: kaaba.x, y: kaaba.y)
                brightWorld.rotate(by: .radians(turn))
                people(brightWorld, body: look.litBody, head: look.litHead)
                context.stroke(spread, with: .color(NameTone.gold.opacity(0.8 * (1 - lit))), lineWidth: 5)
                path(context, from: you, to: kaaba)
            }
            glow(context, at: kaaba, radius: 70 + 60 * lit, opacity: look.glow + 0.45 * lit)
            SafKaaba.draw(in: context, at: kaaba, turn: turn - side * .pi / 180, look: look)
            stand(context, at: you, look: look)
        }
        .frame(width: size.width, height: size.height)
        .mask {
            LinearGradient(stops: [.init(color: .black, location: 0), .init(color: .black, location: 0.84), .init(color: .clear, location: 1)], startPoint: .top, endPoint: .bottom)
        }
        .environment(\.layoutDirection, .leftToRight)
        .accessibilityHidden(true)
    }

    /// The marble, its joints laid in circles.
    private func floor(_ context: GraphicsContext, kaaba: CGPoint, look: SafLook) {
        context.fill(Path(CGRect(origin: .zero, size: size)), with: .radialGradient(Gradient(colors: [look.near, look.far]), center: kaaba, startRadius: 20, endRadius: 430))
        for i in 1...24 {
            let r = CGFloat(i) * 24 + 30
            context.stroke(Path(ellipseIn: CGRect(x: kaaba.x - r, y: kaaba.y - r, width: r * 2, height: r * 2)), with: .color(look.joint), lineWidth: 0.6)
        }
    }

    private func ahead(_ context: GraphicsContext, from you: CGPoint, look: SafLook) {
        var beam = Path()
        beam.move(to: you)
        beam.addArc(center: you, radius: 330, startAngle: .degrees(-101), endAngle: .degrees(-79), clockwise: false)
        beam.closeSubpath()
        context.fill(beam, with: .radialGradient(Gradient(colors: [look.beam, look.beam.opacity(0)]), center: you, startRadius: 0, endRadius: 330))
    }

    /// From you to the Kaaba, a spark running along it.
    private func path(_ context: GraphicsContext, from you: CGPoint, to kaaba: CGPoint) {
        let end = CGPoint(x: you.x + (kaaba.x - you.x) * lit, y: you.y + (kaaba.y - you.y) * lit)
        var line = Path()
        line.move(to: you)
        line.addLine(to: end)
        context.stroke(line, with: .color(NameTone.gold.opacity(0.35)), style: StrokeStyle(lineWidth: 7, lineCap: .round))
        context.stroke(line, with: .color(Color(hex: 0xFFF1C9)), style: StrokeStyle(lineWidth: 2, lineCap: .round))
        guard lit > 0.98 else { return }
        let t = (seconds / 1.8).truncatingRemainder(dividingBy: 1)
        glow(context, at: CGPoint(x: you.x + (kaaba.x - you.x) * t, y: you.y + (kaaba.y - you.y) * t), radius: 15, opacity: sin(t * .pi))
    }

    private func glow(_ context: GraphicsContext, at point: CGPoint, radius: CGFloat, opacity: Double) {
        let light = Color(hex: 0xFFDF94)
        context.fill(
            Path(ellipseIn: CGRect(x: point.x - radius, y: point.y - radius, width: radius * 2, height: radius * 2)),
            with: .radialGradient(Gradient(colors: [light.opacity(opacity), light.opacity(0)]), center: point, startRadius: 0, endRadius: radius)
        )
    }

    /// You: in gold, larger than the rest, looking the way the phone points.
    private func stand(_ context: GraphicsContext, at you: CGPoint, look: SafLook) {
        let beat = (seconds / 2.4).truncatingRemainder(dividingBy: 1)
        let ring = 18 + 18 * beat
        context.stroke(Path(ellipseIn: CGRect(x: you.x - ring, y: you.y - ring, width: ring * 2, height: ring * 2)), with: .color(look.you.opacity(0.7 * (1 - beat))), lineWidth: 2)
        var shaded = context
        shaded.addFilter(.shadow(color: .black.opacity(0.35), radius: 4, y: 2))
        shaded.fill(Path(ellipseIn: CGRect(x: you.x - 18, y: you.y - 18, width: 36, height: 36)), with: .color(look.plate))
        context.fill(Path(ellipseIn: CGRect(x: you.x - 12.5, y: you.y - 5, width: 25, height: 13)), with: .color(look.you))
        context.fill(Path(ellipseIn: CGRect(x: you.x - 6, y: you.y - 8, width: 12, height: 12)), with: .color(look.youHead))
        // The way you look.
        var nose = Path()
        nose.addLines([CGPoint(x: you.x - 7, y: you.y - 22), CGPoint(x: you.x, y: you.y - 30), CGPoint(x: you.x + 7, y: you.y - 22)])
        context.stroke(nose, with: .color(look.you), style: StrokeStyle(lineWidth: 3, lineCap: .round, lineJoin: .round))
    }
}

/// Day on white marble, or the floodlit night.
private struct SafLook {
    let near, far, joint, body, head, warm, litBody, litHead, beam, you, youHead, plate: Color
    let glow: Double

    init(dark: Bool) {
        near = Color(hex: dark ? 0x24504C : 0xFFFDF7)
        far = Color(hex: dark ? 0x0A1B1C : 0xDCE9E3)
        joint = (dark ? Color.white : Color(hex: 0x0F5E59)).opacity(dark ? 0.06 : 0.1)
        body = Color(hex: dark ? 0x5C807C : 0x9DBDB5)
        head = Color(hex: dark ? 0x23403E : 0x5E8A82)
        warm = Color(hex: dark ? 0xD2A650 : 0xFFE3A0).opacity(dark ? 0.24 : 0.5)
        litBody = Color(hex: dark ? 0xFFF0CC : 0x0F7370)
        litHead = Color(hex: dark ? 0xC2923B : 0x073F3B)
        beam = (dark ? Color(hex: 0xFFF0CC) : Color(hex: 0x0F7370)).opacity(dark ? 0.34 : 0.26)
        you = Color(hex: dark ? 0xE7C271 : 0xB98A35)
        youHead = Color(hex: dark ? 0x5A4015 : 0x4A3410)
        plate = Color(hex: dark ? 0x12302E : 0xFFFFFF)
        glow = dark ? 0.55 : 0.5
    }
}

/// Everyone but you, laid out once round the Kaaba, with you straight below it.
private struct SafCrowd: Sendable {
    /// People drawn together: enough of them to be quick, few enough to leave out the unseen.
    struct Group: Sendable {
        var bodies = Path()
        var heads = Path()
        var middle = CGPoint.zero
        var reach: CGFloat = 0
        var radius: Double = 0
    }

    private(set) var rows: [Group] = []
    private(set) var walkers: [Group] = []

    @MainActor private static var last: (far: CGFloat, crowd: SafCrowd)?

    @MainActor static func at(_ far: CGFloat) -> SafCrowd {
        if let last, last.far == far { return last.crowd }
        let crowd = SafCrowd(far)
        last = (far, crowd)
        return crowd
    }

    private init(_ far: CGFloat) {
        let pitch = 19.0
        // The rows, one of them yours.
        let inside = Int((far - 124) / pitch)
        for row in -inside...Int(390 / pitch) {
            let r = far + Double(row) * pitch
            let count = Int(2 * .pi * r / 13.5)
            let sectors = max(8, count / 12)
            for sector in 0..<sectors {
                var group = Group()
                for i in (count * sector / sectors)..<(count * (sector + 1) / sectors) where !(row == 0 && i == 0) {
                    // Shoulder to shoulder, but people all the same.
                    let nudge = Self.chance(row * 977 + i)
                    let angle = Double(i) / Double(count) * 2 * .pi
                    Self.add(to: &group, r: r + nudge * 1.6, angle: angle, facing: 0, scale: 0.94 + 0.12 * Self.chance(i * 31 + row))
                }
                let middle = (Double(sector) + 0.5) / Double(sectors) * 2 * .pi
                group.middle = CGPoint(x: -r * sin(middle), y: r * cos(middle))
                group.reach = .pi * r / Double(sectors) + 14
                rows.append(group)
            }
        }
        // Those walking round.
        for ring in 0..<4 {
            let r = 58 + Double(ring) * 13
            var group = Group()
            group.radius = r
            let count = Int(2 * .pi * r / 12)
            for i in 0..<count where Self.chance(ring * 131 + i * 7) > -0.7 {
                let angle = (Double(i) + 0.35 * Self.chance(i * 13 + ring)) / Double(count) * 2 * .pi
                Self.add(to: &group, r: r + 3.5 * Self.chance(i * 17 + ring * 5), angle: angle, facing: .pi / 2, scale: 0.85)
            }
            walkers.append(group)
        }
    }

    /// The same number between -1 and 1 for the same seed.
    private static func chance(_ seed: Int) -> Double {
        let x = sin(Double(seed) * 12.9898) * 43758.5453
        return (x - x.rounded(.down)) * 2 - 1
    }

    /// Shoulders and a head, seen from above; [angle] clockwise from straight below the Kaaba.
    private static func add(to group: inout Group, r: Double, angle: Double, facing: Double, scale: Double) {
        let place = CGAffineTransform(translationX: -r * sin(angle), y: r * cos(angle)).rotated(by: angle + facing).scaledBy(x: scale, y: scale)
        group.bodies.addEllipse(in: CGRect(x: -5.2, y: -2.4, width: 10.4, height: 5.8), transform: place)
        group.heads.addEllipse(in: CGRect(x: -2.4, y: -3.4, width: 4.8, height: 4.8), transform: place)
    }
}

/// The Kaaba as a solid block on the marble, turned as it truly stands: its door to the north
/// east, the Black Stone at the east corner and the low round wall of the Hijr to the north west.
private enum SafKaaba {
    static func draw(in context: GraphicsContext, at c: CGPoint, turn: Double, look: SafLook) {
        /// Where a direction from North shows on the screen, straight down being the one to you.
        func way(_ azimuth: Double) -> CGVector {
            let a = azimuth * .pi / 180 + turn
            return CGVector(dx: -sin(a), dy: cos(a))
        }
        let door = way(60), stone = way(150)
        let short = 25.0, long = 29.0, high = 36.0
        func at(_ n: Double, _ s: Double, _ up: Double) -> CGPoint {
            CGPoint(x: c.x + door.dx * n + stone.dx * s, y: c.y + 6 + door.dy * n + stone.dy * s - up)
        }
        func shape(_ points: [CGPoint]) -> Path {
            var path = Path()
            path.addLines(points)
            path.closeSubpath()
            return path
        }
        // The Hijr.
        var hijr = Path()
        for i in 0...16 {
            let a = Double(i) / 16 * .pi
            let point = at(cos(a) * 19, -long - 7 - sin(a) * 15, 2)
            if i == 0 { hijr.move(to: point) } else { hijr.addLine(to: point) }
        }
        context.stroke(hijr, with: .color(Color(hex: 0xB9B09A)), style: StrokeStyle(lineWidth: 5, lineCap: .round))
        context.stroke(hijr, with: .color(Color(hex: 0xFFFBF1)), style: StrokeStyle(lineWidth: 3, lineCap: .round))

        // Its shadow and its marble foot.
        var shade = context
        shade.addFilter(.blur(radius: 6))
        shade.fill(shape([at(-short - 4, -long - 4, -4), at(short + 4, -long - 4, -4), at(short + 4, long + 4, -4), at(-short - 4, long + 4, -4)]), with: .color(.black.opacity(0.4)))
        context.fill(shape([at(-short - 2.5, -long - 2.5, 0), at(short + 2.5, -long - 2.5, 0), at(short + 2.5, long + 2.5, 0), at(-short - 2.5, long + 2.5, 0)]), with: .color(Color(hex: 0xE9E2D2)))

        // The walls turned this way: each from one corner to the next, seen from outside.
        let corners = [(short, -long), (short, long), (-short, long), (-short, -long)]
        let normals = [door, stone, CGVector(dx: -door.dx, dy: -door.dy), CGVector(dx: -stone.dx, dy: -stone.dy)]
        for i in 0..<4 where normals[i].dy > 0.001 {
            let a = corners[i], b = corners[(i + 1) % 4]
            func on(_ along: Double, _ up: Double) -> CGPoint { at(a.0 + (b.0 - a.0) * along, a.1 + (b.1 - a.1) * along, up) }
            // Lit a little from the left.
            let light = 0.5 - 0.5 * normals[i].dx
            context.fill(shape([on(0, 0), on(1, 0), on(1, high), on(0, high)]), with: .color(Color(hex: 0x17191B)))
            context.fill(shape([on(0, 0), on(1, 0), on(1, high), on(0, high)]), with: .color(.white.opacity(0.1 * light)))
            context.fill(shape([on(0, high * 0.66), on(1, high * 0.66), on(1, high * 0.8), on(0, high * 0.8)]), with: .color(light > 0.5 ? Color(hex: 0xE7C271) : NameTone.gold))
            if i == 0 {
                context.fill(shape([on(0.66, high * 0.12), on(0.84, high * 0.12), on(0.84, high * 0.56), on(0.66, high * 0.56)]), with: .color(Color(hex: 0xE7C271)))
            }
        }
        let roof = shape(corners.map { at($0.0, $0.1, high) })
        context.fill(roof, with: .color(Color(hex: 0x3B4044)))
        context.stroke(roof, with: .color(Color(hex: 0x17191B)), style: StrokeStyle(lineWidth: 2.4, lineJoin: .round))
        // The golden spout over the Hijr.
        var spout = Path()
        spout.move(to: at(0, -long + 3, high))
        spout.addLine(to: at(0, -long - 5, high))
        context.stroke(spout, with: .color(Color(hex: 0xE7C271)), style: StrokeStyle(lineWidth: 2.6, lineCap: .round))
    }
}
