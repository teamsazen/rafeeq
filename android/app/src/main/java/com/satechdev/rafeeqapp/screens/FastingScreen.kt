package com.satechdev.rafeeqapp.screens

import android.view.TextureView
import androidx.annotation.PluralsRes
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
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.absoluteOffset
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.listSaver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.AbsoluteAlignment
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalConfiguration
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
import com.satechdev.rafeeqapp.BarsOver
import com.satechdev.rafeeqapp.LocalNavigator
import com.satechdev.rafeeqapp.LocalStrings
import com.satechdev.rafeeqapp.R
import com.satechdev.rafeeqapp.Route
import com.satechdev.rafeeqapp.data.Haptics
import com.satechdev.rafeeqapp.data.Settings
import com.satechdev.rafeeqapp.data.fasting.Fast
import com.satechdev.rafeeqapp.data.fasting.FastMonth
import com.satechdev.rafeeqapp.data.fasting.FastTracker
import com.satechdev.rafeeqapp.screens.lanterns.LanternPlace
import com.satechdev.rafeeqapp.screens.lanterns.LanternStage
import com.satechdev.rafeeqapp.screens.lanterns.LanternState
import com.satechdev.rafeeqapp.tr
import com.satechdev.rafeeqapp.ui.AppIcon
import com.satechdev.rafeeqapp.ui.Glyph
import com.satechdev.rafeeqapp.ui.LocalPalette
import com.satechdev.rafeeqapp.ui.Palette
import com.satechdev.rafeeqapp.ui.Sheets
import com.satechdev.rafeeqapp.ui.Txt
import com.satechdev.rafeeqapp.ui.hijriMonth
import com.satechdev.rafeeqapp.ui.localNumber
import com.satechdev.rafeeqapp.ui.palette
import com.satechdev.rafeeqapp.ui.pressable
import com.satechdev.rafeeqapp.ui.reducedMotion
import java.time.LocalDate
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/** "1 fast", "12 fasts". */
@Composable
internal fun counted(@PluralsRes words: Int, n: Int): String = LocalStrings.current.getQuantityString(words, n, localNumber(n))

@Composable
private fun nameOf(month: FastMonth) = if (month.isRamadan) tr(R.string.ramadanOfYear, localNumber(month.year)) else "${hijriMonth(month.month)} ${localNumber(month.year)}"

private fun until(day: LocalDate, from: LocalDate) = (day.toEpochDay() - from.toEpochDay()).toInt()

/** Whether the lantern of [day] burns. */
private fun lit(day: LocalDate, month: FastMonth) = FastTracker.log[day].let { if (month.isRamadan) it == Fast.Ramadan else it != null && it != Fast.Missed }

/**
 * A Hijri month's lanterns, one for each day of it: a fast kept lights its own. A tap on a lantern
 * brings up its day, and the card under them asks about it: in Ramadan whether it was fasted, in
 * any other month about a fast of one's own. Those to be made up are counted down the whole year.
 */
