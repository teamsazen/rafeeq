import RafeeqCore
import SwiftUI

/*
 * The film's one card, and the bead that sits on it: the azan's notification, an ayah, the Qibla, the
 * month with its moon, a day of Ramadan and Ramadan's calendar, each turning into the next.
 */
extension FilmPen {
    /// Where the card first opens.
    static let cardY = 332.0
    private static let wide = 345.0
    private static let turn = 0.95

    /// Its middle, height and corners, at each.
    private static let shapes: [(y: Double, tall: Double, corner: Double)] = [(332, 72, 24), (330, 140, 26), (330, 262, 30), (330, 214, 30), (336, 300, 30), (338, 330, 30)]
    private static let beads: [(x: Double, y: Double, side: Double)] = [(59, 332, 42), (196.5, 260, 50), (196.5, 461, 76), (284, 330, 132), (318, 224, 56), (309, 228, 66)]
    private static let grounds: [Color] = [.white.opacity(0.96), Color(hex: 0xFFFBF1), Color(hex: 0xDDE4EC), Color(hex: 0x1B2852), Color(hex: 0x2C2560), .white]

    private static let ayahText = "فَاِنَّ مَعَ الْعُسْرِ يُسْرًا"

    func card(_ c: GraphicsContext, _ t: Double) {
        guard t >= FilmTime.azan, t <= FilmTime.dawn + 0.55 else { return }
        let turns = FilmTime.turns, k = turns.lastIndex { $0 <= t } ?? 0
        let p = k > 0 ? settle(part(t, turns[k], turns[k] + Self.turn)) : 1
        let before = Self.shapes[max(k - 1, 0)], now = Self.shapes[k]
        let open = settle(part(t, FilmTime.azan, FilmTime.azan + 0.85))
        var wide = Self.wide, tall = mix(before.tall, now.tall, p), corner = mix(before.corner, now.corner, p)
        if t < 4.4 {
            wide = mix(42, Self.wide, open)
            tall = mix(42, 72, min(open * 1.4, 1.05))
            corner = mix(21, 24, open)
        }
        let shut = both(part(t, FilmTime.dawn, FilmTime.dawn + 0.55)), y = mix(before.y, now.y, p) + shut * 46
        let box = CGRect(x: mid - wide / 2, y: y - tall / 2, width: wide, height: tall), edge = Path(roundedRect: box, cornerRadius: corner, style: .continuous)

        var s = c
        s.translateBy(x: mid, y: y)
        s.scaleBy(x: 1 - 0.1 * shut, y: 1 - 0.1 * shut)
        s.translateBy(x: -mid, y: -y)
        layer(s, part(t, FilmTime.azan, FilmTime.azan + 0.1) * (1 - shut)) { s in
            var shaded = s
            shaded.addFilter(.shadow(color: Color(hex: 0x08102C, opacity: 0.3), radius: 18, y: 14))
            shaded.fill(edge, with: .color(Self.grounds[k]))
            var inside = s
            inside.clip(to: edge)
            inside.translateBy(x: mid - Self.wide / 2, y: box.minY)
            // What was on it goes only once what comes covers it.
            if k == 0 { azan(inside, t) }
            if k > 0, t < turns[k] + 0.62 { face(inside, k - 1, t, tall) }
            if k > 0 { layer(inside, soft(part(t, turns[k] + 0.12, turns[k] + 0.55))) { face($0, k, t, tall) } }
        }
        // The light that goes out from it as the Qibla is found.
        let ring = part(t, FilmTime.qibla + 1.95, FilmTime.qibla + 2.85)
        if ring > 0, ring < 1 {
            c.stroke(Path(roundedRect: box.insetBy(dx: -ring * 14, dy: -ring * 14), cornerRadius: corner + ring * 14, style: .continuous), with: .color(Color(hex: 0xFFE9B4, opacity: 0.75 * (1 - ring))), lineWidth: 3)
        }
        bead(c, t, k, p, both(part(t, turns[k], turns[k] + Self.turn * 0.85)), open, shut)
    }

