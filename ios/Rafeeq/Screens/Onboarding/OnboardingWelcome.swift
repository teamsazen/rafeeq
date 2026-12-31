import SwiftUI

/// The first thing anyone sees, once: the icon springs up with a glow, the store name and a
/// line on the app rise in after it, and then what the app does, in the chosen design. The jali
/// has the app's calligraphy in gold instead, over the wall that the screen draws behind its steps.
struct OnboardingWelcome: View {
    let current: Bool
    @State private var shown = false
    private let design = OnboardingWelcomeDesign.current

    var body: some View {
        ScrollView {
            VStack(spacing: 0) {
                switch design {
                case .jali:
                    CalligraphyMark(color: WallTone.welcome.accent)
                        .frame(width: 230, height: 170)
                        .padding(.top, 72)
                        .onboardingRise(shown, 0)
                        .accessibilityHidden(true)
                    jaliTitle
                        .padding(.top, 64)
                case .carousel:
                    OnboardingWelcomeIcon(shown: shown)
                        .padding(.top, 60)
                    OnboardingWelcomeTitle(shown: shown, delay: 0.25)
                        .padding(.top, 36)
                    OnboardingFeatureCarousel(active: current && shown)
                        .padding(.horizontal, 12)
                        .padding(.top, 28)
                        .onboardingRise(shown, 0.55)
                case .orbit:
                    OnboardingOrbit(shown: shown, active: current)
                        .padding(.top, 8)
                    OnboardingWelcomeTitle(shown: shown, delay: 0.45)
                        .padding(.top, 8)
                case .marquee:
                    OnboardingWelcomeIcon(shown: shown)
                        .padding(.top, 60)
                    OnboardingWelcomeTitle(shown: shown, delay: 0.25)
                        .padding(.top, 36)
                    OnboardingMarquee(shown: shown, active: current)
                        .padding(.top, 32)
                }
            }
            .frame(maxWidth: 640)
            .frame(maxWidth: .infinity)
            .padding(.bottom, 16)
        }
        .scrollBounceBehavior(.basedOnSize)
        .scrollIndicators(.hidden)
        .task(id: current) {
            guard current, !shown else { return }
            try? await Task.sleep(for: .milliseconds(150))
            shown = true
        }
    }

    private var jaliTitle: some View {
        VStack(spacing: 8) {
            Text(tr("onboardingWelcomeShort"))
                .homeFont(17, urdu: 20, .medium, relativeTo: .headline)
                .foregroundStyle(WallTone.welcome.quiet)
                .onboardingRise(shown, 0.25)
            Text(tr("onboardingStoreName"))
                .homeFont(30, urdu: 32, .bold, relativeTo: .largeTitle)
                .foregroundStyle(WallTone.welcome.ink)
                .onboardingRise(shown, 0.33)
            Text(tr("onboardingWelcomeDescription"))
                .homeFont(17, urdu: 19, relativeTo: .body)
                .lineSpacing(4)
                .foregroundStyle(WallTone.welcome.quiet)
                .onboardingRise(shown, 0.41)
        }
        .multilineTextAlignment(.center)
        .fixedSize(horizontal: false, vertical: true)
        .padding(.horizontal, 24)
        .accessibilityElement(children: .combine)
    }
}
