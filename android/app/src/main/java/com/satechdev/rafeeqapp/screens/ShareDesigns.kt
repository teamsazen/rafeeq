package com.satechdev.rafeeqapp.screens

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.BitmapShader
import android.graphics.BlurMaskFilter
import android.graphics.Canvas
import android.graphics.LinearGradient
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.Path
import android.graphics.PorterDuff
import android.graphics.PorterDuffXfermode
import android.graphics.RadialGradient
import android.graphics.RectF
import android.graphics.Shader
import androidx.annotation.StringRes
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.drawscope.CanvasDrawScope
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import com.satechdev.rafeeqapp.R
import kotlin.math.PI
import kotlin.math.ceil
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.hypot
import kotlin.math.pow
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.math.sqrt
import kotlin.math.tan

/** The ayah picture's designs. Each has a light and a dark face, and is drawn anew for every shape. */
enum class ShareDesign(@StringRes val title: Int) {
    Safha(R.string.designSafha),
    Jali(R.string.designJali),
    Mehrab(R.string.designMehrab),
    Zellige(R.string.designZellige),
    Sona(R.string.designSona),
    Multani(R.string.designMultani),
    Ajrak(R.string.designAjrak),
    Raat(R.string.designRaat),
    Shamsa(R.string.designShamsa),
    Saada(R.string.designSaada),
}

/** Where a design leaves room for the words, and their colours. The shortest side of a picture is 360 units. */
internal class ShareLayout(
    val ink: Int,
    /** The translation and the foot. */
    val quiet: Int,
    val name: Int,
    /** The surah's name: its top, its height and the most it may be wide. */
    val nameTop: Float,
    val nameSize: Float,
    val nameRoom: Float,
    /** The room for the ayah, and its top once there is no name above it. */
    val top: Float,
    val bareTop: Float,
    val side: Float,
    val bottom: Float,
    /** How far in the foot stands. */
    val footSide: Float,
    val footBottom: Float,
    /** The name is written in gold rather than in [name]. */
    val gilded: Boolean = false,
)

private const val TAU = (2 * PI).toFloat()
private const val GOLD = 0xD2A650
private const val PALE_GOLD = 0xE3BE72

private fun hex(rgb: Int, alpha: Float = 1f) = ((alpha * 255).roundToInt() shl 24) or rgb

/** From [square] for a square or a wide picture to [tall] for a 9:16 one. */
private fun between(w: Float, h: Float, tall: Float, square: Float) = square + (tall - square) * ((h / w - 1) / .7778f).coerceIn(0f, 1f)

/** The tiles of a [w] wide side that come nearest to [size]. */
private fun tiles(w: Float, size: Float) = (w / size).roundToInt()

private fun zelligeTop(w: Float, h: Float) = if (h > w * 1.2f) w / tiles(w, 36f) - 2 else 14f
private fun zelligeSign(w: Float, h: Float) = between(w, h, 78f, 56f)
private fun archTop(w: Float, h: Float) = between(w, h, 92f, 22f)
private fun ajrakEdge(w: Float) = w / tiles(w, 51.4f) * .96f
private fun shamsaMiddle(w: Float, h: Float) = between(w, h, 132f, 46f)
private fun shamsaRadius(w: Float, h: Float) = between(w, h, 92f, 66f)
private fun multaniTop(w: Float, h: Float, named: Boolean) = if (named) between(w, h, 120f, 78f) else between(w, h, 76f, 60f)

