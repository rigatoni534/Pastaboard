package com.rigatoni534.pastaboard.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.graphics.vector.rememberVectorPainter
import androidx.compose.ui.unit.dp

/**
 * Icon from Material Symbols path data (960×960 viewport, as in the Android XML symbols). Modules
 * describe their icons this way, so no images or resources need to be shipped or loaded.
 */
@Composable
fun rememberPathPainter(path: String): Painter {
    val vector = remember(path) {
        val nodes = runCatching { PathParser().parsePathString(path).toNodes() }.getOrDefault(emptyList())
        ImageVector.Builder(
            defaultWidth = 24.dp,
            defaultHeight = 24.dp,
            viewportWidth = 960f,
            viewportHeight = 960f,
        ).addPath(pathData = nodes, fill = SolidColor(Color.Black)).build()
    }
    return rememberVectorPainter(vector)
}
