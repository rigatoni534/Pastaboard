@file:OptIn(ExperimentalMaterial3ExpressiveApi::class)

package com.rigatoni534.pastaboard.extras

import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.view.Surface
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.asComposePath
import androidx.compose.ui.graphics.lerp
import androidx.compose.material3.MaterialShapes
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.graphics.shapes.toPath
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.runtime.withFrameNanos
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import java.time.LocalDate
import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin
import kotlin.math.sqrt
import kotlin.random.Random

/** Snowfall can be turned on from December 1 through February 1. */
fun snowSeason(d: LocalDate = LocalDate.now()): Boolean =
    d.monthValue == 12 || d.monthValue == 1 || (d.monthValue == 2 && d.dayOfMonth == 1)

/**
 * The snow: flakes that fall the way your phone is tilted, drift side to side, and pile up along
 * whichever edge is down. Tilt and the pile slides over; turn the phone over and it falls off;
 * shake it and the snow flies everywhere.
 */
private class Snow(private val dp: Float) {
    val n = 300
    /** How many flakes are falling (the snowfall rate). */
    var active = 150
    /** Fall speed multiplier. */
    var speed = 1f
    /** Snow on the ground stays: tilting still slides it around, but nothing removes it. */
    var stick = false
    /** A saved pile (heights in dp), put back once we know the width. */
    var pendingRestore: FloatArray? = null
    val x = FloatArray(n)
    val y = FloatArray(n)
    val vx = FloatArray(n)
    val vy = FloatArray(n)
    val r = FloatArray(n) { (1.1f + Random.nextFloat() * Random.nextFloat() * 2.8f) * dp }
    private val phase = FloatArray(n) { Random.nextFloat() * 6.28f }
    private val sway = FloatArray(n) { 0.6f + Random.nextFloat() * 1.4f }
    /** Expressive bits: which shape each flake is, how it spins, its tint and its jelly wobble. */
    val shape = IntArray(n) { Random.nextInt(FlakeShapeCount) }
    val angle = FloatArray(n) { Random.nextFloat() * 360f }
    private val baseSpin = FloatArray(n) { (Random.nextFloat() - 0.5f) * 160f }
    private val spin = baseSpin.copyOf()
    val tint = FloatArray(n) { Random.nextFloat() * Random.nextFloat() }
    /** Squish: a spring per flake, kicked when it's shaken or bumps the pile. */
    val squish = FloatArray(n)
    private val squishV = FloatArray(n)
    /** The pile's surface wobbles like jelly: an offset per column, rippling to its neighbors. */
    var bump = FloatArray(0)
    private var bumpV = FloatArray(0)

    var w = 0f
    var h = 0f
    val colW = 6f * dp
    var pile = FloatArray(0)
    private val maxPile = 46f * dp

    /** Gravity on the screen, in g: +y is down the screen. */
    var gx = 0f
    var gy = 1f
    /** Set by a shake; used up on the next step. */
    var shake = 0f
    private var shedBudget = 0f

    fun resize(width: Float, height: Float) {
        if (width == w && height == h) return
        val first = w == 0f
        w = width
        h = height
        val cols = ceil(w / colW).toInt() + 1
        if (pile.size != cols) {
            pile = FloatArray(cols)
            bump = FloatArray(cols)
            bumpV = FloatArray(cols)
        }
        pendingRestore?.let { saved ->
            if (saved.isNotEmpty()) for (c in 0 until cols) {
                pile[c] = min(maxPile, saved[(c.toLong() * saved.size / cols).toInt().coerceIn(0, saved.lastIndex)] * dp)
            }
            pendingRestore = null
        }
        if (first) for (i in 0 until n) {
            x[i] = Random.nextFloat() * w
            y[i] = Random.nextFloat() * h
        }
    }

    private fun respawn(i: Int, ex: Float, ey: Float) {
        val m = 8f * dp
        val ax = abs(ex)
        val ay = abs(ey)
        if (Random.nextFloat() * (ax + ay + 1e-3f) < ay) {
            x[i] = Random.nextFloat() * w
            y[i] = if (ey >= 0) -m else h + m
        } else {
            x[i] = if (ex >= 0) -m else w + m
            y[i] = Random.nextFloat() * h
        }
        vx[i] = ex * 30f * dp
        vy[i] = ey * 30f * dp
    }

