package com.satechdev.rafeeqapp.screens

import com.satechdev.rafeeqapp.data.LauncherIcon
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.pow
import kotlin.math.sin

/*
 * The onboarding's film: when things happen in it, in seconds, and how they move. One light goes the
 * day's way, writes the app's name, and opens as a card that turns from one thing the app does into
 * the next, on into Ramadan; then the whole scene, at dawn, closes into the app's icon. Everything in
 * it is worked out from the time alone, its haptics too. The same on iOS (FilmTime.swift).
 */
internal object FilmTime {
    const val AZAN = 3.5f
    const val AYAH = 6.1f
    const val QIBLA = 9f
    const val MONTH = 13.4f
    const val RAMADAN = 17.9f
    const val YEARS = 23f
    const val DAWN = 27.1f
    /** The scene begins to close into the icon. */
    const val FOLD = DAWN + 2.1f
    /** The other icons begin to pass. */
    const val PASS = FOLD + 1.15f
    /** Get Started appears. */
    const val READY = PASS + 2.75f
    /** All of it seen: it waits here. */
    const val HOLD = READY + .8f

    /** When the card turns into the next thing. */
    val turns = floatArrayOf(AZAN, AYAH, QIBLA, MONTH, RAMADAN, YEARS)

    /** The moments shown, each as a still picture, to whoever has asked for less motion. */
    val stills = floatArrayOf(5.4f, 8.6f, 11.9f, RAMADAN - .15f, RAMADAN + 1.8f, RAMADAN + 4.4f, YEARS + 1.4f, HOLD)

    /** How far the day has gone: 0 the night before it, .2 sunrise, .7 sunset, 1 the night, 1.25 the next dawn in the icon's colours. */
    val day = Line(0f, 0f, 3.4f, 0f, 4.9f, .13f, 6.1f, .22f, 7.4f, .34f, 9f, .5f, 10.2f, .6f, 11.8f, .69f, 13.1f, .79f, 14.2f, .9f, 15.4f, 1f, DAWN, 1f, DAWN + .7f, 1.1f, DAWN + 1.5f, 1.25f)

    /** The sun's place on its way, 0 to 1. */
    val sun = Line(3.4f, -.09f, 4.7f, .03f, 6.1f, .2f, 7.4f, .42f, 8.9f, .56f, 10.2f, .8f, 12.2f, .96f, 13.5f, 1.12f)

    /** The moon's age on a day of the month, counted from 0. */
    val moonAge = Line(0f, .085f, 13.2f, .5f, 27.6f, .93f, 30f, 1.088f)

    /** The days gone by on the wheel, from 1 Rajab (0) to 1 Ramadan (60): slow at both ends. */
    fun daysGone(t: Float): Float {
        val m = part(t, MONTH + .7f, RAMADAN - .3f)
        return 60 * mix(soft(m), both(m), .35f)
    }

    /** How far off the Qibla the phone still is, in degrees: it turns slower and slower, a little too far, and back. */
    fun qiblaOff(t: Float): Float {
        val turn = part(t, QIBLA + .45f, QIBLA + 2.75f)
        return if (turn >= 1) 0f else 44 * (1 - turn).pow(3.2f) * cos(turn * 2.4f)
    }

    /** Which icon is in the middle as they pass: 0 is the app's own, and so is 6. */
    fun iconAt(t: Float) = part(t, PASS, READY).let { 6 * mix(both(it), soft(it), .55f) }

    /** Which year's Ramadan is shown, of three. */
    fun yearAt(t: Float) = 1 + spring(part(t, YEARS + 1.6f, YEARS + 2.3f)) - spring(part(t, YEARS + 2.95f, YEARS + 3.65f))

    enum class Touch { Tick, Soft, Tap, Firm, Writing }

    class Cue(val at: Float, val touch: Touch, val strength: Float = 1f)

