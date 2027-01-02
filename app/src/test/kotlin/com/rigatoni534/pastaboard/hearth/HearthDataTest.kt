package com.rigatoni534.pastaboard.hearth

import com.rigatoni534.pastaboard.hearth.HearthData.id
import com.rigatoni534.pastaboard.settings.KeyboardSettings
import com.rigatoni534.pastaboard.settings.ThemeMode
import com.rigatoni534.pastaboard.settings.ThemePresets
import java.time.LocalDate
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class HearthDataTest {
    @Test
    fun themeIdsAreUnique() {
        val ids = ThemePresets.map { it.id } + HearthData.WallpaperTheme + HearthData.CustomTheme
        assertEquals(ids.size, ids.toSet().size)
    }

    @Test
    fun everyThemeCanBePickedAndIsReportedBack() {
        for (preset in ThemePresets) {
            val picked = HearthData.withTheme(KeyboardSettings(), preset.id, true)!!
            assertEquals(preset.id, HearthData.currentTheme(picked, true))
            if (preset.amoled) assertEquals(ThemeMode.Dark, picked.themeMode)
        }
    }

    @Test
    fun wallpaperCustomAndUnknownThemes() {
        assertEquals("wallpaper", HearthData.currentTheme(KeyboardSettings(), true))
        assertEquals("custom", HearthData.currentTheme(KeyboardSettings(dynamicColor = false, seedColor = 1), true))
        assertNull(HearthData.withTheme(KeyboardSettings(), "wallpaper", false))
        assertNull(HearthData.withTheme(KeyboardSettings(), "nope", true))
    }

    @Test
    fun streakCountsBackFromTodayOrYesterday() {
        val today = LocalDate.of(2027, 1, 1)
        fun days(vararg back: Long) = back.map { today.minusDays(it) }.toSet()
        assertEquals(3, HearthData.currentStreak(days(0, 1, 2, 4), today))
        assertEquals(2, HearthData.currentStreak(days(1, 2), today))
        assertEquals(0, HearthData.currentStreak(days(2, 3), today))
        assertEquals(0, HearthData.currentStreak(emptySet(), today))
    }
}
