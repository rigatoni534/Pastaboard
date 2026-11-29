@file:OptIn(ExperimentalMaterial3ExpressiveApi::class)

package com.rigatoni534.pastaboard.home

import android.graphics.Matrix
import androidx.compose.foundation.Canvas
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.MaterialShapes
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.asComposePath
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.translate
import androidx.graphics.shapes.toPath
import com.rigatoni534.pastaboard.ui.theme.LocalUltraExpressive
import com.rigatoni534.pastaboard.ui.theme.LocalUltraMax
import kotlin.random.Random

/** One floating shape: where it is, where it's heading, how it spins. Positions are 0..1 of the screen. */
private class Floater(
    var x: Float,
    var y: Float,
    var vx: Float,
    var vy: Float,
    var angle: Float,
    val spin: Float,
    val sizeDp: Float,
    val shapeIndex: Int,
    val colorIndex: Int,
)

private val Polygons = listOf(
    MaterialShapes.Cookie9Sided, MaterialShapes.Clover4Leaf, MaterialShapes.Sunny, MaterialShapes.SoftBurst,
    MaterialShapes.Flower, MaterialShapes.Cookie6Sided, MaterialShapes.Pentagon, MaterialShapes.Puffy,
)

/**
 * Home's background: Material Expressive shapes drifting around, bouncing off the edges and
 * slowly spinning. Faster and wilder with Ultra Expressive.
 */
@Composable
fun BouncingShapes(modifier: Modifier = Modifier) {
    val ultra = LocalUltraExpressive.current
    val max = LocalUltraMax.current
    val speed = if (max) 3.5f else if (ultra) 1.8f else 1f
    val colors = MaterialTheme.colorScheme
    val palette = listOf(colors.primaryContainer, colors.tertiaryContainer, colors.secondaryContainer)
    val paths = remember { Polygons.map { it.toPath() } }
    val floaters = remember {
        val r = Random(7)
        List(7) { i ->
            Floater(
                x = r.nextFloat(), y = r.nextFloat(),
                vx = (r.nextFloat() - 0.5f) * 0.06f, vy = (r.nextFloat() - 0.5f) * 0.05f,
                angle = r.nextFloat() * 360f, spin = (r.nextFloat() - 0.5f) * 24f,
                sizeDp = 90f + r.nextFloat() * 110f, shapeIndex = i % Polygons.size, colorIndex = i % 3,
            )
        }
    }
    var frame by remember { mutableLongStateOf(0L) }
    LaunchedEffect(speed) {
        var last = 0L
        while (true) {
            withFrameNanos { now ->
                val dt = if (last == 0L) 0f else ((now - last) / 1e9f).coerceAtMost(0.05f) * speed
                last = now
                floaters.forEach { f ->
                    f.x += f.vx * dt
                    f.y += f.vy * dt
                    if (f.x < 0f || f.x > 1f) { f.vx = -f.vx; f.x = f.x.coerceIn(0f, 1f) }
                    if (f.y < 0f || f.y > 1f) { f.vy = -f.vy; f.y = f.y.coerceIn(0f, 1f) }
                    f.angle += f.spin * dt
                }
                frame = now
            }
        }
    }

    val matrix = remember { Matrix() }
    Canvas(modifier) {
        // Reading the frame clock makes this redraw every frame; nothing to draw before the first one.
        if (frame == 0L) return@Canvas
        floaters.forEach { f ->
            val sizePx = f.sizeDp * density
            val path = android.graphics.Path(paths[f.shapeIndex])
            matrix.setScale(sizePx, sizePx)
            path.transform(matrix)
            val center = Offset(f.x * size.width, f.y * size.height)
            translate(center.x - sizePx / 2, center.y - sizePx / 2) {
                rotate(f.angle, pivot = Offset(sizePx / 2, sizePx / 2)) {
                    drawPath(path.asComposePath(), palette[f.colorIndex].copy(alpha = 0.55f))
                }
            }
        }
    }
}
