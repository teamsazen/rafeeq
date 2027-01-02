import CoreText
import RafeeqCore
import UIKit

/// Draws the 16 line Quran's pages as they are in print, for the Mushaf on its stand: the ink, and
/// where there is gold, which the light catches.
struct MushafPaint: @unchecked Sendable {
    let quran: SixteenLineQuran
    let paper: CGImage
    /// The bismillah's hand, as chosen in the reader.
    let hand: BismillahStyle
    private static let size = CGSize(width: 1000, height: 1440)
    private static let frame = CGRect(x: 86, y: 112, width: 828, height: 1226)
    private static let band: CGFloat = 34

    struct Page: @unchecked Sendable { let color: CGImage, gold: CGImage, rough: CGImage }

    private enum Layer {
        case color, gold, rough
        var ink: CGColor? { self == .color ? UIColor(red: 0.07, green: 0.045, blue: 0.025, alpha: 1).cgColor : nil }
        var teal: CGColor? { self == .color ? UIColor(red: 0.03, green: 0.26, blue: 0.23, alpha: 1).cgColor : nil }
        var gold: CGColor {
            switch self {
            case .color: UIColor(red: 1, green: 0.78, blue: 0.4, alpha: 1).cgColor
            case .gold: CGColor(gray: 1, alpha: 1)
            case .rough: CGColor(gray: 0.29, alpha: 1)
            }
        }
    }

    func page(_ n: Int, scale: CGFloat) -> Page {
        Page(color: draw(n, .color, scale), gold: draw(n, .gold, scale * 0.64), rough: draw(n, .rough, scale * 0.64))
    }

    private func draw(_ n: Int, _ layer: Layer, _ scale: CGFloat) -> CGImage {
        let w = Int(Self.size.width * scale), h = Int(Self.size.height * scale), color = layer == .color
        let c = CGContext(data: nil, width: w, height: h, bitsPerComponent: 8, bytesPerRow: 0, space: color ? CGColorSpace(name: CGColorSpace.sRGB)! : CGColorSpaceCreateDeviceGray(),
                          bitmapInfo: color ? CGImageAlphaInfo.noneSkipLast.rawValue : CGImageAlphaInfo.none.rawValue)!
        c.interpolationQuality = .high
        c.saveGState()
        if color {
            if n % 2 == 0 { c.translateBy(x: CGFloat(w), y: 0); c.scaleBy(x: -1, y: 1) }
            c.draw(paper, in: CGRect(x: 0, y: 0, width: w, height: h))
        } else {
            c.setFillColor(gray: layer == .gold ? 0 : 0.95, alpha: 1)
            c.fill(CGRect(x: 0, y: 0, width: w, height: h))
        }
        c.restoreGState()
        // From here on, y runs down.
        c.translateBy(x: 0, y: CGFloat(h))
        c.scaleBy(x: scale, y: -scale)
        // Before the first page and after the last there is only paper.
        guard quran.pages.indices.contains(n - 1) else { return c.makeImage()! }
        border(c, layer)
        head(c, n, layer)
        lines(c, n, layer)
        return c.makeImage()!
    }

    private func star(_ c: CGContext, _ x: CGFloat, _ y: CGFloat, _ r: CGFloat) {
        for i in 0..<16 {
            let a = CGFloat(i) * .pi / 8, q = i % 2 == 1 ? r * 0.62 : r, p = CGPoint(x: x + cos(a) * q, y: y + sin(a) * q)
            if i == 0 { c.move(to: p) } else { c.addLine(to: p) }
        }
        c.fillPath()
    }

    /// A band of eight-pointed stars between gold rules.
    private func border(_ c: CGContext, _ layer: Layer) {
        let f = Self.frame, b = Self.band
        if let teal = layer.teal {
            c.setFillColor(teal)
            c.addRect(f)
            c.addRect(f.insetBy(dx: b, dy: b))
            c.fillPath(using: .evenOdd)
        }
        let nx = 23, ny = 34, sx = (f.width - b) / CGFloat(nx), sy = (f.height - b) / CGFloat(ny)
        func mark(_ x: CGFloat, _ y: CGFloat, _ k: Int) {
            c.setFillColor(layer.gold)
            if k % 2 == 1 {
                star(c, x, y, 10.5)
                if let teal = layer.teal { c.setFillColor(teal); star(c, x, y, 4) }
            } else {
                c.addLines(between: [CGPoint(x: x - 7, y: y), CGPoint(x: x, y: y - 7), CGPoint(x: x + 7, y: y), CGPoint(x: x, y: y + 7)])
                c.fillPath()
            }
        }
        for i in 0...nx { for y in [f.minY + b / 2, f.maxY - b / 2] { mark(f.minX + b / 2 + CGFloat(i) * sx, y, i + 1) } }
        for i in 1..<ny { for x in [f.minX + b / 2, f.maxX - b / 2] { mark(x, f.minY + b / 2 + CGFloat(i) * sy, i + 1) } }
        c.setStrokeColor(layer.gold)
        for (d, w) in [(-7.0, 3.0), (0, 4), (b, 4)] { c.stroke(f.insetBy(dx: d, dy: d), width: w) }
    }

