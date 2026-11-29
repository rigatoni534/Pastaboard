package com.rigatoni534.pastaboard.ime

import android.view.inputmethod.EditorInfo
import androidx.annotation.DrawableRes
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.waitForUpOrCancellation
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.ui.composed
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.drawscope.Stroke
import com.rigatoni534.pastaboard.touch.TouchModel
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.input.pointer.AwaitPointerEventScope
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onPlaced
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.rigatoni534.pastaboard.R
import com.rigatoni534.pastaboard.ime.emoji.EmojiCategoryBar
import com.rigatoni534.pastaboard.ime.emoji.EmojiPanel
import com.rigatoni534.pastaboard.ime.emoji.rememberEmojiPanelState

sealed interface Key {
    data class Char(val text: String) : Key
    data object Backspace : Key
    data object Space : Key
    data object Enter : Key
}

// Measured from Gboard on a 1080px-wide, 450dpi screen.
private val BaseKeyHeight = 51.dp
private val BaseRowGap = 11.dp
internal val KeyGap = 6.dp

/** Keyboard height multiplier from the resize tool. */
internal val LocalKeyScale = compositionLocalOf { 1f }
internal val KeyHeight: Dp @Composable get() = BaseKeyHeight * LocalKeyScale.current
internal val RowGap: Dp @Composable get() = BaseRowGap * LocalKeyScale.current
private val SidePad = 5.dp
private val TopPad = 9.dp
private val BottomPad = 14.dp
private const val SlotsPerRow = 10
private const val DoubleTapMs = 350L
private const val RepeatDelayMs = 400L
private const val RepeatIntervalMs = 50L

/** Total height of the key area (4 rows), shared with every panel so switching never jumps. */
internal val KeyAreaHeight: Dp @Composable get() = KeyHeight * 4 + RowGap * 3

private enum class Page { Letters, Symbols, MoreSymbols, Emoji }
private enum class ShiftState { Off, Once, Locked }
internal enum class KeyStyle { Normal, Secondary, Accent, Ghost }

private data class CharKey(val char: String, val hint: String? = null)

private fun keys(chars: String, hints: String? = null) =
    chars.mapIndexed { i, c -> CharKey(c.toString(), hints?.getOrNull(i)?.toString()) }

private val letterRows = listOf(
    keys("qwertyuiop", "1234567890"),
    keys("asdfghjkl", "@#\$_&-+()"),
    keys("zxcvbnm", "*\"':;!?"),
)
private val symbolRows = listOf(keys("1234567890"), keys("@#\$_&-+()/"), keys("*\"':;!?"))
private val moreSymbolRows = listOf(keys("~`|•√π÷×¶∆"), keys("£¢€¥^°={}\\"), keys("%©®™✓[]"))

/** Whether pressing a character key shows a preview bubble (long-press bubbles always show). */
internal val LocalShowPressPreview = staticCompositionLocalOf { true }

/**
 * The keyboard itself. Also used by the in-app touch trainer ([showHitboxes] draws each key's
 * learned touch area, [allowEmoji] hides the emoji key there).
 */
