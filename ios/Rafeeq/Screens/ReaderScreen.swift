import RafeeqCore
import SwiftUI

/// A surah or a juz.
enum QuranSection: Hashable { case surah(Int), juz(Int) }

/// What the open reader shows. The section and ayah pickers change it and go back.
@MainActor @Observable
final class ReaderState {
    static let shared = ReaderState()
    var section = QuranSection.surah(1)
    /// A global ayah number to scroll to, consumed by the reader.
    var jumpTo: Int?
    /// The ayah opened from elsewhere (the ayah of the day, search), lit for a moment once in view.
    var lit: Int?
}

/// On unless turned off, as the Android app's isQuranAutoScrollEnabled.
private let autoScrollKey = "isQuranAutoScrollEnabled"

let rtlLanguages: Set<String> = ["ar", "ur", "fa", "he", "ps", "sd", "ug", "dv", "ku", "yi"]

/// Translations per surah, loaded once per edition and kept while the app runs.
@MainActor @Observable
final class TranslationCache {
    static let shared = TranslationCache()
    private(set) var texts: [String: [Int: String]] = [:]
    private(set) var failed: Set<String> = []
    @ObservationIgnored private var loading: Set<String> = []

    static func key(_ surah: Int, _ edition: String) -> String { "\(surah)/\(edition)" }

    func load(_ surah: Int, _ edition: String) async {
        let key = Self.key(surah, edition)
        guard texts[key] == nil, !loading.contains(key) else { return }
        loading.insert(key)
        defer { loading.remove(key) }
        do {
            let quran = try await AppData.shared.quran()
            texts[key] = try await AppData.shared.editions.surah(surah, edition, quran: quran)
            failed.remove(key)
        } catch {
            failed.insert(key)
        }
    }
}

/// The IndoPak text of every ayah, read once.
@MainActor @Observable
final class IndoPakStore {
    static let shared = IndoPakStore()
    private(set) var text: [Int: AyahWords]?

    func load() async {
        guard text == nil else { return }
        text = try? await AppData.shared.indoPakText()
    }

    /// The ayah's words; nil until the text has loaded (a moment, once).
    func words(_ ayah: Ayah) -> AyahWords? { text?[ayah.surahNumber * 1000 + ayah.numberInSurah] }
}

/// An ayah in the IndoPak script South Asia reads from print, with the end mark chosen in the
/// view settings; or only its first [lines]. Until the text has loaded the Uthmani stands in.
struct QuranArabic: View {
    let ayah: Ayah
    let size: CGFloat
    let color: Color
    var lines: Int?
    var centered = false
    @State private var store = IndoPakStore.shared

    var body: some View {
        let words = store.words(ayah)
        var style = FlowStyle.ayah
        let _ = style.centered = centered
        Group {
            if let words, lines == nil {
                TextFlow(words: words.words, size: size, color: color, style: style,
                         end: FlowEnd(number: ayah.numberInSurah, signs: words.signs, style: RafeeqCore.Settings.shared.quranView.ayahEnd))
            } else {
                Text(verbatim: words?.text ?? ayah.withoutBismillah)
                    .font(AppFont.khatt(size))
                    .foregroundStyle(color)
                    .lineSpacing(size * 0.4)
                    .lineLimit(lines)
                    // In a right-to-left layout, leading is the right-hand edge.
                    .multilineTextAlignment(centered ? .center : .leading)
                    .frame(maxWidth: .infinity, alignment: centered ? .center : .leading)
                    .environment(\.layoutDirection, .rightToLeft)
            }
        }
        .task { await store.load() }
    }
}

/// Jameel Noori draws small for its size; this evens Urdu out with the others.
private let urduScale: CGFloat = 1.45

/// A translation, in its language's direction and font.
struct TranslationText: View {
    let text: String
    let edition: String
    let size: CGFloat
    let color: Color
    var centered = false

    var body: some View {
        let language = edition.split(separator: ".").first.map { $0.lowercased() } ?? ""
        let urdu = language == "ur"
        let size = urdu ? size * urduScale : size
        Text(verbatim: text)
            .font(urdu ? AppFont.urdu(size) : AppFont.sans(size))
            .foregroundStyle(color)
            .lineSpacing(urdu ? size * 0.1 : size * 0.35)
            .multilineTextAlignment(centered ? .center : .leading)
            .frame(maxWidth: .infinity, alignment: centered ? .center : .leading)
            .environment(\.layoutDirection, rtlLanguages.contains(language) ? .rightToLeft : .leftToRight)
    }
}