    /// The surah and the juz above, the page's number below.
    private func head(_ c: CGContext, _ n: Int, _ layer: Layer) {
        guard let ink = layer.ink else { return }
        let f = Self.frame
        name(c, quran.surahForPage(n), 46, ink, right: f.maxX, y: 86)
        text(c, "الجزء", 34, ink, left: f.minX + 62, y: 80)
        text(c, arabic(quran.juzForPage(n)), 92, ink, left: f.minX + 4, y: 86)
        text(c, arabic(n), 84, ink, middle: 500, y: 1400)
    }

    private func lines(_ c: CGContext, _ n: Int, _ layer: Layer) {
        let f = Self.frame, its = quran.pages[n - 1], few = its.count <= 8
        let top0 = f.minY + Self.band + 8, height = (f.maxY - Self.band - 8 - top0) / CGFloat(few ? its.count + 4 : 16), top = top0 + (few ? height * 2 : 0)
        let left = f.minX + Self.band + 14, right = f.maxX - Self.band - 14, room = right - left
        let probe = Self.khatt(100), ring = Self.khatt(82)
        func width(_ w: PageWord) -> CGFloat { CTLineGetTypographicBounds(Self.line(w.text, w.end ? ring : probe, nil), nil, nil, nil) / 100 }
        let widths: [[CGFloat]] = color(layer) ? its.map { if case .ayahs(let l) = $0 { l.words.map(width) } else { [] } } : []
        // One size for the page, as large as most of its lines allow; the few longest are set closer.
        var natural: [CGFloat] = []
        for (i, w) in widths.enumerated() { if case .ayahs(let l) = its[i], !l.centered { natural.append(w.reduce(0, +) + 0.2 * CGFloat(w.count - 1)) } }
        natural.sort()
        let size = min(height * 0.6, natural.isEmpty ? .infinity : room / natural[min(natural.count - 1, Int(Double(natural.count) * 0.84))])
        let word = Self.khatt(size), end = Self.khatt(size * 0.82), teal = UIColor(red: 0.05, green: 0.4, blue: 0.35, alpha: 1).cgColor
        for (i, line) in its.enumerated() {
            let y = top + CGFloat(i) * height
            if i < its.count - 1, color(layer) {
                c.setFillColor(UIColor(red: 0.8, green: 0.66, blue: 0.42, alpha: 1).cgColor)
                c.fill(CGRect(x: left - 6, y: y + height - 0.7, width: room + 12, height: 1.4))
            }
            switch line {
            case .surahName(let surah):
                let box = CGRect(x: left, y: y + 5, width: room, height: height - 10), inner = box.insetBy(dx: 5, dy: 5)
                if let teal = layer.teal { c.setFillColor(teal); c.addPath(CGPath(roundedRect: box, cornerWidth: box.height / 2, cornerHeight: box.height / 2, transform: nil)); c.fillPath() }
                c.setStrokeColor(layer.gold)
                c.setLineWidth(3)
                c.addPath(CGPath(roundedRect: inner, cornerWidth: inner.height / 2, cornerHeight: inner.height / 2, transform: nil))
                c.strokePath()
                let (size, drawn) = title(surah, height), name = Self.surah(surah, size, layer.gold)
                if quran.bismillahInBanner(n, i) {
                    // Side by side, with as much room between them as at the ends. The tall hands are too small to read here.
                    let hand = self.hand == .script ? self.hand : .long, tall = height - 28, wide = tall * Calligraphy.bismillah(hand).box.width / Calligraphy.bismillah(hand).box.height
                    let gap = (room - wide - drawn.width) / 3
                    bismillah(c, hand, CGRect(x: left + gap, y: box.midY - tall / 2, width: wide, height: tall), layer.gold)
                    put(c, name, right - gap - drawn.maxX, box.midY + drawn.midY)
                } else {
                    put(c, name, 500 - drawn.midX, box.midY + drawn.midY)
                }
            case .bismillah:
                let hand = self.hand == .nastaleeq ? .thuluth : self.hand
                if let ink = layer.ink { bismillah(c, hand, CGRect(x: 500 - room * 0.35, y: y + height * 0.09, width: room * 0.7, height: height * 0.82), ink) }
            case .ayahs(let l):
                guard let ink = layer.ink else { continue }
                let w = widths[i].map { $0 * size }, total = w.reduce(0, +), between = CGFloat(max(1, w.count - 1)), least = 0.17 * size
                var gap = l.centered ? 0.2 * size : (room - total) / between, squeeze: CGFloat = 1
                if gap < least || total + gap * between > room {
                    squeeze = min(1, room / (total + least * between))
                    gap = max(gap, least) * squeeze
                }
                var x = 500 + (total * squeeze + gap * between) / 2
                for (k, its) in l.words.enumerated() {
                    x -= w[k] * squeeze
                    put(c, Self.line(its.text, its.end ? end : word, its.end ? teal : ink), x, y + height * 0.5 + size * 0.29, squeeze)
                    x -= gap
                }
            }
        }
    }

