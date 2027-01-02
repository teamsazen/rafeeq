package com.satechdev.rafeeqapp.screens.mushaf

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.hardware.display.DisplayManager
import android.opengl.GLES30.*
import android.opengl.Matrix
import android.view.Display
import com.satechdev.rafeeqapp.data.quran.SixteenLineQuran
import com.satechdev.rafeeqapp.screens.gl.GlStage
import com.satechdev.rafeeqapp.screens.gl.Mesh
import com.satechdev.rafeeqapp.screens.gl.Program
import com.satechdev.rafeeqapp.screens.gl.RoomLight
import com.satechdev.rafeeqapp.screens.gl.ShadowMap
import com.satechdev.rafeeqapp.screens.gl.sharpen
import com.satechdev.rafeeqapp.screens.gl.texture
import java.nio.ByteBuffer
import java.util.concurrent.ConcurrentLinkedQueue
import java.util.concurrent.Executors
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.atan
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.math.tan

/**
 * The Mushaf open on its stand, by a latticed window. Finishing a juz turns its pages, one leaf
 * after another, and lays the marker where the next one starts. The same scene as the iOS app's.
 */
internal class MushafStage(context: Context) : GlStage(context, "mushaf") {
    /** When each thing happens as a juz is turned, in seconds from its start. */
    object Beat {
        const val WORDS = 5.7
        const val WORDS_GONE = 7.2
        const val END = 8.8
    }

    private companion object {
        /** How many pixels across it is drawn: a page lying still to be read, and all that moves. */
        const val STILL = 1440
        const val MOVING = 1080
        const val LEAST = 760
        const val WINDOW = 1792
        const val LAMP = 1024
        const val SPECKS = 260
        /** The pages that flash by are drawn smaller. */
        const val SOFT = .62f
        const val RIBBON = 90
        fun odd(page: Int) = if (page % 2 == 1) page else page - 1
    }

    /** Called on the main thread: a leaf lands (0 to 1, how hard); the marker is laid. */
    var onLeaf: (Float) -> Unit = {}
    var onMarker = {}
    /** The pages of a juz begin to turn: they had to be drawn first. */
    var onRun = {}

    private lateinit var look: Program
    private lateinit var cast: Program
    private lateinit var specks: Program
    private lateinit var light: RoomLight
    private lateinit var sunShadow: ShadowMap
    private lateinit var lampShadow: ShadowMap
    private val sunView = FloatArray(16)
    private val lampView = FloatArray(16)
    private val sunAt = floatArrayOf(-4.2f, 5.4f, -2.2f)
    private val lampAt = floatArrayOf(1.6f, 5f, 2.6f)
    private var room = 0
    private var window = 0

    /** A thing that stays as it is: its shape, its picture and grain, and how rough, metallic and deep they are. */
    private class Solid(val mesh: Mesh, val picture: Int, val bumps: Int, val rough: Float, val metal: Float, val depth: Float)
    private val solids = ArrayList<Solid>()
    private var gilt = 0
    private var giltGrain = 0
    private lateinit var ribbon: Mesh
    private val ribbonPoints = FloatArray(3 * (RIBBON + 1) * 9)

    /** 0: the whole book on its stand; 1: a page to read. */
    private val zoom = Glide(0f)
    /** The page being read, between two while it turns. Even pages lie on the left. */
    private val place = Glide(1f)
    private var volume: Volume? = null
    private var lively = false
    private var clock = 0f
    /** Seconds since a juz began to turn, below zero when none is. */
    private var began = -1f
    private var landed = 0
    private var marked = false
    private var aired = false
    private var laid = Pair(-1f, -1f)
    private var recast = true
    private var dust = 0f
    private var dusty = false
    private var turning = 0f

    // ---------- Setting up ----------

    private fun image(name: String): Bitmap = app.assets.open("mushaf/$name.jpg").use { BitmapFactory.decodeStream(it) }

