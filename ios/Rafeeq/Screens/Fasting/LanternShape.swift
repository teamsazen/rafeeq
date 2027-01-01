import SceneKit
import SwiftUI
import UIKit
import simd

/// A six sided brass lantern, hung by its ring at the origin and a little under one measure tall:
/// its metal and its glass apart, as each has its own look.
@MainActor
enum LanternShape {
    private static let top: Float = -0.375, bottom: Float = -0.72, wide: Float = 0.2, narrow: Float = 0.158

    static let metal: SCNGeometry = {
        var m = Mesh()
        m.turn([(0.0, -0.1), (0.028, -0.11), (0.022, -0.15), (0.06, -0.175), (0.12, -0.215), (0.19, -0.3), (0.238, -0.335), (0.238, -0.362), (0.205, top)])
        m.turn([(0.165, bottom), (0.196, -0.736), (0.196, -0.764), (0.11, -0.8), (0.045, -0.82), (0.03, -0.85), (0.034, -0.872), (0, -0.91)])
        // The ring it hangs by.
        let around = 24, pipe = 8
        func ring(_ a: Int, _ b: Int) -> (at: SIMD3<Float>, out: SIMD3<Float>) {
            let u = Float(a) * 2 * .pi / Float(around), v = Float(b) * 2 * .pi / Float(pipe)
            let out = SIMD3(cos(u) * cos(v), sin(u) * cos(v), sin(v))
            return (SIMD3(cos(u) * 0.05, sin(u) * 0.05 - 0.052, 0) + out * 0.012, out)
        }
        for a in 0..<around { for b in 0..<pipe {
            let its = [ring(a, b), ring(a + 1, b), ring(a, b + 1), ring(a + 1, b + 1)]
            m.quad(its.map(\.at), its.map(\.out))
        } }
        // A post along each corner of the glass.
        for i in 0..<6 {
            let a = corner(i), out = SIMD3(cos(a), 0, sin(a)), side = SIMD3(-sin(a), 0, cos(a)), w: Float = 0.013
            let from = out * wide + SIMD3(0, top, 0), to = out * narrow + SIMD3(0, bottom, 0)
            for (d, e) in [(out, side), (side, out), (-side, out)] {
                m.quad([from + (d - e) * w, from + (d + e) * w, to + (d - e) * w, to + (d + e) * w], Array(repeating: d, count: 4))
            }
        }
        return m.geometry
    }()

    /// Triangles gathered into one shape, each turned to face the way its normals do.
    private struct Mesh {
        var p: [SIMD3<Float>] = [], n: [SIMD3<Float>] = [], i: [UInt16] = []

        mutating func quad(_ at: [SIMD3<Float>], _ out: [SIMD3<Float>]) {
            let q = UInt16(p.count)
            p += at
            n += out
            for t in [[0, 1, 2], [1, 3, 2]] {
                let faces = simd_cross(at[t[1]] - at[t[0]], at[t[2]] - at[t[0]])
                i += (simd_dot(faces, out[t[0]]) >= 0 ? t : [t[0], t[2], t[1]]).map { q + UInt16($0) }
            }
        }

        /// A line turned about the middle, flat sided, each side its own.
        @MainActor mutating func turn(_ line: [(r: Float, y: Float)]) {
            for k in 0..<6 {
                let a = corner(k), b = corner(k + 1), m = (a + b) / 2
                for j in 0..<line.count - 1 {
                    let u = line[j], v = line[j + 1], d = SIMD2(v.r - u.r, v.y - u.y)
                    let its = [(a, u), (b, u), (a, v), (b, v)].map { SIMD3(cos($0.0) * $0.1.r, $0.1.y, sin($0.0) * $0.1.r) }
                    quad(its, Array(repeating: simd_normalize(SIMD3(cos(m) * -d.y, d.x, sin(m) * -d.y)), count: 4))
                }
            }
        }

        @MainActor var geometry: SCNGeometry {
            SCNGeometry(sources: [SCNGeometrySource(vertices: p.map { SCNVector3($0.x, $0.y, $0.z) }), SCNGeometrySource(normals: n.map { SCNVector3($0.x, $0.y, $0.z) })],
                        elements: [SCNGeometryElement(indices: i, primitiveType: .triangles)])
        }
    }

    /// Six panes, each with the whole picture of a pane on it.
    static let glass: SCNGeometry = {
        var p: [SCNVector3] = [], n: [SCNVector3] = [], t: [CGPoint] = [], i: [UInt16] = []
        for k in 0..<6 {
            let a = corner(k), b = corner(k + 1), m = (a + b) / 2, q = UInt16(p.count)
            for (angle, u) in [(a, 0.0), (b, 1.0)] {
                for (r, y, v) in [(wide, top, 0.0), (narrow, bottom, 1.0)] {
                    p.append(SCNVector3(cos(angle) * r * 0.985, y, sin(angle) * r * 0.985))
                    n.append(SCNVector3(cos(m), -0.1, sin(m)))
                    t.append(CGPoint(x: u, y: v))
                }
            }
            i += [q, q + 2, q + 1, q + 1, q + 2, q + 3]
        }
        return SCNGeometry(sources: [SCNGeometrySource(vertices: p), SCNGeometrySource(normals: n), SCNGeometrySource(textureCoordinates: t)],
                           elements: [SCNGeometryElement(indices: i, primitiveType: .triangles)])
    }()

