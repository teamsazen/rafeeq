import CoreText
import RafeeqCore
import SwiftUI

/// How a flow of words is set. Lengths are in ems, so one measurement serves every size.
struct FlowStyle: Hashable {
    /// A font's name; nil for the system's.
    let font: String?
    let rtl: Bool
    let line: CGFloat
    let baseline: CGFloat
    let space: CGFloat
    var centered = false

    static let ayah = FlowStyle(font: AppFont.khattName, rtl: true, line: 1.9, baseline: 1.24, space: 0.26)
}

/// An ayah's number and its signs, drawn after its last word.
struct FlowEnd: Hashable {
    let number: Int
    let signs: String
    let style: AyahEnd
}

/// Words set one by one, so that when the size changes each glides to its new place instead of
/// jumping between lines (as in Lafzi Quran): it keeps the gap between where it was and where
/// it belongs, and that gap shrinks to nothing over a few frames. With no words, only the end mark.
struct TextFlow: View {
    let words: [String]
    let size: CGFloat
    let color: Color
    let style: FlowStyle
    var end: FlowEnd?
    @State private var flow = FlowSetting()
    /// The reader's text size from the system, as the app's other text.
    @ScaledMetric private var scale: CGFloat = 1
    @Environment(\.accessibilityReduceMotion) private var still

    /// Room around the frame for signs that reach out of it.
    private static let overhang: CGFloat = 12

    var body: some View {
        let size = size * scale
        let version = flow.use(words, style, end)
        // Watches the clock only while its words are on their way.
        let now = flow.isMoving || (flow.asked != size && flow.asked > 0) ? FlowClock.shared.now : 0
        FlowLayout(flow: flow, version: version, size: size, glides: !still, now: now) {
            Canvas { context, _ in
                context.translateBy(x: Self.overhang, y: Self.overhang)
                flow.draw(in: &context, color: color, now: now)
            }
            .padding(-Self.overhang)
            .environment(\.layoutDirection, .leftToRight)
        }
        .onChange(of: size) { FlowClock.shared.run() }
        .accessibilityElement()
        .accessibilityLabel(Text(verbatim: words.joined(separator: " ")))
    }
}

/// The time the gliding words read, moving only while some are on their way.
@MainActor @Observable
final class FlowClock: NSObject {
    static let shared = FlowClock()
    private(set) var now: TimeInterval = CACurrentMediaTime()
    @ObservationIgnored private var until: TimeInterval = 0
    @ObservationIgnored private var link: CADisplayLink?

    /// Keeps time for as long as a word needs to reach its place.
    func run() {
        until = CACurrentMediaTime() + 0.6
        guard link == nil else { return }
        let link = CADisplayLink(target: self, selector: #selector(tick))
        link.preferredFrameRateRange = CAFrameRateRange(minimum: 60, maximum: 120, preferred: 120)
        link.add(to: .main, forMode: .common)
        self.link = link
    }

    @objc private func tick(_ link: CADisplayLink) {
        now = link.targetTimestamp
        if now > until {
            link.invalidate()
            self.link = nil
        }
    }
}

/// One canvas as wide as it is given and as high as its lines, which are set here.
private struct FlowLayout: Layout {
    let flow: FlowSetting
    /// Changes with the text, so that it is set again.
    let version: Int
    let size: CGFloat
    let glides: Bool
    let now: TimeInterval

    func sizeThatFits(proposal: ProposedViewSize, subviews: Subviews, cache: inout ()) -> CGSize {
        MainActor.assumeIsolated {
            let natural = flow.widest * size
            let width = flow.isMarkAlone ? natural : proposal.width.flatMap { $0.isFinite && $0 > 0 ? $0 : nil } ?? natural
            flow.arrange(width: width, size: size, glides: glides, now: now)
            return CGSize(width: width, height: flow.height(at: now))
        }
    }

    func placeSubviews(in bounds: CGRect, proposal: ProposedViewSize, subviews: Subviews, cache: inout ()) {
        subviews.first?.place(at: bounds.origin, proposal: ProposedViewSize(bounds.size))
    }
}

/// Where the words of one text stand, and how far each still has to go.
@MainActor
private final class FlowSetting {
    private var version = 0
    private var words: [String]?
    private var style = FlowStyle.ayah
    private var end: FlowEnd?
    private var paths: [Path] = []
    private var widths: [CGFloat] = []
    private(set) var widest: CGFloat = 0
    private(set) var isMarkAlone = false

