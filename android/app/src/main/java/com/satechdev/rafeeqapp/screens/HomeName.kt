package com.satechdev.rafeeqapp.screens

import android.graphics.Bitmap
import android.graphics.Paint
import android.os.Build
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.BlurEffect
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.TileMode
import androidx.compose.ui.graphics.asAndroidPath
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.changedToUp
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.satechdev.rafeeqapp.data.Settings
import com.satechdev.rafeeqapp.ui.Txt
import com.satechdev.rafeeqapp.ui.palette
import com.satechdev.rafeeqapp.ui.reducedMotion
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.time.LocalDate
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.absoluteValue
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.sqrt
import kotlin.random.Random

private const val CARD = 236f
/** The middle of the name, from the card's top. */
private const val MIDDLE = 112f

/**
 * The name of the day, large on a soft light. The first time it is seen in a day it is a cloud of
 * dust that gathers into the name, on its own or at once from under a finger; after that it fades
 * in. A tap sends a wave of dust through it and opens the name's page; held, or under a mouse, the
 * card leans with it, its light follows, and the name turns to dust there.
 */
@Composable
internal fun NameOfDayCard(item: AsmaName, date: LocalDate, modifier: Modifier = Modifier, onOpen: () -> Unit) {
    val open by rememberUpdatedState(onOpen)
    val urdu = Settings.language.rtl
    val dark = palette.dark
    val still = reducedMotion()
    val tone = nameTone
    val context = LocalContext.current
    val density = LocalDensity.current.density
    val haptic = LocalHapticFeedback.current
    BoxWithConstraints(modifier.fillMaxWidth()) {
        val width = maxWidth.value
        val motion = remember(date, width) { NameMotion(width, still, first = !NameOfDay.revealed(date)) { NameOfDay.setRevealed(date) } }
        val name = remember(item, width) {
            NameShape.of(context, item.name).fit(264f, 128f, 118f).apply { translate(Offset((width - 264) / 2, MIDDLE - 64)) }
        }
        var dust by remember(name) { mutableStateOf<NameDust?>(null) }
        LaunchedEffect(name) { if (!still) dust = withContext(Dispatchers.Default) { NameDust.of(name, width) } }
        LaunchedEffect(motion, motion.woken) {
            var last = withFrameNanos { it }
            while (motion.busy) withFrameNanos { now ->
                motion.step(((now - last) / 1e9f).coerceIn(0f, .033f))
                last = now
            }
        }
        Box(
            Modifier
                .fillMaxWidth()
                .height(CARD.dp)
                .onHomeScroll(.55f, motion::seen)
                .graphicsLayer {
                    motion.tick
                    rotationX = motion.leanX.at
                    rotationY = motion.leanY.at
                    scaleX = motion.press.at
                    scaleY = motion.press.at
                    cameraDistance = 12f * this.density
                    shape = RoundedCornerShape(28.dp)
                    clip = true
                }
                .drawBehind { motion.tick; drawAurora(motion, dark) }
                .semantics(mergeDescendants = true) {
                    contentDescription = item.name
                    role = Role.Button
                    onClick { open(); true }
                }
                .pointerInput(motion) {
                    // A mouse over it, no button down.
                    awaitPointerEventScope {
                        while (true) {
                            val event = awaitPointerEvent()
                            val at = event.changes.first()
                            if (event.changes.any { it.pressed }) continue
                            when (event.type) {
                                PointerEventType.Enter, PointerEventType.Move ->
                                    if (!motion.gathering) motion.hold(Offset((at.position.x / density).coerceIn(0f, width), (at.position.y / density).coerceIn(0f, CARD)))
                                PointerEventType.Exit -> motion.release()
                            }
                        }
                    }
                }
                .pointerInput(motion) {
                    awaitEachGesture {
                        val down = awaitFirstDown()
                        fun at(p: Offset) = Offset((p.x / density).coerceIn(0f, width), (p.y / density).coerceIn(0f, CARD))
                        val gathers = motion.openNow(at(down.position))
                        fun tapped(p: Offset) {
                            motion.release()
                            if (!gathers) motion.wave(at(p))
                            haptic.performHapticFeedback(HapticFeedbackType.VirtualKey)
                            open()
                        }
                        // Held for a moment, or drawn sideways, it is the card's; drawn up or down, the page scrolls.
                        val mine = withTimeoutOrNull(150) {
                            var mine: Boolean? = null
                            while (mine == null) {
                                val change = awaitPointerEvent().changes.firstOrNull { it.id == down.id }
                                val moved = change?.let { it.position - down.position } ?: Offset.Zero
                                if (change == null || change.isConsumed) {
                                    mine = false
                                } else if (change.changedToUp()) {
                                    tapped(change.position)
                                    mine = false
                                } else if (moved.getDistance() > viewConfiguration.touchSlop) {
                                    mine = abs(moved.x) > abs(moved.y)
                                }
                            }
                            mine
                        } ?: true
                        if (!mine) return@awaitEachGesture
                        if (!gathers) {
                            motion.hold(at(down.position))
                            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                        }
                        var moved = false
                        try {
                            while (true) {
                                val change = awaitPointerEvent().changes.firstOrNull { it.id == down.id } ?: break
                                motion.finger = at(change.position)
                                change.consume()
                                if ((change.position - down.position).getDistance() > viewConfiguration.touchSlop) moved = true
                                if (!change.pressed) {
                                    // An unhurried tap is still a tap.
                                    if (!moved && change.uptimeMillis - down.uptimeMillis < 450) tapped(change.position)
                                    break
                                }
                            }
                        } finally {
                            motion.release()
                        }
                    }
                },
        ) {
            // The name, its light passing over it, open where the finger is.
            Spacer(
                Modifier
                    .fillMaxWidth()
                    .height(CARD.dp)
                    .graphicsLayer {
                        motion.tick
                        alpha = motion.ink
                        scaleX = motion.grown
                        scaleY = motion.grown
                        translationX = motion.leanY.at * 1.1f * this.density
                        translationY = -motion.leanX.at * 1.1f * this.density
                        val soft = (1 - motion.ink) * 5 * this.density
                        renderEffect = if (Build.VERSION.SDK_INT >= 31 && soft > .3f) BlurEffect(soft, soft, TileMode.Decal) else null
                        compositingStrategy = if (motion.parted > 1f) CompositingStrategy.Offscreen else CompositingStrategy.Auto
                    }
                    .drawWithCache {
                        val shine = Color.White.copy(alpha = if (dark) .85f else .7f)
                        onDrawBehind {
                            motion.tick
                            scale(density, Offset.Zero) {
                                drawPath(name, tone.ink)
                                val sweep = motion.sweep
                                if (sweep > 0f && sweep < 1f) {
                                    val x = -90 + sweep * (width + 90)
                                    drawPath(name, Brush.linearGradient(listOf(shine.copy(alpha = 0f), shine, shine.copy(alpha = 0f)), Offset(x, 0f), Offset(x + 90, 30f)))
                                }
                                val r = motion.parted
                                if (r > 1f) drawRect(
                                    Brush.radialGradient(.3f to Color.Transparent, 1f to Color.Black, center = motion.finger, radius = r),
                                    size = Size(width, CARD), blendMode = BlendMode.DstIn,
                                )
                            }
                        }
                    },
            )
            Spacer(
                Modifier.fillMaxWidth().height(CARD.dp).drawBehind {
                    motion.tick
                    dust?.draw(this, motion, tone.ink)
                },
            )
            val soft = if (dark) Color.White else tone.ink
            Row(Modifier.fillMaxWidth().padding(start = 18.dp, end = 6.dp, top = 3.dp), verticalAlignment = Alignment.CenterVertically) {
                Txt(numberTitle(item), nameText(15, 18, tone.ink, FontWeight.SemiBold), Modifier.weight(1f), maxLines = 1)
                HeartButton(Settings.isAsmaFavourite(item.ref), tone.ink) { Settings.toggleAsmaFavourite(item.ref) }
            }
            Row(
                Modifier
                    .align(Alignment.BottomStart)
                    .fillMaxWidth()
                    .padding(start = 18.dp, end = 18.dp, bottom = if (urdu) 9.dp else 14.dp)
                    .graphicsLayer {
                        motion.tick
                        alpha = motion.words
                        translationY = (1 - motion.words) * 10.dp.toPx()
                    },
            ) {
                Txt(item.transliteration, latinText(21, soft), Modifier.alignByBaseline(), maxLines = 1)
                Spacer(Modifier.width(14.dp))
                Txt(
                    item.meaning(urdu), nameText(17, 20, soft.copy(alpha = .8f), align = TextAlign.End),
                    Modifier.weight(1f).alignByBaseline(), maxLines = 1, autoSize = true,
                )
            }
        }
    }
}

