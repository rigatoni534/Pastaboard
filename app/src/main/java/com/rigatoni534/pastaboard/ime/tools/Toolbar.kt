@file:OptIn(ExperimentalFoundationApi::class, ExperimentalLayoutApi::class, ExperimentalMaterial3ExpressiveApi::class)

package com.rigatoni534.pastaboard.ime.tools

import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.interaction.MutableInteractionSource
import com.rigatoni534.pastaboard.ime.frosted
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialShapes
import androidx.compose.material3.toShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import com.rigatoni534.pastaboard.R
import com.rigatoni534.pastaboard.ime.LocalKeyHaptics
import com.rigatoni534.pastaboard.ime.LocalStyleSheet
import com.rigatoni534.pastaboard.settings.MaxToolbarItems
import com.rigatoni534.pastaboard.ui.theme.LocalUltraExpressive

val ToolbarHeight = 46.dp

/**
 * The bar above the keys: the menu button, your pinned tools spread across the full width, and the
 * Omni slot on the right, which stays put even when something else (emoji categories, translate,
 * resize) takes over the bar. Icons are outlined at rest and filled when their tool is active.
 */
@Composable
fun Toolbar(
    tools: List<ToolbarItem>,
    omni: ToolbarItem?,
    menuOpen: Boolean,
    isActive: (ToolbarItem) -> Boolean,
    onMenu: () -> Unit,
    onTool: (ToolbarItem) -> Unit,
    /** Replaces the menu + tools (but not the Omni slot) when set. */
    center: (@Composable () -> Unit)? = null,
) {
    val toolbarBg = LocalStyleSheet.current.color("toolbar.background")
    Row(
        Modifier
            .fillMaxWidth()
            .then(if (toolbarBg != null) Modifier.background(toolbarBg) else Modifier)
            // Liquid glass: the toolbar is a floating capsule of glass over the keyboard.
            .then(
                if (com.rigatoni534.pastaboard.ui.liquidGlassOn) {
                    Modifier.padding(horizontal = 4.dp).then(
                        with(com.rigatoni534.pastaboard.ui.LiquidGlassShapes) { Modifier.toolbarGlass() },
                    )
                } else Modifier,
            )
            .heightIn(min = ToolbarHeight)
            .padding(horizontal = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.weight(1f)) {
            if (center != null) {
                center()
            } else {
                Row(Modifier.fillMaxWidth().height(ToolbarHeight), verticalAlignment = Alignment.CenterVertically) {
                    ToolbarButton(
                        painter = painterResource(if (menuOpen) R.drawable.ms_close_fill else R.drawable.ms_apps),
                        description = if (menuOpen) "Close menu" else "Tools",
                        active = menuOpen,
                        modifier = Modifier.weight(1f),
                        onClick = onMenu,
                    )
                    tools.filter { it.id != omni?.id }.forEach { tool ->
                        ToolbarButton(
                            painter = tool.painter(isActive(tool)),
                            description = tool.label,
                            active = isActive(tool),
                            modifier = Modifier.weight(1f),
                        ) { onTool(tool) }
                    }
                }
            }
        }
        if (omni != null) {
            ToolbarButton(
                painter = omni.painter(isActive(omni)),
                description = omni.label,
                active = isActive(omni),
                modifier = Modifier.width(52.dp).height(ToolbarHeight),
                scallop = true,
            ) { onTool(omni) }
        }
    }
}

@Composable
private fun ToolbarButton(
    painter: Painter,
    description: String,
    active: Boolean,
    modifier: Modifier,
    /** The Omni slot: always sits on a scallop that turns and fills in when active. */
    scallop: Boolean = false,
    onClick: () -> Unit,
) {
    if (scallop) {
        ScallopButton(painter, description, active, modifier, onClick)
        return
    }
    val colors = MaterialTheme.colorScheme
    val haptics = LocalKeyHaptics.current
    val sheet = LocalStyleSheet.current
    val bg by animateColorAsState(
        if (active) sheet.color("toolbar.active") ?: colors.secondaryContainer else Color.Transparent,
        MaterialTheme.motionScheme.fastEffectsSpec(),
        label = "toolBg",
    )
    val ultra = LocalUltraExpressive.current
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    // Squishes while held, then springs to its on (slightly bigger) or off size.
    val scale by animateFloatAsState(
        when {
            pressed -> 0.84f
            active -> if (ultra) 1.15f else 1.08f
            else -> 1f
        },
        MaterialTheme.motionScheme.fastSpatialSpec(),
        label = "toolScale",
    )
    // Active buttons morph from a circle to a rounded square (Expressive toggle shape).
    val corner by animateDpAsState(if (active) 12.dp else 20.dp, MaterialTheme.motionScheme.fastSpatialSpec(), label = "toolCorner")
    val tilt by animateFloatAsState(if (active && ultra) -8f else 0f, MaterialTheme.motionScheme.defaultSpatialSpec(), label = "toolTilt")
    Box(modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        Box(
            Modifier
                .size(40.dp)
                .graphicsLayer {
                    scaleX = scale
                    scaleY = scale
                    rotationZ = tilt
                }
                .clip(RoundedCornerShape(corner.coerceAtLeast(0.dp)))
                .frosted(bg, RoundedCornerShape(corner.coerceAtLeast(0.dp)))
                .combinedClickable(
                    interactionSource = interaction,
                    indication = ripple(),
                    onClick = {
                        haptics?.tap()
                        onClick()
                    },
                ),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                painter,
                contentDescription = description,
                tint = sheet.color("toolbar.icon") ?: if (active) colors.onSecondaryContainer else colors.onSurfaceVariant,
                modifier = Modifier.size(24.dp),
            )
        }
    }
}

