package ayx.whatsapp

import android.content.Context
import android.util.Log
import org.json.JSONObject
import java.io.File

/**
 * Website login claim poll chalte time app/gateway restart BILKUL nahi —
 * restart poll ko maar ke one-time claim kho deta tha. Ye guard process
 * ke andar sab jagah (status poll auto-restart, NodeService bg loop,
 * NodeRestartReceiver relaunch) ek hi sach deta hai. Poll har iteration
 * par guard aage badhata hai, taaki guard pura poll duration cover kare
 * (purana fixed 180s guard 600s poll ke beech me khatam ho jata tha).
 */
object WebLoginGuard {
    @Volatile private var untilMs = 0L

    fun active(): Boolean = System.currentTimeMillis() < untilMs

    /** Guard ko kam se kam [ms] aur aage tak rakho (kabhi peeche nahi). */
    fun hold(ms: Long) {
        val target = System.currentTimeMillis() + ms
        if (target > untilMs) untilMs = target
    }

    fun release() {
        untilMs = 0L
    }
}

/**
 * Website secure-login claim import, app-side direct.
 *
 * Purana flow claim kiye auth files gateway ke /import-auth par bhejta
 * tha. Gateway dead ho (fresh install extraction / node exit) to import
 * fail, aur server claim ek hi baar serve karta hai — login hamesha ke
 * liye kho jata tha, user ko dobara QR scan karna padta tha.
 *
 * Ab files seedha app-private auth dir (noBackupFilesDir/<authDir>) me
 * likhte hain, gateway ke bina. Pehle tmp dir me pura likh + verify,
 * fir purana auth backup rename, fir tmp ko auth dir bana do — aadha
 * import kabhi live nahi hota. Caller iske baad gateway ek baar saaf
 * start karta hai (fresh process), session disk par hai, restart par
 * nahi udta.
 *
 * Claim files import se PEHLE app-private me save hoti hain
 * (saveClaim): import fail ho to files + code dono bache rehte hain aur
 * retry hota hai — code/files sirf import success ke BAAD clear hote
 * hain. Server claim dobara serve kare ya na kare, login nahi khota.
 */
object WebsiteLoginImport {
    private const val TAG = "WebsiteLoginImport"
    private val NAME_RE = Regex("^[A-Za-z0-9._-]+\\.json$")
    private const val CLAIM_FILE = "web-login-claim.json"

    data class SavedClaim(val code: String, val files: JSONObject, val history: JSONObject?)

    /** Claim milte hi files app-private me pakka save karo (import se pehle). */
    fun saveClaim(ctx: Context, code: String, files: JSONObject, history: JSONObject?): Boolean {
        return try {
            val o = JSONObject()
                .put("code", code)
                .put("at", System.currentTimeMillis())
                .put("files", files)
            if (history != null) o.put("history", history)
            val f = File(ctx.noBackupFilesDir, CLAIM_FILE)
            val tmp = File(ctx.noBackupFilesDir, "$CLAIM_FILE.tmp")
            tmp.writeText(o.toString())
            if (tmp.length() <= 0L) {
                tmp.delete()
                return false
            }
            if (!tmp.renameTo(f)) {
                tmp.copyTo(f, overwrite = true)
                tmp.delete()
            }
            f.length() > 0L
        } catch (e: Exception) {
            Log.w(TAG, "saveClaim failed: ${e.message}")
            false
        }
    }

    /** Saved claim sirf wahi code ke liye jo manga gaya hai. */
    fun loadClaim(ctx: Context, code: String): SavedClaim? {
        return try {
            val f = File(ctx.noBackupFilesDir, CLAIM_FILE)
            if (!f.exists() || f.length() <= 0L) return null
            val o = JSONObject(f.readText())
            if (o.optString("code") != code) return null
            val files = o.optJSONObject("files") ?: return null
            SavedClaim(code, files, o.optJSONObject("history"))
        } catch (_: Exception) {
            null
        }
    }

    fun clearClaim(ctx: Context) {
        runCatching { File(ctx.noBackupFilesDir, CLAIM_FILE).delete() }
        runCatching { File(ctx.noBackupFilesDir, "$CLAIM_FILE.tmp").delete() }
    }

