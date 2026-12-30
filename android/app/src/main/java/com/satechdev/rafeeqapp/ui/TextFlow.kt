package com.satechdev.rafeeqapp.ui

import android.animation.ValueAnimator
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Rect
import android.graphics.Typeface
import androidx.compose.foundation.layout.Spacer
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.layout.layout
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.text
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.TextUnit
import com.satechdev.rafeeqapp.data.quran.AyahEnd
import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.exp
import kotlin.math.min
import kotlin.math.roundToInt

/** How a flow of words is set. Lengths are in ems, so one measurement serves every size. */
data class FlowStyle(val face: Typeface, val rtl: Boolean, val line: Float, val baseline: Float, val space: Float, val centered: Boolean = false)

/** An ayah's number and its signs, drawn after its last word. */
data class FlowEnd(val number: Int, val signs: String, val style: AyahEnd)

/**
 * Words set one by one, so that when the size changes each glides to its new place instead of
 * jumping between lines (as in Lafzi Quran): it keeps the gap between where it was and where it
 * belongs, and that gap shrinks to nothing over a few frames. With no words, only the [end] mark.
 */
@Composable
fun TextFlow(words: List<String>, size: TextUnit, color: Color, style: FlowStyle, modifier: Modifier = Modifier, end: FlowEnd? = null) {
    val flow = remember(words, style, end) { Flow(words, style, end) }
    val animate = remember { ValueAnimator.areAnimatorsEnabled() }
    LaunchedEffect(flow, flow.moving) {
        if (!flow.moving) return@LaunchedEffect
        var last = withFrameNanos { it }
        while (flow.moving) withFrameNanos { now ->
            flow.settle((now - last) / 1e9f)
            last = now
        }
    }
    val spoken = remember(words) { AnnotatedString(words.joinToString(" ")) }
    Spacer(
        modifier
            .semantics { text = spoken }
            .layout { measurable, constraints ->
                val width = if (words.isEmpty()) flow.widest(size.toPx()) else constraints.maxWidth
                flow.arrange(width, size.toPx(), animate)
                val box = measurable.measure(Constraints.fixed(width, flow.height))
                layout(box.width, box.height) { box.place(0, 0) }
            }
            .drawBehind { drawIntoCanvas { flow.draw(it.nativeCanvas, color.toArgb()) } },
    )
}

private class Flow(words: List<String>, private val style: FlowStyle, private val end: FlowEnd?) {
    // Embedded in the text's own direction, so that brackets and stops fall on the right side.
    private val texts = words.ifEmpty { listOf("") }.map { if (style.rtl) "\u202B$it\u202C" else it }
    private val endGap = if (words.isEmpty()) 0f else END_GAP
    private val paint = paint(style.face, 1f)
    private val number = if (end?.style == AyahEnd.Book) paint(Typeface.DEFAULT, NUMBER) else paint(style.face, ROUNDEL)
    private val mark = end?.let { if (it.style == AyahEnd.Book) "(${arabicDigits(it.number)})" else "\u06DD${arabicDigits(it.number)}${it.signs}" }
    private val markWidth = mark?.let { number.measureText(it) / UNIT } ?: 0f
    private val widths = FloatArray(texts.size) {
        paint.measureText(texts[it]) / UNIT + if (it == texts.lastIndex && mark != null) endGap + markWidth else 0f
    }

    // Each word's near edge from the side the text starts on, its baseline, and its gap still to close.
    private val x = FloatArray(texts.size)
    private val y = FloatArray(texts.size)
    private val gapX = FloatArray(texts.size)
    private val gapY = FloatArray(texts.size)
    private var width = 0
    private var asked = 0f
    private var size = 0f
    private var full = 0f
    private var gapHeight = 0f

    /** How much of the gaps is left, from 1 to 0. */
    private var left by mutableFloatStateOf(0f)
    private var version by mutableIntStateOf(0)
    val moving by derivedStateOf { left > 0f }
    val height get() = (full + gapHeight * left).roundToInt().coerceAtLeast(0)

    fun widest(size: Float) = ceil(widths.max() * size).toInt()

