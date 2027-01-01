import BackgroundTasks
import RafeeqCore
import UIKit
import UserNotifications

/**
 * Prayer reminders as local notifications. iOS keeps at most 64 waiting, so the
 * soonest ones over the next ten days are scheduled, and the list is topped up
 * whenever the app opens, whenever a setting that moves the times changes, and
 * from a background refresh near midnight.
 */
@MainActor @Observable
final class Reminders: NSObject, UNUserNotificationCenterDelegate {
    static let shared = Reminders()

    /// Listed in Info.plist's BGTaskSchedulerPermittedIdentifiers.
    nonisolated static let refreshTask = "com.sazen.rafeeq.quran.prayertimes.qiblah.reminders"
    private static let prefix = "prayer-"
    /// Room left under iOS's 64 for anything else.
    private static let limit = 60

    /// Whether Rafeeq may show notifications; nil until asked.
    private(set) var allowed: Bool?
    @ObservationIgnored private var pending: Task<Void, Never>?
    private let center = UNUserNotificationCenter.current()

    /// Call while the app launches: the background refresh must be registered by then.
    func start() {
        center.delegate = self
        RafeeqCore.Settings.shared.onRemindersChanged = { [weak self] in self?.scheduleSoon() }
        BGTaskScheduler.shared.register(forTaskWithIdentifier: Self.refreshTask, using: nil, launchHandler: Self.refresh)
    }

    /// The background refresh. iOS calls it on a queue of its own, not the main one, so it must
    /// not be the main actor's (a closure made in `start()` was, and crashed the app there).
    nonisolated private static func refresh(_ task: BGTask) {
        nonisolated(unsafe) let task = task
        let work = Task { @MainActor in
            await Reminders.shared.schedule()
            task.setTaskCompleted(success: !Task.isCancelled)
        }
        task.expirationHandler = { work.cancel() }
    }

    /// Settings often change a few at a time: schedule once they settle.
    func scheduleSoon() {
        pending?.cancel()
        pending = Task {
            try? await Task.sleep(for: .milliseconds(400))
            guard !Task.isCancelled else { return }
            await schedule()
        }
    }

    func refreshPermission() async {
        let status = await center.notificationSettings().authorizationStatus
        allowed = status == .notDetermined ? nil : [.authorized, .provisional, .ephemeral].contains(status)
    }

    /// Asks for permission if it was never asked. True when notifications may be shown.
    func requestPermission() async -> Bool {
        if (await center.notificationSettings()).authorizationStatus == .notDetermined {
            _ = try? await center.requestAuthorization(options: [.alert, .sound, .badge])
        }
        await refreshPermission()
        return allowed == true
    }

    /// Turns a reminder on or off; turning one on asks for permission first.
    func set(_ key: NotifKey, _ on: Bool) {
        Task {
            if on, !(await requestPermission()) {
                openSettings()
                return
            }
            RafeeqCore.Settings.shared.setNotificationEnabled(key, on)
        }
    }

    func openSettings() {
        if let url = URL(string: UIApplication.openNotificationSettingsURLString) { UIApplication.shared.open(url) }
    }

    /// Replaces the waiting prayer reminders (and the ayahs of the day) with the current plan.
    func schedule() async {
        await refreshPermission()
        let waiting = await center.pendingNotificationRequests().map(\.identifier)
            .filter { $0.hasPrefix(Self.prefix) || $0.hasPrefix(Self.ayahPrefix) || $0.hasPrefix(Self.askPrefix) || $0.hasPrefix(Self.fastPrefix) }
        center.removePendingNotificationRequests(withIdentifiers: waiting)
        let settings = RafeeqCore.Settings.shared
        guard allowed == true else { return }
        var room = Self.limit
        if DailyAyah.shared.notify {
            room -= await scheduleAyahs(settings.language)
        }
        guard let location = settings.location else {
            submitRefresh()
            return
        }
        Self.setCategories(center)
        if FastStore.shared.asks { room -= await scheduleFastQuestions(location) }
        if PrayerTrackerStore.shared.asks { room -= await scheduleQuestions() }
        let plan = ReminderPlan.make(
            location: location,
            settings: settings.notifications,
            method: settings.calcMethod,
            asr: settings.asrMethod,
            highLatitude: settings.highLatitude,
            hijriCorrection: settings.hijriCorrection,
            language: settings.language
        ).prefix(room)
        for reminder in plan {
            try? await center.add(request(reminder))
        }
        submitRefresh()
    }

    nonisolated private static let askPrefix = "ask-"
    nonisolated private static let prayedAction = "prayed"
    /// The days ahead "Did you pray Asr?" is scheduled for.
    private static let askDays = 3

    nonisolated private static let fastPrefix = "fast-"
    nonisolated private static let fastedAction = "fasted"
    nonisolated private static let notFastedAction = "notFasted"

