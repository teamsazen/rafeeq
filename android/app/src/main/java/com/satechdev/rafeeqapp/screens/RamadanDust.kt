package com.satechdev.rafeeqapp.screens

import android.graphics.Bitmap
import android.graphics.Paint
import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.rememberGraphicsLayer
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.sin
import kotlin.math.sqrt
import kotlin.random.Random

/** How long a dua takes to be told, in seconds. */
internal const val TOLD = 1.65f

/**
 * Words that gather out of a cloud of dust, there until they are told, as the name of the day does on Home but quicker, and
 * have a light pass over them; [wait] seconds into [told]. The same on iOS, in RamadanDust.swift.
 */
@Composable
internal fun OutOfDust(told: () -> Float, wait: Float, ink: Color, content: @Composable () -> Unit) {
    if (remember { told() == 1f }) return content()
    val picture = rememberGraphicsLayer()
    var dust by remember { mutableStateOf<WordDust?>(null) }
    LaunchedEffect(Unit) {
        // Once the words have been drawn into it.
        repeat(2) { withFrameNanos { } }
        val drawn = runCatching { picture.toImageBitmap().asAndroidBitmap() }.getOrNull() ?: return@LaunchedEffect
        dust = withContext(Dispatchers.Default) { WordDust.of(drawn) }
    }
    val since = { told() * TOLD - wait }
    // On a layer of its own, so that one that moves does not have the others drawn again.
    Box(Modifier.graphicsLayer().drawBehind { if (told() < 1f) dust?.draw(this, since(), ink) }) {
        Box(
            Modifier.graphicsLayer {
                // Never quite nothing, or it might not be drawn for the picture.
                alpha = easeInOut((since() - .42f) / .4f).coerceAtLeast(.004f)
                compositingStrategy = if (told() < 1f) CompositingStrategy.Offscreen else CompositingStrategy.Auto
            }.drawWithContent {
                if (dust == null) picture.record { this@drawWithContent.drawContent() }
                drawContent()
                val sweep = (since() - .75f) / .55f
                if (sweep > 0f && sweep < 1f) {
                    val wide = 90.dp.toPx()
                    val x = -wide + sweep * (size.width + wide)
                    val shine = Color.White.copy(alpha = .75f)
                    drawRect(Brush.linearGradient(listOf(shine.copy(alpha = 0f), shine, shine.copy(alpha = 0f)), Offset(x, 0f), Offset(x + wide, wide / 3)), blendMode = BlendMode.SrcAtop)
                }
            },
        ) { content() }
    }
}

private fun easeInOut(t: Float) = t.coerceIn(0f, 1f).let { if (it < .5f) 4 * it * it * it else 1 - 4 * (1 - it) * (1 - it) * (1 - it) }

/** Grains with their place in the words and their place in the cloud, four numbers each, in pixels. */
private class WordDust(private val places: FloatArray, private val middle: Offset) {
    private val count = places.size / 4
    private val phase = FloatArray(count) { Random.nextFloat() * TURN }
    private val late = FloatArray(count) { Random.nextFloat() * .14f }
    /** How far each is from the middle of the cloud, and how long its way is. */
    private val far = FloatArray(count) { hypot(places[4 * it + 2] - middle.x, places[4 * it + 3] - middle.y) }
    private val way = FloatArray(count) { hypot(places[4 * it] - places[4 * it + 2], places[4 * it + 1] - places[4 * it + 3]).coerceAtLeast(1f) }
    // Drawn in lots of one strength and one size each, the odd grains a little larger.
    private val lots = Array(STEPS * 2) { FloatArray(count + 2) }
    private val filled = IntArray(STEPS * 2)
    // Square and plain, which at their size looks the same as round and is drawn much faster.
    private val paint = Paint().apply { strokeCap = Paint.Cap.SQUARE }

    fun draw(on: DrawScope, since: Float, color: Color) {
        val fading = 1 - easeInOut((since - .62f) / .35f)
        if (fading <= 0f) return
        val dp = on.density
        filled.fill(0)
        for (i in 0 until count) {
            val cx = places[4 * i + 2]
            val cy = places[4 * i + 3]
            val k = easeInOut((since - .06f - late[i] - far[i] / dp / 900) / .55f)
            val dx = places[4 * i] - cx
            val dy = places[4 * i + 1] - cy
            // Not straight: out to a side and back.
            val arc = 4 * k * (1 - k) * 14 * dp / way[i]
            val strength = ((.35f + .65f * abs(sin(since * 4 + phase[i]))) * (1 - k) + .95f * k) * fading
            if (strength < .04f) continue
            val lot = (strength * STEPS).toInt().coerceAtMost(STEPS - 1) * 2 + i % 2
            val at = filled[lot]
            lots[lot][at] = cx + dx * k - dy * arc
            lots[lot][at + 1] = cy + dy * k + dx * arc
            filled[lot] = at + 2
        }
        val canvas = on.drawContext.canvas.nativeCanvas
        for (lot in lots.indices) {
            if (filled[lot] == 0) continue
            paint.color = color.copy(alpha = (lot / 2 + .5f) / STEPS).toArgb()
            paint.strokeWidth = (if (lot % 2 == 0) 1.1f else 1.5f) * dp
            canvas.drawPoints(lots[lot], 0, filled[lot], paint)
        }
    }

    companion object {
        private const val TURN = 6.2832f
        private const val STEPS = 8
        private const val GRAINS = 1100

        /** Grains from all over the ink of the [drawn] words. */
        fun of(drawn: Bitmap): WordDust? {
            // One the phone draws with cannot be read.
            val picture = drawn.copy(Bitmap.Config.ARGB_8888, false) ?: return null
            val w = picture.width
            val h = picture.height
            val pixels = IntArray(w * h).also { picture.getPixels(it, 0, w, 0, 0, w, h) }
            picture.recycle()
            var many = 0
            for (i in pixels.indices) if ((pixels[i] ushr 24) > 140) pixels[many++] = i
            if (many == 0) return null
            val places = FloatArray(GRAINS * 4)
            for (i in 0 until GRAINS) {
                val at = pixels[Random.nextInt(many)]
                val angle = Random.nextFloat() * TURN
                val out = sqrt(Random.nextFloat()) * (.93f + .07f * sin(angle * 3 + 1))
                places[4 * i] = at % w + Random.nextFloat()
                places[4 * i + 1] = at / w + Random.nextFloat()
                places[4 * i + 2] = w / 2f + cos(angle) * out * w * .46f
                places[4 * i + 3] = h / 2f + sin(angle) * out * h * .48f
            }
            return WordDust(places, Offset(w / 2f, h / 2f))
        }
    }
}
