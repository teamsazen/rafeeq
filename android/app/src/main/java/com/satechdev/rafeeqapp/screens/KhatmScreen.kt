package com.satechdev.rafeeqapp.screens

import android.content.Context
import android.view.TextureView
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.PointerInputScope
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChanged
import androidx.compose.ui.input.pointer.util.VelocityTracker
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.compose.LifecycleResumeEffect
import com.satechdev.rafeeqapp.BarsOver
import com.satechdev.rafeeqapp.LocalNavigator
import com.satechdev.rafeeqapp.R
import com.satechdev.rafeeqapp.Route
import com.satechdev.rafeeqapp.data.Haptics
import com.satechdev.rafeeqapp.data.Insights
import com.satechdev.rafeeqapp.data.Settings
import com.satechdev.rafeeqapp.data.khatm.Khatm
import com.satechdev.rafeeqapp.data.quran.SurahNames
import com.satechdev.rafeeqapp.screens.mushaf.MushafStage
import com.satechdev.rafeeqapp.tr
import com.satechdev.rafeeqapp.ui.AppFonts
import com.satechdev.rafeeqapp.ui.Glyph
import com.satechdev.rafeeqapp.ui.LocalPalette
import com.satechdev.rafeeqapp.ui.Palette
import com.satechdev.rafeeqapp.ui.Sheets
import com.satechdev.rafeeqapp.ui.Txt
import com.satechdev.rafeeqapp.ui.localNumber
import com.satechdev.rafeeqapp.ui.pressable
import com.satechdev.rafeeqapp.ui.reducedMotion
import com.satechdev.rafeeqapp.ui.style
import kotlin.math.abs
import kotlin.math.log2
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

internal val KhatmGold = Color(0xFFF4CC7A)
/** What is written on the gold. */
internal val KhatmInk = Color(0xFF2A1A08)

/** The Mushaf as the screen has it: which page is open, and what is being shown. */
private class KhatmBook(context: Context, private val scope: CoroutineScope, private val still: Boolean) {
    val stage = MushafStage(context)
    private val feel = TasbihFeel(context) { Haptics.onFirstRun }

    var page by mutableIntStateOf(Khatm.marker); private set
    /** The right page the book was last opened by. */
    private var base = 0
    var shown by mutableStateOf(false)
    /** The phone cannot draw it. */
    var plain by mutableStateOf(false)
    var reading by mutableStateOf(false); private set
    /** Something is being shown, and the book is not to be touched. */
    var busy by mutableStateOf(false); private set
    var said by mutableStateOf<Int?>(null); private set
    var finale by mutableStateOf(false); private set
    private var begun = CompletableDeferred<Unit>()

    val count get() = Khatm.quran?.pageCount ?: 548

    init {
        stage.onReady = { shown = true }
        stage.onFail = { plain = true }
        stage.onLeaf = feel::leaf
        stage.onMarker = feel::marker
        stage.onRun = { begun.complete(Unit) }
    }

    fun close() {
        stage.close()
        feel.close()
    }

    suspend fun open() {
        Khatm.load()
        if (Khatm.log.isComplete) {
            Khatm.finish()
            show(count)
            return celebrateAll()
        }
        show(Khatm.marker)
    }

    fun read(on: Boolean) {
        if (!shown || busy) return
        reading = on
        stage.read(on)
        // Back at the whole book, it is open at the marker.
        if (!on && page != Khatm.marker) scope.launch { delay(350); if (!reading && !busy) show(Khatm.marker) }
    }

    fun pinch(to: Float) = stage.pinch(to.coerceIn(0f, 1f))
    fun letGo(on: Boolean) {
        reading = !on
        read(on)
    }

    fun drag(by: Float) = stage.drag(page + along(by))

    /** Nothing before the first page or after the last: it gives a little. */
    fun along(by: Float) = if ((by < 0 && page == 1) || (by > 0 && page == count)) by * .16f else by.coerceIn(-1f, 1f)

    fun go(step: Int, speed: Float = 0f) {
        if (!shown || busy) return
        if (step > 0 && page == Khatm.marker) {
            Khatm.read(page)?.let { return celebrate(it) }
            if (page == count) return show(Khatm.marker)
        }
        val to = (page + step).coerceIn(1, count)
        stage.drop(to, speed)
        if (to == page) return
        page = to
        Insights.touch()
        ready()
    }

