package com.rigatoni534.pastaboard.update

import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageInstaller
import android.net.Uri
import android.provider.Settings
import com.rigatoni534.pastaboard.AppChannel
import com.rigatoni534.pastaboard.MainActivity
import com.rigatoni534.pastaboard.modules.compareVersions
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import java.io.File
import java.net.HttpURLConnection
import java.net.URL

/** A Pastaboard release on GitHub. */
data class Release(
    val version: String,
    val name: String,
    val notes: String,
    val apkUrl: String?,
    val pageUrl: String,
)

/**
 * In-app updates from GitHub Releases: find the newest release, download its APK and hand it to
 * Android's package installer (which asks the user to confirm).
 */
object Updater {
    private const val ReleasesApi = "https://api.github.com/repos/rigatoni534/Pastaboard/releases?per_page=10"
    const val ActionInstallStatus = "com.rigatoni534.pastaboard.INSTALL_STATUS"

    /**
     * The newest version for this app. Experimental comes from the website first (see
     * [ExperimentalManifests]) and from GitHub Releases only if the website can't be reached.
     */
    suspend fun latest(): Release? =
        if (AppChannel.experimental) latestExperimental()
        // Each app only sees its own channel's releases (stable "vX.Y.Z", Experimental "experimental-vN").
        else releases(::versionOf).maxWithOrNull { a, b -> compare(a.version, b.version) }

    /**
     * Experimental's version file and APK, on the website (GitHub Pages) and, as a backup, the same
     * files straight from the repository. The version file's "apk" is relative to where it was found.
     */
    private val ExperimentalManifests = listOf(
        "https://rigatoni534.github.io/Pastaboard/stuff/apks/experimental.json",
        "https://raw.githubusercontent.com/rigatoni534/pastaboard/main/stuff/apks/experimental.json",
    )

    /** The newest Pastaboard Experimental build: from the website, else GitHub Releases. */
    suspend fun latestExperimental(): Release? =
        ExperimentalManifests.firstNotNullOfOrNull { runCatching { fromManifest(it) }.getOrNull() }
            ?: releasesExperimental()

    /** Reads a version file like {"version": "v7", "name": ..., "notes": ..., "apk": "experimental.apk"}. */
    private suspend fun fromManifest(url: String): Release = withContext(Dispatchers.IO) {
        // The query only gets past caches that might still hold an older version file.
        val conn = URL(url + "?t=" + System.currentTimeMillis() / 60_000).openConnection() as HttpURLConnection
        conn.connectTimeout = 10_000
        conn.readTimeout = 15_000
        try {
            check(conn.responseCode == 200) { "$url returned ${conn.responseCode}" }
            val o = org.json.JSONObject(conn.inputStream.bufferedReader().readText())
            val version = o.getString("version")
            check(version.startsWith("v") && version.drop(1).all(Char::isDigit)) { "Bad version $version" }
            Release(
                version = version,
                name = o.optString("name", "Pastaboard Experimental $version"),
                notes = o.optString("notes"),
                apkUrl = o.optString("apk").takeIf { it.isNotEmpty() }?.let { URL(URL(url), it).toString() },
                pageUrl = o.optString("page", "https://rigatoni534.github.io/Pastaboard/"),
            )
        } finally {
            conn.disconnect()
        }
    }

    /** Experimental builds on GitHub Releases (tags like "experimental-v12"; version "v12"). */
    private suspend fun releasesExperimental(): Release? =
        releases { tag -> tag.removePrefix("experimental-v").takeIf { tag.startsWith("experimental-v") && it.isNotEmpty() && it.all(Char::isDigit) }?.let { "v$it" } }
            .maxByOrNull { it.version.removePrefix("v").toInt() }

