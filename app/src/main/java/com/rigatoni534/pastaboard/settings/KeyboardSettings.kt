package com.rigatoni534.pastaboard.settings

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

enum class ThemeMode { System, Light, Dark }

/** Subset of MaterialKolor palette styles that look good on a keyboard. */
enum class ColorStyle(val label: String) {
    Expressive("Expressive"),
    TonalSpot("Calm"),
    Vibrant("Vibrant"),
    Fidelity("Faithful"),
    Neutral("Neutral"),
}

data class KeyboardSettings(
    val themeMode: ThemeMode = ThemeMode.System,
    val dynamicColor: Boolean = true,
    val seedColor: Int = SeedColors.first(),
    val colorStyle: ColorStyle = ColorStyle.Expressive,
    /** Google Fonts family name, or null for the system font. */
    val fontName: String? = null,
    /** 0f = off, 1f = strongest. */
    val vibration: Float = 0.5f,
    val keyPopup: Boolean = true,
    val onboarded: Boolean = false,
)

val SeedColors = listOf(
    0xFF6750A4.toInt(), // violet
    0xFF4A6CF7.toInt(), // blue
    0xFF00897B.toInt(), // teal
    0xFF4CAF50.toInt(), // green
    0xFFF9A825.toInt(), // amber
    0xFFFF7043.toInt(), // orange
    0xFFE53935.toInt(), // red
    0xFFEC407A.toInt(), // pink
    0xFF8D6E63.toInt(), // brown
    0xFF607D8B.toInt(), // slate
)

/** Fonts offered in the picker; any other Google Fonts family can be typed in by name. */
val SuggestedFonts = listOf(
    "Roboto Flex", "Inter", "Nunito", "Lexend", "Outfit", "Figtree", "DM Sans", "Manrope",
    "Rubik", "Quicksand", "Poppins", "Space Grotesk", "Comfortaa", "Atkinson Hyperlegible",
)

private val Context.dataStore: DataStore<Preferences> by preferencesDataStore(name = "settings")

object SettingsRepository {
    private val THEME = stringPreferencesKey("theme_mode")
    private val DYNAMIC = booleanPreferencesKey("dynamic_color")
    private val SEED = intPreferencesKey("seed_color")
    private val STYLE = stringPreferencesKey("color_style")
    private val FONT = stringPreferencesKey("font_name")
    private val VIBRATION = floatPreferencesKey("vibration")
    private val KEY_POPUP = booleanPreferencesKey("key_popup")
    private val ONBOARDED = booleanPreferencesKey("onboarded")

    fun flow(context: Context): Flow<KeyboardSettings> =
        context.applicationContext.dataStore.data.map { p ->
            val d = KeyboardSettings()
            KeyboardSettings(
                themeMode = p[THEME]?.let { runCatching { ThemeMode.valueOf(it) }.getOrNull() } ?: d.themeMode,
                dynamicColor = p[DYNAMIC] ?: d.dynamicColor,
                seedColor = p[SEED] ?: d.seedColor,
                colorStyle = p[STYLE]?.let { runCatching { ColorStyle.valueOf(it) }.getOrNull() } ?: d.colorStyle,
                fontName = p[FONT]?.takeIf { it.isNotBlank() },
                vibration = p[VIBRATION] ?: d.vibration,
                keyPopup = p[KEY_POPUP] ?: d.keyPopup,
                onboarded = p[ONBOARDED] ?: d.onboarded,
            )
        }.distinctUntilChanged()

    suspend fun current(context: Context): KeyboardSettings = flow(context).first()

    suspend fun update(context: Context, transform: (KeyboardSettings) -> KeyboardSettings) {
        context.applicationContext.dataStore.edit { p ->
            val d = KeyboardSettings()
            val old = KeyboardSettings(
                themeMode = p[THEME]?.let { runCatching { ThemeMode.valueOf(it) }.getOrNull() } ?: d.themeMode,
                dynamicColor = p[DYNAMIC] ?: d.dynamicColor,
                seedColor = p[SEED] ?: d.seedColor,
                colorStyle = p[STYLE]?.let { runCatching { ColorStyle.valueOf(it) }.getOrNull() } ?: d.colorStyle,
                fontName = p[FONT]?.takeIf { it.isNotBlank() },
                vibration = p[VIBRATION] ?: d.vibration,
                keyPopup = p[KEY_POPUP] ?: d.keyPopup,
                onboarded = p[ONBOARDED] ?: d.onboarded,
            )
            val new = transform(old)
            p[THEME] = new.themeMode.name
            p[DYNAMIC] = new.dynamicColor
            p[SEED] = new.seedColor
            p[STYLE] = new.colorStyle.name
            if (new.fontName == null) p.remove(FONT) else p[FONT] = new.fontName
            p[VIBRATION] = new.vibration
            p[KEY_POPUP] = new.keyPopup
            p[ONBOARDED] = new.onboarded
        }
    }
}
