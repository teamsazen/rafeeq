package com.satechdev.rafeeqapp.screens.lanterns

import android.content.Context
import android.opengl.GLES30.*
import android.opengl.Matrix
import com.satechdev.rafeeqapp.screens.gl.GlStage
import com.satechdev.rafeeqapp.screens.gl.Mesh
import com.satechdev.rafeeqapp.screens.gl.Program
import com.satechdev.rafeeqapp.screens.gl.RoomLight
import com.satechdev.rafeeqapp.screens.gl.texture
import kotlin.math.abs
import kotlin.math.exp
import kotlin.math.min
import kotlin.math.sin
import kotlin.math.tan

/** What one lantern shows. */
internal data class LanternState(val kind: Kind, val chosen: Boolean) {
    enum class Kind { Lit, Dark, ToCome }
}

/** Where [count] lanterns hang in an area of the screen, in dp: six to a cord, one cord over another. */
internal data class LanternPlace(val left: Float, val top: Float, val width: Float, val height: Float, val count: Int) {
    val rows = (count + COLUMNS - 1) / COLUMNS
    /** From one to the next, and down. */
    val across = min((width - 12) / COLUMNS, 118f).coerceAtLeast(10f)
    val down = min(height / rows, across * 1.5f).coerceAtLeast(10f)
    /** The dp to one measure of the scene: a lantern and its number fill their row. */
    val scale = min(across / .92f, down / 1.27f)
    private val middle get() = left + width / 2

    /** The point lantern [i] hangs from; the first is at the right in Urdu. */
    fun hook(i: Int, rtl: Boolean): Pair<Float, Float> {
        val x = (i % COLUMNS - (COLUMNS - 1) / 2f) * across
        return middle + (if (rtl) -x else x) to cord(i / COLUMNS, x)
    }

    /** How far down cord [row] is at [x] from its middle. */
    fun cord(row: Int, x: Float) = top + height / 2 - down * rows / 2 + row * down + (.03f + .15f * (1 - (x / (across * 3.4f)).let { it * it })) * scale

    companion object { const val COLUMNS = 6 }
}

/**
 * A month's lanterns on their cords in the night, one for each day: lit for a fast kept. They hang
 * as real ones do, and swing when the phone is leaned or one of them is touched. The same scene as
 * the iOS app's.
 */
internal class LanternStage(context: Context) : GlStage(context, "lanterns") {
    private companion object {
        const val MOST = 30
        /** Half the height seen, in degrees. */
        val SLOPE = tan(Math.toRadians(12.0)).toFloat()
    }

    private class Hung {
        var state = LanternState(LanternState.Kind.ToCome, false)
        /** How brightly it burns, how near it is (not yet to come), and how far it stands out. */
        var burn = 0f
        var near = 0f
        var out = 0f
        var wait = 0f
        var age = 9f
        /** Aside and away. */
        val swing = FloatArray(2)
        val speed = FloatArray(2)
    }

    /** Called on the main thread: a lantern has caught light, or gone out. */
    var onLight: (Boolean) -> Unit = {}

    private lateinit var look: Program
    private lateinit var flat: Program
    private lateinit var number: Program
    private lateinit var lantern: Mesh
    private lateinit var sheet: Mesh
    private lateinit var sky: Mesh
    private lateinit var light: RoomLight
    private var room = 0
    private var dark = 0
    private var flame = 0
    private var numbers = 0
    private var night = 0
    private var cords = emptyList<Mesh>()

    private val hung = List(MOST) { Hung() }
    private var count = 0
    private var place: LanternPlace? = null
    private var wide = 411f
    private var high = 800f
    private var ground = 0f
    private var rtl = false
    private var lively = false
    private var clock = 0f
    private var unseen = 0f
    private val drawn = FloatArray(2)
    /** The lantern being looked at closely, for how long still, and how near the eye is. */
    private var looked = 0
    private var looking = 0f
    private var zoom = 0f
    private var zoomSpeed = 0f

    override fun make() {
        look = Program(LANTERN_VERTEX, LANTERN_FRAGMENT)
        flat = Program(PICTURE_VERTEX, PICTURE_FRAGMENT)
        number = Program(NUMBER_VERTEX, NUMBER_FRAGMENT)
        lantern = LanternShape.mesh()
        sheet = LanternShape.sheet(.5f, .25f)
        sky = LanternShape.sheet(1f, 1f)
        light = app.assets.open("slabs/room.hdr").use(::RoomLight)
        room = light.texture()
        dark = texture(LanternShape.pane(lit = false))
        flame = texture(LanternShape.pane(lit = true))
        numbers = texture(LanternShape.numbers(), color = false)
    }

    // ---------- What the screen asks for ----------

