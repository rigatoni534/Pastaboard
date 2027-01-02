package com.rigatoni534.pastaboard.ime

import com.rigatoni534.pastaboard.ime.tools.iconRes
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.rigatoni534.pastaboard.R
import com.rigatoni534.pastaboard.ime.tools.ToolbarHeight
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.random.Random

private const val MaxPuffs = 60

/** Steam and smoke rising off the burgers. Positions are shares of the key area. */
private class Smoke {
    val x = FloatArray(MaxPuffs)
    val y = FloatArray(MaxPuffs)
    val life = FloatArray(MaxPuffs)
    val dark = FloatArray(MaxPuffs)
    private val drift = FloatArray(MaxPuffs)
    private var next = 0

    val clear: Boolean get() = life.none { it > 0f }

    fun step(dt: Float, plate: Float) {
        for (i in 0 until MaxPuffs) if (life[i] > 0f) {
            life[i] -= dt / 1.5f
            y[i] -= dt * 0.28f
            x[i] += drift[i] * dt
        }
        for (p in Grill.patties) {
            if (p.flip < 1f || plate < 90f) continue
            val burning = p.sear[p.down]
            // A sizzle's worth of steam, and a lot more once it's burning.
            val perSecond = 1.5f + Patty.searRate(plate).coerceAtMost(1f) * 10f + if (burning > 1.8f) 6f else 0f
            if (Random.nextFloat() > perSecond * dt) continue
            x[next] = p.x + (Random.nextFloat() - 0.5f) * Grill.Radius * 1.6f
            y[next] = p.y - 0.05f
            drift[next] = (Random.nextFloat() - 0.5f) * 0.05f
            dark[next] = ((burning - 1.3f) / 1.5f).coerceIn(0f, 1f)
            life[next] = 1f
            next = (next + 1) % MaxPuffs
        }
    }
}

/**
 * The burgers, over the keys. They cook wherever you are; you only grab them with the Grill tool
 * open ([interactive]): tap a key to drop one, tap it to flip it, drag it to move it. Otherwise
 * touches go through to the keys, so you can type while dinner's on.
 */
@Composable
internal fun GrillOverlay(interactive: Boolean, modifier: Modifier = Modifier) {
    val heat = LocalKeyboardHeat.current
    val haptics = LocalKeyHaptics.current
    val smoke = remember { Smoke() }
    var frame by remember { mutableLongStateOf(0L) }
    val state by LocalLifecycleOwner.current.lifecycle.currentStateFlow.collectAsState()
    val open = state.isAtLeast(Lifecycle.State.RESUMED)
    LaunchedEffect(open) {
        if (!open) return@LaunchedEffect
        while (true) {
            snapshotFlow { Grill.patties.isNotEmpty() }.first { it }
            var last = withFrameNanos { it }
            do {
                withFrameNanos { t ->
                    val dt = ((t - last) / 1e9f).coerceIn(0f, 0.1f)
                    last = t
                    Grill.cook(heat.temp.value, dt)
                    smoke.step(dt, heat.temp.value)
                    frame = t
                }
            } while (Grill.patties.isNotEmpty() || !smoke.clear)
        }
    }
    val ring = MaterialTheme.colorScheme.primary
    val touch = if (!interactive) Modifier else Modifier
        .semantics { contentDescription = "Grill: tap to drop or flip a burger, drag to move it" }
        .pointerInput(Unit) {
            awaitEachGesture {
                val down = awaitFirstDown(requireUnconsumed = false)
                down.consume()
                val w = size.width.toFloat().coerceAtLeast(1f)
                val h = size.height.toFloat().coerceAtLeast(1f)
                val patty = Grill.at(down.position.x / w, down.position.y / h, h / w)
                if (patty != null) Grill.selected = patty
                var dragged = false
                var up = false
                while (!up) {
                    val change = awaitPointerEvent().changes.firstOrNull { it.id == down.id } ?: return@awaitEachGesture
                    change.consume()
                    if ((change.position - down.position).getDistance() > viewConfiguration.touchSlop) dragged = true
                    if (dragged && patty != null) {
                        patty.x = (change.position.x / w).coerceIn(Grill.Radius, 1f - Grill.Radius)
                        patty.y = (change.position.y / h).coerceIn(0.12f, 0.88f)
                    }
                    up = !change.pressed
                }
                if (dragged) return@awaitEachGesture
                if (patty != null) {
                    patty.flip()
                    haptics?.longPress()
                } else if (Grill.drop(down.position.x / w, down.position.y / h)) {
                    haptics?.tap()
                }
            }
        }
    Canvas(modifier.then(touch)) {
        if (frame < 0L) return@Canvas // reading it redraws while something is cooking
        val radius = Grill.Radius * size.width
        for (p in Grill.patties) drawPatty(p, radius, if (interactive && p === Grill.selected) ring else null)
        for (i in 0 until MaxPuffs) {
            val life = smoke.life[i]
            if (life <= 0f) continue
            // Soft edges, spreading and thinning as it rises.
            val color = lerp(Color.White, Color(0xFF2A2624), smoke.dark[i])
            val at = Offset(smoke.x[i] * size.width, smoke.y[i] * size.height)
            val spread = radius * (0.45f + 0.8f * (1f - life))
            drawCircle(Brush.radialGradient(listOf(color.copy(alpha = 0.4f * life), color.copy(alpha = 0f)), at, spread), spread, at)
        }
    }
}

