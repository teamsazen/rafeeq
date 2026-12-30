package com.satechdev.rafeeqapp.screens

import android.content.Context
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.imageResource
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import com.satechdev.rafeeqapp.R
import com.satechdev.rafeeqapp.ui.palette
import com.satechdev.rafeeqapp.ui.reducedMotion
import java.lang.ref.SoftReference
import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.floor
import kotlin.math.min
import kotlin.math.pow
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** Degrees seen from edge to edge. */
private const val SPAN = 112f

/** How far down its picture the gallery stands. */
private const val ARCADE_FOOT = .92f

/** The Kaaba's height in its picture, for a width of 1. */
private const val KAABA_TALL = .732f

/** How far under the eye the Kaaba's nearest corner stands, where it is 194 wide. */
private const val CORNER = 82f

/** The rows' pictures at that size: how wide, and where they begin and end under the eye. */
private const val ROWS_WIDE = 800f
private val Beyond = 10f..70f
private val Before = 35f..195f

/** The pictures of the day, or of the night. */
private class QiblaPictures(val dark: Boolean, val kaaba: ImageBitmap, val arcade: ImageBitmap, val floor: ImageBitmap, val beyond: ImageBitmap, val before: ImageBitmap) {
    companion object {
        private var last = SoftReference<QiblaPictures>(null)

        fun cached(dark: Boolean) = last.get()?.takeIf { it.dark == dark }

        fun read(context: Context, dark: Boolean): QiblaPictures {
            // Made much smaller on the screen: smaller copies of it keep its edges clean.
            fun image(day: Int, night: Int) = ImageBitmap.imageResource(context.resources, if (dark) night else day).also { it.asAndroidBitmap().setHasMipMap(true) }
            return QiblaPictures(
                dark,
                image(R.drawable.qibla_kaaba_day, R.drawable.qibla_kaaba_night),
                image(R.drawable.qibla_arcade_day, R.drawable.qibla_arcade_night),
                image(R.drawable.qibla_floor_day, R.drawable.qibla_floor_night),
                image(R.drawable.qibla_beyond_day, R.drawable.qibla_beyond_night),
                image(R.drawable.qibla_before_day, R.drawable.qibla_before_night),
            ).also { last = SoftReference(it) }
        }
    }
}

/**
 * The view itself, in layers as a real place has them: the sky, the mosque's far gallery, the
 * marble, and the Kaaba in the middle of its rows, those beyond it and those before it. The rows
 * are circles, everyone in them turned to the Kaaba. The gallery goes by slower than the rest as
 * you turn, and all shift a little with the tilt of the phone, so the picture has depth.
 *
 * [heading] may be past 360 or below 0; [horizon] is how far down the ground ends and the strip
 * of directions begins.
 */
