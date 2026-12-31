import SwiftUI

/// The Tilawat screen's colours: a sandstone wall in the sun, or by moonlight in the dark theme.
struct WallTone {
    let wall: [Color]
    let light: Color
    let strength: Double
    let grain: Double
    let ink: Color
    let quiet: Color
    /// The round buttons at the top.
    let button: Color
    let accent: Color
    let onAccent: Color
    let band: Color

    static let sun = WallTone(
        wall: [Color(hex: 0xF3DDBB), Color(hex: 0xE4C294), Color(hex: 0xCFA56F)], light: Color(hex: 0xFFF6DC), strength: 0.9, grain: 0.75,
        ink: Color(hex: 0x3B2611), quiet: Color(hex: 0x3B2611).opacity(0.72), button: Color(hex: 0xFFFAEB).opacity(0.6),
        accent: Color(hex: 0x7A4A12), onAccent: Color(hex: 0xFFF3DC), band: Color(hex: 0x0F5E59))
    static let moon = WallTone(
        wall: [Color(hex: 0x1A2230), Color(hex: 0x10151F), Color(hex: 0x0A0E15)], light: Color(hex: 0x8FA9D6), strength: 0.36, grain: 0.35,
        ink: Color(hex: 0xFFF1D2), quiet: Color(hex: 0xFFF1D2).opacity(0.64), button: .white.opacity(0.12),
        accent: NameTone.gold, onAccent: Color(hex: 0x1A1406), band: Color(hex: 0x0B3B38))
    /// The first run's welcome: the dark green of the names, in both themes.
    static let welcome = WallTone(
        wall: [Color(hex: 0x1C6A62), Color(hex: 0x0D433F), Color(hex: 0x07302D)], light: Color(hex: 0xBFE3D6), strength: 0.5, grain: 0.3,
        ink: HomeStyle.cream, quiet: HomeStyle.cream.opacity(0.8), button: .white.opacity(0.12),
        accent: Color(hex: 0xF1D9A2), onAccent: Color(hex: 0x0B3B38), band: Color(hex: 0x0B3B38))
}

/// Light through a mosque's carved screen, lying across the wall and moving over it slowly,
/// without a beginning or an end. It keeps away from the middle, where the ayah is read.
struct TilawatWall: View {
    let tone: WallTone
    let moving: Bool

    private static let grain = UIImage.inBundle("wall_grain")

    var body: some View {
        ZStack {
            LinearGradient(stops: [.init(color: tone.wall[0], location: 0), .init(color: tone.wall[1], location: 0.57), .init(color: tone.wall[2], location: 1)],
                           startPoint: UnitPoint(x: 0.35, y: 0), endPoint: UnitPoint(x: 0.65, y: 1))
            JaliLight(color: UIColor(tone.light.opacity(tone.strength)), moving: moving)
            Image(uiImage: Self.grain).resizable(resizingMode: .tile).opacity(tone.grain)
        }
        .environment(\.layoutDirection, .leftToRight)
        .accessibilityHidden(true)
    }
}

private extension UIImage {
    static func inBundle(_ name: String) -> UIImage {
        Bundle.main.path(forResource: name, ofType: "webp").flatMap(UIImage.init(contentsOfFile:)) ?? UIImage()
    }
}

/// The light itself. Core Animation moves it, on every frame the screen has (120 a second where it
/// can), so nothing the app does meanwhile makes it stutter.
private struct JaliLight: UIViewRepresentable {
    let color: UIColor
    let moving: Bool

    func makeUIView(context: Context) -> JaliLightView { JaliLightView() }

    func updateUIView(_ view: JaliLightView, context: Context) {
        view.light.tintColor = color
        view.moving = moving
    }
}

private final class JaliLightView: UIView {
    private static let jali = UIImage.inBundle("jali_light").withRenderingMode(.alwaysTemplate)
    /// The pattern lies exactly on itself after this step of the picture, which takes the light [round] seconds.
    private static let step = CGSize(width: 78, height: 27)
    private static let round: CFTimeInterval = 16

    let light = UIImageView(image: jali)
    private let shade = CALayer()
    private var laidOut = CGSize.zero
    var moving = false { didSet { if moving != oldValue { move() } } }

    override init(frame: CGRect) {
        super.init(frame: frame)
        isUserInteractionEnabled = false
        clipsToBounds = true
        addSubview(light)
        layer.mask = shade
    }

    required init?(coder: NSCoder) { nil }

    override func layoutSubviews() {
        super.layoutSubviews()
        guard bounds.size != laidOut, bounds.width > 0, bounds.height > 0 else { return }
        laidOut = bounds.size
        // Large enough to cover the wall all the way along its step.
        let picture = Self.jali.size, step = Self.step
        let grow = max(bounds.width / (picture.width - step.width), bounds.height / (picture.height - step.height))
        light.frame = CGRect(x: -step.width * grow, y: -step.height * grow, width: picture.width * grow, height: picture.height * grow)
        CATransaction.begin()
        CATransaction.setDisableActions(true)
        shade.frame = bounds
        shade.contents = Self.shade(bounds.size)
        CATransaction.commit()
        move()
    }

    override func didMoveToWindow() {
        super.didMoveToWindow()
        if window != nil { move() }
    }

    private func move() {
        light.layer.removeAnimation(forKey: "drift")
        guard moving, laidOut != .zero else { return }
        let drift = CABasicAnimation(keyPath: "transform.translation")
        drift.fromValue = CGSize.zero
        drift.toValue = CGSize(width: -light.frame.minX, height: -light.frame.minY)
        drift.duration = Self.round
        drift.repeatCount = .infinity
        drift.isRemovedOnCompletion = false
        // Counted from one moment for good, so that it carries on where it was if it is set again.
        drift.beginTime = 1
        drift.preferredFrameRateRange = CAFrameRateRange(minimum: 60, maximum: 120, preferred: 120)
        light.layer.add(drift, forKey: "drift")
    }

    /// Full at the top left where the light comes in, gone at the foot, and thin behind the ayah.
    /// Soft all over, so a small picture of it does.
    private static func shade(_ size: CGSize) -> CGImage? {
        let format = UIGraphicsImageRendererFormat()
        format.scale = 0.5
        return UIGraphicsImageRenderer(size: size, format: format).image { context in
            let on = context.cgContext, rgb = CGColorSpaceCreateDeviceRGB()
            func fade(_ stops: [(CGFloat, CGFloat)]) -> CGGradient? {
                CGGradient(colorsSpace: rgb, colors: stops.map { UIColor(white: 0, alpha: $0.1).cgColor } as CFArray, locations: stops.map(\.0))
            }
            if let across = fade([(0, 1), (0.42, 0.62), (0.8, 0.12), (1, 0)]) {
                on.drawLinearGradient(across, start: CGPoint(x: size.width * 0.1, y: 0), end: CGPoint(x: size.width * 0.7, y: size.height), options: [.drawsBeforeStartLocation, .drawsAfterEndLocation])
            }
            if let quiet = fade([(0, 1), (0.62, 0.86), (1, 0)]) {
                on.setBlendMode(.destinationOut)
                on.translateBy(x: size.width / 2, y: size.height * 0.44)
                on.scaleBy(x: size.width * 0.625, y: size.height * 0.34)
                on.drawRadialGradient(quiet, startCenter: .zero, startRadius: 0, endCenter: .zero, endRadius: 1, options: [])
            }
        }.cgImage
    }
}
