package com.satechdev.rafeeqapp.screens

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.animateScrollBy
import androidx.compose.foundation.interaction.DragInteraction
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.onLongClick
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.satechdev.rafeeqapp.LocalNavigator
import com.satechdev.rafeeqapp.R
import com.satechdev.rafeeqapp.Route
import com.satechdev.rafeeqapp.data.LastRead
import com.satechdev.rafeeqapp.data.ReadingPlace
import com.satechdev.rafeeqapp.data.Settings
import com.satechdev.rafeeqapp.data.audio.PlaybackScope
import com.satechdev.rafeeqapp.data.audio.QuranAudio
import com.satechdev.rafeeqapp.data.quran.Ayah
import com.satechdev.rafeeqapp.data.quran.Editions
import com.satechdev.rafeeqapp.data.quran.IndoPakText
import com.satechdev.rafeeqapp.data.quran.JuzNames
import com.satechdev.rafeeqapp.data.quran.QuranStore
import com.satechdev.rafeeqapp.data.quran.QuranText
import com.satechdev.rafeeqapp.data.quran.Surah
import com.satechdev.rafeeqapp.data.quran.SurahNames
import com.satechdev.rafeeqapp.hero
import com.satechdev.rafeeqapp.tr
import com.satechdev.rafeeqapp.ui.AppFonts
import com.satechdev.rafeeqapp.ui.AppIcon
import com.satechdev.rafeeqapp.ui.AppMotion
import com.satechdev.rafeeqapp.ui.BismillahCalligraphy
import com.satechdev.rafeeqapp.ui.FlowStyle
import com.satechdev.rafeeqapp.ui.Glyph
import com.satechdev.rafeeqapp.ui.QuranArabic
import com.satechdev.rafeeqapp.ui.Spinner
import com.satechdev.rafeeqapp.ui.TextFlow
import com.satechdev.rafeeqapp.ui.Txt
import com.satechdev.rafeeqapp.ui.localNumber
import com.satechdev.rafeeqapp.ui.palette
import com.satechdev.rafeeqapp.ui.pressable
import com.satechdev.rafeeqapp.ui.style
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collectLatest

/** A surah or a juz. */
sealed interface Section {
    data class OfSurah(val number: Int) : Section
    data class OfJuz(val number: Int) : Section
}

/**
 * What the open reader shows. The section and ayah pickers change it and go
 * back, as the Flutter pickers return their choice.
 */
object ReaderState {
    var section by mutableStateOf<Section>(Section.OfSurah(1))
    /** A global ayah number to scroll to, consumed by the reader. */
    var jumpTo by mutableStateOf<Int?>(null)
    /** The ayah opened from elsewhere (the ayah of the day, search), lit for a moment once in view. */
    var lit by mutableStateOf<Int?>(null)
}

/** Flutter Prefs.isQuranAutoScrollEnabled; on unless turned off. */
private const val AUTO_SCROLL = "isQuranAutoScrollEnabled"

/** Jameel Noori draws small for its size; this evens an Urdu translation out with the others. */
internal const val URDU_SCALE = 1.45f

internal val rtlLanguages = setOf("ar", "ur", "fa", "he", "ps", "sd", "ug", "dv", "ku", "yi")

private sealed interface ReaderItem {
    /** A surah's opening, and the [first] ayah of it that follows. */
    data class Header(val surah: Surah, val first: Ayah) : ReaderItem
    data class Verse(val ayah: Ayah) : ReaderItem
}

