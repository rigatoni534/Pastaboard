package com.rigatoni534.pastaboard.ime

import com.rigatoni534.pastaboard.ui.liquidGlass
import androidx.compose.foundation.shape.CircleShape

import android.content.Context
import android.graphics.Bitmap
import com.rigatoni534.pastaboard.home.ExpressiveConfig
import com.rigatoni534.pastaboard.home.ShapeMotion
import com.rigatoni534.pastaboard.home.expressiveConfig
import android.graphics.BitmapFactory
import android.net.Uri
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.addOutline
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.unit.dp
import androidx.compose.ui.graphics.Path
import androidx.compose.material3.MaterialTheme
import androidx.compose.foundation.background
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.toSize
import com.rigatoni534.pastaboard.settings.KeyboardSettings
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import kotlin.math.max
import kotlin.math.roundToInt

const val MaxBackdropZoom = 5f

/** Where the backdrop is drawn, so keys can line their frosted glass up with the picture behind them. */
class BackdropArea {
    var coords: LayoutCoordinates? by mutableStateOf(null)
}

/** A picture behind the keys, how it's framed, how much it's toned down, and how keys sit over it. */
@Stable
class KeyboardBackdrop(
    val image: ImageBitmap,
    /** Small blurred copy for frosted keys, or null when blur is off. */
    val blurred: ImageBitmap?,
    val dim: Float,
    val keyOpacity: Float,
    val zoom: Float,
    val centerX: Float,
    val centerY: Float,
    val area: BackdropArea,
    /** An Expressive background: shapes move live behind the keys instead of [image] being shown. */
    val motion: ShapeMotion? = null,
    val expressive: ExpressiveConfig = ExpressiveConfig(),
) {
    val live: Boolean get() = motion != null

    fun crop(areaW: Float, areaH: Float): Rect =
        backdropCrop(image.width, image.height, areaW, areaH, zoom, centerX, centerY)
}

val LocalKeyboardBackdrop = compositionLocalOf<KeyboardBackdrop?> { null }

/**
 * The part of an [imgW]×[imgH] image (as 0..1 fractions) that fills an [areaW]×[areaH] area at
 * [zoom], centered as close to ([cx], [cy]) as the image's edges allow.
 */
fun backdropCrop(imgW: Int, imgH: Int, areaW: Float, areaH: Float, zoom: Float, cx: Float, cy: Float): Rect {
    if (areaW <= 0f || areaH <= 0f || imgW <= 0 || imgH <= 0) return Rect(0f, 0f, 1f, 1f)
    val scale = max(areaW / imgW, areaH / imgH) * zoom.coerceIn(1f, MaxBackdropZoom)
    val w = (areaW / scale / imgW).coerceAtMost(1f)
    val h = (areaH / scale / imgH).coerceAtMost(1f)
    val x = cx.coerceIn(w / 2, 1 - w / 2)
    val y = cy.coerceIn(h / 2, 1 - h / 2)
    return Rect(x - w / 2, y - h / 2, x + w / 2, y + h / 2)
}

/**
 * Draws [img] so its [crop] fills an area of [areaSize]; [offset] is where this draw scope sits
 * inside that area (keys use it to show just the bit behind them).
 */
fun DrawScope.drawBackdropImage(img: ImageBitmap, crop: Rect, areaSize: Size, offset: Offset = Offset.Zero, alpha: Float = 1f) {
    val fullW = areaSize.width / crop.width
    val fullH = areaSize.height / crop.height
    drawImage(
        img,
        srcOffset = IntOffset.Zero,
        srcSize = IntSize(img.width, img.height),
        dstOffset = IntOffset((-crop.left * fullW - offset.x).roundToInt(), (-crop.top * fullH - offset.y).roundToInt()),
        dstSize = IntSize(fullW.roundToInt().coerceAtLeast(1), fullH.roundToInt().coerceAtLeast(1)),
        alpha = alpha,
        filterQuality = FilterQuality.High,
    )
}

/** The background image, copied (and shrunk) into the app's private storage. */
object BackgroundImage {
    private const val MaxSide = 1600

    fun file(context: Context) = File(context.applicationContext.filesDir, "keyboard_background.jpg")

