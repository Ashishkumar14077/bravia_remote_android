package com.ashish.braviaremote.protocol

import com.ashish.braviaremote.protocol.ProtoWire.find
import org.json.JSONObject
import java.io.DataInputStream
import java.net.InetSocketAddress
import java.nio.ByteBuffer
import java.security.SecureRandom
import java.security.cert.X509Certificate
import java.util.concurrent.atomic.AtomicInteger
import javax.net.ssl.SSLContext
import javax.net.ssl.SSLSocket
import javax.net.ssl.TrustManager
import javax.net.ssl.X509TrustManager

data class CastMediaState(
    val available: Boolean = false,
    val isCasting: Boolean = false,
    val appName: String = "",
    val transportId: String = "",
    val mediaSessionId: Int = 0,
    val title: String = "",
    val subtitle: String = "",
    val playerState: String = "", // PLAYING, PAUSED, BUFFERING, IDLE
    val currentTime: Double = 0.0,
    val duration: Double = 0.0,
    val volumeLevel: Float = 0f,
    val volumeMuted: Boolean = false,
    val updatedAtMs: Long = 0L,
)

/**
 * Pure-Kotlin Chromecast Cast V2 TLS client (port 8009, no pairing needed).
 * Fetches active Cast media metadata (title, artist, progress, play/pause) and
 * sends instant PLAY / PAUSE / STOP / SEEK / VOLUME commands when casting.
 */
class CastMediaClient {
    companion object {
        const val CAST_PORT = 8009
        private const val NS_CONN = "urn:x-cast:com.google.cast.tp.connection"
        private const val NS_HEARTBEAT = "urn:x-cast:com.google.cast.tp.heartbeat"
        private const val NS_RECEIVER = "urn:x-cast:com.google.cast.receiver"
        private const val NS_MEDIA = "urn:x-cast:com.google.cast.media"
    }

    private val reqId = AtomicInteger(1)
    private val sslFactory by lazy {
        val trustAll = object : X509TrustManager {
            override fun checkClientTrusted(chain: Array<out X509Certificate>?, authType: String?) = Unit
            override fun checkServerTrusted(chain: Array<out X509Certificate>?, authType: String?) = Unit
            override fun getAcceptedIssuers(): Array<X509Certificate> = emptyArray()
        }
        SSLContext.getInstance("TLSv1.2").apply {
            init(null, arrayOf<TrustManager>(trustAll), SecureRandom())
        }.socketFactory
    }

    private fun encodeCastMessage(src: String, dst: String, ns: String, payloadJson: String): ByteArray {
        val body = ProtoWire.Encoder()
            .varint(1, 0L) // CASTV2_1_0
            .string(2, src)
            .string(3, dst)
            .string(4, ns)
            .varint(5, 0L) // STRING
            .string(6, payloadJson)
            .toByteArray()
        val buf = ByteBuffer.allocate(4 + body.size)
        buf.putInt(body.size)
        buf.put(body)
        return buf.array()
    }

    private fun readCastMessage(input: DataInputStream): Pair<String, String> {
        val length = input.readInt()
        if (length <= 0 || length > 256 * 1024) error("Invalid Cast frame length: $length")
        val raw = ByteArray(length)
        input.readFully(raw)
        val fields = ProtoWire.decode(raw)
        val ns = fields.find(4)?.asString().orEmpty()
        val payload = fields.find(6)?.asString().orEmpty()
        return ns to payload
    }

    private inline fun <T> withSocket(host: String, block: (SSLSocket, DataInputStream) -> T): T {
        val sock = sslFactory.createSocket() as SSLSocket
        return sock.use {
            it.soTimeout = 2500
            it.connect(InetSocketAddress(host, CAST_PORT), 2500)
            it.startHandshake()
            val input = DataInputStream(it.inputStream)
            block(it, input)
        }
    }