    fun arrange(width: Int, wanted: Float, animate: Boolean) {
        if (width == this.width && wanted == asked) return
        val glide = animate && asked > 0f && width == this.width
        // A word too long for the line sets the limit.
        val size = min(wanted, width / (widths.maxOrNull() ?: 1f))
        val growth = if (this.size > 0f) size / this.size else 1f
        for (i in x.indices) {
            gapX[i] = (x[i] + gapX[i] * left) * growth
            gapY[i] = (y[i] + gapY[i] * left) * growth
        }
        gapHeight = (full + gapHeight * left) * growth
        this.width = width
        this.size = size
        asked = wanted
        var pen = 0f
        var line = 0
        var first = 0
        val breakAt = if (style.centered) evenWidth(width.toFloat(), size) else width.toFloat()
        fun endLine(next: Int) {
            if (!style.centered) return
            val room = (width - (pen - style.space * size)).coerceAtLeast(0f) / 2
            for (i in first until next) x[i] += room
            first = next
        }
        for (i in x.indices) {
            val w = widths[i] * size
            if (pen > 0f && pen + w > breakAt + .5f) {
                endLine(i)
                pen = 0f
                line++
            }
            x[i] = pen
            y[i] = (line * style.line + style.baseline) * size
            pen += w + style.space * size
        }
        endLine(x.size)
        full = (line + 1) * style.line * size
        if (glide) {
            for (i in x.indices) {
                gapX[i] -= x[i]
                gapY[i] -= y[i]
            }
            gapHeight -= full
        }
        left = if (glide) 1f else 0f
        version++
    }

    /**
     * The narrowest the lines can be without there being more of them: centred lines come out about
     * as long as each other, with no word left alone on the last.
     */
    private fun evenWidth(width: Float, size: Float): Float {
        fun lines(room: Float): Int {
            var pen = 0f
            var count = 1
            for (word in widths) {
                if (pen > 0f && pen + word * size > room + .5f) {
                    pen = 0f
                    count++
                }
                pen += (word + style.space) * size
            }
            return count
        }
        val wanted = lines(width)
        if (wanted == 1) return width
        var narrow = min(width, widths.max() * size)
        var wide = width
        while (wide - narrow > 1f) {
            val middle = (narrow + wide) / 2
            if (lines(middle) > wanted) narrow = middle else wide = middle
        }
        return wide
    }

    fun settle(seconds: Float) {
        val now = left * exp(-seconds / SETTLE)
        left = if (now * maxOf(abs(gapHeight), 200f) < .4f) 0f else now
    }

    fun draw(canvas: Canvas, color: Int) {
        version
        paint.color = color
        number.color = color
        val scale = size / UNIT
        for (i in x.indices) {
            val start = x[i] + gapX[i] * left
            canvas.save()
            canvas.translate(if (style.rtl) width - start - widths[i] * size else start, y[i] + gapY[i] * left)
            canvas.scale(scale, scale)
            val ends = i == x.lastIndex && mark != null
            canvas.drawText(texts[i], if (ends) (endGap + markWidth) * UNIT else 0f, 0f, paint)
            if (ends) drawEnd(canvas)
            canvas.restore()
        }
    }

    private fun drawEnd(canvas: Canvas) {
        canvas.drawText(mark!!, 0f, 0f, number)
        val signs = end!!.signs
        if (end.style == AyahEnd.Book && signs.isNotEmpty()) {
            // As printed: the pause sign over the middle of the number.
            val ink = Rect()
            paint.getTextBounds(signs, 0, signs.length, ink)
            canvas.drawText(signs, markWidth / 2 * UNIT - ink.exactCenterX(), -SIGN * UNIT - ink.bottom, paint)
        }
    }

    private fun paint(face: Typeface, ems: Float) = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        typeface = face
        textSize = UNIT * ems
        isLinearText = true
        isSubpixelText = true
    }

    private companion object {
        /** Words are measured and drawn at this size, and the canvas scaled. */
        const val UNIT = 100f
        const val SETTLE = .075f

        // The end mark against the ayah's size, as in Lafzi Quran: 20, 31, 6 and 19 to 27.
        const val NUMBER = 20 / 27f
        const val ROUNDEL = 31 / 27f
        const val END_GAP = 6 / 27f
        const val SIGN = 19 / 27f
    }
}

private fun arabicDigits(n: Int) = n.toString().map { '\u0660' + (it - '0') }.joinToString("")