/** The Quran reader: a surah or juz, ayah by ayah, on one page of cream paper from the surah's name to the last ayah; the same on iOS. */
@Composable
fun ReaderScreen(route: Route.QuranReader) {
    val nav = LocalNavigator.current
    val context = LocalContext.current
    val p = palette
    var quran by remember { mutableStateOf(QuranStore.cached.takeIf { IndoPakText.cached != null }) }
    LaunchedEffect(Unit) {
        if (IndoPakText.cached == null) runCatching { IndoPakText.get(context) }
        if (quran == null) quran = QuranStore.get(context)
    }
    // Opening a route sets the section and the ayah to show first.
    remember(route) {
        ReaderState.section = route.juz?.let { Section.OfJuz(it) } ?: Section.OfSurah(route.surah ?: 1)
        ReaderState.jumpTo = null
    }
    val text = quran
    val section = ReaderState.section
    val items = remember(text, section) { text?.let { readerItems(it, section) } ?: emptyList() }
    val list = rememberLazyListState()
    val zoom = rememberReaderZoom(list)

    LaunchedEffect(text, route) {
        val q = text ?: return@LaunchedEffect
        val surah = route.surah
        if (route.ayah != null && surah != null) {
            ReaderState.jumpTo = q.surah(surah).ayahs.firstOrNull { it.numberInSurah == route.ayah }?.number
            ReaderState.lit = ReaderState.jumpTo
        } else if (route.juz != null && route.ayah != null) {
            ReaderState.jumpTo = route.ayah
        }
    }
    LaunchedEffect(items, ReaderState.jumpTo) {
        val target = ReaderState.jumpTo ?: return@LaunchedEffect
        val index = items.indexOfFirst { it is ReaderItem.Verse && it.ayah.number == target }
        if (index >= 0) {
            list.animateScrollToItem(index)
            // Then into the middle of the screen, where the ayah being recited sits.
            val layout = list.layoutInfo
            layout.visibleItemsInfo.firstOrNull { it.index == index }?.let { item ->
                val middle = (layout.viewportStartOffset + layout.viewportEndOffset) / 2f
                list.animateScrollBy(item.offset + item.size / 2f - middle, tween(AppMotion.PAGE, easing = AppMotion.easeOut))
            }
        }
        ReaderState.jumpTo = null
        if (ReaderState.lit == target) {
            delay(900)
            if (ReaderState.lit == target) ReaderState.lit = null
        }
    }
    LaunchedEffect(section) { if (ReaderState.jumpTo == null) list.scrollToItem(0) }
    // Where reading is, kept for the Qur'an tab's Continue once the page has rested there a moment.
    LaunchedEffect(items) {
        snapshotFlow { if (ReaderState.jumpTo == null) list.ayahBeingRead(items) else null }.collectLatest { ayah ->
            delay(400)
            if (ayah != null) LastRead.place = ReadingPlace(ayah.surahNumber, ayah.numberInSurah, (section as? Section.OfJuz)?.number)
        }
    }

    val audio = QuranAudio.now
    // The reader follows the recitation into the next surah or juz...
    var lastPlaying by remember { mutableStateOf(audio.scope to audio.scopeNumber) }
    LaunchedEffect(audio.scope, audio.scopeNumber) {
        val playing = audio.scope to audio.scopeNumber
        if (playing == lastPlaying) return@LaunchedEffect
        lastPlaying = playing
        val number = audio.scopeNumber ?: return@LaunchedEffect
        val next = if (audio.scope == PlaybackScope.Juz) Section.OfJuz(number) else Section.OfSurah(number)
        if (next != ReaderState.section) {
            ReaderState.jumpTo = audio.currentAyah?.number
            ReaderState.section = next
        }
    }
    // ...and keeps the ayah being recited in view (Flutter's isQuranAutoScrollEnabled), until
    // the reader is scrolled away from it: then Follow Along brings it back.
    val reciting = audio.currentAyah?.number
    var following by remember { mutableStateOf(true) }
    val recitedIndex = items.indexOfFirst { it is ReaderItem.Verse && it.ayah.number == reciting }
    // Where the recited ayah is against the screen: -1 above it, 1 below it, 0 on it.
    val placement by remember(recitedIndex) {
        derivedStateOf {
            val visible = list.layoutInfo.visibleItemsInfo
            when {
                recitedIndex < 0 || visible.isEmpty() -> 0
                recitedIndex < visible.first().index -> -1
                recitedIndex > visible.last().index -> 1
                else -> 0
            }
        }
    }
    LaunchedEffect(list) {
        list.interactionSource.interactions.collect {
            when (it) {
                is DragInteraction.Start -> following = false
                // Let go where the recitation is: follow it again; anywhere else: stay.
                is DragInteraction.Stop, is DragInteraction.Cancel -> following = placement == 0
            }
        }
    }
    LaunchedEffect(reciting) { if (reciting == null) following = true }
    LaunchedEffect(reciting, following) {
        if (reciting == null || !following || !Settings.bool(AUTO_SCROLL, true)) return@LaunchedEffect
        val index = items.indexOfFirst { it is ReaderItem.Verse && it.ayah.number == reciting }
        if (index >= 0 && list.layoutInfo.visibleItemsInfo.none { it.index == index && it.offset >= 0 && it.offset + it.size <= list.layoutInfo.viewportEndOffset }) {
            list.animateScrollToItem(index, -(list.layoutInfo.viewportSize.height * .12f).toInt())
        }
    }

    Column(Modifier.fillMaxSize().background(homePage)) {
        ReaderAppBar(text, section, onBack = nav::pop)
        if (text == null) {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { Spinner(p.accent, 36.dp, 3.dp) }
            return@Column
        }
        // Insights counts reading while the reader is on screen and in use.
        androidx.compose.runtime.DisposableEffect(Unit) {
            com.satechdev.rafeeqapp.data.Insights.readerShown(true)
            onDispose { com.satechdev.rafeeqapp.data.Insights.readerShown(false) }
        }
        Box(
            Modifier.fillMaxSize().readerZoom(zoom).pointerInput(Unit) {
                awaitPointerEventScope {
                    while (true) {
                        awaitPointerEvent(androidx.compose.ui.input.pointer.PointerEventPass.Initial)
                        com.satechdev.rafeeqapp.data.Insights.touch()
                    }
                }
            },
            contentAlignment = Alignment.TopCenter,
        ) {
            LazyColumn(
                Modifier.widthIn(max = 760.dp).fillMaxSize(),
                state = list,
                contentPadding = PaddingValues(top = 4.dp, bottom = 12.dp),
            ) {
                itemsIndexed(items, key = { _, item -> if (item is ReaderItem.Header) "h${item.surah.number}" else "a${(item as ReaderItem.Verse).ayah.number}" }) { i, item ->
                    PaperItem(i == 0, i == items.lastIndex, line = item is ReaderItem.Verse) {
                        when (item) {
                            is ReaderItem.Header -> SurahHeader(item.surah, item.first) { following = true; playFrom(context, section, item.first) }
                            is ReaderItem.Verse -> AyahRow(item.ayah, zoom.factor) { following = true; playFrom(context, section, item.ayah) }
                        }
                    }
                }
                item { Spacer(Modifier.navigationBarsPadding().height(if (audio.isVisible) MiniPlayerHeight else 0.dp)) }
            }
            androidx.compose.animation.AnimatedVisibility(
                !following && reciting != null && !audio.isComplete && placement != 0,
                Modifier.align(Alignment.BottomCenter).navigationBarsPadding()
                    .padding(bottom = (if (audio.isVisible) MiniPlayerHeight else 0.dp) + 16.dp),
                enter = fadeIn(tween(AppMotion.FAST)) + scaleIn(tween(AppMotion.FAST), .85f),
                exit = fadeOut(tween(AppMotion.FAST)) + scaleOut(tween(AppMotion.FAST), .85f),
            ) {
                FollowAlongButton(up = placement < 0) { following = true }
            }
        }
    }
    // The player sits under the reader rather than over the last ayah.
    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.BottomCenter) {
        Box(Modifier.background(if (audio.isVisible) homeCardColor else Color.Transparent).navigationBarsPadding()) { MiniPlayerSlot(color = homeCardColor) }
    }
}

