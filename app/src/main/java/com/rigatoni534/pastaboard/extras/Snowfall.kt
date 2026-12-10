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
import androidx.compose.runtime.setValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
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
    val n = 150
    val x = FloatArray(n)
    val y = FloatArray(n)
    val vx = FloatArray(n)
    val vy = FloatArray(n)
    val r = FloatArray(n) { (1.1f + Random.nextFloat() * Random.nextFloat() * 2.8f) * dp }
    private val phase = FloatArray(n) { Random.nextFloat() * 6.28f }
    private val sway = FloatArray(n) { 0.6f + Random.nextFloat() * 1.4f }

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
        if (pile.size != cols) pile = FloatArray(cols)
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
        val i = Random.nextInt(n)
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
            for (c in 0 until cols) {
                var k = (pile[c] / (2f * dp)).toInt().coerceAtMost(3)
                while (k-- > 0) launch(c, 420f * dp * shake)
                pile[c] *= 0.15f
            }
            for (i in 0 until n) {
                vx[i] += (Random.nextFloat() - 0.5f) * 500f * dp * shake
                vy[i] += (Random.nextFloat() - 0.5f) * 500f * dp * shake
            }
            shake = 0f
        }

        for (i in 0 until n) {
            val fall = (26f + r[i] / dp * 13f) * dp
            phase[i] += dt * sway[i]
            val s = sin(phase[i]) * 16f * dp
            val tx = ex * fall + px * s
            val ty = ey * fall + py * s
            vx[i] += (tx - vx[i]) * drag
            vy[i] += (ty - vy[i]) * drag
            x[i] += vx[i] * dt
            y[i] += vy[i] * dt

            val m = 10f * dp
            if (x[i] < -m) x[i] += w + 2 * m else if (x[i] > w + m) x[i] -= w + 2 * m

            if (piling && gy > 0.25f && y[i] > 0f) {
                val c = (x[i] / colW).toInt().coerceIn(0, cols - 1)
                if (y[i] + r[i] >= h - pile[c]) {
                    // A flake's worth of snow, packed loosely.
                    pile[c] = min(maxPile, pile[c] + r[i] * r[i] * 1.1f / colW)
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
        // The pile settles: snow slides off steep bits, and toward whichever side is tilted down.
        val slope = 0.9f * colW
        val bias = gx * 1.4f * colW
        repeat(2) {
            for (c in 0 until cols - 1) {
                val d = pile[c] - pile[c + 1]
                val right = slope - bias
                val left = slope + bias
                if (d > right) {
                    val move = min(pile[c], (d - right) * 0.25f)
                    pile[c] -= move
                    pile[c + 1] = min(maxPile, pile[c + 1] + move)
                } else if (-d > left) {
                    val move = min(pile[c + 1], (-d - left) * 0.25f)
                    pile[c + 1] -= move
                    pile[c] = min(maxPile, pile[c] + move)
                }
            }
        }
        // Upside down: it all falls off, a bit at a time.
        if (gy < -0.25f) {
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
}

/** Snow over the whole app. Doesn't catch touches; pauses when the app isn't on screen. */
@Composable
fun SnowfallOverlay(pileUp: Boolean, modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val view = LocalView.current
    val dp = LocalDensity.current.density
    val snow = remember { Snow(dp) }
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
        onDispose { sm?.unregisterListener(listener) }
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

    val edge = Color(0x664A6A8A)
    val pileTop = Color(0xFFFFFFFF)
    val pileBottom = Color(0xFFE3ECF5)
    Canvas(modifier.fillMaxSize().onSizeChanged { snow.resize(it.width.toFloat(), it.height.toFloat()) }) {
        if (frame < 0L) return@Canvas // reading it redraws every frame
        for (i in 0 until snow.n) {
            val c = Offset(snow.x[i], snow.y[i])
            // A faint outline so the snow shows on light backgrounds too.
            drawCircle(edge, snow.r[i] + 0.8f * dp, c)
            drawCircle(Color.White, snow.r[i], c)
        }
        val p = snow.pile
        if (p.isNotEmpty() && p.any { it > 0.5f }) {
            val path = Path()
            val h = size.height
            path.moveTo(0f, h)
            path.lineTo(0f, h - p[0])
            for (c in 1 until p.size) {
                val x0 = (c - 1) * snow.colW + snow.colW / 2
                val x1 = c * snow.colW + snow.colW / 2
                path.quadraticTo(x0, h - p[c - 1], (x0 + x1) / 2, h - (p[c - 1] + p[c]) / 2)
            }
            path.lineTo(size.width, h - p.last())
            path.lineTo(size.width, h)
            path.close()
            val top = h - (p.maxOrNull() ?: 0f)
            drawPath(path, Brush.verticalGradient(listOf(pileTop, pileBottom), startY = top, endY = h))
            drawPath(path, edge, style = Stroke(1.2f * dp))
        }
    }
}
