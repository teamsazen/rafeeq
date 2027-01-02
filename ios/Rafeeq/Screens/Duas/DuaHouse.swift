import SwiftUI

/*
 * The house of duas. Its pictures were all taken by one camera without perspective, so going into
 * a room is only a matter of moving and enlarging them: the room's own picture then lies exactly
 * on the house's. Places are in the units the house was built in, from the middle of its picture,
 * up being more. The same measures are in the Android app.
 */

/// A picture of the house: where its middle is, how wide it is, and its height for its width.
struct HouseView: Sendable {
    let at: CGPoint
    let wide: CGFloat
    let tall: CGFloat
    private let picture: String

    init(_ x: CGFloat, _ y: CGFloat, _ wide: CGFloat, _ picture: String, tall: CGFloat = 1080 / 1170) {
        at = CGPoint(x: x, y: y)
        self.wide = wide
        self.tall = tall
        self.picture = picture
    }

    func picture(_ dark: Bool) -> String { picture + (dark ? "_night" : "_day") }
}

enum DuaHouse {
    /// How much of the house's picture a phone is wide, and how tall the house is with air around it.
    static let wide: CGFloat = 5.75
    static let tall: CGFloat = 6.9
    static let middle = CGPoint(x: 0, y: -0.08)

    static let whole = HouseView(0, 0, 9.008, "house", tall: 1740 / 1880)
    static let car = HouseView(0.7699, -2.7953, 2.0125, "car", tall: 300 / 420)
    static let door = HouseView(-0.9251, -1.6859, 0.8, "door", tall: 560 / 440)
    /// From shut to open.
    static let doors = 8

    /// By a part's scene.
    static let rooms = [
        "home": HouseView(-0.8206, -1.6669, 1.95, "home"), "food": HouseView(1.0523, -1.8204, 1.95, "food"),
        "wudu": HouseView(-0.8206, -0.19, 1.95, "wudu"), "knowledge": HouseView(1.0523, -0.3435, 1.95, "knowledge"),
        "sleep": HouseView(-0.8206, 1.2869, 1.95, "sleep"), "prayer": HouseView(1.0523, 1.1334, 1.95, "prayer"),
        "roof": HouseView(0.0193, 2.5043, 3.6, "roof"), "travel": HouseView(0.7699, -2.6333, 2.2, "travel"), "garden": HouseView(-2.2977, -0.9265, 2.6, "garden"),
    ]

    /// Where the names of the rooms stand, by part.
    static let labels = [
        "sleep": CGPoint(x: -1.135, y: 0.99), "prayer": CGPoint(x: 0.84, y: 0.93), "wudu": CGPoint(x: -1.135, y: -0.51), "knowledge": CGPoint(x: 0.87, y: -0.63),
        "home": CGPoint(x: -1.135, y: -2.07), "food": CGPoint(x: 0.87, y: -2.16), "travel": CGPoint(x: 0.74, y: -3.25), "rain": CGPoint(x: 0.07, y: 2.76),
    ]

    /// The ground the house's picture ends in.
    static func ground(_ dark: Bool) -> Color { Color(hex: dark ? 0x263C46 : 0xCFD5C3) }

    nonisolated static func picture(_ name: String) async -> UIImage? {
        await Task.detached(priority: .userInitiated) {
            guard let url = Bundle.main.url(forResource: name, withExtension: "webp", subdirectory: "duas"), let image = UIImage(contentsOfFile: url.path) else { return nil as UIImage? }
            return image.preparingForDisplay() ?? image
        }.value
    }
}

/// Where the house is on the screen: [scale] points to a unit, its middle at ([x], [y]).
struct HousePlace: Equatable {
    var scale: CGFloat
    var x: CGFloat
    var y: CGFloat

    init(scale: CGFloat, x: CGFloat, y: CGFloat) {
        self.scale = scale
        self.x = x
        self.y = y
    }

    /// [view] with its middle at ([x], [y]).
    init(on view: CGPoint, scale: CGFloat, x: CGFloat, y: CGFloat) {
        self.init(scale: scale, x: x - view.x * scale, y: y + view.y * scale)
    }

    func at(_ p: CGPoint) -> CGPoint { CGPoint(x: x + p.x * scale, y: y - p.y * scale) }

    /// On the way to [to], [part] of it gone: straight towards one point, as a camera would.
    func towards(_ to: HousePlace, _ part: CGFloat) -> HousePlace {
        guard part > 0 else { return self }
        let s = scale * pow(to.scale / scale, part)
        let k = to.scale == scale ? part : (s - scale) / (to.scale - scale)
        return HousePlace(scale: s, x: x + (to.x - x) * k, y: y + (to.y - y) * k)
    }
}

/// The pictures of a theme: the house and its car at once, a room's when it is gone into.
@MainActor @Observable
final class HousePictures {
    private(set) var dark: Bool?
    private(set) var house: UIImage?
    private(set) var car: UIImage?
    private(set) var room: (scene: String, picture: UIImage)?
    private(set) var door: [UIImage] = []

