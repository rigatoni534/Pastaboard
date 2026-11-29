package com.rigatoni534.pastaboard.modules.fancytext

import com.rigatoni534.pastaboard.module.api.ModuleHost
import com.rigatoni534.pastaboard.module.api.PastaboardModule

/**
 * Fancy Text: turns the selected text (or the word you just typed) into 𝐁𝐨𝐥𝐝, 𝘐𝘵𝘢𝘭𝘪𝘤, 𝓢𝓬𝓻𝓲𝓹𝓽,
 * 𝔻𝕠𝕦𝕓𝕝𝕖, 𝙼𝚘𝚗𝚘, Ⓑⓤⓑⓑⓛⓔ, sᴍᴀʟʟ ᴄᴀᴘs or s̶t̶r̶i̶k̶e̶ using Unicode letters, so it works anywhere.
 */
class FancyTextModule : PastaboardModule {
    override fun onLoad(host: ModuleHost) {
        host.onToolbarAction("fancy") {
            val style = host.getSetting("style") ?: "Bold"
            val selected = host.selectedText()
            if (selected.isNotEmpty()) {
                host.replaceSelection(convert(selected, style))
                return@onToolbarAction
            }
            val word = host.textBeforeCursor(64).takeLastWhile { it.isLetterOrDigit() }
            if (word.isEmpty()) {
                host.showMessage("Select some text or type a word first")
                return@onToolbarAction
            }
            host.deleteTextBeforeCursor(word.length)
            host.commitText(convert(word, style))
        }
    }

    private fun convert(text: String, style: String): String = when (style) {
        "Strikethrough" -> text.map { if (it.isWhitespace()) "$it" else "$it̶" }.joinToString("")
        "Small caps" -> text.map { SMALL_CAPS[it.lowercaseChar()] ?: it }.joinToString("")
        "Bubble" -> buildString {
            for (c in text) when (c) {
                in 'A'..'Z' -> appendCodePoint(0x24B6 + (c - 'A'))
                in 'a'..'z' -> appendCodePoint(0x24D0 + (c - 'a'))
                in '1'..'9' -> appendCodePoint(0x2460 + (c - '1'))
                '0' -> appendCodePoint(0x24EA)
                else -> append(c)
            }
        }
        else -> {
            val (upper, lower, digit) = MATH[style] ?: MATH.getValue("Bold")
            buildString {
                for (c in text) when (c) {
                    in 'A'..'Z' -> appendCodePoint(EXCEPTIONS[style to c] ?: (upper + (c - 'A')))
                    in 'a'..'z' -> appendCodePoint(EXCEPTIONS[style to c] ?: (lower + (c - 'a')))
                    in '0'..'9' -> if (digit > 0) appendCodePoint(digit + (c - '0')) else append(c)
                    else -> append(c)
                }
            }
        }
    }

    private companion object {
        /** Mathematical Alphanumeric Symbols: (A, a, 0) starting code points. */
        val MATH = mapOf(
            "Bold" to Triple(0x1D400, 0x1D41A, 0x1D7CE),
            "Italic" to Triple(0x1D434, 0x1D44E, 0),
            "Bold italic" to Triple(0x1D468, 0x1D482, 0),
            "Script" to Triple(0x1D4D0, 0x1D4EA, 0),
            "Double" to Triple(0x1D538, 0x1D552, 0x1D7D8),
            "Mono" to Triple(0x1D670, 0x1D68A, 0x1D7F6),
        )

        /** Letters Unicode placed elsewhere (holes in the math alphabets). */
        val EXCEPTIONS = mapOf(
            ("Italic" to 'h') to 0x210E,
            ("Double" to 'C') to 0x2102, ("Double" to 'H') to 0x210D, ("Double" to 'N') to 0x2115,
            ("Double" to 'P') to 0x2119, ("Double" to 'Q') to 0x211A, ("Double" to 'R') to 0x211D,
            ("Double" to 'Z') to 0x2124,
        )

        val SMALL_CAPS = "abcdefghijklmnopqrstuvwxyz".zip("ᴀʙᴄᴅᴇꜰɢʜɪᴊᴋʟᴍɴᴏᴘǫʀsᴛᴜᴠᴡxʏᴢ").toMap()
    }
}
