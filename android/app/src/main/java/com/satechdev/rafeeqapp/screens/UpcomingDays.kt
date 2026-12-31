package com.satechdev.rafeeqapp.screens

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.satechdev.rafeeqapp.R
import com.satechdev.rafeeqapp.data.Settings
import com.satechdev.rafeeqapp.tr
import com.satechdev.rafeeqapp.ui.AppFonts
import com.satechdev.rafeeqapp.ui.Txt
import com.satechdev.rafeeqapp.ui.localNumber
import com.satechdev.rafeeqapp.ui.palette
import com.satechdev.rafeeqapp.ui.pressable
import com.satechdev.rafeeqapp.ui.style
import java.time.format.DateTimeFormatter
import java.util.Locale

/** The main days of the coming year, each under a picture of its own: the soonest large, the rest beneath it in columns, each going where there is most room. */
@Composable
internal fun UpcomingCards(days: List<UpcomingDay>, onOpen: (UpcomingDay) -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(HomeGap)) {
        NearestDay(days.first()) { onOpen(days.first()) }
        Staggered { days.drop(1).forEachIndexed { i, day -> ComingDay(day, heights[i % heights.size]) { onOpen(day) } } }
    }
}

/** The heights of the pictures, uneven so the columns don't line up. */
private val heights = listOf(168, 132, 146, 178, 128, 158, 142)

@Composable
private fun UpcomingDay.gregorian(): String {
    val language = Settings.language
    return date.format(DateTimeFormatter.ofPattern("EEE, d MMMM", Locale.forLanguageTag(language.code))).let { if (language.rtl) it.replace(", ", "، ") else it }
}

/** How soon it is: today, tomorrow or in so many days. */
@Composable
private fun UpcomingDay.soon() = when (daysLeft) {
    0L -> tr(R.string.homeToday)
    1L -> tr(R.string.calendarTomorrow)
    else -> tr(R.string.calendarInDays, localNumber(daysLeft.toInt()))
}

private val UpcomingDay.ink: Color
    @Composable get() = if (palette.dark) lerp(kind.color, Color.White, .5f) else kind.color

@Composable
private fun NearestDay(day: UpcomingDay, onClick: () -> Unit) {
    val rtl = Settings.language.rtl
    Column(Modifier.fillMaxWidth().pressable(onClick, scale = .98f).clip(RoundedCornerShape(HomeCorner)).background(homeCardColor).semantics(mergeDescendants = true) {}) {
        EventScene(day, 176)
        Row(Modifier.padding(start = 18.dp, top = if (rtl) 8.dp else 12.dp, end = 18.dp, bottom = if (rtl) 10.dp else 14.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Txt(tr(day.kind.title), homeStyle(20, 23, homeInk, FontWeight.SemiBold), maxLines = 1, autoSize = true)
                Txt(day.gregorian(), homeStyle(15, 16, homeSoft), maxLines = 1)
            }
            Spacer(Modifier.width(12.dp))
            if (day.daysLeft < 2) Txt(day.soon(), homeStyle(18, 21, day.ink, FontWeight.Bold), maxLines = 1)
            else Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Txt(localNumber(day.daysLeft.toInt()), style(30.sp, day.ink, FontWeight.Bold, family = AppFonts.sans, lineHeight = 1.07f).merge(tabularFigures).copy(letterSpacing = (-1).sp), maxLines = 1)
                Txt(tr(R.string.calendarDays), homeStyle(13, 15, day.ink, FontWeight.Medium), maxLines = 1)
            }
        }
    }
}

@Composable
private fun ComingDay(day: UpcomingDay, height: Int, onClick: () -> Unit) {
    val rtl = Settings.language.rtl
    Column(Modifier.fillMaxWidth().pressable(onClick, scale = .96f).clip(RoundedCornerShape(HomeCorner)).background(homeCardColor).semantics(mergeDescendants = true) {}) {
        EventScene(day, height)
        Column(Modifier.padding(start = 14.dp, top = if (rtl) 6.dp else 11.dp, end = 12.dp, bottom = if (rtl) 9.dp else 13.dp)) {
            Txt(tr(day.kind.title), homeStyle(16, 19, homeInk, FontWeight.SemiBold), maxLines = 1, autoSize = true)
            Txt(day.gregorian(), homeStyle(14, 15, homeSoft), maxLines = 1, autoSize = true)
            Txt(day.soon(), homeStyle(14, 16, day.ink, FontWeight.SemiBold), maxLines = 1)
        }
    }
}

