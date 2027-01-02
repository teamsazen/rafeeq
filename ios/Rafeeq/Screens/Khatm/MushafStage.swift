import CoreMotion
import RafeeqCore
import SceneKit
import UIKit
import simd

/// The Mushaf open on its stand, by a latticed window. Finishing a juz turns its pages, one leaf
/// after another, and lays the marker where the next one starts.
///
/// The scene is changed only from SceneKit's own thread, in [renderer]; what the screen asks for
/// waits under [lock] until the next frame.
final class MushafStage: NSObject, SCNSceneRendererDelegate, @unchecked Sendable {
    /// When each thing happens as a juz is turned, in seconds from its start.
    enum Beat {
        static let words: Double = 5.7, wordsGone: Double = 7.2, back: Double = 7.6, end: Double = 8.8
    }

    let scene = SCNScene()
    let camera = SCNNode()
    /// Called on the main actor: the book is open, a leaf lands (0...1, how hard), the marker does.
    @MainActor var onReady: (() -> Void)?
    @MainActor var onLeaf: ((Double) -> Void)?
    @MainActor var onMarker: (() -> Void)?

    private let lock = NSLock()
    private var asked: [(MushafStage) -> Void] = []

    private let drawing = DispatchQueue(label: "mushaf.pages", qos: .userInitiated)
    private let drawn = NSLock()
    private var pictures: [Int: (CGFloat, SCNMaterial)] = [:]
    private var paint: MushafPaint?
    /// The bismillah's hand on its pages; set before it is opened.
    var hand = BismillahStyle.thuluth

    /// 0: the whole book on its stand; 1: a page to read.
    private var zoom = Glide(0)
    /// The page being read, between two while it turns. Even pages lie on the left.
    private var place = Glide(1)
    private var aspect: Float = 0.46
    private var volume: Volume?
    private var shown = false
    private var aired = false
    private var now: TimeInterval?
    private var began: TimeInterval?
    private var first: TimeInterval?
    private var landed = 0
    private var marked = false
    private var lastRibbon: (Float, Float) = (-1, -1)
    private let ribbon = SCNNode()
    private let gleam = SCNNode()
    private let satin = SCNMaterial()
    private var sun = SCNLight()
    private lazy var gilt = material(image("gilt"), rough: 0.36, metal: 0.85, normal: image("gilt_n"), depth: 0.8)
    private let dust = SCNParticleSystem()
    private let motion = CMMotionManager()
    private var lean = SIMD2<Float>.zero, level: SIMD2<Float>?
    private let assets: URL

    // ---------- Setting up ----------

    init(assets: URL) {
        self.assets = assets
        super.init()
        room()
        stand()
        lights()
        marker()
        motes()
        eye()
    }

    private func image(_ name: String) -> UIImage? { UIImage(contentsOfFile: assets.appendingPathComponent(name + ".jpg").path) }

    private func material(_ color: Any?, rough: Any, metal: Any = 0.0, normal: Any? = nil, depth: CGFloat = 1, mirrored: Bool = false) -> SCNMaterial {
        let m = SCNMaterial()
        m.lightingModel = .physicallyBased
        m.diffuse.contents = color
        m.roughness.contents = rough
        m.metalness.contents = metal
        if let normal { m.normal.contents = normal; m.normal.intensity = depth }
        for its in [m.diffuse, m.roughness, m.metalness, m.normal] {
            its.wrapS = mirrored ? .mirror : .repeat
            its.wrapT = mirrored ? .mirror : .repeat
            its.mipFilter = .linear
            its.maxAnisotropy = 8
        }
        return m
    }

