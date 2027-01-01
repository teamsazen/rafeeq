/// A phrase counted on the beads; its raw value is the name its counts are kept under.
public enum TasbihPhrase: String, CaseIterable, Sendable {
    case subhanallah, alhamdulillah, allahuakbar, lahawla, kalima

    public var arabic: String {
        switch self {
        case .subhanallah: "سُبْحَانَ اللّٰهِ"
        case .alhamdulillah: "اَلْحَمْدُ لِلّٰهِ"
        case .allahuakbar: "اَللّٰهُ أَكْبَرُ"
        case .lahawla: "لَا حَوْلَ وَلَا قُوَّةَ إِلَّا بِاللّٰهِ"
        case .kalima: "لَا إِلٰهَ إِلَّا اللّٰهُ مُحَمَّدٌ رَّسُولُ اللّٰهِ"
        }
    }
}

/// What a tasbih is read for: free counting, Tasbih Fatimah's three phrases, or one phrase.
public enum TasbihDhikr: String, CaseIterable, Sendable {
    case fatimah, subhanallah, alhamdulillah, allahuakbar, lahawla, kalima, free

    /// A round of one phrase, unless the person sets another, and the beads between free counting's marks.
    public static let usual = 33
    public static let most = 9999

    /// Whether the person sets how many make a round.
    public var hasGoal: Bool { self != .free && self != .fatimah }

    /// The phrases of a round in order, each with how many times; free counting has none.
    public func sets(goal: Int) -> [(phrase: TasbihPhrase, count: Int)] {
        switch self {
        case .free: []
        case .fatimah: [(.subhanallah, 33), (.alhamdulillah, 33), (.allahuakbar, 34)]
        default: TasbihPhrase(rawValue: rawValue).map { [($0, goal)] } ?? []
        }
    }
}

/// What a count ended: nothing, one phrase of several, or the whole round.
public enum TasbihSignal: Sendable { case tick, set, round }

/// Where [total] counts of a dhikr stand.
public struct TasbihPlace: Equatable, Sendable {
    /// The phrase being read, among the round's.
    public let set: Int
    /// The count within it; a finished phrase stays at its last until the next count.
    public let count: Int
    /// How many it takes, or nil when counting freely.
    public let goal: Int?
    /// The round, from 1.
    public let round: Int
    public let signal: TasbihSignal

    public init(_ dhikr: TasbihDhikr, goal: Int, total: Int) {
        let sets = dhikr.sets(goal: goal)
        guard !sets.isEmpty else {
            self.init(set: 0, count: total, goal: nil, round: 1, signal: total > 0 && total % TasbihDhikr.usual == 0 ? .round : .tick)
            return
        }
        let whole = sets.reduce(0) { $0 + $1.count }
        var left = total == 0 ? 0 : (total - 1) % whole + 1
        var at = 0
        while left > sets[at].count {
            left -= sets[at].count
            at += 1
        }
        let ended = left == sets[at].count
        self.init(set: at, count: left, goal: sets[at].count, round: total == 0 ? 1 : (total - 1) / whole + 1,
                  signal: !ended ? .tick : at == sets.count - 1 ? .round : .set)
    }

    private init(set: Int, count: Int, goal: Int?, round: Int, signal: TasbihSignal) {
        self.set = set
        self.count = count
        self.goal = goal
        self.round = round
        self.signal = signal
    }
}
