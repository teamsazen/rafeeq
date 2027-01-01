/// The 16 line mushaf's pages in ayahs, numbered through the whole Quran: an ayah belongs to the
/// page it ends on, so a page that has been read to its foot has no ayah left over.
public struct KhatmPages: Sendable {
    /// The last ayah to end on each page; page n is at n - 1.
    private let lasts: [Int]

    public init(_ quran: SixteenLineQuran) {
        var ended = 0
        lasts = quran.pages.map { page in
            for case .ayahs(let line) in page { ended += line.words.lazy.filter(\.end).count }
            return ended
        }
    }

    public var count: Int { lasts.count }

    /// The ayahs that end on [page]; empty when one ayah runs over the whole of it.
    public func ayahs(on page: Int) -> Range<Int> {
        (page > 1 ? lasts[page - 2] + 1 : 1)..<(lasts[page - 1] + 1)
    }

    /// The page [ayah] ends on.
    public func page(of ayah: Int) -> Int { (lasts.firstIndex { $0 >= ayah } ?? lasts.count - 1) + 1 }
}
