package com.satechdev.rafeeqapp.screens

import android.os.SystemClock
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.util.VelocityTracker
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.paneTitle
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.satechdev.rafeeqapp.LocalNavigator
import com.satechdev.rafeeqapp.Navigator
import com.satechdev.rafeeqapp.R
import com.satechdev.rafeeqapp.Route
import com.satechdev.rafeeqapp.data.Settings
import com.satechdev.rafeeqapp.data.audio.AudioState
import com.satechdev.rafeeqapp.data.audio.PlaybackScope
import com.satechdev.rafeeqapp.data.audio.QuranAudio
import com.satechdev.rafeeqapp.data.audio.SleepTimer
import com.satechdev.rafeeqapp.data.quran.Ayah
import com.satechdev.rafeeqapp.data.quran.Editions
import com.satechdev.rafeeqapp.tr
import com.satechdev.rafeeqapp.ui.AppFonts
import com.satechdev.rafeeqapp.ui.AppIcon
import com.satechdev.rafeeqapp.ui.AppMotion
import com.satechdev.rafeeqapp.ui.Glyph
import com.satechdev.rafeeqapp.ui.QuranArabic
import com.satechdev.rafeeqapp.ui.SheetBlur.sheetBlur
import com.satechdev.rafeeqapp.ui.Sheets
import com.satechdev.rafeeqapp.ui.Spinner
import com.satechdev.rafeeqapp.ui.Txt
import com.satechdev.rafeeqapp.ui.localNumber
import com.satechdev.rafeeqapp.ui.palette
import com.satechdev.rafeeqapp.ui.pressable
import com.satechdev.rafeeqapp.ui.reducedMotion
import com.satechdev.rafeeqapp.ui.style
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.sign

/**
 * The Tilawat screen over the whole app while it is open: it rises from the mini player. A page
 * opened from it (the view settings, the reciters) lies over it, and going back shows it again.
 */
@Composable
fun TilawatHost() {
    val nav = LocalNavigator.current
    val open = nav.listening > 0
    val here = nav.listeningHere
    val still = reducedMotion()
    val rise = remember { Animatable(0f) }
    val seen = remember { Animatable(1f) }
    val pull = remember { Animatable(0f) }
    LaunchedEffect(open) {
        if (open) {
            pull.snapTo(0f)
            if (still) rise.animateTo(1f, tween(200)) else rise.animateTo(1f, spring(dampingRatio = .92f, stiffness = 210f, visibilityThreshold = .0005f))
        } else {
            rise.animateTo(0f, tween(if (still) 200 else 300, easing = AppMotion.drawer))
            seen.snapTo(1f)
        }
    }
    LaunchedEffect(here, open) { if (open) seen.animateTo(if (here) 1f else 0f, tween(AppMotion.FAST)) }
    val gone by remember { derivedStateOf { rise.value <= 0f } }
    val covered by remember { derivedStateOf { seen.value <= 0f } }
    if (!open && gone || open && !here && covered) return
    BackHandler(here) { nav.listen(false) }
    TilawatScreen(
        pull,
        Modifier.sheetBlur().graphicsLayer {
            alpha = seen.value * if (still) rise.value else 1f
            translationY = pull.value + if (still) 0f else (1 - rise.value) * size.height
            val round = if (pull.value > 0f) 36.dp.toPx() else 0f
            shape = RoundedCornerShape(topStart = round, topEnd = round)
            clip = round > 0f
        },
    )
}

/** Which way a finger set off. */
private enum class Way { Side, Down, None }

/**
 * For listening: the ayah being recited, large on a wall the light falls on through a carved
 * screen, with its translation; under it play, as a medallion on the braid, then the reciter,
 * the ayah's repeats and the sleep timer. The ayahs turn like a mushaf's pages (a swipe to the
 * right goes on), a swipe down goes back to where the app was, two fingers set the size, and
 * holding the ayah opens the view settings. The same on iOS.
 */