    override fun make() {
        look = Program(BOOK_VERTEX, BOOK_FRAGMENT)
        cast = Program(CAST_VERTEX, CAST_FRAGMENT)
        specks = Program(DUST_VERTEX, DUST_FRAGMENT)
        light = app.assets.open("mushaf/room.hdr").use(::RoomLight)
        room = light.texture()
        window = texture(image("window"))
        sunShadow = ShadowMap(WINDOW)
        lampShadow = ShadowMap(LAMP)
        from(sunAt, floatArrayOf(.1f, 0f, .35f), 40f, sunView)
        from(lampAt, floatArrayOf(0f, 0f, 0f), 60f, lampView)

        val grain = texture(image("wood_n"), color = false)
        val floor = Boxes()
        for (i in -6..6) floor.add(.52f, .05f, 9f, .006f, .7f, i * .523f, -.685f, ((i * 7 + 40) % 11) / 18f - 2)
        solids += Solid(floor.mesh(), texture(image("oak")), grain, .37f, 0f, .5f)
        val wood = Boxes()
        val leather = Boxes()
        val w = MushafShape.WIDTH
        val deep = 1.3f
        for (side in intArrayOf(-1, 1)) {
            val tilt = side * MushafShape.TILT
            wood.add(w + .14f, .045f, deep, .012f, 1.2f, side * (w + .14f) / 2, -.066f, 0f, tilt)
            wood.add(.03f, .075f, deep, .01f, 1.2f, side * (w + .125f), -.04f, 0f, tilt)
            leather.add(w + .05f, .022f, MushafShape.HEIGHT + .06f, .008f, 1.6f, side * (w + .05f) / 2, -.0234f, 0f, tilt)
            wood.add(.95f, .05f, deep, .012f, 1.2f, side * .44f, 0f, 0f, side * -.62f, drop = -.07f)
        }
        solids += Solid(wood.mesh(), texture(image("walnut")), grain, .4f, 0f, .5f)
        solids += Solid(leather.mesh(), texture(image("leather")), texture(image("leather_n"), color = false), .5f, 0f, .7f)
        gilt = texture(image("gilt"))
        giltGrain = texture(image("gilt_n"), color = false)
        ribbon = Mesh(ribbonPoints, sheetCorners(2, RIBBON, flipped = false))
    }

    private fun from(at: FloatArray, to: FloatArray, wide: Float, into: FloatArray) {
        val view = FloatArray(16)
        val lens = FloatArray(16)
        Matrix.setLookAtM(view, 0, at[0], at[1], at[2], to[0], to[1], to[2], 0f, 1f, 0f)
        Matrix.perspectiveM(lens, 0, wide, 1f, 2f, 12f)
        Matrix.multiplyMM(into, 0, lens, 0, view, 0)
    }

    /** Boxes of one stuff, whose grain runs along each side and keeps its size. */
    private class Boxes {
        private val points = ArrayList<Float>()
        private val corners = ArrayList<Short>()

        /** A box [w] by [h] and [l] deep at a place, then turned by [turn] about the gutter and let down by [drop]. */
        fun add(w: Float, h: Float, l: Float, round: Float, grain: Float, x: Float, y: Float, z: Float, turn: Float = 0f, drop: Float = 0f) {
            val from = points.size
            val s = abs(x * 3.7f) % 1
            val t = abs(x * 7.3f + z) % 1
            Mesh.roundedBox(w, h, l, round, points, corners) { side, p ->
                val a = if (side < 4) w else l
                val c = if (side == 2 || side == 3) l else h
                val u = (if (side < 4) p[0] else p[2]) + a / 2
                val v = (if (side == 2 || side == 3) p[2] else -p[1]) + c / 2
                if (c > a) s - v * grain to t + u * grain else s + u * grain to t + v * grain
            }
            for (k in from until points.size step 9) {
                val px = points[k] + x
                val py = points[k + 1] + y
                points[k] = px * cos(turn) - py * sin(turn)
                points[k + 1] = px * sin(turn) + py * cos(turn) + drop
                points[k + 2] += z
                val nx = points[k + 3]
                val ny = points[k + 4]
                points[k + 3] = nx * cos(turn) - ny * sin(turn)
                points[k + 4] = nx * sin(turn) + ny * cos(turn)
            }
        }

        fun mesh() = Mesh(points.toFloatArray(), corners.toShortArray())
    }

    // ---------- The pages ----------

    /** A page's pictures: its colours and where its gold is. */
    private class Picture(val color: Int, val gold: Int, val scale: Float)

