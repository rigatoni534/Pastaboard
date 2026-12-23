package com.rigatoni534.pastaboard.transfer

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Handler
import android.os.Looper
import android.os.Process
import androidx.annotation.DrawableRes
import com.rigatoni534.pastaboard.AppChannel
import com.rigatoni534.pastaboard.MainActivity
import com.rigatoni534.pastaboard.R
import com.rigatoni534.pastaboard.modules.BuiltInModules
import com.rigatoni534.pastaboard.modules.ModuleStates
import com.rigatoni534.pastaboard.modules.ModuleStore
import com.rigatoni534.pastaboard.settings.SettingsRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.time.LocalDateTime
import java.util.zip.ZipEntry
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream

/** One thing a .board file can hold. Each can be exported and imported on its own. */
enum class BoardPart(val id: String, val title: String, val summary: String, @param:DrawableRes val icon: Int) {
    Theme("theme", "Theme", "Colors, font, key shape, background picture and Expressives", R.drawable.ms_palette),
    Keyboard("keyboard", "Keyboard settings", "Typing, keys, sound and vibration, clipboard and the rest", R.drawable.ms_keyboard),
    Toolbar("toolbar", "Toolbar", "Your tools, the right slot and Hide toolbar", R.drawable.ms_apps),
    Touch("touch", "Smart Touch data", "Your learned key hitboxes", R.drawable.ms_touch_app),
    Text("text", "Autocorrect & autopunctuation data", "Words you added and the corrections it learned", R.drawable.ms_spellcheck),
    Stats("stats", "Usage stats", "Words, characters and typing time for every day", R.drawable.ms_bar_chart),
    Clipboard("clipboard", "Clipboard history", "Copied and pinned items", R.drawable.ms_content_paste),
    Modules("modules", "Modules", "Which modules are on, and their settings", R.drawable.ms_extension),
    Emoji("emoji", "Recent emoji", "The emoji you used last", R.drawable.ms_sentiment_satisfied),
    ;

    companion object {
        fun byId(id: String) = entries.firstOrNull { it.id == id }
    }
}

/** What's inside a .board file, read before importing. */
data class BoardInfo(val parts: Set<BoardPart>, val created: String?, val fromVersion: String?)

/**
 * .board files: a zip with a board.json saying what's inside, then one folder per [BoardPart]:
 * `settings.json` (settings, with their types), `prefs/<name>.json` (other stored values) and
 * `files/...` (files as they are).
 */
object BoardFile {
    private const val Format = 1
    private const val MaxBytes = 200L * 1024 * 1024

    private val ThemeKeys = setOf(
        "theme_mode", "dynamic_color", "seed_color", "color_style", "font_name", "amoled", "contrast", "key_shape",
        "ultra_expressive", "ultra_max", "background_image", "background_preset", "background_dim", "expressive_config",
        "key_opacity", "background_zoom", "background_x", "background_y", "key_blur",
    )
    private val ToolbarKeys = setOf("toolbar", "omni_tool", "clipboard_chip", "hide_toolbar")
    /** Never copied: whether setup is done belongs to this phone, and this app has no screenshot chip. */
    private val NeverKeys = setOf("onboarded", "screenshot_chip")

    private fun settingsFilter(part: BoardPart): ((String) -> Boolean)? = when (part) {
        BoardPart.Theme -> { k -> k in ThemeKeys }
        BoardPart.Toolbar -> { k -> k in ToolbarKeys }
        BoardPart.Keyboard -> { k -> k !in ThemeKeys && k !in ToolbarKeys && k !in NeverKeys }
        else -> null
    }

    private fun prefsOf(part: BoardPart): List<String> = when (part) {
        BoardPart.Theme -> listOf("background_presets")
        BoardPart.Text -> listOf("user_corrections", "user_words", "autopunct_learning")
        BoardPart.Stats -> listOf("typing_stats")
        BoardPart.Emoji -> listOf("emoji")
        else -> emptyList()
    }

