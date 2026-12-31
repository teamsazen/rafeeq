import RafeeqCore
import SwiftUI

/// A month on the calendar's card: its Hijri name and the Gregorian months it spans (or, on
/// another month, the way back to today), the arrows that turn it, the weekdays and the days. A sideways swipe turns it too, the next
/// month lying the way the language reads.
struct CalendarMonthCard: View {
    let month: HijriMonth
    let forward: Bool
    let gregorian: (Int) -> LocalDate?
    let isToday: (Int) -> Bool
    let isSelected: (Int) -> Bool
    let select: (Int) -> Void
    let step: (Int) -> Void
    /// Back to today; nil when this month is shown.
    let toToday: (() -> Void)?
    @Environment(\.palette) private var p
    @Environment(\.appLanguage) private var language
    @Environment(\.layoutDirection) private var direction
    @Environment(\.accessibilityReduceMotion) private var still

    var body: some View {
        let days = HijriDate.daysInMonth(month.year, month.month) ?? 30
        VStack(spacing: 12) {
            HStack(spacing: 8) {
                Button { toToday?() } label: {
                    VStack(alignment: .leading, spacing: 1) {
                        Text(verbatim: "\(hijriMonth(month.month)) \(localNumber(month.year))")
                            .homeFont(20, urdu: 22, .bold, relativeTo: .title3)
                            .foregroundStyle(Color.primary)
                        Text(toToday == nil ? span(gregorian(1), gregorian(days)) : tr("backToToday"))
                            .homeFont(14, urdu: 15, toToday == nil ? .regular : .medium, relativeTo: .footnote)
                            .foregroundStyle(toToday == nil ? Color.secondary : p.accent)
                    }
                    .lineLimit(1)
                    .contentTransition(.opacity)
                    .frame(maxWidth: .infinity, alignment: .leading)
                    .contentShape(.rect)
                }
                .buttonStyle(HomePress(scale: 0.98))
                .disabled(toToday == nil)
                StepButton(symbol: "chevron.backward", label: tr("monthBefore"), fill: HomeStyle.track) { step(-1) }
                StepButton(symbol: "chevron.forward", label: tr("monthAfter"), fill: HomeStyle.track) { step(1) }
            }
            .padding(.leading, 8)
            CalendarWeekdays()
            CalendarDayGrid(
                firstWeekday: gregorian(1)?.dayOfWeek ?? 1,
                days: days,
                gregorian: gregorian,
                isSpecial: { day in IslamicDay.allCases.contains { $0.month == month.month && $0.day == day } },
                isToday: isToday,
                isSelected: isSelected,
                select: select
            )
            .id(month)
            .transition(still ? .opacity : .asymmetric(
                insertion: .move(edge: forward ? .trailing : .leading).combined(with: .opacity),
                removal: .move(edge: forward ? .leading : .trailing).combined(with: .opacity)
            ))
        }
        .padding(EdgeInsets(top: 12, leading: 8, bottom: 10, trailing: 8))
        .homeCard()
        .gesture(DragGesture(minimumDistance: 20).onEnded { value in
            let dx = value.translation.width
            if abs(dx) > 64 { step((direction == .rightToLeft ? dx > 0 : dx < 0) ? 1 : -1) }
        })
        .haptic(.selection, trigger: month)
    }

    /// "December – January", or one month when the Hijri month sits in one.
    private func span(_ first: LocalDate?, _ last: LocalDate?) -> String {
        guard let first, let last else { return "" }
        let calendar = Calendar(identifier: .gregorian)
        let style = Date.FormatStyle(locale: Locale(identifier: language.code), calendar: calendar).month(.wide)
        func text(_ d: LocalDate) -> String {
            (calendar.date(from: DateComponents(year: d.year, month: d.month, day: d.day)) ?? .now).formatted(style)
        }
        let a = text(first), b = text(last)
        return a == b ? a : "\(a) – \(b)"
    }
}