    /** What is felt, and when. */
    val cues: List<Cue> by lazy {
        buildList {
            // The light at its height, and the name as it is written.
            add(Cue(1.6f, Touch.Soft, .7f))
            add(Cue(1.68f, Touch.Writing))
            add(Cue(AZAN + .06f, Touch.Tap, .8f))
            add(Cue(AZAN + .24f, Touch.Tick, .7f))
            add(Cue(AYAH + .12f, Touch.Soft))
            add(Cue(QIBLA + .12f, Touch.Soft))
            // Every tenth degree on the way to the Qibla, then the Qibla itself.
            crossings(QIBLA + .45f, QIBLA + 1.6f, .08f) { -qiblaOff(it) / 10 }.forEach { add(Cue(it, Touch.Tick, .6f)) }
            add(Cue(QIBLA + 1.95f, Touch.Firm))
            add(Cue(MONTH + .12f, Touch.Soft))
            // The dates as they go by, never closer than a hand can tell apart.
            val first = crossings(MONTH + .7f, RAMADAN - .3f, .055f) { daysGone(it) }
            first.forEach { add(Cue(it, Touch.Tick, .45f)) }
            add(Cue(RAMADAN - .28f, Touch.Tap))
            for (i in 0..2) add(Cue(RAMADAN + .5f + i * .13f, Touch.Tick, .7f))
            // Iftar.
            add(Cue(RAMADAN + 3.05f, Touch.Tap))
            add(Cue(YEARS + .12f, Touch.Soft))
            add(Cue(YEARS + 1.72f, Touch.Tick))
            add(Cue(YEARS + 3.07f, Touch.Tick))
            add(Cue(DAWN + 1.2f, Touch.Writing, .8f))
            add(Cue(FOLD + .98f, Touch.Firm))
            if (LauncherIcon.OFFERED) crossings(PASS, READY, .08f) { iconAt(it) + .5f }.forEach { add(Cue(it, Touch.Tick)) }
            add(Cue(READY + .1f, Touch.Soft))
        }.sortedBy { it.at }
    }

    /** When [value] passes a whole number, leaving out any sooner than [apart] after the last. */
    private inline fun crossings(from: Float, to: Float, apart: Float, value: (Float) -> Float): List<Float> {
        val found = ArrayList<Float>()
        var t = from
        var last = kotlin.math.floor(value(t))
        while (t < to) {
            t += 1 / 240f
            val now = kotlin.math.floor(value(t))
            if (now > last && t - (found.lastOrNull() ?: -1f) >= apart) found += t
            last = maxOf(last, now)
        }
        return found
    }
}

/** A smooth line through (time, value) points, never past any of them. */
internal class Line(vararg p: Float) {
    private val x = FloatArray(p.size / 2) { p[it * 2] }
    private val y = FloatArray(p.size / 2) { p[it * 2 + 1] }
    private val slope = FloatArray(x.size).also { m ->
        for (i in 1 until x.lastIndex) {
            val a = (y[i] - y[i - 1]) / (x[i] - x[i - 1])
            val b = (y[i + 1] - y[i]) / (x[i + 1] - x[i])
            m[i] = if (a * b <= 0) 0f else 2 * a * b / (a + b)
        }
    }

    operator fun invoke(t: Float): Float {
        if (t <= x[0]) return y[0]
        for (i in 0 until x.lastIndex) if (t <= x[i + 1]) {
            val h = x[i + 1] - x[i]
            val s = (t - x[i]) / h
            val s2 = s * s
            val s3 = s2 * s
            return (2 * s3 - 3 * s2 + 1) * y[i] + (s3 - 2 * s2 + s) * h * slope[i] + (3 * s2 - 2 * s3) * y[i + 1] + (s3 - s2) * h * slope[i + 1]
        }
        return y.last()
    }
}

internal fun mix(a: Float, b: Float, t: Float) = a + (b - a) * t
internal fun mix(a: Color, b: Color, t: Float) = lerp(a, b, t.coerceIn(0f, 1f))

/** How far [t] is from [a] to [b], 0 to 1. */
internal fun part(t: Float, a: Float, b: Float) = ((t - a) / (b - a)).coerceIn(0f, 1f)
internal fun soft(x: Float) = x * x * (3 - 2 * x)
internal fun out(x: Float) = 1 - (1 - x).pow(3)
internal fun both(x: Float) = if (x < .5f) 4 * x * x * x else 1 - (-2 * x + 2).pow(3) / 2

/** Settles past its place by a hair and comes back. */
internal fun spring(x: Float) = if (x <= 0) 0f else if (x >= 1) 1f else 1 - exp(-6.2f * x) * cos(5.2f * x) * (1 - x)

/** Up and down again. */
internal fun hump(x: Float) = sin(PI.toFloat() * x.coerceIn(0f, 1f))
