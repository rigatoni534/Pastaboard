@file:OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class, ExperimentalLayoutApi::class)

package com.rigatoni534.pastaboard.modules

import com.rigatoni534.pastaboard.ui.glass.glassBackground

import com.rigatoni534.pastaboard.ui.theme.accentCard
import com.rigatoni534.pastaboard.ui.theme.onAccentCard
import com.rigatoni534.pastaboard.ui.PredictiveBackHost
import android.net.Uri
import android.widget.Toast
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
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
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import com.rigatoni534.pastaboard.ui.glass.AlertDialog
import com.rigatoni534.pastaboard.ui.glass.Button
import com.rigatoni534.pastaboard.ui.glass.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import com.rigatoni534.pastaboard.ui.glass.FilledTonalButton
import com.rigatoni534.pastaboard.ui.glass.FilledTonalIconButton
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
import androidx.compose.runtime.mutableFloatStateOf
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
import com.rigatoni534.pastaboard.module.api.ModulePermissions
import com.rigatoni534.pastaboard.settings.ExpressiveSwitch
import com.rigatoni534.pastaboard.settings.Group
import com.rigatoni534.pastaboard.settings.GroupPosition
import com.rigatoni534.pastaboard.settings.SectionHeader
import com.rigatoni534.pastaboard.ui.rememberPathPainter
import kotlinx.coroutines.launch

private enum class ShowFilter(val label: String) {
    All("All"), Installed("Installed"), Enabled("Turned on"), Updates("Updates"), Verified("Verified"), Available("Not installed"),
}
private enum class SortOrder(val label: String) { Name("Name"), Creator("Creator"), Updated("Recently updated") }

/** A module shown in the list: what the repo offers and/or what's installed. */
private data class ModuleRow(val manifest: ModuleManifest, val installed: InstalledModule?, val remote: ModuleManifest?) {
    val updateAvailable get() = installed != null && remote != null && compareVersions(remote.version, installed.manifest.version) > 0
    val verified get() = (remote ?: manifest).verified
}

/** Plain-language description of each permission, for the install screen and the permission switches. */
internal val PermissionInfo = mapOf(
    ModulePermissions.TOOLBAR to ("Toolbar buttons" to "Add buttons to the keyboard's toolbar"),
    ModulePermissions.TYPE_TEXT to ("Type and edit text" to "Type, delete and replace text in the box you're typing in"),
    ModulePermissions.READ_TEXT to ("Read nearby text" to "Read the text around the cursor and what's selected"),
    ModulePermissions.READ_TYPING to ("See what you type" to "Be told about each word you finish, and change it"),
    ModulePermissions.CLIPBOARD to ("Clipboard" to "Read and change what you've copied"),
    ModulePermissions.INTERNET to ("Internet" to "Download things from the internet"),
    ModulePermissions.STYLE to ("Keyboard look" to "Change the keyboard's colors, shapes, fonts and animation"),
    ModulePermissions.KEYBOARD to ("Keyboard settings" to "Change keyboard values like height, and hide tools"),
)

/**
 * Modules: add-ons that extend the keyboard. Search, filter and sort; install any version; verified
 * modules (made by Pastaboard's developer) install directly, others need a typed confirmation.
 * Module code only ever runs in the keyboard; this screen just reads their listings.
 */
