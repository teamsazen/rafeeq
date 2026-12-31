package com.satechdev.rafeeqapp.screens

import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Paint
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PointMode
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.LineHeightStyle
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDirection
import androidx.compose.ui.text.style.TextMotion
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.sp
import com.satechdev.rafeeqapp.data.LauncherIcon
import com.satechdev.rafeeqapp.ui.AppFonts
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.exp
import kotlin.math.sign
import kotlin.math.sin

/** The film is laid out on a page this big, and drawn as large as the screen has room for. */
internal const val FILM_WIDE = 393f
internal const val FILM_TALL = 852f
private const val MID = FILM_WIDE / 2

/** The film's lines, in the language of the app. */
internal class FilmLines(val titles: List<String>, val lines: List<String>, val prayer: String, val now: String, val azan: String, val ayah: String, val facing: String, val turn: String,
    val months: List<String>, val suhoorEnds: String, val suhoor: String, val iftar: String, val day: String, val suhoorMeaning: String, val iftarMeaning: String)

/** All that a frame is drawn from. [unit] is the pixels in a point of the page, which begins [left] pixels in. */
internal class FilmKit(
    val pictures: FilmPictures?, val lines: FilmLines, val words: DateWords, val ramadans: List<FilmRamadan>,
    private val measurer: TextMeasurer, val rtl: Boolean, val dark: Boolean, val unit: Float, val left: Float,
) {
    private data class Key(val text: String, val size: Float, val weight: Int, val face: FontFamily, val line: Float, val align: Int)
    private val laid = HashMap<Key, TextLayoutResult>()

    /** The card with its people's way of reading: what is [x] from its start, in a space [wide]. */
    fun at(x: Float, wide: Float) = if (rtl) wide - x else x

    fun layout(text: String, size: Float, urdu: Float, weight: FontWeight, face: FontFamily?, line: Float, align: Int): TextLayoutResult {
        val family = face ?: if (rtl) AppFonts.urdu else AppFonts.sans
        val points = if (rtl && face == null) urdu else size
        return laid.getOrPut(Key(text, points, weight.weight, family, line, align)) {
            measurer.measure(
                text,
                TextStyle(
                    fontSize = points.sp, fontWeight = weight, fontFamily = family, textMotion = TextMotion.Animated,
                    letterSpacing = if (rtl || face != null) 0.sp else (-points * .025f).coerceAtLeast(-.9f).sp, fontFeatureSettings = "tnum",
                    lineHeight = if (line > 0) line.sp else androidx.compose.ui.unit.TextUnit.Unspecified,
                    lineHeightStyle = LineHeightStyle(LineHeightStyle.Alignment.Center, LineHeightStyle.Trim.None),
                    textAlign = if (align == 0) TextAlign.Center else TextAlign.Unspecified,
                    textDirection = if (face === AppFonts.khatt || rtl && face == null) TextDirection.Rtl else TextDirection.Ltr,
                ),
            )
        }
    }
}

/** A line of text with its middle at [y]; [align] -1 begins at [x], 0 is centred on it, 1 ends there. */
internal fun DrawScope.words(
    kit: FilmKit, text: String, x: Float, y: Float, size: Float, color: Color, urdu: Float = size * 1.12f, weight: FontWeight = FontWeight.Normal,
    align: Int = -1, alpha: Float = 1f, face: FontFamily? = null, line: Float = 0f, scale: Float = 1f, mirrored: Boolean = kit.rtl,
) {
    if (alpha <= .004f) return
    val laid = kit.layout(text, size, urdu, weight, face, line, align)
    val from = if (mirrored) -align else align
    val left = when (from) { -1 -> x; 0 -> x - laid.size.width / 2f; else -> x - laid.size.width }
    if (scale == 1f) drawText(laid, color, Offset(left, y - laid.size.height / 2f), alpha.coerceIn(0f, 1f))
    else scale(scale, scale, Offset(x, y)) { drawText(laid, color, Offset(left, y - laid.size.height / 2f), alpha.coerceIn(0f, 1f)) }
}

