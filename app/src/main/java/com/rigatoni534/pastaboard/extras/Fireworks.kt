@file:OptIn(ExperimentalMaterial3ExpressiveApi::class)

package com.rigatoni534.pastaboard.extras

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.MaterialShapes
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asComposePath
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalDensity
import androidx.graphics.shapes.toPath
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.rigatoni534.pastaboard.home.ShapeReact
import kotlinx.coroutines.flow.first
import java.time.LocalDate
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.sin
import kotlin.random.Random

/** Fireworks are around for New Year: December 30 to January 2. */
fun newYearSeason(d: LocalDate = LocalDate.now()): Boolean =
    (d.monthValue == 12 && d.dayOfMonth >= 30) || (d.monthValue == 1 && d.dayOfMonth <= 2)

private val SparkShapes = listOf(
    MaterialShapes.SoftBurst, MaterialShapes.Sunny, MaterialShapes.Cookie6Sided,
    MaterialShapes.Flower, MaterialShapes.Clover4Leaf, MaterialShapes.Circle,
)

private const val MaxSparks = 700
private const val ColorCount = 5

/** Rockets that climb, and the sparks they burst into. Sizes and speeds are in dp. */
private class Fireworks(private val dp: Float) {
    var w = 0f
    var h = 0f

    class Rocket(var x: Float, var y: Float, val vx: Float, var vy: Float, val burstY: Float, val color: Int)

    val rockets = ArrayList<Rocket>()
    val x = FloatArray(MaxSparks)
    val y = FloatArray(MaxSparks)
    val size = FloatArray(MaxSparks)
    val angle = FloatArray(MaxSparks)
    val shape = IntArray(MaxSparks)
    val color = IntArray(MaxSparks)
    /** Seconds left; 0 = this slot is free. */
    val life = FloatArray(MaxSparks)
    val span = FloatArray(MaxSparks)
    private val vx = FloatArray(MaxSparks)
    private val vy = FloatArray(MaxSparks)
    private val spin = FloatArray(MaxSparks)
    private var next = 0
    private var untilLaunch = 0.3f

    val idle: Boolean get() = rockets.isEmpty() && life.none { it > 0f }

    fun burst(cx: Float, cy: Float, count: Int, power: Float, bigness: Float, seconds: Float, mainColor: Int) {
        val twoColors = Random.nextBoolean()
        val kind = Random.nextInt(SparkShapes.size)
        for (k in 0 until count) {
            val i = next
            next = (next + 1) % MaxSparks
            val a = (k + Random.nextFloat() * 0.6f) / count * 2f * Math.PI.toFloat()
            // Two rings, so it opens like a flower instead of a plain circle.
            val v = power * (if (k % 2 == 0) 1f else 0.6f) * (0.85f + Random.nextFloat() * 0.3f) * dp
            x[i] = cx
            y[i] = cy
            vx[i] = cos(a) * v
            vy[i] = sin(a) * v
            size[i] = bigness * (0.7f + Random.nextFloat() * 0.6f) * dp
            angle[i] = Random.nextFloat() * 360f
            spin[i] = (Random.nextFloat() - 0.5f) * 500f
            shape[i] = kind
            color[i] = if (twoColors && k % 2 == 1) (mainColor + 1) % ColorCount else mainColor
            span[i] = seconds * (0.75f + Random.nextFloat() * 0.5f)
            life[i] = span[i]
        }
    }

    private fun launch() {
        val x0 = w * (0.15f + Random.nextFloat() * 0.7f)
        val target = h * (0.12f + Random.nextFloat() * 0.35f)
        // Just fast enough to run out of climb at the burst.
        val speed = kotlin.math.sqrt(2f * Gravity * dp * (h - target))
        rockets += Rocket(x0, h, (w / 2 - x0) * 0.12f, -speed, target, Random.nextInt(ColorCount))
    }