    private func face(_ c: GraphicsContext, _ k: Int, _ t: Double, _ tall: Double) {
        switch k {
        case 0: azan(c, t)
        case 1: ayah(c, t)
        case 2: qibla(c, t)
        case 3: month(c, t, tall)
        case 4: ramadan(c, t)
        default: years(c, t)
        }
    }

    /// The notification that comes with the azan.
    private func azan(_ c: GraphicsContext, _ t: Double) {
        let here = part(t, 3.8, 4.2), gone = part(t, FilmTime.ayah - 0.02, FilmTime.ayah + 0.28)
        let alpha = soft(here) * (1 - gone), y = (1 - out(here)) * 18 - gone * 14, ink = Color(hex: 0x111111)
        text(c, words.prayer, at(70, Self.wide), y + 24.5, 15.5, ink, urdu: 18, .semibold, alpha: alpha)
        text(c, words.now, at(Self.wide - 16, Self.wide), y + 24.5, 13, Color(hex: 0x6B7280), urdu: 15, .regular, .end, alpha: alpha)
        text(c, words.azan, at(70, Self.wide), y + 46, 15.5, ink, urdu: 17, alpha: alpha)
    }

    /// An ayah, unrolled from the right, and what it means.
    private func ayah(_ c: GraphicsContext, _ t: Double) {
        c.fill(Path(CGRect(x: 0, y: 0, width: Self.wide, height: 400)), with: .color(Self.grounds[1]))
        let shown = soft(part(t, FilmTime.ayah + 0.32, FilmTime.ayah + 1.35)), gone = part(t, FilmTime.qibla, FilmTime.qibla + 0.25)
        written(c, CGRect(x: 20, y: 14, width: Self.wide - 40, height: 94), shown, edge: 0.2) {
            text($0, Self.ayahText, Self.wide / 2, 61, 36, Color(hex: 0x0A4A45), .regular, .middle, alpha: 1 - gone, khatt: true)
        }
        let here = part(t, FilmTime.ayah + 1.15, FilmTime.ayah + 1.65)
        text(c, words.ayah, Self.wide / 2, 112 + (1 - out(here)) * 9, 15.5, Color(hex: 0x5B4A2A), urdu: 19, .regular, .middle, alpha: soft(here) * (1 - part(t, FilmTime.qibla, FilmTime.qibla + 0.2)))
    }

    /// The app's view of the Qibla as the phone turns to it, and the evening coming on once it is found.
    private func qibla(_ c: GraphicsContext, _ t: Double) {
        let off = FilmTime.qiblaOff(t), dusk = soft(part(t, FilmTime.qibla + 2.9, FilmTime.qibla + 4.1))
        if dusk < 1 { view(c, pictures?.views[0], [0x9DBBE2, 0xE3C9BE, 0xF9D3A0], off) }
        layer(c, dusk) { view($0, pictures?.views[1], [0x000B32, 0x04113C, 0x0A1A4C], off) }
        let light = 0.34 * hump(part(t, FilmTime.qibla + 1.9, FilmTime.qibla + 3.2)), glow = Color(hex: 0xFFECBE)
        if light > 0.01 {
            c.fill(Path(CGRect(x: 0, y: 0, width: Self.wide, height: 270)), with: .radialGradient(
                Gradient(stops: [.init(color: glow.opacity(0), location: 0.34), .init(color: glow.opacity(light), location: 0.6), .init(color: glow.opacity(0), location: 1)]),
                center: CGPoint(x: Self.wide / 2, y: 110), startRadius: 0, endRadius: 230))
        }
        let facing = part(t, FilmTime.qibla + 1.9, FilmTime.qibla + 2.3), alpha = soft(part(t, FilmTime.qibla + 0.5, FilmTime.qibla + 0.9))
        let pill = mix(128, rtl ? 206 : 190, settle(facing))
        c.fill(Path(roundedRect: CGRect(x: (Self.wide - pill) / 2, y: 14, width: pill, height: 34), cornerRadius: 17), with: .color(Ink(0xFFFFFF).mix(Ink(0x0F7370), facing).opacity(0.95 * alpha)))
        text(c, "\(Int(abs(off)))° · \(words.turn)", Self.wide / 2, 31, 15, Color(hex: 0x17233F), urdu: 17, .semibold, .middle, alpha: alpha * (1 - part(facing, 0, 0.4)))
        text(c, words.facing, Self.wide / 2, 31, 15, .white, urdu: 17, .semibold, .middle, alpha: alpha * part(facing, 0.45, 1))
    }

