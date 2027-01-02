package com.rigatoni534.pastaboard.hearth

import com.rigatoni534.pastaboard.settings.KeyboardSettings
import com.rigatoni534.pastaboard.settings.ThemeMode
import com.rigatoni534.pastaboard.settings.ThemePreset
import com.rigatoni534.pastaboard.settings.ThemePresets
import java.time.LocalDate

/** The parts of what Hearth's widget sees that don't need Android, so they can be unit tested. */
object HearthData {
    /** Material You colors from the wallpaper. */
    const val WallpaperTheme = "wallpaper"

    /** Colors picked by hand that match no ready-made theme. Reported, but can't be chosen. */
    const val CustomTheme = "custom"

    /** "Fruit salad" → "fruit_salad". */
    val ThemePreset.id: String get() = name.lowercase().replace(' ', '_')

    fun currentTheme(s: KeyboardSettings, wallpaperAvailable: Boolean): String {
        if (s.dynamicColor && wallpaperAvailable) return WallpaperTheme
        return ThemePresets.firstOrNull { s.seedColor == it.seed && s.colorStyle == it.style && s.amoled == it.amoled }
            ?.id ?: CustomTheme
    }

    /** [s] with theme [id] picked, the same as tapping it in the app; null if there's no such theme. */
    fun withTheme(s: KeyboardSettings, id: String, wallpaperAvailable: Boolean): KeyboardSettings? {
        if (id == WallpaperTheme) return if (wallpaperAvailable) s.copy(dynamicColor = true) else null
        val preset = ThemePresets.firstOrNull { it.id == id } ?: return null
        return s.copy(
            dynamicColor = false,
            seedColor = preset.seed,
            colorStyle = preset.style,
            amoled = preset.amoled,
            themeMode = if (preset.amoled) ThemeMode.Dark else s.themeMode,
        )
    }

    /** Days in a row with typing, up to [today]. A day that hasn't been typed on yet doesn't break it. */
    fun currentStreak(typed: Set<LocalDate>, today: LocalDate): Int {
        var day = if (today in typed) today else today.minusDays(1)
        var n = 0
        while (day in typed) {
            n++
            day = day.minusDays(1)
        }
        return n
    }
}
