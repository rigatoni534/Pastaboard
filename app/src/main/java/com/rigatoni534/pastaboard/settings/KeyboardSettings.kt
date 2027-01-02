package com.rigatoni534.pastaboard.settings

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

enum class ThemeMode { System, Light, Dark }

enum class KeyShape(val label: String) { Rounded("Rounded"), Pill("Pill"), Square("Square") }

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
    ThemePreset("Mint", 0xFF26A69A.toInt(), ColorStyle.TonalSpot),
    ThemePreset("Lemon", 0xFFFDD835.toInt(), ColorStyle.Vibrant),
    ThemePreset("Coral", 0xFFFF6F61.toInt(), ColorStyle.TonalSpot),
    ThemePreset("Grape", 0xFF8E24AA.toInt(), ColorStyle.Vibrant),
    ThemePreset("Sky", 0xFF64B5F6.toInt(), ColorStyle.TonalSpot),
    ThemePreset("Sakura", 0xFFF48FB1.toInt(), ColorStyle.Expressive),
    ThemePreset("Mocha", 0xFF795548.toInt(), ColorStyle.Fidelity),
    ThemePreset("Sand", 0xFFD7B98E.toInt(), ColorStyle.Neutral),
    ThemePreset("Ruby", 0xFFB71C1C.toInt(), ColorStyle.Fidelity),
    ThemePreset("Lime", 0xFF9CCC65.toInt(), ColorStyle.FruitSalad),
    ThemePreset("Deep sea", 0xFF006064.toInt(), ColorStyle.Expressive, amoled = true),
    ThemePreset("Neon", 0xFF00E676.toInt(), ColorStyle.Vibrant, amoled = true),
    ThemePreset("Ember", 0xFFFF3D00.toInt(), ColorStyle.Fidelity, amoled = true),
    ThemePreset("Aurora", 0xFF7C4DFF.toInt(), ColorStyle.Rainbow, amoled = true),
)

