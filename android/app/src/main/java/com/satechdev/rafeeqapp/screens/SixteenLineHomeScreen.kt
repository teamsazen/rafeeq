package com.satechdev.rafeeqapp.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.input.clearText
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.satechdev.rafeeqapp.LocalNavigator
import com.satechdev.rafeeqapp.R
import com.satechdev.rafeeqapp.Route
import com.satechdev.rafeeqapp.data.Settings
import com.satechdev.rafeeqapp.data.quran.JuzNames
import com.satechdev.rafeeqapp.data.quran.JuzQuarter
import com.satechdev.rafeeqapp.data.quran.QuranStore
import com.satechdev.rafeeqapp.data.quran.QuranText
import com.satechdev.rafeeqapp.data.quran.SixteenLinePosition
import com.satechdev.rafeeqapp.data.quran.SixteenLineQuran
import com.satechdev.rafeeqapp.data.quran.SixteenLineStore
import com.satechdev.rafeeqapp.data.quran.SurahNames
import com.satechdev.rafeeqapp.tr
import com.satechdev.rafeeqapp.ui.AppFonts
import com.satechdev.rafeeqapp.ui.Glyph
import com.satechdev.rafeeqapp.ui.Sheets
import com.satechdev.rafeeqapp.ui.Spinner
import com.satechdev.rafeeqapp.ui.Txt
import com.satechdev.rafeeqapp.ui.localNumber
import com.satechdev.rafeeqapp.ui.palette
import com.satechdev.rafeeqapp.ui.pressable
import com.satechdev.rafeeqapp.ui.style
import kotlinx.coroutines.launch

/**
 * The 16 line Quran's own first page, as the Qur'an tab: where it was left, its thirty juz a tap
 * away, and on one page of cream paper the surahs or the juz with the page each begins on. Search
 * finds them by name or number, or a page by its number. Opened from the reader ([from] its page)
 * it is the index: a place picked there goes back to the reader. The same on iOS.
 */
@Composable
fun SixteenLineHomeScreen(from: Int? = null) {
    val nav = LocalNavigator.current
    val context = LocalContext.current
    val p = palette
    var quran by remember { mutableStateOf(SixteenLineStore.cached) }
    var text by remember { mutableStateOf(QuranStore.cached) }
    var failed by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) {
        runCatching {
            if (text == null) text = QuranStore.get(context)
            if (quran == null) quran = SixteenLineStore.get(context)
        }.onFailure { failed = true }
    }
    fun open(place: SixteenLinePosition) {
        SixteenLineJump.to = place
        if (from != null) { nav.pop(); return }
        // The reader opens on the page kept, so it is there from its first frame.
        Settings.setInt(SIXTEEN_LINE_LAST_PAGE, place.page)
        nav.push(Route.SixteenLine)
    }

    var searching by rememberSaveable { mutableStateOf(false) }
    val search = rememberTextFieldState()
    fun closeSearch() { searching = false; search.clearText() }
    BackHandler(searching) { closeSearch() }
    var tab by rememberSaveable { mutableIntStateOf(0) }
    val list = rememberLazyListState()
    val scope = rememberCoroutineScope()
    val tabsItem = if (from == null) 2 else 1
    fun pick(to: Int) {
        if (to == tab) return
        tab = to
        // Another list starts from its top, under the tabs.
        if (list.firstVisibleItemIndex >= tabsItem) scope.launch { list.scrollToItem(tabsItem) }
    }

    Column(Modifier.fillMaxSize().background(homePage).statusBarsPadding(), horizontalAlignment = Alignment.CenterHorizontally) {
        TabHeader(tr(if (from == null) R.string.sixteenLineQuran else R.string.sixteenLineGoTo), tr(R.string.sixteenLineSearchHint), searching, search, onBack = nav::pop) {
            if (searching) closeSearch() else searching = true
        }
        val q = quran
        val t = text
        if (q == null || t == null) {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                if (failed) Txt(tr(R.string.errorLoadingQuranData), style(14.sp, p.title)) else Spinner(p.accent, 36.dp, 3.dp)
            }
            return@Column
        }
        val page = (from ?: Settings.int(SIXTEEN_LINE_LAST_PAGE) ?: 1).coerceIn(1, q.pageCount)
        val places = Places(q, t, page, ::open)
        val query = IndexQuery(search.text.toString(), q.pageCount)
        if (searching && !query.isEmpty) {
            Results(places, query)
            return@Column
        }
        LazyColumn(
            Modifier.widthIn(max = 760.dp).fillMaxSize().swipeTabs { pick((tab + it).coerceIn(0, 1)) },
            list,
            contentPadding = PaddingValues(bottom = playerAwareBottom),
        ) {
            if (from == null) item(key = "continue") { SixteenLineContinueCard(q, t, Modifier.padding(horizontal = HomeSide)) }
            item(key = "juz-strip") {
                Column {
                    Box(Modifier.padding(horizontal = HomeSide)) { HomeSectionTitle(tr(R.string.sixteenLineGoToJuz), top = if (from == null) 16.dp else 4.dp) }
                    JuzStrip(q.juzForPage(page)) { open(q.juzQuarter(it, JuzQuarter.Start)) }
                }
            }
            stickyHeader(key = "tabs") {
                Box(Modifier.fillMaxWidth().background(homePage).padding(top = 8.dp)) { PillTabs(listOf(tr(R.string.surah), tr(R.string.juz)), tab, ::pick) }
            }
            if (tab == 0) {
                items(114, key = { "s$it" }) { places.Surah(it + 1, it == 0, it == 113) }
            } else {
                items(30, key = { "j$it" }) { places.Juz(it + 1, it == 0, it == 29) }
            }
            item(key = "credit") {
                Txt(tr(R.string.sixteenLineCredit), homeStyle(12, 14, homeSoft).copy(textAlign = TextAlign.Center), Modifier.fillMaxWidth().padding(horizontal = 24.dp, vertical = 14.dp))
            }
        }
    }
}

