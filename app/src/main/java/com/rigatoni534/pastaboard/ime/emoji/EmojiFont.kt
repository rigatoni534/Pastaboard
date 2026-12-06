package com.rigatoni534.pastaboard.ime.emoji

import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.text.EmojiSupportMatch
import androidx.compose.ui.text.PlatformTextStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.TextUnit
import androidx.emoji2.text.EmojiCompat

/**
 * Noto Color Emoji for the picker, the same emoji Pixel phones use, on every phone.
 *
 * The font comes from Google Play services through EmojiCompat (downloaded once and shared with
 * other apps, so it adds nothing to the APK). Text styled with [style] draws every emoji in Noto,
 * not only the ones the phone's own font is missing. Until the font is ready (or on phones without
 * Play services) the system emoji font is used.
 */
object EmojiFont {
    /** True once the Noto font has loaded; the picker re-filters its emoji list when it flips. */
    var ready by mutableStateOf(false)
        private set

    @Volatile private var started = false

    fun init(context: Context) {
        if (started) return
        started = true
        runCatching {
            val compat = EmojiCompat.init(context.applicationContext) ?: return
            compat.registerInitCallback(object : EmojiCompat.InitCallback() {
                override fun onInitialized() {
                    ready = true
                }
            })
            // The default setup waits for an activity to resume, which never happens in the
            // keyboard's process on its own: start loading now.
            if (compat.loadState == EmojiCompat.LOAD_STATE_DEFAULT || compat.loadState == EmojiCompat.LOAD_STATE_FAILED) {
                compat.load()
            }
        }
    }

    /** Whether Noto can draw [emoji] (false if Noto isn't loaded). */
    fun canDraw(emoji: CharSequence): Boolean = runCatching {
        ready && EmojiCompat.get().getEmojiMatch(emoji, Int.MAX_VALUE) == EmojiCompat.EMOJI_SUPPORTED
    }.getOrDefault(false)

    fun style(size: TextUnit) = TextStyle(
        fontSize = size,
        platformStyle = PlatformTextStyle(emojiSupportMatch = EmojiSupportMatch.All),
    )
}
