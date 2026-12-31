package com.ashish.braviaremote.ui

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.ashish.braviaremote.audio.VoiceStreamer
import com.ashish.braviaremote.data.TvPrefs
import com.ashish.braviaremote.discovery.DiscoveredTv
import com.ashish.braviaremote.discovery.TvDiscovery
import com.ashish.braviaremote.protocol.CastMediaClient
import com.ashish.braviaremote.protocol.CastMediaState
import com.ashish.braviaremote.protocol.CertManager
import com.ashish.braviaremote.protocol.KeyDirection
import com.ashish.braviaremote.protocol.RemoteKeys
import com.ashish.braviaremote.protocol.SonyIrccClient
import com.ashish.braviaremote.protocol.TvRemoteClient
import com.ashish.braviaremote.protocol.TvUiState
import com.ashish.braviaremote.protocol.WakeOnLan
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlin.math.abs

class RemoteViewModel(app: Application) : AndroidViewModel(app) {
    private val prefs = TvPrefs(app)
    private val certManager = CertManager(app.filesDir)
    private val client = TvRemoteClient(
        certManager = certManager,
        initialHost = prefs.host,
        initialPaired = prefs.paired
    )
    private val discovery = TvDiscovery(app)
    private val sonyIrcc = SonyIrccClient()
    private val castClient = CastMediaClient()

    val state: StateFlow<TvUiState> = client.state
    val discoveredTvs: StateFlow<List<DiscoveredTv>> = discovery.devices
    val isScanning: StateFlow<Boolean> = discovery.scanning

    private val _hwVolKeys = MutableStateFlow(prefs.hardwareVolumeKeys)
    val hwVolKeys: StateFlow<Boolean> = _hwVolKeys.asStateFlow()

    private val _hapticsEnabled = MutableStateFlow(prefs.hapticsEnabled)
    val hapticsEnabled: StateFlow<Boolean> = _hapticsEnabled.asStateFlow()

    private val _showDiagnostics = MutableStateFlow(prefs.showDiagnostics)
    val showDiagnostics: StateFlow<Boolean> = _showDiagnostics.asStateFlow()

    private val _voiceSampleRate = MutableStateFlow(prefs.voiceSampleRate)
    val voiceSampleRate: StateFlow<Int> = _voiceSampleRate.asStateFlow()

    private val _sonyPsk = MutableStateFlow(prefs.sonyPsk)
    val sonyPsk: StateFlow<String> = _sonyPsk.asStateFlow()

    private val _tvMac = MutableStateFlow(prefs.tvMac)
    val tvMac: StateFlow<String> = _tvMac.asStateFlow()

    private val _accentTheme = MutableStateFlow(AccentTheme.fromId(prefs.accentTheme))
    val accentTheme: StateFlow<AccentTheme> = _accentTheme.asStateFlow()

    private val _castMedia = MutableStateFlow(CastMediaState())
    val castMedia: StateFlow<CastMediaState> = _castMedia.asStateFlow()

    private val _sonyContent = MutableStateFlow<String?>(null)
    val sonyContent: StateFlow<String?> = _sonyContent.asStateFlow()

    private var mediaPollJob: Job? = null
    private var scrubJob: Job? = null

    @Volatile
    private var voiceHoldWanted: Boolean = false
    @Volatile
    private var activeVoiceSessionId: Int = 0
    @Volatile
    private var voiceBytesSent: Int = 0
    @Volatile
    private var voicePeak: Int = 0

    private val voiceStreamer = VoiceStreamer(
        scope = viewModelScope,
        onChunk = { pcm ->
            val sid = activeVoiceSessionId
            if (sid > 0 && voiceHoldWanted) {
                voiceBytesSent += pcm.size
                val p = pcmPeak(pcm)
                if (p > voicePeak) voicePeak = p
                client.sendVoicePcm(sid, pcm)
            }
        },
        onLevel = { lvl ->
            client.setVoiceUi(
                listening = activeVoiceSessionId > 0 && voiceHoldWanted,
                level = lvl,
                bytesSent = voiceBytesSent,
                peak = voicePeak,
            )
        }
    )

    init {
        BraviaColors.applyTheme(_accentTheme.value)
        client.start()
        startMediaPolling()
    }

    private fun startMediaPolling() {
        mediaPollJob?.cancel()
        mediaPollJob = viewModelScope.launch(Dispatchers.IO) {
            while (isActive) {
                val host = client.state.value.host
                val cast = castClient.fetchStatus(host)
                _castMedia.value = cast
                val psk = _sonyPsk.value
                _sonyContent.value = if (psk.isNotBlank()) sonyIrcc.getPlayingContentInfo(host, psk) else null
                delay(if (cast.isCasting) 2000L else 4000L)
            }
        }
    }

