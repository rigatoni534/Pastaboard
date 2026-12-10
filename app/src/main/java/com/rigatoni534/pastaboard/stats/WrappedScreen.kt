@file:OptIn(ExperimentalMaterial3ExpressiveApi::class)

package com.rigatoni534.pastaboard.stats

import android.content.Intent
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialShapes
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.toShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.graphics.shapes.RoundedPolygon
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.rigatoni534.pastaboard.R
import com.rigatoni534.pastaboard.home.BouncingShapes
import java.time.format.TextStyle
import java.util.Locale

/** One card of the story: a small heading, a big number, and lines under it. */
private data class Slide(
    val kicker: String,
    val big: String,
    val lines: List<String>,
    val shape: RoundedPolygon,
    val bg: List<Color>,
)

private val Pine = listOf(Color(0xFF0B3D2E), Color(0xFF14664A))
private val Berry = listOf(Color(0xFF6A0F1E), Color(0xFFB3263A))
private val Night = listOf(Color(0xFF0E1A3A), Color(0xFF27407A))
private val Gold = listOf(Color(0xFF5A3B00), Color(0xFFB07A10))
private val Frost = listOf(Color(0xFF0E3A4A), Color(0xFF2B7A8C))
private val Plum = listOf(Color(0xFF3A0E4A), Color(0xFF7A2B8C))

private fun slidesFor(w: WrappedStats): List<Slide> {
    val t = w.totals
    if (t.isEmpty) {
        return listOf(
            Slide("Merry Christmas!", "🎄", listOf("No typing stats for ${w.year} yet.", "Turn on Typing stats on Home and you'll get a full Wrapped next Christmas."), MaterialShapes.Cookie12Sided, Pine),
        )
    }
    val locale = Locale.getDefault()
    return buildList {
        add(Slide("Merry Christmas! 🎄", "${w.year}", listOf("Here's your year on Pastaboard.", "Tap to unwrap."), MaterialShapes.Cookie12Sided, Pine))
        add(Slide("This year you typed", fmt(t.words), listOf("words", wordFact(t.words)), MaterialShapes.Cookie9Sided, Berry))
        add(Slide("Made of", fmt(t.letters), listOf("characters", letterFact(t.letters)), MaterialShapes.Clover4Leaf, Night))
        add(Slide("You spent", duration(t.millis), listOf("actually typing", timeFact(t.millis)), MaterialShapes.SoftBurst, Gold))
        w.busiestDay?.takeIf { it.words > 0 }?.let { d ->
            add(Slide("Your biggest day", longDate(d.date), listOf("${fmt(d.words)} words in one day", "That's about ${fmt((d.words / 250).coerceAtLeast(1))} page${if (d.words / 250 > 1) "s" else ""} of a book. What happened?"), MaterialShapes.Sunny, Frost))
        }
        val month = w.busiestMonth
        val weekday = w.favoriteWeekday
        if (month != null && weekday != null) {
            add(Slide(
                "Your favorite month",
                month.first.month.getDisplayName(TextStyle.FULL, locale),
                listOf("${fmt(month.second)} words that month", "And your busiest day of the week? ${weekdayName(weekday)}s."),
                MaterialShapes.Flower,
                Plum,
            ))
        }
        add(Slide(
            "You typed on",
            "${t.activeDays} days",
            listOf(
                "Your longest streak: ${t.longestStreak} day${if (t.longestStreak == 1) "" else "s"} in a row",
                if (t.activeDays >= 300) "Basically every single day. Dedicated." else "That's ${t.activeDays * 100 / 365}% of the year.",
            ),
            MaterialShapes.Pill,
            Pine,
        ))
        add(Slide("Top speed", if (t.wpm > 0) "${fmt1(t.wpm)} wpm" else "–", listOf("words a minute while typing", speedFact(t.wpm)), MaterialShapes.Arrow, Berry))
        add(Slide("Your thumbs pressed about", fmt(w.keyPresses), listOf("keys this year", "Give them a rest over the holidays. They earned it."), MaterialShapes.Puffy, Night))
        add(Slide("That's a wrap!", "🎁", listOf("Merry Christmas and happy new year.", "See you in ${w.year + 1}."), MaterialShapes.Cookie12Sided, Gold))
    }
}

