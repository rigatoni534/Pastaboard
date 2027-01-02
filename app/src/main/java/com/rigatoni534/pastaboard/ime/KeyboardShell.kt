package com.rigatoni534.pastaboard.ime

import com.rigatoni534.pastaboard.ime.tools.iconRes
import androidx.compose.animation.core.animateDpAsState
import android.view.inputmethod.EditorInfo
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import com.rigatoni534.pastaboard.R
import com.rigatoni534.pastaboard.ime.tools.ClipboardPanel
import com.rigatoni534.pastaboard.ime.tools.QuickPasteOptions
import com.rigatoni534.pastaboard.ime.tools.ClipboardStore
import com.rigatoni534.pastaboard.ime.tools.MenuPanel
import com.rigatoni534.pastaboard.ime.tools.SuggestionStrip
import com.rigatoni534.pastaboard.ime.tools.FreshScreenshot
import com.rigatoni534.pastaboard.ime.tools.ThemePanel
import com.rigatoni534.pastaboard.ime.tools.ShareSongPanel
import com.rigatoni534.pastaboard.ime.tools.ToolbarChips
import kotlinx.coroutines.delay
import com.rigatoni534.pastaboard.ime.tools.TranslateBar
import com.rigatoni534.pastaboard.ime.tools.Tool
import com.rigatoni534.pastaboard.ime.tools.ToolbarItem
import com.rigatoni534.pastaboard.ime.tools.asItem
import com.rigatoni534.pastaboard.ime.tools.Toolbar
import com.rigatoni534.pastaboard.ime.tools.ToolbarHeight
import com.rigatoni534.pastaboard.ime.tools.VoiceMini
import com.rigatoni534.pastaboard.ime.tools.hasMicPermission
import com.rigatoni534.pastaboard.ime.tools.rememberVoiceSession
import android.speech.SpeechRecognizer
import com.rigatoni534.pastaboard.ime.tools.VoiceBar
import com.rigatoni534.pastaboard.ime.tools.VoiceOptions
import com.rigatoni534.pastaboard.settings.KeyboardSettings
import com.rigatoni534.pastaboard.settings.MaxHeightScale
import com.rigatoni534.pastaboard.settings.MinHeightScale
import com.rigatoni534.pastaboard.text.Suggestions
import com.rigatoni534.pastaboard.text.VoiceWords
import kotlin.math.roundToInt

/** What the keyboard asks its host (the IME service) to do. */
interface KeyboardActions {
    fun onKey(key: Key)
    fun commitText(text: String)
    /** Live dictation: shows [text] as composing text; [final] commits it. */
    fun dictate(text: String, final: Boolean)
    /** Keeps whatever was dictated so far. */
    fun finishDictation()
    fun undo()
    /** Fallback: hand the text to the Google Translate app. */
    fun translate()
    /** Selected text, or everything before the cursor (what the translate bar translates). */
    fun textForTranslation(): String
    /** Swap [original] (just read by [textForTranslation]) for [translated]. */
    fun replaceText(original: String, translated: String)
    fun openSettings()
    fun requestMicPermission()
    fun updateSettings(transform: (KeyboardSettings) -> KeyboardSettings)
    /** Insert (or copy) the screenshot offered in the toolbar. */
    fun insertScreenshot(screenshot: FreshScreenshot)
    /** Paste [text], then press Send if the text field has one. */
    fun quickPaste(text: String)
    fun dismissScreenshot()
    /** Runs a toolbar action added by a module. */
    fun runModuleAction(id: String)
    /** What autocorrect and autopunctuation changed lately, oldest first. */
    val recentChanges: List<com.rigatoni534.pastaboard.text.TextChange>
    /** Feedback: that change was wrong. [neverUse] also stops autocorrect using the word at all. */
    fun markWrong(change: com.rigatoni534.pastaboard.text.TextChange, neverUse: Boolean)
    /** Better Together: type the playing song's info, and send its audio file too if [withAudio]. */
    fun shareSong(withAudio: Boolean)
    /** Window-space bounds of the floating keyboard, or null when docked. */
    fun onFloatingBounds(bounds: Rect?)
}

