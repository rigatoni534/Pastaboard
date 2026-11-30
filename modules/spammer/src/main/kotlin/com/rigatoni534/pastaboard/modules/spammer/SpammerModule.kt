package com.rigatoni534.pastaboard.modules.spammer

import com.rigatoni534.pastaboard.module.api.ModuleHost
import com.rigatoni534.pastaboard.module.api.PastaboardModule

/**
 * Spammer: tap the toolbar button to type something over and over until you tap it again.
 * What gets typed is picked in the module's settings: your own text, the selected text, the
 * clipboard, or the last word you typed. It also stops when the keyboard closes.
 */
class SpammerModule : PastaboardModule {
    private lateinit var host: ModuleHost
    private var running = false
    /** Bumped on every start / stop so an old loop knows to end. */
    private var generation = 0
    private var count = 0
    private var lastTick = 0L

    override fun onLoad(host: ModuleHost) {
        this.host = host
        host.onToolbarAction("spam") { if (isRunning()) stop(showCount = true) else start() }
    }

    override fun onUnload() {
        running = false
        generation++
    }

    /** The keyboard cancels pending ticks when it closes, so a stalled loop counts as stopped. */
    private fun isRunning(): Boolean = running && System.currentTimeMillis() - lastTick < interval() * 3 + 1000

    private fun start() {
        val text = pickText()
        if (text.isEmpty()) {
            host.showMessage(
                when (setting("source", "Text below")) {
                    "Selected text" -> "Select some text first"
                    "Clipboard" -> "Your clipboard is empty"
                    "Last word" -> "Type a word first"
                    else -> "Set what to spam in Spammer's settings"
                },
            )
            return
        }
        running = true
        count = 0
        val gen = ++generation
        host.showMessage("Spamming. Tap Spammer again to stop.")
        tick(gen, text + separator())
    }

    private fun stop(showCount: Boolean) {
        running = false
        generation++
        if (showCount) host.showMessage("Stopped after $count")
    }

    private fun tick(gen: Int, text: String) {
        if (gen != generation || !running) return
        lastTick = System.currentTimeMillis()
        host.commitText(text)
        if (setting("send", "false") == "true") host.pressEnter()
        count++
        val limit = setting("limit", "0").toFloatOrNull()?.toInt() ?: 0
        if (limit in 1..count) {
            stop(showCount = true)
            return
        }
        host.runLater(interval()) { tick(gen, text) }
    }

    private fun pickText(): String = when (setting("source", "Text below")) {
        "Selected text" -> host.selectedText()
        "Clipboard" -> host.clipboardText()
        "Last word" -> host.textBeforeCursor(64).trimEnd().takeLastWhile { !it.isWhitespace() }
        else -> host.getSetting("text").orEmpty().replace("\\n", "\n")
    }.take(2000)

    private fun separator(): String = when (setting("separator", "Space")) {
        "New line" -> "\n"
        "Nothing" -> ""
        else -> " "
    }

    private fun interval(): Long = setting("interval", "300").toFloatOrNull()?.toLong()?.coerceIn(50L, 5000L) ?: 300L

    private fun setting(key: String, default: String): String = host.getSetting(key)?.takeIf { it.isNotEmpty() } ?: default
}
