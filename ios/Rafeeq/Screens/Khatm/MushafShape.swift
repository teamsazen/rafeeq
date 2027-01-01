import SceneKit
import simd

/// How the open Mushaf bends: each leaf leaves the gutter steeply, then lies flat on the pages
/// under it. The side with more pages stands higher.
struct MushafShape: Sendable {
    static let width: Float = 0.72, height: Float = 1.0368, tilt: Float = 0.33
    /// How much of the Quran is on the right, read.
    let read: Float
    /// 1: pressed flat, to be read.
    var flat: Float = 0

    func rest(_ s: Float, left: Bool) -> Float {
        let share = left ? 1 - read : read
        let steep = (1 - 0.94 * flat) * (0.98 + 0.45 * share) * exp(-s / (0.04 + 0.072 * share))
        return left ? .pi - Self.tilt - steep : Self.tilt + steep
    }

    /// A leaf, from the gutter out. [gone] says how far each part of it is from left (0) to right (1).
    func curve(lift: Float = 0, _ gone: (Float) -> Float) -> LeafCurve {
        let n = LeafCurve.steps, d = Self.width / Float(n)
        var points: [SIMD2<Float>] = [], normals: [SIMD2<Float>] = []
        points.reserveCapacity(n + 1)
        normals.reserveCapacity(n + 1)
        var at = SIMD2<Float>.zero
        for i in 0...n {
            let s = Float(i) * d
            points.append(at + [0, min(1, s / 0.05) * lift])
            let k = gone(s / Self.width)
            let a = lerp(rest(s, left: true), rest(s, left: false), k)
            normals.append([-sin(a), cos(a)])
            at += [cos(a) * d, sin(a) * d]
        }
        return LeafCurve(points: points, normals: normals)
    }
}

struct LeafCurve {
    static let steps = 72
    let points: [SIMD2<Float>]
    /// To the left of the way out: up on a leaf that lies on the right.
    let normals: [SIMD2<Float>]

    /// One side of the leaf: its [left] page, or the right one on its back.
    func page(left: Bool) -> SCNGeometry {
        let n = Self.steps, h = MushafShape.height / 2
        var p: [SCNVector3] = [], q: [SCNVector3] = [], t: [CGPoint] = []
        for i in 0...n {
            let m = left ? -normals[i] : normals[i], u = CGFloat(i) / CGFloat(n)
            for (z, v) in [(-h, 0.0), (h, 1.0)] {
                p.append(SCNVector3(points[i].x, points[i].y, z))
                q.append(SCNVector3(m.x, m.y, 0))
                t.append(CGPoint(x: left ? 1 - u : u, y: v))
            }
        }
        return SCNGeometry(sources: [SCNGeometrySource(vertices: p), SCNGeometrySource(normals: q), SCNGeometrySource(textureCoordinates: t)],
                           elements: [left ? Self.leftOrder : Self.rightOrder])
    }

    nonisolated(unsafe) private static let rightOrder = order(flipped: false)
    nonisolated(unsafe) private static let leftOrder = order(flipped: true)

    private static func order(flipped: Bool) -> SCNGeometryElement {
        var i: [UInt16] = []
        for k in 0..<UInt16(steps) {
            let a = k * 2, b = a + 1, c = a + 2, d = a + 3
            i += flipped ? [a, c, b, c, d, b] : [a, b, c, c, b, d]
        }
        return SCNGeometryElement(indices: i, primitiveType: .triangles)
    }
}

/// A grid bent into shape; its normals come from its neighbours.
func bentSheet(_ nu: Int, _ nv: Int, flipped: Bool = false, _ f: (Float, Float) -> SIMD3<Float>) -> SCNGeometry {
    var p: [SCNVector3] = [], n: [SCNVector3] = [], t: [CGPoint] = [], i: [UInt16] = []
    let e: Float = 0.001
    for b in 0...nv {
        for a in 0...nu {
            let u = Float(a) / Float(nu), v = Float(b) / Float(nv)
            p.append(SCNVector3(f(u, v)))
            t.append(CGPoint(x: CGFloat(u), y: CGFloat(v)))
            let du = f(min(u + e, 1), v) - f(max(u - e, 0), v), dv = f(u, min(v + e, 1)) - f(u, max(v - e, 0))
            let c = simd_normalize(simd_cross(dv, du))
            n.append(SCNVector3(flipped ? -c : c))
        }
    }
    for b in 0..<nv {
        for a in 0..<nu {
            let q = UInt16(b * (nu + 1) + a), r = q + UInt16(nu + 1)
            i += flipped ? [q, q + 1, r, q + 1, r + 1, r] : [q, r, q + 1, q + 1, r, r + 1]
        }
    }
    return SCNGeometry(sources: [SCNGeometrySource(vertices: p), SCNGeometrySource(normals: n), SCNGeometrySource(textureCoordinates: t)],
                       elements: [SCNGeometryElement(indices: i, primitiveType: .triangles)])
}

func lerp(_ a: Float, _ b: Float, _ t: Float) -> Float { a + (b - a) * t }
/// How far [t] is from [a] to [b], 0...1.
func part(_ t: Float, _ a: Float, _ b: Float) -> Float { min(max((t - a) / (b - a), 0), 1) }
/// Starts and ends without a push.
func smooth(_ x: Float) -> Float { x * x * x * (x * (x * 6 - 15) + 10) }
/// Gentler at its ends, for what follows a finger.
func smoothLight(_ x: Float) -> Float { x * x * (3 - 2 * x) * 0.5 + x * 0.5 }

/// A value that follows a finger, then glides to where it was let go for, keeping its speed.
struct Glide {
    private(set) var value: Float
    var target: Float { didSet { held = false } }
    private var speed: Float = 0
    private var held = false

    init(_ value: Float) { self.value = value; target = value }

    var moving: Bool { held || value != target }

    mutating func settle(_ to: Float) { target = to; value = to; speed = 0 }
    mutating func hold(_ to: Float) { value = to; speed = 0; held = true }
    mutating func release(to: Float, speed: Float) { target = to; self.speed = speed }

    /// A spring that never passes its end, worked out exactly for any length of frame.
    mutating func step(_ dt: Float, response: Float) {
        guard !held, value != target else { return }
        let w = 2 * .pi / response, x = value - target, c = speed + w * x, e = exp(-w * dt)
        value = target + (x + c * dt) * e
        speed = (speed - w * c * dt) * e
        if abs(value - target) < 0.0004, abs(speed) < 0.004 { settle(target) }
    }
}
