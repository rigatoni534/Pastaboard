@file:OptIn(ExperimentalMaterial3ExpressiveApi::class)

package com.rigatoni534.pastaboard.setup

import androidx.annotation.DrawableRes
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialShapes
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.graphics.shapes.Morph
import androidx.graphics.shapes.RoundedPolygon
import com.rigatoni534.pastaboard.R
import com.rigatoni534.pastaboard.extras.TranslationExtra
import com.rigatoni534.pastaboard.settings.ExpressiveSwitch
import androidx.compose.foundation.layout.width
import com.rigatoni534.pastaboard.settings.KeyboardSettings
import com.rigatoni534.pastaboard.ui.MorphShape

private data class Step(
    val title: String,
    val body: String,
    @param:DrawableRes val icon: Int,
    val shape: RoundedPolygon,
)

private val steps = listOf(
    Step(
        "Welcome to Pastaboard",
        "A Material 3 Expressive keyboard you can make completely your own. A few quick steps and you're typing.",
        R.drawable.ms_keyboard_fill,
        MaterialShapes.Cookie9Sided,
    ),
    Step(
        "Turn on Pastaboard",
        "Switch Pastaboard on in your keyboard list. Android warns that any keyboard could collect " +
            "what you type. Pastaboard never sends your typing anywhere; it only goes online to download " +
            "extras you choose.",
        R.drawable.ms_toggle_on_fill,
        MaterialShapes.Clover4Leaf,
    ),
    Step(
        "Make it your keyboard",
        "Pick Pastaboard from the keyboard chooser.",
        R.drawable.ms_swap_horiz,
        MaterialShapes.SoftBurst,
    ),
    Step(
        "Pick your extras",
        "All optional, and you can change them any time in Settings.",
        R.drawable.ms_download,
        MaterialShapes.Flower,
    ),
    Step(
        "You're all set",
        "Give it a try below, then make it yours with colors, fonts and vibration.",
        R.drawable.ms_celebration_fill,
        MaterialShapes.Sunny,
    ),
)

@Composable
fun SetupScreen(
    status: ImeStatus,
    settings: KeyboardSettings,
    onChange: ((KeyboardSettings) -> KeyboardSettings) -> Unit,
    onOpenKeyboardSettings: () -> Unit,
    onShowPicker: () -> Unit,
    onFinish: () -> Unit,
) {
    var step by rememberSaveable { mutableStateOf(0) }

    // Advance automatically once the system reports the step is done.
    LaunchedEffect(status, step) {
        if (step == 1 && status.enabled) step = if (status.selected) 3 else 2
        if (step == 2 && status.selected) step = 3
    }

    Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.surface) {
        Column(
            Modifier.fillMaxSize().safeDrawingPadding().imePadding().padding(horizontal = 24.dp, vertical = 16.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                StepDots(step, steps.size)
                Spacer(Modifier.weight(1f))
                if (step < 4) TextButton(onClick = onFinish) { Text("Skip") }
            }

            Spacer(Modifier.weight(0.6f))
            MorphingHero(steps[step].shape, steps[step].icon)
            Spacer(Modifier.height(32.dp))

            val motion = MaterialTheme.motionScheme
            AnimatedContent(
                targetState = step,
                transitionSpec = {
                    val dir = if (targetState > initialState) 1 else -1
                    (slideInHorizontally(motion.defaultSpatialSpec()) { it / 3 * dir } + fadeIn(motion.defaultEffectsSpec()))
                        .togetherWith(slideOutHorizontally(motion.fastSpatialSpec()) { -it / 3 * dir } + fadeOut(motion.fastEffectsSpec()))
                },
                label = "stepText",
            ) { s ->
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(
                        steps[s].title,
                        style = MaterialTheme.typography.displaySmallEmphasized,
                        textAlign = TextAlign.Center,
                    )
                    Spacer(Modifier.height(12.dp))
                    Text(
                        steps[s].body,
                        style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center,
                    )
                    if (s == 3) {
                        Spacer(Modifier.height(20.dp))
                        Surface(shape = MaterialTheme.shapes.extraLarge, color = MaterialTheme.colorScheme.surfaceContainer) {
                            Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
                                TranslationExtra(settings, onChange)
                                ExtraSwitch(
                                    R.drawable.ms_bar_chart, "Typing stats",
                                    "See how much you type each day. Only counts, kept on this phone.",
                                    settings.statsEnabled,
                                ) { v -> onChange { it.copy(statsEnabled = v) } }
                                ExtraSwitch(
                                    R.drawable.ms_touch_app, "Learn from my typing",
                                    "Hitboxes adapt to where you tap. Only tap positions are saved, never text.",
                                    settings.learnFromTyping,
                                ) { v -> onChange { it.copy(learnFromTyping = v) } }
                            }
                        }
                    }
                    if (s == 4) {
                        var text by rememberSaveable { mutableStateOf("") }
                        Spacer(Modifier.height(20.dp))
                        OutlinedTextField(
                            value = text,
                            onValueChange = { text = it },
                            label = { Text("Try it here") },
                            shape = MaterialTheme.shapes.large,
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                }
            }

            Spacer(Modifier.weight(1f))

            val (label, action) = when (step) {
                0 -> "Get started" to { step = if (status.enabled) (if (status.selected) 3 else 2) else 1 }
                1 -> "Open keyboard list" to onOpenKeyboardSettings
                2 -> "Choose Pastaboard" to onShowPicker
                3 -> "Continue" to { step = 4 }
                else -> "Customize" to onFinish
            }
            Button(
                onClick = action,
                shapes = ButtonDefaults.shapes(),
                contentPadding = ButtonDefaults.contentPaddingFor(ButtonDefaults.LargeContainerHeight),
                modifier = Modifier.fillMaxWidth().height(ButtonDefaults.LargeContainerHeight),
            ) {
                Text(label, style = ButtonDefaults.textStyleFor(ButtonDefaults.LargeContainerHeight))
            }
        }
    }
}

