@file:OptIn(ExperimentalMaterial3ExpressiveApi::class, ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)

package com.rigatoni534.pastaboard.settings

import com.rigatoni534.pastaboard.ui.glass.glassBackground

import androidx.compose.foundation.lazy.LazyItemScope
import com.rigatoni534.pastaboard.ui.PredictiveBackHost
import android.Manifest
import android.content.pm.PackageManager
import android.media.AudioManager
import android.os.Build
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.annotation.DrawableRes
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.shape.RoundedCornerShape
import com.rigatoni534.pastaboard.ui.glass.AlertDialog
import com.rigatoni534.pastaboard.ui.glass.Button
import androidx.compose.material3.ButtonGroupDefaults
import com.rigatoni534.pastaboard.ui.glass.OutlinedButton
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import com.rigatoni534.pastaboard.ui.glass.FilledTonalButton
import com.rigatoni534.pastaboard.ui.glass.FilterChip
import androidx.compose.material3.Icon
import com.rigatoni534.pastaboard.ui.glass.IconButton
import com.rigatoni534.pastaboard.ui.glass.LargeFlexibleTopAppBar
import androidx.compose.material3.MaterialShapes
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import com.rigatoni534.pastaboard.ui.glass.Slider
import com.rigatoni534.pastaboard.ui.glass.Surface
import androidx.compose.material3.Text
import com.rigatoni534.pastaboard.ui.glass.TextButton
import com.rigatoni534.pastaboard.ui.glass.ToggleButton
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.rememberSliderState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import androidx.graphics.shapes.Morph
import androidx.graphics.shapes.RoundedPolygon
import com.rigatoni534.pastaboard.R
import com.rigatoni534.pastaboard.extras.TranslationExtra
import com.rigatoni534.pastaboard.ime.BackgroundImage
import com.rigatoni534.pastaboard.ime.KeyAppearance
import com.rigatoni534.pastaboard.ime.LocalKeyboardBackdrop
import com.rigatoni534.pastaboard.ime.rememberKeyboardBackdrop
import com.rigatoni534.pastaboard.ime.KeyHaptics
import com.rigatoni534.pastaboard.ime.KeyPreviewState
import com.rigatoni534.pastaboard.ime.KeyboardLayout
import com.rigatoni534.pastaboard.ime.LocalKeyAppearance
import com.rigatoni534.pastaboard.ime.LocalKeyPreview
import com.rigatoni534.pastaboard.ime.LocalKeyScale
import com.rigatoni534.pastaboard.ime.LocalShowPressPreview
import com.rigatoni534.pastaboard.ime.tools.Tool
import com.rigatoni534.pastaboard.ime.tools.ToolbarItem
import com.rigatoni534.pastaboard.ime.tools.asItem
import com.rigatoni534.pastaboard.ime.tools.moduleActionId
import com.rigatoni534.pastaboard.ime.tools.painter
import com.rigatoni534.pastaboard.modules.ModuleStore
import com.rigatoni534.pastaboard.stats.TypingStats
import com.rigatoni534.pastaboard.text.UserCorrections
import com.rigatoni534.pastaboard.text.UserWords
import com.rigatoni534.pastaboard.touch.TouchModel
import com.rigatoni534.pastaboard.ui.MorphShape
import com.rigatoni534.pastaboard.home.ExpressiveConfig
import com.rigatoni534.pastaboard.home.ShapeCatalog
import com.rigatoni534.pastaboard.home.ShapeGlyph
import com.rigatoni534.pastaboard.home.ShapeMotion
import com.rigatoni534.pastaboard.home.expressiveConfig
import com.rigatoni534.pastaboard.home.withExpressive
import com.rigatoni534.pastaboard.ui.ThemePresetRow
import kotlin.math.roundToInt
import kotlinx.coroutines.launch
import androidx.compose.ui.graphics.luminance
import androidx.compose.foundation.Image
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.spring
import androidx.compose.material3.LoadingIndicator
import androidx.compose.material3.ripple
import androidx.compose.material3.toShape
import androidx.compose.runtime.produceState
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import com.rigatoni534.pastaboard.ime.BackgroundPreset
import com.rigatoni534.pastaboard.ime.BackgroundPresets
import com.rigatoni534.pastaboard.ime.PresetPalette
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalConfiguration
import com.rigatoni534.pastaboard.ime.MaxBackdropZoom
import com.rigatoni534.pastaboard.ime.backdropCrop
import com.rigatoni534.pastaboard.ime.drawBackdropImage
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.drop

private enum class SettingsPage(
    val title: String,
    val summary: String,
    @param:DrawableRes val icon: Int,
) {
    Look("Look & feel", "Themes, colors, font, key shape", R.drawable.ms_palette),
    Glass("Liquid glass", "Glass bars, keys and popups, and where they show", R.drawable.ms_auto_awesome),
    Keys("Keys & typing", "Height, number row, vibration, sound", R.drawable.ms_keyboard),
    Text("Text correction", "Autocorrect, suggestions, autopunctuation", R.drawable.ms_spellcheck),
    Touch("Smart touch", "Hitboxes that learn how you type", R.drawable.ms_touch_app),
    Toolbar("Toolbar", "Tools above the keys", R.drawable.ms_apps),
    Clipboard("Clipboard", "History, screenshots, quick paste", R.drawable.ms_content_paste),
    Extras("Fun & extras", "Ultra Expressive, snow, translation", R.drawable.ms_download),
    Privacy("Privacy & data", "Stats, learned words, resets", R.drawable.ms_lock),
}

/** Each category gets its own Material shape. */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
private fun SettingsPage.shape(): RoundedPolygon = when (this) {
    SettingsPage.Look -> MaterialShapes.Cookie9Sided
    SettingsPage.Glass -> MaterialShapes.Gem
    SettingsPage.Keys -> MaterialShapes.Clover4Leaf
    SettingsPage.Text -> MaterialShapes.Sunny
    SettingsPage.Touch -> MaterialShapes.SoftBurst
    SettingsPage.Toolbar -> MaterialShapes.Cookie6Sided
    SettingsPage.Clipboard -> MaterialShapes.Clover8Leaf
    SettingsPage.Extras -> MaterialShapes.Flower
    SettingsPage.Privacy -> MaterialShapes.Pentagon
}

/**
 * Settings: a home page of categories (plus the Ultra Expressive switch), each opening its own
 * page with a springy slide.
 */
@Composable
fun SettingsScreen(
    settings: KeyboardSettings,
    onChange: ((KeyboardSettings) -> KeyboardSettings) -> Unit,
    onOpenTrainer: () -> Unit,
    onRunSetup: () -> Unit = {},
) {
    var pageName by rememberSaveable { mutableStateOf<String?>(null) }
    val page = pageName?.let { SettingsPage.valueOf(it) }
    val motion = MaterialTheme.motionScheme

    // Predictive back: swiping back shows the settings home underneath.
    PredictiveBackHost(
        current = page,
        backTarget = null,
        enabled = page != null,
        onBack = { pageName = null },
        label = "settingsPage",
        transitionSpec = {
            val forward = targetState != null
            with(com.rigatoni534.pastaboard.ui.SmartMotion) { smartTransform(forward) } ?: (slideInHorizontally(motion.defaultSpatialSpec()) { if (forward) it / 3 else -it / 3 } + fadeIn(motion.defaultEffectsSpec()))
                .togetherWith(slideOutHorizontally(motion.fastSpatialSpec()) { if (forward) -it / 4 else it / 4 } + fadeOut(motion.fastEffectsSpec()))
        },
    ) { p ->
        if (p == null) {
            SettingsHome(settings, onChange) {
                com.rigatoni534.pastaboard.ui.SmartMotion.open()
                pageName = it.name
            }
        } else {
            SettingsPageScaffold(p.title, Modifier, onBack = { pageName = null }) {
                when (p) {
                    SettingsPage.Look -> lookPage(settings, onChange)
                    SettingsPage.Glass -> glassPage(settings, onChange)
                    SettingsPage.Keys -> keysPage(settings, onChange)
                    SettingsPage.Text -> textPage(settings, onChange)
                    SettingsPage.Touch -> touchPage(settings, onChange, onOpenTrainer)
                    SettingsPage.Toolbar -> toolbarPage(settings, onChange)
                    SettingsPage.Clipboard -> clipboardPage(settings, onChange)
                    SettingsPage.Extras -> extrasPage(settings, onChange)
                    SettingsPage.Privacy -> privacyPage(settings, onChange, onRunSetup)
                }
            }
        }
    }
}

