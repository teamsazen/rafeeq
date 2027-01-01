import Foundation
import Observation
import RafeeqCore

/// The fasts marked, kept on the device under the same keys as the Android app's.
@MainActor @Observable
final class FastStore {
    static let shared = FastStore()

    private(set) var log: FastLog
    /// Ramadan's question: whether it comes, when (in minutes from midnight), and whether again
    /// after iftar if it was not answered.
    private(set) var asks: Bool
    private(set) var askAt: Int
    private(set) var asksAgain: Bool
    /// Asked for by that question: the tracker is to open.
    private(set) var requests = 0

    @ObservationIgnored private let store = UserDefaults.standard

    private init() {
        let store = UserDefaults.standard
        log = FastLog(stored: store.dictionary(forKey: "fast.days") as? [String: Int] ?? [:], owed: store.integer(forKey: "fast.owed"))
        asks = store.object(forKey: "fast.ask") as? Bool ?? true
        askAt = store.object(forKey: "fast.askAt") as? Int ?? 11 * 60
        asksAgain = store.object(forKey: "fast.askAgain") as? Bool ?? true
    }

    var today: LocalDate {
        #if DEBUG
        if let i = CommandLine.arguments.firstIndex(of: "-shotFastDay"), i + 1 < CommandLine.arguments.count, let day = LocalDate(written: CommandLine.arguments[i + 1]) { return day }
        #endif
        return .today()
    }

    func set(_ fast: Fast?, on day: LocalDate) {
        guard log[day] != fast else { return }
        log[day] = fast
        keep()
        Reminders.shared.fastAnswered(day)
    }

    /// The Hijri month it is, and all there are to see.
    var month: FastMonth {
        let by = RafeeqCore.Settings.shared.hijriCorrection
        return FastMonth.of(today, by) ?? FastMonth(1448, 9, by)!
    }
    var months: [FastMonth] { FastMonth.all(today, RafeeqCore.Settings.shared.hijriCorrection) }

    /// Every day from [first] to [last] up to today kept, but for those marked already.
    func keepAll(from first: LocalDate, to last: LocalDate) {
        for n in first.epochDay...last.epochDay where n <= today.epochDay {
            let day = LocalDate(epochDay: n)
            if log[day] == nil { log[day] = .ramadan }
        }
        keep()
    }

    func owe(_ by: Int) { log.owe(by); keep() }

    func setAsks(_ on: Bool) {
        Task {
            if on, !(await Reminders.shared.requestPermission()) { Reminders.shared.openSettings(); return }
            asks = on
            store.set(on, forKey: "fast.ask")
            Reminders.shared.scheduleSoon()
        }
    }
    func setAskAt(_ minutes: Int) { askAt = minutes; store.set(minutes, forKey: "fast.askAt"); Reminders.shared.scheduleSoon() }
    func setAsksAgain(_ on: Bool) { asksAgain = on; store.set(on, forKey: "fast.askAgain"); Reminders.shared.scheduleSoon() }
    func request() { requests += 1 }

    private func keep() {
        guard !shotDry else { return }
        store.set(log.stored, forKey: "fast.days")
        store.set(log.owed, forKey: "fast.owed")
    }

    /// The days of a Ramadan gone by and how many were kept; today is one of them once it is answered.
    func kept(_ month: RamadanMonth) -> (kept: Int, of: Int) { kept(from: month.first, to: month.last) }
    func kept(from first: LocalDate, to last: LocalDate) -> (kept: Int, of: Int) {
        (log.count(.ramadan, from: first, to: last), max(0, min(log[today] == nil ? today.epochDay - 1 : today.epochDay, last.epochDay) - first.epochDay + 1))
    }

    /// The two Eids and the three days after Eid al-Adha have no fast.
    func barred(_ day: LocalDate) -> Bool {
        guard let h = RafeeqCore.Settings.shared.hijriCorrection.hijri(day) else { return false }
        return (h.month == 10 && h.day == 1) || (h.month == 12 && (10...13).contains(h.day))
    }

    /// Of one's own fasts: Mondays and Thursdays, the 13th to 15th, and Ashura and Arafah.
    var sunnah: (weekly: Int, white: Int, great: Int) {
        var n = (weekly: 0, white: 0, great: 0)
        for day in log.others where log[day] == .voluntary {
            if [1, 4].contains(day.dayOfWeek) { n.weekly += 1 }
            guard let h = RafeeqCore.Settings.shared.hijriCorrection.hijri(day) else { continue }
            if (13...15).contains(h.day) { n.white += 1 }
            if (h.month == 1 && h.day == 10) || (h.month == 12 && h.day == 9) { n.great += 1 }
        }
        return n
    }
}
