package com.satechdev.rafeeqapp.screens

import android.content.Context
import android.media.AudioAttributes
import android.os.Build
import android.os.VibrationAttributes
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import com.satechdev.rafeeqapp.data.tasbih.Tasbih
import java.util.concurrent.Executors

/**
 * The beads under the fingers: a small, dry click for each, a double one where a phrase ends and
 * three where the round does. Never a buzz. Felt with the phone's own touch feedback off too.
 */
internal class TasbihFeel(context: Context, private val on: () -> Boolean = { Tasbih.haptics }) {
    private val vibrator: Vibrator = if (Build.VERSION.SDK_INT >= 31) {
        context.getSystemService(VibratorManager::class.java).defaultVibrator
    } else {
        @Suppress("DEPRECATION")
        context.getSystemService(Context.VIBRATOR_SERVICE) as Vibrator
    }

    /** Handing a vibration to the system can take a whole frame, so the beads do not wait for it. */
    private val player = Executors.newSingleThreadExecutor()

    fun bead() = play(.6f)
    fun takenBack() = play(.35f)
    /** The bead comes up against the end: there is none to take back. */
    fun stop() = play(.2f)
    fun ended(round: Boolean) = if (round) play(.7f, .8f, .9f) else play(.7f, .8f)

    /** A slab of marble set down. */
    fun slab() = play(.9f)

    /** A lantern catching light, and one touched or gone out. */
    fun flame() = play(.7f)
    fun touch() = play(.35f)

    /** A page coming down, [hard] from 0 to 1, and the marker laid in the Mushaf. */
    fun leaf(hard: Float) = play(.2f + .5f * hard)
    fun marker() = play(.7f)

    fun close() = player.shutdown()

    private fun play(vararg clicks: Float) {
        if (!on() || !vibrator.hasVibrator()) return
        player.execute {
            val effect = effect(clicks) ?: return@execute
            if (Build.VERSION.SDK_INT >= 33) {
                vibrator.vibrate(effect, VibrationAttributes.createForUsage(VibrationAttributes.USAGE_MEDIA))
            } else {
                @Suppress("DEPRECATION")
                vibrator.vibrate(effect, AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_GAME).build())
            }
        }
    }

    private fun effect(clicks: FloatArray): VibrationEffect? {
        if (Build.VERSION.SDK_INT >= 30 && vibrator.areAllPrimitivesSupported(VibrationEffect.Composition.PRIMITIVE_CLICK)) {
            val all = VibrationEffect.startComposition()
            clicks.forEachIndexed { i, strength -> all.addPrimitive(VibrationEffect.Composition.PRIMITIVE_CLICK, strength, if (i == 0) 0 else 100) }
            return all.compose()
        }
        if (Build.VERSION.SDK_INT >= 29 && clicks.size == 1) return VibrationEffect.createPredefined(if (clicks[0] < .5f) VibrationEffect.EFFECT_TICK else VibrationEffect.EFFECT_CLICK)
        if (Build.VERSION.SDK_INT < 26) {
            // Before effects there was only a length.
            @Suppress("DEPRECATION")
            if (clicks.size == 1) vibrator.vibrate(12) else vibrator.vibrate(LongArray(clicks.size * 2) { if (it % 2 == 1) 16 else if (it == 0) 0 else 100 }, -1)
            return null
        }
        val times = LongArray(clicks.size * 2) { if (it % 2 == 1) 14 else if (it == 0) 0 else 100 }
        return VibrationEffect.createWaveform(times, IntArray(times.size) { if (it % 2 == 0) 0 else if (vibrator.hasAmplitudeControl()) (clicks[it / 2] * 200).toInt() else 255 }, -1)
    }
}
