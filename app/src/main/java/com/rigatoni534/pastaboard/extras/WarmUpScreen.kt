package com.rigatoni534.pastaboard.extras

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.rigatoni534.pastaboard.R
import com.rigatoni534.pastaboard.ime.MaxHeatTemp
import com.rigatoni534.pastaboard.ime.MinHeatTemp
import com.rigatoni534.pastaboard.ime.heatLabel
import com.rigatoni534.pastaboard.ime.heatName
import com.rigatoni534.pastaboard.settings.GroupPosition
import com.rigatoni534.pastaboard.settings.KeyboardSettings
import com.rigatoni534.pastaboard.settings.springIn

/** More → Warming up the keyboard: makes the keyboard glow red hot, at the temperature you pick. */
@Composable
fun WarmUpScreen(settings: KeyboardSettings, onChange: ((KeyboardSettings) -> KeyboardSettings) -> Unit, onBack: () -> Unit) {
    var text by rememberSaveable { mutableStateOf("") }
    MorePage("Warming up the keyboard", "Careful, it's hot", onBack) { entrance ->
        item { Box(Modifier.springIn(entrance, 0)) {
            SnowToggle(GroupPosition.First, true, R.drawable.ms_keyboard, "Heat the keyboard",
                "It starts cold and warms up every time it opens", settings.heatOn) { v -> onChange { it.copy(heatOn = v) } }
        } }
        item { Box(Modifier.springIn(entrance, 1)) {
            SnowSlider(GroupPosition.Last, settings.heatOn, R.drawable.ms_height, heatName(settings.heatTemp), settings.heatTemp,
                MinHeatTemp..MaxHeatTemp, ::heatLabel) { v -> onChange { it.copy(heatTemp = v) } }
        } }
        item { Box(Modifier.springIn(entrance, 2)) {
            OutlinedTextField(
                value = text,
                onValueChange = { text = it },
                label = { Text("Try it here") },
                modifier = Modifier.fillMaxWidth().padding(top = 12.dp),
            )
        } }
    }
}
