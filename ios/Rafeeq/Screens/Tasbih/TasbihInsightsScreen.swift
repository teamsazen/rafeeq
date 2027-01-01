import RafeeqCore
import SwiftUI

/// Everything counted on the beads: for good and today, the last week day by day, then the streak,
/// the best day and the rounds, and each dhikr's own total.
struct TasbihInsightsScreen: View {
    @State private var store = TasbihStore.shared
    @State private var risen = false
    @Environment(\.appLanguage) private var language
    @Environment(\.palette) private var p
    @Environment(\.accessibilityReduceMotion) private var still

    var body: some View {
        List {
            Section {
                VStack(spacing: 18) {
                    VStack(spacing: 2) {
                        Text(verbatim: localNumber(store.log.total)).font(.system(size: 52, weight: .bold)).monospacedDigit().lineLimit(1).minimumScaleFactor(0.5)
                        Text(tr("tasbihAllTime")).homeFont(16, urdu: 17, relativeTo: .callout).foregroundStyle(.secondary)
                    }
                    week
                }
                .frame(maxWidth: .infinity)
                .padding(.horizontal, 16)
                .padding(.vertical, 20)
                .homeCard()
                .cardRow()
            }
            Section {
                VStack(spacing: HomeStyle.gap) {
                    HStack(spacing: HomeStyle.gap) {
                        InsightsCountTile(title: tr("homeToday"), count: store.counted(daysAgo: 0), symbol: "sun.max.fill", color: 0xC8952B)
                        InsightsCountTile(title: tr("insightsStreak"), count: store.streak, symbol: "flame", color: 0xB5433C)
                    }
                    HStack(spacing: HomeStyle.gap) {
                        InsightsCountTile(title: tr("tasbihBestDay"), count: store.log.best, symbol: "star.fill", color: 0x2766A8)
                        InsightsCountTile(title: tr("tasbihRounds"), count: store.log.rounds, symbol: "checkmark.circle.fill", color: 0x1D7A5A)
                    }
                }
                .cardRow()
            }
            .listSectionSpacing(HomeStyle.gap)
            Section {
                row(tr("insightsLast7"), store.counted(days: 7))
                row(tr("insightsLast30"), store.counted(days: 30))
            }
            let read = (TasbihPhrase.allCases.map(\.rawValue) + ["free"]).map { ($0, store.log.totals[$0] ?? 0) }.filter { $0.1 > 0 }.sorted { $0.1 > $1.1 }
            if !read.isEmpty {
                Section {
                    ForEach(read, id: \.0) { id, count in
                        VStack(spacing: 9) {
                            row(tr("dhikr_\(id)"), count)
                            HomeProgressBar(value: Double(count) / Double(read[0].1), height: 5)
                        }
                        .padding(.vertical, 4)
                    }
                } header: { SettingsSectionHeader(title: tr("tasbihByDhikr")) }
            }
        }
        .listStyle(.insetGrouped)
        .listSectionSpacing(.compact)
        .readableMargins()
        .contentMargins(.top, 4, for: .scrollContent)
        .settingsPageTitle(tr("tasbihInsights"))
        .onAppear { risen = true }
    }

    private func row(_ title: String, _ count: Int) -> some View {
        LabeledContent {
            Text(verbatim: localNumber(count)).font(.body.weight(.semibold)).monospacedDigit().foregroundStyle(Color.primary)
        } label: { Text(title).settingsFont(.body) }
    }

    private var week: some View {
        let counts = (0..<7).reversed().map { store.counted(daysAgo: $0) }
        let most = max(counts.max() ?? 0, 1)
        let words = DateFormatter()
        words.locale = Locale(identifier: language.code)
        return HStack(alignment: .bottom, spacing: 10) {
            ForEach(0..<7, id: \.self) { i in
                let day = Calendar.current.date(byAdding: .day, value: i - 6, to: .now) ?? .now
                VStack(spacing: 6) {
                    Text(verbatim: counts[i] > 0 ? localNumber(counts[i]) : " ").font(.system(size: 12, weight: .semibold)).monospacedDigit().lineLimit(1).minimumScaleFactor(0.6)
                    RoundedRectangle(cornerRadius: 7, style: .continuous)
                        .fill(p.accent.opacity(counts[i] == 0 ? 0.14 : i == 6 ? 1 : 0.45))
                        .frame(height: risen || still ? 8 + 82 * CGFloat(counts[i]) / CGFloat(most) : 8)
                        .animation(still ? nil : .spring(response: 0.55, dampingFraction: 0.75).delay(0.04 * Double(i)), value: risen)
                    Text(verbatim: words.shortWeekdaySymbols[Calendar.current.component(.weekday, from: day) - 1])
                        .homeFont(12, urdu: 12, i == 6 ? .semibold : .regular, relativeTo: .caption)
                        .foregroundStyle(i == 6 ? Color.primary : Color.secondary)
                        .lineLimit(1)
                        .minimumScaleFactor(0.6)
                }
                .frame(maxWidth: .infinity)
                .accessibilityElement(children: .combine)
            }
        }
        .frame(height: 136, alignment: .bottom)
    }
}
