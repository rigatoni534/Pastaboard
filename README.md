# Pastaboard Lite

**Pastaboard for Android 6 and up.** This is the `lite` branch: the same keyboard as stable
Pastaboard, with the same features, rebuilt to run on **Android 6.0 (API 23) and newer** instead of
Android 8.

**Current version: Lite v1**, based on stable 1.0.1. **Download:** [GitHub Releases](https://github.com/rigatoni534/Pastaboard/releases)
(`Pastaboard-Lite-vN.apk`, tagged `lite-vN`).

Lite is its own app (`com.rigatoni534.pastaboard.lite`, shown as "Pastaboard Lite"), so it installs
next to stable Pastaboard and Pastaboard Experimental without replacing them. It updates itself
from Lite releases only.

The stable version lives on [`main`](https://github.com/rigatoni534/Pastaboard/tree/main), and new
features are tried first on [`experimental`](https://github.com/rigatoni534/Pastaboard/tree/experimental).

### How Lite differs

Every feature is here. What changes is under the hood, plus a few things older Android does differently:

- **Libraries.** Lite pins the newest library versions that still support Android 6:
  Compose 1.12.1, Material 3 1.5.0-alpha25 (with the Expressive components), DataStore 1.2.1 and
  emoji2 1.6.0. Newer ones need Android 7. `java.time` is bundled through core library desugaring.
- **Vibration strength (Android 6 and 7).** These versions can't set how strong a vibration is, so
  a lower strength makes the buzz shorter instead.
- **Deleting emoji (Android 6).** The system's character rules predate modern emoji, so Lite uses its
  own to delete flags, families and skin-toned emoji in one press.
- **Installing updates (Android 6 and 7).** Android asks you to turn on "Unknown sources" in
  Security settings instead of allowing Pastaboard by itself.
- **Clipboard (Android 6).** Clips marked sensitive by other apps aren't flagged on Android 6, so
  turn off clipboard history if you copy passwords.
- **Launcher icon (Android 6 and 7).** A round icon instead of the adaptive one.
- **Pastaboard Experimental card** in More only shows on Android 8 and newer, since Experimental
  needs Android 8.

## Features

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
- **Any Google Font**, or the system font.

### App

- **Home** with keyboard status, daily stats, modules and quick settings.
- **Guided setup** and a **keyboard tour**.
- **In-app updates.** It checks GitHub Releases, shows what's new, and installs the update.
- **Predictive back** gestures.
- **More** has About, feedback, and a button to download Pastaboard Experimental and copy your data to it.

## Limitations

- **English only.** The dictionary, autocorrect, autopunctuation and letter model are English.
  Translation covers English and one language you download.
- **QWERTY only.** There are no other layouts and no glide (swipe) typing.
- **ARM phones only.** The APK includes `arm64-v8a` and `armeabi-v7a`, not x86.
- **Android 6.0 (API 23) or newer.**
- Autopunctuation is still experimental, and its rules are simple. It can miss questions or add a
  comma where you didn't want one.
- Voice typing uses the phone's speech recognizer, so how well it works (and whether it works offline)
  depends on the device.
- Updating from a beta needs a build signed with the release key. Builds you sign yourself can't update
  an official install.

## Install

1. Download the latest `Pastaboard-Lite-vN.apk` from [Releases](https://github.com/rigatoni534/Pastaboard/releases) and install it.
   On Android 6 and 7, turn on **Settings → Security → Unknown sources** first.
2. Open Pastaboard Lite and follow the setup to turn the keyboard on and switch to it.

After that, Pastaboard checks for updates itself.

## Permissions

| Permission | Used for |
|---|---|
| Vibrate | Key vibration |
| Microphone | Voice typing, only while the voice panel is open |
| Install packages | Installing updates and Pastaboard Experimental |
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

**Signing a release.** Release builds come out unsigned. `python tools/sign_release.py` signs them with the
release key, including the key-rotation lineage from the old beta key. The keys are kept outside the repo,
and `keystore.properties` points to them; see the script for details. Builds signed with any other key can't
update an installed official release.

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
  text/         Dictionary, autocorrect, suggestions, autopunctuation
  modules/      Module store, installer and runtime
  tour/         Keyboard tour
  transfer/     Copying data to Pastaboard Experimental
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
- Color schemes: [MaterialKolor](https://github.com/jordond/MaterialKolor)
- On-device translation: [Google ML Kit](https://developers.google.com/ml-kit)
- Letter statistics: public-domain texts from [Project Gutenberg](https://www.gutenberg.org)
- Website: [MDUI](https://www.mdui.org) Material 3 web components
