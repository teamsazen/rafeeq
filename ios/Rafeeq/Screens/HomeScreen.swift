import RafeeqCore
import SwiftUI

/// The Rafeeq tab: the name and the day at the top, then a single column of cards: the day's
/// prayers with the countdown to Ramadan or another Islamic day at their foot, where the Quran was left, Explore,
/// the name and the ayah of the day and sharing. Search and Insights stay at the top; search looks through the whole app right here.
struct HomeScreen: View {
    @Environment(Navigator.self) private var nav
    @Environment(Features.self) private var features
    @Environment(\.openURL) private var openURL
    @Environment(\.appLanguage) private var language

    @State private var clock = HomeClock()
    /// The Hijri correction's sheet (from the prayer card's menu) or a search result's.
    @State private var sheet: SettingSheet?
    @State private var cache = HomeCache()
    /// The ayah card, lit for a moment when the notification led here.
    @State private var glow = 0.0
    @State private var handled = 0
    @State private var handledName = 0
    @State private var query = ""
    @State private var searching = false
    @State private var search = HomeSearch()
    /// The large title has scrolled away.
    @State private var collapsed = false

    var body: some View {
        let finding = searching || !query.isEmpty
        ZStack {
            if query.trimmingCharacters(in: .whitespaces).isEmpty {
                ScrollViewReader { proxy in
                    ScrollView { cards(finding) }
                        .scrollDismissesKeyboard(.immediately)
                        // The ayah of the day's notification (or search) asks for it.
                        .task(id: DailyAyah.shared.requests) { await showDailyAyah(proxy) }
                        .task(id: NameOfDay.shared.requests) { await showName(proxy) }
                }
            } else {
                List { HomeSearchResults(query: query, search: search, go: searchGo) }
                    .listStyle(.insetGrouped)
                    .listSectionSpacing(.compact)
                    .readableMargins(ReadableWidth.list)
                    .scrollDismissesKeyboard(.immediately)
            }
        }
        .background(Color(uiColor: .systemGroupedBackground))
        .safeAreaInset(edge: .top, spacing: 0) {
            if finding {
                SystemSearchBar(text: $query, active: $searching, placeholder: tr("search"), urdu: language == .urdu)
                    .padding(.horizontal, HomeStyle.side + SystemSearchBar.pullOut)
                    .frame(maxWidth: HomeStyle.width)
                    .frame(maxWidth: .infinity)
                    .background { Color(uiColor: .systemGroupedBackground).ignoresSafeArea(edges: .top) }
                    .transition(.opacity)
            }
        }
        .overlay(alignment: .top) {
            if !finding {
                HomeTopBar(collapsed: collapsed, search: startSearch, insights: openInsights).transition(.opacity)
            }
        }
        .animation(.smooth(duration: 0.25), value: finding)
        .task(id: query) { await search.find(query) }
        .sheet(item: $sheet) { SettingSheetView(sheet: $0) }
        // A soft tap as the ayah of the day lights up, after the notification led here.
        .haptic(.impact(flexibility: .soft, intensity: 0.6), trigger: glow) { old, new in old == 0 && new == 1 }
        .task { await clock.run() }
        // ⌘F, from the menu or an iPad's keyboard.
        .onChange(of: nav.searchRequests) { startSearch() }
    }

    private func cards(_ finding: Bool) -> some View {
        let settings = RafeeqCore.Settings.shared
        let date = clock.today
        return VStack(spacing: 0) {
            if !finding {
                HomeTitle(date: date, correctHijri: correctHijri)
                    .onGeometryChange(for: Bool.self) { $0.frame(in: .scrollView).maxY < 22 } action: { collapsed = $0 }
            }
            VStack(spacing: HomeStyle.gap) {
                HomeTopCard(day: cache.day(settings.location, date, settings), clock: clock,
                            occasions: cache.occasions(settings.location, date, settings, features.homeCountdown),
                            correctHijri: correctHijri)
                    .homeRise(0)
                ContinueReadingCard().homeRise(1)
            }
            HomeSectionTitle(title: tr("homeExplore")).homeRise(2)
            ExploreGrid(date: date).homeRise(2)
            nameOfDay(date)
            HomeSectionTitle(title: tr("dailyAyah"))
            DailyAyahCard(date: date, glow: glow).id(dailyAyahID)
            HomeShareCard().padding(.top, 10)
        }
        .padding(.horizontal, HomeStyle.side)
        .padding(.bottom, 24)
        .frame(maxWidth: HomeStyle.width + 2 * HomeStyle.side)
        .frame(maxWidth: .infinity)
    }

    private let dailyAyahID = "dailyAyah"
    private let nameID = "nameOfTheDay"

    /// The name of the day; a tap opens its own page, among all of them, and its title the list.
    @ViewBuilder
    private func nameOfDay(_ date: LocalDate) -> some View {
        let number = AsmaName.ofDay(date)
        HomeSectionTitle(title: tr("nameOfTheDay")) { nav.push(.asmaList) }
        Group {
            if let name = AsmaStore.shared.allah?[number - 1] {
                NameOfDayCard(item: name, date: date) { nav.push(.asmaDetail(refs: AsmaName.allRefs, index: number - 1)) }.id(number)
            } else {
                Color.clear.frame(height: NameMotion.card)
            }
        }
        .id(nameID)
        .task { await AsmaStore.shared.load() }
    }

    private func correctHijri() { sheet = .hijriCorrection }

    private func openInsights() { nav.open(.insights) }

    private func startSearch() { searching = true }

    /// What a search result's action can use: sheets open here, links in the browser.
    private var searchGo: SearchGo {
        SearchGo(nav: nav, sheet: { searching = false; sheet = $0 }, open: open)
    }

    private func open(_ link: String) {
        if let url = URL(string: link) { openURL(url) }
    }

    /// Search asked for the name of the day.
    private func showName(_ proxy: ScrollViewProxy) async {
        let requests = NameOfDay.shared.requests
        guard requests != handledName else { return }
        handledName = requests
        query = ""
        try? await Task.sleep(for: .milliseconds(350))
        withAnimation(.smooth(duration: 0.8)) { proxy.scrollTo(nameID, anchor: UnitPoint(x: 0.5, y: 0.35)) }
    }

    /// Once the splash is gone, Home glides down to the ayah of the day and it glows for a moment.
    private func showDailyAyah(_ proxy: ScrollViewProxy) async {
        let requests = DailyAyah.shared.requests
        guard requests != handled else { return }
        handled = requests
        query = ""
        try? await Task.sleep(for: .milliseconds(350))
        withAnimation(.smooth(duration: 0.8)) {
            proxy.scrollTo(dailyAyahID, anchor: UnitPoint(x: 0.5, y: 0.25))
        } completion: {
            withAnimation(.easeOut(duration: 0.25)) {
                glow = 1
            } completion: {
                withAnimation(.easeOut(duration: 0.9).delay(0.7)) { glow = 0 }
            }
        }
    }
}
