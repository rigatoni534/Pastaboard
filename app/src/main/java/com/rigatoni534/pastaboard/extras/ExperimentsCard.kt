@file:OptIn(ExperimentalMaterial3ExpressiveApi::class)

package com.rigatoni534.pastaboard.extras

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialShapes
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.toShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import com.rigatoni534.pastaboard.R
import com.rigatoni534.pastaboard.settings.KeyboardSettings
import com.rigatoni534.pastaboard.ui.glass.Surface

/** More → Experimental: how many experiments there are, how many you have on, and which. */
@Composable
fun ExperimentsCard(settings: KeyboardSettings, onOpen: () -> Unit) {
    val context = LocalContext.current
    com.rigatoni534.pastaboard.integrations.CoolIntegrations.version // Better Together can turn on by itself
    val colors = MaterialTheme.colorScheme
    val on = Experiment.entries.filter { it.isOn(context, settings) }
    val shapes = listOf(MaterialShapes.Cookie9Sided, MaterialShapes.Clover4Leaf, MaterialShapes.Cookie6Sided, MaterialShapes.Sunny, MaterialShapes.Cookie4Sided)
    Surface(onClick = onOpen, shape = RoundedCornerShape(32.dp), color = colors.secondaryContainer, modifier = Modifier.fillMaxWidth()) {
        Box {
            // A big faint flask peeking out of the corner.
            Icon(
                painterResource(R.drawable.ms_science_fill), null,
                tint = colors.onSecondaryContainer.copy(alpha = 0.07f),
                modifier = Modifier.size(190.dp).align(Alignment.TopEnd).offset(x = 44.dp, y = (-34).dp),
            )
            Column(Modifier.fillMaxWidth().padding(22.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("Experimental", style = MaterialTheme.typography.headlineSmallEmphasized, color = colors.onSecondaryContainer, modifier = Modifier.weight(1f))
                    Icon(painterResource(R.drawable.ms_arrow_forward), null, tint = colors.onSecondaryContainer, modifier = Modifier.size(22.dp))
                }
                Text("Features on their way to stable Pastaboard", style = MaterialTheme.typography.bodyMedium, color = colors.onSecondaryContainer)
                Spacer(Modifier.height(18.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Count(Experiment.entries.size, "available", colors.onSecondaryContainer.copy(alpha = 0.12f), colors.onSecondaryContainer, Modifier.weight(1f))
                    Count(on.size, "turned on", colors.primary, colors.onPrimary, Modifier.weight(1f))
                }
                Spacer(Modifier.height(18.dp))
                // Each experiment on its own shape: filled in when it's on.
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Experiment.entries.forEachIndexed { i, e ->
                        val active = e in on
                        Box(
                            Modifier.size(46.dp).clip(shapes[i % shapes.size].toShape())
                                .background(if (active) colors.primary else colors.onSecondaryContainer.copy(alpha = 0.1f)),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                painterResource(e.icon), "${e.title}: ${if (active) "on" else "off"}",
                                tint = if (active) colors.onPrimary else colors.onSecondaryContainer,
                                modifier = Modifier.size(22.dp),
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun Count(n: Int, label: String, container: Color, content: Color, modifier: Modifier) {
    Row(
        modifier.clip(RoundedCornerShape(24.dp)).background(container).padding(horizontal = 18.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text("$n", style = MaterialTheme.typography.displaySmallEmphasized, color = content)
        Spacer(Modifier.width(10.dp))
        Text(label, style = MaterialTheme.typography.labelLarge, color = content)
    }
}