private sealed interface Panel {
    data object None : Panel
    data object Menu : Panel
    data class Open(val tool: Tool) : Panel
}

/**
 * Root of the keyboard window. Docked: transparent preview strip + keyboard at the bottom.
 * Floating: the keyboard is a draggable card anywhere on screen. Key previews draw on top.
 */
@Composable
fun KeyboardRoot(
    settings: KeyboardSettings,
    enterAction: Int,
    haptics: KeyHaptics,
    useLetterModel: Boolean,
    wordSoFar: () -> String,
    observer: TouchObserver?,
    clipboard: ClipboardStore,
    /** Bumped by the service whenever the text field changes. */
    textVersion: Int,
    /** Number-only field: dialer numpad instead of letters. */
    numpad: NumpadMode?,
    /** Suggestions for the word being typed (shown in the toolbar), or null. */
    suggestions: Suggestions?,
    onPickSuggestion: (String) -> Unit,
    onPickEmoji: (String) -> Unit,
    /** Sentence start: shift turns on by itself. */
    autoCaps: Boolean,
    /** Toolbar actions added by enabled modules. */
    moduleItems: List<ToolbarItem>,
    /** Style properties from modules like Styler. */
    style: StyleSheet,
    /** A screenshot just taken, offered in the toolbar. */
    screenshot: FreshScreenshot?,
    /** Draw each key's learned hitbox (setting, or the touch trainer asking for it). */
    showHitboxes: Boolean,
    /** Glide typing, or null when it's off or doesn't fit this text field. */
    onGlide: ((com.rigatoni534.pastaboard.text.GlidePath, GlideCaps) -> Unit)?,
    actions: KeyboardActions,
) {
    val previewState = remember { KeyPreviewState() }
    var panel by remember { mutableStateOf<Panel>(Panel.None) }
    // Live height while dragging the resize handle; saved on release.
    var liveScale by remember { mutableStateOf<Float?>(null) }
    val scale = liveScale ?: settings.heightScale
    // Translate: the keys type into the translation box, and the translation is typed into the app live.
    var translateSource by remember { mutableStateOf("") }
    val currentAutoCaps by rememberUpdatedState(autoCaps)

    fun runTool(tool: Tool) {
        when (tool) {
            Tool.Undo -> actions.undo()
            Tool.Settings -> actions.openSettings()
            Tool.Floating -> {
                panel = Panel.None
                actions.updateSettings { it.copy(floating = !it.floating) }
            }
            Tool.OneHanded -> {
                panel = Panel.None
                // Floating and one-handed don't mix: picking one-handed docks the keyboard first.
                actions.updateSettings { it.copy(oneHandedOn = it.floating || !it.oneHandedOn, floating = false) }
            }
            else -> panel = if (panel == Panel.Open(tool)) Panel.None else Panel.Open(tool)
        }
    }

    val freshClip = clipboard.fresh?.takeIf { settings.clipboardChip && settings.clipboardEnabled }
    val quick = QuickPasteOptions(
        swipe = settings.quickPaste,
        onTap = settings.quickPaste && settings.quickPasteOnTap,
        canSend = enterAction == EditorInfo.IME_ACTION_SEND,
    )
    // Fresh items only stay offered for a minute.
    LaunchedEffect(clipboard.fresh) {
        if (clipboard.fresh != null) {
            delay(60_000)
            clipboard.dismissFresh()
        }
    }
    LaunchedEffect(screenshot) {
        if (screenshot != null) {
            delay(60_000)
            actions.dismissScreenshot()
        }
    }

    val context = androidx.compose.ui.platform.LocalContext.current
    com.rigatoni534.pastaboard.integrations.CoolIntegrations.version // Share Song comes and goes with Better Together
    val tools = Tool.available(context, settings)
    fun itemFor(id: String): ToolbarItem? = Tool.byId(id)?.takeIf { it in tools }?.asItem() ?: moduleItems.firstOrNull { it.id == id }

    fun runItem(item: ToolbarItem) {
        val tool = item.builtin
        if (tool != null) {
            runTool(tool)
        } else {
            panel = Panel.None
            actions.runModuleAction(item.id)
        }
    }

    val keyboard: @Composable (floating: Boolean) -> Unit = { floating ->
        val resizing = panel == Panel.Open(Tool.Resize)
        val translating = panel == Panel.Open(Tool.Translate)
        val grillOn = settings.heatOn && settings.heatGrill
        val grilling = grillOn && panel == Panel.Open(Tool.Grill)
        val voiceOpen = panel == Panel.Open(Tool.Voice)
        var voiceMini by remember { mutableStateOf(false) }
        LaunchedEffect(voiceOpen) { if (!voiceOpen) voiceMini = false }
        // Made here, not in the toolbar, so shrinking the keyboard or redrawing it never restarts it.
        val voice = if (voiceOpen && hasMicPermission(context) && SpeechRecognizer.isRecognitionAvailable(context)) {
            rememberVoiceSession(
                onPartial = { actions.dictate(it, final = false) },
                onFinal = { actions.dictate(it, final = true) },
                onStop = actions::finishDictation,
                sentenceStart = { currentAutoCaps },
                options = VoiceOptions(
                    settings.voiceOnDevice, settings.voiceCensor, settings.voiceSounds, settings.voiceGrammar,
                    remember { VoiceWords.get(context).all() },
                ),
                onHidden = { panel = Panel.None },
            )
        } else {
            null
        }
        fun closeTranslate() {
            actions.finishDictation()
            translateSource = ""
            panel = Panel.None
        }
        KeyboardLayout(
            mini = if (voiceMini && voice != null) {
                ({ VoiceMini(voice, onExpand = { voiceMini = false }, onBackspace = { actions.onKey(Key.Backspace) }, onDone = { panel = Panel.None }) })
            } else {
                null
            },
            enterAction = enterAction,
            useLetterModel = useLetterModel,
            wordSoFar = wordSoFar,
            observer = observer,
            showHitboxes = showHitboxes,
            bottomInsets = !floating,
            numpad = numpad,
            autoCaps = autoCaps,
            panelKey = panel,
            topBar = { emojiTabs ->
                Column {
                    if (floating) FloatingHandle(onDock = { actions.updateSettings { it.copy(floating = false) } })
                    val center: (@Composable () -> Unit)? = when {
                        translating -> ({
                            TranslateBar(
                                settings = settings,
                                source = translateSource,
                                onResult = { actions.dictate(it, final = false) },
                                onOpenGoogleTranslate = {
                                    closeTranslate()
                                    actions.translate()
                                },
                                onClose = ::closeTranslate,
                            )
                        })
                        voiceOpen -> ({
                            VoiceBar(voice, onShrink = { voiceMini = true }, onDone = { panel = Panel.None }, onRequestPermission = actions::requestMicPermission)
                        })
                        resizing -> ({
                            ResizeBar(
                                scale = scale,
                                onScale = { liveScale = it },
                                onCommit = {
                                    liveScale?.let { s -> actions.updateSettings { it.copy(heightScale = s) } }
                                    liveScale = null
                                },
                                onReset = { actions.updateSettings { it.copy(heightScale = 1f) } },
                                onDone = { panel = Panel.None },
                            )
                        })
                        grilling -> ({ GrillBar(onType = actions::commitText, onDone = { panel = Panel.None }) })
                        panel == Panel.None && emojiTabs != null -> emojiTabs
                        panel == Panel.None && suggestions != null && numpad == null -> ({
                            SuggestionStrip(suggestions, onPickSuggestion, onPickEmoji)
                        })
                        panel == Panel.None && (freshClip != null || screenshot != null) -> ({
                            ToolbarChips(
                                clip = freshClip,
                                screenshot = screenshot,
                                quick = quick,
                                onPasteClip = {
                                    freshClip?.let { actions.commitText(it.text) }
                                    clipboard.dismissFresh()
                                },
                                onQuickPasteClip = {
                                    freshClip?.let { actions.quickPaste(it.text) }
                                    clipboard.dismissFresh()
                                },
                                onDismissClip = clipboard::dismissFresh,
                                onInsertScreenshot = { screenshot?.let(actions::insertScreenshot) },
                                onDismissScreenshot = actions::dismissScreenshot,
                            )
                        })
                        else -> null
                    }
                    val hide = settings.hideToolbar
                    if (hide != "off" && panel == Panel.None) {
                        // Hidden toolbar: only what's left of it. Emoji tabs and search always show.
                        val keep = if (hide == "tools") center else emojiTabs
                        if (keep != null || hide == "tools") {
                            Box(Modifier.fillMaxWidth().height(ToolbarHeight), contentAlignment = Alignment.Center) { keep?.invoke() }
                        }
                        return@Column
                    }
                    Toolbar(
                        tools = settings.toolbar.mapNotNull(::itemFor),
                        omni = itemFor(settings.omniTool),
                        menuOpen = panel == Panel.Menu,
                        isActive = { item ->
                            val t = item.builtin
                            t != null && (panel == Panel.Open(t) || (t == Tool.Floating && settings.floating) ||
                                (t == Tool.OneHanded && settings.oneHandedOn && !settings.floating))
                        },
                        onMenu = { panel = if (panel == Panel.Menu) Panel.None else Panel.Menu },
                        onTool = ::runItem,
                        center = center,
                    )
                }
            },
            panel = when (val p = panel) {
                Panel.None -> null
                Panel.Menu -> { _ ->
                    MenuPanel(
                        all = tools.map { it.asItem() } + moduleItems,
                        pinned = settings.toolbar,
                        omni = settings.omniTool,
                        onRun = ::runItem,
                        onToolbarChange = { list -> actions.updateSettings { it.copy(toolbar = list) } },
                        onOmniChange = { id -> actions.updateSettings { it.copy(omniTool = id) } },
                    )
                }
                is Panel.Open -> when (p.tool) {
                    Tool.Clipboard -> { _ ->
                        ClipboardPanel(
                            store = clipboard,
                            quick = quick,
                            onPaste = actions::commitText,
                            onQuickPaste = {
                                actions.quickPaste(it)
                                // With tap to quick paste on, stay open so you can send several in a row.
                                if (!quick.onTap) panel = Panel.None
                            },
                            onOpenSettings = actions::openSettings,
                        )
                    }
                    Tool.Theme -> { _ -> ThemePanel(settings, actions::updateSettings) }
                    Tool.ShareSong -> { _ ->
                        ShareSongPanel(onShare = { withAudio ->
                            panel = Panel.None
                            actions.shareSong(withAudio)
                        })
                    }
                    Tool.Feedback -> { _ ->
                        com.rigatoni534.pastaboard.ime.tools.FeedbackPanel(
                            changes = actions.recentChanges,
                            onWrong = { actions.markWrong(it, neverUse = false) },
                            onNeverUse = { actions.markWrong(it, neverUse = true) },
                            onLeave = { panel = Panel.None },
                        )
                    }
                    // The number pad on demand: only digits, a point and a minus, like a calculator's.
                    Tool.Numpad -> { _ -> Numpad(NumpadMode.SignedDecimal, enterAction, actions::onKey) }
                    else -> null // Voice, Resize, Translate and Grill keep the keys visible
                }
            },
            overKeys = if (grillOn) ({ GrillOverlay(grilling, it) }) else null,
            // The translate box takes letters one at a time.
            onGlide = onGlide?.takeIf { !translating },
            onKey = { k ->
                if (translating && settings.translateEnabled) {
                    // Typing goes into the translation box.
                    when (k) {
                        is Key.Char -> translateSource += k.text
                        Key.Space -> translateSource += " "
                        Key.Backspace -> translateSource = translateSource.dropLast(1)
                        Key.Enter -> {
                            // Keep this translation and start a new one.
                            actions.finishDictation()
                            translateSource = ""
                        }
                        else -> Unit
                    }
                } else {
                    actions.onKey(k)
                }
            },
        )
    }

    CompositionLocalProvider(
        LocalKeyPreview provides previewState,
        LocalKeyHaptics provides haptics,
        LocalShowPressPreview provides settings.keyPopup,
        // Full hide, grow keys: the keys take over the toolbar's height.
        LocalKeyScale provides if (settings.hideToolbar == "grow") scale * GrowWithoutToolbar else scale,
        LocalStyleSheet provides style,
        LocalKeyboardBackdrop provides rememberKeyboardBackdrop(settings),
        LocalKeyAppearance provides KeyAppearance(
            shape = settings.keyShape,
            hints = settings.keyHints,
            numberRow = settings.numberRow,
            symbolRow = settings.symbolRow,
            liquidGlass = settings.liquidGlass && settings.glassKeyboard,
            longPressMs = settings.longPressMs.toLong(),
            keyGap = settings.keyGap,
            keyHeightFraction = settings.keyHeightFraction,
            layout = LetterLayouts.byId(settings.letterLayout),
            glideTrail = settings.glideTrail,
            spaceLabel = settings.spaceLabel,
        ),
    ) {
        if (settings.floating) {
            FloatingKeyboard(settings, actions) { keyboard(true) }
        } else {
            LaunchedEffect(Unit) { actions.onFloatingBounds(null) }
            Box(Modifier.fillMaxWidth()) {
                Column(Modifier.fillMaxWidth()) {
                    Spacer(Modifier.height(PreviewHeadroom))
                    Box {
                        // One-handed is for phones held upright; sideways there's no thumb to help.
                        val upright = androidx.compose.ui.platform.LocalConfiguration.current.let { it.screenHeightDp >= it.screenWidthDp }
                        if (settings.oneHandedMode && settings.oneHandedOn && upright) {
                            OneHandedKeyboard(settings, actions) { keyboard(false) }
                        } else {
                            keyboard(false)
                        }
                        // Extras: it snows on the keyboard too (in season).
                        if (settings.snowfall && settings.snowKeyboard && com.rigatoni534.pastaboard.extras.snowSeason()) {
                            com.rigatoni534.pastaboard.extras.SnowfallOverlay(
                                pileUp = settings.snowPile,
                                modifier = Modifier.matchParentSize(),
                                speed = settings.snowSpeed,
                                rate = settings.snowRate,
                                scale = 0.4f,
                                keep = settings.snowKeep,
                                stick = settings.snowStick,
                                saveKey = "keyboard",
                            )
                        }
                        // Extras: little fireworks where you type, around New Year.
                        if (settings.fireworks && settings.fireworksKeyboard && com.rigatoni534.pastaboard.extras.newYearSeason()) {
                            com.rigatoni534.pastaboard.extras.FireworksOverlay(
                                modifier = Modifier.matchParentSize(),
                                rate = 0f,
                                onKeys = true,
                            )
                        }
                    }
                }
                KeyPreviewBubble(previewState)
            }
        }
    }
}

