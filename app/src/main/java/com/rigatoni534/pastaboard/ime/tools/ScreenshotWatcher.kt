package com.rigatoni534.pastaboard.ime.tools

import android.Manifest
import android.content.ContentUris
import android.content.Context
import android.content.pm.PackageManager
import android.database.ContentObserver
import android.net.Uri
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.provider.MediaStore
import android.util.Size
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import kotlin.concurrent.thread

/** A screenshot taken in the last minute, offered in the toolbar. */
data class FreshScreenshot(val uri: Uri, val thumbnail: ImageBitmap?, val time: Long)

/**
 * Watches for new screenshots (opt-in, needs photo access) so the keyboard can copy them and offer
 * them in the toolbar. Only looks at the newest image, and only when it was taken moments ago.
 */
class ScreenshotWatcher(private val context: Context, private val onNew: (FreshScreenshot) -> Unit = {}) {
    var fresh by mutableStateOf<FreshScreenshot?>(null)
        private set

    private val main = Handler(Looper.getMainLooper())
    private var lastSeen: Uri? = null
    private var registered = false
    private val observer = object : ContentObserver(main) {
        override fun onChange(selfChange: Boolean) = check()
    }

    fun hasPermission(): Boolean {
        val permission = if (Build.VERSION.SDK_INT >= 33) Manifest.permission.READ_MEDIA_IMAGES else Manifest.permission.READ_EXTERNAL_STORAGE
        return context.checkSelfPermission(permission) == PackageManager.PERMISSION_GRANTED
    }

    /** Turns watching on or off (off also clears the current screenshot). */
    fun setEnabled(on: Boolean) {
        val should = on && hasPermission()
        if (should && !registered) {
            context.contentResolver.registerContentObserver(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, true, observer)
            registered = true
        } else if (!should && registered) {
            context.contentResolver.unregisterContentObserver(observer)
            registered = false
            fresh = null
        }
    }

    fun dismiss() {
        fresh = null
    }

    private fun check() {
        thread(name = "screenshot-check") {
            val shot = runCatching { newestScreenshot() }.getOrNull() ?: return@thread
            if (shot.uri == lastSeen) return@thread
            lastSeen = shot.uri
            main.post {
                fresh = shot
                onNew(shot)
            }
        }
    }

    private fun newestScreenshot(): FreshScreenshot? {
        val pathColumn = if (Build.VERSION.SDK_INT >= 29) MediaStore.Images.Media.RELATIVE_PATH else MediaStore.Images.Media.DATA
        val columns = arrayOf(MediaStore.Images.Media._ID, MediaStore.Images.Media.DISPLAY_NAME, MediaStore.Images.Media.DATE_ADDED, pathColumn)
        context.contentResolver.query(
            MediaStore.Images.Media.EXTERNAL_CONTENT_URI, columns, null, null,
            "${MediaStore.Images.Media.DATE_ADDED} DESC",
        )?.use { c ->
            if (!c.moveToFirst()) return null
            val name = c.getString(1).orEmpty()
            val path = c.getString(3).orEmpty()
            val addedMs = c.getLong(2) * 1000
            val isScreenshot = name.contains("screenshot", true) || path.contains("screenshot", true)
            if (!isScreenshot || System.currentTimeMillis() - addedMs > 30_000) return null
            val uri = ContentUris.withAppendedId(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, c.getLong(0))
            val thumb = if (Build.VERSION.SDK_INT >= 29) {
                runCatching { context.contentResolver.loadThumbnail(uri, Size(160, 160), null).asImageBitmap() }.getOrNull()
            } else {
                null
            }
            return FreshScreenshot(uri, thumb, System.currentTimeMillis())
        }
        return null
    }
}
