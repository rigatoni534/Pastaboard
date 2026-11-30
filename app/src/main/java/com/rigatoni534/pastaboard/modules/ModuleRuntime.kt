package com.rigatoni534.pastaboard.modules

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.rigatoni534.pastaboard.ime.tools.ToolbarItem
import com.rigatoni534.pastaboard.ime.tools.moduleActionId
import com.rigatoni534.pastaboard.module.api.KeyboardValues
import com.rigatoni534.pastaboard.module.api.ModuleApi
import com.rigatoni534.pastaboard.module.api.ModuleHost
import com.rigatoni534.pastaboard.module.api.PastaboardModule
import com.rigatoni534.pastaboard.module.api.StyleKeys
import com.rigatoni534.pastaboard.module.api.ToolbarActionHandler
import com.rigatoni534.pastaboard.settings.KeyShape
import com.rigatoni534.pastaboard.settings.KeyboardSettings
import com.rigatoni534.pastaboard.settings.MaxHeightScale
import com.rigatoni534.pastaboard.settings.MinHeightScale
import android.content.Context
import android.os.Handler
import android.os.Looper
import com.rigatoni534.pastaboard.module.api.FetchCallback
import com.rigatoni534.pastaboard.module.api.ModulePermissions
import com.rigatoni534.pastaboard.module.api.ModuleStorage
import com.rigatoni534.pastaboard.module.api.WordHandler
import dalvik.system.DexClassLoader
import java.io.InputStream
import java.net.HttpURLConnection
import java.net.URL
import kotlin.concurrent.thread

/** Reads at most [limit] bytes. */
private fun InputStream.readNBytesCompat(limit: Int): ByteArray {
    val out = java.io.ByteArrayOutputStream()
    val buf = ByteArray(16 * 1024)
    while (out.size() < limit) {
        val n = read(buf, 0, minOf(buf.size, limit - out.size()))
        if (n < 0) break
        out.write(buf, 0, n)
    }
    return out.toByteArray()
}

/**
 * Runs enabled modules inside the keyboard (never in the app). Each module gets its own class
 * loader and a [ModuleHost] limited to keyboard actions; a module that throws is skipped and its
 * error shown in the Modules tab.
 */
class ModuleRuntime(private val bridge: Bridge) {
    /** What modules may do to the text field / user, provided by the keyboard service. */
    interface Bridge {
        fun commitText(text: String)
        fun textBeforeCursor(maxChars: Int): String
        fun textAfterCursor(maxChars: Int): String
        fun selectedText(): String
        fun deleteBefore(count: Int)
        fun clipboardText(): String
        fun setClipboardText(text: String)
        fun showMessage(text: String)
        /** The field's action key (Send / Go / Enter). */
        fun pressEnter()
        val context: Context
    }

    var overrides by mutableStateOf<Map<String, String>>(emptyMap())
        private set
    var hiddenTools by mutableStateOf<Set<String>>(emptySet())
        private set
    /** Style properties set by enabled modules (later modules win). */
    var style by mutableStateOf<Map<String, String>>(emptyMap())
        private set
    /** Toolbar actions added by enabled modules. */
    var items by mutableStateOf<List<ToolbarItem>>(emptyList())
        private set

    private val handlers = HashMap<String, ToolbarActionHandler>()
    private val wordHandlers = ArrayList<WordHandler>()
    private val mainHandler = Handler(Looper.getMainLooper())
    /** Class loaders are reused while a module's file is unchanged (settings changes reload often). */
    private val loaders = HashMap<String, Pair<Long, ClassLoader>>()
    private val loaded = ArrayList<PastaboardModule>()
    /** Tags every [ModuleHost.runLater] task so they can all be cancelled at once. */
    private val timerToken = Any()