@Composable
private fun TilawatScreen(pull: Animatable<Float, *>, modifier: Modifier) {
    val nav = LocalNavigator.current
    val context = LocalContext.current
    val haptics = LocalHapticFeedback.current
    val state = QuranAudio.state
    val tone = if (palette.dark) WallTone.Moon else WallTone.Sun
    val still = reducedMotion()
    val scope = rememberCoroutineScope()
    val zoom = rememberReaderZoom()
    val side = remember { Animatable(0f) }
    // The way the finger turned the page: 1 to the next ayah, -1 to the one before, 0 by itself.
    var turn by remember { mutableIntStateOf(0) }
    val scrolled = remember { ScrollPlace() }
    val ayah = state.currentAyah
    val turns by rememberUpdatedState(ayah != null)
    val pane = tr(R.string.tilawat)
    val short = LocalConfiguration.current.screenHeightDp < 700

    fun next() = QuranAudio.nextOrNextSelection(context)
    fun previous() = QuranAudio.previousOrPreviousSelection(context)

    Box(
        modifier.fillMaxSize().semantics { paneTitle = pane }.pointerInput(Unit) {
            awaitEachGesture {
                val first = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
                val speed = VelocityTracker().apply { addPosition(first.uptimeMillis, first.position) }
                var way: Way? = null
                var gone = Offset.Zero
                while (true) {
                    val event = awaitPointerEvent(PointerEventPass.Initial)
                    // Two fingers are the zoom's.
                    if (event.changes.count { it.pressed } > 1) {
                        if (way == Way.Side) scope.launch { side.animateTo(0f, spring()) }
                        if (way == Way.Down) scope.launch { pull.animateTo(0f, spring()) }
                        way = Way.None
                    }
                    val change = event.changes.firstOrNull { it.id == first.id } ?: break
                    speed.addPosition(change.uptimeMillis, change.position)
                    gone = change.position - first.position
                    if (way == null && gone.getDistance() > viewConfiguration.touchSlop) {
                        way = when {
                            abs(gone.x) > abs(gone.y) -> if (turns) Way.Side else Way.None
                            gone.y > 0 && scrolled.atTop -> Way.Down
                            else -> Way.None
                        }
                    }
                    if (way == Way.Side || way == Way.Down) {
                        change.consume()
                        scope.launch { if (way == Way.Side) side.snapTo(gone.x) else pull.snapTo(gone.y.coerceAtLeast(0f)) }
                    }
                    if (!change.pressed) break
                }
                val end = speed.calculateVelocity()
                if (way == Way.Side) {
                    val thrown = gone.x + end.x * .18f
                    if (abs(thrown) > 110.dp.toPx() && sign(thrown) == sign(gone.x)) {
                        haptics.performHapticFeedback(HapticFeedbackType.SegmentTick)
                        // As in a mushaf, the next page comes from the left.
                        turn = if (gone.x > 0) 1 else -1
                        if (gone.x > 0) next() else previous()
                    }
                    scope.launch { side.animateTo(0f, spring(dampingRatio = .9f, stiffness = 380f)) }
                } else if (way == Way.Down) {
                    if (gone.y + end.y * .18f > 220.dp.toPx()) nav.listen(false)
                    else scope.launch { pull.animateTo(0f, spring(dampingRatio = .9f, stiffness = 380f)) }
                }
            }
        },
    ) {
        TilawatWall(tone, moving = state.isPlaying && nav.listeningHere && !still, Modifier.fillMaxSize())
        Column(Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding(), horizontalAlignment = Alignment.CenterHorizontally) {
            Header(state, tone)
            if (ayah == null) {
                Silence(tone, Modifier.weight(1f))
                return@Column
            }
            LaunchedEffect(ayah.number) {
                delay(120)
                turn = 0
            }
            BoxWithConstraints(Modifier.weight(1f).fillMaxWidth().readerZoom(zoom).softEdges()) {
                val room = maxHeight
                AnimatedContent(
                    ayah,
                    Modifier.fillMaxSize().graphicsLayer {
                        translationX = side.value * .7f
                        alpha = 1 - (abs(side.value) / 500.dp.toPx()).coerceAtMost(.5f)
                    },
                    transitionSpec = {
                        val way = turn
                        when {
                            still -> fadeIn(tween(150)) togetherWith fadeOut(tween(150))
                            // By a finger the pages follow it; by itself the next ayah comes softly out of the light.
                            way != 0 -> slideInHorizontally(tween(380, easing = AppMotion.easeOut)) { -it * way } + fadeIn(tween(300)) togetherWith
                                slideOutHorizontally(tween(380, easing = AppMotion.easeOut)) { it * way } + fadeOut(tween(220))
                            else -> fadeIn(tween(460, delayMillis = 60)) + scaleIn(tween(520, easing = AppMotion.easeOut), .97f) togetherWith fadeOut(tween(260))
                        }
                    },
                    contentKey = { it.number },
                    label = "tilawat",
                ) { shown ->
                    val scroll = rememberScrollState()
                    if (shown.number == ayah.number) scrolled.now = { scroll.value }
                    val actions = listOf(
                        CustomAccessibilityAction(tr(R.string.next)) { next(); true },
                        CustomAccessibilityAction(tr(R.string.previous)) { previous(); true },
                    )
                    Column(
                        Modifier.fillMaxSize()
                            .combinedClickable(
                                null, null, role = Role.Button, onLongClickLabel = tr(R.string.viewSettings),
                                onLongClick = {
                                    haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                                    nav.push(Route.QuranSettings)
                                },
                                onClick = QuranAudio::togglePlayPause,
                            )
                            .semantics { customActions = actions }
                            .verticalScroll(scroll),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        Column(Modifier.widthIn(max = 760.dp).heightIn(min = room).padding(horizontal = 24.dp, vertical = 14.dp), verticalArrangement = Arrangement.Center) {
                            TilawatAyah(shown, zoom.factor, tone)
                        }
                    }
                }
            }
            PlayBand(state, tone)
            Spacer(Modifier.height(if (short) 14.dp else 36.dp))
            Foot(state, tone)
        }
    }
}

