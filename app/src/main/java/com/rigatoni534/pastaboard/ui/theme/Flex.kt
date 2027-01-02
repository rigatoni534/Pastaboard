@file:OptIn(ExperimentalMaterial3ExpressiveApi::class, ExperimentalTextApi::class)

package com.rigatoni534.pastaboard.ui.theme

import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Typography
import androidx.compose.ui.text.ExperimentalTextApi
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontVariation
import androidx.compose.ui.text.font.FontWeight
import com.rigatoni534.pastaboard.R
import kotlin.math.roundToInt

/*
 * Google Sans Flex, the font Pastaboard comes with (the same one PastaPlayer uses). It's one file
 * that can be any weight, width, roundness and slant, drawn for any size, so every kind of text
 * gets a cut of its own.
 */

/** What the font's called in Settings. It's used when nothing else is picked. */
const val FlexName = "Google Sans Flex"

/** The setting for the phone's own font (nothing picked means [FlexName]). */
const val SystemFontName = "System font"

/** True while text is drawn in [FlexName], which can change weight smoothly. */
val LocalFlexActive = androidx.compose.runtime.staticCompositionLocalOf { false }

val FlexWidths = 75f..130f
val FlexWeights = -200f..300f

/** How you like the font: on top of what each kind of text already does. */
data class FlexLook(
    /** How rounded the ends of letters are, 0 to 100. */
    val round: Float = 100f,
    /** Percent of the usual width. */
    val width: Float = 100f,
    /** Added to every weight. */
    val weight: Float = 0f,
)

/** A cut of the font: drawn for text of [size] sp, [width] percent wide before [look]. */
private fun flex(size: Float, width: Float, look: FlexLook): FontFamily = FontFamily(
    (4..9).flatMap { w ->
        listOf(FontStyle.Normal, FontStyle.Italic).map { style ->
            Font(
                R.font.google_sans_flex, FontWeight(w * 100), style,
                variationSettings = FontVariation.Settings(
                    FontVariation.weight((w * 100 + look.weight.roundToInt()).coerceIn(100, 1000)),
                    FontVariation.width((width * look.width / 100f).coerceIn(25f, 151f)),
                    FontVariation.Setting("opsz", size),
                    FontVariation.Setting("ROND", look.round.coerceIn(0f, 100f)),
                    FontVariation.Setting("slnt", if (style == FontStyle.Italic) -10f else 0f),
                ),
            )
        }
    },
)

/** One family for everything, where there's no type scale to cut for (module styles, the font list). */
val FlexFamily: FontFamily by lazy { flex(18f, 100f, FlexLook()) }

/** Material's type scale in [FlexName]. Big text is wider; what's emphasized is bolder than usual. */
internal fun flexTypography(look: FlexLook): Typography {
    val display = flex(48f, 112f, look)
    val headline = flex(28f, 104f, look)
    val title = flex(18f, 100f, look)
    val body = flex(14f, 100f, look)
    val label = flex(12f, 102f, look)
    fun TextStyle.cut(family: FontFamily, weight: Int? = null) = copy(fontFamily = family, fontWeight = weight?.let(::FontWeight) ?: fontWeight)
    val t = Typography()
    return Typography(
        displayLarge = t.displayLarge.cut(display), displayMedium = t.displayMedium.cut(display), displaySmall = t.displaySmall.cut(display),
        headlineLarge = t.headlineLarge.cut(headline), headlineMedium = t.headlineMedium.cut(headline), headlineSmall = t.headlineSmall.cut(headline),
        titleLarge = t.titleLarge.cut(title), titleMedium = t.titleMedium.cut(title), titleSmall = t.titleSmall.cut(title),
        bodyLarge = t.bodyLarge.cut(body), bodyMedium = t.bodyMedium.cut(body), bodySmall = t.bodySmall.cut(body),
        labelLarge = t.labelLarge.cut(label), labelMedium = t.labelMedium.cut(label), labelSmall = t.labelSmall.cut(label),
        displayLargeEmphasized = t.displayLargeEmphasized.cut(display, 700), displayMediumEmphasized = t.displayMediumEmphasized.cut(display, 700),
        displaySmallEmphasized = t.displaySmallEmphasized.cut(display, 700), headlineLargeEmphasized = t.headlineLargeEmphasized.cut(headline, 700),
        headlineMediumEmphasized = t.headlineMediumEmphasized.cut(headline, 700), headlineSmallEmphasized = t.headlineSmallEmphasized.cut(headline, 700),
        titleLargeEmphasized = t.titleLargeEmphasized.cut(title, 700), titleMediumEmphasized = t.titleMediumEmphasized.cut(title, 700),
        titleSmallEmphasized = t.titleSmallEmphasized.cut(title, 700), bodyLargeEmphasized = t.bodyLargeEmphasized.cut(body),
        bodyMediumEmphasized = t.bodyMediumEmphasized.cut(body), bodySmallEmphasized = t.bodySmallEmphasized.cut(body),
        labelLargeEmphasized = t.labelLargeEmphasized.cut(label), labelMediumEmphasized = t.labelMediumEmphasized.cut(label),
        labelSmallEmphasized = t.labelSmallEmphasized.cut(label),
    )
}
