@file:OptIn(ExperimentalMaterial3ExpressiveApi::class)

package com.rigatoni534.pastaboard.ime.emoji

import com.rigatoni534.pastaboard.ime.frosted
import com.rigatoni534.pastaboard.ime.frostedBehind
import com.rigatoni534.pastaboard.ime.frostedColor
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FiniteAnimationSpec
import androidx.compose.animation.core.spring
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.material3.MaterialShapes
import androidx.compose.material3.toShape
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Matrix
import androidx.compose.ui.graphics.asComposePath
import androidx.compose.ui.graphics.drawscope.withTransform
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.withContext
import androidx.graphics.shapes.toPath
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
import androidx.compose.foundation.layout.widthIn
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

private const val RecentName = "Recently used"
private val TabsHeight = 44.dp
private val SearchResultsHeight = 108.dp
/** Roomy cells: about 8 across on a phone, more on wider screens. */
private val MinCell = 46.dp
// Getters, so the picker redraws in Noto as soon as the font has loaded.
private val EmojiTextStyle get() = EmojiFont.style(27.sp)
private val VariantTextStyle get() = EmojiFont.style(28.sp)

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
    val noto = EmojiFont.ready
    val categories by produceState(EmojiData.peek(), noto) { value = EmojiData.load(context) }
    LaunchedEffect(Unit) { EmojiSearch.load(context) }
    LaunchedEffect(categories) {
        val cats = categories ?: return@LaunchedEffect
        val (items, tabs) = withContext(Dispatchers.Default) { buildGrid(cats, EmojiRecents(context).get()) }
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
    onSearch: () -> Unit = {},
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
        val searchWidth = sideKeyWidth * 0.8f
        val spaceWidth = maxWidth - sideKeyWidth * 2 - searchWidth - KeyGap * 3

        Column(Modifier.fillMaxSize()) {
            if (!state.loaded) {
                Box(Modifier.fillMaxWidth().weight(1f), contentAlignment = Alignment.Center) { LoadingIndicator() }
            } else {
                val items = state.items
                val press = remember { PressState() }
                val markerColor = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f)
                val pressColor = MaterialTheme.colorScheme.secondaryContainer
                val pressPath = remember { MaterialShapes.Cookie9Sided.toPath().asComposePath() }
                val scope = rememberCoroutineScope()
                val haptics = LocalKeyHaptics.current
                val motion = MaterialTheme.motionScheme
                LazyVerticalGrid(
                    columns = GridCells.Adaptive(MinCell),
                    state = state.gridState,
                    contentPadding = PaddingValues(start = 8.dp, end = 8.dp, bottom = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(2.dp),
                    horizontalArrangement = Arrangement.spacedBy(2.dp),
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
                                style = MaterialTheme.typography.labelLargeEmphasized,
                                color = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.padding(start = 8.dp, top = if (i == 0) 8.dp else 18.dp, bottom = 6.dp),
                            )
                            is GridItem.Cell -> EmojiCell(
                                index = i,
                                emoji = item.emoji,
                                press = press,
                                markerColor = markerColor,
                                pressColor = pressColor,
                                pressPath = pressPath,
                                onPick = { e ->
                                    haptics?.tap()
                                    pick(e)
                                    scope.launch { press.bounce(i, motion.fastSpatialSpec()) }
                                },
                                onShowVariants = { emoji, cell ->
                                    haptics?.longPress()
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
                IconKey(
                    width = searchWidth,
                    icon = R.drawable.ms_search,
                    iconFilled = R.drawable.ms_search_fill,
                    description = "Search emoji",
                    style = KeyStyle.Secondary,
                    onTap = onSearch,
                )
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
                .frosted(colors.secondaryContainer, CircleShape),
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

/**
 * Which cell is pressed and how squished it is. One for the whole grid, so cells don't each carry
 * their own animation and coroutine (that made fast scrolling stutter).
 */
@Stable
private class PressState {
    var index by mutableIntStateOf(-1)
    val scale = Animatable(1f)
    /** The soft shape behind a held emoji (0 = hidden, 1 = full). */
    val glow = Animatable(0f)

    suspend fun down(i: Int) {
        index = i
        scale.snapTo(1f)
        glow.snapTo(0f)
        coroutineScope {
            launch { glow.animateTo(1f, spring(dampingRatio = 0.6f, stiffness = 900f)) }
            launch { scale.animateTo(0.86f, spring(stiffness = 900f)) }
        }
    }

    suspend fun up(i: Int) {
        if (index != i) return
        coroutineScope {
            launch { glow.animateTo(0f, spring(stiffness = 600f)) }
            launch { scale.animateTo(1f, spring(dampingRatio = 0.4f, stiffness = 700f)) }
        }
    }

    suspend fun bounce(i: Int, spec: FiniteAnimationSpec<Float>) {
        index = i
        scale.snapTo(0.72f)
        coroutineScope {
            launch { glow.animateTo(0f, spring(stiffness = 500f)) }
            launch { scale.animateTo(1f, spec) }
        }
    }
}

@Composable
private fun EmojiCell(
    index: Int,
    emoji: Emoji,
    press: PressState,
    markerColor: Color,
    pressColor: Color,
    pressPath: Path,
    onPick: (String) -> Unit,
    onShowVariants: (Emoji, LayoutCoordinates) -> Unit,
) {
    val coords = remember { arrayOfNulls<LayoutCoordinates>(1) }
    val hasVariants = emoji.variants.isNotEmpty()
    val scope = rememberCoroutineScope()
    val currentEmoji by rememberUpdatedState(emoji)

    Box(
        Modifier
            .aspectRatio(1f)
            .onPlaced { coords[0] = it }
            .drawWithCache {
                val s = size.minDimension
                val shapePath = Path().apply {
                    addPath(pressPath)
                    transform(Matrix().apply { scale(s, s) })
                }
                val left = (size.width - s) / 2
                val top = (size.height - s) / 2
                val marker = Path().apply {
                    val m = 6.dp.toPx()
                    val pad = 5.dp.toPx()
                    moveTo(size.width - pad, size.height - pad - m)
                    lineTo(size.width - pad, size.height - pad)
                    lineTo(size.width - pad - m, size.height - pad)
                    close()
                }
                onDrawBehind {
                    if (press.index == index) {
                        val g = press.glow.value
                        if (g > 0.01f) {
                            withTransform({
                                translate(left, top)
                                scale(g, g, Offset(s / 2, s / 2))
                                rotate(90f * (1f - g), Offset(s / 2, s / 2))
                            }) { drawPath(shapePath, pressColor.copy(alpha = pressColor.alpha * g)) }
                        }
                    }
                    // Corner triangle, like Gboard, marking emojis that have skin tones / genders.
                    if (hasVariants) drawPath(marker, markerColor)
                }
            }
            .graphicsLayer {
                val sc = if (press.index == index) press.scale.value else 1f
                scaleX = sc
                scaleY = sc
            }
            .pointerInput(emoji, index) {
                detectTapGestures(
                    onPress = {
                        scope.launch { press.down(index) }
                        tryAwaitRelease()
                        scope.launch { press.up(index) }
                    },
                    onTap = { onPick(currentEmoji.base) },
                    // Long-press: skin tones / genders if it has them, and its name either way.
                    onLongPress = { coords[0]?.let { onShowVariants(currentEmoji, it) } },
                )
            },
        contentAlignment = Alignment.Center,
    ) {
        BasicText(emoji.base, style = EmojiTextStyle, maxLines = 1)
    }
}

/** Skin-tone / gender chooser, drawn inside the keyboard (no separate window) and kept on screen. */
@Composable
private fun VariantsBubble(req: VariantRequest, onPick: (String) -> Unit) {
    val all = req.emoji.variants.ifEmpty { listOf(req.emoji.base) }
    val info = remember(req.emoji.base) { EmojiSearch.info(req.emoji.base) }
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
                Column(Modifier.padding(8.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                    if (info != null) {
                        Text(
                            info.name.replaceFirstChar { it.uppercase() },
                            style = MaterialTheme.typography.labelLargeEmphasized,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp).widthIn(max = 260.dp),
                        )
                        if (info.keywords.isNotEmpty()) {
                            Text(
                                info.keywords.take(5).joinToString(" · "),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                modifier = Modifier.padding(horizontal = 8.dp).padding(bottom = 4.dp).widthIn(max = 260.dp),
                            )
                        }
                    }
                    rows.forEach { row ->
                        Row {
                            row.forEach { v ->
                                Box(
                                    Modifier
                                        .padding(2.dp)
                                        .size(cell)
                                        .clip(MaterialShapes.Cookie6Sided.toShape())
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

/**
 * Emoji search's field, in the toolbar while the letters type into it: back arrow and the query.
 * The matches are in [EmojiSearchResults], between this and the keys.
 */
@Composable
internal fun EmojiSearchBar(query: String, onClose: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    Row(Modifier.fillMaxWidth().height(TabsHeight), verticalAlignment = Alignment.CenterVertically) {
        Box(
            Modifier
                .size(40.dp)
                .clip(CircleShape)
                .combinedClickable(onClick = onClose),
            contentAlignment = Alignment.Center,
        ) { Icon(painterResource(R.drawable.ms_arrow_back), "Back to emoji", tint = colors.onSurfaceVariant, modifier = Modifier.size(20.dp)) }
        Row(
            Modifier
                .weight(1f)
                .height(34.dp)
                .clip(CircleShape)
                .frosted(colors.secondaryContainer, CircleShape)
                .padding(horizontal = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(painterResource(R.drawable.ms_search), null, tint = colors.onSecondaryContainer, modifier = Modifier.size(16.dp))
            Spacer(Modifier.width(6.dp))
            // A blinking cursor after what you've typed.
            val blink = remember { Animatable(1f) }
            LaunchedEffect(query) {
                blink.snapTo(1f)
                while (true) {
                    kotlinx.coroutines.delay(530)
                    blink.snapTo(if (blink.value > 0.5f) 0f else 1f)
                }
            }
            Text(
                if (query.isEmpty()) "Search" else query,
                style = MaterialTheme.typography.labelLarge,
                color = if (query.isEmpty()) colors.onSecondaryContainer.copy(alpha = 0.6f) else colors.onSecondaryContainer,
                maxLines = 1,
                overflow = androidx.compose.ui.text.style.TextOverflow.StartEllipsis,
                modifier = Modifier.weight(1f, fill = false),
            )
            Box(Modifier.width(1.5.dp).height(16.dp).graphicsLayer { alpha = blink.value }.background(colors.primary))
        }
        Spacer(Modifier.width(8.dp))
    }
}

/** The emoji page's search matches (recents before you type), so searching never leaves the emoji menu. */
@Composable
internal fun EmojiSearchResults(query: String, onPick: (String) -> Unit) {
    val context = LocalContext.current
    val colors = MaterialTheme.colorScheme
    val recents = remember { EmojiRecents(context) }
    val noto = EmojiFont.ready
    val all by produceState(EmojiData.peek(), noto) { value = EmojiData.load(context) }
    val names by produceState<Map<String, EmojiInfo>?>(null) { value = EmojiSearch.load(context) }
    val flat = remember(all) { all?.flatMap { it.emojis }.orEmpty() }
    val results = remember(query, flat, names) {
        // The same emoji can sit in two categories (or twice in recents); duplicate keys crash the grid.
        runCatching {
            if (query.isBlank() || names == null) recents.get().map { Emoji(it, emptyList()) } else EmojiSearch.search(query, flat)
        }.getOrDefault(emptyList()).distinctBy { it.base }
    }
    val haptics = LocalKeyHaptics.current
    Box(Modifier.fillMaxWidth().height(SearchResultsHeight), contentAlignment = Alignment.Center) {
        if (results.isEmpty()) {
            Text(
                if (query.isBlank()) "Type to search emoji" else "No emoji found",
                style = MaterialTheme.typography.labelLarge,
                color = colors.onSurfaceVariant,
            )
            return@Box
        }
        LazyVerticalGrid(
            columns = GridCells.Adaptive(MinCell),
            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp),
            modifier = Modifier.fillMaxSize(),
        ) {
            items(results.size, key = { "$it:${results[it].base}" }) { i ->
                val e = results[i].base
                Box(
                    Modifier
                        .aspectRatio(1f)
                        .clip(MaterialShapes.Cookie6Sided.toShape())
                        .combinedClickable(onClick = {
                            haptics?.tap()
                            onPick(e)
                            recents.add(e)
                        }),
                    contentAlignment = Alignment.Center,
                ) { BasicText(e, style = EmojiTextStyle, maxLines = 1) }
            }
        }
    }
}
