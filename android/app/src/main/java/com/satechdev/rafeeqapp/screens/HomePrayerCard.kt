package com.satechdev.rafeeqapp.screens

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.satechdev.rafeeqapp.LocalNavigator
import com.satechdev.rafeeqapp.Navigator
import com.satechdev.rafeeqapp.R
import com.satechdev.rafeeqapp.Route
import com.satechdev.rafeeqapp.data.Analytics
import com.satechdev.rafeeqapp.data.Countdown
import com.satechdev.rafeeqapp.data.HomeLayout
import com.satechdev.rafeeqapp.data.Settings
import com.satechdev.rafeeqapp.data.prayer.DayTime
import com.satechdev.rafeeqapp.data.prayer.PrayerDay
import com.satechdev.rafeeqapp.data.prayer.formatCountdown
import com.satechdev.rafeeqapp.data.prayer.formatDayTime
import com.satechdev.rafeeqapp.data.prayer.formatTime
import com.satechdev.rafeeqapp.data.prayer.isRamadan
import com.satechdev.rafeeqapp.data.prayer.local
import com.satechdev.rafeeqapp.data.prayer.times
import com.satechdev.rafeeqapp.hero
import com.satechdev.rafeeqapp.tr
import com.satechdev.rafeeqapp.ui.AppFonts
import com.satechdev.rafeeqapp.ui.AppIcon
import com.satechdev.rafeeqapp.ui.AppMotion
import com.satechdev.rafeeqapp.ui.Glyph
import com.satechdev.rafeeqapp.ui.Sheets
import com.satechdev.rafeeqapp.ui.Txt
import com.satechdev.rafeeqapp.ui.palette
import com.satechdev.rafeeqapp.ui.pressable
import com.satechdev.rafeeqapp.ui.reducedMotion
import com.satechdev.rafeeqapp.ui.style
import kotlinx.coroutines.CoroutineScope
import java.time.DayOfWeek
import java.time.Duration
import java.time.LocalDateTime
import java.util.Locale

/**
 * Home's first card: the prayers, or a way to set a location, and the countdown to Ramadan or
 * another Islamic day at its foot while one is near. It alone reads the clock, so the rest of Home is not drawn again
 * every second.
 */
@Composable
internal fun HomeTopCard(day: PrayerDay?, now: () -> LocalDateTime, modifier: Modifier = Modifier) {
    val time = now()
    val countdown = rememberCountdown(time)
    Column(modifier.homeCard()) {
        if (day != null) PrayerPart(day, time) else LocationPart()
        if (countdown != null) CountdownFoot(countdown)
    }
}

private val six = listOf(DayTime.Fajr, DayTime.Sunrise, DayTime.Dhuhr, DayTime.Asr, DayTime.Maghrib, DayTime.Isha)

/**
 * The time left until the next prayer, rolling by the second, how far along it is from the last
 * one, and the day's times with their reminders. A tap opens Prayer Times; a long press also
 * offers what the card lists, the Hijri correction and the location.
 */
