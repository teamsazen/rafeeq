package com.satechdev.rafeeqapp.screens.mushaf

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.graphics.PorterDuff
import android.graphics.PorterDuffXfermode
import android.graphics.Rect
import android.graphics.RectF
import com.satechdev.rafeeqapp.data.quran.AyahLine
import com.satechdev.rafeeqapp.data.Settings
import com.satechdev.rafeeqapp.data.quran.BismillahLine
import com.satechdev.rafeeqapp.data.quran.BismillahStyle
import com.satechdev.rafeeqapp.data.quran.SixteenLineQuran
import com.satechdev.rafeeqapp.data.quran.SurahNameLine
import com.satechdev.rafeeqapp.screens.RING
import com.satechdev.rafeeqapp.screens.khattPaint
import com.satechdev.rafeeqapp.screens.placePage
import com.satechdev.rafeeqapp.screens.rightToLeft
import com.satechdev.rafeeqapp.ui.AppFonts
import com.satechdev.rafeeqapp.ui.Bismillah
import androidx.compose.ui.graphics.asAndroidPath
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.sin

/**
 * Draws the 16 line Quran's pages as they are in print, for the Mushaf on its stand: the ink, and
 * where there is gold, which the light catches. The same as iOS's MushafPaint. Used from several
 * threads at once.
 */
internal class MushafPaint(private val context: Context, private val quran: SixteenLineQuran, private val paper: Bitmap) {
    /** The bismillah's hand, as chosen in the reader. */
    private val hand = Settings.quranView.bismillah

    class Page(val color: Bitmap, /** Opaque where the page is gilded. */ val gold: Bitmap)

    fun page(n: Int, scale: Float) = Page(draw(n, scale, gold = false), draw(n, scale * .64f, gold = true))

    private fun draw(n: Int, scale: Float, gold: Boolean): Bitmap {
        val picture = Bitmap.createBitmap((WIDTH * scale).toInt(), (HEIGHT * scale).toInt(), if (gold) Bitmap.Config.ALPHA_8 else Bitmap.Config.ARGB_8888)
        val canvas = Canvas(picture)
        canvas.scale(scale, scale)
        if (!gold) {
            canvas.save()
            if (n % 2 == 0) canvas.scale(-1f, 1f, WIDTH / 2, 0f)
            canvas.drawBitmap(paper, null, RectF(0f, 0f, WIDTH, HEIGHT), Paint(Paint.FILTER_BITMAP_FLAG))
            canvas.restore()
        }
        // Before the first page and after the last there is only paper.
        if (n in 1..quran.pageCount) Drawing(canvas, n, gold).run { border(); head(); lines() }
        return picture
    }

    private inner class Drawing(val canvas: Canvas, val n: Int, val gold: Boolean) {
        private val fill = Paint(Paint.ANTI_ALIAS_FLAG)
        private val line = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE; color = GOLD }

        private fun fill(its: Int) = fill.apply { color = its }

        private fun star(x: Float, y: Float, r: Float, color: Int) {
            val path = Path()
            for (i in 0 until 16) {
                val a = (i * PI / 8).toFloat()
                val q = if (i % 2 == 1) r * .62f else r
                if (i == 0) path.moveTo(x + cos(a) * q, y + sin(a) * q) else path.lineTo(x + cos(a) * q, y + sin(a) * q)
            }
            path.close()
            canvas.drawPath(path, fill(color))
        }

        /** A band of eight-pointed stars between gold rules. */
        fun border() {
            if (!gold) canvas.drawRect(RectF(FRAME).apply { inset(BAND / 2, BAND / 2) }, line.apply { color = TEAL; strokeWidth = BAND })
            line.color = GOLD
            val nx = 23
            val ny = 34
            val sx = (FRAME.width() - BAND) / nx
            val sy = (FRAME.height() - BAND) / ny
            fun mark(x: Float, y: Float, k: Int) {
                if (k % 2 == 1) {
                    star(x, y, 10.5f, GOLD)
                    if (gold) fill.blendOut { star(x, y, 4f, TEAL) } else star(x, y, 4f, TEAL)
                } else {
                    val path = Path().apply { moveTo(x - 7, y); lineTo(x, y - 7); lineTo(x + 7, y); lineTo(x, y + 7); close() }
                    canvas.drawPath(path, fill(GOLD))
                }
            }
            for (i in 0..nx) for (y in floatArrayOf(FRAME.top + BAND / 2, FRAME.bottom - BAND / 2)) mark(FRAME.left + BAND / 2 + i * sx, y, i + 1)
            for (i in 1 until ny) for (x in floatArrayOf(FRAME.left + BAND / 2, FRAME.right - BAND / 2)) mark(x, FRAME.top + BAND / 2 + i * sy, i + 1)
            for ((d, w) in listOf(-7f to 3f, 0f to 4f, BAND to 4f)) canvas.drawRect(RectF(FRAME).apply { inset(d, d) }, line.apply { strokeWidth = w })
        }

        /** The surah and the juz above, the page's number below. */
        fun head() {
            if (gold) return
            val name = surah(46f, INK)
            val words = name(quran.surahForPage(n))
            canvas.drawText(words, FRAME.right - name.measureText(words), 86f, name)
            khatt("الجزء", 34f, INK, left = FRAME.left + 62, y = 80f)
            khatt(arabic(quran.juzForPage(n)), 92f, INK, left = FRAME.left + 4, y = 86f)
            khatt(arabic(n), 84f, INK, middle = 500f, y = 1400f)
        }

