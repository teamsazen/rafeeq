import Foundation
import Observation
import RafeeqCore

/// The prayers marked as prayed, kept on the device under the same keys as the Android app's.
@MainActor @Observable
final class PrayerTrackerStore {
    static let shared = PrayerTrackerStore()

    private(set) var log: PrayerLog
    /// Whether a question comes an hour after each prayer. Off until turned on.
    private(set) var asks: Bool
    /// Asked for by that question: the tracker is to open.
    private(set) var requests = 0

    @ObservationIgnored private let store = UserDefaults.standard
    @ObservationIgnored private var times: (key: String, day: PrayerDay?) = ("", nil)

    private init() {
        let store = UserDefaults.standard
        log = PrayerLog(stored: store.dictionary(forKey: "prayer.days") as? [String: Int] ?? [:],
                        rests: store.stringArray(forKey: "prayer.rests") ?? [], restingSince: store.string(forKey: "prayer.restingSince"))
        asks = UserDefaults.standard.bool(forKey: "prayer.ask")
    }

    func set(_ prayer: MarkedPrayer, on day: LocalDate, _ prayed: Bool) {
        guard log.has(prayer, on: day) != prayed else { return }
        log.set(prayer, on: day, prayed)
        keep()
        // What is marked is not asked about.
        if asks { Reminders.shared.scheduleSoon() }
    }

    func rests(_ day: LocalDate) -> Bool { log.rests(on: day, today: today) }

    /// Days without prayer: from today until it is ended, or one day gone by.
    func rest(_ on: Bool, on day: LocalDate) {
        if day == today { log.rest(on, today: day) } else if !on, let from = log.restingSince, day >= from {
            // Still lasting: this day alone is taken out of it.
            log.rest(false, today: today)
            log.rest(true, today: today)
            log.setRest(false, on: day)
        } else { log.setRest(on, on: day) }
        keep()
        if asks { Reminders.shared.scheduleSoon() }
    }

    private func keep() {
        guard !shotDry else { return }
        store.set(log.stored, forKey: "prayer.days")
        store.set(log.storedRests, forKey: "prayer.rests")
        store.set(log.restingSince?.description, forKey: "prayer.restingSince")
    }

    func setAsks(_ on: Bool) {
        Task {
            if on, !(await Reminders.shared.requestPermission()) { Reminders.shared.openSettings(); return }
            asks = on
            store.set(on, forKey: "prayer.ask")
            Reminders.shared.scheduleSoon()
        }
    }

    func request() { requests += 1 }

    /// The day being prayed now, which lasts until Fajr.
    var today: LocalDate {
        let now = LocalDateTime.now()
        return PrayerLog.day(at: now, fajr: at(.fajr, on: now.date))
    }

    /// When [prayer] comes on [day]; nil without a location.
    func at(_ prayer: MarkedPrayer, on day: LocalDate) -> LocalDateTime? {
        let s = RafeeqCore.Settings.shared
        guard let location = s.location else { return nil }
        let key = "\(location)|\(day)|\(s.calcMethod)|\(s.asrMethod)|\(s.highLatitude)"
        if key != times.key { times = (key, PrayerDay.of(location, day, s.calcMethod, s.asrMethod, s.highLatitude)) }
        guard let d = times.day else { return nil }
        let t = d.today
        return d.local([t.fajr, t.dhuhr, t.asr, t.maghrib, t.isha][prayer.rawValue])
    }

    /// Whether [prayer] of [day] can have been prayed by now.
    func open(_ prayer: MarkedPrayer, on day: LocalDate) -> Bool {
        let now = LocalDateTime.now()
        guard let at = at(prayer.opens, on: day) else { return day <= now.date }
        return at <= now
    }

    func name(_ prayer: MarkedPrayer, on day: LocalDate) -> String { tr(prayer.time.labelKey(friday: day.isFriday)) }
}

extension MarkedPrayer {
    var time: DayTime { [.fajr, .dhuhr, .asr, .maghrib, .isha][rawValue] }
}