    /// A box whose grain runs along each side and keeps its size.
    private func box(_ w: Float, _ h: Float, _ l: Float, round: CGFloat, _ m: SCNMaterial, grain: Float, at: SIMD3<Float>) -> SCNNode {
        let b = SCNBox(width: CGFloat(w), height: CGFloat(h), length: CGFloat(l), chamferRadius: round)
        b.chamferSegmentCount = 3
        b.materials = [(w, h), (l, h), (w, h), (l, h), (w, l), (w, l)].map { a, c in
            let k = m.copy() as! SCNMaterial, turned = c > a
            for its in [k.diffuse, k.normal] {
                var t = SCNMatrix4MakeScale((turned ? c : a) * grain, (turned ? a : c) * grain, 1)
                if turned { t = SCNMatrix4Mult(SCNMatrix4MakeRotation(.pi / 2, 0, 0, 1), t) }
                its.contentsTransform = SCNMatrix4Translate(t, abs(at.x * 3.7).truncatingRemainder(dividingBy: 1), abs(at.x * 7.3 + at.z).truncatingRemainder(dividingBy: 1), 0)
            }
            return k
        }
        let node = SCNNode(geometry: b)
        node.simdPosition = at
        return node
    }

    private func room() {
        scene.lightingEnvironment.contents = assets.appendingPathComponent("room.hdr")
        scene.lightingEnvironment.intensity = 0.42
        scene.background.contents = UIColor(red: 0.04, green: 0.024, blue: 0.02, alpha: 1)
        let oak = material(image("oak"), rough: 0.37, normal: image("wood_n"), depth: 0.5, mirrored: true)
        for i in -6...6 {
            let shift = Float((i * 7 + 40) % 11) / 18
            scene.rootNode.addChildNode(box(0.52, 0.05, 9, round: 0.006, oak, grain: 0.7, at: [Float(i) * 0.523, -0.685, shift - 2]))
        }
    }

    private func stand() {
        let walnut = material(image("walnut"), rough: 0.4, normal: image("wood_n"), depth: 0.5, mirrored: true)
        let leather = material(image("leather"), rough: 0.5, normal: image("leather_n"), depth: 0.7)
        let tilt = MushafShape.tilt, w = MushafShape.width, deep: Float = 1.3
        for side in [Float(-1), 1] {
            let rest = SCNNode()
            rest.simdEulerAngles.z = side * tilt
            rest.addChildNode(box(w + 0.14, 0.045, deep, round: 0.012, walnut, grain: 1.2, at: [side * (w + 0.14) / 2, -0.066, 0]))
            rest.addChildNode(box(0.03, 0.075, deep, round: 0.01, walnut, grain: 1.2, at: [side * (w + 0.125), -0.04, 0]))
            rest.addChildNode(box(w + 0.05, 0.022, MushafShape.height + 0.06, round: 0.008, leather, grain: 1.6, at: [side * (w + 0.05) / 2, -0.0234, 0]))
            let leg = SCNNode()
            leg.simdEulerAngles.z = side * -0.62
            leg.simdPosition.y = -0.07
            leg.addChildNode(box(0.95, 0.05, deep, round: 0.012, walnut, grain: 1.2, at: [side * 0.44, 0, 0]))
            scene.rootNode.addChildNode(rest)
            scene.rootNode.addChildNode(leg)
        }
    }

    private func lights() {
        func spot(_ color: UIColor, _ strength: CGFloat, _ inner: CGFloat, _ outer: CGFloat, from: SIMD3<Float>, to: SIMD3<Float>, soft: CGFloat, map: CGFloat) -> SCNLight {
            let l = SCNLight(), n = SCNNode()
            l.type = .spot
            l.color = color
            l.intensity = strength
            l.spotInnerAngle = inner
            l.spotOuterAngle = outer
            l.castsShadow = true
            l.shadowMode = .deferred
            l.shadowSampleCount = 16
            l.shadowRadius = soft
            l.shadowMapSize = CGSize(width: map, height: map)
            l.shadowColor = UIColor(white: 0, alpha: 0.85)
            l.shadowBias = 2
            l.zNear = 2
            l.zFar = 12
            n.light = l
            n.simdPosition = from
            n.simdLook(at: to, up: [0, 1, 0], localFront: [0, 0, -1])
            scene.rootNode.addChildNode(n)
            return l
        }
        sun = spot(UIColor(red: 1, green: 0.886, blue: 0.737, alpha: 1), 190, 34, 40, from: [-4.2, 5.4, -2.2], to: [0.1, 0, 0.35], soft: 5, map: 2048)
        sun.gobo?.contents = image("window")
        sun.gobo?.intensity = 1
        _ = spot(UIColor(red: 1, green: 0.92, blue: 0.83, alpha: 1), 80, 20, 60, from: [1.6, 5, 2.6], to: .zero, soft: 8, map: 1024)
        let l = SCNLight()
        l.type = .omni
        l.color = UIColor(red: 1, green: 0.886, blue: 0.66, alpha: 1)
        l.intensity = 0
        l.attenuationStartDistance = 0.1
        l.attenuationEndDistance = 1.6
        gleam.light = l
        scene.rootNode.addChildNode(gleam)
    }

