@file:OptIn(ExperimentalMaterial3ExpressiveApi::class)

package com.rigatoni534.pastaboard.ime

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BlurMaskFilter
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RadialGradient
import android.graphics.Shader
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.MaterialShapes
import androidx.compose.ui.graphics.toArgb
import androidx.core.graphics.ColorUtils
import androidx.graphics.shapes.RoundedPolygon
import androidx.graphics.shapes.toPath
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlin.math.PI
import kotlin.math.sin
import kotlin.random.Random

/** Ready-made keyboard backgrounds: nature scenes, and Material 3 Expressive shapes in your colors. */
enum class BackgroundPreset(val id: String, val label: String, val shapes: Boolean) {
    Mountains("mountains", "Mountains", false),
    Ocean("ocean", "Ocean", false),
    Forest("forest", "Forest", false),
    Meadow("meadow", "Meadow", false),
    Dunes("dunes", "Dunes", false),
    NightSky("night", "Night sky", false),
    Aurora("aurora", "Aurora", false),
    Confetti("confetti", "Confetti", true),
    Bloom("bloom", "Bloom", true),
    Cookies("cookies", "Cookies", true),
    Pebbles("pebbles", "Pebbles", true),
    Bubbles("bubbles", "Bubbles", true),
    ;

    companion object {
        fun byId(id: String) = entries.firstOrNull { it.id == id }
    }
}

/** The theme colors a shapes preset is painted in (ARGB ints, so drawing can happen off the UI thread). */
data class PresetPalette(
    val dark: Boolean,
    val surface: Int,
    val surfaceHigh: Int,
    val primary: Int,
    val secondary: Int,
    val tertiary: Int,
    val primaryContainer: Int,
    val secondaryContainer: Int,
    val tertiaryContainer: Int,
) {
    companion object {
        fun from(c: ColorScheme, dark: Boolean) = PresetPalette(
            dark = dark,
            surface = c.surfaceContainer.toArgb(),
            surfaceHigh = c.surfaceContainerHighest.toArgb(),
            primary = c.primary.toArgb(),
            secondary = c.secondary.toArgb(),
            tertiary = c.tertiary.toArgb(),
            primaryContainer = c.primaryContainer.toArgb(),
            secondaryContainer = c.secondaryContainer.toArgb(),
            tertiaryContainer = c.tertiaryContainer.toArgb(),
        )
    }
}

object BackgroundPresets {
    /** Full size, about the shape of a keyboard (wide); the crop editor frames it from there. */
    const val Width = 1600
    const val Height = 1100

    private val polygons: List<RoundedPolygon> by lazy {
        listOf(
            MaterialShapes.Cookie9Sided, MaterialShapes.Clover4Leaf, MaterialShapes.Sunny, MaterialShapes.SoftBurst,
            MaterialShapes.Flower, MaterialShapes.Cookie6Sided, MaterialShapes.Pentagon, MaterialShapes.Puffy,
            MaterialShapes.Cookie4Sided, MaterialShapes.Clover8Leaf, MaterialShapes.Ghostish, MaterialShapes.Pill,
            MaterialShapes.Heart, MaterialShapes.Gem, MaterialShapes.Burst, MaterialShapes.Slanted,
        )
    }

    /** Draws [preset] and stores it as the keyboard background. */
    suspend fun apply(context: Context, preset: BackgroundPreset, palette: PresetPalette): Boolean =
        withContext(Dispatchers.Default) {
            runCatching {
                val bmp = render(preset, palette, Width, Height)
                BackgroundImage.file(context).outputStream().use { bmp.compress(Bitmap.CompressFormat.JPEG, 92, it) }
                prefs(context).edit().putString(KeyPainted, stamp(preset, palette)).apply()
                true
            }.getOrDefault(false)
        }

    /**
     * True when the background was painted for other colors or another light/dark mode than
     * [palette], so it should be painted again to match the theme.
     */
    fun isStale(context: Context, preset: BackgroundPreset, palette: PresetPalette): Boolean =
        prefs(context).getString(KeyPainted, null) != stamp(preset, palette)