    /// The answers the questions carry.
    private static func setCategories(_ center: UNUserNotificationCenter) {
        func action(_ id: String, _ key: String) -> UNNotificationAction { UNNotificationAction(identifier: id, title: tr(key), options: []) }
        func category(_ id: String, _ its: [UNNotificationAction]) -> UNNotificationCategory { UNNotificationCategory(identifier: id, actions: its, intentIdentifiers: []) }
        center.setNotificationCategories([
            category(prayedAction, [action(prayedAction, "prayerAskYes")]),
            category("fast0", [action(fastedAction, "fastYes"), action(notFastedAction, "fastNotToday")]),
            category("fast1", [action(fastedAction, "fastYesDid"), action(notFastedAction, "fastNo")]),
        ])
    }

    /// In Ramadan only, and without a sound: "Are you fasting today?" at the time set, and once
    /// more half an hour after iftar if it was not answered. Returns how many.
    private func scheduleFastQuestions(_ location: UserLocation) async -> Int {
        let fasts = FastStore.shared, s = RafeeqCore.Settings.shared, now = LocalDateTime.now(), today = now.date
        guard let month = RamadanMonth(RamadanMonth.coming(today)) else { return 0 }
        var added = 0
        for day in (0..<Self.askDays).map(today.plusDays) where month.contains(day) && fasts.log[day] == nil {
            let iftar = LocalDateTime(epochMillis: prayerTimes(location, day, s.calcMethod, s.asrMethod, s.highLatitude).maghrib)
            let times = [day.atTime(fasts.askAt / 60, fasts.askAt % 60)] + (fasts.asksAgain ? [iftar.plusMillis(1_800_000)] : [])
            for (i, at) in times.enumerated() where now < at {
                let evening = at > iftar ? 1 : 0, content = UNMutableNotificationContent()
                content.title = tr(evening == 1 ? "fastDidYouToday" : "fastAreYou")
                content.body = tr("fastDay", localNumber(day.epochDay - month.first.epochDay + 1)) + (evening == 1 ? "" : " · " + tr("fastIftarAt", time(iftar)))
                content.threadIdentifier = "fasting"
                content.categoryIdentifier = "fast\(evening)"
                content.userInfo = ["open": "fasting", "day": day.epochDay]
                let parts = DateComponents(calendar: Calendar(identifier: .gregorian), timeZone: .current,
                                           year: at.date.year, month: at.date.month, day: at.date.day, hour: at.hour, minute: at.minute)
                try? await center.add(UNNotificationRequest(identifier: "\(Self.fastPrefix)\(day)-\(i)", content: content,
                                                            trigger: UNCalendarNotificationTrigger(dateMatching: parts, repeats: false)))
                added += 1
            }
        }
        return added
    }

    /// [day]'s fast has been answered: it is not asked about again.
    func fastAnswered(_ day: LocalDate) {
        let its = (0...1).map { "\(Self.fastPrefix)\(day)-\($0)" }
        center.removePendingNotificationRequests(withIdentifiers: its)
        center.removeDeliveredNotifications(withIdentifiers: its)
        scheduleSoon()
    }

    /// "Did you pray Asr?", an hour after each prayer not marked yet, without a sound; its button
    /// marks it. Returns how many.
    private func scheduleQuestions() async -> Int {
        let tracker = PrayerTrackerStore.shared, now = LocalDateTime.now(), today = tracker.today
        var added = 0
        for day in (0..<Self.askDays).map(today.plusDays) {
            if day == today ? tracker.rests(day) : tracker.log.restingSince != nil { continue }
            for prayer in MarkedPrayer.allCases where !tracker.log.has(prayer, on: day) {
                guard let at = tracker.at(prayer, on: day)?.plusMillis(3_600_000), now < at else { continue }
                let content = UNMutableNotificationContent()
                content.title = tr("prayerAskTitle", tracker.name(prayer, on: day))
                content.body = tr("prayerAskBody")
                content.threadIdentifier = "prayerTracker"
                content.categoryIdentifier = Self.prayedAction
                content.userInfo = ["open": "prayerTracker", "day": day.epochDay, "prayer": prayer.rawValue]
                let parts = DateComponents(calendar: Calendar(identifier: .gregorian), timeZone: .current,
                                           year: at.date.year, month: at.date.month, day: at.date.day, hour: at.hour, minute: at.minute)
                try? await center.add(UNNotificationRequest(identifier: "\(Self.askPrefix)\(day)-\(prayer.rawValue)", content: content,
                                                            trigger: UNCalendarNotificationTrigger(dateMatching: parts, repeats: false)))
                added += 1
            }
        }
        return added
    }

    private static let ayahPrefix = "ayah-"
    /// The days ahead the ayah of the day is scheduled for.
    private static let ayahDays = 7