    /** The screen's size, where the lanterns hang on it and where the ground is, in dp. */
    fun fit(wide: Float, high: Float, place: LanternPlace, ground: Float, rtl: Boolean) = tell {
        if (night == 0 || wide != this.wide || high != this.high || ground != this.ground) {
            if (night != 0) glDeleteTextures(1, intArrayOf(night), 0)
            val w = min(720f, wide * 2).toInt()
            val unit = w / wide
            night = texture(LanternShape.night(w, (high * unit).toInt(), ground * unit, unit), color = false)
        }
        this.wide = wide
        this.high = high
        this.ground = ground
        this.place = place
        this.rtl = rtl
        cords.forEach(Mesh::free)
        val half = place.width / 2 + 160
        cords = List(place.rows) { row ->
            LanternShape.cord(List(57) { k -> (-half + 2 * half * k / 56).let { x -> world(place.left + place.width / 2 + x, place.cord(row, x)) } })
        }
        dirty = true
    }

    private fun world(x: Float, y: Float) = place!!.scale.let { (x - wide / 2) / it to (high / 2 - y) / it }

    /**
     * Shows [its], a lantern each. At first they are simply there; after that what changes catches
     * light or goes out, one after another if [wave].
     */
    fun show(its: List<LanternState>, wave: Boolean, moving: Boolean) = tell {
        var late = 0f
        its.forEachIndexed { i, state ->
            val h = hung[i]
            val changed = state.kind != h.state.kind
            h.state = state
            if (count == 0 || !moving) {
                h.burn = if (state.kind == LanternState.Kind.Lit) 1f else 0f
                h.near = if (state.kind == LanternState.Kind.ToCome) 0f else 1f
                h.out = if (state.chosen) 1f else 0f
            } else if (changed && wave) {
                h.wait = late
                late += .035f
            }
        }
        count = its.size
        dirty = true
    }

    /** Leans in to lantern [i] while it catches light. */
    fun lookAt(i: Int) = tell { looked = i; looking = 1.25f }

    /** Lantern [i] is touched. */
    fun nudge(i: Int, hard: Float = 1f) = tell { hung[i].speed[0] += 1.5f * hard; hung[i].speed[1] += 1.1f * hard }

    override fun lively(on: Boolean) {
        super.lively(on)
        tell { lively = on }
    }

    // ---------- Every frame ----------

    override fun move(dt: Float): Boolean {
        if (place == null || count == 0) return false
        clock += dt
        var busy = dirty || looking > 0 || zoom != 0f || abs(lean[0] - drawn[0]) + abs(lean[1] - drawn[1]) > .0006f
        for (i in 0 until count) busy = move(hung[i], i, dt) || busy
        if (looking > 0) looking -= dt
        // A spring that never passes its end.
        val to = if (looking > 0) 1f else 0f
        val w = (2 * Math.PI / .75).toFloat()
        val off = zoom - to
        val push = (zoomSpeed + w * off) * dt
        val fade = exp(-w * dt)
        zoom = to + (off + push) * fade
        zoomSpeed = (zoomSpeed - w * push) * fade
        if (abs(zoom - to) < .0005f && abs(zoomSpeed) < .005f) { zoom = to; zoomSpeed = 0f }
        // With only a breath of air on them a picture now and then will do.
        unseen += dt
        if (busy || (lively && unseen > .03f)) { unseen = 0f; paint() }
        return busy || lively
    }

    /** Whether it moves by more than the air. */
    private fun move(h: Hung, i: Int, dt: Float): Boolean {
        val lit = h.state.kind == LanternState.Kind.Lit
        if (h.wait > 0) h.wait -= dt else {
            if (lit && h.burn < .02f && h.age > 1) {
                h.age = 0f
                h.speed[0] += .9f
                h.speed[1] += .7f
                main.post { onLight(true) }
            } else if (!lit && h.burn > .98f) {
                h.age = 9f
                h.speed[0] -= .5f
                h.speed[1] += .4f
                main.post { onLight(false) }
            }
            h.burn = h.burn.toward(if (lit) 1f else 0f, dt * if (lit) 7 else 9)
            h.near = h.near.toward(if (h.state.kind == LanternState.Kind.ToCome) 0f else 1f, dt * 8)
        }
        h.age += dt
        h.out = h.out.toward(if (h.state.chosen) 1f else 0f, dt * 10)
        // A pendulum: it hangs the way the phone is leaned, with a breath of air on it.
        val w = 6.1f + i % 5 * .23f
        val air = if (lively) .016f * sin(clock * .9f + i * .8f) else 0f
        for (k in 0..1) {
            val to = if (k == 0) lean[0] * .85f + air else lean[1] * .5f
            h.speed[k] += (-(h.swing[k] - to) * w * w - h.speed[k] * .95f) * dt
            h.swing[k] = (h.swing[k] + h.speed[k] * dt).coerceIn(-.6f, .6f)
            if (!lively && abs(h.speed[k]) < .004f && abs(h.swing[k] - to) < .001f) { h.speed[k] = 0f; h.swing[k] = to }
        }
        return h.wait > 0 || h.age < .9f || h.burn % 1 != 0f || h.near % 1 != 0f || h.out % 1 != 0f || abs(h.speed[0]) + abs(h.speed[1]) > if (lively) .035f else 0f
    }

