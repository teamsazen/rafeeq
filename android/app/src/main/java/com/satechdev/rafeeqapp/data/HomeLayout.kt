package com.satechdev.rafeeqapp.data

import android.content.Context
import android.content.SharedPreferences
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.satechdev.rafeeqapp.data.prayer.DayTime

/**
 * What the person changed about Home and the bottom bar: the times on the prayer
 * card (Customize Today), the order of Explore's cards (hold one and drag it
 * onto another) and the bar's names. Same keys as the iOS app.
 */
object HomeLayout {
    private lateinit var prefs: SharedPreferences

    private val state = mutableStateMapOf<String, Boolean>()
    private fun save(key: String, on: Boolean) { state[key] = on; prefs.edit().putBoolean(key, on).apply() }

    /** The bottom bar shows its icons only, no names (Settings › Bottom bar); names by default. */
    var tabIconsOnly: Boolean get() = state["tabIconsOnly"] ?: false; set(on) = save("tabIconsOnly", on)

    /** Explore's cards by id, in the order they were left; empty until one is moved. */
    private var exploreOrder by mutableStateOf(emptyList<String>())

    /** The prayer card's times turned on or off in Customize Today, by DayTime id; the rest keep their default. */
    private val todayTimes = mutableStateMapOf<String, Boolean>()

    fun init(context: Context) {
        prefs = context.applicationContext.getSharedPreferences("home_layout", Context.MODE_PRIVATE)
        state["tabIconsOnly"] = prefs.getBoolean("tabIconsOnly", false)
        exploreOrder = prefs.getString("exploreOrder", null)?.split(',') ?: emptyList()
        for (time in DayTime.entries) {
            val key = "today.${time.id}"
            if (prefs.contains(key)) todayTimes[time.id] = prefs.getBoolean(key, time.onTodayByDefault)
        }
    }

    /** Whether the prayer card lists [time]: the five prayers always do. */
    fun showsOnToday(time: DayTime) = time.isPrayer || (todayTimes[time.id] ?: time.onTodayByDefault)

    fun setOnToday(time: DayTime, on: Boolean) {
        if (time.isPrayer) return
        todayTimes[time.id] = on
        prefs.edit().putBoolean("today.${time.id}", on).apply()
    }

    /** Explore's [ids] as the person arranged them; one the app has gained since comes last. */
    fun arranged(ids: List<String>): List<String> {
        val kept = exploreOrder.filter { it in ids }
        return kept + (ids - kept.toSet())
    }

    fun arrange(ids: List<String>) {
        exploreOrder = ids
        prefs.edit().putString("exploreOrder", ids.joinToString(",")).apply()
    }
}
