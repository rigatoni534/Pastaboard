# Pastaboard

A Material 3 Expressive keyboard for Android, built with Kotlin, Jetpack Compose and Google's
`material3` library.

**Website:** https://rigatoni534.github.io/Pastaboard · **Download:** [GitHub Releases](https://github.com/rigatoni534/Pastaboard/releases)

> [!NOTE]
> Pastaboard is in beta. Beta builds are signed with a development key, so you'll need to
> uninstall the beta before installing the first stable release.

## Features

### In the beta (0.1.0)

- **Familiar, full-size layout.** QWERTY plus number and symbol pages. Key sizes and gaps are measured from Gboard, and every row lines up on one grid.
- **Hold for symbols.** Each key shows its alternate in the corner. Holding a key pops a preview bubble showing what will be typed, and it's typed when you let go.
- **Key previews, hold-to-repeat backspace, and shift / caps lock** (double-tap shift).
- **A smarter enter key** that becomes search, send, next or done depending on the text field.
- **Emoji picker** with category tabs, recently used emoji, and skin-tone / gender variants on long-press.
- **Expressive motion.** Keys change shape when pressed, icons go from outlined to filled when active, and panels spring in.
- **Your colors.** Material You wallpaper colors, or a custom color with five palette styles. Light, dark or system theme.
- **Any Google Font,** or the system font.
- **Adjustable vibration** from off to strong.
- **Guided setup** on first launch.

### Coming in the next beta: Smart touch

- **Dynamic hitboxes.** Each key has an oval-shaped touch area learned from where you actually tap. Taps in the gaps between keys go to the most likely key.
- **Built-in letter model.** A small model of English letter patterns settles close calls at key edges (after "q", an edge tap between u and i becomes "u"). A tap in the middle of a key is never overridden.
- **Learn from my typing (opt-in, off by default).** Learns from single-backspace corrections and finished words. Only tap positions on each key are stored, never text. Always off in password and incognito fields.
- **Touch trainer** that labels each tap with the letter you were meant to type and draws your hitboxes live.
- **Export, import and reset** your touch data.

### In development

- Customizable toolbar above the keys (add, remove and reorder tools)
- Clipboard with your last five copies plus pinned items
- Voice typing, translate and undo
- Floating keyboard and drag-to-resize height
- New app home screen with quick settings and opt-in typing stats, plus Home / Settings / Train / More navigation

## Install

1. Download the latest APK from [Releases](https://github.com/rigatoni534/Pastaboard/releases) and install it.
2. Open Pastaboard and follow the setup to turn the keyboard on and switch to it.

Requires Android 8.0 (API 26) or newer.

## Privacy

- Learning from your typing is **opt-in** and stores only tap offsets for each key, never what you type.
- In password and incognito fields, learning is off and the letter model isn't used.
- Typing stats (in development) are opt-in counts only.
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
Compose downloadable Google Fonts, and emoji data from `androidx.emoji2`.

## Project layout

```
app/src/main/java/com/rigatoni534/pastaboard/
  ime/          Keyboard service, layout, touch handling, key previews, vibration
  ime/emoji/    Emoji picker and emoji data
  ime/tools/    Toolbar and its tools (in development)
  touch/        Smart touch: hitbox model, letter model, opt-in learner
  trainer/      Touch trainer screen
  settings/     Settings storage and screen
  setup/        First-run setup wizard
  home/, more/, stats/   App home screen, More tab, typing stats (in development)
  ui/           Theme (colors, fonts) and shape helpers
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
- Letter statistics: public-domain texts from [Project Gutenberg](https://www.gutenberg.org)
- Website: [MDUI](https://www.mdui.org) Material 3 web components
