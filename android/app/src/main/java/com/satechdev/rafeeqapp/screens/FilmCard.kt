package com.satechdev.rafeeqapp.screens

import android.graphics.Paint as NativePaint
import android.os.Build
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PointMode
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.text.font.FontWeight
import com.satechdev.rafeeqapp.ui.AppFonts
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.min
import kotlin.math.sin

/*
 * The film's one card, and the bead that sits on it: the azan's notification, an ayah, the Qibla, the
 * month with its moon, a day of Ramadan and Ramadan's calendar, each turning into the next.
 */

/** Where the card first opens. */
internal const val CARD_Y = 332f
private const val WIDE = 345f
private const val MID = FILM_WIDE / 2
private const val TURN = .95f

private class Shape(val y: Float, val tall: Float, val corner: Float)
private val shapes = listOf(Shape(332f, 72f, 24f), Shape(330f, 140f, 26f), Shape(330f, 262f, 30f), Shape(330f, 214f, 30f), Shape(336f, 300f, 30f), Shape(338f, 330f, 30f))

private class Bead(val x: Float, val y: Float, val size: Float)
private val beads = listOf(Bead(59f, 332f, 42f), Bead(MID, 260f, 50f), Bead(MID, 461f, 76f), Bead(284f, 330f, 132f), Bead(318f, 224f, 56f), Bead(309f, 228f, 66f))

private val grounds = listOf(Color(0xF5FFFFFF), Color(0xFFFFFBF1), Color(0xFFDDE4EC), Color(0xFF1B2852), Color(0xFF2C2560), Color.White)
private val Cream = Color(0xFFFFF3D6)
private val Teal = Color(0xFF0F5E59)
private val Gold = Color(0xFFD2A650)

private val shadow = NativePaint(NativePaint.ANTI_ALIAS_FLAG)

/** The soft shade under something round-cornered. Android before 9 can't draw one here, and does without. */
internal fun DrawScope.shade(x: Float, y: Float, wide: Float, tall: Float, corner: Float, down: Float, blur: Float, color: Color) {
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.P || color.alpha < .01f) return
    shadow.color = color.toArgb()
    shadow.maskFilter = android.graphics.BlurMaskFilter(blur, android.graphics.BlurMaskFilter.Blur.NORMAL)
    drawContext.canvas.nativeCanvas.drawRoundRect(x, y + down, x + wide, y + tall + down, corner, corner, shadow)
}

internal fun DrawScope.card(kit: FilmKit, t: Float) {
    if (t < FilmTime.AZAN || t > FilmTime.DAWN + .55f) return
    val turns = FilmTime.turns
    val k = turns.indexOfLast { it <= t }.coerceAtLeast(0)
    val since = part(t, turns[k], turns[k] + TURN)
    val p = if (k > 0) spring(since) else 1f
    val before = shapes[(k - 1).coerceAtLeast(0)]
    val now = shapes[k]
    val open = spring(part(t, FilmTime.AZAN, FilmTime.AZAN + .85f))
    var wide = WIDE
    var tall = mix(before.tall, now.tall, p)
    var corner = mix(before.corner, now.corner, p)
    if (t < 4.4f) {
        wide = mix(42f, WIDE, open)
        tall = mix(42f, 72f, (open * 1.4f).coerceIn(0f, 1.05f))
        corner = mix(21f, 24f, open)
    }
    val shut = both(part(t, FilmTime.DAWN, FilmTime.DAWN + .55f))
    val y = mix(before.y, now.y, p) + shut * 46
    val alpha = part(t, FilmTime.AZAN, FilmTime.AZAN + .1f) * (1 - shut)
    val left = MID - wide / 2
    val top = y - tall / 2

    scale(1 - .1f * shut, 1 - .1f * shut, Offset(MID, y)) {
        shade(left, top, wide, tall, corner, 14f, 20f, Color(0xFF08102C).copy(alpha = .28f * alpha))
        layer(Rect(left - 2, top - 2, left + wide + 2, top + tall + 2), alpha) {
            val edge = Path().apply { addRoundRect(RoundRect(left, top, left + wide, top + tall, CornerRadius(corner))) }
            drawPath(edge, grounds[k])
            clipPath(edge) {
                translate(MID - WIDE / 2, top) {
                    // What was on it goes only once what comes covers it.
                    if (k == 0) azan(kit, t)
                    if (k > 0 && t < turns[k] + .62f) face(kit, k - 1, t, tall)
                    if (k > 0) layer(Rect(-2f, -2f, WIDE + 2, tall + 2), soft(part(t, turns[k] + .12f, turns[k] + .55f))) { face(kit, k, t, tall) }
                }
            }
        }
    }
    // The light that goes out from it as the Qibla is found.
    val ring = part(t, FilmTime.QIBLA + 1.95f, FilmTime.QIBLA + 2.85f)
    if (ring > 0 && ring < 1) drawRoundRect(
        Color(0xFFFFE9B4), Offset(left - ring * 14, top - ring * 14), Size(wide + ring * 28, tall + ring * 28), CornerRadius(corner + ring * 14), Stroke(3f), .75f * (1 - ring),
    )
    bead(kit, t, k, p, both(part(t, turns[k], turns[k] + TURN * .85f)), open, shut)
}

