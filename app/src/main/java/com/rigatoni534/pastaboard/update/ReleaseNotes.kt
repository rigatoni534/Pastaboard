package com.rigatoni534.pastaboard.update

/** What changed in each version, newest first. Shown once after updating, and in More. */
data class ReleaseNote(val version: String, val title: String, val highlights: List<String>)

val ReleaseNotes = listOf(
    ReleaseNote(
        "v34",
        "Floating keyboard fix for Discord",
        listOf(
            "Switching to the floating keyboard in Discord no longer leaves a big gap under the message box",
        ),
    ),
    ReleaseNote(
        "v33",
        "Autocomplete, new tools and a home screen widget",
        listOf(
            "Autocomplete: gray text finishes your word or phrase. Swipe right on space to take it, left to dismiss it. Off by default, in Settings",
            "Emoji suggestions while you type",
            "Voice typing lives in the toolbar, so the keys stay put, and the arrow shrinks the keyboard to just the voice controls",
            "Voice typing no longer keeps restarting when you go quiet, can tidy up grammar, and learns words it gets wrong",
            "New toolbar icons, a new Tools menu, and a much simpler way to customize your toolbar",
            "Google Sans Flex is the font now, with sliders for roundness, width and weight. Your phone's font is still in the list",
            "With it on, letters get bolder as you press them",
            "The space bar can say \"space\" or show a line, and the new toolbar icons can be switched off",
            "The floating keyboard no longer covers the bottom of the screen with a black strip",
            "Searching emoji stays in the emoji menu",
            "New experiment: Feedback, to tell autocorrect it got something wrong or start a GitHub issue",
            "Stats now count your typos, and what's in your dictionary",
            "Better Together is at 90%, almost ready to ship",
            "A widget with your typing stats and a theme picker, drawn by your home screen (Hearth 1.1.0 or newer)",
            "Your home screen asks you first, and only gets counts and theme colors, never what you typed",
        ),
    ),
    ReleaseNote(
        "v32",
        "Crash fix",
        listOf(
            "Fixed v31 crashing the moment the keyboard or app opened",
        ),
    ),
    ReleaseNote(
        "v31",
        "Better Together and a Stats widget",
        listOf(
            "Cool Integrations is now called Better Together, like in PastaPlayer",
            "Song colors now recolor the Pastaboard app too, not just the keyboard",
            "New Stats widget: today's words, typing time and your week, in Material 3 Expressive",
        ),
    ),
    ReleaseNote(
        "v30",
        "Better voice typing",
        listOf(
            "Voice typing uses your phone's on-device speech engine where it has one: one continuous session instead of restarting after every sentence",
            "Fixed voice typing turning itself on and off in the background: it now stops the moment the keyboard hides, and ends after a long silence",
            "New: Censor swear words, off by default, so you get the real word instead of \"f***\"",
            "Soft new chimes when voice typing starts and stops (can be turned off)",
        ),
    ),
    ReleaseNote(
        "v29",
        "Warming up the keyboard",
        listOf(
            "Warming up the keyboard, at the top of More: the keys heat up and glow red hot",
            "Set the temperature, from a dull glow at 200 °C to white hot at 1500 °C",
        ),
    ),
    ReleaseNote(
        "v28",
        "Glide typing",
        listOf(
            "Glide typing: swipe across the letters to type a word. Turn it on in More > Experimental",
            "Ten more letter layouts, from AZERTY and QWERTZ to Dvorak and Colemak",
            "One-handed mode: a narrower keyboard on the side your thumb is on",
            "The Experimental page has a card for each feature, with how stable it is and how close it is to stable Pastaboard",
            "New Year's fireworks in Extras, from December 30 to January 2",
        ),
    ),
    ReleaseNote(
        "v27",
        "Cool Integrations",
        listOf(
            "Cool Integrations: music apps can tell Pastaboard what's playing, once you allow them",
            "Song colors: the keyboard takes on the colors of the song that's playing",
            "Share Song: a toolbar button that shares the song, and its audio file if the app offers one",
            "The Experimental button in More is full width, with how many experiments there are",
        ),
    ),
    ReleaseNote(
        "v26",
        "Back where they belong",
        listOf(
            "Liquid glass is its own page in Settings again, like stable Pastaboard",
            "Faithful Expressive is back in Settings > Extras",
            "Experimental in More is now a small button at the top right, under the card",
        ),
    ),
    ReleaseNote(
        "v25",
        "Fix",
        listOf(
            "Fixed a solid screen covering the whole app when glass was turned off for other pages",
        ),
    ),
    ReleaseNote(
        "v24",
        "Setup downloads",
        listOf(
            "New Modules step in setup: pick from Pastaboard-checked modules and they install when setup ends",
            "Translation picked in setup now downloads after setup instead of right away",
            "After setup, a loading screen with Home's bouncing shapes, the shape-shifting loader, a line saying what's happening and a progress bar",
            "Touch trainer (and other pages) no longer show shapes behind them when glass is turned off for other pages",
        ),
    ),
    ReleaseNote(
        "v23",
        "Expressive setup",
        listOf(
            "On the welcome screen, the cookie bounces on the big circle and gets a random number of scallops every time it lands; nothing else moves",
            "Setup steps get the Expressive touch: a squiggly progress line that slides between steps, and each step's icon in a shape that morphs into the next",
            "New setup steps: pick a look (theme, wallpaper colors, pure black) and how it feels (key shape, vibration, number row, key pop-ups)",
            "Experimental-only setup steps: a heads-up about Experimental, and a chance to try liquid glass",
        ),
    ),
    ReleaseNote(
        "v22",
        "Pixel-style setup",
        listOf(
            "Setup looks like a Pixel's: thin outlined shapes, a big welcome low on the screen, a short list, and Skip / Get started at the bottom",
            "Long-press menus are a grid of up to 3×3; slide up, down or sideways to pick",
            "< and > are easier: hold ( or ) for them, or hold k or l and slide over",
            "Experimental and Developer options are their own pages in More, like Extras",
            "Liquid glass has a Where section: choose glass for the keyboard, Home, other pages, the tab bar and popups, and the shapes behind pages",
        ),
    ),
    ReleaseNote(
        "v21",
        "Hold for more",
        listOf(
            "Long-press keys for more: accents on letters, and several related symbols on the symbol pages. Slide to the one you want and let go",
            "New Number pad tool: the number pad whenever you want it, just digits, a point and a minus",
            "Setup looks like a Pixel's now: a big tilted rounded square, and a shape that bounces in front of it, turning into the next shape every time it lands",
            "Developer options in More: redo setup for real, or Larp it to see every screen without changing anything",
            "Liquid glass moved to More, under Experimental, with Faithful Liquid Glass (Apple's way) and Faithful Expressive (Material 3 Expressive by the book)",
            "Faster liquid glass: the app is only captured for glass while a popup is open, and Home's shapes pause while another page covers them",
        ),
    ),
    ReleaseNote(
        "v20",
        "Real snow, glass popups",
        listOf(
            "Snow that piles up is smooth and rounded, white on top and a cool blue-grey deeper in, instead of peach-colored steps with an outline",
            "Falling snow is white",
            "Icons in the snow are pressed in: a darker snow color, with thick rounded lines",
            "Popups like the update dialog are real liquid glass now, bending and blurring the app behind them",
            "In liquid glass mode every page has still shapes behind it, so Settings, Modules, Train and More aren't flat black",
        ),
    ),
    ReleaseNote(
        "v19",
        "Clear glass",
        listOf(
            "Glass cards are clear now: a thin smoky tint instead of a muddy brown-grey fill",
            "Light catches the rim of each pane from the top, like real glass, and the edges bend what's behind them more",
            "Home's bouncing shapes are full color and drift behind every card, so there's always something to see through the glass",
        ),
    ),
    ReleaseNote(
        "v18",
        "Brighter glass",
        listOf(
            "Liquid glass is no longer darker than the normal app: cards and panels are lighter and catch a soft glow from the top",
            "Clarity only makes panes clearer now; switches, buttons and accent colors stay solid at every setting, even Crystal",
            "Cards on Home are glass over the bouncing shapes, so you can see them bend and blur behind",
            "Extras, Stats, Wrapped and the tour no longer show the More page through them",
        ),
    ),
    ReleaseNote(
        "v17",
        "Everything is glass",
        listOf(
            "Liquid glass now covers the whole app: buttons, switches, sliders, radio buttons, checkboxes, chips, toggle buttons, text fields, cards, icon badges and the top bars",
            "Glass buttons and controls swell and bend when you press them; switch and slider knobs turn into clear lenses while held",
            "Dialogs, sheets, menus and the date picker are see-through glass and blur the app behind them (Android 12+)",
            "Scrolling under a title bar fades the page out softly, like iOS",
        ),
    ),
    ReleaseNote(
        "v16",
        "Liquid tabs",
        listOf(
            "Grab the glass pill in the tab bar and slide it between tabs: it lifts and magnifies under your finger, then settles on a tab",
            "The pill stretches like a drop of liquid as it moves",
            "The keyboard's glass toolbar is a straight strip again, no rounded ends",
            "Clipboard items are liquid glass too",
        ),
    ),
    ReleaseNote(
        "v15",
        "Glass, done properly",
        listOf(
            "Liquid glass gets a floating glass tab bar with a sliding glass pill, like iOS 26. The page scrolls under it and bends through it",
            "The app keeps its normal dark background, and the glass has no outlines anywhere",
            "The keyboard's toolbar and tools are glass too",
            "Liquid glass settings (More → Extras): in the app, on the keyboard, clarity, blur, refraction and rainbow edges",
        ),
    ),
    ReleaseNote(
        "v14",
        "Glass fixes",
        listOf(
            "Liquid glass no longer crashes the app",
            "Glass keys lose the bright outline, so they're just glass",
            "The bottom bar's glass has rounded top corners",
        ),
    ),
    ReleaseNote(
        "v13",
        "Liquid glass and a Superstorm",
        listOf(
            "Liquid glass (More → Extras): the app and the keyboard turn to glass that bends and blurs the colors behind it",
            "Superstorm: a new snowfall rate past Blizzard, with 8 times the snow",
            "With Keep it between visits on, snow builds up anywhere on screen, as high as it likes, and slides wherever gravity pulls it as you turn your phone",
            "Once the snow covers the bottom bar, its icons look drawn into the snow",
        ),
    ),
    ReleaseNote(
        "v12",
        "Fixes",
        listOf(
            "Emoji search no longer crashes the keyboard",
            "The Pastaboard Experimental card is now the card at the top of More, and Open Pastaboard finally fits",
        ),
    ),
    ReleaseNote(
        "v11",
        "Smarter everything",
        listOf(
            "Smart Expressive (Settings → Extras): whatever you tap swells up and melts into the page it opens, and back shrinks it home",
            "Autopunctuation learns: delete a comma it added and it tries another mark next time. Keep deleting and it just uses what you type",
            "Snowfall settings in Extras: snow on the keyboard, keep the pile between visits, make it stay put, a Clear snow button, and sliders for speed and amount",
            "Voice typing is steadier, with far fewer error messages, smarter punctuation and capitals, and it can live in the toolbar (Settings → Toolbar)",
            "Translate stays the size of the toolbar and types the translation as you go",
            "Extra symbol row: with the number row on, symbol pages get another row of symbols so the keys match the letters",
            "Predictive back works everywhere now",
        ),
    ),
    ReleaseNote(
        "v10",
        "Backups and emoji search",
        listOf(
            "Export your theme, settings, Smart Touch data and more to a .board file, choosing exactly what goes in, and import it anywhere (More → Backup)",
            "Emoji search: tap the magnifier in the emoji keyboard and type. Long-press any emoji to see its name",
            "Hide toolbar (Settings → Toolbar): hide all of it and grow the keys, hide all of it, or hide just the tools",
            "Snowfall is more Expressive: spinning shape flakes that stretch and squish, and a jelly snow pile that ripples",
        ),
    ),
    ReleaseNote(
        "v9",
        "Let it snow",
        listOf(
            "All stats: tap the arrow on Home to see words, characters and typing time for all time, any year, month, week or day, with charts and details",
            "Pastaboard Wrapped: on December 25, unwrap your whole year of typing with fun facts. Merry Christmas!",
            "New Extras page in More, with Snowfall (December 1 to February 1): snow that follows your phone's tilt and piles up",
        ),
    ),
    ReleaseNote(
        "v8",
        "Expressives",
        listOf(
            "A new Expressives row in Background, with four moving backgrounds: Float (the old Expressive), Bounce, Spin and React",
            "Bounce: the shapes fall and bounce off the floor. Spin: each one spins at its own pace. React: they wake up as you type",
            "Every Expressive has its own settings: jellyness, shape count, speed, shape size and opacity, and a style setting (bounciness, spin pace or reaction)",
            "Turn individual shapes on or off for each Expressive",
        ),
    ),
    ReleaseNote(
        "v7",
        "Jelly",
        listOf(
            "New Expressive keyboard background: Home's shapes bounce around behind your keys, the first background that moves",
            "Shapes bump into each other by their real outlines now, not invisible circles, on Home and on the keyboard",
            "They squish in the direction they were hit and wobble back like jelly",
            "Updates download from the Pastaboard website, with GitHub Releases as the backup",
        ),
    ),
    ReleaseNote(
        "v6",
        "Smoother everywhere",
        listOf(
            "Rows on Home, More and every settings page spring in one after another",
            "Switching tabs fades through with a little growth, and the tab icons bounce",
            "Typing stats count up and the week's bars grow in",
            "Keys fade back softly after you press them, toolbar buttons squish, and suggestions slide into place",
            "Home's shapes stay up by the title instead of crossing the text below",
            "Fixes: spinning shapes no longer get clipped flat, the Experimental card isn't glaring in dark mode, and the theme buttons look like one group",
        ),
    ),
    ReleaseNote(
        "v5",
        "Fixes and real photos",
        listOf(
            "Copying your data from Pastaboard works again",
            "Data from a build signed with another key, or from a fork of Pastaboard, can still be copied after a warning",
            "The emoji picker really uses Noto Color Emoji now, on Samsung and every other phone (it's built in)",
            "Nature backgrounds are real photos from U.S. national parks and wildlife refuges, not drawings",
        ),
    ),
    ReleaseNote(
        "v4",
        "More expressive",
        listOf(
            "Fix one key: in Smart touch, reset, lock or hand-adjust a single key's hitbox without starting over",
            "The emoji picker uses Noto Color Emoji on every phone, scrolls smoother and has more room",
            "Swiping the space bar to move the cursor feels more natural and vibrates like your key presses",
            "Ready-made keyboard backgrounds: nature scenes and Expressive shapes in your colors",
            "Personal dictionary: add words and shortcuts, block words, and undo learned fixes",
            "Smarter autocorrect: names get capitals, run-together words get split, double letters are easier",
            "Autopunctuation knows many more contractions and phrases, and adds question marks when you type a period or press send",
            "A new Pixel-style setup, shapes on Home that bump into each other, and springier settings",
        ),
    ),
    ReleaseNote(
        "v3",
        "Experimental in More",
        listOf(
            "More now shows the Pastaboard Experimental card here too, with the build you're on",
            "Copy your data back to Pastaboard, or jump over to it, from that card",
        ),
    ),
    ReleaseNote(
        "v2",
        "Bring your data",
        listOf(
            "Copy your data from Pastaboard: open Pastaboard, go to More, and tap Copy my data under Pastaboard Experimental",
            "Everything from Pastaboard 1.0.1",
        ),
    ),
    ReleaseNote(
        "v1",
        "Pastaboard Experimental",
        listOf(
            "Welcome to Experimental: new features land here first, before they're ready for Pastaboard",
            "It's its own app and keyboard, so you can keep using stable Pastaboard alongside it",
            "Updates are numbered v1, v2, v3... and come from the Experimental channel only",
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