    /// One pane faces the front.
    private static func corner(_ i: Int) -> Float { Float(i) * .pi / 3 + .pi / 3 }

    /// A pane with the flame behind it, seen through a cut screen of stars.
    static let lit: UIImage = pane { c, size in
        let warm = CGGradient(colorsSpace: nil, colors: [UIColor(red: 1, green: 0.985, blue: 0.93, alpha: 1), UIColor(red: 1, green: 0.87, blue: 0.62, alpha: 1), UIColor(red: 0.93, green: 0.6, blue: 0.28, alpha: 1), UIColor(red: 0.6, green: 0.3, blue: 0.12, alpha: 1)].map(\.cgColor) as CFArray, locations: [0, 0.3, 0.75, 1])!
        let at = CGPoint(x: size.width / 2, y: size.height * 0.6)
        c.drawRadialGradient(warm, startCenter: at, startRadius: 0, endCenter: at, endRadius: size.height * 0.68, options: .drawsAfterEndLocation)
    }

    /// The same pane with no flame.
    static let dark: UIImage = pane { c, size in
        let cold = CGGradient(colorsSpace: nil, colors: [UIColor(red: 0.34, green: 0.42, blue: 0.58, alpha: 1), UIColor(red: 0.14, green: 0.19, blue: 0.32, alpha: 1)].map(\.cgColor) as CFArray, locations: [0, 1])!
        c.drawLinearGradient(cold, start: .zero, end: CGPoint(x: size.width, y: size.height), options: [])
    }

    private static func pane(_ light: (CGContext, CGSize) -> Void) -> UIImage {
        let size = CGSize(width: 192, height: 320), f = UIGraphicsImageRendererFormat()
        f.scale = 1
        f.opaque = true
        return UIGraphicsImageRenderer(size: size, format: f).image { its in
            let c = its.cgContext
            light(c, size)
            c.setStrokeColor(UIColor(red: 0.2, green: 0.1, blue: 0.03, alpha: 0.92).cgColor)
            c.setLineWidth(7)
            c.setLineJoin(.miter)
            // An arch, and under it stars joined to one another.
            let arch = UIBezierPath()
            arch.move(to: CGPoint(x: 14, y: 306))
            arch.addLine(to: CGPoint(x: 14, y: 110))
            arch.addCurve(to: CGPoint(x: 96, y: 18), controlPoint1: CGPoint(x: 14, y: 62), controlPoint2: CGPoint(x: 70, y: 48))
            arch.addCurve(to: CGPoint(x: 178, y: 110), controlPoint1: CGPoint(x: 122, y: 48), controlPoint2: CGPoint(x: 178, y: 62))
            arch.addLine(to: CGPoint(x: 178, y: 306))
            arch.close()
            c.addPath(arch.cgPath)
            c.strokePath()
            c.addPath(arch.cgPath)
            c.clip()
            c.setLineWidth(4.5)
            for x in [CGFloat(96), 14, 178] {
                for y in stride(from: CGFloat(18), through: 330, by: 96) {
                    for turn in [CGFloat(0), .pi / 4] {
                        c.saveGState()
                        c.translateBy(x: x, y: y + (x == 96 ? 48 : 0))
                        c.rotate(by: turn)
                        c.stroke(CGRect(x: -27, y: -27, width: 54, height: 54))
                        c.restoreGState()
                    }
                }
            }
        }
    }
}

/// Where the lanterns hang on the screen, in points: [columns] to a cord, one cord over another.
struct LanternPlace: Equatable {
    static let columns = 6
    /// Points to one measure of the scene, across from one to the next, and down.
    var scale: CGFloat = 60, across: CGFloat = 62, down: CGFloat = 80
    var area = CGRect(x: 0, y: 160, width: 390, height: 400)
    var rows = 5

    init() {}

    init(area: CGRect, count: Int) {
        self.area = area
        rows = (count + Self.columns - 1) / Self.columns
        across = min((area.width - 12) / CGFloat(Self.columns), 118)
        down = min(area.height / CGFloat(rows), across * 1.5)
        // A lantern and its number fill their row.
        scale = min(across / 0.92, down / 1.27)
    }

    /// The point lantern [i] hangs from; the first is at the right in Urdu.
    func hook(_ i: Int, rtl: Bool) -> CGPoint {
        let c = i % Self.columns, r = i / Self.columns, mid = CGFloat(Self.columns - 1) / 2, x = (CGFloat(c) - mid) * across
        let top = area.midY - down * CGFloat(rows) / 2
        return CGPoint(x: area.midX + (rtl ? -x : x), y: top + CGFloat(r) * down + sag(x) * scale)
    }

    /// How far a cord hangs down at [x] from its middle, in the scene's measure.
    func sag(_ x: CGFloat) -> CGFloat { 0.03 + 0.15 * (1 - pow(x / (across * 3.4), 2)) }
}
