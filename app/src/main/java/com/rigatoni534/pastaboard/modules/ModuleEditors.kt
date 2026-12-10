@file:OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class, ExperimentalLayoutApi::class)

package com.rigatoni534.pastaboard.modules

import android.content.Context
import android.net.Uri
import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import com.rigatoni534.pastaboard.ui.glass.AlertDialog
import com.rigatoni534.pastaboard.ui.glass.Button
import com.rigatoni534.pastaboard.ui.glass.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import com.rigatoni534.pastaboard.ui.glass.FilledTonalButton
import com.rigatoni534.pastaboard.ui.glass.FilledTonalIconButton
import androidx.compose.material3.SheetValue
import androidx.compose.material3.rememberBottomSheetState
import com.rigatoni534.pastaboard.ui.glass.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import com.rigatoni534.pastaboard.ui.glass.IconButton
import com.rigatoni534.pastaboard.ui.glass.LargeFlexibleTopAppBar
import androidx.compose.material3.LoadingIndicator
import androidx.compose.material3.MaterialShapes
import androidx.compose.material3.MaterialTheme
import com.rigatoni534.pastaboard.ui.glass.ModalBottomSheet
import com.rigatoni534.pastaboard.ui.glass.OutlinedButton
import com.rigatoni534.pastaboard.ui.glass.OutlinedTextField
import com.rigatoni534.pastaboard.ui.glass.RadioButton
import androidx.compose.material3.Scaffold
import com.rigatoni534.pastaboard.ui.glass.Surface
import androidx.compose.material3.Text
import com.rigatoni534.pastaboard.ui.glass.TextButton
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.toShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp
import com.rigatoni534.pastaboard.R
import com.rigatoni534.pastaboard.settings.ExpressiveSwitch
import com.rigatoni534.pastaboard.ui.rememberPathPainter
import kotlinx.coroutines.launch
import kotlin.math.roundToInt
import kotlinx.coroutines.delay
import com.rigatoni534.pastaboard.module.api.StyleScript
import com.rigatoni534.pastaboard.ime.StyleSheet
import com.rigatoni534.pastaboard.ui.glass.Slider
import androidx.compose.material3.rememberSliderState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.clickable
import androidx.compose.foundation.border

@Composable
private fun SettingTitle(s: ModuleSetting) {
    Text(s.title, style = MaterialTheme.typography.titleMedium)
    if (s.description.isNotBlank()) {
        Text(s.description, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
internal fun SettingEditor(moduleId: String, s: ModuleSetting, value: String) {
    fun save(v: String) = ModuleStore.setSetting(moduleId, s.key, v)
    when (s.type) {
        "section" -> Text(
            s.title,
            style = MaterialTheme.typography.titleSmallEmphasized,
            color = MaterialTheme.colorScheme.primary,
            modifier = Modifier.padding(top = 12.dp),
        )
        "toggle" -> Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) { SettingTitle(s) }
            ExpressiveSwitch(value == "true") { save(it.toString()) }
        }
        "choice" -> {
            SettingTitle(s)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                s.options.forEach { option ->
                    FilterChip(selected = value == option, onClick = { save(option) }, label = { Text(option) })
                }
            }
        }
        "slider" -> {
            val steps = if (s.step > 0f) (((s.max - s.min) / s.step).roundToInt() - 1).coerceAtLeast(0) else 0
            val state = rememberSliderState(
                value = (value.toFloatOrNull() ?: s.min).coerceIn(s.min, s.max),
                steps = steps,
                trackRange = s.min..s.max,
            )
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) { SettingTitle(s) }
                Text(formatNumber(state.value) + s.unit, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
            }
            Slider(
                state = state,
                onValueChange = { state.value = it },
                onValueChangeFinished = { save(formatNumber(state.value)) },
            )
        }
        "color" -> ColorEditor(s, value, ::save)
        "code" -> CodeEditor(s, value, ::save)
        else -> DebouncedTextField(s, value, ::save, monospace = false)
    }
}

private fun formatNumber(v: Float): String =
    if (v == v.roundToInt().toFloat()) v.roundToInt().toString() else "%.2f".format(v).trimEnd('0').trimEnd('.')

private val QuickColors = listOf(
    "", "#FFFFFFFF", "#FF000000", "#FF1B1B1F", "#FF2B2B33", "#FF6750A4", "#FF4A6CF7", "#FF00897B",
    "#FF4CAF50", "#FFF9A825", "#FFFF7043", "#FFE53935", "#FFEC407A", "#FFB39DDB",
)

