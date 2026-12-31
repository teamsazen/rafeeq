import RafeeqCore
import SwiftUI

/// The day shown, with its Hijri date, between arrows to the days beside it; a tap on it comes
/// back to today.
struct PrayerDayTurner: View {
    let date: LocalDate
    let turned: Int
    let turn: (Int) -> Void
    @Environment(\.appLanguage) private var language
    @Environment(\.palette) private var p

    var body: some View {
        HStack(spacing: 8) {
            StepButton(symbol: "chevron.backward", label: tr("dayBefore")) { turn(-1) }
            Button { turn(0) } label: {
                VStack(spacing: 0) {
                    Text(title)
                        .homeFont(17, urdu: 19, .semibold, relativeTo: .headline)
                        .foregroundStyle(Color.primary)
                    Text(turned == 0 ? hijriShort(RafeeqCore.Settings.shared.hijriCorrection.hijri(date)) : tr("backToToday"))
                        .homeFont(14, urdu: 15, turned == 0 ? .regular : .medium, relativeTo: .footnote)
                        .foregroundStyle(turned == 0 ? Color.secondary : p.accent)
                }
                .lineLimit(1)
                .contentTransition(.opacity)
                .frame(maxWidth: .infinity)
                .contentShape(.rect)
            }
            .buttonStyle(HomePress())
            .disabled(turned == 0)
            StepButton(symbol: "chevron.forward", label: tr("dayAfter")) { turn(1) }
        }
        .padding(.horizontal, 6)
        .padding(.vertical, 12)
    }

    private var title: String {
        let calendar = Calendar(identifier: .gregorian)
        let day = calendar.date(from: DateComponents(year: date.year, month: date.month, day: date.day)) ?? .now
        let style = Date.FormatStyle(locale: Locale(identifier: language.code), calendar: calendar)
        let name = switch turned {
        case 0: tr("homeToday")
        case 1: tr("calendarTomorrow")
        default: day.formatted(style.weekday(.wide))
        }
        return "\(name)\(language.rtl ? "، " : ", ")\(date.day) \(day.formatted(style.month(.wide)))"
    }
}

/// A round arrow that turns a day or a month.
struct StepButton: View {
    let symbol: String
    let label: String
    var fill = HomeStyle.card
    let action: () -> Void

    var body: some View {
        Button(action: action) {
            Image(systemName: symbol)
                .font(.system(size: 16, weight: .semibold))
                .foregroundStyle(Color.primary)
                .frame(width: 44, height: 44)
                .background(fill, in: Circle())
                .contentShape(Circle())
        }
        .buttonStyle(HomePress(scale: 0.88))
        .accessibilityLabel(label)
    }
}