    /** A picture on its way in, a band at a time so that no frame waits for it. */
    private class Sent(val wide: Int, val high: Int, val color: Boolean, val bytes: ByteBuffer, val row: Int) { var id = 0; var done = 0 }
    private class Coming(val page: Int, val scale: Float, val color: Sent, val gold: Sent)

    private val pictures = HashMap<Int, Picture>()
    private val asked = HashMap<Int, Float>()
    private val coming = ArrayDeque<Coming>()
    private val drawing = Executors.newFixedThreadPool(3)
    private val spare = ConcurrentLinkedQueue<ByteBuffer>()
    private var paint: MushafPaint? = null

    private fun sent(its: Bitmap, color: Boolean): Sent {
        val bytes = generateSequence { spare.poll() }.take(4).firstOrNull { it.capacity() == its.byteCount } ?: ByteBuffer.allocateDirect(its.byteCount)
        bytes.clear()
        its.copyPixelsToBuffer(bytes)
        bytes.rewind()
        return Sent(its.width, its.height, color, bytes, its.rowBytes / if (color) 4 else 1).also { _ -> its.recycle() }
    }

    /** Sends a band of [its]; whether all of it is there. */
    private fun send(its: Sent, most: Int): Boolean {
        if (its.id == 0) {
            its.id = IntArray(1).also { glGenTextures(1, it, 0) }[0]
            glBindTexture(GL_TEXTURE_2D, its.id)
            glTexStorage2D(GL_TEXTURE_2D, 1 + (Math.log(max(its.wide, its.high).toDouble()) / Math.log(2.0)).toInt(), if (its.color) GL_SRGB8_ALPHA8 else GL_R8, its.wide, its.high)
            glTexParameteri(GL_TEXTURE_2D, GL_TEXTURE_MIN_FILTER, GL_LINEAR_MIPMAP_LINEAR)
            glTexParameteri(GL_TEXTURE_2D, GL_TEXTURE_WRAP_S, GL_CLAMP_TO_EDGE)
            glTexParameteri(GL_TEXTURE_2D, GL_TEXTURE_WRAP_T, GL_CLAMP_TO_EDGE)
            sharpen()
        }
        glBindTexture(GL_TEXTURE_2D, its.id)
        val rows = min(its.high - its.done, most / its.wide)
        val each = if (its.color) 4 else 1
        its.bytes.position(its.done * its.row * each)
        glPixelStorei(GL_UNPACK_ALIGNMENT, 1)
        glPixelStorei(GL_UNPACK_ROW_LENGTH, its.row)
        glTexSubImage2D(GL_TEXTURE_2D, 0, 0, its.done, its.wide, rows, if (its.color) GL_RGBA else GL_RED, GL_UNSIGNED_BYTE, its.bytes)
        glPixelStorei(GL_UNPACK_ROW_LENGTH, 0)
        glPixelStorei(GL_UNPACK_ALIGNMENT, 4)
        its.done += rows
        if (its.done < its.high) return false
        glGenerateMipmap(GL_TEXTURE_2D)
        spare += its.bytes
        return true
    }

    private fun free(its: Picture) = glDeleteTextures(2, intArrayOf(its.color, its.gold), 0)

    /** What is asked to be opened, once all its pages are there. */
    private class Plan(val base: Int, val under: Pair<Int, Int>, val leaves: List<Pair<Int, Int>>, val scales: Map<Int, Float>, val starts: FloatArray? = null, val lasts: FloatArray? = null, val arrive: Int? = null)
    private var plan: Plan? = null

    /** Leaves that can be turned, each its left and its right page, and the open pages under them. */
    private inner class Volume(val plan: Plan) {
        val read = plan.base / (548f)
        val leaves = plan.leaves.map { sheet(true) to sheet(false) }
        val under = sheet(true) to sheet(false)
        val bent = FloatArray(leaves.size) { -1f }
        var flat = -1f
        /** The gilded edges of the pages over each cover: the two ends, and the side. */
        val edges = listOf(true, false).flatMap { left -> listOf(1, -1, 0).map { Edge(left, it) } }

        private fun sheet(left: Boolean) = Mesh(FloatArray((LeafCurve.STEPS + 1) * 18), corners(left))
        private fun corners(left: Boolean) = ShortArray(LeafCurve.STEPS * 6) { i ->
            val a = i / 6 * 2
            (a + (if (left) intArrayOf(0, 2, 1, 2, 3, 1) else intArrayOf(0, 1, 2, 2, 1, 3))[i % 6]).toShort()
        }

        fun free() {
            leaves.forEach { it.first.free(); it.second.free() }
            under.first.free()
            under.second.free()
            edges.forEach { it.mesh.free() }
        }
    }

