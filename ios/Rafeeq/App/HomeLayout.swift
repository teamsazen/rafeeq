import Foundation
import Observation

/// What the person changed about Home and the bottom bar: the times on the prayer
/// card (Customize Today), the order of Explore's cards (hold one and drag
/// it onto another) and the bar's names. Same keys as the Android app.
@MainActor @Observable
final class HomeLayout {
    static let shared = HomeLayout()

    /// The bottom bar shows its icons only, no names (Settings › Bottom bar).
    private(set) var tabIconsOnly: Bool
    /// Explore's cards by id, in the order they were left; empty until one is moved.
    private var exploreOrder: [String]
    /// The prayer card's times turned on or off (Customize Today), by DayTime; the rest keep their default.
    private(set) var todayTimes: [String: Bool]

    @ObservationIgnored private let defaults = UserDefaults.standard

    private init() {
        let store = UserDefaults.standard
        // Names under the icons unless turned off.
        tabIconsOnly = store.object(forKey: "home.tabIconsOnly") as? Bool ?? false
        exploreOrder = store.stringArray(forKey: "home.exploreOrder") ?? []
        todayTimes = store.dictionary(forKey: "home.todayTimes") as? [String: Bool] ?? [:]
    }

    /// Whether the prayer card lists [time]: the five prayers always do.
    func showsOnToday(_ time: DayTime) -> Bool {
        time.isPrayer || (todayTimes[time.rawValue] ?? time.onTodayByDefault)
    }

    func setOnToday(_ time: DayTime, _ on: Bool) {
        guard !time.isPrayer else { return }
        todayTimes[time.rawValue] = on
        defaults.set(todayTimes, forKey: "home.todayTimes")
    }

    func setTabIconsOnly(_ on: Bool) { tabIconsOnly = on; defaults.set(on, forKey: "home.tabIconsOnly") }

    /// Explore's [ids] as the person arranged them; one the app has gained since comes last.
    func arranged(_ ids: [String]) -> [String] {
        let kept = exploreOrder.filter(ids.contains)
        return kept + ids.filter { !kept.contains($0) }
    }

    func arrange(_ ids: [String]) { exploreOrder = ids; defaults.set(ids, forKey: "home.exploreOrder") }
}
