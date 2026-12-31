import CoreText
import RafeeqCore
import SwiftUI

private let linesPerPage = 16
/// The end mark is drawn a little smaller than the words.
private let ringScale: CGFloat = 0.82
/// Between two words, as shares of the font's size: usually, and at the least.
private let usualGap: CGFloat = 0.2
private let leastGap: CGFloat = 0.17

/// Where everything on a page of the 16 line mushaf goes, for a canvas of one size, in the
/// DigitalKhatt IndoPak font; as the Android app's.
struct PagePlaces {
    /// A line's words, from the right: each one set in type, its left edge and its width, and
    /// how far the line is pressed together.
    struct Line {
        let words: [PageWord]
        let set: [CTLine]
        let lefts: [CGFloat]
        let widths: [CGFloat]
        let gap: CGFloat
        let squeeze: CGFloat

        /// From an ayah's last word on this line to its first.
        func band(_ ayah: Int) -> ClosedRange<CGFloat>? {
            guard let first = words.firstIndex(where: { $0.ayah == ayah }), let last = words.lastIndex(where: { $0.ayah == ayah }) else { return nil }
            return (lefts[last] - gap / 2)...(lefts[first] + widths[first] + gap / 2)
        }
    }

    let top: CGFloat
    let lineHeight: CGFloat
    let fontSize: CGFloat
    /// Nil for a surah's banner and its bismillah, which are drawings.
    let lines: [Line?]

    func lineTop(_ index: Int) -> CGFloat { top + CGFloat(index) * lineHeight }

    /// The ayah (surah * 1000 + ayah) under a finger, if any.
    func ayah(at point: CGPoint) -> Int? {
        let index = Int(((point.y - top) / lineHeight).rounded(.down))
        guard lines.indices.contains(index), let line = lines[index] else { return nil }
        return line.lefts.indices
            .first { point.x >= line.lefts[$0] - line.gap / 2 && point.x <= line.lefts[$0] + line.widths[$0] + line.gap / 2 }
            .map { line.words[$0].ayah }
    }

    /// The lines' type, laid out with the colour of the moment.
    private static func set(_ word: PageWord, _ font: CTFont) -> CTLine {
        // Right to left whatever the word: a ring's number and signs have no direction of their own.
        CTLineCreateWithAttributedString(NSAttributedString(string: "\u{202B}\(word.text)\u{202C}", attributes: [
            .font: font, NSAttributedString.Key(kCTForegroundColorFromContextAttributeName as String): true,
        ]))
    }

    private static func width(_ line: CTLine) -> CGFloat { CGFloat(CTLineGetTypographicBounds(line, nil, nil, nil)) }

    /// Lays out [page] (1-based) for a canvas of [size], [side] in from its edges.
    static func make(_ quran: SixteenLineQuran, _ page: Int, _ size: CGSize, side: CGFloat = 2) -> PagePlaces {
        let lines = quran.pages[page - 1]
        // The two opening pages hold only a few lines, printed larger.
        let lineHeight = size.height / CGFloat(lines.count <= 8 ? lines.count + 4 : linesPerPage)
        let room = size.width - side * 2
        let words: [[PageWord]?] = lines.map { line in
            switch line {
            case .ayahs(let its): its.words
            case .surahName, .bismillah: nil
            }
        }
        let centered = lines.map { line in if case .ayahs(let its) = line { its.centered } else { true } }
        // Every word's width as a share of the font's size.
        let probe = CTFontCreateWithName(AppFont.khattName as CFString, 100, nil)
        let shares = words.map { $0?.map { width(set($0, probe)) / 100 * ($0.end ? ringScale : 1) } }
        // One size for the page, as large as most of its lines allow; the few longest are set closer.
        let natural = zip(shares, centered).compactMap { w, centered in
            centered ? nil : w.map { $0.reduce(0, +) + usualGap * CGFloat($0.count - 1) }
        }.sorted()
        let fits = natural.isEmpty ? .greatestFiniteMagnitude : room / natural[min(Int(CGFloat(natural.count) * 0.84), natural.count - 1)]
        let fontSize = min(lineHeight * 0.6, fits)
        let font = CTFontCreateWithName(AppFont.khattName as CFString, fontSize, nil)
        let ring = CTFontCreateWithName(AppFont.khattName as CFString, fontSize * ringScale, nil)

        let placed: [Line?] = lines.indices.map { i in
            guard let words = words[i], let shares = shares[i] else { return nil }
            let total = shares.reduce(0, +) * fontSize
            let between = CGFloat(max(1, shares.count - 1))
            let free = centered[i] ? usualGap * fontSize : (room - total) / between
            let least = leastGap * fontSize
            let squeeze = min(1, free < least || total + free * between > room ? room / (total + least * between) : 1)
            let gap = max(free, least) * squeeze
            let widths = shares.map { $0 * fontSize * squeeze }
            var right = (size.width + widths.reduce(0, +) + gap * CGFloat(shares.count - 1)) / 2
            let lefts = widths.map { width in
                defer { right -= width + gap }
                return right - width
            }
            return Line(words: words, set: words.map { set($0, $0.end ? ring : font) }, lefts: lefts, widths: widths, gap: gap, squeeze: squeeze)
        }
        return PagePlaces(top: (size.height - lineHeight * CGFloat(lines.count)) / 2, lineHeight: lineHeight, fontSize: fontSize, lines: placed)
    }
}

/// The pages last seen, kept: setting a page in type takes a moment.
@MainActor
enum PagePlacesCache {
    private static var pages: [String: PagePlaces] = [:]

    static func get(_ quran: SixteenLineQuran, _ page: Int, _ size: CGSize) -> PagePlaces {
        let key = "\(page)-\(Int(size.width))-\(Int(size.height))"
        if let hit = pages[key] { return hit }
        if pages.count > 24 { pages.removeAll() }
        let made = PagePlaces.make(quran, page, size)
        pages[key] = made
        return made
    }
}
