package com.rigatoni534.pastaboard.text

import android.content.Context
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

/**
 * English word list with frequencies (from AOSP LatinIME, see tools/build_dictionary.py), plus
 * words the user taught it by undoing an autocorrection. Frequencies are 0–255 (log-scaled).
 */
class Dictionary private constructor(
    private val words: Array<String>,
    private val freqs: IntArray,
    private val offensive: BooleanArray,
    private val byLower: HashMap<String, Int>,
    /** Indices sorted by lowercase spelling, for prefix completion. */
    private val sorted: IntArray,
    val shortcuts: Map<String, String>,
) {
    /** The dictionary spelling of [word] (e.g. "i" -> null, "paris" -> "Paris"), or null if unknown. */
    fun lookup(word: String): String? = byLower[word.lowercase()]?.let { words[it] }

    fun frequency(word: String): Int = byLower[word.lowercase()]?.let { freqs[it] } ?: -1

    fun isOffensive(word: String): Boolean = byLower[word.lowercase()]?.let { offensive[it] } ?: false

    /** Most frequent non-offensive words starting with [prefix] (excluding [prefix] itself). */
    fun completions(prefix: String, limit: Int): List<String> {
        val p = prefix.lowercase()
        if (p.isEmpty()) return emptyList()
        var lo = 0
        var hi = sorted.size
        while (lo < hi) {
            val mid = (lo + hi) ushr 1
            if (words[sorted[mid]].lowercase() < p) lo = mid + 1 else hi = mid
        }
        val best = ArrayList<Int>()
        var i = lo
        while (i < sorted.size && words[sorted[i]].lowercase().startsWith(p)) {
            val idx = sorted[i]
            if (!offensive[idx] && words[idx].length > p.length && freqs[idx] > 0) best += idx
            i++
            if (best.size > 4000) break // very short prefixes: plenty to choose from
        }
        return best.sortedByDescending { freqs[it] }.take(limit).map { words[it] }
    }

    companion object {
        private val mutex = Mutex()
        @Volatile private var cached: Dictionary? = null

        fun peek(): Dictionary? = cached

        suspend fun load(context: Context): Dictionary {
            cached?.let { return it }
            return mutex.withLock {
                cached ?: withContext(Dispatchers.IO) { parse(context) }.also { cached = it }
            }
        }

        private fun parse(context: Context): Dictionary {
            val words = ArrayList<String>(165_000)
            val freqs = ArrayList<Int>(165_000)
            val offensive = ArrayList<Boolean>(165_000)
            val shortcuts = HashMap<String, String>()
            context.assets.open("dict_en.tsv").bufferedReader().useLines { lines ->
                lines.forEach { line ->
                    if (line.isEmpty()) return@forEach
                    val parts = line.split('\t')
                    if (line[0] == '>') {
                        shortcuts[parts[0].substring(1).lowercase()] = parts[1]
                    } else {
                        words += parts[0]
                        freqs += parts.getOrNull(1)?.toIntOrNull() ?: 0
                        offensive += parts.getOrNull(2) == "o"
                    }
                }
            }
            val byLower = HashMap<String, Int>(words.size * 2)
            words.forEachIndexed { i, w ->
                val key = w.lowercase()
                val existing = byLower[key]
                if (existing == null || freqs[i] > freqs[existing]) byLower[key] = i
            }
            val sorted = words.indices.sortedBy { words[it].lowercase() }.toIntArray()
            return Dictionary(
                words.toTypedArray(), freqs.toIntArray(), offensive.toBooleanArray(), byLower, sorted, shortcuts,
            )
        }
    }
}

/** Words the user kept (by undoing an autocorrection or tapping their own spelling). On-device only. */
class UserWords private constructor(context: Context) {
    private val prefs = context.applicationContext.getSharedPreferences("user_words", Context.MODE_PRIVATE)
    private val words: MutableSet<String> = prefs.getStringSet(KEY, emptySet())!!.toMutableSet()

    operator fun contains(word: String) = word.lowercase() in words

    @Synchronized
    fun add(word: String) {
        if (word.length < 2 || !words.add(word.lowercase())) return
        prefs.edit().putStringSet(KEY, words.toSet()).apply()
    }

    val size: Int get() = words.size

    @Synchronized
    fun clear() {
        words.clear()
        prefs.edit().remove(KEY).apply()
    }

    companion object {
        private const val KEY = "words"
        @Volatile private var shared: UserWords? = null

        /** The one copy shared by the keyboard and the app. */
        fun get(context: Context): UserWords =
            shared ?: synchronized(this) { shared ?: UserWords(context.applicationContext).also { shared = it } }
    }
}
