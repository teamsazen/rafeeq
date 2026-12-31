package com.satechdev.rafeeqapp.screens

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.findRootCoordinates
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.unit.dp
import com.satechdev.rafeeqapp.ui.reducedMotion
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch

/** The part of [t] between [from] and [to], from 0 to 1, slowing as it ends. */
internal fun ease(t: Float, from: Float, to: Float): Float {
    val left = 1 - ((t - from) / (to - from)).coerceIn(0f, 1f)
    return 1 - left * left * left
}

/**
 * How Ramadan's page moves; the same on iOS. It opens with the mosque rising, the lanterns let
 * down and the card following; as it is scrolled, the day passes on the card from suhoor to
 * iftar, the sky falls behind and the lanterns swing. With no motion wanted it is all in its place.
 */
@Stable
internal class RamadanMotion(val still: Boolean, private val list: LazyListState, opened: Boolean) {
    private val opening = Animatable(if (still || opened) 1f else 0f)
    private val sway = Animatable(0f)

    /** The days and duas already shown once. */
    val shown = mutableStateListOf<String>()

    /** The opening, from 0 to 1. */
    val open get() = opening.value

    /** The lanterns' turn, in degrees. */
    val swing get() = sway.value

    /** How far the page's top has gone up, in pixels. */
    val scrolled get() = when {
        still -> 0f
        list.firstVisibleItemIndex > 0 -> 1e5f
        else -> list.firstVisibleItemScrollOffset.toFloat()
    }

    suspend fun run() = coroutineScope {
        if (still) return@coroutineScope
        if (open < 1f) launch { opening.animateTo(1f, tween(1700, easing = LinearEasing)) }
        launch {
            sway.snapTo(if (open < 1f) 9f else 0f)
            var last = scrolled
            snapshotFlow { scrolled }.collectLatest { now ->
                val by = now - last
                last = now
                // The push of a scroll, then left to swing out; the spring keeps its speed between them.
                if (by != 0f && now < 1e5f) {
                    launch { sway.animateTo((by * .35f).coerceIn(-11f, 11f), Rope) }
                    delay(70)
                }
                sway.animateTo(0f, Rope)
            }
        }
    }

    private companion object {
        val Rope = spring<Float>(dampingRatio = .16f, stiffness = 14f)
    }
}

@Composable
internal fun rememberRamadanMotion(list: LazyListState): RamadanMotion {
    val still = reducedMotion()
    var opened by rememberSaveable { mutableStateOf(false) }
    val motion = remember { RamadanMotion(still, list, opened) }
    LaunchedEffect(motion) { opened = true; motion.run() }
    return motion
}

/** Content that comes up to its place the first time it is there. */
@Composable
internal fun RamadanMotion.Rising(key: String, wait: Int, content: @Composable (come: () -> Float) -> Unit) {
    val seen = remember { still || key in shown }
    val come = remember { Animatable(if (seen) 1f else 0f) }
    LaunchedEffect(Unit) {
        if (seen) return@LaunchedEffect
        shown += key
        delay(wait.toLong())
        come.animateTo(1f, tween(420, easing = LinearEasing))
    }
    Box(Modifier.graphicsLayer {
        val t = ease(come.value, 0f, 1f)
        alpha = t
        translationY = (1 - t) * 22.dp.toPx()
    }) { content { come.value } }
}

/** A dua told in its turn once it has come into the screen: [told] goes from 0 to 1. */
@Composable
internal fun RamadanMotion.Told(key: String, content: @Composable (told: () -> Float) -> Unit) {
    val seen = remember { still || key in shown }
    var near by remember { mutableStateOf(seen) }
    val told = remember { Animatable(if (seen) 1f else 0f) }
    LaunchedEffect(near) {
        if (!near || seen) return@LaunchedEffect
        shown += key
        told.animateTo(1f, tween(1900, easing = LinearEasing))
    }
    Box(if (near) Modifier else Modifier.onGloballyPositioned {
        if (it.positionInRoot().y < it.findRootCoordinates().size.height * .8f) near = true
    }) { content { told.value } }
}

/** Comes up into its place between [from] and [to] of [told]. */
internal fun Modifier.toldAt(told: () -> Float, from: Float, to: Float) = graphicsLayer {
    val t = ease(told(), from, to)
    alpha = t
    translationY = (1 - t) * 14.dp.toPx()
}

/** Uncovered from right to left, as it is written, between [from] and [to] of [told]. */
internal fun Modifier.writtenAt(told: () -> Float, from: Float, to: Float) =
    graphicsLayer { compositingStrategy = if (told() < to) CompositingStrategy.Offscreen else CompositingStrategy.Auto }.drawWithContent {
        drawContent()
        val t = ((told() - from) / (to - from)).coerceIn(0f, 1f)
        if (t == 1f) return@drawWithContent
        val soft = 60.dp.toPx()
        val edge = (size.width + soft) * (1 - t)
        // Taller than its line: some marks stand out of it.
        val out = 24.dp.toPx()
        drawRect(
            Brush.horizontalGradient(listOf(Color.Transparent, Color.Black), startX = edge - soft, endX = edge),
            Offset(0f, -out), size.copy(height = size.height + 2 * out), blendMode = BlendMode.DstIn,
        )
    }