    fun refreshMediaNow() {
        viewModelScope.launch(Dispatchers.IO) {
            val host = client.state.value.host
            _castMedia.value = castClient.fetchStatus(host)
            val psk = _sonyPsk.value
            if (psk.isNotBlank()) {
                _sonyContent.value = sonyIrcc.getPlayingContentInfo(host, psk)
            }
        }
    }

    fun setHost(host: String) {
        val clean = host.trim()
        if (clean.isEmpty()) return
        val same = clean == prefs.host
        prefs.host = clean
        if (!same) prefs.paired = false
        client.setHost(clean, keepPaired = same && prefs.paired)
        refreshMediaNow()
    }

    fun toggleHwVolumeKeys(enabled: Boolean) {
        prefs.hardwareVolumeKeys = enabled
        _hwVolKeys.value = enabled
    }

    fun toggleHaptics(enabled: Boolean) {
        prefs.hapticsEnabled = enabled
        _hapticsEnabled.value = enabled
    }

    fun toggleDiagnostics(enabled: Boolean) {
        prefs.showDiagnostics = enabled
        _showDiagnostics.value = enabled
    }

    fun setVoiceSampleRate(rate: Int) {
        prefs.voiceSampleRate = rate
        _voiceSampleRate.value = rate
    }

    fun setSonyPsk(psk: String) {
        prefs.sonyPsk = psk
        _sonyPsk.value = psk.trim()
        refreshMediaNow()
    }

    fun setTvMac(mac: String) {
        prefs.tvMac = mac
        _tvMac.value = mac.trim()
    }

    fun setAccentTheme(theme: AccentTheme) {
        prefs.accentTheme = theme.id
        _accentTheme.value = theme
        BraviaColors.applyTheme(theme)
    }

    fun wakeTv() {
        val mac = _tvMac.value
        val host = client.state.value.host
        viewModelScope.launch(Dispatchers.IO) {
            WakeOnLan.send(mac, host)
                .onSuccess { client.setStatus("Waking up your TV…") }
                .onFailure { client.setError("Could not wake TV — check MAC address") }
        }
    }

    fun togglePower() {
        val cur = client.state.value
        if (!cur.connected) {
            wakeTv()
            return
        }
        if (cur.isOn == false) {
            viewModelScope.launch(Dispatchers.IO) { WakeOnLan.send(_tvMac.value, cur.host) }
        }
        client.sendKey(RemoteKeys.POWER, KeyDirection.SHORT)
    }

    fun startDiscovery() = discovery.start()
    fun stopDiscovery() = discovery.stop()

    fun startPairing() {
        viewModelScope.launch(Dispatchers.IO) {
            client.startPairing()
        }
    }

    fun submitPairingCode(code: String) {
        viewModelScope.launch(Dispatchers.IO) {
            val res = client.submitPairingCode(code)
            if (res.isSuccess) {
                prefs.paired = true
                client.setStatus("Connected to your Sony TV!")
            }
        }
    }

    fun cancelPairing() = client.cancelPairing()
    fun clearBanner() = client.clearBanner()

    fun sendKey(keyCode: Int, direction: Int = KeyDirection.SHORT) {
        client.sendKey(keyCode, direction)
    }

    // --- Smart Media Controls (use instant Cast V2 when casting, Remote v2 keys otherwise) ---

    fun mediaPlayPause() {
        val cast = _castMedia.value
        if (cast.isCasting && cast.transportId.isNotEmpty() && cast.mediaSessionId > 0) {
            val cmd = if (cast.playerState == "PLAYING") "PAUSE" else "PLAY"
            viewModelScope.launch(Dispatchers.IO) {
                castClient.sendMediaCommand(state.value.host, cast.transportId, cast.mediaSessionId, cmd)
                delay(250L)
                _castMedia.value = castClient.fetchStatus(state.value.host)
            }
        } else {
            client.sendKey(RemoteKeys.MEDIA_PLAY_PAUSE, KeyDirection.SHORT)
        }
    }

    fun mediaStop() {
        val cast = _castMedia.value
        if (cast.isCasting && cast.transportId.isNotEmpty() && cast.mediaSessionId > 0) {
            viewModelScope.launch(Dispatchers.IO) {
                castClient.sendMediaCommand(state.value.host, cast.transportId, cast.mediaSessionId, "STOP")
                delay(250L)
                _castMedia.value = castClient.fetchStatus(state.value.host)
            }
        } else {
            client.sendKey(RemoteKeys.MEDIA_STOP, KeyDirection.SHORT)
        }
    }

    fun mediaSeekTo(seconds: Double) {
        val cast = _castMedia.value
        if (cast.isCasting && cast.transportId.isNotEmpty() && cast.mediaSessionId > 0) {
            viewModelScope.launch(Dispatchers.IO) {
                castClient.sendMediaCommand(state.value.host, cast.transportId, cast.mediaSessionId, "SEEK", seconds)
                delay(200L)
                _castMedia.value = castClient.fetchStatus(state.value.host)
            }
        }
    }

