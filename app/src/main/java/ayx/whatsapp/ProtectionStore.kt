package ayx.whatsapp

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import java.security.KeyStore
import java.security.MessageDigest
import javax.crypto.KeyGenerator
import javax.crypto.Mac
import javax.crypto.SecretKey

internal object ProtectionStore {
    private const val STORE = "application_protection"
    private const val ALIAS = "whatsayx.app.passcode.v1"
    private const val VERIFIER = "passcode_verifier"

    private fun prefs(ctx: Context) = ctx.getSharedPreferences(STORE, Context.MODE_PRIVATE)
    fun enabled(ctx: Context) = prefs(ctx).contains(VERIFIER)
    fun biometrics(ctx: Context) = prefs(ctx).getBoolean("biometrics", false)
    fun valid(pin: String) = pin.length == 6 && pin.all { it in '0'..'9' }

    private fun digest(pin: String, create: Boolean): ByteArray {
        val store = KeyStore.getInstance("AndroidKeyStore").apply { load(null) }
        val key = store.getKey(ALIAS, null) as? SecretKey ?: run {
            check(create)
            KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_HMAC_SHA256, "AndroidKeyStore").apply {
                init(KeyGenParameterSpec.Builder(ALIAS, KeyProperties.PURPOSE_SIGN or KeyProperties.PURPOSE_VERIFY)
                    .setDigests(KeyProperties.DIGEST_SHA256).build())
            }.generateKey()
        }
        return Mac.getInstance("HmacSHA256").run { init(key); doFinal(pin.toByteArray(Charsets.US_ASCII)) }
    }

    @Synchronized fun verify(ctx: Context, pin: String) {
        val p = prefs(ctx)
        val now = System.currentTimeMillis()
        val wait = p.getLong("retry_at", 0) - now
        if (wait > 0) throw PinError("Try again in ${(wait + 999) / 1000} seconds")
        val stored = p.getString(VERIFIER, null) ?: throw PinError("App protection is off")
        if (!valid(pin) || !MessageDigest.isEqual(Base64.decode(stored, Base64.NO_WRAP), digest(pin, false))) {
            val attempts = p.getInt("failures", 0) + 1
            val pause = attempts >= 5
            check(p.edit().putInt("failures", if (pause) 0 else attempts)
                .putLong("retry_at", if (pause) now + 30_000 else 0).commit())
            throw PinError(if (pause) "Try again in 30 seconds" else "Incorrect passcode")
        }
        check(p.edit().remove("failures").remove("retry_at").commit())
    }

    // A settings change always authenticates against the currently installed verifier.
    @Synchronized fun setPin(ctx: Context, current: String, newPin: String) {
        val alreadyEnabled = enabled(ctx)
        if (alreadyEnabled) verify(ctx, current)
        if (!valid(newPin)) throw PinError("Enter a 6-digit passcode")
        val verifier = Base64.encodeToString(digest(newPin, !alreadyEnabled), Base64.NO_WRAP)
        check(prefs(ctx).edit().putString(VERIFIER, verifier).commit())
    }

    @Synchronized fun setBiometrics(ctx: Context, current: String, on: Boolean) {
        verify(ctx, current)
        check(prefs(ctx).edit().putBoolean("biometrics", on).commit())
    }

    @Synchronized fun disable(ctx: Context, current: String) {
        verify(ctx, current)
        check(prefs(ctx).edit().clear().commit())
    }

    class PinError(message: String) : Exception(message)
}
