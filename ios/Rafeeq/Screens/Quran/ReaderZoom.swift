import RafeeqCore
import SwiftUI

/// The sizes the Quran's texts can be set to, by the sliders and by two fingers.
enum QuranSizes {
    static let arabic = 18.0...60.0
    static let translation = 11.0...36.0
    static let transliteration = 10.0...30.0
}

/// Two fingers on a page make its words bigger or smaller, inside its [limits], and [save] keeps
/// the new size once the fingers lift. On the reader these are the Quran's view settings, and the
/// ayah under the fingers stays under them while the page around it is set again.
@MainActor @Observable
final class ReaderZoom {
    /// What the fingers have made of the kept sizes, 1 when they are off the page.
    private(set) var factor = 1.0
    private(set) var pinching = false
    /// The held row, and how far down it the fingers are. Kept until the words have settled.
    private(set) var held: String?
    private(set) var fraction = 0.0
    /// Counts the times an end was reached, for the haptic.
    private(set) var ends = 0

    @ObservationIgnored var rows: [String: CGRect] = [:]
    @ObservationIgnored private var fingers = 0.0
    @ObservationIgnored private var atEnd = false
    @ObservationIgnored private var letGo: Task<Void, Never>?
    @ObservationIgnored private let limits: () -> (Double, Double)
    @ObservationIgnored private let save: (Double) -> Void

    init(limits: @escaping () -> (Double, Double) = { ReaderZoom.quranLimits }, save: @escaping (Double) -> Void = { ReaderZoom.saveQuran($0) }) {
        self.limits = limits
        self.save = save
    }

    /// Where the held line belongs on the page, as a share of its visible height.
    func anchor(in page: CGRect) -> UnitPoint { UnitPoint(x: 0.5, y: (fingers - page.minY) / max(page.height, 1)) }

    func change(to magnification: Double, at y: Double) {
        if !pinching { start(at: y) }
        let (least, most) = limits()
        // A little give past each end, taken back on letting go.
        factor = min(max(magnification, least * 0.95), most * 1.05)
        let now = magnification <= least || magnification >= most
        if now, !atEnd { ends += 1 }
        atEnd = now
        FlowClock.shared.run()
    }

    func end() {
        let (least, most) = limits()
        factor = min(max(factor, least), most)
        commit()
        pinching = false
        FlowClock.shared.run()
        letGo = Task {
            // The last words are still gliding to their places.
            try? await Task.sleep(for: .milliseconds(600))
            if !Task.isCancelled { held = nil }
        }
    }

    private func start(at y: Double) {
        letGo?.cancel()
        pinching = true
        atEnd = false
        fingers = y
        guard let row = rows.min(by: { Self.distance($0.value, y) < Self.distance($1.value, y) }) else { return }
        held = row.key
        fraction = min(max((y - row.value.minY) / max(row.value.height, 1), 0), 1)
    }

    private static func distance(_ row: CGRect, _ y: Double) -> Double { max(row.minY - y, y - row.maxY, 0) }

    private func commit() {
        guard factor != 1 else { return }
        save(factor)
        factor = 1
    }

    private static func saveQuran(_ factor: Double) {
        var view = RafeeqCore.Settings.shared.quranView
        view.arabicFontSize = (view.arabicFontSize * factor).clamped(to: QuranSizes.arabic)
        view.translationFontSize = (view.translationFontSize * factor).clamped(to: QuranSizes.translation)
        view.transliterationFontSize = (view.transliterationFontSize * factor).clamped(to: QuranSizes.transliteration)
        RafeeqCore.Settings.shared.setQuranView(view)
    }

    /// The shown texts stop together, or going to an end and back would change one against the others.
    private static var quranLimits: (Double, Double) {
        let view = RafeeqCore.Settings.shared.quranView
        var sizes = [(view.arabicFontSize, QuranSizes.arabic)]
        if view.showTranslation { sizes.append((view.translationFontSize, QuranSizes.translation)) }
        if view.showTransliteration { sizes.append((view.transliterationFontSize, QuranSizes.transliteration)) }
        let least = sizes.map { $1.lowerBound / $0 }.max()!
        let most = sizes.map { $1.upperBound / $0 }.min()!
        return (min(least, 1), max(most, 1))
    }
}

private extension Double {
    func clamped(to range: ClosedRange<Double>) -> Double { min(max(self, range.lowerBound), range.upperBound) }
}

/// Reports a row's place on the screen to the zoom, and marks the line in it the fingers hold.
private struct ZoomRow: ViewModifier {
    let zoom: ReaderZoom
    let id: String

    func body(content: Content) -> some View {
        content
            .onGeometryChange(for: CGRect.self) { $0.frame(in: .global) } action: { zoom.rows[id] = $0 }
            .onDisappear { zoom.rows[id] = nil }
            .overlay {
                if zoom.held == id {
                    GeometryReader { row in
                        VStack(spacing: 0) {
                            Color.clear.frame(height: row.size.height * zoom.fraction)
                            Color.clear.frame(height: 0).id(ReaderZoomPage.line)
                        }
                    }
                    .allowsHitTesting(false)
                }
            }
    }
}

extension View {
    func zoomRow(_ zoom: ReaderZoom, _ id: String) -> some View { modifier(ZoomRow(zoom: zoom, id: id)) }
}

/// The two fingers on the page, and the held line kept under them.
struct ReaderZoomPage: ViewModifier {
    static let line = "held line"
    let zoom: ReaderZoom
    let scroller: ScrollViewProxy
    @State private var page = CGRect.zero

    func body(content: Content) -> some View {
        content
            .scrollDisabled(zoom.pinching)
            .onGeometryChange(for: CGRect.self) { $0.frame(in: .global) } action: { page = $0 }
            .simultaneousGesture(
                MagnifyGesture(minimumScaleDelta: 0.005)
                    .onChanged { zoom.change(to: $0.magnification, at: page.minY + $0.startLocation.y) }
                    .onEnded { _ in zoom.end() }
            )
            .background { ZoomHold(zoom: zoom) { scroller.scrollTo(Self.line, anchor: zoom.anchor(in: page)) } }
            .haptic(.selection, trigger: zoom.ends)
    }
}

/// Scrolls on every frame of the zoom; on its own, so that the page is not built again for it.
private struct ZoomHold: View {
    let zoom: ReaderZoom
    let hold: () -> Void

    var body: some View {
        Color.clear.onChange(of: zoom.held == nil ? 0 : FlowClock.shared.now) {
            if zoom.held != nil { hold() }
        }
    }
}