/** The ayah in the middle of the screen, where one opened from elsewhere is put; at either end of the list the first or the last. */
private fun LazyListState.ayahBeingRead(items: List<ReaderItem>): Ayah? {
    val verses = { of: List<ReaderItem> -> of.firstNotNullOfOrNull { (it as? ReaderItem.Verse)?.ayah } }
    if (items.isEmpty() || layoutInfo.visibleItemsInfo.isEmpty()) return null
    if (!canScrollBackward) return verses(items)
    if (!canScrollForward) return verses(items.asReversed())
    val middle = (layoutInfo.viewportStartOffset + layoutInfo.viewportEndOffset) / 2
    val at = layoutInfo.visibleItemsInfo.lastOrNull { it.offset <= middle }?.index ?: return null
    return verses(items.drop(at)) ?: verses(items.asReversed())
}

private fun readerItems(quran: QuranText, section: Section): List<ReaderItem> = when (section) {
    is Section.OfSurah -> quran.surah(section.number).let { s -> listOf(ReaderItem.Header(s, s.ayahs.first())) + s.ayahs.map { ReaderItem.Verse(it) } }
    is Section.OfJuz -> buildList {
        var previous: Int? = null
        for (ayah in quran.juz(section.number)) {
            if (ayah.surahNumber != previous) {
                add(ReaderItem.Header(quran.surah(ayah.surahNumber), ayah))
                previous = ayah.surahNumber
            }
            add(ReaderItem.Verse(ayah))
        }
    }
}