    /// The Qibla's own view (QiblaScene), at this card's measures.
    private func view(_ c: GraphicsContext, _ all: FilmPictures.View?, _ colors: [UInt32], _ off: Double) {
        let wide = Self.wide, tall = 272.0, k = 0.86, eye = tall * 0.845 - 82 * k, foot = eye + 23 * k, degree = wide / 112, far = degree * 0.88 * 180
        sky(c, CGRect(x: 0, y: 0, width: wide, height: tall), zip([0, 0.45, 0.68], colors).map { ($0, Color(hex: $1)) }, to: 262)
        guard let all else { return }
        for i in -1...1 {
            let x = (wide - far) / 2 + Double(i) * far + off * degree * 0.88
            var s = c
            // Its two ends don't meet: every second one is turned round.
            if i != 0 { s.translateBy(x: 2 * x + far, y: 0); s.scaleBy(x: -1, y: 1) }
            picture(s, all.arcade, x - 0.5, foot - far / 3 * 0.92, far + 1, far / 3)
        }
        for i in -1...1 { picture(c, all.floor, (wide - degree * 120) / 2 + Double(i) * degree * 120 + off * degree, foot - 4, degree * 120 + 1, tall - foot + 14) }
        let near = 1 - min(abs(off) / 60, 1), close = k * (0.86 + 0.14 * soft(near))
        var s = c
        s.translateBy(x: wide / 2 + off * degree, y: eye)
        s.scaleBy(x: close, y: close)
        picture(s, all.beyond, -400, 10, 800, 60)
        disc(s, CGPoint(x: 0, y: 74), 100, [(0, .black.opacity(0.42)), (0.7, .black.opacity(0.3)), (1, .black.opacity(0))], flat: 0.16)
        picture(s, all.kaaba, -97, 82 - 194 * 0.732, 194, 194 * 0.732)
        picture(s, all.before, -400, 35, 800, 160)
    }

    /// The days from 1 Rajab to 1 Ramadan, going by as on a wheel beside their moon.
    private func month(_ c: GraphicsContext, _ t: Double, _ tall: Double) {
        sky(c, CGRect(x: 0, y: 0, width: Self.wide, height: tall), [(0, Color(hex: 0x0C1330)), (0.7, Color(hex: 0x25346A)), (1, Color(hex: 0x4C5490))])
        for star in FilmArt.specks { dot(c, CGPoint(x: star.x, y: star.y), star.r, .white.opacity(star.phase)) }
        let gone = part(t, FilmTime.ramadan, FilmTime.ramadan + 0.25), now = FilmTime.daysGone(t)
        for day in max(0, Int(now - 2.4))...Int(now + 2.4) {
            let z = Double(day) - now, a = abs(z), y = tall / 2 + z * 46
            text(c, "\(day % 30 + 1) \(words.months[min(day / 30, 2)])", at(24, Self.wide), y, 31, .white, urdu: 33, .bold,
                 alpha: max(0, 1 - a * 0.42) * part(min(y, tall - y), 4, tall * 0.34) * (1 - gone), scale: mix(1, 0.66, min(a, 1)))
        }
    }