private val OmniScallop by lazy { MaterialShapes.Cookie12Sided }

@Composable
private fun ScallopButton(
    painter: Painter,
    description: String,
    active: Boolean,
    modifier: Modifier,
    onClick: () -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    val haptics = LocalKeyHaptics.current
    val sheet = LocalStyleSheet.current
    val ultra = LocalUltraExpressive.current
    val motion = MaterialTheme.motionScheme
    val shape = OmniScallop.toShape()
    val bg by animateColorAsState(
        if (active) sheet.color("toolbar.omniActive") ?: colors.primary
        else sheet.color("toolbar.omni") ?: colors.primaryContainer,
        motion.fastEffectsSpec(),
        label = "omniBg",
    )
    val tint = sheet.color("toolbar.omniIcon") ?: if (active) colors.onPrimary else colors.onPrimaryContainer
    // The scallop turns a notch when its tool opens (further with Ultra Expressive).
    val spin by animateFloatAsState(if (active) (if (ultra) 90f else 30f) else 0f, motion.defaultSpatialSpec(), label = "omniSpin")
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val scale by animateFloatAsState(if (pressed) 0.86f else if (active) 1.08f else 1f, motion.fastSpatialSpec(), label = "omniScale")
    Box(modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        Box(
            Modifier
                .size(42.dp)
                .graphicsLayer {
                    scaleX = scale
                    scaleY = scale
                }
                .combinedClickable(
                    interactionSource = interaction,
                    indication = null,
                    onClick = {
                        haptics?.tap()
                        onClick()
                    },
                ),
            contentAlignment = Alignment.Center,
        ) {
            Box(
                Modifier
                    .fillMaxSize()
                    .graphicsLayer { rotationZ = spin }
                    .clip(shape)
                    .frosted(bg, shape),
            )
            Icon(painter, contentDescription = description, tint = tint, modifier = Modifier.size(22.dp))
        }
    }
}

/**
 * Opened by the menu button: every tool as a tile, plus "Customize" to add, remove and
 * drag-reorder the toolbar.
 */
@Composable
fun MenuPanel(
    /** Every available item: built-in tools plus actions from enabled modules. */
    all: List<ToolbarItem>,
    pinned: List<String>,
    omni: String,
    onRun: (ToolbarItem) -> Unit,
    onToolbarChange: (List<String>) -> Unit,
    onOmniChange: (String) -> Unit,
) {
    var editing by remember { mutableStateOf(false) }
    val pinnedTools = pinned.mapNotNull { id -> all.firstOrNull { it.id == id } }

    Column(Modifier.fillMaxSize()) {
        Row(Modifier.fillMaxWidth().padding(start = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(
                if (editing) "Customize toolbar" else "Tools",
                style = MaterialTheme.typography.titleMedium,
                modifier = Modifier.weight(1f),
            )
            TextButton(onClick = { editing = !editing }) {
                Icon(painterResource(if (editing) R.drawable.ms_check else R.drawable.ms_edit), null, Modifier.size(18.dp))
                Spacer(Modifier.size(6.dp))
                Text(if (editing) "Done" else "Customize")
            }
        }
        if (editing) {
            Text(
                "Long-press and drag to reorder · tap a tile to add or remove",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(start = 8.dp, bottom = 6.dp),
            )
            ReorderStrip(pinnedTools) { onToolbarChange(it.map(ToolbarItem::id)) }
            Text(
                "Right slot (always visible)",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(start = 8.dp, top = 8.dp, bottom = 4.dp),
            )
            LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.padding(horizontal = 4.dp)) {
                items(all) { tool ->
                    FilterChip(
                        selected = tool.id == omni,
                        onClick = { onOmniChange(tool.id) },
                        label = { Text(tool.label) },
                        leadingIcon = { Icon(tool.painter(false), null, Modifier.size(18.dp)) },
                    )
                }
            }
            Spacer(Modifier.height(4.dp))
        }
        LazyVerticalGrid(columns = GridCells.Fixed(4), modifier = Modifier.weight(1f)) {
            items(all) { tool ->
                val isPinned = tool.id in pinned || tool.id == omni
                ToolTile(
                    tool = tool,
                    badge = if (!editing) null else if (isPinned) R.drawable.ms_check else R.drawable.ms_add,
                    highlighted = editing && isPinned,
                ) {
                    if (!editing) {
                        onRun(tool)
                    } else if (tool.id == omni) {
                        // The right slot is changed with the chips above.
                    } else if (isPinned) {
                        onToolbarChange(pinned - tool.id)
                    } else if (pinned.size < MaxToolbarItems) {
                        onToolbarChange(pinned + tool.id)
                    }
                }
            }
        }
    }
}