    fun step(dt: Float, rate: Float) {
        if (w <= 0f || h <= 0f) return
        if (rate > 0f) {
            untilLaunch -= dt
            if (untilLaunch <= 0f) {
                launch()
                untilLaunch = (0.5f + Random.nextFloat() * 1.4f) / rate
            }
        }
        val it = rockets.iterator()
        while (it.hasNext()) {
            val r = it.next()
            r.x += r.vx * dt
            r.y += r.vy * dt
            r.vy += Gravity * dp * dt
            if (r.vy >= -40f * dp || r.y <= r.burstY) {
                it.remove()
                burst(r.x, r.y, count = 40, power = 230f + Random.nextFloat() * 120f, bigness = 13f, seconds = 1.7f, mainColor = r.color)
            }
        }
        val drag = exp(-1.6f * dt)
        for (i in 0 until MaxSparks) {
            if (life[i] <= 0f) continue
            life[i] -= dt
            vx[i] *= drag
            vy[i] = vy[i] * drag + 130f * dp * dt
            x[i] += vx[i] * dt
            y[i] += vy[i] * dt
            angle[i] += spin[i] * dt
        }
    }

    private companion object {
        const val Gravity = 420f
    }
}

/**
 * Fireworks over whatever is underneath. Doesn't catch touches, and stops when it isn't on screen.
 * With [onKeys], nothing launches: each key press goes off like a small firework instead.
 */
@Composable
fun FireworksOverlay(modifier: Modifier = Modifier, rate: Float = 1f, onKeys: Boolean = false) {
    val dp = LocalDensity.current.density
    val show = remember { Fireworks(dp) }
    var frame by remember { mutableLongStateOf(0L) }
    var origin by remember { mutableStateOf(Offset.Zero) }
    val currentRate by rememberUpdatedState(rate)
    val state by LocalLifecycleOwner.current.lifecycle.currentStateFlow.collectAsState()
    val running = state.isAtLeast(Lifecycle.State.RESUMED)

    LaunchedEffect(running, onKeys) {
        if (!running) return@LaunchedEffect
        var seen = ShapeReact.count
        var last = 0L
        while (true) {
            if (onKeys && show.idle) {
                // Nothing in the air: sleep until the next key press.
                snapshotFlow { ShapeReact.count }.first { it != seen }
                last = 0L
            }
            withFrameNanos { t ->
                if (onKeys && ShapeReact.count != seen) {
                    seen = ShapeReact.count
                    show.burst(ShapeReact.rootX - origin.x, ShapeReact.rootY - origin.y, 12, 150f, 7f, 0.6f, Random.nextInt(ColorCount))
                }
                val dt = if (last == 0L) 0f else ((t - last) / 1e9f).coerceAtMost(0.05f)
                last = t
                show.step(dt, if (onKeys) 0f else currentRate)
                frame = t
            }
        }
    }

    val scheme = MaterialTheme.colorScheme
    val colors = listOf(scheme.primary, scheme.tertiary, Color(0xFFFFB300), scheme.secondary, Color(0xFFFF5C8A))
    val paths = remember { SparkShapes.map { it.toPath().asComposePath() } }
    Canvas(
        modifier.fillMaxSize()
            .onSizeChanged { show.w = it.width.toFloat(); show.h = it.height.toFloat() }
            .onGloballyPositioned { origin = it.positionInRoot() },
    ) {
        if (frame < 0L) return@Canvas // reading it redraws every frame
        for (r in show.rockets) {
            val c = colors[r.color]
            drawLine(c.copy(alpha = 0.35f), Offset(r.x, r.y), Offset(r.x - r.vx * 0.05f, r.y - r.vy * 0.05f), strokeWidth = 3f * dp)
            drawCircle(c, 3.5f * dp, Offset(r.x, r.y))
        }
        for (i in 0 until MaxSparks) {
            if (show.life[i] <= 0f) continue
            val left = show.life[i] / show.span[i]
            // Pops open, then shrinks and fades as it falls.
            val size = show.size[i] * (if (left > 0.85f) (1f - left) / 0.15f else 0.4f + 0.6f * left / 0.85f)
            if (size <= 0f) continue
            withTransform({
                translate(show.x[i], show.y[i])
                rotate(show.angle[i], Offset.Zero)
                scale(size, size, Offset.Zero)
                translate(-0.5f, -0.5f)
            }) {
                drawPath(paths[show.shape[i]], colors[show.color[i]], alpha = (left * 1.6f).coerceAtMost(1f))
            }
        }
    }
}
