import CoreGraphics

/// Draws the designs' grounds, with a place for the surah's name when it is [named]. No dot or star
/// comes near the ayah, where it could be read as a letter's.
struct ShareArt {
    let brush: ShareBrush
    let dark: Bool
    let named: Bool

    private var on: CGContext { brush.on }
    private var all: CGRect { brush.all }
    private var w: CGFloat { brush.size.width }
    private var h: CGFloat { brush.size.height }
    private var measures: ShareMeasures { ShareMeasures(w: w, h: h, named: named) }

    private func by(_ tall: CGFloat, _ square: CGFloat) -> CGFloat { measures.by(tall, square) }
    private func hex(_ rgb: Int, _ alpha: CGFloat = 1) -> CGColor { shareColor(rgb, alpha) }
    private func pick(_ day: Int, _ night: Int) -> CGColor { shareColor(dark ? night : day) }
    private func box(_ edge: CGFloat) -> CGRect { all.insetBy(dx: edge, dy: edge) }
    private func round(_ box: CGRect, _ r: CGFloat) -> CGPath { CGPath(roundedRect: box, cornerWidth: r, cornerHeight: r, transform: nil) }

    func draw(_ design: ShareDesign) {
        switch design {
        case .safha: safha()
        case .jali: jali()
        case .mehrab: mehrab()
        case .zellige: zellige()
        case .sona: sona()
        case .multani: multani()
        case .ajrak: ajrak()
        case .raat: raat()
        case .shamsa: shamsa()
        case .saada: saada()
        }
    }

    // MARK: Patterns

    /// The twelve-pointed star pattern, drawn as the old masters did (Hankin's way): over a floor of
    /// twelve, six and four sided tiles of [side], lines leave the middle of every side at [angle]
    /// and end where they meet.
    private func girih(_ side: CGFloat, _ angle: CGFloat, _ cx: CGFloat, _ cy: CGFloat) -> CGPath {
        let path = CGMutablePath()
        let lean = angle * .pi / 180, cosine = cos(lean), sine = sin(lean)
        let step = side / tan(.pi / 12) + side, rise = step * 3.0.squareRoot() / 2
        let room = all.insetBy(dx: -3 * side, dy: -3 * side)
        func tile(_ x: CGFloat, _ y: CGFloat, _ n: Int, _ turn: CGFloat) {
            guard room.contains(CGPoint(x: x, y: y)) else { return }
            let r = side / (2 * sin(.pi / CGFloat(n)))
            let corners = (0..<n).map { i -> CGPoint in
                let a = turn + (CGFloat(i) + 0.5) * 2 * .pi / CGFloat(n)
                return CGPoint(x: x + r * cos(a), y: y + r * sin(a))
            }
            let middles = (0..<n).map { i -> CGPoint in
                let a = corners[i], b = corners[(i + 1) % n]
                return CGPoint(x: (a.x + b.x) / 2, y: (a.y + b.y) / 2)
            }
            // A side's direction, and the one inwards from it, towards the tile's middle.
            func along(_ i: Int) -> CGVector {
                let a = corners[i], b = corners[(i + 1) % n]
                return CGVector(dx: (b.x - a.x) / side, dy: (b.y - a.y) / side)
            }
            func inwards(_ i: Int) -> CGVector {
                let m = middles[i], far = hypot(x - m.x, y - m.y)
                return CGVector(dx: (x - m.x) / far, dy: (y - m.y) / far)
            }
            for i in 0..<n {
                let j = (i + 1) % n
                let e = along(i), f = along(j), a = inwards(i), b = inwards(j)
                let ux = e.dx * cosine + a.dx * sine, uy = e.dy * cosine + a.dy * sine
                let vx = -f.dx * cosine + b.dx * sine, vy = -f.dy * cosine + b.dy * sine
                let m = middles[i], next = middles[j]
                let t = ((next.x - m.x) * vy - (next.y - m.y) * vx) / (ux * vy - uy * vx)
                if i == 0 { path.move(to: m) } else { path.addLine(to: m) }
                path.addLine(to: CGPoint(x: m.x + ux * t, y: m.y + uy * t))
            }
            path.closeSubpath()
        }
        let count = Int(((w + h) / step).rounded(.up)) + 1
        for j in -count...count {
            for i in -count...count {
                let x = cx + (CGFloat(i) + (j & 1 == 1 ? 0.5 : 0)) * step, y = cy + CGFloat(j) * rise
                tile(x, y, 12, 0)
                for k in 0...2 {
                    let a = CGFloat(k) * .pi / 3
                    tile(x + cos(a) * step / 2, y + sin(a) * step / 2, 4, a)
                }
                for k in 0...1 {
                    let a = .pi / 6 + CGFloat(k) * .pi / 3, far = step / 3.0.squareRoot()
                    tile(x + cos(a) * far, y + sin(a) * far, 6, .pi / 6)
                }
            }
        }
        return path
    }

