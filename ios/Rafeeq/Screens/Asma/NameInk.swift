import CoreText
import SwiftUI

/// A name of Allah in the Quran's font, as large as fits but no larger than [largest], its ink in
/// the middle of its place.
struct NameInk: Shape {
    let name: String
    let largest: CGFloat

    func path(in rect: CGRect) -> Path { NameOutline.of(name).fit(rect, largest: largest) }

    /// Writing is never mirrored.
    var layoutDirectionBehavior: LayoutDirectionBehavior { .fixed }
}

/// A name's outline and the box its ink fills, read from the font once each.
final class NameOutline: Sendable {
    private static let size: CGFloat = 200
    private nonisolated(unsafe) static let outlines = NSCache<NSString, NameOutline>()

    private let path: Path
    private let ink: CGRect

    static func of(_ text: String) -> NameOutline {
        if let known = outlines.object(forKey: text as NSString) { return known }
        let made = NameOutline(text)
        outlines.setObject(made, forKey: text as NSString)
        return made
    }

    /// The font's own space is so narrow that words touch, so a little is added to it.
    private init(_ text: String) {
        let font = CTFontCreateWithName("_PDMS_Saleem_QuranFont" as CFString, Self.size, nil)
        let whole = CGMutablePath()
        func line(_ text: String) -> CTLine {
            CTLineCreateWithAttributedString(NSAttributedString(string: text, attributes: [.init(kCTFontAttributeName as String): font]))
        }
        let space = CTLineGetTypographicBounds(line(" "), nil, nil, nil) + Self.size * 0.2
        var x: CGFloat = 0
        // From the last word, on the left, to the first.
        for word in text.split(separator: " ").reversed() {
            let words = line(String(word))
            for run in CTLineGetGlyphRuns(words) as! [CTRun] {
                let count = CTRunGetGlyphCount(run)
                var glyphs = [CGGlyph](repeating: 0, count: count)
                var places = [CGPoint](repeating: .zero, count: count)
                CTRunGetGlyphs(run, CFRange(), &glyphs)
                CTRunGetPositions(run, CFRange(), &places)
                let attributes = CTRunGetAttributes(run) as NSDictionary
                let used = attributes[kCTFontAttributeName as String].map { $0 as! CTFont } ?? font
                for (glyph, place) in zip(glyphs, places) {
                    // Core Text draws upwards, the screen down.
                    var at = CGAffineTransform(a: 1, b: 0, c: 0, d: -1, tx: x + place.x, ty: -place.y)
                    if let shape = CTFontCreatePathForGlyph(used, glyph, &at) { whole.addPath(shape) }
                }
            }
            x += CTLineGetTypographicBounds(words, nil, nil, nil) + space
        }
        path = Path(whole)
        ink = whole.boundingBoxOfPath
    }

    func fit(_ rect: CGRect, largest: CGFloat) -> Path {
        guard ink.width > 0, ink.height > 0, rect.width > 0, rect.height > 0 else { return Path() }
        let scale = min(largest / Self.size, rect.width / ink.width, rect.height / ink.height)
        return path.applying(CGAffineTransform(translationX: rect.midX, y: rect.midY).scaledBy(x: scale, y: scale).translatedBy(x: -ink.midX, y: -ink.midY))
    }
}
