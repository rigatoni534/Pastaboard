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
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.SheetValue
import androidx.compose.material3.rememberBottomSheetState
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LargeFlexibleTopAppBar
import androidx.compose.material3.LoadingIndicator
import androidx.compose.material3.MaterialShapes
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import androidx.compose.material3.Slider
import androidx.compose.material3.rememberSliderState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.clickable
import androidx.compose.foundation.border

private enum class ShowFilter(val label: String) { All("All"), Installed("Installed"), Enabled("Turned on"), Available("Not installed") }
private enum class SortOrder(val label: String) { Name("Name"), Creator("Creator"), Updated("Recently updated") }

/** A module shown in the list: what the repo offers and/or what's installed. */
private data class ModuleRow(val manifest: ModuleManifest, val installed: InstalledModule?, val remote: ModuleManifest?) {
    val updateAvailable get() = installed != null && remote != null && compareVersions(remote.version, installed.manifest.version) > 0
}

/**
 * Modules: add-ons that extend the keyboard. Top left manages repos (the cloud), top right filters
 * and sorts. Module code only ever runs in the keyboard; this screen just reads their info.
 */
@Composable
fun ModulesScreen() {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val scrollBehavior = TopAppBarDefaults.exitUntilCollapsedScrollBehavior()
    val remote = remember { mutableStateListOf<ModuleManifest>() }
    var loading by remember { mutableStateOf(false) }
    var failedRepos by remember { mutableStateOf<List<String>>(emptyList()) }
    var show by rememberSaveable { mutableStateOf(ShowFilter.All) }
    var sort by rememberSaveable { mutableStateOf(SortOrder.Name) }
    var showFilter by remember { mutableStateOf(false) }
    var showRepos by remember { mutableStateOf(false) }
    var infoFor by remember { mutableStateOf<String?>(null) }
    var settingsFor by remember { mutableStateOf<String?>(null) }
    var pendingInstall by remember { mutableStateOf<ModuleManifest?>(null) }
    val busy = remember { mutableStateListOf<String>() }
    // Reading the version makes this screen recompose when modules or repos change.
    val version = ModuleStore.version

    fun refresh() {
        scope.launch {
            loading = true
            val (mods, failed) = ModuleStore.fetchAll()
            remote.clear()
            remote.addAll(mods)
            failedRepos = failed
            loading = false
        }
    }
    LaunchedEffect(ModuleStore.repos()) { refresh() }

    fun doInstall(m: ModuleManifest) {
        busy += m.id
        scope.launch {
            runCatching { ModuleStore.install(m) }
                .onSuccess { Toast.makeText(context, "${m.name} installed", Toast.LENGTH_SHORT).show() }
                .onFailure { Toast.makeText(context, "Couldn't install: ${it.message}", Toast.LENGTH_LONG).show() }
            busy -= m.id
        }
    }

    fun install(m: ModuleManifest) {
        if (!warningAccepted(context)) pendingInstall = m else doInstall(m)
    }

    val rows = remember(version, remote.toList(), show, sort) {
        val installed = ModuleStore.all().associateBy { it.manifest.id }
        val byId = LinkedHashMap<String, ModuleRow>()
        remote.forEach { m ->
            // The first repo listing a module wins (official repo comes first).
            if (m.id !in byId) byId[m.id] = ModuleRow(installed[m.id]?.manifest ?: m, installed[m.id], m)
        }
        installed.values.forEach { i -> if (i.manifest.id !in byId) byId[i.manifest.id] = ModuleRow(i.manifest, i, null) }
        byId.values
            .filter {
                when (show) {
                    ShowFilter.All -> true
                    ShowFilter.Installed -> it.installed != null
                    ShowFilter.Enabled -> it.installed?.enabled == true
                    ShowFilter.Available -> it.installed == null
                }
            }
            .sortedWith(
                when (sort) {
                    SortOrder.Name -> compareBy { it.manifest.name.lowercase() }
                    SortOrder.Creator -> compareBy<ModuleRow> { it.manifest.creator.lowercase() }.thenBy { it.manifest.name.lowercase() }
                    SortOrder.Updated -> compareByDescending { it.manifest.updated }
                },
            )
    }

    Scaffold(
        modifier = Modifier.nestedScroll(scrollBehavior.nestedScrollConnection),
        contentWindowInsets = WindowInsets.safeDrawing.only(WindowInsetsSides.Top + WindowInsetsSides.Horizontal),
        topBar = {
            LargeFlexibleTopAppBar(
                title = { Text("Modules") },
                subtitle = { Text("Add features to your keyboard") },
                navigationIcon = {
                    IconButton(onClick = { showRepos = true }) { Icon(painterResource(R.drawable.ms_cloud), "Module repos") }
                },
                actions = {
                    Box {
                        IconButton(onClick = { showFilter = true }) { Icon(painterResource(R.drawable.ms_filter_list), "Filter and sort") }
                        DropdownMenu(expanded = showFilter, onDismissRequest = { showFilter = false }) {
                            MenuLabel("Show")
                            ShowFilter.entries.forEach { f ->
                                DropdownMenuItem(
                                    text = { Text(f.label) },
                                    leadingIcon = { RadioButton(selected = show == f, onClick = null) },
                                    onClick = { show = f; showFilter = false },
                                )
                            }
                            HorizontalDivider()
                            MenuLabel("Sort by")
                            SortOrder.entries.forEach { o ->
                                DropdownMenuItem(
                                    text = { Text(o.label) },
                                    leadingIcon = { RadioButton(selected = sort == o, onClick = null) },
                                    onClick = { sort = o; showFilter = false },
                                )
                            }
                        }
                    }
                },
                scrollBehavior = scrollBehavior,
            )
        },
    ) { padding ->
        LazyColumn(
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = padding.calculateTopPadding() + 8.dp, bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            if (loading && rows.isEmpty()) {
                item { Box(Modifier.fillMaxWidth().padding(48.dp), contentAlignment = Alignment.Center) { LoadingIndicator() } }
            }
            if (failedRepos.isNotEmpty()) {
                item {
                    Text(
                        "Couldn't reach ${failedRepos.size} repo${if (failedRepos.size == 1) "" else "s"}. Check your connection or the repo list.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error,
                        modifier = Modifier.padding(horizontal = 4.dp),
                    )
                }
            }
            if (!loading && rows.isEmpty()) {
                item {
                    Text(
                        if (show == ShowFilter.All) "No modules yet. Add a repo with the cloud button." else "Nothing matches this filter.",
                        style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(24.dp),
                    )
                }
            }
            items(rows.toList(), key = { it.manifest.id }) { row ->
                ModuleCard(
                    row = row,
                    busy = row.manifest.id in busy,
                    onClick = { infoFor = row.manifest.id },
                    onInstall = { install(row.remote ?: row.manifest) },
                    onToggle = { ModuleStore.setEnabled(row.manifest.id, it) },
                    onSettings = { settingsFor = row.manifest.id },
                )
            }
            item {
                TextButton(onClick = ::refresh, enabled = !loading, modifier = Modifier.fillMaxWidth()) {
                    Text(if (loading) "Refreshing…" else "Refresh")
                }
            }
        }
    }

    rows.firstOrNull { it.manifest.id == infoFor }?.let { row ->
        ModuleInfoSheet(
            row = row,
            busy = row.manifest.id in busy,
            onDismiss = { infoFor = null },
            onInstall = { install(row.remote ?: row.manifest) },
            onUninstall = {
                ModuleStore.uninstall(row.manifest.id)
                infoFor = null
            },
            onSettings = { settingsFor = row.manifest.id },
        )
    }
    settingsFor?.let { id ->
        ModuleStore.get(id)?.let { ModuleSettingsSheet(it) { settingsFor = null } }
    }
    if (showRepos) RepoSheet { showRepos = false }
    pendingInstall?.let { m ->
        AlertDialog(
            onDismissRequest = { pendingInstall = null },
            icon = { Icon(painterResource(R.drawable.ms_extension), null) },
            title = { Text("Modules can see what you type") },
            text = {
                Text(
                    "A module is code that runs inside your keyboard. Like the keyboard itself, it can see " +
                        "everything you type, including passwords. Only install modules from people you trust.",
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    acceptWarning(context)
                    pendingInstall = null
                    doInstall(m)
                }) { Text("I understand, install") }
            },
            dismissButton = { TextButton(onClick = { pendingInstall = null }) { Text("Cancel") } },
        )
    }
}

