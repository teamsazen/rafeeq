import SwiftUI

/// One step: its title, a line on what it is for, and its cards, scrolling when they need the room.
struct OnboardingPage<Content: View>: View {
    let title: String
    let subtitle: String
    @ViewBuilder let content: () -> Content

    var body: some View {
        ScrollView {
            VStack(alignment: .leading, spacing: HomeStyle.gap) {
                VStack(alignment: .leading, spacing: 4) {
                    Text(title)
                        .homeFont(28, urdu: 30, .bold, relativeTo: .title)
                        .foregroundStyle(Color.primary)
                        .accessibilityAddTraits(.isHeader)
                    Text(subtitle)
                        .homeFont(16, urdu: 18, relativeTo: .callout)
                        .foregroundStyle(Color.secondary)
                }
                .padding(.horizontal, 12)
                .padding(.bottom, 12)
                content()
            }
            .frame(maxWidth: .infinity, alignment: .leading)
            .padding(EdgeInsets(top: 28, leading: HomeStyle.side, bottom: 16, trailing: HomeStyle.side))
            .frame(maxWidth: 640)
            .frame(maxWidth: .infinity)
        }
        .scrollBounceBehavior(.basedOnSize)
    }
}