/** Step indicator: the current step is a stretched pill, the others are dots. */
@Composable
private fun StepDots(current: Int, count: Int) {
    val motion = MaterialTheme.motionScheme
    Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
        repeat(count) { i ->
            val width by animateDpAsState(if (i == current) 28.dp else 8.dp, motion.defaultSpatialSpec(), label = "dot")
            Box(
                Modifier
                    .width(width.coerceAtLeast(0.dp))
                    .height(8.dp)
                    .clip(CircleShape)
                    .background(
                        if (i <= current) MaterialTheme.colorScheme.primary
                        else MaterialTheme.colorScheme.outlineVariant,
                    ),
            )
        }
    }
}

/** A big Material shape that slowly spins and springs into the next step's shape. */
@Composable
private fun MorphingHero(shape: RoundedPolygon, @DrawableRes icon: Int) {
    val motion = MaterialTheme.motionScheme
    var from by remember { mutableStateOf(shape) }
    var to by remember { mutableStateOf(shape) }
    val progress = remember { Animatable(1f) }
    LaunchedEffect(shape) {
        if (shape != to) {
            from = to
            to = shape
            progress.snapTo(0f)
            progress.animateTo(1f, motion.slowSpatialSpec())
        }
    }
    val morph = remember(from, to) { Morph(from, to) }
    val spin by rememberInfiniteTransition(label = "spin").animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(tween(24_000, easing = LinearEasing), RepeatMode.Restart),
        label = "spinAngle",
    )

    Box(contentAlignment = Alignment.Center) {
        Box(
            Modifier
                .size(220.dp)
                .clip(MorphShape(morph, progress.value, spin))
                .background(MaterialTheme.colorScheme.primaryContainer),
        )
        AnimatedContent(
            targetState = icon,
            transitionSpec = {
                (scaleIn(motion.defaultSpatialSpec(), initialScale = 0.4f) + fadeIn(motion.defaultEffectsSpec()))
                    .togetherWith(fadeOut(motion.fastEffectsSpec()))
            },
            label = "heroIcon",
        ) { res ->
            Icon(
                painterResource(res),
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onPrimaryContainer,
                modifier = Modifier.size(88.dp),
            )
        }
    }
}

@Composable
private fun ExtraSwitch(icon: Int, title: String, body: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Icon(painterResource(icon), null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(22.dp))
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.titleMedium)
            Text(body, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        ExpressiveSwitch(checked, onChange)
    }
}
