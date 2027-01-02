@file:OptIn(ExperimentalMaterial3ExpressiveApi::class)

package com.rigatoni534.pastaboard.extras

import androidx.annotation.DrawableRes
import androidx.compose.animation.core.animateFloatAsState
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearWavyProgressIndicator
import androidx.compose.material3.MaterialShapes
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.toShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import com.rigatoni534.pastaboard.R
import com.rigatoni534.pastaboard.ime.LetterLayout
import com.rigatoni534.pastaboard.ime.LetterLayouts
import com.rigatoni534.pastaboard.settings.ConnectedChoice
import com.rigatoni534.pastaboard.settings.Group
import com.rigatoni534.pastaboard.settings.GroupPosition
import com.rigatoni534.pastaboard.settings.KeyboardSettings
import com.rigatoni534.pastaboard.settings.MaxOneHandedWidth
import com.rigatoni534.pastaboard.settings.MaxToolbarItems
import com.rigatoni534.pastaboard.settings.MinOneHandedWidth
import com.rigatoni534.pastaboard.settings.SettingTitle
import com.rigatoni534.pastaboard.settings.springIn
import com.rigatoni534.pastaboard.ui.glass.RadioButton
import kotlin.math.roundToInt

/** How much you can rely on an experiment today. */
enum class Stability(val label: String) {
    Early("Early: expect bugs"),
    Testing("Testing: mostly works"),
    Stable("Almost ready to ship"),
}

/** A feature on the Experimental page. Update [stability], [progress] and [next] as it gets closer to stable. */
enum class Experiment(
    val title: String,
    @param:DrawableRes val icon: Int,
    val about: String,
    val stability: Stability,
    /** How far along it is to entering stable Pastaboard, 0 to 100. */
    val progress: Int,
    /** What's left before it can. */
    val next: String,
) {
    Glide(
        "Glide typing", R.drawable.ms_touch_app,
        "Swipe across the letters of a word without lifting your finger",
        Stability.Early, 20, "Tuning on real phones, and picking words by what came before",
    ),
    Layouts(
        "More layouts", R.drawable.ms_keyboard,
        "Ten more ways to arrange the letters",
        Stability.Early, 30, "Feedback from people who use each layout",
    ),
    OneHanded(
        "One-handed mode", R.drawable.ms_swap_horiz,
        "A narrower keyboard on the side your thumb is on",
        Stability.Early, 30, "Testing on more screen sizes and with backgrounds",
    ),
    CoolIntegrations(
        "Better Together", R.drawable.ms_music_note,
        "Pastaboard and apps you allow, like PastaPlayer, working as a pair",
        Stability.Stable, 90, "Almost ready to ship: one last round of testing",
    ),
    Feedback(
        "Feedback", R.drawable.tb_feedback_fill,
        "A toolbar button to tell autocorrect it got something wrong, or send an idea to GitHub",
        Stability.Early, 25, "Hearing whether it makes autocorrect better for you",
    );

    /** Whether you're using it right now. */
    fun isOn(context: android.content.Context, s: KeyboardSettings): Boolean = when (this) {
        Glide -> s.glideTyping
        Layouts -> s.letterLayout != KeyboardSettings().letterLayout
        OneHanded -> s.oneHandedMode
        CoolIntegrations -> s.songColors || com.rigatoni534.pastaboard.integrations.CoolIntegrations.shareSongEnabled(context)
        Feedback -> s.feedbackTool
    }
}

