import SwiftUI

/// Cards of one width and their own heights, each put in the column that is shortest so far;
/// as many columns as the room gives, none narrower than [least].
struct StaggeredGrid: Layout {
    var least: CGFloat = 104
    var gap: CGFloat = HomeStyle.gap

    func sizeThatFits(proposal: ProposedViewSize, subviews: Subviews, cache: inout ()) -> CGSize {
        let width = proposal.width.flatMap { $0.isFinite ? $0 : nil } ?? least * 3 + gap * 2
        return CGSize(width: width, height: places(subviews, width).map(\.maxY).max() ?? 0)
    }

    func placeSubviews(in bounds: CGRect, proposal: ProposedViewSize, subviews: Subviews, cache: inout ()) {
        for (view, place) in zip(subviews, places(subviews, bounds.width)) {
            view.place(at: CGPoint(x: bounds.minX + place.minX, y: bounds.minY + place.minY), proposal: ProposedViewSize(place.size))
        }
    }

    private func places(_ subviews: Subviews, _ width: CGFloat) -> [CGRect] {
        let columns = max(Int((width + gap) / (least + gap)), 1)
        let each = (width - gap * CGFloat(columns - 1)) / CGFloat(columns)
        var feet = [CGFloat](repeating: 0, count: columns)
        return subviews.map { view in
            let column = feet.indices.min { feet[$0] < feet[$1] }!
            let height = view.sizeThatFits(ProposedViewSize(width: each, height: nil)).height
            let place = CGRect(x: CGFloat(column) * (each + gap), y: feet[column], width: each, height: height)
            feet[column] += height + gap
            return place
        }
    }
}