private fun DrawScope.face(kit: FilmKit, k: Int, t: Float, tall: Float) = when (k) {
    0 -> azan(kit, t)
    1 -> ayah(kit, t)
    2 -> qibla(kit, t)
    3 -> month(kit, t, tall)
    4 -> ramadan(kit, t)
    else -> years(kit, t)
}

/** The notification that comes with the azan. */
private fun DrawScope.azan(kit: FilmKit, t: Float) {
    val here = part(t, 3.8f, 4.2f)
    val gone = part(t, FilmTime.AYAH - .02f, FilmTime.AYAH + .28f)
    val alpha = soft(here) * (1 - gone)
    val y = (1 - out(here)) * 18 - gone * 14
    val ink = Color(0xFF111111)
    words(kit, kit.lines.prayer, kit.at(70f, WIDE), y + 24.5f, 15.5f, ink, 18f, FontWeight.SemiBold, alpha = alpha)
    words(kit, kit.lines.now, kit.at(WIDE - 16, WIDE), y + 24.5f, 13f, Color(0xFF6B7280), 15f, align = 1, alpha = alpha)
    words(kit, kit.lines.azan, kit.at(70f, WIDE), y + 46f, 15.5f, ink, 17f, alpha = alpha)
}

/** An ayah, unrolled from the right, and what it means. */
private fun DrawScope.ayah(kit: FilmKit, t: Float) {
    drawRect(grounds[1], size = Size(WIDE, 400f))
    val shown = soft(part(t, FilmTime.AYAH + .32f, FilmTime.AYAH + 1.35f))
    val gone = part(t, FilmTime.QIBLA, FilmTime.QIBLA + .25f)
    val draw: DrawScope.() -> Unit = { words(kit, AYAH_TEXT, WIDE / 2, 61f, 36f, Color(0xFF0A4A45), align = 0, alpha = 1 - gone, face = AppFonts.khatt) }
    if (shown >= 1) draw() else masked(Rect(0f, 14f, WIDE, 108f), written(20f, WIDE - 40, shown, .2f), draw)
    val here = part(t, FilmTime.AYAH + 1.15f, FilmTime.AYAH + 1.65f)
    words(kit, kit.lines.ayah, WIDE / 2, 112 + (1 - out(here)) * 9, 15.5f, Color(0xFF5B4A2A), 19f, align = 0, alpha = soft(here) * (1 - part(t, FilmTime.QIBLA, FilmTime.QIBLA + .2f)))
}

private const val AYAH_TEXT = "فَاِنَّ مَعَ الْعُسْرِ يُسْرًا"

