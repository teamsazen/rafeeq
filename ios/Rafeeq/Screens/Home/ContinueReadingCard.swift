import RafeeqCore
import SwiftUI

/// Where the 16 line Quran was left: the surah and juz of its last page and how far through the
/// book that is. A tap opens it there.
struct ContinueReadingCard: View {
    @Environment(Navigator.self) private var nav
    @Environment(\.appLanguage) private var language
    @State private var stored: Int?
    @State private var place: Place?
    @ScaledMetric(relativeTo: .headline) private var height: CGFloat = 60

    private struct Place: Equatable {
        let page: Int
        let pages: Int
        let surah: Int
        let juz: Int
        let english: String
    }

    var body: some View {
        Button { nav.open(.sixteenLine) } label: {
            HStack(spacing: 12) {
                PageDrawing()
                VStack(alignment: .leading, spacing: 0) {
                    HStack(alignment: .firstTextBaseline) {
                        Text(place.map { tr("homeSurahName", language == .urdu ? SurahNames.urdu[$0.surah] : $0.english) } ?? " ")
                            .homeFont(17, urdu: 17, .semibold, relativeTo: .headline)
                            .foregroundStyle(Color.primary)
                        Spacer(minLength: 8)
                        if let place {
                            Text(tr("homePageOf", localNumber(place.page), localNumber(place.pages)))
                                .homeFont(13, urdu: 14, relativeTo: .footnote)
                                .monospacedDigit()
                                .foregroundStyle(Color.secondary)
                                .contentTransition(.numericText())
                        }
                    }
                    Text([tr(stored == nil ? "homeStartReading" : "homeContinueReading"), place.map { "\(tr("juz")) \(localNumber($0.juz))" }]
                        .compactMap { $0 }.joined(separator: " · "))
                        .homeFont(13, urdu: 14, relativeTo: .footnote)
                        .foregroundStyle(Color.secondary)
                    HomeProgressBar(value: place.map { Double($0.page) / Double($0.pages) } ?? 0, height: 5)
                        .padding(.top, 6)
                }
                .lineLimit(1)
                .minimumScaleFactor(0.8)
                Image(systemName: "chevron.forward")
                    .font(.system(size: 13, weight: .semibold))
                    .foregroundStyle(Color(uiColor: .tertiaryLabel))
                    .accessibilityHidden(true)
            }
            .padding(.leading, 12)
            .padding(.trailing, 14)
            .frame(minHeight: height)
            .homeCard(22)
            .accessibilityElement(children: .combine)
        }
        .buttonStyle(HomePress(scale: 0.98))
        // Read again on coming back from the reader.
        .onAppear { stored = RafeeqCore.Settings.shared.int(sixteenLineLastPage) }
        .task(id: stored) { await find() }
    }

    private func find() async {
        guard let book = try? await AppData.shared.sixteenLineQuran(), let quran = try? await AppData.shared.quran() else { return }
        let page = min(max(stored ?? 1, 1), book.pageCount)
        let surah = book.surahForPage(page)
        let found = Place(page: page, pages: book.pageCount, surah: surah, juz: book.juzForPage(page), english: quran.surah(surah).englishName)
        withAnimation(.smooth(duration: 0.4)) { place = found }
    }
}

/// A page of the mushaf, small: a sheet of paper with its lines.
private struct PageDrawing: View {
    var body: some View {
        VStack(spacing: 2.4) {
            Capsule().frame(width: 12, height: 1)
            ForEach(0..<10, id: \.self) { _ in Capsule().frame(width: 28, height: 1.1) }
        }
        .foregroundStyle(Color(hex: 0x8A8A8E))
        .frame(width: 42, height: 42)
        .background(.white, in: .rect(cornerRadius: 7, style: .continuous))
        .overlay { RoundedRectangle(cornerRadius: 7, style: .continuous).stroke(.black.opacity(0.12), lineWidth: 0.5) }
        .shadow(color: .black.opacity(0.08), radius: 2, y: 1)
        .accessibilityHidden(true)
    }
}
