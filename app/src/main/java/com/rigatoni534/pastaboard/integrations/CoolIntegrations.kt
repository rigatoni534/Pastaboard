package com.rigatoni534.pastaboard.integrations

import android.content.Context
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.core.content.edit

/**
 * Better Together: how other apps talk to Pastaboard. Version 1 of the protocol.
 *
 * An app finds Pastaboard by asking Android for content providers that handle [ActionHost], then
 * calls methods on that provider with `ContentResolver.call` (see [CoolIntegrationProvider]).
 * Android tells the provider which app is calling, so nobody can pretend to be another app.
 * Nothing an app sends is used until you allow that app in More → Experimental → Better Together.
 *
 * The full spec for app developers is docs/cool-integrations.md. Keep the two in step.
 */
object CoolIntegrations {
    const val Protocol = 1
    /** Intent action the provider declares, so apps can find every Better Together host. */
    const val ActionHost = "com.rigatoni534.coolintegration.HOST"
    /** Opens the host's Better Together settings (where you allow apps). */
    const val ActionManage = "com.rigatoni534.coolintegration.MANAGE"

    // Methods.
    const val MethodHello = "hello"
    const val MethodNowPlaying = "now_playing"
    const val MethodClearNowPlaying = "clear_now_playing"

    // Keys sent back to the app.
    const val KeyProtocol = "protocol"
    const val KeyStatus = "status"
    const val KeyHost = "host"
    const val KeyHostVersion = "host_version"
    const val KeyFeatures = "features"
    const val KeySongColors = "song_colors"
    const val KeyShareSong = "share_song"
    const val KeyError = "error"

    // Keys the app sends with now_playing.
    const val KeyTitle = "title"
    const val KeyArtist = "artist"
    const val KeyAlbum = "album"
    const val KeyPlaying = "playing"
    const val KeyDurationMs = "duration_ms"
    const val KeyPositionMs = "position_ms"
    const val KeySongUrl = "song_url"
    const val KeyShareText = "share_text"
    const val KeySeedColor = "seed_color"
    const val KeyPrimaryColor = "primary_color"
    const val KeySecondaryColor = "secondary_color"
    const val KeyBackgroundColor = "background_color"
    const val KeyAudioUri = "audio_uri"
    const val KeyAudioMime = "audio_mime"
    const val KeyAudioName = "audio_name"

    const val FeatureNowPlaying = "now_playing"
    const val FeatureShareSong = "share_song"

    /** What the host said about the calling app. */
    enum class Access(val id: String) {
        /** You allowed it: what it sends is used. */
        Allowed("allowed"),
        /** It said hello, and you haven't decided yet. What it sends is ignored. */
        Pending("pending"),
        /** You turned it off. What it sends is ignored. */
        Blocked("blocked");

        companion object {
            fun byId(id: String?) = entries.firstOrNull { it.id == id }
        }
    }

    data class NowPlaying(
        val app: String,
        val title: String,
        val artist: String?,
        val album: String?,
        val playing: Boolean,
        val songUrl: String?,
        val shareText: String?,
        /** ARGB colors from the album art. [seed] drives the keyboard's color scheme. */
        val seed: Int?,
        val primary: Int?,
        val secondary: Int?,
        val background: Int?,
        val audioUri: String?,
        val audioMime: String?,
        val audioName: String?,
        /** [SystemClock.elapsedRealtime] when this goes stale, if the app never says otherwise. */
        val expiresAt: Long,
    ) {
        fun live(now: Long = SystemClock.elapsedRealtime()) = playing && now < expiresAt

        /** The text Share Song types: the app's own, or "🎵 Title · Artist" and the link. */
        fun text(): String = shareText ?: buildString {
            append("🎵 ").append(title)
            if (!artist.isNullOrBlank()) append(" · ").append(artist)
            if (!songUrl.isNullOrBlank()) append('\n').append(songUrl)
        }
    }

    private const val Prefs = "cool_integrations"
    private val main = Handler(Looper.getMainLooper())

    /** Bumped when an app's access or settings change, so screens redraw. */
    var version by mutableIntStateOf(0)
        private set

    /** The newest song an allowed app told us about, or null. */
    var nowPlaying by mutableStateOf<NowPlaying?>(null)
        private set

    private fun prefs(context: Context) = context.applicationContext.getSharedPreferences(Prefs, Context.MODE_PRIVATE)

    fun access(context: Context, pkg: String): Access? = Access.byId(prefs(context).getString("app:$pkg", null))

    fun setAccess(context: Context, pkg: String, access: Access) {
        prefs(context).edit { putString("app:$pkg", access.id) }
        if (access != Access.Allowed && nowPlaying?.app == pkg) post { nowPlaying = null }
        post { version++ }
    }

