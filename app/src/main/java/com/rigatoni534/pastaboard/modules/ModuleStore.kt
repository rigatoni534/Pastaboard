package com.rigatoni534.pastaboard.modules

import android.content.Context
import android.util.AtomicFile
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.setValue
import com.rigatoni534.pastaboard.AppChannel
import org.json.JSONObject
import java.io.File

/** A module that's built into the app: its manifest, whether it's on, and its settings values. */
data class InstalledModule(
    val manifest: ModuleManifest,
    val enabled: Boolean,
    val settings: Map<String, String>,
) {
    fun setting(key: String): String? =
        settings[key] ?: manifest.settings.firstOrNull { it.key == key }?.default
}

/**
 * Keeps track of the built-in modules ([BuiltInModules]): which are on, and their settings. Shared by
 * the app (which manages modules) and the keyboard (which runs the enabled ones); both live in the
 * same process. Every module starts off.
 */
object ModuleStore {
    /** Bumped on every change, so the keyboard knows to reload modules. */
    var version by mutableIntStateOf(0)
        private set

    /** Why a module failed to load in the keyboard (shown in the Modules tab). */
    val loadErrors = mutableStateMapOf<String, String>()

    /** The stable Pastaboard version this app is built on. */
    val appVersion: String get() = AppChannel.baseVersion

    private var file: AtomicFile? = null
    private val installed = LinkedHashMap<String, InstalledModule>()

    @Synchronized
    fun init(context: Context) {
        if (file != null) return
        val app = context.applicationContext
        val states = AtomicFile(File(app.filesDir, ModuleStates.FileName)).also { file = it }
            .let { f -> runCatching { ModuleStates.fromJson(f.readFully().decodeToString()) }.getOrDefault(emptyMap()) }
        for (id in BuiltInModules.ids) {
            val listing = app.assets.open("modules/$id.json").use { it.readBytes().decodeToString() }
            val state = states[id] ?: ModuleState()
            installed[id] = InstalledModule(ModuleManifest.fromJson(JSONObject(listing)), state.enabled, state.settings)
        }
        version++
    }

    /** Swaps in imported states on disk. They're read when the app restarts, right after an import. */
    fun replaceStates(context: Context, states: Map<String, ModuleState>) =
        write(AtomicFile(File(context.applicationContext.filesDir, ModuleStates.FileName)), states)

    fun all(): List<InstalledModule> = installed.values.toList()
    fun get(id: String): InstalledModule? = installed[id]

    fun setEnabled(id: String, enabled: Boolean) {
        installed[id]?.let { installed[id] = it.copy(enabled = enabled) }
        save()
    }

    fun setSetting(id: String, key: String, value: String) {
        installed[id]?.let { installed[id] = it.copy(settings = it.settings + (key to value)) }
        save()
    }

    private fun save() {
        val f = file ?: return
        runCatching { write(f, installed.mapValues { (_, m) -> ModuleState(m.enabled, m.settings) }) }
        version++
    }

    private fun write(f: AtomicFile, states: Map<String, ModuleState>) {
        val out = f.startWrite()
        try {
            out.write(ModuleStates.toJson(states).toByteArray())
            f.finishWrite(out)
        } catch (e: java.io.IOException) {
            f.failWrite(out)
            throw e
        }
    }
}
