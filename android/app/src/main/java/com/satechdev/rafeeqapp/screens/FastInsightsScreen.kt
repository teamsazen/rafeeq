package com.satechdev.rafeeqapp.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.satechdev.rafeeqapp.R
import com.satechdev.rafeeqapp.data.fasting.Fast
import com.satechdev.rafeeqapp.data.fasting.FastMonth
import com.satechdev.rafeeqapp.data.fasting.FastTracker
import com.satechdev.rafeeqapp.tr
import com.satechdev.rafeeqapp.ui.Glyph
import com.satechdev.rafeeqapp.ui.Txt
import com.satechdev.rafeeqapp.ui.localNumber
import com.satechdev.rafeeqapp.ui.palette
import com.satechdev.rafeeqapp.ui.pressable

/**
 * What the marked fasts add up to: all of them, each Ramadan day by day, where they came from,
 * the sunnah ones among them, and those to be made up.
 */
@Composable
fun FastInsightsScreen() = PushedScreen(tr(R.string.fastInsights)) {
    val log = FastTracker.log
    val coming = FastTracker.ramadan
    val sunnah = FastTracker.sunnah
    item(key = "all") {
        Column(Modifier.fillMaxWidth().homeCard().padding(horizontal = 16.dp, vertical = 20.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Txt(localNumber(log.kept), homeStyle(52, 52, homeInk, FontWeight.Bold).merge(tabularFigures), maxLines = 1)
            Txt(tr(R.string.fastAllTime), homeStyle(16, 17, homeSoft), maxLines = 1)
            if (log.kept > 0) Parts()
        }
    }
    listTitle("ramadans-title") { tr(R.string.fastEveryRamadan) }
    whiteList("ramadans", inset = TextInset) {
        // The coming or present one, and every one before it that has anything marked.
        FastTracker.months.filter { it.isRamadan && (it == coming || log.count(Fast.Ramadan, it.first, it.last) + log.count(Fast.Missed, it.first, it.last) > 0) }
            .forEach { month -> row("${month.year}") { Ramadan(month) } }
    }
    listTitle("sunnah-title") { tr(R.string.fastSunnah) }
    whiteList("sunnah") {
        row("weekly") { ValueRow(tr(R.string.fastMondays), localNumber(sunnah.weekly), Glyph.CalendarMonth) }
        row("white") { ValueRow(tr(R.string.fastWhiteDays), localNumber(sunnah.white), Glyph.Nightlight) }
        row("great") { ValueRow(tr(R.string.fastAshura), localNumber(sunnah.great), Glyph.StarBorder) }
    }
    item(key = "gap") { Spacer(Modifier.height(HomeGap)) }
    whiteList("owed") { row("owed") { ValueRow(tr(R.string.fastToMakeUp), localNumber(log.toMakeUp), Glyph.RestartAlt) } }
}

/** A Ramadan, a bar for each of its days. */
@Composable
private fun Ramadan(month: FastMonth) {
    val (kept, of) = FastTracker.kept(month)
    val name = tr(R.string.ramadanOfYear, localNumber(month.year))
    val state = tr(R.string.fastKeptOf, localNumber(kept), localNumber(of))
    Row(
        Modifier.fillMaxWidth().heightIn(min = 54.dp).padding(horizontal = 16.dp).clearAndSetSemantics { contentDescription = name; stateDescription = state },
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Txt(localNumber(month.year), homeStyle(15, 15, homeSoft).merge(tabularFigures), maxLines = 1)
        Row(Modifier.weight(1f), horizontalArrangement = Arrangement.spacedBy(2.dp)) {
            for (n in 1..month.length) {
                val fast = FastTracker.log[month.day(n)]
                Box(
                    Modifier.weight(1f).height(20.dp).background(if (fast == Fast.Ramadan) palette.accent else homeInk.copy(alpha = if (fast == Fast.Missed) 0f else .09f), CircleShape)
                        .then(if (fast == Fast.Missed) Modifier.border(1.2.dp, Color(0xFFC8952B), CircleShape) else Modifier),
                )
            }
        }
        Txt(localNumber(kept), homeStyle(16, 16, homeInk, FontWeight.SemiBold).merge(tabularFigures).copy(textAlign = TextAlign.End), Modifier.widthIn(min = 24.dp), maxLines = 1)
    }
}

/** Where they came from: Ramadan, one's own, and made up. */
@Composable
private fun Parts() {
    val log = FastTracker.log
    val parts = listOf(Triple(R.string.fastOfRamadan, log.count(Fast.Ramadan), 1f), Triple(R.string.fastOwn, log.count(Fast.Voluntary), .55f), Triple(R.string.fastMadeUp, log.count(Fast.MadeUp), .28f))
    Spacer(Modifier.height(18.dp))
    Row(Modifier.fillMaxWidth().height(10.dp).clip(CircleShape), horizontalArrangement = Arrangement.spacedBy(2.dp)) {
        parts.filter { it.second > 0 }.forEach { (_, n, strong) -> Box(Modifier.weight(maxOf(n.toFloat(), log.kept * .012f)).height(10.dp).background(palette.accent.copy(alpha = strong))) }
    }
    Spacer(Modifier.height(10.dp))
    Row(Modifier.fillMaxWidth()) {
        parts.forEach { (name, n, strong) ->
            Row(Modifier.weight(1f).semantics(mergeDescendants = true) {}, verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.Center) {
                Box(Modifier.size(8.dp).background(palette.accent.copy(alpha = strong), CircleShape))
                Spacer(Modifier.width(6.dp))
                Txt(tr(name), homeStyle(14, 15, homeSoft), Modifier.weight(1f, fill = false), maxLines = 1, autoSize = true)
                Spacer(Modifier.width(6.dp))
                Txt(localNumber(n), homeStyle(15, 15, homeInk, FontWeight.SemiBold).merge(tabularFigures), maxLines = 1)
            }
        }
    }
}

/** The marked fasts among the app's insights, and the way to all there is about them. */
internal fun LazyListScope.fastTotals(onOpen: () -> Unit) {
    listTitle("fastTitle") { tr(R.string.fastTracker) }
    whiteList("fast", inset = TextInset) {
        row("all") { ValueRow(tr(R.string.fastAllTime), localNumber(FastTracker.log.kept)) }
        row("owed") { ValueRow(tr(R.string.fastToMakeUp), localNumber(FastTracker.log.toMakeUp)) }
        row("more") {
            Row(Modifier.fillMaxWidth().pressable(onOpen).heightIn(min = 54.dp).padding(horizontal = 16.dp), verticalAlignment = Alignment.CenterVertically) {
                Txt(tr(R.string.fastSeeAll), homeStyle(17, 19, homeInk), Modifier.weight(1f))
                RowChevron()
            }
        }
    }
}
