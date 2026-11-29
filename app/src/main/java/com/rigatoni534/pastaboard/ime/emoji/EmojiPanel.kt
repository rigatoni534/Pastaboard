package com.rigatoni534.pastaboard.ime.emoji

import com.rigatoni534.pastaboard.ime.frosted
import com.rigatoni534.pastaboard.ime.frostedBehind
import com.rigatoni534.pastaboard.ime.frostedColor
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.LoadingIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.onPlaced
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.rigatoni534.pastaboard.R
import com.rigatoni534.pastaboard.ime.IconKey
import com.rigatoni534.pastaboard.ime.KeyGap
import com.rigatoni534.pastaboard.ime.KeyRow
import com.rigatoni534.pastaboard.ime.KeyStyle
import com.rigatoni534.pastaboard.ime.LabelKey
import com.rigatoni534.pastaboard.ime.LocalKeyHaptics
import com.rigatoni534.pastaboard.ime.SpaceKey
import androidx.compose.runtime.Stable
import androidx.compose.foundation.lazy.grid.LazyGridState
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

private const val Columns = 9
private const val RecentName = "Recently used"
private val TabsHeight = 44.dp
private val EmojiTextStyle = TextStyle(fontSize = 26.sp)
private val VariantTextStyle = TextStyle(fontSize = 28.sp)

internal sealed interface GridItem {
    data class Header(val title: String) : GridItem
    data class Cell(val emoji: Emoji) : GridItem
}

internal data class Tab(val icon: Int, val iconFilled: Int, val description: String, val headerIndex: Int)

/** Shared by the emoji grid and the category tabs (which live in the toolbar). */
@Stable
internal class EmojiPanelState(val gridState: LazyGridState, private val scope: CoroutineScope) {
    var items by mutableStateOf<List<GridItem>>(emptyList())
    var tabs by mutableStateOf<List<Tab>>(emptyList())
    var loaded by mutableStateOf(false)
    private var jumpTarget by mutableStateOf<Int?>(null)

    val selectedTab: Int by derivedStateOf {
        jumpTarget ?: tabs.indexOfLast { it.headerIndex <= gridState.firstVisibleItemIndex }.coerceAtLeast(0)
    }

    fun jumpTo(index: Int) {
        val target = tabs.getOrNull(index) ?: return
        jumpTarget = index
        scope.launch {
            gridState.animateScrollToItem(target.headerIndex)
            jumpTarget = null
        }
    }
}

/** Created each time the emoji page opens, so recents are fresh but don't shift while you browse. */
@Composable
internal fun rememberEmojiPanelState(): EmojiPanelState {
    val context = LocalContext.current
    val gridState = rememberLazyGridState()
    val scope = rememberCoroutineScope()
    val state = remember { EmojiPanelState(gridState, scope) }
    val categories by produceState(EmojiData.peek()) { value = EmojiData.load(context) }
    LaunchedEffect(categories) {
        val cats = categories ?: return@LaunchedEffect
        val (items, tabs) = buildGrid(cats, EmojiRecents(context).get())
        state.items = items
        state.tabs = tabs
        state.loaded = true
    }
    return state
}

/** The category tabs, shown in the toolbar while the emoji page is open. */
@Composable
internal fun EmojiCategoryBar(state: EmojiPanelState) {
    if (state.tabs.isEmpty()) return
    CategoryTabs(state.tabs, state.selectedTab, state::jumpTo)
}

/** Long-pressed emoji and its bounds in panel coordinates. */
private data class VariantRequest(val emoji: Emoji, val anchor: Rect)

/**
 * Material 3 Expressive emoji picker: category tabs on top (stretchy sliding indicator, icons go
 * outlined → filled), emoji grid with springy taps, and ABC / space / backspace along the bottom.
 */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