/** What [draw] draws, as one thing, at [alpha]. */
internal inline fun DrawScope.layer(bounds: Rect, alpha: Float = 1f, draw: DrawScope.() -> Unit) {
    if (alpha <= .004f) return
    val canvas = drawContext.canvas
    canvas.saveLayer(bounds, Paint().also { it.alpha = alpha.coerceIn(0f, 1f) })
    draw()
    canvas.restore()
}

/** The same, seen only as far as [mask] is there. */
internal inline fun DrawScope.masked(bounds: Rect, mask: Brush, draw: DrawScope.() -> Unit) = layer(bounds) {
    draw()
    drawRect(mask, bounds.topLeft, bounds.size, blendMode = BlendMode.DstIn)
}

/** From right to left, as Arabic is written: all of [x]..[x] + [wide] once [t] is 1, its end [edge] of that width soft. */
internal fun written(x: Float, wide: Float, t: Float, edge: Float): Brush {
    val at = t * (1 + edge)
    return Brush.horizontalGradient(listOf(Color.Black, Color.Black.copy(alpha = 0f)), startX = x + wide * (1 - at + edge), endX = x + wide * (1 - at))
}

internal fun DrawScope.picture(image: ImageBitmap, left: Float, top: Float, wide: Float, tall: Float = wide * image.height / image.width, alpha: Float = 1f, tint: ColorFilter? = null) =
    withTransform({ translate(left, top); scale(wide / image.width, tall / image.height, Offset.Zero) }) {
        drawImage(image, IntOffset.Zero, IntSize(image.width, image.height), IntOffset.Zero, IntSize(image.width, image.height), alpha.coerceIn(0f, 1f), colorFilter = tint, filterQuality = FilterQuality.Medium)
    }

/** The mosque as one shape, so that it can be seen through evenly, 184 across and standing on 0. */
internal val mosqueShape = Path().apply {
    // All the same way round, or two that overlap would leave a hole.
    fun box(x: Float, y: Float, w: Float, h: Float) = addRect(Rect(x, y, x + w, y + h), Path.Direction.Clockwise)
    fun dome(x: Float, y: Float, r: Float) {
        moveTo(x - r, y)
        cubicTo(x - r * 1.18f, y - r * .75f, x - r * .35f, y - r * 1.05f, x, y - r * 1.62f)
        cubicTo(x + r * .35f, y - r * 1.05f, x + r * 1.18f, y - r * .75f, x + r, y)
        close()
        box(x - .7f, y - r * 1.95f, 1.4f, r * .4f)
        addOval(Rect(Offset(x, y - r * 2), r * .07f + .8f), Path.Direction.Clockwise)
    }
    fun minaret(x: Float, h: Float, w: Float) {
        moveTo(x - w, 0f); lineTo(x - w * .72f, -h); lineTo(x + w * .72f, -h); lineTo(x + w, 0f); close()
        box(x - w * 1.5f, -h * .98f, w * 3, w * .7f)
        box(x - w * 1.4f, -h * .55f, w * 2.8f, w * .6f)
        box(x - w * .55f, -h - w * 2.6f, w * 1.1f, w * 2.6f)
        dome(x, -h - w * 2.4f, w * .95f)
    }
    minaret(-92f, 92f, 5f); minaret(92f, 92f, 5f); minaret(-58f, 66f, 3.6f); minaret(58f, 66f, 3.6f)
    box(-80f, -24f, 160f, 26f)
    box(-34f, -44f, 68f, 46f)
    dome(0f, -42f, 30f); dome(-44f, -24f, 14f); dome(44f, -24f, 14f)
}

/** The way the light and the sun go, from 0 at the left to 1 at the right. */
private fun way(u: Float) = Offset(mix(34f, 359f, u), 432 - 267 * sin(PI.toFloat() * u))
private val wayDots = List(76) { way(it / 75f) }

private class Star(val x: Float, val y: Float, val r: Float, val phase: Float) { val underCard = x in .16f..(.85f) && y in 205f..425f }
private val sky = run {
    var q = 11L
    fun next(): Float { q = q * 16807 % 2147483647; return q / 2147483647f }
    List(120) { Star(next(), next() * 560, .4f + next(), next()) }
}

