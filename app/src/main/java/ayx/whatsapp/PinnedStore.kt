package ayx.whatsapp

import android.content.Context
import android.content.SharedPreferences
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateMapOf
import org.json.JSONArray
import org.json.JSONObject

/**
 * Local persistent store for:
 * 1) Pinned Home chats (strictly capped at 5 chats max, Telegram/WhatsApp style).
 * 2) Pinned messages per chat (unlimited per chat, Telegram style).
 *
 * Stored locally in SharedPreferences so WhatsApp's protocol caps (3 chats /
 * 3 expiring message pins) never truncate user pins across restarts.
 */
object PinnedStore {
    const val MAX_PINNED_CHATS = 5

    enum class PinChatResult { PINNED, UNPINNED, LIMIT_REACHED }

    data class PinnedMsg(
        val msgId: String,
        val text: String,
        val mediaType: String? = null,
        val senderName: String = "",
        val fromMe: Boolean = false,
        val ts: Long = 0L,
        val pinnedAt: Long = 0L,
    )

    // chat jid -> pinned timestamp millis
    val pinnedChats = mutableStateMapOf<String, Long>()
    val chatPinsVersion = mutableIntStateOf(0)

    // chat jid -> list of pinned messages (newest message first)
    private val pinnedMsgs = mutableStateMapOf<String, List<PinnedMsg>>()
    val msgPinsVersion = mutableIntStateOf(0)

    private var prefs: SharedPreferences? = null

    fun init(ctx: Context) {
        if (prefs != null) return
        val p = ctx.applicationContext.getSharedPreferences("ayx_pins", Context.MODE_PRIVATE)
        prefs = p
        loadChats(p)
        loadMessages(p)
    }

    private fun loadChats(p: SharedPreferences) {
        pinnedChats.clear()
        val raw = p.getString("pinned_chats", null) ?: return
        runCatching {
            val arr = JSONArray(raw)
            for (i in 0 until arr.length()) {
                if (pinnedChats.size >= MAX_PINNED_CHATS) break
                val o = arr.optJSONObject(i) ?: continue
                val jid = o.optString("jid").trim()
                val at = o.optLong("at", 0L)
                if (jid.isNotEmpty()) pinnedChats[jid] = at
            }
        }
        chatPinsVersion.intValue++
    }

    private fun saveChats() {
        val p = prefs ?: return
        val arr = JSONArray()
        for ((jid, at) in pinnedChats) {
            arr.put(JSONObject().put("jid", jid).put("at", at))
        }
        p.edit().putString("pinned_chats", arr.toString()).apply()
    }

    private fun loadMessages(p: SharedPreferences) {
        pinnedMsgs.clear()
        val raw = p.getString("pinned_msgs", null) ?: return
        runCatching {
            val root = JSONObject(raw)
            val keys = root.keys()
            while (keys.hasNext()) {
                val chat = keys.next()
                val arr = root.optJSONArray(chat) ?: continue
                val list = ArrayList<PinnedMsg>(arr.length())
                for (i in 0 until arr.length()) {
                    val o = arr.optJSONObject(i) ?: continue
                    val id = o.optString("msgId")
                    if (id.isBlank()) continue
                    list.add(
                        PinnedMsg(
                            msgId = id,
                            text = o.optString("text", ""),
                            mediaType = o.optString("mediaType").ifBlank { null },
                            senderName = o.optString("senderName", ""),
                            fromMe = o.optBoolean("fromMe", false),
                            ts = o.optLong("ts", 0L),
                            pinnedAt = o.optLong("pinnedAt", 0L),
                        ),
                    )
                }
                if (list.isNotEmpty()) {
                    pinnedMsgs[chat] = list.sortedWith(compareByDescending<PinnedMsg> { it.ts }.thenByDescending { it.pinnedAt })
                }
            }
        }
        msgPinsVersion.intValue++
    }

    private fun saveMessages() {
        val p = prefs ?: return
        val root = JSONObject()
        for ((chat, list) in pinnedMsgs) {
            if (list.isEmpty()) continue
            val arr = JSONArray()
            for (item in list) {
                arr.put(
                    JSONObject()
                        .put("msgId", item.msgId)
                        .put("text", item.text)
                        .put("mediaType", item.mediaType ?: "")
                        .put("senderName", item.senderName)
                        .put("fromMe", item.fromMe)
                        .put("ts", item.ts)
                        .put("pinnedAt", item.pinnedAt),
                )
            }
            root.put(chat, arr)
        }
        p.edit().putString("pinned_msgs", root.toString()).apply()
    }