@Composable
fun FastingScreen() = CompositionLocalProvider(LocalPalette provides Palette.Dark) {
    // Always at night, whatever the theme.
    BarsOver(true)
    val nav = LocalNavigator.current
    val context = LocalContext.current
    val density = LocalDensity.current.density
    val scope = rememberCoroutineScope()
    val tap = LocalHapticFeedback.current
    val still = reducedMotion()
    val rtl = Settings.language.rtl
    val stage = remember { LanternStage(context) }
    val feel = remember { TasbihFeel(context) { Haptics.onFirstRun } }
    var today by remember { mutableStateOf(FastTracker.today) }
    var month by rememberSaveable(stateSaver = listSaver({ listOf(it.year, it.month) }, { FastMonth.of(it[0], it[1], Settings.hijriCorrection) })) { mutableStateOf(FastTracker.month) }
    // The day whose lantern was tapped, from 1.
    var chosen by rememberSaveable { mutableStateOf<Int?>(null) }
    var shown by remember { mutableStateOf(false) }
    // A phone that cannot draw the lanterns gets plain ones.
    var plain by remember { mutableStateOf(false) }
    // The eye is at one lantern: the words over them make way.
    var close by remember { mutableStateOf(false) }
    // The whole month has just been kept: a word in place of the count.
    var blessed by remember { mutableStateOf(false) }
    var page by remember { mutableStateOf<LayoutCoordinates?>(null) }
    var place by remember { mutableStateOf<LanternPlace?>(null) }
    val on = today in month
    // The lantern whose day the card is about: the one tapped, or today's.
    val at = chosen ?: if (on) month.number(today) else null

    /** A new day has come, and a new month with it if the last one was being shown. */
    fun turnDay() {
        val was = today in month
        today = FastTracker.today
        if (was && today !in month) month = FastTracker.month
    }

    /** The last of the month's fasts was marked: all its lanterns swing. */
    fun bless() {
        fun whole() = month.isRamadan && FastTracker.kept(month).first == month.length
        if (!whole()) return
        scope.launch {
            delay(if (still) 200 else 2_000)
            if (!whole()) return@launch
            blessed = true
            feel.ended(round = true)
            if (!still) for (i in 0 until month.length) { stage.nudge(i, if (i % 2 == 0) .9f else -.9f); delay(22) }
            delay(5_000)
            blessed = false
        }
    }

    fun mark(day: LocalDate, fast: Fast) {
        val was = lit(day, month)
        blessed = false
        FastTracker.set(day, fast.takeIf { FastTracker.log[day] != it })
        if (day !in month || was || !lit(day, month)) { feel.touch(); return }
        if (!still && !plain) {
            stage.lookAt(month.number(day) - 1)
            scope.launch { close = true; delay(1_550); close = false }
        }
        bless()
    }

    DisposableEffect(Unit) {
        stage.onReady = { shown = true }
        stage.onLight = { if (it) feel.flame() else feel.touch() }
        stage.onFail = { plain = true }
        onDispose { stage.close(); feel.close() }
    }
    LifecycleResumeEffect(still) {
        stage.lively(!still)
        turnDay()
        onPauseOrDispose { stage.lively(false) }
    }
    LaunchedEffect(Unit) { while (true) { delay(20_000); turnDay() } }
    val before = remember { arrayOf(month) }
    LaunchedEffect(month, at, today, FastTracker.log) {
        stage.show(List(month.length) { i ->
            val day = month.day(i + 1)
            LanternState(if (lit(day, month)) LanternState.Kind.Lit else if (day > today) LanternState.Kind.ToCome else LanternState.Kind.Dark, i + 1 == at)
        }, wave = before[0] != month, moving = !still)
        before[0] = month
    }

    Box(Modifier.fillMaxSize().background(Color(0xFF0A1230)).onGloballyPositioned { page = it }) {
        val up by animateFloatAsState(if (shown) 1f else 0f, tween(200), label = "up")
        val seen by animateFloatAsState(if (close) 0f else 1f, tween(if (close) 200 else 350), label = "seen")
        AndroidView({ TextureView(it).apply { isOpaque = false; surfaceTextureListener = stage } }, Modifier.fillMaxSize().graphicsLayer { alpha = up })
        Column(Modifier.fillMaxSize(), horizontalAlignment = Alignment.CenterHorizontally) {
            Row(Modifier.fillMaxWidth().statusBarsPadding().padding(horizontal = HomeSide, vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                NightButton(Glyph.ArrowBack, tr(R.string.back), mirrored = true, onClick = nav::pop)
                Box(Modifier.weight(1f).alpha(seen), contentAlignment = Alignment.Center) {
                    Row(
                        Modifier.pressable({
                            showMonths(month, today) {
                                if (it == month) return@showMonths
                                tap.performHapticFeedback(HapticFeedbackType.SegmentTick)
                                month = it
                                chosen = null
                                blessed = false
                            }
                        }).heightIn(min = 44.dp).padding(horizontal = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Txt(nameOf(month), homeStyle(18, 21, Color.White, FontWeight.SemiBold).merge(tabularFigures), maxLines = 1)
                        Spacer(Modifier.width(4.dp))
                        AppIcon(Glyph.ArrowDown, Color.White.copy(alpha = .75f), 20.dp)
                    }
                }
                NightButton(Glyph.BarChart, tr(R.string.fastInsights)) { nav.push(Route.FastInsights) }
            }
            Head(month, today, blessed, still, Modifier.alpha(seen))
            Box(
                Modifier.weight(1f).fillMaxWidth().onGloballyPositioned {
                    val whole = page ?: return@onGloballyPositioned
                    val area = whole.localBoundingBoxOf(it, clipBounds = false)
                    place = LanternPlace(area.left / density, area.top / density, area.width / density, area.height / density, month.length)
                },
            ) { place?.let { Buttons(it.copy(count = month.length), month, today, at, plain) { n -> stage.nudge(n - 1); feel.touch(); chosen = if (n == chosen && !on) null else n } } }
            // The place is the same for a month of 29 days and one of 30.
            LaunchedEffect(place, month, rtl) {
                val its = place?.copy(count = month.length) ?: return@LaunchedEffect
                val whole = page?.size ?: return@LaunchedEffect
                stage.fit(whole.width / density, whole.height / density, its, its.top + its.height + 34, rtl)
            }
            Card(month, today, at, still, ::mark) {
                FastTracker.keepAll(month)
                bless()
            }
        }
    }
}

@Composable
internal fun NightButton(icon: Glyph, label: String, mirrored: Boolean = false, onClick: () -> Unit) {
    val flip = mirrored && Settings.language.rtl
    Box(
        Modifier.size(44.dp).pressable(onClick, scale = .88f).background(Color.White.copy(alpha = .13f), CircleShape).border(1.dp, Color.White.copy(alpha = .1f), CircleShape).semantics { contentDescription = label },
        contentAlignment = Alignment.Center,
    ) { AppIcon(icon, Color.White, 21.dp, Modifier.graphicsLayer { scaleX = if (flip) -1f else 1f }) }
}

@Composable
private fun Head(month: FastMonth, today: LocalDate, blessed: Boolean, still: Boolean, modifier: Modifier) {
    val (kept, of) = FastTracker.kept(month)
    val toGo = counted(R.plurals.fastDaysToGo, until(remember(today, Settings.hijriCorrection) { FastTracker.ramadan }.first, today).coerceAtLeast(0))
    val words = when {
        month.first > today -> toGo
        month.isRamadan -> tr(R.string.fastKeptOf, localNumber(kept), localNumber(of))
        else -> counted(R.plurals.fastsInMonth, FastTracker.log.fasted(month.first, month.last))
    }
    val rest = when {
        today !in month -> DateWords(Settings.language).span(month.first, month.last)
        month.isRamadan -> counted(R.plurals.fastDaysToEid, until(month.last, today) + 1)
        else -> toGo
    }
    Box(modifier.fillMaxWidth().widthIn(max = 640.dp).height(56.dp).padding(horizontal = 18.dp), contentAlignment = Alignment.Center) {
        val seen by animateFloatAsState(if (blessed) 0f else 1f, tween(300), label = "count")
        Row(Modifier.fillMaxWidth().alpha(seen), verticalAlignment = Alignment.CenterVertically) {
            AnimatedContent(words, Modifier.weight(1f), transitionSpec = { fadeIn(tween(if (still) 0 else 200)) togetherWith fadeOut(tween(if (still) 0 else 120)) }, label = "words") {
                Txt(it, homeStyle(28, 29, Color.White, FontWeight.SemiBold).merge(tabularFigures), maxLines = 1, autoSize = true)
            }
            Spacer(Modifier.width(10.dp))
            Txt(rest, homeStyle(15, 17, Color.White.copy(alpha = .8f)).merge(tabularFigures), maxLines = 1)
        }
        AnimatedVisibility(blessed, enter = fadeIn(tween(400)) + slideInVertically(tween(400)) { if (still) 0 else it / 6 }, exit = fadeOut(tween(300))) {
            Txt(tr(R.string.fastWholeMonth), homeStyle(18, 20, Color.White, FontWeight.SemiBold).copy(textAlign = TextAlign.Center), Modifier.fillMaxWidth().semantics { liveRegion = LiveRegionMode.Polite }, maxLines = 2)
        }
    }
}

/** Nothing of them is seen, as the lanterns are under them, unless they are [plain]. */
@Composable
private fun Buttons(place: LanternPlace, month: FastMonth, today: LocalDate, at: Int?, plain: Boolean, tap: (Int) -> Unit) {
    val names = remember(month, Settings.language) { DateWords(Settings.language).let { words -> List(month.length) { "${localNumber(it + 1)}, ${words.weekday(month.day(it + 1))}" } } }
    val kept = tr(R.string.fastKept)
    val missed = tr(R.string.fastMissed)
    val none = tr(R.string.prayerNotPrayed)
    Box(Modifier.fillMaxSize(), contentAlignment = AbsoluteAlignment.TopLeft) {
        for (n in 1..month.length) {
            val day = month.day(n)
            val burns = lit(day, month)
            LanternButton(place, n, names[n - 1], if (burns) kept else if (FastTracker.log[day] == Fast.Missed) missed else none, n == at, burns, day > today, plain, tap)
        }
    }
}

/** One by itself, so that a tap makes anew only those it changes. */
@Composable
private fun LanternButton(place: LanternPlace, n: Int, name: String, state: String, chosen: Boolean, burns: Boolean, toCome: Boolean, plain: Boolean, tap: (Int) -> Unit) {
    val (x, y) = place.hook(n - 1, Settings.language.rtl)
    Box(
        Modifier.absoluteOffset((x - place.left - place.across / 2).dp, (y - place.top + place.scale * .58f - place.down / 2).dp).size(place.across.dp, place.down.dp)
            .semantics { contentDescription = name; stateDescription = state; selected = chosen }
            .clickable(remember { MutableInteractionSource() }, indication = null, role = Role.Button) { tap(n) },
        contentAlignment = Alignment.Center,
    ) {
        if (plain) Box(
            Modifier.size((place.scale * .8f).dp).background(if (burns) Color(0xFFFFDE9E) else Color.White.copy(alpha = if (toCome) .06f else .14f), CircleShape)
                .border(2.dp, if (chosen) Color.White else Color.Transparent, CircleShape),
            contentAlignment = Alignment.Center,
        ) { Txt(localNumber(n), homeStyle(16, 16, if (burns) Color(0xFF331A08) else Color.White, FontWeight.SemiBold), maxLines = 1) }
    }
}

@Composable
private fun Card(month: FastMonth, today: LocalDate, at: Int?, still: Boolean, mark: (LocalDate, Fast) -> Unit, keepAll: () -> Unit) {
    val words = DateWords(Settings.language)
    val shape = RoundedCornerShape(32.dp)
    Column(
        Modifier.navigationBarsPadding().padding(start = HomeSide, top = 6.dp, end = HomeSide, bottom = 8.dp).widthIn(max = 520.dp).fillMaxWidth().clip(shape)
            .background(Brush.verticalGradient(listOf(Color(0xF7293962), Color(0xFA1A2448)))).border(1.dp, Color.White.copy(alpha = .14f), shape)
            .padding(start = 18.dp, top = 16.dp, end = 18.dp, bottom = 6.dp),
    ) {
        // As tall with an answer as without, so that the lanterns stay where they are.
        Box(Modifier.fillMaxWidth().heightIn(min = if (Settings.language.rtl) 134.dp else 118.dp), contentAlignment = Alignment.CenterStart) {
            AnimatedContent(at, transitionSpec = { fadeIn(tween(if (still) 0 else 200)) togetherWith fadeOut(tween(if (still) 0 else 100)) }, label = "day") { n ->
                if (n != null && n <= month.length) {
                    val day = month.day(n)
                    if (month.isRamadan) OfRamadan(day, "${tr(R.string.fastDay, localNumber(n))} · ${words.weekday(day)}", today, mark)
                    else Own(day, "${localNumber(n)} ${hijriMonth(month.month)} · ${words.weekday(day)}", today, mark)
                } else if (month.first > today) {
                    Own(today, words.weekday(today), today, mark)
                } else {
                    Column {
                        Titles(words.span(month.first, month.last), tr(R.string.fastTapLantern))
                        if (month.isRamadan && (1..month.length).any { FastTracker.log[month.day(it)] == null }) Answers { Answer(tr(R.string.fastKeptAll), false, keepAll) }
                    }
                }
            }
        }
        Box(Modifier.padding(top = 14.dp).fillMaxWidth().height(1.dp).background(Color.White.copy(alpha = .16f)))
        Row(Modifier.fillMaxWidth().height(54.dp), verticalAlignment = Alignment.CenterVertically) {
            val owed = FastTracker.log.toMakeUp
            Txt(tr(R.string.fastToMakeUp), homeStyle(16, 18, Color.White), Modifier.weight(1f), maxLines = 1, autoSize = true)
            Step("−", tr(R.string.fastOneLess), owed > 0) { FastTracker.owe(-1) }
            Txt(localNumber(owed), homeStyle(20, 20, Color.White, FontWeight.SemiBold).merge(tabularFigures).copy(textAlign = TextAlign.Center), Modifier.widthIn(min = 34.dp), maxLines = 1)
            Step("+", tr(R.string.fastOneMore), true) { FastTracker.owe(1) }
        }
    }
}

@Composable
private fun Titles(over: String, title: String) = Column(Modifier.fillMaxWidth().semantics(mergeDescendants = true) {}, verticalArrangement = Arrangement.spacedBy(if (Settings.language.rtl) 4.dp else 2.dp)) {
    Txt(over, homeStyle(15, 17, Color.White.copy(alpha = .75f)).merge(tabularFigures), maxLines = 1, autoSize = true)
    Txt(title, homeStyle(22, 24, Color.White, FontWeight.SemiBold), maxLines = 1, autoSize = true)
}

@Composable
private fun Answers(content: @Composable RowScope.() -> Unit) = Row(Modifier.padding(top = 12.dp), horizontalArrangement = Arrangement.spacedBy(8.dp), content = content)

@Composable
private fun OfRamadan(day: LocalDate, over: String, today: LocalDate, mark: (LocalDate, Fast) -> Unit) = Column {
    val fast = FastTracker.log[day]
    val now = day == today
    Titles(over, if (day > today) counted(R.plurals.fastInDays, until(day, today)) else tr(if (now) R.string.fastAreYou else R.string.fastDidYou))
    if (day <= today) Answers {
        Answer(tr(if (now) R.string.fastYes else R.string.fastYesDid), fast == Fast.Ramadan) { mark(day, Fast.Ramadan) }
        Answer(tr(if (now) R.string.fastNotToday else R.string.fastNo), fast == Fast.Missed) { mark(day, Fast.Missed) }
    }
}

/** Outside Ramadan: a fast of one's own on [day]. */
@Composable
private fun Own(day: LocalDate, over: String, today: LocalDate, mark: (LocalDate, Fast) -> Unit) = Column {
    val fast = FastTracker.log[day]
    val now = day == today
    if (FastTracker.barred(day)) return@Column Titles(over, tr(if (now) R.string.fastNoneToday else R.string.fastNoneThatDay))
    Titles(over, if (day > today) counted(R.plurals.fastInDays, until(day, today)) else tr(if (now) R.string.fastAreYou else R.string.fastDidYou))
    if (day <= today) Answers {
        Answer(tr(R.string.fastVoluntary), fast == Fast.Voluntary) { mark(day, Fast.Voluntary) }
        if (FastTracker.log.toMakeUp > 0 || fast == Fast.MadeUp) Answer(tr(R.string.fastMakingUp), fast == Fast.MadeUp) { mark(day, Fast.MadeUp) }
    }
}

@Composable
private fun RowScope.Answer(title: String, on: Boolean, onClick: () -> Unit) {
    val fill by animateColorAsState(Color.White.copy(alpha = if (on) .95f else .16f), tween(250), label = "answer")
    val ink = if (on) Color(0xFF101C40) else Color.White
    Row(
        Modifier.weight(1f).height(50.dp).pressable(onClick, scale = .96f).background(fill, CircleShape).padding(horizontal = 10.dp).semantics { selected = on },
        horizontalArrangement = Arrangement.spacedBy(6.dp, Alignment.CenterHorizontally), verticalAlignment = Alignment.CenterVertically,
    ) {
        if (on) AppIcon(Glyph.Check, ink, 18.dp)
        Txt(title, homeStyle(16, 18, ink, FontWeight.SemiBold), Modifier.weight(1f, fill = false), maxLines = 1, autoSize = true)
    }
}

@Composable
private fun Step(sign: String, label: String, on: Boolean, onClick: () -> Unit) {
    val tap = LocalHapticFeedback.current
    Box(
        Modifier.size(44.dp).pressable(if (on) ({ tap.performHapticFeedback(HapticFeedbackType.SegmentTick); onClick() }) else null).semantics { contentDescription = label },
        contentAlignment = Alignment.Center,
    ) {
        Box(Modifier.size(34.dp).alpha(if (on) 1f else .4f).background(Color.White.copy(alpha = .16f), CircleShape).drawBehind {
            val long = 13.dp.toPx()
            val thick = 2.2.dp.toPx()
            drawRoundRect(Color.White, center.copy(center.x - long / 2, center.y - thick / 2), size.copy(long, thick), androidx.compose.ui.geometry.CornerRadius(thick))
            if (sign == "+") drawRoundRect(Color.White, center.copy(center.x - thick / 2, center.y - long / 2), size.copy(thick, long), androidx.compose.ui.geometry.CornerRadius(thick))
        })
    }
}

/** The months there are to see, open at the one shown. */
private fun showMonths(month: FastMonth, today: LocalDate, choose: (FastMonth) -> Unit) = Sheets.show {
    val its = remember { FastTracker.months }
    val words = DateWords(Settings.language)
    Txt(tr(R.string.fastTracker), homeStyle(21, 24, homeInk, FontWeight.Bold).copy(textAlign = TextAlign.Center), Modifier.fillMaxWidth())
    Spacer(Modifier.height(14.dp))
    LazyColumn(
        Modifier.fillMaxWidth().height((LocalConfiguration.current.screenHeightDp * .56f).dp).clip(RoundedCornerShape(HomeCorner)).background(homeCardColor),
        state = rememberLazyListState((its.indexOf(month) - 3).coerceAtLeast(0)),
    ) {
        items(its, key = { "${it.year}-${it.month}" }) {
            val line = homeLine
            Column(
                Modifier.fillMaxWidth().drawBehind { if (it != its[0]) drawRect(line, size = size.copy(height = 1.dp.toPx())) }
                    .background(palette.accent.copy(alpha = if (it == month) .12f else 0f))
                    .pressable({ Sheets.close(); choose(it) }).semantics { selected = it == month }
                    .fillMaxWidth().padding(horizontal = 16.dp, vertical = 9.dp),
                verticalArrangement = Arrangement.spacedBy(1.dp),
            ) {
                Txt(nameOf(it), homeStyle(17, 19, if (it.isRamadan) palette.accent else homeInk, if (it.isRamadan || today in it) FontWeight.SemiBold else FontWeight.Normal).merge(tabularFigures), maxLines = 1)
                Txt(words.span(it.first, it.last), homeStyle(13, 14, homeSoft).merge(tabularFigures), maxLines = 1)
            }
        }
    }
}
