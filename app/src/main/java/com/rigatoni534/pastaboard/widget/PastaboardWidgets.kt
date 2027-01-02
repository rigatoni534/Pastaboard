package com.rigatoni534.pastaboard.widget

import android.content.Context
import android.graphics.drawable.Icon
import android.os.Build
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import com.materialkolor.PaletteStyle
import com.materialkolor.dynamicColorScheme
import com.materialkolor.dynamiccolor.ColorSpec
import com.rigatoni534.betterwidgets.BetterWidgetProvider
import com.rigatoni534.betterwidgets.BetterWidgets
import com.rigatoni534.betterwidgets.Choice
import com.rigatoni534.betterwidgets.Group
import com.rigatoni534.betterwidgets.Widget
import com.rigatoni534.betterwidgets.action
import com.rigatoni534.betterwidgets.widget
import com.rigatoni534.pastaboard.R
import com.rigatoni534.pastaboard.settings.KeyboardSettings
import com.rigatoni534.pastaboard.settings.SettingsRepository
import com.rigatoni534.pastaboard.settings.ThemePresets
import com.rigatoni534.pastaboard.stats.StatsWidget
import com.rigatoni534.pastaboard.stats.Totals
import com.rigatoni534.pastaboard.stats.TypingStats
import com.rigatoni534.pastaboard.widget.WidgetData.id
import java.text.NumberFormat
import java.time.LocalDate
import java.time.format.TextStyle
import java.util.Locale
import kotlin.math.roundToInt
import kotlinx.coroutines.runBlocking

/**
 * Typing stats and a theme picker for homescreens that know Better Widgets (see docs/better-widget.md).
 * Only the homescreen the user picked gets an answer, and only counts and theme colors: nothing typed.
 */
class PastaboardWidgets : BetterWidgetProvider() {

    override fun content(context: Context, id: String, size: Size): Widget? {
        if (id != WidgetId) return null
        val settings = runBlocking { SettingsRepository.current(context) }
        // Small: one row. Taller: themes too. Taller still: the week's bars.
        val themes = size.heightDp >= 130
        val bars = settings.statsEnabled && size.heightDp >= 210
        return widget {
            column(gap = 12, arrange = "center") {
                if (settings.statsEnabled) stats(context, wide = size.widthDp >= 240, bars = bars) else statsOff()
                if (themes) {
                    choices(themes(context), picked = WidgetData.currentTheme(settings, wallpaperAvailable))
                        .tap(action("theme")).describe("Keyboard theme")
                }
            }
        }.image("keyboard", Icon.createWithResource(context, R.drawable.ms_keyboard))
    }

    private fun Group.keyboardIcon() =
        icon("keyboard", 24, "on_primary").background("primary").shape("cookie_9").padding(10)

    private fun Group.statsOff() = row(gap = 12) {
        keyboardIcon()
        column {
            text("Typing stats", "title", bold = true)
            text("Counts stay on your phone", "small", color = "muted")
        }.weight()
        button("Turn on", style = "tonal").tap(action("stats_on"))
    }

    private fun Group.stats(context: Context, wide: Boolean, bars: Boolean) {
        val history = TypingStats.history(context)
        val today = LocalDate.now()
        val all = Totals.of(history, LocalDate.MIN, LocalDate.MAX)
        val now = Totals.of(history, today, today)
        val typed = all.days.filter { it.words > 0 || it.letters > 0 }.mapTo(HashSet()) { it.date }
        val streak = WidgetData.currentStreak(typed, today)
        row(gap = 12) {
            keyboardIcon()
            column {
                text(if (now.words == 1L) "1 word" else "${number(now.words)} words", "title_large", bold = true)
                text(if (streak > 1) "Today · $streak days in a row" else "Today", "small", color = "muted")
            }.weight()
            val wpm = now.wpm.roundToInt()
            if (wide && wpm > 0) {
                column(align = "center") {
                    text("$wpm", "title", bold = true)
                    text("wpm", "small")
                }.background("tertiary_container").corner(16).padding(10)
            }
        }
        if (bars) {
            val week = TypingStats.read(context).days
            bars(
                week.map { it.words },
                week.map { it.date.dayOfWeek.getDisplayName(TextStyle.NARROW, Locale.getDefault()) },
                marked = week.lastIndex,
            ).weight().describe("Words on each of the last 7 days")
        }
    }

    override fun action(context: Context, id: String, action: String, value: Any?) {
        val edit: (KeyboardSettings) -> KeyboardSettings = when (action) {
            "theme" -> { s -> WidgetData.withTheme(s, value as? String ?: "", wallpaperAvailable) ?: s }
            "stats_on" -> { s -> s.copy(statsEnabled = true) }
            else -> return
        }
        runBlocking { SettingsRepository.update(context, edit) }
        StatsWidget.refresh(context)
    }

    private fun themes(context: Context): List<Choice> {
        if (!wallpaperAvailable) return presetThemes
        fun system(id: Int) = hex(context.getColor(id))
        val wallpaper = Choice(
            WidgetData.WallpaperTheme, "Wallpaper",
            listOf(system(android.R.color.system_accent1_600), system(android.R.color.system_accent2_600), system(android.R.color.system_accent3_600)),
        )
        return listOf(wallpaper) + presetThemes
    }

    /** Built once: generating the schemes takes a moment. Same colors as the app's theme row. */
    private val presetThemes: List<Choice> by lazy {
        ThemePresets.map { preset ->
            val scheme = dynamicColorScheme(
                seedColor = Color(preset.seed),
                isDark = preset.amoled,
                style = PaletteStyle.valueOf(preset.style.name),
                specVersion = ColorSpec.SpecVersion.SPEC_2025,
            )
            val surface = if (preset.amoled) Color.Black else scheme.surfaceContainerHighest
            Choice(preset.id, preset.name, listOf(scheme.primary, scheme.secondary, scheme.tertiary, surface).map { hex(it.toArgb()) })
        }
    }

    companion object {
        /** Saved on people's homescreens, so it can't change. Also in res/xml/better_widgets.xml. */
        private const val WidgetId = "stats_theme"

        private val wallpaperAvailable get() = Build.VERSION.SDK_INT >= Build.VERSION_CODES.S

        private fun hex(argb: Int) = "#%06X".format(Locale.ROOT, argb and 0xFFFFFF)

        private fun number(n: Long) = NumberFormat.getIntegerInstance().format(n)

        /** Stats or the theme changed: the homescreen asks again if the widget's on screen. */
        fun changed(context: Context) {
            runCatching { BetterWidgets.changed(context, WidgetId) }
        }
    }
}
