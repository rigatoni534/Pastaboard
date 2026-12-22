package com.rigatoni534.pastaboard.ime

/**
 * A letter layout. Every layout has all of a to z, so the English dictionary, the letter model and
 * the touch trainer work on each of them.
 */
data class LetterLayout(
    val id: String,
    val name: String,
    /** Who it's for, shown under the name in the picker. */
    val about: String,
    /** Three rows of letters, top to bottom. */
    val rows: List<String>,
    /** The keys either side of the space bar (Dvorak has letters there). */
    val left: Char = ',',
    val right: Char = '.',
) {
    /** How many letter-key slots wide the keyboard is. Row 3 needs room for shift and backspace. */
    val columns: Int = maxOf(MinColumns, rows.maxOf { it.length }, rows[2].length + 2)

    /** How far row [row] starts from the left edge, in slots: rows are centered. */
    fun inset(row: Int): Float = (columns - rows[row].length) / 2f

    /** The middle of every key, in slots across and rows down. */
    val centers: Map<Char, Pair<Float, Float>> = buildMap {
        rows.forEachIndexed { r, row -> row.forEachIndexed { i, c -> put(c, (inset(r) + i + 0.5f) to (r + 0.5f)) } }
        // Bottom row: ?123 (1.5), left, emoji, space, right, enter (1.5).
        put(left, 2f to 3.5f)
        put(right, columns - 2f to 3.5f)
    }

    companion object {
        const val MinColumns = 10
    }
}

object LetterLayouts {
    val Qwerty = LetterLayout("qwerty", "QWERTY", "The usual one", listOf("qwertyuiop", "asdfghjkl", "zxcvbnm"))

    val all = listOf(
        Qwerty,
        LetterLayout("azerty", "AZERTY", "French", listOf("azertyuiop", "qsdfghjklm", "wxcvbn")),
        LetterLayout("qwertz", "QWERTZ", "German. Hold a, o, u or s for ä, ö, ü and ß", listOf("qwertzuiop", "asdfghjkl", "yxcvbnm")),
        LetterLayout("spanish", "Spanish", "QWERTY with ñ", listOf("qwertyuiop", "asdfghjklñ", "zxcvbnm")),
        LetterLayout("swedish", "Swedish and Finnish", "QWERTY with å, ö and ä", listOf("qwertyuiopå", "asdfghjklöä", "zxcvbnm")),
        LetterLayout("danish", "Danish", "QWERTY with å, æ and ø", listOf("qwertyuiopå", "asdfghjklæø", "zxcvbnm")),
        LetterLayout("dvorak", "Dvorak", "Vowels under one hand, common letters in the middle", listOf("',.pyfgcrl", "aoeuidhtns", "jkxbmwv"), left = 'q', right = 'z'),
        LetterLayout("colemak", "Colemak", "Common letters in the middle, close to QWERTY", listOf("qwfpgjluy", "arstdhneio", "zxcvbkm")),
        LetterLayout("colemak_dh", "Colemak Mod-DH", "Colemak with d and h moved down", listOf("qwfpbjluy", "arstgmneio", "zxcdvkh")),
        LetterLayout("workman", "Workman", "Less sideways reaching than Colemak", listOf("qdrwbjfup", "ashtgyneoi", "zxmcvkl")),
        LetterLayout("abc", "ABC", "Alphabetical", listOf("abcdefghij", "klmnopqrs", "tuvwxyz")),
    )

    fun byId(id: String): LetterLayout = all.firstOrNull { it.id == id } ?: Qwerty
}
