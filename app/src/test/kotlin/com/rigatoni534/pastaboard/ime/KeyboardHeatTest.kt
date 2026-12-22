package com.rigatoni534.pastaboard.ime

import androidx.compose.ui.graphics.Color
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

class KeyboardHeatTest {
    @Test
    fun coldKeysLookNormal() {
        assertEquals(Color.Transparent, heatColor(RoomTemp))
        assertNull(heatLabelColor(RoomTemp))
    }

    @Test
    fun defaultIsRedHot() {
        val c = heatColor(DefaultHeatTemp)
        assertEquals(1f, c.alpha)
        assertTrue(c.red > 0.7f && c.green < 0.3f && c.blue < 0.1f)
        assertEquals("Red hot", heatName(DefaultHeatTemp))
        assertEquals(Color.White, heatLabelColor(DefaultHeatTemp))
    }

    @Test
    fun everyTemperatureHasAColor() {
        var t = MinHeatTemp
        while (t <= MaxHeatTemp + 100f) {
            assertTrue(heatColor(t).alpha > 0f, "$t")
            t += 25f
        }
    }
}