    private var gold: ShareShade { .linear(all, 1, 1, [(0, hex(0xFBE3A6)), (0.4, hex(0xC8993F)), (0.65, hex(0xF2D48A)), (1, hex(0x8E641E))]) }

    // MARK: The designs

    /// A page of the mushaf, in the app's braid.
    private func safha() {
        brush.fill(pick(0xFFFBF1, 0x151A19))
        brush.grain(dark ? 0.16 : 0.2)
        Braid(edge: 21, band: 14).draw(on, size: brush.size, tone: dark ? .dark : .light)
    }

    /// The Tilawat screen's wall: light through a carved screen.
    private func jali() {
        brush.fill(CGPath(rect: all, transform: nil), dark
            ? .linear(all, 0.4, 1, [(0, hex(0x1E2A42)), (0.6, hex(0x111826)), (1, hex(0x0A0E15))])
            : .linear(all, 0.4, 1, [(0, hex(0xF6E2C2)), (0.55, hex(0xE6C598)), (1, hex(0xCFA56F))]))
        // Out of focus as it is, half the size is enough for it.
        let scale = min(brush.scale, 1.5)
        let light = ShareBrush.picture(brush.size, px: Int(w * scale)) { small in
            small.fill(pick(0xFFF7E0, 0x93ADDA))
            small.on.translateBy(x: -60, y: -90)
            small.on.concatenate(CGAffineTransform(a: 1, b: tan(19 * .pi / 180), c: 0, d: 1, tx: 0, ty: 0))
            small.on.concatenate(CGAffineTransform(a: 1, b: 0, c: tan(-13 * .pi / 180), d: 1, tx: 0, ty: 0))
            small.on.setBlendMode(.clear)
            small.line(sharePath { path in
                for r in -6...15 { for q in -3...11 { path.star(CGFloat(q) * 66, CGFloat(r) * 66, 33) } }
            }, hex(0), 8)
        }
        if let light, let soft = ShareBrush.blurred(light, 1.65 * scale) {
            brush.layer(dark ? 0.42 : 1) {
                brush.image(soft)
                brush.keep(.linear(all, 0.7, 1, [(0, hex(0)), (0.45, hex(0, 0.6)), (1, hex(0, 0.06))]))
                brush.keep(.oval(w / 2, h * 0.54, w * 0.6, h * 0.4, [(0, hex(0, 0.94)), (0.6, hex(0, 0.8)), (1, hex(0, 0))]), out: true)
            }
        }
        brush.grain(dark ? 0.35 : 0.75)
    }