/** Back, the title (tap to choose another surah or juz), and the ayah and settings actions. */
@Composable
private fun ReaderAppBar(quran: QuranText?, section: Section, onBack: () -> Unit) {
    val nav = LocalNavigator.current
    val urdu = Settings.language.rtl
    val title = when (section) {
        is Section.OfSurah -> "${localNumber(section.number)}. " + if (urdu) SurahNames.urdu[section.number] else quran?.surah(section.number)?.englishName.orEmpty()
        is Section.OfJuz -> if (urdu) "${tr(R.string.juz)} ${localNumber(section.number)} • ${JuzNames.urdu[section.number - 1]}" else "Juz ${section.number}"
    }
    Row(
        Modifier.fillMaxWidth().background(homePage).statusBarsPadding().padding(horizontal = HomeSide, vertical = 6.dp).heightIn(min = 44.dp),
        Arrangement.spacedBy(8.dp),
        Alignment.CenterVertically,
    ) {
        HomeButton(Glyph.ArrowBack, tr(R.string.back), mirrored = true, onClick = onBack)
        Row(
            Modifier.weight(1f).pressable({ nav.push(Route.QuranSectionPicker(juz = section is Section.OfJuz)) }).padding(horizontal = 6.dp, vertical = 8.dp)
                .then(if (section is Section.OfJuz) Modifier.hero("juz-${section.number}") else Modifier),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Txt(title, homeStyle(18, 22, homeInk, FontWeight.SemiBold), Modifier.weight(1f, fill = false), maxLines = 1)
            Spacer(Modifier.width(5.dp))
            AppIcon(Glyph.CupertinoChevronForward, homeSoft, 13.dp, Modifier.graphicsLayer { rotationZ = 90f })
        }
        HomeButton(Glyph.BookmarkBorder, tr(R.string.khatmOptions)) {
            showKhatmMarks(nav, juz = (section as? Section.OfJuz)?.number, surah = (section as? Section.OfSurah)?.number)
        }
        HomeButton(Glyph.NumberedList, tr(R.string.jumpToAyah)) { nav.push(Route.QuranAyahPicker()) }
        HomeButton(Glyph.Tune, tr(R.string.viewSettings)) { nav.push(Route.QuranSettings) }
    }
}