@Composable
private fun MenuLabel(text: String) {
    Text(
        text,
        style = MaterialTheme.typography.labelMedium,
        color = MaterialTheme.colorScheme.primary,
        modifier = Modifier.padding(start = 16.dp, top = 8.dp, bottom = 4.dp),
    )
}

@Composable
private fun ModuleIcon(manifest: ModuleManifest, size: Int = 48) {
    Box(
        Modifier
            .size(size.dp)
            .clip(MaterialShapes.Cookie9Sided.toShape())
            .background(MaterialTheme.colorScheme.primaryContainer),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            if (manifest.icon.isNotBlank()) rememberPathPainter(manifest.icon) else painterResource(R.drawable.ms_extension),
            null,
            tint = MaterialTheme.colorScheme.onPrimaryContainer,
            modifier = Modifier.size((size / 2).dp),
        )
    }
}

@Composable
private fun ModuleCard(
    row: ModuleRow,
    busy: Boolean,
    onClick: () -> Unit,
    onInstall: () -> Unit,
    onToggle: (Boolean) -> Unit,
    onSettings: () -> Unit,
) {
    val m = row.manifest
    val compatible = ModuleStore.isCompatible(row.remote ?: m, ModuleStore.appVersion)
    val error = ModuleStore.loadErrors[m.id]
    Surface(onClick = onClick, shape = RoundedCornerShape(24.dp), color = MaterialTheme.colorScheme.surfaceContainer) {
        Row(Modifier.fillMaxWidth().padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
            ModuleIcon(m)
            Spacer(Modifier.width(14.dp))
            Column(Modifier.weight(1f)) {
                Text(m.name, style = MaterialTheme.typography.titleMediumEmphasized)
                Text(
                    "by ${m.creator} · v${m.version}",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Text(
                    when {
                        error != null && row.installed?.enabled == true -> "Error: $error"
                        !compatible -> "Needs Pastaboard ${m.supportedRange}"
                        row.updateAvailable -> "Update available: v${row.remote?.version}"
                        else -> "Pastaboard ${m.supportedRange}"
                    },
                    style = MaterialTheme.typography.labelMedium,
                    color = if (error != null || !compatible) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary,
                )
            }
            Spacer(Modifier.width(8.dp))
            when {
                busy -> LoadingIndicator(Modifier.size(36.dp))
                row.installed == null -> FilledTonalButton(onClick = onInstall, enabled = compatible) { Text("Install") }
                else -> Row(verticalAlignment = Alignment.CenterVertically) {
                    if (m.settings.isNotEmpty()) {
                        FilledTonalIconButton(onClick = onSettings) {
                            Icon(painterResource(R.drawable.ms_settings), "${m.name} settings")
                        }
                        Spacer(Modifier.width(4.dp))
                    }
                    ExpressiveSwitch(row.installed.enabled, onToggle)
                }
            }
        }
    }
}

@Composable
private fun ModuleInfoSheet(
    row: ModuleRow,
    busy: Boolean,
    onDismiss: () -> Unit,
    onInstall: () -> Unit,
    onUninstall: () -> Unit,
    onSettings: () -> Unit,
) {
    val m = row.manifest
    val error = ModuleStore.loadErrors[m.id]
    ModalBottomSheet(onDismissRequest = onDismiss) {
        Column(Modifier.fillMaxWidth().navigationBarsPadding().padding(horizontal = 24.dp, vertical = 8.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                ModuleIcon(m, size = 64)
                Spacer(Modifier.width(16.dp))
                Column {
                    Text(m.name, style = MaterialTheme.typography.headlineSmallEmphasized)
                    Text("by ${m.creator}", style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
            if (m.description.isNotBlank()) {
                Text(m.description, style = MaterialTheme.typography.bodyLarge, modifier = Modifier.padding(top = 16.dp))
            }
            Spacer(Modifier.height(16.dp))
            InfoLine("Version", m.version + if (row.updateAvailable) "  (v${row.remote?.version} available)" else "")
            InfoLine("Supports", "Pastaboard ${m.supportedRange}")
            InfoLine("Module API", m.api.toString())
            if (m.updated.isNotBlank()) InfoLine("Updated", m.updated)
            InfoLine("Repo", Uri.parse(m.repo).host ?: m.repo)
            if (m.actions.isNotEmpty()) InfoLine("Adds", m.actions.joinToString { it.label + " (toolbar)" })
            InfoLine("Checksum", m.sha256.take(16) + "…", mono = true)
            if (error != null) {
                Text("Error: $error", color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.padding(top = 8.dp))
            }
            Spacer(Modifier.height(20.dp))
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                when {
                    busy -> LoadingIndicator(Modifier.size(40.dp))
                    row.installed == null -> Button(onClick = onInstall) { Text("Install") }
                    row.updateAvailable -> Button(onClick = onInstall) { Text("Update") }
                }
                if (row.installed != null && m.settings.isNotEmpty()) {
                    FilledTonalButton(onClick = onSettings) {
                        Icon(painterResource(R.drawable.ms_settings), null, Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Settings")
                    }
                }
                if (row.installed != null) OutlinedButton(onClick = onUninstall) { Text("Uninstall") }
            }
            Spacer(Modifier.height(12.dp))
        }
    }
}

@Composable
private fun InfoLine(label: String, value: String, mono: Boolean = false) {
    Row(Modifier.fillMaxWidth().padding(vertical = 3.dp)) {
        Text(label, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.width(110.dp))
        Text(
            value,
            style = MaterialTheme.typography.bodyMedium.let { if (mono) it.copy(fontFamily = FontFamily.Monospace) else it },
        )
    }
}

/** Module settings, drawn from the module's declared settings (no module code runs here). */
@Composable
private fun ModuleSettingsSheet(module: InstalledModule, onDismiss: () -> Unit) {
    val m = module.manifest
    // Saved settings live in ModuleStore; reading its version redraws this sheet when one changes.
    val version = ModuleStore.version
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberBottomSheetState(SheetValue.Hidden, enabledValues = setOf(SheetValue.Hidden, SheetValue.Expanded)),
        sheetGesturesEnabled = false,
    ) {
        LazyColumn(Modifier.fillMaxWidth().navigationBarsPadding().padding(horizontal = 24.dp)) {
            item {
                Text("${m.name} settings", style = MaterialTheme.typography.headlineSmallEmphasized)
                var tryText by remember { mutableStateOf("") }
                OutlinedTextField(
                    value = tryText,
                    onValueChange = { tryText = it },
                    label = { Text("Try your keyboard") },
                    supportingText = { Text("Changes show up in the keyboard right away") },
                    shape = MaterialTheme.shapes.large,
                    modifier = Modifier.fillMaxWidth().padding(top = 12.dp, bottom = 4.dp),
                )
            }
            items(m.settings, key = { it.key }) { s ->
                val value = remember(version) { ModuleStore.get(m.id)?.setting(s.key) ?: s.default }
                Column(Modifier.padding(vertical = 8.dp)) { SettingEditor(m.id, s, value) }
            }
            item {
                TextButton(onClick = onDismiss, modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp)) { Text("Done") }
                Spacer(Modifier.height(16.dp))
            }
        }
    }
}

@Composable
private fun SettingTitle(s: ModuleSetting) {
    Text(s.title, style = MaterialTheme.typography.titleMedium)
    if (s.description.isNotBlank()) {
        Text(s.description, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
private fun SettingEditor(moduleId: String, s: ModuleSetting, value: String) {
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
private fun RepoSheet(onDismiss: () -> Unit) {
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

private fun warningAccepted(context: Context) =
    context.getSharedPreferences("module_repos", Context.MODE_PRIVATE).getBoolean("warning_ok", false)

private fun acceptWarning(context: Context) =
    context.getSharedPreferences("module_repos", Context.MODE_PRIVATE).edit().putBoolean("warning_ok", true).apply()