internal fun EmojiPanel(
    state: EmojiPanelState,
    height: Dp,
    sideKeyWidth: Dp,
    onEmoji: (String) -> Unit,
    onSpace: () -> Unit,
    onAbc: () -> Unit,
    onBackspace: () -> Unit,
) {
    val context = LocalContext.current
    val recentsStore = remember { EmojiRecents(context) }
    var variants by remember { mutableStateOf<VariantRequest?>(null) }
    val panelCoords = remember { arrayOfNulls<LayoutCoordinates>(1) }

    fun pick(emoji: String) {
        onEmoji(emoji)
        recentsStore.add(emoji)
    }

    BoxWithConstraints(Modifier.fillMaxWidth().height(height).onPlaced { panelCoords[0] = it }) {
        val spaceWidth = maxWidth - sideKeyWidth * 2 - KeyGap * 2

        Column(Modifier.fillMaxSize()) {
            if (!state.loaded) {
                Box(Modifier.fillMaxWidth().weight(1f), contentAlignment = Alignment.Center) { LoadingIndicator() }
            } else {
                val items = state.items
                LazyVerticalGrid(
                    columns = GridCells.Fixed(Columns),
                    state = state.gridState,
                    modifier = Modifier.fillMaxWidth().weight(1f),
                ) {
                    items(
                        count = items.size,
                        key = { it },
                        span = { i -> GridItemSpan(if (items[i] is GridItem.Header) maxLineSpan else 1) },
                        contentType = { i -> if (items[i] is GridItem.Header) 0 else 1 },
                    ) { i ->
                        when (val item = items[i]) {
                            is GridItem.Header -> Text(
                                item.title,
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(start = 6.dp, top = 10.dp, bottom = 4.dp),
                            )
                            is GridItem.Cell -> EmojiCell(
                                emoji = item.emoji,
                                onPick = ::pick,
                                onShowVariants = { emoji, cell ->
                                    val panel = panelCoords[0]
                                    if (panel != null && cell.isAttached) {
                                        variants = VariantRequest(emoji, panel.localBoundingBoxOf(cell))
                                    }
                                },
                            )
                        }
                    }
                }
            }

            Spacer(Modifier.height(6.dp))
            KeyRow {
                LabelKey("ABC", sideKeyWidth, pill = true, onTap = onAbc)
                SpaceKey(spaceWidth, onTap = onSpace)
                IconKey(
                    width = sideKeyWidth,
                    icon = R.drawable.ms_backspace,
                    iconFilled = R.drawable.ms_backspace_fill,
                    description = "Backspace",
                    style = KeyStyle.Secondary,
                    repeat = true,
                    onTap = onBackspace,
                )
            }
        }

        variants?.let { req ->
            // Tap anywhere else to dismiss.
            Box(
                Modifier
                    .matchParentSize()
                    .background(Color.Black.copy(alpha = 0.12f))
                    .pointerInput(Unit) { detectTapGestures { variants = null } },
            )
            VariantsBubble(req) { chosen ->
                variants = null
                pick(chosen)
            }
        }
    }
}

private fun buildGrid(categories: List<EmojiCategory>, recents: List<String>): Pair<List<GridItem>, List<Tab>> {
    val items = mutableListOf<GridItem>()
    val tabs = mutableListOf<Tab>()
    if (recents.isNotEmpty()) {
        tabs += Tab(R.drawable.ms_schedule, R.drawable.ms_schedule_fill, RecentName, items.size)
        items += GridItem.Header(RecentName)
        recents.forEach { items += GridItem.Cell(Emoji(it, emptyList())) }
    }
    categories.forEach { cat ->
        tabs += Tab(cat.icon, cat.iconFilled, cat.name, items.size)
        items += GridItem.Header(cat.name)
        cat.emojis.forEach { items += GridItem.Cell(it) }
    }
    return items to tabs
}

