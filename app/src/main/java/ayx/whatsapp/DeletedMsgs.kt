package ayx.whatsapp

import android.content.Context
import org.json.JSONObject

/**
 * Local store of messages the user deleted (v288 ANTI-DELETE).
 *
 * The gateway REMOVES a deleted message from its store entirely, so the chat
 * would just lose the bubble. But the user ordered (2026-11-16 02:27 IST)
 * that a message is NEVER deleted from AyX WhatsApp — it always shows, with
 * its text/media, whether the sender deleted it or the user deleted it.
 * So when a delete is tapped, the FULL message content (text, media type /
 * name / thumb, sender, quote) is saved here first, and ChatDetail
 * re-injects the saved message at its position instead of a
 * "This message was deleted" placeholder.
 *
 * Old (pre-v288) entries were "<id>|<fromMe>|<ts>" with no content — those
 * can't be restored, so they are skipped (the bubble just disappears).
 * Survives app restarts via SharedPreferences. Keyed per chat jid.
 */
object DeletedMsgs {
    private const val PREF = "ayx_deleted_msgs"
    private val memCache = java.util.concurrent.ConcurrentHashMap<String, List<GatewayClient.Msg>>()

    private fun prefs(ctx: Context) =
        ctx.getSharedPreferences(PREF, Context.MODE_PRIVATE)

    fun markDeleted(ctx: Context, chat: String, m: GatewayClient.Msg) {
        val id = m.id ?: return
        val p = prefs(ctx)
        val cur = p.getStringSet(chat, emptySet())?.toMutableSet() ?: mutableSetOf()
        // one entry per id — replace any older entry for the same id
        cur.removeAll { e ->
            try { JSONObject(e).optString("id") == id } catch (_: Exception) { e.substringBefore("|") == id }
        }
        val o = JSONObject().apply {
            put("id", id)
            put("fromMe", m.fromMe)
            put("ts", m.ts)
            put("text", m.text)
            put("name", m.name)
            put("mediaType", m.mediaType ?: "")
            put("mediaName", m.mediaName ?: "")
            put("thumb", m.thumb ?: "")
            put("sender", m.sender ?: "")
            put("quotedText", m.quotedText ?: "")
        }
        cur.add(o.toString())
        p.edit().putStringSet(chat, cur).apply()
        memCache.remove(chat)
    }

    /** Permanently forget a user-deleted message so it never resurrects in the chat. */
    fun remove(ctx: Context, chat: String, id: String?, ts: Long = 0L, text: String? = null) {
        val p = prefs(ctx)
        val cur = p.getStringSet(chat, emptySet())?.toMutableSet() ?: return
        val removed = cur.removeAll { e ->
            try {
                val o = JSONObject(e)
                val eid = o.optString("id")
                if (!id.isNullOrBlank()) eid == id
                else (text != null && o.optString("text") == text && kotlin.math.abs(o.optLong("ts", 0L) - ts) < 6000L)
            } catch (_: Exception) {
                !id.isNullOrBlank() && e.substringBefore("|") == id
            }
        }
        if (removed) {
            if (cur.isEmpty()) p.edit().remove(chat).apply()
            else p.edit().putStringSet(chat, cur).apply()
            memCache.remove(chat)
        }
    }

    /** Full saved messages (deleted=false) — ready to re-inject into the chat. */
    fun getForChat(ctx: Context, chat: String): List<GatewayClient.Msg> {
        memCache[chat]?.let { return it }
        val set = prefs(ctx).getStringSet(chat, emptySet())
        if (set.isNullOrEmpty()) {
            memCache[chat] = emptyList()
            return emptyList()
        }
        val parsed = set.mapNotNull { e ->
            try {
                val o = JSONObject(e)
                val id = o.optString("id").ifEmpty { return@mapNotNull null }
                GatewayClient.Msg(
                    chat = chat,
                    name = o.optString("name"),
                    fromMe = o.optBoolean("fromMe", false),
                    text = o.optString("text"),
                    ts = o.optLong("ts", 0L),
                    mediaName = o.optString("mediaName").ifEmpty { null },
                    mediaType = o.optString("mediaType").ifEmpty { null },
                    thumb = o.optString("thumb").ifEmpty { null },
                    deleted = false,
                    id = id,
                    sender = o.optString("sender").ifEmpty { null },
                    quotedText = o.optString("quotedText").ifEmpty { null },
                )
            } catch (_: Exception) { null } // old "|"-format or corrupt: content lost, skip
        }
        memCache[chat] = parsed
        return parsed
    }

    fun isAntiDeleted(ctx: Context, chat: String, id: String?): Boolean {
        if (id.isNullOrBlank()) return false
        return getForChat(ctx, chat).any { it.id == id }
    }

    fun clearChat(ctx: Context, chat: String) {
        prefs(ctx).edit().remove(chat).apply()
        memCache.remove(chat)
    }
}
