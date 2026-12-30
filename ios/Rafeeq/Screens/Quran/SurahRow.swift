import RafeeqCore
import SwiftUI

/// A surah's row: its name and meaning, and its name in calligraphy over its ayahs' count.
struct SurahRow: View {
    let surah: Surah
    @Environment(Navigator.self) private var nav
    @Environment(\.palette) private var p
    @Environment(\.appLanguage) private var language

    var body: some View {
        let urdu = language.rtl
        QuranIndexRow(
            number: surah.number,
            title: urdu ? SurahNames.urdu[surah.number] : surah.englishName,
            subtitle: urdu ? SurahNames.urduMeanings[surah.number] : surah.englishNameTranslation,
            scope: .surah
        ) {
            nav.push(.quranReader(surah: surah.number, ayah: nil, juz: nil))
        } end: {
            VStack(spacing: 0) {
                SurahCalligraphy(surah: surah.number, size: 36, color: p.name.ink)
                    .frame(height: 36)
                Text(tr("ayahsCount", localNumber(surah.ayahs.count)))
                    .homeFont(12, urdu: 15, relativeTo: .caption)
                    .monospacedDigit()
                    .foregroundStyle(p.name.text.opacity(0.62))
                    .lineLimit(1)
            }
            .fixedSize()
        }
    }
}
