import RafeeqCore
import SwiftUI

/// The 16 line Quran's own first page, as the Qur'an tab: where it was left, its thirty juz a tap
/// away, and on one page of cream paper the surahs or the juz with the page each begins on. Search
/// finds them by name or number, or a page by its number. Opened from the reader ([from] its page)
/// it is the index: a place picked there goes back to the reader.
struct SixteenLineHomeScreen: View {
    var from: Int?
    @Environment(Navigator.self) private var nav
    @Environment(\.appLanguage) private var language
    @Environment(\.palette) private var p
    @State private var quran: SixteenLineQuran?
    @State private var text: QuranText?
    @State private var failed = false
    @State private var query = ""
    @State private var searching = false
    @State private var tab = SixteenLineTab.surah
    /// The juz whose quarters are offered.
    @State private var quarters: Int?
    /// The page the reader was left on, read again on coming back from it.
    @State private var left: Int?
    /// The segments are held at the top: what is above them has scrolled away.
    @State private var pinned = false

    private let lists = "lists"

    var body: some View {
        ZStack {
            if let quran, let text {
                let typed = SixteenLineQuery(query, pageCount: quran.pageCount)
                if typed.isEmpty { page(quran, text) } else { results(quran, text, typed) }
            } else if failed {
                ContentUnavailableView(tr("errorLoadingQuranData"), systemImage: "exclamationmark.triangle")
            } else {
                ProgressView()
            }
        }
        .frame(maxWidth: .infinity, maxHeight: .infinity)
        .scrollDismissesKeyboard(.immediately)
        .background(Color(uiColor: .systemGroupedBackground))
        .searchable(text: $query, isPresented: $searching, placement: .navigationBarDrawer(displayMode: .automatic), prompt: tr("sixteenLineSearchHint"))
        .toolbar {
            ToolbarItem(placement: .topBarTrailing) {
                Button(tr("search"), systemImage: "magnifyingglass") { searching = true }
            }
        }
        .onSubmit(of: .search) {
            if let quran, let page = SixteenLineQuery(query, pageCount: quran.pageCount).page { open(SixteenLinePosition(page: page)) }
        }
        .settingsPageTitle(tr(from == nil ? "sixteenLineQuran" : "sixteenLineGoTo"), large: false)
        .sheet(isPresented: Binding { quarters != nil } set: { if !$0 { quarters = nil } }) {
            if let quran, let quarters {
                JuzQuarterSheet(quran: quran, juz: quarters) { place in
                    self.quarters = nil
                    open(place)
                }
                .presentationDetents([.medium])
                .followsAppSettings()
            }
        }
        .onAppear { left = RafeeqCore.Settings.shared.int(sixteenLineLastPage) }
        .task {
            do {
                text = try await AppData.shared.quran()
                quran = try await AppData.shared.sixteenLineQuran()
            } catch {
                failed = true
            }
        }
    }

    private func open(_ place: SixteenLinePosition) {
        SixteenLineJump.shared.to = place
        if from != nil {
            nav.pop()
        } else {
            // The reader opens on the page kept, so it is there from its first frame.
            RafeeqCore.Settings.shared.setInt(sixteenLineLastPage, place.page)
            nav.push(.sixteenLine)
        }
    }

    private func now(_ quran: SixteenLineQuran) -> Int { min(max(from ?? left ?? 1, 1), quran.pageCount) }

    private func page(_ quran: SixteenLineQuran, _ text: QuranText) -> some View {
        ScrollViewReader { proxy in
            ScrollView {
                VStack(spacing: 0) {
                    VStack(spacing: 0) {
                        VStack(spacing: 0) {
                            if from == nil { continueCard(quran, text) }
                            HomeSectionTitle(title: tr("sixteenLineGoToJuz"), top: from == nil ? 16 : 6)
                        }
                        .quranColumn(bottom: 0)
                        JuzStrip(current: quran.juzForPage(now(quran))) { open(quran.juzQuarter($0, .start)) }
                    }
                    .onGeometryChange(for: Bool.self) { $0.frame(in: .scrollView).maxY < 0 } action: { pinned = $0 }
                    Color.clear.frame(height: 0).id(lists)
                    LazyVStack(spacing: 0, pinnedViews: .sectionHeaders) {
                        Section {
                            LazyVStack(spacing: 0) {
                                switch tab {
                                case .surah: ForEach(1...114, id: \.self) { surah($0, quran, text).paper(first: $0 == 1, last: $0 == 114) }
                                case .juz: ForEach(1...30, id: \.self) { juz($0, quran).paper(first: $0 == 1, last: $0 == 30) }
                                }
                            }
                            // Surahs and juz have the same numbers: without this the lazy stack keeps the surahs' rows.
                            .id(tab)
                            .quranColumn(bottom: 0)
                            Text(tr("sixteenLineCredit"))
                                .homeFont(12, urdu: 14, relativeTo: .caption)
                                .foregroundStyle(Color.secondary)
                                .multilineTextAlignment(.center)
                                .padding(.horizontal, 24)
                                .padding(.vertical, 14)
                        } header: {
                            segments
                        }
                    }
                }
            }
            // Another list starts from its top, under the segments.
            .onChange(of: tab) { if pinned { proxy.scrollTo(lists, anchor: .top) } }
        }
    }

