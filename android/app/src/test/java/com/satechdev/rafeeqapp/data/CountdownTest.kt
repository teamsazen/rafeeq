package com.satechdev.rafeeqapp.data

import com.satechdev.rafeeqapp.data.hijri.HijriCorrection
import com.satechdev.rafeeqapp.data.hijri.HijriDate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.LocalDateTime

class CountdownTest {
    private val maghrib = { d: LocalDate -> d.atTime(18, 0) }
    private fun state(now: LocalDateTime, config: String = "", correction: HijriCorrection = HijriCorrection.None) =
        Countdown.at(now, Countdown.occasions(now.toLocalDate(), correction, config, maghrib))

    private val ramadan = HijriDate.toGregorian(1448, 9, 1)
    private val fitr = HijriDate.toGregorian(1448, 10, 1)
    private val adha = HijriDate.toGregorian(1448, 12, 10)

    @Test
    fun ramadanCountsDownToMaghribTheEveningBefore() {
        val now = ramadan.minusDays(10).atTime(18, 0)
        val s = state(now)!!
        assertEquals(Countdown.Kind.Ramadan, s.occasion.kind)
        assertEquals(java.time.Duration.ofDays(9), s.left)
    }

    @Test
    fun greetsThroughTheDayThenHides() {
        assertTrue(state(ramadan.minusDays(1).atTime(19, 0))!!.greeting)
        assertTrue(state(ramadan.atTime(23, 0))!!.greeting)
        assertNull(state(ramadan.plusDays(1).atTime(12, 0)))
    }

    @Test
    fun eidsShowAWeekBefore() {
        assertNull(state(fitr.minusDays(9).atTime(12, 0)))
        assertNull(state(adha.minusDays(10).atTime(12, 0)))
        assertEquals(Countdown.Kind.EidUlFitr, state(fitr.minusDays(5).atTime(12, 0))!!.occasion.kind)
        // Arafah comes first, and gives way to the Eid at its Maghrib.
        assertEquals(Countdown.Kind.Arafah, state(adha.minusDays(3).atTime(12, 0))!!.occasion.kind)
        assertEquals(Countdown.Kind.Arafah, state(adha.minusDays(1).atTime(12, 0))!!.occasion.kind)
        assertEquals(Countdown.Kind.EidUlAdha, state(adha.minusDays(1).atTime(19, 0))!!.occasion.kind)
        assertTrue(state(adha.atTime(12, 0))!!.greeting)
    }

    @Test
    fun theOtherDaysShowAWeekBefore() {
        // Two months before Ramadan it is on, and before that nothing is.
        assertNull(state(ramadan.minusDays(62).atTime(12, 0)))
        assertEquals(Countdown.Kind.Ramadan, state(ramadan.minusDays(60).atTime(12, 0))!!.occasion.kind)
        val days = listOf(
            Triple(Countdown.Kind.NewYear, 1, 1), Triple(Countdown.Kind.Ashura, 1, 10),
            Triple(Countdown.Kind.RabiulAwwal, 3, 12), Triple(Countdown.Kind.ShabeBarat, 8, 15),
        )
        for ((kind, month, day) in days) {
            val on = HijriDate.toGregorian(1449, month, day)
            assertTrue(state(on.minusDays(9).atTime(12, 0))?.occasion?.kind != kind)
            assertEquals(kind, state(on.minusDays(7).atTime(12, 0))!!.occasion.kind)
            assertTrue(state(on.atTime(12, 0))!!.let { it.greeting && it.occasion.kind == kind })
        }
        // Once Shab-e-Barat is over, Ramadan's is back.
        assertEquals(Countdown.Kind.Ramadan, state(HijriDate.toGregorian(1449, 8, 16).atTime(12, 0))!!.occasion.kind)
    }

    @Test
    fun remoteConfigCanHideShiftAndWiden() {
        val now = ramadan.minusDays(10).atTime(12, 0)
        assertNull(state(now, """{"ramadan":{"enabled":false}}"""))
        assertNull(state(now, """{"enabled":false}"""))
        assertNull(state(ramadan.minusDays(100).atTime(12, 0)))
        assertEquals(Countdown.Kind.Ramadan, state(ramadan.minusDays(100).atTime(12, 0), """{"ramadan":{"show_days":120}}""")!!.occasion.kind)
        val shifted = state(now, """{"ramadan":{"shift_days":1}}""")!!
        assertEquals(ramadan.plusDays(1), shifted.occasion.day)
        assertEquals(Countdown.Kind.Ramadan, state(now, "not json")!!.occasion.kind)
    }
}
