import RafeeqCore
import SwiftUI

/// The chosen day over that night's sky, with the moon as it will stand in it, and the main day
/// of the year it is, if one.
struct CalendarNightCard: View {
    let day: DayKey
    let date: LocalDate
    let today: Bool
    @Environment(\.appLanguage) private var language
    @Environment(\.accessibilityReduceMotion) private var still

    var body: some View {
        let calendar = Calendar(identifier: .gregorian)
        let when = calendar.date(from: DateComponents(year: date.year, month: date.month, day: date.day)) ?? .now
        let style = Date.FormatStyle(locale: Locale(identifier: language.code), calendar: calendar)
        let weekday = when.formatted(style.weekday(.wide))
        let special = IslamicDay.allCases.first { $0.month == day.month && $0.day == day.day }
        VStack(alignment: .leading, spacing: 4) {
            Text(today ? "\(tr("homeToday"))\(language.rtl ? "، " : ", ")\(weekday)" : weekday)
                .homeFont(15, urdu: 17, .medium, relativeTo: .subheadline)
                .foregroundStyle(.white.opacity(0.85))
            Text(verbatim: "\(localNumber(day.day)) \(hijriMonth(day.month))")
                .homeFont(36, urdu: 34, .bold, relativeTo: .largeTitle)
            Text(verbatim: "\(localNumber(day.year)) · \(date.day) \(when.formatted(style.month(.wide))) \(String(date.year))")
                .homeFont(15, urdu: 16, relativeTo: .subheadline)
                .foregroundStyle(.white.opacity(0.85))
            if let special {
                Text(tr(special.title))
                    .homeFont(15, urdu: 17, .semibold, relativeTo: .subheadline)
                    .foregroundStyle(HomeStyle.gold)
            }
        }
        .foregroundStyle(.white)
        .lineLimit(1)
        .minimumScaleFactor(0.6)
        .contentTransition(.opacity)
        .padding(.leading, 20)
        .padding(.trailing, 150)
        .frame(maxWidth: .infinity, minHeight: 188, maxHeight: 188, alignment: .leading)
        .background {
            CalendarNightSky(phase: moonPhase(date), settled: moonPhase(date), rtl: language.rtl)
                .animation(still ? nil : .smooth(duration: 0.5), value: date)
                .environment(\.layoutDirection, .leftToRight)
                .accessibilityHidden(true)
        }
        .homeCard()
        .accessibilityElement(children: .combine)
    }
}

/// The night, its stars away from the words, and the moon, which turns from one phase to the next.
private struct CalendarNightSky: View, @MainActor Animatable {
    var phase: Double
    /// Where it stops.
    let settled: Double
    let rtl: Bool
    var animatableData: Double {
        get { phase }
        set { phase = newValue }
    }

    var body: some View {
        Canvas { c, size in
            c.fill(Path(CGRect(origin: .zero, size: size)), with: .linearGradient(
                Gradient(stops: [.init(color: Color(hex: 0x0C1330), location: 0), .init(color: Color(hex: 0x25346A), location: 0.7), .init(color: Color(hex: 0x4C5490), location: 1)]),
                startPoint: .zero, endPoint: CGPoint(x: 0, y: size.height)))
            c.stars(90, in: size) { $0.y > 34 && $0.y < size.height - 34 && (rtl ? $0.x > 160 : $0.x < size.width - 160) }
            let at = CGPoint(x: rtl ? 82 : size.width - 82, y: size.height * 0.48)
            c.glow(at, 119, Color(hex: 0xFFEFC0).opacity(0.32))
            c.moon(at, 54, phase, turning: phase != settled)
        }
    }
}
