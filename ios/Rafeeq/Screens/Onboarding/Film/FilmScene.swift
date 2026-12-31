import SwiftUI

/// The film is laid out on a page this big, and drawn as large as the screen has room for.
let filmWide = 393.0, filmTall = 852.0

/// Draws the film: everything in it at the second [t], from the time alone.
@MainActor
struct FilmPen {
    let pictures: FilmPictures?
    let words: FilmWords
    let dark: Bool
    let size: CGSize
    /// The points of the screen in a point of the page, and how far in the page begins.
    let unit, left: Double

    let mid = filmWide / 2
    var rtl: Bool { words.rtl }

    /// The card with its people's way of reading: what is [x] from its start, in a space [wide].
    func at(_ x: Double, _ wide: Double) -> Double { rtl ? wide - x : x }

    /// The scene at [t], and past its end, [open] of the way into the first step: the icon at the
    /// top, over the page the steps come up on.
    func draw(_ screen: GraphicsContext, _ t: Double, open: Double = 0) {
        var c = screen
        c.translateBy(x: left, y: 0)
        c.scaleBy(x: unit, y: unit)
        let from = -left / unit, to = from + size.width / unit, foot = size.height / unit
        let hour = FilmTime.day(t)
        let night = (hour < 0.2 ? 1 - part(hour, 0.05, 0.17) : part(hour, 0.7, 0.88)) * (1 - part(hour, 1.02, 1.14))
        let dawn = soft(part(hour, 1.06, 1.25)), lit = part(hour, 1.08, 1.2)
        let fold = both(part(t, FilmTime.fold, FilmTime.fold + 1.05))
        let dim = dark ? soft(min(max(open, 0), 1)) : 0

        // The page the icon is left on; in the dark theme it goes dark as the steps come.
        if fold > 0 {
            c.fill(Path(CGRect(x: from, y: 0, width: to - from, height: foot)), with: .linearGradient(
                Gradient(colors: [Ink(0xFDFCF6).mix(Ink(0x0B1514), dim).color, Ink(0xE9F2EA).mix(Ink(0x12211F), dim).color]),
                startPoint: .zero, endPoint: CGPoint(x: 0, y: foot)))
        }
        if t < FilmTime.fold + 1.12 {
            var s = c
            if fold > 0 {
                // It closes round its middle and becomes the icon.
                let k = mix(1, 0.36545, fold)
                s.translateBy(x: mid, y: 375.6 - 45.6 * fold)
                s.scaleBy(x: k, y: k)
                s.translateBy(x: -mid, y: -375.6)
                let x = mix(from, -44.3, fold), y = 134.8 * fold
                s.clip(to: Path(roundedRect: CGRect(x: x, y: y, width: mix(to, filmWide + 44.3, fold) - x, height: mix(foot, filmTall - 235.6, fold) - y), cornerRadius: 113 * soft(fold)))
            }
            scene(s, t, hour, night, dawn, fold, from, to, foot)
        }
        lanterns(c, t)
        name(c, t, hour, Ink(0xFFFDF7).mix(Ink(0x0A4F48), lit).mix(Ink(0xFFFDF7), dim).color)
        card(c, t)
        icons(c, t, open)
        light(c, t)
        titles(c, t, open)
    }

    // MARK: - What everything is drawn with

    enum Side { case start, middle, end }

