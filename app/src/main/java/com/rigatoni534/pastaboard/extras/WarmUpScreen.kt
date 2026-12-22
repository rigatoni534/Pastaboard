package com.rigatoni534.pastaboard.extras

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.background
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.rigatoni534.pastaboard.R
import com.rigatoni534.pastaboard.ime.GrillLog
import com.rigatoni534.pastaboard.ime.HeatZone
import com.rigatoni534.pastaboard.ime.heatColor
import com.rigatoni534.pastaboard.ime.heatLabel
import com.rigatoni534.pastaboard.ime.sliderAt
import com.rigatoni534.pastaboard.ime.tempAt
import com.rigatoni534.pastaboard.settings.Group
import com.rigatoni534.pastaboard.settings.GroupPosition
import com.rigatoni534.pastaboard.settings.KeyboardSettings
import com.rigatoni534.pastaboard.settings.MaxToolbarItems
import com.rigatoni534.pastaboard.settings.SectionHeader
import com.rigatoni534.pastaboard.settings.SettingSubtitle
import com.rigatoni534.pastaboard.settings.SettingTitle
import com.rigatoni534.pastaboard.settings.springIn
import com.rigatoni534.pastaboard.ui.glass.OutlinedTextField
import com.rigatoni534.pastaboard.ui.glass.Slider
import com.rigatoni534.pastaboard.ui.glass.TextButton

/** Puts the Grill button in the toolbar, if there's room and it isn't there yet. */
private fun KeyboardSettings.withGrillTool(): KeyboardSettings {
    val tool = "grill"
    return if (heatOn && heatGrill && tool !in toolbar && omniTool != tool && toolbar.size < MaxToolbarItems) copy(toolbar = toolbar + tool) else this
}

/** More → Warming up the keyboard: heat the keys, cook burgers on them, or go too far and melt them. */
@Composable
fun WarmUpScreen(settings: KeyboardSettings, onChange: ((KeyboardSettings) -> KeyboardSettings) -> Unit, onBack: () -> Unit) {
    var text by rememberSaveable { mutableStateOf("") }
    val on = settings.heatOn
    MorePage("Warming up the keyboard", "Careful, it's hot", onBack) { entrance ->
        item { Box(Modifier.springIn(entrance, 0)) {
            SnowToggle(GroupPosition.First, true, R.drawable.ms_keyboard, "Heat the keyboard",
                "It starts cold and warms up every time it opens", on) { v -> onChange { it.copy(heatOn = v).withGrillTool() } }
        } }
        item { Box(Modifier.springIn(entrance, 1)) {
            Temperature(settings) { t -> onChange { it.copy(heatTemp = t) } }
        } }
        item { Box(Modifier.springIn(entrance, 2)) {
            OutlinedTextField(
                value = text,
                onValueChange = { text = it },
                label = { Text("Try it here") },
                modifier = Modifier.fillMaxWidth().padding(top = 12.dp),
            )
        } }

        item { Box(Modifier.springIn(entrance, 3)) { SectionHeader("Burgers") } }
        item { Box(Modifier.springIn(entrance, 3)) {
            SnowToggle(GroupPosition.First, on, R.drawable.ms_lunch_dining, "Cook on the keyboard",
                "Adds a Grill button to the toolbar. Burgers keep cooking while you type, so don't forget them", settings.heatGrill) { v ->
                onChange { it.copy(heatGrill = v).withGrillTool() }
            }
        } }
        item { Box(Modifier.springIn(entrance, 4)) { HowToCook() } }
        item { Box(Modifier.springIn(entrance, 4)) { BurgerLog() } }

        item { Box(Modifier.springIn(entrance, 5)) { SectionHeader("Too hot") } }
        item { Box(Modifier.springIn(entrance, 5)) {
            SnowToggle(GroupPosition.Single, on, R.drawable.ms_device_thermostat, "Melt the keyboard",
                "From ${heatLabel(HeatZone.Melting.from)} the keys melt like ice cream. Turn it down and they set again. You can still type on them",
                settings.heatMelts) { v -> onChange { it.copy(heatMelts = v) } }
        } }

        item { Box(Modifier.springIn(entrance, 6)) { SectionHeader("What each temperature does") } }
        val now = HeatZone.of(settings.heatTemp)
        HeatZone.entries.forEachIndexed { i, zone ->
            item { Box(Modifier.springIn(entrance, 6)) {
                val position = when (i) { 0 -> GroupPosition.First; HeatZone.entries.lastIndex -> GroupPosition.Last; else -> GroupPosition.Middle }
                ZoneRow(position, zone, on && zone == now, on) {
                    // The middle of the zone, or a little way into it for the last one.
                    val next = HeatZone.entries.getOrNull(i + 1)?.from ?: (zone.from + 300f)
                    onChange { it.copy(heatTemp = ((zone.from + next) / 10f).toInt() * 5f) }
                }
            } }
        }
    }
}