@Composable
internal fun QiblaScene(heading: () -> Float, bearing: Float, facing: Boolean, horizon: Dp, modifier: Modifier = Modifier) {
    val p = palette
    val context = LocalContext.current
    val dark = p.dark
    var pictures by remember(dark) { mutableStateOf(QiblaPictures.cached(dark)) }
    LaunchedEffect(dark) { if (pictures == null) pictures = withContext(Dispatchers.IO) { QiblaPictures.read(context, dark) } }
    val shown by animateFloatAsState(if (pictures == null) 0f else 1f, tween(250), label = "pictures")
    val lit by animateFloatAsState(if (facing) 1f else 0f, tween(600), label = "light")
    val tilt = rememberTilt()
    val sky = if (dark) listOf(Color(0xFF000B32), Color(0xFF04113C), Color(0xFF0A1A4C)) else listOf(Color(0xFFA4C3E8), Color(0xFFCBDCEA), Color(0xFFF8DDB4))
    val light = if (dark) Color(0xFFFFDC96) else Color(0xFFFFF1C8)
    val card = homeCardColor
    val ink = homeInk
    val measurer = rememberTextMeasurer(0)
    val names = remember(ink) { HashMap<Int, TextLayoutResult>() }
    Canvas(modifier.clipToBounds()) {
        val now = heading()
        val ground = horizon.toPx()
        val perDegree = size.width / SPAN
        val off = qiblaGap(now, bearing)
        val x = size.width / 2 + off * perDegree
        // Nearer as you turn to it.
        val near = 1 - min(abs(off) / 60, 1f)
        val ease = near * near * (3 - 2 * near)
        val full = min(size.width * .52f, ground * .5f)
        val close = .8f + .2f * ease
        val unit = full / 194
        // Level with the eye, and the gallery's foot, far off.
        val eye = ground * .845f - CORNER * unit
        val foot = eye + 23 * unit
        val dx = tilt.x.dp.toPx()
        val dy = tilt.y.dp.toPx()

        drawRect(Brush.verticalGradient(sky, endY = foot), size = Size(size.width, foot + 1))
        pictures?.let { all ->
            val far = perDegree * .88f * 180
            // Set so that the Kaaba, faced, stands between two minarets.
            strip(all.arcade, (now - bearing) * perDegree * .88f - dx * 3, foot - far / 3 * ARCADE_FOOT + dy * 3, far, far / 3, mirrored = true, alpha = shown)
            strip(all.floor, (now - bearing) * perDegree, foot - 4.dp.toPx(), perDegree * 120, ground - foot + 12.dp.toPx(), alpha = shown)

            // The light behind the Kaaba, never on it; it comes from its side while it is out of sight.
            val edge = 40.dp.toPx()
            val glow = Offset(x.coerceIn(-edge, size.width + edge), foot - full * .25f)
            val radius = (130 + 60 * near + 40 * lit).dp.toPx()
            val dim = (if (dark) .14f else .35f) + .12f * near
            val strength = dim + ((if (dark) .6f else .7f) - dim) * lit
            drawCircle(Brush.radialGradient(listOf(light.copy(alpha = strength), light.copy(alpha = 0f)), glow, radius), radius, glow)

            if (abs(off) * perDegree < size.width / 2 + ROWS_WIDE / 2 * unit + 20.dp.toPx()) {
                val s = unit * close
                val wide = full * close
                val base = eye + CORNER * s
                rows(all.beyond, Beyond, x - dx, eye, s, shown)
                // What keeps it standing on the marble.
                val at = Offset(x - dx * 2, base - wide * .05f)
                scale(1f, .2f, at) {
                    drawCircle(Brush.radialGradient(0f to Color.Black.copy(alpha = if (dark) .5f else .35f), .8f to Color.Black.copy(alpha = if (dark) .4f else .28f), 1f to Color.Transparent, center = at, radius = wide * .54f), wide * .54f, at, alpha = shown)
                }
                picture(all.kaaba, x - dx * 2 - wide / 2, base - wide * KAABA_TALL, wide, wide * KAABA_TALL, shown)
                rows(all.before, Before, x - dx * 4, eye - dy * 1.5f, s, shown)
            }
        }
        drawRect(card, Offset(0f, ground), Size(size.width, size.height - ground))
        translate(top = ground + 14.dp.toPx()) { tape(now, ink, measurer, names) }
        val mark = Size(4.dp.toPx(), 34.dp.toPx())
        drawRoundRect(p.accent, Offset((size.width - mark.width) / 2, ground + 4.dp.toPx()), mark, CornerRadius(mark.width / 2))
    }
}

private fun DrawScope.picture(image: ImageBitmap, left: Float, top: Float, width: Float, height: Float, alpha: Float) = translate(left, top) {
    // Scaled rather than given a size, which would go from pixel to pixel in steps.
    scale(width / image.width, height / image.height, Offset.Zero) {
        drawImage(image, IntOffset.Zero, IntSize(image.width, image.height), IntOffset.Zero, IntSize(image.width, image.height), alpha, filterQuality = FilterQuality.Medium)
    }
}

/** The people of the rows, [part] being how far under the eye their picture begins and ends. */
private fun DrawScope.rows(image: ImageBitmap, part: ClosedFloatingPointRange<Float>, x: Float, eye: Float, scale: Float, alpha: Float) =
    picture(image, x - ROWS_WIDE / 2 * scale, eye + part.start * scale, ROWS_WIDE * scale, (part.endInclusive - part.start) * scale, alpha)

