<div align="center">

<img src="app/src/main/ic_launcher-playstore.png" alt="Spikey Player" width="120" />

# Spikey Player

**A simple, ad-free music player for Android – your local music and web radio in one app.**

[![Latest release](https://img.shields.io/github/v/release/Spikesme/spikey_player?label=download&color=2ea44f)](https://github.com/Spikesme/spikey_player/releases/latest)
![Android 8.0+](https://img.shields.io/badge/Android-8.0%2B-3DDC84?logo=android&logoColor=white)
![Kotlin](https://img.shields.io/badge/Kotlin-Jetpack%20Compose-7F52FF?logo=kotlin&logoColor=white)
![No tracking](https://img.shields.io/badge/tracking-none-blue)

[Download](#-installation) · [Features](#-features) · [Privacy](PRIVACY.md) · [Report a bug](#-reporting-bugs)

</div>

---

## ✨ Features

- 🎵 **Local music** – plays the audio files on your phone, sorted by songs, artists and folders
- ❤️ **Favorites & playlists** – mark songs as favorites and build your own playlists
- 📻 **Web radio** – thousands of stations worldwide via [radio-browser.info](https://www.radio-browser.info), filterable by country and genre, with radio favorites
- 🔁 **Shuffle & repeat**
- 🎚️ **Equalizer** – presets, adjustable bands, bass boost and virtualizer
- 😴 **Sleep timer** – stops playback after a set time, even with the app closed
- 🎧 **Bluetooth auto-resume** – if your headphones disconnect, playback continues as soon as they reconnect (up to 60 minutes)
- 💾 **Picks up where you left off** – remembers your queue and position after a restart
- 🔔 **Lock screen & notification controls**
- 🔄 **Built-in updates** – the app tells you when a new version is available
- 🌍 **German & English**
- 🔒 **No ads, no tracking, no account**

## 📸 Screenshots

<!-- Screenshots in docs/screenshots/ ablegen und hier eintragen -->
<p align="center">
  <img src="docs/screenshots/songs.png" width="200" />
  <img src="docs/screenshots/player.png" width="200" />
  <img src="docs/screenshots/radio.png" width="200" />
</p>

## 📲 Installation

1. Download the latest APK from **[Releases](https://github.com/Spikesme/spikey_player/releases/latest)**.
2. Open the file on your phone.
3. If Android asks, allow installation from this source.
4. Grant access to your music when the app starts – done!

**Requirements:** Android 8.0 or newer.

### Updates

Spikey Player checks for new versions on GitHub (at most once a day) and offers to install them with one tap. You can switch off the automatic check in the settings.

## 🔒 Privacy

Spikey Player collects no personal data. Your music, playlists and settings stay on your device. Only the web radio and the update check connect to the internet. Details: **[PRIVACY.md](PRIVACY.md)**

## 🐞 Reporting Bugs

Found a bug or have an idea?

- Open an **[issue](https://github.com/Spikesme/spikey_player/issues)**, or
- send an e-mail to **admin@skriptforge.de**

Helpful details: your Android version, phone model, app version (see settings) and what you did before the problem occurred.

## 🛠️ Building from source

<details>
<summary>For developers</summary>

**Tech stack:** Kotlin · Jetpack Compose (Material 3) · Media3 / ExoPlayer · Retrofit · Coil

```bash
git clone https://github.com/Spikesme/spikey_player.git
cd spikey_player
./gradlew :app:assembleDebug
```

The debug APK is created in `app/build/outputs/apk/debug/`.

For signed release builds, create a `keystore.properties` file in the project root (it is ignored by Git):

```properties
storeFile=/path/to/your-release.jks
storePassword=...
keyAlias=...
keyPassword=...
```

Then run `./gradlew :app:assembleRelease`.

</details>

## 📄 License

<!-- Lizenz festlegen, z. B. MIT oder GPL-3.0, und LICENSE-Datei anlegen -->
© 2026 Skriptforge. License: _to be defined_.

---

<div align="center">
Made with ☕ in Essen, Germany
</div>