    private func color(_ layer: Layer) -> Bool { layer == .color }

    /// The bismillah, fitted and centred in [rect].
    private func bismillah(_ c: CGContext, _ hand: BismillahStyle, _ rect: CGRect, _ color: CGColor) {
        c.addPath(BismillahShape(style: hand).path(in: rect).cgPath)
        c.setFillColor(color)
        c.fillPath()
    }

    /// A surah's name for a band [height] high, and where its ink lies about its start, up being positive.
    private func title(_ surah: Int, _ height: CGFloat) -> (size: CGFloat, drawn: CGRect) {
        func drawn(_ size: CGFloat) -> CGRect { CTLineGetBoundsWithOptions(Self.surah(surah, size, nil), .useGlyphPathBounds) }
        let size = height * 0.84, ink = drawn(size), less = min(1, (height - 24) / max(ink.height, 1))
        return (size * less, drawn(size * less))
    }

    private static func surah(_ surah: Int, _ size: CGFloat, _ color: CGColor?) -> CTLine {
        line(String(format: "surah%03d", surah), CTFontCreateWithName("surah-name-v2" as CFString, size, nil), color, rtl: false)
    }

    private func arabic(_ n: Int) -> String { String(n).unicodeScalars.map { String(UnicodeScalar(0x660 + $0.value - 48)!) }.joined() }

    private static func khatt(_ size: CGFloat) -> CTFont { CTFontCreateWithName(AppFont.khattName as CFString, size, nil) }

    private static func line(_ s: String, _ font: CTFont, _ color: CGColor?, rtl: Bool = true) -> CTLine {
        var its: [NSAttributedString.Key: Any] = [.font: font]
        if let color { its[NSAttributedString.Key(kCTForegroundColorAttributeName as String)] = color }
        // Set right to left whatever the word: a ring's number has no direction of its own.
        return CTLineCreateWithAttributedString(NSAttributedString(string: rtl ? "\u{202B}\(s)\u{202C}" : s, attributes: its))
    }

    private func put(_ c: CGContext, _ line: CTLine, _ x: CGFloat, _ y: CGFloat, _ squeeze: CGFloat = 1) {
        c.saveGState()
        c.translateBy(x: x, y: y)
        c.scaleBy(x: squeeze, y: -1)
        c.textPosition = .zero
        CTLineDraw(line, c)
        c.restoreGState()
    }

    private func text(_ c: CGContext, _ s: String, _ size: CGFloat, _ color: CGColor, left: CGFloat? = nil, middle: CGFloat? = nil, y: CGFloat) {
        let l = Self.line(s, Self.khatt(size), color), w = CTLineGetTypographicBounds(l, nil, nil, nil)
        put(c, l, left ?? (middle ?? 0) - w / 2, y)
    }

    private func name(_ c: CGContext, _ surah: Int, _ size: CGFloat, _ color: CGColor, right: CGFloat, y: CGFloat) {
        let l = Self.surah(surah, size, color)
        put(c, l, right - CTLineGetTypographicBounds(l, nil, nil, nil), y)
    }
}
