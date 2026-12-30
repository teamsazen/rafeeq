package com.satechdev.rafeeqapp.screens

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.ImageShader
import androidx.compose.ui.graphics.ShaderBrush
import androidx.compose.ui.graphics.TileMode
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.res.imageResource
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import com.satechdev.rafeeqapp.R
import kotlinx.coroutines.delay
import kotlin.math.PI
import kotlin.math.max
import kotlin.math.roundToInt
import kotlin.math.sin

/** The Tilawat screen's colours: a sandstone wall in the sun, or by moonlight in the dark theme. */
internal class WallTone(
    val wall: List<Color>,
    val light: Color,
    val grain: Float,
    val ink: Color,
    val quiet: Color,
    /** The round buttons at the top. */
    val button: Color,
    val accent: Color,
    val onAccent: Color,
    val band: Color,
) {
    companion object {
        val Sun = WallTone(
            wall = listOf(Color(0xFFF3DDBB), Color(0xFFE4C294), Color(0xFFCFA56F)), light = Color(0xFFFFF6DC).copy(alpha = .9f), grain = .75f,
            ink = Color(0xFF3B2611), quiet = Color(0xFF3B2611).copy(alpha = .72f), button = Color(0xFFFFFAEB).copy(alpha = .6f),
            accent = Color(0xFF7A4A12), onAccent = Color(0xFFFFF3DC), band = Color(0xFF0F5E59),
        )
        val Moon = WallTone(
            wall = listOf(Color(0xFF1A2230), Color(0xFF10151F), Color(0xFF0A0E15)), light = Color(0xFF8FA9D6).copy(alpha = .36f), grain = .35f,
            ink = Color(0xFFFFF1D2), quiet = Color(0xFFFFF1D2).copy(alpha = .64f), button = Color.White.copy(alpha = .12f),
            accent = NameTone.Gold, onAccent = Color(0xFF1A1406), band = Color(0xFF0B3B38),
        )
    }
}

/**
 * Light through a mosque's carved screen, lying across the wall and moving over it very slowly
 * while the recitation runs. It keeps away from the middle, where the ayah is read.
 */
@Composable
internal fun TilawatWall(tone: WallTone, moving: Boolean, modifier: Modifier = Modifier) {
    val jali = ImageBitmap.imageResource(R.drawable.jali_light)
    val grain = ImageBitmap.imageResource(R.drawable.wall_grain)
    val tiles = remember(grain) { ShaderBrush(ImageShader(grain, TileMode.Repeated, TileMode.Repeated)) }
    // How far the light has come: there and back every two minutes, counting only the time it moved.
    var gone by remember { mutableLongStateOf(0L) }
    var way by remember { mutableFloatStateOf(0f) }
    LaunchedEffect(moving) {
        // Soft and slow: twenty frames a second are plenty for it.
        while (moving) {
            delay(50)
            gone += 50
            way = sin(gone / 120_000.0 * 2 * PI).toFloat()
        }
    }
    Box(modifier.drawBehind {
        drawRect(
            Brush.linearGradient(
                0f to tone.wall[0], .57f to tone.wall[1], 1f to tone.wall[2],
                start = Offset(size.width * .35f, 0f), end = Offset(size.width * .65f, size.height),
            ),
        )
    }) {
        Canvas(Modifier.fillMaxSize().graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }) {
            // The light reaches past the wall's edges, so that it can move.
            val reach = 45.dp.toPx()
            val grow = max((size.width + 2 * reach) / jali.width, (size.height + 2 * reach) / jali.height)
            val wide = IntSize((jali.width * grow).roundToInt(), (jali.height * grow).roundToInt())
            val at = Offset((size.width - wide.width) / 2 - 30.dp.toPx() * way, (size.height - wide.height) / 2 + 16.dp.toPx() * way)
            drawContext.transform.translate(at.x, at.y)
            drawImage(jali, dstOffset = IntOffset.Zero, dstSize = wide, colorFilter = ColorFilter.tint(tone.light))
            drawContext.transform.translate(-at.x, -at.y)
            // Full at the top left where it comes in, gone at the foot, and thin behind the ayah.
            drawRect(
                Brush.linearGradient(
                    0f to Color.Black, .42f to Color.Black.copy(alpha = .62f), .8f to Color.Black.copy(alpha = .12f), 1f to Color.Transparent,
                    start = Offset(size.width * .1f, 0f), end = Offset(size.width * .7f, size.height),
                ),
                blendMode = BlendMode.DstIn,
            )
            val middle = Offset(size.width / 2, size.height * .44f)
            val across = size.width * .625f
            scale(1f, size.height * .34f / across, middle) {
                drawRect(
                    Brush.radialGradient(0f to Color.Black, .62f to Color.Black.copy(alpha = .86f), 1f to Color.Transparent, center = middle, radius = across),
                    middle - Offset(across, across), Size(2 * across, 2 * across), blendMode = BlendMode.DstOut,
                )
            }
        }
        Canvas(Modifier.fillMaxSize()) { scale(density, Offset.Zero) { drawRect(tiles, size = Size(size.width / density, size.height / density), alpha = tone.grain) } }
    }
}
