package com.rigatoni534.pastaboard.update

/** What changed in each version, newest first. Shown once after updating, and in More. */
data class ReleaseNote(val version: String, val title: String, val highlights: List<String>)

val ReleaseNotes = listOf(
    ReleaseNote(
        "v2",
        "Pastaboard 2 on Lite",
        listOf(
            "Everything new in Pastaboard 2.0.0, on Android 6 and up",
            "Smarter autocorrect, a personal dictionary, and autopunctuation that knows many more phrases",
            "Fix one key's hitbox in Smart touch",
            "Noto Color Emoji built in, so new emoji show up even on older Android",
            "Real nature photo backgrounds, a Pixel-style setup and smoother motion everywhere",
        ),
    ),
    ReleaseNote(
        "v1",
        "Pastaboard Lite",
        listOf(
            "Everything from Pastaboard 1.0.1, now on Android 6 and 7 too",
            "Installs next to stable Pastaboard and updates itself from its own releases",
            "Backspace deletes whole emoji (flags, families, skin tones) even on Android 6",
            "On Android 6 and 7, vibration strength works by making the buzz shorter or longer",
        ),
    ),
    ReleaseNote(
        "2.0.0",
        "Pastaboard 2",
        listOf(
            "Everything tried out in Pastaboard Experimental, now in Pastaboard",
            "Smarter autocorrect (names get capitals, run-together words get split) and a personal dictionary for your own words, shortcuts and blocked words",
            "Autopunctuation knows many more contractions and phrases, and adds question marks when you send",
            "Fix one key: reset, lock or hand-adjust a single key's hitbox in Smart touch",
            "Noto Color Emoji built in, on every phone, in a roomier emoji picker",
            "Ready-made backgrounds: real nature photos and Expressive shapes in your colors",
            "A Pixel-style setup, livelier Home, and smoother motion everywhere",
            "Copying data between Pastaboard apps works with builds signed by another key too, after a warning",
        ),
    ),
    ReleaseNote(
        "1.0.1",
        "Try Experimental",
        listOf(
            "New in More: download Pastaboard Experimental, a separate app where new features land first",
            "Copy your settings, themes, learned typing, touch data, clipboard and modules over to it in one tap",
        ),
    ),
    ReleaseNote(
        "1.0.0",
        "Pastaboard 1.0",
        listOf(
            "Out of beta! Thanks for testing every build",
            "Clearing learned words in Privacy & data now really clears them, and clears your autocorrect fixes too",
            "Installing updates is safer: only the system installer can be opened from an update",
            "Smaller fixes and polish all over",
        ),
    ),
    ReleaseNote(
        "0.6.6",
        "Spammer",
        listOf(
            "New module: Spammer types something over and over until you tap it again (get it in Modules)",
            "With tap to quick paste on, the clipboard stays open after pasting and sending",
        ),
    ),
    ReleaseNote(
        "0.6.5",
        "Smarter touch",
        listOf(
            "Hitboxes now learn from fixes you make later: going back to fix a word, picking a suggestion, or keeping an autocorrection",
            "Autocorrect learns your own fixes and stops making corrections you undo",
            "The touch trainer now uses your real keyboard",
            "New setting to always show hitboxes on the keyboard",
        ),
    ),
    ReleaseNote(
        "0.6.4",
        "Resize your keys",
        listOf(
            "New Key size settings: make keys wider or narrower and taller or shorter, without changing the keyboard's size",
            "Keys & typing now has a live preview at the top",
        ),
    ),
    ReleaseNote(
        "0.6.3",
        "Never miss an update",
        listOf(
            "Every time you open Pastaboard it checks for an update and pops up to install it right there",
            "Swiping back now shows the screen you're going back to underneath, so you can see where you'll land",
        ),
    ),
    ReleaseNote(
        "0.6.2",
        "Frosted glass everywhere",
        listOf(
            "With a background picture and key blur on, the toolbar, suggestions, clipboard, menu, emoji tabs and key popups are frosted glass too",
        ),
    ),
    ReleaseNote(
        "0.6.1",
        "Frame your background",
        listOf(
            "Move and crop your background image: drag to move it, pinch to zoom",
            "Key blur: keys can frost the picture behind them like glass",
        ),
    ),
    ReleaseNote(
        "0.6.0",
        "Clipboard and backgrounds",
        listOf(
            "New Clipboard settings: turn history on or off, and choose how many copies to keep and for how long",
            "Quick paste: swipe a clipboard item right to paste it and send it in one go (or turn it on for taps too)",
            "Screenshots can be copied to your clipboard automatically",
            "Put one of your photos behind the keys, with tone and key opacity controls",
            "14 new themes, from Mint and Sakura to Neon and Aurora",
            "The Omni slot on the right of the toolbar now sits on a scallop",
        ),
    ),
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
