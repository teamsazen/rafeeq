package com.satechdev.rafeeqapp.screens

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.Row
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.LayoutDirection
import com.satechdev.rafeeqapp.data.Features
import com.satechdev.rafeeqapp.data.Countdown
import com.satechdev.rafeeqapp.data.Settings
import com.satechdev.rafeeqapp.data.prayer.PrayerDay
import com.satechdev.rafeeqapp.data.prayer.local
import com.satechdev.rafeeqapp.ui.AppMotion
import com.satechdev.rafeeqapp.ui.Txt
import java.time.LocalDateTime

/** The countdown to Ramadan or another Islamic day at [now], or null when none is near. */
@Composable
fun rememberCountdown(now: LocalDateTime): Countdown.State? {
    val date = now.toLocalDate()
    val location = Settings.location
    // The dates once a day, the time left every second.
    val occasions = remember(date, Settings.hijriCorrection, Features.homeCountdown, location, Settings.calcMethod, Settings.asrMethod, Settings.highLatitude) {
        Countdown.occasions(date, Settings.hijriCorrection, Features.homeCountdown) { d ->
            location?.let { PrayerDay.of(it, d, Settings.calcMethod, Settings.asrMethod, Settings.highLatitude).today.maghrib.local() } ?: d.atTime(18, 0)
        }
    }
    return Countdown.at(now, occasions)
}

/**
 * Text whose characters roll on their own: only the digits that change move, down as the
 * time runs out (the new one drops in from above), quick, settling with a small overshoot.
 */
@Composable
fun RollingText(text: String, style: TextStyle, still: Boolean) {
    // Digits run left to right in Urdu too.
    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
        Row {
            text.forEachIndexed { i, ch ->
                // Keyed from the end, so the seconds stay the seconds when the days get shorter.
                key(text.length - i) {
                    AnimatedContent(
                        ch,
                        transitionSpec = {
                            // No clipping, so the numbers are never cut into a box while rolling.
                            (
                                if (still) fadeIn(tween(0)) togetherWith fadeOut(tween(0))
                                else (
                                    slideInVertically(spring(dampingRatio = .62f, stiffness = 900f)) { -it * 3 / 4 } +
                                        fadeIn(tween(160)) + scaleIn(tween(220), initialScale = .7f)
                                    ) togetherWith (
                                    slideOutVertically(tween(200, easing = AppMotion.easeOut)) { it * 3 / 4 } +
                                        fadeOut(tween(140)) + scaleOut(tween(200), targetScale = .7f)
                                    )
                                ).using(SizeTransform(clip = false))
                        },
                        label = "digit",
                    ) { Txt(it.toString(), style, maxLines = 1) }
                }
            }
        }
    }
}