internal fun ShareDesign.layout(w: Float, h: Float, dark: Boolean, named: Boolean): ShareLayout {
    fun by(tall: Float, square: Float) = between(w, h, tall, square)
    fun pick(day: Int, night: Int) = hex(if (dark) night else day)
    // Without the name the ayah has its room too.
    fun open(
        ink: Int, quiet: Int, name: Int, nameTop: Float, nameSize: Float, top: Float, side: Float, bottom: Float, footSide: Float, footBottom: Float,
        gilded: Boolean = false, bareTop: Float = maxOf(side, top - 56), nameRoom: Float = w - 2 * side,
    ) = ShareLayout(ink, quiet, name, nameTop, nameSize, nameRoom, top, bareTop, side, bottom, footSide, footBottom, gilded)
    return when (this) {
        ShareDesign.Safha -> open(pick(0x0A3F3B, 0xF6EEDC), pick(0x5B4A2E, 0xCFC7B2), pick(0x0A4A45, PALE_GOLD), by(72f, 42f), by(92f, 62f), by(172f, 102f), 42f, 62f, 42f, 41f)
        ShareDesign.Jali -> open(pick(0x3B2611, 0xFFF1D2), pick(0x5A3D1E, 0xDCD3BF), pick(0x3B2611, 0xFFF1D2), by(80f, 26f), by(92f, 64f), by(190f, 88f), 28f, 46f, 20f, 18f)
        ShareDesign.Mehrab -> archTop(w, h).let { arch ->
            val top = arch + by(178f, 104f)
            open(pick(0x0A3F3B, 0xFBF0D6), pick(0x5B4A2E, 0xCDC5B0), pick(0x8A5A14, PALE_GOLD), arch + by(84f, 52f), by(84f, 54f), top, 42f, 60f, 44f, 42f, bareTop = top - 34, nameRoom = w * .5f)
        }
        ShareDesign.Zellige -> {
            val edge = w / tiles(w, 36f)
            val top = zelligeTop(w, h) + zelligeSign(w, h) + 6
            open(pick(0x14354D, 0xF7F1E2), pick(0x47606F, 0xC2CBD0), hex(0xFFF6DF), zelligeTop(w, h) + 4, by(62f, 46f), top, edge + 14, edge + 30, edge + 15, edge + 12, bareTop = edge + 16, nameRoom = by(150f, 134f))
        }
        ShareDesign.Sona -> open(hex(0xFFF4DA), hex(0xD8CBAE), hex(PALE_GOLD), by(82f, 26f), by(96f, 70f), by(200f, 96f), 30f, 48f, 22f, 18f, gilded = true)
        ShareDesign.Multani -> (multaniTop(w, h, named) + 8).let { top ->
            open(pick(0x0F2F70, 0xF2F7FF), pick(0x3F5688, 0xB9C7E2), hex(0xFFFFFF), by(28f, 14f), by(80f, 58f), top, 45f, 62f, 47f, 44f, bareTop = top, nameRoom = w - 170)
        }
        ShareDesign.Ajrak -> ajrakEdge(w).let { m ->
            open(hex(0xFFF6E8), hex(0xD9D3DC), hex(0xFFF6E8), m + by(26f, 11f), by(80f, 48f), m + by(120f, 62f), m + 13, m + 30, m + 14, m + 13)
        }
        ShareDesign.Raat -> by(200f, 84f).let { top ->
            // The moon stands beside the name in a square.
            open(hex(0xFFF8E6), hex(0xC9D2EA), hex(0xF6E6BA), by(92f, 20f), by(92f, 64f), top, 26f, 92f, 18f, 10f, bareTop = top, nameRoom = w - by(60f, 190f))
        }
        ShareDesign.Shamsa -> shamsaRadius(w, h).let { r ->
            val middle = shamsaMiddle(w, h)
            val top = middle + r * 1.36f + by(34f, 4f)
            open(hex(0xFFF6DF), hex(0xCBD3EA), hex(0xFBE7B2), middle - by(34f, 22f), by(68f, 46f), top, 28f, 44f, 20f, 17f, bareTop = top, nameRoom = r * 1.5f)
        }
        ShareDesign.Saada -> open(pick(0x1C2A28, 0xF4F0E6), pick(0x66706C, 0xB8B8B0), pick(0x0A4A45, PALE_GOLD), by(90f, 30f), by(96f, 70f), by(205f, 100f), 30f, 46f, 20f, 18f)
    }
}

/** Draws the design's ground on a [w] × [h] canvas, with a place for the name when it is [named]. No dot or star comes near the ayah, where it could be read as a letter's. */
internal fun ShareDesign.draw(on: Canvas, w: Float, h: Float, dark: Boolean, named: Boolean, context: Context) {
    val art = ShareArt(on, w, h, dark, named, context)
    when (this) {
        ShareDesign.Safha -> art.safha()
        ShareDesign.Jali -> art.jali()
        ShareDesign.Mehrab -> art.mehrab()
        ShareDesign.Zellige -> art.zellige()
        ShareDesign.Sona -> art.sona()
        ShareDesign.Multani -> art.multani()
        ShareDesign.Ajrak -> art.ajrak()
        ShareDesign.Raat -> art.raat()
        ShareDesign.Shamsa -> art.shamsa()
        ShareDesign.Saada -> art.saada()
    }
}

private class ShareArt(private val on: Canvas, private val w: Float, private val h: Float, private val dark: Boolean, private val named: Boolean, private val context: Context) {
    private val all = RectF(0f, 0f, w, h)

    private fun by(tall: Float, square: Float) = between(w, h, tall, square)

    // ---------- Paint ----------

    private fun fill(color: Int) = Paint(Paint.ANTI_ALIAS_FLAG).apply { this.color = color }
    private fun fill(shader: Shader) = Paint(Paint.ANTI_ALIAS_FLAG).apply { this.shader = shader }
    private fun Paint.line(width: Float) = apply {
        style = Paint.Style.STROKE
        strokeWidth = width
        strokeJoin = Paint.Join.ROUND
    }

