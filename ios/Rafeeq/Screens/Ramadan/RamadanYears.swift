import RafeeqCore
import SwiftUI

/// The years side by side, the chosen one in the middle.
struct RamadanYears: View {
    let year: Int
    let width: CGFloat
    let choose: (Int) -> Void
    @ScaledMetric(relativeTo: .subheadline) private var pill: CGFloat = 64
    @Environment(\.accessibilityReduceMotion) private var still

    var body: some View {
        ScrollViewReader { scroll in strip(scroll) }
            .frame(height: 44)
    }

    private func strip(_ scroll: ScrollViewProxy) -> some View {
        ScrollView(.horizontal) {
            LazyHStack(spacing: 6) {
                ForEach(RamadanMonth.years, id: \.self) { of in
                    Button { choose(of) } label: {
                        Text(verbatim: localNumber(of))
                            .font(.system(size: pill * 0.235, weight: .semibold))
                            .monospacedDigit()
                            .foregroundStyle(of == year ? Color(hex: 0x2B1450) : .white)
                            .frame(width: pill, height: 36)
                            .background(.white.opacity(of == year ? 1 : 0.17), in: .capsule)
                            // Tall enough for a finger, the pill itself a little less.
                            .frame(height: 44)
                            .contentShape(.rect)
                    }
                    .buttonStyle(HomePress(scale: 0.94))
                    .accessibilityAddTraits(of == year ? .isSelected : [])
                }
            }
            .padding(.horizontal, max(0, (width - pill) / 2))
        }
        .scrollIndicators(.hidden)
        .onAppear { scroll.scrollTo(year, anchor: .center) }
        .onChange(of: year) { old, new in
            // Far off, it goes there at once.
            withAnimation(still || abs(new - old) > 12 ? nil : .smooth(duration: 0.35)) { scroll.scrollTo(new, anchor: .center) }
        }
    }
}

/// Every Ramadan with its days, open at the chosen one.
struct RamadanYearsSheet: View {
    let year, coming: Int
    /// Whether the chosen one is on now.
    let on: Bool
    let choose: (Int) -> Void
    @Environment(\.dismiss) private var dismiss
    @Environment(\.appLanguage) private var language
    @Environment(\.palette) private var p
    @ScaledMetric(relativeTo: .headline) private var figures: CGFloat = 54

    var body: some View {
        let dates = DateWords(language)
        NavigationStack {
            ScrollViewReader { scroll in
                List(RamadanMonth.years, id: \.self) { of in
                    Button {
                        dismiss()
                        choose(of)
                    } label: { row(of, dates) }
                        .listRowBackground(of == year ? AnyView(HomeStyle.card.overlay(p.accent.opacity(0.12))) : AnyView(HomeStyle.card))
                        .accessibilityAddTraits(of == year ? .isSelected : [])
                }
                .onAppear { scroll.scrollTo(year, anchor: .center) }
            }
            .settingsPageTitle(tr("ramadanEvery"), large: false)
            .toolbar { ToolbarItem(placement: .confirmationAction) { Button(tr("done")) { dismiss() } } }
        }
        .presentationDetents([.medium, .large])
        .presentationDragIndicator(.visible)
        .followsAppSettings()
    }

    private func row(_ of: Int, _ dates: DateWords) -> some View {
        let past = of < coming
        return HStack(spacing: 8) {
            Text(verbatim: localNumber(of))
                .font(.headline)
                .monospacedDigit()
                .foregroundStyle(past ? Color.secondary : p.accent)
                .frame(width: figures, alignment: .leading)
            if let month = RamadanMonth(of) {
                Text(verbatim: dates.span(month.first, month.last))
                    .homeFont(15, urdu: 16, relativeTo: .subheadline)
                    .foregroundStyle(past ? Color.secondary : Color.primary)
                    .lineLimit(1)
                    .minimumScaleFactor(0.75)
            }
            Spacer(minLength: 0)
            if of == coming {
                Text(on && of == year ? tr("homeNow").capitalized : tr("ramadanComing"))
                    .homeFont(13, urdu: 15, .semibold, relativeTo: .footnote)
                    .foregroundStyle(p.checkForeground)
                    .padding(.horizontal, 10)
                    .padding(.vertical, 4)
                    .background(p.accent, in: .capsule)
            }
        }
        .frame(minHeight: 34)
    }
}
