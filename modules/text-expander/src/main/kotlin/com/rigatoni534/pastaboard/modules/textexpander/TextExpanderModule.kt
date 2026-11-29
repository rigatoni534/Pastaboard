package com.rigatoni534.pastaboard.modules.textexpander

import com.rigatoni534.pastaboard.module.api.ModuleHost
import com.rigatoni534.pastaboard.module.api.PastaboardModule

/**
 * Text Expander: type a shortcut, finish the word, and it becomes the full text.
 * Shortcuts are one per line: `brb = be right back`.
 */
class TextExpanderModule : PastaboardModule {
    override fun onLoad(host: ModuleHost) {
        val shortcuts = HashMap<String, String>()
        for (raw in host.getSetting("shortcuts").orEmpty().lines()) {
            val line = raw.trim()
            val eq = line.indexOf('=')
            if (eq <= 0) continue
            val key = line.substring(0, eq).trim().lowercase()
            val value = line.substring(eq + 1).trim().replace("\\n", "\n")
            if (key.isNotEmpty() && value.isNotEmpty()) shortcuts[key] = value
        }
        val matchCase = host.getSetting("matchCase") != "false"
        host.onWordFinished { word ->
            val expansion = shortcuts[word.lowercase()] ?: return@onWordFinished null
            when {
                !matchCase -> expansion
                word.length > 1 && word.all { !it.isLetter() || it.isUpperCase() } -> expansion.uppercase()
                word.first().isUpperCase() -> expansion.replaceFirstChar { it.uppercase() }
                else -> expansion
            }
        }
    }
}
