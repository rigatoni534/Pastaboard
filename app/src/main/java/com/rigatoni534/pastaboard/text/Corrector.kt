package com.rigatoni534.pastaboard.text

import com.rigatoni534.pastaboard.ime.LetterLayout
import com.rigatoni534.pastaboard.ime.LetterLayouts
import com.rigatoni534.pastaboard.ime.TouchSample
import com.rigatoni534.pastaboard.touch.TouchModel
import kotlin.math.abs

/** What the suggestion strip shows for the word being typed. */
data class Suggestions(
    /** Up to three words, left to right; the middle one is the best guess. */
    val words: List<String>,
    /** Applied automatically when the word is finished (space / punctuation), or null. */
    val autocorrect: String?,
    /** Emoji that go with the word. */
    val emoji: List<String> = emptyList(),
)

/**
 * Autocorrect + suggestions. Candidates come from single edits of the typed word (plus a second
 * nearby-key substitution), scored by how common the word is and how well your actual taps fit its
 * letters, using the smart-touch hitboxes when we know where you tapped. Fixes you make yourself
 * ([UserCorrections]) win over everything but shortcuts, and autocorrections you undid stop.
 */
class Corrector(
    private val dict: Dictionary,
    private val userWords: UserWords,
    private val userFixes: UserCorrections,
) {
    /** The letter layout in use: which keys are next to each other, so which slips are likely. */
    var layout: LetterLayout = LetterLayouts.Qwerty
        set(value) {
            if (field == value) return
            field = value
            neighbours = neighboursOn(value)
        }
    @Volatile private var neighbours: Map<Char, Set<Char>> = neighboursOn(layout)
    /** Letters on the bottom row, next to the space bar. */
    private val nearSpace: String get() = layout.rows[2].drop(1)

    fun isKnown(word: String): Boolean = word in userWords || dict.lookup(word) != null

    /**
     * [taps] are the touches for each letter of [typed], when available (same length), so a
     * substitution can be scored against where the finger really landed.
     */
    fun suggest(typed: String, taps: List<TouchSample?>?): Suggestions {
        if (typed.isEmpty()) return Suggestions(emptyList(), null)
        val lower = typed.lowercase()
        val shortcut = dict.shortcuts[lower]
        val known = isKnown(typed)
        val usableTaps = taps?.takeIf { it.size == typed.length }

        val corrections = if (typed.length >= 2) candidates(lower, usableTaps) else emptyList()
        val completions = dict.completions(lower, 6).filterNot(userFixes::isBlocked).take(3).map { matchCase(it, typed) }

        // Your own fix for this exact typo. A real word needs the same fix twice before it changes.
        val personal = userFixes.best(lower)
            ?.takeIf { (w, n) -> n >= (if (known) 2 else 1) && !userFixes.isRejected(lower, w) && !dict.isOffensive(w) }
            ?.let { matchCase(dict.lookup(it.first) ?: it.first, typed) }
        // Names and the like get their capitals ("paris" -> "Paris"), unless you've said no before.
        val proper = if (known && typed.length >= 2 && typed.all { it.isLowerCase() || it == '\'' }) {
            dict.properSpelling(typed)?.takeIf { it != typed && !userFixes.isRejected(lower, it) && !userFixes.isBlocked(it) }
        } else {
            null
        }
        val best = shortcut?.let { matchCase(it, typed) } ?: personal ?: proper ?: corrections.firstOrNull()?.first
        val autocorrect = when {
            shortcut != null -> matchCase(shortcut, typed)
            personal != null -> personal
            proper != null -> proper
            known || best == null -> null
            // You undid this one before.
            userFixes.isRejected(lower, best) -> null
            // Capitalized mid-sentence words may be names: only fix obvious typos.
            typed.first().isUpperCase() && corrections.first().second > 3f -> null
            corrections.first().second <= MaxAutoCost -> best
            else -> null
        }

        val words = buildList {
            val typedShown = dict.lookup(typed)?.let { matchCase(it, typed) } ?: typed
            if (autocorrect != null) {
                add(typedShown)                 // left: keep what you typed
                add(autocorrect)                // middle: what will be inserted
            } else {
                add(completions.firstOrNull() ?: corrections.getOrNull(0)?.first ?: "")
                add(typedShown)
            }
            (listOfNotNull(personal) + corrections.map { it.first } + completions).firstOrNull { it.isNotEmpty() && it !in this }?.let { add(it) }
        }.let { list -> List(3) { list.getOrElse(it) { "" } } }

        return Suggestions(words, autocorrect)
    }

    /** Known words near [typed], best first, with their edit cost (lower = closer). */
    private fun candidates(typed: String, taps: List<TouchSample?>?): List<Pair<String, Float>> {
        val scores = HashMap<String, Float>() // lowercase candidate -> edit cost
        fun offer(word: String, cost: Float) {
            if (word == typed) return
            val old = scores[word]
            if (old == null || cost < old) scores[word] = cost
        }

        val firstEdits = HashMap<String, Float>()
        edits(typed, taps) { w, c -> if (firstEdits[w]?.let { it <= c } != true) firstEdits[w] = c }
        firstEdits.forEach { (w, c) -> if (dict.lookup(w) != null || w in userWords) offer(w, c) }
        // Two edits: the second one only swaps a letter for a neighbouring key (keeps this fast).
        if (typed.length in 3..12) {
            firstEdits.forEach { (w, c) ->
                if (c > 6f) return@forEach
                neighbourSubstitutions(w) { w2, c2 -> if (dict.lookup(w2) != null) offer(w2, c + c2) }
            }
        }

        val words = scores.mapNotNull { (w, cost) ->
            val spelled = dict.lookup(w) ?: userWords.spelling(w) ?: w
            if (dict.isOffensive(spelled) || userFixes.isBlocked(spelled)) return@mapNotNull null
            val freq = dict.frequency(spelled).coerceAtLeast(0) + if (w in userWords) 120 else 0
            Triple(spelled, cost, freq / FreqScale - cost)
        }
        val split = if (dict.lookup(typed) == null && typed !in userWords) splits(typed) else emptyList()
        return (words + split).sortedByDescending { it.third }.take(6).map { it.first to it.second }
    }

    /**
     * Two words typed together: a missed space ("ofthe" -> "of the"), or a letter next to the space
     * bar hit instead of it ("thecworld" -> "the world"). Both halves must be common words.
     */
    private fun splits(typed: String): List<Triple<String, Float, Float>> {
        if (typed.length < 4 || typed.length > 24 || '\'' in typed) return emptyList()
        val out = ArrayList<Triple<String, Float, Float>>()
        fun offer(a: String, b: String, cost: Float) {
            if (!splitPart(a) || !splitPart(b)) return
            val sa = dict.lookup(a) ?: a
            val sb = dict.lookup(b) ?: b
            if (dict.isOffensive(sa) || dict.isOffensive(sb) || userFixes.isBlocked(sa) || userFixes.isBlocked(sb)) return
            // Rarer of the two words decides, and splitting costs a bit more than a one-letter slip.
            val freq = minOf(dict.frequency(sa), dict.frequency(sb)).coerceAtLeast(0)
            out += Triple("$sa $sb", cost, freq / FreqScale - cost - 1f)
        }
        for (i in 1 until typed.length) offer(typed.substring(0, i), typed.substring(i), 3.5f)
        for (i in 1 until typed.length - 1) {
            if (typed[i] in nearSpace) offer(typed.substring(0, i), typed.substring(i + 1), 4f)
        }
        return out
    }

    /** A word that's fine as half of a split: common, and not a stray single letter. */
    private fun splitPart(w: String): Boolean {
        if (w.length == 1) return w == "a" || w == "i"
        return dict.frequency(w) >= MinSplitFreq || w in userWords
    }

    /** Single edits of [w] with their cost. Substitutions use your taps when we have them. */
    private fun edits(w: String, taps: List<TouchSample?>?, out: (String, Float) -> Unit) {
        for (i in w.indices) {
            // Deletion (you hit an extra key). A letter typed twice ("helllo") is an easy slip.
            val doubled = (i > 0 && w[i - 1] == w[i]) || (i + 1 < w.length && w[i + 1] == w[i])
            val besideIt = (i > 0 && neighbours[w[i - 1]]?.contains(w[i]) == true) ||
                (i + 1 < w.length && neighbours[w[i + 1]]?.contains(w[i]) == true)
            out(w.removeRange(i, i + 1), if (doubled) 1.8f else if (besideIt) 3f else 4f)
            // Transposition.
            if (i + 1 < w.length) {
                out(w.substring(0, i) + w[i + 1] + w[i] + w.substring(i + 2), 2.5f)
            }
            // Substitution (you hit the wrong key).
            for (c in Alphabet) {
                if (c == w[i]) continue
                out(w.substring(0, i) + c + w.substring(i + 1), substitutionCost(w[i], c, taps?.getOrNull(i)))
            }
        }
        // Insertion (you missed a key); apostrophes are cheap so "dont" finds "don't".
        for (i in 0..w.length) {
            for (c in Alphabet) {
                // Missing a double letter ("ocasion" -> "occasion") is the most common miss.
                val doubles = (i > 0 && w[i - 1] == c) || (i < w.length && w[i] == c)
                out(w.substring(0, i) + c + w.substring(i), if (doubles) 2.2f else 4.5f)
            }
            if (i in 1 until w.length) out(w.substring(0, i) + '\'' + w.substring(i), 0.5f)
        }
    }

    private fun neighbourSubstitutions(w: String, out: (String, Float) -> Unit) {
        for (i in w.indices) {
            neighbours[w[i]]?.forEach { c -> out(w.substring(0, i) + c + w.substring(i + 1), 2.5f) }
        }
    }

    private fun substitutionCost(typed: Char, intended: Char, tap: TouchSample?): Float {
        if (tap != null) {
            val typedKey = tap.candidates.firstOrNull { it.key == typed.toString() }
            val intendedKey = tap.candidates.firstOrNull { it.key == intended.toString() } ?: return 9f
            if (typedKey != null) {
                // How much worse the intended key explains this tap than the key that won.
                val gap = TouchModel.tapScore(tap.point, typedKey) - TouchModel.tapScore(tap.point, intendedKey)
                return (gap * 0.5f + 0.5f).coerceIn(0.5f, 9f)
            }
        }
        return if (neighbours[typed]?.contains(intended) == true) 2.5f else 6f
    }

    companion object {
        private const val Alphabet = "abcdefghijklmnopqrstuvwxyz"
        private const val FreqScale = 18f      // frequency 0..255 -> 0..14
        private const val MaxAutoCost = 7f     // about two likely slips
        private const val MinSplitFreq = 120   // only split into everyday words
        /** Keys next to each letter: the ones beside it, and those it touches in the rows above and below. */
        internal fun neighboursOn(layout: LetterLayout): Map<Char, Set<Char>> {
            val pos = layout.centers.filterKeys { it.isLetter() }
            return pos.mapValues { (c, p) ->
                pos.filter { (o, q) -> o != c && abs(q.first - p.first) <= 1.1f && abs(q.second - p.second) <= 1.1f }.keys.toSet()
            }
        }

        /** Gives [word] the same capitalization style as what the user typed. */
        fun matchCase(word: String, typed: String): String = when {
            typed.length > 1 && typed.all { !it.isLetter() || it.isUpperCase() } -> word.uppercase()
            typed.firstOrNull()?.isUpperCase() == true -> word.replaceFirstChar { it.uppercase() }
            else -> word
        }
    }
}
