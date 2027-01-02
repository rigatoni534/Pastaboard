package com.rigatoni534.pastaboard.ime

import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.luminance
import com.materialkolor.dynamicColorScheme
import com.materialkolor.dynamiccolor.ColorSpec
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.rigatoni534.pastaboard.ui.theme.googleFontFamily

/**
 * Style properties set by modules (Styler, Styler Advanced, ...): see StyleKeys in module-api.
 * Every part of the keyboard asks the sheet first and falls back to the theme.
 */
@Immutable
class StyleSheet(private val props: Map<String, String>) {
    val isEmpty get() = props.isEmpty()

    fun string(key: String): String? = props[key]
    fun color(key: String): Color? = props[key]?.let(::parseColor)
    fun float(key: String): Float? = props[key]?.toFloatOrNull()
    fun dp(key: String): Dp? = float(key)?.dp
    fun bool(key: String): Boolean? = props[key]?.toBooleanStrictOrNull()

    /** A key property, most specific first: this key, then its group, then all keys. */
    fun key(id: String?, style: KeyStyle, property: String): String? {
        id?.let { props["key[$it].$property"] }?.let { return it }
        groupOf(style)?.let { props["key.$it.$property"] }?.let { return it }
        return props["key.$property"]
    }

    fun keyColor(id: String?, style: KeyStyle, property: String): Color? = key(id, style, property)?.let(::parseColor)
    fun keyDp(id: String?, style: KeyStyle, property: String): Dp? = key(id, style, property)?.toFloatOrNull()?.dp

    /** Font, size and weight for a key's label (null = keep the default). */
    fun label(id: String?, style: KeyStyle): KeyLabelStyle = KeyLabelStyle(
        family = key(id, style, "font")?.let(::fontFamily),
        size = key(id, style, "fontSize")?.toFloatOrNull()?.sp,
        weight = key(id, style, "fontWeight")?.toIntOrNull()?.coerceIn(1, 1000)?.let { FontWeight(it) },
        text = id?.let { props["key[$it].label"] },
    )

    private fun groupOf(style: KeyStyle) = when (style) {
        KeyStyle.Secondary -> "secondary"
        KeyStyle.Accent -> "accent"
        KeyStyle.Ghost -> "ghost"
        KeyStyle.Normal -> null
    }

    companion object {
        val Empty = StyleSheet(emptyMap())
        private val fonts = HashMap<String, FontFamily>()

        fun fontFamily(name: String): FontFamily =
            if (name.equals("system", ignoreCase = true) || name.isBlank()) FontFamily.Default
            else if (name.equals(com.rigatoni534.pastaboard.ui.theme.FlexName, ignoreCase = true)) com.rigatoni534.pastaboard.ui.theme.FlexFamily
            else synchronized(fonts) { fonts.getOrPut(name) { googleFontFamily(name) } }

        /** "#RRGGBB" or "#AARRGGBB". */
        fun parseColor(value: String): Color? {
            val hex = value.trim().removePrefix("#")
            val v = hex.toLongOrNull(16) ?: return null
            return when (hex.length) {
                6 -> Color(0xFF000000 or v)
                8 -> Color(v)
                else -> null
            }
        }
    }
}

/** A key label's look from the style sheet; nulls mean "use the default". */
@Immutable
data class KeyLabelStyle(
    val family: FontFamily? = null,
    val size: TextUnit? = null,
    val weight: FontWeight? = null,
    /** Replaces the label text (e.g. key[space].label). */
    val text: String? = null,
)

val LocalStyleSheet = staticCompositionLocalOf { StyleSheet.Empty }
internal val LocalKeyLabel = staticCompositionLocalOf { KeyLabelStyle() }

/** "c:q" -> "q"; special keys keep their id ("space", "enter", ...). */
internal fun styleId(registryId: String?): String? = registryId?.removePrefix("c:")

/**
 * Applies module theme styles to everything inside the keyboard: `theme.seed` regenerates the
 * whole color scheme from one color (keeping light/dark), and `theme.<role>` overrides single
 * roles. Parts nobody styled individually (suggestions, emoji, panels, popups) follow this.
 */
@Composable
fun StyledTheme(sheet: StyleSheet, content: @Composable () -> Unit) {
    val base = MaterialTheme.colorScheme
    val seed = sheet.color("theme.seed")
    val roles = ThemeRoles.mapNotNull { role -> sheet.color("theme.$role")?.let { role to it } }
    if (seed == null && roles.isEmpty()) {
        content()
        return
    }
    val scheme = remember(base, seed, roles) {
        val seeded = seed?.let {
            dynamicColorScheme(seedColor = it, isDark = base.surface.luminance() < 0.5f, specVersion = ColorSpec.SpecVersion.SPEC_2025)
        } ?: base
        roles.fold(seeded) { s, (role, c) -> s.withRole(role, c) }
    }
    MaterialTheme(colorScheme = scheme, motionScheme = MaterialTheme.motionScheme, shapes = MaterialTheme.shapes, typography = MaterialTheme.typography, content = content)
}

private val ThemeRoles = listOf(
    "primary", "onPrimary", "primaryContainer", "onPrimaryContainer",
    "secondary", "onSecondary", "secondaryContainer", "onSecondaryContainer",
    "tertiary", "onTertiary", "tertiaryContainer", "onTertiaryContainer",
    "surface", "onSurface", "onSurfaceVariant", "surfaceContainerLow", "surfaceContainer",
    "surfaceContainerHigh", "surfaceContainerHighest", "outline", "outlineVariant", "error",
)

private fun ColorScheme.withRole(role: String, c: Color): ColorScheme = when (role) {
    "primary" -> copy(primary = c)
    "onPrimary" -> copy(onPrimary = c)
    "primaryContainer" -> copy(primaryContainer = c)
    "onPrimaryContainer" -> copy(onPrimaryContainer = c)
    "secondary" -> copy(secondary = c)
    "onSecondary" -> copy(onSecondary = c)
    "secondaryContainer" -> copy(secondaryContainer = c)
    "onSecondaryContainer" -> copy(onSecondaryContainer = c)
    "tertiary" -> copy(tertiary = c)
    "onTertiary" -> copy(onTertiary = c)
    "tertiaryContainer" -> copy(tertiaryContainer = c)
    "onTertiaryContainer" -> copy(onTertiaryContainer = c)
    "surface" -> copy(surface = c)
    "onSurface" -> copy(onSurface = c)
    "onSurfaceVariant" -> copy(onSurfaceVariant = c)
    "surfaceContainerLow" -> copy(surfaceContainerLow = c)
    "surfaceContainer" -> copy(surfaceContainer = c)
    "surfaceContainerHigh" -> copy(surfaceContainerHigh = c)
    "surfaceContainerHighest" -> copy(surfaceContainerHighest = c)
    "outline" -> copy(outline = c)
    "outlineVariant" -> copy(outlineVariant = c)
    "error" -> copy(error = c)
    else -> this
}