/**
 * A surah's opening on the page, as in an old Quran: its name in calligraphy inside the braid, with
 * its name, meaning, place, ayahs and juz in words, Play as a medallion on the braid's foot (Pause
 * while it is reciting), and the bismillah where the surah opens with one. A juz can begin inside
 * a surah, so [first] is the first ayah of it shown.
 */
@Composable
private fun SurahHeader(surah: Surah, first: Ayah, onPlay: () -> Unit) {
    val tone = nameTone
    val urdu = Settings.language.rtl
    val makki = surah.revelationType.lowercase().contains("meccan")
    val meaning = if (urdu) SurahNames.urduMeanings[surah.number] else surah.englishNameTranslation
    Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.BottomCenter) {
        CalmText {
            Column(
                Modifier
                    .fillMaxWidth()
                    .drawWithCache {
                        val braid = Braid(size, density, edge = 19f, band = 12f)
                        onDrawBehind { braid.draw(this, tone) }
                    }
                    .padding(start = 38.dp, top = 36.dp, end = 38.dp, bottom = 52.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Box(Modifier.height(74.dp), contentAlignment = Alignment.Center) { SurahCalligraphy(surah.number, 66.dp, tone.ink) }
                Txt("${surahTitle(surah)} · $meaning", nameText(16, 20, tone.text, FontWeight.SemiBold), Modifier.hero("surah-${surah.number}"), maxLines = 1)
                Txt(
                    "${tr(if (makki) R.string.meccan else R.string.medinan)} · ${tr(R.string.ayahsCount, localNumber(surah.ayahs.size))} · ${tr(R.string.juz)} ${localNumber(first.juz)}",
                    nameText(14, 17, tone.text.copy(alpha = .66f)).merge(tabularFigures), maxLines = 1,
                )
            }
        }
        // On the middle of the braid's foot, 19 above the edge.
        SurahPlayMedallion(surah.number, Modifier.offset(y = 6.dp), onPlay)
    }
    // Al-Fatiha counts the bismillah as its first ayah, and At-Tawba has none.
    if (first.numberInSurah == 1 && surah.number != 1 && surah.number != 9) {
        val spoken = tr(R.string.bismillah)
        val change = tr(R.string.bismillahStyle)
        val hand = Settings.quranView.bismillah
        val haptics = LocalHapticFeedback.current
        // Holding it chooses the hand it is written in.
        Box(
            Modifier.fillMaxWidth().pointerInput(Unit) {
                detectTapGestures(onLongPress = {
                    haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                    showBismillahSheet()
                })
            }.semantics {
                contentDescription = spoken
                onLongClick(change) { showBismillahSheet(); true }
            }.padding(start = 16.dp, top = 22.dp, end = 16.dp, bottom = 16.dp),
            contentAlignment = Alignment.Center,
        ) {
            AnimatedContent(hand, transitionSpec = { fadeIn(tween(240)) togetherWith fadeOut(tween(140)) }, contentAlignment = Alignment.Center, label = "bismillah") {
                BismillahCalligraphy(tone.ink, Modifier.fillMaxWidth().height(it.height), it)
            }
        }
    } else {
        Spacer(Modifier.height(20.dp))
    }
}

/** Play on a small medallion in the braid's own colours; Pause while this surah is reciting. */
@Composable
private fun SurahPlayMedallion(surah: Int, modifier: Modifier, onPlay: () -> Unit) {
    val state = QuranAudio.now
    val ours = state.isVisible && !state.isComplete && state.surahNumber == surah
    val playing = ours && state.isPlaying
    val says = tr(if (playing) R.string.pause else R.string.play)
    Box(
        modifier
            .size(50.dp)
            .pressable(if (ours) QuranAudio::togglePlayPause else onPlay, scale = .9f)
            .background(nameTone.band, CircleShape)
            .border(1.2.dp, NameTone.Gold, CircleShape)
            .padding(4.dp)
            .border(.6.dp, NameTone.Gold.copy(alpha = .7f), CircleShape)
            .semantics { contentDescription = says },
        contentAlignment = Alignment.Center,
    ) {
        AnimatedContent(playing, transitionSpec = { fadeIn(tween(150)) togetherWith fadeOut(tween(100)) }, label = "play") {
            AppIcon(if (it) Glyph.Pause else Glyph.Play, NameTone.StarInk, 25.dp)
        }
    }
}

