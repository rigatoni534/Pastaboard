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
import java.security.MessageDigest

/**
 * A Pastaboard release: from the website's version file, or from GitHub Releases.
 *
 * [sha256] and [size] come from the website file and are checked after the download. They are
 * null for a release found through the GitHub API, which has no checksum of its own.
 */
data class Release(
    val version: String,
    val name: String,
    val notes: String,
    val apkUrl: String?,
    val pageUrl: String,
    val sha256: String? = null,
    val size: Long? = null,
)

/**
 * In-app updates: the website's version file first (GitHub Pages, then the same file on
 * raw.githubusercontent.com), GitHub Releases only as the fallback. Downloading and installing
 * are unchanged: the APK goes to Android's package installer, which asks the user to confirm.
 *
 * The source order and the 10-second timeouts copy PastaPlayer's GitHub config reader
 * (data/github/GitHubAnnouncementPropertiesService.kt): ask the static file, treat a missing or
 * broken file as "no answer" instead of an error, and never let it block the normal path.
 */
object Updater {
    private const val ReleasesApi = "https://api.github.com/repos/rigatoni534/Pastaboard/releases?per_page=30"
    const val ActionInstallStatus = "com.rigatoni534.pastaboard.INSTALL_STATUS"

    /** The website's version files for this channel; the second is a backup for a Pages outage. */
    private val StableManifests = listOf(
        "https://rigatoni534.github.io/Pastaboard/stuff/apks/stable.json",
        "https://raw.githubusercontent.com/rigatoni534/Pastaboard/main/stuff/apks/stable.json",
    )
    private val ExperimentalManifests = listOf(
        "https://rigatoni534.github.io/Pastaboard/stuff/apks/experimental.json",
        "https://raw.githubusercontent.com/rigatoni534/Pastaboard/main/stuff/apks/experimental.json",
    )

    /**
     * The newest version for this app, or null if nothing newer is known.
     *
     * The website is asked first. Its answer is used only when it is newer than [appVersion];
     * a missing file, a broken one, or one that is older than what the phone runs all fall back
     * to GitHub Releases, so a stale file can never hide an update.
     */
    suspend fun latest(appVersion: String): Release? =
        chooseNewest(appVersion, siteRelease()) { releasesLatest() }

    /**
     * The choice between the two sources, kept pure so it can be tested: the website's release if
     * it is newer than the installed version, otherwise whatever Releases answers.
     */
    internal inline fun chooseNewest(appVersion: String, site: Release?, releases: () -> Release?): Release? =
        if (site != null && isNewer(site, appVersion)) site else releases()

    /**
     * The newest Pastaboard Experimental build, for the stable app's "Try Experimental" card:
     * the website's file first, GitHub Releases as the fallback.
     */
    suspend fun latestExperimental(): Release? = siteRelease() ?: releasesExperimental()

    /** The website's version file for this channel, or null if it can't be read. */
    private suspend fun siteRelease(): Release? {
        val experimental = AppChannel.experimental
        val urls = if (experimental) ExperimentalManifests else StableManifests
        val isValidVersion: (String) -> Boolean =
            if (experimental) UpdateManifests::isExperimentalVersion else UpdateManifests::isStableVersion
        return urls.firstNotNullOfOrNull { url ->
            runCatching { fetchManifest(url, isValidVersion) }.getOrNull()
        }
    }

    private suspend fun fetchManifest(url: String, isValidVersion: (String) -> Boolean): Release =
        withContext(Dispatchers.IO) {
            // The query only gets past caches that might still hold an older version file.
            val conn = URL(url + "?t=" + System.currentTimeMillis() / 60_000).openConnection() as HttpURLConnection
            conn.connectTimeout = 10_000
            conn.readTimeout = 10_000
            try {
                check(conn.responseCode == 200) { "$url returned ${conn.responseCode}" }
                UpdateManifests.parse(url, conn.inputStream.bufferedReader().readText(), isValidVersion).toRelease()
            } finally {
                conn.disconnect()
            }
        }

    /** Everything on Releases that belongs to this app's channel; the newest one. */
    private suspend fun releasesLatest(): Release? =
        releases(::versionOf).maxWithOrNull { a, b -> compare(a.version, b.version) }

    /** Experimental builds on GitHub Releases (tags like "experimental-v12"; version "v12"). */
    private suspend fun releasesExperimental(): Release? =
        releases(::experimentalVersionOf).maxByOrNull { it.version.removePrefix("v").toInt() }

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
            experimentalVersionOf(tag)
        } else {
            if (tag.startsWith("experimental")) null else Regex("\\d+\\.\\d+(\\.\\d+)?").find(tag)?.value
        }

    private fun experimentalVersionOf(tag: String): String? =
        tag.removePrefix(AppChannel.experimentalTagPrefix)
            .takeIf { tag.startsWith(AppChannel.experimentalTagPrefix) && it.isNotEmpty() && it.all(Char::isDigit) }
            ?.let { "v$it" }

    private fun compare(a: String, b: String): Int =
        if (AppChannel.experimental) (a.removePrefix("v").toIntOrNull() ?: 0).compareTo(b.removePrefix("v").toIntOrNull() ?: 0)
        else compareVersions(a, b)

    /**
     * Downloads the release APK, reporting progress 0..1. When the release came from the website,
     * its size and SHA-256 are checked before the file is returned.
     */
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
        val expectedSize = release.size
        check(expectedSize == null || file.length() == expectedSize) {
            "Download is ${file.length()} bytes, the website says $expectedSize"
        }
        val expectedSha = release.sha256
        if (expectedSha != null) {
            check(sha256Hex(file) == expectedSha) { "The download does not match the website's SHA-256" }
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

    /** The lowercase hex SHA-256 of [bytes]; the same digest the website file carries. */
    internal fun sha256Hex(bytes: ByteArray): String =
        MessageDigest.getInstance("SHA-256").digest(bytes).joinToString("") { "%02x".format(it) }

    /** Streaming SHA-256, so a 45 MB APK never has to sit in memory as one array. */
    private fun sha256Hex(file: File): String {
        val digest = MessageDigest.getInstance("SHA-256")
        file.inputStream().use { input ->
            val buffer = ByteArray(64 * 1024)
            while (true) {
                val n = input.read(buffer)
                if (n < 0) break
                digest.update(buffer, 0, n)
            }
        }
        return digest.digest().joinToString("") { "%02x".format(it) }
    }
}
