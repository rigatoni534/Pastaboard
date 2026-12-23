package com.rigatoni534.pastaboard.modules

import org.json.JSONArray
import org.json.JSONObject

/** A toolbar action a module adds. Declared in module.json so the app can show it without running code. */
data class ModuleAction(val id: String, val label: String, val icon: String)

/** A setting a module offers. The app draws it from this description, so module code never runs in the app. */
data class ModuleSetting(
    val key: String,
    val title: String,
    /** "toggle", "text", "choice", "color", "slider", "font", "code" or "section" (a heading). */
    val type: String,
    val default: String,
    val options: List<String> = emptyList(),
    val description: String = "",
    /** Slider range and step. */
    val min: Float = 0f,
    val max: Float = 1f,
    val step: Float = 0f,
    /** Slider value suffix, e.g. "dp". */
    val unit: String = "",
)

/** One built-in module, as described by its module.json. */
data class ModuleManifest(
    val id: String,
    val name: String,
    val creator: String,
    val version: String,
    val description: String,
    /** Material Symbols path data (960×960 viewport). */
    val icon: String,
    val actions: List<ModuleAction>,
    val settings: List<ModuleSetting>,
    /** What the module may do (see ModulePermissions). It gets nothing it doesn't list. */
    val permissions: List<String> = emptyList(),
) {
    companion object {
        fun fromJson(o: JSONObject): ModuleManifest = ModuleManifest(
            id = o.getString("id"),
            name = o.optString("name", o.getString("id")),
            creator = o.optString("creator", "Unknown"),
            version = o.optString("version", "1.0.0"),
            description = o.optString("description"),
            icon = o.optString("icon"),
            actions = o.optJSONArray("actions").objects().map {
                ModuleAction(it.getString("id"), it.optString("label", it.getString("id")), it.optString("icon"))
            },
            settings = o.optJSONArray("settings").objects().map {
                ModuleSetting(
                    key = it.getString("key"),
                    title = it.optString("title", it.getString("key")),
                    type = it.optString("type", "toggle"),
                    default = it.optString("default"),
                    options = it.optJSONArray("options")?.let { a -> (0 until a.length()).map(a::getString) }.orEmpty(),
                    description = it.optString("description"),
                    min = it.optDouble("min", 0.0).toFloat(),
                    max = it.optDouble("max", 1.0).toFloat(),
                    step = it.optDouble("step", 0.0).toFloat(),
                    unit = it.optString("unit"),
                )
            },
            permissions = o.optJSONArray("permissions")?.let { a -> (0 until a.length()).map(a::getString) }.orEmpty(),
        )

        private fun JSONArray?.objects(): List<JSONObject> =
            if (this == null) emptyList() else (0 until length()).mapNotNull { optJSONObject(it) }
    }
}