    /** Stops are places from 0 to 1 with their colours. */
    private fun linear(box: RectF, right: Float, down: Float, vararg stops: Pair<Float, Int>) = LinearGradient(
        box.left, box.top, box.left + right * box.width(), box.top + down * box.height(),
        IntArray(stops.size) { stops[it].second }, FloatArray(stops.size) { stops[it].first }, Shader.TileMode.CLAMP,
    )

    private fun oval(x: Float, y: Float, rx: Float, ry: Float, vararg stops: Pair<Float, Int>) =
        RadialGradient(0f, 0f, 1f, IntArray(stops.size) { stops[it].second }, FloatArray(stops.size) { stops[it].first }, Shader.TileMode.CLAMP).apply {
            setLocalMatrix(Matrix().apply { setScale(rx, ry); postTranslate(x, y) })
        }

    private fun path(draw: Path.() -> Unit) = Path().apply(draw)
    private fun box(edge: Float, bottom: Float = edge) = RectF(edge, edge, w - edge, h - bottom)
    private fun round(box: RectF, r: Float) = path { addRoundRect(box, r, r, Path.Direction.CW) }

    /** [shape]'s shadow, [down] below it. */
    private fun shadow(shape: Path, down: Float, soft: Float, color: Int) {
        val paint = fill(color).apply { maskFilter = BlurMaskFilter(soft, BlurMaskFilter.Blur.NORMAL) }
        on.save()
        on.translate(0f, down)
        on.drawPath(shape, paint)
        on.restore()
    }

    private fun layer(alpha: Float = 1f, draw: () -> Unit) {
        val saved = on.saveLayerAlpha(all, (alpha * 255).roundToInt())
        draw()
        on.restoreToCount(saved)
    }

    /** Within a [layer]: keeps what is drawn as strongly as [shader], or takes it away. */
    private fun keep(shader: Shader, out: Boolean = false, box: RectF = all) =
        on.drawRect(box, fill(shader).apply { xfermode = PorterDuffXfermode(if (out) PorterDuff.Mode.DST_OUT else PorterDuff.Mode.DST_IN) })

    private fun grain(strength: Float) {
        val tile = BitmapFactory.decodeResource(context.resources, R.drawable.wall_grain, BitmapFactory.Options().apply { inScaled = false })
        on.drawRect(all, fill(BitmapShader(tile, Shader.TileMode.REPEAT, Shader.TileMode.REPEAT)).apply { alpha = (strength * 255).roundToInt() })
    }

    // ---------- Patterns ----------

    private fun Path.star(x: Float, y: Float, r: Float, inner: Float = .7654f, points: Int = 8) {
        for (i in 0 until points * 2) {
            val a = i * PI.toFloat() / points
            val far = if (i % 2 == 1) r * inner else r
            if (i == 0) moveTo(x + far * cos(a), y + far * sin(a)) else lineTo(x + far * cos(a), y + far * sin(a))
        }
        close()
    }

    /** A petal pointing along [a], from [from] to [to] of ([x], [y]). */
    private fun Path.petal(x: Float, y: Float, a: Float, from: Float, to: Float, wide: Float) {
        val c = cos(a)
        val s = sin(a)
        fun px(r: Float, o: Float) = x + c * r - s * o
        fun py(r: Float, o: Float) = y + s * r + c * o
        val m = from + (to - from) * .55f
        val n = from + (m - from) * .4f
        moveTo(px(from, 0f), py(from, 0f))
        cubicTo(px(n, wide), py(n, wide), px(m, wide * 1.15f), py(m, wide * 1.15f), px(to, 0f), py(to, 0f))
        cubicTo(px(m, -wide * 1.15f), py(m, -wide * 1.15f), px(n, -wide), py(n, -wide), px(from, 0f), py(from, 0f))
        close()
    }

    private fun Path.petals(x: Float, y: Float, count: Int, from: Float, to: Float, wide: Float, turn: Float = 0f) {
        for (i in 0 until count) petal(x, y, turn + i * TAU / count, from, to, wide)
    }

