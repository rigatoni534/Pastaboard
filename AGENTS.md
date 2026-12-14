# AGENTS.md

## Builds

GitHub Actions builds the release APKs. Do not run a local release build to get one.

- The `Experimental release` and `Draft stable release` workflows build and upload the APK, and the stable one signs it with the release key.
- For local work, download that artifact and install it with `adb install`. Do not run `./gradlew`.
- Run `./gradlew` only when a device test genuinely needs a local build.
- If a local build is unavoidable, finish with `./gradlew --stop`, so no Gradle daemon and no Kotlin daemon stays running.
