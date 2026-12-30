import RafeeqCore
import SwiftUI

/// A juz's row: its name, the ayah it begins at, and its name in Arabic.
struct JuzRow: View {
    let juz: Int
    let quran: QuranText
    @Environment(Navigator.self) private var nav
    @Environment(\.palette) private var p
    @Environment(\.appLanguage) private var language

    var body: some View {
        let urdu = language.rtl
        QuranIndexRow(
            number: juz,
            title: urdu ? JuzNames.urdu[juz - 1] : JuzNames.english[juz - 1],
            subtitle: start(urdu),
            scope: .juz
        ) {
            nav.push(.quranReader(surah: nil, ayah: nil, juz: juz))
        } end: {
            // In Urdu the name beside the number is already this one.
            if !urdu {
                NameInk(name: JuzNames.arabic[juz - 1], largest: 25)
                    .fill(p.name.ink)
                    .frame(width: 84, height: 40)
                    .accessibilityHidden(true)
            }
        }
    }

    private func start(_ urdu: Bool) -> String {
        guard let ayah = quran.ayahs.first(where: { $0.juz == juz }) else { return "" }
        let surah = urdu ? SurahNames.urdu[ayah.surahNumber] : quran.surah(ayah.surahNumber).englishName
        return tr("quranJuzFrom", surah, localNumber(ayah.numberInSurah))
    }
}
