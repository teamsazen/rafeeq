package com.satechdev.rafeeqapp.screens

import android.graphics.Paint
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.keyframes
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.satechdev.rafeeqapp.data.Settings
import com.satechdev.rafeeqapp.data.quran.AyahLine
import com.satechdev.rafeeqapp.data.quran.BismillahLine
import com.satechdev.rafeeqapp.data.quran.BismillahStyle
import com.satechdev.rafeeqapp.data.quran.PageWord
import com.satechdev.rafeeqapp.data.quran.SixteenLineQuran
import com.satechdev.rafeeqapp.data.quran.SurahNameLine
import com.satechdev.rafeeqapp.ui.AppFonts
import com.satechdev.rafeeqapp.ui.Bismillah
import com.satechdev.rafeeqapp.ui.BismillahCalligraphy
import kotlin.math.max
import kotlin.math.min

/*
 * One page of the 16 line mushaf: cream paper inside the braid of the names' pages, ruled in
 * gold, in the DigitalKhatt IndoPak font; the same on iOS.
 */

private const val LINES_PER_PAGE = 16
/** The end mark is drawn a little smaller than the words. */
private const val RING = .82f
/** Between two words, as shares of the font's size: usually, and at the least. */
private const val GAP = .2f
private const val LEAST_GAP = .17f

private fun khattPaint(size: Float) = Paint(Paint.ANTI_ALIAS_FLAG or Paint.SUBPIXEL_TEXT_FLAG).apply {
    typeface = AppFonts.khattFace
    textSize = size
}

/** Set right to left whatever the word: a ring's number and signs have no direction of their own. */
private fun rightToLeft(word: String) = "\u202B$word\u202C"

/** How wide each word is, as a share of the font's size. Measuring takes a moment, so the pages last seen are kept. */
private object WordWidths {
    private val pages = object : LinkedHashMap<Int, List<FloatArray?>>(32, .75f, true) {
        override fun removeEldestEntry(eldest: Map.Entry<Int, List<FloatArray?>>) = size > 24
    }
    private val probe by lazy { khattPaint(1000f) }

    fun of(quran: SixteenLineQuran, page: Int): List<FloatArray?> = pages.getOrPut(page) {
        quran.pages[page - 1].map { line ->
            when (line) {
                is AyahLine -> line.words
                is SurahNameLine, BismillahLine -> null
            }?.let { words -> FloatArray(words.size) { probe.measureText(rightToLeft(words[it].text)) / 1000f * if (words[it].end) RING else 1f } }
        }
    }
}

/** A line's words, from the right: each one's left edge and width, and how far the line is pressed together. */
private class PlacedLine(val words: List<PageWord>, val lefts: FloatArray, val widths: FloatArray, val gap: Float, val squeeze: Float)

/** Where everything on a page goes; null for a surah's banner and its bismillah, which are drawings. */
private class PagePlaces(val top: Float, val lineHeight: Float, val fontSize: Float, val lines: List<PlacedLine?>) {
    /** The ayah (surah * 1000 + ayah) under a finger, if any. */
    fun ayahAt(at: Offset): Int? {
        val line = lines.getOrNull(((at.y - top) / lineHeight).toInt().takeIf { at.y >= top } ?: return null) ?: return null
        val i = line.lefts.indices.firstOrNull { at.x in line.lefts[it] - line.gap / 2..line.lefts[it] + line.widths[it] + line.gap / 2 }
        return i?.let { line.words[it].ayah }
    }
}

private fun placePage(quran: SixteenLineQuran, page: Int, width: Float, height: Float, side: Float): PagePlaces {
    val lines = quran.pages[page - 1]
    val widths = WordWidths.of(quran, page)
    // The two opening pages hold only a few lines, printed larger.
    val lineHeight = height / if (lines.size <= 8) lines.size + 4 else LINES_PER_PAGE
    val room = width - side * 2
    fun centered(i: Int) = (lines[i] as? AyahLine)?.centered != false
    // One size for the page, as large as most of its lines allow; the few longest are set closer.
    val natural = widths.mapIndexedNotNull { i, w -> w?.takeUnless { centered(i) }?.let { it.sum() + GAP * (it.size - 1) } }.sorted()
    val fits = natural.getOrNull((natural.size * .84f).toInt().coerceAtMost(natural.lastIndex))?.let { room / it } ?: Float.MAX_VALUE
    val size = min(lineHeight * .6f, fits)
    val placed = widths.mapIndexed { i, shares ->
        if (shares == null) return@mapIndexed null
        val total = shares.sum() * size
        val between = max(1, shares.size - 1)
        val free = if (centered(i)) GAP * size else (room - total) / between
        val least = LEAST_GAP * size
        val squeeze = min(1f, if (free < least || total + free * between > room) room / (total + least * between) else 1f)
        val gap = max(free, least) * squeeze
        val wide = FloatArray(shares.size) { shares[it] * size * squeeze }
        val lefts = FloatArray(shares.size)
        var right = (width + wide.sum() + gap * (shares.size - 1)) / 2
        for (w in shares.indices) { lefts[w] = right - wide[w]; right = lefts[w] - gap }
        PlacedLine((lines[i] as AyahLine).words, lefts, wide, gap, squeeze)
    }
    return PagePlaces((height - lineHeight * lines.size) / 2, lineHeight, size, placed)
}

