@file:OptIn(ExperimentalMaterial3ExpressiveApi::class)

package com.rigatoni534.pastaboard.ime.tools

import com.rigatoni534.pastaboard.ime.frosted
import androidx.compose.material3.toShape
import androidx.compose.material3.MaterialShapes
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.rigatoni534.pastaboard.R
import com.rigatoni534.pastaboard.integrations.CoolIntegrations

/** Share Song (Better Together): the song that's playing, with Share and Share with audio. */
@Composable
fun ShareSongPanel(onShare: (withAudio: Boolean) -> Unit) {
    val context = LocalContext.current
    CoolIntegrations.version
    val song = CoolIntegrations.nowPlaying?.takeIf { CoolIntegrations.canShareSong(context) }
    val colors = MaterialTheme.colorScheme
    Column(Modifier.fillMaxSize()) {
        PanelHeader("Share song", Tool.ShareSong.iconRes(true))
        if (song == null) {
            Column(Modifier.fillMaxSize().padding(16.dp), Arrangement.Center, Alignment.CenterHorizontally) {
                Text("Nothing playing", style = MaterialTheme.typography.titleMedium, color = colors.onSurface)
                Text(
                    "Play something in an app that works with Better Together, and you've allowed in Pastaboard.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = colors.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.padding(top = 4.dp),
                )
            }
            return@Column
        }
        Column(Modifier.weight(1f).fillMaxWidth().padding(horizontal = 6.dp), Arrangement.Center) {
            val card = RoundedCornerShape(28.dp)
            Row(Modifier.fillMaxWidth().clip(card).frosted(colors.surfaceContainerHighest, card).padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                Box(
                    Modifier.size(64.dp).clip(MaterialShapes.Cookie9Sided.toShape())
                        .background(song.seed?.let(::Color) ?: colors.primaryContainer),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(painterResource(R.drawable.ms_music_note), null, tint = Color.White, modifier = Modifier.size(28.dp))
                }
                Spacer(Modifier.width(14.dp))
                Column(Modifier.weight(1f)) {
                    Text(song.title, style = MaterialTheme.typography.titleMediumEmphasized, color = colors.onSurface, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    listOfNotNull(song.artist, song.album).joinToString(" · ").takeIf { it.isNotEmpty() }?.let {
                        Text(it, style = MaterialTheme.typography.bodyMedium, color = colors.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                    Text("From ${appLabel(context, song.app)}", style = MaterialTheme.typography.labelMedium, color = colors.onSurfaceVariant)
                }
                // The song's own colors, as the app sent them.
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    listOfNotNull(song.primary, song.secondary, song.background).forEach { c ->
                        Box(Modifier.size(14.dp).clip(RoundedCornerShape(7.dp)).background(Color(c)))
                    }
                }
            }
            Spacer(Modifier.height(10.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(onClick = { onShare(false) }, modifier = Modifier.weight(1f).height(48.dp)) {
                    Icon(painterResource(R.drawable.ms_share), null, Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Share")
                }
                if (song.audioUri != null) {
                    FilledTonalButton(onClick = { onShare(true) }, modifier = Modifier.weight(1f).height(48.dp)) {
                        Icon(painterResource(R.drawable.ms_music_note), null, Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("With audio file")
                    }
                }
            }
        }
    }
}

private fun appLabel(context: android.content.Context, pkg: String): String = runCatching {
    val pm = context.packageManager
    pm.getApplicationLabel(pm.getApplicationInfo(pkg, 0)).toString()
}.getOrDefault(pkg)
