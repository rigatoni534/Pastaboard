package com.rigatoni534.pastaboard.text

import android.content.SharedPreferences
import org.json.JSONObject

/**
 * What autocomplete is confident enough to offer. It stays quiet unless one answer clearly wins:
 * a word far more likely than any other with that start, or words you've nearly always typed next.
 */
class Predictor(private val dict: Dictionary?, private val phrases: PhraseStore) {
    /**
     * The text to add after [before] (the text up to the cursor), or null when not sure. May finish
     * the current word and carry on into a short phrase.
     */
    fun complete(before: String, userWords: List<String> = emptyList()): String? {
        val sentence = before.takeLastWhile { it !in ".!?\n" }
        val partial = sentence.takeLastWhile(::isWordChar)
        val done = words(sentence.dropLast(partial.length))
        val out = StringBuilder()
        val context = done.toMutableList()
        if (partial.isNotEmpty()) {
            val word = phrases.next(done, partial) ?: wordFor(partial, userWords) ?: return null
            if (word.length <= partial.length) return null
            out.append(word.substring(partial.length))
            context += word.lowercase()
        } else if (!before.endsWith(" ")) {
            return null
        }
        for (i in 0 until MaxPhrase) {
            val next = phrases.next(context) ?: break
            if (out.isNotEmpty()) out.append(' ')
            out.append(next)
            context += next.lowercase()
        }
        return out.toString().ifEmpty { null }
    }

    /**
     * [s] for the unfinished [word] at the end of [before], with autocorrect finishing it instead of
     * turning it into another word ("tomorr" is "tomorrow", not "Timor"). Words that are fine stay.
     */
    fun finishing(s: Suggestions, before: String, word: String, userWords: List<String> = emptyList()): Suggestions {
        if (s.autocorrect == null) return s
        val done = words(before.takeLastWhile { it !in ".!?\n" }.dropLast(word.length))
        // Short ones are more often typos than beginnings: "teh" is "the", not "Tehran".
        val full = phrases.next(done, word) ?: (if (word.length >= 5) wordFor(word, userWords) else null) ?: return s
        if (full.length <= word.length) return s
        val finished = word + full.substring(word.length)
        val others = s.words.filter { it.isNotEmpty() && it != word && !it.equals(finished, ignoreCase = true) }
        return s.copy(words = listOf(word, finished, others.firstOrNull().orEmpty()), autocorrect = finished)
    }

    private fun wordFor(partial: String, userWords: List<String>): String? {
        if (partial.length < 3) return null
        val mine = userWords.filter { it.length >= partial.length + 2 && it.startsWith(partial, ignoreCase = true) }
        if (mine.size == 1) return mine[0]
        val d = dict ?: return null
        val top = d.completions(partial, 2)
        val best = top.firstOrNull() ?: return null
        val freq = d.frequency(best)
        // What you've typed is already a common word: don't push a longer one.
        if (d.frequency(partial) >= freq - 10) return null
        if (best.length < partial.length + 2 || freq < 90) return null
        if (top.size > 1 && freq - d.frequency(top[1]) < 25) return null
        return best
    }

    companion object {
        private const val MaxPhrase = 3

        private fun isWordChar(c: Char) = c.isLetter() || c == '\'' || c == '’'

        fun words(text: String): List<String> =
            text.lowercase().split(' ', ',', ';', ':', '"', '(', ')').filter { w -> w.isNotEmpty() && w.all(::isWordChar) }
    }
}

/**
 * Which word tends to follow the two before it, from your own typing (on this device only, and only
 * while autocomplete is on) plus a few stock phrases.
 */
class PhraseStore(private val prefs: SharedPreferences?) {
    /** "two words" -> next word -> times. */
    private val seen = LinkedHashMap<String, HashMap<String, Int>>()

    init {
        runCatching {
            val o = JSONObject(prefs?.getString(Key, "{}") ?: "{}")
            o.keys().forEach { context ->
                val inner = o.getJSONObject(context)
                seen[context] = HashMap<String, Int>().apply { inner.keys().forEach { put(it, inner.getInt(it)) } }
            }
        }
    }

    /** You finished the last word of [words]. */
    fun learn(words: List<String>) {
        if (words.size < 3) return
        val context = words[words.size - 3] + " " + words[words.size - 2]
        val m = seen.remove(context) ?: HashMap()
        m.merge(words.last(), 1, Int::plus)
        seen[context] = m // newest last, so the least used lately go first
        while (seen.size > MaxContexts) seen.remove(seen.keys.first())
    }

    /** The word after [words] (starting with [prefix]) if there's a clear favorite. */
    fun next(words: List<String>, prefix: String = ""): String? {
        val start = prefix.lowercase()
        if (words.size >= 2) {
            val m = seen[words[words.size - 2] + " " + words.last()]
            if (m != null) {
                val fits = m.filterKeys { it.startsWith(start) }
                val top = fits.maxByOrNull { it.value }
                if (top != null && top.value >= MinTimes && top.value * 4 >= fits.values.sum() * 3) return top.key
                if (start.isEmpty() && m.values.sum() >= MinTimes) return null // you say different things here
            }
        }
        val tail = words.joinToString(" ", prefix = " ")
        return Stock.firstOrNull { (lead, next) -> tail.endsWith(" $lead") && next.startsWith(start) }?.second
    }

    fun save() {
        val o = JSONObject()
        seen.forEach { (c, m) -> o.put(c, JSONObject().apply { m.forEach { (w, n) -> put(w, n) } }) }
        prefs?.edit()?.putString(Key, o.toString())?.apply()
    }

    fun clear() {
        seen.clear()
        prefs?.edit()?.clear()?.apply()
    }

    private companion object {
        const val Key = "phrases"
        const val MaxContexts = 1500
        const val MinTimes = 3
        val Stock = listOf(
            "how are" to "you", "thank" to "you", "looking forward" to "to", "let me" to "know",
            "as soon as" to "possible", "talk to you" to "later", "nice to" to "meet", "nice to meet" to "you",
            "on my" to "way", "happy new" to "year", "by the" to "way", "on the other" to "hand", "in order" to "to",
        )
    }
}
