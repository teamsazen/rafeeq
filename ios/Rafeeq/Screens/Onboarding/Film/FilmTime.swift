import SwiftUI

/*
 * The onboarding's film: when things happen in it, in seconds, and how they move. One light goes the
 * day's way, writes the app's name, and opens as a card that turns from one thing the app does into
 * the next, on into Ramadan; then the whole scene, at dawn, closes into the app's icon. Everything in
 * it is worked out from the time alone, its haptics too. The same as the Android app's FilmTime.kt.
 */
enum FilmTime {
    static let azan = 3.5, ayah = 6.1, qibla = 9.0, month = 13.4, ramadan = 17.9, years = 23.0, dawn = 27.1
    /// The scene begins to close into the icon.
    static let fold = dawn + 2.1
    /// The other icons begin to pass.
    static let pass = fold + 1.15
    /// Get Started appears.
    static let ready = pass + 2.75
    /// All of it seen: it waits here.
    static let hold = ready + 0.8

    /// When the card turns into the next thing.
    static let turns = [azan, ayah, qibla, month, ramadan, years]

    /// The moments shown, each as a still picture, to whoever has asked for less motion.
    static let stills = [5.4, 8.6, 11.9, ramadan - 0.15, ramadan + 1.8, ramadan + 4.4, years + 1.4, hold]

    /// How far the day has gone: 0 the night before it, .2 sunrise, .7 sunset, 1 the night, 1.25 the next dawn in the icon's colours.
    static let day = FilmLine([(0, 0), (3.4, 0), (4.9, 0.13), (6.1, 0.22), (7.4, 0.34), (9, 0.5), (10.2, 0.6), (11.8, 0.69), (13.1, 0.79), (14.2, 0.9), (15.4, 1), (dawn, 1), (dawn + 0.7, 1.1), (dawn + 1.5, 1.25)])

    /// The sun's place on its way, 0 to 1.
    static let sun = FilmLine([(3.4, -0.09), (4.7, 0.03), (6.1, 0.2), (7.4, 0.42), (8.9, 0.56), (10.2, 0.8), (12.2, 0.96), (13.5, 1.12)])

    /// The moon's age on a day of the month, counted from 0.
    static let moonAge = FilmLine([(0, 0.085), (13.2, 0.5), (27.6, 0.93), (30, 1.088)])

    /// The days gone by on the wheel, from 1 Rajab (0) to 1 Ramadan (60): slow at both ends.
    static func daysGone(_ t: Double) -> Double {
        let m = part(t, month + 0.7, ramadan - 0.3)
        return 60 * mix(soft(m), both(m), 0.35)
    }

    /// How far off the Qibla the phone still is, in degrees: it turns slower and slower, a little too far, and back.
    static func qiblaOff(_ t: Double) -> Double {
        let turn = part(t, qibla + 0.45, qibla + 2.75)
        return turn >= 1 ? 0 : 44 * pow(1 - turn, 3.2) * cos(turn * 2.4)
    }

    /// Which icon is in the middle as they pass: 0 is the app's own, and so is 6.
    static func iconAt(_ t: Double) -> Double {
        let p = part(t, pass, ready)
        return 6 * mix(both(p), soft(p), 0.55)
    }

    /// Which year's Ramadan is shown, of three.
    static func yearAt(_ t: Double) -> Double { 1 + settle(part(t, years + 1.6, years + 2.3)) - settle(part(t, years + 2.95, years + 3.65)) }

    enum Touch { case tick, soft, tap, firm, writing }

    struct Cue {
        let at: Double
        let touch: Touch
        var strength = 1.0
    }

