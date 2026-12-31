package com.satechdev.rafeeqapp.screens

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDirection
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import com.satechdev.rafeeqapp.LocalNavigator
import com.satechdev.rafeeqapp.R
import com.satechdev.rafeeqapp.Route
import com.satechdev.rafeeqapp.data.Analytics
import com.satechdev.rafeeqapp.data.AppLanguage
import com.satechdev.rafeeqapp.data.LauncherIcon
import com.satechdev.rafeeqapp.data.Settings
import com.satechdev.rafeeqapp.data.audio.QuranAudio
import com.satechdev.rafeeqapp.data.prayer.NotifKey
import com.satechdev.rafeeqapp.data.prayer.Reminders
import com.satechdev.rafeeqapp.data.prayer.formatTime
import com.satechdev.rafeeqapp.tr
import com.satechdev.rafeeqapp.ui.AppFonts
import com.satechdev.rafeeqapp.ui.Txt
import com.satechdev.rafeeqapp.ui.localNumber
import com.satechdev.rafeeqapp.ui.palette
import com.satechdev.rafeeqapp.ui.pressable
import com.satechdev.rafeeqapp.ui.style
import kotlinx.coroutines.delay
import java.time.LocalDate
import java.time.LocalDateTime

/**
 * The four cards at the top of Settings, the things changed most, each showing what it opens: the
 * sky at the next prayer's time, the next reminder, a line of the Qur'an, and the place on a map
 * with the way from it to the Kaaba; and what is chosen now under its name.
 */
@Composable
internal fun SettingCards() {
    val nav = LocalNavigator.current
    val settings = Settings.notifications
    val on = NotifKey.entries.count(settings::isEnabled)
    val reciter = QuranAudio.selectedReciter
    // The method's own place, without its university: "Karachi · Hanafi".
    val method = tr(Settings.calcMethod.label).substringAfterLast(", ").substringAfterLast("، ")
    val now by produceState(LocalDateTime.now()) { while (true) { delay(20_000); value = LocalDateTime.now() } }
    val location = Settings.location
    val coming = remember(location, now, Settings.calcMethod, Settings.asrMethod, Settings.highLatitude) { location?.let { comingTimes(it, now) }.orEmpty() }
    val prayer = coming.firstOrNull { it.first.isDailyPrayer && it.second.isAfter(now) }
    val reminder = nextReminder(coming, now)
    Column(verticalArrangement = Arrangement.spacedBy(HomeGap)) {
        Row(horizontalArrangement = Arrangement.spacedBy(HomeGap)) {
            DayCard("$method · ${tr(Settings.asrMethod.label)}", prayer, Modifier.weight(1f)) { nav.push(Route.PrayerAdvanced) }
            ReminderCard(tr(R.string.settingsNotificationsOn, localNumber(on)), reminder, Modifier.weight(1f)) { nav.push(Route.NotificationSettings) }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(HomeGap)) {
            QuranCard(if (Settings.language.rtl) reciter.nativeName else reciter.englishName, Modifier.weight(1f)) { nav.push(Route.QuranSettings) }
            MapCard(locationLabel(), location != null && location.longitude < KAABA_LNG, Modifier.weight(1f)) { Analytics.event("settings_location_screen_opened"); showLocationSheet(nav) }
        }
    }
}

private val CardHeight get() = if (Settings.language.rtl) 152.dp else 144.dp

/** A card with its picture over all of it and its name and what is chosen at its foot, in [ink]. */
@Composable
private fun LiveCard(title: String, subtitle: String, ink: Color, modifier: Modifier, onClick: () -> Unit, picture: @Composable BoxScope.() -> Unit) {
    Box(modifier.height(CardHeight * LocalDensity.current.fontScale.coerceIn(1f, 1.4f)).pressable(onClick, scale = .96f).clip(RoundedCornerShape(HomeCorner))) {
        picture()
        Column(Modifier.align(Alignment.BottomStart).padding(start = 15.dp, end = 12.dp, bottom = 12.dp)) {
            Txt(title, homeStyle(16, 19, ink, FontWeight.SemiBold), maxLines = 1, autoSize = true)
            Txt(subtitle, homeStyle(14, 15, ink.copy(alpha = .8f)).forWords(subtitle), Modifier.fillMaxWidth(), maxLines = 1, autoSize = true)
        }
    }
}

