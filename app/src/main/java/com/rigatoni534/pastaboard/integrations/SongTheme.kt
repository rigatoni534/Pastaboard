package com.rigatoni534.pastaboard.integrations

import android.os.SystemClock
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.LocalContext
import com.materialkolor.dynamicColorScheme
import com.materialkolor.dynamiccolor.ColorSpec
import kotlinx.coroutines.delay

/**
 * Song colors (Experimental): while an allowed Cool Integrations app says a song is playing, the
 * keyboard's colors come from that song (its seed color, keeping light or dark). When it stops,
 * pauses or goes stale, the usual colors come back.
 */
@Composable
fun SongTheme(enabled: Boolean, content: @Composable () -> Unit) {
    val context = LocalContext.current
    val song = CoolIntegrations.nowPlaying
    CoolIntegrations.version // redraw when an app is allowed or blocked
    var now by remember { mutableLongStateOf(SystemClock.elapsedRealtime()) }
    // Wake up when the song goes stale, so the colors don't outlive it.
    LaunchedEffect(song) {
        now = SystemClock.elapsedRealtime()
        val wait = (song?.expiresAt ?: return@LaunchedEffect) - now
        if (wait > 0) delay(wait + 50)
        now = SystemClock.elapsedRealtime()
    }
    val seed = song?.seed
    val active = enabled && song != null && seed != null && song.live(now) &&
        CoolIntegrations.access(context, song.app) == CoolIntegrations.Access.Allowed
    if (!active) {
        content()
        return
    }
    val base = MaterialTheme.colorScheme
    val dark = base.surface.luminance() < 0.5f
    val scheme = remember(seed, dark) {
        dynamicColorScheme(seedColor = Color(seed!!), isDark = dark, specVersion = ColorSpec.SpecVersion.SPEC_2025)
    }
    MaterialTheme(colorScheme = scheme, motionScheme = MaterialTheme.motionScheme, shapes = MaterialTheme.shapes, typography = MaterialTheme.typography, content = content)
}
