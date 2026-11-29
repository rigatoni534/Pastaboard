package com.rigatoni534.pastaboard.stats

import android.content.Context
import android.content.SharedPreferences
import android.os.SystemClock
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import com.rigatoni534.pastaboard.ime.TouchObserver
import com.rigatoni534.pastaboard.ime.TouchSample

data class StatsSnapshot(val words: Long, val letters: Long, val typingMillis: Long)

/**
 * Opt-in typing stats: counts of words and letters plus active typing time. Only numbers are
 * stored, never text. Time counts gaps shorter than [IdleMs] between key presses.
 */
class TypingStats(context: Context) : TouchObserver {
    private val prefs = prefs(context)
    var enabled = false
        set(value) {
            if (field && !value) flush()
            field = value
        }

    private var words = 0L
    private var letters = 0L
    private var millis = 0L
    private var inWord = false
    private var lastKeyAt = 0L
    private var unsaved = 0

    override fun onCharCommitted(sample: TouchSample, key: String) {
        if (!enabled) return
        tick()
        if (key.length == 1 && key[0].isLetter()) {
            letters++
            inWord = true
        }
        maybeFlush()
    }

    override fun onSpecial(id: String) {
        if (!enabled) return
        tick()
        if ((id == "space" || id == "enter") && inWord) {
            words++
            inWord = false
        }
        maybeFlush()
    }

    private fun tick() {
        val now = SystemClock.elapsedRealtime()
        if (lastKeyAt != 0L && now - lastKeyAt < IdleMs) millis += now - lastKeyAt
        lastKeyAt = now
    }

    private fun maybeFlush() {
        if (++unsaved >= 25) flush()
    }

    /** Adds pending counts to storage. Call when the keyboard hides. */
    fun flush() {
        if (words == 0L && letters == 0L && millis == 0L) return
        prefs.edit()
            .putLong(WORDS, prefs.getLong(WORDS, 0) + words)
            .putLong(LETTERS, prefs.getLong(LETTERS, 0) + letters)
            .putLong(MILLIS, prefs.getLong(MILLIS, 0) + millis)
            .apply()
        words = 0; letters = 0; millis = 0; unsaved = 0
        lastKeyAt = 0L
    }

    companion object {
        private const val IdleMs = 5_000L
        private const val WORDS = "words"
        private const val LETTERS = "letters"
        private const val MILLIS = "millis"

        private fun prefs(context: Context): SharedPreferences =
            context.applicationContext.getSharedPreferences("typing_stats", Context.MODE_PRIVATE)

        fun read(context: Context): StatsSnapshot {
            val p = prefs(context)
            return StatsSnapshot(p.getLong(WORDS, 0), p.getLong(LETTERS, 0), p.getLong(MILLIS, 0))
        }

        fun reset(context: Context) {
            prefs(context).edit().clear().apply()
        }
    }
}

/** Live stats for the home screen (updates when the keyboard saves new counts). */
@Composable
fun rememberTypingStats(): StatsSnapshot {
    val context = LocalContext.current
    var snapshot by remember { mutableStateOf(TypingStats.read(context)) }
    DisposableEffect(context) {
        val prefs = context.applicationContext.getSharedPreferences("typing_stats", Context.MODE_PRIVATE)
        val listener = SharedPreferences.OnSharedPreferenceChangeListener { _, _ -> snapshot = TypingStats.read(context) }
        prefs.registerOnSharedPreferenceChangeListener(listener)
        onDispose { prefs.unregisterOnSharedPreferenceChangeListener(listener) }
    }
    return snapshot
}
