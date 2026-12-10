@file:OptIn(ExperimentalMaterial3ExpressiveApi::class, ExperimentalMaterial3Api::class)

package com.rigatoni534.pastaboard.extras

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LargeFlexibleTopAppBar
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import com.rigatoni534.pastaboard.R
import com.rigatoni534.pastaboard.settings.ExpressiveSwitch
import com.rigatoni534.pastaboard.settings.Group
import com.rigatoni534.pastaboard.settings.GroupPosition
import com.rigatoni534.pastaboard.settings.KeyboardSettings
import com.rigatoni534.pastaboard.settings.SectionHeader
import com.rigatoni534.pastaboard.settings.SettingSubtitle
import com.rigatoni534.pastaboard.settings.SettingTitle
import com.rigatoni534.pastaboard.settings.rememberEntrance
import com.rigatoni534.pastaboard.settings.springIn

/** Extras: just-for-fun things, like seasonal snow. */
@Composable
fun ExtrasScreen(settings: KeyboardSettings, onChange: ((KeyboardSettings) -> KeyboardSettings) -> Unit, onBack: () -> Unit) {
    BackHandler(onBack = onBack)
    val scrollBehavior = TopAppBarDefaults.exitUntilCollapsedScrollBehavior()
    val season = snowSeason()
    Scaffold(
        modifier = Modifier.nestedScroll(scrollBehavior.nestedScrollConnection),
        contentWindowInsets = WindowInsets.safeDrawing.only(WindowInsetsSides.Top + WindowInsetsSides.Horizontal),
        topBar = {
            LargeFlexibleTopAppBar(
                title = { Text("Extras") },
                subtitle = { Text("Just for fun") },
                navigationIcon = { IconButton(onClick = onBack) { Icon(painterResource(R.drawable.ms_arrow_back), "Back") } },
                scrollBehavior = scrollBehavior,
            )
        },
    ) { padding ->
        val entrance = rememberEntrance()
        LazyColumn(
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = padding.calculateTopPadding() + 8.dp, bottom = 32.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            item { Box(Modifier.springIn(entrance, 0)) { SectionHeader("Seasonal") } }
            item { Box(Modifier.springIn(entrance, 1)) {
                val on = settings.snowfall && season
                Group(position = GroupPosition.First, onClick = if (season) ({ onChange { it.copy(snowfall = !it.snowfall) } }) else null) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f).alpha(if (season) 1f else 0.5f)) {
                            SettingTitle(R.drawable.ms_ac_unit, "Snowfall")
                            SettingSubtitle(
                                if (season) "Snow falls over the app. Tilt your phone and it follows; shake it to send the snow flying."
                                else "Only available from December 1 to February 1",
                            )
                        }
                        if (season) ExpressiveSwitch(on) { v -> onChange { it.copy(snowfall = v) } }
                        else Switch(checked = false, onCheckedChange = null, enabled = false)
                    }
                }
            } }
            item { Box(Modifier.springIn(entrance, 2)) {
                val enabled = season && settings.snowfall
                Group(position = GroupPosition.Last, onClick = if (enabled) ({ onChange { it.copy(snowPile = !it.snowPile) } }) else null) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f).alpha(if (enabled) 1f else 0.5f)) {
                            SettingTitle(R.drawable.ms_height, "Let it pile up")
                            SettingSubtitle("Snow builds up along the bottom and slides around when you tilt. Turn the phone over to dump it.")
                        }
                        if (enabled) ExpressiveSwitch(settings.snowPile) { v -> onChange { it.copy(snowPile = v) } }
                        else Switch(checked = settings.snowPile, onCheckedChange = null, enabled = false)
                    }
                }
            } }
            item { Box(Modifier.springIn(entrance, 3)) {
                Text(
                    "More extras show up here over time.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(start = 8.dp, top = 16.dp),
                )
            } }
        }
    }
}
