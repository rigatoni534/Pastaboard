@file:OptIn(ExperimentalFoundationApi::class, ExperimentalLayoutApi::class, ExperimentalMaterial3ExpressiveApi::class)

package com.rigatoni534.pastaboard.ime.tools

import com.rigatoni534.pastaboard.ime.frosted
import com.rigatoni534.pastaboard.ime.frostedBehind
import com.rigatoni534.pastaboard.ime.frostedColor
import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.staggeredgrid.LazyVerticalStaggeredGrid
import androidx.compose.foundation.lazy.staggeredgrid.StaggeredGridCells
import androidx.compose.foundation.lazy.staggeredgrid.StaggeredGridItemSpan
import androidx.compose.foundation.lazy.staggeredgrid.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialShapes
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.toShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.graphics.shapes.Morph
import com.rigatoni534.pastaboard.R
import com.rigatoni534.pastaboard.ime.LocalKeyHaptics
import com.rigatoni534.pastaboard.settings.KeyboardSettings
import com.rigatoni534.pastaboard.settings.ThemeMode
import com.rigatoni534.pastaboard.ui.MorphShape
import com.rigatoni534.pastaboard.ui.ThemePresetRow
import java.util.Locale

// ---- Clipboard ---------------------------------------------------------------------------------

/** How clipboard items react to taps and swipes (Settings → Clipboard). */
data class QuickPasteOptions(
    /** Swipe right to paste and send. */
    val swipe: Boolean = false,
    /** Taps paste and send too. */
    val onTap: Boolean = false,
    /** The text field has a Send button. */
    val canSend: Boolean = false,
)

/** Recent copies and pinned items. Tap to paste; long-press for pin / delete; swipe to quick paste. */
@Composable
fun ClipboardPanel(
    store: ClipboardStore,
    quick: QuickPasteOptions,
    onPaste: (String) -> Unit,
    onQuickPaste: (String) -> Unit,
    onOpenSettings: () -> Unit,
) {
    var actionsFor by remember { mutableStateOf<ClipItem?>(null) }
    val colors = MaterialTheme.colorScheme
    // Forget copies that got too old while the panel was closed.
    LaunchedEffect(Unit) { store.prune() }

    Column(Modifier.fillMaxSize()) {
        Row(Modifier.fillMaxWidth().padding(start = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text("Clipboard", style = MaterialTheme.typography.titleMedium)
                if (quick.swipe && (store.recent.isNotEmpty() || store.pinned.isNotEmpty())) {
                    Text(
                        if (quick.canSend) "Swipe right to paste and send" else "Swipe right to paste",
                        style = MaterialTheme.typography.labelSmall,
                        color = colors.onSurfaceVariant,
                    )
                }
            }
            if (store.recent.isNotEmpty()) TextButton(onClick = store::clearRecent) { Text("Clear recent") }
        }
        if (!store.enabled && store.pinned.isEmpty()) {
            CenteredMessage(
                title = "Clipboard history is off",
                body = "Turn it on in Settings → Clipboard to keep things you copy.",
                action = "Open settings",
                onAction = onOpenSettings,
            )
            return@Column
        }
        if (store.recent.isEmpty() && store.pinned.isEmpty()) {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Text(
                    "Copy something and it'll show up here.\nLong-press an item to pin it.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = colors.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                )
            }
            return@Column
        }
        val tap: (String) -> Unit = if (quick.onTap) onQuickPaste else onPaste
        LazyVerticalStaggeredGrid(
            columns = StaggeredGridCells.Fixed(2),
            verticalItemSpacing = 6.dp,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            modifier = Modifier.fillMaxSize(),
        ) {
            if (store.pinned.isNotEmpty()) {
                item(span = StaggeredGridItemSpan.FullLine) { SectionLabel("Pinned") }
                items(store.pinned, key = { "p" + it.time + it.text.hashCode() }) { item ->
                    QuickPasteSwipe(quick.swipe, quick.canSend, RoundedCornerShape(16.dp), onQuickPaste = { onQuickPaste(item.text) }) {
                        ClipCard(item, pinned = true, showActions = actionsFor == item, store, tap) { actionsFor = it }
                    }
                }
            }
            if (store.recent.isNotEmpty()) {
                item(span = StaggeredGridItemSpan.FullLine) { SectionLabel("Recent") }
                items(store.recent, key = { "r" + it.time + it.text.hashCode() }) { item ->
                    QuickPasteSwipe(quick.swipe, quick.canSend, RoundedCornerShape(16.dp), onQuickPaste = { onQuickPaste(item.text) }) {
                        ClipCard(item, pinned = false, showActions = actionsFor == item, store, tap) { actionsFor = it }
                    }
                }
            }
        }
    }
}

@Composable
private fun SectionLabel(text: String) {
    Text(
        text,
        style = MaterialTheme.typography.labelLarge,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.padding(start = 6.dp, top = 4.dp),
    )
}

