import RafeeqCore
import SwiftUI

/// The Qur'an tab: where reading was left, the surahs opened most, and under them, on
/// one page of cream paper, the surahs by juz, the juz or the bookmarks. The title and the three
/// segments stay at the top as the list goes under them. Search finds surahs, juz, bookmarks and ayahs.
struct QuranHomeScreen: View {
    @State private var quran: QuranText?
    @State private var failed = false
    @State private var query = ""
    @State private var searching = false
    @State private var tabPage = QuranTabPage.shared
    /// The segments are held at the top: the cards above them have scrolled away.
    @State private var pinned = false
    @Environment(\.appLanguage) private var language

    private let lists = "lists"

    var body: some View {
        let finding = searching || !query.isEmpty
        ZStack {
            if let quran {
                if query.trimmingCharacters(in: .whitespaces).isEmpty {
                    page(quran)
                } else {
                    ScrollView {
                        LazyVStack(spacing: 0) { QuranSearchResults(quran: quran, query: query) }
                            .quranColumn()
                    }
                }
            } else if failed {
                ContentUnavailableView(tr("errorLoadingQuranData"), systemImage: "exclamationmark.triangle")
            } else {
                ProgressView()
            }
        }
        .frame(maxWidth: .infinity, maxHeight: .infinity)
        .scrollDismissesKeyboard(.immediately)
        .safeAreaInset(edge: .top, spacing: 0) { header(finding) }
        .background(Color(uiColor: .systemGroupedBackground))
        .animation(.smooth(duration: 0.25), value: finding)
        .task {
            if quran == nil {
                do { quran = try await AppData.shared.quran() } catch { failed = true }
            }
        }
    }

    private func page(_ quran: QuranText) -> some View {
        ScrollViewReader { proxy in
            ScrollView {
                VStack(spacing: 0) {
                    VStack(spacing: 0) {
                        QuranContinueCard(quran: quran)
                        HomeSectionTitle(title: tr("quranOpenQuickly"), top: 16)
                    }
                    .quranColumn(bottom: 0)
                    QuickSurahs(quran: quran)
                }
                .onGeometryChange(for: Bool.self) { $0.frame(in: .scrollView).maxY < 0 } action: { pinned = $0 }
                Color.clear.frame(height: 0).id(lists)
                LazyVStack(spacing: 0, pinnedViews: .sectionHeaders) {
                    Section {
                        list(quran).quranColumn()
                    } header: {
                        segments
                    }
                }
            }
            // Another list starts from its top, under the segments.
            .onChange(of: tabPage.page) { if pinned { proxy.scrollTo(lists, anchor: .top) } }
        }
    }

    @ViewBuilder
    private func list(_ quran: QuranText) -> some View {
        LazyVStack(spacing: 0) {
            switch tabPage.page {
            case .surahs:
                ForEach(quran.surahs, id: \.number) { surah in
                    let juz = surah.ayahs[0].juz
                    let opens = surah.number == 1 || quran.surah(surah.number - 1).ayahs[0].juz != juz
                    VStack(spacing: 0) {
                        if opens { JuzBar(juz: juz) }
                        SurahRow(surah: surah)
                    }
                    .paper(first: surah.number == 1, last: surah.number == quran.surahs.count, line: !opens)
                }
            case .juz:
                ForEach(1...30, id: \.self) { juz in
                    JuzRow(juz: juz, quran: quran).paper(first: juz == 1, last: juz == 30)
                }
            case .bookmarks:
                bookmarks(bookmarkedAyahs(quran))
            }
        }
        // Surahs and juz have the same numbers: without this the lazy stack keeps the surahs' rows.
        .id(tabPage.page)
    }

    @ViewBuilder
    private func bookmarks(_ marks: [(Surah, Ayah)]) -> some View {
        if marks.isEmpty {
            ContentUnavailableView {
                Label(tr("noBookmarksYet"), systemImage: "bookmark")
            } description: {
                Text(tr("bookmarkAyahsPrompt"))
            }
            .padding(.top, 24)
        } else {
            ForEach(marks, id: \.1.number) { surah, ayah in
                BookmarkRow(surah: surah, ayah: ayah)
                    .paper(first: ayah.number == marks.first?.1.number, last: ayah.number == marks.last?.1.number)
            }
        }
    }

    private var segments: some View {
        Picker(selection: $tabPage.page) {
            ForEach(QuranPage.allCases) { Text(tr($0.labelKey)).tag($0) }
        } label: {
            EmptyView()
        }
        .pickerStyle(.segmented)
        .controlSize(.large)
        .quranColumn(bottom: 0)
        .padding(.top, 14)
        .padding(.bottom, 10)
        .background(Color(uiColor: .systemGroupedBackground))
    }

    /// The title and the search button; searching, the system's search field in their place.
    private func header(_ finding: Bool) -> some View {
        ZStack {
            if finding {
                SystemSearchBar(text: $query, active: $searching, placeholder: tr("quranTabSearchHint"), urdu: language == .urdu)
                    .padding(.horizontal, SystemSearchBar.pullOut)
                    .transition(.opacity)
            } else {
                HStack(spacing: 8) {
                    Text(tr("quran"))
                        .homeFont(30, urdu: 30, .bold, relativeTo: .title)
                        .lineLimit(1)
                        .minimumScaleFactor(0.75)
                        .dynamicTypeSize(...DynamicTypeSize.xLarge)
                        .accessibilityAddTraits(.isHeader)
                    Spacer(minLength: 0)
                    GlassIconButton(item: InlineBarButton(title: tr("search"), symbol: "magnifyingglass") { searching = true })
                }
                .padding(.horizontal, 8)
                .transition(.opacity)
            }
        }
        .frame(height: HomeTitle.height)
        .quranColumn(bottom: 6)
        .background { Color(uiColor: .systemGroupedBackground).ignoresSafeArea(edges: .top) }
    }
}

extension View {
    /// The tab's column: Home's width and sides, in the middle of a wide screen.
    func quranColumn(bottom: CGFloat = 24) -> some View {
        padding(.horizontal, HomeStyle.side)
            .padding(.bottom, bottom)
            .frame(maxWidth: HomeStyle.width + 2 * HomeStyle.side)
            .frame(maxWidth: .infinity)
    }

    /// A row of the cream page the lists are written on: round at its [first] row's top and its
    /// [last] one's foot, with a fine gold [line] over the others.
    func paper(first: Bool, last: Bool, line: Bool = true) -> some View { modifier(PaperRow(first: first, last: last, line: line)) }
}

private struct PaperRow: ViewModifier {
    let first: Bool
    let last: Bool
    let line: Bool
    @Environment(\.palette) private var p

    func body(content: Content) -> some View {
        let shape = UnevenRoundedRectangle(topLeadingRadius: first ? 26 : 0, bottomLeadingRadius: last ? 26 : 0,
                                           bottomTrailingRadius: last ? 26 : 0, topTrailingRadius: first ? 26 : 0, style: .continuous)
        content
            .frame(maxWidth: .infinity)
            .background(p.name.paper)
            .overlay(alignment: .top) {
                if line && !first { NameTone.gold.opacity(0.36).frame(height: 1).padding(.horizontal, 14) }
            }
            .clipShape(shape)
    }
}
