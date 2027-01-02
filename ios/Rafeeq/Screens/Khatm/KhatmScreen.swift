import RafeeqCore
import SwiftUI

/// The khatm: one Mushaf, open where the marker lies. Two fingers (or a tap) bring a page up
/// straight to be read; each page turned moves the marker on, and a finished juz is shown from
/// afar before the next begins.
struct KhatmScreen: View {
    @State private var stage = MushafStage(assets: Bundle.main.resourceURL!.appendingPathComponent("mushaf"))
    @State private var store = KhatmStore.shared
    /// The page open.
    @State private var page = 1
    /// The right page the book was last opened by.
    @State private var base = 0
    @State private var shown = false
    @State private var reading = false
    /// Something is being shown, and the book is not to be touched.
    @State private var busy = false
    @State private var said: Int?
    @State private var finale = false
    @State private var marking = false
    /// Where two fingers, or one, took hold.
    @State private var pinched: Float?
    @State private var dragging = false
    @State private var size = CGSize(width: 1, height: 1)
    @State private var tap = UIImpactFeedbackGenerator(style: .soft)
    @State private var click = UIImpactFeedbackGenerator(style: .rigid)
    @Environment(\.dismiss) private var dismiss
    @Environment(\.appLanguage) private var language
    @Environment(\.accessibilityReduceMotion) private var still

    private var count: Int { store.quran?.pageCount ?? 548 }

    var body: some View {
        ZStack {
            Color(hex: 0x0A0605)
            StageView(scene: stage.scene, camera: stage.camera, delegate: stage)
                .opacity(shown ? 1 : 0)
                .contentShape(.rect)
                .gesture(pinch.simultaneously(with: drag))
                .onTapGesture { if !busy, !reading { read(true) } }
                .accessibilityElement()
                .accessibilityLabel(tr("khatmPageOf", localNumber(page), localNumber(count)))
                .accessibilityHint(tr("khatmBookHint"))
                .accessibilityAction { read(!reading) }
                .accessibilityAction(named: tr("khatmNext")) { go(1, speed: 0) }
                .accessibilityAction(named: tr("khatmPrevious")) { go(-1, speed: 0) }
        }
        .onGeometryChange(for: CGSize.self) { $0.size } action: { size = $0; stage.fit(Float($0.width / max($0.height, 1))) }
        .ignoresSafeArea()
        .overlay(alignment: .bottom) { if let said { words(said).transition(.opacity.combined(with: .offset(y: 14))) } }
        .overlay(alignment: .bottom) { card.opacity(reading || busy || !shown ? 0 : 1).offset(y: reading || busy ? 40 : 0).allowsHitTesting(!reading && !busy) }
        .overlay(alignment: .bottom) { if reading, !busy { foot.transition(.opacity) } }
        .overlay { if finale { KhatmFinale(again: again, close: { dismiss() }).transition(.opacity) } }
        .foregroundStyle(.white)
        .environment(\.colorScheme, .dark)
        .navigationTitle(reading || busy || finale ? "" : tr("khatm"))
        .navigationBarTitleDisplayMode(.inline)
        // While a page is read there is no swipe back: the finger turns pages.
        .navigationBarBackButtonHidden(reading || busy || finale)
        .toolbar { bar }
        .tint(.white)
        .toolbarBackground(.hidden, for: .navigationBar)
        .toolbarColorScheme(.dark, for: .navigationBar)
        .statusBarHidden(reading || busy)
        .sheet(isPresented: $marking, onDismiss: marked) { KhatmMarkSheet() }
        .task { await open() }
        .onAppear {
            stage.lively(!still)
            SkyUnderClock.shared.now = true
            stage.onReady = { withAnimation(.easeOut(duration: 0.5)) { shown = true } }
            stage.onLeaf = { if Haptics.on { tap.impactOccurred(intensity: $0) } }
            stage.onMarker = { if Haptics.on { click.impactOccurred(intensity: 0.7) } }
            Insights.shared.readerShown(true)
        }
        .onDisappear {
            stage.lively(false)
            SkyUnderClock.shared.now = false
            Insights.shared.readerShown(false)
        }
    }

    // MARK: - What is over the book

