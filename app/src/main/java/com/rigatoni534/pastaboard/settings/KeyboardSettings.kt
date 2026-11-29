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
    Rainbow("Rainbow"),
    FruitSalad("Fruit salad"),
    Monochrome("Monochrome"),
}

/** One-tap themes: a seed color plus a palette style (and pure black for AMOLED screens). */
data class ThemePreset(val name: String, val seed: Int, val style: ColorStyle, val amoled: Boolean = false)

val ThemePresets = listOf(
    ThemePreset("Lavender", 0xFF6750A4.toInt(), ColorStyle.Expressive),
    ThemePreset("Ocean", 0xFF0277BD.toInt(), ColorStyle.Vibrant),
    ThemePreset("Forest", 0xFF2E7D32.toInt(), ColorStyle.TonalSpot),
    ThemePreset("Sunset", 0xFFFF7043.toInt(), ColorStyle.Expressive),
    ThemePreset("Cherry", 0xFFD81B60.toInt(), ColorStyle.Vibrant),
    ThemePreset("Rainbow", 0xFF4A6CF7.toInt(), ColorStyle.Rainbow),
    ThemePreset("Fruit salad", 0xFFF9A825.toInt(), ColorStyle.FruitSalad),
    ThemePreset("Graphite", 0xFF607D8B.toInt(), ColorStyle.Monochrome),
    ThemePreset("Midnight", 0xFF3949AB.toInt(), ColorStyle.TonalSpot, amoled = true),
    ThemePreset("Pure black", 0xFF9E9E9E.toInt(), ColorStyle.Monochrome, amoled = true),
)

data class KeyboardSettings(
    val themeMode: ThemeMode = ThemeMode.System,
    val dynamicColor: Boolean = true,
    val seedColor: Int = SeedColors.first(),
    val colorStyle: ColorStyle = ColorStyle.Expressive,
    /** Google Fonts family name, or null for the system font. */
    val fontName: String? = null,
    /** Vibration strength: 0f = off, 1f = strongest. */
    val vibration: Float = 0.5f,
    /** Vibration length per key press, in milliseconds. */
    val vibrationMs: Int = 12,
    /** Pure black backgrounds in dark mode (saves battery on OLED screens). */
    val amoled: Boolean = false,
    /** 0 = standard, 0.5 = medium, 1 = high contrast (custom colors only). */
    val contrast: Float = 0f,
    val keyPopup: Boolean = true,
    /** Opt-in: adapt key hitboxes from everyday typing (stores tap offsets only, never text). */
    val learnFromTyping: Boolean = false,
    /** Opt-in: count words, letters and typing time (numbers only, never text). */
    val statsEnabled: Boolean = false,
    /** Tool ids shown in the toolbar, in order (the menu button is always first). */
    val toolbar: List<String> = DefaultToolbar,
    /** The always-visible slot on the right end of the toolbar. */
    val omniTool: String = "clipboard",
    /** Keyboard height multiplier, changed with the resize tool. */
    val heightScale: Float = 1f,
    val floating: Boolean = false,
    /** Floating keyboard position as fractions (0..1) of the free space. */
    val floatX: Float = 0.5f,
    val floatY: Float = 0.6f,
    /** Opt-in extra: on-device translation between English and [translateLanguage]. */
    val translateEnabled: Boolean = false,
    val translateLanguage: String = "es",
    val onboarded: Boolean = false,
)

