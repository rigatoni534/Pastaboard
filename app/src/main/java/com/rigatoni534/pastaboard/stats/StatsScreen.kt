@file:OptIn(ExperimentalMaterial3ExpressiveApi::class, ExperimentalMaterial3Api::class)

package com.rigatoni534.pastaboard.stats

import com.rigatoni534.pastaboard.ui.glass.glassBackground

import androidx.activity.compose.BackHandler
import androidx.annotation.DrawableRes
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.DatePicker
import com.rigatoni534.pastaboard.ui.glass.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import com.rigatoni534.pastaboard.ui.glass.FilledTonalButton
import com.rigatoni534.pastaboard.ui.glass.FilterChip
import androidx.compose.material3.Icon
import com.rigatoni534.pastaboard.ui.glass.IconButton
import com.rigatoni534.pastaboard.ui.glass.LargeFlexibleTopAppBar
import androidx.compose.material3.MaterialShapes
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SelectableDates
import com.rigatoni534.pastaboard.ui.glass.Surface
import androidx.compose.material3.Text
import com.rigatoni534.pastaboard.ui.glass.TextButton
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.rememberDatePickerState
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
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.rigatoni534.pastaboard.R
import com.rigatoni534.pastaboard.settings.Group
import com.rigatoni534.pastaboard.settings.GroupPosition
import com.rigatoni534.pastaboard.settings.LabeledValue
import com.rigatoni534.pastaboard.settings.SectionHeader
import com.rigatoni534.pastaboard.settings.SettingSubtitle
import com.rigatoni534.pastaboard.settings.SettingTitle
import com.rigatoni534.pastaboard.settings.rememberEntrance
import com.rigatoni534.pastaboard.settings.springIn
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle

private enum class Metric(val label: String) { Words("Words"), Letters("Characters"), Time("Time") }

private fun DayStats.value(m: Metric) = when (m) {
    Metric.Words -> words
    Metric.Letters -> letters
    Metric.Time -> typingMillis
}

private fun Totals.value(m: Metric) = when (m) {
    Metric.Words -> words
    Metric.Letters -> letters
    Metric.Time -> millis
}

private fun Metric.format(v: Long) = if (this == Metric.Time) duration(v) else fmt(v)

/**
 * Everything about your typing: all time, or any year, month, week or day. Step through spans with
 * the arrows; tap the day to pick one from a calendar.
 */