    /// A mosque's niche, in gold strapwork.
    private func mehrab() {
        brush.fill(CGPath(rect: all, transform: nil), dark
            ? .linear(all, 0, 1, [(0, hex(0x0C2B29)), (1, hex(0x061413))])
            : .linear(all, 0, 1, [(0, hex(0x0F5E59)), (1, hex(0x073733))]))
        let leaf = ShareShade.linear(all, 1, 1, [(0, hex(0xF4DC9C)), (0.5, hex(shareGold)), (1, hex(0xA87A2A))])
        let lines = girih(by(19, 17), 62, w / 2, by(64, 40))
        brush.line(lines, leaf, 2.7, strength: 0.92)
        brush.line(lines, pick(0x0B4F4A, 0x0A2422), 1.1)
        let left: CGFloat = 30, right = w - left, foot = h - 30, c = w / 2
        let top = measures.archTop, shoulder = by(218, 122)
        func arch(_ e: CGFloat) -> CGPath {
            sharePath { path in
                path.move(to: CGPoint(x: left - e, y: foot + e))
                path.addLine(to: CGPoint(x: left - e, y: top + shoulder))
                path.addCurve(to: CGPoint(x: c, y: top - e * 1.5), control1: CGPoint(x: left - e, y: top + shoulder * 0.42),
                              control2: CGPoint(x: c - w * 0.17, y: top + shoulder * 0.36 - e))
                path.addCurve(to: CGPoint(x: right + e, y: top + shoulder), control1: CGPoint(x: c + w * 0.17, y: top + shoulder * 0.36 - e),
                              control2: CGPoint(x: right + e, y: top + shoulder * 0.42))
                path.addLine(to: CGPoint(x: right + e, y: foot + e))
                path.closeSubpath()
            }
        }
        brush.shadow(5, 12, hex(0x021A18, 0.5)) { brush.fill(arch(9), leaf) }
        brush.fill(arch(6.5), pick(0x0A4A45, 0x0A2422))
        brush.fill(arch(1.5), leaf)
        brush.fill(arch(0), pick(0xFFFAEC, 0x0E1513))
    }

    /// Cut tiles, as in Morocco, with the surah's name on a sign.
    private func zellige() {
        let across = measures.tiles(36), u = measures.zelligeEdge
        let down = Int((h / u).rounded()), v = h / CGFloat(down)
        let colors = [0x1B5E94, 0x0E7A6B, 0xC8892A, 0xB6472E].map { hex($0) }
        let cream = hex(0xF7EEDB), brass = hex(0xC8892A)
        func color(_ q: Int, _ r: Int) -> Int { (q + r) % 2 == 1 ? 0 : 1 + ((q >> 1) + (r >> 1)) % 3 }
        func each(_ draw: (Int, Int, CGFloat, CGFloat) -> Void) {
            for r in 0...down { for q in 0...across { draw(q, r, CGFloat(q) * u, CGFloat(r) * v) } }
        }
        brush.fill(hex(0xF4EAD6))
        each { q, r, x, y in brush.fill(sharePath { $0.star(x, y, u / 2) }, colors[color(q, r)]) }
        brush.line(sharePath { path in each { _, _, x, y in path.star(x, y, u * 0.33) } }, cream, 1.3)
        each { q, r, x, y in
            let k = color(q, r)
            brush.fill(sharePath { $0.star(x, y, u * 0.2) }, k > 0 ? cream : hex(0xE9A63A))
            brush.dot(x, y, 2.4, colors[k])
            brush.fill(sharePath { $0.star(x + u / 2, y + v / 2, u * 0.17, inner: 0.5, points: 4) }, hex(0x1B3F5E))
        }
        brush.shadow(3, 6, hex(0x0B2233, 0.45)) { brush.fill(round(box(u), 5), brass) }
        brush.fill(round(box(u + 2), 3.5), pick(0xFFFDF7, 0x10181E))
        brush.line(round(box(u + 6), 2), brass, 0.8)
        guard named else { return }
        let sign = CGRect(x: (w - by(220, 196)) / 2, y: measures.zelligeTop, width: by(220, 196), height: measures.zelligeSign)
        brush.shadow(3, 6, hex(0x0B2233, 0.45)) { brush.fill(cartouche(sign), colors[0]) }
        brush.line(cartouche(sign), hex(0xF0C667), 2)
        brush.line(cartouche(sign.insetBy(dx: 8, dy: 4.5)), hex(0xF0C667, 0.8), 0.8)
    }