    /**
     * The twelve-pointed star pattern, drawn as the old masters did (Hankin's way): over a floor of
     * twelve, six and four sided tiles of [side], lines leave the middle of every side at [angle]
     * and end where they meet.
     */
    private fun girih(side: Float, angle: Float, cx: Float, cy: Float) = path {
        val lean = angle * PI.toFloat() / 180
        val step = side / tan(PI.toFloat() / 12) + side
        val rise = step * sqrt(3f) / 2
        fun tile(x: Float, y: Float, n: Int, turn: Float) {
            if (x < -3 * side || x > w + 3 * side || y < -3 * side || y > h + 3 * side) return
            val r = side / (2 * sin(PI.toFloat() / n))
            val px = FloatArray(n) { x + r * cos(turn + (it + .5f) * TAU / n) }
            val py = FloatArray(n) { y + r * sin(turn + (it + .5f) * TAU / n) }
            val mx = FloatArray(n) { (px[it] + px[(it + 1) % n]) / 2 }
            val my = FloatArray(n) { (py[it] + py[(it + 1) % n]) / 2 }
            for (i in 0 until n) {
                val j = (i + 1) % n
                val k = (j + 1) % n
                val ex = (px[j] - px[i]) / side
                val ey = (py[j] - py[i]) / side
                val fx = (px[k] - px[j]) / side
                val fy = (py[k] - py[j]) / side
                // Inwards from each side: towards the tile's middle.
                val inX = (x - mx[i]) / hypot(x - mx[i], y - my[i])
                val inY = (y - my[i]) / hypot(x - mx[i], y - my[i])
                val jnX = (x - mx[j]) / hypot(x - mx[j], y - my[j])
                val jnY = (y - my[j]) / hypot(x - mx[j], y - my[j])
                val ux = ex * cos(lean) + inX * sin(lean)
                val uy = ey * cos(lean) + inY * sin(lean)
                val vx = -fx * cos(lean) + jnX * sin(lean)
                val vy = -fy * cos(lean) + jnY * sin(lean)
                val t = ((mx[j] - mx[i]) * vy - (my[j] - my[i]) * vx) / (ux * vy - uy * vx)
                if (i == 0) moveTo(mx[i], my[i]) else lineTo(mx[i], my[i])
                lineTo(mx[i] + ux * t, my[i] + uy * t)
            }
            close()
        }
        val count = ceil((w + h) / step).toInt() + 1
        for (j in -count..count) for (i in -count..count) {
            val x = cx + (i + if (j and 1 == 1) .5f else 0f) * step
            val y = cy + j * rise
            tile(x, y, 12, 0f)
            for (k in 0..2) (k * PI.toFloat() / 3).let { tile(x + cos(it) * step / 2, y + sin(it) * step / 2, 4, it) }
            for (k in 0..1) (PI.toFloat() / 6 + k * PI.toFloat() / 3).let { tile(x + cos(it) * step / sqrt(3f), y + sin(it) * step / sqrt(3f), 6, PI.toFloat() / 6) }
        }
    }

    /** Strapwork: a wide line with a thin one in the ground's colour along its middle. */
    private fun strap(lines: Path, shader: Shader, ground: Int?, wide: Float, thin: Float, strength: Float = 1f) {
        on.drawPath(lines, fill(shader).line(wide).apply { alpha = (strength * 255).roundToInt() })
        if (ground != null) on.drawPath(lines, fill(ground).line(thin))
    }

    private fun gold(box: RectF = all) = linear(box, 1f, 1f, 0f to hex(0xFBE3A6), .4f to hex(0xC8993F), .65f to hex(0xF2D48A), 1f to hex(0x8E641E))

    // ---------- The designs ----------

    /** A page of the mushaf, in the app's braid. */
    fun safha() {
        on.drawColor(hex(if (dark) 0x151A19 else 0xFFFBF1))
        grain(if (dark) .16f else .2f)
        CanvasDrawScope().draw(Density(1f), LayoutDirection.Ltr, androidx.compose.ui.graphics.Canvas(on), Size(w, h)) {
            Braid(size, 1f, edge = 21f, band = 14f).draw(this, if (dark) NameTone.Dark else NameTone.Light)
        }
    }

    /** The Tilawat screen's wall: light through a carved screen. */
    fun jali() {
        on.drawRect(
            all,
            fill(
                if (dark) linear(all, .4f, 1f, 0f to hex(0x1E2A42), .6f to hex(0x111826), 1f to hex(0x0A0E15))
                else linear(all, .4f, 1f, 0f to hex(0xF6E2C2), .55f to hex(0xE6C598), 1f to hex(0xCFA56F)),
            ),
        )
        layer(if (dark) .42f else 1f) {
            on.save()
            on.translate(-60f, -90f)
            on.skew(0f, tan(19 * PI.toFloat() / 180))
            on.skew(tan(-13 * PI.toFloat() / 180), 0f)
            on.drawRect(-300f, -500f, 1100f, 1400f, fill(hex(if (dark) 0x93ADDA else 0xFFF7E0)))
            val screen = path { for (r in -6..15) for (q in -3..11) star(q * 66f, r * 66f, 33f) }
            on.drawPath(screen, fill(hex(0)).line(8f).apply {
                xfermode = PorterDuffXfermode(PorterDuff.Mode.DST_OUT)
                maskFilter = BlurMaskFilter(2f, BlurMaskFilter.Blur.NORMAL)
            })
            on.restore()
            keep(linear(all, .7f, 1f, 0f to hex(0), .45f to hex(0, .6f), 1f to hex(0, .06f)))
            keep(oval(w / 2, h * .54f, w * .6f, h * .4f, 0f to hex(0, .94f), .6f to hex(0, .8f), 1f to 0), out = true)
        }
        grain(if (dark) .35f else .75f)
    }

