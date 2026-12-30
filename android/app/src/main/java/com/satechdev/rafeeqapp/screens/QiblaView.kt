package com.satechdev.rafeeqapp.screens

import android.content.Context
import android.content.res.Resources
import android.location.Location
import android.telephony.TelephonyManager
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDirection
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import com.satechdev.rafeeqapp.R
import com.satechdev.rafeeqapp.data.prayer.UserLocation
import com.satechdev.rafeeqapp.tr
import com.satechdev.rafeeqapp.ui.AppFonts
import com.satechdev.rafeeqapp.ui.AppIcon
import com.satechdev.rafeeqapp.ui.Glyph
import com.satechdev.rafeeqapp.ui.Txt
import com.satechdev.rafeeqapp.ui.localNumber
import com.satechdev.rafeeqapp.ui.palette
import com.satechdev.rafeeqapp.ui.pressable
import com.satechdev.rafeeqapp.ui.reducedMotion
import com.satechdev.rafeeqapp.ui.style
import java.util.Locale
import kotlin.math.abs
import kotlin.math.roundToInt

/** The tab's name, and under it the place the Qibla is worked out from: a tap opens the location sheet. */
@Composable
internal fun QiblaTitle(place: String, modifier: Modifier = Modifier, onPlace: () -> Unit) = Column(modifier) {
    Txt(tr(R.string.qibla), homeStyle(30, 30, homeInk, FontWeight.Bold), Modifier.semantics { heading() }, maxLines = 1)
    val label = "${tr(R.string.location)}, $place"
    Row(Modifier.pressable(onPlace, scale = .97f).clearAndSetSemantics { contentDescription = label }, verticalAlignment = Alignment.CenterVertically) {
        AppIcon(Glyph.LocationOn, homeSoft, 14.dp)
        Spacer(Modifier.width(3.dp))
        Txt(place, homeStyle(14, 14, homeSoft), maxLines = 1)
    }
}

/** [heading] counted on past 360 and below 0, so going over North never swings the view round, and moving smoothly. */
@Composable
internal fun rememberTurning(heading: Float): State<Float> {
    val count = remember { floatArrayOf(heading) }
    count[0] += qiblaGap(count[0], heading)
    return animateFloatAsState(count[0], if (reducedMotion()) snap() else spring(.95f, 815f, .05f), label = "heading")
}

/**
 * Looking out: the mosque round you turns with the phone, and the Kaaba stands in its real
 * direction, so it comes into view as you turn to it. Above it, how far to turn and which way; on
 * the Qibla the Kaaba stands in the middle, lit. By day in the light theme, by night in the dark one.
 */
@Composable
internal fun QiblaView(location: UserLocation, heading: Float, bearing: Float, facing: Boolean) {
    val turned by rememberTurning(heading)
    BoxWithConstraints(Modifier.homeCard(28.dp).fillMaxSize()) {
        // On a short phone the sky gives way first.
        val horizon = maxOf(maxHeight - 230.dp, maxHeight * .56f)
        val tall = horizon > 340.dp
        Column(Modifier.fillMaxSize(), horizontalAlignment = Alignment.CenterHorizontally) {
            Box(Modifier.fillMaxWidth().height(horizon + 80.dp), contentAlignment = Alignment.TopCenter) {
                QiblaScene({ turned }, bearing, facing, horizon, Modifier.fillMaxSize())
                QiblaReading(qiblaGap(heading, bearing), facing, tall, if (palette.dark) Color.White else Color(0xFF0A3F3B), Modifier.padding(top = if (tall) 22.dp else 10.dp))
            }
            Spacer(Modifier.weight(1f))
            Box(Modifier.padding(horizontal = 24.dp).fillMaxWidth().height(1.dp).background(homeLine))
            Spacer(Modifier.weight(1f))
            QiblaFacts(location, bearing)
            Spacer(Modifier.weight(1f))
        }
    }
}

