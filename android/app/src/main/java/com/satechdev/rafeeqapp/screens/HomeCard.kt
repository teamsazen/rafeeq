package com.satechdev.rafeeqapp.screens

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDirection
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import com.satechdev.rafeeqapp.R
import com.satechdev.rafeeqapp.data.Settings
import com.satechdev.rafeeqapp.tr
import com.satechdev.rafeeqapp.ui.AppFonts
import com.satechdev.rafeeqapp.ui.AppIcon
import com.satechdev.rafeeqapp.ui.Glyph
import com.satechdev.rafeeqapp.ui.AppMotion
import com.satechdev.rafeeqapp.ui.Txt
import com.satechdev.rafeeqapp.ui.palette
import com.satechdev.rafeeqapp.ui.pressable
import com.satechdev.rafeeqapp.ui.quranStyle
import com.satechdev.rafeeqapp.ui.reducedMotion
import com.satechdev.rafeeqapp.ui.style
import kotlinx.coroutines.delay

// Home's measures and colours: white cards on a soft grey, or a shade over the night; the same on iOS.

internal val HomeCorner = 24.dp
internal val HomeGap = 8.dp
internal val HomeSide = 10.dp

internal val homePage: Color @Composable @ReadOnlyComposable get() = if (palette.dark) palette.background else Color(0xFFF2F2F7)
internal val homeCardColor: Color @Composable @ReadOnlyComposable get() = if (palette.dark) Color(0xFF1B2224) else Color.White
internal val homeInk: Color @Composable @ReadOnlyComposable get() = if (palette.dark) palette.title else Color.Black
internal val homeSoft: Color @Composable @ReadOnlyComposable get() = if (palette.dark) palette.subtitle.copy(alpha = .78f) else Color(0xB83C3C43)
internal val homeLine: Color @Composable @ReadOnlyComposable get() = if (palette.dark) Color.White.copy(alpha = .1f) else Color(0x293C3C43)
private val homeTrack: Color @Composable @ReadOnlyComposable get() = if (palette.dark) Color.White.copy(alpha = .12f) else Color(0x24767680)

internal val tabularFigures = TextStyle(fontFeatureSettings = "tnum")

/** Home's text sizes: [size], or [urdu] in Urdu, as Jameel Noori draws small for its size. */
@Composable
@ReadOnlyComposable
internal fun homeStyle(size: Int, urdu: Int, color: Color, weight: FontWeight = FontWeight.Normal): TextStyle {
    val rtl = Settings.language.rtl
    return style((if (rtl) urdu else size).sp, color, weight, lineHeight = if (rtl) 1.3f else 1.24f)
}

/** What a [HomeParagraph] is written in. */
internal enum class HomeScript { Arabic, Urdu, RightToLeft, Latin }

/**
 * Longer text on Home (the ayah, its meaning, the hadith) at one fixed size, its lines ending
 * where the words do, read from its own language's side whatever the app's language is.
 */
@Composable
internal fun HomeParagraph(text: String, script: HomeScript, color: Color) {
    val style = when (script) {
        HomeScript.Arabic -> quranStyle(30.sp, color).copy(lineHeight = 1.65.em)
        HomeScript.Urdu -> style(20.sp, color, family = AppFonts.urdu, lineHeight = 1.7f)
        HomeScript.RightToLeft -> style(17.sp, color, family = FontFamily.Default, lineHeight = 1.6f)
        HomeScript.Latin -> style(17.sp, color, family = AppFonts.sans, lineHeight = 1.42f)
    }
    val direction = if (script == HomeScript.Latin) TextDirection.Ltr else TextDirection.Rtl
    // The Arabic font's own space is so narrow that words touch: a little more, the same everywhere.
    val words = remember(text, script) {
        buildAnnotatedString {
            append(text)
            if (script == HomeScript.Arabic) text.forEachIndexed { i, c -> if (c == ' ') addStyle(SpanStyle(letterSpacing = .1.em), i, i + 1) }
        }
    }
    BasicText(words, Modifier.fillMaxWidth(), style.copy(textAlign = TextAlign.Start, textDirection = direction))
}

