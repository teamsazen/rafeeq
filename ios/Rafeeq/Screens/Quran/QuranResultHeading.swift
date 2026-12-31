import SwiftUI

/// Over a kind of search results in the Quran's lists: its name and how many there are.
struct QuranResultHeading: View {
    let title: String
    var count: Int?
    @Environment(\.palette) private var p

    var body: some View {
        HStack(spacing: 8) {
            Text(title).foregroundStyle(Color.secondary)
            if let count { Text(localNumber(count)).foregroundStyle(p.accent) }
        }
        .homeFont(14, urdu: 17, .semibold, relativeTo: .subheadline)
        .frame(maxWidth: .infinity, alignment: .leading)
        .padding(.horizontal, 8)
        .padding(.top, 14)
        .padding(.bottom, 8)
        .accessibilityAddTraits(.isHeader)
    }
}