data class KeyboardSettings(
    val themeMode: ThemeMode = ThemeMode.System,
    val dynamicColor: Boolean = true,
    val seedColor: Int = SeedColors.first(),
    val colorStyle: ColorStyle = ColorStyle.Expressive,
    /** Google Fonts family name, "System font", or null for Google Sans Flex. */
    val fontName: String? = null,
    /** Google Sans Flex: how rounded, how wide (percent) and how much bolder or lighter. */
    val flexRound: Float = 100f,
    val flexWidth: Float = 100f,
    val flexWeight: Float = 0f,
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
    val autocorrect: Boolean = true,
    /** Offer the rest of a word or phrase in gray; swipe the space bar right to take it. */
    val autocomplete: Boolean = false,
    val emojiSuggestions: Boolean = true,
    /** Voice typing tidies capitals, apostrophes and end punctuation. */
    val voiceGrammar: Boolean = true,
    val suggestions: Boolean = true,
    val autoCapitalize: Boolean = true,
    val doubleSpacePeriod: Boolean = true,
    /** Experimental, opt-in: apostrophes, commas and question marks added for you. */
    val autopunctuation: Boolean = false,
    val keyShape: KeyShape = KeyShape.Rounded,
    /** Offer something you just copied in the toolbar. */
    val clipboardChip: Boolean = true,
    /** Quick settings shown on Home, in order (see QuickSetting ids in HomeScreen). */
    val homeQuick: List<String> = listOf("theme", "popup", "autocorrect", "learn", "trainer"),
    /** Offer a screenshot you just took in the toolbar (needs photo access). */
    val screenshotChip: Boolean = false,
    /** Show the long-press character in each key's corner. */
    val keyHints: Boolean = true,
    /** What's on the space bar: "none", "word" or "line". */
    val spaceLabel: String = "none",
    /** Pastaboard's own toolbar icons (off: Material Symbols, as before v33). */
    val newIcons: Boolean = true,
    /** Always-visible row of numbers above the letters. */
    val numberRow: Boolean = false,
    /** With the number row on, symbol pages get an extra row of symbols so their keys match the letters. */
    val symbolRow: Boolean = true,
    /** How long to hold a key for its alternate character. */
    val longPressMs: Int = 300,
    /** Key click sound volume (0 = off). */
    val keySound: Float = 0f,
    /** Everything gets bouncier, bolder and shapier. */
    val ultraExpressive: Boolean = false,
    /** Secret: toggle Ultra Expressive 5 times quickly. Everything becomes far too expressive. */
    val ultraMax: Boolean = false,
    /** Keep a history of copied text (recent items plus pinned ones). */
    val clipboardEnabled: Boolean = true,
    /** How many recent copies to keep (1-10). */
    val clipRecentCount: Int = 5,
    /** Recent copies older than this many minutes are forgotten (1-120). Pinned items stay. */
    val clipRecentMinutes: Int = 60,
    /** Swipe a clipboard item right to paste it, then send if the app has a Send button. */
    val quickPaste: Boolean = false,
    /** Plain taps on clipboard items quick paste too. */
    val quickPasteOnTap: Boolean = false,
    /** Changes whenever a new background image is picked; 0 = no image. */
    val backgroundImage: Long = 0L,
    /** Which ready-made background is in use ([com.rigatoni534.pastaboard.ime.BackgroundPreset] id), or "" for your own photo. */
    val backgroundPreset: String = "",
    /** How each Expressive background is tuned (see [com.rigatoni534.pastaboard.home.ExpressiveConfig]); "" = all default. */
    val expressive: String = "",
    /** Hide the toolbar: "off", "grow" (all of it, keys get taller), "shrink" (all of it, keyboard gets shorter) or "tools" (keep suggestions). */
    val hideToolbar: String = "off",
    /** Liquid glass: the app and keyboard turn to bendy, see-through glass. */
    val liquidGlass: Boolean = false,
    /** Liquid glass in the app. */
    val glassApp: Boolean = true,
    /** Liquid glass on the keyboard. */
    val glassKeyboard: Boolean = true,
    /** 0 = frosted, 1 = nearly clear. */
    val glassClarity: Float = 0.5f,
    /** Glass blur multiplier. */
    val glassBlur: Float = 1f,
    /** How much the glass bends at its edges (multiplier). */
    val glassBend: Float = 1f,
    /** Rainbow fringes where the glass bends. */
    val glassRainbow: Boolean = false,
    /** Liquid glass on Home (cards over the bouncing shapes). */
    val glassHome: Boolean = true,
    /** Liquid glass on every other page (Settings, Modules, Train, More, Extras...), with still shapes behind. */
    val glassPages: Boolean = true,
    /** The floating glass tab bar (off: the usual navigation bar). */
    val glassTabBar: Boolean = true,
    /** Popups (dialogs) as glass over the app. */
    val glassPopups: Boolean = true,
    /** The still Material shapes behind the other pages. */
    val glassShapes: Boolean = true,
    /** Liquid glass the way Apple does it: glass only for controls and navigation, content stays solid. */
    val faithfulGlass: Boolean = false,
    /** Material 3 Expressive by the book: the stock motion, type and components, none of Pastaboard's extras. */
    val faithfulExpressive: Boolean = false,
    /** Experimental, Better Together: keyboard colors follow the song an allowed app says is playing. */
    val songColors: Boolean = false,
    /** Experimental: swipe across the letters to type a word. */
    val glideTyping: Boolean = false,
    /** Experimental: draw a line behind your finger while gliding. */
    val glideTrail: Boolean = true,
    /** Experimental: which letter layout to use ([com.rigatoni534.pastaboard.ime.LetterLayouts] id). */
    val letterLayout: String = "qwerty",
    /** Experimental: one-handed mode exists, with its own toolbar button. */
    val oneHandedMode: Boolean = false,
    /** Experimental: a Feedback button in the toolbar, to say autocorrect got something wrong. */
    val feedbackTool: Boolean = false,
    /** One-handed mode is on right now. */
    val oneHandedOn: Boolean = false,
    /** Which side the one-handed keyboard sits on. */
    val oneHandedLeft: Boolean = false,
    /** How wide the one-handed keyboard is, as a share of the screen. */
    val oneHandedWidth: Float = 0.8f,
    /** More: the keyboard glows like hot metal. */
    val heatOn: Boolean = false,
    /** How hot it gets, in °C. */
    val heatTemp: Float = com.rigatoni534.pastaboard.ime.DefaultHeatTemp,
    /** Past its melting point, the keyboard melts. */
    val heatMelts: Boolean = true,
    /** Burgers can go on the keys, with a Grill tool for them. */
    val heatGrill: Boolean = true,
    /** Extras: fireworks over the app around New Year. */
    val fireworks: Boolean = false,
    /** Little fireworks on the keyboard as you type. */
    val fireworksKeyboard: Boolean = true,
    /** How often fireworks go off (multiplier). */
    val fireworksRate: Float = 1f,
    /** Use the phone's on-device speech engine when it has one (continuous, no restarts). */
    val voiceOnDevice: Boolean = true,
    /** Mask swear words in voice typing ("f***"). Off: you get the real word. */
    val voiceCensor: Boolean = false,
    /** Soft start and stop sounds for voice typing. */
    val voiceSounds: Boolean = true,
    /** Animations follow what you tapped: it swells into the page it opens. */
    val smartExpressive: Boolean = false,
    /** Extras: snow falls over the app (only in season, Dec 1 – Feb 1). */
    val snowfall: Boolean = false,
    /** Extras: snow piles up at the bottom of the screen. */
    val snowPile: Boolean = true,
    /** Snow on the ground is still there next time you open the app. */
    val snowKeep: Boolean = false,
    /** Nothing removes the snow on the ground (it still slides when you tilt). */
    val snowStick: Boolean = false,
    /** How fast snow falls (multiplier). */
    val snowSpeed: Float = 1f,
    /** How much snow falls (multiplier). */
    val snowRate: Float = 1f,
    /** It snows on the keyboard too. */
    val snowKeyboard: Boolean = false,
    /** How much the background image is darkened / lightened toward the theme (0..1). */
    val backgroundDim: Float = 0.35f,
    /** Key opacity over a background image (0.3..1). */
    val keyOpacity: Float = 0.8f,
    /** Background image framing: zoom (1 = just fills the keyboard) and the point it's centered on (0..1). */
    val backgroundZoom: Float = 1f,
    val backgroundX: Float = 0.5f,
    val backgroundY: Float = 0.5f,
    /** Frosted glass: keys show a blurred copy of the image behind them (0 = off, 1 = most blur). */
    val keyBlur: Float = 0f,
    /** Space between keys side by side, in dp (smaller = wider keys). */
    val keyGap: Float = DefaultKeyGap,
    /** How much of each row the key fills top to bottom (the rest is the gap between rows). */
    val keyHeightFraction: Float = DefaultKeyHeightFraction,
    /** Draw each key's learned hitbox on the keyboard all the time. */
    val alwaysShowHitboxes: Boolean = false,
    val onboarded: Boolean = false,
)

