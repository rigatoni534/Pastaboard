@file:OptIn(ExperimentalMaterial3ExpressiveApi::class, ExperimentalMaterial3Api::class)

package com.rigatoni534.pastaboard.home

import androidx.annotation.DrawableRes
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.LargeFlexibleTopAppBar
import androidx.compose.material3.MaterialShapes
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.toShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.rigatoni534.pastaboard.R
import com.rigatoni534.pastaboard.settings.Group
import com.rigatoni534.pastaboard.settings.GroupPosition
import com.rigatoni534.pastaboard.settings.KeyboardSettings
import com.rigatoni534.pastaboard.settings.SectionHeader
import com.rigatoni534.pastaboard.settings.SettingSubtitle
import com.rigatoni534.pastaboard.settings.SettingTitle
import com.rigatoni534.pastaboard.settings.ThemeModeButtons
import com.rigatoni534.pastaboard.setup.ImeStatus
import com.rigatoni534.pastaboard.stats.TypingStats
import com.rigatoni534.pastaboard.stats.rememberTypingStats
import java.text.NumberFormat

/** Home: keyboard status, opt-in typing stats, and the settings people change most. */
@Composable
fun HomeScreen(
    settings: KeyboardSettings,
    status: ImeStatus,
    onChange: ((KeyboardSettings) -> KeyboardSettings) -> Unit,
    onSetup: () -> Unit,
    onOpenTrainer: () -> Unit,
) {
    val scrollBehavior = TopAppBarDefaults.exitUntilCollapsedScrollBehavior()
    Scaffold(
        modifier = Modifier.nestedScroll(scrollBehavior.nestedScrollConnection),
        contentWindowInsets = WindowInsets.safeDrawing.only(WindowInsetsSides.Top + WindowInsetsSides.Horizontal),
        topBar = {
            LargeFlexibleTopAppBar(
                title = { Text("Pastaboard") },
                subtitle = { Text(if (status.enabled && status.selected) "Your keyboard is ready" else "Almost set up") },
                scrollBehavior = scrollBehavior,
            )
        },
    ) { padding ->
        LazyColumn(
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = padding.calculateTopPadding() + 8.dp, bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            if (!status.enabled || !status.selected) {
                item {
                    Surface(
                        shape = RoundedCornerShape(24.dp),
                        color = MaterialTheme.colorScheme.primaryContainer,
                        modifier = Modifier.fillMaxWidth().padding(bottom = 12.dp),
                    ) {
                        Column(Modifier.padding(20.dp)) {
                            Text("Pastaboard isn't your keyboard yet", style = MaterialTheme.typography.titleMediumEmphasized)
                            Text(
                                if (!status.enabled) "Turn it on in your keyboard list to start typing."
                                else "Pick Pastaboard from the keyboard chooser.",
                                style = MaterialTheme.typography.bodyMedium,
                                modifier = Modifier.padding(top = 4.dp, bottom = 12.dp),
                            )
                            Button(onClick = onSetup) { Text("Finish setup") }
                        }
                    }
                }
            }

            item { SectionHeader("Your typing") }
            item {
                if (settings.statsEnabled) {
                    StatsTiles()
                } else {
                    Group(position = GroupPosition.Single, onClick = { onChange { it.copy(statsEnabled = true) } }) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Column(Modifier.weight(1f)) {
                                SettingTitle(R.drawable.ms_bar_chart, "Typing stats")
                                SettingSubtitle("See how many words and letters you type and how long you spend typing. Only counts are saved, on this phone.")
                            }
                            Switch(checked = false, onCheckedChange = { onChange { s -> s.copy(statsEnabled = true) } })
                        }
                    }
                }
            }

            item { SectionHeader("Quick settings") }
            item {
                Group(position = GroupPosition.First) {
                    SettingTitle(R.drawable.ms_dark_mode, "Theme")
                    Spacer(Modifier.height(12.dp))
                    ThemeModeButtons(settings.themeMode) { mode -> onChange { it.copy(themeMode = mode) } }
                }
            }
            item {
                QuickSwitch(
                    icon = R.drawable.ms_chat_bubble,
                    title = "Popup on key press",
                    checked = settings.keyPopup,
                    position = GroupPosition.Middle,
                ) { v -> onChange { it.copy(keyPopup = v) } }
            }
            item {
                QuickSwitch(
                    icon = R.drawable.ms_touch_app,
                    title = "Learn from my typing",
                    checked = settings.learnFromTyping,
                    position = GroupPosition.Middle,
                ) { v -> onChange { it.copy(learnFromTyping = v) } }
            }
            item {
                Group(position = GroupPosition.Last, onClick = onOpenTrainer) {
                    SettingTitle(R.drawable.ms_model_training, "Touch trainer")
                    SettingSubtitle("Tune your hitboxes in a minute")
                }
            }

            item {
                var text by rememberSaveable { mutableStateOf("") }
                OutlinedTextField(
                    value = text,
                    onValueChange = { text = it },
                    label = { Text("Try your keyboard") },
                    shape = MaterialTheme.shapes.large,
                    modifier = Modifier.fillMaxWidth().padding(top = 20.dp),
                )
            }
        }
    }
}

