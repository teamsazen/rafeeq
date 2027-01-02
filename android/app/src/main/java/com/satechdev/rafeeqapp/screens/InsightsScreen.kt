package com.satechdev.rafeeqapp.screens

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.satechdev.rafeeqapp.LocalNavigator
import com.satechdev.rafeeqapp.R
import com.satechdev.rafeeqapp.Route
import com.satechdev.rafeeqapp.data.InsightMetric
import com.satechdev.rafeeqapp.data.Insights
import com.satechdev.rafeeqapp.data.Settings
import com.satechdev.rafeeqapp.tr
import com.satechdev.rafeeqapp.ui.AppIcon
import com.satechdev.rafeeqapp.ui.AppMotion
import com.satechdev.rafeeqapp.ui.Glyph
import com.satechdev.rafeeqapp.ui.Txt
import com.satechdev.rafeeqapp.ui.localNumber
import com.satechdev.rafeeqapp.ui.palette
import com.satechdev.rafeeqapp.ui.pressable
import com.satechdev.rafeeqapp.ui.reducedMotion
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.math.abs

private val InsightMetric.title get() = when (this) {
    InsightMetric.App -> R.string.insightsApp
    InsightMetric.Listening -> R.string.insightsListening
    InsightMetric.Reading -> R.string.insightsReading
}

private val InsightMetric.glyph get() = when (this) {
    InsightMetric.App -> Glyph.Smartphone
    InsightMetric.Listening -> Glyph.Headphones
    InsightMetric.Reading -> Glyph.MenuBookRounded
}

/** Its ring's colour: deep green, soft green and gold. */
private val InsightMetric.color: Color
    @Composable get() = when (this) {
        InsightMetric.App -> if (palette.dark) Color(0xFF2F9A90) else Color(0xFF0F6460)
        InsightMetric.Listening -> if (palette.dark) Color(0xFF9CC9BB) else Color(0xFF86B3A6)
        InsightMetric.Reading -> if (palette.dark) Color(0xFFE0C486) else Color(0xFFD8BA78)
    }

/** The same, deep enough for an icon on its light tile. */
private val InsightMetric.ink: Color
    @Composable get() = if (palette.dark) color else when (this) {
        InsightMetric.App -> Color(0xFF0F6460)
        InsightMetric.Listening -> Color(0xFF4C8576)
        InsightMetric.Reading -> Color(0xFFA17D2E)
    }

/**
 * Insights: today's time in the app, listening and reading as three half rings, each full at
 * its longest day so far, with the last seven days beside each; a tap on one puts its time in
 * the middle and its last week, month, average and total underneath. Then the counts: the day
 * streak, days active, azans and bookmarks, shares, pictures and when the person joined.
 * All of it is kept on the device.
 */
@Composable
fun InsightsScreen() {
    val nav = LocalNavigator.current
    var metric by rememberSaveable { mutableStateOf(InsightMetric.App) }
    PushedScreen(tr(R.string.insights)) {
        item(key = "rings") {
            Column(Modifier.homeCard()) {
                Rings(metric)
                InsightMetric.entries.forEach { MetricRow(it, it == metric) { metric = it } }
                Spacer(Modifier.height(6.dp))
            }
        }
        listTitle("periodsTitle") { tr(metric.title) }
        periods(metric)
        prayerTotals { nav.push(Route.PrayerInsights) }
        fastTotals { nav.push(Route.FastInsights) }
        khatmTotals { nav.push(Route.Khatm) }
        tasbihTotals { nav.push(Route.TasbihInsights) }
        activity()
        item(key = "notes") {
            ListNote(tr(R.string.insightsRingsNote))
            ListNote(tr(R.string.insightsReadingNote))
            ListNote(tr(R.string.insightsSince, longDate(Insights.started)))
            ListNote(tr(R.string.insightsPrivacy))
        }
    }
}

/** Seconds as "1h 24m" or "12m", in the app's language and digits. */
@Composable
private fun duration(seconds: Int): String {
    val minutes = seconds / 60
    val hours = minutes / 60
    return if (hours > 0) tr(R.string.durationHM, localNumber(hours), localNumber(minutes % 60)) else tr(R.string.durationM, localNumber(minutes))
}

/** How [now] stands against [before]: "26m more", "5m less" or the same. */
@Composable
private fun change(now: Int, before: Int): String {
    val minutes = now / 60 - before / 60
    return if (minutes == 0) tr(R.string.insightsSame) else tr(if (minutes > 0) R.string.insightsMore else R.string.insightsLess, duration(abs(minutes) * 60))
}

