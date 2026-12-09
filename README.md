# BraveMusic (v1.0.0-rc1)

Native Android music-player companion for YouTube Music running in Brave Browser, built strictly according to **BM-SRS-001 (ISO/IEC/IEEE 29148:2018)**.

## Quick Build & Install (Android Studio / PowerShell)
1. Open the `BraveMusic` folder in **Android Studio** (or ensure Gradle 8.7+ / JDK 17 is configured).
2. Sync Gradle and build the debug APK:
   ```powershell
   gradle assembleDebug
   adb install -r .\app\build\outputs\apk\debug\app-debug.apk
   ```
3. Launch **BraveMusic**, grant **Notification Listener** access when prompted, and tap **Open YouTube Music in Brave**.
