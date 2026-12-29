import SwiftUI

/// Tells [action] where a finger is, in this view, once it has been held on it for a moment and
/// then as it moves, until it is lifted. A quicker drag scrolls the page and a tap goes to the
/// buttons, as ever; near the page's top or bottom the page scrolls along,
/// until all of this view is seen, unless it is told not to.
struct HoldToDrag: UIViewRepresentable {
    var after = 0.35
    var scrolls = true
    let action: (UIGestureRecognizer.State, CGPoint) -> Void

    func makeUIView(context: Context) -> HoldView {
        let view = HoldView()
        view.press.minimumPressDuration = after
        view.scrolls = scrolls
        return view
    }

    func updateUIView(_ view: HoldView, context: Context) { view.action = action }

    /// It lies behind the cards, so the press is watched on the scroll view around them.
    final class HoldView: UIView, UIGestureRecognizerDelegate {
        var action: (UIGestureRecognizer.State, CGPoint) -> Void = { _, _ in }
        var scrolls = true
        private(set) lazy var press: UILongPressGestureRecognizer = {
            let press = UILongPressGestureRecognizer(target: self, action: #selector(pressed))
            press.delegate = self
            return press
        }()
        private weak var page: UIScrollView?
        private var link: CADisplayLink?

        override func didMoveToWindow() {
            super.didMoveToWindow()
            page?.removeGestureRecognizer(press)
            link?.invalidate()
            guard window != nil else { return }
            page = sequence(first: superview, next: { $0?.superview }).lazy.compactMap { $0 as? UIScrollView }.first
            page?.addGestureRecognizer(press)
        }

        override func gestureRecognizerShouldBegin(_ gesture: UIGestureRecognizer) -> Bool {
            bounds.contains(gesture.location(in: self))
        }

        /// Beside the cards' own buttons, but never with the page's scrolling.
        func gestureRecognizer(_ gesture: UIGestureRecognizer, shouldRecognizeSimultaneouslyWith other: UIGestureRecognizer) -> Bool {
            !(other is UIPanGestureRecognizer)
        }

        @objc private func pressed() {
            action(press.state, press.location(in: self))
            switch press.state {
            case .began where scrolls:
                link = CADisplayLink(target: self, selector: #selector(scrollAlong))
                link?.add(to: .main, forMode: .common)
            case .ended, .cancelled, .failed: link?.invalidate()
            default: break
            }
        }

        @objc private func scrollAlong() {
            guard let page else { return }
            let y = press.location(in: page).y - page.contentOffset.y, edge: CGFloat = 70
            let top = page.adjustedContentInset.top, bottom = page.bounds.height - page.adjustedContentInset.bottom
            let mine = convert(bounds, to: page).offsetBy(dx: 0, dy: -page.contentOffset.y)
            let push = y < top + edge && mine.minY < top ? y - top - edge : y > bottom - edge && mine.maxY > bottom ? y - bottom + edge : 0
            let last = max(-top, page.contentSize.height - bottom)
            let to = min(max(page.contentOffset.y + min(max(push / edge, -1), 1) * 9, -top), last)
            guard push != 0, to != page.contentOffset.y else { return }
            page.contentOffset.y = to
            action(.changed, press.location(in: self))
        }
    }
}
