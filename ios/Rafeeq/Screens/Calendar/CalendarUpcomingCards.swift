import RafeeqCore
import SwiftUI

/// The main days of the coming year, each under a picture of its own: the soonest large, the rest
/// beneath it in columns, each going where there is most room. A tap turns the calendar to it.
struct CalendarUpcomingCards: View {
    let days: [UpcomingDay]
    let open: (UpcomingDay) -> Void

    /// The heights of the pictures, uneven so the columns don't line up.
    private static let heights: [CGFloat] = [168, 132, 146, 178, 128, 158, 142]

    var body: some View {
        VStack(spacing: HomeStyle.gap) {
            if let first = days.first {
                NearestDayCard(day: first) { open(first) }
            }
            StaggeredGrid(least: 152) {
                ForEach(Array(days.dropFirst().enumerated()), id: \.element.id) { i, day in
                    ComingDayCard(day: day, height: Self.heights[i % Self.heights.count]) { open(day) }
                }
            }
        }
    }
}

private struct NearestDayCard: View {
    let day: UpcomingDay
    let action: () -> Void
    @Environment(\.palette) private var p
    @Environment(\.appLanguage) private var language

    var body: some View {
        let ink = day.kind.ink(p.dark)
        Button(action: action) {
            VStack(spacing: 0) {
                EventScene(day: day).frame(height: 176)
                HStack(spacing: 12) {
                    VStack(alignment: .leading, spacing: language.rtl ? 7 : 1) {
                        Text(tr(day.kind.title)).homeFont(20, urdu: 23, .semibold, relativeTo: .title3).foregroundStyle(Color.primary)
                        Text(verbatim: day.gregorian(language)).homeFont(15, urdu: 16, relativeTo: .subheadline).foregroundStyle(Color.secondary)
                    }
                    Spacer(minLength: 0)
                    if day.daysLeft < 2 {
                        Text(day.soon).homeFont(18, urdu: 21, .bold, relativeTo: .headline)
                    } else {
                        VStack(spacing: 0) {
                            Text(localNumber(day.daysLeft)).font(.system(size: 30, weight: .bold)).monospacedDigit().tracking(-0.8)
                            Text(tr("calendarDays")).homeFont(13, urdu: 15, .medium, relativeTo: .footnote)
                        }
                    }
                }
                .foregroundStyle(ink)
                .lineLimit(1)
                .minimumScaleFactor(0.75)
                .padding(.horizontal, 18)
                .padding(.vertical, 12)
            }
            .homeCard()
        }
        .buttonStyle(HomePress(scale: 0.98))
        .accessibilityElement(children: .combine)
    }
}

private struct ComingDayCard: View {
    let day: UpcomingDay
    let height: CGFloat
    let action: () -> Void
    @Environment(\.palette) private var p
    @Environment(\.appLanguage) private var language

    var body: some View {
        Button(action: action) {
            VStack(alignment: .leading, spacing: 0) {
                EventScene(day: day).frame(height: height)
                VStack(alignment: .leading, spacing: language.rtl ? 4 : 1) {
                    Text(tr(day.kind.title)).homeFont(16, urdu: 19, .semibold, relativeTo: .callout).foregroundStyle(Color.primary)
                    Text(verbatim: day.gregorian(language)).homeFont(14, urdu: 15, relativeTo: .footnote).foregroundStyle(Color.secondary)
                    Text(day.soon).homeFont(14, urdu: 16, .semibold, relativeTo: .footnote).foregroundStyle(day.kind.ink(p.dark))
                }
                .lineLimit(1)
                .minimumScaleFactor(0.75)
                .padding(EdgeInsets(top: 11, leading: 14, bottom: 13, trailing: 12))
            }
            .frame(maxWidth: .infinity, alignment: .leading)
            .homeCard()
        }
        .buttonStyle(HomePress(scale: 0.96))
        .accessibilityElement(children: .combine)
    }
}

private extension UpcomingDay {
    /// How soon it is: today, tomorrow or in so many days.
    @MainActor var soon: String {
        switch daysLeft {
        case 0: tr("homeToday")
        case 1: tr("calendarTomorrow")
        default: tr("calendarInDays", localNumber(daysLeft))
        }
    }

    /// "Fri, 22 January".
    func gregorian(_ language: AppLanguage) -> String {
        let calendar = Calendar(identifier: .gregorian)
        let day = calendar.date(from: DateComponents(year: date.year, month: date.month, day: date.day)) ?? .now
        let style = Date.FormatStyle(locale: Locale(identifier: language.code), calendar: calendar)
        return "\(day.formatted(style.weekday(.abbreviated)))\(language.rtl ? "، " : ", ")\(date.day) \(day.formatted(style.month(.wide)))"
    }
}

private extension IslamicDay {
    func ink(_ dark: Bool) -> Color {
        let color: UInt32 = switch self {
        case .shabeBarat: 0x4C54A0
        case .ramadan: 0x8A4A8E
        case .eidUlFitr: 0x1D7A6A
        case .arafah: 0xA8672A
        case .eidUlAdha: 0x0F6A5C
        case .newYear: 0x17616C
        case .ashura: 0x8A4A58
        case .rabiulAwwal: 0x2A8060
        }
        return dark ? Color(hex: color).mix(.white, 0.5) : Color(hex: color)
    }
}
