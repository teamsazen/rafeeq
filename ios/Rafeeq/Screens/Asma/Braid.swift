import SwiftUI
import UIKit

/// The braid round a page, [edge] in from its sides: two crossing waves of gold along a band that
/// rounds the corners, a dot in each loop and a star in each corner's. The ayah's picture is
/// drawn with it too.
struct Braid {
    let edge: CGFloat
    let band: CGFloat
    /// What it is written on inside, unless the braid is drawn on a page.
    var paper: Color?

    /// The edge of a braid that is a card's own: nothing of the card shows outside it.
    static func flush(_ band: CGFloat) -> CGFloat { band / 2 + 0.6 }

    func draw(_ on: CGContext, size: CGSize, tone: NameTone) {
        let frame = CGRect(origin: .zero, size: size).insetBy(dx: edge, dy: edge)
        guard frame.width > band * 4, frame.height > band * 4 else { return }
        let gold = UIColor(NameTone.gold).cgColor, round = band * 1.7
        func box(_ out: CGFloat) -> CGPath {
            CGPath(roundedRect: frame.insetBy(dx: -out, dy: -out), cornerWidth: round + out, cornerHeight: round + out, transform: nil)
        }
        func line(_ out: CGFloat, _ color: CGColor, _ width: CGFloat) {
            on.setStrokeColor(color)
            on.setLineWidth(width)
            on.addPath(box(out))
            on.strokePath()
        }
        for color in [paper, tone.tint].compactMap(\.self) {
            on.setFillColor(UIColor(color).cgColor)
            on.addPath(box(0))
            on.fillPath()
        }
        line(0, UIColor(tone.band).cgColor, band)
        let waves = CGMutablePath(), dots = CGMutablePath()
        for y in [frame.minY, frame.maxY] { side(CGPoint(x: frame.minX + round, y: y), frame.width - 2 * round, down: false, waves, dots) }
        for x in [frame.minX, frame.maxX] { side(CGPoint(x: x, y: frame.minY + round), frame.height - 2 * round, down: true, waves, dots) }
        let inner = frame.insetBy(dx: round, dy: round)
        corner(CGPoint(x: inner.minX, y: inner.minY), round, from: 180, waves, dots)
        corner(CGPoint(x: inner.maxX, y: inner.minY), round, from: 270, waves, dots)
        corner(CGPoint(x: inner.maxX, y: inner.maxY), round, from: 0, waves, dots)
        corner(CGPoint(x: inner.minX, y: inner.maxY), round, from: 90, waves, dots)
        on.setStrokeColor(gold)
        on.setLineWidth(1.2)
        on.addPath(waves)
        on.strokePath()
        on.setFillColor(gold)
        on.addPath(dots)
        on.fillPath()
        for (out, width) in [(band / 2, 1.2), (-band / 2, 1.2), (-band / 2 - 4, 0.6)] { line(out, gold, width) }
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

    /// A corner is one loop, bent about [c] from the angle [from], and a star in it.
    private func corner(_ c: CGPoint, _ round: CGFloat, from: CGFloat, _ waves: CGMutablePath, _ dots: CGMutablePath) {
        func at(_ t: CGFloat, _ off: CGFloat) -> CGPoint {
            let a = (from + 90 * t) * .pi / 180
            return CGPoint(x: c.x + (round + off) * cos(a), y: c.y + (round + off) * sin(a))
        }
        for way in [1, -1] as [CGFloat] {
            waves.addLines(between: (0...14).map { at(CGFloat($0) / 14, way * band * 0.36 * sin(.pi * CGFloat($0) / 14)) })
        }
        let star = at(0.5, 0)
        dots.addLines(between: (0..<8).map { i in
            let r = band * (i % 2 == 0 ? 0.3 : 0.1), a = CGFloat(i) * .pi / 4
            return CGPoint(x: star.x + r * sin(a), y: star.y - r * cos(a))
        })
        dots.closeSubpath()
    }
}
