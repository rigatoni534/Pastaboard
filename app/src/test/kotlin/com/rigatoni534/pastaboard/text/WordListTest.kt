package com.rigatoni534.pastaboard.text

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class WordListTest {
    @Test
    fun readsAnyKindOfList() {
        val p = WordList.parse("\uFEFF# my words\nPastaboard\nrizz, yeet;skibidi\r\n  NASA \n\nrizz\n\"quoted\"\n")
        assertEquals(listOf("Pastaboard", "rizz", "yeet", "skibidi", "NASA", "quoted"), p.words)
        assertNull(WordList.problem(p))
    }

    @Test
    fun skipsWhatIsNotAWord() {
        val p = WordList.parse("ok 1234 a b2b don’t " + "x".repeat(31))
        assertEquals(listOf("ok", "don't"), p.words)
        assertEquals(4, p.skipped)
    }

    @Test
    fun saysWhatCannotBeSwiped() {
        val p = WordList.parse("привет café")
        assertEquals(2, p.words.size)
        assertEquals(1, p.notSwiped)
    }

    @Test
    fun exportedListsComeBackTheSame() {
        val words = listOf("don't", "NASA", "Pastaboard", "yeet")
        assertEquals(words, WordList.parse(WordList.format(words)).words)
    }
}
