package com.satechdev.rafeeqapp.screens

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.satechdev.rafeeqapp.LocalNavigator
import com.satechdev.rafeeqapp.R
import com.satechdev.rafeeqapp.data.InsightMetric
import com.satechdev.rafeeqapp.data.Insights
import com.satechdev.rafeeqapp.data.Settings
import com.satechdev.rafeeqapp.tr
import com.satechdev.rafeeqapp.ui.AppIcon
import com.satechdev.rafeeqapp.ui.Glyph
import com.satechdev.rafeeqapp.ui.Txt
import com.satechdev.rafeeqapp.ui.localNumber
import com.satechdev.rafeeqapp.ui.palette
import com.satechdev.rafeeqapp.ui.style
import kotlinx.coroutines.launch
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.math.abs
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.heightIn
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalHapticFeedback
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

private val InsightMetric.title get() = when (this) {
    InsightMetric.App -> R.string.insightsApp
    InsightMetric.Listening -> R.string.insightsListening
    InsightMetric.Reading -> R.string.insightsReading
}

private val InsightMetric.glyph get() = when (this) {
    InsightMetric.App -> Glyph.Smartphone
    InsightMetric.Listening -> Glyph.Headphones
    InsightMetric.Reading -> Glyph.AutoStories
}

/**
 * Insights: time in the app, listening and reading, chosen in the tabs or swiped between as
 * pages; each as a lattice with a star for each of the last five weeks' days, brighter the more
 * time it has, and the time of the star that is tapped, today first; then the last week and
 * month against the ones before, the daily, weekly and monthly averages and the total; then the
 * azans that played, shares, pictures, bookmarks, the day streak and when the person joined.
 * All of it is kept on the device.
 */
