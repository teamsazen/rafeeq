import CoreGraphics
import CoreImage
import UIKit

/// What a shape is painted with: one colour, or a gradient over a box.
struct ShareShade {
    let pour: (CGContext) -> Void

    /// Stops are places from 0 to 1 with their colours; the gradient runs from the box's top left
    /// to [right] and [down] of it.
    static func linear(_ box: CGRect, _ right: CGFloat, _ down: CGFloat, _ stops: [(CGFloat, CGColor)]) -> ShareShade {
        let gradient = gradient(stops)
        return ShareShade {
            $0.drawLinearGradient(gradient, start: box.origin, end: CGPoint(x: box.minX + right * box.width, y: box.minY + down * box.height),
                                  options: [.drawsBeforeStartLocation, .drawsAfterEndLocation])
        }
    }

    static func oval(_ x: CGFloat, _ y: CGFloat, _ rx: CGFloat, _ ry: CGFloat, _ stops: [(CGFloat, CGColor)]) -> ShareShade {
        let gradient = gradient(stops)
        return ShareShade {
            $0.saveGState()
            $0.translateBy(x: x, y: y)
            $0.scaleBy(x: rx, y: ry)
            $0.drawRadialGradient(gradient, startCenter: .zero, startRadius: 0, endCenter: .zero, endRadius: 1, options: .drawsAfterEndLocation)
            $0.restoreGState()
        }
    }

    private static func gradient(_ stops: [(CGFloat, CGColor)]) -> CGGradient {
        CGGradient(colorsSpace: CGColorSpace(name: CGColorSpace.sRGB), colors: stops.map(\.1) as CFArray, locations: stops.map(\.0))!
    }
}

/// Paints on a canvas of [size] units, its top left at the origin, that is [scale] pixels to a unit.
struct ShareBrush {
    let on: CGContext
    let size: CGSize
    let scale: CGFloat

    var all: CGRect { CGRect(origin: .zero, size: size) }

    /// A canvas [px] wide, with what [draw] puts on it.
    static func picture(_ size: CGSize, px: Int, _ draw: (ShareBrush) -> Void) -> CGImage? {
        let scale = CGFloat(px) / size.width
        let high = Int((size.height * scale).rounded())
        guard let on = CGContext(data: nil, width: px, height: high, bitsPerComponent: 8, bytesPerRow: 0, space: CGColorSpace(name: CGColorSpace.sRGB)!,
                                 bitmapInfo: CGImageAlphaInfo.premultipliedFirst.rawValue | CGBitmapInfo.byteOrder32Little.rawValue) else { return nil }
        on.translateBy(x: 0, y: CGFloat(high))
        on.scaleBy(x: scale, y: -scale)
        on.interpolationQuality = .high
        draw(ShareBrush(on: on, size: size, scale: scale))
        return on.makeImage()
    }

    // MARK: Shapes

    func fill(_ path: CGPath, _ color: CGColor) {
        on.setFillColor(color)
        on.addPath(path)
        on.fillPath()
    }

    func fill(_ path: CGPath, _ shade: ShareShade) {
        on.saveGState()
        on.addPath(path)
        on.clip()
        shade.pour(on)
        on.restoreGState()
    }

    func fill(_ color: CGColor) {
        on.setFillColor(color)
        on.fill(all)
    }

    func line(_ path: CGPath, _ color: CGColor, _ width: CGFloat) {
        on.setStrokeColor(color)
        on.setLineWidth(width)
        on.setLineJoin(.round)
        on.addPath(path)
        on.strokePath()
    }

    func line(_ path: CGPath, _ shade: ShareShade, _ width: CGFloat, strength: CGFloat = 1) {
        layer(strength) {
            line(path, shareColor(0), width)
            on.setBlendMode(.sourceIn)
            shade.pour(on)
        }
    }

    func dot(_ x: CGFloat, _ y: CGFloat, _ r: CGFloat, _ color: CGColor) {
        on.setFillColor(color)
        on.fillEllipse(in: CGRect(x: x - r, y: y - r, width: 2 * r, height: 2 * r))
    }

    func ring(_ x: CGFloat, _ y: CGFloat, _ r: CGFloat, _ color: CGColor, _ width: CGFloat) {
        line(CGPath(ellipseIn: CGRect(x: x - r, y: y - r, width: 2 * r, height: 2 * r), transform: nil), color, width)
    }

