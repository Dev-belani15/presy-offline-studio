# Presy — Offline Music, Audiobook & eBook Player

Presy is an Android media player for listening to local music and audiobooks, reading eBooks, and using text-to-speech playback. Your library stays on your device.

## Download

Get the latest Android package from [GitHub Releases](https://github.com/Dev-belani15/presy-offline-studio/releases). Download the APK asset and install it on an Android device. Android may ask you to allow installation from your browser or file manager.

> Release APKs are debug builds for direct testing and sideloading. They are not Play Store releases.

## Features

- Scan and browse local music, audiobooks, albums, and artists
- Play audio in the background with playback notifications and home-screen widgets
- Search, sort, favorite, and organize tracks into playlists
- Lyrics, queue controls, playback speed, repeat, shuffle, equalizer, and sleep timer
- Read EPUB, PDF, and CBZ books, track reading progress, and save bookmarks and highlights
- Listen to books with Android text-to-speech, adjustable speed and pitch, and ambient sounds
- Offline dictionary lookup and listening statistics
- Reader appearance, app theme, and widget style settings

## Requirements

- Android 8.0 (API 26) or newer
- Audio permission to scan and play local audio; notification permission is requested on supported Android versions for playback controls
- eBook files can be imported through Android's file picker

## Build from source

1. Install Android Studio with JDK 17 and Android SDK Platform 37.
2. Open this project in Android Studio and let Gradle sync.
3. Build and run the [app] configuration, or build a debug APK from the project root:

```bash
./gradlew assembleDebug
```

On Windows, use `gradlew.bat assembleDebug`. The APK is written to `app/build/outputs/apk/debug/app-debug.apk`.

## Tech stack

- Kotlin and Jetpack Compose
- AndroidX Media3 ExoPlayer and MediaSession
- Room and DataStore
- Hilt dependency injection
- Glance app widgets

## License

No license has been added yet. All rights are reserved unless a license is added to this repository.
