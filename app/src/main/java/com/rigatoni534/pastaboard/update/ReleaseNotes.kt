package com.rigatoni534.pastaboard.update

/** What changed in each version, newest first. Shown once after updating, and in More. */
data class ReleaseNote(val version: String, val title: String, val highlights: List<String>)

val ReleaseNotes = listOf(
    ReleaseNote(
        "0.5.0",
        "Modules grow up",
        listOf(
            "8 new verified modules: Text Expander, Date & Time, Case Converter, Calculator, Word Counter, Kaomoji, Fancy Text and Define",
            "Search modules, update them, or install any older version",
            "Module settings open full screen, and you choose what each module may do",
            "Swipe the space bar to move the cursor (with caps lock on, to select)",
            "New copies and screenshots pop up in the toolbar",
            "A new Home with daily typing stats, your modules and quick settings you pick",
            "Update alerts when you open the app, and a keyboard tour after setup",
        ),
    ),
    ReleaseNote(
        "0.4.1",
        "Styler fixes",
        listOf(
            "Styler can recolor the whole keyboard: suggestions, emoji, panels, popups and more",
            "Fixed crashes when changing Styler settings",
            "Module settings update right away, and installed modules show a Settings button on their card",
        ),
    ),
    ReleaseNote(
        "0.4.0",
        "Modules, Styler and a lot more",
        listOf(
            "Modules: add features from module repos in the new Modules tab",
            "Styler and Styler Advanced modules restyle every part of the keyboard, down to single keys",
            "Autocorrect, suggestions and experimental autopunctuation",
            "Settings redesign with a live keyboard preview, key shapes, number row, sounds and more",
            "A new icon that matches your wallpaper",
            "Check for updates and install them right from More",
            "Ultra Expressive, now in Settings → Extras (try toggling it a few times…)",
        ),
    ),
    ReleaseNote(
        "0.2.0",
        "Smart touch and a toolbar full of tools",
        listOf(
            "Hitboxes that learn how you type, plus a touch trainer",
            "Clipboard, voice typing, translation, floating keyboard and resize",
            "Numpad for number fields and new themes",
        ),
    ),
)

/** The notes for [appVersion] ("0.4.0-beta" matches "0.4.0"), if any. */
fun releaseNoteFor(appVersion: String): ReleaseNote? =
    ReleaseNotes.firstOrNull { appVersion.substringBefore('-') == it.version }
