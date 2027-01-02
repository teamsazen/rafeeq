package com.satechdev.rafeeqapp.screens.gl

import android.graphics.Bitmap
import android.graphics.SurfaceTexture
import android.opengl.EGL14
import android.opengl.EGLConfig
import android.opengl.EGLContext
import android.opengl.EGLDisplay
import android.opengl.EGLExt
import android.opengl.EGLSurface
import android.opengl.GLES30.*
import java.io.InputStream
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.FloatBuffer
import java.nio.ShortBuffer
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.sqrt
import kotlin.math.tan

/** A drawing context of OpenGL ES 3 and the surface it draws on, for one thread. Throws where the phone has none. */
internal class Egl {
    private val display: EGLDisplay = EGL14.eglGetDisplay(EGL14.EGL_DEFAULT_DISPLAY)
    private val config: EGLConfig
    private val context: EGLContext
    /** Keeps the context in use while there is nothing to draw on. */
    private val idle: EGLSurface
    private var surface: EGLSurface? = null

    init {
        val version = IntArray(2)
        check(EGL14.eglInitialize(display, version, 0, version, 1)) { "no display" }
        // Smooth edges where the phone can.
        config = listOf(4 to 24, 4 to 16, 2 to 16, 0 to 16).firstNotNullOfOrNull { (samples, depth) -> configOf(samples, depth) } ?: error("no config")
        context = EGL14.eglCreateContext(display, config, EGL14.EGL_NO_CONTEXT, intArrayOf(EGL14.EGL_CONTEXT_CLIENT_VERSION, 3, EGL14.EGL_NONE), 0)
        check(context != EGL14.EGL_NO_CONTEXT) { "no context" }
        idle = EGL14.eglCreatePbufferSurface(display, config, intArrayOf(EGL14.EGL_WIDTH, 1, EGL14.EGL_HEIGHT, 1, EGL14.EGL_NONE), 0)
        check(EGL14.eglMakeCurrent(display, idle, idle, context)) { "not current" }
    }

    private fun configOf(samples: Int, depth: Int): EGLConfig? {
        val wanted = intArrayOf(
            EGL14.EGL_RED_SIZE, 8, EGL14.EGL_GREEN_SIZE, 8, EGL14.EGL_BLUE_SIZE, 8, EGL14.EGL_ALPHA_SIZE, 8, EGL14.EGL_DEPTH_SIZE, depth,
            EGL14.EGL_RENDERABLE_TYPE, EGLExt.EGL_OPENGL_ES3_BIT_KHR, EGL14.EGL_SURFACE_TYPE, EGL14.EGL_WINDOW_BIT or EGL14.EGL_PBUFFER_BIT,
            EGL14.EGL_SAMPLE_BUFFERS, if (samples > 0) 1 else 0, EGL14.EGL_SAMPLES, samples, EGL14.EGL_NONE,
        )
        val found = arrayOfNulls<EGLConfig>(1)
        val count = IntArray(1)
        return if (EGL14.eglChooseConfig(display, wanted, 0, found, 0, 1, count, 0) && count[0] > 0) found[0] else null
    }

    fun on(its: SurfaceTexture?) {
        EGL14.eglMakeCurrent(display, idle, idle, context)
        surface?.let { EGL14.eglDestroySurface(display, it) }
        surface = its?.let { EGL14.eglCreateWindowSurface(display, config, it, intArrayOf(EGL14.EGL_NONE), 0) }?.takeIf { it != EGL14.EGL_NO_SURFACE }
        surface?.let { EGL14.eglMakeCurrent(display, it, it, context) }
    }

    /** How wide the picture being drawn on is. */
    val wide: Int get() = IntArray(1).also { w -> surface?.let { EGL14.eglQuerySurface(display, it, EGL14.EGL_WIDTH, w, 0) } }[0]

    fun show() { surface?.let { EGL14.eglSwapBuffers(display, it) } }