@Composable
internal fun KeyboardLayout(
    enterAction: Int,
    useLetterModel: Boolean,
    wordSoFar: () -> String,
    observer: TouchObserver?,
    showHitboxes: Boolean = false,
    allowEmoji: Boolean = true,
    bottomInsets: Boolean = true,
    /**
     * Toolbar above the keys (null in the trainer). It's handed the emoji category tabs to show
     * instead of its tools while the emoji page is open.
     */
    topBar: (@Composable (emojiTabs: (@Composable () -> Unit)?) -> Unit)? = null,
    /** Number-only field: show the dialer numpad instead of the letters. */
    numpad: NumpadMode? = null,
    /** A panel (clipboard, voice, ...) shown instead of the keys; gets the width of a 1.5-key button. */
    panel: (@Composable (sideKeyWidth: Dp) -> Unit)? = null,
    onKey: (Key) -> Unit,
) {
    var page by remember { mutableStateOf(Page.Letters) }
    var shift by remember { mutableStateOf(ShiftState.Off) }
    var lastShiftTap by remember { mutableLongStateOf(0L) }

    fun onShift() {
        val now = System.currentTimeMillis()
        shift = when (shift) {
            ShiftState.Off -> ShiftState.Once
            ShiftState.Once -> if (now - lastShiftTap < DoubleTapMs) ShiftState.Locked else ShiftState.Off
            ShiftState.Locked -> ShiftState.Off
        }
        lastShiftTap = now
    }

    fun type(text: String) {
        onKey(Key.Char(text))
        if (shift == ShiftState.Once) shift = ShiftState.Off
    }

    val emojiState = if (page == Page.Emoji && panel == null && numpad == null) rememberEmojiPanelState() else null
    val emojiTabs: (@Composable () -> Unit)? = if (emojiState != null) ({ EmojiCategoryBar(emojiState) }) else null

    Surface(color = MaterialTheme.colorScheme.surfaceContainer) {
        Column(Modifier.fillMaxWidth().then(if (bottomInsets) Modifier.navigationBarsPadding() else Modifier)) {
        topBar?.invoke(emojiTabs)
        BoxWithConstraints(
            Modifier
                .fillMaxWidth()
                .padding(start = SidePad, end = SidePad, top = if (topBar != null) 2.dp else TopPad, bottom = BottomPad),
        ) {
            // One "slot" = one letter key plus its gap, so every row lines up on the same grid.
            val slot = (maxWidth + KeyGap) / SlotsPerRow
            fun span(slots: Float): Dp = slot * slots - KeyGap
            val motion = MaterialTheme.motionScheme

            if (panel != null) {
                Box(Modifier.fillMaxWidth().height(KeyAreaHeight)) { panel(span(1.5f)) }
                return@BoxWithConstraints
            }
            if (numpad != null) {
                Numpad(numpad, enterAction, onKey)
                return@BoxWithConstraints
            }

            AnimatedContent(
                targetState = page == Page.Emoji,
                transitionSpec = {
                    (fadeIn(motion.defaultEffectsSpec()) + scaleIn(motion.defaultSpatialSpec(), initialScale = 0.94f)) togetherWith
                        fadeOut(motion.fastEffectsSpec())
                },
                label = "page",
            ) { emoji ->
                if (emoji) {
                    EmojiPanel(
                        state = emojiState ?: return@AnimatedContent,
                        height = KeyAreaHeight,
                        sideKeyWidth = span(1.5f),
                        onEmoji = { onKey(Key.Char(it)) },
                        onSpace = { onKey(Key.Space) },
                        onAbc = { page = Page.Letters },
                        onBackspace = { onKey(Key.Backspace) },
                    )
                    return@AnimatedContent
                }

                val rows = when (page) {
                    Page.Symbols -> symbolRows
                    Page.MoreSymbols -> moreSymbolRows
                    else -> letterRows
                }
                val caps = page == Page.Letters && shift != ShiftState.Off
                val registry = remember { KeyRegistry() }
                val touch = rememberKeyTouchModifier(
                    registry = registry,
                    wordSoFar = { if (useLetterModel && page == Page.Letters) wordSoFar() else null },
                    observer = observer,
                )

                CompositionLocalProvider(LocalKeyRegistry provides registry) {
                Column(
                    modifier = touch.then(if (showHitboxes) Modifier.hitboxOverlay(registry) else Modifier),
                    verticalArrangement = Arrangement.spacedBy(RowGap),
                ) {
                    // Rows 1 and 2: character keys (row 2 of the letter page is inset by half a key).
                    for (i in 0..1) {
                        val inset = if (page == Page.Letters && i == 1) slot / 2 else 0.dp
                        KeyRow(Modifier.padding(start = inset)) {
                            rows[i].forEach { k -> CharacterKey(k, caps, span(1f), ::type) }
                        }
                    }

                    // Row 3: modifier key, characters, backspace.
                    KeyRow {
                        when (page) {
                            Page.Letters -> {
                                val locked = shift == ShiftState.Locked
                                IconKey(
                                    width = span(1.5f),
                                    icon = if (locked) R.drawable.ms_shift_lock else R.drawable.ms_shift,
                                    iconFilled = if (locked) R.drawable.ms_shift_lock_fill else R.drawable.ms_shift_fill,
                                    description = "Shift",
                                    style = if (shift != ShiftState.Off) KeyStyle.Accent else KeyStyle.Secondary,
                                    active = shift != ShiftState.Off,
                                    id = "shift",
                                    onTap = ::onShift,
                                )
                            }
                            Page.Symbols -> LabelKey("=\\<", span(1.5f), id = "mode") { page = Page.MoreSymbols }
                            else -> LabelKey("?123", span(1.5f), id = "mode") { page = Page.Symbols }
                        }
                        rows[2].forEach { k -> CharacterKey(k, caps, span(1f), ::type) }
                        IconKey(
                            width = span(1.5f),
                            icon = R.drawable.ms_backspace,
                            iconFilled = R.drawable.ms_backspace_fill,
                            description = "Backspace",
                            style = KeyStyle.Secondary,
                            repeat = true,
                            id = "backspace",
                        ) { onKey(Key.Backspace) }
                    }

                    // Bottom row.
                    KeyRow {
                        if (page == Page.Letters) {
                            LabelKey("?123", span(1.5f), pill = true, id = "page") { page = Page.Symbols }
                        } else {
                            LabelKey("ABC", span(1.5f), pill = true, id = "page") { page = Page.Letters }
                        }
                        CharacterKey(CharKey(","), false, span(1f), ::type, KeyStyle.Secondary)
                        if (allowEmoji) {
                            IconKey(
                                width = span(1f),
                                icon = R.drawable.ms_sentiment_satisfied,
                                iconFilled = R.drawable.ms_sentiment_satisfied_fill,
                                description = "Emoji",
                                style = KeyStyle.Ghost,
                                id = "emoji",
                            ) { page = Page.Emoji }
                            SpaceKey(span(4f), id = "space") { onKey(Key.Space) }
                        } else {
                            SpaceKey(span(5f) + KeyGap, id = "space") { onKey(Key.Space) }
                        }
                        CharacterKey(CharKey("."), false, span(1f), ::type, KeyStyle.Secondary)
                        val (enterIcon, enterIconFilled) = enterIcons(enterAction)
                        IconKey(
                            width = span(1.5f),
                            icon = enterIcon,
                            iconFilled = enterIconFilled,
                            description = "Enter",
                            style = KeyStyle.Accent,
                            pill = true,
                            id = "enter",
                        ) { onKey(Key.Enter) }
                    }
                }
                }
            }
        }
        }
    }
}

