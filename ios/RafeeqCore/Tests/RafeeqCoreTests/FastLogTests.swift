@testable import RafeeqCore
import XCTest

final class FastLogTests: XCTestCase {
    private let first = LocalDate(2027, 2, 8)

    func testCountsAndMakesUp() {
        var log = FastLog()
        for i in 0..<10 { log[first.plusDays(i)] = i == 4 || i == 8 ? .missed : .ramadan }
        XCTAssertEqual([log.count(.ramadan, from: first, to: first.plusDays(5)), log.kept, log.toMakeUp], [5, 8, 2])
        log[first.plusDays(60)] = .madeUp
        log[first.plusDays(61)] = .voluntary
        XCTAssertEqual([log.kept, log.toMakeUp], [10, 1])
        XCTAssertEqual(log.others, [first.plusDays(60), first.plusDays(61)])
        log[first.plusDays(4)] = nil
        XCTAssertEqual(log.toMakeUp, 0)
    }

    func testOwedFromBefore() {
        var log = FastLog()
        log.owe(-1)
        XCTAssertEqual(log.toMakeUp, 0)
        log.owe(3)
        log[first] = .missed
        XCTAssertEqual(log.toMakeUp, 4)
        log.owe(-1)
        XCTAssertEqual([log.toMakeUp, log.owed], [3, 2])
        for i in 1...5 { log[first.minusDays(i)] = .madeUp }
        XCTAssertEqual(log.toMakeUp, 0)
        log.owe(1)
        XCTAssertEqual(log.toMakeUp, 1)
    }

    func testKeptAndReadBack() {
        var log = FastLog()
        log[first] = .ramadan
        log.owe(2)
        XCTAssertEqual(log.stored, ["2027-02-08": 1])
        XCTAssertEqual(FastLog(stored: log.stored, owed: log.owed), log)
        XCTAssertEqual(FastLog(stored: ["2027-02-08": 9, "x": 1]), FastLog())
    }
}