    fun close() {
        on(null)
        EGL14.eglMakeCurrent(display, EGL14.EGL_NO_SURFACE, EGL14.EGL_NO_SURFACE, EGL14.EGL_NO_CONTEXT)
        EGL14.eglDestroySurface(display, idle)
        EGL14.eglDestroyContext(display, context)
        EGL14.eglReleaseThread()
    }
}

internal class Program(vertex: String, fragment: String) {
    val id = glCreateProgram()
    private val places = HashMap<String, Int>()

    init {
        val shaders = listOf(GL_VERTEX_SHADER to vertex, GL_FRAGMENT_SHADER to fragment).map { (kind, text) ->
            glCreateShader(kind).also {
                glShaderSource(it, "#version 300 es\nprecision highp float;\n$text")
                glCompileShader(it)
                val ok = IntArray(1)
                glGetShaderiv(it, GL_COMPILE_STATUS, ok, 0)
                check(ok[0] != 0) { glGetShaderInfoLog(it) }
                glAttachShader(id, it)
            }
        }
        glLinkProgram(id)
        val ok = IntArray(1)
        glGetProgramiv(id, GL_LINK_STATUS, ok, 0)
        check(ok[0] != 0) { glGetProgramInfoLog(id) }
        shaders.forEach(::glDeleteShader)
    }

    operator fun get(name: String) = places.getOrPut(name) { glGetUniformLocation(id, name) }
}

internal fun floats(its: FloatArray): FloatBuffer = ByteBuffer.allocateDirect(its.size * 4).order(ByteOrder.nativeOrder()).asFloatBuffer().put(its).apply { rewind() }
private fun shorts(its: ShortArray): ShortBuffer = ByteBuffer.allocateDirect(its.size * 2).order(ByteOrder.nativeOrder()).asShortBuffer().put(its).apply { rewind() }

/** Points with a normal, a place in the picture and the side they are on. */
internal class Mesh(points: FloatArray, corners: ShortArray) {
    private val array = IntArray(1).also { glGenVertexArrays(1, it, 0) }[0]
    private val buffers = IntArray(2).also { glGenBuffers(2, it, 0) }
    private val count = corners.size

    init {
        glBindVertexArray(array)
        glBindBuffer(GL_ARRAY_BUFFER, buffers[0])
        glBufferData(GL_ARRAY_BUFFER, points.size * 4, floats(points), GL_STATIC_DRAW)
        glBindBuffer(GL_ELEMENT_ARRAY_BUFFER, buffers[1])
        glBufferData(GL_ELEMENT_ARRAY_BUFFER, corners.size * 2, shorts(corners), GL_STATIC_DRAW)
        listOf(3, 3, 2, 1).fold(0) { from, size ->
            val at = intArrayOf(0, -1, -1, 1, -1, -1, 2, -1, 3)[from]
            glEnableVertexAttribArray(at)
            glVertexAttribPointer(at, size, GL_FLOAT, false, 36, from * 4)
            from + size
        }
        glBindVertexArray(0)
    }

    private var moved: FloatBuffer? = null

    /** The same corners at other [points]. */
    fun bend(points: FloatArray) {
        val its = (moved ?: floats(points).also { moved = it }).apply { clear(); put(points); rewind() }
        glBindBuffer(GL_ARRAY_BUFFER, buffers[0])
        glBufferData(GL_ARRAY_BUFFER, points.size * 4, its, GL_DYNAMIC_DRAW)
    }

    fun free() {
        glDeleteVertexArrays(1, intArrayOf(array), 0)
        glDeleteBuffers(2, buffers, 0)
    }

    fun draw() {
        glBindVertexArray(array)
        glDrawElements(GL_TRIANGLES, count, GL_UNSIGNED_SHORT, 0)
    }

    /** [times] over, each told apart by its gl_InstanceID. */
    fun draw(times: Int) {
        glBindVertexArray(array)
        glDrawElementsInstanced(GL_TRIANGLES, count, GL_UNSIGNED_SHORT, 0, times)
    }