    private func marker() {
        satin.lightingModel = .physicallyBased
        satin.diffuse.contents = UIColor(red: 0.61, green: 0.086, blue: 0.15, alpha: 1)
        satin.roughness.contents = 0.42
        satin.metalness.contents = 0.0
        satin.isDoubleSided = true
        scene.rootNode.addChildNode(ribbon)
    }

    /// Dust in the light, when a khatm is finished.
    private func motes() {
        dust.birthRate = 0
        dust.particleLifeSpan = 6
        dust.particleLifeSpanVariation = 2
        dust.emitterShape = SCNBox(width: 1.9, height: 0.1, length: 1.5, chamferRadius: 0)
        dust.emittingDirection = SCNVector3(0.1, 1, 0.1)
        dust.spreadingAngle = 40
        dust.particleVelocity = 0.16
        dust.particleVelocityVariation = 0.1
        dust.particleSize = 0.0075
        dust.particleSizeVariation = 0.004
        dust.particleColor = UIColor(red: 1, green: 0.8, blue: 0.46, alpha: 0.9)
        dust.blendMode = .additive
        dust.particleImage = UIGraphicsImageRenderer(size: CGSize(width: 32, height: 32)).image { c in
            let fade = CGGradient(colorsSpace: nil, colors: [UIColor.white.cgColor, UIColor.white.withAlphaComponent(0).cgColor] as CFArray, locations: [0.25, 1])!
            c.cgContext.drawRadialGradient(fade, startCenter: CGPoint(x: 16, y: 16), startRadius: 0, endCenter: CGPoint(x: 16, y: 16), endRadius: 16, options: [])
        }
        dust.isLightingEnabled = false
        let fade = CAKeyframeAnimation()
        fade.values = [0.0, 1.0, 0.7, 0.0]
        fade.keyTimes = [0, 0.2, 0.7, 1]
        dust.propertyControllers = [.opacity: SCNParticlePropertyController(animation: fade)]
        let node = SCNNode()
        node.simdPosition = [0, 0.25, 0]
        node.addParticleSystem(dust)
        scene.rootNode.addChildNode(node)
    }

    private func eye() {
        let c = SCNCamera()
        // As wide on every phone; a taller one sees more of the floor.
        c.projectionDirection = .horizontal
        c.fieldOfView = 19.8
        c.zNear = 0.1
        c.zFar = 30
        c.wantsHDR = true
        c.wantsExposureAdaptation = false
        c.contrast = 0.08
        c.saturation = 1.04
        c.screenSpaceAmbientOcclusionIntensity = 1.2
        c.screenSpaceAmbientOcclusionRadius = 0.08
        c.bloomIntensity = 0.1
        c.bloomThreshold = 1
        c.bloomBlurRadius = 5
        c.vignettingIntensity = 0.45
        c.vignettingPower = 0.6
        camera.camera = c
        scene.rootNode.addChildNode(camera)
    }

    // ---------- The pages ----------

    /// Leaves that can be turned, and the open pages under them. [base] is the open right page.
    private final class Volume: @unchecked Sendable {
        let node = SCNNode()
        let read: Float
        let base: Int
        var leaves: [(left: SCNNode, right: SCNNode)] = []
        var bent: [Float] = []
        var starts: [Float] = [], lasts: [Float] = []
        var under: (left: SCNNode, right: SCNNode)!
        var edges: [(node: SCNNode, left: Bool, bend: (LeafCurve) -> SCNGeometry)] = []
        var flat: Float = -1
        init(read: Float, base: Int) { self.read = read; self.base = base }
    }