/** Columns of one width, each child in the one that is shortest so far. */
@Composable
private fun Staggered(content: @Composable () -> Unit) = Layout(content, Modifier.fillMaxWidth()) { children, limits ->
    val gap = HomeGap.roundToPx()
    val columns = ((limits.maxWidth + gap) / (180.dp.roundToPx() + gap)).coerceAtLeast(2)
    val width = (limits.maxWidth - gap * (columns - 1)) / columns
    val feet = IntArray(columns)
    val placed = children.map { child ->
        val card = child.measure(Constraints.fixedWidth(width))
        val column = feet.indices.minBy { feet[it] }
        Triple(card, column * (width + gap), feet[column]).also { feet[column] += card.height + gap }
    }
    layout(limits.maxWidth, (feet.max() - gap).coerceAtLeast(0)) { placed.forEach { (card, x, y) -> card.placeRelative(x, y) } }
}

private val IslamicDay.color get() = when (this) {
    IslamicDay.ShabeBarat -> Color(0xFF4C54A0)
    IslamicDay.Ramadan -> Color(0xFF8A4A8E)
    IslamicDay.EidUlFitr -> Color(0xFF1D7A6A)
    IslamicDay.Arafah -> Color(0xFFA8672A)
    IslamicDay.EidUlAdha -> Color(0xFF0F6A5C)
    IslamicDay.NewYear -> Color(0xFF17616C)
    IslamicDay.Ashura -> Color(0xFF8A4A58)
    IslamicDay.RabiulAwwal -> Color(0xFF2A8060)
}

/** The day's picture, [height] tall: its sky with the moon as it will stand that night, over a mosque, hills or the tents of Mina. The same on iOS (EventScene.swift). */
@Composable
private fun EventScene(day: UpcomingDay, height: Int) {
    // A new month's moon is always the thin one just seen, whatever the hour's sum says.
    val phase = remember(day.date) { if (day.day == 1) .1f else seenPhase(moonPhase(day.date)) }
    Canvas(Modifier.fillMaxWidth().height(height.dp).clipToBounds()) { eventScene(day.kind, phase) }
}

