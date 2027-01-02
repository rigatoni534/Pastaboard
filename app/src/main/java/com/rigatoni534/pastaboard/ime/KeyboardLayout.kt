package com.rigatoni534.pastaboard.ime

import androidx.graphics.shapes.TransformResult
import kotlin.math.roundToInt
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.core.snap
import androidx.compose.animation.animateColorAsState
import com.rigatoni534.pastaboard.settings.DefaultKeyHeightFraction
import com.rigatoni534.pastaboard.settings.DefaultKeyGap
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
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.draw.shadow
import androidx.compose.foundation.border
import androidx.compose.animation.core.spring
import com.rigatoni534.pastaboard.ui.theme.LocalUltraExpressive
import com.rigatoni534.pastaboard.ui.theme.LocalUltraMax
import com.rigatoni534.pastaboard.ui.MorphShape
import com.rigatoni534.pastaboard.settings.KeyShape
import androidx.graphics.shapes.rectangle
import androidx.graphics.shapes.RoundedPolygon
import androidx.graphics.shapes.Morph
import androidx.graphics.shapes.CornerRounding
import androidx.compose.material3.MaterialShapes
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.runtime.DisposableEffect
import androidx.compose.ui.composed
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.drawscope.Stroke
import com.rigatoni534.pastaboard.touch.TouchModel
import com.rigatoni534.pastaboard.text.GlidePath
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.collectAsState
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
import com.kyant.backdrop.backdrops.layerBackdrop
import com.rigatoni534.pastaboard.ui.liquidGlass
import com.rigatoni534.pastaboard.ime.emoji.EmojiSearchBar
import com.rigatoni534.pastaboard.ime.emoji.EmojiSearchResults
import com.rigatoni534.pastaboard.ime.emoji.rememberEmojiPanelState

sealed interface Key {
    data class Char(val text: String) : Key
    data object Backspace : Key
    data object Space : Key
    data object Enter : Key
    /** Move the caret [steps] characters (negative = left); [select] extends the selection. */
    data class MoveCursor(val steps: Int, val select: Boolean) : Key
}

// Measured from Gboard on a 1080px-wide, 450dpi screen.
private val BaseKeyHeight = 51.dp
private val BaseRowGap = 11.dp
internal val KeyGap: Dp @Composable get() = LocalStyleSheet.current.dp("key.gap") ?: LocalKeyAppearance.current.keyGap.dp

/** Keyboard height multiplier from the resize tool. */
internal val LocalKeyScale = compositionLocalOf { 1f }
/** One row: a key plus the gap below it. Key size splits it between the two. */
private val RowPitch: Dp @Composable get() = (BaseKeyHeight + BaseRowGap) * LocalKeyScale.current
internal val KeyHeight: Dp @Composable get() = RowPitch * LocalKeyAppearance.current.keyHeightFraction
internal val RowGap: Dp @Composable get() = LocalStyleSheet.current.dp("row.gap") ?: (RowPitch - KeyHeight)
private val SidePad = 5.dp
private val TopPad = 9.dp
private val BottomPad = 14.dp
private const val SlotsPerRow = 10
private const val DoubleTapMs = 350L
private const val RepeatDelayMs = 400L
private const val RepeatIntervalMs = 50L

/** Total height of the key area (4 rows), shared with every panel so switching never jumps. */
internal val KeyAreaHeight: Dp @Composable get() {
    val rows = if (LocalKeyAppearance.current.numberRow) 5 else 4
    return KeyHeight * rows + RowGap * (rows - 1)
}

/** Key look & feel from settings (shape, hint labels, number row, long-press delay). */
data class KeyAppearance(
    val shape: KeyShape = KeyShape.Rounded,
    val hints: Boolean = true,
    val numberRow: Boolean = false,
    val longPressMs: Long = 300L,
    /** Space between keys in a row, in dp. */
    val keyGap: Float = DefaultKeyGap,
    /** Share of each row the key fills top to bottom. */
    val keyHeightFraction: Float = DefaultKeyHeightFraction,
    /** With [numberRow], symbol pages get a fifth row of symbols instead of stretching four. */
    val symbolRow: Boolean = true,
    /** Liquid glass keys over a colorful layer. */
    val liquidGlass: Boolean = false,
    /** Which letters go where (Experimental: More layouts). */
    val layout: LetterLayout = LetterLayouts.Qwerty,
    /** Draw a line behind your finger while gliding. */
    val glideTrail: Boolean = true,
    /** What's on the space bar: "none", "word" or "line". */
    val spaceLabel: String = "none",
)

internal val LocalKeyAppearance = staticCompositionLocalOf { KeyAppearance() }

