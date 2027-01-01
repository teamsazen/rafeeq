package com.satechdev.rafeeqapp.screens.slabs

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Rect
import android.graphics.SurfaceTexture
import android.graphics.Typeface
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.opengl.GLES30.*
import android.opengl.Matrix
import android.os.Handler
import android.os.HandlerThread
import android.os.Looper
import android.util.Log
import android.view.Choreographer
import android.view.TextureView
import com.satechdev.rafeeqapp.ui.AppFonts
import java.util.concurrent.Executors
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.round
import kotlin.math.sin
import kotlin.math.tan

/** What is cut into one side of a slab. */
internal data class SlabFace(val slab: Int, val name: String, val time: String, val done: Boolean, val urdu: Boolean)

/** Where the slabs stand on the screen, in dp: the dp to one measure of the scene, from one slab to the next, and the middle of them all. */
internal data class SlabPlace(val scale: Float, val pitch: Float, val middle: Float) {
    val width get() = SlabStage.WIDTH * scale
    val height get() = SlabStage.HEIGHT * scale

    companion object {
        /** As large as an area [width] by [height] lets them be, on a screen as wide. */
        fun of(width: Float, height: Float, middle: Float): SlabPlace {
            val scale = minOf((width - 32) / SlabStage.WIDTH, height / (4 * .98f + SlabStage.HEIGHT), 156f).coerceAtLeast(20f)
            return SlabPlace(scale, maxOf(scale * .98f, (height - SlabStage.HEIGHT * scale) / 4).coerceAtMost(scale * 1.1f), middle)
        }
    }
}

/**
 * Five marble slabs on a wall, one for each prayer. Each turns over to show its other side: green
 * marble once the prayer is prayed. The same scene as the iOS app's.
 *
 * All of it lives on a thread of its own, [thread]; what the screen asks for is posted there. It
 * draws only while something moves.
 */
internal class SlabStage(context: Context) : TextureView.SurfaceTextureListener {
    companion object {
        /** A slab's size, in the scene's measure. */
        const val WIDTH = 3.62f
        const val HEIGHT = .88f
        private const val DEPTH = .15f
        private const val SHADOW = 1536
        private const val PICTURE_WIDTH = 1200
        private const val PICTURE_HEIGHT = 292
        /** Drawn no wider than this; finer is not seen, and costs. */
        private const val MOST_WIDTH = 1080
    }

    private class Slab {
        /** What its two sides show, and which one is to the front. */
        val sides = arrayOfNulls<SlabFace>(2)
        var up = 0
        /** Half turns made and to be made. */
        var turns = 0f
        var target = 0f
        var speed = 0f
        var wait = 0f
        /** Asked for while it was still turning. */
        var next: SlabFace? = null
        var push = 0f
        var pushed = 0f
        var landed = true
        /** Green or not: top, foot and the two ends. */
        val edges = FloatArray(4)
        var y = 0f
        var z = 0f
        val still get() = turns == target
        val moving get() = !still || wait > 0 || abs(push - pushed) > .002f
        fun edge(done: Boolean, vararg at: Int) { for (i in at) edges[i] = if (done) 1f else 0f }
    }

    /** Called on the main thread: the slabs are up; one has landed; the phone cannot draw them. */
    var onReady = {}
    var onLand = {}
    var onFail = {}

    private val app = context.applicationContext
    private val main = Handler(Looper.getMainLooper())
    private val thread = HandlerThread("slabs", android.os.Process.THREAD_PRIORITY_DISPLAY).apply { start() }
    private val gl = Handler(thread.looper)
    /** Faces are drawn here, so that a turn waits for nothing. */
    private val drawing = Executors.newFixedThreadPool(2)
    private val stones = java.util.concurrent.ConcurrentHashMap<String, Bitmap>()

    private var egl: Egl? = null
    private lateinit var look: Program
    private lateinit var dark: Program
    private lateinit var slab: Mesh
    private lateinit var wall: Mesh
    private lateinit var light: RoomLight
    private var room = 0
    private var plaster = 0
    private var plasterNormal = 0
    private val edgeStone = IntArray(2)
    private var shadow = 0
    private var shadowFrame = 0
    private val faces = LinkedHashMap<SlabFace, Int>()
    /** What to do with a face once it is drawn. */
    private val waiting = HashMap<SlabFace, MutableList<() -> Unit>>()