// The app's own view of the Qibla (QiblaScene): its measures on this card.
private const val VIEW = 272f
private const val UNIT = .86f
private const val EYE = VIEW * .845f - 82 * UNIT
private const val FOOT = EYE + 23 * UNIT
private const val DEGREE = WIDE / 112
private const val FAR = DEGREE * .88f * 180

/** The app's view of the Qibla as the phone turns to it, and the evening coming on once it is found. */
private fun DrawScope.qibla(kit: FilmKit, t: Float) {
    val off = FilmTime.qiblaOff(t)
    val dusk = soft(part(t, FilmTime.QIBLA + 2.9f, FilmTime.QIBLA + 4.1f))
    val views = kit.pictures?.views
    if (dusk < 1) view(views?.get(0), listOf(Color(0xFF9DBBE2), Color(0xFFE3C9BE), Color(0xFFF9D3A0)), off)
    if (dusk > 0) layer(Rect(0f, 0f, WIDE, 270f), dusk) { view(views?.get(1), listOf(Color(0xFF000B32), Color(0xFF04113C), Color(0xFF0A1A4C)), off) }
    val light = .34f * hump(part(t, FilmTime.QIBLA + 1.9f, FilmTime.QIBLA + 3.2f))
    if (light > .01f) drawRect(
        Brush.radialGradient(.34f to Color(0x00FFECBE), .6f to Color(0xFFFFECBE).copy(alpha = light), 1f to Color(0x00FFECBE), center = Offset(WIDE / 2, 110f), radius = 230f),
        size = Size(WIDE, 270f),
    )
    val facing = part(t, FilmTime.QIBLA + 1.9f, FilmTime.QIBLA + 2.3f)
    val alpha = soft(part(t, FilmTime.QIBLA + .5f, FilmTime.QIBLA + .9f))
    val wide = mix(128f, if (kit.rtl) 206f else 190f, spring(facing))
    drawRoundRect(mix(Color.White, Color(0xFF0F7370), facing), Offset((WIDE - wide) / 2, 14f), Size(wide, 34f), CornerRadius(17f), alpha = .95f * alpha)
    val turn = abs(off).toInt()
    // A mark keeps the degrees in their place in an Urdu line.
    words(kit, (if (kit.rtl) "\u200F" else "") + "$turn° · ${kit.lines.turn}", WIDE / 2, 31f, 15f, Color(0xFF17233F), 17f, FontWeight.SemiBold, 0, alpha * (1 - part(facing, 0f, .4f)))
    words(kit, kit.lines.facing, WIDE / 2, 31f, 15f, Color.White, 17f, FontWeight.SemiBold, 0, alpha * part(facing, .45f, 1f))
}

private fun DrawScope.view(all: FilmQibla?, sky: List<Color>, off: Float) {
    drawRect(Brush.verticalGradient(0f to sky[0], .45f to sky[1], .68f to sky[2], startY = 0f, endY = 262f), size = Size(WIDE, 272f))
    if (all == null) return
    for (i in -1..1) {
        val x = (WIDE - FAR) / 2 + i * FAR + off * DEGREE * .88f
        if (i == 0) picture(all.arcade, x - .5f, FOOT - FAR / 3 * .92f, FAR + 1, FAR / 3)
        else scale(-1f, 1f, Offset(x + FAR / 2, 0f)) { picture(all.arcade, x - .5f, FOOT - FAR / 3 * .92f, FAR + 1, FAR / 3) }
    }
    for (i in -1..1) picture(all.floor, (WIDE - DEGREE * 120) / 2 + i * DEGREE * 120 + off * DEGREE, FOOT - 4, DEGREE * 120 + 1, VIEW - FOOT + 14)
    val near = 1 - min(abs(off) / 60, 1f)
    val k = UNIT * (.86f + .14f * soft(near))
    withTransform({ translate(WIDE / 2 + off * DEGREE, EYE); scale(k, k, Offset.Zero) }) {
        picture(all.beyond, -400f, 10f, 800f, 60f)
        val at = Offset(0f, 82 - 8f)
        scale(1f, .16f, at) { drawCircle(Brush.radialGradient(0f to Color.Black.copy(alpha = .42f), .7f to Color.Black.copy(alpha = .3f), 1f to Color.Transparent, center = at, radius = 100f), 100f, at) }
        picture(all.kaaba, -97f, 82 - 194 * .732f, 194f, 194 * .732f)
        picture(all.before, -400f, 35f, 800f, 160f)
    }
}