@Composable
private fun ClipCard(
    item: ClipItem,
    pinned: Boolean,
    showActions: Boolean,
    store: ClipboardStore,
    onPaste: (String) -> Unit,
    onShowActions: (ClipItem?) -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    val haptics = LocalKeyHaptics.current
    val cardColor = if (pinned) colors.secondaryContainer else colors.surfaceContainerHighest
    val glass = com.rigatoni534.pastaboard.ui.liquidGlassOn
    Surface(
        shape = RoundedCornerShape(16.dp),
        // Liquid glass: each clip is a pane of glass, pinned ones tinted.
        color = if (glass) androidx.compose.ui.graphics.Color.Transparent else frostedColor(cardColor),
        modifier = Modifier
            .then(
                if (glass) Modifier.then(with(com.rigatoni534.pastaboard.ui.LiquidGlassShapes) { Modifier.clipGlass(RoundedCornerShape(16.dp), cardColor) })
                else Modifier,
            )
            .clip(RoundedCornerShape(16.dp))
            .then(if (glass) Modifier else Modifier.frostedBehind(RoundedCornerShape(16.dp)))
            .combinedClickable(
                onClick = {
                    if (showActions) onShowActions(null) else {
                        haptics?.tap()
                        onPaste(item.text)
                    }
                },
                onLongClick = {
                    haptics?.longPress()
                    onShowActions(if (showActions) null else item)
                },
            ),
    ) {
        Column(Modifier.padding(12.dp)) {
            Row(verticalAlignment = Alignment.Top) {
                Text(
                    item.text,
                    style = MaterialTheme.typography.bodyMedium,
                    maxLines = 4,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
                if (pinned) {
                    Icon(painterResource(R.drawable.ms_push_pin_fill), "Pinned", Modifier.padding(start = 4.dp).size(16.dp))
                }
            }
            if (showActions) {
                Row(Modifier.padding(top = 8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilledTonalIconButton(onClick = {
                        if (pinned) store.unpin(item) else store.pin(item)
                        onShowActions(null)
                    }) {
                        Icon(painterResource(if (pinned) R.drawable.ms_push_pin_fill else R.drawable.ms_push_pin), if (pinned) "Unpin" else "Pin")
                    }
                    FilledTonalIconButton(onClick = {
                        store.delete(item)
                        onShowActions(null)
                    }) {
                        Icon(painterResource(R.drawable.ms_delete), "Delete")
                    }
                }
            }
        }
    }
}

@Composable
private fun CenteredMessage(title: String, body: String, action: String, onAction: () -> Unit) {
    Column(
        Modifier.fillMaxSize().padding(16.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Text(title, style = MaterialTheme.typography.titleMedium, textAlign = TextAlign.Center)
        Spacer(Modifier.height(6.dp))
        Text(body, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = TextAlign.Center)
        Spacer(Modifier.height(16.dp))
        Button(onClick = onAction) { Text(action) }
    }
}

// ---- Quick themes ------------------------------------------------------------------------------

/** Quick theme switcher: light / dark / system plus wallpaper colors or a seed color. */
@Composable
fun ThemePanel(settings: KeyboardSettings, onChange: ((KeyboardSettings) -> KeyboardSettings) -> Unit) {
    val colors = MaterialTheme.colorScheme
    Column(Modifier.fillMaxSize().padding(horizontal = 8.dp)) {
        Text("Themes", style = MaterialTheme.typography.titleMedium, modifier = Modifier.padding(vertical = 8.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf(
                Triple(ThemeMode.System, "Auto", R.drawable.ms_brightness_auto),
                Triple(ThemeMode.Light, "Light", R.drawable.ms_light_mode),
                Triple(ThemeMode.Dark, "Dark", R.drawable.ms_dark_mode),
            ).forEach { (mode, label, icon) ->
                val selected = settings.themeMode == mode
                Row(
                    Modifier
                        .clip(CircleShape)
                        .frosted(if (selected) colors.secondaryContainer else colors.surfaceContainerHighest, CircleShape)
                        .clickable { onChange { it.copy(themeMode = mode) } }
                        .padding(horizontal = 14.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(painterResource(icon), null, Modifier.size(18.dp))
                    Spacer(Modifier.size(6.dp))
                    Text(label, style = MaterialTheme.typography.labelLarge)
                }
            }
        }
        Spacer(Modifier.height(10.dp))
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            val selected = settings.dynamicColor
            Row(
                Modifier
                    .clip(CircleShape)
                    .frosted(if (selected) colors.secondaryContainer else colors.surfaceContainerHighest, CircleShape)
                    .clickable { onChange { it.copy(dynamicColor = true, amoled = false) } }
                    .padding(horizontal = 14.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(painterResource(if (selected) R.drawable.ms_palette_fill else R.drawable.ms_palette), null, Modifier.size(18.dp))
                Spacer(Modifier.size(6.dp))
                Text("Wallpaper colors", style = MaterialTheme.typography.labelLarge)
            }
            Spacer(Modifier.height(6.dp))
        }
        ThemePresetRow(settings, onChange)
    }
}
