package com.satechdev.rafeeqapp.screens

import android.content.res.Resources
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.util.LruCache
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import com.satechdev.rafeeqapp.R
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.math.sqrt

/** The moon as it looks from here at a given phase: its face (scripts/moon.js) lit from the sun's side, soft where the light ends. The same on iOS. */
internal object MoonPicture {
    private const val RADIUS = 150
    private var resources: Resources? = null
    private val face: IntArray? by lazy {
        val picture = BitmapFactory.decodeResource(resources ?: return@lazy null, R.drawable.moon_face) ?: return@lazy null
        IntArray(picture.width * picture.height).also { picture.getPixels(it, 0, picture.width, 0, 0, picture.width, picture.height); picture.recycle() }
    }
    private val lit = LruCache<Int, ImageBitmap>(24)

    fun use(resources: Resources) { this.resources = resources }

    /** At [phase], from 0 (new) through .5 (full) to 1; [small] at half the size, for a small moon or one that is turning. */
    fun at(phase: Float, small: Boolean): ImageBitmap? {
        val step = (phase * 240).roundToInt()
        val key = step * 2 + if (small) 1 else 0
        lit[key]?.let { return it }
        return draw(step / 240f, if (small) 2 else 1)?.also { lit.put(key, it) }
    }

    private fun draw(phase: Float, skip: Int): ImageBitmap? {
        val face = face ?: return null
        val size = RADIUS * 2 / skip
        val out = IntArray(size * size)
        val turn = 2 * PI.toFloat() * phase
        val sunX = sin(turn)
        val sunZ = -cos(turn)
        for (j in 0 until size) for (i in 0 until size) {
            val x = ((i + .5f) * skip - RADIUS) / (RADIUS - 1)
            val y = ((j + .5f) * skip - RADIUS) / (RADIUS - 1)
            val r = x * x + y * y
            if (r > 1.02f) continue
            val z = sqrt(max(0f, 1 - r))
            val sun = x * sunX * .995f - y * .1f * sunX + z * sunZ
            val light = if (sun <= 0) 0f else (sun / (sun + z * .9f + .06f) * 1.95f * ease(sun / .09f)).coerceAtMost(1.12f)
            val v = (face[j * skip * RADIUS * 2 + i * skip] and 255) / 200f * light + .03f
            val edge = ((1 - sqrt(r)) * RADIUS / skip * .9f + .4f).coerceIn(0f, 1f)
            fun part(p: Float) = p.toInt().coerceIn(0, 255)
            out[j * size + i] = (part(255 * edge * (v * 7 - .12f).coerceIn(.05f, 1f)) shl 24) or (part(v * 258) shl 16) or (part(v * 248 + 2) shl 8) or part(v * 225 + 8)
        }
        return Bitmap.createBitmap(out, size, size, Bitmap.Config.ARGB_8888).asImageBitmap()
    }

    private fun ease(x: Float) = x.coerceIn(0f, 1f).let { it * it * (3 - 2 * it) }
}