private val specks = run {
    var q = 97L
    fun next(): Float { q = q * 16807 % 2147483647; return q / 2147483647f }
    List(60) { floatArrayOf(next() * WIDE, next() * 214, .3f + next() * .7f, .2f + next() * .6f) }
}

/** The days from 1 Rajab to 1 Ramadan, going by as on a wheel beside their moon. */
private fun DrawScope.month(kit: FilmKit, t: Float, tall: Float) {
    drawRect(Brush.verticalGradient(0f to Color(0xFF0C1330), .7f to Color(0xFF25346A), 1f to Color(0xFF4C5490), startY = 0f, endY = tall), size = Size(WIDE, tall))
    specks.forEach { (x, y, r, a) -> drawCircle(Color.White, r, Offset(x, y), a) }
    val gone = part(t, FilmTime.RAMADAN, FilmTime.RAMADAN + .25f)
    if (gone >= 1) return
    val now = FilmTime.daysGone(t)
    for (day in floor(now - 2.6f).toInt()..(now + 3).toInt()) {
        val z = day - now
        val a = abs(z)
        if (day < 0 || a > 2.4f) continue
        val y = tall / 2 + z * 46
        val edge = part(min(y, tall - y), 4f, tall * .34f)
        words(kit, "${day % 30 + 1} ${kit.lines.months[day / 30]}", kit.at(24f, WIDE), y, 31f, Color.White, 33f, FontWeight.Bold, alpha = (1 - a * .42f) * edge * (1 - gone), scale = mix(1f, .66f, a.coerceAtMost(1f)))
    }
}

