package com.satechdev.rafeeqapp.screens.duas

import android.content.Context
import android.graphics.BitmapFactory
import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import kotlin.math.pow
import kotlin.math.roundToInt
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/*
 * The house of duas. Its pictures were all taken by one camera without perspective, so going into a
 * room is only a matter of moving and enlarging them: the room's own picture then lies exactly on
 * the house's. Places are in the units the house was built in, from the middle of its picture, up
 * being more. The same measures are in the iOS app.
 */

/** A picture of the house: where its middle is, and how wide it is. */
internal class HouseView(val x: Float, val y: Float, val wide: Float, private val picture: String) {
    fun picture(dark: Boolean) = "$picture${if (dark) "_night" else "_day"}"
}

internal object DuaHouse {
    /** How much of the house's picture a phone is wide, and how tall the house is with air around it. */
    const val WIDE = 5.75f
    const val TALL = 6.9f
    const val MIDDLE = -.08f
    /** A room's picture is this much taller than it is wide. */
    const val ROOM_TALL = 1080f / 1170f

    val whole = HouseView(0f, 0f, 9.008f, "house")
    val car = HouseView(.7699f, -2.7953f, 2.0125f, "car")
    val door = HouseView(-.9251f, -1.6859f, .8f, "door")
    /** From shut to open. */
    const val DOORS = 8

    /** By a part's scene. */
    val rooms = mapOf(
        "home" to HouseView(-.8206f, -1.6669f, 1.95f, "home"),
        "food" to HouseView(1.0523f, -1.8204f, 1.95f, "food"),
        "wudu" to HouseView(-.8206f, -.19f, 1.95f, "wudu"),
        "knowledge" to HouseView(1.0523f, -.3435f, 1.95f, "knowledge"),
        "sleep" to HouseView(-.8206f, 1.2869f, 1.95f, "sleep"),
        "prayer" to HouseView(1.0523f, 1.1334f, 1.95f, "prayer"),
        "roof" to HouseView(.0193f, 2.5043f, 3.6f, "roof"),
        "travel" to HouseView(.7699f, -2.6333f, 2.2f, "travel"),
        "garden" to HouseView(-2.2977f, -.9265f, 2.6f, "garden"),
    )

    /** Where the names of the rooms stand, by part. */
    val labels = mapOf(
        "sleep" to Offset(-1.135f, .99f), "prayer" to Offset(.84f, .93f), "wudu" to Offset(-1.135f, -.51f), "knowledge" to Offset(.87f, -.63f),
        "home" to Offset(-1.135f, -2.07f), "food" to Offset(.87f, -2.16f), "travel" to Offset(.74f, -3.25f), "rain" to Offset(.07f, 2.76f),
    )

    /** The ground the house's picture ends in. */
    fun ground(dark: Boolean) = if (dark) Color(0xFF263C46) else Color(0xFFCFD5C3)
}

/** Where the house is on the screen: [scale] pixels to a unit, its middle at ([x], [y]). */
internal class HousePlace(val scale: Float, val x: Float, val y: Float) {
    fun at(p: Offset) = Offset(x + p.x * scale, y - p.y * scale)

    /** On the way to [to], [part] of it gone: straight towards one point, as a camera would. */
    fun towards(to: HousePlace, part: Float): HousePlace {
        if (part <= 0f) return this
        val s = scale * (to.scale / scale).pow(part)
        val k = if (to.scale == scale) part else (s - scale) / (to.scale - scale)
        return HousePlace(s, x + (to.x - x) * k, y + (to.y - y) * k)
    }

    companion object {
        /** [view] with its middle at ([x], [y]). */
        fun on(view: Offset, scale: Float, x: Float, y: Float) = HousePlace(scale, x - view.x * scale, y + view.y * scale)
    }
}

internal suspend fun housePicture(context: Context, name: String): ImageBitmap = withContext(Dispatchers.Default) {
    context.assets.open("duas/$name.webp").use(BitmapFactory::decodeStream).asImageBitmap().apply { prepareToDraw() }
}

/** The pictures of a theme: the house and its car at once, a room's when it is gone into. */
internal class HousePictures(private val context: Context, private val dark: Boolean) {
    var house by mutableStateOf<ImageBitmap?>(null); private set
    var car by mutableStateOf<ImageBitmap?>(null); private set
    var room by mutableStateOf<Pair<String, ImageBitmap>?>(null); private set
    var door by mutableStateOf<List<ImageBitmap>>(emptyList()); private set