/** Your year in typing, as a story you tap through. Says Merry Christmas. */
@Composable
fun WrappedScreen(year: Int, onClose: () -> Unit) {
    BackHandler(onBack = onClose)
    val context = LocalContext.current
    val history = rememberStatsHistory()
    val stats = remember(history, year) { WrappedStats.of(history, year) }
    val slides = remember(stats) { slidesFor(stats) }
    var index by rememberSaveable { mutableIntStateOf(0) }
    val slide = slides[index.coerceIn(0, slides.lastIndex)]
    val last = index >= slides.lastIndex

    // Each slide moves on by itself after a while; tapping skips ahead (or back on the left side).
    val timer = remember { Animatable(0f) }
    LaunchedEffect(index) {
        timer.snapTo(0f)
        timer.animateTo(1f, tween(7000, easing = LinearEasing))
        if (!last) index++
    }

    Box(
        Modifier
            .fillMaxSize()
            .background(Brush.verticalGradient(slide.bg))
            .pointerInput(slides.size) {
                detectTapGestures { p ->
                    if (p.x < size.width * 0.3f) index = (index - 1).coerceAtLeast(0)
                    else if (!last) index++
                }
            },
    ) {
        BouncingShapes(Modifier.fillMaxSize().graphicsLayer { alpha = 0.25f })
        Column(Modifier.fillMaxSize().safeDrawingPadding().padding(16.dp)) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                slides.indices.forEach { i ->
                    val fill = when {
                        i < index -> 1f
                        i == index -> timer.value
                        else -> 0f
                    }
                    Box(Modifier.weight(1f).height(4.dp).clip(RoundedCornerShape(2.dp)).background(Color.White.copy(alpha = 0.3f))) {
                        Box(Modifier.fillMaxWidth(fill).height(4.dp).background(Color.White))
                    }
                }
            }
            Row(Modifier.fillMaxWidth().padding(top = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                Icon(painterResource(R.drawable.ms_redeem), null, tint = Color.White, modifier = Modifier.size(20.dp))
                Spacer(Modifier.width(8.dp))
                Text("Pastaboard Wrapped $year", color = Color.White, style = MaterialTheme.typography.titleSmall, modifier = Modifier.weight(1f))
                IconButton(onClick = onClose) { Icon(painterResource(R.drawable.ms_close), "Close", tint = Color.White) }
            }
            AnimatedContent(
                targetState = slide,
                transitionSpec = {
                    (fadeIn(tween(400)) + scaleIn(tween(500, easing = FastOutSlowInEasing), initialScale = 0.9f) + slideInVertically { it / 12 })
                        .togetherWith(fadeOut(tween(200)))
                },
                modifier = Modifier.weight(1f).fillMaxWidth(),
                label = "slide",
            ) { s -> SlideContent(s) }
            if (last) {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally)) {
                    FilledTonalButton(onClick = { index = 0 }) { Text("Watch again") }
                    if (!stats.totals.isEmpty) {
                        Button(onClick = {
                            val t = stats.totals
                            val text = "My ${stats.year} on Pastaboard 🎄\n" +
                                "${fmt(t.words)} words · ${fmt(t.letters)} characters · ${duration(t.millis)} typing\n" +
                                "${t.activeDays} days, longest streak ${t.longestStreak}\n" +
                                timeFact(t.millis)
                            val send = Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, text)
                            runCatching { context.startActivity(Intent.createChooser(send, "Share your Wrapped")) }
                        }) {
                            Icon(painterResource(R.drawable.ms_share), null, Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Share")
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SlideContent(s: Slide) {
    val pop = remember { Animatable(0f) }
    LaunchedEffect(Unit) { pop.animateTo(1f, tween(700, easing = FastOutSlowInEasing)) }
    Column(
        Modifier.fillMaxSize().padding(horizontal = 12.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box(
            Modifier
                .size(120.dp)
                .graphicsLayer {
                    scaleX = 0.5f + 0.5f * pop.value
                    scaleY = 0.5f + 0.5f * pop.value
                    rotationZ = (1f - pop.value) * -90f
                }
                .clip(s.shape.toShape())
                .background(Color.White.copy(alpha = 0.18f)),
        )
        Spacer(Modifier.height(28.dp))
        Text(s.kicker, color = Color.White.copy(alpha = 0.85f), style = MaterialTheme.typography.titleLarge, textAlign = TextAlign.Center)
        Spacer(Modifier.height(8.dp))
        Text(
            s.big,
            color = Color.White,
            fontSize = if (s.big.length > 12) 40.sp else 64.sp,
            lineHeight = if (s.big.length > 12) 46.sp else 70.sp,
            fontWeight = FontWeight.Black,
            textAlign = TextAlign.Center,
            style = MaterialTheme.typography.displayLargeEmphasized,
        )
        Spacer(Modifier.height(12.dp))
        s.lines.forEachIndexed { i, line ->
            Text(
                line,
                color = Color.White.copy(alpha = if (i == 0) 0.95f else 0.8f),
                style = if (i == 0) MaterialTheme.typography.titleMedium else MaterialTheme.typography.bodyLarge,
                textAlign = TextAlign.Center,
                modifier = Modifier.padding(top = 6.dp),
            )
        }
    }
}