    // ===== Home Chat Pinning (Max 5) =====

    fun isChatPinned(jid: String): Boolean {
        chatPinsVersion.intValue
        return pinnedChats.containsKey(jid)
    }

    fun pinnedAt(jid: String): Long = pinnedChats[jid] ?: 0L

    fun pinnedChatCount(): Int = pinnedChats.size

    fun togglePinChat(jid: String): PinChatResult {
        if (pinnedChats.containsKey(jid)) {
            pinnedChats.remove(jid)
            saveChats()
            chatPinsVersion.intValue++
            return PinChatResult.UNPINNED
        }
        if (pinnedChats.size >= MAX_PINNED_CHATS) {
            return PinChatResult.LIMIT_REACHED
        }
        pinnedChats[jid] = System.currentTimeMillis()
        saveChats()
        chatPinsVersion.intValue++
        return PinChatResult.PINNED
    }

    fun unpinChat(jid: String) {
        if (pinnedChats.remove(jid) != null) {
            saveChats()
            chatPinsVersion.intValue++
        }
    }

    // ===== Chat Message Pinning (Unlimited) =====

    fun stablePinId(m: GatewayClient.Msg): String =
        m.id?.takeIf { it.isNotBlank() } ?: "local:${m.ts}:${m.text.hashCode()}"

    fun pinnedMessages(chat: String): List<PinnedMsg> {
        msgPinsVersion.intValue
        return pinnedMsgs[chat].orEmpty()
    }

    fun isMessagePinned(chat: String, m: GatewayClient.Msg): Boolean {
        msgPinsVersion.intValue
        val id = stablePinId(m)
        return pinnedMsgs[chat]?.any { it.msgId == id } == true
    }

    fun togglePinMessage(chat: String, m: GatewayClient.Msg, senderLabel: String): Boolean {
        val id = stablePinId(m)
        val cur = pinnedMsgs[chat].orEmpty().toMutableList()
        val idx = cur.indexOfFirst { it.msgId == id }
        val added: Boolean
        if (idx >= 0) {
            cur.removeAt(idx)
            added = false
        } else {
            cur.add(
                PinnedMsg(
                    msgId = id,
                    text = m.text.trim(),
                    mediaType = m.mediaType,
                    senderName = if (m.fromMe) "You" else senderLabel.ifBlank { m.name },
                    fromMe = m.fromMe,
                    ts = m.ts,
                    pinnedAt = System.currentTimeMillis(),
                ),
            )
            added = true
        }
        if (cur.isEmpty()) pinnedMsgs.remove(chat)
        else pinnedMsgs[chat] = cur.sortedWith(compareByDescending<PinnedMsg> { it.ts }.thenByDescending { it.pinnedAt })
        saveMessages()
        msgPinsVersion.intValue++
        return added
    }

    fun unpinMessage(chat: String, msgId: String) {
        val cur = pinnedMsgs[chat].orEmpty()
        if (cur.none { it.msgId == msgId }) return
        val next = cur.filterNot { it.msgId == msgId }
        if (next.isEmpty()) pinnedMsgs.remove(chat) else pinnedMsgs[chat] = next
        saveMessages()
        msgPinsVersion.intValue++
    }

    fun unpinAllMessages(chat: String) {
        if (pinnedMsgs.remove(chat) != null) {
            saveMessages()
            msgPinsVersion.intValue++
        }
    }

    fun previewLabel(p: PinnedMsg): String {
        val t = p.text.replace('\n', ' ').trim()
        val mediaPrefix = when (p.mediaType) {
            "image" -> "\uD83D\uDCF7 Photo"
            "video" -> "\uD83C\uDFA5 Video"
            "audio" -> "\uD83C\uDFA4 Voice message"
            "sticker" -> "Sticker"
            null -> ""
            else -> "\uD83D\uDCCE ${p.mediaType}"
        }
        return when {
            t.isNotBlank() && p.mediaType != null && p.mediaType != "sticker" && p.mediaType != "audio" -> Lang.f("%s · %s", mediaPrefix, t)
            t.isNotBlank() -> t
            mediaPrefix.isNotBlank() -> mediaPrefix
            else -> "Message"
        }
    }
}
