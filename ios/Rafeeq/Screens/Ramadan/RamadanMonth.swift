import RafeeqCore

/// The Ramadan of a Hijri [year], its days moved by the person's Hijri correction.
@MainActor
struct RamadanMonth: Equatable {
    /// A day of it: when suhoor ends (a little before Fajr) and iftar is (at Maghrib), once there is a location.
    struct Day: Identifiable, Equatable {
        let id: Int
        let date: LocalDate
        let suhoor, iftar: LocalDateTime?

        /// The day after an odd night of the last ten, as the night comes before its day.
        var afterOddNight: Bool { id > 20 && id % 2 == 1 }
        /// The fast's length in minutes.
        var length: Int? { suhoor.flatMap { from in iftar.map { ($0.epochMillis() - from.epochMillis()) / 60_000 } } }
    }

    static let month = 9
    /// As far as the Hijri calendar's own tables go.
    static let years = 1356...1500

    let year: Int
    let first, last: LocalDate

    init?(_ year: Int) {
        guard let start = HijriDate.toGregorian(year, Self.month, 1), let length = HijriDate.daysInMonth(year, Self.month) else { return nil }
        self.year = year
        first = start.minusDays(RafeeqCore.Settings.shared.hijriCorrection.days)
        last = first.plusDays(length - 1)
    }

    func contains(_ date: LocalDate) -> Bool { (first.epochDay...last.epochDay).contains(date.epochDay) }

    /// Its days, with the times worked out as everywhere in the app.
    func days() -> [Day] {
        let settings = RafeeqCore.Settings.shared
        return (0...(last.epochDay - first.epochDay)).map { n in
            let date = first.plusDays(n)
            let times = settings.location.map { prayerTimes($0, date, settings.calcMethod, settings.asrMethod, settings.highLatitude) }
            return Day(id: n + 1, date: date, suhoor: times.map { LocalDateTime(epochMillis: $0.fajr).plusMinutes(-suhoorBeforeFajr) }, iftar: times.map { LocalDateTime(epochMillis: $0.maghrib) })
        }
    }

    /// The year of the Ramadan that is on, or the next one to come.
    static func coming(_ today: LocalDate) -> Int {
        guard let now = RafeeqCore.Settings.shared.hijriCorrection.hijri(today) else { return 1448 }
        return min(max(now.month > month ? now.year + 1 : now.year, years.lowerBound), years.upperBound)
    }
}

/// What is said at suhoor and iftar.
enum RamadanDuas {
    /// The intention, in the scholars' words: it is not from a hadith.
    static let suhoor = "وَبِصَوْمِ غَدٍ نَوَيْتُ مِنْ شَهْرِ رَمَضَانَ"
    /// Abu Dawud 2357.
    static let iftar = "ذَهَبَ الظَّمَأُ وَابْتَلَّتِ الْعُرُوقُ\nوَثَبَتَ الْأَجْرُ إِنْ شَاءَ اللَّهُ"
    /// Abu Dawud 2358, without the words later added to it.
    static let iftarOther = "اَللّٰهُمَّ لَكَ صُمْتُ\nوَعَلٰى رِزْقِكَ أَفْطَرْتُ"
}
