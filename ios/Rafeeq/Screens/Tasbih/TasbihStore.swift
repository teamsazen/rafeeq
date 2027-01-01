import Foundation
import Observation
import RafeeqCore

/// The tasbih: the dhikr being read, how far each has come, how it looks and everything ever
/// counted. Kept on the device, under the same keys as the Android app's.
@MainActor @Observable
final class TasbihStore {
    static let shared = TasbihStore()

    private(set) var dhikr: TasbihDhikr
    private(set) var counts: [String: Int]
    private(set) var goals: [String: Int]
    private(set) var log: TasbihLog
    private(set) var stone: BeadStone
    /// The cord hangs down the page, or across it.
    private(set) var vertical: Bool
    private(set) var haptics: Bool

    @ObservationIgnored private let store = UserDefaults.standard

    private init() {
        let store = UserDefaults.standard
        dhikr = store.string(forKey: "tasbih.dhikr").flatMap(TasbihDhikr.init) ?? .fatimah
        counts = store.dictionary(forKey: "tasbih.counts") as? [String: Int] ?? [:]
        goals = store.dictionary(forKey: "tasbih.goals") as? [String: Int] ?? [:]
        log = TasbihLog(totals: store.dictionary(forKey: "tasbih.totals") as? [String: Int] ?? [:],
                        days: store.dictionary(forKey: "tasbih.days") as? [String: Int] ?? [:], rounds: store.integer(forKey: "tasbih.rounds"))
        stone = store.string(forKey: "tasbih.stone").flatMap(BeadStone.init) ?? .amber
        vertical = store.bool(forKey: "tasbih.vertical")
        haptics = store.object(forKey: "tasbih.haptics") as? Bool ?? Haptics.on
    }

    var total: Int { counts[dhikr.rawValue] ?? 0 }
    var goal: Int { goal(of: dhikr) }
    func goal(of dhikr: TasbihDhikr) -> Int { goals[dhikr.rawValue] ?? TasbihDhikr.usual }
    var place: TasbihPlace { TasbihPlace(dhikr, goal: goal, total: total) }

    func count() -> TasbihSignal {
        let next = TasbihPlace(dhikr, goal: goal, total: total + 1)
        set(total + 1)
        log.add(credit(next), day: Self.key(.now), round: next.signal == .round && dhikr != .free)
        saveLog()
        return next.signal
    }

    func takeBack() -> Bool {
        guard total > 0 else { return false }
        let last = place
        set(total - 1)
        log.takeBack(credit(last), day: Self.key(.now), round: last.signal == .round && dhikr != .free)
        saveLog()
        return true
    }

    /// Moves the beads only: what was counted stays counted.
    func set(_ total: Int) {
        counts[dhikr.rawValue] = total
        store.set(counts, forKey: "tasbih.counts")
    }

    func choose(_ dhikr: TasbihDhikr) { self.dhikr = dhikr; store.set(dhikr.rawValue, forKey: "tasbih.dhikr") }
    func choose(_ stone: BeadStone) { self.stone = stone; store.set(stone.rawValue, forKey: "tasbih.stone") }
    func setVertical(_ on: Bool) { vertical = on; store.set(on, forKey: "tasbih.vertical") }
    func setHaptics(_ on: Bool) { haptics = on; store.set(on, forKey: "tasbih.haptics") }

    func setGoal(_ goal: Int) {
        goals[dhikr.rawValue] = min(max(goal, 1), TasbihDhikr.most)
        store.set(goals, forKey: "tasbih.goals")
    }

    // MARK: - Reading the log

    /// The counts of the [count] days ending [daysAgo] days before today.
    func counted(days count: Int, endingDaysAgo daysAgo: Int = 0) -> Int {
        (daysAgo..<daysAgo + count).reduce(0) { $0 + counted(daysAgo: $1) }
    }

    func counted(daysAgo: Int) -> Int {
        log.days[Self.key(Calendar.current.date(byAdding: .day, value: -daysAgo, to: .now) ?? .now)] ?? 0
    }

    /// Days in a row with a tasbih, up to today (or yesterday, if not yet today).
    var streak: Int {
        var day = counted(daysAgo: 0) > 0 ? 0 : 1, run = 0
        while counted(daysAgo: day) > 0 {
            run += 1
            day += 1
        }
        return run
    }

    private func credit(_ place: TasbihPlace) -> String {
        let sets = dhikr.sets(goal: goal)
        return sets.isEmpty ? dhikr.rawValue : sets[place.set].phrase.rawValue
    }

    private func saveLog() {
        store.set(log.totals, forKey: "tasbih.totals")
        store.set(log.days, forKey: "tasbih.days")
        store.set(log.rounds, forKey: "tasbih.rounds")
    }

    private static func key(_ date: Date) -> String {
        let parts = Calendar(identifier: .gregorian).dateComponents([.year, .month, .day], from: date)
        return String(format: "%04d-%02d-%02d", parts.year ?? 0, parts.month ?? 0, parts.day ?? 0)
    }
}
