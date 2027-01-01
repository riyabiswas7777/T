package ayx.whatsapp

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.provider.ContactsContract
import androidx.compose.runtime.mutableStateMapOf
import androidx.core.content.ContextCompat

/**
 * Local persistent store of number/jid -> display name.
 * Populated after login from: device phonebook + WhatsApp synced contacts.
 * Used on the home screen to resolve chat names (by full jid OR by number).
 *
 * TWO layers (v161):
 * - [deviceMap] — names from the phone's own address book. A name the
 *   user saved on THIS device always wins: WhatsApp push names must
 *   never overwrite it.
 * - [map] — WhatsApp-side names (push/notify/synced contact names).
 *   Only consulted when the number is NOT saved on the device.
 * The layers live in separate prefs files so neither can clobber the
 * other; [nameFor] resolves SetName alias -> device -> WhatsApp.
 */
object ContactStore {
    // key can be a full jid, a @lid jid, or a pure digit-number. value = display name.
    val map = mutableStateMapOf<String, String>()
    // Same keying as [map], but ONLY device-phonebook names (plus the
    // number->LID associations learned from the phonebook, so a device
    // name still wins when WhatsApp addresses the chat by LID).
    val deviceMap = mutableStateMapOf<String, String>()
    private var prefs: android.content.SharedPreferences? = null
    private var devicePrefs: android.content.SharedPreferences? = null

    /** Phonebook me save hai ya nahi (pushname wala save nahi mana jata). */
    fun isDeviceSaved(jid: String): Boolean {
        if (deviceMap.containsKey(jid)) return true
        val digits = jid.substringBefore("@").substringBefore(":").filter { it.isDigit() }
        return digits.isNotBlank() && deviceMap.containsKey(digits)
    }

    fun init(ctx: Context) {
        if (prefs != null) return
        prefs = ctx.getSharedPreferences("contactstore", Context.MODE_PRIVATE)
        prefs!!.all.forEach { (k, v) -> if (v is String && v.isNotBlank()) map[k] = v }
        devicePrefs = ctx.getSharedPreferences("contactstore_device", Context.MODE_PRIVATE)
        devicePrefs!!.all.forEach { (k, v) -> if (v is String && v.isNotBlank()) deviceMap[k] = v }
    }

    private fun usableWa(raw: String?): String? {
        // "~JioMart" pushname marker saaf — naam hi bache.
        val s = raw?.trim()?.trimStart('~')?.trim() ?: return null
        if (s.isEmpty() || s == "Unknown" || s == "Unknown contact" || s == "Group") return null
        val phoneLike = s.all { it.isDigit() || it == '+' || it == ' ' || it == '-' || it == '(' || it == ')' }
        if (phoneLike && s.count { it.isDigit() } >= 6) return null
        return s
    }

    /** Save under both the raw key and its digit-number form (never index @lid or @g.us IDs as phone digits). */
    fun put(key: String, name: String) {
        val clean = usableWa(name) ?: return
        if (key.isBlank()) return
        val digits = if (!key.endsWith("@lid") && !key.endsWith("@g.us") && !key.endsWith("@broadcast")) {
            key.substringBefore("@").substringBefore(":").filter { it.isDigit() }.takeIf { it.isNotBlank() && it.length <= 13 }
        } else null
        AyxSync.runOnMain {
            val e = prefs?.edit()
            if (map[key] != clean) { map[key] = clean; e?.putString(key, clean) }
            if (digits != null && map[digits] != clean) { map[digits] = clean; e?.putString(digits, clean) }
            e?.apply()
        }
    }

    /** Device-phonebook name — stored in the device layer only, so a
     *  later WhatsApp sync ([put]) can never overwrite it. */
    fun putDevice(key: String, name: String) {
        if (key.isBlank() || name.isBlank()) return
        val digits = if (!key.endsWith("@lid") && !key.endsWith("@g.us") && !key.endsWith("@broadcast")) {
            key.substringBefore("@").substringBefore(":").filter { it.isDigit() }.takeIf { it.isNotBlank() && it.length <= 13 }
        } else null
        AyxSync.runOnMain {
            val e = devicePrefs?.edit()
            if (deviceMap[key] != name) { deviceMap[key] = name; e?.putString(key, name) }
            if (digits != null && deviceMap[digits] != name) { deviceMap[digits] = name; e?.putString(digits, name) }
            e?.apply()
        }
    }

