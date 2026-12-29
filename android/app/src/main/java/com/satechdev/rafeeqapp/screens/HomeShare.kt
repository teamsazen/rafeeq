package com.satechdev.rafeeqapp.screens

import android.content.Intent
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathMeasure
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.satechdev.rafeeqapp.BuildConfig
import com.satechdev.rafeeqapp.R
import com.satechdev.rafeeqapp.data.Settings
import com.satechdev.rafeeqapp.data.ShareKind
import com.satechdev.rafeeqapp.data.shareCounted
import com.satechdev.rafeeqapp.tr
import com.satechdev.rafeeqapp.ui.AppIcon
import com.satechdev.rafeeqapp.ui.Glyph
import com.satechdev.rafeeqapp.ui.Txt
import com.satechdev.rafeeqapp.ui.palette
import com.satechdev.rafeeqapp.ui.pressable
import com.satechdev.rafeeqapp.ui.reducedMotion
import kotlin.math.hypot
import kotlin.math.min
import kotlin.math.pow

/**
 * Sharing the app: the hadith on guiding to good, and under a line the website's QR code, for a
 * phone beside this one, and Send link. The code draws itself as the card is reached.
 */
@Composable
internal fun HomeShareCard(modifier: Modifier = Modifier) {
    val p = palette
    val context = LocalContext.current
    val urdu = Settings.language.rtl
    val hadith = tr(R.string.homeHadithText)
    val source = tr(R.string.homeHadithSource)
    val shareLabel = tr(R.string.shareThisApp)
    Column(modifier.homeCard()) {
        Column(Modifier.padding(start = 16.dp, top = 16.dp, end = 16.dp, bottom = 14.dp)) {
            Txt(tr(R.string.homeHadithSaid), homeStyle(15, 16, p.accent, FontWeight.SemiBold), maxLines = 1)
            Spacer(Modifier.height(if (urdu) 8.dp else 6.dp))
            HomeParagraph(tr(R.string.homeHadithQuote), if (urdu) HomeScript.Urdu else HomeScript.Latin, homeInk)
            Spacer(Modifier.height(6.dp))
            Txt(source, homeStyle(13, 14, homeSoft))
        }
        Box(Modifier.fillMaxWidth().height(1.dp).background(homeLine))
        Row(
            Modifier.fillMaxWidth().pressable({
                val text = "$hadith\n\n$source\n\n$shareLabel: https://play.google.com/store/apps/details?id=com.satechdev.rafeeqapp"
                val send = Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, text)
                context.shareCounted(send, ShareKind.App)
            }).padding(16.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            // Kept together, and centred beside the code.
            Column(Modifier.weight(1f)) {
                Txt(tr(R.string.homeShareRafeeq), homeStyle(20, 24, homeInk, FontWeight.Bold), maxLines = 1, autoSize = true)
                // The code is Rafeeq's own; the Quran app only sends its link.
                if (!BuildConfig.QURAN) {
                    Spacer(Modifier.height(3.dp))
                    Txt(tr(R.string.homeShareScan), homeStyle(15, 16, homeSoft))
                }
                Spacer(Modifier.height(8.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Txt(tr(R.string.homeShareSend), homeStyle(17, 18, p.accent, FontWeight.SemiBold), maxLines = 1)
                    Spacer(Modifier.width(7.dp))
                    AppIcon(Glyph.ArrowForward, p.accent, 18.dp, Modifier.graphicsLayer { scaleX = if (urdu) -1f else 1f })
                }
            }
            if (!BuildConfig.QURAN) {
                Spacer(Modifier.width(16.dp))
                DrawnCode()
            }
        }
    }
}

private val CodeSize = 98.dp

/** The code, drawing itself each time it comes into view. */
@Composable
private fun DrawnCode() {
    val still = reducedMotion()
    val progress = remember { Animatable(if (still) 1f else 0f) }
    var seen by remember { mutableStateOf(false) }
    LaunchedEffect(seen) {
        if (still) return@LaunchedEffect
        if (seen) progress.animateTo(1f, tween(1900, easing = LinearEasing)) else progress.snapTo(0f)
    }
    // Straight on the card, light in the dark theme.
    RafeeqCode({ progress.value }, Modifier.onHomeScroll(.85f) { seen = it }.size(CodeSize), if (palette.dark) Code.LIGHT else Code.INK)
}

/**
 * The QR code of rafeeq.teamsazen.com, its three eyes as round as the cards and its squares
 * joined with round ends. From [progress] 0 to 1 it draws itself: the eyes are traced, then the
 * squares pop in from the top left eye outward.
 */
@Composable
internal fun RafeeqCode(progress: () -> Float, modifier: Modifier = Modifier, ink: Color = Code.INK) {
    val path = remember { Path() }
    val part = remember { Path() }
    val measure = remember { PathMeasure() }
    Canvas(modifier) {
        val at = progress()
        val u = size.width / Code.COUNT
        path.reset()
        for (cell in Code.cells) {
            val t = ((at - cell.start) / .16f).coerceIn(0f, 1f)
            if (t <= 0f) continue
            if (t >= 1f) cell.addTo(path, u, 1f)
            else {
                // Out past its size and back, and lighter until it has settled.
                part.reset()
                cell.addTo(part, u, overshoot(t))
                drawPath(part, ink, alpha = .35f + .65f * t)
            }
        }
        drawPath(path, ink)
        Code.eyes.forEachIndexed { i, eye ->
            val t = ((at - i * .09f) / .34f).coerceIn(0f, 1f)
            if (t <= 0f) return@forEachIndexed
            val x = eye.x * u
            val y = eye.y * u
            part.reset()
            part.addRoundRect(RoundRect(Rect(Offset(x + u / 2, y + u / 2), Size(6 * u, 6 * u)), CornerRadius(2.3f * u)))
            val ring = if (t < 1f) {
                measure.setPath(part, false)
                Path().also { measure.getSegment(0f, measure.length * (1 - (1 - t).pow(3)), it) }
            } else part
            drawPath(ring, ink, style = Stroke(u, cap = StrokeCap.Round))
            val grow = ((t - .45f) / .55f).coerceIn(0f, 1f)
            if (grow > 0f) {
                val k = 3 * u * overshoot(grow)
                drawRoundRect(ink, Offset(x + 3.5f * u - k / 2, y + 3.5f * u - k / 2), Size(k, k), CornerRadius(k * .34f))
            }
        }
    }
}

private fun overshoot(t: Float) = 1 + 2.7f * (t - 1).pow(3) + 1.7f * (t - 1).pow(2)

private object Code {
    const val COUNT = 25
    val INK = Color(0xFF0B3F3E)
    /** On a dark card. */
    val LIGHT = Color(0xFFF2F7F6)
    val eyes = listOf(Offset(0f, 0f), Offset(18f, 0f), Offset(18f, 18f))

    /** One dark square: which sides it joins, and when it starts to appear, of the whole drawing. */
    class Cell(val x: Int, val y: Int, val up: Boolean, val down: Boolean, val left: Boolean, val right: Boolean, val start: Float) {
        fun addTo(path: Path, u: Float, scale: Float) {
            // Joined to its neighbours, a hair over them so no seam shows.
            val w = (u + if (right) u * .03f else 0f) * scale
            val h = (u + if (down) u * .03f else 0f) * scale
            val cx = (x + .5f) * u - u / 2 * scale
            val cy = (y + .5f) * u - u / 2 * scale
            val r = CornerRadius(min(u * .46f * scale, w / 2))
            val none = CornerRadius.Zero
            path.addRoundRect(
                RoundRect(
                    Rect(cx, cy, cx + w, cy + h),
                    topLeft = if (up || left) none else r, topRight = if (up || right) none else r,
                    bottomRight = if (down || right) none else r, bottomLeft = if (down || left) none else r,
                ),
            )
        }
    }

    /**
     * HTTPS://RAFEEQ.TEAMSAZEN.COM at error correction Q, a row of 25 bits a line, turned a
     * quarter so its eyes sit at the top left, the top right and the bottom right.
     */
    private val bits = intArrayOf(
        0x1FD3A7F, 0x1050541, 0x175D85D, 0x174D65D, 0x1758F5D,
        0x1050C41, 0x1FD557F, 0x001DA00, 0x093F574, 0x0634610,
        0x08199CB, 0x1C624B7, 0x02921DE, 0x16513A4, 0x07632F1,
        0x0B2FC91, 0x0FF7B5B, 0x0D12500, 0x1D5CA7F, 0x1D1B141,
        0x03F6F5D, 0x073E25D, 0x0478D5D, 0x0DE4841, 0x1A9487F,
    )

    private fun on(x: Int, y: Int): Boolean {
        if (x !in 0 until COUNT || y !in 0 until COUNT) return false
        if ((x < 7 && y < 7) || (x >= 18 && y < 7) || (x >= 18 && y >= 18)) return false
        return bits[y] shr (COUNT - 1 - x) and 1 == 1
    }

    val cells = (0 until COUNT).flatMap { y ->
        (0 until COUNT).mapNotNull { x ->
            if (!on(x, y)) return@mapNotNull null
            // A little out of step with each other, the same every time.
            val jitter = (x * 73 + y * 151) % 17 / 17f * .1f
            val start = .18f + .54f * hypot(x.toFloat(), y.toFloat()) / hypot(24f, 24f) + jitter
            Cell(x, y, on(x, y - 1), on(x, y + 1), on(x - 1, y), on(x + 1, y), start)
        }
    }
}