@Composable
private fun SettingsHome(
    settings: KeyboardSettings,
    onChange: ((KeyboardSettings) -> KeyboardSettings) -> Unit,
    onOpen: (SettingsPage) -> Unit,
) {
    val scrollBehavior = TopAppBarDefaults.exitUntilCollapsedScrollBehavior()
    Scaffold(
        modifier = Modifier.nestedScroll(scrollBehavior.nestedScrollConnection),
        contentWindowInsets = WindowInsets.safeDrawing.only(WindowInsetsSides.Top + WindowInsetsSides.Horizontal),
        topBar = {
            LargeFlexibleTopAppBar(
                title = { Text("Settings") },
                subtitle = { Text("Make Pastaboard yours") },
                scrollBehavior = scrollBehavior,
            )
        },
    ) { padding ->
        LazyColumn(
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = padding.calculateTopPadding() + 8.dp, bottom = 24.dp + com.rigatoni534.pastaboard.ui.LocalBottomBarSpace.current),
            verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            val pages = SettingsPage.entries
            items(pages.size) { i ->
                val p = pages[i]
                CategoryRow(
                    position = when (i) {
                        0 -> GroupPosition.First
                        pages.lastIndex -> GroupPosition.Last
                        else -> GroupPosition.Middle
                    },
                    icon = p.icon,
                    shape = p.shape(),
                    title = p.title,
                    summary = p.summary,
                    index = i,
                ) { onOpen(p) }
            }
        }
    }
}

/** The featured Ultra Expressive switch: a hero shape that morphs and spins when it's on. */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun UltraCard(settings: KeyboardSettings, onChange: ((KeyboardSettings) -> KeyboardSettings) -> Unit) {
    val on = settings.ultraExpressive || settings.ultraMax
    val max = settings.ultraMax
    val context = LocalContext.current
    // Five toggles within a few seconds unlocks ULTRAEXPRESSIVE.
    val toggles = remember { ArrayList<Long>() }
    val onToggle: (Boolean) -> Unit = { v ->
        val now = System.currentTimeMillis()
        toggles.removeAll { now - it > 6000 }
        toggles += now
        when {
            !v && max -> onChange { it.copy(ultraExpressive = false, ultraMax = false) }
            toggles.size >= 5 && !max -> {
                toggles.clear()
                onChange { it.copy(ultraExpressive = true, ultraMax = true) }
                Toast.makeText(context, "ULTRAEXPRESSIVE", Toast.LENGTH_LONG).show()
            }
            else -> onChange { it.copy(ultraExpressive = v) }
        }
    }
    val colors = MaterialTheme.colorScheme
    val morph = remember { Morph(MaterialShapes.Cookie9Sided, MaterialShapes.SoftBurst) }
    val transition = rememberInfiniteTransition(label = "ultra")
    val wobble by transition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(1400), RepeatMode.Reverse),
        label = "ultraWobble",
    )
    val spin by transition.animateFloat(0f, 360f, infiniteRepeatable(tween(9000, easing = LinearEasing)), label = "ultraSpin")
    val progress by animateFloatAsState(if (on) wobble else 0f, MaterialTheme.motionScheme.defaultSpatialSpec(), label = "ultraProgress")
    Surface(
        onClick = { onToggle(!on) },
        shape = RoundedCornerShape(28.dp),
        color = if (on) colors.tertiaryContainer else colors.surfaceContainerHigh,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Row(Modifier.padding(20.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(
                Modifier
                    .size(64.dp)
                    .clip(MorphShape(morph, progress, if (on) spin else 0f))
                    .background(if (on) colors.tertiary else colors.primaryContainer),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    painterResource(R.drawable.ms_auto_awesome_fill),
                    null,
                    tint = if (on) colors.onTertiary else colors.onPrimaryContainer,
                    modifier = Modifier.size(30.dp),
                )
            }
            Spacer(Modifier.width(16.dp))
            Column(Modifier.weight(1f)) {
                Text(if (max) "ULTRAEXPRESSIVE" else "Ultra Expressive", style = MaterialTheme.typography.titleLargeEmphasized)
                Text(
                    if (max) "You asked for this. Everything is far too expressive now. Turn it off to calm down."
                    else "Bouncier motion, bolder colors and keys that morph when you press them",
                    style = MaterialTheme.typography.bodyMedium,
                    color = if (on) colors.onTertiaryContainer else colors.onSurfaceVariant,
                )
            }
            Spacer(Modifier.width(8.dp))
            ExpressiveSwitch(on, onToggle)
        }
    }
}

@Composable
private fun SettingsPageScaffold(title: String, modifier: Modifier, onBack: () -> Unit, content: LazyListScope.() -> Unit) {
    val scrollBehavior = TopAppBarDefaults.exitUntilCollapsedScrollBehavior()
    Scaffold(
        modifier = modifier.nestedScroll(scrollBehavior.nestedScrollConnection),
        contentWindowInsets = WindowInsets.safeDrawing.only(WindowInsetsSides.Top + WindowInsetsSides.Horizontal),
        topBar = {
            LargeFlexibleTopAppBar(
                title = { Text(title) },
                navigationIcon = {
                    IconButton(onClick = onBack) { Icon(painterResource(R.drawable.ms_arrow_back), "Back") }
                },
                scrollBehavior = scrollBehavior,
            )
        },
    ) { padding ->
        val entrance = rememberEntrance()
        LazyColumn(
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = padding.calculateTopPadding() + 8.dp, bottom = 32.dp + com.rigatoni534.pastaboard.ui.LocalBottomBarSpace.current),
            verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            // Every row on every page springs in after the one above it.
            EntranceListScope(this, entrance).content()
        }
    }
}

/** Wraps each item of a list in [springIn], counting them in order. */
private class EntranceListScope(private val base: LazyListScope, private val entrance: Entrance) : LazyListScope by base {
    private var next = 0

    override fun item(key: Any?, contentType: Any?, content: @Composable LazyItemScope.() -> Unit) {
        val index = next++
        val e = entrance
        base.item(key, contentType) { Box(Modifier.springIn(e, index)) { content() } }
    }

    override fun items(
        count: Int,
        key: ((index: Int) -> Any)?,
        contentType: (index: Int) -> Any?,
        itemContent: @Composable LazyItemScope.(index: Int) -> Unit,
    ) {
        val first = next
        next += count
        val e = entrance
        base.items(count, key, contentType) { i -> Box(Modifier.springIn(e, first + i)) { itemContent(i) } }
    }
}

// ---- Pages ---------------------------------------------------------------------------------------