    /** Whether the Share Song button may use what [pkg] sends. */
    fun shareSong(context: Context, pkg: String) = prefs(context).getBoolean("share:$pkg", true)

    fun setShareSong(context: Context, pkg: String, on: Boolean) {
        prefs(context).edit { putBoolean("share:$pkg", on) }
        post { version++ }
    }

    fun forget(context: Context, pkg: String) {
        prefs(context).edit { remove("app:$pkg"); remove("share:$pkg"); remove("name:$pkg") }
        if (nowPlaying?.app == pkg) post { nowPlaying = null }
        post { version++ }
    }

    /**
     * The app's own name, or null if Android won't say. Android can hide other apps from us, but
     * not while they're calling, so the name is remembered from then (see [hello]).
     */
    fun appName(context: Context, pkg: String): String? =
        installedName(context, pkg) ?: prefs(context).getString("name:$pkg", null)

    private fun installedName(context: Context, pkg: String): String? = runCatching {
        val pm = context.packageManager
        pm.getApplicationLabel(pm.getApplicationInfo(pkg, 0)).toString().trim().take(60)
    }.getOrNull()?.takeIf { it.isNotEmpty() && it != pkg }

    /** Every app that has said hello, with what you decided. */
    fun apps(context: Context): List<Pair<String, Access>> =
        prefs(context).all.mapNotNull { (k, v) ->
            if (!k.startsWith("app:")) null else Access.byId(v as? String)?.let { k.removePrefix("app:") to it }
        }.sortedBy { it.first }

    /** True when at least one allowed app has Share Song on, so the button is offered. */
    fun shareSongEnabled(context: Context): Boolean =
        apps(context).any { (pkg, access) -> access == Access.Allowed && shareSong(context, pkg) }

    /** True when the Share Song button has something it may share. */
    fun canShareSong(context: Context): Boolean {
        val song = nowPlaying ?: return false
        return access(context, song.app) == Access.Allowed && shareSong(context, song.app)
    }

    /** An app said hello: remember it (as waiting for you) if it's new. */
    internal fun hello(context: Context, pkg: String): Access {
        installedName(context, pkg)?.let { name ->
            if (prefs(context).getString("name:$pkg", null) != name) {
                prefs(context).edit { putString("name:$pkg", name) }
                post { version++ }
            }
        }
        val current = access(context, pkg)
        if (current != null) return current
        prefs(context).edit { putString("app:$pkg", Access.Pending.id) }
        post { version++ }
        return Access.Pending
    }

    /** Reads a now_playing call. Throws IllegalArgumentException for anything malformed. */
    internal fun parse(pkg: String, extras: Bundle): NowPlaying {
        fun text(key: String, max: Int): String? = extras.getString(key)?.trim()?.take(max)?.takeIf { it.isNotEmpty() }
        fun color(key: String): Int? = if (extras.containsKey(key)) extras.getInt(key) or 0xFF000000.toInt() else null
        val title = requireNotNull(text(KeyTitle, 300)) { "title is required" }
        val url = text(KeySongUrl, 2000)?.takeIf { it.startsWith("https://") || it.startsWith("http://") }
        val audio = text(KeyAudioUri, 2000)?.takeIf { it.startsWith("content://") }
        val mime = text(KeyAudioMime, 100)?.takeIf { it.startsWith("audio/") }
        val now = SystemClock.elapsedRealtime()
        val duration = extras.getLong(KeyDurationMs, -1)
        val position = extras.getLong(KeyPositionMs, 0).coerceAtLeast(0)
        // Stale after the song should have ended (plus a minute), or 15 minutes without word, at most an hour.
        val ttl = if (duration > 0) (duration - position).coerceAtLeast(0) + 60_000 else 15 * 60_000L
        return NowPlaying(
            app = pkg,
            title = title,
            artist = text(KeyArtist, 300),
            album = text(KeyAlbum, 300),
            playing = extras.getBoolean(KeyPlaying, true),
            songUrl = url,
            shareText = text(KeyShareText, 1000),
            seed = color(KeySeedColor) ?: color(KeyPrimaryColor),
            primary = color(KeyPrimaryColor),
            secondary = color(KeySecondaryColor),
            background = color(KeyBackgroundColor),
            audioUri = audio,
            audioMime = mime ?: audio?.let { "audio/*" },
            audioName = text(KeyAudioName, 200),
            expiresAt = now + ttl.coerceAtMost(60 * 60_000L),
        )
    }

    internal fun publish(song: NowPlaying) = post { nowPlaying = song }

    internal fun clear(pkg: String) = post { if (nowPlaying?.app == pkg) nowPlaying = null }

    private fun post(block: () -> Unit) {
        if (Looper.myLooper() == Looper.getMainLooper()) block() else main.post(block)
    }
}
