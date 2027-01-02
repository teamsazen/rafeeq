package com.satechdev.rafeeqapp.widgets

import android.content.Context
import android.content.res.Configuration
import android.content.res.Resources
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.PorterDuff
import android.graphics.PorterDuffColorFilter
import android.graphics.PorterDuffXfermode
import android.graphics.Rect
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import android.text.Layout
import android.text.Spannable
import android.text.SpannableString
import android.text.StaticLayout
import android.text.TextDirectionHeuristics
import android.text.TextPaint
import android.text.TextUtils
import android.text.style.MetricAffectingSpan
import androidx.core.content.res.ResourcesCompat
import com.satechdev.rafeeqapp.R
import com.satechdev.rafeeqapp.data.AppLanguage
import com.satechdev.rafeeqapp.data.Settings
import com.satechdev.rafeeqapp.data.prayer.DayTime
import com.satechdev.rafeeqapp.data.prayer.TimeFormat
import com.satechdev.rafeeqapp.ui.Glyph
import com.satechdev.rafeeqapp.ui.hijriShort
import java.time.Duration
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter
import java.time.format.TextStyle
import java.util.Locale
import kotlin.math.ceil
import kotlin.math.max
import kotlin.math.min

/** An ayah for the widget: its Arabic with the end mark, its meaning, and where it is. */
class WidgetAyah(val arabic: String, val meaning: String, val reference: String)

/** Where the running time goes on the picture, in its pixels: [x] is the line's start, middle or end, as [align] has it. */
class RunningTime(val x: Float, val baseline: Float, val size: Float, val align: Paint.Align)

/**
 * The widgets' pictures, of the app's own things: the prayer tracker's marble slabs on its wall,
 * the fasting tracker's lantern and the duas' paper on their dark wood. One unit ([u]) is one of
 * the design's points, in which a small widget is 170 across and a wide one 364.
 *
 * The time left is not painted ([time] says where it goes): the home screen runs it by itself.
 * In the app's own samples ([sample]) it is, as it stands.
 */
class WidgetPaint(private val context: Context, private val width: Int, private val height: Int, private val night: Boolean, private val corner: Float, private val sample: Boolean = false) {
    private val language = Settings.language
    private val urdu = language == AppLanguage.Urdu
    private val res: Resources = context.createConfigurationContext(Configuration(context.resources.configuration).apply { setLocale(Locale.forLanguageTag(language.code)) }).resources
    private val w = width.toFloat()
    private val h = height.toFloat()
    private var u = 1f
    private val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
    private val canvas = Canvas(bitmap).apply {
        clipPath(Path().apply { addRoundRect(0f, 0f, w, h, corner, corner, Path.Direction.CW) })
    }

    var time: RunningTime? = null; private set

    // ---------- The four ----------

    fun next(day: WidgetDay): Bitmap {
        u = min(w / 170, h / 170)
        wall()
        words(hijriShort(day.hijri, language), if (urdu) 17f else 14f, if (night) PALE else INK, edge(16f), (if (urdu) 30f else 28f) * u, start, w - 32 * u)
        val slab = RectF(13 * u, h - max(113 * u, h * .6f), w - 13 * u, h - 15 * u)
        slab(slab, 3, green = true)
        val x = if (urdu) slab.right - 14 * u else slab.left + 14 * u
        val room = slab.width() - 24 * u
        val middle = slab.centerY()
        words(name(day.next.time, day.next.at), if (urdu) 21f else 16f, CREAM, x, middle - (if (urdu) 23 else 21) * u, start, room, bold = true)
        running(day, 30f, x, middle + 12 * u, start, room)
        clock(day.next.at, 15f, CREAM, x, middle + 34 * u, start)
        return bitmap
    }

    fun today(day: WidgetDay): Bitmap {
        u = min(w / 364, h / 170)
        wall()
        val gap = 9 * u
        val side = 14 * u
        val across = (w - 2 * side - 4 * gap) / 5
        day.prayers.forEachIndexed { i, slot ->
            val on = slot === day.next
            val place = if (urdu) 4 - i else i
            val x = side + place * (across + gap)
            val up = if (on) 4 * u else 0f
            val slab = RectF(x, 16 * u - up, x + across, h - 18 * u - up)
            slab(slab, i, green = on)
            val ink = if (on) CREAM else GREEN_INK
            val c = slab.centerX()
            val y = slab.centerY()
            val lift = if (on) 9 * u else 0f
            icon(slot.time, 18f, ink, c, y - 25 * u - lift)
            words(name(slot.time, slot.at), if (urdu) 17f else 13f, ink, c, y + 5 * u - lift, Paint.Align.CENTER, across - 4 * u, bold = true)
            clock(slot.at, 14f, ink, c, y + (if (urdu) 29 else 25) * u - lift, Paint.Align.CENTER, short = true)
            if (on) running(day, 12.5f, c, y + 38 * u, Paint.Align.CENTER, across - 6 * u)
        }
        return bitmap
    }