    /// The first day of Ramadan from suhoor to iftar, with what is said at each.
    private func ramadan(_ c: GraphicsContext, _ t: Double) {
        let day = both(part(t, FilmTime.ramadan + 2, FilmTime.ramadan + 3.2)), box = CGRect(x: 0, y: 0, width: Self.wide, height: 340)
        sky(c, box, [(0, Color(hex: 0x16224C)), (0.6, Color(hex: 0x3E4A8A)), (1, Color(hex: 0x7E6AA0))], to: 300)
        layer(c, soft(part(day, 0.35, 1))) { sky($0, box, [(0, Color(hex: 0x231650)), (0.6, Color(hex: 0x5E3580)), (1, Color(hex: 0xA85A7A))], to: 300) }
        let alpha = 1 - part(t, FilmTime.years - 0.12, FilmTime.years + 0.16)
        guard alpha > 0, words.ramadans.count == 3 else { return }
        let coming = words.ramadans[1], first = coming.days[0], start = at(22, Self.wide), end = at(Self.wide - 22, Self.wide)
        text(c, "1 \(words.months[2]) \(coming.year)", start, 32, 23, .white, urdu: 25, .bold, alpha: alpha)
        text(c, words.dates.weekday(first.date), start, 58, 15, .white, urdu: 16, alpha: 0.82 * alpha)
        clock(c, words.suhoorEnds, first.suhoor, start, .start, alpha * mix(1, 0.6, part(day, 0.1, 0.5)))
        clock(c, words.iftar, first.iftar, end, .end, alpha * mix(0.6, 1, part(day, 0.6, 1)))
        // The sun between them.
        func arc(_ u: Double) -> CGPoint { CGPoint(x: at(mix(136, 209, u), Self.wide), y: (1 - u) * (1 - u) * 138 + 2 * (1 - u) * u * 88 + u * u * 138) }
        for i in 0...16 { dot(c, arc(Double(i) / 16), 0.8, .white.opacity(0.5 * alpha)) }
        disc(c, arc(day), 18, [(0, Color(hex: 0xFFE7AE, opacity: 0.6)), (1, Color(hex: 0xFFE7AE, opacity: 0))], alpha: alpha)
        dot(c, arc(day), 7, Color(hex: 0xFFEFC4, opacity: alpha))
        c.fill(Path(CGRect(x: 22, y: 164, width: Self.wide - 44, height: 1)), with: .color(.white.opacity(0.2 * alpha)))

        let cream = Color(hex: 0xFFF3D6)
        let one = out(part(t, FilmTime.ramadan + 0.65, FilmTime.ramadan + 1.2)), over = part(t, FilmTime.ramadan + 2.05, FilmTime.ramadan + 2.35)
        let a = alpha * one * (1 - over), y = (1 - one) * 12 - over * 10
        text(c, RamadanDuas.suhoor, Self.wide / 2, 214 + y, 24.5, cream, .regular, .middle, alpha: a, khatt: true)
        text(c, words.suhoorMeaning, Self.wide / 2, (rtl ? 256 : 263) + y, 14, .white, urdu: 17, .regular, .middle, alpha: 0.9 * a)
        let two = out(part(t, FilmTime.ramadan + 3.05, FilmTime.ramadan + 3.6)), b = alpha * two, low = (1 - two) * 12
        text(c, RamadanDuas.iftar, Self.wide / 2, 211 + low, 23, cream, .regular, .middle, alpha: b, khatt: true, gap: 41)
        text(c, words.iftarMeaning, Self.wide / 2, (rtl ? 268 : 272) + low, 14, .white, urdu: 16, .regular, .middle, alpha: 0.9 * b)
    }

    private func clock(_ c: GraphicsContext, _ name: String, _ time: LocalDateTime, _ x: Double, _ side: Side, _ alpha: Double) {
        text(c, name, x, 101.5, 14, .white, urdu: 17, .medium, side, alpha: alpha)
        // A time is read from the left in Urdu too: its AM or PM stays after it.
        let set = Text(verbatim: words.time(time)).font(.system(size: 26, weight: .bold).monospacedDigit()).tracking(-0.7)
            + Text(verbatim: " \(words.half(time))").font(.system(size: 12.5, weight: .bold))
        var c = c
        c.opacity *= alpha
        c.draw(set.foregroundStyle(.white), at: CGPoint(x: x, y: 128), anchor: (side == .start) != rtl ? .leading : .trailing)
    }