@Composable
fun ModulesScreen() {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val remote = remember { mutableStateListOf<ModuleManifest>() }
    var loading by remember { mutableStateOf(false) }
    var failedRepos by remember { mutableStateOf<List<String>>(emptyList()) }
    var settingsFor by rememberSaveable { mutableStateOf<String?>(null) }
    var infoFor by remember { mutableStateOf<String?>(null) }
    var confirm by remember { mutableStateOf<Pair<ModuleManifest, ModuleVersion?>?>(null) }
    val busy = remember { mutableStateListOf<String>() }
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
    val repos = remember(version) { ModuleStore.repos() }
    LaunchedEffect(repos) { refresh() }

    fun doInstall(m: ModuleManifest, v: ModuleVersion?) {
        busy += m.id
        scope.launch {
            runCatching { ModuleStore.install(m, v) }
                .onSuccess { Toast.makeText(context, "${m.name} ${v?.version ?: m.version} installed", Toast.LENGTH_SHORT).show() }
                .onFailure { Toast.makeText(context, "Couldn't install: ${it.message}", Toast.LENGTH_LONG).show() }
            busy -= m.id
        }
    }

    /** Verified modules install straight away; others (first install only) need the phrase. */
    fun install(m: ModuleManifest, v: ModuleVersion? = null) {
        if (m.verified || ModuleStore.get(m.id) != null) doInstall(m, v) else confirm = m to v
    }

    val rows = remember(version, remote.toList()) {
        val installed = ModuleStore.all().associateBy { it.manifest.id }
        val byId = LinkedHashMap<String, ModuleRow>()
        remote.forEach { m -> if (m.id !in byId) byId[m.id] = ModuleRow(installed[m.id]?.manifest ?: m, installed[m.id], m) }
        installed.values.forEach { i -> if (i.manifest.id !in byId) byId[i.manifest.id] = ModuleRow(i.manifest, i, null) }
        byId.values.toList()
    }

    val motion = MaterialTheme.motionScheme
    // Predictive back: swiping back shows the module list underneath.
    PredictiveBackHost(
        current = settingsFor,
        backTarget = null,
        enabled = settingsFor != null,
        onBack = { settingsFor = null },
        label = "modulesPage",
        transitionSpec = {
            val forward = targetState != null
            with(com.rigatoni534.pastaboard.ui.SmartMotion) { smartTransform(forward) } ?: (slideInHorizontally(motion.defaultSpatialSpec()) { if (forward) it / 3 else -it / 3 } + fadeIn(motion.defaultEffectsSpec()))
                .togetherWith(slideOutHorizontally(motion.fastSpatialSpec()) { if (forward) -it / 4 else it / 4 } + fadeOut(motion.fastEffectsSpec()))
        },
    ) { id ->
        val module = id?.let { ModuleStore.get(it) }
        if (module != null) {
            ModuleSettingsPage(module, Modifier, onBack = { settingsFor = null })
        } else {
            ModuleList(
                rows = rows,
                loading = loading,
                failedRepos = failedRepos,
                busy = busy,
                onRefresh = ::refresh,
                onInfo = { infoFor = it },
                onInstall = { row -> install(row.remote ?: row.manifest) },
                onUpdateAll = { rows.filter { it.updateAvailable }.forEach { r -> r.remote?.let { doInstall(it, null) } } },
                onSettings = {
                    com.rigatoni534.pastaboard.ui.SmartMotion.open()
                    settingsFor = it
                },
            )
        }
    }

    rows.firstOrNull { it.manifest.id == infoFor }?.let { row ->
        ModuleInfoSheet(
            row = row,
            busy = row.manifest.id in busy,
            onDismiss = { infoFor = null },
            onInstall = { v -> install(row.remote ?: row.manifest, v) },
            onUninstall = {
                ModuleStore.uninstall(row.manifest.id)
                infoFor = null
            },
            onSettings = {
                infoFor = null
                settingsFor = row.manifest.id
            },
        )
    }
    confirm?.let { (m, v) ->
        PhraseConfirmDialog(m, onCancel = { confirm = null }) {
            confirm = null
            doInstall(m, v)
        }
    }
}

