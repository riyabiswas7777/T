package ayx.whatsapp

import android.content.Context
import java.security.MessageDigest
import javax.crypto.Cipher
import javax.crypto.spec.IvParameterSpec
import javax.crypto.spec.SecretKeySpec

// AyxHere — encrypted store for the download-link auto-reply only.
// Support/social/about/DP all come from backend app_config now.
// Every payload is AES-256/CBC encrypted as HEX, and the decryption seed lives ONLY in the
// obfuscated native C++ vault (libnode_bridge.so) — never as a plaintext string in DEX.
object AyxHere {
    @Volatile private var appCtx: Context? = null

    fun init(ctx: Context) {
        if (appCtx == null) appCtx = ctx.applicationContext
        runCatching { NodeBridge.nativeInit(ctx.applicationContext) }
    }

    private fun seed(): String = runCatching { NodeBridge.nativeVault(appCtx, 1) }.getOrDefault("")
    @Volatile private var cachedKey: ByteArray? = null
    @Volatile private var cachedIv: ByteArray? = null
    private fun keyBytes(): ByteArray {
        cachedKey?.let { return it }
        val s = seed()
        if (s.isEmpty()) return ByteArray(0)
        return MessageDigest.getInstance("SHA-256").digest(s.toByteArray(Charsets.UTF_8)).also { cachedKey = it }
    }
    private fun ivBytes(): ByteArray {
        cachedIv?.let { return it }
        val s = seed()
        if (s.isEmpty()) return ByteArray(0)
        return MessageDigest.getInstance("SHA-256").digest((s + "|iv").toByteArray(Charsets.UTF_8)).copyOf(16).also { cachedIv = it }
    }

    private fun hex(s: String): ByteArray {
        val n = s.length / 2
        val out = ByteArray(n)
        for (i in 0 until n) {
            val hi = Character.digit(s[2 * i], 16)
            val lo = Character.digit(s[2 * i + 1], 16)
            out[i] = ((hi shl 4) or lo).toByte()
        }
        return out
    }

    private fun dec(h: String): String = try {
        val k = keyBytes()
        val v = ivBytes()
        if (k.isEmpty() || v.isEmpty()) "" else {
            val c = Cipher.getInstance("AES/CBC/PKCS5Padding")
            c.init(Cipher.DECRYPT_MODE, SecretKeySpec(k, "AES"), IvParameterSpec(v))
            String(c.doFinal(hex(h)), Charsets.UTF_8)
        }
    } catch (e: Exception) { "" }

    // ---- encrypted payloads (AES-256/CBC/PKCS7, hex) ----
    private const val GH_RELEASES = "b154de45a8825b469d91160f1cf637f99a832b409deb0ea7b392a1bd8c3765846c39cd9138d5b2aed0585efcf255b7d48958b49f191bf96ab05a0d04ddf1f189"
    private const val SHARE_MSG = "99ad93b99032fda8dd9ba2152605c7f7fab737d9ec6faac640b1a4c8537c7879d56b2afa8a80181835d0c3032e89eef3f95e84779705049a6f20539fbc55f4a4644253dd9e8a1937ea7b631bd14a1ad58cb1d895bd6a87b6c1de97ae7b74733d6f7600392ae5bef4c094374df21204fb9b24072a16d5539616696ba6f81f3b81"

    // ---- runtime accessors ----
    val githubReleases: String get() = dec(GH_RELEASES)
    val shareMsg: String get() = dec(SHARE_MSG)
}