/** Translations per surah, loaded once per edition and kept while the app runs. */
internal object TranslationCache {
    val texts = mutableStateMapOf<String, Map<Int, String>>()
    val failed = mutableStateMapOf<String, Boolean>()
}

/**
 * An ayah on the page: its number on a star and its actions, then the Arabic and the translation.
 * The ayah being recited lies on a band of gold; a tap plays from it, or pauses it while it plays,
 * and holding it opens the view settings. [zoom] is what two fingers are making of the sizes at the moment.
 */
@Composable
private fun AyahRow(ayah: Ayah, zoom: Float, onPlay: () -> Unit) {
    val tone = nameTone
    val dark = palette.dark
    val context = LocalContext.current
    val nav = LocalNavigator.current
    val view = Settings.quranView
    val bookmarked = Settings.isBookmarked(ayah.surahNumber, ayah.numberInSurah)
    val edition = view.translationEditionId
    val key = "${ayah.surahNumber}/$edition"
    if (view.showTranslation) {
        LaunchedEffect(key) {
            if (TranslationCache.texts[key] == null) {
                runCatching { Editions.surah(context, ayah.surahNumber, edition) }
                    .onSuccess { TranslationCache.texts[key] = it }
                    .onFailure { TranslationCache.failed[key] = true }
            }
        }
    }
    val audio = QuranAudio.now
    val current = audio.currentAyah?.number == ayah.number
    val playing = current && audio.isPlaying
    // On the ayah already chosen, play and pause carry on where it was.
    val tap = if (current && !audio.isComplete) QuranAudio::togglePlayPause else onPlay
    // Opened from elsewhere: lit for a moment, half as strongly.
    val lit = !current && ReaderState.lit == ayah.number
    val glow by animateFloatAsState(if (current) 1f else if (lit) .6f else 0f, tween(if (current || lit) 300 else 700, easing = AppMotion.easeOut), label = "glow")
    val band = if (dark) NameTone.Gold.copy(alpha = .13f) else Color(0xFFF8ECCD)
    val quiet = tone.text.copy(alpha = .55f)

    Column(
        Modifier
            .fillMaxWidth()
            .drawBehind { drawRect(band, alpha = glow) }
            .combinedClickable(null, null, role = Role.Button, onLongClickLabel = tr(R.string.viewSettings), onLongClick = { nav.push(Route.QuranSettings) }, onClick = tap)
            .padding(top = 8.dp, bottom = 18.dp),
    ) {
        // The icons' own room reaches past the text's edge, so that they end where it does.
        Row(Modifier.fillMaxWidth().padding(start = 16.dp, end = 6.dp), verticalAlignment = Alignment.CenterVertically) {
            StarNumber(ayah.numberInSurah)
            Spacer(Modifier.weight(1f))
            RowAction(tr(if (playing) R.string.pauseAudio else R.string.playAudio), tap) {
                AnimatedContent(playing, transitionSpec = { fadeIn(tween(160)) togetherWith fadeOut(tween(120)) }, label = "playing") {
                    if (it) PlayingWave(tone.label) else AppIcon(Glyph.CupertinoPlay, if (current) tone.label else quiet, 21.dp)
                }
            }
            BookmarkButton(bookmarked, if (bookmarked) tone.label else quiet) { Settings.toggleBookmark(ayah.surahNumber, ayah.numberInSurah) }
            RowAction(tr(R.string.share), { shareAyah(nav, ayah.surahNumber, ayah.numberInSurah) }) {
                AppIcon(Glyph.CupertinoShare, quiet, 21.dp)
            }
        }
        QuranArabic(ayah, (view.arabicFontSize * zoom).sp, if (dark) Color(0xFFFBF4E2) else Color(0xFF0A2F2C), Modifier.fillMaxWidth().padding(horizontal = 16.dp))
        val value = if (view.showTranslation) TranslationCache.texts[key]?.get(ayah.number) else null
        if (!value.isNullOrEmpty()) {
            Spacer(Modifier.height(6.dp))
            Translation(value, edition.substringBefore('.').lowercase(), view.translationFontSize * zoom, tone.text.copy(alpha = .8f), Modifier.padding(horizontal = 16.dp))
        }
    }
}