internal fun DrawScope.eventScene(kind: IslamicDay, phase: Float) {
    val u = 1.dp.toPx()
    val w = size.width / u
    val h = size.height / u
    val wide = w > 250
    val s = (w / 182).coerceAtMost(1.25f)
    val mid = if (wide) .7f else .5f
    fun at(x: Float, y: Float) = Offset(x * u, y * u)
    fun sky(vararg colors: Long) = drawRect(Brush.verticalGradient(colors.map { Color(it) }))
    fun moonAt(x: Float, y: Float, r: Float) { glow(at(x, y), r * 2.2f * u, Color(0xFFFFEFC0).copy(alpha = .34f)); moon(at(x, y), r * u, phase) }
    fun ground(scale: Float, color: Long) {
        mosque(at(w * mid, h - 3), (if (wide) s * scale else .86f) * u, Color(color))
        drawRect(Color(color), at(0f, h - 4), Size(size.width, 5 * u))
    }
    fun hills(y: Float, rise: Float, color: Long) = drawPath(Path().apply {
        fun go(x: Float, y: Float) = lineTo(x * u, y * u)
        moveTo(-5 * u, (h + 5) * u); go(-5f, y + rise * .4f)
        cubicTo(w * .25f * u, (y - rise) * u, w * .45f * u, (y + rise) * u, w * .7f * u, (y - rise * .2f) * u)
        cubicTo(w * .95f * u, (y - rise * 1.4f) * u, w * u, (y - rise * .6f) * u, (w + 5) * u, y * u)
        go(w + 5, h + 5); close()
    }, Color(color))
    when (kind) {
        IslamicDay.ShabeBarat -> {
            sky(0xFF0A1130, 0xFF2A3A78, 0xFF5C63A8); stars(40, .6f) { false }
            if (wide) moonAt(w * mid, h * .42f, 44f) else moonAt(w * .68f, h * .3f, 25 * s)
            ground(.9f, 0xFF0A1030)
        }
        IslamicDay.Ramadan -> {
            sky(0xFF231650, 0xFF6A3B86, 0xFFE58F7C); stars(30, .5f) { false }
            moonAt(w * if (wide) .38f else .5f, h * if (wide) .26f else .2f, 13 * s)
            lantern(at(w * if (wide) .12f else .74f, h * .36f), 1.1f * s * u); lantern(at(w * if (wide) .24f else .9f, h * .22f), .75f * s * u)
            ground(.9f, 0xFF2A1440)
        }
        IslamicDay.EidUlFitr -> {
            sky(0xFF5FB0D8, 0xFFBFE3EC, 0xFFFFE7B8)
            drawCircle(Color(0xFFFFE08A).copy(alpha = .35f), 52 * s * u, at(w * mid, h * .62f)); drawCircle(Color(0xFFFFD667), 32 * s * u, at(w * mid, h * .62f))
            ground(.95f, 0xFF1D7A6A)
        }
        IslamicDay.Arafah -> {
            sky(0xFFF6C27A, 0xFFFBE0AE, 0xFFF3C689)
            drawCircle(Color.White.copy(alpha = .85f), 20 * s * u, at(w * .72f, h * .27f))
            hills(h * .62f, 26 * s, 0xFFD99A55)
            listOf(.14f, .3f, .46f, .63f, .8f).forEachIndexed { i, x ->
                val foot = at(w * x, h * .64f + i % 2 * 8 * s)
                drawPath(Path().apply { moveTo(foot.x, foot.y); lineTo(foot.x + 11 * s * u, foot.y - 13 * s * u); lineTo(foot.x + 22 * s * u, foot.y); close() }, Color.White.copy(alpha = .95f))
            }
            hills(h * .86f, 8 * s, 0xFFB97A3C)
        }
        IslamicDay.EidUlAdha -> {
            sky(0xFF0F6A5C, 0xFF4FAE8C, 0xFFE9E3A9)
            drawCircle(Color(0xFFFFF3C0).copy(alpha = .5f), 44 * s * u, at(w * mid, h * .6f))
            ground(.95f, 0xFF083E37)
            lantern(at(w * if (wide) .12f else .6f, h * .2f), .7f * s * u); lantern(at(w * if (wide) .25f else .83f, h * .3f), .95f * s * u)
        }
        IslamicDay.NewYear -> {
            sky(0xFF06262E, 0xFF0F5E6B, 0xFF5FB3B0); stars(40, .6f) { false }
            moonAt(w * .68f, h * .28f, 24 * s)
            hills(h * .72f, 18 * s, 0xFF0A3F48); hills(h * .86f, 12 * s, 0xFF062A31)
        }
        IslamicDay.Ashura -> {
            sky(0xFF2B1E3F, 0xFF7C3F55, 0xFFD98A6A)
            moonAt(w * .7f, h * .28f, 20 * s)
            hills(h * .7f, 20 * s, 0xFF5A2C3E); hills(h * .85f, 12 * s, 0xFF331A2B)
        }
        IslamicDay.RabiulAwwal -> {
            sky(0xFF0B3A2E, 0xFF1F7A57, 0xFFBFE0A0); stars(24, .4f) { false }
            moonAt(w * .28f, h * .26f, 18 * s)
            ground(.9f, 0xFF062A20)
        }
    }
}

/** A brass lantern hanging from the picture's top, lit, its light on the air about it with [glow]. */
internal fun DrawScope.lantern(at: Offset, scale: Float, glow: Boolean = true) = withTransform({ translate(at.x, at.y); scale(scale, scale, Offset.Zero) }) {
    fun shape(color: Color, vararg points: Float) = drawPath(Path().apply { moveTo(points[0], points[1]); for (i in 2 until points.size step 2) lineTo(points[i], points[i + 1]); close() }, color)
    val brass = Color(0xFFB7822C)
    drawLine(Color(0xFFE3BE6A), Offset(0f, -at.y / scale), Offset(0f, -22f), 1.4f)
    if (glow) drawCircle(Color(0xFFFFD98A).copy(alpha = .16f), 30f, Offset.Zero)
    drawPath(Path().apply { moveTo(-6f, -17f); quadraticTo(0f, -27f, 6f, -17f); close() }, Color(0xFFD2A650))
    shape(brass, -10f, -14f, -13f, 8f, -8f, 18f, 8f, 18f, 13f, 8f, 10f, -14f)
    shape(Color(0xFFFFE9AE), -7f, -11f, -9f, 7f, -5f, 14f, 5f, 14f, 9f, 7f, 7f, -11f)
    drawLine(brass, Offset(0f, -11f), Offset(0f, 14f), 1.5f); drawLine(brass, Offset(-9f, 2f), Offset(9f, 2f), 1.5f)
    drawLine(Color(0xFFF1D48E), Offset(-10f, -14f), Offset(10f, -14f), 2.6f, StrokeCap.Round); drawLine(Color(0xFFF1D48E), Offset(-8f, 18f), Offset(8f, 18f), 2.6f, StrokeCap.Round)
}
