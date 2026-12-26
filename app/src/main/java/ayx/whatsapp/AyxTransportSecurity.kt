package ayx.whatsapp

import android.util.Base64
import java.io.File
import java.io.IOException
import java.net.InetAddress
import java.net.Socket
import java.security.MessageDigest
import java.security.SecureRandom
import java.security.cert.Certificate
import javax.crypto.Mac
import javax.crypto.spec.SecretKeySpec
import javax.net.ssl.HttpsURLConnection
import javax.net.ssl.SSLSocket
import javax.net.ssl.SSLSocketFactory

/**
 * Shared defensive transport-security layer for all AyX backend traffic
 * (https://imayx.in and https://api.imayx.in):
 *  - Forces HTTPS, disables redirects (prevents header/token leakage on 30x)
 *  - Enforces strict default hostname verification
 *  - Forces TLS 1.2 / TLS 1.3 only (no SSLv3 / TLS 1.0 / 1.1 downgrade)
 *  - Unified SPKI SHA-256 certificate pinning (fail-closed)
 *  - Replay-resistant, tamper-evident request headers:
 *      X-Ayx-Ts          : epoch ms
 *      X-Ayx-Nonce       : 16-byte CSPRNG hex nonce
 *      X-Ayx-Body-Sha256 : SHA-256 hex digest of request payload
 *      X-Ayx-App-Sig     : APK signing cert SHA-256 (when cached)
 *      X-Ayx-Integrity   : "1" / "0" cached verdict
 *      X-Ayx-Proof       : HMAC-SHA256(token, METHOD\nPATH\nTS\nNONCE\nBODY_SHA256)
 *                          on authenticated requests
 *
 * Backward-compatible: backend routes that do not yet verify X-Ayx-* headers
 * ignore them; once server verification is enabled, tampering/replay fails.
 * Never logs tokens, request bodies, or user identifiers.
 */
object AyxTransportSecurity {
    private const val LEAF_PIN_1 = "240JyWTikJS+GftCUvTs0CVe9zNWlaAeD0Bt8vkHgWA="
    private const val LEAF_PIN_2 = "cxOu4RASNFfS3HV4OMrzRdUzSJdkTEIsCrbKAc7TcrY="
    private const val ISSUER_PIN_1 = "kIdp6NNEd8wsugYyyIYFsi1ylMCED3hZbSR8ZFsa/A4="
    private const val ISSUER_PIN_2 = "mEflZT5enoR1FuXLgYYGqnVEoZvmf9c2bVBpiOjYQ0c="

    private val EMPTY_SHA256 =
        "e3b0c44298fc1c149afbf4c8996fb92427ae41e4649b934ca495991b7852b855"
    private val rng = SecureRandom()

    private val tlsFactory: SSLSocketFactory by lazy {
        Tls12PlusSocketFactory(HttpsURLConnection.getDefaultSSLSocketFactory())
    }

    /** Validates HTTPS scheme before opening any AyX backend connection. */
    fun requireHttpsBase(base: String): Boolean =
        base.startsWith("https://", ignoreCase = true)

    /**
     * Applies TLS 1.2+/1.3 enforcement, strict hostname verification,
     * no-cache, and no-redirect hardening before connect().
     */
    fun harden(conn: HttpsURLConnection) {
        conn.sslSocketFactory = tlsFactory
        conn.hostnameVerifier = HttpsURLConnection.getDefaultHostnameVerifier()
        conn.instanceFollowRedirects = false
        conn.useCaches = false
    }

    /**
     * Unified SPKI SHA-256 certificate pin check. Call immediately after
     * connect() and BEFORE writing any Authorization header or body bytes.
     * Also fails closed if AyxIntegrity explicitly recorded a tampered verdict.
     */
    fun pinOk(conn: HttpsURLConnection): Boolean {
        if (AyxIntegrity.cachedOk() == false) return false
        if (!conn.url.protocol.equals("https", ignoreCase = true)) return false
        return try {
            val certs = conn.serverCertificates
            if (certs.isEmpty()) return false
            val md = MessageDigest.getInstance("SHA-256")
            fun spki(c: Certificate): String =
                Base64.encodeToString(md.digest(c.publicKey.encoded), Base64.NO_WRAP)
            val leaf = spki(certs[0])
            if (leaf == LEAF_PIN_1 || leaf == LEAF_PIN_2) return true
            certs.any {
                val p = spki(it)
                p == ISSUER_PIN_1 || p == ISSUER_PIN_2
            }
        } catch (_: Exception) {
            false
        }
    }