/** The thirty juz as round numbers in a row; the one of the page being read is filled and in view. */
@Composable
private fun JuzStrip(current: Int, onPick: (Int) -> Unit) {
    val p = palette
    val juz = tr(R.string.juz)
    LazyRow(
        state = rememberLazyListState((current - 4).coerceAtLeast(0)),
        contentPadding = PaddingValues(horizontal = HomeSide),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        items(30) { i ->
            val on = i + 1 == current
            Box(
                Modifier.size(46.dp).pressable({ onPick(i + 1) }, scale = .9f).background(if (on) p.accent else homeCardColor, CircleShape)
                    .semantics { contentDescription = "$juz ${i + 1}" },
                Alignment.Center,
            ) { CalmText { Txt(localNumber(i + 1), style(16.sp, if (on) p.checkForeground else homeInk, FontWeight.SemiBold, family = AppFonts.sans), maxLines = 1) } }
        }
    }
}

/** The rows of the 16 line Quran's lists, with [page] the one being read. */
private class Places(val quran: SixteenLineQuran, val text: QuranText, page: Int, val open: (SixteenLinePosition) -> Unit) {
    private val surahNow = quran.surahForPage(page)
    private val juzNow = quran.juzForPage(page)

    @Composable
    fun Surah(number: Int, first: Boolean, last: Boolean) = PaperItem(first, last) {
        PlaceRow(number, surahTitle(text.surah(number)), quran.surahStartPages[number - 1], number == surahNow, { open(quran.surahStart(number)) }) {
            SurahCalligraphy(number, 36.dp, nameTone.ink)
        }
    }

    @Composable
    fun Juz(number: Int, first: Boolean, last: Boolean) = PaperItem(first, last) {
        val urdu = Settings.language.rtl
        PlaceRow(number, if (urdu) JuzNames.urdu[number - 1] else JuzNames.english[number - 1], quran.juzStartPages[number - 1], number == juzNow, { showQuarters(quran, number, open) }) {
            // In Urdu the name beside the number is already this one.
            if (!urdu) NameInk(JuzNames.arabic[number - 1], 25.dp, nameTone.ink, Modifier.size(100.dp, 40.dp))
        }
    }
}

