package com.satechdev.rafeeqapp.screens

import android.graphics.Paint
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameMillis
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.rotateRad
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.unit.dp
import com.satechdev.rafeeqapp.data.prayer.UserLocation
import com.satechdev.rafeeqapp.ui.palette
import com.satechdev.rafeeqapp.ui.reducedMotion
import kotlin.math.PI
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sin

/**
 * Your place in the rows. From above: the Kaaba, the people walking round it, the rows of
 * everyone who turns to it, and you in one of them. The whole of it swings round you as you turn,
 * and when you face the Kaaba light spreads from you through the rows and up to it.
 */
@Composable
internal fun QiblaSaf(location: UserLocation, heading: Float, bearing: Float, facing: Boolean) {
    val turned by rememberTurning(heading)
    val still = reducedMotion()
    val lit by animateFloatAsState(if (facing) 1f else 0f, tween(if (still) 0 else if (facing) 1500 else 450, easing = CubicBezierEasing(.42f, 0f, .58f, 1f)), label = "light")
    var seconds by remember { mutableFloatStateOf(0f) }
    if (!still) LaunchedEffect(Unit) {
        val start = withFrameMillis { it }
        var last = start
        // Thirty times a second is enough for people walking.
        while (true) withFrameMillis { if (it - last >= 30) { last = it; seconds = (it - start) / 1000f } }
    }
    val dark = palette.dark
    val look = remember(dark) { SafLook(dark) }
    // Which way you lie from the Kaaba: the wall you face is the true one.
    val side = remember(location) { sideOfKaaba(location.latitude, location.longitude) }
    BoxWithConstraints(Modifier.homeCard(28.dp).fillMaxSize()) {
        val scene = maxOf(maxHeight - 190.dp, maxHeight * .56f)
        val far = min(scene.value * .72f - 96, maxWidth.value * .6f).roundToInt()
        val crowd = remember(far) { SafCrowd(far.toFloat()) }
        val card = homeCardColor
        Column(Modifier.fillMaxSize(), horizontalAlignment = Alignment.CenterHorizontally) {
            Canvas(Modifier.fillMaxWidth().height(scene).clipToBounds()) {
                // Everything here is measured in dp.
                scale(density, Offset.Zero) { saf(Size(size.width / density, size.height / density), bearing - turned, lit, seconds, side, crowd, look) }
                drawRect(Brush.verticalGradient(.84f to card.copy(alpha = 0f), 1f to card))
            }
            QiblaReading(qiblaGap(heading, bearing), facing, false, homeInk)
            Spacer(Modifier.weight(1f))
            QiblaFacts(location, bearing)
            Spacer(Modifier.height(18.dp))
        }
    }
}

/** Degrees from North, at the Kaaba, to a place. */
private fun sideOfKaaba(latitude: Double, longitude: Double): Float {
    val from = Math.toRadians(KAABA_LAT)
    val to = Math.toRadians(latitude)
    val dl = Math.toRadians(longitude - KAABA_LNG)
    return Math.toDegrees(atan2(sin(dl) * cos(to), cos(from) * sin(to) - sin(from) * cos(to) * cos(dl))).toFloat()
}