    /** Stored values per module go along with the modules. */
    private const val ModuleStoragePrefix = "module_storage_"

    /** Built-in modules only: storage left by modules this app doesn't have isn't brought in. */
    private fun isModuleStorage(name: String) =
        name.startsWith(ModuleStoragePrefix) && name.removePrefix(ModuleStoragePrefix) in BuiltInModules.ids

    /** Where the GitHub apps' .board files list their modules. The code files beside it are never unpacked. */
    private const val InstalledList = "files/modules/installed.json"

    private fun modulesIn(dir: File): ModuleStates.Imported {
        val own = File(dir, "files/${ModuleStates.FileName}")
        val installed = File(dir, InstalledList)
        return when {
            own.exists() -> ModuleStates.Imported(ModuleStates.fromJson(own.readText()), emptyList())
            installed.exists() -> ModuleStates.fromInstalled(installed.readText())
            else -> ModuleStates.Imported(emptyMap(), emptyList())
        }
    }

    private fun filesOf(part: BoardPart): List<String> = when (part) {
        BoardPart.Theme -> listOf("keyboard_background.jpg")
        BoardPart.Touch -> listOf("touch_model.json")
        BoardPart.Clipboard -> listOf("clipboard.json")
        BoardPart.Modules -> listOf(ModuleStates.FileName)
        else -> emptyList()
    }

    fun suggestedName(): String = "Pastaboard-${java.time.LocalDate.now()}.board"

    // ---- Typed values ----------------------------------------------------------------------------

    private fun typed(map: Map<String, *>): JSONObject = JSONObject().apply {
        for ((k, v) in map) {
            val (t, value) = when (v) {
                is Boolean -> "b" to v
                is Int -> "i" to v
                is Long -> "l" to v
                is Float -> "f" to v.toDouble()
                is Double -> "d" to v
                is String -> "s" to v
                is Set<*> -> "ss" to JSONArray(v.map { it.toString() })
                else -> continue
            }
            put(k, JSONObject().put("t", t).put("v", value))
        }
    }

    private fun untyped(o: JSONObject): Map<String, Any> = buildMap {
        for (k in o.keys()) {
            val e = o.optJSONObject(k) ?: continue
            val v: Any = when (e.optString("t")) {
                "b" -> e.getBoolean("v")
                "i" -> e.getInt("v")
                "l" -> e.getLong("v")
                "f" -> e.getDouble("v").toFloat()
                "d" -> e.getDouble("v")
                "s" -> e.getString("v")
                "ss" -> e.getJSONArray("v").let { a -> (0 until a.length()).map { a.getString(it) }.toSet() }
                else -> continue
            }
            put(k, v)
        }
    }

    private fun prefsDir(context: Context) = File(context.filesDir.parentFile, "shared_prefs")

    private fun modulePrefsNames(context: Context): List<String> =
        prefsDir(context).listFiles()?.map { it.name.removeSuffix(".xml") }?.filter { it.startsWith(ModuleStoragePrefix) }.orEmpty()

    // ---- Export --------------------------------------------------------------------------------