    private func cartouche(_ box: CGRect) -> CGPath {
        let r = box.height / 2, k = box.height * 0.32
        let x = box.minX, y = box.minY, right = box.maxX, foot = box.maxY
        return sharePath { path in
            path.move(to: CGPoint(x: x + r, y: y))
            path.addLine(to: CGPoint(x: right - r, y: y))
            path.addCurve(to: CGPoint(x: right, y: y + r), control1: CGPoint(x: right - r + k * 0.4, y: y + k * 0.9), control2: CGPoint(x: right - k * 0.6, y: y + k * 0.5))
            path.addCurve(to: CGPoint(x: right - r, y: foot), control1: CGPoint(x: right - k * 0.6, y: foot - k * 0.5), control2: CGPoint(x: right - r + k * 0.4, y: foot - k * 0.9))
            path.addLine(to: CGPoint(x: x + r, y: foot))
            path.addCurve(to: CGPoint(x: x, y: y + r), control1: CGPoint(x: x + r - k * 0.4, y: foot - k * 0.9), control2: CGPoint(x: x + k * 0.6, y: foot - k * 0.5))
            path.addCurve(to: CGPoint(x: x + r, y: y), control1: CGPoint(x: x + k * 0.6, y: y + k * 0.5), control2: CGPoint(x: x + r - k * 0.4, y: y + k * 0.9))
            path.closeSubpath()
        }
    }

    /// Gold on black, clear behind the words.
    private func sona() {
        brush.fill(CGPath(rect: all, transform: nil), .oval(w / 2, h * 0.35, w * 0.8, h * 0.8, [(0, hex(0x2A2317)), (1, hex(0x0C0A07))]))
        let middle = h > w * 1.2 ? h * 0.2 : h * 0.24
        brush.layer {
            brush.line(girih(26, 46, w / 2, middle), gold, 0.6, strength: 0.55)
            let lines = girih(26, 62, w / 2, middle)
            brush.line(lines, gold, 2.6)
            brush.line(lines, hex(0x14110B), 1.1)
            let calm = [(0, hex(0, 0.95)), (0.62, hex(0, 0.86)), (1, hex(0, 0))] as [(CGFloat, CGColor)]
            brush.keep(.oval(w / 2, h * 0.52, w * 0.72, h * 0.56, calm), out: true)
            brush.keep(.oval(w / 2, by(130, 61), by(150, 120), by(72, 56), calm), out: true)
            let foot = CGRect(x: 0, y: h - 56, width: w, height: 56)
            brush.keep(.linear(foot, 0, 1, [(0, hex(0, 0)), (0.45, hex(0, 0.86)), (1, hex(0, 0.86))]), out: true, box: foot)
        }
    }