    private val slabs = List(5) { Slab() }
    private var shown = false
    private var dim = false
    private var width = 0
    private var height = 0
    private var high = 800f
    private var place = SlabPlace(98f, 98f, 400f)
    private var shine = -1f
    private var lean = floatArrayOf(0f, 0f)
    private var toward = floatArrayOf(0f, 0f)
    private var drawn = floatArrayOf(9f, 9f)
    private var level: FloatArray? = null
    private var dirty = true
    private var awake = false
    private var last = 0L
    private val sunAt = floatArrayOf(-7f, 9f, 11f)
    private val sunView = FloatArray(16)

    // ---------- Opening and closing ----------

    private fun image(name: String) = app.assets.open("slabs/$name.jpg").use { BitmapFactory.decodeStream(it) }

    private fun open() {
        try {
            egl = Egl()
            look = Program(SLAB_VERTEX, SLAB_FRAGMENT)
            dark = Program(SLAB_VERTEX, SHADOW_FRAGMENT)
            slab = Mesh.slab(WIDTH, HEIGHT, DEPTH, .035f)
            wall = Mesh.wall(15f, 27f, -.13f, 15 / 5.2f, 27 / 9.2f)
            light = app.assets.open("slabs/room.hdr").use(::RoomLight)
            room = light.texture()
            plaster = image("wall").let { texture(it) }
            plasterNormal = texture(image("wall_n"), color = false)
            listOf("white4", "green4").forEachIndexed { i, name -> edgeStone[i] = texture(stone(name)) }
            shadowMap()
            val look = FloatArray(16)
            val lens = FloatArray(16)
            Matrix.setLookAtM(look, 0, sunAt[0], sunAt[1], sunAt[2], 0f, 0f, 0f, 0f, 1f, 0f)
            Matrix.perspectiveM(lens, 0, 46f, 1f, 8f, 26f)
            Matrix.multiplyMM(sunView, 0, lens, 0, look, 0)
        } catch (e: Exception) {
            Log.e("SlabStage", "cannot draw", e)
            egl?.close()
            egl = null
            main.post { onFail() }
        }
    }

    private fun shadowMap() {
        val id = IntArray(1)
        glGenTextures(1, id, 0)
        shadow = id[0]
        glBindTexture(GL_TEXTURE_2D, shadow)
        glTexImage2D(GL_TEXTURE_2D, 0, GL_DEPTH_COMPONENT24, SHADOW, SHADOW, 0, GL_DEPTH_COMPONENT, GL_UNSIGNED_INT, null)
        glTexParameteri(GL_TEXTURE_2D, GL_TEXTURE_MIN_FILTER, GL_LINEAR)
        glTexParameteri(GL_TEXTURE_2D, GL_TEXTURE_MAG_FILTER, GL_LINEAR)
        glTexParameteri(GL_TEXTURE_2D, GL_TEXTURE_WRAP_S, GL_CLAMP_TO_EDGE)
        glTexParameteri(GL_TEXTURE_2D, GL_TEXTURE_WRAP_T, GL_CLAMP_TO_EDGE)
        glTexParameteri(GL_TEXTURE_2D, GL_TEXTURE_COMPARE_MODE, GL_COMPARE_REF_TO_TEXTURE)
        glTexParameteri(GL_TEXTURE_2D, GL_TEXTURE_COMPARE_FUNC, GL_LEQUAL)
        glGenFramebuffers(1, id, 0)
        shadowFrame = id[0]
        glBindFramebuffer(GL_FRAMEBUFFER, shadowFrame)
        glFramebufferTexture2D(GL_FRAMEBUFFER, GL_DEPTH_ATTACHMENT, GL_TEXTURE_2D, shadow, 0)
        glDrawBuffers(1, intArrayOf(GL_NONE), 0)
        glReadBuffer(GL_NONE)
        glBindFramebuffer(GL_FRAMEBUFFER, 0)
    }

    /** Ends it all; it cannot be used again. */
    fun close() {
        lively(false)
        drawing.shutdown()
        gl.post {
            // The context goes, and all its pictures with it.
            egl?.close()
            egl = null
            thread.quitSafely()
        }
    }

    override fun onSurfaceTextureAvailable(its: SurfaceTexture, w: Int, h: Int) {
        size(its, w, h)
        gl.post { egl?.on(its); wake() }
    }

    override fun onSurfaceTextureSizeChanged(its: SurfaceTexture, w: Int, h: Int) = size(its, w, h)

    private fun size(its: SurfaceTexture, w: Int, h: Int) {
        val less = min(1f, MOST_WIDTH / min(w, h).toFloat())
        val sizes = (w * less).toInt() to (h * less).toInt()
        its.setDefaultBufferSize(sizes.first, sizes.second)
        gl.post { width = sizes.first; height = sizes.second; wake() }
    }

