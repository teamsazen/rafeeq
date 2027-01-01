package com.satechdev.rafeeqapp.data.fasting

import com.satechdev.rafeeqapp.data.hijri.HijriCorrection
import com.satechdev.rafeeqapp.data.hijri.HijriDate
import java.time.LocalDate

/** A Hijri month as its fasts are shown, its days moved by the person's Hijri correction. */
data class FastMonth(val year: Int, val month: Int, val first: LocalDate, val length: Int) {
    val last: LocalDate get() = first.plusDays(length - 1L)
    val isRamadan get() = month == RAMADAN

    operator fun contains(day: LocalDate) = day in first..last
    /** The [n]th day, from 1. */
    fun day(n: Int): LocalDate = first.plusDays(n - 1L)
    fun number(day: LocalDate) = (day.toEpochDay() - first.toEpochDay() + 1).toInt()

    companion object {
        private const val RAMADAN = 9

        fun of(year: Int, month: Int, correction: HijriCorrection) =
            FastMonth(year, month, HijriDate.toGregorian(year, month, 1).minusDays(correction.days), HijriDate.daysInMonth(year, month))

        /** The month [day] is in. */
        fun of(day: LocalDate, correction: HijriCorrection) = correction.hijri(day).let { of(it.year, it.month, correction) }

        /** The Ramadan that is on, or the next one to come. */
        fun coming(today: LocalDate, correction: HijriCorrection) =
            correction.hijri(today).let { of(if (it.month > RAMADAN) it.year + 1 else it.year, RAMADAN, correction) }

        /**
         * The months there are to see on [today], the latest first: the Ramadan that is on or
         * coming, every month back to the Ramadan before it, and [ramadans] from there on back.
         */
        fun all(today: LocalDate, correction: HijriCorrection, ramadans: Int = 12): List<FastMonth> {
            val coming = coming(today, correction)
            val between = (1..11).map { coming.year * 12 + RAMADAN - 1 - it }.map { of(it / 12, it % 12 + 1, correction) }.filter { it.first <= today }
            return listOf(coming) + between + (1..ramadans).map { of(coming.year - it, RAMADAN, correction) }
        }
    }
}
