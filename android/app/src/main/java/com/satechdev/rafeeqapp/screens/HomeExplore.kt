package com.satechdev.rafeeqapp.screens

import androidx.annotation.DrawableRes
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.VectorConverter
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.wrapContentSize
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.DpOffset
import androidx.compose.ui.unit.DpRect
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.height
import androidx.compose.ui.unit.round
import androidx.compose.ui.unit.width
import androidx.compose.ui.zIndex
import com.satechdev.rafeeqapp.LocalNavigator
import com.satechdev.rafeeqapp.R
import com.satechdev.rafeeqapp.Route
import com.satechdev.rafeeqapp.data.HomeLayout
import com.satechdev.rafeeqapp.data.Settings
import com.satechdev.rafeeqapp.data.fasting.FastTracker
import com.satechdev.rafeeqapp.data.prayertracker.PrayerTracker
import com.satechdev.rafeeqapp.tr
import com.satechdev.rafeeqapp.ui.AppIcon
import com.satechdev.rafeeqapp.ui.Glyph
import com.satechdev.rafeeqapp.ui.Txt
import com.satechdev.rafeeqapp.ui.hijriShort
import com.satechdev.rafeeqapp.ui.localNumber
import com.satechdev.rafeeqapp.ui.palette
import com.satechdev.rafeeqapp.ui.reducedMotion
import java.time.LocalDate
import java.util.Collections
import kotlinx.coroutines.delay

/** Explore's cards, by their ids (the same as the iOS app's), in the order they come until they are moved. Qibla is left out: it has its own tab. */
private val exploreCatalog = mapOf(
    "quran" to R.string.quran,
    "sixteenLineQuran" to R.string.sixteenLineQuran,
    "dailyPrayerLabel" to R.string.dailyPrayerLabel,
    "homeCalendar" to R.string.homeCalendar,
    "homeAllahsNames" to R.string.asmaulhusna,
    "prayerTimes" to R.string.prayerTimes,
    "homeAyahPicture" to R.string.homeAyahPicture,
    "ramadan" to R.string.ramadan,
    "tasbih" to R.string.tasbih,
    "prayerTracker" to R.string.prayerTracker,
    "fastTracker" to R.string.fastTracker,
)

/** Where the eleven cards go, from the start: two in the first row, then three in each. */
private fun places(width: Dp, scale: Float): List<DpRect> {
    var y = 0.dp
    return listOf(2 to 136.dp, 3 to 160.dp, 3 to 160.dp, 3 to 160.dp).flatMap { (count, height) ->
        val each = (width - HomeGap * (count - 1)) / count
        val top = y
        y += height * scale + HomeGap
        List(count) { DpRect(DpOffset((each + HomeGap) * it, top), DpSize(each, height * scale)) }
    }
}

/** The card under the finger: the order before it was lifted, where it came from, the place it is over now, and its corner. */
private class Held(val id: String, val before: List<String>, val from: Int, val grab: Offset, corner: Offset) {
    var over by mutableIntStateOf(from)
    var corner by mutableStateOf(corner)
    val order get() = before.toMutableList().also { Collections.swap(it, from, over) }
}

/**
 * Explore: what the app holds, in rows of two and three cards. Hold a card and drag it onto
 * another, and the two change places; every place keeps its size. [list] is Home's, which scrolls
 * along near its top and bottom.
 */
