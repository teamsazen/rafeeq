package com.satechdev.rafeeqapp.screens

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import kotlinx.coroutines.launch
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.satechdev.rafeeqapp.LocalNavigator
import com.satechdev.rafeeqapp.R
import com.satechdev.rafeeqapp.data.Settings
import com.satechdev.rafeeqapp.data.hijri.HijriDate
import com.satechdev.rafeeqapp.tr
import com.satechdev.rafeeqapp.ui.AppFonts
import com.satechdev.rafeeqapp.ui.AppIcon
import com.satechdev.rafeeqapp.ui.Glyph
import com.satechdev.rafeeqapp.ui.Txt
import com.satechdev.rafeeqapp.ui.hijriMonth
import com.satechdev.rafeeqapp.ui.localNumber
import com.satechdev.rafeeqapp.ui.palette
import com.satechdev.rafeeqapp.ui.pressable
import com.satechdev.rafeeqapp.ui.reducedMotion
import com.satechdev.rafeeqapp.ui.style
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.time.format.TextStyle
import java.util.Locale
import kotlin.math.abs
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.Canvas
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics

/** A Hijri month, counted from year 0 so months compare and step simply. */
private data class HijriMonth(val year: Int, val month: Int) {
    val index get() = year * 12 + (month - 1)
    fun plus(n: Int): HijriMonth {
        val i = index + n
        return HijriMonth(i / 12, i % 12 + 1)
    }
}

/**
 * The Hijri calendar (lib/ui/hijri_calendar/hijri_calendar_screen.dart):
 * a month at a time, each day with its Gregorian date, Monday first.
 */
@Composable
fun HijriCalendarScreen() {
    val nav = LocalNavigator.current
    val p = palette
    val correction = Settings.hijriCorrection
    val today = correction.hijri(LocalDate.now())
    val todayMonth = HijriMonth(today.year, today.month)
    var shown by remember { mutableStateOf(todayMonth) }
    var selected by remember { mutableStateOf(Triple(today.year, today.month, today.day)) }
    // The corrected Hijri day falls on a different Gregorian day than the table says.
    fun gregorian(m: HijriMonth, day: Int): LocalDate = HijriDate.toGregorian(m.year, m.month, day).minusDays(correction.days)
    val rtl = Settings.language.rtl
    val swipe = with(LocalDensity.current) { 64.dp.toPx() }
    val scroll = rememberScrollState()
    val scope = rememberCoroutineScope()
    val upcoming = remember(today, correction) { upcomingDays(today, LocalDate.now()) { m, d -> gregorian(m, d) } }

    Column(Modifier.fillMaxSize().background(homePage)) {
        AppBar(tr(R.string.hijriCalendarTitle), onBack = nav::pop) {
            // The Hijri correction, here as well as in Settings: the calendar moves with it.
            HomeButton(Glyph.Tune, tr(R.string.hijriCorrection)) { showHijriCorrectionSheet(scope) }
        }
        Column(
            Modifier.fillMaxSize().widthIn(max = 620.dp).align(Alignment.CenterHorizontally)
                .verticalScroll(scroll)
                .padding(start = HomeSide, top = 6.dp, end = HomeSide)
                .navigationBarsPadding(),
        ) {
            val chosen = HijriMonth(selected.first, selected.second)
            NightCard(chosen, selected.third, gregorian(chosen, selected.third), isToday = selected == Triple(today.year, today.month, today.day))
            Spacer(Modifier.height(HomeGap))
            Column(
                Modifier.homeCard()
                    // Swipe for the next or previous month; the next one lies the way the language reads.
                    .pointerInput(rtl) {
                        var dx = 0f
                        detectHorizontalDragGestures(
                            onDragStart = { dx = 0f },
                            onDragEnd = {
                                if (abs(dx) > swipe) {
                                    val forward = if (rtl) dx > 0 else dx < 0
                                    shown = shown.plus(if (forward) 1 else -1)
                                }
                            },
                        ) { _, amount -> dx += amount }
                    }
                    .padding(start = 8.dp, top = 12.dp, end = 8.dp, bottom = 10.dp),
            ) {
                MonthHeader(
                    shown, first = gregorian(shown, 1), last = gregorian(shown, HijriDate.daysInMonth(shown.year, shown.month)), isCurrent = shown == todayMonth,
                    onPrevious = { shown = shown.plus(-1) },
                    onNext = { shown = shown.plus(1) },
                    onToday = { shown = todayMonth; selected = Triple(today.year, today.month, today.day) },
                )
                Spacer(Modifier.height(10.dp))
                WeekDays()
                val still = reducedMotion()
                AnimatedContent(
                    shown,
                    transitionSpec = {
                        val forward = targetState.index > initialState.index
                        // Later months come in from the reading end.
                        val sign = (if (forward) 1 else -1) * (if (rtl) -1 else 1)
                        if (still) fadeIn(tween(0)) togetherWith fadeOut(tween(0))
                        else (slideInHorizontally(tween(280)) { it * sign / 3 } + fadeIn(tween(280))) togetherWith
                            (slideOutHorizontally(tween(200)) { -it * sign / 3 } + fadeOut(tween(160)))
                    },
                    label = "month",
                ) { month ->
                    DayGrid(
                        firstWeekday = gregorian(month, 1).dayOfWeek,
                        days = HijriDate.daysInMonth(month.year, month.month),
                        gregorian = { gregorian(month, it) },
                        isIslamicDay = { day -> IslamicDay.entries.any { it.month == month.month && it.day == day } },
                        isToday = { month == todayMonth && it == today.day },
                        isSelected = { selected == Triple(month.year, month.month, it) },
                        onSelect = { selected = Triple(month.year, month.month, it) },
                    )
                }
            }
            if (upcoming.isNotEmpty()) {
                HomeSectionTitle(tr(R.string.calendarUpcoming), top = 24.dp)
                // Tapping one turns the calendar to its month and picks its day.
                UpcomingList(upcoming) { day ->
                    shown = day.month
                    selected = Triple(day.month.year, day.month.month, day.day)
                    scope.launch { scroll.animateScrollTo(0) }
                }
            }
            Spacer(Modifier.height(24.dp))
        }
    }
}