private class Hour(val at: Float, top: Long, high: Long, low: Long) { val top = Color(top); val high = Color(high); val low = Color(low) }
private val hours = listOf(
    Hour(0f, 0xFF070D26, 0xFF18244F, 0xFF3F4680), Hour(.1f, 0xFF1B2A5A, 0xFF7A6FA8, 0xFFE9A98C), Hour(.2f, 0xFF4A83BE, 0xFFA9C6DF, 0xFFFFE0B4),
    Hour(.4f, 0xFF2F80C4, 0xFF79B6E0, 0xFFCFE7F1), Hour(.6f, 0xFF4C86BC, 0xFFE9BE8E, 0xFFF3A765), Hour(.7f, 0xFF43397E, 0xFFB2506A, 0xFFEE9A62),
    Hour(.8f, 0xFF1A1D50, 0xFF473A80, 0xFF85587F), Hour(.9f, 0xFF0A1130, 0xFF1E2C63, 0xFF484F8A), Hour(1.02f, 0xFF070D26, 0xFF18244F, 0xFF3F4680),
    Hour(1.1f, 0xFF33406F, 0xFFA98FAE, 0xFFF0C3A4), Hour(1.25f, 0xFFFFFEF9, 0xFFFBF4E0, 0xFFCFE6D4), Hour(9f, 0xFFFFFEF9, 0xFFFBF4E0, 0xFFCFE6D4),
)

private val Ivory = Color(0xFFFFFDF7)
private val Green = Color(0xFF0A4F48)
private val Warm = Color(0xFFFFE9B8)

/** The scene at [t], and past its end, [open] of the way into the first step: the icon at the top, over the page the steps come up on. */
internal fun DrawScope.film(kit: FilmKit, t: Float, open: Float = 0f) = withTransform({ translate(kit.left, 0f); scale(kit.unit, kit.unit, Offset.Zero) }) {
    val from = -kit.left / kit.unit
    val to = from + size.width / kit.unit
    val foot = size.height / kit.unit
    val hour = FilmTime.day(t)
    val night = (if (hour < .2f) 1 - part(hour, .05f, .17f) else part(hour, .7f, .88f)) * (1 - part(hour, 1.02f, 1.14f))
    val dawn = soft(part(hour, 1.06f, 1.25f))
    val lit = part(hour, 1.08f, 1.2f)
    val fold = both(part(t, FilmTime.FOLD, FilmTime.FOLD + 1.05f))
    val dim = if (kit.dark) soft(open.coerceIn(0f, 1f)) else 0f

    // The page the icon is left on; in the dark theme it goes dark as the steps come.
    if (fold > 0) drawRect(
        Brush.verticalGradient(listOf(mix(Color(0xFFFDFCF6), Color(0xFF0B1514), dim), mix(Color(0xFFE9F2EA), Color(0xFF12211F), dim)), 0f, foot),
        Offset(from, 0f), Size(to - from, foot),
    )
    if (t < FilmTime.FOLD + 1.12f) {
        if (fold > 0) {
            // It closes round its middle and becomes the icon.
            val edge = CornerRadius(113 * soft(fold))
            val shape = Path().apply { addRoundRect(RoundRect(mix(from, -44.3f, fold), 134.8f * fold, mix(to, FILM_WIDE + 44.3f, fold), mix(foot, FILM_TALL - 235.6f, fold), edge)) }
            withTransform({ translate(0f, -45.6f * fold); val k = mix(1f, .36545f, fold); scale(k, k, Offset(MID, 375.6f)) }) {
                clipPath(shape) { scene(kit, t, hour, night, dawn, fold, from, to, foot) }
            }
        } else {
            scene(kit, t, hour, night, dawn, fold, from, to, foot)
        }
    }
    lanterns(kit, t)
    name(kit, t, hour, mix(mix(Ivory, Green, lit), Ivory, dim))
    card(kit, t)
    icons(kit, t, open)
    light(t)
    titles(kit, t, open)
}

