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
assertEquals(HeatZone.Red, HeatZone.of(DefaultHeatTemp))
        assertEquals(Color.White, heatLabelColor(DefaultHeatTemp))
    }

    @Test
    fun everyTemperatureHasAColor() {
        var t = MinHeatTemp
        while (t <= MaxHeatTemp + 100f) {
            val a = heatColor(t).alpha
            assertTrue(if (t > 100f) a > 0f else a == 0f, "$t")
            t += 25f
        }
    }

    @Test
    fun theSliderReachesEveryBurgerTemperature() {
        assertEquals(MinHeatTemp, tempAt(0f))
        assertEquals(MaxHeatTemp, tempAt(1f))
        for (t in listOf(50f, 140f, 200f, 260f, 800f, 1000f, 1500f)) assertEquals(t, tempAt(sliderAt(t)))
        // At least a tenth of the slider is good for cooking.
        assertTrue(sliderAt(GrillTo) - sliderAt(GrillFrom) > 0.1f)
    }

    private fun meltFor(temp: Float, seconds: Float, from: Float = 0f): Float {
        var m = from
        repeat((seconds * 60).toInt()) { m = meltAfter(m, temp, 1 / 60f) }
        return m
    }

    @Test
    fun onlyMeltsWhenTooHot() {
        assertEquals(0f, meltFor(DefaultHeatTemp, 60f))
        assertTrue(meltFor(MeltTemp, 5f) in 0.1f..0.5f)
        assertEquals(1f, meltFor(MaxHeatTemp, 6f))
        assertEquals(0f, meltFor(DefaultHeatTemp, 4f, from = 1f))
    }

    @Test
    fun everyKeyEndsUpMelted() {
        for (id in listOf("q", "space", "enter", "backspace", null)) {
            val seed = meltSeed(id)
            assertTrue(seed in 0f..1f)
            assertEquals(0f, keyMelt(0f, seed))
            assertEquals(1f, keyMelt(1f, seed))
        }
        assertTrue(('a'..'z').map { meltSeed(it.toString()) }.toSet().size > 20)
    }
}