@Composable
private fun PrayerPart(day: PrayerDay, now: LocalDateTime) {
    val nav = LocalNavigator.current
    val scope = rememberCoroutineScope()
    val haptic = LocalHapticFeedback.current
    val still = reducedMotion()
    val language = Settings.language
    val date = now.toLocalDate()
    val friday = date.dayOfWeek == DayOfWeek.FRIDAY
    val ramadan = remember(date, Settings.hijriCorrection) { isRamadan(date) }
    val all = remember(day, ramadan) { day.times(ramadan) }
    // Each prayer keeps its time until the next comes; Isha until the next Fajr.
    val at = remember(all) { six.map { kind -> all.first { it.time == kind }.start } }
    val current = at.indexOfLast { !it.isAfter(now) }
    val next = at.indexOfFirst { it.isAfter(now) }
    val nextKind = six.getOrElse(next) { DayTime.Fajr }
    val nextAt = at.getOrNull(next) ?: day.tomorrow.fajr.local()
    val currentKind = six.getOrElse(current) { DayTime.Isha }
    val currentAt = at.getOrNull(current) ?: day.yesterday.isha.local()
    val span = Duration.between(currentAt, nextAt).toMillis().toFloat()
    fun time(value: LocalDateTime) = formatTime(value, Settings.timeFormat, language)

    val source = remember { MutableInteractionSource() }
    val pressed by source.collectIsPressedAsState()
    val scale by animateFloatAsState(if (pressed && !still) .985f else 1f, tween(if (pressed) AppMotion.PRESS else AppMotion.RELEASE, easing = AppMotion.easeOut), label = "press")
    Column(
        Modifier
            .fillMaxWidth()
            .graphicsLayer { scaleX = scale; scaleY = scale }
            .combinedClickable(
                interactionSource = source,
                indication = null,
                onLongClick = {
                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                    showPrayerCardMenu(nav, scope)
                },
                onClick = { nav.push(Route.PrayerTimes) },
            ),
    ) {
        Column(Modifier.padding(start = 16.dp, top = 12.dp, end = 16.dp)) {
            Txt(tr(R.string.timeUntilPrayer, tr(nextKind.label(friday))), homeStyle(15, 16, homeSoft, FontWeight.SemiBold), maxLines = 1)
            RollingText(
                formatCountdown(Duration.between(now, nextAt)),
                style(42.sp, homeInk, FontWeight.Bold, family = AppFonts.sans, lineHeight = 1.1f).merge(tabularFigures).copy(letterSpacing = (-.6).sp),
                still,
            )
            Spacer(Modifier.height(5.dp))
            // Moved by the minute, not at every tick.
            val gone = Duration.between(currentAt, now).toMinutes() * 60_000f
            HomeProgressBar(if (span > 0) gone / span else 0f)
            Spacer(Modifier.height(6.dp))
            Row(Modifier.fillMaxWidth()) {
                val small = homeStyle(13, 14, homeSoft).merge(tabularFigures)
                Txt("${tr(currentKind.label(friday))} ${time(currentAt)}", small, Modifier.weight(1f), maxLines = 1)
                Txt("${tr(nextKind.label(friday))} ${time(nextAt)}", small, maxLines = 1)
            }
        }
        Spacer(Modifier.height(10.dp))
        all.filter { HomeLayout.showsOnToday(it.time) }.forEach { entry ->
            val isNext = entry.time == nextKind
            // A span (sunrise, noon, sunset) is on only while it lasts: from sunrise's end to Dhuhr nothing is.
            val on = if (entry.end != null) !now.isBefore(entry.start) && now.isBefore(entry.end) else entry.time == currentKind
            PrayerRow(
                kind = entry.time,
                name = tr(entry.time.label(friday)),
                // After Isha the next one is tomorrow's Fajr.
                time = if (isNext && next < 0) time(nextAt) else formatDayTime(entry, Settings.timeFormat, language),
                place = when {
                    on -> Place.Now
                    isNext -> Place.Next
                    !(entry.end ?: entry.start).isAfter(now) -> Place.Past
                    else -> Place.Later
                },
            )
        }
        Spacer(Modifier.height(10.dp))
    }
}

private enum class Place { Past, Now, Next, Later }