    /// Each word's near edge from the side the text starts on and its baseline, and its gap still to close.
    private var places: [CGPoint] = []
    private var gaps: [CGPoint] = []
    private var width: CGFloat = 0
    private var size: CGFloat = 0
    private var full: CGFloat = 0
    private var gapHeight: CGFloat = 0
    private var started: TimeInterval = 0
    private(set) var asked: CGFloat = 0
    private(set) var isMoving = false

    private static let settle: TimeInterval = 0.075

    /// Takes a text, if it is another one than before, and counts it.
    func use(_ words: [String], _ style: FlowStyle, _ end: FlowEnd?) -> Int {
        guard words != self.words || style != self.style || end != self.end else { return version }
        version += 1
        self.words = words
        self.style = style
        self.end = end
        isMarkAlone = words.isEmpty
        let glyphs = words.map { FlowGlyphs.word($0, style) }
        paths = glyphs.map(\.path)
        widths = glyphs.map(\.width)
        if let end {
            let mark = FlowGlyphs.mark(end, style)
            let last = paths.popLast() ?? Path()
            let gap = isMarkAlone ? 0 : FlowGlyphs.endGap
            var joined = mark.path
            joined.addPath(last, transform: CGAffineTransform(translationX: mark.width + gap, y: 0))
            paths.append(joined)
            widths.append((widths.popLast() ?? 0) + gap + mark.width)
        }
        widest = widths.max() ?? 0
        places = Array(repeating: .zero, count: paths.count)
        gaps = places
        width = 0
        asked = 0
        size = 0
        isMoving = false
        return version
    }

    /// How much of the gaps is left, from 1 to 0.
    private func left(at now: TimeInterval) -> CGFloat {
        isMoving ? exp(-max(0, now - started) / Self.settle) : 0
    }

    func height(at now: TimeInterval) -> CGFloat { full + gapHeight * left(at: now) }

    /// The narrowest the lines can be without there being more of them: centred lines come out about
    /// as long as each other, with no word left alone on the last.
    private func evenWidth(_ width: CGFloat, _ size: CGFloat) -> CGFloat {
        func lines(_ room: CGFloat) -> Int {
            var pen: CGFloat = 0, count = 1
            for word in widths {
                if pen > 0, pen + word * size > room + 0.5 {
                    pen = 0
                    count += 1
                }
                pen += (word + style.space) * size
            }
            return count
        }
        let wanted = lines(width)
        guard wanted > 1 else { return width }
        var narrow = min(width, (widths.max() ?? 0) * size), wide = width
        while wide - narrow > 1 {
            let middle = (narrow + wide) / 2
            if lines(middle) > wanted { narrow = middle } else { wide = middle }
        }
        return wide
    }

    func arrange(width: CGFloat, size wanted: CGFloat, glides: Bool, now: TimeInterval) {
        guard width != self.width || wanted != asked else {
            if isMoving, left(at: now) * max(abs(gapHeight), 200) < 0.3 { isMoving = false }
            return
        }
        let glide = glides && asked > 0 && width == self.width
        // A word too long for the line sets the limit.
        let size = min(wanted, width / max(widest, 0.01))
        let growth = self.size > 0 ? size / self.size : 1
        let left = left(at: now)
        for i in places.indices {
            gaps[i] = CGPoint(x: (places[i].x + gaps[i].x * left) * growth, y: (places[i].y + gaps[i].y * left) * growth)
        }
        gapHeight = (full + gapHeight * left) * growth
        self.width = width
        self.size = size
        asked = wanted
        var pen: CGFloat = 0
        var line: CGFloat = 0
        var first = 0
        let breakAt = style.centered ? evenWidth(width, size) : width
        func endLine(before next: Int) {
            guard style.centered else { return }
            let room = max(0, width - (pen - style.space * size)) / 2
            for i in first..<next { places[i].x += room }
            first = next
        }
        for i in places.indices {
            let w = widths[i] * size
            if pen > 0, pen + w > breakAt + 0.5 {
                endLine(before: i)
                pen = 0
                line += 1
            }
            places[i] = CGPoint(x: pen, y: (line * style.line + style.baseline) * size)
            pen += w + style.space * size
        }
        endLine(before: places.count)
        full = (line + 1) * style.line * size
        isMoving = glide
        started = now
        guard glide else { return }
        for i in places.indices {
            gaps[i].x -= places[i].x
            gaps[i].y -= places[i].y
        }
        gapHeight -= full
    }