    private class Edge(val left: Boolean, val end: Int) {
        private val across = if (end == 0) 1 else 28
        private val flipped = if (end == 0) !left else (end > 0) == left
        private val points = FloatArray((across + 1) * 2 * 9)
        val mesh = Mesh(points, sheetCorners(across, 1, flipped))

        fun bend(curve: LeafCurve) {
            val side = if (left) -1 else 1
            val t = MushafShape.TILT
            bentSheet(across, 1, flipped, points) { u, k, to ->
                val s = if (end == 0) 1f else u
                val x = min(s * LeafCurve.STEPS, LeafCurve.STEPS - .001f)
                val i = x.toInt()
                val px = lerp(curve.x[i], curve.x[i + 1], x - i)
                val py = lerp(curve.y[i], curve.y[i + 1], x - i)
                // Down to the cover.
                to[0] = lerp(px, side * cos(t) * s * MushafShape.WIDTH + side * sin(t) * .012f, k)
                to[1] = lerp(py, sin(t) * s * MushafShape.WIDTH - cos(t) * .012f, k)
                to[2] = if (end == 0) (u - .5f) * MushafShape.HEIGHT else end * (MushafShape.HEIGHT / 2 - .001f)
            }
            mesh.bend(points)
        }
    }

    /** As finely as the screen shows a page that fills it. */
    private val sharp get() = (app.resources.displayMetrics.run { min(min(widthPixels, heightPixels), STILL) } * 1.11f / MushafPaint.WIDTH).coerceIn(.8f, 1.5f)

    /** Opens the book so that [page] can be turned either way; [arrive] also goes to it. */
    fun open(page: Int, quran: SixteenLineQuran, arrive: Boolean) = tell {
        ready(quran)
        val r = odd(page)
        val pages = (r - 2..r + 3).associateWith { sharp }
        // One that was to be gone to is not forgotten for the next.
        val to = if (arrive) page else plan?.arrive?.let { page }
        want(Plan(r, r + 3 to r - 2, listOf(r - 1 to r, r + 1 to r + 2), pages, arrive = to))
    }

    /** Turns from where the book is open to [page] as the whole of a juz goes by, then opens there. */
    fun run(from: Int, page: Int, quran: SixteenLineQuran) = tell {
        ready(quran)
        val r = odd(from)
        val to = odd(page)
        val turns = (to - r) / 2
        if (turns <= 0) return@tell start()
        // Ten leaves at most, spread over the pages gone by.
        val count = min(10, turns)
        val steps = (0..count).map { r + 2 * (it * turns / count.toFloat()).roundToInt() }
        val leaves = (0 until count).map { steps[it] + 1 to steps[it + 1] }
        // Slowly at first, then faster, then slowly again.
        val gaps = (1 until max(2, count)).map { .17f + .36f * abs(2f * it / count - 1).pow(2.2f) }
        val span = 2.35f * min(1f, count / 6f)
        var at = 1.9f + 2.35f - span
        val starts = FloatArray(count)
        val lasts = FloatArray(count)
        for (k in 0 until count) {
            starts[k] = at
            val x = if (count > 1) k / (count - 1f) else 0f
            lasts[k] = .72f + .4f * (2 * x - 1).pow(2)
            if (k < gaps.size) at += gaps[k] * span / gaps.sum()
        }
        val scales = HashMap<Int, Float>()
        leaves.forEachIndexed { k, (front, back) ->
            scales[front] = if (count <= 2 || k == 0) sharp else SOFT
            scales[back] = if (count <= 2 || k == count - 1) sharp else SOFT
        }
        scales[r] = sharp
        scales[to + 1] = sharp
        want(Plan(r, to + 1 to r, leaves, scales, starts, lasts))
    }

