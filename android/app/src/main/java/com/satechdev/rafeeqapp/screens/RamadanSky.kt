package com.satechdev.rafeeqapp.screens

import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInParent
import androidx.compose.ui.unit.dp
import com.satechdev.rafeeqapp.data.Settings
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin

/** Tells where this stands in its column, from its top. */
internal fun Modifier.onTop(action: (Int) -> Unit) = composed { onGloballyPositioned { action(it.positionInParent().y.roundToInt()) } }

private val Ground = Color(0xFF1C0F3C)

/**
 * Ramadan's dusk: stars, a mosque standing where the card over it begins ([card], from the top),
 * and two lanterns. They come in and move with the page's [motion], the farther the slower. The
 * same on iOS.
 */
@Composable
internal fun RamadanSky(card: () -> Float, motion: RamadanMotion, modifier: Modifier) {
    val rtl = Settings.language.rtl
    Canvas(modifier) {
        val u = 1.dp.toPx()
        val top = card()
        if (top <= 0f) return@Canvas
        val open = motion.open
        val gone = motion.scrolled.coerceAtMost(top)
        // Down to under the card, which hides where it ends.
        val foot = top + 107 * u
        val stand = top + 61 * u
        clipRect(bottom = foot) {
            drawRect(Brush.verticalGradient(listOf(Color(0xFF120B38), Color(0xFF3B1F6B), Color(0xFF8A3F7C), Color(0xFFE08A7A)), endY = foot), size = Size(size.width, foot))
            val mid = size.width / 2
            // None behind the name and the years.
            translate(top = gone * .5f) {
                stars(110, .5f, ease(open, 0f, .5f)) { (it.x > mid - 150 * u && it.x < mid + 150 * u && it.y > 78 * u) || it.y > top - 156 * u }
            }
            fun mosque(x: Float, k: Float, alpha: Float, late: Float, behind: Float) {
                val rise = (1 - ease(open, late, late + .5f)) * 120 * u
                withTransform({ translate(x, stand + rise + gone * behind); scale(k * u, k * u, Offset.Zero) }) { drawPath(mosqueShape, Ground, alpha) }
            }
            mosque(mid - 156 * u, 1.05f, .35f, .12f, .24f)
            mosque(mid + 166 * u, 1.1f, .35f, .18f, .24f)
            mosque(mid, 1.32f, 1f, .02f, .1f)
            drawRect(Ground, Offset(0f, stand - u), Size(size.width, foot - stand + u))
            fun hang(fromEnd: Float, y: Float, k: Float, turn: Float, late: Float) {
                val x = if (rtl) fromEnd * u else size.width - fromEnd * u
                val down = y - (1 - ease(open, late, late + .5f)) * (y + 60 * u) + gone * .3f
                rotate(turn, Offset(x, 0f)) { lantern(Offset(x, down), k * u, glow = false) }
            }
            // From the card up, so that they keep clear of the years whatever is above them.
            hang(38f, top - 182 * u, .95f, motion.swing, .2f)
            hang(76f, top - 232 * u, .62f, -motion.swing * .7f, .32f)
        }
    }
}

/** The eight pointed star of an odd night, filling its place. */
internal fun DrawScope.nightStar() {
    val r = size.minDimension / 2
    val path = Path()
    for (i in 0 until 16) {
        val a = i * PI.toFloat() / 8 - PI.toFloat() / 2
        val to = if (i % 2 == 0) r else r * .69f
        val x = center.x + to * cos(a)
        val y = center.y + to * sin(a)
        if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
    }
    path.close()
    drawPath(path, Color(0xFFD2A650))
}
