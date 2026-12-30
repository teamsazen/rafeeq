import RafeeqCore
import SwiftUI

/// The Tilawat screen over the whole app while it is open: it rises from the mini player.
struct TilawatHost: View {
    @Environment(Navigator.self) private var nav
    @Environment(\.accessibilityReduceMotion) private var still

    var body: some View {
        GeometryReader { room in
            if nav.listening {
                // Down past the system's bars, which the wall runs under.
                let away = room.size.height + room.safeAreaInsets.top + room.safeAreaInsets.bottom
                TilawatScreen()
                    .frame(width: room.size.width, height: room.size.height)
                    .transition(still ? .opacity : .offset(y: away))
                    .accessibilityAddTraits(.isModal)
            }
        }
    }
}

/// For listening: the ayah being recited, large on a wall the light falls on through a carved
/// screen, with its translation; under it play, as a medallion on the braid, then the reciter,
/// the ayah's repeats and the sleep timer. The ayahs turn like a mushaf's pages (a swipe to the
/// right goes on), a swipe down goes back to where the app was, two fingers set the size, and
/// holding the ayah opens the view settings.
private struct TilawatScreen: View {
    @Environment(Navigator.self) private var nav
    @Environment(\.palette) private var p
    @Environment(\.appLanguage) private var language
    @Environment(\.accessibilityReduceMotion) private var still
    @State private var audio = QuranAudio.shared
    @State private var zoom = ReaderZoom()
    @State private var sheet: ReaderSheet?
    @State private var atTop = true
    @State private var held = 0
    @State private var turns = 0
    /// The way the finger turned the page, until the new ayah is in: 1 to the next, -1 to the one before.
    @State private var turn: CGFloat = 0
    @GestureState(resetTransaction: Transaction(animation: .spring(response: 0.36, dampingFraction: 0.86))) private var pull = Pull()

    /// A finger on the screen: which way it set off, and how far it has gone.
    private struct Pull {
        enum Way { case side, down, none }
        var way: Way?
        var by: CGFloat = 0
        var side: CGFloat { way == .side ? by : 0 }
        var down: CGFloat { way == .down ? by : 0 }
    }

    var body: some View {
        let state = audio.state
        let tone = p.dark ? WallTone.moon : .sun
        VStack(spacing: 0) {
            header(state, tone)
            if let ayah = state.currentAyah {
                page(ayah, tone)
                PlayBand(state: state, tone: tone)
                Spacer(minLength: 14).frame(maxHeight: 44)
                TilawatFoot(state: state, tone: tone) { sheet = .reciter }
                    .frame(maxWidth: ReadableWidth.reading)
                    .padding(.horizontal, 20)
                    .padding(.bottom, 6)
            } else {
                silence(tone)
            }
        }
        .frame(maxWidth: .infinity, maxHeight: .infinity)
        .background {
            TilawatWall(tone: tone, moving: state.isPlaying && !still)
                .clipShape(.rect(cornerRadius: pull.down > 0 ? 44 : 0, style: .continuous))
                .ignoresSafeArea()
        }
        .contentShape(.rect)
        .offset(y: pull.down)
        .simultaneousGesture(drag)
        .foregroundStyle(tone.ink)
        .haptic(.selection, trigger: turns)
        .accessibilityAction(.escape) { nav.listen(false) }
        .sheet(item: $sheet) { which in
            ReaderSheetFrame {
                switch which {
                case .section: QuranSectionPickerScreen(juz: state.scope == .juz, audio: true)
                case .surah: QuranSectionPickerScreen(juz: false, audio: true)
                case .juz: QuranSectionPickerScreen(juz: true, audio: true)
                case .ayah: QuranAyahPickerScreen(audio: true)
                case .settings: QuranSettingsScreen()
                case .translation: TranslationPickerScreen(forPicture: false)
                case .reciter: ChooseReciterScreen()
                }
            }
        }
    }

    // MARK: - Parts

