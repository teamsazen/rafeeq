import Foundation

/// The welcome page's four designs. People see the jali; the Developer screen can show the
/// others at any time.
enum OnboardingWelcomeDesign: String, CaseIterable, Identifiable {
    /// The app's calligraphy in gold on a dark green wall, light moving over it through a carved screen.
    case jali
    /// The icon and title, then a card at a time of what the app does, moving on by itself.
    case carousel
    /// The icon in the middle of a slow ring of what the app does, one picked out at a time.
    case orbit
    /// The icon and title over rows of everything the app does, drifting past.
    case marquee

    static let key = "onboardingWelcomeDesign"

    var id: String { rawValue }

    var name: String {
        switch self {
        case .jali: "Jali"
        case .carousel: "Carousel"
        case .orbit: "Orbit"
        case .marquee: "Marquee"
        }
    }

    static var current: OnboardingWelcomeDesign {
        UserDefaults.standard.string(forKey: key).flatMap(Self.init(rawValue:)) ?? .jali
    }
}
