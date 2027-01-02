package com.satechdev.rafeeqapp.screens

import android.content.Context
import android.content.res.Configuration
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Rect
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import android.text.Layout
import android.text.SpannableStringBuilder
import android.text.Spanned
import android.text.StaticLayout
import android.text.TextDirectionHeuristics
import android.text.TextPaint
import android.text.style.LineHeightSpan
import android.text.style.RelativeSizeSpan
import android.util.LruCache
import androidx.annotation.StringRes
import com.satechdev.rafeeqapp.R
import com.satechdev.rafeeqapp.data.LauncherIcon
import com.satechdev.rafeeqapp.data.Settings
import com.satechdev.rafeeqapp.data.duas.Dua
import com.satechdev.rafeeqapp.data.quran.Editions
import com.satechdev.rafeeqapp.data.quran.IndoPakText
import com.satechdev.rafeeqapp.data.quran.QuranStore
import com.satechdev.rafeeqapp.data.quran.SurahNames
import com.satechdev.rafeeqapp.data.quran.withoutBismillah
import com.satechdev.rafeeqapp.ui.AppFonts
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.util.Locale
import kotlin.math.ceil
import kotlin.math.min
import kotlin.math.roundToInt

enum class ShareTone(@StringRes val title: Int) { Auto(R.string.auto), Light(R.string.shareLight), Dark(R.string.shareDark) }

enum class ShareName { Calligraphy, Plain, None }

/** A picture's shape, its shortest side 360 units. */
enum class ShareShape(@StringRes val title: Int, @StringRes val place: Int, val w: Float, val h: Float) {
    Square(R.string.shapeSquare, R.string.shapeSquareFor, 360f, 360f),
    Post(R.string.shapePost, R.string.shapePostFor, 360f, 450f),
    Story(R.string.shapeStory, R.string.shapeStoryFor, 360f, 640f),
    Wide(R.string.shapeWide, R.string.shapeWideFor, 640f, 360f),
}

/** Everything chosen about a picture but its ayah. */
data class ShareLook(
    val design: ShareDesign = ShareDesign.Safha,
    val tone: ShareTone = ShareTone.Auto,
    val name: ShareName = ShareName.Calligraphy,
    val translation: Boolean = true,
    val number: Boolean = true,
    val app: Boolean = true,
    /** Text sizes in percent of the design's own. */
    val arabicSize: Int = 100,
    val translationSize: Int = 100,
    val shape: ShareShape = ShareShape.Square,
) {
    fun dark(theme: Boolean) = if (tone == ShareTone.Auto) theme else tone == ShareTone.Dark

    fun encode() = listOf(design.name, tone.name, name.name, translation, number, app, arabicSize, translationSize, shape.name).joinToString(",")

    companion object {
        private const val KEY = "shareLook"

        fun decode(text: String?): ShareLook? = runCatching {
            val p = text!!.split(',')
            ShareLook(
                ShareDesign.valueOf(p[0]), ShareTone.valueOf(p[1]), ShareName.valueOf(p[2]), p[3].toBoolean(), p[4].toBoolean(), p[5].toBoolean(),
                p[6].toInt(), p[7].toInt(), ShareShape.valueOf(p[8]),
            )
        }.getOrNull()

        /** The look to open every picture with, once one was chosen for good. */
        var kept: ShareLook?
            get() = decode(Settings.string(KEY))
            set(value) = Settings.setString(KEY, value?.encode().orEmpty())
    }
}

