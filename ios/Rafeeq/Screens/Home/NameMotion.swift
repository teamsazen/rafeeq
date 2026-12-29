import SwiftUI

/// A value on a spring.
struct NameSpring {
    var at: CGFloat
    let stiffness: CGFloat
    private var speed: CGFloat = 0

    init(_ at: CGFloat, _ stiffness: CGFloat) {
        self.at = at
        self.stiffness = stiffness
    }

    mutating func to(_ target: CGFloat, damping: CGFloat, _ dt: CGFloat) {
        speed += ((target - at) * stiffness - speed * damping) * dt
        at += speed * dt
    }

    func moving(_ target: CGFloat) -> Bool { abs(at - target) > 0.002 || abs(speed) > 0.01 }
}

/// How the card of the name of the day moves, as the Android app's HomeName.kt: worked out once a
/// frame and only while something is moving, in points and seconds. [tick] changes with every
/// frame, for the drawing to follow.
@MainActor @Observable
final class NameMotion {
    struct Wave {
        let at: CGPoint
        let start: CGFloat
    }

    nonisolated static let card: CGFloat = 236
    /// The middle of the name, from the card's top.
    nonisolated static let middle: CGFloat = 112
    private static let never: CGFloat = 1e9

    private(set) var tick = 0

    @ObservationIgnored var width: CGFloat = 0 {
        didSet {
            guard width != oldValue, !holding else { return }
            origin = CGPoint(x: width / 2, y: Self.middle)
            finger = origin
        }
    }
    @ObservationIgnored private let still: Bool
    @ObservationIgnored private var first: Bool
    @ObservationIgnored private let onOpen: () -> Void
    @ObservationIgnored private(set) var clock: CGFloat = 0
    @ObservationIgnored private var shownAt: CGFloat = 0
    @ObservationIgnored private var openAt = NameMotion.never
    @ObservationIgnored private var visible = false
    @ObservationIgnored private(set) var holding = false
    @ObservationIgnored private(set) var waves: [Wave] = []
    /// Where the dust gathers from.
    @ObservationIgnored private(set) var origin = CGPoint.zero
    @ObservationIgnored var finger = CGPoint.zero
    @ObservationIgnored private(set) var held = NameSpring(0, 170)
    @ObservationIgnored private(set) var leanX = NameSpring(0, 190)
    @ObservationIgnored private(set) var leanY = NameSpring(0, 190)
    @ObservationIgnored private(set) var press = NameSpring(1, 320)

    /// How much of the name's ink shows, and of the words under it.
    @ObservationIgnored private(set) var ink: CGFloat
    @ObservationIgnored private(set) var words: CGFloat
    @ObservationIgnored private(set) var grown: CGFloat = 1
    @ObservationIgnored private(set) var sweep: CGFloat = -1
    @ObservationIgnored private var link: CADisplayLink?
    @ObservationIgnored private var last: CFTimeInterval?

    init(still: Bool, first: Bool, onOpen: @escaping () -> Void) {
        self.still = still
        self.first = first
        self.onOpen = onOpen
        ink = still ? 1 : 0
        words = ink
    }

    /// Seconds since the dust began to gather; below zero before it.
    var since: CGFloat { clock - openAt }
    var gathering: Bool { first && visible && since < 1.5 }
    var age: CGFloat { clock - shownAt }
    /// How far round the finger the name is dust.
    var parted: CGFloat { ink > 0.5 ? 64 * min(max(held.at, 0), 1.2) : 0 }

    private var busy: Bool {
        !still && visible && (age < 3 || first && since < 2.4 || !waves.isEmpty || holding || held.moving(0)
            || leanX.moving(0) || leanY.moving(0) || press.moving(1))
    }

    func seen(_ now: Bool) {
        guard !still, now != visible else { return }
        visible = now
        if now {
            shownAt = clock
            origin = CGPoint(x: width / 2, y: Self.middle)
            openAt = first ? clock + 1.5 : Self.never
            wake()
        } else {
            // Once gathered, it only fades in from then on.
            if first && since > 0 { first = false }
            waves = []
            ink = 0
            words = 0
            tick += 1
        }
    }

    /// Lets the dust gather now, from [at]; false if it already has.
    func openNow(_ at: CGPoint) -> Bool {
        guard first, since < 0, !still else { return false }
        openAt = clock
        origin = at
        return true
    }

    func wave(_ at: CGPoint) {
        guard !still else { return }
        waves.append(Wave(at: at, start: clock))
        wake()
    }

    func hold(_ at: CGPoint) {
        guard !still else { return }
        finger = at
        holding = true
        wake()
    }

    func release() { holding = false }

    // MARK: Frames

    private func wake() {
        guard link == nil, busy else { return }
        last = nil
        link = CADisplayLink(target: Frames { [weak self] in self?.frame($0) }, selector: #selector(Frames.step))
        link?.add(to: .main, forMode: .common)
    }

    private func frame(_ now: CFTimeInterval) {
        step(min(max(now - (last ?? now), 0), 0.033))
        last = now
        if !busy {
            link?.invalidate()
            link = nil
        }
    }

    /// The display link keeps its target, so it is given this and not the card.
    private final class Frames: NSObject {
        let action: (CFTimeInterval) -> Void
        init(_ action: @escaping (CFTimeInterval) -> Void) { self.action = action }
        @objc func step(_ link: CADisplayLink) { action(link.timestamp) }
    }

    private func step(_ dt: CGFloat) {
        clock += dt
        held.to(holding ? 1 : 0, damping: 22, dt)
        leanX.to(holding ? (finger.y - Self.card / 2) / Self.card * -13 : 0, damping: holding ? 26 : 15, dt)
        leanY.to(holding ? (finger.x - width / 2) / width * 13 : 0, damping: holding ? 26 : 15, dt)
        press.to(holding ? 0.975 : 1, damping: holding ? 32 : 18, dt)
        grown = 1
        if first {
            if since >= 0 && since - dt < 0 { onOpen() }
            ink = Self.easeInOut((since - 0.62) / 0.6)
            words = Self.easeOut((since - 0.95) / 0.55)
            sweep = (since - 1.25) / 0.95
        } else {
            ink = Self.easeOut(age / 0.6)
            grown = 0.95 + 0.05 * ink
            words = Self.easeOut((age - 0.15) / 0.5)
            sweep = (age - 0.35) / 0.95
        }
        waves.removeAll { clock - $0.start > 1.2 }
        for wave in waves {
            let u = clock - wave.start
            grown *= 1 + 0.035 * sin(min(u / 0.55, 1) * .pi)
            if u > 0.1 && u < 1.05 { sweep = (u - 0.1) / 0.9 }
        }
        tick += 1
    }

    nonisolated static func easeOut(_ t: CGFloat) -> CGFloat { 1 - pow(1 - min(max(t, 0), 1), 3) }
    nonisolated static func easeInOut(_ t: CGFloat) -> CGFloat {
        let t = min(max(t, 0), 1)
        return t < 0.5 ? 4 * t * t * t : 1 - pow(2 - 2 * t, 3) / 2
    }
}
