import CoreMotion
import SceneKit
import UIKit
import simd

/// What one lantern shows.
struct LanternState: Hashable, Sendable {
    enum Kind: Sendable { case lit, dark, toCome }
    var kind: Kind
    var chosen: Bool
}

/// A Ramadan's lanterns on their cords in the night, one for each day: lit for a fast kept. They
/// hang as real ones do, and swing when the phone is leaned or one of them is touched.
///
/// The scene is changed only from SceneKit's own thread, in [renderer]; what the screen asks for
/// waits under [lock] until the next frame.
final class LanternStage: NSObject, SCNSceneRendererDelegate, @unchecked Sendable {
    let scene = SCNScene()
    let camera = SCNNode()
    @MainActor var onReady: (() -> Void)?
    /// A lantern has caught light, or gone out.
    @MainActor var onLight: ((Bool) -> Void)?

    private final class Hung {
        let node = SCNNode(), body = SCNNode(), number = SCNNode(geometry: SCNPlane(width: 0.5, height: 0.25))
        let metal: SCNMaterial, glass: SCNMaterial
        var state = LanternState(kind: .toCome, chosen: false)
        /// How brightly it burns, and how near it is (not yet to come).
        var burn: Float = 0, near: Float = 0, out: Float = 0
        var wait: Float = 0, age: Float = 9
        var shade: CGFloat = -1
        var swing = SIMD2<Float>.zero, speed = SIMD2<Float>.zero
        init(metal: SCNMaterial, glass: SCNMaterial) { self.metal = metal; self.glass = glass }
    }

    private let lock = NSLock()
    private var asked: [(LanternStage) -> Void] = []
    private var hung: [Hung] = []
    private var cords: [SCNNode] = []
    private let sky = SCNNode(geometry: SCNPlane(width: 1, height: 1))
    private let string = SCNMaterial()
    private var place = LanternPlace(), size = CGSize(width: 390, height: 844), rtl = false
    private var shown = false
    private var now: TimeInterval?, clock: Float = 0
    /// The lantern being looked at closely, and for how long still.
    private var looked: Int?, looking: Float = 0
    private var zoom = Glide(0)
    private let motion = CMMotionManager()
    private var lean = SIMD2<Float>.zero, level: SIMD2<Float>?

    @MainActor
    init(room: URL) {
        super.init()
        scene.lightingEnvironment.contents = room
        scene.lightingEnvironment.intensity = 1.1
        scene.background.contents = UIColor(red: 0.035, green: 0.06, blue: 0.15, alpha: 1)
        sky.simdPosition.z = -4
        sky.geometry?.firstMaterial?.lightingModel = .constant
        scene.rootNode.addChildNode(sky)
        string.lightingModel = .constant
        string.diffuse.contents = UIColor(red: 0.5, green: 0.42, blue: 0.32, alpha: 1)
        let moon = SCNLight(), at = SCNNode()
        moon.type = .directional
        moon.color = UIColor(red: 0.8, green: 0.88, blue: 1, alpha: 1)
        moon.intensity = 420
        at.light = moon
        at.simdPosition = [-3, 4, 5]
        at.simdLook(at: .zero, up: [0, 1, 0], localFront: [0, 0, -1])
        scene.rootNode.addChildNode(at)
        for _ in 0..<30 {
            let brass = SCNMaterial(), glass = SCNMaterial()
            brass.lightingModel = .physicallyBased
            brass.diffuse.contents = UIColor(red: 0.74, green: 0.57, blue: 0.36, alpha: 1)
            brass.metalness.contents = 0.95
            brass.roughness.contents = 0.38
            brass.emission.contents = UIColor(red: 0.9, green: 0.5, blue: 0.2, alpha: 1)
            brass.emission.intensity = 0
            glass.lightingModel = .physicallyBased
            glass.diffuse.contents = LanternShape.dark
            glass.metalness.contents = 0.0
            glass.roughness.contents = 0.12
            glass.emission.contents = LanternShape.lit
            glass.emission.intensity = 0
            for its in [glass.diffuse, glass.emission] { its.mipFilter = .linear; its.maxAnisotropy = 4 }
            let h = Hung(metal: brass, glass: glass)
            for (shape, m) in [(LanternShape.metal, brass), (LanternShape.glass, glass)] {
                let g = shape.copy() as! SCNGeometry
                g.materials = [m]
                h.body.addChildNode(SCNNode(geometry: g))
            }
            h.node.addChildNode(h.body)
            h.number.simdPosition = [0, -1.05, 0.1]
            h.number.geometry?.firstMaterial?.lightingModel = .constant
            h.number.geometry?.firstMaterial?.blendMode = .alpha
            h.number.geometry?.firstMaterial?.writesToDepthBuffer = false
            h.node.addChildNode(h.number)
            h.node.isHidden = true
            scene.rootNode.addChildNode(h.node)
            hung.append(h)
        }
        let c = SCNCamera()
        c.projectionDirection = .vertical
        c.fieldOfView = 24
        c.zNear = 0.5
        c.zFar = 80
        c.wantsHDR = true
        c.wantsExposureAdaptation = false
        c.bloomIntensity = 0
        camera.camera = c
        scene.rootNode.addChildNode(camera)
    }