/** The card's light: soft greens that drift a little, and a glow under a held finger. */
private fun DrawScope.drawAurora(motion: NameMotion, dark: Boolean) {
    val t = motion.clock
    val lean = Offset(motion.leanY.at, -motion.leanX.at) * 2.5f
    // An ellipse of colour round a point, both of them shares of the card.
    fun light(color: Color, x: Float, y: Float, w: Float, h: Float, seed: Int) {
        val at = Offset(
            size.width * x + (sin(t / 3.8f + seed * 1.7f) * 22 + lean.x) * density,
            size.height * y + (cos(t / 4.6f + seed * 2.3f) * 16 + lean.y) * density,
        )
        val rx = size.width * w
        val ry = size.height * h
        scale(1f, ry / rx, at) { drawCircle(Brush.radialGradient(listOf(color, color.copy(alpha = 0f)), at, rx), rx, at) }
    }
    if (dark) {
        drawRect(Color(0xFF161C1E))
        light(Color(0xFF0E3B37), 1f, 0f, .72f, .9f, 0)
        light(Color(0xFF0E3B37), 0f, 1f, .62f, .72f, 1)
    } else {
        drawRect(Color(0xFFCFECEE))
        light(Color(0xFFBFE9DF), 1f, 0f, .64f, .8f, 0)
        light(Color(0xFFEDF4D6), 0f, 1f, .68f, .76f, 1)
        light(Color.White, 0f, 0f, .6f, .78f, 2)
    }
    val on = motion.held.at.coerceIn(0f, 1f)
    if (on > .01f) {
        val at = motion.finger * density
        val glow = Color.White.copy(alpha = (if (dark) .13f else .6f) * on)
        drawCircle(Brush.radialGradient(listOf(glow, glow.copy(alpha = 0f)), at, 150 * density), 150 * density, at)
    }
}

