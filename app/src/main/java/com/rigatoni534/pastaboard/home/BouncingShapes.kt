@file:OptIn(ExperimentalMaterial3ExpressiveApi::class)

package com.rigatoni534.pastaboard.home

import android.graphics.Matrix
import androidx.compose.foundation.Canvas
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.MaterialShapes
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.asComposePath
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.IntSize
import androidx.graphics.shapes.toPath
import com.rigatoni534.pastaboard.ui.theme.LocalUltraExpressive
import com.rigatoni534.pastaboard.ui.theme.LocalUltraMax
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.sin
import kotlin.random.Random

/**
 * One floating shape. Positions and speeds are in pixels; [radius] is how big it is for bumping
 * into the others (a little inside its outline, so shapes overlap slightly before they bounce).
 */
private class Floater(
    val sizePx: Float,
    val shapeIndex: Int,
    val colorIndex: Int,
    /** The speed it likes to travel at: collisions speed it up or slow it down, then it eases back. */
    val cruise: Float,
    /** Small, quick ones zip around in front of the big slow ones. */
    val fast: Boolean,
) {
    var x = 0f
    var y = 0f
    var vx = 0f
    var vy = 0f
    var angle = 0f
    var spin = 0f
    /** 0..1: how squished it is right after a bump (springs back to 0). */
    var squash = 0f
    val radius get() = sizePx * 0.42f
    val mass get() = radius * radius
    var path: Path? = null
}

private val Polygons = listOf(
    MaterialShapes.Cookie9Sided, MaterialShapes.Clover4Leaf, MaterialShapes.Sunny, MaterialShapes.SoftBurst,
    MaterialShapes.Flower, MaterialShapes.Cookie6Sided, MaterialShapes.Pentagon, MaterialShapes.Puffy,
    MaterialShapes.Cookie4Sided, MaterialShapes.Gem, MaterialShapes.Clover8Leaf, MaterialShapes.Burst,
)

/**
 * Home's background: Material Expressive shapes drifting around, bouncing off the edges and off
 * each other (they squish and pick up spin when they bump). A few small ones zip around much
 * faster. Everything speeds up with Ultra Expressive.
 */
