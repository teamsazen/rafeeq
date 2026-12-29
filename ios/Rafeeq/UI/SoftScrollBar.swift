import UIKit

/// The scroll bar in a light shade of the system's own, on every page: still drawn, moved and
/// grabbed as iOS does it. Set once, through UIScrollView's appearance.
extension UIScrollView {
    @objc dynamic var scrollBarOpacity: CGFloat {
        get { 1 }
        set {
            guard objc_getAssociatedObject(self, &softScrollBar) == nil else { return }
            objc_setAssociatedObject(self, &softScrollBar, SoftScrollBar(self, newValue), .OBJC_ASSOCIATION_RETAIN_NONATOMIC)
        }
    }
}

private nonisolated(unsafe) var softScrollBar = 0

/// iOS adds the bar as a page is first scrolled and fades it in and out itself, so it is what the
/// bar holds that is made lighter. Were it ever built otherwise, it would show as iOS draws it.
@MainActor
private final class SoftScrollBar {
    private var watch: NSKeyValueObservation?

    init(_ view: UIScrollView, _ opacity: CGFloat) {
        watch = view.observe(\.contentOffset) { [weak self] view, _ in
            MainActor.assumeIsolated {
                let bars = view.subviews.filter { String(describing: type(of: $0)).hasSuffix("ScrollIndicator") }
                guard !bars.isEmpty else { return }
                for fill in bars.flatMap(\.subviews) { fill.alpha = opacity }
                self?.watch = nil
            }
        }
    }
}