    /**
     * Adds timestamp, nonce, body digest, app signature, cached integrity flag,
     * and (when authenticated) an HMAC-SHA256 request proof header.
     */
    fun signRequest(
        conn: HttpsURLConnection,
        method: String,
        path: String,
        token: String?,
        bodyBytes: ByteArray? = null,
        precomputedBodySha256: String? = null,
    ) {
        val ts = System.currentTimeMillis().toString()
        val nonce = nextNonceHex()
        val bodySha = precomputedBodySha256
            ?: if (bodyBytes == null || bodyBytes.isEmpty()) EMPTY_SHA256 else sha256Hex(bodyBytes)
        val cleanMethod = method.uppercase()
        val cleanPath = path.substringBefore('?')

        conn.setRequestProperty("X-Ayx-Ts", ts)
        conn.setRequestProperty("X-Ayx-Nonce", nonce)
        conn.setRequestProperty("X-Ayx-Body-Sha256", bodySha)
        AyxIntegrity.cachedSignatureSha256Hex()?.let {
            conn.setRequestProperty("X-Ayx-App-Sig", it)
        }
        AyxIntegrity.cachedOk()?.let {
            conn.setRequestProperty("X-Ayx-Integrity", if (it) "1" else "0")
        }
        if (!token.isNullOrBlank()) {
            hmacSha256Base64(token, "$cleanMethod\n$cleanPath\n$ts\n$nonce\n$bodySha")?.let {
                conn.setRequestProperty("X-Ayx-Proof", it)
            }
        }
    }

    /** Ensures integrity hasn't failed before dispatching any backend request. */
    @Throws(IOException::class)
    fun assertIntegrityAllowed() {
        if (AyxIntegrity.cachedOk() == false) {
            throw IOException("integrity check failed")
        }
    }

    fun sha256Hex(bytes: ByteArray): String =
        toHex(MessageDigest.getInstance("SHA-256").digest(bytes))

    fun sha256Hex(file: File): String {
        val md = MessageDigest.getInstance("SHA-256")
        file.inputStream().use { input ->
            val buf = ByteArray(64 * 1024)
            while (true) {
                val n = input.read(buf)
                if (n < 0) break
                md.update(buf, 0, n)
            }
        }
        return toHex(md.digest())
    }

    private fun nextNonceHex(): String {
        val b = ByteArray(16)
        rng.nextBytes(b)
        return toHex(b)
    }

    private fun hmacSha256Base64(secret: String, message: String): String? = try {
        val mac = Mac.getInstance("HmacSHA256")
        mac.init(SecretKeySpec(secret.toByteArray(Charsets.UTF_8), "HmacSHA256"))
        Base64.encodeToString(mac.doFinal(message.toByteArray(Charsets.UTF_8)), Base64.NO_WRAP)
    } catch (_: Exception) {
        null
    }

    private fun toHex(bytes: ByteArray): String {
        val hex = CharArray(bytes.size * 2)
        val digits = "0123456789abcdef"
        for (i in bytes.indices) {
            val v = bytes[i].toInt() and 0xFF
            hex[i * 2] = digits[v ushr 4]
            hex[i * 2 + 1] = digits[v and 0x0F]
        }
        return String(hex)
    }

    private class Tls12PlusSocketFactory(
        private val delegate: SSLSocketFactory,
    ) : SSLSocketFactory() {
        override fun getDefaultCipherSuites(): Array<String> = delegate.defaultCipherSuites
        override fun getSupportedCipherSuites(): Array<String> = delegate.supportedCipherSuites

        override fun createSocket(s: Socket?, host: String?, port: Int, autoClose: Boolean): Socket =
            restrict(delegate.createSocket(s, host, port, autoClose))

        override fun createSocket(host: String?, port: Int): Socket =
            restrict(delegate.createSocket(host, port))

        override fun createSocket(host: String?, port: Int, localHost: InetAddress?, localPort: Int): Socket =
            restrict(delegate.createSocket(host, port, localHost, localPort))

        override fun createSocket(host: InetAddress?, port: Int): Socket =
            restrict(delegate.createSocket(host, port))

        override fun createSocket(
            address: InetAddress?,
            port: Int,
            localAddress: InetAddress?,
            localPort: Int,
        ): Socket = restrict(delegate.createSocket(address, port, localAddress, localPort))

        private fun restrict(socket: Socket): Socket {
            if (socket is SSLSocket) {
                val allowed = socket.supportedProtocols.filter {
                    it == "TLSv1.3" || it == "TLSv1.2"
                }
                if (allowed.isNotEmpty()) {
                    socket.enabledProtocols = allowed.toTypedArray()
                }
            }
            return socket
        }
    }
}
