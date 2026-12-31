import RafeeqCore
import SwiftUI

/// The onboarding's film, filling the screen, with Skip at its top until all of it has been seen, and
/// Get Started only then, which opens into [steps], or, given [leave], goes straight into the app. What is felt runs on the same clock as what is seen.
struct OnboardingFilm<Steps: View>: View {
    let film: FilmClock
    var leave: (() -> Void)?
    @ViewBuilder let steps: () -> Steps
    @State private var leaves = 0
    @Environment(\.accessibilityReduceMotion) private var still
    @Environment(\.displayScale) private var scale
    @Environment(\.appLanguage) private var language

    /// Where on the film's page the button is, and the top of the page it opens into.
    private static var button: Double { 758 }
    private static var sheet: Double { 300 }

    var body: some View {
        // The film goes to the screen's edges; the steps' buttons keep clear of its foot.
        GeometryReader { screen in
            page(foot: max(screen.safeAreaInsets.bottom, 16)).ignoresSafeArea()
        }
        .onDisappear { film.pause() }
        .haptic(.impact(weight: .medium), trigger: film.started)
        .haptic(.impact(weight: .medium), trigger: leaves)
    }

    private func go() {
        guard let leave else { return film.start() }
        film.pause()
        leaves += 1
        leave()
    }

    private func page(foot: Double) -> some View {
        GeometryReader { geo in
            let size = geo.size, unit = min(size.width / filmWide, size.height / filmTall), left = (size.width - filmWide * unit) / 2
            ZStack(alignment: .top) {
                FilmCanvas(film: film, language: language, unit: unit, left: left)
                if film.started {
                    FilmOpening(film: film, unit: unit, left: left, button: Self.button, sheet: Self.sheet) { steps().padding(.bottom, foot) }
                } else {
                    if film.skippable { skip(unit).transition(.opacity) }
                    if film.ready { start(unit).offset(y: Self.button * unit).transition(still ? .opacity : .opacity.combined(with: .offset(y: 36))) }
                }
            }
            .animation(.easeOut(duration: 0.5), value: film.skippable)
            .animation(.smooth(duration: 0.6), value: film.ready)
            .task(id: still) { await film.play(scale: scale * max(unit, 1), still: still) }
        }
    }

    private func skip(_ u: Double) -> some View {
        HStack {
            Spacer()
            Button { go() } label: {
                Text(tr("filmSkip"))
                    .font(filmFont(15 * u, 17 * u))
                    .foregroundStyle(film.dawned ? Color(hex: 0x0A4F48) : .white)
                    .padding(.horizontal, 15 * u)
                    .frame(height: 34 * u)
                    .background(film.dawned ? Color(hex: 0x0D5F54, opacity: 0.1) : .white.opacity(0.17), in: .capsule)
                    .padding(8 * u)
                    .contentShape(.rect)
            }
            .buttonStyle(FilmPress())
        }
        .padding(.horizontal, 10 * u)
        .padding(.top, 50 * u)
    }

    private func start(_ u: Double) -> some View {
        Button { go() } label: {
            Text(tr("getStarted"))
                .font(filmFont(18 * u, 20 * u))
                .foregroundStyle(.white)
                .frame(width: 353 * u, height: 58 * u)
                .background(filmButton, in: .capsule)
        }
        .buttonStyle(FilmPress())
    }

    private func filmFont(_ size: Double, _ urdu: Double) -> Font {
        language.rtl ? .custom(AppFont.urduName, fixedSize: urdu).weight(.semibold) : .system(size: size, weight: .semibold)
    }
}

private let filmButton = Color(hex: 0x0F7370)

private struct FilmPress: ButtonStyle {
    func makeBody(configuration: Configuration) -> some View {
        configuration.label
            .scaleEffect(configuration.isPressed ? 0.97 : 1)
            .animation(.easeOut(duration: 0.12), value: configuration.isPressed)
    }
}

/// The film itself. Apart from the rest, so that only this is worked out anew at every frame.
private struct FilmCanvas: View {
    let film: FilmClock
    let unit, left: Double
    @State private var words: FilmWords
    @Environment(\.colorScheme) private var scheme

    init(film: FilmClock, language: AppLanguage, unit: Double, left: Double) {
        self.film = film
        self.unit = unit
        self.left = left
        _words = State(initialValue: FilmWords(language))
    }

    var body: some View {
        let at = film.at, open = film.open, over = film.over, overAlpha = film.overAlpha, pictures = film.pictures, words = words, dark = scheme == .dark
        Canvas { c, size in
            let pen = FilmPen(pictures: pictures, words: words, dark: dark, size: size, unit: unit, left: left)
            pen.draw(c, at, open: open)
            pen.layer(c, overAlpha) { pen.draw($0, over) }
        }
        .background(Color(hex: 0x070D26))
        .accessibilityElement()
        .accessibilityLabel(said)
        .accessibilityAddTraits(.updatesFrequently)
        .accessibilityHidden(film.started)
    }

    /// What the film shows now, said aloud to whoever can't see it.
    private var said: String {
        let now = film.part
        return now < 0 ? tr("onboardingAppName") : "\(words.titles[now < 4 ? 0 : now < 6 ? 1 : 2]). \(words.lines[now])"
    }
}

/// The button as it opens into the page of the steps.
private struct FilmOpening<Steps: View>: View {
    let film: FilmClock
    let unit, left, button, sheet: Double
    @ViewBuilder let steps: () -> Steps

    var body: some View {
        let open = film.open, shown = min(max(open, 0), 1)
        ZStack(alignment: .top) {
            Color(uiColor: .systemGroupedBackground)
            filmButton.opacity(1 - min(shown * 1.8, 1))
            steps()
                .padding(.top, sheet * unit)
                .opacity(part(open, 0.35, 0.95))
                .offset(y: (button - sheet) * unit * (1 - open))
        }
        .clipShape(FilmOpeningShape(open: open, unit: unit, left: left, button: button, sheet: sheet))
        .allowsHitTesting(open > 0.8)
    }
}

/// From the button's place and shape to the page of the steps, round at the top.
private struct FilmOpeningShape: Shape {
    let open, unit, left, button, sheet: Double

    func path(in rect: CGRect) -> Path {
        let x = max(mix(left + 20 * unit, 0, open), 0), y = mix(button, sheet, open) * unit
        let foot = min(mix((button + 58) * unit, rect.height, open), rect.height), corner = mix(29, 36, open) * unit, square = corner * (1 - min(max(open, 0), 1))
        let box = CGRect(x: x, y: y, width: rect.width - x * 2, height: foot - y)
        return UnevenRoundedRectangle(topLeadingRadius: corner, bottomLeadingRadius: square, bottomTrailingRadius: square, topTrailingRadius: corner, style: .continuous).path(in: box)
    }
}
