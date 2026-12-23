# Pastaboard on Google Play: the plan

Written 2026-12-22 against `main` at `ce89720` (app code identical to v2.0.0) and `experimental` at
`f3c27f1`. Nothing here has been built yet. Policies were read from Google's pages on that date; recheck
them before submitting.

## 1. The short version

- Make a `play` branch from `main`, with its own app ID, like Experimental and Lite already have.
- Build your own modules into the app. Remove downloading modules, custom repos and older versions.
- Remove the in-app updater, the "Get Experimental" installer, and automatic screenshot copying.
- Leave Spammer out. Hold Define back until after the first release.
- Fix what gets backed up to Google's cloud, and correct the privacy wording in the app.
- Add a privacy policy, a signed App Bundle workflow, and a check that stops banned code coming back.
- If your Play account is a personal one made after November 13, 2023, you need **12 testers for 14 days in
  a row** before you can publish. Line them up early: this is probably the longest wait.

## 2. What breaks the rules today

| # | What | Where (on `main`) | Rule | Fix |
|---|---|---|---|---|
| 1 | Downloads module JARs and runs them | `modules/ModuleStore.kt`, `modules/ModuleRuntime.kt` (`DexClassLoader`) | No downloading dex/JAR/.so from outside Play [1] | Compile modules in |
| 2 | Anyone's module repo can be added | `ModuleStore.addRepo`, `RepoSheet` in `modules/ModuleEditors.kt` | Same [1] | Remove |
| 3 | `.board` files can carry module JARs, which then run | `transfer/BoardFile.kt` (`BoardPart.Modules`) | Code from outside Play again; easy to miss | Import module settings only, never JARs |
| 4 | App-to-app import copies the whole `files` folder, module JARs included | `transfer/DataTransfer.kt`, `ImportActivity.kt` | Same as 3 | Remove; `.board` files replace it |
| 5 | Updates itself from GitHub | `update/Updater.kt`, `UpdateUi.kt`, `MainActivity.handleIntent` | Play apps may only update through Play [1] | Remove |
| 6 | Installs Experimental | `more/ExperimentalCard.kt` | `REQUEST_INSTALL_PACKAGES` needs installing packages to be a core purpose [2] | Remove with the permission |
| 7 | Watches all photos for new screenshots | `ime/tools/ScreenshotWatcher.kt`, `READ_MEDIA_IMAGES`, `READ_EXTERNAL_STORAGE` | Broad photo access is only for apps that need it for their core purpose [3] | Remove feature and permissions |
| 8 | Spammer repeats text and can press Send each time | `modules/spammer` | Close to the message spam rule: sending without the user confirming each message [4] | Leave out |
| 9 | No privacy policy | nowhere in the repo | Required in Play Console **and** inside the app [5] | Write and link one |

Items 1–7 and 9 are clear conflicts. Item 8 is my judgment: a reviewer could argue either way, and it isn't
worth risking the listing for.

### Not banned, but fix before launch

- **Cloud backup.** `allowBackup="true"` has no rules, so clipboard history (`clipboard.json`), learned words
  and corrections are eligible for Android's cloud backup. That sits badly next to "stored only on this device".
- **Privacy wording is too strong.** The app says it only goes online to download extras you choose. ML Kit
  (translation) also sends Google device info, app info, an installation ID and performance data [6]. Voice
  typing uses the phone's speech service, which may process audio online. The text is in `MoreScreen.kt`,
  `SetupScreen.kt` (two places) and `SettingsScreen.kt`.
- **Missing credits.** The in-app list leaves out the AOSP dictionary (Apache 2.0) and Noto Color Emoji (OFL).
- **"Open source" with no license.** The GitHub repo has no LICENSE file. Add one or change the wording.
- **"Wrapped"** is strongly tied to Spotify. "Your year in typing" avoids the question.

### Already fine

- `targetSdk = 37`; Play needs 36 or higher for new apps [7].
- 16 KB pages: I checked the repo's `experimental.apk`, which uses the same ML Kit version. The 64-bit
  libraries are 16 KB aligned and `zipalign -c -P 16` passes.
