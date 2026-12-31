import SwiftUI

/// A surah or juz of the 16 line Quran: its number on a star, the name, the page it begins on, and
/// [end], its name in Arabic; the one being read is tinted.
struct SixteenLinePlaceRow<End: View>: View {
    let number: Int
    let title: String
    let page: Int
    let current: Bool
    let open: () -> Void
    @ViewBuilder let end: End
    @Environment(\.palette) private var p

    var body: some View {
        let tone = p.name
        Button(action: open) {
            HStack(spacing: 11) {
                StarNumber(number: number)
                VStack(alignment: .leading, spacing: 1) {
                    Text(title)
                        .homeFont(18, urdu: 21, .semibold, relativeTo: .body)
                        .foregroundStyle(tone.text)
                    Text(tr("sixteenLinePageNumber", localNumber(page)))
                        .homeFont(14, urdu: 16, relativeTo: .subheadline)
                        .foregroundStyle(tone.text.opacity(0.66))
                }
                .lineLimit(1)
                .minimumScaleFactor(0.8)
                .frame(maxWidth: .infinity, alignment: .leading)
                end
            }
            .padding(.leading, 12)
            .padding(.trailing, 16)
            .padding(.vertical, 5)
            .frame(minHeight: 66)
            .contentShape(.rect)
            .accessibilityElement(children: .combine)
        }
        .buttonStyle(HomePress(scale: 0.98))
        .background(current ? NameTone.gold.opacity(0.16) : .clear)
        .accessibilityAddTraits(current ? .isSelected : [])
    }
}
