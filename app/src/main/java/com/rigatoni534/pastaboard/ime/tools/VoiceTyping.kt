package com.rigatoni534.pastaboard.ime.tools

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialShapes
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.graphics.shapes.Morph
import com.rigatoni534.pastaboard.R
import com.rigatoni534.pastaboard.ime.frosted
import com.rigatoni534.pastaboard.ui.MorphShape
import java.util.Locale

fun hasMicPermission(context: Context) =
    context.checkSelfPermission(Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED

/**
 * Spoken punctuation and tidying: "period" → ".", "comma" → ",", "new line", and a capital
 * after the end of a sentence.
 */
internal fun tidySpeech(raw: String, sentenceStart: Boolean): String {
    var t = " $raw "
    val spoken = listOf(
        " question mark" to "?", " exclamation mark" to "!", " exclamation point" to "!",
        " full stop" to ".", " period" to ".", " comma" to ",", " colon" to ":", " semicolon" to ";",
        " new paragraph" to "\n\n", " new line" to "\n", " next line" to "\n",
    )
    for ((say, mark) in spoken) t = t.replace(Regex(Regex.escape(say) + "(?=\\s)", RegexOption.IGNORE_CASE), mark)
    t = t.trim().replace(Regex(" +([.,!?:;])"), "$1").replace(Regex("\n +"), "\n")
    // Capitals at the start of each sentence.
    val sb = StringBuilder(t)
    var cap = sentenceStart
    for (i in sb.indices) {
        val c = sb[i]
        if (cap && c.isLetter()) {
            sb.setCharAt(i, c.uppercaseChar())
            cap = false
        } else if (c == '.' || c == '!' || c == '?' || c == '\n') {
            cap = true
        } else if (!c.isWhitespace()) {
            cap = false
        }
    }
    return sb.toString().replace(Regex("\\bi\\b"), "I")
}

/**
 * One voice typing session: keeps listening across pauses until stopped, and quietly retries the
 * hiccups speech services have (busy, a dropped connection, a client error after a restart)
 * instead of showing an error for each one.
 */
@Stable
class VoiceSession internal constructor(private val context: Context) {
    var listening by mutableStateOf(false)
        private set
    var wanted by mutableStateOf(true)
        private set
    var status by mutableStateOf("Starting…")
        private set
    var heard by mutableStateOf("")
        private set
    var level by mutableFloatStateOf(0f)
        private set

    internal var onPartial: (String) -> Unit = {}
    internal var onFinal: (String) -> Unit = {}
    internal var onStop: () -> Unit = {}
    internal var sentenceStart: () -> Boolean = { true }

    private val handler = Handler(Looper.getMainLooper())
    private var recognizer: SpeechRecognizer? = null
    private var session = 0
    /** Hiccups in a row; past a few, it's a real problem worth saying. */
    private var retries = 0
    private var withLanguage = true
    private var gotResults = false

    fun toggle() {
        if (wanted) stop() else start()
    }

    fun start() {
        wanted = true
        retries = 0
        status = "Starting…"
        begin(0)
    }

    fun stop() {
        wanted = false
        // Finishes the sentence you were saying; its result still arrives.
        recognizer?.stopListening()
        status = "Tap the mic to keep talking"
    }

    fun release() {
        wanted = false
        handler.removeCallbacksAndMessages(null)
        recognizer?.let {
            it.cancel()
            it.destroy()
        }
        recognizer = null
        onStop()
    }

    private fun begin(delayMs: Long) {
        handler.removeCallbacksAndMessages(null)
        handler.postDelayed({ if (wanted) listen() }, delayMs)
    }

    private fun listen() {
        recognizer?.destroy()
        val id = ++session
        gotResults = false
        val r = SpeechRecognizer.createSpeechRecognizer(context)
        recognizer = r
        r.setRecognitionListener(object : RecognitionListener {
            fun current() = id == session

            override fun onReadyForSpeech(params: Bundle?) {
                if (!current()) return
                listening = true
                retries = 0
                status = "Listening… tap to stop"
            }
            override fun onBeginningOfSpeech() {}
            override fun onRmsChanged(rmsdB: Float) { if (current()) level = ((rmsdB + 2f) / 12f).coerceIn(0f, 1f) }
            override fun onBufferReceived(buffer: ByteArray?) {}
            override fun onEndOfSpeech() { if (current()) level = 0f }

            override fun onError(error: Int) {
                // Errors from an old session, or after results already came in, don't matter.
                if (!current() || gotResults) return
                listening = false
                level = 0f
                onStop()
                val quiet = error == SpeechRecognizer.ERROR_NO_MATCH || error == SpeechRecognizer.ERROR_SPEECH_TIMEOUT
                val hiccup = error == SpeechRecognizer.ERROR_CLIENT || error == SpeechRecognizer.ERROR_RECOGNIZER_BUSY ||
                    error == SpeechRecognizer.ERROR_SERVER_DISCONNECTED || error == SpeechRecognizer.ERROR_TOO_MANY_REQUESTS ||
                    error == SpeechRecognizer.ERROR_NETWORK_TIMEOUT || error == SpeechRecognizer.ERROR_SERVER
                val noLanguage = error == SpeechRecognizer.ERROR_LANGUAGE_NOT_SUPPORTED || error == SpeechRecognizer.ERROR_LANGUAGE_UNAVAILABLE
                when {
                    !wanted -> status = "Tap the mic to keep talking"
                    // Silence just means you paused: keep going.
                    quiet -> begin(150)
                    noLanguage && withLanguage -> {
                        withLanguage = false
                        begin(100)
                    }
                    hiccup && retries < 4 -> {
                        retries++
                        status = "Listening…"
                        begin(250L * retries)
                    }
                    else -> {
                        wanted = false
                        status = when (error) {
                            SpeechRecognizer.ERROR_NETWORK, SpeechRecognizer.ERROR_NETWORK_TIMEOUT -> "Speech service is offline. Tap the mic to retry."
                            SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS -> "Microphone permission is off."
                            SpeechRecognizer.ERROR_AUDIO -> "Couldn't use the microphone. Tap to retry."
                            else -> "Voice typing stopped. Tap the mic to try again."
                        }
                    }
                }
            }

            override fun onResults(results: Bundle?) {
                if (!current()) return
                gotResults = true
                listening = false
                level = 0f
                val text = results?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)?.firstOrNull()
                if (!text.isNullOrBlank()) {
                    val tidy = tidySpeech(text, sentenceStart())
                    heard = tidy
                    onFinal(tidy)
                } else {
                    onStop()
                }
                if (wanted) begin(100) else status = "Tap the mic to keep talking"
            }

            override fun onPartialResults(partialResults: Bundle?) {
                if (!current()) return
                partialResults?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)?.firstOrNull()
                    ?.takeIf { it.isNotBlank() }
                    ?.let {
                        val tidy = tidySpeech(it, sentenceStart())
                        heard = tidy
                        onPartial(tidy)
                    }
            }
            override fun onEvent(eventType: Int, params: Bundle?) {}
        })
        val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH)
            .putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            .putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
            .putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 1)
            .putExtra(RecognizerIntent.EXTRA_CALLING_PACKAGE, context.packageName)
            // Give longer pauses before deciding you're done, so a breath doesn't cut a sentence.
            .putExtra(RecognizerIntent.EXTRA_SPEECH_INPUT_COMPLETE_SILENCE_LENGTH_MILLIS, 2500L)
            .putExtra(RecognizerIntent.EXTRA_SPEECH_INPUT_POSSIBLY_COMPLETE_SILENCE_LENGTH_MILLIS, 2000L)
        if (withLanguage) intent.putExtra(RecognizerIntent.EXTRA_LANGUAGE, Locale.getDefault().toLanguageTag())
        if (Build.VERSION.SDK_INT >= 33) {
            // Let the service add punctuation and capitals itself where it can.
            intent.putExtra(RecognizerIntent.EXTRA_ENABLE_FORMATTING, RecognizerIntent.FORMATTING_OPTIMIZE_QUALITY)
        }
        runCatching { r.startListening(intent) }.onFailure {
            if (retries < 4) {
                retries++
                begin(300)
            }
        }
    }
}

