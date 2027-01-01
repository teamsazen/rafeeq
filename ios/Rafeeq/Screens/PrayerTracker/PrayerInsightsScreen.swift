import RafeeqCore
import SwiftUI

/// What the marked prayers add up to: a month at a time, day by day; the days in a row with all
/// five; and each prayer over the last thirty days.
struct PrayerInsightsScreen: View {
    @State private var store = PrayerTrackerStore.shared
    /// Months back from this one.
    @State private var back = 0
    @Environment(\.appLanguage) private var language
    @Environment(\.palette) private var p

    var body: some View {
        let today = store.today
        List {
            Section {
                VStack(spacing: 14) {
                    title(today)
                    month(today)
                }
                .padding(16)
                .homeCard()
                .cardRow()
            }
            Section {
                VStack(spacing: HomeStyle.gap) {
                    HStack(spacing: HomeStyle.gap) {
                        InsightsCountTile(title: tr("insightsStreak"), count: store.log.streak(to: today), symbol: "flame", color: 0xB5433C)
                        InsightsCountTile(title: tr("prayerLongest"), count: store.log.longest(to: today), symbol: "star.fill", color: 0x2766A8)
                    }
                    HStack(spacing: HomeStyle.gap) {
                        InsightsCountTile(title: tr("prayerFullDays"), count: store.log.full, symbol: "checkmark.seal.fill", color: 0x1D7A5A)
                        InsightsCountTile(title: tr("prayerMarked"), count: store.log.total, symbol: "checkmark.circle.fill", color: 0x1D7F93)
                    }
                }
                .cardRow()
            }
            .listSectionSpacing(HomeStyle.gap)
            if let first = store.log.first {
                // Counted from the first day marked, until there are thirty.
                let days = min(30, max(1, today.epochDay - first.epochDay + 1)), due = max(1, store.log.due(days: days, to: today))
                Section {
                    ForEach(MarkedPrayer.allCases, id: \.self) { prayer in
                        let n = store.log.count(prayer, days: days, to: today)
                        VStack(spacing: 9) {
                            LabeledContent {
                                Text(tr("prayerOfDays", localNumber(n), localNumber(due))).settingsFont(.body).monospacedDigit().foregroundStyle(Color.secondary)
                            } label: { Text(tr(prayer.time.labelKey())).settingsFont(.body) }
                            HomeProgressBar(value: min(1, Double(n) / Double(due)), height: 5)
                        }
                        .padding(.vertical, 4)
                        .accessibilityElement(children: .combine)
                    }
                } header: { SettingsSectionHeader(title: tr("insightsLast30")) }
            }
        }
        .listStyle(.insetGrouped)
        .listSectionSpacing(.compact)
        .readableMargins()
        .contentMargins(.top, 4, for: .scrollContent)
        .haptic(.selection, trigger: back)
        .settingsPageTitle(tr("prayerInsights"))
    }

    private func start(_ today: LocalDate) -> LocalDate {
        let m = today.year * 12 + today.month - 1 - back
        return LocalDate(m / 12, m % 12 + 1, 1)
    }

    private func title(_ today: LocalDate) -> some View {
        let f = DateFormatter()
        f.locale = Locale(identifier: language.code)
        f.setLocalizedDateFormatFromTemplate("MMMMyyyy")
        let more = store.log.first.map { $0 < start(today) } ?? false
        return HStack {
            step("chevron.backward", tr("prayerMonthBefore"), on: more) { back += 1 }
            Spacer()
            Text(verbatim: f.string(from: start(today).date)).homeFont(18, urdu: 21, .semibold, relativeTo: .headline).contentTransition(.opacity)
            Spacer()
            step("chevron.forward", tr("prayerMonthAfter"), on: back > 0) { back -= 1 }
        }
    }

    private func step(_ symbol: String, _ label: String, on: Bool, _ action: @escaping () -> Void) -> some View {
        Button(label, systemImage: symbol) { withAnimation(.smooth(duration: 0.25)) { action() } }
            .labelStyle(.iconOnly)
            .font(.system(size: 16, weight: .semibold))
            .foregroundStyle(on ? p.accent : Color(uiColor: .quaternaryLabel))
            .frame(width: 44, height: 36)
            .contentShape(.rect)
            .buttonStyle(.plain)
            .disabled(!on)
    }

    /// The month's days under their weekdays, each ringed as far as its five were prayed.
    private func month(_ today: LocalDate) -> some View {
        let first = start(today), days = LocalDate(first.month == 12 ? first.year + 1 : first.year, first.month % 12 + 1, 1).epochDay - first.epochDay
        let f = DateFormatter()
        f.locale = Locale(identifier: language.code)
        let words = f.veryShortWeekdaySymbols ?? []
        // Sunday first.
        let blank = first.dayOfWeek % 7
        return LazyVGrid(columns: Array(repeating: GridItem(.flexible(), spacing: 0), count: 7), spacing: 8) {
            ForEach(0..<7, id: \.self) { i in
                Text(verbatim: words.indices.contains(i) ? words[i] : "").homeFont(13, urdu: 14, relativeTo: .footnote).foregroundStyle(Color.secondary)
            }
            ForEach(0..<blank + days, id: \.self) { i in
                if i < blank { Color.clear.frame(height: 38) } else { ring(first.plusDays(i - blank), today) }
            }
        }
        .id(back)
        .transition(.opacity)
    }

    private func ring(_ date: LocalDate, _ today: LocalDate) -> some View {
        let n = store.log.count(on: date), full = n == 5
        return ZStack {
            if full { Circle().fill(p.accent) } else {
                Circle().stroke(Color.primary.opacity(date > today ? 0.04 : 0.1), lineWidth: 3).padding(1.5)
                Circle().trim(from: 0, to: Double(n) / 5).stroke(p.accent, style: StrokeStyle(lineWidth: 3, lineCap: .round)).rotationEffect(.degrees(-90)).padding(1.5)
            }
            Text(verbatim: localNumber(date.day))
                .font(.system(size: 14, weight: date == today ? .bold : .regular))
                .monospacedDigit()
                .foregroundStyle(full ? p.checkForeground : date > today ? Color(uiColor: .tertiaryLabel) : Color.primary)
        }
        .frame(width: 38, height: 38)
        .accessibilityElement(children: .ignore)
        .accessibilityLabel(Text(verbatim: localNumber(date.day)))
        .accessibilityValue(tr("prayerOfFive", localNumber(n)))
    }
}

/// The marked prayers in Insights, and the way to all there is about them.
struct InsightsPrayerSection: View {
    @State private var store = PrayerTrackerStore.shared

    var body: some View {
        Section {
            InsightsCountRow(title: tr("prayerMarked"), symbol: "checkmark.circle", value: store.log.total)
            InsightsCountRow(title: tr("prayerFullDays"), symbol: "checkmark.seal", value: store.log.full)
            NavigationLink(value: Route.prayerInsights) { Text(tr("prayerSeeAll")).settingsFont(.body) }
        } header: {
            SettingsSectionHeader(title: tr("prayerTracker"))
        }
    }
}
