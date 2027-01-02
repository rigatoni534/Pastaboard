# Pastaboard Experimental

> [!WARNING]
> **This is the `experimental` branch.** It's where new Pastaboard features are tried out before they
> come to the stable app. **Things here are not guaranteed to work.** Features may be unfinished, buggy,
> changed or removed without notice, and settings or data may not carry over between versions.
> For a reliable keyboard, use [stable Pastaboard](https://github.com/rigatoni534/Pastaboard/tree/main)
> from the `main` branch.

A Material 3 Expressive keyboard for Android, built with Kotlin, Jetpack Compose and Google's
`material3` library. This branch builds **Pastaboard Experimental**, a separate app
(`com.rigatoni534.pastaboard.experimental`) that installs next to stable Pastaboard instead of
replacing it.

**Current version: Experimental v33**, based on stable 1.0.1.
**Download:** [the website](https://rigatoni534.github.io/Pastaboard/stuff/apks/experimental.apk), or the
[experimental pre-releases](https://github.com/rigatoni534/Pastaboard/releases) (tagged `experimental-vN`)
· **Website:** https://rigatoni534.github.io/Pastaboard

## New in Experimental

Everything in stable Pastaboard 1.0.1 ([listed below](#everything-from-stable-pastaboard)), plus:

### Being tried out (More → Experimental)

Each one has a card with how stable it is and how close it is to stable Pastaboard. All are off until you turn them on.

- **Glide typing.** Swipe across the letters of a word without lifting your finger. Tap a suggestion to swap the
  word, or press backspace to take it back. English, plus any words you teach it: add, import, export or share the
  list as a plain text file.
- **More layouts.** AZERTY, QWERTZ, Spanish, Swedish and Finnish, Danish, Dvorak, Colemak, Colemak Mod-DH, Workman
  and ABC.
- **One-handed mode.** A narrower keyboard on the left or right, with its own toolbar button.
- **Better Together.** Apps you allow can tell the keyboard what's playing, for song colors and Share Song.
- **Feedback.** A toolbar button to say autocorrect got something wrong, or to start a GitHub issue.

### Typing and voice

- **Autocomplete** (off by default). Gray text finishes your word or phrase when Pastaboard is confident. Swipe right
  on the space bar to take it, left to dismiss it.
- **Emoji suggestions** while you type.
- **Voice typing in the toolbar**, with the keys still there, a mini mode, a Grammar toggle and words you teach it.
- **Typo and dictionary stats.** Counts only, and only with typing stats on.

### Better Widget

- Typing stats and a theme picker on homescreens that support [Better Widgets](https://github.com/rigatoni534/Hearth/tree/betterwidgets), like [Hearth](https://github.com/rigatoni534/Hearth) 1.1.0 and newer.
  The homescreen asks you first, and only the one you use gets an answer. Details: [docs/better-widget.md](docs/better-widget.md).

### Backups, emoji and the toolbar

- **.board files** (More → Backup). Export your data to a `.board` file, ticking exactly what goes in: theme,
  keyboard settings, toolbar, Smart Touch data, autocorrect & autopunctuation data, usage stats, clipboard
  history, modules and recent emoji. Import one on this phone or another, choosing which parts to bring in
  (modules are off unless you tick them, since they run code). Pastaboard restarts after importing.
- **Emoji search.** The magnifier in the emoji keyboard's bottom row turns the letters into a search box: type
  "dog", "heart", "party"... and tap a result. Names and search words come from Unicode CLDR, bundled in the app.
  Long-press any emoji to see its name and search words.
- **Hide toolbar** (Settings → Toolbar): show it (default); full hide and grow the keys into its space; full hide
  and let the keyboard get shorter; or only hide the tools and keep word suggestions and clipboard chips.

### Stats, Wrapped and Extras

- **All stats.** The arrow on Home's typing card opens every stat: words, characters and typing time for all time,
  any year, month, week or day (step through them or pick a day from a calendar). Charts per day, month or year
  (tap a bar to zoom in), plus speed, average word length, days typed, best day, streaks and how a span compares
  to the one before.
- **Pastaboard Wrapped.** From December 25 to the end of the year, Home says Merry Christmas and offers your year
  in typing as a story you tap through, with fun facts ("that's almost a 40-hour work week", "about The Great
  Gatsby's worth of words"). Earlier years' Wrapped are in All stats → Year any time.
- **Extras** (More → Extras). **Snowfall**, available December 1 to February 1: snow falls over the app and follows
  your phone's tilt, piles up along the bottom, slides when you tilt, falls off when you turn the phone over, and
  flies everywhere when you shake it. The flakes are Material shapes that spin, stretch with speed and squish
  like jelly, and the pile's surface ripples where they land.
- **New Year's fireworks** (More → Extras), from December 30 to January 2: rockets burst into Material shapes over the
  app, and your keys spark as you type.
- **Warming up the keyboard** (top of More). The keys heat up each time the keyboard opens, to a temperature you set.
  Around 200 °C you can **cook burgers on it** with the Grill tool: drop them on the keys, flip them, add cheese and
  serve them for a score against the order. Too hot and they burn outside while the middle is raw. From 1000 °C the
  **keyboard melts** like ice cream, and sets again when you turn it down.

### Backgrounds

- **Expressives** (Settings → Background → Expressives). Home's shapes behind your keys, in four styles. They're the
  only backgrounds that move, and they pause while the keyboard is closed:
  - **Float**: drift around and squish like jelly when they bump (this was "Expressive").
  - **Bounce**: the same shapes, falling and bouncing off the floor.
  - **Spin**: the same shapes, each spinning at its own pace.
  - **React**: the same shapes, waking up as you type. Every key press nudges them.
- **Tune each Expressive.** Jellyness, shape count (1 to 24), speed, shape size, shape opacity, a style setting
  (bounciness for Bounce, spin pace for Spin, reaction for React), and turning individual shapes on or off. Each style keeps its own.
- **Real outlines.** On Home and the Expressive background, shapes bump into each other where their outlines
  really are, not at invisible circles. They squish in the direction they were hit and wobble back.

### Updates

- **Updates come from the website.** The app reads `stuff/apks/experimental.json` on the Pastaboard website
  (or straight from the repository if the website is down), and only falls back to GitHub Releases if neither works.

### Smart touch

- **Fix a key** (Settings → Smart touch). If one key's hitbox is wrong, you can fix that key alone without resetting everything.
  A mini keyboard shows each hitbox. Nudge or resize a key, lock it so learning leaves it alone,
  or reset only that key. These fixes are included when you export and import touch data.

### Emoji

- **Noto Color Emoji** in the emoji picker on every phone, Samsung included. The font is built into the app
  (from [googlefonts/noto-emoji](https://github.com/googlefonts/noto-emoji)), so it doesn't need Google Play services or a download.
- **Roomier, faster picker.** The grid adapts to the screen, is built in the background, and has
  springy press animations. Up to 32 recent emoji are kept.

### Typing

- **More natural cursor swipe on the space bar.** It ignores small wobbles, its steps get smaller when
  you move slowly and bigger when you move fast, and each step vibrates with your key-typing vibration setting.
- **Personal dictionary.** Go to Settings → Text correction → Your words. You can add or remove your own
  words, add shortcuts (replace X with Y), and block words so they're never suggested or used as corrections.
- **Better autocorrect.** It fixes missing spaces ("ofthe" → "of the"), double letters and neighbouring-key
  slips more reliably, and gives proper nouns their capitals ("paris" → "Paris").
- **Autopunctuation with more triggers:**
  - many more contractions, and a capital "I";
  - commas after opening words and phrases ("Yes, …", "By the way, …") and before "but", "although",
    "though" and "whereas";
  - question marks for more kinds of questions ("Can you…", "So where…", "…, right?"), whether you
    double-space, type a period, or press enter or send. In search and go fields, enter doesn't add one.

### Look and feel

- **Ready-made keyboard backgrounds.**
  - Nature: real, public-domain photos from U.S. national parks and wildlife refuges: Mountains, Ocean,
    Forest, Meadow, Dunes, Night sky and Aurora. ([Photo credits](app/src/main/assets/backgrounds/CREDITS.md))
  - Material shapes: Confetti, Bloom, Cookies, Pebbles, Bubbles.
  - The shapes are drawn in your theme colors and redraw when your theme changes.
- **Livelier Home background.** The shapes bump into each other, squish and spin, and a few small, fast
  ones zip between them.
- **Pixel-style setup.** A welcome screen with shapes you can poke, a wavy progress bar, shape heroes
  you can tap and spin, and confetti at the end.
- **More expressive everywhere.** Settings groups and rows react when you press them, and rows on Home, More
  and every settings page spring in one after another when they open.
- **Smoother motion.** Tabs fade through and their icons bounce, typing stats count up, keys fade back after a
  press, toolbar buttons squish, and suggestions slide into place.

## Everything from stable Pastaboard


### Keyboard

- **Full-size QWERTY layout** with number and symbol pages, plus an optional **number row**.
- **Hold for symbols.** Each key shows its alternate in the corner. Hold a key to get it.
- **Key previews**, hold-to-repeat backspace, and shift / caps lock (double-tap shift).
- **A context-aware enter key** that becomes search, send, next or done depending on the text field.
- **Space bar swipe** moves the cursor. With caps lock on, it selects text instead.
- **Dialer numpad** for number and phone fields.
- **Emoji picker** with recently used emoji and skin-tone and gender variants on long-press.
- **Expressive motion.** Keys change shape when pressed and panels spring in. There's also a hidden
  **Ultra Expressive** mode.
- **Sounds and vibration**, with separate settings for strength and duration.

### Typing help

- **Autocorrect and suggestions** from a built-in English dictionary.
- **Learns your fixes.** When you correct a word, autocorrect remembers. When you undo a correction,
  it stops making that one.
- **Autopunctuation (experimental, opt-in)** adds apostrophes to contractions and question marks to questions.

### Smart touch

- **Dynamic hitboxes.** Each key has an oval-shaped touch area learned from where you actually tap.
  Taps in the gaps between keys go to the most likely key.
- **Built-in letter model** to settle close calls at key edges. A tap in the middle of a key is never overridden.
- **Learn from my typing (opt-in, off by default).** It learns from corrections, including ones you
  make later in the text. Only tap positions are stored, never text.
- **Touch trainer** on the real keyboard, and an option to **always show hitboxes**.
- **Export, import and reset** your touch data.

### Toolbar

- **Customizable.** You choose up to six tools, drag them into any order, and keep one in a right-hand slot.
- **Clipboard:** history with count and age limits, pinned items, quick paste, chips for new copies,
  and an option to copy screenshots automatically. Copies that apps mark as sensitive are skipped.
- **Voice typing**, **on-device translation**, **floating keyboard**, **resize** (70–140%), **undo**,
  **quick themes** and **settings**.

### Modules

- A **Modules** tab with verified add-ons: Text Expander, Date & Time, Case Converter, Calculator,
  Word Counter, Kaomoji, Fancy Text, Define, Styler, Styler Advanced, Spammer and Share.
- Search, update, or install an older version of any module, and choose **permissions per module**.

### Look and feel

- **24 theme presets**, Material You wallpaper colors, or a custom color with palette styles and contrast levels.
- **Background photo** that you can move and crop, with tone and key-opacity settings, **frosted
  key blur**, and optional frosted glass everywhere.
- **Key size settings** with a live preview, plus key shapes.
- **Pure black** mode for AMOLED screens; light, dark or follow the system.
- **Google Sans Flex** built in, with sliders for roundness, width and weight; or any Google Font, or the system font.

### App

- **Home** with keyboard status, daily stats, modules and quick settings.
- **Guided setup** and a **keyboard tour**.
- **In-app updates.** It checks GitHub Releases, shows what's new, and installs the update.
- **Predictive back** gestures.
- **More** has About, feedback, and a button to download Pastaboard Experimental and copy your data to it.

## Limitations and known issues

**Experimental-only:**

- **Not guaranteed to work.** New features in this branch get less testing than stable releases, and some
  haven't been tried on a real phone yet.
- **v4 to v32 are signed with a temporary key.** Each updates over the one before, but none **can update over
  v3 or earlier Experimental builds**. Uninstall the old Experimental first (stable Pastaboard isn't affected). The
  next build signed with the usual key won't update over these either.
- **Copying data back from Experimental to stable Pastaboard doesn't work with v4 to v32.** Stable 1.0.1 only
  accepts data from an app signed with its own key. Copying from stable *into* Experimental works.
- **Noto Color Emoji makes the app about 10 MB bigger.** Noto is only used in the picker; the emoji you send
  look however the app you send them to shows them.
- **Picking a ready-made background replaces your background photo.** Pick your photo again to get it back.
- Autopunctuation rules are still simple. They can miss a question or add a comma you didn't want.
- Settings and data added here may change shape between versions.
- **Glide typing is new.** It picks words one at a time, without looking at the words before, so similar words get mixed up.
- **Other layouts still use the English dictionary**, so autocorrect may change words in other languages.

**Same as stable:**
- **English only.** The dictionary, autocorrect, autopunctuation and letter model are English.
  Translation covers English and one language you download.
- **ARM phones only.** The APK includes `arm64-v8a` and `armeabi-v7a`, not x86.
- **Android 8.0 (API 26) or newer.**
- Autopunctuation is still experimental, and its rules are simple. It can miss questions or add a
  comma where you didn't want one.
- Voice typing uses the phone's speech recognizer, so how well it works (and whether it works offline)
  depends on the device.
- Updating from a beta needs a build signed with the release key. Builds you sign yourself can't update
  an official install.

## Install

1. Download the latest `Pastaboard-Experimental-vN.apk` from the
   [experimental pre-releases](https://github.com/rigatoni534/Pastaboard/releases) and install it.
   You can also use **More → Download Experimental** in stable Pastaboard, which can copy your settings over too.
2. Open Pastaboard Experimental and follow the setup to turn the keyboard on and switch to it.

Pastaboard Experimental is its own app, so you can keep stable Pastaboard installed and switch between them.

## Copying your data

Open stable Pastaboard, go to **More**, and tap **Copy my data** under Pastaboard Experimental. Experimental
always asks before replacing anything:

- From **official Pastaboard** it just asks to confirm.
- From a Pastaboard build **signed with a different key** (a test build, or one someone built themselves) it
  warns that the key doesn't match.
- From an app that **isn't Pastaboard** (for example a fork with its own name) it says so and shows the app's
  name and package.

In every case you can still choose **Copy anyway** if you trust where the data comes from. That way forks can
move data from Pastaboard into their own builds and between their stable and Experimental apps.

## Feedback is extra welcome

This branch exists to find problems before they reach the stable app. If something breaks,
[open an issue](https://github.com/rigatoni534/Pastaboard/issues/new) and mention that you're using
**Experimental** and which version.

## Permissions

| Permission | Used for |
|---|---|
| Vibrate | Key vibration |
| Microphone | Voice typing, only while the voice panel is open |
| Install packages | Installing updates |
| Photos | Picking a keyboard background and auto-copying screenshots |
| Internet | Update checks, the module store and translation model downloads |

## Privacy

- **Your typing never leaves your phone.** Pastaboard only goes online to check for updates, browse
  modules and download extras you choose. Translation runs on the device.
- Learning from your typing is **opt-in** and only stores tap offsets per key, never what you type.
- In password and incognito fields, learning and stats are off and the letter model isn't used.
- Typing stats are opt-in and store counts only.
- Clipboard history stays on the device and skips copies marked sensitive.
- Modules only get the permissions you give them.

## Building from source

**Requirements**

- JDK 17 or newer (developed with JDK 21)
- Android SDK with the **Android 37.2** platform (`platforms;android-37.2`) and build-tools 37
- No separate Gradle install needed. The project includes the Gradle wrapper (Gradle 9.9.3)

Point the build at your SDK with `ANDROID_HOME` or a `local.properties` file:

```properties
sdk.dir=C:/Users/you/AppData/Local/Android/Sdk
```

**Build and install**

```sh
./gradlew assembleDebug      # debug build
./gradlew assembleRelease    # optimized build, unsigned (see below)
adb install -r app/build/outputs/apk/debug/app-debug.apk
```

Then open Pastaboard on the device and run the setup.

**Signing a release.** Release builds come out unsigned. Sign them with `apksigner` (after `zipalign`), or
with `tools/sign_release.py` and the release key. A build signed with a different key can't update one
that's already installed.

**Tests:** `./gradlew testDebugUnitTest` runs the autocorrect and autopunctuation unit tests.

**Tech stack:** Kotlin 2.4, Jetpack Compose (BOM 2026.11.01), Material 3 Expressive (`material3` 1.5.0),
AGP 9.5, DataStore, [MaterialKolor](https://github.com/jordond/MaterialKolor) for seed-color schemes,
[ML Kit Translation](https://developers.google.com/ml-kit/language/translation) for on-device translation,
Compose downloadable Google Fonts, and emoji data from `androidx.emoji2`.

The APK includes ARM builds only (`arm64-v8a`, `armeabi-v7a`), since ML Kit's translation engine is
about 16 MB per CPU type. Remove the `abiFilters` line in `app/build.gradle.kts` to run on an x86 emulator.

## Project layout

```
app/src/main/java/com/rigatoni534/pastaboard/
  ime/          Keyboard service, layout, numpad, touch handling, key previews, vibration
  ime/emoji/    Emoji picker, emoji data and the bundled Noto Color Emoji font
  ime/tools/    Toolbar, menu, clipboard, voice, translate and theme panels
  touch/        Smart touch: hitbox model, letter model, opt-in learner
  trainer/      Touch trainer screen
  settings/     Settings storage and screen
  setup/        First-run setup wizard
  home/, more/, stats/   Home tab, More tab, opt-in typing stats
  extras/       Optional downloads (translation)
  text/         Dictionary, autocorrect, suggestions, autopunctuation
  modules/      Module store, installer and runtime
  tour/         Keyboard tour
  transfer/     Copying data between Pastaboard and Pastaboard Experimental
  update/       In-app update checks and release notes
  ui/           Theme (colors, fonts, presets) and shape helpers
app/src/main/assets/char_lm.bin    Built-in letter model (19 KB)
tools/build_char_lm.py             Rebuilds the letter model
tools/build_dictionary.py          Rebuilds the word list
tools/package_module.py            Packages a module for the module store
tools/sign_release.py              Signs release builds with the release key
index.html                         Project website (GitHub Pages, built with MDUI)
```

### Rebuilding the letter model

`char_lm.bin` holds English letter-trigram statistics computed from public-domain books.
To rebuild it from your own plain-text files:

```sh
python tools/build_char_lm.py app/src/main/assets/char_lm.bin book1.txt book2.txt ...
```

### Shipping trained hitboxes

Export touch data from the app (**Settings → Smart touch → Export**) and save it as
`app/src/main/assets/touch_prior.json`. It becomes everyone's starting hitboxes, and each user's own
data adjusts it from there.

## Feedback

Found a bug or have an idea? [Open an issue](https://github.com/rigatoni534/Pastaboard/issues/new).

## Credits

- Icons: [Material Symbols](https://fonts.google.com/icons) (Rounded)
- Emoji data: [androidx.emoji2](https://developer.android.com/jetpack/androidx/releases/emoji2)
- Font: [Google Sans Flex](https://fonts.google.com/specimen/Google+Sans+Flex) (SIL Open Font License,
  [licence](app/src/main/assets/fonts/GoogleSansFlex-OFL.txt))
- Emoji font: [Noto Color Emoji](https://github.com/googlefonts/noto-emoji) (SIL Open Font License 1.1)
- Nature backgrounds: public-domain photos from the U.S. National Park Service and others, via
  [Wikimedia Commons](https://commons.wikimedia.org) (see [CREDITS.md](app/src/main/assets/backgrounds/CREDITS.md))
- Color schemes: [MaterialKolor](https://github.com/jordond/MaterialKolor)
- On-device translation: [Google ML Kit](https://developers.google.com/ml-kit)
- Letter statistics: public-domain texts from [Project Gutenberg](https://www.gutenberg.org)
- Website: [MDUI](https://www.mdui.org) Material 3 web components
