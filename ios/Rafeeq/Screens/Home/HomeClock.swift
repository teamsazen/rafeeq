import RafeeqCore
import SwiftUI

/// Home's clock: now, ticking every second just after the second turns (waking a hair early
/// or late used to show one second twice and then skip the next). It rests while Home is out
/// of sight and catches up at once on coming back.
@MainActor @Observable
final class HomeClock {
    private(set) var now = LocalDateTime.now()
    /// The day, changing only at midnight, for what needn't be drawn again every second.
    private(set) var today = LocalDate.today()
    /// Whether the last change was a one-second tick, which the countdown rolls to; catching
    /// up after a rest jumps straight there instead of rolling through the gap.
    private(set) var ticked = false

    func run() async {
        tick(rolling: false)
        while !Task.isCancelled {
            let ms = Int(Date().timeIntervalSince1970 * 1000) % 1000
            try? await Task.sleep(for: .milliseconds(1000 - ms + 15), tolerance: .milliseconds(5))
            tick(rolling: true)
        }
    }

    private func tick(rolling: Bool) {
        if ticked != rolling { ticked = rolling }
        now = .now()
        if today != now.date { today = now.date }
    }
}