    companion object {
        /**
         * A slab [w] by [h] and [d] deep, its edges rounded by [r]. Sides: 0 the front, 1 the back
         * (its picture the right way up once the slab is turned over about its length), 2 top, 3 foot, 4 and 5 the ends.
         */
        fun slab(w: Float, h: Float, d: Float, r: Float): Mesh {
            val points = ArrayList<Float>()
            val corners = ArrayList<Short>()
            roundedBox(w, h, d, r, points, corners) { side, p ->
                when (side) {
                    0 -> p[0] / w + .5f to .5f - p[1] / h
                    1 -> p[0] / w + .5f to .5f + p[1] / h
                    2, 3 -> p[0] / w + .5f to .5f + p[2] / h
                    else -> p[2] / w + .5f to .5f - p[1] / h
                }
            }
            return Mesh(points.toFloatArray(), corners.toShortArray())
        }

        /** Adds a box with rounded edges about the origin, its sides numbered as a [slab]'s; [place] is where a point of a side is in the picture. */
        fun roundedBox(w: Float, h: Float, d: Float, r: Float, points: MutableList<Float>, corners: MutableList<Short>, place: (Int, FloatArray) -> Pair<Float, Float>) {
            val half = floatArrayOf(w / 2, h / 2, d / 2)
            // Where the lines across a side run: close together over the rounding.
            val bend = FloatArray(4) { r * tan(it * PI / 12).toFloat() }
            fun lines(half: Float) = bend.reversed().map { -(half - r) - it } + bend.map { half - r + it }
            fun side(n: Int, a: Int, b: Int, c: Int, sign: Float) {
                val from = points.size / 9
                val us = lines(half[a])
                val vs = lines(half[b])
                for (v in vs) for (u in us) {
                    val p = FloatArray(3).also { it[a] = u; it[b] = v; it[c] = sign * half[c] }
                    val core = FloatArray(3) { p[it].coerceIn(-(half[it] - r), half[it] - r) }
                    val out = FloatArray(3) { p[it] - core[it] }
                    val long = sqrt(out[0] * out[0] + out[1] * out[1] + out[2] * out[2])
                    for (i in 0..2) points += core[i] + out[i] / long * r
                    for (i in 0..2) points += out[i] / long
                    val (s, t) = place(n, p)
                    points += listOf(s, t, n.toFloat())
                }
                val row = us.size
                for (j in 0 until vs.size - 1) for (i in 0 until row - 1) {
                    val k = from + j * row + i
                    for (at in intArrayOf(k, k + 1, k + row + 1, k, k + row + 1, k + row)) corners += at.toShort()
                }
            }
            side(0, 0, 1, 2, 1f)
            side(1, 0, 1, 2, -1f)
            side(2, 0, 2, 1, 1f)
            side(3, 0, 2, 1, -1f)
            side(4, 2, 1, 0, -1f)
            side(5, 2, 1, 0, 1f)
        }

        /** The wall, [w] by [h], its picture [across] and [down] times over. */
        fun wall(w: Float, h: Float, z: Float, across: Float, down: Float): Mesh {
            val points = listOf(-1f to -1f, 1f to -1f, 1f to 1f, -1f to 1f).flatMap { (x, y) ->
                listOf(x * w / 2, y * h / 2, z, 0f, 0f, 1f, (x + 1) / 2 * across, (1 - y) / 2 * down, 9f)
            }
            return Mesh(points.toFloatArray(), shortArrayOf(0, 1, 2, 0, 2, 3))
        }
    }
}

private val sharpness by lazy {
    if (glGetString(GL_EXTENSIONS)?.contains("texture_filter_anisotropic") != true) 0f
    else FloatArray(1).also { glGetFloatv(0x84FF, it, 0) }[0].coerceAtMost(8f)
}