    suspend fun export(context: Context, uri: Uri, parts: Set<BoardPart>) = withContext(Dispatchers.IO) {
        val app = context.applicationContext
        val out = app.contentResolver.openOutputStream(uri, "wt") ?: error("Couldn't open the file")
        ZipOutputStream(out.buffered()).use { zip ->
            fun put(name: String, bytes: ByteArray) {
                zip.putNextEntry(ZipEntry(name))
                zip.write(bytes)
                zip.closeEntry()
            }
            val meta = JSONObject()
                .put("format", Format)
                .put("app", "Pastaboard")
                .put("version", AppChannel.displayVersion)
                .put("created", LocalDateTime.now().withNano(0).toString())
                .put("parts", JSONArray(parts.map { it.id }))
            put("board.json", meta.toString(2).toByteArray())
            for (part in parts) {
                val base = part.id
                settingsFilter(part)?.let { keep ->
                    put("$base/settings.json", typed(SettingsRepository.exportRaw(app, keep)).toString().toByteArray())
                }
                val prefNames = prefsOf(part) + if (part == BoardPart.Modules) modulePrefsNames(app) else emptyList()
                for (name in prefNames) {
                    val all = app.getSharedPreferences(name, Context.MODE_PRIVATE).all
                    if (all.isNotEmpty()) put("$base/prefs/$name.json", typed(all).toString().toByteArray())
                }
                for (path in filesOf(part)) {
                    val f = File(app.filesDir, path)
                    f.walkTopDown().filter { it.isFile && !it.name.endsWith(".tmp") }.forEach { file ->
                        val rel = file.relativeTo(app.filesDir).invariantSeparatorsPath
                        zip.putNextEntry(ZipEntry("$base/files/$rel"))
                        file.inputStream().use { it.copyTo(zip) }
                        zip.closeEntry()
                    }
                }
            }
        }
    }

    // ---- Import --------------------------------------------------------------------------------

    /** Reads what's in a .board file without changing anything. */
    suspend fun inspect(context: Context, uri: Uri): BoardInfo = withContext(Dispatchers.IO) {
        context.contentResolver.openInputStream(uri)!!.use { raw ->
            ZipInputStream(raw.buffered()).use { zip ->
                while (true) {
                    val e = zip.nextEntry ?: break
                    if (e.name != "board.json") continue
                    val meta = JSONObject(zip.readBytes().toString(Charsets.UTF_8))
                    require(meta.optString("app") == "Pastaboard") { "This isn't a Pastaboard .board file" }
                    require(meta.optInt("format") <= Format) { "This .board file is from a newer Pastaboard. Update first." }
                    val ids = meta.optJSONArray("parts") ?: JSONArray()
                    val parts = (0 until ids.length()).mapNotNull { BoardPart.byId(ids.getString(it)) }.toSet()
                    return@withContext BoardInfo(parts, meta.optString("created").ifEmpty { null }, meta.optString("version").ifEmpty { null })
                }
            }
        }
        error("This isn't a Pastaboard .board file")
    }

