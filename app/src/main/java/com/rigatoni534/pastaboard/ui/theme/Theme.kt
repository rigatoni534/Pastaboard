package com.rigatoni534.pastaboard.ui.theme

import androidx.compose.ui.graphics.luminance
import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialExpressiveTheme
import androidx.compose.material3.MotionScheme
import androidx.compose.material3.Typography
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.googlefonts.Font
import androidx.compose.ui.text.googlefonts.GoogleFont
import com.materialkolor.PaletteStyle
import com.materialkolor.dynamicColorScheme
import com.materialkolor.dynamiccolor.ColorSpec
import com.rigatoni534.pastaboard.R
import com.rigatoni534.pastaboard.settings.ColorStyle
import com.rigatoni534.pastaboard.settings.KeyboardSettings
import com.rigatoni534.pastaboard.settings.ThemeMode

val GoogleFontsProvider = GoogleFont.Provider(
    providerAuthority = "com.google.android.gms.fonts",
    providerPackage = "com.google.android.gms",
    certificates = R.array.com_google_android_gms_fonts_certs,
)

/** Downloads the family from Google Fonts on demand (system font is used until it arrives). */
fun googleFontFamily(name: String): FontFamily {
    val font = GoogleFont(name)
    return FontFamily(
        Font(font, GoogleFontsProvider, FontWeight.Normal),
        Font(font, GoogleFontsProvider, FontWeight.Medium),
        Font(font, GoogleFontsProvider, FontWeight.SemiBold),
        Font(font, GoogleFontsProvider, FontWeight.Bold),
    )
}

/**
 * Material 3 Expressive theme driven by the user's settings: Material You wallpaper colors or a
 * picked seed color (generated with the 2025 color spec), light/dark mode, and font family.
 */
@Composable
fun PastaboardTheme(
    settings: KeyboardSettings = KeyboardSettings(),
    content: @Composable () -> Unit,
) {
    val context = LocalContext.current
    val dark = when (settings.themeMode) {
        ThemeMode.System -> isSystemInDarkTheme()
        ThemeMode.Light -> false
        ThemeMode.Dark -> true
    }
    val useDynamic = settings.dynamicColor && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S
    val amoled = settings.amoled && dark
    val colorScheme: ColorScheme = remember(useDynamic, dark, amoled, settings.seedColor, settings.colorStyle, settings.contrast, settings.ultraMax, settings.faithfulExpressive) {
        val rainbowMax = settings.ultraMax && !settings.faithfulExpressive
        val base = if (useDynamic && !rainbowMax) {
            if (dark) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
        } else {
            dynamicColorScheme(
                seedColor = Color(settings.seedColor),
                isDark = dark,
                style = if (rainbowMax) PaletteStyle.Rainbow else settings.colorStyle.toPaletteStyle(),
                contrastLevel = settings.contrast.toDouble(),
                specVersion = ColorSpec.SpecVersion.SPEC_2025,
            )
        }
        if (amoled) base.pureBlack() else base
    }
    val flex = FlexLook(settings.flexRound, settings.flexWidth, settings.flexWeight)
    val typography = remember(settings.fontName, flex, settings.faithfulExpressive) {
        when (val name = settings.fontName) {
            SystemFontName -> Typography()
            // By the book means the stock type too, unless you picked a font.
            null -> if (settings.faithfulExpressive) Typography() else flexTypography(flex)
            else -> Typography(fontFamily = googleFontFamily(name))
        }
    }

    // Faithful Expressive: Material 3 Expressive by the book, none of Pastaboard's own extras.
    val byTheBook = settings.faithfulExpressive
    val ultraMax = settings.ultraMax && !byTheBook
    val ultra = (settings.ultraExpressive || settings.ultraMax) && !byTheBook
    com.rigatoni534.pastaboard.ui.SmartMotion.enabled = settings.smartExpressive && !byTheBook
    // Faithful Liquid Glass: Apple's "regular" glass, always the same, no rainbow fringes.
    com.rigatoni534.pastaboard.ui.GlassLook.style = if (settings.faithfulGlass) {
        com.rigatoni534.pastaboard.ui.GlassStyle(clarity = 0.45f, blur = 1.2f, bend = 1f, rainbow = false, faithful = true, shapes = settings.glassShapes, popups = settings.glassPopups)
    } else {
        com.rigatoni534.pastaboard.ui.GlassStyle(settings.glassClarity, settings.glassBlur, settings.glassBend, settings.glassRainbow, shapes = settings.glassShapes, popups = settings.glassPopups)
    }
    CompositionLocalProvider(
        LocalUltraExpressive provides ultra,
        LocalUltraMax provides ultraMax,
        LocalFlexActive provides (settings.fontName == null && !settings.faithfulExpressive),
        com.rigatoni534.pastaboard.ime.tools.LocalNewIcons provides settings.newIcons,
    ) {
        MaterialExpressiveTheme(
            colorScheme = colorScheme,
            motionScheme = when {
                ultraMax -> UltraMaxMotionScheme
                ultra -> UltraMotionScheme
                else -> MotionScheme.expressive()
            },
            typography = if (ultraMax) typography.allEmphasized() else typography,
            content = content,
        )
    }
}

private fun ColorStyle.toPaletteStyle(): PaletteStyle = when (this) {
    ColorStyle.Expressive -> PaletteStyle.Expressive
    ColorStyle.TonalSpot -> PaletteStyle.TonalSpot
    ColorStyle.Vibrant -> PaletteStyle.Vibrant
    ColorStyle.Fidelity -> PaletteStyle.Fidelity
    ColorStyle.Neutral -> PaletteStyle.Neutral
    ColorStyle.Rainbow -> PaletteStyle.Rainbow
    ColorStyle.FruitSalad -> PaletteStyle.FruitSalad
    ColorStyle.Monochrome -> PaletteStyle.Monochrome
}

/** AMOLED: black background, with containers stepped up just enough to keep keys visible. */
internal fun ColorScheme.pureBlack(): ColorScheme = copy(
    background = Color.Black,
    surface = Color.Black,
    surfaceDim = Color.Black,
    surfaceContainerLowest = Color.Black,
    surfaceContainerLow = Color(0xFF0B0B0B),
    surfaceContainer = Color(0xFF0B0B0B),
    surfaceContainerHigh = Color(0xFF161616),
    surfaceContainerHighest = Color(0xFF202020),
)

/**
 * A highlighted card's color. The tertiary container in light themes; in dark themes (where that
 * container can be very bright) a dark surface tinted with the tertiary accent, so the card stands
 * out without glaring. Pair it with [onAccentCard].
 */
val ColorScheme.accentCard: Color
    get() = if (surface.luminance() < 0.5f) androidx.compose.ui.graphics.lerp(surfaceContainerHigh, tertiary, 0.14f) else tertiaryContainer

val ColorScheme.onAccentCard: Color
    get() = if (surface.luminance() < 0.5f) onSurface else onTertiaryContainer
