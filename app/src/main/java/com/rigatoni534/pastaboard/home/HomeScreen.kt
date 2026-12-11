@file:OptIn(ExperimentalMaterial3ExpressiveApi::class, ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)

package com.rigatoni534.pastaboard.home

import com.rigatoni534.pastaboard.ui.glass.glassBackground

import androidx.annotation.DrawableRes
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import com.kyant.backdrop.backdrops.layerBackdrop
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
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import com.rigatoni534.pastaboard.ui.glass.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import com.rigatoni534.pastaboard.ui.glass.FilterChip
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
import com.rigatoni534.pastaboard.ui.glass.TextButton
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.toShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.rigatoni534.pastaboard.R
import com.rigatoni534.pastaboard.ui.smartTap
import com.rigatoni534.pastaboard.modules.ModuleStore
import com.rigatoni534.pastaboard.settings.ExpressiveSwitch
import com.rigatoni534.pastaboard.settings.Group
import com.rigatoni534.pastaboard.settings.GroupPosition
import com.rigatoni534.pastaboard.settings.KeyboardSettings
import com.rigatoni534.pastaboard.settings.SectionHeader
import com.rigatoni534.pastaboard.settings.SettingSubtitle
import com.rigatoni534.pastaboard.settings.SettingTitle
import com.rigatoni534.pastaboard.settings.ThemeModeButtons
import com.rigatoni534.pastaboard.settings.rememberEntrance
import com.rigatoni534.pastaboard.settings.springIn
import com.rigatoni534.pastaboard.setup.ImeStatus
import com.rigatoni534.pastaboard.stats.DayStats
import com.rigatoni534.pastaboard.stats.StatsSnapshot
import com.rigatoni534.pastaboard.stats.TypingStats
import com.rigatoni534.pastaboard.stats.rememberTypingStats
import java.text.NumberFormat
import java.time.format.TextStyle
import java.util.Locale

/** Quick settings you can put on Home. */
private enum class QuickSetting(val id: String, val label: String, @param:DrawableRes val icon: Int) {
    Theme("theme", "Theme", R.drawable.ms_dark_mode),
    Popup("popup", "Popup on key press", R.drawable.ms_chat_bubble),
    Autocorrect("autocorrect", "Autocorrect", R.drawable.ms_spellcheck),
    Suggestions("suggestions", "Suggestions", R.drawable.ms_notes),
    Learn("learn", "Learn from my typing", R.drawable.ms_touch_app),
    NumberRow("numberRow", "Number row", R.drawable.ms_dialpad),
    Ultra("ultra", "Ultra Expressive", R.drawable.ms_auto_awesome),
    Trainer("trainer", "Touch trainer", R.drawable.ms_model_training),
    ;

    companion object {
        fun byId(id: String) = entries.firstOrNull { it.id == id }
    }
}

/**
 * Home: floating shapes in the background, keyboard status, today's typing and the week, your
 * modules, and the quick settings you pick.
 */
