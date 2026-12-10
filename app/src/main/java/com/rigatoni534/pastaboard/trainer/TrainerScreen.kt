@file:OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)

package com.rigatoni534.pastaboard.trainer

import com.rigatoni534.pastaboard.ui.glass.glassBackground

import android.content.Intent
import android.provider.Settings
import android.view.inputmethod.InputMethodManager
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import com.rigatoni534.pastaboard.ui.glass.Button
import com.rigatoni534.pastaboard.ui.glass.Surface
import androidx.compose.runtime.DisposableEffect
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PlatformImeOptions
import androidx.compose.ui.text.input.TextFieldValue
import com.rigatoni534.pastaboard.setup.rememberImeStatus
import com.rigatoni534.pastaboard.touch.TrainerSession
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import com.rigatoni534.pastaboard.ui.glass.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import com.rigatoni534.pastaboard.ui.glass.TextButton
import com.rigatoni534.pastaboard.ui.glass.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import com.rigatoni534.pastaboard.R
import com.rigatoni534.pastaboard.touch.TouchModel
import kotlinx.coroutines.delay
import kotlin.math.roundToInt

/** Short, natural phrases plus pangrams so every letter gets practice. */
private val Phrases = listOf(
    "the quick brown fox jumps over the lazy dog",
    "pack my box with five dozen liquor jugs",
    "sphinx of black quartz judge my vow",
    "how vexingly quick daft zebras jump",
    "the five boxing wizards jump quickly",
    "jackdaws love my big sphinx of quartz",
    "see you at the coffee shop at noon",
    "can you send me the address please",
    "i will be there in about ten minutes",
    "what do you want for dinner tonight",
    "thanks so much for helping me out",
    "my keyboard is learning how i type",
    "quickly pass the extra pizza boxes",
    "we should go hiking next weekend",
    "just finished my homework finally",
    "did you see that crazy video yet",
    "call me when you get home safe",
    "zip up your jacket it is freezing",
    "the movie starts at seven thirty",
    "have a great day and drive safely",
)

/**
 * Touch trainer: type the prompted phrases with the real Pastaboard keyboard. Each tap is labeled
 * with the letter you were supposed to type, which is the best training data a hitbox model can
 * get. The keyboard recognizes this screen's text field and sends its taps to [TrainerSession].
 */