private val RawMeat = Color(0xFFC75B56)
private val CookedMeat = Color(0xFF8F6552)
private val Crust = Color(0xFF6B3A1E)
private val Burnt = Color(0xFF17110E)

/** The side facing you: pink, then grey-brown as the middle cooks, then whatever crust it got on the keys. */
internal fun meatColor(core: Float, sear: Float): Color {
    val base = lerp(RawMeat, CookedMeat, ((core - 20f) / 50f).coerceIn(0f, 1f))
    return if (sear <= 1.2f) lerp(base, Crust, sear / 1.2f) else lerp(Crust, Burnt, ((sear - 1.2f) / 2f).coerceIn(0f, 1f))
}

private fun DrawScope.drawPatty(p: Patty, radius: Float, ring: Color?) {
    val c = Offset(p.x * size.width, p.y * size.height)
    // Mid-flip it turns over sideways and comes up toward you.
    val turn = abs(cos(p.flip * Math.PI.toFloat())).coerceAtLeast(0.08f)
    val up = 1f - abs(2f * p.flip - 1f)
    val showing = if (p.flip < 0.5f) p.down else 1 - p.down
    val sear = p.sear[showing]
    val top = meatColor(p.core, sear)
    drawCircle(Color.Black.copy(alpha = 0.3f), radius * (1.04f + 0.1f * up), c + Offset(0f, radius * (0.1f + 0.4f * up)))
    if (ring != null) drawCircle(ring, radius * 1.16f, c, style = Stroke(2.dp.toPx()))
    withTransform({
        translate(0f, -radius * 0.5f * up)
        scale(1f + 0.15f * up, turn * (1f + 0.15f * up), c)
    }) {
        drawCircle(lerp(top, Color.Black, 0.35f), radius, c)
        drawCircle(top, radius * 0.92f, c)
        // Lumps, so it looks like mince.
        for (i in 0 until 9) {
            val a = i * 2.4f
            val d = radius * (0.2f + 0.075f * i)
            drawCircle(lerp(top, if (i % 2 == 0) Color.Black else Color.White, 0.1f), radius * 0.13f, c + Offset(cos(a) * d, kotlin.math.sin(a) * d))
        }
        // Marks from the gaps between the keys.
        val marks = (sear / 1f).coerceIn(0f, 1f)
        if (marks > 0.15f) for (i in -1..1) {
            val half = radius * if (i == 0) 0.78f else 0.6f
            drawLine(Burnt.copy(alpha = 0.55f * marks), c + Offset(i * radius * 0.42f, -half), c + Offset(i * radius * 0.42f, half), radius * 0.1f, StrokeCap.Round)
        }
        if (p.cheese) {
            // The slice starts as a square and slumps over the edges.
            val m = p.cheeseMelt
            val half = radius * (0.7f + 0.2f * m)
            withTransform({ rotate(20f, c) }) {
                drawRoundRect(
                    lerp(Color(0xFFFFC93C), Color(0xFFFFB01F), m),
                    c - Offset(half, half), Size(half * 2, half * 2),
                    CornerRadius(radius * (0.08f + 0.6f * m)),
                )
                drawRoundRect(
                    Color.White.copy(alpha = 0.25f), c - Offset(half * 0.7f, half * 0.7f), Size(half * 0.7f, half * 0.18f), CornerRadius(radius * 0.1f),
                )
            }
        }
    }
}