@Composable
fun InsightsScreen() {
    val nav = LocalNavigator.current
    val p = palette
    val metrics = InsightMetric.entries
    val pager = rememberPagerState { metrics.size }
    val scope = rememberCoroutineScope()
    Column(Modifier.fillMaxSize().background(homePage)) {
        AppBar(tr(R.string.insights), onBack = nav::pop)
        PillTabs(metrics.map { tr(it.title) }, pager.currentPage) { scope.launch { pager.animateScrollToPage(it) } }
        HorizontalPager(pager, Modifier.fillMaxSize(), beyondViewportPageCount = 1) { page ->
            val metric = metrics[page]
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
                LazyColumn(
                    Modifier.widthIn(max = 760.dp).fillMaxSize(),
                    contentPadding = PaddingValues(start = HomeSide, end = HomeSide, bottom = playerAwareBottom),
                ) {
                    today(metric)
                    compared(metric)
                    averages(metric)
                    activity()
                }
            }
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

@Composable
private fun longDate(millis: Long): String {
    val locale = Locale.forLanguageTag(Settings.language.code)
    val date = Instant.ofEpochMilli(millis).atZone(ZoneId.systemDefault()).toLocalDate()
    return "${localNumber(date.dayOfMonth)} ${date.format(DateTimeFormatter.ofPattern("LLLL", locale))} ${localNumber(date.year)}"
}

private const val DAYS = 35

/** The lattice's stars from no time to the most, on dark green. */
private val starTones = listOf(Color(0xFF0F4540), Color(0xFF7A5E20), Color(0xFFC8952B), Color(0xFFFFDF8E))

/** The last five weeks as a lattice of stars, today's last; a tap on one shows its day. */
private fun LazyListScope.today(metric: InsightMetric) {
    item(key = "today") {
        val today = LocalDate.now()
        val seconds = (0 until DAYS).map { Insights.seconds(metric, today.minusDays((DAYS - 1L - it))) }
        val most = seconds.max().coerceAtLeast(1)
        var chosen by rememberSaveable { mutableIntStateOf(DAYS - 1) }
        val date = today.minusDays(DAYS - 1L - chosen)
        val locale = Locale.forLanguageTag(Settings.language.code)
        val cream = Color(0xFFFFF3D6)
        val name = when (chosen) {
            DAYS - 1 -> tr(R.string.homeToday)
            else -> date.format(DateTimeFormatter.ofPattern("EEEE, d MMMM", locale)).let { if (Settings.language.rtl) it.replace(", ", "، ") else it }
        }
        Column(Modifier.homeCard().background(Color(0xFF0A3330)).padding(vertical = 18.dp)) {
            Row(Modifier.padding(horizontal = 20.dp), verticalAlignment = Alignment.CenterVertically) {
                AppIcon(metric.glyph, cream.copy(alpha = .75f), 18.dp)
                Spacer(Modifier.width(7.dp))
                Txt(name, homeStyle(16, 18, cream.copy(alpha = .8f)), maxLines = 1)
            }
            Txt(duration(seconds[chosen]), homeStyle(38, 36, cream, FontWeight.Bold).merge(tabularFigures), Modifier.padding(horizontal = 20.dp), maxLines = 1)
            if (chosen == DAYS - 1) Row(Modifier.padding(horizontal = 20.dp), verticalAlignment = Alignment.CenterVertically) {
                Change(seconds[chosen], seconds[chosen - 1], onDark = true)
                Spacer(Modifier.width(6.dp))
                Txt(tr(R.string.insightsVsYesterday), homeStyle(14, 16, cream.copy(alpha = .7f)), maxLines = 1)
            } else {
                Txt(tr(R.string.insightsLast5Weeks, duration(seconds.sum())), homeStyle(14, 16, cream.copy(alpha = .7f)), Modifier.padding(horizontal = 20.dp), maxLines = 1)
            }
            Spacer(Modifier.height(16.dp))
            Lattice(seconds.map { if (it < 60) 0 else (it.toFloat() / most * 3).let { v -> if (v > 2) 3 else if (v > .8f) 2 else 1 } }, chosen, tr(R.string.insightsLast35)) { chosen = it }
        }
        ListNote(tr(R.string.insightsLatticeNote))
        ListNote(tr(R.string.insightsSince, longDate(Insights.started)))
    }
}

/** Eight-pointed stars, seven in a row, touching one another as in a carved screen; [levels] are their brightness from 0 to 3. */
@Composable
private fun Lattice(levels: List<Int>, chosen: Int, label: String, onChoose: (Int) -> Unit) {
    val rtl = Settings.language.rtl
    val haptic = LocalHapticFeedback.current
    BoxWithConstraints(Modifier.fillMaxWidth().padding(horizontal = 8.dp).semantics { contentDescription = label }) {
        val cell = maxWidth / 7
        Canvas(
            Modifier.fillMaxWidth().height(cell * (levels.size / 7)).pointerInput(rtl, levels.size) {
                detectTapGestures { at ->
                    val side = size.width / 7f
                    val c = (at.x / side).toInt().coerceIn(0, 6)
                    haptic.performHapticFeedback(HapticFeedbackType.SegmentTick)
                    onChoose(((at.y / side).toInt() * 7 + if (rtl) 6 - c else c).coerceIn(0, levels.lastIndex))
                }
            },
        ) {
            val side = size.width / 7f
            fun star(c: Offset, r: Float) = Path().apply {
                repeat(16) { i ->
                    val q = if (i % 2 == 1) r * .77f else r
                    val a = i * PI.toFloat() / 8 - PI.toFloat() / 2
                    if (i == 0) moveTo(c.x + q * cos(a), c.y + q * sin(a)) else lineTo(c.x + q * cos(a), c.y + q * sin(a))
                }
                close()
            }
            fun at(i: Int) = Offset(((if (rtl) 6 - i % 7 else i % 7) + .5f) * side, (i / 7 + .5f) * side)
            levels.forEachIndexed { i, level ->
                val star = star(at(i), side / 2)
                drawPath(star, starTones[level])
                drawPath(star, starTones[2], style = Stroke(.8.dp.toPx()))
            }
            drawPath(star(at(chosen), side / 2), Color.White, style = Stroke(2.2.dp.toPx()))
        }
    }
}

/** How [now] stands against [before]: up or down by how much, in green or orange, or the same. */
@Composable
private fun Change(now: Int, before: Int, onDark: Boolean = false) {
    val difference = now - before
    val tint = when {
        difference > 0 -> if (onDark || palette.dark) Color(0xFF7ED99A) else Color(0xFF1F8A4C)
        difference < 0 -> if (onDark || palette.dark) Color(0xFFFFB36B) else Color(0xFFC25E00)
        else -> if (onDark) Color(0xFFFFF3D6) else homeSoft
    }
    Row(verticalAlignment = Alignment.CenterVertically) {
        AppIcon(if (difference > 0) Glyph.NorthEast else if (difference < 0) Glyph.SouthEast else Glyph.DragHandle, tint, 14.dp)
        Spacer(Modifier.width(3.dp))
        Txt(if (difference == 0) tr(R.string.insightsSame) else duration(abs(difference)), homeStyle(14, 16, tint, FontWeight.SemiBold))
    }
}

/** A title with its value at the end and, when given, how it stands against the period before. */
@Composable
private fun ValueRow(title: String, value: String, icon: Glyph? = null, change: (@Composable () -> Unit)? = null) {
    Row(Modifier.fillMaxWidth().heightIn(min = 54.dp).padding(horizontal = 16.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
        if (icon != null) {
            AppIcon(icon, palette.accent, 22.dp)
            Spacer(Modifier.width(15.dp))
        }
        Txt(title, homeStyle(17, 19, homeInk), Modifier.weight(1f))
        Spacer(Modifier.width(10.dp))
        Column(horizontalAlignment = Alignment.End) {
            Txt(value, homeStyle(17, 18, homeInk, FontWeight.SemiBold).merge(tabularFigures), maxLines = 1)
            if (change != null) change()
        }
    }
}

/** The last seven and thirty days, each against the same stretch just before it. */
private fun LazyListScope.compared(metric: InsightMetric) {
    listTitle("comparedTitle") { tr(R.string.insightsCompared) }
    whiteList("compared", inset = TextInset) {
        listOf(7 to R.string.insightsLast7, 30 to R.string.insightsLast30).forEach { (days, title) ->
            row("$days") {
                val now = Insights.seconds(metric, days)
                ValueRow(tr(title), duration(now)) { Change(now, Insights.seconds(metric, days, daysAgo = days)) }
            }
        }
    }
    item(key = "comparedNote") { ListNote(tr(R.string.insightsComparedNote)) }
}

/** The daily, weekly and monthly averages since the person joined, and the total. */
private fun LazyListScope.averages(metric: InsightMetric) {
    listTitle("averagesTitle") { tr(R.string.insightsAverages) }
    val total = Insights.total(metric)
    val days = Insights.daysSinceJoined
    whiteList("averages", inset = TextInset) {
        row("day") { ValueRow(tr(R.string.insightsDaily), duration(total / days)) }
        row("week") { ValueRow(tr(R.string.insightsWeekly), duration(total / ((days + 6) / 7).coerceAtLeast(1))) }
        row("month") { ValueRow(tr(R.string.insightsMonthly), duration(total / ((days + 29) / 30).coerceAtLeast(1))) }
        row("total") { ValueRow(tr(R.string.insightsTotal), duration(total)) }
    }
    if (metric != InsightMetric.App) item(key = "averagesNote") { ListNote(tr(R.string.insightsReadingNote)) }
}

/** The counts: the day streak, days active, azans played and bookmarks on their tints, then shares, pictures and when the person joined; and that all of it stays on the device. */
private fun LazyListScope.activity() {
    listTitle("activityTitle") { tr(R.string.insightsActivity) }
    item(key = "tiles") {
        Column(Modifier.padding(bottom = HomeGap), verticalArrangement = Arrangement.spacedBy(HomeGap)) {
            Row(horizontalArrangement = Arrangement.spacedBy(HomeGap)) {
                CountTile(tr(R.string.insightsStreak), Insights.streak, Glyph.Fire, PictureCardArt.Rug, Modifier.weight(1f))
                CountTile(tr(R.string.insightsDaysActive), Insights.daysActive, Glyph.CalendarMonth, PictureCardArt.Place, Modifier.weight(1f))
            }
            Row(horizontalArrangement = Arrangement.spacedBy(HomeGap)) {
                CountTile(tr(R.string.insightsAzans), Insights.azans, Glyph.VolumeUp, PictureCardArt.Mosque, Modifier.weight(1f))
                CountTile(tr(R.string.insightsBookmarks), Settings.bookmarks.size, Glyph.BookmarkBorder, PictureCardArt.Quran, Modifier.weight(1f))
            }
        }
    }
    whiteList("activity") {
        row("shares") { ValueRow(tr(R.string.insightsShares), localNumber(Insights.shares), Glyph.Share) }
        row("pictures") { ValueRow(tr(R.string.insightsPictures), localNumber(Insights.pictures), Glyph.Photo) }
        row("joined") { ValueRow(tr(R.string.insightsJoined), longDate(Insights.joined), Glyph.HowToReg) }
    }
    item(key = "privacy") { ListNote(tr(R.string.insightsPrivacy)) }
}

/** A count on a card that fades into its tint. */
@Composable
private fun CountTile(title: String, count: Int, icon: Glyph, art: PictureCardArt, modifier: Modifier) {
    val dark = palette.dark
    val tint = if (dark) lerp(art.deep, Color.Black, .45f) else art.light
    Column(modifier.homeCard().drawBehind { drawRect(Brush.verticalGradient(.2f to tint.copy(alpha = 0f), 1f to tint)) }.padding(16.dp)) {
        Row(verticalAlignment = Alignment.Top) {
            Txt(localNumber(count), homeStyle(28, 28, homeInk, FontWeight.Bold).merge(tabularFigures), Modifier.weight(1f), maxLines = 1)
            AppIcon(icon, if (dark) lerp(art.deep, Color.White, .45f) else art.deep, 22.dp)
        }
        Spacer(Modifier.height(4.dp))
        Txt(title, homeStyle(15, 17, homeSoft), maxLines = 1, autoSize = true)
    }
}
