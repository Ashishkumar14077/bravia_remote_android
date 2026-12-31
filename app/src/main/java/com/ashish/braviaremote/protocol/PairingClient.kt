package com.ashish.braviaremote.protocol

import com.ashish.braviaremote.protocol.ProtoWire.find
import java.net.InetSocketAddress
import java.security.MessageDigest
import java.security.cert.X509Certificate
import javax.net.ssl.SSLSocket

/**
 * Android TV Remote v2 pairing handshake over TLS port 6467.
 */
class PairingClient(private val certManager: CertManager) {

    companion object {
        const val PAIRING_PORT = 6467
        private const val PROTOCOL_VERSION = 2L
        private const val STATUS_OK = 200L
        private const val ENCODING_HEXADECIMAL = 3L
        private const val ROLE_INPUT = 1L

        fun computePairingSecret(
            clientCert: X509Certificate,
            serverCert: X509Certificate,
            rawCode: String
        ): ByteArray {
            val code = rawCode.trim().uppercase().replace(" ", "").replace("-", "")
            require(code.length == 6 && code.all { it in '0'..'9' || it in 'A'..'F' }) {
                "Pairing code must be 6 hex characters (0-9, A-F)"
            }
            val codeBytes = ByteArray(3) { i ->
                code.substring(i * 2, i * 2 + 2).toInt(16).toByte()
            }
            val (cMod, cExp) = CertManager.rsaModExp(clientCert)
            val (sMod, sExp) = CertManager.rsaModExp(serverCert)

            val sha = MessageDigest.getInstance("SHA-256")
            sha.update(cMod)
            sha.update(cExp)
            sha.update(sMod)
            sha.update(sExp)
            sha.update(codeBytes, 1, 2)
            val digest = sha.digest()

            if (digest[0] != codeBytes[0]) {
                val got = "%02X".format(codeBytes[0])
                val expected = "%02X".format(digest[0])
                error("Code mismatch ($got != $expected) — double-check the code on your TV")
            }
            return digest
        }
    }

    private var socket: SSLSocket? = null
    private var serverCert: X509Certificate? = null
    private var clientCert: X509Certificate? = null

    private fun encodingBytes(): ByteArray =
        ProtoWire.Encoder()
            .varint(1, ENCODING_HEXADECIMAL)
            .varint(2, 6L)
            .toByteArray()

    private fun envelope(innerField: Int, inner: ByteArray): ByteArray =
        ProtoWire.Encoder()
            .varint(1, PROTOCOL_VERSION)
            .varint(2, STATUS_OK)
            .message(innerField, inner)
            .toByteArray()

    private fun readAndCheck(sock: SSLSocket, expectedField: Int): List<ProtoWire.Field> {
        val raw = ProtoWire.readFrame(sock.inputStream)
        val fields = ProtoWire.decode(raw)
        val status = fields.find(2)?.varint ?: 0L
        if (status != STATUS_OK) {
            error("TV rejected pairing step (status=$status)")
        }
        if (fields.find(expectedField) == null) {
            error("Unexpected TV pairing response (missing field $expectedField)")
        }
        return fields
    }

    @Synchronized
    fun start(host: String, clientName: String = "BRAVIA Android Remote") {
        cancel()
        val localCert = certManager.ensureClientCertificate()
        val sslFactory = certManager.createSslSocketFactory()
        val sock = sslFactory.createSocket() as SSLSocket
        try {
            CertManager.configureTls(sock)
            sock.soTimeout = 10_000
            sock.connect(InetSocketAddress(host, PAIRING_PORT), 6_000)
            sock.startHandshake()

            val peerCert = sock.session.peerCertificates.firstOrNull() as? X509Certificate
                ?: error("TV did not present an X.509 certificate")

            // 1. PairingRequest (10)
            val req = ProtoWire.Encoder()
                .string(1, "androidtvremote2")
                .string(2, clientName)
                .toByteArray()
            ProtoWire.writeFrame(sock.outputStream, envelope(10, req))
            readAndCheck(sock, 11)

            // 2. PairingOption (20)
            val hexEnc = encodingBytes()
            val opt = ProtoWire.Encoder()
                .message(1, hexEnc)
                .varint(3, ROLE_INPUT)
                .toByteArray()
            ProtoWire.writeFrame(sock.outputStream, envelope(20, opt))
            readAndCheck(sock, 20)

            // 3. PairingConfiguration (30) — TV displays the 6-hex code now
            val cfg = ProtoWire.Encoder()
                .message(1, hexEnc)
                .varint(2, ROLE_INPUT)
                .toByteArray()
            ProtoWire.writeFrame(sock.outputStream, envelope(30, cfg))
            readAndCheck(sock, 31)

            sock.soTimeout = 120_000 // Wait for user to type the TV code
            socket = sock
            serverCert = peerCert
            clientCert = localCert
        } catch (t: Throwable) {
            runCatching { sock.close() }
            throw t
        }
    }

    @Synchronized
    fun submitCode(code: String) {
        val sock = socket ?: error("No active pairing session — tap Pair TV first")
        val sCert = serverCert ?: error("Missing TV certificate")
        val cCert = clientCert ?: error("Missing client certificate")

        val secret = computePairingSecret(cCert, sCert, code)
        try {
            sock.soTimeout = 10_000
            val secretMsg = ProtoWire.Encoder().rawBytes(1, secret).toByteArray()
            ProtoWire.writeFrame(sock.outputStream, envelope(40, secretMsg))
            readAndCheck(sock, 41)
        } finally {
            cancel()
        }
    }

    @Synchronized
    fun cancel() {
        runCatching { socket?.close() }
        socket = null
        serverCert = null
        clientCert = null
    }

    @Synchronized
    fun isActive(): Boolean = socket != null && socket?.isClosed == false
}