    /**
     * Replaces the chosen parts of your data with the ones in the file. Restart afterwards.
     * Returns the names of modules in the file that aren't built into this app.
     */
    suspend fun import(context: Context, uri: Uri, parts: Set<BoardPart>): List<String> = withContext(Dispatchers.IO) {
        val app = context.applicationContext
        val staging = File(app.cacheDir, "board-import").apply { deleteRecursively(); mkdirs() }
        val stagingPath = staging.canonicalPath + File.separator
        var total = 0L
        // Unpack the chosen parts first, so a broken file changes nothing.
        app.contentResolver.openInputStream(uri)!!.use { raw ->
            ZipInputStream(raw.buffered()).use { zip ->
                while (true) {
                    val e = zip.nextEntry ?: break
                    val name = e.name
                    if (e.isDirectory || name == "board.json") continue
                    val part = BoardPart.byId(name.substringBefore('/')) ?: continue
                    if (part !in parts) continue
                    require(".." !in name.split('/') && !name.startsWith("/")) { "Unexpected file: $name" }
                    val rest = name.substringAfter('/')
                    // Google Play doesn't allow bringing in code, so module files stay in the zip.
                    if (part == BoardPart.Modules && rest.startsWith("files/modules/") && rest != InstalledList) continue
                    val allowed = rest == "settings.json" || (part == BoardPart.Modules && rest == InstalledList) ||
                        (rest.startsWith("prefs/") && rest.count { it == '/' } == 1) ||
                        (rest.startsWith("files/") && filesOf(part).any { root -> rest.removePrefix("files/").let { it == root || it.startsWith("$root/") } })
                    require(allowed) { "Unexpected file: $name" }
                    val target = File(staging, name).canonicalFile
                    require(target.path.startsWith(stagingPath)) { "Unexpected file: $name" }
                    target.parentFile?.mkdirs()
                    target.outputStream().use { o ->
                        val buf = ByteArray(64 * 1024)
                        while (true) {
                            val n = zip.read(buf)
                            if (n < 0) break
                            total += n
                            require(total <= MaxBytes) { "The file is too big" }
                            o.write(buf, 0, n)
                        }
                    }
                }
            }
        }
        // Check it all reads before swapping anything in.
        val modules = modulesIn(File(staging, BoardPart.Modules.id))
        for (part in parts) {
            val dir = File(staging, part.id)
            File(dir, "settings.json").takeIf { it.exists() }?.let { JSONObject(it.readText()) }
            File(dir, "prefs").listFiles()?.forEach { JSONObject(it.readText()) }
        }

        for (part in parts) {
            val dir = File(staging, part.id)
            settingsFilter(part)?.let { keep ->
                val f = File(dir, "settings.json")
                if (f.exists()) SettingsRepository.importRaw(app, keep, untyped(JSONObject(f.readText())))
            }
            // Stored values: the part's own go, the file's take their place.
            val existing = prefsOf(part) + if (part == BoardPart.Modules) modulePrefsNames(app) else emptyList()
            for (name in existing) app.getSharedPreferences(name, Context.MODE_PRIVATE).edit().clear().commit()
            File(dir, "prefs").listFiles()?.forEach { f ->
                val name = f.name.removeSuffix(".json")
                if (name !in prefsOf(part) && !(part == BoardPart.Modules && isModuleStorage(name))) return@forEach
                val edit = app.getSharedPreferences(name, Context.MODE_PRIVATE).edit().clear()
                for ((k, v) in untyped(JSONObject(f.readText()))) {
                    when (v) {
                        is Boolean -> edit.putBoolean(k, v)
                        is Int -> edit.putInt(k, v)
                        is Long -> edit.putLong(k, v)
                        is Float -> edit.putFloat(k, v)
                        is Double -> edit.putFloat(k, v.toFloat())
                        is String -> edit.putString(k, v)
                        is Set<*> -> edit.putStringSet(k, v.map { it.toString() }.toSet())
                    }
                }
                edit.commit()
            }
            if (part == BoardPart.Modules) {
                ModuleStore.replaceStates(app, modules.states)
                continue
            }
            // Files: replace the part's files with the file's.
            for (root in filesOf(part)) {
                val current = File(app.filesDir, root)
                current.walkBottomUp().forEach { it.setWritable(true); it.delete() }
                val incoming = File(dir, "files/$root")
                if (incoming.exists()) incoming.copyRecursively(current, overwrite = true)
            }
        }
        staging.deleteRecursively()
        modules.skipped
    }

    /** Starts Pastaboard fresh, so everything loads what was just imported. */
    fun restart(context: Context) {
        val app = context.applicationContext
        // A tiny activity in its own process ends this one and opens Pastaboard again.
        app.startActivity(
            Intent(app, RestartActivity::class.java)
                .putExtra(RestartActivity.ExtraPid, Process.myPid())
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
        )
    }
}

/** Runs in its own process: stops the main one, then starts Pastaboard fresh. */
class RestartActivity : android.app.Activity() {
    override fun onCreate(savedInstanceState: android.os.Bundle?) {
        super.onCreate(savedInstanceState)
        val pid = intent.getIntExtra(ExtraPid, -1)
        if (pid > 0 && pid != Process.myPid()) Process.killProcess(pid)
        Handler(Looper.getMainLooper()).postDelayed({
            startActivity(Intent(this, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK))
            finish()
            Process.killProcess(Process.myPid())
        }, 300)
    }

    companion object {
        const val ExtraPid = "pid"
    }
}
