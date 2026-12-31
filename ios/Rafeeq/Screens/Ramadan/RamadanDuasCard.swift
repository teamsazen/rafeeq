import SwiftUI

/// What is said at suhoor and iftar, each with where it is from, and under it the Hijri correction.
struct RamadanDuasCard: View {
    let correct: () -> Void
    @Environment(\.appLanguage) private var language
    @Environment(\.palette) private var p
    @ScaledMetric(relativeTo: .title2) private var arabic: CGFloat = 27

    var body: some View {
        VStack(spacing: 0) {
            HomeSectionTitle(title: tr("ramadanDuas"), top: 24)
            VStack(spacing: 0) {
                dua("ramadanAtSuhoor", RamadanDuas.suhoor, tr("filmSuhoorMeaning"), tr("ramadanScholars"))
                Divider()
                dua("ramadanAtIftar", RamadanDuas.iftar, tr("filmIftarMeaning").replacingOccurrences(of: "\n", with: " "), tr("ramadanAbuDawud", localNumber(2357)))
                Divider()
                dua("ramadanAtIftarOther", RamadanDuas.iftarOther, tr("ramadanOtherMeaning"), tr("ramadanAbuDawud", localNumber(2358)))
            }
            .homeCard()
            Button(action: correct) {
                HStack(spacing: 14) {
                    Image(systemName: "slider.horizontal.3").font(.system(size: 19)).foregroundStyle(p.accent).frame(width: 26)
                    VStack(alignment: .leading, spacing: language.rtl ? 6 : 2) {
                        Text(tr("ramadanMoonSighting")).homeFont(17, urdu: 19, relativeTo: .body).foregroundStyle(Color.primary)
                        Text(tr("ramadanMoonSightingSubtitle")).homeFont(14, urdu: 15, relativeTo: .footnote).foregroundStyle(Color.secondary)
                    }
                    .multilineTextAlignment(.leading)
                    Spacer(minLength: 0)
                    Image(systemName: "chevron.forward").font(.system(size: 14, weight: .semibold)).foregroundStyle(Color(uiColor: .tertiaryLabel)).accessibilityHidden(true)
                }
                .padding(.horizontal, 16)
                .padding(.vertical, 12)
                .homeCard()
            }
            .buttonStyle(HomePress(scale: 0.98))
            .padding(.top, HomeStyle.gap)
        }
    }

    private func dua(_ title: String, _ text: String, _ meaning: String, _ source: String) -> some View {
        VStack(spacing: language.rtl ? 10 : 5) {
            Text(tr(title)).homeFont(14, urdu: 17, .semibold, relativeTo: .footnote).foregroundStyle(p.accent)
            VStack(spacing: 0) {
                ForEach(text.split(separator: "\n"), id: \.self) { line in
                    Text(Self.spaced(line)).font(.custom(AppFont.khattName, fixedSize: arabic)).lineLimit(1).minimumScaleFactor(0.6).frame(height: arabic * 1.8)
                }
            }
            .foregroundStyle(p.dark ? Color(hex: 0xF0DFB4) : Color(hex: 0x0A4A45))
            .environment(\.layoutDirection, .rightToLeft)
            Text(meaning)
                .homeFont(15, urdu: 17, relativeTo: .subheadline)
                .lineSpacing(language.rtl ? 5 : 2)
                .foregroundStyle(Color.primary)
            Text(source).homeFont(13, urdu: 15, relativeTo: .footnote).foregroundStyle(Color.secondary)
        }
        .multilineTextAlignment(.center)
        .padding(.horizontal, 16)
        .padding(.vertical, 15)
        .frame(maxWidth: .infinity)
        .accessibilityElement(children: .combine)
    }

    /// The Arabic font's own space is so narrow that words touch.
    private static func spaced(_ line: Substring) -> AttributedString {
        var text = AttributedString()
        for part in line.split(separator: " ") {
            if !text.characters.isEmpty {
                var gap = AttributedString(" ")
                gap.kern = 4
                text += gap
            }
            text += AttributedString(part)
        }
        return text
    }
}