    /** A mosque's niche, in gold strapwork. */
    fun mehrab() {
        on.drawRect(all, fill(if (dark) linear(all, 0f, 1f, 0f to hex(0x0C2B29), 1f to hex(0x061413)) else linear(all, 0f, 1f, 0f to hex(0x0F5E59), 1f to hex(0x073733))))
        val leaf = linear(all, 1f, 1f, 0f to hex(0xF4DC9C), .5f to hex(GOLD), 1f to hex(0xA87A2A))
        strap(girih(by(19f, 17f), 62f, w / 2, by(64f, 40f)), leaf, hex(if (dark) 0x0A2422 else 0x0B4F4A), 2.7f, 1.1f, .92f)
        val left = 30f
        val right = w - left
        val foot = h - 30
        val top = archTop(w, h)
        val shoulder = by(218f, 122f)
        val c = w / 2
        fun arch(e: Float) = path {
            moveTo(left - e, foot + e)
            lineTo(left - e, top + shoulder)
            cubicTo(left - e, top + shoulder * .42f, c - w * .17f, top + shoulder * .36f - e, c, top - e * 1.5f)
            cubicTo(c + w * .17f, top + shoulder * .36f - e, right + e, top + shoulder * .42f, right + e, top + shoulder)
            lineTo(right + e, foot + e)
            close()
        }
        shadow(arch(9f), 5f, 12f, hex(0x021A18, .5f))
        on.drawPath(arch(9f), fill(leaf))
        on.drawPath(arch(6.5f), fill(hex(if (dark) 0x0A2422 else 0x0A4A45)))
        on.drawPath(arch(1.5f), fill(leaf))
        on.drawPath(arch(0f), fill(hex(if (dark) 0x0E1513 else 0xFFFAEC)))
    }

    /** Cut tiles, as in Morocco, with the surah's name on a sign. */
    fun zellige() {
        val across = tiles(w, 36f)
        val u = w / across
        val down = (h / u).roundToInt()
        val v = h / down
        val colors = intArrayOf(0x1B5E94, 0x0E7A6B, 0xC8892A, 0xB6472E)
        on.drawColor(hex(0xF4EAD6))
        fun color(q: Int, r: Int) = if ((q + r) % 2 == 1) 0 else 1 + ((q shr 1) + (r shr 1)) % 3
        val rings = Path()
        for (r in 0..down) for (q in 0..across) {
            on.drawPath(path { star(q * u, r * v, u / 2) }, fill(hex(colors[color(q, r)])))
            rings.star(q * u, r * v, u * .33f)
        }
        on.drawPath(rings, fill(hex(0xF7EEDB)).line(1.3f))
        for (r in 0..down) for (q in 0..across) {
            val k = color(q, r)
            on.drawPath(path { star(q * u, r * v, u * .2f) }, fill(hex(if (k > 0) 0xF7EEDB else 0xE9A63A)))
            on.drawCircle(q * u, r * v, 2.4f, fill(hex(colors[k])))
            on.drawPath(path { star((q + .5f) * u, (r + .5f) * v, u * .17f, .5f, 4) }, fill(hex(0x1B3F5E)))
        }
        val panel = round(box(u), 5f)
        shadow(panel, 3f, 6f, hex(0x0B2233, .45f))
        on.drawPath(panel, fill(hex(0xC8892A)))
        on.drawPath(round(box(u + 2), 3.5f), fill(hex(if (dark) 0x10181E else 0xFFFDF7)))
        on.drawPath(round(box(u + 6), 2f), fill(hex(0xC8892A)).line(.8f))
        if (!named) return
        val top = zelligeTop(w, h)
        val wide = by(220f, 196f)
        val high = zelligeSign(w, h)
        val sign = cartouche((w - wide) / 2, top, wide, high)
        shadow(sign, 3f, 6f, hex(0x0B2233, .45f))
        on.drawPath(sign, fill(hex(0x1B5E94)))
        on.drawPath(sign, fill(hex(0xF0C667)).line(2f))
        on.drawPath(cartouche((w - wide) / 2 + 8, top + 4.5f, wide - 16, high - 9), fill(hex(0xF0C667, .8f)).line(.8f))
    }

    private fun cartouche(x: Float, y: Float, wide: Float, high: Float) = path {
        val r = high / 2
        val k = high * .32f
        val right = x + wide
        val foot = y + high
        moveTo(x + r, y)
        lineTo(right - r, y)
        cubicTo(right - r + k * .4f, y + k * .9f, right - k * .6f, y + k * .5f, right, y + r)
        cubicTo(right - k * .6f, foot - k * .5f, right - r + k * .4f, foot - k * .9f, right - r, foot)
        lineTo(x + r, foot)
        cubicTo(x + r - k * .4f, foot - k * .9f, x + k * .6f, foot - k * .5f, x, y + r)
        cubicTo(x + k * .6f, y + k * .5f, x + r - k * .4f, y + k * .9f, x + r, y)
        close()
    }

