import SwiftUI

/// The round tick at the end of a choice.
struct OnboardingChoiceMark: View {
    let chosen: Bool
    @Environment(\.palette) private var p

    var body: some View {
        Image(systemName: chosen ? "checkmark.circle.fill" : "circle")
            .font(.system(size: 25))
            .foregroundStyle(chosen ? p.accent : Color(uiColor: .tertiaryLabel))
            .contentTransition(.symbolEffect(.replace))
    }
}

extension View {
    /// A card that is one of a few choices, ringed when it is the one chosen.
    func onboardingChoice(_ chosen: Bool, accent: Color) -> some View {
        homeCard()
            .overlay { RoundedRectangle(cornerRadius: HomeStyle.corner, style: .continuous).strokeBorder(accent.opacity(chosen ? 1 : 0), lineWidth: 2.5) }
            .accessibilityElement(children: .combine)
            .accessibilityAddTraits(chosen ? [.isButton, .isSelected] : .isButton)
    }
}
