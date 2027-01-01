import RafeeqCore
import SwiftUI

/// Settings › Notifications: the next reminder as it will come; every reminder at once, when
/// they come, the daily ayah; then each prayer and time of the day with its time, sound and
/// switch, a tap opening its own page.
struct NotificationSettingsScreen: View {
    @Environment(\.appLanguage) private var language
    @State private var sheet: SettingSheet?
    /// Asks before turning every reminder off at once.
    @State private var confirmOff = false
    @Environment(Navigator.self) private var nav

    var body: some View {
        let settings = RafeeqCore.Settings.shared.notifications
        let urdu = language.rtl
        ReminderPage(title: tr("notification"), next: comingReminder()) {
            NotificationsOffSection()
            Section {
                // Every reminder at once; turning them all off asks first.
                SettingsToggleRow(title: tr("notifAll"), subtitle: tr("notifAllSubtitle"), icon: .symbol("bell.badge"), isOn: {
                    NotifKey.allCases.allSatisfy(settings.isEnabled)
                }) { on in
                    if on {
                        for key in NotifKey.allCases where !settings.isEnabled(key) { Reminders.shared.set(key, true) }
                    } else {
                        confirmOff = true
                    }
                }
                Button { sheet = .notificationTiming } label: {
                    SettingsRowLabel(title: timingTitle(urdu), icon: .symbol("clock"), value: timingLabel(settings.timing, urdu))
                }
                SettingsToggleRow(title: tr("dailyAyah"), subtitle: tr("dailyAyahNotificationSubtitle"), icon: .symbol("book"), isOn: { DailyAyah.shared.notify }) {
                    DailyAyah.shared.setNotify($0)
                }
                SettingsToggleRow(title: tr("prayerAsk"), subtitle: tr("prayerAskSubtitle"), icon: .symbol("checkmark.circle"), isOn: { PrayerTrackerStore.shared.asks }) {
                    PrayerTrackerStore.shared.setAsks($0)
                }
                #if DEBUG
                // Debug builds: hear the azan as a reminder without waiting for a prayer.
                Button {
                    Task {
                        await Reminders.shared.scheduleTest(seconds: 10)
                        Toast.show("Azan in 10 seconds")
                    }
                } label: {
                    SettingsRowLabel(title: tr("testNotification"), icon: .symbol("speaker.wave.2"), value: "Debug")
                }
                #endif
            }

            let times = reminderTimes()
            Section {
                ForEach(NotifKey.dayOrder.filter(\.isDailyPrayer), id: \.self) { row($0, times[$0]) }
            } header: {
                SettingsSectionHeader(title: tr("notifFivePrayers"))
            }
            Section {
                ForEach(NotifKey.dayOrder.filter { !$0.isDailyPrayer }, id: \.self) { row($0, times[$0]) }
            } header: {
                SettingsSectionHeader(title: tr("notifOtherTimes"))
            }
            FastQuestionSection()
        }
        .confirmationDialog(tr("notifAllOffTitle"), isPresented: $confirmOff, titleVisibility: .visible) {
            Button(tr("notifAllOffConfirm"), role: .destructive) {
                for key in NotifKey.allCases where settings.isEnabled(key) { Reminders.shared.set(key, false) }
            }
            Button(tr("cancel"), role: .cancel) {}
        } message: {
            Text(tr("notifAllOffBody"))
        }
        .modifier(NotificationPermissionWatch())
        .sheet(item: $sheet) { SettingSheetView(sheet: $0) }
    }

    private func row(_ key: NotifKey, _ at: LocalDateTime?) -> some View {
        NotificationRow(key: key, at: at) { nav.push(.notificationEditor(key.stored)) }
    }
}

/// Ramadan's question about the day's fast: whether it comes, when, and again after iftar.
private struct FastQuestionSection: View {
    @State private var store = FastStore.shared

    var body: some View {
        Section {
            SettingsToggleRow(title: tr("fastAsk"), icon: .symbol("moon.stars"), isOn: { store.asks }) { store.setAsks($0) }
            if store.asks {
                DatePicker(selection: Binding {
                    Calendar.current.date(bySettingHour: store.askAt / 60, minute: store.askAt % 60, second: 0, of: .now) ?? .now
                } set: {
                    let its = Calendar.current.dateComponents([.hour, .minute], from: $0)
                    store.setAskAt((its.hour ?? 11) * 60 + (its.minute ?? 0))
                }, displayedComponents: .hourAndMinute) {
                    Label { Text(tr("fastAskTime")).settingsFont(.body) } icon: { SettingsIcon(kind: .symbol("clock")) }
                }
                SettingsToggleRow(title: tr("fastAskAgain"), icon: .symbol("arrow.clockwise"), isOn: { store.asksAgain }) { store.setAsksAgain($0) }
            }
        } header: {
            SettingsSectionHeader(title: tr("ramadan"))
        } footer: {
            Text(tr("fastAskNote")).settingsFont(.footnote)
        }
    }
}

/// A reminder: its time and sound; a tap opens it, its switch turns it on or off.
private struct NotificationRow: View {
    let key: NotifKey
    let at: LocalDateTime?
    let open: () -> Void
    @State private var on = false

    var body: some View {
        let settings = RafeeqCore.Settings.shared.notifications
        let current = settings.isEnabled(key)
        HStack(spacing: 12) {
            Button(action: open) {
                HStack(spacing: 8) {
                    VStack(alignment: .leading, spacing: 1) {
                        Text(tr(key.labelKey))
                            .homeFont(17, urdu: 19, .medium, relativeTo: .body)
                            .foregroundStyle(Color.primary)
                        Text([at.map { time($0) }, tr(settings.sound(key).labelKey)].compactMap { $0 }.joined(separator: " · "))
                            .homeFont(14, urdu: 15, relativeTo: .footnote)
                            .monospacedDigit()
                            .foregroundStyle(Color.secondary)
                    }
                    .lineLimit(1)
                    Spacer(minLength: 8)
                    Image(systemName: "chevron.forward")
                        .font(.footnote.bold())
                        .foregroundStyle(Color(uiColor: .tertiaryLabel))
                }
                .contentShape(.rect)
            }
            .buttonStyle(.plain)
            Divider().frame(height: 26)
            Toggle(tr(key.labelKey), isOn: $on).labelsHidden()
        }
        .onAppear { on = current }
        .onChange(of: current) { _, new in on = new }
        .onChange(of: on) { _, new in
            if new != RafeeqCore.Settings.shared.notifications.isEnabled(key) { Reminders.shared.set(key, new) }
        }
    }
}
