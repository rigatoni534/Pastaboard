package com.rigatoni534.pastaboard.modules.wordcounter

import com.rigatoni534.pastaboard.module.api.ModuleHost
import com.rigatoni534.pastaboard.module.api.PastaboardModule

/** Word Counter: a toolbar button that tells you how many words and characters you've written. */
class WordCounterModule : PastaboardModule {
    override fun onLoad(host: ModuleHost) {
        host.onToolbarAction("count") {
            val selected = host.selectedText()
            val text = selected.ifEmpty { host.textBeforeCursor(2000) + host.textAfterCursor(2000) }
            val words = text.split(Regex("\\s+")).count { it.any(Char::isLetterOrDigit) }
            val chars = if (host.getSetting("countSpaces") == "false") text.count { !it.isWhitespace() } else text.length
            val what = if (selected.isNotEmpty()) "Selection" else "Text"
            host.showMessage("$what: $words word${if (words == 1) "" else "s"} · $chars character${if (chars == 1) "" else "s"}")
        }
    }
}
