@file:OptIn(ExperimentalMaterial3ExpressiveApi::class, ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)

package com.rigatoni534.pastaboard.settings

import android.os.Build
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.annotation.DrawableRes
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ButtonGroupDefaults
import androidx.compose.material3.TextButton
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.LargeFlexibleTopAppBar
import androidx.compose.material3.MaterialShapes
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.rememberSliderState
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.ToggleButton
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp
import androidx.graphics.shapes.Morph
import com.rigatoni534.pastaboard.R
import com.rigatoni534.pastaboard.extras.TranslationExtra
import com.rigatoni534.pastaboard.ime.KeyHaptics
import com.rigatoni534.pastaboard.touch.TouchModel
import com.rigatoni534.pastaboard.ui.MorphShape
import com.rigatoni534.pastaboard.ui.ThemePresetRow
import com.rigatoni534.pastaboard.ui.theme.googleFontFamily
import kotlin.math.roundToInt

@Composable
fun SettingsScreen(
    settings: KeyboardSettings,
    onChange: ((KeyboardSettings) -> KeyboardSettings) -> Unit,
    onOpenTrainer: () -> Unit,
) {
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
    val scrollBehavior = TopAppBarDefaults.exitUntilCollapsedScrollBehavior()
    var showFonts by rememberSaveable { mutableStateOf(false) }

    Scaffold(
        modifier = Modifier.nestedScroll(scrollBehavior.nestedScrollConnection),
        contentWindowInsets = WindowInsets.safeDrawing.only(WindowInsetsSides.Top + WindowInsetsSides.Horizontal),
        topBar = {
            LargeFlexibleTopAppBar(
                title = { Text("Settings") },
                scrollBehavior = scrollBehavior,
            )
        },
    ) { padding ->
        LazyColumn(
            contentPadding = PaddingValues(
                start = 16.dp,
                end = 16.dp,
                top = padding.calculateTopPadding() + 8.dp,
                bottom = padding.calculateBottomPadding() + 32.dp,
            ),
            verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            item {
                var text by rememberSaveable { mutableStateOf("") }
                OutlinedTextField(
                    value = text,
                    onValueChange = { text = it },
                    label = { Text("Try your keyboard") },
                    shape = MaterialTheme.shapes.large,
                    modifier = Modifier.fillMaxWidth().padding(bottom = 12.dp),
                )
            }

            item { SectionHeader("Look") }
            item {
                Group(position = GroupPosition.First) {
                    SettingTitle(R.drawable.ms_dark_mode, "Theme")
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
                    Group(
                        position = GroupPosition.Middle,
                        onClick = { onChange { it.copy(dynamicColor = !it.dynamicColor) } },
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Column(Modifier.weight(1f)) {
                                SettingTitle(R.drawable.ms_palette, "Wallpaper colors")
                                SettingSubtitle("Match your wallpaper with Material You")
                            }
                            Switch(
                                checked = settings.dynamicColor,
                                onCheckedChange = { checked -> onChange { it.copy(dynamicColor = checked) } },
                            )
                        }
                    }
                }
            }
            item {
                val custom = !settings.dynamicColor || Build.VERSION.SDK_INT < Build.VERSION_CODES.S
                AnimatedVisibility(
                    visible = custom,
                    enter = expandVertically(MaterialTheme.motionScheme.defaultSpatialSpec()) + fadeIn(),
                    exit = shrinkVertically(MaterialTheme.motionScheme.fastSpatialSpec()) + fadeOut(),
                ) {
                    Group(position = GroupPosition.Middle) {
                        SettingTitle(R.drawable.ms_palette, "Color")
                        Spacer(Modifier.height(12.dp))
                        ColorSwatches(settings.seedColor) { c -> onChange { it.copy(seedColor = c) } }
                        Spacer(Modifier.height(16.dp))
                        SettingSubtitle("Style")
                        Spacer(Modifier.height(4.dp))
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            ColorStyle.entries.forEach { style ->
                                FilterChip(
                                    selected = settings.colorStyle == style,
                                    onClick = { onChange { it.copy(colorStyle = style) } },
                                    label = { Text(style.label) },
                                )
                            }
                        }
                        Spacer(Modifier.height(12.dp))
                        SettingSubtitle("Contrast")
                        Spacer(Modifier.height(4.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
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
                Group(position = GroupPosition.Middle, onClick = { onChange { it.copy(amoled = !it.amoled) } }) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            SettingTitle(R.drawable.ms_dark_mode, "Pure black")
                            SettingSubtitle("Black background in dark mode, easier on OLED batteries")
                        }
                        Switch(checked = settings.amoled, onCheckedChange = { v -> onChange { it.copy(amoled = v) } })
                    }
                }
            }
            item {
                Group(position = GroupPosition.Last, onClick = { showFonts = true }) {
                    SettingTitle(R.drawable.ms_text_fields, "Font")
                    SettingSubtitle(settings.fontName ?: "System font")
                }
            }

            item { SectionHeader("Typing") }
            item {
                val context = LocalContext.current
                val haptics = remember { KeyHaptics(context) }
                // Each step plays a sample with the current strength and length.
                val strength = rememberSliderState(value = settings.vibration, steps = 19)
                val length = rememberSliderState(value = settings.vibrationMs.toFloat(), steps = 8, trackRange = 5f..50f)
                Group(position = GroupPosition.First) {
                    SettingTitle(R.drawable.ms_vibration, "Vibration")
                    Spacer(Modifier.height(8.dp))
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
                Group(
                    position = GroupPosition.Middle,
                    onClick = { onChange { it.copy(keyPopup = !it.keyPopup) } },
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            SettingTitle(R.drawable.ms_chat_bubble, "Popup on key press")
                            SettingSubtitle("Show a bubble above each key you tap")
                        }
                        Switch(
                            checked = settings.keyPopup,
                            onCheckedChange = { checked -> onChange { it.copy(keyPopup = checked) } },
                        )
                    }
                }
            }

            item {
                Group(
                    position = GroupPosition.Last,
                    onClick = { onChange { it.copy(statsEnabled = !it.statsEnabled) } },
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            SettingTitle(R.drawable.ms_bar_chart, "Typing stats")
                            SettingSubtitle("Count words, letters and typing time on the Home tab. Numbers only, never text.")
                        }
                        Switch(
                            checked = settings.statsEnabled,
                            onCheckedChange = { checked -> onChange { it.copy(statsEnabled = checked) } },
                        )
                    }
                }
            }

            item { SectionHeader("Extras") }
            item {
                Group(position = GroupPosition.Single) { TranslationExtra(settings, onChange) }
            }

            item { SectionHeader("Smart touch") }
            item {
                Group(
                    position = GroupPosition.First,
                    onClick = { onChange { it.copy(learnFromTyping = !it.learnFromTyping) } },
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            SettingTitle(R.drawable.ms_touch_app, "Learn from my typing")
                            SettingSubtitle(
                                "Hitboxes adapt to where you actually tap. Only tap positions are saved, " +
                                    "never what you type. Always off in password fields.",
                            )
                        }
                        Switch(
                            checked = settings.learnFromTyping,
                            onCheckedChange = { checked -> onChange { it.copy(learnFromTyping = checked) } },
                        )
                    }
                }
            }
            item {
                val taps = TouchModel.version.let { TouchModel.sampleCount }
                Group(position = GroupPosition.Middle, onClick = onOpenTrainer) {
                    SettingTitle(R.drawable.ms_model_training, "Touch trainer")
                    SettingSubtitle(
                        if (taps == 0) "Type a few phrases to tune your hitboxes"
                        else "$taps taps learned · keep training to improve",
                    )
                }
            }
            item {
                Group(position = GroupPosition.Last) {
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
            }
        }
    }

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