/** The main days of the Islamic year, by Hijri month and day. */
private enum class IslamicDay(val month: Int, val day: Int, val title: Int, val icon: Glyph) {
    NewYear(1, 1, R.string.islamicNewYear, Glyph.IslamicCalendar),
    Ashura(1, 10, R.string.ashura, Glyph.Calendar),
    RabiulAwwal(3, 12, R.string.rabiulAwwal12, Glyph.MuhammadSolid),
    // The night falls on the evening of 14 Sha'ban, as Pakistan's calendars mark it.
    ShabeBarat(8, 14, R.string.shabeBarat, Glyph.Nightlight),
    Ramadan(9, 1, R.string.ramadanBegins, Glyph.Nightlight),
    EidUlFitr(10, 1, R.string.eidUlFitr, Glyph.Mosque),
    Arafah(12, 9, R.string.dayOfArafah, Glyph.KaabaSolid),
    EidUlAdha(12, 10, R.string.eidUlAdha, Glyph.Mosque),
}

/** One of them in a given year, with the Gregorian day it falls on. */
private class UpcomingDay(val kind: IslamicDay, val month: HijriMonth, val day: Int, val date: LocalDate, val daysLeft: Long)

/** The main days of the coming year, soonest first: this Hijri year's still to come, then next year's. */
private fun upcomingDays(today: HijriDate, now: LocalDate, gregorian: (HijriMonth, Int) -> LocalDate): List<UpcomingDay> =
    listOf(today.year, today.year + 1).flatMap { year ->
        IslamicDay.entries.mapNotNull { kind ->
            val month = HijriMonth(year, kind.month)
            val date = runCatching { gregorian(month, kind.day) }.getOrNull() ?: return@mapNotNull null
            val left = java.time.temporal.ChronoUnit.DAYS.between(now, date)
            if (left < 0) null else UpcomingDay(kind, month, kind.day, date, left)
        }
    }.sortedBy { it.date }.take(IslamicDay.entries.size)

