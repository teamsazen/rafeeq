package com.satechdev.rafeeqapp.data.prayertracker

import com.satechdev.rafeeqapp.data.prayer.DayTime
import java.time.LocalDate
import java.time.LocalDateTime

/** The five prayers, as they are marked. */
enum class MarkedPrayer(val time: DayTime) {
    Fajr(DayTime.Fajr), Dhuhr(DayTime.Dhuhr), Asr(DayTime.Asr), Maghrib(DayTime.Maghrib), Isha(DayTime.Isha);

    /**
     * The prayer whose time lets this one be marked: its own, but Asr can be joined to Dhuhr and
     * Isha to Maghrib, as a traveller does.
     */
    val opens get() = when (this) { Asr -> Dhuhr; Isha -> Maghrib; else -> this }

    internal val bit get() = 1 shl ordinal
}

/** Which of the five were prayed on each day, for as long as they have been marked. */
data class PrayerLog(
    /** By the day's number, a bit for each prayer. Days with none are not kept. */
    private val marks: Map<Long, Int> = emptyMap(),
    /** Days on which no prayer was due, as in a woman's period: they neither add to the days in a row nor break them. */
    private val rests: Set<Long> = emptySet(),
    /** The day such a time began, while it lasts. */
    val restingSince: LocalDate? = null,
) {
    /** As kept: "yyyy-MM-dd" to bits, and the days of rest as they are written. */
    val stored get() = marks.entries.associate { LocalDate.ofEpochDay(it.key).toString() to it.value }
    val storedRests get() = rests.sorted().map { LocalDate.ofEpochDay(it).toString() }

    fun has(prayer: MarkedPrayer, day: LocalDate) = bits(day) and prayer.bit != 0
    fun count(day: LocalDate) = Integer.bitCount(bits(day))
    private fun bits(day: LocalDate) = marks[day.toEpochDay()] ?: 0

    fun set(prayer: MarkedPrayer, day: LocalDate, prayed: Boolean): PrayerLog {
        val bits = if (prayed) bits(day) or prayer.bit else bits(day) and prayer.bit.inv()
        return copy(marks = if (bits == 0) marks - day.toEpochDay() else marks + (day.toEpochDay() to bits))
    }

    // ---------- Rest ----------

    /** Whether [day] is one of rest; one that lasts still goes on to [today]. */
    fun rests(day: LocalDate, today: LocalDate) = day.toEpochDay() in rests || restingSince != null && day >= restingSince && day <= today

    /** Begins the rest at [today], or ends it: prayers are due again from [today] on. */
    fun rest(on: Boolean, today: LocalDate): PrayerLog {
        val gone = if (on || restingSince == null) emptySet() else (restingSince.toEpochDay() until today.toEpochDay()).toSet()
        return copy(rests = rests + gone - today.toEpochDay(), restingSince = if (on) restingSince ?: today else null)
    }

    /** Sets one day gone by. */
    fun setRest(on: Boolean, day: LocalDate) = copy(rests = if (on) rests + day.toEpochDay() else rests - day.toEpochDay())

    // ---------- Sums ----------

    val total get() = marks.values.sumOf { Integer.bitCount(it) }
    /** Days with all five. */
    val full get() = marks.values.count { it == ALL }
    /** The first day anything was marked on. */
    val first get() = marks.keys.minOrNull()?.let(LocalDate::ofEpochDay)

    /** How many of the [days] up to [day] had [prayer]. */
    fun count(prayer: MarkedPrayer, days: Int, day: LocalDate) = (0L until days).count { has(prayer, day.minusDays(it)) }

    /** How many of the [days] up to [day] had prayers due. */
    fun due(days: Int, day: LocalDate) = (0L until days).count { day.minusDays(it).let { on -> count(on) > 0 || !rests(on, day) } }

    /**
     * Days in a row with all five, up to [day]; a [day] not finished yet does not break them, and
     * days of rest are passed over.
     */
    fun streak(day: LocalDate): Int {
        val from = first?.toEpochDay() ?: return 0
        var at = day.toEpochDay()
        var n = 0
        if (marks[at] != ALL) at--
        while (at >= from) {
            if (marks[at] == ALL) n++ else if (!rests(LocalDate.ofEpochDay(at), day)) break
            at--
        }
        return n
    }

    fun longest(day: LocalDate): Int {
        val from = first?.toEpochDay() ?: return 0
        var best = 0
        var run = 0
        for (at in from..maxOf(from, day.toEpochDay())) {
            if (marks[at] == ALL) best = maxOf(best, ++run) else if (!rests(LocalDate.ofEpochDay(at), day)) run = 0
        }
        return best
    }

    companion object {
        const val ALL = 0b11111

        fun of(stored: Map<String, Int>, rests: Collection<String> = emptyList(), restingSince: String? = null) = PrayerLog(
            stored.mapNotNull { (day, bits) -> if (bits and ALL == 0) null else written(day)?.let { it.toEpochDay() to (bits and ALL) } }.toMap(),
            rests.mapNotNull { written(it)?.toEpochDay() }.toSet(),
            restingSince?.let(::written),
        )

        private fun written(day: String) = runCatching { LocalDate.parse(day) }.getOrNull()

        /** The day being prayed at [now]: it lasts until the next Fajr, as Isha can be prayed till then. */
        fun day(now: LocalDateTime, fajr: LocalDateTime?): LocalDate = now.toLocalDate().let { if (fajr != null && now < fajr) it.minusDays(1) else it }
    }
}