    override fun onSurfaceTextureDestroyed(its: SurfaceTexture): Boolean {
        // Let go of once nothing draws on it.
        if (!gl.post { egl?.on(null); its.release() }) its.release()
        return false
    }

    override fun onSurfaceTextureUpdated(its: SurfaceTexture) = Unit

    // ---------- The faces ----------

    private fun stone(name: String) = stones[name] ?: image(name).also { stones[name] = it }

    /** [face] on its marble, its words set just into the stone. */
    private fun draw(face: SlabFace): Bitmap {
        val picture = Bitmap.createBitmap(PICTURE_WIDTH, PICTURE_HEIGHT, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(picture)
        canvas.drawBitmap(stone((if (face.done) "green" else "white") + face.slab), null, Rect(0, 0, PICTURE_WIDTH, PICTURE_HEIGHT), Paint(Paint.FILTER_BITMAP_FLAG))
        val ink = if (face.done) 0xFFF6F5F0.toInt() else 0xFF1C3C36.toInt()
        val rim = if (face.done) 0x80000000.toInt() else 0xE6FFFFFF.toInt()
        fun paint(size: Float, type: Typeface, thick: Float) = Paint(Paint.ANTI_ALIAS_FLAG or Paint.SUBPIXEL_TEXT_FLAG).apply {
            textSize = size
            typeface = type
            fontFeatureSettings = "tnum"
            style = Paint.Style.FILL_AND_STROKE
            strokeWidth = thick
        }
        val name = if (face.urdu) paint(128f, AppFonts.urduFace, 0f) else paint(96f, AppFonts.sansFace, 2.6f)
        // The hour is large; AM or PM follows small.
        val parts = face.time.filter { it.code < 0x2000 }.split(' ', limit = 2)
        val hour = paint(72f, AppFonts.sansFace, 1f)
        val half = paint(40f, AppFonts.sansFace, .8f)
        fun line(paint: Paint, drop: Float) = paint.fontMetrics.let { (PICTURE_HEIGHT - it.descent - it.ascent) / 2 + drop }
        fun cut(words: String, paint: Paint, x: Float, y: Float) {
            paint.color = rim
            canvas.drawText(words, x, y + if (face.done) -2 else 2, paint)
            paint.color = ink
            canvas.drawText(words, x, y, paint)
        }
        val margin = 74f
        cut(face.name, name, if (face.urdu) PICTURE_WIDTH - margin - name.measureText(face.name) else margin, line(name, if (face.urdu) -8f else 0f))
        val long = hour.measureText(parts[0])
        val rest = parts.getOrNull(1)?.let { " $it" }.orEmpty()
        val x = if (face.urdu) margin else PICTURE_WIDTH - margin - long - half.measureText(rest)
        cut(parts[0], hour, x, line(hour, 0f))
        cut(rest, half, x + long, line(hour, 0f))
        return picture
    }

    /** Draws [face] unless it is there already, and then does [then] on the stage's thread. */
    private fun have(face: SlabFace, then: () -> Unit = {}) {
        if (face in faces) return then()
        waiting[face]?.let { it += then; return }
        waiting[face] = mutableListOf(then)
        if (drawing.isShutdown) return
        drawing.execute {
            val picture = draw(face)
            gl.post {
                if (egl == null) return@post
                if (faces.size > 24) {
                    val used = slabs.flatMap { it.sides.toList() + it.next }
                    faces.keys.filter { it !in used }.take(8).forEach { glDeleteTextures(1, intArrayOf(faces.remove(it)!!), 0) }
                }
                faces[face] = texture(picture)
                picture.recycle()
                waiting.remove(face)?.forEach { it() }
            }
        }
    }

    private fun tell(its: () -> Unit) { gl.post { if (egl != null) { its(); wake() } } }

    /** Readies [its], so that turning to one of them waits for nothing. */
    fun ready(its: List<SlabFace>) = tell { its.forEach { have(it) } }

    /**
     * Shows [its], a slab each. Those that change turn over, one after another if [wave]; at
     * first, and without [turning], they are simply there.
     */
    fun show(its: List<SlabFace>, wave: Boolean, turning: Boolean) = tell {
        var left = its.size
        its.forEach { face ->
            have(face) {
                if (--left == 0) {
                    its.forEachIndexed { i, f -> turn(slabs[i], f, if (wave) i * .07f else 0f, turning) }
                    shown = true
                    dirty = true
                    wake()
                }
            }
        }
    }

    private fun turn(s: Slab, f: SlabFace, after: Float, turning: Boolean) {
        s.next = null
        if (s.sides[s.up] == f) return
        if (!turning || s.sides[s.up] == null) {
            s.sides[s.up] = f
            s.target = round(s.target)
            s.turns = s.target
            s.speed = 0f
            s.edge(f.done, 0, 1, 2, 3)
        } else if (s.still) {
            s.up = 1 - s.up
            s.sides[s.up] = f
            // The edge that comes round first.
            s.edge(f.done, if (s.up == 1) 1 else 0)
            s.target += 1
            s.wait = after
            s.landed = false
        } else if (s.sides[1 - s.up] == f) {
            // Taken back before it had come round.
            s.up = 1 - s.up
            s.target += if (s.target > s.turns) -1 else 1
            s.landed = false
        } else {
            s.next = f
        }
    }

    // ---------- What the screen asks for ----------

    /** A finger is on slab [i], or has left it. */
    fun press(i: Int, on: Boolean) = tell { slabs[i].push = if (on) 1f else 0f }

    /** Slab [i] rocks, but does not turn. */
    fun rock(i: Int) = tell { slabs[i].let { if (it.still) { it.speed = 2.1f; it.turns += .0001f } } }

    /** A light goes over the slabs: all five are prayed. */
    fun sweep() = tell { shine = 0f }

    /** The screen's height and where the slabs stand on it, in dp. The same sums place the buttons. */
    fun fit(high: Float, place: SlabPlace) = tell { this.high = high; this.place = place; dirty = true }

    fun dim(on: Boolean) = tell { dim = on; dirty = true }

    // ---------- Leaning the phone ----------

    private val sensors = app.getSystemService(Context.SENSOR_SERVICE) as SensorManager
    private val gravity = object : SensorEventListener {
        override fun onSensorChanged(event: SensorEvent) {
            // The light slides over the polish as the phone leans from how it is held.
            val now = floatArrayOf(-event.values[0] / SensorManager.GRAVITY_EARTH, -event.values[1] / SensorManager.GRAVITY_EARTH)
            val held = level ?: now.also { level = it }
            for (i in 0..1) {
                held[i] += (now[i] - held[i]) * .004f
                toward[i] = (now[i] - held[i]).coerceIn(-.35f, .35f)
            }
            if (abs(toward[0] - lean[0]) + abs(toward[1] - lean[1]) > .004f) wake()
        }

        override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) = Unit
    }

