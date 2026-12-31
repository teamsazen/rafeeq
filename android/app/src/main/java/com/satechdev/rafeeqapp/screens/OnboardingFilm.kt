package com.satechdev.rafeeqapp.screens

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.AnimationVector1D
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFontFamilyResolver
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.LocalLocaleList
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import com.satechdev.rafeeqapp.BarsOver
import com.satechdev.rafeeqapp.R
import com.satechdev.rafeeqapp.data.Settings
import com.satechdev.rafeeqapp.data.prayer.NotifKey
import com.satechdev.rafeeqapp.data.prayer.Prayer
import com.satechdev.rafeeqapp.data.prayer.Reminders
import com.satechdev.rafeeqapp.data.prayer.prayerName
import com.satechdev.rafeeqapp.tr
import com.satechdev.rafeeqapp.ui.Txt
import com.satechdev.rafeeqapp.ui.hijriMonth
import com.satechdev.rafeeqapp.ui.palette
import com.satechdev.rafeeqapp.ui.pressable
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import java.time.LocalDate

/** Where the first run has got to in its film: [at] seconds in, and [open] of the way from Get Started into the steps. */
internal class FilmState(at: Float, started: Boolean) {
    var at by mutableFloatStateOf(at)
    var started by mutableStateOf(started)
    val open: Animatable<Float, AnimationVector1D> = Animatable(if (started) 1f else 0f)
    /** A second moment laid over the first while one gives way to the other: when the film is skipped, or shown in stills. */
    var over by mutableFloatStateOf(0f)
    val overAlpha = Animatable(0f)
}

@Composable
internal fun rememberFilm(): FilmState {
    var at by rememberSaveable { mutableFloatStateOf(0f) }
    var started by rememberSaveable { mutableStateOf(false) }
    val film = remember { FilmState(at, started) }
    DisposableEffect(Unit) { onDispose { at = film.at; started = film.started } }
    LaunchedEffect(film.started) { started = film.started; at = film.at }
    return film
}

/**
 * The onboarding's film, filling the screen, with Skip at its top until all of it has been seen, and
 * Get Started only then, which opens into [steps]. What is felt runs on the same clock as what is seen.
 */