/** A picture going round and round, its middle behind the Kaaba, slid [past] to the left. One whose two ends don't meet is [mirrored] every second time. */
private fun DrawScope.strip(image: ImageBitmap, past: Float, top: Float, width: Float, height: Float, mirrored: Boolean = false, alpha: Float) {
    val start = (size.width - width) / 2 - past
    for (i in floor(-start / width).toInt()..ceil((size.width - start) / width).toInt()) {
        val left = start + i * width
        if (left >= size.width || left + width <= 0) continue
        // A little over their width, so that no hairline shows where two meet.
        if (mirrored && i % 2 != 0) {
            scale(-1f, 1f, Offset(left + width / 2, 0f)) { picture(image, left - .5f, top, width + 1, height, alpha) }
        } else {
            picture(image, left - .5f, top, width + 1, height, alpha)
        }
    }
}

/** The directions under the horizon: a tick every 5 degrees, figures every 15, N E S W, fading out at both ends. */
private fun DrawScope.tape(heading: Float, ink: Color, measurer: TextMeasurer, names: HashMap<Int, TextLayoutResult>) {
    val perDegree = size.width / SPAN
    val first = floor((heading - SPAN / 2) / 5).toInt() * 5
    for (degree in first..first + SPAN.toInt() + 10 step 5) {
        val from = degree - heading
        val x = size.width / 2 + from * perDegree
        val d = ((degree % 360) + 360) % 360
        val cardinal = d % 90 == 0
        val labelled = d % 15 == 0
        val fade = (1 - (abs(from) / (SPAN / 2)).pow(3)).coerceIn(0f, 1f)
        drawLine(
            ink.copy(alpha = (if (cardinal) .9f else if (labelled) .5f else .25f) * fade),
            Offset(x, 4.dp.toPx()), Offset(x, (if (cardinal) 24 else if (labelled) 19 else 12).dp.toPx()),
            (if (cardinal) 2.4f else 1.5f).dp.toPx(), StrokeCap.Round,
        )
        if (!labelled) continue
        val name = names.getOrPut(d) {
            measurer.measure(
                mapOf(0 to "N", 90 to "E", 180 to "S", 270 to "W")[d] ?: "$d",
                TextStyle(if (d == 0) Color(0xFFE5534B) else ink, (if (cardinal) 17.dp else 12.dp).toSp(), if (cardinal) FontWeight.Bold else FontWeight.Medium),
            )
        }
        drawText(name, topLeft = Offset(x - name.size.width / 2f, 42.dp.toPx() - name.size.height / 2f), alpha = fade * if (cardinal) 1f else .6f)
    }
}

/** How the phone leans, -1 to 1 each way from how it is usually held. */
private class Tilt {
    var x by mutableFloatStateOf(0f)
    var y by mutableFloatStateOf(0f)
}

@Composable
private fun rememberTilt(): Tilt {
    val context = LocalContext.current
    val still = reducedMotion()
    val tilt = remember { Tilt() }
    DisposableEffect(still) {
        val sensors = context.getSystemService(Context.SENSOR_SERVICE) as SensorManager
        val gravity = if (still) null else sensors.getDefaultSensor(Sensor.TYPE_GRAVITY)
        val listener = object : SensorEventListener {
            override fun onSensorChanged(event: SensorEvent) {
                val side = -event.values[0] / SensorManager.GRAVITY_EARTH
                val lean = .45f - event.values[1] / SensorManager.GRAVITY_EARTH
                val x = tilt.x + ((side * 2).coerceIn(-1f, 1f) - tilt.x) * .15f
                val y = tilt.y + ((lean * 2).coerceIn(-1f, 1f) - tilt.y) * .15f
                if (abs(x - tilt.x) + abs(y - tilt.y) > .004f) {
                    tilt.x = x
                    tilt.y = y
                }
            }

            override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) = Unit
        }
        if (gravity != null) sensors.registerListener(listener, gravity, 33_000)
        onDispose { sensors.unregisterListener(listener) }
    }
    return tilt
}
