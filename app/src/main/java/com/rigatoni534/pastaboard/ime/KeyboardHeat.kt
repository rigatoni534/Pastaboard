package com.rigatoni534.pastaboard.ime

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.luminance
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import kotlin.math.roundToInt

/** Temperatures are in °C. A cold keyboard is at room temperature and looks like it always does. */
const val RoomTemp = 20f
const val MinHeatTemp = 200f
const val MaxHeatTemp = 1500f
const val DefaultHeatTemp = 800f

private const val WarmUpMs = 3500

/** What hot metal looks like at each temperature; the alpha is how much of the key's own color it hides. */
private val HeatStops = listOf(
    100f to Color(0x00500800),
    400f to Color(0x99650A00),
    600f to Color(0xE68F1000),
    800f to Color(0xFFD91E00),
    950f to Color(0xFFFF4A00),
    1100f to Color(0xFFFF8A00),
    1250f to Color(0xFFFFC22E),
    1400f to Color(0xFFFFE98A),
    1500f to Color(0xFFFFFBEA),
)

/** The glow at [temp], see-through when it's too cold to glow. */
internal fun heatColor(temp: Float): Color {
    if (temp <= HeatStops.first().first) return Color.Transparent
    val next = HeatStops.indexOfFirst { it.first >= temp }
    if (next < 0) return HeatStops.last().second
    val (t0, c0) = HeatStops[next - 1]
    val (t1, c1) = HeatStops[next]
    return lerp(c0, c1, (temp - t0) / (t1 - t0))
}

/** A label color that reads on a key this hot, or null to keep the usual one. */
internal fun heatLabelColor(temp: Float): Color? {
    val glow = heatColor(temp)
    return when {
        glow.alpha < 0.5f -> null
        glow.luminance() > 0.3f -> Color(0xFF3A0A00)
        else -> Color.White
    }
}

internal fun heatName(temp: Float): String = when {
    temp < 400f -> "Toasty"
    temp < 650f -> "Barely glowing"
    temp < 900f -> "Red hot"
    temp < 1175f -> "Orange hot"
    temp < 1350f -> "Yellow hot"
    else -> "White hot"
}

/** "800 °C / 1472 °F" */
internal fun heatLabel(temp: Float): String = "${temp.roundToInt()} °C / ${(temp * 9f / 5f + 32f).roundToInt()} °F"

private val Cold: State<Float> = mutableFloatStateOf(RoomTemp)

/** How hot the keyboard is right now. */
internal val LocalKeyboardHeat = staticCompositionLocalOf { Cold }

/** Warms up from cold each time the keyboard opens, and moves to a new temperature when it's changed. */
@Composable
internal fun rememberKeyboardHeat(on: Boolean, temp: Float): State<Float> {
    val heat = remember { Animatable(RoomTemp) }
    val state by LocalLifecycleOwner.current.lifecycle.currentStateFlow.collectAsState()
    val open = state.isAtLeast(Lifecycle.State.RESUMED)
    val target = if (on) temp else RoomTemp
    LaunchedEffect(open, target) {
        if (open) heat.animateTo(target, tween(WarmUpMs, easing = FastOutSlowInEasing)) else heat.snapTo(RoomTemp)
    }
    return heat.asState()
}

/** The glow on a key, over its background and under its label. Read while drawing, so warming up doesn't recompose. */
internal fun Modifier.keyHeat(heat: State<Float>, pressed: Boolean): Modifier = drawBehind {
    val glow = heatColor(heat.value)
    if (glow.alpha > 0f) drawRect(if (pressed) lerp(glow, Color.White.copy(alpha = glow.alpha), 0.25f) else glow)
}

/** Heat spilling out behind the keys, strongest at the bottom so the toolbar stays readable. */
internal fun Modifier.backgroundHeat(heat: State<Float>): Modifier = drawBehind {
    val glow = heatColor(heat.value)
    if (glow.alpha > 0f) {
        drawRect(Brush.verticalGradient(0f to glow.copy(alpha = 0f), 0.25f to glow.copy(alpha = glow.alpha * 0.2f), 1f to glow.copy(alpha = glow.alpha * 0.6f)))
    }
}
