@file:OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class, ExperimentalLayoutApi::class)

package com.rigatoni534.pastaboard.modules

import com.rigatoni534.pastaboard.ui.glass.glassBackground

import com.rigatoni534.pastaboard.ui.PredictiveBackHost
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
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
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import com.rigatoni534.pastaboard.ui.glass.FilledTonalButton
import com.rigatoni534.pastaboard.ui.glass.FilledTonalIconButton
import androidx.compose.material3.Icon
import com.rigatoni534.pastaboard.ui.glass.IconButton
import com.rigatoni534.pastaboard.ui.glass.LargeFlexibleTopAppBar
import androidx.compose.material3.MaterialShapes
import androidx.compose.material3.MaterialTheme
import com.rigatoni534.pastaboard.ui.glass.ModalBottomSheet
import com.rigatoni534.pastaboard.ui.glass.OutlinedTextField
import androidx.compose.material3.Scaffold
import com.rigatoni534.pastaboard.ui.glass.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.toShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.rigatoni534.pastaboard.R
import com.rigatoni534.pastaboard.module.api.ModulePermissions
import com.rigatoni534.pastaboard.settings.ExpressiveSwitch
import com.rigatoni534.pastaboard.settings.Group
import com.rigatoni534.pastaboard.settings.GroupPosition
import com.rigatoni534.pastaboard.settings.SectionHeader
import com.rigatoni534.pastaboard.ui.rememberPathPainter

/** Plain-language description of each permission, for a module's info sheet. */
internal val PermissionInfo = mapOf(
    ModulePermissions.TOOLBAR to ("Toolbar buttons" to "Add buttons to the keyboard's toolbar"),
    ModulePermissions.TYPE_TEXT to ("Type and edit text" to "Type, delete and replace text in the box you're typing in"),
    ModulePermissions.READ_TEXT to ("Read nearby text" to "Read the text around the cursor and what's selected"),
    ModulePermissions.READ_TYPING to ("See what you type" to "Be told about each word you finish, and change it"),
    ModulePermissions.CLIPBOARD to ("Clipboard" to "Read and change what you've copied"),
    ModulePermissions.STYLE to ("Keyboard look" to "Change the keyboard's colors, shapes, fonts and animation"),
    ModulePermissions.KEYBOARD to ("Keyboard settings" to "Change keyboard values like height, and hide tools"),
)

/**
 * Modules: extra features built into the app, each one off until you turn it on. Module code only
 * ever runs in the keyboard; this screen just reads their listings.
 */
@Composable
fun ModulesScreen() {
    var settingsFor by rememberSaveable { mutableStateOf<String?>(null) }
    var infoFor by remember { mutableStateOf<String?>(null) }
    val version = ModuleStore.version
    val modules = remember(version) { ModuleStore.all().sortedBy { it.manifest.name.lowercase() } }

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
                modules = modules,
                onInfo = { infoFor = it },
                onSettings = {
                    com.rigatoni534.pastaboard.ui.SmartMotion.open()
                    settingsFor = it
                },
            )
        }
    }

    modules.firstOrNull { it.manifest.id == infoFor }?.let { module ->
        ModuleInfoSheet(
            module = module,
            onDismiss = { infoFor = null },
            onSettings = {
                infoFor = null
                settingsFor = module.manifest.id
            },
        )
    }
}

