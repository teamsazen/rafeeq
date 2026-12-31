package com.satechdev.rafeeqapp.screens

import com.satechdev.rafeeqapp.data.Settings
import com.satechdev.rafeeqapp.data.hijri.HijriCorrection
import com.satechdev.rafeeqapp.data.hijri.HijriDate
import com.satechdev.rafeeqapp.data.prayer.SUHOOR_BEFORE_FAJR
import com.satechdev.rafeeqapp.data.prayer.local
import com.satechdev.rafeeqapp.data.prayer.prayerTimes
import java.time.LocalDate
import java.time.LocalDateTime

/** A day of Ramadan: when suhoor ends (a little before Fajr) and iftar is (at Maghrib), once there is a location. */
internal class RamadanDay(val number: Int, val date: LocalDate, val suhoor: LocalDateTime?, val iftar: LocalDateTime?) {
    /** The day after an odd night of the last ten, as the night comes before its day. */
    val afterOddNight get() = number > 20 && number % 2 == 1
}

/** The Ramadan of a Hijri [year], its days moved by the person's Hijri correction. */
internal class RamadanMonth(val year: Int, private val correction: HijriCorrection) {
    val first: LocalDate = HijriDate.toGregorian(year, MONTH, 1).minusDays(correction.days)
    val length = HijriDate.daysInMonth(year, MONTH)
    val last: LocalDate get() = first.plusDays(length - 1L)

    operator fun contains(date: LocalDate) = date in first..last

    /** Its days, with the times worked out as everywhere in the app. */
    fun days(): List<RamadanDay> = List(length) { n ->
        val date = first.plusDays(n.toLong())
        val times = Settings.location?.let { prayerTimes(it, date, Settings.calcMethod, Settings.asrMethod, Settings.highLatitude) }
        RamadanDay(n + 1, date, times?.fajr?.local()?.minusMinutes(SUHOOR_BEFORE_FAJR), times?.maghrib?.local())
    }

    companion object {
        const val MONTH = 9

        /** As far as the Hijri calendar's own tables go. */
        val YEARS = 1356..1500

        /** The year of the Ramadan that is on, or the next one to come. */
        fun coming(today: LocalDate, correction: HijriCorrection): Int =
            correction.hijri(today).let { if (it.month > MONTH) it.year + 1 else it.year }.coerceIn(YEARS)
    }
}

/** What is said at suhoor and iftar. */
internal object RamadanDuas {
    /** The intention, in the scholars' words: it is not from a hadith. */
    const val SUHOOR = "وَبِصَوْمِ غَدٍ نَوَيْتُ مِنْ شَهْرِ رَمَضَانَ"
    /** Abu Dawud 2357. */
    const val IFTAR = "ذَهَبَ الظَّمَأُ وَابْتَلَّتِ الْعُرُوقُ\nوَثَبَتَ الْأَجْرُ إِنْ شَاءَ اللَّهُ"
    /** Abu Dawud 2358, without the words later added to it. */
    const val IFTAR_OTHER = "اَللّٰهُمَّ لَكَ صُمْتُ\nوَعَلٰى رِزْقِكَ أَفْطَرْتُ"
}