/** Languages written without spaces between the words. */
private val unspacedLanguages = setOf("zh", "ja", "th", "my", "km", "lo")

/** An ayah's translation, word by word as the Arabic, so that both are set again as one when their size changes. */
@Composable
internal fun Translation(text: String, language: String, size: Float, color: Color, modifier: Modifier, centered: Boolean = false) {
    val urdu = language == "ur"
    val rtl = language in rtlLanguages
    val sp = (size * if (urdu) URDU_SCALE else 1f).sp
    if (language in unspacedLanguages || '\n' in text) {
        Txt(
            text,
            style(sp, color, family = AppFonts.sans, lineHeight = 1.55f, align = if (centered) TextAlign.Center else if (rtl) TextAlign.Right else TextAlign.Left)
                .copy(textDirection = if (rtl) TextDirection.Rtl else TextDirection.Ltr),
            modifier.fillMaxWidth(),
        )
        return
    }
    val words = remember(text) { text.split(' ').filter { it.isNotEmpty() } }
    val style = remember(language, centered) {
        if (urdu) FlowStyle(AppFonts.urduFace, rtl = true, line = 1.6f, baseline = 1.05f, space = .22f, centered)
        else FlowStyle(AppFonts.sansFace, rtl, line = 1.55f, baseline = 1.1f, space = .25f, centered)
    }
    TextFlow(words, sp, color, style, modifier)
}

/** One of an ayah's actions: an icon in the middle of a finger's room. */
@Composable
private fun RowAction(label: String, onClick: () -> Unit, icon: @Composable () -> Unit) = Box(
    Modifier.size(width = 42.dp, height = 44.dp).pressable(onClick, scale = .85f).semantics { contentDescription = label },
    contentAlignment = Alignment.Center,
) { icon() }

/** Fills with a pop when an ayah is bookmarked (the favourite pop from 99 Names). */
@Composable
private fun BookmarkButton(bookmarked: Boolean, tint: Color, onClick: () -> Unit) {
    val pop = remember { Animatable(1f) }
    var last by remember { mutableStateOf(bookmarked) }
    LaunchedEffect(bookmarked) {
        if (bookmarked && !last) {
            pop.snapTo(.6f)
            pop.animateTo(1f, spring(dampingRatio = .4f, stiffness = 500f))
        }
        last = bookmarked
    }
    RowAction(tr(if (bookmarked) R.string.removeBookmark else R.string.bookmarkAyah), onClick) {
        AppIcon(
            if (bookmarked) Glyph.CupertinoBookmarkFill else Glyph.CupertinoBookmark,
            tint, 21.dp,
            Modifier.graphicsLayer { scaleX = pop.value; scaleY = pop.value },
        )
    }
}

// ---------- Pickers ----------