private fun LazyListScope.lookPage(settings: KeyboardSettings, onChange: ((KeyboardSettings) -> KeyboardSettings) -> Unit) {
    item { KeyboardPreview(settings) }
    item { SectionHeader("Theme") }
    item {
        Group(position = GroupPosition.First) {
            SettingTitle(R.drawable.ms_dark_mode, "Mode")
            Spacer(Modifier.height(12.dp))
            ThemeModeButtons(settings.themeMode) { mode -> onChange { it.copy(themeMode = mode) } }
        }
    }
    item {
        Group(position = GroupPosition.Middle) {
            SettingTitle(R.drawable.ms_palette, "Themes")
            Spacer(Modifier.height(8.dp))
            ThemePresetRow(settings, onChange)
        }
    }
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
        item {
            SwitchRow(GroupPosition.Middle, R.drawable.ms_palette, "Wallpaper colors", "Match your wallpaper with Material You",
                settings.dynamicColor) { v -> onChange { it.copy(dynamicColor = v) } }
        }
    }
    item {
        AnimatedVisibility(
            visible = !settings.dynamicColor || Build.VERSION.SDK_INT < Build.VERSION_CODES.S,
            enter = expandVertically() + fadeIn(),
            exit = shrinkVertically() + fadeOut(),
        ) {
            Group(position = GroupPosition.Middle) {
                SettingTitle(R.drawable.ms_palette, "Custom color")
                Spacer(Modifier.height(12.dp))
                ColorSwatches(settings.seedColor) { c -> onChange { it.copy(seedColor = c) } }
                Spacer(Modifier.height(16.dp))
                SettingSubtitle("Palette style")
                FlowRow(Modifier.padding(start = 34.dp, top = 4.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    ColorStyle.entries.forEach { style ->
                        FilterChip(
                            selected = settings.colorStyle == style,
                            onClick = { onChange { it.copy(colorStyle = style) } },
                            label = { Text(style.label) },
                        )
                    }
                }
                Spacer(Modifier.height(8.dp))
                SettingSubtitle("Contrast")
                Row(Modifier.padding(start = 34.dp, top = 4.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf(0f to "Standard", 0.5f to "Medium", 1f to "High").forEach { (level, label) ->
                        FilterChip(
                            selected = settings.contrast == level,
                            onClick = { onChange { it.copy(contrast = level) } },
                            label = { Text(label) },
                        )
                    }
                }
            }
        }
    }
    item {
        SwitchRow(GroupPosition.Last, R.drawable.ms_dark_mode, "Pure black", "Black background in dark mode, easier on OLED batteries",
            settings.amoled) { v -> onChange { it.copy(amoled = v) } }
    }

    item { SectionHeader("Background") }
    item { BackgroundImageItem(settings, onChange) }

    item { SectionHeader("Keys") }
    item {
        Group(position = GroupPosition.First) {
            SettingTitle(R.drawable.ms_keyboard, "Key shape")
            Spacer(Modifier.height(12.dp))
            ConnectedChoice(KeyShape.entries, settings.keyShape, { it.label }) { s -> onChange { it.copy(keyShape = s) } }
        }
    }
    item {
        SwitchRow(GroupPosition.Middle, R.drawable.ms_text_fields, "Hint characters", "Show each key's hold-for symbol in its corner",
            settings.keyHints) { v -> onChange { it.copy(keyHints = v) } }
    }
    item { FontItem(settings, onChange, GroupPosition.Last) }
}

private fun LazyListScope.keysPage(settings: KeyboardSettings, onChange: ((KeyboardSettings) -> KeyboardSettings) -> Unit) {
    item { KeyboardPreview(settings) }
    item { SectionHeader("Layout") }
    item {
        SwitchRow(GroupPosition.First, R.drawable.ms_dialpad, "Number row", "Always show 1–0 above the letters",
            settings.numberRow) { v -> onChange { it.copy(numberRow = v) } }
    }
    if (settings.numberRow) {
        item {
            SwitchRow(GroupPosition.Middle, R.drawable.ms_emoji_symbols, "Extra symbol row",
                "Symbol pages get one more row of symbols, so their keys are the same size as the letters",
                settings.symbolRow) { v -> onChange { it.copy(symbolRow = v) } }
        }
    }
    item {
        val height = rememberSliderState(value = settings.heightScale, steps = 13, trackRange = MinHeightScale..MaxHeightScale)
        Group(position = GroupPosition.Middle) {
            SettingTitle(R.drawable.ms_height, "Keyboard height")
            LabeledValue("Height", "${(height.value * 100).roundToInt()}%")
            Slider(state = height, onValueChange = { height.value = it }, onValueChangeFinished = { onChange { s -> s.copy(heightScale = height.value) } })
        }
    }
    item { KeySizeItem(settings, onChange) }

    item { SectionHeader("Pressing keys") }
    item {
        SwitchRow(GroupPosition.First, R.drawable.ms_chat_bubble, "Popup on key press", "Show a bubble above each key you tap",
            settings.keyPopup) { v -> onChange { it.copy(keyPopup = v) } }
    }
    item {
        Group(position = GroupPosition.Last) {
            SettingTitle(R.drawable.ms_timer, "Long-press delay")
            Spacer(Modifier.height(12.dp))
            ConnectedChoice(listOf(200, 300, 450), settings.longPressMs, { when (it) { 200 -> "Short"; 300 -> "Medium"; else -> "Long" } }) { ms ->
                onChange { it.copy(longPressMs = ms) }
            }
        }
    }

    item { SectionHeader("Feedback") }
    item {
        val context = LocalContext.current
        val haptics = remember { KeyHaptics(context) }
        val strength = rememberSliderState(value = settings.vibration, steps = 19)
        val length = rememberSliderState(value = settings.vibrationMs.toFloat(), steps = 8, trackRange = 5f..50f)
        Group(position = GroupPosition.First) {
            SettingTitle(R.drawable.ms_vibration, "Vibration")
            LabeledValue("Strength", if (strength.value <= 0f) "Off" else "${(strength.value * 100).roundToInt()}%")
            Slider(
                state = strength,
                onValueChange = {
                    if (it != strength.value) haptics.preview(it, length.value.roundToInt())
                    strength.value = it
                },
                onValueChangeFinished = { onChange { s -> s.copy(vibration = strength.value) } },
            )
            LabeledValue("Duration", "${length.value.roundToInt()} ms")
            Slider(
                state = length,
                onValueChange = {
                    if (it != length.value) haptics.preview(strength.value, it.roundToInt())
                    length.value = it
                },
                onValueChangeFinished = { onChange { s -> s.copy(vibrationMs = length.value.roundToInt()) } },
            )
        }
    }
    item {
        val context = LocalContext.current
        val audio = remember { context.getSystemService(AudioManager::class.java) }
        val volume = rememberSliderState(value = settings.keySound, steps = 9)
        Group(position = GroupPosition.Last) {
            SettingTitle(R.drawable.ms_volume_up, "Key sound")
            LabeledValue("Volume", if (volume.value <= 0f) "Off" else "${(volume.value * 100).roundToInt()}%")
            Slider(
                state = volume,
                onValueChange = {
                    if (it != volume.value && it > 0f) audio?.playSoundEffect(AudioManager.FX_KEYPRESS_STANDARD, it)
                    volume.value = it
                },
                onValueChangeFinished = { onChange { s -> s.copy(keySound = volume.value) } },
            )
        }
    }
}

private fun LazyListScope.textPage(settings: KeyboardSettings, onChange: ((KeyboardSettings) -> KeyboardSettings) -> Unit) {
    item { SectionHeader("While you type") }
    item {
        SwitchRow(GroupPosition.First, R.drawable.ms_spellcheck, "Autocorrect",
            "Fix typos when you finish a word. Backspace right after a fix puts your word back.",
            settings.autocorrect) { v -> onChange { it.copy(autocorrect = v) } }
    }
    item {
        SwitchRow(GroupPosition.Middle, R.drawable.ms_notes, "Suggestions", "Show word suggestions above the keys",
            settings.suggestions) { v -> onChange { it.copy(suggestions = v) } }
    }
    item {
        SwitchRow(GroupPosition.Middle, R.drawable.ms_shift, "Auto-capitalization", "Capitalize the first letter of each sentence",
            settings.autoCapitalize) { v -> onChange { it.copy(autoCapitalize = v) } }
    }
    item {
        SwitchRow(GroupPosition.Last, R.drawable.ms_space_bar, "Double-space period", "Tap space twice to end a sentence",
            settings.doubleSpacePeriod) { v -> onChange { it.copy(doubleSpacePeriod = v) } }
    }
    item { SectionHeader("Your words") }
    item {
        val context = LocalContext.current
        var open by rememberSaveable { mutableStateOf(false) }
        val counts = remember(open) { UserWords.get(context).size to UserCorrections.get(context).size }
        Group(position = GroupPosition.Single, onClick = { open = true }) {
            SettingTitle(R.drawable.ms_notes, "Personal dictionary")
            SettingSubtitle(
                if (counts.first == 0 && counts.second == 0) "Add words, shortcuts like omw → On my way!, and words autocorrect should never use"
                else "${counts.first} word${if (counts.first == 1) "" else "s"} · ${counts.second} shortcut${if (counts.second == 1) "" else "s"} and fixes",
            )
        }
        if (open) DictionarySheet(onDismiss = { open = false })
    }
    item { SectionHeader("Experimental") }
    item {
        SwitchRow(GroupPosition.Single, R.drawable.ms_auto_awesome, "Autopunctuation",
            "Apostrophes (dont → don't) and a capital I; commas after openers like \"yes\" or \"by the way\" and before \"but\"; " +
                "and question marks for questions when you double-space, type a period, or press send",
            settings.autopunctuation) { v -> onChange { it.copy(autopunctuation = v) } }
    }
}

private fun LazyListScope.touchPage(
    settings: KeyboardSettings,
    onChange: ((KeyboardSettings) -> KeyboardSettings) -> Unit,
    onOpenTrainer: () -> Unit,
) {
    item { SectionHeader("Learning") }
    item {
        SwitchRow(GroupPosition.First, R.drawable.ms_touch_app, "Learn from my typing",
            "Hitboxes adapt to where you actually tap as you type anywhere, including fixes you make later on. " +
                "Only tap positions are saved, never what you type. Always off in password fields.",
            settings.learnFromTyping) { v -> onChange { it.copy(learnFromTyping = v) } }
    }
    item {
        val taps = TouchModel.version.let { TouchModel.sampleCount }
        Group(position = GroupPosition.Middle, onClick = onOpenTrainer) {
            SettingTitle(R.drawable.ms_model_training, "Touch trainer")
            SettingSubtitle(if (taps == 0) "Type a few phrases with your keyboard to tune your hitboxes" else "$taps taps learned · keep training to improve")
        }
    }
    item {
        SwitchRow(GroupPosition.Last, R.drawable.ms_visibility, "Always show hitboxes",
            "Draw each key's learned touch area on the keyboard all the time, so you can watch it adapt",
            settings.alwaysShowHitboxes) { v -> onChange { it.copy(alwaysShowHitboxes = v) } }
    }
    item { SectionHeader("Fix a key") }
    item {
        var open by rememberSaveable { mutableStateOf(false) }
        val fixed = TouchModel.version.let { TouchModel.overriddenKeys.size }
        Group(position = GroupPosition.Single, onClick = { open = true }) {
            SettingTitle(R.drawable.ms_tune, "Fix one key")
            SettingSubtitle(
                if (fixed == 0) "One key acting up? Reset, lock or adjust just that key instead of starting over"
                else "$fixed key${if (fixed == 1) " has" else "s have"} a manual fix · tap to change",
            )
        }
        if (open) KeyFixSheet(onDismiss = { open = false })
    }
    item { SectionHeader("Your touch data") }
    item { TouchDataButtons() }
}

private fun LazyListScope.toolbarPage(settings: KeyboardSettings, onChange: ((KeyboardSettings) -> KeyboardSettings) -> Unit) {
    val allItems: () -> List<ToolbarItem> = {
        Tool.entries.map { it.asItem() } + ModuleStore.all().filter { it.enabled }.flatMap { m ->
            m.manifest.actions.map { ToolbarItem(moduleActionId(m.manifest.id, it.id), it.label, iconPath = it.icon) }
        }
    }
    item { SectionHeader("Hide toolbar") }
    val modes = listOf(
        Triple("off", "Show the toolbar", "Tools, suggestions and chips above the keys"),
        Triple("grow", "Full hide, grow keys", "No toolbar at all. The keys get taller to fill its space"),
        Triple("shrink", "Full hide, don't grow keys", "No toolbar at all. The keyboard gets shorter"),
        Triple("tools", "Only hide tools", "Keep word suggestions and clipboard chips, hide the tool buttons"),
    )
    modes.forEachIndexed { i, (id, title, sub) ->
        item {
            Group(
                position = when (i) { 0 -> GroupPosition.First; modes.lastIndex -> GroupPosition.Last; else -> GroupPosition.Middle },
                onClick = { onChange { it.copy(hideToolbar = id) } },
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text(title, style = MaterialTheme.typography.titleMedium)
                        Text(sub, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    com.rigatoni534.pastaboard.ui.glass.RadioButton(selected = settings.hideToolbar == id, onClick = null)
                }
            }
        }
    }
    item {
        Text(
            "With the toolbar hidden, tools like Translate and Resize can't be opened from the keyboard. Emoji tabs and emoji search still show.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(start = 8.dp, top = 8.dp),
        )
    }
    item { SectionHeader("Voice typing") }
    item {
        SwitchRow(GroupPosition.Single, R.drawable.ms_mic, "Voice in the toolbar",
            "Voice typing stays up in the toolbar so you can still see and use the keys",
            settings.voiceCompact) { v -> onChange { it.copy(voiceCompact = v) } }
    }
    item { SectionHeader("Tools") }
    item {
        Group(position = GroupPosition.First) {
            SettingTitle(R.drawable.ms_apps, "Toolbar tools")
            SettingSubtitle("Up to $MaxToolbarItems. Reorder them by long-pressing in the keyboard's menu.")
            FlowRow(Modifier.padding(start = 34.dp, top = 8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                ModuleStore.version
                allItems().forEach { tool ->
                    val pinned = tool.id in settings.toolbar
                    FilterChip(
                        selected = pinned,
                        enabled = pinned || settings.toolbar.size < MaxToolbarItems,
                        onClick = {
                            onChange { s -> s.copy(toolbar = if (pinned) s.toolbar - tool.id else s.toolbar + tool.id) }
                        },
                        label = { Text(tool.label) },
                        leadingIcon = { Icon(tool.painter(pinned), null, Modifier.size(18.dp)) },
                    )
                }
            }
        }
    }
    item {
        Group(position = GroupPosition.Last) {
            SettingTitle(R.drawable.ms_push_pin, "Right slot")
            SettingSubtitle("Always visible, even when suggestions or emoji tabs fill the toolbar")
            FlowRow(Modifier.padding(start = 34.dp, top = 8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                allItems().forEach { tool ->
                    FilterChip(
                        selected = settings.omniTool == tool.id,
                        onClick = { onChange { it.copy(omniTool = tool.id) } },
                        label = { Text(tool.label) },
                        leadingIcon = { Icon(tool.painter(false), null, Modifier.size(18.dp)) },
                    )
                }
            }
        }
    }
}

/** Clipboard history, what pops up in the toolbar, and quick paste. */
private fun LazyListScope.clipboardPage(settings: KeyboardSettings, onChange: ((KeyboardSettings) -> KeyboardSettings) -> Unit) {
    item { SectionHeader("History") }
    item {
        SwitchRow(GroupPosition.First, R.drawable.ms_content_paste, "Clipboard history",
            "Keep things you copy so you can paste them later. Turning it off forgets recent copies (pinned ones stay).",
            settings.clipboardEnabled) { v -> onChange { it.copy(clipboardEnabled = v) } }
    }
    item {
        val count = rememberSliderState(value = settings.clipRecentCount.toFloat(), steps = 8, trackRange = 1f..10f)
        Group(position = GroupPosition.Middle) {
            SettingTitle(R.drawable.ms_history, "Recent items to keep")
            LabeledValue("Items", "${count.value.roundToInt()}")
            Slider(
                state = count,
                enabled = settings.clipboardEnabled,
                onValueChange = { count.value = it },
                onValueChangeFinished = { onChange { s -> s.copy(clipRecentCount = count.value.roundToInt()) } },
            )
        }
    }
    item {
        val minutes = rememberSliderState(value = settings.clipRecentMinutes.toFloat(), trackRange = 1f..120f)
        Group(position = GroupPosition.Last) {
            SettingTitle(R.drawable.ms_schedule, "Keep recent items for")
            LabeledValue("Time", formatMinutes(minutes.value.roundToInt()))
            Slider(
                state = minutes,
                enabled = settings.clipboardEnabled,
                onValueChange = { minutes.value = it },
                onValueChangeFinished = { onChange { s -> s.copy(clipRecentMinutes = minutes.value.roundToInt()) } },
            )
        }
    }

    item { SectionHeader("In the toolbar") }
    item {
        SwitchRow(GroupPosition.First, R.drawable.ms_content_paste, "New copies",
            "Show something you just copied in the toolbar, ready to paste",
            settings.clipboardChip) { v -> onChange { it.copy(clipboardChip = v) } }
    }
    item {
        val context = LocalContext.current
        val permission = if (Build.VERSION.SDK_INT >= 33) Manifest.permission.READ_MEDIA_IMAGES else Manifest.permission.READ_EXTERNAL_STORAGE
        val launcher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
            if (granted) onChange { it.copy(screenshotChip = true) }
            else Toast.makeText(context, "Pastaboard needs photo access to copy new screenshots", Toast.LENGTH_SHORT).show()
        }
        SwitchRow(GroupPosition.Last, R.drawable.ms_image, "Automatically copy screenshots",
            "Each screenshot you take goes straight to your clipboard and pops up in the toolbar, ready to send. Needs photo access.",
            settings.screenshotChip) { v ->
            when {
                !v -> onChange { it.copy(screenshotChip = false) }
                context.checkSelfPermission(permission) == PackageManager.PERMISSION_GRANTED -> onChange { it.copy(screenshotChip = true) }
                else -> launcher.launch(permission)
            }
        }
    }

    item { SectionHeader("Quick paste") }
    item {
        SwitchRow(GroupPosition.First, R.drawable.ms_send, "Quick paste",
            "Swipe a clipboard item right to paste it, then send it right away if the app has a Send button",
            settings.quickPaste) { v -> onChange { it.copy(quickPaste = v, quickPasteOnTap = v && it.quickPasteOnTap) } }
    }
    item {
        AnimatedVisibility(
            visible = settings.quickPaste,
            enter = expandVertically() + fadeIn(),
            exit = shrinkVertically() + fadeOut(),
        ) {
            SwitchRow(GroupPosition.Last, R.drawable.ms_touch_app, "Tap to quick paste",
                "Plain taps paste and send too, not just swipes",
                settings.quickPasteOnTap) { v -> onChange { it.copy(quickPasteOnTap = v) } }
        }
    }
}

private fun formatMinutes(m: Int): String = when {
    m < 60 -> "$m min"
    m % 60 == 0 -> "${m / 60} h"
    else -> "${m / 60} h ${m % 60} min"
}

private fun LazyListScope.glassPage(settings: KeyboardSettings, onChange: ((KeyboardSettings) -> KeyboardSettings) -> Unit) {
    item { LiquidGlassSettings(settings, onChange) }
    item {
        Text(
            "Bending and blurring what's behind the glass needs Android 13 or newer. On older versions the glass is a flat tint.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(start = 8.dp, top = 12.dp),
        )
    }
}

private fun LazyListScope.extrasPage(settings: KeyboardSettings, onChange: ((KeyboardSettings) -> KeyboardSettings) -> Unit) {
    item { SectionHeader("Motion") }
    item { UltraCard(settings, onChange) }
    item { Spacer(Modifier.height(8.dp)) }
    item {
        SwitchRow(GroupPosition.Middle, R.drawable.ms_auto_awesome, "Smart Expressive",
            "Animations follow what you tap: it swells up and melts into the page it opens, and back shrinks the page into where it came from",
            settings.smartExpressive) { v -> onChange { it.copy(smartExpressive = v) } }
    }
    item {
        SwitchRow(GroupPosition.Last, R.drawable.ms_verified, "Faithful Expressive",
            "Material 3 Expressive by the book: the standard motion springs and type scale. Ultra Expressive and Smart Expressive stay off while this is on.",
            settings.faithfulExpressive) { v -> onChange { it.copy(faithfulExpressive = v) } }
    }
    item { SnowSettings(settings, onChange) }
    item { SectionHeader("Downloads") }
    item { Group(position = GroupPosition.Single) { TranslationExtra(settings, onChange) } }
    item {
        Text(
            "Pastaboard only goes online to download extras you choose. Your typing never leaves your phone.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(start = 8.dp, top = 12.dp),
        )
    }
}

private fun LazyListScope.privacyPage(
    settings: KeyboardSettings,
    onChange: ((KeyboardSettings) -> KeyboardSettings) -> Unit,
    onRunSetup: () -> Unit,
) {
    item { SectionHeader("Stats") }
    item {
        SwitchRow(GroupPosition.First, R.drawable.ms_bar_chart, "Typing stats",
            "Count words, letters and typing time on the Home tab. Numbers only, never text.",
            settings.statsEnabled) { v -> onChange { it.copy(statsEnabled = v) } }
    }
    item {
        val context = LocalContext.current
        Group(position = GroupPosition.Last) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    SettingTitle(R.drawable.ms_restart_alt, "Reset stats")
                    SettingSubtitle("Start counting from zero")
                }
                TextButton(onClick = {
                    TypingStats.reset(context)
                    Toast.makeText(context, "Stats reset", Toast.LENGTH_SHORT).show()
                }) { Text("Reset") }
            }
        }
    }
    item { SectionHeader("Learned data") }
    item {
        val context = LocalContext.current
        val learned = remember { UserWords.get(context) }
        val fixes = remember { UserCorrections.get(context) }
        var words by remember { mutableIntStateOf(learned.size) }
        var fixCount by remember { mutableIntStateOf(fixes.size) }
        Group(position = GroupPosition.First) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    SettingTitle(R.drawable.ms_text_fields, "Learned words and fixes")
                    SettingSubtitle(
                        if (words == 0 && fixCount == 0) "Words you keep by undoing a correction, and typos you fix yourself"
                        else "$words word${if (words == 1) "" else "s"} and $fixCount fix${if (fixCount == 1) "" else "es"} kept on this phone",
                    )
                }
                TextButton(
                    onClick = {
                        learned.clear()
                        fixes.clear()
                        words = 0
                        fixCount = 0
                    },
                    enabled = words > 0 || fixCount > 0,
                ) { Text("Clear") }
            }
        }
    }
    item {
        Group(position = GroupPosition.Last) {
            SettingTitle(R.drawable.ms_touch_app, "Touch data")
            SettingSubtitle("Your learned hitboxes")
            Spacer(Modifier.height(8.dp))
            TouchDataButtons(inline = true)
        }
    }
    item { SectionHeader("Setup") }
    item {
        Group(position = GroupPosition.Single, onClick = onRunSetup) {
            SettingTitle(R.drawable.ms_restart_alt, "Redo setup")
            SettingSubtitle("Go through the welcome again to pick your look, feel, modules and extras. Your data stays.")
        }
    }
}