@Composable
fun TrainerScreen() {
    val context = LocalContext.current
    val status = rememberImeStatus()
    val order = remember { Phrases.shuffled() }
    var phraseIndex by remember { mutableIntStateOf(0) }
    val phrase = order[phraseIndex % order.size]
    var field by remember { mutableStateOf(TextFieldValue("")) }
    val focus = remember { FocusRequester() }
    val keyboard = LocalSoftwareKeyboardController.current

    // Tell the keyboard what to expect while this screen is open.
    LaunchedEffect(phrase) {
        TrainerSession.startPhrase(phrase)
        field = TextFieldValue("")
    }
    DisposableEffect(Unit) {
        TrainerSession.resetStats()
        onDispose { TrainerSession.phrase = null }
    }
    val done = TrainerSession.done
    LaunchedEffect(done, phraseIndex) {
        if (done) {
            delay(700)
            phraseIndex++
        }
    }
    LaunchedEffect(status.selected) {
        if (status.selected) {
            runCatching { focus.requestFocus() }
            keyboard?.show()
        }
    }

    Column(Modifier.fillMaxSize().padding(bottom = com.rigatoni534.pastaboard.ui.LocalBottomBarSpace.current).imePadding()) {
        TopAppBar(
            title = { Text("Touch trainer") },
            actions = {
                TextButton(onClick = { phraseIndex++ }) {
                    Icon(painterResource(R.drawable.ms_skip_next), null, Modifier.size(18.dp))
                    Text(" Skip")
                }
            },
            modifier = Modifier.statusBarsPadding(),
        )

        Column(
            Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState()).padding(horizontal = 24.dp),
            verticalArrangement = Arrangement.Center,
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            val motion = MaterialTheme.motionScheme
            AnimatedContent(
                targetState = phraseIndex,
                transitionSpec = {
                    (slideInVertically(motion.defaultSpatialSpec()) { it / 2 } +
                        fadeIn(motion.defaultEffectsSpec())) togetherWith
                        fadeOut(motion.fastEffectsSpec())
                },
                label = "phrase",
            ) { index ->
                // The phrase animating away keeps its own text (and no live progress).
                PhraseText(order[index % order.size], if (index == phraseIndex) TrainerSession.results else emptyList())
            }
            Spacer(Modifier.height(16.dp))

            if (!status.selected) {
                SwitchKeyboardCard(enabled = status.enabled, onSwitch = {
                    if (status.enabled) context.getSystemService(InputMethodManager::class.java).showInputMethodPicker()
                    else context.startActivity(Intent(Settings.ACTION_INPUT_METHOD_SETTINGS))
                })
            } else {
                // The real keyboard types here. Nothing is corrected or capitalized in this field.
                BasicTextField(
                    value = field,
                    onValueChange = { field = it },
                    singleLine = true,
                    textStyle = MaterialTheme.typography.titleMedium.copy(color = MaterialTheme.colorScheme.onSurface),
                    cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                    keyboardOptions = KeyboardOptions(
                        capitalization = KeyboardCapitalization.None,
                        autoCorrectEnabled = false,
                        keyboardType = KeyboardType.Text,
                        imeAction = ImeAction.None,
                        platformImeOptions = PlatformImeOptions(TrainerSession.FieldMarker),
                    ),
                    modifier = Modifier.fillMaxWidth().focusRequester(focus),
                    decorationBox = { inner ->
                        Box(
                            Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(20.dp))
                                .glassBackground(MaterialTheme.colorScheme.surfaceContainerHigh, RoundedCornerShape(20.dp))
                                .padding(horizontal = 18.dp, vertical = 14.dp),
                        ) {
                            if (field.text.isEmpty()) {
                                Text(
                                    "Type the phrase here",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            inner()
                        }
                    },
                )
            }
            Spacer(Modifier.height(16.dp))
            // Reading version re-composes these stats whenever the model learns something.
            val modelSamples = TouchModel.version.let { TouchModel.sampleCount }
            val taps = TrainerSession.letterTaps
            Row(horizontalArrangement = Arrangement.spacedBy(24.dp)) {
                Stat("Right key", if (taps == 0) "–" else "${(100f * TrainerSession.letterHits / taps).roundToInt()}%")
                Stat("Taps this session", "${TrainerSession.learned}")
                Stat("Taps learned", "$modelSamples")
            }
            Spacer(Modifier.height(8.dp))
            FilterChip(
                selected = TrainerSession.showHitboxes,
                onClick = { TrainerSession.showHitboxes = !TrainerSession.showHitboxes },
                label = { Text("Show hitboxes on the keyboard") },
            )
        }
    }
}

@Composable
private fun SwitchKeyboardCard(enabled: Boolean, onSwitch: () -> Unit) {
    Surface(shape = RoundedCornerShape(24.dp), color = MaterialTheme.colorScheme.secondaryContainer, modifier = Modifier.fillMaxWidth()) {
        Column(Modifier.padding(20.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Text("Train with Pastaboard", style = MaterialTheme.typography.titleMedium)
            Spacer(Modifier.height(4.dp))
            Text(
                if (enabled) "The trainer uses your real keyboard. Switch to Pastaboard to start."
                else "The trainer uses your real keyboard. Turn Pastaboard on first.",
                style = MaterialTheme.typography.bodyMedium,
                textAlign = TextAlign.Center,
            )
            Spacer(Modifier.height(12.dp))
            Button(onClick = onSwitch) { Text(if (enabled) "Switch keyboard" else "Turn on Pastaboard") }
        }
    }
}

@Composable
private fun PhraseText(phrase: String, results: List<Boolean>) {
    val colors = MaterialTheme.colorScheme
    val text = buildAnnotatedString {
        phrase.forEachIndexed { i, ch ->
            val style = when {
                i < results.size && results[i] -> SpanStyle(color = colors.onSurface)
                i < results.size -> SpanStyle(color = colors.error, textDecoration = TextDecoration.Underline)
                i == results.size -> SpanStyle(color = colors.onPrimaryContainer, background = colors.primaryContainer)
                else -> SpanStyle(color = colors.onSurfaceVariant.copy(alpha = 0.6f))
            }
            withStyle(style) { append(if (ch == ' ' && i == results.size) '␣' else ch) }
        }
    }
    Text(text, style = MaterialTheme.typography.headlineMediumEmphasized, textAlign = TextAlign.Center)
}

@Composable
private fun Stat(label: String, value: String) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(value, style = MaterialTheme.typography.titleLargeEmphasized, color = MaterialTheme.colorScheme.primary)
        Text(label, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}
