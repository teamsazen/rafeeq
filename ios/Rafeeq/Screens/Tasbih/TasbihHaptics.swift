import UIKit

/// The beads under the fingers: a small, dry click for each, a double one where a phrase ends and
/// three where the round does. Never a buzz.
@MainActor
final class TasbihHaptics {
    private let click = UIImpactFeedbackGenerator(style: .rigid)
    private let soft = UIImpactFeedbackGenerator(style: .soft)
    private var ends: Task<Void, Never>?

    func ready() {
        guard TasbihStore.shared.haptics else { return }
        click.prepare()
        soft.prepare()
    }

    func bead() { play { click.impactOccurred(intensity: 0.55) } }

    func takenBack() { play { soft.impactOccurred(intensity: 0.5) } }

    /// The bead comes up against the end: there is none to take back.
    func stop() { play { soft.impactOccurred(intensity: 0.3) } }

    func ended(round: Bool) {
        play {
            click.impactOccurred(intensity: 0.7)
            ends?.cancel()
            ends = Task { [soft, click] in
                for i in 0..<(round ? 2 : 1) {
                    try? await Task.sleep(for: .milliseconds(115))
                    guard !Task.isCancelled else { return }
                    if i == 0 { soft.impactOccurred(intensity: 0.75) } else { click.impactOccurred(intensity: 0.8) }
                }
            }
        }
    }

    private func play(_ tap: () -> Void) {
        guard TasbihStore.shared.haptics else { return }
        tap()
        click.prepare()
    }
}
