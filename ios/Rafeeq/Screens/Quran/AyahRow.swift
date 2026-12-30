import RafeeqCore
import SwiftUI

/// An ayah on the reader's page: its number on a star and its actions, then the Arabic, the
/// transliteration and the translation. The ayah being recited lies on a band of gold, eased
/// in and out as the recitation moves on; a tap plays from it, or pauses it while it plays,
/// and holding it opens the view settings.
struct AyahRow: View {
    let ayah: Ayah
    let zoom: ReaderZoom
    let play: () -> Void
    let openSettings: () -> Void
    @State private var held = 0
    @Environment(Navigator.self) private var nav
    @Environment(\.palette) private var p
    @State private var audio = QuranAudio.shared
    @State private var cache = TranslationCache.shared

    var body: some View {
        let settings = RafeeqCore.Settings.shared
        let view = settings.quranView
        let state = audio.state
        let tone = p.name
        let current = state.currentAyah?.number == ayah.number
        // Opened from elsewhere: lit for a moment, half as strongly.
        let lit = !current && ReaderState.shared.lit == ayah.number
        let playing = current && state.isPlaying
        // On the ayah already chosen, play and pause carry on where it was.
        let tap = current && !state.isComplete ? { audio.togglePlayPause() } : play
        let bookmarked = settings.isBookmarked(surah: ayah.surahNumber, ayah: ayah.numberInSurah)
        let edition = view.translationEditionId
        let key = TranslationCache.key(ayah.surahNumber, edition)
        let quiet = tone.text.opacity(0.55)

        VStack(alignment: .leading, spacing: 8) {
            HStack(spacing: 0) {
                StarNumber(number: ayah.numberInSurah)
                    .accessibilityLabel(tr("ayahNumber", localNumber(ayah.numberInSurah)))
                Spacer(minLength: 0)
                Button(action: tap) {
                    ZStack {
                        if playing {
                            PlayingWave(color: tone.label).transition(.scale(scale: 0.5).combined(with: .opacity))
                        } else {
                            Image(systemName: "play").foregroundStyle(current ? tone.label : quiet)
                                .transition(.scale(scale: 0.5).combined(with: .opacity))
                        }
                    }
                    .actionPlace()
                }
                .accessibilityLabel(tr(playing ? "pauseAudio" : "playAudio"))
                Button {
                    settings.toggleBookmark(surah: ayah.surahNumber, ayah: ayah.numberInSurah)
                } label: {
                    Image(systemName: bookmarked ? "bookmark.fill" : "bookmark")
                        .foregroundStyle(bookmarked ? tone.label : quiet)
                        .symbolEffect(.bounce, value: bookmarked)
                        .contentTransition(.symbolEffect(.replace))
                        .actionPlace()
                }
                .accessibilityLabel(tr(bookmarked ? "removeBookmark" : "bookmarkAyah"))
                // Kept: a firm tap; let go: a light one.
                .haptic(trigger: bookmarked) { _, now in now ? .impact(weight: .medium) : .impact(weight: .light) }
                Button {
                    nav.push(.ayahPicture(surah: ayah.surahNumber, ayah: ayah.numberInSurah))
                } label: {
                    Image(systemName: "square.and.arrow.up").foregroundStyle(quiet).actionPlace()
                }
                .accessibilityLabel(tr("share"))
            }
            .buttonStyle(.borderless)
            // The icons' own room reaches past the text's edge, so that they end where it does.
            .padding(.trailing, -10)
            QuranArabic(ayah: ayah, size: view.arabicFontSize * zoom.factor, color: p.dark ? Color(hex: 0xFBF4E2) : Color(hex: 0x0A2F2C))
            AyahTransliteration(ayah: ayah, color: tone.label, zoom: zoom.factor)
            if view.showTranslation, let value = cache.texts[key]?[ayah.number], !value.isEmpty {
                TranslationFlow(text: value, edition: edition, size: view.translationFontSize * zoom.factor, color: tone.text.opacity(0.8))
            }
        }
        .padding(.horizontal, 16)
        .padding(.top, 8)
        .padding(.bottom, 18)
        .background {
            (p.dark ? NameTone.gold.opacity(0.13) : Color(hex: 0xF8ECCD)).opacity(current ? 1 : lit ? 0.6 : 0)
        }
        .animation(.smooth(duration: 0.45), value: current)
        .animation(.smooth(duration: 0.3), value: playing)
        .animation(.easeOut(duration: lit ? 0.25 : 0.8), value: lit)
        .contentShape(.rect)
        .onTapGesture(perform: tap)
        .onLongPressGesture(minimumDuration: 0.45) {
            // Two fingers resting on the page are about to zoom.
            guard !zoom.pinching else { return }
            held += 1
            openSettings()
        }
        .haptic(.impact(weight: .medium), trigger: held)
        .accessibilityAction(named: tr("viewSettings"), openSettings)
        .loadsTransliteration(of: ayah.surahNumber)
        .task(id: view.showTranslation ? key : "") {
            if view.showTranslation { await cache.load(ayah.surahNumber, edition) }
        }
    }
}

private extension View {
    /// An action's icon in the middle of a finger's room.
    func actionPlace() -> some View {
        font(.system(size: 17, weight: .medium)).frame(width: 42, height: 44).contentShape(.rect)
    }
}
