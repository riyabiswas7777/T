package ayx.whatsapp

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL

/** Tiny REST client for the on-device node gateways on 127.0.0.1. */
object GatewayClient {
    /**
     * v291: which gateway this client talks to. Fixed per account:
     * account 1 → 8765 (main process), account 2 → 8766 (:gateway2
     * process). Set once at app startup from the active account and
     * again on every in-process account switch — switching never
     * restarts any process, it just re-points this client. All the
     * existing call sites keep working: they use [base], which reads
     * the current port. Cross-port calls (notification polling, inline
     * replies for the other account) use the explicit `*On` variants.
     */
    @Volatile
    var activePort: Int = NodeRuntime.PORT

    fun setGatewayPort(port: Int) { activePort = port }

    fun portForAccount(id: String): Int = if (id == "2") NodeRuntime.PORT2 else NodeRuntime.PORT

    private val base get() = Env.gatewayBase(activePort)

    data class Status(
        val connection: String = "?",
        val registered: Boolean = false,
        val me: String? = null,
        val lastError: String? = null,
        val hasQr: Boolean = false,
        val pairingCode: String? = null,
        val reachable: Boolean = false,
        /** Gateway zinda hai par token mismatch (HTTP 401/403) — reachable=false
         *  rakho taaki status poll recovery chalaye, warna 401 body parse
         *  hoke "reachable, not registered" dikhta tha aur recovery kabhi
         *  chalti hi nahi thi. */
        val authError: Boolean = false,
        /** True when the Baileys session is logged out / expired — user must scan QR again. */
        val needRelogin: Boolean = false,
        /** v304: gateway data revision — increments on every message/chat/receipt change. 0 = the gateway predates dataRev (always fetch). */
        val dataRev: Int = 0,
        val historyRev: Int = 0,
        /** Gateway block list (official WhatsApp se block bhi yahi aata hai).
         *  blockedKnown=false = purana gateway, local list mat chhedo. */
        val blocked: List<String> = emptyList(),
        val blockedKnown: Boolean = false,
        val consecutive408: Int = 0,
        val consecutive403: Int = 0,
        /** WhatsApp ne account rok diya (ban/review): paired session par
         *  baar-baar 403. ONLINE kabhi mat dikhao is state me. */
        val accountRestricted: Boolean = false,
        val ipv4Only: Boolean = false,
        val remoteConfigVer: Int = 0,
        val remoteNote: String? = null,
    )

    data class Rule(val match: String, val reply: String, val mode: String = "contains")
    /** One AI Lyrics translate API config (OpenAI-compatible chat-completions endpoint). List order = failover try order. */
    data class LyricApi(val name: String = "", val url: String = "", val key: String = "", val model: String = "")
    data class Settings(
        val customAi: CustomAiProfile = CustomAiProfile(),
        val alwaysOnline: Boolean = false,
        val autoRead: Boolean = false,
        val autoReplyEnabled: Boolean = false,
        val rules: List<Rule> = emptyList(),
        val aiReplyEnabled: Boolean = false,
        val groupAiEnabled: Boolean = false,
        val aiApiUrl: String = "",
        val aiApiKey: String = "",
        val aiModel: String = "",
        val hideStatusRead: Boolean = true,
        val hideStatusAll: Boolean = true,
        val hideStatusJids: List<String> = emptyList(),
        val oneTickMode: Boolean = false,
        val aiSystemPrompt: String = "",
        val saveMedia: Boolean = true,
        val stayOffline: Boolean = false,
        val oneTickAll: Boolean = true,
        val oneTickJids: List<String> = emptyList(),
        val freezeAll: Boolean = true,
        val freezeJids: List<String> = emptyList(),
        val alwaysOnlineAll: Boolean = true,
        val alwaysOnlineJids: List<String> = emptyList(),
        val aiPresenceFlow: Boolean = false,
        val aiExcludeJids: List<String> = emptyList(),
        val aiReplyVoice: Boolean = false,
        val aiReplyImage: Boolean = false,
        val aiVisionModel: String = "",
        val aiVisionApiUrl: String = "",
        val aiVisionApiKey: String = "",
        val aiVisionModel2: String = "",
        val aiVisionApiUrl2: String = "",
        val aiVisionApiKey2: String = "",
        val aiImageOcr: Boolean = false,
        val aiImageFree: Boolean = true,
        val aiCommandsEnabled: Boolean = true,
        val aiVoiceNoteReply: Boolean = false,
        val aiTtsVoice: String = "Arista-PlayAI",
        val aiSarvamKey: String = "",
        val aiLangMode: String = "auto",
        val aiFullContext: Boolean = true,
        val aiReplyLang: String = "",
        /** AI Lyrics translate APIs (Settings → AI Assistant → AI Lyrics), tried IN ORDER. */
        val aiLyricsApis: List<LyricApi> = emptyList(),
    )
    data class Contact(val jid: String, val name: String, val number: String)
    data class MsgButton(val type: String, val text: String, val url: String? = null, val phone: String? = null, val id: String? = null, val desc: String? = null, val section: String? = null, val params: String? = null)
    data class Msg(val chat: String, val name: String, val fromMe: Boolean, val text: String, val ts: Long,
                   val mediaName: String? = null, val mediaType: String? = null, val thumb: String? = null, val deleted: Boolean = false, val id: String? = null, val reaction: String? = null, val sender: String? = null, val quotedText: String? = null, val quotedId: String? = null, val edited: Boolean = false, val status: Int = 0, val forwarded: Boolean = false,
                   val albumId: String? = null,
                   // Group chats only: the Baileys group subject (group name) from the
                   // gateway. NOTE: `name` on a group message is the SENDER's pushName,
                   // never the group name — use chatName for group titles.
                   val chatName: String? = null,
                   val buttons: List<MsgButton> = emptyList(),
                   val buttonsUsed: Boolean = false)

    /**
     * v306: true when [s] is an opaque encoded payload rather than human
     * text (one long token, encoding characters only, mixed case + digits —
     * real sentences have spaces or punctuation). The gateway filters these
     * out of Msg.text itself (extractText in main.js); this is the app-side
     * backstop for entries already stored/cached by older builds, so a raw
     * blob never renders as a chat preview or notification body — callers
     * fall back to the media placeholder instead.
     */
    fun isOpaqueBlobText(s: String): Boolean {
        val t = s.trim()
        if (t.length < 24) return false
        if (t.any { it.isWhitespace() }) return false
        if (!t.all { it.isLetterOrDigit() || it == '_' || it == '-' || it == '+' || it == '/' || it == '.' || it == '=' }) return false
        return t.any { it.isLowerCase() } && t.any { it.isUpperCase() } && t.any { it.isDigit() }
    }

    suspend fun reconnect(refreshQrOnly: Boolean = false): Boolean = withContext(Dispatchers.IO) {
        try {
            post("/reconnect", JSONObject().put("refreshQrOnly", refreshQrOnly)).optBoolean("ok", false)
        } catch (_: Exception) { false }
    }

    suspend fun setForeground(active: Boolean, port: Int = activePort): Boolean = withContext(Dispatchers.IO) {
        // port named arg: positional teesra arg readTimeoutMs hai —
        // port waha ja raha tha (8765ms timeout, request hamesha
        // activePort par). Account 2 ka foreground pulse kabhi
        // sahi gateway ko gaya hi nahi.
        try { post("/foreground", JSONObject().put("active", active), port = port).optBoolean("ok", false) } catch (_: Exception) { false }
    }

    suspend fun status(): Status = statusOn(activePort)

    /** v291: status of a specific account's gateway (polling loop + recovery). */
    suspend fun statusOn(port: Int): Status = withContext(Dispatchers.IO) {
        try {
            // HTTP status check pehle: 401 (token mismatch) ki error
            // body JSON parse hoke reachable=true ban jati thi, poll
            // gateway ko zinda samajhta tha aur recovery kabhi nahi
            // chalti thi. 401/403 = authError + reachable=false, poll
            // use dead samajh ke fresh-process recovery chalata hai
            // (naya gateway sahi persisted token ke sath uthta hai).
            val c = (URL(Env.gatewayBase(port) + "/status").openConnection() as HttpURLConnection).apply {
                requestMethod = "GET"; connectTimeout = 5000; readTimeout = 15000
                GatewayAuth.token()?.let { setRequestProperty("X-Api-Token", it) }
            }
            val code = c.responseCode
            if (code == 401 || code == 403) {
                runCatching { c.disconnect() }
                return@withContext Status(connection = "auth error", reachable = false, authError = true)
            }
            if (code !in 200..299) {
                runCatching { c.disconnect() }
                return@withContext Status(connection = "starting…", reachable = false)
            }
            val o = readJson(c)
            Status(
                connection = o.optString("connection", "?"),
                registered = o.optBoolean("registered", false),
                me = o.optString("me").ifEmpty { null },
                lastError = if (o.isNull("lastError")) null else o.optString("lastError").ifEmpty { null },
                hasQr = o.optBoolean("hasQr", false),
                pairingCode = o.optString("pairingCode").ifEmpty { null },
                reachable = true,
                needRelogin = o.optBoolean("needRelogin", false),
                dataRev = o.optInt("dataRev", 0),
                historyRev = o.optInt("historyRev", 0),
                blocked = o.optJSONArray("blocked")?.let { arr -> List(arr.length()) { arr.optString(it) } } ?: emptyList(),
                blockedKnown = o.has("blocked"),
                consecutive408 = o.optInt("consecutive408", 0),
                consecutive403 = o.optInt("consecutive403", 0),
                // Purana gateway field nahi bhejta: 403x3 + paired + not-open se derive.
                accountRestricted = o.optBoolean("accountRestricted", false) ||
                    (o.optInt("consecutive403", 0) >= 3 && o.optBoolean("registered", false) &&
                        o.optString("connection", "?") != "open"),
                ipv4Only = o.optBoolean("ipv4Only", false),
                remoteConfigVer = o.optInt("remoteConfigVer", 0),
                remoteNote = if (o.isNull("remoteNote")) null else o.optString("remoteNote").ifBlank { null },
            )
        } catch (e: Exception) {
            Status(connection = "starting…", reachable = false)
        }
    }

    suspend fun qrBytes(): ByteArray? = withContext(Dispatchers.IO) {
        try {
            val c = (URL("$base/qr.png").openConnection() as HttpURLConnection).apply {
                requestMethod = "GET"; connectTimeout = 3000; readTimeout = 8000
                GatewayAuth.token()?.let { setRequestProperty("X-Api-Token", it) }
            }
            if (c.responseCode == 200) c.inputStream.use { it.readBytes() } else null
        } catch (e: Exception) { null }
    }

    // v204: website pairing — optional deviceName is forwarded to the gateway,
    // which sanitizes it and uses it as the linked-device name (browser tuple)
    // for the fresh pairing. Absent/blank -> gateway keeps its default.
    suspend fun pair(number: String, deviceName: String? = null): String = withContext(Dispatchers.IO) {
        val body = JSONObject().put("number", number)
        if (!deviceName.isNullOrBlank()) body.put("deviceName", deviceName)
        val o = post("/pair", body)
        when {
            o.optBoolean("registered", false) -> "registered"
            o.has("code") -> o.getString("code")
            else -> throw RuntimeException(o.optString("error", "unknown error"))
        }
    }

    // Website QR login fallback: claim kiye hue auth files gateway me
    // import karo — purana auth backup hota hai, chats data untouched.
    suspend fun importAuth(files: JSONObject, history: JSONObject? = null): Boolean = withContext(Dispatchers.IO) {
        try {
            val body = JSONObject().put("files", files)
            if (history != null) body.put("history", history)
            post("/import-auth", body, readTimeoutMs = 180000)
                .optBoolean("ok", false)
        } catch (_: Exception) { false }
    }

    suspend fun send(to: String, text: String): Boolean = withContext(Dispatchers.IO) {
        val o = post("/send", JSONObject().put("to", to).put("text", text))
        if (o.optBoolean("ok", false)) true else throw RuntimeException(o.optString("error", "send failed"))
    }

    /** Menu list row / WhatsApp Flow form ka jawab (official interactive response). */
    suspend fun interactiveRespond(body: JSONObject): Boolean = withContext(Dispatchers.IO) {
        if (!body.has("clientMsgId")) body.put("clientMsgId", newClientMsgId())
        val o = post("/interactive/respond", body)
        if (o.optBoolean("ok", false)) true else throw RuntimeException(o.optString("error", "send failed"))
    }

    suspend fun sendToJid(jid: String, text: String): Boolean = withContext(Dispatchers.IO) {
        // Smart AI reminders (Reschedule.kt): natural reminder requests in any
        // outgoing message are consumed here at the delivery layer so the chat
        // composer stays untouched (frozen 2026-10-15). No command prefix.
        if (Reschedule.handleOutgoing(jid, text)) return@withContext true
        sendToJidDirect(jid, text)
    }

    /** Raw send without reminder interception — used by the reminder fire worker. */
    suspend fun sendToJidDirect(jid: String, text: String, clientMsgId: String = ""): Boolean = withContext(Dispatchers.IO) {
        val body = JSONObject().put("jid", jid).put("text", text)
        if (clientMsgId.isNotBlank()) body.put("clientMsgId", clientMsgId)
        val o = post("/sendraw", body)
        if (o.optBoolean("ok", false)) true else throw RuntimeException(o.optString("error", "send failed"))
    }