/** How far the shown ayah is scrolled, for whoever holds the finger. */
private class ScrollPlace {
    var now: () -> Int = { 0 }
    val atTop get() = now() <= 1
}

/** Back down, the surah in calligraphy (a tap chooses another), and the menu. */
@Composable
private fun Header(state: AudioState, tone: WallTone) {
    val nav = LocalNavigator.current
    Row(Modifier.fillMaxWidth().padding(horizontal = HomeSide, vertical = 6.dp), Arrangement.spacedBy(8.dp), Alignment.CenterVertically) {
        RoundButton(tr(R.string.back), tone, { nav.listen(false) }) { AppIcon(Glyph.ArrowDown, tone.ink, 26.dp) }
        val says = if (state.ayahs.isEmpty()) tr(R.string.tilawat) else playingTitle(state)
        Box(
            Modifier.weight(1f).heightIn(min = 44.dp)
                .pressable({ nav.push(Route.QuranSectionPicker(juz = state.scope == PlaybackScope.Juz, audio = true)) })
                .semantics { contentDescription = says },
            contentAlignment = Alignment.Center,
        ) {
            Crossfade(state.currentAyah?.surahNumber, animationSpec = tween(350), label = "surah") { surah ->
                Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                    if (surah != null) SurahCalligraphy(surah, 42.dp, tone.ink)
                    else Txt(tr(R.string.tilawat), homeStyle(17, 22, tone.ink, FontWeight.SemiBold), maxLines = 1)
                }
            }
        }
        RoundButton(tr(R.string.moreOptions), tone, { showTilawatMenu(nav) }) {
            Canvas(Modifier.size(20.dp)) { for (i in -1..1) drawCircle(tone.ink, 1.9.dp.toPx(), center + Offset(i * 6.6.dp.toPx(), 0f)) }
        }
    }
}

@Composable
private fun RoundButton(label: String, tone: WallTone, onClick: () -> Unit, icon: @Composable () -> Unit) = Box(
    Modifier.size(44.dp).pressable(onClick, scale = .9f).background(tone.button, CircleShape).semantics { contentDescription = label },
    contentAlignment = Alignment.Center,
) { icon() }

/** Reading on from here, where to go, how it reads, and stopping. */
private fun showTilawatMenu(nav: Navigator) = Sheets.show {
    val playing = QuranAudio.state.currentAyah != null
    fun go(route: Route) {
        Sheets.close()
        nav.push(route)
    }
    if (playing) {
        MenuCard {
            MenuRow(Glyph.MenuBookRounded, tr(R.string.readHere)) {
                Sheets.close()
                readHere(nav)
            }
        }
    }
    MenuCard {
        if (playing) MenuRow(Glyph.NumberedList, tr(R.string.jumpToAyah)) { go(Route.QuranAyahPicker(audio = true)) }
        MenuRow(Glyph.MenuBook, tr(R.string.chooseSurah)) { go(Route.QuranSectionPicker(juz = false, audio = true)) }
        MenuRow(Glyph.Layers, tr(R.string.chooseJuz)) { go(Route.QuranSectionPicker(juz = true, audio = true)) }
    }
    MenuCard {
        MenuRow(Glyph.FormatSize, tr(R.string.viewSettings)) { go(Route.QuranSettings) }
        MenuRow(Glyph.TranslateRounded, tr(R.string.translationEdition)) { go(Route.TranslationPicker()) }
        MenuRow(Glyph.RecordVoice, tr(R.string.changeReciter)) { go(Route.ChooseReciter) }
    }
    if (playing) {
        MenuCard {
            MenuRow(Glyph.Close, tr(R.string.stop), Color(0xFFD0453B)) {
                Sheets.close()
                nav.listen(false)
                QuranAudio.stop()
            }
        }
    }
}