    /// A line of text with its middle at [y], beginning at [x], centred on it or ending there.
    func text(_ c: GraphicsContext, _ text: String, _ x: Double, _ y: Double, _ size: Double, _ color: Color, urdu: Double? = nil, _ weight: Font.Weight = .regular,
              _ side: Side = .start, alpha: Double = 1, khatt: Bool = false, latin: Bool = false, gap: Double = 19, scale: Double = 1) {
        guard alpha > 0.004 else { return }
        var c = c
        c.opacity *= min(alpha, 1)
        if scale != 1 {
            c.translateBy(x: x, y: y)
            c.scaleBy(x: scale, y: scale)
            c.translateBy(x: -x, y: -y)
        }
        let nastaliq = rtl && !khatt && !latin
        let font: Font = khatt ? .custom(AppFont.khattName, fixedSize: size)
            : nastaliq ? .custom(AppFont.urduName, fixedSize: urdu ?? size * 1.12).weight(weight) : .system(size: size * 0.96, weight: weight).monospacedDigit()
        let anchor: UnitPoint = side == .middle ? .center : (side == .start) != (rtl && !latin) ? .leading : .trailing
        let lines = text.split(separator: "\n")
        for (i, line) in lines.enumerated() {
            // The mark sets an Urdu line from the right even when it begins with a number.
            let set = Text(verbatim: (nastaliq || khatt ? "\u{200F}" : "") + line).font(font).tracking(nastaliq || khatt ? 0 : size * -0.02).foregroundStyle(color)
            c.draw(set, at: CGPoint(x: x, y: y + (Double(i) - Double(lines.count - 1) / 2) * gap), anchor: anchor)
        }
    }

    func picture(_ c: GraphicsContext, _ image: UIImage, _ x: Double, _ y: Double, _ wide: Double, _ tall: Double? = nil, alpha: Double = 1, tint: Color? = nil) {
        guard alpha > 0.004 else { return }
        var c = c
        c.opacity *= min(alpha, 1)
        var drawn = c.resolve(Image(uiImage: image))
        if let tint { drawn.shading = .color(tint) }
        c.draw(drawn, in: CGRect(x: x, y: y, width: wide, height: tall ?? wide * image.size.height / image.size.width))
    }

    /// What [draw] draws, as one thing, at [alpha].
    func layer(_ c: GraphicsContext, _ alpha: Double, _ draw: (GraphicsContext) -> Void) {
        guard alpha > 0.004 else { return }
        if alpha >= 1 { return draw(c) }
        var c = c
        c.opacity *= alpha
        c.drawLayer { draw($0) }
    }

    /// From right to left, as Arabic is written: all of [box] once [t] is 1, its end [edge] of that width soft.
    func written(_ c: GraphicsContext, _ box: CGRect, _ t: Double, edge: Double, _ draw: (GraphicsContext) -> Void) {
        if t >= 1 { return draw(c) }
        let at = t * (1 + edge)
        c.drawLayer { layer in
            draw(layer)
            layer.blendMode = .destinationIn
            layer.fill(Path(box.insetBy(dx: -40, dy: -40)), with: .linearGradient(
                Gradient(colors: [.black, .clear]), startPoint: CGPoint(x: box.maxX - box.width * (at - edge), y: 0), endPoint: CGPoint(x: box.maxX - box.width * at, y: 0)))
        }
    }

    func disc(_ c: GraphicsContext, _ at: CGPoint, _ r: Double, _ stops: [(Double, Color)], alpha: Double = 1, flat: Double = 1) {
        guard alpha > 0.004 else { return }
        var c = c
        c.opacity *= min(alpha, 1)
        c.translateBy(x: at.x, y: at.y)
        c.scaleBy(x: 1, y: flat)
        c.fill(Path(circle: .zero, r), with: .radialGradient(Gradient(stops: stops.map { .init(color: $0.1, location: $0.0) }), center: .zero, startRadius: 0, endRadius: r))
    }

    func dot(_ c: GraphicsContext, _ at: CGPoint, _ r: Double, _ color: Color) { c.fill(Path(circle: at, r), with: .color(color)) }

    func sky(_ c: GraphicsContext, _ box: CGRect, _ stops: [(Double, Color)], from: Double? = nil, to: Double? = nil) {
        c.fill(Path(box), with: .linearGradient(
            Gradient(stops: stops.map { .init(color: $0.1, location: $0.0) }), startPoint: CGPoint(x: 0, y: from ?? box.minY), endPoint: CGPoint(x: 0, y: to ?? box.maxY)))
    }

    // MARK: - The scene

