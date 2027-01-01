import CoreMotion
import SceneKit
import UIKit
import simd

/// What is cut into one side of a slab.
struct SlabFace: Hashable, Sendable {
    let slab: Int
    let name: String
    let time: String
    let done: Bool
    let urdu: Bool
}

/// Five marble slabs on a wall, one for each prayer. Each turns over to show its other side: green
/// marble once the prayer is prayed.
///
/// The scene is changed only from SceneKit's own thread, in [renderer]; what the screen asks for
/// waits under [lock] until the next frame.
final class SlabStage: NSObject, SCNSceneRendererDelegate, @unchecked Sendable {
    /// A slab's size, in the scene's measure.
    static let width: Float = 3.62, height: Float = 0.88

    let scene = SCNScene()
    let camera = SCNNode()
    /// Called on the main actor: the slabs are up; one has landed.
    @MainActor var onReady: (() -> Void)?
    @MainActor var onLand: ((Int) -> Void)?

    private final class Slab {
        let node = SCNNode(geometry: SCNBox(width: CGFloat(SlabStage.width), height: CGFloat(SlabStage.height), length: 0.15, chamferRadius: 0.035))
        /// What its two sides show, and which one is to the front.
        var sides: [SlabFace?] = [nil, nil]
        var up = 0
        /// Half turns made and to be made.
        var turns: Float = 0, target: Float = 0, speed: Float = 0
        var wait: Double = 0
        /// Asked for while it was still turning.
        var next: SlabFace?
        var push: Float = 0, pushed: Float = 0
        var landed = true
        var still: Bool { turns == target }
    }

    private let lock = NSLock()
    private var asked: [(SlabStage) -> Void] = []
    private let drawing = DispatchQueue(label: "slabs.faces", qos: .userInitiated)
    private let drawn = NSLock()
    private var faces: [SlabFace: SCNMaterial] = [:]
    private var slabs: [Slab] = []
    private let assets: URL
    private let wall = SCNNode(geometry: SCNPlane(width: 15, height: 27))
    private let sun = SCNNode()
    private let gleam = SCNNode()
    private var edges: [SCNMaterial] = []
    private var shown = false
    private var now: TimeInterval?
    private var shine: TimeInterval?
    /// The screen's height, the points one measure of the scene takes, how far apart the slabs
    /// are, and how far the middle of them is under the screen's.
    private var high: Float = 874, scale: Float = 98, pitch: Float = 1, below: Float = 0
    private let motion = CMMotionManager()
    private var lean = SIMD2<Float>.zero, level: SIMD2<Float>?

    init(assets: URL) {
        self.assets = assets
        super.init()
        let hung = material(image("wall"), rough: 0.9, normal: image("wall_n"), depth: 0.5)
        for its in [hung.diffuse, hung.normal] { its.contentsTransform = SCNMatrix4MakeScale(15 / 5.2, 27 / 9.2, 1) }
        wall.geometry?.materials = [hung]
        wall.simdPosition.z = -0.13
        scene.rootNode.addChildNode(wall)
        edges = ["white4", "green4"].map {
            let m = polished(image($0))
            m.diffuse.contentsTransform = SCNMatrix4MakeScale(1, 0.2, 1)
            return m
        }
        for _ in 0..<5 {
            let s = Slab()
            (s.node.geometry as? SCNBox)?.chamferSegmentCount = 3
            s.node.geometry?.materials = Array(repeating: edges[0], count: 6)
            s.node.isHidden = true
            scene.rootNode.addChildNode(s.node)
            slabs.append(s)
        }
        lights()
        let c = SCNCamera()
        c.projectionDirection = .vertical
        c.fieldOfView = 30
        c.zNear = 1
        c.zFar = 60
        c.wantsHDR = true
        c.wantsExposureAdaptation = false
        c.contrast = 0.05
        c.screenSpaceAmbientOcclusionIntensity = 1.5
        c.screenSpaceAmbientOcclusionRadius = 0.16
        camera.camera = c
        scene.rootNode.addChildNode(camera)
    }

    private func image(_ name: String) -> UIImage? { UIImage(contentsOfFile: assets.appendingPathComponent(name + ".jpg").path) }