    private fun stamp(preset: BackgroundPreset, palette: PresetPalette): String =
        // Nature scenes only change between light and dark; shapes follow every theme color.
        if (preset.shapes) "${preset.id}:${palette.hashCode()}" else "${preset.id}:${palette.dark}"

    private const val KeyPainted = "painted"
    private fun prefs(context: Context) = context.applicationContext.getSharedPreferences("background_presets", Context.MODE_PRIVATE)

    fun render(preset: BackgroundPreset, palette: PresetPalette, w: Int, h: Int): Bitmap {
        val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        val s = Scene(c, w.toFloat(), h.toFloat(), Random(preset.ordinal * 31 + 7), palette)
        when (preset) {
            BackgroundPreset.Mountains -> s.mountains()
            BackgroundPreset.Ocean -> s.ocean()
            BackgroundPreset.Forest -> s.forest()
            BackgroundPreset.Meadow -> s.meadow()
            BackgroundPreset.Dunes -> s.dunes()
            BackgroundPreset.NightSky -> s.night()
            BackgroundPreset.Aurora -> s.aurora()
            BackgroundPreset.Confetti -> s.confetti(polygons)
            BackgroundPreset.Bloom -> s.bloom(polygons)
            BackgroundPreset.Cookies -> s.cookies()
            BackgroundPreset.Pebbles -> s.pebbles()
            BackgroundPreset.Bubbles -> s.bubbles()
        }
        return bmp
    }

    private class Scene(val c: Canvas, val w: Float, val h: Float, val r: Random, val p: PresetPalette) {
        val paint = Paint(Paint.ANTI_ALIAS_FLAG)
        val dark = p.dark

        private fun col(hex: Long) = hex.toInt()
        private fun mix(a: Int, b: Int, t: Float) = ColorUtils.blendARGB(a, b, t)
        private fun alpha(c: Int, a: Float) = ColorUtils.setAlphaComponent(c, (a * 255).toInt().coerceIn(0, 255))

        fun sky(top: Int, bottom: Int, until: Float = h) {
            paint.shader = LinearGradient(0f, 0f, 0f, until, top, bottom, Shader.TileMode.CLAMP)
            c.drawRect(0f, 0f, w, h, paint)
            paint.shader = null
        }

        fun glow(x: Float, y: Float, radius: Float, color: Int) {
            paint.shader = RadialGradient(x, y, radius, color, alpha(color, 0f), Shader.TileMode.CLAMP)
            c.drawCircle(x, y, radius, paint)
            paint.shader = null
        }

        /** A wavy horizon from a few random sine waves: mountains, hills, dunes, sea. */
        fun ridge(base: Float, amp: Float, waves: Int, color: Int, sharp: Boolean = false, topColor: Int? = null) {
            val phases = FloatArray(waves) { r.nextFloat() * 2 * PI.toFloat() }
            val freqs = FloatArray(waves) { (1 + it * 1.7f + r.nextFloat()) }
            val path = Path()
            path.moveTo(0f, h)
            var x = 0f
            var top = h
            while (x <= w + 8f) {
                var y = 0f
                for (i in 0 until waves) {
                    val v = sin(x / w * freqs[i] * 2 * PI.toFloat() + phases[i])
                    y += (if (sharp) 1f - kotlin.math.abs(v) * 2f else v) / (i + 1)
                }
                val yy = base - y * amp
                top = minOf(top, yy)
                path.lineTo(x, yy)
                x += 8f
            }
            path.lineTo(w, h)
            path.close()
            paint.shader = topColor?.let { LinearGradient(0f, top, 0f, h, it, color, Shader.TileMode.CLAMP) }
            paint.color = color
            c.drawPath(path, paint)
            paint.shader = null
        }

        fun stars(count: Int, maxY: Float) {
            repeat(count) {
                val a = 0.3f + r.nextFloat() * 0.7f
                paint.color = alpha(Color.WHITE, a)
                c.drawCircle(r.nextFloat() * w, r.nextFloat() * maxY, 1.2f + r.nextFloat() * 2.6f, paint)
            }
        }