    private static func odd(_ page: Int) -> Int { page % 2 == 1 ? page : page - 1 }

    /// The pages' pictures, kept while they are near.
    private func draw(_ pages: [(Int, CGFloat)]) -> [SCNMaterial] {
        final class Box: @unchecked Sendable { var its: [SCNMaterial?]; let lock = NSLock(); init(_ n: Int) { its = Array(repeating: nil, count: n) } }
        let box = Box(pages.count)
        DispatchQueue.concurrentPerform(iterations: pages.count) { i in
            drawn.lock()
            let had = pictures[pages[i].0]
            drawn.unlock()
            let m = had.flatMap { $0.0 >= pages[i].1 ? $0.1 : nil } ?? make(pages[i].0, pages[i].1)
            box.lock.lock()
            box.its[i] = m
            box.lock.unlock()
        }
        return box.its.map { $0! }
    }

    private func make(_ n: Int, _ scale: CGFloat) -> SCNMaterial {
        let page = paint!.page(n, scale: scale), m = material(page.color, rough: page.rough, metal: page.gold)
        drawn.lock()
        pictures[n] = (scale, m)
        drawn.unlock()
        return m
    }

    /// The open pages [base] and the one facing it, with [fronts] as the leaves over them: each
    /// leaf by its front page, its back being the next. They lie as they do before the first turns.
    private func volume(_ base: Int, fronts: [Int], right: Int, left: Int, leafBacks: [Int]) -> Volume {
        let count = fronts.count
        let sharp: CGFloat = 1.5, soft: CGFloat = 0.62
        // The leaves that flash by are drawn smaller.
        func scale(_ i: Int) -> CGFloat { count <= 2 || i == 0 ? sharp : soft }
        let its = draw([(right, sharp), (left, sharp)] + fronts.enumerated().map { ($1, scale($0)) } + leafBacks.enumerated().map { ($1, count <= 2 || $0 == count - 1 ? sharp : soft) })
        let v = Volume(read: Float(base) / Float(paint!.quran.pageCount), base: base)
        func node(_ m: SCNMaterial) -> SCNNode {
            let n = SCNNode(geometry: SCNGeometry())
            n.geometry!.materials = [m]
            v.node.addChildNode(n)
            return n
        }
        v.under = (node(its[1]), node(its[0]))
        for k in 0..<count { v.leaves.append((node(its[2 + k]), node(its[2 + count + k]))) }
        v.bent = Array(repeating: -1, count: count)
        edges(v)
        return v
    }

    /// Opens the book so that [page] can be turned either way; [arrive] also goes to it.
    func open(_ page: Int, quran: SixteenLineQuran, arrive: Bool) {
        drawing.async { [self] in
            if paint == nil, let paper = image("paper")?.cgImage { paint = MushafPaint(quran: quran, paper: paper, hand: hand) }
            guard paint != nil else { return }
            let r = Self.odd(page)
            forget(around: r)
            let v = volume(r, fronts: [r - 1, r + 1], right: r - 2, left: r + 3, leafBacks: [r, r + 2])
            tell {
                $0.take(v)
                if arrive { $0.place.settle(Float(page)) }
            }
        }
    }

    /// Turns from where the book is open to [page] as the whole of a juz goes by, then opens there.
    func run(from: Int, to page: Int, quran: SixteenLineQuran) {
        drawing.async { [self] in
            guard paint != nil else { return }
            let r = Self.odd(from), to = Self.odd(page), turns = (to - r) / 2
            guard turns > 0 else { tell { $0.start(nil) }; return }
            // Ten leaves at most, spread over the pages gone by.
            let count = min(10, turns)
            let steps = (0...count).map { r + 2 * Int((Double($0) * Double(turns) / Double(count)).rounded()) }
            let v = volume(r, fronts: steps.dropLast().map { $0 + 1 }, right: r, left: to + 1, leafBacks: steps.dropFirst().map { $0 })
            // Slowly at first, then faster, then slowly again.
            let gaps: [Float] = (1..<max(2, count)).map { k in let x = Float(k) / Float(count); return 0.17 + 0.36 * pow(abs(2 * x - 1), 2.2) }
            let all = gaps.reduce(0, +), span = 2.35 * Float(min(1, Double(count) / 6))
            var at: Float = 1.9 + (2.35 - span)
            for k in 0..<count {
                v.starts.append(at)
                let x = count > 1 ? Float(k) / Float(count - 1) : 0
                v.lasts.append(0.72 + 0.4 * pow(abs(2 * x - 1), 2))
                if k < gaps.count { at += gaps[k] * span / all }
            }
            tell { $0.start(v) }
        }
    }

