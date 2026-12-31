package com.satechdev.rafeeqapp.screens

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDirection
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import com.satechdev.rafeeqapp.LocalNavigator
import com.satechdev.rafeeqapp.R
import com.satechdev.rafeeqapp.StatusBarOnDark
import com.satechdev.rafeeqapp.data.AppLanguage
import com.satechdev.rafeeqapp.data.Settings
import com.satechdev.rafeeqapp.data.prayer.TimeFormat
import com.satechdev.rafeeqapp.data.prayer.formatTime
import com.satechdev.rafeeqapp.tr
import com.satechdev.rafeeqapp.ui.AppFonts
import com.satechdev.rafeeqapp.ui.AppIcon
import com.satechdev.rafeeqapp.ui.Glyph
import com.satechdev.rafeeqapp.ui.Sheets
import com.satechdev.rafeeqapp.ui.Txt
import com.satechdev.rafeeqapp.ui.hijriMonth
import com.satechdev.rafeeqapp.ui.localNumber
import com.satechdev.rafeeqapp.ui.palette
import com.satechdev.rafeeqapp.ui.pressable
import com.satechdev.rafeeqapp.ui.reducedMotion
import com.satechdev.rafeeqapp.ui.style
import java.time.Duration
import java.time.LocalDate
import java.time.LocalDateTime
import kotlin.math.PI
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/** The page's own widest, in the middle of a wide screen. */
private val Widest = 620.dp

/**
 * Ramadan's page, there the whole year: the coming one first (or the one that is on, at today),
 * and any other, past or to come, from the years at its top. Over a dusk with its lanterns: a day
 * from suhoor to iftar, then all its days with their times, the duas, and the Hijri correction. A
 * tap on a day brings it to the top. RamadanMotion is how it moves.
 */
@Composable
fun RamadanScreen() {
    var now by remember { mutableStateOf(LocalDateTime.now()) }
    // On the minute, so the sun of today's fast moves on while the page is open.
    LaunchedEffect(Unit) {
        while (true) {
            delay(60_000 - System.currentTimeMillis() % 60_000)
            now = LocalDateTime.now()
        }
    }
    RamadanPage(now)
}

@Composable
internal fun RamadanPage(now: LocalDateTime) {
    val nav = LocalNavigator.current
    val scope = rememberCoroutineScope()
    val still = reducedMotion()
    val haptic = LocalHapticFeedback.current
    val today = now.toLocalDate()
    val correction = Settings.hijriCorrection
    val coming = remember(today, correction) { RamadanMonth.coming(today, correction) }
    // Nothing chosen (0) is the coming year, and its day that is today or its first.
    var chosenYear by rememberSaveable { mutableIntStateOf(0) }
    var chosenDay by rememberSaveable { mutableIntStateOf(0) }
    val year = if (chosenYear == 0) coming else chosenYear
    val month = remember(year, correction) { RamadanMonth(year, correction) }
    val days = remember(month, Settings.location, Settings.calcMethod, Settings.asrMethod, Settings.highLatitude) { month.days() }
    val on = today in month
    val day = days.getOrNull(chosenDay - 1) ?: days.firstOrNull { it.date == today } ?: days.first()
    val words = remember(Settings.language) { DateWords(Settings.language) }
    val list = rememberLazyListState()
    val motion = rememberRamadanMotion(list)
    fun choose(to: Int) {
        if (to == year) return
        haptic.performHapticFeedback(HapticFeedbackType.SegmentTick)
        chosenYear = to
        chosenDay = 0
    }

    // The bar over the page is clear on the sky, and has the card's own sky and a title once it is gone.
    val sky = with(LocalDensity.current) { 210.dp.toPx() }
    val onSky by remember(sky) { derivedStateOf { list.firstVisibleItemIndex == 0 && list.firstVisibleItemScrollOffset < sky } }
    StatusBarOnDark(true)
    Box(Modifier.fillMaxSize().background(homePage)) {
        LazyColumn(
            Modifier.fillMaxSize(), state = list, horizontalAlignment = Alignment.CenterHorizontally,
            contentPadding = PaddingValues(bottom = 28.dp + WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()),
        ) {
            item(key = "top") {
                RamadanTop(month, words, year, motion, ::choose, { showRamadanYears(year, coming, on, words, ::choose) }) {
                    DayCard(day, now, words, motion)
                }
            }
            item(key = "names") { Row(Modifier.page().padding(top = HomeGap)) { TableHead() } }
            itemsIndexed(days, key = { i, _ -> i }) { i, it ->
                Box(Modifier.page().background(homeCardColor)) {
                    // The first of them follow the card in; the rest come as they are reached.
                    motion.Rising("day$i", wait = if (motion.open < 1f) 350 + 60 * i.coerceAtMost(10) else 0) { come ->
                        DayRow(it, words, chosen = it === day, past = on && it.date < today, come) {
                            if (it !== day) haptic.performHapticFeedback(HapticFeedbackType.SegmentTick)
                            chosenDay = i + 1
                            scope.launch { if (still) list.scrollToItem(0) else list.animateScrollToItem(0) }
                        }
                    }
                }
            }
            item(key = "odd") { Box(Modifier.page()) { OddNights() } }
            item(key = "duas") {
                Column(Modifier.page()) {
                    HomeSectionTitle(tr(R.string.ramadanDuas), top = 24.dp)
                    Duas(motion)
                    Spacer(Modifier.height(HomeGap))
                    WhiteList(inset = IconInset) {
                        row("sighting") {
                            SettingsCard(Glyph.Tune, tr(R.string.ramadanMoonSighting), tr(R.string.ramadanMoonSightingSubtitle), supporting = null) { showHijriCorrectionSheet(scope) }
                        }
                    }
                }
            }
        }
        TopBar(tr(R.string.ramadanOfYear, localNumber(year)), onSky, { day.along(now, motion) }, nav::pop)
    }
}