    /// Back down, the surah in calligraphy (a tap chooses another), and the menu.
    private func header(_ state: AudioState, _ tone: WallTone) -> some View {
        HStack(spacing: 8) {
            Button { nav.listen(false) } label: { round("chevron.down", tone) }
                .buttonStyle(HomePress(scale: 0.9))
                .keyboardShortcut(.cancelAction)
                .accessibilityLabel(tr("back"))
            Button { sheet = .section } label: {
                Group {
                    if let surah = state.currentAyah?.surahNumber {
                        SurahCalligraphy(surah: surah, size: 42, color: tone.ink).id(surah).transition(.opacity)
                    } else {
                        Text(tr("tilawat")).homeFont(17, urdu: 22, .semibold, relativeTo: .headline)
                    }
                }
                .frame(maxWidth: .infinity, minHeight: 44)
                .contentShape(.rect)
            }
            .buttonStyle(.plain)
            .accessibilityLabel(state.ayahs.isEmpty ? tr("tilawat") : playingTitle(state))
            .animation(.smooth(duration: 0.35), value: state.currentAyah?.surahNumber)
            Menu {
                if state.currentAyah != nil {
                    Button(tr("readHere"), systemImage: "book") { readHere() }
                }
                ReaderMenuItems { sheet = $0 }
                if state.currentAyah != nil {
                    Button(tr("stop"), systemImage: "stop.fill", role: .destructive) {
                        nav.listen(false)
                        audio.stop()
                    }
                }
            } label: {
                round("ellipsis", tone)
            }
            .accessibilityLabel(tr("moreOptions"))
        }
        .padding(.horizontal, HomeStyle.side)
        .padding(.vertical, 6)
    }

    private func round(_ symbol: String, _ tone: WallTone) -> some View {
        Image(systemName: symbol)
            .font(.system(size: 17, weight: .semibold))
            .foregroundStyle(tone.ink)
            .frame(width: 44, height: 44)
            .background(tone.button, in: .circle)
            .contentShape(.circle)
    }

    /// The ayah in the middle of the room it has; a long one scrolls there.
    private func page(_ ayah: Ayah, _ tone: WallTone) -> some View {
        GeometryReader { room in
            ZStack {
                ScrollView {
                    TilawatAyah(ayah: ayah, zoom: zoom.factor, tone: tone)
                        .padding(.horizontal, 24)
                        .padding(.vertical, 14)
                        .frame(maxWidth: ReadableWidth.reading)
                        .frame(maxWidth: .infinity, minHeight: room.size.height)
                        .contentShape(.rect)
                        .onTapGesture { audio.togglePlayPause() }
                        .onLongPressGesture(minimumDuration: 0.45) {
                            guard !zoom.pinching else { return }
                            held += 1
                            sheet = .settings
                        }
                        .onGeometryChange(for: Bool.self) { $0.frame(in: .scrollView).minY > -2 } action: { atTop = $0 }
                }
                .scrollBounceBehavior(.basedOnSize)
                .scrollIndicators(.hidden)
                .scrollDisabled(zoom.pinching || pull.side != 0 || pull.down > 0)
                .id(ayah.number)
                .transition(turning(room.size.width))
                .offset(x: pull.side * 0.7)
                .opacity(1 - min(abs(pull.side) / 500, 0.5))
                .accessibilityAction(named: tr("next")) { audio.nextOrNextSelection() }
                .accessibilityAction(named: tr("previous")) { audio.previousOrPreviousSelection() }
                .accessibilityAction(named: tr("viewSettings")) { sheet = .settings }
            }
            .animation(.smooth(duration: 0.5), value: ayah.number)
        }
        .mask {
            // A long ayah goes softly under the edges.
            VStack(spacing: 0) {
                LinearGradient(colors: [.clear, .black], startPoint: .top, endPoint: .bottom).frame(height: 14)
                Color.black
                LinearGradient(colors: [.black, .clear], startPoint: .top, endPoint: .bottom).frame(height: 14)
            }
        }
        .simultaneousGesture(
            MagnifyGesture(minimumScaleDelta: 0.005)
                .onChanged { zoom.change(to: $0.magnification, at: 0) }
                .onEnded { _ in zoom.end() }
        )
        .haptic(.selection, trigger: zoom.ends)
        .haptic(.impact(weight: .medium), trigger: held)
        .onChange(of: ayah.number) { atTop = true }
        .task(id: turns) {
            try? await Task.sleep(for: .milliseconds(600))
            if !Task.isCancelled { turn = 0 }
        }
    }

    /// Nothing is being recited: opened from the search, or stopped by the sleep timer.
    private func silence(_ tone: WallTone) -> some View {
        VStack(spacing: 18) {
            Text(tr("noQuranAudioPlaying")).homeFont(17, urdu: 22, relativeTo: .body)
            Button { sheet = .surah } label: {
                Text(tr("chooseSurah"))
                    .homeFont(16, urdu: 21, .semibold, relativeTo: .body)
                    .foregroundStyle(NameTone.starInk)
                    .padding(.horizontal, 22)
                    .frame(minHeight: 48)
                    .background(tone.band, in: .capsule)
                    .overlay { Capsule().strokeBorder(NameTone.gold, lineWidth: 1) }
            }
            .buttonStyle(HomePress(scale: 0.95))
        }
        .multilineTextAlignment(.center)
        .padding(24)
        .frame(maxWidth: .infinity, maxHeight: .infinity)
    }

