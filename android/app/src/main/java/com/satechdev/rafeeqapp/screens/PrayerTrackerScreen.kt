package com.satechdev.rafeeqapp.screens

import android.content.res.Resources
import android.text.format.DateFormat
import android.view.TextureView
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.compose.LifecycleResumeEffect
import com.satechdev.rafeeqapp.LocalNavigator
import com.satechdev.rafeeqapp.LocalStrings
import com.satechdev.rafeeqapp.R
import com.satechdev.rafeeqapp.Route
import com.satechdev.rafeeqapp.Toast
import com.satechdev.rafeeqapp.data.Haptics
import com.satechdev.rafeeqapp.data.Settings
import com.satechdev.rafeeqapp.data.prayer.formatTime
import com.satechdev.rafeeqapp.data.prayertracker.MarkedPrayer
import com.satechdev.rafeeqapp.data.prayertracker.PrayerTracker
import com.satechdev.rafeeqapp.screens.slabs.SlabFace
import com.satechdev.rafeeqapp.screens.slabs.SlabPlace
import com.satechdev.rafeeqapp.screens.slabs.SlabStage
import com.satechdev.rafeeqapp.tr
import com.satechdev.rafeeqapp.ui.Glyph
import com.satechdev.rafeeqapp.ui.Sheets
import com.satechdev.rafeeqapp.ui.Txt
import com.satechdev.rafeeqapp.ui.localNumber
import com.satechdev.rafeeqapp.ui.palette
import com.satechdev.rafeeqapp.ui.pressable
import com.satechdev.rafeeqapp.ui.reducedMotion
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.time.format.TextStyle
import java.util.Locale
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

private const val WEEKS = 52

/** "Friday 1 January", as the app's language writes it. */
internal fun written(day: LocalDate, pattern: String): String {
    val locale = Locale.forLanguageTag(Settings.language.code)
    return DateTimeFormatter.ofPattern(DateFormat.getBestDateTimePattern(locale, pattern), locale).format(day)
}

private fun timeOf(prayer: MarkedPrayer, day: LocalDate) = formatTime(PrayerTracker.at(prayer, day), Settings.timeFormat, Settings.language)

private fun faces(day: LocalDate, strings: Resources, other: Boolean = false) = MarkedPrayer.entries.map {
    val time = if (Settings.location == null) "" else timeOf(it, day)
    SlabFace(it.ordinal, strings.getString(PrayerTracker.label(it, day)), time, PrayerTracker.log.has(it, day) != other, Settings.language.rtl)
}

/**
 * The day's five prayers as marble slabs on a wall: a tap turns one to its green side, prayed.
 * Under them the weeks, a day's bars each; a tap on a day brings its slabs up.
 */
