package com.ashish.braviaremote.protocol

/** Android TV Remote v2 key direction enum. */
object KeyDirection {
    const val START_LONG = 1
    const val END_LONG = 2
    const val SHORT = 3
}

/** Standard Android KeyEvent.KEYCODE_* values accepted by RemoteKeyInject. */
object RemoteKeys {
    const val HOME = 3
    const val BACK = 4
    const val DPAD_UP = 19
    const val DPAD_DOWN = 20
    const val DPAD_LEFT = 21
    const val DPAD_RIGHT = 22
    const val DPAD_CENTER = 23
    const val VOLUME_UP = 24
    const val VOLUME_DOWN = 25
    const val POWER = 26
    const val SPACE = 62
    const val ENTER = 66
    const val DEL = 67

    fun digit(d: Int): Int = 7 + d // 0 -> 7 .. 9 -> 16

    /** Maps a typed character to its Android KeyEvent.KEYCODE_* integer for live keystroke typing. */
    fun charToKeyCode(ch: Char): Int? = when {
        ch in 'a'..'z' -> 29 + (ch - 'a')
        ch in 'A'..'Z' -> 29 + (ch - 'A')
        ch in '0'..'9' -> 7 + (ch - '0')
        ch == ' ' -> SPACE
        ch == '\n' -> ENTER
        ch == ',' -> 55
        ch == '.' -> 56
        ch == '-' -> 69
        ch == '=' -> 70
        ch == '[' -> 71
        ch == ']' -> 72
        ch == '\\' -> 73
        ch == ';' -> 74
        ch == '\'' -> 75
        ch == '/' -> 76
        ch == '@' -> 77
        ch == '+' -> 81
        ch == '*' -> 17
        ch == '#' -> 18
        ch == '`' -> 68
        else -> null
    }
    const val MENU = 82
    const val SEARCH = 84
    const val MEDIA_PLAY_PAUSE = 85
    const val MEDIA_STOP = 86
    const val MEDIA_NEXT = 87
    const val MEDIA_PREVIOUS = 88
    const val MEDIA_REWIND = 89
    const val MEDIA_FAST_FORWARD = 90
    const val MEDIA_PLAY = 126
    const val MEDIA_PAUSE = 127
    const val MEDIA_AUDIO_TRACK = 222
    const val MUTE = 164
    const val INFO = 165
    const val CHANNEL_UP = 166
    const val CHANNEL_DOWN = 167
    const val GUIDE = 172
    const val CAPTIONS = 175
    const val SETTINGS = 176
    const val TV_INPUT = 178
    const val PROG_RED = 183
    const val PROG_GREEN = 184
    const val PROG_YELLOW = 185
    const val PROG_BLUE = 186
    const val LAST_CHANNEL = 229
    const val VOICE_ASSIST = 231
    const val HDMI_1 = 243
    const val HDMI_2 = 244
    const val HDMI_3 = 245
    const val HDMI_4 = 246

    data class AppShortcut(val label: String, val uri: String, val accentHex: Long)

    val appShortcuts = listOf(
        AppShortcut("YouTube", "https://www.youtube.com", 0xFFFF0033),
        AppShortcut("Netflix", "netflix://", 0xFFE50914),
        AppShortcut("Prime Video", "https://app.primevideo.com", 0xFF00A8E1),
        AppShortcut("JioHotstar", "https://www.hotstar.com", 0xFF0F79AF),
        AppShortcut("SonyLIV", "https://www.sonyliv.com", 0xFF7C3AED),
        AppShortcut("Spotify", "spotify://", 0xFF1DB954),
    )

    private val friendlyNames = mapOf(
        "com.google.android.youtube.tv" to "YouTube",
        "com.google.android.youtube.tvmusic" to "YouTube Music",
        "com.netflix.ninja" to "Netflix",
        "com.amazon.amazonvideo.livingroom" to "Prime Video",
        "in.startv.hotstar" to "JioHotstar",
        "com.sonyliv" to "SonyLIV",
        "com.graymatrix.did" to "ZEE5",
        "com.spotify.tv.android" to "Spotify",
        "com.apple.atve.androidtv.appletv" to "Apple TV",
        "com.google.android.apps.tv.launcherx" to "Google TV Home",
        "com.google.android.tvlauncher" to "Android TV Home",
        "com.android.tv.settings" to "TV Settings",
        "com.sony.dtv.tvx" to "Live TV / HDMI",
        "com.android.vending" to "Play Store",
        "org.videolan.vlc" to "VLC",
        "com.plexapp.android" to "Plex",
        "com.google.android.apps.mediashell" to "Chromecast",
        "com.google.android.apps.tv.dreamx" to "Ambient Screensaver",
        "com.google.android.katniss" to "Google Assistant",
    )

    fun friendlyAppLabel(pkg: String, rawLabel: String = ""): String {
        if (rawLabel.isNotBlank()) return rawLabel
        if (pkg.isBlank()) return ""
        return friendlyNames[pkg] ?: pkg.substringAfterLast('.')
    }
}
