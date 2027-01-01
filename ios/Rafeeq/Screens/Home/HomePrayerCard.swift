import RafeeqCore
import SwiftUI

/// Home's main card: the time left until the next prayer, rolling by the second, how far along
/// it is from the last one, and the day's times with their reminders. A tap opens Prayer Times;
/// a long press also offers what the card lists, the Hijri correction and the location.
struct HomePrayerCard: View {
    let day: PrayerDay
    let clock: HomeClock
    let correctHijri: () -> Void
    @Environment(Navigator.self) private var nav
    @Environment(\.accessibilityReduceMotion) private var still
    @ScaledMetric(relativeTo: .largeTitle) private var digits: CGFloat = 42

    private static let six: [DayTime] = [.fajr, .sunrise, .dhuhr, .asr, .maghrib, .isha]

    var body: some View {
        let now = clock.now
        let friday = now.date.isFriday
        // Each prayer keeps its time until the next comes; Isha until the next Fajr.
        let all = day.times(ramadan: isRamadan(now.date))
        let at = Self.six.map { kind in all.first { $0.time == kind }?.start ?? now }
        let current = at.lastIndex { $0 <= now }
        let next = at.firstIndex { $0 > now }
        let nextKind = next.map { Self.six[$0] } ?? .fajr
        let nextAt = next.map { at[$0] } ?? day.local(day.tomorrow.fajr)
        let currentKind = current.map { Self.six[$0] } ?? .isha
        // Before Fajr the last one was yesterday's Isha.
        let currentAt = current.map { at[$0] } ?? at[5].minusDays(1)
        let span = Double(currentAt.millis(until: nextAt))
        let countdown = formatCountdown(millis: now.millis(until: nextAt))
        let rolls = clock.ticked && !still

        Button(action: openPrayerTimes) {
            VStack(alignment: .leading, spacing: 0) {
                VStack(alignment: .leading, spacing: 0) {
                    Text(tr("timeUntilPrayer", tr(nextKind.labelKey(friday: friday))))
                        .homeFont(15, urdu: 16, .semibold, relativeTo: .subheadline)
                        .foregroundStyle(Color.secondary)
                        .contentTransition(.opacity)
                    Text(verbatim: countdown)
                        .font(.system(size: digits, weight: .bold))
                        .monospacedDigit()
                        .tracking(-0.6)
                        .minimumScaleFactor(0.6)
                        .contentTransition(rolls ? .numericText(countsDown: true) : .identity)
                        .animation(rolls ? .snappy(duration: 0.32, extraBounce: 0.12) : nil, value: countdown)
                        // The figures' line is taller than they are.
                        .padding(.vertical, -2)
                    HomeProgressBar(value: span > 0 ? Double(currentAt.millis(until: now)) / span : 0)
                        .padding(.top, 5)
                    HStack {
                        Text(verbatim: "\(tr(currentKind.labelKey(friday: friday))) \(time(currentAt))")
                        Spacer(minLength: 8)
                        Text(verbatim: "\(tr(nextKind.labelKey(friday: friday))) \(time(nextAt))")
                    }
                    .homeFont(13, urdu: 14, relativeTo: .footnote)
                    .monospacedDigit()
                    .foregroundStyle(Color.secondary)
                    .padding(.top, 6)
                }
                .lineLimit(1)
                .padding(.horizontal, 16)
                .padding(.top, 12)
                .accessibilityElement(children: .combine)

                VStack(spacing: 0) {
                    ForEach(all.filter { HomeLayout.shared.showsOnToday($0.time) }) { entry in
                        let isNext = entry.time == nextKind
                        // A span (sunrise, noon, sunset) is on only while it lasts: from sunrise's end to Dhuhr nothing is.
                        let on = entry.end.map { entry.start <= now && now < $0 } ?? (entry.time == currentKind)
                        HomePrayerRow(
                            kind: entry.time,
                            name: tr(entry.time.labelKey(friday: friday)),
                            // After Isha the next one is tomorrow's Fajr.
                            time: isNext && next == nil ? time(nextAt) : timeText(entry),
                            state: on ? .now : isNext ? .next : (entry.end ?? entry.start) <= now ? .past : .later
                        )
                    }
                }
                .padding(.vertical, 10)
                .animation(still ? nil : .smooth(duration: 0.5), value: nextKind)
                .animation(still ? nil : .smooth(duration: 0.5), value: now.minute)
            }
        }
        .buttonStyle(HomePress(scale: 0.985))
        .contextMenu {
            Button(tr("prayerTimes"), systemImage: "clock", action: openPrayerTimes)
            Button(tr("prayerTracker"), systemImage: "checkmark.circle") { nav.push(.prayerTracker) }
            Button(tr("customizeToday"), systemImage: "slider.horizontal.3") { nav.push(.customizeToday) }
            Button(tr("hijriCorrection"), systemImage: "calendar", action: correctHijri)
            Button(tr("location"), systemImage: "location", action: LocationSheet.shared.show)
        }
    }