@Composable
fun HomeScreen(
    settings: KeyboardSettings,
    status: ImeStatus,
    onChange: ((KeyboardSettings) -> KeyboardSettings) -> Unit,
    onSetup: () -> Unit,
    onOpenTrainer: () -> Unit,
    onOpenModules: () -> Unit,
    onOpenStats: () -> Unit = {},
    onOpenWrapped: () -> Unit = {},
) {
    val scrollBehavior = TopAppBarDefaults.exitUntilCollapsedScrollBehavior()
    var editing by rememberSaveable { mutableStateOf(false) }
    val entrance = rememberEntrance()
    // In glass mode the shapes get their own layer so the cards on top bend and blur them.
    val outerGlass = com.rigatoni534.pastaboard.ui.LocalLiquidGlass.current
    val homeLayer = outerGlass?.let { com.kyant.backdrop.backdrops.rememberLayerBackdrop() }
    Box(Modifier.fillMaxSize()) {
        if (homeLayer != null) {
            Box(Modifier.fillMaxSize().layerBackdrop(homeLayer).background(com.rigatoni534.pastaboard.ui.LocalGlassBase.current)) {
                // Under glass the shapes are the point: full colour, all the way down the page.
                BouncingShapes(Modifier.fillMaxSize(), config = ExpressiveConfig.Home.copy(opacity = 1.6f), running = !com.rigatoni534.pastaboard.ui.LocalTabsCovered.current)
            }
        } else {
            BouncingShapes(Modifier.fillMaxSize(), fadeFrom = 0.18f, running = !com.rigatoni534.pastaboard.ui.LocalTabsCovered.current)
        }
        androidx.compose.runtime.CompositionLocalProvider(com.rigatoni534.pastaboard.ui.LocalLiquidGlass provides (homeLayer ?: outerGlass)) {
        Scaffold(
            modifier = Modifier.nestedScroll(scrollBehavior.nestedScrollConnection),
            containerColor = Color.Transparent,
            contentWindowInsets = WindowInsets.safeDrawing.only(WindowInsetsSides.Top + WindowInsetsSides.Horizontal),
            topBar = {
                LargeFlexibleTopAppBar(
                    title = { Text("Pastaboard") },
                    subtitle = { Text(if (status.enabled && status.selected) "Your keyboard is ready" else "Almost set up") },
                    colors = TopAppBarDefaults.topAppBarColors(containerColor = Color.Transparent),
                    scrollBehavior = scrollBehavior,
                )
            },
        ) { padding ->
            LazyColumn(
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = padding.calculateTopPadding() + 8.dp, bottom = 24.dp + com.rigatoni534.pastaboard.ui.LocalBottomBarSpace.current),
                verticalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                if (!status.enabled || !status.selected) {
                    item { Box(Modifier.springIn(entrance, 0)) { SetupBanner(status, onSetup) } }
                }

                if (settings.statsEnabled && com.rigatoni534.pastaboard.stats.wrappedOpen()) {
                    item { Box(Modifier.springIn(entrance, 0)) { WrappedBanner(onOpenWrapped) } }
                }
                item { Box(Modifier.springIn(entrance, 1)) {
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.Bottom) {
                        Box(Modifier.weight(1f)) { SectionHeader("Your typing") }
                        if (settings.statsEnabled) {
                            TextButton(onClick = onOpenStats, modifier = Modifier.offset(y = 2.dp).smartTap()) {
                                Text("All stats")
                                Spacer(Modifier.width(6.dp))
                                Icon(painterResource(R.drawable.ms_arrow_forward), null, Modifier.size(18.dp))
                            }
                        }
                    }
                } }
                item { Box(Modifier.springIn(entrance, 2)) {
                    if (settings.statsEnabled) {
                        StatsCard(onOpenStats)
                    } else {
                        Group(position = GroupPosition.Single, onClick = { onChange { it.copy(statsEnabled = true) } }) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Column(Modifier.weight(1f)) {
                                    SettingTitle(R.drawable.ms_bar_chart, "Typing stats")
                                    SettingSubtitle("See how much you type each day. Only counts are saved, on this phone.")
                                }
                                ExpressiveSwitch(false) { onChange { s -> s.copy(statsEnabled = true) } }
                            }
                        }
                    }
                } }

                item { Box(Modifier.springIn(entrance, 3)) { SectionHeader("Modules") } }
                item { Box(Modifier.springIn(entrance, 4)) { ModulesCard(onOpenModules) } }

                item { Box(Modifier.springIn(entrance, 5)) {
                    // Bottom-aligned so the button lines up with the header text, not its top padding.
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.Bottom) {
                        Box(Modifier.weight(1f)) { SectionHeader("Quick settings") }
                        TextButton(onClick = { editing = true }, modifier = Modifier.offset(y = 2.dp)) {
                            Icon(painterResource(R.drawable.ms_edit), null, Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Edit")
                        }
                    }
                } }
                val quick = settings.homeQuick.mapNotNull(QuickSetting::byId)
                if (quick.isEmpty()) {
                    item { Box(Modifier.springIn(entrance, 6)) {
                        Text(
                            "No quick settings yet. Tap Edit to add some.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(8.dp),
                        )
                    } }
                }
                quick.forEachIndexed { i, q ->
                    val position = when {
                        quick.size == 1 -> GroupPosition.Single
                        i == 0 -> GroupPosition.First
                        i == quick.lastIndex -> GroupPosition.Last
                        else -> GroupPosition.Middle
                    }
                    item(key = q.id) { Box(Modifier.animateItem().springIn(entrance, 7 + i)) { QuickSettingRow(q, position, settings, onChange, onOpenTrainer) } }
                }

                item { Box(Modifier.springIn(entrance, 8 + quick.size)) {
                    var text by rememberSaveable { mutableStateOf("") }
                    OutlinedTextField(
                        value = text,
                        onValueChange = { text = it },
                        label = { Text("Try your keyboard") },
                        shape = MaterialTheme.shapes.large,
                        modifier = Modifier.fillMaxWidth().padding(top = 20.dp),
                    )
                } }
            }
        }
    }
    }
    if (editing) {
        QuickSettingsEditor(settings.homeQuick, onDone = { editing = false }) { ids -> onChange { it.copy(homeQuick = ids) } }
    }
}