    // MARK: - Turning and closing

    /// By itself the next ayah comes softly out of the light; by a finger the pages follow it.
    private func turning(_ width: CGFloat) -> AnyTransition {
        if still { return .opacity }
        let way: CGFloat = pull.side == 0 ? turn : pull.side > 0 ? 1 : -1
        guard way != 0 else { return AnyTransition(.blurReplace) }
        return .asymmetric(insertion: .offset(x: -way * width).combined(with: .opacity), removal: .offset(x: way * width).combined(with: .opacity))
    }

    private var drag: some Gesture {
        DragGesture(minimumDistance: 12)
            .updating($pull) { value, pull, _ in
                guard !zoom.pinching else {
                    pull = Pull(way: Pull.Way.none)
                    return
                }
                let to = value.translation
                if pull.way == nil {
                    if abs(to.width) > abs(to.height) {
                        pull.way = audio.state.currentAyah == nil ? Pull.Way.none : .side
                    } else {
                        pull.way = to.height > 0 && atTop ? .down : Pull.Way.none
                    }
                }
                pull.by = pull.way == .down ? max(0, to.height) : to.width
            }
            .onEnded { value in
                let to = value.translation, end = value.predictedEndTranslation
                guard !zoom.pinching else { return }
                if pull.way == .side || (pull.way == nil && abs(to.width) > abs(to.height)) {
                    guard abs(end.width) > 130, end.width * to.width > 0 else { return }
                    turns += 1
                    turn = to.width > 0 ? 1 : -1
                    // As in a mushaf, the next page comes from the left.
                    if to.width > 0 { audio.nextOrNextSelection() } else { audio.previousOrPreviousSelection() }
                } else if pull.way != Pull.Way.none, atTop, end.height > 240, to.height > 0 {
                    nav.listen(false)
                }
            }
    }

    /// The reader at the ayah being recited.
    private func readHere() {
        guard let ayah = audio.state.currentAyah else { return }
        let juz = audio.state.scope == .juz ? audio.state.scopeNumber : nil
        if case .quranReader = nav.path.last {
            ReaderState.shared.section = juz.map { .juz($0) } ?? .surah(ayah.surahNumber)
            ReaderState.shared.jumpTo = ayah.number
        } else if let juz {
            nav.push(.quranReader(surah: nil, ayah: ayah.number, juz: juz))
        } else {
            nav.push(.quranReader(surah: ayah.surahNumber, ayah: ayah.numberInSurah, juz: nil))
        }
        nav.listen(false)
    }
}

/// The Arabic, then the transliteration and the translation where the view settings show them,
/// each line centred.
private struct TilawatAyah: View {
    let ayah: Ayah
    let zoom: CGFloat
    let tone: WallTone
    @State private var cache = TranslationCache.shared

    var body: some View {
        let view = RafeeqCore.Settings.shared.quranView
        let edition = view.translationEditionId
        let key = TranslationCache.key(ayah.surahNumber, edition)
        VStack(spacing: 14) {
            // Larger than on the reader's page: it is read from further away.
            QuranArabic(ayah: ayah, size: view.arabicFontSize * 1.35 * zoom, color: tone.ink, centered: true)
            AyahTransliteration(ayah: ayah, color: tone.accent, zoom: zoom * 1.05, centered: true)
            if view.showTranslation, let value = cache.texts[key]?[ayah.number], !value.isEmpty {
                TranslationFlow(text: value, edition: edition, size: view.translationFontSize * 1.05 * zoom, color: tone.ink.opacity(0.92), centered: true)
            }
        }
        .loadsTransliteration(of: ayah.surahNumber)
        .task(id: view.showTranslation ? key : "") {
            if view.showTranslation { await cache.load(ayah.surahNumber, edition) }
        }
    }
}

/// The braid from edge to edge with play on it as a medallion; the gold round it is how much of
/// the ayah has been recited.
private struct PlayBand: View {
    let state: AudioState
    let tone: WallTone
    @State private var taps = 0

