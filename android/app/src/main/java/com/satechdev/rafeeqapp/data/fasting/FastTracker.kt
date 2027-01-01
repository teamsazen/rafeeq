package com.satechdev.rafeeqapp.data.fasting

import android.content.Context
import android.content.SharedPreferences
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.satechdev.rafeeqapp.BuildConfig
import com.satechdev.rafeeqapp.data.Settings
import com.satechdev.rafeeqapp.data.prayer.Reminders
import java.time.DayOfWeek
import java.time.LocalDate
import java.util.concurrent.Executors
import org.json.JSONObject

/** The fasts marked, kept on the device under the same keys as the iOS app's. */
object FastTracker {
    private lateinit var app: Context
    private lateinit var prefs: SharedPreferences
    /** Setting alarms takes a while: one at a time, off the main thread. */
    private val alarms = Executors.newSingleThreadExecutor()

    var log by mutableStateOf(FastLog()); private set

    /** Ramadan's question: whether it comes, when (in minutes from midnight), and whether again after iftar if it was not answered. */
    var asks by mutableStateOf(true); private set
    var askAt by mutableIntStateOf(ASK_AT); private set
    var asksAgain by mutableStateOf(true); private set

    /** Goes up each time that question's tap asks for the tracker. */
    var requests by mutableIntStateOf(0); private set

    /** Also called by the reminders, which can run before the app has started. */
    @Synchronized
    fun init(context: Context) {
        if (::prefs.isInitialized) return
        app = context.applicationContext
        prefs = app.getSharedPreferences("fast_tracker", Context.MODE_PRIVATE)
        val days = runCatching { JSONObject(prefs.getString("days", null) ?: "{}") }.getOrDefault(JSONObject())
        log = FastLog.of(days.keys().asSequence().associateWith { days.optInt(it) }, prefs.getInt("owed", 0))
        asks = prefs.getBoolean("ask", true)
        askAt = prefs.getInt("askAt", ASK_AT)
        asksAgain = prefs.getBoolean("askAgain", true)
    }

    /** In debug builds another day can be set, to see Ramadan before it comes. */
    val today: LocalDate get() = (if (BuildConfig.DEBUG) prefs.getString("debugDay", null) else null)?.let(LocalDate::parse) ?: LocalDate.now()

    /** The Hijri month it is, the Ramadan that is on or coming, and all there are to see. */
    val month get() = FastMonth.of(today, Settings.hijriCorrection)
    val ramadan get() = FastMonth.coming(today, Settings.hijriCorrection)
    val months get() = FastMonth.all(today, Settings.hijriCorrection)

    fun set(day: LocalDate, fast: Fast?) {
        if (log[day] == fast) return
        log = log.set(day, fast)
        keep()
        // What is answered is not asked about.
        Reminders.clearFastQuestions(app, day)
        alarms.execute { Reminders.scheduleFastQuestions(app) }
    }

    /** Every day of [month] up to today kept, but for those marked already. */
    fun keepAll(month: FastMonth) {
        val now = today
        log = (1..month.length).map(month::day).filter { it <= now && log[it] == null }.fold(log) { its, day -> its.set(day, Fast.Ramadan) }
        keep()
    }

    fun owe(by: Int) { log = log.owe(by); keep() }

    private fun keep() = prefs.edit().putString("days", JSONObject(log.stored).toString()).putInt("owed", log.owed).apply()

    /** The days of a Ramadan gone by, and how many were kept; today is one of them once it is answered. */
    fun kept(month: FastMonth): Pair<Int, Int> {
        val now = today
        val until = minOf(if (log[now] == null) now.minusDays(1) else now, month.last)
        return log.count(Fast.Ramadan, month.first, month.last) to month.number(until).coerceAtLeast(0)
    }

    /** The two Eids and the three days after Eid al-Adha have no fast. */
    fun barred(day: LocalDate) = Settings.hijriCorrection.hijri(day).let { (it.month == 10 && it.day == 1) || (it.month == 12 && it.day in 10..13) }

    /** Of one's own fasts: Mondays and Thursdays, the 13th to 15th, and Ashura and Arafah. */
    class Sunnah(val weekly: Int, val white: Int, val great: Int)
    val sunnah: Sunnah get() {
        val its = log.voluntary
        val hijri = its.map(Settings.hijriCorrection::hijri)
        return Sunnah(
            its.count { it.dayOfWeek == DayOfWeek.MONDAY || it.dayOfWeek == DayOfWeek.THURSDAY },
            hijri.count { it.day in 13..15 },
            hijri.count { (it.month == 1 && it.day == 10) || (it.month == 12 && it.day == 9) },
        )
    }

    // ---------- The question ----------

    fun ask(on: Boolean) { asks = on; prefs.edit().putBoolean("ask", on).apply(); reschedule() }
    fun askAt(minutes: Int) { askAt = minutes; prefs.edit().putInt("askAt", minutes).apply(); reschedule() }
    fun askAgain(on: Boolean) { asksAgain = on; prefs.edit().putBoolean("askAgain", on).apply(); reschedule() }
    private fun reschedule() = alarms.execute { Reminders.schedule(app) }

    fun request() { requests++ }

    /** What the question's tap carries, as the ayah of the day's does. */
    const val OPEN_VALUE = "fasting"
    private const val ASK_AT = 11 * 60
}