// ---- Pieces ----------------------------------------------------------------------------------------

/**
 * Key size: how wide keys are (by shrinking the gaps between them) and how tall they are within
 * each row. The keyboard itself stays the same size; Keyboard height changes that.
 */
@Composable
private fun KeySizeItem(settings: KeyboardSettings, onChange: ((KeyboardSettings) -> KeyboardSettings) -> Unit) {
    // Width is shown as how much of its slot a key fills, so "more" means a bigger key.
    fun widthOf(gap: Float) = (MaxKeyGap - gap) / (MaxKeyGap - MinKeyGap)
    fun gapOf(width: Float) = MaxKeyGap - width * (MaxKeyGap - MinKeyGap)
    val width = rememberSliderState(value = widthOf(settings.keyGap), trackRange = 0f..1f)
    val height = rememberSliderState(value = settings.keyHeightFraction, trackRange = MinKeyHeightFraction..MaxKeyHeightFraction)
    // Follow the setting when it changes elsewhere (like Reset).
    LaunchedEffect(settings.keyGap) { width.value = widthOf(settings.keyGap) }
    LaunchedEffect(settings.keyHeightFraction) { height.value = settings.keyHeightFraction }
    val save by rememberUpdatedState(onChange)
    fun commit() = save { it.copy(keyGap = gapOf(width.value), keyHeightFraction = height.value) }
    val changed = settings.keyGap != DefaultKeyGap || settings.keyHeightFraction != DefaultKeyHeightFraction
    Group(position = GroupPosition.Last) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                SettingTitle(R.drawable.ms_keyboard, "Key size")
                SettingSubtitle("Bigger keys mean smaller gaps between them. The keyboard stays the same size.")
            }
            TextButton(enabled = changed, onClick = {
                save { it.copy(keyGap = DefaultKeyGap, keyHeightFraction = DefaultKeyHeightFraction) }
            }) { Text("Reset") }
        }
        Spacer(Modifier.height(8.dp))
        LabeledValue("Width", "${(width.value * 100).roundToInt()}%")
        Slider(state = width, onValueChange = { width.value = it }, onValueChangeFinished = { commit() })
        LabeledValue("Height", "${(height.value * 100).roundToInt()}%")
        Slider(state = height, onValueChange = { height.value = it }, onValueChangeFinished = { commit() })
    }
}

