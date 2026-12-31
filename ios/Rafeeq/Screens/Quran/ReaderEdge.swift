import SwiftUI

/// Whether the reader's list is at its very start, its end, or between them.
enum ReaderEdge: Equatable {
    case start, between, end

    /// From the whole list's geometry; the part of it on screen is given in its own measure.
    static func of(_ list: GeometryProxy) -> ReaderEdge {
        guard let visible = list.bounds(of: .scrollView) else { return .between }
        if visible.minY <= 1 { return .start }
        return visible.maxY >= list.size.height - 1 ? .end : .between
    }
}
