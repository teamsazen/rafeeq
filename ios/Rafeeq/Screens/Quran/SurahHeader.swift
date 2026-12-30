import RafeeqCore
import SwiftUI

/// A surah's opening on the reader's page, as in an old Quran: its name in calligraphy inside
/// the braid, with its name, meaning, place, ayahs and juz in words, Play as a medallion on the
/// braid's foot (Pause while it is reciting), and the bismillah where the surah opens with one.
struct SurahHeader: View {
    let surah: Surah
    /// The first ayah of it shown: a juz can begin inside a surah.
    let first: Ayah
    let play: () -> Void
    @Environment(\.palette) private var p
    @Environment(\.appLanguage) private var language

    /// Al-Fatiha counts the bismillah as its first ayah, and At-Tawba has none.
    private var opensWithBismillah: Bool { first.numberInSurah == 1 && surah.number != 1 && surah.number != 9 }

    var body: some View {
        let urdu = language.rtl
        let tone = p.name
        let makki = surah.revelationType.lowercased().contains("meccan")
        let name = urdu ? SurahNames.urdu[surah.number] : surah.englishName
        let meaning = urdu ? SurahNames.urduMeanings[surah.number] : surah.englishNameTranslation
        VStack(spacing: 0) {
            VStack(spacing: urdu ? 4 : 2) {
                SurahCalligraphy(surah: surah.number, size: 66, color: tone.ink)
                    .frame(height: 74)
                Text(verbatim: "\(name) · \(meaning)")
                    .homeFont(16, urdu: 20, .semibold, relativeTo: .headline)
                    .foregroundStyle(tone.text)
                    .accessibilityAddTraits(.isHeader)
                Text(verbatim: "\(tr(makki ? "meccan" : "medinan")) · \(tr("ayahsCount", localNumber(surah.ayahs.count))) · \(tr("juz")) \(localNumber(first.juz))")
                    .homeFont(14, urdu: 17, relativeTo: .subheadline)
                    .monospacedDigit()
                    .foregroundStyle(tone.text.opacity(0.66))
            }
            .lineLimit(1)
            .minimumScaleFactor(0.7)
            .dynamicTypeSize(...DynamicTypeSize.xLarge)
            .padding(.horizontal, 38)
            .padding(.top, 36)
            .padding(.bottom, 54)
            .frame(maxWidth: .infinity)
            .background { NameBraid(tone: tone, edge: 19, band: 12) }
            // On the middle of the braid's foot, 19 above the edge.
            .overlay(alignment: .bottom) { SurahPlayMedallion(surah: surah.number, play: play).offset(y: 6) }
            if opensWithBismillah {
                BismillahShape().fill(tone.ink)
                    .frame(height: 66)
                    .padding(.top, 22)
                    .padding(.bottom, 16)
                    .accessibilityElement()
                    .accessibilityLabel(tr("bismillah"))
            } else {
                Color.clear.frame(height: 20)
            }
        }
    }
}

/// Play on a small medallion in the braid's own colours; Pause while this surah is reciting.
private struct SurahPlayMedallion: View {
    let surah: Int
    let play: () -> Void
    @State private var audio = QuranAudio.shared
    @Environment(\.palette) private var p

    var body: some View {
        let state = audio.state
        let ours = !state.isComplete && state.isVisible && state.surahNumber == surah
        let playing = ours && state.isPlaying
        Button {
            if ours { audio.togglePlayPause() } else { play() }
        } label: {
            Image(systemName: playing ? "pause.fill" : "play.fill")
                .font(.system(size: 18))
                .foregroundStyle(NameTone.starInk)
                .contentTransition(.symbolEffect(.replace))
                .frame(width: 50, height: 50)
                .background {
                    Circle().fill(p.name.band).strokeBorder(NameTone.gold, lineWidth: 1.2)
                    Circle().inset(by: 4).strokeBorder(NameTone.gold.opacity(0.7), lineWidth: 0.6)
                }
                .contentShape(.circle)
        }
        .buttonStyle(HomePress(scale: 0.9))
        .animation(.smooth(duration: 0.25), value: playing)
        .accessibilityLabel(tr(playing ? "pause" : "play"))
    }
}
