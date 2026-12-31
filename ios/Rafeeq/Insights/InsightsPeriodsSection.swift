import SwiftUI

/// The last seven and thirty days, each against the same stretch just before it when that has any
/// time, the daily average and the total.
struct InsightsPeriodsSection: View {
    let metric: InsightMetric
    @State private var insights = Insights.shared

    var body: some View {
        let total = insights.total(metric)
        Section {
            ForEach([(7, "insightsLast7"), (30, "insightsLast30")], id: \.0) { days, title in
                InsightsValueRow(title: tr(title), seconds: insights.seconds(metric, days: days), before: insights.seconds(metric, days: days, endingDaysAgo: days))
            }
            InsightsValueRow(title: tr("insightsDailyAverage"), seconds: total / insights.daysCounted)
            InsightsValueRow(title: tr("insightsTotal"), seconds: total)
        } header: {
            SettingsSectionHeader(title: tr(metric.titleKey))
        }
    }
}
