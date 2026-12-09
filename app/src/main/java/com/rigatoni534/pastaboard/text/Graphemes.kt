package com.rigatoni534.pastaboard.text

/**
 * Finds the last user-visible character of a text, for Android 6 where the system's character
 * breaker predates modern emoji (it splits 👩‍👩‍👧, 👍🏽 or 🇬🇧 into pieces). Newer Android uses ICU instead.
 *
 * Joins the last code point with whatever attaches to it: combining marks, variation selectors,
 * skin tones, keycaps, emoji tags, anything glued on with a zero-width joiner, and the other half
 * of a flag.
 */
object Graphemes {
    private const val Zwj = 0x200D

    /** Length in chars (UTF-16) of the last grapheme of [text]; 0 for empty text. */
    fun lastLength(text: CharSequence): Int {
        if (text.isEmpty()) return 0
        var start = text.length - Character.charCount(Character.codePointBefore(text, text.length))

        if (isRegionalIndicator(Character.codePointAt(text, start))) {
            // Flags are pairs of regional indicators: count the run to know which half this is.
            var run = 0
            var i = start
            while (i > 0 && isRegionalIndicator(Character.codePointBefore(text, i))) {
                run++
                i -= Character.charCount(Character.codePointBefore(text, i))
            }
            if (run % 2 == 1) start -= Character.charCount(Character.codePointBefore(text, start))
            return text.length - start
        }

        while (start > 0) {
            val current = Character.codePointAt(text, start)
            val before = Character.codePointBefore(text, start)
            if (attachesToPrevious(current) || before == Zwj) {
                start -= Character.charCount(before)
            } else {
                break
            }
        }
        return text.length - start
    }

    private fun isRegionalIndicator(cp: Int) = cp in 0x1F1E6..0x1F1FF

    private fun attachesToPrevious(cp: Int): Boolean = when {
        cp == Zwj -> true
        cp in 0xFE00..0xFE0F -> true // Variation selectors (text / emoji style).
        cp in 0x1F3FB..0x1F3FF -> true // Skin tones.
        cp == 0x20E3 -> true // Keycap (1️⃣).
        cp in 0xE0020..0xE007F -> true // Tags (subdivision flags like 🏴󠁧󠁢󠁳󠁣󠁴󠁿).
        else -> when (Character.getType(cp)) {
            Character.NON_SPACING_MARK.toInt(), Character.ENCLOSING_MARK.toInt(), Character.COMBINING_SPACING_MARK.toInt() -> true
            else -> false
        }
    }
}