@Composable
fun StatsScreen(onBack: () -> Unit, onOpenWrapped: (Int) -> Unit) {
    val history = rememberStatsHistory()
    val today = LocalDate.now()
    var range by rememberSaveable { mutableStateOf(StatsRange.Week) }
    var anchorDay by rememberSaveable { mutableStateOf(today.toEpochDay()) }
    var metric by rememberSaveable { mutableStateOf(Metric.Words) }
    var picking by remember { mutableStateOf(false) }
    val anchor = LocalDate.ofEpochDay(anchorDay)
    val scrollBehavior = TopAppBarDefaults.exitUntilCollapsedScrollBehavior()

    Scaffold(
        modifier = Modifier.nestedScroll(scrollBehavior.nestedScrollConnection),
        contentWindowInsets = WindowInsets.safeDrawing.only(WindowInsetsSides.Top + WindowInsetsSides.Horizontal),
        topBar = {
            LargeFlexibleTopAppBar(
                title = { Text("Your typing") },
                subtitle = { Text("Only counts, never what you typed") },
                navigationIcon = { IconButton(onClick = onBack) { Icon(painterResource(R.drawable.ms_arrow_back), "Back") } },
                scrollBehavior = scrollBehavior,
            )
        },
    ) { padding ->
        val entrance = rememberEntrance()
        val (from, to) = spanOf(range, anchor, history)
        val totals = remember(history, range, anchorDay) { Totals.of(history, from, to) }
        val allTime = remember(history) { Totals.of(history, LocalDate.MIN, LocalDate.MAX) }
        LazyColumn(
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = padding.calculateTopPadding() + 8.dp, bottom = 32.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            item { Box(Modifier.springIn(entrance, 0)) {
                Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    StatsRange.entries.forEach { r ->
                        FilterChip(selected = r == range, onClick = { range = r }, label = { Text(r.label) })
                    }
                }
            } }
            item { Box(Modifier.springIn(entrance, 1)) {
                SpanNavigator(
                    range = range,
                    label = spanLabel(range, anchor, history),
                    canBack = range != StatsRange.AllTime && (history.keys.minOrNull()?.let { step(range, anchor, -1) >= spanOf(range, it, history).first } ?: false),
                    canForward = range != StatsRange.AllTime && spanOf(range, step(range, anchor, 1), history).first <= today,
                    onStep = { by -> anchorDay = step(range, anchor, by).coerceAtMost(today).toEpochDay() },
                    onPick = { picking = true },
                    onToday = if (range != StatsRange.AllTime && (today < from || today > to)) ({ anchorDay = today.toEpochDay() }) else null,
                )
            } }
            item { Box(Modifier.springIn(entrance, 2)) {
                AnimatedContent(
                    targetState = Triple(range, anchorDay, totals),
                    transitionSpec = { fadeIn() togetherWith fadeOut() },
                    label = "totals",
                ) { (_, _, t) ->
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        BigTile(fmt(t.words), "words", R.drawable.ms_notes_fill, MaterialShapes.Cookie9Sided.toShape(), Modifier.weight(1f))
                        BigTile(fmt(t.letters), "characters", R.drawable.ms_text_fields_fill, MaterialShapes.Clover4Leaf.toShape(), Modifier.weight(1f))
                        BigTile(duration(t.millis), "typing", R.drawable.ms_timer_fill, MaterialShapes.SoftBurst.toShape(), Modifier.weight(1f))
                    }
                }
            } }

            if (range != StatsRange.Day) {
                item { Box(Modifier.springIn(entrance, 3)) {
                    val buckets = remember(history, range, anchorDay) { bucketsOf(range, anchor, history) }
                    SpanChart(buckets, history, metric, today, onMetric = { metric = it }, onPick = { b ->
                        // Tapping a bar zooms in: a year's month, a month's or week's day.
                        when (range) {
                            StatsRange.Year, StatsRange.AllTime -> {
                                range = if (b.from.year == b.to.year && b.from.monthValue == b.to.monthValue) StatsRange.Month else StatsRange.Year
                                anchorDay = b.from.toEpochDay()
                            }
                            else -> if (b.from <= today) {
                                range = StatsRange.Day
                                anchorDay = b.from.toEpochDay()
                            }
                        }
                    })
                } }
            }

            item { Box(Modifier.springIn(entrance, 4)) { SectionHeader("Details") } }
            item { Box(Modifier.springIn(entrance, 5)) {
                Group(position = GroupPosition.Single) {
                    Details(range, from, to, totals, allTime, history)
                }
            } }

            item { Box(Modifier.springIn(entrance, 6)) { SectionHeader("Your typos") } }
            item { Box(Modifier.springIn(entrance, 6)) { TypoCard(totals) } }
            item { Box(Modifier.springIn(entrance, 7)) { SectionHeader("Your dictionary") } }
            item { Box(Modifier.springIn(entrance, 7)) { DictionaryCard() } }

            // Wrapped for this year (from Christmas on) and any year before.
            val wrappedYear = if (range == StatsRange.Year) anchor.year else today.year
            val canWrap = wrappedYear < today.year || wrappedOpen(today)
            item { Box(Modifier.springIn(entrance, 6)) { Spacer(Modifier.height(10.dp)) } }
            item { Box(Modifier.springIn(entrance, 7)) {
                WrappedRow(wrappedYear, canWrap) { onOpenWrapped(wrappedYear) }
            } }
        }
    }

    if (picking) {
        val zone = ZoneOffset.UTC
        val state = rememberDatePickerState(
            initialSelectedDateMillis = anchor.atStartOfDay(zone).toInstant().toEpochMilli(),
            selectableDates = object : SelectableDates {
                override fun isSelectableDate(utcTimeMillis: Long) = Instant.ofEpochMilli(utcTimeMillis).atZone(zone).toLocalDate() <= today
                override fun isSelectableYear(year: Int) = year <= today.year
            },
        )
        DatePickerDialog(
            onDismissRequest = { picking = false },
            confirmButton = {
                TextButton(onClick = {
                    state.selectedDateMillis?.let { anchorDay = Instant.ofEpochMilli(it).atZone(zone).toLocalDate().toEpochDay() }
                    if (range == StatsRange.AllTime) range = StatsRange.Day
                    picking = false
                }) { Text("Show") }
            },
            dismissButton = { TextButton(onClick = { picking = false }) { Text("Cancel") } },
        ) {
            DatePicker(
                state,
                colors = if (com.rigatoni534.pastaboard.ui.glass.glassActive()) androidx.compose.material3.DatePickerDefaults.colors(containerColor = androidx.compose.ui.graphics.Color.Transparent) else androidx.compose.material3.DatePickerDefaults.colors(),
            )
        }
    }
}