    /// The way the light and the sun go, from 0 at the left to 1 at the right.
    private func way(_ u: Double) -> CGPoint { CGPoint(x: mix(34, 359, u), y: 432 - 267 * sin(.pi * u)) }

    private func scene(_ c: GraphicsContext, _ t: Double, _ hour: Double, _ night: Double, _ dawn: Double, _ fold: Double, _ from: Double, _ to: Double, _ foot: Double) {
        let hours = FilmArt.hours
        let i = max(0, min(hours.count - 2, (hours.lastIndex { $0.at <= hour } ?? 0)))
        let a = hours[i], b = hours[i + 1], m = (hour - a.at) / (b.at - a.at)
        sky(c, CGRect(x: from - 60, y: 0, width: to - from + 120, height: foot),
            [(0, a.top.mix(b.top, m).color), (mix(0.42, 0.5, fold), a.high.mix(b.high, m).color), (mix(0.72, 1, fold), a.low.mix(b.low, m).color)],
            from: 134.8 * fold, to: mix(filmTall, 616.4, fold))
        if night > 0 {
            for star in FilmArt.stars {
                let x = mix(from, to, star.x), y = star.y
                // None where the name is, or the way past the film.
                if (128...266).contains(x) && y < 142 || (rtl ? x < 97 : x > 296) && (36...112).contains(y) { continue }
                let shown = (62...332).contains(x) && (205...425).contains(y) ? part(t, 3.5, 4.2) : 1
                let alpha = shown * night * part(t, 0.05 + star.phase * 0.7, 0.5 + star.phase * 0.7) * (0.35 + 0.65 * abs(sin(t * 1.1 + star.phase * 9)))
                if alpha > 0.01 { dot(c, CGPoint(x: x, y: y), star.r, .white.opacity(alpha)) }
            }
        }
        // The way of the light, drawn by it, and on to its other end while the name is written.
        let gone = part(t, FilmTime.dawn, FilmTime.dawn + 0.6)
        if gone < 1 {
            let reach = 0.5 * soft(part(t, 0.35, 1.55)) + 0.5 * both(part(t, 1.6, 2.7))
            var dots = Path()
            for n in 0..<Int(reach * 76) { dots.addPath(Path(circle: way(Double(n) / 75), 0.85)) }
            c.fill(dots, with: .color(.white.opacity(0.5 * (1 - gone))))
        }
        let clouds = 0.45 * (1 - night) * (1 - part(hour, 1, 1.02))
        for (x, y, w) in FilmArt.clouds { disc(c, CGPoint(x: x - t * 9, y: y), w * 1.25, [(0, .white), (0.45, .white.opacity(0.75)), (1, .white.opacity(0))], alpha: clouds, flat: 0.22) }
        let sun = FilmTime.sun(t)
        if t >= FilmTime.azan - 0.1 {
            disc(c, way(sun), 130, [(0, Color(hex: 0xFFFEF6)), (0.17, Color(hex: 0xFFF6D6)), (0.2, Color(hex: 0xFFE9B0, opacity: 0.55)), (0.5, Color(hex: 0xFFE0A0, opacity: 0.17)), (1, Color(hex: 0xFFE0A0, opacity: 0))],
                 alpha: part(sun, -0.09, 0) * (1 - part(sun, 1.02, 1.1)))
        }
        // The mosques, near and far, on their ground.
        let noon = soft(part(hour, 0.18, 0.36)) * (1 - soft(part(hour, 0.5, 0.68)))
        let ground = Ink(0x3A2F56).mix(Ink(0x0B1230), night).mix(Ink(0x1B5560), noon).mix(Ink(0x0D5F54), dawn)
        let there = part(t, 0.05, 0.8)
        if there > 0 {
            var c = c
            c.translateBy(x: 0, y: (1 - out(part(t, 0.1, 1.3))) * 70)
            let drift = sin(t * 0.3) * 6
            let far = Ink(0x101A3A).mix(Ink(0x7DB8A4), dawn).opacity(mix(0.3, 0.45, dawn) * there)
            func stand(_ x: Double, _ y: Double, _ k: Double, _ color: Color) {
                c.fill(FilmArt.mosque.applying(CGAffineTransform(translationX: x, y: y).scaledBy(x: k, y: k)), with: .color(color))
            }
            // More of them on a screen wider than the page.
            var past = 0.0
            repeat {
                stand(42 - 277 * past + drift, 608.3, 1.143, far)
                stand(361 + 277 * past + drift, 608.4, 1.19, far)
                past += 1
            } while 42 - 277 * past > from - 130
            stand(196.2 - drift * 0.3, 607.2, 1.5238, ground.opacity(there))
            c.fill(Path(CGRect(x: from - 60, y: 603, width: to - from + 120, height: foot - 603 + 80)), with: .color(ground.opacity(there)))
        }
        let ink = soft(part(t, FilmTime.dawn + 1.15, FilmTime.dawn + 2))
        if ink > 0, let mark = pictures?.mark {
            written(c, CGRect(x: 73, y: 164, width: 248, height: 254), ink, edge: 0.24) { picture($0, mark, 73.3, 165, FilmPictures.markWide) }
        }
    }

