package com.satechdev.rafeeqapp.screens

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.roundToInt
import kotlin.math.sin

/*
 * The sky over Prayer times and the Hijri calendar: a mosque's outline, the sun or the moon on
 * its way over it, and the moon as it stands on a given night. The same on iOS (SkyArt.swift).
 */

/** A mosque's outline standing on [at], drawn at [scale] of its own 184 across. */
internal fun DrawScope.mosque(at: Offset, scale: Float, color: Color) = withTransform({ translate(at.x, at.y); scale(scale, scale, Offset.Zero) }) {
    fun dome(x: Float, y: Float, r: Float) {
        val path = Path().apply {
            moveTo(x - r, y)
            cubicTo(x - r * 1.18f, y - r * .75f, x - r * .35f, y - r * 1.05f, x, y - r * 1.62f)
            cubicTo(x + r * .35f, y - r * 1.05f, x + r * 1.18f, y - r * .75f, x + r, y)
            close()
        }
        drawPath(path, color)
        drawRect(color, Offset(x - .7f, y - r * 1.95f), Size(1.4f, r * .4f))
        drawCircle(color, r * .07f + .8f, Offset(x, y - r * 2))
    }
    fun minaret(x: Float, h: Float, w: Float) {
        drawPath(Path().apply { moveTo(x - w, 0f); lineTo(x - w * .72f, -h); lineTo(x + w * .72f, -h); lineTo(x + w, 0f); close() }, color)
        drawRoundRect(color, Offset(x - w * 1.5f, -h * .98f), Size(w * 3, w * .7f), CornerRadius(1f))
        drawRoundRect(color, Offset(x - w * 1.4f, -h * .55f), Size(w * 2.8f, w * .6f), CornerRadius(1f))
        drawRect(color, Offset(x - w * .55f, -h - w * 2.6f), Size(w * 1.1f, w * 2.6f))
        dome(x, -h - w * 2.4f, w * .95f)
    }
    minaret(-92f, 92f, 5f); minaret(92f, 92f, 5f); minaret(-58f, 66f, 3.6f); minaret(58f, 66f, 3.6f)
    drawRect(color, Offset(-80f, -24f), Size(160f, 26f))
    drawRect(color, Offset(-34f, -42f), Size(68f, 44f))
    dome(0f, -42f, 30f); dome(-44f, -24f, 14f); dome(44f, -24f, 14f)
}

/** The moon's age on the evening of [date], from 0 (new) through a half (full) to 1, counted from a known new moon. */
internal fun moonPhase(date: LocalDate): Float {
    val evening = date.atTime(19, 0).atZone(ZoneId.systemDefault()).toInstant()
    val days = (evening.epochSecond - Instant.parse("2000-01-06T18:14:00Z").epochSecond) / 86_400.0
    val months = days / 29.530588853
    return (months - floor(months)).toFloat()
}

/** The lit part of a moon of radius [r]: from the right while it grows, on the left as it wanes. */
private fun litPath(c: Offset, r: Float, phase: Float) = Path().apply {
    val grows = phase < .5f
    val x = r * cos(2 * PI.toFloat() * phase)
    val whole = Rect(c, r)
    moveTo(c.x, c.y - r)
    arcTo(whole, -90f, if (grows) 180f else -180f, false)
    val inner = Rect(c.x - abs(x), c.y - r, c.x + abs(x), c.y + r)
    if (abs(x) < .01f) lineTo(c.x, c.y - r) else arcTo(inner, 90f, if (x > 0 == grows) -180f else 180f, false)
    close()
}

/** The moon at its [phase]; [turning] while it goes from one to another, drawn more simply; at its whole [light] or fainter. */
internal fun DrawScope.moon(c: Offset, r: Float, phase: Float, turning: Boolean = false, light: Float = 1f) {
    val picture = MoonPicture.at(phase, small = turning || r < 90) ?: return
    val side = (r * 2).roundToInt()
    drawImage(picture, dstOffset = IntOffset((c.x - r).roundToInt(), (c.y - r).roundToInt()), dstSize = IntSize(side, side), alpha = light, filterQuality = FilterQuality.Medium)
}

/** A phase that can be seen: the thinnest crescent, when the moon itself would be all but dark. */
internal fun seenPhase(phase: Float) = if (phase < .5f) phase.coerceAtLeast(.1f) else phase.coerceAtMost(.9f)

/** The light about a moon or a lamp, gone at [r]. */
internal fun DrawScope.glow(at: Offset, r: Float, color: Color) = drawCircle(Brush.radialGradient(listOf(color, color.copy(alpha = 0f)), at, r), r, at)

/** A day's own small moon. */
internal fun DrawScope.smallMoon(phase: Float, dark: Color, lit: Color) {
    val r = size.minDimension / 2
    drawCircle(dark, r, center)
    drawPath(litPath(center, r, phase), lit)
}

/** Small stars scattered over the top [share] of the sky, always the same ones, at their [light], and none where [words] are written. */
internal fun DrawScope.stars(count: Int, share: Float, light: Float = 1f, words: (Offset) -> Boolean) {
    var q = 7L
    fun next(): Float { q = q * 16807 % 2147483647; return q % 10007 / 10007f }
    repeat(count) {
        val color = Color.White.copy(alpha = (.22f + .6f * next()) * light)
        val r = (.5f + .8f * next()).dp.toPx()
        val at = Offset(next() * size.width, next() * size.height * share)
        if (!words(at)) drawCircle(color, r, at)
    }
}

