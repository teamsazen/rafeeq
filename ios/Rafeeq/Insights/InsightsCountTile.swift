import SwiftUI

/// A count on a card that fades into its colour.
struct InsightsCountTile: View {
    let title: String
    let count: Int
    let symbol: String
    let art: PictureCardArt
    @Environment(\.palette) private var p

    var body: some View {
        VStack(alignment: .leading, spacing: 4) {
            HStack(alignment: .top) {
                Text(localNumber(count))
                    .font(.system(.title, weight: .bold))
                    .monospacedDigit()
                Spacer(minLength: 8)
                Image(systemName: symbol)
                    .font(.system(size: 19))
                    .foregroundStyle(art.ink(p.dark))
            }
            Text(title)
                .homeFont(15, urdu: 17, relativeTo: .subheadline)
                .foregroundStyle(Color.secondary)
        }
        .lineLimit(1)
        .minimumScaleFactor(0.75)
        .padding(16)
        .background(LinearGradient(stops: [.init(color: art.tint(p.dark).opacity(0), location: 0.2), .init(color: art.tint(p.dark), location: 1)], startPoint: .top, endPoint: .bottom))
        .homeCard()
        .accessibilityElement(children: .combine)
    }
}
