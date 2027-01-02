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
import androidx.compose.foundation.background
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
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
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.graphics.shapes.Morph
import com.rigatoni534.pastaboard.R
import com.rigatoni534.pastaboard.text.Autopunct
import com.rigatoni534.pastaboard.text.VoiceWords
import com.rigatoni534.pastaboard.ime.frosted
import com.rigatoni534.pastaboard.ui.MorphShape
import java.util.Locale

fun hasMicPermission(context: Context) =
    context.checkSelfPermission(Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED

/**
 * Spoken punctuation and tidying: "period" → ".", "comma" → ",", "new line", and a capital
 * after the end of a sentence.
 */
internal fun tidySpeech(raw: String, sentenceStart: Boolean, grammar: Boolean = true): String {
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
    if (!grammar) return t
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

/** What the voice settings say, handed to each session. */
data class VoiceOptions(
    val onDevice: Boolean = true,
    val censor: Boolean = false,
    val sounds: Boolean = true,
    val grammar: Boolean = true,
    /** Your taught words: what it hears to what you meant. */
    val words: List<Pair<String, String>> = emptyList(),
)

/** Apostrophes and a closing period, for a finished sentence. */
internal fun tidyGrammar(text: String): String {
    val fixed = Regex("[A-Za-z']+").replace(text) { Autopunct.fixWord(it.value) ?: it.value }
    val last = fixed.lastOrNull() ?: return fixed
    // Only real sentences get a period: a word or two is often a name or a search.
    return if (last.isLetterOrDigit() && fixed.trim().count { it == ' ' } >= 3) "$fixed." else fixed
}

private val SwearStems = listOf(
    "motherfuck", "fuck", "shit", "bitch", "asshole", "bastard", "cunt", "dick", "pussy", "cock", "whore",
)
private val SwearRegex = Regex("\\b(" + SwearStems.joinToString("|") + ")(\\w*)", RegexOption.IGNORE_CASE)

/** "f***" → "fuck": speech services mask these by first letter and length, so put them back. */
private val Unmasked = mapOf(
    "f3" to "fuck", "s3" to "shit", "b4" to "bitch", "a2" to "ass", "a6" to "asshole", "b6" to "bastard",
    "c3" to "cunt", "d3" to "dick", "p4" to "pussy", "w4" to "whore", "m9" to "motherfuck", "m10" to "motherfucker",
)
private val MaskedRegex = Regex("(?<![A-Za-z])([A-Za-z])(\\*{2,})([A-Za-z']*)")

/** Swear words as you said them (censor off), or masked like "f***" (censor on), whatever the engine did. */
internal fun filterSwears(text: String, censor: Boolean): String =
    if (censor) {
        SwearRegex.replace(text) { m -> val stem = m.groupValues[1]; stem.first() + "*".repeat(stem.length - 1) + m.groupValues[2] }
    } else {
        MaskedRegex.replace(text) { m ->
            val first = m.groupValues[1]
            val word = Unmasked[first.lowercase() + m.groupValues[2].length] ?: return@replace m.value
            val rest = word.drop(1).let { if (m.groupValues[3].isNotEmpty() && m.groupValues[3].all { it.isUpperCase() }) it.uppercase() else it }
            first + rest + m.groupValues[3]
        }
    }

/**
 * One voice typing session. Where the phone has an on-device speech model (Android 13+), it runs
 * one continuous segmented session: no restarting (and no restart beeps) between sentences.
 * Otherwise it uses the phone's speech service and starts again after each pause. Hiccups are
 * retried quietly, a long silence ends it, and it stops for good the moment the keyboard hides.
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
    internal var options = VoiceOptions()

    private val handler = Handler(Looper.getMainLooper())
    private var recognizer: SpeechRecognizer? = null
    private var recognizerOnDevice = false
    private var session = 0
    /** Hiccups in a row; past a few, it's a real problem worth saying. */
    private var retries = 0
    /** Restarts in a row with nothing heard; past this, it stops instead of looping forever. */
    private var quietRuns = 0
    private var withLanguage = true
    private var gotResults = false
    /** The on-device engine failed here (no model for the language, say): use the speech service. */
    private var onDeviceFailed = false
    /** Set once the keyboard hid or the panel closed: nothing may start again. */
    private var dead = false

    private val useOnDevice: Boolean
        get() = options.onDevice && !onDeviceFailed && Build.VERSION.SDK_INT >= 33 &&
            runCatching { SpeechRecognizer.isOnDeviceRecognitionAvailable(context) }.getOrDefault(false)

    fun toggle() {
        if (wanted) stop() else start()
    }

    fun start() {
        if (dead) return
        wanted = true
        retries = 0
        quietRuns = 0
        status = "Starting…"
        // Chime first, then listen, so the chime isn't heard as speech.
        if (options.sounds) VoiceChime.start(context)
        begin(if (options.sounds) 220 else 0)
    }

    fun stop() {
        if (!wanted) return
        wanted = false
        handler.removeCallbacksAndMessages(null)
        // Finishes the sentence you were saying; its result still arrives.
        recognizer?.stopListening()
        status = "Tap to talk"
        if (options.sounds) VoiceChime.stop(context)
    }

    /** The keyboard hid: stop dead, no sound, never restart. */
    fun halt() {
        val was = wanted || listening
        dead = true
        wanted = false
        listening = false
        level = 0f
        handler.removeCallbacksAndMessages(null)
        session++
        recognizer?.let {
            runCatching { it.cancel() }
            runCatching { it.destroy() }
        }
        recognizer = null
        if (was) onStop()
    }

    fun release() = halt()

    private fun begin(delayMs: Long) {
        handler.removeCallbacksAndMessages(null)
        handler.postDelayed({ if (wanted && !dead) listen() }, delayMs)
    }

    private fun quietOrStop(delayMs: Long) {
        // One quiet retry covers a slow start. More than that is the engine restarting over and over
        // (with its beeps) while nobody is talking.
        quietRuns++
        if (quietRuns > 1) {
            wanted = false
            status = "Paused"
            if (options.sounds) VoiceChime.stop(context)
        } else {
            begin(delayMs)
        }
    }

    private fun deliver(text: String?, final: Boolean) {
        if (text.isNullOrBlank()) return
        quietRuns = 0
        var tidy = tidySpeech(VoiceWords.fix(text, options.words), sentenceStart(), options.grammar)
        tidy = filterSwears(tidy, options.censor)
        if (final && options.grammar) tidy = tidyGrammar(tidy)
        heard = tidy
        if (final) onFinal(tidy) else onPartial(tidy)
    }

    private fun listen() {
        val onDevice = useOnDevice
        // Keep one recognizer for the whole session; only make a new one when the engine changes.
        val r = recognizer?.takeIf { recognizerOnDevice == onDevice } ?: run {
            recognizer?.let { runCatching { it.destroy() } }
            val made = if (onDevice && Build.VERSION.SDK_INT >= 31) SpeechRecognizer.createOnDeviceSpeechRecognizer(context)
            else SpeechRecognizer.createSpeechRecognizer(context)
            recognizerOnDevice = onDevice
            recognizer = made
            made
        }
        val id = ++session
        gotResults = false
        val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH)
            .putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            .putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
            .putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 1)
            .putExtra(RecognizerIntent.EXTRA_CALLING_PACKAGE, context.packageName)
            // Give longer pauses before deciding you're done, so a breath doesn't cut a sentence.
            .putExtra(RecognizerIntent.EXTRA_SPEECH_INPUT_COMPLETE_SILENCE_LENGTH_MILLIS, if (onDevice) 1500L else 2500L)
            .putExtra(RecognizerIntent.EXTRA_SPEECH_INPUT_POSSIBLY_COMPLETE_SILENCE_LENGTH_MILLIS, if (onDevice) 1200L else 2000L)
        if (withLanguage) intent.putExtra(RecognizerIntent.EXTRA_LANGUAGE, Locale.getDefault().toLanguageTag())
        if (Build.VERSION.SDK_INT >= 33) {
            // Let the service add punctuation and capitals itself where it can.
            if (options.grammar) intent.putExtra(RecognizerIntent.EXTRA_ENABLE_FORMATTING, RecognizerIntent.FORMATTING_OPTIMIZE_QUALITY)
            // Your words, so the engine is more likely to hear them.
            if (options.words.isNotEmpty()) {
                intent.putStringArrayListExtra(RecognizerIntent.EXTRA_BIASING_STRINGS, ArrayList(options.words.map { it.second }.distinct()))
            }
            intent.putExtra(RecognizerIntent.EXTRA_MASK_OFFENSIVE_WORDS, options.censor)
            if (onDevice) {
                // One long session cut into sentences at each pause, instead of a restart per sentence.
                intent.putExtra(RecognizerIntent.EXTRA_SEGMENTED_SESSION, RecognizerIntent.EXTRA_SPEECH_INPUT_COMPLETE_SILENCE_LENGTH_MILLIS)
            }
        }
        r.setRecognitionListener(object : RecognitionListener {
            fun current() = id == session && !dead

            override fun onReadyForSpeech(params: Bundle?) {
                if (!current()) return
                listening = true
                retries = 0
                status = "Listening…"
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
                    !wanted -> status = "Tap to talk"
                    // Silence just means you paused: keep going (for a while).
                    quiet -> quietOrStop(150)
                    // No on-device model for this language: fetch it for next time, use the speech service now.
                    noLanguage && recognizerOnDevice -> {
                        if (Build.VERSION.SDK_INT >= 33) runCatching { r.triggerModelDownload(intent) }
                        onDeviceFailed = true
                        begin(100)
                    }
                    noLanguage && withLanguage -> {
                        withLanguage = false
                        begin(100)
                    }
                    // The on-device engine keeps hiccuping: the speech service it is.
                    hiccup && recognizerOnDevice && retries >= 2 -> {
                        onDeviceFailed = true
                        retries = 0
                        begin(200)
                    }
                    hiccup && retries < 6 -> {
                        retries++
                        status = "Listening…"
                        begin(250L * retries)
                    }
                    else -> {
                        wanted = false
                        status = when (error) {
                            SpeechRecognizer.ERROR_NETWORK, SpeechRecognizer.ERROR_NETWORK_TIMEOUT -> "Offline. Tap to retry"
                            SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS -> "Microphone permission is off."
                            SpeechRecognizer.ERROR_AUDIO -> "Couldn't use the microphone. Tap to retry."
                            else -> "Stopped. Tap to retry"
                        }
                        if (options.sounds) VoiceChime.stop(context)
                    }
                }
            }

            override fun onResults(results: Bundle?) {
                if (!current()) return
                gotResults = true
                listening = false
                level = 0f
                val text = results?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)?.firstOrNull()
                if (text.isNullOrBlank()) onStop() else deliver(text, final = true)
                if (!wanted) status = "Tap to talk"
                else if (text.isNullOrBlank()) quietOrStop(100) else begin(100)
            }

            // Segmented sessions: each sentence arrives here while the session keeps listening.
            override fun onSegmentResults(segmentResults: Bundle) {
                if (!current()) return
                val text = segmentResults.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)?.firstOrNull()
                if (text.isNullOrBlank()) quietRuns++ else deliver(text, final = true)
            }

            override fun onEndOfSegmentedSession() {
                if (!current()) return
                gotResults = true
                listening = false
                level = 0f
                onStop()
                if (wanted) quietOrStop(100) else status = "Tap to talk"
            }

            override fun onPartialResults(partialResults: Bundle?) {
                if (!current()) return
                deliver(partialResults?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)?.firstOrNull(), final = false)
            }
            override fun onEvent(eventType: Int, params: Bundle?) {}
        })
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
    options: VoiceOptions = VoiceOptions(),
    onHidden: () -> Unit = {},
): VoiceSession {
    val context = LocalContext.current
    val session = remember { VoiceSession(context) }
    val partial by rememberUpdatedState(onPartial)
    val final by rememberUpdatedState(onFinal)
    val stop by rememberUpdatedState(onStop)
    val start by rememberUpdatedState(sentenceStart)
    val hidden by rememberUpdatedState(onHidden)
    session.onPartial = { partial(it) }
    session.onFinal = { final(it) }
    session.onStop = { stop() }
    session.sentenceStart = { start() }
    session.options = options
    val owner = androidx.compose.ui.platform.LocalLifecycleOwner.current
    DisposableEffect(owner) {
        // The keyboard stays composed while hidden: stop listening the moment it goes away.
        val observer = androidx.lifecycle.LifecycleEventObserver { _, event ->
            if (event == androidx.lifecycle.Lifecycle.Event.ON_PAUSE) {
                session.halt()
                hidden()
            }
        }
        owner.lifecycle.addObserver(observer)
        val visible = owner.lifecycle.currentState.isAtLeast(androidx.lifecycle.Lifecycle.State.RESUMED)
        if (visible && hasMicPermission(context) && SpeechRecognizer.isRecognitionAvailable(context)) session.start()
        onDispose {
            owner.lifecycle.removeObserver(observer)
            session.release()
        }
    }
    return session
}

