package com.rigatoni534.pastaboard.stats

import android.content.Context
import android.content.Intent
import android.os.Build
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.glance.ColorFilter
import androidx.glance.GlanceId
import androidx.glance.GlanceModifier
import androidx.glance.GlanceTheme
import androidx.glance.Image
import androidx.glance.ImageProvider
import androidx.glance.LocalSize
import androidx.glance.action.clickable
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.GlanceAppWidgetReceiver
import androidx.glance.appwidget.SizeMode
import androidx.glance.appwidget.action.actionStartActivity
import androidx.glance.appwidget.appWidgetBackground
import androidx.glance.appwidget.cornerRadius
import androidx.glance.appwidget.provideContent
import androidx.glance.appwidget.updateAll
import androidx.glance.background
import androidx.glance.color.ColorProvider
import androidx.glance.layout.Alignment
import androidx.glance.layout.Box
import androidx.glance.layout.Column
import androidx.glance.layout.Row
import androidx.glance.layout.Spacer
import androidx.glance.layout.fillMaxHeight
import androidx.glance.layout.fillMaxSize
import androidx.glance.layout.fillMaxWidth
import androidx.glance.layout.height
import androidx.glance.layout.padding
import androidx.glance.layout.size
import androidx.glance.layout.width
import androidx.glance.material3.ColorProviders
import androidx.glance.text.FontWeight
import androidx.glance.text.Text
import androidx.glance.text.TextStyle
import androidx.glance.unit.ColorProvider
import com.materialkolor.dynamicColorScheme
import com.materialkolor.dynamiccolor.ColorSpec
import com.rigatoni534.pastaboard.MainActivity
import com.rigatoni534.pastaboard.R
import com.rigatoni534.pastaboard.settings.SettingsRepository
import java.time.format.TextStyle as DayStyle
import java.util.Locale
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

/**
 * The Stats widget, as Material 3 Expressive as Glance allows: a scalloped badge, one big bold
 * number for today, pill chips, and a week of pill-shaped bars with today standing out. It follows
 * the wallpaper colors (Android 12+) or your Pastaboard color, and grows with the widget.
 */
class StatsWidget : GlanceAppWidget() {
    override val sizeMode = SizeMode.Responsive(setOf(Tiny, Small, Wide, Big))

    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val settings = SettingsRepository.flow(context).first()
        val stats = TypingStats.read(context)
        val colors = if (settings.dynamicColor && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) null else {
            val seed = Color(settings.seedColor)
            ColorProviders(
                light = dynamicColorScheme(seedColor = seed, isDark = false, specVersion = ColorSpec.SpecVersion.SPEC_2025),
                dark = dynamicColorScheme(seedColor = seed, isDark = true, specVersion = ColorSpec.SpecVersion.SPEC_2025),
            )
        }
        provideContent {
            if (colors != null) GlanceTheme(colors) { Content(settings.statsEnabled, stats) }
            else GlanceTheme { Content(settings.statsEnabled, stats) }
        }
    }

    companion object {
        private val Tiny = DpSize(110.dp, 50.dp)
        private val Small = DpSize(150.dp, 110.dp)
        private val Wide = DpSize(250.dp, 110.dp)
        private val Big = DpSize(250.dp, 200.dp)

        private var pending: Job? = null

        /** Redraws every Stats widget, at most every few seconds while you type. */
        fun refresh(context: Context) {
            val app = context.applicationContext
            if (pending?.isActive == true) return
            pending = CoroutineScope(Dispatchers.Default).launch {
                delay(3_000)
                runCatching { StatsWidget().updateAll(app) }
            }
        }
    }
}

class StatsWidgetReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = StatsWidget()
}

@Composable
private fun Content(enabled: Boolean, stats: StatsSnapshot) {
    val size = LocalSize.current
    val c = GlanceTheme.colors
    val context = androidx.glance.LocalContext.current
    val open = actionStartActivity(
        Intent(context, MainActivity::class.java).setAction(MainActivity.ActionOpenStats)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP),
    )
    Box(
        GlanceModifier
            .fillMaxSize()
            .appWidgetBackground()
            .cornerRadius(28.dp)
            .background(c.widgetBackground)
            .clickable(open)
            .padding(if (size.height < 100.dp) 12.dp else 16.dp),
    ) {
        when {
            !enabled -> Off()
            size.height < 100.dp -> TinyLayout(stats)
            size.width < 240.dp -> SmallLayout(stats)
            size.height < 190.dp -> WideLayout(stats)
            else -> BigLayout(stats)
        }
    }
}

/** The scalloped badge with the keyboard in it. */
@Composable
private fun Badge(size: Int, shape: Int = R.drawable.widget_cookie) {
    val c = GlanceTheme.colors
    Box(GlanceModifier.size(size.dp), contentAlignment = Alignment.Center) {
        Image(ImageProvider(shape), null, GlanceModifier.size(size.dp), colorFilter = ColorFilter.tint(c.primaryContainer))
        Image(ImageProvider(R.drawable.ms_keyboard), null, GlanceModifier.size((size * 0.46f).dp), colorFilter = ColorFilter.tint(c.onPrimaryContainer))
    }
}

@Composable
private fun BigNumber(words: Long, sizeSp: Int) {
    Text(
        shortNumber(words),
        style = TextStyle(fontSize = sizeSp.sp, fontWeight = FontWeight.Bold, color = GlanceTheme.colors.onSurface),
        maxLines = 1,
    )
}