    /** Copies the picked image in. Returns false if it couldn't be read. */
    suspend fun save(context: Context, uri: Uri): Boolean = withContext(Dispatchers.IO) {
        runCatching {
            val resolver = context.contentResolver
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            resolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, bounds) }
            var sample = 1
            while (max(bounds.outWidth, bounds.outHeight) / (sample * 2) >= MaxSide) sample *= 2
            val bitmap = resolver.openInputStream(uri)?.use {
                BitmapFactory.decodeStream(it, null, BitmapFactory.Options().apply { inSampleSize = sample })
            } ?: return@runCatching false
            val longest = max(bitmap.width, bitmap.height)
            val scaled = if (longest > MaxSide) {
                val f = MaxSide.toFloat() / longest
                Bitmap.createScaledBitmap(bitmap, (bitmap.width * f).roundToInt(), (bitmap.height * f).roundToInt(), true)
            } else {
                bitmap
            }
            file(context).outputStream().use { scaled.compress(Bitmap.CompressFormat.JPEG, 90, it) }
            true
        }.getOrDefault(false)
    }

    fun clear(context: Context) {
        file(context).delete()
    }

    fun load(context: Context): ImageBitmap? =
        runCatching { BitmapFactory.decodeFile(file(context).path)?.asImageBitmap() }.getOrNull()
}

/**
 * A tiny, heavily blurred copy of [src]. Scaled back up with filtering it reads as frosted glass,
 * and it's cheap enough to draw under every key. More [amount] = smaller copy = more blur.
 */
internal fun blurBitmap(src: Bitmap, amount: Float): Bitmap {
    val a = amount.coerceIn(0.05f, 1f)
    val longest = (200 - 170 * a).roundToInt()
    val f = longest.toFloat() / max(src.width, src.height)
    val w = max(1, (src.width * f).roundToInt())
    val h = max(1, (src.height * f).roundToInt())
    val small = Bitmap.createScaledBitmap(src, w, h, true)
    val px = IntArray(w * h)
    small.getPixels(px, 0, w, 0, 0, w, h)
    val tmp = IntArray(px.size)
    repeat(3) {
        boxPass(px, tmp, w, h, 2, horizontal = true)
        boxPass(tmp, px, w, h, 2, horizontal = false)
    }
    return Bitmap.createBitmap(px, w, h, Bitmap.Config.ARGB_8888)
}

private fun boxPass(src: IntArray, dst: IntArray, w: Int, h: Int, r: Int, horizontal: Boolean) {
    val lines = if (horizontal) h else w
    val len = if (horizontal) w else h
    val n = 2 * r + 1
    for (line in 0 until lines) {
        for (i in 0 until len) {
            var a = 0
            var red = 0
            var g = 0
            var b = 0
            for (k in -r..r) {
                val j = (i + k).coerceIn(0, len - 1)
                val p = if (horizontal) src[line * w + j] else src[j * w + line]
                a += p ushr 24
                red += (p shr 16) and 0xFF
                g += (p shr 8) and 0xFF
                b += p and 0xFF
            }
            val idx = if (horizontal) line * w + i else i * w + line
            dst[idx] = ((a / n) shl 24) or ((red / n) shl 16) or ((g / n) shl 8) or (b / n)
        }
    }
}

/** Loads the background image when one is set (reloads whenever a new one is picked). */
@Composable
fun rememberKeyboardBackdrop(settings: KeyboardSettings): KeyboardBackdrop? {
    val context = LocalContext.current
    val image by produceState<ImageBitmap?>(null, settings.backgroundImage) {
        value = if (settings.backgroundImage == 0L) null else withContext(Dispatchers.IO) { BackgroundImage.load(context) }
    }
    val img = image
    val motion = BackgroundPreset.byId(settings.backgroundPreset)?.motion
    val live = motion != null
    val expressive = if (motion != null) settings.expressiveConfig(motion) else ExpressiveConfig()
    // Frosted keys would show a still copy of moving shapes, so animated backgrounds skip it.
    val blurAmount = if (live) 0f else settings.keyBlur
    val blurred by produceState<ImageBitmap?>(null, img, blurAmount) {
        value = if (img == null || blurAmount <= 0.01f) null
        else withContext(Dispatchers.Default) { runCatching { blurBitmap(img.asAndroidBitmap(), blurAmount).asImageBitmap() }.getOrNull() }
    }
    val area = remember { BackdropArea() }
    if (img == null) return null
    val dim = settings.backgroundDim.coerceIn(0f, 0.9f)
    val opacity = settings.keyOpacity.coerceIn(0.3f, 1f)
    return remember(img, blurred, dim, opacity, settings.backgroundZoom, settings.backgroundX, settings.backgroundY, motion, expressive) {
        KeyboardBackdrop(img, blurred, dim, opacity, settings.backgroundZoom, settings.backgroundX, settings.backgroundY, area, motion, expressive)
    }
}

