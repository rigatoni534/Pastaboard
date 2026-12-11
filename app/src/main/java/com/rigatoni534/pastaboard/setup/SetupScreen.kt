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

/** Every rounded Material shape (the pointy bursts and pixel shapes left out), in bounce order. */
private val BounceShapes = listOf(
    MaterialShapes.Circle, MaterialShapes.Cookie4Sided, MaterialShapes.Clover4Leaf, MaterialShapes.Sunny,
    MaterialShapes.Pill, MaterialShapes.Cookie6Sided, MaterialShapes.Flower, MaterialShapes.Gem,
    MaterialShapes.Square, MaterialShapes.SoftBurst, MaterialShapes.Puffy, MaterialShapes.Heart,
    MaterialShapes.Cookie7Sided, MaterialShapes.Clover8Leaf, MaterialShapes.Pentagon, MaterialShapes.Ghostish,
    MaterialShapes.Cookie9Sided, MaterialShapes.Arch, MaterialShapes.Oval, MaterialShapes.VerySunny,
    MaterialShapes.Bun, MaterialShapes.Cookie12Sided, MaterialShapes.PuffyDiamond, MaterialShapes.Slanted,
    MaterialShapes.Diamond, MaterialShapes.ClamShell, MaterialShapes.Triangle, MaterialShapes.SoftBoom,
    MaterialShapes.Fan, MaterialShapes.SemiCircle, MaterialShapes.Arrow,
)

/**
 * The first screen, like a Pixel's setup: a big rounded square tilted on its corner, a shape
 * bouncing in front of it that morphs into the next rounded Material shape every time it lands,
 * and a greeting cycling through languages. Tap the shape area to kick it back up.
 */
@Composable
private fun WelcomePage(onStart: () -> Unit, onSkip: () -> Unit) {
    val haptics = LocalHapticFeedback.current
    var greeting by remember { mutableIntStateOf(0) }
    LaunchedEffect(Unit) {
        while (true) {
            delay(2200)
            greeting = (greeting + 1) % Greetings.size
        }
    }
    val motion = MaterialTheme.motionScheme
    val colors = MaterialTheme.colorScheme
    Column(Modifier.fillMaxSize().safeDrawingPadding().padding(horizontal = 28.dp, vertical = 20.dp)) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
            TextButton(onClick = onSkip) { Text("Skip") }
        }
        BouncingHero(Modifier.weight(1f).fillMaxWidth()) { haptics.performHapticFeedback(HapticFeedbackType.SegmentTick) }
        Spacer(Modifier.height(24.dp))
        AnimatedContent(
            targetState = greeting,
            transitionSpec = {
                (slideInVertically(motion.defaultSpatialSpec()) { it / 2 } + fadeIn(motion.defaultEffectsSpec()))
                    .togetherWith(slideOutVertically(motion.fastSpatialSpec()) { -it / 2 } + fadeOut(motion.fastEffectsSpec()))
            },
            label = "greeting",
        ) { g ->
            Text(Greetings[g], style = MaterialTheme.typography.displayLargeEmphasized, color = colors.onSurface)
        }
        Spacer(Modifier.height(12.dp))
        Text(steps[0].body, style = MaterialTheme.typography.titleMedium, color = colors.onSurfaceVariant)
        Spacer(Modifier.height(40.dp))
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
            Button(
                onClick = {
                    haptics.performHapticFeedback(HapticFeedbackType.Confirm)
                    onStart()
                },
                shapes = ButtonDefaults.shapes(),
                contentPadding = ButtonDefaults.contentPaddingFor(ButtonDefaults.MediumContainerHeight),
                modifier = Modifier.height(ButtonDefaults.MediumContainerHeight),
            ) {
                Text("Get started", style = ButtonDefaults.textStyleFor(ButtonDefaults.MediumContainerHeight))
                Spacer(Modifier.width(8.dp))
                Icon(painterResource(R.drawable.ms_arrow_forward), null, Modifier.size(ButtonDefaults.iconSizeFor(ButtonDefaults.MediumContainerHeight)))
            }
        }
    }
}