@Composable
private fun ModuleList(modules: List<InstalledModule>, onInfo: (String) -> Unit, onSettings: (String) -> Unit) {
    val scrollBehavior = TopAppBarDefaults.exitUntilCollapsedScrollBehavior()
    var query by rememberSaveable { mutableStateOf("") }
    val q = query.trim()
    val visible = modules.filter { m ->
        q.isEmpty() || listOf(m.manifest.name, m.manifest.description).any { it.contains(q, ignoreCase = true) }
    }

    Scaffold(
        modifier = Modifier.nestedScroll(scrollBehavior.nestedScrollConnection),
        contentWindowInsets = WindowInsets.safeDrawing.only(WindowInsetsSides.Top + WindowInsetsSides.Horizontal),
        topBar = {
            LargeFlexibleTopAppBar(
                title = { Text("Modules") },
                subtitle = { Text("Turn on extra features for your keyboard") },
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
            if (visible.isEmpty()) {
                item {
                    Text(
                        "No modules match \"$q\".",
                        style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(24.dp),
                    )
                }
            }
            items(visible, key = { it.manifest.id }) { module ->
                ModuleCard(
                    module = module,
                    onClick = { onInfo(module.manifest.id) },
                    onSettings = { onSettings(module.manifest.id) },
                )
            }
        }
    }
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
private fun ModuleCard(module: InstalledModule, onClick: () -> Unit, onSettings: () -> Unit) {
    val m = module.manifest
    val error = ModuleStore.loadErrors[m.id]?.takeIf { module.enabled }
    Surface(onClick = onClick, shape = RoundedCornerShape(24.dp), color = MaterialTheme.colorScheme.surfaceContainer) {
        Row(Modifier.fillMaxWidth().padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
            ModuleIcon(m)
            Spacer(Modifier.width(14.dp))
            Column(Modifier.weight(1f)) {
                Text(m.name, style = MaterialTheme.typography.titleMediumEmphasized)
                Text(
                    if (error != null) "Error: $error" else m.description,
                    style = MaterialTheme.typography.bodyMedium,
                    color = if (error != null) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Spacer(Modifier.width(8.dp))
            if (m.settings.isNotEmpty()) {
                FilledTonalIconButton(onClick = onSettings) { Icon(painterResource(R.drawable.ms_settings), "${m.name} settings") }
                Spacer(Modifier.width(4.dp))
            }
            ExpressiveSwitch(module.enabled) { ModuleStore.setEnabled(m.id, it) }
        }
    }
}

@Composable
private fun ModuleInfoSheet(module: InstalledModule, onDismiss: () -> Unit, onSettings: () -> Unit) {
    val m = module.manifest
    val error = ModuleStore.loadErrors[m.id]?.takeIf { module.enabled }
    ModalBottomSheet(onDismissRequest = onDismiss) {
        LazyColumn(Modifier.fillMaxWidth().navigationBarsPadding().padding(horizontal = 24.dp)) {
            item {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    ModuleIcon(m, size = 64)
                    Spacer(Modifier.width(16.dp))
                    Text(m.name, style = MaterialTheme.typography.headlineSmallEmphasized, modifier = Modifier.weight(1f))
                    ExpressiveSwitch(module.enabled) { ModuleStore.setEnabled(m.id, it) }
                }
                if (m.description.isNotBlank()) {
                    Text(m.description, style = MaterialTheme.typography.bodyLarge, modifier = Modifier.padding(top = 12.dp))
                }
                if (m.actions.isNotEmpty()) {
                    Text(
                        "Toolbar buttons: " + m.actions.joinToString { it.label },
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(top = 12.dp),
                    )
                }
                if (error != null) {
                    Text("Error: $error", color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.padding(top = 8.dp))
                }
                if (m.settings.isNotEmpty()) {
                    FilledTonalButton(onClick = onSettings, modifier = Modifier.padding(top = 16.dp)) {
                        Icon(painterResource(R.drawable.ms_settings), null, Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Settings")
                    }
                }
            }
            if (m.permissions.isNotEmpty()) {
                item { SectionHeader("While it's on, it can") }
                items(m.permissions) { p ->
                    val (title, desc) = PermissionInfo[p] ?: (p to "")
                    Column(Modifier.padding(vertical = 4.dp)) {
                        Text(title, style = MaterialTheme.typography.titleSmall)
                        if (desc.isNotBlank()) Text(desc, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
            item { Spacer(Modifier.height(24.dp)) }
        }
    }
}

/**
 * A module's settings, full screen like Pastaboard's own settings: grouped into the sections the
 * module declares. No module code runs here.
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
                subtitle = { Text(m.description, maxLines = 2, overflow = TextOverflow.Ellipsis) },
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