    private fun ready(quran: SixteenLineQuran) { if (paint == null) paint = MushafPaint(app, quran, image("paper")) }

    private fun want(its: Plan) {
        plan = its
        val paint = paint ?: return
        for ((page, scale) in its.scales) {
            if ((pictures[page]?.scale ?: 0f) >= scale || (asked[page] ?: 0f) >= scale || drawing.isShutdown) continue
            asked[page] = scale
            drawing.execute {
                val made = paint.page(page, scale).let { Coming(page, scale, sent(it.color, true), sent(it.gold, false)) }
                gl.post { if (open) { coming += made; wake() } }
            }
        }
    }

    /** Takes in what has been drawn, and opens the plan once it is whole. */
    private fun takeIn() {
        do {
            val its = coming.firstOrNull() ?: break
            val most = if (volume == null) Int.MAX_VALUE else 700_000
            if (send(its.color, most) && send(its.gold, Int.MAX_VALUE)) {
                coming.removeFirst()
                if (asked[its.page] == its.scale) asked.remove(its.page)
                // One under the eye is changed for a finer one with the next volume.
                pictures.put(its.page, Picture(its.color.id, its.gold.id, its.scale))?.let(::free)
            }
        } while (volume == null)
        val ready = plan ?: return
        if (ready.scales.any { (page, scale) -> (pictures[page]?.scale ?: 0f) < scale }) return
        plan = null
        volume?.free()
        volume = Volume(ready)
        pictures.keys.filter { it !in ready.scales }.forEach { pictures.remove(it)?.let(::free) }
        began = -1f
        ready.arrive?.let { place.settle(it.toFloat()) }
        if (ready.starts != null) start()
        recast = true
        dirty = true
    }

    private fun start() {
        began = 0f
        landed = 0
        marked = false
        main.post { onRun() }
    }

    // ---------- What the screen asks for ----------

    /** Leans in to read, or back to the whole book. */
    fun read(on: Boolean) = tell { zoom.target = if (on) 1f else 0f }
    /** Two fingers: [to] is where they have brought it. */
    fun pinch(to: Float) = tell { zoom.hold(to) }
    /** A finger on the page has brought it to [page], between two of them. */
    fun drag(page: Float) = tell { place.hold(page) }
    /** The finger lets go at [speed] pages a second; the page falls to [page]. */
    fun drop(page: Int, speed: Float) = tell { place.release(page.toFloat(), speed) }
    /** The book is finished: gold dust in the window's light. */
    fun rejoice(on: Boolean) = tell { dusty = on }

    override fun lively(on: Boolean) {
        super.lively(on)
        tell { lively = on }
    }

    override fun close() {
        drawing.shutdown()
        super.close()
    }

    // ---------- Every frame ----------

    override fun move(dt: Float): Boolean {
        takeIn()
        val volume = volume ?: return coming.isNotEmpty()
        val busy = dirty || coming.isNotEmpty() || zoom.moving || place.moving || began >= 0 || dust > 0 || dusty || zoom.value != seenZoom || place.value != seenPlace
        seenZoom = zoom.value
        seenPlace = place.value
        // To read, nothing moves; afar the eye goes a little round the book.
        val sways = zoom.value < 1 && lively
        if (!busy && !sways) {
            // Once the page lies still it is drawn as finely as the screen shows.
            if (zoom.value < 1 || rest > .15f) return false
            rest += dt
            if (rest > .15f) { resolve(STILL); paint() }
            return true
        }
        if (rest > 0) { rest = 0f; resolve(moving) } else ease(dt)
        clock += dt
        if (began >= 0) began += dt
        zoom.step(dt, .5f)
        place.step(dt, .42f)
        dust += ((if (dusty) 1f else 0f) - dust) * min(1f, dt * .9f)
        if (!dusty && dust < .01f) dust = 0f

        val flat = smooth(zoom.value.coerceIn(0f, 1f))
        turning = if (began >= 0) { run(volume, flat); 0f } else turn(volume, flat)
        lie(volume, flat)
        // The ribbon is lifted out of a turning leaf's way and laid in the new opening.
        val up = if (began < 0) part(turning, 0f, .4f) else part(began, 1.35f, 2.15f)
        val down = if (began < 0) part(turning, .6f, 1f) else part(began, 5f, 6.1f)
        if (laid != up to down || (up > 0 && down < 1)) { laid = up to down; strip(up, down) }
        if (began > 0 && down > .86f && !marked) { marked = true; main.post { onMarker() } }
        paint()
        return true
    }

