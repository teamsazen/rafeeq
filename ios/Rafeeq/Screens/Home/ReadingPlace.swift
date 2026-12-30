import RafeeqCore
import SwiftUI

/// Where the 16 line Quran was left, or its first page when it has not been started: for Home's
/// card and the Qur'an tab's.
struct ReadingPlace: Equatable {
    let page: Int
    let pages: Int
    let surah: Int
    let juz: Int
    let english: String
    let started: Bool

    static func find(_ stored: Int?) async -> ReadingPlace? {
        guard let book = try? await AppData.shared.sixteenLineQuran(), let quran = try? await AppData.shared.quran() else { return nil }
        let page = min(max(stored ?? 1, 1), book.pageCount)
        let surah = book.surahForPage(page)
        return ReadingPlace(page: page, pages: book.pageCount, surah: surah, juz: book.juzForPage(page),
                            english: quran.surah(surah).englishName, started: stored != nil)
    }
}

extension View {
    /// Keeps [place] at the page the 16 line Quran was left on, read again on coming back from it.
    func readingPlace(_ place: Binding<ReadingPlace?>) -> some View { modifier(ReadingPlaceReader(place: place)) }
}

private struct ReadingPlaceReader: ViewModifier {
    @Binding var place: ReadingPlace?
    @State private var visits = 0

    func body(content: Content) -> some View {
        content
            .onAppear { visits += 1 }
            .task(id: visits) {
                guard let found = await ReadingPlace.find(RafeeqCore.Settings.shared.int(sixteenLineLastPage)) else { return }
                withAnimation(.smooth(duration: 0.4)) { place = found }
            }
    }
}
