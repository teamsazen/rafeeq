import CoreMotion
import SwiftUI

/// The view itself, in layers as a real place has them: the sky, the mosque's far gallery, the
/// marble, and the Kaaba in the middle of its rows, those beyond it and those before it. The rows
/// are circles, everyone in them turned to the Kaaba. The gallery goes by slower than the rest as
/// you turn, and all shift a little with the tilt of the phone, so the picture has depth. All of it is placed from the heading, which it moves through smoothly.
struct QiblaScene: View, Animatable {
    /// Degrees from North; may be past 360 or below 0.
    var heading: Double
    let bearing: Double
    let facing: Bool
    let size: CGSize
    /// How far down the ground ends and the strip of directions begins.
    let horizon: CGFloat
    @State private var tilt = PhoneTilt()
    @Environment(\.palette) private var p
    @Environment(\.accessibilityReduceMotion) private var still

    nonisolated var animatableData: Double {
        get { heading }
        set { heading = newValue }
    }

    /// Degrees seen from edge to edge.
    private static let span = 112.0

    var body: some View {
        let perDegree = size.width / Self.span
        let mid = size.width / 2
        let off = gap(heading, bearing)
        let x = mid + off * perDegree
        // Nearer as you turn to it.
        let near = 1 - min(abs(off) / 60, 1)
        let ease = near * near * (3 - 2 * near)
        let full = min(size.width * 0.52, horizon * 0.5)
        let close = 0.8 + 0.2 * ease
        // The size the rows were drawn for is that of a Kaaba 194 points wide.
        let unit = full / 194
        // Level with the eye, and the gallery's foot, far off.
        let eye = horizon * 0.845 - QiblaLook.corner * unit
        let foot = eye + 23 * unit
        let look = QiblaLook(dark: p.dark)
        ZStack(alignment: .topLeading) {
            LinearGradient(colors: look.sky, startPoint: .top, endPoint: .bottom)
                .frame(height: foot)
            let far = perDegree * 0.88 * 180
            // Set so that the Kaaba, faced, stands between two minarets.
            strip(look.arcade, mirrored: true, width: far, height: far / 3, perDegree: perDegree * 0.88)
                .mask { LinearGradient(stops: [.init(color: .clear, location: 0), .init(color: .black, location: 0.3)], startPoint: .top, endPoint: .bottom) }
                .offset(x: tilt.x * 3, y: foot - far / 3 * QiblaLook.arcadeFoot + tilt.y * 3)
            strip(look.floor, width: perDegree * 120, height: horizon - foot + 12, perDegree: perDegree)
                .mask { LinearGradient(stops: [.init(color: .clear, location: 0), .init(color: .black, location: 0.08)], startPoint: .top, endPoint: .bottom) }
                .offset(y: foot - 4)
            glow(x: min(max(x, -40), size.width + 40), y: foot - full * 0.25, near: ease, look: look)
            if abs(off) * perDegree < mid + QiblaLook.rowsWide / 2 * unit + 20 {
                let kaaba = full * close, scale = unit * close
                rows(look.beyond, QiblaLook.beyond, scale: scale)
                    .offset(x: x + tilt.x * -1, y: eye)
                Image(look.kaaba)
                    .resizable()
                    .interpolation(.high)
                    .frame(width: kaaba, height: kaaba * QiblaLook.kaabaTall)
                    .background(alignment: .bottom) {
                        // What keeps it standing on the marble.
                        Ellipse()
                            .fill(.black.opacity(p.dark ? 0.5 : 0.35))
                            .frame(width: kaaba * 0.92, height: kaaba * 0.13)
                            .blur(radius: 7)
                    }
                    .position(x: x + tilt.x * -2, y: eye + QiblaLook.corner * scale - kaaba * QiblaLook.kaabaTall / 2)
                rows(look.before, QiblaLook.before, scale: scale)
                    .offset(x: x + tilt.x * -4, y: eye + tilt.y * -1.5)
            }
            HomeStyle.card
                .frame(width: size.width, height: size.height - horizon)
                .offset(y: horizon)
            QiblaTape(heading: heading, span: Self.span)
                .frame(width: size.width, height: 60)
                .offset(y: horizon + 14)
            Capsule()
                .fill(p.accent)
                .frame(width: 4, height: 34)
                .position(x: mid, y: horizon + 21)
        }
        .frame(width: size.width, height: size.height, alignment: .topLeading)
        .clipped()
        .environment(\.layoutDirection, .leftToRight)
        .accessibilityHidden(true)
        .onAppear { if !still { tilt.start() } }
        .onDisappear { tilt.stop() }
    }

    /// A picture going round and round, its middle behind the Kaaba. One whose two ends don't
    /// meet is [mirrored] every second time.
    private func strip(_ image: ImageResource, mirrored: Bool = false, width: CGFloat, height: CGFloat, perDegree: Double) -> some View {
        HStack(spacing: 0) {
            // A little over their width, so that no hairline shows where two meet.
            Image(image).resizable().frame(width: width + 1, height: height).frame(width: width)
            if mirrored { Image(image).resizable().frame(width: width + 1, height: height).scaleEffect(x: -1).frame(width: width) }
        }
        .modifier(Turning(past: (heading - bearing) * perDegree - (size.width - width) / 2, width: size.width, period: mirrored ? width * 2 : width))
        .frame(width: size.width, height: height)
    }

    /// The people of the rows, [part] being how far under the eye their picture begins and ends.
    private func rows(_ image: ImageResource, _ part: ClosedRange<Double>, scale: Double) -> some View {
        let width = QiblaLook.rowsWide * scale
        return Image(image)
            .resizable()
            .interpolation(.high)
            .frame(width: width, height: (part.upperBound - part.lowerBound) * scale)
            .offset(x: -width / 2, y: part.lowerBound * scale)
    }