@Composable
internal fun ExploreGrid(date: LocalDate, list: LazyListState) {
    val nav = LocalNavigator.current
    fun open(id: String) = when (id) {
        "quran" -> nav.tab = 1
        "prayerTimes" -> nav.push(Route.PrayerTimes)
        "dailyPrayerLabel" -> nav.push(Route.Namaz())
        "homeCalendar" -> nav.push(Route.HijriCalendar)
        "homeAllahsNames" -> nav.push(Route.AsmaList)
        "homeAyahPicture" -> nav.push(Route.AyahPicture())
        "ramadan" -> nav.push(Route.Ramadan)
        "tasbih" -> nav.push(Route.Tasbih)
        "prayerTracker" -> nav.push(Route.PrayerTracker)
        "fastTracker" -> nav.push(Route.Fasting)
        else -> nav.push(Route.SixteenLineHome)
    }
    val density = LocalDensity.current
    val haptic = LocalHapticFeedback.current
    val rtl = LocalLayoutDirection.current == LayoutDirection.Rtl
    val ids = remember { exploreCatalog.keys.toList() }
    // The pictures stand up one after another the first time Explore is reached.
    var shown by rememberSaveable { mutableStateOf(false) }
    var held by remember { mutableStateOf<Held?>(null) }
    // The card held last stays over the others while it settles into its place.
    var top by remember { mutableStateOf<String?>(null) }
    var finger by remember { mutableStateOf(Offset.Zero) }
    var coordinates by remember { mutableStateOf<LayoutCoordinates?>(null) }
    BoxWithConstraints(Modifier.fillMaxWidth().onHomeScroll(.25f) { if (it) shown = true }) {
        val places = remember(maxWidth, density) { places(maxWidth, density.fontScale.coerceIn(1f, 1.4f)) }
        val width = constraints.maxWidth
        fun under(point: Offset) = with(density) { places.indexOfFirst { it.toRect().contains(point) } }
        // From the start, as the places are.
        fun Offset.fromStart() = if (rtl) Offset(width - x, y) else this
        fun move(to: Offset) {
            val card = held ?: return
            finger = to
            val at = under(to)
            if (at >= 0 && at != card.over) {
                card.over = at
                haptic.performHapticFeedback(HapticFeedbackType.SegmentTick)
            }
            // It stays within Explore, even if the finger does not.
            with(density) {
                val place = places[card.over]
                val end = Offset(width - place.width.toPx(), (places.last().bottom - place.height).toPx())
                card.corner = (to + card.grab).let { Offset(it.x.coerceIn(0f, end.x), it.y.coerceIn(0f, end.y)) }
            }
        }
        fun drop() {
            HomeLayout.arrange((held ?: return).order)
            held = null
        }
        // Near the page's top or bottom the page scrolls along, until all of Explore is seen.
        LaunchedEffect(held != null) {
            val edge = with(density) { 70.dp.toPx() }
            while (held != null) withFrameNanos {
                val at = coordinates?.takeIf { c -> c.isAttached } ?: return@withFrameNanos
                val page = generateSequence(at.parentLayoutCoordinates) { c -> c.parentLayoutCoordinates }.firstOrNull { c -> c.size.height == list.layoutInfo.viewportSize.height } ?: return@withFrameNanos
                val y = page.localPositionOf(at, finger).y
                val bottom = page.size.height - list.layoutInfo.afterContentPadding
                val start = page.localPositionOf(at, Offset.Zero).y
                val push = if (y < edge && start < 0) y - edge else if (y > bottom - edge && start + at.size.height > bottom) y - bottom + edge else 0f
                if (push != 0f) {
                    val moved = list.dispatchRawDelta((push / edge).coerceIn(-1f, 1f) * with(density) { 9.dp.toPx() })
                    if (moved != 0f) move(finger + Offset(0f, moved))
                }
            }
        }
        val order = held?.order ?: HomeLayout.arranged(ids)
        Box(
            Modifier
                .fillMaxWidth()
                .height(places.last().bottom)
                .onGloballyPositioned { coordinates = it }
                .pointerInput(places, rtl) {
                    detectDragGesturesAfterLongPress(
                        onDragStart = { point ->
                            val start = point.fromStart()
                            val from = under(start)
                            if (from >= 0) {
                                val before = HomeLayout.arranged(ids)
                                val corner = with(density) { Offset(places[from].left.toPx(), places[from].top.toPx()) }
                                finger = start
                                held = Held(before[from], before, from, corner - start, corner)
                                top = before[from]
                                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                            }
                        },
                        onDrag = { change, _ -> change.consume(); move(change.position.fromStart()) },
                        onDragEnd = ::drop,
                        onDragCancel = ::drop,
                    )
                },
        ) {
            ids.forEach { id ->
                key(id) {
                    val at = order.indexOf(id)
                    ExploreSpot(places[at], held?.takeIf { it.id == id }, Modifier.zIndex(if (top == id) 1f else 0f)) {
                        ExploreCard(
                            id, subtitle(id, date), wide = at < 2, held = held?.id == id,
                            // Letting a card go is not a tap on it.
                            shown = shown, delayMs = at * 50,
                        ) { if (held == null) open(id) }
                    }
                }
            }
        }
    }
}