    fun reload(appVersion: String) {
        unloadAll()
        val newOverrides = LinkedHashMap<String, String>()
        val newHidden = HashSet<String>()
        val newItems = ArrayList<ToolbarItem>()
        val newStyle = LinkedHashMap<String, String>()

        for (installed in ModuleStore.all().filter { it.enabled }) {
            val m = installed.manifest
            if (!ModuleStore.isCompatible(m, appVersion)) {
                ModuleStore.loadErrors[m.id] = "Needs Pastaboard ${m.supportedRange} (module API ${m.api})"
                continue
            }
            try {
                val jar = ModuleStore.jarFile(m.id)
                check(jar.exists()) { "Module file is missing. Reinstall it." }
                val stamp = jar.lastModified() xor jar.length()
                val loader = loaders[m.id]?.takeIf { it.first == stamp }?.second
                    ?: DexClassLoader(jar.absolutePath, null, null, javaClass.classLoader).also { loaders[m.id] = stamp to it }
                val module = loader.loadClass(m.entry).getDeclaredConstructor().newInstance() as PastaboardModule
                module.onLoad(hostFor(m.id, newOverrides, newHidden, newStyle))
                loaded += module
                m.actions.forEach { a -> newItems += ToolbarItem(moduleActionId(m.id, a.id), a.label, iconPath = a.icon) }
                ModuleStore.loadErrors.remove(m.id)
            } catch (t: Throwable) {
                handlers.keys.removeAll { it.startsWith("m:${m.id}:") }
                ModuleStore.loadErrors[m.id] = t.message ?: t.javaClass.simpleName
            }
        }
        overrides = newOverrides
        hiddenTools = newHidden
        items = newItems
        style = newStyle
    }

    /** Runs a module toolbar action. Returns false if no module handles [id]. */
    fun run(id: String): Boolean {
        val handler = handlers[id] ?: return false
        try {
            handler.onClick()
        } catch (t: Throwable) {
            bridge.showMessage("Module error: ${t.message ?: t.javaClass.simpleName}")
        }
        return true
    }

    /** Cancels every pending [ModuleHost.runLater] task (the keyboard closed). */
    fun cancelTimers() = mainHandler.removeCallbacksAndMessages(timerToken)

    fun unloadAll() {
        cancelTimers()
        loaded.forEach { runCatching { it.onUnload() } }
        loaded.clear()
        handlers.clear()
        wordHandlers.clear()
    }

    /** Lets modules (e.g. Text Expander) replace a word you just finished. */
    fun transformWord(word: String): String? {
        for (h in wordHandlers) {
            val replacement = runCatching { h.onWord(word) }.getOrNull()
            if (!replacement.isNullOrEmpty() && replacement != word) return replacement
        }
        return null
    }

    private fun hostFor(
        moduleId: String,
        overrides: MutableMap<String, String>,
        hidden: MutableSet<String>,
        style: MutableMap<String, String>,
    ) =
        object : ModuleHost {
            // Permissions are re-read on every call, so turning one off works right away.
            private fun allowed(p: String) = ModuleStore.get(moduleId)?.granted?.contains(p) == true

            override val apiVersion = ModuleApi.VERSION
            override val pastaboardVersion = ModuleStore.appVersion
            override fun hasPermission(permission: String) = allowed(permission)

            override fun onToolbarAction(actionId: String, handler: ToolbarActionHandler) {
                if (allowed(ModulePermissions.TOOLBAR)) handlers[moduleActionId(moduleId, actionId)] = handler
            }

            override fun commitText(text: String) {
                if (allowed(ModulePermissions.TYPE_TEXT)) bridge.commitText(text)
            }

            override fun textBeforeCursor(maxChars: Int) =
                if (allowed(ModulePermissions.READ_TEXT)) bridge.textBeforeCursor(maxChars.coerceIn(0, 2000)) else ""

            override fun textAfterCursor(maxChars: Int) =
                if (allowed(ModulePermissions.READ_TEXT)) bridge.textAfterCursor(maxChars.coerceIn(0, 2000)) else ""

            override fun selectedText() = if (allowed(ModulePermissions.READ_TEXT)) bridge.selectedText() else ""

            override fun deleteTextBeforeCursor(count: Int) {
                if (allowed(ModulePermissions.TYPE_TEXT)) bridge.deleteBefore(count.coerceIn(0, 2000))
            }

            override fun replaceSelection(text: String) {
                if (allowed(ModulePermissions.TYPE_TEXT)) bridge.commitText(text)
            }

            override fun onWordFinished(handler: WordHandler) {
                if (allowed(ModulePermissions.READ_TYPING)) wordHandlers += handler
            }

