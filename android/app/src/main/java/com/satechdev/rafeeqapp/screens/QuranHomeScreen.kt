package com.satechdev.rafeeqapp.screens

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.absoluteOffset
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.TextFieldState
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
import androidx.compose.ui.AbsoluteAlignment
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDirection
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import com.satechdev.rafeeqapp.LocalNavigator
import com.satechdev.rafeeqapp.R
import com.satechdev.rafeeqapp.Route
import com.satechdev.rafeeqapp.data.Settings
import com.satechdev.rafeeqapp.data.audio.PlaybackScope
import com.satechdev.rafeeqapp.data.audio.QuranAudio
import com.satechdev.rafeeqapp.data.quran.Ayah
import com.satechdev.rafeeqapp.data.quran.JuzNames
import com.satechdev.rafeeqapp.data.quran.QuranStore
import com.satechdev.rafeeqapp.data.quran.QuranText
import com.satechdev.rafeeqapp.data.quran.Surah
import com.satechdev.rafeeqapp.data.quran.SurahNames
import com.satechdev.rafeeqapp.data.quran.withoutBismillah
import com.satechdev.rafeeqapp.data.search.Fuzzy
import com.satechdev.rafeeqapp.data.search.SearchText
import com.satechdev.rafeeqapp.hero
import com.satechdev.rafeeqapp.tr
import com.satechdev.rafeeqapp.ui.AppIcon
import com.satechdev.rafeeqapp.ui.AppMotion
import com.satechdev.rafeeqapp.ui.Glyph
import com.satechdev.rafeeqapp.ui.Spinner
import com.satechdev.rafeeqapp.ui.Txt
import com.satechdev.rafeeqapp.ui.localNumber
import com.satechdev.rafeeqapp.ui.palette
import com.satechdev.rafeeqapp.ui.pressable
import com.satechdev.rafeeqapp.ui.quranStyle
import com.satechdev.rafeeqapp.ui.style
import kotlin.math.abs
import kotlinx.coroutines.launch

private val tabular = TextStyle(fontFeatureSettings = "tnum")

/** The page search asked the Qur'an tab to open on (0 surahs, 1 juz, 2 bookmarks); null once it has. */
object QuranTabPage {
    var requested by mutableStateOf<Int?>(null)
}

/**
 * The Qur'an tab: where the 16 line Quran was left, the surahs opened most, and under them, on one
 * page of cream paper, the surahs by juz, the juz or the bookmarks. The three tabs stay at the top
 * as the list goes under them; a sideways swipe changes them too.
 */
