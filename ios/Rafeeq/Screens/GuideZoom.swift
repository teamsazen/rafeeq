import RafeeqCore
import SwiftUI
import UIKit

/// How big the words of the namaz, janaza, Eid and wudu pages are: one size for all of them, kept.
@MainActor @Observable
final class GuideText {
    static let shared = GuideText()
    private static let key = "guideTextScale"
    private static let sizes = 0.8...2.0

    private(set) var scale: Double = {
        let kept = UserDefaults.standard.double(forKey: key)
        return kept == 0 ? 1 : min(max(kept, sizes.lowerBound), sizes.upperBound)
    }()

    var limits: (Double, Double) { (Self.sizes.lowerBound / scale, Self.sizes.upperBound / scale) }

    func zoom(by factor: Double) {
        scale = min(max(scale * factor, Self.sizes.lowerBound), Self.sizes.upperBound)
        UserDefaults.standard.set(scale, forKey: Self.key)
    }
}

/// Two fingers on a page of the guides make its words bigger or smaller, and what is under them
/// stays there while the list around it is set again.
struct GuideZoom: ViewModifier {
    @State private var zoom = ReaderZoom(limits: { GuideText.shared.limits }, save: { GuideText.shared.zoom(by: $0) })
    @State private var hold = ListHold()

    func body(content: Content) -> some View {
        content
            .environment(\.textZoom, GuideText.shared.scale * zoom.factor)
            .scrollDisabled(zoom.pinching)
            .background { ListFinder(hold: hold) }
            .simultaneousGesture(
                MagnifyGesture(minimumScaleDelta: 0.005)
                    .onChanged {
                        if !zoom.pinching { hold.start(at: $0.startLocation) }
                        zoom.change(to: $0.magnification, at: $0.startLocation.y)
                    }
                    .onEnded { _ in zoom.end() }
            )
            .background { HoldClock(hold: hold) }
            .haptic(.selection, trigger: zoom.ends)
    }
}

/// Keeps the held row under the fingers on every frame, on its own so that the page is not built
/// again for it.
private struct HoldClock: View {
    let hold: ListHold

    var body: some View {
        Color.clear.onChange(of: FlowClock.shared.now) { hold.keep() }
    }
}

/// The row of a list that is held, and how far down it the fingers are.
@MainActor
private final class ListHold {
    weak var finder: UIView?
    private weak var list: UICollectionView?
    private var row: IndexPath?
    private var fraction = 0.0
    private var fingers = 0.0

    func start(at place: CGPoint) {
        list = findList()
        row = nil
        guard let list, let finder else { return }
        // The finder is as big as the page, so the fingers' place on it is theirs on the page.
        let point = finder.convert(place, to: list)
        guard let found = list.indexPathForItem(at: point) ?? list.indexPathsForVisibleItems.min(by: { far($0, point.y) < far($1, point.y) }),
              let frame = list.layoutAttributesForItem(at: found)?.frame, frame.height > 0 else { return }
        row = found
        fraction = min(max((point.y - frame.minY) / frame.height, 0), 1)
        fingers = point.y - list.contentOffset.y
    }

    func keep() {
        guard let list, let row, list.numberOfSections > row.section, list.numberOfItems(inSection: row.section) > row.item,
              let frame = list.layoutAttributesForItem(at: row)?.frame else { return }
        // A finger that scrolls has taken the page over.
        if list.isDragging || list.isDecelerating { self.row = nil; return }
        let inset = list.adjustedContentInset
        let top = -inset.top, foot = max(list.contentSize.height + inset.bottom - list.bounds.height, top)
        let wanted = min(max(frame.minY + frame.height * fraction - fingers, top), foot)
        if abs(wanted - list.contentOffset.y) > 0.3 { list.contentOffset.y = wanted }
    }

    private func far(_ path: IndexPath, _ y: CGFloat) -> CGFloat {
        guard let frame = list?.layoutAttributesForItem(at: path)?.frame else { return .infinity }
        return max(frame.minY - y, y - frame.maxY, 0)
    }

    private func findList() -> UICollectionView? {
        var above = finder?.superview
        while let view = above {
            if let list = Self.list(in: view) { return list }
            above = view.superview
        }
        return nil
    }

    private static func list(in view: UIView) -> UICollectionView? {
        if let list = view as? UICollectionView { return list }
        for child in view.subviews { if let list = list(in: child) { return list } }
        return nil
    }
}

private struct ListFinder: UIViewRepresentable {
    let hold: ListHold

    func makeUIView(context: Context) -> UIView {
        let view = UIView()
        view.isUserInteractionEnabled = false
        hold.finder = view
        return view
    }

    func updateUIView(_ view: UIView, context: Context) { hold.finder = view }
}
