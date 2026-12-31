package com.satechdev.rafeeqapp.screens

import android.content.Context
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.asComposePath
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.DrawStyle
import androidx.compose.ui.graphics.drawscope.Fill
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDirection
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.satechdev.rafeeqapp.data.LauncherIcon
import com.satechdev.rafeeqapp.R
import com.satechdev.rafeeqapp.data.Settings
import com.satechdev.rafeeqapp.tr
import com.satechdev.rafeeqapp.ui.AppFonts
import com.satechdev.rafeeqapp.ui.Txt
import com.satechdev.rafeeqapp.ui.localNumber
import com.satechdev.rafeeqapp.ui.palette
import com.satechdev.rafeeqapp.ui.style
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sin

// How the names of Allah are drawn, on Home, in the list and on their own pages; the same on iOS.

/** The names' one colouring: green ink on cream by day, gold ink by night. */
internal class NameTone(
    /** The name itself. */
    val ink: Color,
    /** The page it is written on, and what is written under it. */
    val paper: Color,
    val text: Color,
    /** "Asma'ul Husna - 14", and a kept name's heart. */
    val label: Color,
    /** The band the braid runs along, and the stars behind the numbers. */
    val band: Color,
    val tint: Color,
) {
    companion object {
        val Gold = Color(0xFFD2A650)
        val StarInk = Color(0xFFFFF3D6)
        val Light = NameTone(Color(0xFF0A4A45), Color(0xFFFFFBF1), Color(0xFF2A2117), Color(0xFF94651A), Color(0xFF0F5E59), Gold.copy(alpha = .07f))
        val Dark = NameTone(Color(0xFFEBD9A8), Color(0xFF191D1C), Color(0xFFF6EEDC), Gold, Color(0xFF0A3330), Gold.copy(alpha = .05f))
    }
}

internal val nameTone: NameTone @Composable @ReadOnlyComposable get() = if (palette.dark) NameTone.Dark else NameTone.Light

/** Text on a name's card: [size], or [urdu] in Urdu. */
@Composable
@ReadOnlyComposable
internal fun nameText(size: Int, urdu: Int, color: Color, weight: FontWeight = FontWeight.Normal, align: TextAlign = TextAlign.Unspecified): TextStyle {
    val rtl = Settings.language.rtl
    return style((if (rtl) urdu else size).sp, color, weight, lineHeight = if (rtl) 1.55f else 1.3f, align = align)
}

/** A name in Latin letters, whatever the app's language. */
@Composable
@ReadOnlyComposable
internal fun latinText(size: Int, color: Color, align: TextAlign = TextAlign.Unspecified) =
    style(size.sp, color, FontWeight.Bold, family = AppFonts.sans, lineHeight = 1.24f, align = align).copy(textDirection = TextDirection.Ltr)

@Composable
@ReadOnlyComposable
internal fun numberTitle(item: AsmaName) = "${tr(R.string.asmaulhusna)} - ${localNumber(item.number)}"

// ---------- The name ----------

/** A name's outline in the Quran's font, and the box its ink fills. */
internal class NameShape(private val path: android.graphics.Path, private val ink: RectF) {
    /** The name at [largest] pixels, or smaller to fit [width] by [height], its ink in the middle of them. */
    fun fit(width: Float, height: Float, largest: Float): Path {
        val s = min(largest / SIZE, min(width / ink.width(), height / ink.height()))
        val at = Matrix().apply {
            setTranslate(-ink.centerX(), -ink.centerY())
            postScale(s, s)
            postTranslate(width / 2, height / 2)
        }
        return android.graphics.Path().also { path.transform(at, it) }.asComposePath()
    }

    companion object {
        private const val SIZE = 200f
        private val shapes = HashMap<String, NameShape>()
        private var paint: Paint? = null

        /** Read once each; the font's own space is so narrow that words touch, so a little is added to it. */
        @Synchronized
        fun of(context: Context, text: String): NameShape = shapes.getOrPut(text) {
            val pen = paint ?: Paint(Paint.ANTI_ALIAS_FLAG).apply {
                typeface = Typeface.createFromAsset(context.assets, "fonts/PDMSSaleemQuran.ttf")
                textSize = SIZE
            }.also { paint = it }
            val whole = android.graphics.Path()
            val ink = RectF()
            val word = android.graphics.Path()
            val box = android.graphics.Rect()
            var x = 0f
            // From the last word, on the left, to the first.
            for (w in text.split(' ').asReversed()) {
                pen.getTextPath(w, 0, w.length, 0f, 0f, word)
                pen.getTextBounds(w, 0, w.length, box)
                whole.addPath(word, x, 0f)
                ink.union(RectF(box).apply { offset(x, 0f) })
                x += pen.measureText(w) + pen.measureText(" ") + SIZE * .2f
            }
            NameShape(whole, ink)
        }
    }
}