/** The toolbar while the Grill tool is open: the order, how the selected burger is doing, cheese and serve. */
@Composable
internal fun GrillBar(onType: (String) -> Unit, onDone: () -> Unit) {
    val context = LocalContext.current
    val heat = LocalKeyboardHeat.current
    val served = Grill.served
    LaunchedEffect(served) {
        if (served != null) {
            delay(8000)
            if (Grill.served === served) Grill.served = null
        }
    }
    val status by remember(heat) { derivedStateOf { grillStatus(heat.temp.value) } }
    Row(Modifier.fillMaxWidth().height(ToolbarHeight), verticalAlignment = Alignment.CenterVertically) {
        IconButton(onClick = onDone, modifier = Modifier.size(38.dp)) { Icon(painterResource(R.drawable.ms_close), "Close grill", Modifier.size(20.dp)) }
        com.rigatoni534.pastaboard.ime.tools.ToolCookie(com.rigatoni534.pastaboard.ime.tools.Tool.Grill.iconRes(true))
        if (served != null) {
            Column(Modifier.weight(1f).clickable(onClickLabel = "Type the result") { onType(served.message); Grill.served = null }) {
                BarLine("${served.verdict} ${served.score}/100", main = true)
                BarLine("Tap to share it", main = false)
            }
        } else {
            Column(Modifier.weight(1f)) {
                BarLine("Order: ${Grill.order.text}", main = true)
                BarLine(status, main = false)
            }
        }
        val any = Grill.patties.isNotEmpty()
        IconButton(onClick = { Grill.selected?.addCheese() }, enabled = any, modifier = Modifier.size(38.dp).semantics { contentDescription = "Add cheese" }) {
            Text("🧀", style = com.rigatoni534.pastaboard.ime.emoji.EmojiFont.style(18.sp))
        }
        androidx.compose.material3.Button(onClick = { Grill.serve(context) }, enabled = any, contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 14.dp)) { Text("Serve") }
    }
}

@Composable
private fun BarLine(text: String, main: Boolean) {
    Text(
        text,
        style = if (main) MaterialTheme.typography.labelLarge else MaterialTheme.typography.labelSmall,
        color = if (main) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
        modifier = Modifier.padding(horizontal = 4.dp),
    )
}

/** One line on the selected burger, or on the grill if there's nothing on it. */
internal fun grillStatus(plate: Float): String {
    Grill.tick // look again as it cooks
    val p = Grill.selected
    return when {
        p == null && plate < 80f -> "Too cold to cook"
        p == null && plate > GrillTo * 1.5f -> "Too hot: burgers will burn"
        p == null -> "Tap the keys to drop a burger"
        p.ruined -> "Charcoal. Serve it and try again"
        else -> "${p.core.roundToInt()} °C ${Doneness.of(p.core).label.lowercase()} · underside ${searName(p.sear[p.down])}"
    }
}
