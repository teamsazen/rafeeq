import Foundation
import Observation
import RafeeqCore

/// The khatm being read and those finished, kept on the device under the same keys as the
/// Android app's. Everywhere the Quran is read marks the same one.
@MainActor @Observable
final class KhatmStore {
    static let shared = KhatmStore()

    private(set) var log: KhatmLog
    private(set) var quran: SixteenLineQuran?
    private(set) var pages: KhatmPages?
    private(set) var text: QuranText?
    /// The marker's page and juz; known before the Quran is read in.
    private(set) var marker: Int
    private(set) var juz: Int

    private var juzs: [Range<Int>] = []
    @ObservationIgnored private let store = UserDefaults.standard

    private init() {
        let store = UserDefaults.standard
        log = KhatmLog(spans: store.array(forKey: "khatm.read") as? [Int] ?? [], finished: store.stringArray(forKey: "khatm.finished") ?? [])
        marker = max(1, store.integer(forKey: "khatm.page"))
        juz = max(1, store.integer(forKey: "khatm.juz"))
    }

    func load() async {
        guard pages == nil, let quran = try? await AppData.shared.sixteenLineQuran(), let text = try? await AppData.shared.quran() else { return }
        let pages = await Task.detached { KhatmPages(quran) }.value
        juzs = (1...30).map { n in
            let its = text.juz(n)
            return its[0].number..<its[its.count - 1].number + 1
        }
        self.quran = quran
        self.text = text
        self.pages = pages
        place()
    }

    var started: Bool { !log.read.isEmpty }
    func ayahs(juz: Int) -> Range<Int> { juzs.indices.contains(juz - 1) ? juzs[juz - 1] : 0..<0 }
    func ayahs(surah: Int) -> Range<Int> {
        guard let its = text?.surah(surah).ayahs, let first = its.first, let last = its.last else { return 0..<0 }
        return first.number..<last.number + 1
    }

    var juzRead: Int { (1...30).filter { log.has(ayahs(juz: $0)) }.count }

    /// [page] has been read. Gives the juz this finished, if it did.
    func read(page: Int) -> Int? {
        guard let its = pages?.ayahs(on: page) else { return nil }
        let before = Set((1...30).filter { log.has(ayahs(juz: $0)) })
        change { $0.mark(its) }
        return (1...30).first { !before.contains($0) && log.has(ayahs(juz: $0)) }
    }

    func set(_ ayahs: Range<Int>, read: Bool) {
        guard !ayahs.isEmpty else { return }
        change { if read { $0.mark(ayahs) } else { $0.unmark(ayahs) } }
    }

    /// The marker is laid on [page]: all before it has been read.
    func moveMarker(to page: Int) {
        guard let pages, let ayah = (page...pages.count).lazy.compactMap({ pages.ayahs(on: $0).first }).first else { return }
        change { $0.moveMarker(to: ayah) }
    }

    func startOver() { change { $0.startOver() } }

    /// Puts a finished khatm with the others; the next begins at the first page.
    func finish() {
        let day = Calendar(identifier: .gregorian).dateComponents([.year, .month, .day], from: .now)
        change { $0.finish(on: String(format: "%04d-%02d-%02d", day.year ?? 0, day.month ?? 0, day.day ?? 0)) }
    }

    private func change(_ its: (inout KhatmLog) -> Void) {
        its(&log)
        store.set(log.spans, forKey: "khatm.read")
        store.set(log.finished, forKey: "khatm.finished")
        place()
    }

    private func place() {
        guard let pages else { return }
        marker = log.next.map(pages.page(of:)) ?? pages.count
        juz = log.next.flatMap { next in juzs.firstIndex { $0.contains(next) } }.map { $0 + 1 } ?? 30
        store.set(marker, forKey: "khatm.page")
        store.set(juz, forKey: "khatm.juz")
    }
}
