import ImageIO
import UIKit

/// A handful of beads cut from one stone, no two alike, and the shadow under them: ready pictures,
/// made by ios/scripts/beads.swift and shared with the Android app.
nonisolated struct BeadSet: Sendable {
    let images: [CGImage]
    let shadow: CGImage

    /// The bead at a place on the cord: always the same one.
    func image(at index: Int) -> Int {
        let mixed = (index * 7 + index / 5) % images.count
        return mixed < 0 ? mixed + images.count : mixed
    }

    /// Beads stand side by side in the picture, the shadow last.
    fileprivate init?(_ stone: BeadStone) {
        guard let url = Bundle.main.url(forResource: stone.rawValue, withExtension: "webp", subdirectory: "beads"),
              let source = CGImageSourceCreateWithURL(url as CFURL, nil),
              let row = CGImageSourceCreateImageAtIndex(source, 0, [kCGImageSourceShouldCacheImmediately: true] as CFDictionary) else { return nil }
        let side = row.height
        var cells = (0..<row.width / side).compactMap { row.cropping(to: CGRect(x: $0 * side, y: 0, width: side, height: side)) }
        guard let last = cells.popLast(), !cells.isEmpty else { return nil }
        images = cells
        shadow = last
    }

    @concurrent
    fileprivate static func load(_ stone: BeadStone) async -> BeadSet? { BeadSet(stone) }
}

/// The stones opened so far.
@MainActor
enum BeadBox {
    private static var sets: [BeadStone: BeadSet] = [:]

    /// There at once: a stone not opened yet takes a few milliseconds.
    static func set(_ stone: BeadStone) -> BeadSet? {
        if let set = sets[stone] { return set }
        let set = BeadSet(stone)
        sets[stone] = set
        return set
    }

    /// Opens the others meanwhile, so that changing the beads waits for nothing.
    static func openAll() async {
        for stone in BeadStone.allCases where sets[stone] == nil { sets[stone] = await BeadSet.load(stone) }
    }
}