/** One of the day's times: done (soft), in its time (on the app's colour), next or still to come, with its reminder's bell. */
@Composable
private fun PrayerRow(kind: DayTime, name: String, time: String, place: Place) {
    val p = palette
    val bell = Settings.notifications.isEnabled(kind.notifKey)
    val on = place == Place.Now
    val next = place == Place.Next
    val pill by animateColorAsState(if (on) p.accent else p.accent.copy(alpha = 0f), tween(500), label = "pill")
    val ink by animateColorAsState(if (on) p.checkForeground else if (place == Place.Past) homeSoft else homeInk, tween(500), label = "ink")
    val weight = if (on || next) FontWeight.SemiBold else FontWeight.Normal
    Row(
        // The current prayer's row flies to its card on Prayer Times.
        (if (on && kind.isPrayer) Modifier.hero("prayer-focus") else Modifier)
            .padding(horizontal = 8.dp)
            .fillMaxWidth()
            .clip(RoundedCornerShape(10.dp))
            .background(pill)
            .heightIn(min = 30.dp * LocalDensity.current.fontScale.coerceAtLeast(1f))
            .padding(start = 8.dp, end = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        AppIcon(kind.icon, if (on) ink else if (next) p.accent else homeSoft, 18.dp)
        Spacer(Modifier.width(12.dp))
        Txt(name, homeStyle(16, 17, ink, weight), maxLines = 1)
        if (on || next) {
            Spacer(Modifier.width(8.dp))
            Txt(tr(if (on) R.string.homeNow else R.string.homeNext), homeStyle(14, 14, if (on) ink else p.accent, FontWeight.Medium), maxLines = 1)
        }
        Txt(
            time, style(16.sp, ink, weight, family = AppFonts.sans, align = TextAlign.End, lineHeight = 1.24f).merge(tabularFigures),
            Modifier.weight(1f).padding(horizontal = 12.dp), maxLines = 1, autoSize = true,
        )
        AppIcon(if (bell) Glyph.BellFill else Glyph.Bell, if (on) ink else if (bell) p.accent else homeSoft.copy(alpha = .45f), 15.dp)
    }
}

/** The prayer card's long press. */
private fun showPrayerCardMenu(nav: Navigator, scope: CoroutineScope) = Sheets.show {
    Txt(tr(R.string.homePrayerCard), style(20.sp, palette.title, FontWeight.Bold, align = TextAlign.Center), Modifier.fillMaxWidth())
    Spacer(Modifier.height(18.dp))
    Pill(tr(R.string.prayerTimes), filled = true, icon = Glyph.Mosque) { Sheets.close(); nav.push(Route.PrayerTimes) }
    Spacer(Modifier.height(8.dp))
    Pill(tr(R.string.customizeToday), filled = false, icon = Glyph.Tune) { Sheets.close(); nav.push(Route.CustomizeToday) }
    Spacer(Modifier.height(8.dp))
    Pill(tr(R.string.hijriCorrection), filled = false, icon = Glyph.Calendar) { showHijriCorrectionSheet(scope) }
    Spacer(Modifier.height(8.dp))
    Pill(tr(R.string.location), filled = false, icon = Glyph.Location) { showLocationSheet(nav) }
}

/** In the prayers' place until there is a location: a way to set one. */
@Composable
private fun LocationPart() {
    val nav = LocalNavigator.current
    Row(Modifier.fillMaxWidth().pressable({ showLocationSheet(nav) }).padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
        AppIcon(Glyph.Location, palette.accent, 20.dp)
        Spacer(Modifier.width(12.dp))
        Txt(tr(R.string.setLocationForPrayerTimes), homeStyle(17, 18, homeInk, FontWeight.SemiBold), Modifier.weight(1f))
    }
}

// ---------- The countdown to Ramadan and the other Islamic days ----------

private val night = Color(0xFF1B2350)
private val gold = Color(0xFFF4CC7A)
private val cream = Color(0xFFFFF3D6)

/**
 * The time left until Ramadan, Eid or another Islamic day, or the greeting once it has begun: a
 * small night at the foot of the prayer card, its seconds rolling, a crescent glowing at the end.
 * A tap opens the Islamic calendar, or Ramadan's.
 */
@Composable
private fun CountdownFoot(state: Countdown.State) {
    val still = reducedMotion()
    val nav = LocalNavigator.current
    Box(Modifier.fillMaxWidth().clipToBounds().background(night).pressable({ nav.push(if (state.occasion.kind == Countdown.Kind.Ramadan) Route.Ramadan else Route.HijriCalendar) }, scale = .985f), contentAlignment = Alignment.CenterStart) {
        HomeMoon(Modifier.align(Alignment.CenterEnd))
        Column(Modifier.heightIn(min = 56.dp).padding(start = 16.dp, top = 6.dp, end = 96.dp, bottom = 6.dp), verticalArrangement = Arrangement.Center) {
            val name = when (state.occasion.kind) {
                Countdown.Kind.NewYear -> R.string.islamicNewYear
                Countdown.Kind.Ashura -> R.string.ashura
                Countdown.Kind.RabiulAwwal -> R.string.rabiulAwwal12
                Countdown.Kind.ShabeBarat -> R.string.shabeBarat
                Countdown.Kind.Ramadan -> R.string.ramadan
                Countdown.Kind.EidUlFitr -> R.string.eidUlFitr
                Countdown.Kind.Arafah -> R.string.dayOfArafah
                Countdown.Kind.EidUlAdha -> R.string.eidUlAdha
            }
            val left = state.left
            if (left == null) {
                val greeting = when (state.occasion.kind) {
                    Countdown.Kind.Ramadan -> R.string.greetRamadan
                    Countdown.Kind.EidUlFitr, Countdown.Kind.EidUlAdha -> R.string.greetEid
                    else -> name
                }
                Txt(tr(greeting), homeStyle(22, 24, gold, FontWeight.Bold), maxLines = 1, autoSize = true)
            } else {
                Txt(tr(R.string.timeUntilPrayer, tr(name)), homeStyle(13, 14, cream.copy(alpha = .76f), FontWeight.SemiBold), maxLines = 1)
                val days = left.toDays()
                val s = left.seconds
                val figure = style(23.sp, gold, FontWeight.Bold, family = AppFonts.sans, lineHeight = 1.2f).merge(tabularFigures).copy(letterSpacing = (-.4).sp)
                Row(verticalAlignment = Alignment.CenterVertically) {
                    if (days > 0) {
                        RollingText(days.toString(), figure, still)
                        Spacer(Modifier.width(4.dp))
                        // Nastaleeq hangs under the line: raised to the middle of the figures.
                        val raised = if (Settings.language.rtl) (-3).dp else 0.dp
                        Txt(tr(if (days == 1L) R.string.homeDay else R.string.homeDays), homeStyle(15, 20, gold, FontWeight.SemiBold), Modifier.offset(y = raised), maxLines = 1)
                        Spacer(Modifier.width(8.dp))
                    }
                    RollingText("%02d:%02d:%02d".format(Locale.ENGLISH, s / 3600 % 24, s / 60 % 60, s % 60), figure.copy(color = cream), still)
                }
            }
        }
    }
}

/** The countdown's crescent, its glow breathing slowly, and three small stars that twinkle in turn. */
@Composable
private fun HomeMoon(modifier: Modifier) {
    val still = reducedMotion()
    val time = rememberInfiniteTransition(label = "moon")
    @Composable
    fun breath(ms: Int) = if (still) null else time.animateFloat(0f, 1f, infiniteRepeatable(tween(ms, easing = FastOutSlowInEasing), RepeatMode.Reverse), label = "breath")
    val glow = breath(2800)
    val stars = listOf(breath(1900), breath(2600), breath(1400))
    // The same way round in Urdu.
    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
        Box(modifier.size(90.dp, 56.dp)) {
            Canvas(Modifier.matchParentSize()) {
                val u = 1.dp.toPx()
                val swell = glow?.value ?: .5f
                val r = 36 * u * (.92f + .2f * swell)
                val c = Offset(58 * u, 28 * u)
                drawCircle(Brush.radialGradient(listOf(gold.copy(alpha = .42f * (.6f + .4f * swell)), gold.copy(alpha = 0f)), c, r), r, c)
                val at = listOf(Offset(24f, 16f), Offset(32f, 40f), Offset(80f, 14f))
                at.forEachIndexed { i, star -> drawCircle(Color.White, (if (i == 1) .8f else 1f) * u, star * u, alpha = .2f + .75f * (stars[i]?.value ?: .6f)) }
            }
            Image(painterResource(R.drawable.home_moon), null, Modifier.offset(42.dp, 10.dp))
        }
    }
}
