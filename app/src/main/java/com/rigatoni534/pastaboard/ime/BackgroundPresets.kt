@file:OptIn(ExperimentalMaterial3ExpressiveApi::class)

package com.rigatoni534.pastaboard.ime

import android.content.Context
import android.graphics.Bitmap
import com.rigatoni534.pastaboard.home.ShapeMotion
import android.graphics.BitmapFactory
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
import kotlin.random.Random

/**
 * Ready-made keyboard backgrounds: real nature photos (public domain, see assets/backgrounds/CREDITS.md),
 * and Material 3 Expressive shapes in your colors.
 */
enum class BackgroundPreset(
    val id: String,
    val label: String,
    val shapes: Boolean,
    val credit: String? = null,
    /** Set for the Expressives: shapes that move live behind the keys. */
    val motion: ShapeMotion? = null,
) {
    Mountains("mountains", "Mountains", false, "Glacier National Park (NPS)"),
    Ocean("ocean", "Ocean", false, "Olympic National Park (NPS)"),
    Forest("forest", "Forest", false, "Olympic National Park (NPS)"),
    Meadow("meadow", "Meadow", false, "Mount Rainier National Park (NPS)"),
    Dunes("dunes", "Dunes", false, "NPS"),
    NightSky("night", "Night sky", false, "Joshua Tree National Park (NPS)"),
    Aurora("aurora", "Aurora", false, "R. & R. Primmer, USFWS"),
    // The Expressives: the only backgrounds that move.
    ExpFloat("float", "Float", true, motion = ShapeMotion.Float),
    ExpBounce("bounce", "Bounce", true, motion = ShapeMotion.Bounce),
    ExpSpin("spin", "Spin", true, motion = ShapeMotion.Spin),
    ExpReact("react", "React", true, motion = ShapeMotion.React),
    Confetti("confetti", "Confetti", true),
    Bloom("bloom", "Bloom", true),
    Cookies("cookies", "Cookies", true),
    Pebbles("pebbles", "Pebbles", true),
    Bubbles("bubbles", "Bubbles", true),
    ;

    /** Drawn live behind the keys instead of as a still picture. */
    val animated: Boolean get() = motion != null

    /** The photo in the app's assets, for nature presets. */
    val photo: String? get() = if (shapes) null else "backgrounds/$id.jpg"

    companion object {
        // "expressive" is what Float used to be called.
        fun byId(id: String) = entries.firstOrNull { it.id == id } ?: if (id == "expressive") ExpFloat else null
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
                val bmp = render(context, preset, palette, Width, Height)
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
        // Photos never change; shapes follow every theme color.
        if (preset.shapes) "${preset.id}:${palette.hashCode()}" else "${preset.id}:photo"

    private const val KeyPainted = "painted"
    private fun prefs(context: Context) = context.applicationContext.getSharedPreferences("background_presets", Context.MODE_PRIVATE)

    /** [preset] at [w] x [h]: the photo cropped to fill it, or the shapes drawn in [palette]. */
    fun render(context: Context, preset: BackgroundPreset, palette: PresetPalette, w: Int, h: Int): Bitmap {
        preset.photo?.let { return photo(context, it, w, h) }
        val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        val s = Scene(c, w.toFloat(), h.toFloat(), Random(preset.ordinal * 31 + 7), palette)
        when (preset) {
            BackgroundPreset.Mountains, BackgroundPreset.Ocean, BackgroundPreset.Forest, BackgroundPreset.Meadow,
            BackgroundPreset.Dunes, BackgroundPreset.NightSky, BackgroundPreset.Aurora -> Unit
            BackgroundPreset.ExpFloat -> s.expressive(polygons, 0f)
            BackgroundPreset.ExpBounce -> s.expressive(polygons, 1f)
            BackgroundPreset.ExpSpin -> s.expressive(polygons, 0f)
            BackgroundPreset.ExpReact -> s.expressive(polygons, 0f)
            BackgroundPreset.Confetti -> s.confetti(polygons)
            BackgroundPreset.Bloom -> s.bloom(polygons)
            BackgroundPreset.Cookies -> s.cookies()
            BackgroundPreset.Pebbles -> s.pebbles()
            BackgroundPreset.Bubbles -> s.bubbles()
        }
        return bmp
    }

    /** Loads a photo from the assets, scaled down (decoded small for thumbnails) and center-cropped to [w] x [h]. */
    private fun photo(context: Context, asset: String, w: Int, h: Int): Bitmap {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        context.assets.open(asset).use { BitmapFactory.decodeStream(it, null, bounds) }
        var sample = 1
        while (bounds.outWidth / (sample * 2) >= w && bounds.outHeight / (sample * 2) >= h) sample *= 2
        val src = context.assets.open(asset).use {
            BitmapFactory.decodeStream(it, null, BitmapFactory.Options().apply { inSampleSize = sample })
        } ?: error("Couldn't read $asset")
        val scale = maxOf(w.toFloat() / src.width, h.toFloat() / src.height)
        val out = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val m = Matrix().apply {
            setScale(scale, scale)
            postTranslate((w - src.width * scale) / 2f, (h - src.height * scale) / 2f)
        }
        Canvas(out).drawBitmap(src, m, Paint(Paint.FILTER_BITMAP_FLAG or Paint.ANTI_ALIAS_FLAG))
        src.recycle()
        return out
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

        /** A still of the Expressive background: what it looks like mid-bounce (for its thumbnail). */
        fun expressive(polys: List<RoundedPolygon>, floorBias: Float) {
            backdrop()
            val big = listOf(MaterialShapes.Cookie9Sided, MaterialShapes.Clover4Leaf, MaterialShapes.Sunny, MaterialShapes.SoftBurst, MaterialShapes.Flower, MaterialShapes.Puffy)
            val spots = listOf(0.15f to 0.25f, 0.5f to 0.7f, 0.85f to 0.3f, 0.3f to 0.85f, 0.7f to 0.05f, 0.95f to 0.85f)
            // Bounce rests on the floor: its shapes sit low, a couple mid-hop.
            fun fy(y: Float) = if (floorBias > 0f) 0.55f + y * 0.45f else y
            spots.forEachIndexed { i, (fx, y) ->
                shape(big[i], fx * w, fy(y) * h, h * (0.32f + r.nextFloat() * 0.25f), r.nextFloat() * 360f, alpha(shapeColors[i % 3], 0.55f))
            }
            repeat(4) {
                shape(polys[r.nextInt(polys.size)], r.nextFloat() * w, fy(r.nextFloat()) * h, h * 0.1f, r.nextFloat() * 360f, alpha(shapeColors[3 + it % 2], 0.5f))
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
