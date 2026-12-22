@file:OptIn(ExperimentalMaterial3ExpressiveApi::class, ExperimentalMaterial3Api::class)

package com.rigatoni534.pastaboard.more

import com.rigatoni534.pastaboard.ui.glass.glassBackground

import com.rigatoni534.pastaboard.settings.springIn
import com.rigatoni534.pastaboard.settings.rememberEntrance
import kotlinx.coroutines.launch
import com.rigatoni534.pastaboard.ui.MorphShape
import androidx.graphics.shapes.Morph
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.foundation.clickable
import androidx.compose.animation.core.Animatable
import com.rigatoni534.pastaboard.transfer.DataTransfer
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.view.inputmethod.InputMethodManager
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import com.rigatoni534.pastaboard.ui.glass.FilledTonalButton
import androidx.compose.material3.Icon
import com.rigatoni534.pastaboard.ui.glass.LargeFlexibleTopAppBar
import androidx.compose.material3.MaterialShapes
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import com.rigatoni534.pastaboard.ui.glass.TextButton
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import com.rigatoni534.pastaboard.R
import com.rigatoni534.pastaboard.AppChannel
import com.rigatoni534.pastaboard.settings.Group
import com.rigatoni534.pastaboard.settings.GroupPosition
import com.rigatoni534.pastaboard.settings.SectionHeader
import com.rigatoni534.pastaboard.settings.SettingSubtitle
import com.rigatoni534.pastaboard.settings.SettingTitle
import com.rigatoni534.pastaboard.update.ReleaseNotes
import com.rigatoni534.pastaboard.update.UpdateCard
import com.rigatoni534.pastaboard.update.WhatsNewDialog
import com.rigatoni534.pastaboard.update.releaseNoteFor
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.fillMaxWidth

const val RepoUrl = "https://github.com/rigatoni534/Pastaboard"

private val Credits = listOf(
    "Material 3 Expressive & Jetpack Compose" to "Google · Apache 2.0",
    "Material Symbols Rounded icons" to "Google · Apache 2.0",
    "Emoji data (androidx.emoji2)" to "Google · Apache 2.0",
    "Emoji names and search words (CLDR)" to "Unicode · Unicode License v3",
    "MaterialKolor color schemes" to "Jordon de Hoog · MIT",
    "Liquid glass (Backdrop)" to "Kyant · Apache 2.0",
    "On-device translation" to "Google ML Kit",
    "Letter statistics" to "Public-domain books from Project Gutenberg",
)

