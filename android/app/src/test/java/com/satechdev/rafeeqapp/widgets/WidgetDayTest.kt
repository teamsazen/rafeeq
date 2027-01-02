package com.satechdev.rafeeqapp.widgets

import com.satechdev.rafeeqapp.data.hijri.HijriCorrection
import com.satechdev.rafeeqapp.data.prayer.AsrMethod
import com.satechdev.rafeeqapp.data.prayer.DayTime
import com.satechdev.rafeeqapp.data.prayer.HighLatitude
import com.satechdev.rafeeqapp.data.prayer.PrayerCalcMethod
import com.satechdev.rafeeqapp.data.prayer.PrayerDay
import com.satechdev.rafeeqapp.data.prayer.UserLocation
import com.satechdev.rafeeqapp.data.prayer.local
import java.time.LocalDate
import java.time.LocalDateTime
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class WidgetDayTest {
    private fun day(date: LocalDate) = PrayerDay.of(UserLocation(31.5204, 74.3587), date, PrayerCalcMethod.Karachi, AsrMethod.Hanafi, HighLatitude.AngleBased)
    private fun at(now: LocalDateTime) = WidgetDay(now, HijriCorrection.None, ::day)
    private val date = LocalDate.of(2027, 1, 2)

    @Test fun `each prayer is next until it comes`() {
        val asr = day(date).today.asr.local()
        assertEquals(DayTime.Asr, at(asr.minusSeconds(1)).next.time)
        val now = at(asr)
        assertEquals(DayTime.Maghrib, now.next.time)
        assertEquals(now.next.at, now.until)
        assertEquals(5, now.prayers.size)
    }

    @Test fun `after isha the row is tomorrow's`() {
        val night = at(day(date).today.isha.local())
        assertEquals(DayTime.Fajr, night.next.time)
        assertEquals(date.plusDays(1), night.next.at.toLocalDate())
        assertTrue(night.prayers.all { it.at.toLocalDate() == date.plusDays(1) })
        assertEquals(date.plusDays(1).atStartOfDay(), night.until)
    }

    @Test fun `before ramadan the days to it`() {
        val its = at(date.atTime(12, 0)).ramadan as WidgetDay.Ramadan.Coming
        assertEquals(37, its.days)
        assertEquals(LocalDate.of(2027, 2, 8), its.first)
        assertEquals(1, (at(LocalDate.of(2027, 2, 7).atTime(23, 59)).ramadan as WidgetDay.Ramadan.Coming).days)
    }

    @Test fun `in ramadan suhoor, then iftar, then the next day`() {
        val first = LocalDate.of(2027, 2, 8)
        val fajr = day(first).today.fajr.local()
        val maghrib = day(first).today.maghrib.local()
        val early = at(fajr.minusMinutes(6))
        assertTrue((early.ramadan as WidgetDay.Ramadan.Day).suhoorNext)
        assertEquals(fajr.minusMinutes(5), early.until)
        val fasting = at(maghrib.minusSeconds(1)).ramadan as WidgetDay.Ramadan.Day
        assertFalse(fasting.suhoorNext)
        assertEquals(1, fasting.number)
        assertEquals(maghrib, fasting.iftar)
        assertEquals(2, (at(maghrib).ramadan as WidgetDay.Ramadan.Day).number)
    }

    @Test fun `ramadan's last evening stays, then the next ramadan`() {
        var last = LocalDate.of(2027, 2, 8)
        while (HijriCorrection.None.hijri(last.plusDays(1)).month == 9) last = last.plusDays(1)
        assertEquals(last, (at(last.atTime(23, 0)).ramadan as WidgetDay.Ramadan.Day).date)
        assertTrue((at(last.plusDays(1).atTime(1, 0)).ramadan as WidgetDay.Ramadan.Coming).days > 300)
    }
}