/**
 * Voice typing's sounds: soft, round two-note chimes (up to start, down to stop), made on the spot
 * from sine waves with a gentle fade, like the quiet system sounds on recent Pixels.
 */
internal object VoiceChime {
    private const val RATE = 48_000
    private val up by lazy { chime(listOf(659.25 to 0.0, 987.77 to 0.075), 0.16) }
    private val down by lazy { chime(listOf(987.77 to 0.0, 659.25 to 0.075), 0.13) }

    fun start(context: Context) = play(up)
    fun stop(context: Context) = play(down)

    private fun chime(notes: List<Pair<Double, Double>>, peak: Double): ShortArray {
        val length = 0.42
        val out = DoubleArray((RATE * length).toInt())
        for ((freq, at) in notes) {
            val from = (at * RATE).toInt()
            for (i in from until out.size) {
                val t = (i - from) / RATE.toDouble()
                val attack = (t / 0.012).coerceAtMost(1.0)
                val env = attack * kotlin.math.exp(-t / 0.085)
                // A pure tone with a whisper of its octave: round, not beepy.
                val wave = kotlin.math.sin(2 * Math.PI * freq * t) + 0.12 * kotlin.math.sin(4 * Math.PI * freq * t)
                out[i] += wave * env
            }
        }
        val fadeOut = (RATE * 0.04).toInt()
        return ShortArray(out.size) { i ->
            val tail = if (i > out.size - fadeOut) (out.size - i) / fadeOut.toDouble() else 1.0
            (out[i] * peak * tail * Short.MAX_VALUE).toInt().coerceIn(-32767, 32767).toShort()
        }
    }

