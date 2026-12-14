@file:OptIn(ExperimentalMaterial3ExpressiveApi::class, ExperimentalMaterial3Api::class)

package com.rigatoni534.pastaboard.settings

import com.rigatoni534.pastaboard.ui.glass.glassBackground

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import com.rigatoni534.pastaboard.ui.glass.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialShapes
import androidx.compose.material3.MaterialTheme
import com.rigatoni534.pastaboard.ui.glass.ModalBottomSheet
import com.rigatoni534.pastaboard.ui.glass.Slider
import com.rigatoni534.pastaboard.ui.glass.Surface
import androidx.compose.material3.Text
import com.rigatoni534.pastaboard.ui.glass.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.material3.toShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.rigatoni534.pastaboard.R
import com.rigatoni534.pastaboard.ime.LocalKeyHaptics
import com.rigatoni534.pastaboard.touch.KeyOverride
import com.rigatoni534.pastaboard.touch.TouchEstimate
import com.rigatoni534.pastaboard.touch.TouchModel
import kotlin.math.roundToInt

private val FixRows = listOf("qwertyuiop", "asdfghjkl", "zxcvbnm")

/** Where each key sits on the little keyboard, in key-slot units (10 slots wide, 4 rows). */
private val FixKeys: List<Pair<String, Rect>> = buildList {
    FixRows.forEachIndexed { r, row ->
        val start = when (r) { 0 -> 0f; 1 -> 0.5f; else -> 1.5f }
        row.forEachIndexed { i, c -> add(c.toString() to Rect(start + i, r.toFloat(), start + i + 1, r + 1f)) }
    }
    add("," to Rect(1.5f, 3f, 2.5f, 4f))
    add("." to Rect(7.5f, 3f, 8.5f, 4f))
}

private fun TouchEstimate.with(o: KeyOverride): TouchEstimate {
    val s2 = o.scale * o.scale
    return TouchEstimate(mx + o.dx, my + o.dy, vx * s2, vy * s2, cxy * s2)
}

/**
 * Smart touch → Fix a key: pick the one key that's acting up and reset just its learning, lock it
 * to the default, or move and resize its touch area by hand. Nothing else on the keyboard changes.
 */
@Composable
internal fun KeyFixSheet(onDismiss: () -> Unit) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var selected by remember { mutableStateOf<String?>(null) }
    var draft by remember { mutableStateOf(KeyOverride()) }
    val haptics = LocalKeyHaptics.current
    val colors = MaterialTheme.colorScheme

    fun select(key: String) {
        selected = key
        draft = TouchModel.override(key)
    }
    fun commit(o: KeyOverride) {
        val key = selected ?: return
        draft = o
        TouchModel.setOverride(key, o)
    }

    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = sheetState) {
        Column(
            Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .navigationBarsPadding()
                .padding(bottom = 16.dp),
        ) {
            Text("Fix a key", style = MaterialTheme.typography.headlineSmallEmphasized)
            Spacer(Modifier.height(4.dp))
            Text(
                "If one key's touch area went wrong, fix just that key. Tap it below.",
                style = MaterialTheme.typography.bodyMedium,
                color = colors.onSurfaceVariant,
            )
            Spacer(Modifier.height(16.dp))
            FixKeyboard(selected, draft, onSelect = { haptics?.tap(); select(it) })
            Spacer(Modifier.height(16.dp))

            val spatial = MaterialTheme.motionScheme.defaultSpatialSpec<Float>()
            AnimatedContent(
                targetState = selected,
                transitionSpec = {
                    (scaleIn(spatial, initialScale = 0.9f) + fadeIn())
                        .togetherWith(fadeOut())
                },
                label = "fixKey",
            ) { key ->
                if (key == null) {
                    Text(
                        "Keys with a fix are highlighted. Your other keys keep everything they learned.",
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.onSurfaceVariant,
                        modifier = Modifier.padding(vertical = 8.dp),
                    )
                } else {
                    KeyFixControls(key, draft, onDraft = { draft = it }, onCommit = ::commit, onRestored = { select(key) })
                }
            }
        }
    }
}

