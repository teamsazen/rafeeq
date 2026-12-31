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
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.findRootCoordinates
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalDensity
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
internal class RamadanMotion(val still: Boolean, private val list: LazyListState, private val dayLong: Float, opened: Boolean) {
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

    /** How much of the card's day the scrolling has passed. */
    val passed get() = (scrolled / dayLong).coerceIn(0f, 1f)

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
    val dayLong = with(LocalDensity.current) { DayLong.toPx() }
    val motion = remember(dayLong) { RamadanMotion(still, list, dayLong, opened) }
    LaunchedEffect(motion) { opened = true; motion.run() }
    return motion
}

/** Content that comes up to its place the first time it is there: out of nothing as the page opens, but never leaving an empty place as it is scrolled. */
@Composable
internal fun RamadanMotion.Rising(key: String, wait: Int, content: @Composable (come: () -> Float) -> Unit) {
    val seen = remember { still || key in shown }
    val opens = remember { open < 1f && scrolled == 0f }
    val come = remember { Animatable(if (seen) 1f else 0f) }
    LaunchedEffect(Unit) {
        if (seen) return@LaunchedEffect
        shown += key
        if (opens) delay(wait.toLong())
        come.animateTo(1f, tween(420, easing = LinearEasing))
    }
    Box(Modifier.graphicsLayer {
        val t = ease(come.value, 0f, 1f)
        alpha = if (opens) t else 1f
        translationY = (1 - t) * (if (opens) 22 else 12).dp.toPx()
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
        told.animateTo(1f, tween((TOLD * 1000).toInt(), easing = LinearEasing))
    }
    Box(if (near) Modifier else Modifier.onGloballyPositioned {
        if (it.positionInRoot().y < it.findRootCoordinates().size.height * .9f) near = true
    }) { content { told.value } }
}

/** Comes up into its place between [from] and [to] of [told]. */
internal fun Modifier.toldAt(told: () -> Float, from: Float, to: Float) = graphicsLayer {
    val t = ease(told(), from, to)
    alpha = t
    translationY = (1 - t) * 14.dp.toPx()
}