/**
 * A keyboard-shaped frame showing the background as it will be framed: drag to move it, pinch to
 * zoom. Faint key outlines show where the keys will sit. Saves shortly after you stop.
 */
@Composable
private fun BackgroundCropEditor(settings: KeyboardSettings, onChange: ((KeyboardSettings) -> KeyboardSettings) -> Unit) {
    val backdrop = rememberKeyboardBackdrop(settings)
    val colors = MaterialTheme.colorScheme
    var zoom by remember(settings.backgroundImage) { mutableFloatStateOf(settings.backgroundZoom) }
    var cx by remember(settings.backgroundImage) { mutableFloatStateOf(settings.backgroundX) }
    var cy by remember(settings.backgroundImage) { mutableFloatStateOf(settings.backgroundY) }
    val save by rememberUpdatedState(onChange)
    LaunchedEffect(settings.backgroundImage) {
        snapshotFlow { Triple(zoom, cx, cy) }.drop(1).collectLatest { (z, x, y) ->
            delay(350)
            save { it.copy(backgroundZoom = z, backgroundX = x, backgroundY = y) }
        }
    }
    val aspect = LocalConfiguration.current.screenWidthDp / (290f * settings.heightScale)
    val scrim = colors.surfaceContainer
    val keyColor = colors.surfaceContainerHighest
    Box(
        Modifier
            .fillMaxWidth()
            .aspectRatio(aspect)
            .clip(RoundedCornerShape(16.dp))
            .background(scrim)
            .pointerInput(backdrop?.image) {
                val img = backdrop?.image ?: return@pointerInput
                detectTransformGestures { _, pan, gestureZoom, _ ->
                    val w = size.width.toFloat()
                    val h = size.height.toFloat()
                    val z = (zoom * gestureZoom).coerceIn(1f, MaxBackdropZoom)
                    val crop = backdropCrop(img.width, img.height, w, h, z, cx, cy)
                    // Dragging the picture right brings more of its left side into view.
                    val moved = backdropCrop(
                        img.width, img.height, w, h, z,
                        crop.center.x - pan.x / w * crop.width,
                        crop.center.y - pan.y / h * crop.height,
                    )
                    zoom = z
                    cx = moved.center.x
                    cy = moved.center.y
                }
            }
            .drawBehind {
                val img = backdrop?.image ?: return@drawBehind
                drawBackdropImage(img, backdropCrop(img.width, img.height, size.width, size.height, zoom, cx, cy), size)
                drawRect(scrim.copy(alpha = backdrop.dim))
                // Ghost keys: a toolbar strip, then four rows of ten.
                val top = size.height * 0.17f
                val gap = size.width * 0.012f
                val rowH = (size.height - top - gap) / 4f
                val keyW = (size.width - gap) / 10f
                for (r in 0 until 4) for (c in 0 until 10) {
                    drawRoundRect(
                        keyColor.copy(alpha = 0.45f * backdrop.keyOpacity),
                        topLeft = Offset(gap + c * keyW, top + r * rowH),
                        size = Size(keyW - gap, rowH - gap),
                        cornerRadius = CornerRadius(gap * 1.5f),
                    )
                }
            },
    )
    Row(Modifier.fillMaxWidth().padding(top = 4.dp), horizontalArrangement = Arrangement.End) {
        TextButton(
            enabled = zoom != 1f || cx != 0.5f || cy != 0.5f,
            onClick = {
                zoom = 1f
                cx = 0.5f
                cy = 0.5f
            },
        ) { Text("Reset") }
    }
}

/**
 * Behind the keys: a ready-made scene or shape pattern, or one of your photos. Then tune how much
 * it's toned down and how see-through keys are.
 */