    /// Multan's blue and turquoise tiles.
    private func multani() {
        let blue = hex(0x143F94), turquoise = hex(0x26A9B8), white = hex(0xFFFFFF)
        let across = measures.tiles(60), u = w / CGFloat(across)
        let down = Int((h / u).rounded()), v = h / CGFloat(down)
        func disc(_ x: CGFloat, _ y: CGFloat, _ r: CGFloat, _ ring: CGFloat) {
            brush.dot(x, y, r, white)
            brush.ring(x, y, r, blue, ring)
        }
        func bud(_ x: CGFloat, _ y: CGFloat) {
            brush.fill(sharePath { $0.petals(x, y, 4, 3, 13, 4.2, turn: .pi / 4) }, turquoise)
            brush.fill(sharePath { $0.petals(x, y, 4, 3, 12, 3) }, blue)
            disc(x, y, 3.4, 1.1)
        }
        func flower(_ x: CGFloat, _ y: CGFloat) {
            for k in 0...3 {
                let a = CGFloat(k) * .pi / 2 + .pi / 4
                brush.line(sharePath {
                    $0.move(to: CGPoint(x: x + cos(a) * 10, y: y + sin(a) * 10))
                    $0.addLine(to: CGPoint(x: x + cos(a) * 31, y: y + sin(a) * 31))
                }, blue, 1.2)
                brush.fill(sharePath { path in
                    for q in [-1.0, 1.0] { path.petal(x + cos(a) * 17, y + sin(a) * 17, a + q * 0.95, 0, 11, 2.9) }
                }, turquoise)
            }
            brush.fill(sharePath { $0.petals(x, y, 8, 4, 14.5, 4) }, blue)
            brush.fill(sharePath { $0.petals(x, y, 8, 5, 10.5, 1.7) }, hex(0x6FA3E0))
            disc(x, y, 4.2, 1.2)
            brush.dot(x, y, 1.7, turquoise)
        }
        brush.fill(hex(0xF6FAFD))
        for r in 0...down {
            for q in 0...across {
                bud(CGFloat(q) * u, CGFloat(r) * v)
                if q < across, r < down { flower((CGFloat(q) + 0.5) * u, (CGFloat(r) + 0.5) * v) }
            }
        }
        brush.line(sharePath { path in
            for r in 0...down { path.move(to: CGPoint(x: 0, y: CGFloat(r) * v)); path.addLine(to: CGPoint(x: w, y: CGFloat(r) * v)) }
            for q in 0...across { path.move(to: CGPoint(x: CGFloat(q) * u, y: 0)); path.addLine(to: CGPoint(x: CGFloat(q) * u, y: h)) }
        }, hex(0xD4E1EE), 0.7)

        let m: CGFloat = 30, top = measures.multaniTop, crown = by(14, 8)
        let body = sharePath { path in
            path.move(to: CGPoint(x: m, y: h - m))
            path.addLine(to: CGPoint(x: m, y: top - 10))
            path.addCurve(to: CGPoint(x: m + 34, y: top - 46), control1: CGPoint(x: m, y: top - 34), control2: CGPoint(x: m + 30, y: top - 36))
            path.addCurve(to: CGPoint(x: m + 92, y: crown), control1: CGPoint(x: m + 40, y: crown), control2: CGPoint(x: m + 70, y: crown))
            path.addLine(to: CGPoint(x: w - m - 92, y: crown))
            path.addCurve(to: CGPoint(x: w - m - 34, y: top - 46), control1: CGPoint(x: w - m - 70, y: crown), control2: CGPoint(x: w - m - 40, y: crown))
            path.addCurve(to: CGPoint(x: w - m, y: top - 10), control1: CGPoint(x: w - m - 30, y: top - 36), control2: CGPoint(x: w - m, y: top - 34))
            path.addLine(to: CGPoint(x: w - m, y: h - m))
            path.closeSubpath()
        }
        brush.shadow(3, 8, hex(0x0B2455, 0.35)) { brush.fill(body, .linear(all, 0, 1, [(0, hex(0x1A50B0)), (1, hex(0x0E3078))])) }
        brush.fill(round(CGRect(x: m + 5, y: top, width: w - 2 * m - 10, height: h - m - 5 - top), 3), pick(0xFCFEFF, 0x0B1838))
        brush.line(round(CGRect(x: m + 9, y: top + 4, width: w - 2 * m - 18, height: h - m - 13 - top), 2), turquoise, 1)
    }

    /// Sindh's block print, red and indigo.
    private func ajrak() {
        let red = hex(0x8E1F1B), indigo = hex(0x16244E), cream = hex(0xF6EBDD), black = hex(0x1A0F10)
        let across = measures.tiles(51.4), u = w / CGFloat(across)
        let down = Int((h / u).rounded()), v = h / CGFloat(down)
        func rosette(_ x: CGFloat, _ y: CGFloat) {
            brush.dot(x, y, u * 0.47, indigo)
            brush.ring(x, y, u * 0.47, cream, 1.3)
            for k in 0..<20 {
                let a = CGFloat(k) * .pi / 10
                brush.dot(x + u * 0.4 * cos(a), y + u * 0.4 * sin(a), 1.15, cream)
            }
            let star = sharePath { $0.star(x, y, u * 0.33, inner: 0.72) }
            brush.fill(star, red)
            brush.line(star, cream, 1.1)
            brush.fill(sharePath { $0.petals(x, y, 8, 3, u * 0.235, 3.3) }, cream)
            brush.dot(x, y, 4, indigo)
            brush.ring(x, y, 4, cream, 1)
            brush.dot(x, y, 1.3, cream)
        }
        brush.fill(red)
        for r in 0...down {
            for q in 0...across {
                if r < down, q < across { rosette((CGFloat(q) + 0.5) * u, (CGFloat(r) + 0.5) * v) }
                let x = CGFloat(q) * u, y = CGFloat(r) * v
                let star = sharePath { $0.star(x, y, u * 0.24, inner: 0.42, points: 4) }
                brush.fill(star, black)
                brush.line(star, cream, 1)
                brush.dot(x, y, 2.6, cream)
            }
        }
        let m = measures.ajrakEdge
        for (out, color) in [(7, black), (5, cream), (3.5, red)] as [(CGFloat, CGColor)] { brush.fill(CGPath(rect: box(m - out), transform: nil), color) }
        let panel = CGPath(rect: box(m), transform: nil)
        brush.fill(panel, .linear(box(m), 0, 1, [(0, hex(0x1B2B5C)), (1, hex(0x101A3B))]))
        brush.line(panel, cream, 1)
        let room = w - 2 * m - 16, count = Int(room / 9)
        brush.fill(sharePath { path in
            for k in 0...count { for y in [m + 7, h - m - 7] { path.star(m + 8 + CGFloat(k) * room / CGFloat(count), y, 3.2, inner: 0.45, points: 4) } }
        }, hex(0xC9524A))
    }

