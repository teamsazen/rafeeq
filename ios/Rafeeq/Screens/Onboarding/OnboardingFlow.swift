import Observation
import RafeeqCore
import SwiftUI

/// Where the first run has got to. Kept outside the screen, which is built afresh when the
/// language changes, so choosing one does not send the person back to the start.
@MainActor @Observable
final class OnboardingFlow {
    static let shared = OnboardingFlow()
    let film = FilmClock()
    var step = OnboardingStep.language
    /// An older onboarding was finished here: only the film is new.
    private(set) var returning = RafeeqCore.Settings.shared.flag(onboardingDone) && !RafeeqCore.Settings.shared.flag(filmSeen)
    /// The theme was set back to the system's, once, as onboarding began.
    var began = false
    /// The look the film needs of the status bar: light over its night and day, dark from its dawn on.
    var scheme: ColorScheme? { film.started ? nil : film.dawned ? .light : .dark }

    #if DEBUG
    /// A step on its own, for its picture: -shotStep 0 to 3.
    private init() {
        guard let shot = UserDefaults.standard.string(forKey: "shotStep").flatMap(Int.init).flatMap(OnboardingStep.init) else { return }
        step = shot
        film.start()
    }
    #endif

    /// All of it again (the Developer screen).
    func restart() {
        film.rewind()
        returning = false
        step = .language
    }
}
