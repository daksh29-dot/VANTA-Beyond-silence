# VANTA-Beyond-silence.

BraveMusic 2.0 — All-in-app Android media player combining native AndroidX Media3 audio/video playback, an integrated WebView player, local library & playlists, and optional external media-session control.

## Features
- **All-in-App Playback:** Native Media3 (`ExoPlayer` + `MediaSessionService`) for local audio/video and direct streams, plus an integrated WebView player (`YouTube Music`, SoundCloud, Jamendo, Radio Paradise, Internet Archive, Bandcamp).
- **Modern Dark Glassmorphism UI:** Floating navigation dock, glass mini-player, blurred album-art Now Playing backdrop with dynamic `Palette` accents.
- **Local Library & Privacy:** Room v2 database for playlists, favourites, playback history, bookmarks, and browser history with on-device storage and clear-data controls.

## Quick Build & Install (Android Studio / PowerShell)
1. Open the `BraveMusic` folder in **Android Studio** (Gradle 8.7+ / JDK 17).
2. Build the debug APK and run unit tests:
   ```powershell
   gradle assembleDebug testDebugUnitTest
   adb install -r .\app\build\outputs\apk\debug\app-debug.apk
   ```
