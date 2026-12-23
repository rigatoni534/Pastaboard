package com.rigatoni534.pastaboard.more

import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import com.rigatoni534.pastaboard.ui.glass.AlertDialog
import com.rigatoni534.pastaboard.ui.glass.Checkbox
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import com.rigatoni534.pastaboard.ui.glass.TextButton
import androidx.compose.runtime.Composable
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
import com.rigatoni534.pastaboard.R
import com.rigatoni534.pastaboard.settings.Group
import com.rigatoni534.pastaboard.settings.GroupPosition
import com.rigatoni534.pastaboard.settings.SettingSubtitle
import com.rigatoni534.pastaboard.settings.SettingTitle
import com.rigatoni534.pastaboard.transfer.BoardFile
import com.rigatoni534.pastaboard.transfer.BoardInfo
import com.rigatoni534.pastaboard.transfer.BoardPart
import kotlinx.coroutines.launch

/** Export your data to a .board file (pick what goes in), or import one. */
@Composable
internal fun BoardBackupRows() {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var choosingExport by remember { mutableStateOf(false) }
    var exportParts by remember { mutableStateOf(BoardPart.entries.toSet()) }
    var importing by remember { mutableStateOf<Pair<Uri, BoardInfo>?>(null) }
    var busy by remember { mutableStateOf(false) }

    val save = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/octet-stream")) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        busy = true
        scope.launch {
            runCatching { BoardFile.export(context, uri, exportParts) }
                .onSuccess { Toast.makeText(context, "Saved your .board file", Toast.LENGTH_SHORT).show() }
                .onFailure { Toast.makeText(context, "Couldn't save: ${it.message}", Toast.LENGTH_LONG).show() }
            busy = false
        }
    }
    val open = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        scope.launch {
            runCatching { BoardFile.inspect(context, uri) }
                .onSuccess { importing = uri to it }
                .onFailure { Toast.makeText(context, it.message ?: "Couldn't read that file", Toast.LENGTH_LONG).show() }
        }
    }

    Group(position = GroupPosition.First, onClick = { if (!busy) choosingExport = true }) {
        SettingTitle(R.drawable.ms_upload, "Export a .board file")
        SettingSubtitle("Save your theme, settings, learned typing and more to a file. Pick exactly what goes in.")
    }
    Spacer(Modifier.padding(1.dp))
    Group(position = GroupPosition.Last, onClick = { if (!busy) open.launch(arrayOf("*/*")) }) {
        SettingTitle(R.drawable.ms_download, "Import a .board file")
        SettingSubtitle("Bring a .board file back in, on this phone or a new one")
    }

    if (choosingExport) {
        PartsDialog(
            title = "Export a .board file",
            note = "Only counts and settings are saved, never what you typed. Clipboard history does include what you copied.",
            available = BoardPart.entries,
            selected = exportParts,
            onSelected = { exportParts = it },
            confirm = "Export",
            onConfirm = {
                choosingExport = false
                save.launch(BoardFile.suggestedName())
            },
            onDismiss = { choosingExport = false },
        )
    }

    importing?.let { (uri, info) ->
        var chosen by remember(uri) { mutableStateOf(info.parts) }
        PartsDialog(
            title = "Import a .board file",
            note = buildString {
                append("The parts you tick replace yours on this phone, then Pastaboard restarts.")
                if (info.created != null) append(" Made ${info.created.replace('T', ' ')}")
                if (info.fromVersion != null) append(" with Pastaboard ${info.fromVersion}")
                append('.')
                if (BoardPart.Modules in info.parts) append("\n\nOnly settings for modules built into this app are imported.")
            },
            available = BoardPart.entries.filter { it in info.parts },
            selected = chosen,
            onSelected = { chosen = it },
            confirm = "Import",
            onConfirm = {
                importing = null
                busy = true
                scope.launch {
                    runCatching { BoardFile.import(context, uri, chosen) }
                        .onSuccess { skipped ->
                            val left = if (skipped.isEmpty()) "" else " Not in this app: ${skipped.joinToString()}."
                            Toast.makeText(context, "Imported.$left Restarting…", if (skipped.isEmpty()) Toast.LENGTH_SHORT else Toast.LENGTH_LONG).show()
                            BoardFile.restart(context)
                        }
                        .onFailure { Toast.makeText(context, "Couldn't import: ${it.message}", Toast.LENGTH_LONG).show() }
                    busy = false
                }
            },
            onDismiss = { importing = null },
        )
    }
}

@Composable
private fun PartsDialog(
    title: String,
    note: String,
    available: List<BoardPart>,
    selected: Set<BoardPart>,
    onSelected: (Set<BoardPart>) -> Unit,
    confirm: String,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        icon = { Icon(painterResource(R.drawable.ms_wallpaper), null) },
        title = { Text(title) },
        text = {
            Column(Modifier.heightIn(max = 460.dp).verticalScroll(rememberScrollState())) {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                    val all = selected.containsAll(available)
                    TextButton(onClick = { onSelected(if (all) emptySet() else available.toSet()) }) {
                        Text(if (all) "Select none" else "Select all")
                    }
                }
                available.forEach { part ->
                    val on = part in selected
                    Row(
                        Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(16.dp))
                            .clickable { onSelected(if (on) selected - part else selected + part) }
                            .padding(vertical = 6.dp, horizontal = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Checkbox(checked = on, onCheckedChange = null)
                        Spacer(Modifier.width(12.dp))
                        Icon(painterResource(part.icon), null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(20.dp))
                        Spacer(Modifier.width(12.dp))
                        Column(Modifier.weight(1f)) {
                            Text(part.title, style = MaterialTheme.typography.bodyLarge)
                            Text(part.summary, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }
                Text(
                    note,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(top = 12.dp),
                )
            }
        },
        confirmButton = { TextButton(onClick = onConfirm, enabled = selected.isNotEmpty()) { Text(confirm) } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
    )
}
