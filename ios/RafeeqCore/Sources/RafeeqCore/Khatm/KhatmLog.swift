import Foundation

/// A khatm: which ayahs have been read, whether page by page in the Mushaf or marked as a surah
/// or a juz, and the khatms finished before it.
public struct KhatmLog: Equatable, Sendable {
    public static let ayahs = 6236

    /// Ayahs read, numbered through the whole Quran.
    public private(set) var read: IndexSet
    /// The day each finished khatm was finished on, "yyyy-MM-dd".
    public private(set) var finished: [String]

    public init(read: IndexSet = [], finished: [String] = []) {
        self.read = read
        self.finished = finished
    }

    public var isComplete: Bool { read.count >= Self.ayahs }
    public var share: Double { Double(read.count) / Double(Self.ayahs) }
    /// The first ayah not read: where the marker lies. Nil once all are.
    public var next: Int? {
        guard !isComplete else { return nil }
        return read.contains(1) ? read.rangeView.first.map(\.upperBound) : 1
    }

    public func has(_ ayahs: Range<Int>) -> Bool { !ayahs.isEmpty && read.contains(integersIn: ayahs) }

    public mutating func mark(_ ayahs: Range<Int>) { read.insert(integersIn: ayahs) }
    public mutating func unmark(_ ayahs: Range<Int>) { read.remove(integersIn: ayahs) }

    /// Moves the marker to [ayah]: all before it is read, and what was read on from it is not. A
    /// surah or juz marked further on, past a gap, stays.
    public mutating func moveMarker(to ayah: Int) {
        if let run = read.rangeView.first(where: { $0.contains(ayah) }) { unmark(ayah..<run.upperBound) }
        mark(1..<ayah)
    }

    /// Keeps the finished khatm and begins another.
    public mutating func finish(on day: String) {
        guard isComplete else { return }
        finished.append(day)
        read = []
    }

    public mutating func startOver() { read = [] }

    /// The read ayahs as first, last, first, last…, to be kept.
    public var spans: [Int] { read.rangeView.flatMap { [$0.lowerBound, $0.upperBound - 1] } }

    public init(spans: [Int], finished: [String]) {
        var read = IndexSet()
        for i in stride(from: 0, to: spans.count - 1, by: 2) where spans[i] >= 1 && spans[i] <= spans[i + 1] && spans[i + 1] <= Self.ayahs {
            read.insert(integersIn: spans[i]...spans[i + 1])
        }
        self.init(read: read, finished: finished)
    }
}
