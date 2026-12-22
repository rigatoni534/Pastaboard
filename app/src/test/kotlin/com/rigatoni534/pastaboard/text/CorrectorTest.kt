package com.rigatoni534.pastaboard.text

import android.content.SharedPreferences
import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** In-memory SharedPreferences, enough for the user word / fix stores. */
private class FakePrefs : SharedPreferences {
    val map = HashMap<String, Any?>()
    override fun getAll(): MutableMap<String, *> = map
    override fun getString(key: String, defValue: String?) = map[key] as? String ?: defValue
    @Suppress("UNCHECKED_CAST")
    override fun getStringSet(key: String, defValues: MutableSet<String>?) = (map[key] as? Set<String>)?.toMutableSet() ?: defValues
    override fun getInt(key: String, defValue: Int) = map[key] as? Int ?: defValue
    override fun getLong(key: String, defValue: Long) = map[key] as? Long ?: defValue
    override fun getFloat(key: String, defValue: Float) = map[key] as? Float ?: defValue
    override fun getBoolean(key: String, defValue: Boolean) = map[key] as? Boolean ?: defValue
    override fun contains(key: String) = key in map
    override fun registerOnSharedPreferenceChangeListener(l: SharedPreferences.OnSharedPreferenceChangeListener?) = Unit
    override fun unregisterOnSharedPreferenceChangeListener(l: SharedPreferences.OnSharedPreferenceChangeListener?) = Unit
    override fun edit(): SharedPreferences.Editor = object : SharedPreferences.Editor {
        override fun putString(key: String, value: String?) = apply { map[key] = value }
        override fun putStringSet(key: String, values: MutableSet<String>?) = apply { map[key] = values?.toSet() }
        override fun putInt(key: String, value: Int) = apply { map[key] = value }
        override fun putLong(key: String, value: Long) = apply { map[key] = value }
        override fun putFloat(key: String, value: Float) = apply { map[key] = value }
        override fun putBoolean(key: String, value: Boolean) = apply { map[key] = value }
        override fun remove(key: String) = apply { map.remove(key) }
        override fun clear() = apply { map.clear() }
        override fun commit() = true
        override fun apply() = Unit
    }
}

class CorrectorTest {
    private val dict = File("src/main/assets/dict_en.tsv").bufferedReader().useLines(Dictionary::fromLines)
    private val words = UserWords(FakePrefs())
    private val fixes = UserCorrections(FakePrefs())
    private val corrector = Corrector(dict, words, fixes)

    private fun auto(typed: String) = corrector.suggest(typed, null).autocorrect

    @Test
    fun commonTypos() {
        assertEquals("the", auto("teh"))
        assertEquals("hello", auto("helllo"))
        assertEquals("occasion", auto("ocasion"))
        assertEquals("don't", auto("dont"))
        assertNull(auto("the"))
    }

    @Test
    fun namesGetCapitals() {
        assertEquals("Paris", auto("paris"))
        assertEquals("Monday", auto("monday"))
        assertNull(auto("bill"), "bill is also a lowercase word")
        // Undo it once and it stops.
        fixes.reject("paris", "Paris")
        assertNull(auto("paris"))
    }

    @Test
    fun runTogetherWords() {
        assertEquals("of the", auto("ofthe"))
        assertEquals("in the", auto("inthe"))
        assertTrue(corrector.suggest("into", null).autocorrect == null, "real words aren't split")
    }

    @Test
    fun manualFixesAndBlockedWords() {
        fixes.addManual("omw", "On my way!")
        assertEquals("On my way!", auto("omw"))
        fixes.block("the")
        assertTrue(auto("teh") != "the")
        fixes.unblock("the")
        assertEquals("the", auto("teh"))
    }
}

class NeighboursTest {
    @Test
    fun neighboursFollowTheLayout() {
        val qwerty = Corrector.neighboursOn(com.rigatoni534.pastaboard.ime.LetterLayouts.Qwerty)
        assertEquals(setOf('q', 'e', 'a', 's'), qwerty['w'])
        assertEquals(setOf('f', 'h', 't', 'y', 'c', 'v', 'b'), qwerty['g'])
        val azerty = Corrector.neighboursOn(com.rigatoni534.pastaboard.ime.LetterLayouts.byId("azerty"))
        assertTrue('z' in azerty.getValue('a'))
    }
}
