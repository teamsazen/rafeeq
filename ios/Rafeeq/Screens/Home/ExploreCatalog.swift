import SwiftUI

/// Explore's items, in the order they come until they are moved: the id (also its title's key)
/// and the icon the sidebar shows. Qibla is left out: it has its own tab, as the Qur'an does
/// (kept for being the main one).
@MainActor func exploreCatalog() -> [(id: String, icon: SettingsIcon.Kind)] {
    [
        ("quran", .glyph(.quranSolid)),
        ("sixteenLineQuran", .glyph(.quranBookSolid)),
        ("dailyPrayerLabel", .glyph(.mosque)),
        ("homeCalendar", .symbol("calendar")),
        ("homeAllahsNames", .glyph(.allahSolid)),
        ("prayerTimes", .symbol("clock.fill")),
        ("homeAyahPicture", .symbol("photo.on.rectangle.angled")),
        ("ramadan", .symbol("moon.stars.fill")),
        ("tasbih", .symbol("circle.hexagonpath.fill")),
        ("prayerTracker", .symbol("checkmark.circle.fill")),
        ("fastTracker", .symbol("moon.fill")),
    ]
}

/// The key of an Explore item's name: mostly its id; the names of Allah go by theirs, Asma'ul Husna.
func exploreTitleKey(_ id: String) -> String {
    switch id {
    case "homeAllahsNames": "asmaulhusna"
    default: id
    }
}

/// The page an Explore item opens; nil for the Qur'an, which is a tab.
func exploreRoute(_ id: String) -> Route? {
    switch id {
    case "quran": nil
    case "prayerTimes": .prayerTimes
    case "dailyPrayerLabel": .namaz(tab: 0)
    case "homeCalendar": .hijriCalendar
    case "homeAllahsNames": .asmaList
    case "homeAyahPicture": .ayahPicture(surah: nil, ayah: nil)
    case "ramadan": .ramadan
    case "tasbih": .tasbih
    case "prayerTracker": .prayerTracker
    case "fastTracker": .fasting
    default: .sixteenLineHome
    }
}
