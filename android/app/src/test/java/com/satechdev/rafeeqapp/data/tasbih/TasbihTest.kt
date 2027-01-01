package com.satechdev.rafeeqapp.data.tasbih

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class TasbihTest {
    private fun fatimah(n: Int) = TasbihPlace.of(TasbihDhikr.Fatimah, 33, n)

    @Test fun fatimahIsThreeSetsOfAHundred() {
        assertEquals(TasbihPlace(0, 0, 33, 1, TasbihSignal.Tick), fatimah(0))
        assertEquals(TasbihPlace(0, 33, 33, 1, TasbihSignal.Set), fatimah(33))
        assertEquals(TasbihPlace(1, 1, 33, 1, TasbihSignal.Tick), fatimah(34))
        assertEquals(TasbihSignal.Set, fatimah(66).signal)
        assertEquals(TasbihPlace(2, 1, 34, 1, TasbihSignal.Tick), fatimah(67))
        assertEquals(TasbihSignal.Tick, fatimah(99).signal)
        assertEquals(TasbihPlace(2, 34, 34, 1, TasbihSignal.Round), fatimah(100))
        assertEquals(TasbihPlace(0, 1, 33, 2, TasbihSignal.Tick), fatimah(101))
    }

    @Test fun aPhraseRunsToItsGoal() {
        assertEquals(TasbihSignal.Round, TasbihPlace.of(TasbihDhikr.Kalima, 100, 100).signal)
        assertEquals(TasbihSignal.Tick, TasbihPlace.of(TasbihDhikr.Kalima, 100, 33).signal)
        assertEquals(3, TasbihPlace.of(TasbihDhikr.LaHawla, 1, 3).round)
        assertNull(TasbihPlace.of(TasbihDhikr.Free, 33, 40).goal)
        assertEquals(TasbihSignal.Round, TasbihPlace.of(TasbihDhikr.Free, 33, 66).signal)
    }

    @Test fun theLogGivesBackWhatIsTakenBack() {
        var log = TasbihLog()
        repeat(3) { log = log.add("kalima", "2027-01-01", false) }
        log = log.add("free", "2027-01-02", true)
        assertEquals(listOf(4, 3, 1), listOf(log.total, log.best, log.rounds))
        repeat(2) { log = log.takeBack("free", "2027-01-02", true) }
        assertEquals(listOf(3, 0), listOf(log.total, log.rounds))
        assertNull(log.days["2027-01-02"])
        repeat(500) { log = log.add("free", "d${1000 + it}", false) }
        assertEquals(TasbihLog.KEEP, log.days.size)
        assertEquals(503, log.total)
    }

    @Test fun oneSwipeMovesOneBead() {
        val on = BeadSwipe(true)
        assertEquals(listOf(1), (0 until 100).mapNotNull { on.move(.1f) })
        assertNull(on.lift(50f))
        assertTrue(on.shown > 1 && on.shown < 1.34f)
        val back = BeadSwipe(true)
        assertEquals(listOf(-1), (0 until 100).mapNotNull { back.move(-.1f) })
        val none = BeadSwipe(false)
        assertEquals(listOf(0), (0 until 100).mapNotNull { none.move(-.1f) })
        assertTrue(none.shown > -.34f)
        val flick = BeadSwipe(true).also { it.move(.2f) }
        assertEquals(1, flick.lift(6f))
        val unsure = BeadSwipe(true).also { it.move(.4f) }
        assertNull(unsure.move(-.4f))
        assertNull(unsure.lift(-9f))
    }
}
