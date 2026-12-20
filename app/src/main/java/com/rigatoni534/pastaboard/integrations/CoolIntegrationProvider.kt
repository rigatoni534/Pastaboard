package com.rigatoni534.pastaboard.integrations

import android.content.ContentProvider
import android.content.ContentValues
import android.database.Cursor
import android.net.Uri
import android.os.Bundle
import android.os.SystemClock
import com.rigatoni534.pastaboard.AppChannel
import com.rigatoni534.pastaboard.settings.SettingsRepository
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import com.rigatoni534.pastaboard.integrations.CoolIntegrations as CI

/**
 * The door other apps knock on: `ContentResolver.call(content://<authority>, method, null, extras)`.
 * Android fills in [getCallingPackage], so we always know which app is asking. Only `call` is
 * used; the provider has no rows.
 */
class CoolIntegrationProvider : ContentProvider() {
    private val recent = HashMap<String, ArrayDeque<Long>>()

    override fun onCreate() = true

    override fun call(method: String, arg: String?, extras: Bundle?): Bundle {
        val context = context ?: return error("not ready")
        val caller = callingPackage ?: return error("unknown caller")
        if (caller == context.packageName) return error("can't call yourself")
        if (tooFast(caller)) return error("too many calls, slow down")
        val access = CI.hello(context, caller)
        val songColors = runCatching { runBlocking { SettingsRepository.flow(context).first().songColors } }.getOrDefault(false)
        val out = Bundle().apply {
            putInt(CI.KeyProtocol, CI.Protocol)
            putString(CI.KeyHost, "Pastaboard")
            putString(CI.KeyHostVersion, AppChannel.displayVersion)
            putStringArray(CI.KeyFeatures, arrayOf(CI.FeatureNowPlaying, CI.FeatureShareSong))
            putString(CI.KeyStatus, access.id)
            putBoolean(CI.KeySongColors, access == CI.Access.Allowed && songColors)
            putBoolean(CI.KeyShareSong, access == CI.Access.Allowed && CI.shareSong(context, caller))
        }
        when (method) {
            CI.MethodHello -> Unit
            CI.MethodNowPlaying -> {
                val song = try {
                    CI.parse(caller, extras ?: return error("no song sent"))
                } catch (e: IllegalArgumentException) {
                    return error(e.message ?: "bad song")
                }
                if (access == CI.Access.Allowed) CI.publish(song)
            }
            CI.MethodClearNowPlaying -> if (access == CI.Access.Allowed) CI.clear(caller)
            else -> return error("unknown method $method")
        }
        return out
    }

    /** At most 20 calls a second from one app (a seek bar sending every frame would be too many). */
    private fun tooFast(pkg: String): Boolean = synchronized(recent) {
        val now = SystemClock.elapsedRealtime()
        val times = recent.getOrPut(pkg) { ArrayDeque() }
        while (times.isNotEmpty() && now - times.first() > 1000) times.removeFirst()
        if (times.size >= 20) return true
        times.addLast(now)
        false
    }

    private fun error(message: String) = Bundle().apply {
        putInt(CI.KeyProtocol, CI.Protocol)
        putString(CI.KeyStatus, "error")
        putString(CI.KeyError, message)
    }

    override fun query(uri: Uri, projection: Array<out String>?, selection: String?, selectionArgs: Array<out String>?, sortOrder: String?): Cursor? = null
    override fun getType(uri: Uri): String? = null
    override fun insert(uri: Uri, values: ContentValues?): Uri? = null
    override fun delete(uri: Uri, selection: String?, selectionArgs: Array<out String>?) = 0
    override fun update(uri: Uri, values: ContentValues?, selection: String?, selectionArgs: Array<out String>?) = 0
}
