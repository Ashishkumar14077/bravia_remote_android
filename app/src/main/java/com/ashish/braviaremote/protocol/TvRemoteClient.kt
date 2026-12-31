package com.ashish.braviaremote.protocol

import com.ashish.braviaremote.protocol.ProtoWire.find
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull
import java.io.ByteArrayOutputStream
import java.net.InetSocketAddress
import java.util.concurrent.atomic.AtomicReference
import javax.net.ssl.SSLSocket

data class TvUiState(
    val host: String = "192.168.1.3",
    val paired: Boolean = false,
    val connected: Boolean = false,
    val pairingActive: Boolean = false,
    val isOn: Boolean? = null,
    val currentApp: String = "",
    val currentAppName: String = "",
    val volumeLevel: Int = 0,
    val volumeMax: Int = 0,
    val volumeMuted: Boolean = false,
    val playerModel: String = "",
    val deviceModel: String = "",
    val deviceVendor: String = "",
    val imeOpen: Boolean = false,
    val imeCounter: Int = 0,
    val fieldCounter: Int = 0,
    val fieldText: String = "",
    val voiceListening: Boolean = false,
    val voiceLevel: Float = 0f,
    val voiceBytesSent: Int = 0,
    val voiceChunksSent: Int = 0,
    val voicePeak: Int = 0,
    val statusMessage: String? = null,
    val errorMessage: String? = null,
)

/**
 * Persistent TLS client for Android TV Remote v2 (port 6466).
 * Includes auto-reconnect, ping/pong, key/long-press inject, app links, IME text, and 8kHz voice streaming.
 */
