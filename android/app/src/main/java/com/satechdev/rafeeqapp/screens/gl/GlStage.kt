package com.satechdev.rafeeqapp.screens.gl

import android.content.Context
import android.graphics.SurfaceTexture
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.opengl.GLES30.GL_TEXTURE0
import android.opengl.GLES30.GL_TEXTURE_2D
import android.opengl.GLES30.glActiveTexture
import android.opengl.GLES30.glBindTexture
import android.os.Handler
import android.os.HandlerThread
import android.os.Looper
import android.util.Log
import android.view.Choreographer
import android.view.TextureView
import kotlin.math.abs
import kotlin.math.min

/**
 * A scene drawn with OpenGL behind a screen. All of it lives on a thread of its own; what the
 * screen asks for is posted there with [tell]. It draws only while something moves.
 */
internal abstract class GlStage(context: Context, private val name: String, /** Drawn no wider than this; finer is not seen, and costs. */ private var mostWidth: Int = 1080) : TextureView.SurfaceTextureListener {
    /** Called on the main thread: the first picture is up; the phone cannot draw it. */
    var onReady = {}
    var onFail = {}

    protected val app: Context = context.applicationContext
    protected val main = Handler(Looper.getMainLooper())
    private val thread = HandlerThread(name, android.os.Process.THREAD_PRIORITY_DISPLAY).apply { start() }
    protected val gl = Handler(thread.looper)
    private var egl: Egl? = null
    protected val open get() = egl != null

    protected var width = 0
    protected var height = 0
    /** Something changed that is not a movement: one more picture. */
    protected var dirty = true
    private var awake = false
    private var last = 0L
    private var told = false

    /** Makes what the scene needs; throws where the phone cannot. */
    protected abstract fun make()
    /** Moves the scene on by [dt] seconds; whether there is anything new to draw. */
    protected abstract fun move(dt: Float): Boolean
    protected abstract fun draw()

    /** Opens it; called once the scene's own things are there. */
    protected fun begin() {
        gl.post {
            try {
                egl = Egl()
                make()
            } catch (e: Exception) {
                Log.e(name, "cannot draw", e)
                egl?.close()
                egl = null
                main.post { onFail() }
            }
        }
    }

    /** Ends it all; it cannot be used again. */
    open fun close() {
        lively(false)
        gl.post {
            // The context goes, and all its pictures with it.
            egl?.close()
            egl = null
            thread.quitSafely()
        }
    }

    protected fun tell(its: () -> Unit) { gl.post { if (open) { its(); wake() } } }

    protected fun bind(unit: Int, id: Int) {
        glActiveTexture(GL_TEXTURE0 + unit)
        glBindTexture(GL_TEXTURE_2D, id)
    }

    // ---------- The surface ----------

    override fun onSurfaceTextureAvailable(its: SurfaceTexture, w: Int, h: Int) {
        size(its, w, h)
        gl.post { egl?.on(its); dirty = true; wake() }
    }

    override fun onSurfaceTextureSizeChanged(its: SurfaceTexture, w: Int, h: Int) = size(its, w, h)

    private fun size(its: SurfaceTexture, w: Int, h: Int) {
        gl.post { surface = its; whole = w to h; fit(); wake() }
    }

    private var surface: SurfaceTexture? = null
    private var whole = 0 to 0
    private var misfits = 0

    private fun fit() {
        val (w, h) = whole
        val less = min(1f, mostWidth / min(w, h).coerceAtLeast(1).toFloat())
        width = (w * less).toInt()
        height = (h * less).toInt()
        surface?.setDefaultBufferSize(width, height)
        dirty = true
    }

    /** Draws finer or coarser from the next picture on. */
    protected fun resolve(most: Int) {
        if (most == mostWidth) return
        mostWidth = most
        val before = width
        fit()
        if (width != before) egl?.on(surface)
    }

    override fun onSurfaceTextureDestroyed(its: SurfaceTexture): Boolean {
        // Let go of once nothing draws on it.
        if (!gl.post { surface = null; egl?.on(null); its.release() }) its.release()
        return false
    }

    override fun onSurfaceTextureUpdated(its: SurfaceTexture) = Unit

    // ---------- Leaning the phone ----------

    /** How far the phone is leaned from how it is held, and how far the scene has followed. */
    protected val toward = floatArrayOf(0f, 0f)
    protected val lean = floatArrayOf(0f, 0f)
    private var level: FloatArray? = null
    private val sensors = app.getSystemService(Context.SENSOR_SERVICE) as SensorManager
    private val gravity = object : SensorEventListener {
        override fun onSensorChanged(event: SensorEvent) {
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

    /** Whether the scene moves with the phone. */
    open fun lively(on: Boolean) {
        sensors.unregisterListener(gravity)
        if (on) sensors.getDefaultSensor(Sensor.TYPE_GRAVITY)?.let { sensors.registerListener(gravity, it, SensorManager.SENSOR_DELAY_GAME, gl) }
    }

    // ---------- Every frame ----------

    protected fun wake() {
        if (awake || !open || width == 0) return
        awake = true
        last = 0
        Choreographer.getInstance().postFrameCallback(::frame)
    }

    private fun frame(time: Long) {
        awake = false
        if (!open) return
        val dt = if (last == 0L) 1 / 60f else ((time - last) / 1e9f).coerceIn(0f, .05f)
        last = time
        for (i in 0..1) lean[i] += (toward[i] - lean[i]) * (1 - Math.pow(.0035, dt.toDouble()).toFloat())
        if (!move(dt)) return
        awake = true
        Choreographer.getInstance().postFrameCallback(::frame)
    }

    /** Draws the scene and puts it on the screen. */
    protected fun paint() {
        // The view goes back to its full size, unsaid, when the app is come back to.
        egl?.let {
            if (it.wide == width) misfits = 0 else if (misfits++ < 3) { fit(); it.on(surface) }
        }
        dirty = false
        draw()
        egl?.show()
        if (!told) { told = true; main.post { onReady() } }
    }
}