@Composable
private fun BouncingHero(modifier: Modifier, onKick: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    val square = colors.primaryContainer
    val ball = colors.tertiary
    // Physics in px, in this box. One bounce height every time, like a metronome.
    class Ball {
        var x = 0f
        var y = 0f
        var vx = 0f
        var vy = 0f
        var angle = 0f
        var size = 0f
        var started = false
    }
    val b = remember { Ball() }
    var index by remember { mutableIntStateOf(0) }
    val morph = remember(index) { Morph(BounceShapes[index], BounceShapes[(index + 1) % BounceShapes.size]) }
    val progress = remember { Animatable(1f) }
    val squash = remember { Animatable(1f) }
    val scope = rememberCoroutineScope()
    var frame by remember { mutableStateOf(0L) }
    var boxW by remember { mutableStateOf(0f) }
    var boxH by remember { mutableStateOf(0f) }
    val tilt by rememberInfiniteTransition(label = "tilt").animateFloat(
        -48f, -42f, infiniteRepeatable(tween(5200), RepeatMode.Reverse), label = "tiltAngle",
    )
    val kick by androidx.compose.runtime.rememberUpdatedState(onKick)

    LaunchedEffect(Unit) {
        var last = 0L
        while (true) {
            withFrameNanos { now ->
                val dt = if (last == 0L) 0f else ((now - last) / 1e9f).coerceAtMost(0.033f)
                last = now
                val w = boxW
                val h = boxH
                if (w <= 0f || h <= 0f) return@withFrameNanos
                if (!b.started) {
                    b.size = minOf(w, h) * 0.3f
                    b.x = w * 0.3f
                    b.y = b.size
                    b.vx = w * 0.22f
                    b.started = true
                }
                val r = b.size / 2
                val g = h * 5.5f
                b.vy += g * dt
                b.x += b.vx * dt
                b.y += b.vy * dt
                b.angle += b.vx * dt * 0.25f
                if (b.x < r) { b.x = r; b.vx = kotlin.math.abs(b.vx) }
                if (b.x > w - r) { b.x = w - r; b.vx = -kotlin.math.abs(b.vx) }
                val floor = h - r
                if (b.y >= floor && b.vy > 0f) {
                    b.y = floor
                    // Rise to about 70% of the box every time.
                    b.vy = -kotlin.math.sqrt(2f * g * (h * 0.7f - b.size).coerceAtLeast(b.size))
                    // Land: squash, and turn into the next shape.
                    index = (index + 1) % BounceShapes.size
                    scope.launch {
                        progress.snapTo(0f)
                        progress.animateTo(1f, spring(dampingRatio = 0.8f, stiffness = 260f))
                    }
                    scope.launch {
                        squash.snapTo(0.72f)
                        squash.animateTo(1f, spring(dampingRatio = 0.35f, stiffness = 520f))
                    }
                }
                frame = now
            }
        }
    }

    Canvas(
        modifier
            .onSizeChanged { boxW = it.width.toFloat(); boxH = it.height.toFloat() }
            .pointerInput(Unit) {
                awaitEachGesture {
                    awaitFirstDown()
                    b.vy = -kotlin.math.sqrt(2f * size.height * 5.5f * size.height * 0.85f)
                    b.vx = (if (Random.nextBoolean()) 1 else -1) * size.width * (0.2f + Random.nextFloat() * 0.25f)
                    kick()
                }
            },
    ) {
        if (frame < 0L) return@Canvas
        val w = size.width
        val h = size.height
        // The tilted rounded square, big and calm behind everything.
        val side = minOf(w, h) * 0.78f
        rotate(tilt, Offset(w / 2, h * 0.55f)) {
            drawRoundRect(
                square,
                topLeft = Offset(w / 2 - side / 2, h * 0.55f - side / 2),
                size = androidx.compose.ui.geometry.Size(side, side),
                cornerRadius = androidx.compose.ui.geometry.CornerRadius(side * 0.22f),
            )
        }
        if (!b.started) return@Canvas
        val s = b.size
        val path = morph.toPath(progress.value).asComposePath()
        val sq = squash.value
        translate(b.x - s / 2, b.y - s / 2) {
            // Squash from the bottom (where it hit), then spin about the middle.
            scale(2f - sq, sq, Offset(s / 2, s)) {
                rotate(b.angle, Offset(s / 2, s / 2)) {
                    scale(s, s, Offset.Zero) { drawPath(path, ball) }
                }
            }
        }
    }
}

