package com.satechdev.rafeeqapp.data.tasbih

import kotlin.math.abs

/** A phrase counted on the beads; [id] is the name its counts are kept under. */
enum class TasbihPhrase(val id: String, val arabic: String) {
    SubhanAllah("subhanallah", "سُبْحَانَ اللّٰهِ"),
    Alhamdulillah("alhamdulillah", "اَلْحَمْدُ لِلّٰهِ"),
    AllahuAkbar("allahuakbar", "اَللّٰهُ أَكْبَرُ"),
    LaHawla("lahawla", "لَا حَوْلَ وَلَا قُوَّةَ إِلَّا بِاللّٰهِ"),
    Kalima("kalima", "لَا إِلٰهَ إِلَّا اللّٰهُ مُحَمَّدٌ رَّسُولُ اللّٰهِ"),
}

/** One phrase of a round, and how many times it is read. */
data class TasbihSet(val phrase: TasbihPhrase, val count: Int)

/** What a tasbih is read for: free counting, Tasbih Fatimah's three phrases, or one phrase. */
enum class TasbihDhikr(val id: String, val phrase: TasbihPhrase? = null) {
    Fatimah("fatimah"),
    SubhanAllah("subhanallah", TasbihPhrase.SubhanAllah),
    Alhamdulillah("alhamdulillah", TasbihPhrase.Alhamdulillah),
    AllahuAkbar("allahuakbar", TasbihPhrase.AllahuAkbar),
    LaHawla("lahawla", TasbihPhrase.LaHawla),
    Kalima("kalima", TasbihPhrase.Kalima),
    Free("free");

    /** Whether the person sets how many make a round. */
    val hasGoal get() = phrase != null

    /** The phrases of a round in order; free counting has none. */
    fun sets(goal: Int): List<TasbihSet> = when {
        this == Fatimah -> listOf(TasbihSet(TasbihPhrase.SubhanAllah, 33), TasbihSet(TasbihPhrase.Alhamdulillah, 33), TasbihSet(TasbihPhrase.AllahuAkbar, 34))
        phrase != null -> listOf(TasbihSet(phrase, goal))
        else -> emptyList()
    }

    companion object {
        /** A round of one phrase, unless the person sets another, and the beads between free counting's marks. */
        const val USUAL = 33
        const val MOST = 9999
        fun of(id: String?) = entries.firstOrNull { it.id == id }
    }
}

/** What a count ended: nothing, one phrase of several, or the whole round. */
enum class TasbihSignal { Tick, Set, Round }

/**
 * Where a dhikr stands: the phrase being read among the round's ([set]), the [count] within it (a
 * finished phrase stays at its last until the next count), how many it takes (null when counting
 * freely) and the [round], from 1.
 */
data class TasbihPlace(val set: Int, val count: Int, val goal: Int?, val round: Int, val signal: TasbihSignal) {
    companion object {
        fun of(dhikr: TasbihDhikr, goal: Int, total: Int): TasbihPlace {
            val sets = dhikr.sets(goal)
            if (sets.isEmpty()) return TasbihPlace(0, total, null, 1, if (total > 0 && total % TasbihDhikr.USUAL == 0) TasbihSignal.Round else TasbihSignal.Tick)
            val whole = sets.sumOf { it.count }
            var left = if (total == 0) 0 else (total - 1) % whole + 1
            var at = 0
            while (left > sets[at].count) left -= sets[at++].count
            val signal = if (left != sets[at].count) TasbihSignal.Tick else if (at == sets.lastIndex) TasbihSignal.Round else TasbihSignal.Set
            return TasbihPlace(at, left, sets[at].count, if (total == 0) 1 else (total - 1) / whole + 1, signal)
        }
    }
}

/**
 * Everything ever counted: for good by phrase ("free" when none), by day ("yyyy-MM-dd") for a year
 * and more, and the rounds finished. A reset of the beads takes nothing from it; taking a bead back does.
 */
data class TasbihLog(val totals: Map<String, Int> = emptyMap(), val days: Map<String, Int> = emptyMap(), val rounds: Int = 0) {
    val total get() = totals.values.sum()
    val best get() = days.values.maxOrNull() ?: 0

    fun add(id: String, day: String, round: Boolean): TasbihLog {
        val all = days + (day to (days[day] ?: 0) + 1)
        return TasbihLog(totals + (id to (totals[id] ?: 0) + 1), if (all.size > KEEP) all - all.keys.min() else all, rounds + if (round) 1 else 0)
    }

    fun takeBack(id: String, day: String, round: Boolean) = TasbihLog(totals.less(id), days.less(day), (rounds - if (round) 1 else 0).coerceAtLeast(0))

    private fun Map<String, Int>.less(key: String): Map<String, Int> {
        val count = this[key] ?: return this
        return if (count > 1) this + (key to count - 1) else this - key
    }

    companion object {
        /** Days kept one by one; the totals are kept for good. */
        const val KEEP = 400
    }
}

/**
 * One swipe moves one bead, however far or fast the finger goes, as one pull on a real tasbih does.
 * The bead stays under the finger, and slips past the thumb halfway.
 */
class BeadSwipe(private val canGoBack: Boolean) {
    private var travel = 0f

    /** The bead this swipe moved: 1, -1, or 0 when there was none to take back. */
    var step: Int? = null
        private set

    /** How far the beads have moved since the swipe began, in beads. */
    val shown: Float
        get() {
            val low = if (canGoBack && step != 1) -1f else 0f
            val high = if (step == -1) 0f else 1f
            return if (travel > high) high + resist(travel - high) else if (travel < low) low - resist(low - travel) else travel
        }

    /** Follows the finger. Returns the step at the moment the bead slips past, once in a swipe. */
    fun move(beads: Float): Int? {
        travel += beads
        return settle(travel)
    }

    /** A short flick counts too, if that is where it was going. */
    fun lift(velocity: Float): Int? = settle(travel + velocity * GLIDE)

    private fun settle(place: Float): Int? {
        if (step != null || abs(place) < EDGE || place * travel <= 0) return null
        step = if (place > 0) 1 else if (canGoBack) -1 else 0
        return step
    }

    /** Gives less and less, up to a third of a bead. */
    private fun resist(over: Float) = over / (1 + 3 * over)

    private companion object {
        /** Half a bead of travel takes it past the thumb. */
        const val EDGE = .5f
        /** How long a flick would have gone on, in seconds. */
        const val GLIDE = .12f
    }
}