        fun cloud(x: Float, y: Float, size: Float, color: Int) {
            paint.color = color
            paint.maskFilter = BlurMaskFilter(size * 0.08f, BlurMaskFilter.Blur.NORMAL)
            c.drawCircle(x, y, size * 0.5f, paint)
            c.drawCircle(x - size * 0.55f, y + size * 0.15f, size * 0.36f, paint)
            c.drawCircle(x + size * 0.6f, y + size * 0.12f, size * 0.4f, paint)
            c.drawRoundRect(x - size * 0.9f, y + size * 0.05f, x + size, y + size * 0.5f, size * 0.25f, size * 0.25f, paint)
            paint.maskFilter = null
        }

        fun mountains() {
            if (dark) sky(col(0xFF1B2140), col(0xFF6A4C7A)) else sky(col(0xFFFFC9A8), col(0xFFFFEBD6))
            glow(w * 0.7f, h * 0.38f, h * 0.5f, if (dark) col(0x55FFE7C2) else col(0xAAFFF4D6))
            paint.color = if (dark) col(0xFFF5EBD8) else col(0xFFFFF7E5)
            c.drawCircle(w * 0.7f, h * 0.38f, h * 0.08f, paint)
            val layers = if (dark) listOf(0xFF5B4570, 0xFF3F3358, 0xFF2A2442, 0xFF181628)
            else listOf(0xFFE7A9A0, 0xFFB98593, 0xFF7E6584, 0xFF4B4466)
            layers.forEachIndexed { i, cl -> ridge(h * (0.45f + i * 0.13f), h * (0.2f - i * 0.03f), 4, col(cl), sharp = i < 2) }
        }

        fun ocean() {
            if (dark) sky(col(0xFF0B1A33), col(0xFF23466B), h * 0.5f) else sky(col(0xFF8FD3F4), col(0xFFE8F7FF), h * 0.5f)
            if (dark) stars(70, h * 0.4f)
            glow(w * 0.25f, h * 0.32f, h * 0.35f, if (dark) col(0x66CFE6FF) else col(0x99FFFFFF))
            if (!dark) {
                cloud(w * 0.62f, h * 0.18f, h * 0.16f, col(0xE6FFFFFF))
                cloud(w * 0.18f, h * 0.12f, h * 0.1f, col(0xCCFFFFFF))
            }
            val waves = if (dark) listOf(0xFF1D3F63, 0xFF183556, 0xFF122A47, 0xFF0C1F36, 0xFF081628)
            else listOf(0xFF4FB3D9, 0xFF2E95C4, 0xFF1F7AAD, 0xFF145F8D, 0xFF0C476D)
            waves.forEachIndexed { i, cl ->
                val base = h * (0.5f + i * 0.11f)
                ridge(base, h * 0.025f, 3, col(cl))
                // A line of foam on each wave.
                paint.style = Paint.Style.STROKE
                paint.strokeWidth = 3f
                paint.color = alpha(Color.WHITE, if (dark) 0.12f else 0.35f)
                val path = Path()
                var x = 0f
                val ph = r.nextFloat() * 6f
                path.moveTo(0f, base)
                while (x <= w) {
                    path.lineTo(x, base + sin(x / w * 9f + ph) * h * 0.012f - h * 0.01f)
                    x += 10f
                }
                c.drawPath(path, paint)
                paint.style = Paint.Style.FILL
            }
        }

        private fun pine(x: Float, baseY: Float, height: Float, color: Int) {
            paint.color = color
            val width = height * 0.42f
            for (tier in 0 until 4) {
                val ty = baseY - height * (tier * 0.22f)
                val tw = width * (1f - tier * 0.2f)
                val path = Path()
                path.moveTo(x - tw / 2, ty)
                path.lineTo(x + tw / 2, ty)
                path.lineTo(x, ty - height * 0.38f)
                path.close()
                c.drawPath(path, paint)
            }
            c.drawRect(x - width * 0.05f, baseY, x + width * 0.05f, baseY + height * 0.08f, paint)
        }

