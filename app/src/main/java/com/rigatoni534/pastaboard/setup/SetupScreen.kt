@file:OptIn(ExperimentalMaterial3ExpressiveApi::class)

package com.rigatoni534.pastaboard.setup

import androidx.annotation.DrawableRes
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.exponentialDecay
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import com.rigatoni534.pastaboard.ui.glass.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearWavyProgressIndicator
import androidx.compose.material3.MaterialShapes
import androidx.compose.material3.MaterialTheme
import com.rigatoni534.pastaboard.ui.glass.OutlinedTextField
import com.rigatoni534.pastaboard.ui.glass.Surface
import androidx.compose.material3.Text
import com.rigatoni534.pastaboard.ui.glass.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Matrix
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.asComposePath
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.util.VelocityTracker
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.graphics.shapes.Morph
import androidx.graphics.shapes.RoundedPolygon
import androidx.graphics.shapes.toPath
import com.rigatoni534.pastaboard.R
import com.rigatoni534.pastaboard.extras.TranslationExtra
import com.rigatoni534.pastaboard.home.BouncingShapes
import com.rigatoni534.pastaboard.settings.ExpressiveSwitch
import com.rigatoni534.pastaboard.settings.KeyboardSettings
import com.rigatoni534.pastaboard.ui.MorphShape
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.sin
import kotlin.random.Random

private data class Step(
    val title: String,
    val body: String,
    @param:DrawableRes val icon: Int,
    val shape: RoundedPolygon,
)

private val steps = listOf(
    Step(
        "Hi there",
        "Welcome to Pastaboard, a Material 3 Expressive keyboard you can make completely your own.",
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
        R.drawable.ms_swap_horiz_fill,
        MaterialShapes.SoftBurst,
    ),
    Step(
        "Pick your extras",
        "All optional, and you can change them any time in Settings.",
        R.drawable.ms_download_fill,
        MaterialShapes.Flower,
    ),
    Step(
        "You're all set",
        "Give it a try below, then make it yours with colors, backgrounds, fonts and vibration.",
        R.drawable.ms_celebration_fill,
        MaterialShapes.Sunny,
    ),
)

/** Developer options' "Redo setup flow (Larp)": setup shown over the app, changing nothing. */
object SetupLarp {
    var active by mutableStateOf(false)
}

/** "Hi there" in a few languages, cycling like a Pixel's first screen. */
private val Greetings = listOf(
    "Hi there", "Hola", "Bonjour", "Hallo", "Ciao", "Olá", "Hej", "Merhaba", "Namaste", "Konnichiwa", "Annyeong", "Salam",
)

/**
 * First-run setup, in the style of a Pixel's setup: a greeting that cycles through languages over
 * shapes you can poke, then one step per screen with a playful shape up top, the words on the
 * left, and Back / Next along the bottom. Steps move on by themselves once Android says they're done.
 */
@Composable
fun SetupScreen(
    status: ImeStatus,
    settings: KeyboardSettings,
    onChange: ((KeyboardSettings) -> KeyboardSettings) -> Unit,
    onOpenKeyboardSettings: () -> Unit,
    onShowPicker: () -> Unit,
    onFinish: () -> Unit,
    /** Just for show: every screen, nothing opened, nothing changed. */
    larp: Boolean = false,
) {
    var step by rememberSaveable { mutableIntStateOf(0) }

    // Advance automatically once the system reports the step is done.
    LaunchedEffect(status, step) {
        if (larp) return@LaunchedEffect
        if (step == 1 && status.enabled) step = if (status.selected) 3 else 2
        if (step == 2 && status.selected) step = 3
    }
    val start = { step = if (larp) 1 else if (status.enabled) (if (status.selected) 3 else 2) else 1 }
    if (larp) androidx.activity.compose.BackHandler(onBack = onFinish)
    val motion = MaterialTheme.motionScheme

    Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.surface) {
        AnimatedContent(
            targetState = step == 0,
            transitionSpec = {
                (fadeIn(motion.defaultEffectsSpec()) + scaleIn(motion.defaultSpatialSpec(), initialScale = 0.96f))
                    .togetherWith(fadeOut(motion.fastEffectsSpec()))
            },
            label = "setupWelcome",
        ) { welcome ->
            if (welcome) WelcomePage(onStart = start, onSkip = onFinish)
            else com.rigatoni534.pastaboard.ui.PredictiveBackPage(onBack = { step = if (step <= 3) 0 else 3 }) {
                StepPage(
                    step = step,
                    settings = settings,
                    onChange = onChange,
                    onBack = { step = if (step <= 3) 0 else 3 },
                    onNext = when (step) {
                        1 -> if (larp) ({ step = 2 }) else onOpenKeyboardSettings
                        2 -> if (larp) ({ step = 3 }) else onShowPicker
                        3 -> ({ step = 4 })
                        else -> onFinish
                    },
                    onSkip = onFinish,
                )
            }
        }
    }
}

// ---- Welcome -------------------------------------------------------------------------------------