    fun ramadan(day: WidgetDay): Bitmap {
        val wide = w > h * 1.5f
        u = if (wide) min(w / 364, h / 170) else min(w / 170, h / 170)
        wood()
        val its = day.ramadan
        if (!wide) {
            val tall = 132 * u
            lantern(if (urdu) 8 * u else w - 8 * u - tall * lantern.width / lantern.height, -10 * u, tall)
            val x = edge(16f)
            when (its) {
                is WidgetDay.Ramadan.Coming -> days(its.days, x, h - 18 * u)
                is WidgetDay.Ramadan.Day -> {
                    val at = if (its.suhoorNext) its.suhoor else its.iftar
                    words(res.getString(if (its.suhoorNext) R.string.homeSuhurEnd else R.string.iftar), if (urdu) 18f else 14f, CREAM, x, h - 50 * u, start, w - 32 * u, bold = true)
                    clock(at, 32f, CREAM, x, h - 20 * u, start)
                }
            }
            return bitmap
        }
        val string = Path().apply { moveTo(-4 * u, 4 * u); quadTo(w / 2, 22 * u, w + 4 * u, 4 * u) }
        val tall = h - 34 * u
        val across = tall * lantern.width / lantern.height
        canvas.drawPath(string, paint().apply { style = Paint.Style.STROKE; strokeWidth = 2 * u; color = STRING })
        lantern((w - across) / 2, 7 * u, tall)
        val foot = h - 20 * u
        when (its) {
            is WidgetDay.Ramadan.Coming -> {
                days(its.days, edge(18f), foot)
                val locale = Locale.forLanguageTag(language.code)
                val far = far(18f)
                words(its.first.dayOfWeek.getDisplayName(TextStyle.FULL, locale), if (urdu) 17f else 14f, CREAM, far, foot - (if (urdu) 27 else 20) * u, end, w / 2 - across / 2 - 24 * u, bold = true)
                words(date(its.first, locale), if (urdu) 17f else 14f, CREAM, far, foot, end, w / 2 - across / 2 - 24 * u)
            }
            is WidgetDay.Ramadan.Day -> {
                words(res.getString(R.string.fastDay, its.number.toString()), if (urdu) 20f else 16f, CREAM, edge(18f), (if (urdu) 44f else 42f) * u, start, w / 2 - across / 2 - 24 * u, bold = true)
                val room = w / 2 - across / 2 - 22 * u
                words(res.getString(R.string.homeSuhurEnd), if (urdu) 17f else 14f, CREAM, edge(18f), foot - 32 * u, start, room, bold = true)
                clock(its.suhoor, 28f, CREAM, edge(18f), foot, start)
                words(res.getString(R.string.iftar), if (urdu) 17f else 14f, CREAM, far(18f), foot - 32 * u, end, room, bold = true)
                clock(its.iftar, 28f, CREAM, far(18f), foot, end)
            }
        }
        return bitmap
    }

