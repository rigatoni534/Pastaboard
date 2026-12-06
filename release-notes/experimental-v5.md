> [!WARNING]
> **Pastaboard Experimental is not guaranteed to work.** This build is signed with a **temporary key**, the same one as v4. It updates over v4, but **not over v3 or older**: uninstall the old Experimental first. Stable Pastaboard isn't affected.

## What's new in v5

- **Copying your data from Pastaboard works again.** v4 rejected it without saying anything because it was signed with a different key. Experimental now recognizes official Pastaboard by its release certificate.
- **Copy anyway, with a warning.** If the data comes from a Pastaboard build with a different key, or from an app that isn't Pastaboard (like a fork), Experimental tells you so and names the app, but still lets you copy if you trust it. The confirmation ignores taps while another app is drawing over it.
- **Real Noto Color Emoji.** The emoji picker now has Noto Color Emoji built in, so it shows Noto on Samsung and every other phone instead of falling back to the phone's own emoji. This makes the app about 10 MB bigger.
- **Real nature photos.** The Mountains, Ocean, Forest, Meadow, Dunes, Night sky and Aurora backgrounds are real public-domain photographs from the U.S. National Park Service and U.S. Fish and Wildlife Service. They replace the drawn scenes. If you picked one in v4, it switches to the photo by itself. Credits are in `app/src/main/assets/backgrounds/CREDITS.md` and on the settings page.

## Known issues

- Copying data **from Experimental back to stable Pastaboard** still doesn't work with v4 and v5. Stable 1.0.1 only accepts data from apps signed with its own key.
- Not yet tested on a real phone.

**APK:** `Pastaboard-Experimental-v5.apk` · SHA-256 `8909bb176e779df8df17d576d32ce57d962795d8d8a3a965075bf9e0f1787324`
