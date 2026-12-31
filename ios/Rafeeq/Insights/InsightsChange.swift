import SwiftUI

/// How [now] stands against [before]: up or down by how much, in green or orange, or the same.
struct InsightsChange: View {
    let now: Int
    let before: Int
    /// On the lattice's dark green.
    var onDark = false
    @Environment(\.palette) private var p

    var body: some View {
        let difference = now - before
        let symbol = difference > 0 ? "arrow.up.right" : difference < 0 ? "arrow.down.right" : "equal"
        let dark = onDark || p.dark
        let tint: Color = difference > 0 ? Color(hex: dark ? 0x7ED99A : 0x1F8A4C) : difference < 0 ? Color(hex: dark ? 0xFFB36B : 0xC25E00) : onDark ? HomeStyle.cream : .secondary
        Label {
            Text(difference == 0 ? tr("insightsSame") : durationText(abs(difference)))
                .monospacedDigit()
        } icon: {
            Image(systemName: symbol)
        }
        .settingsFont(.footnote)
        .bold()
        .foregroundStyle(tint)
        .labelStyle(InsightsChangeLabelStyle())
    }
}
