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
