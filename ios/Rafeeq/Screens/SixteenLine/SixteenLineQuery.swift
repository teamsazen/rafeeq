import RafeeqCore

/// What was typed in the 16 line Quran's search, ready to match against names and numbers.
struct SixteenLineQuery {
    let text: String
    private let key: String
    /// Set when only a number was typed.
    private let number: Int?
    /// [number], when there is such a page.
    let page: Int?

    init(_ raw: String, pageCount: Int) {
        text = raw.trimmingCharacters(in: .whitespaces)
        key = searchKey(raw)
        number = Int(key)
        page = number.flatMap { (1...pageCount).contains($0) ? $0 : nil }
    }

    var isEmpty: Bool { key.isEmpty }

    func matches(_ itemNumber: Int, _ names: [String]) -> Bool {
        if let number { return itemNumber == number }
        return names.contains { searchKey($0).contains(key) }
    }
}