/** The page's column: as wide as the screen but for its sides, and no wider than reads well. */
private fun Modifier.page() = widthIn(max = Widest).fillMaxWidth().padding(horizontal = HomeSide)

@Composable
private fun TopBar(title: String, onSky: Boolean, along: () -> Float, back: () -> Unit) {
    val solid by animateFloatAsState(if (onSky) 0f else 1f, tween(if (reducedMotion()) 0 else 180), label = "bar")
    val rtl = Settings.language.rtl
    val name = tr(R.string.back)
    Row(
        Modifier.fillMaxWidth().drawBehind { if (solid > 0f) drawRect(daySky(along()), alpha = solid) }.statusBarsPadding().padding(horizontal = HomeSide, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            Modifier.size(44.dp).pressable(back, scale = .88f).background(Color.White.copy(alpha = .18f), CircleShape).semantics { contentDescription = name },
            contentAlignment = Alignment.Center,
        ) { AppIcon(Glyph.ArrowBack, Color.White, 21.dp, Modifier.graphicsLayer { scaleX = if (rtl) -1f else 1f }) }
        Txt(title, homeStyle(18, 21, Color.White, FontWeight.SemiBold), Modifier.padding(start = 12.dp).graphicsLayer { alpha = solid }, maxLines = 1)
    }
}

/** The dusk with its name, days and years, and [card] standing on its ground. */
@Composable
private fun RamadanTop(month: RamadanMonth, words: DateWords, year: Int, motion: RamadanMotion, choose: (Int) -> Unit, all: () -> Unit, card: @Composable () -> Unit) {
    var ground by remember { mutableIntStateOf(0) }
    Box(Modifier.fillMaxWidth()) {
        RamadanSky({ ground.toFloat() }, motion, Modifier.matchParentSize())
        Column(Modifier.fillMaxWidth().statusBarsPadding(), horizontalAlignment = Alignment.CenterHorizontally) {
            Spacer(Modifier.height(62.dp))
            // They stay a little behind the page and fade, clear of the bar.
            fun Modifier.leaving(from: Float) = graphicsLayer {
                val t = ease(motion.open, from, from + .4f)
                alpha = t * (1 - motion.scrolled / 130.dp.toPx()).coerceIn(0f, 1f)
                translationY = (1 - t) * 26.dp.toPx() + motion.scrolled.coerceAtMost(ground.toFloat()) * .3f
            }
            Box(Modifier.leaving(.12f)) { Titles(month, words, all) }
            Spacer(Modifier.height(14.dp))
            Box(Modifier.leaving(.2f)) { Years(year, choose) }
            Spacer(Modifier.height(96.dp))
            Box(Modifier.page().onTop { ground = it }.graphicsLayer {
                val t = ease(motion.open, .22f, .72f)
                // Its day over, it steps back as it goes under the bar.
                val away = ((motion.scrolled - DayLong.toPx()) / 190.dp.toPx()).coerceIn(0f, 1f)
                alpha = t
                // It grows from its foot as the page opens.
                transformOrigin = TransformOrigin(.5f, 1f)
                val size = (.82f + .18f * t) * (1 - .07f * away)
                scaleX = size
                scaleY = size
            }) { card() }
        }
    }
}

