package com.satechdev.rafeeqapp.screens

import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.systemGestureExclusion
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.input.pointer.PointerId
import androidx.compose.ui.input.pointer.PointerInputChange
import androidx.compose.ui.input.pointer.changedToDownIgnoreConsumed
import androidx.compose.ui.input.pointer.changedToUpIgnoreConsumed
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.input.pointer.util.VelocityTracker
import androidx.compose.ui.input.pointer.util.addPointerInputChange
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp
import com.satechdev.rafeeqapp.data.tasbih.BeadSwipe
import kotlin.math.abs
import kotlin.math.sqrt
import kotlinx.coroutines.channels.Channel

/** A weight on a spring that can be moved, kicked and sent elsewhere at any moment: it goes on from where it is, as fast as it was going. */
private class BeadSpring(start: Float, private var stiffness: Float = 520f, private var damping: Float = .68f) {
    var value = start; private set
    private var velocity = 0f
    private var goal = start

    val resting get() = abs(value - goal) < .001f && abs(velocity) < .02f

    fun aim(target: Float, stiffness: Float, damping: Float) { goal = target; this.stiffness = stiffness; this.damping = damping }
    fun jump(to: Float) { value = to; goal = to; velocity = 0f }
    fun shift(by: Float) { value += by }
    fun kick(speed: Float) { velocity += speed }

    fun step(time: Float) {
        if (resting) { value = goal; velocity = 0f; return }
        var left = time
        while (left > 0f) {
            val dt = left.coerceAtMost(1 / 480f)
            velocity += (-stiffness * (value - goal) - 2 * damping * sqrt(stiffness) * velocity) * dt
            value += velocity * dt
            left -= dt
        }
    }
}

/** Everything that moves on the cord, on the screen's own frames, and only while something moves. */
@Stable
internal class CordMotion(private var total: Int, private val still: Boolean) {
    /** The count as the beads show it, with parts of a bead in between. */
    var value by mutableFloatStateOf(total.toFloat()); private set
    /** How far the cord is swung; it rests at 0. */
    var swing by mutableFloatStateOf(0f); private set
    /** The beads' way in, from 0 to 1. */
    var entered by mutableFloatStateOf(if (still) 1f else 0f); private set
    /** The light that runs along the beads as a round ends, from 0 to 1. */
    var light by mutableFloatStateOf(1f); private set

    private val place = BeadSpring(total.toFloat())
    private val sway = BeadSpring(0f, 62f, .16f)
    private var swipe: BeadSwipe? = null
    private val wake = Channel<Unit>(Channel.CONFLATED)
    private val pull get() = swipe?.let { it.shown - (it.step ?: 0) } ?: 0f
    private val resting get() = place.resting && swipe == null && sway.resting && entered == 1f && light == 1f

    suspend fun run() {
        wake.trySend(Unit)
        for (signal in wake) {
            var last = 0L
            while (!resting) withFrameNanos { now ->
                val time = if (last == 0L) 1 / 90f else ((now - last) / 1e9f).coerceAtMost(.05f)
                last = now
                place.step(time)
                sway.step(time)
                value = place.value + pull
                swing = sway.value
                if (entered < 1f) entered = (entered + time / .95f).coerceAtMost(1f)
                if (light < 1f) light = (light + time / 1.1f).coerceAtMost(1f)
            }
        }
    }

    /** Another dhikr: its beads are there at once. */
    fun jump(to: Int) {
        total = to
        place.jump(to.toFloat())
        value = to.toFloat()
        if (!still) entered = 0f
        wake.trySend(Unit)
    }

    fun follow(to: Int) {
        // A reset runs the beads back in one sweep.
        val far = abs(to - place.value) > 4
        total = to
        place.aim(to.toFloat(), if (far) 45f else 520f, if (far) 1f else .68f)
        wake.trySend(Unit)
    }

    fun grab() { swipe = BeadSwipe(total > 0) }

    /** Moves the bead with the finger: 1 or -1 when it slips past the thumb, 0 when there is none to take back. */
    fun drag(beads: Float): Int? {
        val step = accept(swipe?.move(beads))
        // The cord gives a little towards the finger.
        if (!still) sway.kick(beads * 1.6f)
        value = place.value + pull
        wake.trySend(Unit)
        return step
    }

    /** Lets the bead go at the finger's speed, in beads a second. */
    fun release(velocity: Float): Int? {
        val step = accept(swipe?.lift(velocity))
        cancel()
        place.kick(velocity.coerceIn(-12f, 12f))
        return step
    }

