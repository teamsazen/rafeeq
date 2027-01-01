package com.satechdev.rafeeqapp.data.fasting

import java.time.LocalDate

/** What a day's fast was. Kept by its [stored] number: never renumber them. */
enum class Fast(val stored: Int) {
    /** A fast of Ramadan, kept. */
    Ramadan(1),
    /** A day of Ramadan not fasted, to be made up. */
    Missed(2),
    /** Of one's own will, outside Ramadan. */
    Voluntary(3),
    /** In place of a day of Ramadan. */
    MadeUp(4),
}

/** The fasts of every day they were marked on, and those owed from before the app, added by hand. The same as iOS's FastLog. */
data class FastLog(private val days: Map<LocalDate, Fast> = emptyMap(), val owed: Int = 0) {
    val stored: Map<String, Int> get() = days.entries.associate { it.key.toString() to it.value.stored }

    operator fun get(day: LocalDate) = days[day]
    fun set(day: LocalDate, fast: Fast?) = copy(days = if (fast == null) days - day else days + (day to fast))

    fun count(fast: Fast) = days.values.count { it == fast }
    /** Days of [fast] from [first] to [last]. */
    fun count(fast: Fast, first: LocalDate, last: LocalDate) = days.count { it.value == fast && it.key in first..last }
    /** Days fasted from [first] to [last], whatever the fast was. */
    fun fasted(first: LocalDate, last: LocalDate) = days.count { it.value != Fast.Missed && it.key in first..last }

    /** Every fast kept. */
    val kept get() = days.values.count { it != Fast.Missed }
    val toMakeUp get() = (count(Fast.Missed) + owed - count(Fast.MadeUp)).coerceAtLeast(0)

    /** Moves what is to be made up by [by]; it never goes under none. */
    fun owe(by: Int): FastLog {
        val to = (toMakeUp + by).coerceAtLeast(0)
        return copy(owed = (to - count(Fast.Missed) + count(Fast.MadeUp)).coerceAtLeast(0))
    }

    /** The voluntary days, for telling which of them were sunnah. */
    val voluntary: List<LocalDate> get() = days.filterValues { it == Fast.Voluntary }.keys.sorted()

    companion object {
        fun of(stored: Map<String, Int>, owed: Int) = FastLog(
            stored.mapNotNull { (day, kind) ->
                val date = runCatching { LocalDate.parse(day) }.getOrNull() ?: return@mapNotNull null
                Fast.entries.firstOrNull { it.stored == kind }?.let { date to it }
            }.toMap(),
            owed.coerceAtLeast(0),
        )
    }
}