    /**
     * Batch insert: dedupe first, then ONE main-thread snapshot write + ONE
     * prefs editor for the whole batch. The old per-item put() loop queued
     * hundreds of main-thread runnables (each with its own prefs edit/apply)
     * on every poll cycle during history sync — a core cause of the 1-2 min
     * startup lag. Unchanged entries are skipped entirely.
     */
    fun putAll(pairs: List<Pair<String, String>>) {
        if (pairs.isEmpty()) return
        val deduped = LinkedHashMap<String, String>()
        for ((key, name) in pairs) {
            val clean = usableWa(name) ?: continue
            if (key.isBlank()) continue
            deduped[key] = clean
            val digits = if (!key.endsWith("@lid") && !key.endsWith("@g.us") && !key.endsWith("@broadcast")) {
                key.substringBefore("@").substringBefore(":").filter { it.isDigit() }.takeIf { it.isNotBlank() && it.length <= 13 }
            } else null
            if (digits != null) deduped[digits] = clean
        }
        if (deduped.isEmpty()) return
        AyxSync.runOnMain {
            var editor: android.content.SharedPreferences.Editor? = null
            for ((key, clean) in deduped) {
                if (map[key] != clean) {
                    map[key] = clean
                    if (editor == null) editor = prefs?.edit()
                    editor?.putString(key, clean)
                }
            }
            editor?.apply()
        }
    }

    /** Device-layer batch insert — same one-write/one-editor contract as [putAll]. */
    fun putAllDevice(pairs: List<Pair<String, String>>) {
        if (pairs.isEmpty()) return
        val deduped = LinkedHashMap<String, String>()
        for ((key, name) in pairs) {
            if (key.isBlank() || name.isBlank()) continue
            deduped[key] = name
            val digits = if (!key.endsWith("@lid") && !key.endsWith("@g.us") && !key.endsWith("@broadcast")) {
                key.substringBefore("@").substringBefore(":").filter { it.isDigit() }.takeIf { it.isNotBlank() && it.length <= 13 }
            } else null
            if (digits != null) deduped[digits] = name
        }
        if (deduped.isEmpty()) return
        AyxSync.runOnMain {
            var editor: android.content.SharedPreferences.Editor? = null
            for ((key, name) in deduped) {
                if (deviceMap[key] != name) {
                    deviceMap[key] = name
                    if (editor == null) editor = devicePrefs?.edit()
                    editor?.putString(key, name)
                }
            }
            editor?.apply()
        }
    }

    fun remove(jid: String) {
        if (jid.isBlank()) return
        val digits = jid.substringBefore("@").substringBefore(":").filter { it.isDigit() }
        val pe = prefs?.edit()
        val de = devicePrefs?.edit()
        for (k in listOf(jid, digits).filter { it.isNotBlank() }) {
            map.remove(k); pe?.remove(k)
            deviceMap.remove(k); de?.remove(k)
        }
        pe?.apply()
        de?.apply()
    }

    /** Device-layer lookup. Same safety rules as the main map: groups
     *  are never device-matched, and a LID only ever hits an EXACT key
     *  (the number->LID association learned from the phonebook) — a LID
     *  is never fuzzy-matched by digits to a device contact. */
    private fun deviceNameFor(jid: String): String? {
        if (jid.endsWith("@g.us")) return null
        deviceMap[jid]?.let { if (it.isNotBlank()) return it }
        if (jid.endsWith("@lid")) return null
        val num = jid.substringBefore("@").substringBefore(":").filter { it.isDigit() }
        if (num.isBlank()) return null
        deviceMap[num]?.let { if (it.isNotBlank()) return it }
        if (num.length >= 10) {
            val l10 = num.takeLast(10)
            deviceMap.entries.firstOrNull {
                !it.key.endsWith("@lid") && !it.key.endsWith("@g.us") &&
                    (it.key.contains("@") || it.key.length in 10..13) &&
                    it.key.substringBefore("@").filter { c -> c.isDigit() }.takeLast(10) == l10 &&
                    it.value.isNotBlank()
            }?.let { return it.value }
        }
        return null
    }

