# CLAUDE.md

This file provides guidance to Claude Code (claude.ai/code) when working with code in this repository.

## Project

Spikey Player is a single-module Android music player (`:app`). It uses Kotlin, Jetpack Compose (Material 3) and Media3/ExoPlayer. It plays local audio from the MediaStore and web radio from radio-browser.info. Package and applicationId: `com.skriptforge.spikeyplayer`. minSdk 26, target/compileSdk 36, Java 11 bytecode.

The developer communicates in German. UI strings exist in German (`res/values`, default) and English (`res/values-en`); add every new string to both. Code comments mix German and English.

## Commands

The shell is Git Bash on Windows. There is no `adb` on the PATH, so verification is done through Gradle builds; the developer tests on a real device.

```bash
./gradlew :app:compileDebugKotlin          # fastest compile check
./gradlew :app:assembleDebug               # debug APK
./gradlew :app:assembleRelease             # release APK, R8 minify + resource shrinking enabled
./gradlew :app:lintDebug                   # Android lint
./gradlew :app:testDebugUnitTest           # JVM unit tests
./gradlew :app:testDebugUnitTest --tests "com.skriptforge.spikeyplayer.ExampleUnitTest"   # single test
```

Besides the template stubs in `app/src/test/java/de/example/...` (which declare package `com.skriptforge.spikeyplayer`), there is `update/VersionComparatorTest`.

Always check the release build after touching anything that Gson serializes. `proguard-rules.pro` keeps `model.**` and `data.radio.**`, and classes outside those packages are not kept. The GitHub API model `model/GitHubRelease.kt` sits under `model.**` for this reason.

## Architecture

**The service owns the player; the UI only borrows it.** `playback/PlaybackService` (a `MediaSessionService`) owns the `ExoPlayer` and outlives the UI. `MainActivity` connects a `MediaController` in `onStart` and releases it in `onStop`. It hands the controller to `MusicViewModel.setPlayer()` and calls `clearPlayer()` before release. The ViewModel never owns the player, and its `player` reference is null while the activity is stopped.

**State lives in one SharedPreferences file, `spikey_player_prefs`.** It is shared by `SongRepository` (favorites), `PlaylistRepository` (playlists as Gson JSON) and `PlaybackStateRepository` (last song, position, repeat/shuffle, queue, sleep-timer end). `RadioRepository` uses its own `radio_prefs` file for radio favorites and filters. There is no database and no dependency injection; repositories are constructed directly in the ViewModel.

**Playback context is persisted, not just the song.** Every play action goes through `MusicViewModel.playCollection()` with a `model/PlaybackContext`: all songs, favorites, playlist, artist, folder or radio. The context and the queue's song IDs are saved, and `playback/QueueResolver` rebuilds the queue from that same source on restart. It is used by both the ViewModel and, through `PlaybackRestorer`, by `PlaybackService.onPlaybackResumption` for Bluetooth and media-button resume without UI. Any new way of starting playback must create a context; otherwise a restart falls back to the whole library. Adding or removing songs in the playing playlist or favorites also edits the live queue (`appendToQueue` / `removeFromQueue`).

**Media IDs encode the item type.** Local songs use the MediaStore ID as a string. Radio stations use the station UUID and appear in the UI as a `Song` with `id == Song.RADIO_ID` (`-1`). Conversions are in `playback/MediaItems.kt`.

**The service controls foreground state around pauses.** Media3 drops the service out of the foreground on every pause. `PlaybackService.onUpdateNotification` overrides this while `playback/BluetoothAutoResume` waits for a Bluetooth output to reconnect after an "audio becoming noisy" pause (up to 60 minutes). On reconnect it calls `play()` before clearing its waiting flag, so the service never has to re-enter the foreground from the background, which Android 12+ forbids.

**Sleep timer runs in two places.** The ViewModel shows the countdown and persists the end time. The service gets the duration through the custom session command `ACTION_SET_SLEEP_TIMER` and does the actual pause, so it fires even with the UI closed.

**UI is two large composables.** `ui/MusicPlayerScreen.kt` holds all tabs (songs, favorites, playlists, artists, radio, folders), the dialogs and the `MiniPlayer`. Tab and selection state is local `remember` state, not in the ViewModel. `MainActivity` collects every ViewModel `StateFlow` and passes values and callbacks down. A new screen feature usually needs a ViewModel function, a new parameter on `MusicPlayerScreen`, and wiring in `MainActivity`. The exception is the updater: it has its own `update/UpdateViewModel`, and its UI is in `ui/UpdateUi.kt` (update dialog, settings section, privacy dialog). `MainActivity` shows the update dialog and passes the settings section to `MusicPlayerScreen` through the `settingsExtraContent` slot.

