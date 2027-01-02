package com.rigatoni534.pastaboard.stats

import java.time.LocalDate
import kotlin.test.Test
import kotlin.test.assertEquals

class TypoRateTest {
    @Test
    fun daysBeforeTyposWereCountedAreLeftOut() {
        val today = LocalDate.of(2027, 1, 2)
        val days = listOf(
            DayStats(today.minusDays(2), 5000, 25000, 0),
            DayStats(today.minusDays(1), 100, 500, 0, autocorrected = 6, undone = 2, fixed = 1, backspaces = 30),
            DayStats(today, 100, 500, 0),
        )
        val t = Totals(5200, 26000, 0, days)
        assertEquals(200, t.typoWords)
        assertEquals(1000, t.typoLetters)
        assertEquals(0.025, t.typoRate)
    }
}
