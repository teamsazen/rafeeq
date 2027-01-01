import Foundation

/// The five prayers, as they are marked.
public enum MarkedPrayer: Int, CaseIterable, Sendable {
    case fajr, dhuhr, asr, maghrib, isha

    public var key: NotifKey { [.fajr, .dhuhr, .asr, .maghrib, .isha][rawValue] }

    /// The prayer whose time lets this one be marked: its own, but Asr can be joined to Dhuhr and
    /// Isha to Maghrib, as a traveller does.
    public var opens: MarkedPrayer {
        switch self {
        case .asr: .dhuhr
        case .isha: .maghrib
        default: self
        }
    }
}

/// Which of the five were prayed on each day, for as long as they have been marked.
public struct PrayerLog: Equatable, Sendable {
    public static let all = 0b11111

    /// By the day's number, a bit for each prayer. Days with none are not kept.
    private var marks: [Int: Int] = [:]
    /// Days on which no prayer was due, as in a woman's period: they neither add to the days in a
    /// row nor break them.
    private var rests: Set<Int> = []
    /// The day such a time began, while it lasts.
    public private(set) var restingSince: LocalDate?

    public init() {}

    /// Kept as "yyyy-MM-dd": bits, and the days of rest as they are written.
    public init(stored: [String: Int], rests: [String] = [], restingSince: String? = nil) {
        for (day, bits) in stored where bits & Self.all != 0 {
            if let day = LocalDate(written: day) { marks[day.epochDay] = bits & Self.all }
        }
        self.rests = Set(rests.compactMap { LocalDate(written: $0)?.epochDay })
        self.restingSince = restingSince.flatMap(LocalDate.init(written:))
    }
    public var storedRests: [String] { rests.sorted().map { LocalDate(epochDay: $0).description } }

    /// Whether [day] is one of rest; one that lasts still goes on to [today].
    public func rests(on day: LocalDate, today: LocalDate) -> Bool {
        if rests.contains(day.epochDay) { return true }
        guard let from = restingSince else { return false }
        return day >= from && day <= today
    }

    /// Begins the rest at [today], or ends it: prayers are due again from [today] on.
    public mutating func rest(_ on: Bool, today: LocalDate) {
        if on {
            if restingSince == nil { restingSince = today }
        } else if let from = restingSince {
            if from < today { rests.formUnion(from.epochDay..<today.epochDay) }
            restingSince = nil
        }
        rests.remove(today.epochDay)
    }

    /// Sets one day gone by.
    public mutating func setRest(_ on: Bool, on day: LocalDate) { if on { rests.insert(day.epochDay) } else { rests.remove(day.epochDay) } }

    public var stored: [String: Int] {
        Dictionary(uniqueKeysWithValues: marks.map { (LocalDate(epochDay: $0.key).description, $0.value) })
    }

    public func has(_ prayer: MarkedPrayer, on day: LocalDate) -> Bool { (marks[day.epochDay] ?? 0) & 1 << prayer.rawValue != 0 }
    public func count(on day: LocalDate) -> Int { (marks[day.epochDay] ?? 0).nonzeroBitCount }

    public mutating func set(_ prayer: MarkedPrayer, on day: LocalDate, _ prayed: Bool) {
        var bits = marks[day.epochDay] ?? 0
        if prayed { bits |= 1 << prayer.rawValue } else { bits &= ~(1 << prayer.rawValue) }
        marks[day.epochDay] = bits == 0 ? nil : bits
    }

    public var total: Int { marks.values.reduce(0) { $0 + $1.nonzeroBitCount } }
    /// Days with all five.
    public var full: Int { marks.values.count { $0 == Self.all } }
    /// The first day anything was marked on.
    public var first: LocalDate? { marks.keys.min().map { LocalDate(epochDay: $0) } }

    /// How many of the [days] up to [day] had [prayer].
    public func count(_ prayer: MarkedPrayer, days: Int, to day: LocalDate) -> Int {
        (0..<max(0, days)).count { has(prayer, on: day.minusDays($0)) }
    }
    /// How many of the [days] up to [day] had prayers due.
    public func due(days: Int, to day: LocalDate) -> Int {
        (0..<max(0, days)).count { count(on: day.minusDays($0)) > 0 || !rests(on: day.minusDays($0), today: day) }
    }

    /// Days in a row with all five, up to [day]; a [day] not finished yet does not break them, and
    /// days of rest are passed over.
    public func streak(to day: LocalDate) -> Int {
        guard let first else { return 0 }
        var at = day.epochDay, n = 0
        if marks[at] != Self.all { at -= 1 }
        while at >= first.epochDay {
            if marks[at] == Self.all { n += 1 } else if !rests(on: LocalDate(epochDay: at), today: day) { break }
            at -= 1
        }
        return n
    }

    public func longest(to day: LocalDate) -> Int {
        guard let first else { return 0 }
        var best = 0, run = 0
        for at in first.epochDay...max(first.epochDay, day.epochDay) {
            if marks[at] == Self.all { run += 1; best = max(best, run) } else if !rests(on: LocalDate(epochDay: at), today: day) { run = 0 }
        }
        return best
    }

    /// The day being prayed at [now]: it lasts until the next Fajr, as Isha can be prayed till then.
    public static func day(at now: LocalDateTime, fajr: LocalDateTime?) -> LocalDate {
        guard let fajr, now < fajr else { return now.date }
        return now.date.minusDays(1)
    }
}

extension LocalDate {
    /// From "yyyy-MM-dd".
    public init?(written: String) {
        let p = written.split(separator: "-").compactMap { Int($0) }
        guard p.count == 3, (1...12).contains(p[1]), (1...31).contains(p[2]) else { return nil }
        self.init(p[0], p[1], p[2])
    }
}