    /** Throws a flake off the pile at column [c] (with a kick of [speed] against gravity). */
    private fun launch(c: Int, speed: Float) {
        val i = Random.nextInt(active)
        x[i] = (c + Random.nextFloat()) * colW
        y[i] = h - pile[c] - r[i]
        val a = (Random.nextFloat() - 0.5f) * 1.6f
        vx[i] = -gx * speed + a * speed * 0.6f
        vy[i] = -gy * speed - Random.nextFloat() * speed * 0.3f
    }

    fun step(dt: Float, piling: Boolean) {
        if (w == 0f) return
        // Lying flat, there's no "down" on the screen: let the snow drift down gently anyway.
        var ex = gx
        var ey = gy
        val mag = hypot(ex, ey)
        if (mag < 0.35f) ey += 0.35f - mag
        val len = max(hypot(ex, ey), 0.01f)
        val px = -ey / len
        val py = ex / len
        val drag = min(1f, dt * 2.5f)
        val cols = pile.size

        if (shake > 0f) {
            // Shaken: everything on the ground flies up, and the air gets stirred.
            if (!stick) for (c in 0 until cols) {
                var k = (pile[c] / (2f * dp)).toInt().coerceAtMost(3)
                while (k-- > 0) launch(c, 420f * dp * shake)
                pile[c] *= 0.15f
            }
            for (i in 0 until active) {
                vx[i] += (Random.nextFloat() - 0.5f) * 500f * dp * shake
                vy[i] += (Random.nextFloat() - 0.5f) * 500f * dp * shake
                squishV[i] += (Random.nextFloat() - 0.3f) * 40f * shake
                spin[i] += (Random.nextFloat() - 0.5f) * 600f * shake
            }
            for (c in 0 until cols) bumpV[c] += (Random.nextFloat() - 0.5f) * 300f * dp * shake
            shake = 0f
        }

        for (i in 0 until active) {
            val fall = (26f + r[i] / dp * 13f) * dp * speed
            phase[i] += dt * sway[i] * (0.5f + speed * 0.5f)
            val s = sin(phase[i]) * 16f * dp
            val tx = ex * fall + px * s
            val ty = ey * fall + py * s
            vx[i] += (tx - vx[i]) * drag
            vy[i] += (ty - vy[i]) * drag
            x[i] += vx[i] * dt
            y[i] += vy[i] * dt
            // Spin at its own pace (settling back after a shake), and wobble back from any squish.
            spin[i] += (baseSpin[i] - spin[i]) * min(1f, dt * 0.8f)
            angle[i] = (angle[i] + spin[i] * dt) % 360f
            squishV[i] += (-170f * squish[i] - 7f * squishV[i]) * dt
            squish[i] += squishV[i] * dt

            val m = 10f * dp
            if (x[i] < -m) x[i] += w + 2 * m else if (x[i] > w + m) x[i] -= w + 2 * m

            if (piling && gy > 0.25f && y[i] > 0f) {
                val c = (x[i] / colW).toInt().coerceIn(0, cols - 1)
                if (y[i] + r[i] >= h - pile[c] - bump[c]) {
                    // A flake's worth of snow, packed loosely; the surface jiggles where it lands.
                    pile[c] = min(maxPile, pile[c] + r[i] * r[i] * 1.1f / colW)
                    bumpV[c] -= vy[i] * 0.35f * (r[i] / (3f * dp))
                    respawn(i, ex, ey)
                    continue
                }
            }
            if (y[i] > h + m || y[i] < -m * 3) respawn(i, ex, ey)
        }

        if (!piling) {
            pile.fill(0f)
            return
        }
        // Jelly surface: each column springs back and tugs its neighbors, so bumps ripple outward.
        for (c in 0 until cols) {
            val left = if (c > 0) bump[c - 1] else bump[c]
            val right = if (c < cols - 1) bump[c + 1] else bump[c]
            val a = -90f * bump[c] + 900f * (left + right - 2 * bump[c]) / (cols.coerceAtLeast(1) / 40f + 1f) - 6f * bumpV[c]
            bumpV[c] += a * dt
        }
        val limit = 10f * dp
        for (c in 0 until cols) {
            bump[c] = (bump[c] + bumpV[c] * dt).coerceIn(-limit, limit)
            // No pile, nothing to wobble.
            if (pile[c] < 1f * dp) bump[c] *= pile[c] / (1f * dp)
        }
        // The pile settles: snow slides off steep bits, and toward whichever side is tilted down.
        val slope = 0.9f * colW
        val bias = gx * 1.4f * colW
        repeat(2) {
            for (c in 0 until cols - 1) {
                val d = pile[c] - pile[c + 1]
                val right = slope - bias
                val left = slope + bias
                // Only as much as there's room for, so sliding never loses snow.
                if (d > right) {
                    val move = minOf(pile[c], (d - right) * 0.25f, maxPile - pile[c + 1]).coerceAtLeast(0f)
                    pile[c] -= move
                    pile[c + 1] += move
                } else if (-d > left) {
                    val move = minOf(pile[c + 1], (-d - left) * 0.25f, maxPile - pile[c]).coerceAtLeast(0f)
                    pile[c + 1] -= move
                    pile[c] += move
                }
            }
        }
        // Upside down: it all falls off, a bit at a time.
        if (gy < -0.25f && !stick) {
            for (c in 0 until cols) {
                if (pile[c] <= 0f) continue
                val shed = min(pile[c], max(0.4f * dp, pile[c] * dt * 2f))
                pile[c] -= shed
                shedBudget += shed
                while (shedBudget > 1.5f * dp) {
                    launch(c, 40f * dp)
                    shedBudget -= 1.5f * dp
                }
            }
        }
    }