@Composable
fun BouncingShapes(
    modifier: Modifier = Modifier,
    /** Taps push the shapes away (and drags fling them), like poking a jar of jelly. */
    interactive: Boolean = false,
    /** Called when a tap lands on a shape (for a haptic tick). */
    onPoke: (() -> Unit)? = null,
    /**
     * Below this fraction of the height, shapes fade out as they drift down, so they stay behind
     * a title instead of crossing the text and cards underneath (1 = never fade).
     */
    fadeFrom: Float = 1f,
) {
    val ultra = LocalUltraExpressive.current
    val max = LocalUltraMax.current
    val speed = if (max) 3.5f else if (ultra) 1.8f else 1f
    val colors = MaterialTheme.colorScheme
    val palette = listOf(colors.primaryContainer, colors.tertiaryContainer, colors.secondaryContainer, colors.primary, colors.tertiary)
    val density = LocalDensity.current.density
    val floaters = remember(density) {
        val r = Random(7)
        val big = List(7) { i ->
            Floater(
                sizePx = (90f + r.nextFloat() * 110f) * density,
                shapeIndex = i % 8,
                colorIndex = i % 3,
                cruise = (28f + r.nextFloat() * 26f) * density,
                fast = false,
            )
        }
        val quick = List(4) { i ->
            Floater(
                sizePx = (34f + r.nextFloat() * 26f) * density,
                shapeIndex = 8 + i % 4,
                colorIndex = 3 + i % 2,
                cruise = (150f + r.nextFloat() * 80f) * density,
                fast = true,
            )
        }
        (big + quick).onEach { f ->
            val dir = r.nextFloat() * 2f * Math.PI.toFloat()
            f.vx = cos(dir) * f.cruise
            f.vy = sin(dir) * f.cruise
            f.angle = r.nextFloat() * 360f
            f.spin = (r.nextFloat() - 0.5f) * if (f.fast) 160f else 24f
            val m = Matrix().apply { setScale(f.sizePx, f.sizePx) }
            f.path = Polygons[f.shapeIndex].toPath().apply { transform(m) }.asComposePath()
        }
    }
    val bounds = remember { IntArray(2) }
    var placed by remember { mutableLongStateOf(0L) }
    var frame by remember { mutableLongStateOf(0L) }

    LaunchedEffect(speed, floaters, placed) {
        val w = bounds[0].toFloat()
        val h = bounds[1].toFloat()
        if (w <= 0f || h <= 0f) return@LaunchedEffect
        // Spread them out the first time (or after a resize), without starting on top of each other.
        if (floaters.all { it.x == 0f && it.y == 0f } || floaters.any { it.x > w + it.radius || it.y > h + it.radius }) {
            val r = Random(11)
            floaters.forEachIndexed { i, f ->
                var tries = 0
                do {
                    f.x = r.nextFloat() * w
                    f.y = r.nextFloat() * h
                    tries++
                } while (tries < 30 && floaters.take(i).any { o -> hypot(o.x - f.x, o.y - f.y) < o.radius + f.radius })
            }
        }
        var last = 0L
        while (true) {
            withFrameNanos { now ->
                val dt = if (last == 0L) 0f else ((now - last) / 1e9f).coerceAtMost(0.05f) * speed
                last = now
                step(floaters, w, h, dt)
                frame = now
            }
        }
    }

    val poke by rememberUpdatedState(onPoke)
    Canvas(
        modifier
            .onSizeChanged { s: IntSize ->
                bounds[0] = s.width
                bounds[1] = s.height
                placed = System.nanoTime()
            }
            .then(
                if (!interactive) Modifier
                else Modifier.pointerInput(floaters) {
                    awaitEachGesture {
                        val down = awaitFirstDown()
                        if (push(floaters, down.position, 1f, density)) poke?.invoke()
                        var prev = down.position
                        while (true) {
                            val e = awaitPointerEvent()
                            val c = e.changes.firstOrNull { it.id == down.id } ?: break
                            if (!c.pressed) break
                            // Dragging through shapes shoves them along with the finger.
                            val d = c.position - prev
                            prev = c.position
                            fling(floaters, c.position, d, density)
                        }
                    }
                },
            ),
    ) {
        // Reading the frame clock makes this redraw every frame; nothing to draw before the first one.
        if (frame == 0L) return@Canvas
        val fadeStart = size.height * fadeFrom
        val fadeLength = size.height * 0.3f
        floaters.forEach { f ->
            val path = f.path ?: return@forEach
            val half = f.sizePx / 2
            // Squish along the direction it was hit, then spring back.
            val sx = 1f + f.squash * 0.18f
            val sy = 1f - f.squash * 0.18f
            translate(f.x - half, f.y - half) {
                rotate(f.angle, pivot = Offset(half, half)) {
                    scale(sx, sy, pivot = Offset(half, half)) {
                        val base = if (f.fast) 0.5f else 0.55f
                        // Fade by where it is: full above fadeFrom, a faint 15% once well below it.
                        val below = ((f.y - fadeStart) / fadeLength).coerceIn(0f, 1f)
                        val eased = below * below * (3 - 2 * below)
                        drawPath(path, palette[f.colorIndex].copy(alpha = base * (1f - 0.85f * eased)))
                    }
                }
            }
        }
    }
}

/** A poke at [at]: shapes nearby get pushed away. Returns true if it landed on one. */
private fun push(floaters: List<Floater>, at: Offset, strength: Float, density: Float): Boolean {
    var hit = false
    val reach = 220f * density
    for (f in floaters) {
        val dx = f.x - at.x
        val dy = f.y - at.y
        val d = hypot(dx, dy).coerceAtLeast(1f)
        if (d > reach) continue
        val inside = d < f.radius
        hit = hit || inside
        val force = strength * (1f - d / reach) * 900f * density * (if (f.fast) 1.4f else 1f)
        f.vx += dx / d * force
        f.vy += dy / d * force
        f.spin += (if (dx > 0) 1 else -1) * force * 0.15f / density
        if (inside) f.squash = 1f
    }
    return hit
}

