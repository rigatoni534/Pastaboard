package com.rigatoni534.pastaboard.ime

import android.content.Context
import android.media.AudioManager
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import androidx.compose.runtime.staticCompositionLocalOf

/** Key vibration with user-chosen strength (0 = off, 1 = strongest) and length (ms). */
class KeyHaptics(context: Context) {
    private val vibrator: Vibrator? =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            context.getSystemService(VibratorManager::class.java)?.defaultVibrator
        } else {
            @Suppress("DEPRECATION")
            context.getSystemService(Vibrator::class.java)
        }

    private val audio = context.getSystemService(AudioManager::class.java)

    /** Key click volume, 0 = silent. */
    @Volatile var soundVolume: Float = 0f
    @Volatile var intensity: Float = 0.5f
    @Volatile var durationMs: Int = 12

    fun tap() {
        vibrate(intensity, durationMs)
        if (soundVolume > 0f) audio?.playSoundEffect(AudioManager.FX_KEYPRESS_STANDARD, soundVolume)
    }

    private var lastTick = 0L

    /**
     * One step of a drag (the caret moving along the space bar): the same vibration as typing a
     * key, without the click sound, and spaced out so fast drags tick instead of buzzing.
     */
    fun tick() {
        val now = android.os.SystemClock.uptimeMillis()
        if (now - lastTick < maxOf(MinTickGapMs, durationMs + 12L)) return
        lastTick = now
        vibrate(intensity, durationMs)
    }

    fun longPress() = vibrate((intensity * 1.3f).coerceAtMost(1f), (durationMs * 1.6f).toInt())

    /** Plays a sample (used by the settings sliders). */
    fun preview(level: Float, ms: Int) = vibrate(level, ms)

    private fun vibrate(level: Float, ms: Int) {
        val v = vibrator ?: return
        if (level <= 0f || ms <= 0 || !v.hasVibrator()) return
        if (Build.VERSION.SDK_INT < 26) {
            // Android 6 and 7 can't set vibration strength, so a weaker setting buzzes for less time.
            @Suppress("DEPRECATION")
            v.vibrate((ms * (0.35f + 0.65f * level)).toLong().coerceAtLeast(1L))
            return
        }
        val amplitude = if (v.hasAmplitudeControl()) (level * 255).toInt().coerceIn(1, 255) else VibrationEffect.DEFAULT_AMPLITUDE
        v.vibrate(VibrationEffect.createOneShot(ms.toLong(), amplitude))
    }
}

private const val MinTickGapMs = 35L

val LocalKeyHaptics = staticCompositionLocalOf<KeyHaptics?> { null }