/**
 * The first screen, after a Pixel's "Welcome to your Pixel": dark and calm, with big outlined
 * shapes drawn in thin lines (a scalloped circle that slowly turns and morphs at the top, a wide
 * arc sweeping across), the welcome low on the left, a short list, and Skip / Get started.
 */
@Composable
private fun WelcomePage(onStart: () -> Unit, onSkip: () -> Unit) {
    val haptics = LocalHapticFeedback.current
    val colors = MaterialTheme.colorScheme
    var privacyOpen by rememberSaveable { mutableStateOf(false) }
    val chevron by animateFloatAsState(if (privacyOpen) 90f else 0f, MaterialTheme.motionScheme.fastSpatialSpec(), label = "chevron")
    Box(Modifier.fillMaxSize()) {
        PixelLines(Modifier.fillMaxSize())
        Column(Modifier.fillMaxSize().safeDrawingPadding().padding(horizontal = 32.dp, vertical = 16.dp)) {
            Spacer(Modifier.weight(1f))
            Text(
                "Welcome to\nPastaboard",
                style = MaterialTheme.typography.displaySmall,
                color = colors.onSurface,
            )
            Spacer(Modifier.height(32.dp))
            WelcomeRow(R.drawable.ms_keyboard, "A Material 3 Expressive keyboard")
            WelcomeRow(R.drawable.ms_lock, "Privacy", onClick = { privacyOpen = !privacyOpen }) {
                Icon(
                    painterResource(R.drawable.ms_chevron_right), null,
                    tint = colors.onSurfaceVariant,
                    modifier = Modifier.size(22.dp).graphicsLayer { rotationZ = chevron },
                )
            }
            AnimatedVisibility(privacyOpen) {
                Text(
                    "Pastaboard never sends what you type anywhere. It only goes online to download extras you choose, like translation.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = colors.onSurfaceVariant,
                    modifier = Modifier.padding(start = 40.dp, bottom = 8.dp),
                )
            }
            Spacer(Modifier.height(40.dp))
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                TextButton(onClick = onSkip) { Text("Skip") }
                Spacer(Modifier.weight(1f))
                Button(
                    onClick = {
                        haptics.performHapticFeedback(HapticFeedbackType.Confirm)
                        onStart()
                    },
                    shapes = ButtonDefaults.shapes(),
                ) { Text("Get started") }
            }
        }
    }
}

/** One line of the welcome list: an icon in the accent colour, then the words. */
@Composable
private fun WelcomeRow(@DrawableRes icon: Int, text: String, onClick: (() -> Unit)? = null, trailing: (@Composable () -> Unit)? = null) {
    Row(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier)
            .padding(vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(painterResource(icon), null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(22.dp))
        Spacer(Modifier.width(18.dp))
        Text(text, style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurface, modifier = Modifier.weight(1f))
        trailing?.invoke()
    }
}

/** The shapes a Pixel's welcome draws in thin lines; the top one slowly cycles through these. */
private val OutlineShapes = listOf(
    MaterialShapes.Cookie12Sided, MaterialShapes.SoftBurst, MaterialShapes.Flower, MaterialShapes.Clover8Leaf, MaterialShapes.Sunny,
)

/**
 * Big outlined shapes behind the welcome, like a Pixel's setup: a scalloped circle at the top,
 * mostly off screen, turning slowly and morphing into the next outline every few seconds; a wide
 * arc sweeping across the middle; and a smaller arc in the bottom corner. Lines only, no fills.
 */
@Composable
private fun PixelLines(modifier: Modifier) {
    val colors = MaterialTheme.colorScheme
    val accent = colors.primary
    val line = colors.outline
    var index by remember { mutableIntStateOf(0) }
    val morph = remember(index) { Morph(OutlineShapes[index], OutlineShapes[(index + 1) % OutlineShapes.size]) }
    val progress = remember { Animatable(0f) }
    LaunchedEffect(Unit) {
        while (true) {
            delay(4200)
            progress.snapTo(0f)
            progress.animateTo(1f, tween(2600, easing = androidx.compose.animation.core.FastOutSlowInEasing))
            index = (index + 1) % OutlineShapes.size
            progress.snapTo(0f)
        }
    }
    val time = rememberInfiniteTransition(label = "lines")
    val spin by time.animateFloat(0f, 360f, infiniteRepeatable(tween(90_000, easing = LinearEasing)), label = "spin")
    val drift by time.animateFloat(-1f, 1f, infiniteRepeatable(tween(9_000), RepeatMode.Reverse), label = "drift")
    Canvas(modifier) {
        val w = size.width
        val h = size.height
        val stroke = androidx.compose.ui.graphics.drawscope.Stroke(width = 2.5.dp.toPx(), cap = androidx.compose.ui.graphics.StrokeCap.Round)
        val thin = androidx.compose.ui.graphics.drawscope.Stroke(width = 1.4.dp.toPx())
        // The wide arc across the middle.
        drawCircle(line.copy(alpha = 0.55f), radius = w * 1.05f, center = Offset(w * 1.02f + drift * 6.dp.toPx(), h * 0.98f), style = thin)
        // A smaller arc in the bottom-left corner.
        drawCircle(line.copy(alpha = 0.4f), radius = w * 0.34f, center = Offset(-w * 0.08f, h * 1.02f), style = thin)
        // The scalloped outline at the top, turning and morphing.
        val side = w * 1.15f
        val path = morph.toPath(progress.value).asComposePath()
        translate(w * 0.58f - side / 2, -side * 0.42f + drift * 4.dp.toPx()) {
            rotate(spin, Offset(side / 2, side / 2)) {
                scale(side, side, Offset.Zero) {
                    drawPath(path, accent, style = androidx.compose.ui.graphics.drawscope.Stroke(width = stroke.width / side, cap = androidx.compose.ui.graphics.StrokeCap.Round))
                }
            }
        }
    }
}

