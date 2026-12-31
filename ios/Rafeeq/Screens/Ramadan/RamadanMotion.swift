import SwiftUI

/// How Ramadan's page moves; the same on Android. It opens with the mosque rising, the lanterns
/// let down and the card following; as it is scrolled, the day passes on the card from suhoor to
/// iftar, the sky falls behind and the lanterns swing. With Reduce Motion it is all in its place.
@MainActor @Observable
final class RamadanMotion {
    /// Whether the page has opened.
    private(set) var open = false
    /// How far the page's top has gone up.
    private(set) var scrolled: CGFloat = 0
    /// How much of the card's day the scrolling has passed.
    private(set) var passed: Double = 0
    /// How far, after that, the card has gone under the bar.
    private(set) var away: Double = 0
    /// The lanterns' turn, in degrees.
    private(set) var swing = 9.0
    @ObservationIgnored private(set) var still = false
    /// While the page opens, what is on it waits its turn.
    @ObservationIgnored private(set) var opening = true
    @ObservationIgnored private var rest: Task<Void, Never>?

    /// How far the page is scrolled while the card's day passes.
    private static let dayLong: CGFloat = 230
    private static let rope = Animation.spring(response: 1.7, dampingFraction: 0.16)

    func start(still: Bool) {
        guard !open else { return }
        self.still = still
        open = true
        if still { swing = 0 } else { withAnimation(Self.rope) { swing = 0 } }
        Task {
            try? await Task.sleep(for: .seconds(1.2))
            opening = false
        }
    }

    func moved(to y: CGFloat) {
        guard !still, y != scrolled else { return }
        let by = y - scrolled
        scrolled = y
        let passed = min(max(y / Self.dayLong, 0), 1), away = min(max((y - Self.dayLong) / 190, 0), 1)
        if passed != self.passed { self.passed = passed }
        if away != self.away { self.away = away }
        guard open else { return }
        // The push of a scroll, then left to swing out; the spring keeps its speed between them.
        withAnimation(Self.rope) { swing = min(max(by * 0.5, -11), 11) }
        rest?.cancel()
        rest = Task {
            try? await Task.sleep(for: .milliseconds(70))
            if !Task.isCancelled { withAnimation(Self.rope) { swing = 0 } }
        }
    }
}

/// Stays behind the page by a part of its scrolling: the farther, the slower.
struct Behind: ViewModifier {
    let part: CGFloat
    let motion: RamadanMotion

    func body(content: Content) -> some View { content.offset(y: min(max(motion.scrolled, 0), 600) * part) }
}

/// The names over the card: they come up as the page opens, and fade as they go up under the bar.
struct Leaving: ViewModifier {
    let motion: RamadanMotion
    let wait: Double

    func body(content: Content) -> some View {
        content
            .opacity(motion.open ? 1 : 0)
            .offset(y: motion.open ? 0 : 26)
            .animation(motion.still ? nil : .smooth(duration: 0.7).delay(wait), value: motion.open)
            .opacity(1 - min(max(motion.scrolled / 130, 0), 1))
            .modifier(Behind(part: 0.3, motion: motion))
    }
}

/// Content that comes up to its place the first time it is on the screen; [wait] while the page opens.
struct Rising<Content: View>: View {
    let motion: RamadanMotion
    let wait: Double
    @ViewBuilder let content: (Bool) -> Content
    @State private var come = false

    var body: some View {
        content(come)
            .opacity(come ? 1 : 0)
            .offset(y: come ? 0 : 22)
            .onGeometryChange(for: Bool.self) { $0.below(0) } action: { near in
                guard near, !come else { return }
                withAnimation(motion.still ? nil : .smooth(duration: 0.45).delay(motion.opening ? wait : 0)) { come = true }
            }
    }
}

extension GeometryProxy {
    /// Whether its top is over the scroll view's foot by more than [share] of the view's height.
    func below(_ share: CGFloat) -> Bool {
        guard let seen = bounds(of: .scrollView) else { return true }
        return seen.maxY > seen.height * share
    }
}

/// Uncovered from right to left, as it is written.
struct Written: ViewModifier, @MainActor Animatable {
    var part: Double
    var animatableData: Double {
        get { part }
        set { part = newValue }
    }

    func body(content: Content) -> some View {
        content.mask {
            GeometryReader { geo in
                let soft: CGFloat = 60, wide = max(geo.size.width, 1)
                let edge = (wide + soft) * (1 - part)
                LinearGradient(colors: [.clear, .black], startPoint: UnitPoint(x: (edge - soft) / wide, y: 0.5), endPoint: UnitPoint(x: edge / wide, y: 0.5))
            }
            // Taller than its line: some marks stand out of it.
            .padding(.vertical, -24)
            .padding(.horizontal, -8)
            .environment(\.layoutDirection, .leftToRight)
        }
    }
}