    private var rest = 0f
    private var moving = MOVING
    /** How long the screen shows each picture. */
    private val beat = 1 / app.getSystemService(DisplayManager::class.java).getDisplay(Display.DEFAULT_DISPLAY).refreshRate.coerceIn(30f, 120f)
    private var pace = beat

    /** A phone that cannot keep up draws a little less finely while things move. */
    private fun ease(dt: Float) {
        // A single late picture, as when it opens, is not a slow phone.
        pace += (dt.coerceAtMost(beat * 2) - pace) * .03f
        if (coming.isNotEmpty() || pace < beat * 1.2f || moving <= LEAST) return
        moving = (moving * .87f).toInt().coerceAtLeast(LEAST)
        pace = beat
        resolve(moving)
    }

    private var seenZoom = -1f
    private var seenPlace = -1f

    /** How far the leaves are turned for the page between two that [place] is at. Gives how far the one in the air is, 0 if none. */
    private fun turn(v: Volume, flat: Float): Float {
        val q = place.value - v.plan.base
        val forward = (q - 1).coerceIn(0f, 1f)
        val back = 1 + q.coerceIn(-1f, 0f)
        bend(v, 0, back, flat)
        bend(v, 1, forward, flat)
        val air = if (forward > 0 && forward < 1) forward else if (back > 0 && back < 1) back else 0f
        if (air > 0) aired = true else if (aired) { aired = false; main.post { onLeaf(.5f) } }
        return air
    }

    private fun run(v: Volume, flat: Float) {
        val starts = v.plan.starts ?: return
        val lasts = v.plan.lasts ?: return
        var down = 0
        for (k in starts.indices) {
            val u = part(began, starts[k], starts[k] + lasts[k])
            if (u > .86f) down++
            bend(v, k, u, flat)
        }
        if (down > landed) {
            landed = down
            val hard = .35f + .3f * abs(2f * down / starts.size - 1)
            main.post { onLeaf(hard) }
        }
    }

    private val curve = LeafCurve()
    private val sheet = FloatArray((LeafCurve.STEPS + 1) * 18)

    private fun set(pages: Pair<Mesh, Mesh>, left: LeafCurve, right: LeafCurve) {
        left.page(true, sheet)
        pages.first.bend(sheet)
        right.page(false, sheet)
        pages.second.bend(sheet)
        recast = true
    }

    private fun bend(v: Volume, k: Int, u: Float, flat: Float) {
        if (u == v.bent[k] && v.flat == flat) return
        v.bent[k] = u
        // The edge is taken first; the rest of the leaf follows it.
        fun gone(s: Float) = smooth((u * 1.42f - .42f * (1 - s)).coerceIn(0f, 1f))
        val count = v.leaves.size
        MushafShape(v.read, flat).curve(curve, lerp((count - k).toFloat(), k + 1f, gone(.5f)) * .0011f) { gone(it) }
        set(v.leaves[k], curve, curve)
    }

    private val other = LeafCurve()

    /** The pages under the leaves, which flatten as they are read. */
    private fun lie(v: Volume, flat: Float) {
        if (v.flat == flat) return
        v.flat = flat
        val shape = MushafShape(v.read, flat)
        shape.curve(curve) { 0f }
        shape.curve(other) { 1f }
        set(v.under, curve, other)
        for (e in v.edges) e.bend(if (e.left) curve else other)
    }

