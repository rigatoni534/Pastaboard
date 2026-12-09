package com.rigatoni534.pastaboard.text

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class AutopunctTest {
    @Test
    fun questions() {
        listOf(
            "how are you", "What time is it", "can you send it", "Do you want pizza", "are we there yet",
            "so are you coming", "And did they say anything", "r u ok", "Whats up", "You're coming, right",
            "That was fun, wasn't it", "you're mad at me huh", "anyone up",
        ).forEach { assertTrue(Autopunct.isQuestion(it), it) }
        listOf(
            "What a day", "Do it now", "Have a nice day", "I can do it", "Turn right", "I said no", "Who cares",
            "how nice", "Do the dishes", "ok", "Is", "Can't wait",
        ).forEach { assertFalse(Autopunct.isQuestion(it), it) }
    }

    @Test
    fun introCommas() {
        assertTrue(Autopunct.introComma("", "Yes"))
        assertTrue(Autopunct.introComma("", "honestly"))
        assertTrue(Autopunct.introComma("By the ", "way"))
        assertTrue(Autopunct.introComma("of ", "course"))
        assertTrue(Autopunct.introComma("On the other ", "hand"))
        assertFalse(Autopunct.introComma("I ", "yes"))
        assertFalse(Autopunct.introComma("by the ", "road"))
        assertFalse(Autopunct.introComma("Yes, ", "yes"))
    }

    @Test
    fun commaBeforeJoiners() {
        assertTrue(Autopunct.commaBeforeBut("I wanted to go ", "but"))
        assertTrue(Autopunct.commaBeforeBut("It was late ", "although"))
        assertFalse(Autopunct.commaBeforeBut("I went ", "but"))
        assertFalse(Autopunct.commaBeforeBut("I did it even ", "though"))
        assertFalse(Autopunct.commaBeforeBut("I wanted to go, ", "but"))
    }

    @Test
    fun words() {
        assertEquals("don't", Autopunct.fixWord("dont"))
        assertEquals("Don't", Autopunct.fixWord("Dont"))
        assertEquals("I'm", Autopunct.fixWord("im"))
        assertEquals("I", Autopunct.fixWord("i"))
        assertEquals("I'll", Autopunct.fixWord("i'll"))
        assertEquals("can't", Autopunct.fixWord("cant"))
        assertNull(Autopunct.fixWord("well"))
        assertNull(Autopunct.fixWord("its"))
        assertNull(Autopunct.fixWord("were"))
    }

    @Test
    fun sentence() {
        assertEquals("how are you", Autopunct.currentSentence("Hi there. how are you"))
    }
}
