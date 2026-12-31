import RafeeqCore
import SwiftUI

/// Where the ayah by ayah reader was left: an ayah of its surah, and the juz when that was open
/// rather than the surah.
struct ReadingPlace: Equatable {
    let surah: Int
    let ayah: Int
    let juz: Int?

    /// Opens the reader there. In a juz it finds an ayah by its number in the whole Quran.
    func route(_ quran: QuranText) -> Route {
        let ayahs = quran.surah(surah).ayahs
        if let juz, ayahs.indices.contains(ayah - 1) { return .quranReader(surah: nil, ayah: ayahs[ayah - 1].number, juz: juz) }
        return .quranReader(surah: surah, ayah: ayah, juz: nil)
    }
}

/// The place kept for the Qur'an tab's Continue, as the Android app's quran_last_read: "2:255",
/// or "2:255:3" in juz 3.
@MainActor @Observable
final class LastRead {
    static let shared = LastRead()
    private static let key = "quran_last_read"
    private(set) var place: ReadingPlace?

    private init() {
        let parts = (RafeeqCore.Settings.shared.string(Self.key) ?? "").split(separator: ":").compactMap { Int($0) }
        guard (2...3).contains(parts.count), (1...114).contains(parts[0]), parts[1] >= 1 else { return }
        let juz = parts.count == 3 ? parts[2] : nil
        guard (1...30).contains(juz ?? 1) else { return }
        place = ReadingPlace(surah: parts[0], ayah: parts[1], juz: juz)
    }

    func keep(_ new: ReadingPlace) {
        guard new != place else { return }
        place = new
        RafeeqCore.Settings.shared.setString(Self.key, [new.surah, new.ayah, new.juz].compactMap { $0 }.map(String.init).joined(separator: ":"))
    }
}
