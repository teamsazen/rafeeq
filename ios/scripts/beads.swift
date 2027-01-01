// Makes the tasbih's beads, for both apps: five of each stone in a row, no two alike, then their
// shadow. Run from the repo root on a Mac, after changing a stone (needs cwebp):
//   swiftc -O -parse-as-library ios/scripts/beads.swift -o /tmp/beads && /tmp/beads android/app/src/main/assets/beads
import AppKit
import simd

enum BeadStone: String, CaseIterable {
    case amber, jade, lapis, carnelian, turquoise, tiger, rose, pearl, onyx, olive

    var cut: BeadCut {
        switch self {
        case .onyx:
            BeadCut(glow: 0.04, inner: BeadRGB(0x8C8CA0), gloss: 130, shine: 1) { p, s in
                let shift = ((s * 3.1).truncatingRemainder(dividingBy: 1) - 0.5) * 0.9
                let line = p.y * 0.92 + p.x * 0.38 + (BeadNoise.layered(p + [s, 0, 0]) - 0.5) * 0.35 + shift
                return BeadRGB(0x1D1D24).mixed(BeadRGB(0xD9D2C6), BeadNoise.smooth(0.05, 0.02, abs(line)) * 0.85)
            }
        case .jade:
            BeadCut(glow: 0.42, inner: BeadRGB(0x8FE3B4), gloss: 70, shine: 0.85) { p, s in
                BeadRGB(0x1E7F55).mixed(BeadRGB(0x79C79D), pow(BeadNoise.layered(p * 1.7 + [s, 0, 0]), 1.4))
            }
        case .amber:
            BeadCut(glow: 0.95, inner: BeadRGB(0xFFB43A), gloss: 90, shine: 0.95) { p, s in
                let cloud = BeadNoise.layered(p * 1.5 + [s, 0, s])
                let fleck = BeadNoise.smooth(0.70, 0.80, BeadNoise.layered(p * 6 + [s, 0, 0]))
                return BeadRGB(0xB24A05).mixed(BeadRGB(0xF09A1E), cloud).mixed(BeadRGB(0xFFE09A), fleck * 0.55)
            }
        case .carnelian:
            BeadCut(glow: 0.7, inner: BeadRGB(0xFF6A3A), gloss: 90, shine: 0.9) { p, s in
                let band = 0.5 + 0.5 * sin((p.y * 1.2 + p.x * 0.5 + BeadNoise.layered(p + [s, 0, 0]) * 1.6) * 7 + s)
                return BeadRGB(0x97200E).mixed(BeadRGB(0xD84A26), band * 0.75)
            }
        case .turquoise:
            BeadCut(glow: 0.08, inner: BeadRGB(0x9AF0EA), gloss: 45, shine: 0.6) { p, s in
                let vein = BeadNoise.smooth(0.035, 0.008, abs(BeadNoise.layered(p * 1.9 + [s, 0, s]) - 0.5))
                return BeadRGB(0x139A9C).mixed(BeadRGB(0x4CC7C2), BeadNoise.layered(p * 2.4 + [0, s, 0])).mixed(BeadRGB(0x3F2A1C), vein * 0.8)
            }
        case .tiger:
            // Silky bands that catch the light across the bead.
            BeadCut(glow: 0.45, inner: BeadRGB(0xE8A23C), gloss: 80, shine: 0.9) { p, s in
                let band = 0.5 + 0.5 * sin((p.x * 1.1 + p.y * 0.35 + BeadNoise.layered(p * 1.3 + [s, 0, 0]) * 0.9) * 13 + s)
                let eye = exp(-pow((p.x * 0.5 + p.y * 0.86 + 0.1) * 2.6, 2))
                return BeadRGB(0x3E1F0A).mixed(BeadRGB(0xB9741F), band).mixed(BeadRGB(0xF3C566), eye * (0.25 + 0.45 * band))
            }
        case .olive:
            BeadCut(glow: 0, inner: BeadRGB(0), gloss: 16, shine: 0.22) { p, s in
                let warp = BeadNoise.layered(p * [1.1, 0.5, 1.1] + [s, 0, 0]) * 1.3
                let ring = 0.5 + 0.5 * sin((hypot(p.x + 0.7, p.z - 0.3) + warp) * 16)
                let pore = BeadNoise.layered(p * [11, 2.2, 11] + [s, 0, 0])
                return BeadRGB(0x7E5126).mixed(BeadRGB(0xD3A663), ring).mixed(BeadRGB(0x55330F), BeadNoise.smooth(0.62, 0.78, pore) * 0.5)
            }
        case .rose:
            BeadCut(glow: 0.5, inner: BeadRGB(0xFFD9E2), gloss: 80, shine: 0.85) { p, s in
                BeadRGB(0xD0708B).mixed(BeadRGB(0xF7C6D2), pow(BeadNoise.layered(p * 1.6 + [s, 0, 0]), 1.2))
            }
        case .pearl:
            // A faint rose and green that move over the cream.
            BeadCut(glow: 0.3, inner: BeadRGB(0xFFF4E6), gloss: 34, shine: 0.62) { p, s in
                let sheen = BeadNoise.layered(p * 1.2 + [s, s, 0])
                return BeadRGB(0xE9DDC9).mixed(BeadRGB(0xF3D9D6), BeadNoise.smooth(0.35, 0.85, sheen)).mixed(BeadRGB(0xD6E4DC), BeadNoise.smooth(0.55, 0.05, sheen) * 0.8)
            }
        case .lapis:
            BeadCut(glow: 0.1, inner: BeadRGB(0x6F8DF2), gloss: 60, shine: 0.75) { p, s in
                let blue = BeadRGB(0x142A8C).mixed(BeadRGB(0x3E63D8), BeadNoise.layered(p * 2.2 + [s, 0, 0]))
                let calcite = BeadNoise.smooth(0.66, 0.8, BeadNoise.layered(p * 2.8 + [0, s, 0]))
                let gold = BeadNoise.smooth(0.72, 0.78, BeadNoise.layered(p * 9 + [s, 0, 0]))
                return blue.mixed(BeadRGB(0xB9C6EE), calcite * 0.5).mixed(BeadRGB(0xE9C35B), gold)
            }
        }
    }
}

