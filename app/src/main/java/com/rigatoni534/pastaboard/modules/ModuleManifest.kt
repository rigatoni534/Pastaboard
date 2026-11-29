package com.rigatoni534.pastaboard.modules

import org.json.JSONArray
import org.json.JSONObject

/** A toolbar action a module adds. Declared in index.json so the app can show it without running code. */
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

/** One downloadable version of a module (index.json "versions"). */
data class ModuleVersion(
    val version: String,
    val file: String,
    val sha256: String,
    val minPastaboard: String,
    val maxPastaboard: String,
    val api: Int,
    val updated: String,
    val changes: String,
) {
    fun toJson(): JSONObject = JSONObject()
        .put("version", version).put("file", file).put("sha256", sha256)
        .put("supports", JSONObject().put("min", minPastaboard).put("max", maxPastaboard))
        .put("api", api).put("updated", updated).put("changes", changes)

    companion object {
        fun fromJson(o: JSONObject): ModuleVersion {
            val supports = o.optJSONObject("supports")
            return ModuleVersion(
                version = o.getString("version"),
                file = o.getString("file"),
                sha256 = o.getString("sha256").lowercase(),
                minPastaboard = supports?.optString("min").orEmpty().ifBlank { "0.0.0" },
                maxPastaboard = supports?.optString("max").orEmpty(),
                api = o.optInt("api", 1),
                updated = o.optString("updated"),
                changes = o.optString("changes"),
            )
        }
    }
}

/** One module, as listed in a repo's index.json. */
data class ModuleManifest(
    val id: String,
    val name: String,
    val creator: String,
    val version: String,
    val description: String,
    /** Material Symbols path data (960×960 viewport). */
    val icon: String,
    /** Oldest Pastaboard version it supports, e.g. "0.3.0". */
    val minPastaboard: String,
    /** Newest supported Pastaboard version, or "" for no upper limit. */
    val maxPastaboard: String,
    val api: Int,
    /** URL of the DEX jar, relative to the repo's index.json or absolute. */
    val file: String,
    val sha256: String,
    /** Fully qualified class implementing PastaboardModule. */
    val entry: String,
    val updated: String,
    val actions: List<ModuleAction>,
    val settings: List<ModuleSetting>,
    /** The index.json this came from. */
    val repo: String,
    /** Permissions the module asks for (see ModulePermissions). */
    val permissions: List<String> = emptyList(),
    /** Marked verified in its listing. Only trusted when it comes from the official repo. */
    val verifiedFlag: Boolean = false,
    /** Phrase an unverified module's user must type to install it (proves they read what it does). */
    val confirmPhrase: String = "",
    /** Every version the repo offers, newest first (always includes this one). */
    val versions: List<ModuleVersion> = emptyList(),
) {
    /** Verified = made by Pastaboard's developer: listed as verified in the official repo. */
    val verified: Boolean get() = verifiedFlag && repo == OfficialRepo

    /** The phrase to type before installing an unverified module. */
    val installPhrase: String get() = confirmPhrase.ifBlank { "install ${name.lowercase()}" }

    /** This manifest switched to one of its other [versions]. */
    fun withVersion(v: ModuleVersion) = copy(
        version = v.version, file = v.file, sha256 = v.sha256, minPastaboard = v.minPastaboard,
        maxPastaboard = v.maxPastaboard, api = v.api, updated = v.updated,
    )

    val supportedRange: String
        get() = if (maxPastaboard.isBlank()) "$minPastaboard and newer" else "$minPastaboard – $maxPastaboard"

    fun toJson(): JSONObject = JSONObject()
        .put("id", id).put("name", name).put("creator", creator).put("version", version)
        .put("description", description).put("icon", icon)
        .put("supports", JSONObject().put("min", minPastaboard).put("max", maxPastaboard))
        .put("api", api).put("file", file).put("sha256", sha256).put("entry", entry).put("updated", updated)
        .put("actions", JSONArray(actions.map { JSONObject().put("id", it.id).put("label", it.label).put("icon", it.icon) }))
        .put("settings", JSONArray(settings.map {
            JSONObject().put("key", it.key).put("title", it.title).put("type", it.type).put("default", it.default)
                .put("options", JSONArray(it.options)).put("description", it.description)
                .put("min", it.min.toDouble()).put("max", it.max.toDouble()).put("step", it.step.toDouble()).put("unit", it.unit)
        }))
        .put("repo", repo)
        .put("permissions", JSONArray(permissions))
        .put("verified", verifiedFlag)
        .put("confirmPhrase", confirmPhrase)
        .put("versions", JSONArray(versions.map { it.toJson() }))

    companion object {
        fun fromJson(o: JSONObject, repo: String = o.optString("repo")): ModuleManifest {
            val supports = o.optJSONObject("supports")
            return ModuleManifest(
                id = o.getString("id"),
                name = o.optString("name", o.getString("id")),
                creator = o.optString("creator", "Unknown"),
                version = o.optString("version", "1.0.0"),
                description = o.optString("description"),
                icon = o.optString("icon"),
                minPastaboard = supports?.optString("min").orEmpty().ifBlank { "0.0.0" },
                maxPastaboard = supports?.optString("max").orEmpty(),
                api = o.optInt("api", 1),
                file = o.getString("file"),
                sha256 = o.getString("sha256").lowercase(),
                entry = o.getString("entry"),
                updated = o.optString("updated"),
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
                repo = repo,
                permissions = o.optJSONArray("permissions")?.let { a -> (0 until a.length()).map(a::getString) }.orEmpty(),
                verifiedFlag = o.optBoolean("verified", false),
                confirmPhrase = o.optString("confirmPhrase"),
                versions = o.optJSONArray("versions").objects().map(ModuleVersion::fromJson)
                    .ifEmpty {
                        listOf(
                            ModuleVersion(
                                o.optString("version", "1.0.0"), o.getString("file"), o.getString("sha256").lowercase(),
                                supports?.optString("min").orEmpty().ifBlank { "0.0.0" }, supports?.optString("max").orEmpty(),
                                o.optInt("api", 1), o.optString("updated"), "",
                            ),
                        )
                    }
                    .sortedWith { a, b -> compareVersions(b.version, a.version) },
            )
        }

        private fun JSONArray?.objects(): List<JSONObject> =
            if (this == null) emptyList() else (0 until length()).mapNotNull { optJSONObject(it) }
    }
}

/** Compares versions like "0.3.0-beta" numerically (suffixes ignored). */
fun compareVersions(a: String, b: String): Int {
    fun parts(v: String) = v.substringBefore('-').split('.').map { it.toIntOrNull() ?: 0 }
    val pa = parts(a)
    val pb = parts(b)
    for (i in 0 until maxOf(pa.size, pb.size)) {
        val d = pa.getOrElse(i) { 0 } - pb.getOrElse(i) { 0 }
        if (d != 0) return d
    }
    return 0
}