/** The sky at the next prayer's time, its moon as it is that day or its sun, with the time and the prayer's name. */
@Composable
private fun DayCard(subtitle: String, next: Pair<NotifKey, LocalDateTime>?, modifier: Modifier, onClick: () -> Unit) {
    val language = Settings.language
    val rtl = language.rtl
    val sky = LockSky.of(next?.first ?: NotifKey.Fajr)
    val phase = remember(next?.second?.toLocalDate()) { seenPhase(moonPhase(next?.second?.toLocalDate() ?: LocalDate.now())) }
    LiveCard(tr(R.string.prayerTimes), subtitle, Color.White, modifier, onClick) {
        Canvas(Modifier.fillMaxSize()) {
            val u = 1.dp.toPx()
            fun x(at: Float) = if (rtl) size.width - at else at
            drawRect(Brush.verticalGradient(sky.card))
            // None behind the time.
            if (sky.stars > 0) stars(sky.stars / 2, .56f) { x(it.x) < 104 * u && it.y < 66 * u }
            val at = Offset(x(size.width - 36 * u), 34 * u)
            if (sky.hasMoon) {
                glow(at, 32 * u, Color(0xFFFFEFC0).copy(alpha = .3f))
                moon(at, 14 * u, phase)
            } else {
                glow(at, 34 * u, Color(0xFFFFE7AE).copy(alpha = .5f))
                drawCircle(Color(0xFFFFE7AE), 12 * u, at)
            }
            mosque(Offset(x(size.width - 31.5f * u), size.height + 3 * u), .3f * u, Color(0xFF0A1026).copy(alpha = .75f))
        }
        if (next != null) {
            val (clock, half) = formatTime(next.second, Settings.timeFormat, AppLanguage.English).let { it.substringBefore(' ') to it.substringAfter(' ', "") }
            Column(Modifier.align(Alignment.TopStart).padding(start = 15.dp, top = 12.dp)) {
                BasicText(
                    buildAnnotatedString {
                        append(clock)
                        if (half.isNotEmpty()) withStyle(SpanStyle(fontSize = 12.sp, letterSpacing = 0.sp, fontWeight = FontWeight.SemiBold)) { append(" $half") }
                    },
                    Modifier,
                    style(22.sp, Color.White, FontWeight.Bold, family = AppFonts.sans, lineHeight = 1.24f).merge(tabularFigures).copy(letterSpacing = (-.6).sp, textDirection = TextDirection.Ltr), maxLines = 1,
                )
                Txt(tr(R.string.settingsNextPrayer, Reminders.title(next.first, language, next.second)), homeStyle(13, 15, Color.White.copy(alpha = .85f), FontWeight.Medium), maxLines = 1)
            }
        }
    }
}