    @ToolbarContentBuilder
    private var bar: some ToolbarContent {
        if reading, !busy {
            ToolbarItem(placement: .topBarLeading) {
                Button(tr("khatmZoomOut"), systemImage: "arrow.down.right.and.arrow.up.left") { read(false) }
            }
            if page != store.marker {
                ToolbarItem(placement: .topBarTrailing) {
                    Button(tr("khatmMarkerHere"), systemImage: "bookmark") {
                        store.moveMarker(to: page)
                        if Haptics.on { click.impactOccurred(intensity: 0.7) }
                    }
                }
            }
        } else if !busy, !finale {
            ToolbarItem(placement: .topBarTrailing) {
                Button(tr("khatmMark"), systemImage: "checklist") { marking = true }
            }
        }
    }

    private var foot: some View {
        let surah = store.quran?.surahForPage(page) ?? 1
        return Text(verbatim: "\(language.rtl ? SurahNames.urdu[surah] : store.text?.surah(surah).englishName ?? "") · \(tr("juz")) \(localNumber(store.quran?.juzForPage(page) ?? 1)) · \(tr("khatmPageOf", localNumber(page), localNumber(count)))")
            .homeFont(14, urdu: 16, .medium, relativeTo: .subheadline)
            .monospacedDigit()
            .lineLimit(1)
            .minimumScaleFactor(0.7)
            .padding(.horizontal, 18)
            .frame(height: 40)
            .clearGlass(Capsule())
            .padding(.horizontal, 14)
            .padding(.bottom, 4)
    }

    private var card: some View {
        let juz = store.juz
        return VStack(alignment: .leading, spacing: 0) {
            HStack(alignment: .lastTextBaseline) {
                VStack(alignment: .leading, spacing: 2) {
                    Text(tr("khatmYouAreOn")).homeFont(15, urdu: 17, relativeTo: .subheadline).opacity(0.72)
                    Text(verbatim: "\(tr("juz")) \(localNumber(juz))").homeFont(28, urdu: 31, .semibold, relativeTo: .title).contentTransition(.numericText())
                }
                Spacer()
                Text(tr("khatmPageOf", localNumber(store.marker), localNumber(count))).homeFont(17, urdu: 19, .semibold, relativeTo: .body).monospacedDigit()
            }
            HStack(spacing: 3) {
                ForEach(1...30, id: \.self) { n in
                    let read = store.log.has(store.ayahs(juz: n))
                    RoundedRectangle(cornerRadius: 3).fill(read ? HomeStyle.gold : .white.opacity(n == juz ? 0.5 : 0.18)).frame(height: n == juz ? 14 : 10)
                }
            }
            .frame(height: 14)
            .padding(.top, 14)
            .accessibilityHidden(true)
            Text(tr("khatmJuzRead", localNumber(store.juzRead))).homeFont(15, urdu: 17, relativeTo: .subheadline).opacity(0.72).padding(.top, 8)
            Button { read(true) } label: {
                Text(tr(store.started ? "khatmContinue" : "khatmStart")).homeFont(18, urdu: 21, .semibold, relativeTo: .headline).foregroundStyle(Color(hex: 0x2A1A08))
                    .frame(maxWidth: .infinity).frame(height: 54).background(HomeStyle.gold, in: .capsule)
            }
            .buttonStyle(HomePress())
            .padding(.top, 14)
            Button { finishJuz(juz) } label: {
                Text(tr("khatmFinishedJuz", localNumber(juz))).homeFont(16, urdu: 19, .medium, relativeTo: .body)
                    .frame(maxWidth: .infinity).frame(height: 46).contentShape(.rect)
            }
            .buttonStyle(HomePress())
            .padding(.top, 4)
        }
        .padding(18)
        .padding(.bottom, -10)
        .clearGlass(RoundedRectangle(cornerRadius: 32, style: .continuous))
        .frame(maxWidth: 480)
        .padding(.horizontal, 10)
        .dynamicTypeSize(...DynamicTypeSize.xLarge)
    }

    private func words(_ done: Int) -> some View {
        VStack(spacing: 6) {
            Text(tr("khatmJuzComplete", localNumber(done))).homeFont(36, urdu: 38, .semibold, relativeTo: .largeTitle)
            Text(tr("khatmMarkerAt", localNumber(store.juzRead), localNumber(store.marker))).homeFont(17, urdu: 20, relativeTo: .body).opacity(0.85)
        }
        .multilineTextAlignment(.center)
        .shadow(color: .black.opacity(0.6), radius: 9, y: 2)
        .padding(.horizontal, 20)
        .frame(maxWidth: .infinity)
        .padding(.top, 120)
        .padding(.bottom, 36)
        .background { LinearGradient(colors: [.clear, Color(hex: 0x0C0603, opacity: 0.85)], startPoint: .top, endPoint: .bottom).ignoresSafeArea() }
    }