    /** Has the pages round the open one drawn. */
    private fun ready() {
        val odd = if (page % 2 == 1) page else page - 1
        if (odd == base) return
        base = odd
        stage.open(page, Khatm.quran ?: return, arrive = false)
    }

    /** Opens the book at [to] without turning to it. */
    private fun show(to: Int) {
        page = to
        base = if (to % 2 == 1) to else to - 1
        stage.open(to, Khatm.quran ?: return, arrive = true)
    }

    fun markerHere() {
        Khatm.moveMarker(page)
        feel.marker()
    }

    /** The last page of a juz has been read: back to the whole book, then on into the next. */
    private fun celebrate(juz: Int) {
        stage.drop(page, 0f)
        if (Khatm.log.isComplete) { Khatm.finish(); return celebrateAll() }
        busy = true
        reading = false
        stage.read(false)
        scope.launch {
            delay(900)
            page = (page + 1).coerceAtMost(count)
            stage.drop(page, 0f)
            delay(500)
            feel.marker()
            said = juz
            delay(2_200)
            said = null
            if (Khatm.marker == page) ready() else show(Khatm.marker)
            delay(400)
            busy = false
        }
    }

    fun finishJuz(juz: Int) {
        if (busy || (!shown && !plain)) return
        val from = page
        Khatm.set(Khatm.ayahsOfJuz(juz), true)
        if (Khatm.log.isComplete) { Khatm.finish(); return celebrateAll() }
        turn(from, juz)
    }

    /** The pages gone by turn one after another, to where the marker now is. */
    private fun turn(from: Int, juz: Int?) {
        val quran = Khatm.quran
        if (quran == null || Khatm.marker <= from || still || plain) return show(Khatm.marker)
        feel.marker()
        busy = true
        begun = CompletableDeferred()
        stage.run(from, Khatm.marker, quran)
        scope.launch {
            begun.await()
            pause(MushafStage.Beat.WORDS)
            said = juz
            pause(MushafStage.Beat.WORDS_GONE - MushafStage.Beat.WORDS)
            said = null
            pause(MushafStage.Beat.END - MushafStage.Beat.WORDS_GONE)
            show(Khatm.marker)
            busy = false
        }
    }

    private fun celebrateAll() {
        busy = true
        reading = false
        stage.read(false)
        scope.launch {
            delay(1_000)
            stage.rejoice(!still)
            feel.ended(round = true)
            finale = true
        }
    }

    fun again() {
        stage.rejoice(false)
        show(Khatm.marker)
        finale = false
        busy = false
    }

    /** Juz or surahs were ticked in the sheet. */
    fun marked() {
        if (busy) return
        if (Khatm.log.isComplete) { Khatm.finish(); return celebrateAll() }
        if (Khatm.marker != page) turn(page, null)
    }

    private suspend fun pause(seconds: Double) = delay((seconds * 1000).toLong())
}

/**
 * The khatm: one Mushaf, open where the marker lies. Two fingers (or a tap) bring a page up
 * straight to be read; each page turned moves the marker on, and a finished juz is shown from
 * afar before the next begins.
 */