// ---- Steps ---------------------------------------------------------------------------------------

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
    val progress by animateFloatAsState(step / (steps.size - 1f), motion.slowSpatialSpec(), label = "setupProgress")
    Column(Modifier.fillMaxSize().safeDrawingPadding().imePadding()) {
        LinearWavyProgressIndicator(
            progress = { progress },
            modifier = Modifier.fillMaxWidth().padding(horizontal = 24.dp, vertical = 12.dp),
        )
        Column(
            Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 28.dp),
        ) {
            Spacer(Modifier.height(8.dp))
            Box(Modifier.fillMaxWidth().height(220.dp), contentAlignment = Alignment.Center) {
                PlayfulHero(steps[step].shape, steps[step].icon, celebrate = step == 4)
            }
            Spacer(Modifier.height(20.dp))
            AnimatedContent(
                targetState = step,
                transitionSpec = {
                    val dir = if (targetState > initialState) 1 else -1
                    (slideInHorizontally(motion.defaultSpatialSpec()) { it / 4 * dir } + fadeIn(motion.defaultEffectsSpec()))
                        .togetherWith(slideOutHorizontally(motion.fastSpatialSpec()) { -it / 4 * dir } + fadeOut(motion.fastEffectsSpec()))
                },
                label = "stepText",
            ) { s ->
                Column {
                    Text(steps[s].title, style = MaterialTheme.typography.displaySmallEmphasized)
                    Spacer(Modifier.height(12.dp))
                    Text(
                        steps[s].body,
                        style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    if (s == 3) {
                        Spacer(Modifier.height(20.dp))
                        ExtrasCard(settings, onChange)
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
                    Spacer(Modifier.height(24.dp))
                }
            }
        }
        // Pixel-style bottom bar: back on the left, the next action on the right.
        Row(
            Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 12.dp),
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
                modifier = Modifier.heightIn(min = ButtonDefaults.MediumContainerHeight),
                contentPadding = ButtonDefaults.contentPaddingFor(ButtonDefaults.MediumContainerHeight),
            ) {
                AnimatedContent(targetState = label, label = "nextLabel") { Text(it, style = ButtonDefaults.textStyleFor(ButtonDefaults.MediumContainerHeight)) }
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

private val PlayShapes = listOf(
    MaterialShapes.Cookie9Sided, MaterialShapes.Clover4Leaf, MaterialShapes.SoftBurst, MaterialShapes.Flower,
    MaterialShapes.Sunny, MaterialShapes.Cookie6Sided, MaterialShapes.Puffy, MaterialShapes.Gem, MaterialShapes.Clover8Leaf,
)

/**
 * The big shape at the top of each step. It morphs into the next step's shape, slowly spins, and
 * you can play with it: tap to morph it into another shape with a squish, drag to spin it (it
 * keeps spinning after you let go, then settles). On the last step it bursts into confetti.
 */
@Composable
private fun PlayfulHero(shape: RoundedPolygon, @DrawableRes icon: Int, celebrate: Boolean) {
    val motion = MaterialTheme.motionScheme
    val haptics = LocalHapticFeedback.current
    val scope = rememberCoroutineScope()
    var from by remember { mutableStateOf(shape) }
    var to by remember { mutableStateOf(shape) }
    val progress = remember { Animatable(1f) }
    val squish = remember { Animatable(1f) }
    val extraSpin = remember { Animatable(0f) }
    var bursts by remember { mutableIntStateOf(0) }
    val celebrating by androidx.compose.runtime.rememberUpdatedState(celebrate)

    suspend fun morphTo(target: RoundedPolygon) {
        from = to
        to = target
        progress.snapTo(0f)
        progress.animateTo(1f, motion.slowSpatialSpec())
    }
    LaunchedEffect(shape) { if (shape != to) morphTo(shape) }
    LaunchedEffect(celebrate) { if (celebrate) bursts++ }

    val morph = remember(from, to) { Morph(from, to) }
    val idle by rememberInfiniteTransition(label = "spin").animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(tween(24_000, easing = LinearEasing), RepeatMode.Restart),
        label = "spinAngle",
    )
    val colors = MaterialTheme.colorScheme

    Box(contentAlignment = Alignment.Center) {
        Confetti(bursts)
        Box(
            Modifier
                .size(200.dp)
                .graphicsLayer {
                    scaleX = squish.value
                    scaleY = squish.value
                }
                .clip(MorphShape(morph, progress.value, idle + extraSpin.value))
                .background(if (celebrate) colors.tertiaryContainer else colors.primaryContainer)
                .pointerInput(Unit) {
                    awaitEachGesture {
                        val down = awaitFirstDown()
                        scope.launch { squish.animateTo(0.88f, spring(stiffness = 800f)) }
                        val center = Offset(size.width / 2f, size.height / 2f)
                        var lastAngle = Math.toDegrees(atan2((down.position - center).y.toDouble(), (down.position - center).x.toDouble())).toFloat()
                        val tracker = VelocityTracker()
                        var dragged = 0f
                        var time = down.uptimeMillis
                        var spinNow = extraSpin.value
                        scope.launch { extraSpin.stop() }
                        tracker.addPosition(time, Offset(spinNow, 0f))
                        while (true) {
                            val e = awaitPointerEvent()
                            val c = e.changes.firstOrNull { it.id == down.id } ?: break
                            if (!c.pressed) break
                            val v = c.position - center
                            val angle = Math.toDegrees(atan2(v.y.toDouble(), v.x.toDouble())).toFloat()
                            var delta = angle - lastAngle
                            if (delta > 180f) delta -= 360f
                            if (delta < -180f) delta += 360f
                            lastAngle = angle
                            dragged += kotlin.math.abs(delta)
                            time = c.uptimeMillis
                            spinNow += delta
                            val target = spinNow
                            scope.launch { extraSpin.snapTo(target) }
                            tracker.addPosition(time, Offset(target, 0f))
                            c.consume()
                        }
                        scope.launch { squish.animateTo(1f, spring(dampingRatio = 0.35f, stiffness = 600f)) }
                        if (dragged < 6f) {
                            // A tap: become another shape.
                            haptics.performHapticFeedback(HapticFeedbackType.SegmentTick)
                            scope.launch {
                                squish.snapTo(0.8f)
                                squish.animateTo(1f, spring(dampingRatio = 0.3f, stiffness = 500f))
                            }
                            scope.launch { morphTo(PlayShapes.filter { it != to }.random()) }
                            if (celebrating) bursts++
                        } else {
                            // A spin: keep going with the finger's speed, then glide to a stop.
                            val velocity = tracker.calculateVelocity().x
                            scope.launch { extraSpin.animateDecay(velocity, exponentialDecay(frictionMultiplier = 0.6f)) }
                        }
                    }
                },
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
                tint = if (celebrate) colors.onTertiaryContainer else colors.onPrimaryContainer,
                modifier = Modifier
                    .size(80.dp)
                    .graphicsLayer {
                        scaleX = squish.value
                        scaleY = squish.value
                    },
            )
        }
    }
}