- Password and incognito fields already turn off learning, corrections and stats. No typed text is logged.
- Background photos are public domain, with sources listed. The background picker uses Android's photo picker.
- Google Fonts and translation models are data, not code, so downloading them is allowed.

## 3. Decisions

| Decision | Recommendation | Why |
|---|---|---|
| Base | `main`, not `experimental` | It's the finished 2.0 code. Glide typing and extra layouts arrive once they reach stable. |
| App ID | New: `com.rigatoni534.keyboard` | See below. **It can never change after the first upload.** |
| Signing | Google makes the app signing key; you keep a separate upload key | Your GitHub release key never leaves your hands, and a lost upload key can be reset. |
| Tab name | Keep "Modules", described as built in | It's your branding, and far fewer files change. |
| Spammer | Not on Play | Stays on GitHub. |
| Define | Add after launch | It sends the looked-up word to a third party (`dictionaryapi.dev`), which adds disclosures to your first review. |
| Translation | Keep | Allowed if declared. See the alternative below. |

**Why a new app ID.** With the GitHub app's ID and key, Play could offer its version as an update to GitHub
users, who would lose downloaded modules. A separate ID keeps both installable side by side. The cost is that
people move over with a `.board` file, and `com.rigatoni534.keyboard` shows in the store link. v2.0.0's APK had 7
downloads when I checked, so few people are affected either way.

**An alternative worth considering: no internet at all.** ML Kit is what adds the `INTERNET` permission.
Without it (and Define), the Play app couldn't go online itself, the Data safety form gets much simpler, and
about 28 MB of native libraries go. The Translate button could still hand text to the Google Translate app;
the keyboard already has code for that. You'd lose translating inside the keyboard.

## 4. Your modules, built in

| Module | Play v1 | Note |
|---|---|---|
| Text Expander, Date & Time, Case Converter, Calculator, Word Counter, Kaomoji, Fancy Text, Styler | Yes | No changes to their code |
| Styler Advanced | Yes | Its code is parsed by `StyleScript`, never run |
| Share Pastaboard | Yes | Swap the GitHub APK link for the Play listing |
| Define | Later | Needs a first-use notice and a Data safety update |
| Spammer | No | See section 2 |

That's 10 built in. `hi-there` exists only on `experimental` and isn't included.

How it works:

1. `modules/*` stay as Gradle projects; `app` depends on the 10 directly instead of loading JARs.
2. New `modules/BuiltInModules.kt` maps each ID to its constructor (`"calculator" to ::CalculatorModule`).
   No class loader or lookup by name, so R8 can check and shrink everything.
3. A Gradle task copies each `module.json` into the app's assets, so names, icons and settings keep one source.
4. `ModuleStore` keeps the calls the rest of the app uses (`all`, `get`, `setEnabled`, `setSetting`, `version`)
   and loses `install`, `uninstall`, `fetchAll`, repos and `download`. State goes in a new file,
   `built_in_modules.json`. Every module starts off.
5. `ModuleRuntime` creates modules from the registry. `fetch()` always returns nothing in v1. Each module can
   use only the permissions its `module.json` lists; the per-permission switches go.
6. `ModuleManifest` drops `file`, `sha256`, `repo`, `versions` and `verified`.
7. Toolbar IDs (`m:<module>:<action>`) stay the same, so toolbars from `.board` files still work.

## 5. Work, in order

### Phase 1: branch and identity
- [x] Create `play` from `main`.
- [x] `app/build.gradle.kts`: new app ID, `CHANNEL = "play"`, `versionCode = 1`, `versionName = "2.0.0"`.
- [x] `AppChannel.kt`: add `play`.
- [x] Leave `index.html` and `stuff/` alone. The site bot changes them on `main`, so deleting them here would
      cause a conflict on every merge.

### Phase 2: remove what Play bans
- [x] Delete `update/Updater.kt`, `update/UpdateManifest.kt`, `more/ExperimentalCard.kt`,
      `transfer/DataTransfer.kt`, `transfer/ImportActivity.kt`, `ime/tools/ScreenshotWatcher.kt`,
      `res/xml/transfer_paths.xml`, and the three tests in `test/.../update/`.