    func draw(in context: inout GraphicsContext, color: Color, now: TimeInterval) {
        let left = left(at: now)
        for i in paths.indices {
            let start = places[i].x + gaps[i].x * left
            var word = context
            word.translateBy(x: style.rtl ? width - start - widths[i] * size : start, y: places[i].y + gaps[i].y * left)
            word.scaleBy(x: size, y: size)
            word.fill(paths[i], with: .color(color))
        }
    }
}

/// Words as outlines an em high, from the left end of the baseline with y pointing down.
@MainActor
private enum FlowGlyphs {
    struct Word {
        let path: Path
        let width: CGFloat
    }

    // The end mark against the ayah's size, as in Lafzi Quran: 20, 31, 6 and 19 to 27.
    static let endGap: CGFloat = 6 / 27
    private static let number: CGFloat = 20 / 27
    private static let roundel: CGFloat = 31 / 27
    private static let sign: CGFloat = 19 / 27

    private static var known: [String: Word] = [:]

    static func word(_ text: String, _ style: FlowStyle) -> Word {
        let key = "\(style.font ?? "")\(style.rtl)\(text)"
        if let word = known[key] { return word }
        // A surah's words, not the whole Quran's.
        if known.count > 6000 { known.removeAll() }
        let word = outline(text, font: style.font, rtl: style.rtl)
        known[key] = word
        return word
    }

    static func mark(_ end: FlowEnd, _ style: FlowStyle) -> Word {
        let digits = String(String.UnicodeScalarView(String(end.number).unicodeScalars.map { Unicode.Scalar($0.value - 0x30 + 0x660)! }))
        guard end.style == .book else {
            return outline("\u{06DD}\(digits)\(end.signs)", font: style.font, rtl: true, ems: roundel)
        }
        let mark = outline("(\(digits))", font: "GeezaPro", rtl: true, ems: number)
        guard !end.signs.isEmpty else { return mark }
        // As printed: the pause sign over the middle of the number.
        let signs = outline(end.signs, font: style.font, rtl: true)
        let ink = signs.path.boundingRect
        var path = mark.path
        path.addPath(signs.path, transform: CGAffineTransform(translationX: mark.width / 2 - ink.midX, y: -sign - ink.maxY))
        return Word(path: path, width: mark.width)
    }

    private static func outline(_ text: String, font: String?, rtl: Bool, ems: CGFloat = 1) -> Word {
        // Embedded in the text's own direction, so that brackets and stops fall on the right side.
        let text = rtl ? "\u{202B}\(text)\u{202C}" : text
        // Shaped at one size and scaled. The system font's letters change with their size, so near the one it is read at.
        let unit: CGFloat = font == nil ? 17 : 100
        let shaped = font.map { CTFontCreateWithName($0 as CFString, unit, nil) } ?? UIFont.systemFont(ofSize: unit) as CTFont
        let attributes = [kCTFontAttributeName: shaped] as CFDictionary
        let line = CTLineCreateWithAttributedString(CFAttributedStringCreate(nil, text as CFString, attributes))
        let path = CGMutablePath()
        for run in CTLineGetGlyphRuns(line) as! [CTRun] {
            let runFont = (CTRunGetAttributes(run) as! [CFString: Any])[kCTFontAttributeName] as! CTFont
            let count = CTRunGetGlyphCount(run)
            var glyphs = [CGGlyph](repeating: 0, count: count)
            var positions = [CGPoint](repeating: .zero, count: count)
            CTRunGetGlyphs(run, CFRange(), &glyphs)
            CTRunGetPositions(run, CFRange(), &positions)
            for (glyph, at) in zip(glyphs, positions) {
                guard let shape = CTFontCreatePathForGlyph(runFont, glyph, nil) else { continue }
                path.addPath(shape, transform: CGAffineTransform(translationX: at.x, y: at.y))
            }
        }
        let scale = ems / unit
        var flip = CGAffineTransform(scaleX: scale, y: -scale)
        return Word(path: Path(path.copy(using: &flip) ?? path), width: CTLineGetTypographicBounds(line, nil, nil, nil) * scale)
    }
}
