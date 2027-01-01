import RafeeqCore
import SwiftUI

/// What the marked fasts add up to: all of them, each Ramadan day by day, where they came from,
/// the sunnah ones among them, and those to be made up.
struct FastInsightsScreen: View {
    @State private var store = FastStore.shared
    @Environment(\.palette) private var p

    var body: some View {
        let log = store.log, sunnah = store.sunnah
        List {
            Section {
                VStack(spacing: 2) {
                    Text(verbatim: localNumber(log.kept)).font(.system(size: 52, weight: .bold)).monospacedDigit()
                    Text(tr("fastAllTime")).homeFont(16, urdu: 17, relativeTo: .callout).foregroundStyle(.secondary)
                    if log.kept > 0 { parts.padding(.top, 18) }
                }
                .frame(maxWidth: .infinity)
                .padding(.horizontal, 16)
                .padding(.vertical, 20)
                .homeCard()
                .cardRow()
            }
            Section {
                ForEach(ramadans, id: \.year) { row($0) }
            } header: { SettingsSectionHeader(title: tr("fastEveryRamadan")) }
            Section {
                InsightsCountRow(title: tr("fastMondays"), symbol: "calendar", value: sunnah.weekly)
                InsightsCountRow(title: tr("fastWhiteDays"), symbol: "moon.fill", value: sunnah.white)
                InsightsCountRow(title: tr("fastAshura"), symbol: "star", value: sunnah.great)
            } header: { SettingsSectionHeader(title: tr("fastSunnah")) }
            Section { InsightsCountRow(title: tr("fastToMakeUp"), symbol: "arrow.counterclockwise", value: log.toMakeUp) }
        }
        .listStyle(.insetGrouped)
        .listSectionSpacing(.compact)
        .readableMargins()
        .contentMargins(.top, 4, for: .scrollContent)
        .settingsPageTitle(tr("fastInsights"))
    }

    /// The coming or present one, and every one before it that has anything marked.
    private var ramadans: [RamadanMonth] {
        let coming = RamadanMonth.coming(store.today)
        return (0...12).compactMap { RamadanMonth(coming - $0) }.filter { m in
            m.year == coming || store.log.count(.ramadan, from: m.first, to: m.last) + store.log.count(.missed, from: m.first, to: m.last) > 0
        }
    }

    private func row(_ month: RamadanMonth) -> some View {
        HStack(spacing: 10) {
            Text(verbatim: localNumber(month.year)).font(.system(size: 15)).monospacedDigit().foregroundStyle(Color.secondary)
            HStack(spacing: 2) {
                ForEach(0...(month.last.epochDay - month.first.epochDay), id: \.self) { i in
                    let fast = store.log[month.first.plusDays(i)]
                    Capsule().fill(fast == .ramadan ? p.accent : .primary.opacity(fast == .missed ? 0 : 0.09))
                        .overlay { if fast == .missed { Capsule().strokeBorder(Color(hex: 0xC8952B), lineWidth: 1.2) } }
                        .frame(height: 20)
                }
            }
            Text(verbatim: localNumber(store.kept(month).kept)).font(.system(size: 16, weight: .semibold)).monospacedDigit().frame(minWidth: 24, alignment: .trailing)
        }
        .accessibilityElement(children: .ignore)
        .accessibilityLabel(tr("ramadanOfYear", localNumber(month.year)))
        .accessibilityValue(tr("fastKeptOf", localNumber(store.kept(month).kept), localNumber(store.kept(month).of)))
    }

    private var parts: some View {
        let its: [(String, Int, Double)] = [("fastOfRamadan", store.log.count(.ramadan), 1), ("fastOwn", store.log.count(.voluntary), 0.55), ("fastMadeUp", store.log.count(.madeUp), 0.28)]
        let all = max(1, its.reduce(0) { $0 + $1.1 })
        return VStack(spacing: 10) {
            GeometryReader { geo in
                HStack(spacing: 2) {
                    ForEach(its.filter { $0.1 > 0 }, id: \.0) { it in
                        p.accent.opacity(it.2).frame(width: max(4, (geo.size.width - 4) * CGFloat(it.1) / CGFloat(all)))
                    }
                }
                .frame(maxWidth: .infinity, alignment: .leading)
            }
            .frame(height: 10)
            .clipShape(.capsule)
            .accessibilityHidden(true)
            HStack {
                ForEach(its, id: \.0) { it in
                    HStack(spacing: 6) {
                        Circle().fill(p.accent.opacity(it.2)).frame(width: 8, height: 8)
                        Text(tr(it.0)).homeFont(14, urdu: 15, relativeTo: .footnote).foregroundStyle(.secondary)
                        Text(verbatim: localNumber(it.1)).font(.system(size: 15, weight: .semibold)).monospacedDigit()
                    }
                    .lineLimit(1)
                    .minimumScaleFactor(0.7)
                    .frame(maxWidth: .infinity)
                    .accessibilityElement(children: .combine)
                }
            }
        }
    }
}

/// The marked fasts in Insights, and the way to all there is about them.
struct InsightsFastSection: View {
    @State private var store = FastStore.shared

    var body: some View {
        Section {
            InsightsCountRow(title: tr("fastAllTime"), symbol: "moon.stars", value: store.log.kept)
            InsightsCountRow(title: tr("fastToMakeUp"), symbol: "arrow.counterclockwise", value: store.log.toMakeUp)
            NavigationLink(value: Route.fastInsights) { Text(tr("fastSeeAll")).settingsFont(.body) }
        } header: {
            SettingsSectionHeader(title: tr("fastTracker"))
        }
    }
}
