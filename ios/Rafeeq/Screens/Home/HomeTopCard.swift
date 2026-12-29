import RafeeqCore
import SwiftUI

/// Home's first card: the prayers, or a way to set a location, and the countdown to Ramadan
/// or another Islamic day at its foot while one is near. It alone follows the clock, so the rest of Home is not drawn
/// again every second.
struct HomeTopCard: View {
    let day: PrayerDay?
    let clock: HomeClock
    let occasions: [Countdown.Occasion]
    let correctHijri: () -> Void

    var body: some View {
        let countdown = Countdown.at(clock.now, occasions)
        VStack(spacing: 0) {
            if let day {
                HomePrayerCard(day: day, clock: clock, correctHijri: correctHijri)
            } else {
                HomeLocationCard()
            }
            if let countdown {
                HomeCountdownFoot(state: countdown, ticked: clock.ticked)
                    .transition(.opacity.combined(with: .move(edge: .bottom)))
            }
        }
        .homeCard()
    }
}