    /// A moonlit night over a mosque.
    private func raat() {
        brush.fill(CGPath(rect: all, transform: nil), .linear(all, 0, 1, [(0, hex(0x0A1130)), (0.55, hex(0x1C2C5E)), (1, hex(0x4B5A8F))]))
        var seed = 11
        func next() -> CGFloat {
            seed = seed * 16807 % 2_147_483_647
            return CGFloat(seed) / 2_147_483_647
        }
        for _ in 0..<Int(by(260, 240)) {
            let y = pow(next(), 1.4) * h * 0.8, r = 0.35 + next() * 0.85, x = next() * w, light = next()
            // Only above the words.
            if y <= by(88, 22) { brush.dot(x, y, r, hex(0xFFFFFF, 0.25 + light * 0.6)) }
        }
        brush.fill(CGPath(ellipseIn: CGRect(x: w - 124, y: -18, width: 140, height: 140), transform: nil),
                   .oval(w - 54, 52, 70, 70, [(0, hex(0xFFF3CC, 0.55)), (0.4, hex(0xFFE9B0, 0.16)), (1, hex(0xFFE9B0, 0))]))
        let moon = CGPath(ellipseIn: CGRect(x: w - 73, y: 30.4, width: 44, height: 44), transform: nil)
        brush.fill(moon.subtracting(CGPath(ellipseIn: CGRect(x: w - 61.1, y: 30.7, width: 37, height: 37), transform: nil)), hex(0xFFF0C4))

        let ground = h - 46, c = w / 2
        func minaret(_ x: CGFloat, _ top: CGFloat) -> CGPath {
            sharePath { path in
                path.addLines(between: [(-5, h - top), (-5, 26), (-7.5, 26), (-7.5, 22), (-4, 22), (-4, 10)].map { CGPoint(x: x + $0.0, y: top + $0.1) })
                path.addCurve(to: CGPoint(x: x, y: top - 4), control1: CGPoint(x: x - 4, y: top + 5), control2: CGPoint(x: x, y: top + 4))
                path.addCurve(to: CGPoint(x: x + 4, y: top + 10), control1: CGPoint(x: x, y: top + 4), control2: CGPoint(x: x + 4, y: top + 5))
                for (dx, dy) in [(4, 22), (7.5, 22), (7.5, 26), (5, 26), (5, h - top)] as [(CGFloat, CGFloat)] { path.addLine(to: CGPoint(x: x + dx, y: top + dy)) }
                path.closeSubpath()
            }
        }
        func dome(_ x: CGFloat, _ y: CGFloat, _ r: CGFloat) -> CGPath {
            sharePath { path in
                path.move(to: CGPoint(x: x - r, y: h))
                path.addLine(to: CGPoint(x: x - r, y: y))
                path.addCurve(to: CGPoint(x: x, y: y - r * 1.55), control1: CGPoint(x: x - r * 1.22, y: y - r * 0.62), control2: CGPoint(x: x - r * 0.42, y: y - r * 1.02))
                path.addCurve(to: CGPoint(x: x + r, y: y), control1: CGPoint(x: x + r * 0.42, y: y - r * 1.02), control2: CGPoint(x: x + r * 1.22, y: y - r * 0.62))
                path.addLine(to: CGPoint(x: x + r, y: h))
                path.closeSubpath()
            }
        }
        brush.layer(0.75) {
            for shape in [dome(w * 0.14, ground + 8, 20), dome(w * 0.86, ground + 8, 20), minaret(w * 0.035, ground - 26), minaret(w * 0.965, ground - 26)] {
                brush.fill(shape, hex(0x26345F))
            }
        }
        let near = hex(0x0D1531)
        for shape in [dome(c, ground + 4, 28), dome(c - 46, ground + 8, 13), dome(c + 46, ground + 8, 13), minaret(c - 74, ground - 42), minaret(c + 74, ground - 42)] {
            brush.fill(shape, near)
        }
        brush.fill(CGPath(rect: CGRect(x: 0, y: ground + 10, width: w, height: h - ground - 10), transform: nil), near)
    }