/** Its name and first and last days; a tap opens the list of every year. */
@Composable
private fun Titles(month: RamadanMonth, words: DateWords, onClick: () -> Unit) {
    val still = reducedMotion()
    val all = tr(R.string.ramadanEvery)
    Box(Modifier.pressable(onClick, scale = .97f).semantics { contentDescription = all }) {
        AnimatedContent(month, transitionSpec = { fadeIn(tween(if (still) 0 else 220)) togetherWith fadeOut(tween(if (still) 0 else 140)) }, contentAlignment = Alignment.Center, label = "year") { of ->
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    // As wide as the arrow after it, so the name keeps to the middle.
                    Spacer(Modifier.width(22.dp))
                    Txt(tr(R.string.ramadanOfYear, localNumber(of.year)), homeStyle(32, 35, Color.White, FontWeight.Bold), maxLines = 1)
                    Box(Modifier.width(22.dp), contentAlignment = Alignment.CenterEnd) {
                        AppIcon(Glyph.CupertinoChevronForward, Color.White.copy(alpha = .8f), 16.dp, Modifier.graphicsLayer { rotationZ = 90f })
                    }
                }
                Txt(words.span(of.first, of.last), homeStyle(16, 17, Color.White.copy(alpha = .92f)), maxLines = 1)
            }
        }
    }
}

/** The years side by side, the chosen one in the middle. */
@Composable
private fun Years(year: Int, choose: (Int) -> Unit) {
    val still = reducedMotion()
    val years = RamadanMonth.YEARS
    val list = rememberLazyListState(year - years.first)
    LaunchedEffect(year) {
        val to = year - years.first
        // Far off, it goes there at once.
        if (still || kotlin.math.abs(list.firstVisibleItemIndex - to) > 12) list.scrollToItem(to) else list.animateScrollToItem(to)
    }
    BoxWithConstraints(Modifier.fillMaxWidth()) {
        val pill = 64.dp * LocalDensity.current.fontScale.coerceIn(1f, 1.4f)
        LazyRow(state = list, contentPadding = PaddingValues(horizontal = (maxWidth - pill) / 2), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            items(years.count(), key = { it }) { i ->
                val of = years.first + i
                val chosen = of == year
                val fill by animateColorAsState(if (chosen) Color.White else Color.White.copy(alpha = .17f), tween(if (still) 0 else 200), label = "pill")
                val ink by animateColorAsState(if (chosen) Color(0xFF2B1450) else Color.White, tween(if (still) 0 else 200), label = "ink")
                // Tall enough for a finger, the pill itself a little less.
                Box(Modifier.width(pill).heightIn(min = 44.dp).pressable({ choose(of) }, scale = .94f).semantics { selected = chosen }, contentAlignment = Alignment.Center) {
                    Box(Modifier.fillMaxWidth().heightIn(min = 36.dp).background(fill, CircleShape), contentAlignment = Alignment.Center) {
                        Txt(localNumber(of), style(15.sp, ink, FontWeight.SemiBold, family = AppFonts.sans, lineHeight = 1.3f).merge(tabularFigures), maxLines = 1)
                    }
                }
            }
        }
    }
}

/** How far the page is scrolled while the card's day passes. */
internal val DayLong = 230.dp