    // ---------- What the screen asks for ----------

    private func tell(_ its: @escaping (LanternStage) -> Void) {
        lock.lock()
        asked.append(its)
        lock.unlock()
    }

    /// The screen's [size], where the lanterns hang on it, and the night behind them.
    func fit(_ size: CGSize, _ place: LanternPlace, rtl: Bool, sky: UIImage?) {
        tell {
            $0.size = size
            $0.place = place
            $0.rtl = rtl
            if let sky { $0.sky.geometry?.firstMaterial?.diffuse.contents = sky }
            $0.hang()
        }
    }

    /// Shows [its], a lantern each, with their [numbers]. At first they are simply there; after
    /// that what changes catches light or goes out, one after another if [wave].
    func show(_ its: [LanternState], numbers: [UIImage], wave: Bool, moving: Bool) {
        tell { stage in
            var late: Float = 0
            for (i, h) in stage.hung.enumerated() {
                h.node.isHidden = i >= its.count
                guard i < its.count else { continue }
                h.number.geometry?.firstMaterial?.diffuse.contents = numbers[i]
                let was = h.state
                h.state = its[i]
                if !stage.shown || !moving {
                    h.burn = its[i].kind == .lit ? 1 : 0
                    h.near = its[i].kind == .toCome ? 0 : 1
                    h.out = its[i].chosen ? 1 : 0
                } else if was.kind != its[i].kind, wave {
                    h.wait = late
                    late += 0.035
                }
            }
            if !stage.shown {
                stage.shown = true
                Task { @MainActor in stage.onReady?() }
            }
        }
    }

    /// Leans in to lantern [i] while it catches light.
    func lookAt(_ i: Int) { tell { $0.looked = i; $0.looking = 1.25; $0.zoom.target = 1 } }
    /// Lantern [i] is touched.
    func nudge(_ i: Int, _ hard: Float = 1) { tell { if $0.hung.indices.contains(i) { $0.hung[i].speed += [1.5 * hard, 1.1 * hard] } } }

    func lively(_ on: Bool) {
        guard motion.isDeviceMotionAvailable else { return }
        if on { motion.deviceMotionUpdateInterval = 1 / 60; motion.startDeviceMotionUpdates() } else { motion.stopDeviceMotionUpdates() }
    }

    // ---------- Setting them out ----------

    private func world(_ p: CGPoint) -> SIMD3<Float> { [Float((p.x - size.width / 2) / place.scale), Float((size.height / 2 - p.y) / place.scale), 0] }

    private func hang() {
        for (i, h) in hung.enumerated() { h.node.simdPosition = world(place.hook(i, rtl: rtl)) }
        for c in cords { c.removeFromParentNode() }
        let half = size.width / 2 + 160, n = 56
        cords = (0..<place.rows).map { r in
            let top = place.area.midY - place.down * CGFloat(place.rows) / 2 + CGFloat(r) * place.down
            let its = (0...n).map { k -> SIMD3<Float> in
                let x = -half + 2 * half * CGFloat(k) / CGFloat(n)
                return world(CGPoint(x: place.area.midX + x, y: top + place.sag(x) * place.scale)) - [0, 0.012, 0]
            }
            let node = SCNNode(geometry: bentSheet(1, n) { u, v in
                let x = v * Float(n), k = min(Int(x), n - 1), p = its[k] + (its[k + 1] - its[k]) * (x - Float(k))
                return [p.x, p.y + (u - 0.5) * 0.022, 0]
            })
            string.isDoubleSided = true
            node.geometry?.materials = [string]
            scene.rootNode.addChildNode(node)
            return node
        }
        // The sky is four measures behind, and a little larger than is seen.
        let far = distance + 4, high = 2 * far * tan(12 * .pi / 180) * 1.12
        (sky.geometry as? SCNPlane)?.height = CGFloat(high)
        (sky.geometry as? SCNPlane)?.width = CGFloat(high) * size.width / max(size.height, 1)
    }

    private var distance: Float { Float(size.height / place.scale) / (2 * tan(12 * .pi / 180)) }