    private func material(_ color: Any?, rough: CGFloat, normal: Any? = nil, depth: CGFloat = 1) -> SCNMaterial {
        let m = SCNMaterial()
        m.lightingModel = .physicallyBased
        m.diffuse.contents = color
        m.roughness.contents = rough
        m.metalness.contents = 0.0
        if let normal { m.normal.contents = normal; m.normal.intensity = depth }
        for its in [m.diffuse, m.normal] {
            its.wrapS = .mirror
            its.wrapT = .mirror
            its.mipFilter = .linear
            its.maxAnisotropy = 8
        }
        return m
    }

    private func polished(_ color: Any?) -> SCNMaterial {
        let m = material(color, rough: 0.24)
        m.clearCoat.contents = 0.9
        m.clearCoatRoughness.contents = 0.06
        return m
    }

    /// A tall window to the left.
    private func lights() {
        scene.lightingEnvironment.contents = assets.appendingPathComponent("room.hdr")
        let l = SCNLight()
        l.type = .spot
        l.color = UIColor(red: 1, green: 0.985, blue: 0.965, alpha: 1)
        l.spotInnerAngle = 40
        l.spotOuterAngle = 70
        l.castsShadow = true
        l.shadowMode = .deferred
        l.shadowSampleCount = 16
        l.shadowRadius = 6
        l.shadowMapSize = CGSize(width: 2048, height: 2048)
        l.shadowColor = UIColor(white: 0, alpha: 0.72)
        l.shadowBias = 2
        l.zNear = 6
        l.zFar = 28
        sun.light = l
        sun.simdPosition = [-7, 9, 11]
        sun.simdLook(at: .zero, up: [0, 1, 0], localFront: [0, 0, -1])
        scene.rootNode.addChildNode(sun)
        let g = SCNLight()
        g.type = .omni
        g.color = UIColor(red: 1, green: 0.99, blue: 0.97, alpha: 1)
        g.intensity = 0
        g.attenuationStartDistance = 0.2
        g.attenuationEndDistance = 3.2
        gleam.light = g
        scene.rootNode.addChildNode(gleam)
    }

    // ---------- The faces ----------

    /// [face] on its marble, its words set just into the stone.
    private func draw(_ face: SlabFace) -> SCNMaterial {
        drawn.lock()
        let had = faces[face]
        drawn.unlock()
        if let had { return had }
        let size = CGSize(width: 1200, height: 292), format = UIGraphicsImageRendererFormat()
        format.scale = 1
        format.opaque = true
        format.preferredRange = .standard
        let stone = image((face.done ? "green" : "white") + "\(face.slab)")
        let ink = face.done ? UIColor(red: 0.965, green: 0.96, blue: 0.94, alpha: 1) : UIColor(red: 0.11, green: 0.235, blue: 0.21, alpha: 1)
        let rim = face.done ? UIColor(white: 0, alpha: 0.5) : UIColor(white: 1, alpha: 0.9)
        let picture = UIGraphicsImageRenderer(size: size, format: format).image { _ in
            stone?.draw(in: CGRect(origin: .zero, size: size))
            let name = NSMutableAttributedString(string: face.name, attributes: [
                .font: face.urdu ? UIFont(name: AppFont.urduName, size: 128) ?? .systemFont(ofSize: 96) : UIFont.systemFont(ofSize: 96, weight: .semibold), .foregroundColor: ink,
            ])
            // The hour is large; AM or PM follows small.
            let parts = face.time.split(separator: " ", maxSplits: 1).map(String.init)
            let hour = NSMutableAttributedString(string: parts.first ?? "", attributes: [.font: UIFont.monospacedDigitSystemFont(ofSize: 70, weight: .medium), .foregroundColor: ink])
            if parts.count > 1 { hour.append(NSAttributedString(string: " " + parts[1], attributes: [.font: UIFont.systemFont(ofSize: 40, weight: .medium), .foregroundColor: ink])) }
            func cut(_ words: NSMutableAttributedString, leading: Bool, drop: CGFloat) {
                let box = words.boundingRect(with: size, options: [.usesLineFragmentOrigin], context: nil)
                let x = leading != face.urdu ? 74 : size.width - 74 - box.width, y = (size.height - box.height) / 2 + drop
                let edge = NSMutableAttributedString(attributedString: words)
                edge.addAttribute(.foregroundColor, value: rim, range: NSRange(location: 0, length: edge.length))
                edge.draw(at: CGPoint(x: x, y: y + (face.done ? -2 : 2)))
                words.draw(at: CGPoint(x: x, y: y))
            }
            cut(name, leading: true, drop: face.urdu ? -8 : 0)
            cut(hour, leading: false, drop: 0)
        }
        let m = polished(picture)
        drawn.lock()
        if faces.count > 40 { faces = [:] }
        faces[face] = m
        drawn.unlock()
        return m
    }

