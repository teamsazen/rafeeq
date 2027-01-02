#if DEBUG
import RafeeqCore
import UIKit

/**
 * Debug builds only: the store screenshots open each screen straight from launch arguments,
 * the same on the iPhone (a UI test launches it) and the Mac.
 *   -shotLahore              the location: Lahore, a big city, not the phone's own
 *   -shotTheme light|dark    -shotLang en|ur
 *   -shotTab home|quran|qibla|settings
 *   -shotRoute <name> [n]    prayerTimes, hijri, ramadan, asma, name <n>, namaz, wudu, reader, sixteen, insights
 *   -shotPage <n>            the 16 line page to open on
 *   -shotTasbihClear         the tasbih as if never used
 *   -shotKhatmClear          the khatm as if never begun
 *   -shotPrayerClear         no prayer marked
 *   -shotDry                 prayers and fasts marked are not kept
 *   -shotFastDay yyyy-MM-dd  the fasting tracker's today
 */
@MainActor
enum ShotLaunch {
    static func apply() {
        let args = ProcessInfo.processInfo.arguments
        func value(_ key: String) -> String? {
            guard let i = args.firstIndex(of: key), i + 1 < args.count else { return nil }
            return args[i + 1]
        }
        let settings = RafeeqCore.Settings.shared
        if args.contains("-shotLahore") {
            settings.setLocation(UserLocation(latitude: 31.5204, longitude: 74.3587, city: "Lahore", country: "Pakistan", countryCode: "PK", source: "manual"))
            settings.setFlag(onboardingDone)
            settings.setFlag(filmSeen)
        }
        if args.contains("-shotPrayerClear") { UserDefaults.standard.removeObject(forKey: "prayer.days") }
        if args.contains("-shotKhatmClear") {
            for key in ["read", "finished", "page", "juz"] { UserDefaults.standard.removeObject(forKey: "khatm." + key) }
        }
        if args.contains("-shotTasbihClear") {
            for key in UserDefaults.standard.dictionaryRepresentation().keys where key.hasPrefix("tasbih.") { UserDefaults.standard.removeObject(forKey: key) }
        }
        if let theme = value("-shotTheme").flatMap(ThemeMode.init(rawValue:)) { settings.setThemeMode(theme) }
        if let language = value("-shotLang").flatMap(AppLanguage.init(rawValue:)) { settings.setLanguage(language) }
        if let page = value("-shotPage").flatMap(Int.init) { settings.setInt(sixteenLineLastPage, page) }
        let nav = Navigator.shared
        let tabs: [String: Navigator.Tab] = ["home": .home, "quran": .quran, "qibla": .qibla, "settings": .settings]
        if let tab = value("-shotTab").flatMap({ tabs[$0] }) { nav.tab = tab }
        if let name = value("-shotRoute") {
            let i = args.firstIndex(of: "-shotRoute")! + 2
            let number = i < args.count ? Int(args[i]) : nil
            if let route = route(name, number) { nav.path = [route] }
        }
    }

    private static func route(_ name: String, _ number: Int?) -> Route? {
        switch name {
        case "prayerTimes": return .prayerTimes
        case "hijri": return .hijriCalendar
        case "ramadan": return .ramadan
        case "tasbih": return .tasbih
        case "tasbihInsights": return .tasbihInsights
        case "khatm": return .khatm
        case "duas": return .duas()
        case "prayerTracker": return .prayerTracker
        case "prayerInsights": return .prayerInsights
        case "fasting": return .fasting
        case "fastInsights": return .fastInsights
        case "asma": return .asmaList
        case "name": return .asmaDetail(refs: AsmaName.allRefs, index: (number ?? 1) - 1)
        case "namaz": return .namaz(tab: number ?? 0)
        case "wudu": return .wudu
        case "reader": return .quranReader(surah: number ?? 1, ayah: nil, juz: nil)
        case "sixteenHome": return .sixteenLineHome
        case "sixteen": return .sixteenLine
        case "insights": return .insights
        default: return nil
        }
    }
}
#endif

/// Debug builds: what a test marks is not kept (-shotDry).
let shotDry: Bool = {
    #if DEBUG
    CommandLine.arguments.contains("-shotDry")
    #else
    false
    #endif
}()
