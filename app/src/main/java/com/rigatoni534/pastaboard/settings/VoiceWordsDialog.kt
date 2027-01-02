package com.rigatoni534.pastaboard.settings

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Bundle
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import com.rigatoni534.pastaboard.R
import com.rigatoni534.pastaboard.text.VoiceWords
import com.rigatoni534.pastaboard.ui.glass.AlertDialog

/** Listens once and hands back what the phone's speech engine wrote. */
private class OneShot(private val context: Context) {
    private var recognizer: SpeechRecognizer? = null

    fun listen(onHeard: (String?) -> Unit) {
        stop()
        val r = SpeechRecognizer.createSpeechRecognizer(context)
        recognizer = r
        r.setRecognitionListener(object : RecognitionListener {
            override fun onResults(results: Bundle?) =
                onHeard(results?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)?.firstOrNull())
            override fun onError(error: Int) = onHeard(null)
            override fun onReadyForSpeech(params: Bundle?) {}
            override fun onBeginningOfSpeech() {}
            override fun onRmsChanged(rmsdB: Float) {}
            override fun onBufferReceived(buffer: ByteArray?) {}
            override fun onEndOfSpeech() {}
            override fun onPartialResults(partialResults: Bundle?) {}
            override fun onEvent(eventType: Int, params: Bundle?) {}
        })
        r.startListening(
            Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH)
                .putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                .putExtra(RecognizerIntent.EXTRA_CALLING_PACKAGE, context.packageName),
        )
    }

    fun stop() {
        recognizer?.destroy()
        recognizer = null
    }
}

/** Teach voice typing the words it gets wrong: write the word, then say it a few times. */
@Composable
internal fun VoiceWordsDialog(onDismiss: () -> Unit) {
    val context = LocalContext.current
    val store = remember { VoiceWords.get(context) }
    val mic = remember { OneShot(context) }
    DisposableEffect(Unit) { onDispose { mic.stop() } }
    var word by remember { mutableStateOf("") }
    var message by remember { mutableStateOf("") }
    var words by remember { mutableStateOf(store.all()) }
    val permission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {}

    fun train() {
        val right = word.trim()
        if (context.checkSelfPermission(Manifest.permission.RECORD_AUDIO) != PackageManager.PERMISSION_GRANTED) {
            permission.launch(Manifest.permission.RECORD_AUDIO)
            return
        }
        if (!SpeechRecognizer.isRecognitionAvailable(context)) {
            message = "No speech recognition on this phone"
            return
        }
        message = "Say \"$right\" now…"
        mic.listen { heard ->
            if (heard.isNullOrBlank()) {
                message = "Didn't catch that. Try again."
            } else {
                store.add(heard, right)
                words = store.all()
                message = if (heard.equals(right, ignoreCase = true)) "It heard it right. Added as a hint."
                else "It heard \"$heard\". From now on that becomes \"$right\"."
            }
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        confirmButton = { TextButton(onClick = onDismiss) { Text("Done") } },
        title = { Text("Words it gets wrong") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(word, { word = it; message = "" }, label = { Text("The right word") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                FilledTonalButton(onClick = ::train, enabled = word.isNotBlank()) { Text("Say it") }
                if (message.isNotEmpty()) Text(message, style = MaterialTheme.typography.bodySmall)
                Column(Modifier.heightIn(max = 220.dp).verticalScroll(rememberScrollState())) {
                    words.forEach { (heard, right) ->
                        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                if (heard.equals(right, ignoreCase = true)) right else "$heard → $right",
                                style = MaterialTheme.typography.bodyMedium,
                                modifier = Modifier.weight(1f),
                            )
                            IconButton(onClick = { store.remove(heard); words = store.all() }) {
                                Icon(painterResource(R.drawable.ms_close), "Forget $right")
                            }
                        }
                    }
                }
            }
        },
    )
}
