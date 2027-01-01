import SwiftUI

/// Insights: today's time in the app, listening and reading as three half rings, each full at its
/// longest day so far, with the last seven days beside each; a tap on one puts its time in the
/// middle and its last week, month, average and total underneath. Then the counts: the day streak,
/// days active, azans and bookmarks, shares, pictures and when the person joined.
/// All of it is kept on the device.
struct InsightsScreen: View {
    @State private var metric = InsightMetric.app
    @State private var insights = Insights.shared
    @Environment(\.appLanguage) private var language

    var body: some View {
        List {
            Section {
                VStack(spacing: 0) {
                    InsightsRings(metric: metric)
                    ForEach(InsightMetric.allCases) { each in
                        Divider().padding(.leading, each == .app ? 14 : 66).padding(.trailing, 14)
                        InsightsMetricRow(metric: each, chosen: each == metric) { withAnimation(.smooth(duration: 0.3)) { metric = each } }
                    }
                }
                .padding(.bottom, 6)
                .homeCard()
                .cardRow()
            }
            InsightsPeriodsSection(metric: metric)
            InsightsPrayerSection()
            InsightsFastSection()
            InsightsTasbihSection()
            InsightsKhatmSection()
            InsightsActivitySection()
            Section {
            } footer: {
                VStack(alignment: .leading, spacing: 10) {
                    Text(tr("insightsRingsNote"))
                    Text(tr("insightsReadingNote"))
                    Text(tr("insightsSince", insights.started.formatted(Date.FormatStyle(date: .long, time: .omitted).locale(Locale(identifier: language.code)))))
                    Label(tr("insightsPrivacy"), systemImage: "lock.fill")
                }
                .settingsFont(.footnote)
            }
        }
        .listStyle(.insetGrouped)
        .listSectionSpacing(.compact)
        .readableMargins()
        .contentMargins(.top, 4, for: .scrollContent)
        .haptic(.selection, trigger: metric)
        .settingsPageTitle(tr("insights"))
    }
}