@Composable
fun KhatmScreen() = CompositionLocalProvider(LocalPalette provides Palette.Dark) {
    // The lamplit room, whatever the theme.
    BarsOver(true)
    val nav = LocalNavigator.current
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val still = reducedMotion()
    val book = remember { KhatmBook(context, scope, still) }
    DisposableEffect(Unit) { onDispose { book.close() } }
    LifecycleResumeEffect(still) {
        book.stage.lively(!still)
        Insights.readerShown(true)
        onPauseOrDispose {
            book.stage.lively(false)
            Insights.readerShown(false)
        }
    }
    LaunchedEffect(Unit) { book.open() }
    // While a page is read, back goes to the whole book first.
    BackHandler(book.reading && !book.busy) { book.read(false) }
    // What was ticked is shown once the sheet has gone.
    var marking by remember { mutableStateOf(false) }
    LaunchedEffect(marking, Sheets.content == null) {
        if (marking && Sheets.content == null) { marking = false; delay(250); book.marked() }
    }

    Box(Modifier.fillMaxSize().background(Color(0xFF0A0605))) {
        val up by animateFloatAsState(if (book.shown) 1f else 0f, tween(500), label = "up")
        val said = tr(R.string.khatmPageOf, localNumber(book.page), localNumber(book.count))
        val hint = tr(if (book.reading) R.string.khatmZoomOut else R.string.khatmBookHint)
        val turns = listOf(
            CustomAccessibilityAction(tr(R.string.khatmNext)) { book.go(1); true },
            CustomAccessibilityAction(tr(R.string.khatmPrevious)) { book.go(-1); true },
        )
        if (book.plain) {
            Image(painterResource(R.drawable.khatm_book), null, Modifier.align(Alignment.Center).padding(bottom = 160.dp).fillMaxWidth(), contentScale = ContentScale.FillWidth)
        } else {
            AndroidView({ TextureView(it).apply { isOpaque = false; surfaceTextureListener = book.stage } }, Modifier.fillMaxSize().graphicsLayer { alpha = up })
            Box(
                Modifier.fillMaxSize().pointerInput(Unit) { fingers(book) }.semantics {
                    contentDescription = said
                    customActions = turns
                    onClick(hint) { book.read(!book.reading); true }
                },
            )
        }

        AnimatedVisibility(book.said != null, Modifier.align(Alignment.BottomCenter), fadeIn(tween(500)) + slideInVertically(tween(500)) { 40 }, fadeOut(tween(350))) {
            // Kept while it fades away.
            val juz = remember { book.said ?: 0 }
            Words(juz)
        }
        val card by animateFloatAsState(if (!book.reading && !book.busy && (book.shown || book.plain)) 1f else 0f, tween(350), label = "card")
        if (card > 0f) {
            Box(Modifier.align(Alignment.BottomCenter).graphicsLayer { alpha = card; translationY = (1 - card) * 40.dp.toPx() }) {
                KhatmPlace({
                    if (book.plain) {
                        Settings.setInt(SIXTEEN_LINE_LAST_PAGE, Khatm.marker)
                        nav.push(Route.SixteenLine)
                    } else {
                        book.read(true)
                    }
                }, book::finishJuz)
            }
        }
        AnimatedVisibility(book.reading && !book.busy, Modifier.align(Alignment.BottomCenter), fadeIn(tween(350)), fadeOut(tween(200))) { Foot(book.page, said) }
        AnimatedVisibility(book.finale, Modifier.fillMaxSize(), fadeIn(tween(900)), fadeOut(tween(600))) { Finale(still, book::again, nav::pop) }

        Row(Modifier.fillMaxWidth().statusBarsPadding().padding(horizontal = HomeSide, vertical = 6.dp).heightIn(min = 44.dp), verticalAlignment = Alignment.CenterVertically) {
            if (book.finale) return@Row
            if (book.reading) {
                NightButton(Glyph.Close, tr(R.string.khatmZoomOut)) { book.read(false) }
                Spacer(Modifier.weight(1f))
                if (book.page != Khatm.marker) NightButton(Glyph.BookmarkBorder, tr(R.string.khatmMarkerHere), onClick = book::markerHere)
            } else {
                // A juz being turned can be left: it is already marked.
                NightButton(Glyph.ArrowBack, tr(R.string.back), mirrored = true, onClick = nav::pop)
                if (book.busy) return@Row
                Txt(tr(R.string.khatm), homeStyle(18, 21, Color.White, FontWeight.SemiBold).copy(textAlign = TextAlign.Center), Modifier.weight(1f), maxLines = 1)
                NightButton(Glyph.BulletedList, tr(R.string.khatmMark)) {
                    if (Khatm.pages == null) return@NightButton
                    Sheets.show { KhatmMarkSheet() }
                    marking = true
                }
            }
        }
    }
}

/**
 * A tap or two fingers bring the page up, or send it back; one finger turns it. The next page is on
 * the left, so the finger takes it to the right.
 */