/** Category icons with a pill indicator whose leading edge springs ahead of its trailing edge. */
@Composable
private fun CategoryTabs(tabs: List<Tab>, selected: Int, onSelect: (Int) -> Unit) {
    val motion = MaterialTheme.motionScheme
    val colors = MaterialTheme.colorScheme
    var previous by remember { mutableIntStateOf(selected) }
    val movingRight = selected >= previous
    SideEffect { previous = selected }

    BoxWithConstraints(Modifier.fillMaxWidth().height(TabsHeight)) {
        val tabWidth = maxWidth / tabs.size
        val inset = 4.dp
        val left by animateDpAsState(
            tabWidth * selected + inset,
            if (movingRight) motion.slowSpatialSpec() else motion.fastSpatialSpec(),
            label = "indicatorLeft",
        )
        val right by animateDpAsState(
            tabWidth * (selected + 1) - inset,
            if (movingRight) motion.fastSpatialSpec() else motion.slowSpatialSpec(),
            label = "indicatorRight",
        )
        Box(
            Modifier
                .align(Alignment.CenterStart)
                .offset(x = left)
                .width((right - left).coerceAtLeast(0.dp))
                .height(34.dp)
                .clip(CircleShape)
                .frosted(colors.secondaryContainer),
        )
        Row(Modifier.fillMaxSize()) {
            tabs.forEachIndexed { i, tab ->
                val isSelected = i == selected
                val bounce = remember { Animatable(1f) }
                LaunchedEffect(isSelected) {
                    if (isSelected) {
                        bounce.snapTo(0.7f)
                        bounce.animateTo(1f, motion.fastSpatialSpec())
                    }
                }
                Box(
                    Modifier
                        .weight(1f)
                        .fillMaxHeight()
                        .combinedClickable(
                            interactionSource = null,
                            indication = ripple(bounded = false, radius = 20.dp),
                            onClick = { onSelect(i) },
                        ),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        painter = painterResource(if (isSelected) tab.iconFilled else tab.icon),
                        contentDescription = tab.description,
                        tint = if (isSelected) colors.onSecondaryContainer else colors.onSurfaceVariant,
                        modifier = Modifier
                            .size(22.dp)
                            .graphicsLayer {
                                scaleX = bounce.value
                                scaleY = bounce.value
                            },
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun EmojiCell(
    emoji: Emoji,
    onPick: (String) -> Unit,
    onShowVariants: (Emoji, LayoutCoordinates) -> Unit,
) {
    val haptics = LocalKeyHaptics.current
    val scope = rememberCoroutineScope()
    val scale = remember { Animatable(1f) }
    val motion = MaterialTheme.motionScheme
    val coords = remember { arrayOfNulls<LayoutCoordinates>(1) }
    val hasVariants = emoji.variants.isNotEmpty()
    val markerColor = MaterialTheme.colorScheme.onSurfaceVariant

    Box(
        Modifier
            .aspectRatio(1f)
            .onPlaced { coords[0] = it }
            .graphicsLayer {
                scaleX = scale.value
                scaleY = scale.value
            }
            .then(
                if (hasVariants) {
                    Modifier.drawBehind {
                        // Corner triangle, like Gboard, marking emojis that have skin tones / genders.
                        val s = 7.dp.toPx()
                        val pad = 3.dp.toPx()
                        val path = Path().apply {
                            moveTo(size.width - pad, size.height - pad - s)
                            lineTo(size.width - pad, size.height - pad)
                            lineTo(size.width - pad - s, size.height - pad)
                            close()
                        }
                        drawPath(path, markerColor)
                    }
                } else {
                    Modifier
                },
            )
            .combinedClickable(
                interactionSource = null,
                indication = ripple(bounded = false, radius = 22.dp),
                onClick = {
                    haptics?.tap()
                    onPick(emoji.base)
                    scope.launch {
                        scale.snapTo(0.75f)
                        scale.animateTo(1f, motion.fastSpatialSpec())
                    }
                },
                onLongClick = if (hasVariants) {
                    {
                        haptics?.longPress()
                        coords[0]?.let { onShowVariants(emoji, it) }
                    }
                } else {
                    null
                },
            ),
        contentAlignment = Alignment.Center,
    ) {
        BasicText(emoji.base, style = EmojiTextStyle)
    }
}

/** Skin-tone / gender chooser, drawn inside the keyboard (no separate window) and kept on screen. */
@Composable
private fun VariantsBubble(req: VariantRequest, onPick: (String) -> Unit) {
    val all = req.emoji.variants
    val rows: List<List<String>> = when {
        all.size <= 7 -> listOf(all)
        else -> {
            val rest = all.drop(1)
            val perRow = if (rest.size % 6 == 0) 6 else if (rest.size % 5 == 0) 5 else 6
            listOf(listOf(all.first())) + rest.chunked(perRow)
        }
    }
    val cell = if (rows.size > 4) 34.dp else 42.dp
    val appear = remember { Animatable(0.5f) }
    val motion = MaterialTheme.motionScheme
    LaunchedEffect(Unit) { appear.animateTo(1f, motion.defaultSpatialSpec()) }

    Layout(
        content = {
            Surface(
                shape = RoundedCornerShape(26.dp),
                color = frostedColor(MaterialTheme.colorScheme.surfaceContainerHighest),
                shadowElevation = 8.dp,
                modifier = Modifier.frostedBehind(RoundedCornerShape(26.dp)).graphicsLayer {
                    scaleX = appear.value
                    scaleY = appear.value
                    alpha = ((appear.value - 0.5f) * 2f).coerceIn(0f, 1f)
                    transformOrigin = TransformOrigin(0.5f, 1f)
                },
            ) {
                Column(Modifier.padding(6.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                    rows.forEach { row ->
                        Row {
                            row.forEach { v ->
                                Box(
                                    Modifier
                                        .size(cell)
                                        .clip(CircleShape)
                                        .combinedClickable(onClick = { onPick(v) }),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    BasicText(v, style = VariantTextStyle.copy(fontSize = if (cell < 40.dp) 24.sp else 28.sp))
                                }
                            }
                        }
                    }
                }
            }
        },
        modifier = Modifier.fillMaxSize(),
    ) { measurables, constraints ->
        val bubble = measurables.first().measure(Constraints(maxWidth = constraints.maxWidth, maxHeight = constraints.maxHeight))
        layout(constraints.maxWidth, constraints.maxHeight) {
            val gap = 4.dp.toPx()
            val x = (req.anchor.center.x - bubble.width / 2f)
                .coerceIn(0f, (constraints.maxWidth - bubble.width).coerceAtLeast(0).toFloat())
            val above = req.anchor.top - bubble.height - gap
            val y = (if (above >= 0f) above else req.anchor.bottom + gap)
                .coerceIn(0f, (constraints.maxHeight - bubble.height).coerceAtLeast(0).toFloat())
            bubble.place(x.roundToInt(), y.roundToInt())
        }
    }
}
