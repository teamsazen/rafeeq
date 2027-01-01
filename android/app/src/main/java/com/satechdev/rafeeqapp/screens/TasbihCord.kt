package com.satechdev.rafeeqapp.screens

import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.satechdev.rafeeqapp.data.tasbih.BeadStone
import com.satechdev.rafeeqapp.data.tasbih.TasbihDhikr
import com.satechdev.rafeeqapp.data.tasbih.TasbihPlace
import com.satechdev.rafeeqapp.data.tasbih.TasbihSignal
import com.satechdev.rafeeqapp.ui.palette
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.atan
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.roundToInt

private fun cordBead(vertical: Boolean): Dp = if (vertical) 70.dp else 78.dp

/** How far a finger moves one bead. */
internal fun cordStep(vertical: Boolean): Dp = cordBead(vertical) * 1.5f

/** The line of a cord, by its length from the thumb: more is yet to be counted, less is counted. */
private interface CordCurve {
    fun point(length: Float): Offset
    /** In degrees. */
    fun angle(length: Float): Float
    val up: Float
    val down: Float
}

/** Held up at both sides. */
private class DrapeCurve(private val low: Offset, private val half: Float, private val sag: Float) : CordCurve {
    /** Length along the cord for evenly spaced steps to the side. */
    private val lengths = FloatArray(STEPS + 1).also {
        for (i in 1..STEPS) {
            val a = (i - 1f) / STEPS
            val b = i.toFloat() / STEPS
            it[i] = it[i - 1] + hypot(half * (b - a), sag * (b * b - a * a))
        }
    }
    override val up get() = lengths[STEPS]
    override val down get() = lengths[STEPS]

    private fun aside(length: Float): Float {
        val along = abs(length)
        if (along >= lengths[STEPS]) return half + along - lengths[STEPS]
        var i = 1
        while (lengths[i] < along) i++
        return half * (i - 1 + (along - lengths[i - 1]) / (lengths[i] - lengths[i - 1])) / STEPS
    }

    override fun point(length: Float): Offset {
        val x = aside(length)
        return Offset(low.x + if (length < 0) -x else x, low.y - sag * (x / half) * (x / half))
    }

    override fun angle(length: Float): Float {
        val x = aside(length) * if (length < 0) -1 else 1
        return (-atan(2 * sag * x / (half * half)) * 180 / PI).toFloat()
    }

    private companion object { const val STEPS = 60 }
}

/** Held up over the page, and swinging more the lower it is. */
private class HungCurve(private val thumb: Offset, private val top: Float, override val down: Float, private val swing: Float) : CordCurve {
    override val up = top + 60

    private fun aside(length: Float): Float {
        val low = max(0f, 1 - length / max(top, 1f))
        return swing * low * low
    }

    override fun point(length: Float) = Offset(thumb.x + aside(length), thumb.y - length)
    override fun angle(length: Float) = 90f + (atan((aside(length + 1) - aside(length - 1)) / 2) * 180 / PI).toFloat()
}

/**
 * The string of beads, hanging across the page or down it. The beads at the thumb are close, the
 * ones away from it smaller; brass marks where a phrase ends, and a tassel where the round does.
 * [thumbX] and [thumbY] are the thumb's place, as shares of the page; hung down it, the cord comes
 * out from under the top [fadeTop] and goes behind the last [fadeFoot].
 */