@Composable
private fun FixKeyboard(selected: String?, draft: KeyOverride, onSelect: (String) -> Unit) {
    val colors = MaterialTheme.colorScheme
    val measurer = rememberTextMeasurer(cacheSize = 32)
    val labelStyle = MaterialTheme.typography.titleMedium.copy(color = colors.onSurface)
    val selectedStyle = labelStyle.copy(color = colors.onPrimary)
    val pulse = remember { Animatable(1f) }
    LaunchedEffect(selected) {
        if (selected != null) {
            pulse.snapTo(0.82f)
            pulse.animateTo(1f, androidx.compose.animation.core.spring(dampingRatio = 0.45f, stiffness = 500f))
        }
    }
    Surface(shape = RoundedCornerShape(24.dp), color = colors.surfaceContainerHigh) {
        Canvas(
            Modifier
                .fillMaxWidth()
                .aspectRatio(10f / 4f / 0.78f)
                .padding(8.dp)
                .pointerInput(Unit) {
                    detectTapGestures { p ->
                        val slotW = size.width / 10f
                        val slotH = size.height / 4f
                        FixKeys.minByOrNull { (_, r) ->
                            val cx = (r.center.x * slotW - p.x) / slotW
                            val cy = (r.center.y * slotH - p.y) / slotH
                            cx * cx + cy * cy
                        }?.let { (k, r) ->
                            val dx = r.center.x * slotW - p.x
                            val dy = r.center.y * slotH - p.y
                            if (dx * dx + dy * dy < (slotW * 1.2f) * (slotW * 1.2f)) onSelect(k)
                        }
                    }
                },
        ) {
            @Suppress("UNUSED_VARIABLE") val v = TouchModel.version // redraw as the model changes
            val slotW = size.width / 10f
            val slotH = size.height / 4f
            val gap = 3.dp.toPx()
            // The space bar, for orientation.
            drawRoundRect(
                colors.surfaceContainerHighest,
                topLeft = Offset(2.5f * slotW + gap, 3f * slotH + gap),
                size = Size(5f * slotW - gap * 2, slotH - gap * 2),
                cornerRadius = CornerRadius(slotH),
            )
            FixKeys.forEach { (key, r) ->
                val isSelected = key == selected
                val fixed = key in TouchModel.overriddenKeys
                val rect = Rect(r.left * slotW + gap, r.top * slotH + gap, r.right * slotW - gap, r.bottom * slotH - gap)
                val scale = if (isSelected) pulse.value else 1f
                val w = rect.width * scale
                val h = rect.height * scale
                drawRoundRect(
                    when {
                        isSelected -> colors.primary
                        fixed -> colors.tertiaryContainer
                        else -> colors.surfaceContainerHighest
                    },
                    topLeft = Offset(rect.center.x - w / 2, rect.center.y - h / 2),
                    size = Size(w, h),
                    cornerRadius = CornerRadius(if (isSelected) h / 2 else 8.dp.toPx()),
                )
                val layout = measurer.measure(key, if (isSelected) selectedStyle else labelStyle)
                drawText(
                    layout,
                    topLeft = Offset(rect.center.x - layout.size.width / 2f, rect.center.y - layout.size.height / 2f),
                )
            }
            // Touch areas on top, so you can see where each one really reaches.
            FixKeys.forEach { (key, r) ->
                val isSelected = key == selected
                val o = if (isSelected) draft else TouchModel.override(key)
                val est = (if (o.locked) TouchModel.prior(key) else TouchModel.learned(key)).with(o)
                val kw = slotW - gap * 2
                val kh = slotH - gap * 2
                val center = Offset(r.center.x * slotW + est.mx * kw, r.center.y * slotH + est.my * kh)
                val rx = est.sx * kw
                val ry = est.sy * kh
                val c = if (isSelected) colors.tertiary else colors.tertiary.copy(alpha = 0.55f)
                drawOval(c.copy(alpha = if (isSelected) 0.25f else 0.1f), Offset(center.x - rx, center.y - ry), Size(rx * 2, ry * 2))
                drawOval(c, Offset(center.x - rx, center.y - ry), Size(rx * 2, ry * 2), style = Stroke(if (isSelected) 2.dp.toPx() else 1.dp.toPx()))
            }
        }
    }
}

