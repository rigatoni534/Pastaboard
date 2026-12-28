## What's new in v30: Better voice typing

- **A better engine.** On phones with an on-device speech model (Android 13 and up), voice typing now runs one continuous session that splits what you say into sentences, instead of stopping and restarting after every pause. It's faster, works offline, and doesn't beep between sentences. If the model for your language isn't on the phone, Pastaboard asks Android to download it and uses the phone's speech service in the meantime. Turn it off in Settings → Voice typing → On-device speech engine.
- **No more ghost toggling.** Voice typing used to keep restarting itself in the background after the keyboard closed. Now it stops the moment the keyboard hides, and stops by itself after a long silence instead of looping forever. Hiccups from the speech service are retried quietly instead of turning it off.
- **Censor swear words**, a new toggle, off by default. Off, you get the words you said: "f***" becomes the real word. On, they're masked.
- **Soft new sounds.** A gentle two-note chime going up when voice typing starts and down when it stops. Turn it off with Voice sounds.
