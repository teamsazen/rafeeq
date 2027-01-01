package com.satechdev.rafeeqapp.screens

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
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
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.satechdev.rafeeqapp.R
import com.satechdev.rafeeqapp.data.Settings
import com.satechdev.rafeeqapp.data.prayertracker.MarkedPrayer
import com.satechdev.rafeeqapp.data.prayertracker.PrayerTracker
import com.satechdev.rafeeqapp.tr
import com.satechdev.rafeeqapp.ui.AppFonts
import com.satechdev.rafeeqapp.ui.AppIcon
import com.satechdev.rafeeqapp.ui.Glyph
import com.satechdev.rafeeqapp.ui.Txt
import com.satechdev.rafeeqapp.ui.localNumber
import com.satechdev.rafeeqapp.ui.palette
import com.satechdev.rafeeqapp.ui.pressable
import com.satechdev.rafeeqapp.ui.style
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.YearMonth
import java.time.format.TextStyle
import java.util.Locale

/**
 * What the marked prayers add up to: a month at a time, day by day; the days in a row with all
 * five; and each prayer over the last thirty days.
 */
@Composable
fun PrayerInsightsScreen() {
    // Months back from this one.
    var back by rememberSaveable { mutableIntStateOf(0) }
    PushedScreen(tr(R.string.prayerInsights)) {
        val log = PrayerTracker.log
        val today = PrayerTracker.today
        item(key = "month") {
            Column(Modifier.padding(bottom = HomeGap).homeCard().padding(16.dp)) {
                val month = YearMonth.from(today).minusMonths(back.toLong())
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Step(tr(R.string.prayerMonthBefore), Glyph.ChevronLeft, log.first?.let { it < month.atDay(1) } ?: false) { back++ }
                    Txt(written(month.atDay(1), "MMMMyyyy"), homeStyle(18, 21, homeInk, FontWeight.SemiBold).copy(textAlign = TextAlign.Center), Modifier.weight(1f), maxLines = 1)
                    Step(tr(R.string.prayerMonthAfter), Glyph.ChevronRight, back > 0) { back-- }
                }
                Spacer(Modifier.height(10.dp))
                AnimatedContent(month, transitionSpec = { fadeIn(tween(220)) togetherWith fadeOut(tween(120)) }, label = "month") { Month(it, today) }
            }
        }
        item(key = "tiles") {
            Column(Modifier.padding(bottom = HomeGap), verticalArrangement = Arrangement.spacedBy(HomeGap)) {
                Row(horizontalArrangement = Arrangement.spacedBy(HomeGap)) {
                    CountTile(tr(R.string.insightsStreak), log.streak(today), Glyph.Fire, Color(0xFFB5433C), Modifier.weight(1f))
                    CountTile(tr(R.string.prayerLongest), log.longest(today), Glyph.BarChart, Color(0xFF2766A8), Modifier.weight(1f))
                }
                Row(horizontalArrangement = Arrangement.spacedBy(HomeGap)) {
                    CountTile(tr(R.string.prayerFullDays), log.full, Glyph.CalendarMonth, Color(0xFF1D7A5A), Modifier.weight(1f))
                    CountTile(tr(R.string.prayerMarked), log.total, Glyph.CheckCircle, Color(0xFF1D7F93), Modifier.weight(1f))
                }
            }
        }
        val first = log.first ?: return@PushedScreen
        // Counted from the first day marked, until there are thirty.
        val days = (today.toEpochDay() - first.toEpochDay() + 1).coerceIn(1, 30).toInt()
        val due = log.due(days, today).coerceAtLeast(1)
        listTitle("last30") { tr(R.string.insightsLast30) }
        whiteList("prayers", inset = TextInset) {
            MarkedPrayer.entries.forEach { prayer ->
                row(prayer.name) {
                    val n = log.count(prayer, days, today)
                    Column(Modifier.padding(bottom = 14.dp).semantics(mergeDescendants = true) {}) {
                        ValueRow(tr(prayer.time.label()), tr(R.string.prayerOfDays, localNumber(n), localNumber(due)))
                        Box(Modifier.padding(horizontal = 16.dp)) { HomeProgressBar(n.toFloat() / due, height = 5.dp) }
                    }
                }
            }
        }
    }
}

