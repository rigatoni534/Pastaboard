package com.rigatoni534.pastaboard.module.api

import java.io.File
import kotlin.test.Test
import kotlin.test.assertTrue

/** The starter script shipped with Styler Advanced must parse cleanly. */
class StylerSampleTest {
    @Test
    fun starterScriptHasNoErrors() {
        val json = File("../modules/styler-advanced/module.json").readText()
        val start = json.indexOf("\"default\": \"", json.indexOf("\"key\": \"code\"")) + "\"default\": \"".length
        // Read the JSON string value, undoing its escapes.
        val code = StringBuilder()
        var i = start
        while (json[i] != '"') {
            if (json[i] == '\\') {
                i++
                code.append(
                    when (json[i]) {
                        'n' -> '\n'
                        't' -> '\t'
                        else -> json[i]
                    },
                )
            } else {
                code.append(json[i])
            }
            i++
        }
        val result = StyleScript.parse(code.toString())
        assertTrue(result.errors.isEmpty(), result.errors.toString())
        assertTrue(result.properties.size >= 10, result.properties.toString())
    }
}
