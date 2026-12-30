import Foundation

/// An ayah in the IndoPak script: its words, and the pause signs that go with its end mark.
public struct AyahWords: Hashable, Sendable {
    public let words: [String]
    public let signs: String

    public var text: String { words.joined(separator: " ") }
}

/// Every ayah in the IndoPak script that South Asia reads from print, for the ayah by ayah
/// views, by surah * 1000 + ayah: QUL's text for the DigitalKhatt IndoPak font
/// (android/scripts/build_indopak_text.py). The 16 line Quran has its own text and font.
public enum IndoPakText {
    private static let ayahEnd: Unicode.Scalar = "\u{06DD}"

    public static func load(from url: URL) throws -> [Int: AyahWords] {
        let surahs = try JSONDecoder().decode([[String]].self, from: Data(contentsOf: url))
        var ayahs: [Int: AyahWords] = [:]
        ayahs.reserveCapacity(6236)
        for (s, surah) in surahs.enumerated() {
            for (a, ayah) in surah.enumerated() {
                // By scalars: the end mark can share a Character with its signs.
                let scalars = ayah.unicodeScalars
                let end = scalars.firstIndex(of: ayahEnd) ?? scalars.endIndex
                let words = scalars[..<end].split(separator: " ").map { String($0) }
                ayahs[(s + 1) * 1000 + a + 1] = AyahWords(words: words, signs: String(scalars[end...].dropFirst()))
            }
        }
        return ayahs
    }
}
