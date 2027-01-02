import CoreText
import UIKit

/// Draws the pictures, away from the main thread. What is shown on the screen is the very picture
/// that is shared, only smaller.
enum ShareCard {
    /// The grounds drawn last, which stay as they are while the words over them change.
    nonisolated(unsafe) private static let grounds: NSCache<NSString, CGImage> = {
        let cache = NSCache<NSString, CGImage>()
        cache.totalCostLimit = 56 << 20
        return cache
    }()

    /// The picture, [px] wide.
    static func draw(_ look: ShareLook, _ words: ShareWords, dark: Bool, px: Int) async -> UIImage? {
        await Task.detached(priority: .userInitiated) {
            let named = look.name != .none
            let key = "\(look.design) \(look.shape) \(dark) \(named) \(px)" as NSString
            let ground = grounds.object(forKey: key) ?? ShareBrush.picture(look.shape.size, px: px) {
                ShareArt(brush: $0, dark: dark, named: named).draw(look.design)
            }
            guard let ground else { return nil }
            grounds.setObject(ground, forKey: key, cost: ground.bytesPerRow * ground.height)
            return ShareBrush.picture(look.shape.size, px: px) {
                $0.image(ground)
                write(on: $0.on, look, words, dark: dark)
            }.map { UIImage(cgImage: $0) }
        }.value
    }

    /// The shape an ayah reads well in: a square, or a taller one for a long ayah, whose words
    /// would come out too small.
    static func shape(for look: ShareLook, _ words: ShareWords) async -> ShareShape {
        await Task.detached(priority: .userInitiated) {
            [ShareShape.square, .post].first { shape in
                var tried = look
                tried.shape = shape
                return SharePage(tried, words, dark: false).scale >= 0.72
            } ?? .story
        }.value
    }

    private static func write(on: CGContext, _ look: ShareLook, _ words: ShareWords, dark: Bool) {
        let size = look.shape.size
        let page = SharePage(look, words, dark: dark), to = page.layout
        let middle = CGPoint(x: size.width / 2, y: to.nameTop + to.nameSize / 2)
        switch look.name {
        case .calligraphy: if words.dua == nil { calligraphy(on, words.surah, to, middle) }
        case .plain:
            let font = words.urdu ? CTFontCreateWithName(AppFont.urduName as CFString, 27, nil) : sans(20, .semibold)
            line(on, words.dua != nil ? words.name : words.urdu ? "سورۃ \(words.name)" : "Surah \(words.name)", font, to.name, middle, 0.5, room: to.nameRoom)
        case .none: break
        }
        page.draw(on)
        foot(on, look, words, to, width: size.width, middle: size.height - to.footBottom - 8)
    }

    /// The surah's name from its font, its ink in the middle.
    private static func calligraphy(_ on: CGContext, _ surah: Int, _ to: ShareLayout, _ middle: CGPoint) {
        let font = CTFontCreateWithName("surah-name-v2" as CFString, to.nameSize, nil)
        let text = NSAttributedString(string: String(format: "surah%03d", surah), attributes: [
            .init(kCTFontAttributeName as String): font, .init(kCTForegroundColorAttributeName as String): to.name,
        ])
        let line = CTLineCreateWithAttributedString(text)
        let ink = CTLineGetBoundsWithOptions(line, .useGlyphPathBounds)
        guard ink.width > 0 else { return }
        let fit = min(1, to.nameRoom / ink.width)
        on.saveGState()
        on.translateBy(x: middle.x, y: middle.y)
        on.scaleBy(x: fit, y: -fit)
        on.translateBy(x: -ink.midX, y: -(CTFontGetAscent(font) - CTFontGetDescent(font)) / 2)
        on.textMatrix = .identity
        on.textPosition = .zero
        if to.gilded { on.setTextDrawingMode(.clip) }
        CTLineDraw(line, on)
        if to.gilded {
            // The box is upside down here: its top is its far end.
            ShareShade.linear(ink, 0, 1, [(0, shareColor(0xA87A2A)), (0.4, shareColor(shareGold)), (1, shareColor(0xFBE9B4))]).pour(on)
        }
        on.restoreGState()
    }

    /// The app on the side reading starts from, the ayah's place on the other.
    private static func foot(_ on: CGContext, _ look: ShareLook, _ words: ShareWords, _ to: ShareLayout, width: CGFloat, middle: CGFloat) {
        let quiet = to.quiet.copy(alpha: 0.92) ?? to.quiet
        let small = sans(11, .semibold)
        let left = to.footSide, right = width - left
        if look.app {
            let side: CGFloat = 20, x = words.urdu ? right - side : left
            if let icon = UIImage(named: words.icon)?.cgImage {
                on.saveGState()
                on.translateBy(x: x, y: middle + side / 2)
                on.scaleBy(x: 1, y: -1)
                let box = CGRect(x: 0, y: 0, width: side, height: side)
                on.addPath(CGPath(roundedRect: box, cornerWidth: side * 0.23, cornerHeight: side * 0.23, transform: nil))
                on.clip()
                on.interpolationQuality = .high
                on.draw(icon, in: box)
                on.restoreGState()
            }
            if words.urdu {
                line(on, words.app, CTFontCreateWithName(AppFont.urduName as CFString, 15, nil), quiet, CGPoint(x: x - 6, y: middle), 1)
            } else {
                line(on, words.app, small, quiet, CGPoint(x: x + side + 6, y: middle), 0)
            }
        }
        if look.number {
            if words.urdu {
                let long = line(on, words.reference, small, quiet, CGPoint(x: left, y: middle), 0)
                if words.dua == nil { line(on, words.name, CTFontCreateWithName(AppFont.urduName as CFString, 15, nil), quiet, CGPoint(x: left + long + 6, y: middle), 0) }
            } else {
                line(on, words.dua ?? "\(words.name) \(words.reference)", small, quiet, CGPoint(x: right, y: middle), 1)
            }
        }
    }