/** The first day of Ramadan from suhoor to iftar, with what is said at each. */
private fun DrawScope.ramadan(kit: FilmKit, t: Float) {
    val day = both(part(t, FilmTime.RAMADAN + 2, FilmTime.RAMADAN + 3.2f))
    val sky = Size(WIDE, 340f)
    drawRect(Brush.verticalGradient(0f to Color(0xFF16224C), .6f to Color(0xFF3E4A8A), 1f to Color(0xFF7E6AA0), startY = 0f, endY = 300f), size = sky)
    drawRect(Brush.verticalGradient(0f to Color(0xFF231650), .6f to Color(0xFF5E3580), 1f to Color(0xFFA85A7A), startY = 0f, endY = 300f), size = sky, alpha = soft(part(day, .35f, 1f)))
    val alpha = 1 - part(t, FilmTime.YEARS - .12f, FilmTime.YEARS + .16f)
    if (alpha <= 0) return
    val coming = kit.ramadans[1]
    val first = coming.days[0]
    val start = kit.at(22f, WIDE)
    val end = kit.at(WIDE - 22, WIDE)
    words(kit, "1 ${kit.lines.months[2]} ${coming.year}", start, 32f, 23f, Color.White, 25f, FontWeight.Bold, alpha = alpha)
    words(kit, kit.words.weekday(first.date), start, 58f, 15f, Color.White, 16f, alpha = .82f * alpha)
    clock(kit, kit.lines.suhoorEnds, first.suhoor, start, -1, alpha * mix(1f, .6f, part(day, .1f, .5f)))
    clock(kit, kit.lines.iftar, first.iftar, end, 1, alpha * mix(.6f, 1f, part(day, .6f, 1f)))
    // The sun between them.
    fun at(u: Float): Offset {
        val x = mix(136f, 209f, u)
        return Offset(kit.at(x, WIDE), (1 - u) * (1 - u) * 138 + 2 * (1 - u) * u * 88 + u * u * 138)
    }
    drawPoints(List(17) { at(it / 16f) }, PointMode.Points, Color.White, 1.6f, StrokeCap.Round, alpha = .5f * alpha)
    val sun = at(day)
    drawCircle(Brush.radialGradient(listOf(Color(0xFFFFE7AE).copy(alpha = .6f), Color(0x00FFE7AE)), sun, 18f), 18f, sun, alpha)
    drawCircle(Color(0xFFFFEFC4), 7f, sun, alpha)
    drawRect(Color.White, Offset(22f, 164f), Size(WIDE - 44, 1f), .2f * alpha)

    val one = out(part(t, FilmTime.RAMADAN + .65f, FilmTime.RAMADAN + 1.2f))
    val over = part(t, FilmTime.RAMADAN + 2.05f, FilmTime.RAMADAN + 2.35f)
    val a = alpha * one * (1 - over)
    val y = (1 - one) * 12 - over * 10
    words(kit, RamadanDuas.SUHOOR, WIDE / 2, 214 + y, 24.5f, Cream, align = 0, alpha = a, face = AppFonts.khatt)
    words(kit, kit.lines.suhoorMeaning, WIDE / 2, (if (kit.rtl) 256 else 263) + y, 14f, Color.White, 17f, align = 0, alpha = .9f * a, line = if (kit.rtl) 0f else 19f)
    val two = out(part(t, FilmTime.RAMADAN + 3.05f, FilmTime.RAMADAN + 3.6f))
    val b = alpha * two
    val low = (1 - two) * 12
    words(kit, RamadanDuas.IFTAR, WIDE / 2, 211 + low, 23f, Cream, align = 0, alpha = b, face = AppFonts.khatt, line = 41f)
    words(kit, kit.lines.iftarMeaning, WIDE / 2, (if (kit.rtl) 268 else 272) + low, 14f, Color.White, 16f, align = 0, alpha = .9f * b, line = if (kit.rtl) 0f else 19f)
}

private fun DrawScope.clock(kit: FilmKit, name: String, time: java.time.LocalTime, x: Float, align: Int, alpha: Float) {
    words(kit, name, x, 101.5f, 14f, Color.White, 17f, FontWeight.Medium, align, alpha)
    val digits = kit.words.time(time)
    val half = kit.words.half(time)
    // A time is read from the left in Urdu too: its AM or PM stays after it.
    val sans = AppFonts.sans
    val wide = kit.layout(digits, 27f, 27f, FontWeight.Bold, sans, 0f, -1).size.width
    val small = kit.layout(half, 13f, 13f, FontWeight.Bold, sans, 0f, -1).size.width
    val left = if ((align < 0) != kit.rtl) x else x - wide - 4 - small
    words(kit, digits, left, 128f, 27f, Color.White, weight = FontWeight.Bold, alpha = alpha, face = sans, mirrored = false)
    words(kit, half, left + wide + 4, 132.5f, 13f, Color.White, weight = FontWeight.Bold, alpha = alpha, face = sans, mirrored = false)
}

