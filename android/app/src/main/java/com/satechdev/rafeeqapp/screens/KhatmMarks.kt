package com.satechdev.rafeeqapp.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.toggleableState
import androidx.compose.ui.state.ToggleableState
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.satechdev.rafeeqapp.Navigator
import com.satechdev.rafeeqapp.R
import com.satechdev.rafeeqapp.Route
import com.satechdev.rafeeqapp.data.Settings
import com.satechdev.rafeeqapp.data.khatm.Khatm
import com.satechdev.rafeeqapp.data.quran.JuzNames
import com.satechdev.rafeeqapp.data.quran.SurahNames
import com.satechdev.rafeeqapp.tr
import com.satechdev.rafeeqapp.ui.AppIcon
import com.satechdev.rafeeqapp.ui.Glyph
import com.satechdev.rafeeqapp.ui.Sheets
import com.satechdev.rafeeqapp.ui.Txt
import com.satechdev.rafeeqapp.ui.localNumber
import com.satechdev.rafeeqapp.ui.palette
import com.satechdev.rafeeqapp.ui.pressable

private val Danger = Color(0xFFD0453B)

private fun surahName(n: Int) = if (Settings.language.rtl) SurahNames.urdu[n] else Khatm.text?.surah(n)?.englishName.orEmpty()

/** From a reader: what is being read there can be marked in the khatm too, or unmarked. With a [page], all up to it. */
internal fun showKhatmMarks(nav: Navigator, juz: Int? = null, surah: Int? = null, page: Int? = null) = Sheets.show {
    val tap = LocalHapticFeedback.current
    LaunchedEffect(Unit) { Khatm.load() }
    fun done() {
        tap.performHapticFeedback(HapticFeedbackType.Confirm)
        if (Khatm.log.isComplete) { Sheets.close(); nav.push(Route.Khatm) }
    }
    SheetHeading(Glyph.BookmarkBorder, tr(R.string.khatm))
    Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(HomeCorner)).background(homeCardColor)) {
        if (Khatm.pages != null) {
            @Composable
            fun mark(label: String, ayahs: IntRange) {
                val read = Khatm.log.has(ayahs)
                MarkRow(label, read, Modifier.semantics { role = Role.Checkbox; toggleableState = ToggleableState(read) }) { Khatm.set(ayahs, !read); done() }
            }
            if (juz != null) mark(tr(R.string.khatmMarkJuz, localNumber(juz)), Khatm.ayahsOfJuz(juz))
            if (surah != null) mark(tr(R.string.khatmMarkSurah, surahName(surah)), Khatm.ayahsOfSurah(surah))
            if (page != null) MarkRow(tr(R.string.khatmUpToPage, localNumber(page)), Khatm.marker == page + 1) {
                // The page itself has been read: the marker goes to the next.
                Khatm.moveMarker(page)
                Khatm.read(page)
                done()
            }
        }
        Row(Modifier.fillMaxWidth().pressable({ Sheets.close(); nav.push(Route.Khatm) }).heightIn(min = 54.dp).padding(horizontal = 16.dp), verticalAlignment = Alignment.CenterVertically) {
            Txt(tr(R.string.khatmOpen), homeStyle(17, 19, palette.accent, FontWeight.SemiBold), Modifier.weight(1f), maxLines = 1)
            RowChevron()
        }
    }
}

