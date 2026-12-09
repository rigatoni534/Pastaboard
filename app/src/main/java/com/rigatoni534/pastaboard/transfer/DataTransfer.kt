package com.rigatoni534.pastaboard.transfer

import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import androidx.core.content.FileProvider
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.security.MessageDigest
import java.util.zip.ZipEntry
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream

/**
 * Copies your Pastaboard data (settings, learned typing, touch data, stats, clipboard history,
 * modules, background picture) from stable Pastaboard into Pastaboard Experimental.
 *
 * Stable zips its data and opens Experimental's [ImportActivity] with a one-time read-only link
 * to the zip. Experimental checks who sent it (see [Sender]), asks first (with a warning if the
 * sender isn't verified Pastaboard, which is how forks can still copy data across), then replaces
 * its own data with it and restarts.
 */
object DataTransfer {
    const val StablePackage = "com.rigatoni534.pastaboard"
    const val ExperimentalPackage = "com.rigatoni534.pastaboard.experimental"
    const val LitePackage = "com.rigatoni534.pastaboard.lite"
    const val ActionImport = "com.rigatoni534.pastaboard.IMPORT_DATA"

    /** What gets copied: everything in these two folders of the app's private storage. */
    private val Roots = listOf("files", "shared_prefs")
    /** Except these (per-app bookkeeping, or things that make no sense to copy). */
    private val Skip = listOf("files/transfer", "shared_prefs/app.xml")
    /** Libraries' own files (install IDs, downloaded translation models) stay with each app. */
    private val LibraryPrefixes = listOf("com.google", "Firebase", "PersistedInstallation", "generatefid", "mlkit")

    private fun skipped(name: String): Boolean {
        if (Skip.any { name == it || name.startsWith("$it/") } || name.endsWith(".tmp")) return true
        val top = name.substringAfter('/').substringBefore('/')
        return LibraryPrefixes.any { top.startsWith(it, ignoreCase = true) }
    }
    private const val MaxBytes = 200L * 1024 * 1024

    fun isExperimentalApp(context: Context) = context.packageName == ExperimentalPackage

    /** The other Pastaboard: Experimental from stable, stable from Experimental. */
    fun otherApp(context: Context) = if (isExperimentalApp(context)) StablePackage else ExperimentalPackage

    fun isInstalled(context: Context, pkg: String): Boolean =
        runCatching { context.packageManager.getPackageInfo(pkg, 0) }.isSuccess

    // ---- Stable side -------------------------------------------------------------------------

    /** Zips this app's data and returns an intent that opens the other app's import screen with it. */
    suspend fun exportIntent(context: Context, target: String = otherApp(context)): Intent = withContext(Dispatchers.IO) {
        val dataDir = context.filesDir.parentFile!!
        val dir = File(context.cacheDir, "transfer").apply { mkdirs() }
        dir.listFiles()?.forEach { it.delete() }
        val zip = File(dir, "pastaboard-data.zip")
        ZipOutputStream(zip.outputStream().buffered()).use { out ->
            for (root in Roots) {
                val base = File(dataDir, root)
                base.walkTopDown().filter { it.isFile }.forEach { f ->
                    val name = f.relativeTo(dataDir).invariantSeparatorsPath
                    if (skipped(name)) return@forEach
                    out.putNextEntry(ZipEntry(name))
                    f.inputStream().use { it.copyTo(out) }
                    out.closeEntry()
                }
            }
        }
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.transfer", zip)
        Intent(ActionImport)
            .setClassName(target, ImportActivity::class.java.name)
            .setDataAndType(uri, "application/zip")
            .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
    }

    // ---- Experimental side -------------------------------------------------------------------

    /**
     * SHA-256 of the certificate official Pastaboard releases are signed with (the "CN=Pastaboard"
     * release key, which stable 1.0 and later use). Experimental counts stable Pastaboard signed with
     * it as verified even when Experimental itself was signed with a different (say, temporary) key.
     */
    private val OfficialReleaseCert = hex("1f6365623e4c6cbbef117c3f2d755dad468522910d2969223131ea651f77ae79")

    private fun hex(s: String) = ByteArray(s.length / 2) { s.substring(it * 2, it * 2 + 2).toInt(16).toByte() }