/** How much of the day's fast is over [now]; 0 on another day. */
private fun RamadanDay.gone(now: LocalDateTime): Float =
    if (suhoor == null || iftar == null || date != now.toLocalDate()) 0f
    else (Duration.between(suhoor, now).toMinutes().toFloat() / Duration.between(suhoor, iftar).toMinutes()).coerceIn(0f, 1f)

/** Where its sun is once the page has opened: today's place, from which the scrolling takes it on. */
private fun RamadanDay.along(now: LocalDateTime, motion: RamadanMotion) = if (suhoor == null) 0f else gone(now).let { it + (1 - it) * motion.passed }

/** The card's sky at suhoor, at noon and at iftar; its writing is read on all of them. */
private val daySkies = listOf(
    listOf(Color(0xFF231650), Color(0xFF5E3580), Color(0xFFA85A7A)),
    listOf(Color(0xFF17457E), Color(0xFF2C67A6), Color(0xFF3F78A8)),
    listOf(Color(0xFF2A1650), Color(0xFF8A3A5E), Color(0xFFB85C38)),
)

/** The sky with the sun at [t] of its way. */
private fun daySky(t: Float): Brush {
    val (from, to) = if (t < .5f) daySkies[0] to daySkies[1] else daySkies[1] to daySkies[2]
    return Brush.verticalGradient(from.indices.map { lerp(from[it], to[it], (if (t < .5f) t else t - .5f) * 2) })
}

/**
 * A day of Ramadan from suhoor to iftar: the night's moon, the two times, and the sun between
 * them, today's where it is now. As the page goes up the sun goes on to iftar, and the sky with it.
 */
@Composable
private fun DayCard(day: RamadanDay, now: LocalDateTime, words: DateWords, motion: RamadanMotion) {
    val nav = LocalNavigator.current
    val still = reducedMotion()
    val rtl = Settings.language.rtl
    val suhoor = day.suhoor
    val iftar = day.iftar
    val gone = day.gone(now)
    val sun by animateFloatAsState(gone, tween(if (still) 0 else 700), label = "sun")
    val phase = seenPhase(moonPhase(day.date))
    val moon by animateFloatAsState(phase, tween(if (still) 0 else 500), label = "moon")
    // Where the sun is: today's place, from which it goes on.
    val along = { (sun * ease(motion.open, .5f, 1f)).let { it + (1 - it) * motion.passed } }
    val breaking by remember(motion) { derivedStateOf { motion.passed > .5f } }
    Box(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(28.dp))
            .drawBehind {
                val t = if (suhoor == null) 0f else along()
                drawRect(daySky(t))
                val at = Offset(if (rtl) 42.dp.toPx() else size.width - 42.dp.toPx(), 42.dp.toPx())
                // Pale while the sun is up.
                scale(.6f + .4f * ease(motion.open, .45f, .9f), at) { moon(at, 22.dp.toPx(), moon, turning = moon != phase, light = 1 - .6f * sin(PI.toFloat() * t)) }
            },
    ) {
        Column(Modifier.padding(start = 20.dp, top = 15.dp, end = 20.dp, bottom = 16.dp)) {
            Txt("${localNumber(day.number)} ${hijriMonth(RamadanMonth.MONTH)}", homeStyle(23, 25, Color.White, FontWeight.Bold), Modifier.padding(end = 64.dp), maxLines = 1)
            Txt(words.weekday(day.date), homeStyle(15, 16, Color.White.copy(alpha = .85f)), Modifier.padding(end = 64.dp), maxLines = 1)
            Spacer(Modifier.height(12.dp))
            if (suhoor != null && iftar != null) {
                Row(verticalAlignment = Alignment.Bottom) {
                    CardTime(tr(R.string.filmSuhoorEnds), suhoor, lit = gone == 0f && !breaking, Alignment.Start)
                    SunWay(along, { ease(motion.open, .5f, 1f) }, rtl, Modifier.weight(1f).height(54.dp))
                    CardTime(tr(R.string.iftar), iftar, lit = gone > 0f || breaking, Alignment.End)
                }
                Spacer(Modifier.height(10.dp))
                val long = Duration.between(suhoor, iftar).toMinutes().toInt()
                val place = Settings.location?.city?.takeIf { it.isNotBlank() }
                val fast = tr(R.string.ramadanFast, localNumber(long / 60), localNumber(long % 60))
                Txt(if (place == null) fast else "$fast · $place", homeStyle(14, 16, Color.White.copy(alpha = .85f)).copy(textAlign = TextAlign.Center), Modifier.fillMaxWidth(), maxLines = 1, autoSize = true)
            } else {
                Row(
                    Modifier.fillMaxWidth().pressable({ showLocationSheet(nav) }).background(Color.White.copy(alpha = .16f), RoundedCornerShape(18.dp)).padding(horizontal = 16.dp, vertical = 13.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    AppIcon(Glyph.Location, Color.White, 19.dp)
                    Spacer(Modifier.width(12.dp))
                    Txt(tr(R.string.ramadanNoLocation), homeStyle(16, 17, Color.White, FontWeight.Medium))
                }
            }
        }
    }
}