/** [off] is degrees from straight ahead to the Kaaba, clockwise; [lit] how far the light has spread, 0 to 1. */
private fun DrawScope.saf(size: Size, off: Float, lit: Float, seconds: Float, side: Float, crowd: SafCrowd, look: SafLook) {
    val you = Offset(size.width / 2, size.height * .72f)
    val turn = (off * PI / 180).toFloat()
    val kaaba = Offset(you.x + crowd.far * sin(turn), you.y - crowd.far * cos(turn))

    // The marble, its joints laid in circles.
    drawRect(Brush.radialGradient(listOf(look.near, look.distant), kaaba, 430f), size = size)
    for (i in 1..24) drawCircle(look.joint, i * 24f + 30, kaaba, style = Stroke(.6f))

    val inView = Rect(Offset.Zero, size)
    fun people(body: Paint, head: Paint) = withTransform({ translate(kaaba.x, kaaba.y); rotateRad(turn, Offset.Zero) }) {
        val canvas = drawContext.canvas.nativeCanvas
        for (group in crowd.rows) {
            val x = group.x * cos(turn) - group.y * sin(turn) + kaaba.x
            val y = group.x * sin(turn) + group.y * cos(turn) + kaaba.y
            if (!inView.inflate(group.reach).contains(Offset(x, y))) continue
            canvas.drawPoints(group.bodies, body)
            canvas.drawPoints(group.heads, head)
        }
        // Round the Kaaba they go with it on their left.
        for (ring in crowd.walkers) rotateRad(-(seconds * 7 / ring.radius) % (2 * PI).toFloat(), Offset.Zero) {
            drawContext.canvas.nativeCanvas.drawPoints(ring.bodies, body)
            drawContext.canvas.nativeCanvas.drawPoints(ring.heads, head)
        }
    }
    people(look.body, look.head)

    // Straight ahead of you.
    drawArc(Brush.radialGradient(listOf(look.beam, look.beam.copy(alpha = 0f)), you, 330f), -101f, 22f, true, Offset(you.x - 330, you.y - 330), Size(660f, 660f))

    // The light, spreading from where you stand.
    if (lit > .001f) {
        val reach = lit * hypot(size.width, size.height)
        clipPath(Path().apply { addOval(Rect(you, reach)) }) {
            drawCircle(Brush.radialGradient(listOf(look.warm, look.warm.copy(alpha = look.warm.alpha * .25f)), kaaba, 420f), reach, you)
            people(look.litBody, look.litHead)
        }
        drawCircle(NameTone.Gold.copy(alpha = .8f * (1 - lit)), reach, you, style = Stroke(5f))
        // From you to the Kaaba, a spark running along it.
        val end = you + (kaaba - you) * lit
        drawLine(NameTone.Gold.copy(alpha = .35f), you, end, 7f, StrokeCap.Round)
        drawLine(Color(0xFFFFF1C9), you, end, 2f, StrokeCap.Round)
        if (lit > .98f) {
            val t = seconds / 1.8f % 1
            glow(you + (kaaba - you) * t, 15f, sin(t * PI).toFloat())
        }
    }
    glow(kaaba, 70 + 60 * lit, look.glow + .45f * lit)
    kaaba(kaaba, turn - (side * PI / 180).toFloat())
    you(you, seconds, look)
}

private fun DrawScope.glow(at: Offset, radius: Float, opacity: Float) {
    val light = Color(0xFFFFDF94)
    drawCircle(Brush.radialGradient(listOf(light.copy(alpha = opacity.coerceIn(0f, 1f)), light.copy(alpha = 0f)), at, radius), radius, at)
}

/** You: in gold, larger than the rest, looking the way the phone points. */
private fun DrawScope.you(at: Offset, seconds: Float, look: SafLook) {
    val beat = seconds / 2.4f % 1
    drawCircle(look.you.copy(alpha = .7f * (1 - beat)), 18 + 18 * beat, at, style = Stroke(2f))
    drawCircle(Brush.radialGradient(.6f to Color.Black.copy(alpha = .3f), 1f to Color.Transparent, center = at + Offset(0f, 2f), radius = 24f), 24f, at + Offset(0f, 2f))
    drawCircle(look.plate, 18f, at)
    drawOval(look.you, at + Offset(-12.5f, -5f), Size(25f, 13f))
    drawCircle(look.youHead, 6f, at + Offset(0f, -2f))
    // The way you look.
    val nose = Path().apply { moveTo(at.x - 7, at.y - 22); lineTo(at.x, at.y - 30); lineTo(at.x + 7, at.y - 22) }
    drawPath(nose, look.you, style = Stroke(3f, cap = StrokeCap.Round, join = StrokeJoin.Round))
}