private fun DrawScope.scene(kit: FilmKit, t: Float, hour: Float, night: Float, dawn: Float, fold: Float, from: Float, to: Float, foot: Float) {
    val i = hours.indexOfLast { it.at <= hour }.coerceIn(0, hours.size - 2)
    val a = hours[i]
    val b = hours[i + 1]
    val m = (hour - a.at) / (b.at - a.at)
    drawRect(
        Brush.verticalGradient(
            0f to mix(a.top, b.top, m), mix(.42f, .5f, fold) to mix(a.high, b.high, m), mix(.72f, .999f, fold) to mix(a.low, b.low, m),
            startY = 134.8f * fold, endY = mix(FILM_TALL, 616.4f, fold),
        ),
        Offset(from - 60, 0f), Size(to - from + 120, foot),
    )
    if (night > 0) sky.forEach { star ->
        val x = mix(from, to, star.x)
        // None where the name is, or the way past the film.
        val skip = if (kit.rtl) x < 97 else x > 296
        if (x in 128f..266f && star.y < 142 || skip && star.y in 36f..112f) return@forEach
        val shown = if (star.underCard) part(t, 3.5f, 4.2f) else 1f
        val alpha = shown * night * part(t, .05f + star.phase * .7f, .5f + star.phase * .7f) * (.35f + .65f * abs(sin(t * 1.1f + star.phase * 9)))
        if (alpha > .01f) drawCircle(Color.White, star.r, Offset(x, star.y), alpha)
    }
    // The way of the light, drawn by it, and on to its other end while the name is written.
    val gone = part(t, FilmTime.DAWN, FilmTime.DAWN + .6f)
    if (gone < 1) {
        val reach = .5f * soft(part(t, .35f, 1.55f)) + .5f * both(part(t, 1.6f, 2.7f))
        val dots = (reach * wayDots.size).toInt().coerceIn(0, wayDots.size)
        if (dots > 0) drawPoints(wayDots.subList(0, dots), PointMode.Points, Color.White, 1.7f, StrokeCap.Round, alpha = .5f * (1 - gone))
    }
    val clouds = .45f * (1 - night) * (1 - part(hour, 1f, 1.02f))
    if (clouds > .01f) for ((x, y, w) in Clouds) {
        val at = Offset(x - t * 9, y)
        scale(1f, .22f, at) { drawCircle(Brush.radialGradient(0f to Color.White, .45f to Color.White.copy(alpha = .75f), 1f to Color.White.copy(alpha = 0f), center = at, radius = w * 1.25f), w * 1.25f, at, clouds) }
    }
    val sun = FilmTime.sun(t)
    val shine = if (t < FilmTime.AZAN - .1f) 0f else part(sun, -.09f, 0f) * (1 - part(sun, 1.02f, 1.1f))
    if (shine > 0) {
        val at = way(sun)
        drawCircle(
            Brush.radialGradient(0f to Color(0xFFFFFEF6), .17f to Color(0xFFFFF6D6), .2f to Color(0xFFFFE9B0).copy(alpha = .55f), .5f to Color(0xFFFFE0A0).copy(alpha = .17f), 1f to Color(0xFFFFE0A0).copy(alpha = 0f), center = at, radius = 130f),
            130f, at, shine,
        )
    }
    // The mosques, near and far, on their ground.
    val noon = soft(part(hour, .18f, .36f)) * (1 - soft(part(hour, .5f, .68f)))
    val ground = mix(mix(mix(Color(0xFF3A2F56), Color(0xFF0B1230), night), Color(0xFF1B5560), noon), Color(0xFF0D5F54), dawn)
    val up = out(part(t, .1f, 1.3f))
    val there = part(t, .05f, .8f)
    if (there > 0) translate(0f, (1 - up) * 70) {
        val drift = sin(t * .3f) * 6
        val far = mix(Color(0xFF101A3A), Color(0xFF7DB8A4), dawn)
        fun stand(x: Float, y: Float, k: Float, color: Color, alpha: Float) = withTransform({ translate(x, y); scale(k, k, Offset.Zero) }) { drawPath(mosqueShape, color, alpha) }
        val haze = mix(.3f, .45f, dawn) * there
        stand(42 + drift, 608.3f, 1.143f, far, haze)
        stand(361 + drift, 608.4f, 1.19f, far, haze)
        // More of them on a screen wider than the page.
        var past = 1
        while (-277 * past + 42f > from - 130) { stand(42 - 277f * past + drift, 608.3f, 1.143f, far, haze); stand(361 + 277f * past + drift, 608.4f, 1.19f, far, haze); past++ }
        stand(196.2f - drift * .3f, 607.2f, 1.5238f, ground, there)
        drawRect(ground, Offset(from - 60, 603f), Size(to - from + 120, foot - 603 + 80), there)
    }
    val written = soft(part(t, FilmTime.DAWN + 1.15f, FilmTime.DAWN + 2f))
    val mark = kit.pictures?.mark
    if (written > 0 && mark != null) {
        if (written >= 1) picture(mark, 73.3f, 165f, FilmPictures.MARK)
        else masked(Rect(66f, 158f, 328f, 426f), written(73f, 248f, written, .24f)) { picture(mark, 73.3f, 165f, FilmPictures.MARK) }
    }
}

