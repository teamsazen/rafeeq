import RafeeqCore
import SwiftUI

/// The Qur'an tab's search results, a page of cream paper for each kind: the ayah asked for
/// ("2:255"), surahs, juz and bookmarks.
struct QuranSearchResults: View {
    let quran: QuranText
    let query: String
    @Environment(Navigator.self) private var nav
    @Environment(\.palette) private var p
    @Environment(\.appLanguage) private var language

    var body: some View {
        let found = quranTabSearch(query, quran)
        if found.isEmpty {
            ContentUnavailableView(tr("noResultsFound"), systemImage: "magnifyingglass").padding(.top, 24)
        } else {
            if let (surah, n) = found.ayah {
                QuranResultHeading(title: tr("goToAyah"))
                Button { nav.push(.quranReader(surah: surah.number, ayah: n, juz: nil)) } label: { ayah(surah, n) }
                    .buttonStyle(HomePress(scale: 0.98))
                    .paper(first: true, last: true)
            }
            if !found.surahs.isEmpty {
                QuranResultHeading(title: tr("surah"), count: found.surahs.count)
                ForEach(found.surahs, id: \.number) {
                    SurahRow(surah: $0).paper(first: $0.number == found.surahs.first?.number, last: $0.number == found.surahs.last?.number)
                }
            }
            if !found.juz.isEmpty {
                QuranResultHeading(title: tr("juz"), count: found.juz.count)
                ForEach(found.juz, id: \.self) { JuzRow(juz: $0, quran: quran).paper(first: $0 == found.juz.first, last: $0 == found.juz.last) }
            }
            if !found.bookmarks.isEmpty {
                QuranResultHeading(title: tr("bookmarks"), count: found.bookmarks.count)
                ForEach(found.bookmarks, id: \.1.number) { surah, ayah in
                    BookmarkRow(surah: surah, ayah: ayah)
                        .paper(first: ayah.number == found.bookmarks.first?.1.number, last: ayah.number == found.bookmarks.last?.1.number)
                }
            }
        }
    }

    private func ayah(_ surah: Surah, _ n: Int) -> some View {
        HStack(spacing: 12) {
            Image(systemName: "book").foregroundStyle(p.name.label)
            VStack(alignment: .leading, spacing: 1) {
                Text(verbatim: "\(language.rtl ? SurahNames.urdu[surah.number] : surah.englishName)  ·  \(tr("ayahNumber", localNumber(n)))")
                    .homeFont(17, urdu: 20, .semibold, relativeTo: .body)
                    .foregroundStyle(p.name.text)
                Text(verbatim: "\(localNumber(surah.number)):\(localNumber(n))")
                    .font(.subheadline)
                    .foregroundStyle(p.name.text.opacity(0.66))
            }
            .lineLimit(1)
            .frame(maxWidth: .infinity, alignment: .leading)
        }
        .padding(.horizontal, 16)
        .padding(.vertical, 12)
        .contentShape(.rect)
    }
}
