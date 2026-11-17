package ayx.whatsapp

import android.content.Context
import android.util.Log
import org.json.JSONArray
import org.json.JSONObject

/**
 * v290: Multi-account (max 2 WhatsApp accounts) + saved login numbers.
 * v291: DUAL LIVE — both gateways run SIMULTANEOUSLY in separate
 * processes, so BOTH accounts get live messages/notifications.
 *
 * FIXED MAPPING: account 1 = main process :8765, account 2 = :gateway2
 * process :8766. Each account gets its OWN auth dir + data dir + media
 * dir + port, and neither process ever changes role. Switching the
 * ACTIVE account is therefore a UI concern only (GatewayClient re-points
 * at the other, already live, gateway) — it NEVER restarts or kills any
 * process. The v290 restartApp (AlarmManager + killProcess) that killed
 * the whole app on add/switch is DELETED: the user never ordered the app
 * to stop (2026-11-17 00:54 IST), and killing the app on add/switch
 * looked and felt like a crash.
 *
 * Account 1 (the original): authDir "auth", dataDir null (= the historic
 * dirname-of-auth location, so its messages.json/chats.json/lidmap.json
 * stay exactly where they have always been), mediaDir "media".
 * Account 2: authDir "auth2", dataDir "auth2-data", mediaDir "media2".
 *
 * LOGIN NUMBER (Feature 5): ONLY the phone number is saved per account
 * (digits only, no name/photo/about). It comes from the gateway's /me
 * endpoint, LID-decoded via Baileys' LID store. If the LID cannot be
 * resolved, the raw LID digits are saved with numberResolved=false so
 * the UI can flag it — a number is never invented.
 */
object AccountStore {
    private const val TAG = "AccountStore"
    private const val PREFS = "accounts"
    private const val KEY_ACTIVE = "active_id"
    private const val KEY_LIST = "accounts_json"

    const val MAX_ACCOUNTS = 2

    data class Account(
        val id: String,          // "1" or "2"
        val authDir: String,     // "auth" or "auth2"
        val dataDir: String?,    // null = historic default; "auth2-data" for account 2
        val mediaDir: String,    // "media" or "media2"
        val number: String? = null,        // saved phone number, digits only (or raw LID digits)
        val numberResolved: Boolean = false, // true = decoded to a real number; false = raw LID
    )

    private var prefs: android.content.SharedPreferences? = null
    private var cached: MutableList<Account>? = null
    private var activeId: String = "1"

    fun init(ctx: Context) {
        if (prefs != null) return
        prefs = ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        activeId = prefs?.getString(KEY_ACTIVE, "1") ?: "1"
        cached = loadList()
        if (cached.isNullOrEmpty()) {
            cached = mutableListOf(Account("1", "auth", null, "media"))
            saveList()
        }
        // Active id must point at a real account (e.g. after a data clear).
        if (cached!!.none { it.id == activeId }) activeId = cached!![0].id
    }

    private fun loadList(): MutableList<Account> {
        val raw = prefs?.getString(KEY_LIST, null) ?: return mutableListOf()
        return try {
            val arr = JSONArray(raw)
            (0 until arr.length()).mapNotNull { i ->
                val o = arr.getJSONObject(i)
                Account(
                    id = o.optString("id"),
                    authDir = o.optString("authDir"),
                    dataDir = o.optString("dataDir").ifEmpty { null },
                    mediaDir = o.optString("mediaDir", "media"),
                    number = o.optString("number").ifEmpty { null },
                    numberResolved = o.optBoolean("numberResolved", false),
                )
            }.filter { it.id.isNotBlank() && it.authDir.isNotBlank() }.toMutableList()
        } catch (_: Exception) { mutableListOf() }
    }

    private fun saveList() {
        try {
            val arr = JSONArray()
            for (a in cached ?: emptyList()) {
                arr.put(JSONObject().apply {
                    put("id", a.id)
                    put("authDir", a.authDir)
                    put("dataDir", a.dataDir ?: "")
                    put("mediaDir", a.mediaDir)
                    put("number", a.number ?: "")
                    put("numberResolved", a.numberResolved)
                })
            }
            prefs?.edit()?.putString(KEY_LIST, arr.toString())?.putString(KEY_ACTIVE, activeId)?.apply()
        } catch (e: Exception) { Log.w(TAG, "save failed: ${e.message}") }
    }

    fun accounts(): List<Account> = cached?.toList() ?: emptyList()

    fun active(): Account = cached?.firstOrNull { it.id == activeId } ?: Account("1", "auth", null, "media")

    fun activeId(): String = activeId

    fun accountById(id: String): Account? = cached?.firstOrNull { it.id == id }

    /** Create the second account. Returns null when 2 accounts already exist. */
    fun addAccount(): Account? {
        val list = cached ?: return null
        if (list.size >= MAX_ACCOUNTS) return null
        val next = Account("2", "auth2", "auth2-data", "media2")
        list.add(next)
        saveList()
        return next
    }

    /** Switch the active account (persisted). v291: the caller switches
     * the UI in-process (GatewayClient re-points at the other, already
     * live, gateway) — NO process restart is needed or allowed. */
    fun setActive(id: String): Boolean {
        if (cached?.any { it.id == id } != true) return false
        if (id == activeId) return false
        activeId = id
        saveList()
        return true
    }

    /** Save ONLY the phone number for an account (Feature 5). */
    fun setNumber(id: String, number: String, resolved: Boolean) {
        val list = cached ?: return
        val idx = list.indexOfFirst { it.id == id }
        if (idx < 0) return
        val old = list[idx]
        if (old.number == number && old.numberResolved == resolved) return
        list[idx] = old.copy(number = number, numberResolved = resolved)
        saveList()
        Log.i(TAG, "saved number for account $id (resolved=$resolved)")
    }

    fun numberFor(id: String): String? = accountById(id)?.number
}
