import RafeeqCore
import SwiftUI

/// One of the ayah end marks, drawn as the reader draws it, to choose with a tap.
struct AyahEndChoice: View {
    let end: AyahEnd
    let selected: Bool
    let choose: () -> Void
    @Environment(\.palette) private var p

    var body: some View {
        let shape = RoundedRectangle(cornerRadius: 12, style: .continuous)
        Button(action: choose) {
            VStack(spacing: 2) {
                TextFlow(words: [], size: 30, color: .primary, style: .ayah, end: FlowEnd(number: 7, signs: "\u{08D6}", style: end))
                Text(tr(end == .book ? "ayahEndBook" : "ayahEndFlower"))
                    .settingsFont(.footnote)
                    .foregroundStyle(selected ? p.accent : .secondary)
            }
            .padding(.vertical, 10)
            .frame(maxWidth: .infinity)
            .background(shape.fill(p.accent.opacity(selected ? 0.1 : 0)))
            .overlay(shape.strokeBorder(selected ? p.accent : Color(uiColor: .separator), lineWidth: selected ? 1.5 : 1))
            .contentShape(shape)
        }
        .buttonStyle(.plain)
        .accessibilityElement(children: .ignore)
        .accessibilityLabel(tr(end == .book ? "ayahEndBook" : "ayahEndFlower"))
        .accessibilityAddTraits(selected ? [.isButton, .isSelected] : .isButton)
    }
}