/** Ramadan's calendar: the coming one, a look at the next, and back. */
private fun DrawScope.years(kit: FilmKit, t: Float) {
    drawRect(Color.White, size = Size(WIDE, 360f))
    drawRect(Brush.verticalGradient(listOf(Color(0xFF0C1330), Color(0xFF2B3A74)), 0f, 112f), size = Size(WIDE, 112f))
    val at = FilmTime.yearAt(t)
    val way = if (kit.rtl) -1 else 1
    // The three years, the one shown picked out.
    val chips = kit.at(20f, WIDE).let { if (kit.rtl) it - 210 else it }
    drawRoundRect(Color.White, Offset(chips, 69f), Size(210f, 32f), CornerRadius(16f), alpha = .14f)
    fun chip(i: Float) = chips + (if (kit.rtl) 2 - i else i) * 70
    drawRoundRect(Color.White, Offset(chip(at), 69f), Size(70f, 32f), CornerRadius(16f))
    words(kit, kit.lines.day, kit.at(28f, WIDE), 126f, 12.5f, Color(0xFF7B8388), 15f, FontWeight.Medium, 0)
    words(kit, kit.lines.suhoor, kit.at(224f, WIDE), 126f, 12.5f, Color(0xFF7B8388), 15f, FontWeight.Medium, 0)
    words(kit, kit.lines.iftar, kit.at(302f, WIDE), 126f, 12.5f, Color(0xFF7B8388), 15f, FontWeight.Medium, 0)
    kit.ramadans.forEachIndexed { i, ramadan ->
        words(kit, "${ramadan.year}", chip(i.toFloat()) + 35, 85f, 14.5f, mix(Color(0xFFDDE3F2), Color(0xFF17233F), 1 - abs(i - at) * 1.6f), 14.5f, FontWeight.SemiBold, 0, face = AppFonts.sans)
        val z = i - at
        val alpha = soft((1 - abs(z) * 1.9f).coerceIn(0f, 1f))
        if (alpha <= 0) return@forEachIndexed
        val shift = z * 70 * way
        words(kit, "${kit.lines.months[2]} ${ramadan.year}", kit.at(20f, WIDE) + shift, 27f, 22f, Color.White, 24f, FontWeight.Bold, alpha = alpha)
        words(kit, kit.words.span(ramadan.first, ramadan.last), kit.at(20f, WIDE) + shift, 51f, 14f, Color.White, 15f, alpha = .82f * alpha)
        ramadan.days.forEachIndexed { j, day ->
            val here = if (i == 1) out(part(t, FilmTime.YEARS + .35f + j * .06f, FilmTime.YEARS + .9f + j * .06f)) else 1f
            val y = 138 + j * 37f + (1 - here) * 16
            val a = alpha * here
            if (j == 0) drawRoundRect(Color(0xFFE4F1EE), Offset(10 + shift, y), Size(WIDE - 20, 35f), CornerRadius(12f), alpha = a)
            val mid = y + 17.5f
            val ink = Color(0xFF111111)
            words(kit, "${j + 1}", kit.at(28f, WIDE) + shift, mid, 15f, Color(0xFF0F7370), 15f, FontWeight.Bold, 0, a, AppFonts.sans)
            words(kit, kit.words.short(day.date), kit.at(54f, WIDE) + shift, mid, 15f, Color(0xFF3C4347), 16f, alpha = a)
            words(kit, kit.words.time(day.suhoor), kit.at(224f, WIDE) + shift, mid, 15f, ink, 15f, FontWeight.Medium, 0, a, AppFonts.sans)
            words(kit, kit.words.time(day.iftar), kit.at(302f, WIDE) + shift, mid, 15f, ink, 15f, FontWeight.Medium, 0, a, AppFonts.sans)
        }
    }
}

