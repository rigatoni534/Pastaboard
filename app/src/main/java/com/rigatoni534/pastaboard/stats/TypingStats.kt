package com.rigatoni534.pastaboard.stats

import android.content.Context
import android.content.SharedPreferences
import android.os.SystemClock
import com.rigatoni534.pastaboard.hearth.HearthProvider
import java.time.LocalDate
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import com.rigatoni534.pastaboard.ime.TouchObserver
import com.rigatoni534.pastaboard.ime.TouchSample

data class DayStats(val date: LocalDate, val words: Long, val letters: Long, val typingMillis: Long)

data class StatsSnapshot(
    val words: Long,
    val letters: Long,
    val typingMillis: Long,
    /** The last 7 days, oldest first (today last). */
    val days: List<DayStats> = emptyList(),
) {
    val today: DayStats? get() = days.lastOrNull()
}

/**
 * Opt-in typing stats: counts of words and letters plus active typing time. Only numbers are
 * stored, never text. Time counts gaps shorter than [IdleMs] between key presses.
 */
class TypingStats(context: Context) : TouchObserver {
    private val appContext = context.applicationContext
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

    /** Glide typing: a whole word of [letterCount] letters at once. */
    fun onWordGlided(letterCount: Int) {
        if (!enabled) return
        tick()
        // A word being tapped out just before the glide is finished by it.
        if (inWord) words++
        inWord = false
        words++
        letters += letterCount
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
        val day = "d:" + LocalDate.now()
        prefs.edit()
            .putLong(WORDS, prefs.getLong(WORDS, 0) + words)
            .putLong(LETTERS, prefs.getLong(LETTERS, 0) + letters)
            .putLong(MILLIS, prefs.getLong(MILLIS, 0) + millis)
            // Per day too, so Home can show how much you type each day.
            .putLong("$day:w", prefs.getLong("$day:w", 0) + words)
            .putLong("$day:l", prefs.getLong("$day:l", 0) + letters)
            .putLong("$day:m", prefs.getLong("$day:m", 0) + millis)
            .apply()
        words = 0; letters = 0; millis = 0; unsaved = 0
        lastKeyAt = 0L
        StatsWidget.refresh(appContext)
        HearthProvider.notifyChanged(appContext)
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
            val today = LocalDate.now()
            val days = (6 downTo 0).map { back ->
                val date = today.minusDays(back.toLong())
                val key = "d:$date"
                DayStats(date, p.getLong("$key:w", 0), p.getLong("$key:l", 0), p.getLong("$key:m", 0))
            }
            return StatsSnapshot(p.getLong(WORDS, 0), p.getLong(LETTERS, 0), p.getLong(MILLIS, 0), days)
        }

        /** Every day that has any typing, by date. Built from the per-day counts. */
        fun history(context: Context): Map<LocalDate, DayStats> {
            val acc = HashMap<LocalDate, LongArray>()
            for ((key, value) in prefs(context).all) {
                if (!key.startsWith("d:") || key.length < 5 || value !is Long) continue
                val date = runCatching { LocalDate.parse(key.substring(2, key.length - 2)) }.getOrNull() ?: continue
                val slot = when (key.last()) { 'w' -> 0; 'l' -> 1; 'm' -> 2; else -> continue }
                acc.getOrPut(date) { LongArray(3) }[slot] += value
            }
            return acc.mapValues { (d, v) -> DayStats(d, v[0], v[1], v[2]) }
        }

        fun reset(context: Context) {
            prefs(context).edit().clear().apply()
            HearthProvider.notifyChanged(context)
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

/** Every typed day, kept current while the screen is open. */
@Composable
fun rememberStatsHistory(): Map<LocalDate, DayStats> {
    val context = LocalContext.current
    var history by remember { mutableStateOf(TypingStats.history(context)) }
    DisposableEffect(context) {
        val prefs = context.applicationContext.getSharedPreferences("typing_stats", Context.MODE_PRIVATE)
        val listener = SharedPreferences.OnSharedPreferenceChangeListener { _, _ -> history = TypingStats.history(context) }
        prefs.registerOnSharedPreferenceChangeListener(listener)
        onDispose { prefs.unregisterOnSharedPreferenceChangeListener(listener) }
    }
    return history
}
