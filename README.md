# PRESY Offline Studio — Music, Audiobooks & eBooks

[![Build and checks](https://github.com/Dev-belani15/presy-offline-studio/actions/workflows/ci.yml/badge.svg)](https://github.com/Dev-belani15/presy-offline-studio/actions/workflows/ci.yml)

![Kotlin](https://img.shields.io/badge/Kotlin-7F52FF?logo=kotlin&logoColor=white)
![Android](https://img.shields.io/badge/Android-3DDC84?logo=android&logoColor=white)
![Jetpack Compose](https://img.shields.io/badge/Jetpack%20Compose-4285F4?logo=jetpackcompose&logoColor=white)
![Media3](https://img.shields.io/badge/Media3-ExoPlayer-orange)
![Room](https://img.shields.io/badge/Room-SQLite-blue)
![Offline First](https://img.shields.io/badge/Offline-First-success)

**PRESY Offline Studio** is an offline-first Android media player for listening to local music and audiobooks, reading eBooks, and using text-to-speech playback. Your library stays on your device — no account, no streaming, no server.

## Download

Get the latest Android package from [GitHub Releases](https://github.com/Dev-belani15/presy-offline-studio/releases). Download the APK asset and install it on an Android device. Android may ask you to allow installation from your browser or file manager.

> Release APKs are debug builds for direct testing and sideloading. They are not Play Store releases.

## Features

- Scan and browse local music, audiobooks, albums, and artists
- Play audio in the background with playback notifications and home-screen widgets
- Search, sort, favourite, and organise tracks into playlists
- Lyrics, queue controls, playback speed, repeat, shuffle, equalizer, and sleep timer
- Read EPUB, PDF, and CBZ books, track reading progress, and save bookmarks and highlights
- Listen to books with Android text-to-speech, adjustable speed and pitch, and ambient sounds
- Offline dictionary lookup and listening statistics
- Reader appearance, app theme, and widget style settings
- Resume exactly where you left off — playback and reading positions are saved locally

## Requirements

- Android 8.0 (API 26) or newer
- Audio permission to scan and play local audio; notification permission is requested on supported Android versions for playback controls
- eBook files can be imported through Android's file picker

## Build from source

1. Install Android Studio with JDK 17 and Android SDK Platform 37.
2. Open this project in Android Studio and let Gradle sync.
3. Build and run the `app` configuration, or build a debug APK from the project root:

```bash
./gradlew assembleDebug
```

On Windows, use `gradlew.bat assembleDebug`. The APK is written to `app/build/outputs/apk/debug/app-debug.apk`.

## Tech stack

- Kotlin and Jetpack Compose (Material 3)
- AndroidX Media3 ExoPlayer and MediaSession
- Room and DataStore for local storage
- Hilt dependency injection
- Glance app widgets

## Project structure

```text
app/src/main/java/com/presy/app/
├── data/     # Library scanning, Room database, eBook parsing, dictionary
├── player/   # Media3 playback service and queue handling
├── ui/       # Compose screens, components and theme
├── widget/   # Glance home-screen widgets
├── di/       # Hilt dependency injection
└── utils/    # Shared helpers
```

## Development checks

Build the debug APK with `./gradlew assembleDebug`. For local Android unit tests, use `./gradlew testDebugUnitTest` when the Android toolchain is configured. Validate audio playback, book imports, notification controls and widgets on a physical device before distributing a release.

## Privacy & storage

The app reads media and books from the user's device and stores library state, playback progress and settings locally. No account or cloud sync is required. Keep signing keys, private media and local app data outside this repository.

## Roadmap

- [ ] Signed release builds
- [ ] Play Store release
- [ ] More reader formats and dictionary languages

## Author

Built by [Dev Belani](https://github.com/Dev-belani15).

## License

This project is licensed under the MIT License — see the [LICENSE](LICENSE) file for details.

## Project guidelines

[Contributing](CONTRIBUTING.md) · [Security policy](SECURITY.md)