    /// Readies [its], so that turning to one of them waits for nothing.
    func ready(_ its: [SlabFace]) { drawing.async { [self] in for f in its { _ = draw(f) } } }

    /// Shows [its], a slab each. Those that change turn over, one after another if [wave]; at
    /// first, and without [turning], they are simply there.
    func show(_ its: [SlabFace], wave: Bool, turning: Bool) {
        drawing.async { [self] in
            let made = its.map(draw)
            tell { stage in
                for (i, f) in its.enumerated() { stage.turn(stage.slabs[i], f, made[i], after: wave ? Double(i) * 0.07 : 0, turning: turning) }
                if !stage.shown {
                    stage.shown = true
                    Task { @MainActor in stage.onReady?() }
                }
            }
        }
    }

    private func turn(_ s: Slab, _ f: SlabFace, _ m: SCNMaterial, after: Double, turning: Bool) {
        s.next = nil
        if s.sides[s.up] == f { return }
        if !turning || s.sides[s.up] == nil {
            s.sides[s.up] = f
            lay(s, s.up, m)
            s.target = s.target.rounded()
            s.turns = s.target
            s.speed = 0
            s.node.isHidden = false
            edge(s, [1, 3, 4, 5], f.done)
        } else if s.still {
            s.up = 1 - s.up
            s.sides[s.up] = f
            lay(s, s.up, m)
            // The edge that comes round first.
            edge(s, [s.up == 1 ? 5 : 4], f.done)
            s.target += 1
            s.wait = after
            s.landed = false
        } else if s.sides[1 - s.up] == f {
            // Taken back before it had come round.
            s.up = 1 - s.up
            s.target += s.target > s.turns ? -1 : 1
            s.landed = false
        } else {
            s.next = f
        }
    }

    /// Puts [m] on a side; turned over the long way, the back reads the right way up.
    private func lay(_ s: Slab, _ side: Int, _ m: SCNMaterial) {
        guard side == 1 else { s.node.geometry?.replaceMaterial(at: 0, with: m); return }
        let back = m.copy() as! SCNMaterial
        back.diffuse.contentsTransform = SCNMatrix4Mult(SCNMatrix4MakeScale(-1, -1, 1), SCNMatrix4MakeTranslation(1, 1, 0))
        s.node.geometry?.replaceMaterial(at: 2, with: back)
    }

    private func edge(_ s: Slab, _ at: [Int], _ done: Bool) { for i in at { s.node.geometry?.replaceMaterial(at: i, with: edges[done ? 1 : 0]) } }

    // ---------- What the screen asks for ----------

    private func tell(_ its: @escaping (SlabStage) -> Void) {
        lock.lock()
        asked.append(its)
        lock.unlock()
    }

    /// A finger is on slab [i], or has left it.
    func press(_ i: Int, _ on: Bool) { tell { $0.slabs[i].push = on ? 1 : 0 } }
    /// Slab [i] rocks, but does not turn.
    func rock(_ i: Int) { tell { if $0.slabs[i].still { $0.slabs[i].speed = 2.1; $0.slabs[i].turns += 0.0001 } } }
    /// A light goes over the slabs: all five are prayed.
    func sweep() { tell { $0.shine = $0.now } }

    /// The slabs fill [area] of a screen [size], in points. The same sums place the buttons.
    func fit(_ size: CGSize, _ place: SlabPlace) {
        tell {
            $0.high = Float(size.height)
            $0.scale = Float(place.scale)
            $0.pitch = Float(place.pitch / place.scale)
            $0.below = Float((place.middle - size.height / 2) / place.scale)
        }
    }

    func dim(_ on: Bool) {
        tell {
            $0.wall.geometry?.firstMaterial?.multiply.contents = on ? UIColor(red: 0.13, green: 0.165, blue: 0.16, alpha: 1) : UIColor.white
            $0.sun.light?.intensity = on ? 300 : 470
            $0.scene.lightingEnvironment.intensity = on ? 0.34 : 0.6
        }
    }