    /** The ribbon, lying in the gutter and over the foot of the page, or lifted back out of the way. */
    private fun strip(up: Float, down: Float) {
        val n = RIBBON
        val h = MushafShape.HEIGHT
        val d = (h + .3f) / n
        val its = Array(n + 1) { FloatArray(3) }
        var y = .02f
        var z = -h / 2
        for (i in 0..n) {
            val s = i / n.toFloat()
            val lift = smooth((up * 1.5f - (1 - s) * .5f).coerceIn(0f, 1f)) * (1 - smooth((down * 1.5f - s * .5f).coerceIn(0f, 1f)))
            val on = 1 - min(1f, lift * 4)
            its[i][0] = -.012f + .012f * sin(i * d * 5) + lift * .1f * sin(i * d * 4 + clock * 5)
            its[i][1] = y
            its[i][2] = z
            val a = lift * 3.7f - on * min(1.15f, max(0f, z - h / 2 - .004f) * 26)
            y += sin(a) * d
            z += cos(a) * d
        }
        bentSheet(2, n, false, ribbonPoints) { u, v, to ->
            val x = v * n
            val i = min(x.toInt(), n - 1)
            for (q in 0..2) to[q] = lerp(its[i][q], its[i + 1][q], x - i)
            to[0] += (u - .5f) * .026f
            to[1] += .012f * abs(u - .5f)
        }
        ribbon.bend(ribbonPoints)
        recast = true
    }

    // ---------- The eye ----------

    private class View(val eye: FloatArray, val look: FloatArray, val up: FloatArray = floatArrayOf(0f, 1f, 0f)) {
        fun to(other: View, k: Float): View {
            fun mix(a: FloatArray, b: FloatArray) = FloatArray(3) { lerp(a[it], b[it], k) }
            return View(mix(eye, other.eye), mix(look, other.look), mix(up, other.up))
        }
    }

    private val home = View(floatArrayOf(0f, 3.35f, 3.5f), floatArrayOf(0f, -.1f, .62f))
    private val near = View(floatArrayOf(.25f, 3f, 2.5f), floatArrayOf(.02f, .05f, .04f))
    private val mark = View(floatArrayOf(-.42f, 2.55f, 1.35f), floatArrayOf(-.3f, .06f, 0f))

    private fun look(z: Float, wide: Float, high: Float): View {
        val t = max(began, 0f)
        var v = home.to(near, smooth(part(t, .8f, 3.7f))).to(mark, smooth(part(t, 2.9f, 6.1f))).to(home, smooth(part(t, 6.7f, 8.7f)))
        v.eye[0] += .05f * sin(clock * .7f) + lean[0] * 1.1f
        v.eye[1] += .02f * sin(clock * .9f)
        v.eye[2] -= lean[1] * .6f
        if (z > 0) {
            // Square to the page, as wide as the screen; going over to the facing one with [f].
            val n = place.value - floor(place.value / 2) * 2
            val f = if (n >= 1) n - 1 else 1 - n
            val far = max(.326f / wide, .5f / high)
            val tilt = MushafShape.TILT
            fun over(side: Int): View {
                val at = floatArrayOf(side * .372f * cos(tilt), .372f * sin(tilt), 0f)
                return View(floatArrayOf(at[0] - side * sin(tilt) * far, at[1] + cos(tilt) * far, 0f), at, floatArrayOf(0f, 0f, -1f))
            }
            v = v.to(over(-1).to(over(1), smoothLight(1 - f)), z)
        }
        return v
    }

    private val view = FloatArray(16)
    private val lens = FloatArray(16)
    private val both = FloatArray(16)

