package com.satechdev.rafeeqapp.screens

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.satechdev.rafeeqapp.LocalNavigator
import com.satechdev.rafeeqapp.R
import com.satechdev.rafeeqapp.StatusBarOnDark
import com.satechdev.rafeeqapp.data.AppLanguage
import com.satechdev.rafeeqapp.data.LauncherIcon
import com.satechdev.rafeeqapp.data.Settings
import com.satechdev.rafeeqapp.data.prayer.NotifKey
import com.satechdev.rafeeqapp.data.prayer.Reminders
import com.satechdev.rafeeqapp.data.prayer.formatTime
import com.satechdev.rafeeqapp.tr
import com.satechdev.rafeeqapp.ui.AppFonts
import com.satechdev.rafeeqapp.ui.Txt
import com.satechdev.rafeeqapp.ui.style
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter
import java.util.Locale

/*
 * A reminder as the phone will show it: over the lock screen, the sky of its own time of the
 * day behind it. On the notifications' pages and, smaller, on Settings' cards. The same on iOS
 * (LockScreen.swift), but for the clock, which is each phone's own.
 */

/** The sky when a reminder comes: [page] down a whole page to its pale foot, [card] down a small card with white words on it, and the [hills]. */
internal enum class LockSky(val page: List<Color>, val card: List<Color>, val hills: Color, val stars: Int) {
    Dawn(listOf(Color(0xFF1B2A5A), Color(0xFF7A6FA8), Color(0xFFF2B48C), Color(0xFFFBE3BE)), listOf(Color(0xFF0C1330), Color(0xFF2B3A74), Color(0xFF8A78AE)), Color(0xFF7A5C7C), 44),
    Day(listOf(Color(0xFF1F5FA8), Color(0xFF4C8FCB), Color(0xFFA9D0EA), Color(0xFFF3E3C4)), listOf(Color(0xFF184E8F), Color(0xFF2F74B5), Color(0xFF4A8BC2)), Color(0xFF6D8FA8), 0),
    Afternoon(listOf(Color(0xFF2B5C9A), Color(0xFF7F8FC0), Color(0xFFF3B98A), Color(0xFFFBDDB0)), listOf(Color(0xFF264F88), Color(0xFF5F6FA6), Color(0xFFB0694A)), Color(0xFF9A6A5C), 0),
    Dusk(listOf(Color(0xFF2C2F6B), Color(0xFF8D5C93), Color(0xFFF0956B), Color(0xFFFAC98A)), listOf(Color(0xFF23265A), Color(0xFF7D4F86), Color(0xFFC0664F)), Color(0xFF6E3F5E), 16),
    Night(listOf(Color(0xFF0A1030), Color(0xFF1E2A5C), Color(0xFF444C88), Color(0xFF7A78B0)), listOf(Color(0xFF0A1030), Color(0xFF1E2A5C), Color(0xFF4C5490)), Color(0xFF262C5C), 60);

    /** What the words at a card's foot are written in. */
    val foot get() = if (this == Night) Color.White else Color(0xFF111111)
    val hasMoon get() = this == Dawn || this == Night

    companion object {
        fun of(key: NotifKey) = when (key) {
            NotifKey.Suhoor, NotifKey.Fajr, NotifKey.Sunrise -> Dawn
            NotifKey.Eid, NotifKey.Noon, NotifKey.Dhuhr -> Day
            NotifKey.Asr -> Afternoon
            NotifKey.Sunset, NotifKey.Iftar, NotifKey.Maghrib -> Dusk
            NotifKey.Isha, NotifKey.Tahajjud -> Night
        }
    }
}

/** "05:35", as a lock screen's clock has it: in the chosen format, without AM or PM. */
internal fun lockClock(at: LocalDateTime) = formatTime(at, Settings.timeFormat, AppLanguage.English).substringBefore(' ')

/** The sky at the top of a page, gone by its foot, where the page's own ground is. */
@Composable
private fun LockScreenSky(sky: LockSky, date: LocalDate, modifier: Modifier) = Canvas(modifier.graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }) {
    val u = 1.dp.toPx()
    drawRect(Brush.verticalGradient(sky.page))
    if (sky.stars > 0) stars(sky.stars, .36f) { false }
    if (sky.hasMoon) {
        val at = Offset(size.width * .85f, size.height * .3f)
        glow(at, 36 * u, Color(0xFFFFEFC0).copy(alpha = .22f))
        moon(at, 15 * u, seenPhase(moonPhase(date)))
    }
    val w = size.width / 393
    fun hill(top: Float, alpha: Float, build: Path.(Float) -> Unit) = drawPath(Path().apply { moveTo(-5 * w, size.height); build(size.height + (top - 350) * u); lineTo(400 * w, size.height); close() }, sky.hills.copy(alpha = alpha))
    hill(276f, .4f) { y -> lineTo(-5 * w, y); cubicTo(70 * w, y - 32 * u, 120 * w, y + 6 * u, 200 * w, y - 12 * u); cubicTo(280 * w, y - 30 * u, 330 * w, y - 40 * u, 400 * w, y - 12 * u) }
    hill(304f, .5f) { y -> lineTo(-5 * w, y); cubicTo(80 * w, y - 28 * u, 170 * w, y + 6 * u, 260 * w, y - 14 * u); cubicTo(350 * w, y - 34 * u, 360 * w, y - 22 * u, 400 * w, y - 10 * u) }
    drawRect(Brush.verticalGradient(.62f to Color.Black, 1f to Color.Transparent), blendMode = BlendMode.DstIn)
}

