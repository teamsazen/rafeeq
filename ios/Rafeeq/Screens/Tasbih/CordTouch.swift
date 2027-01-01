import SwiftUI
import UIKit

/// The page as one big bead: a tap counts as the finger lifts, and two thumbs can take turns. A
/// swipe along the cord holds one bead under the finger: onwards counts it, back takes one back.
struct CordTouch: UIViewRepresentable {
    let vertical: Bool
    /// How far a finger moves one bead.
    let bead: CGFloat
    let motion: CordMotion
    let count: () -> Void
    let undo: () -> Void

    func makeUIView(context: Context) -> Surface { Surface() }

    func updateUIView(_ view: Surface, context: Context) { view.cord = self }

    final class Surface: UIView {
        /// Travel before a touch becomes a swipe.
        private static let slop: CGFloat = 9
        /// A touch that wandered further than this was no tap.
        private static let reach: CGFloat = 24
        /// A short touch that slid less than this is still a tap.
        private static let slip: CGFloat = 16

        var cord: CordTouch?
        private var starts: [UITouch: (at: CGPoint, time: TimeInterval)] = [:]
        private var swiper: UITouch?
        private var track: [(time: TimeInterval, at: CGFloat)] = []
        private weak var held: UIGestureRecognizer?

        override init(frame: CGRect) {
            super.init(frame: frame)
            isMultipleTouchEnabled = true
            isAccessibilityElement = false
        }

        @available(*, unavailable) required init?(coder: NSCoder) { nil }

        /// A swipe along the beads must not leave the page: the system's swipe from anywhere is off
        /// while the page is open, the one from the edge stays.
        override func didMoveToWindow() {
            super.didMoveToWindow()
            guard #available(iOS 26, *) else { return }
            if window == nil {
                held?.isEnabled = true
                return
            }
            var next: UIResponder? = self
            while let now = next {
                if let nav = (now as? UIViewController)?.navigationController {
                    held = nav.interactiveContentPopGestureRecognizer
                    held?.isEnabled = false
                    return
                }
                next = now.next
            }
        }

        private func along(_ point: CGPoint) -> CGFloat { cord?.vertical == true ? point.y : -point.x }

        override func touchesBegan(_ touches: Set<UITouch>, with event: UIEvent?) {
            for touch in touches { starts[touch] = (touch.location(in: self), touch.timestamp) }
        }

        override func touchesMoved(_ touches: Set<UITouch>, with event: UIEvent?) {
            guard let cord else { return }
            for touch in touches {
                let at = along(touch.location(in: self))
                if touch === swiper {
                    let before = track.last?.at ?? at
                    track.append((touch.timestamp, at))
                    if track.count > 8 { track.removeFirst() }
                    take(cord.motion.drag(Double((at - before) / cord.bead)))
                } else if swiper == nil, let start = starts[touch], abs(at - along(start.at)) >= Self.slop {
                    swiper = touch
                    track = [(touch.timestamp, at)]
                    cord.motion.grab()
                    // A busy phone may hand over a long way at once.
                    take(cord.motion.drag(Double(past(at - along(start.at)) / cord.bead)))
                }
            }
        }

        override func touchesEnded(_ touches: Set<UITouch>, with event: UIEvent?) {
            guard let cord else { return }
            for touch in touches {
                let start = starts.removeValue(forKey: touch)
                if touch === swiper {
                    swiper = nil
                    let step = cord.motion.release(velocity: Double(speed(until: touch.timestamp) / cord.bead))
                    if let start, step == nil, touch.timestamp - start.time < 0.25, abs(along(touch.location(in: self)) - along(start.at)) < Self.slip {
                        cord.count()
                    } else {
                        take(step)
                    }
                } else if let start {
                    let end = touch.location(in: self), way = along(end) - along(start.at)
                    if hypot(end.x - start.at.x, end.y - start.at.y) < Self.reach {
                        cord.count()
                    } else if swiper == nil, abs(way) >= Self.slop {
                        // The whole swipe came in one go.
                        cord.motion.grab()
                        take(cord.motion.drag(Double(past(way) / cord.bead)))
                        take(cord.motion.release(velocity: 0))
                    }
                }
            }
        }

        override func touchesCancelled(_ touches: Set<UITouch>, with event: UIEvent?) {
            for touch in touches {
                starts[touch] = nil
                if touch === swiper {
                    swiper = nil
                    cord?.motion.cancel()
                }
            }
        }

        /// What is left of a way once it has become a swipe.
        private func past(_ way: CGFloat) -> CGFloat { way > 0 ? max(0, way - Self.slop) : min(0, way + Self.slop) }

        /// The finger's speed over its last moments, in points a second.
        private func speed(until now: TimeInterval) -> CGFloat {
            guard let end = track.last, now - end.time < 0.08, let start = track.first(where: { end.time - $0.time < 0.1 }), end.time > start.time else { return 0 }
            return (end.at - start.at) / (end.time - start.time)
        }

        private func take(_ step: Int?) {
            if step == 1 { cord?.count() } else if step != nil { cord?.undo() }
        }
    }
}