/** The coming days in a white list: each with its Hijri and Gregorian dates and how soon it is. */
@Composable
private fun UpcomingList(days: List<UpcomingDay>, onOpen: (UpcomingDay) -> Unit) {
    val language = Settings.language
    val format = DateTimeFormatter.ofPattern("EEE, d MMMM", Locale.forLanguageTag(language.code))
    WhiteList(inset = 70.dp) {
        days.forEach { day ->
            row("${day.kind}") {
                val tone = day.kind.tone
                val soon = when (day.daysLeft) {
                    0L -> tr(R.string.homeToday)
                    1L -> tr(R.string.calendarTomorrow)
                    else -> tr(R.string.calendarInDays, localNumber(day.daysLeft.toInt()))
                }
                Row(Modifier.fillMaxWidth().pressable({ onOpen(day) }).padding(start = 14.dp, top = 10.dp, end = 16.dp, bottom = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                    val dark = palette.dark
                    Box(Modifier.size(42.dp).background(if (dark) lerp(tone.deep, Color.Black, .5f) else tone.light, RoundedCornerShape(14.dp)), contentAlignment = Alignment.Center) {
                        AppIcon(day.kind.icon, if (dark) lerp(tone.deep, Color.White, .45f) else tone.deep, 22.dp)
                    }
                    Spacer(Modifier.width(14.dp))
                    Column(Modifier.weight(1f)) {
                        Txt(tr(day.kind.title), homeStyle(17, 19, homeInk, FontWeight.SemiBold), maxLines = 1)
                        Txt("${localNumber(day.day)} ${hijriMonth(day.month.month)} · ${day.date.format(format)}", homeStyle(14, 15, homeSoft), maxLines = 1)
                    }
                    Spacer(Modifier.width(10.dp))
                    Txt(soon, homeStyle(14, 15, if (day === days.first()) palette.accent else homeSoft, FontWeight.Medium), maxLines = 1)
                }
            }
        }
    }
}

private val IslamicDay.tone get() = when (this) {
    IslamicDay.NewYear, IslamicDay.RabiulAwwal -> PictureCardArt.Place
    IslamicDay.Ashura, IslamicDay.Ramadan -> PictureCardArt.Quran
    IslamicDay.ShabeBarat, IslamicDay.EidUlFitr -> PictureCardArt.Mosque
    IslamicDay.Arafah, IslamicDay.EidUlAdha -> PictureCardArt.Bell
}

/** The chosen day over that night's sky, with the moon as it will stand in it. */
@Composable
private fun NightCard(month: HijriMonth, day: Int, date: LocalDate, isToday: Boolean) {
    val locale = Locale.forLanguageTag(Settings.language.code)
    val weekday = date.format(DateTimeFormatter.ofPattern("EEEE", locale))
    val rtl = Settings.language.rtl
    val phase = moonPhase(date)
    val shown by animateFloatAsState(phase, tween(if (reducedMotion()) 0 else 500), label = "moon")
    Box(Modifier.homeCard().height(188.dp)) {
        Canvas(Modifier.fillMaxSize()) {
            drawRect(Brush.verticalGradient(0f to Color(0xFF0C1330), .7f to Color(0xFF25346A), 1f to Color(0xFF4C5490)))
            val r = 54.dp.toPx()
            stars(90, 1f) { it.y > 34.dp.toPx() && it.y < size.height - 34.dp.toPx() && if (rtl) it.x > 160.dp.toPx() else it.x < size.width - 160.dp.toPx() }
            val at = Offset(if (rtl) 82.dp.toPx() else size.width - 82.dp.toPx(), size.height * .48f)
            drawCircle(Brush.radialGradient(listOf(Color(0xFFFFEFC0).copy(alpha = .32f), Color(0xFFFFEFC0).copy(alpha = 0f)), at, r * 2.2f), r * 2.2f, at)
            moon(at, r, shown)
        }
        Column(Modifier.align(Alignment.CenterStart).padding(start = 20.dp, end = 150.dp)) {
            Txt(if (isToday) "${tr(R.string.homeToday)}${if (rtl) "، " else ", "}$weekday" else weekday, homeStyle(15, 17, Color.White.copy(alpha = .85f), FontWeight.Medium), maxLines = 1)
            Spacer(Modifier.height(4.dp))
            Txt("${localNumber(day)} ${hijriMonth(month.month)}", homeStyle(36, 34, Color.White, FontWeight.Bold), maxLines = 1, autoSize = true)
            Spacer(Modifier.height(4.dp))
            Txt("${localNumber(month.year)} · ${date.dayOfMonth} ${date.format(DateTimeFormatter.ofPattern("LLLL yyyy", locale))}", homeStyle(15, 16, Color.White.copy(alpha = .85f)), maxLines = 1, autoSize = true)
            // The main day of the year it is, if one.
            IslamicDay.entries.firstOrNull { it.month == month.month && it.day == day }?.let {
                Spacer(Modifier.height(4.dp))
                Txt(tr(it.title), homeStyle(15, 17, Color(0xFFF4CC7A), FontWeight.SemiBold), maxLines = 1, autoSize = true)
            }
        }
    }
}

/** The month shown, the Gregorian months it falls in, and arrows to the months beside it; a tap on it comes back to this month. */
@Composable
private fun MonthHeader(month: HijriMonth, first: LocalDate, last: LocalDate, isCurrent: Boolean, onPrevious: () -> Unit, onNext: () -> Unit, onToday: () -> Unit) {
    val locale = Locale.forLanguageTag(Settings.language.code)
    val name = DateTimeFormatter.ofPattern("LLLL", locale)
    val months = listOf(first, last).map { it.format(name) }.distinct().joinToString(" – ")
    Row(Modifier.fillMaxWidth().padding(start = 10.dp, end = 4.dp), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f).pressable(if (isCurrent) null else onToday, scale = .98f)) {
            Txt("${hijriMonth(month.month)} ${localNumber(month.year)}", homeStyle(20, 22, homeInk, FontWeight.Bold), maxLines = 1, autoSize = true)
            Txt(if (isCurrent) months else tr(R.string.backToToday), if (isCurrent) homeStyle(14, 15, homeSoft) else homeStyle(14, 15, palette.accent, FontWeight.Medium), maxLines = 1)
        }
        StepButton(Glyph.ChevronLeft, tr(R.string.monthBefore), onPrevious)
        Spacer(Modifier.width(8.dp))
        StepButton(Glyph.ChevronRight, tr(R.string.monthAfter), onNext)
    }
}