/** What is seen from low over it stays sharp. */
internal fun sharpen() { if (sharpness > 1) glTexParameterf(GL_TEXTURE_2D, 0x84FE, sharpness) }

/** [bitmap] as a picture to draw with, mirrored past its edges; [color] is light, not a direction. */
internal fun texture(bitmap: Bitmap, color: Boolean = true): Int {
    val id = IntArray(1).also { glGenTextures(1, it, 0) }[0]
    val its = ByteBuffer.allocateDirect(bitmap.byteCount)
    bitmap.copyPixelsToBuffer(its)
    its.rewind()
    glBindTexture(GL_TEXTURE_2D, id)
    glTexImage2D(GL_TEXTURE_2D, 0, if (color) GL_SRGB8_ALPHA8 else GL_RGBA8, bitmap.width, bitmap.height, 0, GL_RGBA, GL_UNSIGNED_BYTE, its)
    glGenerateMipmap(GL_TEXTURE_2D)
    glTexParameteri(GL_TEXTURE_2D, GL_TEXTURE_MIN_FILTER, GL_LINEAR_MIPMAP_LINEAR)
    glTexParameteri(GL_TEXTURE_2D, GL_TEXTURE_MAG_FILTER, GL_LINEAR)
    glTexParameteri(GL_TEXTURE_2D, GL_TEXTURE_WRAP_S, GL_MIRRORED_REPEAT)
    glTexParameteri(GL_TEXTURE_2D, GL_TEXTURE_WRAP_T, GL_MIRRORED_REPEAT)
    sharpen()
    return id
}

/**
 * The light of a room from a Radiance picture of all there is around: [levels] of it, each half
 * the one before and blurrier, for what the polish shows; and [soft], how much falls on a rough
 * thing from each way, as nine harmonics.
 */
internal class RoomLight(file: InputStream) {
    val width: Int
    val height: Int
    val levels: List<FloatArray>
    val soft = FloatArray(27)

    init {
        val its = file.readBytes()
        var at = 0
        fun line(): String { val from = at; while (its[at] != '\n'.code.toByte()) at++; return String(its, from, at++ - from, Charsets.US_ASCII) }
        while (line().isNotEmpty()) Unit
        val size = line().split(' ')
        height = size[1].toInt()
        width = size[3].toInt()
        val first = FloatArray(width * height * 3)
        // Each point as three colours and the power of two they share, one after another.
        for (i in 0 until width * height) {
            val power = its[at + i * 4 + 3].toInt() and 255
            val scale = if (power == 0) 0f else 2f.pow(power - 136)
            for (c in 0..2) first[i * 3 + c] = (its[at + i * 4 + c].toInt() and 255) * scale
        }
        val all = mutableListOf(first)
        var w = width
        var h = height
        while (h > 4) {
            val from = all.last()
            val to = FloatArray(w / 2 * (h / 2) * 3)
            for (y in 0 until h / 2) for (x in 0 until w / 2) for (c in 0..2) {
                fun p(dx: Int, dy: Int) = from[((y * 2 + dy) * w + x * 2 + dx) * 3 + c]
                to[(y * (w / 2) + x) * 3 + c] = (p(0, 0) + p(1, 0) + p(0, 1) + p(1, 1)) / 4
            }
            w /= 2
            h /= 2
            all += to
        }
        levels = all
        gather(all[2], width / 4, height / 4)
    }

    private fun gather(its: FloatArray, w: Int, h: Int) {
        // Spread as a rough thing spreads it, and by its share of what falls on it.
        val spread = floatArrayOf(1f, 2f / 3, 2f / 3, 2f / 3, .25f, .25f, .25f, .25f, .25f)
        for (y in 0 until h) {
            val down = (y + .5) / h * PI
            val part = (2 * PI / w * PI / h * sin(down)).toFloat()
            for (x in 0 until w) {
                val round = ((x + .5) / w - .5) * 2 * PI
                val n = basis((sin(down) * sin(round)).toFloat(), cos(down).toFloat(), (-sin(down) * cos(round)).toFloat())
                for (i in 0..8) for (c in 0..2) soft[i * 3 + c] += its[(y * w + x) * 3 + c] * n[i] * spread[i] * part
            }
        }
    }

