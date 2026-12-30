import SwiftUI
import UIKit

/// The braid itself: two crossing waves of gold along a band, a dot in each loop and a star at
/// each corner. The ayah's picture is drawn with it too.
struct Braid {
    let edge: CGFloat
    let band: CGFloat

    func draw(_ on: CGContext, size: CGSize, tone: NameTone) {
        let frame = CGRect(origin: .zero, size: size).insetBy(dx: edge, dy: edge)
        guard frame.width > band, frame.height > band else { return }
        let gold = UIColor(NameTone.gold).cgColor, ground = UIColor(tone.band).cgColor
        func line(_ box: CGRect, _ color: CGColor, _ width: CGFloat) {
            on.setStrokeColor(color)
            on.stroke(box, width: width)
        }
        on.setFillColor(UIColor(tone.tint).cgColor)
        on.fill(frame)
        line(frame, ground, band)
        let waves = CGMutablePath(), dots = CGMutablePath()
        for y in [frame.minY, frame.maxY] { side(CGPoint(x: frame.minX, y: y), frame.width, down: false, waves, dots) }
        for x in [frame.minX, frame.maxX] { side(CGPoint(x: x, y: frame.minY), frame.height, down: true, waves, dots) }
        on.setStrokeColor(gold)
        on.setLineWidth(1.2)
        on.addPath(waves)
        on.strokePath()
        on.setFillColor(gold)
        on.addPath(dots)
        on.fillPath()
        for (out, width) in [(band / 2, 1.2), (-band / 2, 1.2), (-band / 2 - 4, 0.6)] { line(frame.insetBy(dx: -out, dy: -out), gold, width) }
        let box = band * 1.24
        for at in [CGPoint(x: frame.minX, y: frame.minY), CGPoint(x: frame.maxX, y: frame.minY), CGPoint(x: frame.minX, y: frame.maxY), CGPoint(x: frame.maxX, y: frame.maxY)] {
            let corner = CGRect(x: at.x - box / 2, y: at.y - box / 2, width: box, height: box)
            on.setFillColor(ground)
            on.fill(corner)
            line(corner, gold, 1)
            on.setFillColor(gold)
            on.addLines(between: Self.star.map { CGPoint(x: at.x + $0.x, y: at.y + $0.y) })
            on.fillPath()
        }
    }

    private func side(_ from: CGPoint, _ length: CGFloat, down: Bool, _ waves: CGMutablePath, _ dots: CGMutablePath) {
        let loops = max(1, Int((length / 26).rounded()))
        let step = length / CGFloat(loops)
        func at(_ along: CGFloat, _ off: CGFloat) -> CGPoint {
            down ? CGPoint(x: from.x + off, y: from.y + along) : CGPoint(x: from.x + along, y: from.y + off)
        }
        for phase in 0...1 {
            waves.move(to: from)
            for i in 0..<loops {
                let swing = band * 0.36 * 1.3 * ((i + phase) % 2 == 1 ? 1 : -1), n = CGFloat(i)
                waves.addCurve(to: at(step * (n + 1), 0), control1: at(step * (n + 0.32), swing), control2: at(step * (n + 0.68), swing))
            }
        }
        for i in 0..<loops {
            let dot = at(step * (CGFloat(i) + 0.5), 0)
            dots.addEllipse(in: CGRect(x: dot.x - 1.5, y: dot.y - 1.5, width: 3, height: 3))
        }
    }

    private static let star: [CGPoint] = {
        let far = 6.5, near = 1.9
        return [(0, -far), (near, -near), (far, 0), (near, near), (0, far), (-near, near), (-far, 0), (-near, -near)].map { CGPoint(x: $0.0, y: $0.1) }
    }()
}