@Composable
internal fun OnboardingFilm(film: FilmState, still: Boolean, onSkip: () -> Unit, onStart: () -> Unit, steps: @Composable () -> Unit) = BoxWithConstraints(Modifier.fillMaxSize()) {
    val context = LocalContext.current
    val density = LocalDensity.current
    val rtl = LocalLayoutDirection.current == LayoutDirection.Rtl
    val wide = with(density) { maxWidth.toPx() }
    val tall = with(density) { maxHeight.toPx() }
    // The page ends above the navigation bar's buttons; its last points are empty, as on an iPhone.
    val bar = (WindowInsets.navigationBars.getBottom(density) - tall / FILM_TALL * 28).coerceAtLeast(0f)
    val unit = minOf(wide / FILM_WIDE, (tall - bar) / FILM_TALL)
    val left = (wide - FILM_WIDE * unit) / 2
    val language = Settings.language
    val pictures by produceState<FilmPictures?>(null, unit) { value = withContext(Dispatchers.Default) { FilmPictures(context.applicationContext, unit) } }
    val ramadans = remember { FilmRamadan.three(LocalDate.now()) }
    val words = remember(language) { DateWords(language) }
    val lines = FilmLines(
        titles = listOf(tr(R.string.filmDayTitle), tr(R.string.filmRamadanTitle), tr(R.string.filmIconTitle)),
        lines = listOf(R.string.filmAzan, R.string.filmQuran, R.string.filmQibla, R.string.filmMoon, R.string.filmDuas, R.string.filmYears, R.string.filmIcons).map { tr(it) },
        prayer = tr(prayerName(Prayer.Fajr)), now = tr(R.string.homeNow),
        azan = remember(language) { ramadans[1].first.atTime(5, 30).let { Reminders.body(NotifKey.Fajr, language, FilmRamadan.CITY, it) } },
        ayah = tr(R.string.filmAyahMeaning), facing = tr(R.string.qiblaFacing), turn = tr(R.string.qiblaTurnRightShort), months = (7..9).map { hijriMonth(it) },
        suhoorEnds = tr(R.string.filmSuhoorEnds), suhoor = tr(R.string.suhoor), iftar = tr(R.string.iftar), day = tr(R.string.filmDay),
        suhoorMeaning = tr(R.string.filmSuhoorMeaning), iftarMeaning = tr(R.string.filmIftarMeaning),
    )
    // The film's words are laid out in its page's own points, and grow with it.
    val fonts = LocalFontFamilyResolver.current
    val locales = LocalLocaleList.current
    val measurer = remember(fonts, locales) { TextMeasurer(fonts, locales, Density(1f), LayoutDirection.Ltr, 0) }
    val dark = palette.dark
    val kit = remember(pictures, language, unit, left, dark) { FilmKit(pictures, lines, words, ramadans, measurer, rtl, dark, unit, left) }

    val ready = pictures != null
    val seen = remember { Animatable(0f) }
    LaunchedEffect(ready) { if (ready) seen.animateTo(1f, tween(350)) }
    if (still) Stills(film, ready) else Rolling(film, ready)

    Canvas(Modifier.fillMaxSize().graphicsLayer { alpha = seen.value }.film(film, lines)) {
        film(kit, film.at, film.open.value)
        val over = film.overAlpha.value
        if (over > 0) layer(Rect(0f, 0f, size.width, size.height), over) { film(kit, film.over) }
    }

    val open by remember { derivedStateOf { film.open.value > 0f } }
    val lit by remember { derivedStateOf { film.at > FilmTime.DAWN + 1.1f } }
    BarsOver(if (film.started) null else !lit)

    val u = with(density) { unit.toDp() }
    if (open) {
        // The button opens into the page of the steps.
        val page = homePage
        val shape = remember(unit, left, wide, tall) { OpeningShape(film.open, unit, left, tall) }
        Box(
            Modifier.fillMaxSize().graphicsLayer {
                clip = true
                this.shape = shape
                // Read here, so that the edge is drawn afresh as it opens.
                shadowElevation = 0f
                alpha = if (film.open.value > 0f) 1f else 0f
            }.background(page),
        ) {
            Canvas(Modifier.fillMaxSize()) { drawRect(FilmButton, alpha = 1 - (film.open.value * 1.8f).coerceIn(0f, 1f)) }
            Box(
                Modifier.fillMaxSize().padding(top = u * SHEET).graphicsLayer {
                    alpha = part(film.open.value, .35f, .95f)
                    translationY = (mix(BUTTON, SHEET, film.open.value) - SHEET) * unit
                },
            ) { steps() }
        }
    }
    if (!film.started) {
        val skip by remember { derivedStateOf { film.at > 4.1f && film.at < FilmTime.READY } }
        if (skip) Box(
            Modifier.align(Alignment.TopEnd)
                .padding(top = u * 50, start = u * 10, end = u * 10)
                .graphicsLayer { alpha = part(film.at, 4.1f, 4.6f) * (1 - part(film.at, FilmTime.READY - .3f, FilmTime.READY)) }
                .pressable(onSkip, scale = .94f).padding(u * 8),
        ) {
            val ink = if (lit) Color(0xFF0A4F48) else Color.White
            Box(Modifier.height(u * 34).background(if (lit) Color(0x1A0D5F54) else Color(0x2BFFFFFF), CircleShape).padding(horizontal = u * 15), contentAlignment = Alignment.Center) {
                Txt(tr(R.string.filmSkip), homeStyle(15, 17, ink, FontWeight.SemiBold).sized(if (rtl) 17 else 15, unit), maxLines = 1)
            }
        }
        val button by remember { derivedStateOf { film.at >= FilmTime.READY } }
        if (button && !open) Box(
            Modifier.align(Alignment.TopCenter).offset(y = u * BUTTON).size(u * 353, u * 58)
                .graphicsLayer { alpha = part(film.at, FilmTime.READY, FilmTime.READY + .5f); translationY = (1 - out(part(film.at, FilmTime.READY, FilmTime.READY + .7f))) * 36 * unit }
                .pressable(onStart, scale = .97f).background(FilmButton, CircleShape),
            contentAlignment = Alignment.Center,
        ) { Txt(tr(R.string.getStarted), homeStyle(18, 20, Color.White, FontWeight.SemiBold).sized(if (rtl) 20 else 18, unit), maxLines = 1) }
    }
}

