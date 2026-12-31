import SwiftUI

/// A time in Prayer Times: its icon and name, the time, and its reminder's bell (filled in the
/// app's colour when on). The time in now stands on the app's colour.
struct PrayerTimeRow: View {
    let icon: Glyph
    let name: String
    let time: String
    /// Its reminder is on.
    let bell: Bool
    let on: Bool
    let action: () -> Void
    @Environment(\.palette) private var p

    var body: some View {
        let ink: Color = on ? p.checkForeground : .primary
        Button(action: action) {
            HStack(spacing: 12) {
                Icon(icon, on ? ink : p.accent, 21).frame(width: 24)
                Text(name)
                    .homeFont(17, urdu: 19, .semibold, relativeTo: .body)
                if on {
                    Text(tr("homeNow"))
                        .homeFont(14, urdu: 15, relativeTo: .footnote)
                        .opacity(0.85)
                }
                Spacer(minLength: 8)
                Text(verbatim: time)
                    .font(.system(.callout, weight: .medium))
                    .monospacedDigit()
                    .minimumScaleFactor(0.8)
                Image(systemName: bell ? "bell.fill" : "bell.slash")
                    .font(.system(size: 16))
                    .foregroundStyle(on ? ink : bell ? p.accent : Color(uiColor: .tertiaryLabel))
                    .frame(width: 22)
                    .accessibilityLabel(tr(bell ? "reminderOn" : "reminderOff"))
            }
            .foregroundStyle(ink)
            .lineLimit(1)
            .frame(minHeight: 28)
            .contentShape(.rect)
        }
        .listRowInsets(EdgeInsets(top: 11, leading: 16, bottom: 11, trailing: 16))
        .listRowBackground(HomeStyle.card.overlay {
            if on { RoundedRectangle(cornerRadius: 17, style: .continuous).fill(p.accent).padding(.horizontal, 6).padding(.vertical, 2) }
        })
    }
}
