import SwiftUI

/// One icon to choose, its name under it; the chosen one ringed and ticked.
struct AppIconTile: View {
    let icon: AppIconChoice
    let selected: Bool
    let action: () -> Void
    @Environment(\.palette) private var p
    @Environment(\.accessibilityReduceMotion) private var still

    var body: some View {
        Button(action: action) {
            VStack(spacing: 6) {
                Image(icon.picture)
                    .resizable()
                    .frame(width: 68, height: 68)
                    .clipShape(.rect(cornerRadius: 16, style: .continuous))
                    .overlay { RoundedRectangle(cornerRadius: 16, style: .continuous).strokeBorder(Color.primary.opacity(0.14), lineWidth: 0.5) }
                    .padding(6)
                    .overlay {
                        RoundedRectangle(cornerRadius: 22, style: .continuous)
                            .strokeBorder(p.accent, lineWidth: 2.5)
                            .scaleEffect(selected ? 1 : 0.9)
                            .opacity(selected ? 1 : 0)
                    }
                    .overlay(alignment: .bottomTrailing) {
                        Image(systemName: "checkmark.circle.fill")
                            .font(.system(size: 24))
                            .symbolRenderingMode(.palette)
                            .foregroundStyle(p.checkForeground, p.accent)
                            .scaleEffect(selected ? 1 : 0.01)
                            .opacity(selected ? 1 : 0)
                    }
                Text(tr(icon.titleKey))
                    .homeFont(14, urdu: 17, selected ? .semibold : .regular, relativeTo: .footnote)
                    .foregroundStyle(Color.primary)
                    .lineLimit(1)
                    .minimumScaleFactor(0.8)
            }
            .frame(maxWidth: .infinity)
            .contentShape(.rect)
            .animation(still ? nil : .spring(response: 0.35, dampingFraction: 0.6), value: selected)
        }
        .buttonStyle(.plain)
        .accessibilityElement(children: .ignore)
        .accessibilityLabel(tr(icon.titleKey))
        .accessibilityAddTraits(selected ? [.isButton, .isSelected] : .isButton)
    }
}
