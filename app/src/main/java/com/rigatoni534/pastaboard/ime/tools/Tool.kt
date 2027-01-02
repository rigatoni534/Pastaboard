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
    Clipboard("clipboard", "Clipboard", R.drawable.tb_clipboard, R.drawable.tb_clipboard_fill, isPanel = true),
    Undo("undo", "Undo", R.drawable.tb_undo, R.drawable.tb_undo_fill, isPanel = false),
    Voice("voice", "Voice typing", R.drawable.tb_voice, R.drawable.tb_voice_fill, isPanel = true),
    Translate("translate", "Translate", R.drawable.tb_translate, R.drawable.tb_translate_fill, isPanel = true),
    Floating("floating", "Floating", R.drawable.tb_floating, R.drawable.tb_floating_fill, isPanel = false),
    Resize("resize", "Resize", R.drawable.tb_resize, R.drawable.tb_resize_fill, isPanel = true),
    /** Experimental: shrinks the keyboard toward one side. */
    OneHanded("one_handed", "One-handed", R.drawable.tb_one_handed, R.drawable.tb_one_handed_fill, isPanel = false),
    Numpad("numpad", "Number pad", R.drawable.tb_numpad, R.drawable.tb_numpad_fill, isPanel = true),
    Theme("theme", "Themes", R.drawable.tb_theme, R.drawable.tb_theme_fill, isPanel = true),
    /** Better Together (Experimental): share the song an allowed app says is playing. */
    ShareSong("share_song", "Share Song", R.drawable.tb_share_song, R.drawable.tb_share_song_fill, isPanel = true),
    /** More, Warming up the keyboard: cook burgers on the keys. */
    Grill("grill", "Grill", R.drawable.tb_grill, R.drawable.tb_grill_fill, isPanel = true),
    /** Experimental: say autocorrect got something wrong, or start a GitHub issue. */
    Feedback("feedback", "Feedback", R.drawable.tb_feedback, R.drawable.tb_feedback_fill, isPanel = true),
    Settings("settings", "Settings", R.drawable.tb_settings, R.drawable.tb_settings_fill, isPanel = false);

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
