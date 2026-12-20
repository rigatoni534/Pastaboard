# Cool Integrations (protocol v1)

Cool Integrations lets other Android apps talk to Pastaboard. Version 1 has one job: a music app
tells Pastaboard which song is playing (with its colors and, optionally, its audio file). With that,
Pastaboard can:

- **Song colors** — the keyboard takes on the playing song's colors while it plays (More →
  Experimental → Cool Integrations → Song colors).
- **Share Song** — a toolbar button that types the song's info into the text field, optionally with
  the audio file.

Only **Pastaboard Experimental** (`com.rigatoni534.pastaboard.experimental`) supports it for now.
Stable Pastaboard will be found automatically by the same steps once it does.

## How it works

Pastaboard exports a content provider that declares the intent action
`com.rigatoni534.coolintegration.HOST`. Your app finds it with
`PackageManager.queryIntentContentProviders` and calls methods on it with `ContentResolver.call`.
Android tells Pastaboard which app is calling, so no app can pretend to be another.

**Nothing your app sends is used until the user allows your app** in Pastaboard (More →
Experimental → Cool Integrations → Apps). The first call from your app adds it there as waiting.

## Step by step

### 1. Let your app see Pastaboard

In `AndroidManifest.xml` (needed on Android 11+):

```xml
<queries>
    <intent>
        <action android:name="com.rigatoni534.coolintegration.HOST" />
    </intent>
</queries>
```

### 2. Find Pastaboard

```kotlin
const val ACTION_HOST = "com.rigatoni534.coolintegration.HOST"
const val ACTION_MANAGE = "com.rigatoni534.coolintegration.MANAGE"

data class CoolHost(val packageName: String, val uri: Uri)

fun findHosts(context: Context): List<CoolHost> =
    context.packageManager.queryIntentContentProviders(Intent(ACTION_HOST), 0)
        .mapNotNull { it.providerInfo }
        .map { CoolHost(it.packageName, Uri.parse("content://" + it.authority.substringBefore(';'))) }
```

There can be more than one host (stable and Experimental, later). Talk to each of them.

### 3. Call it (never on the main thread)

```kotlin
fun call(context: Context, host: CoolHost, method: String, extras: Bundle? = null): Bundle? =
    try {
        context.contentResolver.call(host.uri, method, null, extras)
    } catch (e: Exception) { // uninstalled, updating, or an older version: treat as "not there"
        null
    }
```

Every reply has `protocol` (Int, 1) and `status` (String):

| `status`  | Meaning |
|-----------|---------|
| `allowed` | The user allowed your app. What you send is used. |
| `pending` | Your app is listed in Pastaboard, waiting for the user. What you send is ignored. |
| `blocked` | The user turned your app off. What you send is ignored. |
| `error`   | The call was wrong. `error` (String) says why. |

Other reply keys (not on `error`): `host` ("Pastaboard"), `host_version` (e.g. "v27"),
`features` (String array: `now_playing`, `share_song`), `song_colors` (Boolean: the user has Song
colors on and allowed your app), `share_song` (Boolean: Share Song is on for your app).

### 4. Say hello

Call `hello` (no extras) when your app starts, and when the user turns your integration on. If
the status is `pending` or `blocked`, show something like "Allow <your app> in Pastaboard" with a
button that opens the right page in Pastaboard:

```kotlin
context.startActivity(Intent(ACTION_MANAGE).setPackage(host.packageName).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
```

### 5. Send what's playing: `now_playing`

Send it when the track changes, when playback starts, pauses or stops, after a seek, and when the
album-art colors are ready. Not more than about once a second (Pastaboard refuses more than 20 calls
a second from one app).

| Key | Type | |
|-----|------|-|
| `title` | String | **Required.** Up to 300 characters. |
| `artist` | String | Up to 300. |
| `album` | String | Up to 300. |
| `playing` | Boolean | `true` while it plays. Default `true`. Colors only apply while `true`. |
| `duration_ms` | Long | Track length. |
| `position_ms` | Long | Where playback is now. With `duration_ms`, Pastaboard knows when the song ends. |
| `seed_color` | Int (ARGB) | **The color the keyboard is built from.** Pick a vivid one from the album art. |
| `primary_color` | Int (ARGB) | Used as the seed if `seed_color` is missing. |
| `secondary_color` | Int (ARGB) | |
| `background_color` | Int (ARGB) | |
| `song_url` | String | An `https://` link to the song. Share Song adds it. |
| `share_text` | String | Up to 1000. If set, Share Song types exactly this instead of its own text. |
| `audio_uri` | String | A `content://` URI of the audio file. See step 6. |
| `audio_mime` | String | e.g. `audio/mpeg`. Must start with `audio/`. |
| `audio_name` | String | File name to share it as, e.g. `Song Title.mp3`. |

Colors are opaque (alpha is ignored). Pastaboard builds a full Material 3 color scheme from
`seed_color`, in the user's light or dark mode.

If you don't send `duration_ms`, Pastaboard drops the song 15 minutes after your last call; with it,
a minute after the song should have ended. Either way, never more than an hour.

### 6. The audio file (optional)

Only for a file your app may share (a local file the user owns, not a stream or DRM content).
Give Pastaboard read access to it **before** sending `now_playing`:

```kotlin
context.grantUriPermission(host.packageName, audioUri, Intent.FLAG_GRANT_READ_URI_PERMISSION)
```

`audioUri` must be a `content://` URI from your own `FileProvider` or `MediaStore`. Pastaboard only
reads it when the user taps **With audio file**, copies it (up to 50 MB) and passes the copy on.
When the track changes you can take access back with
`context.revokeUriPermission(host.packageName, audioUri, Intent.FLAG_GRANT_READ_URI_PERMISSION)`.

### 7. Stop: `clear_now_playing`

Call it (no extras) when playback stops for good or your player shuts down, so the keyboard goes
back to its usual colors straight away.

## Privacy

Pastaboard keeps what you send in memory only, uses it only on the phone, and only for an app the
user allowed. The user can block your app at any time.
