package com.satechdev.rafeeqapp.screens

import android.content.Context
import android.media.AudioAttributes
import android.os.Build
import android.os.VibrationAttributes
import android.os.VibrationEffect
import android.os.VibrationEffect.Composition
import android.os.Vibrator
import com.satechdev.rafeeqapp.data.Haptics
import com.satechdev.rafeeqapp.screens.FilmTime.Touch

/**
 * What the film is felt as, with the best the phone's motor can do. The app's haptics are off until
 * turned on in Settings, which nobody has seen yet: this one time they are on, unless turned off
 * there. The phone's own setting for touch feedback is followed either way.
 */
internal class FilmTouch(context: Context) {
    private val motor: Vibrator? = context.getSystemService(Vibrator::class.java)
        ?.takeIf { it.hasVibrator() && Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && Haptics.onFirstRun }

    /** The phone can play a tick or a click as strong as asked. */
    private val fine = Build.VERSION.SDK_INT >= Build.VERSION_CODES.R &&
        motor?.areAllPrimitivesSupported(Composition.PRIMITIVE_TICK, Composition.PRIMITIVE_CLICK) == true

    fun play(cue: FilmTime.Cue) {
        val motor = motor ?: return
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        val effect = effect(motor, cue) ?: return
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            motor.vibrate(effect, VibrationAttributes.createForUsage(VibrationAttributes.USAGE_TOUCH))
        } else {
            @Suppress("DEPRECATION")
            motor.vibrate(effect, AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_ASSISTANCE_SONIFICATION).build())
        }
    }

    fun stop() { motor?.cancel() }

    private fun effect(motor: Vibrator, cue: FilmTime.Cue): VibrationEffect? {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return null
        val strength = cue.strength
        if (cue.touch == Touch.Writing) {
            // Rises as the letters come, and dies away with the last. A motor that knows only on and off would just buzz.
            if (!motor.hasAmplitudeControl()) return null
            val wave = IntArray(18) { (6 + 52 * hump(it / 17f) * strength).toInt() }
            return VibrationEffect.createWaveform(LongArray(wave.size) { 50 }, wave, -1)
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R && fine) {
            val made = VibrationEffect.startComposition()
            when (cue.touch) {
                Touch.Tick -> made.addPrimitive(Composition.PRIMITIVE_TICK, .6f * strength)
                Touch.Soft -> made.addPrimitive(Composition.PRIMITIVE_CLICK, .28f * strength)
                Touch.Tap -> made.addPrimitive(Composition.PRIMITIVE_CLICK, .6f * strength)
                else -> made.addPrimitive(Composition.PRIMITIVE_CLICK, strength).addPrimitive(Composition.PRIMITIVE_TICK, .5f, 60)
            }
            return made.compose()
        }
        if (motor.hasAmplitudeControl()) return when (cue.touch) {
            Touch.Tick -> VibrationEffect.createOneShot(8, (70 * strength).toInt().coerceAtLeast(1))
            Touch.Soft -> VibrationEffect.createOneShot(14, (60 * strength).toInt().coerceAtLeast(1))
            Touch.Tap -> VibrationEffect.createOneShot(16, (130 * strength).toInt().coerceAtLeast(1))
            else -> VibrationEffect.createOneShot(24, 220)
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) return VibrationEffect.createPredefined(
            when (cue.touch) {
                Touch.Tick, Touch.Soft -> VibrationEffect.EFFECT_TICK
                Touch.Tap -> VibrationEffect.EFFECT_CLICK
                else -> VibrationEffect.EFFECT_HEAVY_CLICK
            },
        )
        return if (cue.touch == Touch.Firm) VibrationEffect.createOneShot(20, VibrationEffect.DEFAULT_AMPLITUDE) else null
    }
}
