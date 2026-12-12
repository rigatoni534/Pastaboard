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
import androidx.compose.foundation.layout.fillMaxHeight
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
import androidx.graphics.shapes.CornerRounding
import androidx.graphics.shapes.star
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

private enum class StepId { Welcome, Experimental, Enable, Select, Look, Feel, Glass, Extras, Modules, Done }

private data class Step(
    val id: StepId,
    val title: String,
    val body: String,
    @param:DrawableRes val icon: Int,
    val shape: RoundedPolygon,
)

/** Setup's screens. Experimental Pastaboard adds a heads-up and a liquid glass step. */
private fun stepsFor(experimental: Boolean): List<Step> = listOfNotNull(
    Step(
        StepId.Welcome, "Hi there",
        "Welcome to Pastaboard, a Material 3 Expressive keyboard you can make completely your own.",
        R.drawable.ms_keyboard_fill, MaterialShapes.Cookie9Sided,
    ),
    if (experimental) Step(
        StepId.Experimental, "This is Pastaboard Experimental",
        "New things land here first, so some of them might break. It updates over older Experimental " +
            "builds, and stable Pastaboard isn't touched. Found something broken? Send feedback from More.",
        R.drawable.ms_science_fill, MaterialShapes.Gem,
    ) else null,
    Step(
        StepId.Enable, "Turn on Pastaboard",
        "Switch Pastaboard on in your keyboard list. Android warns that any keyboard could collect " +
            "what you type. Pastaboard never sends your typing anywhere; it only goes online to download " +
            "extras you choose.",
        R.drawable.ms_toggle_on_fill, MaterialShapes.Clover4Leaf,
    ),
    Step(
        StepId.Select, "Make it your keyboard",
        "Pick Pastaboard from the keyboard chooser.",
        R.drawable.ms_swap_horiz_fill, MaterialShapes.SoftBurst,
    ),
    Step(
        StepId.Look, "Pick a look",
        "Light or dark, and colors from your wallpaper. There's lots more in Settings → Look & feel.",
        R.drawable.ms_palette_fill, MaterialShapes.Cookie6Sided,
    ),
    Step(
        StepId.Feel, "How it feels",
        "The shape of the keys and what happens when you press them.",
        R.drawable.ms_keyboard_fill, MaterialShapes.Puffy,
    ),
    if (experimental) Step(
        StepId.Glass, "Try liquid glass",
        "Only in Experimental: the keyboard and app can turn to glass that bends and blurs what's behind it. " +
            "You can fine-tune it later in More → Experimental.",
        R.drawable.ms_auto_awesome, MaterialShapes.Flower,
    ) else null,
    Step(
        StepId.Extras, "Pick your extras",
        "All optional, and you can change them any time in Settings.",
        R.drawable.ms_download_fill, MaterialShapes.Clover8Leaf,
    ),
    Step(
        StepId.Modules, "Add some modules",
        "Modules add new tools to the keyboard. These are checked by Pastaboard; pick any and they'll install once setup ends.",
        R.drawable.ms_extension_fill, MaterialShapes.Pill,
    ),
    Step(
        StepId.Done, "You're all set",
        "Give it a try below, then make it yours with colors, backgrounds, fonts and vibration.",
        R.drawable.ms_celebration_fill, MaterialShapes.Sunny,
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
    val steps = remember { stepsFor(com.rigatoni534.pastaboard.AppChannel.experimental) }
    var index by rememberSaveable { mutableIntStateOf(0) }
    index = index.coerceIn(0, steps.lastIndex)
    // Turning Pastaboard on and choosing it are skipped once Android says they're done (not when larping).
    fun done(i: Int) = !larp && when (steps[i].id) {
        StepId.Enable -> status.enabled
        StepId.Select -> status.selected
        else -> false
    }
    fun next(from: Int): Int {
        var i = from + 1
        while (i < steps.lastIndex && done(i)) i++
        return i.coerceAtMost(steps.lastIndex)
    }
    fun previous(from: Int): Int {
        var i = from - 1
        while (i > 0 && done(i)) i--
        return i.coerceAtLeast(0)
    }
    // Move on by itself once Android reports the step is done.
    LaunchedEffect(status, index) { if (index > 0 && done(index)) index = next(index) }
    if (larp) androidx.activity.compose.BackHandler(onBack = onFinish)
    val motion = MaterialTheme.motionScheme
    // Downloads picked during setup wait for the loading screen at the end.
    val queue = remember { SetupQueue() }
    var loading by remember { mutableStateOf(false) }
    val finish = { if (queue.isEmpty) onFinish() else loading = true }

    AnimatedContent(
        targetState = loading,
        transitionSpec = {
            (fadeIn(motion.slowEffectsSpec()) + scaleIn(motion.defaultSpatialSpec(), initialScale = 1.06f))
                .togetherWith(fadeOut(motion.defaultEffectsSpec()))
        },
        label = "setupLoading",
    ) { isLoading ->
    if (isLoading) SetupLoadingScreen(queue, larp, onFinish)
    else Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.surface) {
        AnimatedContent(
            targetState = index == 0,
            transitionSpec = {
                (fadeIn(motion.defaultEffectsSpec()) + scaleIn(motion.defaultSpatialSpec(), initialScale = 0.96f))
                    .togetherWith(fadeOut(motion.fastEffectsSpec()))
            },
            label = "setupWelcome",
        ) { welcome ->
            if (welcome) WelcomePage(onStart = { index = next(0) }, onSkip = finish)
            else com.rigatoni534.pastaboard.ui.PredictiveBackPage(onBack = { index = previous(index) }) {
                val id = steps[index].id
                StepPage(
                    steps = steps,
                    index = index,
                    settings = settings,
                    onChange = onChange,
                    queue = queue,
                    onBack = { index = previous(index) },
                    onNext = when {
                        id == StepId.Enable && !larp -> onOpenKeyboardSettings
                        id == StepId.Select && !larp -> onShowPicker
                        id == StepId.Done -> finish
                        else -> ({ index = next(index) })
                    },
                    onSkip = finish,
                )
            }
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

/**
 * A cookie with [sides] scallops, like Material's Cookie shapes (the same depth and rounding),
 * fitted to a unit square.
 */
private fun cookie(sides: Int): RoundedPolygon =
    RoundedPolygon.star(numVerticesPerRadius = sides, innerRadius = 0.8f, rounding = CornerRounding(0.5f)).normalized()

/**
 * The lines behind the welcome, like a Pixel's setup: a wide arc sweeping across, a smaller arc
 * in the bottom corner, and a scalloped cookie drawn in a thin accent line. The cookie is the only
 * thing that moves: it bounces on top of the big circle, and every time it lands it squashes a
 * little and becomes a cookie with a random number of scallops.
 */
@Composable
private fun PixelLines(modifier: Modifier) {
    val colors = MaterialTheme.colorScheme
    val accent = colors.primary
    val line = colors.outline
    var sides by remember { mutableIntStateOf(12) }
    var from by remember { mutableStateOf(cookie(12)) }
    var to by remember { mutableStateOf(cookie(12)) }
    val morph = remember(from, to) { Morph(from, to) }
    val progress = remember { Animatable(1f) }
    val squash = remember { Animatable(1f) }
    val scope = rememberCoroutineScope()
    // How high the cookie's bottom is above where it lands, and its speed (down is +), in px.
    val air = remember { floatArrayOf(-1f, 0f) }
    var frame by remember { mutableStateOf(0L) }
    var box by remember { mutableStateOf(androidx.compose.ui.geometry.Size.Zero) }

    // Where everything sits, from the size of the screen.
    fun bigCenter(w: Float, h: Float) = Offset(w * 1.02f, h * 0.98f)
    fun bigRadius(w: Float) = w * 1.05f
    fun cookieSize(w: Float) = w * 0.62f
    fun cookieX(w: Float) = w * 0.62f
    /** Where the cookie's bottom touches the big circle (straight below its middle). */
    fun landY(w: Float, h: Float): Float {
        val c = bigCenter(w, h)
        val dx = cookieX(w) - c.x
        val r = bigRadius(w)
        return c.y - kotlin.math.sqrt((r * r - dx * dx).coerceAtLeast(0f))
    }

    LaunchedEffect(Unit) {
        var last = 0L
        while (true) {
            withFrameNanos { now ->
                val dt = if (last == 0L) 0f else ((now - last) / 1e9f).coerceAtMost(0.033f)
                last = now
                val w = box.width
                val h = box.height
                if (w <= 0f || h <= 0f) return@withFrameNanos
                // Up to just under the top of the screen, then back down.
                val apex = (landY(w, h) - cookieSize(w) - h * 0.05f).coerceAtLeast(h * 0.08f)
                val g = h * 2.6f
                if (air[0] < 0f) air[0] = apex
                air[1] += g * dt
                air[0] -= air[1] * dt
                if (air[0] <= 0f && air[1] > 0f) {
                    air[0] = 0f
                    air[1] = -kotlin.math.sqrt(2f * g * apex)
                    // Landed: a new number of scallops.
                    var n = sides
                    while (n == sides) n = (4..15).random()
                    sides = n
                    from = to
                    to = cookie(n)
                    scope.launch {
                        progress.snapTo(0f)
                        progress.animateTo(1f, spring(dampingRatio = 0.75f, stiffness = 380f))
                    }
                    scope.launch {
                        squash.snapTo(0.8f)
                        squash.animateTo(1f, spring(dampingRatio = 0.4f, stiffness = 600f))
                    }
                }
                frame = now
            }
        }
    }

    Canvas(modifier.onSizeChanged { box = androidx.compose.ui.geometry.Size(it.width.toFloat(), it.height.toFloat()) }) {
        if (frame < 0L) return@Canvas
        val w = size.width
        val h = size.height
        val thin = androidx.compose.ui.graphics.drawscope.Stroke(width = 1.4.dp.toPx())
        // The wide arc across the middle: the cookie bounces on it.
        drawCircle(line.copy(alpha = 0.55f), radius = bigRadius(w), center = bigCenter(w, h), style = thin)
        // A smaller arc in the bottom-left corner.
        drawCircle(line.copy(alpha = 0.4f), radius = w * 0.34f, center = Offset(-w * 0.08f, h * 1.02f), style = thin)
        // The cookie, standing on the circle.
        val side = cookieSize(w)
        val bottom = landY(w, h) - air[0].coerceAtLeast(0f)
        val sq = squash.value
        val path = morph.toPath(progress.value).asComposePath()
        translate(cookieX(w) - side / 2, bottom - side) {
            scale(2f - sq, sq, Offset(side / 2, side)) {
                scale(side, side, Offset.Zero) {
                    drawPath(path, accent, style = androidx.compose.ui.graphics.drawscope.Stroke(width = 2.5.dp.toPx() / side, cap = androidx.compose.ui.graphics.StrokeCap.Round))
                }
            }
        }
    }
}

// ---- Steps ---------------------------------------------------------------------------------------

/**
 * One setup step, laid out like a Pixel's with an Expressive touch: a squiggly progress line that
 * slides from step to step, the step's icon in a shape that morphs into the next one, a big
 * emphasized title, the words, anything to fill in, then Back / Skip and the main button.
 */
@Composable
private fun StepPage(
    steps: List<Step>,
    index: Int,
    settings: KeyboardSettings,
    onChange: ((KeyboardSettings) -> KeyboardSettings) -> Unit,
    queue: SetupQueue,
    onBack: () -> Unit,
    onNext: () -> Unit,
    onSkip: () -> Unit,
) {
    val motion = MaterialTheme.motionScheme
    val haptics = LocalHapticFeedback.current
    val colors = MaterialTheme.colorScheme
    // Slides in from empty the first time, then from step to step.
    val progress = remember { Animatable(0f) }
    LaunchedEffect(index) { progress.animateTo(index / steps.lastIndex.toFloat(), motion.slowSpatialSpec()) }
    // The badge morphs from the last step's shape into this one's.
    var fromShape by remember { mutableStateOf(steps[index].shape) }
    var toShape by remember { mutableStateOf(steps[index].shape) }
    val morphing = remember { Animatable(1f) }
    LaunchedEffect(index) {
        val target = steps[index].shape
        if (target != toShape) {
            fromShape = toShape
            toShape = target
            morphing.snapTo(0f)
            morphing.animateTo(1f, motion.slowSpatialSpec())
        }
    }
    val badge = remember(fromShape, toShape) { Morph(fromShape, toShape) }
    Column(Modifier.fillMaxSize().safeDrawingPadding().imePadding()) {
        LinearWavyProgressIndicator(
            progress = { progress.value },
            modifier = Modifier.fillMaxWidth().padding(horizontal = 28.dp, vertical = 14.dp),
        )
        Box(
            Modifier.padding(start = 32.dp, top = 24.dp).size(76.dp)
                .clip(MorphShape(badge, morphing.value))
                .background(colors.primaryContainer),
            contentAlignment = Alignment.Center,
        ) {
            AnimatedContent(
                targetState = steps[index].icon,
                transitionSpec = {
                    (scaleIn(motion.defaultSpatialSpec(), initialScale = 0.4f) + fadeIn(motion.defaultEffectsSpec()))
                        .togetherWith(fadeOut(motion.fastEffectsSpec()))
                },
                label = "badgeIcon",
            ) { icon -> Icon(painterResource(icon), null, tint = colors.onPrimaryContainer, modifier = Modifier.size(34.dp)) }
        }
        AnimatedContent(
            targetState = index,
            transitionSpec = {
                val dir = if (targetState > initialState) 1 else -1
                (slideInHorizontally(motion.defaultSpatialSpec()) { it / 5 * dir } + fadeIn(motion.defaultEffectsSpec()))
                    .togetherWith(slideOutHorizontally(motion.fastSpatialSpec()) { -it / 5 * dir } + fadeOut(motion.fastEffectsSpec()))
            },
            modifier = Modifier.weight(1f),
            label = "step",
        ) { i ->
            val step = steps[i]
            Column(
                Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 32.dp),
            ) {
                Spacer(Modifier.height(20.dp))
                Text(step.title, style = MaterialTheme.typography.headlineLargeEmphasized, color = colors.onSurface)
                Spacer(Modifier.height(14.dp))
                Text(step.body, style = MaterialTheme.typography.bodyLarge, color = colors.onSurfaceVariant)
                Spacer(Modifier.height(24.dp))
                when (step.id) {
                    StepId.Look -> LookCard(settings, onChange)
                    StepId.Feel -> FeelCard(settings, onChange)
                    StepId.Glass -> GlassCard(settings, onChange)
                    StepId.Extras -> ExtrasCard(settings, onChange, queue)
                    StepId.Modules -> ModulesCard(queue)
                    StepId.Done -> {
                        var text by rememberSaveable { mutableStateOf("") }
                        OutlinedTextField(
                            value = text,
                            onValueChange = { text = it },
                            label = { Text("Try it here") },
                            shape = MaterialTheme.shapes.large,
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                    else -> Unit
                }
                Spacer(Modifier.height(24.dp))
            }
        }
        val id = steps[index].id
        Row(
            Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 16.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            TextButton(onClick = onBack) { Text("Back") }
            if (id != StepId.Done) TextButton(onClick = onSkip) { Text("Skip") }
            Spacer(Modifier.weight(1f))
            val label = when (id) {
                StepId.Enable -> "Open keyboard list"
                StepId.Select -> "Choose Pastaboard"
                StepId.Done -> "Customize"
                else -> "Next"
            }
            Button(
                onClick = {
                    haptics.performHapticFeedback(HapticFeedbackType.Confirm)
                    onNext()
                },
                shapes = ButtonDefaults.shapes(),
                contentPadding = ButtonDefaults.contentPaddingFor(ButtonDefaults.MediumContainerHeight),
                modifier = Modifier.heightIn(min = ButtonDefaults.MediumContainerHeight),
            ) {
                AnimatedContent(targetState = label, label = "nextLabel") { Text(it, style = ButtonDefaults.textStyleFor(ButtonDefaults.MediumContainerHeight)) }
            }
        }
    }
}

/** A run of grouped cards, rounder on the outside corners, like Settings. */
@Composable
private fun SetupGroup(vararg rows: @Composable () -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        rows.forEachIndexed { i, row ->
            val top = if (i == 0) 24.dp else 6.dp
            val bottom = if (i == rows.lastIndex) 24.dp else 6.dp
            Surface(shape = RoundedCornerShape(top, top, bottom, bottom), color = MaterialTheme.colorScheme.surfaceContainer) {
                Box(Modifier.padding(20.dp)) { row() }
            }
        }
    }
}

@Composable
private fun LookCard(settings: KeyboardSettings, onChange: ((KeyboardSettings) -> KeyboardSettings) -> Unit) {
    SetupGroup(
        {
            Column {
                Text("Theme", style = MaterialTheme.typography.titleMedium)
                Spacer(Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    com.rigatoni534.pastaboard.settings.ThemeMode.entries.forEach { mode ->
                        com.rigatoni534.pastaboard.ui.glass.FilterChip(
                            selected = settings.themeMode == mode,
                            onClick = { onChange { it.copy(themeMode = mode) } },
                            label = { Text(mode.name) },
                        )
                    }
                }
            }
        },
        {
            ExtraSwitch(R.drawable.ms_wallpaper, "Colors from your wallpaper", "Match your phone's colors (Android 12 or newer)", settings.dynamicColor) { v ->
                onChange { it.copy(dynamicColor = v) }
            }
        },
        {
            ExtraSwitch(R.drawable.ms_dark_mode, "Pure black", "True black in dark mode, easy on OLED screens", settings.amoled) { v ->
                onChange { it.copy(amoled = v) }
            }
        },
    )
}

@Composable
private fun FeelCard(settings: KeyboardSettings, onChange: ((KeyboardSettings) -> KeyboardSettings) -> Unit) {
    SetupGroup(
        {
            Column {
                Text("Key shape", style = MaterialTheme.typography.titleMedium)
                Spacer(Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    com.rigatoni534.pastaboard.settings.KeyShape.entries.forEach { shape ->
                        com.rigatoni534.pastaboard.ui.glass.FilterChip(
                            selected = settings.keyShape == shape,
                            onClick = { onChange { it.copy(keyShape = shape) } },
                            label = { Text(shape.label) },
                        )
                    }
                }
            }
        },
        {
            ExtraSwitch(R.drawable.ms_vibration, "Vibrate on key press", "A light tap you can feel", settings.vibration > 0f) { v ->
                onChange { it.copy(vibration = if (v) 0.5f else 0f) }
            }
        },
        {
            ExtraSwitch(R.drawable.ms_dialpad, "Number row", "Numbers above the letters, always", settings.numberRow) { v ->
                onChange { it.copy(numberRow = v) }
            }
        },
        {
            ExtraSwitch(R.drawable.ms_chat_bubble, "Pop-up on key press", "Show the letter above your finger", settings.keyPopup) { v ->
                onChange { it.copy(keyPopup = v) }
            }
        },
    )
}

@Composable
private fun GlassCard(settings: KeyboardSettings, onChange: ((KeyboardSettings) -> KeyboardSettings) -> Unit) {
    SetupGroup(
        {
            ExtraSwitch(R.drawable.ms_auto_awesome, "Liquid glass", "Glass keys, bars and buttons that bend what's behind them (bending needs Android 13)", settings.liquidGlass) { v ->
                onChange { it.copy(liquidGlass = v) }
            }
        },
        {
            ExtraSwitch(R.drawable.ms_verified, "Faithful Liquid Glass", "Apple's way: glass only for navigation and controls", settings.faithfulGlass) { v ->
                onChange { it.copy(faithfulGlass = v) }
            }
        },
    )
}

@Composable
private fun ExtrasCard(settings: KeyboardSettings, onChange: ((KeyboardSettings) -> KeyboardSettings) -> Unit, queue: SetupQueue) {
    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Surface(shape = RoundedCornerShape(24.dp, 24.dp, 6.dp, 6.dp), color = MaterialTheme.colorScheme.surfaceContainer) {
            Box(Modifier.padding(20.dp)) {
                val lang = settings.translateLanguage
                ExtraSwitch(
                    R.drawable.ms_translate, "Translation",
                    "Translate as you type (English ↔ ${com.rigatoni534.pastaboard.extras.Translation.displayName(lang)}). " +
                        "The model (about 30 MB) downloads once setup ends.",
                    queue.translation != null,
                ) { v ->
                    queue.translation = if (v) lang else null
                    onChange { it.copy(translateEnabled = v) }
                }
            }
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

/** Pastaboard-checked modules from the repos, each one a switch; picks install after setup. */
@Composable
private fun ModulesCard(queue: SetupQueue) {
    var listed by remember { mutableStateOf<List<com.rigatoni534.pastaboard.modules.ModuleManifest>?>(null) }
    var failed by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) {
        val (all, _) = runCatching { com.rigatoni534.pastaboard.modules.ModuleStore.fetchAll() }.getOrDefault(emptyList<com.rigatoni534.pastaboard.modules.ModuleManifest>() to emptyList())
        val app = com.rigatoni534.pastaboard.modules.ModuleStore.appVersion
        listed = all
            .filter { it.verified && com.rigatoni534.pastaboard.modules.ModuleStore.get(it.id) == null && com.rigatoni534.pastaboard.modules.ModuleStore.isCompatible(it, app) }
            .distinctBy { it.id }
        failed = all.isEmpty()
    }
    val items = listed
    when {
        items == null -> Row(verticalAlignment = Alignment.CenterVertically) {
            androidx.compose.material3.LoadingIndicator(Modifier.size(40.dp))
            Spacer(Modifier.width(12.dp))
            Text("Looking for modules…", style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        items.isEmpty() -> Text(
            if (failed) "Couldn't reach the module repos. You can add modules later in the Modules tab."
            else "Nothing new to suggest right now. More are in the Modules tab.",
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        else -> SetupGroup(*items.map { m ->
            @Composable {
                ExtraSwitch(R.drawable.ms_extension, m.name, m.description.ifBlank { "By ${m.creator}" }, queue.modules.any { it.id == m.id }) { v ->
                    if (v) queue.modules += m else queue.modules.removeAll { it.id == m.id }
                }
            }
        }.toTypedArray())
    }
}
