import RafeeqCore
import SwiftUI

/// What to read: each dhikr in Arabic with its name and how many make a round.
struct TasbihDhikrSheet: View {
    @State private var store = TasbihStore.shared
    @Environment(\.dismiss) private var dismiss
    @Environment(\.palette) private var p

    var body: some View {
        NavigationStack {
            List(TasbihDhikr.allCases, id: \.self) { dhikr in
                Button {
                    store.choose(dhikr)
                    dismiss()
                } label: { row(dhikr) }
                    .listRowBackground(dhikr == store.dhikr ? AnyView(HomeStyle.card.overlay(p.accent.opacity(0.12))) : AnyView(HomeStyle.card))
                    .accessibilityAddTraits(dhikr == store.dhikr ? .isSelected : [])
            }
            .settingsPageTitle(tr("tasbihChoose"), large: false)
            .toolbar { ToolbarItem(placement: .confirmationAction) { Button(tr("done")) { dismiss() } } }
        }
        .haptic(.selection, trigger: store.dhikr)
        .presentationDetents([.large])
        .presentationDragIndicator(.visible)
        .followsAppSettings()
    }

    private func row(_ dhikr: TasbihDhikr) -> some View {
        HStack(spacing: 12) {
            VStack(alignment: .leading, spacing: 3) {
                Text(tr("dhikr_\(dhikr.rawValue)")).homeFont(17, urdu: 19, .semibold, relativeTo: .body).foregroundStyle(Color.primary)
                Text(round(dhikr)).homeFont(14, urdu: 15, relativeTo: .subheadline).foregroundStyle(Color.secondary)
            }
            Spacer(minLength: 8)
            if dhikr.hasGoal, let phrase = TasbihPhrase(rawValue: dhikr.rawValue) {
                Text(verbatim: phrase.arabic)
                    .font(AppFont.khatt(23))
                    .foregroundStyle(Color.primary)
                    .multilineTextAlignment(.trailing)
                    .lineLimit(2)
                    .minimumScaleFactor(0.7)
            }
        }
        .frame(minHeight: 50)
        .contentShape(.rect)
    }

    private func round(_ dhikr: TasbihDhikr) -> String {
        switch dhikr {
        case .free: tr("dhikrMeaning_free")
        case .fatimah: tr("tasbihFatimahSets", localNumber(33), localNumber(33), localNumber(34))
        default: tr("tasbihTimes", localNumber(store.goal(of: dhikr)))
        }
    }
}