/** One-handed mode: the keyboard against one side, and buttons to switch sides or go back in the space left. */
@Composable
private fun OneHandedKeyboard(settings: KeyboardSettings, actions: KeyboardActions, content: @Composable () -> Unit) {
    val left = settings.oneHandedLeft
    val width = settings.oneHandedWidth
    val background = LocalStyleSheet.current.color("keyboard.background") ?: MaterialTheme.colorScheme.surfaceContainer
    Box(Modifier.fillMaxWidth().background(background)) {
        Box(Modifier.fillMaxWidth(width).align(if (left) Alignment.CenterStart else Alignment.CenterEnd)) { content() }
        Box(Modifier.matchParentSize()) {
            Column(
                Modifier
                    .fillMaxWidth(1f - width)
                    .align(if (left) Alignment.CenterEnd else Alignment.CenterStart),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                IconButton(onClick = { actions.updateSettings { it.copy(oneHandedOn = false) } }) {
                    Icon(painterResource(R.drawable.ms_keyboard), "Full-width keyboard")
                }
                IconButton(onClick = { actions.updateSettings { it.copy(oneHandedLeft = !it.oneHandedLeft) } }) {
                    Icon(
                        painterResource(if (left) R.drawable.ms_chevron_right else R.drawable.ms_chevron_left),
                        if (left) "Move to the right" else "Move to the left",
                    )
                }
            }
        }
    }
}