private val Clouds = listOf(Triple(60f, 200f, 70f), Triple(320f, 150f, 90f), Triple(210f, 285f, 110f), Triple(500f, 220f, 80f), Triple(690f, 180f, 90f))

/** Ramadan's lanterns: let down, swinging a little, and drawn up again at its end. */
private fun DrawScope.lanterns(kit: FilmKit, t: Float) {
    if (t < FilmTime.RAMADAN || t > FilmTime.DAWN + 1) return
    val since = t - FilmTime.RAMADAN
    Lanterns.forEachIndexed { j, (from, y, k) ->
        val x = kit.at(from, FILM_WIDE)
        val down = part(t, FilmTime.RAMADAN + .15f + j * .13f, FilmTime.RAMADAN + 1.35f + j * .13f)
        if (down <= 0) return@forEachIndexed
        val swing = sin(since * 2.1f + j * 1.7f) * 3.4f * exp(-since * .55f) * part(since, .2f, .8f)
        val lift = -230 * (1 - spring(down)) - 230 * both(part(t, FilmTime.DAWN - .05f + j * .05f, FilmTime.DAWN + .55f + j * .05f))
        withTransform({ translate(0f, lift); rotate(swing, Offset(x, -20f)); translate(x, y); scale(k, k, Offset.Zero) }) { lantern(-y / k - 60) }
    }
}

private val Lanterns = listOf(Triple(44f, 128f, 1.05f), Triple(90f, 72f, .72f), Triple(300f, 136f, .85f))
private val lanternTop = Path().apply { moveTo(-6f, -17f); quadraticTo(0f, -27f, 6f, -17f); close() }
private val lanternBody = Path().apply { moveTo(-10f, -14f); lineTo(-13f, 8f); lineTo(-8f, 18f); lineTo(8f, 18f); lineTo(13f, 8f); lineTo(10f, -14f); close() }
private val lanternGlass = Path().apply { moveTo(-7f, -11f); lineTo(-9f, 7f); lineTo(-5f, 14f); lineTo(5f, 14f); lineTo(9f, 7f); lineTo(7f, -11f); close() }

private fun DrawScope.lantern(rope: Float) {
    drawLine(Color(0xFFE3BE6A), Offset(0f, rope), Offset(0f, -22f), 1.2f)
    drawCircle(Brush.radialGradient(listOf(Color(0xFFFFD98A).copy(alpha = .42f), Color(0xFFFFD98A).copy(alpha = 0f)), Offset.Zero, 40f), 40f, Offset.Zero)
    drawPath(lanternTop, Color(0xFFD2A650))
    drawPath(lanternBody, Color(0xFFB7822C))
    drawPath(lanternGlass, Color(0xFFFFE9AE))
    drawLine(Color(0xFFB7822C), Offset(0f, -11f), Offset(0f, 14f), 1.5f)
    drawLine(Color(0xFFB7822C), Offset(-9f, 2f), Offset(9f, 2f), 1.5f)
    drawLine(Color(0xFFF1D48E), Offset(-10f, -14f), Offset(10f, -14f), 2.6f, StrokeCap.Round)
    drawLine(Color(0xFFF1D48E), Offset(-8f, 18f), Offset(8f, 18f), 2.6f, StrokeCap.Round)
}