    fun ayah(ayah: WidgetAyah): Bitmap {
        u = min(w / 364, h / 340)
        wood()
        // The paper's own middle is a little left of its picture's, whose right side holds the shadow.
        val across = min(w * .967f, h * 1.12f)
        val left = w / 2 - across * .501f
        val top = across * .188f
        val foot = across * .1966f
        val dim = if (night) filter(0xFFDCDCDC.toInt()) else null
        fun part(name: String, y: Float, tall: Float) = picture("duas/$name.webp", (across * 1.05f).toInt())?.let {
            canvas.drawBitmap(it, null, RectF(left, y, left + across, y + tall), paint().apply { colorFilter = dim })
        }
        canvas.saveLayer(null, null)
        part("paper_sheet", 30 * u, h - 62 * u)
        part("paper_top", 8 * u, top)
        part("paper_foot", h - 2 * u - foot, foot)
        // Its shadow ends in the wood, not at the picture's side.
        canvas.drawRect(left + across * .955f, 0f, left + across, h, paint().apply {
            xfermode = PorterDuffXfermode(PorterDuff.Mode.DST_IN)
            shader = LinearGradient(left + across * .955f, 0f, left + across, 0f, 0xFF000000.toInt(), 0, Shader.TileMode.CLAMP)
        })
        canvas.restore()

        val room = across * .69f
        val from = 8 * u + top + 2 * u
        val space = h - 2 * u - foot - from - 2 * u
        val arabic = Typeface.createFromAsset(context.assets, "fonts/DigitalKhattIndoPak.otf")
        val rtl = ayah.meaning.any { it in '\u0590'..'\u08FF' }
        val nastaleeq = rtl && ayah.meaning.any { it in "ےںٹڈڑہ" }
        // Everything a step smaller until it is all on the paper.
        var step = 0
        while (true) {
            val k = 1f - step * .045f
            val gap = 7 * u * k
            val first = block(ayah.arabic, arabic, 33 * k, PAPER_INK, room, if (step > 4) 1.5f else 1.62f, rtl = true)
            val second = block(ayah.meaning, if (nastaleeq) urduFace else if (rtl) Typeface.DEFAULT else sans, (if (nastaleeq) 23 else 17) * k, 0xFF3C3A30.toInt(), room, if (nastaleeq) 1.5f else 1.32f, rtl)
            val third = 20 * u
            val all = first.height + gap + second.height + third
            if (all <= space || step == 13) {
                var y = from + (space - all) / 2
                listOf(first to gap, second to 0f).forEach { (text, after) ->
                    canvas.save()
                    canvas.translate(w / 2 - room / 2, y)
                    text.draw(canvas)
                    canvas.restore()
                    y += text.height + after
                }
                words(ayah.reference, if (urdu) 15f else 12.5f, 0xFF7B7058.toInt(), w / 2, y + 14 * u, Paint.Align.CENTER, room)
                return bitmap
            }
            step++
        }
    }

    /** Nothing to show until the app has a location. */
    fun waiting(): Bitmap {
        u = min(min(w / 170, h / 130), 1.4f * context.resources.displayMetrics.density)
        wood()
        val text = block(res.getString(R.string.widgetOpenApp), if (urdu) urduFace else sans, if (urdu) 18f else 14f, CREAM, w - 32 * u, if (urdu) 1.5f else 1.35f, urdu)
        canvas.translate(16 * u, (h - text.height) / 2)
        text.draw(canvas)
        return bitmap
    }

    // ---------- Things ----------

    private fun wall() = cover("slabs/wall.jpg", if (night) 0xFF6D7A76.toInt() else null)
    private fun wood() = cover("duas/wood.webp", if (night) 0xFF99AAAA.toInt() else null)

    private fun cover(name: String, tint: Int?) {
        val picture = picture(name, width) ?: return canvas.drawColor(WOOD)
        draw(picture, RectF(0f, 0f, w, h), paint().apply { colorFilter = tint?.let(::filter) })
    }

    /** [picture] filling [to], its middle kept. */
    private fun draw(picture: Bitmap, to: RectF, paint: Paint) {
        val scale = max(to.width() / picture.width, to.height() / picture.height)
        val cw = to.width() / scale
        val ch = to.height() / scale
        val x = (picture.width - cw) / 2
        val y = (picture.height - ch) / 2
        canvas.drawBitmap(picture, Rect(x.toInt(), y.toInt(), ceil(x + cw).toInt(), ceil(y + ch).toInt()), to, paint)
    }

    private fun slab(at: RectF, stone: Int, green: Boolean) {
        val r = 7 * u
        canvas.drawRoundRect(at, r, r, paint().apply { color = if (green) 0xFF0C4F46.toInt() else 0xFFE9E8E2.toInt(); setShadowLayer(6 * u, 3 * u, 5 * u, 0x70000000) })
        canvas.save()
        canvas.clipPath(Path().apply { addRoundRect(at, r, r, Path.Direction.CW) })
        picture("slabs/${if (green) "green" else "white"}$stone.jpg", 1200)?.let { draw(it, at, paint().apply { if (night && !green) colorFilter = filter(0xFFD1D1D1.toInt()) }) }
        canvas.restore()
        // Its edges: light from above on two of them, shade on the others.
        val edge = RectF(at).apply { inset(.6f * u, .6f * u) }
        canvas.drawRoundRect(edge, r, r, paint().apply {
            style = Paint.Style.STROKE
            strokeWidth = 1.2f * u
            shader = LinearGradient(at.left, at.top, at.left + at.height() * .5f, at.bottom, intArrayOf(if (green) 0x59FFFFFF else 0xB3FFFFFF.toInt(), 0x00FFFFFF, if (green) 0x66000000 else 0x38000000), floatArrayOf(0f, .5f, 1f), Shader.TileMode.CLAMP)
        })
    }