        fun forest() {
            if (dark) sky(col(0xFF101E1C), col(0xFF35514A)) else sky(col(0xFFCFE6D8), col(0xFFF4F1E3))
            glow(w * 0.5f, h * 0.3f, h * 0.6f, if (dark) col(0x3384B8A0) else col(0x88FFFFFF))
            val layers = if (dark) listOf(0xFF2D463F, 0xFF22382F, 0xFF172A23, 0xFF0C1B16)
            else listOf(0xFF9CC2AE, 0xFF6E9D86, 0xFF477A63, 0xFF2A5442)
            layers.forEachIndexed { i, cl ->
                val baseY = h * (0.52f + i * 0.14f)
                ridge(baseY + h * 0.03f, h * 0.02f, 2, col(cl))
                val n = 14 + i * 4
                repeat(n) { k ->
                    val x = (k + r.nextFloat() * 0.8f) * w / n
                    pine(x, baseY + r.nextFloat() * h * 0.03f, h * (0.16f + i * 0.05f) * (0.75f + r.nextFloat() * 0.5f), col(cl))
                }
                // Mist between the rows.
                paint.shader = LinearGradient(0f, baseY - h * 0.05f, 0f, baseY + h * 0.08f,
                    alpha(if (dark) col(0xFF35514A) else Color.WHITE, 0f), alpha(if (dark) col(0xFF35514A) else Color.WHITE, 0.25f), Shader.TileMode.CLAMP)
                c.drawRect(0f, baseY - h * 0.05f, w, baseY + h * 0.08f, paint)
                paint.shader = null
            }
        }

        fun meadow() {
            if (dark) sky(col(0xFF16213F), col(0xFF3B4C7A)) else sky(col(0xFF7EC8F2), col(0xFFDDF2FF))
            if (dark) {
                stars(90, h * 0.5f)
                paint.color = col(0xFFF3EEDC)
                c.drawCircle(w * 0.8f, h * 0.2f, h * 0.06f, paint)
            } else {
                glow(w * 0.82f, h * 0.16f, h * 0.3f, col(0xAAFFF6C9))
                paint.color = col(0xFFFFF2B3)
                c.drawCircle(w * 0.82f, h * 0.16f, h * 0.07f, paint)
                cloud(w * 0.3f, h * 0.2f, h * 0.14f, col(0xF0FFFFFF))
                cloud(w * 0.58f, h * 0.3f, h * 0.09f, col(0xD9FFFFFF))
            }
            val hills = if (dark) listOf(0xFF2C4A3A, 0xFF22402F, 0xFF173323) else listOf(0xFF9BD48A, 0xFF6FBE5E, 0xFF4CA243)
            hills.forEachIndexed { i, cl -> ridge(h * (0.55f + i * 0.14f), h * 0.07f, 2, col(cl)) }
            // Little flowers in the front hill.
            val flowers = if (dark) listOf(0xFF8C7BB8, 0xFFB7A5D6, 0xFF6F8FC4) else listOf(0xFFFFFFFF, 0xFFFFD54F, 0xFFF48FB1, 0xFFCE93D8)
            repeat(140) {
                val x = r.nextFloat() * w
                val y = h * (0.86f + r.nextFloat() * 0.14f)
                paint.color = col(flowers[r.nextInt(flowers.size)])
                c.drawCircle(x, y, 3f + r.nextFloat() * 4f, paint)
            }
        }

        fun dunes() {
            if (dark) sky(col(0xFF221A3A), col(0xFF7A4A5E)) else sky(col(0xFFFFB38A), col(0xFFFFE3B8))
            glow(w * 0.3f, h * 0.45f, h * 0.45f, if (dark) col(0x55FFC8A0) else col(0xAAFFF1C2))
            paint.color = if (dark) col(0xFFF6D9B8) else col(0xFFFFF4D2)
            c.drawCircle(w * 0.3f, h * 0.45f, h * 0.09f, paint)
            val layers = if (dark) listOf(0xFF8A5A5E, 0xFF6E4552, 0xFF523446, 0xFF3A2539)
            else listOf(0xFFF2B27A, 0xFFE09A5F, 0xFFC97F48, 0xFFA86436)
            layers.forEachIndexed { i, cl ->
                ridge(h * (0.55f + i * 0.12f), h * 0.06f, 2, col(cl), topColor = mix(col(cl), Color.WHITE, if (dark) 0.08f else 0.25f))
            }
        }