    func lively(_ on: Bool) {
        guard motion.isDeviceMotionAvailable else { return }
        if on { motion.deviceMotionUpdateInterval = 1 / 60; motion.startDeviceMotionUpdates() } else { motion.stopDeviceMotionUpdates() }
    }

    // ---------- Every frame ----------

    func renderer(_ renderer: SCNSceneRenderer, updateAtTime time: TimeInterval) {
        SCNTransaction.begin()
        SCNTransaction.disableActions = true
        defer { SCNTransaction.commit() }
        let step = Float(min(time - (now ?? time), 1 / 20))
        now = time
        lock.lock()
        let its = asked
        asked = []
        lock.unlock()
        for ask in its { ask(self) }
        for (i, s) in slabs.enumerated() { move(s, i, step) }
        look()
        if let from = shine {
            let t = Float(time - from) / 1.3, s = sin(.pi * min(t, 1))
            gleam.light?.intensity = CGFloat(900 * s * s)
            gleam.simdPosition = [lerp(-3, 3, t), lerp(2.4, -2.4, t) * pitch, 1.1]
            if t >= 1 { shine = nil; gleam.light?.intensity = 0 }
        }
    }

    private func move(_ s: Slab, _ i: Int, _ dt: Float) {
        if s.wait > 0 {
            s.wait -= Double(dt)
        } else if !s.still {
            // A spring that goes a hair past its end, as a heavy thing set down does.
            let w: Float = 2 * .pi / 0.62, n = 4, h = dt / Float(n)
            for _ in 0..<n {
                s.speed += (w * w * (s.target - s.turns) - 2 * 0.74 * w * s.speed) * h
                s.turns += s.speed * h
            }
            let left = abs(s.target - s.turns)
            if !s.landed, left < 0.06 {
                s.landed = true
                if let f = s.sides[s.up] { edge(s, [1, 3, 4, 5], f.done) }
                Task { @MainActor in self.onLand?(i) }
            }
            if left < 0.0006, abs(s.speed) < 0.01 {
                s.turns = s.target
                s.speed = 0
                if let f = s.next { s.next = nil; drawing.async { [self] in let m = draw(f); tell { $0.turn($0.slabs[i], f, m, after: 0, turning: true) } } }
            }
        }
        s.pushed += (s.push - s.pushed) * min(1, dt * 22)
        let round = .pi * s.turns
        s.node.simdEulerAngles.x = -round
        s.node.simdPosition = [0, (2 - Float(i)) * pitch, 0.62 * abs(sin(round)) - 0.045 * s.pushed]
    }

    private func look() {
        if let g = motion.deviceMotion?.gravity {
            // Leaning the phone, the light slides over the polish.
            let now = SIMD2(Float(g.x), Float(g.y))
            if level == nil { level = now }
            level! += (now - level!) * 0.004
            let to = simd_clamp(now - level!, SIMD2(repeating: -0.35), SIMD2(repeating: 0.35))
            lean += (to - lean) * 0.09
        }
        let y = below, far = high / (2 * scale * tan(15 * .pi / 180))
        camera.simdPosition = [lean.x * 1.5, y + lean.y * 1.5, far]
        camera.simdLook(at: [0, y, 0], up: [0, 1, 0], localFront: [0, 0, -1])
    }
}

/// Where the slabs stand on the screen, in points.
struct SlabPlace: Equatable {
    /// Points to one measure of the scene, from one slab to the next, and the middle of them all.
    var scale: CGFloat = 98, pitch: CGFloat = 98, middle: CGFloat = 400

    init() {}

    /// As large as [area] lets them be, on a screen as wide.
    init(area: CGRect) {
        let w = CGFloat(SlabStage.width), h = CGFloat(SlabStage.height)
        scale = max(20, min((area.width - 32) / w, area.height / (4 * 0.98 + h), 156))
        pitch = min(max(scale * 0.98, (area.height - h * scale) / 4), scale * 1.1)
        middle = area.midY
    }

    var size: CGSize { CGSize(width: CGFloat(SlabStage.width) * scale, height: CGFloat(SlabStage.height) * scale) }
}