/** The app's name: written from the right by the light, then small at the top, where it stays. */
private fun DrawScope.name(kit: FilmKit, t: Float, hour: Float, color: Color) {
    val pictures = kit.pictures ?: return
    if (t < 1.6f) return
    val written = soft(part(t, 1.62f, 2.55f))
    val moved = both(part(t, 2.75f, 3.6f))
    val k = mix(1f, .345f, moved)
    val x = MID - 115 * k
    val y = mix(232f, 58f, moved)
    val glow = .55f * written * (1 - moved)
    if (glow > 0) {
        val at = Offset(MID, y + 88 * k)
        val r = 150 * mix(.9f, .35f, moved)
        scale(1f, .83f, at) { drawCircle(Brush.radialGradient(listOf(Color(0xFFFFF4D6), Color(0xFFFFF4D6).copy(alpha = 0f)), at, r), r, at, glow) }
    }
    withTransform({ translate(x, y); scale(k, k, Offset.Zero) }) {
        val wide = FilmPictures.NAME
        val tall = wide * pictures.name.height / pictures.name.width
        val shade = .4f * moved * (1 - part(hour, 1f, 1.1f))
        if (shade > 0) picture(pictures.nameShade, -FilmPictures.SHADE, -FilmPictures.SHADE + 4, wide + FilmPictures.SHADE * 2, alpha = shade)
        val tint = ColorFilter.tint(color)
        if (written >= 1) picture(pictures.name, 0f, 0f, wide, tall, tint = tint)
        else masked(Rect(0f, 0f, wide, tall), written(0f, wide, written, .25f)) { picture(pictures.name, 0f, 0f, wide, tall, tint = tint) }
    }
}

/** The light: up its way to the top, where it writes the name, then down, where it opens as a card. */
private fun DrawScope.light(t: Float) {
    val opened = part(t, FilmTime.AZAN, FilmTime.AZAN + .25f)
    if (opened >= 1 || t < .3f) return
    val climb = soft(part(t, .35f, 1.55f))
    val fall = soft(part(t, 2.95f, 3.55f))
    val top = way(.5f)
    val at = if (fall > 0) Offset(MID, mix(top.y, CARD_Y, fall * fall)) else way(.5f * climb)
    if (climb < 1) for (j in 15 downTo 0) {
        val back = 1 - j / 16f
        drawCircle(Color(0xFFFFF3D0), 3.4f * back, way((.5f * climb - j * .006f * (1 - climb * .4f)).coerceAtLeast(0f)), .42f * back * part(t, .4f, .7f))
    } else if (fall > 0) for (j in 13 downTo 0) {
        val w = (fall - j * .02f).coerceAtLeast(0f)
        drawCircle(Color(0xFFFFF3D0), 3.2f * (1 - j / 14f), Offset(MID, mix(top.y, CARD_Y, w * w)), .4f * (1 - j / 14f))
    }
    val pulse = exp(-((t - 1.62f) / .22f).let { it * it })
    val r = 46 * (1 + pulse * 1.7f + opened * 1.2f) * if (t > 1.6f && t < 3) mix(1f, .8f, part(t, 1.7f, 2f)) else 1f
    drawCircle(
        Brush.radialGradient(0f to Color.White, .12f to Color(0xFFFFF8E0).copy(alpha = .95f), .3f to Warm.copy(alpha = .35f), 1f to Warm.copy(alpha = 0f), center = at, radius = r),
        r, at, part(t, .3f, .5f) * (1 - opened),
    )
}