        fun night() {
            sky(col(0xFF070B1F), col(0xFF26305C))
            stars(260, h * 0.8f)
            // A few bright ones with a soft glow.
            repeat(12) { glow(r.nextFloat() * w, r.nextFloat() * h * 0.6f, 14f, col(0xAAFFFFFF)) }
            // Crescent moon.
            glow(w * 0.75f, h * 0.22f, h * 0.22f, col(0x44DDE6FF))
            paint.color = col(0xFFF4F0DC)
            c.drawCircle(w * 0.75f, h * 0.22f, h * 0.075f, paint)
            paint.color = col(0xFF0C1230)
            c.drawCircle(w * 0.75f + h * 0.03f, h * 0.22f - h * 0.02f, h * 0.068f, paint)
            ridge(h * 0.82f, h * 0.06f, 3, col(0xFF0B0F24))
            ridge(h * 0.92f, h * 0.04f, 2, col(0xFF05070F))
        }

        fun aurora() {
            sky(col(0xFF040B1A), col(0xFF0E2638))
            stars(160, h * 0.7f)
            val bands = listOf(0xFF3DF5A8, 0xFF39C6F0, 0xFF9B6BFF)
            paint.maskFilter = BlurMaskFilter(h * 0.04f, BlurMaskFilter.Blur.NORMAL)
            bands.forEachIndexed { i, cl ->
                val baseY = h * (0.25f + i * 0.09f)
                val ph = r.nextFloat() * 6f
                var x = -20f
                while (x <= w + 20f) {
                    val y = baseY + sin(x / w * 5f + ph) * h * 0.08f + sin(x / w * 13f + ph * 2) * h * 0.02f
                    val tall = h * (0.18f + 0.1f * sin(x / w * 7f + ph * 3))
                    paint.shader = LinearGradient(x, y - tall, x, y, alpha(col(cl), 0f), alpha(col(cl), 0.35f), Shader.TileMode.CLAMP)
                    c.drawRect(x, y - tall, x + 26f, y, paint)
                    x += 18f
                }
            }
            paint.shader = null
            paint.maskFilter = null
            ridge(h * 0.78f, h * 0.1f, 4, col(0xFF0D1C26), sharp = true, topColor = col(0xFFB9D6E8))
            ridge(h * 0.9f, h * 0.04f, 2, col(0xFF060E14))
        }

        // ---- Material shapes, in your theme colors ----------------------------------------------

        private val shapeColors = listOf(p.primaryContainer, p.secondaryContainer, p.tertiaryContainer, p.primary, p.tertiary, p.secondary)

        private fun shapePath(poly: RoundedPolygon, x: Float, y: Float, size: Float, degrees: Float): Path {
            val path = poly.toPath()
            val m = Matrix()
            m.setScale(size, size)
            m.postTranslate(x - size / 2, y - size / 2)
            m.postRotate(degrees, x, y)
            path.transform(m)
            return path
        }

        private fun shape(poly: RoundedPolygon, x: Float, y: Float, size: Float, degrees: Float, color: Int) {
            paint.color = color
            c.drawPath(shapePath(poly, x, y, size, degrees), paint)
        }

        private fun backdrop() {
            sky(mix(p.surface, p.primaryContainer, 0.15f), mix(p.surface, p.tertiaryContainer, 0.25f))
        }