/** Drag up/down to change the keyboard height. */
@Composable
private fun ResizeBar(
    scale: Float,
    onScale: (Float) -> Unit,
    onCommit: () -> Unit,
    onReset: () -> Unit,
    onDone: () -> Unit,
) {
    val density = LocalDensity.current
    val baseAreaPx = with(density) { (51.dp * 4 + 11.dp * 3).toPx() }
    var start by remember { mutableFloatStateOf(scale) }
    var dragged by remember { mutableFloatStateOf(0f) }
    var dragging by remember { mutableStateOf(false) }
    val colors = MaterialTheme.colorScheme
    val handle by animateDpAsState(if (dragging) 84.dp else 48.dp, MaterialTheme.motionScheme.fastSpatialSpec(), label = "resizeHandle")
    // The drag handler outlives recompositions, so read the latest values through these.
    val currentScale by rememberUpdatedState(scale)
    val currentOnScale by rememberUpdatedState(onScale)
    val currentOnCommit by rememberUpdatedState(onCommit)

    Row(
        Modifier
            .fillMaxWidth()
            .height(ToolbarHeight)
            .pointerInput(Unit) {
                detectVerticalDragGestures(
                    onDragStart = {
                        start = currentScale
                        dragged = 0f
                        dragging = true
                    },
                    onVerticalDrag = { change, dy ->
                        change.consume()
                        dragged += dy
                        // Dragging up (negative dy) makes the keyboard taller.
                        currentOnScale((start - dragged / baseAreaPx).coerceIn(MinHeightScale, MaxHeightScale))
                    },
                    onDragEnd = { dragging = false; currentOnCommit() },
                    onDragCancel = { dragging = false; currentOnCommit() },
                )
            }
            .padding(horizontal = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        com.rigatoni534.pastaboard.ime.tools.ToolCookie(Tool.Resize.iconRes(true))
        Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
            Box(Modifier.width(handle).height(6.dp).clip(CircleShape).background(colors.primary))
            Text(
                "Drag up or down · ${(scale * 100).roundToInt()}%",
                style = MaterialTheme.typography.labelMedium,
                color = colors.onSurfaceVariant,
                maxLines = 1,
                modifier = Modifier.padding(top = 4.dp),
            )
        }
        TextButton(onClick = onReset, enabled = (scale * 100).roundToInt() != 100) { Text("Reset") }
        androidx.compose.material3.Button(onClick = onDone, contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 16.dp)) { Text("Done") }
    }
}

