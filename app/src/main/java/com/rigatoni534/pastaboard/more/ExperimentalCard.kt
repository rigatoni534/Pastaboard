@file:OptIn(ExperimentalMaterial3ExpressiveApi::class)

package com.rigatoni534.pastaboard.more

import com.rigatoni534.pastaboard.ui.theme.accentCard
import com.rigatoni534.pastaboard.ui.theme.onAccentCard
import android.app.Activity
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import com.rigatoni534.pastaboard.ui.glass.AlertDialog
import com.rigatoni534.pastaboard.ui.glass.Button
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import com.rigatoni534.pastaboard.ui.glass.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearWavyProgressIndicator
import androidx.compose.material3.MaterialShapes
import androidx.compose.material3.MaterialTheme
import com.rigatoni534.pastaboard.ui.glass.Surface
import androidx.compose.material3.Text
import com.rigatoni534.pastaboard.ui.glass.TextButton
import androidx.compose.material3.toShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.material3.LocalContentColor
import androidx.compose.runtime.getValue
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
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import com.rigatoni534.pastaboard.R
import com.rigatoni534.pastaboard.transfer.DataTransfer
import com.rigatoni534.pastaboard.update.Updater
import kotlinx.coroutines.launch

/**
 * More → Pastaboard Experimental. In stable Pastaboard: download the Experimental app (a separate
 * app with new features first), then copy your data over to it. In Experimental: which build you're
 * on, and copying your data back to stable Pastaboard.
 */
@OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)
@Composable
fun ExperimentalCard(
    /** When set, this is the app's own card at the top of More: shown under the Experimental buttons. */
    about: (@Composable () -> Unit)? = null,
) {
    val context = LocalContext.current
    val inExperimental = DataTransfer.isExperimentalApp(context)
    val other = DataTransfer.otherApp(context)
    val otherName = if (inExperimental) "Pastaboard" else "Pastaboard Experimental"
    val scope = rememberCoroutineScope()
    var installed by remember { mutableStateOf(DataTransfer.isInstalled(context, other)) }
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) { installed = DataTransfer.isInstalled(context, other) }
    val version = remember { runCatching { context.packageManager.getPackageInfo(context.packageName, 0).versionName }.getOrNull() ?: "" }
    var progress by remember { mutableStateOf<Float?>(null) }
    var status by remember { mutableStateOf<String?>(null) }
    var copying by remember { mutableStateOf(false) }
    var confirmCopy by remember { mutableStateOf(false) }

    val importer = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
        copying = false
        when (result.resultCode) {
            Activity.RESULT_OK -> status = "Your data is in $otherName now"
            Activity.RESULT_FIRST_USER -> status = "Couldn't copy: ${result.data?.getStringExtra("error") ?: "something went wrong"}"
            else -> Unit
        }
    }

    fun download() {
        if (inExperimental) {
            // Stable Pastaboard: its newest full release.
            runCatching {
                context.startActivity(
                    android.content.Intent(android.content.Intent.ACTION_VIEW, android.net.Uri.parse("https://github.com/rigatoni534/Pastaboard/releases/latest"))
                        .addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK),
                )
            }
            return
        }
        if (!Updater.canInstall(context)) {
            Toast.makeText(context, "Allow Pastaboard to install apps, then tap Download again", Toast.LENGTH_LONG).show()
            Updater.openInstallPermission(context)
            return
        }
        status = null
        progress = 0f
        scope.launch {
            runCatching {
                val release = Updater.latestExperimental() ?: error("There's no Experimental build yet")
                val apk = Updater.download(context, release) { p -> scope.launch { progress = p } }
                Updater.install(context, apk, DataTransfer.ExperimentalPackage)
            }.onFailure { status = it.message ?: "Download failed" }
            progress = null
        }
    }

    fun copy() {
        copying = true
        status = null
        scope.launch {
            runCatching { importer.launch(DataTransfer.exportIntent(context)) }
                .onFailure {
                    copying = false
                    status = "Couldn't copy: ${it.message}"
                }
        }
    }

    val colors = MaterialTheme.colorScheme
    val cardColor = colors.accentCard
    val onCard = colors.onAccentCard
    Surface(shape = RoundedCornerShape(24.dp), color = cardColor, modifier = Modifier.fillMaxWidth()) {
        Column(Modifier.padding(20.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    Modifier.size(44.dp).clip(MaterialShapes.Cookie9Sided.toShape()).background(colors.tertiary),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(painterResource(R.drawable.ms_science_fill), null, tint = colors.onTertiary, modifier = Modifier.size(24.dp))
                }
                Spacer(Modifier.width(14.dp))
                Column(Modifier.weight(1f)) {
                    Text("Pastaboard Experimental", style = MaterialTheme.typography.titleMedium, color = onCard)
                    Text(
                        when {
                            inExperimental && installed ->
                                "You're on Experimental $version, where new features land first. Copy your data back to Pastaboard any time."
                            inExperimental -> "You're on Experimental $version, where new features land first. Pastaboard itself isn't installed."
                            installed -> "Installed. Copy your settings and learned typing over to it."
                            else -> "Try new features before they're ready. It's a separate app, so this one stays as it is."
                        },
                        style = MaterialTheme.typography.bodyMedium,
                        color = onCard,
                    )
                }
            }
            progress?.let {
                Spacer(Modifier.height(12.dp))
                LinearWavyProgressIndicator(progress = { it }, modifier = Modifier.fillMaxWidth())
            }
            status?.let {
                Text(it, style = MaterialTheme.typography.bodySmall, color = onCard, modifier = Modifier.padding(top = 10.dp))
            }
            // Wraps onto a second line when both buttons don't fit, instead of squashing "Open Pastaboard".
            FlowRow(
                Modifier.padding(top = 12.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                if (installed) {
                    Button(onClick = { confirmCopy = true }, enabled = !copying) {
                        Text(if (copying) "Copying…" else if (inExperimental) "Copy my data to Pastaboard" else "Copy my data", maxLines = 1, softWrap = false)
                    }
                    FilledTonalButton(onClick = {
                        context.packageManager.getLaunchIntentForPackage(other)?.let(context::startActivity)
                    }) { Text(if (inExperimental) "Open Pastaboard" else "Open", maxLines = 1, softWrap = false) }
                } else {
                    Button(onClick = ::download, enabled = progress == null) {
                        Text(progress?.let { "Downloading… ${(it * 100).toInt()}%" } ?: if (inExperimental) "Get Pastaboard" else "Download")
                    }
                }
            }
            if (about != null) {
                Spacer(Modifier.height(4.dp))
                CompositionLocalProvider(LocalContentColor provides onCard) { about() }
            }
        }
    }

    if (confirmCopy) {
        AlertDialog(
            onDismissRequest = { confirmCopy = false },
            title = { Text(if (inExperimental) "Copy your data to Pastaboard?" else "Copy your data to Experimental?") },
            text = {
                Text(
                    "Your settings, themes, background, learned words and touch data, stats, clipboard history and modules " +
                        "are copied to $otherName, replacing what it has. Nothing changes here.",
                )
            },
            confirmButton = {
                Button(onClick = {
                    confirmCopy = false
                    copy()
                }) { Text("Copy") }
            },
            dismissButton = { TextButton(onClick = { confirmCopy = false }) { Text("Cancel") } },
        )
    }
}
