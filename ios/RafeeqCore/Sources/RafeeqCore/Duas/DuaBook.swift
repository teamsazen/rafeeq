import Foundation

/// Who a dua's Urdu meaning is by.
public enum DuaSource: String, Decodable, Sendable { case islamhouse, jalandhari, hadeethenc }

public struct Dua: Decodable, Identifiable, Hashable, Sendable {
    public let id: Int
    private let en, ur: String
    public let arabic: String
    public let transliteration: String
    public let english: String
    /// Nil where no Urdu translation could be found: it is never made up.
    public let urdu: String?
    public let source: DuaSource?
    private let ref, refUr: String
    /// How many times it is said.
    public let times: Int
    private let note, noteUr: String?
    /// What goes with it, in English only.
    public let hint: String?

    private enum CodingKeys: String, CodingKey {
        case id, en, ur, ref, refUr, times, note, noteUr, hint
        case arabic = "ar", transliteration = "tr", english = "men", urdu = "mur", source = "src"
    }

    public func title(urdu: Bool) -> String { urdu ? ur : en }
    public func reference(urdu: Bool) -> String { urdu ? refUr : ref }
    /// What is to be known about it, when it is not a sound hadith.
    public func note(urdu: Bool) -> String? { urdu ? noteUr : note }
    public func meaning(urdu inUrdu: Bool) -> String? { inUrdu ? urdu : english }
}

/// A part of the day or of life. [scene] is where in the house it is shown.
public struct DuaPart: Identifiable, Hashable, Sendable {
    public let id: String
    private let name, urduName: String
    public let scene: String
    public let duas: [Dua]

    public init(id: String, name: String, urduName: String, scene: String, duas: [Dua]) {
        self.id = id
        self.name = name
        self.urduName = urduName
        self.scene = scene
        self.duas = duas
    }

    public func name(urdu: Bool) -> String { urdu ? urduName : name }
}

/// The duas by their parts, the same file as the Android app's (duas.json).
public struct DuaBook: Sendable {
    public let parts: [DuaPart]
    private let byId: [Int: Dua]
    public var count: Int { byId.count }

    private struct File: Decodable {
        struct Part: Decodable { let id, en, ur, scene: String; let duas: [Int] }
        let parts: [Part]
        let duas: [Dua]
    }

    public init(json: Data) throws {
        let file = try JSONDecoder().decode(File.self, from: json)
        let byId = Dictionary(uniqueKeysWithValues: file.duas.map { ($0.id, $0) })
        self.byId = byId
        parts = file.parts.map { DuaPart(id: $0.id, name: $0.en, urduName: $0.ur, scene: $0.scene, duas: $0.duas.compactMap { byId[$0] }) }
    }

    public subscript(id: Int) -> Dua? { byId[id] }
    public func part(_ id: String) -> DuaPart? { parts.first { $0.id == id } }
    public func part(of dua: Int) -> DuaPart? { parts.first { $0.duas.contains { $0.id == dua } } }

    /// The parts that are rooms of the house, or stand about it. The others are for the heart.
    public static let rooms = ["sleep", "prayer", "wudu", "knowledge", "home", "food", "travel", "rain"]

    /// What is said at [hour] of the day.
    public static func part(at hour: Int) -> String {
        switch hour {
        case 4...10: "morning"
        case 11...15: "food"
        case 16...19: "evening"
        default: "sleep"
        }
    }

    /// The duas [query] finds by their names, where they belong, how they sound or what they mean, the best first.
    public func search(_ query: String) -> [Dua] {
        let q = query.trimmingCharacters(in: .whitespacesAndNewlines)
        guard q.count >= 2 else { return [] }
        let folded = SearchText.fold(q), sound = SearchText.translitKey(q)
        var found: [(dua: Dua, score: Int)] = []
        for part in parts {
            for dua in part.duas {
                let name = Fuzzy.score(q, dua.title(urdu: false), dua.title(urdu: true), "dua \(part.name(urdu: false)) دعا \(part.name(urdu: true))")
                let words = folded.count >= 3 && [dua.arabic, dua.urdu, dua.english].compactMap(\.self).contains { SearchText.fold($0).contains(folded) }
                let sounds = sound.count >= 4 && SearchText.translitKey(dua.transliteration).contains(sound)
                let score = name >= 64 ? name : words || sounds ? 60 : 0
                if score > 0 { found.append((dua, score)) }
            }
        }
        // Those alike stay in the book's order.
        return found.enumerated().sorted { ($0.element.score, $1.offset) > ($1.element.score, $0.offset) }.map(\.element.dua)
    }
}
