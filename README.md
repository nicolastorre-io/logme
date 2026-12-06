# logme

A personal Android app to log health and personal values in an encrypted database that never leaves the phone.

- A **variable** is something you follow: weight, mood, hours of sleep, symptoms. Types: short text (255 characters at most), page (a free text of any length), whole number, decimal number, yes / no, choice list (one or several choices), and lists of texts or numbers. Numbers can have a unit, a minimum and a maximum.
- A **notebook** groups the variables you fill in together (Health, Sleep…), in the order you choose, with an optional daily reminder.
- A notebook can be **hidden**: in Manage notebooks, tap the version number under the list 7 times quickly, then give your passphrase and your fingerprint or face again. The hidden notebooks then show, and each notebook's edit screen has a "Hidden notebook" switch. They are hidden again when logme locks, or after 7 more taps. The variables that only hidden notebooks use (followed or filled in) are hidden with them.
- A **notation** is one value of one variable at one date and time.

Three tabs: **Log** (one form for the whole notebook, one shared date and time, empty fields are skipped), **Dashboard** (one card per variable over 7 days to all time; tap a card for the history, where an entry can be edited or deleted) and **Variables**.

## Read this first: your data can be lost

There is no backup in this version. Everything is lost for good if:

- you forget the passphrase (there is no recovery),
- you uninstall the app, or reset or lose the phone,
- you remove the phone's screen lock (Android then deletes the key that protects the database),
- you install a build signed with another key (Android refuses the update, and uninstalling deletes the data; see "Installing").

Adding or removing a fingerprint does not lose anything. An encrypted backup export is the first planned follow-up.

## Security model

- The database is SQLite encrypted with SQLCipher, opened through Room. Its key is 32 random bytes.
- That key is stored wrapped twice in `vault.bin`: first with a key derived from your passphrase (PBKDF2-HMAC-SHA256, 300 000 iterations, AES-256-GCM), then with an AES key of the Android Keystore that only works after a strong biometric check. Opening logme needs **both, every time**: the passphrase and a fingerprint or face.
- The app locks (database closed) after 60 seconds in the background, or with the padlock button.
- Release builds block screenshots and blank the preview in the recent apps list. Android backups and device transfers of the app's data are disabled.
- Nothing you record is written outside the encrypted database: no values or names in logs, preferences or notifications. A reminder notification only says "Time to fill in your notebook."

What it does not protect against: someone who has the unlocked phone with logme open, or malware with root access on the phone while logme is unlocked.

## Requirements

- Android 8.0 or later, with a screen lock and a fingerprint or face registered as a strong (class 3) biometric.
- To build: JDK 17 and the Android SDK (Android Studio installs both).

## Building

```
./gradlew assembleDebug
./gradlew testDebugUnitTest
./gradlew pixel6Api34DebugAndroidTest
```

The third command runs the on-device tests on an emulator that Gradle downloads, starts and stops by itself (about 3 minutes; the first run downloads a system image). They check that the database file is unreadable without the key, walk through the whole app (variables, notebook, form, dashboard, history, lock, archive) and post a reminder. Screenshots of that walk are written to `app/build/outputs/managed_device_android_test_additional_output/`.

## Installing

The release build is the one for the phone: not debuggable, screenshots blocked. It is signed with a personal key that never enters this repo:

- the key: `~/.android/logme-release.jks`, alias `logme`, created with the `keytool` of Android Studio's Java (`/Applications/Android Studio.app/Contents/jbr/Contents/Home/bin/keytool -genkeypair -keystore ~/.android/logme-release.jks -alias logme -keyalg RSA -keysize 4096 -validity 36500 -dname "CN=logme"`);
- its password: `logme.release.password=…` in `~/.gradle/gradle.properties`.

`./gradlew assembleRelease` then writes `app/build/outputs/apk/release/app-release.apk` (it stops with a message if the key or the password is missing). Install it with `./gradlew installRelease` or by opening the APK on the phone.

### Releasing with GitHub Actions

Pushing a tag `v<versionName>` runs `.github/workflows/release.yml`: it runs the unit tests, builds the release APK, signs it and publishes it with its SHA-256 as a GitHub release (`logme-<version>.apk`).

1. Once, in the repository settings (Secrets and variables > Actions), add the secrets:
   - `RELEASE_KEYSTORE_BASE64`: the keystore file, base64-encoded (`base64 -i ~/.android/logme-release.jks | pbcopy` on a Mac);
   - `RELEASE_KEYSTORE_PASSWORD`: its password;
   - `RELEASE_KEY_ALIAS` only if the alias isn't `logme`, `RELEASE_KEY_PASSWORD` only if the key has its own password.
2. For each release: raise `versionCode` and `versionName` in `app/build.gradle.kts`, commit, then `git tag v<versionName> && git push origin main v<versionName>`. The workflow stops if the tag and `versionName` differ.

Use the same keystore on your machine and in the secrets: builds signed by two different keys can't update each other. The "Check the signature" step of the workflow prints the certificate digest of each release.

Android only updates an app with a build signed by the same key. Keep a backup of the key file and its password: without them, a new version can only be installed after uninstalling, which deletes the data. The debug build is signed with another key, so it can't be installed over the release one (and the other way round) without uninstalling.

## Design

Ink on paper, like a printed logbook: pure black and pure white, nothing else. What is selected or important is inverted (a black block with white text), an error is an inverted block with a warning sign, what is absent is an outline or a point. No shadows, no rounded cards: 1dp rules and frames, a serif for titles and figures. Dark mode is the same page with ink and paper swapped; the half-disc button in the top bar (and on the unlock screen) chooses light, dark or the phone's setting.

## Code

Kotlin, Jetpack Compose, one activity. `ui/<feature>/` holds a screen, its ViewModel and its UI state; ViewModels talk to the repositories in `data/repository/`, which use the Room DAOs in `data/db/`. `security/` holds the vault, the Keystore key and the lock state; `reminder/` the daily WorkManager job. Dependencies are created by hand in `di/AppContainer.kt`: the database and its repositories only exist while the app is unlocked. The schema is exported to `app/schemas/`; any change to it needs a Room migration.