@Composable
private fun longDate(millis: Long): String {
    val locale = Locale.forLanguageTag(Settings.language.code)
    val date = Instant.ofEpochMilli(millis).atZone(ZoneId.systemDefault()).toLocalDate()
    return "${localNumber(date.dayOfMonth)} ${date.format(DateTimeFormatter.ofPattern("LLLL", locale))} ${localNumber(date.year)}"
}

/** Today's three half rings, one within another, filling as the page opens; [metric]'s time is in the middle. */
@Composable
private fun Rings(metric: InsightMetric) {
    val rtl = Settings.language.rtl
    val still = reducedMotion()
    val opened = remember { Animatable(if (still) 1f else 0f) }
    LaunchedEffect(Unit) { opened.animateTo(1f, tween(1100, delayMillis = 120, easing = AppMotion.easeOut)) }
    val today = LocalDate.now()
    val rings = InsightMetric.entries.map { it.color to Insights.seconds(it, today).toFloat() / Insights.best(it).coerceAtLeast(1) }
    val now = Insights.seconds(metric, today)
    val before = Insights.seconds(metric, today.minusDays(1))
    Box(Modifier.fillMaxWidth().height(206.dp), contentAlignment = Alignment.BottomCenter) {
        Canvas(Modifier.fillMaxWidth().height(206.dp)) {
            val u = 1.dp.toPx()
            val center = Offset(size.width / 2, 178 * u)
            val line = Stroke(19 * u, cap = StrokeCap.Round)
            rings.forEachIndexed { i, (color, share) ->
                val r = (141 - i * 26) * u
                val corner = center - Offset(r, r)
                // From the side the language reads from.
                val from = if (rtl) 0f else 180f
                val whole = if (rtl) -180f else 180f
                drawArc(color.copy(alpha = .16f), from, whole, false, corner, Size(r * 2, r * 2), style = line)
                if (share > 0) drawArc(color, from, whole * share * opened.value, false, corner, Size(r * 2, r * 2), style = line)
            }
        }
        Column(Modifier.width(150.dp).padding(bottom = 18.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Txt(duration(now), homeStyle(32, 27, homeInk, FontWeight.Bold).merge(tabularFigures), maxLines = 1, autoSize = true)
            Txt(if (before == 0) tr(R.string.homeToday) else change(now, before), homeStyle(14, 16, homeSoft), maxLines = 1, autoSize = true)
        }
    }
}

/** What is measured, its longest day, the last seven days as bars, today's last, and today's time; its tile is filled when it is the one in the middle. */
@Composable
private fun MetricRow(metric: InsightMetric, chosen: Boolean, onClick: () -> Unit) {
    val rtl = Settings.language.rtl
    val color = metric.color
    val today = LocalDate.now()
    val week = (6L downTo 0L).map { Insights.seconds(metric, today.minusDays(it)) }
    val most = week.max().coerceAtLeast(1)
    val still = reducedMotion()
    val tile by animateColorAsState(if (chosen) metric.ink else color.copy(alpha = .15f), tween(if (still) 0 else 200), label = "tile")
    val icon by animateColorAsState(if (!chosen) metric.ink else if (palette.dark) Color(0xFF10201E) else Color.White, tween(if (still) 0 else 200), label = "icon")
    Box(Modifier.padding(start = if (metric == InsightMetric.App) 14.dp else 66.dp, end = 14.dp).fillMaxWidth().height(1.dp).background(homeLine))
    Row(Modifier.fillMaxWidth().pressable(onClick, scale = .98f).semantics { selected = chosen }.heightIn(min = 68.dp).padding(horizontal = 14.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.size(40.dp).background(tile, RoundedCornerShape(14.dp)), contentAlignment = Alignment.Center) { AppIcon(metric.glyph, icon, 21.dp) }
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Txt(tr(metric.title), homeStyle(17, 18, homeInk, FontWeight.SemiBold), maxLines = 1, autoSize = true)
            Txt(tr(R.string.insightsBest, duration(Insights.best(metric))), homeStyle(14, 14, homeSoft), maxLines = 1, autoSize = true)
        }
        Spacer(Modifier.width(8.dp))
        Canvas(Modifier.size(82.dp, 30.dp)) {
            val u = 1.dp.toPx()
            week.forEachIndexed { i, seconds ->
                val tall = (4 + 24f * seconds / most) * u
                val x = i * 12.2f * u
                drawRoundRect(color.copy(alpha = if (i == 6) 1f else .34f), Offset(if (rtl) size.width - x - 8 * u else x, size.height - tall), Size(8 * u, tall), CornerRadius(4 * u))
            }
        }
        Spacer(Modifier.width(8.dp))
        Txt(duration(week.last()), homeStyle(17, 16, homeInk, FontWeight.Bold).merge(tabularFigures).copy(textAlign = TextAlign.End), Modifier.width(66.dp), maxLines = 1, autoSize = true)
    }
}