    /** Ensures phonebook contacts are populated when running headless (e.g. NodeService before UI opens). */
    fun ensureDeviceContactsLoaded(ctx: Context) {
        init(ctx)
        if (deviceMap.isNotEmpty()) return
        if (ContextCompat.checkSelfPermission(ctx, Manifest.permission.READ_CONTACTS) != PackageManager.PERMISSION_GRANTED) return
        runCatching {
            ctx.contentResolver.query(
                ContactsContract.CommonDataKinds.Phone.CONTENT_URI,
                arrayOf(
                    ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME,
                    ContactsContract.CommonDataKinds.Phone.NUMBER,
                ),
                null,
                null,
                null,
            )?.use { cur ->
                val nIdx = cur.getColumnIndex(ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME)
                val pIdx = cur.getColumnIndex(ContactsContract.CommonDataKinds.Phone.NUMBER)
                if (nIdx < 0 || pIdx < 0) return@use
                while (cur.moveToNext()) {
                    val nm = cur.getString(nIdx)?.trim().orEmpty()
                    val rawNum = cur.getString(pIdx)?.trim().orEmpty()
                    var d = rawNum.filter { it.isDigit() }
                    if (d.length == 11 && d.startsWith("0")) d = "91" + d.substring(1)
                    else if (d.length == 10) d = "91$d"
                    if (nm.isNotBlank() && d.length >= 7) putDevice(d, nm)
                }
            }
        }
    }

    /** Resolves (title, optionalGroupSenderPrefix) for notifications using exact UI/ChatList name rules. */
    fun resolveNotificationTitle(
        jid: String,
        rawName: String? = null,
        chatName: String? = null,
        sender: String? = null,
        altJid: String? = null,
    ): Pair<String, String?> {
        if (jid.endsWith("@g.us")) {
            val groupTitle = GroupNameStore.nameFor(jid)?.takeIf { it.isNotBlank() }
                ?: chatName?.trim()?.takeIf { it.isNotBlank() }
                ?: map[jid]?.takeIf { it.isNotBlank() }
                ?: "Group"
            val senderPrefix = sender?.takeIf { it.isNotBlank() }?.let { nameFor(it) } ?: usableWa(rawName)
            return groupTitle to senderPrefix
        }
        val personTitle = nameFor(jid)
            ?: altJid?.takeIf { it.isNotBlank() }?.let { nameFor(it) }
            ?: usableWa(rawName)
            ?: if (jid.endsWith("@lid")) "Unknown contact" else {
                val n = jid.substringBefore("@").filter { it.isDigit() }
                if (n.isNotBlank()) "+$n" else "Unknown"
            }
        return personTitle to null
    }

    /** Look up a name for a chat jid: exact jid, then by number, then by last-10 digits. */
    fun nameFor(jid: String): String? {
        if (jid.endsWith("@g.us")) {
            // GROUP JIDs are not people: never run SetName / digit / fuzzy
            // matching on them — a group id's digits could match a random
            // person's alias and the group row would show that person's
            // name. Group names live in GroupNameStore (exact full-JID key).
            return map[jid]?.takeIf { it.isNotBlank() }
        }
        SetName.get(jid)?.let { return it }   // user-set alias always wins
        // v161: a name saved on THIS device beats the WhatsApp-side name.
        deviceNameFor(jid)?.let { return it }
        usableWa(map[jid])?.let { return it }
        if (jid.endsWith("@lid")) return null   // a LID is not a phone number — never fuzzy-match it to a device contact
        val num = jid.substringBefore("@").substringBefore(":").filter { it.isDigit() }
        if (num.isBlank()) return null
        usableWa(map[num])?.let { return it }
        if (num.length >= 10) {
            val l10 = num.takeLast(10)
            map.entries.firstOrNull {
                !it.key.endsWith("@lid") && !it.key.endsWith("@g.us") &&
                    (it.key.contains("@") || it.key.length in 10..13) &&
                    it.key.substringBefore("@").filter { c -> c.isDigit() }.takeLast(10) == l10 &&
                    usableWa(it.value) != null
            }?.let { return usableWa(it.value) }
        }
        return null
    }
}