/** Little Material shapes that burst out from the middle and fall, each time [trigger] changes. */
@Composable
private fun Confetti(trigger: Int) {
    class Piece(var x: Float, var y: Float, var vx: Float, var vy: Float, var angle: Float, val spin: Float, val shape: Int, val color: Int, val size: Float)
    val colors = MaterialTheme.colorScheme
    val palette = listOf(colors.primary, colors.tertiary, colors.secondary, colors.primaryContainer, colors.tertiaryContainer)
    val paths = remember { PlayShapes.map { it.toPath().asComposePath() } }
    val pieces = remember { ArrayList<Piece>() }
    var frame by remember { mutableStateOf(0L) }
    var alpha by remember { mutableStateOf(0f) }
    LaunchedEffect(trigger) {
        if (trigger == 0) return@LaunchedEffect
        val r = Random(trigger)
        pieces.clear()
        repeat(46) {
            val a = r.nextFloat() * 2f * Math.PI.toFloat()
            // In dp per second.
            val speed = 220f + r.nextFloat() * 420f
            pieces += Piece(0f, 0f, cos(a) * speed, sin(a) * speed - 220f, r.nextFloat() * 360f,
                (r.nextFloat() - 0.5f) * 720f, r.nextInt(paths.size), r.nextInt(palette.size), 14f + r.nextFloat() * 18f)
        }
        alpha = 1f
        var last = 0L
        var t = 0f
        while (t < 2.2f) {
            withFrameNanos { now ->
                val dt = if (last == 0L) 0f else ((now - last) / 1e9f).coerceAtMost(0.05f)
                last = now
                t += dt
                pieces.forEach { p ->
                    p.vy += 700f * dt
                    p.vx *= 1f - 0.9f * dt
                    p.x += p.vx * dt
                    p.y += p.vy * dt
                    p.angle += p.spin * dt
                }
                alpha = (1f - ((t - 1.4f) / 0.8f)).coerceIn(0f, 1f)
                frame = now
            }
        }
        pieces.clear()
        alpha = 0f
    }
    run {
        Canvas(Modifier.size(1.dp)) {
            if (frame == 0L || alpha <= 0f) return@Canvas
            val m = Matrix()
            pieces.forEach { p ->
                val s = p.size * density
                translate(p.x * density - s / 2, p.y * density - s / 2) {
                    rotate(p.angle, Offset(s / 2, s / 2)) {
                        val path = Path().apply {
                            addPath(paths[p.shape])
                            m.reset()
                            m.scale(s, s)
                            transform(m)
                        }
                        drawPath(path, palette[p.color].copy(alpha = alpha))
                    }
                }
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
