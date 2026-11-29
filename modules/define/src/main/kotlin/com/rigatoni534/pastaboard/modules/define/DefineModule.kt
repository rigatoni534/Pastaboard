package com.rigatoni534.pastaboard.modules.define

import com.rigatoni534.pastaboard.module.api.ModuleHost
import com.rigatoni534.pastaboard.module.api.PastaboardModule

/**
 * Define: look up the selected word (or the last word you typed) in the Free Dictionary API and
 * show its meaning. Needs the internet permission; only the word you look up is sent.
 */
class DefineModule : PastaboardModule {
    override fun onLoad(host: ModuleHost) {
        host.onToolbarAction("define") {
            val word = host.selectedText().trim().ifEmpty {
                host.textBeforeCursor(64).trimEnd().takeLastWhile { it.isLetter() || it == '-' || it == '\'' }
            }.lowercase()
            if (word.isEmpty() || word.any { !(it.isLetter() || it == '-' || it == '\'') }) {
                host.showMessage("Select a word or type one first")
                return@onToolbarAction
            }
            host.fetch("https://api.dictionaryapi.dev/api/v2/entries/en/$word") { body ->
                val definition = body?.let(::firstDefinition)
                val partOfSpeech = body?.let { Regex("\"partOfSpeech\"\\s*:\\s*\"([^\"]+)\"").find(it)?.groupValues?.get(1) }
                when {
                    definition != null -> host.showMessage("$word${partOfSpeech?.let { " ($it)" } ?: ""}: $definition")
                    host.hasPermission("internet") -> host.showMessage("No definition found for \"$word\"")
                    else -> host.showMessage("Define needs the Internet permission (Modules → Define → settings)")
                }
            }
        }
    }

    /** The first "definition" string in the API's JSON, unescaped. */
    private fun firstDefinition(json: String): String? =
        Regex("\"definition\"\\s*:\\s*\"((?:\\\\.|[^\"\\\\])*)\"").find(json)?.groupValues?.get(1)
            ?.replace("\\\"", "\"")?.replace("\\n", " ")?.replace("\\\\", "\\")
}