    fun clear() {
        pile.fill(0f)
        bump.fill(0f)
        bumpV.fill(0f)
    }

    /** The pile's heights in dp, for saving. */
    fun saved(): String = pile.joinToString(",") { "%.1f".format(java.util.Locale.ROOT, it / dp) }
}

/** Clear snow buttons bump this; every snowfall sweeps its pile away. */
object SnowBus {
    var clears by mutableIntStateOf(0)

    fun clearAll(context: android.content.Context) {
        context.getSharedPreferences("snowfall", android.content.Context.MODE_PRIVATE).edit().clear().apply()
        clears++
    }
}

/** Expressive flakes: soft Material shapes instead of dots. */
private val FlakeShapes = listOf(
    MaterialShapes.Flower, MaterialShapes.Sunny, MaterialShapes.Cookie12Sided, MaterialShapes.SoftBurst,
    MaterialShapes.Cookie6Sided, MaterialShapes.Puffy, MaterialShapes.Clover4Leaf,
)
private val FlakeShapeCount = FlakeShapes.size

/** Snow over the whole app. Doesn't catch touches; pauses when the app isn't on screen. */
@Composable
fun SnowfallOverlay(
    pileUp: Boolean,
    modifier: Modifier = Modifier,
    /** Fall speed multiplier. */
    speed: Float = 1f,
    /** How much snow falls (1 = normal). */
    rate: Float = 1f,
    /** Keep the pile between app opens. */
    keep: Boolean = false,
    /** Nothing removes the pile (shaking, turning over); it still slides when you tilt. */
    stick: Boolean = false,
    /** Which pile this is, for saving ("app" or "keyboard"). */
    saveKey: String = "app",
) {
    val context = LocalContext.current
    val view = LocalView.current
    val dp = LocalDensity.current.density
    val prefs = remember { context.getSharedPreferences("snowfall", android.content.Context.MODE_PRIVATE) }
    val snow = remember {
        Snow(dp).apply {
            if (keep) pendingRestore = prefs.getString("pile_$saveKey", null)
                ?.split(',')?.mapNotNull { it.toFloatOrNull() }?.toFloatArray()
        }
    }
    snow.speed = speed
    snow.active = (150 * rate).toInt().coerceIn(10, snow.n)
    snow.stick = stick
    val keepNow by rememberUpdatedState(keep)
    // Clear snow from Extras sweeps this pile away too.
    val clearsAtStart = remember { SnowBus.clears }
    LaunchedEffect(SnowBus.clears) { if (SnowBus.clears != clearsAtStart) snow.clear() }
    var frame by remember { mutableLongStateOf(0L) }
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    val state by lifecycle.currentStateFlow.collectAsState()
    val running = state.isAtLeast(Lifecycle.State.RESUMED)
    val piling by rememberUpdatedState(pileUp)

    DisposableEffect(running) {
        val sm = context.getSystemService(SensorManager::class.java)
        val accel = sm?.getDefaultSensor(Sensor.TYPE_ACCELEROMETER)
        val smooth = floatArrayOf(0f, 9.81f, 0f)
        val listener = object : SensorEventListener {
            override fun onSensorChanged(e: SensorEvent) {
                val v = e.values
                // Low-pass for gravity; what's left over is the shaking.
                for (k in 0..2) smooth[k] += (v[k] - smooth[k]) * 0.15f
                val jx = v[0] - smooth[0]
                val jy = v[1] - smooth[1]
                val jz = v[2] - smooth[2]
                val jolt = sqrt(jx * jx + jy * jy + jz * jz)
                if (jolt > 14f) snow.shake = min(1.6f, jolt / 18f)
                // The sensor reads "up"; snow falls the other way. Turn it to the screen's axes.
                val mx = smooth[0] / 9.81f
                val my = smooth[1] / 9.81f
                @Suppress("DEPRECATION")
                when (view.display?.rotation ?: Surface.ROTATION_0) {
                    Surface.ROTATION_90 -> { snow.gx = -my; snow.gy = -mx }
                    Surface.ROTATION_180 -> { snow.gx = mx; snow.gy = -my }
                    Surface.ROTATION_270 -> { snow.gx = my; snow.gy = mx }
                    else -> { snow.gx = -mx; snow.gy = my }
                }
            }

            override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) = Unit
        }
        if (running && accel != null) sm.registerListener(listener, accel, SensorManager.SENSOR_DELAY_GAME)
        onDispose {
            sm?.unregisterListener(listener)
            // Leaving: save the pile for next time (or forget it).
            if (running) {
                if (keepNow && snow.pile.isNotEmpty()) prefs.edit().putString("pile_$saveKey", snow.saved()).apply()
                else prefs.edit().remove("pile_$saveKey").apply()
            }
        }
    }

    LaunchedEffect(running) {
        if (!running) return@LaunchedEffect
        var last = 0L
        while (true) {
            withFrameNanos { t ->
                val dt = if (last == 0L) 0f else ((t - last) / 1e9f).coerceAtMost(0.05f)
                last = t
                // Small steps keep fast tilts from tunnelling flakes through the pile.
                var left = dt
                while (left > 0f) {
                    val h = min(left, 1f / 60f)
                    snow.step(h, piling)
                    left -= h
                }
                frame = t
            }
        }
    }

    val colors = MaterialTheme.colorScheme
    val edge = colors.primary.copy(alpha = 0.32f)
    val accent = colors.primaryContainer
    val accent2 = colors.tertiaryContainer
    val pileTop = Color.White
    val pileBottom = lerp(Color.White, colors.primaryContainer, 0.45f)
    val shapes = remember { FlakeShapes.map { it.toPath().asComposePath() } }
    val fills = remember(accent, accent2) {
        Array(snow.n) { i -> lerp(Color.White, if (i % 2 == 0) accent else accent2, snow.tint[i] * 0.7f) }
    }
    Canvas(modifier.fillMaxSize().onSizeChanged { snow.resize(it.width.toFloat(), it.height.toFloat()) }) {
        if (frame < 0L) return@Canvas // reading it redraws every frame
        for (i in 0 until snow.active) {
            val r = snow.r[i]
            val vx = snow.vx[i]
            val vy = snow.vy[i]
            // Stretch along the way it's moving (more when fast), squish when kicked, then the spin.
            val speed = hypot(vx, vy)
            val stretch = 1f + min(speed / (420f * dp), 0.45f) + snow.squish[i] * 0.06f
            val dir = Math.toDegrees(kotlin.math.atan2(vy, vx).toDouble()).toFloat()
            val size = r * 2.6f
            withTransform({
                translate(snow.x[i], snow.y[i])
                rotate(dir, Offset.Zero)
                scale(stretch, 1f / stretch, Offset.Zero)
                rotate(snow.angle[i] - dir, Offset.Zero)
                scale(size, size, Offset.Zero)
                translate(-0.5f, -0.5f)
            }) {
                val path = shapes[snow.shape[i]]
                // A faint outline so the snow shows on light backgrounds too.
                drawPath(path, edge, style = Stroke(1.4f / size))
                drawPath(path, fills[i])
            }
        }
        val p = snow.pile
        if (p.isNotEmpty() && p.any { it > 0.5f }) {
            val path = Path()
            val h = size.height
            path.moveTo(0f, h)
            val b = snow.bump
            fun top(c: Int) = (p[c] + b[c]).coerceAtLeast(0f)
            path.lineTo(0f, h - top(0))
            for (c in 1 until p.size) {
                val x0 = (c - 1) * snow.colW + snow.colW / 2
                val x1 = c * snow.colW + snow.colW / 2
                path.quadraticTo(x0, h - top(c - 1), (x0 + x1) / 2, h - (top(c - 1) + top(c)) / 2)
            }
            path.lineTo(size.width, h - top(p.lastIndex))
            path.lineTo(size.width, h)
            path.close()
            val top = h - (p.maxOrNull() ?: 0f)
            drawPath(path, Brush.verticalGradient(listOf(pileTop, pileBottom), startY = top, endY = h))
            drawPath(path, edge, style = Stroke(1.5f * dp))
        }
    }
}