/** ULTRAEXPRESSIVE: keys turn into one of these when pressed. */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
private val UltraMaxMorphs by lazy {
    val rect = RoundedPolygon.rectangle(width = 2f, height = 2f, rounding = CornerRounding(0.45f)).normalized()
    listOf(MaterialShapes.Clover4Leaf, MaterialShapes.Sunny, MaterialShapes.SoftBurst, MaterialShapes.Cookie6Sided, MaterialShapes.Flower)
        .map { Morph(rect, it) }
}

/** Rounded rectangle -> 4-sided cookie: what keys turn into when pressed in Ultra Expressive. */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
private val UltraKeyMorph by lazy {
    Morph(RoundedPolygon.rectangle(width = 2f, height = 2f, rounding = CornerRounding(0.45f)).normalized(), MaterialShapes.Cookie4Sided)
}

/** A pill twice as wide as it's tall, squeezed into the square that shapes are stretched from. */
private val WidePill by lazy {
    RoundedPolygon.rectangle(width = 4f, height = 2f, rounding = CornerRounding(1f))
        .transformed { x, y -> TransformResult(x / 2f, y) }.normalized()
}

private enum class Page { Letters, Symbols, MoreSymbols, Emoji }
private enum class ShiftState { Off, Once, Locked }
/** How a glided word should be capitalized. */
enum class GlideCaps { None, First, All }
enum class KeyStyle { Normal, Secondary, Accent, Ghost }

private data class CharKey(val char: String, val hint: String? = null)

private fun keys(chars: String, hints: String? = null) =
    chars.mapIndexed { i, c -> CharKey(c.toString(), hints?.getOrNull(i)?.toString()) }

/** Numbers and symbols sit in the same places on every letter layout. */
private fun letterRows(layout: LetterLayout) = listOf(
    keys(layout.rows[0], "1234567890"),
    keys(layout.rows[1], "@#\$_&-+()"),
    keys(layout.rows[2], "*\"':;!?"),
)
private val symbolRows = listOf(keys("1234567890"), keys("@#\$_&-+()/"), keys("*\"':;!?"))
private val numberRowKeys = keys("1234567890")
/** The extra top rows of the symbol pages, with the number row on. */
private val extraSymbolKeys = keys("%^~|<>[]{}")
private val extraMoreSymbolKeys = keys("¡¿«»§…–—·‰")
private val moreSymbolRows = listOf(keys("~`|•√π÷×¶∆"), keys("£¢€¥^°={}\\"), keys("%©®™✓[]"))

/**
 * What long-pressing a key offers, like Gboard: accents on letters, related symbols on the symbol
 * pages. Letters also keep their number or symbol hint as the first choice.
 */
