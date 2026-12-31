import RafeeqCore
import SwiftUI

/// A language in its own words, whatever the app's is now.
struct OnboardingLanguageCard: View {
    let language: AppLanguage
    let name: String
    let about: String
    @Environment(\.palette) private var p

    var body: some View {
        let chosen = RafeeqCore.Settings.shared.language == language
        Button { AppDirection.setLanguage(language) } label: {
            HStack(spacing: 12) {
                VStack(alignment: .leading, spacing: language.rtl ? 0 : 3) {
                    Text(verbatim: name).homeFont(19, urdu: 23, .semibold, relativeTo: .headline).foregroundStyle(Color.primary)
                    Text(verbatim: about).homeFont(14.5, urdu: 16, relativeTo: .subheadline).foregroundStyle(Color.secondary)
                }
                .lineLimit(1)
                .frame(maxWidth: .infinity, alignment: .leading)
                OnboardingChoiceMark(chosen: chosen)
            }
            .padding(EdgeInsets(top: 8, leading: 20, bottom: 8, trailing: 18))
            .frame(minHeight: 80)
            .onboardingChoice(chosen, accent: p.accent)
        }
        .buttonStyle(.plain)
        .environment(\.appLanguage, language)
        .environment(\.layoutDirection, language.rtl ? .rightToLeft : .leftToRight)
        .haptic(.selection, trigger: chosen)
    }
}