    private func forget(around r: Int) {
        drawn.lock()
        pictures = pictures.filter { abs($0.key - r) <= 7 && $0.value.0 >= 1 }
        drawn.unlock()
    }

    /// The gilded edges of the pages, over each cover.
    private func edges(_ v: Volume) {
        let t = MushafShape.tilt, w = MushafShape.width, h = MushafShape.height, n = LeafCurve.steps
        for side in [Float(-1), 1] {
            let out = SIMD2(side * cos(t), sin(t)), under = SIMD2(side * sin(t), -cos(t)) * 0.012
            func down(_ c: LeafCurve, _ s: Float, _ v: Float) -> SIMD2<Float> {
                let x = min(s * Float(n), Float(n) - 0.001), i = Int(x), a = c.points[i] + (c.points[i + 1] - c.points[i]) * (x - Float(i))
                return a + (out * s * w + under - a) * v
            }
            func add(_ bend: @escaping (LeafCurve) -> SCNGeometry) {
                let node = SCNNode(geometry: SCNGeometry())
                node.geometry!.materials = [gilt]
                v.node.addChildNode(node)
                v.edges.append((node, side < 0, bend))
            }
            for z in [Float(1), -1] {
                add { c in bentSheet(28, 1, flipped: (z > 0) == (side < 0)) { u, k in let q = down(c, u, k); return [q.x, q.y, z * (h / 2 - 0.001)] } }
            }
            add { c in bentSheet(1, 1, flipped: side > 0) { u, k in let q = down(c, 1, k); return [q.x, q.y, (u - 0.5) * h] } }
        }
    }

    // ---------- What the screen asks for ----------

    private func tell(_ its: @escaping (MushafStage) -> Void) {
        lock.lock()
        asked.append(its)
        lock.unlock()
    }

    /// Leans in to read, or back to the whole book.
    func read(_ on: Bool) { tell { $0.zoom.target = on ? 1 : 0 } }
    /// Two fingers: [zoom] is where they have brought it.
    func pinch(_ zoom: Float) { tell { $0.zoom.hold(zoom) } }
    func letGo(reading: Bool) { tell { $0.zoom.target = reading ? 1 : 0 } }
    /// A finger on the page has brought it to [page], between two of them.
    func drag(_ page: Float) { tell { $0.place.hold(page) } }
    /// The finger lets go at [speed] pages a second; the page falls to [page].
    func drop(_ page: Int, speed: Float) { tell { $0.place.release(to: Float(page), speed: speed) } }
    /// The book is finished: gold dust in the window's light.
    func rejoice(_ on: Bool) { tell { $0.dust.birthRate = on ? 46 : 0 } }

    /// The screen's shape, width over height.
    func fit(_ aspect: Float) { tell { $0.aspect = aspect } }

    func lively(_ on: Bool) {
        guard motion.isDeviceMotionAvailable else { return }
        if on { motion.deviceMotionUpdateInterval = 1 / 60; motion.startDeviceMotionUpdates() } else { motion.stopDeviceMotionUpdates() }
    }

    private func take(_ v: Volume) {
        volume?.node.removeFromParentNode()
        scene.rootNode.addChildNode(v.node)
        volume = v
        began = nil
        if !shown { shown = true; Task { @MainActor in self.onReady?() } }
    }

    private func start(_ v: Volume?) {
        if let v { take(v) }
        began = now
        landed = 0
        marked = false
    }

    // ---------- Every frame ----------