/** More → Experimental: a card for each feature still being tried out, with its settings under it. */
@Composable
fun ExperimentalScreen(settings: KeyboardSettings, onChange: ((KeyboardSettings) -> KeyboardSettings) -> Unit, onBack: () -> Unit) {
    MorePage("Experimental", "Features on their way to stable Pastaboard", onBack) { entrance ->
        Experiment.entries.forEachIndexed { i, e ->
            item(key = e.name) {
                Box(Modifier.springIn(entrance, i * 2).padding(bottom = 18.dp)) {
                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        ExperimentCard(e)
                        when (e) {
                            Experiment.Glide -> GlideSettings(settings, onChange)
                            Experiment.Layouts -> LayoutSettings(settings, onChange)
                            Experiment.OneHanded -> OneHandedSettings(settings, onChange)
                            Experiment.Feedback -> SnowToggle(GroupPosition.Last, true, R.drawable.tb_feedback_fill, "Feedback button",
                                "Adds Feedback to the toolbar. It lists the last few corrections, in memory only, and never from private fields",
                                settings.feedbackTool) { v ->
                                onChange { s ->
                                    val add = v && "feedback" !in s.toolbar && s.omniTool != "feedback" && s.toolbar.size < MaxToolbarItems
                                    s.copy(feedbackTool = v, toolbar = if (add) s.toolbar + "feedback" else s.toolbar)
                                }
                            }
                            Experiment.CoolIntegrations -> {
                                SnowToggle(GroupPosition.Last, true, R.drawable.ms_palette, "Song colors",
                                    "While an app you allow below is playing a song, the keyboard and the app take on the song's colors",
                                    settings.songColors) { v -> onChange { it.copy(songColors = v) } }
                                Spacer(Modifier.height(8.dp))
                                CoolIntegrationApps()
                            }
                        }
                    }
                }
            }
        }
    }
}

/** What the experiment is, how stable it is, and how close it is to stable Pastaboard. */
@Composable
private fun ExperimentCard(e: Experiment) {
    val colors = MaterialTheme.colorScheme
    val (container, content) = when (e.stability) {
        Stability.Early -> colors.errorContainer to colors.onErrorContainer
        Stability.Testing -> colors.tertiaryContainer to colors.onTertiaryContainer
        Stability.Stable -> colors.primaryContainer to colors.onPrimaryContainer
    }
    Group(position = GroupPosition.First) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                Modifier.size(48.dp).clip(MaterialShapes.Cookie9Sided.toShape()).background(colors.primary),
                contentAlignment = Alignment.Center,
            ) { Icon(painterResource(e.icon), null, tint = colors.onPrimary) }
            Spacer(Modifier.width(14.dp))
            Column(Modifier.weight(1f)) {
                Text(e.title, style = MaterialTheme.typography.titleLargeEmphasized)
                Text(e.about, style = MaterialTheme.typography.bodyMedium, color = colors.onSurfaceVariant)
            }
        }
        Spacer(Modifier.height(14.dp))
        StabilityChip(e.stability.label, container, content)
        Spacer(Modifier.height(14.dp))
        // Fills up when the page opens.
        var shown by remember { mutableStateOf(false) }
        LaunchedEffect(Unit) { shown = true }
        val progress by animateFloatAsState(if (shown) e.progress / 100f else 0f, MaterialTheme.motionScheme.slowSpatialSpec(), label = "progress")
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("Progress to stable", style = MaterialTheme.typography.labelLarge, modifier = Modifier.weight(1f))
            Text("${e.progress}%", style = MaterialTheme.typography.labelLarge, color = colors.primary)
        }
        Spacer(Modifier.height(8.dp))
        LinearWavyProgressIndicator(progress = { progress.coerceIn(0f, 1f) }, modifier = Modifier.fillMaxWidth())
        Spacer(Modifier.height(8.dp))
        Text("Still to do: ${e.next}", style = MaterialTheme.typography.bodySmall, color = colors.onSurfaceVariant)
    }
}

@Composable
private fun StabilityChip(label: String, container: Color, content: Color) {
    Text(
        label,
        style = MaterialTheme.typography.labelLarge,
        color = content,
        modifier = Modifier.clip(CircleShape).background(container).padding(horizontal = 12.dp, vertical = 5.dp),
    )
}