val DefaultToolbar = listOf("floating", "translate", "voice", "undo", "theme")
const val MaxToolbarItems = 6
const val MinHeightScale = 0.7f
const val MaxHeightScale = 1.4f
const val MinOneHandedWidth = 0.65f
const val MaxOneHandedWidth = 0.9f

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
    private val FLEX_ROUND = floatPreferencesKey("flex_round")
    private val FLEX_WIDTH = floatPreferencesKey("flex_width")
    private val FLEX_WEIGHT = floatPreferencesKey("flex_weight")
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
    private val AUTOCORRECT = booleanPreferencesKey("autocorrect")
    private val AUTOCOMPLETE = booleanPreferencesKey("autocomplete")
    private val EMOJI_SUGGEST = booleanPreferencesKey("emoji_suggestions")
    private val VOICE_GRAMMAR = booleanPreferencesKey("voice_grammar")
    private val SUGGESTIONS = booleanPreferencesKey("suggestions")
    private val AUTO_CAPS = booleanPreferencesKey("auto_capitalize")
    private val DOUBLE_SPACE = booleanPreferencesKey("double_space_period")
    private val AUTOPUNCT = booleanPreferencesKey("autopunctuation")
    private val KEY_SHAPE = stringPreferencesKey("key_shape")
    private val CLIP_CHIP = booleanPreferencesKey("clipboard_chip")
    private val HOME_QUICK = stringPreferencesKey("home_quick")

    private val SHOT_CHIP = booleanPreferencesKey("screenshot_chip")
    private val SPACE_LABEL = stringPreferencesKey("space_label")
    private val NEW_ICONS = booleanPreferencesKey("new_icons")
    private val KEY_HINTS = booleanPreferencesKey("key_hints")
    private val NUMBER_ROW = booleanPreferencesKey("number_row")
    private val LONG_PRESS = intPreferencesKey("long_press_ms")
    private val KEY_SOUND = floatPreferencesKey("key_sound")
    private val ULTRA = booleanPreferencesKey("ultra_expressive")
    private val ULTRA_MAX = booleanPreferencesKey("ultra_max")
    private val CLIP_ON = booleanPreferencesKey("clipboard_enabled")
    private val CLIP_COUNT = intPreferencesKey("clip_recent_count")
    private val CLIP_MINUTES = intPreferencesKey("clip_recent_minutes")
    private val QUICK_PASTE = booleanPreferencesKey("quick_paste")
    private val QUICK_PASTE_TAP = booleanPreferencesKey("quick_paste_tap")
    private val BG_IMAGE = longPreferencesKey("background_image")
    private val BG_PRESET = stringPreferencesKey("background_preset")
    private val BG_DIM = floatPreferencesKey("background_dim")
    private val EXPRESSIVE = stringPreferencesKey("expressive_config")
    private val SNOWFALL = booleanPreferencesKey("snowfall")
    private val SMART_EXPRESSIVE = booleanPreferencesKey("smart_expressive")
    private val LIQUID_GLASS = booleanPreferencesKey("liquid_glass")
    private val GLASS_APP = booleanPreferencesKey("glass_app")
    private val GLASS_KEYBOARD = booleanPreferencesKey("glass_keyboard")
    private val GLASS_CLARITY = floatPreferencesKey("glass_clarity")
    private val GLASS_BLUR = floatPreferencesKey("glass_blur")
    private val GLASS_BEND = floatPreferencesKey("glass_bend")
    private val GLASS_RAINBOW = booleanPreferencesKey("glass_rainbow")
    private val FAITHFUL_GLASS = booleanPreferencesKey("faithful_glass")
    private val GLASS_HOME = booleanPreferencesKey("glass_home")
    private val GLASS_PAGES = booleanPreferencesKey("glass_pages")
    private val GLASS_TAB_BAR = booleanPreferencesKey("glass_tab_bar")
    private val GLASS_POPUPS = booleanPreferencesKey("glass_popups")
    private val GLASS_SHAPES = booleanPreferencesKey("glass_shapes")
    private val FAITHFUL_EXPRESSIVE = booleanPreferencesKey("faithful_expressive")
    private val SONG_COLORS = booleanPreferencesKey("song_colors")
    private val GLIDE = booleanPreferencesKey("glide_typing")
    private val GLIDE_TRAIL = booleanPreferencesKey("glide_trail")
    private val LAYOUT = stringPreferencesKey("letter_layout")
    private val FEEDBACK_TOOL = booleanPreferencesKey("feedback_tool")
    private val ONE_HANDED = booleanPreferencesKey("one_handed_mode")
    private val ONE_HANDED_ON = booleanPreferencesKey("one_handed_on")
    private val ONE_HANDED_LEFT = booleanPreferencesKey("one_handed_left")
    private val ONE_HANDED_WIDTH = floatPreferencesKey("one_handed_width")
    private val HEAT_ON = booleanPreferencesKey("heat_on")
    private val HEAT_TEMP = floatPreferencesKey("heat_temp")
    private val HEAT_MELTS = booleanPreferencesKey("heat_melts")
    private val HEAT_GRILL = booleanPreferencesKey("heat_grill")
    private val FIREWORKS = booleanPreferencesKey("fireworks")
    private val FIREWORKS_KEYBOARD = booleanPreferencesKey("fireworks_keyboard")
    private val FIREWORKS_RATE = floatPreferencesKey("fireworks_rate")
    private val VOICE_ON_DEVICE = booleanPreferencesKey("voice_on_device")
    private val VOICE_CENSOR = booleanPreferencesKey("voice_censor")
    private val VOICE_SOUNDS = booleanPreferencesKey("voice_sounds")
    private val SYMBOL_ROW = booleanPreferencesKey("extra_symbol_row")
    private val HIDE_TOOLBAR = stringPreferencesKey("hide_toolbar")
    private val SNOW_PILE = booleanPreferencesKey("snow_pile")
    private val SNOW_KEEP = booleanPreferencesKey("snow_keep")
    private val SNOW_STICK = booleanPreferencesKey("snow_stick")
    private val SNOW_SPEED = floatPreferencesKey("snow_speed")
    private val SNOW_RATE = floatPreferencesKey("snow_rate")
    private val SNOW_KEYBOARD = booleanPreferencesKey("snow_keyboard")
    private val KEY_OPACITY = floatPreferencesKey("key_opacity")
    private val BG_ZOOM = floatPreferencesKey("background_zoom")
    private val BG_X = floatPreferencesKey("background_x")
    private val BG_Y = floatPreferencesKey("background_y")
    private val KEY_BLUR = floatPreferencesKey("key_blur")
    private val KEY_GAP = floatPreferencesKey("key_gap")
    private val KEY_HEIGHT_FRACTION = floatPreferencesKey("key_height_fraction")
    private val SHOW_HITBOXES = booleanPreferencesKey("always_show_hitboxes")

    private fun read(p: Preferences): KeyboardSettings {
        val d = KeyboardSettings()
        return KeyboardSettings(
            themeMode = p[THEME]?.let { runCatching { ThemeMode.valueOf(it) }.getOrNull() } ?: d.themeMode,
            dynamicColor = p[DYNAMIC] ?: d.dynamicColor,
            seedColor = p[SEED] ?: d.seedColor,
            colorStyle = p[STYLE]?.let { runCatching { ColorStyle.valueOf(it) }.getOrNull() } ?: d.colorStyle,
            flexRound = (p[FLEX_ROUND] ?: d.flexRound).coerceIn(0f, 100f),
            flexWidth = (p[FLEX_WIDTH] ?: d.flexWidth).coerceIn(75f, 130f),
            flexWeight = (p[FLEX_WEIGHT] ?: d.flexWeight).coerceIn(-200f, 300f),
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
            autocorrect = p[AUTOCORRECT] ?: d.autocorrect,
            autocomplete = p[AUTOCOMPLETE] ?: d.autocomplete,
            emojiSuggestions = p[EMOJI_SUGGEST] ?: d.emojiSuggestions,
            voiceGrammar = p[VOICE_GRAMMAR] ?: d.voiceGrammar,
            suggestions = p[SUGGESTIONS] ?: d.suggestions,
            autoCapitalize = p[AUTO_CAPS] ?: d.autoCapitalize,
            doubleSpacePeriod = p[DOUBLE_SPACE] ?: d.doubleSpacePeriod,
            autopunctuation = p[AUTOPUNCT] ?: d.autopunctuation,
            clipboardChip = p[CLIP_CHIP] ?: d.clipboardChip,
            homeQuick = p[HOME_QUICK]?.split(',')?.filter(String::isNotBlank) ?: d.homeQuick,

            screenshotChip = p[SHOT_CHIP] ?: d.screenshotChip,
            keyShape = p[KEY_SHAPE]?.let { runCatching { KeyShape.valueOf(it) }.getOrNull() } ?: d.keyShape,
            keyHints = p[KEY_HINTS] ?: d.keyHints,
            spaceLabel = p[SPACE_LABEL] ?: d.spaceLabel,
            newIcons = p[NEW_ICONS] ?: d.newIcons,
            numberRow = p[NUMBER_ROW] ?: d.numberRow,
            symbolRow = p[SYMBOL_ROW] ?: d.symbolRow,
            longPressMs = p[LONG_PRESS] ?: d.longPressMs,
            keySound = p[KEY_SOUND] ?: d.keySound,
            ultraExpressive = p[ULTRA] ?: d.ultraExpressive,
            ultraMax = p[ULTRA_MAX] ?: d.ultraMax,
            clipboardEnabled = p[CLIP_ON] ?: d.clipboardEnabled,
            clipRecentCount = (p[CLIP_COUNT] ?: d.clipRecentCount).coerceIn(1, 10),
            clipRecentMinutes = (p[CLIP_MINUTES] ?: d.clipRecentMinutes).coerceIn(1, 120),
            quickPaste = p[QUICK_PASTE] ?: d.quickPaste,
            quickPasteOnTap = p[QUICK_PASTE_TAP] ?: d.quickPasteOnTap,
            backgroundImage = p[BG_IMAGE] ?: d.backgroundImage,
            backgroundPreset = p[BG_PRESET] ?: d.backgroundPreset,
            expressive = p[EXPRESSIVE] ?: d.expressive,
            snowfall = p[SNOWFALL] ?: d.snowfall,
            smartExpressive = p[SMART_EXPRESSIVE] ?: d.smartExpressive,
            liquidGlass = p[LIQUID_GLASS] ?: d.liquidGlass,
            glassApp = p[GLASS_APP] ?: d.glassApp,
            glassKeyboard = p[GLASS_KEYBOARD] ?: d.glassKeyboard,
            glassClarity = p[GLASS_CLARITY] ?: d.glassClarity,
            glassBlur = p[GLASS_BLUR] ?: d.glassBlur,
            glassBend = p[GLASS_BEND] ?: d.glassBend,
            glassRainbow = p[GLASS_RAINBOW] ?: d.glassRainbow,
            faithfulGlass = p[FAITHFUL_GLASS] ?: d.faithfulGlass,
            glassHome = p[GLASS_HOME] ?: d.glassHome,
            glassPages = p[GLASS_PAGES] ?: d.glassPages,
            glassTabBar = p[GLASS_TAB_BAR] ?: d.glassTabBar,
            glassPopups = p[GLASS_POPUPS] ?: d.glassPopups,
            glassShapes = p[GLASS_SHAPES] ?: d.glassShapes,
            faithfulExpressive = p[FAITHFUL_EXPRESSIVE] ?: d.faithfulExpressive,
            songColors = p[SONG_COLORS] ?: d.songColors,
            glideTyping = p[GLIDE] ?: d.glideTyping,
            glideTrail = p[GLIDE_TRAIL] ?: d.glideTrail,
            letterLayout = p[LAYOUT] ?: d.letterLayout,
            oneHandedMode = p[ONE_HANDED] ?: d.oneHandedMode,
            feedbackTool = p[FEEDBACK_TOOL] ?: d.feedbackTool,
            oneHandedOn = p[ONE_HANDED_ON] ?: d.oneHandedOn,
            oneHandedLeft = p[ONE_HANDED_LEFT] ?: d.oneHandedLeft,
            oneHandedWidth = (p[ONE_HANDED_WIDTH] ?: d.oneHandedWidth).coerceIn(MinOneHandedWidth, MaxOneHandedWidth),
            heatOn = p[HEAT_ON] ?: d.heatOn,
            heatTemp = (p[HEAT_TEMP] ?: d.heatTemp).coerceIn(com.rigatoni534.pastaboard.ime.MinHeatTemp, com.rigatoni534.pastaboard.ime.MaxHeatTemp),
            heatMelts = p[HEAT_MELTS] ?: d.heatMelts,
            heatGrill = p[HEAT_GRILL] ?: d.heatGrill,
            fireworks = p[FIREWORKS] ?: d.fireworks,
            fireworksKeyboard = p[FIREWORKS_KEYBOARD] ?: d.fireworksKeyboard,
            fireworksRate = p[FIREWORKS_RATE] ?: d.fireworksRate,
            voiceOnDevice = p[VOICE_ON_DEVICE] ?: d.voiceOnDevice,
            voiceCensor = p[VOICE_CENSOR] ?: d.voiceCensor,
            voiceSounds = p[VOICE_SOUNDS] ?: d.voiceSounds,
            hideToolbar = p[HIDE_TOOLBAR] ?: d.hideToolbar,
            snowPile = p[SNOW_PILE] ?: d.snowPile,
            snowKeep = p[SNOW_KEEP] ?: d.snowKeep,
            snowStick = p[SNOW_STICK] ?: d.snowStick,
            snowSpeed = p[SNOW_SPEED] ?: d.snowSpeed,
            snowRate = p[SNOW_RATE] ?: d.snowRate,
            snowKeyboard = p[SNOW_KEYBOARD] ?: d.snowKeyboard,
            backgroundDim = p[BG_DIM] ?: d.backgroundDim,
            keyOpacity = p[KEY_OPACITY] ?: d.keyOpacity,
            backgroundZoom = p[BG_ZOOM] ?: d.backgroundZoom,
            backgroundX = p[BG_X] ?: d.backgroundX,
            backgroundY = p[BG_Y] ?: d.backgroundY,
            keyBlur = p[KEY_BLUR] ?: d.keyBlur,
            keyGap = (p[KEY_GAP] ?: d.keyGap).coerceIn(MinKeyGap, MaxKeyGap),
            alwaysShowHitboxes = p[SHOW_HITBOXES] ?: d.alwaysShowHitboxes,
            keyHeightFraction = (p[KEY_HEIGHT_FRACTION] ?: d.keyHeightFraction).coerceIn(MinKeyHeightFraction, MaxKeyHeightFraction),
            onboarded = p[ONBOARDED] ?: d.onboarded,
        )
    }

    fun flow(context: Context): Flow<KeyboardSettings> =
        context.applicationContext.dataStore.data.map(::read).distinctUntilChanged()

    suspend fun current(context: Context): KeyboardSettings = flow(context).first()

    /** Every stored setting whose name passes [keep], as it's stored (for .board files). */
    suspend fun exportRaw(context: Context, keep: (String) -> Boolean): Map<String, Any> =
        context.applicationContext.dataStore.data.first().asMap()
            .filterKeys { keep(it.name) }
            .mapKeys { it.key.name }

    /** Replaces the stored settings whose names pass [keep] with [values]. */
    @Suppress("UNCHECKED_CAST")
    suspend fun importRaw(context: Context, keep: (String) -> Boolean, values: Map<String, Any>) {
        context.applicationContext.dataStore.edit { p ->
            p.asMap().keys.filter { keep(it.name) }.forEach { p.remove(it as Preferences.Key<Any>) }
            for ((k, v) in values) {
                if (!keep(k)) continue
                when (v) {
                    is Boolean -> p[booleanPreferencesKey(k)] = v
                    is Int -> p[intPreferencesKey(k)] = v
                    is Long -> p[longPreferencesKey(k)] = v
                    is Float -> p[floatPreferencesKey(k)] = v
                    is Double -> p[androidx.datastore.preferences.core.doublePreferencesKey(k)] = v
                    is String -> p[stringPreferencesKey(k)] = v
                    is Set<*> -> p[androidx.datastore.preferences.core.stringSetPreferencesKey(k)] = v.map { it.toString() }.toSet()
                }
            }
        }
    }

    suspend fun update(context: Context, transform: (KeyboardSettings) -> KeyboardSettings) {
        var widgetChanged = false
        context.applicationContext.dataStore.edit { p ->
            val old = read(p)
            val new = transform(old)
            widgetChanged = old.dynamicColor != new.dynamicColor || old.seedColor != new.seedColor ||
                old.colorStyle != new.colorStyle || old.amoled != new.amoled || old.statsEnabled != new.statsEnabled
            p[THEME] = new.themeMode.name
            p[DYNAMIC] = new.dynamicColor
            p[SEED] = new.seedColor
            p[STYLE] = new.colorStyle.name
            p[FLEX_ROUND] = new.flexRound
            p[FLEX_WIDTH] = new.flexWidth
            p[FLEX_WEIGHT] = new.flexWeight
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
            p[AUTOCORRECT] = new.autocorrect
            p[AUTOCOMPLETE] = new.autocomplete
            p[EMOJI_SUGGEST] = new.emojiSuggestions
            p[VOICE_GRAMMAR] = new.voiceGrammar
            p[SUGGESTIONS] = new.suggestions
            p[AUTO_CAPS] = new.autoCapitalize
            p[DOUBLE_SPACE] = new.doubleSpacePeriod
            p[AUTOPUNCT] = new.autopunctuation
            p[KEY_SHAPE] = new.keyShape.name
            p[CLIP_CHIP] = new.clipboardChip
            p[HOME_QUICK] = new.homeQuick.joinToString(",")

            p[SHOT_CHIP] = new.screenshotChip
            p[KEY_HINTS] = new.keyHints
            p[SPACE_LABEL] = new.spaceLabel
            p[NEW_ICONS] = new.newIcons
            p[NUMBER_ROW] = new.numberRow
            p[SYMBOL_ROW] = new.symbolRow
            p[LONG_PRESS] = new.longPressMs
            p[KEY_SOUND] = new.keySound
            p[ULTRA] = new.ultraExpressive
            p[ULTRA_MAX] = new.ultraMax
            p[CLIP_ON] = new.clipboardEnabled
            p[CLIP_COUNT] = new.clipRecentCount
            p[CLIP_MINUTES] = new.clipRecentMinutes
            p[QUICK_PASTE] = new.quickPaste
            p[QUICK_PASTE_TAP] = new.quickPasteOnTap
            p[BG_IMAGE] = new.backgroundImage
            p[BG_PRESET] = new.backgroundPreset
            p[EXPRESSIVE] = new.expressive
            p[SNOWFALL] = new.snowfall
            p[SMART_EXPRESSIVE] = new.smartExpressive
            p[LIQUID_GLASS] = new.liquidGlass
            p[GLASS_APP] = new.glassApp
            p[GLASS_KEYBOARD] = new.glassKeyboard
            p[GLASS_CLARITY] = new.glassClarity
            p[GLASS_BLUR] = new.glassBlur
            p[GLASS_BEND] = new.glassBend
            p[GLASS_RAINBOW] = new.glassRainbow
            p[FAITHFUL_GLASS] = new.faithfulGlass
            p[GLASS_HOME] = new.glassHome
            p[GLASS_PAGES] = new.glassPages
            p[GLASS_TAB_BAR] = new.glassTabBar
            p[GLASS_POPUPS] = new.glassPopups
            p[GLASS_SHAPES] = new.glassShapes
            p[FAITHFUL_EXPRESSIVE] = new.faithfulExpressive
            p[SONG_COLORS] = new.songColors
            p[GLIDE] = new.glideTyping
            p[GLIDE_TRAIL] = new.glideTrail
            p[LAYOUT] = new.letterLayout
            p[ONE_HANDED] = new.oneHandedMode
            p[FEEDBACK_TOOL] = new.feedbackTool
            p[ONE_HANDED_ON] = new.oneHandedOn
            p[ONE_HANDED_LEFT] = new.oneHandedLeft
            p[ONE_HANDED_WIDTH] = new.oneHandedWidth
            p[HEAT_ON] = new.heatOn
            p[HEAT_TEMP] = new.heatTemp
            p[HEAT_MELTS] = new.heatMelts
            p[HEAT_GRILL] = new.heatGrill
            p[FIREWORKS] = new.fireworks
            p[FIREWORKS_KEYBOARD] = new.fireworksKeyboard
            p[FIREWORKS_RATE] = new.fireworksRate
            p[VOICE_ON_DEVICE] = new.voiceOnDevice
            p[VOICE_CENSOR] = new.voiceCensor
            p[VOICE_SOUNDS] = new.voiceSounds
            p[HIDE_TOOLBAR] = new.hideToolbar
            p[SNOW_PILE] = new.snowPile
            p[SNOW_KEEP] = new.snowKeep
            p[SNOW_STICK] = new.snowStick
            p[SNOW_SPEED] = new.snowSpeed
            p[SNOW_RATE] = new.snowRate
            p[SNOW_KEYBOARD] = new.snowKeyboard
            p[BG_DIM] = new.backgroundDim
            p[KEY_OPACITY] = new.keyOpacity
            p[BG_ZOOM] = new.backgroundZoom
            p[BG_X] = new.backgroundX
            p[BG_Y] = new.backgroundY
            p[KEY_BLUR] = new.keyBlur
            p[KEY_GAP] = new.keyGap
            p[KEY_HEIGHT_FRACTION] = new.keyHeightFraction
            p[SHOW_HITBOXES] = new.alwaysShowHitboxes
            p[ONBOARDED] = new.onboarded
        }
        if (widgetChanged) com.rigatoni534.pastaboard.hearth.HearthProvider.notifyChanged(context)
    }
}

/** Key size limits (Settings → Keys & typing → Key size). */
const val DefaultKeyGap = 6f
const val MinKeyGap = 1f
const val MaxKeyGap = 14f
const val DefaultKeyHeightFraction = 51f / 62f
const val MinKeyHeightFraction = 0.62f
const val MaxKeyHeightFraction = 0.96f