    /// What is felt, and when.
    static let cues: [Cue] = {
        // The light at its height, and the name as it is written.
        var all = [
            Cue(at: 1.6, touch: .soft, strength: 0.7), Cue(at: 1.68, touch: .writing),
            Cue(at: azan + 0.06, touch: .tap, strength: 0.8), Cue(at: azan + 0.24, touch: .tick, strength: 0.7),
            Cue(at: ayah + 0.12, touch: .soft), Cue(at: qibla + 0.12, touch: .soft),
        ]
        // Every tenth degree on the way to the Qibla, then the Qibla itself.
        all += crossings(qibla + 0.45, qibla + 1.6, apart: 0.08) { -qiblaOff($0) / 10 }.map { Cue(at: $0, touch: .tick, strength: 0.6) }
        all += [Cue(at: qibla + 1.95, touch: .firm), Cue(at: month + 0.12, touch: .soft)]
        // The dates as they go by, never closer than a hand can tell apart.
        all += crossings(month + 0.7, ramadan - 0.3, apart: 0.055) { daysGone($0) }.map { Cue(at: $0, touch: .tick, strength: 0.45) }
        all.append(Cue(at: ramadan - 0.28, touch: .tap))
        all += (0...2).map { Cue(at: ramadan + 0.5 + Double($0) * 0.13, touch: .tick, strength: 0.7) }
        all += [
            // Iftar.
            Cue(at: ramadan + 3.05, touch: .tap),
            Cue(at: years + 0.12, touch: .soft), Cue(at: years + 1.72, touch: .tick), Cue(at: years + 3.07, touch: .tick),
            Cue(at: dawn + 1.2, touch: .writing, strength: 0.8), Cue(at: fold + 0.98, touch: .firm),
        ]
        if !Brand.quran { all += crossings(pass, ready, apart: 0.08) { iconAt($0) + 0.5 }.map { Cue(at: $0, touch: .tick) } }
        all.append(Cue(at: ready + 0.1, touch: .soft))
        return all.sorted { $0.at < $1.at }
    }()

    /// When [value] passes a whole number, leaving out any sooner than [apart] after the last.
    private static func crossings(_ from: Double, _ to: Double, apart: Double, value: (Double) -> Double) -> [Double] {
        var found: [Double] = []
        var last = value(from).rounded(.down)
        for t in stride(from: from, to: to, by: 1.0 / 240) {
            let now = value(t).rounded(.down)
            if now > last, t - (found.last ?? -1) >= apart { found.append(t) }
            last = max(last, now)
        }
        return found
    }
}

/// A smooth line through (time, value) points, never past any of them.
struct FilmLine: Sendable {
    private let points: [(Double, Double)]
    private let slope: [Double]

    init(_ points: [(Double, Double)]) {
        self.points = points
        slope = points.indices.map { i in
            guard i > 0, i < points.count - 1 else { return 0 }
            let a = (points[i].1 - points[i - 1].1) / (points[i].0 - points[i - 1].0)
            let b = (points[i + 1].1 - points[i].1) / (points[i + 1].0 - points[i].0)
            return a * b <= 0 ? 0 : 2 * a * b / (a + b)
        }
    }

    func callAsFunction(_ t: Double) -> Double {
        if t <= points[0].0 { return points[0].1 }
        for i in 0..<points.count - 1 where t <= points[i + 1].0 {
            let h = points[i + 1].0 - points[i].0
            let s = (t - points[i].0) / h, s2 = s * s, s3 = s2 * s
            return (2 * s3 - 3 * s2 + 1) * points[i].1 + (s3 - 2 * s2 + s) * h * slope[i] + (3 * s2 - 2 * s3) * points[i + 1].1 + (s3 - s2) * h * slope[i + 1]
        }
        return points[points.count - 1].1
    }
}

func mix(_ a: Double, _ b: Double, _ t: Double) -> Double { a + (b - a) * t }

/// A colour of the film's, blended as the Android app's are.
struct Ink {
    var r, g, b: Double
    init(_ hex: UInt32) { r = Double(hex >> 16 & 255) / 255; g = Double(hex >> 8 & 255) / 255; b = Double(hex & 255) / 255 }
    var color: Color { Color(.sRGB, red: r, green: g, blue: b) }
    func opacity(_ a: Double) -> Color { Color(.sRGB, red: r, green: g, blue: b, opacity: min(max(a, 0), 1)) }
    func mix(_ o: Ink, _ t: Double) -> Ink {
        let k = min(max(t, 0), 1)
        var made = self
        made.r += (o.r - r) * k; made.g += (o.g - g) * k; made.b += (o.b - b) * k
        return made
    }
}

/// How far [t] is from [a] to [b], 0 to 1.
func part(_ t: Double, _ a: Double, _ b: Double) -> Double { min(max((t - a) / (b - a), 0), 1) }
func soft(_ x: Double) -> Double { x * x * (3 - 2 * x) }
func out(_ x: Double) -> Double { 1 - pow(1 - x, 3) }
func both(_ x: Double) -> Double { x < 0.5 ? 4 * x * x * x : 1 - pow(-2 * x + 2, 3) / 2 }

/// Settles past its place by a hair and comes back.
func settle(_ x: Double) -> Double { x <= 0 ? 0 : x >= 1 ? 1 : 1 - exp(-6.2 * x) * cos(5.2 * x) * (1 - x) }

/// Up and down again.
func hump(_ x: Double) -> Double { sin(.pi * min(max(x, 0), 1)) }
