import SwiftUI

/// The moon as it looks from here at a given phase: its face (scripts/moon.js) lit from the
/// sun's side, soft where the light ends. The same as the Android app's MoonPicture.kt.
@MainActor
enum MoonPicture {
    private static let radius = 150
    private static var lit: [Int: Image] = [:]

    private static let face: [UInt8] = {
        let size = radius * 2
        var bytes = [UInt8](repeating: 0, count: size * size)
        guard let picture = UIImage(resource: .moonFace).cgImage else { return bytes }
        bytes.withUnsafeMutableBytes { buffer in
            CGContext(data: buffer.baseAddress, width: size, height: size, bitsPerComponent: 8, bytesPerRow: size,
                      space: picture.colorSpace?.model == .monochrome ? picture.colorSpace! : CGColorSpaceCreateDeviceGray(), bitmapInfo: CGImageAlphaInfo.none.rawValue)?
                .draw(picture, in: CGRect(x: 0, y: 0, width: size, height: size))
        }
        return bytes
    }()

    /// At [phase], from 0 (new) through .5 (full) to 1; [small] at half the size, for a small moon or one that is turning.
    static func at(_ phase: Double, small: Bool) -> Image? {
        let step = Int((phase * 240).rounded())
        let key = step * 2 + (small ? 1 : 0)
        if let ready = lit[key] { return ready }
        guard let made = draw(Float(step) / 240, skip: small ? 2 : 1) else { return nil }
        if lit.count > 40 { lit.removeAll() }
        lit[key] = made
        return made
    }

    private static func draw(_ phase: Float, skip: Int) -> Image? {
        let size = radius * 2 / skip, reach = Float(radius), turn = 2 * Float.pi * phase
        let sunX = sin(turn), sunZ = -cos(turn)
        var out = [UInt8](repeating: 0, count: size * size * 4)
        face.withUnsafeBufferPointer { face in
            out.withUnsafeMutableBufferPointer { out in
                for j in 0..<size {
                    let y = ((Float(j) + 0.5) * Float(skip) - reach) / (reach - 1)
                    for i in 0..<size {
                        let x = ((Float(i) + 0.5) * Float(skip) - reach) / (reach - 1)
                        let r = x * x + y * y
                        if r > 1.02 { continue }
                        let z = max(0, 1 - r).squareRoot()
                        let sun = x * sunX * 0.995 - y * 0.1 * sunX + z * sunZ
                        var light: Float = 0
                        if sun > 0 {
                            let t = min(sun / 0.09, 1)
                            light = min(sun / (sun + z * 0.9 + 0.06) * 1.95 * t * t * (3 - 2 * t), 1.12)
                        }
                        let v = Float(face[j * skip * radius * 2 + i * skip]) / 200 * light + 0.03
                        let edge = min(max((1 - r.squareRoot()) * reach / Float(skip) * 0.9 + 0.4, 0), 1)
                        let alpha = edge * min(max(v * 7 - 0.12, 0.05), 1)
                        let at = (j * size + i) * 4
                        out[at] = UInt8(min(v * 258, 255) * alpha)
                        out[at + 1] = UInt8(min(v * 248 + 2, 255) * alpha)
                        out[at + 2] = UInt8(min(v * 225 + 8, 255) * alpha)
                        out[at + 3] = UInt8(255 * alpha)
                    }
                }
            }
        }
        guard let data = CGDataProvider(data: Data(out) as CFData), let space = CGColorSpace(name: CGColorSpace.sRGB),
              let image = CGImage(width: size, height: size, bitsPerComponent: 8, bitsPerPixel: 32, bytesPerRow: size * 4, space: space,
                                  bitmapInfo: CGBitmapInfo(rawValue: CGImageAlphaInfo.premultipliedLast.rawValue), provider: data, decode: nil, shouldInterpolate: true, intent: .defaultIntent)
        else { return nil }
        return Image(decorative: image, scale: 1)
    }
}
