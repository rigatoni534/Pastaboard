package com.rigatoni534.pastaboard.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.kyant.backdrop.Backdrop
import com.kyant.backdrop.backdrops.layerBackdrop
import com.kyant.backdrop.backdrops.rememberLayerBackdrop
import com.kyant.backdrop.drawBackdrop
import com.kyant.backdrop.effects.blur
import com.kyant.backdrop.effects.lens
import com.kyant.backdrop.effects.vibrancy
import kotlin.math.max

/*
 * Liquid glass mode, built on Kyant's Backdrop library (github.com/Kyant0/AndroidLiquidGlass,
 * Apache 2.0). A colorful layer sits at the back; glass surfaces bend, blur and brighten
 * whatever part of it is behind them. Lens bending needs Android 13, blur Android 12; older
 * phones get tinted see-through glass.
 */

/** What glass surfaces refract, when liquid glass is on. */
val LocalLiquidGlass = compositionLocalOf<Backdrop?> { null }

/** Soft blobs of the theme's colors: something for the glass to bend. */
@Composable
fun LiquidGlassBackground(colors: ColorScheme, modifier: Modifier = Modifier, base: Color = colors.surface) {
    Canvas(modifier) {
        drawRect(base)
        val m = max(size.width, size.height)
        val blobs = listOf(
            Triple(Offset(0.12f, 0.10f), 0.55f, colors.primaryContainer),
            Triple(Offset(0.92f, 0.28f), 0.48f, colors.tertiaryContainer),
            Triple(Offset(0.18f, 0.60f), 0.55f, colors.secondaryContainer),
            Triple(Offset(0.88f, 0.82f), 0.50f, colors.primary.copy(alpha = 0.55f)),
            Triple(Offset(0.40f, 0.98f), 0.40f, colors.tertiary.copy(alpha = 0.45f)),
            Triple(Offset(0.60f, 0.45f), 0.25f, colors.inversePrimary.copy(alpha = 0.5f)),
        )
        for ((at, r, c) in blobs) {
            val center = Offset(at.x * size.width, at.y * size.height)
            val radius = r * m
            drawCircle(Brush.radialGradient(listOf(c, c.copy(alpha = 0f)), center, radius), radius, center)
        }
    }
}

/**
 * The app with liquid glass: the blob layer at the back, the app on top with see-through
 * backgrounds, and [LocalLiquidGlass] set so cards and bars turn to glass.
 */
@Composable
fun LiquidGlassRoot(enabled: Boolean, content: @Composable () -> Unit) {
    if (!enabled) {
        content()
        return
    }
    val backdrop = rememberLayerBackdrop()
    val scheme = MaterialTheme.colorScheme
    Box(Modifier.fillMaxSize()) {
        LiquidGlassBackground(scheme, Modifier.fillMaxSize().layerBackdrop(backdrop))
        MaterialTheme(
            colorScheme = scheme.copy(background = Color.Transparent, surface = Color.Transparent),
            motionScheme = MaterialTheme.motionScheme,
            shapes = MaterialTheme.shapes,
            typography = MaterialTheme.typography,
        ) {
            CompositionLocalProvider(LocalLiquidGlass provides backdrop, content = content)
        }
    }
}

/** True when surfaces should be glass instead of solid. */
val liquidGlassOn: Boolean @Composable get() = LocalLiquidGlass.current != null

/** A surface's color in liquid glass mode: clear, since [liquidGlass] paints it. */
@Composable
fun glassColor(color: Color): Color = if (liquidGlassOn) Color.Transparent else color

/**
 * Liquid glass in [shape]: the backdrop behind it, bent at the edges, blurred and tinted with
 * [tint]. Does nothing when liquid glass is off.
 */
@Composable
fun Modifier.liquidGlass(
    shape: Shape,
    tint: Color = MaterialTheme.colorScheme.surfaceContainer,
    tintAlpha: Float = 0.38f,
    blur: Dp = 3.dp,
    refraction: Dp = 14.dp,
    /** The bright rim around the edge. Off for keys, where it reads as an outline. */
    rim: Boolean = true,
): Modifier {
    val backdrop = LocalLiquidGlass.current ?: return this
    // The lens only knows rounded rectangles; any other shape (a cookie key, say) skips the bend
    // instead of crashing.
    val bends = shape is androidx.compose.foundation.shape.CornerBasedShape
    return drawBackdrop(
        backdrop = backdrop,
        shape = { shape },
        effects = {
            vibrancy()
            blur(blur.toPx())
            if (bends) lens(refraction.toPx(), refraction.toPx() * 2f)
        },
        highlight = if (rim) ({ com.kyant.backdrop.highlight.Highlight.Default }) else null,
        shadow = if (rim) ({ com.kyant.backdrop.shadow.Shadow() }) else null,
        onDrawSurface = { drawRect(tint.copy(alpha = tint.alpha * tintAlpha)) },
    )
}

/** Shorthands for the common glass pieces. */
object LiquidGlassShapes {
    /** A card or grouped row. */
    @Composable
    fun Modifier.glass(shape: Shape): Modifier = liquidGlass(shape)

    /** The bottom navigation bar: a sheet of glass. */
    @Composable
    fun Modifier.navBarGlass(): Modifier =
        liquidGlass(androidx.compose.foundation.shape.RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp), MaterialTheme.colorScheme.surfaceContainer, tintAlpha = 0.45f, blur = 6.dp, refraction = 18.dp)
}
