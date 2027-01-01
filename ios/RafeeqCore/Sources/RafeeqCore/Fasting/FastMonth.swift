import Foundation

/// A Hijri month as its fasts are shown, its days moved by the person's Hijri correction.
public struct FastMonth: Hashable, Sendable {
    public let year, month: Int
    public let first, last: LocalDate

    public init?(_ year: Int, _ month: Int, _ correction: HijriCorrection) {
        guard (1...12).contains(month), let start = HijriDate.toGregorian(year, month, 1), let length = HijriDate.daysInMonth(year, month) else { return nil }
        self.year = year
        self.month = month
        first = start.minusDays(correction.days)
        last = first.plusDays(length - 1)
    }

    /// The month [day] is in.
    public static func of(_ day: LocalDate, _ correction: HijriCorrection) -> FastMonth? {
        correction.hijri(day).flatMap { FastMonth($0.year, $0.month, correction) }
    }

    public var isRamadan: Bool { month == 9 }
    public var length: Int { last.epochDay - first.epochDay + 1 }
    public func contains(_ day: LocalDate) -> Bool { (first.epochDay...last.epochDay).contains(day.epochDay) }

    /// The months there are to see on [today], the latest first: the Ramadan that is on or coming,
    /// every month back to the Ramadan before it, and [ramadans] before that.
    public static func all(_ today: LocalDate, _ correction: HijriCorrection, ramadans: Int = 12) -> [FastMonth] {
        guard let now = correction.hijri(today) else { return [] }
        let coming = now.month > 9 ? now.year + 1 : now.year
        var its = [FastMonth(coming, 9, correction)]
        for back in 1...11 {
            let at = coming * 12 + 8 - back
            if at <= now.year * 12 + now.month - 1 { its.append(FastMonth(at / 12, at % 12 + 1, correction)) }
        }
        its += (1...max(1, ramadans)).map { FastMonth(coming - $0, 9, correction) }
        return its.compactMap { $0 }
    }
}
