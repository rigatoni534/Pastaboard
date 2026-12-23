package com.rigatoni534.pastaboard.modules

import kotlin.test.Test
import kotlin.test.assertEquals

class ModuleStatesTest {
    @Test
    fun savesAndReadsBack() {
        val states = mapOf(
            "calculator" to ModuleState(enabled = true),
            "text-expander" to ModuleState(enabled = false, settings = mapOf("shortcuts" to "brb = be right back\nomw = on my way")),
        )
        assertEquals(states, ModuleStates.fromJson(ModuleStates.toJson(states)))
    }

    @Test
    fun leavesOutUnknownModules() {
        val text = """{"calculator": {"enabled": true, "settings": {}}, "spammer": {"enabled": true, "settings": {}}}"""
        assertEquals(setOf("calculator"), ModuleStates.fromJson(text).keys)
    }

    @Test
    fun readsTheGitHubAppsModules() {
        val text = """[
            {"manifest": {"id": "text-expander", "name": "Text Expander", "file": "x.jar"}, "enabled": true,
             "settings": {"shortcuts": "brb = be right back"}, "granted": ["readTyping"]},
            {"manifest": {"id": "styler", "name": "Styler"}, "enabled": false, "settings": {}},
            {"manifest": {"id": "spammer", "name": "Spammer"}, "enabled": true, "settings": {}},
            {"manifest": {"id": "someones-module", "name": "Someone's module"}, "settings": {}}
        ]"""
        val imported = ModuleStates.fromInstalled(text)
        assertEquals(
            mapOf(
                "text-expander" to ModuleState(true, mapOf("shortcuts" to "brb = be right back")),
                "styler" to ModuleState(false),
            ),
            imported.states,
        )
        assertEquals(listOf("Spammer", "Someone's module"), imported.skipped)
    }
}