    /** Gold on black, clear behind the words. */
    fun sona() {
        on.drawRect(all, fill(oval(w / 2, h * .35f, w * .8f, h * .8f, 0f to hex(0x2A2317), 1f to hex(0x0C0A07))))
        val middle = if (h > w * 1.2f) h * .2f else h * .24f
        layer {
            strap(girih(26f, 46f, w / 2, middle), gold(), null, .6f, 0f, .55f)
            strap(girih(26f, 62f, w / 2, middle), gold(), hex(0x14110B), 2.6f, 1.1f)
            val calm = arrayOf(0f to hex(0, .95f), .62f to hex(0, .86f), 1f to 0)
            keep(oval(w / 2, h * .52f, w * .72f, h * .56f, *calm), out = true)
            keep(oval(w / 2, by(130f, 61f), by(150f, 120f), by(72f, 56f), *calm), out = true)
            val foot = RectF(0f, h - 56, w, h)
            keep(linear(foot, 0f, 1f, 0f to 0, .45f to hex(0, .86f), 1f to hex(0, .86f)), out = true, box = foot)
        }
    }

    /** Multan's blue and turquoise tiles. */
    fun multani() {
        val blue = hex(0x143F94)
        val turquoise = hex(0x26A9B8)
        val across = tiles(w, 60f)
        val u = w / across
        val down = (h / u).roundToInt()
        val v = h / down
        on.drawColor(hex(0xF6FAFD))
        fun disc(x: Float, y: Float, r: Float, ring: Float) {
            on.drawCircle(x, y, r, fill(hex(0xFFFFFF)))
            on.drawCircle(x, y, r, fill(blue).line(ring))
        }
        fun bud(x: Float, y: Float) {
            on.drawPath(path { petals(x, y, 4, 3f, 13f, 4.2f, PI.toFloat() / 4) }, fill(turquoise))
            on.drawPath(path { petals(x, y, 4, 3f, 12f, 3f) }, fill(blue))
            disc(x, y, 3.4f, 1.1f)
        }
        fun flower(x: Float, y: Float) {
            for (k in 0..3) {
                val a = k * PI.toFloat() / 2 + PI.toFloat() / 4
                on.drawLine(x + cos(a) * 10, y + sin(a) * 10, x + cos(a) * 31, y + sin(a) * 31, fill(blue).line(1.2f))
                on.drawPath(path { for (q in intArrayOf(-1, 1)) petal(x + cos(a) * 17, y + sin(a) * 17, a + q * .95f, 0f, 11f, 2.9f) }, fill(turquoise))
            }
            on.drawPath(path { petals(x, y, 8, 4f, 14.5f, 4f) }, fill(blue))
            on.drawPath(path { petals(x, y, 8, 5f, 10.5f, 1.7f) }, fill(hex(0x6FA3E0)))
            disc(x, y, 4.2f, 1.2f)
            on.drawCircle(x, y, 1.7f, fill(turquoise))
        }
        for (r in 0..down) for (q in 0..across) {
            bud(q * u, r * v)
            if (q < across && r < down) flower((q + .5f) * u, (r + .5f) * v)
        }
        val joint = fill(hex(0xD4E1EE)).line(.7f)
        for (r in 0..down) on.drawLine(0f, r * v, w, r * v, joint)
        for (q in 0..across) on.drawLine(q * u, 0f, q * u, h, joint)

        val m = 30f
        val top = multaniTop(w, h, named)
        val crown = by(14f, 8f)
        val body = path {
            moveTo(m, h - m)
            lineTo(m, top - 10)
            cubicTo(m, top - 34, m + 30, top - 36, m + 34, top - 46)
            cubicTo(m + 40, crown, m + 70, crown, m + 92, crown)
            lineTo(w - m - 92, crown)
            cubicTo(w - m - 70, crown, w - m - 40, crown, w - m - 34, top - 46)
            cubicTo(w - m - 30, top - 36, w - m, top - 34, w - m, top - 10)
            lineTo(w - m, h - m)
            close()
        }
        shadow(body, 3f, 8f, hex(0x0B2455, .35f))
        on.drawPath(body, fill(linear(all, 0f, 1f, 0f to hex(0x1A50B0), 1f to hex(0x0E3078))))
        on.drawPath(round(RectF(m + 5, top, w - m - 5, h - m - 5), 3f), fill(hex(if (dark) 0x0B1838 else 0xFCFEFF)))
        on.drawPath(round(RectF(m + 9, top + 4, w - m - 9, h - m - 9), 2f), fill(turquoise).line(1f))
    }

