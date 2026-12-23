@file:OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)

package com.rigatoni534.pastaboard.extras

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.ExposedDropdownMenu
import androidx.compose.material3.ExposedDropdownMenuAnchorType
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import com.rigatoni534.pastaboard.ui.glass.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearWavyProgressIndicator
import androidx.compose.material3.MaterialTheme
import com.rigatoni534.pastaboard.ui.glass.OutlinedTextField
import com.rigatoni534.pastaboard.ui.glass.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import com.rigatoni534.pastaboard.R
import com.rigatoni534.pastaboard.settings.KeyboardSettings
import kotlinx.coroutines.launch

/** Shown wherever translation can be turned on, before anything downloads. */
const val TranslationPrivacy = "It uses Google ML Kit, which sends Google some device and usage info, but not your text."

private enum class ModelState { Checking, Missing, Downloading, Ready, Failed }

/**
 * Opt-in translation extra: pick a language and download its model (~30 MB, once).
 * Used in the setup wizard and in Settings.
 */
@Composable
fun TranslationExtra(settings: KeyboardSettings, onChange: ((KeyboardSettings) -> KeyboardSettings) -> Unit) {
    val scope = rememberCoroutineScope()
    var state by remember { mutableStateOf(ModelState.Checking) }
    val lang = settings.translateLanguage

    LaunchedEffect(lang) {
        state = ModelState.Checking
        state = if (runCatching { Translation.isDownloaded(lang) }.getOrDefault(false)) ModelState.Ready else ModelState.Missing
    }

    fun download() {
        state = ModelState.Downloading
        scope.launch {
            state = if (runCatching { Translation.download(lang) }.isSuccess) ModelState.Ready else ModelState.Failed
        }
    }

    Column {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(painterResource(R.drawable.ms_translate), null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(22.dp))
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text("Translation", style = MaterialTheme.typography.titleMedium)
                Text(
                    "Translate as you type, right in the keyboard. Downloads a language model once (about 30 MB); " +
                        "translating then happens on your phone. " + TranslationPrivacy,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Switch(
                checked = settings.translateEnabled,
                onCheckedChange = { on ->
                    onChange { it.copy(translateEnabled = on) }
                    if (on && state == ModelState.Missing) download()
                },
            )
        }

        AnimatedVisibility(visible = settings.translateEnabled) {
            Column(Modifier.padding(start = 34.dp, top = 12.dp)) {
                LanguagePicker(lang) { code -> onChange { it.copy(translateLanguage = code) } }
                Spacer(Modifier.height(10.dp))
                when (state) {
                    ModelState.Checking -> Unit
                    ModelState.Ready -> Text(
                        "English ↔ ${Translation.displayName(lang)} is downloaded",
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.primary,
                    )
                    ModelState.Downloading -> Column {
                        Text("Downloading ${Translation.displayName(lang)}…", style = MaterialTheme.typography.labelLarge)
                        Spacer(Modifier.height(8.dp))
                        LinearWavyProgressIndicator(Modifier.fillMaxWidth())
                    }
                    ModelState.Missing, ModelState.Failed -> Row(verticalAlignment = Alignment.CenterVertically) {
                        if (state == ModelState.Failed) {
                            Text(
                                "Download failed. Check your connection.",
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.error,
                                modifier = Modifier.weight(1f),
                            )
                        } else {
                            Spacer(Modifier.weight(1f))
                        }
                        FilledTonalButton(onClick = ::download) {
                            Icon(painterResource(R.drawable.ms_download), null, Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Download")
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun LanguagePicker(selected: String, onSelect: (String) -> Unit) {
    var expanded by remember { mutableStateOf(false) }
    ExposedDropdownMenuBox(expanded = expanded, onExpandedChange = { expanded = it }) {
        OutlinedTextField(
            value = "English ↔ " + Translation.displayName(selected),
            onValueChange = {},
            readOnly = true,
            singleLine = true,
            label = { Text("Language") },
            trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded) },
            shape = MaterialTheme.shapes.large,
            modifier = Modifier.fillMaxWidth().menuAnchor(ExposedDropdownMenuAnchorType.PrimaryNotEditable),
        )
        ExposedDropdownMenu(
            expanded = expanded,
            onDismissRequest = { expanded = false },
            shape = com.rigatoni534.pastaboard.ui.glass.glassMenuShape(),
            containerColor = com.rigatoni534.pastaboard.ui.glass.glassMenuColor(),
        ) {
            Translation.languages.forEach { (code, name) ->
                DropdownMenuItem(
                    text = { Text(name) },
                    onClick = {
                        onSelect(code)
                        expanded = false
                    },
                )
            }
        }
    }
}