    fun mediaSeekRelative(deltaSeconds: Double) {
        val cast = _castMedia.value
        if (cast.isCasting && cast.transportId.isNotEmpty() && cast.mediaSessionId > 0 && cast.duration > 0) {
            val target = (cast.currentTime + deltaSeconds).coerceIn(0.0, cast.duration)
            mediaSeekTo(target)
        } else {
            client.sendKey(seekKeyForCurrentApp(deltaSeconds >= 0), KeyDirection.SHORT)
        }
    }

    private fun seekKeyForCurrentApp(forward: Boolean): Int {
        val pkg = state.value.currentApp
        // Media players (Spotify, VLC, Plex, Kodi) use MEDIA_FAST_FORWARD/REWIND;
        // Video streaming apps (YouTube, Netflix, Prime, Hotstar, SonyLIV) scrub with DPAD_RIGHT/LEFT.
        val usesMediaKeys = pkg.contains("spotify") ||
            pkg.contains("vlc") ||
            pkg.contains("plex") ||
            pkg.contains("kodi")
        return when {
            usesMediaKeys && forward -> RemoteKeys.MEDIA_FAST_FORWARD
            usesMediaKeys && !forward -> RemoteKeys.MEDIA_REWIND
            forward -> RemoteKeys.DPAD_RIGHT
            else -> RemoteKeys.DPAD_LEFT
        }
    }

    /** Continuous accelerated scrubbing while holding Rewind / Fast-Forward in long movies. */
    fun startMediaHoldSeek(forward: Boolean) {
        scrubJob?.cancel()
        val sign = if (forward) 1.0 else -1.0
        val cast = _castMedia.value
        val useCastSeek = cast.isCasting && cast.transportId.isNotEmpty() && cast.mediaSessionId > 0 && cast.duration > 0
        val key = seekKeyForCurrentApp(forward)

        scrubJob = viewModelScope.launch(Dispatchers.IO) {
            val startMs = System.currentTimeMillis()
            var targetTime = cast.currentTime
            while (isActive) {
                val heldMs = System.currentTimeMillis() - startMs
                if (useCastSeek) {
                    val step = when {
                        heldMs > 3000L -> 60.0
                        heldMs > 1500L -> 30.0
                        else -> 15.0
                    }
                    targetTime = (targetTime + sign * step).coerceIn(0.0, cast.duration)
                    castClient.sendMediaCommand(state.value.host, cast.transportId, cast.mediaSessionId, "SEEK", targetTime)
                    _castMedia.value = _castMedia.value.copy(currentTime = targetTime)
                    delay(320L)
                } else {
                    // Send clean repeated SHORT presses (no conflicting START_LONG + SHORT).
                    // Accelerates as you keep holding for fast scrubbing through long movies.
                    client.sendKey(key, KeyDirection.SHORT)
                    val intervalMs = when {
                        heldMs > 3500L -> 120L
                        heldMs > 1500L -> 180L
                        else -> 260L
                    }
                    delay(intervalMs)
                }
            }
        }
    }

    fun stopMediaHoldSeek(forward: Boolean) {
        val wasRunning = scrubJob != null
        scrubJob?.cancel()
        scrubJob = null
        if (!wasRunning) return
        val cast = _castMedia.value
        val useCastSeek = cast.isCasting && cast.transportId.isNotEmpty() && cast.mediaSessionId > 0 && cast.duration > 0
        if (useCastSeek) {
            refreshMediaNow()
        }
    }

    fun setDirectVolume(fraction: Float) {
        val target = fraction.coerceIn(0f, 1f)
        viewModelScope.launch(Dispatchers.IO) {
            castClient.setVolume(state.value.host, level = target)
            delay(150L)
            _castMedia.value = castClient.fetchStatus(state.value.host)
        }
    }

    fun toggleMute() {
        val cast = _castMedia.value
        if (cast.available) {
            val nextMuted = !(state.value.volumeMuted || cast.volumeMuted)
            viewModelScope.launch(Dispatchers.IO) {
                castClient.setVolume(state.value.host, muted = nextMuted)
                    .onFailure { client.sendKey(RemoteKeys.MUTE, KeyDirection.SHORT) }
                delay(150L)
                _castMedia.value = castClient.fetchStatus(state.value.host)
            }
        } else {
            client.sendKey(RemoteKeys.MUTE, KeyDirection.SHORT)
        }
    }

