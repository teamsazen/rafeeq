import RafeeqCore
import SwiftUI

/// A name's page, as the opening pages of an old Quran: cream paper inside a braid of green and
/// gold. The same card is on the name's screen and in the picture that is shared, so it carries
/// the app's logo and name.
struct NamePage: View {
    let item: AsmaName
    var corner: CGFloat = 32
    @Environment(\.palette) private var p
    @Environment(\.appLanguage) private var language

    var body: some View {
        let tone = p.name
        let urdu = language == .urdu
        VStack(spacing: 0) {
            Text(numberTitle(item.number))
                .homeFont(14, urdu: 18, .semibold, relativeTo: .subheadline)
                .foregroundStyle(tone.label)
                .lineLimit(1)
            GeometryReader { geo in
                NameInk(name: item.name, largest: 150)
                    .fill(tone.ink)
                    .frame(height: geo.size.height * 0.56)
                    .frame(maxHeight: .infinity)
            }
            Text(item.transliteration)
                .font(.system(size: 28, weight: .bold))
                .foregroundStyle(tone.text)
                .lineLimit(2)
                .minimumScaleFactor(0.7)
                .fixedSize(horizontal: false, vertical: true)
            Text(item.meaning(urdu: urdu))
                .homeFont(18, urdu: 23, relativeTo: .body)
                .foregroundStyle(tone.text.opacity(0.74))
                .fixedSize(horizontal: false, vertical: true)
                .padding(.top, urdu ? 8 : 3)
            if !urdu {
                Text(item.about)
                    .homeFont(14, urdu: 14, relativeTo: .subheadline)
                    .foregroundStyle(tone.text.opacity(0.6))
                    .fixedSize(horizontal: false, vertical: true)
                    .padding(.top, 10)
            }
            // The app, in the corner its language reads from.
            HStack(spacing: 10) {
                AppLogo(size: 36, corner: 9)
                // The two lines together stand no taller than the icon.
                VStack(alignment: .leading, spacing: urdu ? 1 : 0) {
                    Text(tr("appTitle"))
                        .homeFont(15, urdu: 15, .bold, relativeTo: .headline)
                        .foregroundStyle(tone.text)
                    Text(tr("cardAppLine"))
                        .homeFont(12, urdu: 12, relativeTo: .caption)
                        .foregroundStyle(tone.text.opacity(0.6))
                }
                .lineLimit(1)
                .offset(y: urdu ? 1.5 : 0)
            }
            .frame(maxWidth: .infinity, alignment: .leading)
            .padding(.top, 20)
        }
        .multilineTextAlignment(.center)
        // Very large text would leave the name itself no room.
        .dynamicTypeSize(...DynamicTypeSize.xLarge)
        .padding(.horizontal, 46)
        .padding(.top, 52)
        .padding(.bottom, 46)
        .frame(maxWidth: .infinity, maxHeight: .infinity)
        .background { NameBraid(tone: tone) }
        .background(tone.paper)
        .clipShape(.rect(cornerRadius: corner, style: .continuous))
        .accessibilityElement(children: .combine)
    }
}

/// The braid round a page, over the whole of it.
struct NameBraid: View {
    let tone: NameTone
    var edge: CGFloat = 24
    var band: CGFloat = 15
    /// What it is written on inside, unless the braid is drawn on a page.
    var paper: Color?

    var body: some View {
        Canvas { context, size in
            context.withCGContext { Braid(edge: edge, band: band, paper: paper).draw($0, size: size, tone: tone) }
        }
        .accessibilityHidden(true)
    }
}
