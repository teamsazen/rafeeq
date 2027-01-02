package com.satechdev.rafeeqapp.widgets

import com.satechdev.rafeeqapp.data.fasting.FastMonth
import com.satechdev.rafeeqapp.data.hijri.HijriCorrection
import com.satechdev.rafeeqapp.data.prayer.DayTime
import com.satechdev.rafeeqapp.data.prayer.PrayerDay
import com.satechdev.rafeeqapp.data.prayer.SUHOOR_BEFORE_FAJR
import com.satechdev.rafeeqapp.data.prayer.local
import java.time.LocalDate
import java.time.LocalDateTime

/**
 * What the widgets show at [now]. The iOS app's WidgetDay (Widgets/Common) works the same out.
 *
 * The row of prayers is the day of the [next] one: after Isha it turns to tomorrow's, Fajr first.
 */
class WidgetDay(val now: LocalDateTime, correction: HijriCorrection, private val times: (LocalDate) -> PrayerDay) {
    class Slot(val time: DayTime, val at: LocalDateTime)

    val prayers: List<Slot>
    val next: Slot
    val hijri = correction.hijri(now.toLocalDate())

    init {
        val today = slots(now.toLocalDate())
        prayers = if (today.any { it.at > now }) today else slots(now.toLocalDate().plusDays(1))
        next = prayers.first { it.at > now }
    }

    private fun slots(date: LocalDate) = times(date).today.let {
        listOf(DayTime.Fajr to it.fajr, DayTime.Dhuhr to it.dhuhr, DayTime.Asr to it.asr, DayTime.Maghrib to it.maghrib, DayTime.Isha to it.isha)
            .map { (time, at) -> Slot(time, at.local()) }
    }

    /** Ramadan as it is coming, or one of its days. */
    sealed interface Ramadan {
        class Coming(val days: Int, val first: LocalDate) : Ramadan
        /** The [number]th fast; once its iftar has come, the next day's. */
        class Day(val number: Int, val date: LocalDate, val suhoor: LocalDateTime, val iftar: LocalDateTime, val suhoorNext: Boolean) : Ramadan
    }

    val ramadan: Ramadan

    init {
        val today = now.toLocalDate()
        val month = FastMonth.coming(today, correction)
        ramadan = if (today !in month) Ramadan.Coming((month.first.toEpochDay() - today.toEpochDay()).toInt(), month.first) else {
            val over = times(today).today.maghrib.local() <= now
            val date = if (over && today != month.last) today.plusDays(1) else today
            val t = times(date).today
            val suhoor = t.fajr.local().minusMinutes(SUHOOR_BEFORE_FAJR)
            Ramadan.Day(month.number(date), date, suhoor, t.maghrib.local(), now < suhoor)
        }
    }

    /** When something here changes next: a prayer comes, suhoor ends, or the date turns. */
    val until: LocalDateTime
        get() = listOfNotNull(next.at, now.toLocalDate().plusDays(1).atStartOfDay(), (ramadan as? Ramadan.Day)?.suhoor?.takeIf { it > now }).min()
}
