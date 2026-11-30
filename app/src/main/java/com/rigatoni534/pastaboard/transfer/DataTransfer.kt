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
 * to the zip. Experimental only accepts it from an app signed with the same key, then replaces
 * its own data with it and restarts.
 */
object DataTransfer {
    const val StablePackage = "com.rigatoni534.pastaboard"
    const val ExperimentalPackage = "com.rigatoni534.pastaboard.experimental"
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

    /** True if [callingPackage] is Pastaboard signed with the same key as this app. */
    fun isTrustedCaller(context: Context, callingPackage: String?): Boolean {
        if (callingPackage == null || callingPackage == context.packageName) return false
        if (callingPackage != StablePackage && callingPackage != ExperimentalPackage) return false
        val pm = context.packageManager
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            // Our own current signing certificates; the caller must have one of them (its
            // history counts, so a key rotation still matches).
            val mine = runCatching {
                pm.getPackageInfo(context.packageName, PackageManager.GET_SIGNING_CERTIFICATES).signingInfo
            }.getOrNull() ?: return false
            val certs = if (mine.hasMultipleSigners()) mine.apkContentsSigners else mine.signingCertificateHistory.takeLast(1).toTypedArray()
            certs.any { cert ->
                val sha = MessageDigest.getInstance("SHA-256").digest(cert.toByteArray())
                runCatching { pm.hasSigningCertificate(callingPackage, sha, PackageManager.CERT_INPUT_SHA256) }.getOrDefault(false)
            }
        } else {
            pm.checkSignatures(context.packageName, callingPackage) == PackageManager.SIGNATURE_MATCH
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
