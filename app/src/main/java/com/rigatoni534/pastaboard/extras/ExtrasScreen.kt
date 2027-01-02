@file:OptIn(ExperimentalMaterial3ExpressiveApi::class, ExperimentalMaterial3Api::class)

package com.rigatoni534.pastaboard.extras

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import com.rigatoni534.pastaboard.ui.glass.IconButton
import com.rigatoni534.pastaboard.ui.glass.LargeFlexibleTopAppBar
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import com.rigatoni534.pastaboard.ui.glass.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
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
            val enabled = season && settings.snowfall
            item { Box(Modifier.springIn(entrance, 2)) {
                SnowToggle(GroupPosition.Middle, enabled, R.drawable.ms_keyboard, "Snow on the keyboard",
                    "It snows on your keyboard too, and piles up under the keys", settings.snowKeyboard) { v -> onChange { it.copy(snowKeyboard = v) } }
            } }
            item { Box(Modifier.springIn(entrance, 3)) {
                SnowSlider(GroupPosition.Middle, enabled, R.drawable.ms_timer, "Snowfall speed", settings.snowSpeed, 0.3f..2.5f,
                    { "${"%.1f".format(it)}×" }) { v -> onChange { it.copy(snowSpeed = v) } }
            } }
            item { Box(Modifier.springIn(entrance, 4)) {
                SnowSlider(GroupPosition.Last, enabled, R.drawable.ms_cloud, "Snowfall rate", settings.snowRate, 0.2f..2.3f,
                    { when { it < 0.5f -> "A few flakes"; it < 0.9f -> "Light"; it < 1.3f -> "Normal"; it < 1.7f -> "Heavy"; it < SuperstormFrom -> "Blizzard"; else -> "Superstorm" } }) { v -> onChange { it.copy(snowRate = v) } }
            } }
            item { Box(Modifier.springIn(entrance, 5)) { SectionHeader("Snow on the ground") } }
            item { Box(Modifier.springIn(entrance, 6)) {
                SnowToggle(GroupPosition.First, enabled, R.drawable.ms_height, "Let it pile up",
                    "Snow builds up along the bottom and slides around when you tilt. With Keep it between visits on, it never stops piling up", settings.snowPile) { v -> onChange { it.copy(snowPile = v) } }
            } }
            val piling = enabled && settings.snowPile
            item { Box(Modifier.springIn(entrance, 7)) {
                SnowToggle(GroupPosition.Middle, piling, R.drawable.ms_history, "Keep it between visits",
                    "The snow is still there next time. It can build up anywhere, as high as it likes, and slides wherever gravity pulls it", settings.snowKeep) { v -> onChange { it.copy(snowKeep = v) } }
            } }
            item { Box(Modifier.springIn(entrance, 8)) {
                SnowToggle(GroupPosition.Middle, piling, R.drawable.ms_lock, "Snow stays put",
                    "Shaking or turning the phone over won't get rid of it. It still slides around when you tilt.", settings.snowStick) { v -> onChange { it.copy(snowStick = v) } }
            } }
            item { Box(Modifier.springIn(entrance, 9)) {
                val context = androidx.compose.ui.platform.LocalContext.current
                Group(position = GroupPosition.Last, onClick = if (piling) ({ SnowBus.clearAll(context) }) else null) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f).alpha(if (piling) 1f else 0.5f)) {
                            SettingTitle(R.drawable.ms_delete, "Clear snow")
                            SettingSubtitle("Sweep away all the snow on the ground, in the app and on the keyboard")
                        }
                        com.rigatoni534.pastaboard.ui.glass.FilledTonalButton(onClick = { SnowBus.clearAll(context) }, enabled = piling) { Text("Clear") }
                    }
                }
            } }
            item { Box(Modifier.springIn(entrance, 10)) { SectionHeader("New Year") } }
            val newYear = newYearSeason()
            item { Box(Modifier.springIn(entrance, 10)) {
                SnowToggle(GroupPosition.First, newYear, R.drawable.ms_celebration, "Fireworks",
                    if (newYear) "Rockets climb over the app and burst into Material shapes in your theme's colors"
                    else "Only available from December 30 to January 2", settings.fireworks && newYear) { v -> onChange { it.copy(fireworks = v) } }
            } }
            item { Box(Modifier.springIn(entrance, 10)) {
                SnowToggle(GroupPosition.Middle, newYear && settings.fireworks, R.drawable.ms_keyboard, "Sparks as you type",
                    "Every key you press goes off like a tiny firework", settings.fireworksKeyboard) { v -> onChange { it.copy(fireworksKeyboard = v) } }
            } }
            item { Box(Modifier.springIn(entrance, 10)) {
                SnowSlider(GroupPosition.Last, newYear && settings.fireworks, R.drawable.ms_timer, "How many", settings.fireworksRate, 0.3f..3f,
                    { when { it < 0.7f -> "A few"; it < 1.5f -> "Normal"; it < 2.3f -> "Lots"; else -> "Grand finale" } }) { v -> onChange { it.copy(fireworksRate = v) } }
            } }
            item { Box(Modifier.springIn(entrance, 10)) {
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

@Composable
internal fun SnowToggle(
    position: GroupPosition,
    enabled: Boolean,
    icon: Int,
    title: String,
    subtitle: String,
    checked: Boolean,
    onChange: (Boolean) -> Unit,
) {
    Group(position = position, onClick = if (enabled) ({ onChange(!checked) }) else null) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f).alpha(if (enabled) 1f else 0.5f)) {
                SettingTitle(icon, title)
                SettingSubtitle(subtitle)
            }
            if (enabled) ExpressiveSwitch(checked, onChange)
            else Switch(checked = checked, onCheckedChange = null, enabled = false)
        }
    }
}

