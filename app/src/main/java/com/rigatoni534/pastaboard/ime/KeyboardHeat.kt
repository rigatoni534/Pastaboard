package com.rigatoni534.pastaboard.ime

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.State
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.GraphicsLayerScope
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.onPlaced
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import kotlinx.coroutines.flow.first
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.math.sqrt

/** Temperatures are in °C. A cold keyboard is at room temperature and looks like it always does. */
const val RoomTemp = 20f
const val MinHeatTemp = 50f
const val MaxHeatTemp = 1500f
const val DefaultHeatTemp = 800f
/** From here up, the keyboard melts. */
const val MeltTemp = 1000f
/** Between these, burgers cook properly: hotter burns the outside before the inside is done. */
const val GrillFrom = 140f
const val GrillTo = 260f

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

/** What a temperature is good for. */
internal enum class HeatZone(val from: Float, val title: String, val about: String) {
    Warm(MinHeatTemp, "Warm", "Nice on cold fingers. Too cold to cook anything"),
    Slow(80f, "Low and slow", "Burgers get there in the end, but they stay pale"),
    Grill(GrillFrom, "Burger grill", "Just right: a brown crust outside, juicy inside"),
    Scorching(GrillTo, "Scorching", "Burgers burn outside while the middle is still raw"),
    Glowing(500f, "Barely glowing", "The keys start to glow. Burgers turn to charcoal in seconds"),
    Red(650f, "Red hot", "Glowing like a stove"),
    Orange(900f, "Orange hot", "As hot as it gets before the keys give in"),
    Melting(MeltTemp, "Melting", "The keys sag, drip and run like ice cream in the sun. Hotter melts faster"),
    ;

    companion object {
        fun of(temp: Float): HeatZone = entries.last { temp >= it.from || it == Warm }
    }
}

/** The temperature slider: more room at the low end, where a few degrees matter to a burger. */
internal fun tempAt(slider: Float): Float {
    val t = MinHeatTemp + (MaxHeatTemp - MinHeatTemp) * slider * slider
    return ((t / 5f).roundToInt() * 5f).coerceIn(MinHeatTemp, MaxHeatTemp)
}

internal fun sliderAt(temp: Float): Float = sqrt(((temp - MinHeatTemp) / (MaxHeatTemp - MinHeatTemp)).coerceIn(0f, 1f))

/** How melted the keyboard is ([melt], 0 to 1) after [dt] more seconds at [temp]. Below [MeltTemp] it sets again. */
internal fun meltAfter(melt: Float, temp: Float, dt: Float): Float {
    if (temp < MeltTemp) return (melt - dt / RefreezeSeconds).coerceAtLeast(0f)
    val heat = ((temp - MeltTemp) / (MaxHeatTemp - MeltTemp)).coerceIn(0f, 1f)
    return (melt + dt / (SlowMeltSeconds + (FastMeltSeconds - SlowMeltSeconds) * heat)).coerceAtMost(1f)
}

/** How far along one key is: they don't all go at once. [seed] is 0 to 1, different for each key. */
internal fun keyMelt(melt: Float, seed: Float): Float {
    val t = (melt * 1.6f - seed * 0.6f).coerceIn(0f, 1f)
    return t * t * (3f - 2f * t)
}

/** A steady number from 0 to 1 for a key, so it melts the same way everywhere it's drawn. */
internal fun meltSeed(id: String?, salt: Int = 0): Float {
    var h = (id ?: "key").hashCode() * 31 + salt * 7919
    h = (h xor (h ushr 15)) * -0x7a143595
    h = h xor (h ushr 13)
    return (h and 0xFFFF) / 65535f
}

/** "800 °C / 1472 °F" */
internal fun heatLabel(temp: Float): String = "${temp.roundToInt()} °C / ${(temp * 9f / 5f + 32f).roundToInt()} °F"

/** How hot the keyboard is right now, how melted, and a clock (in seconds) that runs while it drips. */
@Stable
internal class KeyboardHeat(val temp: State<Float>, val melt: State<Float>, val clock: State<Float>)

private val Cold = KeyboardHeat(mutableFloatStateOf(RoomTemp), mutableFloatStateOf(0f), mutableFloatStateOf(0f))

internal val LocalKeyboardHeat = staticCompositionLocalOf { Cold }

/** Warms up from cold each time the keyboard opens, and moves to a new temperature when it's changed. */
@Composable
internal fun rememberKeyboardHeat(on: Boolean, temp: Float, melts: Boolean): KeyboardHeat {
    val heat = remember { Animatable(RoomTemp) }
    val melt = remember { mutableFloatStateOf(0f) }
    val clock = remember { mutableFloatStateOf(0f) }
    val state by LocalLifecycleOwner.current.lifecycle.currentStateFlow.collectAsState()
    val open = state.isAtLeast(Lifecycle.State.RESUMED)
    val target = if (on) temp else RoomTemp
    LaunchedEffect(open, target) {
        if (open) heat.animateTo(target, tween(WarmUpMs, easing = FastOutSlowInEasing)) else heat.snapTo(RoomTemp)
    }
    LaunchedEffect(open, melts) {
        if (!open) {
            melt.floatValue = 0f
            return@LaunchedEffect
        }
        while (true) {
            // Solid: sleep until it's hot enough to melt.
            if (melt.floatValue == 0f) {
                if (!melts) return@LaunchedEffect
                snapshotFlow { heat.value >= MeltTemp }.first { it }
            }
            var last = withFrameNanos { it }
            do {
                withFrameNanos { t ->
                    val dt = ((t - last) / 1e9f).coerceIn(0f, 0.05f)
                    last = t
                    clock.floatValue += dt
                    melt.floatValue = meltAfter(melt.floatValue, if (melts) heat.value else RoomTemp, dt)
                }
            } while (melt.floatValue > 0f)
        }
    }
    return remember { KeyboardHeat(heat.asState(), melt, clock) }
}