@Composable
private fun Step(label: String, icon: Glyph, on: Boolean, go: () -> Unit) {
    val mirror = if (Settings.language.rtl) -1f else 1f
    Box(Modifier.size(44.dp).pressable(if (on) go else null).semantics { contentDescription = label }, contentAlignment = Alignment.Center) {
        AppIcon(icon, if (on) palette.accent else homeSoft.copy(alpha = .3f), 24.dp, Modifier.graphicsLayer { scaleX = mirror })
    }
}

/** The month's days under their weekdays, Sunday first, each ringed as far as its five were prayed. */
@Composable
private fun Month(month: YearMonth, today: LocalDate) {
    val locale = Locale.forLanguageTag(Settings.language.code)
    val blank = month.atDay(1).dayOfWeek.value % 7
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row {
            for (i in 0..6) Txt(DayOfWeek.of((i + 6) % 7 + 1).getDisplayName(if (Settings.language.rtl) TextStyle.SHORT else TextStyle.NARROW, locale), homeStyle(13, 13, homeSoft).copy(textAlign = TextAlign.Center), Modifier.weight(1f), maxLines = 1, autoSize = true)
        }
        for (week in 0 until (blank + month.lengthOfMonth() + 6) / 7) Row {
            for (i in 0..6) Box(Modifier.weight(1f), contentAlignment = Alignment.Center) {
                val n = week * 7 + i - blank + 1
                if (n in 1..month.lengthOfMonth()) Ring(month.atDay(n), today)
            }
        }
    }
}

@Composable
private fun Ring(date: LocalDate, today: LocalDate) {
    val count = PrayerTracker.log.count(date)
    val accent = palette.accent
    val track = homeInk.copy(alpha = if (date > today) .04f else .1f)
    val of = tr(R.string.prayerOfFive, localNumber(count))
    Box(
        Modifier.size(38.dp).clearAndSetSemantics { contentDescription = localNumber(date.dayOfMonth); stateDescription = of }.drawBehind {
            if (count == 5) {
                drawCircle(accent)
            } else {
                val line = Stroke(3.dp.toPx(), cap = StrokeCap.Round)
                val inset = 1.5.dp.toPx()
                drawCircle(track, size.minDimension / 2 - inset, style = line)
                if (count > 0) drawArc(accent, -90f, 72f * count, false, Offset(inset, inset), Size(size.width - inset * 2, size.height - inset * 2), style = line)
            }
        },
        contentAlignment = Alignment.Center,
    ) {
        val ink = if (count == 5) palette.checkForeground else if (date > today) homeSoft.copy(alpha = .5f) else homeInk
        Txt(localNumber(date.dayOfMonth), style(14.sp, ink, if (date == today) FontWeight.Bold else FontWeight.Normal, family = AppFonts.sans, lineHeight = 1.2f).merge(tabularFigures), maxLines = 1)
    }
}

/** The marked prayers among the app's insights, and the way to all there is about them. */
internal fun LazyListScope.prayerTotals(onOpen: () -> Unit) {
    listTitle("prayerTitle") { tr(R.string.prayerTracker) }
    whiteList("prayer", inset = TextInset) {
        row("marked") { ValueRow(tr(R.string.prayerMarked), localNumber(PrayerTracker.log.total)) }
        row("full") { ValueRow(tr(R.string.prayerFullDays), localNumber(PrayerTracker.log.full)) }
        row("more") {
            Row(Modifier.fillMaxWidth().pressable(onOpen).heightIn(min = 54.dp).padding(horizontal = 16.dp), verticalAlignment = Alignment.CenterVertically) {
                Txt(tr(R.string.prayerSeeAll), homeStyle(17, 19, homeInk), Modifier.weight(1f))
                RowChevron()
            }
        }
    }
}
