import SwiftUI

/// The thirty juz as round numbers in a row; the one of the page being read is filled and in view.
struct JuzStrip: View {
    let current: Int
    let pick: (Int) -> Void
    @Environment(\.palette) private var p

    var body: some View {
        ScrollViewReader { proxy in
            ScrollView(.horizontal) {
                HStack(spacing: 6) {
                    ForEach(1...30, id: \.self) { juz in
                        let on = juz == current
                        Button { pick(juz) } label: {
                            Text(verbatim: localNumber(juz))
                                .font(.system(size: 16, weight: .semibold))
                                .monospacedDigit()
                                .foregroundStyle(on ? p.checkForeground : Color.primary)
                                .frame(width: 46, height: 46)
                                .background(on ? p.accent : HomeStyle.card, in: .circle)
                                .contentShape(.circle)
                        }
                        .buttonStyle(HomePress(scale: 0.9))
                        .accessibilityLabel("\(tr("juz")) \(localNumber(juz))")
                        .accessibilityAddTraits(on ? .isSelected : [])
                    }
                }
                .padding(.horizontal, HomeStyle.side)
            }
            .scrollIndicators(.hidden)
            .onAppear { proxy.scrollTo(current, anchor: .center) }
            .onChange(of: current) { proxy.scrollTo(current, anchor: .center) }
        }
        .frame(maxWidth: HomeStyle.width + 2 * HomeStyle.side)
        .frame(maxWidth: .infinity)
    }
}
