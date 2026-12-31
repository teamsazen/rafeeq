import Foundation
import RafeeqCore

/// The words of a picture: ayahs of one surah that follow each other.
struct ShareWords: Hashable, Sendable {
    struct Verse: Hashable, Sendable {
        let text: String
        /// Its end mark, with the signs over it.
        let mark: String
    }

    let surah: Int
    let first: Int
    let last: Int
    /// The surah's name and the app's, in the app's language.
    let name: String
    let app: String
    /// The app's icon, chosen in Settings.
    let icon: String
    let urdu: Bool
    let ayahs: [Verse]
    let translation: String?
    /// The translation's language.
    let language: String

    /// "67:14", or "67:14-15".
    var reference: String { "\(surah):\(first)" + (last > first ? "-\(last)" : "") }

    func plain(translated: Bool) -> String {
        [ayahs.map { "\($0.text) \($0.mark)" }.joined(separator: " "), translated ? translation : nil, "\(name) \(reference)"]
            .compactMap { $0 }.joined(separator: "\n\n")
    }
}

extension ShareWords {
    @MainActor
    static func load(surah: Int, first: Int, last: Int, edition: String) async -> ShareWords? {
        guard let quran = try? await AppData.shared.quran() else { return nil }
        await IndoPakStore.shared.load()
        let translation = try? await AppData.shared.editions.surah(surah, edition, quran: quran)
        let text = quran.surah(surah), urdu = RafeeqCore.Settings.shared.language.rtl
        let ayahs = text.ayahs.filter { (first...last).contains($0.numberInSurah) }
        let translated = ayahs.compactMap { translation?[$0.number]?.trimmingCharacters(in: .whitespacesAndNewlines) }.joined(separator: " ")
        return ShareWords(
            surah: surah, first: first, last: last, name: urdu ? SurahNames.urdu[surah] : text.englishName, app: tr("appTitle"), icon: AppIcons.picture, urdu: urdu,
            ayahs: ayahs.map { ayah in
                let words = IndoPakStore.shared.words(ayah)
                return Verse(text: words?.text ?? ayah.withoutBismillah, mark: "\u{06DD}\(arabicDigits(ayah.numberInSurah))\(words?.signs ?? "")")
            },
            translation: translated.isEmpty ? nil : translated,
            language: edition.split(separator: ".").first.map { $0.lowercased() } ?? "")
    }

    private static func arabicDigits(_ number: Int) -> String {
        String(String.UnicodeScalarView(String(number).unicodeScalars.compactMap { Unicode.Scalar($0.value - 0x30 + 0x660) }))
    }
}
