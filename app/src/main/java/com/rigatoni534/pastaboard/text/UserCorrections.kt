package com.rigatoni534.pastaboard.text

import android.content.Context
import android.content.SharedPreferences
import org.json.JSONObject

/**
 * Your own autocorrections, learned from how you fix words: "teh" fixed to "the" twice means
 * autocorrect should just do it. Also remembers autocorrections you undid, so they stop happening.
 * Stored only on this device, never in password fields.
 */
class UserCorrections internal constructor(private val prefs: SharedPreferences) {
    private constructor(context: Context) : this(context.applicationContext.getSharedPreferences("user_corrections", Context.MODE_PRIVATE))
    /** typed (lowercase) -> fixed word (lowercase) -> times. Oldest first, so the oldest go when it's full. */
    private val fixes = LinkedHashMap<String, HashMap<String, Int>>()
    /** "typed>word" pairs you undid. */
    private val rejected = HashSet<String>()
    /** Words autocorrect must never change anything into, or suggest. */
    private val blocked = HashSet<String>()

    init {
        runCatching {
            val o = JSONObject(prefs.getString(KeyFixes, "{}")!!)
            o.keys().forEach { typed ->
                val inner = o.getJSONObject(typed)
                fixes[typed] = HashMap<String, Int>().apply { inner.keys().forEach { put(it, inner.getInt(it)) } }
            }
        }
        rejected += prefs.getStringSet(KeyRejected, emptySet())!!
        blocked += prefs.getStringSet(KeyBlocked, emptySet())!!
    }

    /** You changed [typed] into [fixed]. */
    @Synchronized
    fun learn(typed: String, fixed: String) {
        val t = typed.lowercase()
        val f = fixed.lowercase()
        if (t == f || t.length < 2 || f.length < 2) return
        rejected.remove("$t>$f")
        val m = fixes.getOrPut(t) { HashMap() }
        m[f] = (m[f] ?: 0) + 1
        // Keep the store small (fixes you added yourself always stay).
        if (fixes.size > MaxEntries) fixes.entries.firstOrNull { e -> e.value.values.all { it < Manual } }?.let { fixes.remove(it.key) }
        save()
    }

    /** A fix you typed in yourself (Settings → Dictionary): applies every time, even to real words. */
    @Synchronized
    fun addManual(typed: String, fixed: String) {
        val t = typed.trim().lowercase()
        val f = fixed.trim()
        if (t.isEmpty() || f.isEmpty() || t == f.lowercase()) return
        rejected.remove("$t>${f.lowercase()}")
        // Kept exactly as written, so "ty" can become "Thank you!".
        fixes[t] = hashMapOf(f to Manual)
        save()
    }

    /** Forgets every fix for [typed]. */
    @Synchronized
    fun remove(typed: String) {
        if (fixes.remove(typed.lowercase()) != null) save()
    }

    /** Your usual fix for each typo: typed, fixed, times (fixes you added yourself count as [Manual]). */
    @Synchronized
    fun entries(): List<Triple<String, String, Int>> =
        fixes.mapNotNull { (t, m) -> m.maxByOrNull { it.value }?.let { Triple(t, it.key, it.value) } }.sortedBy { it.first }

    /** Autocorrections you undid, as typed to word. */
    @Synchronized
    fun rejectedPairs(): List<Pair<String, String>> =
        rejected.mapNotNull { it.split('>').takeIf { p -> p.size == 2 }?.let { p -> p[0] to p[1] } }.sortedBy { it.first }

    /** Lets autocorrect make that change again. */
    @Synchronized
    fun unreject(typed: String, word: String) {
        if (rejected.remove("${typed.lowercase()}>${word.lowercase()}")) save()
    }

    @Synchronized
    fun isBlocked(word: String) = word.lowercase() in blocked

    @Synchronized
    fun blockedWords(): List<String> = blocked.sorted()

    @Synchronized
    fun block(word: String) {
        val w = word.trim().lowercase()
        if (w.isEmpty() || !blocked.add(w)) return
        fixes.values.forEach { it.remove(w) }
        fixes.entries.removeAll { it.value.isEmpty() }
        save()
    }

    @Synchronized
    fun unblock(word: String) {
        if (blocked.remove(word.lowercase())) save()
    }

    /** You undid autocorrect changing [typed] into [word]. */
    @Synchronized
    fun reject(typed: String, word: String) {
        // Exact compare: undoing "paris" -> "Paris" counts too (only the capitals changed).
        if (typed == word) return
        val t = typed.lowercase()
        val w = word.lowercase()
        rejected += "$t>$w"
        fixes[t]?.remove(w)
        save()
    }

    @Synchronized
    fun isRejected(typed: String, word: String) = "${typed.lowercase()}>${word.lowercase()}" in rejected

    /** Your usual fix for [typed] and how many times you've made it, or null. */
    @Synchronized
    fun best(typed: String): Pair<String, Int>? =
        fixes[typed.lowercase()]?.maxByOrNull { it.value }?.toPair()

    @Synchronized
    fun clear() {
        fixes.clear()
        rejected.clear()
        blocked.clear()
        prefs.edit().clear().apply()
    }

    private fun save() {
        val o = JSONObject()
        fixes.forEach { (t, m) -> o.put(t, JSONObject().apply { m.forEach { (w, n) -> put(w, n) } }) }
        prefs.edit().putString(KeyFixes, o.toString()).putStringSet(KeyRejected, rejected.toSet())
            .putStringSet(KeyBlocked, blocked.toSet()).apply()
    }

    /** How many typos you've taught it. */
    val size: Int @Synchronized get() = fixes.size

    companion object {
        private const val KeyFixes = "fixes"
        private const val KeyRejected = "rejected"
        private const val KeyBlocked = "blocked"
        /** The count given to fixes you add yourself. */
        const val Manual = 1000
        private const val MaxEntries = 500
        @Volatile private var shared: UserCorrections? = null

        /** The one copy shared by the keyboard and the app. */
        fun get(context: Context): UserCorrections =
            shared ?: synchronized(this) { shared ?: UserCorrections(context.applicationContext).also { shared = it } }
    }
}
