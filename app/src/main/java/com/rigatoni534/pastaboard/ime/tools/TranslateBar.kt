@file:OptIn(ExperimentalMaterial3ExpressiveApi::class)

package com.rigatoni534.pastaboard.ime.tools

import com.rigatoni534.pastaboard.ime.frosted
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LoadingIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.rigatoni534.pastaboard.R
import com.rigatoni534.pastaboard.extras.Translation
import com.rigatoni534.pastaboard.settings.KeyboardSettings
import kotlinx.coroutines.delay

/**
 * Replaces the toolbar while translating: keep typing on the keys below, see the translation
 * live, then tap Replace. Runs fully on-device once the language model is downloaded.
 */
@Composable
fun TranslateBar(
    settings: KeyboardSettings,
    /** Changes whenever the text field changes, so the translation refreshes as you type. */
    textVersion: Int,
    readText: () -> String,
    onReplace: (original: String, translated: String) -> Unit,
    onOpenGoogleTranslate: () -> Unit,
    onClose: () -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    var reversed by remember { mutableStateOf(false) }
    val other = settings.translateLanguage
    val from = if (reversed) other else Translation.Home
    val to = if (reversed) Translation.Home else other
    var source by remember { mutableStateOf("") }
    var result by remember { mutableStateOf<String?>(null) }
    var problem by remember { mutableStateOf<String?>(null) }
    var busy by remember { mutableStateOf(false) }

    LaunchedEffect(textVersion) { source = readText() }
    LaunchedEffect(source, from, to, settings.translateEnabled) {
        if (!settings.translateEnabled) return@LaunchedEffect
        if (source.isBlank()) {
            result = null
            problem = null
            return@LaunchedEffect
        }
        delay(250) // wait for a pause in typing
        busy = true
        if (!runCatching { Translation.isDownloaded(other) }.getOrDefault(false)) {
            problem = "${Translation.displayName(other)} isn't downloaded yet. Get it in Settings → Extras."
            result = null
        } else {
            runCatching { Translation.translate(source, from, to) }
                .onSuccess { result = it; problem = null }
                .onFailure { problem = "Couldn't translate that." }
        }
        busy = false
    }

    Column(Modifier.fillMaxWidth().padding(horizontal = 6.dp, vertical = 4.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onClose, modifier = Modifier.size(36.dp)) {
                Icon(painterResource(R.drawable.ms_close), "Close translation", Modifier.size(20.dp))
            }
            if (settings.translateEnabled) {
                // Language pill; tap to swap direction.
                Row(
                    Modifier
                        .clip(CircleShape)
                        .frosted(colors.secondaryContainer)
                        .clickable { reversed = !reversed }
                        .padding(horizontal = 12.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(Translation.displayName(from), style = MaterialTheme.typography.labelLarge, color = colors.onSecondaryContainer)
                    Icon(painterResource(R.drawable.ms_swap_horiz), "Swap languages", Modifier.padding(horizontal = 6.dp).size(18.dp), tint = colors.onSecondaryContainer)
                    Text(Translation.displayName(to), style = MaterialTheme.typography.labelLarge, color = colors.onSecondaryContainer)
                }
                Spacer(Modifier.weight(1f))
                if (busy) LoadingIndicator(Modifier.size(28.dp))
                Spacer(Modifier.width(6.dp))
                Button(
                    onClick = { result?.let { onReplace(source, it) } },
                    enabled = result != null && !busy,
                ) { Text("Replace") }
            } else {
                Text(
                    "Turn on Translation in Settings → Extras",
                    style = MaterialTheme.typography.labelLarge,
                    color = colors.onSurfaceVariant,
                    modifier = Modifier.weight(1f).padding(start = 4.dp),
                )
                FilledTonalButton(onClick = onOpenGoogleTranslate) { Text("Google Translate") }
            }
        }
        if (settings.translateEnabled) {
            Text(
                text = problem ?: result ?: if (source.isBlank()) "Start typing to translate" else "…",
                style = if (result != null && problem == null) MaterialTheme.typography.titleMedium else MaterialTheme.typography.bodyMedium,
                color = when {
                    problem != null -> colors.error
                    result != null -> colors.onSurface
                    else -> colors.onSurfaceVariant
                },
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.fillMaxWidth().heightIn(min = 40.dp).padding(horizontal = 10.dp, vertical = 4.dp),
            )
        }
    }
}
