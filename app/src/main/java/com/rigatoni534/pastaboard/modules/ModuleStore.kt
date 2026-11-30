package com.rigatoni534.pastaboard.modules

import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.setValue
import com.rigatoni534.pastaboard.module.api.ModuleApi
import com.rigatoni534.pastaboard.module.api.ModulePermissions
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.net.HttpURLConnection
import java.net.URI
import java.net.URL
import java.security.MessageDigest

/** An installed module: its manifest, whether it's on, and its settings values. */
data class InstalledModule(
    val manifest: ModuleManifest,
    val enabled: Boolean,
    val settings: Map<String, String>,
    /** Permissions the user allows (a subset of what the module asks for). */
    val granted: Set<String> = manifest.permissions.toSet(),
) {
    fun setting(key: String): String? =
        settings[key] ?: manifest.settings.firstOrNull { it.key == key }?.default
}

const val OfficialRepo = "https://raw.githubusercontent.com/rigatoni534/pastaboard-modules/main/index.json"

/**
 * Downloads, verifies and keeps track of modules. Shared by the app (which manages modules) and
 * the keyboard (which runs the enabled ones); both live in the same process.
 */
object ModuleStore {
    /** Bumped on every change, so the keyboard knows to reload modules. */
    var version by mutableIntStateOf(0)
        private set

    /** Why a module failed to load in the keyboard (shown in the Modules tab). */
    val loadErrors = mutableStateMapOf<String, String>()

    /** Pastaboard's version name, e.g. "0.3.0-beta". */
    var appVersion: String = "0.0.0"
        private set

    private var dir: File? = null
    private var appContext: Context? = null
    private val installed = LinkedHashMap<String, InstalledModule>()

    @Synchronized
    fun init(context: Context) {
        if (dir != null) return
        appContext = context.applicationContext
        // Experimental builds are numbered v1, v2...; modules compare against the stable version they're based on.
        appVersion = com.rigatoni534.pastaboard.AppChannel.baseVersion
        dir = File(context.filesDir, "modules").apply { mkdirs() }
        runCatching {
            val arr = JSONArray(File(dir, "installed.json").readText())
            for (i in 0 until arr.length()) {
                val o = arr.getJSONObject(i)
                val stored = o.getJSONObject("manifest")
                // Installed before permissions existed (0.4.x): they had full access, keep it.
                val m = ModuleManifest.fromJson(stored).let {
                    if (stored.has("permissions")) it else it.copy(permissions = ModulePermissions.all)
                }
                val settings = o.optJSONObject("settings")?.let { s -> s.keys().asSequence().associateWith { s.getString(it) } }.orEmpty()
                val granted = o.optJSONArray("granted")?.let { a -> (0 until a.length()).map(a::getString).toSet() }
                    ?: m.permissions.toSet()
                installed[m.id] = InstalledModule(m, o.optBoolean("enabled", true), settings, granted)
            }
        }
        version++
    }

    fun all(): List<InstalledModule> = installed.values.toList()
    fun get(id: String): InstalledModule? = installed[id]
    fun jarFile(id: String): File = File(dir, "$id.jar")

    // ---- Repos -------------------------------------------------------------------------------

    private fun prefs() = appContext!!.getSharedPreferences("module_repos", Context.MODE_PRIVATE)

    fun repos(): List<String> =
        listOf(OfficialRepo) + prefs().getString("repos", "")!!.split('\n').filter { it.isNotBlank() && it != OfficialRepo }

    /** Accepts an index.json URL or a GitHub repo URL (github.com/user/repo). */
    fun addRepo(input: String): String? {
        val url = normalizeRepoUrl(input.trim()) ?: return null
        val list = repos().drop(1).toMutableList()
        if (url !in list && url != OfficialRepo) list += url
        prefs().edit().putString("repos", list.joinToString("\n")).apply()
        version++
        return url
    }

    fun removeRepo(url: String) {
        prefs().edit().putString("repos", repos().drop(1).filter { it != url }.joinToString("\n")).apply()
        version++
    }

