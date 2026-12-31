import RafeeqCore
import SwiftUI

/// The way to the Ramadan page, with the coming Ramadan's days.
struct CalendarRamadanRow: View {
    @Environment(\.appLanguage) private var language

    var body: some View {
        if let month = RamadanMonth(RamadanMonth.coming(.today())) {
            NavigationLink(value: Route.ramadan) {
                SettingsRowLabel(title: tr("ramadanOfYear", localNumber(month.year)), icon: .glyph(.nightlight),
                                 value: DateWords(language).span(month.first, month.last), stacked: true)
            }
        }
    }
}
