import Observation
import QuartzCore
import RafeeqCore

/// A weight on a spring that can be moved, kicked and sent elsewhere at any moment: it goes on
/// from where it is, as fast as it was going.
struct BeadSpring {
    private(set) var value: Double
    private var velocity = 0.0
    private var goal: Double
    private var stiffness: Double
    private var damping: Double

    init(_ start: Double, stiffness: Double = 520, damping: Double = 0.68) {
        value = start
        goal = start
        self.stiffness = stiffness
        self.damping = damping
    }

    var resting: Bool { abs(value - goal) < 0.001 && abs(velocity) < 0.02 }

    mutating func aim(_ target: Double, stiffness: Double, damping: Double) {
        goal = target
        self.stiffness = stiffness
        self.damping = damping
    }

    mutating func shift(by distance: Double) { value += distance }
    mutating func kick(_ speed: Double) { velocity += speed }

    mutating func step(_ time: Double) {
        guard !resting else {
            value = goal
            velocity = 0
            return
        }
        var left = time
        while left > 0 {
            let dt = min(left, 1 / 480)
            velocity += (-stiffness * (value - goal) - 2 * damping * stiffness.squareRoot() * velocity) * dt
            value += velocity * dt
            left -= dt
        }
    }
}

/// Everything that moves on the cord, on the screen's own frames (up to 120 a second), and only
/// while something moves.
@MainActor @Observable
final class CordMotion: NSObject {
    /// The count as the beads show it, with parts of a bead in between.
    private(set) var value: Double
    /// How far the cord is swung; it rests at 0.
    private(set) var swing = 0.0
    /// The beads' way in, from 0 to 1.
    private(set) var entered = 0.0
    /// The light that runs along the beads as a round ends, from 0 to 1.
    private(set) var light = 1.0

    @ObservationIgnored var still = false { didSet { if still { entered = 1 } } }
    @ObservationIgnored private var place: BeadSpring
    @ObservationIgnored private var sway = BeadSpring(0, stiffness: 62, damping: 0.16)
    @ObservationIgnored private var swipe: BeadSwipe?
    @ObservationIgnored private var total: Int
    @ObservationIgnored private var link: CADisplayLink?
    @ObservationIgnored private var last: Double?

    init(total: Int) {
        self.total = total
        value = Double(total)
        place = BeadSpring(Double(total))
    }

    func start() {
        guard link == nil else { return }
        let link = CADisplayLink(target: self, selector: #selector(frame))
        link.preferredFrameRateRange = CAFrameRateRange(minimum: 60, maximum: 120, preferred: 120)
        link.add(to: .main, forMode: .common)
        self.link = link
    }

    /// The link holds on to this, so it has to be stopped to let it go.
    func stop() {
        link?.invalidate()
        link = nil
        last = nil
    }

    /// Another dhikr: its beads are there at once.
    func jump(to total: Int) {
        self.total = total
        place = BeadSpring(Double(total))
        entered = still ? 1 : 0
        start()
    }

    func follow(_ total: Int) {
        // A reset runs the beads back in one sweep.
        let far = abs(Double(total) - place.value) > 4
        self.total = total
        place.aim(Double(total), stiffness: far ? 45 : 520, damping: far ? 1 : 0.68)
        start()
    }

    func grab() { swipe = BeadSwipe(canGoBack: total > 0) }

    /// Moves the bead with the finger: 1 or -1 when it slips past the thumb, 0 when there is none to take back.
    func drag(_ beads: Double) -> Int? {
        let step = accept(swipe?.move(by: beads))
        // The cord gives a little towards the finger.
        if !still { sway.kick(beads * 1.6) }
        value = place.value + pull
        start()
        return step
    }

    func release(velocity: Double) -> Int? {
        let step = accept(swipe?.lift(velocity: velocity))
        drop()
        place.kick(min(max(velocity, -12), 12))
        return step
    }

    func cancel() { drop() }

    func nudge(_ force: Double) {
        guard !still else { return }
        sway.kick(force * 5)
        start()
    }

    func shine() {
        guard !still else { return }
        light = 0
        start()
    }

    private var pull: Double { swipe.map { $0.shown - Double($0.step ?? 0) } ?? 0 }

    private func drop() {
        place.shift(by: pull)
        swipe = nil
        start()
    }

    /// The count is about to follow, so the beads already stand one further.
    private func accept(_ step: Int?) -> Int? {
        if let step, step != 0 {
            place.shift(by: Double(step))
            total += step
            place.aim(Double(total), stiffness: 520, damping: 0.68)
        }
        return step
    }

    @objc private func frame(_ link: CADisplayLink) {
        let time = min(link.targetTimestamp - (last ?? link.timestamp), 0.05)
        last = link.targetTimestamp
        place.step(time)
        sway.step(time)
        value = place.value + pull
        swing = sway.value
        if entered < 1 { entered = min(entered + time / 0.95, 1) }
        if light < 1 { light = min(light + time / 1.1, 1) }
        if place.resting && swipe == nil && sway.resting && entered == 1 && light == 1 { stop() }
    }
}
