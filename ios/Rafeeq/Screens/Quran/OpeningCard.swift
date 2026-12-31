import RafeeqCore
import SwiftUI

/// Where reading was left, as the opening of an old Quran: the surah in calligraphy inside the
/// braid of the names' pages, the [place], and how far along it is.
struct OpeningCard: View {
    let surah: Int
    let english: String
    /// Whether anything has been read yet.
    let started: Bool
    let place: String
    let progress: Double
    let open: () -> Void
    @Environment(\.palette) private var p
    @Environment(\.appLanguage) private var language

    var body: some View {
        let tone = p.name
        let title = tr(started ? "homeContinueReading" : "homeStartReading")
        Button(action: open) {
            VStack(spacing: 0) {
                Text(title)
                    .homeFont(14, urdu: 17, .semibold, relativeTo: .subheadline)
                    .foregroundStyle(tone.label)
                SurahCalligraphy(surah: surah, size: 62, color: tone.ink)
                    .frame(height: 70)
                    .id(surah)
                    .transition(.opacity)
                Text(verbatim: place)
                    .homeFont(14, urdu: 16, relativeTo: .subheadline)
                    .monospacedDigit()
                    .foregroundStyle(tone.text.opacity(0.66))
                HomeProgressBar(value: progress, height: 5,
                                color: p.dark ? NameTone.gold : tone.band, track: p.dark ? .white.opacity(0.1) : Color(hex: 0xF0E3C4))
                    .frame(width: 190)
                    .padding(.top, 7)
            }
            .lineLimit(1)
            .dynamicTypeSize(...DynamicTypeSize.xLarge)
            .padding(.horizontal, 36)
            .padding(.top, 35)
            .padding(.bottom, 38)
            .frame(maxWidth: .infinity)
            .background { NameBraid(tone: tone, edge: 19, band: 12) }
            .background(tone.paper)
            .clipShape(.rect(cornerRadius: 28, style: .continuous))
            .contentShape(.rect(cornerRadius: 28, style: .continuous))
            .animation(.smooth(duration: 0.4), value: surah)
            .accessibilityElement(children: .combine)
            // The calligraphy's name goes in with what is written.
            .accessibilityLabel([title, tr("homeSurahName", language.rtl ? SurahNames.urdu[surah] : english), place].joined(separator: ", "))
        }
        .buttonStyle(HomePress(scale: 0.98))
    }
}