    /** Sindh's block print, red and indigo. */
    fun ajrak() {
        val red = hex(0x8E1F1B)
        val indigo = hex(0x16244E)
        val cream = hex(0xF6EBDD)
        val black = hex(0x1A0F10)
        val across = tiles(w, 51.4f)
        val u = w / across
        val down = (h / u).roundToInt()
        val v = h / down
        on.drawColor(red)
        fun rosette(x: Float, y: Float) {
            on.drawCircle(x, y, u * .47f, fill(indigo))
            on.drawCircle(x, y, u * .47f, fill(cream).line(1.3f))
            for (k in 0 until 20) on.drawCircle(x + u * .4f * cos(k * TAU / 20), y + u * .4f * sin(k * TAU / 20), 1.15f, fill(cream))
            val star = path { star(x, y, u * .33f, .72f) }
            on.drawPath(star, fill(red))
            on.drawPath(star, fill(cream).line(1.1f))
            on.drawPath(path { petals(x, y, 8, 3f, u * .235f, 3.3f) }, fill(cream))
            on.drawCircle(x, y, 4f, fill(indigo))
            on.drawCircle(x, y, 4f, fill(cream).line(1f))
            on.drawCircle(x, y, 1.3f, fill(cream))
        }
        for (r in 0..down) for (q in 0..across) {
            if (r < down && q < across) rosette((q + .5f) * u, (r + .5f) * v)
            val star = path { star(q * u, r * v, u * .24f, .42f, 4) }
            on.drawPath(star, fill(black))
            on.drawPath(star, fill(cream).line(1f))
            on.drawCircle(q * u, r * v, 2.6f, fill(cream))
        }
        val m = ajrakEdge(w)
        for ((out, color) in listOf(7f to black, 5f to cream, 3.5f to red)) on.drawRect(box(m - out), fill(color))
        on.drawRect(box(m), fill(linear(box(m), 0f, 1f, 0f to hex(0x1B2B5C), 1f to hex(0x101A3B))))
        on.drawRect(box(m), fill(cream).line(1f))
        val room = w - 2 * m - 16
        val count = floor(room / 9).toInt()
        val beads = path { for (k in 0..count) for (y in floatArrayOf(m + 7, h - m - 7)) star(m + 8 + k * room / count, y, 3.2f, .45f, 4) }
        on.drawPath(beads, fill(hex(0xC9524A)))
    }

    /** A moonlit night over a mosque. */
    fun raat() {
        on.drawRect(all, fill(linear(all, 0f, 1f, 0f to hex(0x0A1130), .55f to hex(0x1C2C5E), 1f to hex(0x4B5A8F))))
        var seed = 11L
        fun next(): Float {
            seed = seed * 16807 % 2147483647
            return (seed / 2147483647.0).toFloat()
        }
        for (k in 0 until by(260f, 240f).toInt()) {
            val y = next().pow(1.4f) * h * .8f
            val r = .35f + next() * .85f
            val x = next() * w
            val light = next()
            // Only above the words.
            if (y <= by(88f, 22f)) on.drawCircle(x, y, r, fill(hex(0xFFFFFF, .25f + light * .6f)))
        }
        on.drawCircle(w - 54, 52f, 70f, fill(oval(w - 54, 52f, 70f, 70f, 0f to hex(0xFFF3CC, .55f), .4f to hex(0xFFE9B0, .16f), 1f to hex(0xFFE9B0, 0f))))
        val moon = path { addCircle(w - 51, 52.4f, 22f, Path.Direction.CW) }
        moon.op(path { addCircle(w - 42.6f, 49.2f, 18.5f, Path.Direction.CW) }, Path.Op.DIFFERENCE)
        on.drawPath(moon, fill(hex(0xFFF0C4)))

        val ground = h - 46
        fun minaret(x: Float, top: Float) = path {
            moveTo(x - 5, h); lineTo(x - 5, top + 26); lineTo(x - 7.5f, top + 26); lineTo(x - 7.5f, top + 22); lineTo(x - 4, top + 22); lineTo(x - 4, top + 10)
            cubicTo(x - 4, top + 5, x, top + 4, x, top - 4)
            cubicTo(x, top + 4, x + 4, top + 5, x + 4, top + 10)
            lineTo(x + 4, top + 22); lineTo(x + 7.5f, top + 22); lineTo(x + 7.5f, top + 26); lineTo(x + 5, top + 26); lineTo(x + 5, h)
            close()
        }
        fun dome(x: Float, y: Float, r: Float) = path {
            moveTo(x - r, h); lineTo(x - r, y)
            cubicTo(x - r * 1.22f, y - r * .62f, x - r * .42f, y - r * 1.02f, x, y - r * 1.55f)
            cubicTo(x + r * .42f, y - r * 1.02f, x + r * 1.22f, y - r * .62f, x + r, y)
            lineTo(x + r, h)
            close()
        }
        layer(.75f) {
            val far = fill(hex(0x26345F))
            for (shape in listOf(dome(w * .14f, ground + 8, 20f), dome(w * .86f, ground + 8, 20f), minaret(w * .035f, ground - 26), minaret(w * .965f, ground - 26))) on.drawPath(shape, far)
        }
        val near = fill(hex(0x0D1531))
        val c = w / 2
        for (shape in listOf(dome(c, ground + 4, 28f), dome(c - 46, ground + 8, 13f), dome(c + 46, ground + 8, 13f), minaret(c - 74, ground - 42), minaret(c + 74, ground - 42))) on.drawPath(shape, near)
        on.drawRect(0f, ground + 10, w, h, near)
    }

