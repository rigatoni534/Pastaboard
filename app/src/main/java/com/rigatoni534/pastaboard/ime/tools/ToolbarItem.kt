package com.rigatoni534.pastaboard.ime.tools

import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.res.painterResource
import com.rigatoni534.pastaboard.R
import com.rigatoni534.pastaboard.ui.rememberPathPainter

/** Something that can sit in the toolbar: a built-in [Tool] or an action added by a module. */
data class ToolbarItem(
    val id: String,
    val label: String,
    val builtin: Tool? = null,
    /** Material Symbols path data, for module actions. */
    val iconPath: String? = null,
)

fun Tool.asItem() = ToolbarItem(id, label, builtin = this)

/** Toolbar id of a module action: "m:<module id>:<action id>". */
fun moduleActionId(moduleId: String, actionId: String) = "m:$moduleId:$actionId"

/** Outlined at rest, filled when active (module icons have one style). */
@Composable
fun ToolbarItem.painter(filled: Boolean): Painter = when {
    builtin != null -> painterResource(if (filled) builtin.iconFilled else builtin.icon)
    !iconPath.isNullOrBlank() -> rememberPathPainter(iconPath)
    else -> painterResource(R.drawable.ms_apps)
}