    private fun basis(x: Float, y: Float, z: Float) = floatArrayOf(
        .282095f, .488603f * y, .488603f * z, .488603f * x,
        1.092548f * x * y, 1.092548f * y * z, .315392f * (3 * z * z - 1), 1.092548f * x * z, .546274f * (x * x - y * y),
    )

    fun texture(): Int {
        val id = IntArray(1).also { glGenTextures(1, it, 0) }[0]
        glBindTexture(GL_TEXTURE_2D, id)
        levels.forEachIndexed { i, its -> glTexImage2D(GL_TEXTURE_2D, i, GL_RGB16F, width shr i, height shr i, 0, GL_RGB, GL_FLOAT, floats(its)) }
        glTexParameteri(GL_TEXTURE_2D, GL_TEXTURE_MAX_LEVEL, levels.lastIndex)
        glTexParameteri(GL_TEXTURE_2D, GL_TEXTURE_MIN_FILTER, GL_LINEAR_MIPMAP_LINEAR)
        glTexParameteri(GL_TEXTURE_2D, GL_TEXTURE_MAG_FILTER, GL_LINEAR)
        glTexParameteri(GL_TEXTURE_2D, GL_TEXTURE_WRAP_S, GL_REPEAT)
        glTexParameteri(GL_TEXTURE_2D, GL_TEXTURE_WRAP_T, GL_CLAMP_TO_EDGE)
        return id
    }
}

/** A picture of how far each thing is from a light, [size] across, to tell what lies in shadow. */
internal class ShadowMap(private val size: Int) {
    val id: Int
    private val frame: Int

    init {
        val its = IntArray(1)
        glGenTextures(1, its, 0)
        id = its[0]
        glBindTexture(GL_TEXTURE_2D, id)
        glTexImage2D(GL_TEXTURE_2D, 0, GL_DEPTH_COMPONENT24, size, size, 0, GL_DEPTH_COMPONENT, GL_UNSIGNED_INT, null)
        glTexParameteri(GL_TEXTURE_2D, GL_TEXTURE_MIN_FILTER, GL_LINEAR)
        glTexParameteri(GL_TEXTURE_2D, GL_TEXTURE_MAG_FILTER, GL_LINEAR)
        glTexParameteri(GL_TEXTURE_2D, GL_TEXTURE_WRAP_S, GL_CLAMP_TO_EDGE)
        glTexParameteri(GL_TEXTURE_2D, GL_TEXTURE_WRAP_T, GL_CLAMP_TO_EDGE)
        glTexParameteri(GL_TEXTURE_2D, GL_TEXTURE_COMPARE_MODE, GL_COMPARE_REF_TO_TEXTURE)
        glTexParameteri(GL_TEXTURE_2D, GL_TEXTURE_COMPARE_FUNC, GL_LEQUAL)
        glGenFramebuffers(1, its, 0)
        frame = its[0]
        glBindFramebuffer(GL_FRAMEBUFFER, frame)
        glFramebufferTexture2D(GL_FRAMEBUFFER, GL_DEPTH_ATTACHMENT, GL_TEXTURE_2D, id, 0)
        glDrawBuffers(1, intArrayOf(GL_NONE), 0)
        glReadBuffer(GL_NONE)
        glBindFramebuffer(GL_FRAMEBUFFER, 0)
    }

    /** What [its] draws goes into it. */
    fun draw(its: () -> Unit) {
        glBindFramebuffer(GL_FRAMEBUFFER, frame)
        glViewport(0, 0, size, size)
        glClear(GL_DEPTH_BUFFER_BIT)
        its()
        glBindFramebuffer(GL_FRAMEBUFFER, 0)
    }
}