    var body: some View {
        let waiting = state.isLoading || state.isBuffering
        Button {
            taps += 1
            QuranAudio.shared.togglePlayPause()
        } label: {
            ZStack {
                Circle().fill(tone.band)
                AyahRing(state: state)
                Circle().inset(by: 9.5).strokeBorder(NameTone.gold, lineWidth: 0.8)
                if waiting {
                    ProgressView().tint(NameTone.starInk).transition(.opacity)
                } else {
                    Image(systemName: state.isPlaying ? "pause.fill" : "play.fill")
                        .font(.system(size: 27, weight: .semibold))
                        .foregroundStyle(NameTone.starInk)
                        .contentTransition(.symbolEffect(.replace))
                        .transition(.opacity)
                }
            }
            .frame(width: 86, height: 86)
            .shadow(color: .black.opacity(0.26), radius: 10, y: 6)
            .contentShape(.circle)
        }
        .buttonStyle(HomePress(scale: 0.93))
        .animation(.smooth(duration: 0.25), value: waiting)
        .accessibilityLabel(tr(state.isPlaying ? "pause" : "play"))
        .haptic(.impact(flexibility: .soft, intensity: 0.8), trigger: taps)
        .frame(maxWidth: .infinity)
        .background {
            BraidBand(color: tone.band)
                .frame(height: 20)
                .shadow(color: .black.opacity(0.22), radius: 7, y: 4)
                .ignoresSafeArea(.container, edges: .horizontal)
        }
    }
}

/// The ayah's progress round the medallion, running on smoothly between the player's reports.
private struct AyahRing: View {
    let state: AudioState
    @State private var reportedAt = Date()

    var body: some View {
        ZStack {
            Circle().inset(by: 3).stroke(NameTone.gold.opacity(0.3), lineWidth: 4)
            TimelineView(.animation(minimumInterval: 1 / 60, paused: !state.isPlaying)) { context in
                Circle().inset(by: 3)
                    .trim(from: 0, to: fraction(at: context.date))
                    .stroke(NameTone.gold, style: StrokeStyle(lineWidth: 4, lineCap: .round))
                    .rotationEffect(.degrees(-90))
            }
        }
        .onChange(of: state.position) { reportedAt = Date() }
        .environment(\.layoutDirection, .leftToRight)
    }

    private func fraction(at now: Date) -> Double {
        if state.isComplete { return 1 }
        let duration = state.effectiveDuration
        guard duration > 0 else { return 0 }
        let running = state.isPlaying && !state.isBuffering && state.duration > 0
        let ahead = running ? min(250, now.timeIntervalSince(reportedAt) * 1000) : 0
        return min(1, max(0, (Double(state.position) + ahead) / Double(duration)))
    }
}

/// One side of the names' braid (NameBraid), from edge to edge.
private struct BraidBand: View {
    let color: Color

    var body: some View {
        Canvas { context, size in
            let gold = GraphicsContext.Shading.color(NameTone.gold)
            let middle = size.height / 2, step: CGFloat = 24
            context.fill(Path(CGRect(origin: .zero, size: size)), with: .color(color))
            // Counted from the middle, so that both sides of the medallion match.
            let loops = Int((size.width / 2 / step).rounded(.up))
            var waves = Path(), dots = Path()
            for swing in [size.height * 0.47, -size.height * 0.47] {
                waves.move(to: CGPoint(x: size.width / 2 - CGFloat(loops) * step, y: middle))
                for i in -loops..<loops {
                    let from = size.width / 2 + CGFloat(i) * step, off = i.isMultiple(of: 2) ? swing : -swing
                    waves.addCurve(to: CGPoint(x: from + step, y: middle), control1: CGPoint(x: from + step * 0.32, y: middle + off), control2: CGPoint(x: from + step * 0.68, y: middle + off))
                }
            }
            for i in -loops..<loops {
                dots.addEllipse(in: CGRect(x: size.width / 2 + (CGFloat(i) + 0.5) * step - 1.4, y: middle - 1.4, width: 2.8, height: 2.8))
            }
            context.stroke(waves, with: gold, lineWidth: 1.2)
            context.fill(dots, with: gold)
            for y in [1, size.height - 1] {
                context.stroke(Path { $0.move(to: CGPoint(x: 0, y: y)); $0.addLine(to: CGPoint(x: size.width, y: y)) }, with: gold, lineWidth: 1.2)
            }
        }
        .accessibilityHidden(true)
    }
}

/// The reciter (a tap changes them; while the sleep timer is on, when it stops), how often each
/// ayah is recited, and the sleep timer.
private struct TilawatFoot: View {
    let state: AudioState
    let tone: WallTone
    let chooseReciter: () -> Void
    @State private var audio = QuranAudio.shared
    @Environment(\.appLanguage) private var language

