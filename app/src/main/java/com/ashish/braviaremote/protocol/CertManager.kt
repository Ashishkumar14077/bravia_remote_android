package com.ashish.braviaremote.protocol

import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.File
import java.math.BigInteger
import java.net.Socket
import java.security.KeyFactory
import java.security.KeyPairGenerator
import java.security.Principal
import java.security.PrivateKey
import java.security.SecureRandom
import java.security.Signature
import java.security.cert.CertificateFactory
import java.security.cert.X509Certificate
import java.security.interfaces.RSAPublicKey
import java.security.spec.PKCS8EncodedKeySpec
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import java.util.TimeZone
import javax.net.ssl.SSLContext
import javax.net.ssl.SSLSocket
import javax.net.ssl.SSLSocketFactory
import javax.net.ssl.TrustManager
import javax.net.ssl.X509ExtendedKeyManager
import javax.net.ssl.X509TrustManager

/**
 * Generates and persists a standard software RSA-2048 keypair + self-signed X.509 v3 certificate
 * using a minimal pure-Kotlin DER encoder (zero external libraries, no AndroidKeyStore TLS quirks).
 */
class CertManager(private val storageDir: File) {
    private val certFile = File(storageDir, "client_cert.der")
    private val keyFile = File(storageDir, "client_key.der")

    @Volatile
    private var cachedCert: X509Certificate? = null

    @Volatile
    private var cachedKey: PrivateKey? = null

    @Synchronized
    private fun loadOrCreate(): Pair<X509Certificate, PrivateKey> {
        val cc = cachedCert
        val ck = cachedKey
        if (cc != null && ck != null) return cc to ck

        if (!storageDir.exists()) storageDir.mkdirs()

        if (certFile.exists() && keyFile.exists()) {
            try {
                val cf = CertificateFactory.getInstance("X.509")
                val cert = cf.generateCertificate(ByteArrayInputStream(certFile.readBytes())) as X509Certificate
                val kf = KeyFactory.getInstance("RSA")
                val key = kf.generatePrivate(PKCS8EncodedKeySpec(keyFile.readBytes()))
                cachedCert = cert
                cachedKey = key
                return cert to key
            } catch (_: Throwable) {
                // Regenerate cleanly if files were corrupted
            }
        }

        val kpg = KeyPairGenerator.getInstance("RSA")
        kpg.initialize(2048, SecureRandom())
        val kp = kpg.generateKeyPair()

        val now = Calendar.getInstance(TimeZone.getTimeZone("UTC"))
        val notBefore = (now.clone() as Calendar).apply { add(Calendar.DAY_OF_YEAR, -1) }.time
        val notAfter = (now.clone() as Calendar).apply { add(Calendar.YEAR, 10) }.time
        val serial = BigInteger(127, SecureRandom()).add(BigInteger.ONE)

        val certDer = buildSelfSignedX509Der(
            commonName = "BraviaRemoteAndroid",
            organization = "atvremote",
            serial = serial,
            notBefore = notBefore,
            notAfter = notAfter,
            publicKeyDer = kp.public.encoded,
            privateKey = kp.private,
        )

        val cf = CertificateFactory.getInstance("X.509")
        val cert = cf.generateCertificate(ByteArrayInputStream(certDer)) as X509Certificate
        cert.verify(cert.publicKey)

        certFile.writeBytes(certDer)
        keyFile.writeBytes(kp.private.encoded)

        cachedCert = cert
        cachedKey = kp.private
        return cert to kp.private
    }

    fun ensureClientCertificate(): X509Certificate = loadOrCreate().first

    fun createSslSocketFactory(): SSLSocketFactory {
        val (cert, key) = loadOrCreate()
        val alias = "client"

        val keyManager = object : X509ExtendedKeyManager() {
            override fun getClientAliases(keyType: String?, issuers: Array<out Principal>?): Array<String> =
                arrayOf(alias)

            override fun chooseClientAlias(
                keyType: Array<out String>?,
                issuers: Array<out Principal>?,
                socket: Socket?
            ): String = alias

            override fun getServerAliases(keyType: String?, issuers: Array<out Principal>?): Array<String>? = null

            override fun chooseServerAlias(
                keyType: String?,
                issuers: Array<out Principal>?,
                socket: Socket?
            ): String? = null

            override fun getCertificateChain(requestedAlias: String?): Array<X509Certificate>? =
                if (requestedAlias == alias) arrayOf(cert) else null

            override fun getPrivateKey(requestedAlias: String?): PrivateKey? =
                if (requestedAlias == alias) key else null
        }

        // Android TV uses a self-signed cert verified by the pairing SHA-256 secret exchange.
        val trustAll = object : X509TrustManager {
            override fun checkClientTrusted(chain: Array<out X509Certificate>?, authType: String?) = Unit
            override fun checkServerTrusted(chain: Array<out X509Certificate>?, authType: String?) = Unit
            override fun getAcceptedIssuers(): Array<X509Certificate> = emptyArray()
        }

        val ctx = SSLContext.getInstance("TLSv1.2")
        ctx.init(arrayOf(keyManager), arrayOf<TrustManager>(trustAll), SecureRandom())
        return ctx.socketFactory
    }