    /// Ramadan's calendar: the coming one, a look at the next, and back.
    private func years(_ c: GraphicsContext, _ t: Double) {
        let wide = Self.wide, quiet = Color(hex: 0x7B8388), ink = Color(hex: 0x111111)
        c.fill(Path(CGRect(x: 0, y: 0, width: wide, height: 360)), with: .color(.white))
        sky(c, CGRect(x: 0, y: 0, width: wide, height: 112), [(0, Color(hex: 0x0C1330)), (1, Color(hex: 0x2B3A74))])
        // The three years, the one shown picked out.
        let place = FilmTime.yearAt(t), chips = rtl ? at(20, wide) - 210 : 20
        func chip(_ i: Double) -> Double { chips + (rtl ? 2 - i : i) * 70 }
        c.fill(Path(roundedRect: CGRect(x: chips, y: 69, width: 210, height: 32), cornerRadius: 16), with: .color(.white.opacity(0.14)))
        c.fill(Path(roundedRect: CGRect(x: chip(place), y: 69, width: 70, height: 32), cornerRadius: 16), with: .color(.white))
        for (x, name) in [(28.0, words.day), (224, words.suhoor), (302, words.iftar)] { text(c, name, at(x, wide), 126, 12.5, quiet, urdu: 15, .medium, .middle) }
        for (i, ramadan) in words.ramadans.enumerated() {
            let n = Double(i), z = n - place
            text(c, "\(ramadan.year)", chip(n) + 35, 85, 14.5, Ink(0xDDE3F2).mix(Ink(0x17233F), 1 - abs(z) * 1.6).color, .semibold, .middle, latin: true)
            let alpha = soft(min(max(1 - abs(z) * 1.9, 0), 1)), shift = z * 70 * (rtl ? -1 : 1)
            guard alpha > 0 else { continue }
            text(c, "\(words.months[2]) \(ramadan.year)", at(20, wide) + shift, 27, 22, .white, urdu: 24, .bold, alpha: alpha)
            text(c, words.dates.span(ramadan.first, ramadan.last), at(20, wide) + shift, 51, 14, .white, urdu: 15, alpha: 0.82 * alpha)
            for (j, day) in ramadan.days.enumerated() {
                let m = Double(j) * 0.06, here = i == 1 ? out(part(t, FilmTime.years + 0.35 + m, FilmTime.years + 0.9 + m)) : 1
                let y = 138 + Double(j) * 37 + (1 - here) * 16, a = alpha * here
                if j == 0 { c.fill(Path(roundedRect: CGRect(x: 10 + shift, y: y, width: wide - 20, height: 35), cornerRadius: 12), with: .color(Color(hex: 0xE4F1EE, opacity: a))) }
                text(c, "\(j + 1)", at(28, wide) + shift, y + 17.5, 15, Color(hex: 0x0F7370), .bold, .middle, alpha: a, latin: true)
                text(c, words.dates.short(day.date), at(54, wide) + shift, y + 17.5, 15, Color(hex: 0x3C4347), urdu: 16, alpha: a)
                text(c, words.time(day.suhoor), at(224, wide) + shift, y + 17.5, 15, ink, .medium, .middle, alpha: a, latin: true)
                text(c, words.time(day.iftar), at(302, wide) + shift, y + 17.5, 15, ink, .medium, .middle, alpha: a, latin: true)
            }
        }
    }

    // MARK: - The bead

