## What's new in v32: Crash fix

- **Fix:** v31 crashed as soon as the keyboard or the app opened. The Stats widget's library brought in an old WorkManager, which starts with the app and opens its database by creating a class by reflection. The release build's code shrinker had removed that class's constructor, so the whole app crashed at launch. Pastaboard now uses a current WorkManager, and keep rules make sure those classes stay in the build. Everything from v31 (Better Together, song colors in the app, the Stats widget) is still here.
