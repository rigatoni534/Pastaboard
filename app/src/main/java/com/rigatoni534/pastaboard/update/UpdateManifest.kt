package com.rigatoni534.pastaboard.update

import org.json.JSONObject

/**
 * The version file the website serves, one per channel:
 *
 *   https://rigatoni534.github.io/Pastaboard/stuff/apks/stable.json
 *   https://rigatoni534.github.io/Pastaboard/stuff/apks/experimental.json
 *
 * The key names run in the same order as PastaPlayer's updater: the static file is asked first,
 * and GitHub Releases is only the fallback. [version], [apk] and [page] are the old shape; the
 * rest are optional, so an older file still reads.
 */
data class UpdateManifest(
    val version: String,
    val versionCode: Int?,
    val name: String,
    val notes: String,
    /** "apk": the APK, relative to the file's URL or absolute. */
    val apkUrl: String?,
    /** "file": the APK's name, so the release asset matches the manifest. */
    val fileName: String?,
    /** "size": bytes, checked after the download. */
    val size: Long?,
    /** "sha256": the APK's lowercase hex digest, checked after the download. */
    val sha256: String?,
    /** "published": ISO-8601 time of the release, for display and debugging. */
    val published: String?,
    val pageUrl: String,
) {
    fun toRelease() = Release(
        version = version,
        name = name,
        notes = notes,
        apkUrl = apkUrl,
        pageUrl = pageUrl,
        sha256 = sha256,
        size = size,
    )
}

object UpdateManifests {
    const val DefaultPage = "https://rigatoni534.github.io/Pastaboard/"

    /**
     * Reads a version file. [isValidVersion] says which version strings this channel understands,
     * so a stable file can't offer "v12" and an Experimental one can't offer "1.0.1".
     *
     * @throws IllegalArgumentException if the file is not a usable manifest for this channel.
     */
    fun parse(url: String, json: String, isValidVersion: (String) -> Boolean): UpdateManifest {
        val o = JSONObject(json)
        val version = o.optString("version").trim()
        require(version.isNotEmpty()) { "No version" }
        require(isValidVersion(version)) { "Version $version is not for this channel" }
        val apk = o.optString("apk").trim().takeIf { it.isNotEmpty() }?.let { resolve(url, it) }
        return UpdateManifest(
            version = version,
            versionCode = o.optString("versionCode").toIntOrNull(),
            name = o.optString("name").takeIf { it.isNotBlank() } ?: "Pastaboard $version",
            notes = o.optString("notes"),
            apkUrl = apk,
            fileName = o.optString("file").takeIf { it.isNotBlank() },
            size = o.optString("size").toLongOrNull(),
            sha256 = o.optString("sha256").trim().lowercase().takeIf { it.matches(Regex("[0-9a-f]{64}")) },
            published = o.optString("published").takeIf { it.isNotBlank() },
            pageUrl = o.optString("page").takeIf { it.isNotBlank() } ?: DefaultPage,
        )
    }

    /** An "apk" value that starts with a scheme is used as is; anything else is relative to [url]. */
    fun resolve(url: String, reference: String): String =
        if (reference.contains("://")) reference else java.net.URL(java.net.URL(url), reference).toString()

    fun isStableVersion(version: String): Boolean = Regex("\\d+\\.\\d+(\\.\\d+)?").matches(version)

    fun isExperimentalVersion(version: String): Boolean =
        version.startsWith("v") && version.length > 1 && version.drop(1).all(Char::isDigit)
}
