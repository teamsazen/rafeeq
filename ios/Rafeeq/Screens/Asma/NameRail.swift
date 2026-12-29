import RafeeqCore
import SwiftUI

/// The list's names in a row under the page, the one open ringed and kept in the middle.
struct NameRail: View {
    let list: [AsmaName]
    let current: Int
    let pick: (Int) -> Void
    @Environment(\.palette) private var p
    @Environment(\.accessibilityReduceMotion) private var still

    var body: some View {
        let tone = p.name
        ScrollViewReader { proxy in
            ScrollView(.horizontal) {
                LazyHStack(spacing: 4) {
                    ForEach(list.indices, id: \.self) { index in
                        Button { pick(index) } label: {
                            NameInk(name: list[index].name, largest: 30)
                                .fill(tone.ink)
                                .frame(width: 44, height: 38)
                                .frame(width: 58, height: 58)
                                .background(tone.paper, in: .rect(cornerRadius: 16, style: .continuous))
                                .overlay { RoundedRectangle(cornerRadius: 16, style: .continuous).strokeBorder(NameTone.gold.opacity(0.53)) }
                                .padding(5)
                                .overlay {
                                    RoundedRectangle(cornerRadius: 21, style: .continuous)
                                        .strokeBorder(p.accent, lineWidth: 2)
                                        .opacity(index == current ? 1 : 0)
                                }
                        }
                        .buttonStyle(HomePress(scale: 0.92))
                        .accessibilityLabel(list[index].transliteration)
                        .accessibilityAddTraits(index == current ? .isSelected : [])
                    }
                }
                .padding(.horizontal, HomeStyle.side - 5)
            }
            .scrollIndicators(.hidden)
            .frame(height: 68)
            .onAppear { proxy.scrollTo(current, anchor: .center) }
            .onChange(of: current) { old, new in
                withAnimation(still || abs(new - old) > 12 ? nil : .smooth(duration: 0.4)) { proxy.scrollTo(new, anchor: .center) }
            }
            .animation(.smooth(duration: 0.2), value: current)
        }
    }
}