    companion object {
        fun configureTls(sock: SSLSocket) {
            if ("TLSv1.2" in sock.supportedProtocols) {
                sock.enabledProtocols = arrayOf("TLSv1.2")
            }
        }

        /** Unsigned big-endian bytes without BigInteger's leading 0x00 sign byte. */
        fun BigInteger.toUnsignedBytes(): ByteArray {
            val raw = toByteArray()
            return if (raw.size > 1 && raw[0] == 0.toByte()) raw.copyOfRange(1, raw.size) else raw
        }

        fun rsaModExp(cert: X509Certificate): Pair<ByteArray, ByteArray> {
            val pub = cert.publicKey as? RSAPublicKey
                ?: error("Certificate public key is not RSA: ${cert.publicKey.javaClass.name}")
            return pub.modulus.toUnsignedBytes() to pub.publicExponent.toUnsignedBytes()
        }

        // --- Minimal ASN.1 DER builder for X.509 v3 self-signed RSA/SHA-256 certificate ---

        private fun derLength(len: Int): ByteArray {
            if (len < 128) return byteArrayOf(len.toByte())
            val out = ByteArrayOutputStream()
            var n = len
            val bytes = ArrayList<Byte>()
            while (n > 0) {
                bytes.add((n and 0xFF).toByte())
                n = n ushr 8
            }
            out.write(0x80 or bytes.size)
            for (i in bytes.size - 1 downTo 0) out.write(bytes[i].toInt())
            return out.toByteArray()
        }

        private fun derTlv(tag: Int, content: ByteArray): ByteArray {
            val out = ByteArrayOutputStream()
            out.write(tag)
            out.write(derLength(content.size))
            out.write(content)
            return out.toByteArray()
        }

        private fun derConcat(vararg items: ByteArray): ByteArray {
            val out = ByteArrayOutputStream()
            for (item in items) out.write(item)
            return out.toByteArray()
        }

        private fun derSeq(vararg items: ByteArray): ByteArray = derTlv(0x30, derConcat(*items))
        private fun derSet(vararg items: ByteArray): ByteArray = derTlv(0x31, derConcat(*items))
        private fun derInt(v: BigInteger): ByteArray = derTlv(0x02, v.toByteArray())
        private fun derInt(v: Int): ByteArray = derInt(BigInteger.valueOf(v.toLong()))
        private fun derNull(): ByteArray = byteArrayOf(0x05, 0x00)
        private fun derUtf8(s: String): ByteArray = derTlv(0x0C, s.toByteArray(Charsets.UTF_8))
        private fun derOctetString(b: ByteArray): ByteArray = derTlv(0x04, b)
        private fun derBitString(b: ByteArray, unusedBits: Int = 0): ByteArray =
            derTlv(0x03, derConcat(byteArrayOf(unusedBits.toByte()), b))

        private fun derOid(vararg arcs: Int): ByteArray {
            val out = ByteArrayOutputStream()
            out.write(arcs[0] * 40 + arcs[1])
            for (i in 2 until arcs.size) {
                var v = arcs[i]
                val tmp = ArrayList<Int>()
                tmp.add(v and 0x7F)
                v = v ushr 7
                while (v > 0) {
                    tmp.add((v and 0x7F) or 0x80)
                    v = v ushr 7
                }
                for (j in tmp.size - 1 downTo 0) out.write(tmp[j])
            }
            return derTlv(0x06, out.toByteArray())
        }

        private fun derGeneralizedTime(date: Date): ByteArray {
            val fmt = SimpleDateFormat("yyyyMMddHHmmss'Z'", Locale.US).apply {
                timeZone = TimeZone.getTimeZone("UTC")
            }
            return derTlv(0x18, fmt.format(date).toByteArray(Charsets.US_ASCII))
        }

        private fun buildName(cn: String, org: String): ByteArray {
            val orgRdn = derSet(derSeq(derOid(2, 5, 4, 10), derUtf8(org)))
            val cnRdn = derSet(derSeq(derOid(2, 5, 4, 3), derUtf8(cn)))
            return derSeq(orgRdn, cnRdn)
        }

        private fun buildSelfSignedX509Der(
            commonName: String,
            organization: String,
            serial: BigInteger,
            notBefore: Date,
            notAfter: Date,
            publicKeyDer: ByteArray,
            privateKey: PrivateKey,
        ): ByteArray {
            val version = derTlv(0xA0, derInt(2)) // v3
            val sha256WithRsa = derSeq(derOid(1, 2, 840, 113549, 1, 1, 11), derNull())
            val name = buildName(commonName, organization)
            val validity = derSeq(derGeneralizedTime(notBefore), derGeneralizedTime(notAfter))

            // Extensions: BasicConstraints (CA=FALSE, critical), KeyUsage (digitalSignature, keyEncipherment, critical), ExtKeyUsage (clientAuth, serverAuth)
            val extBasic = derSeq(
                derOid(2, 5, 29, 19),
                derTlv(0x01, byteArrayOf(0xFF.toByte())), // BOOLEAN TRUE (critical)
                derOctetString(derSeq())
            )
            // digitalSignature (bit 0) | keyEncipherment (bit 2) -> 0xA0 with 5 unused bits
            val extKeyUsage = derSeq(
                derOid(2, 5, 29, 15),
                derTlv(0x01, byteArrayOf(0xFF.toByte())),
                derOctetString(derBitString(byteArrayOf(0xA0.toByte()), unusedBits = 5))
            )
            val extEku = derSeq(
                derOid(2, 5, 29, 37),
                derOctetString(
                    derSeq(
                        derOid(1, 3, 6, 1, 5, 5, 7, 3, 2), // id-kp-clientAuth
                        derOid(1, 3, 6, 1, 5, 5, 7, 3, 1), // id-kp-serverAuth
                    )
                )
            )
            val extensions = derTlv(0xA3, derSeq(extBasic, extKeyUsage, extEku))

            val tbs = derSeq(
                version,
                derInt(serial),
                sha256WithRsa,
                name,
                validity,
                name,
                publicKeyDer,
                extensions
            )

            val sig = Signature.getInstance("SHA256withRSA").run {
                initSign(privateKey)
                update(tbs)
                sign()
            }

            return derSeq(tbs, sha256WithRsa, derBitString(sig))
        }
    }
}