/** The notification itself, the same on both phones: the app's chosen icon, its title and words. */
@Composable
private fun ReminderTile(key: NotifKey, time: LocalDateTime) {
    val language = Settings.language
    Row(Modifier.fillMaxWidth().background(Color.White.copy(alpha = .93f), RoundedCornerShape(HomeCorner)).padding(start = 14.dp, top = 13.dp, end = 15.dp, bottom = 13.dp), verticalAlignment = Alignment.CenterVertically) {
        Image(painterResource(LauncherIcon.current.picture), null, Modifier.size(40.dp).clip(RoundedCornerShape(10.dp)))
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Txt(Reminders.title(key, language, time), homeStyle(16, 18, Color.Black, FontWeight.SemiBold), Modifier.weight(1f), maxLines = 1)
                Txt(tr(R.string.homeNow), homeStyle(13, 14, Color(0xB83C3C43)), maxLines = 1)
            }
            Txt(Reminders.body(key, language, Settings.location?.city, time), homeStyle(16, 17, Color.Black), maxLines = 2)
        }
    }
}

/** The date, the clock at the minute the reminder comes ([at]), and the reminder under them. */
@Composable
private fun ReminderOnLock(key: NotifKey, time: LocalDateTime, at: LocalDateTime) {
    val language = Settings.language
    val date = at.format(DateTimeFormatter.ofPattern("EEEE, d MMMM", Locale.forLanguageTag(language.code))).let { if (language.rtl) it.replace(", ", "، ") else it }
    Column(Modifier.fillMaxWidth().padding(bottom = 30.dp).semantics(mergeDescendants = true) {}, horizontalAlignment = Alignment.CenterHorizontally) {
        Txt(date, homeStyle(15, 18, Color.White.copy(alpha = .92f), FontWeight.Medium), Modifier.padding(top = 2.dp), maxLines = 1)
        Txt(lockClock(at), style(64.sp, Color.White, FontWeight.Medium, family = AppFonts.sans, lineHeight = 1.1f).merge(tabularFigures).copy(letterSpacing = (-2).sp), Modifier.padding(bottom = 18.dp), maxLines = 1)
        ReminderTile(key, time)
    }
}

/** A page of notifications under the sky one of them comes in, whose bar turns to the page's own colour as it scrolls; a plain page when there is none to show. */
@Composable
internal fun ReminderPage(title: String, key: NotifKey?, time: LocalDateTime?, content: LazyListScope.() -> Unit) {
    if (key == null || time == null) return PushedScreen(title, content = content)
    val nav = LocalNavigator.current
    val list = rememberLazyListState()
    val gone = with(LocalDensity.current) { 80.dp.toPx() }
    val scrolled by remember { derivedStateOf { if (list.firstVisibleItemIndex > 0) 1f else (list.firstVisibleItemScrollOffset / gone).coerceIn(0f, 1f) } }
    val onSky by remember { derivedStateOf { scrolled < .5f } }
    StatusBarOnDark(onSky, both = false)
    val at = time.minusMinutes(Settings.notifications.timing.minutesEarlier.toLong())
    val top = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
    Box(Modifier.fillMaxSize().background(homePage)) {
        LockScreenSky(
            LockSky.of(key), at.toLocalDate(),
            Modifier.fillMaxWidth().height(top + 350.dp).graphicsLayer { translationY = if (list.firstVisibleItemIndex > 0) -size.height else -list.firstVisibleItemScrollOffset.toFloat() },
        )
        Column(Modifier.fillMaxSize()) {
            AppBar(title, onBack = nav::pop, ground = homePage.copy(alpha = scrolled), ink = lerp(Color.White, homeInk, scrolled))
            CenteredList(bottom = playerAwareBottom, state = list) {
                item(key = "lock") { ReminderOnLock(key, time, at) }
                content()
            }
        }
    }
}