@Composable
private fun StepButton(icon: Glyph, label: String, onClick: () -> Unit) {
    val rtl = Settings.language.rtl
    Box(Modifier.size(40.dp).pressable(onClick, scale = .88f).background(palette.fill, CircleShape).semantics { contentDescription = label }, contentAlignment = Alignment.Center) {
        AppIcon(icon, homeInk, 23.dp, Modifier.graphicsLayer { scaleX = if (rtl) -1f else 1f })
    }
}

/** Mon to Sun, in the app's language. */
@Composable
private fun WeekDays() {
    val locale = Locale.forLanguageTag(Settings.language.code)
    Row(Modifier.fillMaxWidth()) {
        DayOfWeek.entries.forEach { day ->
            Txt(day.getDisplayName(TextStyle.SHORT, locale), homeStyle(13, 13, homeSoft).copy(textAlign = TextAlign.Center), Modifier.weight(1f), maxLines = 1)
        }
    }
    Spacer(Modifier.height(4.dp))
}

@Composable
private fun DayGrid(
    firstWeekday: DayOfWeek,
    days: Int,
    gregorian: (Int) -> LocalDate,
    isIslamicDay: (Int) -> Boolean,
    isToday: (Int) -> Boolean,
    isSelected: (Int) -> Boolean,
    onSelect: (Int) -> Unit,
) {
    val offset = firstWeekday.value - 1
    val rows = (offset + days + 6) / 7
    Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
        for (r in 0 until rows) {
            Row(horizontalArrangement = Arrangement.spacedBy(3.dp)) {
                for (c in 0 until 7) {
                    val day = r * 7 + c - offset + 1
                    Box(Modifier.weight(1f), contentAlignment = Alignment.Center) {
                        if (day in 1..days) DayCell(day, gregorian(day), isIslamicDay(day), isToday(day), isSelected(day)) { onSelect(day) }
                    }
                }
            }
        }
    }
}

/** A day: its Hijri date, the Gregorian one, and that night's moon. Choosing it pops it into the night's colour. */
@Composable
private fun DayCell(day: Int, date: LocalDate, islamic: Boolean, today: Boolean, selected: Boolean, onClick: () -> Unit) {
    val p = palette
    val still = reducedMotion()
    val night = if (p.dark) Color(0xFF34457F) else Color(0xFF25346A)
    val event = if (p.dark) Color(0xFF3A2F16) else PictureCardArt.Quran.light
    val fill by animateColorAsState(if (selected) night else if (islamic) event else night.copy(alpha = 0f), tween(180), label = "day")
    val ink by animateColorAsState(if (selected) Color.White else if (today) p.accent else homeInk, tween(180), label = "ink")
    val pop = remember { Animatable(1f) }
    LaunchedEffect(selected) {
        if (selected && !still) {
            pop.snapTo(.86f)
            pop.animateTo(1f, spring(dampingRatio = .45f, stiffness = 520f))
        }
    }
    val phase = remember(date) { moonPhase(date) }
    val dark = if (selected) Color.White.copy(alpha = .25f) else if (p.dark) Color.White.copy(alpha = .14f) else Color(0xFFDFE1E8)
    val lit = if (selected || p.dark) Color(0xFFFFE9AE) else Color(0xFFC8A24A)
    Column(
        Modifier.fillMaxWidth()
            .graphicsLayer { scaleX = pop.value; scaleY = pop.value }
            .clip(RoundedCornerShape(15.dp))
            .background(fill)
            .then(if (today && !selected) Modifier.border(1.5.dp, p.accent, RoundedCornerShape(15.dp)) else Modifier)
            .pressable(onClick, scale = .94f)
            .padding(top = 6.dp, bottom = 7.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Txt(localNumber(day), style(17.sp, ink, FontWeight.SemiBold, family = AppFonts.sans, lineHeight = 1.1f).merge(tabularFigures))
        Txt(date.dayOfMonth.toString(), style(12.sp, ink.copy(alpha = .62f), family = AppFonts.sans, lineHeight = 1.15f).merge(tabularFigures))
        Spacer(Modifier.height(3.dp))
        Canvas(Modifier.size(12.dp)) { smallMoon(phase, dark, lit) }
    }
}
