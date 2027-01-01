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

    func testMonths() {
        let rajab = FastMonth.of(LocalDate(2027, 1, 1), .none)!
        XCTAssertEqual([rajab.year, rajab.month], [1448, 7])
        XCTAssertTrue(rajab.contains(LocalDate(2027, 1, 1)) && !rajab.isRamadan)
        XCTAssertEqual(rajab.first, HijriDate.toGregorian(1448, 7, 1))
        XCTAssertEqual(FastMonth(1448, 7, .plus1Day)!.first, rajab.first.minusDays(1))
        // A day of every month of two years is in the month found for it, and they follow on.
        for c in HijriCorrection.allCases { for n in 0..<700 {
            let day = LocalDate(2026, 1, 1).plusDays(n), m = FastMonth.of(day, c)!
            XCTAssertTrue(m.contains(day))
            XCTAssertEqual(FastMonth.of(m.last.plusDays(1), c)!.first, m.last.plusDays(1))
        } }
    }

    func testMonthsToSee() {
        func all(_ day: LocalDate) -> [[Int]] { FastMonth.all(day, .none, ramadans: 2).map { [$0.year, $0.month] } }
        XCTAssertEqual(all(LocalDate(2027, 1, 1)), [[1448, 9], [1448, 7], [1448, 6], [1448, 5], [1448, 4], [1448, 3], [1448, 2], [1448, 1], [1447, 12], [1447, 11], [1447, 10], [1447, 9], [1446, 9]])
        // In Ramadan, and in the month after it.
        XCTAssertEqual(Array(all(LocalDate(2027, 2, 20)).prefix(2)), [[1448, 9], [1448, 8]])
        XCTAssertEqual(all(LocalDate(2027, 3, 20)), [[1449, 9], [1448, 10], [1448, 9], [1447, 9]])
    }

    func testFasted() {
        var log = FastLog()
        log[first] = .voluntary
        log[first.plusDays(1)] = .madeUp
        log[first.plusDays(2)] = .missed
        log[first.plusDays(9)] = .voluntary
        XCTAssertEqual(log.fasted(from: first, to: first.plusDays(8)), 2)
    }
}
