package com.rigatoni534.pastaboard.ime

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import androidx.compose.runtime.Composable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import com.rigatoni534.pastaboard.settings.KeyboardSettings
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import kotlin.math.max
import kotlin.math.roundToInt

/** A picture behind the keys, plus how much it's toned down and how see-through keys are over it. */
data class KeyboardBackdrop(val image: ImageBitmap, val dim: Float, val keyOpacity: Float)

val LocalKeyboardBackdrop = compositionLocalOf<KeyboardBackdrop?> { null }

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

/** Loads the background image when one is set (reloads whenever a new one is picked). */
@Composable
fun rememberKeyboardBackdrop(settings: KeyboardSettings): KeyboardBackdrop? {
    val context = LocalContext.current
    val image by produceState<ImageBitmap?>(null, settings.backgroundImage) {
        value = if (settings.backgroundImage == 0L) null else withContext(Dispatchers.IO) { BackgroundImage.load(context) }
    }
    val img = image ?: return null
    return KeyboardBackdrop(img, settings.backgroundDim.coerceIn(0f, 0.9f), settings.keyOpacity.coerceIn(0.3f, 1f))
}

/** Draws [backdrop] cropped to fill, then a [scrim] wash on top so keys stay readable. */
fun Modifier.keyboardBackdrop(backdrop: KeyboardBackdrop?, scrim: Color): Modifier {
    if (backdrop == null) return this
    return drawBehind {
        val img = backdrop.image
        val scale = max(size.width / img.width, size.height / img.height)
        val srcW = (size.width / scale).roundToInt().coerceIn(1, img.width)
        val srcH = (size.height / scale).roundToInt().coerceIn(1, img.height)
        drawImage(
            img,
            srcOffset = IntOffset((img.width - srcW) / 2, (img.height - srcH) / 2),
            srcSize = IntSize(srcW, srcH),
            dstSize = IntSize(size.width.roundToInt(), size.height.roundToInt()),
        )
        drawRect(scrim.copy(alpha = backdrop.dim))
    }
}