@Composable
private fun Temperature(settings: KeyboardSettings, onChange: (Float) -> Unit) {
    val saved = sliderAt(settings.heatTemp)
    var live by remember(saved) { mutableFloatStateOf(saved) }
    val temp = if (live == saved) settings.heatTemp else tempAt(live)
    val zone = HeatZone.of(temp)
    Group(position = GroupPosition.Last) {
        Column(Modifier.alpha(if (settings.heatOn) 1f else 0.5f)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.weight(1f)) { SettingTitle(R.drawable.ms_device_thermostat, zone.title) }
                Text(heatLabel(temp), style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
            }
            SettingSubtitle(zone.about)
            Slider(
                value = live,
                onValueChange = { live = it },
                onValueChangeFinished = { onChange(tempAt(live)) },
                valueRange = 0f..1f,
                enabled = settings.heatOn,
                modifier = Modifier.padding(start = 26.dp),
            )
        }
    }
}

@Composable
private fun HowToCook() {
    Group(position = GroupPosition.Middle) {
        SettingTitle(R.drawable.ms_info, "How to cook")
        Column(Modifier.padding(start = 34.dp, top = 6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            listOf(
                "Set the keyboard to around 200 °C and open Grill in the toolbar.",
                "Tap the keys to drop a burger. Tap it to flip it, or drag it around.",
                "Watch the middle's temperature and the crust: about 13 seconds a side at 200 °C is medium.",
                "Rare wants a hotter grill for less time. Well done wants a cooler one for longer.",
                "Add cheese after the last flip, or it sticks to the keys.",
                "Serve it to get scored against the order.",
            ).forEachIndexed { i, step ->
                Text("${i + 1}. $step", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}

@Composable
private fun BurgerLog() {
    val context = LocalContext.current
    var totals by remember { mutableStateOf(GrillLog.totals(context)) }
    // You can cook in the box above, so look again whenever something is served.
    val served = com.rigatoni534.pastaboard.ime.Grill.served
    androidx.compose.runtime.LaunchedEffect(served) { totals = GrillLog.totals(context) }
    Group(position = GroupPosition.Last) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                SettingTitle(R.drawable.ms_emoji_events, "Your burgers")
                SettingSubtitle(
                    if (totals.served == 0) "None served yet"
                    else "${totals.served} served · best ${totals.best}/100 · average ${totals.average}\n${totals.perfect} perfect, ${totals.charcoal} turned to charcoal",
                )
            }
            if (totals.served > 0) TextButton(onClick = {
                GrillLog.reset(context)
                totals = GrillLog.totals(context)
            }) { Text("Reset") }
        }
    }
}

@Composable
private fun ZoneRow(position: GroupPosition, zone: HeatZone, current: Boolean, enabled: Boolean, onPick: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    Group(position = position, onClick = if (enabled) onPick else null) {
        Row(Modifier.alpha(if (enabled) 1f else 0.5f), verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(22.dp).clip(CircleShape).background(heatColor(zone.from + 40f).compositeOver(colors.surfaceContainerHighest)))
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(zone.title, style = MaterialTheme.typography.titleMedium, color = if (current) colors.primary else colors.onSurface)
                Text(zone.about, style = MaterialTheme.typography.bodyMedium, color = colors.onSurfaceVariant)
            }
            Spacer(Modifier.width(8.dp))
            Text(if (current) "Now" else "${zone.from.toInt()} °C+", style = MaterialTheme.typography.labelLarge, color = if (current) colors.primary else colors.onSurfaceVariant)
        }
    }
}