@Composable
private fun MenuCard(rows: @Composable () -> Unit) = Column(Modifier.padding(bottom = 8.dp).fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(palette.card)) { rows() }

@Composable
private fun MenuRow(icon: Glyph, label: String, color: Color = palette.title, onClick: () -> Unit) = Row(
    Modifier.fillMaxWidth().pressable(onClick).heightIn(min = 50.dp).padding(horizontal = 16.dp),
    Arrangement.spacedBy(14.dp),
    Alignment.CenterVertically,
) {
    AppIcon(icon, color, 22.dp)
    Txt(label, homeStyle(16, 20, color), Modifier.weight(1f), maxLines = 1)
}

/** The reader at the ayah being recited. */
private fun readHere(nav: Navigator) {
    val state = QuranAudio.state
    val ayah = state.currentAyah ?: return
    val juz = state.scopeNumber.takeIf { state.scope == PlaybackScope.Juz }
    if (nav.stack.last() is Route.QuranReader) {
        ReaderState.section = juz?.let { Section.OfJuz(it) } ?: Section.OfSurah(ayah.surahNumber)
        ReaderState.jumpTo = ayah.number
        ReaderState.lit = ayah.number
    } else {
        nav.push(if (juz != null) Route.QuranReader(juz = juz, ayah = ayah.number) else Route.QuranReader(surah = ayah.surahNumber, ayah = ayah.numberInSurah))
    }
    nav.listen(false)
}

/** The Arabic and, where the view settings show it, the translation, each line centred. */
@Composable
private fun TilawatAyah(ayah: Ayah, zoom: Float, tone: WallTone) {
    val context = LocalContext.current
    val view = Settings.quranView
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
    // Larger than on the reader's page: it is read from further away.
    QuranArabic(ayah, (view.arabicFontSize * 1.35f * zoom).sp, tone.ink, Modifier.fillMaxWidth(), centered = true)
    val value = if (view.showTranslation) TranslationCache.texts[key]?.get(ayah.number) else null
    if (!value.isNullOrEmpty()) {
        Spacer(Modifier.height(14.dp))
        Translation(value, edition.substringBefore('.').lowercase(), view.translationFontSize * 1.05f * zoom, tone.ink.copy(alpha = .92f), Modifier, centered = true)
    }
}

/** A long ayah goes softly under the edges of its room. */
private fun Modifier.softEdges() = graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }.drawWithContent {
    drawContent()
    val edge = 14.dp.toPx()
    drawRect(Brush.verticalGradient(listOf(Color.Transparent, Color.Black), 0f, edge), size = Size(size.width, edge), blendMode = BlendMode.DstIn)
    drawRect(Brush.verticalGradient(listOf(Color.Black, Color.Transparent), size.height - edge, size.height), Offset(0f, size.height - edge), Size(size.width, edge), blendMode = BlendMode.DstIn)
}

/** Nothing is being recited: opened from the search, or stopped by the sleep timer. */
@Composable
private fun Silence(tone: WallTone, modifier: Modifier) {
    val nav = LocalNavigator.current
    Column(modifier.fillMaxWidth().padding(24.dp), Arrangement.spacedBy(18.dp, Alignment.CenterVertically), Alignment.CenterHorizontally) {
        Txt(tr(R.string.noQuranAudioPlaying), homeStyle(17, 22, tone.ink).copy(textAlign = TextAlign.Center))
        Box(
            Modifier.pressable({ nav.push(Route.QuranSectionPicker(juz = false, audio = true)) }, scale = .95f).heightIn(min = 48.dp)
                .background(tone.band, CircleShape).border(1.dp, NameTone.Gold, CircleShape).padding(horizontal = 22.dp),
            contentAlignment = Alignment.Center,
        ) { Txt(tr(R.string.chooseSurah), homeStyle(16, 21, NameTone.StarInk, FontWeight.SemiBold), maxLines = 1) }
    }
}

