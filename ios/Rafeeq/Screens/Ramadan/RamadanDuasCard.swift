import SwiftUI

/// What is said at suhoor and iftar, each with where it is from, and under it the Hijri correction.
struct RamadanDuasCard: View {
    let motion: RamadanMotion
    let correct: () -> Void
    @Environment(\.appLanguage) private var language
    @Environment(\.palette) private var p

    var body: some View {
        VStack(spacing: 0) {
            HomeSectionTitle(title: tr("ramadanDuas"), top: 24)
            VStack(spacing: 0) {
                Dua(motion: motion, title: "ramadanAtSuhoor", text: RamadanDuas.suhoor, meaning: tr("filmSuhoorMeaning"), source: tr("ramadanScholars"))
                Divider()
                Dua(motion: motion, title: "ramadanAtIftar", text: RamadanDuas.iftar, meaning: tr("filmIftarMeaning").replacingOccurrences(of: "\n", with: " "), source: tr("ramadanAbuDawud", localNumber(2357)))
                Divider()
                Dua(motion: motion, title: "ramadanAtIftarOther", text: RamadanDuas.iftarOther, meaning: tr("ramadanOtherMeaning"), source: tr("ramadanAbuDawud", localNumber(2358)))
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
}

/// What is said, told in its turn once it has come into the screen: its time, then its words and
/// what they mean gathering out of dust, and where they are from.
private struct Dua: View {
    let motion: RamadanMotion
    let title: String, text: String, meaning: String, source: String
    @State private var told = false
    @Environment(\.appLanguage) private var language
    @Environment(\.palette) private var p
    @ScaledMetric(relativeTo: .title2) private var arabic: CGFloat = 27

    var body: some View {
        let lines = text.split(separator: "\n"), ink = p.dark ? Color(hex: 0xF0DFB4) : Color(hex: 0x0A4A45)
        VStack(spacing: language.rtl ? 10 : 5) {
            Text(tr(title)).homeFont(14, urdu: 17, .semibold, relativeTo: .footnote).foregroundStyle(p.accent)
            OutOfDust(told: told, wait: 0, still: motion.still, ink: ink) {
                VStack(spacing: 0) {
                    ForEach(lines.indices, id: \.self) { i in
                        Text(Self.spaced(lines[i])).font(.custom(AppFont.khattName, fixedSize: arabic)).lineLimit(1).minimumScaleFactor(0.6).frame(height: arabic * 1.8)
                            .frame(maxWidth: .infinity)
                    }
                }
                .foregroundStyle(ink)
                .environment(\.layoutDirection, .rightToLeft)
            }
            OutOfDust(told: told, wait: 0.3, still: motion.still, ink: .primary) {
                Text(meaning)
                    .homeFont(15, urdu: 17, relativeTo: .subheadline)
                    .lineSpacing(language.rtl ? 5 : 2)
                    .foregroundStyle(Color.primary)
                    .multilineTextAlignment(.center)
                    .frame(maxWidth: .infinity)
            }
            Text(source).homeFont(13, urdu: 15, relativeTo: .footnote).foregroundStyle(Color.secondary).modifier(Said(told: told, wait: 0.95, still: motion.still))
        }
        .multilineTextAlignment(.center)
        .padding(.horizontal, 16)
        .padding(.vertical, 15)
        .frame(maxWidth: .infinity)
        .onGeometryChange(for: Bool.self) { $0.below(0.1) } action: { if $0 { told = true } }
        .accessibilityElement(children: .combine)
    }

    /// Comes up into its place in its turn.
    private struct Said: ViewModifier {
        let told: Bool, wait: Double, still: Bool

        func body(content: Content) -> some View {
            content.opacity(told ? 1 : 0).offset(y: told ? 0 : 14).animation(still ? nil : .smooth(duration: 0.4).delay(wait), value: told)
        }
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