internal val KeyAlternates: Map<String, List<String>> = buildMap {
    fun alt(key: String, options: String) { put(key, options.split(' ').filter { it.isNotEmpty() }) }
    // Letters
    alt("a", "à á â ä æ ã å ā")
    alt("c", "ç ć č")
    alt("d", "ď ð")
    alt("e", "è é ê ë ē ė ę")
    alt("g", "ğ")
    alt("i", "î ï í ī į ì")
    // Brackets: k and l hold ( and ), so < and > sit right next to them.
    alt("k", "<")
    alt("l", "> ł")
    alt("n", "ñ ń ň")
    alt("o", "ô ö ò ó œ ø ō õ")
    alt("r", "ř")
    alt("s", "ß ś š ş")
    alt("t", "ť þ")
    alt("u", "û ü ù ú ū ů")
    alt("y", "ÿ ý")
    alt("z", "ž ź ż")
    // Numbers
    alt("1", "¹ ½ ⅓ ¼ ⅛")
    alt("2", "² ⅔")
    alt("3", "³ ¾ ⅜")
    alt("4", "⁴")
    alt("5", "⅝")
    alt("7", "⅞")
    alt("0", "ⁿ ∅ °")
    // Symbols
    val money = "¢ £ € ¥ ₹ ₩ ₽ ₿ \$"
    alt("\$", money)
    alt("£", money)
    alt("€", money)
    alt("¥", money)
    alt("¢", money)
    alt("#", "№")
    alt("&", "§ ¶")
    alt("-", "_ – — ·")
    alt("_", "– —")
    alt("+", "± ∓")
    alt("(", "< [ {")
    alt(")", "> ] }")
    alt("/", "\\ ÷ |")
    alt("*", "† ‡ ★ × •")
    alt("\"", "“ ” „ « »")
    alt("'", "‘ ’ ‚ ‹ › `")
    alt("!", "¡ ‼")
    alt("?", "¿ ‽")
    alt("%", "‰ ℅")
    alt("^", "↑ ↓ ← →")
    alt("~", "≈ ∼")
    alt("<", "≤ « ‹")
    alt(">", "≥ » ›")
    alt("=", "≠ ≈ ≡ ∞")
    alt("[", "{ (")
    alt("]", "} )")
    alt("{", "[ (")
    alt("}", "] )")
    alt("|", "¦ ‖")
    alt("π", "Π ∏ φ θ Ω")
    alt("√", "∛ ∜ ∑ ∫")
    alt("•", "· ○ ♪ ♥ ♠ ♦ ♣")
    alt("÷", "/ ⁄")
    alt("×", "* ·")
    alt("¶", "§")
    alt("∆", "∇ ∂")
    alt("°", "′ ″ ℃ ℉")
    alt("✓", "✔ ✗ ✘ ☐ ☑")
    alt("©", "® ℗")
    alt("™", "℠")
    alt("…", "⋯")
    alt("–", "— -")
    alt("—", "– -")
    alt("·", "• ∙")
    alt("¡", "!")
    alt("¿", "?")
    alt("«", "» ‹ ›")
    alt("»", "« › ‹")
    alt("§", "¶")
    alt("‰", "% ‱")
}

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
    /** Turn shift on for the next letter (start of a sentence). */
    autoCaps: Boolean = false,
    /** Identifies [panel] so switching panels animates. */
    panelKey: Any? = null,
    /** A panel (clipboard, voice, ...) shown instead of the keys; gets the width of a 1.5-key button. */
    panel: (@Composable (sideKeyWidth: Dp) -> Unit)? = null,
    /** Drawn over the letter and symbol keys (burgers, when the keyboard is hot). */
    overKeys: (@Composable (Modifier) -> Unit)? = null,
    /** Glide typing: a finger swiped across the letters. Null turns gliding off. */
    onGlide: ((path: GlidePath, caps: GlideCaps) -> Unit)? = null,
    /** Shown instead of the toolbar and keys: a much shorter keyboard (voice typing). */
    mini: (@Composable () -> Unit)? = null,
    onKey: (Key) -> Unit,
) {
    var page by remember { mutableStateOf(Page.Letters) }
    var shift by remember { mutableStateOf(ShiftState.Off) }
    var lastShiftTap by remember { mutableLongStateOf(0L) }
    var autoShifted by remember { mutableStateOf(false) }
    // Emoji search: while this isn't null, the letters type into it instead of the text field.
    var emojiQuery by remember { mutableStateOf<String?>(null) }
    val sendKey = onKey
    @Suppress("NAME_SHADOWING")
    val onKey: (Key) -> Unit = { k ->
        val q = emojiQuery
        if (q == null || page == Page.Emoji) {
            sendKey(k)
        } else {
            when (k) {
                is Key.Char -> emojiQuery = q + k.text.lowercase()
                Key.Space -> if (q.isNotEmpty() && !q.endsWith(" ")) emojiQuery = "$q "
                Key.Backspace -> if (q.isEmpty()) {
                    emojiQuery = null
                    page = Page.Emoji
                } else {
                    emojiQuery = q.dropLast(1)
                }
                Key.Enter -> {
                    emojiQuery = null
                    page = Page.Emoji
                }
                else -> Unit
            }
        }
    }

    // Auto-capitalization: shift on at the start of a sentence, off again once you've moved on.
    LaunchedEffect(autoCaps) {
        if (autoCaps && shift == ShiftState.Off) {
            shift = ShiftState.Once
            autoShifted = true
        } else if (!autoCaps && autoShifted && shift == ShiftState.Once) {
            shift = ShiftState.Off
            autoShifted = false
        }
    }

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
        autoShifted = false
    }

    // Gliding is for words in the text field: not for emoji search, and not on the symbol pages.
    val glide: ((GlidePath) -> Unit)? = onGlide?.takeIf { page == Page.Letters && emojiQuery == null }?.let { send ->
        { path ->
            send(path, when (shift) { ShiftState.Off -> GlideCaps.None; ShiftState.Once -> GlideCaps.First; ShiftState.Locked -> GlideCaps.All })
            if (shift == ShiftState.Once) shift = ShiftState.Off
            autoShifted = false
        }
    }

    val emojiState = if (page == Page.Emoji && panel == null && numpad == null) rememberEmojiPanelState() else null
    val searching = emojiQuery != null && page != Page.Emoji && panel == null && numpad == null
    val emojiTabs: (@Composable () -> Unit)? = when {
        emojiState != null -> ({ EmojiCategoryBar(emojiState) })
        searching -> ({
            EmojiSearchBar(
                query = emojiQuery.orEmpty(),
                onClose = {
                    emojiQuery = null
                    page = Page.Emoji
                },
            )
        })
        else -> null
    }

    val keyboardBg = LocalStyleSheet.current.color("keyboard.background") ?: MaterialTheme.colorScheme.surfaceContainer
    // Liquid glass: the background goes into a layer that the keys bend and blur.
    val glassLayer = if (LocalKeyAppearance.current.liquidGlass) com.kyant.backdrop.backdrops.rememberLayerBackdrop() else null
    Surface(color = keyboardBg) {
        Box {
            if (glassLayer != null) {
                val bd = LocalKeyboardBackdrop.current
                Box(
                    Modifier
                        .matchParentSize()
                        .layerBackdrop(glassLayer)
                        .keyboardBackdrop(bd, keyboardBg),
                ) {
                    // A picture of your own wins; otherwise colorful blobs for the glass to bend.
                    if (bd == null) com.rigatoni534.pastaboard.ui.LiquidGlassBackground(MaterialTheme.colorScheme, Modifier.matchParentSize(), keyboardBg)
                    bd?.takeIf { it.live }?.let { LiveShapesBackdrop(it, Modifier.matchParentSize()) }
                }
            } else {
                // Expressive background: Home's jelly shapes bouncing around behind the keys.
                LocalKeyboardBackdrop.current?.takeIf { it.live }?.let { LiveShapesBackdrop(it, Modifier.matchParentSize()) }
            }
            CompositionLocalProvider(com.rigatoni534.pastaboard.ui.LocalLiquidGlass provides glassLayer) {
            Column(
                Modifier
                    .fillMaxWidth()
                    .keyboardBackdrop(LocalKeyboardBackdrop.current, keyboardBg)
                    .backgroundHeat(LocalKeyboardHeat.current)
                    .then(if (bottomInsets) Modifier.navigationBarsPadding() else Modifier),
            ) {
            if (mini != null) mini() else {
            topBar?.invoke(emojiTabs)
            // Searching makes the keyboard taller: the emoji page's results stay above the letters.
            if (searching) EmojiSearchResults(emojiQuery.orEmpty()) { sendKey(Key.Char(it)) }
            BoxWithConstraints(
                Modifier
                    .fillMaxWidth()
                    .padding(start = SidePad, end = SidePad, top = if (topBar != null) 2.dp else TopPad, bottom = BottomPad),
            ) {
                // One "slot" = one letter key plus its gap, so every row lines up on the same grid.
                val gap = KeyGap
                val slot = (maxWidth + gap) / SlotsPerRow
                fun span(slots: Float): Dp = slot * slots - gap
                val motion = MaterialTheme.motionScheme

                // Remember each panel's content so the outgoing one can still draw while it animates away.
                val panels = remember { HashMap<Any, @Composable (Dp) -> Unit>() }
                val target: Any = when {
                    panel != null -> (panelKey ?: "panel").also { panels[it] = panel }
                    numpad != null -> "numpad"
                    else -> "keys"
                }
                val sideWidth = span(1.5f)

                val keysContent: @Composable () -> Unit = {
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
                            onAbc = {
                                emojiQuery = null
                                page = Page.Letters
                            },
                            onBackspace = { onKey(Key.Backspace) },
                            onSearch = {
                                emojiQuery = ""
                                shift = ShiftState.Off
                                page = Page.Letters
                            },
                        )
                        return@AnimatedContent
                    }

                    val layout = LocalKeyAppearance.current.layout
                    val letters = page == Page.Letters
                    val rows = when (page) {
                        Page.Symbols -> symbolRows
                        Page.MoreSymbols -> moreSymbolRows
                        else -> remember(layout) { letterRows(layout) }
                    }
                    // Some letter layouts are wider than ten keys; rows that are shorter are centered.
                    val columns = if (letters) layout.columns else SlotsPerRow
                    @Suppress("NAME_SHADOWING") val slot = (maxWidth + gap) / columns
                    @Suppress("NAME_SHADOWING") fun span(slots: Float): Dp = slot * slots - gap
                    fun inset(keys: List<CharKey>): Dp = slot * ((columns - keys.size) / 2f)
                    val caps = page == Page.Letters && shift != ShiftState.Off
                    val registry = remember { KeyRegistry() }
                    val touch = rememberKeyTouchModifier(
                        registry = registry,
                        wordSoFar = { if (useLetterModel && page == Page.Letters) wordSoFar() else null },
                        observer = observer,
                        onGlide = glide,
                    )

                    CompositionLocalProvider(LocalKeyRegistry provides registry) {
                    Column(
                        modifier = Modifier.height(KeyAreaHeight).then(touch).then(if (showHitboxes) Modifier.hitboxOverlay(registry) else Modifier)
                            .then(if (glide != null && LocalKeyAppearance.current.glideTrail) Modifier.glideTrail(registry) else Modifier)
                            .meltDrips(registry),
                        verticalArrangement = Arrangement.spacedBy(RowGap),
                    ) {
                        if (page == Page.Letters && LocalKeyAppearance.current.numberRow) {
                            KeyRow(Modifier.weight(1f).padding(start = inset(numberRowKeys)), fill = true) {
                                numberRowKeys.forEach { k -> CharacterKey(k, false, span(1f), ::type) }
                            }
                        }
                        if (page != Page.Letters && LocalKeyAppearance.current.numberRow && LocalKeyAppearance.current.symbolRow) {
                            KeyRow(Modifier.weight(1f), fill = true) {
                                (if (page == Page.Symbols) extraSymbolKeys else extraMoreSymbolKeys).forEach { k -> CharacterKey(k, false, span(1f), ::type) }
                            }
                        }
                        // Rows 1 and 2: character keys (on QWERTY that insets row 2 by half a key).
                        for (i in 0..1) {
                            KeyRow(Modifier.weight(1f).padding(start = inset(rows[i])), fill = true) {
                                rows[i].forEach { k -> CharacterKey(k, caps, span(1f), ::type) }
                            }
                        }

                        // Row 3: modifier key, characters, backspace. The outer two share what the letters leave.
                        val outer = span((columns - rows[2].size) / 2f)
                        KeyRow(Modifier.weight(1f), fill = true) {
                            when (page) {
                                Page.Letters -> {
                                    val locked = shift == ShiftState.Locked
                                    IconKey(
                                        width = outer,
                                        icon = if (locked) R.drawable.ms_shift_lock else R.drawable.ms_shift,
                                        iconFilled = if (locked) R.drawable.ms_shift_lock_fill else R.drawable.ms_shift_fill,
                                        description = "Shift",
                                        style = if (shift != ShiftState.Off) KeyStyle.Accent else KeyStyle.Secondary,
                                        active = shift != ShiftState.Off,
                                        id = "shift",
                                        onTap = ::onShift,
                                    )
                                }
                                Page.Symbols -> LabelKey("=\\<", outer, id = "mode") { page = Page.MoreSymbols }
                                else -> LabelKey("?123", outer, id = "mode") { page = Page.Symbols }
                            }
                            rows[2].forEach { k -> CharacterKey(k, caps, span(1f), ::type) }
                            IconKey(
                                width = outer,
                                icon = R.drawable.ms_backspace,
                                iconFilled = R.drawable.ms_backspace_fill,
                                description = "Backspace",
                                style = KeyStyle.Secondary,
                                repeat = true,
                                id = "backspace",
                            ) { onKey(Key.Backspace) }
                        }

                        // Bottom row.
                        KeyRow(Modifier.weight(1f), fill = true) {
                            if (page == Page.Letters) {
                                LabelKey("?123", span(1.5f), pill = true, id = "page") { page = Page.Symbols }
                            } else {
                                LabelKey("ABC", span(1.5f), pill = true, id = "page") { page = Page.Letters }
                            }
                            // Dvorak has letters either side of the space bar; elsewhere it's , and .
                            val left = if (letters) layout.left else ','
                            val right = if (letters) layout.right else '.'
                            fun sideStyle(c: Char) = if (c.isLetter()) KeyStyle.Normal else KeyStyle.Secondary
                            CharacterKey(CharKey(left.toString()), caps && left.isLetter(), span(1f), ::type, sideStyle(left))
                            if (allowEmoji) {
                                IconKey(
                                    width = span(1f),
                                    icon = R.drawable.ms_sentiment_satisfied,
                                    iconFilled = R.drawable.ms_sentiment_satisfied_fill,
                                    description = "Emoji",
                                    style = KeyStyle.Ghost,
                                    id = "emoji",
                                ) { page = Page.Emoji }
                                SpaceKey(span(columns - 6f), id = "space", onSwipe = { onKey(Key.MoveCursor(it, select = shift == ShiftState.Locked)) }) { onKey(Key.Space) }
                            } else {
                                SpaceKey(span(columns - 5f), id = "space", onSwipe = { onKey(Key.MoveCursor(it, select = shift == ShiftState.Locked)) }) { onKey(Key.Space) }
                            }
                            CharacterKey(CharKey(right.toString()), caps && right.isLetter(), span(1f), ::type, sideStyle(right))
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

                AnimatedContent(
                    targetState = target,
                    transitionSpec = {
                        (fadeIn(motion.defaultEffectsSpec()) + slideInVertically(motion.defaultSpatialSpec()) { it / 8 }) togetherWith
                            fadeOut(motion.fastEffectsSpec())
                    },
                    label = "panel",
                ) { t ->
                    when (t) {
                        "keys" -> Box(Modifier.fillMaxWidth()) {
                            keysContent()
                            if (page != Page.Emoji) overKeys?.invoke(Modifier.matchParentSize())
                        }
                        "numpad" -> if (numpad != null) Numpad(numpad, enterAction, onKey)
                        else -> Box(Modifier.fillMaxWidth().height(KeyAreaHeight)) { panels[t]?.invoke(sideWidth) }
                    }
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
internal fun KeyRow(modifier: Modifier = Modifier, fill: Boolean = false, content: @Composable RowScope.() -> Unit) {
    Row(
        modifier.fillMaxWidth().then(if (fill) Modifier else Modifier.height(KeyHeight)),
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
    // Long-press: the hint first (so a quick hold still types it), then accents or more symbols.
    val choices = remember(key, caps) {
        val more = KeyAlternates[key.char.lowercase()]?.map { if (caps) it.uppercase() else it }.orEmpty()
        (listOfNotNull(key.hint) + more).distinct().filter { it != text }
    }
    val single = choices.singleOrNull()
    KeyBase(
        width = width,
        style = style,
        id = "c:" + key.char,
        modelKey = key.char.lowercase(),
        onTap = { onType(text) },
        onLongPress = single?.let { alt -> { onType(alt) } },
        pressPreview = text,
        longPressPreview = single,
        alternates = choices.takeIf { it.size > 1 },
        onPick = onType,
    ) { pressed ->
        val label = LocalKeyLabel.current
        val sheet = LocalStyleSheet.current
        KeyText(label.text ?: text, 24.sp, MaterialTheme.typography.titleLarge, pressed)
        val showHint = sheet.key(key.char, style, "hint.visible")?.toBooleanStrictOrNull() ?: LocalKeyAppearance.current.hints
        if (key.hint != null && showHint) {
            Text(
                key.hint,
                fontSize = sheet.key(key.char, style, "hint.size")?.toFloatOrNull()?.sp ?: 10.sp,
                lineHeight = 10.sp,
                fontFamily = label.family,
                color = sheet.keyColor(key.char, style, "hint.color") ?: LocalContentColor.current.copy(alpha = 0.75f),
                modifier = Modifier.align(Alignment.TopEnd).padding(top = 3.dp, end = 4.dp),
            )
        }
    }
}

@Composable
internal fun SpaceKey(width: Dp, id: String? = null, onSwipe: ((Int) -> Unit)? = null, onTap: () -> Unit) {
    KeyBase(width, KeyStyle.Normal, id = id, onSwipe = onSwipe, onTap = onTap) { pressed ->
        when (LocalKeyAppearance.current.spaceLabel) {
            "word" -> KeyText(LocalKeyLabel.current.text ?: "space", 14.sp, MaterialTheme.typography.labelLarge, pressed)
            "line" -> {
                // Stretches a little while it's held.
                val length by animateFloatAsState(if (pressed) 0.7f else 0.5f, MaterialTheme.motionScheme.fastSpatialSpec(), label = "spaceLine")
                Box(
                    Modifier.fillMaxWidth(length.coerceIn(0f, 1f)).height(4.dp)
                        .clip(androidx.compose.foundation.shape.CircleShape)
                        .background(LocalContentColor.current.copy(alpha = 0.55f)),
                )
            }
        }
    }
}

@Composable
internal fun LabelKey(label: String, width: Dp, pill: Boolean = false, id: String? = null, onTap: () -> Unit) {
    KeyBase(width, KeyStyle.Secondary, pill = pill, id = id, onTap = onTap) { pressed ->
        KeyText(LocalKeyLabel.current.text ?: label, 16.sp, MaterialTheme.typography.labelLarge, pressed)
    }
}

/** A key label using the style sheet's font, size and weight when set. */
@Composable
internal fun KeyText(text: String, defaultSize: TextUnit, style: TextStyle, pressed: Boolean = false) {
    val label = LocalKeyLabel.current
    // Google Sans Flex can be any weight, so letters get bolder under your finger.
    val bolder = com.rigatoni534.pastaboard.ui.theme.LocalFlexActive.current && label.family == null && label.weight == null
    val rest = (style.fontWeight?.weight ?: 400).toFloat()
    val weight by animateFloatAsState(if (pressed && bolder) 900f else rest, MaterialTheme.motionScheme.fastEffectsSpec(), label = "keyWeight")
    Text(
        text,
        fontSize = label.size ?: defaultSize,
        fontFamily = label.family,
        // In steps the font family has a cut for.
        fontWeight = if (bolder) androidx.compose.ui.text.font.FontWeight((weight / 100f).roundToInt().coerceIn(4, 9) * 100) else label.weight,
        style = style,
        maxLines = 1,
    )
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
    onSwipe: ((Int) -> Unit)? = null,
    alternates: List<String>? = null,
    onPick: ((String) -> Unit)? = null,
    /** What the key turns into while pressed, whatever the theme. */
    pressShape: RoundedPolygon? = null,
    content: @Composable BoxScope.(pressed: Boolean) -> Unit,
) {
    val registry = LocalKeyRegistry.current
    if (registry != null && id != null) {
        RegisteredKey(
            registry, id, modelKey, width, style, pill, repeat,
            onTap, onLongPress, pressPreview, longPressPreview, onSwipe, alternates, onPick, content,
        )
        return
    }
    var pressed by remember { mutableStateOf(false) }
    val longPressMs = LocalKeyAppearance.current.longPressMs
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
        id = styleId(id),
        pressShape = pressShape,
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
                            lp != null -> when (finishedWithin(longPressMs)) {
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

/**
 * How a key looks. Pressing squishes it a little and morphs its corners (Expressive motion). In
 * Ultra Expressive, keys bounce harder, use bolder colors and morph into a cookie shape.
 */
@Composable
private fun KeyVisual(
    width: Dp,
    style: KeyStyle,
    pill: Boolean,
    pressed: Boolean,
    pressShape: RoundedPolygon? = null,
    modifier: Modifier,
    id: String? = null,
    content: @Composable BoxScope.(pressed: Boolean) -> Unit,
) {
    val sheet = LocalStyleSheet.current
    val ultra = LocalUltraExpressive.current
    val ultraMax = LocalUltraMax.current
    val shapeSetting = LocalKeyAppearance.current.shape
    // ULTRAEXPRESSIVE: every key picks its own shape and tilt.
    val maxMorph = remember { UltraMaxMorphs.random() }
    val maxTilt = remember { listOf(-14f, -9f, 9f, 14f).random() }
    val motion = MaterialTheme.motionScheme
    val isPill = pill || shapeSetting == KeyShape.Pill
    // Melting keys lose their corners first, in a few steps so the shape can settle between them.
    val heat = LocalKeyboardHeat.current
    val melted by remember(heat) { derivedStateOf { (heat.melt.value * 6f).toInt() / 6f } }
    val restCorner = when {
        isPill -> KeyHeight / 2
        shapeSetting == KeyShape.Square -> 3.dp
        else -> 8.dp
    }
    val pressedCorner = when {
        isPill -> 12.dp
        shapeSetting == KeyShape.Square -> 10.dp
        else -> 4.dp
    }
    // Styled press animation: a custom spring if the style sheet sets one.
    val damping = sheet.float("press.damping")?.coerceIn(0.05f, 2f)
    val stiffness = sheet.float("press.stiffness")?.coerceIn(10f, 10_000f)
    val customSpring = damping != null || stiffness != null
    val dpSpec = if (customSpring) spring<Dp>(damping ?: 0.6f, stiffness ?: 800f) else motion.fastSpatialSpec()
    val floatSpec = if (customSpring) spring<Float>(damping ?: 0.6f, stiffness ?: 800f) else motion.fastSpatialSpec()
    val styledRest = sheet.keyDp(id, style, "corner")
    val styledPressed = sheet.keyDp(id, style, "pressedCorner")
    val corner by animateDpAsState(
        (if (pressed) styledPressed ?: styledRest ?: pressedCorner else styledRest ?: restCorner).let { it + (KeyHeight / 2 - it).coerceAtLeast(0.dp) * melted },
        dpSpec,
        label = "keyCorner",
    )
    val pressScale = sheet.float("press.scale")?.coerceIn(0.3f, 1.5f) ?: if (ultraMax) 0.72f else if (ultra) 0.86f else 0.95f
    val scale by animateFloatAsState(if (pressed) pressScale else 1f, floatSpec, label = "keyScale")
    val pressTilt = sheet.float("press.rotation") ?: if (ultraMax) maxTilt else 0f
    val tilt by animateFloatAsState(if (pressed) pressTilt else 0f, floatSpec, label = "keyTilt")
    val morph by animateFloatAsState(if (pressed && (ultra || pressShape != null)) 1f else 0f, motion.fastSpatialSpec(), label = "keyMorph")
    val ownMorph = remember(pressShape) { pressShape?.let { Morph(WidePill, it) } }
    val shape = when {
        ultraMax && morph > 0.001f -> MorphShape(maxMorph, morph)
        ownMorph != null && morph > 0.001f -> MorphShape(ownMorph, morph)
        ultra && !isPill && morph > 0.001f -> MorphShape(UltraKeyMorph, morph)
        else -> RoundedCornerShape(corner.coerceAtLeast(0.dp))
    }

    val colors = MaterialTheme.colorScheme
    val (container, onContainer) = when (style) {
        KeyStyle.Accent -> colors.primary to colors.onPrimary
        KeyStyle.Secondary -> if (ultra) colors.tertiaryContainer to colors.onTertiaryContainer
        else colors.secondaryContainer to colors.onSecondaryContainer
        KeyStyle.Normal -> colors.surfaceContainerHighest to colors.onSurface
        KeyStyle.Ghost -> Color.Transparent to colors.onSurfaceVariant
    }
    val styledContainer = sheet.keyColor(id, style, "background")
    val styledContent = sheet.keyColor(id, style, "foreground")
    val restBackground = styledContainer ?: container
    val content2 = styledContent ?: onContainer
    val background = when {
        !pressed -> restBackground
        else -> sheet.keyColor(id, style, "pressed") ?: when {
            style == KeyStyle.Ghost && styledContainer == null -> colors.surfaceContainerHighest
            ultra -> lerp(restBackground, colors.primary, 0.45f)
            else -> lerp(restBackground, content2, 0.12f)
        }
    }
    // Press color shows instantly; on release it fades back, like ink settling.
    val shownColor by animateColorAsState(
        background,
        if (pressed) snap() else tween(durationMillis = 220, easing = FastOutSlowInEasing),
        label = "keyColor",
    )
    // Over a background image, keys let some of it show through.
    val backdrop = LocalKeyboardBackdrop.current
    val keyOpacity = backdrop?.keyOpacity ?: 1f
    val glass = Modifier.keyGlass(backdrop, sheet.color("keyboard.background") ?: colors.surfaceContainer)
    val shownBackground = if (keyOpacity < 1f) shownColor.copy(alpha = shownColor.alpha * keyOpacity) else shownColor
    val liquid = com.rigatoni534.pastaboard.ui.liquidGlassOn
    val borderWidth = sheet.keyDp(id, style, "border.width")
    val borderColor = sheet.keyColor(id, style, "border.color") ?: content2.copy(alpha = 0.4f)
    val shadow = sheet.keyDp(id, style, "shadow")
    val hotLabel by remember(heat) { derivedStateOf { heatLabelColor(heat.temp.value) } }

    Box(
        modifier = Modifier
            .width(width)
            .fillMaxSize()
            .then(modifier)
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
                rotationZ = tilt
                slump(heat.melt.value, id)
            }
            .then(if (shadow != null && shadow > 0.dp) Modifier.shadow(shadow, shape) else Modifier)
            .then(
                if (liquid) {
                    // Liquid glass key: the press color tints the glass instead of filling it.
                    Modifier.liquidGlass(shape, shownColor, tintAlpha = if (pressed) 0.7f else 0.32f, blur = 2.dp, refraction = 10.dp).clip(shape)
                } else {
                    Modifier.clip(shape).then(glass).background(shownBackground)
                },
            )
            .keyHeat(heat, pressed)
            .then(if (borderWidth != null && borderWidth > 0.dp) Modifier.border(borderWidth, borderColor, shape) else Modifier),
        contentAlignment = Alignment.Center,
    ) {
        val contentColor = hotLabel ?: when {
            styledContent != null -> styledContent
            pressed && ultra && style != KeyStyle.Accent -> colors.onPrimaryContainer
            else -> onContainer
        }
        CompositionLocalProvider(
            LocalContentColor provides contentColor,
            LocalKeyLabel provides if (sheet.isEmpty) KeyLabelStyle() else sheet.label(id, style),
        ) {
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
    onSwipe: ((Int) -> Unit)?,
    alternates: List<String>?,
    onPick: ((String) -> Unit)?,
    content: @Composable BoxScope.(pressed: Boolean) -> Unit,
) {
    val entry = remember(registry, id) { KeyRegistry.Entry(id) }
    entry.onSwipe = onSwipe
    entry.alternates = alternates
    entry.onPick = onPick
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
        id = styleId(id),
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

/** Glide typing: a line behind the finger that thins out toward its tail. */
private fun Modifier.glideTrail(registry: KeyRegistry): Modifier = composed {
    val color = LocalStyleSheet.current.color("glide.trail") ?: MaterialTheme.colorScheme.primary
    drawWithContent {
        drawContent()
        val trail = registry.trail
        if (trail.size < 2) return@drawWithContent
        val widest = 9.dp.toPx()
        for (i in 1 until trail.size) {
            val t = i / (trail.size - 1f)
            drawLine(
                color.copy(alpha = 0.15f + 0.6f * t),
                trail[i - 1],
                trail[i],
                strokeWidth = widest * (0.3f + 0.7f * t),
                cap = androidx.compose.ui.graphics.StrokeCap.Round,
            )
        }
    }
}

/** null = still held after [ms]; true = released; false = cancelled (slid off / interrupted). */
private suspend fun AwaitPointerEventScope.finishedWithin(ms: Long): Boolean? =
    withTimeoutOrNull(ms) { waitForUpOrCancellation() != null }


/** The Expressive background's moving shapes, paused while the keyboard is closed. */
@Composable
private fun LiveShapesBackdrop(backdrop: KeyboardBackdrop, modifier: Modifier) {
    val state by androidx.compose.ui.platform.LocalLifecycleOwner.current.lifecycle.currentStateFlow.collectAsState()
    com.rigatoni534.pastaboard.home.BouncingShapes(
        modifier,
        motion = backdrop.motion ?: com.rigatoni534.pastaboard.home.ShapeMotion.Float,
        config = backdrop.expressive,
        sizeScale = 0.55f,
        running = state.isAtLeast(androidx.lifecycle.Lifecycle.State.RESUMED),
    )
}