@Composable
private fun QuickSwitch(
    @DrawableRes icon: Int,
    title: String,
    checked: Boolean,
    position: GroupPosition,
    onCheckedChange: (Boolean) -> Unit,
) {
    Group(position = position, onClick = { onCheckedChange(!checked) }) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            SettingTitle(icon, title, Modifier.weight(1f))
            Switch(checked = checked, onCheckedChange = onCheckedChange)
        }
    }
}

@Composable
private fun StatsTiles() {
    val stats = rememberTypingStats()
    val context = LocalContext.current
    val nf = NumberFormat.getIntegerInstance()
    Column {
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            StatTile(nf.format(stats.words), "words", R.drawable.ms_notes_fill, MaterialShapes.Cookie9Sided.toShape(), Modifier.weight(1f))
            StatTile(nf.format(stats.letters), "letters", R.drawable.ms_text_fields_fill, MaterialShapes.Clover4Leaf.toShape(), Modifier.weight(1f))
            StatTile(formatDuration(stats.typingMillis), "typing", R.drawable.ms_timer_fill, MaterialShapes.SoftBurst.toShape(), Modifier.weight(1f))
        }
        Row(Modifier.fillMaxWidth().padding(top = 4.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(
                "Counted on this phone only. Never your text.",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.weight(1f).padding(start = 8.dp),
            )
            TextButton(onClick = { TypingStats.reset(context) }) { Text("Reset") }
        }
    }
}

@Composable
private fun StatTile(value: String, label: String, @DrawableRes icon: Int, shape: Shape, modifier: Modifier) {
    val colors = MaterialTheme.colorScheme
    Surface(shape = RoundedCornerShape(24.dp), color = colors.surfaceContainer, modifier = modifier) {
        Column(Modifier.padding(vertical = 18.dp, horizontal = 8.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Box(Modifier.size(44.dp).clip(shape).background(colors.primaryContainer), contentAlignment = Alignment.Center) {
                Icon(painterResource(icon), null, tint = colors.onPrimaryContainer, modifier = Modifier.size(22.dp))
            }
            Spacer(Modifier.height(10.dp))
            Text(value, style = MaterialTheme.typography.headlineSmallEmphasized, maxLines = 1, textAlign = TextAlign.Center)
            Text(label, style = MaterialTheme.typography.labelLarge, color = colors.onSurfaceVariant)
        }
    }
}

private fun formatDuration(millis: Long): String {
    val totalMinutes = millis / 60_000
    val hours = totalMinutes / 60
    val minutes = totalMinutes % 60
    return when {
        hours > 0 -> "${hours}h ${minutes}m"
        totalMinutes > 0 -> "${totalMinutes}m"
        else -> "${millis / 1000}s"
    }
}
