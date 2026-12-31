import SwiftUI

/// A count on a plain card, under its large icon.
struct InsightsCountTile: View {
    let title: String
    let count: Int
    let symbol: String
    let color: UInt32
    @Environment(\.palette) private var p

    var body: some View {
        VStack(alignment: .leading, spacing: 1) {
            Image(systemName: symbol)
                .font(.system(size: 27, weight: .medium))
                .foregroundStyle(p.dark ? Color(hex: color).mix(.white, 0.35) : Color(hex: color))
                .frame(height: 32)
                .padding(.bottom, 9)
            Text(localNumber(count))
                .font(.system(size: 26, weight: .bold))
                .monospacedDigit()
            Text(title)
                .homeFont(15, urdu: 17, relativeTo: .subheadline)
                .foregroundStyle(Color.secondary)
        }
        .lineLimit(1)
        .minimumScaleFactor(0.75)
        .frame(maxWidth: .infinity, alignment: .leading)
        .padding(.horizontal, 16)
        .padding(.vertical, 15)
        .homeCard()
        .accessibilityElement(children: .combine)
    }
}