    private val lantern by lazy { picture("widgets/lantern.webp", 400)!! }
    private fun lantern(x: Float, y: Float, tall: Float) =
        canvas.drawBitmap(lantern, null, RectF(x, y, x + tall * lantern.width / lantern.height, y + tall), paint())

    // ---------- Words ----------

    private val sans: Typeface = ResourcesCompat.getFont(context, R.font.google_sans) ?: Typeface.DEFAULT
    private val urduFace: Typeface by lazy { Typeface.createFromAsset(context.assets, "fonts/JameelNooriNastaleeq.ttf") }

    private val start get() = if (urdu) Paint.Align.RIGHT else Paint.Align.LEFT
    private val end get() = if (urdu) Paint.Align.LEFT else Paint.Align.RIGHT
    /** [inset] units in from the side the language starts at, and from the other. */
    private fun edge(inset: Float) = if (urdu) w - inset * u else inset * u
    private fun far(inset: Float) = if (urdu) inset * u else w - inset * u

    /** The app's own digits in Urdu text too. */
    private class Digits(private val face: Typeface) : MetricAffectingSpan() {
        override fun updateMeasureState(paint: TextPaint) = set(paint)
        override fun updateDrawState(paint: TextPaint) = set(paint)
        private fun set(paint: TextPaint) { paint.typeface = face; paint.textSize *= .84f }
    }

    /** One line, its baseline at [y] and its start, middle or end at [x]; smaller if it would be wider than [room]. */
    private fun words(text: String, size: Float, color: Int, x: Float, y: Float, align: Paint.Align, room: Float, bold: Boolean = false) {
        val shown = SpannableString(text)
        if (urdu) Regex("[0-9][0-9:]*").findAll(text).forEach { shown.setSpan(Digits(sans), it.range.first, it.range.last + 1, Spannable.SPAN_EXCLUSIVE_EXCLUSIVE) }
        val paint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply { typeface = if (urdu) urduFace else sans; textSize = size * u; this.color = color; isFakeBoldText = bold && !urdu }
        val wide = Layout.getDesiredWidth(shown, paint)
        if (wide > room) paint.textSize *= room / wide
        val across = ceil(min(wide, room)).toInt() + 2
        val line = StaticLayout.Builder.obtain(shown, 0, shown.length, paint, across).setMaxLines(1)
            .setTextDirection(if (urdu) TextDirectionHeuristics.RTL else TextDirectionHeuristics.LTR).build()
        canvas.save()
        canvas.translate(when (align) { Paint.Align.LEFT -> x; Paint.Align.CENTER -> x - across / 2f; else -> x - across }, y - line.getLineBaseline(0))
        line.draw(canvas)
        canvas.restore()
    }

    private fun block(text: String, face: Typeface, size: Float, color: Int, room: Float, line: Float, rtl: Boolean): StaticLayout {
        val paint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply { typeface = face; textSize = size * u; this.color = color }
        val own = paint.fontMetrics.run { descent - ascent }
        return StaticLayout.Builder.obtain(text, 0, text.length, paint, room.toInt())
            .setAlignment(Layout.Alignment.ALIGN_CENTER)
            .setTextDirection(if (rtl) TextDirectionHeuristics.RTL else TextDirectionHeuristics.LTR)
            .setBreakStrategy(Layout.BREAK_STRATEGY_BALANCED)
            .setLineSpacing(size * u * line - own, 1f)
            .setIncludePad(false)
            .setEllipsize(TextUtils.TruncateAt.END)
            .build()
    }

    /** A time of the clock, in the app's format; AM and PM smaller, and left out when [short]. */
    private fun clock(at: LocalDateTime, size: Float, color: Int, x: Float, y: Float, align: Paint.Align, short: Boolean = false) {
        val twelve = Settings.timeFormat == TimeFormat.TwelveHour
        val digits = (if (twelve) hours12 else hours24).format(at)
        val half = if (twelve && !short) half.format(at) else ""
        val big = TextPaint(Paint.ANTI_ALIAS_FLAG).apply { typeface = sans; textSize = size * u; this.color = color; isFakeBoldText = true }
        val small = TextPaint(big).apply { textSize = max(size * .46f, 9f) * u; alpha = 200 }
        val gap = if (half.isEmpty()) 0f else 3 * u
        val first = big.measureText(digits)
        val all = first + gap + small.measureText(half)
        val from = when (align) { Paint.Align.LEFT -> x; Paint.Align.CENTER -> x - all / 2; else -> x - all }
        canvas.drawText(digits, from, y, big)
        canvas.drawText(half, from + first + gap, y, small)
    }

