import SwiftUI

/// The picture as it will be shared, only smaller. It is drawn away from the main thread; the last
/// one stays until the next is ready.
struct SharePicture: View {
    let look: ShareLook
    let words: ShareWords?
    let width: CGFloat
    @Environment(\.palette) private var p
    @Environment(\.displayScale) private var scale
    @State private var painter = SharePainter()

    var body: some View {
        let size = look.shape.size
        let ask = words.map { SharePainter.Ask(look: look, words: $0, dark: look.dark(p.dark), px: Int((width * scale).rounded())) }
        let face = painter.shown?.ask.face
        ZStack {
            if let shown = painter.shown {
                Image(uiImage: shown.image).resizable().id(shown.ask.face).transition(.opacity)
            } else {
                HomeStyle.track
            }
        }
        .aspectRatio(size, contentMode: .fit)
        // Another design fades in; the words on it change at once, to follow a slider.
        .animation(.easeInOut(duration: 0.24), value: face)
        .onChange(of: ask, initial: true) { if let ask, ask.px > 0 { painter.draw(ask) } }
        .accessibilityElement()
        .accessibilityLabel(words.map { "\($0.name) \($0.reference)" } ?? "")
        .accessibilityAddTraits(.isImage)
    }
}

/// Draws what was asked for last, one picture at a time.
@MainActor @Observable
final class SharePainter {
    struct Ask: Equatable {
        let look: ShareLook
        let words: ShareWords
        let dark: Bool
        let px: Int

        /// What it looks like, whatever its words.
        var face: String { "\(look.design) \(look.shape) \(look.name == .none) \(dark)" }
    }

    private(set) var shown: (ask: Ask, image: UIImage)?
    @ObservationIgnored private var wanted: Ask?
    @ObservationIgnored private var busy = false

    func draw(_ ask: Ask) {
        wanted = ask
        guard !busy else { return }
        busy = true
        Task {
            while let next = wanted {
                wanted = nil
                if let image = await ShareCard.draw(next.look, next.words, dark: next.dark, px: next.px) { shown = (next, image) }
            }
            busy = false
        }
    }
}