    /** Serializes queue flushes: two concurrent flushes (3s poll loop +
     * "Retry now" tap) must never send the same queued message twice. The
     * gateway's clientMsgId dedupe is the second guard; this is the first. */
    private val flushMutex = kotlinx.coroutines.sync.Mutex()

    /** One stable id per logical send. Reused across the 3 retry attempts
     * and every later flush, so the gateway can dedupe a retry whose
     * first attempt actually sent (reply lost to a timeout). */
    fun newClientMsgId(): String = java.util.UUID.randomUUID().toString()

    /**
     * Reliable text send.
     *
     * Returns [SendOutcome.Sent] only when the gateway confirmed delivery
     * to the Baileys socket. When the socket / Node is down, the gateway
     * queues server-side and this returns [SendOutcome.Queued] — the
     * caller must NOT show the message as sent. When the session itself is
     * logged out, returns [SendOutcome.NeedRelogin] so the UI can ask for a
     * fresh QR scan instead of queuing forever.
     */
    sealed class SendOutcome {
        data object Sent : SendOutcome()
        data class Queued(val reason: String) : SendOutcome()
        data object NeedRelogin : SendOutcome()
    }

    private fun isLoggedOutError(msg: String): Boolean {
        val m = msg.lowercase()
        return m.contains("logged out") || m.contains("logged_out") || m.contains("401") ||
            m.contains("session expired") || m.contains("not registered")
    }

    suspend fun sendTextReliable(jid: String, text: String, quotedId: String? = null, clientMsgId: String = newClientMsgId()): SendOutcome =
        sendTextReliableOn(activePort, jid, text, quotedId, clientMsgId)

    /** v291: reliable send via a specific account's gateway (inline notification replies for the other account). */
    suspend fun sendTextReliableOn(port: Int, jid: String, text: String, quotedId: String? = null, clientMsgId: String = newClientMsgId()): SendOutcome =
        withContext(Dispatchers.IO) {
            // Client-side burst pacing & duplicate-spam protection (0 ms delay for normal chat).
            AyxAntiBanGuard.paceBeforeSend(jid, text)
            // 3 attempts: 1s, 2s backoff. Covers Node still starting up and
            // short reconnect windows without making the user wait long.
            // All 3 attempts carry the SAME clientMsgId: if attempt 1
            // actually sent but its HTTP reply was lost, the gateway
            // dedupes attempt 2 instead of delivering twice.
            repeat(3) { attempt ->
                try {
                    // 8s read timeout (pehle 20s): hung attempt pura 20s
                    // kha jata tha. Retry safe hai — same clientMsgId par
                    // gateway dedupe karta hai, double kabhi nahi jayega.
                    val o = if (quotedId != null) {
                        post("/sendreply", JSONObject().put("jid", jid).put("text", text).put("quotedId", quotedId).put("clientMsgId", clientMsgId), readTimeoutMs = 8000, port = port)
                    } else {
                        post("/sendraw", JSONObject().put("jid", jid).put("text", text).put("clientMsgId", clientMsgId), readTimeoutMs = 8000, port = port)
                    }
                    // M1: check `queued` BEFORE `ok` — a gateway may return
                    // {ok:true, queued:true} ("not sent, will retry"); treating
                    // that as Sent silently DROPS the message (it was never
                    // sent and never entered the local queue). Queued must
                    // always win so the message lands in SendQueue.
                    if (o.optBoolean("queued", false)) {
                        return@withContext SendOutcome.Queued(o.optString("error", "queued"))
                    }
                    if (o.optBoolean("ok", false)) return@withContext SendOutcome.Sent
                    if (o.optBoolean("needRelogin", false) || isLoggedOutError(o.optString("error", ""))) {
                        return@withContext SendOutcome.NeedRelogin
                    }
                    // Plain failure (e.g. "not connected" without queue flag):
                    // retry once or twice, then hand to the local queue.
                    if (attempt < 2) delay(if (attempt == 0) 1000L else 2000L)
                } catch (e: Exception) {
                    // Node down / connection refused: retry, then queue.
                    if (attempt < 2) delay(if (attempt == 0) 1000L else 2000L)
                    else return@withContext SendOutcome.Queued(e.message ?: "connection unavailable")
                }
            }
            SendOutcome.Queued("connection unavailable — queued")
        }

    /**
     * One flush attempt for every locally queued message. Called when the
     * connection opens again. Returns the queued messages that were
     * delivered, so the caller can drop their optimistic bubbles (the
     * server echo now represents them) instead of showing both.
     * Failures stay queued for the next flush — never silently dropped.
     * Serialized by [flushMutex] so overlapping flushes cannot double-send.
     */
    suspend fun flushSendQueue(ctx: android.content.Context): List<QueuedMessage> = withContext(Dispatchers.IO) {
        flushMutex.lock()
        try {
            val delivered = mutableListOf<QueuedMessage>()
            for (q in SendQueue.all(ctx)) {
                try {
                    // Same stable id on every flush attempt: a flush that
                    // overlaps an in-flight retry dedupes at the gateway.
                    val mid = q.clientMsgId.ifBlank { "legacy-${q.jid}-${q.ts}" }
                    val ok = if (q.quotedId != null) {
                        post("/sendreply", JSONObject().put("jid", q.jid).put("text", q.text).put("quotedId", q.quotedId).put("clientMsgId", mid))
                            .optBoolean("ok", false)
                    } else {
                        sendToJidDirect(q.jid, q.text, mid)
                    }
                    if (ok) {
                        SendQueue.remove(ctx, q)
                        delivered.add(q)
                    }
                } catch (_: Exception) {
                    // Keep queued; a later flush will retry. Never drop
                    // a user message silently.
                }
            }
            delivered
        } finally {
            flushMutex.unlock()
        }
    }

    fun mediaUrl(name: String) = "$base/media/$name"

    /**
     * C2: media send is now async server-side — /sendmedia accepts immediately
     * (large videos no longer time out the HTTP request) and uploads in the
     * background. This polls /sendmedia/status/:id for completion so the UI
     * reports the REAL outcome instead of faking "sent".
     */
    suspend fun sendMedia(jid: String, dataB64: String, type: String, filename: String, caption: String, albumId: String = "", albumCount: Int = 0, viewOnce: Boolean = false): Boolean = withContext(Dispatchers.IO) {
        val body = JSONObject().put("jid", jid).put("type", type).put("data", dataB64).put("filename", filename).put("caption", caption)
        if (viewOnce) body.put("viewOnce", true)
        // Album batch (multi-select send): one shared albumId per batch so
        // the gateway tags every stored item and the chat renders ONE album.
        if (albumId.isNotBlank()) { body.put("albumId", albumId); body.put("albumCount", albumCount) }
        val o = post("/sendmedia", body, readTimeoutMs = 60000)
        if (!o.optBoolean("ok", false)) throw RuntimeException(o.optString("error", "send failed"))
        val uploadId = o.optString("uploadId", "")
        // Fast path: tiny media may already be done.
        // Poll for up to ~5 minutes (large video uploads to WhatsApp servers).
        val deadline = System.currentTimeMillis() + 300_000L
        while (System.currentTimeMillis() < deadline) {
            delay(2000L)
            val st = try { get("/sendmedia/status/$uploadId") } catch (_: Exception) { null } ?: continue
            when (st.optString("state", "")) {
                "done" -> return@withContext true
                "error" -> throw RuntimeException(st.optString("error", "upload failed"))
            }
        }
        throw RuntimeException("upload timed out after 5 min — video may still arrive")
    }

    // Streaming chat-media send (same OOM fix as postStatusStream,
    // 2026-11-12): a long video picked in a chat hit the same
    // readBytes()+Base64 whole-file-in-RAM pattern. Streams the file
    // through a Base64 encoder in 8 KB chunks; peak memory ~16 KB.
    suspend fun sendMediaStream(jid: String, input: java.io.InputStream, type: String, filename: String, caption: String, albumId: String = "", albumCount: Int = 0, viewOnce: Boolean = false, thumbB64: String = "", mediaWidth: Int = 0, mediaHeight: Int = 0, ptt: Boolean = false, seconds: Int = 0, waveformB64: String = ""): Boolean = withContext(Dispatchers.IO) {
        val albumPart = if (albumId.isNotBlank()) {
            ",\"albumId\":" + org.json.JSONObject.quote(albumId) + ",\"albumCount\":" + albumCount
        } else ""
        // App-generated jpeg thumbnail: gateway/Baileys ke paas image
        // library nahi hai, thumbnail wahi se fail hota tha.
        val thumbPart = if (thumbB64.isNotBlank()) {
            ",\"thumb\":" + org.json.JSONObject.quote(thumbB64) +
                ",\"width\":" + mediaWidth + ",\"height\":" + mediaHeight
        } else ""
        val audioPart = buildString {
            if (ptt || type == "ptt") append(",\"ptt\":true")
            if (seconds > 0) append(",\"seconds\":").append(seconds)
            if (waveformB64.isNotBlank()) append(",\"waveform\":").append(org.json.JSONObject.quote(waveformB64))
        }
        val prefix = "{\"jid\":" + org.json.JSONObject.quote(jid) +
            ",\"type\":" + org.json.JSONObject.quote(type) + ",\"data\":\""
        val suffix = "\",\"filename\":" + org.json.JSONObject.quote(filename) +
            ",\"caption\":" + org.json.JSONObject.quote(caption) + albumPart + thumbPart + audioPart + "}"
        val qsParts = buildList {
            if (viewOnce) add("viewOnce=1")
            if (ptt || type == "ptt") add("ptt=1")
            if (seconds > 0) add("seconds=$seconds")
        }
        val qs = if (qsParts.isNotEmpty()) "?" + qsParts.joinToString("&") else ""
        val c = (URL("$base/sendmedia$qs").openConnection() as HttpURLConnection).apply {
            requestMethod = "POST"; doOutput = true
            connectTimeout = 3000; readTimeout = 60000
            setChunkedStreamingMode(8192)
            setRequestProperty("Content-Type", "application/json")
            GatewayAuth.token()?.let { setRequestProperty("X-Api-Token", it) }
        }
        c.outputStream.use { rawOut ->
            rawOut.write(prefix.toByteArray(Charsets.UTF_8))
            val noClose = object : java.io.FilterOutputStream(rawOut) {
                override fun close() { flush() }
            }
            val b64 = java.util.Base64.getEncoder().wrap(noClose)
            input.use { it.copyTo(b64, 8192) }
            b64.close()
            rawOut.write(suffix.toByteArray(Charsets.UTF_8))
            rawOut.flush()
        }
        val o = readJson(c)
        if (!o.optBoolean("ok", false)) throw RuntimeException(o.optString("error", "send failed"))
        val uploadId = o.optString("uploadId", "")
        val deadline = System.currentTimeMillis() + 300_000L
        while (System.currentTimeMillis() < deadline) {
            delay(2000L)
            val st = try { get("/sendmedia/status/$uploadId") } catch (_: Exception) { null } ?: continue
            when (st.optString("state", "")) {
                "done" -> return@withContext true
                "error" -> throw RuntimeException(st.optString("error", "upload failed"))
            }
        }
        throw RuntimeException("upload timed out after 5 min — video may still arrive")
    }

    /** REAL sticker send (WhatsApp sticker protocol, WebP animated/static). */
    suspend fun sendSticker(jid: String, webpB64: String, clientMsgId: String = newClientMsgId(), quotedId: String? = null, isAnimated: Boolean = false): String? = withContext(Dispatchers.IO) {
        val body = JSONObject()
            .put("jid", jid)
            .put("data", webpB64)
            .put("clientMsgId", clientMsgId)
            .put("isAnimated", isAnimated)
        if (!quotedId.isNullOrBlank()) body.put("quotedId", quotedId)
        val o = post("/sendsticker", body, readTimeoutMs = 45000)
        if (!o.optBoolean("ok", false)) throw RuntimeException(o.optString("error", "sticker send failed"))
        o.optString("id").ifBlank { null }
    }

    // Legacy server-side TTS removed in favor of on-device Voice Studio (.vv synthesizes WAV locally).