/** A value on a spring. */
internal class Spring(var at: Float, private val stiffness: Float) {
    private var speed = 0f

    fun to(target: Float, damping: Float, dt: Float) {
        speed += ((target - at) * stiffness - speed * damping) * dt
        at += speed * dt
    }

    fun moving(target: Float) = abs(at - target) > .002f || speed.absoluteValue > .01f
}

/**
 * How the card moves, worked out once a frame and only while something is moving; all of it in
 * dp and seconds. [tick] changes with every frame, for the drawing to follow.
 */
private class NameMotion(private val width: Float, private val still: Boolean, private var first: Boolean, private val onOpen: () -> Unit) {
    class Wave(val at: Offset, val start: Float)

    var tick by mutableLongStateOf(0L); private set
    /** Goes up to start the frames again. */
    var woken by mutableIntStateOf(0); private set
    var clock = 0f; private set
    private var shownAt = 0f
    private var openAt = NEVER
    private var visible = still
    private var holding = false
    val waves = ArrayList<Wave>()
    /** Where the dust gathers from. */
    var origin = Offset(width / 2, MIDDLE); private set
    var finger = Offset(width / 2, MIDDLE)
    val held = Spring(0f, 170f)
    val leanX = Spring(0f, 190f)
    val leanY = Spring(0f, 190f)
    val press = Spring(1f, 320f)

    /** How much of the name's ink shows, and of the words under it. */
    var ink = if (still) 1f else 0f; private set
    var words = ink; private set
    var grown = 1f; private set
    var sweep = -1f; private set

    /** Seconds since the dust began to gather; below zero before it. */
    val since get() = clock - openAt
    val gathering get() = first && visible && since < 1.5f
    val age get() = clock - shownAt
    /** How far round the finger the name is dust. */
    val parted get() = if (ink > .5f) 64 * held.at.coerceIn(0f, 1.2f) else 0f

    val busy: Boolean
        get() = !still && visible && (
            age < 3f || first && since < 2.4f || waves.isNotEmpty() || holding || held.moving(0f) ||
                leanX.moving(0f) || leanY.moving(0f) || press.moving(1f)
            )

