package ayx.whatsapp

import android.content.Context
import android.util.LruCache
import java.io.File
import org.json.JSONArray
import org.json.JSONObject

/**
 * v297: local chat cache — the chat list + messages persist on disk as
 * JSON files in filesDir (no Room, per the spec), so a cold start renders
 * instantly from the cache instead of re-fetching from the gateway on
 * every launch. The gateway's own disk store (Node chats.json /
 * messages.json) already survives restarts; this is the Kotlin-side
 * copy so the UI does not wait for Node to boot + the first poll.
 *
 * Per-account files (account 1 and 2 have separate gateways + lists):
 *   filesDir/chat-cache/<accountId>/messages.json
 *   filesDir/chat-cache/<accountId>/chats.json
 * The JSON shapes are the gateway's own /messages and /chats shapes,
 * so GatewayClient.parseMsgs / parseChats read them back exactly.
 * Cleared ONLY on logout / unlink / full reset — never on a restart.
 */
object ChatCache {
    private const val DIR = "chat-cache"
    private const val MSGS_FILE = "messages.json"
    private const val CHATS_FILE = "chats.json"
    private const val PER_CHAT_DIR = "per-chat"
    // The cache is for the FIRST frame, not the whole history — caps keep
    // the splash-time read fast even on a slow phone.
    private const val MAX_MSGS = 2000
    private const val MAX_CHATS = 500
    private const val MAX_PER_CHAT_MSGS = 200
    // The poll calls save() every second; write at most once per 10s.
    private const val SAVE_THROTTLE_MS = 15_000L
    @Volatile private var lastSaveMs = 0L
    private val perChatMem = object : LruCache<String, List<GatewayClient.Msg>>(48) {}

    private fun dir(ctx: Context, accountId: String) = File(File(ctx.filesDir, DIR), accountId)
    private fun msgsFile(ctx: Context, accountId: String) = File(dir(ctx, accountId), MSGS_FILE)
    private fun chatsFile(ctx: Context, accountId: String) = File(dir(ctx, accountId), CHATS_FILE)
    private fun perChatFile(ctx: Context, accountId: String, jid: String): File {
        val safe = Integer.toHexString(jid.hashCode()) + "_" + jid.length
        return File(File(dir(ctx, accountId), PER_CHAT_DIR), "$safe.json")
    }

    /** Instant Frame-0 memory peek of cached messages for [jid] (safe on main thread). */
    fun peekChatMemory(accountId: String, jid: String): List<GatewayClient.Msg> =
        synchronized(perChatMem) { perChatMem.get("$accountId:$jid") } ?: emptyList()

    fun putChatMemory(accountId: String, jid: String, msgs: List<GatewayClient.Msg>) {
        if (msgs.isEmpty()) return
        synchronized(perChatMem) {
            perChatMem.put("$accountId:$jid", msgs.take(MAX_PER_CHAT_MSGS))
        }
    }

    fun seedMemoryFromGlobal(accountId: String, messages: List<GatewayClient.Msg>) {
        if (messages.isEmpty()) return
        val grouped = messages.groupBy { it.chat }
        synchronized(perChatMem) {
            for ((jid, list) in grouped) {
                if (jid == "status@broadcast" || list.isEmpty()) continue
                val key = "$accountId:$jid"
                val cur = perChatMem.get(key)
                if (cur == null || list.size > cur.size) {
                    perChatMem.put(key, list.sortedByDescending { it.ts }.take(MAX_PER_CHAT_MSGS))
                }
            }
        }
    }

    /** Background disk load of per-chat cached messages (call from Dispatchers.IO). */
    fun loadChatDisk(ctx: Context, accountId: String, jid: String): List<GatewayClient.Msg> {
        val list = runCatching {
            val f = perChatFile(ctx, accountId, jid)
            if (!f.isFile) return@runCatching emptyList<GatewayClient.Msg>()
            GatewayClient.parseMsgs(JSONObject(f.readText()))
        }.getOrDefault(emptyList())
        if (list.isNotEmpty()) putChatMemory(accountId, jid, list)
        return list
    }

