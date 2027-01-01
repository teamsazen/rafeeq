package com.satechdev.rafeeqapp.data.fasting

import com.satechdev.rafeeqapp.data.hijri.HijriCorrection
import com.satechdev.rafeeqapp.data.hijri.HijriDate
import java.time.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** The same as iOS's FastLogTests. */
class FastLogTest {
    private val first = LocalDate.of(2027, 2, 8)
    private fun day(n: Int) = first.plusDays(n.toLong())

    @Test fun countsAndMakesUp() {
        var log = (0..9).fold(FastLog()) { log, i -> log.set(day(i), if (i == 4 || i == 8) Fast.Missed else Fast.Ramadan) }
        assertEquals(listOf(5, 8, 2), listOf(log.count(Fast.Ramadan, first, day(5)), log.kept, log.toMakeUp))
        log = log.set(day(60), Fast.MadeUp).set(day(61), Fast.Voluntary)
        assertEquals(listOf(10, 1), listOf(log.kept, log.toMakeUp))
        assertEquals(listOf(day(61)), log.voluntary)
        assertEquals(0, log.set(day(4), null).toMakeUp)
        assertEquals(3, log.fasted(day(8), day(61)))
    }

    @Test fun owedFromBefore() {
        var log = FastLog().owe(-1)
        assertEquals(0, log.toMakeUp)
        log = log.owe(3).set(first, Fast.Missed)
        assertEquals(4, log.toMakeUp)
        log = log.owe(-1)
        assertEquals(listOf(3, 2), listOf(log.toMakeUp, log.owed))
        log = (1..5).fold(log) { its, i -> its.set(day(-i), Fast.MadeUp) }
        assertEquals(0, log.toMakeUp)
        assertEquals(1, log.owe(1).toMakeUp)
    }

    @Test fun keptAndReadBack() {
        val log = FastLog().set(first, Fast.Ramadan).owe(2)
        assertEquals(mapOf("2027-02-08" to 1), log.stored)
        assertEquals(log, FastLog.of(log.stored, log.owed))
        assertEquals(FastLog(), FastLog.of(mapOf("2027-02-08" to 9, "x" to 1), -1))
    }

    @Test fun months() {
        val rajab = FastMonth.of(LocalDate.of(2027, 1, 1), HijriCorrection.None)
        assertEquals(listOf(1448, 7), listOf(rajab.year, rajab.month))
        assertTrue(LocalDate.of(2027, 1, 1) in rajab)
        assertFalse(rajab.isRamadan)
        assertEquals(HijriDate.toGregorian(1448, 7, 1), rajab.first)
        assertEquals(rajab.first.minusDays(1), FastMonth.of(1448, 7, HijriCorrection.Plus1Day).first)
        // A day of every month of two years is in the month found for it, and they follow on.
        for (c in HijriCorrection.entries) for (n in 0L until 700) {
            val day = LocalDate.of(2026, 1, 1).plusDays(n)
            val month = FastMonth.of(day, c)
            assertTrue(day in month)
            assertEquals(day, month.day(month.number(day)))
            assertEquals(month.last.plusDays(1), FastMonth.of(month.last.plusDays(1), c).first)
        }
    }

    @Test fun monthsToSee() {
        fun all(year: Int, month: Int, day: Int) = FastMonth.all(LocalDate.of(year, month, day), HijriCorrection.None, ramadans = 2).map { it.year to it.month }
        assertEquals(
            listOf(1448 to 9, 1448 to 7, 1448 to 6, 1448 to 5, 1448 to 4, 1448 to 3, 1448 to 2, 1448 to 1, 1447 to 12, 1447 to 11, 1447 to 10, 1447 to 9, 1446 to 9),
            all(2027, 1, 1),
        )
        // In Ramadan, and in the month after it.
        assertEquals(listOf(1448 to 9, 1448 to 8), all(2027, 2, 20).take(2))
        assertEquals(listOf(1449 to 9, 1448 to 10, 1448 to 9, 1447 to 9), all(2027, 3, 20))
    }
}