    fun seen(now: Boolean) {
        if (still || now == visible) return
        visible = now
        if (now) {
            shownAt = clock
            origin = Offset(width / 2, MIDDLE)
            openAt = if (first) clock + 1.5f else NEVER
            woken++
        } else {
            // Once gathered, it only fades in from then on.
            if (first && since > 0f) first = false
            waves.clear()
            ink = 0f
            words = 0f
            tick++
        }
    }

    /** Lets the dust gather now, from [at]; false if it already has. */
    fun openNow(at: Offset): Boolean {
        if (!first || since >= 0f || still) return false
        openAt = clock
        origin = at
        return true
    }

    fun wave(at: Offset) {
        if (still) return
        waves += Wave(at, clock)
        woken++
    }

    fun hold(at: Offset) {
        if (still) return
        finger = at
        holding = true
        woken++
    }

    fun release() { holding = false }

    fun step(dt: Float) {
        clock += dt
        held.to(if (holding) 1f else 0f, 22f, dt)
        leanX.to(if (holding) (finger.y - CARD / 2) / CARD * -13 else 0f, if (holding) 26f else 15f, dt)
        leanY.to(if (holding) (finger.x - width / 2) / width * 13 else 0f, if (holding) 26f else 15f, dt)
        press.to(if (holding) .975f else 1f, if (holding) 32f else 18f, dt)
        grown = 1f
        if (first) {
            if (since >= 0f && since - dt < 0f) onOpen()
            ink = easeInOut((since - .62f) / .6f)
            words = easeOut((since - .95f) / .55f)
            sweep = (since - 1.25f) / .95f
        } else {
            ink = easeOut(age / .6f)
            grown = .95f + .05f * ink
            words = easeOut((age - .15f) / .5f)
            sweep = (age - .35f) / .95f
        }
        waves.removeAll { clock - it.start > 1.2f }
        for (wave in waves) {
            val u = clock - wave.start
            grown *= 1 + .035f * sin((u / .55f).coerceIn(0f, 1f) * PI.toFloat())
            if (u > .1f && u < 1.05f) sweep = (u - .1f) / .9f
        }
        tick++
    }

    companion object {
        const val NEVER = 1e9f
    }
}

private fun easeOut(t: Float) = 1 - (1 - t.coerceIn(0f, 1f)).pow(3)
private fun easeInOut(t: Float) = t.coerceIn(0f, 1f).let { if (it < .5f) 4 * it * it * it else 1 - (2 - 2 * it).pow(3) / 2 }

/** The name as dust: every grain has its place in the name and its place in the cloud. */
private class NameDust(private val x: FloatArray, private val y: FloatArray, private val cloudX: FloatArray, private val cloudY: FloatArray) {
    private val count = x.size
    private val phase = FloatArray(count) { Random.nextFloat() * TURN }
    private val pace = FloatArray(count) { .6f + Random.nextFloat() * 1.3f }
    private val late = FloatArray(count) { Random.nextFloat() * .22f }
    // Drawn in lots of one strength and one size each, the odd grains a little larger.
    private val lots = Array(STEPS * 2) { FloatArray(count + 2) }
    private val filled = IntArray(STEPS * 2)
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply { strokeCap = Paint.Cap.ROUND }

