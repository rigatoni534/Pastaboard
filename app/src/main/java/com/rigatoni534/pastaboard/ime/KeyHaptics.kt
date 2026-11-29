package com.rigatoni534.pastaboard.ime

import android.content.Context
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import androidx.compose.runtime.staticCompositionLocalOf

/** Key vibration with a user-chosen intensity (0 = off, 1 = strongest). */
class KeyHaptics(context: Context) {
    private val vibrator: Vibrator? =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            context.getSystemService(VibratorManager::class.java)?.defaultVibrator
        } else {
            @Suppress("DEPRECATION")
            context.getSystemService(Vibrator::class.java)
        }

    private val usePrimitives = Build.VERSION.SDK_INT >= Build.VERSION_CODES.R &&
        vibrator?.areAllPrimitivesSupported(VibrationEffect.Composition.PRIMITIVE_CLICK) == true

    @Volatile var intensity: Float = 0.5f

    fun tap() = vibrate(intensity)

    fun longPress() = vibrate((intensity * 1.4f).coerceAtMost(1f), long = true)

    /** Plays a tap at an explicit intensity (used by the settings slider preview). */
    fun preview(level: Float) = vibrate(level)

    private fun vibrate(level: Float, long: Boolean = false) {
        val v = vibrator ?: return
        if (level <= 0f || !v.hasVibrator()) return
        val effect = when {
            usePrimitives && Build.VERSION.SDK_INT >= Build.VERSION_CODES.R ->
                VibrationEffect.startComposition()
                    .addPrimitive(VibrationEffect.Composition.PRIMITIVE_CLICK, level.coerceIn(0.05f, 1f))
                    .compose()
            v.hasAmplitudeControl() ->
                VibrationEffect.createOneShot(if (long) 25L else 12L, (level * 255).toInt().coerceIn(1, 255))
            else ->
                VibrationEffect.createOneShot((4 + 20 * level).toLong(), VibrationEffect.DEFAULT_AMPLITUDE)
        }
        v.vibrate(effect)
    }
}

val LocalKeyHaptics = staticCompositionLocalOf<KeyHaptics?> { null }