@Composable
private fun BackgroundImageItem(settings: KeyboardSettings, onChange: ((KeyboardSettings) -> KeyboardSettings) -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val hasImage = settings.backgroundImage != 0L
    val colors = MaterialTheme.colorScheme
    val dark = colors.surface.luminance() < 0.5f
    val palette = remember(colors, dark) { PresetPalette.from(colors, dark) }
    var applying by remember { mutableStateOf<String?>(null) }
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) {
            scope.launch {
                if (BackgroundImage.save(context, uri)) {
                    onChange {
                        it.copy(backgroundImage = System.currentTimeMillis(), backgroundPreset = "",
                            backgroundZoom = 1f, backgroundX = 0.5f, backgroundY = 0.5f)
                    }
                }
                else Toast.makeText(context, "Couldn't open that image", Toast.LENGTH_SHORT).show()
            }
        }
    }
    fun applyPreset(preset: BackgroundPreset) {
        applying = preset.id
        scope.launch {
            val ok = BackgroundPresets.apply(context, preset, palette)
            applying = null
            if (ok) {
                onChange {
                    it.copy(
                        backgroundImage = System.currentTimeMillis(), backgroundPreset = preset.id,
                        backgroundZoom = 1f, backgroundX = 0.5f, backgroundY = 0.5f,
                        // A light tint keeps the keys readable over a ready-made background.
                        backgroundDim = if (it.backgroundPreset.isEmpty()) 0.15f else it.backgroundDim,
                    )
                }
            } else {
                Toast.makeText(context, "Couldn't make that background", Toast.LENGTH_SHORT).show()
            }
        }
    }
    // Shape patterns follow your theme colors (and older drawn scenes get swapped for the photos).
    val current = BackgroundPreset.byId(settings.backgroundPreset)
    LaunchedEffect(current, palette) {
        if (current != null && hasImage && BackgroundPresets.isStale(context, current, palette)) applyPreset(current)
    }
    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Group(position = GroupPosition.First) {
            SettingTitle(R.drawable.ms_wallpaper, "Ready-made")
            SettingSubtitle("Real nature photos, shape patterns in your theme colors, and Expressives, shapes that move")
            Spacer(Modifier.height(12.dp))
            PresetRow("Nature", BackgroundPreset.entries.filter { !it.shapes }, palette, settings.backgroundPreset, applying, ::applyPreset)
            Spacer(Modifier.height(10.dp))
            PresetRow("Shapes", BackgroundPreset.entries.filter { it.shapes && !it.animated }, palette, settings.backgroundPreset, applying, ::applyPreset)
            Spacer(Modifier.height(10.dp))
            PresetRow("Expressives", BackgroundPreset.entries.filter { it.animated }, palette, settings.backgroundPreset, applying, ::applyPreset)
        }
        Group(position = if (hasImage) GroupPosition.Middle else GroupPosition.Last) {
            SettingTitle(R.drawable.ms_image, "Your photo")
            SettingSubtitle(
                when {
                    !hasImage -> "Put one of your photos behind the keys"
                    current != null -> "Showing ${current.label}" + (if (current.animated) " · bouncing behind the keys" else "") +
                        (current.credit?.let { " · Photo: $it" } ?: "")
                    else -> "Your picture shows behind the keys"
                },
            )
            Row(Modifier.padding(start = 34.dp, top = 8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(onClick = { picker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) }) {
                    Text(if (hasImage && current == null) "Change" else "Choose image")
                }
                if (hasImage) {
                    OutlinedButton(onClick = {
                        BackgroundImage.clear(context)
                        onChange { it.copy(backgroundImage = 0L, backgroundPreset = "") }
                    }) { Text("Remove") }
                }
            }
        }
        AnimatedVisibility(visible = hasImage, enter = expandVertically() + fadeIn(), exit = shrinkVertically() + fadeOut()) {
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                // Each Expressive is tuned here: jellyness, how many shapes, how fast, which shapes.
                if (current?.animated == true) ExpressiveTuning(current, settings, onChange)
                // Moving shapes have no picture to crop.
                if (current?.animated != true) Group(position = GroupPosition.Middle) {
                    SettingTitle(R.drawable.ms_image, "Move & crop")
                    SettingSubtitle("Drag to move the picture, pinch to zoom in")
                    Spacer(Modifier.height(10.dp))
                    BackgroundCropEditor(settings, onChange)
                }
                val dim = rememberSliderState(value = settings.backgroundDim, trackRange = 0f..0.9f)
                Group(position = GroupPosition.Middle) {
                    SettingTitle(R.drawable.ms_dark_mode, "Tone down")
                    LabeledValue("Amount", "${(dim.value * 100).roundToInt()}%")
                    Slider(state = dim, onValueChange = { dim.value = it }, onValueChangeFinished = { onChange { s -> s.copy(backgroundDim = dim.value) } })
                }
                val opacity = rememberSliderState(value = settings.keyOpacity, trackRange = 0.3f..1f)
                Group(position = if (current?.animated == true) GroupPosition.Last else GroupPosition.Middle) {
                    SettingTitle(R.drawable.ms_keyboard, "Key opacity")
                    LabeledValue("Opacity", "${(opacity.value * 100).roundToInt()}%")
                    Slider(state = opacity, onValueChange = { opacity.value = it }, onValueChangeFinished = { onChange { s -> s.copy(keyOpacity = opacity.value) } })
                }
                val blur = rememberSliderState(value = settings.keyBlur, trackRange = 0f..1f)
                // Frosted keys blur a still picture, and Expressives have none (they move).
                if (current?.animated != true) Group(position = GroupPosition.Last) {
                    SettingTitle(R.drawable.ms_auto_awesome, "Key blur")
                    SettingSubtitle("Frosted glass: keys blur the picture behind them. Works best with lower key opacity.")
                    LabeledValue("Blur", if (blur.value < 0.01f) "Off" else "${(blur.value * 100).roundToInt()}%")
                    Slider(state = blur, onValueChange = { blur.value = it }, onValueChangeFinished = { onChange { s -> s.copy(keyBlur = blur.value) } })
                }
            }
        }
    }
}


/** What each Expressive is, shown above its settings. */
private fun ExpressiveBlurb(motion: ShapeMotion) = when (motion) {
    ShapeMotion.Float -> "Shapes drift around and bump into each other like jelly."
    ShapeMotion.Bounce -> "The same shapes, falling and bouncing off the floor."
    ShapeMotion.Spin -> "The same shapes, each spinning at its own pace."
    ShapeMotion.React -> "The same shapes, waking up as you type. Every key you press nudges them."
}