@Composable
private fun ToolTile(tool: ToolbarItem, badge: Int?, highlighted: Boolean, onClick: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    Column(
        Modifier
            .padding(4.dp)
            .clip(RoundedCornerShape(16.dp))
            .combinedClickable(onClick = onClick)
            .padding(vertical = 6.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box {
            Box(
                Modifier
                    .size(48.dp)
                    .clip(RoundedCornerShape(16.dp))
                    .frosted(if (highlighted) colors.primaryContainer else colors.surfaceContainerHighest, RoundedCornerShape(16.dp)),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    tool.painter(highlighted),
                    null,
                    tint = if (highlighted) colors.onPrimaryContainer else colors.onSurface,
                )
            }
            if (badge != null) {
                Box(
                    Modifier
                        .align(Alignment.TopEnd)
                        .size(18.dp)
                        .clip(CircleShape)
                        .background(if (highlighted) colors.primary else colors.secondary),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(painterResource(badge), null, tint = colors.onPrimary, modifier = Modifier.size(14.dp))
                }
            }
        }
        Text(
            tool.label,
            style = MaterialTheme.typography.labelMedium,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            textAlign = TextAlign.Center,
            modifier = Modifier.padding(top = 4.dp),
        )
    }
}

/** The pinned tools in order; long-press one and drag sideways to move it. */
@Composable
private fun ReorderStrip(tools: List<ToolbarItem>, onReorder: (List<ToolbarItem>) -> Unit) {
    var order by remember(tools) { mutableStateOf(tools) }
    var dragging by remember { mutableStateOf<ToolbarItem?>(null) }
    var dragOffset by remember { mutableFloatStateOf(0f) }
    val colors = MaterialTheme.colorScheme
    val haptics = LocalKeyHaptics.current

    if (order.isEmpty()) {
        Text(
            "Your toolbar is empty. Tap tools below to add them.",
            style = MaterialTheme.typography.bodySmall,
            color = colors.onSurfaceVariant,
            modifier = Modifier.padding(horizontal = 8.dp),
        )
        return
    }

    BoxWithConstraints(
        Modifier
            .fillMaxWidth()
            .height(48.dp)
            .clip(RoundedCornerShape(24.dp))
            .frosted(colors.surfaceContainerHigh, RoundedCornerShape(24.dp)),
    ) {
        val slotPx = with(LocalDensity.current) { (maxWidth / order.size).toPx() }
        Row(Modifier.fillMaxSize(), verticalAlignment = Alignment.CenterVertically) {
            order.forEach { tool ->
                val isDragging = tool == dragging
                Box(
                    Modifier
                        .weight(1f)
                        .fillMaxSize()
                        .zIndex(if (isDragging) 1f else 0f)
                        .graphicsLayer {
                            translationX = if (isDragging) dragOffset else 0f
                            val s = if (isDragging) 1.15f else 1f
                            scaleX = s
                            scaleY = s
                        }
                        .pointerInput(tool) {
                            detectDragGesturesAfterLongPress(
                                onDragStart = {
                                    dragging = tool
                                    dragOffset = 0f
                                    haptics?.longPress()
                                },
                                onDrag = { change, amount ->
                                    change.consume()
                                    dragOffset += amount.x
                                    val i = order.indexOf(tool)
                                    if (dragOffset > slotPx / 2 && i < order.lastIndex) {
                                        order = order.toMutableList().apply { add(i + 1, removeAt(i)) }
                                        dragOffset -= slotPx
                                        haptics?.tap()
                                    } else if (dragOffset < -slotPx / 2 && i > 0) {
                                        order = order.toMutableList().apply { add(i - 1, removeAt(i)) }
                                        dragOffset += slotPx
                                        haptics?.tap()
                                    }
                                },
                                onDragEnd = {
                                    dragging = null
                                    dragOffset = 0f
                                    onReorder(order)
                                },
                                onDragCancel = {
                                    dragging = null
                                    dragOffset = 0f
                                },
                            )
                        },
                    contentAlignment = Alignment.Center,
                ) {
                    Box(
                        Modifier
                            .size(38.dp)
                            .clip(CircleShape)
                            .frosted(if (isDragging) colors.primary else colors.secondaryContainer, CircleShape),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            tool.painter(true),
                            tool.label,
                            tint = if (isDragging) colors.onPrimary else colors.onSecondaryContainer,
                            modifier = Modifier.size(22.dp),
                        )
                    }
                }
            }
        }
    }
}
