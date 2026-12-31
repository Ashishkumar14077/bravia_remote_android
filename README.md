# BRAVIA Remote — Native Android App (Kotlin + Jetpack Compose)

A standalone Android app that controls your Sony BRAVIA / Google TV directly over Wi-Fi using the **Android TV Remote v2** protocol — **no laptop, no ADB, and zero third-party protobuf/TLS libraries**.

## Features
- **One-time pairing** (6-char hex code shown on TV; RSA-2048 client cert stored in **AndroidKeyStore**)
- **Auto TV discovery** via `NsdManager` (`_androidtvremote2._tcp.`)
- **Native microphone voice streaming** using `AudioRecord` (`8 kHz`, 16-bit signed LE mono PCM) with live RMS level bar
- **Physical phone volume buttons** control TV Volume Up/Down (toggleable in Settings)
- **Full remote layout:** Power, Input, Settings, Mic (tap = Assistant, hold = speak), YouTube/Netflix/Prime/JioHotstar/SonyLIV/Spotify shortcuts, Circular D-Pad + OK, Back/Home/Menu/TV Guide, Volume & Channel rockers, Mute/Info/CC, Media transport, Color buttons, Keyboard typing dialog, and Number Pad + HDMI 1–4
- **Live TV state:** power, volume/mute, active foreground app name, and TV model

## How to Build & Install
1. Open `/home/ashish/Ashish/bravia_remote_android` in **Android Studio** (Ladybug / 2024.2 or newer).
2. Let Gradle sync (it downloads AndroidX/Compose dependencies automatically).
3. Connect your Android phone via USB (with USB debugging on) or build **Build → Build Bundle(s) / APK(s) → Build APK(s)**.
4. Open the app on your phone:
   - Tap the **discovery icon** (top right) to auto-find your TV (defaults to `192.168.1.3`).
   - Tap **Pair TV**, enter the 6-character hex code displayed on your TV screen, and tap **Confirm**.
   - Hold the **Mic** button to speak (grant microphone permission when prompted).

*(Note: Android SDK and Gradle are not installed on this machine, so the APK build must be run in Android Studio or a machine with the Android SDK.)*
