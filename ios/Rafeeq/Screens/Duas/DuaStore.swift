import Foundation
import Observation
import RafeeqCore

/// The duas, those saved and how large they are read, kept on the device under the same keys as
/// the Android app's.
@MainActor @Observable
final class DuaStore {
    static let shared = DuaStore()
    /// In percent.
    static let sizes = 80.0...160.0

    private(set) var book: DuaBook?
    /// The one saved last comes first.
    private(set) var saved: [Int]
    var size: Double { didSet { store.set(Int(size), forKey: "duas.size") } }
    @ObservationIgnored private let store = UserDefaults.standard

    private init() {
        let store = UserDefaults.standard
        saved = (store.string(forKey: "duas.saved") ?? "").split(separator: ",").compactMap { Int($0) }
        let kept = store.integer(forKey: "duas.size")
        size = kept == 0 ? 100 : min(max(Double(kept), Self.sizes.lowerBound), Self.sizes.upperBound)
    }

    @discardableResult
    func load() async -> DuaBook? {
        if let book { return book }
        let read = await Task.detached(priority: .userInitiated) {
            Bundle.main.url(forResource: "duas", withExtension: "json").flatMap { try? Data(contentsOf: $0) }.flatMap { try? DuaBook(json: $0) }
        }.value
        if book == nil { book = read }
        return book
    }

    func save(_ id: Int, _ on: Bool) {
        saved = (on ? [id] : []) + saved.filter { $0 != id }
        store.set(saved.map(String.init).joined(separator: ","), forKey: "duas.saved")
    }
}
