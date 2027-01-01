@testable import RafeeqCore
import XCTest

final class PrayerLogTests: XCTestCase {
    private let day = LocalDate(2027, 1, 1)
    private func full(_ log: inout PrayerLog, _ day: LocalDate) { for p in MarkedPrayer.allCases { log.set(p, on: day, true) } }

    func testMarksAndTakesBack() {
        var log = PrayerLog()
        log.set(.fajr, on: day, true)
        log.set(.isha, on: day, true)
        XCTAssertTrue(log.has(.isha, on: day))
        XCTAssertFalse(log.has(.asr, on: day))
        XCTAssertEqual([log.count(on: day), log.total, log.full], [2, 2, 0])
        log.set(.fajr, on: day, false)
        log.set(.isha, on: day, false)
        XCTAssertEqual(log, PrayerLog())
        XCTAssertNil(log.first)
    }

    func testStreakWaitsForTodayToEnd() {
        var log = PrayerLog()
        for i in 1...3 { full(&log, day.minusDays(i)) }
        XCTAssertEqual(log.streak(to: day), 3)
        full(&log, day)
        XCTAssertEqual(log.streak(to: day), 4)
        XCTAssertEqual(log.streak(to: day.plusDays(2)), 0)
        full(&log, day.minusDays(40))
        XCTAssertEqual([log.longest(to: day), log.full], [4, 5])
        XCTAssertEqual(log.first, day.minusDays(40))
        XCTAssertEqual(log.count(.asr, days: 30, to: day), 4)
    }

    func testRestKeepsTheStreak() {
        var log = PrayerLog()
        for i in [6, 7, 8, 1, 2] { full(&log, day.minusDays(i)) }
        XCTAssertEqual(log.streak(to: day), 2)
        log.rest(true, today: day.minusDays(5))
        XCTAssertTrue(log.rests(on: day.minusDays(4), today: day.minusDays(3)))
        log.rest(false, today: day.minusDays(2))
        XCTAssertEqual(log.storedRests, ["2026-12-27", "2026-12-28", "2026-12-29"])
        XCTAssertEqual([log.streak(to: day), log.longest(to: day), log.due(days: 6, to: day)], [5, 5, 3])
        let back = PrayerLog(stored: log.stored, rests: log.storedRests)
        XCTAssertEqual(back, log)
        log.rest(true, today: day)
        XCTAssertEqual(log.streak(to: day.plusDays(9)), 5)
        log.rest(false, today: day)
        XCTAssertEqual(log, back)
    }

    func testKeptAndReadBack() {
        var log = PrayerLog()
        full(&log, day)
        log.set(.maghrib, on: day.minusDays(1), true)
        XCTAssertEqual(log.stored, ["2027-01-01": 31, "2026-12-31": 8])
        XCTAssertEqual(PrayerLog(stored: log.stored), log)
        XCTAssertEqual(PrayerLog(stored: ["x": 3, "2027-01-01": 0, "2027-13-01": 1]), PrayerLog())
    }

    func testTheDayLastsUntilFajr() {
        let fajr = day.atTime(5, 35)
        XCTAssertEqual(PrayerLog.day(at: day.atTime(1, 0), fajr: fajr), day.minusDays(1))
        XCTAssertEqual(PrayerLog.day(at: fajr, fajr: fajr), day)
        XCTAssertEqual(PrayerLog.day(at: day.atTime(1, 0), fajr: nil), day)
        XCTAssertEqual(MarkedPrayer.isha.opens, .maghrib)
        XCTAssertEqual(MarkedPrayer.maghrib.opens, .maghrib)
    }
}