@Composable
private fun SpanNavigator(
    range: StatsRange,
    label: String,
    canBack: Boolean,
    canForward: Boolean,
    onStep: (Long) -> Unit,
    onPick: () -> Unit,
    onToday: (() -> Unit)?,
) {
    Row(Modifier.fillMaxWidth().padding(vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
        IconButton(onClick = { onStep(-1) }, enabled = canBack) { Icon(painterResource(R.drawable.ms_chevron_left), "Earlier") }
        AnimatedContent(
            targetState = label,
            transitionSpec = { (slideInHorizontally { it / 4 } + fadeIn()) togetherWith (slideOutHorizontally { -it / 4 } + fadeOut()) },
            modifier = Modifier.weight(1f),
            label = "span",
        ) { text ->
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.CenterVertically) {
                TextButton(onClick = onPick) {
                    Icon(painterResource(R.drawable.ms_calendar_month), null, Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text(text, style = MaterialTheme.typography.titleMediumEmphasized, maxLines = 1)
                }
            }
        }
        if (onToday != null) TextButton(onClick = onToday) { Text("Now") }
        IconButton(onClick = { onStep(1) }, enabled = canForward) { Icon(painterResource(R.drawable.ms_chevron_right), "Later") }
    }
}

@Composable
private fun BigTile(value: String, label: String, @DrawableRes icon: Int, shape: Shape, modifier: Modifier) {
    val colors = MaterialTheme.colorScheme
    Surface(shape = RoundedCornerShape(24.dp), color = colors.surfaceContainer, modifier = modifier) {
        Column(Modifier.padding(vertical = 16.dp, horizontal = 8.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Box(Modifier.size(40.dp).clip(shape).glassBackground(colors.primaryContainer, shape), contentAlignment = Alignment.Center) {
                Icon(painterResource(icon), null, tint = colors.onPrimaryContainer, modifier = Modifier.size(20.dp))
            }
            Spacer(Modifier.height(8.dp))
            Text(value, style = MaterialTheme.typography.titleLargeEmphasized, maxLines = 1, textAlign = TextAlign.Center)
            Text(label, style = MaterialTheme.typography.labelMedium, color = colors.onSurfaceVariant)
        }
    }
}

@Composable
private fun SpanChart(
    buckets: List<Bucket>,
    history: Map<LocalDate, DayStats>,
    metric: Metric,
    today: LocalDate,
    onMetric: (Metric) -> Unit,
    onPick: (Bucket) -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    val values = remember(buckets, history, metric) { buckets.map { b -> Totals.of(history, b.from, b.to).value(metric) } }
    val max = (values.maxOrNull() ?: 0L).coerceAtLeast(1L)
    Surface(shape = RoundedCornerShape(24.dp), color = colors.surfaceContainer, modifier = Modifier.fillMaxWidth().padding(top = 8.dp)) {
        Column(Modifier.padding(16.dp)) {
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Metric.entries.forEach { m -> FilterChip(selected = m == metric, onClick = { onMetric(m) }, label = { Text(m.label) }) }
            }
            Spacer(Modifier.height(12.dp))
            val thin = buckets.size > 14
            Row(
                Modifier.fillMaxWidth().height(150.dp),
                horizontalArrangement = Arrangement.spacedBy(if (thin) 2.dp else 6.dp),
                verticalAlignment = Alignment.Bottom,
            ) {
                buckets.forEachIndexed { i, b ->
                    val v = values[i]
                    val current = !today.isBefore(b.from) && !today.isAfter(b.to)
                    Bar(
                        label = b.label,
                        top = if (!thin && v > 0) (if (metric == Metric.Time) duration(v) else shortNumber(v)) else "",
                        fraction = v.toFloat() / max,
                        highlight = current,
                        future = b.from.isAfter(today),
                        index = i,
                        onClick = { onPick(b) },
                        modifier = Modifier.weight(1f),
                    )
                }
            }
            Text(
                "Tap a bar to zoom in",
                style = MaterialTheme.typography.labelSmall,
                color = colors.onSurfaceVariant,
                modifier = Modifier.padding(top = 6.dp),
            )
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun Bar(label: String, top: String, fraction: Float, highlight: Boolean, future: Boolean, index: Int, onClick: () -> Unit, modifier: Modifier) {
    val colors = MaterialTheme.colorScheme
    val grow = remember { Animatable(0f) }
    val spatial = MaterialTheme.motionScheme.slowSpatialSpec<Float>()
    val target = if (future) 0.02f else fraction.coerceIn(0.03f, 1f)
    LaunchedEffect(target) {
        if (grow.value == 0f) kotlinx.coroutines.delay(100L + index * 25L)
        grow.animateTo(target, spatial)
    }
    Column(
        modifier.fillMaxHeight().clip(RoundedCornerShape(8.dp)).combinedClickable(onClick = onClick),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Bottom,
    ) {
        Text(top, style = MaterialTheme.typography.labelSmall, color = colors.onSurfaceVariant, maxLines = 1)
        Box(
            Modifier
                .padding(vertical = 4.dp)
                .fillMaxWidth()
                .fillMaxHeight(grow.value.coerceIn(0.001f, 1.2f) * 0.72f)
                .clip(RoundedCornerShape(topStart = 6.dp, topEnd = 6.dp, bottomStart = 3.dp, bottomEnd = 3.dp))
                .background(if (highlight) colors.primary else if (future) colors.surfaceContainerHighest else colors.primaryContainer),
        )
        Text(label, style = MaterialTheme.typography.labelSmall, color = if (highlight) colors.primary else colors.onSurfaceVariant, maxLines = 1)
    }
}

@Composable
private fun Details(range: StatsRange, from: LocalDate, to: LocalDate, t: Totals, allTime: Totals, history: Map<LocalDate, DayStats>) {
    val today = LocalDate.now()
    val spanDays = (minOf(to, today).toEpochDay() - from.toEpochDay() + 1).coerceAtLeast(1)
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        if (t.isEmpty) {
            Text(
                if (range == StatsRange.Day) "No typing on this day." else "No typing in this span yet.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        LabeledValue("Speed while typing", if (t.wpm > 0) "${fmt1(t.wpm)} words/min" else "–")
        LabeledValue("Average word length", if (t.words > 0) "%.1f letters".format(t.avgWordLength) else "–")
        LabeledValue("Key presses (about)", fmt(t.letters + t.words))
        if (range != StatsRange.Day) {
            LabeledValue("Days you typed", "${t.activeDays} of $spanDays")
            LabeledValue("Words a day (average)", fmt(t.words / spanDays))
            LabeledValue("Typing a day (average)", duration(t.millis / spanDays))
            t.best?.takeIf { it.words > 0 }?.let { LabeledValue("Best day", "${it.date.format(DateTimeFormatter.ofLocalizedDate(FormatStyle.MEDIUM))} · ${fmt(it.words)}") }
            LabeledValue("Longest streak", "${t.longestStreak} day${if (t.longestStreak == 1) "" else "s"}")
        } else {
            val avg = if (allTime.activeDays > 0) allTime.words / allTime.activeDays else 0
            LabeledValue("Your average day", "${fmt(avg)} words")
            if (avg > 0 && t.words > 0) {
                val pct = ((t.words - avg) * 100 / avg)
                LabeledValue("Compared to usual", if (pct >= 0) "+$pct%" else "$pct%")
            }
        }
        if (range != StatsRange.AllTime) {
            // The same-length span just before this one.
            val (pFrom, pTo) = spanOf(range, step(range, from, -1), history)
            val prev = Totals.of(history, pFrom, pTo)
            if (prev.words > 0) {
                val pct = (t.words - prev.words) * 100 / prev.words
                LabeledValue("Words vs. the ${range.label.lowercase()} before", if (pct >= 0) "+$pct%" else "$pct%")
            }
            if (allTime.words > 0) LabeledValue("Share of all your words", "%.1f%%".format(t.words * 100.0 / allTime.words))
        } else {
            LabeledValue("Pages of a book (250 words)", fmt(t.words / 250))
            LabeledValue("Full tweets (280 characters)", fmt(t.letters / 280))
        }
        if (!t.isEmpty && range != StatsRange.Day) {
            Text(timeFact(t.millis), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.primary)
        }
    }
}

/** How badly you type, in numbers and one honest sentence. */
@Composable
private fun TypoCard(t: Totals) {
    val colors = MaterialTheme.colorScheme
    val counted = t.autocorrected + t.fixed + t.backspaces > 0
    Group(position = GroupPosition.Single) {
        if (!counted || t.typoWords == 0L) {
            Text("Nothing counted here yet. Typos are counted from v33 on.", style = MaterialTheme.typography.bodyMedium, color = colors.onSurfaceVariant)
            return@Group
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                Modifier.size(84.dp).clip(MaterialShapes.Cookie12Sided.toShape()).background(colors.tertiaryContainer),
                contentAlignment = Alignment.Center,
            ) { Text("${fmt1(t.typoRate * 100)}%", style = MaterialTheme.typography.titleLargeEmphasized, color = colors.onTertiaryContainer) }
            Spacer(Modifier.width(16.dp))
            Column(Modifier.weight(1f)) {
                Text(if (t.typoWords < 100) "Too early to judge" else typoVerdict(t.typoRate), style = MaterialTheme.typography.titleMedium)
                Text("of your words had a typo", style = MaterialTheme.typography.bodyMedium, color = colors.onSurfaceVariant)
            }
        }
        Spacer(Modifier.height(10.dp))
        LabeledValue("Words autocorrect changed", fmt(t.autocorrected))
        LabeledValue("Times you undid it", fmt(t.undone))
        LabeledValue("Words you went back and fixed", fmt(t.fixed))
        LabeledValue("Backspaces", fmt(t.backspaces))
        LabeledValue("Backspaces per 100 letters", if (t.typoLetters > 0) fmt1(t.backspaces * 100.0 / t.typoLetters) else "–")
    }
}

private fun typoVerdict(rate: Double) = when {
    rate < 0.01 -> "Suspiciously clean"
    rate < 0.04 -> "Pretty tidy"
    rate < 0.08 -> "Perfectly human"
    rate < 0.15 -> "Autocorrect is earning its keep"
    else -> "Were you typing with your elbows?"
}

/** What the keyboard has learned from you, as counts. The words themselves are in Settings, Dictionary. */
@Composable
private fun DictionaryCard() {
    val context = androidx.compose.ui.platform.LocalContext.current
    val words = remember { com.rigatoni534.pastaboard.text.UserWords.get(context) }
    val fixes = remember { com.rigatoni534.pastaboard.text.UserCorrections.get(context) }
    val voice = remember { com.rigatoni534.pastaboard.text.VoiceWords.get(context).all().size }
    Group(position = GroupPosition.Single) {
        LabeledValue("Words you've taught it", fmt(words.size.toLong()))
        words.all().maxByOrNull { it.length }?.let { LabeledValue("Your longest word", "${it.length} letters") }
        LabeledValue("Typos it knows how to fix", fmt(fixes.size.toLong()))
        LabeledValue("Corrections you've ruled out", fmt(fixes.rejectedPairs().size.toLong()))
        LabeledValue("Words it may never use", fmt(fixes.blockedWords().size.toLong()))
        LabeledValue("Words taught to voice typing", fmt(voice.toLong()))
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun WrappedRow(year: Int, open: Boolean, onOpen: () -> Unit) {
    Surface(
        shape = RoundedCornerShape(24.dp),
        color = if (open) MaterialTheme.colorScheme.tertiaryContainer else MaterialTheme.colorScheme.surfaceContainer,
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(24.dp))
            // Long-press to sneak a look before Christmas.
            .combinedClickable(onClick = { if (open) onOpen() }, onLongClick = onOpen),
    ) {
        Row(Modifier.padding(20.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                SettingTitle(R.drawable.ms_redeem, "Pastaboard Wrapped $year")
                SettingSubtitle(if (open) "Your year in typing, with a few fun facts" else "Unwraps on December 25")
            }
            if (open) FilledTonalButton(onClick = onOpen) { Text("Open") }
            else Icon(painterResource(R.drawable.ms_lock), null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}
