import SwiftUI

/// Sharing the app: the hadith on guiding to good, and under a line the website's QR code, for a
/// phone beside this one, and Send link. The code draws itself as the card is reached.
struct HomeShareCard: View {
    @Environment(\.palette) private var p
    @Environment(\.appLanguage) private var language
    @Environment(\.accessibilityReduceMotion) private var still
    @State private var drawn = 0.0

    var body: some View {
        let source = tr("homeHadithSource")
        let text = "\(tr("homeHadithText"))\n\n\(source)\n\n\(tr("shareThisApp")): \(Links.website)"
        VStack(alignment: .leading, spacing: 0) {
            VStack(alignment: .leading, spacing: 0) {
                Text(tr("homeHadithSaid"))
                    .settingsFont(.subheadline)
                    .fontWeight(.semibold)
                    .foregroundStyle(p.accent)
                HomeParagraph(text: tr("homeHadithQuote"), script: language == .urdu ? .urdu : .latin)
                    .foregroundStyle(Color.primary)
                    .padding(.top, language == .urdu ? 8 : 6)
                Text(source)
                    .settingsFont(.footnote)
                    .foregroundStyle(Color.secondary)
                    .padding(.top, 6)
            }
            .padding(.horizontal, 16)
            .padding(.top, 16)
            .padding(.bottom, 14)
            Rectangle()
                .fill(Color(uiColor: .separator))
                .frame(height: 1 / 3)
            ShareLink(item: text) {
                HStack(alignment: .center, spacing: 16) {
                    // Kept together, and centred beside the code.
                    VStack(alignment: .leading, spacing: 3) {
                        Text(tr("homeShareRafeeq"))
                            .settingsFont(.title3)
                            .bold()
                            .foregroundStyle(Color.primary)
                        // The code is Rafeeq's own; the Quran app only sends its link.
                        if !Brand.quran {
                            Text(tr("homeShareScan"))
                                .settingsFont(.subheadline)
                                .foregroundStyle(Color.secondary)
                                .fixedSize(horizontal: false, vertical: true)
                        }
                        HStack(spacing: 7) {
                            Text(tr("homeShareSend"))
                            Image(systemName: "arrow.forward").imageScale(.small)
                        }
                        .settingsFont(.body)
                        .fontWeight(.semibold)
                        .foregroundStyle(p.accent)
                        .padding(.top, 5)
                    }
                    .multilineTextAlignment(.leading)
                    Spacer(minLength: 0)
                    if !Brand.quran { code }
                }
                .padding(16)
                .contentShape(.rect)
            }
            .buttonStyle(HomePress(scale: 0.98))
            .simultaneousGesture(TapGesture().onEnded { Insights.shared.countShare() })
        }
        .homeCard()
    }

    private var code: some View {
        // Straight on the card, light in the dark theme.
        RafeeqCode(progress: still ? 1 : drawn, ink: p.dark ? RafeeqCode.light : RafeeqCode.dark)
            .frame(width: 98, height: 98)
            .onHomeScroll(share: 0.85) { seen in
                if !seen {
                    drawn = 0
                } else if drawn == 0 {
                    withAnimation(.linear(duration: 1.9)) { drawn = 1 }
                }
            }
            .accessibilityHidden(true)
    }
}
