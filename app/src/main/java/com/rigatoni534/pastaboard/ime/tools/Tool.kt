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
    /** The Material Symbols it had before v33, for when new icons are off. */
    @param:DrawableRes val classicIcon: Int,
    @param:DrawableRes val classicFilled: Int,
) {
    Clipboard("clipboard", "Clipboard", R.drawable.tb_clipboard, R.drawable.tb_clipboard_fill, isPanel = true, R.drawable.ms_content_paste, R.drawable.ms_content_paste_fill),
    Undo("undo", "Undo", R.drawable.tb_undo, R.drawable.tb_undo_fill, isPanel = false, R.drawable.ms_undo, R.drawable.ms_undo_fill),
    Voice("voice", "Voice typing", R.drawable.tb_voice, R.drawable.tb_voice_fill, isPanel = true, R.drawable.ms_mic, R.drawable.ms_mic_fill),
    Translate("translate", "Translate", R.drawable.tb_translate, R.drawable.tb_translate_fill, isPanel = true, R.drawable.ms_translate, R.drawable.ms_translate_fill),
    Floating("floating", "Floating", R.drawable.tb_floating, R.drawable.tb_floating_fill, isPanel = false, R.drawable.ms_picture_in_picture_alt, R.drawable.ms_picture_in_picture_alt_fill),
    Resize("resize", "Resize", R.drawable.tb_resize, R.drawable.tb_resize_fill, isPanel = true, R.drawable.ms_height, R.drawable.ms_height_fill),
    /** Experimental: shrinks the keyboard toward one side. */
    OneHanded("one_handed", "One-handed", R.drawable.tb_one_handed, R.drawable.tb_one_handed_fill, isPanel = false, R.drawable.ms_swap_horiz, R.drawable.ms_swap_horiz_fill),
    Numpad("numpad", "Number pad", R.drawable.tb_numpad, R.drawable.tb_numpad_fill, isPanel = true, R.drawable.ms_dialpad, R.drawable.ms_dialpad_fill),
    Theme("theme", "Themes", R.drawable.tb_theme, R.drawable.tb_theme_fill, isPanel = true, R.drawable.ms_palette, R.drawable.ms_palette_fill),
    /** Better Together (Experimental): share the song an allowed app says is playing. */
    ShareSong("share_song", "Share Song", R.drawable.tb_share_song, R.drawable.tb_share_song_fill, isPanel = true, R.drawable.ms_music_note, R.drawable.ms_music_note_fill),
    /** More, Warming up the keyboard: cook burgers on the keys. */
    Grill("grill", "Grill", R.drawable.tb_grill, R.drawable.tb_grill_fill, isPanel = true, R.drawable.ms_lunch_dining, R.drawable.ms_lunch_dining_fill),
    /** Experimental: say autocorrect got something wrong, or start a GitHub issue. */
    Feedback("feedback", "Feedback", R.drawable.tb_feedback, R.drawable.tb_feedback_fill, isPanel = true, R.drawable.ms_feedback, R.drawable.ms_feedback_fill),
    Settings("settings", "Settings", R.drawable.tb_settings, R.drawable.tb_settings_fill, isPanel = false, R.drawable.ms_settings, R.drawable.ms_settings_fill);

    companion object {
        fun byId(id: String): Tool? = entries.firstOrNull { it.id == id }

        /** The tools you can use right now: Share Song once an allowed app has it on, One-handed once it's on in Experimental, Grill while the keyboard is heated. */
        fun available(context: android.content.Context, settings: com.rigatoni534.pastaboard.settings.KeyboardSettings): List<Tool> {
            val shareSong = com.rigatoni534.pastaboard.integrations.CoolIntegrations.shareSongEnabled(context)
            return entries.filter { (it != ShareSong || shareSong) && (it != OneHanded || settings.oneHandedMode) &&
                (it != Feedback || settings.feedbackTool) &&
                (it != Grill || (settings.heatOn && settings.heatGrill)) }
        }
    }
}

/** Whether tools wear Pastaboard's own icons. */
val LocalNewIcons = androidx.compose.runtime.staticCompositionLocalOf { true }

/** The icon to draw, in whichever style is on. */
@androidx.compose.runtime.Composable
@DrawableRes
fun Tool.iconRes(filled: Boolean): Int = when {
    LocalNewIcons.current -> if (filled) iconFilled else icon
    filled -> classicFilled
    else -> classicIcon
}