    // MARK: - Fingers

    private var pinch: some Gesture {
        MagnifyGesture(minimumScaleDelta: 0.02)
            .onChanged { its in
                guard !busy, shown else { return }
                if pinched == nil { pinched = reading ? 1 : 0; dragging = false }
                stage.pinch(bounded(pinched! + Float(log2(its.magnification)) * 0.85))
            }
            .onEnded { its in
                guard let from = pinched else { return }
                pinched = nil
                let to = from + Float(log2(its.magnification)) * 0.85
                let on = from == 0 ? to > 0.25 : to > 0.75
                withAnimation(.smooth(duration: 0.35)) { reading = on }
                stage.letGo(reading: on)
            }
    }

    private func bounded(_ x: Float) -> Float { min(max(x, 0), 1) }

    /// The next page is on the left: the finger takes it to the right.
    private var drag: some Gesture {
        DragGesture(minimumDistance: 8)
            .onChanged { its in
                guard reading, !busy, pinched == nil else { return }
                dragging = true
                stage.drag(Float(page) + along(its.translation.width))
            }
            .onEnded { its in
                guard dragging else { return }
                dragging = false
                let speed = Float(its.velocity.width / size.width), at = along(its.translation.width) + speed * 0.14
                go(at > 0.5 ? 1 : at < -0.5 ? -1 : 0, speed: speed)
            }
    }

    private func along(_ x: CGFloat) -> Float {
        let by = Float(x / size.width)
        // Nothing before the first page or after the last: it gives a little.
        if (by < 0 && page == 1) || (by > 0 && page == count) { return by * 0.16 }
        return min(max(by, -1), 1)
    }

    // MARK: - Reading

    private func read(_ on: Bool) {
        guard shown, !busy else { return }
        withAnimation(.smooth(duration: 0.35)) { reading = on }
        stage.read(on)
        // Back at the whole book, it is open at the marker.
        if !on, page != store.marker { Task { try? await Task.sleep(for: .milliseconds(350)); if !reading { show(store.marker) } } }
    }

    private func go(_ step: Int, speed: Float) {
        guard shown, !busy else { return }
        if step > 0, page == store.marker {
            if let juz = store.read(page: page) { return celebrate(juz) }
            if page == count { return show(store.marker) }
        }
        let to = min(max(page + step, 1), count)
        stage.drop(to, speed: speed)
        guard to != page else { return }
        page = to
        Insights.shared.touch()
        ready()
    }

    /// Has the pages round the open one drawn.
    private func ready() {
        let odd = page % 2 == 1 ? page : page - 1
        guard odd != base, let quran = store.quran else { return }
        base = odd
        stage.open(page, quran: quran, arrive: false)
    }

    /// Opens the book at [to] without turning to it.
    private func show(_ to: Int) {
        guard let quran = store.quran else { return }
        page = to
        base = to % 2 == 1 ? to : to - 1
        stage.open(to, quran: quran, arrive: true)
    }

    private func open() async {
        await store.load()
        stage.hand = RafeeqCore.Settings.shared.quranView.bismillah
        if store.log.isComplete { store.finish(); show(count); return celebrateAll() }
        guard !shown else { return }
        show(store.marker)
    }

    // MARK: - A juz, and the whole

    /// The last page of a juz has been read: back to the whole book, then on into the next.
    private func celebrate(_ juz: Int) {
        stage.drop(page, speed: 0)
        if store.log.isComplete { store.finish(); return celebrateAll() }
        withAnimation(.smooth(duration: 0.35)) { busy = true; reading = false }
        stage.read(false)
        Task {
            await pause(0.9)
            let next = min(page + 1, count)
            stage.drop(next, speed: 0)
            page = next
            await pause(0.5)
            if Haptics.on { click.impactOccurred(intensity: 0.7) }
            withAnimation(.easeOut(duration: 0.5)) { said = juz }
            await pause(2.2)
            withAnimation(.easeIn(duration: 0.35)) { said = nil }
            if store.marker == page { ready() } else { show(store.marker) }
            await pause(0.4)
            withAnimation(.easeInOut(duration: 0.5)) { busy = false }
        }
    }