    private fun play(samples: ShortArray) {
        Thread {
            runCatching {
                val track = android.media.AudioTrack.Builder()
                    .setAudioAttributes(
                        android.media.AudioAttributes.Builder()
                            .setUsage(android.media.AudioAttributes.USAGE_ASSISTANCE_SONIFICATION)
                            .setContentType(android.media.AudioAttributes.CONTENT_TYPE_SONIFICATION)
                            .build(),
                    )
                    .setAudioFormat(
                        android.media.AudioFormat.Builder()
                            .setEncoding(android.media.AudioFormat.ENCODING_PCM_16BIT)
                            .setSampleRate(RATE)
                            .setChannelMask(android.media.AudioFormat.CHANNEL_OUT_MONO)
                            .build(),
                    )
                    .setTransferMode(android.media.AudioTrack.MODE_STATIC)
                    .setBufferSizeInBytes(samples.size * 2)
                    .build()
                track.write(samples, 0, samples.size)
                track.play()
                Thread.sleep(samples.size * 1000L / RATE + 60)
                track.release()
            }
        }.start()
    }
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
            // Solid while listening, so the stop icon can be seen over glass and pictures.
            .then(if (listening) Modifier.background(colors.primary) else Modifier.frosted(colors.primaryContainer, MorphShape(morph, shapeProgress, spin.value)))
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

/** Why voice typing can't run here, or null when it can. */
private fun voiceProblem(context: Context): String? = when {
    !hasMicPermission(context) -> "Voice typing needs the microphone"
    !SpeechRecognizer.isRecognitionAvailable(context) -> "No speech recognition on this phone"
    else -> null
}

/** Bouncing pills that follow your voice. */
@Composable
private fun VoiceWave(session: VoiceSession, modifier: Modifier, tall: Dp) {
    val color = MaterialTheme.colorScheme.primary
    val spec = MaterialTheme.motionScheme.fastSpatialSpec<Float>()
    Row(modifier.height(tall), horizontalArrangement = Arrangement.spacedBy(3.dp, Alignment.CenterHorizontally), verticalAlignment = Alignment.CenterVertically) {
        for (weight in listOf(0.45f, 0.75f, 1f, 0.6f, 0.9f, 0.5f)) {
            val h by animateFloatAsState(if (session.listening) 0.2f + session.level * weight * 0.8f else 0.12f, spec, label = "wave")
            Box(Modifier.width(5.dp).height(tall * h.coerceIn(0.08f, 1f)).clip(CircleShape).background(color))
        }
    }
}

/** What's being heard, or what the mic is doing. */
@Composable
private fun VoiceStatus(session: VoiceSession, modifier: Modifier) {
    val colors = MaterialTheme.colorScheme
    Text(
        if (session.listening && session.heard.isNotEmpty()) session.heard else session.status,
        style = MaterialTheme.typography.labelLarge,
        color = if (session.listening) colors.onSurface else colors.onSurfaceVariant,
        maxLines = 1,
        // What you say keeps its newest words; a message keeps its start.
        overflow = if (session.listening && session.heard.isNotEmpty()) TextOverflow.StartEllipsis else TextOverflow.Ellipsis,
        modifier = modifier,
    )
}

/**
 * Voice typing in the toolbar: the keys stay where they are. Words appear in the text field as you
 * say them. The down arrow swaps the keys for [VoiceMini]. [session] is null when it can't run.
 */
@Composable
fun VoiceBar(session: VoiceSession?, onShrink: () -> Unit, onDone: () -> Unit, onRequestPermission: () -> Unit) {
    val context = LocalContext.current
    Row(Modifier.fillMaxWidth().height(46.dp).padding(horizontal = 2.dp), verticalAlignment = Alignment.CenterVertically) {
        IconButton(onClick = onDone, modifier = Modifier.size(36.dp)) {
            Icon(painterResource(R.drawable.ms_close), "Close voice typing", Modifier.size(20.dp))
        }
        if (session == null) {
            Text(voiceProblem(context).orEmpty(), style = MaterialTheme.typography.labelLarge, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
            if (!hasMicPermission(context)) TextButton(onClick = onRequestPermission) { Text("Allow") }
        } else {
            MicButton(session, 38.dp)
            Spacer(Modifier.width(8.dp))
            VoiceWave(session, Modifier.width(45.dp), 24.dp)
            Spacer(Modifier.width(8.dp))
            VoiceStatus(session, Modifier.weight(1f))
            IconButton(onClick = onShrink, modifier = Modifier.size(36.dp)) {
                Icon(painterResource(R.drawable.ms_keyboard_arrow_down), "Hide the keys", Modifier.size(22.dp))
            }
        }
    }
}

/** The whole keyboard shrunk down to voice typing. */
@Composable
fun VoiceMini(session: VoiceSession, onExpand: () -> Unit, onBackspace: () -> Unit, onDone: () -> Unit) {
    Column(Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        VoiceStatus(session, Modifier.padding(horizontal = 8.dp))
        Spacer(Modifier.height(6.dp))
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onDone) { Icon(painterResource(R.drawable.ms_close), "Close voice typing") }
            IconButton(onClick = onExpand) { Icon(painterResource(R.drawable.ms_keyboard), "Show the keys") }
            VoiceWave(session, Modifier.weight(1f), 40.dp)
            MicButton(session, 64.dp)
            VoiceWave(session, Modifier.weight(1f), 40.dp)
            Spacer(Modifier.width(48.dp))
            IconButton(onClick = onBackspace) { Icon(painterResource(R.drawable.ms_backspace), "Backspace") }
        }
    }
}