@Composable
private fun CardTime(name: String, at: LocalDateTime, lit: Boolean, side: Alignment.Horizontal) {
    val seen by animateFloatAsState(if (lit) 1f else .66f, tween(if (reducedMotion()) 0 else 300), label = "lit")
    val (time, half) = at.written()
    Column(Modifier.graphicsLayer { alpha = seen }, horizontalAlignment = side) {
        Txt(name, homeStyle(14, 17, Color.White, FontWeight.Medium), maxLines = 1)
        // A time is read from the left in Urdu too: its AM or PM stays after it.
        BasicText(
            buildAnnotatedString {
                append(time)
                if (half.isNotEmpty()) withStyle(SpanStyle(fontSize = 12.5.sp, letterSpacing = 0.sp)) { append(" $half") }
            },
            style = style(26.sp, Color.White, FontWeight.Bold, family = AppFonts.sans, lineHeight = 1.2f).merge(tabularFigures).copy(letterSpacing = (-.7).sp, textDirection = TextDirection.Ltr), maxLines = 1,
        )
    }
}

/** "05:27" and "AM", or the whole time and nothing with the 24 hour clock. */
private fun LocalDateTime.written(): Pair<String, String> =
    formatTime(this, Settings.timeFormat, AppLanguage.English).let { it.substringBefore(' ') to it.substringAfter(' ', "") }

/** The sun's way from suhoor to iftar, [gone] of it behind; it is [laid] dot by dot. */
@Composable
private fun SunWay(gone: () -> Float, laid: () -> Float, rtl: Boolean, modifier: Modifier) = Canvas(modifier) {
    val side = 18.dp.toPx()
    fun at(t: Float): Offset {
        val x = side + t * (size.width - 2 * side)
        return Offset(if (rtl) size.width - x else x, 40.dp.toPx() - 34.dp.toPx() * 4 * t * (1 - t))
    }
    val t = gone()
    // Those behind the sun stay lit.
    for (i in 0..(18 * laid()).roundToInt()) (i / 18f).let { drawCircle(Color.White.copy(alpha = if (it < t) .95f else .5f), (if (it < t) 1.5f else 1f).dp.toPx(), at(it)) }
    val sun = at(t)
    glow(sun, 19.dp.toPx(), Color(0xFFFFE7AE).copy(alpha = .75f))
    drawCircle(Color(0xFFFFEFC4), 7.5.dp.toPx(), sun)
}

// ---------- The days ----------

/** The width of a column of times. */
private val TimeWide: Dp @Composable get() = 66.dp * LocalDensity.current.fontScale.coerceIn(1f, 1.5f)
private val NumberWide: Dp @Composable get() = 32.dp * LocalDensity.current.fontScale.coerceIn(1f, 1.5f)

@Composable
private fun TableHead() {
    val text = homeStyle(13, 15, homeSoft)
    Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(topStart = HomeCorner, topEnd = HomeCorner)).background(homeCardColor).padding(start = 22.dp, top = 12.dp, end = 22.dp, bottom = 4.dp)) {
        Txt(tr(R.string.filmDay), text, Modifier.weight(1f), maxLines = 1)
        Txt(tr(R.string.suhoor), text.copy(textAlign = TextAlign.End), Modifier.width(TimeWide), maxLines = 1)
        Txt(tr(R.string.iftar), text.copy(textAlign = TextAlign.End), Modifier.width(TimeWide), maxLines = 1)
    }
}

