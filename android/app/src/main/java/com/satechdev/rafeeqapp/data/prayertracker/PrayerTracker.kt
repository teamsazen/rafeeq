package com.satechdev.rafeeqapp.data.prayertracker

import android.content.Context
import android.content.SharedPreferences
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.satechdev.rafeeqapp.data.Settings
import com.satechdev.rafeeqapp.data.prayer.Reminders
import com.satechdev.rafeeqapp.data.prayer.local
import com.satechdev.rafeeqapp.data.prayer.prayerTimes
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.LocalDateTime
import java.util.concurrent.Executors
import org.json.JSONObject

/** The prayers marked as prayed, kept on the device under the same keys as the iOS app's. */
object PrayerTracker {
    private lateinit var app: Context
    private lateinit var prefs: SharedPreferences
    /** Setting alarms takes a while: one at a time, off the main thread. */
    private val alarms = Executors.newSingleThreadExecutor()

    var log by mutableStateOf(PrayerLog()); private set

    /** Whether a question comes an hour after each prayer. Off until turned on. */
    var asks by mutableStateOf(false); private set

    /** Goes up each time that question's tap asks for the tracker. */
    var requests by mutableIntStateOf(0); private set

    /** Also called by the reminders, which can run before the app has started. */
    @Synchronized
    fun init(context: Context) {
        if (::prefs.isInitialized) return
        app = context.applicationContext
        prefs = app.getSharedPreferences("prayer_tracker", Context.MODE_PRIVATE)
        val days = runCatching { JSONObject(prefs.getString("days", null) ?: "{}") }.getOrDefault(JSONObject())
        log = PrayerLog.of(days.keys().asSequence().associateWith { days.optInt(it) }, prefs.getStringSet("rests", null).orEmpty(), prefs.getString("restingSince", null))
        asks = prefs.getBoolean("ask", false)
    }

    fun set(prayer: MarkedPrayer, day: LocalDate, prayed: Boolean) {
        if (log.has(prayer, day) == prayed) return
        log = log.set(prayer, day, prayed)
        keep()
    }

    fun rests(day: LocalDate) = log.rests(day, today)

    /** Days without prayer: from today until it is ended, or one day gone by. */
    fun rest(on: Boolean, day: LocalDate) {
        val now = today
        val from = log.restingSince
        log = when {
            day == now -> log.rest(on, now)
            // Still lasting: this day alone is taken out of it.
            !on && from != null && day >= from -> log.rest(false, now).rest(true, now).setRest(false, day)
            else -> log.setRest(on, day)
        }
        keep()
    }

    fun ask(on: Boolean) {
        asks = on
        prefs.edit().putBoolean("ask", on).apply()
        alarms.execute { Reminders.schedule(app) }
    }

    /** What the question's tap carries, as the ayah of the day's does. */
    const val OPEN_VALUE = "prayerTracker"

    fun request() { requests++ }

    private fun keep() {
        prefs.edit()
            .putString("days", JSONObject(log.stored).toString())
            .putStringSet("rests", log.storedRests.toSet())
            .putString("restingSince", log.restingSince?.toString())
            .apply()
        // What is marked is not asked about.
        if (asks) alarms.execute { Reminders.scheduleQuestions(app) }
    }

    // ---------- Times ----------

    private class Times(val key: List<Any>, val at: List<LocalDateTime>)
    @Volatile private var times: Times? = null

    /** The day being prayed now, which lasts until Fajr. */
    val today: LocalDate get() = LocalDateTime.now().let { PrayerLog.day(it, at(MarkedPrayer.Fajr, it.toLocalDate())) }

    /** When [prayer] comes on [day]; null without a location. */
    fun at(prayer: MarkedPrayer, day: LocalDate): LocalDateTime? {
        val location = Settings.location ?: return null
        val key = listOf(location, day, Settings.calcMethod, Settings.asrMethod, Settings.highLatitude)
        val its = times?.takeIf { it.key == key } ?: prayerTimes(location, day, Settings.calcMethod, Settings.asrMethod, Settings.highLatitude)
            .let { Times(key, listOf(it.fajr, it.dhuhr, it.asr, it.maghrib, it.isha).map { at -> at.local() }) }.also { times = it }
        return its.at[prayer.ordinal]
    }

    /** Whether [prayer] of [day] can have been prayed by now. */
    fun open(prayer: MarkedPrayer, day: LocalDate): Boolean {
        val now = LocalDateTime.now()
        return at(prayer.opens, day)?.let { it <= now } ?: (day <= now.toLocalDate())
    }

    fun label(prayer: MarkedPrayer, day: LocalDate) = prayer.time.label(day.dayOfWeek == DayOfWeek.FRIDAY)
}