@Composable
fun rememberVoiceSession(
    onPartial: (String) -> Unit,
    onFinal: (String) -> Unit,
    onStop: () -> Unit,
    sentenceStart: () -> Boolean = { true },
): VoiceSession {
    val context = LocalContext.current
    val session = remember { VoiceSession(context) }
    val partial by rememberUpdatedState(onPartial)
    val final by rememberUpdatedState(onFinal)
    val stop by rememberUpdatedState(onStop)
    val start by rememberUpdatedState(sentenceStart)
    session.onPartial = { partial(it) }
    session.onFinal = { final(it) }
    session.onStop = { stop() }
    session.sentenceStart = { start() }
    DisposableEffect(Unit) {
        if (hasMicPermission(context) && SpeechRecognizer.isRecognitionAvailable(context)) session.start()
        onDispose { session.release() }
    }
    return session
}

/** The mic button: a circle that blooms into a cookie as you speak. */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun MicButton(session: VoiceSession, size: Dp) {
    val colors = MaterialTheme.colorScheme
    val morph = remember { Morph(MaterialShapes.Circle, MaterialShapes.Cookie9Sided) }
    val listening = session.listening
    val shapeProgress by animateFloatAsState(if (listening) 0.35f + session.level * 0.65f else 0f, MaterialTheme.motionScheme.fastSpatialSpec(), label = "micShape")
    val spin = remember { Animatable(0f) }
    LaunchedEffect(listening) {
        while (listening) spin.animateTo(spin.value + 30f, tween(600, easing = LinearEasing))
    }
    Box(
        Modifier
            .size(size)
            .clip(MorphShape(morph, shapeProgress, spin.value))
            .frosted(if (listening) colors.primary else colors.primaryContainer, MorphShape(morph, shapeProgress, spin.value))
            .clickable { session.toggle() },
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            painterResource(if (session.wanted) R.drawable.ms_stop_fill else R.drawable.ms_mic),
            contentDescription = if (session.wanted) "Stop listening" else "Start listening",
            tint = if (listening) colors.onPrimary else colors.onPrimaryContainer,
            modifier = Modifier.size(size * 0.4f),
        )
    }
}