internal fun enterIcons(action: Int): Pair<Int, Int> = when (action) {
    EditorInfo.IME_ACTION_SEARCH -> R.drawable.ms_search to R.drawable.ms_search_fill
    EditorInfo.IME_ACTION_SEND -> R.drawable.ms_send to R.drawable.ms_send_fill
    EditorInfo.IME_ACTION_GO, EditorInfo.IME_ACTION_NEXT -> R.drawable.ms_arrow_forward to R.drawable.ms_arrow_forward_fill
    EditorInfo.IME_ACTION_DONE -> R.drawable.ms_check to R.drawable.ms_check_fill
    else -> R.drawable.ms_keyboard_return to R.drawable.ms_keyboard_return_fill
}

@Composable
internal fun KeyRow(modifier: Modifier = Modifier, content: @Composable RowScope.() -> Unit) {
    Row(
        modifier.fillMaxWidth().height(KeyHeight),
        horizontalArrangement = Arrangement.spacedBy(KeyGap),
        content = content,
    )
}

/** A character key; long-press types its hint (shown in the top-right corner), like Gboard. */
@Composable
private fun CharacterKey(
    key: CharKey,
    caps: Boolean,
    width: Dp,
    onType: (String) -> Unit,
    style: KeyStyle = KeyStyle.Normal,
) {
    val text = if (caps) key.char.uppercase() else key.char
    KeyBase(
        width = width,
        style = style,
        id = "c:" + key.char,
        modelKey = key.char.lowercase(),
        onTap = { onType(text) },
        onLongPress = key.hint?.let { hint -> { onType(hint) } },
        pressPreview = text,
        longPressPreview = key.hint,
    ) {
        Text(text, fontSize = 24.sp, style = MaterialTheme.typography.titleLarge)
        if (key.hint != null) {
            Text(
                key.hint,
                fontSize = 10.sp,
                lineHeight = 10.sp,
                color = LocalContentColor.current.copy(alpha = 0.75f),
                modifier = Modifier.align(Alignment.TopEnd).padding(top = 3.dp, end = 4.dp),
            )
        }
    }
}

@Composable
internal fun SpaceKey(width: Dp, id: String? = null, onTap: () -> Unit) {
    KeyBase(width, KeyStyle.Normal, id = id, onTap = onTap) {}
}