    fun fetchStatus(host: String): CastMediaState = runCatching {
        withSocket(host) { sock, input ->
            val out = sock.outputStream
            out.write(encodeCastMessage("sender-0", "receiver-0", NS_CONN, """{"type":"CONNECT"}"""))
            out.write(encodeCastMessage("sender-0", "receiver-0", NS_RECEIVER, """{"type":"GET_STATUS","requestId":${reqId.getAndIncrement()}}"""))
            out.flush()

            var receiverStatus: JSONObject? = null
            for (i in 0 until 6) {
                val (ns, payload) = readCastMessage(input)
                if (ns == NS_HEARTBEAT && payload.contains("PING")) {
                    out.write(encodeCastMessage("sender-0", "receiver-0", NS_HEARTBEAT, """{"type":"PONG"}"""))
                    out.flush()
                    continue
                }
                if (ns == NS_RECEIVER) {
                    val obj = JSONObject(payload)
                    if (obj.optString("type") == "RECEIVER_STATUS") {
                        receiverStatus = obj.optJSONObject("status")
                        break
                    }
                }
            }

            if (receiverStatus == null) return@withSocket CastMediaState(available = false)

            val volObj = receiverStatus.optJSONObject("volume")
            val volLevel = volObj?.optDouble("level", 0.0)?.toFloat() ?: 0f
            val volMuted = volObj?.optBoolean("muted", false) ?: false

            val apps = receiverStatus.optJSONArray("applications")
            if (apps == null || apps.length() == 0) {
                return@withSocket CastMediaState(
                    available = true,
                    isCasting = false,
                    volumeLevel = volLevel,
                    volumeMuted = volMuted,
                    updatedAtMs = System.currentTimeMillis(),
                )
            }

            val app = apps.getJSONObject(0)
            val appName = app.optString("displayName")
            val transportId = app.optString("transportId")
            val namespaces = app.optJSONArray("namespaces")
            var hasMedia = false
            if (namespaces != null) {
                for (i in 0 until namespaces.length()) {
                    if (namespaces.getJSONObject(i).optString("name") == NS_MEDIA) {
                        hasMedia = true
                        break
                    }
                }
            }

            if (!hasMedia || transportId.isEmpty()) {
                return@withSocket CastMediaState(
                    available = true,
                    isCasting = true,
                    appName = appName,
                    transportId = transportId,
                    volumeLevel = volLevel,
                    volumeMuted = volMuted,
                    updatedAtMs = System.currentTimeMillis(),
                )
            }

            // Query MEDIA_STATUS on the active Cast app transport
            out.write(encodeCastMessage("sender-0", transportId, NS_CONN, """{"type":"CONNECT"}"""))
            out.write(encodeCastMessage("sender-0", transportId, NS_MEDIA, """{"type":"GET_STATUS","requestId":${reqId.getAndIncrement()}}"""))
            out.flush()

            var mediaObj: JSONObject? = null
            for (i in 0 until 6) {
                val (ns, payload) = readCastMessage(input)
                if (ns == NS_MEDIA) {
                    val obj = JSONObject(payload)
                    if (obj.optString("type") == "MEDIA_STATUS") {
                        val arr = obj.optJSONArray("status")
                        if (arr != null && arr.length() > 0) {
                            mediaObj = arr.getJSONObject(0)
                        }
                        break
                    }
                }
            }

            val meta = mediaObj?.optJSONObject("media")?.optJSONObject("metadata")
            val title = meta?.optString("title").orEmpty()
            val subtitle = meta?.optString("subtitle").orEmpty()
                .ifEmpty { meta?.optString("artist").orEmpty() }
                .ifEmpty { meta?.optString("seriesTitle").orEmpty() }

            CastMediaState(
                available = true,
                isCasting = true,
                appName = appName,
                transportId = transportId,
                mediaSessionId = mediaObj?.optInt("mediaSessionId", 0) ?: 0,
                title = title,
                subtitle = subtitle,
                playerState = mediaObj?.optString("playerState").orEmpty(),
                currentTime = mediaObj?.optDouble("currentTime", 0.0) ?: 0.0,
                duration = mediaObj?.optJSONObject("media")?.optDouble("duration", 0.0) ?: 0.0,
                volumeLevel = volLevel,
                volumeMuted = volMuted,
                updatedAtMs = System.currentTimeMillis(),
            )
        }
    }.getOrDefault(CastMediaState(available = false))

    fun sendMediaCommand(host: String, transportId: String, mediaSessionId: Int, type: String, currentTime: Double? = null): Result<Unit> = runCatching {
        withSocket(host) { sock, _ ->
            val out = sock.outputStream
            out.write(encodeCastMessage("sender-0", transportId, NS_CONN, """{"type":"CONNECT"}"""))
            val body = JSONObject().apply {
                put("type", type)
                put("mediaSessionId", mediaSessionId)
                put("requestId", reqId.getAndIncrement())
                if (currentTime != null) put("currentTime", currentTime)
            }
            out.write(encodeCastMessage("sender-0", transportId, NS_MEDIA, body.toString()))
            out.flush()
        }
    }

    fun setVolume(host: String, level: Float? = null, muted: Boolean? = null): Result<Unit> = runCatching {
        withSocket(host) { sock, _ ->
            val out = sock.outputStream
            out.write(encodeCastMessage("sender-0", "receiver-0", NS_CONN, """{"type":"CONNECT"}"""))
            val vol = JSONObject().apply {
                if (level != null) put("level", level.coerceIn(0f, 1f).toDouble())
                if (muted != null) put("muted", muted)
            }
            val body = JSONObject().apply {
                put("type", "SET_VOLUME")
                put("volume", vol)
                put("requestId", reqId.getAndIncrement())
            }
            out.write(encodeCastMessage("sender-0", "receiver-0", NS_RECEIVER, body.toString()))
            out.flush()
        }
    }
}