    fun writeDirect(ctx: Context, files: JSONObject, accountId: String? = null): Boolean {
        return try {
            val credsRaw = files.optString("creds.json", "")
            if (credsRaw.isBlank()) return false
            val meId = runCatching {
                JSONObject(credsRaw).optJSONObject("me")?.optString("id")
            }.getOrNull()
            if (meId.isNullOrBlank()) return false

            val names = files.names() ?: return false
            var total = 0L
            for (i in 0 until names.length()) {
                val name = names.getString(i)
                val content = files.optString(name, "")
                if (!NAME_RE.matches(name) || content.isEmpty()) return false
                total += content.length
                if (total > 10L * 1024 * 1024) return false
            }

            AccountStore.init(ctx)
            // Sahi account ka auth dir: account 2 active ho to auth2,
            // warna account 1 ka session account 2 ke upar likh jata.
            val account = (accountId?.let { AccountStore.accountById(it) } ?: AccountStore.active())
            val authDir = File(ctx.noBackupFilesDir, account.authDir)
            val tmpDir = File(ctx.noBackupFilesDir, account.authDir + "-import-tmp")
            tmpDir.deleteRecursively()
            tmpDir.mkdirs()
            for (i in 0 until names.length()) {
                val name = names.getString(i)
                File(tmpDir, name).writeText(files.getString(name))
            }
            // Verify tmp pura + paired landed before touching live auth:
            // har file size>0, creds me me.id present.
            val tmpOk = (0 until names.length()).all { i ->
                val f = File(tmpDir, names.getString(i))
                f.exists() && f.length() > 0L
            }
            val tmpMe = runCatching {
                JSONObject(File(tmpDir, "creds.json").readText()).optJSONObject("me")?.optString("id")
            }.getOrNull()
            if (!tmpOk || tmpMe.isNullOrBlank()) {
                tmpDir.deleteRecursively()
                return false
            }
            // Purana auth backup rename (delete nahi), fir tmp live.
            var bak: File? = null
            if (authDir.exists()) {
                bak = File(ctx.noBackupFilesDir, account.authDir + "-bak-" + System.currentTimeMillis())
                if (!authDir.renameTo(bak)) {
                    tmpDir.deleteRecursively()
                    return false
                }
            }
            if (!tmpDir.renameTo(authDir)) {
                // Rename fail: tmp files copy karke bhi session bacha lo.
                authDir.mkdirs()
                tmpDir.listFiles()?.forEach { f ->
                    runCatching { f.copyTo(File(authDir, f.name), overwrite = true) }
                }
                tmpDir.deleteRecursively()
            }
            val liveMe = runCatching {
                JSONObject(File(authDir, "creds.json").readText()).optJSONObject("me")?.optString("id")
            }.getOrNull()
            val ok = !liveMe.isNullOrBlank() && File(authDir, "creds.json").length() > 0L
            if (!ok && bak != null && bak.exists()) {
                // Live verify fail: purana auth wapas rakho, aadha import
                // live mat chhodo. Saved claim se retry phir hoga.
                authDir.deleteRecursively()
                bak.renameTo(authDir)
            }
            Log.i(TAG, "direct import ok=$ok files=${names.length()} account=${account.id}")
            ok
        } catch (e: Exception) {
            Log.w(TAG, "direct import failed: ${e.message}")
            false
        }
    }

    /**
     * Logout success ke baad purana login data saaf: auth backup dirs,
     * import tmp, saved claim, web-login code prefs, saved number aur
     * myJid. Sirf app-private dirs/prefs — bahar kuch nahi chhoota.
     */
    fun cleanupAfterLogout(ctx: Context) {
        try {
            AccountStore.init(ctx)
            val account = AccountStore.active()
            ctx.noBackupFilesDir.listFiles()?.forEach { f ->
                val n = f.name
                if (n.startsWith(account.authDir + "-bak-") ||
                    n == account.authDir + "-import-tmp" ||
                    n == CLAIM_FILE || n == "$CLAIM_FILE.tmp"
                ) {
                    runCatching { f.deleteRecursively() }
                }
            }
            ctx.getSharedPreferences("ayx_web_login", Context.MODE_PRIVATE)
                .edit().clear().apply()
            AccountStore.clearNumber(account.id)
            ctx.getSharedPreferences("ayx_session_meta", Context.MODE_PRIVATE)
                .edit().remove("my_jid_" + account.id).apply()
        } catch (e: Exception) {
            Log.w(TAG, "cleanupAfterLogout failed: ${e.message}")
        }
    }
}