    /// Ramadan's lanterns: let down, swinging a little, and drawn up again at its end.
    private func lanterns(_ c: GraphicsContext, _ t: Double) {
        guard t > FilmTime.ramadan, t < FilmTime.dawn + 1 else { return }
        let since = t - FilmTime.ramadan
        for (n, (start, y, k)) in [(44.0, 128.0, 1.05), (90, 72, 0.72), (300, 136, 0.85)].enumerated() {
            let j = Double(n), x = at(start, filmWide)
            let down = part(t, FilmTime.ramadan + 0.15 + j * 0.13, FilmTime.ramadan + 1.35 + j * 0.13)
            guard down > 0 else { continue }
            let swing = sin(since * 2.1 + j * 1.7) * 3.4 * exp(-since * 0.55) * part(since, 0.2, 0.8)
            let lift = -230 * (1 - settle(down)) - 230 * both(part(t, FilmTime.dawn - 0.05 + j * 0.05, FilmTime.dawn + 0.55 + j * 0.05))
            var c = c
            c.translateBy(x: x, y: lift - 20)
            c.rotate(by: .degrees(swing))
            c.translateBy(x: 0, y: y + 20)
            c.scaleBy(x: k, y: k)
            lantern(c, rope: -y / k - 60)
        }
    }

    private func lantern(_ c: GraphicsContext, rope: Double) {
        func line(_ a: CGPoint, _ b: CGPoint, _ wide: Double, _ color: UInt32) {
            c.stroke(Path { $0.move(to: a); $0.addLine(to: b) }, with: .color(Color(hex: color)), style: StrokeStyle(lineWidth: wide, lineCap: .round))
        }
        func shape(_ points: [(Double, Double)], _ color: UInt32) {
            c.fill(Path { $0.addLines(points.map { CGPoint(x: $0.0, y: $0.1) }); $0.closeSubpath() }, with: .color(Color(hex: color)))
        }
        line(CGPoint(x: 0, y: rope), CGPoint(x: 0, y: -22), 1.2, 0xE3BE6A)
        disc(c, .zero, 40, [(0, Color(hex: 0xFFD98A, opacity: 0.42)), (1, Color(hex: 0xFFD98A, opacity: 0))])
        c.fill(Path { $0.move(to: CGPoint(x: -6, y: -17)); $0.addQuadCurve(to: CGPoint(x: 6, y: -17), control: CGPoint(x: 0, y: -27)) }, with: .color(Color(hex: 0xD2A650)))
        shape([(-10, -14), (-13, 8), (-8, 18), (8, 18), (13, 8), (10, -14)], 0xB7822C)
        shape([(-7, -11), (-9, 7), (-5, 14), (5, 14), (9, 7), (7, -11)], 0xFFE9AE)
        line(CGPoint(x: 0, y: -11), CGPoint(x: 0, y: 14), 1.5, 0xB7822C)
        line(CGPoint(x: -9, y: 2), CGPoint(x: 9, y: 2), 1.5, 0xB7822C)
        line(CGPoint(x: -10, y: -14), CGPoint(x: 10, y: -14), 2.6, 0xF1D48E)
        line(CGPoint(x: -8, y: 18), CGPoint(x: 8, y: 18), 2.6, 0xF1D48E)
    }