/** A melting key slumps: it slides down, stretches and leans over. Call from the key's graphics layer. */
internal fun GraphicsLayerScope.slump(melt: Float, id: String?) {
    if (melt <= 0f) return
    val k = keyMelt(melt, meltSeed(id))
    translationY += size.height * SlumpDown * k
    scaleY *= 1f + SlumpStretch * k
    scaleX *= 1f - 0.05f * k
    rotationZ += (meltSeed(id, 1) - 0.5f) * 16f * k
}

/** Drips running off every key, over the keys below, into a puddle at the bottom. */
internal fun Modifier.meltDrips(registry: KeyRegistry): Modifier = composed {
    val heat = LocalKeyboardHeat.current
    val solid = MaterialTheme.colorScheme.surfaceContainerHighest
    val container = remember { arrayOfNulls<LayoutCoordinates>(1) }
    val path = remember { Path() }
    onPlaced { container[0] = it }.drawWithContent {
        drawContent()
        val melt = heat.melt.value
        if (melt <= 0f) return@drawWithContent
        val clock = heat.clock.value
        val c = container[0]?.takeIf { it.isAttached } ?: return@drawWithContent
        val glow = heatColor(heat.temp.value)
        // A little darker than the keys, so you can tell what ran over what.
        val color = lerp(lerp(solid, glow.copy(alpha = 1f), glow.alpha), Color(0xFF7A1E00), 0.2f)
        registry.entries.values.forEach { e ->
            val coords = e.coords?.takeIf { it.isAttached } ?: return@forEach
            val r = c.localBoundingBoxOf(coords, clipBounds = false)
            val id = styleId(e.id)
            val k = keyMelt(melt, meltSeed(id))
            if (k <= 0f) return@forEach
            val bottom = r.center.y + r.height * (0.5f * (1f + SlumpStretch * k) + SlumpDown * k)
            val drips = (r.width / (r.height * 0.42f)).roundToInt().coerceIn(1, 9)
            for (i in 0 until drips) {
                val a = meltSeed(id, 10 + i)
                val b = meltSeed(id, 40 + i)
                val x = r.left + r.width * (0.14f + 0.72f * (i + 0.2f + 0.6f * a) / drips)
                val w = r.height * (0.09f + 0.07f * b)
                // Each drip creeps down, hangs, and swells a little as the next bit runs into it.
                val sway = 0.5f + 0.5f * sin(clock * (0.7f + a) + b * 6.28f)
                // Short enough to stop above the letter on the key below.
                val len = r.height * k * (0.08f + 0.3f * a) * (0.85f + 0.15f * sway)
                val bulb = w * (1f + 0.35f * sway * k)
                path.rewind()
                // It thins out up the key it comes from.
                val top = bottom - r.height * 0.2f
                path.moveTo(x, top)
                path.quadraticTo(x - w * 0.7f, top + r.height * 0.08f, x - w * 0.8f, bottom + len * 0.3f)
                path.lineTo(x - bulb, bottom + len)
                path.cubicTo(x - bulb, bottom + len + bulb * 1.35f, x + bulb, bottom + len + bulb * 1.35f, x + bulb, bottom + len)
                path.lineTo(x + w * 0.8f, bottom + len * 0.3f)
                path.quadraticTo(x + w * 0.7f, top + r.height * 0.08f, x, top)
                path.close()
                drawPath(path, color)
                // A wet highlight.
                drawCircle(Color.White.copy(alpha = 0.35f * k), bulb * 0.28f, Offset(x - bulb * 0.35f, bottom + len))
            }
        }
        // The puddle, out to the keyboard's edges and see-through so you can still find the space bar.
        val side = 6.dp.toPx()
        val floor = size.height + 14.dp.toPx()
        val depth = (floor - size.height + size.height * 0.03f) * melt * melt
        path.rewind()
        path.moveTo(-side, floor)
        for (i in 0..PuddlePoints) {
            val x = -side + (size.width + 2 * side) * i / PuddlePoints
            path.lineTo(x, floor - depth * (0.85f + 0.1f * sin(i * 0.9f + clock * 1.3f) + 0.05f * sin(i * 2.1f - clock)))
        }
        path.lineTo(size.width + side, floor)
        path.close()
        drawPath(path, color.copy(alpha = 0.75f))
    }
}

private const val PuddlePoints = 24
private const val SlumpDown = 0.22f
private const val SlumpStretch = 0.18f
private const val SlowMeltSeconds = 18f
private const val FastMeltSeconds = 5f
private const val RefreezeSeconds = 3f

/** The glow on a key, over its background and under its label. Read while drawing, so warming up doesn't recompose. */
internal fun Modifier.keyHeat(heat: KeyboardHeat, pressed: Boolean): Modifier = drawBehind {
    val glow = heatColor(heat.temp.value)
    if (glow.alpha > 0f) drawRect(if (pressed) lerp(glow, Color.White.copy(alpha = glow.alpha), 0.25f) else glow)
}

/** Heat spilling out behind the keys, strongest at the bottom so the toolbar stays readable. */
internal fun Modifier.backgroundHeat(heat: KeyboardHeat): Modifier = drawBehind {
    val glow = heatColor(heat.temp.value)
    if (glow.alpha > 0f) {
        drawRect(Brush.verticalGradient(0f to glow.copy(alpha = 0f), 0.25f to glow.copy(alpha = glow.alpha * 0.2f), 1f to glow.copy(alpha = glow.alpha * 0.6f)))
    }
}
