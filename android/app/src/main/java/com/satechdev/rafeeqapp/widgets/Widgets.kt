package com.satechdev.rafeeqapp.widgets

import android.app.AlarmManager
import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.res.Configuration
import android.graphics.Bitmap
import android.graphics.Paint
import android.graphics.drawable.Icon
import android.os.Build
import android.os.Bundle
import android.os.SystemClock
import android.util.TypedValue
import android.view.View
import android.widget.RemoteViews
import androidx.annotation.StringRes
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.satechdev.rafeeqapp.AppActivity
import com.satechdev.rafeeqapp.R
import com.satechdev.rafeeqapp.Route
import com.satechdev.rafeeqapp.data.Settings
import com.satechdev.rafeeqapp.data.ThemeMode
import com.satechdev.rafeeqapp.data.prayer.PrayerDay
import com.satechdev.rafeeqapp.data.prayer.Reminders
import com.satechdev.rafeeqapp.data.prayer.formatTime
import com.satechdev.rafeeqapp.data.quran.DailyAyah
import com.satechdev.rafeeqapp.data.quran.IndoPakText
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId
import java.util.Locale
import java.util.concurrent.Executors
import kotlin.math.min
import kotlin.math.sqrt
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeoutOrNull

/** The home screen's widgets; [across] and [tall] are their size in the design's points. */
enum class WidgetKind(val receiver: Class<out AppWidgetProvider>, @StringRes val title: Int, @StringRes val about: Int, val across: Int, val tall: Int) {
    Next(NextPrayerWidget::class.java, R.string.widgetNext, R.string.widgetNextAbout, 170, 170),
    Today(TodayPrayersWidget::class.java, R.string.widgetToday, R.string.widgetTodayAbout, 364, 170),
    Ramadan(RamadanWidget::class.java, R.string.widgetRamadan, R.string.widgetRamadanAbout, 364, 170),
    Ayah(AyahWidget::class.java, R.string.widgetAyah, R.string.widgetAyahAbout, 364, 364);

    /** What a tap on it asks the app for. */
    val open get() = if (this == Ayah) DailyAyah.OPEN_VALUE else "widget$name"
}

/**
 * Draws the widgets that are on the home screen: when the app's settings change, and at each
 * moment something on them does (an alarm that does not wake the phone). Between those the time
 * left runs on its own.
 */
object Widgets {
    private const val RC_REFRESH = 7500
    private const val RC_OPEN = 7510
    /** As large as a widget's picture is drawn; on a larger one it is stretched. */
    private const val MOST = 1_300_000f
    private val work = Executors.newSingleThreadExecutor()

    /** The screen a widget's tap asked for. */
    var asked by mutableStateOf<Route?>(null)

    fun opened(value: String?) {
        asked = when (value) {
            WidgetKind.Next.open, WidgetKind.Today.open -> Route.PrayerTimes
            WidgetKind.Ramadan.open -> Route.Ramadan
            else -> return
        }
    }

    fun refresh(context: Context, done: () -> Unit = {}) {
        val app = context.applicationContext
        work.execute {
            try {
                // A failure here must never take the app or a reminder down with it.
                runCatching { draw(app) }
            } finally {
                done()
            }
        }
    }

    fun day(now: LocalDateTime = LocalDateTime.now()): WidgetDay? {
        val location = Settings.location ?: return null
        return WidgetDay(now, Settings.hijriCorrection) { PrayerDay.of(location, it, Settings.calcMethod, Settings.asrMethod, Settings.highLatitude) }
    }

    private fun draw(app: Context) {
        val manager = AppWidgetManager.getInstance(app) ?: return
        val placed = WidgetKind.entries.associateWith { manager.getAppWidgetIds(ComponentName(app, it.receiver)) }.filterValues { it.isNotEmpty() }
        val alarms = app.getSystemService(AlarmManager::class.java)
        if (placed.isEmpty()) return alarms.cancel(refreshIntent(app))
        val day = day()
        placed.forEach { (kind, ids) -> ids.forEach { manager.updateAppWidget(it, views(app, manager, kind, it, day)) } }
        val at = (day?.until ?: LocalDate.now().plusDays(1).atStartOfDay()).atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()
        if (Reminders.canScheduleExact(app)) alarms.setExact(AlarmManager.RTC, at, refreshIntent(app))
        else alarms.setWindow(AlarmManager.RTC, at, 60_000, refreshIntent(app))
    }