    /// The app's name: written from the right by the light, then small at the top, where it stays.
    private func name(_ c: GraphicsContext, _ t: Double, _ hour: Double, _ color: Color) {
        guard t >= 1.6, let pictures else { return }
        let ink = soft(part(t, 1.62, 2.55)), moved = both(part(t, 2.75, 3.6)), k = mix(1, 0.345, moved)
        let y = mix(232, 58, moved), wide = FilmPictures.nameWide, tall = wide * pictures.name.size.height / pictures.name.size.width
        disc(c, CGPoint(x: mid, y: y + 88 * k), 150 * mix(0.9, 0.35, moved), [(0, Color(hex: 0xFFF4D6)), (1, Color(hex: 0xFFF4D6, opacity: 0))], alpha: 0.55 * ink * (1 - moved), flat: 0.83)
        var c = c
        c.translateBy(x: mid - wide / 2 * k, y: y)
        c.scaleBy(x: k, y: k)
        let edge = FilmPictures.shade
        picture(c, pictures.nameShade, -edge, -edge + 4, wide + edge * 2, alpha: 0.4 * moved * (1 - part(hour, 1, 1.1)))
        written(c, CGRect(x: 0, y: 0, width: wide, height: tall), ink, edge: 0.25) { picture($0, pictures.name, 0, 0, wide, tall, tint: color) }
    }

    /// The light: up its way to the top, where it writes the name, then down, where it opens as a card.
    private func light(_ c: GraphicsContext, _ t: Double) {
        let opened = part(t, FilmTime.azan, FilmTime.azan + 0.25)
        guard opened < 1, t >= 0.3 else { return }
        let climb = soft(part(t, 0.35, 1.55)), fall = soft(part(t, 2.95, 3.55)), top = way(0.5)
        let at = fall > 0 ? CGPoint(x: mid, y: mix(top.y, Self.cardY, fall * fall)) : way(0.5 * climb)
        if climb < 1 {
            for j in (0..<16).reversed() {
                let n = Double(j), back = 1 - n / 16
                dot(c, way(max(0, 0.5 * climb - n * 0.006 * (1 - climb * 0.4))), 3.4 * back, Color(hex: 0xFFF3D0, opacity: 0.42 * back * part(t, 0.4, 0.7)))
            }
        } else if fall > 0 {
            for j in (0..<14).reversed() {
                let n = Double(j), w = max(0, fall - n * 0.02)
                dot(c, CGPoint(x: mid, y: mix(top.y, Self.cardY, w * w)), 3.2 * (1 - n / 14), Color(hex: 0xFFF3D0, opacity: 0.4 * (1 - n / 14)))
            }
        }
        let pulse = exp(-pow((t - 1.62) / 0.22, 2))
        let r = 46 * (1 + pulse * 1.7 + opened * 1.2) * (t > 1.6 && t < 3 ? mix(1, 0.8, part(t, 1.7, 2)) : 1)
        disc(c, at, r, [(0, .white), (0.12, Color(hex: 0xFFF8E0, opacity: 0.95)), (0.3, Color(hex: 0xFFE9B8, opacity: 0.35)), (1, Color(hex: 0xFFE9B8, opacity: 0))], alpha: part(t, 0.3, 0.5) * (1 - opened))
    }

