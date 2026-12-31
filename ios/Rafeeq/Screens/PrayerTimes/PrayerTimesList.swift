import RafeeqCore
import SwiftUI

/// The list of Prayer Times: the sky, the day with the arrows that turn it, and its times (the
/// settings that make them are in the menu at the top).
struct PrayerTimesList: View {
    let location: UserLocation
    @Environment(Navigator.self) private var nav
    @Environment(\.layoutDirection) private var direction
    @Environment(\.accessibilityReduceMotion) private var still
    /// Days from today: the arrows and a swipe turn it.
    @State private var turned = 0

    private static let six: [DayTime] = [.fajr, .sunrise, .dhuhr, .asr, .maghrib, .isha]

    var body: some View {
        // Ticks on the minute, so the sun and the lit time move on while the screen is open.
        TimelineView(.everyMinute) { _ in list(.now()) }
    }

    private func list(_ now: LocalDateTime) -> some View {
        let settings = RafeeqCore.Settings.shared
        let date = now.date.plusDays(turned)
        let day = PrayerDay.of(location, date, settings.calcMethod, settings.asrMethod, settings.highLatitude)
        let entries = day.times(ramadan: isRamadan(date))
        let hijri = settings.hijriCorrection.hijri(date)
        // As on Home: each prayer keeps its time until the next one comes, Fajr until sunrise, and a span only while it lasts.
        let current = Self.six.last { kind in entries.first { $0.time == kind }.map { $0.start <= now } ?? false } ?? .isha
        let isOn = { (entry: DayTimeEntry) in
            turned == 0 && (entry.end.map { entry.start <= now && now < $0 } ?? (entry.time == current))
        }
        return List {
            Section {
                PrayerSkyCard(day: day, now: now, today: turned == 0, friday: date.isFriday,
                              running: entries.first { isOn($0) && ($0.time.isPrayer || $0.time == .sunrise) }?.time)
                    .gesture(DragGesture(minimumDistance: 20).onEnded { value in
                        let dx = value.translation.width
                        if abs(dx) > 56 { turn((direction == .rightToLeft ? dx > 0 : dx < 0) ? 1 : -1) }
                    })
                    .cardRow()
                PrayerDayTurner(date: date, turned: turned, turn: turn)
                    .cardRow()
            }
            .listSectionSpacing(0)
            Section {
                ForEach(entries) { entry in
                    PrayerTimeRow(icon: entry.time.icon, name: tr(entry.time.labelKey(friday: date.isFriday)), time: timeText(entry),
                                  bell: settings.notifications.isEnabled(entry.time.notifKey), on: isOn(entry)) {
                        nav.push(.notificationEditor(entry.time.notifKey.stored))
                    }
                }
                // Eid prayer, half an hour after sunrise, from the last days of Ramadan to 1 Shawwal.
                if let hijri, (hijri.month == 9 && hijri.day >= 29) || (hijri.month == 10 && hijri.day == 1) {
                    PrayerTimeRow(icon: .mosque, name: tr("eidPrayer"), time: time(day.local(day.today.sunrise).plusMinutes(30)),
                                  bell: settings.notifications.isEnabled(.eid), on: false) {
                        nav.push(.notificationEditor(NotifKey.eid.stored))
                    }
                }
            } footer: {
                Text(tr("prayerTimesFooter")).settingsFont(.footnote)
            }
        }
        .listStyle(.insetGrouped)
        .readableMargins()
        .contentMargins(.top, 4, for: .scrollContent)
        .haptic(.selection, trigger: turned)
    }

    private func turn(_ days: Int) {
        withAnimation(still ? nil : .smooth(duration: 0.3)) { turned = days == 0 ? 0 : turned + days }
    }
}