/** The settings of the chosen Expressive. Each one keeps its own. */
@Composable
private fun ExpressiveTuning(preset: BackgroundPreset, settings: KeyboardSettings, onChange: ((KeyboardSettings) -> KeyboardSettings) -> Unit) {
    val motion = preset.motion ?: return
    val config = settings.expressiveConfig(motion)
    var resets by remember { mutableIntStateOf(0) }
    fun update(change: (ExpressiveConfig) -> ExpressiveConfig) =
        onChange { s -> s.withExpressive(motion, change(s.expressiveConfig(motion))) }
    // New sliders when the style changes or it's reset, so they start at the right values.
    key(motion, resets) {
        Group(position = GroupPosition.Middle) {
            SettingTitle(R.drawable.ms_tune, "Tune ${preset.label}")
            SettingSubtitle(ExpressiveBlurb(motion))
            TuneSlider("Jellyness", config.jelly, ExpressiveConfig.JellyRange, 0, { if (it < 0.05f) "Rigid" else "${(it * 100).roundToInt()}%" }) { v -> update { it.copy(jelly = v) } }
            TuneSlider("Shape count", config.count.toFloat(), ExpressiveConfig.MinCount.toFloat()..ExpressiveConfig.MaxCount.toFloat(),
                ExpressiveConfig.MaxCount - ExpressiveConfig.MinCount - 1, { it.roundToInt().toString() }) { v -> update { it.copy(count = v.roundToInt()) } }
            TuneSlider("Speed", config.speed, ExpressiveConfig.SpeedRange, 0, { "${"%.1f".format(it)}×" }) { v -> update { it.copy(speed = v) } }
            TuneSlider("Shape size", config.size, ExpressiveConfig.SizeRange, 0, { "${(it * 100).roundToInt()}%" }) { v -> update { it.copy(size = v) } }
            TuneSlider("Shape opacity", config.opacity, ExpressiveConfig.OpacityRange, 0, { "${(it * 100).roundToInt()}%" }) { v -> update { it.copy(opacity = v) } }
            val extraRange = ExpressiveConfig.extraRange(motion)
            if (extraRange != null) {
                TuneSlider(ExpressiveConfig.extraLabel(motion).orEmpty(), config.extra, extraRange, 0, { "${(it * 100).roundToInt()}%" }) { v -> update { it.copy(extra = v) } }
            }
            Spacer(Modifier.height(12.dp))
            Text(
                "Shapes",
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(start = 34.dp, bottom = 6.dp),
            )
            FlowRow(
                Modifier.padding(start = 34.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                for (i in 0 until ShapeCatalog.size) {
                    val on = config.isOn(i)
                    FilterChip(
                        selected = on,
                        onClick = { update { it.toggled(i) } },
                        label = { Text(ShapeCatalog.names[i]) },
                        leadingIcon = { ShapeGlyph(i, if (on) MaterialTheme.colorScheme.onSecondaryContainer else MaterialTheme.colorScheme.onSurfaceVariant, 18.dp) },
                    )
                }
            }
            Row(Modifier.fillMaxWidth().padding(top = 4.dp), horizontalArrangement = Arrangement.End) {
                TextButton(
                    enabled = config != ExpressiveConfig(),
                    onClick = { update { ExpressiveConfig() }; resets++ },
                ) { Text("Reset ${preset.label}") }
            }
        }
    }
}

/** One labeled slider: shows the value while dragging, saves when you let go. */
@Composable
private fun TuneSlider(
    label: String,
    value: Float,
    range: ClosedFloatingPointRange<Float>,
    steps: Int,
    format: (Float) -> String,
    onDone: (Float) -> Unit,
) {
    val state = rememberSliderState(value = value, steps = steps, trackRange = range)
    LabeledValue(label, format(state.value))
    Slider(state = state, onValueChange = { state.value = it }, onValueChangeFinished = { onDone(state.value) })
}

/** A labeled, sideways-scrolling row of ready-made backgrounds. */
@Composable
private fun PresetRow(
    title: String,
    presets: List<BackgroundPreset>,
    palette: PresetPalette,
    selected: String,
    applying: String?,
    onPick: (BackgroundPreset) -> Unit,
) {
    Text(
        title,
        style = MaterialTheme.typography.labelLarge,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.padding(start = 34.dp, bottom = 6.dp),
    )
    LazyRow(
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        contentPadding = PaddingValues(start = 34.dp, end = 4.dp),
    ) {
        items(presets.size) { i ->
            val preset = presets[i]
            PresetThumb(preset, palette, preset.id == selected, preset.id == applying) { onPick(preset) }
        }
    }
}

/**
 * One ready-made background, drawn small. The selected one rounds into a squircle, wiggles, and
 * gets a check in a cookie shape.
 */
@Composable
private fun PresetThumb(preset: BackgroundPreset, palette: PresetPalette, selected: Boolean, busy: Boolean, onClick: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    val motion = MaterialTheme.motionScheme
    val context = LocalContext.current
    val thumb by produceState<ImageBitmap?>(null, preset, if (preset.shapes) palette else null) {
        value = withContext(Dispatchers.Default) {
            runCatching { BackgroundPresets.render(context, preset, palette, 320, 220).asImageBitmap() }.getOrNull()
        }
    }
    val corner by animateDpAsState(if (selected) 30.dp else 14.dp, motion.defaultSpatialSpec(), label = "thumbCorner")
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val scale by animateFloatAsState(if (pressed) 0.9f else 1f, motion.fastSpatialSpec(), label = "thumbScale")
    val tilt = remember { Animatable(0f) }
    LaunchedEffect(selected) {
        if (selected) {
            tilt.snapTo(-6f)
            tilt.animateTo(0f, spring(dampingRatio = 0.3f, stiffness = 400f))
        }
    }
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Box(
            Modifier
                .size(width = 108.dp, height = 76.dp)
                .graphicsLayer {
                    scaleX = scale
                    scaleY = scale
                    rotationZ = tilt.value
                }
                .clip(RoundedCornerShape(corner))
                .glassBackground(colors.surfaceContainerHighest, RoundedCornerShape(corner))
                .then(if (selected) Modifier.border(3.dp, colors.primary, RoundedCornerShape(corner)) else Modifier)
                .clickable(interactionSource = interaction, indication = ripple(), onClick = onClick),
            contentAlignment = Alignment.Center,
        ) {
            thumb?.let { Image(it, contentDescription = preset.label, contentScale = ContentScale.Crop, modifier = Modifier.matchParentSize()) }
            if (busy) LoadingIndicator(Modifier.size(36.dp))
            else if (selected) {
                Box(
                    Modifier
                        .align(Alignment.TopEnd)
                        .padding(6.dp)
                        .size(24.dp)
                        .clip(MaterialShapes.Cookie4Sided.toShape())
                        .background(colors.primary),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(painterResource(R.drawable.ms_check), null, tint = colors.onPrimary, modifier = Modifier.size(16.dp))
                }
            }
        }
        Text(
            preset.label,
            style = if (selected) MaterialTheme.typography.labelMediumEmphasized else MaterialTheme.typography.labelMedium,
            color = if (selected) colors.primary else colors.onSurfaceVariant,
            modifier = Modifier.padding(top = 4.dp),
        )
    }
}

/** A live, tappable keyboard in the current theme, font, shape and height. */
@Composable
private fun KeyboardPreview(settings: KeyboardSettings) {
    val previews = remember { KeyPreviewState() }
    Surface(
        shape = RoundedCornerShape(28.dp),
        color = MaterialTheme.colorScheme.surfaceContainer,
        modifier = Modifier.fillMaxWidth().padding(bottom = 8.dp),
    ) {
        CompositionLocalProvider(
            LocalKeyPreview provides previews,
            LocalShowPressPreview provides false,
            LocalKeyScale provides settings.heightScale,
            LocalKeyboardBackdrop provides rememberKeyboardBackdrop(settings),
            LocalKeyAppearance provides KeyAppearance(
                settings.keyShape, settings.keyHints, settings.numberRow, settings.longPressMs.toLong(),
                keyGap = settings.keyGap, keyHeightFraction = settings.keyHeightFraction, symbolRow = settings.symbolRow,
            ),
        ) {
            Column {
                Text(
                    "Preview · try it",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(start = 20.dp, top = 14.dp),
                )
                KeyboardLayout(
                    enterAction = 0,
                    useLetterModel = false,
                    wordSoFar = { "" },
                    observer = null,
                    showHitboxes = settings.alwaysShowHitboxes,
                    allowEmoji = false,
                    bottomInsets = false,
                    onKey = {},
                )
            }
        }
    }
}

/** Connected button group for picking one of a few options (Expressive). */
@Composable
private fun <T> ConnectedChoice(options: List<T>, selected: T, label: (T) -> String, onSelect: (T) -> Unit) {
    Row(horizontalArrangement = Arrangement.spacedBy(ButtonGroupDefaults.ConnectedSpaceBetween)) {
        options.forEachIndexed { i, option ->
            ToggleButton(
                checked = option == selected,
                onCheckedChange = { onSelect(option) },
                modifier = Modifier.weight(1f),
                shapes = when (i) {
                    0 -> ButtonGroupDefaults.connectedLeadingButtonShapes()
                    options.lastIndex -> ButtonGroupDefaults.connectedTrailingButtonShapes()
                    else -> ButtonGroupDefaults.connectedMiddleButtonShapes()
                },
            ) { Text(label(option)) }
        }
    }
}

@Composable
private fun FontItem(settings: KeyboardSettings, onChange: ((KeyboardSettings) -> KeyboardSettings) -> Unit, position: GroupPosition) {
    var showFonts by rememberSaveable { mutableStateOf(false) }
    Group(position = position, onClick = { showFonts = true }) {
        SettingTitle(R.drawable.ms_text_fields, "Font")
        SettingSubtitle(settings.fontName ?: "System font")
    }
    if (showFonts) {
        FontSheet(
            current = settings.fontName,
            onDismiss = { showFonts = false },
            onPick = { name ->
                onChange { it.copy(fontName = name) }
                showFonts = false
            },
        )
    }
}

/** Export / import / reset of smart-touch data. */
@Composable
private fun TouchDataButtons(inline: Boolean = false) {
    val context = LocalContext.current
    var confirmReset by rememberSaveable { mutableStateOf(false) }
    val exportLauncher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        val ok = runCatching {
            context.contentResolver.openOutputStream(uri)!!.use { it.write(TouchModel.exportJson().toByteArray()) }
        }.isSuccess
        Toast.makeText(context, if (ok) "Touch data exported" else "Couldn't export", Toast.LENGTH_SHORT).show()
    }
    val importLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        val json = runCatching { context.contentResolver.openInputStream(uri)!!.bufferedReader().use { it.readText() } }.getOrNull()
        val ok = json != null && TouchModel.importJson(json)
        Toast.makeText(context, if (ok) "Touch data imported" else "That isn't a Pastaboard touch file", Toast.LENGTH_SHORT).show()
    }
    val buttons = @Composable {
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            FilledTonalButton(onClick = { exportLauncher.launch("pastaboard-touch.json") }) {
                Icon(painterResource(R.drawable.ms_upload), null, Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Text("Export")
            }
            FilledTonalButton(onClick = { importLauncher.launch(arrayOf("application/json", "text/plain", "*/*")) }) {
                Icon(painterResource(R.drawable.ms_download), null, Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Text("Import")
            }
            TextButton(onClick = { confirmReset = true }) { Text("Reset") }
        }
    }
    if (inline) buttons() else Group(position = GroupPosition.Single) { buttons() }
    if (confirmReset) {
        AlertDialog(
            onDismissRequest = { confirmReset = false },
            icon = { Icon(painterResource(R.drawable.ms_delete), null) },
            title = { Text("Reset touch data?") },
            text = { Text("Your hitboxes go back to the built-in defaults. This can't be undone.") },
            confirmButton = {
                TextButton(onClick = {
                    TouchModel.reset()
                    confirmReset = false
                }) { Text("Reset") }
            },
            dismissButton = { TextButton(onClick = { confirmReset = false }) { Text("Cancel") } },
        )
    }
}

// ---- Liquid glass --------------------------------------------------------------------------------

