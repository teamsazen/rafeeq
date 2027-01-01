package com.satechdev.rafeeqapp.screens.lanterns

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RadialGradient
import android.graphics.Shader
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Canvas as ComposeCanvas
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.CanvasDrawScope
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import com.satechdev.rafeeqapp.screens.gl.Mesh
import com.satechdev.rafeeqapp.screens.mosque
import com.satechdev.rafeeqapp.ui.AppFonts
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * A six sided brass lantern, hung by its ring at the origin and a little under one measure tall,
 * and the pictures that go with it. The same as the iOS app's LanternShape.
 */
internal object LanternShape {
    private const val TOP = -.375f
    private const val BOTTOM = -.72f
    private const val WIDE = .2f
    private const val NARROW = .158f

    private class V(val x: Float, val y: Float, val z: Float) {
        operator fun plus(o: V) = V(x + o.x, y + o.y, z + o.z)
        operator fun minus(o: V) = V(x - o.x, y - o.y, z - o.z)
        operator fun times(s: Float) = V(x * s, y * s, z * s)
        operator fun unaryMinus() = this * -1f
        val unit get() = this * (1 / sqrt(x * x + y * y + z * z))
    }

    /** One pane faces the front. */
    private fun corner(i: Int) = ((i + 1) * PI / 3).toFloat()

    /** Its metal (side 0) and its glass (side 1), six panes with the whole picture of a pane on each. */
    fun mesh(): Mesh {
        val points = ArrayList<Float>()
        val corners = ArrayList<Short>()
        fun quad(at: List<V>, out: List<V>, glass: Boolean = false) {
            val from = points.size / 9
            at.forEachIndexed { i, p ->
                val n = out[i].unit
                points += listOf(p.x, p.y, p.z, n.x, n.y, n.z, (i / 2).toFloat(), (i % 2).toFloat(), if (glass) 1f else 0f)
            }
            for (k in intArrayOf(0, 1, 2, 1, 3, 2)) corners += (from + k).toShort()
        }
        // A line turned about the middle, flat sided, each side its own.
        fun turn(vararg line: Pair<Float, Float>) {
            for (k in 0..5) {
                val a = corner(k)
                val b = corner(k + 1)
                val m = (a + b) / 2
                for (j in 0 until line.size - 1) {
                    val (r, y) = line[j]
                    val (s, z) = line[j + 1]
                    fun at(angle: Float, r: Float, y: Float) = V(cos(angle) * r, y, sin(angle) * r)
                    val out = V(cos(m) * (y - z), s - r, sin(m) * (y - z))
                    quad(listOf(at(a, r, y), at(b, r, y), at(a, s, z), at(b, s, z)), List(4) { out })
                }
            }
        }
        turn(0f to -.1f, .028f to -.11f, .022f to -.15f, .06f to -.175f, .12f to -.215f, .19f to -.3f, .238f to -.335f, .238f to -.362f, .205f to TOP)
        turn(.165f to BOTTOM, .196f to -.736f, .196f to -.764f, .11f to -.8f, .045f to -.82f, .03f to -.85f, .034f to -.872f, 0f to -.91f)
        // The ring it hangs by.
        fun ring(a: Int, b: Int): Pair<V, V> {
            val u = (a * 2 * PI / 24).toFloat()
            val v = (b * 2 * PI / 8).toFloat()
            val out = V(cos(u) * cos(v), sin(u) * cos(v), sin(v))
            return V(cos(u) * .05f, sin(u) * .05f - .052f, 0f) + out * .012f to out
        }
        for (a in 0 until 24) for (b in 0 until 8) {
            val its = listOf(ring(a, b), ring(a + 1, b), ring(a, b + 1), ring(a + 1, b + 1))
            quad(its.map { it.first }, its.map { it.second })
        }
        for (k in 0..5) {
            // A post along each corner of the glass.
            val a = corner(k)
            val out = V(cos(a), 0f, sin(a))
            val side = V(-sin(a), 0f, cos(a))
            val from = out * WIDE + V(0f, TOP, 0f)
            val to = out * NARROW + V(0f, BOTTOM, 0f)
            for ((d, e) in listOf(out to side, side to out, -side to out)) {
                quad(listOf(from + (d - e) * .013f, from + (d + e) * .013f, to + (d - e) * .013f, to + (d + e) * .013f), List(4) { d })
            }
            val b = corner(k + 1)
            val n = V(cos((a + b) / 2), -.1f, sin((a + b) / 2))
            fun at(angle: Float, r: Float, y: Float) = V(cos(angle) * r * .985f, y, sin(angle) * r * .985f)
            quad(listOf(at(a, WIDE, TOP), at(a, NARROW, BOTTOM), at(b, WIDE, TOP), at(b, NARROW, BOTTOM)), List(4) { n }, glass = true)
        }
        return Mesh(points.toFloatArray(), corners.toShortArray())
    }