@Composable
private fun ModuleList(
    rows: List<ModuleRow>,
    loading: Boolean,
    failedRepos: List<String>,
    busy: List<String>,
    onRefresh: () -> Unit,
    onInfo: (String) -> Unit,
    onInstall: (ModuleRow) -> Unit,
    onUpdateAll: () -> Unit,
    onSettings: (String) -> Unit,
) {
    val scrollBehavior = TopAppBarDefaults.exitUntilCollapsedScrollBehavior()
    var show by rememberSaveable { mutableStateOf(ShowFilter.All) }
    var sort by rememberSaveable { mutableStateOf(SortOrder.Name) }
    var query by rememberSaveable { mutableStateOf("") }
    var showFilter by remember { mutableStateOf(false) }
    var showRepos by remember { mutableStateOf(false) }

    val visible = rows
        .filter {
            when (show) {
                ShowFilter.All -> true
                ShowFilter.Installed -> it.installed != null
                ShowFilter.Enabled -> it.installed?.enabled == true
                ShowFilter.Updates -> it.updateAvailable
                ShowFilter.Verified -> it.verified
                ShowFilter.Available -> it.installed == null
            }
        }
        .filter { r ->
            val q = query.trim()
            q.isEmpty() || listOf(r.manifest.name, r.manifest.creator, r.manifest.description, r.manifest.id).any { it.contains(q, ignoreCase = true) }
        }
        .sortedWith(
            when (sort) {
                SortOrder.Name -> compareBy { it.manifest.name.lowercase() }
                SortOrder.Creator -> compareBy<ModuleRow> { it.manifest.creator.lowercase() }.thenBy { it.manifest.name.lowercase() }
                SortOrder.Updated -> compareByDescending { it.remote?.updated ?: it.manifest.updated }
            },
        )
    val updates = rows.count { it.updateAvailable }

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
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = padding.calculateTopPadding() + 4.dp, bottom = 24.dp + com.rigatoni534.pastaboard.ui.LocalBottomBarSpace.current),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            item {
                OutlinedTextField(
                    value = query,
                    onValueChange = { query = it },
                    placeholder = { Text("Search modules") },
                    leadingIcon = { Icon(painterResource(R.drawable.ms_search), null) },
                    trailingIcon = if (query.isNotEmpty()) ({
                        IconButton(onClick = { query = "" }) { Icon(painterResource(R.drawable.ms_close), "Clear search") }
                    }) else null,
                    singleLine = true,
                    shape = CircleShape,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
            if (updates > 0) {
                item {
                    Surface(
                        shape = RoundedCornerShape(24.dp),
                        color = MaterialTheme.colorScheme.accentCard,
                        contentColor = MaterialTheme.colorScheme.onAccentCard,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Row(Modifier.padding(start = 20.dp, end = 12.dp, top = 8.dp, bottom = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                "$updates update${if (updates == 1) "" else "s"} available",
                                style = MaterialTheme.typography.titleSmall,
                                modifier = Modifier.weight(1f),
                            )
                            Button(onClick = onUpdateAll) { Text("Update all") }
                        }
                    }
                }
            }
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
            if (!loading && visible.isEmpty()) {
                item {
                    Text(
                        when {
                            query.isNotBlank() -> "No modules match \"$query\"."
                            show == ShowFilter.All -> "No modules yet. Add a repo with the cloud button."
                            else -> "Nothing matches this filter."
                        },
                        style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(24.dp),
                    )
                }
            }
            items(visible, key = { it.manifest.id }) { row ->
                ModuleCard(
                    row = row,
                    busy = row.manifest.id in busy,
                    onClick = { onInfo(row.manifest.id) },
                    onInstall = { onInstall(row) },
                    onToggle = { ModuleStore.setEnabled(row.manifest.id, it) },
                    onSettings = { onSettings(row.manifest.id) },
                )
            }
            item {
                TextButton(onClick = onRefresh, enabled = !loading, modifier = Modifier.fillMaxWidth()) {
                    Text(if (loading) "Refreshing…" else "Refresh")
                }
            }
        }
    }
    if (showRepos) RepoSheet { showRepos = false }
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
internal fun ModuleIcon(manifest: ModuleManifest, size: Int = 48) {
    Box(
        Modifier.size(size.dp).clip(MaterialShapes.Cookie9Sided.toShape()).glassBackground(MaterialTheme.colorScheme.primaryContainer, MaterialShapes.Cookie9Sided.toShape()),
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
private fun VerifiedBadge() {
    Icon(
        painterResource(R.drawable.ms_verified_fill),
        "Verified: made by Pastaboard's developer",
        tint = MaterialTheme.colorScheme.primary,
        modifier = Modifier.padding(start = 6.dp).size(18.dp),
    )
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
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(m.name, style = MaterialTheme.typography.titleMediumEmphasized)
                    if (row.verified) VerifiedBadge()
                }
                Text("by ${m.creator} · v${m.version}", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Text(
                    when {
                        error != null && row.installed?.enabled == true -> "Error: $error"
                        row.updateAvailable -> "Update available: v${row.remote?.version}"
                        !compatible && row.installed == null -> "Needs Pastaboard ${(row.remote ?: m).supportedRange}"
                        else -> "Pastaboard ${m.supportedRange}"
                    },
                    style = MaterialTheme.typography.labelMedium,
                    color = if (error != null || (!compatible && row.installed == null)) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary,
                )
            }
            Spacer(Modifier.width(8.dp))
            when {
                busy -> LoadingIndicator(Modifier.size(36.dp))
                row.installed == null -> FilledTonalButton(onClick = onInstall, enabled = compatible) { Text("Install") }
                row.updateAvailable -> FilledTonalButton(onClick = onInstall) { Text("Update") }
                else -> Row(verticalAlignment = Alignment.CenterVertically) {
                    if (m.settings.isNotEmpty() || m.permissions.isNotEmpty()) {
                        FilledTonalIconButton(onClick = onSettings) { Icon(painterResource(R.drawable.ms_settings), "${m.name} settings") }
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
    onInstall: (ModuleVersion?) -> Unit,
    onUninstall: () -> Unit,
    onSettings: () -> Unit,
) {
    val listing = row.remote ?: row.manifest
    val m = row.manifest
    val error = ModuleStore.loadErrors[m.id]
    ModalBottomSheet(onDismissRequest = onDismiss) {
        LazyColumn(Modifier.fillMaxWidth().navigationBarsPadding().padding(horizontal = 24.dp)) {
            item {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    ModuleIcon(m, size = 64)
                    Spacer(Modifier.width(16.dp))
                    Column {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(m.name, style = MaterialTheme.typography.headlineSmallEmphasized)
                            if (row.verified) VerifiedBadge()
                        }
                        Text("by ${m.creator}", style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
                if (row.verified) {
                    Text(
                        "Verified: made by Pastaboard's developer.",
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.padding(top = 8.dp),
                    )
                }
                if (listing.description.isNotBlank()) {
                    Text(listing.description, style = MaterialTheme.typography.bodyLarge, modifier = Modifier.padding(top = 12.dp))
                }
                Spacer(Modifier.height(16.dp))
                InfoLine("Installed", row.installed?.let { "v${it.manifest.version}" } ?: "No")
                InfoLine("Latest", "v${listing.version}")
                InfoLine("Supports", "Pastaboard ${listing.supportedRange}")
                InfoLine("Repo", Uri.parse(listing.repo).host ?: listing.repo)
                if (listing.actions.isNotEmpty()) InfoLine("Adds", listing.actions.joinToString { it.label })
                if (error != null) {
                    Text("Error: $error", color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.padding(top = 8.dp))
                }
                Spacer(Modifier.height(16.dp))
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    when {
                        busy -> LoadingIndicator(Modifier.size(40.dp))
                        row.installed == null -> Button(onClick = { onInstall(null) }) { Text("Install v${listing.version}") }
                        row.updateAvailable -> Button(onClick = { onInstall(null) }) { Text("Update to v${listing.version}") }
                    }
                    if (row.installed != null) {
                        FilledTonalButton(onClick = onSettings) {
                            Icon(painterResource(R.drawable.ms_settings), null, Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Settings")
                        }
                        OutlinedButton(onClick = onUninstall) { Text("Uninstall") }
                    }
                }
            }
            if (listing.permissions.isNotEmpty()) {
                item { SectionHeader("Can do") }
                items(listing.permissions) { p ->
                    val (title, desc) = PermissionInfo[p] ?: (p to "")
                    Column(Modifier.padding(vertical = 4.dp)) {
                        Text(title, style = MaterialTheme.typography.titleSmall)
                        if (desc.isNotBlank()) Text(desc, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
            if (listing.versions.size > 1 || row.installed != null) {
                item { SectionHeader("Versions") }
                items(listing.versions, key = { it.version }) { v ->
                    val isInstalled = row.installed?.manifest?.version == v.version
                    val compatible = ModuleStore.isCompatible(listing.withVersion(v), ModuleStore.appVersion)
                    Row(Modifier.fillMaxWidth().padding(vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                        Icon(painterResource(R.drawable.ms_history), null, tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(20.dp))
                        Spacer(Modifier.width(12.dp))
                        Column(Modifier.weight(1f)) {
                            Text("v${v.version}" + if (v.updated.isNotBlank()) " · ${v.updated}" else "", style = MaterialTheme.typography.titleSmall)
                            Text(
                                if (!compatible) "Needs Pastaboard ${listing.withVersion(v).supportedRange}" else v.changes.ifBlank { "Pastaboard ${listing.withVersion(v).supportedRange}" },
                                style = MaterialTheme.typography.bodySmall,
                                color = if (compatible) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.error,
                            )
                        }
                        if (isInstalled) {
                            Text("Installed", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
                        } else {
                            TextButton(onClick = { onInstall(v) }, enabled = compatible && !busy) { Text("Install") }
                        }
                    }
                }
            }
            item {
                InfoLine("Checksum", m.sha256.take(16) + "…", mono = true)
                Spacer(Modifier.height(24.dp))
            }
        }
    }
}

@Composable
private fun InfoLine(label: String, value: String, mono: Boolean = false) {
    Row(Modifier.fillMaxWidth().padding(vertical = 3.dp)) {
        Text(label, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.width(100.dp))
        Text(value, style = MaterialTheme.typography.bodyMedium.let { if (mono) it.copy(fontFamily = FontFamily.Monospace) else it })
    }
}

/**
 * Unverified modules: show what the module does and can do, and make the user type a phrase so
 * they've actually read it before it gets access to their keyboard.
 */
@Composable
private fun PhraseConfirmDialog(m: ModuleManifest, onCancel: () -> Unit, onConfirm: () -> Unit) {
    var typed by remember { mutableStateOf("") }
    val phrase = m.installPhrase
    val matches = typed.trim().equals(phrase.trim(), ignoreCase = true)
    AlertDialog(
        onDismissRequest = onCancel,
        icon = { Icon(painterResource(R.drawable.ms_extension), null) },
        title = { Text("Install ${m.name}?") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("This module isn't verified. It's made by ${m.creator}, not Pastaboard's developer.", style = MaterialTheme.typography.bodyMedium)
                if (m.description.isNotBlank()) Text(m.description, style = MaterialTheme.typography.bodyMedium)
                if (m.permissions.isNotEmpty()) {
                    Text(
                        "It asks to: " + m.permissions.joinToString { (PermissionInfo[it]?.first ?: it).lowercase() } +
                            ". Internet stays off until you turn it on.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Text(
                    "Modules run inside your keyboard and can see what you type. To confirm you've read this, type:",
                    style = MaterialTheme.typography.bodyMedium,
                )
                Text(phrase, style = MaterialTheme.typography.titleSmall.copy(fontFamily = FontFamily.Monospace), color = MaterialTheme.colorScheme.primary)
                OutlinedTextField(
                    value = typed,
                    onValueChange = { typed = it },
                    singleLine = true,
                    isError = typed.isNotEmpty() && !matches,
                    shape = MaterialTheme.shapes.large,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        },
        confirmButton = { TextButton(onClick = onConfirm, enabled = matches) { Text("Install") } },
        dismissButton = { TextButton(onClick = onCancel) { Text("Cancel") } },
    )
}

/**
 * A module's settings, full screen like Pastaboard's own settings: grouped into the sections the
 * module declares, then its permissions. No module code runs here.
 */
@Composable
private fun ModuleSettingsPage(module: InstalledModule, modifier: Modifier, onBack: () -> Unit) {
    val m = module.manifest
    val version = ModuleStore.version
    val current = remember(version) { ModuleStore.get(m.id) } ?: module
    val scrollBehavior = TopAppBarDefaults.exitUntilCollapsedScrollBehavior()
    Scaffold(
        modifier = modifier.nestedScroll(scrollBehavior.nestedScrollConnection),
        contentWindowInsets = WindowInsets.safeDrawing.only(WindowInsetsSides.Top + WindowInsetsSides.Horizontal),
        topBar = {
            LargeFlexibleTopAppBar(
                title = { Text(m.name) },
                subtitle = { Text("by ${m.creator} · v${m.version}") },
                navigationIcon = { IconButton(onClick = onBack) { Icon(painterResource(R.drawable.ms_arrow_back), "Back") } },
                scrollBehavior = scrollBehavior,
            )
        },
    ) { padding ->
        LazyColumn(
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = padding.calculateTopPadding() + 8.dp, bottom = 32.dp + com.rigatoni534.pastaboard.ui.LocalBottomBarSpace.current),
            verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            item {
                var tryText by remember { mutableStateOf("") }
                OutlinedTextField(
                    value = tryText,
                    onValueChange = { tryText = it },
                    label = { Text("Try your keyboard") },
                    supportingText = { Text("Changes show up in the keyboard right away") },
                    shape = MaterialTheme.shapes.large,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
            moduleSettingSections(current)
            if (m.permissions.isNotEmpty()) {
                item { SectionHeader("Permissions") }
                item {
                    Text(
                        if (m.verified) "Verified module: everything it asks for is allowed. You can still turn things off."
                        else "Turn off anything you don't want this module to do. Modules run inside the keyboard, so only use ones you trust.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(start = 8.dp, bottom = 8.dp),
                    )
                }
                m.permissions.forEachIndexed { i, p ->
                    val (title, desc) = PermissionInfo[p] ?: (p to "")
                    item(key = "perm_$p") {
                        val position = groupPosition(i, m.permissions.size)
                        val on = p in current.granted
                        Group(position = position, onClick = { ModuleStore.setGranted(m.id, p, !on) }) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Column(Modifier.weight(1f)) {
                                    Text(title, style = MaterialTheme.typography.titleMedium)
                                    if (desc.isNotBlank()) Text(desc, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                                ExpressiveSwitch(on) { ModuleStore.setGranted(m.id, p, it) }
                            }
                        }
                    }
                }
            }
        }
    }
}

/** The module's settings, split into its declared sections, each drawn as a group of cards. */
private fun LazyListScope.moduleSettingSections(module: InstalledModule) {
    val m = module.manifest
    val sections = ArrayList<Pair<String, MutableList<ModuleSetting>>>()
    m.settings.forEach { s ->
        if (s.type == "section") sections += s.title to mutableListOf()
        else {
            if (sections.isEmpty()) sections += "Settings" to mutableListOf()
            sections.last().second += s
        }
    }
    sections.filter { it.second.isNotEmpty() }.forEach { (title, settings) ->
        item(key = "section_$title") { SectionHeader(title) }
        settings.forEachIndexed { i, s ->
            item(key = s.key) {
                val value = module.setting(s.key) ?: s.default
                Group(position = groupPosition(i, settings.size)) { SettingEditor(m.id, s, value) }
            }
        }
    }
}

private fun groupPosition(index: Int, count: Int) = when {
    count == 1 -> GroupPosition.Single
    index == 0 -> GroupPosition.First
    index == count - 1 -> GroupPosition.Last
    else -> GroupPosition.Middle
}