/** Liquid glass: on/off, where it shows, how it looks. */
@Composable
private fun LiquidGlassSettings(settings: KeyboardSettings, onChange: ((KeyboardSettings) -> KeyboardSettings) -> Unit) {
    val glass = settings.liquidGlass
    val inApp = glass && settings.glassApp
    val tunable = glass && !settings.faithfulGlass
    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        SnowToggle(GroupPosition.First, true, R.drawable.ms_auto_awesome, "Liquid glass",
            "Bars, buttons, keys and tools turn to glass that bends and blurs what's behind it. Bending needs Android 13 or newer.",
            settings.liquidGlass) { v -> onChange { it.copy(liquidGlass = v) } }
        SnowToggle(GroupPosition.Last, glass, R.drawable.ms_verified, "Faithful Liquid Glass",
            "Like Apple does it: glass only for navigation and controls, content stays solid, with Apple's look instead of the sliders below",
            settings.faithfulGlass) { v -> onChange { it.copy(faithfulGlass = v) } }

        SectionHeader("Where")
        SnowToggle(GroupPosition.First, glass, R.drawable.ms_keyboard, "Keyboard",
            "Glass keys and a glass toolbar", settings.glassKeyboard) { v -> onChange { it.copy(glassKeyboard = v) } }
        SnowToggle(GroupPosition.Middle, glass, R.drawable.ms_apps, "App",
            "Glass in the app at all. The switches below choose which parts", settings.glassApp) { v -> onChange { it.copy(glassApp = v) } }
        SnowToggle(GroupPosition.Middle, inApp, R.drawable.ms_home, "Home",
            "Glass cards over the bouncing shapes", settings.glassHome) { v -> onChange { it.copy(glassHome = v) } }
        SnowToggle(GroupPosition.Middle, inApp, R.drawable.ms_settings, "Other pages",
            "Settings, Modules, Train, More and the rest. Off, they're the usual solid Material 3, without the shapes behind",
            settings.glassPages) { v -> onChange { it.copy(glassPages = v) } }
        SnowToggle(GroupPosition.Middle, inApp && settings.glassPages, R.drawable.ms_wallpaper, "Shapes behind pages",
            "Still Material shapes behind the other pages, so the glass has something to bend",
            settings.glassShapes) { v -> onChange { it.copy(glassShapes = v) } }
        SnowToggle(GroupPosition.Middle, inApp, R.drawable.ms_more_horiz, "Tab bar",
            "A floating glass capsule. Off, it's the usual navigation bar", settings.glassTabBar) { v -> onChange { it.copy(glassTabBar = v) } }
        SnowToggle(GroupPosition.Last, inApp, R.drawable.ms_chat_bubble, "Popups",
            "Dialogs, sheets and menus as glass", settings.glassPopups) { v -> onChange { it.copy(glassPopups = v) } }

        SectionHeader("Look")
        SnowSlider(GroupPosition.First, tunable, R.drawable.ms_visibility, "Clarity", settings.glassClarity, 0f..1f,
            { when { it < 0.25f -> "Frosted"; it < 0.6f -> "Balanced"; it < 0.85f -> "Clear"; else -> "Crystal" } }) { v -> onChange { it.copy(glassClarity = v) } }
        SnowSlider(GroupPosition.Middle, tunable, R.drawable.ms_cloud, "Blur", settings.glassBlur, 0f..3f,
            { if (it < 0.05f) "None" else "${"%.1f".format(it)}×" }) { v -> onChange { it.copy(glassBlur = v) } }
        SnowSlider(GroupPosition.Middle, tunable, R.drawable.ms_brightness_auto, "Refraction", settings.glassBend, 0f..2.5f,
            { if (it < 0.05f) "Flat" else "${"%.1f".format(it)}×" }) { v -> onChange { it.copy(glassBend = v) } }
        SnowToggle(GroupPosition.Last, tunable, R.drawable.ms_palette, "Rainbow edges",
            "Colors split a little where the glass bends, like a real lens", settings.glassRainbow) { v -> onChange { it.copy(glassRainbow = v) } }
    }
}

// ---- Snow ----------------------------------------------------------------------------------------

/** Snowfall, and how it falls. Only in season. */
@Composable
private fun SnowSettings(settings: KeyboardSettings, onChange: ((KeyboardSettings) -> KeyboardSettings) -> Unit): Unit {
    val season = com.rigatoni534.pastaboard.extras.snowSeason()
    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        SectionHeader("Seasonal")
        val on = settings.snowfall && season
        Group(position = GroupPosition.First, onClick = if (season) ({ onChange { it.copy(snowfall = !it.snowfall) } }) else null) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f).alpha(if (season) 1f else 0.5f)) {
                    SettingTitle(R.drawable.ms_ac_unit, "Snowfall")
                    SettingSubtitle(
                        if (season) "Snow falls over the app. Tilt your phone and it follows; shake it to send the snow flying."
                        else "Only available from December 1 to February 1",
                    )
                }
                if (season) ExpressiveSwitch(on) { v -> onChange { it.copy(snowfall = v) } }
                else com.rigatoni534.pastaboard.ui.glass.Switch(checked = false, onCheckedChange = null, enabled = false)
            }
        }
        val enabled = season && settings.snowfall
        SnowToggle(GroupPosition.Middle, enabled, R.drawable.ms_keyboard, "Snow on the keyboard",
            "It snows on your keyboard too, and piles up under the keys", settings.snowKeyboard) { v -> onChange { it.copy(snowKeyboard = v) } }
        SnowSlider(GroupPosition.Middle, enabled, R.drawable.ms_timer, "Snowfall speed", settings.snowSpeed, 0.3f..2.5f,
            { "${"%.1f".format(it)}×" }) { v -> onChange { it.copy(snowSpeed = v) } }
        SnowSlider(GroupPosition.Last, enabled, R.drawable.ms_cloud, "Snowfall rate", settings.snowRate, 0.2f..2.3f,
            { when { it < 0.5f -> "A few flakes"; it < 0.9f -> "Light"; it < 1.3f -> "Normal"; it < 1.7f -> "Heavy"; it < com.rigatoni534.pastaboard.extras.SuperstormFrom -> "Blizzard"; else -> "Superstorm" } }) { v -> onChange { it.copy(snowRate = v) } }

        SectionHeader("Snow on the ground")
        SnowToggle(GroupPosition.First, enabled, R.drawable.ms_height, "Let it pile up",
            "Snow builds up along the bottom and slides around when you tilt. With Keep it between visits on, it never stops piling up", settings.snowPile) { v -> onChange { it.copy(snowPile = v) } }
        val piling = enabled && settings.snowPile
        SnowToggle(GroupPosition.Middle, piling, R.drawable.ms_history, "Keep it between visits",
            "The snow is still there next time. It can build up anywhere, as high as it likes, and slides wherever gravity pulls it", settings.snowKeep) { v -> onChange { it.copy(snowKeep = v) } }
        SnowToggle(GroupPosition.Middle, piling, R.drawable.ms_lock, "Snow stays put",
            "Shaking or turning the phone over won't get rid of it. It still slides around when you tilt.", settings.snowStick) { v -> onChange { it.copy(snowStick = v) } }
        val context = LocalContext.current
        Group(position = GroupPosition.Last, onClick = if (piling) ({ com.rigatoni534.pastaboard.extras.SnowBus.clearAll(context) }) else null) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f).alpha(if (piling) 1f else 0.5f)) {
                    SettingTitle(R.drawable.ms_delete, "Clear snow")
                    SettingSubtitle("Sweep away all the snow on the ground, in the app and on the keyboard")
                }
                com.rigatoni534.pastaboard.ui.glass.FilledTonalButton(onClick = { com.rigatoni534.pastaboard.extras.SnowBus.clearAll(context) }, enabled = piling) { Text("Clear") }
            }
        }
    }
}

/** A switch row that dims and locks when its parent feature is off. */
@Composable
private fun SnowToggle(
    position: GroupPosition,
    enabled: Boolean,
    icon: Int,
    title: String,
    subtitle: String,
    checked: Boolean,
    onChange: (Boolean) -> Unit,
) {
    Group(position = position, onClick = if (enabled) ({ onChange(!checked) }) else null) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f).alpha(if (enabled) 1f else 0.5f)) {
                SettingTitle(icon, title)
                SettingSubtitle(subtitle)
            }
            if (enabled) ExpressiveSwitch(checked, onChange)
            else com.rigatoni534.pastaboard.ui.glass.Switch(checked = checked, onCheckedChange = null, enabled = false)
        }
    }
}

/** A slider row that dims when its parent feature is off. */
@Composable
private fun SnowSlider(
    position: GroupPosition,
    enabled: Boolean,
    icon: Int,
    title: String,
    value: Float,
    range: ClosedFloatingPointRange<Float>,
    label: (Float) -> String,
    onChange: (Float) -> Unit,
) {
    var live by androidx.compose.runtime.remember(value) { androidx.compose.runtime.mutableFloatStateOf(value) }
    Group(position = position) {
        Column(Modifier.alpha(if (enabled) 1f else 0.5f)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.weight(1f)) { SettingTitle(icon, title) }
                Text(label(live), style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
            }
            com.rigatoni534.pastaboard.ui.glass.Slider(
                value = live,
                onValueChange = { live = it },
                onValueChangeFinished = { onChange(live) },
                valueRange = range,
                enabled = enabled,
                modifier = Modifier.padding(start = 26.dp),
            )
        }
    }
}