    /** The place of the time left, in the system's font, which is all a home screen runs it in. */
    private fun running(day: WidgetDay, size: Float, x: Float, y: Float, align: Paint.Align, room: Float) {
        val left = Duration.between(day.now, day.next.at).seconds
        val text = if (left >= 3600) "%d:%02d:%02d".format(Locale.ENGLISH, left / 3600, left / 60 % 60, left % 60) else "%02d:%02d".format(Locale.ENGLISH, left / 60, left % 60)
        val paint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply { typeface = Typeface.DEFAULT_BOLD; textSize = size * u; color = CREAM; textAlign = align }
        val widest = paint.measureText(if (left >= 36000) "00:00:00" else "0:00:00")
        if (widest > room) paint.textSize *= room / widest
        time = RunningTime(x, y, paint.textSize, align)
        if (sample) canvas.drawText(text, x, y, paint)
    }

    /** "37 / days to Ramadan", which Urdu says the other way round. */
    private fun days(days: Int, x: Float, foot: Float) {
        val number = TextPaint(Paint.ANTI_ALIAS_FLAG).apply { typeface = sans; textSize = 52 * u; color = CREAM; isFakeBoldText = true; textAlign = start }
        if (urdu) {
            canvas.drawText(days.toString(), x, foot, number)
            words(res.getString(R.string.widgetDays), 22f, CREAM, x - number.measureText(days.toString()) - 7 * u, foot, start, 50 * u)
            words(res.getString(R.string.widgetRamadanIn), 17f, CREAM, x, foot - 50 * u, start, 90 * u)
        } else {
            canvas.drawText(days.toString(), x - 2 * u, foot - 21 * u, number)
            words(res.getQuantityString(R.plurals.widgetDaysToRamadan, days), 14f, CREAM, x, foot, start, 130 * u, bold = true)
        }
    }

    private fun name(time: DayTime, at: LocalDateTime) = res.getString(time.label(at.dayOfWeek == java.time.DayOfWeek.FRIDAY))

    private fun date(day: LocalDate, locale: Locale) = "${day.dayOfMonth} ${day.month.getDisplayName(TextStyle.FULL, locale)}"

    private fun icon(time: DayTime, size: Float, color: Int, x: Float, y: Float) {
        val glyph: Glyph = time.icon
        val text = String(Character.toChars(glyph.codePoint))
        val paint = paint().apply { typeface = ResourcesCompat.getFont(context, glyph.fontResource); textSize = size * u; this.color = color }
        val ink = Rect().also { paint.getTextBounds(text, 0, text.length, it) }
        canvas.drawText(text, x - ink.exactCenterX(), y - ink.exactCenterY(), paint)
    }

    private fun paint() = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG or Paint.DITHER_FLAG)
    private fun filter(color: Int) = PorterDuffColorFilter(color, PorterDuff.Mode.MULTIPLY)

    /** One of the app's pictures, read no larger than it is needed. */
    private fun picture(name: String, across: Int): Bitmap? = runCatching {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        context.assets.open(name).use { BitmapFactory.decodeStream(it, null, bounds) }
        var sample = 1
        while (bounds.outWidth / (sample * 2) >= across) sample *= 2
        context.assets.open(name).use { BitmapFactory.decodeStream(it, null, BitmapFactory.Options().apply { inSampleSize = sample }) }
    }.getOrNull()

    private companion object {
        val CREAM = 0xFFF6F2E6.toInt()
        val INK = 0xFF22443F.toInt()
        val PALE = 0xFFEEF1EA.toInt()
        val GREEN_INK = 0xFF1D4A45.toInt()
        val PAPER_INK = 0xFF16443F.toInt()
        val STRING = 0xFF8D7350.toInt()
        val WOOD = 0xFF1B332D.toInt()
        val hours12: DateTimeFormatter = DateTimeFormatter.ofPattern("h:mm", Locale.ENGLISH)
        val hours24: DateTimeFormatter = DateTimeFormatter.ofPattern("HH:mm", Locale.ENGLISH)
        val half: DateTimeFormatter = DateTimeFormatter.ofPattern("a", Locale.ENGLISH)
    }
}