/**
 * [page] of the mushaf. [playing] is the ayah being recited, lit; [highlightLine] the line a jump
 * landed on, tinted for a moment; [onAyahTap] gets the ayah tapped (surah * 1000 + ayah).
 */
@Composable
internal fun SixteenLinePage(
    quran: SixteenLineQuran,
    page: Int,
    label: String,
    highlightLine: Int? = null,
    playing: Int? = null,
    onAyahTap: (Int) -> Unit = {},
) {
    val tone = nameTone
    BoxWithConstraints(Modifier.fillMaxSize().padding(start = 6.dp, end = 6.dp, bottom = 10.dp).semantics { contentDescription = label }, Alignment.Center) {
        // At most as wide as a printed page for its height, so a tablet doesn't pull the words apart.
        Box(
            Modifier
                .width(min(maxWidth.value, maxHeight.value * .72f).dp)
                .fillMaxHeight()
                .clip(RoundedCornerShape(18.dp))
                .background(tone.paper)
                .drawWithCache {
                    val braid = Braid(size, density, edge = 12f, band = 9f)
                    onDrawBehind { braid.draw(this, tone) }
                }
                .padding(horizontal = 22.dp, vertical = 23.dp),
        ) { PageLines(quran, page, highlightLine, playing, onAyahTap) }
    }
}

@Composable
private fun PageLines(quran: SixteenLineQuran, page: Int, highlightLine: Int?, playing: Int?, onAyahTap: (Int) -> Unit) {
    val tone = nameTone
    val density = LocalDensity.current
    // The tap handler lives as long as the page; this keeps it calling the latest onAyahTap,
    // which knows what is playing now (a stale one restarted a paused ayah's surah instead).
    val tap by rememberUpdatedState(onAyahTap)
    val glow = remember { Animatable(if (playing == null) 0f else 1f) }
    LaunchedEffect(playing) { if (playing != null) { glow.snapTo(0f); glow.animateTo(1f, tween(260)) } }
    BoxWithConstraints(Modifier.fillMaxSize()) {
        val places = remember(quran, page, constraints) {
            placePage(quran, page, constraints.maxWidth.toFloat(), constraints.maxHeight.toFloat(), with(density) { 2.dp.toPx() })
        }
        val lineHeight = with(density) { places.lineHeight.toDp() }
        fun Modifier.line(index: Int) = offset(y = with(density) { (places.top + index * places.lineHeight).toDp() }).fillMaxWidth().height(lineHeight)
        if (highlightLine != null) Box(Modifier.line(highlightLine).landing())
        val word = remember(places) { khattPaint(places.fontSize) }
        val ring = remember(places) { khattPaint(places.fontSize * RING) }
        Canvas(Modifier.fillMaxSize().pointerInput(places) { detectTapGestures { at -> places.ayahAt(at)?.let(tap) } }) {
            word.color = tone.text.toArgb()
            ring.color = tone.label.toArgb()
            places.lines.forEachIndexed { i, line ->
                val top = places.top + i * places.lineHeight
                // Ruled like a printed mushaf: a hairline under every line but the last.
                if (i < places.lines.lastIndex) {
                    val y = top + places.lineHeight
                    drawLine(NameTone.Gold.copy(alpha = .38f), Offset(2.dp.toPx(), y), Offset(size.width - 2.dp.toPx(), y), .7.dp.toPx())
                }
                if (line == null) return@forEachIndexed
                if (playing != null) light(line, playing, top, places.lineHeight, NameTone.Gold.copy(alpha = .26f * glow.value))
                word.textScaleX = line.squeeze
                ring.textScaleX = line.squeeze
                val baseline = top + places.lineHeight * .5f + places.fontSize * .29f
                drawIntoCanvas { canvas ->
                    line.words.forEachIndexed { w, its -> canvas.nativeCanvas.drawText(rightToLeft(its.text), line.lefts[w], baseline, if (its.end) ring else word) }
                }
            }
        }
        val lines = quran.pages[page - 1]
        lines.forEachIndexed { i, line ->
            when (line) {
                is SurahNameLine -> SurahBanner(line.surahNumber, bismillah = quran.bismillahInBanner(page, i), lineHeight, Modifier.line(i))
                BismillahLine -> BismillahCalligraphy(tone.text, Modifier.line(i).padding(horizontal = 60.dp, vertical = 4.dp), pageHand)
                is AyahLine -> Unit
            }
        }
    }
}