        fun lines() {
            val its = quran.pages[n - 1]
            val left = FRAME.left + BAND + 14
            val right = FRAME.right - BAND - 14
            val first = FRAME.top + BAND + 8
            val places = placePage(quran, n, right - left, FRAME.bottom - BAND - 8 - first, 0f)
            val height = places.lineHeight
            val word = khattPaint(places.fontSize).apply { color = INK }
            val ring = khattPaint(places.fontSize * RING).apply { color = RING_TEAL }
            its.forEachIndexed { i, line ->
                val y = first + places.top + i * height
                if (i < its.lastIndex && !gold) canvas.drawRect(left - 6, y + height - .7f, right + 6, y + height + .7f, fill(RULE))
                when (line) {
                    is SurahNameLine -> {
                        val box = RectF(left, y + 5, right, y + height - 5)
                        if (!gold) canvas.drawRoundRect(box, box.height() / 2, box.height() / 2, fill(TEAL))
                        box.inset(5f, 5f)
                        canvas.drawRoundRect(box, box.height() / 2, box.height() / 2, this.line.apply { strokeWidth = 3f })
                        // By where the name's ink is: its font leaves far more room under it than over it.
                        val name = surah(height * .84f, GOLD)
                        val drawn = Rect().also { name.getTextBounds(name(line.surahNumber), 0, 8, it) }
                        name.textSize *= min(1f, (height - 24) / drawn.height())
                        name.getTextBounds(name(line.surahNumber), 0, 8, drawn)
                        val base = box.centerY() - drawn.exactCenterY()
                        if (quran.bismillahInBanner(n, i)) {
                            // Side by side, with as much room between them as at the ends. The tall hands are too small to read here.
                            val its = if (hand == BismillahStyle.Script) hand else BismillahStyle.Long
                            val tall = height - 28
                            val wide = tall * Bismillah.WIDTH / Bismillah.height(its)
                            val gap = (right - left - wide - drawn.width()) / 3
                            bismillah(its, RectF(left + gap, box.centerY() - tall / 2, left + gap + wide, box.centerY() + tall / 2), GOLD)
                            canvas.drawText(name(line.surahNumber), right - gap - drawn.right, base, name)
                        } else {
                            canvas.drawText(name(line.surahNumber), 500 - drawn.exactCenterX(), base, name)
                        }
                    }
                    BismillahLine -> if (!gold) {
                        val room = (right - left) * .35f
                        bismillah(if (hand == BismillahStyle.Nastaleeq) BismillahStyle.Thuluth else hand, RectF(500 - room, y + height * .09f, 500 + room, y + height * .91f), INK)
                    }
                    is AyahLine -> if (!gold) places.lines[i]?.let { placed ->
                        word.textScaleX = placed.squeeze
                        ring.textScaleX = placed.squeeze
                        val base = y + height * .5f + places.fontSize * .29f
                        placed.words.forEachIndexed { k, w -> canvas.drawText(rightToLeft(w.text), left + placed.lefts[k], base, if (w.end) ring else word) }
                    }
                }
            }
        }

        private fun name(surah: Int) = "surah" + surah.toString().padStart(3, '0')
        private fun surah(size: Float, ink: Int) = Paint(Paint.ANTI_ALIAS_FLAG or Paint.SUBPIXEL_TEXT_FLAG).apply { typeface = AppFonts.surahFace; textSize = size; color = ink }

        /** The bismillah, fitted and centred in [box]. */
        private fun bismillah(hand: BismillahStyle, box: RectF, ink: Int) {
            val high = Bismillah.height(hand)
            val s = min(box.width() / Bismillah.WIDTH, box.height() / high)
            canvas.save()
            canvas.translate(box.centerX() - Bismillah.WIDTH * s / 2, box.centerY() - high * s / 2)
            canvas.scale(s, s)
            canvas.drawPath(Bismillah.path(context, hand).asAndroidPath(), fill(ink))
            canvas.restore()
        }

        private fun khatt(words: String, size: Float, ink: Int, left: Float? = null, middle: Float = 0f, y: Float) {
            val paint = khattPaint(size).apply { color = ink }
            val its = rightToLeft(words)
            canvas.drawText(its, left ?: (middle - paint.measureText(its) / 2), y, paint)
        }
    }

    private fun arabic(n: Int) = n.toString().map { '\u0660' + (it - '0') }.joinToString("")

    /** What is drawn with it is taken away instead. */
    private inline fun Paint.blendOut(its: () -> Unit) {
        xfermode = PorterDuffXfermode(PorterDuff.Mode.CLEAR)
        its()
        xfermode = null
    }

    companion object {
        const val WIDTH = 1000f
        const val HEIGHT = 1440f
        private val FRAME = RectF(86f, 112f, 914f, 1338f)
        private const val BAND = 34f
        private val INK = Color.rgb(18, 11, 6)
        private val TEAL = Color.rgb(8, 66, 59)
        private val RING_TEAL = Color.rgb(13, 102, 89)
        private val GOLD = Color.rgb(255, 199, 102)
        private val RULE = Color.rgb(204, 168, 107)
    }
}