/** Android 16-style grouped list: big outer corners, small inner corners. */
internal enum class GroupPosition { First, Middle, Last, Single }

@Composable
internal fun Group(
    position: GroupPosition,
    onClick: (() -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit,
) {
    val big = 24.dp
    val small = 6.dp
    val shape = when (position) {
        GroupPosition.First -> RoundedCornerShape(big, big, small, small)
        GroupPosition.Middle -> RoundedCornerShape(small)
        GroupPosition.Last -> RoundedCornerShape(small, small, big, big)
        GroupPosition.Single -> RoundedCornerShape(big)
    }
    Surface(
        shape = shape,
        color = MaterialTheme.colorScheme.surfaceContainer,
        modifier = Modifier
            .fillMaxWidth()
            .clip(shape)
            .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier),
    ) {
        Column(Modifier.padding(horizontal = 20.dp, vertical = 16.dp), content = content)
    }
}

@Composable
internal fun SectionHeader(text: String) {
    Text(
        text,
        style = MaterialTheme.typography.titleSmallEmphasized,
        color = MaterialTheme.colorScheme.primary,
        modifier = Modifier.padding(start = 8.dp, top = 20.dp, bottom = 8.dp),
    )
}

@Composable
internal fun SettingTitle(@DrawableRes icon: Int, title: String, modifier: Modifier = Modifier) {
    Row(modifier, verticalAlignment = Alignment.CenterVertically) {
        Icon(painterResource(icon), null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(22.dp))
        Spacer(Modifier.width(12.dp))
        Text(title, style = MaterialTheme.typography.titleMedium)
    }
}

@Composable
internal fun SettingSubtitle(text: String) {
    Text(
        text,
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.padding(start = 34.dp, top = 2.dp),
    )
}

