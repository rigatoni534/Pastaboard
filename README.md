# Pastaboard

A Material 3 Expressive keyboard for Android, built with Kotlin, Jetpack Compose and Google's
`material3` library.

**Website:** https://rigatoni534.github.io/Pastaboard · **Download:** [GitHub Releases](https://github.com/rigatoni534/Pastaboard/releases)

> [!NOTE]
> Pastaboard is in beta. Beta builds are signed with a development key, so you'll need to
> uninstall the beta before installing the first stable release.

## Features

Latest: **beta 0.2.0**

### Keyboard

- **Familiar, full-size layout.** QWERTY plus number and symbol pages. Key sizes and gaps are measured from Gboard, and every row lines up on one grid.
- **Hold for symbols.** Each key shows its alternate in the corner. Holding a key pops a preview bubble showing what will be typed, and it's typed when you let go.
- **Key previews, hold-to-repeat backspace, and shift / caps lock** (double-tap shift).
- **A smarter enter key** that becomes search, send, next or done depending on the text field.
- **Dialer numpad** for number and phone-number fields.
- **Emoji picker** in Noto Color Emoji on every phone (downloaded through Google Play services), with recently used emoji and skin-tone / gender variants on long-press. Its category tabs sit in the toolbar.
- **Move the cursor** by swiping along the space bar: slow drags move a letter at a time, quick flicks go further.
- **Expressive motion.** Keys change shape when pressed, icons go from outlined to filled when active, and panels spring in.

### Smart touch

- **Dynamic hitboxes.** Each key has an oval-shaped touch area learned from where you actually tap. Taps in the gaps between keys go to the most likely key.
- **Built-in letter model.** A small model of English letter patterns settles close calls at key edges (after "q", an edge tap between u and i becomes "u"). A tap in the middle of a key is never overridden.
- **Learn from my typing (opt-in, off by default).** Learns from single-backspace corrections and finished words. Only tap positions on each key are stored, never text. Always off in password and incognito fields.
- **Touch trainer** that labels each tap with the letter you were meant to type and draws your hitboxes live.
- **Fix one key.** If a single key's touch area goes wrong, reset just that key, lock it to the default, or move and resize it by hand.
- **Export, import and reset** your touch data.

### Text correction

- **Autocorrect** scored against where you actually tapped. Gives names their capitals and splits words typed together ("ofthe" → "of the"). Backspace right after a fix puts your word back.
- **Personal dictionary:** your words, shortcuts that always apply ("omw" → "On my way!"), and words autocorrect must never use.
- **Autopunctuation (experimental):** contractions, a capital I, commas after openers and before "but", and question marks when you double-space, type a period or press send.

### Toolbar

- **Customizable.** Open the menu to add, remove and drag-reorder tools (up to six), and pick one for the **right slot**, which stays visible even when the emoji tabs or the translate or resize bar take over the toolbar.
- **Clipboard:** your last five copies plus pinned items. Copies apps mark as sensitive (like passwords) are skipped.
- **Voice typing:** words appear as you speak, and it keeps listening until you tap stop.
- **Translate:** on-device translation between English and the language you download. Without the download, it hands your text to Google Translate.
- **Floating keyboard:** drag it anywhere on screen.
- **Resize:** drag to set the keyboard height (70–140%).
- **Undo**, **quick themes** and a shortcut to **settings**.

### Look and feel

- **Your colors.** Material You wallpaper colors, ten preset themes, or a custom color with eight palette styles and three contrast levels.
- **Pure black** option for AMOLED screens; light, dark or system theme.
- **Backgrounds:** one of your photos, or a ready-made nature scene or Material shape pattern in your colors, with blur, dimming and key opacity.
- **Any Google Font,** or the system font.
- **Vibration** with separate strength and duration.

### App

- **Home:** keyboard status, quick settings, and opt-in typing stats (words, letters, typing time).
- **Settings**, **Train** (the touch trainer) and **More** (about, send feedback, change keyboard).
- **Guided setup** in the style of a Pixel's, with shapes to play with and a step to choose optional downloads like translation.

## Install

1. Download the latest APK from [Releases](https://github.com/rigatoni534/Pastaboard/releases) and install it.
2. Open Pastaboard and follow the setup to turn the keyboard on and switch to it.

Requires Android 8.0 (API 26) or newer.

## Privacy

- **Your typing never leaves your phone.** Pastaboard only goes online to download extras you choose, like translation models; translating itself runs on the device.
- Learning from your typing is **opt-in** and stores only tap offsets for each key, never what you type.
- In password and incognito fields, learning and typing stats are off and the letter model isn't used.
- Typing stats are opt-in and store counts only.
- Clipboard history stays on the device and skips copies marked sensitive.
- The microphone is only used while the voice typing panel is open.
- Touch data can be exported, imported or reset from settings.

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
./gradlew assembleRelease    # optimized build (currently signed with the debug key)
adb install -r app/build/outputs/apk/debug/app-debug.apk
```

Then open Pastaboard on the device and run the setup.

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
  ime/emoji/    Emoji picker and emoji data
  ime/tools/    Toolbar, menu, clipboard, voice, translate and theme panels
  touch/        Smart touch: hitbox model, letter model, opt-in learner
  trainer/      Touch trainer screen
  settings/     Settings storage and screen
  setup/        First-run setup wizard
  home/, more/, stats/   Home tab, More tab, opt-in typing stats
  extras/       Optional downloads (translation)
  ui/           Theme (colors, fonts, presets) and shape helpers
app/src/main/assets/char_lm.bin    Built-in letter model (19 KB)
tools/build_char_lm.py             Rebuilds the letter model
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
- Color schemes: [MaterialKolor](https://github.com/jordond/MaterialKolor)
- On-device translation: [Google ML Kit](https://developers.google.com/ml-kit)
- Letter statistics: public-domain texts from [Project Gutenberg](https://www.gutenberg.org)
- Website: [MDUI](https://www.mdui.org) Material 3 web components