@Composable
internal fun LabelKey(label: String, width: Dp, pill: Boolean = false, id: String? = null, onTap: () -> Unit) {
    KeyBase(width, KeyStyle.Secondary, pill = pill, id = id, onTap = onTap) {
        Text(label, fontSize = 16.sp, style = MaterialTheme.typography.labelLarge)
    }
}

/** Icon key: Material Symbols Rounded, outlined at rest, filled while pressed or [active]. */
@Composable
internal fun IconKey(
    width: Dp,
    @DrawableRes icon: Int,
    @DrawableRes iconFilled: Int,
    description: String,
    style: KeyStyle = KeyStyle.Normal,
    active: Boolean = false,
    pill: Boolean = false,
    repeat: Boolean = false,
    id: String? = null,
    onTap: () -> Unit,
) {
    KeyBase(width, style, pill = pill, repeat = repeat, id = id, onTap = onTap) { pressed ->
        Icon(
            painter = painterResource(if (pressed || active) iconFilled else icon),
            contentDescription = description,
            modifier = Modifier.size(26.dp),
        )
    }
}

/**
 * Shared key container. Corners morph toward square while pressed, driven by the Expressive
 * motion scheme. Supports tap, long-press, hold-to-repeat (backspace), and preview bubbles.
 */
@Composable
internal fun KeyBase(
    width: Dp,
    style: KeyStyle,
    id: String? = null,
    modelKey: String? = null,
    pill: Boolean = false,
    repeat: Boolean = false,
    onTap: () -> Unit,
    onLongPress: (() -> Unit)? = null,
    pressPreview: String? = null,
    longPressPreview: String? = null,
    content: @Composable BoxScope.(pressed: Boolean) -> Unit,
) {
    val registry = LocalKeyRegistry.current
    if (registry != null && id != null) {
        RegisteredKey(
            registry, id, modelKey, width, style, pill, repeat,
            onTap, onLongPress, pressPreview, longPressPreview, content,
        )
        return
    }
    var pressed by remember { mutableStateOf(false) }
    val haptics = LocalKeyHaptics.current
    val previews = LocalKeyPreview.current
    val showPressPreview = LocalShowPressPreview.current
    val tap by rememberUpdatedState(onTap)
    val longPress by rememberUpdatedState(onLongPress)
    val pressText by rememberUpdatedState(pressPreview)
    val longText by rememberUpdatedState(longPressPreview)
    val coords = remember { arrayOfNulls<LayoutCoordinates>(1) }

    KeyVisual(
        width = width,
        style = style,
        pill = pill,
        pressed = pressed,
        modifier = Modifier
            .onPlaced { coords[0] = it }
            .pointerInput(repeat) {
                awaitEachGesture {
                    awaitFirstDown(requireUnconsumed = false)
                    pressed = true
                    haptics?.tap()
                    val bounds = coords[0]?.takeIf { it.isAttached }?.boundsInRoot()
                    var previewId = -1L
                    if (showPressPreview && bounds != null) {
                        pressText?.let { previewId = previews?.show(it, bounds) ?: -1L }
                    }
                    try {
                        val lp = longPress
                        when {
                            repeat -> {
                                tap()
                                var result = finishedWithin(RepeatDelayMs)
                                while (result == null) {
                                    tap()
                                    haptics?.tap()
                                    result = finishedWithin(RepeatIntervalMs)
                                }
                            }
                            lp != null -> when (finishedWithin(viewConfiguration.longPressTimeoutMillis)) {
                                true -> tap()
                                null -> {
                                    val alt = longText
                                    if (alt != null && bounds != null) {
                                        previewId = previews?.show(alt, bounds, alternate = true) ?: -1L
                                    }
                                    haptics?.longPress()
                                    // Type the alternate on release, so the bubble shows what you'll get.
                                    if (waitForUpOrCancellation() != null) lp()
                                }
                                false -> Unit
                            }
                            else -> if (waitForUpOrCancellation() != null) tap()
                        }
                    } finally {
                        pressed = false
                        previews?.hide(previewId)
                    }
                }
            },
        content = content,
    )
}

