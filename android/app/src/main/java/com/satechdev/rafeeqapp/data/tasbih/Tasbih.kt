package com.satechdev.rafeeqapp.data.tasbih

import android.content.Context
import android.content.SharedPreferences
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.satechdev.rafeeqapp.data.Haptics
import java.time.LocalDate
import org.json.JSONObject

/** What the beads are cut from; [id] is how the choice is kept. The page's own light takes a little of the stone's colour, [tint]. */
enum class BeadStone(val id: String, val tint: Long) {
    Amber("amber", 0xFFD98A1C), Jade("jade", 0xFF3C8F68), Lapis("lapis", 0xFF2E4FB8), Carnelian("carnelian", 0xFFB5391F), Turquoise("turquoise", 0xFF2BA3A2),
    Tiger("tiger", 0xFFA8691F), Rose("rose", 0xFFD98399), Pearl("pearl", 0xFFB9A98C), Onyx("onyx", 0xFF5A5A66), Olive("olive", 0xFFA57B42),
}

/**
 * The tasbih: the dhikr being read, how far each has come, how it looks and everything ever
 * counted. Kept on the device, under the same keys as the iOS app's.
 */
object Tasbih {
    private lateinit var prefs: SharedPreferences

    var dhikr by mutableStateOf(TasbihDhikr.Fatimah); private set
    private var counts by mutableStateOf(emptyMap<String, Int>())
    private var goals by mutableStateOf(emptyMap<String, Int>())
    var log by mutableStateOf(TasbihLog()); private set
    var stone by mutableStateOf(BeadStone.Amber); private set

    /** The cord hangs down the page, or across it. */
    var vertical by mutableStateOf(false); private set
    var haptics by mutableStateOf(true); private set

    fun init(context: Context) {
        prefs = context.applicationContext.getSharedPreferences("tasbih", Context.MODE_PRIVATE)
        dhikr = TasbihDhikr.of(prefs.getString("dhikr", null)) ?: TasbihDhikr.Fatimah
        counts = read("counts")
        goals = read("goals")
        log = TasbihLog(read("totals"), read("days"), prefs.getInt("rounds", 0))
        stone = BeadStone.entries.firstOrNull { it.id == prefs.getString("stone", null) } ?: BeadStone.Amber
        vertical = prefs.getBoolean("vertical", false)
        // The beads are felt unless the app's haptics were turned off.
        haptics = prefs.getBoolean("haptics", Haptics.onFirstRun)
    }

    val total get() = counts[dhikr.id] ?: 0
    val goal get() = goal(dhikr)
    fun goal(of: TasbihDhikr) = goals[of.id] ?: TasbihDhikr.USUAL
    val place get() = TasbihPlace.of(dhikr, goal, total)

    fun count(): TasbihSignal {
        val next = TasbihPlace.of(dhikr, goal, total + 1)
        set(total + 1)
        log = log.add(credit(next), key(0), next.signal == TasbihSignal.Round && dhikr != TasbihDhikr.Free)
        saveLog()
        return next.signal
    }

    fun takeBack(): Boolean {
        if (total <= 0) return false
        val last = place
        set(total - 1)
        log = log.takeBack(credit(last), key(0), last.signal == TasbihSignal.Round && dhikr != TasbihDhikr.Free)
        saveLog()
        return true
    }

    /** Moves the beads only: what was counted stays counted. */
    fun set(total: Int) {
        counts = counts + (dhikr.id to total)
        write("counts", counts)
    }

    fun choose(value: TasbihDhikr) { dhikr = value; prefs.edit().putString("dhikr", value.id).apply() }
    fun choose(value: BeadStone) { stone = value; prefs.edit().putString("stone", value.id).apply() }
    fun hang(down: Boolean) { vertical = down; prefs.edit().putBoolean("vertical", down).apply() }
    fun feel(on: Boolean) { haptics = on; prefs.edit().putBoolean("haptics", on).apply() }

    fun aim(goal: Int) {
        goals = goals + (dhikr.id to goal.coerceIn(1, TasbihDhikr.MOST))
        write("goals", goals)
    }

    // ---------- Reading the log ----------

    /** The counts of the last [days] days, today's among them. */
    fun counted(days: Int) = (0 until days).sumOf { on(it) }

    fun on(daysAgo: Int) = log.days[key(daysAgo)] ?: 0

    /** Days in a row with a tasbih, up to today (or yesterday, if not yet today). */
    val streak: Int
        get() {
            val first = if (on(0) > 0) 0 else 1
            return generateSequence(first) { it + 1 }.takeWhile { on(it) > 0 }.count()
        }

    private fun credit(place: TasbihPlace) = dhikr.sets(goal).getOrNull(place.set)?.phrase?.id ?: dhikr.id

    private fun saveLog() {
        prefs.edit().putString("totals", JSONObject(log.totals).toString()).putString("days", JSONObject(log.days).toString()).putInt("rounds", log.rounds).apply()
    }

    private fun write(name: String, map: Map<String, Int>) = prefs.edit().putString(name, JSONObject(map).toString()).apply()

    private fun read(name: String): Map<String, Int> = runCatching {
        val o = JSONObject(prefs.getString(name, null) ?: return emptyMap())
        o.keys().asSequence().associateWith { o.getInt(it) }
    }.getOrDefault(emptyMap())

    private fun key(daysAgo: Int): String = LocalDate.now().minusDays(daysAgo.toLong()).toString()
}