    fun lively(on: Boolean) {
        sensors.unregisterListener(gravity)
        if (on) sensors.getDefaultSensor(Sensor.TYPE_GRAVITY)?.let { sensors.registerListener(gravity, it, SensorManager.SENSOR_DELAY_GAME, gl) }
    }

    // ---------- Every frame ----------

    private fun wake() {
        if (awake || egl == null || width == 0) return
        awake = true
        last = 0
        Choreographer.getInstance().postFrameCallback(::frame)
    }

    private fun frame(time: Long) {
        awake = false
        if (egl == null) return
        val dt = if (last == 0L) 1 / 60f else ((time - last) / 1e9f).coerceIn(0f, .05f)
        last = time
        var moving = shine >= 0 || dirty
        slabs.forEachIndexed { i, s -> moving = s.moving || moving; move(s, i, dt) }
        for (i in 0..1) lean[i] += (toward[i] - lean[i]) * (1 - .0035f.pow(dt))
        if (shine >= 0) { shine += dt / 1.3f; if (shine >= 1) shine = -1f }
        if (moving || abs(lean[0] - drawn[0]) + abs(lean[1] - drawn[1]) > .0006f) {
            if (shown) draw()
        } else {
            return
        }
        awake = true
        Choreographer.getInstance().postFrameCallback(::frame)
    }

    private fun Float.pow(by: Float) = Math.pow(toDouble(), by.toDouble()).toFloat()

    private fun move(s: Slab, i: Int, dt: Float) {
        if (s.wait > 0) {
            s.wait -= dt
        } else if (!s.still) {
            // A spring that goes a hair past its end, as a heavy thing set down does.
            val w = (2 * PI / .62).toFloat()
            val h = dt / 4
            repeat(4) {
                s.speed += (w * w * (s.target - s.turns) - 2 * .74f * w * s.speed) * h
                s.turns += s.speed * h
            }
            val left = abs(s.target - s.turns)
            if (!s.landed && left < .06f) {
                s.landed = true
                s.sides[s.up]?.let { s.edge(it.done, 0, 1, 2, 3) }
                main.post { onLand() }
            }
            if (left < .0006f && abs(s.speed) < .01f) {
                s.turns = s.target
                s.speed = 0f
                s.next?.let { f -> s.next = null; have(f) { turn(s, f, 0f, true); wake() } }
            }
        }
        s.pushed += (s.push - s.pushed) * min(1f, dt * 22)
        s.y = (2 - i) * place.pitch / place.scale
        s.z = .62f * abs(sin(PI * s.turns)).toFloat() - .045f * s.pushed
    }

