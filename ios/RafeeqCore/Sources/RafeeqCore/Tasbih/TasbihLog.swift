/// Everything ever counted: for good by phrase, by day for a year and more, and the rounds
/// finished. A reset of the beads takes nothing from it; taking a bead back does.
public struct TasbihLog: Equatable, Sendable {
    /// Days kept one by one; the totals are kept for good.
    public static let keep = 400

    /// Counts by phrase ("free" when none).
    public private(set) var totals: [String: Int]
    /// Counts by "yyyy-MM-dd".
    public private(set) var days: [String: Int]
    public private(set) var rounds: Int

    public init(totals: [String: Int] = [:], days: [String: Int] = [:], rounds: Int = 0) {
        self.totals = totals
        self.days = days
        self.rounds = rounds
    }

    public var total: Int { totals.values.reduce(0, +) }
    public var best: Int { days.values.max() ?? 0 }

    public mutating func add(_ id: String, day: String, round: Bool) {
        totals[id, default: 0] += 1
        days[day, default: 0] += 1
        if round { rounds += 1 }
        while days.count > Self.keep, let oldest = days.keys.min() { days[oldest] = nil }
    }

    public mutating func takeBack(_ id: String, day: String, round: Bool) {
        totals[id] = Self.less(totals[id])
        days[day] = Self.less(days[day])
        if round { rounds = max(0, rounds - 1) }
    }

    private static func less(_ count: Int?) -> Int? {
        guard let count, count > 1 else { return nil }
        return count - 1
    }
}