        fun confetti(polys: List<RoundedPolygon>) {
            backdrop()
            // Jittered grid, so the pieces spread out evenly but don't look tiled.
            val cols = 11
            val rows = 8
            for (row in 0 until rows) for (colI in 0 until cols) {
                val x = (colI + 0.2f + r.nextFloat() * 0.6f) * w / cols
                val y = (row + 0.2f + r.nextFloat() * 0.6f) * h / rows
                val size = h * (0.05f + r.nextFloat() * 0.06f)
                val cl = shapeColors[r.nextInt(shapeColors.size)]
                shape(polys[r.nextInt(polys.size)], x, y, size, r.nextFloat() * 360f, alpha(cl, 0.85f))
            }
        }

        fun bloom(polys: List<RoundedPolygon>) {
            backdrop()
            val big = listOf(MaterialShapes.Flower, MaterialShapes.Cookie9Sided, MaterialShapes.Sunny, MaterialShapes.SoftBurst, MaterialShapes.Clover4Leaf, MaterialShapes.Cookie12Sided)
            val spots = listOf(0.1f to 0.15f, 0.85f to 0.2f, 0.45f to 0.55f, 0.15f to 0.9f, 0.8f to 0.85f, 0.55f to 0.05f)
            spots.forEachIndexed { i, (fx, fy) ->
                val size = h * (0.55f + r.nextFloat() * 0.35f)
                val cl = shapeColors[i % 3]
                shape(big[i % big.size], fx * w, fy * h, size, r.nextFloat() * 360f, alpha(cl, 0.75f))
            }
            // Small accents on top.
            repeat(10) {
                shape(polys[r.nextInt(polys.size)], r.nextFloat() * w, r.nextFloat() * h, h * 0.05f, r.nextFloat() * 360f, alpha(shapeColors[3 + r.nextInt(3)], 0.6f))
            }
        }

        fun cookies() {
            sky(p.surface, mix(p.surface, p.secondaryContainer, 0.3f))
            val size = h / 5.2f
            val gap = size * 1.12f
            var row = 0
            var y = -gap / 2
            while (y < h + gap) {
                var x = if (row % 2 == 0) -gap / 2 else 0f
                var colI = 0
                while (x < w + gap) {
                    val poly = if ((row + colI) % 3 == 0) MaterialShapes.Cookie9Sided else if ((row + colI) % 3 == 1) MaterialShapes.Cookie4Sided else MaterialShapes.Cookie6Sided
                    val cl = shapeColors[(row + colI) % 3]
                    shape(poly, x, y, size, (row * 17 + colI * 23).toFloat(), alpha(cl, 0.8f))
                    x += gap
                    colI++
                }
                y += gap * 0.87f
                row++
            }
        }

        fun pebbles() {
            sky(mix(p.surface, p.primaryContainer, 0.1f), p.surface)
            val soft = listOf(MaterialShapes.Puffy, MaterialShapes.Clover4Leaf, MaterialShapes.Pentagon, MaterialShapes.Cookie4Sided, MaterialShapes.Ghostish, MaterialShapes.Pill)
            repeat(42) {
                val size = h * (0.08f + r.nextFloat() * 0.16f)
                val cl = shapeColors[r.nextInt(3)]
                paint.maskFilter = BlurMaskFilter(size * 0.06f, BlurMaskFilter.Blur.NORMAL)
                shape(soft[r.nextInt(soft.size)], r.nextFloat() * w, r.nextFloat() * h, size, r.nextFloat() * 360f, alpha(cl, 0.7f))
                paint.maskFilter = null
            }
        }

        fun bubbles() {
            backdrop()
            repeat(36) {
                val rad = h * (0.03f + r.nextFloat() * 0.12f)
                val x = r.nextFloat() * w
                val y = r.nextFloat() * h
                val cl = shapeColors[r.nextInt(shapeColors.size)]
                paint.shader = RadialGradient(x - rad * 0.3f, y - rad * 0.3f, rad * 1.2f, alpha(mix(cl, Color.WHITE, 0.4f), 0.9f), alpha(cl, 0.55f), Shader.TileMode.CLAMP)
                c.drawCircle(x, y, rad, paint)
                paint.shader = null
                paint.color = alpha(Color.WHITE, 0.5f)
                c.drawCircle(x - rad * 0.35f, y - rad * 0.35f, rad * 0.16f, paint)
            }
        }
    }
}