    private fun views(app: Context, manager: AppWidgetManager, kind: WidgetKind, id: Int, day: WidgetDay?): RemoteViews {
        val density = app.resources.displayMetrics.density
        val options = manager.getAppWidgetOptions(id)
        // Held upright a widget has its least width and its greatest height.
        val across = (options.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH).takeIf { it > 0 } ?: kind.across) * density
        val tall = (options.getInt(AppWidgetManager.OPTION_APPWIDGET_MAX_HEIGHT).takeIf { it > 0 } ?: kind.tall) * density
        val k = min(1f, sqrt(MOST / (across * tall)))
        val corner = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) app.resources.getDimension(android.R.dimen.system_app_widget_background_radius) else 24 * density
        val views = RemoteViews(app.packageName, R.layout.widget_picture)
        fun paint(night: Boolean) = picture(app, kind, day, (across * k).toInt(), (tall * k).toInt(), night, corner * k)

        val light = Settings.themeMode == ThemeMode.Light
        val shown: Pair<Bitmap, RunningTime?>
        if (Settings.themeMode == ThemeMode.System && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            // The home screen turns from one to the other with the phone.
            shown = paint(false)
            views.setIcon(R.id.widget_picture, "setImageIcon", Icon.createWithBitmap(shown.first), Icon.createWithBitmap(paint(true).first))
        } else {
            val phone = app.resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK == Configuration.UI_MODE_NIGHT_YES
            shown = paint(if (Settings.themeMode == ThemeMode.System) phone else !light)
            views.setImageViewBitmap(R.id.widget_picture, shown.first)
        }
        views.setContentDescription(R.id.widget_picture, spoken(app, kind, day))

        val time = shown.second
        val runs = mapOf(Paint.Align.LEFT to R.id.widget_time_left, Paint.Align.CENTER to R.id.widget_time_center, Paint.Align.RIGHT to R.id.widget_time_right)
        runs.forEach { (align, view) -> views.setViewVisibility(view, if (time?.align == align) View.VISIBLE else View.GONE) }
        if (time != null && day != null) {
            val view = runs.getValue(time.align)
            val x = (time.x / k).toInt()
            val size = time.size / k
            val w = across.toInt()
            val top = (time.baseline / k - size * ASCENT).toInt()
            when (time.align) {
                Paint.Align.LEFT -> views.setViewPadding(view, x, top, 0, 0)
                Paint.Align.RIGHT -> views.setViewPadding(view, 0, top, w - x, 0)
                Paint.Align.CENTER -> if (x * 2 < w) views.setViewPadding(view, 0, top, w - 2 * x, 0) else views.setViewPadding(view, 2 * x - w, top, 0, 0)
            }
            views.setTextViewTextSize(view, TypedValue.COMPLEX_UNIT_PX, size)
            val left = day.next.at.atZone(ZoneId.systemDefault()).toInstant().toEpochMilli() - System.currentTimeMillis()
            views.setChronometer(view, SystemClock.elapsedRealtime() + left, null, true)
            views.setChronometerCountDown(view, true)
        }
        views.setOnClickPendingIntent(android.R.id.background, open(app, kind))
        return views
    }

    /** One widget's picture at [now]'s [day], and where its time runs. */
    fun picture(context: Context, kind: WidgetKind, day: WidgetDay?, width: Int, height: Int, night: Boolean, corner: Float, sample: Boolean = false): Pair<Bitmap, RunningTime?> {
        val paint = WidgetPaint(context, width.coerceAtLeast(40), height.coerceAtLeast(40), night, corner, sample)
        val ayah = if (kind == WidgetKind.Ayah) ayah(context) else null
        val bitmap = when {
            kind == WidgetKind.Ayah -> if (ayah != null) paint.ayah(ayah) else paint.waiting()
            day == null -> paint.waiting()
            kind == WidgetKind.Next -> paint.next(day)
            kind == WidgetKind.Today -> paint.today(day)
            else -> paint.ramadan(day)
        }
        return bitmap to paint.time
    }

    // ---------- The ayah ----------

    private var kept: Pair<String, WidgetAyah>? = null

    /** The ayah of the day, as on Home: in IndoPak, with its meaning in the translation picked for the reader. */
    @Synchronized
    private fun ayah(context: Context): WidgetAyah? {
        val pick = DailyAyah.of(LocalDate.now())
        val edition = Settings.quranView.translationEditionId
        val language = Settings.language
        val key = "${pick.index} $edition ${language.code}"
        kept?.let { (of, ayah) -> if (of == key) return ayah }
        val words = runCatching { runBlocking { IndoPakText.get(context) } }.getOrNull()?.get(pick.surah * 1000 + pick.ayah) ?: return null
        val picked = runBlocking { withTimeoutOrNull(5000) { DailyAyah.text(context, pick, edition) } }
        val meaning = picked ?: DailyAyah.textNow(context, pick, language) ?: return null
        val number = pick.ayah.toString().map { '\u0660' + (it - '0') }.joinToString("")
        val reference = "${words(context).getString(R.string.quran)} ${pick.surah}:${pick.ayah}"
        val ayah = WidgetAyah("${words.text} \u06DD$number${words.signs}", meaning, reference)
        // The app's own translation stands in only until the picked one can be had.
        if (picked != null) kept = key to ayah
        return ayah
    }

    // ---------- Helpers ----------

    private fun words(context: Context) =
        context.createConfigurationContext(Configuration(context.resources.configuration).apply { setLocale(Locale.forLanguageTag(Settings.language.code)) }).resources

    private fun spoken(app: Context, kind: WidgetKind, day: WidgetDay?): String {
        val words = words(app)
        fun time(at: LocalDateTime) = formatTime(at, Settings.timeFormat, Settings.language)
        fun name(slot: WidgetDay.Slot) = "${words.getString(slot.time.label(slot.at.dayOfWeek == java.time.DayOfWeek.FRIDAY))} ${time(slot.at)}"
        if (kind == WidgetKind.Ayah) return ayah(app)?.let { "${words.getString(R.string.widgetAyah)}, ${it.reference}. ${it.meaning}" }.orEmpty()
        if (day == null) return words.getString(R.string.widgetOpenApp)
        return when (kind) {
            WidgetKind.Next -> "${words.getString(R.string.widgetNext)}: ${name(day.next)}"
            WidgetKind.Today -> day.prayers.joinToString(", ") { name(it) }
            else -> when (val its = day.ramadan) {
                is WidgetDay.Ramadan.Coming -> words.getQuantityString(R.plurals.fastDaysToGo, its.days, its.days.toString())
                is WidgetDay.Ramadan.Day -> "${words.getString(R.string.homeSuhurEnd)} ${time(its.suhoor)}, ${words.getString(R.string.iftar)} ${time(its.iftar)}"
            }
        }
    }

    private fun open(context: Context, kind: WidgetKind) = PendingIntent.getActivity(
        context, RC_OPEN + kind.ordinal,
        Intent(context, AppActivity::class.java).putExtra(DailyAyah.OPEN_EXTRA, kind.open).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP),
        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
    )

    private fun refreshIntent(context: Context) = PendingIntent.getBroadcast(
        context, RC_REFRESH, Intent(context, WidgetRefresh::class.java), PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
    )

    /** How far the running time's top is over its baseline, for a size of 1 (Roboto's, without its padding). */
    private const val ASCENT = .928f
}

/** One of the widgets; a new one, and one made larger or smaller, is drawn with the rest. */
abstract class RafeeqWidget : AppWidgetProvider() {
    override fun onUpdate(context: Context, manager: AppWidgetManager, ids: IntArray) = refresh(context)
    override fun onAppWidgetOptionsChanged(context: Context, manager: AppWidgetManager, id: Int, options: Bundle) = refresh(context)
    override fun onDisabled(context: Context) = refresh(context)

    private fun refresh(context: Context) {
        Settings.load(context)
        val pending = goAsync()
        Widgets.refresh(context) { pending?.finish() }
    }
}

class NextPrayerWidget : RafeeqWidget()
class TodayPrayersWidget : RafeeqWidget()
class RamadanWidget : RafeeqWidget()
class AyahWidget : RafeeqWidget()

/** The widgets' alarm. */
class WidgetRefresh : android.content.BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        Settings.load(context)
        val pending = goAsync()
        Widgets.refresh(context) { pending.finish() }
    }
}
