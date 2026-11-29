package com.rigatoni534.pastaboard.touch

import android.content.Context

/**
 * Tiny English letter model (see tools/build_char_lm.py): how likely each letter is, given the
 * previous two letters of the current word. Used only to break ties between neighbouring keys.
 */
class LetterModel private constructor(private val table: ByteArray) {

    /** Natural-log probability of [next] after [wordSoFar] (only its last two letters matter). */
    fun logProb(wordSoFar: String, next: Char): Float {
        val c = next.lowercaseChar() - 'a'
        if (c !in 0..25) return 0f
        var p2 = 0
        var p1 = 0
        for (ch in wordSoFar.takeLast(2)) {
            val i = ch.lowercaseChar() - 'a'
            p2 = p1
            p1 = if (i in 0..25) i + 1 else 0
        }
        val q = table[HEADER + (p2 * CTX + p1) * 26 + c].toInt() and 0xFF
        return -q / 20f
    }

    companion object {
        private const val HEADER = 5
        private const val CTX = 27

        fun load(context: Context): LetterModel? = runCatching {
            val bytes = context.assets.open("char_lm.bin").use { it.readBytes() }
            require(bytes.size == HEADER + CTX * CTX * 26 && String(bytes, 0, HEADER) == "PBLM1")
            LetterModel(bytes)
        }.getOrNull()
    }
}
