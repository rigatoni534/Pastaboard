@file:OptIn(ExperimentalMaterial3ExpressiveApi::class)

package com.rigatoni534.pastaboard.update

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.compose.foundation.background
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearWavyProgressIndicator
import androidx.compose.material3.LoadingIndicator
import androidx.compose.material3.MaterialShapes
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.toShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import com.rigatoni534.pastaboard.R
import kotlinx.coroutines.launch

/** Shown once after the app updates: what's new in this version. */
@Composable
fun WhatsNewDialog(note: ReleaseNote, onDismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        icon = {
            Box(
                Modifier.size(64.dp).clip(MaterialShapes.Cookie9Sided.toShape()).background(MaterialTheme.colorScheme.primaryContainer),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    painterResource(R.drawable.ms_celebration_fill),
                    null,
                    tint = MaterialTheme.colorScheme.onPrimaryContainer,
                    modifier = Modifier.size(32.dp),
                )
            }
        },
        title = { Text("What's new in ${note.version}", style = MaterialTheme.typography.headlineSmallEmphasized) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(note.title, style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.primary)
                note.highlights.forEach { line ->
                    Row {
                        Box(
                            Modifier.padding(top = 7.dp).size(6.dp).clip(MaterialShapes.Cookie4Sided.toShape())
                                .background(MaterialTheme.colorScheme.primary),
                        )
                        Spacer(Modifier.width(10.dp))
                        Text(line, style = MaterialTheme.typography.bodyMedium)
                    }
                }
            }
        },
        confirmButton = { Button(onClick = onDismiss) { Text("Let's go") } },
    )
}

private sealed interface UpdateState {
    data object Idle : UpdateState
    data object Checking : UpdateState
    data object UpToDate : UpdateState
    data class Available(val release: Release) : UpdateState
    data class Downloading(val release: Release) : UpdateState
    data class Failed(val message: String) : UpdateState
}

/** More → Updates: check GitHub for a newer release and install it in a couple of taps. */
@Composable
fun UpdateCard(appVersion: String) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var state by remember { mutableStateOf<UpdateState>(UpdateState.Idle) }
    var progress by remember { mutableFloatStateOf(0f) }

    fun check() {
        state = UpdateState.Checking
        scope.launch {
            state = runCatching { Updater.latest() }.fold(
                onSuccess = { r -> if (r != null && Updater.isNewer(r, appVersion)) UpdateState.Available(r) else UpdateState.UpToDate },
                onFailure = { UpdateState.Failed("Couldn't reach GitHub. Check your connection.") },
            )
        }
    }

    fun install(release: Release) {
        if (release.apkUrl == null) {
            openPage(context, release.pageUrl)
            return
        }
        if (!Updater.canInstall(context)) {
            Toast.makeText(context, "Allow Pastaboard to install updates, then tap Update again", Toast.LENGTH_LONG).show()
            Updater.openInstallPermission(context)
            return
        }
        state = UpdateState.Downloading(release)
        progress = 0f
        scope.launch {
            runCatching { Updater.download(context, release) { progress = it } }
                .onSuccess { apk ->
                    runCatching { Updater.install(context, apk) }
                        .onFailure { state = UpdateState.Failed("Couldn't start the installer: ${it.message}") }
                    state = UpdateState.Available(release)
                }
                .onFailure { state = UpdateState.Failed("Download failed: ${it.message}") }
        }
    }

    Surface(shape = RoundedCornerShape(24.dp), color = MaterialTheme.colorScheme.surfaceContainer, modifier = Modifier.fillMaxWidth()) {
        Column(Modifier.padding(20.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(painterResource(R.drawable.ms_download), null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(22.dp))
                Spacer(Modifier.width(12.dp))
                Column(Modifier.weight(1f)) {
                    Text("Updates", style = MaterialTheme.typography.titleMedium)
                    Text(
                        when (val s = state) {
                            UpdateState.Idle -> "You're on $appVersion"
                            UpdateState.Checking -> "Checking GitHub…"
                            UpdateState.UpToDate -> "You're up to date ($appVersion)"
                            is UpdateState.Available -> "Version ${s.release.version} is available"
                            is UpdateState.Downloading -> "Downloading ${s.release.version}… ${(progress * 100).toInt()}%"
                            is UpdateState.Failed -> s.message
                        },
                        style = MaterialTheme.typography.bodyMedium,
                        color = if (state is UpdateState.Failed) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                if (state == UpdateState.Checking) LoadingIndicator(Modifier.size(32.dp))
            }
            when (val s = state) {
                is UpdateState.Downloading -> {
                    Spacer(Modifier.height(12.dp))
                    LinearWavyProgressIndicator(progress = { progress }, modifier = Modifier.fillMaxWidth())
                }
                is UpdateState.Available -> {
                    if (s.release.notes.isNotBlank()) {
                        Text(
                            s.release.notes.lines().filter { it.isNotBlank() }.take(4).joinToString("\n"),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 4,
                            modifier = Modifier.padding(top = 10.dp),
                        )
                    }
                    Row(Modifier.padding(top = 12.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(onClick = { install(s.release) }) { Text("Update to ${s.release.version}") }
                        TextButton(onClick = { openPage(context, s.release.pageUrl) }) { Text("Release notes") }
                    }
                }
                else -> Row(Modifier.padding(top = 12.dp)) {
                    FilledTonalButton(onClick = ::check, enabled = state != UpdateState.Checking) { Text("Check for updates") }
                }
            }
        }
    }
}

private fun openPage(context: Context, url: String) {
    runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
}