/** From Christmas to New Year's Eve: this year's Wrapped is ready. */
@Composable
private fun WrappedBanner(onOpen: () -> Unit) {
    val year = java.time.LocalDate.now().year
    Surface(
        onClick = onOpen,
        shape = RoundedCornerShape(28.dp),
        color = Color(0xFF14664A),
        contentColor = Color.White,
        modifier = Modifier.fillMaxWidth().padding(bottom = 8.dp).smartTap(Color(0xFF14664A)),
    ) {
        Row(Modifier.padding(20.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(52.dp).clip(MaterialShapes.Cookie12Sided.toShape()).background(Color(0xFFB3263A)), contentAlignment = Alignment.Center) {
                Icon(painterResource(R.drawable.ms_redeem), null, tint = Color.White)
            }
            Spacer(Modifier.width(16.dp))
            Column(Modifier.weight(1f)) {
                Text("Merry Christmas! 🎄", style = MaterialTheme.typography.titleMediumEmphasized)
                Text("Your Pastaboard Wrapped $year is ready. Tap to unwrap.", style = MaterialTheme.typography.bodyMedium, color = Color.White.copy(alpha = 0.85f))
            }
        }
    }
}

@Composable
private fun SetupBanner(status: ImeStatus, onSetup: () -> Unit) {
    Surface(shape = RoundedCornerShape(24.dp), color = MaterialTheme.colorScheme.primaryContainer, modifier = Modifier.fillMaxWidth().padding(bottom = 12.dp)) {
        Column(Modifier.padding(20.dp)) {
            Text("Pastaboard isn't your keyboard yet", style = MaterialTheme.typography.titleMediumEmphasized)
            Text(
                if (!status.enabled) "Turn it on in your keyboard list to start typing." else "Pick Pastaboard from the keyboard chooser.",
                style = MaterialTheme.typography.bodyMedium,
                modifier = Modifier.padding(top = 4.dp, bottom = 12.dp),
            )
            Button(onClick = onSetup) { Text("Finish setup") }
        }
    }
}

@Composable
private fun StatsCard(onOpenStats: () -> Unit) {
    val stats = rememberTypingStats()
    val context = LocalContext.current
    val today = stats.today
    val nf = NumberFormat.getIntegerInstance()
    Column {
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            StatTile(today?.words ?: 0, nf::format, "words today", R.drawable.ms_notes_fill, MaterialShapes.Cookie9Sided.toShape(), 0, Modifier.weight(1f))
            StatTile(today?.letters ?: 0, nf::format, "letters today", R.drawable.ms_text_fields_fill, MaterialShapes.Clover4Leaf.toShape(), 1, Modifier.weight(1f))
            StatTile(today?.typingMillis ?: 0, ::formatDuration, "typing today", R.drawable.ms_timer_fill, MaterialShapes.SoftBurst.toShape(), 2, Modifier.weight(1f))
        }
        Spacer(Modifier.height(8.dp))
        WeekChart(stats, onOpenStats)
        Row(Modifier.fillMaxWidth().padding(top = 4.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(
                "All time: ${nf.format(stats.words)} words · ${formatDuration(stats.typingMillis)}",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.weight(1f).padding(start = 8.dp),
            )
            TextButton(onClick = { TypingStats.reset(context) }) { Text("Reset") }
        }
    }
}

/** Words per day for the last week, today highlighted. */
@Composable
private fun WeekChart(stats: StatsSnapshot, onOpen: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    val maxWords = (stats.days.maxOfOrNull { it.words } ?: 0L).coerceAtLeast(1L)
    Surface(onClick = onOpen, shape = RoundedCornerShape(24.dp), color = com.rigatoni534.pastaboard.ui.glassColor(colors.surfaceContainer), modifier = Modifier.fillMaxWidth().then(with(com.rigatoni534.pastaboard.ui.LiquidGlassShapes) { Modifier.glass(RoundedCornerShape(24.dp)) }).smartTap(colors.surfaceContainerHigh)) {
        Column(Modifier.padding(16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("Words this week", style = MaterialTheme.typography.titleSmall, modifier = Modifier.weight(1f))
                // The way into the full stats: all time, any year, month, week or day.
                Box(
                    Modifier.size(32.dp).clip(MaterialShapes.Cookie6Sided.toShape()).glassBackground(colors.primaryContainer, MaterialShapes.Cookie6Sided.toShape()),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(painterResource(R.drawable.ms_arrow_forward), "All stats", tint = colors.onPrimaryContainer, modifier = Modifier.size(18.dp))
                }
            }
            Spacer(Modifier.height(4.dp))
            Row(Modifier.fillMaxWidth().height(120.dp), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.Bottom) {
                stats.days.forEachIndexed { i, day -> DayBar(day, maxWords, isToday = i == stats.days.lastIndex, index = i, Modifier.weight(1f)) }
            }
        }
    }
}