    private func continueCard(_ quran: SixteenLineQuran, _ text: QuranText) -> some View {
        let page = now(quran), surah = quran.surahForPage(page)
        return OpeningCard(
            surah: surah,
            english: text.surah(surah).englishName,
            started: left != nil,
            place: "\(tr("quranPageOf", localNumber(page), localNumber(quran.pageCount))) · \(tr("juz")) \(localNumber(quran.juzForPage(page)))",
            progress: Double(page) / Double(quran.pageCount)
        ) { nav.push(.sixteenLine) }
        .padding(.top, 4)
    }

    private var segments: some View {
        Picker(selection: $tab) {
            Text(tr("surah")).tag(SixteenLineTab.surah)
            Text(tr("juz")).tag(SixteenLineTab.juz)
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

    private func surah(_ number: Int, _ quran: SixteenLineQuran, _ text: QuranText) -> some View {
        SixteenLinePlaceRow(
            number: number,
            title: language.rtl ? SurahNames.urdu[number] : text.surah(number).englishName,
            page: quran.surahStartPages[number - 1],
            current: number == quran.surahForPage(now(quran))
        ) { open(quran.surahStart(number)) } end: {
            SurahCalligraphy(surah: number, size: 36, color: p.name.ink).frame(height: 36)
        }
    }

    private func juz(_ number: Int, _ quran: SixteenLineQuran) -> some View {
        SixteenLinePlaceRow(
            number: number,
            title: language.rtl ? JuzNames.urdu[number - 1] : JuzNames.english[number - 1],
            page: quran.juzStartPages[number - 1],
            current: number == quran.juzForPage(now(quran))
        ) { quarters = number } end: {
            // In Urdu the name beside the number is already this one.
            if !language.rtl {
                NameInk(name: JuzNames.arabic[number - 1], largest: 25)
                    .fill(p.name.ink)
                    .frame(width: 100, height: 40)
                    .accessibilityHidden(true)
            }
        }
    }

    /// What the search found: the page of that number, then the surahs and the juz.
    @ViewBuilder
    private func results(_ quran: SixteenLineQuran, _ text: QuranText, _ typed: SixteenLineQuery) -> some View {
        let surahs = text.surahs.filter { typed.matches($0.number, [$0.englishName, $0.englishNameTranslation, $0.name, SurahNames.urdu[$0.number]]) }.map(\.number)
        let juzs = (1...30).filter { typed.matches($0, [JuzNames.english[$0 - 1], JuzNames.urdu[$0 - 1], JuzNames.arabic[$0 - 1]]) }
        if typed.page == nil && surahs.isEmpty && juzs.isEmpty {
            ContentUnavailableView.search(text: typed.text)
        } else {
            ScrollView {
                LazyVStack(spacing: 0) {
                    if let page = typed.page {
                        Button { open(SixteenLinePosition(page: page)) } label: {
                            Label(tr("sixteenLineGoToPageNumber", localNumber(page)), systemImage: "arrow.turn.down.right")
                                .homeFont(17, urdu: 20, .semibold, relativeTo: .body)
                                .foregroundStyle(p.accent)
                                .frame(maxWidth: .infinity, minHeight: 56, alignment: .leading)
                                .padding(.horizontal, 16)
                                .homeCard()
                        }
                        .buttonStyle(HomePress(scale: 0.98))
                        .padding(.top, 8)
                    }
                    if !surahs.isEmpty {
                        QuranResultHeading(title: tr("surah"), count: surahs.count)
                        ForEach(surahs, id: \.self) { surah($0, quran, text).paper(first: $0 == surahs.first, last: $0 == surahs.last) }
                    }
                    if !juzs.isEmpty {
                        QuranResultHeading(title: tr("juz"), count: juzs.count)
                        ForEach(juzs, id: \.self) { juz($0, quran).paper(first: $0 == juzs.first, last: $0 == juzs.last) }
                    }
                }
                .quranColumn()
            }
        }
    }
}