@Composable
fun QuranHomeScreen() {
    val p = palette
    val context = LocalContext.current
    var quran by remember { mutableStateOf(QuranStore.cached) }
    var failed by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) {
        if (quran == null) quran = runCatching { QuranStore.get(context) }.onFailure { failed = true }.getOrNull()
    }
    var searching by rememberSaveable { mutableStateOf(false) }
    val search = rememberTextFieldState()
    fun closeSearch() { searching = false; search.clearText() }
    // Back leaves the search first, then the tab.
    BackHandler(searching) { closeSearch() }

    var page by rememberSaveable { mutableIntStateOf(0) }
    val list = rememberLazyListState()
    val scope = rememberCoroutineScope()
    fun pick(to: Int) {
        if (to == page) return
        page = to
        // Another list starts from its top, under the tabs.
        if (list.firstVisibleItemIndex >= TABS_ITEM) scope.launch { list.scrollToItem(TABS_ITEM) }
    }
    // Search can open the tab on surahs, juz or bookmarks.
    LaunchedEffect(QuranTabPage.requested, quran == null) {
        val to = QuranTabPage.requested ?: return@LaunchedEffect
        if (quran == null) return@LaunchedEffect
        QuranTabPage.requested = null
        closeSearch()
        page = to
        list.scrollToItem(TABS_ITEM)
    }

    Column(Modifier.fillMaxSize().background(homePage).statusBarsPadding(), horizontalAlignment = Alignment.CenterHorizontally) {
        QuranTabHeader(searching, search) { if (searching) closeSearch() else searching = true }
        val text = quran
        when {
            text == null && failed -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Txt(tr(R.string.errorLoadingQuranData), style(14.sp, p.title))
            }
            text == null -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { Spinner(p.accent, 36.dp, 3.dp) }
            searching && search.text.isNotBlank() -> QuranTabResults(text, search.text.toString())
            else -> {
                val marks = if (page == 2) bookmarkedAyahs(text) else emptyList()
                val rtl = Settings.language.rtl
                LazyColumn(
                    Modifier.widthIn(max = 760.dp).fillMaxSize().pointerInput(rtl) {
                        var moved = 0f
                        detectHorizontalDragGestures(
                            onDragStart = { moved = 0f },
                            onDragEnd = { if (abs(moved) > 56.dp.toPx()) pick((page + if ((moved < 0) != rtl) 1 else -1).coerceIn(0, 2)) },
                        ) { change, by -> change.consume(); moved += by }
                    },
                    list,
                    contentPadding = PaddingValues(bottom = tabBottom),
                ) {
                    item(key = "continue") { QuranContinueCard(Modifier.padding(horizontal = HomeSide)) }
                    item(key = "quick") {
                        Column {
                            Box(Modifier.padding(horizontal = HomeSide)) { HomeSectionTitle(tr(R.string.quranOpenQuickly), top = 16.dp) }
                            QuickSurahs(text)
                        }
                    }
                    stickyHeader(key = "tabs") {
                        Box(Modifier.fillMaxWidth().background(homePage).padding(top = 6.dp)) {
                            PillTabs(listOf(tr(R.string.surah), tr(R.string.juz), tr(R.string.bookmarks)), page, ::pick)
                        }
                    }
                    when (page) {
                        0 -> items(text.surahs.size, key = { "s$it" }) { i ->
                            val juz = text.surahs[i].ayahs.first().juz
                            val opens = i == 0 || text.surahs[i - 1].ayahs.first().juz != juz
                            PaperItem(i == 0, i == text.surahs.lastIndex, Modifier.animateItem(placementSpec = null), line = !opens) {
                                if (opens) JuzBar(juz)
                                SurahRow(text.surahs[i])
                            }
                        }
                        1 -> items(30, key = { "j$it" }) { i ->
                            PaperItem(i == 0, i == 29, modifier = Modifier.animateItem(placementSpec = null)) { JuzRow(i + 1, text) }
                        }
                        else -> {
                            if (marks.isEmpty()) item(key = "none") { NoBookmarks(Modifier.animateItem(placementSpec = null)) }
                            items(marks.size, key = { "b${marks[it].second.number}" }) { i ->
                                PaperItem(i == 0, i == marks.lastIndex, modifier = Modifier.animateItem()) { BookmarkRow(marks[i].first, marks[i].second) }
                            }
                        }
                    }
                }
            }
        }
    }
}

/** Where the tabs are in the list. */
private const val TABS_ITEM = 2

/** Room under the lists for the bottom bar, and the mini player over it. */
private val tabBottom get() = TabBottomPadding + if (QuranAudio.state.isVisible) MiniPlayerHeight else 0.dp