/** A card in its [place]: it glides there and grows or shrinks to fit when that changes, or moves with the finger while [held]. */
@Composable
private fun ExploreSpot(place: DpRect, held: Held?, modifier: Modifier, content: @Composable () -> Unit) {
    val still = reducedMotion()
    val corner = with(LocalDensity.current) { Offset(place.left.toPx(), place.top.toPx()) }
    val at = remember { Animatable(corner, Offset.VectorConverter) }
    LaunchedEffect(corner, held) {
        if (held != null) snapshotFlow { held.corner }.collect { at.snapTo(it) }
        else if (still) at.snapTo(corner)
        else at.animateTo(corner, spring(.8f, 270f))
    }
    val width by animateDpAsState(place.width, if (still) snap() else spring(.8f, 270f), label = "width")
    val height by animateDpAsState(place.height, if (still) snap() else spring(.8f, 270f), label = "height")
    val lift by animateFloatAsState(if (held != null) 1f else 0f, if (still) snap() else spring(.75f, 400f), label = "lift")
    Box(
        modifier
            .offset { at.value.round() }
            .size(width, height)
            .graphicsLayer {
                scaleX = 1f + .05f * lift
                scaleY = scaleX
                shadowElevation = 14.dp.toPx() * lift.coerceAtLeast(0f)
                shape = RoundedCornerShape(HomeCorner)
            },
    ) { content() }
}

@Composable
private fun subtitle(id: String, date: LocalDate) = when (id) {
    "quran" -> tr(R.string.exploreSurahs, localNumber(114))
    "sixteenLineQuran" -> tr(R.string.explorePageByPage)
    "dailyPrayerLabel" -> tr(R.string.exploreStepByStep)
    "homeCalendar" -> remember(date, Settings.hijriCorrection, Settings.language) { hijriShort(Settings.hijriCorrection.hijri(date)) }
    "homeAllahsNames" -> tr(R.string.exploreNames, localNumber(99))
    "prayerTimes" -> tr(R.string.exploreFajrToIsha)
    "ramadan" -> tr(R.string.exploreSuhoorAndIftar)
    "tasbih" -> tr(R.string.exploreCountDhikr)
    "prayerTracker" -> tr(R.string.prayerOfFiveToday, localNumber(PrayerTracker.log.count(PrayerTracker.today)))
    "fastTracker" -> fastSubtitle(date)
    else -> tr(R.string.exploreMakeAndShare)
}

/** How many of Ramadan's fasts are kept, or the days to it. */
@Composable
private fun fastSubtitle(date: LocalDate): String {
    val month = remember(date, Settings.hijriCorrection) { FastTracker.ramadan }
    val today = FastTracker.today
    if (today !in month) return counted(R.plurals.fastInDays, (month.first.toEpochDay() - today.toEpochDay()).toInt())
    val (kept, of) = FastTracker.kept(month)
    return tr(R.string.fastKeptOf, localNumber(kept), localNumber(of))
}

/**
 * An Explore card's picture and colour, and where the picture stands from the card's bottom end
 * corner (below zero: past the edge, where the card crops it); [mirrored] is the same in Urdu,
 * where it stands at the left, as the pictures are not alike on both sides.
 */
private class ExploreArt(@DrawableRes val image: Int?, val end: Int, val mirrored: Int, val bottom: Int, val light: Color, val deep: Color) {
    /** The card's colour at its foot: its light one, or in the dark a deep shade of it. */
    fun tint(dark: Boolean) = if (dark) lerp(deep, Color.Black, .45f) else light

    companion object {
        fun of(id: String) = when (id) {
            "quran" -> ExploreArt(R.drawable.explore_quran, -24, -29, -20, Color(0xFFFFEFC9), Color(0xFFC8952B))
            "sixteenLineQuran" -> ExploreArt(R.drawable.explore_mushaf, -14, -32, -30, Color(0xFFDCEBFA), Color(0xFF2766A8))
            "dailyPrayerLabel" -> ExploreArt(R.drawable.explore_rug, -10, -10, -26, Color(0xFFF9DEDB), Color(0xFFB5433C))
            "homeCalendar" -> ExploreArt(R.drawable.explore_calendar, -8, -10, -24, Color(0xFFE6E3FA), Color(0xFF5A4BC0))
            // The name of Allah, from the app's own icons.
            "homeAllahsNames" -> ExploreArt(null, 8, 8, 8, Color(0xFFD9F0E4), Color(0xFF1D7A5A))
            "prayerTimes" -> ExploreArt(R.drawable.explore_mosque, -16, -50, -16, Color(0xFFFDE3CC), Color(0xFFE0823A))
            "ramadan" -> ExploreArt(R.drawable.explore_lantern, -10, -10, -22, Color(0xFFF6DDEC), Color(0xFF8A3F7C))
            "tasbih" -> ExploreArt(R.drawable.explore_tasbih, 6, 6, -20, Color(0xFFE8EBCF), Color(0xFF6E7A24))
            "prayerTracker" -> ExploreArt(R.drawable.explore_slabs, -14, -14, -14, Color(0xFFD5EBE4), Color(0xFF0E6656))
            "fastTracker" -> ExploreArt(R.drawable.explore_lanterns, -2, -2, -4, Color(0xFFDCE4F8), Color(0xFF24407F))
            else -> ExploreArt(R.drawable.explore_picture, -12, -23, -26, Color(0xFFD8EFF3), Color(0xFF1D7F93))
        }
    }
}

