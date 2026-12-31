import RafeeqCore
import SwiftUI

/// The last five weeks as a lattice with a star for each day, brighter the more time it has, and
/// the time of the day tapped over it, today first.
struct InsightsTodaySection: View {
    let metric: InsightMetric
    @State private var insights = Insights.shared
    @State private var chosen = Self.days - 1
    @Environment(\.appLanguage) private var language

    private static let days = 35

    var body: some View {
        let calendar = Calendar.current
        let start = calendar.startOfDay(for: .now)
        let dates = (0..<Self.days).map { calendar.date(byAdding: .day, value: $0 - Self.days + 1, to: start) ?? start }
        let seconds = dates.map { insights.seconds(metric, on: $0) }
        let most = max(seconds.max() ?? 1, 1)
        let today = chosen == Self.days - 1
        Section {
            VStack(alignment: .leading, spacing: 0) {
                VStack(alignment: .leading, spacing: 2) {
                    Label(today ? tr("homeToday") : dates[chosen].formatted(Date.FormatStyle(locale: Locale(identifier: language.code)).weekday(.wide).day().month(.wide)), systemImage: metric.symbol)
                        .homeFont(16, urdu: 18, relativeTo: .callout)
                        .opacity(0.8)
                    Text(durationText(seconds[chosen]))
                        .homeFont(38, urdu: 36, .bold, relativeTo: .largeTitle)
                        .monospacedDigit()
                        .contentTransition(.numericText())
                    if today {
                        HStack(spacing: 6) {
                            InsightsChange(now: seconds[chosen], before: seconds[chosen - 1], onDark: true)
                            Text(tr("insightsVsYesterday"))
                                .homeFont(14, urdu: 16, relativeTo: .footnote)
                                .opacity(0.7)
                        }
                    } else {
                        Text(tr("insightsLast5Weeks", durationText(seconds.reduce(0, +))))
                            .homeFont(14, urdu: 16, relativeTo: .footnote)
                            .opacity(0.7)
                    }
                }
                .lineLimit(1)
                .padding(.horizontal, 20)
                InsightsLattice(levels: seconds.map { level($0, most) }, chosen: $chosen.animation(.smooth(duration: 0.25)))
                    .padding(.horizontal, 8)
                    .padding(.top, 16)
                    .accessibilityLabel(tr("insightsLast35"))
            }
            .foregroundStyle(HomeStyle.cream)
            .padding(.vertical, 18)
            .background(Color(hex: 0x0A3330))
            .homeCard()
            .haptic(.selection, trigger: chosen)
            .cardRow()
        } footer: {
            VStack(alignment: .leading, spacing: 4) {
                Text(tr("insightsLatticeNote"))
                Text(tr("insightsSince", insights.started.formatted(Date.FormatStyle(date: .long, time: .omitted).locale(Locale(identifier: language.code)))))
            }
            .settingsFont(.footnote)
        }
    }

    /// A star's brightness, from 0 (under a minute) to 3 (over two thirds of the most).
    private func level(_ seconds: Int, _ most: Int) -> Int {
        if seconds < 60 { return 0 }
        let share = Double(seconds) / Double(most) * 3
        return share > 2 ? 3 : share > 0.8 ? 2 : 1
    }
}
