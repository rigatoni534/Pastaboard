package com.rigatoni534.pastaboard.widget

import com.rigatoni534.pastaboard.widget.WidgetData.id
import com.rigatoni534.pastaboard.settings.KeyboardSettings
import com.rigatoni534.pastaboard.settings.ThemeMode
import com.rigatoni534.pastaboard.settings.ThemePresets
import java.time.LocalDate
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class WidgetDataTest {
    @Test
    fun themeIdsAreUnique() {
        val ids = ThemePresets.map { it.id } + WidgetData.WallpaperTheme + WidgetData.CustomTheme
        assertEquals(ids.size, ids.toSet().size)
    }

    @Test
    fun everyThemeCanBePickedAndIsReportedBack() {
        for (preset in ThemePresets) {
            val picked = WidgetData.withTheme(KeyboardSettings(), preset.id, true)!!
            assertEquals(preset.id, WidgetData.currentTheme(picked, true))
            if (preset.amoled) assertEquals(ThemeMode.Dark, picked.themeMode)
        }
    }

    @Test
    fun wallpaperCustomAndUnknownThemes() {
        assertEquals("wallpaper", WidgetData.currentTheme(KeyboardSettings(), true))
        assertEquals("custom", WidgetData.currentTheme(KeyboardSettings(dynamicColor = false, seedColor = 1), true))
        assertNull(WidgetData.withTheme(KeyboardSettings(), "wallpaper", false))
        assertNull(WidgetData.withTheme(KeyboardSettings(), "nope", true))
    }

    @Test
    fun streakCountsBackFromTodayOrYesterday() {
        val today = LocalDate.of(2027, 1, 1)
        fun days(vararg back: Long) = back.map { today.minusDays(it) }.toSet()
        assertEquals(3, WidgetData.currentStreak(days(0, 1, 2, 4), today))
        assertEquals(2, WidgetData.currentStreak(days(1, 2), today))
        assertEquals(0, WidgetData.currentStreak(days(2, 3), today))
        assertEquals(0, WidgetData.currentStreak(emptySet(), today))
    }
}