/**
 * Speech-to-text inside the keyboard, using the phone's speech recognition service. Words appear
 * in the text field as you say them, get finalized at each pause, and it keeps listening until you
 * tap the mic again. Say "period", "comma", "question mark" or "new line" for punctuation.
 */
@Composable
fun VoicePanel(
    onPartial: (String) -> Unit,
    onFinal: (String) -> Unit,
    onStop: () -> Unit,
    onDone: () -> Unit,
    onRequestPermission: () -> Unit,
    sentenceStart: () -> Boolean = { true },
) {
    val context = LocalContext.current
    if (!hasMicPermission(context)) {
        VoiceMessage("Voice typing needs the microphone", "It only listens while voice typing is open. $VoicePrivacy", "Allow microphone", onRequestPermission)
        return
    }
    if (!SpeechRecognizer.isRecognitionAvailable(context)) {
        VoiceMessage("No speech recognition on this phone", "Install or enable a voice typing service (like Google's) and try again.", "Close", onDone)
        return
    }
    val session = rememberVoiceSession(onPartial, onFinal, onStop, sentenceStart)
    Column(Modifier.fillMaxSize(), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
        Text(
            session.status,
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
            modifier = Modifier.padding(horizontal = 16.dp),
        )
        Spacer(Modifier.height(16.dp))
        MicButton(session, 88.dp)
        Spacer(Modifier.height(8.dp))
        Text(
            "Say \"period\", \"comma\" or \"new line\" for punctuation",
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        TextButton(onClick = onDone) { Text("Back to keyboard") }
    }
}

/** Shown before asking for the microphone. */
private const val VoicePrivacy = "Your phone's speech service gets the audio and may process it online."

/** Voice typing in just the toolbar: the keys stay where they are. */
@Composable
fun VoiceBar(
    onPartial: (String) -> Unit,
    onFinal: (String) -> Unit,
    onStop: () -> Unit,
    onDone: () -> Unit,
    onRequestPermission: () -> Unit,
    sentenceStart: () -> Boolean = { true },
) {
    val context = LocalContext.current
    val colors = MaterialTheme.colorScheme
    Row(Modifier.fillMaxWidth().height(46.dp).padding(horizontal = 6.dp), verticalAlignment = Alignment.CenterVertically) {
        IconButton(onClick = onDone, modifier = Modifier.size(36.dp)) {
            Icon(painterResource(R.drawable.ms_close), "Close voice typing", Modifier.size(20.dp))
        }
        when {
            !hasMicPermission(context) -> {
                Column(Modifier.weight(1f)) {
                    Text("Voice typing needs the microphone", style = MaterialTheme.typography.labelLarge, maxLines = 1)
                    Text(VoicePrivacy, style = MaterialTheme.typography.labelSmall, color = colors.onSurfaceVariant, maxLines = 2, overflow = TextOverflow.Ellipsis)
                }
                TextButton(onClick = onRequestPermission) { Text("Allow") }
            }
            !SpeechRecognizer.isRecognitionAvailable(context) -> {
                Text("No speech recognition on this phone", style = MaterialTheme.typography.labelLarge, modifier = Modifier.weight(1f))
            }
            else -> {
                val session = rememberVoiceSession(onPartial, onFinal, onStop, sentenceStart)
                MicButton(session, 36.dp)
                Spacer(Modifier.width(10.dp))
                Text(
                    if (session.listening && session.heard.isNotEmpty()) session.heard else session.status,
                    style = MaterialTheme.typography.labelLarge,
                    color = if (session.listening) colors.onSurface else colors.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.StartEllipsis,
                    modifier = Modifier.weight(1f),
                )
            }
        }
    }
}

@Composable
private fun VoiceMessage(title: String, body: String, action: String, onAction: () -> Unit) {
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
