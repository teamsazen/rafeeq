import RafeeqCore
import SwiftUI

/// Yaseen, Al-Kahf, Al-Mulk and Ar-Rahmaan, a tap away: white cards fading into a soft colour, in
/// a row that scrolls, or fills a wide screen.
struct QuickSurahs: View {
    let quran: QuranText

    /// A card's colours: its foot and its calligraphy by day, and its foot by night.
    private struct Quick: Identifiable {
        let id: Int
        let light: UInt32
        let ink: UInt32
        let deep: UInt32
    }

    private static let all = [
        Quick(id: 36, light: 0xD3F1E3, ink: 0x0B4A38, deep: 0x123F31),
        Quick(id: 18, light: 0xD6E7FC, ink: 0x123A66, deep: 0x17324F),
        Quick(id: 67, light: 0xFFE6CD, ink: 0x6A2A0C, deep: 0x4B2A14),
        Quick(id: 55, light: 0xE4DFFC, ink: 0x33277A, deep: 0x2D2760),
    ]

    @Environment(Navigator.self) private var nav
    @Environment(\.palette) private var p
    @Environment(\.appLanguage) private var language
    @ScaledMetric(relativeTo: .subheadline) private var narrowest: CGFloat = 108
    @State private var room: CGFloat = 0

    var body: some View {
        let count = CGFloat(Self.all.count)
        let width = max(narrowest, (min(room, HomeStyle.width + 2 * HomeStyle.side) - 2 * HomeStyle.side - (count - 1) * HomeStyle.gap) / count)
        ScrollView(.horizontal) {
            HStack(spacing: HomeStyle.gap) {
                ForEach(Self.all) { card($0, width) }
            }
            .padding(.horizontal, HomeStyle.side)
        }
        .scrollIndicators(.hidden)
        .scrollBounceBehavior(.basedOnSize, axes: .horizontal)
        .frame(maxWidth: HomeStyle.width + 2 * HomeStyle.side)
        .frame(maxWidth: .infinity)
        .onGeometryChange(for: CGFloat.self) { $0.size.width } action: { room = $0 }
        .dynamicTypeSize(...DynamicTypeSize.xxxLarge)
    }

    private func card(_ quick: Quick, _ width: CGFloat) -> some View {
        let surah = quran.surah(quick.id)
        return Button { nav.push(.quranReader(surah: quick.id, ayah: nil, juz: nil)) } label: {
            VStack(alignment: .leading, spacing: 0) {
                SurahCalligraphy(surah: quick.id, size: 38, color: Color(hex: p.dark ? 0xF0E2BC : quick.ink))
                    .frame(maxWidth: .infinity)
                    .frame(height: 56)
                    .padding(.trailing, 5)
                Text(language.rtl ? SurahNames.urdu[quick.id] : surah.englishName)
                    .homeFont(15, urdu: 19, .semibold, relativeTo: .subheadline)
                    .foregroundStyle(Color.primary)
                Text(tr("ayahsCount", localNumber(surah.ayahs.count)))
                    .homeFont(12, urdu: 15, relativeTo: .caption)
                    .monospacedDigit()
                    .foregroundStyle(Color.secondary)
                    .padding(.top, 1)
            }
            .lineLimit(1)
            .minimumScaleFactor(0.8)
            .padding(.leading, 13)
            .padding(.trailing, 8)
            .padding(.top, 8)
            .padding(.bottom, 12)
            .frame(width: width)
            .frame(minHeight: 114)
            .background {
                LinearGradient(stops: [.init(color: HomeStyle.card, location: 0.2), .init(color: Color(hex: p.dark ? quick.deep : quick.light), location: 1)],
                               startPoint: .top, endPoint: .bottom)
            }
            .clipShape(.rect(cornerRadius: 22, style: .continuous))
            .contentShape(.rect(cornerRadius: 22, style: .continuous))
            .accessibilityElement(children: .combine)
        }
        .buttonStyle(HomePress(scale: 0.95))
    }
}