/** More: about the project, feedback, and switching keyboards. */
@Composable
fun MoreScreen(
    settings: com.rigatoni534.pastaboard.settings.KeyboardSettings,
    onChange: ((com.rigatoni534.pastaboard.settings.KeyboardSettings) -> com.rigatoni534.pastaboard.settings.KeyboardSettings) -> Unit,
    onRunSetup: () -> Unit,
    onOpenTour: () -> Unit,
    onOpenExtras: () -> Unit = {},
    onOpenExperimental: () -> Unit = {},
    onOpenWarmUp: () -> Unit = {},
    onOpenDeveloper: () -> Unit = {},
) {
    val context = LocalContext.current
    val scrollBehavior = TopAppBarDefaults.exitUntilCollapsedScrollBehavior()
    var showCredits by rememberSaveable { mutableStateOf(false) }
    val version = remember(context) { appVersion(context) }
    val entrance = rememberEntrance()

    Scaffold(
        modifier = Modifier.nestedScroll(scrollBehavior.nestedScrollConnection),
        contentWindowInsets = WindowInsets.safeDrawing.only(WindowInsetsSides.Top + WindowInsetsSides.Horizontal),
        topBar = { LargeFlexibleTopAppBar(title = { Text("More") }, scrollBehavior = scrollBehavior) },
    ) { padding ->
        LazyColumn(
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = padding.calculateTopPadding() + 8.dp, bottom = 24.dp + com.rigatoni534.pastaboard.ui.LocalBottomBarSpace.current),
            verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            // Everything under the name: what Pastaboard is, GitHub and credits.
            val about: @Composable () -> Unit = {
                Column {
                Text(
                    "A Material 3 Expressive keyboard for Android with smart, trainable hitboxes. " +
                        "Open source. Your typing never leaves your phone; Pastaboard only goes online " +
                        "to download extras you choose, like translation.",
                    style = MaterialTheme.typography.bodyMedium,
                    modifier = Modifier.padding(top = 12.dp),
                )
                Row(Modifier.padding(top = 12.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilledTonalButton(onClick = { openUrl(context, RepoUrl) }) {
                        Icon(painterResource(R.drawable.ms_open_in_new), null, Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("View on GitHub")
                    }
                    TextButton(onClick = { showCredits = !showCredits }) {
                        Text(if (showCredits) "Hide credits" else "Credits")
                    }
                }
                AnimatedVisibility(
                    visible = showCredits,
                    enter = expandVertically(MaterialTheme.motionScheme.defaultSpatialSpec()) + fadeIn(),
                    exit = shrinkVertically(MaterialTheme.motionScheme.fastSpatialSpec()) + fadeOut(),
                ) {
                    Column(Modifier.padding(top = 8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Credits.forEach { (what, who) ->
                            Column {
                                Text(what, style = MaterialTheme.typography.bodyMedium)
                                Text(who, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                    }
                }
                }
            }
            // Above everything, even the app's own card.
            item { Box(Modifier.springIn(entrance, 0).padding(bottom = 6.dp)) {
                Group(position = GroupPosition.Single, onClick = onOpenWarmUp) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(
                            Modifier.size(40.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .background(MaterialTheme.colorScheme.primaryContainer),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(painterResource(R.drawable.ms_keyboard), null, Modifier.size(22.dp), tint = MaterialTheme.colorScheme.onPrimaryContainer)
                        }
                        Spacer(Modifier.width(16.dp))
                        Text("Warming up the keyboard", style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
                        Icon(painterResource(R.drawable.ms_arrow_forward), null, tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(20.dp))
                    }
                }
            } }
            item { Box(Modifier.springIn(entrance, 0)) {
                if (AppChannel.experimental) {
                    // This app IS Pastaboard Experimental, so its card is the one at the top.
                    ExperimentalCard(about = about)
                } else {
                    Group(position = GroupPosition.Single) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            // Tap the logo: it squishes, spins and turns into the next shape.
                            val logoShapes = remember { listOf(MaterialShapes.Cookie9Sided, MaterialShapes.Clover4Leaf, MaterialShapes.SoftBurst, MaterialShapes.Flower, MaterialShapes.Sunny) }
                            var logoIndex by remember { mutableIntStateOf(0) }
                            val logoSpin = remember { Animatable(0f) }
                            val logoMorph = remember { Animatable(1f) }
                            var logoFrom by remember { mutableIntStateOf(0) }
                            val logoScope = rememberCoroutineScope()
                            val logoMotion = MaterialTheme.motionScheme
                            val morph = remember(logoFrom, logoIndex) { Morph(logoShapes[logoFrom], logoShapes[logoIndex]) }
                            Box(
                                Modifier
                                    .size(56.dp)
                                    .clip(MorphShape(morph, logoMorph.value, logoSpin.value))
                                    .glassBackground(MaterialTheme.colorScheme.primaryContainer, MorphShape(morph, logoMorph.value, logoSpin.value))
                                    .clickable(interactionSource = null, indication = null) {
                                        logoFrom = logoIndex
                                        logoIndex = (logoIndex + 1) % logoShapes.size
                                        logoScope.launch {
                                            logoMorph.snapTo(0f)
                                            logoMorph.animateTo(1f, logoMotion.slowSpatialSpec())
                                        }
                                        logoScope.launch { logoSpin.animateTo(logoSpin.value + 90f, logoMotion.slowSpatialSpec()) }
                                    },
                                contentAlignment = Alignment.Center,
                            ) {
                                Icon(
                                    painterResource(R.drawable.ms_keyboard_fill),
                                    null,
                                    tint = MaterialTheme.colorScheme.onPrimaryContainer,
                                )
                            }
                            Spacer(Modifier.width(16.dp))
                            Column {
                                Text("Pastaboard", style = MaterialTheme.typography.titleLargeEmphasized)
                                Text("Version $version", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                        about()
                    }
                }
            } }

            // Experimental features: a full-width button just under the card, with how many there are.
            item { Box(Modifier.springIn(entrance, 1).fillMaxWidth().padding(top = 6.dp)) {
                FilledTonalButton(onClick = onOpenExperimental, modifier = Modifier.fillMaxWidth()) {
                    Icon(painterResource(R.drawable.ms_science_fill), null, Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Experimental")
                    Spacer(Modifier.weight(1f))
                    // Sized to fit inside the button, so it stays the usual height.
                    Box(
                        Modifier.size(24.dp)
                            .clip(MaterialShapes.Cookie9Sided.toShape())
                            .background(MaterialTheme.colorScheme.primary),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            com.rigatoni534.pastaboard.extras.Experiment.entries.size.toString(),
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onPrimary,
                        )
                    }
                }
            } }
            if (!AppChannel.experimental) {
                item { Box(Modifier.springIn(entrance, 1)) { Spacer(Modifier.height(6.dp)) } }
                item { Box(Modifier.springIn(entrance, 1)) { ExperimentalCard() } }
            }
            item { Box(Modifier.springIn(entrance, 2)) { SectionHeader("Updates") } }
            item { Box(Modifier.springIn(entrance, 3)) { UpdateCard(version) } }
            item { Box(Modifier.springIn(entrance, 5)) { Spacer(Modifier.height(2.dp)) } }
            item { Box(Modifier.springIn(entrance, 6)) {
                var showNotes by rememberSaveable { mutableStateOf(false) }
                Group(position = GroupPosition.Single, onClick = { showNotes = true }) {
                    SettingTitle(R.drawable.ms_celebration, "What's new")
                    SettingSubtitle("See what changed in this version")
                }
                val note = releaseNoteFor(version) ?: ReleaseNotes.first()
                if (showNotes) WhatsNewDialog(note) { showNotes = false }
            } }

            item { Box(Modifier.springIn(entrance, 7)) { SectionHeader("Extras") } }
            item { Box(Modifier.springIn(entrance, 7)) {
                Group(position = GroupPosition.Single, onClick = onOpenExtras) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            SettingTitle(R.drawable.ms_auto_awesome, "Extras")
                            SettingSubtitle(if (com.rigatoni534.pastaboard.extras.snowSeason()) "Just-for-fun things. It's snowing season ❄️" else "Just-for-fun things")
                        }
                        Icon(painterResource(R.drawable.ms_arrow_forward), null, tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(20.dp))
                    }
                }
            } }
            item { Box(Modifier.springIn(entrance, 7)) { SectionHeader("Backup") } }
            item { Box(Modifier.springIn(entrance, 7)) { Column { BoardBackupRows() } } }
            item { Box(Modifier.springIn(entrance, 7)) { SectionHeader("Help") } }
            item { Box(Modifier.springIn(entrance, 8)) {
                Group(position = GroupPosition.Single, onClick = onOpenTour) {
                    SettingTitle(R.drawable.ms_keyboard, "Keyboard tour")
                    SettingSubtitle("A minute-long look at Pastaboard's tricks")
                }
            } }
            item { Box(Modifier.springIn(entrance, 9)) { Spacer(Modifier.height(8.dp)) } }
            item { Box(Modifier.springIn(entrance, 10)) {
                Group(position = GroupPosition.First, onClick = { openUrl(context, feedbackUrl(version)) }) {
                    SettingTitle(R.drawable.ms_feedback, "Send feedback")
                    SettingSubtitle("Report a bug or suggest an idea on GitHub")
                }
            } }
            item { Box(Modifier.springIn(entrance, 11)) {
                Group(position = GroupPosition.Last, onClick = {
                    context.getSystemService(InputMethodManager::class.java).showInputMethodPicker()
                }) {
                    SettingTitle(R.drawable.ms_keyboard, "Change keyboard")
                    SettingSubtitle("Switch to another keyboard")
                }
            } }
            item { Box(Modifier.springIn(entrance, 12)) { Spacer(Modifier.height(8.dp)) } }
            item { Box(Modifier.springIn(entrance, 12)) {
                Group(position = GroupPosition.Single, onClick = onOpenDeveloper) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            SettingTitle(R.drawable.ms_restart_alt, "Developer options")
                            SettingSubtitle("Redo setup, for real or just for show")
                        }
                        Icon(painterResource(R.drawable.ms_arrow_forward), null, tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(20.dp))
                    }
                }
            } }
            item { Box(Modifier.springIn(entrance, 13)) {
                Text(
                    "Eggdog has immense aura.",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                    modifier = Modifier.fillMaxWidth().padding(top = 28.dp, bottom = 8.dp),
                )
            } }
        }
    }
}

private fun appVersion(context: Context): String =
    runCatching { context.packageManager.getPackageInfo(context.packageName, 0).versionName }.getOrNull() ?: "?"

/** New GitHub issue with device details pre-filled (the user sees and can edit them before sending). */
private fun feedbackUrl(version: String): String {
    val body = """
        **What happened?**


        **What did you expect?**


        ---
        Pastaboard $version · Android ${Build.VERSION.RELEASE} (API ${Build.VERSION.SDK_INT}) · ${Build.MANUFACTURER} ${Build.MODEL}
    """.trimIndent()
    return "$RepoUrl/issues/new?body=" + Uri.encode(body)
}

private fun openUrl(context: Context, url: String) {
    runCatching {
        context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
    }
}