    suspend fun setProfileName(name: String) = withContext(Dispatchers.IO) {
        val o = post("/profile/name", JSONObject().put("name", name))
        if (!o.optBoolean("ok", false)) throw RuntimeException(o.optString("error", "failed"))
    }
    suspend fun setProfileBio(bio: String): Boolean = withContext(Dispatchers.IO) {
        val o = post("/profile/bio", JSONObject().put("bio", bio), readTimeoutMs = 15000)
        if (!o.optBoolean("ok", false)) throw RuntimeException(o.optString("error", "failed"))
        o.optBoolean("synced", true)
    }
    suspend fun setProfilePicture(dataB64: String): Boolean = withContext(Dispatchers.IO) {
        post("/profile/picture", JSONObject().put("data", dataB64)).optBoolean("ok", false)
    }
    suspend fun removeProfilePicture(): Boolean = withContext(Dispatchers.IO) {
        post("/profile/picture/remove", JSONObject()).optBoolean("ok", false)
    }
    suspend fun deleteChat(jid: String): Boolean = withContext(Dispatchers.IO) {
        try { post("/chat/delete", JSONObject().put("jid", jid)).optBoolean("ok", false) }
        catch (ce: kotlinx.coroutines.CancellationException) { throw ce }
        catch (_: Exception) { false }
    }
    suspend fun deleteContact(jid: String): Boolean = withContext(Dispatchers.IO) {
        try { post("/contact/delete", JSONObject().put("jid", jid)).optBoolean("ok", false) }
        catch (ce: kotlinx.coroutines.CancellationException) { throw ce }
        catch (_: Exception) { false }
    }
    suspend fun react(jid: String, id: String, emoji: String, fromMe: Boolean): Boolean = withContext(Dispatchers.IO) {
        try { post("/react", JSONObject().put("jid", jid).put("id", id).put("emoji", emoji).put("fromMe", fromMe)).optBoolean("ok", false) }
        catch (ce: kotlinx.coroutines.CancellationException) { throw ce }
        catch (_: Exception) { false }
    }
    // Message translation is ML Kit on-device now (MessageTranslator, no API
    // key) — the old AI-provider /translate path is removed (2027-01-01).
    // translate/transliterate many lines, preserving count/order (status lyrics). Falls back to input on failure.
    suspend fun translateLines(lines: List<String>, romanize: Boolean, lang: String = "English"): List<String> = withContext(Dispatchers.IO) {
        translateLinesEx(lines, romanize, lang).first
    }
    /** AI Lyrics API configs in failover order. Migrates the old single key (GroqKeyDialog / API configuration) as the first "Groq" entry so nothing is lost. */
    private fun lyricApis(s: Settings): List<LyricApi> {
        // v168: never use a v167 mask ("••••••••…") as a key — it would 401.
        // (The gateway list itself is not redacted, but a mask can land in it
        // via the settings-screen migration of the single key.)
        val list = s.aiLyricsApis.filter { it.url.isNotBlank() && it.key.isNotBlank() && !AiKeyStore.isMask(it.key.trim()) }
        if (list.isNotEmpty()) return list
        // Legacy single-key fallback: since v167, settings.aiApiKey is only a
        // mask, so prefer the real key from the app-side encrypted copy
        // (AiKeyStore); fall back to the settings value only if it is a real
        // (non-mask) key.
        val legacyKey = AiKeyStore.getCached().ifBlank {
            s.aiApiKey.trim().takeUnless { AiKeyStore.isMask(it) } ?: ""
        }
        if (legacyKey.isNotBlank()) return listOf(LyricApi(
            name = "Groq",
            url = s.aiApiUrl.ifBlank { Env.GROQ_CHAT_URL },
            key = legacyKey,
            model = s.aiModel.ifBlank { "openai/gpt-oss-20b" }))
        return emptyList()
    }
    /** Same as [translateLines] but also returns the backend error (null when ok) so the UI can show real states.
     * Tries each configured AI Lyrics API IN ORDER (failover); first success wins. If all fail,
     * the error lists each API with its failure reason.
     * romanize=true is deterministic on the Node side for Devanagari/Gurmukhi (no key needed),
     * so it always attempts once without an override first (Node falls back to its own settings). */
    suspend fun translateLinesEx(lines: List<String>, romanize: Boolean, lang: String = "English"): Pair<List<String>, String?> = withContext(Dispatchers.IO) {
        val settings = runCatching { getSettings() }.getOrNull()
        val apis = settings?.let { lyricApis(it) }.orEmpty()
        // Custom AI active ho tab bhi saved AI Lyrics APIs failover me rahenge:
        // pehle custom wala ek hi attempt tha, uska 429 seedha user ko fail
        // dikhta tha (20 Dec). Ab sab try honge, fail sirf sab fail par.
        val attempts: List<LyricApi?> = when {
            settings?.customAi?.active == true -> listOf(null) + apis
            romanize -> listOf(null) + apis
            else -> apis.ifEmpty { listOf(null) }
        }
        if (attempts.isEmpty()) return@withContext lines to "no AI key"
        val failures = mutableListOf<String>()
        for (api in attempts) {
            // Translate calls hit a real AI API (long lyric lists can take 30s+): generous read timeout
            // + ONE automatic retry on timeout only, PER API. Other errors move to the next API.
            fun attempt(): Pair<List<String>, String?> {
                return try {
                    val arr = JSONArray(); lines.forEach { arr.put(it) }
                    val body = JSONObject().put("lines", arr).put("romanize", romanize).put("lang", lang)
                    if (api != null) body.put("api", JSONObject().put("url", api.url).put("key", api.key).put("model", api.model))
                    val o = post("/translatelines", body, readTimeoutMs = 90000)
                    if (o.optBoolean("ok", false)) {
                        val out = o.optJSONArray("lines") ?: return lines to "bad response"
                        val mapped = (0 until out.length()).map { out.optString(it) }
                        // Copyright lecture / summary wali line translation nahi hai —
                        // aisa jawab fail maano, agla provider try hoga.
                        val refusal = mapped.any { l ->
                            val t = l.lowercase()
                            "copyright" in t || "cannot translate" in t || "can't translate" in t ||
                                "cannot reproduce" in t || "composed by" in t || "sung by" in t
                        }
                        if (refusal) lines to "refusal" else mapped to null
                    } else lines to o.optString("error", "failed").ifBlank { "failed" }
                } catch (e: java.net.SocketTimeoutException) { lines to "timeout" }
                catch (e: Exception) { lines to (e.message ?: "connection error") }
            }
            var r = attempt()
            if (r.second == "timeout") {
                // one automatic retry on transient AI slowness; keep the manual Retry button too
                val second = attempt()
                if (second.second == null) r = second
            }
            if (r.second == null) return@withContext r
            failures.add(r.second!!)
        }
        // User ko saaf chhota English error — model naam / HTTP code kabhi nahi.
        val clean = when {
            failures.any { it.contains("no AI key", ignoreCase = true) } && apis.isEmpty() &&
                settings?.customAi?.active != true -> "no AI key"
            failures.any {
                it.contains("429") || it.contains("rate limit", true) || it.contains("busy", true)
            } -> "The translation service is busy right now. Please try again in a minute."
            else -> "Translation could not be completed. Please try again."
        }
        lines to clean
    }
    data class Song(
        val title: String,
        val artist: String,
        val image: String?,
        val url: String,
        val durationSec: Int = 0,
        val provider: String = "",
        val videoId: String = "",
    )
    // returns synced lyrics as (timeMs, line); falls back to PLAIN (untimed) lyrics with
    // sequential timestamps when the provider has no synced lines; empty if none at all
    // LYRICS LOCK (2026-10-20): do not modify without user approval.
    // Root cause of the recurring "lyrics mismatch": lrclib synced lyrics can belong to a
    // DIFFERENT release of the song (different total length). Their timestamps are on that
    // release's timeline, so they drift progressively against the real audio — no constant
    // offset (trim anchor etc.) can ever fix that. durationSec (the actual track duration from
    // JioSaavn metadata) is passed to the gateway so it picks the same cut, and if the
    // returned lyrics' own duration (lyricsDuration) still differs materially, timestamps are
    // rescaled proportionally onto the real audio's timeline.
    suspend fun getLyrics(title: String, artist: String, durationSec: Int = 0): List<Pair<Long, String>> = withContext(Dispatchers.IO) {
        try {
            val t = java.net.URLEncoder.encode(title, "UTF-8"); val a = java.net.URLEncoder.encode(artist, "UTF-8")
            val o = get("/music/lyrics?title=$t&artist=$a" + if (durationSec > 0) "&duration=$durationSec" else "")
            val synced = o.optString("synced")
            if (synced.isNotBlank()) {
                val rx = Regex("\\[(\\d+):(\\d+)(?:\\.(\\d+))?\\](.*)")
                val parsed = synced.lines().mapNotNull { line ->
                    val m = rx.find(line) ?: return@mapNotNull null
                    val min = m.groupValues[1].toLong(); val sec = m.groupValues[2].toLong()
                    val cs = m.groupValues[3].ifEmpty { "0" }.take(2).padEnd(2, '0').toLong()
                    val ms = min * 60000 + sec * 1000 + cs * 10
                    val text = m.groupValues[4].trim()
                    if (text.isEmpty()) null else ms to text
                }.sortedBy { it.first }
                val lyrDur = o.optInt("lyricsDuration", 0)
                if (durationSec > 0 && lyrDur > 0) {
                    val diffSec = kotlin.math.abs(durationSec - lyrDur)
                    val ratio = durationSec.toDouble() / lyrDur.toDouble()
                    // Only rescale a plausible same-song drift; a wildly different ratio means a
                    // different cut entirely, where stretching would make things worse.
                    // v176 (user-approved 2026-10-24): NO dead zone. The old
                    // `diffSec >= 3` left 1–2s of drift uncorrected (the v166
                    // chimera case); with the gateway's artist+duration gate,
                    // a same-band ratio is a same-song drift, so every
                    // difference is now rescaled. App-pipeline timing error
                    // target: under 1s (poll 80–90ms + 170ms smoothing tween
                    // + 200ms editor lookahead ≈ ±0.1s worst case).
                    if (diffSec > 0 && ratio in 0.85..1.18) {
                        return@withContext parsed.map { (it.first * ratio).toLong() to it.second }
                    }
                }
                return@withContext parsed
            }
            // provider has only plain (untimed) lyrics — spread them sequentially so karaoke still works
            val plain = o.optString("plain")
            if (plain.isNotBlank()) {
                return@withContext plain.lines().map { it.trim() }.filter { it.isNotEmpty() }
                    .mapIndexed { i, line -> (i * 4000L) to line }
            }
            emptyList()
        } catch (e: Exception) { emptyList() }
    }
    @Volatile private var musicSearchQuery: String = ""
    @Volatile private var musicSearchNextPage: Int = 0
    @Volatile private var musicSearchSeenUrls: MutableSet<String> = HashSet()

    /** Gateway music search, page by page — scroll par searchMusicMore(). */
    suspend fun searchMusic(q: String, page: Int = 1, limit: Int = 25): Pair<List<Song>, String> = withContext(Dispatchers.IO) {
        val (songs, err, next) = searchMusicPage(q, page, limit)
        if (page <= 1) {
            musicSearchQuery = q
            musicSearchSeenUrls = HashSet(songs.map { it.url })
        } else songs.forEach { musicSearchSeenUrls.add(it.url) }
        musicSearchNextPage = next
        songs to err
    }

    /** Agli pages, unlimited — duplicate-only page par bhi aage badho. */
    suspend fun searchMusicMore(limit: Int = 25): List<Song> = withContext(Dispatchers.IO) {
        val q = musicSearchQuery; var page = musicSearchNextPage
        if (q.isBlank() || page <= 0) return@withContext emptyList()
        val out = ArrayList<Song>()
        var fetched = 0
        while (page > 0 && fetched < 6 && (out.isEmpty() || fetched < 2)) {
            val (rows, _, next) = searchMusicPage(q, page, limit)
            for (s in rows) if (musicSearchSeenUrls.add(s.url)) out.add(s)
            fetched++
            page = next
        }
        musicSearchNextPage = page
        out
    }

    private fun searchMusicPage(q: String, page: Int, limit: Int): Triple<List<Song>, String, Int> {
        return try {
            val enc = java.net.URLEncoder.encode(q, "UTF-8")
            val c = (URL("$base/music/search?q=$enc&page=$page&limit=$limit").openConnection() as HttpURLConnection).apply { connectTimeout = 4000; readTimeout = 30000; GatewayAuth.token()?.let { setRequestProperty("X-Api-Token", it) } }
            val txt = (if (c.responseCode in 200..299) c.inputStream else c.errorStream)?.bufferedReader()?.use { it.readText() } ?: "{}"
            val obj = JSONObject(txt)
            val arr = obj.optJSONArray("items")
            val songs = if (arr == null) emptyList() else (0 until arr.length()).mapNotNull { i ->
                val o = arr.getJSONObject(i); val url = o.optString("url")
                if (url.isBlank()) null else Song(o.optString("title"), o.optString("artist"), o.optString("image").ifEmpty { null }, url, o.optInt("duration", 0))
            }
            val next = if (obj.optBoolean("hasMore", false)) obj.optInt("nextPage", page + 1) else 0
            Triple(songs, obj.optString("error"), next)
        } catch (e: Exception) { Triple(emptyList(), e.message ?: "connection error", 0) }
    }

    private val _statusUploads = MutableStateFlow<List<StatusUploadInfo>>(emptyList())
    val statusUploads = _statusUploads.asStateFlow()

    private fun trackUploadLocal(entry: StatusUploadInfo) {
        val next = _statusUploads.value.toMutableList()
        val idx = next.indexOfFirst { it.uploadId == entry.uploadId }
        if (idx >= 0) next[idx] = entry else next.add(0, entry)
        if (next.size > 15) next.subList(15, next.size).clear()
        _statusUploads.value = next
    }