@Composable
private fun GlideSettings(settings: KeyboardSettings, onChange: ((KeyboardSettings) -> KeyboardSettings) -> Unit) {
    SnowToggle(GroupPosition.Middle, true, R.drawable.ms_touch_app, "Glide typing",
        "English words, plus any you teach it. Tap a suggestion to swap the word, or backspace to take it back. Off in passwords, web addresses and email fields",
        settings.glideTyping) { v -> onChange { it.copy(glideTyping = v) } }
    SnowToggle(GroupPosition.Middle, settings.glideTyping, R.drawable.ms_edit, "Show the trail",
        "Draw a line behind your finger", settings.glideTrail) { v -> onChange { it.copy(glideTrail = v) } }
    val context = androidx.compose.ui.platform.LocalContext.current
    var teaching by remember { mutableStateOf(false) }
    val count = remember(teaching) { com.rigatoni534.pastaboard.text.UserWords.get(context).size }
    Group(position = GroupPosition.Last, onClick = { teaching = true }) {
        SettingTitle(R.drawable.ms_model_training, "Teach it new words")
        com.rigatoni534.pastaboard.settings.SettingSubtitle(
            if (count == 0) "Add names and slang so you can swipe them, then export the list to keep or share"
            else "$count word${if (count == 1) "" else "s"} of your own. Add more, or import and export the list",
        )
    }
    if (teaching) com.rigatoni534.pastaboard.settings.DictionarySheet(onDismiss = { teaching = false })
}

@Composable
private fun LayoutSettings(settings: KeyboardSettings, onChange: ((KeyboardSettings) -> KeyboardSettings) -> Unit) {
    var open by remember { mutableStateOf(false) }
    val current = LetterLayouts.byId(settings.letterLayout)
    Group(position = if (open) GroupPosition.Middle else GroupPosition.Last, onClick = { open = !open }) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                SettingTitle(R.drawable.ms_text_fields, current.name)
                LayoutLetters(current)
            }
            Text(if (open) "Done" else "Change", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
        }
    }
    if (!open) return
    LetterLayouts.all.forEachIndexed { i, layout ->
        val pick = { onChange { it.copy(letterLayout = layout.id) } }
        Group(position = if (i == LetterLayouts.all.lastIndex) GroupPosition.Last else GroupPosition.Middle, onClick = pick) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                RadioButton(selected = layout == current, onClick = pick)
                Spacer(Modifier.width(8.dp))
                Column(Modifier.weight(1f)) {
                    Text(layout.name, style = MaterialTheme.typography.titleMedium)
                    Text(layout.about, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }
    }
}

@Composable
private fun LayoutLetters(layout: LetterLayout) {
    Text(
        layout.rows.joinToString("  ·  "),
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.padding(start = 34.dp, top = 2.dp),
    )
}

@Composable
private fun OneHandedSettings(settings: KeyboardSettings, onChange: ((KeyboardSettings) -> KeyboardSettings) -> Unit) {
    val on = settings.oneHandedMode
    SnowToggle(GroupPosition.Middle, true, R.drawable.ms_swap_horiz, "One-handed mode",
        "Adds a One-handed button to the toolbar to switch it on and off. Works when your phone is upright", on) { v ->
        onChange { s ->
            val tool = "one_handed"
            val toolbar = if (v && tool !in s.toolbar && s.omniTool != tool && s.toolbar.size < MaxToolbarItems) s.toolbar + tool else s.toolbar
            // Turning the experiment on shows it right away.
            s.copy(oneHandedMode = v, oneHandedOn = v, toolbar = toolbar, floating = s.floating && !v)
        }
    }
    if (on) Group(position = GroupPosition.Middle) {
        SettingTitle(R.drawable.ms_touch_app, "Side")
        Spacer(Modifier.height(10.dp))
        ConnectedChoice(listOf(true, false), settings.oneHandedLeft, { if (it) "Left" else "Right" }) { v -> onChange { it.copy(oneHandedLeft = v) } }
    }
    SnowSlider(GroupPosition.Last, on, R.drawable.ms_height, "Width", settings.oneHandedWidth, MinOneHandedWidth..MaxOneHandedWidth,
        { "${(it * 100).roundToInt()}%" }) { v -> onChange { it.copy(oneHandedWidth = v) } }
}