/**
 * The braid from edge to edge with play on it as a medallion; the gold round it is how much of the
 * ayah has been recited.
 */
@Composable
private fun PlayBand(state: AudioState, tone: WallTone) {
    val haptics = LocalHapticFeedback.current
    val says = tr(if (state.isPlaying) R.string.pause else R.string.play)
    Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
        BraidBand(tone.band)
        Box(
            Modifier.size(86.dp)
                .pressable({
                    haptics.performHapticFeedback(HapticFeedbackType.ContextClick)
                    QuranAudio.togglePlayPause()
                }, scale = .93f)
                .shadow(9.dp, CircleShape)
                .background(tone.band, CircleShape)
                .semantics { contentDescription = says },
            contentAlignment = Alignment.Center,
        ) {
            AyahRing(state)
            val icon = if (state.isLoading || state.isBuffering) null else if (state.isPlaying) Glyph.Pause else Glyph.Play
            AnimatedContent(icon, transitionSpec = { fadeIn(tween(160)) + scaleIn(tween(200), .7f) togetherWith fadeOut(tween(110)) }, contentAlignment = Alignment.Center, label = "play") {
                if (it == null) Spinner(NameTone.StarInk, 28.dp, 2.5.dp) else AppIcon(it, NameTone.StarInk, 42.dp)
            }
        }
    }
}

@Composable
private fun AyahRing(state: AudioState) {
    val done = smoothProgress(state, if (state.isComplete) 1f else (state.position.toFloat() / state.effectiveDuration).coerceIn(0f, 1f))
    Canvas(Modifier.size(86.dp)) {
        val wide = Stroke(4.dp.toPx(), cap = StrokeCap.Round)
        val round = 40.dp.toPx()
        drawCircle(NameTone.Gold.copy(alpha = .3f), round, style = wide)
        if (done > 0f) drawArc(NameTone.Gold, -90f, 360f * done, false, center - Offset(round, round), Size(2 * round, 2 * round), style = wide)
        drawCircle(NameTone.Gold, 33.dp.toPx(), style = Stroke(.8.dp.toPx()))
    }
}

/** One side of the names' [Braid], from edge to edge. */
@Composable
private fun BraidBand(color: Color) = Canvas(Modifier.fillMaxWidth().height(20.dp).shadow(6.dp)) {
    val middle = size.height / 2
    val step = 24.dp.toPx()
    drawRect(color)
    // Counted from the middle, so that both sides of the medallion match.
    val loops = ceil(center.x / step).toInt()
    val waves = Path()
    for (swing in listOf(size.height * .47f, -size.height * .47f)) {
        waves.moveTo(center.x - loops * step, middle)
        for (i in -loops until loops) {
            val from = center.x + i * step
            val off = middle + if (i % 2 == 0) swing else -swing
            waves.cubicTo(from + step * .32f, off, from + step * .68f, off, from + step, middle)
        }
    }
    drawPath(waves, NameTone.Gold, style = Stroke(1.2.dp.toPx()))
    for (i in -loops until loops) drawCircle(NameTone.Gold, 1.4.dp.toPx(), Offset(center.x + (i + .5f) * step, middle))
    for (y in listOf(1.dp.toPx(), size.height - 1.dp.toPx())) drawLine(NameTone.Gold, Offset(0f, y), Offset(size.width, y), 1.2.dp.toPx())
}

/**
 * The reciter (a tap changes them; while the sleep timer is on, when it stops), how often each ayah
 * is recited, and the sleep timer.
 */
