import CoreText
import Foundation

/// A text in centred lines of one height, whatever is in them. It is laid out once, large, and
/// scaled down, so that its lines break alike in every size of the picture.
struct ShareText {
    private static let fine: CGFloat = 4

    private let text: NSAttributedString
    private let setter: CTTypesetter
    /// A line's height, and its baseline's place in it, at the text's own size.
    private let row: CGFloat
    private let baseline: CGFloat
    private let rtl: Bool

    /// Runs of text with how much larger than [size] each is.
    init(_ runs: [(String, CGFloat)], font: CTFont, size: CGFloat, line: CGFloat, color: CGColor, rtl: Bool) {
        var direction: CTWritingDirection = rtl ? .rightToLeft : .leftToRight
        let style = withUnsafeBytes(of: &direction) { value in
            var setting = CTParagraphStyleSetting(spec: .baseWritingDirection, valueSize: MemoryLayout<CTWritingDirection>.size, value: value.baseAddress!)
            return CTParagraphStyleCreate(&setting, 1)
        }
        let text = NSMutableAttributedString()
        for (run, larger) in runs {
            text.append(NSAttributedString(string: run, attributes: [
                .init(kCTFontAttributeName as String): CTFontCreateCopyWithAttributes(font, size * larger * Self.fine, nil, nil),
                .init(kCTForegroundColorAttributeName as String): color,
                .init(kCTParagraphStyleAttributeName as String): style,
            ]))
        }
        let own = CTFontCreateCopyWithAttributes(font, size, nil, nil)
        self.text = text
        self.rtl = rtl
        setter = CTTypesetterCreateWithAttributedString(text)
        row = size * line
        baseline = (row + CTFontGetAscent(own) - CTFontGetDescent(own)) / 2
    }

    func height(_ width: CGFloat, scale: CGFloat) -> CGFloat { CGFloat(lines(width / scale).count) * row * scale }

    /// Draws it in the middle of [width], its top at [y], in lines as long as each other, with no
    /// word left alone on the last.
    func draw(_ on: CGContext, x: CGFloat, y: CGFloat, width: CGFloat, scale: CGFloat) {
        let full = width / scale
        let count = lines(full).count
        var narrow = full / 4, wide = full
        if count > 1 {
            while wide - narrow > 1 {
                let middle = (narrow + wide) / 2
                if lines(middle).count > count { narrow = middle } else { wide = middle }
            }
        }
        let small = scale / Self.fine
        for (i, range) in lines(wide).enumerated() {
            let line = CTTypesetterCreateLine(setter, trimmed(range))
            let long = CTLineGetTypographicBounds(line, nil, nil, nil) * small
            on.saveGState()
            on.translateBy(x: x + (width - long) / 2, y: y + (CGFloat(i) * row + baseline) * scale)
            on.scaleBy(x: small, y: -small)
            on.textMatrix = .identity
            on.textPosition = .zero
            CTLineDraw(line, on)
            on.restoreGState()
        }
    }

    private func lines(_ width: CGFloat) -> [CFRange] {
        var ranges: [CFRange] = []
        var start = 0
        while start < text.length {
            let count = max(CTTypesetterSuggestLineBreak(setter, start, width * Self.fine), 1)
            ranges.append(CFRange(location: start, length: count))
            start += count
        }
        return ranges
    }

    /// Without the space it ends with, which would push the line off the middle.
    private func trimmed(_ range: CFRange) -> CFRange {
        let string = text.string as NSString
        var length = range.length
        while length > 1, let end = Unicode.Scalar(string.character(at: range.location + length - 1)), end == " " || end == "\n" { length -= 1 }
        return CFRange(location: range.location, length: length)
    }
}