@Composable
internal fun SnowSlider(
    position: GroupPosition,
    enabled: Boolean,
    icon: Int,
    title: String,
    value: Float,
    range: ClosedFloatingPointRange<Float>,
    label: (Float) -> String,
    onChange: (Float) -> Unit,
) {
    var live by androidx.compose.runtime.remember(value) { androidx.compose.runtime.mutableFloatStateOf(value) }
    Group(position = position) {
        Column(Modifier.alpha(if (enabled) 1f else 0.5f)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.weight(1f)) { SettingTitle(icon, title) }
                Text(label(live), style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
            }
            com.rigatoni534.pastaboard.ui.glass.Slider(
                value = live,
                onValueChange = { live = it },
                onValueChangeFinished = { onChange(live) },
                valueRange = range,
                enabled = enabled,
                modifier = Modifier.padding(start = 26.dp),
            )
        }
    }
}


/** Liquid glass: on/off, where it shows, how it looks. */
@Composable
internal fun LiquidGlassSettings(settings: KeyboardSettings, onChange: ((KeyboardSettings) -> KeyboardSettings) -> Unit) {
    val glass = settings.liquidGlass
    val inApp = glass && settings.glassApp
    val tunable = glass && !settings.faithfulGlass
    androidx.compose.foundation.layout.Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        SnowToggle(GroupPosition.First, true, R.drawable.ms_auto_awesome, "Liquid glass",
            "Bars, buttons, keys and tools turn to glass that bends and blurs what's behind it. Bending needs Android 13 or newer.",
            settings.liquidGlass) { v -> onChange { it.copy(liquidGlass = v) } }
        SnowToggle(GroupPosition.Last, glass, R.drawable.ms_verified, "Faithful Liquid Glass",
            "Like Apple does it: glass only for navigation and controls, content stays solid, with Apple's look instead of the sliders below",
            settings.faithfulGlass) { v -> onChange { it.copy(faithfulGlass = v) } }

        SectionHeader("Where")
        SnowToggle(GroupPosition.First, glass, R.drawable.ms_keyboard, "Keyboard",
            "Glass keys and a glass toolbar", settings.glassKeyboard) { v -> onChange { it.copy(glassKeyboard = v) } }
        SnowToggle(GroupPosition.Middle, glass, R.drawable.ms_apps, "App",
            "Glass in the app at all. The switches below choose which parts", settings.glassApp) { v -> onChange { it.copy(glassApp = v) } }
        SnowToggle(GroupPosition.Middle, inApp, R.drawable.ms_home, "Home",
            "Glass cards over the bouncing shapes", settings.glassHome) { v -> onChange { it.copy(glassHome = v) } }
        SnowToggle(GroupPosition.Middle, inApp, R.drawable.ms_settings, "Other pages",
            "Settings, Modules, Train, More, Extras and the rest. Off, they're the usual solid Material 3, without the shapes behind",
            settings.glassPages) { v -> onChange { it.copy(glassPages = v) } }
        SnowToggle(GroupPosition.Middle, inApp && settings.glassPages, R.drawable.ms_wallpaper, "Shapes behind pages",
            "Still Material shapes behind the other pages, so the glass has something to bend",
            settings.glassShapes) { v -> onChange { it.copy(glassShapes = v) } }
        SnowToggle(GroupPosition.Middle, inApp, R.drawable.ms_more_horiz, "Tab bar",
            "A floating glass capsule. Off, it's the usual navigation bar", settings.glassTabBar) { v -> onChange { it.copy(glassTabBar = v) } }
        SnowToggle(GroupPosition.Last, inApp, R.drawable.ms_chat_bubble, "Popups",
            "Dialogs, sheets and menus as glass", settings.glassPopups) { v -> onChange { it.copy(glassPopups = v) } }

        SectionHeader("Look")
        SnowSlider(GroupPosition.First, tunable, R.drawable.ms_visibility, "Clarity", settings.glassClarity, 0f..1f,
            { when { it < 0.25f -> "Frosted"; it < 0.6f -> "Balanced"; it < 0.85f -> "Clear"; else -> "Crystal" } }) { v -> onChange { it.copy(glassClarity = v) } }
        SnowSlider(GroupPosition.Middle, tunable, R.drawable.ms_cloud, "Blur", settings.glassBlur, 0f..3f,
            { if (it < 0.05f) "None" else "${"%.1f".format(it)}×" }) { v -> onChange { it.copy(glassBlur = v) } }
        SnowSlider(GroupPosition.Middle, tunable, R.drawable.ms_brightness_auto, "Refraction", settings.glassBend, 0f..2.5f,
            { if (it < 0.05f) "Flat" else "${"%.1f".format(it)}×" }) { v -> onChange { it.copy(glassBend = v) } }
        SnowToggle(GroupPosition.Last, tunable, R.drawable.ms_palette, "Rainbow edges",
            "Colors split a little where the glass bends, like a real lens", settings.glassRainbow) { v -> onChange { it.copy(glassRainbow = v) } }
    }
}

