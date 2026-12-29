import Testing
@testable import RafeeqCore

struct CountdownTests {
    let maghrib = { (d: LocalDate) in d.atTime(18, 0) }
    let ramadan = HijriDate.toGregorian(1448, 9, 1)!
    let fitr = HijriDate.toGregorian(1448, 10, 1)!
    let adha = HijriDate.toGregorian(1448, 12, 10)!

    func state(_ now: LocalDateTime, _ config: String = "", _ correction: HijriCorrection = .none) -> Countdown.State? {
        Countdown.at(now, Countdown.occasions(today: now.date, correction: correction, config: config, maghrib: maghrib))
    }

    @Test func ramadanCountsDownToMaghribTheEveningBefore() {
        let s = state(ramadan.minusDays(10).atTime(18, 0))!
        #expect(s.occasion.kind == .ramadan)
        #expect(s.leftMillis == 9 * 86_400_000)
    }

    @Test func greetsThroughTheDayThenHides() {
        #expect(state(ramadan.minusDays(1).atTime(19, 0))!.greeting)
        #expect(state(ramadan.atTime(23, 0))!.greeting)
        #expect(state(ramadan.plusDays(1).atTime(12, 0)) == nil)
    }

    @Test func eidsShowAWeekBefore() {
        #expect(state(fitr.minusDays(9).atTime(12, 0)) == nil)
        #expect(state(fitr.minusDays(5).atTime(12, 0))?.occasion.kind == .eidUlFitr)
        #expect(state(adha.minusDays(10).atTime(12, 0)) == nil)
        // Arafah comes first, and gives way to the Eid at its Maghrib.
        #expect(state(adha.minusDays(3).atTime(12, 0))?.occasion.kind == .arafah)
        #expect(state(adha.minusDays(1).atTime(12, 0))?.occasion.kind == .arafah)
        #expect(state(adha.minusDays(1).atTime(19, 0))?.occasion.kind == .eidUlAdha)
        #expect(state(adha.atTime(12, 0))?.greeting == true)
    }

    @Test func theOtherDaysShowAWeekBefore() {
        // Two months before Ramadan it is on, and before that nothing is.
        #expect(state(ramadan.minusDays(62).atTime(12, 0)) == nil)
        #expect(state(ramadan.minusDays(60).atTime(12, 0))?.occasion.kind == .ramadan)
        for (kind, month, day) in [(Countdown.Kind.newYear, 1, 1), (.ashura, 1, 10), (.rabiulAwwal, 3, 12), (.shabeBarat, 8, 15)] {
            let on = HijriDate.toGregorian(1449, month, day)!
            #expect(state(on.minusDays(9).atTime(12, 0))?.occasion.kind != kind)
            #expect(state(on.minusDays(7).atTime(12, 0))?.occasion.kind == kind)
            let s = state(on.atTime(12, 0))
            #expect(s?.occasion.kind == kind && s?.greeting == true)
        }
        // Once Shab-e-Barat is over, Ramadan's is back.
        #expect(state(HijriDate.toGregorian(1449, 8, 16)!.atTime(12, 0))?.occasion.kind == .ramadan)
    }

    @Test func remoteConfigCanHideShiftAndWiden() {
        let now = ramadan.minusDays(10).atTime(12, 0)
        #expect(state(now, #"{"ramadan":{"enabled":false}}"#) == nil)
        #expect(state(now, #"{"enabled":false}"#) == nil)
        #expect(state(ramadan.minusDays(100).atTime(12, 0)) == nil)
        #expect(state(ramadan.minusDays(100).atTime(12, 0), #"{"ramadan":{"show_days":120}}"#)?.occasion.kind == .ramadan)
        #expect(state(now, #"{"ramadan":{"shift_days":1}}"#)?.occasion.day == ramadan.plusDays(1))
        #expect(state(now, "not json")?.occasion.kind == .ramadan)
    }
}