    /// A lapis page with a gilded sun, the surah's name inside.
    private func shamsa() {
        let c = w / 2, y = measures.shamsaMiddle, r = measures.shamsaRadius
        brush.fill(CGPath(rect: all, transform: nil), .oval(c, y, w * 0.95, h * 0.95, [(0, hex(0x2347A8)), (1, hex(0x0C1A4A))]))
        brush.line(girih(11, 60, c, y), hex(0xA9C0FF, 0.12), 0.7)
        let pale = hex(sharePaleGold)
        for k in 0..<32 {
            let a = CGFloat(k) * .pi / 16, odd = k % 2 == 1
            // The rays towards the ayah are shorter, and end in no dot.
            let low = sin(a) > 0.3
            let far = r * (odd ? 2.05 : 1.62) * (!low ? 1 : odd ? 0.72 : 0.86)
            brush.line(sharePath {
                $0.move(to: CGPoint(x: c + r * 1.34 * cos(a), y: y + r * 1.34 * sin(a)))
                $0.addLine(to: CGPoint(x: c + far * cos(a), y: y + far * sin(a)))
            }, pale, 0.9)
            if !low { brush.dot(c + far * cos(a), y + far * sin(a), odd ? 1.7 : 1.1, pale) }
        }
        let leaf = ShareShade.linear(CGRect(x: c - r * 1.4, y: y - r * 1.4, width: r * 2.8, height: r * 2.8), 1, 1,
                                     [(0, hex(0xFBE3A6)), (0.5, hex(shareGold)), (1, hex(0x9A6E22))])
        func ring(_ petals: CGPath, _ color: Int, _ edge: CGFloat) {
            brush.fill(petals, hex(color))
            brush.line(petals, leaf, edge)
        }
        ring(sharePath { $0.petals(c, y, 32, r * 0.9, r * 1.32, 6.2) }, 0x0C1A4A, 1.2)
        ring(sharePath { $0.petals(c, y, 16, r * 0.8, r * 1.2, 9, turn: .pi / 16) }, 0x1B63B8, 1.2)
        ring(sharePath { $0.petals(c, y, 16, r * 0.8, r * 1.06, 5.5) }, 0xA8352C, 1)
        brush.fill(CGPath(ellipseIn: CGRect(x: c - r * 0.9, y: y - r * 0.9, width: r * 1.8, height: r * 1.8), transform: nil), leaf)
        brush.dot(c, y, r * 0.86, hex(0x0E1F5A))
        on.saveGState()
        on.setLineDash(phase: 0, lengths: [1.5, 3])
        brush.ring(c, y, r * 0.8, pale, 0.8)
        on.restoreGState()
    }

    /// White paper with the pattern pressed into it.
    private func saada() {
        brush.fill(pick(0xF6F3EC, 0x191C1D))
        let lines = girih(24, 58, w / 2, h * 0.02)
        brush.layer {
            func press(_ x: CGFloat, _ y: CGFloat, _ color: CGColor) {
                on.saveGState()
                on.translateBy(x: x, y: y)
                brush.line(lines, color, 3.4)
                on.restoreGState()
            }
            press(1.2, 1.4, dark ? hex(0, 0.75) : hex(0xCFC8B8, 0.75))
            press(-0.9, -1, pick(0xFFFFFF, 0x33393A))
            press(0, 0, pick(0xF3EFE6, 0x212526))
            brush.keep(.linear(all, 0, 1, [(0, hex(0)), (0.3, hex(0, 0.75)), (0.62, hex(0, 0.12)), (1, hex(0, 0.55))]))
        }
    }
}