/// Languages written without spaces between the words.
private let unspacedLanguages: Set<String> = ["zh", "ja", "th", "my", "km", "lo"]

/// An ayah's translation word by word as the Arabic, so that both are set again as one when
/// their size changes.
struct TranslationFlow: View {
    let text: String
    let edition: String
    let size: CGFloat
    let color: Color
    var centered = false

    var body: some View {
        let language = edition.split(separator: ".").first.map { $0.lowercased() } ?? ""
        if unspacedLanguages.contains(language) || text.contains("\n") {
            TranslationText(text: text, edition: edition, size: size, color: color, centered: centered)
        } else {
            let urdu = language == "ur"
            // The system font as AppFont.sans sets it.
            TextFlow(words: text.split(separator: " ").map(String.init), size: size * (urdu ? urduScale : 0.94), color: color,
                     style: urdu ? FlowStyle(font: AppFont.urduName, rtl: true, line: 1.6, baseline: 1.05, space: 0.22, centered: centered)
                         : FlowStyle(font: nil, rtl: rtlLanguages.contains(language), line: 1.6, baseline: 1.14, space: 0.27, centered: centered))
        }
    }
}

private enum ReaderItem: Identifiable {
    /// A surah's opening, and the first ayah of it that follows.
    case header(Surah, first: Ayah)
    case verse(Ayah)

    var id: String {
        switch self {
        case .header(let s, _): "h\(s.number)"
        case .verse(let a): "a\(a.number)"
        }
    }
}

private func readerItems(_ quran: QuranText, _ section: QuranSection) -> [ReaderItem] {
    switch section {
    case .surah(let n):
        let s = quran.surah(n)
        return [.header(s, first: s.ayahs[0])] + s.ayahs.map { .verse($0) }
    case .juz(let n):
        var items: [ReaderItem] = []
        var previous: Int?
        for ayah in quran.juz(n) {
            if ayah.surahNumber != previous {
                items.append(.header(quran.surah(ayah.surahNumber), first: ayah))
                previous = ayah.surahNumber
            }
            items.append(.verse(ayah))
        }
        return items
    }
}

/// The Quran reader: a surah or juz, ayah by ayah, with its translation, on one page of cream
/// paper from the surah's name to the last ayah.
struct ReaderScreen: View {
    let surah: Int?
    let ayah: Int?
    let juz: Int?
    @Environment(Navigator.self) private var nav
    @Environment(\.appLanguage) private var language
    @State private var reader = ReaderState.shared
    @State private var audio = QuranAudio.shared
    @State private var quran: QuranText?
    @State private var items: [ReaderItem] = []
    @State private var started = false
    @State private var fullyVisible: Set<Int> = []
    @State private var lastPlaying: String?
    @State private var sheet: ReaderSheet?
    @State private var zoom = ReaderZoom()
    /// Whether the reader keeps the ayah being recited in view. Scrolling away stops it;
    /// Follow Along, playing from the page or jumping to an ayah starts it again.
    @State private var following = true
    /// Where each laid out ayah sits against the follow line.
    @State private var placements: [Int: RecitingPlacement] = [:]
    /// The ayah in the middle of the screen, where one opened from elsewhere is put.
    @State private var middle: Int?
    /// The list is at its very start (or end): the first ayah (or the last) is being read.
    @State private var edge = ReaderEdge.between

    /// The ayah being read, by its number in the whole Quran.
    private var beingRead: Int? {
        guard reader.jumpTo == nil else { return nil }
        let ayahs = items.lazy.compactMap { item -> Int? in if case .verse(let ayah) = item { ayah.number } else { nil } }
        return switch edge {
        case .start: ayahs.first
        case .end: ayahs.last
        case .between: middle
        }
    }

    /// Kept for the Qur'an tab's Continue.
    private func keepPlace(_ number: Int) {
        guard let ayah = quran?.ayahs[number - 1] else { return }
        let juz: Int? = if case .juz(let juz) = reader.section { juz } else { nil }
        LastRead.shared.keep(ReadingPlace(surah: ayah.surahNumber, ayah: ayah.numberInSurah, juz: juz))
    }