/** One band under the whole [ayah] on a line, from its first word there to its last. */
private fun DrawScope.light(line: PlacedLine, ayah: Int, top: Float, height: Float, color: Color) {
    val first = line.words.indexOfFirst { it.ayah == ayah }
    if (first < 0) return
    val last = line.words.indexOfLast { it.ayah == ayah }
    val left = line.lefts[last] - line.gap / 2
    val right = line.lefts[first] + line.widths[first] + line.gap / 2
    drawRoundRect(color, Offset(left, top + 2.dp.toPx()), Size(right - left, height - 4.dp.toPx()), CornerRadius(7.dp.toPx()))
}

/** Tints a line, then fades: shows where a jump landed, which can be part way down the page. */
@Composable
private fun Modifier.landing(): Modifier {
    val tint = remember { Animatable(1f) }
    LaunchedEffect(Unit) { tint.animateTo(0f, keyframes { durationMillis = 2800; 1f at 1540 }) }
    return drawBehind { drawRoundRect(NameTone.Gold.copy(alpha = .3f * tint.value), cornerRadius = CornerRadius(8.dp.toPx())) }
}

/** The bismillah's hand here: the one chosen in the reader, but for the tall Nastaleeq, too small to read on one line. */
private val pageHand get() = Settings.quranView.bismillah.takeUnless { it == BismillahStyle.Nastaleeq } ?: BismillahStyle.Thuluth

/**
 * The surah's name in calligraphy on a green band with a gold line, beside its [bismillah] when
 * the page has no line for that.
 */
@Composable
private fun SurahBanner(surah: Int, bismillah: Boolean, lineHeight: Dp, modifier: Modifier) {
    val tone = nameTone
    Box(modifier.padding(horizontal = 4.dp, vertical = 2.dp), Alignment.Center) {
        Canvas(Modifier.fillMaxSize()) {
            val u = 1.dp.toPx()
            val round = CornerRadius(size.height / 2)
            drawRoundRect(tone.band, cornerRadius = round)
            drawRoundRect(NameTone.Gold, Offset(2.5f * u, 2.5f * u), Size(size.width - 5 * u, size.height - 5 * u), round, Stroke(u))
            if (!bismillah) for (x in floatArrayOf(size.width * .12f, size.width * .88f)) {
                diamond(x)
                for (d in intArrayOf(-14, 14)) drawCircle(NameTone.Gold, 1.6f * u, Offset(x + d * u, center.y))
            }
        }
        if (!bismillah) return@Box SurahCalligraphy(surah, lineHeight * .84f, NameTone.StarInk)
        // The name on the right whatever the app's language; the bismillah takes the room it leaves.
        Row(Modifier.fillMaxSize().padding(horizontal = 10.dp), Arrangement.Absolute.SpaceEvenly, Alignment.CenterVertically) {
            val hand = pageHand
            val height = lineHeight - 15.dp
            BismillahCalligraphy(NameTone.StarInk, Modifier.weight(1f, fill = false).width(height * (Bismillah.WIDTH / Bismillah.height(hand))).height(height), hand)
            Canvas(Modifier.size(24.dp, 7.dp)) { diamond(center.x) }
            SurahCalligraphy(surah, lineHeight * .84f, NameTone.StarInk)
        }
    }
}

private fun DrawScope.diamond(x: Float) {
    val side = 7.dp.toPx()
    rotate(45f, Offset(x, center.y)) { drawRect(NameTone.Gold, Offset(x - side / 2, center.y - side / 2), Size(side, side)) }
}
