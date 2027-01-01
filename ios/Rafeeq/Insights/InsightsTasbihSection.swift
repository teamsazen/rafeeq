import SwiftUI

/// The tasbih's totals, and the way to all of its own insights.
struct InsightsTasbihSection: View {
    @State private var store = TasbihStore.shared

    var body: some View {
        Section {
            InsightsCountRow(title: tr("homeToday"), symbol: "sun.max", value: store.counted(daysAgo: 0))
            InsightsCountRow(title: tr("tasbihAllTime"), symbol: "circle.hexagonpath", value: store.log.total)
            NavigationLink(value: Route.tasbihInsights) { Text(tr("tasbihSeeAll")).settingsFont(.body) }
        } header: {
            SettingsSectionHeader(title: tr("tasbih"))
        }
    }
}