    /** Fire-and-forget persist of per-chat newest messages for instant reopen next launch. */
    fun saveChatDisk(ctx: Context, accountId: String, jid: String, msgs: List<GatewayClient.Msg>) {
        if (msgs.isEmpty()) return
        val slice = msgs.take(MAX_PER_CHAT_MSGS)
        putChatMemory(accountId, jid, slice)
        val appCtx = ctx.applicationContext
        Thread {
            runCatching {
                val f = perChatFile(appCtx, accountId, jid)
                f.parentFile?.let { if (!it.exists()) it.mkdirs() }
                writeAtomically(f, JSONObject().put("items", JSONArray().apply {
                    for (m in slice) put(m.toJson())
                }).toString())
            }
        }.start()
    }

    /** Read the cache (call on a background thread — file IO). Returns
     *  empty lists when there is no cache yet or it is corrupt. */
    fun load(ctx: Context, accountId: String): Pair<List<GatewayClient.Msg>, List<GatewayClient.ChatInfo>> {
        val msgs = runCatching {
            val f = msgsFile(ctx, accountId)
            if (!f.isFile) return@runCatching emptyList<GatewayClient.Msg>()
            GatewayClient.parseMsgs(JSONObject(f.readText()))
        }.getOrDefault(emptyList())
        val chats = runCatching {
            val f = chatsFile(ctx, accountId)
            if (!f.isFile) return@runCatching emptyList<GatewayClient.ChatInfo>()
            val arr = JSONObject(f.readText()).optJSONArray("items")
                ?: return@runCatching emptyList<GatewayClient.ChatInfo>()
            GatewayClient.parseChats(arr)
        }.getOrDefault(emptyList())
        return msgs to chats
    }

    /** Persist the fresh lists. Fire-and-forget on a background thread
     *  (never the main thread); throttled to one write per 10s. Never
     *  overwrites a good cache with an empty fetch — an empty fetch means
     *  the gateway failed, not that the chats vanished. */
    /** v308: next save() ignores the throttle (called from onStop). */
    fun forceNextSave() { lastSaveMs = 0L }

    fun save(ctx: Context, accountId: String, messages: List<GatewayClient.Msg>, chats: List<GatewayClient.ChatInfo>) {
        if (messages.isEmpty() && chats.isEmpty()) return
        val now = System.currentTimeMillis()
        if (now - lastSaveMs < SAVE_THROTTLE_MS) return
        lastSaveMs = now
        val appCtx = ctx.applicationContext
        Thread {
            runCatching {
                val d = dir(appCtx, accountId)
                if (!d.exists()) d.mkdirs()
                writeAtomically(msgsFile(appCtx, accountId), JSONObject().put("items", JSONArray().apply {
                    for (m in messages.take(MAX_MSGS)) put(m.toJson())
                }).toString())
                writeAtomically(chatsFile(appCtx, accountId), JSONObject().put("items", JSONArray().apply {
                    for (c in chats.take(MAX_CHATS)) put(c.toJson())
                }).toString())
            }
        }.start()
    }

    /** Atomic replace: temp file + rename, never a half-written cache. */
    private fun writeAtomically(file: File, text: String) {
        val tmp = File(file.parentFile, file.name + ".tmp")
        tmp.writeText(text)
        if (!tmp.renameTo(file)) {
            runCatching { file.writeText(text) }
        }
    }

    /** Clear the cache (logout / unlink / full reset only — never on a
     *  plain restart). Clears every account's cache. */
    fun clear(ctx: Context) {
        synchronized(perChatMem) { perChatMem.evictAll() }
        ChatPhotos.clear(ctx)
        runCatching { File(ctx.filesDir, DIR).deleteRecursively() }
        lastSaveMs = 0L
    }
}
