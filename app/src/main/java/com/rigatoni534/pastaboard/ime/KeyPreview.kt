package com.rigatoni534.pastaboard.ime

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlin.math.roundToInt

/** Space above the keys where previews can draw. Touches there pass through to the app. */
val PreviewHeadroom = 64.dp

data class KeyPreview(val text: String, val bounds: Rect, val alternate: Boolean, val id: Long)

/** Which key (if any) is showing a preview bubble right now. Bounds are in root coordinates. */
@Stable
class KeyPreviewState {
    var current by mutableStateOf<KeyPreview?>(null)
        private set
    private var nextId = 0L

    fun show(text: String, bounds: Rect, alternate: Boolean = false): Long {
        val id = if (current?.bounds == bounds) current!!.id else ++nextId
        current = KeyPreview(text, bounds, alternate, id)
        return id
    }

    fun hide(id: Long) {
        if (current?.id == id) current = null
    }

    /** The long-press menu, if open. */
    var picker by mutableStateOf<KeyPicker?>(null)
        private set

    fun showPicker(options: List<String>, keyBounds: Rect, rootWidth: Float, minCell: Float) {
        current = null
        // Up to a 3×3 grid. The first row sits right above the key, the first choice right over
        // your finger; more rows stack upward (or over the keys, if there's no room above).
        val shown = options.take(9)
        val n = shown.size
        val cols = minOf(3, n)
        val rows = (n + cols - 1) / cols
        val maxW = if (rootWidth > 0f) rootWidth else keyBounds.width * cols
        val cellW = maxOf(keyBounds.width, minCell).coerceAtMost(maxW / cols)
        val cellH = maxOf(keyBounds.height * 0.95f, minCell)
        val left = (keyBounds.center.x - cellW / 2).coerceAtMost(maxW - cellW * cols).coerceAtLeast(0f)
        val top = (keyBounds.top - cellH * rows - minCell * 0.1f).coerceAtLeast(0f)
        picker = KeyPicker(shown, keyBounds, left, top, cellW, cellH, cols, rows, 0)
    }

    /** Follows the finger at ([rootX], [rootY]); true when the highlighted choice changed. */
    fun movePicker(rootX: Float, rootY: Float): Boolean {
        val p = picker ?: return false
        val c = ((rootX - p.left) / p.cellW).toInt().coerceIn(0, p.cols - 1)
        val bottom = p.top + p.rows * p.cellH
        val r = kotlin.math.floor((bottom - rootY) / p.cellH).toInt().coerceIn(0, p.rows - 1)
        val i = (r * p.cols + c).coerceAtMost(p.options.lastIndex)
        if (i == p.selected) return false
        picker = p.copy(selected = i)
        return true
    }

    fun hidePicker() {
        picker = null
    }
}

/** The long-press grid: [cols] × [rows] cells from ([left], [top]); option 0 is bottom-left. */
data class KeyPicker(
    val options: List<String>,
    val keyBounds: Rect,
    val left: Float,
    val top: Float,
    val cellW: Float,
    val cellH: Float,
    val cols: Int,
    val rows: Int,
    val selected: Int,
)

val LocalKeyPreview = staticCompositionLocalOf<KeyPreviewState?> { null }