/** Grab bar on top of the floating keyboard (drag it anywhere; tap the icon to dock). */
@Composable
private fun FloatingHandle(onDock: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    Row(
        Modifier.fillMaxWidth().height(28.dp).padding(horizontal = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Spacer(Modifier.size(28.dp))
        Box(Modifier.width(40.dp).height(5.dp).clip(CircleShape).background(colors.onSurfaceVariant.copy(alpha = 0.6f)))
        IconButton(onClick = onDock, modifier = Modifier.size(28.dp)) {
            Icon(painterResource(R.drawable.ms_keyboard_hide), "Dock keyboard", Modifier.size(18.dp))
        }
    }
}

/**
 * Floating mode: the whole screen is the keyboard window, but only the card itself takes touches
 * (the service reports [KeyboardActions.onFloatingBounds] as the touchable region).
 */
@Composable
private fun FloatingKeyboard(
    settings: KeyboardSettings,
    actions: KeyboardActions,
    content: @Composable () -> Unit,
) {
    BoxWithConstraints(Modifier.fillMaxWidth()) {
        val density = LocalDensity.current
        // The keyboard window normally gives us the screen height to fill; fall back to the window
        // size if it ever measures us without a limit.
        val maxH = if (constraints.hasBoundedHeight) constraints.maxHeight.toFloat()
        else LocalWindowInfo.current.containerSize.height.toFloat()
        val maxW = constraints.maxWidth.toFloat()
        val cardWidth = maxWidth * 0.86f
        var cardHeightPx by remember { mutableFloatStateOf(0f) }
        var x by remember { mutableFloatStateOf(-1f) }
        var y by remember { mutableFloatStateOf(-1f) }
        val cardWidthPx = with(density) { cardWidth.toPx() }

        // Place from the saved fractions once we know the card's size.
        LaunchedEffect(cardHeightPx, maxW, maxH) {
            if (cardHeightPx > 0f && x < 0f) {
                x = settings.floatX * (maxW - cardWidthPx)
                y = settings.floatY * (maxH - cardHeightPx)
            }
        }

        val bounds by rememberUpdatedState(Triple(maxW, maxH, cardWidthPx))
        Box(Modifier.fillMaxWidth().height(with(density) { maxH.toDp() })) {
            Surface(
                shape = RoundedCornerShape(28.dp),
                color = LocalStyleSheet.current.color("keyboard.background") ?: MaterialTheme.colorScheme.surfaceContainer,
                shadowElevation = 12.dp,
                modifier = Modifier
                    .offset { IntOffset(x.coerceAtLeast(0f).roundToInt(), y.coerceAtLeast(0f).roundToInt()) }
                    // Hidden for the one frame before we know where it goes.
                    .graphicsLayer { alpha = if (x < 0f) 0f else 1f }
                    .width(cardWidth)
                    .onGloballyPositioned {
                        cardHeightPx = it.size.height.toFloat()
                        actions.onFloatingBounds(it.boundsInWindow())
                    }
                    .pointerInput(Unit) {
                        // Keys and buttons consume their own touches, so this only moves the card when
                        // you drag the handle strip or empty toolbar space.
                        detectDragGestures(
                            onDragEnd = {
                                val (w, h, cw) = bounds
                                actions.updateSettings {
                                    it.copy(
                                        floatX = (x / (w - cw).coerceAtLeast(1f)).coerceIn(0f, 1f),
                                        floatY = (y / (h - cardHeightPx).coerceAtLeast(1f)).coerceIn(0f, 1f),
                                    )
                                }
                            },
                        ) { change, amount ->
                            change.consume()
                            val (w, h, cw) = bounds
                            x = (x + amount.x).coerceIn(0f, (w - cw).coerceAtLeast(0f))
                            y = (y + amount.y).coerceIn(0f, (h - cardHeightPx).coerceAtLeast(0f))
                        }
                    },
            ) {
                content()
            }
            KeyPreviewBubble(LocalKeyPreview.current ?: return@Box)
        }
    }
}

/** How much taller the keys get to fill the toolbar's space (four rows of keys plus their gaps). */
private val GrowWithoutToolbar = (51f * 4 + 11f * 3 + 46f) / (51f * 4 + 11f * 3)