/** The tab's name and its search button; searching, a field in the name's place and a cross. */
@Composable
private fun QuranTabHeader(searching: Boolean, search: TextFieldState, onToggle: () -> Unit) {
    val p = palette
    Row(
        Modifier.widthIn(max = 760.dp).fillMaxWidth().padding(start = HomeSide + 8.dp, top = 4.dp, end = HomeSide + 8.dp, bottom = 6.dp).heightIn(min = 52.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        AnimatedContent(
            searching, Modifier.weight(1f), contentAlignment = Alignment.CenterStart,
            transitionSpec = { fadeIn(tween(AppMotion.FAST)) togetherWith fadeOut(tween(120)) }, label = "title",
        ) { on ->
            if (!on) {
                Txt(tr(R.string.quran), homeStyle(30, 30, homeInk, FontWeight.Bold), maxLines = 1)
            } else {
                val focus = remember { FocusRequester() }
                val keyboard = LocalSoftwareKeyboardController.current
                LaunchedEffect(Unit) { focus.requestFocus() }
                BasicTextField(
                    search,
                    Modifier.fillMaxWidth().focusRequester(focus),
                    textStyle = style(16.sp, p.title, FontWeight.Medium),
                    lineLimits = TextFieldLineLimits.SingleLine,
                    cursorBrush = SolidColor(p.accent),
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                    onKeyboardAction = { keyboard?.hide() },
                    decorator = { field ->
                        Row(
                            Modifier.fillMaxWidth().height(44.dp).background(homeCardColor, CircleShape).padding(horizontal = 14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            AppIcon(Glyph.Search, p.subtitle, 18.dp)
                            Spacer(Modifier.width(8.dp))
                            Box(Modifier.weight(1f), contentAlignment = Alignment.CenterStart) {
                                if (search.text.isEmpty()) Txt(tr(R.string.quranTabSearchHint), style(15.sp, p.subtitle), maxLines = 1)
                                field()
                            }
                        }
                    },
                )
            }
        }
        Spacer(Modifier.width(8.dp))
        HomeButton(if (searching) Glyph.Close else Glyph.Search, tr(if (searching) R.string.cancel else R.string.search), onClick = onToggle)
    }
}

@Composable
internal fun BackArrow(onBack: () -> Unit) {
    val mirror = if (Settings.language.rtl) -1f else 1f
    Box(Modifier.size(56.dp).pressable(onBack, scale = .9f), contentAlignment = Alignment.Center) {
        AppIcon(Glyph.ArrowBack, palette.title, 24.dp, Modifier.graphicsLayer { scaleX = mirror })
    }
}

/**
 * Start-aligned tabs whose underline slides to the chosen label on a spring
 * (Flutter's scrollable TabBar with a label-sized indicator). Positions are
 * absolute, so the underline follows the label in Urdu too.
 */
@Composable
internal fun Tabs(labels: List<String>, selected: Int, onSelect: (Int) -> Unit) {
    val p = palette
    val density = LocalDensity.current
    var lefts by remember { mutableStateOf(List(labels.size) { 0f }) }
    var widths by remember { mutableStateOf(List(labels.size) { 0f }) }
    val motion = spring<Dp>(dampingRatio = .8f, stiffness = Spring.StiffnessMediumLow)
    val x by animateDpAsState(with(density) { lefts[selected].toDp() }, motion, label = "tab-x")
    val w by animateDpAsState(with(density) { widths[selected].toDp() }, motion, label = "tab-w")
    // Measured against the bar itself, so a screen still sliding in doesn't move
    // the line; whichever of the bar and a label is placed last does the sums.
    val bar = remember { arrayOfNulls<androidx.compose.ui.layout.LayoutCoordinates>(1) }
    val labelsAt = remember(labels.size) { arrayOfNulls<androidx.compose.ui.layout.LayoutCoordinates>(labels.size) }
    fun measure(index: Int) {
        val b = bar[0]?.takeIf { it.isAttached } ?: return
        val c = labelsAt[index]?.takeIf { it.isAttached } ?: return
        val left = b.localPositionOf(c, androidx.compose.ui.geometry.Offset.Zero).x
        if (lefts[index] != left || widths[index] != c.size.width.toFloat()) {
            lefts = lefts.toMutableList().also { it[index] = left }
            widths = widths.toMutableList().also { it[index] = c.size.width.toFloat() }
        }
    }
    Box(Modifier.fillMaxWidth().height(48.dp).onGloballyPositioned { bar[0] = it; labels.indices.forEach(::measure) }) {
        // Scrolls sideways when the labels are wider than the screen (Namaz has four).
        Row(Modifier.fillMaxHeight().horizontalScroll(rememberScrollState()).padding(horizontal = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            labels.forEachIndexed { index, label ->
                val color by animateColorAsState(if (index == selected) p.title else p.subtitle, tween(150), label = "tab-color")
                Box(
                    Modifier.fillMaxHeight().clickable(remember { MutableInteractionSource() }, null) { onSelect(index) }.padding(horizontal = 14.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Txt(
                        label,
                        style(15.sp, color, if (index == selected) FontWeight.SemiBold else FontWeight.Medium),
                        Modifier.onGloballyPositioned { c -> labelsAt[index] = c; measure(index) },
                        maxLines = 1,
                    )
                }
            }
        }
        Box(Modifier.align(AbsoluteAlignment.BottomLeft).absoluteOffset(x = x).width(w).height(2.dp).background(p.accent))
    }
}

// ---------- Rows ----------

/** A row of the cream page the lists are written on: round at its [first] row's top and its [last] one's foot, with a fine gold [line] over the others. */
@Composable
internal fun PaperItem(first: Boolean, last: Boolean, modifier: Modifier = Modifier, line: Boolean = true, content: @Composable ColumnScope.() -> Unit) {
    val top = if (first) 26.dp else 0.dp
    val foot = if (last) 26.dp else 0.dp
    Column(modifier.fillMaxWidth().padding(horizontal = HomeSide).clip(RoundedCornerShape(top, top, foot, foot)).background(nameTone.paper)) {
        if (line && !first) Box(Modifier.padding(horizontal = 14.dp).fillMaxWidth().height(1.dp).background(NameTone.Gold.copy(alpha = .36f)))
        content()
    }
}

/** "Juz 3 · Tilkal Rusull", over the surahs that begin in it. */
@Composable
private fun JuzBar(juz: Int) {
    val ink = if (palette.dark) NameTone.Gold else Color(0xFF7E5511)
    val text = nameText(14, 17, ink, FontWeight.SemiBold)
    Row(
        Modifier.fillMaxWidth().background(if (palette.dark) NameTone.Gold.copy(alpha = .1f) else Color(0xFFF6EBD0)).heightIn(min = 32.dp).padding(horizontal = 16.dp, vertical = 2.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Txt("${tr(R.string.juz)} ${localNumber(juz)}", text, Modifier.weight(1f), maxLines = 1)
        Txt(if (Settings.language.rtl) JuzNames.urdu[juz - 1] else JuzNames.english[juz - 1], text.copy(fontWeight = FontWeight.Medium), maxLines = 1)
    }
}

/** A surah's row: its name and meaning, its name in calligraphy over its ayahs' count, and play. */
@Composable
private fun SurahRow(surah: Surah) {
    val nav = LocalNavigator.current
    val context = LocalContext.current
    val tone = nameTone
    IndexRow(
        number = surah.number,
        heroKey = "surah-${surah.number}",
        title = surahTitle(surah),
        subtitle = if (Settings.language.rtl) SurahNames.urduMeanings[surah.number] else surah.englishNameTranslation,
        onClick = { nav.push(Route.QuranReader(surah = surah.number)) },
        playback = Playback(PlaybackScope.Surah, surah.number) {
            nav.push(Route.QuranReader(surah = surah.number))
            playAudio(context) { QuranAudio.playSurah(context, surah.number) }
        },
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            SurahCalligraphy(surah.number, 36.dp, tone.ink)
            Txt(tr(R.string.ayahsCount, localNumber(surah.ayahs.size)), nameText(12, 15, tone.text.copy(alpha = .62f)).merge(tabularFigures), maxLines = 1)
        }
    }
}

/** A juz's row: its name, the ayah it begins at, its name in Arabic, and play. */
@Composable
private fun JuzRow(juz: Int, quran: QuranText) {
    val nav = LocalNavigator.current
    val context = LocalContext.current
    val urdu = Settings.language.rtl
    val start = remember(juz, quran) { quran.ayahs.first { it.juz == juz } }
    IndexRow(
        number = juz,
        heroKey = "juz-$juz",
        title = if (urdu) JuzNames.urdu[juz - 1] else JuzNames.english[juz - 1],
        subtitle = tr(R.string.quranJuzFrom, surahTitle(quran.surahs[start.surahNumber - 1]), localNumber(start.numberInSurah)),
        onClick = { nav.push(Route.QuranReader(juz = juz)) },
        playback = Playback(PlaybackScope.Juz, juz) {
            nav.push(Route.QuranReader(juz = juz))
            playAudio(context) { QuranAudio.playJuz(context, juz) }
        },
    ) {
        // In Urdu the name beside the number is already this one.
        if (!urdu) NameInk(JuzNames.arabic[juz - 1], 25.dp, nameTone.ink, Modifier.size(84.dp, 40.dp))
    }
}

/** A row's surah or juz, and what its play button starts when it is not the one playing. */
private class Playback(val scope: PlaybackScope, val number: Int, val start: () -> Unit)

/** A surah's or juz's row: its number on a star, the name, a line under it, [end] and the play button. The name flies into the reader. */
@Composable
private fun IndexRow(number: Int, heroKey: String, title: String, subtitle: String, onClick: () -> Unit, playback: Playback, end: @Composable () -> Unit) {
    val tone = nameTone
    Row(
        Modifier.fillMaxWidth().heightIn(min = 70.dp).pressable(onClick, scale = .98f).padding(start = 12.dp, top = 5.dp, bottom = 5.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        StarNumber(number)
        Spacer(Modifier.width(11.dp))
        Column(Modifier.weight(1f)) {
            Txt(title, nameText(18, 21, tone.text, FontWeight.SemiBold), Modifier.hero(heroKey), maxLines = 1)
            Txt(subtitle, nameText(14, 16, tone.text.copy(alpha = .66f)), maxLines = 1)
        }
        Spacer(Modifier.width(8.dp))
        end()
        PlayAction(playback)
    }
}

/** No ayah is kept yet, and how to keep one. */
@Composable
private fun NoBookmarks(modifier: Modifier = Modifier) {
    val p = palette
    Column(modifier.fillMaxWidth().padding(horizontal = 32.dp, vertical = 40.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        AppIcon(Glyph.BookmarkBorder, p.subtitle.copy(alpha = .6f), 44.dp)
        Spacer(Modifier.height(14.dp))
        Txt(tr(R.string.noBookmarksYet), style(17.sp, p.title, FontWeight.SemiBold, align = TextAlign.Center))
        Spacer(Modifier.height(6.dp))
        Txt(tr(R.string.bookmarkAyahsPrompt), style(14.sp, p.subtitle, align = TextAlign.Center))
    }
}

/** The ayahs bookmarked, in mushaf order. */
private fun bookmarkedAyahs(quran: QuranText): List<Pair<Surah, Ayah>> = Settings.bookmarks
    .mapNotNull { b -> quran.surahs.getOrNull(b.surah - 1)?.let { s -> s.ayahs.firstOrNull { it.numberInSurah == b.ayah }?.let { s to it } } }
    .sortedWith(compareBy({ it.first.number }, { it.second.numberInSurah }))

/** A bookmarked ayah: where it is, its first two lines, and its bookmark, which a tap takes off. */
@Composable
private fun BookmarkRow(surah: Surah, ayah: Ayah) {
    val nav = LocalNavigator.current
    val tone = nameTone
    val remove = tr(R.string.removeBookmark)
    val text = remember(ayah) {
        // The font's own space is so narrow that words touch: a little more.
        buildAnnotatedString {
            val words = ayah.withoutBismillah()
            append(words)
            words.forEachIndexed { i, c -> if (c == ' ') addStyle(SpanStyle(letterSpacing = .1.em), i, i + 1) }
        }
    }
    Column(
        Modifier.fillMaxWidth().pressable({ nav.push(Route.QuranReader(surah = surah.number, ayah = ayah.numberInSurah)) }, scale = .98f)
            .padding(start = 16.dp, top = 2.dp, end = 4.dp, bottom = 12.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            BasicText(
                buildAnnotatedString {
                    withStyle(SpanStyle(color = tone.text, fontWeight = FontWeight.SemiBold)) { append(surahTitle(surah)) }
                    append("  ·  " + tr(R.string.ayahNumber, localNumber(ayah.numberInSurah)))
                },
                Modifier.weight(1f),
                style = nameText(15, 18, tone.text.copy(alpha = .66f)),
                maxLines = 1,
            )
            Box(
                Modifier.size(44.dp).pressable({ Settings.toggleBookmark(surah.number, ayah.numberInSurah) }, scale = .85f)
                    .semantics { contentDescription = remove },
                contentAlignment = Alignment.Center,
            ) { AppIcon(Glyph.Bookmark, tone.label, 21.dp) }
        }
        BasicText(
            text,
            Modifier.fillMaxWidth().padding(end = 12.dp),
            quranStyle(23.sp, tone.ink, TextAlign.Right).copy(textDirection = TextDirection.Rtl),
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

/**
 * The card's play button. On the surah or juz playing it pauses and resumes,
 * shows a wave while reciting, and offers the next one once it has ended.
 */
@Composable
private fun PlayAction(playback: Playback) {
    val tone = nameTone
    val context = LocalContext.current
    val state = QuranAudio.state
    val active = state.isVisible && state.scope == playback.scope && state.scopeNumber == playback.number
    val showNext = active && state.isComplete && state.canPlayNextSelection
    val onPress = {
        when {
            !active -> playback.start()
            showNext -> playAudio(context) { QuranAudio.playAdjacent(context, 1) }
            else -> QuranAudio.togglePlayPause()
        }
    }
    val look = when {
        showNext -> 3
        active && (state.isLoading || state.isBuffering) -> 2
        active && state.isPlaying -> 1
        else -> 0
    }
    val says = tr(if (look == 3) R.string.next else if (look == 1) R.string.pause else R.string.play)
    Box(Modifier.size(48.dp).pressable(onPress, scale = .85f).semantics { contentDescription = says }, contentAlignment = Alignment.Center) {
        AnimatedContent(
            look,
            transitionSpec = { (scaleIn(spring(dampingRatio = .55f, stiffness = 500f), .5f) + fadeIn(tween(140))) togetherWith (scaleOut(tween(110), .5f) + fadeOut(tween(110))) },
            label = "play",
        ) {
            when (it) {
                3 -> Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    AppIcon(Glyph.SkipNext, tone.text, 19.dp)
                    Txt(tr(R.string.next), style(10.sp, tone.text, FontWeight.SemiBold), maxLines = 1)
                }
                2 -> Spinner(tone.label, 18.dp, 1.8.dp)
                1 -> PlayingWave(tone.label)
                else -> AppIcon(Glyph.Play, tone.label, 25.dp)
            }
        }
    }
}

// ---------- Search ----------

/**
 * What the Qur'an tab's search found: surahs (by name in English, Urdu or Arabic, in loose
 * spellings, by meaning, number or ayah count), juz (by number or name), bookmarks, and an
 * ayah given as "2:255". As the iOS app's.
 */
private class QuranTabFound(
    var ayah: Pair<Surah, Int>? = null,
    val surahs: MutableList<Surah> = mutableListOf(),
    val juz: MutableList<Int> = mutableListOf(),
    val bookmarks: MutableList<Pair<Surah, Ayah>> = mutableListOf(),
) {
    val isEmpty get() = ayah == null && surahs.isEmpty() && juz.isEmpty() && bookmarks.isEmpty()
}

private val surahWords = setOf("surah", "surat", "sura", "surha", "soorah", "سورت", "سورہ", "سوره", "سورة")
private val juzWords = setOf("juz", "juzz", "para", "parah", "parha", "sipara", "siparah", "پارہ", "پاره", "سپارہ", "جز", "جزء")
private val ayahWords = setOf("ayah", "ayahs", "ayat", "ayaat", "ayats", "aayat", "verse", "verses", "آیات", "آیت", "ايات", "آيات")

private fun quranTabSearch(query: String, quran: QuranText): QuranTabFound {
    val words = SearchText.fold(query).split(" ").filter { it.isNotEmpty() }
    val found = QuranTabFound()
    if (words.isEmpty()) return found
    val surahOnly = words.any { it in surahWords }
    val juzOnly = words.any { it in juzWords }
    val byCount = words.any { it in ayahWords }
    val rest = words.filter { it !in surahWords && it !in juzWords && it !in ayahWords }
    val numbers = rest.mapNotNull { it.toIntOrNull() }
    val marks = bookmarkedAyahs(quran)

    // "2:255", "2 255": that ayah.
    if (numbers.size == 2 && rest.size == 2 && numbers[0] in 1..114) {
        val s = quran.surahs[numbers[0] - 1]
        if (numbers[1] in 1..s.ayahs.size) found.ayah = s to numbers[1]
        found.bookmarks += marks.filter { it.first.number == numbers[0] && it.second.numberInSurah == numbers[1] }
        return found
    }
    // A number: the surah and juz of that number, and surahs with that many ayahs.
    if (numbers.size == 1 && rest.size == 1) {
        val n = numbers[0]
        if (!juzOnly && !byCount && n in 1..114) found.surahs += quran.surahs[n - 1]
        if (!juzOnly) found.surahs += quran.surahs.filter { it.ayahs.size == n && it !in found.surahs }
        if (!surahOnly && !byCount && n in 1..30) found.juz += n
        if (!juzOnly && !byCount) found.bookmarks += marks.filter { it.first.number == n }
        return found
    }
    if (rest.isEmpty()) {
        // Only "surah", "para" or "ayat": all of that kind.
        if (juzOnly) found.juz += 1..30 else found.surahs += quran.surahs
        return found
    }

    fun names(text: String): QuranTabFound {
        val f = QuranTabFound()
        if (!juzOnly) {
            f.surahs += quran.surahs
                .map { s -> s to Fuzzy.score(text, s.englishName, s.englishNameTranslation, SurahNames.urdu[s.number], SurahNames.urduMeanings[s.number], s.name) }
                .filter { it.second >= 64 }
                .sortedByDescending { it.second }
                .map { it.first }
        }
        if (!surahOnly) {
            f.juz += (1..30).filter { j -> Fuzzy.score(text, JuzNames.urdu[j - 1], JuzNames.english.getOrElse(j - 1) { "" }) >= 75 }
        }
        if (!juzOnly) {
            // Bookmarks: by their surah's name, or the words of the ayah itself.
            val ids = f.surahs.map { it.number }.toSet()
            val folded = SearchText.fold(text)
            val arabic = SearchText.hasArabic(text)
            f.bookmarks += marks.filter { m -> m.first.number in ids || (arabic && folded.length >= 2 && SearchText.fold(m.second.text).contains(folded)) }
        }
        return f
    }
    val all = names(rest.joinToString(" "))
    if (!all.isEmpty || rest.size < 2) return all
    // Nothing for the words together: what each word finds on its own ("surat maida", "mulk tilawat").
    for (word in rest) {
        val f = names(word)
        found.surahs += f.surahs.filter { it !in found.surahs }
        found.juz += f.juz.filter { it !in found.juz }
        found.bookmarks += f.bookmarks.filter { b -> found.bookmarks.none { it.second.number == b.second.number } }
    }
    return found
}

/** The Qur'an tab's search results, a page of cream paper for each kind. */
@Composable
private fun QuranTabResults(quran: QuranText, query: String) {
    val nav = LocalNavigator.current
    val found = remember(query, quran, Settings.bookmarks) { quranTabSearch(query, quran) }
    if (found.isEmpty) {
        Box(Modifier.fillMaxSize().padding(top = 48.dp), contentAlignment = Alignment.TopCenter) {
            Txt(tr(R.string.noResultsFound), style(15.sp, palette.subtitle, align = TextAlign.Center))
        }
        return
    }
    LazyColumn(Modifier.widthIn(max = 760.dp).fillMaxSize(), contentPadding = PaddingValues(bottom = tabBottom)) {
        found.ayah?.let { (surah, n) ->
            item(key = "ayah-head") { ResultHeading(tr(R.string.goToAyah)) }
            item(key = "ayah") {
                PaperItem(first = true, last = true) {
                    val tone = nameTone
                    Row(
                        Modifier.fillMaxWidth().pressable({ nav.push(Route.QuranReader(surah = surah.number, ayah = n)) }, scale = .98f).padding(horizontal = 16.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        AppIcon(Glyph.MenuBook, tone.label, 22.dp)
                        Spacer(Modifier.width(12.dp))
                        Column(Modifier.weight(1f)) {
                            Txt(surahTitle(surah) + "  ·  " + tr(R.string.ayahNumber, localNumber(n)), nameText(17, 20, tone.text, FontWeight.SemiBold), maxLines = 1)
                            Txt(localNumber(surah.number) + ":" + localNumber(n), nameText(14, 14, tone.text.copy(alpha = .66f)), maxLines = 1)
                        }
                    }
                }
            }
        }
        if (found.surahs.isNotEmpty()) {
            item(key = "surah-head") { ResultHeading(tr(R.string.surah), found.surahs.size) }
            items(found.surahs.size, key = { "s-${found.surahs[it].number}" }) { PaperItem(it == 0, it == found.surahs.lastIndex) { SurahRow(found.surahs[it]) } }
        }
        if (found.juz.isNotEmpty()) {
            item(key = "juz-head") { ResultHeading(tr(R.string.juz), found.juz.size) }
            items(found.juz.size, key = { "j-${found.juz[it]}" }) { PaperItem(it == 0, it == found.juz.lastIndex) { JuzRow(found.juz[it], quran) } }
        }
        if (found.bookmarks.isNotEmpty()) {
            item(key = "mark-head") { ResultHeading(tr(R.string.bookmarks), found.bookmarks.size) }
            items(found.bookmarks.size, key = { "b-${found.bookmarks[it].second.number}" }) {
                PaperItem(it == 0, it == found.bookmarks.lastIndex) { BookmarkRow(found.bookmarks[it].first, found.bookmarks[it].second) }
            }
        }
    }
}

@Composable
private fun ResultHeading(text: String, count: Int? = null) {
    Row(Modifier.fillMaxWidth().padding(start = HomeSide + 8.dp, end = HomeSide + 8.dp, top = 14.dp, bottom = 8.dp), verticalAlignment = Alignment.CenterVertically) {
        Txt(text, homeStyle(14, 17, homeSoft, FontWeight.SemiBold), maxLines = 1)
        if (count != null) {
            Spacer(Modifier.width(8.dp))
            Txt(localNumber(count), homeStyle(14, 14, palette.accent, FontWeight.SemiBold))
        }
    }
}
