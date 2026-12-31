/// The steps after the film, in order.
enum OnboardingStep: Int, CaseIterable, Identifiable {
    case language, notifications, location, theme

    var id: Int { rawValue }
}