/** How a key looks. Corners morph toward square while pressed (Expressive motion scheme). */
@Composable
private fun KeyVisual(
    width: Dp,
    style: KeyStyle,
    pill: Boolean,
    pressed: Boolean,
    modifier: Modifier,
    content: @Composable BoxScope.(pressed: Boolean) -> Unit,
) {
    val restCorner = if (pill) KeyHeight / 2 else 8.dp
    val pressedCorner = if (pill) 14.dp else 4.dp
    val corner by animateDpAsState(
        targetValue = if (pressed) pressedCorner else restCorner,
        animationSpec = MaterialTheme.motionScheme.fastSpatialSpec(),
        label = "keyCorner",
    )

    val colors = MaterialTheme.colorScheme
    val (container, onContainer) = when (style) {
        KeyStyle.Accent -> colors.primary to colors.onPrimary
        KeyStyle.Secondary -> colors.secondaryContainer to colors.onSecondaryContainer
        KeyStyle.Normal -> colors.surfaceContainerHighest to colors.onSurface
        KeyStyle.Ghost -> Color.Transparent to colors.onSurfaceVariant
    }
    val background = when {
        !pressed -> container
        style == KeyStyle.Ghost -> colors.surfaceContainerHighest
        else -> lerp(container, onContainer, 0.12f)
    }

    Box(
        modifier = Modifier
            .width(width)
            .fillMaxSize()
            .then(modifier)
            .clip(RoundedCornerShape(corner))
            .background(background),
        contentAlignment = Alignment.Center,
    ) {
        CompositionLocalProvider(LocalContentColor provides onContainer) {
            content(pressed)
        }
    }
}

/** A key whose touches are handled centrally (see [rememberKeyTouchModifier]). */
@Composable
private fun RegisteredKey(
    registry: KeyRegistry,
    id: String,
    modelKey: String?,
    width: Dp,
    style: KeyStyle,
    pill: Boolean,
    repeat: Boolean,
    onTap: () -> Unit,
    onLongPress: (() -> Unit)?,
    pressPreview: String?,
    longPressPreview: String?,
    content: @Composable BoxScope.(pressed: Boolean) -> Unit,
) {
    val entry = remember(registry, id) { KeyRegistry.Entry(id) }
    entry.modelKey = modelKey
    entry.onTap = onTap
    entry.onLongPress = onLongPress
    entry.repeat = repeat
    entry.pressPreview = pressPreview
    entry.longPressPreview = longPressPreview
    DisposableEffect(registry, id) {
        registry.entries[id] = entry
        onDispose {
            if (registry.entries[id] === entry) registry.entries.remove(id)
            registry.pressed.remove(id)
        }
    }
    KeyVisual(
        width = width,
        style = style,
        pill = pill,
        pressed = registry.pressed[id] == true,
        modifier = Modifier.onPlaced { entry.coords = it },
        content = content,
    )
}

/**
 * Trainer view: draws each character key's learned touch area (1 standard deviation) and center,
 * so you can watch the hitboxes adapt.
 */
private fun Modifier.hitboxOverlay(registry: KeyRegistry): Modifier = composed {
    val color = MaterialTheme.colorScheme.tertiary
    val container = remember { arrayOfNulls<LayoutCoordinates>(1) }
    this
        .onPlaced { container[0] = it }
        .drawWithContent {
            drawContent()
            @Suppress("UNUSED_VARIABLE") val v = TouchModel.version // redraw when the model learns
            val c = container[0]?.takeIf { it.isAttached } ?: return@drawWithContent
            registry.entries.values.forEach { e ->
                val key = e.modelKey ?: return@forEach
                val coords = e.coords?.takeIf { it.isAttached } ?: return@forEach
                val r = c.localBoundingBoxOf(coords)
                val est = TouchModel.estimate(key)
                val center = Offset(r.center.x + est.mx * r.width, r.center.y + est.my * r.height)
                val rx = est.sx * r.width
                val ry = est.sy * r.height
                drawOval(
                    color = color.copy(alpha = 0.18f),
                    topLeft = Offset(center.x - rx, center.y - ry),
                    size = Size(rx * 2, ry * 2),
                )
                drawOval(
                    color = color,
                    topLeft = Offset(center.x - rx, center.y - ry),
                    size = Size(rx * 2, ry * 2),
                    style = Stroke(width = 1.5.dp.toPx()),
                )
                drawCircle(color, radius = 2.5.dp.toPx(), center = center)
            }
        }
}

/** null = still held after [ms]; true = released; false = cancelled (slid off / interrupted). */
private suspend fun AwaitPointerEventScope.finishedWithin(ms: Long): Boolean? =
    withTimeoutOrNull(ms) { waitForUpOrCancellation() != null }