@Composable
private fun DayRow(day: RamadanDay, words: DateWords, chosen: Boolean, past: Boolean, come: () -> Float, onClick: () -> Unit) {
    val p = palette
    val still = reducedMotion()
    val fill by animateColorAsState(p.accent.copy(alpha = if (chosen) .12f else 0f), tween(if (still) 0 else 200), label = "row")
    val figures = style(16.sp, homeInk, FontWeight.Medium, family = AppFonts.sans, lineHeight = 1.3f).merge(tabularFigures).copy(textAlign = if (Settings.language.rtl) TextAlign.Left else TextAlign.Right)
    Row(
        Modifier.fillMaxWidth().padding(horizontal = 8.dp).pressable(onClick, scale = .985f).semantics { selected = chosen }
            .background(fill, RoundedCornerShape(14.dp)).heightIn(min = 44.dp).padding(horizontal = 14.dp)
            .graphicsLayer { alpha = if (past && !chosen) .5f else 1f },
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Txt(localNumber(day.number), figures.copy(color = p.accent, fontWeight = FontWeight.Bold, textAlign = if (Settings.language.rtl) TextAlign.Right else TextAlign.Left), Modifier.width(NumberWide), maxLines = 1)
        Row(Modifier.weight(1f), verticalAlignment = Alignment.CenterVertically) {
            Txt(words.short(day.date), homeStyle(16, 17, homeInk, if (chosen) FontWeight.SemiBold else FontWeight.Normal), Modifier.weight(1f, fill = false), maxLines = 1, autoSize = true)
            if (day.afterOddNight) NightStar(Modifier.padding(start = 8.dp).graphicsLayer {
                val t = ease(come(), .3f, 1f)
                rotationZ = (1 - t) * -180
                scaleX = t
                scaleY = t
            })
        }
        listOf(day.suhoor, day.iftar).forEach { Txt(it?.written()?.first ?: "–", figures, Modifier.width(TimeWide), maxLines = 1) }
    }
}

/** The star of an odd night of the last ten. */
@Composable
private fun NightStar(modifier: Modifier = Modifier) = Canvas(modifier.size(12.dp)) { nightStar() }

/** What the stars are, at the foot of the days. */
@Composable
private fun OddNights() = Row(
    Modifier.fillMaxWidth().clip(RoundedCornerShape(bottomStart = HomeCorner, bottomEnd = HomeCorner)).background(homeCardColor).padding(start = 22.dp, top = 8.dp, end = 22.dp, bottom = 14.dp),
    verticalAlignment = Alignment.CenterVertically,
) {
    NightStar()
    Txt(tr(R.string.ramadanOddNights), homeStyle(14, 15, homeSoft), Modifier.padding(start = 8.dp))
}

// ---------- The duas ----------

@Composable
private fun Duas(motion: RamadanMotion) {
    Column(Modifier.homeCard()) {
        Dua(motion, tr(R.string.ramadanAtSuhoor), RamadanDuas.SUHOOR, tr(R.string.filmSuhoorMeaning), tr(R.string.ramadanScholars))
        Dua(motion, tr(R.string.ramadanAtIftar), RamadanDuas.IFTAR, tr(R.string.filmIftarMeaning).replace('\n', ' '), tr(R.string.ramadanAbuDawud, localNumber(2357)), line = true)
        Dua(motion, tr(R.string.ramadanAtIftarOther), RamadanDuas.IFTAR_OTHER, tr(R.string.ramadanOtherMeaning), tr(R.string.ramadanAbuDawud, localNumber(2358)), line = true)
    }
}

