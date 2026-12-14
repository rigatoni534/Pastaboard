@file:OptIn(ExperimentalMaterial3ExpressiveApi::class)

package com.rigatoni534.pastaboard.setup

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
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
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearWavyProgressIndicator
import androidx.compose.material3.LoadingIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import com.rigatoni534.pastaboard.R
import com.rigatoni534.pastaboard.extras.Translation
import com.rigatoni534.pastaboard.home.BouncingShapes
import com.rigatoni534.pastaboard.modules.ModuleManifest
import com.rigatoni534.pastaboard.modules.ModuleStore
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.coroutineScope

/** What setup was asked to download; worked through on the loading screen once setup ends. */
class SetupQueue {
    var translation by mutableStateOf<String?>(null)
    val modules = mutableStateListOf<ModuleManifest>()
    val isEmpty get() = translation == null && modules.isEmpty()
}

private class LoadTask(val label: String, val doing: String, val icon: Int, val work: suspend () -> Unit)

private enum class TaskState { Waiting, Running, Done, Failed }

/**
 * After setup: Home's bouncing shapes behind a shape-shifting loader, a line saying what's
 * happening right now, and a wavy bar filling as each download finishes. [larp] pretends.
 */
@Composable
internal fun SetupLoadingScreen(queue: SetupQueue, larp: Boolean, onDone: () -> Unit) {
    val tasks = remember {
        buildList {
            add(LoadTask("Saving your choices", "Saving your choices…", R.drawable.ms_settings) { delay(700) })
            queue.translation?.let { lang ->
                val name = Translation.displayName(lang)
                add(LoadTask("$name translation", "Downloading the English ↔ $name model (about 30 MB)…", R.drawable.ms_translate) {
                    if (larp) delay(2600) else if (!Translation.isDownloaded(lang)) Translation.download(lang)
                })
            }
            queue.modules.forEach { m ->
                add(LoadTask(m.name, "Installing ${m.name} by ${m.creator}…", R.drawable.ms_extension) {
                    if (larp) delay(1400) else {
                        ModuleStore.install(m)
                        ModuleStore.setEnabled(m.id, true)
                    }
                })
            }
            add(LoadTask("Warming up the keyboard", "Warming up the keyboard…", R.drawable.ms_keyboard) { delay(900) })
        }
    }
    val states = remember { mutableStateListOf(*Array(tasks.size) { TaskState.Waiting }) }
    var current by remember { mutableStateOf(0) }
    val progress = remember { Animatable(0f) }
    val motion = MaterialTheme.motionScheme
    val finish by rememberUpdatedState(onDone)

    LaunchedEffect(Unit) {
        tasks.forEachIndexed { i, task ->
            current = i
            states[i] = TaskState.Running
            val ok = coroutineScope {
                // While a task runs, the bar creeps toward its end so it never looks stuck.
                val creep = launch {
                    val start = i / tasks.size.toFloat()
                    val end = (i + 0.9f) / tasks.size
                    progress.animateTo(start, motion.defaultSpatialSpec())
                    while (true) {
                        progress.animateTo(progress.value + (end - progress.value) * 0.15f, motion.slowEffectsSpec())
                        delay(250)
                    }
                }
                val result = runCatching { task.work() }.isSuccess
                creep.cancel()
                result
            }
            states[i] = if (ok) TaskState.Done else TaskState.Failed
            progress.animateTo((i + 1) / tasks.size.toFloat(), motion.defaultSpatialSpec())
        }
        current = tasks.size
        delay(900)
        finish()
    }

    val colors = MaterialTheme.colorScheme
    Surface(Modifier.fillMaxSize(), color = colors.surface) {
        Box(Modifier.fillMaxSize()) {
            BouncingShapes(Modifier.fillMaxSize())
            Column(
                Modifier.fillMaxSize().safeDrawingPadding().padding(horizontal = 32.dp, vertical = 24.dp),
                verticalArrangement = Arrangement.Bottom,
            ) {
                Surface(shape = MaterialTheme.shapes.extraLarge, color = colors.surfaceContainer.copy(alpha = 0.92f)) {
                    Column(Modifier.fillMaxWidth().padding(24.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            LoadingIndicator(Modifier.size(56.dp))
                            Spacer(Modifier.width(16.dp))
                            Text(
                                if (current >= tasks.size) "All done" else "Getting things ready",
                                style = MaterialTheme.typography.headlineSmallEmphasized,
                            )
                        }
                        Spacer(Modifier.height(16.dp))
                        AnimatedContent(
                            targetState = current,
                            transitionSpec = {
                                (slideInVertically(motion.defaultSpatialSpec()) { it } + fadeIn(motion.defaultEffectsSpec()))
                                    .togetherWith(slideOutVertically(motion.fastSpatialSpec()) { -it } + fadeOut(motion.fastEffectsSpec()))
                            },
                            label = "loadingLine",
                        ) { i ->
                            Text(
                                tasks.getOrNull(i)?.doing ?: "Opening Pastaboard…",
                                style = MaterialTheme.typography.bodyLarge,
                                color = colors.onSurfaceVariant,
                            )
                        }
                        Spacer(Modifier.height(16.dp))
                        LinearWavyProgressIndicator(progress = { progress.value }, modifier = Modifier.fillMaxWidth())
                        Spacer(Modifier.height(16.dp))
                        tasks.forEachIndexed { i, task ->
                            val state = states[i]
                            Row(Modifier.padding(vertical = 5.dp), verticalAlignment = Alignment.CenterVertically) {
                                Icon(
                                    painterResource(
                                        when (state) {
                                            TaskState.Done -> R.drawable.ms_check
                                            TaskState.Failed -> R.drawable.ms_close
                                            else -> task.icon
                                        },
                                    ),
                                    null,
                                    tint = when (state) {
                                        TaskState.Done -> colors.primary
                                        TaskState.Failed -> colors.error
                                        TaskState.Running -> colors.onSurface
                                        TaskState.Waiting -> colors.outline
                                    },
                                    modifier = Modifier.size(20.dp),
                                )
                                Spacer(Modifier.width(12.dp))
                                Text(
                                    task.label + if (state == TaskState.Failed) " — try again later in Extras or Modules" else "",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = if (state == TaskState.Waiting) colors.outline else colors.onSurface,
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
