import RafeeqCore
import SwiftUI

extension BismillahStyle {
    /// How tall each hand stands over a surah, so that all four look the same size.
    var height: CGFloat {
        switch self {
        case .thuluth: 66
        case .long: 44
        case .nastaleeq: 86
        case .script: 48
        }
    }

    var title: String {
        switch self {
        case .thuluth: "bismillahThuluth"
        case .long: "bismillahLong"
        case .nastaleeq: "bismillahNastaleeq"
        case .script: "bismillahScript"
        }
    }
}

/// The bismillah over a surah, in the hand chosen; holding it opens the choice of them.
struct SurahBismillah: View {
    let choose: () -> Void
    @Environment(\.palette) private var p
    @State private var held = 0

    var body: some View {
        let style = RafeeqCore.Settings.shared.quranView.bismillah
        ZStack {
            BismillahShape(style: style).fill(p.name.ink)
                .frame(height: style.height)
                .id(style)
                .transition(.opacity)
        }
        .animation(.easeOut(duration: 0.24), value: style)
        .padding(.horizontal, 16)
        .padding(.top, 22)
        .padding(.bottom, 16)
        .frame(maxWidth: .infinity)
        .contentShape(.rect)
        .onLongPressGesture(minimumDuration: 0.45) {
            held += 1
            choose()
        }
        .haptic(.impact(weight: .medium), trigger: held)
        .accessibilityElement()
        .accessibilityLabel(tr("bismillah"))
        .accessibilityAction(named: tr("bismillahStyle"), choose)
    }
}

/// The hands the bismillah can be written in, changed behind the sheet at a tap.
struct BismillahSheet: View {
    @Environment(\.dismiss) private var dismiss
    @State private var height: CGFloat = 460

    var body: some View {
        VStack(spacing: 16) {
            HStack {
                Text(tr("bismillahStyle")).homeFont(20, urdu: 25, .bold, relativeTo: .title3).lineLimit(1).accessibilityAddTraits(.isHeader)
                Spacer()
                Button { dismiss() } label: {
                    Image(systemName: "xmark").font(.system(size: 13, weight: .bold)).foregroundStyle(.secondary)
                        .frame(width: 32, height: 32).background(HomeStyle.track, in: .circle).contentShape(.circle.inset(by: -6))
                }
                .buttonStyle(HomePress(scale: 0.9))
                .accessibilityLabel(tr("shareClose"))
            }
            .padding(.horizontal, 4)
            BismillahChoices()
        }
        .padding(.horizontal, 16)
        .padding(.top, 22)
        .padding(.bottom, 12)
        .dynamicTypeSize(...DynamicTypeSize.xxLarge)
        .fixedSize(horizontal: false, vertical: true)
        .onGeometryChange(for: CGFloat.self) { $0.size.height } action: { height = $0 }
        .frame(maxHeight: .infinity, alignment: .top)
        .presentationDetents([.height(height)])
        .presentationDragIndicator(.visible)
        .presentationBackground(HomeStyle.card)
        .blursBehind()
    }
}

/// The bismillah in every hand, one under the other; also in the view settings.
struct BismillahChoices: View {
    @Environment(\.palette) private var p

    var body: some View {
        let settings = RafeeqCore.Settings.shared
        let chosen = settings.quranView.bismillah
        VStack(spacing: 8) {
            ForEach(BismillahStyle.allCases, id: \.self) { hand in
                let on = chosen == hand
                let shape = RoundedRectangle(cornerRadius: 18, style: .continuous)
                Button {
                    var view = settings.quranView
                    view.bismillah = hand
                    settings.setQuranView(view)
                } label: {
                    HStack(spacing: 0) {
                        Text(tr(hand.title))
                            .homeFont(15, urdu: 19, .medium, relativeTo: .subheadline)
                            .foregroundStyle(on ? p.accent : .secondary)
                            .lineLimit(1)
                            .minimumScaleFactor(0.7)
                            .frame(width: 88, alignment: .leading)
                        BismillahShape(style: hand).fill(on ? p.name.ink : Color.primary.opacity(0.8))
                            .frame(height: hand.height * 0.78)
                            .frame(maxWidth: .infinity)
                    }
                    .padding(.horizontal, 16)
                    .frame(height: 84)
                    .background(p.accent.opacity(on ? 0.08 : 0), in: shape)
                    .overlay(shape.strokeBorder(on ? p.accent : Color(uiColor: .separator), lineWidth: on ? 1.5 : 1))
                    .contentShape(shape)
                }
                .buttonStyle(HomePress(scale: 0.98))
                .accessibilityElement(children: .ignore)
                .accessibilityLabel(tr(hand.title))
                .accessibilityAddTraits(on ? [.isButton, .isSelected] : .isButton)
            }
        }
        .animation(.easeOut(duration: 0.2), value: chosen)
        .haptic(.selection, trigger: chosen)
    }
}
