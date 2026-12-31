import RafeeqCore
import SwiftUI

/// Where prayer times are worked out for: the phone's own position, ticked once it is in use,
/// or a country and city chosen in the location sheet.
struct OnboardingLocationRows: View {
    let locating: Bool
    let automatic: () -> Void
    let manual: () -> Void

    var body: some View {
        let location = RafeeqCore.Settings.shared.location
        let isManual = location?.source == "manual"
        VStack(spacing: HomeStyle.gap) {
            OnboardingLocationCard(
                symbol: "location.fill", title: tr("allowLocation"),
                about: location.flatMap { isManual ? nil : $0.city } ?? tr("allowLocationDescription"),
                chosen: location != nil && !isManual, busy: locating, action: automatic
            )
            OnboardingLocationCard(
                symbol: "map.fill", title: tr("manualLocation"),
                about: location.flatMap { isManual ? [$0.city, $0.country].compactMap { $0 }.joined(separator: ", ") : nil } ?? tr("manualLocationDescription"),
                chosen: isManual, busy: false, action: manual
            )
        }
    }
}

private struct OnboardingLocationCard: View {
    let symbol, title, about: String
    let chosen, busy: Bool
    let action: () -> Void
    @Environment(\.palette) private var p

    var body: some View {
        Button(action: action) {
            HStack(spacing: 14) {
                Image(systemName: symbol)
                    .font(.system(size: 18, weight: .semibold))
                    .foregroundStyle(p.accent)
                    .frame(width: 42, height: 42)
                    .background(p.accent.opacity(0.12), in: .circle)
                VStack(alignment: .leading, spacing: 3) {
                    Text(title).homeFont(17, urdu: 19, .semibold, relativeTo: .body).foregroundStyle(Color.primary)
                    Text(about).homeFont(14.5, urdu: 16, relativeTo: .subheadline).foregroundStyle(Color.secondary)
                }
                .multilineTextAlignment(.leading)
                .frame(maxWidth: .infinity, alignment: .leading)
                if busy { ProgressView() } else { OnboardingChoiceMark(chosen: chosen) }
            }
            .padding(EdgeInsets(top: 12, leading: 16, bottom: 12, trailing: 18))
            .frame(minHeight: 80)
            .onboardingChoice(chosen, accent: p.accent)
        }
        .buttonStyle(.plain)
    }
}
