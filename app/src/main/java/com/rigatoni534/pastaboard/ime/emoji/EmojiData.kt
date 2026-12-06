package com.rigatoni534.pastaboard.ime.emoji

import android.content.Context
import android.graphics.Paint
import androidx.annotation.DrawableRes
import com.rigatoni534.pastaboard.R
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import androidx.emoji2.emojipicker.R as PickerR

/** One emoji plus its variants (skin tones / genders). [variants] is empty when there are none. */
data class Emoji(val base: String, val variants: List<String>)

data class EmojiCategory(
    val name: String,
    @param:DrawableRes val icon: Int,
    @param:DrawableRes val iconFilled: Int,
    val emojis: List<Emoji>,
)

/**
 * Emoji lists come from the CSV files bundled in androidx.emoji2:emoji2-emojipicker
 * (one emoji per line, variants comma-separated). Emojis neither Noto Color Emoji ([EmojiFont])
 * nor the device font can draw are dropped.
 */
object EmojiData {
    private class Source(val raw: Int, val name: String, val icon: Int, val iconFilled: Int)

    private val sources = listOf(
        Source(PickerR.raw.emoji_category_emotions, "Smileys & emotions", R.drawable.ms_sentiment_satisfied, R.drawable.ms_sentiment_satisfied_fill),
        Source(PickerR.raw.emoji_category_people, "People", R.drawable.ms_emoji_people, R.drawable.ms_emoji_people_fill),
        Source(PickerR.raw.emoji_category_animals_nature, "Animals & nature", R.drawable.ms_emoji_nature, R.drawable.ms_emoji_nature_fill),
        Source(PickerR.raw.emoji_category_food_drink, "Food & drink", R.drawable.ms_emoji_food_beverage, R.drawable.ms_emoji_food_beverage_fill),
        Source(PickerR.raw.emoji_category_travel_places, "Travel & places", R.drawable.ms_emoji_transportation, R.drawable.ms_emoji_transportation_fill),
        Source(PickerR.raw.emoji_category_activity, "Activities", R.drawable.ms_emoji_events, R.drawable.ms_emoji_events_fill),
        Source(PickerR.raw.emoji_category_objects, "Objects", R.drawable.ms_emoji_objects, R.drawable.ms_emoji_objects_fill),
        Source(PickerR.raw.emoji_category_symbols, "Symbols", R.drawable.ms_emoji_symbols, R.drawable.ms_emoji_symbols_fill),
        Source(PickerR.raw.emoji_category_flags, "Flags", R.drawable.ms_flag, R.drawable.ms_flag_fill),
    )

    private val mutex = Mutex()
    @Volatile private var cached: List<EmojiCategory>? = null
    /** Whether [cached] was filtered knowing what Noto can draw. */
    @Volatile private var cachedWithNoto = false

    private fun fresh(): List<EmojiCategory>? = cached?.takeIf { cachedWithNoto || !EmojiFont.ready }

    /** Returns the categories immediately if already loaded, otherwise null. */
    fun peek(): List<EmojiCategory>? = cached

    suspend fun load(context: Context): List<EmojiCategory> {
        fresh()?.let { return it }
        return mutex.withLock {
            fresh() ?: withContext(Dispatchers.Default) {
                val noto = EmojiFont.ready
                val paint = Paint()
                val drawable: (String) -> Boolean = { e -> (noto && EmojiFont.canDraw(e)) || paint.hasGlyph(e) }
                sources.map { src ->
                    val emojis = context.resources.openRawResource(src.raw).bufferedReader().useLines { lines ->
                        lines.mapNotNull { line ->
                            val parts = line.split(',').map(String::trim).filter(String::isNotEmpty)
                            val ok = parts.filter(drawable)
                            if (ok.isEmpty()) null
                            else Emoji(ok.first(), if (ok.size > 1) ok else emptyList())
                        }.toList()
                    }
                    EmojiCategory(src.name, src.icon, src.iconFilled, emojis)
                }.also { cachedWithNoto = noto }
            }.also { cached = it }
        }
    }
}

/** Recently used emojis, newest first, kept in app-private SharedPreferences. */
class EmojiRecents(context: Context) {
    private val prefs = context.getSharedPreferences("emoji", Context.MODE_PRIVATE)

    fun get(): List<String> =
        prefs.getString(KEY, null)?.split('\n')?.filter(String::isNotEmpty).orEmpty()

    fun add(emoji: String): List<String> {
        val updated = (listOf(emoji) + get().filterNot { it == emoji }).take(MAX)
        prefs.edit().putString(KEY, updated.joinToString("\n")).apply()
        return updated
    }

    private companion object {
        const val KEY = "recent"
        const val MAX = 32
    }
}
