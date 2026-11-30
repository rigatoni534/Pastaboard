package com.rigatoni534.pastaboard.module.api

/**
 * Pastaboard module API.
 *
 * A module is a Kotlin class implementing [PastaboardModule], compiled to DEX and listed in a
 * module repo's index.json. Modules run only inside the keyboard (never the app), and only after
 * the user installs and enables them. Everything a module may do goes through [ModuleHost].
 */
object ModuleApi {
    /** Bumped when this API changes in a way old modules can't handle. */
    const val VERSION = 1
}

/** Entry point of a module. Must have a public no-argument constructor. */
interface PastaboardModule {
    /** Called when the keyboard loads the module. Register actions and overrides here. */
    fun onLoad(host: ModuleHost)

    /** Called before the module is removed or disabled. */
    fun onUnload() {}
}

/** Runs when the user taps one of the module's toolbar actions. */
fun interface ToolbarActionHandler {
    fun onClick()
}

/** What a module can do to the keyboard. */
interface ModuleHost {
    /** [ModuleApi.VERSION] of the running keyboard. */
    val apiVersion: Int

    /** Pastaboard's version name, e.g. "0.3.0-beta". */
    val pastaboardVersion: String

    /**
     * Handle a toolbar action. The action's label and icon are declared in the module's entry in
     * index.json ("actions"), so the app can show it without running module code.
     */
    fun onToolbarAction(actionId: String, handler: ToolbarActionHandler)

    /** Type text at the cursor of the current text field. */
    fun commitText(text: String)

    /** Up to [maxChars] characters before the cursor ("" if unavailable). */
    fun textBeforeCursor(maxChars: Int): String

    /** Override a keyboard value while the module is enabled. See [KeyboardValues] for keys. */
    fun setValue(key: String, value: String)

    /** Hide a built-in toolbar tool, e.g. "translate" or "voice". */
    fun hideTool(toolId: String)

    /** The value of one of the module's settings (declared in index.json "settings"). */
    fun getSetting(key: String): String?

    /** Show a short message to the user. */
    fun showMessage(text: String)

    /**
     * Change how the keyboard looks: set one style property (see [StyleKeys]), e.g.
     * `setStyle("key[q].background", "#E91E63")`. If several modules style the same thing, the one
     * loaded last wins. Use [StyleScript] to turn Kotlin-style style code into properties.
     */
    fun setStyle(property: String, value: String)

    // ---- Added in Pastaboard 0.5.0 (set "supports.min" to 0.5.0 to use these) ----------------

    /** Up to [maxChars] characters after the cursor. Needs [ModulePermissions.READ_TEXT]. */
    fun textAfterCursor(maxChars: Int): String

    /** The selected text, or "". Needs [ModulePermissions.READ_TEXT]. */
    fun selectedText(): String

    /** Delete [count] characters before the cursor. Needs [ModulePermissions.TYPE_TEXT]. */
    fun deleteTextBeforeCursor(count: Int)

    /** Replace the selected text (or insert at the cursor). Needs [ModulePermissions.TYPE_TEXT]. */
    fun replaceSelection(text: String)

    /**
     * Called every time a word is finished (space or punctuation). Return a replacement for the
     * word, or null to leave it. Needs [ModulePermissions.READ_TYPING].
     */
    fun onWordFinished(handler: WordHandler)

    /** The current clipboard text, or "". Needs [ModulePermissions.CLIPBOARD]. */
    fun clipboardText(): String

    /** Put [text] on the clipboard. Needs [ModulePermissions.CLIPBOARD]. */
    fun setClipboardText(text: String)

    /**
     * Download [url] (HTTPS only) in the background; [callback] gets the body, or null on
     * failure. Needs [ModulePermissions.INTERNET].
     */
    fun fetch(url: String, callback: FetchCallback)

    /** Small private storage for this module (always allowed). */
    val storage: ModuleStorage

    /** Whether the user granted [permission] (see [ModulePermissions]). */
    fun hasPermission(permission: String): Boolean

    // ---- Added in Pastaboard 0.6.6 (set "supports.min" to 0.6.6 to use these) ----------------

    /**
     * Run [task] on the keyboard's main thread after [delayMs] milliseconds (clamped to
     * 16..60000). Pending tasks are cancelled when the keyboard closes or the module unloads, so
     * a repeating task should check whether it's still meant to be running.
     */
    fun runLater(delayMs: Long, task: Runnable)

    /** Press the text field's action key: Send, Go, Search, or a plain Enter. Needs [ModulePermissions.TYPE_TEXT]. */
    fun pressEnter()
}

fun interface WordHandler {
    /** [word] was just finished. Return its replacement, or null to keep it. */
    fun onWord(word: String): String?
}

fun interface FetchCallback {
    fun onResult(body: String?)
}

/** A tiny key-value store private to one module. */
interface ModuleStorage {
    fun get(key: String): String?
    fun put(key: String, value: String?)
}

/**
 * What a module may do. Modules list the permissions they need in index.json ("permissions"),
 * and the user can turn each one off. Methods without a permission are always allowed.
 */
object ModulePermissions {
    /** Add toolbar actions. */
    const val TOOLBAR = "toolbar"
    /** Type, delete and replace text. */
    const val TYPE_TEXT = "typeText"
    /** Read text around the cursor and the selection. */
    const val READ_TEXT = "readText"
    /** Be told about every word you finish typing (and replace it). */
    const val READ_TYPING = "readTyping"
    /** Read and change the clipboard. */
    const val CLIPBOARD = "clipboard"
    /** Download things from the internet. */
    const val INTERNET = "internet"
    /** Change how the keyboard looks. */
    const val STYLE = "style"
    /** Change keyboard values (height, key shape, ...) and hide tools. */
    const val KEYBOARD = "keyboard"

    val all = listOf(TOOLBAR, TYPE_TEXT, READ_TEXT, READ_TYPING, CLIPBOARD, INTERNET, STYLE, KEYBOARD)
}

/** Keys accepted by [ModuleHost.setValue]. */
object KeyboardValues {
    /** "0.7" to "1.4" */
    const val HEIGHT_SCALE = "heightScale"
    /** "Rounded", "Pill" or "Square" */
    const val KEY_SHAPE = "keyShape"
    /** "true" / "false" */
    const val NUMBER_ROW = "numberRow"
    /** "true" / "false" */
    const val KEY_POPUP = "keyPopup"
    /** "true" / "false" */
    const val KEY_HINTS = "keyHints"
}