/** The app's own icon first and last, the others passing between, a glimpse of what can be chosen in Settings. */
private fun DrawScope.icons(kit: FilmKit, t: Float, open: Float) {
    if (t < FilmTime.FOLD + .95f) return
    val icons = kit.pictures?.icons ?: return
    // The Quran app has its one icon.
    val at = if (LauncherIcon.OFFERED) FilmTime.iconAt(t) else 0f
    val up = both(part(open, 0f, .8f))
    val near = out(part(t, FilmTime.FOLD + .95f, FilmTime.FOLD + 1.5f))
    // The middle one last, over the others.
    for (j in (-1..7).sortedByDescending { abs(it - at) }) {
        val z = j - at
        val a = abs(z)
        val middle = a < .5f
        if (a > 2.2f || !LauncherIcon.OFFERED && !middle || middle && t < FilmTime.FOLD + 1.05f) continue
        val alpha = (1 - (a - 1.2f).coerceIn(0f, 1f)) * if (middle) 1f else near * (1 - up)
        if (alpha <= .004f) continue
        val side = mix(FilmPictures.ICON, 96f, soft(a.coerceAtMost(1f))) * if (middle) mix(1f, .56f, up) else 1f
        val x = MID + sign(z) * ((if (a < 1) a * 152 else 152 + (a - 1) * 112) + if (middle) 0f else (1 - near) * 60 + up * 150)
        val y = mix(330f, 190f, up)
        val corner = side * FilmPictures.ICON_CORNER
        shade(x - side / 2, y - side / 2, side, side, corner, side * .07f, side * .16f, Color(0xFF0D3F39).copy(alpha = .22f * near * alpha))
        picture(icons[Math.floorMod(j, 6)], x - side / 2, y - side / 2, side, side, alpha)
    }
}

/** The words: what this part of the film is about, and what the card is just now. */
private fun DrawScope.titles(kit: FilmKit, t: Float, open: Float) {
    val last = t > FilmTime.FOLD + .6f
    val alpha = part(t, 3.7f, 4.3f) * (1 - part(open, 0f, .3f))
    if (alpha <= 0) return
    val color = if (last) Color(0xFF0D3F39) else Color.White
    val top = (if (last) 500f else 662f) + (1 - out(part(t, 3.7f, 4.5f))) * 24
    val shows = floatArrayOf(3.7f, FilmTime.RAMADAN + .2f, FilmTime.FOLD + .95f)
    val goes = floatArrayOf(FilmTime.RAMADAN + .05f, FilmTime.DAWN, 99f)
    kit.lines.titles.forEachIndexed { j, title ->
        val here = if (j == 0) 1f else out(part(t, shows[j], shows[j] + .55f))
        val gone = part(t, goes[j], goes[j] + .3f)
        words(kit, title, MID, top + 18 + (1 - here) * 16 - gone * 12, 26f, color, 29f, FontWeight.Bold, 0, alpha * here * (1 - gone))
    }
    // One line slides up as the next comes from under it.
    val y = top + if (kit.rtl) 60 else 56
    val edge = if (kit.rtl) 22f else 14f
    drawContext.canvas.save()
    drawContext.canvas.clipRect(Rect(0f, y - edge, FILM_WIDE, y + edge))
    kit.lines.lines.forEachIndexed { j, line ->
        val start = when (j) { 6 -> FilmTime.FOLD + 1.1f; 0 -> 3.95f; else -> FilmTime.turns[j] + .1f }
        val here = both(part(t, start, start + .5f))
        val gone = if (j < 5) both(part(t, FilmTime.turns[j + 1] + .1f, FilmTime.turns[j + 1] + .6f)) else if (j == 5) part(t, FilmTime.DAWN, FilmTime.DAWN + .3f) else 0f
        words(kit, line, MID, y + (1 - here) * 26 - if (j == 5) 0f else gone * 26, 16.5f, color, 19f, align = 0, alpha = .88f * alpha * here * (1 - gone))
    }
    drawContext.canvas.restore()
}