/** The words of a picture: ayahs of one surah that follow each other. */
class ShareWords(
    val surah: Int,
    val first: Int,
    val last: Int,
    /** The surah's name and the app's, in the app's language. */
    val name: String,
    val app: String,
    val urdu: Boolean,
    /** Each ayah's text, and its end mark with the signs over it. */
    val ayahs: List<Pair<String, String>>,
    val translation: String?,
    /** The translation's language. */
    val language: String,
    /** Where a dua is from: then it is no ayah, and [name] is what it is for. */
    val dua: String? = null,
) {
    /** "67:14", or "67:14-15". */
    val reference = dua ?: ("$surah:$first" + if (last > first) "-$last" else "")

    fun plain(translated: Boolean) = listOfNotNull(
        ayahs.joinToString(" ") { (text, mark) -> "$text $mark".trim() },
        translation.takeIf { translated },
        "$name $reference",
    ).joinToString("\n\n")

    companion object {
        /** A dua, in the app's language; its meaning too where there is one. */
        fun of(context: Context, dua: Dua): ShareWords {
            val urdu = Settings.language.rtl
            // The first of its references: there is no room for more.
            val from = dua.reference(urdu).split(", ", "، ").first()
            return ShareWords(0, 0, 0, dua.title(urdu), appName(context), urdu, listOf(dua.arabic.replace('\n', ' ') to ""), dua.meaning(urdu), if (urdu) "ur" else "en", from)
        }

        private fun appName(context: Context): String {
            val config = Configuration(context.resources.configuration).apply { setLocale(Locale.forLanguageTag(Settings.language.code)) }
            return context.createConfigurationContext(config).getString(R.string.appTitle)
        }

        suspend fun load(context: Context, surah: Int, first: Int, last: Int, edition: String): ShareWords {
            val quran = QuranStore.get(context).surah(surah)
            val indoPak = runCatching { IndoPakText.get(context) }.getOrNull()
            val translation = runCatching { Editions.surah(context, surah, edition) }.getOrNull()
            val ayahs = quran.ayahs.filter { it.numberInSurah in first..last }
            val urdu = Settings.language.rtl
            return ShareWords(
                surah, first, last, if (urdu) SurahNames.urdu[surah] else quran.englishName, appName(context), urdu,
                ayahs.map { ayah ->
                    val words = indoPak?.get(surah * 1000 + ayah.numberInSurah)
                    val number = ayah.numberInSurah.toString().map { '\u0660' + (it - '0') }.joinToString("")
                    (words?.text ?: ayah.withoutBismillah()) to "\u06DD$number${words?.signs.orEmpty()}"
                },
                ayahs.mapNotNull { translation?.get(it.number)?.trim() }.joinToString(" ").ifEmpty { null },
                edition.substringBefore('.').lowercase(),
            )
        }
    }
}

/** Draws the pictures. What is shown on the screen is the very picture that is shared, only smaller. */
internal object ShareCard {
    /** The grounds drawn last, which stay as they are while the words over them change. */
    private val grounds = object : LruCache<String, Bitmap>(56 * 1024 * 1024) {
        override fun sizeOf(key: String, value: Bitmap) = value.byteCount
    }

    /** The picture, [px] wide. */
    suspend fun draw(context: Context, look: ShareLook, words: ShareWords, dark: Boolean, px: Int): Bitmap = withContext(Dispatchers.Default) {
        val (w, h) = look.shape.w to look.shape.h
        val named = look.name != ShareName.None
        val key = "${look.design} ${look.shape} $dark $named $px"
        val ground = grounds[key] ?: look.design.ground(w, h, px, dark, named, context).also { grounds.put(key, it) }
        val picture = ground.copy(Bitmap.Config.ARGB_8888, true)
        write(Canvas(picture).apply { scale(px / w, px / w) }, context, look, words, dark)
        picture
    }

    /**
     * The shape an ayah reads well in: a square, or a taller one for a long ayah, whose words
     * would come out too small.
     */
    suspend fun shapeFor(look: ShareLook, words: ShareWords): ShareShape = withContext(Dispatchers.Default) {
        listOf(ShareShape.Square, ShareShape.Post).firstOrNull { Page(look.copy(shape = it), words, dark = false).scale >= .72f } ?: ShareShape.Story
    }