    private func openPrayerTimes() { nav.push(.prayerTimes) }
}

/// One of the day's times on the prayer card: done (soft), in its time (on the
/// app's colour), next or still to come, with its reminder's bell.
private struct HomePrayerRow: View {
    enum Place { case past, now, next, later }

    let kind: DayTime
    let name: String
    let time: String
    let state: Place
    @Environment(\.palette) private var p
    @ScaledMetric(relativeTo: .callout) private var height: CGFloat = 30
    @ScaledMetric(relativeTo: .callout) private var digits: CGFloat = 16

    var body: some View {
        let bell = RafeeqCore.Settings.shared.notifications.isEnabled(kind.notifKey)
        let weight: Font.Weight = state == .now || state == .next ? .semibold : .regular
        let ink: Color = switch state {
        case .past: .secondary
        case .now: p.checkForeground
        default: .primary
        }
        HStack(spacing: 0) {
            Image(systemName: kind.symbol)
                .font(.system(size: 15))
                .foregroundStyle(state == .now ? ink : state == .next ? p.accent : Color.secondary)
                .frame(width: 18)
                .padding(.trailing, 12)
                .accessibilityHidden(true)
            Text(name)
                .homeFont(16, urdu: 17, weight, relativeTo: .callout)
            if state == .now || state == .next {
                Text(tr(state == .now ? "homeNow" : "homeNext"))
                    .homeFont(14, urdu: 14, .medium, relativeTo: .footnote)
                    .foregroundStyle(state == .now ? ink : p.accent)
                    .padding(.leading, 8)
            }
            Spacer(minLength: 8)
            // Digits, in the system's font in both languages.
            Text(verbatim: time)
                .font(.system(size: digits, weight: weight))
                .monospacedDigit()
                .minimumScaleFactor(0.75)
                .padding(.trailing, 12)
            Image(systemName: bell ? "bell.fill" : "bell.slash")
                .font(.system(size: 13))
                .foregroundStyle(state == .now ? ink : bell ? p.accent : Color(uiColor: .tertiaryLabel))
                .frame(width: 15)
                .accessibilityLabel(tr(bell ? "reminderOn" : "reminderOff"))
        }
        .foregroundStyle(ink)
        .lineLimit(1)
        .padding(.leading, 8)
        .padding(.trailing, 10)
        .frame(height: height)
        .background {
            if state == .now {
                RoundedRectangle(cornerRadius: 10, style: .continuous).fill(p.accent).transition(.opacity)
            }
        }
        .padding(.horizontal, 8)
        .accessibilityElement(children: .combine)
    }
}

private extension DayTime {
    var symbol: String {
        switch self {
        case .suhoor: "fork.knife"
        case .fajr: "sunrise.fill"
        case .sunrise: "sun.horizon.fill"
        case .noon, .dhuhr: "sun.max.fill"
        case .asr: "sun.min.fill"
        case .sunset: "sun.horizon.fill"
        case .iftar: "fork.knife"
        case .maghrib: "sunset.fill"
        case .isha: "moon.stars.fill"
        case .tahajjud: "moon.zzz.fill"
        }
    }
}

/// In the prayer card's place until there is a location: a way to set one.
struct HomeLocationCard: View {
    @Environment(\.palette) private var p

    var body: some View {
        Button(action: LocationSheet.shared.show) {
            HStack(spacing: 12) {
                Image(systemName: "location.fill")
                    .foregroundStyle(p.accent)
                Text(tr("setLocationForPrayerTimes"))
                    .settingsFont(.body)
                    .fontWeight(.semibold)
                    .foregroundStyle(Color.primary)
                    .multilineTextAlignment(.leading)
                Spacer(minLength: 0)
                Image(systemName: "chevron.forward")
                    .font(.system(size: 13, weight: .semibold))
                    .foregroundStyle(Color(uiColor: .tertiaryLabel))
            }
            .padding(16)
        }
        .buttonStyle(HomePress(scale: 0.985))
    }
}
