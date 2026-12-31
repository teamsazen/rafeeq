import RafeeqCore
import SwiftUI

/// A coming day: its icon on its colour and its name, its Hijri and Gregorian dates, and how soon (the soonest
/// in the app's colour). A tap turns the calendar to it.
struct CalendarUpcomingRow: View {
    let day: UpcomingDay
    let soonest: Bool
    let action: () -> Void
    @Environment(\.palette) private var p
    @Environment(\.appLanguage) private var language

    var body: some View {
        let soon = switch day.daysLeft {
        case 0: tr("homeToday")
        case 1: tr("calendarTomorrow")
        default: tr("calendarInDays", localNumber(day.daysLeft))
        }
        let calendar = Calendar(identifier: .gregorian)
        let date = calendar.date(from: DateComponents(year: day.date.year, month: day.date.month, day: day.date.day)) ?? Date()
        let gregorian = date.formatted(Date.FormatStyle(locale: Locale(identifier: language.code), calendar: calendar).weekday(.abbreviated).day().month(.wide))
        Button(action: action) {
            HStack(spacing: 14) {
                Icon(day.kind.icon, day.kind.art.ink(p.dark), 22)
                    .frame(width: 42, height: 42)
                    .background(p.dark ? Color(hex: day.kind.art.deep).mix(.black, 0.5) : Color(hex: day.kind.art.light), in: .rect(cornerRadius: 14, style: .continuous))
                VStack(alignment: .leading, spacing: 1) {
                    Text(tr(day.kind.title))
                        .homeFont(17, urdu: 19, .semibold, relativeTo: .body)
                        .foregroundStyle(Color.primary)
                    Text(verbatim: "\(localNumber(day.day)) \(hijriMonth(day.month.month)) · \(gregorian)")
                        .homeFont(14, urdu: 15, relativeTo: .footnote)
                        .foregroundStyle(Color.secondary)
                }
                Spacer(minLength: 8)
                Text(soon)
                    .homeFont(14, urdu: 15, .medium, relativeTo: .footnote)
                    .foregroundStyle(soonest ? p.accent : Color.secondary)
            }
            .lineLimit(1)
            .contentShape(.rect)
        }
    }
}

private extension IslamicDay {
    var art: PictureCardArt {
        switch self {
        case .newYear, .rabiulAwwal: .place
        case .ashura, .ramadan: .quran
        case .shabeBarat, .eidUlFitr: .mosque
        case .arafah, .eidUlAdha: .bell
        }
    }
}
