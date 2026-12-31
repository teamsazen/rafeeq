import RafeeqCore
import SwiftUI

/// One prayer's or time's reminder: how it will come, on or off, when, and its sound, chosen right here.
struct NotificationEditorScreen: View {
    let key: NotifKey
    @Environment(\.appLanguage) private var language
    @State private var sheet: SettingSheet?

    var body: some View {
        let settings = RafeeqCore.Settings.shared.notifications
        let urdu = language.rtl
        let on = settings.isEnabled(key)
        List {
            NotificationsOffSection()
            if let at = reminderTimes()[key] {
                Section {
                    ReminderPreview(label: time(at.plusMinutes(-settings.timing.minutesEarlier)), key: key, time: at).cardRow()
                }
            }
            Section {
                SettingsToggleRow(title: tr("notificationEnabled"), icon: .symbol("bell.badge"), isOn: { settings.isEnabled(key) }) {
                    Reminders.shared.set(key, $0)
                }
                Button { sheet = .notificationTiming } label: {
                    SettingsRowLabel(title: timingTitle(urdu), icon: .symbol("clock"), value: timingLabel(settings.timing, urdu))
                }
            } footer: {
                Text(tr(on ? "notificationEnabledOn" : "notificationEnabledOff")).settingsFont(.footnote)
            }

            Section {
                ForEach(key.availableSounds, id: \.self) { sound in
                    SettingsChoiceRow(title: tr(sound.labelKey), selected: settings.sound(key) == sound) {
                        RafeeqCore.Settings.shared.setNotificationSound(key, sound)
                    }
                }
            } header: {
                SettingsSectionHeader(title: soundTitle(urdu))
            } footer: {
                // Sunrise, noon and sunset: the default sound, no choice.
                if key.availableSounds.count <= 1 {
                    Text(tr("notifSunTimeNote")).settingsFont(.footnote)
                }
            }
        }
        .listSectionSpacing(.compact)
        .readableMargins()
        .settingsPageTitle(tr(key.labelKey))
        .modifier(NotificationPermissionWatch())
        .sheet(item: $sheet) { SettingSheetView(sheet: $0) }
    }
}
