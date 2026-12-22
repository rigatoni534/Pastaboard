package com.rigatoni534.pastaboard.ime

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class LetterLayoutsTest {
    @Test
    fun everyLayoutHasTheWholeAlphabetOnce() {
        for (l in LetterLayouts.all) {
            val keys = l.rows.joinToString("") + l.left + l.right
            assertEquals(keys.length, keys.toSet().size, "${l.id} repeats a key")
            assertTrue(('a'..'z').all { it in keys }, "${l.id} is missing a letter")
            assertEquals(3, l.rows.size)
        }
    }

    @Test
    fun rowsFit() {
        for (l in LetterLayouts.all) {
            for (r in 0..2) assertTrue(l.inset(r) >= 0f, "${l.id} row $r")
            assertTrue(l.inset(2) >= 1f, "${l.id} has no room for shift")
        }
    }

    @Test
    fun qwertyIsUnchanged() {
        val q = LetterLayouts.Qwerty
        assertEquals(10, q.columns)
        assertEquals(listOf(0f, 0.5f, 1.5f), (0..2).map(q::inset))
        assertEquals(11, LetterLayouts.all.size)
        assertEquals(LetterLayouts.all.size, LetterLayouts.all.map { it.id }.toSet().size)
        assertEquals(q, LetterLayouts.byId("nope"))
    }
}
