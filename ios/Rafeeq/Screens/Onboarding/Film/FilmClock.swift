import SwiftUI

/// The film's clock: how far it has got, and, once it is over or skipped, how far its button has
/// opened into the steps. It stops while the app is away, and at the film's end.
@MainActor @Observable
final class FilmClock {
    /// Seconds into the film.
    private(set) var at = 0.0
    /// The way from Get Started into the steps, 0 to 1.
    private(set) var open = 0.0
    /// A second moment laid over the first while one gives way to the other: when the film is skipped, or shown in stills.
    private(set) var over = 0.0
    private(set) var overAlpha = 0.0
    /// The steps have been opened.
    private(set) var started = false
    /// Told only as they change, unlike [at]: Skip is there, Get Started is there, it has dawned, and which part it is.
    private(set) var skippable = false
    private(set) var ready = false
    private(set) var dawned = false
    private(set) var part = -1
    private(set) var pictures: FilmPictures?

    @ObservationIgnored private var link: CADisplayLink?
    @ObservationIgnored private var last: CFTimeInterval = 0
    @ObservationIgnored private var speed = 0.0
    @ObservationIgnored private var touch: FilmTouch?
    @ObservationIgnored private var still = false

    /// Plays from where it is, once its pictures are made.
    func play(scale: Double, still: Bool) async {
        self.still = still
        if pictures == nil { pictures = await FilmPictures(scale: scale) }
        guard !Task.isCancelled, !started else { return }
        if still {
            await showStills()
        } else {
            touch = touch ?? FilmTouch()
            run()
        }
    }

    func pause() {
        link?.invalidate()
        link = nil
        touch?.stop()
        touch = nil
    }

    /// Into the steps, from the film's end or from wherever it was skipped.
    func start() {
        guard !started else { return }
        if at < FilmTime.hold {
            over = at
            overAlpha = 1
            move(to: FilmTime.hold)
        }
        started = true
        skippable = false
        run()
    }

    /// From the beginning again (the Developer screen).
    func rewind() {
        pause()
        started = false
        open = 0
        speed = 0
        overAlpha = 0
        move(to: 0)
    }

    private func run() {
        guard link == nil else { return }
        let link = CADisplayLink(target: Tick { [weak self] in self?.tick($0) }, selector: #selector(Tick.fire))
        link.preferredFrameRateRange = CAFrameRateRange(minimum: 60, maximum: 120, preferred: 120)
        link.add(to: .main, forMode: .common)
        last = 0
        self.link = link
    }

    private func tick(_ link: CADisplayLink) {
        // Never more than a few frames at once, so that nothing is missed after a pause.
        let now = link.targetTimestamp, step = last == 0 ? 0 : min(max(now - last, 0), 0.05)
        last = now
        if started {
            overAlpha = max(0, overAlpha - step / 0.35)
            // A spring that settles a hair past its place.
            for _ in 0..<4 {
                speed += (130 * (1 - open) - 2 * 0.84 * 130.0.squareRoot() * speed) * step / 4
                open += speed * step / 4
            }
            if still { open = min(1, open + step / 0.3) }
            if overAlpha == 0, abs(1 - open) < 0.0005, abs(speed) < 0.005 || still {
                open = 1
                pause()
            }
            return
        }
        let next = min(at + step, FilmTime.hold)
        if let cue = FilmTime.cues.last(where: { $0.at > at && $0.at <= next }) { touch?.play(cue) }
        move(to: next)
        if next >= FilmTime.hold {
            link.invalidate()
            self.link = nil
        }
    }

    private func move(to t: Double) {
        at = t
        func tell<T: Equatable>(_ key: ReferenceWritableKeyPath<FilmClock, T>, _ value: T) { if self[keyPath: key] != value { self[keyPath: key] = value } }
        tell(\.skippable, t > 4.1 && t < FilmTime.ready)
        tell(\.ready, t >= FilmTime.ready)
        tell(\.dawned, t > FilmTime.dawn + 1.1)
        tell(\.part, t >= FilmTime.fold ? 6 : FilmTime.turns.lastIndex { $0 <= t } ?? -1)
    }

    /// For whoever has asked for less motion: the film's moments, one giving way to the next.
    private func showStills() async {
        for moment in FilmTime.stills where moment > at {
            over = at
            overAlpha = at > 0 ? 1 : 0
            move(to: moment)
            while overAlpha > 0 {
                try? await Task.sleep(for: .milliseconds(16))
                if Task.isCancelled || started { return }
                overAlpha = max(0, overAlpha - 0.05)
            }
            if moment < FilmTime.hold { try? await Task.sleep(for: .seconds(2.4)) }
            if Task.isCancelled || started { return }
        }
    }
}

private final class Tick: NSObject {
    private let action: @MainActor (CADisplayLink) -> Void
    init(_ action: @escaping @MainActor (CADisplayLink) -> Void) { self.action = action }
    @MainActor @objc func fire(_ link: CADisplayLink) { action(link) }
}