    suspend fun syncStatusUploadsFromGateway(): List<StatusUploadInfo> {
        val remote = getStatusUploads()
        if (remote.isEmpty() && _statusUploads.value.isEmpty()) return emptyList()
        val merged = LinkedHashMap<String, StatusUploadInfo>()
        for (r in remote) merged[r.uploadId] = r
        val cutoff = System.currentTimeMillis() - 10 * 60 * 1000L
        for (l in _statusUploads.value) {
            if (!merged.containsKey(l.uploadId) && (l.state == "pending" || l.updatedAt > cutoff)) {
                merged[l.uploadId] = l
            }
        }
        val list = merged.values.sortedByDescending { it.startedAt }.take(15)
        _statusUploads.value = list
        return list
    }

    suspend fun postStatus(type: String, dataB64: String, caption: String, audience: String, jids: List<String>, songTitle: String = "", songArtist: String = ""): Pair<Boolean, String> = withContext(Dispatchers.IO) {
        val localId = "local_${System.currentTimeMillis()}"
        val approxBytes = (dataB64.length * 3L) / 4L
        trackUploadLocal(StatusUploadInfo(localId, type, "pending", "uploading", caption.take(60), approxBytes, jids.size))
        try {
            val arr = org.json.JSONArray(); jids.forEach { arr.put(it) }
            val body = JSONObject().put("type", type).put("data", dataB64).put("caption", caption).put("audience", audience).put("jids", arr).put("songTitle", songTitle).put("songArtist", songArtist).toString()
            val c = (URL("$base/status/post").openConnection() as HttpURLConnection).apply {
                requestMethod = "POST"; doOutput = true; connectTimeout = 15000
                readTimeout = 420000
                setRequestProperty("Content-Type", "application/json")
                GatewayAuth.token()?.let { setRequestProperty("X-Api-Token", it) }
            }
            c.outputStream.use { it.write(body.toByteArray()) }
            val txt = (if (c.responseCode in 200..299) c.inputStream else c.errorStream)?.bufferedReader()?.use { it.readText() } ?: "{}"
            val o = JSONObject(txt)
            if (o.optBoolean("accepted", false) && o.has("uploadId")) {
                val gwId = o.getString("uploadId")
                _statusUploads.value = _statusUploads.value.filterNot { it.uploadId == localId }
                return@withContext awaitUploadStatus(gwId, type, caption.take(60), approxBytes, jids.size)
            }
            val ok = o.optBoolean("ok", false)
            val msg = if (ok) Lang.t("Status uploaded") else (o.optString("error") + " | " + o.optString("diag"))
            trackUploadLocal(StatusUploadInfo(localId, type, if (ok) "done" else "error", if (ok) "done" else "error", caption.take(60), approxBytes, jids.size, error = if (ok) "" else msg, updatedAt = System.currentTimeMillis()))
            ok to msg
        } catch (e: Exception) {
            val msg = e.message ?: "connection error"
            trackUploadLocal(StatusUploadInfo(localId, type, "error", "error", caption.take(60), approxBytes, jids.size, error = msg, updatedAt = System.currentTimeMillis()))
            false to msg
        }
    }

    private suspend fun awaitUploadStatus(uploadId: String, type: String = "image", caption: String = "", approxBytes: Long = 0L, recipients: Int = 0): Pair<Boolean, String> {
        trackUploadLocal(StatusUploadInfo(uploadId, type, "pending", "uploading", caption, approxBytes, recipients, progress = 5))
        repeat(1800) {
            delay(350)
            val st = try { get("/sendmedia/status/$uploadId") } catch (_: Exception) { null } ?: return@repeat
            val curState = st.optString("state")
            val curStage = st.optString("stage", curState)
            val curBytes = st.optLong("bytes", approxBytes).let { if (it > 0L) it else approxBytes }
            val curRec = st.optInt("recipients", recipients).let { if (it > 0) it else recipients }
            val curProgress = st.optInt("progress", 0).coerceIn(0, 100)
            val curSent = st.optLong("sentBytes", 0L).coerceAtLeast(0L)
            trackUploadLocal(
                StatusUploadInfo(
                    uploadId = uploadId,
                    type = type,
                    state = curState.ifBlank { "pending" },
                    stage = curStage.ifBlank { "uploading" },
                    caption = caption,
                    bytes = curBytes,
                    recipients = curRec,
                    id = st.optString("id").ifEmpty { null },
                    error = st.optString("error", ""),
                    updatedAt = System.currentTimeMillis(),
                    progress = curProgress,
                    sentBytes = curSent,
                )
            )
            when (curState) {
                "done" -> return true to "Status uploaded"
                "error" -> return false to st.optString("error").ifBlank { "Status upload failed" }
            }
        }
        trackUploadLocal(StatusUploadInfo(uploadId, type, "error", "error", caption, approxBytes, recipients, error = Lang.t("Status upload timed out"), updatedAt = System.currentTimeMillis()))
        return false to "Status upload timed out"
    }

    // Streaming status upload (OOM fix, 2026-11-12): the old path did
    // `file.readBytes()` + `Base64.encodeToString` + a full JSON string +
    // `body.toByteArray()` — ~4x the file in RAM. A ~96 MB baked video
    // OOMed the 256 MB heap (134 MB single alloc). These stream the file
    // through a Base64 encoder in 8 KB chunks with chunked transfer, so
    // peak memory is ~16 KB no matter how big the video is. The gateway
    // receives the exact same JSON it already expects (express.json
    // limit is 256mb), so NO gateway change is needed.
    suspend fun postStatusFile(type: String, file: java.io.File, caption: String, audience: String, jids: List<String>, songTitle: String = "", songArtist: String = "", thumbB64: String = "", cleanupFile: Boolean = true): Pair<Boolean, String> = withContext(Dispatchers.IO) {
        val localId = "local_${System.currentTimeMillis()}"
        val fileBytes = runCatching { file.length() }.getOrDefault(0L)
        trackUploadLocal(StatusUploadInfo(localId, type, "pending", "uploading", caption.take(60), fileBytes, jids.size))
        try {
            val arr = org.json.JSONArray(); jids.forEach { arr.put(it) }
            val bodyObj = JSONObject()
                .put("type", type)
                .put("filePath", file.absolutePath)
                .put("cleanupFile", cleanupFile)
                .put("caption", caption)
                .put("audience", audience)
                .put("jids", arr)
                .put("songTitle", songTitle)
                .put("songArtist", songArtist)
            if (thumbB64.isNotBlank()) bodyObj.put("thumb", thumbB64)
            val body = bodyObj.toString()
            val c = (URL("$base/status/post").openConnection() as HttpURLConnection).apply {
                requestMethod = "POST"; doOutput = true; connectTimeout = 15000
                readTimeout = 30000
                setRequestProperty("Content-Type", "application/json")
                GatewayAuth.token()?.let { setRequestProperty("X-Api-Token", it) }
            }
            c.outputStream.use { it.write(body.toByteArray(Charsets.UTF_8)) }
            val txt = (if (c.responseCode in 200..299) c.inputStream else c.errorStream)?.bufferedReader()?.use { it.readText() } ?: "{}"
            val o = JSONObject(txt)
            if (o.optBoolean("accepted", false) && o.has("uploadId")) {
                val gwId = o.getString("uploadId")
                _statusUploads.value = _statusUploads.value.filterNot { it.uploadId == localId }
                return@withContext awaitUploadStatus(gwId, type, caption.take(60), fileBytes, jids.size)
            }
            val ok = o.optBoolean("ok", false)
            val msg = if (ok) Lang.t("Status uploaded") else (o.optString("error") + " | " + o.optString("diag"))
            trackUploadLocal(StatusUploadInfo(localId, type, if (ok) "done" else "error", if (ok) "done" else "error", caption.take(60), fileBytes, jids.size, error = if (ok) "" else msg, updatedAt = System.currentTimeMillis()))
            ok to msg
        } catch (e: Exception) {
            val msg = e.message ?: "connection error"
            trackUploadLocal(StatusUploadInfo(localId, type, "error", "error", caption.take(60), fileBytes, jids.size, error = msg, updatedAt = System.currentTimeMillis()))
            false to msg
        }
    }

    suspend fun postStatusBytes(type: String, bytes: ByteArray, caption: String, audience: String, jids: List<String>, songTitle: String = "", songArtist: String = ""): Pair<Boolean, String> =
        postStatus(type, android.util.Base64.encodeToString(bytes, android.util.Base64.NO_WRAP), caption, audience, jids, songTitle, songArtist)

    suspend fun postStatusStream(type: String, input: java.io.InputStream, caption: String, audience: String, jids: List<String>, songTitle: String = "", songArtist: String = ""): Pair<Boolean, String> = withContext(Dispatchers.IO) {
        val localId = "local_${System.currentTimeMillis()}"
        trackUploadLocal(StatusUploadInfo(localId, type, "pending", "uploading", caption.take(60), 0L, jids.size))
        try {
            val arr = org.json.JSONArray(); jids.forEach { arr.put(it) }
            val metaJson = JSONObject()
                .put("type", type)
                .put("caption", caption)
                .put("audience", audience)
                .put("jids", arr)
                .put("songTitle", songTitle)
                .put("songArtist", songArtist)
                .toString()
            val metaB64 = android.util.Base64.encodeToString(metaJson.toByteArray(Charsets.UTF_8), android.util.Base64.NO_WRAP)
            val c = (URL("$base/status/post_raw").openConnection() as HttpURLConnection).apply {
                requestMethod = "POST"; doOutput = true; connectTimeout = 15000
                readTimeout = 600000
                setChunkedStreamingMode(65536)
                setRequestProperty("Content-Type", "application/octet-stream")
                setRequestProperty("X-Status-Meta", metaB64)
                GatewayAuth.token()?.let { setRequestProperty("X-Api-Token", it) }
            }
            var totalCopied = 0L
            c.outputStream.use { rawOut ->
                input.use { src ->
                    val buf = ByteArray(65536)
                    var lastReport = 0L
                    while (true) {
                        val n = src.read(buf)
                        if (n < 0) break
                        rawOut.write(buf, 0, n)
                        totalCopied += n
                        if (totalCopied - lastReport >= 262144L) {
                            lastReport = totalCopied
                            trackUploadLocal(StatusUploadInfo(localId, type, "pending", "uploading", caption.take(60), totalCopied, jids.size, progress = 2))
                        }
                    }
                }
                rawOut.flush()
            }
            val txt = (if (c.responseCode in 200..299) c.inputStream else c.errorStream)?.bufferedReader()?.use { it.readText() } ?: "{}"
            val o = JSONObject(txt)
            if (o.optBoolean("accepted", false) && o.has("uploadId")) {
                val gwId = o.getString("uploadId")
                _statusUploads.value = _statusUploads.value.filterNot { it.uploadId == localId }
                return@withContext awaitUploadStatus(gwId, type, caption.take(60), totalCopied, jids.size)
            }
            val ok = o.optBoolean("ok", false)
            val msg = if (ok) Lang.t("Status uploaded") else (o.optString("error") + " | " + o.optString("diag"))
            trackUploadLocal(StatusUploadInfo(localId, type, if (ok) "done" else "error", if (ok) "done" else "error", caption.take(60), totalCopied, jids.size, error = if (ok) "" else msg, updatedAt = System.currentTimeMillis(), progress = if (ok) 100 else 0, sentBytes = totalCopied))
            ok to msg
        } catch (e: Exception) {
            val msg = e.message ?: "connection error"
            trackUploadLocal(StatusUploadInfo(localId, type, "error", "error", caption.take(60), 0L, jids.size, error = msg, updatedAt = System.currentTimeMillis()))
            false to msg
        }
    }

    // AI voice status: gateway synthesizes the text and posts it as a voice-note status
    suspend fun postVoiceStatus(text: String, audience: String, jids: List<String>): Pair<Boolean, String> = withContext(Dispatchers.IO) {
        val localId = "voice_${System.currentTimeMillis()}"
        trackUploadLocal(StatusUploadInfo(localId, "audio", "pending", "sending", text.take(60), 0L, jids.size))
        try {
            val arr = org.json.JSONArray(); jids.forEach { arr.put(it) }
            val body = JSONObject().put("text", text).put("audience", audience).put("jids", arr).toString()
            val c = (URL("$base/status/voice").openConnection() as HttpURLConnection).apply {
                requestMethod = "POST"; doOutput = true; connectTimeout = 4000; readTimeout = 120000
                setRequestProperty("Content-Type", "application/json")
                GatewayAuth.token()?.let { setRequestProperty("X-Api-Token", it) }
            }
            c.outputStream.use { it.write(body.toByteArray()) }
            val txt = (if (c.responseCode in 200..299) c.inputStream else c.errorStream)?.bufferedReader()?.use { it.readText() } ?: "{}"
            val o = JSONObject(txt)
            val ok = o.optBoolean("ok", false)
            trackUploadLocal(StatusUploadInfo(localId, "audio", if (ok) "done" else "error", if (ok) "done" else "error", text.take(60), 0L, o.optInt("recipients", jids.size), id = o.optString("id").ifEmpty { null }, error = if (ok) "" else o.optString("error"), updatedAt = System.currentTimeMillis()))
            ok to (if (ok) "Status uploaded" else o.optString("error"))
        } catch (e: Exception) {
            val msg = e.message ?: "connection error"
            trackUploadLocal(StatusUploadInfo(localId, "audio", "error", "error", text.take(60), 0L, jids.size, error = msg, updatedAt = System.currentTimeMillis()))
            false to msg
        }
    }

