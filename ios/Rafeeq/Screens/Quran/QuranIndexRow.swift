import SwiftUI

/// A surah's or juz's row: its number on a star, the name and a line under it, [end] (its name in
/// Arabic) and the play button.
struct QuranIndexRow<End: View>: View {
    let number: Int
    let title: String
    let subtitle: String
    let scope: PlaybackScope
    let open: () -> Void
    @ViewBuilder let end: End
    @Environment(\.palette) private var p

    var body: some View {
        let tone = p.name
        HStack(spacing: 0) {
            Button(action: open) {
                HStack(spacing: 11) {
                    StarNumber(number: number)
                    VStack(alignment: .leading, spacing: 1) {
                        Text(title)
                            .homeFont(18, urdu: 21, .semibold, relativeTo: .body)
                            .foregroundStyle(tone.text)
                        Text(subtitle)
                            .homeFont(14, urdu: 16, relativeTo: .subheadline)
                            .foregroundStyle(tone.text.opacity(0.66))
                    }
                    .lineLimit(1)
                    .minimumScaleFactor(0.8)
                    .frame(maxWidth: .infinity, alignment: .leading)
                    end
                }
                .padding(.leading, 12)
                .padding(.vertical, 5)
                .frame(minHeight: 70)
                .contentShape(.rect)
                .accessibilityElement(children: .combine)
            }
            .buttonStyle(HomePress(scale: 0.98))
            QuranPlayButton(scope: scope, number: number, title: title)
        }
    }
}

/// A row's play button. On the surah or juz playing it pauses and resumes, shows a wave while
/// reciting, and offers the next one once it has ended.
private struct QuranPlayButton: View {
    let scope: PlaybackScope
    let number: Int
    let title: String
    @State private var audio = QuranAudio.shared
    @Environment(Navigator.self) private var nav
    @Environment(\.palette) private var p

    private enum Look { case play, wave, loading, next }

    var body: some View {
        let state = audio.state
        let active = state.isVisible && state.scope == scope && state.scopeNumber == number
        let look: Look = !active ? .play
            : state.isComplete && state.canPlayNextSelection ? .next
            : state.isLoading || state.isBuffering ? .loading
            : state.isPlaying ? .wave : .play
        Button { press(active, look) } label: {
            ZStack {
                switch look {
                case .play: Image(systemName: "play.fill").font(.system(size: 17)).transition(change)
                case .wave: PlayingWave(color: p.name.label).transition(change)
                case .loading: ProgressView().controlSize(.small).transition(change)
                case .next: Image(systemName: "forward.end.fill").font(.system(size: 17)).transition(change)
                }
            }
            .foregroundStyle(p.name.label)
            .frame(width: 48, height: 48)
            .contentShape(.rect)
            .animation(.snappy(duration: 0.25), value: look)
        }
        .buttonStyle(HomePress(scale: 0.85))
        .accessibilityLabel("\(tr(look == .next ? "next" : look == .wave ? "pause" : "play")), \(title)")
    }

    private var change: AnyTransition { .scale(scale: 0.5).combined(with: .opacity) }

    /// Starting one opens it in the reader, which follows the recitation.
    private func press(_ active: Bool, _ look: Look) {
        if look == .next {
            Task { await audio.playAdjacent(1) }
        } else if active {
            audio.togglePlayPause()
        } else {
            nav.push(.quranReader(surah: scope == .surah ? number : nil, ayah: nil, juz: scope == .juz ? number : nil))
            Task { if scope == .surah { await audio.playSurah(number) } else { await audio.playJuz(number) } }
        }
    }
}