/** Swatches plus a hex field. An empty value means "use the theme". */
@Composable
private fun ColorEditor(s: ModuleSetting, value: String, save: (String) -> Unit) {
    SettingTitle(s)
    FlowRow(
        Modifier.padding(top = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        QuickColors.forEach { hex ->
            val selected = value.equals(hex, ignoreCase = true)
            val color = StyleSheet.parseColor(hex)
            Box(
                Modifier
                    .size(36.dp)
                    .clip(if (selected) MaterialShapes.Cookie9Sided.toShape() else CircleShape)
                    .background(color ?: MaterialTheme.colorScheme.surfaceContainerHighest)
                    .border(1.dp, MaterialTheme.colorScheme.outlineVariant, if (selected) MaterialShapes.Cookie9Sided.toShape() else CircleShape)
                    .clickable { save(hex) },
                contentAlignment = Alignment.Center,
            ) {
                if (hex.isEmpty()) Text("A", style = MaterialTheme.typography.labelMedium) // "Auto": follow the theme
            }
        }
    }
    var text by remember(value) { mutableStateOf(value) }
    OutlinedTextField(
        value = text,
        onValueChange = {
            text = it
            if (it.isEmpty() || StyleSheet.parseColor(it) != null) save(it)
        },
        label = { Text("Hex color") },
        placeholder = { Text("#RRGGBB, empty = theme") },
        isError = text.isNotEmpty() && StyleSheet.parseColor(text) == null,
        singleLine = true,
        shape = MaterialTheme.shapes.large,
        modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
    )
}

/** Saves after you stop typing, so the keyboard doesn't reload on every keystroke. */
@Composable
private fun DebouncedTextField(s: ModuleSetting, value: String, save: (String) -> Unit, monospace: Boolean) {
    var text by remember { mutableStateOf(value) }
    LaunchedEffect(text) {
        if (text != value) {
            delay(600)
            save(text)
        }
    }
    OutlinedTextField(
        value = text,
        onValueChange = { text = it },
        label = { Text(s.title) },
        supportingText = if (s.description.isNotBlank()) ({ Text(s.description) }) else null,
        textStyle = if (monospace) MaterialTheme.typography.bodyMedium.copy(fontFamily = FontFamily.Monospace) else MaterialTheme.typography.bodyLarge,
        minLines = if (monospace) 12 else 1,
        shape = MaterialTheme.shapes.large,
        modifier = Modifier.fillMaxWidth(),
    )
}

/** Styler Advanced's editor: Kotlin-style code, checked as you type (it's parsed, never run). */
@Composable
private fun CodeEditor(s: ModuleSetting, value: String, save: (String) -> Unit) {
    var code by remember { mutableStateOf(value) }
    val result = remember(code) { StyleScript.parse(code) }
    LaunchedEffect(code) {
        if (code != value) {
            delay(800)
            save(code)
        }
    }
    SettingTitle(s)
    OutlinedTextField(
        value = code,
        onValueChange = { code = it },
        textStyle = MaterialTheme.typography.bodyMedium.copy(fontFamily = FontFamily.Monospace),
        minLines = 14,
        isError = result.errors.isNotEmpty(),
        shape = MaterialTheme.shapes.large,
        modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
    )
    if (result.errors.isEmpty()) {
        Text(
            "✓ ${result.properties.size} style propert${if (result.properties.size == 1) "y" else "ies"}",
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.primary,
            modifier = Modifier.padding(top = 6.dp),
        )
    } else {
        result.errors.take(6).forEach {
            Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error, modifier = Modifier.padding(top = 4.dp))
        }
    }
}

/** Manage module repos: the official one plus any you add. */
@Composable
internal fun RepoSheet(onDismiss: () -> Unit) {
    val context = LocalContext.current
    var input by remember { mutableStateOf("") }
    val repos = remember(ModuleStore.version) { ModuleStore.repos() }
    ModalBottomSheet(onDismissRequest = onDismiss) {
        Column(Modifier.fillMaxWidth().navigationBarsPadding().padding(horizontal = 24.dp, vertical = 8.dp)) {
            Text("Module repos", style = MaterialTheme.typography.headlineSmallEmphasized)
            Text(
                "Repos list modules you can install. Only add repos from people you trust: modules can see what you type.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(top = 4.dp, bottom = 12.dp),
            )
            repos.forEachIndexed { i, repo ->
                Row(Modifier.fillMaxWidth().padding(vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                    Icon(painterResource(R.drawable.ms_cloud), null, tint = MaterialTheme.colorScheme.primary)
                    Spacer(Modifier.width(12.dp))
                    Column(Modifier.weight(1f)) {
                        Text(if (i == 0) "Official Pastaboard modules" else (Uri.parse(repo).host ?: repo), style = MaterialTheme.typography.titleMedium)
                        Text(repo, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 2)
                    }
                    if (i > 0) {
                        IconButton(onClick = { ModuleStore.removeRepo(repo) }) { Icon(painterResource(R.drawable.ms_delete), "Remove repo") }
                    }
                }
            }
            Spacer(Modifier.height(12.dp))
            OutlinedTextField(
                value = input,
                onValueChange = { input = it },
                label = { Text("Repo URL") },
                placeholder = { Text("https://github.com/user/repo") },
                singleLine = true,
                shape = MaterialTheme.shapes.large,
                modifier = Modifier.fillMaxWidth(),
            )
            Text(
                "A GitHub repo URL, or a direct link to its index.json.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(top = 4.dp),
            )
            Spacer(Modifier.height(8.dp))
            Button(
                onClick = {
                    val added = ModuleStore.addRepo(input)
                    if (added == null) Toast.makeText(context, "Repo URLs must start with https://", Toast.LENGTH_SHORT).show()
                    else input = ""
                },
                enabled = input.isNotBlank(),
                modifier = Modifier.align(Alignment.End),
            ) { Text("Add repo") }
            Spacer(Modifier.height(12.dp))
        }
    }
}
