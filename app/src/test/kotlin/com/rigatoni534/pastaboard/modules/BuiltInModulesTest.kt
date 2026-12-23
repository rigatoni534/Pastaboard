package com.rigatoni534.pastaboard.modules

import org.json.JSONObject
import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class BuiltInModulesTest {
    /** Unit tests run from app/. */
    private fun listing(id: String) = JSONObject(File("../modules/$id/module.json").readText())

    @Test
    fun everyModuleCreatesTheClassItsListingNames() {
        for (id in BuiltInModules.ids) {
            val module = assertNotNull(BuiltInModules.create(id), id)
            assertEquals(listing(id).getString("entry"), module.javaClass.name)
        }
    }

    @Test
    fun everyListingReads() {
        for (id in BuiltInModules.ids) {
            val m = ModuleManifest.fromJson(listing(id))
            assertEquals(id, m.id)
            assertTrue(m.permissions.isNotEmpty(), id)
            assertFalse("internet" in m.permissions, id)
        }
    }

    @Test
    fun gradleBuildsInTheSameModules() {
        val gradle = File("build.gradle.kts").readText().substringAfter("val builtInModules = listOf(").substringBefore(")")
        assertEquals(BuiltInModules.ids, Regex("\"([a-z-]+)\"").findAll(gradle).map { it.groupValues[1] }.toList())
    }

    @Test
    fun modulesLeftOffPlayAreNotThere() {
        assertNull(BuiltInModules.create("spammer"))
        assertNull(BuiltInModules.create("define"))
        assertFalse(BuiltInModules.hasToolbarItem("m:spammer:spam"))
        assertTrue(BuiltInModules.hasToolbarItem("m:calculator:calculate"))
        assertTrue(BuiltInModules.hasToolbarItem("clipboard"))
    }
}