    suspend fun load() {
        car = housePicture(context, DuaHouse.car.picture(dark))
        house = housePicture(context, DuaHouse.whole.picture(dark))
    }

    suspend fun enter(scene: String) {
        if (room?.first != scene) room = scene to housePicture(context, DuaHouse.rooms.getValue(scene).picture(dark))
        if (scene == "home" && door.isEmpty()) door = List(DuaHouse.DOORS) { housePicture(context, "${DuaHouse.door.picture(dark)}_$it") }
    }
}

private fun DrawScope.draw(view: HouseView, picture: ImageBitmap, place: HousePlace, alpha: Float = 1f, by: Offset = Offset.Zero) {
    val k = view.wide * place.scale / picture.width
    val w = picture.width * k
    val h = picture.height * k
    val middle = place.at(Offset(view.x, view.y) + by)
    val left = middle.x - w / 2
    val top = middle.y - h / 2
    // To whole pixels only when it stands still would show as a shiver: it is moved by parts of one.
    drawContext.transform.translate(left, top)
    drawContext.transform.scale(k, k, Offset.Zero)
    drawImage(picture, srcOffset = IntOffset.Zero, srcSize = IntSize(picture.width, picture.height), dstSize = IntSize(picture.width, picture.height), alpha = alpha, filterQuality = FilterQuality.Medium)
    drawContext.transform.scale(1 / k, 1 / k, Offset.Zero)
    drawContext.transform.translate(-left, -top)
}

/**
 * The house as the camera sees it. [near] is how far it has gone into the room of [scene], [drive]
 * how far the car has come, [open] how far the front door is open; all are read only while drawing.
 */
@Composable
internal fun House(pictures: HousePictures, scene: String?, from: HousePlace, to: HousePlace?, near: () -> Float, drive: () -> Float, open: () -> Float, shown: () -> Float, modifier: Modifier = Modifier) {
    Canvas(modifier) {
        val house = pictures.house ?: return@Canvas
        val p = near()
        val place = if (to == null) from else from.towards(to, p)
        draw(DuaHouse.whole, house, place, shown())
        // A metre of the street goes a little down the screen as well.
        val away = (1 - drive()) * -5.6f
        pictures.car?.let { draw(DuaHouse.car, it, place, shown(), Offset(away * .9654f, away * -.0791f)) }
        val (name, picture) = pictures.room ?: return@Canvas
        if (name != scene || p <= 0f) return@Canvas
        val clear = ((p - .3f) / .5f).coerceIn(0f, 1f).let { it * it * (3 - 2 * it) }
        if (clear <= 0f) return@Canvas
        draw(DuaHouse.rooms.getValue(name), picture, place, clear)
        if (name == "home" && pictures.door.isNotEmpty() && open() > 0f) {
            val at = open() * (pictures.door.size - 1)
            val frame = at.toInt().coerceAtMost(pictures.door.size - 2)
            draw(DuaHouse.door, pictures.door[frame], place, clear)
            draw(DuaHouse.door, pictures.door[frame + 1], place, clear * (at - frame))
        }
    }
}

private class Drop(val x: Float, val start: Float, val speed: Float, val long: Float, val clear: Float)

/** Rain over the roof. */
@Composable
internal fun Rain(strength: () -> Float, dark: Boolean, modifier: Modifier = Modifier) {
    val drops = remember { kotlin.random.Random(7).let { r -> List(70) { Drop(r.nextFloat() * 1.2f, r.nextFloat(), .8f + r.nextFloat() * .7f, .05f + r.nextFloat() * .05f, .25f + r.nextFloat() * .5f) } } }
    var time by remember { mutableFloatStateOf(0f) }
    LaunchedEffect(Unit) {
        val begun = withFrameNanos { it }
        while (true) withFrameNanos { time = (it - begun) / 1e9f }
    }
    val color = if (dark) Color(0xFFBFD6E6) else Color(0xFF5E8796)
    Canvas(modifier) {
        val all = strength()
        if (all <= 0f) return@Canvas
        for (d in drops) {
            val y = ((d.start + time * d.speed) % 1f) * 1.2f - .1f
            val x = (d.x - y * .12f) * size.width
            drawLine(color, Offset(x, y * size.height), Offset(x - d.long * .12f * size.width, (y + d.long) * size.height), 1.3f * density, StrokeCap.Round, alpha = d.clear * all)
        }
    }
}

@Composable
internal fun rememberHouse(dark: Boolean): HousePictures {
    val context = LocalContext.current
    val pictures = remember(dark) { HousePictures(context, dark) }
    LaunchedEffect(pictures) { pictures.load() }
    return pictures
}