    // Coloured text status (like WhatsApp's text status)
    suspend fun postTextStatus(text: String, bg: String, audience: String, jids: List<String>): Pair<Boolean, String> = withContext(Dispatchers.IO) {
        val localId = "text_${System.currentTimeMillis()}"
        trackUploadLocal(StatusUploadInfo(localId, "text", "pending", "sending", text.take(60), 0L, jids.size))
        try {
            val arr = org.json.JSONArray(); jids.forEach { arr.put(it) }
            val body = JSONObject().put("text", text).put("bg", bg).put("audience", audience).put("jids", arr).toString()
            val c = (URL("$base/status/text").openConnection() as HttpURLConnection).apply {
                requestMethod = "POST"; doOutput = true; connectTimeout = 4000; readTimeout = 60000
                setRequestProperty("Content-Type", "application/json")
                GatewayAuth.token()?.let { setRequestProperty("X-Api-Token", it) }
            }
            c.outputStream.use { it.write(body.toByteArray()) }
            val txt = (if (c.responseCode in 200..299) c.inputStream else c.errorStream)?.bufferedReader()?.use { it.readText() } ?: "{}"
            val o = JSONObject(txt)
            val ok = o.optBoolean("ok", false)
            trackUploadLocal(StatusUploadInfo(localId, "text", if (ok) "done" else "error", if (ok) "done" else "error", text.take(60), 0L, o.optInt("recipients", jids.size), id = o.optString("id").ifEmpty { null }, error = if (ok) "" else o.optString("error"), updatedAt = System.currentTimeMillis()))
            ok to (if (ok) "Status uploaded" else o.optString("error"))
        } catch (e: Exception) {
            val msg = e.message ?: "connection error"
            trackUploadLocal(StatusUploadInfo(localId, "text", "error", "error", text.take(60), 0L, jids.size, error = msg, updatedAt = System.currentTimeMillis()))
            false to msg
        }
    }

    suspend fun onWhatsApp(numbers: List<String>): Map<String, String?> = withContext(Dispatchers.IO) {
        try {
            val arr = org.json.JSONArray(); numbers.forEach { arr.put(it) }
            val body = JSONObject().put("numbers", arr).toString()
            val c = (URL("$base/onwhatsapp").openConnection() as HttpURLConnection).apply {
                requestMethod = "POST"; doOutput = true; connectTimeout = 4000; readTimeout = 120000
                setRequestProperty("Content-Type", "application/json")
                GatewayAuth.token()?.let { setRequestProperty("X-Api-Token", it) }
            }
            c.outputStream.use { it.write(body.toByteArray()) }
            val txt = (if (c.responseCode in 200..299) c.inputStream else c.errorStream)?.bufferedReader()?.use { it.readText() } ?: "{}"
            val items = JSONObject(txt).optJSONArray("items") ?: return@withContext emptyMap()
            val m = HashMap<String, String?>()
            for (i in 0 until items.length()) { val o = items.getJSONObject(i); m[o.optString("number")] = o.optString("lid").ifEmpty { null } }
            m
        } catch (e: Exception) { emptyMap() }
    }

    suspend fun sendReply(jid: String, text: String, quotedId: String): Boolean = withContext(Dispatchers.IO) {
        try { post("/sendreply", JSONObject().put("jid", jid).put("text", text).put("quotedId", quotedId)).optBoolean("ok", false) }
        catch (ce: kotlinx.coroutines.CancellationException) { throw ce }
        catch (_: Exception) { false }
    }

    /** Send a quoted WhatsApp status reply in 1:1 DM (preserves status@broadcast contextInfo even after gateway restart). */
    suspend fun sendStatusReply(
        jid: String,
        statusId: String?,
        text: String,
        statusSender: String = jid,
        statusText: String = "",
        statusMediaType: String? = null,
        clientMsgId: String = newClientMsgId(),
    ): SendOutcome = withContext(Dispatchers.IO) {
        repeat(3) { attempt ->
            try {
                val payload = JSONObject()
                    .put("jid", jid)
                    .put("text", text)
                    .put("quotedId", statusId ?: "")
                    .put("isStatus", true)
                    .put("statusSender", statusSender)
                    .put("statusText", statusText)
                    .put("statusMediaType", statusMediaType ?: "")
                    .put("clientMsgId", clientMsgId)
                val o = post("/status/reply", payload)
                if (o.optBoolean("queued", false)) {
                    return@withContext SendOutcome.Queued(o.optString("error", "queued"))
                }
                if (o.optBoolean("ok", false)) return@withContext SendOutcome.Sent
                if (o.optBoolean("needRelogin", false) || isLoggedOutError(o.optString("error", ""))) {
                    return@withContext SendOutcome.NeedRelogin
                }
                if (attempt < 2) delay(if (attempt == 0) 1000L else 2000L)
            } catch (_: Exception) {
                if (attempt < 2) delay(if (attempt == 0) 1000L else 2000L)
                else return@withContext SendOutcome.Queued("connection unavailable")
            }
        }
        SendOutcome.Queued("connection unavailable — queued")
    }

    suspend fun editMessage(jid: String, id: String, text: String): JSONObject = withContext(Dispatchers.IO) {
        try { post("/editmessage", JSONObject().put("jid", jid).put("id", id).put("text", text)) }
        catch (ce: kotlinx.coroutines.CancellationException) { throw ce }
        catch (e: Exception) { JSONObject().put("ok", false).put("error", e.message ?: "connection error") }
    }

    suspend fun forward(id: String, jids: List<String>): JSONObject = withContext(Dispatchers.IO) {
        try {
            val arr = org.json.JSONArray(); jids.forEach { arr.put(it) }
            post("/forward", JSONObject().put("id", id).put("jids", arr))
        } catch (ce: kotlinx.coroutines.CancellationException) { throw ce }
        catch (e: Exception) { JSONObject().put("ok", false).put("error", e.message ?: "connection error") }
    }

    suspend fun markStatusRead(id: String, sender: String) = withContext(Dispatchers.IO) {
        runCatching { post("/status/read", JSONObject().put("id", id).put("sender", sender)) }
    }

    suspend fun clearCache(): JSONObject = withContext(Dispatchers.IO) {
        try { post("/clearcache", JSONObject()) }
        catch (ce: kotlinx.coroutines.CancellationException) { throw ce }
        catch (e: Exception) { JSONObject().put("ok", false).put("error", e.message ?: "connection error") }
    }
    suspend fun clearData(): JSONObject = withContext(Dispatchers.IO) {
        try { post("/cleardata", JSONObject()) }
        catch (ce: kotlinx.coroutines.CancellationException) { throw ce }
        catch (e: Exception) { JSONObject().put("ok", false).put("error", e.message ?: "connection error") }
    }

    suspend fun deleteMessage(jid: String, id: String?, text: String, ts: Long, forEveryone: Boolean, fromMe: Boolean): Boolean = withContext(Dispatchers.IO) {
        try {
            val o = JSONObject().put("jid", jid).put("forEveryone", forEveryone).put("fromMe", fromMe).put("text", text).put("ts", ts)
            if (id != null) o.put("id", id)
            post("/message/delete", o).optBoolean("ok", false)
        } catch (ce: kotlinx.coroutines.CancellationException) { throw ce }
        catch (_: Exception) { false }
    }
    suspend fun getContacts(): List<Contact> = withContext(Dispatchers.IO) {
        try {
            val out = mutableListOf<Contact>()
            get("/contacts").optJSONArray("items")?.let { a ->
                for (i in 0 until a.length()) { val c = a.getJSONObject(i); out.add(Contact(c.optString("jid"), c.optString("name"), c.optString("number"))) }
            }
            out
        } catch (e: Exception) { emptyList() }
    }
    // v148: no session export/import — the WhatsApp login never leaves the
    // app-private auth dir (see SessionMigration for the one-time cleanup).
    suspend fun blockChat(jid: String, block: Boolean) = withContext(Dispatchers.IO) {
        val o = post("/block", JSONObject().put("jid", jid).put("action", if (block) "block" else "unblock"))
        if (!o.optBoolean("ok", false)) throw RuntimeException(o.optString("error", "failed"))
    }

    suspend fun logout(onlyIfExpired: Boolean = false): Boolean = withContext(Dispatchers.IO) {
        // v197: logout() used to throw (post() connect-timeout) when the
        // gateway was down — exactly the Restoring-screen situation — and
        // all three callers launch it bare (Restoring/Link onReset, Settings
        // onLogout), so the SocketTimeoutException escaped the coroutine
        // uncaught and the crash reporter caught it (02:46 + 11:12
        // tombstones: POST -> getOutputStream, 3000 ms timeout). Logout
        // must never throw: false on any failure, callers already ignore
        // the result and the gateway-side wipe simply does not happen.
        try { post("/logout", JSONObject().put("onlyIfExpired", onlyIfExpired)).optBoolean("ok", false) } catch (e: Exception) { false }
    }

    suspend fun getSettings(): Settings = withContext(Dispatchers.IO) {
        parseSettings(get("/settings"))
    }

    /**
     * True while a settings save is queued waiting for the gateway to
     * come up (extraction/boot after an update). StatusCard shows
     * "Engine starting… · save queued" instead of a dead-looking card.
     */
    private val _saveWaiting = MutableStateFlow(false)
    val saveWaiting = _saveWaiting.asStateFlow()

    /**
     * Post a partial settings patch; returns the updated settings.
     * Gateway still starting (connect refused/timeout — extraction or
     * node boot after an update) → wait and retry for up to ~90 s
     * instead of failing the save with a 5 s toast. Re-applying the
     * same patch is idempotent, so retrying is safe.
     */
    suspend fun patchSettings(patch: JSONObject): Settings = withContext(Dispatchers.IO) {
        val deadline = System.currentTimeMillis() + 90_000
        var response: JSONObject? = null
        while (response == null) {
            try {
                response = post("/settings", patch)
            } catch (e: Exception) {
                val connectFailure = e is java.net.ConnectException ||
                    e is java.net.SocketTimeoutException ||
                    e is java.net.NoRouteToHostException
                if (!connectFailure || System.currentTimeMillis() >= deadline) {
                    _saveWaiting.value = false
                    throw e
                }
                _saveWaiting.value = true
                delay(1500)
            }
        }
        _saveWaiting.value = false
        val resp = response!!
        if (resp.has("error")) throw IllegalArgumentException(resp.optString("error"))
        val updated = parseSettings(resp)
        // v170: THE settings-write choke point — every settings write in
        // the app flows through this one function (the only other
        // /settings POST is setRules, which carries no key/prompt fields).
        // Mirror the whitelisted key/prompt fields app-side (encrypted) so
        // DriveBackup has real values to back up: since v167 the gateway
        // only ever returns masks. mirrorPatch itself ignores blanks and
        // masks; a change offers DriveBackup an auto-sync.
        if (SettingsMirror.mirrorPatch(patch)) DriveBackup.onMirrorUpdated()
        updated
    }

    suspend fun discoverModels(baseUrl: String, key: String): Pair<String, List<String>> = withContext(Dispatchers.IO) {
        val res = post("/ai/models", JSONObject().put("base", baseUrl).put("key", key), 45000)
        if (res.has("error")) throw IllegalArgumentException(res.optString("error"))
        val ids = res.getJSONArray("models")
        res.getString("token") to List(ids.length()) { ids.getString(it) }
    }

    // Called on the reminder worker's IO thread, using only the local gateway credential.
    fun customReminderChat(system: String, user: String): String? {
        val messages = JSONArray().put(JSONObject().put("role", "system").put("content", system))
            .put(JSONObject().put("role", "user").put("content", user))
        return post("/ai/custom/chat", JSONObject().put("messages", messages), 70000)
            .optString("text").takeIf { it.isNotBlank() }
    }

    suspend fun customImageEdit(jpeg: ByteArray, prompt: String): ImgEditResult = withContext(Dispatchers.IO) {
        val body = JSONObject().put("prompt", prompt).put("jpeg", android.util.Base64.encodeToString(jpeg, android.util.Base64.NO_WRAP))
        val res = post("/ai/custom/edit", body, 95000)
        if (res.has("error")) return@withContext ImgEditResult(null, res.optString("error"))
        val bytes = android.util.Base64.decode(res.getString("image"), android.util.Base64.DEFAULT)
        val bmp = MediaTools.decodeDisplayBitmap(bytes, 2048)
        ImgEditResult(bmp, if (bmp == null) "Could not decode the provider image." else null)
    }

    /** Run the Image-AI self-test against a built-in test image (may take a while — tries each provider). */
    suspend fun visionTest(): JSONObject = withContext(Dispatchers.IO) {
        try {
            val c = (URL("$base/visiontest").openConnection() as HttpURLConnection).apply {
                requestMethod = "GET"; connectTimeout = 4000; readTimeout = 90000
                GatewayAuth.token()?.let { setRequestProperty("X-Api-Token", it) }
            }
            readJson(c)
        } catch (e: Exception) {
            JSONObject().put("ok", false).put("error", e.message ?: "test failed")
        }
    }