// ---- Steps ---------------------------------------------------------------------------------------

/**
 * One setup step, laid out like a Pixel's: an icon in the top-left, a big plain title, the words,
 * anything to fill in, then the secondary action on the left and the main one on the right.
 */
@Composable
private fun StepPage(
    step: Int,
    settings: KeyboardSettings,
    onChange: ((KeyboardSettings) -> KeyboardSettings) -> Unit,
    onBack: () -> Unit,
    onNext: () -> Unit,
    onSkip: () -> Unit,
) {
    val motion = MaterialTheme.motionScheme
    val haptics = LocalHapticFeedback.current
    val colors = MaterialTheme.colorScheme
    Column(Modifier.fillMaxSize().safeDrawingPadding().imePadding()) {
        AnimatedContent(
            targetState = step,
            transitionSpec = {
                val dir = if (targetState > initialState) 1 else -1
                (slideInHorizontally(motion.defaultSpatialSpec()) { it / 5 * dir } + fadeIn(motion.defaultEffectsSpec()))
                    .togetherWith(slideOutHorizontally(motion.fastSpatialSpec()) { -it / 5 * dir } + fadeOut(motion.fastEffectsSpec()))
            },
            modifier = Modifier.weight(1f),
            label = "step",
        ) { s ->
            Column(
                Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 32.dp),
            ) {
                Spacer(Modifier.height(56.dp))
                Icon(painterResource(steps[s].icon), null, tint = colors.primary, modifier = Modifier.size(32.dp))
                Spacer(Modifier.height(20.dp))
                Text(steps[s].title, style = MaterialTheme.typography.headlineLarge, color = colors.onSurface)
                Spacer(Modifier.height(16.dp))
                Text(steps[s].body, style = MaterialTheme.typography.bodyLarge, color = colors.onSurfaceVariant)
                if (s == 3) {
                    Spacer(Modifier.height(24.dp))
                    ExtrasCard(settings, onChange)
                }
                if (s == 4) {
                    var text by rememberSaveable { mutableStateOf("") }
                    Spacer(Modifier.height(24.dp))
                    OutlinedTextField(
                        value = text,
                        onValueChange = { text = it },
                        label = { Text("Try it here") },
                        shape = MaterialTheme.shapes.large,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
                Spacer(Modifier.height(24.dp))
            }
        }
        Row(
            Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 16.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            TextButton(onClick = onBack) { Text("Back") }
            if (step < 4) TextButton(onClick = onSkip) { Text("Skip") }
            Spacer(Modifier.weight(1f))
            val label = when (step) {
                1 -> "Open keyboard list"
                2 -> "Choose Pastaboard"
                3 -> "Next"
                else -> "Customize"
            }
            Button(
                onClick = {
                    haptics.performHapticFeedback(HapticFeedbackType.Confirm)
                    onNext()
                },
                shapes = ButtonDefaults.shapes(),
            ) {
                AnimatedContent(targetState = label, label = "nextLabel") { Text(it) }
            }
        }
    }
}

@Composable
private fun ExtrasCard(settings: KeyboardSettings, onChange: ((KeyboardSettings) -> KeyboardSettings) -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Surface(shape = RoundedCornerShape(24.dp, 24.dp, 6.dp, 6.dp), color = MaterialTheme.colorScheme.surfaceContainer) {
            Box(Modifier.padding(20.dp)) { TranslationExtra(settings, onChange) }
        }
        Surface(shape = RoundedCornerShape(6.dp), color = MaterialTheme.colorScheme.surfaceContainer) {
            Box(Modifier.padding(20.dp)) {
                ExtraSwitch(
                    R.drawable.ms_bar_chart, "Typing stats",
                    "See how much you type each day. Only counts, kept on this phone.",
                    settings.statsEnabled,
                ) { v -> onChange { it.copy(statsEnabled = v) } }
            }
        }
        Surface(shape = RoundedCornerShape(6.dp, 6.dp, 24.dp, 24.dp), color = MaterialTheme.colorScheme.surfaceContainer) {
            Box(Modifier.padding(20.dp)) {
                ExtraSwitch(
                    R.drawable.ms_touch_app, "Learn from my typing",
                    "Hitboxes adapt to where you tap. Only tap positions are saved, never text.",
                    settings.learnFromTyping,
                ) { v -> onChange { it.copy(learnFromTyping = v) } }
            }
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
