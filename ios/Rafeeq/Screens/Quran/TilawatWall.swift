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
}

/// Light through a mosque's carved screen, lying across the wall and moving over it very slowly
/// while the recitation runs. It keeps away from the middle, where the ayah is read.
struct TilawatWall: View {
    let tone: WallTone
    let moving: Bool
    @State private var sun = SunPath()

    private static func picture(_ name: String) -> UIImage {
        Bundle.main.path(forResource: name, ofType: "webp").flatMap(UIImage.init(contentsOfFile:)) ?? UIImage()
    }

    private static let jali = picture("jali_light")
    private static let grain = picture("wall_grain")
    /// How far the light reaches past the wall's edges, so that it can move.
    private static let reach: CGFloat = 45

    var body: some View {
        GeometryReader { room in
            let size = room.size
            ZStack {
                LinearGradient(stops: [.init(color: tone.wall[0], location: 0), .init(color: tone.wall[1], location: 0.57), .init(color: tone.wall[2], location: 1)],
                               startPoint: UnitPoint(x: 0.35, y: 0), endPoint: UnitPoint(x: 0.65, y: 1))
                // The light is soft and slow: twenty frames a second are plenty for it.
                TimelineView(.animation(minimumInterval: 1 / 20, paused: !moving)) { context in
                    let way = sun.way(at: context.date, moving: moving)
                    Image(uiImage: Self.jali)
                        .resizable()
                        .renderingMode(.template)
                        .scaledToFill()
                        .frame(width: size.width + 2 * Self.reach, height: size.height + 2 * Self.reach)
                        .foregroundStyle(tone.light.opacity(tone.strength))
                        .offset(x: -30 * way, y: 16 * way)
                }
                .frame(width: size.width, height: size.height)
                .mask { shade(size) }
                Image(uiImage: Self.grain).resizable(resizingMode: .tile).opacity(tone.grain)
            }
            .frame(width: size.width, height: size.height)
            .clipped()
        }
        .environment(\.layoutDirection, .leftToRight)
        .accessibilityHidden(true)
    }

    /// Full at the top left where the light comes in, gone at the foot, and thin behind the ayah.
    private func shade(_ size: CGSize) -> some View {
        LinearGradient(stops: [.init(color: .black, location: 0), .init(color: .black.opacity(0.62), location: 0.42),
                               .init(color: .black.opacity(0.12), location: 0.8), .init(color: .clear, location: 1)],
                       startPoint: UnitPoint(x: 0.1, y: 0), endPoint: UnitPoint(x: 0.7, y: 1))
            .overlay {
                EllipticalGradient(stops: [.init(color: .black, location: 0), .init(color: .black.opacity(0.86), location: 0.62), .init(color: .clear, location: 1)],
                                   center: .center, startRadiusFraction: 0, endRadiusFraction: 0.5)
                    .frame(width: size.width * 1.25, height: size.height * 0.68)
                    .position(x: size.width / 2, y: size.height * 0.44)
                    .blendMode(.destinationOut)
            }
            .compositingGroup()
    }
}

/// How far the light has come: there and back every two minutes, counting only the time it moved.
private final class SunPath {
    private var gone: TimeInterval = 0
    private var last: Date?

    func way(at now: Date, moving: Bool) -> CGFloat {
        if moving, let last { gone += min(max(now.timeIntervalSince(last), 0), 0.2) }
        last = moving ? now : nil
        return sin(gone / 120 * 2 * .pi)
    }
}