    /// One line of text with [at] in the middle of its height, and at its start (0), middle or end (1).
    @discardableResult
    private static func line(_ on: CGContext, _ text: String, _ font: CTFont, _ color: CGColor, _ at: CGPoint, _ align: CGFloat, room: CGFloat = .infinity) -> CGFloat {
        let line = CTLineCreateWithAttributedString(NSAttributedString(string: text, attributes: [
            .init(kCTFontAttributeName as String): font, .init(kCTForegroundColorAttributeName as String): color,
        ]))
        let long = CTLineGetTypographicBounds(line, nil, nil, nil), fit = min(1, room / long)
        on.saveGState()
        on.translateBy(x: at.x - long * fit * align, y: at.y)
        on.scaleBy(x: fit, y: -fit)
        on.textMatrix = .identity
        on.textPosition = CGPoint(x: 0, y: -(CTFontGetAscent(font) - CTFontGetDescent(font)) / 2)
        CTLineDraw(line, on)
        on.restoreGState()
        return long * fit
    }

    static func sans(_ size: CGFloat, _ weight: UIFont.Weight) -> CTFont { UIFont.systemFont(ofSize: size, weight: weight) as CTFont }
}

/// The ayah and its translation, as large as the design's room allows.
struct SharePage {
    let layout: ShareLayout
    /// How far the text had to shrink, 1 for not at all.
    let scale: CGFloat
    private let arabic: ShareText
    private let translation: ShareText?
    private let top: CGFloat
    private let room: CGFloat
    private let width: CGFloat
    private let gap: CGFloat

    init(_ look: ShareLook, _ words: ShareWords, dark: Bool) {
        let size = look.shape.size, named = look.name != .none, tall = look.shape == .story
        let layout = look.design.layout(ShareMeasures(w: size.width, h: size.height, named: named), dark: dark)
        let top = named ? layout.top : layout.bareTop
        let room = size.height - layout.bottom - top, width = size.width - 2 * layout.side
        let shown = look.translation ? words.translation : nil
        let urdu = words.language == "ur"
        let gap: CGFloat = urdu ? 2 : 5

        let arabicSize = (tall ? 39 : 34) * (shown == nil ? 1.2 : 1) * CGFloat(look.arabicSize) / 100
        let khatt = CTFontCreateWithName(AppFont.khattName as CFString, arabicSize, nil)
        var runs: [(String, CGFloat)] = []
        for (i, ayah) in words.ayahs.enumerated() {
            runs.append(((i > 0 ? " " : "") + ayah.text, 1))
            // Several ayahs keep their marks: without them one would run into the next.
            // The mark stays with the ayah's last word.
            if !ayah.mark.isEmpty, look.number || words.ayahs.count > 1 { runs.append(("\u{00A0}", 1)); runs.append((ayah.mark, 1.12)) }
        }
        let arabic = ShareText(runs, font: khatt, size: arabicSize, line: 1.86, color: layout.ink, rtl: true)
        let translation = shown.map { text in
            // The iPhone's own font runs larger than Google Sans, whose sizes the picture goes by on Android.
            let size = (urdu ? (tall ? 22 : 20) : (tall ? 16 : 13.7)) * CGFloat(look.translationSize) / 100
            return ShareText([(text, 1)], font: urdu ? CTFontCreateWithName(AppFont.urduName as CFString, size, nil) : ShareCard.sans(size, .regular),
                             size: size, line: urdu ? 1.72 : 1.5, color: layout.quiet, rtl: rtlLanguages.contains(words.language))
        }
        func height(_ z: CGFloat) -> CGFloat { arabic.height(width, scale: z) + (translation.map { gap + $0.height(width, scale: z) } ?? 0) }

        // No word may be cut in two.
        let longest = words.ayahs.flatMap { $0.text.split(separator: " ") }.map { word in
            CTLineGetTypographicBounds(CTLineCreateWithAttributedString(NSAttributedString(string: String(word), attributes: [.init(kCTFontAttributeName as String): khatt])), nil, nil, nil)
        }.max() ?? 1
        var scale = min(1, width / longest)
        if height(scale) > room {
            var small: CGFloat = 0.1, large = scale
            for _ in 0..<8 {
                let middle = (small + large) / 2
                if height(middle) > room { large = middle } else { small = middle }
            }
            scale = small
        }
        self.layout = layout
        self.scale = scale
        self.arabic = arabic
        self.translation = translation
        self.top = top
        self.room = room
        self.width = width
        self.gap = gap
    }

    func draw(_ on: CGContext) {
        let first = arabic.height(width, scale: scale), second = translation?.height(width, scale: scale) ?? 0
        let y = top + (room - first - second - (translation == nil ? 0 : gap)) / 2
        arabic.draw(on, x: layout.side, y: y, width: width, scale: scale)
        translation?.draw(on, x: layout.side, y: y + first + gap, width: width, scale: scale)
    }
}