/** Day on white marble, or the floodlit night. */
private class SafLook(dark: Boolean) {
    val near = if (dark) Color(0xFF24504C) else Color(0xFFFFFDF7)
    val distant = if (dark) Color(0xFF0A1B1C) else Color(0xFFDCE9E3)
    val joint = if (dark) Color.White.copy(alpha = .06f) else Color(0xFF0F5E59).copy(alpha = .1f)
    val warm = if (dark) Color(0xFFD2A650).copy(alpha = .24f) else Color(0xFFFFE3A0).copy(alpha = .5f)
    val beam = if (dark) Color(0xFFFFF0CC).copy(alpha = .34f) else Color(0xFF0F7370).copy(alpha = .26f)
    val you = if (dark) Color(0xFFE7C271) else Color(0xFFB98A35)
    val youHead = if (dark) Color(0xFF5A4015) else Color(0xFF4A3410)
    val plate = if (dark) Color(0xFF12302E) else Color.White
    val glow = if (dark) .55f else .5f
    val body = dot(if (dark) 0xFF5C807C else 0xFF9DBDB5, SHOULDER)
    val head = dot(if (dark) 0xFF23403E else 0xFF5E8A82, HEAD)
    val litBody = dot(if (dark) 0xFFFFF0CC else 0xFF0F7370, SHOULDER)
    val litHead = dot(if (dark) 0xFFC2923B else 0xFF073F3B, HEAD)

    private fun dot(color: Long, width: Float) = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        this.color = Color(color).toArgb()
        strokeWidth = width
        strokeCap = Paint.Cap.ROUND
    }
}

private const val SHOULDER = 5.6f
private const val HEAD = 4.8f

/** Everyone but you, laid out once round the Kaaba, with you straight below it, [far] from it. */
private class SafCrowd(val far: Float) {
    /** People drawn together: enough of them to be quick, few enough to leave out the unseen. */
    class Group(val x: Float, val y: Float, val reach: Float, val radius: Float, val bodies: FloatArray, val heads: FloatArray)

    val rows = ArrayList<Group>()
    val walkers = ArrayList<Group>()

    init {
        val pitch = 19f
        // The rows, one of them yours.
        for (row in -((far - 124) / pitch).toInt()..(390 / pitch).toInt()) {
            val r = far + row * pitch
            val count = (2 * PI * r / 13.5).toInt()
            val sectors = max(8, count / 12)
            for (sector in 0 until sectors) {
                val people = People()
                for (i in count * sector / sectors until count * (sector + 1) / sectors) {
                    // Shoulder to shoulder, but people all the same.
                    if (row != 0 || i != 0) people.add(r + chance(row * 977 + i) * 1.6, i * 2 * PI / count, 0.0)
                }
                val middle = (sector + .5) / sectors * 2 * PI
                rows += people.group((-r * sin(middle)).toFloat(), (r * cos(middle)).toFloat(), (PI * r / sectors).toFloat() + 14, r)
            }
        }
        // Those walking round.
        for (ring in 0 until 4) {
            val r = 58f + ring * 13
            val people = People()
            val count = (2 * PI * r / 12).toInt()
            for (i in 0 until count) if (chance(ring * 131 + i * 7) > -.7) {
                people.add(r + 3.5 * chance(i * 17 + ring * 5), (i + .35 * chance(i * 13 + ring)) / count * 2 * PI, PI / 2)
            }
            walkers += people.group(0f, 0f, 0f, r)
        }
    }

    /** The same number between -1 and 1 for the same seed. */
    private fun chance(seed: Int): Double {
        val x = sin(seed * 12.9898) * 43758.5453
        return (x - floor(x)) * 2 - 1
    }

    private class People {
        private val bodies = ArrayList<Float>()
        private val heads = ArrayList<Float>()

        /** Shoulders and a head, seen from above; [angle] clockwise from straight below the Kaaba. Dots, which are far quicker to draw than ovals. */
        fun add(r: Double, angle: Double, facing: Double) {
            val x = -r * sin(angle)
            val y = r * cos(angle)
            val a = angle + facing
            fun put(to: ArrayList<Float>, along: Double, down: Double) {
                to += (x + along * cos(a) - down * sin(a)).toFloat()
                to += (y + along * sin(a) + down * cos(a)).toFloat()
            }
            for (along in listOf(-2.4, 0.0, 2.4)) put(bodies, along, .5)
            put(heads, 0.0, -1.0)
        }