/// How a stone looks inside: its pattern, glow and polish.
struct BeadCut {
    let glow: Float
    let inner: BeadRGB
    let gloss: Float
    let shine: Float
    let pattern: (_ p: SIMD3<Float>, _ seed: Float) -> BeadRGB
}

/// A plain colour that can be mixed, in sRGB from 0 to 1.
struct BeadRGB {
    let value: SIMD3<Float>

    init(_ hex: Int) { value = SIMD3(Float(hex >> 16 & 255), Float(hex >> 8 & 255), Float(hex & 255)) / 255 }
    private init(value: SIMD3<Float>) { self.value = value }

    func mixed(_ other: BeadRGB, _ amount: Float) -> BeadRGB {
        BeadRGB(value: value + (other.value - value) * min(max(amount, 0), 1))
    }
}

enum BeadNoise {
    /// Layered value noise, roughly 0 to 1 and centred on 0.5.
    static func layered(_ p: SIMD3<Float>) -> Float {
        let v = value(p) * 0.55 + value(p * 2.1) * 0.29 + value(p * 4.3) * 0.16
        return min(max((v - 0.5) * 1.5 + 0.5, 0), 1)
    }

    static func smooth(_ from: Float, _ to: Float, _ v: Float) -> Float {
        let t = min(max((v - from) / (to - from), 0), 1)
        return t * t * (3 - 2 * t)
    }

    private static func value(_ p: SIMD3<Float>) -> Float {
        let base = floor(p), f = p - base
        let t = f * f * (3 - 2 * f)
        let cell = SIMD3<Int32>(base)
        func row(_ j: Int32, _ k: Int32) -> Float {
            let a = hash(cell &+ [0, j, k])
            return a + (hash(cell &+ [1, j, k]) - a) * t.x
        }
        func face(_ k: Int32) -> Float {
            let a = row(0, k)
            return a + (row(1, k) - a) * t.y
        }
        let near = face(0)
        return near + (face(1) - near) * t.z
    }

    private static func hash(_ c: SIMD3<Int32>) -> Float {
        var h = UInt32(bitPattern: c.x &* 374_761_393 &+ c.y &* 668_265_263 &+ c.z &* 1_274_126_177)
        h = (h ^ (h >> 13)) &* 1_103_515_245
        return Float((h ^ (h >> 16)) & 0xFFFF) / 65535
    }
}

/// Shades beads pixel by pixel: a lit sphere with a stone's pattern inside.
enum BeadPainter {
    static let size = 264
    static let variants = 5
    // Light from the upper left, and the halfway vector towards the viewer.
    static let light = SIMD3<Float>(-0.46, -0.62, 0.635)
    static let half = SIMD3<Float>(-0.254, -0.343, 0.904)

