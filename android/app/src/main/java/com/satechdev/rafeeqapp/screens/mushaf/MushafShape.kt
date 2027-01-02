package com.satechdev.rafeeqapp.screens.mushaf

import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.min
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * How the open Mushaf bends: each leaf leaves the gutter steeply, then lies flat on the pages under
 * it. The side with more pages stands higher. [read] is how much of the Quran is on the right;
 * [flat] is 1 when it is pressed flat, to be read. The same as iOS's MushafShape.
 */
internal class MushafShape(private val read: Float, private val flat: Float) {
    private fun rest(s: Float, left: Boolean): Float {
        val share = if (left) 1 - read else read
        val steep = (1 - .94f * flat) * (.98f + .45f * share) * exp(-s / (.04f + .072f * share))
        return if (left) PI.toFloat() - TILT - steep else TILT + steep
    }

    /** A leaf, from the gutter out, into [to]. [gone] says how far each part of it is from left (0) to right (1). */
    inline fun curve(to: LeafCurve, lift: Float = 0f, gone: (Float) -> Float): LeafCurve {
        val d = WIDTH / LeafCurve.STEPS
        var x = 0f
        var y = 0f
        for (i in 0..LeafCurve.STEPS) {
            val s = i * d
            val a = angle(s, gone(s / WIDTH))
            val c = cos(a)
            val n = sin(a)
            to.x[i] = x
            to.y[i] = y + min(1f, s / .05f) * lift
            // To the left of the way out: up on a leaf that lies on the right.
            to.nx[i] = -n
            to.ny[i] = c
            x += c * d
            y += n * d
        }
        return to
    }

    fun angle(s: Float, gone: Float) = lerp(rest(s, true), rest(s, false), gone)

    companion object {
        const val WIDTH = .72f
        const val HEIGHT = 1.0368f
        const val TILT = .33f
    }
}

internal class LeafCurve {
    val x = FloatArray(STEPS + 1)
    val y = FloatArray(STEPS + 1)
    val nx = FloatArray(STEPS + 1)
    val ny = FloatArray(STEPS + 1)

    /** One side of the leaf: its [left] page, or the right one on its back. */
    fun page(left: Boolean, to: FloatArray) {
        var k = 0
        for (i in 0..STEPS) for (v in 0..1) {
            val u = i / STEPS.toFloat()
            to[k++] = x[i]
            to[k++] = y[i]
            to[k++] = (v - .5f) * MushafShape.HEIGHT
            to[k++] = if (left) -nx[i] else nx[i]
            to[k++] = if (left) -ny[i] else ny[i]
            to[k++] = 0f
            to[k++] = if (left) 1 - u else u
            to[k++] = v.toFloat()
            to[k++] = 0f
        }
    }

    companion object {
        const val STEPS = 72
    }
}

/**
 * A grid [nu] by [nv] bent into shape by [at], which puts a point into its last argument; its
 * normals come from its neighbours.
 */
internal fun bentSheet(nu: Int, nv: Int, flipped: Boolean, to: FloatArray, at: (Float, Float, FloatArray) -> Unit) {
    val p = FloatArray(3)
    val a = FloatArray(3)
    val b = FloatArray(3)
    val c = FloatArray(3)
    val d = FloatArray(3)
    val e = .001f
    var k = 0
    for (j in 0..nv) for (i in 0..nu) {
        val u = i / nu.toFloat()
        val v = j / nv.toFloat()
        at(u, v, p)
        at(min(u + e, 1f), v, a)
        at((u - e).coerceAtLeast(0f), v, b)
        at(u, min(v + e, 1f), c)
        at(u, (v - e).coerceAtLeast(0f), d)
        for (q in 0..2) { a[q] -= b[q]; c[q] -= d[q] }
        var x = c[1] * a[2] - c[2] * a[1]
        var y = c[2] * a[0] - c[0] * a[2]
        var z = c[0] * a[1] - c[1] * a[0]
        val long = (if (flipped) -1 else 1) / sqrt(x * x + y * y + z * z).coerceAtLeast(1e-12f)
        x *= long; y *= long; z *= long
        to[k++] = p[0]; to[k++] = p[1]; to[k++] = p[2]
        to[k++] = x; to[k++] = y; to[k++] = z
        to[k++] = u; to[k++] = v; to[k++] = 0f
    }
}

/** The corners of a grid's triangles. */
internal fun sheetCorners(nu: Int, nv: Int, flipped: Boolean) = ShortArray(nu * nv * 6).also { to ->
    var k = 0
    for (j in 0 until nv) for (i in 0 until nu) {
        val q = j * (nu + 1) + i
        val r = q + nu + 1
        for (c in if (flipped) intArrayOf(q, q + 1, r, q + 1, r + 1, r) else intArrayOf(q, r, q + 1, q + 1, r, r + 1)) to[k++] = c.toShort()
    }
}

internal fun lerp(a: Float, b: Float, t: Float) = a + (b - a) * t
/** How far [t] is from [a] to [b], 0 to 1. */
internal fun part(t: Float, a: Float, b: Float) = ((t - a) / (b - a)).coerceIn(0f, 1f)
/** Starts and ends without a push. */
internal fun smooth(x: Float) = x * x * x * (x * (x * 6 - 15) + 10)
/** Gentler at its ends, for what follows a finger. */
internal fun smoothLight(x: Float) = x * x * (3 - 2 * x) * .5f + x * .5f

/** A value that follows a finger, then glides to where it was let go for, keeping its speed. */
internal class Glide(value: Float) {
    var value = value; private set
    var target = value
        set(to) { field = to; held = false }
    private var speed = 0f
    private var held = false
    val moving get() = value != target && !held

    fun settle(to: Float) { target = to; value = to; speed = 0f }
    fun hold(to: Float) { value = to; speed = 0f; held = true }
    fun release(to: Float, speed: Float) { target = to; this.speed = speed }

    /** A spring that never passes its end, worked out exactly for any length of frame. */
    fun step(dt: Float, response: Float) {
        if (!moving) return
        val w = (2 * PI).toFloat() / response
        val x = value - target
        val c = speed + w * x
        val e = exp(-w * dt)
        value = target + (x + c * dt) * e
        speed = (speed - w * c * dt) * e
        if (abs(value - target) < .0004f && abs(speed) < .004f) settle(target)
    }
}
