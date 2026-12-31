package com.satechdev.rafeeqapp.screens

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.spring
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInParent
import androidx.compose.ui.unit.dp
import com.satechdev.rafeeqapp.data.Settings
import com.satechdev.rafeeqapp.ui.reducedMotion
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin

/** Tells where this stands in its column, from its top. */
internal fun Modifier.onTop(action: (Int) -> Unit) = composed { onGloballyPositioned { action(it.positionInParent().y.roundToInt()) } }

private val Ground = Color(0xFF1C0F3C)

/** Ramadan's dusk: stars, a mosque standing where the card over it begins ([card], from the top), and two lanterns that swing a little as the page opens. The same on iOS. */
@Composable
internal fun RamadanSky(card: () -> Float, modifier: Modifier) {
    val rtl = Settings.language.rtl
    val still = reducedMotion()
    val swing = remember { Animatable(if (still) 0f else 7f) }
    LaunchedEffect(Unit) { swing.animateTo(0f, spring(dampingRatio = .14f, stiffness = 11f)) }
    Box(modifier) {
        Canvas(Modifier.fillMaxSize()) {
            val u = 1.dp.toPx()
            val top = card()
            if (top <= 0f) return@Canvas
            // Down to under the card, which hides where it ends.
            val foot = top + 107 * u
            val stand = top + 61 * u
            drawRect(Brush.verticalGradient(listOf(Color(0xFF120B38), Color(0xFF3B1F6B), Color(0xFF8A3F7C), Color(0xFFE08A7A)), endY = foot), size = Size(size.width, foot))
            val mid = size.width / 2
            // None behind the name and the years.
            stars(110, .5f) { (it.x > mid - 150 * u && it.x < mid + 150 * u && it.y > 78 * u) || it.y > top - 156 * u }
            fun mosque(x: Float, k: Float, alpha: Float) = withTransform({ translate(x, stand); scale(k * u, k * u, Offset.Zero) }) { drawPath(mosqueShape, Ground, alpha) }
            mosque(mid - 156 * u, 1.05f, .35f)
            mosque(mid + 166 * u, 1.1f, .35f)
            mosque(mid, 1.32f, 1f)
            drawRect(Ground, Offset(0f, stand - u), Size(size.width, foot - stand + u))
        }
        Canvas(Modifier.fillMaxSize()) {
            val u = 1.dp.toPx()
            val top = card()
            if (top <= 0f) return@Canvas
            fun hang(fromEnd: Float, y: Float, k: Float, turn: Float) {
                val x = if (rtl) fromEnd * u else size.width - fromEnd * u
                rotate(turn, Offset(x, 0f)) { lantern(Offset(x, y), k * u) }
            }
            // From the card up, so that they keep clear of the years whatever is above them.
            hang(38f, top - 182 * u, .95f, swing.value)
            hang(76f, top - 232 * u, .62f, -swing.value * .7f)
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