    /// The ayah of the day at 9 AM for the coming days, its meaning in the app's language. Returns how many.
    private func scheduleAyahs(_ language: AppLanguage) async -> Int {
        let today = LocalDate.today()
        let now = LocalDateTime.now()
        var added = 0
        for day in 0..<Self.ayahDays {
            let date = today.plusDays(day)
            let at = date.atTime(DailyAyah.hour, 0)
            guard now < at else { continue }
            let pick = DailyAyah.of(date)
            guard let text = await DailyAyah.text(pick, language) else { continue }
            let content = UNMutableNotificationContent()
            content.title = (language == .urdu ? "آج کی آیت" : "Ayah of the Day") + " · " + DailyAyah.reference(pick, language)
            content.body = text
            content.threadIdentifier = "dailyAyah"
            content.sound = .default
            content.userInfo = ["open": "dailyAyah"]
            let parts = DateComponents(calendar: Calendar(identifier: .gregorian), timeZone: .current,
                                       year: date.year, month: date.month, day: date.day, hour: DailyAyah.hour, minute: 0)
            let request = UNNotificationRequest(identifier: "\(Self.ayahPrefix)\(date)", content: content,
                                                trigger: UNCalendarNotificationTrigger(dateMatching: parts, repeats: false))
            try? await center.add(request)
            added += 1
        }
        return added
    }

    private func request(_ reminder: PlannedReminder) -> UNNotificationRequest {
        let content = UNMutableNotificationContent()
        content.title = reminder.title
        content.body = reminder.body
        content.threadIdentifier = "prayer"
        content.interruptionLevel = .timeSensitive
        switch reminder.sound {
        case .silent: content.sound = nil
        case .default: content.sound = .default
        // Notification sounds play for at most 30 seconds; the azan is 29.
        case .azan:
            content.sound = UNNotificationSound(named: UNNotificationSoundName("azan1.caf"))
            // Insights counts the azans that played.
            content.userInfo["azan"] = true
        }
        let date = Date(timeIntervalSince1970: Double(reminder.at) / 1000)
        var calendar = Calendar(identifier: .gregorian)
        calendar.timeZone = .current
        var parts = calendar.dateComponents([.year, .month, .day, .hour, .minute, .second], from: date)
        parts.timeZone = .current
        return UNNotificationRequest(identifier: reminder.id, content: content, trigger: UNCalendarNotificationTrigger(dateMatching: parts, repeats: false))
    }

    /// Tops the reminders up shortly after midnight, even if the app stays closed.
    private func submitRefresh() {
        let calendar = Calendar.current
        guard let tomorrow = calendar.date(byAdding: .day, value: 1, to: calendar.startOfDay(for: Date())) else { return }
        let request = BGAppRefreshTaskRequest(identifier: Self.refreshTask)
        request.earliestBeginDate = tomorrow.addingTimeInterval(5 * 60)
        try? BGTaskScheduler.shared.submit(request)
    }

    /// Debug builds: an azan reminder [seconds] from now, to try the sound.
    func scheduleTest(seconds: Int) async {
        guard await requestPermission() else { return }
        let settings = RafeeqCore.Settings.shared
        let reminder = PlannedReminder(
            id: "test-azan",
            key: .maghrib,
            at: Int(Date().addingTimeInterval(Double(seconds)).timeIntervalSince1970 * 1000),
            title: "Test · \(ReminderPlan.title(.maghrib, settings.language, friday: false))",
            body: ReminderPlan.body(.maghrib, settings.language, city: settings.location?.city),
            sound: .azan
        )
        try? await center.add(request(reminder))
    }

    // MARK: - UNUserNotificationCenterDelegate

    /// A reminder that comes while Rafeeq is open still shows and sounds.
    nonisolated func userNotificationCenter(
        _ center: UNUserNotificationCenter,
        willPresent notification: UNNotification
    ) async -> UNNotificationPresentationOptions {
        [.banner, .list, .sound]
    }

    /// The ayah of the day's notification opens the app at Home's ayah; the question about a
    /// prayer or a fast opens its tracker, or marks it from its button. UIKit must be told it is done on the main thread, or it stops the app.
    nonisolated func userNotificationCenter(_ center: UNUserNotificationCenter, didReceive response: UNNotificationResponse,
                                            withCompletionHandler completionHandler: @escaping () -> Void) {
        let info = response.notification.request.content.userInfo, action = response.actionIdentifier
        let open = info["open"] as? String, day = (info["day"] as? Int).map(LocalDate.init(epochDay:))
        let prayer = (info["prayer"] as? Int).flatMap(MarkedPrayer.init)
        nonisolated(unsafe) let done = completionHandler
        Task { @MainActor in
            switch open {
            case "fasting":
                if let day, action == Self.fastedAction || action == Self.notFastedAction {
                    FastStore.shared.set(action == Self.fastedAction ? .ramadan : .missed, on: day)
                } else { FastStore.shared.request() }
            case "prayerTracker":
                if let day, let prayer, action == Self.prayedAction { PrayerTrackerStore.shared.set(prayer, on: day, true) } else { PrayerTrackerStore.shared.request() }
            case "dailyAyah": DailyAyah.shared.request()
            default: break
            }
            done()
        }
    }
}
