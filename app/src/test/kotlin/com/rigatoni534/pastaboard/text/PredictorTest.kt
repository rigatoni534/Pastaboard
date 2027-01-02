package com.rigatoni534.pastaboard.text

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class PredictorTest {
    private val dict = Dictionary.fromLines(
        sequenceOf("because\t200", "beacon\t80", "the\t222", "there\t180", "their\t175", "tomorrow\t150"),
    )

    @Test
    fun finishesOnlyAClearWinner() {
        val p = Predictor(dict, PhraseStore(null))
        assertEquals("orrow", p.complete("see you tom"))
        assertNull(p.complete("the"))
        assertNull(p.complete("be"))
    }

    @Test
    fun stockAndLearnedPhrases() {
        val store = PhraseStore(null)
        val p = Predictor(dict, store)
        assertEquals("you", p.complete("thank "))
        assertEquals("u", p.complete("how are yo"))
        repeat(3) {
            store.learn(listOf("on", "the", "way"))
            store.learn(listOf("the", "way", "home"))
        }
        assertEquals("way home", p.complete("on the "))
        assertNull(p.complete("something else "))
    }

    @Test
    fun voiceWordsReplaceWholeWordsOnly() {
        val words = listOf("rigger tony" to "Rigatoni", "past" to "pasta")
        assertEquals("Rigatoni likes pasta, not pasted", VoiceWords.fix("rigger tony likes past, not pasted", words))
    }

    @Test
    fun emojiFollowTheWordBeforeTheCursor() {
        assertEquals("pizza", EmojiSuggest.lastWord("I want pizza "))
        assertEquals(listOf("🍕"), EmojiSuggest.forWord("Pizza"))
        assertEquals(emptyList(), EmojiSuggest.forWord("table"))
    }
}
