import Foundation

/*
 * The IndoPak 16 line (Taj Company) mushaf, as the Android app's data/quran/SixteenLine.kt. Its
 * layout is from the Quranic Universal Library (android/scripts/sixteen_line_layout.py): how many
 * words each line holds. The words are the ayah by ayah reader's own, from IndoPakText.
 */

/// A word of the [ayah] (surah * 1000 + ayah), or its [end] mark: the ring with its number, and
/// the signs that go with it.
public struct PageWord: Hashable, Sendable {
    public let text: String
    public let ayah: Int
    public let end: Bool
}

/// Words in reading order. Short lines sit in the middle.
public struct AyahLine: Hashable, Sendable {
    public let words: [PageWord]
    public let centered: Bool
}

public enum SixteenLine: Hashable, Sendable {
    /// The decorated banner that opens a surah.
    case surahName(Int)
    case bismillah
    case ayahs(AyahLine)
}

/// A page and, when known, the line on it to point out.
public struct SixteenLinePosition: Hashable, Sendable {
    public let page: Int
    public let line: Int?

    public init(page: Int, line: Int? = nil) {
        self.page = page
        self.line = line
    }
}

/// Where a juz is read in four: its start, rub', nisf and thalatha.
public enum JuzQuarter: Int, CaseIterable, Sendable {
    case start, rub, nisf, thalatha
}

public final class SixteenLineQuran: Sendable {
    /// Page n is pages[n - 1].
    public let pages: [[SixteenLine]]
    public let surahStartPages: [Int]
    public let juzStartPages: [Int]
    public let juzQuarters: [SixteenLinePosition]

    /// The page each ayah (surah * 1000 + ayah) starts on.
    public let ayahPages: [Int: Int]

    public var pageCount: Int { pages.count }

    init(pages: [[SixteenLine]], surahStartPages: [Int], juzStartPages: [Int], juzQuarters: [SixteenLinePosition]) {
        self.pages = pages
        self.surahStartPages = surahStartPages
        self.juzStartPages = juzStartPages
        self.juzQuarters = juzQuarters
        var starts: [Int: Int] = [:]
        starts.reserveCapacity(6236)
        for (p, page) in pages.enumerated() {
            for case .ayahs(let line) in page {
                for word in line.words where starts[word.ayah] == nil { starts[word.ayah] = p + 1 }
            }
        }
        ayahPages = starts
    }

    /// Whether the banner at [line] of [page] holds the bismillah too: most surahs have no line for it, and At-Tawba has none at all.
    public func bismillahInBanner(_ page: Int, _ line: Int) -> Bool {
        let its = pages[page - 1]
        guard case .surahName(let surah) = its[line], surah != 1, surah != 9 else { return false }
        return !(its.indices.contains(line + 1) && its[line + 1] == .bismillah)
    }

    public func juzQuarter(_ juz: Int, _ quarter: JuzQuarter) -> SixteenLinePosition {
        juzQuarters[(juz - 1) * 4 + quarter.rawValue]
    }

    /// The banner that opens [surah].
    public func surahStart(_ surah: Int) -> SixteenLinePosition {
        let page = surahStartPages[surah - 1]
        let line = pages[page - 1].firstIndex { $0 == .surahName(surah) }
        return SixteenLinePosition(page: page, line: line)
    }

    public func juzForPage(_ page: Int) -> Int { lastStartAtOrBefore(juzStartPages, page) }

    /// The surah being read at the top of [page].
    public func surahForPage(_ page: Int) -> Int {
        if case .surahName(let number) = pages[page - 1].first { return number }
        // A surah can start lower on the page, so look for the previous start.
        var surah = 1
        for (i, start) in surahStartPages.enumerated() where start < page { surah = i + 1 }
        return surah
    }

    private func lastStartAtOrBefore(_ starts: [Int], _ page: Int) -> Int {
        var number = 1
        for (i, start) in starts.enumerated() where start <= page { number = i + 1 }
        return number
    }

    /// Reads the layout in quran_16_line.json and fills it with the [text] of quran_indopak.json.
    public static func load(from url: URL, text: [Int: AyahWords]) throws -> SixteenLineQuran { try parse(Data(contentsOf: url), text) }

    static func parse(_ data: Data, _ text: [Int: AyahWords]) throws -> SixteenLineQuran {
        guard let json = try JSONSerialization.jsonObject(with: data) as? [String: Any],
              let rawPages = json["pages"] as? [[[Any]]],
              let surahStart = json["surahStart"] as? [Int],
              let juzStart = json["juzStart"] as? [Int],
              let quarters = json["quarters"] as? [[Int]]
        else { throw CocoaError(.fileReadCorruptFile) }
        // Every word of the Quran in order, each ayah closed by its end mark.
        var words: [PageWord] = []
        words.reserveCapacity(84_000)
        for surah in 1...114 {
            var ayah = 1
            while let its = text[surah * 1000 + ayah] {
                let key = surah * 1000 + ayah
                words += its.words.map { PageWord(text: $0, ayah: key, end: false) }
                words.append(PageWord(text: "\u{06DD}" + arabicDigits(ayah) + its.signs, ayah: key, end: true))
                ayah += 1
            }
        }
        var next = 0
        let pages: [[SixteenLine]] = try rawPages.map { page in
            try page.map { line in
                switch line.first as? String {
                case "s":
                    guard let number = line[1] as? Int else { throw CocoaError(.fileReadCorruptFile) }
                    return .surahName(number)
                case "b":
                    return .bismillah
                default:
                    guard line.count == 3, let centered = line[1] as? Int, let count = line[2] as? Int, next + count <= words.count else {
                        throw CocoaError(.fileReadCorruptFile)
                    }
                    defer { next += count }
                    return .ayahs(AyahLine(words: Array(words[next..<next + count]), centered: centered == 1))
                }
            }
        }
        guard next == words.count else { throw CocoaError(.fileReadCorruptFile) }
        return SixteenLineQuran(
            pages: pages,
            surahStartPages: surahStart,
            juzStartPages: juzStart,
            juzQuarters: quarters.map { SixteenLinePosition(page: $0[0], line: $0[1]) }
        )
    }

    private static func arabicDigits(_ n: Int) -> String {
        String(String.UnicodeScalarView(String(n).unicodeScalars.compactMap { Unicode.Scalar($0.value + 0x0660 - 0x30) }))
    }
}