    func image(_ image: CGImage) {
        on.saveGState()
        on.translateBy(x: 0, y: size.height)
        on.scaleBy(x: 1, y: -1)
        on.draw(image, in: all)
        on.restoreGState()
    }

    // MARK: Layers

    func layer(_ alpha: CGFloat = 1, _ draw: () -> Void) {
        on.saveGState()
        on.setAlpha(alpha)
        on.beginTransparencyLayer(auxiliaryInfo: nil)
        draw()
        on.endTransparencyLayer()
        on.restoreGState()
    }

    /// Within a [layer]: keeps what is drawn as strongly as [shade], or takes it away.
    func keep(_ shade: ShareShade, out: Bool = false, box: CGRect? = nil) {
        on.saveGState()
        on.clip(to: box ?? all)
        on.setBlendMode(out ? .destinationOut : .destinationIn)
        shade.pour(on)
        on.restoreGState()
    }

    /// What [draw] puts down casts a shadow, [down] below it. Shadows go by pixels, not by the canvas's units.
    func shadow(_ down: CGFloat, _ soft: CGFloat, _ color: CGColor, _ draw: () -> Void) {
        on.saveGState()
        on.setShadow(offset: CGSize(width: 0, height: -down * scale), blur: soft * 1.155 * scale, color: color)
        on.beginTransparencyLayer(auxiliaryInfo: nil)
        draw()
        on.endTransparencyLayer()
        on.restoreGState()
    }

    // MARK: Paper

    func grain(_ strength: CGFloat) {
        guard let tile = Self.grainTile else { return }
        on.saveGState()
        on.setAlpha(strength)
        on.draw(tile, in: CGRect(x: 0, y: 0, width: tile.width, height: tile.height), byTiling: true)
        on.restoreGState()
    }

    /// Shared by the pictures drawn at the same time.
    private static let grainTile = Bundle.main.path(forResource: "wall_grain", ofType: "webp").flatMap(UIImage.init(contentsOfFile:))?.cgImage
    private static let blurrer = CIContext()

    /// [image] out of focus, by [sigma] of its own pixels.
    static func blurred(_ image: CGImage, _ sigma: CGFloat) -> CGImage? {
        let source = CIImage(cgImage: image)
        return blurrer.createCGImage(source.clampedToExtent().applyingGaussianBlur(sigma: sigma), from: source.extent)
    }
}

extension CGMutablePath {
    func star(_ x: CGFloat, _ y: CGFloat, _ r: CGFloat, inner: CGFloat = 0.7654, points: Int = 8) {
        for i in 0..<points * 2 {
            let a = CGFloat(i) * .pi / CGFloat(points), far = i % 2 == 1 ? r * inner : r
            let at = CGPoint(x: x + far * cos(a), y: y + far * sin(a))
            if i == 0 { move(to: at) } else { addLine(to: at) }
        }
        closeSubpath()
    }

    /// A petal pointing along [a], from [from] to [to] of ([x], [y]).
    func petal(_ x: CGFloat, _ y: CGFloat, _ a: CGFloat, _ from: CGFloat, _ to: CGFloat, _ wide: CGFloat) {
        let c = cos(a), s = sin(a)
        func at(_ r: CGFloat, _ o: CGFloat) -> CGPoint { CGPoint(x: x + c * r - s * o, y: y + s * r + c * o) }
        let m = from + (to - from) * 0.55, n = from + (m - from) * 0.4
        move(to: at(from, 0))
        addCurve(to: at(to, 0), control1: at(n, wide), control2: at(m, wide * 1.15))
        addCurve(to: at(from, 0), control1: at(m, -wide * 1.15), control2: at(n, -wide))
        closeSubpath()
    }

    func petals(_ x: CGFloat, _ y: CGFloat, _ count: Int, _ from: CGFloat, _ to: CGFloat, _ wide: CGFloat, turn: CGFloat = 0) {
        for i in 0..<count { petal(x, y, turn + CGFloat(i) * 2 * .pi / CGFloat(count), from, to, wide) }
    }
}

func sharePath(_ draw: (CGMutablePath) -> Void) -> CGMutablePath {
    let path = CGMutablePath()
    draw(path)
    return path
}
