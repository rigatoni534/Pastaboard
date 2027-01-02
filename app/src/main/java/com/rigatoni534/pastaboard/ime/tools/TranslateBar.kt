@file:OptIn(ExperimentalMaterial3ExpressiveApi::class)

package com.rigatoni534.pastaboard.ime.tools

import androidx.compose.ui.draw.rotate
import androidx.compose.animation.core.animateFloatAsState
import com.rigatoni534.pastaboard.ime.frosted
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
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
import androidx.compose.runtime.rememberUpdatedState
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
 * Replaces the toolbar while translating, at the same height. The keys type into the little
 * box here, and the translation is typed into the app as you go. Enter keeps it and starts fresh.
 */
@Composable
fun TranslateBar(
    settings: KeyboardSettings,
    /** What the user has typed into the translation box. */
    source: String,
    /** Called with the latest translation, which is shown live in the text field. */
    onResult: (String) -> Unit,
    onOpenGoogleTranslate: () -> Unit,
    onClose: () -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    var reversed by remember { mutableStateOf(false) }
    val other = settings.translateLanguage
    val from = if (reversed) other else Translation.Home
    val to = if (reversed) Translation.Home else other
    var problem by remember { mutableStateOf<String?>(null) }
    var busy by remember { mutableStateOf(false) }
    // The arrows flip over when the languages swap.
    val turn by animateFloatAsState(if (reversed) 180f else 0f, MaterialTheme.motionScheme.defaultSpatialSpec(), label = "swap")
    val latestResult by rememberUpdatedState(onResult)

    LaunchedEffect(source, from, to, settings.translateEnabled) {
        if (!settings.translateEnabled) return@LaunchedEffect
        if (source.isBlank()) {
            problem = null
            latestResult("")
            return@LaunchedEffect
        }
        delay(180) // wait for a tiny pause in typing
        busy = true
        if (!runCatching { Translation.isDownloaded(other) }.getOrDefault(false)) {
            problem = "${Translation.displayName(other)} isn't downloaded. Settings → Extras."
        } else {
            runCatching { Translation.translate(source, from, to) }
                .onSuccess {
                    problem = null
                    // Keep the trailing space so the next word doesn't glue on.
                    latestResult(if (source.endsWith(" ")) it.trimEnd() + " " else it)
                }
                .onFailure { problem = "Couldn't translate that." }
        }
        busy = false
    }

    Row(
        Modifier.fillMaxWidth().height(ToolbarHeight).padding(horizontal = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        IconButton(onClick = onClose, modifier = Modifier.size(36.dp)) {
            Icon(painterResource(R.drawable.ms_close), "Close translation", Modifier.size(20.dp))
        }
        if (settings.translateEnabled) {
            // Language pill; tap to swap direction.
            Row(
                Modifier
                    .clip(CircleShape)
                    .frosted(colors.primaryContainer, CircleShape)
                    .clickable { reversed = !reversed }
                    .padding(horizontal = 10.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(Translation.shortName(from), style = MaterialTheme.typography.labelLarge, color = colors.onPrimaryContainer)
                Icon(painterResource(R.drawable.ms_swap_horiz), "Swap languages", Modifier.padding(horizontal = 4.dp).size(18.dp).rotate(turn), tint = colors.onPrimaryContainer)
                Text(Translation.shortName(to), style = MaterialTheme.typography.labelLarge, color = colors.onPrimaryContainer)
            }
            Spacer(Modifier.width(6.dp))
            // The translation box: what you type on the keys lands here.
            Row(
                Modifier
                    .weight(1f)
                    .height(36.dp)
                    .clip(CircleShape)
                    .frosted(colors.surfaceContainerHighest, CircleShape)
                    .padding(horizontal = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                val hint = source.isEmpty()
                Text(
                    text = problem ?: if (hint) "Type in ${Translation.displayName(from)}…" else source,
                    style = MaterialTheme.typography.bodyMedium,
                    color = when {
                        problem != null -> colors.error
                        hint -> colors.onSurfaceVariant
                        else -> colors.onSurface
                    },
                    maxLines = 1,
                    overflow = TextOverflow.StartEllipsis,
                    modifier = Modifier.weight(8f, fill = false),
                )
                if (problem == null) Box(Modifier.padding(start = 1.dp).width(2.dp).height(18.dp).background(colors.primary))
                Spacer(Modifier.weight(1f))
                if (busy) LoadingIndicator(Modifier.size(24.dp))
            }
            Spacer(Modifier.width(4.dp))
        } else {
            Text(
                "Turn on Translation in Settings → Extras",
                style = MaterialTheme.typography.labelLarge,
                color = colors.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f).padding(start = 4.dp),
            )
            FilledTonalButton(onClick = onOpenGoogleTranslate) { Text("Google Translate") }
        }
    }
}