    private fun write(on: Canvas, context: Context, look: ShareLook, words: ShareWords, dark: Boolean) {
        val (w, h) = look.shape.w to look.shape.h
        val page = Page(look, words, dark)
        val to = page.layout

        when (look.name) {
            ShareName.Calligraphy -> if (words.dua == null) {
                val text = "surah" + words.surah.toString().padStart(3, '0')
                val paint = paint(AppFonts.surahFace, to.nameSize, to.name)
                val ink = Rect().also { paint.getTextBounds(text, 0, text.length, it) }
                val fit = min(1f, to.nameRoom / ink.width())
                val metrics = paint.fontMetrics
                val middle = to.nameTop + to.nameSize / 2
                if (to.gilded) paint.shader = LinearGradient(
                    0f, ink.top.toFloat(), 0f, ink.bottom.toFloat(),
                    intArrayOf(0xFFFBE9B4.toInt(), 0xFFD2A650.toInt(), 0xFFA87A2A.toInt()), floatArrayOf(0f, .6f, 1f), Shader.TileMode.CLAMP,
                )
                on.save()
                on.translate(w / 2, middle)
                on.scale(fit, fit)
                on.translate(-ink.exactCenterX(), -(metrics.ascent + metrics.descent) / 2)
                on.drawText(text, 0f, 0f, paint)
                on.restore()
            }
            ShareName.Plain -> {
                val text = if (words.dua != null) words.name else if (words.urdu) "سورۃ ${words.name}" else "Surah ${words.name}"
                val paint = paint(if (words.urdu) AppFonts.urduFace else AppFonts.sansFace, if (words.urdu) 27f else 21f, to.name, bold = !words.urdu)
                paint.textSize *= min(1f, to.nameRoom / paint.measureText(text))
                line(on, text, paint, w / 2, to.nameTop + to.nameSize / 2, Paint.Align.CENTER)
            }
            ShareName.None -> {}
        }

        var y = page.top + (page.room - page.height) / 2
        fun column(text: StaticLayout) {
            on.save()
            on.translate(to.side, y)
            on.scale(1 / FINE, 1 / FINE)
            text.draw(on)
            on.restore()
            y += text.height / FINE
        }
        column(page.arabic)
        page.translation?.let { y += page.gap; column(it) }

        foot(on, context, look, words, to, w, h - to.footBottom - 8)
    }

    /** The app on the side reading starts from, the ayah's place on the other. */
    private fun foot(on: Canvas, context: Context, look: ShareLook, words: ShareWords, to: ShareLayout, w: Float, middle: Float) {
        val quiet = (to.quiet and 0xFFFFFF) or (0xEB shl 24)
        val small = paint(AppFonts.sansFace, 11.5f, quiet, bold = true)
        val urdu = paint(AppFonts.urduFace, 15f, quiet)
        val left = to.footSide
        val right = w - left
        if (look.app) {
            val side = 20f
            val x = if (words.urdu) right - side else left
            on.drawBitmap(LauncherIcon.rounded(context, 120), null, RectF(x, middle - side / 2, x + side, middle + side / 2), Paint(Paint.FILTER_BITMAP_FLAG))
            if (words.urdu) line(on, words.app, urdu, x - 6, middle, Paint.Align.RIGHT) else line(on, words.app, small, x + side + 6, middle, Paint.Align.LEFT)
        }
        if (look.number) {
            if (words.urdu) {
                line(on, words.reference, small, left, middle, Paint.Align.LEFT)
                if (words.dua == null) line(on, words.name, urdu, left + small.measureText(words.reference) + 6, middle, Paint.Align.LEFT)
            } else {
                line(on, if (words.dua != null) words.reference else "${words.name} ${words.reference}", small, right, middle, Paint.Align.RIGHT)
            }
        }
    }

    /** One line of text around [middle]. */
    private fun line(on: Canvas, text: String, paint: TextPaint, x: Float, middle: Float, align: Paint.Align) {
        paint.textAlign = align
        val metrics = paint.fontMetrics
        on.drawText(text, x, middle - (metrics.ascent + metrics.descent) / 2, paint)
    }

