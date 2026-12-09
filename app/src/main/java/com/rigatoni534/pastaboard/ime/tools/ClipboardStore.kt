package com.rigatoni534.pastaboard.ime.tools

import android.content.ClipDescription
import android.content.ClipboardManager
import android.content.Context
import android.os.Build
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import kotlin.concurrent.thread

data class ClipItem(val text: String, val time: Long)

/**
 * Clipboard history: the most recent copies (how many and for how long is up to the user) plus
 * anything they pin. Stored only on this device. Clips that apps mark as sensitive (passwords)
 * are never kept.
 */
class ClipboardStore(private val context: Context) {
    val recent = mutableStateListOf<ClipItem>()
    /** Something copied just now, offered in the toolbar until used, dismissed or a minute passes. */
    var fresh by mutableStateOf<ClipItem?>(null)
        private set
    val pinned = mutableStateListOf<ClipItem>()

    private val file = File(context.filesDir, "clipboard.json")
    private val manager = context.getSystemService(ClipboardManager::class.java)
    private val listener = ClipboardManager.OnPrimaryClipChangedListener { capture() }
    private var lastSeenTimestamp = 0L

    /** Off: nothing new is recorded and recent copies are forgotten (pinned items stay). */
    var enabled = true
        private set
    private var maxRecent = 5
    private var maxAgeMs = 60 * 60_000L

    fun configure(enabled: Boolean, count: Int, minutes: Int) {
        this.enabled = enabled
        maxRecent = count.coerceIn(1, 10)
        maxAgeMs = minutes.coerceIn(1, 120) * 60_000L
        if (!enabled) fresh = null
        prune()
    }

    /** Drops recent copies that are too old or over the limit. */
    fun prune() {
        val before = recent.size
        val now = System.currentTimeMillis()
        if (!enabled) recent.clear()
        recent.removeAll { now - it.time > maxAgeMs }
        while (recent.size > maxRecent) recent.removeAt(recent.lastIndex)
        if (recent.size != before) save()
    }

    init {
        runCatching {
            val o = JSONObject(file.readText())
            recent += o.optJSONArray("recent").toItems()
            pinned += o.optJSONArray("pinned").toItems()
        }
    }

    fun start() {
        manager?.addPrimaryClipChangedListener(listener)
        capture()
    }

    fun stop() {
        manager?.removePrimaryClipChangedListener(listener)
    }

    /** Reads the current clip (allowed while we're the active keyboard) and adds it to history. */
    fun capture() {
        val clip = runCatching { manager?.primaryClip }.getOrNull() ?: return
        val desc = clip.description
        // Android 8+ stamps each clip; before that, the clip's own identity tells repeats apart.
        val stamp = if (Build.VERSION.SDK_INT >= 26) desc.timestamp else System.identityHashCode(clip).toLong()
        if (stamp != 0L && stamp == lastSeenTimestamp) return
        lastSeenTimestamp = stamp
        if (!enabled || isSensitive(desc)) return
        // Images (like auto-copied screenshots) aren't text history.
        if ((0 until desc.mimeTypeCount).none { desc.getMimeType(it).startsWith("text/") }) return
        val text = clip.getItemAt(0)?.coerceToText(context)?.toString()?.takeIf { it.isNotBlank() } ?: return
        if (pinned.any { it.text == text }) return
        recent.removeAll { it.text == text }
        val item = ClipItem(text, System.currentTimeMillis())
        recent.add(0, item)
        prune()
        // Only offer it if it was really just copied (not an old clip seen on startup).
        if (stamp == 0L || System.currentTimeMillis() - stamp < 60_000) fresh = item
        save()
    }

    fun dismissFresh() {
        fresh = null
    }

    /** Plain text on the clipboard right now (keyboards may read it while they're in use). */
    fun currentText(): String =
        runCatching { manager?.primaryClip?.getItemAt(0)?.coerceToText(context)?.toString() }.getOrNull().orEmpty()

    fun setText(text: String) {
        manager?.setPrimaryClip(android.content.ClipData.newPlainText("Pastaboard", text))
    }

    /** Puts an image (by content URI) on the clipboard, e.g. a screenshot. */
    fun setImage(uri: android.net.Uri, label: String) {
        runCatching { manager?.setPrimaryClip(android.content.ClipData.newUri(context.contentResolver, label, uri)) }
    }

    fun pin(item: ClipItem) {
        recent.remove(item)
        if (pinned.none { it.text == item.text }) pinned.add(0, item)
        save()
    }

    fun unpin(item: ClipItem) {
        pinned.remove(item)
        recent.add(0, item.copy(time = System.currentTimeMillis()))
        prune()
        save()
    }

    fun delete(item: ClipItem) {
        recent.remove(item)
        pinned.remove(item)
        save()
    }

    fun clearRecent() {
        recent.clear()
        save()
    }

    private fun isSensitive(desc: ClipDescription): Boolean {
        if (Build.VERSION.SDK_INT < 24) return false // No clip extras before Android 7.
        val extras = desc.extras ?: return false
        // ClipDescription.EXTRA_IS_SENSITIVE (API 33); older apps used the same key by convention.
        return extras.getBoolean("android.content.extra.IS_SENSITIVE", false)
    }

    private fun save() {
        val json = JSONObject()
            .put("recent", JSONArray(recent.map { it.toJson() }))
            .put("pinned", JSONArray(pinned.map { it.toJson() }))
            .toString()
        thread(name = "clipboard-save") { runCatching { file.writeText(json) } }
    }

    private fun ClipItem.toJson() = JSONObject().put("text", text).put("time", time)

    private fun JSONArray?.toItems(): List<ClipItem> {
        if (this == null) return emptyList()
        return (0 until length()).mapNotNull { i ->
            optJSONObject(i)?.let { ClipItem(it.optString("text"), it.optLong("time")) }
        }.filter { it.text.isNotEmpty() }
    }
}