        fun group(x: Float, y: Float, reach: Float, radius: Float) = Group(x, y, reach, radius, bodies.toFloatArray(), heads.toFloatArray())
    }
}

/**
 * The Kaaba as a solid block on the marble, turned as it truly stands: its door to the north
 * east, the Black Stone at the east corner and the low round wall of the Hijr to the north west.
 */
private fun DrawScope.kaaba(c: Offset, turn: Float) {
    /** Where a direction from North shows on the screen, straight down being the one to you. */
    fun way(azimuth: Int): Offset {
        val a = azimuth * PI / 180 + turn
        return Offset(-sin(a).toFloat(), cos(a).toFloat())
    }
    val door = way(60)
    val stone = way(150)
    val short = 25f
    val long = 29f
    val high = 36f
    fun at(n: Float, s: Float, up: Float) = Offset(c.x + door.x * n + stone.x * s, c.y + 6 + door.y * n + stone.y * s - up)
    fun shape(points: List<Offset>) = Path().apply {
        points.forEachIndexed { i, p -> if (i == 0) moveTo(p.x, p.y) else lineTo(p.x, p.y) }
        close()
    }
    // The Hijr.
    val hijr = Path()
    for (i in 0..16) {
        val a = i / 16f * PI.toFloat()
        val p = at(cos(a) * 19, -long - 7 - sin(a) * 15, 2f)
        if (i == 0) hijr.moveTo(p.x, p.y) else hijr.lineTo(p.x, p.y)
    }
    drawPath(hijr, Color(0xFFB9B09A), style = Stroke(5f, cap = StrokeCap.Round))
    drawPath(hijr, Color(0xFFFFFBF1), style = Stroke(3f, cap = StrokeCap.Round))

    // Its shadow and its marble foot.
    drawCircle(Brush.radialGradient(.55f to Color.Black.copy(alpha = .4f), 1f to Color.Transparent, center = c + Offset(0f, 9f), radius = 50f), 50f, c + Offset(0f, 9f))
    fun foot(by: Float) = shape(listOf(at(-short - by, -long - by, 0f), at(short + by, -long - by, 0f), at(short + by, long + by, 0f), at(-short - by, long + by, 0f)))
    drawPath(foot(2.5f), Color(0xFFE9E2D2))

    // The walls turned this way: each from one corner to the next, seen from outside.
    val corners = listOf(short to -long, short to long, -short to long, -short to -long)
    val normals = listOf(door, stone, -door, -stone)
    for (i in 0 until 4) {
        if (normals[i].y <= .001f) continue
        val a = corners[i]
        val b = corners[(i + 1) % 4]
        fun on(along: Float, up: Float) = at(a.first + (b.first - a.first) * along, a.second + (b.second - a.second) * along, up)
        // Lit a little from the left.
        val light = .5f - .5f * normals[i].x
        val wall = shape(listOf(on(0f, 0f), on(1f, 0f), on(1f, high), on(0f, high)))
        drawPath(wall, Color(0xFF17191B))
        drawPath(wall, Color.White.copy(alpha = .1f * light))
        drawPath(shape(listOf(on(0f, high * .66f), on(1f, high * .66f), on(1f, high * .8f), on(0f, high * .8f))), if (light > .5f) Color(0xFFE7C271) else NameTone.Gold)
        if (i == 0) drawPath(shape(listOf(on(.66f, high * .12f), on(.84f, high * .12f), on(.84f, high * .56f), on(.66f, high * .56f))), Color(0xFFE7C271))
    }
    val roof = shape(corners.map { at(it.first, it.second, high) })
    drawPath(roof, Color(0xFF3B4044))
    drawPath(roof, Color(0xFF17191B), style = Stroke(2.4f, join = StrokeJoin.Round))
    // The golden spout over the Hijr.
    drawLine(Color(0xFFE7C271), at(0f, -long + 3, high), at(0f, -long - 5, high), 2.6f, StrokeCap.Round)
}