/** Draws [backdrop] framed as set, then a [scrim] wash on top so keys stay readable. */
fun Modifier.keyboardBackdrop(backdrop: KeyboardBackdrop?, scrim: Color): Modifier {
    if (backdrop == null) return this
    return onGloballyPositioned { backdrop.area.coords = it }
        .drawBehind {
            if (!backdrop.live) clipRect { drawBackdropImage(backdrop.image, backdrop.crop(size.width, size.height), size) }
            drawRect(scrim.copy(alpha = backdrop.dim))
        }
}

/**
 * Frosted glass: the blurred picture that sits right behind this element. [alpha] fades it (for
 * surfaces whose color animates in), and [shape] clips it when the element is not already clipped.
 */
@Composable
fun Modifier.keyGlass(backdrop: KeyboardBackdrop?, scrim: Color, alpha: Float = 1f, shape: Shape? = null): Modifier {
    val blurred = backdrop?.blurred ?: return this
    val pos = remember { mutableStateOf<Offset?>(null) }
    return onGloballyPositioned { c ->
        val area = backdrop.area.coords
        pos.value = if (area != null && area.isAttached && c.isAttached) area.localPositionOf(c, Offset.Zero) else null
    }.drawBehind {
        if (alpha <= 0.01f) return@drawBehind
        val o = pos.value ?: return@drawBehind
        val area = backdrop.area.coords?.takeIf { it.isAttached } ?: return@drawBehind
        val areaSize = area.size.toSize()
        val draw: DrawScope.() -> Unit = {
            drawBackdropImage(blurred, backdrop.crop(areaSize.width, areaSize.height), areaSize, o, alpha)
            drawRect(scrim.copy(alpha = backdrop.dim * alpha))
        }
        if (shape == null) {
            draw()
        } else {
            val path = Path().apply { addOutline(shape.createOutline(size, layoutDirection, this@drawBehind)) }
            clipPath(path) { draw() }
        }
    }
}

/** The keyboard's own background color, which the glass is toned toward. */
@Composable
private fun glassScrim(): Color =
    LocalStyleSheet.current.color("keyboard.background") ?: MaterialTheme.colorScheme.surfaceContainer

/**
 * Background for any keyboard surface (chips, tiles, pills, buttons). Over a background image it
 * turns to frosted glass when key blur is on and lets the picture through at the key opacity;
 * otherwise it is a plain [color] background. Use after clipping to the surface's shape.
 */
@Composable
fun Modifier.frosted(color: Color, shape: Shape = CircleShape): Modifier {
    // Liquid glass: anything with a color turns to glass, tinted with it.
    if (com.rigatoni534.pastaboard.ui.liquidGlassOn) {
        return if (color.alpha <= 0.01f) this
        else liquidGlass(shape, color, tintAlpha = 0.45f, blur = 2.dp, refraction = 8.dp)
    }
    val backdrop = LocalKeyboardBackdrop.current ?: return background(color)
    return keyGlass(backdrop, glassScrim(), color.alpha).background(color.copy(alpha = color.alpha * backdrop.keyOpacity))
}

/** For a Surface: glass behind it, clipped to its [shape] so its shadow stays. */
@Composable
fun Modifier.frostedBehind(shape: Shape): Modifier {
    val backdrop = LocalKeyboardBackdrop.current ?: return this
    return keyGlass(backdrop, glassScrim(), shape = shape)
}

/** A Surface's color made see-through to match [frostedBehind]. */
@Composable
fun frostedColor(color: Color): Color {
    val backdrop = LocalKeyboardBackdrop.current ?: return color
    return color.copy(alpha = color.alpha * backdrop.keyOpacity)
}