/** What goes all the way through: the app's icon on the notification, the ayah's number, the compass, and the moon. */
private fun DrawScope.bead(kit: FilmKit, t: Float, k: Int, p: Float, turned: Float, open: Float, shut: Float) {
    val before = beads[(k - 1).coerceAtLeast(0)]
    val now = beads[k]
    var x = mix(before.x, now.x, p)
    var y = mix(before.y, now.y, p) - shut * 150
    var side = mix(before.size, now.size, p)
    if (k == 1) y -= hump(turned) * 16
    if (k == 2) y += hump(turned) * 22
    if (k == 3) {
        x = mix(MID, now.x, out(turned)) + hump(turned) * 52
        y = mix(before.y, now.y, soft(turned))
        side = mix(before.size, now.size, turned * turned * turned)
    }
    if (t < 4.4f) {
        x = mix(MID, now.x, open)
        side = mix(20f, now.size, (open * 1.5f).coerceIn(0f, 1.08f))
    }
    if (kit.rtl) x = FILM_WIDE - x
    val alpha = part(t, FilmTime.AZAN, FilmTime.AZAN + .12f) * (1 - shut)
    if (alpha <= 0) return
    val at = Offset(x, y)
    val days = FilmTime.daysGone(t)
    if (k in 1..2) drawCircle(Brush.radialGradient(.5f to Color(0xFF08102C).copy(alpha = .3f), 1f to Color(0x0008102C), center = at + Offset(0f, 4f), radius = side * .64f), side * .64f, at + Offset(0f, 4f), alpha)
    if (k >= 3) {
        // Its light, as much as the moon is full, and none behind its dark side.
        val full = if (k > 3) .05f else .05f + .42f * hump((days % 30) / 29.5f).let { it * it }
        drawCircle(Brush.radialGradient(.6f to Color(0x00FFF0C8), .69f to Color(0xFFFFF0C8).copy(alpha = full), 1f to Color(0x00FFF0C8), center = at, radius = side * .72f), side * .72f, at, alpha)
    }
    val face = k.coerceAtMost(3)
    val change = if (k in 1..3) part(t, FilmTime.turns[k] + .1f, FilmTime.turns[k] + .5f) else 1f
    val swing = when (k) { 1 -> 135f; 2 -> 90f; else -> 0f }
    val box = Rect(at, side / 2 + 2)
    if (face > 0 && change < 1) layer(box, alpha * (1 - soft(part(change, .35f, 1f)))) { rotate(turned * swing, at) { bead(kit, face - 1, t, at, side) } }
    layer(box, alpha * soft(change)) {
        val grown = mix(.8f, 1f, soft(change))
        withTransform({ rotate(if (k < 4) -(1 - turned) * swing else 0f, at); scale(grown, grown, at) }) { bead(kit, face, t, at, side) }
    }
}

private fun DrawScope.bead(kit: FilmKit, which: Int, t: Float, at: Offset, side: Float) {
    if (which == 3) {
        val days = FilmTime.daysGone(t)
        MoonPicture.at(moonAt(days), small = days > 0 && days < 60)?.let { picture(it, at.x - side / 2, at.y - side / 2, side, side) }
        return
    }
    if (which == 0) {
        kit.pictures?.icons?.get(0)?.let { picture(it, at.x - side / 2, at.y - side / 2, side, side) }
        return
    }
    withTransform({ translate(at.x, at.y); scale(side / 100, side / 100, Offset.Zero) }) {
        if (which == 1) {
            for (turn in 0..1) rotate(turn * 45f, Offset.Zero) {
                drawRoundRect(Teal, Offset(-33f, -33f), Size(66f, 66f), CornerRadius(5f))
                drawRoundRect(Gold, Offset(-33f, -33f), Size(66f, 66f), CornerRadius(5f), Stroke(2.5f))
            }
            drawCircle(Teal, 33f, Offset.Zero)
            words(kit, "5", 0f, 0f, 34f, Cream, weight = FontWeight.SemiBold, align = 0, face = AppFonts.sans)
        } else {
            drawCircle(Color.White, 49f, Offset.Zero)
            drawCircle(Teal, 45f, Offset.Zero)
            for (i in 0 until 36) {
                val a = i * PI.toFloat() / 18
                val inner = if (i % 9 == 0) 33f else 37f
                drawLine(Cream, Offset(sin(a) * 41, -cos(a) * 41), Offset(sin(a) * inner, -cos(a) * inner), 1.6f, alpha = if (i % 9 == 0) 1f else .55f)
            }
            rotate(FilmTime.qiblaOff(t), Offset.Zero) { drawPath(needle, Cream) }
        }
    }
}

private val needle = Path().apply { moveTo(0f, -29f); lineTo(10f, 7f); lineTo(0f, 1f); lineTo(-10f, 7f); close() }

/** The moon's phase so many [days] after 1 Rajab: two months of it. */
private fun moonAt(days: Float): Float = (if (days > 30) FilmTime.moonAge(days - 30) else FilmTime.moonAge(days)) % 1f