/**
 * An Explore card: its name and a line on it, over a white that fades down into the card's own
 * light colour, with its picture standing at the end. Under a finger the colour rises, the card
 * gives and the picture leans out of it.
 */
@Composable
private fun ExploreCard(id: String, subtitle: String, wide: Boolean, held: Boolean, shown: Boolean, delayMs: Int, onClick: () -> Unit) {
    val dark = palette.dark
    val rtl = Settings.language.rtl
    val still = reducedMotion()
    val haptic = LocalHapticFeedback.current
    val art = remember(id) { ExploreArt.of(id) }
    val tint = art.tint(dark)
    val card = homeCardColor
    val source = remember { MutableInteractionSource() }
    val pressed = source.collectIsPressedAsState().value && !held
    // Held a moment after a quick tap, so every tap is seen.
    var down by remember { mutableStateOf(false) }
    var since by remember { mutableLongStateOf(0L) }
    LaunchedEffect(pressed) {
        if (pressed) {
            since = System.currentTimeMillis()
            down = true
            haptic.performHapticFeedback(HapticFeedbackType.VirtualKey)
        } else if (down) {
            delay((130 - (System.currentTimeMillis() - since)).coerceAtLeast(0))
            down = false
        }
    }
    val spring = if (down) spring<Float>(.75f, 800f) else spring(.52f, 230f)
    val press by animateFloatAsState(if (down) 1f else 0f, spring, label = "press")
    // Each picture waits its turn.
    var turn by remember { mutableStateOf(shown || still) }
    LaunchedEffect(shown) { if (shown && !turn) { delay(delayMs.toLong()); turn = true } }
    val standing by animateFloatAsState(if (turn) 1f else 0f, if (still) tween(0) else spring(.62f, 130f), label = "standing")
    Box(
        Modifier
            .fillMaxSize()
            .graphicsLayer {
                val s = if (still) 1f else 1f - .05f * press
                scaleX = s
                scaleY = s
            }
            .clip(RoundedCornerShape(HomeCorner))
            .background(card)
            .drawBehind {
                drawRect(Brush.verticalGradient(.3f to tint.copy(alpha = 0f), 1f to tint))
                // The colour rises under the finger.
                val risen = press.coerceIn(0f, 1f)
                if (risen > 0f) drawRect(Brush.verticalGradient(listOf(tint.copy(alpha = .55f), tint)), alpha = risen)
            }
            .clickable(source, indication = null, role = Role.Button, onClick = onClick),
    ) {
        Box(
            Modifier.matchParentSize().wrapContentSize(Alignment.BottomEnd, unbounded = true)
                .offset(x = -(if (rtl) art.mirrored else art.end).dp, y = -art.bottom.dp)
                .graphicsLayer {
                    val lean = if (still) 0f else press
                    transformOrigin = TransformOrigin(.5f, 1f)
                    val s = (1f + .12f * lean) * (.7f + .3f * standing)
                    scaleX = s
                    scaleY = s
                    rotationZ = (if (rtl) 5f else -5f) * lean
                    translationY = 36.dp.toPx() * (1 - standing)
                    alpha = standing.coerceIn(0f, 1f)
                },
        ) {
            if (art.image != null) Image(painterResource(art.image), null) else AppIcon(Glyph.AllahSolid, art.deep, 72.dp)
        }
        Column(Modifier.padding(start = if (wide) 16.dp else 14.dp, top = 14.dp, end = 8.dp)) {
            Txt(tr(exploreCatalog.getValue(id)), homeStyle(16, 18, homeInk, FontWeight.SemiBold), maxLines = 1, autoSize = true)
            Spacer(Modifier.height(2.dp))
            Txt(subtitle, homeStyle(14, 15, homeSoft), maxLines = 1, autoSize = true)
        }
    }
}