    fun draw(on: DrawScope, motion: NameMotion, color: Color) {
        val radius = motion.parted
        val gathering = motion.gathering
        if (!gathering && motion.waves.isEmpty() && radius <= 1f) return
        filled.fill(0)
        val t = motion.clock
        val since = motion.since
        val born = (motion.age / .5f).coerceIn(0f, 1f)
        for (i in 0 until count) {
            var px = x[i]
            var py = y[i]
            var strength = 0f
            if (gathering) {
                val far = hypot(cloudX[i] - motion.origin.x, cloudY[i] - motion.origin.y)
                val k = easeInOut((since - late[i] - far / 420) / .85f)
                val cx = cloudX[i] + sin(t * pace[i] * 1.7f + phase[i]) * 7
                val cy = cloudY[i] + cos(t * pace[i] * 1.5f + phase[i] * 2) * 6
                val dx = x[i] - cx
                val dy = y[i] - cy
                val length = hypot(dx, dy).coerceAtLeast(1f)
                val arc = sin(k * PI.toFloat()) * 16
                px = cx + dx * k - dy / length * arc
                py = cy + dy * k + dx / length * arc
                strength = born * (.35f + .65f * abs(sin(t * pace[i] * 2.2f + phase[i]))) * (1 - k) + .95f * k
                strength *= 1 - easeInOut((since - .95f) / .5f)
            } else {
                if (radius > 1f) {
                    val dx = x[i] - motion.finger.x
                    val dy = y[i] - motion.finger.y
                    val d = hypot(dx, dy)
                    if (d < radius) {
                        val m = 1 - d / radius
                        val z = m * m * (3 - 2 * m)
                        val ux = dx / d.coerceAtLeast(1f)
                        val uy = dy / d.coerceAtLeast(1f)
                        px += ux * z * 20 + sin(t * pace[i] * 3 + phase[i]) * 9 * z - uy * z * 9
                        py += uy * z * 20 + cos(t * pace[i] * 2.7f + phase[i]) * 9 * z + ux * z * 9
                        strength = min(1f, m * 2.6f) * .95f
                    }
                }
                for (wave in motion.waves) {
                    val dx = x[i] - wave.at.x
                    val dy = y[i] - wave.at.y
                    val d = hypot(dx, dy).coerceAtLeast(1f)
                    val u = t - wave.start - d / 520
                    if (u > 0f && u < .6f) {
                        val m = sin(u / .6f * PI.toFloat())
                        px += dx / d * m * 11 + sin(phase[i] * 3) * m * 5
                        py += dy / d * m * 11 + cos(phase[i] * 5) * m * 5
                        strength = maxOf(strength, m * .8f)
                    }
                }
            }
            if (strength < .04f) continue
            val lot = (strength * STEPS).toInt().coerceAtMost(STEPS - 1) * 2 + i % 2
            val at = filled[lot]
            lots[lot][at] = px
            lots[lot][at + 1] = py
            filled[lot] = at + 2
        }
        with(on) {
            val canvas = drawContext.canvas.nativeCanvas
            canvas.save()
            canvas.scale(density, density)
            canvas.translate(motion.leanY.at * 1.1f, -motion.leanX.at * 1.1f)
            for (lot in lots.indices) {
                if (filled[lot] == 0) continue
                paint.color = color.copy(alpha = (lot / 2 + .5f) / STEPS).toArgb()
                paint.strokeWidth = if (lot % 2 == 0) 1.25f else 1.8f
                canvas.drawPoints(lots[lot], 0, filled[lot], paint)
            }
            canvas.restore()
        }
    }

    companion object {
        private const val TURN = 6.2832f
        private const val STEPS = 10
        private const val GRAINS = 2600

        /** Grains from all over the ink of [name], drawn on a card [width] wide. */
        fun of(name: Path, width: Float): NameDust {
            val w = width.toInt() * 2
            val h = CARD.toInt() * 2
            val picture = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
            android.graphics.Canvas(picture).apply { scale(2f, 2f) }.drawPath(name.asAndroidPath(), Paint(Paint.ANTI_ALIAS_FLAG))
            val pixels = IntArray(w * h).also { picture.getPixels(it, 0, w, 0, 0, w, h) }
            picture.recycle()
            val inked = pixels.indices.filter { (pixels[it] ushr 24) > 140 }
            val count = if (inked.isEmpty()) 0 else GRAINS
            val x = FloatArray(count)
            val y = FloatArray(count)
            val cloudX = FloatArray(count)
            val cloudY = FloatArray(count)
            val box = name.getBounds()
            val across = min(150f, box.width / 2 + 30)
            val down = min(74f, box.height / 2 + 8)
            for (i in 0 until count) {
                val at = inked[Random.nextInt(inked.size)]
                x[i] = (at % w) / 2f + Random.nextFloat() * .5f
                y[i] = (at / w) / 2f + Random.nextFloat() * .5f
                val angle = Random.nextFloat() * TURN
                val out = sqrt(Random.nextFloat()) * (.93f + .07f * sin(angle * 3 + 1))
                cloudX[i] = width / 2 + cos(angle) * out * across
                cloudY[i] = MIDDLE + sin(angle) * out * down
            }
            return NameDust(x, y, cloudX, cloudY)
        }
    }
}