@Composable
private fun Foot(state: AudioState, tone: WallTone) {
    val nav = LocalNavigator.current
    val change = tr(R.string.changeReciter)
    Row(Modifier.widthIn(max = 760.dp).fillMaxWidth().padding(start = 20.dp, end = 12.dp, bottom = 14.dp), verticalAlignment = Alignment.CenterVertically) {
        Row(
            Modifier.weight(1f).pressable({ nav.push(Route.ChooseReciter) }, scale = .98f).semantics(mergeDescendants = true) { },
            Arrangement.spacedBy(11.dp),
            Alignment.CenterVertically,
        ) {
            ReciterPhoto(state.reciter, 46.dp, Modifier.border(1.5.dp, NameTone.Gold, CircleShape))
            Column(Modifier.weight(1f)) {
                Txt(if (Settings.language.rtl) state.reciter.nativeName else state.reciter.englishName, homeStyle(16, 19, tone.ink, FontWeight.SemiBold), maxLines = 1, autoSize = true)
                SleepLine(change, tone)
            }
        }
        val repeats = QuranAudio.repeats
        val repeating = when (repeats) {
            1 -> tr(R.string.repeatOff)
            0 -> tr(R.string.repeatEndless)
            else -> tr(R.string.repeatTimes, localNumber(repeats))
        }
        FootButton(tr(R.string.repeatAyah), repeating, ::showRepeatSheet) {
            RepeatIcon(if (repeats != 1) tone.accent else tone.ink.copy(alpha = .8f))
            if (repeats != 1) {
                Box(Modifier.align(Alignment.TopEnd).offset(x = (-3).dp, y = 4.dp).size(17.dp).background(tone.accent, CircleShape), contentAlignment = Alignment.Center) {
                    CalmText(1f) { Txt(if (repeats == 0) "∞" else localNumber(repeats), style(11.sp, tone.onAccent, FontWeight.Bold, family = AppFonts.sans, lineHeight = 1f), maxLines = 1) }
                }
            }
        }
        val sleeping = QuranAudio.sleep != null
        FootButton(tr(R.string.sleepTimer), null, { showSleepSheet(state.scope) }) {
            AppIcon(Glyph.Bedtime, if (sleeping) tone.accent else tone.ink.copy(alpha = .8f), 24.dp)
        }
    }
}

@Composable
private fun FootButton(label: String, value: String?, onClick: () -> Unit, icon: @Composable androidx.compose.foundation.layout.BoxScope.() -> Unit) = Box(
    Modifier.size(48.dp).pressable(onClick, scale = .88f).semantics {
        contentDescription = label
        if (value != null) stateDescription = value
    },
    contentAlignment = Alignment.Center,
    content = icon,
)

/** Two arrows running round after each other. */
@Composable
private fun RepeatIcon(color: Color) = Canvas(Modifier.size(24.dp)) {
    val u = size.width / 24
    val line = Path().apply {
        moveTo(4 * u, 11.5f * u); lineTo(4 * u, 10 * u); quadraticTo(4 * u, 6.5f * u, 7.5f * u, 6.5f * u); lineTo(19.5f * u, 6.5f * u)
        moveTo(16.5f * u, 3.5f * u); lineTo(19.5f * u, 6.5f * u); lineTo(16.5f * u, 9.5f * u)
        moveTo(20 * u, 12.5f * u); lineTo(20 * u, 14 * u); quadraticTo(20 * u, 17.5f * u, 16.5f * u, 17.5f * u); lineTo(4.5f * u, 17.5f * u)
        moveTo(7.5f * u, 14.5f * u); lineTo(4.5f * u, 17.5f * u); lineTo(7.5f * u, 20.5f * u)
    }
    drawPath(line, color, style = Stroke(1.9f * u, cap = StrokeCap.Round, join = StrokeJoin.Round))
}

/** [change] ("Change Reciter"); while the sleep timer is on, "Stops in 14:59" or "Stops at the end". */
@Composable
private fun SleepLine(change: String, tone: WallTone) {
    val ends = QuranAudio.sleepEnds
    var now by remember(ends) { mutableLongStateOf(SystemClock.elapsedRealtime()) }
    LaunchedEffect(ends) {
        while (ends != null) {
            now = SystemClock.elapsedRealtime()
            delay(1000)
        }
    }
    val asleep = QuranAudio.sleep
    val text = when {
        asleep == null -> change
        asleep == SleepTimer.EndOfSection || ends == null -> tr(R.string.sleepStopsAtEnd)
        else -> {
            val left = ((ends - now).coerceAtLeast(0) + 999) / 1000
            val clock = if (left >= 3600) "%d:%02d:%02d".format(java.util.Locale.ROOT, left / 3600, left / 60 % 60, left % 60) else "%d:%02d".format(java.util.Locale.ROOT, left / 60, left % 60)
            tr(R.string.sleepStopsIn, clock)
        }
    }
    Txt(text, homeStyle(13, 16, if (asleep == null) tone.quiet else tone.accent).merge(tabularFigures), maxLines = 1)
}