    // ---- AI Memory ----
    data class MemMsg(val role: String, val content: String, val ts: Long)
    data class MemContact(
        val jid: String, val name: String, val number: String, val lid: String,
        val msgCount: Int, val lastTs: Long, val lang: String, val recent: List<MemMsg>,
    )

    /** Every contact the AI has talked to (newest first) with recent chat logs. */
    suspend fun getAiMemory(): List<MemContact> = withContext(Dispatchers.IO) {
        try {
            val arr = get("/aimemory").optJSONArray("items") ?: return@withContext emptyList()
            (0 until arr.length()).mapNotNull { i ->
                val c = arr.optJSONObject(i) ?: return@mapNotNull null
                val rArr = c.optJSONArray("recent")
                val recent = if (rArr != null) (0 until rArr.length()).mapNotNull { j ->
                    val m = rArr.optJSONObject(j) ?: return@mapNotNull null
                    MemMsg(m.optString("role"), m.optString("content"), m.optLong("ts"))
                } else emptyList()
                MemContact(c.optString("jid"), c.optString("name"), c.optString("number"), c.optString("lid"),
                    c.optInt("msgCount"), c.optLong("lastTs"), c.optString("lang"), recent)
            }
        } catch (e: Exception) { emptyList() }
    }

    /** Clear memory for one contact, or all when jid is blank. */
    suspend fun clearAiMemory(jid: String): Boolean = withContext(Dispatchers.IO) {
        try { post("/aimemory/clear", JSONObject().put("jid", jid)).optBoolean("ok", false) } catch (e: Exception) { false }
    }

    suspend fun setRules(rules: List<Rule>): Settings = withContext(Dispatchers.IO) {
        val arr = JSONArray()
        rules.forEach { arr.put(JSONObject().put("match", it.match).put("reply", it.reply).put("mode", it.mode)) }
        parseSettings(post("/settings", JSONObject().put("autoReplyRules", arr)))
    }

    suspend fun getDeleted(): List<Msg> = withContext(Dispatchers.IO) {
        try { parseMsgs(get("/deleted")) } catch (e: Exception) { emptyList() }
    }

    suspend fun getMessages(): List<Msg> = getMessagesOn(activePort)

    /** v308: poll-safe variants — null means the fetch FAILED (timeout /
     *  gateway busy), never "no data". The poll must keep the last good
     *  list on null; the old emptyList()-on-error wiped the UI and marked
     *  the dataRev as fetched, so live messages never appeared until the
     *  next unrelated change. */
    suspend fun getMessagesOrNull(): List<Msg>? = withContext(Dispatchers.IO) {
        try { parseMsgs(get("/messages", activePort)) } catch (e: Exception) { null }
    }

    suspend fun getChatsOrNull(): List<ChatInfo>? = withContext(Dispatchers.IO) {
        try {
            val arr = get("/chats").optJSONArray("items") ?: return@withContext null
            parseChats(arr)
        } catch (e: Exception) { null }
    }

    /** v308: app came to foreground — make the gateway verify its WhatsApp
     *  socket (iq ping) and reconnect if it died while the process was
     *  frozen in background. Fire-and-forget safe; returns true if open. */
    suspend fun ensureLive(port: Int = activePort): Boolean = withContext(Dispatchers.IO) {
        try {
            val open = post("/ensure-live", JSONObject(), 20000, port).optBoolean("open", false)
            // v308: one diagnostics line in logcat (tag AyxDiag) after every resume probe.
            runCatching { android.util.Log.i("AyxDiag", "port=$port open=$open " + get("/diag", port).toString()) }
            open
        } catch (e: Exception) { false }
    }

    /** v308: gateway diagnostics (connection, ws state, last activity). */
    suspend fun diag(port: Int = activePort): String = withContext(Dispatchers.IO) {
        try { get("/diag", port).toString(2) } catch (e: Exception) { "diag failed: " + (e.message ?: "") }
    }

    /** v291: messages of a specific account's gateway (dual polling). */
    suspend fun getMessagesOn(port: Int): List<Msg> = withContext(Dispatchers.IO) {
        try { parseMsgs(get("/messages", port)) } catch (e: Exception) { emptyList() }
    }

    /** v307: incremental feed for the notification fallback poll — only
     *  entries newer than [since], so a reconciliation pass costs a tiny
     *  payload instead of re-parsing the full 200-message feed. */
    suspend fun getMessagesSinceOn(port: Int, since: Long): List<Msg> = withContext(Dispatchers.IO) {
        try { parseMsgs(get("/messages?since=$since", port)) } catch (e: Exception) { emptyList() }
    }

    /** Poll-safe incremental: null = fetch failed (keep last good list). */
    suspend fun getMessagesSinceOrNull(since: Long): List<Msg>? = withContext(Dispatchers.IO) {
        try { parseMsgs(get("/messages?since=$since", activePort)) } catch (e: Exception) { null }
    }

    /** v307: notification-path profile picture — DISK CACHE ONLY, never
     *  the network. The old poll fetched a missing DP through the gateway
     *  (profilePictureUrl + full image download, 3 retries with backoff)
     *  BEFORE posting, which alone could gate a notification by seconds.
     *  A stale cached DP is fine for a notification icon; a miss simply
     *  posts without one (the chat list keeps DPs fresh on its own path). */
    fun dpCachedBytes(jid: String, port: Int = activePort): ByteArray? = ChatPhotos.read(port, jid)

    /**
     * FULL CHAT LIST (BUG FIX: the app built the chat list ONLY from
     * messages — chats with no recent messages, or whose messages fell out
     * of the gateway's log cap, never appeared, so AyX showed fewer chats
     * than the original WhatsApp). The gateway now returns every chat
     * Baileys knows (1:1 + groups, incl. no-message chats) via /chats.
     */
    data class ChatInfo(
        val jid: String, val name: String, val chatName: String,
        val lastTs: Long, val lastText: String, val lastFromMe: Boolean,
        val lastMediaType: String, val archived: Boolean, val muted: Boolean,
        /** Baileys unreadCount (incoming messages the user hasn't read). */
        val unreadCount: Int = 0,
        /** v8.57: WhatsApp verified business name (business accounts) —
         *  shown when no saved contact name exists, before pushname. */
        val verifiedName: String = "",
        /** Community announcement group (Baileys isCommunity). */
        val isCommunity: Boolean = false,
        /** Parent community jid jab ye group kisi community ke andar hai. */
        val linkedParent: String = "",
        /** Ye community ka announcement group hai. */
        val isCommunityAnnounce: Boolean = false,
        /** Sirf admin bhej sakte hain (announcement mode). */
        val announceOnly: Boolean = false,
        /** Main is group/community ka admin hu. */
        val iAmAdmin: Boolean = false,
        /** Announcement group me admin nahi to false — type box hide. */
        val groupCanSend: Boolean = true,
        /** Self chat (Rani/Muse connection) — naam hamesha "Rani". */
        val isSelf: Boolean = false,
    )

    suspend fun getChats(): List<ChatInfo> = withContext(Dispatchers.IO) {
        try {
            val arr = get("/chats").optJSONArray("items") ?: return@withContext emptyList()
            parseChats(arr)
        } catch (e: Exception) { emptyList() }
    }

    /** Parse a /chats `items` array (gateway shape) — also used by
     *  ChatCache to read the disk cache. */
    internal fun parseChats(arr: JSONArray): List<ChatInfo> =
        (0 until arr.length()).map { i ->
            val o = arr.getJSONObject(i)
            ChatInfo(
                o.optString("jid"), o.optString("name"), o.optString("chatName"),
                o.optLong("ts", o.optLong("lastTs", 0L)), o.optString("lastText"),
                o.optBoolean("lastFromMe", false), o.optString("lastMediaType"),
                o.optBoolean("archived", false), o.optBoolean("muted", false),
                o.optInt("unreadCount", 0),
                o.optString("verifiedName"),
                o.optBoolean("isCommunity", false),
                o.optString("linkedParent"),
                o.optBoolean("isCommunityAnnounce", false),
                o.optBoolean("announceOnly", false),
                o.optBoolean("iAmAdmin", false),
                o.optBoolean("groupCanSend", true),
                o.optBoolean("isSelf", false),
            )
        }

    /**
     * Mark a chat read (home unread badge clears): zeroes the gateway's
     * Baileys unreadCount for [jid] + sends WhatsApp read receipts for its
     * recent incoming messages. Best-effort — the local badge clears
     * immediately via clearedUnread regardless.
     */
    suspend fun markRead(jid: String): Boolean = withContext(Dispatchers.IO) {
        try { post("/markread", JSONObject().put("jid", jid)).optBoolean("ok", false) }
        catch (e: Exception) { false }
    }

    /**
     * Per-chat history page (ChatDetail "load older"): messages of [jid]
     * older than [before] (0 = newest page), newest-first, 2000/page.
     * App pages until exhausted — pura history, 200-400 wala cap gaya.
     */
    suspend fun getChatMessages(jid: String, before: Long = 0, limit: Int = 2000, localOnly: Boolean = false): List<Msg> = withContext(Dispatchers.IO) {
        try {
            val enc = java.net.URLEncoder.encode(jid, "UTF-8")
            parseMsgs(get("/messages?chat=$enc&before=$before&limit=$limit&localOnly=$localOnly"))
        } catch (e: Exception) { emptyList() }
    }

    /**
     * Fetch a group's subject (group name) from Baileys group metadata.
     * Result is cached in [GroupNameStore] (subjects never overwrite a user
     * alias). Throttled to at most 1 attempt / 60s per group so the chat
     * list never spams the gateway while the socket is down. Returns null
     * when the name is unknown (caller shows the "Group" fallback).
     */
    suspend fun getGroupName(jid: String): String? = withContext(Dispatchers.IO) {
        GroupNameStore.nameFor(jid)?.let { return@withContext it }
        if (!GroupNameStore.shouldFetch(jid)) return@withContext null
        GroupNameStore.markAttempted(jid)
        try {
            val enc = java.net.URLEncoder.encode(jid, "UTF-8")
            val o = get("/groupname?jid=$enc")
            val name = o.optString("name").ifEmpty { null }
            if (name != null) GroupNameStore.putSubject(jid, name)
            // v164: the same response carries the member count
            // (gateway captured it from the same groupMetadata call).
            val pc = o.optInt("participants", 0)
            if (pc > 0) GroupNameStore.putCount(jid, pc)
            name
        } catch (e: Exception) { null }
    }

    /**
     * v164: group member count for the chat info page. Served from
     * [GroupNameStore] when a previous /groupname fetch already stored
     * it; otherwise triggers one fetch via [getGroupName] (same 60s
     * throttle) and reads the stored value back. 0 = unknown — the
     * info page then keeps its plain "Group" subtitle.
     */
    /** Sirf common groups: jinme main bhi hu aur ye contact bhi hai. */
    suspend fun getCommonGroups(jid: String): List<Pair<String, String>> = withContext(Dispatchers.IO) {
        try {
            val enc = java.net.URLEncoder.encode(jid, "UTF-8")
            val arr = get("/commongroups?jid=$enc").optJSONArray("groups") ?: return@withContext emptyList()
            (0 until arr.length()).mapNotNull { i ->
                val o = arr.optJSONObject(i) ?: return@mapNotNull null
                val g = o.optString("jid"); val n = o.optString("name")
                if (g.isBlank()) null else g to n.ifBlank { "Group" }
            }
        } catch (_: Exception) { emptyList() }
    }

    suspend fun getGroupMemberCount(jid: String): Int = withContext(Dispatchers.IO) {
        GroupNameStore.countFor(jid).takeIf { it > 0 }?.let { return@withContext it }
        runCatching { getGroupName(jid) }
        GroupNameStore.countFor(jid)
    }

    /** Fresh group/community metadata (chat khulte hi): announcement
     *  pehchan + mera admin status. known=false jab gateway ko abhi
     *  pehchan nahi mili — tab purani chat-row wali value hi rahegi. */
    data class GroupInfo(
        val known: Boolean = false,
        val isCommunity: Boolean = false,
        val isCommunityAnnounce: Boolean = false,
        val linkedParent: String = "",
        val announceOnly: Boolean = false,
        val iAmAdmin: Boolean = false,
        val groupCanSend: Boolean = true,
    )
    suspend fun getGroupInfo(jid: String): GroupInfo = withContext(Dispatchers.IO) {
        try {
            val enc = java.net.URLEncoder.encode(jid, "UTF-8")
            val o = get("/groupname?jid=$enc&meta=1")
            val name = o.optString("name")
            if (name.isNotBlank()) GroupNameStore.putSubject(jid, name)
            val pc = o.optInt("participants", 0)
            if (pc > 0) GroupNameStore.putCount(jid, pc)
            if (!o.has("announceOnly")) return@withContext GroupInfo()
            GroupInfo(
                known = true,
                isCommunity = o.optBoolean("isCommunity", false),
                isCommunityAnnounce = o.optBoolean("isCommunityAnnounce", false),
                linkedParent = o.optString("linkedParent"),
                announceOnly = o.optBoolean("announceOnly", false),
                iAmAdmin = o.optBoolean("iAmAdmin", false),
                groupCanSend = o.optBoolean("groupCanSend", true),
            )
        } catch (e: Exception) { GroupInfo() }
    }