    static func bead(_ cut: BeadCut, seed: Float) -> CGImage? {
        let radius = Float(size) / 2 - 1.5, center = Float(size - 1) / 2
        return image { x, y in
            let nx = (Float(x) - center) / radius, ny = (Float(y) - center) / radius
            let distance = nx * nx + ny * ny
            let edge = min(max((1 - distance.squareRoot()) * radius + 0.5, 0), 1)
            guard edge > 0 else { return .zero }
            let normal = SIMD3(nx, ny, max(0, 1 - distance).squareRoot())
            let wrap = min(max(dot(normal, light) * 0.5 + 0.5, 0), 1)
            let rim = pow(1 - normal.z, 3)
            let flat = nx * light.x + ny * light.y
            let inside = pow(max(0, -flat), 1.6) * (0.35 + 0.65 * normal.z)
            let gloss = pow(max(0, dot(normal, half)), cut.gloss) * cut.shine
            // A soft window reflected on the upper left.
            let wx = nx * 0.8 - ny * 0.6 + 0.02, wy = nx * 0.6 + ny * 0.8 + 0.62
            let window = BeadNoise.smooth(0.2, 0.12, abs(wx)) * BeadNoise.smooth(0.13, 0.06, abs(wy)) * cut.shine * 0.35
            // Light thrown back up from below keeps the dark side round.
            let bounce = pow(max(0, ny * 0.8 + nx * 0.35), 3) * rim * 0.35
            var color = cut.pattern(normal, seed).value * (0.26 + 0.92 * pow(wrap, 1.5)) * (1 - 0.42 * rim)
            color += cut.inner.value * cut.glow * inside
            color += rim * 0.10 + bounce
            color += gloss + window
            return SIMD4(simd_clamp(color, .zero, .one) * edge, edge)
        }
    }

    static func shadow() -> CGImage? {
        let center = Float(size - 1) / 2
        return image { x, y in
            let a = min(max(1 - hypot(Float(x) - center, Float(y) - center) / center, 0), 1)
            return SIMD4(0, 0, 0, a * a * (3 - 2 * a))
        }
    }

    /// An image from premultiplied colours.
    static func image(_ pixel: (Int, Int) -> SIMD4<Float>) -> CGImage? {
        var bytes = [UInt8](repeating: 0, count: size * size * 4)
        for y in 0..<size {
            for x in 0..<size {
                let color = pixel(x, y) * 255, start = (y * size + x) * 4
                for channel in 0..<4 { bytes[start + channel] = UInt8(color[channel]) }
            }
        }
        guard let provider = CGDataProvider(data: Data(bytes) as CFData), let space = CGColorSpace(name: CGColorSpace.sRGB) else { return nil }
        return CGImage(
            width: size, height: size, bitsPerComponent: 8, bitsPerPixel: 32, bytesPerRow: size * 4, space: space,
            bitmapInfo: CGBitmapInfo(rawValue: CGImageAlphaInfo.premultipliedLast.rawValue),
            provider: provider, decode: nil, shouldInterpolate: true, intent: .defaultIntent
        )
    }
}

@main
enum Beads {
    static func main() throws {
        let folder = URL(fileURLWithPath: CommandLine.arguments[1])
        try FileManager.default.createDirectory(at: folder, withIntermediateDirectories: true)
        let size = BeadPainter.size, variants = BeadPainter.variants
        for (place, stone) in BeadStone.allCases.enumerated() {
            let cells = (0..<variants).map { BeadPainter.bead(stone.cut, seed: 155 + Float(place) * 31 + Float($0) * 9.7) } + [BeadPainter.shadow()]
            let row = CGContext(
                data: nil, width: size * cells.count, height: size, bitsPerComponent: 8, bytesPerRow: 0,
                space: CGColorSpace(name: CGColorSpace.sRGB)!, bitmapInfo: CGImageAlphaInfo.premultipliedLast.rawValue
            )!
            for (i, cell) in cells.enumerated() { row.draw(cell!, in: CGRect(x: i * size, y: 0, width: size, height: size)) }
            let png = FileManager.default.temporaryDirectory.appending(path: "\(stone.rawValue).png")
            try NSBitmapImageRep(cgImage: row.makeImage()!).representation(using: .png, properties: [:])!.write(to: png)
            let webp = Process()
            webp.executableURL = URL(fileURLWithPath: "/usr/bin/env")
            webp.arguments = ["cwebp", "-quiet", "-q", "90", "-m", "6", png.path, "-o", folder.appending(path: "\(stone.rawValue).webp").path]
            try webp.run()
            webp.waitUntilExit()
        }
    }
}
