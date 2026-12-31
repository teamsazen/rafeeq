import RafeeqCore
import SwiftUI

/// The times of today and tomorrow, in order: what each is and when.
@MainActor func comingTimes(_ now: LocalDateTime = .now()) -> [(key: NotifKey, time: LocalDateTime)] {
    let s = RafeeqCore.Settings.shared
    guard let location = s.location else { return [] }
    return (0...1).flatMap { ahead in
        let date = now.date.plusDays(ahead)
        return PrayerDay.of(location, date, s.calcMethod, s.asrMethod, s.highLatitude).times(ramadan: isRamadan(date)).map { (key: $0.time.notifKey, time: $0.start) }
    }
    .sorted { $0.time < $1.time }
}

/// The next reminder still to come, what it is for and when that is; with all of them off, the next prayer's, to show what one looks like.
@MainActor func comingReminder(_ now: LocalDateTime = .now()) -> (key: NotifKey, time: LocalDateTime)? {
    let settings = RafeeqCore.Settings.shared.notifications
    let coming = comingTimes(now).filter { now < $0.time.plusMinutes(-settings.timing.minutesEarlier) }
    return coming.first { settings.isEnabled($0.key) } ?? coming.first { $0.key.isDailyPrayer }
}

/// When each reminder's time is today, Ramadan's and Eid's too.
@MainActor func reminderTimes() -> [NotifKey: LocalDateTime] {
    let s = RafeeqCore.Settings.shared
    guard let location = s.location else { return [:] }
    let day = PrayerDay.of(location, .today(), s.calcMethod, s.asrMethod, s.highLatitude)
    var times = Dictionary(day.times(ramadan: true).map { ($0.time.notifKey, $0.start) }, uniquingKeysWith: { a, _ in a })
    times[.eid] = day.local(day.today.sunrise).plusMinutes(30)
    return times
}