    private struct View { var eye: SIMD3<Float>, look: SIMD3<Float>, up = SIMD3<Float>(0, 1, 0) }
    private static let home = View(eye: [0, 3.35, 3.5], look: [0, -0.1, 0.62])
    private static let near = View(eye: [0.25, 3, 2.5], look: [0.02, 0.05, 0.04])
    private static let mark = View(eye: [-0.42, 2.55, 1.35], look: [-0.3, 0.06, 0])
    private static func between(_ a: View, _ b: View, _ k: Float) -> View {
        View(eye: a.eye + (b.eye - a.eye) * k, look: a.look + (b.look - a.look) * k, up: a.up + (b.up - a.up) * k)
    }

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
        if first == nil { first = time }
        let clock = Float(time - first!), t = Float(began.map { time - $0 } ?? 0)
        zoom.step(step, response: 0.5)
        place.step(step, response: 0.42)

        let z = smooth(min(max(zoom.value, 0), 1))
        look(t, clock, z)
        var turning: Float = 0
        if let volume {
            if began != nil { run(volume, t) } else { turning = turn(volume, z) }
            lie(volume, z)
        }
        // The ribbon is lifted out of a turning leaf's way and laid in the new opening.
        let up = began == nil ? part(turning, 0, 0.4) : part(t, 1.35, 2.15), down = began == nil ? part(turning, 0.6, 1) : part(t, 5, 6.1)
        let sway = Float(time.truncatingRemainder(dividingBy: 1000))
        if lastRibbon != (up, down) || (up > 0 && down < 1) {
            lastRibbon = (up, down)
            ribbon.geometry = strip(sway) { s in smooth(min(1, max(0, up * 1.5 - (1 - s) * 0.5))) * (1 - smooth(min(1, max(0, down * 1.5 - s * 0.5)))) }
        }
        if began != nil, t > 0, down > 0.86, !marked { marked = true; Task { @MainActor in self.onMarker?() } }
        let w = began == nil ? 0 : part(t, 5.6, 7), s = sin(.pi * w)
        gleam.light?.intensity = CGFloat(0.8 * s * s)
        gleam.simdPosition = [lerp(0.5, -1, w), 0.62, lerp(0.5, -0.5, w)]
        // To read by, the light is even: the window's shadows leave the page.
        sun.gobo?.intensity = CGFloat(1 - 0.94 * z)
        sun.intensity = CGFloat(lerp(190, 108, z))
        sun.color = UIColor(red: 1, green: CGFloat(lerp(0.886, 0.985, z)), blue: CGFloat(lerp(0.737, 0.97, z)), alpha: 1)
        camera.camera?.vignettingIntensity = CGFloat(0.45 * (1 - z))
    }

    private func look(_ t: Float, _ clock: Float, _ z: Float) {
        // The whole book on every screen; a taller one sees more of the floor.
        let wide = tan(9.9 * .pi / 180) * max(1, aspect / 0.52), high = wide / aspect
        camera.camera?.fieldOfView = CGFloat(atan(wide) * 360 / .pi)
        var v = Self.between(Self.home, Self.near, smooth(part(t, 0.8, 3.7)))
        v = Self.between(v, Self.mark, smooth(part(t, 2.9, 6.1)))
        v = Self.between(v, Self.home, smooth(part(t, 6.7, 8.7)))
        if let g = motion.deviceMotion?.gravity {
            // Leaning the phone looks a little round the book.
            let now = SIMD2(Float(g.x), Float(g.y))
            if level == nil { level = now }
            level! += (now - level!) * 0.004
            let to = simd_clamp(now - level!, SIMD2(repeating: -0.35), SIMD2(repeating: 0.35))
            lean += (to - lean) * 0.09
        }
        v.eye += [0.05 * sin(clock * 0.7) + lean.x * 1.1, 0.02 * sin(clock * 0.9), -lean.y * 0.6]
        if z > 0 {
            // Square to the page, as wide as the screen; going over to the facing one with [f].
            let n = place.value - floor(place.value / 2) * 2, f = n >= 1 ? n - 1 : 1 - n
            let far = max(0.326 / wide, 0.5 / high), tilt = MushafShape.tilt, s: Float = 0.372
            func over(_ side: Float) -> View {
                let at = SIMD3<Float>(side * s * cos(tilt), s * sin(tilt), 0)
                return View(eye: at + SIMD3<Float>(-side * sin(tilt), cos(tilt), 0) * far, look: at, up: [0, 0, -1])
            }
            v = Self.between(v, Self.between(over(-1), over(1), smoothLight(1 - f)), z)
        }
        camera.simdPosition = v.eye
        camera.simdLook(at: v.look, up: v.up, localFront: [0, 0, -1])
    }

    /// How far the leaves are turned for the page between two that [place] is at. Gives how far
    /// the one in the air is, 0 if none.
    private func turn(_ v: Volume, _ z: Float) -> Float {
        let q = place.value - Float(v.base)
        let forward = min(max(q - 1, 0), 1), back = 1 + min(max(q, -1), 0)
        bend(v, 0, back)
        bend(v, 1, forward)
        let air = forward > 0 && forward < 1 ? forward : back > 0 && back < 1 ? back : 0
        if air > 0 { aired = true } else if aired { aired = false; Task { @MainActor in self.onLeaf?(0.5) } }
        return air
    }

    private func run(_ v: Volume, _ t: Float) {
        var down = 0
        for k in v.leaves.indices where !v.starts.isEmpty {
            let u = part(t, v.starts[k], v.starts[k] + v.lasts[k])
            if u > 0.86 { down += 1 }
            bend(v, k, u)
        }
        if down > landed {
            landed = down
            let hard = 0.35 + 0.3 * abs(2 * Double(down) / Double(v.leaves.count) - 1)
            Task { @MainActor in self.onLeaf?(hard) }
        }
    }

    private func bend(_ v: Volume, _ k: Int, _ u: Float) {
        guard u != v.bent[k] || v.flat != flatness else { return }
        v.bent[k] = u
        // The edge is taken first; the rest of the leaf follows it.
        func gone(_ s: Float) -> Float { smooth(min(1, max(0, u * 1.42 - 0.42 * (1 - s)))) }
        let count = v.leaves.count
        let c = MushafShape(read: v.read, flat: flatness).curve(lift: lerp(Float(count - k), Float(k + 1), gone(0.5)) * 0.0011, gone)
        set(v.leaves[k].left, c.page(left: true))
        set(v.leaves[k].right, c.page(left: false))
    }

    private var flatness: Float { smooth(min(max(zoom.value, 0), 1)) }

    /// The pages under the leaves, which flatten as they are read.
    private func lie(_ v: Volume, _ z: Float) {
        guard v.flat != z else { return }
        v.flat = z
        let shape = MushafShape(read: v.read, flat: z), left = shape.curve { _ in 0 }, right = shape.curve { _ in 1 }
        set(v.under.left, left.page(left: true))
        set(v.under.right, right.page(left: false))
        for e in v.edges { set(e.node, e.bend(e.left ? left : right)) }
    }

    private func set(_ node: SCNNode, _ g: SCNGeometry) {
        g.materials = node.geometry?.materials ?? []
        node.geometry = g
    }

    /// The ribbon, lying in the gutter and over the foot of the page, or lifted back out of the way.
    private func strip(_ t: Float, _ lift: (Float) -> Float) -> SCNGeometry {
        let n = 90, h = MushafShape.height, d = (h + 0.3) / Float(n)
        var at = SIMD2<Float>(0.02, -h / 2), its: [SIMD3<Float>] = []
        for i in 0...n {
            let s = Float(i) * d, up = lift(Float(i) / Float(n)), on = 1 - min(1, up * 4)
            its.append([-0.012 + 0.012 * sin(s * 5) + up * 0.1 * sin(s * 4 + t * 5), at.x, at.y])
            let a = up * 3.7 - on * min(1.15, max(0, at.y - h / 2 - 0.004) * 26)
            at += [sin(a) * d, cos(a) * d]
        }
        let g = bentSheet(2, n) { u, v in
            let x = v * Float(n), i = min(Int(x), n - 1), p = its[i] + (its[i + 1] - its[i]) * (x - Float(i))
            return [p.x + (u - 0.5) * 0.026, p.y + 0.012 * abs(u - 0.5), p.z]
        }
        g.materials = [satin]
        return g
    }

}
