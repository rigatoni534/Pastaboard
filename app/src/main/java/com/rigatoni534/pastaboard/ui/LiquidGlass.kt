package com.rigatoni534.pastaboard.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.CornerBasedShape
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.spring
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import com.kyant.backdrop.highlight.Highlight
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

/** How the glass looks: set from settings, read by every glass surface. */
data class GlassStyle(
    /** 0 = frosted and tinted, 1 = nearly clear. */
    val clarity: Float = 0.5f,
    /** Blur multiplier. */
    val blur: Float = 1f,
    /** How much the edges bend (multiplier). */
    val bend: Float = 1f,
    /** Rainbow fringes where the glass bends. */
    val rainbow: Boolean = false,
)

object GlassLook {
    var style by mutableStateOf(GlassStyle())
}

/** Room the floating glass tab bar takes at the bottom, for lists to scroll clear of it. */
val LocalBottomBarSpace = compositionLocalOf { 0.dp }

/** The app's own background color under the glass (surfaces are see-through in glass mode). */
val LocalGlassBase = compositionLocalOf { Color.Transparent }

/**
 * The app with liquid glass: its usual solid background recorded for the glass to read, the app
 * on top with see-through backgrounds, and [LocalLiquidGlass] set so cards and bars turn to glass.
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
        Box(Modifier.fillMaxSize().layerBackdrop(backdrop).background(scheme.surface))
        MaterialTheme(
            colorScheme = scheme.copy(background = Color.Transparent, surface = Color.Transparent),
            motionScheme = MaterialTheme.motionScheme,
            shapes = MaterialTheme.shapes,
            typography = MaterialTheme.typography,
        ) {
            CompositionLocalProvider(LocalLiquidGlass provides backdrop, LocalGlassBase provides scheme.surface, content = content)
        }
    }
}

/** True when surfaces should be glass instead of solid. */
val liquidGlassOn: Boolean @Composable get() = LocalLiquidGlass.current != null

/** A surface's color in liquid glass mode: clear, since [liquidGlass] paints it. */
@Composable
fun glassColor(color: Color): Color = if (liquidGlassOn) Color.Transparent else color

/**
 * Glass over [backdrop] in [shape], following the user's [GlassLook]: blurred, bent at the
 * edges and tinted with [tint]. No outline unless [highlight] is given.
 */
fun Modifier.glassOver(
    backdrop: Backdrop,
    shape: Shape,
    tint: Color,
    tintAlpha: Float = 0.38f,
    blur: Dp = 3.dp,
    refraction: Dp = 14.dp,
    highlight: Highlight? = null,
): Modifier {
    val look = GlassLook.style
    // The lens only knows rounded rectangles; other shapes (a cookie key, say) skip the bend.
    val bends = shape is CornerBasedShape && look.bend > 0.01f
    val alpha = (tintAlpha * (1.8f - 1.6f * look.clarity)).coerceIn(0f, 1f)
    return drawBackdrop(
        backdrop = backdrop,
        shape = { shape },
        effects = {
            vibrancy()
            val b = blur.toPx() * look.blur
            if (b > 0.1f) blur(b)
            if (bends) lens(refraction.toPx() * look.bend, refraction.toPx() * 2f * look.bend, chromaticAberration = look.rainbow)
        },
        highlight = if (highlight != null) ({ highlight }) else null,
        shadow = null,
        onDrawSurface = { if (alpha > 0f) drawRect(tint.copy(alpha = tint.alpha * alpha)) },
    )
}

/** Liquid glass in [shape] over the app's (or keyboard's) backdrop. Does nothing when it's off. */
@Composable
fun Modifier.liquidGlass(
    shape: Shape,
    tint: Color = MaterialTheme.colorScheme.surfaceContainer,
    tintAlpha: Float = 0.38f,
    blur: Dp = 3.dp,
    refraction: Dp = 14.dp,
): Modifier {
    val backdrop = LocalLiquidGlass.current ?: return this
    return glassOver(backdrop, shape, tint, tintAlpha, blur, refraction)
}

/** Shorthands for the common glass pieces. */
object LiquidGlassShapes {
    /** A card or grouped row. */
    @Composable
    fun Modifier.glass(shape: Shape): Modifier = liquidGlass(shape, tintAlpha = 0.55f)

    /** The keyboard's toolbar: one long capsule. */
    @Composable
    fun Modifier.toolbarGlass(): Modifier =
        liquidGlass(CircleShape, MaterialTheme.colorScheme.surfaceContainerHighest, tintAlpha = 0.4f, blur = 4.dp, refraction = 12.dp)
}

/**
 * A floating glass tab bar, like iOS 26: a capsule of glass over the page, with a smaller
 * glass pill that slides to the picked tab. [backdrop] is the page under it.
 */
@Composable
fun GlassTabBar(
    backdrop: Backdrop,
    count: Int,
    selected: Int,
    modifier: Modifier = Modifier,
    item: @Composable (index: Int, selected: Boolean) -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    Box(modifier.fillMaxWidth().navigationBarsPadding().padding(horizontal = 18.dp, vertical = 10.dp)) {
        BoxWithConstraints(
            Modifier
                .fillMaxWidth()
                .height(64.dp)
                .glassOver(backdrop, CircleShape, colors.surfaceContainer, tintAlpha = 0.5f, blur = 8.dp, refraction = 20.dp, highlight = Highlight(alpha = 0.3f)),
        ) {
            val w = maxWidth / count
            val x by animateDpAsState(w * selected, spring(dampingRatio = 0.68f, stiffness = 420f), label = "tabPill")
            Box(
                Modifier
                    .offset(x = x)
                    .width(w)
                    .fillMaxHeight()
                    .padding(5.dp)
                    .glassOver(backdrop, CircleShape, colors.onSurface, tintAlpha = 0.14f, blur = 2.dp, refraction = 12.dp),
            )
            Row(Modifier.fillMaxSize()) {
                repeat(count) { i ->
                    Box(Modifier.weight(1f).fillMaxHeight(), contentAlignment = Alignment.Center) { item(i, i == selected) }
                }
            }
        }
    }
}