    override fun draw() {
        val v = volume ?: return
        val z = smooth(zoom.value.coerceIn(0f, 1f))
        glEnable(GL_DEPTH_TEST)
        glDisable(GL_BLEND)
        if (recast) {
            recast = false
            glUseProgram(cast.id)
            glDisable(GL_CULL_FACE)
            for ((map, from) in listOf(sunShadow to sunView, lampShadow to lampView)) map.draw {
                glUniformMatrix4fv(cast["view"], 1, false, from, 0)
                solids.forEach { it.mesh.draw() }
                v.leaves.forEach { it.first.draw() }
                v.under.first.draw()
                v.under.second.draw()
                v.edges.forEach { it.mesh.draw() }
                ribbon.draw()
            }
        }

        // The whole book on every screen; a taller one sees more of the floor.
        val aspect = width / height.toFloat()
        val wide = tan(9.9 * PI / 180).toFloat() * max(1f, aspect / .52f)
        val high = wide / aspect
        val its = look(z, wide, high)
        Matrix.setLookAtM(view, 0, its.eye[0], its.eye[1], its.eye[2], its.look[0], its.look[1], its.look[2], its.up[0], its.up[1], its.up[2])
        Matrix.perspectiveM(lens, 0, (atan(high) * 360 / PI).toFloat(), aspect, .8f, 16f)
        Matrix.multiplyMM(both, 0, lens, 0, view, 0)
        glViewport(0, 0, width, height)
        glClearColor(.003f, .002f, .0016f, 1f)
        glClear(GL_COLOR_BUFFER_BIT or GL_DEPTH_BUFFER_BIT)

        glUseProgram(look.id)
        glUniformMatrix4fv(look["view"], 1, false, both, 0)
        glUniformMatrix4fv(look["sunView"], 1, false, sunView, 0)
        glUniformMatrix4fv(look["lampView"], 1, false, lampView, 0)
        glUniform3f(look["eye"], its.eye[0], its.eye[1], its.eye[2])
        glUniform3fv(look["soft"], 9, light.soft, 0)
        glUniform1f(look["roomLight"], lerp(.27f, .42f, z))
        // To read by, the light is even: the window's shadows leave the page.
        val sun = lerp(SUN, .86f, z)
        glUniform3f(look["sunColor"], sun, sun * lerp(.76f, .966f, z), sun * lerp(.503f, .933f, z))
        glUniform3fv(look["sunAt"], 1, sunAt, 0)
        glUniform3fv(look["lampAt"], 1, lampAt, 0)
        glUniform3f(look["lampColor"], LAMP_LIGHT, LAMP_LIGHT * .83f, LAMP_LIGHT * .656f)
        glUniform1f(look["lattice"], 1 - .94f * z)
        glUniform1f(look["flatness"], z)
        glUniform1f(look["edge"], .85f * (1 - z))
        glUniform2f(look["screen"], width.toFloat(), height.toFloat())
        val w = part(began, 5.6f, 7f)
        val shine = sin(PI * w).toFloat()
        glUniform4f(look["gleam"], lerp(.5f, -1f, w), .62f, lerp(.5f, -.5f, w), .8f * shine * shine)
        listOf("picture", "bumps", "window", "room", "sunShadow", "lampShadow").forEachIndexed { i, name -> glUniform1i(look[name], i) }
        listOf(window, room, sunShadow.id, lampShadow.id).forEachIndexed { i, id -> bind(i + 2, id) }

        // The pages first: they hide the most.
        glUniform1i(look["kind"], 1)
        glEnable(GL_CULL_FACE)
        fun page(mesh: Mesh, n: Int) { pictures[n]?.let { bind(0, it.color); bind(1, it.gold); mesh.draw() } }
        v.leaves.forEachIndexed { k, (left, right) -> page(left, v.plan.leaves[k].first); page(right, v.plan.leaves[k].second) }
        page(v.under.first, v.plan.under.first)
        page(v.under.second, v.plan.under.second)
        glDisable(GL_CULL_FACE)
        glUniform1i(look["kind"], 0)
        bind(0, gilt)
        bind(1, giltGrain)
        glUniform3f(look["stuff"], .36f, .85f, .8f)
        v.edges.forEach { it.mesh.draw() }
        for (s in solids.asReversed()) {
            bind(0, s.picture)
            bind(1, s.bumps)
            glUniform3f(look["stuff"], s.rough, s.metal, s.depth)
            s.mesh.draw()
        }
        glUniform1i(look["kind"], 2)
        glUniform3f(look["stuff"], .42f, 0f, 0f)
        ribbon.draw()

        if (dust > 0) {
            glUseProgram(specks.id)
            glUniformMatrix4fv(specks["view"], 1, false, both, 0)
            glUniform1f(specks["clock"], clock)
            glUniform1f(specks["much"], dust)
            glUniform1f(specks["large"], .011f * height / high)
            glEnable(GL_BLEND)
            glBlendFunc(GL_ONE, GL_ONE)
            glDepthMask(false)
            glBindVertexArray(0)
            glDrawArrays(GL_POINTS, 0, SPECKS)
            glDepthMask(true)
            glDisable(GL_BLEND)
        }
    }

    init { begin() }
}

/** How strong the sun and the lamp over the book are. */
private const val SUN = 2.5f
private const val LAMP_LIGHT = .68f