/** A name of Allah, as large as fits, but no larger than [largest]. */
@Composable
internal fun NameInk(name: String, largest: Dp, color: Color, modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val shape = remember(name) { NameShape.of(context, name) }
    Spacer(
        modifier.drawWithCache {
            val path = shape.fit(size.width, size.height, largest.toPx())
            onDrawBehind { drawPath(path, color) }
        },
    )
}

// ---------- The page ----------

/**
 * A name's page, as the opening pages of an old Quran: cream paper inside a braid of green and
 * gold. The same card is on the name's screen and in the picture that is shared, so it carries
 * the app's logo and name.
 */
@Composable
internal fun NamePage(item: AsmaName, modifier: Modifier = Modifier, corner: Dp = 32.dp, name: Modifier = Modifier) {
    val tone = nameTone
    val urdu = Settings.language.rtl
    // Very large text would leave the name itself no room.
    val screen = LocalDensity.current
    CompositionLocalProvider(LocalDensity provides Density(screen.density, screen.fontScale.coerceAtMost(1.15f))) {
        Column(
            modifier
                .clip(RoundedCornerShape(corner))
                .background(tone.paper)
                .drawWithCache {
                    val braid = Braid(size, density)
                    onDrawBehind { braid.draw(this, tone) }
                }
                .padding(start = 46.dp, top = if (urdu) 46.dp else 52.dp, end = 46.dp, bottom = if (urdu) 42.dp else 46.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Txt(numberTitle(item), nameText(14, 18, tone.label, FontWeight.SemiBold), maxLines = 1)
            Box(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                NameInk(item.name, 150.dp, tone.ink, name.fillMaxWidth().fillMaxHeight(.56f))
            }
            Txt(item.transliteration, latinText(28, tone.text, TextAlign.Center), maxLines = 2)
            Txt(item.meaning(urdu), nameText(18, 23, tone.text.copy(alpha = .74f), align = TextAlign.Center), Modifier.padding(top = 2.dp))
            if (!urdu) Txt(item.about, nameText(14, 14, tone.text.copy(alpha = .6f), align = TextAlign.Center), Modifier.padding(top = 10.dp))
            // The app, in the corner its language reads from.
            Row(
                Modifier.fillMaxWidth().padding(top = if (urdu) 12.dp else 20.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Image(painterResource(LauncherIcon.current.picture), null, Modifier.size(36.dp).clip(RoundedCornerShape(9.dp)))
                // The two lines together stand no taller than the icon.
                Column(if (urdu) Modifier.offset(y = 2.dp) else Modifier) {
                    Txt(tr(R.string.appTitle), nameText(15, 15, tone.text, FontWeight.Bold).copy(lineHeight = 18.sp), maxLines = 1)
                    Txt(tr(R.string.cardAppLine), nameText(12, 12, tone.text.copy(alpha = .6f)).copy(lineHeight = 15.sp), maxLines = 1)
                }
            }
        }
    }
}

/**
 * The braid round a page of [size], [edge] in from its sides: two crossing waves of gold along a
 * band that rounds the corners, a dot in each loop and a star in each corner's.
 */
internal class Braid(size: Size, private val dp: Float, edge: Float = 24f, band: Float = 15f) {
    private val band = band * dp
    private val frame = Rect(edge * dp, edge * dp, size.width - edge * dp, size.height - edge * dp)
    private val round = min(this.band * 1.7f, frame.minDimension / 2)
    private val waves = Path()
    private val dots = ArrayList<Offset>()
    private val stars = Path()

    init {
        fun side(from: Offset, length: Float, down: Boolean) {
            val loops = max(1, (length / (26 * dp)).roundToInt())
            val step = length / loops
            fun at(along: Float, off: Float) = if (down) Offset(from.x + off, from.y + along) else Offset(from.x + along, from.y + off)
            for (phase in 0..1) {
                at(0f, 0f).let { waves.moveTo(it.x, it.y) }
                for (i in 0 until loops) {
                    val swing = this.band * .36f * 1.3f * if ((i + phase) % 2 == 1) 1 else -1
                    val a = at(step * (i + .32f), swing)
                    val b = at(step * (i + .68f), swing)
                    val end = at(step * (i + 1), 0f)
                    waves.cubicTo(a.x, a.y, b.x, b.y, end.x, end.y)
                }
            }
            for (i in 0 until loops) dots += at(step * (i + .5f), 0f)
        }
        // A corner is one loop, bent about [c] from the angle [from].
        fun corner(c: Offset, from: Float) {
            fun at(t: Float, off: Float): Offset {
                val a = (from + 90 * t) * PI.toFloat() / 180
                return Offset(c.x + (round + off) * cos(a), c.y + (round + off) * sin(a))
            }
            for (way in listOf(1, -1)) for (i in 0..14) {
                val p = at(i / 14f, way * this.band * .36f * sin(PI.toFloat() * i / 14))
                if (i == 0) waves.moveTo(p.x, p.y) else waves.lineTo(p.x, p.y)
            }
            val star = at(.5f, 0f)
            for (i in 0 until 8) {
                val r = this.band * if (i % 2 == 0) .3f else .1f
                val a = i * PI.toFloat() / 4
                val p = star + Offset(r * sin(a), -r * cos(a))
                if (i == 0) stars.moveTo(p.x, p.y) else stars.lineTo(p.x, p.y)
            }
            stars.close()
        }
        val wide = frame.width - 2 * round
        val tall = frame.height - 2 * round
        side(Offset(frame.left + round, frame.top), wide, down = false)
        side(Offset(frame.left + round, frame.bottom), wide, down = false)
        side(Offset(frame.left, frame.top + round), tall, down = true)
        side(Offset(frame.right, frame.top + round), tall, down = true)
        corner(Offset(frame.left + round, frame.top + round), 180f)
        corner(Offset(frame.right - round, frame.top + round), 270f)
        corner(Offset(frame.right - round, frame.bottom - round), 0f)
        corner(Offset(frame.left + round, frame.bottom - round), 90f)
    }

    /** With its own [paper] inside, unless it is drawn on one. */
    fun draw(on: DrawScope, tone: NameTone, paper: Color = Color.Transparent) = with(on) {
        val gold = NameTone.Gold
        fun box(out: Float, color: Color, style: DrawStyle) =
            drawRoundRect(color, Offset(frame.left - out, frame.top - out), Size(frame.width + 2 * out, frame.height + 2 * out), CornerRadius(round + out), style)
        box(0f, tone.tint.compositeOver(paper), Fill)
        box(0f, tone.band, Stroke(band))
        drawPath(waves, gold, style = Stroke(1.2f * dp))
        for (dot in dots) drawCircle(gold, 1.5f * dp, dot)
        drawPath(stars, gold)
        box(band / 2, gold, Stroke(1.2f * dp))
        box(-band / 2, gold, Stroke(1.2f * dp))
        box(-band / 2 - 4 * dp, gold, Stroke(.6f * dp))
    }

    companion object {
        /** The edge of a braid that is a card's own: nothing of the card shows outside it. */
        fun flush(band: Float) = band / 2 + .6f
    }
}

/** A name's, surah's or juz's number on the eight-pointed star that marks the ayahs in a mushaf. */
@Composable
internal fun StarNumber(number: Int, modifier: Modifier = Modifier) {
    val band = nameTone.band
    Box(modifier.size(40.dp), contentAlignment = Alignment.Center) {
        Canvas(Modifier.fillMaxSize()) {
            val side = 26.dp.toPx()
            val at = center - Offset(side / 2, side / 2)
            val round = CornerRadius(2.dp.toPx())
            for (turn in listOf(0f, 45f)) rotate(turn) {
                drawRoundRect(band, at, Size(side, side), round)
                drawRoundRect(NameTone.Gold, at, Size(side, side), round, style = Stroke(1.dp.toPx()))
            }
            drawCircle(band, 13.3.dp.toPx())
        }
        // The star does not grow with the text, so neither does its number.
        val size = with(LocalDensity.current) { (if (number > 99) 12.dp else 13.dp).toSp() }
        Txt(localNumber(number), style(size, NameTone.StarInk, FontWeight.SemiBold, family = AppFonts.sans), maxLines = 1)
    }
}