@Composable
private fun Label(text: String, color: ColorProvider = GlanceTheme.colors.onSurfaceVariant, sizeSp: Int = 13) {
    Text(text, style = TextStyle(fontSize = sizeSp.sp, fontWeight = FontWeight.Medium, color = color), maxLines = 1)
}

/** A pill with a number in it. */
@Composable
private fun Chip(icon: Int, text: String) {
    val c = GlanceTheme.colors
    Row(
        GlanceModifier.background(ImageProvider(R.drawable.widget_pill), colorFilter = ColorFilter.tint(c.secondaryContainer))
            .padding(horizontal = 10.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Image(ImageProvider(icon), null, GlanceModifier.size(14.dp), colorFilter = ColorFilter.tint(c.onSecondaryContainer))
        Spacer(GlanceModifier.width(5.dp))
        Text(text, style = TextStyle(fontSize = 12.sp, fontWeight = FontWeight.Medium, color = c.onSecondaryContainer), maxLines = 1)
    }
}

/** Seven pill bars, oldest first; today is the bold one. */
@Composable
private fun WeekBars(days: List<DayStats>, height: Int, modifier: GlanceModifier = GlanceModifier) {
    val c = GlanceTheme.colors
    val max = days.maxOfOrNull { it.words }?.coerceAtLeast(1) ?: 1
    Row(modifier.fillMaxWidth(), verticalAlignment = Alignment.Bottom) {
        days.forEachIndexed { i, d ->
            val today = i == days.lastIndex
            Column(GlanceModifier.defaultWeight(), horizontalAlignment = Alignment.CenterHorizontally) {
                Box(GlanceModifier.height(height.dp).fillMaxWidth().padding(horizontal = 3.dp), contentAlignment = Alignment.BottomCenter) {
                    val h = (8 + (height - 8) * d.words.toFloat() / max).toInt()
                    Image(
                        ImageProvider(R.drawable.widget_pill), null,
                        GlanceModifier.fillMaxWidth().height(h.dp),
                        contentScale = androidx.glance.layout.ContentScale.FillBounds,
                        colorFilter = ColorFilter.tint(if (today) c.primary else c.secondaryContainer),
                    )
                }
                Spacer(GlanceModifier.height(4.dp))
                Label(
                    d.date.dayOfWeek.getDisplayName(DayStyle.NARROW, Locale.getDefault()),
                    if (today) c.primary else c.onSurfaceVariant, 11,
                )
            }
        }
    }
}

@Composable
private fun TinyLayout(stats: StatsSnapshot) {
    Row(GlanceModifier.fillMaxSize(), verticalAlignment = Alignment.CenterVertically) {
        Badge(34)
        Spacer(GlanceModifier.width(10.dp))
        Column {
            BigNumber(stats.today?.words ?: 0, 24)
            Label("words today", sizeSp = 11)
        }
    }
}

@Composable
private fun SmallLayout(stats: StatsSnapshot) {
    val today = stats.today
    Column(GlanceModifier.fillMaxSize()) {
        Row(GlanceModifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Badge(40)
            Spacer(GlanceModifier.defaultWeight())
            Label("Today", GlanceTheme.colors.primary)
        }
        Spacer(GlanceModifier.defaultWeight())
        BigNumber(today?.words ?: 0, 40)
        Label("words · ${duration(today?.typingMillis ?: 0)}")
    }
}

@Composable
private fun WideLayout(stats: StatsSnapshot) {
    val today = stats.today
    Row(GlanceModifier.fillMaxSize(), verticalAlignment = Alignment.CenterVertically) {
        Column(GlanceModifier.fillMaxHeight().width(118.dp)) {
            Badge(36)
            Spacer(GlanceModifier.defaultWeight())
            BigNumber(today?.words ?: 0, 36)
            Label("words today")
        }
        Spacer(GlanceModifier.width(12.dp))
        WeekBars(stats.days, 64, GlanceModifier.defaultWeight())
    }
}

@Composable
private fun BigLayout(stats: StatsSnapshot) {
    val today = stats.today
    val week = stats.days.sumOf { it.words }
    Column(GlanceModifier.fillMaxSize()) {
        Row(GlanceModifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Badge(44)
            Spacer(GlanceModifier.width(12.dp))
            Column(GlanceModifier.defaultWeight()) {
                Label("Typing today", GlanceTheme.colors.primary)
                BigNumber(today?.words ?: 0, 40)
            }
        }
        Spacer(GlanceModifier.height(10.dp))
        Row {
            Chip(R.drawable.ms_schedule, duration(today?.typingMillis ?: 0))
            Spacer(GlanceModifier.width(6.dp))
            Chip(R.drawable.ms_text_fields, "${shortNumber(today?.letters ?: 0)} letters")
        }
        Spacer(GlanceModifier.defaultWeight())
        Label("${shortNumber(week)} words this week", sizeSp = 12)
        Spacer(GlanceModifier.height(6.dp))
        WeekBars(stats.days, 56)
    }
}

@Composable
private fun Off() {
    Column(GlanceModifier.fillMaxSize(), verticalAlignment = Alignment.CenterVertically) {
        Badge(40, R.drawable.widget_sunny)
        Spacer(GlanceModifier.height(10.dp))
        Text("Typing stats are off", style = TextStyle(fontSize = 15.sp, fontWeight = FontWeight.Bold, color = GlanceTheme.colors.onSurface), maxLines = 1)
        Label("Tap to turn them on", sizeSp = 12)
    }
}
