@file:OptIn(ExperimentalMaterial3ExpressiveApi::class)

package com.rigatoni534.pastaboard.tour

import com.rigatoni534.pastaboard.ui.glass.glassBackground

import androidx.activity.compose.BackHandler
import androidx.annotation.DrawableRes
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.core.LinearEasing
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import com.rigatoni534.pastaboard.ui.glass.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialShapes
import androidx.compose.material3.MaterialTheme
import com.rigatoni534.pastaboard.ui.glass.OutlinedTextField
import com.rigatoni534.pastaboard.ui.glass.Surface
import androidx.compose.material3.Text
import com.rigatoni534.pastaboard.ui.glass.TextButton
import androidx.compose.material3.toShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.graphics.shapes.RoundedPolygon
import com.rigatoni534.pastaboard.R
import kotlinx.coroutines.launch

private data class TourPage(
    val title: String,
    val body: String,
    @param:DrawableRes val icon: Int,
    val shape: RoundedPolygon,
)

private val Pages = listOf(
    TourPage(
        "Welcome to the tour",
        "Pastaboard types like any keyboard, with a few tricks of its own. Here are the ones worth knowing. Swipe or tap Next.",
        R.drawable.ms_keyboard_fill, MaterialShapes.Cookie9Sided,
    ),
    TourPage(
        "The toolbar",
        "Above the keys: clipboard, voice, translate, themes and more. The grid button on the left opens every tool, and Customize lets you add, remove and drag them around. The right slot always stays.",
        R.drawable.ms_apps_fill, MaterialShapes.Clover4Leaf,
    ),
    TourPage(
        "Hold for symbols",
        "Each key shows a symbol in its corner. Hold the key and a bubble shows what you'll get; it types when you let go.",
        R.drawable.ms_touch_app_fill, MaterialShapes.Sunny,
    ),
    TourPage(
        "Swipe the space bar",
        "Slide your finger along the space bar to move the cursor one letter at a time. Turn on caps lock (double-tap shift) first to select text instead.",
        R.drawable.ms_space_bar_fill, MaterialShapes.Pill,
    ),
    TourPage(
        "Suggestions and fixes",
        "Suggestions appear in the toolbar as you type. Typos get fixed when you finish a word, and backspace right after a fix puts your word back.",
        R.drawable.ms_spellcheck_fill, MaterialShapes.SoftBurst,
    ),
    TourPage(
        "Clipboard and screenshots",
        "Copy something and it pops up in the toolbar, ready to paste. The clipboard tool keeps your last five copies and anything you pin. Turn on screenshots in Settings → Toolbar to see new ones there too.",
        R.drawable.ms_content_paste_fill, MaterialShapes.Cookie6Sided,
    ),
    TourPage(
        "Smart touch",
        "Pastaboard learns where you tap each key, so near-misses still type the right letter. Train it in the Train tab.",
        R.drawable.ms_model_training_fill, MaterialShapes.Flower,
    ),
    TourPage(
        "Modules and themes",
        "The Modules tab adds features, like Styler for restyling every part of the keyboard. Settings → Look & feel has themes, fonts and key shapes.",
        R.drawable.ms_extension_fill, MaterialShapes.Puffy,
    ),
    TourPage(
        "Give it a try",
        "Everything's ready. Try a few things below, then tap Done.",
        R.drawable.ms_celebration_fill, MaterialShapes.Burst,
    ),
)

/** A swipeable tour of the keyboard's unusual features, offered after setup and from More. */
@Composable
fun TourScreen(onDone: () -> Unit) {
    val pager = rememberPagerState { Pages.size }
    val scope = rememberCoroutineScope()
    val spin by rememberInfiniteTransition(label = "tourSpin").animateFloat(
        0f, 360f, infiniteRepeatable(tween(20_000, easing = LinearEasing)), label = "tourSpinAngle",
    )

    Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.surface) {
        Column(Modifier.fillMaxSize().safeDrawingPadding().imePadding().padding(horizontal = 24.dp, vertical = 16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Dots(pager.currentPage, Pages.size, Modifier.weight(1f))
                TextButton(onClick = onDone) { Text(if (pager.currentPage == Pages.lastIndex) "Close" else "Skip") }
            }
            HorizontalPager(state = pager, modifier = Modifier.weight(1f)) { index ->
                val page = Pages[index]
                Column(
                    Modifier.fillMaxSize(),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center,
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Box(
                            Modifier
                                .size(190.dp)
                                .graphicsLayer { rotationZ = spin }
                                .clip(page.shape.toShape())
                                .glassBackground(MaterialTheme.colorScheme.primaryContainer, page.shape.toShape()),
                        )
                        Icon(
                            painterResource(page.icon),
                            null,
                            tint = MaterialTheme.colorScheme.onPrimaryContainer,
                            modifier = Modifier.size(76.dp),
                        )
                    }
                    Spacer(Modifier.height(32.dp))
                    Text(page.title, style = MaterialTheme.typography.displaySmallEmphasized, textAlign = TextAlign.Center)
                    Spacer(Modifier.height(12.dp))
                    Text(
                        page.body,
                        style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center,
                    )
                    if (index == Pages.lastIndex) {
                        var text by rememberSaveable { mutableStateOf("") }
                        Spacer(Modifier.height(20.dp))
                        OutlinedTextField(
                            value = text,
                            onValueChange = { text = it },
                            label = { Text("Try it here") },
                            shape = MaterialTheme.shapes.large,
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                }
            }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                if (pager.currentPage > 0) {
                    TextButton(onClick = { scope.launch { pager.animateScrollToPage(pager.currentPage - 1) } }) { Text("Back") }
                }
                Spacer(Modifier.weight(1f))
                Button(
                    onClick = {
                        if (pager.currentPage == Pages.lastIndex) onDone()
                        else scope.launch { pager.animateScrollToPage(pager.currentPage + 1) }
                    },
                    shapes = ButtonDefaults.shapes(),
                ) { Text(if (pager.currentPage == Pages.lastIndex) "Done" else "Next") }
            }
        }
    }
}

@Composable
private fun Dots(current: Int, count: Int, modifier: Modifier) {
    Row(modifier, horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
        repeat(count) { i ->
            val width by animateDpAsState(if (i == current) 24.dp else 8.dp, MaterialTheme.motionScheme.defaultSpatialSpec(), label = "tourDot")
            Box(
                Modifier
                    .width(width.coerceAtLeast(0.dp))
                    .height(8.dp)
                    .clip(CircleShape)
                    .background(if (i <= current) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant),
            )
        }
    }
}