@Composable
private fun KeyFixControls(
    key: String,
    draft: KeyOverride,
    onDraft: (KeyOverride) -> Unit,
    onCommit: (KeyOverride) -> Unit,
    onRestored: () -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    @Suppress("UNUSED_VARIABLE") val v = TouchModel.version
    val taps = TouchModel.samplesFor(key)
    val spin by animateFloatAsState(if (draft.locked) 45f else 0f, MaterialTheme.motionScheme.defaultSpatialSpec(), label = "lockSpin")
    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Group(position = GroupPosition.First) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    Modifier
                        .size(52.dp)
                        .graphicsLayer { rotationZ = spin }
                        .clip(MaterialShapes.Cookie7Sided.toShape())
                        .glassBackground(colors.primaryContainer, MaterialShapes.Cookie7Sided.toShape()),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        key.uppercase(),
                        style = TextStyle(fontSize = 22.sp, color = colors.onPrimaryContainer),
                        modifier = Modifier.graphicsLayer { rotationZ = -spin },
                    )
                }
                Spacer(Modifier.width(16.dp))
                Column(Modifier.weight(1f)) {
                    Text("Key ${key.uppercase()}", style = MaterialTheme.typography.titleMediumEmphasized)
                    SettingSubtitle(
                        when {
                            draft.locked -> "Locked to the default touch area"
                            taps == 0 -> "Nothing learned for this key yet"
                            else -> "$taps tap${if (taps == 1) "" else "s"} learned"
                        },
                    )
                }
            }
            Spacer(Modifier.height(12.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilledTonalButton(onClick = { TouchModel.resetKey(key) }, enabled = taps > 0) {
                    Icon(painterResource(R.drawable.ms_restart_alt), null, Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Reset this key")
                }
                TextButton(
                    onClick = {
                        TouchModel.restoreKey(key)
                        onRestored()
                    },
                    enabled = taps > 0 || !draft.isDefault,
                ) { Text("Start fresh") }
            }
        }
        SwitchRow(
            GroupPosition.Middle, R.drawable.ms_lock, "Lock this key",
            "Use the default touch area and stop learning this key. Good for a key that keeps getting worse.",
            draft.locked,
        ) { onCommit(draft.copy(locked = it)) }
        Group(position = GroupPosition.Last) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    SettingTitle(R.drawable.ms_tune, "Adjust by hand")
                    SettingSubtitle("Grow, shrink or move the touch area")
                }
                TextButton(
                    enabled = draft.dx != 0f || draft.dy != 0f || draft.scale != 1f,
                    onClick = { onCommit(draft.copy(dx = 0f, dy = 0f, scale = 1f)) },
                ) { Text("Reset") }
            }
            LabeledValue("Size", "${(draft.scale * 100).roundToInt()}%")
            Slider(
                value = draft.scale,
                onValueChange = { onDraft(draft.copy(scale = it)) },
                onValueChangeFinished = { onCommit(draft) },
                valueRange = TouchModel.MinScale..TouchModel.MaxScale,
            )
            LabeledValue("Left / right", nudgeLabel(draft.dx, "left", "right"))
            Slider(
                value = draft.dx,
                onValueChange = { onDraft(draft.copy(dx = snap(it))) },
                onValueChangeFinished = { onCommit(draft) },
                valueRange = -TouchModel.MaxNudge..TouchModel.MaxNudge,
            )
            LabeledValue("Up / down", nudgeLabel(draft.dy, "up", "down"))
            Slider(
                value = draft.dy,
                onValueChange = { onDraft(draft.copy(dy = snap(it))) },
                onValueChangeFinished = { onCommit(draft) },
                valueRange = -TouchModel.MaxNudge..TouchModel.MaxNudge,
            )
        }
    }
}

/** Snaps to the middle so "no nudge" is easy to hit. */
private fun snap(v: Float) = if (kotlin.math.abs(v) < 0.03f) 0f else v

private fun nudgeLabel(v: Float, negative: String, positive: String): String = when {
    v == 0f -> "Centered"
    v < 0f -> "${(-v * 100).roundToInt()}% $negative"
    else -> "${(v * 100).roundToInt()}% $positive"
}
