package com.rigatoni534.pastaboard.ime.tools

import androidx.compose.animation.core.Animatable
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import com.rigatoni534.pastaboard.R
import com.rigatoni534.pastaboard.ime.LocalKeyHaptics
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

/**
 * Quick paste: drag [content] to the right past a threshold to paste and send it. A send (or paste,
 * when the app has no Send button) icon appears behind as you drag. Does nothing when not [enabled].
 */
@Composable
fun QuickPasteSwipe(
    enabled: Boolean,
    canSend: Boolean,
    shape: Shape,
    onQuickPaste: () -> Unit,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit,
) {
    if (!enabled) {
        Box(modifier, propagateMinConstraints = true) { content() }
        return
    }
    val colors = MaterialTheme.colorScheme
    val haptics = LocalKeyHaptics.current
    val scope = rememberCoroutineScope()
    val offset = remember { Animatable(0f) }
    val threshold = with(LocalDensity.current) { 72.dp.toPx() }
    val trigger by rememberUpdatedState(onQuickPaste)
    val progress = (offset.value / threshold).coerceIn(0f, 1f)

    Box(modifier, propagateMinConstraints = true) {
        Box(
            Modifier
                .matchParentSize()
                .clip(shape)
                .background(colors.primary.copy(alpha = if (offset.value <= 0.5f) 0f else 0.25f + 0.75f * progress)),
            contentAlignment = Alignment.CenterStart,
        ) {
            Icon(
                painterResource(if (canSend) R.drawable.ms_send_fill else R.drawable.ms_content_paste_fill),
                if (canSend) "Paste and send" else "Paste",
                tint = colors.onPrimary,
                modifier = Modifier
                    .padding(start = 14.dp)
                    .size(20.dp)
                    .graphicsLayer {
                        alpha = progress
                        scaleX = 0.6f + 0.4f * progress
                        scaleY = 0.6f + 0.4f * progress
                    },
            )
        }
        Box(
            Modifier
                .offset { IntOffset(offset.value.roundToInt(), 0) }
                .pointerInput(Unit) {
                    var armed = false
                    detectHorizontalDragGestures(
                        onDragStart = { armed = false },
                        onHorizontalDrag = { change, dx ->
                            change.consume()
                            val next = (offset.value + dx).coerceIn(0f, threshold * 1.6f)
                            scope.launch { offset.snapTo(next) }
                            if (!armed && next >= threshold) {
                                armed = true
                                haptics?.longPress()
                            } else if (armed && next < threshold) {
                                armed = false
                            }
                        },
                        onDragEnd = {
                            if (armed) trigger()
                            scope.launch { offset.animateTo(0f) }
                        },
                        onDragCancel = { scope.launch { offset.animateTo(0f) } },
                    )
                },
            propagateMinConstraints = true,
        ) { content() }
    }
}
