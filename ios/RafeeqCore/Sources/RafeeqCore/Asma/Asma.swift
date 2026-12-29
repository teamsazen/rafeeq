import Foundation

/// One of Allah's 99 names, from asma_ul_husna.json, word for word as UmmahAPI (ummahapi.com)
/// has it (but for a shadda it leaves out of number 80), its Urdu meaning from the hadith that lists them, Jami' at-Tirmidhi 3507. Nothing in
/// it is ours, so a name's text is never to be edited here.
public struct AsmaName: Hashable, Sendable, Decodable {
    public let number: Int
    public let name: String
    public let transliteration: String
    public let meaning: String
    public let urduMeaning: String
    /// What the name means, in a sentence or two; there is none in Urdu.
    public let about: String

    /// Favourites and routes refer to a name by this: "a12".
    public var ref: String { "a\(number)" }

    /// Every name's ref, in order.
    public static let allRefs = (1...99).map { "a\($0)" }

    public func meaning(urdu: Bool) -> String { urdu ? urduMeaning : meaning }

    /// Reads the names file.
    public static func load(from url: URL) throws -> [AsmaName] {
        try JSONDecoder().decode([AsmaName].self, from: Data(contentsOf: url))
    }

    /// The number, 1 to 99, of the name of the day: the same one all day, and the same as the
    /// Android app's. Each day steps 37 along the names, so every one comes round before any
    /// comes again.
    public static func ofDay(_ date: LocalDate) -> Int {
        let k = (date.epochDay * 37 + 5) % 99
        return (k + 99) % 99 + 1
    }
}

/// Forgiving search over the 99 names, as the Android app's AsmaSearch.kt. A query
/// finds a name by its number ("56", "۵۶"), its transliteration however it is spelt
/// ("Latif", "lateef", "al-latif") with a letter or two off in longer words, its
/// Arabic typed in Arabic or Urdu letters, its meaning, or a word of
/// what is said about it. Best first.
public enum AsmaSearch {
    private static let articles: Set<String> = ["al", "ar", "as", "ash", "at", "ad", "adh", "az", "an", "ath", "ul", "ur", "us", "ush", "ut", "ud", "un", "uz"]

    public static func search(_ names: [AsmaName], _ query: String) -> [AsmaName] {
        let q = searchKeyUnits(query)
        if q.isEmpty { return names }
        return names.map { ($0, score($0, q)) }
            .filter { $0.1 > 0 }
            .sorted { $0.1 != $1.1 ? $0.1 > $1.1 : $0.0.number < $1.0.number }
            .map(\.0)
    }

    /// How well [name] matches the search key [q]; 0 for not at all.
    static func score(_ name: AsmaName, _ q: Units) -> Int {
        if let n = Int(q.string) { return n == name.number ? 1000 : 0 }
        let words = name.transliteration.split(whereSeparator: { $0 == " " || $0 == "-" }).map { searchKeyUnits(String($0)) }.filter { !$0.isEmpty }
        let core = words.filter { !articles.contains($0.string) }
        var seen = Set<Units>()
        let keys = (core + [core.flatMap { $0 }, words.flatMap { $0 }]).filter { seen.insert($0).inserted }
        var best = 0
        func hit(_ score: Int) { if score > best { best = score } }

        if keys.contains(q) { hit(950) }
        if keys.contains(where: { $0.begins(with: q) }) { hit(900) }
        if keys.contains(where: { $0.has(q) }) { hit(800) }
        if searchKeyUnits(name.name).has(q) { hit(850) }
        // Typos: compare with each word, and with the start of each word while still typing.
        if q.count >= 4 {
            let allowed = q.count >= 7 ? 2 : 1
            let d = keys.map { min(editDistance(q, $0), editDistance(q, Array($0.prefix(q.count)))) }.min()!
            if d <= allowed { hit(700 - d * 100) }
        }

        let meanings = [name.meaning, name.urduMeaning].map(searchKeyUnits)
        if meanings.contains(where: { $0.has(q) }) { hit(600) }
        if q.count >= 5 {
            let english = name.meaning.split(whereSeparator: { $0 == " " || $0 == "/" || $0 == "," })
            let urdu = name.urduMeaning.split(separator: " ")
            let meaningWords = (english + urdu).map { searchKeyUnits(String($0)) }.filter { $0.count >= 4 }
            if meaningWords.contains(where: { editDistance(q, $0) <= 1 }) { hit(450) }
        }
        if q.count >= 4 && searchKeyUnits(name.about).has(q) { hit(200) }
        return best
    }
}