/** Choose a surah or a juz for the open reader (QuranSectionPickerScreen). */
@Composable
fun QuranSectionPickerScreen(juz: Boolean, audio: Boolean = false) {
    val nav = LocalNavigator.current
    val context = LocalContext.current
    var quran by remember { mutableStateOf(QuranStore.cached) }
    LaunchedEffect(Unit) { if (quran == null) quran = QuranStore.get(context) }
    val playing = QuranAudio.now
    val current = if (!audio) ReaderState.section
    else playing.scopeNumber?.let { if (playing.scope == PlaybackScope.Juz) Section.OfJuz(it) else Section.OfSurah(it) }
    fun choose(section: Section) {
        if (audio) {
            playAudio(context) {
                when (section) {
                    is Section.OfJuz -> QuranAudio.playJuz(context, section.number)
                    is Section.OfSurah -> QuranAudio.playSurah(context, section.number)
                }
            }
        } else {
            ReaderState.section = section
        }
        nav.pop()
    }
    PushedScreen(tr(if (juz) R.string.chooseJuz else R.string.chooseSurah)) {
        if (juz) {
            items(30) { i ->
                ListRow(i == 0, i == 29, NumberInset) {
                    PickerTile(
                        if (Settings.language.rtl) JuzNames.urdu[i] else JuzNames.english[i], selected = current == Section.OfJuz(i + 1),
                        lead = { RowNumber(i + 1) },
                    ) { choose(Section.OfJuz(i + 1)) }
                }
            }
        } else {
            val surahs = quran?.surahs.orEmpty()
            items(surahs.size) { i ->
                val surah = surahs[i]
                ListRow(i == 0, i == surahs.lastIndex, NumberInset) {
                    PickerTile(surahTitle(surah), selected = current == Section.OfSurah(surah.number), lead = { RowNumber(surah.number) }) { choose(Section.OfSurah(surah.number)) }
                }
            }
        }
    }
}

/**
 * Jump to an ayah of the open section (QuranAyahPickerScreen). While the
 * reader is playing it plays on from there; with [audio], from Ayah Focus,
 * it moves the recitation to the ayah.
 */
@Composable
fun QuranAyahPickerScreen(audio: Boolean = false) {
    val nav = LocalNavigator.current
    val context = LocalContext.current
    val quran = QuranStore.cached
    val section = ReaderState.section
    val ayahs = when {
        audio -> QuranAudio.now.ayahs
        quran == null -> emptyList()
        section is Section.OfSurah -> quran.surah(section.number).ayahs
        section is Section.OfJuz -> quran.juz(section.number)
        else -> emptyList()
    }
    val many = ayahs.map { it.surahNumber }.toSet().size > 1
    PushedScreen(tr(R.string.jumpToAyah)) {
        items(ayahs.size) { i ->
            val ayah = ayahs[i]
            val surah = if (many) quran?.surah(ayah.surahNumber)?.let { surahTitle(it) } else null
            ListRow(i == 0, i == ayahs.lastIndex) {
                PickerTile(tr(R.string.ayahNumber, localNumber(ayah.numberInSurah)), subtitle = surah, selected = audio && ayah.number == QuranAudio.now.currentAyah?.number) {
                    when {
                        audio -> QuranAudio.jumpTo(ayah.number)
                        else -> {
                            ReaderState.jumpTo = ayah.number
                            if (QuranAudio.now.isPlaying) playFrom(context, section, ayah)
                        }
                    }
                    nav.pop()
                }
            }
        }
    }
}

/** Back to the ayah being recited, after the reader was scrolled away from it; the arrow points to where it is. */
@Composable
private fun FollowAlongButton(up: Boolean, onClick: () -> Unit) {
    val p = palette
    Row(
        Modifier.pressable(onClick, scale = .94f).shadow(6.dp, CircleShape).clip(CircleShape).background(p.card)
            .border(1.dp, p.accent.copy(alpha = .25f), CircleShape).padding(horizontal = 18.dp, vertical = 11.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        AnimatedContent(up, transitionSpec = { fadeIn(tween(150)) togetherWith fadeOut(tween(100)) }, label = "arrow") {
            AppIcon(if (it) Glyph.ArrowUpward else Glyph.ArrowDownward, p.accent, 18.dp)
        }
        Spacer(Modifier.width(8.dp))
        Txt(tr(R.string.followAlong), style(14.sp, p.accent, FontWeight.SemiBold), maxLines = 1)
    }
}
