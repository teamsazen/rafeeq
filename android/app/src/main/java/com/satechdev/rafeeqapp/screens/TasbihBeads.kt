package com.satechdev.rafeeqapp.screens

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import com.satechdev.rafeeqapp.data.tasbih.BeadStone
import java.util.concurrent.ConcurrentHashMap
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** A handful of beads cut from one stone, no two alike, and the shadow under them. */
internal class BeadSet(private val beads: List<ImageBitmap>, val shadow: ImageBitmap) {
    /** The bead at a place on the cord: always the same one. */
    operator fun get(index: Int) = beads[Math.floorMod(index * 7 + index / 5, beads.size)]
}

/** The stones opened so far: ready pictures, made by ios/scripts/beads.swift and shared with the iOS app. */
internal object BeadBox {
    private val sets = ConcurrentHashMap<BeadStone, BeadSet>()

    /** There at once: a stone not opened yet takes a few milliseconds. */
    fun of(context: Context, stone: BeadStone): BeadSet = sets[stone] ?: open(context, stone).also { sets[stone] = it }

    /** Opens the others meanwhile, so that changing the beads waits for nothing. */
    suspend fun openAll(context: Context) = withContext(Dispatchers.Default) { BeadStone.entries.forEach { of(context, it) } }

    /** Beads stand side by side in the picture, the shadow last. */
    private fun open(context: Context, stone: BeadStone): BeadSet {
        val row = context.assets.open("beads/${stone.id}.webp").use(BitmapFactory::decodeStream)
        val side = row.height
        val cells = List(row.width / side) { Bitmap.createBitmap(row, it * side, 0, side, side).asImageBitmap().apply { prepareToDraw() } }
        return BeadSet(cells.dropLast(1), cells.last())
    }
}