    private func finishJuz(_ juz: Int) {
        guard shown, !busy else { return }
        let from = page
        store.set(store.ayahs(juz: juz), read: true)
        if store.log.isComplete { store.finish(); return celebrateAll() }
        turn(from: from, said: juz)
    }

    /// The pages gone by turn one after another, to where the marker now is.
    private func turn(from: Int, said juz: Int?) {
        guard let quran = store.quran, store.marker > from, !still else { return show(store.marker) }
        if Haptics.on { click.impactOccurred(intensity: 0.6) }
        withAnimation(.easeInOut(duration: 0.45)) { busy = true }
        stage.run(from: from, to: store.marker, quran: quran)
        Task {
            await pause(MushafStage.Beat.words)
            withAnimation(.easeOut(duration: 0.5)) { said = juz }
            await pause(MushafStage.Beat.wordsGone - MushafStage.Beat.words)
            withAnimation(.easeIn(duration: 0.35)) { said = nil }
            await pause(MushafStage.Beat.end - MushafStage.Beat.wordsGone)
            show(store.marker)
            withAnimation(.easeInOut(duration: 0.5)) { busy = false }
        }
    }

    private func celebrateAll() {
        withAnimation(.smooth(duration: 0.35)) { busy = true; reading = false }
        stage.read(false)
        Task {
            await pause(1)
            stage.rejoice(!still)
            if Haptics.on { UINotificationFeedbackGenerator().notificationOccurred(.success) }
            withAnimation(.easeOut(duration: 0.9)) { finale = true }
        }
    }

    private func again() {
        stage.rejoice(false)
        show(store.marker)
        withAnimation(.smooth(duration: 0.6)) { finale = false; busy = false }
    }

    /// Juz or surahs were ticked in the sheet.
    private func marked() {
        if store.log.isComplete { store.finish(); return celebrateAll() }
        if store.marker != page { turn(from: page, said: nil) }
    }

    private func pause(_ seconds: Double) async { try? await Task.sleep(for: .seconds(seconds)) }
}

/// The whole Quran has been read: a word from Rafeeq over the book.
private struct KhatmFinale: View {
    let again: () -> Void
    let close: () -> Void
    @State private var step = 0

    var body: some View {
        VStack(spacing: 0) {
            Spacer()
            Text(verbatim: "اَلْحَمْدُ لِلّٰهِ").font(AppFont.khatt(58)).foregroundStyle(HomeStyle.gold).rises(step > 0)
            Text(tr("khatmDoneText"))
                .homeFont(21, urdu: 25, .medium, relativeTo: .title3)
                .multilineTextAlignment(.center)
                .lineSpacing(4)
                .padding(.top, 14)
                .rises(step > 1)
            Text(tr("khatmFrom")).homeFont(15, urdu: 18, relativeTo: .subheadline).opacity(0.75).padding(.top, 10).rises(step > 2)
            Button(action: again) {
                Text(tr("khatmNew")).homeFont(18, urdu: 21, .semibold, relativeTo: .headline).foregroundStyle(Color(hex: 0x2A1A08))
                    .frame(maxWidth: 440).frame(height: 54).background(HomeStyle.gold, in: .capsule)
            }
            .buttonStyle(HomePress())
            .padding(.top, 26)
            .rises(step > 3)
            Button(action: close) { Text(tr("done")).homeFont(17, urdu: 20, .medium, relativeTo: .body).frame(maxWidth: .infinity).frame(height: 48).contentShape(.rect) }
                .rises(step > 3)
        }
        .padding(.horizontal, 24)
        .frame(maxWidth: .infinity)
        .background {
            LinearGradient(stops: [.init(color: .clear, location: 0.3), .init(color: Color(hex: 0x0C0603, opacity: 0.9), location: 0.68)], startPoint: .top, endPoint: .bottom).ignoresSafeArea()
        }
        .task {
            for i in 1...4 {
                try? await Task.sleep(for: .milliseconds(i == 1 ? 300 : 700))
                withAnimation(.easeOut(duration: 0.9)) { step = i }
            }
        }
    }
}

private extension View {
    func rises(_ on: Bool) -> some View { opacity(on ? 1 : 0).offset(y: on ? 0 : 14) }
}