    /// The app's own icon first and last, the others passing between, a glimpse of what can be chosen in Settings.
    private func icons(_ c: GraphicsContext, _ t: Double, _ open: Double) {
        guard t >= FilmTime.fold + 0.95, let icons = pictures?.icons else { return }
        // The Quran app has its one icon.
        let place = Brand.quran ? 0 : FilmTime.iconAt(t), up = both(part(open, 0, 0.8)), near = out(part(t, FilmTime.fold + 0.95, FilmTime.fold + 1.5))
        // The middle one last, over the others.
        for j in (-1...7).sorted(by: { abs(Double($0) - place) > abs(Double($1) - place) }) {
            let z = Double(j) - place, a = abs(z), middle = a < 0.5
            if a > 2.2 || Brand.quran && !middle || middle && t < FilmTime.fold + 1.05 { continue }
            let alpha = (1 - min(max(a - 1.2, 0), 1)) * (middle ? 1 : near * (1 - up))
            guard alpha > 0.004 else { continue }
            let side = mix(FilmPictures.icon, 96, soft(min(a, 1))) * (middle ? mix(1, 0.56, up) : 1)
            let x = mid + (z < 0 ? -1 : 1) * ((a < 1 ? a * 152 : 152 + (a - 1) * 112) + (middle ? 0 : (1 - near) * 60 + up * 150)), y = mix(330, 190, up)
            var c = c
            c.addFilter(.shadow(color: Color(hex: 0x0D3F39, opacity: 0.22 * near), radius: side * 0.09, y: side * 0.07))
            picture(c, icons[(j + 6) % 6], x - side / 2, y - side / 2, side, side, alpha: alpha)
        }
    }

    /// The words: what this part of the film is about, and what the card is just now.
    private func titles(_ c: GraphicsContext, _ t: Double, _ open: Double) {
        let last = t > FilmTime.fold + 0.6
        let alpha = part(t, 3.7, 4.3) * (1 - part(open, 0, 0.3))
        guard alpha > 0 else { return }
        let color = last ? Color(hex: 0x0D3F39) : .white
        let top = (last ? 500.0 : 662) + (1 - out(part(t, 3.7, 4.5))) * 24
        let shows = [3.7, FilmTime.ramadan + 0.2, FilmTime.fold + 0.95], goes = [FilmTime.ramadan + 0.05, FilmTime.dawn, 99]
        for (j, title) in words.titles.enumerated() {
            let here = j == 0 ? 1 : out(part(t, shows[j], shows[j] + 0.55)), gone = part(t, goes[j], goes[j] + 0.3)
            text(c, title, mid, top + 18 + (1 - here) * 16 - gone * 12, 26, color, urdu: 29, .bold, .middle, alpha: alpha * here * (1 - gone))
        }
        // One line slides up as the next comes from under it.
        let y = top + (rtl ? 60 : 56), edge = rtl ? 22.0 : 14
        var c = c
        c.clip(to: Path(CGRect(x: 0, y: y - edge, width: filmWide, height: edge * 2)))
        for (j, line) in words.lines.enumerated() {
            let start = j == 6 ? FilmTime.fold + 1.1 : j == 0 ? 3.95 : FilmTime.turns[j] + 0.1
            let here = both(part(t, start, start + 0.5))
            let gone = j < 5 ? both(part(t, FilmTime.turns[j + 1] + 0.1, FilmTime.turns[j + 1] + 0.6)) : j == 5 ? part(t, FilmTime.dawn, FilmTime.dawn + 0.3) : 0
            text(c, line, mid, y + (1 - here) * 26 - (j == 5 ? 0 : gone * 26), 16.5, color, urdu: 19, .regular, .middle, alpha: 0.88 * alpha * here * (1 - gone))
        }
    }
}

/// What the scene is made of.
enum FilmArt {
    struct Hour { let at: Double; let top, high, low: Ink }
    struct Star { let x, y, r, phase: Double }