    private fun paint(face: Typeface, size: Float, color: Int, bold: Boolean = false) = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
        typeface = face
        textSize = size
        this.color = color
        isFakeBoldText = bold
        isSubpixelText = true
        isLinearText = true
    }

    /** Text is laid out this much larger and scaled down, so that its lines break alike in every size of the picture. */
    private const val FINE = 4f

    /** The ayah and its translation, as large as the design's room allows. */
    private class Page(look: ShareLook, words: ShareWords, dark: Boolean) {
        val layout = look.design.layout(look.shape.w, look.shape.h, dark, look.name != ShareName.None)
        val top = if (look.name == ShareName.None) layout.bareTop else layout.top
        val room = look.shape.h - layout.bottom - top
        private val width = look.shape.w - 2 * layout.side
        private val tall = look.shape == ShareShape.Story
        private val shown = words.translation?.takeIf { look.translation }
        private val language = words.language
        private val urdu = language == "ur"
        private val arabicSize = (if (tall) 39f else 34f) * (if (shown == null) 1.2f else 1f) * look.arabicSize / 100
        private val translationSize = (if (urdu) (if (tall) 22f else 20f) else if (tall) 17f else 14.5f) * look.translationSize / 100
        private val arabicText = SpannableStringBuilder().apply {
            words.ayahs.forEachIndexed { i, (text, mark) ->
                if (i > 0) append(' ')
                append(text)
                // Several ayahs keep their marks: without them one would run into the next.
                if (mark.isNotEmpty() && (look.number || words.ayahs.size > 1)) {
                    // The mark stays with the ayah's last word.
                    append('\u00A0')
                    append(mark, RelativeSizeSpan(1.12f), Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
                }
            }
        }
        val gap = if (urdu) 2f else 5f

        /** How far the text had to shrink, 1 for not at all. */
        val scale: Float
        val arabic: StaticLayout
        val translation: StaticLayout?
        val height: Float

        init {
            fun set(z: Float, even: Boolean): Pair<StaticLayout, StaticLayout?> =
                column(arabicText, AppFonts.khattFace, arabicSize * z, 1.86f, layout.ink, true, even) to
                    shown?.let { column(it, if (urdu) AppFonts.urduFace else AppFonts.sansFace, translationSize * z, if (urdu) 1.72f else 1.48f, layout.quiet, language in rtlLanguages, even) }
            fun Pair<StaticLayout, StaticLayout?>.tall() = (first.height + (second?.height ?: 0)) / FINE + if (second != null) gap else 0f
            // No word may be cut in two.
            val longest = paint(AppFonts.khattFace, arabicSize, 0).let { p -> words.ayahs.maxOf { (text, _) -> text.split(' ').maxOf(p::measureText) } }
            val limit = min(1f, width / longest)
            var z = limit
            if (set(z, false).tall() > room) {
                var small = .1f
                var large = z
                repeat(7) {
                    val middle = (small + large) / 2
                    if (set(middle, false).tall() > room) large = middle else small = middle
                }
                z = small
            }
            scale = z
            val (a, t) = set(z, true)
            arabic = a
            translation = t
            height = (a to t).tall()
        }

        /** [text] in centred lines; when [even], as long as each other, with no word left alone on the last. */
        private fun column(text: CharSequence, face: Typeface, size: Float, line: Float, color: Int, rtl: Boolean, even: Boolean): StaticLayout {
            val paint = paint(face, size * FINE, color)
            val metrics = paint.fontMetrics
            val spaced = SpannableStringBuilder(text).apply {
                setSpan(Rows((size * line * FINE).roundToInt(), metrics.ascent, metrics.descent), 0, length, Spanned.SPAN_INCLUSIVE_INCLUSIVE)
            }
            val full = (width * FINE).toInt()
            fun set(room: Int, indent: Int = 0): StaticLayout =
                StaticLayout.Builder.obtain(spaced, 0, spaced.length, paint, full)
                    .setAlignment(Layout.Alignment.ALIGN_CENTER)
                    .setTextDirection(if (rtl) TextDirectionHeuristics.RTL else TextDirectionHeuristics.LTR)
                    .setIncludePad(false)
                    .setBreakStrategy(Layout.BREAK_STRATEGY_SIMPLE)
                    .setHyphenationFrequency(Layout.HYPHENATION_FREQUENCY_NONE)
                    .apply { if (indent > 0) setIndents(intArrayOf(indent), intArrayOf(full - room - indent)) }
                    .build()
            val plain = set(full)
            if (!even || plain.lineCount == 1) return plain
            var narrow = full / 4
            var wide = full
            while (wide - narrow > 8) {
                val middle = (narrow + wide) / 2
                if (set(middle, (full - middle) / 2).lineCount > plain.lineCount) narrow = middle else wide = middle
            }
            return if (wide == full) plain else set(wide, (full - wide) / 2)
        }
    }

    /** Lines of one height, whatever is in them. */
    private class Rows(private val height: Int, private val ascent: Float, private val descent: Float) : LineHeightSpan {
        override fun chooseHeight(text: CharSequence, start: Int, end: Int, spanstartv: Int, lineHeight: Int, fm: Paint.FontMetricsInt) {
            fm.ascent = ceil(ascent - (height - (descent - ascent)) / 2).toInt()
            fm.descent = fm.ascent + height
            fm.top = fm.ascent
            fm.bottom = fm.descent
        }
    }
}