/** Expressive connected button group for System / Light / Dark. */
@Composable
internal fun ThemeModeButtons(selected: ThemeMode, onSelect: (ThemeMode) -> Unit) {
    val options = listOf(
        Triple(ThemeMode.System, "System", R.drawable.ms_brightness_auto),
        Triple(ThemeMode.Light, "Light", R.drawable.ms_light_mode),
        Triple(ThemeMode.Dark, "Dark", R.drawable.ms_dark_mode),
    )
    Row(horizontalArrangement = Arrangement.spacedBy(ButtonGroupDefaults.ConnectedSpaceBetween)) {
        options.forEachIndexed { i, (mode, label, icon) ->
            val checked = mode == selected
            ToggleButton(
                checked = checked,
                onCheckedChange = { onSelect(mode) },
                modifier = Modifier.weight(1f),
                shapes = when (i) {
                    0 -> ButtonGroupDefaults.connectedLeadingButtonShapes()
                    options.lastIndex -> ButtonGroupDefaults.connectedTrailingButtonShapes()
                    else -> ButtonGroupDefaults.connectedMiddleButtonShapes()
                },
            ) {
                Icon(
                    painterResource(if (checked) iconFilled(icon) else icon),
                    contentDescription = null,
                    modifier = Modifier.size(18.dp),
                )
                Spacer(Modifier.width(6.dp))
                Text(label)
            }
        }
    }
}

private fun iconFilled(@DrawableRes icon: Int): Int = when (icon) {
    R.drawable.ms_brightness_auto -> R.drawable.ms_brightness_auto_fill
    R.drawable.ms_light_mode -> R.drawable.ms_light_mode_fill
    R.drawable.ms_dark_mode -> R.drawable.ms_dark_mode_fill
    else -> icon
}

/** Seed color swatches; the selected one springs from a circle into a cookie shape. */
@Composable
private fun ColorSwatches(selected: Int, onSelect: (Int) -> Unit) {
    val morph = remember { Morph(MaterialShapes.Circle, MaterialShapes.Cookie9Sided) }
    val motion = MaterialTheme.motionScheme
    FlowRow(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        SeedColors.forEach { color ->
            val isSelected = color == selected
            val progress = remember { Animatable(if (isSelected) 1f else 0f) }
            LaunchedEffect(isSelected) { progress.animateTo(if (isSelected) 1f else 0f, motion.defaultSpatialSpec()) }
            Box(
                Modifier
                    .size(44.dp)
                    .clip(MorphShape(morph, progress.value, rotation = progress.value * 40f))
                    .background(Color(color))
                    .clickable(role = Role.RadioButton) { onSelect(color) },
                contentAlignment = Alignment.Center,
            ) {
                if (isSelected) {
                    Icon(
                        painterResource(R.drawable.ms_check),
                        contentDescription = "Selected",
                        tint = Color.White,
                        modifier = Modifier.size(22.dp),
                    )
                }
            }
        }
    }
}

@Composable
private fun FontSheet(current: String?, onDismiss: () -> Unit, onPick: (String?) -> Unit) {
    ModalBottomSheet(onDismissRequest = onDismiss) {
        LazyColumn(Modifier.fillMaxWidth().navigationBarsPadding()) {
            item {
                Text(
                    "Font",
                    style = MaterialTheme.typography.headlineSmallEmphasized,
                    modifier = Modifier.padding(start = 24.dp, bottom = 8.dp),
                )
            }
            item { FontRow("System font", FontFamily.Default, current == null) { onPick(null) } }
            items(SuggestedFonts) { name ->
                val family = remember(name) { googleFontFamily(name) }
                FontRow(name, family, current == name) { onPick(name) }
            }
            item {
                var custom by rememberSaveable { mutableStateOf("") }
                Column(Modifier.padding(horizontal = 24.dp, vertical = 16.dp)) {
                    Text(
                        "Any other Google Font",
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Spacer(Modifier.height(8.dp))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        OutlinedTextField(
                            value = custom,
                            onValueChange = { custom = it },
                            placeholder = { Text("e.g. Playfair Display") },
                            singleLine = true,
                            shape = MaterialTheme.shapes.large,
                            modifier = Modifier.weight(1f),
                        )
                        Spacer(Modifier.width(8.dp))
                        FilledTonalButton(
                            onClick = { onPick(custom.trim()) },
                            enabled = custom.isNotBlank(),
                        ) { Text("Use") }
                    }
                }
            }
        }
    }
}

@Composable
private fun FontRow(name: String, family: FontFamily, selected: Boolean, onClick: () -> Unit) {
    Row(
        Modifier
            .fillMaxWidth()
            .clickable(role = Role.RadioButton, onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        RadioButton(selected = selected, onClick = null)
        Spacer(Modifier.width(12.dp))
        Column {
            Text(name, style = MaterialTheme.typography.titleMedium.copy(fontFamily = family))
            Text(
                "The quick brown fox jumps over the lazy dog",
                style = MaterialTheme.typography.bodyMedium.copy(fontFamily = family),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun LabeledValue(label: String, value: String) {
    Row(Modifier.fillMaxWidth().padding(start = 34.dp, top = 4.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(label, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
        Text(value, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
    }
}