/** A line to tick, with a rule under it. */
@Composable
private fun MarkRow(label: String, read: Boolean, modifier: Modifier = Modifier, number: Int? = null, ruled: Boolean = true, onClick: () -> Unit) {
    val line = homeLine
    val rtl = LocalLayoutDirection.current == LayoutDirection.Rtl
    Row(
        modifier.fillMaxWidth().drawBehind {
            val from = (if (number == null) 16 else 58).dp.toPx()
            if (ruled) drawRect(line, Offset(if (rtl) 0f else from, size.height - 1.dp.toPx()), Size(size.width - from, 1.dp.toPx()))
        }.pressable(onClick).heightIn(min = 54.dp).padding(horizontal = 16.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (number != null) Txt(localNumber(number), homeStyle(15, 15, homeSoft, FontWeight.Medium).merge(tabularFigures), Modifier.width(42.dp), maxLines = 1)
        Txt(label, homeStyle(17, 20, homeInk), Modifier.weight(1f), maxLines = 2)
        Spacer(Modifier.width(8.dp))
        AppIcon(if (read) Glyph.CheckCircle else Glyph.RadioUnchecked, if (read) palette.accent else homeSoft.copy(alpha = .45f), 24.dp)
    }
}

/** Ticks for the juz and surahs read somewhere else, and starting the khatm over. */
@Composable
internal fun ColumnScope.KhatmMarkSheet() {
    val tap = LocalHapticFeedback.current
    var tab by remember { mutableIntStateOf(0) }
    var startingOver by remember { mutableStateOf(false) }
    Txt(tr(R.string.khatmMark), homeStyle(21, 24, homeInk, FontWeight.Bold).copy(textAlign = TextAlign.Center), Modifier.fillMaxWidth())
    if (startingOver) {
        Spacer(Modifier.height(10.dp))
        Txt(tr(R.string.khatmStartOverText), homeStyle(16, 19, homeSoft).copy(textAlign = TextAlign.Center), Modifier.fillMaxWidth().padding(horizontal = 12.dp))
        Spacer(Modifier.height(20.dp))
        Box(Modifier.fillMaxWidth().pressable({ Khatm.startOver(); Sheets.close() }, scale = .97f).height(52.dp).background(Danger, RoundedCornerShape(50)), contentAlignment = Alignment.Center) {
            Txt(tr(R.string.khatmStartOver), homeStyle(17, 19, Color.White, FontWeight.SemiBold), maxLines = 1)
        }
        Spacer(Modifier.height(8.dp))
        Pill(tr(R.string.cancel), filled = false) { startingOver = false }
        return
    }
    Spacer(Modifier.height(6.dp))
    Txt(tr(R.string.khatmMarkNote), homeStyle(14, 16, homeSoft).copy(textAlign = TextAlign.Center), Modifier.fillMaxWidth().padding(horizontal = 12.dp))
    Spacer(Modifier.height(8.dp))
    PillTabs(listOf(tr(R.string.juz), tr(R.string.surah)), tab) { tab = it }
    val rtl = Settings.language.rtl
    val lists = listOf(rememberLazyListState((Khatm.juz - 3).coerceAtLeast(0)), rememberLazyListState())
    LazyColumn(
        Modifier.fillMaxWidth().height((LocalConfiguration.current.screenHeightDp * .5f).dp).clip(RoundedCornerShape(HomeCorner)).background(homeCardColor),
        state = lists[tab],
    ) {
        fun LazyListScope.rows(count: Int, name: (Int) -> String, ayahs: (Int) -> IntRange) = items((1..count).toList(), key = { "$tab-$it" }) { n ->
            val its = ayahs(n)
            val read = Khatm.log.has(its)
            MarkRow(name(n), read, Modifier.semantics { role = Role.Checkbox; toggleableState = ToggleableState(read) }, number = n, ruled = n < count) {
                tap.performHapticFeedback(HapticFeedbackType.SegmentTick)
                Khatm.set(its, !read)
            }
        }
        if (tab == 0) rows(30, { if (rtl) JuzNames.urdu[it - 1] else JuzNames.english[it - 1] }, Khatm::ayahsOfJuz)
        else rows(114, ::surahName, Khatm::ayahsOfSurah)
    }
    Spacer(Modifier.height(12.dp))
    Row(Modifier.fillMaxWidth(), Arrangement.spacedBy(8.dp)) {
        if (Khatm.started) Box(
            Modifier.weight(1f).pressable({ startingOver = true }, scale = .97f).height(52.dp).background(Danger.copy(alpha = .12f), RoundedCornerShape(50)),
            contentAlignment = Alignment.Center,
        ) { Txt(tr(R.string.khatmStartOver), homeStyle(17, 19, Danger, FontWeight.SemiBold), maxLines = 1) }
        Box(Modifier.weight(1f)) { Pill(tr(R.string.done), filled = true, onClick = Sheets::close) }
    }
}

/** The khatms among the app's insights, and the way to the one being read. */
internal fun LazyListScope.khatmTotals(onOpen: () -> Unit) {
    listTitle("khatmTitle") { tr(R.string.khatm) }
    whiteList("khatm", inset = TextInset) {
        row("completed") { ValueRow(tr(R.string.khatmCompleted), localNumber(Khatm.log.finished.size)) }
        row("open") {
            LaunchedEffect(Unit) { Khatm.load() }
            Row(Modifier.fillMaxWidth().pressable(onOpen).heightIn(min = 54.dp).padding(horizontal = 16.dp), verticalAlignment = Alignment.CenterVertically) {
                Txt(tr(R.string.khatmJuzRead, localNumber(Khatm.juzRead)), homeStyle(17, 19, homeInk), Modifier.weight(1f))
                Txt("${(Khatm.log.share * 100).toInt()}%", homeStyle(17, 17, homeSoft).merge(tabularFigures), maxLines = 1)
                Spacer(Modifier.width(6.dp))
                RowChevron()
            }
        }
    }
}