    func load(dark: Bool) async {
        guard self.dark != dark else { return }
        async let car = DuaHouse.picture(DuaHouse.car.picture(dark))
        async let house = DuaHouse.picture(DuaHouse.whole.picture(dark))
        let both = await (car, house)
        guard !Task.isCancelled else { return }
        self.dark = dark
        (self.car, self.house) = both
        door = []
        if let scene = room?.scene { room = nil; await enter(scene) }
    }

    func enter(_ scene: String) async {
        guard let dark, let view = DuaHouse.rooms[scene] else { return }
        if room?.scene != scene, let picture = await DuaHouse.picture(view.picture(dark)) { room = (scene, picture) }
        if scene == "home", door.isEmpty {
            var frames: [UIImage] = []
            for i in 0..<DuaHouse.doors { if let frame = await DuaHouse.picture("\(DuaHouse.door.picture(dark))_\(i)") { frames.append(frame) } }
            if frames.count == DuaHouse.doors { door = frames }
        }
    }
}

/// The house as the camera sees it. [near] is how far it has gone into the room of [scene], [drive]
/// how far the car has come, [open] how far the front door is open.
struct House: View, Animatable {
    let pictures: HousePictures
    let scene: String?
    let from: HousePlace
    let to: HousePlace?
    var near: CGFloat
    var drive: CGFloat
    var open: CGFloat

    nonisolated var animatableData: AnimatablePair<CGFloat, AnimatablePair<CGFloat, CGFloat>> {
        get { .init(near, .init(drive, open)) }
        set { (near, drive, open) = (newValue.first, newValue.second.first, newValue.second.second) }
    }

    var body: some View {
        let place = to.map { from.towards($0, near) } ?? from
        // A metre of the street goes a little down the screen as well.
        let away = (1 - drive) * -5.6
        ZStack(alignment: .topLeading) {
            if let house = pictures.house { draw(DuaHouse.whole, house, place, from.scale) }
            if let car = pictures.car { draw(DuaHouse.car, car, place, from.scale, by: CGPoint(x: away * 0.9654, y: away * -0.0791)) }
            if let room = pictures.room, room.scene == scene, let to, let view = DuaHouse.rooms[room.scene] {
                let p = min(max((near - 0.3) / 0.5, 0), 1), clear = p * p * (3 - 2 * p)
                draw(view, room.picture, place, to.scale).opacity(clear)
                if room.scene == "home", pictures.door.count == DuaHouse.doors, open > 0 {
                    let at = open * CGFloat(DuaHouse.doors - 1), frame = min(Int(at), DuaHouse.doors - 2)
                    draw(DuaHouse.door, pictures.door[frame], place, to.scale).opacity(clear)
                    draw(DuaHouse.door, pictures.door[frame + 1], place, to.scale).opacity(clear * (at - CGFloat(frame)))
                }
            }
        }
        .frame(minWidth: 0, maxWidth: .infinity, minHeight: 0, maxHeight: .infinity, alignment: .topLeading)
        // A picture is not mirrored with the writing.
        .environment(\.layoutDirection, .leftToRight)
        .accessibilityHidden(true)
    }

    /// Laid out once at [own] scale; only moved and enlarged from there.
    private func draw(_ view: HouseView, _ picture: UIImage, _ place: HousePlace, _ own: CGFloat, by: CGPoint = .zero) -> some View {
        let middle = place.at(CGPoint(x: view.at.x + by.x, y: view.at.y + by.y))
        let w = view.wide * own, h = w * view.tall
        return Image(uiImage: picture).resizable().interpolation(.high)
            .frame(width: w, height: h)
            .scaleEffect(place.scale / own)
            .offset(x: middle.x - w / 2, y: middle.y - h / 2)
    }
}

/// Rain over the roof.
struct Rain: View {
    let dark: Bool

    private struct Drop { let x, start, speed, long, clear: Double }
    private static let drops: [Drop] = {
        var seed: UInt64 = 7
        func next() -> Double { seed = seed &* 6364136223846793005 &+ 1442695040888963407; return Double(seed >> 33) / Double(1 << 31) }
        return (0..<70).map { _ in Drop(x: next() * 1.2, start: next(), speed: 0.8 + next() * 0.7, long: 0.05 + next() * 0.05, clear: 0.25 + next() * 0.5) }
    }()

    var body: some View {
        TimelineView(.animation) { time in
            let t = time.date.timeIntervalSinceReferenceDate
            Canvas { on, size in
                for d in Self.drops {
                    let y = (d.start + t * d.speed).truncatingRemainder(dividingBy: 1) * 1.2 - 0.1, x = (d.x - y * 0.12) * size.width
                    var line = Path()
                    line.move(to: CGPoint(x: x, y: y * size.height))
                    line.addLine(to: CGPoint(x: x - d.long * 0.12 * size.width, y: (y + d.long) * size.height))
                    on.stroke(line, with: .color(Color(hex: dark ? 0xBFD6E6 : 0x5E8796, opacity: d.clear)), style: StrokeStyle(lineWidth: 1.3, lineCap: .round))
                }
            }
        }
        .allowsHitTesting(false)
        .accessibilityHidden(true)
    }
}
