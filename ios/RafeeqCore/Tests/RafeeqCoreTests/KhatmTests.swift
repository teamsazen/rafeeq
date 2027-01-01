@testable import RafeeqCore
import XCTest

final class KhatmTests: XCTestCase {
    static let pages = KhatmPages(QuranTests.sixteen)

    func testEveryAyahEndsOnOnePage() {
        let p = Self.pages
        XCTAssertEqual(p.count, 548)
        XCTAssertEqual(p.ayahs(on: 1), 1..<8)
        var next = 1
        for page in 1...548 {
            XCTAssertEqual(p.ayahs(on: page).lowerBound, next)
            next = p.ayahs(on: page).upperBound
        }
        XCTAssertEqual(next, KhatmLog.ayahs + 1)
        for page in 1...548 { for ayah in p.ayahs(on: page) { XCTAssertEqual(p.page(of: ayah), page) } }
    }

    func testReadingPageByPageFinishesIt() {
        var log = KhatmLog()
        for page in 1...548 {
            XCTAssertEqual(Self.pages.page(of: log.next!), page)
            log.mark(Self.pages.ayahs(on: page))
        }
        XCTAssertTrue(log.isComplete)
        XCTAssertNil(log.next)
        log.finish(on: "2027-03-08")
        XCTAssertEqual(log, KhatmLog(read: [], finished: ["2027-03-08"]))
        XCTAssertEqual(log.next, 1)
    }

    func testAMarkedSurahIsNotReadTwice() {
        var log = KhatmLog()
        log.mark(8..<294) // Al-Baqara
        XCTAssertEqual(log.next, 1)
        log.mark(1..<8)
        XCTAssertEqual(log.next, 294)
        log.finish(on: "2027-01-01")
        XCTAssertTrue(log.finished.isEmpty)
    }

    func testMovingTheMarker() {
        var log = KhatmLog()
        log.mark(1..<500)
        log.mark(6222..<6237)
        log.moveMarker(to: 300)
        XCTAssertEqual(log.next, 300)
        XCTAssertTrue(log.has(6222..<6237))
        log.moveMarker(to: 900)
        XCTAssertEqual(log.next, 900)
        XCTAssertEqual(log.read.count, 899 + 15)
    }

    func testItIsKeptAsSpans() {
        var log = KhatmLog(finished: ["2026-04-01"])
        log.mark(1..<8)
        log.mark(300..<310)
        XCTAssertEqual(log.spans, [1, 7, 300, 309])
        XCTAssertEqual(KhatmLog(spans: log.spans, finished: log.finished), log)
        XCTAssertEqual(KhatmLog(spans: [5, 2, 9], finished: []).read, [])
    }
}