@Composable
fun PrayerTrackerScreen() {
    val nav = LocalNavigator.current
    val context = LocalContext.current
    val strings = LocalStrings.current
    val density = LocalDensity.current.density
    val scope = rememberCoroutineScope()
    val tap = LocalHapticFeedback.current
    val still = reducedMotion()
    val dark = palette.dark
    val ink = if (dark) Color.White else Color(0xFF12332D)
    val stage = remember { SlabStage(context) }
    val feel = remember { TasbihFeel(context) { Haptics.onFirstRun } }
    var today by remember { mutableStateOf(PrayerTracker.today) }
    var epoch by rememberSaveable { mutableStateOf(today.toEpochDay()) }
    val day = LocalDate.ofEpochDay(epoch)
    var shown by remember { mutableStateOf(false) }
    // A phone that cannot draw the slabs gets plain ones.
    var plain by remember { mutableStateOf(false) }
    // All five have just been prayed: a word in place of the count.
    var blessed by remember { mutableStateOf(false) }
    var page by remember { mutableStateOf<LayoutCoordinates?>(null) }
    var place by remember { mutableStateOf<SlabPlace?>(null) }

    fun turnDay() {
        val now = PrayerTracker.today
        if (now == today) return
        if (day == today) epoch = now.toEpochDay()
        today = now
    }
    fun choose(its: LocalDate) {
        if (its == day) return
        tap.performHapticFeedback(HapticFeedbackType.SegmentTick)
        epoch = its.toEpochDay()
        blessed = false
    }
    fun mark(prayer: MarkedPrayer) {
        val prayed = PrayerTracker.log.has(prayer, day)
        if (!prayed && !PrayerTracker.open(prayer, day)) {
            stage.rock(prayer.ordinal)
            feel.takenBack()
            Toast.show(strings.getString(R.string.prayerNotYet, strings.getString(PrayerTracker.label(prayer, day)), timeOf(prayer, day)))
            return
        }
        blessed = false
        PrayerTracker.set(prayer, day, !prayed)
        if (PrayerTracker.log.count(day) < 5) return
        scope.launch {
            delay(if (still) 100 else 620)
            if (PrayerTracker.log.count(day) < 5 || LocalDate.ofEpochDay(epoch) != day) return@launch
            if (!still) stage.sweep()
            feel.ended(round = true)
            blessed = true
            delay(4_000)
            blessed = false
        }
    }

    DisposableEffect(Unit) {
        stage.onReady = { shown = true }
        stage.onLand = feel::slab
        stage.onFail = { plain = true }
        onDispose { stage.close(); feel.close() }
    }
    LifecycleResumeEffect(still) {
        stage.lively(!still)
        turnDay()
        onPauseOrDispose { stage.lively(false) }
    }
    // The day turns at Fajr, even with the page left open.
    LaunchedEffect(Unit) { while (true) { delay(20_000); turnDay() } }
    LaunchedEffect(dark) { stage.dim(dark) }
    val before = remember { arrayOf(day) }
    LaunchedEffect(day, PrayerTracker.log, strings, Settings.timeFormat, Settings.location) {
        stage.show(faces(day, strings), wave = before[0] != day, turning = !still)
        stage.ready(faces(day, strings, other = true))
        before[0] = day
    }

    Box(Modifier.fillMaxSize().background(if (dark) Color(0xFF1B201F) else Color(0xFFC9C8C4)).onGloballyPositioned { page = it }) {
        val up by animateFloatAsState(if (shown) 1f else 0f, tween(200), label = "up")
        AndroidView({ TextureView(it).apply { isOpaque = false; surfaceTextureListener = stage } }, Modifier.fillMaxSize().graphicsLayer { alpha = up })
        Column(Modifier.fillMaxSize(), horizontalAlignment = Alignment.CenterHorizontally) {
            AppBar(tr(R.string.prayerTracker), onBack = nav::pop, ground = Color.Transparent, ink = ink) {
                HomeButton(Glyph.BarChart, tr(R.string.prayerInsights)) { nav.push(Route.PrayerInsights) }
                Spacer(Modifier.width(8.dp))
                HomeButton(tr(R.string.prayerOptions), onClick = { showRest(day, today) }) {
                    Row(horizontalArrangement = Arrangement.spacedBy(3.5.dp)) { repeat(3) { Box(Modifier.size(4.dp).background(homeInk, CircleShape)) } }
                }
            }
            Head(day, blessed, ink, still)
            Box(
                Modifier.weight(1f).fillMaxWidth().onGloballyPositioned {
                    val whole = page ?: return@onGloballyPositioned
                    val area = whole.localBoundingBoxOf(it, clipBounds = false)
                    val to = SlabPlace.of(area.width / density, area.height / density, area.center.y / density)
                    if (to != place) { place = to; stage.fit(whole.size.height / density, to) }
                },
                contentAlignment = Alignment.Center,
            ) { place?.let { Buttons(it, day, plain, stage::press, ::mark) } }
            Weeks(today, day, ink, ::choose)
        }
    }
}

/** Nothing of them is seen, as the slabs are under them, unless they are [plain]. */
@Composable
private fun Buttons(place: SlabPlace, day: LocalDate, plain: Boolean, press: (Int, Boolean) -> Unit, mark: (MarkedPrayer) -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy((place.pitch - place.height).dp)) {
        MarkedPrayer.entries.forEach { prayer ->
            val touch = remember { MutableInteractionSource() }
            val pressed by touch.collectIsPressedAsState()
            LaunchedEffect(pressed) { press(prayer.ordinal, pressed) }
            val prayed = PrayerTracker.log.has(prayer, day)
            val name = "${tr(PrayerTracker.label(prayer, day))} ${timeOf(prayer, day)}"
            val state = tr(if (prayed) R.string.prayerPrayed else R.string.prayerNotPrayed)
            Box(
                Modifier.size(place.width.dp, place.height.dp).semantics { contentDescription = name; stateDescription = state; selected = prayed }
                    .clickable(touch, indication = null, role = Role.Button) { mark(prayer) },
            ) { if (plain) PlainSlab(tr(PrayerTracker.label(prayer, day)), timeOf(prayer, day), prayed) }
        }
    }
}

@Composable
private fun PlainSlab(name: String, time: String, prayed: Boolean) {
    val fill by animateColorAsState(if (prayed) Color(0xFF12604F) else Color(0xFFEFEDE8), tween(300), label = "slab")
    val ink = if (prayed) Color(0xFFF6F5F0) else Color(0xFF1C3C36)
    Row(Modifier.fillMaxSize().background(fill, RoundedCornerShape(6.dp)).padding(horizontal = 22.dp), verticalAlignment = Alignment.CenterVertically) {
        Txt(name, homeStyle(25, 28, ink, FontWeight.SemiBold), Modifier.weight(1f), maxLines = 1, autoSize = true)
        Txt(time, homeStyle(18, 18, ink).merge(tabularFigures), maxLines = 1)
    }
}