    /// What goes all the way through: the app's icon on the notification, the ayah's number, the compass, and the moon.
    private func bead(_ c: GraphicsContext, _ t: Double, _ k: Int, _ p: Double, _ turned: Double, _ open: Double, _ shut: Double) {
        let before = Self.beads[max(k - 1, 0)], now = Self.beads[k]
        var x = mix(before.x, now.x, p), y = mix(before.y, now.y, p) - shut * 150, side = mix(before.side, now.side, p)
        if k == 1 { y -= hump(turned) * 16 }
        if k == 2 { y += hump(turned) * 22 }
        if k == 3 {
            x = mix(mid, now.x, out(turned)) + hump(turned) * 52
            y = mix(before.y, now.y, soft(turned))
            side = mix(before.side, now.side, turned * turned * turned)
        }
        if t < 4.4 {
            x = mix(mid, now.x, open)
            side = mix(20, now.side, min(open * 1.5, 1.08))
        }
        if rtl { x = filmWide - x }
        let alpha = part(t, FilmTime.azan, FilmTime.azan + 0.12) * (1 - shut), at = CGPoint(x: x, y: y)
        guard alpha > 0 else { return }
        if k == 1 || k == 2 { disc(c, CGPoint(x: x, y: y + 4), side * 0.64, [(0.5, Color(hex: 0x08102C, opacity: 0.3)), (1, Color(hex: 0x08102C, opacity: 0))], alpha: alpha) }
        if k >= 3 {
            // Its light, as much as the moon is full, and none behind its dark side.
            let days = FilmTime.daysGone(t).truncatingRemainder(dividingBy: 30), full = k > 3 ? 0.05 : 0.05 + 0.42 * pow(hump(days / 29.5), 2), glow = Color(hex: 0xFFF0C8)
            disc(c, at, side * 0.72, [(0.6, glow.opacity(0)), (0.69, glow.opacity(full)), (1, glow.opacity(0))], alpha: alpha)
        }
        let face = min(k, 3), change = (1...3).contains(k) ? part(t, FilmTime.turns[k] + 0.1, FilmTime.turns[k] + 0.5) : 1, swing = k == 1 ? 135.0 : k == 2 ? 90 : 0
        var s = c
        s.translateBy(x: x, y: y)
        if face > 0, change < 1 {
            var old = s
            old.rotate(by: .degrees(turned * swing))
            layer(old, alpha * (1 - soft(part(change, 0.35, 1)))) { bead($0, face - 1, t, side) }
        }
        if k < 4 { s.rotate(by: .degrees((turned - 1) * swing)) }
        let grown = mix(0.8, 1, soft(change))
        s.scaleBy(x: grown, y: grown)
        layer(s, alpha * soft(change)) { bead($0, face, t, side) }
    }

    private func bead(_ c: GraphicsContext, _ which: Int, _ t: Double, _ side: Double) {
        let box = CGRect(x: -side / 2, y: -side / 2, width: side, height: side)
        if which == 3 {
            let days = FilmTime.daysGone(t), age = days > 30 ? FilmTime.moonAge(days - 30) : FilmTime.moonAge(days)
            if let moon = MoonPicture.at(age.truncatingRemainder(dividingBy: 1), small: days > 0 && days < 60) { c.draw(moon, in: box) }
            return
        }
        if which == 0 {
            if let icon = pictures?.icons.first { picture(c, icon, box.minX, box.minY, side, side) }
            return
        }
        let teal = Color(hex: 0x0F5E59), cream = Color(hex: 0xFFF3D6)
        var c = c
        c.scaleBy(x: side / 100, y: side / 100)
        if which == 1 {
            for turn in 0...1 {
                var s = c
                s.rotate(by: .degrees(Double(turn) * 45))
                let square = Path(roundedRect: CGRect(x: -33, y: -33, width: 66, height: 66), cornerRadius: 5)
                s.fill(square, with: .color(teal))
                s.stroke(square, with: .color(Color(hex: 0xD2A650)), lineWidth: 2.5)
            }
            dot(c, .zero, 33, teal)
            text(c, "5", 0, 0, 34, cream, .semibold, .middle, latin: true)
        } else {
            dot(c, .zero, 49, .white)
            dot(c, .zero, 45, teal)
            for i in 0..<36 {
                let a = Double(i) * .pi / 18, main = i % 9 == 0, inner = main ? 33.0 : 37
                c.stroke(Path { $0.move(to: CGPoint(x: sin(a) * 41, y: -cos(a) * 41)); $0.addLine(to: CGPoint(x: sin(a) * inner, y: -cos(a) * inner)) }, with: .color(cream.opacity(main ? 1 : 0.55)), lineWidth: 1.6)
            }
            c.rotate(by: .degrees(FilmTime.qiblaOff(t)))
            c.fill(Path { $0.addLines([CGPoint(x: 0, y: -29), CGPoint(x: 10, y: 7), CGPoint(x: 0, y: 1), CGPoint(x: -10, y: 7)]); $0.closeSubpath() }, with: .color(cream))
        }
    }
}
