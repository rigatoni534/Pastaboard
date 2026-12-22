package com.rigatoni534.pastaboard.text

import android.content.Context
import android.content.SharedPreferences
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
    /** Lowercase keys of words that are only ever written with capitals (names, places, "TV"). */
    private val capitalOnly: Set<String>,
) {
    /**
     * How [word] is always written when it's a name or similar ("paris" -> "Paris", "tv" -> "TV"),
     * or null if it can also be written in lowercase.
     */
    fun properSpelling(word: String): String? {
        val key = word.lowercase()
        if (key !in capitalOnly) return null
        return byLower[key]?.let { words[it] }
    }

    /** The dictionary spelling of [word] (e.g. "i" -> null, "paris" -> "Paris"), or null if unknown. */
    fun lookup(word: String): String? = byLower[word.lowercase()]?.let { words[it] }

    fun frequency(word: String): Int = byLower[word.lowercase()]?.let { freqs[it] } ?: -1

    fun isOffensive(word: String): Boolean = byLower[word.lowercase()]?.let { offensive[it] } ?: false

    /** Every word with its frequency (0-255) and whether it's offensive. */
    internal fun forEachWord(action: (word: String, freq: Int, offensive: Boolean) -> Unit) {
        for (i in words.indices) action(words[i], freqs[i], offensive[i])
    }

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

        private fun parse(context: Context): Dictionary =
            context.assets.open("dict_en.tsv").bufferedReader().useLines(::fromLines)

        /** Builds a dictionary from dict_en.tsv lines (also used by tests). */
        internal fun fromLines(lines: Sequence<String>): Dictionary {
            val words = ArrayList<String>(165_000)
            val freqs = ArrayList<Int>(165_000)
            val offensive = ArrayList<Boolean>(165_000)
            val shortcuts = HashMap<String, String>()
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
            val byLower = HashMap<String, Int>(words.size * 2)
            words.forEachIndexed { i, w ->
                val key = w.lowercase()
                val existing = byLower[key]
                if (existing == null || freqs[i] > freqs[existing]) byLower[key] = i
            }
            val sorted = words.indices.sortedBy { words[it].lowercase() }.toIntArray()
            // Keys with a capitalized spelling, minus those that also have a lowercase one.
            val capitalOnly = HashSet<String>()
            words.forEach { w -> if (w != w.lowercase()) capitalOnly += w.lowercase() }
            words.forEach { w -> if (w == w.lowercase()) capitalOnly -= w }
            return Dictionary(
                words.toTypedArray(), freqs.toIntArray(), offensive.toBooleanArray(), byLower, sorted, shortcuts, capitalOnly,
            )
        }
    }
}

/** Words the user kept (by undoing an autocorrection or tapping their own spelling). On-device only. */
class UserWords internal constructor(private val prefs: SharedPreferences) {
    private constructor(context: Context) : this(context.applicationContext.getSharedPreferences("user_words", Context.MODE_PRIVATE))
    private val words: MutableSet<String> = prefs.getStringSet(KEY, emptySet())!!.toMutableSet()
    /** How you write the ones with capitals, by their lowercase spelling ("nasa" -> "NASA"). */
    private val written = HashMap<String, String>().apply { prefs.getStringSet(KEY_WRITTEN, emptySet())!!.forEach { put(it.lowercase(), it) } }
    /** [all], kept until something changes: glide typing asks for it on every swipe. */
    private var listed: List<String>? = null

    operator fun contains(word: String) = word.lowercase() in words

    /** Your own spelling of [word], if you added it with capitals. */
    @Synchronized
    fun spelling(word: String): String? = written[word.lowercase()]

    private fun save() {
        listed = null
        prefs.edit().putStringSet(KEY, words.toSet()).putStringSet(KEY_WRITTEN, written.values.toSet()).apply()
    }

    /** Adds words exactly as written, capitals and all. Returns how many are new. */
    @Synchronized
    fun addWritten(list: Collection<String>): Int {
        var new = 0
        for (w in list) {
            val key = w.lowercase()
            if (w.length < 2 || (key !in words && words.size >= MaxWords)) continue
            if (words.add(key)) new++
            if (w != key) written[key] = w else written.remove(key)
        }
        save()
        return new
    }

    @Synchronized
    fun add(word: String) {
        if (word.length < 2 || !words.add(word.lowercase())) return
        save()
    }

    val size: Int get() = words.size

    /** Everything you've added, A to Z. */
    @Synchronized
    fun all(): List<String> = listed ?: words.sorted().map { written[it] ?: it }.also { listed = it }

    @Synchronized
    fun remove(word: String) {
        val key = word.lowercase()
        written.remove(key)
        if (words.remove(key)) save()
    }

    @Synchronized
    fun clear() {
        words.clear()
        written.clear()
        save()
    }

    companion object {
        private const val KEY = "words"
        private const val KEY_WRITTEN = "written"
        /** Plenty for one person, and few enough to compare a swipe with all of them. */
        const val MaxWords = 5000
        @Volatile private var shared: UserWords? = null

        /** The one copy shared by the keyboard and the app. */
        fun get(context: Context): UserWords =
            shared ?: synchronized(this) { shared ?: UserWords(context.applicationContext).also { shared = it } }
    }
}