/** A sky's colours, from its top to the ground, and the mosques' before it. */
private class SkyTone(val top: Color, val high: Color, val low: Color, val ground: Color, val near: Color, val far: Color) {
    val stops get() = arrayOf(0f to top, .45f to high, .78f to low, 1f to ground)
    fun mix(o: SkyTone, t: Float) = SkyTone(lerp(top, o.top, t), lerp(high, o.high, t), lerp(low, o.low, t), lerp(ground, o.ground, t), lerp(near, o.near, t), lerp(far, o.far, t))

    companion object {
        val Day = SkyTone(Color(0xFF2F74BB), Color(0xFF7FB2DD), Color(0xFFCFE4F0), Color(0xFFF3E3C4), Color(0xFF3D5470), Color(0xFF7E9AB2))
        val Afternoon = SkyTone(Color(0xFF3E7FC0), Color(0xFF8FBCE0), Color(0xFFFBD9A6), Color(0xFFF3A66B), Color(0xFF5B3740), Color(0xFFC08B74))
        val Dusk = SkyTone(Color(0xFF2C2F6B), Color(0xFF8D5C93), Color(0xFFF0956B), Color(0xFFFAC98A), Color(0xFF38223C), Color(0xFF8A5266))
        val Dawn = SkyTone(Color(0xFF24366F), Color(0xFF7C7DB4), Color(0xFFF0B7A0), Color(0xFFFBE0B5), Color(0xFF3B2F4F), Color(0xFF8C7391))
        val Night = SkyTone(Color(0xFF0C1330), Color(0xFF1B2757), Color(0xFF33407A), Color(0xFF4C5490), Color(0xFF0B1028), Color(0xFF232C58))
    }
}

/**
 * Where the light is on its way: [at] from 0 to 1 along the arc, in the [day] from Fajr to
 * Maghrib (the sun) or in the night from Maghrib to Fajr (the moon at its [phase]); [marks] are
 * the prayers' places on the arc. The way goes from left to right in Urdu too, as in the sky.
 */
internal class SkyPlace(val day: Boolean, val at: Float, val marks: List<Float>, val phase: Float)

@Composable
internal fun SkyScene(place: SkyPlace, modifier: Modifier = Modifier) = Canvas(modifier.fillMaxSize()) {
    val tone = when {
        !place.day -> SkyTone.Night
        place.at < .12f -> SkyTone.Dawn.mix(SkyTone.Day, (place.at / .12f - .4f).coerceIn(0f, 1f))
        place.at < .62f -> SkyTone.Day
        place.at < .8f -> SkyTone.Day.mix(SkyTone.Afternoon, (place.at - .62f) / .18f)
        else -> SkyTone.Afternoon.mix(SkyTone.Dusk, (place.at - .8f) / .2f)
    }
    val u = 1.dp.toPx()
    drawRect(Brush.verticalGradient(*tone.stops))
    if (!place.day) stars(90, .72f) { it.y < 88 * u && (it.x < size.width * .42f || it.x > size.width * .56f) }
    // Low clouds, thin and soft.
    if (place.day) listOf(Triple(.18f, .45f, .2f), Triple(.82f, .36f, .22f), Triple(.52f, .6f, .4f)).forEach { (x, y, w) ->
        withTransform({ translate(size.width * x, size.height * y); scale(1f, .11f, Offset.Zero) }) {
            val r = size.width * w
            drawCircle(Brush.radialGradient(listOf(Color.White.copy(alpha = .5f), Color.White.copy(alpha = 0f)), Offset.Zero, r), r, Offset.Zero)
        }
    }
    val foot = size.height - 74 * u
    val rise = size.height - 156 * u
    fun on(t: Float) = Offset(26 * u + (size.width - 52 * u) * t, foot - rise * sin(PI.toFloat() * t))
    val way = Path().apply { for (i in 0..60) on(i / 60f).let { if (i == 0) moveTo(it.x, it.y) else lineTo(it.x, it.y) } }
    drawPath(way, Color.White.copy(alpha = .6f), style = Stroke(1.6f * u, cap = StrokeCap.Round, pathEffect = PathEffect.dashPathEffect(floatArrayOf(.1f, 7 * u))))
    val light = on(place.at.coerceIn(0f, 1f))
    place.marks.forEach { if (abs(it - place.at) > .045f) drawCircle(Color.White, 4 * u, on(it)) }
    if (place.day) {
        drawCircle(Brush.radialGradient(0f to Color(0xFFFFE9AE).copy(alpha = .8f), 1f to Color(0xFFFFD98A).copy(alpha = 0f), center = light, radius = 58 * u), 58 * u, light)
        drawCircle(Brush.radialGradient(.55f to Color.White, 1f to Color(0xFFFFF3CC), center = light, radius = 14 * u), 14 * u, light)
    } else {
        drawCircle(Brush.radialGradient(listOf(Color(0xFFFFEFC0).copy(alpha = .3f), Color(0xFFFFEFC0).copy(alpha = 0f)), light, 46 * u), 46 * u, light)
        moon(light, 17 * u, place.phase)
    }
    mosque(Offset(size.width * .17f, size.height + 4 * u), .5f * u, tone.far.copy(alpha = .55f))
    mosque(Offset(size.width * .87f, size.height + 4 * u), .55f * u, tone.far.copy(alpha = .55f))
    mosque(Offset(size.width / 2, size.height + 2 * u), .86f * u, tone.near)
}
