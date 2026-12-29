import SwiftUI

/// The name of the day as dust: every grain has its place in the name and its place in the cloud.
struct NameDust: Sendable {
    private struct Grain {
        let at: CGPoint
        let cloud: CGPoint
        let phase: CGFloat
        let pace: CGFloat
        let late: CGFloat
    }

    private static let steps = 10
    private let grains: [Grain]

    /// Grains from all over the ink of [name], drawn on a card [width] wide.
    init(_ name: Path, width: CGFloat) {
        let w = Int(width) * 2, h = Int(NameMotion.card) * 2
        var pixels = [UInt8](repeating: 0, count: w * h)
        pixels.withUnsafeMutableBytes { bytes in
            guard let context = CGContext(data: bytes.baseAddress, width: w, height: h, bitsPerComponent: 8, bytesPerRow: w,
                                          space: CGColorSpaceCreateDeviceGray(), bitmapInfo: CGImageAlphaInfo.none.rawValue) else { return }
            context.translateBy(x: 0, y: CGFloat(h))
            context.scaleBy(x: 2, y: -2)
            context.setFillColor(gray: 1, alpha: 1)
            context.addPath(name.cgPath)
            context.fillPath()
        }
        let inked = pixels.indices.filter { pixels[$0] > 140 }
        let box = name.boundingRect
        let across = min(150, box.width / 2 + 30), down = min(74, box.height / 2 + 8)
        grains = inked.isEmpty ? [] : (0..<2600).map { _ in
            let at = inked.randomElement()!
            let angle = CGFloat.random(in: 0..<2 * .pi)
            let out = sqrt(CGFloat.random(in: 0...1)) * (0.93 + 0.07 * sin(angle * 3 + 1))
            return Grain(
                at: CGPoint(x: CGFloat(at % w) / 2 + .random(in: 0...0.5), y: CGFloat(at / w) / 2 + .random(in: 0...0.5)),
                cloud: CGPoint(x: width / 2 + cos(angle) * out * across, y: NameMotion.middle + sin(angle) * out * down),
                phase: .random(in: 0..<2 * .pi), pace: .random(in: 0.6...1.9), late: .random(in: 0...0.22)
            )
        }
    }

    @MainActor
    func draw(_ context: GraphicsContext, _ motion: NameMotion, _ color: Color) {
        let radius = motion.parted, gathering = motion.gathering
        guard gathering || !motion.waves.isEmpty || radius > 1 else { return }
        let t = motion.clock, since = motion.since
        let born = min(max(motion.age / 0.5, 0), 1)
        let fading = 1 - NameMotion.easeInOut((since - 0.95) / 0.5)
        // Drawn in lots of one strength each, the odd grains a little larger.
        var lots = [Path](repeating: Path(), count: Self.steps)
        for (i, grain) in grains.enumerated() {
            var at = grain.at
            var strength: CGFloat = 0
            if gathering {
                let far = hypot(grain.cloud.x - motion.origin.x, grain.cloud.y - motion.origin.y)
                let k = NameMotion.easeInOut((since - grain.late - far / 420) / 0.85)
                let from = CGPoint(x: grain.cloud.x + sin(t * grain.pace * 1.7 + grain.phase) * 7, y: grain.cloud.y + cos(t * grain.pace * 1.5 + grain.phase * 2) * 6)
                let dx = grain.at.x - from.x, dy = grain.at.y - from.y
                let length = max(hypot(dx, dy), 1), arc = sin(k * .pi) * 16
                at = CGPoint(x: from.x + dx * k - dy / length * arc, y: from.y + dy * k + dx / length * arc)
                strength = born * (0.35 + 0.65 * abs(sin(t * grain.pace * 2.2 + grain.phase))) * (1 - k) + 0.95 * k
                strength *= fading
            } else {
                if radius > 1 {
                    let dx = grain.at.x - motion.finger.x, dy = grain.at.y - motion.finger.y
                    let d = hypot(dx, dy)
                    if d < radius {
                        let m = 1 - d / radius, z = m * m * (3 - 2 * m)
                        let ux = dx / max(d, 1), uy = dy / max(d, 1)
                        at.x += ux * z * 20 + sin(t * grain.pace * 3 + grain.phase) * 9 * z - uy * z * 9
                        at.y += uy * z * 20 + cos(t * grain.pace * 2.7 + grain.phase) * 9 * z + ux * z * 9
                        strength = min(1, m * 2.6) * 0.95
                    }
                }
                for wave in motion.waves {
                    let dx = grain.at.x - wave.at.x, dy = grain.at.y - wave.at.y
                    let d = max(hypot(dx, dy), 1), u = t - wave.start - d / 520
                    if u > 0 && u < 0.6 {
                        let m = sin(u / 0.6 * .pi)
                        at.x += dx / d * m * 11 + sin(grain.phase * 3) * m * 5
                        at.y += dy / d * m * 11 + cos(grain.phase * 5) * m * 5
                        strength = max(strength, m * 0.8)
                    }
                }
            }
            if strength < 0.04 { continue }
            let r = i % 2 == 0 ? 0.62 : 0.9
            lots[min(Int(strength * CGFloat(Self.steps)), Self.steps - 1)].addEllipse(in: CGRect(x: at.x - r, y: at.y - r, width: 2 * r, height: 2 * r))
        }
        for (i, lot) in lots.enumerated() where !lot.isEmpty {
            context.fill(lot, with: .color(color.opacity((Double(i) + 0.5) / Double(Self.steps))))
        }
    }
}