    /** Backend-driven CTA on an AyX admin status: type "url" opens the
     *  browser, type "message" opens the AyX chat with [value] pre-typed. */
    data class StatusButton(val label: String, val type: String, val value: String)
    data class StatusItem(val sender: String, val name: String, val text: String,
        val mediaName: String? = null, val mediaType: String? = null, val thumb: String? = null, val ts: Long = 0L, val mine: Boolean = false, val id: String? = null, val bg: String? = null,
        // SD2: tombstone — this status was deleted on WhatsApp (gateway sends
        // sender + ts but no media). Rendered as "Status Deleted", never played.
        val deleted: Boolean = false,
        // v276: official-style music sticker — song title/artist posted
        // with the status; empty when no song was added.
        val songTitle: String = "", val songArtist: String = "",
        val viewCount: Int = 0,
        val likedByMe: Boolean = false,
        val myReaction: String = "",
        // Backend CTA buttons (admin statuses only, max 3); empty = none.
        val buttons: List<StatusButton> = emptyList(),
    )
    suspend fun reactStatus(id: String, sender: String, reaction: String): Pair<Boolean, String> = withContext(Dispatchers.IO) {
        try {
            val o = post("/status/react", JSONObject().put("id", id).put("sender", sender).put("reaction", reaction))
            o.optBoolean("ok", false) to o.optString("error", "")
        } catch (ce: kotlinx.coroutines.CancellationException) {
            throw ce
        } catch (e: Exception) {
            false to (e.message ?: "connection error")
        }
    }
    suspend fun repostStatus(
        id: String?,
        sender: String?,
        caption: String,
        mediaName: String? = null,
        mediaType: String? = null,
        text: String? = null,
        bg: String? = null,
        songTitle: String = "",
        songArtist: String = "",
        audience: String = "all",
        jids: List<String> = emptyList(),
    ): Pair<Boolean, String> = withContext(Dispatchers.IO) {
        val localId = "repost_${System.currentTimeMillis()}"
        val rType = mediaType?.ifBlank { null } ?: "text"
        trackUploadLocal(StatusUploadInfo(localId, rType, "pending", "sending", caption.ifBlank { text ?: "" }.take(60), 0L, jids.size))
        try {
            val arr = org.json.JSONArray()
            jids.forEach { arr.put(it) }
            val body = JSONObject()
                .put("caption", caption)
                .put("audience", audience)
                .put("jids", arr)
                .put("songTitle", songTitle)
                .put("songArtist", songArtist)
            if (!id.isNullOrBlank()) body.put("id", id)
            if (!sender.isNullOrBlank()) body.put("sender", sender)
            if (!mediaName.isNullOrBlank()) body.put("mediaName", mediaName)
            if (!mediaType.isNullOrBlank()) body.put("mediaType", mediaType)
            if (!text.isNullOrBlank()) body.put("text", text)
            if (!bg.isNullOrBlank()) body.put("bg", bg)
            val o = post("/status/repost", body, readTimeoutMs = 90000)
            val ok = o.optBoolean("ok", false)
            trackUploadLocal(
                StatusUploadInfo(
                    uploadId = localId,
                    type = rType,
                    state = if (ok) "done" else "error",
                    stage = if (ok) "done" else "error",
                    caption = caption.ifBlank { text ?: "" }.take(60),
                    recipients = jids.size,
                    id = o.optString("id").ifEmpty { null },
                    error = if (ok) "" else o.optString("error", ""),
                    updatedAt = System.currentTimeMillis(),
                )
            )
            ok to o.optString("error", "")
        } catch (ce: kotlinx.coroutines.CancellationException) {
            _statusUploads.value = _statusUploads.value.filterNot { it.uploadId == localId }
            throw ce
        } catch (e: Exception) {
            val msg = e.message ?: "connection error"
            trackUploadLocal(StatusUploadInfo(localId, rType, "error", "error", caption.ifBlank { text ?: "" }.take(60), recipients = jids.size, error = msg, updatedAt = System.currentTimeMillis()))
            false to msg
        }
    }
    /** (ok, error) — ok=true ONLY when the gateway confirms the revoke was sent to WhatsApp. */
    suspend fun deleteStatus(id: String): Pair<Boolean, String> = withContext(Dispatchers.IO) {
        try {
            val o = post("/status/delete", JSONObject().put("id", id))
            o.optBoolean("ok", false) to o.optString("error", "")
        } catch (ce: kotlinx.coroutines.CancellationException) {
            throw ce
        } catch (e: Exception) {
            false to (e.message ?: "connection error")
        }
    }
    // who viewed my status (jid to display name)
    data class StatusViewer(val jid: String, val lid: String, val name: String, val ts: Long, val liked: Boolean = false, val reaction: String = "")
    suspend fun getStatusViewers(ids: List<String>): List<StatusViewer> = withContext(Dispatchers.IO) {
        try {
            if (ids.isEmpty()) return@withContext emptyList()
            val idParam = java.net.URLEncoder.encode(ids.joinToString(","), "UTF-8")
            val arr = get("/status/viewers?id=$idParam").optJSONArray("viewers") ?: return@withContext emptyList()
            (0 until arr.length()).map {
                val o = arr.getJSONObject(it)
                StatusViewer(o.optString("jid"), o.optString("lid"), o.optString("name"), o.optLong("ts", 0L), o.optBoolean("liked", false), o.optString("reaction", ""))
            }
        } catch (e: Exception) { emptyList() }
    }
    suspend fun getMe(): String = withContext(Dispatchers.IO) {
        try { get("/me").optString("jid") } catch (e: Exception) { "" }
    }

    /** v290: the paired account's real phone number (LID-decoded by the
     * gateway via Baileys' LID store). `number` is digits only; `resolved`
     * is false when the LID could not be decoded (number is then the raw
     * LID digits). `lid` is true when the paired identity is a LID. */
    data class MeInfo(val jid: String, val name: String, val number: String, val resolved: Boolean, val lid: Boolean, val about: String = "", val hasDp: Boolean? = null)

    suspend fun getMeInfo(): MeInfo? = withContext(Dispatchers.IO) {
        try {
            val o = get("/me")
            MeInfo(
                jid = o.optString("jid"),
                name = o.optString("name"),
                number = o.optString("number"),
                resolved = o.optBoolean("resolved", false),
                lid = o.optBoolean("lid", false),
                about = o.optString("about", ""),
                hasDp = if (o.has("hasDp") && !o.isNull("hasDp")) o.optBoolean("hasDp") else null,
            )
        } catch (e: Exception) { null }
    }

    data class StatusUploadInfo(
        val uploadId: String,
        val type: String,
        val state: String,
        val stage: String = state,
        val caption: String = "",
        val bytes: Long = 0L,
        val recipients: Int = 0,
        val id: String? = null,
        val error: String = "",
        val startedAt: Long = System.currentTimeMillis(),
        val updatedAt: Long = startedAt,
        val progress: Int = 0,
        val sentBytes: Long = 0L,
    )

    suspend fun getStatusUploads(): List<StatusUploadInfo> = withContext(Dispatchers.IO) {
        try {
            val arr = get("/status/uploads").optJSONArray("uploads") ?: return@withContext emptyList()
            (0 until arr.length()).map { i ->
                val o = arr.getJSONObject(i)
                StatusUploadInfo(
                    uploadId = o.optString("uploadId"),
                    type = o.optString("type", "image"),
                    state = o.optString("state", "pending"),
                    stage = o.optString("stage", o.optString("state", "pending")),
                    caption = o.optString("caption", ""),
                    bytes = o.optLong("bytes", 0L),
                    recipients = o.optInt("recipients", 0),
                    id = o.optString("id").ifEmpty { null },
                    error = o.optString("error", ""),
                    startedAt = o.optLong("startedAt", System.currentTimeMillis()),
                    updatedAt = o.optLong("updatedAt", System.currentTimeMillis()),
                    progress = o.optInt("progress", 0).coerceIn(0, 100),
                    sentBytes = o.optLong("sentBytes", 0L).coerceAtLeast(0L),
                )
            }
        } catch (_: Exception) { emptyList() }
    }
    suspend fun getStatuses(): List<StatusItem> = withContext(Dispatchers.IO) {
        try {
            val arr = get("/statuses").optJSONArray("items") ?: return@withContext emptyList()
            (0 until arr.length()).map { i ->
                val o = arr.getJSONObject(i)
                val md = o.optJSONObject("media")
                StatusItem(
                    sender = o.optString("sender"),
                    name = o.optString("name").ifEmpty { if (o.optString("sender").endsWith("@lid")) "" else o.optString("sender").substringBefore("@") },
                    text = o.optString("text"),
                    mediaName = md?.optString("name")?.ifEmpty { null },
                    mediaType = md?.optString("type")?.ifEmpty { null },
                    thumb = md?.optString("thumb")?.ifEmpty { null },
                    ts = o.optLong("ts", 0L),
                    mine = o.optBoolean("mine", false),
                    id = o.optString("id").ifEmpty { null },
                    bg = o.optString("bg").ifEmpty { null },
                    deleted = o.optBoolean("deleted", false),
                    songTitle = o.optString("songTitle"),
                    songArtist = o.optString("songArtist"),
                    viewCount = o.optInt("viewCount", 0),
                    likedByMe = o.optBoolean("likedByMe", false),
                    myReaction = o.optString("myReaction"),
                )
            }
        } catch (e: Exception) { emptyList() }
    }

    // v276: raw presence string kept too — 'composing' (typing) and
    // 'recording' used to be thrown away by the online-only mapping.
    data class Presence(val online: Boolean, val lastSeen: Long, val state: String = "")
    suspend fun getPresence(jid: String): Presence = withContext(Dispatchers.IO) {
        try {
            val enc = java.net.URLEncoder.encode(jid, "UTF-8")
            val o = get("/presence?jid=$enc")
            Presence(o.optString("presence") == "available", o.optLong("lastSeen", 0L), o.optString("presence"))
        } catch (e: Exception) { Presence(false, 0L) }
    }

    // Saved presence for ALL contacts in one call — loaded once at app
    // start so last seen shows instantly after a restart/update.
    suspend fun getPresences(subJids: List<String> = emptyList()): Map<String, Presence> = withContext(Dispatchers.IO) {
        try {
            val qs = if (subJids.isNotEmpty()) {
                val enc = java.net.URLEncoder.encode(subJids.take(25).joinToString(","), "UTF-8")
                "?sub=$enc"
            } else ""
            val o = get("/presences$qs").optJSONObject("presences") ?: return@withContext emptyMap()
            val out = HashMap<String, Presence>()
            val keys = o.keys()
            while (keys.hasNext()) {
                val jid = keys.next()
                val v = o.optJSONObject(jid) ?: continue
                out[jid] = Presence(v.optString("presence") == "available", v.optLong("lastSeen", 0L), v.optString("presence"))
            }
            out
        } catch (e: Exception) { emptyMap() }
    }

    suspend fun dpBytes(jid: String, fresh: Boolean = false): ByteArray? = dpBytesOn(activePort, jid, fresh)

    private val photoLoads = Array(32) { kotlinx.coroutines.sync.Mutex() }

    fun deleteDp(jid: String) { ChatPhotos.delete(activePort, jid) }

    fun saveDp(jid: String, bytes: ByteArray) {
        val port = activePort
        val epoch = ChatPhotos.generation
        ChatPhotos.write(port, jid, bytes, epoch)
        ChatPhotos.decode(port, jid, bytes, epoch)
    }

    suspend fun dpBytesOn(port: Int, jid: String, fresh: Boolean = false): ByteArray? = withContext(Dispatchers.IO) {
        val key = ChatPhotos.normalize(jid)
        val epoch = ChatPhotos.generation
        val lock = photoLoads[((31 * port + key.hashCode()) and Int.MAX_VALUE) % photoLoads.size]
        lock.withLock {
            val saved = ChatPhotos.read(port, key)
            if (!fresh && saved != null) return@withLock saved
            val enc = java.net.URLEncoder.encode(key, "UTF-8")
            val endpoint = Env.gatewayBase(port) + "/dp?jid=" + enc + if (fresh) "&fresh=1" else ""
            repeat(3) { attempt ->
                if (attempt > 0) delay(if (attempt == 1) 1000L else 3000L)
                val c = URL(endpoint).openConnection() as HttpURLConnection
                try {
                    c.connectTimeout = 8000
                    c.readTimeout = 20000
                    GatewayAuth.token()?.let { c.setRequestProperty("X-Api-Token", it) }
                    when (c.responseCode) {
                        200 -> {
                            val bytes = c.inputStream.use { it.readBytes() }
                            if (epoch == ChatPhotos.generation && ChatPhotos.isImage(bytes)) {
                                ChatPhotos.write(port, key, bytes, epoch)
                                return@withLock bytes
                            }
                        }
                        404 -> return@withLock saved
                    }
                } catch (_: java.io.IOException) {
                    // Keep the last good photo across a temporary gateway failure.
                } finally { c.disconnect() }
            }
            saved
        }
    }