    var body: some View {
        HStack(spacing: 2) {
            Button(action: chooseReciter) {
                HStack(spacing: 11) {
                    ReciterPhoto(reciter: state.reciter, size: 46)
                        .overlay { Circle().strokeBorder(NameTone.gold, lineWidth: 1.5) }
                    VStack(alignment: .leading, spacing: 1) {
                        Text(language.rtl ? state.reciter.nativeName : state.reciter.englishName)
                            .homeFont(16, urdu: 19, .semibold, relativeTo: .callout)
                        SleepLine(tone: tone)
                    }
                    .lineLimit(1)
                    .minimumScaleFactor(0.85)
                    Spacer(minLength: 0)
                }
                .contentShape(.rect)
            }
            .buttonStyle(HomePress(scale: 0.98))
            .accessibilityHint(tr("changeReciter"))
            Menu {
                Picker(tr("repeatAyah"), selection: Binding { audio.repeats } set: { audio.setRepeats($0) }) {
                    Text(tr("repeatOff")).tag(1)
                    ForEach([3, 5], id: \.self) { Text(tr("repeatTimes", localNumber($0))).tag($0) }
                    Text(tr("repeatEndless")).tag(0)
                }
                .pickerStyle(.inline)
            } label: {
                icon("repeat", on: audio.repeats != 1)
                    .overlay(alignment: .topTrailing) {
                        if audio.repeats != 1 {
                            Text(verbatim: audio.repeats == 0 ? "∞" : localNumber(audio.repeats))
                                .font(.system(size: 11, weight: .bold))
                                .foregroundStyle(tone.onAccent)
                                .frame(minWidth: 17, minHeight: 17)
                                .background(tone.accent, in: .circle)
                                .offset(x: -3, y: 4)
                        }
                    }
            }
            .menuOrder(.fixed)
            .accessibilityLabel(tr("repeatAyah"))
            .accessibilityValue(audio.repeats == 1 ? tr("repeatOff") : audio.repeats == 0 ? tr("repeatEndless") : tr("repeatTimes", localNumber(audio.repeats)))
            Menu {
                Section(tr("sleepTimer")) {
                    ForEach([15, 30], id: \.self) { m in choice(tr("sleepTimerMinutes", localNumber(m)), .minutes(m)) }
                    choice(tr("sleepTimerHours_one", localNumber(1)), .minutes(60))
                    choice(tr("sleepTimerHours_other", localNumber(2)), .minutes(120))
                    choice(tr(state.scope == .juz ? "sleepEndOfJuz" : "sleepEndOfSurah"), .endOfSection)
                }
                if audio.sleep != nil {
                    Button(tr("sleepTimerOff"), systemImage: "xmark", role: .destructive) { audio.setSleep(nil) }
                }
            } label: {
                icon(audio.sleep == nil ? "moon" : "moon.fill", on: audio.sleep != nil)
            }
            .menuOrder(.fixed)
            .accessibilityLabel(tr("sleepTimer"))
        }
        .haptic(.selection, trigger: audio.repeats)
        .haptic(trigger: audio.sleep) { _, new in new != nil ? .success : nil }
    }

    private func icon(_ symbol: String, on: Bool) -> some View {
        Image(systemName: symbol)
            .font(.system(size: 20, weight: .medium))
            .foregroundStyle(on ? tone.accent : tone.ink.opacity(0.8))
            .contentTransition(.symbolEffect(.replace))
            .frame(width: 48, height: 48)
            .contentShape(.rect)
    }

    private func choice(_ title: String, _ timer: SleepTimer) -> some View {
        Button { audio.setSleep(timer) } label: {
            if audio.sleep == timer { Label(title, systemImage: "checkmark") } else { Text(title) }
        }
    }
}

/// "Change Reciter"; while the sleep timer is on, "Stops in 14:59" or "Stops at the end".
private struct SleepLine: View {
    let tone: WallTone
    @State private var audio = QuranAudio.shared

    var body: some View {
        Group {
            switch audio.sleep {
            case .endOfSection:
                Text(tr("sleepStopsAtEnd")).foregroundStyle(tone.accent)
            case .minutes:
                TimelineView(.periodic(from: .now, by: 1)) { context in
                    let left = max(0, Int((audio.sleepEnds ?? context.date).timeIntervalSince(context.date).rounded()))
                    let clock = "\(localNumber(left / 60)):\(left % 60 < 10 ? localNumber(0) : "")\(localNumber(left % 60))"
                    Text(tr("sleepStopsIn", clock)).monospacedDigit().foregroundStyle(tone.accent)
                }
            case nil:
                Text(tr("changeReciter")).foregroundStyle(tone.quiet)
            }
        }
        .homeFont(13, urdu: 16, relativeTo: .footnote)
    }
}
