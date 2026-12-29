import RafeeqCore
import SwiftUI

/// The names, read once.
@MainActor @Observable
final class AsmaStore {
    static let shared = AsmaStore()
    private(set) var allah: [AsmaName]?

    func load() async {
        guard allah == nil else { return }
        allah = try? await AppData.shared.asma()
    }

    /// The name a ref ("a12") points to.
    func find(_ ref: String) -> AsmaName? {
        guard ref.hasPrefix("a"), let list = allah, let n = Int(ref.dropFirst()), n >= 1, n <= list.count else { return nil }
        return list[n - 1]
    }
}

/// The name of the day, on Home: AsmaName.ofDay says which one it is.
@MainActor @Observable
final class NameOfDay {
    static let shared = NameOfDay()
    private let seen = "name_of_day_seen"

    /// Goes up as search asks Home for its card.
    private(set) var requests = 0

    func request() { requests += 1 }

    /// Whether [date]'s name has been revealed; the dust gathers into it only once a day.
    func revealed(_ date: LocalDate) -> Bool { RafeeqCore.Settings.shared.string(seen) == String(date.epochDay) }

    func setRevealed(_ date: LocalDate) { RafeeqCore.Settings.shared.setString(seen, String(date.epochDay)) }
}