    fun openTvSettings() {
        val psk = _sonyPsk.value
        if (psk.isNotBlank()) {
            viewModelScope.launch(Dispatchers.IO) {
                sonyIrcc.sendCommand(client.state.value.host, psk, "ActionMenu", "Options", "Settings")
                    .onFailure {
                        client.setError("Check Sony IP Control key in Settings")
                        client.sendKey(RemoteKeys.SETTINGS, KeyDirection.SHORT)
                    }
            }
        } else {
            client.sendKey(RemoteKeys.SETTINGS, KeyDirection.SHORT)
        }
    }

    fun sendSonyCommand(vararg irccNames: String, fallbackKey: Int? = null) {
        val psk = _sonyPsk.value
        if (psk.isNotBlank()) {
            viewModelScope.launch(Dispatchers.IO) {
                sonyIrcc.sendCommand(client.state.value.host, psk, *irccNames)
                    .onFailure {
                        if (fallbackKey != null) client.sendKey(fallbackKey, KeyDirection.SHORT)
                        else client.setError("Enable Sony IP Control in Settings for this button")
                    }
            }
        } else if (fallbackKey != null) {
            client.sendKey(fallbackKey, KeyDirection.SHORT)
        } else {
            client.setStatus("Add your Sony IP Control key in Settings for this button")
        }
    }

    fun sendSonyInput(irccName: String, fallbackKey: Int) {
        sendSonyCommand(irccName, fallbackKey = fallbackKey)
    }

    fun launchApp(uri: String) {
        client.sendAppLink(uri)
    }

    fun sendLiveChar(ch: Char) {
        val code = RemoteKeys.charToKeyCode(ch) ?: return
        client.sendKey(code, KeyDirection.SHORT)
    }

    fun sendLiveDiff(previous: String, current: String) {
        when {
            current.length > previous.length && current.startsWith(previous) -> {
                client.sendText(current.substring(previous.length), submit = false)
            }
            current.length < previous.length && previous.startsWith(current) -> {
                repeat(previous.length - current.length) { client.sendKey(RemoteKeys.DEL, KeyDirection.SHORT) }
            }
            current.isNotEmpty() -> {
                repeat(previous.length) { client.sendKey(RemoteKeys.DEL, KeyDirection.SHORT) }
                client.sendText(current, submit = false)
            }
            previous.isNotEmpty() -> {
                repeat(previous.length) { client.sendKey(RemoteKeys.DEL, KeyDirection.SHORT) }
            }
        }
    }

    fun startVoiceHold() {
        if (voiceHoldWanted || activeVoiceSessionId > 0) return
        voiceHoldWanted = true
        voiceBytesSent = 0
        voicePeak = 0
        client.setVoiceUi(listening = true, level = 0.05f, bytesSent = 0, peak = 0)

        viewModelScope.launch(Dispatchers.IO) {
            runCatching {
                val sid = client.beginVoiceSession()
                if (!voiceHoldWanted) {
                    client.endVoiceSession(sid)
                    return@launch
                }
                activeVoiceSessionId = sid
                voiceStreamer.start(sampleRate = _voiceSampleRate.value) { err ->
                    client.setError("Microphone unavailable: ${err.message}")
                    stopVoiceHold()
                }
            }.onFailure {
                voiceHoldWanted = false
                activeVoiceSessionId = 0
                client.setVoiceUi(listening = false, level = 0f, bytesSent = 0, peak = 0)
                client.setError("Voice search unavailable — check TV connection")
            }
        }
    }

    fun stopVoiceHold() {
        voiceHoldWanted = false
        voiceStreamer.stop()
        val sid = activeVoiceSessionId
        val sentBytes = voiceBytesSent
        val peak = voicePeak
        val rateKhz = if (_voiceSampleRate.value >= 16000) "16 kHz" else "8 kHz"
        activeVoiceSessionId = 0
        if (sid > 0) {
            viewModelScope.launch(Dispatchers.IO) {
                val (chunks, _) = client.endVoiceSession(sid)
                if (_showDiagnostics.value) {
                    val kb = "%.1f".format(sentBytes / 1024f)
                    client.setStatus("Voice ($rateKhz): $kb KB, $chunks ch, peak $peak")
                }
            }
        } else {
            client.setVoiceUi(listening = false, level = 0f)
        }
    }

    private fun pcmPeak(pcm: ByteArray): Int {
        var peak = 0
        var i = 0
        while (i + 1 < pcm.size) {
            val lo = pcm[i].toInt() and 0xFF
            val hi = pcm[i + 1].toInt()
            val v = abs(((hi shl 8) or lo).toShort().toInt())
            if (v > peak) peak = v
            i += 2
        }
        return peak
    }

    override fun onCleared() {
        voiceHoldWanted = false
        mediaPollJob?.cancel()
        scrubJob?.cancel()
        voiceStreamer.stop()
        discovery.stop()
        client.close()
        super.onCleared()
    }
}