    /** Published releases whose tag [versionOf] understands. */
    private suspend fun releases(versionOf: (String) -> String?): List<Release> = withContext(Dispatchers.IO) {
        val conn = URL(ReleasesApi).openConnection() as HttpURLConnection
        conn.setRequestProperty("Accept", "application/vnd.github+json")
        conn.connectTimeout = 15_000
        conn.readTimeout = 20_000
        try {
            check(conn.responseCode == 200) { "GitHub returned ${conn.responseCode}" }
            val arr = JSONArray(conn.inputStream.bufferedReader().readText())
            (0 until arr.length()).map { arr.getJSONObject(it) }
                .filter { !it.optBoolean("draft") }
                .mapNotNull { r ->
                    val version = versionOf(r.optString("tag_name")) ?: return@mapNotNull null
                    val assets = r.optJSONArray("assets")
                    val apk = assets?.let { a ->
                        (0 until a.length()).map { a.getJSONObject(it) }
                            .firstOrNull { it.optString("name").endsWith(".apk") }?.optString("browser_download_url")
                    }
                    Release(version, r.optString("name"), r.optString("body"), apk, r.optString("html_url"))
                }
        } finally {
            conn.disconnect()
        }
    }

    fun isNewer(release: Release, appVersion: String) = compare(release.version, appVersion) > 0

    /**
     * The version a release tag stands for in this app's channel, or null if it's for the other one.
     * Stable: "v1.0.0" / "beta-0.6.6" -> "1.0.0". Experimental: "experimental-v12" -> "v12".
     */
    private fun versionOf(tag: String): String? =
        if (AppChannel.experimental) {
            tag.removePrefix(AppChannel.experimentalTagPrefix).takeIf { tag.startsWith(AppChannel.experimentalTagPrefix) && it.all(Char::isDigit) && it.isNotEmpty() }
                ?.let { "v$it" }
        } else {
            if (tag.startsWith("experimental")) null else Regex("\\d+\\.\\d+(\\.\\d+)?").find(tag)?.value
        }

    private fun compare(a: String, b: String): Int =
        if (AppChannel.experimental) (a.removePrefix("v").toIntOrNull() ?: 0).compareTo(b.removePrefix("v").toIntOrNull() ?: 0)
        else compareVersions(a, b)

    /** Downloads the release APK, reporting progress 0..1. */
    suspend fun download(context: Context, release: Release, onProgress: (Float) -> Unit): File = withContext(Dispatchers.IO) {
        val url = requireNotNull(release.apkUrl) { "This release has no APK attached" }
        val dir = File(context.cacheDir, "updates").apply { mkdirs() }
        dir.listFiles()?.forEach { it.delete() }
        val file = File(dir, "pastaboard-${release.version}.apk")
        val conn = URL(url).openConnection() as HttpURLConnection
        conn.connectTimeout = 15_000
        conn.readTimeout = 60_000
        try {
            check(conn.responseCode == 200) { "Download failed (${conn.responseCode})" }
            val total = conn.contentLengthLong
            conn.inputStream.use { input ->
                file.outputStream().use { output ->
                    val buffer = ByteArray(64 * 1024)
                    var done = 0L
                    while (true) {
                        val n = input.read(buffer)
                        if (n < 0) break
                        output.write(buffer, 0, n)
                        done += n
                        if (total > 0) onProgress(done.toFloat() / total)
                    }
                }
            }
        } finally {
            conn.disconnect()
        }
        file
    }

    /** Android requires the user to allow installs from Pastaboard once. */
    fun canInstall(context: Context) = context.packageManager.canRequestPackageInstalls()

    fun openInstallPermission(context: Context) {
        context.startActivity(
            Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES, Uri.parse("package:${context.packageName}"))
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
        )
    }

    /**
     * Starts installing [apk] (this app, or another of ours like Pastaboard Experimental); Android
     * then shows its confirmation screen (see MainActivity).
     */
    fun install(context: Context, apk: File, packageName: String = context.packageName) {
        val installer = context.packageManager.packageInstaller
        val params = PackageInstaller.SessionParams(PackageInstaller.SessionParams.MODE_FULL_INSTALL)
            .apply { setAppPackageName(packageName) }
        val sessionId = installer.createSession(params)
        installer.openSession(sessionId).use { session ->
            session.openWrite("pastaboard.apk", 0, apk.length()).use { out ->
                apk.inputStream().use { it.copyTo(out) }
                session.fsync(out)
            }
            val status = PendingIntent.getActivity(
                context,
                sessionId,
                Intent(context, MainActivity::class.java).setAction(ActionInstallStatus).addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP),
                PendingIntent.FLAG_MUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
            )
            session.commit(status.intentSender)
        }
    }
}
