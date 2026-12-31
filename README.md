# BRAVIA Remote — Native Android App (Kotlin + Jetpack Compose)

A standalone Android app that controls your Sony BRAVIA / Google TV directly over Wi-Fi using **Android TV Remote v2**, **Sony BRAVIA IP Control (IRCC)**, **Chromecast Cast V2**, and **Wake-on-LAN** — **no laptop server, no ADB, and zero third-party protobuf/TLS libraries**.

## Features
- **3-tab consumer UI:** **Remote**, **Media**, and **Apps** with a persistent thumb-reachable **Back** button and **6 live accent theme colors** (Blue, Red, Green, Violet, Amber, Cyan).
- **One-time pairing** (6-char hex code shown on TV; software RSA-2048 self-signed X.509 v3 cert over TLSv1.2 persisted in `filesDir`).
- **Auto TV discovery** via `NsdManager` (`_androidtvremote2._tcp.`).
- **Native 8 kHz voice streaming** (`AudioRecord`, 16-bit LE mono PCM, non-clipping streaming AGC, 16 KB chunks).
- **Proper media control deck:** live Cast V2 Now Playing card with interactive **seek bar** & **direct volume slider**, plus **accelerated long-press scrubbing** (auto-uses `DPAD_RIGHT`/`DPAD_LEFT` for streaming apps like YouTube/Netflix/Prime/JioHotstar/SonyLIV and `MEDIA_FAST_FORWARD`/`MEDIA_REWIND` for Spotify/VLC/Plex/Kodi).
- **Sony IRCC (`/sony/ircc`):** exact **Input**, **HDMI 1–4**, **Live TV**, **Settings / Action Menu**, **Sleep**, and active content info via Pre-Shared Key (PSK).
- **Physical phone volume buttons** control TV Volume Up/Down (toggleable in Settings) + optional haptic feedback.
- **Native Android built-in keyboard** for live TV text input (corrected `RemoteImeBatchEdit` counters).
- **Wake-on-LAN** magic packet to wake the TV from deep standby.

## Build with CLI
```bash
export JAVA_HOME=/home/ashish/Android/jdk
export ANDROID_HOME=/home/ashish/Android/Sdk
cd /home/ashish/Ashish/bravia_remote_android
/home/ashish/Android/gradle/bin/gradle assembleDebug
```
Output: `app/build/outputs/apk/debug/app-debug.apk`

*(You can also open this folder directly in Android Studio.)*

## First-Time Setup
1. Open the app and tap **Pair TV** (or **Find TVs on Wi-Fi**), then enter the 6-character code displayed on your TV.
2. *(Optional, for Sony Input / HDMI 1–4 / Settings / Sleep):* On your TV, enable **Settings → Network & Internet → Home network → IP control** (`Normal and Pre-Shared Key`), then enter the same PSK in the app's **Settings** icon.

## License
Released under the [MIT License](LICENSE).
