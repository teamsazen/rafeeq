import RafeeqCore
import SwiftUI

/// The day's reminders still to come, the soonest first: what each is for and when it is.
@MainActor func comingReminder(_ now: LocalDateTime = .now()) -> (key: NotifKey, time: LocalDateTime)? {
    let s = RafeeqCore.Settings.shared
    guard let location = s.location else { return nil }
    return (0...1).flatMap { ahead in
        let date = now.date.plusDays(ahead)
        return PrayerDay.of(location, date, s.calcMethod, s.asrMethod, s.highLatitude).times(ramadan: isRamadan(date)).map { ($0.time.notifKey, $0.start) }
    }
    .filter { s.notifications.isEnabled($0.0) && now < $0.1.plusMinutes(-s.notifications.timing.minutesEarlier) }
    .min { $0.1 < $1.1 }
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

/// A reminder as it will come, on a warm card: when, the app's icon, its words and its sound.
struct ReminderPreview: View {
    let label: String
    let key: NotifKey
    let time: LocalDateTime
    @Environment(\.palette) private var p
    @Environment(\.appLanguage) private var language

    var body: some View {
        let s = RafeeqCore.Settings.shared
        let art = PictureCardArt.bell
        VStack(alignment: .leading, spacing: 9) {
            Text(label)
                .homeFont(15, urdu: 17, relativeTo: .subheadline)
                .foregroundStyle(Color.secondary)
                .padding(.leading, 4)
            HStack(spacing: 12) {
                AppLogo(size: 42, corner: 11)
                VStack(alignment: .leading, spacing: 1) {
                    Text(ReminderPlan.title(key, language, friday: time.date.isFriday))
                        .homeFont(16, urdu: 18, .semibold, relativeTo: .callout)
                        .lineLimit(1)
                    Text(ReminderPlan.body(key, language, city: s.location?.city, friday: time.date.isFriday))
                        .homeFont(14, urdu: 15, relativeTo: .footnote)
                        .foregroundStyle(Color.secondary)
                        .lineLimit(2)
                }
                Spacer(minLength: 0)
                if s.notifications.sound(key) != .silent {
                    Image(systemName: "speaker.wave.2.fill")
                        .font(.system(size: 16))
                        .foregroundStyle(p.dark ? Color.secondary : Color(hex: art.deep))
                        .accessibilityHidden(true)
                }
            }
            .padding(12)
            .background(p.dark ? Color(hex: 0x2A3032) : .white, in: .rect(cornerRadius: 20, style: .continuous))
            .shadow(color: Color(hex: art.deep, opacity: p.dark ? 0 : 0.16), radius: 9, y: 4)
        }
        .padding(EdgeInsets(top: 14, leading: 14, bottom: 16, trailing: 14))
        .background(LinearGradient(stops: [.init(color: art.tint(p.dark).opacity(0), location: 0.1), .init(color: art.tint(p.dark), location: 1)], startPoint: .top, endPoint: .bottom))
        .homeCard()
        .accessibilityElement(children: .combine)
    }
}
