package com.rigatoni534.pastaboard.modules.caseconverter

import com.rigatoni534.pastaboard.module.api.ModuleHost
import com.rigatoni534.pastaboard.module.api.PastaboardModule

/**
 * Case Converter: one toolbar button that cycles the selected text (or the word you just typed)
 * through lowercase → UPPERCASE → Title Case.
 */
class CaseConverterModule : PastaboardModule {
    override fun onLoad(host: ModuleHost) {
        host.onToolbarAction("case") {
            val selected = host.selectedText()
            if (selected.isNotEmpty()) {
                host.replaceSelection(next(selected))
                return@onToolbarAction
            }
            val before = host.textBeforeCursor(64)
            val word = before.takeLastWhile { it.isLetterOrDigit() || it == '\'' }
            if (word.isEmpty()) {
                host.showMessage("Select some text or type a word first")
                return@onToolbarAction
            }
            host.deleteTextBeforeCursor(word.length)
            host.commitText(next(word))
        }
    }

    private fun next(text: String): String = when {
        text == text.lowercase() -> text.uppercase()
        text == text.uppercase() -> text.lowercase().split(" ").joinToString(" ") { w -> w.replaceFirstChar { it.uppercase() } }
        else -> text.lowercase()
    }
}