/** A surah or juz: its number on a star, the name, the page it begins on, and [end], its name in Arabic; the one being read is tinted. */
@Composable
private fun PlaceRow(number: Int, title: String, page: Int, current: Boolean, onClick: () -> Unit, end: @Composable () -> Unit) {
    val tone = nameTone
    Row(
        Modifier.fillMaxWidth().then(if (current) Modifier.background(NameTone.Gold.copy(alpha = .16f)) else Modifier)
            .heightIn(min = 66.dp).pressable(onClick, scale = .98f).padding(start = 12.dp, top = 5.dp, end = 16.dp, bottom = 5.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        StarNumber(number)
        Spacer(Modifier.width(11.dp))
        Column(Modifier.weight(1f)) {
            Txt(title, nameText(18, 21, tone.text, FontWeight.SemiBold), maxLines = 1)
            Txt(tr(R.string.sixteenLinePageNumber, localNumber(page)), nameText(14, 16, tone.text.copy(alpha = .66f)), maxLines = 1)
        }
        Spacer(Modifier.width(8.dp))
        end()
    }
}

/** What was typed, ready to match against names and numbers. */
private class IndexQuery(raw: String, pageCount: Int) {
    val text = raw.trim()
    private val key = searchKey(raw)
    /** Set when only a number was typed. */
    private val number = key.toIntOrNull()
    /** [number], when there is such a page. */
    val page = number?.takeIf { it in 1..pageCount }
    val isEmpty get() = key.isEmpty()

    fun matches(itemNumber: Int, vararg names: String) = if (number != null) itemNumber == number else names.any { searchKey(it).contains(key) }
}

/** What the search found: the page of that number, then the surahs and the juz. */
@Composable
private fun Results(places: Places, query: IndexQuery) {
    val surahs = places.text.surahs.filter { query.matches(it.number, it.englishName, it.englishNameTranslation, it.name, SurahNames.urdu[it.number]) }.map { it.number }
    val juzs = (1..30).filter { query.matches(it, JuzNames.english[it - 1], JuzNames.urdu[it - 1], JuzNames.arabic[it - 1]) }
    if (query.page == null && surahs.isEmpty() && juzs.isEmpty()) {
        Txt(tr(R.string.sixteenLineNoMatch, query.text), style(15.sp, palette.subtitle, align = TextAlign.Center), Modifier.fillMaxWidth().padding(24.dp))
        return
    }
    LazyColumn(Modifier.widthIn(max = 760.dp).fillMaxSize(), contentPadding = PaddingValues(top = 4.dp, bottom = playerAwareBottom)) {
        query.page?.let { page ->
            item(key = "go") {
                WhiteList(Modifier.padding(horizontal = HomeSide)) {
                    row("go") { SettingsCard(Glyph.QuranBookSolid, tr(R.string.sixteenLineGoToPageNumber, localNumber(page))) { places.open(SixteenLinePosition(page)) } }
                }
            }
        }
        if (surahs.isNotEmpty()) {
            item(key = "surah-head") { ResultHeading(tr(R.string.surah), surahs.size) }
            items(surahs.size, key = { "s${surahs[it]}" }) { places.Surah(surahs[it], it == 0, it == surahs.lastIndex) }
        }
        if (juzs.isNotEmpty()) {
            item(key = "juz-head") { ResultHeading(tr(R.string.juz), juzs.size) }
            items(juzs.size, key = { "j${juzs[it]}" }) { places.Juz(juzs[it], it == 0, it == juzs.lastIndex) }
        }
    }
}

/** The juz's start, quarter, half and three quarter marks, each with its page. */
private fun showQuarters(quran: SixteenLineQuran, juz: Int, onPick: (SixteenLinePosition) -> Unit) = Sheets.show {
    val urdu = Settings.language.rtl
    SheetHeading(Glyph.QuranBookSolid, "${tr(R.string.juz)} ${localNumber(juz)} · ${if (urdu) JuzNames.urdu[juz - 1] else JuzNames.english[juz - 1]}")
    WhiteList {
        JuzQuarter.entries.forEach { quarter ->
            row(quarter.name) {
                val title = tr(
                    when (quarter) {
                        JuzQuarter.Start -> R.string.sixteenLineJuzStart
                        JuzQuarter.Rub -> R.string.sixteenLineJuzRub
                        JuzQuarter.Nisf -> R.string.sixteenLineJuzNisf
                        JuzQuarter.Thalatha -> R.string.sixteenLineJuzSalasa
                    },
                )
                val position = quran.juzQuarter(juz, quarter)
                SettingsCard(null, title, value = tr(R.string.sixteenLinePageNumber, localNumber(position.page))) { Sheets.close(); onPick(position) }
            }
        }
    }
}