    /// The light behind the Kaaba, never on it; it comes from its side while it is out of sight.
    private func glow(x: CGFloat, y: CGFloat, near: Double, look: QiblaLook) -> some View {
        let radius = 130 + 60 * near + (facing ? 40 : 0)
        return Circle()
            .fill(RadialGradient(colors: [look.light.opacity(facing ? look.lit : look.dim + 0.12 * near), look.light.opacity(0)], center: .center, startRadius: 0, endRadius: radius))
            .frame(width: radius * 2, height: radius * 2)
            .position(x: x, y: y)
            .animation(.easeOut(duration: 0.6), value: facing)
    }
}

/// The pictures and the light of the day, or of the night.
private struct QiblaLook {
    let kaaba, arcade, floor, beyond, before: ImageResource
    let sky: [Color]
    let light: Color
    let dim, lit: Double
    /// How far down its picture the gallery stands.
    static let arcadeFoot = 0.92
    /// The rows' pictures, in points at full size: how wide, and where they begin and end under the eye.
    static let rowsWide = 800.0, beyond = 10.0...70.0, before = 35.0...195.0
    /// How far under the eye the Kaaba's nearest corner stands.
    static let corner = 82.0
    /// The Kaaba's height in its picture, for a width of 1.
    static let kaabaTall = 0.732

    init(dark: Bool) {
        kaaba = dark ? .qiblaKaabaNight : .qiblaKaabaDay
        arcade = dark ? .qiblaArcadeNight : .qiblaArcadeDay
        floor = dark ? .qiblaFloorNight : .qiblaFloorDay
        beyond = dark ? .qiblaBeyondNight : .qiblaBeyondDay
        before = dark ? .qiblaBeforeNight : .qiblaBeforeDay
        sky = (dark ? [0x000B32, 0x04113C, 0x0A1A4C] : [0xA4C3E8, 0xCBDCEA, 0xF8DDB4]).map { Color(hex: $0) }
        light = Color(hex: dark ? 0xFFDC96 : 0xFFF1C8)
        dim = dark ? 0.14 : 0.35
        lit = dark ? 0.6 : 0.7
    }
}

/// How the phone leans, -1 to 1 each way from how it is usually held.
@MainActor @Observable
private final class PhoneTilt {
    private(set) var x = 0.0
    private(set) var y = 0.0
    private let motion = CMMotionManager()

    func start() {
        guard motion.isDeviceMotionAvailable, !motion.isDeviceMotionActive else { return }
        motion.deviceMotionUpdateInterval = 1.0 / 30
        motion.startDeviceMotionUpdates(to: .main) { [weak self] data, _ in
            guard let gravity = data?.gravity else { return }
            let side = gravity.x, lean = gravity.y
            MainActor.assumeIsolated { self?.take(side, lean + 0.45) }
        }
    }

    func stop() { motion.stopDeviceMotionUpdates() }

    private func take(_ side: Double, _ lean: Double) {
        let nx = x + (max(-1, min(1, side * 2)) - x) * 0.15
        let ny = y + (max(-1, min(1, lean * 2)) - y) * 0.15
        if abs(nx - x) + abs(ny - y) > 0.004 { x = nx; y = ny }
    }
}

/// A strip that comes round again every [period] points, slid [past] to the left.
private struct Turning: ViewModifier {
    let past: Double
    let width: CGFloat
    let period: CGFloat

    func body(content: Content) -> some View {
        let rest = past.truncatingRemainder(dividingBy: period)
        HStack(spacing: 0) {
            ForEach(0..<(Int((width / period).rounded(.up)) + 1), id: \.self) { _ in content.frame(width: period) }
        }
        .fixedSize(horizontal: true, vertical: false)
        .offset(x: -(rest < 0 ? rest + period : rest))
        .frame(width: width, alignment: .leading)
    }
}

/// The directions under the horizon: a tick every 5 degrees, figures every 15, N E S W, fading out
/// at both ends.
private struct QiblaTape: View {
    let heading: Double
    let span: Double

    var body: some View {
        Canvas { context, size in
            let perDegree = size.width / span
            let first = Int(((heading - span / 2) / 5).rounded(.down)) * 5
            for degree in stride(from: first, through: first + Int(span) + 10, by: 5) {
                let from = Double(degree) - heading
                let x = size.width / 2 + from * perDegree
                let d = ((degree % 360) + 360) % 360
                let cardinal = d % 90 == 0, labelled = d % 15 == 0
                let fade = max(0, 1 - pow(abs(from) / (span / 2), 3))
                var tick = Path()
                tick.move(to: CGPoint(x: x, y: 4))
                tick.addLine(to: CGPoint(x: x, y: cardinal ? 24 : labelled ? 19 : 12))
                context.stroke(tick, with: .color(.primary.opacity((cardinal ? 0.9 : labelled ? 0.5 : 0.25) * fade)), style: StrokeStyle(lineWidth: cardinal ? 2.4 : 1.5, lineCap: .round))
                guard labelled else { continue }
                let name = [0: "N", 90: "E", 180: "S", 270: "W"][d]
                let text = Text(verbatim: name ?? "\(d)")
                    .font(.system(size: cardinal ? 17 : 12, weight: cardinal ? .bold : .medium))
                    .foregroundStyle(d == 0 ? Color(hex: 0xE5534B) : Color.primary)
                var fading = context
                fading.opacity = fade * (cardinal ? 1 : 0.6)
                fading.draw(text, at: CGPoint(x: x, y: 42))
            }
        }
    }
}