@Composable
private fun DayBar(day: DayStats, maxWords: Long, isToday: Boolean, index: Int, modifier: Modifier) {
    val colors = MaterialTheme.colorScheme
    // Bars spring up one after another, and resize smoothly when the numbers change.
    val grow = remember { Animatable(0f) }
    val spatial = MaterialTheme.motionScheme.slowSpatialSpec<Float>()
    val target = (day.words.toFloat() / maxWords).coerceIn(0.04f, 1f)
    LaunchedEffect(target) {
        if (grow.value == 0f) kotlinx.coroutines.delay(200L + index * 50L)
        grow.animateTo(target, spatial)
    }
    Column(modifier.fillMaxHeight(), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Bottom) {
        Text(
            if (day.words > 0) compact(day.words) else "",
            style = MaterialTheme.typography.labelSmall,
            color = colors.onSurfaceVariant,
        )
        val fraction = grow.value.coerceIn(0.001f, 1.2f)
        Box(
            Modifier
                .padding(vertical = 4.dp)
                .fillMaxWidth()
                .fillMaxHeight(fraction * 0.7f)
                .clip(RoundedCornerShape(topStart = 8.dp, topEnd = 8.dp, bottomStart = 4.dp, bottomEnd = 4.dp))
                .background(if (isToday) colors.primary else colors.primaryContainer),
        )
        Text(
            day.date.dayOfWeek.getDisplayName(TextStyle.NARROW, LocalConfiguration.current.locales[0] ?: Locale.getDefault()),
            style = MaterialTheme.typography.labelMedium,
            color = if (isToday) colors.primary else colors.onSurfaceVariant,
        )
    }
}

@Composable
private fun ModulesCard(onOpenModules: () -> Unit) {
    // Reading the version keeps the counts current when modules change.
    val version = ModuleStore.version
    val all = remember(version) { ModuleStore.all() }
    val on = all.count { it.enabled }
    Group(position = GroupPosition.Single, onClick = onOpenModules) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                Modifier.size(48.dp).clip(MaterialShapes.Cookie6Sided.toShape()).glassBackground(MaterialTheme.colorScheme.tertiaryContainer, MaterialShapes.Cookie6Sided.toShape()),
                contentAlignment = Alignment.Center,
            ) {
                Text("${all.size}", style = MaterialTheme.typography.titleLargeEmphasized, color = MaterialTheme.colorScheme.onTertiaryContainer)
            }
            Spacer(Modifier.width(16.dp))
            Column(Modifier.weight(1f)) {
                Text(
                    if (all.isEmpty()) "No modules yet" else "${all.size} module${if (all.size == 1) "" else "s"} installed",
                    style = MaterialTheme.typography.titleMedium,
                )
                Text(
                    if (all.isEmpty()) "Add features to your keyboard" else "$on turned on",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Icon(painterResource(R.drawable.ms_arrow_forward), null, tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(20.dp))
        }
    }
}

@Composable
private fun QuickSettingRow(
    q: QuickSetting,
    position: GroupPosition,
    settings: KeyboardSettings,
    onChange: ((KeyboardSettings) -> KeyboardSettings) -> Unit,
    onOpenTrainer: () -> Unit,
) {
    when (q) {
        QuickSetting.Theme -> Group(position = position) {
            SettingTitle(q.icon, q.label)
            Spacer(Modifier.height(12.dp))
            ThemeModeButtons(settings.themeMode) { mode -> onChange { it.copy(themeMode = mode) } }
        }
        QuickSetting.Trainer -> Group(position = position, onClick = onOpenTrainer) {
            SettingTitle(q.icon, q.label)
            SettingSubtitle("Tune your hitboxes in a minute")
        }
        else -> {
            val checked = when (q) {
                QuickSetting.Popup -> settings.keyPopup
                QuickSetting.Autocorrect -> settings.autocorrect
                QuickSetting.Suggestions -> settings.suggestions
                QuickSetting.Learn -> settings.learnFromTyping
                QuickSetting.NumberRow -> settings.numberRow
                QuickSetting.Ultra -> settings.ultraExpressive
            }
            val set: (KeyboardSettings, Boolean) -> KeyboardSettings = { s, v ->
                when (q) {
                    QuickSetting.Popup -> s.copy(keyPopup = v)
                    QuickSetting.Autocorrect -> s.copy(autocorrect = v)
                    QuickSetting.Suggestions -> s.copy(suggestions = v)
                    QuickSetting.Learn -> s.copy(learnFromTyping = v)
                    QuickSetting.NumberRow -> s.copy(numberRow = v)
                    QuickSetting.Ultra -> s.copy(ultraExpressive = v, ultraMax = if (v) s.ultraMax else false)
                }
            }
            Group(position = position, onClick = { onChange { set(it, !checked) } }) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    SettingTitle(q.icon, q.label, Modifier.weight(1f))
                    ExpressiveSwitch(checked) { v -> onChange { set(it, v) } }
                }
            }
        }
    }
}