    static let hours: [Hour] = [
        (0, 0x070D26, 0x18244F, 0x3F4680), (0.1, 0x1B2A5A, 0x7A6FA8, 0xE9A98C), (0.2, 0x4A83BE, 0xA9C6DF, 0xFFE0B4), (0.4, 0x2F80C4, 0x79B6E0, 0xCFE7F1),
        (0.6, 0x4C86BC, 0xE9BE8E, 0xF3A765), (0.7, 0x43397E, 0xB2506A, 0xEE9A62), (0.8, 0x1A1D50, 0x473A80, 0x85587F), (0.9, 0x0A1130, 0x1E2C63, 0x484F8A),
        (1.02, 0x070D26, 0x18244F, 0x3F4680), (1.1, 0x33406F, 0xA98FAE, 0xF0C3A4), (1.25, 0xFFFEF9, 0xFBF4E0, 0xCFE6D4), (9, 0xFFFEF9, 0xFBF4E0, 0xCFE6D4),
    ].map { Hour(at: $0.0, top: Ink($0.1), high: Ink($0.2), low: Ink($0.3)) }

    static let clouds: [(Double, Double, Double)] = [(60, 200, 70), (320, 150, 90), (210, 285, 110), (500, 220, 80), (690, 180, 90)]

    static let stars: [Star] = {
        var next = scatter(11)
        return (0..<120).map { _ in Star(x: next(), y: next() * 560, r: 0.4 + next(), phase: next()) }
    }()

    /// The month's own stars.
    static let specks: [Star] = {
        var next = scatter(97)
        return (0..<60).map { _ in Star(x: next() * 345, y: next() * 214, r: 0.3 + next() * 0.7, phase: 0.2 + next() * 0.6) }
    }()

    /// Numbers from 0 to 1 with no order to them, always the same ones.
    private static func scatter(_ seed: Int) -> () -> Double {
        var q = seed
        return { q = q * 16_807 % 2_147_483_647; return Double(q) / 2_147_483_647 }
    }

    /// The mosque as one shape, so that it can be seen through evenly, 184 across and standing on 0.
    static let mosque = Path { p in
        func box(_ x: Double, _ y: Double, _ w: Double, _ h: Double) { p.addRect(CGRect(x: x, y: y, width: w, height: h)) }
        func dome(_ x: Double, _ y: Double, _ r: Double) {
            p.move(to: CGPoint(x: x - r, y: y))
            p.addCurve(to: CGPoint(x: x, y: y - r * 1.62), control1: CGPoint(x: x - r * 1.18, y: y - r * 0.75), control2: CGPoint(x: x - r * 0.35, y: y - r * 1.05))
            p.addCurve(to: CGPoint(x: x + r, y: y), control1: CGPoint(x: x + r * 0.35, y: y - r * 1.05), control2: CGPoint(x: x + r * 1.18, y: y - r * 0.75))
            p.closeSubpath()
            box(x - 0.7, y - r * 1.95, 1.4, r * 0.4)
            let ball = r * 0.07 + 0.8
            p.addEllipse(in: CGRect(x: x - ball, y: y - r * 2 - ball, width: ball * 2, height: ball * 2))
        }
        func minaret(_ x: Double, _ h: Double, _ w: Double) {
            p.addLines([CGPoint(x: x - w, y: 0), CGPoint(x: x - w * 0.72, y: -h), CGPoint(x: x + w * 0.72, y: -h), CGPoint(x: x + w, y: 0)])
            p.closeSubpath()
            box(x - w * 1.5, -h * 0.98, w * 3, w * 0.7)
            box(x - w * 1.4, -h * 0.55, w * 2.8, w * 0.6)
            box(x - w * 0.55, -h - w * 2.6, w * 1.1, w * 2.6)
            dome(x, -h - w * 2.4, w * 0.95)
        }
        minaret(-92, 92, 5); minaret(92, 92, 5); minaret(-58, 66, 3.6); minaret(58, 66, 3.6)
        box(-80, -24, 160, 26)
        box(-34, -44, 68, 46)
        dome(0, -42, 30); dome(-44, -24, 14); dome(44, -24, 14)
    }
}
