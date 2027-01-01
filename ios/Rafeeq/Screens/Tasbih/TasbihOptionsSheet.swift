import RafeeqCore
import SwiftUI

/// The tasbih's own settings: how many make a round, the beads, which way they hang, and their feel.
struct TasbihOptionsSheet: View {
    @State private var store = TasbihStore.shared
    @State private var own = ""
    @FocusState private var typing: Bool
    @Environment(\.dismiss) private var dismiss
    @Environment(\.palette) private var p

    var body: some View {
        NavigationStack {
            List {
                if store.dhikr.hasGoal { goal }
                Section {
                    LazyVGrid(columns: Array(repeating: GridItem(.flexible(), spacing: 4), count: 5), spacing: 14) {
                        ForEach(BeadStone.allCases) { bead($0) }
                    }
                    .padding(.vertical, 8)
                } header: { SettingsSectionHeader(title: tr("tasbihBeads")) }
                Section {
                    Picker(tr("tasbihDirection"), selection: Binding { store.vertical } set: { store.setVertical($0) }) {
                        Text(tr("tasbihAcross")).tag(false)
                        Text(tr("tasbihDown")).tag(true)
                    }
                    .pickerStyle(.segmented)
                    .listRowBackground(Color.clear)
                    .listRowInsets(EdgeInsets())
                } header: { SettingsSectionHeader(title: tr("tasbihDirection")) }
                if Haptics.available {
                    Section {
                        Toggle(isOn: Binding { store.haptics } set: { store.setHaptics($0) }) { Text(tr("tasbihFeel")).settingsFont(.body) }
                    } footer: { Text(tr("tasbihFeelNote")).settingsFont(.footnote) }
                }
            }
            .settingsPageTitle(tr("tasbihOptions"), large: false)
            .toolbar { ToolbarItem(placement: .confirmationAction) { Button(tr("done")) { dismiss() } } }
        }
        .haptic(.selection, trigger: store.stone)
        .presentationDetents([.medium, .large])
        .presentationDragIndicator(.visible)
        .followsAppSettings()
        .onAppear { if ![33, 100].contains(store.goal) { own = String(store.goal) } }
        .onChange(of: own) { if let goal = Int(own), goal > 0 { store.setGoal(goal) } }
    }

    private var goal: some View {
        Section {
            HStack(spacing: 8) {
                ForEach([33, 100], id: \.self) { count in
                    Button {
                        typing = false
                        own = ""
                        store.setGoal(count)
                    } label: { chip(chosen: own.isEmpty && store.goal == count) { Text(verbatim: localNumber(count)) } }
                        .buttonStyle(.plain)
                }
                chip(chosen: !own.isEmpty) {
                    TextField(tr("tasbihOwn"), text: $own)
                        .keyboardType(.numberPad)
                        .multilineTextAlignment(.center)
                        .focused($typing)
                        .onChange(of: own) { own = String(own.filter(\.isASCII).filter(\.isNumber).prefix(4)) }
                }
            }
            .listRowBackground(Color.clear)
            .listRowInsets(EdgeInsets())
        } header: { SettingsSectionHeader(title: tr("tasbihGoal")) }
    }

    private func chip(chosen: Bool, @ViewBuilder _ content: () -> some View) -> some View {
        content()
            .homeFont(17, urdu: 18, .semibold, relativeTo: .body)
            .monospacedDigit()
            .foregroundStyle(chosen ? p.checkForeground : Color.primary)
            .frame(maxWidth: .infinity)
            .frame(height: 48)
            .background(chosen ? p.accent : HomeStyle.card, in: .capsule)
            .contentShape(.capsule)
    }

    private func bead(_ stone: BeadStone) -> some View {
        let chosen = store.stone == stone
        return Button { store.choose(stone) } label: {
            VStack(spacing: 6) {
                Group {
                    if let set = BeadBox.set(stone) { Image(decorative: set.images[0], scale: 1).resizable() }
                }
                .frame(width: 42, height: 42)
                .padding(5)
                .overlay { Circle().strokeBorder(p.accent, lineWidth: 2.5).opacity(chosen ? 1 : 0) }
                Text(tr(stone.nameKey)).homeFont(12, urdu: 13, chosen ? .semibold : .regular, relativeTo: .caption).lineLimit(1).minimumScaleFactor(0.7)
            }
            .foregroundStyle(Color.primary)
            .contentShape(.rect)
        }
        .buttonStyle(.plain)
        .accessibilityAddTraits(chosen ? .isSelected : [])
    }
}