private suspend fun PointerInputScope.fingers(book: KhatmBook) = awaitEachGesture {
    val first = awaitFirstDown()
    val speed = VelocityTracker()
    var wide = 0f
    var from = 0f
    var zoom = 0f
    var pinching = false
    var dragging = false
    var moved = false
    var start = first.position
    var at = first.position
    while (true) {
        val event = awaitPointerEvent()
        val down = event.changes.filter { it.pressed }
        if (down.size >= 2 && !dragging) {
            val apart = (down[0].position - down[1].position).getDistance()
            if (!pinching && book.shown && !book.busy) {
                pinching = true
                wide = apart
                from = if (book.reading) 1f else 0f
                zoom = from
            }
            if (pinching && wide > 0) {
                zoom = from + log2((apart / wide).coerceAtLeast(.05f)) * .85f
                book.pinch(zoom)
            }
            moved = true
        } else if (down.size == 1 && !pinching) {
            val its = down[0]
            at = its.position
            val by = at - start
            speed.addPosition(its.uptimeMillis, at)
            if (!moved && by.getDistance() > viewConfiguration.touchSlop) {
                moved = true
                if (book.reading && !book.busy && abs(by.x) > abs(by.y)) { dragging = true; start = at }
            }
            if (dragging) book.drag((at.x - start.x) / size.width)
        }
        event.changes.forEach { if (it.positionChanged()) it.consume() }
        if (down.isEmpty()) break
    }
    when {
        pinching -> book.letGo(if (from == 0f) zoom > .25f else zoom > .75f)
        dragging -> {
            val fast = speed.calculateVelocity().x / size.width
            val end = book.along((at.x - start.x) / size.width) + fast * .14f
            book.go(if (end > .5f) 1 else if (end < -.5f) -1 else 0, fast)
        }
        !moved && !book.reading -> book.read(true)
    }
}

/** Where the marker is, how much has been read, and the way on. */
@Composable
private fun KhatmPlace(read: () -> Unit, finish: (Int) -> Unit) {
    val juz = Khatm.juz
    val shape = RoundedCornerShape(30.dp)
    val soft = Color.White.copy(alpha = .75f)
    Column(
        Modifier.navigationBarsPadding().padding(start = HomeSide, end = HomeSide, bottom = 8.dp).widthIn(max = 480.dp).fillMaxWidth().clip(shape)
            .background(Brush.verticalGradient(listOf(Color(0xCC5A4438), Color(0xD93A2A22)))).border(1.dp, Color.White.copy(alpha = .16f), shape)
            .padding(start = 18.dp, top = 16.dp, end = 18.dp, bottom = 6.dp),
    ) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.Bottom) {
            Column(Modifier.weight(1f)) {
                Txt(tr(R.string.khatmYouAreOn), homeStyle(15, 17, soft), maxLines = 1)
                Txt("${tr(R.string.juz)} ${localNumber(juz)}", homeStyle(28, 30, Color.White, FontWeight.SemiBold).merge(tabularFigures), maxLines = 1)
            }
            Txt(tr(R.string.khatmPageOf, localNumber(Khatm.marker), localNumber(548)), homeStyle(17, 19, Color.White, FontWeight.SemiBold).merge(tabularFigures), Modifier.padding(bottom = 3.dp), maxLines = 1)
        }
        Row(Modifier.padding(top = 12.dp).fillMaxWidth().height(14.dp).clearAndSetSemantics { }, Arrangement.spacedBy(3.dp), Alignment.CenterVertically) {
            for (n in 1..30) {
                val color = if (Khatm.log.has(Khatm.ayahsOfJuz(n))) KhatmGold else Color.White.copy(alpha = if (n == juz) .55f else .2f)
                Box(Modifier.weight(1f).height(if (n == juz) 14.dp else 10.dp).background(color, RoundedCornerShape(3.dp)))
            }
        }
        Txt(tr(R.string.khatmJuzRead, localNumber(Khatm.juzRead)), homeStyle(15, 17, soft).merge(tabularFigures), Modifier.padding(top = 8.dp), maxLines = 1)
        GoldButton(tr(if (Khatm.started) R.string.khatmContinue else R.string.khatmStart), Modifier.padding(top = 14.dp), read)
        Box(Modifier.fillMaxWidth().pressable({ finish(juz) }).height(50.dp), contentAlignment = Alignment.Center) {
            Txt(tr(R.string.khatmFinishedJuz, localNumber(juz)), homeStyle(16, 19, Color.White, FontWeight.Medium), maxLines = 1)
        }
    }
}