class TvRemoteClient(
    private val certManager: CertManager,
    initialHost: String,
    initialPaired: Boolean,
) {
    companion object {
        const val REMOTE_PORT = 6466
        // Exact feature mask verified working live via voice_diag.go
        private const val FEATURE_MASK = 623
        private const val VOICE_CHUNK_MIN = 8 * 1024
        private const val VOICE_CHUNK_FIRST_MIN = 16 * 1024 // Exact 16 KB chunk size verified working
        private const val VOICE_CHUNK_MAX = 20 * 1024
    }

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val pairing = PairingClient(certManager)

    private val _state = MutableStateFlow(TvUiState(host = initialHost, paired = initialPaired))
    val state: StateFlow<TvUiState> = _state.asStateFlow()

    private val writeLock = Any()
    private val socketRef = AtomicReference<SSLSocket?>(null)
    private var loopJob: Job? = null

    private val voiceLock = Any()
    private var voiceBuffer = ByteArrayOutputStream()
    private var voiceChunksSent = 0
    private var pendingVoiceBegin: CompletableDeferred<Int>? = null
    private var activeVoiceSessionId: Int = 0

    fun start() {
        if (loopJob?.isActive == true) return
        loopJob = scope.launch { runLoop() }
    }

    fun close() {
        pairing.cancel()
        closeSocket()
        scope.cancel()
    }

    fun setHost(newHost: String, keepPaired: Boolean = false) {
        val clean = newHost.trim()
        if (clean.isEmpty()) return
        _state.update {
            it.copy(
                host = clean,
                paired = if (keepPaired) it.paired else false,
                connected = false,
                errorMessage = null,
                statusMessage = null
            )
        }
        closeSocket()
    }

    fun clearBanner() {
        _state.update { it.copy(statusMessage = null, errorMessage = null) }
    }

    fun setVoiceUi(
        listening: Boolean,
        level: Float = 0f,
        bytesSent: Int? = null,
        chunksSent: Int? = null,
        peak: Int? = null
    ) {
        _state.update {
            it.copy(
                voiceListening = listening,
                voiceLevel = level,
                voiceBytesSent = bytesSent ?: it.voiceBytesSent,
                voiceChunksSent = chunksSent ?: it.voiceChunksSent,
                voicePeak = peak ?: it.voicePeak,
            )
        }
    }

    fun setError(msg: String) {
        _state.update { it.copy(errorMessage = msg) }
    }

    fun setStatus(msg: String) {
        _state.update { it.copy(statusMessage = msg, errorMessage = null) }
    }

    suspend fun startPairing(): Result<Unit> = runCatching {
        val host = _state.value.host
        _state.update { it.copy(errorMessage = null, statusMessage = "Connecting to $host:6467…") }
        pairing.start(host)
        _state.update {
            it.copy(
                pairingActive = true,
                statusMessage = "Enter the 6-character code shown on your TV"
            )
        }
    }.onFailure { err ->
        _state.update {
            it.copy(
                pairingActive = false,
                statusMessage = null,
                errorMessage = err.message ?: "Pairing failed"
            )
        }
    }

    suspend fun submitPairingCode(code: String): Result<Unit> = runCatching {
        pairing.submitCode(code)
        _state.update {
            it.copy(
                paired = true,
                pairingActive = false,
                errorMessage = null,
                statusMessage = "Paired! Connecting to TV…"
            )
        }
        closeSocket() // Trigger immediate reconnect
    }.onFailure { err ->
        _state.update { it.copy(errorMessage = err.message ?: "Invalid code") }
    }

    fun cancelPairing() {
        pairing.cancel()
        _state.update { it.copy(pairingActive = false, statusMessage = null) }
    }

    private suspend fun runLoop() {
        var backoffMs = 1500L
        while (scope.isActive) {
            val s = _state.value
            if (!s.paired) {
                delay(1500L)
                continue
            }
            try {
                connectAndServe(s.host)
                backoffMs = 1500L
            } catch (err: Throwable) {
                _state.update {
                    it.copy(
                        connected = false,
                        errorMessage = if (it.pairingActive) it.errorMessage else (err.message ?: "Disconnected")
                    )
                }
            } finally {
                closeSocket()
                _state.update { it.copy(connected = false) }
            }
            delay(backoffMs)
            backoffMs = (backoffMs * 2).coerceAtMost(12_000L)
        }
    }

    private fun connectAndServe(host: String) {
        val factory = certManager.createSslSocketFactory()
        val sock = factory.createSocket() as SSLSocket
        CertManager.configureTls(sock)
        sock.soTimeout = 45_000
        sock.connect(InetSocketAddress(host, REMOTE_PORT), 6_000)
        sock.startHandshake()
        socketRef.set(sock)

        _state.update { it.copy(connected = true, errorMessage = null, statusMessage = null) }

        val input = sock.inputStream
        while (scope.isActive && !sock.isClosed) {
            val frame = ProtoWire.readFrame(input)
            handleMessage(frame)
        }
    }

    private fun closeSocket() {
        val sock = socketRef.getAndSet(null)
        runCatching { sock?.close() }
    }

    private fun sendRaw(payload: ByteArray) {
        val sock = socketRef.get() ?: error("Not connected to TV yet")
        synchronized(writeLock) {
            ProtoWire.writeFrame(sock.outputStream, payload)
        }
    }

    private fun handleMessage(data: ByteArray) {
        val fields = ProtoWire.decode(data)
        for (f in fields) {
            when (f.num) {
                1 -> handleConfigure(f.bytes)
                2 -> { // remote_set_active
                    val active = runCatching {
                        ProtoWire.decode(f.bytes).find(1)?.asInt() ?: FEATURE_MASK
                    }.getOrDefault(FEATURE_MASK)
                    val mask = (active and FEATURE_MASK).let { if (it == 0) FEATURE_MASK else it }
                    val msg = ProtoWire.Encoder()
                        .message(2, ProtoWire.Encoder().int32(1, mask).toByteArray())
                        .toByteArray()
                    runCatching { sendRaw(msg) }
                }
                3 -> { // remote_error
                    val hex = f.bytes.joinToString("") { "%02x".format(it) }
                    _state.update { it.copy(errorMessage = "TV error: $hex") }
                }
                8 -> { // remote_ping_request -> immediate pong
                    val val1 = runCatching {
                        ProtoWire.decode(f.bytes).find(1)?.varint ?: 0L
                    }.getOrDefault(0L)
                    val pong = ProtoWire.Encoder()
                        .message(9, ProtoWire.Encoder().varint(1, val1).toByteArray())
                        .toByteArray()
                    runCatching { sendRaw(pong) }
                }
                20 -> handleImeKeyInject(f.bytes)
                21 -> handleImeBatchEdit(f.bytes)
                22 -> handleImeShowRequest(f.bytes)
                30 -> { // remote_voice_begin
                    val sid = runCatching {
                        ProtoWire.decode(f.bytes).find(1)?.asInt() ?: 0
                    }.getOrDefault(0)
                    if (sid > 0) {
                        synchronized(voiceLock) {
                            activeVoiceSessionId = sid
                            pendingVoiceBegin?.complete(sid)
                        }
                    }
                }
                32 -> { // remote_voice_end
                    _state.update { it.copy(voiceListening = false, voiceLevel = 0f) }
                }
                40 -> { // remote_start (power state)
                    val started = runCatching {
                        ProtoWire.decode(f.bytes).find(1)?.asBool() ?: false
                    }.getOrDefault(false)
                    _state.update { it.copy(isOn = started) }
                }
                50 -> handleVolume(f.bytes)
            }
        }
    }

    private fun handleConfigure(data: ByteArray) {
        runCatching {
            val devBytes = ProtoWire.decode(data).find(2)?.bytes ?: return@runCatching
            val dev = ProtoWire.decode(devBytes)
            _state.update {
                it.copy(
                    deviceModel = dev.find(1)?.asString() ?: it.deviceModel,
                    deviceVendor = dev.find(2)?.asString() ?: it.deviceVendor
                )
            }
        }

        val devInfo = ProtoWire.Encoder()
            .string(1, "android-native")
            .string(2, "BraviaRemote")
            .int32(3, 1)
            .string(4, "1")
            .string(5, "androidtvremote2")
            .string(6, "1.0.0")
            .toByteArray()

        val cfg = ProtoWire.Encoder()
            .int32(1, FEATURE_MASK)
            .message(2, devInfo)
            .toByteArray()

        runCatching {
            sendRaw(ProtoWire.Encoder().message(1, cfg).toByteArray())
        }
    }

    @Volatile
    private var hasImeCounter = false
    @Volatile
    private var hasFieldCounter = false

    private fun handleImeKeyInject(data: ByteArray) {
        val sub = runCatching { ProtoWire.decode(data) }.getOrNull() ?: return
        sub.find(1)?.bytes?.let { appBytes ->
            val app = runCatching { ProtoWire.decode(appBytes) }.getOrNull() ?: return@let
            val appCounter = app.find(1)?.asInt() ?: 0
            val label = app.find(10)?.asString().orEmpty()
            val pkg = app.find(12)?.asString().orEmpty()
            hasImeCounter = appCounter != 0
            _state.update {
                it.copy(
                    imeCounter = appCounter,
                    currentApp = pkg.ifEmpty { it.currentApp },
                    currentAppName = if (pkg.isNotEmpty()) RemoteKeys.friendlyAppLabel(pkg, label) else it.currentAppName
                )
            }
        }
        sub.find(2)?.bytes?.let { parseTextFieldStatus(it) }
    }

    private fun handleImeBatchEdit(data: ByteArray) {
        val sub = runCatching { ProtoWire.decode(data) }.getOrNull() ?: return
        _state.update {
            it.copy(
                imeCounter = if (!hasImeCounter) (sub.find(1)?.asInt() ?: it.imeCounter) else it.imeCounter,
                fieldCounter = if (!hasFieldCounter) (sub.find(2)?.asInt() ?: it.fieldCounter) else it.fieldCounter,
            )
        }
    }

    private fun handleImeShowRequest(data: ByteArray) {
        val sub = runCatching { ProtoWire.decode(data) }.getOrNull() ?: return
        _state.update { it.copy(imeOpen = true) }
        sub.find(2)?.bytes?.let { parseTextFieldStatus(it) }
    }

    private fun parseTextFieldStatus(data: ByteArray) {
        val sub = runCatching { ProtoWire.decode(data) }.getOrNull() ?: return
        val fieldCounter = sub.find(1)?.asInt() ?: 0
        hasFieldCounter = fieldCounter != 0
        _state.update {
            it.copy(
                fieldCounter = fieldCounter,
                fieldText = sub.find(2)?.asString() ?: it.fieldText,
            )
        }
    }

    private fun handleVolume(data: ByteArray) {
        val sub = runCatching { ProtoWire.decode(data) }.getOrNull() ?: return
        _state.update {
            it.copy(
                playerModel = sub.find(3)?.asString() ?: it.playerModel,
                volumeMax = sub.find(6)?.asInt() ?: it.volumeMax,
                volumeLevel = sub.find(7)?.asInt() ?: it.volumeLevel,
                volumeMuted = sub.find(8)?.asBool() ?: it.volumeMuted,
            )
        }
    }

    fun sendKey(keyCode: Int, direction: Int = KeyDirection.SHORT) {
        scope.launch {
            runCatching {
                val ki = ProtoWire.Encoder()
                    .int32(1, keyCode)
                    .int32(2, direction)
                    .toByteArray()
                sendRaw(ProtoWire.Encoder().message(10, ki).toByteArray())
            }.onFailure { err ->
                _state.update { it.copy(errorMessage = err.message) }
            }
        }
    }

    fun sendAppLink(uri: String) {
        scope.launch {
            runCatching {
                val req = ProtoWire.Encoder().string(1, uri).toByteArray()
                sendRaw(ProtoWire.Encoder().message(90, req).toByteArray())
            }.onFailure { err ->
                _state.update { it.copy(errorMessage = err.message) }
            }
        }
    }

    fun sendText(text: String, submit: Boolean = false) {
        if (text.isEmpty()) return
        scope.launch {
            runCatching {
                val cur = _state.value
                // Exact androidtvremote2 format: start=len, end=len, value=text
                val obj = ProtoWire.Encoder()
                    .int32(1, text.length)
                    .int32(2, text.length)
                    .string(3, text)
                    .toByteArray()
                val edit = ProtoWire.Encoder()
                    .int32(1, 1)
                    .message(2, obj)
                    .toByteArray()
                val batch = ProtoWire.Encoder()
                    .int32(1, cur.imeCounter)
                    .int32(2, cur.fieldCounter)
                    .message(3, edit)
                    .toByteArray()
                sendRaw(ProtoWire.Encoder().message(21, batch).toByteArray())
                _state.update { it.copy(fieldText = text) }
                if (submit) {
                    delay(100L)
                    val ki = ProtoWire.Encoder()
                        .int32(1, RemoteKeys.ENTER)
                        .int32(2, KeyDirection.SHORT)
                        .toByteArray()
                    sendRaw(ProtoWire.Encoder().message(10, ki).toByteArray())
                }
            }.onFailure { err ->
                _state.update { it.copy(errorMessage = err.message) }
            }
        }
    }

    suspend fun beginVoiceSession(): Int {
        val deferred = CompletableDeferred<Int>()
        synchronized(voiceLock) {
            pendingVoiceBegin = deferred
            voiceBuffer.reset()
            voiceChunksSent = 0
        }
        val ki = ProtoWire.Encoder()
            .int32(1, RemoteKeys.SEARCH)
            .int32(2, KeyDirection.SHORT)
            .toByteArray()
        sendRaw(ProtoWire.Encoder().message(10, ki).toByteArray())

        val sid = withTimeoutOrNull(2500L) { deferred.await() }
            ?: run {
                synchronized(voiceLock) { pendingVoiceBegin = null }
                error("TV did not start a voice session")
            }

        synchronized(voiceLock) { pendingVoiceBegin = null }

        // Protocol requires echoing RemoteVoiceBegin{session_id} back before streaming PCM.
        val ack = ProtoWire.Encoder().int32(1, sid).toByteArray()
        sendRaw(ProtoWire.Encoder().message(30, ack).toByteArray())
        return sid
    }

    fun sendVoicePcm(sessionId: Int, pcm: ByteArray) {
        if (pcm.isEmpty()) return
        val chunks = ArrayList<ByteArray>()
        var sentCount = 0
        synchronized(voiceLock) {
            voiceBuffer.write(pcm)
            val current = voiceBuffer.toByteArray()
            var offset = 0
            val minNeeded = VOICE_CHUNK_FIRST_MIN
            while (current.size - offset >= minNeeded) {
                val n = minOf(VOICE_CHUNK_MAX, current.size - offset)
                val take = if (n > 16384) 16384 else n
                chunks.add(current.copyOfRange(offset, offset + take))
                offset += take
            }
            voiceBuffer.reset()
            if (offset < current.size) {
                voiceBuffer.write(current, offset, current.size - offset)
            }
            sentCount = voiceChunksSent
        }
        for (chunk in chunks) {
            sendVoicePayload(sessionId, chunk)
            sentCount++
        }
        synchronized(voiceLock) { voiceChunksSent = sentCount }
        _state.update { it.copy(voiceChunksSent = sentCount) }
    }

    fun endVoiceSession(sessionId: Int): Pair<Int, Int> {
        val tail: ByteArray
        val totalChunks: Int
        synchronized(voiceLock) {
            tail = voiceBuffer.toByteArray()
            voiceBuffer.reset()
            activeVoiceSessionId = 0
            totalChunks = voiceChunksSent
        }
        var sent = totalChunks
        var offset = 0
        while (offset < tail.size) {
            val end = minOf(tail.size, offset + VOICE_CHUNK_MAX)
            runCatching {
                sendVoicePayload(sessionId, tail.copyOfRange(offset, end))
                sent++
            }
            offset = end
        }
        runCatching {
            val msg = ProtoWire.Encoder().int32(1, sessionId).toByteArray()
            sendRaw(ProtoWire.Encoder().message(32, msg).toByteArray())
        }
        _state.update { it.copy(voiceListening = false, voiceLevel = 0f, voiceChunksSent = sent) }
        return sent to tail.size
    }

    private fun sendVoicePayload(sessionId: Int, samples: ByteArray) {
        val padded = if (samples.size < VOICE_CHUNK_MIN) {
            samples.copyOf(VOICE_CHUNK_MIN)
        } else {
            samples
        }
        val payload = ProtoWire.Encoder()
            .int32(1, sessionId)
            .rawBytes(2, padded)
            .toByteArray()
        sendRaw(ProtoWire.Encoder().message(31, payload).toByteArray())
    }
}
