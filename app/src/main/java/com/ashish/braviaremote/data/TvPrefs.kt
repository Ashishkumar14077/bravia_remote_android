package com.ashish.braviaremote.data

import android.content.Context

class TvPrefs(context: Context) {
    private val prefs = context.getSharedPreferences("bravia_remote", Context.MODE_PRIVATE)

    var host: String
        get() = prefs.getString("host", "192.168.1.3") ?: "192.168.1.3"
        set(value) = prefs.edit().putString("host", value).apply()

    var paired: Boolean
        get() = prefs.getBoolean("paired", false)
        set(value) = prefs.edit().putBoolean("paired", value).apply()

    var hardwareVolumeKeys: Boolean
        get() = prefs.getBoolean("hw_vol_keys", true)
        set(value) = prefs.edit().putBoolean("hw_vol_keys", value).apply()

    var voiceSampleRate: Int
        get() = prefs.getInt("voice_sample_rate", 8000)
        set(value) = prefs.edit().putInt("voice_sample_rate", value).apply()

    var sonyPsk: String
        get() = prefs.getString("sony_psk", "") ?: ""
        set(value) = prefs.edit().putString("sony_psk", value.trim()).apply()

    var tvMac: String
        get() = prefs.getString("tv_mac", "bc:c7:46:cf:62:77") ?: "bc:c7:46:cf:62:77"
        set(value) = prefs.edit().putString("tv_mac", value.trim()).apply()

    var hapticsEnabled: Boolean
        get() = prefs.getBoolean("haptics", true)
        set(value) = prefs.edit().putBoolean("haptics", value).apply()

    var showDiagnostics: Boolean
        get() = prefs.getBoolean("show_diagnostics", false)
        set(value) = prefs.edit().putBoolean("show_diagnostics", value).apply()

    var accentTheme: String
        get() = prefs.getString("accent_theme", "blue") ?: "blue"
        set(value) = prefs.edit().putString("accent_theme", value).apply()
}