    suspend fun mediaBytes(name: String): ByteArray? = withContext(Dispatchers.IO) {
        try {
            val c = (URL("$base/media/$name").openConnection() as HttpURLConnection).apply {
                requestMethod = "GET"; connectTimeout = 4000; readTimeout = 20000
                GatewayAuth.token()?.let { setRequestProperty("X-Api-Token", it) }
            }
            if (c.responseCode == 200) c.inputStream.use { it.readBytes() } else null
        } catch (e: Exception) { null }
    }

    private fun parseSettings(o: JSONObject): Settings {
        val rules = mutableListOf<Rule>()
        o.optJSONArray("autoReplyRules")?.let { a ->
            for (i in 0 until a.length()) {
                val r = a.getJSONObject(i)
                rules.add(Rule(r.optString("match"), r.optString("reply"), r.optString("mode", "contains")))
            }
        }
        val custom = o.optJSONObject("customAi")
        val selected = custom?.optJSONArray("models")
        return Settings(
            customAi = CustomAiProfile(custom?.optString("mode") == "custom", custom?.optString("base").orEmpty(),
                if (selected == null) emptyList() else List(selected.length()) { selected.getString(it) },
                custom?.optBoolean("configured") == true),
            alwaysOnline = o.optBoolean("alwaysOnline", false),
            autoRead = o.optBoolean("autoRead", false),
            autoReplyEnabled = o.optBoolean("autoReplyEnabled", false),
            rules = rules,
            aiReplyEnabled = o.optBoolean("aiReplyEnabled", false),
            groupAiEnabled = o.optBoolean("groupAiEnabled", false),
            aiApiUrl = o.optString("aiApiUrl", ""),
            aiApiKey = o.optString("aiApiKey", ""),
            aiModel = o.optString("aiModel", ""),
            hideStatusRead = o.optBoolean("hideStatusRead", true),
            hideStatusAll = o.optBoolean("hideStatusAll", true),
            hideStatusJids = o.optJSONArray("hideStatusJids")?.let { a -> (0 until a.length()).map { a.optString(it) }.filter { it.isNotBlank() } } ?: emptyList(),
            oneTickMode = o.optBoolean("oneTickMode", false),
            aiSystemPrompt = o.optString("aiSystemPrompt", ""),
            saveMedia = o.optBoolean("saveMedia", false),
            stayOffline = o.optBoolean("stayOffline", false),
            oneTickAll = o.optBoolean("oneTickAll", true),
            oneTickJids = o.optJSONArray("oneTickJids")?.let { a -> (0 until a.length()).map { a.optString(it) }.filter { it.isNotBlank() } } ?: emptyList(),
            freezeAll = o.optBoolean("freezeAll", true),
            freezeJids = o.optJSONArray("freezeJids")?.let { a -> (0 until a.length()).map { a.optString(it) }.filter { it.isNotBlank() } } ?: emptyList(),
            alwaysOnlineAll = o.optBoolean("alwaysOnlineAll", true),
            alwaysOnlineJids = o.optJSONArray("alwaysOnlineJids")?.let { a -> (0 until a.length()).map { a.optString(it) }.filter { it.isNotBlank() } } ?: emptyList(),
            aiPresenceFlow = o.optBoolean("aiPresenceFlow", false),
            aiExcludeJids = o.optJSONArray("aiExcludeJids")?.let { a -> (0 until a.length()).map { a.optString(it) }.filter { it.isNotBlank() } } ?: emptyList(),
            aiReplyVoice = o.optBoolean("aiReplyVoice", false),
            aiReplyImage = o.optBoolean("aiReplyImage", false),
            aiVisionModel = o.optString("aiVisionModel", ""),
            aiVisionApiUrl = o.optString("aiVisionApiUrl", ""),
            aiVisionApiKey = o.optString("aiVisionApiKey", ""),
            aiVisionModel2 = o.optString("aiVisionModel2", ""),
            aiVisionApiUrl2 = o.optString("aiVisionApiUrl2", ""),
            aiVisionApiKey2 = o.optString("aiVisionApiKey2", ""),
            aiImageOcr = o.optBoolean("aiImageOcr", false),
            aiImageFree = o.optBoolean("aiImageFree", true),
            aiCommandsEnabled = o.optBoolean("aiCommandsEnabled", true),
            aiVoiceNoteReply = o.optBoolean("aiVoiceNoteReply", false),
            aiTtsVoice = o.optString("aiTtsVoice", "Arista-PlayAI"),
            aiSarvamKey = o.optString("aiSarvamKey", ""),
            aiLangMode = o.optString("aiLangMode", "auto"),
            aiFullContext = o.optBoolean("aiFullContext", true),
            aiReplyLang = o.optString("aiReplyLang", ""),
            aiLyricsApis = o.optJSONArray("aiLyricsApis")?.let { a ->
                (0 until a.length()).mapNotNull { i ->
                    val e = a.optJSONObject(i) ?: return@mapNotNull null
                    LyricApi(e.optString("name"), e.optString("url"), e.optString("key"), e.optString("model"))
                }
            } ?: emptyList(),
        )
    }

    // Image/video sent AS DOCUMENT (official app) purane gateway par
    // type="document" banke stored hai — extension se asal type pehchano
    // taaki wo photo/video ki tarah show ho, media viewer/gallery me
    // aaye (2026-12-19: 10 JPG document chat me show nahi hue).
    // Gateway ab naye messages ko sahi type deta hai; ye purane stored
    // entries ke liye hai. Asli document (pdf/zip) document hi rahega.
    internal fun normalizeMediaType(type: String?, name: String?): String? {
        if (type != "document") return type
        val ext = name?.substringAfterLast('.', "")?.lowercase() ?: return type
        return when (ext) {
            "jpg", "jpeg", "png", "gif", "webp", "bmp", "heic", "heif" -> "image"
            "mp4", "mov", "mkv", "webm", "3gp", "avi" -> "video"
            else -> type
        }
    }

    // v297: internal (not private) so ChatCache can parse the disk cache
    // with the exact same shape as the gateway's /messages feed.
    internal fun parseMsgs(o: JSONObject): List<Msg> {
        val out = mutableListOf<Msg>()
        o.optJSONArray("items")?.let { a ->
            for (i in 0 until a.length()) {
                val m = a.getJSONObject(i)
                val md = m.optJSONObject("media")
                // Blank/internal entries (WhatsApp protocol messages that land
                // in the self chat as fromMe — app-state sync etc.) must never
                // render as empty black pills. Gateway now drops + purges
                // these; this is the backstop for already-cached data.
                val hasButtons = (m.optJSONArray("buttons")?.length() ?: 0) > 0
                if (m.optString("text").isBlank() && md?.optString("name").isNullOrEmpty() &&
                    !hasButtons && m.optString("reaction").isEmpty()) continue
                out.add(Msg(
                    m.optString("chat"), m.optString("name"), m.optBoolean("fromMe", false), m.optString("text"), m.optLong("ts"),
                    mediaName = md?.optString("name")?.ifEmpty { null },
                    mediaType = normalizeMediaType(md?.optString("type")?.ifEmpty { null }, md?.optString("name")?.ifEmpty { null }),
                    thumb = md?.optString("thumb")?.ifEmpty { null },
                    // Preserve gateway deleted flag so AyxInlineDeletedTag renders beside the
                    // timestamp while anti-delete still keeps the original message text/media visible.
                    deleted = m.optBoolean("deleted", false),
                    id = m.optString("id").ifEmpty { null },
                    reaction = m.optString("reaction").ifEmpty { null },
                    sender = m.optString("sender").ifEmpty { null },
                    quotedText = m.optJSONObject("quoted")?.optString("text")?.ifEmpty { null },
                    quotedId = m.optJSONObject("quoted")?.optString("id")?.ifEmpty { null },
                    edited = m.optBoolean("edited", false),
                    status = m.optInt("status", 0),
                    forwarded = m.optBoolean("forwarded", false),
                    chatName = m.optString("chatName").ifEmpty { null },
                    albumId = m.optString("albumId").ifEmpty { null },
                    buttons = m.optJSONArray("buttons")?.let { ba ->
                        List(ba.length()) { bi ->
                            val b = ba.getJSONObject(bi)
                            MsgButton(
                                type = b.optString("type"),
                                text = b.optString("text"),
                                url = b.optString("url").ifEmpty { null },
                                phone = b.optString("phone").ifEmpty { null },
                                id = b.optString("id").ifEmpty { null },
                                desc = b.optString("desc").ifEmpty { null },
                                section = b.optString("section").ifEmpty { null },
                                params = b.optString("params").ifEmpty { null }
                            )
                        }
                    } ?: emptyList(),
                    buttonsUsed = m.optBoolean("buttonsUsed", false),
                ))
            }
        }
        return out
    }

    private fun get(path: String, port: Int = activePort): JSONObject {
        val c = (URL(Env.gatewayBase(port) + path).openConnection() as HttpURLConnection).apply {
            requestMethod = "GET"; connectTimeout = 5000; readTimeout = 15000
            // SECURITY: Gateway API authentication. Token is per-installation,
            // never logged, never in URL. Gateway rejects requests without it.
            GatewayAuth.token()?.let { setRequestProperty("X-Api-Token", it) }
        }
        return readJson(c)
    }

    private fun post(path: String, body: JSONObject, readTimeoutMs: Int = 20000, port: Int = activePort): JSONObject {
        val c = (URL(Env.gatewayBase(port) + path).openConnection() as HttpURLConnection).apply {
            requestMethod = "POST"; doOutput = true
            connectTimeout = 5000; readTimeout = readTimeoutMs
            setRequestProperty("Content-Type", "application/json")
            GatewayAuth.token()?.let { setRequestProperty("X-Api-Token", it) }
        }
        return try {
            c.outputStream.use { it.write(body.toString().toByteArray()) }
            readJson(c)
        } catch (t: Throwable) {
            runCatching { c.disconnect() }
            throw t
        }
    }

    private fun readJson(c: HttpURLConnection): JSONObject {
        return try {
            val stream = if (c.responseCode in 200..299) c.inputStream else c.errorStream
            val text = stream?.bufferedReader()?.use { it.readText() } ?: "{}"
            try {
                JSONObject(if (text.isBlank()) "{}" else text)
            } catch (e: Exception) {
                JSONObject().put("ok", false).put("error", text.take(180))
            }
        } finally {
            runCatching { c.disconnect() }
        }
    }
}

// v297: file-level (not member) extensions so ChatCache can call them
// without a GatewayClient receiver. The JSON shapes are the gateway's
// own /messages and /chats shapes, so parseMsgs / parseChats read the
// disk cache back byte-for-byte.

/** Serialize a message to the gateway's /messages JSON shape. (`deleted`
 *  is deliberately not written — parseMsgs forces it false per the v288
 *  anti-delete rule.) */
internal fun GatewayClient.Msg.toJson(): JSONObject {
    val o = JSONObject()
    o.put("chat", chat); o.put("name", name); o.put("fromMe", fromMe)
    o.put("text", text); o.put("ts", ts)
    if (mediaName != null || mediaType != null || thumb != null) {
        val md = JSONObject()
        mediaName?.let { md.put("name", it) }
        mediaType?.let { md.put("type", it) }
        thumb?.let { md.put("thumb", it) }
        o.put("media", md)
    }
    id?.let { o.put("id", it) }
    reaction?.let { o.put("reaction", it) }
    sender?.let { o.put("sender", it) }
    if (quotedText != null || quotedId != null) {
        val q = JSONObject()
        quotedText?.let { q.put("text", it) }
        quotedId?.let { q.put("id", it) }
        o.put("quoted", q)
    }
    o.put("edited", edited); o.put("status", status); o.put("forwarded", forwarded)
    chatName?.let { o.put("chatName", it) }
    albumId?.let { o.put("albumId", it) }
    if (buttons.isNotEmpty()) {
        val ba = JSONArray()
        for (b in buttons) {
            val bo = JSONObject().put("type", b.type).put("text", b.text)
            b.url?.let { bo.put("url", it) }
            b.phone?.let { bo.put("phone", it) }
            b.id?.let { bo.put("id", it) }
            b.desc?.let { bo.put("desc", it) }
            b.section?.let { bo.put("section", it) }
            b.params?.let { bo.put("params", it) }
            ba.put(bo)
        }
        o.put("buttons", ba)
    }
    if (buttonsUsed) o.put("buttonsUsed", true)
    return o
}

/** Serialize a chat to the gateway's /chats JSON shape. Both `ts` and
 *  `lastTs` are written — getChats reads `ts` first with `lastTs` as
 *  fallback — so parseChats reads it back exactly. */
internal fun GatewayClient.ChatInfo.toJson(): JSONObject {
    val o = JSONObject()
    o.put("jid", jid); o.put("name", name); o.put("chatName", chatName)
    o.put("lastTs", lastTs); o.put("ts", lastTs)
    o.put("lastText", lastText); o.put("lastFromMe", lastFromMe)
    o.put("lastMediaType", lastMediaType)
    o.put("archived", archived); o.put("muted", muted); o.put("unreadCount", unreadCount)
    o.put("verifiedName", verifiedName)
    o.put("isCommunity", isCommunity); o.put("linkedParent", linkedParent)
    o.put("isCommunityAnnounce", isCommunityAnnounce); o.put("announceOnly", announceOnly)
    o.put("iAmAdmin", iAmAdmin); o.put("groupCanSend", groupCanSend)
    return o
}