val DefaultToolbar = listOf("floating", "translate", "voice", "undo", "theme")
const val MaxToolbarItems = 6
const val MinHeightScale = 0.7f
const val MaxHeightScale = 1.4f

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
    private val LEARN = booleanPreferencesKey("learn_from_typing")
    private val STATS = booleanPreferencesKey("stats_enabled")
    private val TOOLBAR = stringPreferencesKey("toolbar")
    private val HEIGHT = floatPreferencesKey("height_scale")
    private val FLOATING = booleanPreferencesKey("floating")
    private val FLOAT_X = floatPreferencesKey("float_x")
    private val FLOAT_Y = floatPreferencesKey("float_y")
    private val VIBRATION_MS = intPreferencesKey("vibration_ms")
    private val AMOLED = booleanPreferencesKey("amoled")
    private val CONTRAST = floatPreferencesKey("contrast")
    private val OMNI = stringPreferencesKey("omni_tool")
    private val TRANSLATE = booleanPreferencesKey("translate_enabled")
    private val TRANSLATE_LANG = stringPreferencesKey("translate_language")

    private fun read(p: Preferences): KeyboardSettings {
        val d = KeyboardSettings()
        return KeyboardSettings(
            themeMode = p[THEME]?.let { runCatching { ThemeMode.valueOf(it) }.getOrNull() } ?: d.themeMode,
            dynamicColor = p[DYNAMIC] ?: d.dynamicColor,
            seedColor = p[SEED] ?: d.seedColor,
            colorStyle = p[STYLE]?.let { runCatching { ColorStyle.valueOf(it) }.getOrNull() } ?: d.colorStyle,
            fontName = p[FONT]?.takeIf { it.isNotBlank() },
            vibration = p[VIBRATION] ?: d.vibration,
            keyPopup = p[KEY_POPUP] ?: d.keyPopup,
            learnFromTyping = p[LEARN] ?: d.learnFromTyping,
            statsEnabled = p[STATS] ?: d.statsEnabled,
            toolbar = p[TOOLBAR]?.split(',')?.filter(String::isNotBlank) ?: d.toolbar,
            heightScale = (p[HEIGHT] ?: d.heightScale).coerceIn(MinHeightScale, MaxHeightScale),
            floating = p[FLOATING] ?: d.floating,
            floatX = p[FLOAT_X] ?: d.floatX,
            floatY = p[FLOAT_Y] ?: d.floatY,
            vibrationMs = p[VIBRATION_MS] ?: d.vibrationMs,
            amoled = p[AMOLED] ?: d.amoled,
            contrast = p[CONTRAST] ?: d.contrast,
            omniTool = p[OMNI] ?: d.omniTool,
            translateEnabled = p[TRANSLATE] ?: d.translateEnabled,
            translateLanguage = p[TRANSLATE_LANG] ?: d.translateLanguage,
            onboarded = p[ONBOARDED] ?: d.onboarded,
        )
    }

    fun flow(context: Context): Flow<KeyboardSettings> =
        context.applicationContext.dataStore.data.map(::read).distinctUntilChanged()

    suspend fun current(context: Context): KeyboardSettings = flow(context).first()

    suspend fun update(context: Context, transform: (KeyboardSettings) -> KeyboardSettings) {
        context.applicationContext.dataStore.edit { p ->
            val new = transform(read(p))
            p[THEME] = new.themeMode.name
            p[DYNAMIC] = new.dynamicColor
            p[SEED] = new.seedColor
            p[STYLE] = new.colorStyle.name
            if (new.fontName == null) p.remove(FONT) else p[FONT] = new.fontName
            p[VIBRATION] = new.vibration
            p[KEY_POPUP] = new.keyPopup
            p[LEARN] = new.learnFromTyping
            p[STATS] = new.statsEnabled
            p[TOOLBAR] = new.toolbar.joinToString(",")
            p[HEIGHT] = new.heightScale
            p[FLOATING] = new.floating
            p[FLOAT_X] = new.floatX
            p[FLOAT_Y] = new.floatY
            p[VIBRATION_MS] = new.vibrationMs
            p[AMOLED] = new.amoled
            p[CONTRAST] = new.contrast
            p[OMNI] = new.omniTool
            p[TRANSLATE] = new.translateEnabled
            p[TRANSLATE_LANG] = new.translateLanguage
            p[ONBOARDED] = new.onboarded
        }
    }
}
