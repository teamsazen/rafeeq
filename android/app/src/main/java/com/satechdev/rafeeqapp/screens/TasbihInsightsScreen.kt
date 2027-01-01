package com.satechdev.rafeeqapp.screens

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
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
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.satechdev.rafeeqapp.R
import com.satechdev.rafeeqapp.data.Settings
import com.satechdev.rafeeqapp.data.tasbih.Tasbih
import com.satechdev.rafeeqapp.data.tasbih.TasbihPhrase
import com.satechdev.rafeeqapp.tr
import com.satechdev.rafeeqapp.ui.AppFonts
import com.satechdev.rafeeqapp.ui.Glyph
import com.satechdev.rafeeqapp.ui.Txt
import com.satechdev.rafeeqapp.ui.localNumber
import com.satechdev.rafeeqapp.ui.palette
import com.satechdev.rafeeqapp.ui.pressable
import com.satechdev.rafeeqapp.ui.reducedMotion
import com.satechdev.rafeeqapp.ui.style
import java.time.LocalDate
import java.time.format.TextStyle
import java.util.Locale

/**
 * Everything counted on the beads: for good and today, the last week day by day, then the streak,
 * the best day and the rounds, and each dhikr's own total.
 */
@Composable
fun TasbihInsightsScreen() = PushedScreen(tr(R.string.tasbihInsights)) {
    val log = Tasbih.log
    item(key = "all") {
        Column(Modifier.padding(bottom = HomeGap).homeCard().padding(horizontal = 16.dp, vertical = 20.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Txt(localNumber(log.total), style(52.sp, homeInk, FontWeight.Bold, family = AppFonts.sans, lineHeight = 1.15f).merge(tabularFigures), maxLines = 1, autoSize = true)
            Txt(tr(R.string.tasbihAllTime), homeStyle(16, 17, homeSoft))
            Spacer(Modifier.height(18.dp))
            Week()
        }
    }
    item(key = "tiles") {
        Column(Modifier.padding(bottom = HomeGap), verticalArrangement = Arrangement.spacedBy(HomeGap)) {
            Row(horizontalArrangement = Arrangement.spacedBy(HomeGap)) {
                CountTile(tr(R.string.homeToday), Tasbih.on(0), Glyph.Sunny, Color(0xFFC8952B), Modifier.weight(1f))
                CountTile(tr(R.string.insightsStreak), Tasbih.streak, Glyph.Fire, Color(0xFFB5433C), Modifier.weight(1f))
            }
            Row(horizontalArrangement = Arrangement.spacedBy(HomeGap)) {
                CountTile(tr(R.string.tasbihBestDay), log.best, Glyph.BarChart, Color(0xFF2766A8), Modifier.weight(1f))
                CountTile(tr(R.string.tasbihRounds), log.rounds, Glyph.CheckCircle, Color(0xFF1D7A5A), Modifier.weight(1f))
            }
        }
    }
    whiteList("periods", inset = TextInset) {
        row("7") { ValueRow(tr(R.string.insightsLast7), localNumber(Tasbih.counted(7))) }
        row("30") { ValueRow(tr(R.string.insightsLast30), localNumber(Tasbih.counted(30))) }
    }
    val read = (TasbihPhrase.entries.map { it.id to it.title } + ("free" to R.string.dhikr_free)).map { (id, name) -> name to (log.totals[id] ?: 0) }.filter { it.second > 0 }.sortedByDescending { it.second }
    if (read.isNotEmpty()) {
        listTitle("dhikrTitle") { tr(R.string.tasbihByDhikr) }
        whiteList("dhikr", inset = TextInset) {
            read.forEach { (name, count) ->
                row("$name") {
                    Column(Modifier.padding(bottom = 14.dp)) {
                        ValueRow(tr(name), localNumber(count))
                        Box(Modifier.padding(horizontal = 16.dp)) { HomeProgressBar(count.toFloat() / read[0].second, height = 5.dp) }
                    }
                }
            }
        }
    }
}

/** The last seven days as bars, rising as the page opens. */
@Composable
private fun Week() {
    val still = reducedMotion()
    var up by remember { mutableStateOf(still) }
    LaunchedEffect(Unit) { up = true }
    val risen by animateFloatAsState(if (up) 1f else 0f, spring(.75f, 130f), label = "risen")
    val counts = (6 downTo 0).map { Tasbih.on(it) }
    val most = counts.max().coerceAtLeast(1)
    val locale = Locale.forLanguageTag(Settings.language.code)
    Row(Modifier.fillMaxWidth().height(136.dp), horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.Bottom) {
        counts.forEachIndexed { i, count ->
            val last = i == 6
            Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                if (count > 0) Txt(localNumber(count), style(12.sp, homeInk, FontWeight.SemiBold, family = AppFonts.sans, lineHeight = 1.2f).merge(tabularFigures), maxLines = 1, autoSize = true)
                Box(
                    Modifier.padding(vertical = 6.dp).fillMaxWidth().height(8.dp + 82.dp * (risen.coerceAtLeast(0f) * count / most))
                        .background(palette.accent.copy(alpha = if (count == 0) .14f else if (last) 1f else .45f), RoundedCornerShape(7.dp)),
                )
                Txt(LocalDate.now().minusDays(6L - i).dayOfWeek.getDisplayName(TextStyle.SHORT, locale), homeStyle(12, 12, if (last) homeInk else homeSoft, if (last) FontWeight.SemiBold else FontWeight.Normal), maxLines = 1, autoSize = true)
            }
        }
    }
}

/** The tasbih's totals among the app's insights, and the way to all of its own. */
internal fun LazyListScope.tasbihTotals(onOpen: () -> Unit) {
    listTitle("tasbihTitle") { tr(R.string.tasbih) }
    whiteList("tasbih", inset = TextInset) {
        row("today") { ValueRow(tr(R.string.homeToday), localNumber(Tasbih.on(0))) }
        row("all") { ValueRow(tr(R.string.tasbihAllTime), localNumber(Tasbih.log.total)) }
        row("more") {
            Row(Modifier.fillMaxWidth().pressable(onOpen).heightIn(min = 54.dp).padding(horizontal = 16.dp), verticalAlignment = Alignment.CenterVertically) {
                Txt(tr(R.string.tasbihSeeAll), homeStyle(17, 19, homeInk), Modifier.weight(1f))
                RowChevron()
            }
        }
    }
}
