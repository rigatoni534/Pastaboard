# The Hearth widget (protocol 1)

Hearth draws a stats and theme widget for Pastaboard Experimental itself. Pastaboard only supplies the
data and takes commands, through `HearthProvider`.

- Authority: `com.rigatoni534.pastaboard.experimental.together`
- Caller: only `com.rigatoni534.hearth` signed with its release certificate. Anyone else gets a
  `SecurityException`.
- Changes: watch `content://<authority>/state` with a `ContentObserver`, then call `state` again.
- Hearth needs `<queries><package android:name="com.rigatoni534.pastaboard.experimental" /></queries>`.

## Calls (`ContentResolver.call`)

| Method | Argument | Does |
| --- | --- | --- |
| `state` | none | Returns the state. |
| `setTheme` | a theme id | Switches theme, returns the new state. |
| `setStatsEnabled` | `"true"` or `"false"` | Turns counting on or off, returns the new state. |

A bad argument or unknown method returns the state plus `error` (String): `bad_argument` or `unknown_method`.

## State

| Key | Type | Meaning |
| --- | --- | --- |
| `protocol` | Int | 1 |
| `stats_enabled` | Boolean | Counting is opt-in and off by default. |
| `date` | String | The day the `today_*` values are for, `yyyy-MM-dd`. |
| `words`, `letters`, `typing_ms` | Long | All-time totals. |
| `wpm` | Double | All-time words per minute; 0 until there's enough typing. |
| `today_words`, `today_letters`, `today_typing_ms` | Long | Today. |
| `today_wpm` | Double | Today; 0 until there's enough typing. |
| `streak_days`, `longest_streak_days` | Int | Days in a row with typing. |
| `week_words` | LongArray | 7 days, oldest first, today last. |
| `theme` | String | Current theme id, or `custom` (not in the list). |
| `themes` | ArrayList<Bundle> | `id` String, `name` String, `primary`, `secondary`, `tertiary`, `surface` Int (ARGB), `dark` Boolean. |

The `wallpaper` theme is listed only on Android 12 and later.