@Composable
internal fun TasbihCord(
    dhikr: TasbihDhikr, goal: Int, stone: BeadStone, vertical: Boolean, thumbX: Float, thumbY: Float, fadeTop: Dp, fadeFoot: Dp, motion: CordMotion, modifier: Modifier,
) {
    val set = BeadBox.of(LocalContext.current, stone)
    val dark = palette.dark
    val cord = remember { Path() }
    Canvas(if (vertical) modifier.graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen } else modifier) {
        val value = motion.value
        val swing = motion.swing
        val drop = 1 - settle(motion.entered)
        val diameter = cordBead(vertical).toPx()
        // How many beads it takes to get noticeably smaller.
        val depth = if (vertical) 11f else 7f
        val u = 1.dp.toPx()
        val curve: CordCurve = if (vertical) {
            HungCurve(Offset(size.width * thumbX, size.height * (thumbY - drop * 1.1f)), size.height * thumbY, size.height * (1 - thumbY) + 60 * u, swing * 7 * u)
        } else {
            DrapeCurve(
                Offset(size.width * thumbX + swing * 5 * u, size.height * (thumbY - .5f * drop) + abs(swing) * 3 * u),
                size.width * .56f, minOf(size.height * .17f, size.width * .38f) * (1 - .6f * drop) + abs(swing) * 4 * u,
            )
        }
        cord.rewind()
        var l = -curve.down
        curve.point(l).let { cord.moveTo(it.x, it.y) }
        while (l < curve.up) { l += 7 * u; curve.point(l).let { cord.lineTo(it.x, it.y) } }
        // Two strands twisted together.
        drawPath(cord, if (dark) Color(0xFF8D6F3F) else Color(0xFF7A5A2C), style = Stroke(3.4f * u, cap = StrokeCap.Round))
        drawPath(cord, if (dark) Color(0xFFE3C88E) else Color(0xFFCDA766), style = Stroke(2 * u, pathEffect = PathEffect.dashPathEffect(floatArrayOf(3.5f * u, 3 * u))))

        // Far beads first, so the near ones lie over them.
        val nearest = value.roundToInt()
        (max(0, nearest - 14)..nearest + 14).sortedByDescending { abs(it + .5f - value) }.forEach { index ->
            val distance = index - value
            val along = offset(distance, diameter, depth)
            if (along > curve.up + diameter || along < -curve.down - diameter) return@forEach
            val wide = diameter * exp(-max(0f, max(distance, -distance - 1)) / depth)
            val center = curve.point(along)
            image(set.shadow, center + Offset(wide * .13f, wide * .2f), wide * 1.35f, if (dark) .5f else .32f)
            image(set[index], center, wide, 1f)
            val light = motion.light
            if (light < 1f) {
                // It runs from the thumb along the beads, and fades.
                val off = abs(distance + .5f) - light * 9
                val near = exp(-off * off / 1.6f) * (1 - light) * .5f
                if (near > .01f) drawCircle(Color(0xFFFFF1CF), wide * .48f, center, near, blendMode = BlendMode.Plus)
            }
            val signal = TasbihPlace.of(dhikr, goal, index + 1).signal
            if (signal == TasbihSignal.Tick) return@forEach
            val round = signal == TasbihSignal.Round
            val spot = along + wide * .56f
            val at = curve.point(spot)
            if (round) tassel(at, wide, swing * u, vertical, Color(stone.tint))
            brass(at, curve.angle(spot), wide * if (round) .34f else .2f, wide * if (round) .66f else .5f)
        }
        if (vertical) {
            val h = size.height
            drawRect(
                Brush.verticalGradient(
                    (fadeTop.toPx() - 46 * u).coerceAtLeast(0f) / h to Color.Transparent, (fadeTop.toPx() + 30 * u) / h to Color.Black,
                    1 - (fadeFoot.toPx() + 8 * u) / h to Color.Black, 1 - (fadeFoot.toPx() - 60 * u) / h to Color.Transparent,
                ),
                blendMode = BlendMode.DstIn,
            )
        }
    }
}

/** A turned brass piece on the cord, lit from above like the beads. */
private fun DrawScope.brass(at: Offset, turn: Float, width: Float, height: Float) = withTransform({ translate(at.x, at.y); rotate(turn, Offset.Zero) }) {
    val shine = Brush.verticalGradient(0f to Color(0xFFA87B2A), .26f to Color(0xFFFFEDB8), .52f to Color(0xFFD3A345), 1f to Color(0xFF74511A), startY = -height / 2, endY = height / 2)
    fun piece(w: Float, h: Float) = drawRoundRect(shine, Offset(-w / 2, -h / 2), Size(w, h), CornerRadius(minOf(w, h) * .42f))
    piece(width, height * .72f)
    piece(width * .44f, height)
}

/** Silk threads under the round's end, in the stone's own colour; they lag a little behind the cord. */
private fun DrawScope.tassel(at: Offset, wide: Float, swing: Float, vertical: Boolean, silk: Color) {
    val long = wide * 1.15f
    val away = if (vertical) wide * .62f else 0f
    val top = Offset(at.x + away, at.y + wide * if (vertical) .2f else .34f)
    if (vertical) {
        val loop = Path().apply { moveTo(at.x, at.y); quadraticTo(at.x + away, at.y - wide * .06f, top.x, top.y) }
        drawPath(loop, Color(0xFFC79A3E), style = Stroke(2.dp.toPx()))
    }
    val thread = Path()
    for (i in 0 until 13) {
        val t = i / 12f - .5f
        thread.rewind()
        thread.moveTo(top.x + t * wide * .12f, top.y + wide * .1f)
        thread.quadraticTo(top.x + t * wide * .42f, top.y + long * .45f, top.x + t * wide * .46f - swing * 5, top.y + long * (1 - abs(t) * .12f))
        drawPath(thread, if (i % 2 == 0) lerp(silk, Color.Black, .18f) else lerp(silk, Color.White, .22f), style = Stroke(wide * .036f, cap = StrokeCap.Round))
    }
    brass(Offset(top.x, top.y + wide * .08f), 0f, wide * .25f, wide * .2f)
}

/** Not rounded to whole pixels, which would make slow beads tremble. */
private fun DrawScope.image(image: ImageBitmap, center: Offset, side: Float, alpha: Float) = withTransform({
    translate(center.x - side / 2, center.y - side / 2)
    scale(side / image.width, side / image.height, Offset.Zero)
}) { drawImage(image, alpha = alpha) }

/** Length along the cord from the thumb to a bead [distance] beads from being counted. */
private fun offset(distance: Float, diameter: Float, depth: Float): Float {
    val gap = diameter * 1.5f
    // Adds up the shrinking beads in between.
    fun length(beads: Float) = diameter * depth * (1 - exp(-beads / depth))
    if (distance >= 0) return gap / 2 + length(distance)
    if (distance <= -1) return -gap / 2 - length(-distance - 1)
    val t = -distance
    return gap / 2 - gap * t * t * (3 - 2 * t)
}

private fun settle(t: Float) = if (t >= 1f) 1f else 1 - exp(-6 * t) * cos(7 * t) * (1 - t * t * t)
