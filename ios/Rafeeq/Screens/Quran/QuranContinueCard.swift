import RafeeqCore
import SwiftUI

/// Where the 16 line Quran was left, as the opening of an old Quran: the surah in calligraphy
/// inside the braid of the names' pages, the page and juz, and how far through the book that is.
/// A tap opens it there.
struct QuranContinueCard: View {
    @Environment(Navigator.self) private var nav
    @Environment(\.palette) private var p
    @Environment(\.appLanguage) private var language
    @State private var place: ReadingPlace?

    var body: some View {
        let tone = p.name
        let urdu = language == .urdu
        Button { nav.open(.sixteenLine) } label: {
            VStack(spacing: 0) {
                Text(tr(place?.started == false ? "homeStartReading" : "homeContinueReading"))
                    .homeFont(14, urdu: 17, .semibold, relativeTo: .subheadline)
                    .foregroundStyle(tone.label)
                ZStack {
                    if let place { SurahCalligraphy(surah: place.surah, size: 62, color: tone.ink).transition(.opacity) }
                }
                .frame(height: 70)
                Text(verbatim: place.map { "\(tr("quranPageOf", localNumber($0.page), localNumber($0.pages))) · \(tr("juz")) \(localNumber($0.juz))" } ?? " ")
                    .homeFont(14, urdu: 16, relativeTo: .subheadline)
                    .monospacedDigit()
                    .foregroundStyle(tone.text.opacity(0.66))
                HomeProgressBar(value: place.map { Double($0.page) / Double($0.pages) } ?? 0, height: 5,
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
            .accessibilityElement(children: .combine)
            .accessibilityLabel(label(urdu))
        }
        .buttonStyle(HomePress(scale: 0.98))
        .readingPlace($place)
    }

    /// The calligraphy's name goes in with what is written.
    private func label(_ urdu: Bool) -> String {
        guard let place else { return tr("homeContinueReading") }
        return [tr(place.started ? "homeContinueReading" : "homeStartReading"),
                tr("homeSurahName", urdu ? SurahNames.urdu[place.surah] : place.english),
                tr("quranPageOf", localNumber(place.page), localNumber(place.pages)),
                "\(tr("juz")) \(localNumber(place.juz))"].joined(separator: ", ")
    }
}