            override fun clipboardText() = if (allowed(ModulePermissions.CLIPBOARD)) bridge.clipboardText() else ""

            override fun setClipboardText(text: String) {
                if (allowed(ModulePermissions.CLIPBOARD)) bridge.setClipboardText(text)
            }

            override fun fetch(url: String, callback: FetchCallback) {
                if (!allowed(ModulePermissions.INTERNET) || !url.startsWith("https://")) {
                    mainHandler.post { callback.onResult(null) }
                    return
                }
                thread(name = "module-fetch") {
                    val body = runCatching {
                        val conn = URL(url).openConnection() as HttpURLConnection
                        conn.connectTimeout = 10_000
                        conn.readTimeout = 15_000
                        try {
                            if (conn.responseCode in 200..299) conn.inputStream.use { String(it.readNBytesCompat(1_000_000)) } else null
                        } finally {
                            conn.disconnect()
                        }
                    }.getOrNull()
                    mainHandler.post { runCatching { callback.onResult(body) } }
                }
            }

            override val storage = object : ModuleStorage {
                private val prefs = bridge.context.getSharedPreferences("module_storage_$moduleId", Context.MODE_PRIVATE)
                override fun get(key: String): String? = prefs.getString(key, null)
                override fun put(key: String, value: String?) {
                    prefs.edit().apply { if (value == null) remove(key) else putString(key, value.take(100_000)) }.apply()
                }
            }

            override fun setValue(key: String, value: String) {
                if (key in AllowedKeys && allowed(ModulePermissions.KEYBOARD)) overrides[key] = value
            }

            override fun hideTool(toolId: String) {
                if (allowed(ModulePermissions.KEYBOARD)) hidden += toolId
            }

            override fun getSetting(key: String): String? = ModuleStore.get(moduleId)?.setting(key)
            override fun showMessage(text: String) = bridge.showMessage(text.take(200))

            override fun runLater(delayMs: Long, task: Runnable) {
                val at = android.os.SystemClock.uptimeMillis() + delayMs.coerceIn(16L, 60_000L)
                mainHandler.postAtTime({
                    try {
                        task.run()
                    } catch (t: Throwable) {
                        bridge.showMessage("Module error: ${t.message ?: t.javaClass.simpleName}")
                    }
                }, timerToken, at)
            }

            override fun pressEnter() {
                if (allowed(ModulePermissions.TYPE_TEXT)) bridge.pressEnter()
            }

            override fun setStyle(property: String, value: String) {
                if (StyleKeys.isKnown(property) && allowed(ModulePermissions.STYLE)) style[property] = value.take(200)
            }
        }

    private companion object {
        val AllowedKeys = setOf(
            KeyboardValues.HEIGHT_SCALE, KeyboardValues.KEY_SHAPE, KeyboardValues.NUMBER_ROW,
            KeyboardValues.KEY_POPUP, KeyboardValues.KEY_HINTS,
        )
    }
}

/** Settings as the keyboard should use them, with module overrides and hidden tools applied. */
fun KeyboardSettings.withModules(overrides: Map<String, String>, hidden: Set<String>): KeyboardSettings {
    if (overrides.isEmpty() && hidden.isEmpty()) return this
    return copy(
        heightScale = overrides[KeyboardValues.HEIGHT_SCALE]?.toFloatOrNull()?.coerceIn(MinHeightScale, MaxHeightScale) ?: heightScale,
        keyShape = overrides[KeyboardValues.KEY_SHAPE]?.let { v -> KeyShape.entries.firstOrNull { it.name.equals(v, true) } } ?: keyShape,
        numberRow = overrides[KeyboardValues.NUMBER_ROW]?.toBooleanStrictOrNull() ?: numberRow,
        keyPopup = overrides[KeyboardValues.KEY_POPUP]?.toBooleanStrictOrNull() ?: keyPopup,
        keyHints = overrides[KeyboardValues.KEY_HINTS]?.toBooleanStrictOrNull() ?: keyHints,
        toolbar = toolbar.filter { it !in hidden },
        omniTool = if (omniTool in hidden) "" else omniTool,
    )
}
