import SwiftUI

/// The way on, held at the bottom: the steps as dots, the current one drawn out in the accent, and
/// under them Back, from the second step on, beside Continue (or Finish).
struct OnboardingButtons: View {
    let step: OnboardingStep
    let loading: Bool
    let back: () -> Void
    let next: () -> Void
    @Environment(\.palette) private var p

    var body: some View {
        VStack(spacing: 14) {
            HStack(spacing: 8) {
                ForEach(OnboardingStep.allCases) { each in
                    Capsule()
                        .fill(each == step ? p.accent : Color.primary.opacity(0.18))
                        .frame(width: each == step ? 22 : 7, height: 7)
                }
            }
            .accessibilityElement()
            .accessibilityLabel("\(step.rawValue + 1) / \(OnboardingStep.allCases.count)")
            HStack(spacing: 10) {
                if step != .language {
                    Button(action: back) {
                        Text(tr("back"))
                            .homeFont(17, urdu: 19, .semibold, relativeTo: .headline)
                            .foregroundStyle(Color.primary)
                            .frame(maxWidth: .infinity, minHeight: 54)
                            .background(HomeStyle.card, in: .capsule)
                    }
                    .transition(.opacity)
                }
                Button(action: next) {
                    ZStack {
                        Text(tr(step == .theme ? "finish" : "continueText")).opacity(loading ? 0 : 1)
                        if loading { ProgressView().tint(.white) }
                    }
                    .homeFont(17, urdu: 19, .semibold, relativeTo: .headline)
                    .foregroundStyle(.white)
                    .frame(maxWidth: .infinity, minHeight: 54)
                    .background(p.accent, in: .capsule)
                }
            }
            .buttonStyle(.plain)
            .disabled(loading)
        }
        .animation(.smooth(duration: 0.35), value: step)
        .frame(maxWidth: 640)
        .padding(.horizontal, 20)
        .padding(.top, 10)
        .frame(maxWidth: .infinity)
    }
}