/** How far to turn and which way, large; a tick on the Qibla. */
@Composable
internal fun QiblaReading(off: Float, facing: Boolean, tall: Boolean, ink: Color, modifier: Modifier = Modifier) {
    val p = palette
    val still = reducedMotion()
    val left = off < 0
    val degrees = abs(off).roundToInt()
    val spoken = if (facing) tr(R.string.qiblaFacing) else tr(if (left) R.string.qiblaTurnLeft else R.string.qiblaTurnRight, localNumber(degrees))
    // Left is left in Urdu too.
    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
        Column(modifier.padding(horizontal = 16.dp).clearAndSetSemantics { contentDescription = spoken }, horizontalAlignment = Alignment.CenterHorizontally) {
            Box(Modifier.height(if (tall) 86.dp else 66.dp), contentAlignment = Alignment.Center) {
                AnimatedContent(
                    facing,
                    contentAlignment = Alignment.Center,
                    transitionSpec = { (if (targetState && !still) fadeIn(tween(150)) + scaleIn(spring(.62f, 250f), .4f) else fadeIn(tween(150))) togetherWith fadeOut(tween(120)) },
                    label = "reading",
                ) { on ->
                    if (on) {
                        Box(Modifier.size(if (tall) 66.dp else 54.dp).background(p.accent, CircleShape), contentAlignment = Alignment.Center) {
                            AppIcon(Glyph.Check, p.checkForeground, if (tall) 40.dp else 33.dp)
                        }
                    } else {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            val arrow = if (tall) 46.dp else 37.dp
                            if (left) AppIcon(Glyph.ArrowBack, ink, arrow, Modifier.padding(end = 10.dp))
                            Txt(
                                "$degrees°",
                                style(if (tall) 76.sp else 60.sp, ink, FontWeight.Bold, AppFonts.sans, 1.1f).merge(tabularFigures).copy(letterSpacing = (-.03).em, textDirection = TextDirection.Ltr),
                                maxLines = 1,
                            )
                            if (!left) AppIcon(Glyph.ArrowForward, ink, arrow, Modifier.padding(start = 10.dp))
                        }
                    }
                }
            }
            Txt(
                tr(if (facing) R.string.qiblaFacing else if (left) R.string.qiblaTurnLeftShort else R.string.qiblaTurnRightShort),
                homeStyle(24, 29, ink, FontWeight.SemiBold).copy(textAlign = TextAlign.Center), maxLines = 1, autoSize = true,
            )
        }
    }
}

/** The Qibla's direction from North, and how far Makkah is. */
@Composable
internal fun QiblaFacts(location: UserLocation, bearing: Float, modifier: Modifier = Modifier) = Row(
    modifier.fillMaxWidth().padding(horizontal = 20.dp), verticalAlignment = Alignment.CenterVertically,
) {
    val context = LocalContext.current
    val distance = remember(location) { distanceToMakkah(location, usesMiles(context)) }
    Fact("${bearing.roundToInt() % 360}°", tr(R.string.qiblaFromNorth), Modifier.weight(1f))
    Box(Modifier.width(1.dp).height(34.dp).background(homeLine))
    Fact(distance, tr(R.string.qiblaToMakkah), Modifier.weight(1f))
}

@Composable
private fun Fact(value: String, name: String, modifier: Modifier) = Column(modifier.semantics(mergeDescendants = true) {}, horizontalAlignment = Alignment.CenterHorizontally) {
    Txt(value, style(20.sp, homeInk, FontWeight.SemiBold, AppFonts.sans, 1.24f).merge(tabularFigures).copy(textDirection = TextDirection.Ltr), maxLines = 1)
    Txt(name, homeStyle(13, 16, homeSoft), maxLines = 1)
}

/** Whether roads are in miles here: by the phone's region, but many phones elsewhere are left on "English (United States)", so by the mobile network's country too. */
private fun usesMiles(context: Context): Boolean {
    val network = context.getSystemService(TelephonyManager::class.java)?.networkCountryIso.orEmpty()
    return listOf(Resources.getSystem().configuration.locales[0].country, network).all { it.isEmpty() || it.uppercase(Locale.ROOT) in setOf("US", "GB", "LR") }
}

/** In kilometres or [miles]. */
private fun distanceToMakkah(location: UserLocation, miles: Boolean): String {
    val metres = FloatArray(1)
    Location.distanceBetween(location.latitude, location.longitude, KAABA_LAT, KAABA_LNG, metres)
    return "%,d %s".format(Locale.ENGLISH, (metres[0] / if (miles) 1609.344f else 1000f).roundToInt(), if (miles) "mi" else "km")
}