    fun cancel() {
        place.shift(pull)
        swipe = null
        wake.trySend(Unit)
    }

    fun nudge(force: Float) {
        if (still) return
        sway.kick(force * 5)
        wake.trySend(Unit)
    }

    fun shine() {
        if (still) return
        light = 0f
        wake.trySend(Unit)
    }

    /** The count is about to follow, so the beads already stand one further. */
    private fun accept(step: Int?): Int? {
        if (step != null && step != 0) {
            place.shift(step.toFloat())
            total += step
            place.aim(total.toFloat(), 520f, .68f)
        }
        return step
    }
}

@Composable
internal fun rememberCordMotion(total: Int, still: Boolean): CordMotion {
    val motion = remember(still) { CordMotion(total, still) }
    LaunchedEffect(motion) { motion.run() }
    return motion
}

/**
 * The page as one big bead: a tap counts as the finger lifts, and two thumbs can take turns. A
 * swipe along the cord holds one bead under the finger: onwards counts it, back takes one back.
 */
internal fun Modifier.cordTouch(vertical: Boolean, thumb: Float, motion: CordMotion, onCount: () -> Unit, onBack: () -> Unit): Modifier = composed {
    val count by rememberUpdatedState(onCount)
    val back by rememberUpdatedState(onBack)
    val density = LocalDensity.current
    // A swipe along the beads must not leave the page; Android allows this for 200 dp.
    systemGestureExclusion {
        val half = 100 * density.density
        val middle = it.size.height * thumb - 40 * density.density
        if (vertical) Rect.Zero else Rect(0f, middle - half, it.size.width.toFloat(), middle + half)
    }.pointerInput(vertical, motion) {
        val bead = cordStep(vertical).toPx()
        // Travel before a touch becomes a swipe.
        val slop = 9.dp.toPx()
        fun along(p: Offset) = if (vertical) p.y else -p.x
        // What is left of a way once it has become a swipe.
        fun past(way: Float) = if (way > 0) (way - slop).coerceAtLeast(0f) else (way + slop).coerceAtMost(0f)
        fun take(step: Int?) { if (step == 1) count() else if (step != null) back() }
        awaitEachGesture {
            val starts = HashMap<PointerId, PointerInputChange>()
            val velocity = VelocityTracker()
            var swiper: PointerId? = null
            val first = awaitFirstDown()
            starts[first.id] = first
            try {
                do {
                    val event = awaitPointerEvent()
                    for (change in event.changes) {
                        val start = starts[change.id]
                        when {
                            change.changedToDownIgnoreConsumed() -> if (!change.isConsumed) starts[change.id] = change
                            start == null -> Unit
                            change.changedToUpIgnoreConsumed() -> {
                                starts -= change.id
                                val way = along(change.position) - along(start.position)
                                if (change.id == swiper) {
                                    swiper = null
                                    if (change.isConsumed) {
                                        // The system took the touch over, for example to go back.
                                        motion.cancel()
                                    } else {
                                        val step = motion.release(velocity.calculateVelocity().let { along(Offset(it.x, it.y)) } / bead)
                                        // A short touch that only slipped a little is still a tap.
                                        if (step == null && change.uptimeMillis - start.uptimeMillis < 250 && abs(way) < 16.dp.toPx()) count() else take(step)
                                    }
                                } else if (!change.isConsumed && (change.position - start.position).getDistance() < 24.dp.toPx()) {
                                    count()
                                } else if (!change.isConsumed && swiper == null && abs(way) >= slop) {
                                    // A busy phone handed over the whole swipe in one go.
                                    motion.grab()
                                    take(motion.drag(past(way) / bead))
                                    take(motion.release(0f))
                                }
                            }
                            change.id == swiper -> {
                                velocity.addPointerInputChange(change)
                                take(motion.drag(along(change.positionChange()) / bead))
                                change.consume()
                            }
                            swiper == null && abs(along(change.position) - along(start.position)) >= slop -> {
                                swiper = change.id
                                velocity.resetTracking()
                                velocity.addPointerInputChange(change)
                                motion.grab()
                                take(motion.drag(past(along(change.position) - along(start.position)) / bead))
                                change.consume()
                            }
                        }
                    }
                } while (event.changes.any { it.pressed })
            } finally {
                if (swiper != null) motion.cancel()
            }
        }
    }
}