    /** A lapis page with a gilded sun, the surah's name inside. */
    fun shamsa() {
        val c = w / 2
        val y = shamsaMiddle(w, h)
        val r = shamsaRadius(w, h)
        on.drawRect(all, fill(oval(c, y, w * .95f, h * .95f, 0f to hex(0x2347A8), 1f to hex(0x0C1A4A))))
        on.drawPath(girih(11f, 60f, c, y), fill(hex(0xA9C0FF, .12f)).line(.7f))
        val pale = fill(hex(PALE_GOLD))
        for (k in 0 until 32) {
            val a = k * TAU / 32
            val odd = k % 2 == 1
            // The rays towards the ayah are shorter, and end in no dot.
            val low = sin(a) > .3f
            val far = r * (if (odd) 2.05f else 1.62f) * if (!low) 1f else if (odd) .72f else .86f
            on.drawLine(c + r * 1.34f * cos(a), y + r * 1.34f * sin(a), c + far * cos(a), y + far * sin(a), fill(hex(PALE_GOLD)).line(.9f))
            if (!low) on.drawCircle(c + far * cos(a), y + far * sin(a), if (odd) 1.7f else 1.1f, pale)
        }
        val leaf = linear(RectF(c - r * 1.4f, y - r * 1.4f, c + r * 1.4f, y + r * 1.4f), 1f, 1f, 0f to hex(0xFBE3A6), .5f to hex(GOLD), 1f to hex(0x9A6E22))
        fun ring(petals: Path, color: Int, edge: Float) {
            on.drawPath(petals, fill(hex(color)))
            on.drawPath(petals, fill(leaf).line(edge))
        }
        ring(path { petals(c, y, 32, r * .9f, r * 1.32f, 6.2f) }, 0x0C1A4A, 1.2f)
        ring(path { petals(c, y, 16, r * .8f, r * 1.2f, 9f, TAU / 32) }, 0x1B63B8, 1.2f)
        ring(path { petals(c, y, 16, r * .8f, r * 1.06f, 5.5f) }, 0xA8352C, 1f)
        on.drawCircle(c, y, r * .9f, fill(leaf))
        on.drawCircle(c, y, r * .86f, fill(hex(0x0E1F5A)))
        on.drawCircle(c, y, r * .8f, fill(hex(PALE_GOLD)).line(.8f).apply { pathEffect = android.graphics.DashPathEffect(floatArrayOf(1.5f, 3f), 0f) })
    }

    /** White paper with the pattern pressed into it. */
    fun saada() {
        on.drawColor(hex(if (dark) 0x191C1D else 0xF6F3EC))
        val lines = girih(24f, 58f, w / 2, h * .02f)
        layer {
            fun press(x: Float, y: Float, color: Int) {
                on.save()
                on.translate(x, y)
                on.drawPath(lines, fill(color).line(3.4f))
                on.restore()
            }
            press(1.2f, 1.4f, if (dark) hex(0, .75f) else hex(0xCFC8B8, .75f))
            press(-.9f, -1f, hex(if (dark) 0x33393A else 0xFFFFFF))
            press(0f, 0f, hex(if (dark) 0x212526 else 0xF3EFE6))
            keep(linear(all, 0f, 1f, 0f to hex(0), .3f to hex(0, .75f), .62f to hex(0, .12f), 1f to hex(0, .55f)))
        }
    }
}

/** The design's ground as a picture [px] wide. */
internal fun ShareDesign.ground(w: Float, h: Float, px: Int, dark: Boolean, named: Boolean, context: Context): Bitmap {
    val scale = px / w
    val picture = Bitmap.createBitmap(px, (h * scale).roundToInt(), Bitmap.Config.ARGB_8888)
    draw(Canvas(picture).apply { scale(scale, scale) }, w, h, dark, named, context)
    return picture
}
