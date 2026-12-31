import RafeeqCore
import SwiftUI

/// A prayer reminder as it will arrive, on a card of its own.
struct OnboardingNotificationBanner: View {
    @Environment(\.appLanguage) private var language

    var body: some View {
        HStack(alignment: .top, spacing: 12) {
            AppLogo(size: 40, corner: 9)
            VStack(alignment: .leading, spacing: 2) {
                HStack(alignment: .firstTextBaseline) {
                    Text(tr("onboardingNotificationTitle"))
                        .settingsFont(.subheadline)
                        .bold()
                        .lineLimit(1)
                    Spacer(minLength: 8)
                    Text(formatTime(.now(), .twelveHour, rtl: language.rtl))
                        .settingsFont(.footnote)
                        .foregroundStyle(Color.secondary)
                }
                Text(tr("onboardingNotificationBody"))
                    .settingsFont(.subheadline)
                    .foregroundStyle(Color.primary.opacity(0.85))
            }
        }
        .padding(14)
        .homeCard()
        .accessibilityElement(children: .combine)
    }
}
