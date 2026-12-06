package com.rigatoni534.pastaboard.ime.emoji

import android.content.Context
import android.graphics.Paint
import android.graphics.Typeface
import android.os.Handler
import android.os.Looper
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.text.EmojiSupportMatch
import androidx.compose.ui.text.PlatformTextStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.TextUnit

/**
 * Noto Color Emoji for the picker, the same emoji Pixel phones use, on every phone (Samsung and
 * other phones with their own emoji font included).
 *
 * The font ships inside the app (assets/fonts/NotoColorEmoji.ttf, from github.com/googlefonts/noto-emoji,
 * SIL Open Font License) so it doesn't depend on Google Play services or a download. Text styled
 * with [style] is drawn with it directly; anything Noto doesn't have falls back to the phone's font.
 * It loads in the background when the keyboard starts; until then the phone's emoji are shown.
 */
object EmojiFont {
    private const val Asset = "fonts/NotoColorEmoji.ttf"

    /** True once the Noto font has loaded; the picker re-filters its emoji list when it flips. */
    var ready by mutableStateOf(false)
        private set

    /** The font for emoji text, or null while it's loading (or if it failed to load). */
    var family by mutableStateOf<FontFamily?>(null)
        private set

    @Volatile private var typeface: Typeface? = null
    @Volatile private var started = false

    fun init(context: Context) {
        if (started) return
        started = true
        val app = context.applicationContext
        Thread({
            val tf = runCatching { Typeface.createFromAsset(app.assets, Asset) }.getOrNull() ?: return@Thread
            typeface = tf
            Handler(Looper.getMainLooper()).post {
                family = FontFamily(tf)
                ready = true
            }
        }, "noto-emoji").start()
    }

    private val paint = ThreadLocal.withInitial { Paint() }

    /** Whether Noto has [emoji] (false if Noto isn't loaded). */
    fun canDraw(emoji: String): Boolean {
        val tf = typeface ?: return false
        val p = paint.get()!!
        p.typeface = tf
        return p.hasGlyph(emoji)
    }

    /**
     * Emoji text in Noto. Reads [family], so composables using it redraw once the font loads.
     * EmojiCompat is kept out of it, since it would swap in its own emoji font.
     */
    fun style(size: TextUnit): TextStyle {
        val f = family
        // Cached, since every cell in the grid asks for it.
        if (f !== cachedFor) { styles.clear(); cachedFor = f }
        return styles.getOrPut(size) {
            TextStyle(fontSize = size, fontFamily = f, platformStyle = PlatformTextStyle(emojiSupportMatch = EmojiSupportMatch.None))
        }
    }

    private var cachedFor: FontFamily? = null
    private val styles = HashMap<TextUnit, TextStyle>()
}
