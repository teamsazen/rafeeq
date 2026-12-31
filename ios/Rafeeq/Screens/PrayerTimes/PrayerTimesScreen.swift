import RafeeqCore
import SwiftUI

/// The day's times: the sky with the sun or the moon where it is now over them, what is on and
/// what is next, then the five prayers with sunrise, noon and sunset (each a span) between them,
/// Tahajjud, and Suhoor and Iftar in Ramadan, each with its reminder's bell, the time in now lit;
/// a tap opens a time's reminder. The arrows, or a swipe on the sky, turn to other days. The
/// location, the reminders and the prayer settings open from the bar.
struct PrayerTimesScreen: View {
    @Environment(Navigator.self) private var nav

    var body: some View {
        Group {
            if let location = RafeeqCore.Settings.shared.location {
                PrayerTimesList(location: location)
            } else {
                ContentUnavailableView {
                    Label(tr("locationRequiredTitle"), systemImage: "location.slash")
                } description: {
                    Text(tr("locationRequiredDescription"))
                } actions: {
                    Button(tr("grantLocationPermission"), action: LocationSheet.shared.show)
                        .buttonStyle(.borderedProminent)
                }
            }
        }
        .settingsPageTitle(tr("prayerTimes"))
        .toolbar {
            ToolbarItemGroup(placement: .topBarTrailing) {
                if let location = RafeeqCore.Settings.shared.location {
                    Button(action: LocationSheet.shared.show) {
                        HStack(spacing: 5) {
                            Image(systemName: "location.fill").font(.system(size: 12))
                            Text(location.city.flatMap { $0.isEmpty ? nil : $0 } ?? location.country ?? tr("location"))
                                .homeFont(15, urdu: 16, .medium, relativeTo: .subheadline)
                                .lineLimit(1)
                        }
                        .frame(maxWidth: 130)
                    }
                    .accessibilityLabel(tr("location"))
                }
                menu
            }
        }
    }

    /// The calculation method (the one in use under it), the reminders and the advanced options.
    private var menu: some View {
        Menu {
            Button { nav.push(.calculationMethod) } label: {
                Label {
                    Text(tr("calculationMethod"))
                    Text(tr(RafeeqCore.Settings.shared.calcMethod.labelKey))
                } icon: {
                    Image(systemName: "function")
                }
            }
            Button(tr("notification"), systemImage: "bell.badge") { nav.push(.notificationSettings) }
            Button(tr("advancedOptions"), systemImage: "slider.horizontal.3") { nav.push(.prayerAdvanced) }
        } label: {
            Label(tr("moreOptions"), systemImage: "ellipsis")
        }
    }
}