/** The bubble that pops above a pressed key. Alternate (long-press) characters use the accent color. */
@Composable
fun KeyPreviewBubble(state: KeyPreviewState) {
    state.picker?.let { KeyPickerPopup(it) }
    val preview = state.current ?: return
    val density = LocalDensity.current
    BoxWithConstraints {
        val rootWidthPx = constraints.maxWidth
        val keyW = preview.bounds.width
        val keyH = preview.bounds.height
        val widthPx = maxOf(keyW * 1.3f, with(density) { 52.dp.toPx() })
        val heightPx = keyH * 1.25f
        val x = (preview.bounds.center.x - widthPx / 2).coerceIn(0f, (rootWidthPx - widthPx).coerceAtLeast(0f))
        val y = preview.bounds.top - heightPx + keyH * 0.08f

        val scale = remember(preview.id) { Animatable(0.6f) }
        val motion = MaterialTheme.motionScheme
        LaunchedEffect(preview.id) { scale.animateTo(1f, motion.fastSpatialSpec()) }

        val colors = MaterialTheme.colorScheme
        Surface(
            modifier = Modifier
                .offset { IntOffset(x.roundToInt(), y.roundToInt()) }
                .size(with(density) { widthPx.toDp() }, with(density) { heightPx.toDp() })
                .graphicsLayer {
                    scaleX = scale.value
                    scaleY = scale.value
                    transformOrigin = TransformOrigin(0.5f, 1f)
                }
                .frostedBehind(RoundedCornerShape(18.dp)),
            shape = RoundedCornerShape(18.dp),
            color = frostedColor(if (preview.alternate) colors.primary else LocalStyleSheet.current.color("preview.background") ?: colors.surfaceContainerHighest),
            contentColor = if (preview.alternate) colors.onPrimary else LocalStyleSheet.current.color("preview.foreground") ?: colors.onSurface,
            shadowElevation = 4.dp,
        ) {
            AnimatedContent(
                targetState = preview.text,
                transitionSpec = {
                    (slideInVertically(motion.fastSpatialSpec()) { it / 2 } + fadeIn(motion.fastEffectsSpec()) +
                        scaleIn(motion.fastSpatialSpec(), initialScale = 0.7f)) togetherWith
                        fadeOut(motion.fastEffectsSpec())
                },
                modifier = Modifier.fillMaxSize(),
                contentAlignment = Alignment.Center,
                label = "previewText",
            ) { text ->
                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Text(text, fontSize = 30.sp, style = MaterialTheme.typography.headlineSmall)
                }
            }
        }
    }
}


/** The long-press grid; the choice under your finger is highlighted. */
@Composable
private fun KeyPickerPopup(p: KeyPicker) {
    val density = LocalDensity.current
    val colors = MaterialTheme.colorScheme
    val motion = MaterialTheme.motionScheme
    val appear = remember(p.keyBounds, p.options) { Animatable(0.7f) }
    LaunchedEffect(p.keyBounds, p.options) { appear.animateTo(1f, motion.fastSpatialSpec()) }
    val shape = RoundedCornerShape(20.dp)
    val width = p.cellW * p.cols
    val height = p.cellH * p.rows
    Surface(
        modifier = Modifier
            .offset { IntOffset(p.left.roundToInt(), p.top.roundToInt()) }
            .size(with(density) { width.toDp() }, with(density) { height.toDp() })
            .graphicsLayer {
                scaleX = appear.value
                scaleY = appear.value
                transformOrigin = TransformOrigin(((p.keyBounds.center.x - p.left) / width).coerceIn(0f, 1f), 1f)
            }
            .frostedBehind(shape),
        shape = shape,
        color = frostedColor(LocalStyleSheet.current.color("preview.background") ?: colors.surfaceContainerHighest),
        contentColor = LocalStyleSheet.current.color("preview.foreground") ?: colors.onSurface,
        shadowElevation = 6.dp,
    ) {
        androidx.compose.foundation.layout.Column(Modifier.fillMaxSize()) {
            // Top row first on screen; option 0 is in the bottom row.
            for (r in p.rows - 1 downTo 0) {
                androidx.compose.foundation.layout.Row(Modifier.weight(1f)) {
                    for (c in 0 until p.cols) {
                        val i = r * p.cols + c
                        val option = p.options.getOrNull(i)
                        val on = i == p.selected && option != null
                        Box(
                            Modifier
                                .weight(1f)
                                .fillMaxSize()
                                .padding(3.dp)
                                .then(if (on) Modifier.background(colors.primary, RoundedCornerShape(14.dp)) else Modifier),
                            contentAlignment = Alignment.Center,
                        ) {
                            if (option != null) {
                                Text(
                                    option,
                                    fontSize = 22.sp,
                                    style = MaterialTheme.typography.titleLarge,
                                    color = if (on) colors.onPrimary else androidx.compose.material3.LocalContentColor.current,
                                    maxLines = 1,
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