`MusicScanner` excludes paths containing "WhatsApp" and clips under 10 seconds.

## Repository notes

- The repo is public on GitHub (`Spikesme/spikey_player`, GPL-3.0). `README.md`, `PRIVACY.md`, `LICENSE` and `docs/screenshots/` are user-facing.
- Local-only files are gitignored and must not be committed: `CLAUDE.local.md`, `.artifacts/` (planning notes from another AI tool), `.vscode/`, `*.code-workspace`, `keystore.properties`, keystores, `app/release/`.
- Dependency versions are in `gradle/libs.versions.toml`.


## Working rules

- Reply to the developer in German.
- After every code change run `./gradlew :app:compileDebugKotlin`. Before reporting a task as done, run `./gradlew :app:assembleDebug` and `./gradlew :app:lintDebug` and fix new warnings you caused.
- If you touched anything Gson serializes, playback restore, or ProGuard rules, also run `./gradlew :app:assembleRelease`.
- End every task with a short German checklist of what the developer should test on the device (e.g. "Bluetooth trennen während Wiedergabe, wieder verbinden → spielt weiter?").
- Do not commit. Leave changes uncommitted and list the changed files; the developer commits himself. <!-- oder: "Commit after each finished task with a German commit message" -->
- Do not add dependencies or change minSdk/targetSdk without asking.
- Ignore `.artifacts/`.

## Releases

The app is distributed through GitHub Releases (`Spikesme/spikey_player`, public), and the in-app updater (`update/`) installs new versions from there.

**Steps for each update:**

1. Raise `versionCode` by 1 and increase `versionName` in `app/build.gradle.kts`. Ask the developer first.
2. Run `./gradlew :app:assembleRelease`. Check that `app/build/outputs/apk/release/app-release.apk` exists (not `-unsigned`).
3. Verify the signature with `apksigner verify --print-certs`. The certificate SHA-256 must be `6371b187823aea26fcfa81ec3ccbb30a20bb5b5495b76601ed8f94776bc3efcb`.
4. Copy the APK to `app/release/spikey-player-<versionName>-release.apk`.
5. The developer creates a GitHub release with tag `v<versionName>`, the release notes in the description and the APK as an asset. It must not be a draft or a pre-release, or the updater will not see it.
6. Check `https://api.github.com/repos/Spikesme/spikey_player/releases/latest`: it must return the new `tag_name` and an `.apk` asset.

Details:

- Before a release build, ask whether to bump `versionCode`/`versionName` in `app/build.gradle.kts`. Both must increase for every release; Android refuses an update with an equal or lower `versionCode`.
- **Signing:** `app/build.gradle.kts` reads the `release` signingConfig from `keystore.properties` in the project root (`storeFile`, `storePassword`, `keyAlias`, `keyPassword`; `storeFile` is relative to the project root or absolute, written with forward slashes because `\` is an escape character in `.properties`; the keystore itself lives outside the repo). With the file present, `assembleRelease` outputs an already aligned and signed `app/build/outputs/apk/release/app-release.apk`. Without it, the build still succeeds but outputs `app-release-unsigned.apk`.
- `keystore.properties`, `*.jks`, `*.keystore` and `app/release/` are in `.gitignore`. Never commit, print or log keystore passwords. Never create or regenerate the keystore yourself. Every release must be signed with the same key, or installed users cannot update.
- Copy the signed APK to `app/release/spikey-player-<versionName>-release.apk` (after `versionName`) and verify it with `apksigner verify --print-certs <apk>` (from the SDK's `build-tools/36.0.0`).
- **GitHub release:** tag `v<versionName>` (e.g. `v1.3`; `1.3` also works), release notes in the body (shown in the update dialog), and the APK as an asset. The updater takes the first asset whose name ends in `.apk` and compares the tag semantically with `BuildConfig.VERSION_NAME` (`1.10` > `1.9`). Draft and pre-releases are not returned by `releases/latest`.
- Owner and repo of the update check are `GITHUB_OWNER`/`GITHUB_REPO` in `update/UpdateChecker.kt`.
- Update check prefs in `spikey_player_prefs`: `update_auto_check`, `update_last_check` (auto check at most once per 24 h), `update_skipped_version`. Downloads go to `getExternalFilesDir(DIRECTORY_DOWNLOADS)` and are installed through the FileProvider `${applicationId}.fileprovider` (`res/xml/file_paths.xml`).
- `PRIVACY.md` and the `privacy_text` string must stay in sync. Update both when a new network feature is added.

## Local setup

Machine-specific paths (Android SDK, build-tools, adb, keystore location) and the device-log commands are in `CLAUDE.local.md`. That file is gitignored. Never put personal paths or local setup details into this file.