    /// Where the ayah being recited sits; one never laid out is judged by the ayahs in view.
    private var placement: RecitingPlacement {
        guard let reciting = audio.state.currentAyah?.number else { return .aligned }
        if let known = placements[reciting] { return known }
        return reciting < (fullyVisible.min() ?? .max) ? .above : .below
    }

    @ViewBuilder private func list(_ which: ReaderSheet) -> some View {
        switch which {
        case .section:
            let isJuz = if case .juz = reader.section { true } else { false }
            QuranSectionPickerScreen(juz: isJuz, audio: false)
        case .surah: QuranSectionPickerScreen(juz: false, audio: false)
        case .juz: QuranSectionPickerScreen(juz: true, audio: false)
        case .ayah: QuranAyahPickerScreen(audio: false)
        case .settings: QuranSettingsScreen()
        case .translation: TranslationPickerScreen(forPicture: false)
        case .reciter: ChooseReciterScreen()
        case .bismillah: EmptyView()
        }
    }

    var body: some View {
        VStack(spacing: 0) {
            if let quran {
                ScrollViewReader { scroller in
                    ScrollView {
                        LazyVStack(spacing: 0) {
                            ForEach(items) { item in
                                switch item {
                                case .header(let s, let first):
                                    SurahHeader(surah: s, first: first) {
                                        following = true
                                        playFrom(reader.section, first)
                                    } chooseBismillah: {
                                        sheet = .bismillah
                                    }
                                    .paper(first: item.id == items.first?.id, last: false, line: false)
                                    .zoomRow(zoom, item.id)
                                    .id(item.id)
                                case .verse(let a):
                                    AyahRow(ayah: a, zoom: zoom) {
                                        following = true
                                        Insights.shared.touch()
                                        playFrom(reader.section, a)
                                    } openSettings: {
                                        sheet = .settings
                                    }
                                        .paper(first: false, last: item.id == items.last?.id)
                                        .zoomRow(zoom, item.id)
                                        .id(item.id)
                                        .onGeometryChange(for: Bool.self) { proxy in
                                            let frame = proxy.frame(in: .scrollView)
                                            guard let visible = proxy.bounds(of: .scrollView) else { return false }
                                            return frame.minY >= visible.minY && frame.maxY <= visible.maxY
                                        } action: { inside in
                                            if inside { fullyVisible.insert(a.number) } else { fullyVisible.remove(a.number) }
                                        }
                                        .onGeometryChange(for: RecitingPlacement.self) { proxy in
                                            guard let visible = proxy.bounds(of: .scrollView) else { return .below }
                                            return RecitingPlacement.of(proxy.frame(in: .scrollView), in: visible)
                                        } action: { where_ in
                                            placements[a.number] = where_
                                        }
                                        .onGeometryChange(for: Bool.self) { proxy in
                                            guard let visible = proxy.bounds(of: .scrollView) else { return false }
                                            // In the row's own measure, as the visible part is given.
                                            return visible.midY >= 0 && visible.midY < proxy.size.height
                                        } action: { inside in
                                            if inside { middle = a.number }
                                        }
                                }
                            }
                        }
                        .padding(.horizontal, HomeStyle.side)
                        .padding(.top, 4)
                        .padding(.bottom, 12)
                        .onGeometryChange(for: ReaderEdge.self) { ReaderEdge.of($0) } action: { edge = $0 }
                        .frame(maxWidth: ReadableWidth.reading)
                        .frame(maxWidth: .infinity)
                    }
                    .modifier(ReaderZoomPage(zoom: zoom, scroller: scroller))
                    .modifier(UserScrollWatch {
                        // Let go where the recitation is: follow it again; anywhere else: stay.
                        following = placement == .aligned
                    })
                    .overlay(alignment: .bottom) {
                        if !following, let reciting = audio.state.currentAyah?.number, !audio.state.isComplete,
                           items.contains(where: { $0.id == "a\(reciting)" }) {
                            FollowAlongButton(up: placement == .above) {
                                following = true
                                withAnimation(.smooth(duration: 0.6)) {
                                    scroller.scrollTo("a\(reciting)", anchor: UnitPoint(x: 0.5, y: RecitingPlacement.line))
                                }
                            }
                            .padding(.bottom, 12)
                            .transition(.move(edge: .bottom).combined(with: .opacity).combined(with: .scale(scale: 0.9)))
                        }
                    }
                    .animation(.smooth(duration: 0.35), value: following)
                    // The player floats over the list in glass; the list keeps its room at the end.
                    .safeAreaInset(edge: .bottom, spacing: 0) { MiniPlayerSlot(floating: true) }
                    .onChange(of: reader.jumpTo, initial: true) { jump(scroller) }
                    .onChange(of: items.first?.id) {
                        if reader.jumpTo == nil, let first = items.first { scroller.scrollTo(first.id, anchor: .top) }
                        jump(scroller)
                    }
                    .onChange(of: audio.state.currentAyah?.number) { _, reciting in
                        // Keep the ayah being recited in view, unless the reader has scrolled away.
                        guard let reciting, following, RafeeqCore.Settings.shared.bool(autoScrollKey, default: true),
                              !fullyVisible.contains(reciting),
                              items.contains(where: { $0.id == "a\(reciting)" }) else { return }
                        withAnimation(.smooth(duration: 0.6)) { scroller.scrollTo("a\(reciting)", anchor: UnitPoint(x: 0.5, y: RecitingPlacement.line)) }
                    }
                }
            } else {
                ProgressView().controlSize(.large).frame(maxWidth: .infinity, maxHeight: .infinity)
            }
        }
        .background(Color(uiColor: .systemGroupedBackground))
        .navigationBarTitleDisplayMode(.inline)
        .macTitle(ReaderTitle.title(quran, reader.section, urdu: language.rtl))
        .toolbar {
            ToolbarItem(placement: .principal) {
                ReaderTitle(quran: quran, section: reader.section) { sheet = .section }
            }
            ToolbarItem(placement: .topBarTrailing) {
                ReaderMenu(section: reader.section) { sheet = $0 }
            }
        }
        .sheet(item: $sheet) { which in
            if which == .bismillah {
                BismillahSheet().followsAppSettings()
            } else {
                ReaderSheetFrame { list(which) }
            }
        }
        .task {
            if !started {
                // Opening the route sets the section and the ayah to show first.
                started = true
                reader.section = juz.map { .juz($0) } ?? .surah(surah ?? 1)
                reader.jumpTo = nil
            }
            await IndoPakStore.shared.load()
            guard let text = try? await AppData.shared.quran() else { return }
            if quran == nil, let surah, let ayah {
                reader.jumpTo = text.surah(surah).ayahs.first { $0.numberInSurah == ayah }?.number
                reader.lit = reader.jumpTo
            } else if quran == nil, juz != nil, let ayah {
                reader.jumpTo = ayah
            }
            quran = text
            items = readerItems(text, reader.section)
        }
        .onChange(of: reader.section) {
            placements = [:]
            if let quran { items = readerItems(quran, reader.section) }
        }
        .onChange(of: "\(audio.state.scope)\(audio.state.scopeNumber ?? 0)") { _, playing in
            // The reader follows the recitation into the next surah or juz.
            defer { lastPlaying = playing }
            guard lastPlaying != nil, let number = audio.state.scopeNumber else { return }
            let next: QuranSection = audio.state.scope == .juz ? .juz(number) : .surah(number)
            if next != reader.section {
                reader.jumpTo = audio.state.currentAyah?.number
                reader.section = next
            }
        }
        // Once the page has rested on an ayah a moment, that is where Continue comes back to.
        .task(id: beingRead) {
            guard let beingRead else { return }
            try? await Task.sleep(for: .milliseconds(400))
            if !Task.isCancelled { keepPlace(beingRead) }
        }
        // Insights counts reading while the reader is on screen and in use.
        .onAppear { Insights.shared.readerShown(true) }
        .onDisappear { Insights.shared.readerShown(false) }
        .onAppear { lastPlaying = "\(audio.state.scope)\(audio.state.scopeNumber ?? 0)" }
    }

    private func jump(_ scroller: ScrollViewProxy) {
        guard let target = reader.jumpTo, items.contains(where: { $0.id == "a\(target)" }) else { return }
        following = true
        Task {
            // Once the list is laid out.
            try? await Task.sleep(for: .milliseconds(60))
            // An ayah opened from elsewhere sits in the middle, easy to find.
            let opened = reader.lit == target
            withAnimation(.smooth(duration: opened ? 0.6 : 0.45)) { scroller.scrollTo("a\(target)", anchor: opened ? .center : .top) }
            reader.jumpTo = nil
            if opened {
                try? await Task.sleep(for: .milliseconds(1500))
                if reader.lit == target { reader.lit = nil }
            }
        }
    }
}