    /** How far the app sending data can be trusted. Every kind can still copy, after a warning. */
    enum class Sender {
        /** Pastaboard (or another app) signed with this app's key, or official stable Pastaboard. */
        Verified,
        /** Called Pastaboard, but signed with a different key: a test build, someone else's build, or a fake. */
        DifferentKey,
        /** Not Pastaboard, and a different key: a fork, or any other app. */
        NotPastaboard,
        /** The sender didn't say who it is. */
        Unknown,
    }

    fun checkSender(context: Context, callingPackage: String?): Sender {
        if (callingPackage == null || callingPackage == context.packageName) return Sender.Unknown
        val pastaboard = callingPackage == StablePackage || callingPackage == ExperimentalPackage || callingPackage == LitePackage
        if (sameKey(context, callingPackage)) return Sender.Verified
        if (isExperimentalApp(context) && callingPackage == StablePackage && hasCert(context, callingPackage, OfficialReleaseCert)) {
            return Sender.Verified
        }
        return if (pastaboard) Sender.DifferentKey else Sender.NotPastaboard
    }

    /** The sending app's name, for the warning ("Pastaboard", "My Board"...), or its package name. */
    fun appName(context: Context, pkg: String): String = runCatching {
        val pm = context.packageManager
        pm.getApplicationLabel(pm.getApplicationInfo(pkg, 0)).toString()
    }.getOrDefault(pkg)

    private fun hasCert(context: Context, pkg: String, sha256: ByteArray): Boolean =
        Build.VERSION.SDK_INT >= Build.VERSION_CODES.P &&
            runCatching { context.packageManager.hasSigningCertificate(pkg, sha256, PackageManager.CERT_INPUT_SHA256) }.getOrDefault(false)

    /** True if [pkg] is signed with this app's current key (its key history counts, so a rotation still matches). */
    private fun sameKey(context: Context, pkg: String): Boolean {
        val pm = context.packageManager
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            val mine = runCatching {
                pm.getPackageInfo(context.packageName, PackageManager.GET_SIGNING_CERTIFICATES).signingInfo
            }.getOrNull() ?: return false
            val certs = if (mine.hasMultipleSigners()) mine.apkContentsSigners else mine.signingCertificateHistory.takeLast(1).toTypedArray()
            certs.any { cert -> hasCert(context, pkg, MessageDigest.getInstance("SHA-256").digest(cert.toByteArray())) }
        } else {
            runCatching { pm.checkSignatures(context.packageName, pkg) == PackageManager.SIGNATURE_MATCH }.getOrDefault(false)
        }
    }

    /** Replaces this app's data with the zip at [uri]. Throws if the zip is invalid. */
    suspend fun import(context: Context, uri: Uri) = withContext(Dispatchers.IO) {
        val dataDir = context.filesDir.parentFile!!.canonicalFile
        val staging = File(context.cacheDir, "import").apply { deleteRecursively(); mkdirs() }
        var total = 0L
        // Unpack to a staging folder first, so a broken zip changes nothing.
        context.contentResolver.openInputStream(uri)!!.use { raw ->
            ZipInputStream(raw.buffered()).use { zip ->
                while (true) {
                    val entry = zip.nextEntry ?: break
                    val name = entry.name
                    require(!entry.isDirectory && Roots.any { name.startsWith("$it/") } && ".." !in name.split('/')) { "Unexpected file in the data: $name" }
                    if (skipped(name)) continue
                    val target = File(staging, name).canonicalFile
                    require(target.path.startsWith(staging.canonicalPath + File.separator)) { "Unexpected file in the data: $name" }
                    target.parentFile?.mkdirs()
                    target.outputStream().use { out ->
                        val buf = ByteArray(64 * 1024)
                        while (true) {
                            val n = zip.read(buf)
                            if (n < 0) break
                            total += n
                            require(total <= MaxBytes) { "The data is too big" }
                            out.write(buf, 0, n)
                        }
                    }
                }
            }
        }
        require(File(staging, "files").exists() || File(staging, "shared_prefs").exists()) { "No Pastaboard data found" }
        // Swap it in: our own copies of these folders go, the imported ones take their place.
        for (root in Roots) {
            val incoming = File(staging, root)
            if (!incoming.exists()) continue
            val current = File(dataDir, root)
            current.listFiles()?.forEach { f ->
                val name = f.relativeTo(dataDir).invariantSeparatorsPath
                if (!skipped(name)) f.deleteRecursively()
            }
            incoming.copyRecursively(current, overwrite = true)
        }
        staging.deleteRecursively()
    }
}
