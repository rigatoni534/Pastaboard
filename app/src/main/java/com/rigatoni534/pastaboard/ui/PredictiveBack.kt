package com.rigatoni534.pastaboard.ui

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.dp

/**
 * Predictive back preview: while the back gesture is in progress ([progress] 0..1) the screen
 * shrinks, shifts toward the edge and rounds its corners, hinting at where back will go.
 */
fun Modifier.predictiveBackPreview(progress: Float): Modifier =
    if (progress <= 0f) this else graphicsLayer {
        val scale = 1f - 0.1f * progress
        scaleX = scale
        scaleY = scale
        translationX = 32.dp.toPx() * progress
        shape = RoundedCornerShape((36 * progress).dp)
        clip = true
    }