- [x] `UpdateUi.kt`: keep `WhatsNewDialog`; remove `UpdateCard`, `UpdateNotice` and `UpdatePopup`.
- [x] `MainActivity.kt`: remove installer callbacks and the update check on open.
- [x] Screenshots: clean up `KeyboardShell`, `PastaboardIME`, `ToolbarChips`, `SettingsScreen`,
      `KeyboardSettings` and `TourScreen`. Ignore `screenshot_chip` in imported files.
- [x] Manifest: remove `REQUEST_INSTALL_PACKAGES`, `READ_MEDIA_IMAGES`, `READ_EXTERNAL_STORAGE`, the other
      Pastaboard `<queries>`, `ImportActivity` and the `FileProvider`. Keep `RestartActivity`.

### Phase 3: build in the modules
- [x] Do section 4.
- [x] `ModulesScreen.kt` and `ModuleEditors.kt`: remove browse, install, versions, verified badges, phrase
      confirmation and repos. Keep the list, switches and settings editors.
- [x] `SetupScreen.kt`, `SetupLoading.kt`: the module step lists built-in modules and just switches them on.
- [x] `HomeScreen.kt`: "3 modules on" instead of "3 modules installed". Update the tour text.
- [x] `BoardFile.kt`: on import, read settings for known modules only. Skip JARs, repos and unknown modules, and
      say what was skipped.
- [x] `proguard-rules.pro`: drop the module API and `kotlin.**` keep rules. Remove the `include`s for Spammer and Define.

Known limit: a `.board` file made by the Play app won't import its Modules part into the GitHub apps (they
stop with "Unexpected file" and change nothing). Every other part works both ways.

### Phase 4: privacy
- [x] Backup rules for Android 12+ and for 11 and older. Keep clipboard, learned words, corrections,
      autopunctuation learning and typing stats out of cloud backup. Settings and themes can stay.
- [x] Rewrite the four privacy statements so they're exactly true.
- [x] Voice typing: before the permission prompt, say that audio goes to the phone's speech service, which may
      process it online. The user has to tap to agree.
- [x] Translation: before the first download, say it uses Google ML Kit and what that sends.
- [ ] Publish `privacy.html` on the site from `main` (draft: `docs/play-privacy.html`, needs a contact email and date). Cover typed text, clipboard, learned words, stats,
      microphone, ML Kit, retention, deletion and a contact email. Link it from More and from setup.
- [x] Complete the credits. "Wrapped" is now "Your year in typing" on screen.
- [ ] Pick a license: the app says "Open source", but the repo has none.
- [ ] Feedback opens a public GitHub issue today. Add an email option.

### Phase 5: build and guard rails
- [x] `.github/workflows/play-release.yml`, run by hand or on a `play-v*` tag: test, `bundleRelease`, sign with
      the upload key, attach the `.aab` plus a universal APK for `adb install`. It fits `AGENTS.md`, since CI builds it.
      Keep them as workflow artifacts, not a GitHub release: `update-manifest.yml` runs on every published release
      and fails on a `play-v*` tag.
- [ ] Secrets: `PLAY_UPLOAD_KEYSTORE_BASE64`, `PLAY_UPLOAD_KEYSTORE_PASSWORD`, `PLAY_UPLOAD_KEY_ALIAS`.
- [x] Make the stable workflow refuse to run on `play`. It already does, because it checks `CHANNEL`; keep that check.
- [x] `tools/check_play.py`, run on every push to `play`. It fails if:
  - the merged manifest has any permission outside `VIBRATE`, `RECORD_AUDIO`, `INTERNET`,
    `ACCESS_NETWORK_STATE` and AndroidX's own receiver permission;
  - app or module source mentions `DexClassLoader`, `PackageInstaller`, `raw.githubusercontent.com` or
    `releases/latest`;
  - the 64-bit libraries aren't 16 KB aligned.

### Phase 6: test
- [ ] Unit tests: every built-in module loads; settings save; a `.board` file with JARs imports without them; a
      v2.0.0 `.board` file restores theme, toolbar and Text Expander shortcuts.
- [ ] On a phone: fresh setup, every module, voice, translation, backup and restore, password fields, airplane
      mode, and installed next to GitHub Pastaboard.
