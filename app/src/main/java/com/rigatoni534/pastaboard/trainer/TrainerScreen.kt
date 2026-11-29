@file:OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)

package com.rigatoni534.pastaboard.trainer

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
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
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
import com.rigatoni534.pastaboard.ime.KeyHaptics
import com.rigatoni534.pastaboard.ime.KeyPreviewBubble
import com.rigatoni534.pastaboard.ime.KeyPreviewState
import com.rigatoni534.pastaboard.ime.KeyboardLayout
import com.rigatoni534.pastaboard.ime.LocalKeyHaptics
import com.rigatoni534.pastaboard.ime.LocalKeyPreview
import com.rigatoni534.pastaboard.ime.LocalShowPressPreview
import com.rigatoni534.pastaboard.ime.TouchObserver
import com.rigatoni534.pastaboard.ime.TouchSample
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
 * Touch trainer: type the prompted phrases on a copy of the keyboard. Each tap is labeled with the
 * letter you were supposed to type, which is the best training data a hitbox model can get.
 */
@Composable
fun TrainerScreen(keyPopup: Boolean) {
    val context = LocalContext.current
    val haptics = remember { KeyHaptics(context) }
    val previews = remember { KeyPreviewState() }
    val order = remember { Phrases.shuffled() }
    var phraseIndex by remember { mutableIntStateOf(0) }
    val phrase = order[phraseIndex % order.size]
    val results = remember { mutableStateListOf<Boolean>() } // per typed position: matched?
    var letterTaps by remember { mutableIntStateOf(0) }
    var letterHits by remember { mutableIntStateOf(0) }
    var learned by remember { mutableIntStateOf(0) }
    var showHitboxes by remember { mutableStateOf(true) }
    val done = results.size >= phrase.length

    LaunchedEffect(done, phraseIndex) {
        if (done) {
            delay(700)
            results.clear()
            phraseIndex++
        }
    }

    val observer = remember(phrase) {
        object : TouchObserver {
            override fun onCharCommitted(sample: TouchSample, key: String) {
                val pos = results.size
                if (pos >= phrase.length) return
                val expected = phrase[pos].toString()
                if (phrase[pos].isLetter()) {
                    letterTaps++
                    if (key == expected) letterHits++
                    sample.offsetFor(expected)?.let {
                        TouchModel.addSample(expected, it)
                        learned++
                    }
                }
                results.add(key == expected)
            }

            override fun onSpecial(id: String) {
                when (id) {
                    "space" -> if (results.size < phrase.length) results.add(phrase[results.size] == ' ')
                    "backspace" -> if (results.isNotEmpty()) results.removeAt(results.lastIndex)
                }
            }
        }
    }

    Box(Modifier.fillMaxSize()) {
        Column(Modifier.fillMaxSize()) {
            TopAppBar(
                title = { Text("Touch trainer") },
                actions = {
                    TextButton(onClick = {
                        results.clear()
                        phraseIndex++
                    }) {
                        Icon(painterResource(R.drawable.ms_skip_next), null, Modifier.size(18.dp))
                        Text(" Skip")
                    }
                },
                modifier = Modifier.statusBarsPadding(),
            )

            Column(
                Modifier.weight(1f).fillMaxWidth().padding(horizontal = 24.dp),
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
                ) { _ ->
                    PhraseText(phrase, results)
                }
                Spacer(Modifier.padding(12.dp))
                // Reading version re-composes these stats whenever the model learns something.
                val modelSamples = TouchModel.version.let { TouchModel.sampleCount }
                Row(horizontalArrangement = Arrangement.spacedBy(24.dp)) {
                    Stat("Right key", if (letterTaps == 0) "–" else "${(100f * letterHits / letterTaps).roundToInt()}%")
                    Stat("Taps this session", "$learned")
                    Stat("Taps learned", "$modelSamples")
                }
                Spacer(Modifier.padding(8.dp))
                FilterChip(
                    selected = showHitboxes,
                    onClick = { showHitboxes = !showHitboxes },
                    label = { Text("Show hitboxes") },
                )
            }

            CompositionLocalProvider(
                LocalKeyHaptics provides haptics,
                LocalKeyPreview provides previews,
                LocalShowPressPreview provides keyPopup,
            ) {
                KeyboardLayout(
                    enterAction = 0,
                    useLetterModel = true,
                    wordSoFar = { phrase.take(results.size).takeLastWhile { it.isLetter() } },
                    observer = observer,
                    showHitboxes = showHitboxes,
                    allowEmoji = false,
                    bottomInsets = false, // the app's navigation bar sits below
                    onKey = {}, // the trainer only listens to the observer
                )
            }
        }
        KeyPreviewBubble(previews)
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
