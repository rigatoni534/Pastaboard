package com.rigatoni534.pastaboard.ime

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class GrillTest {
    /** Cooks one side, flips it, and cooks the other. */
    private fun cook(plate: Float, first: Float, second: Float = first, cheese: Boolean = false): Patty {
        val p = Patty(0.5f, 0.5f)
        fun run(seconds: Float) = repeat((seconds * 60).toInt()) { p.cook(plate, 1 / 60f) }
        run(first)
        p.flip()
        run(0.4f)
        if (cheese) p.addCheese()
        run(second)
        return p
    }

    @Test
    fun mediumOnAModerateGrill() {
        val p = cook(200f, 13f, cheese = true)
        assertEquals(Doneness.Medium, Doneness.of(p.core))
        assertEquals("golden crust", searName(p.sear[0]))
        assertTrue(p.score(Order(Doneness.Medium, cheese = true)) >= 90)
    }

    @Test
    fun everyOrderCanBeCookedWell() {
        for (d in listOf(Doneness.Rare, Doneness.MediumRare, Doneness.Medium, Doneness.MediumWell, Doneness.WellDone)) {
            val best = (GrillFrom.toInt()..GrillTo.toInt() step 10).maxOf { t ->
                (5..40).maxOf { s -> cook(t.toFloat(), s.toFloat()).score(Order(d, cheese = false)) }
            }
            assertTrue(best >= 95, "$d tops out at $best")
        }
    }

    @Test
    fun tooHotBurnsOutsideAndStaysRawInside() {
        for ((plate, seconds) in listOf(300f to 5f, 400f to 4f, 500f to 1.6f)) {
            val p = cook(plate, seconds)
            assertTrue(p.sear.all { it > 1.5f }, "$plate: ${p.sear.toList()}")
            assertEquals(Doneness.Raw, Doneness.of(p.core), "$plate")
        }
    }

    @Test
    fun redHotMakesCharcoal() {
        val p = cook(DefaultHeatTemp, 3f)
        assertTrue(p.ruined)
        assertEquals(0, p.score(Order(Doneness.WellDone, cheese = false)))
    }

    @Test
    fun coldKeysCookNothing() {
        val p = cook(RoomTemp, 60f)
        assertEquals(Doneness.Raw, Doneness.of(p.core))
        assertEquals("pale", searName(p.sear[0]))
    }

    @Test
    fun flippingLosesTheCheese() {
        val p = cook(200f, 10f, cheese = true)
        assertTrue(p.cheese)
        p.flip()
        assertTrue(!p.cheese)
    }

    @Test
    fun wrongOrderScoresLess() {
        val p = cook(200f, 13f)
        val right = p.score(Order(Doneness.Medium, cheese = false))
        assertTrue(right > p.score(Order(Doneness.Rare, cheese = false)))
        assertTrue(right > p.score(Order(Doneness.Medium, cheese = true)))
    }
}