/** One of Home's cards, with round corners; [light] is laid over its colour. */
@Composable
internal fun Modifier.homeCard(corner: Dp = HomeCorner, light: (() -> Color)? = null) =
    fillMaxWidth().clip(RoundedCornerShape(corner)).background(homeCardColor).then(if (light != null) Modifier.drawBehind { drawRect(light()) } else Modifier)

/** A section's title on Home; with [onClick] it opens more of it, and has a chevron at the far end that says so. */
@Composable
internal fun HomeSectionTitle(text: String, top: Dp = 28.dp, onClick: (() -> Unit)? = null) = Row(
    Modifier.fillMaxWidth().padding(start = 8.dp, top = top, end = 8.dp, bottom = 12.dp),
) {
    Row(if (onClick != null) Modifier.fillMaxWidth().pressable(onClick, scale = .98f) else Modifier, verticalAlignment = Alignment.CenterVertically) {
        Txt(text, homeStyle(22, 25, homeInk, FontWeight.Bold), if (onClick != null) Modifier.weight(1f) else Modifier, maxLines = 1)
        if (onClick != null) {
            AppIcon(Glyph.CupertinoChevronForward, homeSoft.copy(alpha = .5f), 17.dp, Modifier.graphicsLayer { scaleX = if (Settings.language.rtl) -1f else 1f })
        }
    }
}

/** A thin bar of how far along something is; it fills from the start the first time it shows. */
@Composable
internal fun HomeProgressBar(value: Float, height: Dp = 6.dp, color: Color = palette.accent, track: Color = homeTrack) {
    val still = reducedMotion()
    val filled = remember { Animatable(if (still) value else 0f) }
    LaunchedEffect(value) { if (still) filled.snapTo(value) else filled.animateTo(value, tween(900, easing = AppMotion.easeOut)) }
    val rtl = LocalLayoutDirection.current == LayoutDirection.Rtl
    Canvas(Modifier.fillMaxWidth().height(height)) {
        val round = CornerRadius(size.height / 2)
        drawRoundRect(track, cornerRadius = round)
        val width = (size.width * filled.value.coerceIn(0f, 1f)).coerceAtLeast(size.height)
        drawRoundRect(color, Offset(if (rtl) size.width - width else 0f, 0f), Size(width, size.height), round)
    }
}

/** Home's first moments after the app opens: whether its cards have risen into place. */
object HomeIntro {
    /** Once per start of the app, not on coming back to the tab. */
    var played = false
}

/** Rises into place as the app opens, each [step] a moment after the one above it. */
internal fun Modifier.homeRise(step: Int): Modifier = composed {
    val still = reducedMotion()
    val up = remember { Animatable(if (still || HomeIntro.played) 1f else 0f) }
    LaunchedEffect(Unit) {
        if (up.value < 1f) {
            delay(80L * step)
            up.animateTo(1f, spring(.82f, 110f))
        }
        HomeIntro.played = true
    }
    graphicsLayer {
        alpha = up.value.coerceIn(0f, 1f)
        translationY = 22.dp.toPx() * (1 - up.value)
    }
}

/** Tells [action] as this comes into view while Home scrolls (at least [share] of it, clear of the bottom bar), and as it has gone out again. */
internal fun Modifier.onHomeScroll(share: Float = .6f, action: (Boolean) -> Unit): Modifier = composed {
    val window = LocalWindowInfo.current.containerSize.height
    val bar = with(LocalDensity.current) { 84.dp.toPx() }
    val state = remember { intArrayOf(0) }
    onGloballyPositioned { at ->
        val bounds = at.boundsInWindow()
        val seen = (minOf(bounds.bottom, window - bar) - bounds.top).coerceAtLeast(0f)
        val now = if (bounds.height > 0f && seen >= at.size.height * share) 2 else if (seen > 0f && bounds.height > 0f) 1 else 0
        if (now != state[0]) {
            state[0] = now
            if (now == 2) action(true) else if (now == 0) action(false)
        }
    }
}