/** As big as the rest of the film's page, whatever the screen and the phone's own text size. */
@Composable
private fun TextStyle.sized(size: Int, unit: Float) = with(LocalDensity.current) { copy(fontSize = (size * unit).toSp(), lineHeight = TextUnit.Unspecified) }

private val FilmButton = Color(0xFF0F7370)
/** Where on the film's page the button is, and the top of the page it opens into. */
private const val BUTTON = 758f
private const val SHEET = 300f

/** From the button's place and shape to the page of the steps, round at the top. */
private class OpeningShape(private val open: Animatable<Float, AnimationVector1D>, private val unit: Float, private val left: Float, private val tall: Float) : Shape {
    override fun createOutline(size: Size, layoutDirection: LayoutDirection, density: Density): Outline {
        val p = open.value
        val corner = CornerRadius(mix(29f, 36f, p) * unit)
        val foot = mix((BUTTON + 58) * unit, tall, p)
        val square = CornerRadius(corner.x * (1 - p.coerceIn(0f, 1f)))
        return Outline.Rounded(
            RoundRect(mix(left + 20 * unit, 0f, p).coerceAtLeast(0f), mix(BUTTON, SHEET, p) * unit, mix(left + 373 * unit, size.width, p).coerceAtMost(size.width), foot.coerceAtMost(size.height), corner, corner, square, square),
        )
    }

    // A new outline for every step of the way.
    override fun equals(other: Any?) = false
    override fun hashCode() = 0
}

/** What the film shows now, said aloud to whoever can't see it. */
@Composable
private fun Modifier.film(film: FilmState, lines: FilmLines): Modifier {
    val now by remember { derivedStateOf { if (film.at >= FilmTime.FOLD) 6 else FilmTime.turns.indexOfLast { it <= film.at } } }
    val title = when { now < 0 -> ""; now < 4 -> lines.titles[0]; now < 6 -> lines.titles[1]; else -> lines.titles[2] }
    val said = if (now < 0) tr(R.string.onboardingAppName) else "$title. ${lines.lines[now]}"
    return semantics { contentDescription = said; liveRegion = LiveRegionMode.Polite }
}

/** The film's clock. It stops while the app is away, and at the film's end. */
@Composable
private fun Rolling(film: FilmState, ready: Boolean) {
    val context = LocalContext.current
    val touch = remember { FilmTouch(context) }
    DisposableEffect(Unit) { onDispose { touch.stop() } }
    LaunchedEffect(ready, film.started) {
        if (!ready || film.started) return@LaunchedEffect
        var last = withFrameNanos { it }
        while (film.at < FilmTime.HOLD) {
            val now = withFrameNanos { it }
            // Never more than a few frames at once, so that nothing is missed after a pause.
            val next = (film.at + ((now - last) / 1e9f).coerceIn(0f, .05f)).coerceAtMost(FilmTime.HOLD)
            last = now
            FilmTime.cues.lastOrNull { it.at > film.at && it.at <= next }?.let(touch::play)
            film.at = next
        }
    }
}

/** For whoever has asked for less motion: the film's moments, one giving way to the next. */
@Composable
private fun Stills(film: FilmState, ready: Boolean) = LaunchedEffect(ready, film.started) {
    if (!ready || film.started) return@LaunchedEffect
    for (moment in FilmTime.stills) {
        if (moment <= film.at) continue
        film.over = film.at
        film.overAlpha.snapTo(if (film.at > 0) 1f else 0f)
        film.at = moment
        // By hand: with the system's animations off, an animation would be over at once.
        for (step in 9 downTo 0) { delay(33); film.overAlpha.snapTo(film.overAlpha.value.coerceAtMost(step / 10f)) }
        if (moment < FilmTime.HOLD) delay(2_400)
    }
}