    private val view = FloatArray(16)
    private val lens = FloatArray(16)
    private val both = FloatArray(16)
    private val lying = FloatArray(20)

    private fun Program.turn(s: Slab) { val a = -PI * s.turns; glUniform4f(this["turn"], s.y, s.z, cos(a).toFloat(), sin(a).toFloat()) }

    private fun draw() {
        dirty = false
        lean.copyInto(drawn)
        glEnable(GL_DEPTH_TEST)
        // What the light does not reach.
        glBindFramebuffer(GL_FRAMEBUFFER, shadowFrame)
        glViewport(0, 0, SHADOW, SHADOW)
        glClear(GL_DEPTH_BUFFER_BIT)
        glUseProgram(dark.id)
        glUniformMatrix4fv(dark["view"], 1, false, sunView, 0)
        for (s in slabs) { dark.turn(s); slab.draw() }
        glBindFramebuffer(GL_FRAMEBUFFER, 0)

        val y = (place.middle - high / 2) / place.scale
        val far = high / (2 * place.scale * tan(Math.toRadians(15.0)).toFloat())
        val eye = floatArrayOf(lean[0] * 1.5f, y + lean[1] * 1.5f, far)
        Matrix.setLookAtM(view, 0, eye[0], eye[1], eye[2], 0f, y, 0f, 0f, 1f, 0f)
        Matrix.perspectiveM(lens, 0, 30f, width / height.toFloat(), 1f, 60f)
        Matrix.multiplyMM(both, 0, lens, 0, view, 0)
        glViewport(0, 0, width, height)
        glClear(GL_COLOR_BUFFER_BIT or GL_DEPTH_BUFFER_BIT)
        glUseProgram(look.id)
        glUniformMatrix4fv(look["view"], 1, false, both, 0)
        glUniformMatrix4fv(look["sunView"], 1, false, sunView, 0)
        glUniform3f(look["eye"], eye[0], eye[1], eye[2])
        glUniform3fv(look["sun"], 1, sunAt, 0)
        glUniform3fv(look["soft"], 9, light.soft, 0)
        if (dim) glUniform3f(look["tint"], .015f, .023f, .022f) else glUniform3f(look["tint"], 1f, 1f, 1f)
        glUniform1f(look["sunLight"], if (dim) .46f else .74f)
        glUniform1f(look["roomLight"], if (dim) .36f else .64f)
        val pulse = if (shine < 0) 0f else sin(PI * shine).toFloat()
        glUniform1f(look["gleam"], .9f * pulse * pulse)
        glUniform3f(look["gleamAt"], -3 + 6 * shine, (2.4f - 4.8f * shine) * place.pitch / place.scale, 1.1f)
        slabs.forEachIndexed { i, s ->
            val a = PI * s.turns
            lying[i * 4] = s.y
            lying[i * 4 + 1] = s.z
            lying[i * 4 + 2] = (HEIGHT / 2 * abs(cos(a)) + DEPTH / 2 * abs(sin(a))).toFloat()
            lying[i * 4 + 3] = (1 - s.z / .3f).coerceIn(0f, 1f)
        }
        glUniform4fv(look["slabs"], 5, lying, 0)
        listOf("front", "back", "white", "green", "wall", "wallNormal", "room", "shadow").forEachIndexed { i, name -> glUniform1i(look[name], i) }
        listOf(edgeStone[0], edgeStone[1], plaster, plasterNormal, room, shadow).forEachIndexed { i, id -> bind(i + 2, id) }
        for (s in slabs) {
            bind(0, s.sides[0]?.let(faces::get) ?: edgeStone[0])
            bind(1, s.sides[1]?.let(faces::get) ?: edgeStone[0])
            look.turn(s)
            glUniform4fv(look["edges"], 1, s.edges, 0)
            slab.draw()
        }
        glUniform4f(look["turn"], 0f, 0f, 1f, 0f)
        wall.draw()
        egl?.show()
        if (!told) { told = true; main.post { onReady() } }
    }

    private var told = false

    init { gl.post(::open) }

    private fun bind(unit: Int, id: Int) {
        glActiveTexture(GL_TEXTURE0 + unit)
        glBindTexture(GL_TEXTURE_2D, id)
    }
}