/** For a woman's days without prayer, told plainly only to whoever opens it. */
private fun showRest(day: LocalDate, today: LocalDate) = Sheets.show {
    val resting = PrayerTracker.rests(day)
    val now = day == today
    SheetHeading(Glyph.Pause, written(day, "EEEEdMMMM"))
    Txt(tr(R.string.prayerRestNote), homeStyle(16, 18, homeSoft).copy(textAlign = TextAlign.Center), Modifier.fillMaxWidth())
    Spacer(Modifier.height(20.dp))
    Pill(tr(if (resting) (if (now) R.string.prayerRestEnd else R.string.prayerRestDayOff) else if (now) R.string.prayerRest else R.string.prayerRestDay), filled = true) {
        PrayerTracker.rest(!resting, day)
        Sheets.close()
    }
    Spacer(Modifier.height(8.dp))
    Pill(tr(R.string.cancel), filled = false) { Sheets.close() }
}

@Composable
private fun Head(day: LocalDate, blessed: Boolean, ink: Color, still: Boolean) {
    val count = PrayerTracker.log.count(day)
    val words = if (count == 0 && PrayerTracker.rests(day)) tr(R.string.prayerResting) else tr(R.string.prayerOfFive, localNumber(count))
    Box(Modifier.fillMaxWidth().widthIn(max = 640.dp).height(64.dp).padding(horizontal = 18.dp), contentAlignment = Alignment.Center) {
        val seen by animateFloatAsState(if (blessed) 0f else 1f, tween(300), label = "count")
        Row(Modifier.fillMaxWidth().alpha(seen), verticalAlignment = Alignment.CenterVertically) {
            AnimatedContent(words, Modifier.weight(1f), transitionSpec = { fadeIn(tween(if (still) 0 else 200)) togetherWith fadeOut(tween(if (still) 0 else 120)) }, label = "words") {
                Txt(it, homeStyle(32, 32, ink, FontWeight.SemiBold).merge(tabularFigures), maxLines = 1, autoSize = true)
            }
            Spacer(Modifier.width(12.dp))
            Txt(written(day, "EEEEdMMMM"), homeStyle(16, 18, ink.copy(alpha = .75f)), maxLines = 1)
        }
        AnimatedVisibility(blessed, enter = fadeIn(tween(400)) + slideInVertically(tween(400)) { if (still) 0 else it / 6 }, exit = fadeOut(tween(300))) {
            Txt(tr(R.string.prayerAllFive), homeStyle(18, 20, ink, FontWeight.SemiBold).copy(textAlign = TextAlign.Center), Modifier.fillMaxWidth().semantics { liveRegion = LiveRegionMode.Polite }, maxLines = 2)
        }
    }
}

/** The weeks up to this one, side by side, the last one shown first. */
@Composable
private fun Weeks(today: LocalDate, day: LocalDate, ink: Color, choose: (LocalDate) -> Unit) {
    val pages = rememberPagerState(WEEKS - 1) { WEEKS }
    HorizontalPager(pages, Modifier.navigationBarsPadding().padding(bottom = 8.dp).widthIn(max = 640.dp).fillMaxWidth().height(74.dp)) { week ->
        Row(Modifier.fillMaxWidth().padding(horizontal = 8.dp)) {
            for (i in 0..6) Day(today.minusDays((WEEKS - 1L - week) * 7 + 6 - i), today, day, ink, choose, Modifier.weight(1f))
        }
    }
}

@Composable
private fun Day(date: LocalDate, today: LocalDate, day: LocalDate, ink: Color, choose: (LocalDate) -> Unit, modifier: Modifier) {
    val chosen = date == day
    val resting = PrayerTracker.rests(date)
    val name = if (date == today) tr(R.string.homeToday) else date.dayOfWeek.getDisplayName(TextStyle.SHORT, Locale.forLanguageTag(Settings.language.code))
    val done = tr(R.string.prayerOfFive, localNumber(PrayerTracker.log.count(date)))
    Column(
        modifier.pressable({ choose(date) }, scale = .95f).background(ink.copy(alpha = if (chosen) .09f else 0f), RoundedCornerShape(14.dp)).height(66.dp)
            .semantics(mergeDescendants = true) { contentDescription = "$name ${localNumber(date.dayOfMonth)}"; stateDescription = done; selected = chosen },
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(6.dp, Alignment.CenterVertically),
    ) {
        Txt(name, homeStyle(13, 14, ink.copy(alpha = if (chosen) 1f else .72f), if (chosen) FontWeight.SemiBold else FontWeight.Normal), maxLines = 1, autoSize = true)
        Row(horizontalArrangement = Arrangement.spacedBy(2.5.dp)) {
            MarkedPrayer.entries.forEach { prayer ->
                val prayed = PrayerTracker.log.has(prayer, date)
                val fill by animateColorAsState(if (prayed) (if (palette.dark) Color(0xFF35B598) else Color(0xFF0E7462)) else ink.copy(alpha = if (resting) 0f else .16f), tween(300), label = "bar")
                Box(Modifier.size(5.dp, 22.dp).background(fill, CircleShape).then(if (resting && !prayed) Modifier.border(1.dp, ink.copy(alpha = .3f), CircleShape) else Modifier))
            }
        }
    }
}