    private fun Float.toward(to: Float, by: Float) = (this + (to - this) * min(1f, by)).let { if (abs(to - it) < .005f) to else it }
    private fun smooth(x: Float) = x.coerceIn(0f, 1f).let { it * it * (3 - 2 * it) }

    private val view = FloatArray(16)
    private val lens = FloatArray(16)
    private val both = FloatArray(16)
    private val hooks = FloatArray(MOST * 4)
    private val swings = FloatArray(MOST * 4)
    private val marks = FloatArray(MOST * 4)

    override fun draw() {
        val place = place ?: return
        lean.copyInto(drawn)
        for (i in 0 until count) {
            val h = hung[i]
            val (x, y) = place.hook(i, rtl).let { world(it.first, it.second) }
            floatArrayOf(x, y, 1 + .1f * smooth(h.out), h.near).copyInto(hooks, i * 4)
            // A flame jumps as it catches, then burns evenly.
            val jump = if (h.age < .9f) 1 + .16f * exp(-h.age * 4) * sin(h.age * 31) else if (lively) 1 + .025f * sin(clock * 2.1f + i * 1.7f) else 1f
            floatArrayOf(h.swing[1], h.swing[0], h.burn * jump).copyInto(swings, i * 4)
            floatArrayOf(.55f + .4f * h.near, h.out).copyInto(marks, i * 4)
        }

        val far = high / place.scale / (2 * SLOPE)
        val z = smooth(zoom)
        var x = 0f
        var y = 0f
        var from = far
        if (z > 0) {
            // It comes to the middle of the night over the card, three times as near.
            val near = far * .36f
            x = hooks[looked * 4] * z
            y = (hooks[looked * 4 + 1] - .5f - (high / 2 - place.top - place.height / 2) / high * 2 * near * SLOPE) * z
            from = far + (near - far) * z
        }
        val eye = floatArrayOf(x + lean[0] * .5f, y, from)
        Matrix.setLookAtM(view, 0, eye[0], eye[1], eye[2], x, y, 0f, 0f, 1f, 0f)
        Matrix.perspectiveM(lens, 0, 24f, width / height.toFloat(), .5f, 80f)
        Matrix.multiplyMM(both, 0, lens, 0, view, 0)
        glViewport(0, 0, width, height)
        glClear(GL_COLOR_BUFFER_BIT or GL_DEPTH_BUFFER_BIT)
        glEnable(GL_DEPTH_TEST)
        glDisable(GL_BLEND)

        glUseProgram(look.id)
        glUniformMatrix4fv(look["view"], 1, false, both, 0)
        glUniform4fv(look["hooks"], count, hooks, 0)
        glUniform4fv(look["swings"], count, swings, 0)
        glUniform3f(look["eye"], eye[0], eye[1], eye[2])
        glUniform3fv(look["soft"], 9, light.soft, 0)
        glUniform1f(look["roomLight"], 1.1f)
        listOf("dark" to dark, "flame" to flame, "room" to room).forEachIndexed { i, (name, id) -> glUniform1i(look[name], i); bind(i, id) }
        lantern.draw(count)

        glUseProgram(flat.id)
        glUniform1i(flat["picture"], 0)
        bind(0, night)
        glUniformMatrix4fv(flat["view"], 1, false, both, 0)
        glUniform3f(flat["shift"], 0f, 0f, 0f)
        glUniform4f(flat["tint"], .5f, .42f, .32f, 1f)
        cords.forEach(Mesh::draw)
        // The sky is four measures behind and a little larger than is seen; it goes half the way with the eye, so its edge never is.
        val tall = 2 * (far + 4) * SLOPE * 1.12f
        val larger = FloatArray(16)
        Matrix.translateM(larger, 0, both, 0, x * .5f, y * .5f, -4f)
        Matrix.scaleM(larger, 0, tall * wide / high, tall, 1f)
        glUniformMatrix4fv(flat["view"], 1, false, larger, 0)
        glUniform4f(flat["tint"], 0f, 0f, 0f, 0f)
        sky.draw()

        glUseProgram(number.id)
        glEnable(GL_BLEND)
        glBlendFunc(GL_ONE, GL_ONE_MINUS_SRC_ALPHA)
        glDepthMask(false)
        bind(0, numbers)
        glUniform1i(number["picture"], 0)
        glUniformMatrix4fv(number["view"], 1, false, both, 0)
        glUniform4fv(number["hooks"], count, hooks, 0)
        glUniform4fv(number["marks"], count, marks, 0)
        sheet.draw(count)
        glDepthMask(true)
    }

    init { begin() }
}
