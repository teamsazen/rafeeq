package com.satechdev.rafeeqapp.data.prayertracker

import java.time.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class PrayerLogTest {
    private val day = LocalDate.of(2027, 1, 1)
    private fun PrayerLog.fill(day: LocalDate) = MarkedPrayer.entries.fold(this) { log, prayer -> log.set(prayer, day, true) }

    @Test fun marksAndTakesBack() {
        var log = PrayerLog().set(MarkedPrayer.Fajr, day, true).set(MarkedPrayer.Isha, day, true)
        assertTrue(log.has(MarkedPrayer.Isha, day))
        assertFalse(log.has(MarkedPrayer.Asr, day))
        assertEquals(listOf(2, 2, 0), listOf(log.count(day), log.total, log.full))
        log = log.set(MarkedPrayer.Fajr, day, false).set(MarkedPrayer.Isha, day, false)
        assertEquals(PrayerLog(), log)
        assertNull(log.first)
    }

    @Test fun theStreakWaitsForTodayToEnd() {
        var log = (1L..3L).fold(PrayerLog()) { it, i -> it.fill(day.minusDays(i)) }
        assertEquals(3, log.streak(day))
        log = log.fill(day)
        assertEquals(4, log.streak(day))
        assertEquals(0, log.streak(day.plusDays(2)))
        log = log.fill(day.minusDays(40))
        assertEquals(listOf(4, 5), listOf(log.longest(day), log.full))
        assertEquals(day.minusDays(40), log.first)
        assertEquals(4, log.count(MarkedPrayer.Asr, 30, day))
    }

    @Test fun restKeepsTheStreak() {
        var log = listOf(6L, 7L, 8L, 1L, 2L).fold(PrayerLog()) { it, i -> it.fill(day.minusDays(i)) }
        assertEquals(2, log.streak(day))
        log = log.rest(true, day.minusDays(5))
        assertTrue(log.rests(day.minusDays(4), day.minusDays(3)))
        log = log.rest(false, day.minusDays(2))
        assertEquals(listOf("2026-12-27", "2026-12-28", "2026-12-29"), log.storedRests)
        assertEquals(listOf(5, 5, 3), listOf(log.streak(day), log.longest(day), log.due(6, day)))
        assertEquals(log, PrayerLog.of(log.stored, log.storedRests))
        val resting = log.rest(true, day)
        assertEquals(5, resting.streak(day.plusDays(9)))
        assertEquals(log, resting.rest(false, day))
    }

    @Test fun keptAndReadBack() {
        val log = PrayerLog().fill(day).set(MarkedPrayer.Maghrib, day.minusDays(1), true)
        assertEquals(mapOf("2027-01-01" to 31, "2026-12-31" to 8), log.stored)
        assertEquals(log, PrayerLog.of(log.stored))
        assertEquals(PrayerLog(), PrayerLog.of(mapOf("x" to 3, "2027-01-01" to 0, "2027-13-01" to 1)))
    }

    @Test fun theDayLastsUntilFajr() {
        val fajr = day.atTime(5, 35)
        assertEquals(day.minusDays(1), PrayerLog.day(day.atTime(1, 0), fajr))
        assertEquals(day, PrayerLog.day(fajr, fajr))
        assertEquals(day, PrayerLog.day(day.atTime(1, 0), null))
        assertEquals(MarkedPrayer.Maghrib, MarkedPrayer.Isha.opens)
        assertEquals(MarkedPrayer.Maghrib, MarkedPrayer.Maghrib.opens)
    }
}