/** A title with its value at the end, and a softer [note] after it when given. */
@Composable
internal fun ValueRow(title: String, value: String, icon: Glyph? = null, note: String? = null) {
    Row(Modifier.fillMaxWidth().heightIn(min = 54.dp).padding(horizontal = 16.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
        if (icon != null) {
            AppIcon(icon, palette.accent, 22.dp)
            Spacer(Modifier.width(15.dp))
        }
        Txt(title, homeStyle(17, 19, homeInk), Modifier.weight(1f))
        Spacer(Modifier.width(10.dp))
        Txt(value, homeStyle(17, 18, homeInk, FontWeight.SemiBold).merge(tabularFigures), maxLines = 1)
        if (note != null) {
            Spacer(Modifier.width(9.dp))
            Txt(note, homeStyle(14, 15, homeSoft).merge(tabularFigures), maxLines = 1)
        }
    }
}

/** The last seven and thirty days, each against the same stretch just before it when that has any time, the daily average and the total. */
private fun LazyListScope.periods(metric: InsightMetric) = whiteList("periods", inset = TextInset) {
    listOf(7 to R.string.insightsLast7, 30 to R.string.insightsLast30).forEach { (days, title) ->
        row("$days") {
            val now = Insights.seconds(metric, days)
            val before = Insights.seconds(metric, days, daysAgo = days)
            ValueRow(tr(title), duration(now), note = if (before > 0) change(now, before) else null)
        }
    }
    val total = Insights.total(metric)
    row("day") { ValueRow(tr(R.string.insightsDailyAverage), duration(total / Insights.daysCounted)) }
    row("total") { ValueRow(tr(R.string.insightsTotal), duration(total)) }
}

/** The counts: the day streak, days active, azans played and bookmarks, then shares, pictures and when the person joined. */
private fun LazyListScope.activity() {
    listTitle("activityTitle") { tr(R.string.insightsActivity) }
    item(key = "tiles") {
        Column(Modifier.padding(bottom = HomeGap), verticalArrangement = Arrangement.spacedBy(HomeGap)) {
            Row(horizontalArrangement = Arrangement.spacedBy(HomeGap)) {
                CountTile(tr(R.string.insightsStreak), Insights.streak, Glyph.Fire, Color(0xFFB5433C), Modifier.weight(1f))
                CountTile(tr(R.string.insightsDaysActive), Insights.daysActive, Glyph.CalendarMonth, Color(0xFF1D7A5A), Modifier.weight(1f))
            }
            Row(horizontalArrangement = Arrangement.spacedBy(HomeGap)) {
                CountTile(tr(R.string.insightsAzans), Insights.azans, Glyph.VolumeUp, Color(0xFFE0823A), Modifier.weight(1f))
                CountTile(tr(R.string.insightsBookmarks), Settings.bookmarks.size, Glyph.Bookmark, Color(0xFF2766A8), Modifier.weight(1f))
            }
        }
    }
    whiteList("activity") {
        row("shares") { ValueRow(tr(R.string.insightsShares), localNumber(Insights.shares), Glyph.Share) }
        row("pictures") { ValueRow(tr(R.string.insightsPictures), localNumber(Insights.pictures), Glyph.Photo) }
        row("joined") { ValueRow(tr(R.string.insightsJoined), longDate(Insights.joined), Glyph.HowToReg) }
    }
}

/** A count on a plain card, under its large icon. */
@Composable
internal fun CountTile(title: String, count: Int, icon: Glyph, color: Color, modifier: Modifier) {
    Column(modifier.homeCard().padding(horizontal = 16.dp, vertical = 15.dp)) {
        AppIcon(icon, if (palette.dark) lerp(color, Color.White, .35f) else color, 31.dp)
        Spacer(Modifier.height(12.dp))
        Txt(localNumber(count), homeStyle(26, 26, homeInk, FontWeight.Bold).merge(tabularFigures), maxLines = 1)
        Txt(title, homeStyle(15, 17, homeSoft), maxLines = 1, autoSize = true)
    }
}
