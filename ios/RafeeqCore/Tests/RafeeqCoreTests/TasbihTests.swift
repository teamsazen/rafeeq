@testable import RafeeqCore
import XCTest

final class TasbihTests: XCTestCase {
    func testFatimahIsThreeSetsOfAHundred() {
        func at(_ n: Int) -> TasbihPlace { TasbihPlace(.fatimah, goal: 33, total: n) }
        XCTAssertEqual([at(0).set, at(0).count, at(0).goal], [0, 0, 33])
        XCTAssertEqual([at(33).set, at(33).count], [0, 33])
        XCTAssertEqual(at(33).signal, .set)
        XCTAssertEqual([at(34).set, at(34).count], [1, 1])
        XCTAssertEqual(at(66).signal, .set)
        XCTAssertEqual([at(67).set, at(67).count, at(67).goal], [2, 1, 34])
        XCTAssertEqual(at(99).signal, .tick)
        XCTAssertEqual([at(100).set, at(100).count, at(100).round], [2, 34, 1])
        XCTAssertEqual(at(100).signal, .round)
        XCTAssertEqual([at(101).set, at(101).count, at(101).round], [0, 1, 2])
    }

    func testAPhraseRunsToItsGoal() {
        XCTAssertEqual(TasbihPlace(.kalima, goal: 100, total: 100).signal, .round)
        XCTAssertEqual(TasbihPlace(.kalima, goal: 100, total: 33).signal, .tick)
        XCTAssertEqual(TasbihPlace(.lahawla, goal: 1, total: 3).round, 3)
        XCTAssertNil(TasbihPlace(.free, goal: 33, total: 40).goal)
        XCTAssertEqual(TasbihPlace(.free, goal: 33, total: 66).signal, .round)
        XCTAssertEqual(TasbihPlace(.free, goal: 33, total: 0).signal, .tick)
    }

    func testTheLogGivesBackWhatIsTakenBack() {
        var log = TasbihLog()
        for _ in 0..<3 { log.add("kalima", day: "2027-01-01", round: false) }
        log.add("free", day: "2027-01-02", round: true)
        XCTAssertEqual([log.total, log.best, log.rounds], [4, 3, 1])
        log.takeBack("free", day: "2027-01-02", round: true)
        log.takeBack("free", day: "2027-01-02", round: true)
        XCTAssertEqual([log.total, log.rounds], [3, 0])
        XCTAssertNil(log.days["2027-01-02"])
        for i in 0..<500 { log.add("free", day: "d\(1000 + i)", round: false) }
        XCTAssertEqual(log.days.count, TasbihLog.keep)
        XCTAssertEqual(log.total, 503)
    }

    func testOneSwipeMovesOneBead() {
        var on = BeadSwipe(canGoBack: true)
        XCTAssertEqual((0..<100).compactMap { _ in on.move(by: 0.1) }, [1])
        XCTAssertNil(on.lift(velocity: 50))
        XCTAssertTrue(on.shown > 1 && on.shown < 1.34)
        var back = BeadSwipe(canGoBack: true)
        XCTAssertEqual((0..<100).compactMap { _ in back.move(by: -0.1) }, [-1])
        var none = BeadSwipe(canGoBack: false)
        XCTAssertEqual((0..<100).compactMap { _ in none.move(by: -0.1) }, [0])
        XCTAssertGreaterThan(none.shown, -0.34)
        var flick = BeadSwipe(canGoBack: true)
        _ = flick.move(by: 0.2)
        XCTAssertEqual(flick.lift(velocity: 6), 1)
        var unsure = BeadSwipe(canGoBack: true)
        _ = unsure.move(by: 0.4)
        XCTAssertNil(unsure.move(by: -0.4))
        XCTAssertNil(unsure.lift(velocity: -9))
    }
}
