package ayx.whatsapp

import android.content.Context
import android.util.Log
import org.json.JSONObject
import java.io.File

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
 */
object WebsiteLoginImport {
    private const val TAG = "WebsiteLoginImport"
    private val NAME_RE = Regex("^[A-Za-z0-9._-]+\\.json$")

    fun writeDirect(ctx: Context, files: JSONObject): Boolean {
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
            val authDir = File(ctx.noBackupFilesDir, AccountStore.active().authDir)
            val tmpDir = File(ctx.noBackupFilesDir, AccountStore.active().authDir + "-import-tmp")
            tmpDir.deleteRecursively()
            tmpDir.mkdirs()
            for (i in 0 until names.length()) {
                val name = names.getString(i)
                File(tmpDir, name).writeText(files.getString(name))
            }
            // Verify tmp creds landed paired before touching live auth.
            val tmpCreds = File(tmpDir, "creds.json")
            val tmpMe = runCatching {
                JSONObject(tmpCreds.readText()).optJSONObject("me")?.optString("id")
            }.getOrNull()
            if (tmpMe.isNullOrBlank()) {
                tmpDir.deleteRecursively()
                return false
            }
            // Purana auth backup rename (delete nahi), fir tmp live.
            if (authDir.exists()) {
                val bak = File(ctx.noBackupFilesDir, AccountStore.active().authDir + "-bak-" + System.currentTimeMillis())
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
            val ok = !liveMe.isNullOrBlank()
            Log.i(TAG, "direct import ok=$ok files=${names.length()}")
            ok
        } catch (e: Exception) {
            Log.w(TAG, "direct import failed: ${e.message}")
            false
        }
    }
}