/** Pick which quick settings show on Home (in the order you tap them). */
@Composable
private fun QuickSettingsEditor(current: List<String>, onDone: () -> Unit, onChange: (List<String>) -> Unit) {
    ModalBottomSheet(onDismissRequest = onDone) {
        Column(Modifier.fillMaxWidth().navigationBarsPadding().padding(horizontal = 24.dp, vertical = 8.dp)) {
            Text("Quick settings on Home", style = MaterialTheme.typography.headlineSmallEmphasized)
            Text(
                "Tap to add or remove. They show in the order you add them.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(top = 4.dp, bottom = 12.dp),
            )
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                QuickSetting.entries.forEach { q ->
                    val on = q.id in current
                    FilterChip(
                        selected = on,
                        onClick = { onChange(if (on) current - q.id else current + q.id) },
                        label = { Text(q.label) },
                        leadingIcon = { Icon(painterResource(q.icon), null, Modifier.size(18.dp)) },
                    )
                }
            }
            Spacer(Modifier.height(16.dp))
            Button(onClick = onDone, modifier = Modifier.align(Alignment.End)) { Text("Done") }
            Spacer(Modifier.height(12.dp))
        }
    }
}

/** A number that counts up from zero when it first shows, then rolls to each new value. */
@Composable
private fun rememberCountUp(target: Long, delayMillis: Long = 0): Long {
    val value = remember { Animatable(0f) }
    LaunchedEffect(target) {
        if (value.value == 0f && delayMillis > 0) kotlinx.coroutines.delay(delayMillis)
        value.animateTo(target.toFloat(), tween(900, easing = FastOutSlowInEasing))
    }
    return value.value.toLong()
}

@Composable
private fun StatTile(value: Long, format: (Long) -> String, label: String, @DrawableRes icon: Int, shape: Shape, index: Int, modifier: Modifier) {
    val colors = MaterialTheme.colorScheme
    val shown = rememberCountUp(value, 150L + index * 90L)
    // The icon's shape pops in and settles with a little turn.
    val pop = remember { Animatable(0f) }
    val spatial = MaterialTheme.motionScheme.slowSpatialSpec<Float>()
    LaunchedEffect(Unit) {
        kotlinx.coroutines.delay(100L + index * 90L)
        pop.animateTo(1f, spatial)
    }
    Surface(shape = RoundedCornerShape(24.dp), color = com.rigatoni534.pastaboard.ui.glassColor(colors.surfaceContainer), modifier = modifier.then(with(com.rigatoni534.pastaboard.ui.LiquidGlassShapes) { Modifier.glass(RoundedCornerShape(24.dp)) })) {
        Column(Modifier.padding(vertical = 18.dp, horizontal = 8.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Box(
                Modifier
                    .size(44.dp)
                    .graphicsLayer {
                        scaleX = 0.4f + 0.6f * pop.value
                        scaleY = 0.4f + 0.6f * pop.value
                        rotationZ = (1f - pop.value) * -60f
                    }
                    .clip(shape)
                    .glassBackground(colors.primaryContainer, shape),
                contentAlignment = Alignment.Center,
            ) {
                Icon(painterResource(icon), null, tint = colors.onPrimaryContainer, modifier = Modifier.size(22.dp))
            }
            Spacer(Modifier.height(10.dp))
            Text(format(shown), style = MaterialTheme.typography.headlineSmallEmphasized, maxLines = 1, textAlign = TextAlign.Center)
            Text(label, style = MaterialTheme.typography.labelMedium, color = colors.onSurfaceVariant, textAlign = TextAlign.Center)
        }
    }
}

private fun compact(n: Long): String = when {
    n >= 1_000_000 -> "%.1fM".format(n / 1_000_000f)
    n >= 1_000 -> "%.1fk".format(n / 1_000f)
    else -> n.toString()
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