    // ---------- Every frame ----------

    func renderer(_ renderer: SCNSceneRenderer, updateAtTime time: TimeInterval) {
        SCNTransaction.begin()
        SCNTransaction.disableActions = true
        defer { SCNTransaction.commit() }
        let step = Float(min(time - (now ?? time), 1 / 20))
        now = time
        clock += step
        lock.lock()
        let its = asked
        asked = []
        lock.unlock()
        for ask in its { ask(self) }
        if let g = motion.deviceMotion?.gravity {
            let now = SIMD2(Float(g.x), Float(g.y))
            if level == nil { level = now }
            level! += (now - level!) * 0.004
            let to = simd_clamp(now - level!, SIMD2(repeating: -0.4), SIMD2(repeating: 0.4))
            lean += (to - lean) * 0.12
        }
        for (i, h) in hung.enumerated() where !h.node.isHidden { move(h, i, step) }
        look(step)
    }

    private func move(_ h: Hung, _ i: Int, _ dt: Float) {
        if h.wait > 0 { h.wait -= dt } else {
            let lit = h.state.kind == .lit
            if lit, h.burn < 0.02, h.age > 1 {
                h.age = 0
                h.speed += [0.9, 0.7]
                Task { @MainActor in self.onLight?(true) }
            } else if !lit, h.burn > 0.98 {
                h.age = 9
                h.speed += [-0.5, 0.4]
                Task { @MainActor in self.onLight?(false) }
            }
            h.burn += ((lit ? 1 : 0) - h.burn) * min(1, dt * (lit ? 7 : 9))
            if lit, h.burn > 0.995 { h.burn = 1 } else if !lit, h.burn < 0.01 { h.burn = 0 }
            let near: Float = h.state.kind == .toCome ? 0 : 1
            h.near = abs(near - h.near) < 0.004 ? near : h.near + (near - h.near) * min(1, dt * 8)
        }
        h.age += dt
        h.out += ((h.state.chosen ? 1 : 0) - h.out) * min(1, dt * 10)
        // A flame jumps as it catches, then burns evenly.
        let jump = h.age < 0.9 ? 1 + 0.16 * exp(-h.age * 4) * sin(h.age * 31) : 1 + 0.025 * sin(clock * 2.1 + Float(i) * 1.7)
        let burn = h.burn * jump
        h.glass.emission.intensity = CGFloat(1.05 * burn)
        h.metal.emission.intensity = CGFloat(0.13 * burn)
        let dim = CGFloat(0.55 + 0.45 * h.near)
        let shade = UIColor(red: dim * 0.96, green: dim * 0.98, blue: dim, alpha: 1)
        if dim != h.shade {
            h.shade = dim
            h.metal.multiply.contents = shade
            h.glass.multiply.contents = shade
        }
        // A pendulum: it hangs the way the phone is leaned, with a breath of air on it.
        let w: Float = 6.1 + Float(i % 5) * 0.23, air = 0.016 * sin(clock * 0.9 + Float(i) * 0.8)
        let to = SIMD2<Float>(lean.x * 0.85 + air, lean.y * 0.5)
        h.speed += (-(h.swing - to) * w * w - h.speed * 0.95) * dt
        h.swing += h.speed * dt
        h.swing = simd_clamp(h.swing, SIMD2(repeating: -0.6), SIMD2(repeating: 0.6))
        h.body.simdEulerAngles = [-h.swing.y, 0, h.swing.x]
        let big = 1 + 0.1 * smooth(h.out)
        h.body.simdScale = [big, big, big]
    }

    private func look(_ dt: Float) {
        if looking > 0 { looking -= dt; if looking <= 0 { zoom.target = 0 } }
        zoom.step(dt, response: 0.75)
        let z = smooth(min(max(zoom.value, 0), 1)), far = distance
        var at = SIMD3<Float>(0, 0, 0), from = far
        if let looked, z > 0 {
            let p = world(place.hook(looked, rtl: rtl)) - [0, 0.5, 0]
            // It comes to the middle of the night over the card, three times as near.
            let near = far * 0.36, lift = Float((size.height / 2 - place.area.midY) / size.height) * 2 * near * tan(12 * .pi / 180)
            at = simd_mix(at, p - [0, lift, 0], SIMD3(repeating: z))
            from = lerp(far, near, z)
        }
        // The night goes half the way with it, so its edge is never seen.
        sky.simdPosition = [at.x * 0.5, at.y * 0.5, -4]
        camera.simdPosition = at + [lean.x * 0.5, 0, from]
        camera.simdLook(at: at, up: [0, 1, 0], localFront: [0, 0, -1])
    }
}
