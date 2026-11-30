package com.rigatoni534.pastaboard.text

import android.content.Context
import org.json.JSONObject

/**
 * Your own autocorrections, learned from how you fix words: "teh" fixed to "the" twice means
 * autocorrect should just do it. Also remembers autocorrections you undid, so they stop happening.
 * Stored only on this device, never in password fields.
 */
class UserCorrections private constructor(context: Context) {
    private val prefs = context.applicationContext.getSharedPreferences("user_corrections", Context.MODE_PRIVATE)
    /** typed (lowercase) -> fixed word (lowercase) -> times */
    private val fixes = HashMap<String, HashMap<String, Int>>()
    /** "typed>word" pairs you undid. */
    private val rejected = HashSet<String>()

    init {
        runCatching {
            val o = JSONObject(prefs.getString(KeyFixes, "{}")!!)
            o.keys().forEach { typed ->
                val inner = o.getJSONObject(typed)
                fixes[typed] = HashMap<String, Int>().apply { inner.keys().forEach { put(it, inner.getInt(it)) } }
            }
        }
        rejected += prefs.getStringSet(KeyRejected, emptySet())!!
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
        // Keep the store small.
        if (fixes.size > MaxEntries) fixes.keys.firstOrNull()?.let { fixes.remove(it) }
        save()
    }

    /** You undid autocorrect changing [typed] into [word]. */
    @Synchronized
    fun reject(typed: String, word: String) {
        val t = typed.lowercase()
        val w = word.lowercase()
        if (t == w) return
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
        prefs.edit().clear().apply()
    }

    private fun save() {
        val o = JSONObject()
        fixes.forEach { (t, m) -> o.put(t, JSONObject().apply { m.forEach { (w, n) -> put(w, n) } }) }
        prefs.edit().putString(KeyFixes, o.toString()).putStringSet(KeyRejected, rejected.toSet()).apply()
    }

    /** How many typos you've taught it. */
    val size: Int @Synchronized get() = fixes.size

    companion object {
        private const val KeyFixes = "fixes"
        private const val KeyRejected = "rejected"
        private const val MaxEntries = 500
        @Volatile private var shared: UserCorrections? = null

        /** The one copy shared by the keyboard and the app. */
        fun get(context: Context): UserCorrections =
            shared ?: synchronized(this) { shared ?: UserCorrections(context.applicationContext).also { shared = it } }
    }
}