    /** A flat piece [w] by [h] about the origin, its picture upright on it. */
    fun sheet(w: Float, h: Float): Mesh {
        val points = listOf(-1 to -1, 1 to -1, 1 to 1, -1 to 1).flatMap { (x, y) -> listOf(x * w / 2, y * h / 2, 0f, 0f, 0f, 1f, (x + 1) / 2f, (1 - y) / 2f, 0f) }
        return Mesh(points.toFloatArray(), shortArrayOf(0, 1, 2, 0, 2, 3))
    }

    /** A cord through [line]. */
    fun cord(line: List<Pair<Float, Float>>): Mesh {
        val points = line.flatMap { (x, y) -> listOf(-.011f, .011f).flatMap { listOf(x, y + it, 0f, 0f, 0f, 1f, 0f, 0f, 0f) } }
        val corners = (0 until line.size - 1).flatMap { k -> listOf(0, 2, 3, 0, 3, 1).map { (k * 2 + it).toShort() } }
        return Mesh(points.toFloatArray(), corners.toShortArray())
    }

    /** A pane seen through a cut screen of stars: with the flame behind it, or none. */
    fun pane(lit: Boolean): Bitmap {
        val picture = Bitmap.createBitmap(192, 320, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(picture)
        canvas.drawPaint(Paint().apply {
            shader = if (lit) {
                RadialGradient(96f, 192f, 218f, intArrayOf(0xFFFFFBED.toInt(), 0xFFFFDE9E.toInt(), 0xFFED9947.toInt(), 0xFF994D1F.toInt()), floatArrayOf(0f, .3f, .75f, 1f), Shader.TileMode.CLAMP)
            } else {
                LinearGradient(0f, 0f, 192f, 320f, 0xFF576B94.toInt(), 0xFF243052.toInt(), Shader.TileMode.CLAMP)
            }
        })
        val line = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE; color = 0xEB331A08.toInt(); strokeWidth = 7f }
        val arch = Path().apply {
            moveTo(14f, 306f)
            lineTo(14f, 110f)
            cubicTo(14f, 62f, 70f, 48f, 96f, 18f)
            cubicTo(122f, 48f, 178f, 62f, 178f, 110f)
            lineTo(178f, 306f)
            close()
        }
        canvas.drawPath(arch, line)
        canvas.clipPath(arch)
        line.strokeWidth = 4.5f
        for (x in floatArrayOf(96f, 14f, 178f)) for (i in 0..3) for (turn in floatArrayOf(0f, 45f)) {
            canvas.save()
            canvas.translate(x, 18f + i * 96 + if (x == 96f) 48 else 0)
            canvas.rotate(turn)
            canvas.drawRect(-27f, -27f, 27f, 27f, line)
            canvas.restore()
        }
        return picture
    }

    /** The days' numbers, ten in a row: white, and under those the same on a white ground for the chosen one. */
    fun numbers(): Bitmap {
        val picture = Bitmap.createBitmap(1280, 384, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(picture)
        val ink = Paint(Paint.ANTI_ALIAS_FLAG).apply { textSize = 40f; typeface = AppFonts.sansFace; fontFeatureSettings = "tnum"; textAlign = Paint.Align.CENTER; style = Paint.Style.FILL_AND_STROKE; strokeWidth = 1.2f }
        val ground = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = android.graphics.Color.WHITE }
        for (i in 0 until 60) {
            val x = i % 10 * 128f
            val y = i / 10 * 64f
            if (i >= 30) canvas.drawRoundRect(x + 30, y + 7, x + 98, y + 57, 25f, 25f, ground)
            ink.color = if (i >= 30) 0xFF0F1C40.toInt() else android.graphics.Color.WHITE
            canvas.drawText((i % 30 + 1).toString(), x + 64, y + 32 - (ink.ascent() + ink.descent()) / 2, ink)
        }
        return picture
    }

    /** A clear night, [width] by [height], down to [ground], where a mosque stands; [unit] is a dp of it. */
    fun night(width: Int, height: Int, ground: Float, unit: Float): Bitmap {
        val picture = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        CanvasDrawScope().draw(Density(unit), LayoutDirection.Ltr, ComposeCanvas(picture.asImageBitmap()), Size(width.toFloat(), height.toFloat())) {
            drawRect(Brush.verticalGradient(0f to Color(0xFF070C22), .4f to Color(0xFF0F1B45), .78f to Color(0xFF1E3A6E), 1f to Color(0xFF3F6E95), endY = ground))
            var q = 7L
            fun next(): Float { q = q * 16_807 % 2_147_483_647; return q % 10_007 / 10_007f }
            repeat(150) {
                val a = .2f + .55f * next()
                val r = (.4f + .7f * next()) * unit
                drawCircle(Color.White.copy(alpha = a), r, Offset(next() * width, next() * ground * .8f))
            }
            val k = maxOf(unit, width / 420f)
            mosque(Offset(width * .14f, ground), .75f * k, Color(0xFF1C3560))
            mosque(Offset(width * .88f, ground), .8f * k, Color(0xFF1C3560))
            mosque(Offset(width * .5f, ground), 1.1f * k, Color(0xFF0B1838))
            drawRect(Color(0xFF0B1838), Offset(0f, ground - 1), Size(width.toFloat(), height - ground + 1))
        }
        return picture
    }
}
