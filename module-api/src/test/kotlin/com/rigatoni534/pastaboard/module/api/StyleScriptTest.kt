package com.rigatoni534.pastaboard.module.api

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class StyleScriptTest {
    @Test
    fun parsesBlocksValuesAndKeys() {
        val r = StyleScript.parse(
            """
            // comment
            keyboard { background = Color(0xFF1B1B1F) }
            keys {
                background = Color("#2B2B33")
                foreground = Color.White
                corner = 14.dp
                font = "Lexend"
                fontSize = 24.sp
                fontWeight = FontWeight.Bold
                border { width = 1.dp; color = Color(0x33FFFFFF) }
            }
            accentKeys { background = Color(255, 112, 67) }
            key("q") { background = Color.Magenta; label = "Q!" }
            key("space") { corner = 30.dp }
            press { scale = 0.8f; rotation = -6f; spring(dampingRatio = 0.3f, stiffness = 600f) }
            theme { seed = Color.Blue; secondaryContainer = Color(0xFF223344) }
            """.trimIndent(),
        )
        assertTrue(r.errors.isEmpty(), r.errors.toString())
        val p = r.properties
        assertEquals("#FF1B1B1F", p["keyboard.background"])
        assertEquals("#2B2B33", p["key.background"])
        assertEquals("#FFFFFFFF", p["key.foreground"])
        assertEquals("14", p["key.corner"])
        assertEquals("Lexend", p["key.font"])
        assertEquals("24", p["key.fontSize"])
        assertEquals("700", p["key.fontWeight"])
        assertEquals("1", p["key.border.width"])
        assertEquals("#33FFFFFF", p["key.border.color"])
        assertEquals("#FFFF7043", p["key.accent.background"])
        assertEquals("#FFFF00FF", p["key[q].background"])
        assertEquals("Q!", p["key[q].label"])
        assertEquals("30", p["key[space].corner"])
        assertEquals("0.8", p["press.scale"])
        assertEquals("-6", p["press.rotation"])
        assertEquals("0.3", p["press.damping"])
        assertEquals("600", p["press.stiffness"])
        assertEquals("#FF2196F3", p["theme.seed"])
        assertEquals("#FF223344", p["theme.secondaryContainer"])
    }

    @Test
    fun reportsMistakesWithLineNumbers() {
        val r = StyleScript.parse("keys {\n  colour = Color.Red\n}\nwobble { }")
        assertTrue(r.errors.any { it.startsWith("Line 2") && "colour" in it }, r.errors.toString())
        assertTrue(r.errors.any { it.startsWith("Line 4") && "wobble" in it }, r.errors.toString())
    }
}
