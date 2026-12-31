import RafeeqCore
import SwiftUI

/// The Android app's flag, so the same key marks onboarding done.
let onboardingDone = "onboarding_completed_v2"
/// Set once the onboarding's film has been played or skipped: whoever finished an older onboarding
/// sees the film once. The same key on Android.
let filmSeen = "onboarding_film_seen"

/// The first run: a film of what the app does, then, on the page its button opens into, the language,
/// notifications, location and theme. Whoever finished an older onboarding sees the film alone, once:
/// their settings stay as they are.
struct OnboardingScreen: View {
    let finish: () -> Void
    @Environment(\.palette) private var p
    @State private var flow = OnboardingFlow.shared
    @State private var busy = false
    @State private var locationTouched = RafeeqCore.Settings.shared.location != nil
    @State private var quietOnNext = false

    var body: some View {
        OnboardingFilm(film: flow.film, leave: flow.returning ? { done() } : nil) {
            VStack(spacing: 0) {
                SegmentPager(selection: $flow.step) { page($0) }
                OnboardingButtons(step: flow.step, loading: busy) { go(OnboardingStep(rawValue: flow.step.rawValue - 1)!) } next: { onNext() }
            }
        }
        .tint(p.accent)
        .onAppear {
            // Onboarding starts on the system theme.
            if !flow.began, !flow.returning {
                flow.began = true
                if RafeeqCore.Settings.shared.themeMode != .system { RafeeqCore.Settings.shared.setThemeMode(.system) }
            }
        }
    }

    private func go(_ next: OnboardingStep) {
        withAnimation(.smooth(duration: 0.35)) { flow.step = next }
    }

    private func next() {
        if flow.step == .theme {
            RafeeqCore.Settings.shared.setFlag(onboardingDone)
            done()
        } else {
            go(OnboardingStep(rawValue: flow.step.rawValue + 1)!)
        }
    }

    private func done() {
        RafeeqCore.Settings.shared.setFlag(filmSeen)
        finish()
    }

    private func onNext() {
        switch flow.step {
        case .notifications:
            busy = true
            Task {
                _ = await Reminders.shared.requestPermission()
                Reminders.shared.scheduleSoon()
                busy = false
                next()
            }
        case .location:
            if locationTouched || RafeeqCore.Settings.shared.location != nil {
                next()
            } else {
                quietOnNext = true
                useGps()
            }
        default:
            next()
        }
    }

    /// The phone's position. A fix can take a while indoors, so after four seconds
    /// onboarding moves on and the search carries on, saving when it lands.
    private func useGps() {
        Task {
            await LocationService.shared.requestPermission()
            busy = true
            let search = LocationService.shared.locate()
            let quick: LocationService.Located? = await withCheckedContinuation { continuation in
                let once = Once<LocationService.Located?>(continuation)
                Task { once.resume(await search.value) }
                Task {
                    try? await Task.sleep(for: .seconds(4))
                    once.resume(nil)
                }
            }
            busy = false
            guard let quick else {
                quietOnNext = false
                if flow.step == .location { next() }
                Toast.show(await search.value.message)
                return
            }
            if quietOnNext {
                quietOnNext = false
                next()
            } else {
                Toast.show(quick.message)
            }
        }
    }

    @ViewBuilder
    private func page(_ step: OnboardingStep) -> some View {
        switch step {
        case .language:
            OnboardingPage(title: tr("onboardingChooseLanguage"), subtitle: tr("onboardingLanguageLater")) {
                OnboardingLanguageCard(language: .english, name: "English", about: "Prayer Times, Qur'an, Qibla")
                OnboardingLanguageCard(language: .urdu, name: "اردو", about: "نماز کے اوقات، قرآن، قبلہ")
            }
        case .notifications:
            OnboardingPage(title: tr("allowNotifications"), subtitle: tr("onboardingNotificationsDescription")) {
                OnboardingNotificationBanner()
            }
        case .location:
            OnboardingPage(title: tr("location"), subtitle: tr("onboardingLocationDescription")) {
                OnboardingLocationRows(locating: busy) {
                    guard !busy else { return }
                    locationTouched = true
                    useGps()
                } manual: {
                    locationTouched = true
                    LocationSheet.shared.show()
                }
            }
        case .theme:
            OnboardingPage(title: tr("theme"), subtitle: tr("onboardingThemeDescription")) {
                OnboardingThemePicker().padding(.vertical, 6).homeCard()
            }
        }
    }
}
