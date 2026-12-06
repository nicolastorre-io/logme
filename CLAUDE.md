# logme

Personal Android app (Kotlin, Jetpack Compose, Room on SQLCipher) to log health and personal values in an encrypted local database. Standalone repo, unrelated to Bloomeo: none of the Bloomeo tooling (agents, skills, checkouts) applies here.

Plan, schema, security model and step list: `/workspace/.claude/plans/logme.md`. Keep its "Status" line current.

## Build and test

Nothing compiles in the container (no JDK, no Android SDK). Builds run on the Mac through the Gradle bridge:

```bash
node /workspace/.claude/scripts/android/gradle.mjs --project logme assembleDebug
node /workspace/.claude/scripts/android/gradle.mjs --project logme testDebugUnitTest --tests "com.nicolastorreio.logme.domain.*"
node /workspace/.claude/scripts/android/gradle.mjs --project logme pixel6Api34DebugAndroidTest
node /workspace/.claude/scripts/android/gradle.mjs --health
```

`pixel6Api34DebugAndroidTest` runs the on-device tests on an emulator Gradle starts by itself on the Mac (about 3 minutes, no adb needed); `AppFlowTest` writes screenshots of every screen to `app/build/outputs/managed_device_android_test_additional_output/debug/pixel6Api34/`: read them after a UI change.

If it answers that the bridge isn't running, ask the user to start it on the host: `node $S/android/host-gradle-server.mjs logme`. The full output of the last build is in `/workspace/.claude/logs/logme/gradle.log`. Run a first build after a dependency change in the background (downloads).

The emulator is reachable through the host's adb server when it runs: `adb -H host.docker.internal -P 5037 …` (install the debug APK, logcat, screencap).

## Rules

- AGP 9 with built-in Kotlin: never apply `org.jetbrains.kotlin.android`; the Kotlin version is the version of the Compose compiler plugin in `gradle/libs.versions.toml`.
- Look a dependency version up on Google Maven / Maven Central before adding it; versions go in the version catalog only.
- MVVM with one-way data flow: a screen is `XxxScreen` + `XxxViewModel` + `XxxUiState` in `ui/<feature>/`; a ViewModel exposes one `StateFlow<UiState>` and talks to repositories, never to a DAO.
- Manual dependency injection through `AppContainer` (no Hilt): the database exists only while the app is unlocked.
- Every user-facing string in `res/values/strings.xml`.
- Design: ink on paper, described at the top of `ui/theme/Theme.kt`. Two colors only (black and white, swapped in dark mode), read from `MaterialTheme.colorScheme` (`onSurface` = ink, `surface` = paper): no color literal, grey or alpha outside `Theme.kt`. Selected or important = inverted block, errors = `ErrorText`, no shadows or rounded corners; reuse `PrimaryButton`, `SecondaryButton`, `LogmeTopBar`, `FramedMenu`, `Modifier.framed()` (every dialog). Check a UI change in both modes with the `AppFlowTest` screenshots (`<name>.png` and `<name>-dark.png`).
- Nothing sensitive outside the encrypted database: no values, variable or notebook names in logs, notifications, WorkManager data or preferences.
- Schema changes go through a Room migration and the exported schema; the database is the user's only copy of their data.
- Commit only when the user asks.
