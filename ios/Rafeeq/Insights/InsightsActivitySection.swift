import RafeeqCore
import SwiftUI

/// The counts: the day streak, days active, azans played and bookmarks on their colours; then
/// shares, pictures shared and when the person joined; and that all of it stays on the device.
struct InsightsActivitySection: View {
    @State private var insights = Insights.shared
    @Environment(\.appLanguage) private var language

    var body: some View {
        Section {
            VStack(spacing: HomeStyle.gap) {
                HStack(spacing: HomeStyle.gap) {
                    InsightsCountTile(title: tr("insightsStreak"), count: insights.streak, symbol: "flame.fill", art: .rug)
                    InsightsCountTile(title: tr("insightsDaysActive"), count: insights.daysActive, symbol: "calendar", art: .place)
                }
                HStack(spacing: HomeStyle.gap) {
                    InsightsCountTile(title: tr("insightsAzans"), count: insights.azans, symbol: "speaker.wave.2.fill", art: .mosque)
                    InsightsCountTile(title: tr("insightsBookmarks"), count: RafeeqCore.Settings.shared.bookmarks.count, symbol: "bookmark.fill", art: .quran)
                }
            }
            .cardRow()
        } header: {
            SettingsSectionHeader(title: tr("insightsActivity"))
        }
        .listSectionSpacing(HomeStyle.gap)
        Section {
            InsightsCountRow(title: tr("insightsShares"), symbol: "square.and.arrow.up", value: insights.shares)
            InsightsCountRow(title: tr("insightsPictures"), symbol: "photo.on.rectangle.angled", value: insights.pictures)
            LabeledContent {
                Text(insights.joined.formatted(Date.FormatStyle(date: .long, time: .omitted).locale(Locale(identifier: language.code))))
            } label: {
                Label(tr("insightsJoined"), systemImage: "person.crop.circle.badge.checkmark")
                    .settingsFont(.body)
            }
        } footer: {
            Label(tr("insightsPrivacy"), systemImage: "lock.fill")
                .settingsFont(.footnote)
        }
    }
}