@Composable
private fun GoldButton(label: String, modifier: Modifier = Modifier, onClick: () -> Unit) = Box(
    modifier.widthIn(max = 440.dp).fillMaxWidth().pressable(onClick, scale = .97f).height(54.dp).background(KhatmGold, CircleShape),
    contentAlignment = Alignment.Center,
) { Txt(label, homeStyle(18, 21, KhatmInk, FontWeight.SemiBold), maxLines = 1) }

/** Under the page being read: its surah, juz and number. */
@Composable
private fun Foot(page: Int, number: String) {
    val quran = Khatm.quran ?: return
    val text = Khatm.text ?: return
    val surah = quran.surahForPage(page)
    val name = if (Settings.language.rtl) SurahNames.urdu[surah] else text.surah(surah).englishName
    Box(
        Modifier.navigationBarsPadding().padding(start = 14.dp, end = 14.dp, bottom = 10.dp).height(40.dp)
            .background(Color(0xD93A2A22), CircleShape).border(1.dp, Color.White.copy(alpha = .16f), CircleShape).padding(horizontal = 18.dp),
        contentAlignment = Alignment.Center,
    ) { Txt("$name · ${tr(R.string.juz)} ${localNumber(quran.juzForPage(page))} · $number", homeStyle(14, 16, Color.White, FontWeight.Medium).merge(tabularFigures), maxLines = 1, autoSize = true) }
}

@Composable
private fun Words(juz: Int) = Column(
    Modifier.fillMaxWidth().background(Brush.verticalGradient(listOf(Color.Transparent, Color(0xD90C0603)))).navigationBarsPadding()
        .padding(start = 20.dp, top = 120.dp, end = 20.dp, bottom = 36.dp).semantics(mergeDescendants = true) { liveRegion = LiveRegionMode.Polite },
    Arrangement.spacedBy(6.dp),
    Alignment.CenterHorizontally,
) {
    Txt(tr(R.string.khatmJuzComplete, localNumber(juz)), homeStyle(36, 38, Color.White, FontWeight.SemiBold).copy(textAlign = TextAlign.Center))
    Txt(tr(R.string.khatmMarkerAt, localNumber(Khatm.juzRead), localNumber(Khatm.marker)), homeStyle(17, 20, Color.White.copy(alpha = .88f)).copy(textAlign = TextAlign.Center))
}

/** The whole Quran has been read: a word from Rafeeq over the book. */
@Composable
private fun Finale(still: Boolean, again: () -> Unit, close: () -> Unit) {
    val clock = remember { Animatable(if (still) 4f else 0f) }
    LaunchedEffect(Unit) { delay(300); clock.animateTo(4f, tween(3_000, easing = { it })) }
    fun Modifier.rises(step: Int) = graphicsLayer {
        val x = (clock.value - step).coerceIn(0f, 1f).let { 1 - (1 - it) * (1 - it) }
        alpha = x
        translationY = (1 - x) * 14.dp.toPx()
    }
    Box(Modifier.fillMaxSize().background(Brush.verticalGradient(.3f to Color.Transparent, .68f to Color(0xE60C0603))), contentAlignment = Alignment.BottomCenter) {
        Column(Modifier.navigationBarsPadding().padding(start = 24.dp, end = 24.dp, bottom = 10.dp).fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
            Txt("اَلْحَمْدُ لِلّٰهِ", style(58.sp, KhatmGold, lineHeight = 1.5f, family = AppFonts.khatt), Modifier.rises(0))
            Txt(tr(R.string.khatmDoneText), homeStyle(21, 24, Color.White, FontWeight.Medium).copy(textAlign = TextAlign.Center), Modifier.padding(top = 14.dp).rises(1))
            Txt(tr(R.string.khatmFrom), homeStyle(15, 18, Color.White.copy(alpha = .78f)), Modifier.padding(top = 10.dp).rises(2))
            GoldButton(tr(R.string.khatmNew), Modifier.padding(top = 26.dp).rises(3), again)
            Box(Modifier.fillMaxWidth().rises(3).pressable(close).height(52.dp), contentAlignment = Alignment.Center) {
                Txt(tr(R.string.done), homeStyle(17, 20, Color.White, FontWeight.Medium), maxLines = 1)
            }
        }
    }
}
