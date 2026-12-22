package com.rigatoni534.pastaboard.ime.tools

import androidx.annotation.DrawableRes
import com.rigatoni534.pastaboard.R

/** Everything that can live in the toolbar. Panels replace the keys; actions run immediately. */
enum class Tool(
    val id: String,
    val label: String,
    @param:DrawableRes val icon: Int,
    @param:DrawableRes val iconFilled: Int,
    val isPanel: Boolean,
) {
    Clipboard("clipboard", "Clipboard", R.drawable.ms_content_paste, R.drawable.ms_content_paste_fill, isPanel = true),
    Undo("undo", "Undo", R.drawable.ms_undo, R.drawable.ms_undo_fill, isPanel = false),
    Voice("voice", "Voice typing", R.drawable.ms_mic, R.drawable.ms_mic_fill, isPanel = true),
    Translate("translate", "Translate", R.drawable.ms_translate, R.drawable.ms_translate_fill, isPanel = true),
    Floating("floating", "Floating", R.drawable.ms_picture_in_picture_alt, R.drawable.ms_picture_in_picture_alt_fill, isPanel = false),
    Resize("resize", "Resize", R.drawable.ms_height, R.drawable.ms_height_fill, isPanel = true),
    /** Experimental: shrinks the keyboard toward one side. */
    OneHanded("one_handed", "One-handed", R.drawable.ms_swap_horiz, R.drawable.ms_swap_horiz_fill, isPanel = false),
    Numpad("numpad", "Number pad", R.drawable.ms_dialpad, R.drawable.ms_dialpad_fill, isPanel = true),
    Theme("theme", "Themes", R.drawable.ms_palette, R.drawable.ms_palette_fill, isPanel = true),
    /** Cool Integrations (Experimental): share the song an allowed app says is playing. */
    ShareSong("share_song", "Share Song", R.drawable.ms_music_note, R.drawable.ms_music_note_fill, isPanel = true),
    /** More, Warming up the keyboard: cook burgers on the keys. */
    Grill("grill", "Grill", R.drawable.ms_lunch_dining, R.drawable.ms_lunch_dining_fill, isPanel = true),
    Settings("settings", "Settings", R.drawable.ms_settings, R.drawable.ms_settings_fill, isPanel = false);

    companion object {
        fun byId(id: String): Tool? = entries.firstOrNull { it.id == id }

        /** The tools you can use right now: Share Song once an allowed app has it on, One-handed once it's on in Experimental, Grill while the keyboard is heated. */
        fun available(context: android.content.Context, settings: com.rigatoni534.pastaboard.settings.KeyboardSettings): List<Tool> {
            val shareSong = com.rigatoni534.pastaboard.integrations.CoolIntegrations.shareSongEnabled(context)
            return entries.filter { (it != ShareSong || shareSong) && (it != OneHanded || settings.oneHandedMode) &&
                (it != Grill || (settings.heatOn && settings.heatGrill)) }
        }
    }
}