/** A drag passing through shapes carries them along. */
private fun fling(floaters: List<Floater>, at: Offset, delta: Offset, density: Float) {
    for (f in floaters) {
        val d = hypot(f.x - at.x, f.y - at.y)
        if (d > f.radius * 1.1f) continue
        f.vx += delta.x * 40f
        f.vy += delta.y * 40f
        f.squash = 0.7f
        f.spin += delta.x * 4f / density
    }
}

/** Moves everything forward by [dt] seconds: walls, bumps, spin, and easing back to cruising speed. */
private fun step(floaters: List<Floater>, w: Float, h: Float, dt: Float) {
    if (dt <= 0f) return
    for (f in floaters) {
        f.x += f.vx * dt
        f.y += f.vy * dt
        // Big shapes may hang off the edge a little before they turn around; small ones bounce at it.
        val slack = if (f.fast) -f.radius else f.radius * 0.4f
        if (f.x < -slack && f.vx < 0f || f.x > w + slack && f.vx > 0f) { f.vx = -f.vx; f.squash = 0.6f }
        if (f.y < -slack && f.vy < 0f || f.y > h + slack && f.vy > 0f) { f.vy = -f.vy; f.squash = 0.6f }
        f.angle += f.spin * dt
        // Spin settles down over time.
        val restSpin = if (f.fast) 90f else 10f
        if (abs(f.spin) > restSpin) f.spin -= (f.spin - restSpin * kotlin.math.sign(f.spin)) * (1f - Math.exp(-0.8 * dt).toFloat())
        f.squash = (f.squash - dt * 3.5f).coerceAtLeast(0f)
        // Ease back toward cruising speed, so bumps don't slowly drain (or pile up) energy.
        val v = hypot(f.vx, f.vy)
        if (v > 1e-3f) {
            val target = v + (f.cruise - v) * (1f - Math.exp(-0.7 * dt).toFloat())
            f.vx *= target / v
            f.vy *= target / v
        }
    }
    // Bumps: elastic collisions between circles, heavier shapes push lighter ones around.
    for (i in floaters.indices) for (j in i + 1 until floaters.size) {
        val a = floaters[i]
        val b = floaters[j]
        val dx = b.x - a.x
        val dy = b.y - a.y
        val dist = hypot(dx, dy)
        val minDist = a.radius + b.radius
        if (dist >= minDist || dist < 1e-3f) continue
        val nx = dx / dist
        val ny = dy / dist
        // Push them apart so they don't stick together.
        val overlap = minDist - dist
        val total = a.mass + b.mass
        a.x -= nx * overlap * (b.mass / total)
        a.y -= ny * overlap * (b.mass / total)
        b.x += nx * overlap * (a.mass / total)
        b.y += ny * overlap * (a.mass / total)
        // Only bounce if they're moving toward each other.
        val rel = (a.vx - b.vx) * nx + (a.vy - b.vy) * ny
        if (rel <= 0f) continue
        val restitution = 0.95f
        val impulse = (1 + restitution) * rel / total
        a.vx -= impulse * b.mass * nx
        a.vy -= impulse * b.mass * ny
        b.vx += impulse * a.mass * nx
        b.vy += impulse * a.mass * ny
        // A glancing hit sets them spinning.
        val tangent = (a.vx - b.vx) * -ny + (a.vy - b.vy) * nx
        a.spin += tangent * 0.08f * (b.mass / total)
        b.spin -= tangent * 0.08f * (a.mass / total)
        a.squash = (a.squash + 0.5f * b.mass / total + 0.2f).coerceAtMost(1f)
        b.squash = (b.squash + 0.5f * a.mass / total + 0.2f).coerceAtMost(1f)
    }
}
