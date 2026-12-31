import RafeeqCore
import SwiftUI

/// Where the ayah by ayah reader was left, on the Qur'an tab: its surah, the ayah and juz, and
/// how far through the surah that is.
struct QuranContinueCard: View {
    let quran: QuranText
    @Environment(Navigator.self) private var nav

    var body: some View {
        let last = LastRead.shared.place
        let surah = quran.surah(last?.surah ?? 1)
        let ayah = surah.ayahs[min((last?.ayah ?? 1) - 1, surah.ayahs.count - 1)]
        OpeningCard(
            surah: surah.number,
            english: surah.englishName,
            started: last != nil,
            place: "\(tr("quranAyahOf", localNumber(ayah.numberInSurah), localNumber(surah.ayahs.count))) · \(tr("juz")) \(localNumber(ayah.juz))",
            progress: last == nil ? 0 : Double(ayah.numberInSurah) / Double(surah.ayahs.count)
        ) {
            nav.push(last?.route(quran) ?? .quranReader(surah: 1, ayah: nil, juz: nil))
        }
    }
}