    fun normalizeRepoUrl(input: String): String? {
        if (!input.startsWith("https://")) return null
        val gh = Regex("^https://github\\.com/([^/]+)/([^/#?]+?)(?:\\.git)?/?$").find(input)
        if (gh != null) return "https://raw.githubusercontent.com/${gh.groupValues[1]}/${gh.groupValues[2]}/main/index.json"
        return input
    }

    /** Fetches every repo's index. Repos that fail are reported in the second list. */
    suspend fun fetchAll(): Pair<List<ModuleManifest>, List<String>> = withContext(Dispatchers.IO) {
        val modules = ArrayList<ModuleManifest>()
        val failed = ArrayList<String>()
        for (repo in repos()) {
            runCatching {
                val o = JSONObject(download(repo).decodeToString())
                val arr = o.getJSONArray("modules")
                for (i in 0 until arr.length()) modules += ModuleManifest.fromJson(arr.getJSONObject(i), repo)
            }.onFailure { failed += repo }
        }
        modules to failed
    }

    // ---- Install / manage ----------------------------------------------------------------------

    fun isCompatible(m: ModuleManifest, appVersion: String): Boolean =
        m.api == ModuleApi.VERSION &&
            compareVersions(appVersion, m.minPastaboard) >= 0 &&
            (m.maxPastaboard.isBlank() || compareVersions(appVersion, m.maxPastaboard) <= 0)

    /**
     * Downloads the module (or one of its other [version]s), checks its SHA-256 against the repo
     * listing, and installs it.
     */
    suspend fun install(listing: ModuleManifest, version: ModuleVersion? = null) = withContext(Dispatchers.IO) {
        val m = if (version != null) listing.withVersion(version) else listing
        val url = URI(m.repo).resolve(m.file).toString()
        check(url.startsWith("https://")) { "Modules can only be downloaded over HTTPS" }
        val bytes = download(url)
        val hash = MessageDigest.getInstance("SHA-256").digest(bytes).joinToString("") { "%02x".format(it) }
        check(hash == m.sha256) { "The downloaded file doesn't match the repo's checksum" }
        val target = jarFile(m.id)
        if (target.exists()) {
            target.setWritable(true)
            target.delete()
        }
        target.writeBytes(bytes)
        // Android 14+ only loads code from read-only files.
        target.setReadOnly()
        withContext(Dispatchers.Main) {
            val old = installed[m.id]
            // Verified modules get everything they ask for; others keep what the user allowed,
            // plus nothing new until the user grants it.
            val granted = when {
                m.verified -> m.permissions.toSet()
                old != null -> old.granted intersect m.permissions.toSet()
                else -> m.permissions.toSet() - ModulePermissions.INTERNET
            }
            installed[m.id] = InstalledModule(m, old?.enabled ?: true, old?.settings.orEmpty(), granted)
            save()
        }
    }

    fun uninstall(id: String) {
        installed.remove(id)
        jarFile(id).apply { setWritable(true); delete() }
        save()
    }

    fun setEnabled(id: String, enabled: Boolean) {
        installed[id]?.let { installed[id] = it.copy(enabled = enabled) }
        save()
    }

    fun setGranted(id: String, permission: String, granted: Boolean) {
        installed[id]?.let { installed[id] = it.copy(granted = if (granted) it.granted + permission else it.granted - permission) }
        save()
    }

    fun setSetting(id: String, key: String, value: String) {
        installed[id]?.let { installed[id] = it.copy(settings = it.settings + (key to value)) }
        save()
    }

    private fun save() {
        val arr = JSONArray(installed.values.map {
            JSONObject().put("manifest", it.manifest.toJson()).put("enabled", it.enabled).put("settings", JSONObject(it.settings))
                .put("granted", JSONArray(it.granted.toList()))
        })
        File(dir, "installed.json").writeText(arr.toString())
        version++
    }

    private fun download(url: String): ByteArray {
        val conn = URL(url).openConnection() as HttpURLConnection
        conn.connectTimeout = 15_000
        conn.readTimeout = 30_000
        conn.setRequestProperty("Cache-Control", "no-cache")
        try {
            check(conn.responseCode == 200) { "HTTP ${conn.responseCode}" }
            return conn.inputStream.use { it.readBytes() }
        } finally {
            conn.disconnect()
        }
    }
}