/** The next reminder, small, on the card's own rose. */
@Composable
private fun ReminderCard(subtitle: String, next: Pair<NotifKey, LocalDateTime>?, modifier: Modifier, onClick: () -> Unit) {
    val language = Settings.language
    val dark = palette.dark
    LiveCard(tr(R.string.notification), subtitle, if (dark) homeInk else Color(0xFF111111), modifier, onClick) {
        Box(Modifier.fillMaxSize().background(Brush.verticalGradient(0f to if (dark) Color(0xFF5A2B2A) else Color(0xFFF9DEDB), .78f to homeCardColor)))
        if (next != null) {
            val (key, time) = next
            Row(
                Modifier.padding(start = 12.dp, top = 16.dp, end = 12.dp).fillMaxWidth().height(50.dp).background(Color.White.copy(alpha = if (dark) .93f else 1f), RoundedCornerShape(16.dp)).padding(horizontal = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Image(painterResource(LauncherIcon.current.picture), null, Modifier.size(28.dp).clip(RoundedCornerShape(8.dp)))
                Spacer(Modifier.width(9.dp))
                Column(Modifier.weight(1f)) {
                    Txt(Reminders.title(key, language, time), homeStyle(13, 14, Color.Black, FontWeight.SemiBold).copy(lineHeight = 1.2.em), maxLines = 1)
                    Txt(Reminders.body(key, language, null, time).trimEnd('.', '۔'), homeStyle(12, 13, Color(0xB83C3C43)).copy(lineHeight = 1.2.em), maxLines = 1, autoSize = true)
                }
            }
        }
    }
}

/** The first words of Surah al-'Alaq as the reader writes them, on its page. */
@Composable
private fun QuranCard(subtitle: String, modifier: Modifier, onClick: () -> Unit) {
    val dark = palette.dark
    val page = if (dark) Color(0xFF211D14) else Color(0xFFFFFBF1)
    LiveCard(tr(R.string.settingsQuranReading), subtitle, if (dark) homeInk else Color(0xFF111111), modifier, onClick) {
        Box(Modifier.fillMaxSize().background(Brush.verticalGradient(0f to if (dark) Color(0xFF4A3C1C) else Color(0xFFF6E7C2), .55f to page)))
        BasicText(
            buildAnnotatedString { IQRA.forEach { if (it == ' ') withStyle(SpanStyle(letterSpacing = .16.em)) { append(it) } else append(it) } },
            Modifier.fillMaxWidth().padding(top = 15.dp),
            style(28.sp, if (dark) Color(0xFFF0DFB4) else Color(0xFF0A4A45), family = AppFonts.khatt, lineHeight = 2f).copy(textAlign = TextAlign.Center, textDirection = TextDirection.Rtl), maxLines = 1, softWrap = false,
        )
    }
}

/** The place on a map, with the way from it towards the Kaaba, on the map's left or, [east] of the place, its right. */
@Composable
private fun MapCard(subtitle: String, east: Boolean, modifier: Modifier, onClick: () -> Unit) {
    val dark = palette.dark
    val accent = palette.accent
    val foot = homeCardColor
    LiveCard(tr(R.string.location), subtitle, if (dark) homeInk else Color(0xFF111111), modifier, onClick) {
        Canvas(Modifier.fillMaxSize()) {
            val u = 1.dp.toPx()
            val w = size.width
            val h = size.height
            fun x(at: Float) = if (east) w - at else at
            val road = if (dark) Color(0xFF34494C) else Color.White
            val green = if (dark) accent else Color(0xFF0F7370)
            drawRect(if (dark) Color(0xFF1C2E30) else Color(0xFFDDF0EE))
            drawPath(Path().apply {
                moveTo(-10 * u, h * .86f); cubicTo(w * .3f, h * .6f, w * .45f, h * 1.05f, w + 10 * u, h * .72f)
                lineTo(w + 10 * u, h + 10 * u); lineTo(-10 * u, h + 10 * u); close()
            }, if (dark) Color(0xFF1D4450) else Color(0xFFA9D9E2))
            fun street(width: Float, ax: Float, ay: Float, bx: Float, by: Float) = drawLine(road, Offset(ax, ay), Offset(bx, by), width * u, StrokeCap.Round)
            val out = 10 * u
            street(7f, -out, h * .3f, w + out, h * .5f)
            street(5f, w * .3f, -out, w * .42f, h + out); street(5f, w * .8f, -out, w * .66f, h + out)
            street(3f, -out, h * .62f, w * .38f, h * .68f); street(3f, w * .34f, h * .12f, w + out, h * .16f); street(3f, w * .1f, -out, w * .14f, h * .65f)
            drawRoundRect(if (dark) Color(0xFF2A5141) else Color(0xFFBFE3C6), Offset(w * .45f, h * .2f), Size(w * .2f, h * .17f), CornerRadius(4 * u))
            val here = Offset(w / 2, 46 * u)
            drawCircle(green.copy(alpha = .1f), 36 * u, here); drawCircle(green.copy(alpha = .16f), 22 * u, here)
            drawPath(
                Path().apply { moveTo(here.x, here.y); quadraticTo(x(w * .3f), 6 * u, x(23 * u), 23 * u) }, if (dark) Color(0xFFE0B45C) else Color(0xFFB8791C),
                style = Stroke(2 * u, cap = StrokeCap.Round, pathEffect = PathEffect.dashPathEffect(floatArrayOf(.1f, 5.5f * u))),
            )
            drawCircle(Color.White, 9.5f * u, here); drawCircle(Color(0xFF0F7370), 6.5f * u, here)
            drawRect(Brush.verticalGradient(listOf(foot.copy(alpha = 0f), foot), startY = 66 * u), Offset(0f, 66 * u))
            val kaaba = Offset(x(23 * u), 23 * u)
            drawCircle(Color.White, 13 * u, kaaba)
            drawRoundRect(Color(0xFF111111), kaaba - Offset(6 * u, 5.5f * u), Size(12 * u, 11 * u), CornerRadius(2 * u))
            drawRect(Color(0xFFD2A650), kaaba - Offset(6 * u, 3 * u), Size(12 * u, 1.6f * u))
        }
    }
}

/** The first three words of 96:1, letter for letter as in quran_indopak.json. */
private const val IQRA = "\u0627\u0650\u0642\u0652\u0631\u064E\u0627\u0652 \u0628\u0650\u0627\u0633\u0652\u0645\u0650 \u0631\u064E\u0628\u0651\u0650\u0643\u064E"
