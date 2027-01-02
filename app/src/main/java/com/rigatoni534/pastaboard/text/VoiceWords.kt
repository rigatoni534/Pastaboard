package com.rigatoni534.pastaboard.text

import android.content.Context
import android.content.SharedPreferences

/**
 * Words voice typing gets wrong, taught by you: what it writes -> what you meant. The right words
 * are also handed to the speech engine as hints. Stored only on this device.
 */
class VoiceWords internal constructor(private val prefs: SharedPreferences) {
    /** heard (lowercase) to right. */
    @Synchronized
    fun all(): List<Pair<String, String>> = prefs.getStringSet(Key, emptySet())!!
        .mapNotNull { it.split('\t').takeIf { p -> p.size == 2 }?.let { p -> p[0] to p[1] } }
        .sortedBy { it.second.lowercase() + it.first }

    /** [heard] may equal [right]: then it's only a hint for the engine. */
    @Synchronized
    fun add(heard: String, right: String) {
        val h = heard.trim().lowercase()
        val r = right.trim()
        if (h.isEmpty() || r.isEmpty() || '\t' in h + r) return
        val kept = all().filterNot { it.first == h }
        prefs.edit().putStringSet(Key, (kept + (h to r)).map { "${it.first}\t${it.second}" }.toSet()).apply()
    }

    @Synchronized
    fun remove(heard: String) {
        prefs.edit().putStringSet(Key, all().filterNot { it.first == heard }.map { "${it.first}\t${it.second}" }.toSet()).apply()
    }

    fun clear() = prefs.edit().clear().apply()

    companion object {
        private const val Key = "words"

        fun get(context: Context) = VoiceWords(context.applicationContext.getSharedPreferences("voice_words", Context.MODE_PRIVATE))

        /** Puts your words back into what the engine heard. */
        fun fix(text: String, words: List<Pair<String, String>>): String = words.fold(text) { t, (heard, right) ->
            if (heard.equals(right, ignoreCase = true) && t.contains(right)) t
            else t.replace(Regex("(?<![\\p{L}'])" + Regex.escape(heard) + "(?![\\p{L}'])", RegexOption.IGNORE_CASE), Regex.escapeReplacement(right))
        }
    }
}