/** A page opened from More, laid out like Extras: a big title bar with back, then a list. */
@Composable
internal fun MorePage(title: String, subtitle: String, onBack: () -> Unit, content: androidx.compose.foundation.lazy.LazyListScope.(entrance: com.rigatoni534.pastaboard.settings.Entrance) -> Unit) {
    val scrollBehavior = TopAppBarDefaults.exitUntilCollapsedScrollBehavior()
    BackHandler(onBack = onBack)
    Scaffold(
        modifier = Modifier.nestedScroll(scrollBehavior.nestedScrollConnection),
        contentWindowInsets = WindowInsets.safeDrawing.only(WindowInsetsSides.Top + WindowInsetsSides.Horizontal),
        topBar = {
            LargeFlexibleTopAppBar(
                title = { Text(title) },
                subtitle = { Text(subtitle) },
                navigationIcon = { IconButton(onClick = onBack) { Icon(painterResource(R.drawable.ms_arrow_back), "Back") } },
                scrollBehavior = scrollBehavior,
            )
        },
    ) { padding ->
        val entrance = rememberEntrance()
        LazyColumn(
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = padding.calculateTopPadding() + 8.dp, bottom = 32.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp),
        ) { content(entrance) }
    }
}

/** Apps that said hello through Better Together: allow them, and choose whether they get Share Song. */
@Composable
internal fun CoolIntegrationApps() {
    val context = androidx.compose.ui.platform.LocalContext.current
    val ci = com.rigatoni534.pastaboard.integrations.CoolIntegrations
    val version = ci.version
    val apps = androidx.compose.runtime.remember(version) { ci.apps(context) }
    if (apps.isEmpty()) {
        Text(
            "No apps yet. When an app that works with Better Together connects to Pastaboard, it shows up here for you to allow.",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 12.dp),
        )
        return
    }
    androidx.compose.foundation.layout.Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        apps.forEachIndexed { i, (pkg, access) ->
            val appName = androidx.compose.runtime.remember(pkg, version) { ci.appName(context, pkg) }
            val name = appName ?: pkg
            val allowed = access == com.rigatoni534.pastaboard.integrations.CoolIntegrations.Access.Allowed
            val first = i == 0
            SnowToggle(if (first) GroupPosition.First else GroupPosition.Middle, true, R.drawable.ms_apps, name,
                // The package too: any app can call itself anything, but not take another's package.
                (if (appName != null) "$pkg\n" else "") + when (access) {
                    com.rigatoni534.pastaboard.integrations.CoolIntegrations.Access.Allowed -> "Allowed: can tell Pastaboard what's playing"
                    com.rigatoni534.pastaboard.integrations.CoolIntegrations.Access.Pending -> "Wants to connect. Turn on to allow it"
                    com.rigatoni534.pastaboard.integrations.CoolIntegrations.Access.Blocked -> "Not allowed"
                },
                allowed) { v ->
                ci.setAccess(context, pkg, if (v) com.rigatoni534.pastaboard.integrations.CoolIntegrations.Access.Allowed else com.rigatoni534.pastaboard.integrations.CoolIntegrations.Access.Blocked)
            }
            SnowToggle(if (i == apps.lastIndex) GroupPosition.Last else GroupPosition.Middle, allowed, R.drawable.ms_share, "Share Song",
                "A Share Song button for the keyboard's toolbar, to share what $name is playing, and its audio file if it offers one",
                ci.shareSong(context, pkg)) { v -> ci.setShareSong(context, pkg, v) }
        }
    }
}

/** More → Developer options. */
@Composable
fun DeveloperScreen(onRedoSetup: () -> Unit, onLarpSetup: () -> Unit, onBack: () -> Unit) {
    MorePage("Developer options", "For testing Pastaboard", onBack) { entrance ->
        item { Box(Modifier.springIn(entrance, 0)) { SectionHeader("Setup") } }
        item { Box(Modifier.springIn(entrance, 1)) {
            Group(position = GroupPosition.First, onClick = onRedoSetup) {
                SettingTitle(R.drawable.ms_restart_alt, "Redo setup flow")
                SettingSubtitle("Go through setup again, for real")
            }
        } }
        item { Box(Modifier.springIn(entrance, 1)) {
            Group(position = GroupPosition.Last, onClick = onLarpSetup) {
                SettingTitle(R.drawable.ms_science_fill, "Redo setup flow (Larp)")
                SettingSubtitle("See every setup screen, even if Pastaboard is already on. Changes nothing.")
            }
        } }
    }
}