- [ ] Android 8, 12 and 16+ at minimum, plus a 16 KB emulator image.

### Phase 7: Play Console (mostly you)
- [ ] Account: $25 once, owner must be 18 or older, ID check [8]. If that isn't you, an adult or an organization
      has to own it. Use a Google account you'll always control, not one managed by a school or employer.
- [ ] Know what's public: a personal account shows your **legal name, country and developer email** [9]. Make a
      separate support email first.
- [ ] Create the app, set up Play App Signing, upload to internal testing.
- [ ] Fill in the Data safety form, content rating, target audience (13+ keeps you out of the Families rules), no
      ads, and reviewer steps for turning on the keyboard.
- [ ] Listing: 512×512 icon, 1024×500 banner, phone screenshots, short and full descriptions. Don't name Gboard.
- [ ] Closed test: 12+ testers opted in for 14 days in a row [10]. Invite 15–20, since dropouts don't count.
      Collect feedback; the application asks what you changed.
- [ ] Apply for production. Google says review usually takes 7 days or less [10].
- [ ] Release to 20%, watch crashes, then 100%.

### Data safety draft (with translation, without Define)

| Data | Answer |
|---|---|
| Typed text, clipboard, learned words, stats | Not collected: processed on the phone |
| Device or other IDs | Collected by ML Kit, for analytics |
| App info and performance (diagnostics) | Collected by ML Kit, for analytics |
| Shared with third parties | No, per ML Kit's page [6] |
| Encrypted in transit | Yes [6] |
| Audio | Check when filling it in: the phone's speech service handles it, not Pastaboard |

## 6. Keeping the branch alive

- Changes flow `main` → `play`, never back. Merge `main` after each stable release.
- Git will report conflicts when `main` edits a file `play` deleted. Keep it deleted. Turn on `git rerere` so
  repeated conflicts resolve themselves.
- `check_play.py` is the safety net if a merge brings something back.
- `versionCode` on `play` is its own count and goes up with every upload, including tests.
- Features that need another look before reaching Play: Cool Integrations (lets other apps call the keyboard)
  and anything new that goes online.

## 7. Risks

| Risk | Plan |
|---|---|
| Rejected over leftover updater or module code | Delete it rather than hide it; `check_play.py` |
| Rejected because the form and app disagree | Fill the form in from the final merged manifest |
| Not enough testers | Start recruiting during phase 1 |
| Shrinking breaks a module once keep rules go | Test the release build, not debug |
| **GitHub builds get harder to install** | Android now requires verified developers in Brazil, Indonesia, Singapore and Thailand, going global from 2027 [11]. Register the stable, Experimental and Lite IDs and keys in the same Play account |

## Sources

1. [Device and Network Abuse](https://support.google.com/googleplay/android-developer/answer/16559646?hl=en)
2. [REQUEST_INSTALL_PACKAGES](https://support.google.com/googleplay/android-developer/answer/12085295?hl=en)
3. [Photo and video permissions](https://support.google.com/googleplay/android-developer/answer/15800983?hl=en)
4. [Spam](https://support.google.com/googleplay/android-developer/answer/9899034)
5. [User Data](https://support.google.com/googleplay/android-developer/answer/10144311?hl=en)
6. [ML Kit data disclosure](https://developers.google.com/ml-kit/android-data-disclosure)
7. [Target API level](https://support.google.com/googleplay/android-developer/answer/11926878?hl=en)
8. [Developer account setup](https://support.google.com/googleplay/android-developer/answer/6112435?hl=en)
9. [Public developer information](https://support.google.com/googleplay/android-developer/answer/13628312?hl=en)
10. [Testing requirement](https://support.google.com/googleplay/android-developer/answer/14151465?hl=en)
11. [Developer verification](https://developer.android.com/developer-verification/guides)

Also used: [Data safety form](https://support.google.com/googleplay/android-developer/answer/10787469?hl=en),
[Play App Signing](https://support.google.com/googleplay/android-developer/answer/9842756?hl=en),
[16 KB pages](https://developer.android.com/guide/practices/page-sizes),
[Auto Backup](https://developer.android.com/identity/data/autobackup).
