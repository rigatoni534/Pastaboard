package com.rigatoni534.pastaboard.modules

import org.json.JSONArray
import org.json.JSONObject

/** What's saved about a module: whether it's on, and the settings you changed. */
data class ModuleState(val enabled: Boolean = false, val settings: Map<String, String> = emptyMap())

/** Reads and writes [ModuleState]s as `{"calculator": {"enabled": true, "settings": {...}}}`. */
object ModuleStates {
    const val FileName = "built_in_modules.json"

    fun toJson(states: Map<String, ModuleState>): String = JSONObject().apply {
        for ((id, s) in states) put(id, JSONObject().put("enabled", s.enabled).put("settings", JSONObject(s.settings)))
    }.toString()

    /** Modules this app doesn't have are left out. */
    fun fromJson(text: String, known: Collection<String> = BuiltInModules.ids): Map<String, ModuleState> {
        val o = JSONObject(text)
        return known.filter { o.optJSONObject(it) != null }.associateWith { read(o.getJSONObject(it)) }
    }

    /** What came out of the GitHub app's list of installed modules. */
    class Imported(val states: Map<String, ModuleState>, val skipped: List<String>)

    /**
     * Reads the GitHub app's `modules/installed.json`: keeps the settings of modules that are built in
     * here, and names the ones that aren't. The modules' code files are never read.
     */
    fun fromInstalled(text: String, known: Collection<String> = BuiltInModules.ids): Imported {
        val arr = JSONArray(text)
        val states = LinkedHashMap<String, ModuleState>()
        val skipped = ArrayList<String>()
        for (i in 0 until arr.length()) {
            val o = arr.optJSONObject(i) ?: continue
            val manifest = o.optJSONObject("manifest") ?: continue
            val id = manifest.optString("id")
            if (id in known) states[id] = read(o, enabledByDefault = true) else skipped += manifest.optString("name", id)
        }
        return Imported(states, skipped)
    }

    private fun read(o: JSONObject, enabledByDefault: Boolean = false): ModuleState {
        val settings = o.optJSONObject("settings") ?: JSONObject()
        return ModuleState(
            enabled = o.optBoolean("enabled", enabledByDefault),
            settings = settings.keys().asSequence().associateWith { settings.optString(it) },
        )
    }
}
