package com.rigatoni534.pastaboard.ime

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.Box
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
}

val LocalKeyPreview = staticCompositionLocalOf<KeyPreviewState?> { null }

/** The bubble that pops above a pressed key. Alternate (long-press) characters use the accent color. */
@Composable
fun KeyPreviewBubble(state: KeyPreviewState) {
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
