import RafeeqCore
import SwiftUI

/// A Ramadan as the film shows it: its first and last days, and the first five with their times,
/// worked out for Lahore as the app works out everyone's.
struct FilmRamadan {
    struct Day {
        let date: LocalDate
        let suhoor, iftar: LocalDateTime
    }

    let year: Int
    let first, last: LocalDate
    let days: [Day]

    static let city = "Lahore"
    private static let place = UserLocation(latitude: 31.5497, longitude: 74.3436, city: city)
    private static let zone = TimeZone(identifier: "Asia/Karachi") ?? .current

    private init?(_ year: Int) {
        guard let first = HijriDate.toGregorian(year, 9, 1), let length = HijriDate.daysInMonth(year, 9) else { return nil }
        self.year = year
        self.first = first
        last = first.plusDays(length - 1)
        days = (0..<5).map { n in
            let date = first.plusDays(n)
            let times = prayerTimes(Self.place, date, .karachi, .hanafi, .angleBased, zone: Self.zone)
            return Day(date: date, suhoor: LocalDateTime(epochMillis: times.fajr - 60_000, zone: Self.zone), iftar: LocalDateTime(epochMillis: times.maghrib, zone: Self.zone))
        }
    }

    /// The one that is coming (or on now), between the one before it and the one after.
    static func three(_ today: LocalDate) -> [FilmRamadan] {
        let now = HijriDate.of(today)
        let coming = min(max((now?.month ?? 1) > 9 ? (now?.year ?? 1448) + 1 : now?.year ?? 1448, 1357), 1499)
        return [coming - 1, coming, coming + 1].compactMap(FilmRamadan.init)
    }
}

/// The film's words, in the language of the app.
@MainActor
struct FilmWords {
    let rtl: Bool
    let titles, lines, months: [String]
    let prayer, now, azan, ayah, facing, turn, suhoorEnds, suhoor, iftar, day, suhoorMeaning, iftarMeaning: String
    let ramadans: [FilmRamadan]
    let dates: DateWords

    init(_ language: AppLanguage) {
        rtl = language.rtl
        titles = ["filmDayTitle", "filmRamadanTitle", "filmIconTitle"].map { tr($0) }
        lines = ["filmAzan", "filmQuran", "filmQibla", "filmMoon", "filmDuas", "filmYears", "filmIcons"].map { tr($0) }
        months = (7...9).map { hijriMonth($0) }
        prayer = tr(prayerNameKey(.fajr, today: LocalDate(2027, 2, 8)))
        now = tr("homeNow")
        azan = ReminderPlan.body(.fajr, language, city: FilmRamadan.city)
        ayah = tr("filmAyahMeaning")
        facing = tr("qiblaFacing")
        turn = tr("qiblaTurnRightShort")
        suhoorEnds = tr("filmSuhoorEnds")
        suhoor = tr("suhoor")
        iftar = tr("iftar")
        day = tr("filmDay")
        suhoorMeaning = tr("filmSuhoorMeaning")
        iftarMeaning = tr("filmIftarMeaning")
        ramadans = FilmRamadan.three(.today())
        dates = DateWords(language)
    }

    func time(_ time: LocalDateTime) -> String {
        let minutes = time.millisOfDay / 60_000, hour = minutes / 60 % 12
        return String(format: "%02d:%02d", hour == 0 ? 12 : hour, minutes % 60)
    }

    func half(_ time: LocalDateTime) -> String { time.millisOfDay < 43_200_000 ? "AM" : "PM" }
}

/// The film's pictures, made once for the size they are seen at, off the main thread.
struct FilmPictures: Sendable {
    /// The app's view of the Qibla (QiblaScene), by day or by night, in its layers.
    struct View: Sendable { let arcade, floor, beyond, kaaba, before: UIImage }

    /// The app's name, to be tinted, and the soft shade that keeps it clear of a bright sky.
    let name, nameShade: UIImage
    /// The icon's "القرآن الكريم".
    let mark: UIImage
    /// The icons with their corners rounded, in the order they pass; the app's own is first.
    let icons: [UIImage]
    let views: [View]

    static let nameWide = 230.0, shade = 26.0, markWide = 246.4, icon = 176.0, iconCorner = 0.235

    init(scale: Double) async {
        let box = Calligraphy.viewBox, k = Self.nameWide / box.width
        func word(_ edge: Double, _ draw: @escaping (CGContext) -> Void) -> UIImage {
            Self.draw(CGSize(width: Self.nameWide + edge * 2, height: box.height * k + edge * 2), scale) { c in
                draw(c)
                c.translateBy(x: edge - box.minX * k, y: edge - box.minY * k)
                c.scaleBy(x: k, y: k)
                c.addPath(Calligraphy.path)
                c.fillPath(using: .evenOdd)
            }
        }
        name = word(0) { $0.setFillColor(UIColor.white.cgColor) }.withRenderingMode(.alwaysTemplate)
        nameShade = word(Self.shade) { c in
            let ink = UIColor(red: 10 / 255, green: 20 / 255, blue: 50 / 255, alpha: 1).cgColor
            c.setFillColor(ink)
            c.setShadow(offset: .zero, blur: Self.shade * 0.8 * scale, color: ink)
        }
        let markBox = Calligraphy.quranMarkBox, m = Self.markWide / markBox.width
        mark = Self.draw(CGSize(width: Self.markWide, height: markBox.height * m), scale) { c in
            c.scaleBy(x: m, y: m)
            c.setFillColor(UIColor(red: 10 / 255, green: 79 / 255, blue: 72 / 255, alpha: 1).cgColor)
            c.addPath(Calligraphy.quranMark)
            c.fillPath(using: .evenOdd)
        }
        let pictures = Brand.quran ? Array(repeating: "QuranLogo", count: 6) : ["IconLight", "IconMoon", "IconMedium", "IconClassic", "IconDark", "IconCalligraphy"]
        icons = pictures.map { picture in
            let side = CGRect(x: 0, y: 0, width: Self.icon, height: Self.icon)
            return Self.draw(side.size, scale) { _ in
                UIBezierPath(roundedRect: side, cornerRadius: Self.icon * Self.iconCorner).addClip()
                UIImage(named: picture)?.draw(in: side)
            }
        }
        var views: [View] = []
        for night in [false, true] {
            func read(_ name: String) async -> UIImage {
                let picture = UIImage(named: "Qibla\(name)\(night ? "Night" : "Day")") ?? UIImage()
                return await picture.byPreparingForDisplay() ?? picture
            }
            views.append(View(arcade: await read("Arcade"), floor: await read("Floor"), beyond: await read("Beyond"), kaaba: await read("Kaaba"), before: await read("Before")))
        }
        self.views = views
    }

    private static func draw(_ size: CGSize, _ scale: Double, _ draw: (CGContext) -> Void) -> UIImage {
        let format = UIGraphicsImageRendererFormat()
        format.scale = scale
        return UIGraphicsImageRenderer(size: size, format: format).image { draw($0.cgContext) }
    }
}