/** What is said, told in its turn: its time, then its words and what they mean gathering out of dust, and where they are from. */
@Composable
private fun Dua(motion: RamadanMotion, title: String, arabic: String, meaning: String, source: String, line: Boolean = false) = motion.Told(arabic) { told ->
    val middle = TextStyle(textAlign = TextAlign.Center)
    val edge = homeLine
    val rtl = Settings.language.rtl
    Column(
        Modifier.fillMaxWidth().drawBehind { if (line) drawRect(edge, size = size.copy(height = 1.dp.toPx())) }.padding(start = 16.dp, top = 15.dp, end = 16.dp, bottom = 15.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Txt(title, homeStyle(14, 17, palette.accent, FontWeight.SemiBold).merge(middle))
        Spacer(Modifier.height(4.dp))
        val ink = if (palette.dark) Color(0xFFF0DFB4) else Color(0xFF0A4A45)
        OutOfDust(told, wait = 0f, ink) {
            Column(Modifier.fillMaxWidth()) {
                arabic.split('\n').forEach { words ->
                    BasicText(
                        // The Arabic font's own space is so narrow that words touch.
                        buildAnnotatedString { words.forEach { if (it == ' ') withStyle(SpanStyle(letterSpacing = .14.em)) { append(it) } else append(it) } },
                        Modifier.fillMaxWidth(),
                        style(27.sp, ink, family = AppFonts.khatt, lineHeight = 1.85f).copy(textAlign = TextAlign.Center, textDirection = TextDirection.Rtl),
                    )
                }
            }
        }
        Spacer(Modifier.height(4.dp))
        OutOfDust(told, wait = .3f, homeInk) {
            Txt(meaning, homeStyle(15, 17, homeInk).merge(middle).copy(lineHeight = if (rtl) 1.6.em else 1.35.em), Modifier.fillMaxWidth())
        }
        Spacer(Modifier.height(4.dp))
        Txt(source, homeStyle(13, 15, homeSoft).merge(middle), Modifier.toldAt(told, .6f, .85f))
    }
}

// ---------- Every year ----------

/** Every Ramadan with its days, open at the chosen one. */
private fun showRamadanYears(year: Int, coming: Int, on: Boolean, words: DateWords, choose: (Int) -> Unit) = Sheets.show {
    val correction = Settings.hijriCorrection
    val years = RamadanMonth.YEARS
    val list = rememberLazyListState((year - years.first - 3).coerceAtLeast(0))
    Txt(tr(R.string.ramadanEvery), homeStyle(21, 24, homeInk, FontWeight.Bold).copy(textAlign = TextAlign.Center), Modifier.fillMaxWidth())
    Spacer(Modifier.height(14.dp))
    LazyColumn(Modifier.fillMaxWidth().height((LocalConfiguration.current.screenHeightDp * .56f).dp).clip(RoundedCornerShape(HomeCorner)).background(homeCardColor), state = list) {
        items(years.count(), key = { it }) { i ->
            val of = years.first + i
            val month = remember(of) { RamadanMonth(of, correction) }
            val past = of < coming
            val line = homeLine
            Row(
                Modifier.fillMaxWidth().drawBehind { if (i > 0) drawRect(line, size = size.copy(height = 1.dp.toPx())) }
                    .background(palette.accent.copy(alpha = if (of == year) .12f else 0f))
                    .pressable({ Sheets.close(); choose(of) }).semantics { selected = of == year }
                    .heightIn(min = 56.dp).padding(horizontal = 16.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Txt(localNumber(of), style(18.sp, if (past) homeSoft else palette.accent, FontWeight.Bold, family = AppFonts.sans, lineHeight = 1.3f).merge(tabularFigures), Modifier.width(NumberWide * 1.8f), maxLines = 1)
                Txt(words.span(month.first, month.last), homeStyle(15, 16, if (past) homeSoft else homeInk), Modifier.weight(1f), maxLines = 1, autoSize = true)
                if (of == coming) {
                    val tag = if (on && of == year) R.string.homeNow else R.string.ramadanComing
                    Txt(tr(tag).replaceFirstChar(Char::uppercase), homeStyle(13, 15, palette.checkForeground, FontWeight.SemiBold), Modifier.padding(start = 8.dp).background(palette.accent, CircleShape).padding(horizontal = 11.dp, vertical = 3.dp), maxLines = 1)
                }
            }
        }
    }
}
