import Foundation

/// What a day's fast was. Kept by its number: never renumber them.
public enum Fast: Int, CaseIterable, Sendable {
    /// A fast of Ramadan, kept.
    case ramadan = 1
    /// A day of Ramadan not fasted, to be made up.
    case missed = 2
    /// Of one's own will, outside Ramadan.
    case voluntary = 3
    /// In place of a day of Ramadan.
    case madeUp = 4
}

/// The fasts of every day they were marked on, and those still to be made up.
public struct FastLog: Equatable, Sendable {
    /// By the day's number.
    private var days: [Int: Fast] = [:]
    /// Fasts owed from before the app, added by hand.
    public private(set) var owed: Int

    public init(stored: [String: Int] = [:], owed: Int = 0) {
        self.owed = max(0, owed)
        for (day, kind) in stored { if let day = LocalDate(written: day), let kind = Fast(rawValue: kind) { days[day.epochDay] = kind } }
    }

    public var stored: [String: Int] { Dictionary(uniqueKeysWithValues: days.map { (LocalDate(epochDay: $0.key).description, $0.value.rawValue) }) }

    public subscript(day: LocalDate) -> Fast? {
        get { days[day.epochDay] }
        set { days[day.epochDay] = newValue }
    }

    public func count(_ kind: Fast) -> Int { days.values.count { $0 == kind } }
    /// Days of [kind] from [first] to [last].
    public func count(_ kind: Fast, from first: LocalDate, to last: LocalDate) -> Int {
        days.count { $0.value == kind && $0.key >= first.epochDay && $0.key <= last.epochDay }
    }
    /// Days fasted from [first] to [last], whatever the fast was.
    public func fasted(from first: LocalDate, to last: LocalDate) -> Int {
        days.count { $0.value != .missed && $0.key >= first.epochDay && $0.key <= last.epochDay }
    }
    /// Every fast kept.
    public var kept: Int { days.values.count { $0 != .missed } }
    public var toMakeUp: Int { max(0, count(.missed) + owed - count(.madeUp)) }

    /// Moves what is to be made up by [by]; it never goes under none.
    public mutating func owe(_ by: Int) {
        let to = max(0, toMakeUp + by)
        owed = max(0, to - count(.missed) + count(.madeUp))
    }

    /// The days kept outside Ramadan, for telling which of them were sunnah.
    public var others: [LocalDate] { days.filter { $0.value == .voluntary || $0.value == .madeUp }.keys.sorted().map { LocalDate(epochDay: $0) } }
}
