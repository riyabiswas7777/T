package ayx.whatsapp

import android.content.Context
import android.content.Intent
import android.graphics.BitmapFactory
import android.graphics.Bitmap
import android.net.Uri
import android.os.Build
import android.provider.OpenableColumns
import android.provider.Settings
import android.util.Base64
import android.media.MediaMetadataRetriever
import java.io.File
import androidx.compose.foundation.background
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.key
import androidx.compose.animation.core.tween
import androidx.compose.animation.core.Animatable
import androidx.compose.ui.graphics.drawscope.translate
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.flow.first
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.offset
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.IntOffset
import kotlin.math.roundToInt
import android.provider.ContactsContract
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.filled.Group
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.Home
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Chat
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.blur
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.core.content.FileProvider
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import org.json.JSONObject


object ChatFlags {
    val hidden = androidx.compose.runtime.mutableStateMapOf<String, Boolean>()
    val locked = androidx.compose.runtime.mutableStateMapOf<String, Boolean>()
    // chat jid -> epoch millis until which the chat is muted (Long.MAX_VALUE = permanently)
    val muteUntil = androidx.compose.runtime.mutableStateMapOf<String, Long>()
    const val MUTE_FOREVER = Long.MAX_VALUE
    var reveal by androidx.compose.runtime.mutableStateOf(false)
    var prefs: android.content.SharedPreferences? = null
    private fun save() {
        prefs?.edit()
            ?.putStringSet("hidden", hidden.keys.toSet())
            ?.putStringSet("locked", locked.keys.toSet())
            ?.putStringSet("mute", muteUntil.entries.map { it.key + "|" + it.value }.toSet())
            ?.apply()
    }
    fun loadMutes() { prefs?.getStringSet("mute", emptySet())?.forEach { val i = it.lastIndexOf('|'); if (i > 0) muteUntil[it.substring(0, i)] = it.substring(i + 1).toLongOrNull() ?: 0L } }
    // load from prefs on demand (e.g. the background service checking mute before posting a notification)
    fun ensure(ctx: android.content.Context) {
        if (prefs != null) return
        val p = ctx.getSharedPreferences("wagw", android.content.Context.MODE_PRIVATE)
        prefs = p
        val hid = p.getStringSet("hidden", emptySet()).orEmpty()
        val lck = p.getStringSet("locked", emptySet()).orEmpty()
        val mut = p.getStringSet("mute", emptySet()).orEmpty()
        AyxSync.runOnMain {
            hid.forEach { hidden[it] = true }
            lck.forEach { locked[it] = true }
            mut.forEach { val i = it.lastIndexOf('|'); if (i > 0) muteUntil[it.substring(0, i)] = it.substring(i + 1).toLongOrNull() ?: 0L }
        }
    }
    fun toggleHidden(jid: String) { if (hidden[jid] == true) hidden.remove(jid) else hidden[jid] = true; save() }
    fun toggleLocked(jid: String) { if (locked[jid] == true) locked.remove(jid) else locked[jid] = true; save() }
    fun muteFor(jid: String, millis: Long) { muteUntil[jid] = if (millis >= MUTE_FOREVER) MUTE_FOREVER else System.currentTimeMillis() + millis; save() }
    fun unmute(jid: String) { muteUntil.remove(jid); save() }
    fun isMuted(jid: String): Boolean { val u = muteUntil[jid] ?: return false; if (u == MUTE_FOREVER) return true; if (u > System.currentTimeMillis()) return true; AyxSync.runOnMain { muteUntil.remove(jid) }; return false }
}


// per-status-sender flags — same idea as ChatFlags but for the Status tab (long-press = mute / hide / lock)
object StatusFlags {
    val muted = androidx.compose.runtime.mutableStateMapOf<String, Boolean>()
    val hidden = androidx.compose.runtime.mutableStateMapOf<String, Boolean>()
    val locked = androidx.compose.runtime.mutableStateMapOf<String, Boolean>()
    var reveal by androidx.compose.runtime.mutableStateOf(false)
    private var prefs: android.content.SharedPreferences? = null
    // status senders come in several jid shapes (…@s.whatsapp.net, …:12@…, lid) — key by the digits only so a flag sticks
    fun keyOf(sender: String): String = sender.substringBefore("@").substringBefore(":").filter { it.isDigit() }.ifBlank { sender }
    fun init(ctx: Context) {
        if (prefs != null) return
        prefs = ctx.getSharedPreferences("statusflags", Context.MODE_PRIVATE)
        prefs?.getStringSet("muted", emptySet())?.forEach { muted[it] = true }
        prefs?.getStringSet("hidden", emptySet())?.forEach { hidden[it] = true }
        prefs?.getStringSet("locked", emptySet())?.forEach { locked[it] = true }
    }
    private fun save() { prefs?.edit()?.putStringSet("muted", muted.keys.toSet())?.putStringSet("hidden", hidden.keys.toSet())?.putStringSet("locked", locked.keys.toSet())?.apply() }
    fun isMuted(sender: String) = muted[keyOf(sender)] == true
    fun isHidden(sender: String) = hidden[keyOf(sender)] == true
    fun isLocked(sender: String) = locked[keyOf(sender)] == true
    fun toggleMuted(sender: String) { val k = keyOf(sender); if (muted[k] == true) muted.remove(k) else muted[k] = true; save() }
    fun toggleHidden(sender: String) { val k = keyOf(sender); if (hidden[k] == true) hidden.remove(k) else hidden[k] = true; save() }
    fun toggleLocked(sender: String) { val k = keyOf(sender); if (locked[k] == true) locked.remove(k) else locked[k] = true; save() }
}


// Message translation: mode (off / manual double-tap / auto-all) + target language, persisted.
// cache holds msgId -> translated text so a translated bubble shows its translation under the original.
object TranslateStore {
    var mode by androidx.compose.runtime.mutableStateOf("manual")   // off | manual | auto
    var lang by androidx.compose.runtime.mutableStateOf("English")
    var configured by androidx.compose.runtime.mutableStateOf(false)   // user picked a language at least once
    val cache = androidx.compose.runtime.mutableStateMapOf<String, String>()
    private var prefs: android.content.SharedPreferences? = null
    fun init(ctx: Context) {
        if (prefs != null) return
        val p = ctx.getSharedPreferences("translate", Context.MODE_PRIVATE)
        prefs = p
        mode = p.getString("mode", "manual") ?: "manual"
        lang = p.getString("lang", "English") ?: "English"
        configured = p.getBoolean("configured", false)
    }
    private fun save() { prefs?.edit()?.putString("mode", mode)?.putString("lang", lang)?.putBoolean("configured", configured)?.apply() }
    fun chooseMode(m: String) { mode = m; save() }
    fun chooseLang(l: String) { lang = l; configured = true; save() }
    fun enabled() = mode != "off"
}



private fun cleanWaName(name: String?): String = name?.trim()?.trimStart('~')?.trim().orEmpty()


internal fun isUsableWaName(name: String?): Boolean {
    val s = cleanWaName(name)
    if (s.isEmpty() || s == "Unknown" || s == "Unknown contact" || s == "Group") return false
    val phoneLike = s.all { it.isDigit() || it == '+' || it == ' ' || it == '-' || it == '(' || it == ')' }
    if (phoneLike && s.count { it.isDigit() } >= 6) return false
    return true
}


internal fun syncPushNamesIntoStore(msgs: List<GatewayClient.Msg>, chats: List<GatewayClient.ChatInfo>) {
    // Collect everything, then ONE batched ContactStore write. Per-item put()
    // here meant hundreds of main-thread prefs edits on every poll cycle
    // during history sync (1-2 min startup lag).
    val pairs = ArrayList<Pair<String, String>>(msgs.size + chats.size)
    for (m in msgs) {
        if (m.fromMe || !isUsableWaName(m.name)) continue
        val clean = cleanWaName(m.name)
        if (m.chat.endsWith("@g.us")) {
            val s = m.sender?.trim().orEmpty()
            if (s.isNotEmpty() && !s.endsWith("@g.us")) pairs.add(s to clean)
        } else {
            pairs.add(m.chat to clean)
        }
    }
    for (c in chats) {
        if (c.jid.endsWith("@g.us")) continue
        // v8.57: seed the verified business name too — business chats often
        // have no contact name/pushname, only the verified name.
        val seed = when {
            isUsableWaName(c.name) -> cleanWaName(c.name)
            isUsableWaName(c.verifiedName) -> cleanWaName(c.verifiedName)
            else -> continue
        }
        pairs.add(c.jid to seed)
    }
    ContactStore.putAll(pairs)
}


internal fun chatTitle(msgs: List<GatewayClient.Msg>, infoName: String? = null, infoChatName: String? = null): String {
    val chat = msgs.firstOrNull()?.chat ?: return Lang.t("Unknown")
    if (chat.endsWith("@g.us")) {
        // GROUP: the title is the GROUP SUBJECT — never the last sender's
        // name. (Baileys' pushName on a group message is the sender's name,
        // and ContactStore/SetName match by digit number, so both old paths
        // could put a person's name on a group row.) Sources in order:
        // user alias (GroupNameStore) -> Baileys subject (chatName on any
        // message, or GroupNameStore cache) -> "Group" fallback.
        GroupNameStore.nameFor(chat)?.let { if (it.isNotBlank()) return it }
        if (!infoChatName.isNullOrBlank()) return infoChatName
        if (!infoName.isNullOrBlank()) return infoName
        msgs.firstOrNull { !it.chatName.isNullOrBlank() }?.chatName?.let { return it }
        return Lang.t("Group")
    }
    ContactStore.nameFor(chat)?.let { if (it.isNotBlank()) return it }
    if (isUsableWaName(infoName)) return cleanWaName(infoName)
    msgs.firstOrNull { !it.fromMe && isUsableWaName(it.name) }?.let { return cleanWaName(it.name) }
    return when {
        chat.endsWith("@lid") -> Lang.t("Unknown contact")   // hidden WhatsApp id, not a phone number
        else -> { val n = chat.substringBefore("@").filter { it.isDigit() }; if (n.isNotBlank()) "+" + n else "Unknown" }
    }
    // (infoName carries the gateway's best name — verified business name
    // included via chatTitleOfRow/chatHeaderTitle below.)
}


/**
 * v178: header title for the OPEN chat (ChatGlassHeader's `name`).
 * The old path fed chatTitle() ONLY the global 200-message poll feed —
 * but that feed carries just the newest 200 messages across ALL chats,
 * while the chat screen's own bubbles come from per-chat paged history
 * (getChatMessages). So a chat whose messages had aged out of the poll
 * feed hit chatTitle's empty-list early return ("Unknown") even though
 * its bubbles rendered fine and its DP loaded fine (Avatar/dpCache are
 * keyed by JID alone, independent of messages) — exactly the reported
 * screenshot: real photo + "Unknown". The home row never showed this
 * because chatTitleOfRow falls back to the gateway ChatInfo name when
 * its message list is empty. This helper mirrors the row's resolution
 * for the header: ContactStore (device + WhatsApp + alias) -> gateway
 * ChatInfo name -> incoming push name from whatever feed messages exist
 * -> phone digits -> "Unknown" only when the id genuinely carries no
 * digits and no name anywhere. Groups keep chatTitle's subject rules,
 * plus the ChatInfo subject fallback the row already uses. chatTitle
 * and chatTitleOfRow themselves are untouched.
 */
internal fun chatHeaderTitle(jid: String, feedMsgs: List<GatewayClient.Msg>, chats: List<GatewayClient.ChatInfo>): String {
    if (jid == AyxSync.AYX_ADMIN_SENDER) return Lang.t("AyX")
    // Rani chat (self chat): gateway isSelf mark karta hai — apna naam
    // ContactStore me hone par bhi header me "Rani" hi dikhega.
    if (chats.any { it.isSelf && it.jid == jid }) return Lang.t("Rani")
    if (jid.endsWith("@g.us")) {
        GroupNameStore.nameFor(jid)?.let { if (it.isNotBlank()) return it }
        chats.firstOrNull { it.jid == jid }?.let { info ->
            if (!info.chatName.isNullOrBlank()) return info.chatName
            if (!info.name.isNullOrBlank()) return info.name
        }
        feedMsgs.firstOrNull { !it.chatName.isNullOrBlank() }?.chatName?.let { return it }
        return Lang.t("Group")
    }
    ContactStore.nameFor(jid)?.let { if (it.isNotBlank()) return it }
    chats.firstOrNull { it.jid == jid }?.let { info ->
        if (isUsableWaName(info.verifiedName)) return cleanWaName(info.verifiedName)
        if (isUsableWaName(info.name)) return cleanWaName(info.name)
    }
    feedMsgs.firstOrNull { !it.fromMe && isUsableWaName(it.name) }?.let { return cleanWaName(it.name) }
    if (jid.endsWith("@lid")) return Lang.t("Unknown contact")
    val n = jid.substringBefore("@").filter { it.isDigit() }
    return if (n.isNotBlank()) "+$n" else Lang.t("Unknown")
}


/** Display name of a group message's sender (for the "Sender: text" preview). */
internal fun groupSenderName(m: GatewayClient.Msg): String {
    if (!m.sender.isNullOrBlank()) {
        ContactStore.nameFor(m.sender)?.let { if (it.isNotBlank()) return it }
        if (isUsableWaName(m.name)) return cleanWaName(m.name)
        val n = m.sender.substringBefore("@").filter { it.isDigit() }
        if (n.isNotBlank()) return "+$n"
    }
    if (isUsableWaName(m.name)) return cleanWaName(m.name)
    return "Someone"
}


/**
 * One-line preview for a chat-list row / action sheet.
 * Never blank when a last message exists: text -> media placeholder ->
 * "[message]". Group rows prefix the sender ("Sender: text"); own messages
 * prefix "You: "; 1:1 incoming messages have no prefix.
 * v306: a stored opaque blob (older builds could save one as Msg.text) is
 * NOT text — it falls through to the media placeholder like blank text.
 */
private fun mediaPlaceholderLabel(mediaType: String?): String = when (mediaType?.trim()?.lowercase()) {
    "sticker" -> "Sticker"
    "video" -> "Video"
    "image" -> "Photo"
    "audio" -> "Voice message"
    "document" -> "Document"
    null, "" -> ""
    else -> "[${mediaType.trim()}]"
}


internal fun chatPreview(m: GatewayClient.Msg, isGroup: Boolean): String {
    val body = when {
        m.deleted -> "deleted"
        m.text.isNotBlank() && !GatewayClient.isOpaqueBlobText(m.text) -> m.text
        m.mediaType != null -> mediaPlaceholderLabel(m.mediaType)
        m.mediaName != null -> "[media]"
        else -> "[message]"
    }
    return when {
        m.fromMe -> "You: $body"
        isGroup -> "${groupSenderName(m)}: $body"
        else -> body
    }
}


internal fun chatInfoPreview(info: GatewayClient.ChatInfo): String {
    val txt = info.lastText.trim()
    val mt = info.lastMediaType.trim()
    val body = when {
        txt.isNotEmpty() && !GatewayClient.isOpaqueBlobText(txt) -> txt
        mt.isNotEmpty() -> mediaPlaceholderLabel(mt)
        else -> ""
    }
    if (body.isEmpty()) return ""
    return if (info.lastFromMe) "You: $body" else body
}


/**
 * Display name for a gateway ChatInfo — SAME resolution as the home
 * chat list (chatTitleOfRow): user alias / device contact name
 * (ContactStore) -> verified business name -> gateway name/pushname
 * -> chatName -> number. The audience pickers used to read the raw
 * gateway name only, so the same person showed their pushname in the
 * picker but their saved contact name in the chat list (name
 * mismatch bug). Every ChatInfo label goes through here now.
 */
internal fun chatInfoDisplayName(info: GatewayClient.ChatInfo): String {
    ContactStore.nameFor(info.jid)?.let { if (it.isNotBlank()) return it }
    if (isUsableWaName(info.verifiedName)) return cleanWaName(info.verifiedName)
    if (isUsableWaName(info.name)) return cleanWaName(info.name)
    if (info.chatName.isNotBlank()) return info.chatName
    return if (info.jid.endsWith("@lid")) "Unknown contact"
    else info.jid.substringBefore('@')
}


/**
 * Ghost/empty chat check (QR-login bug): after a fresh QR login the
 * gateway /chats list carries chats Baileys knows from history sync
 * that the user never talked in — name/group subject + a timestamp,
 * but no last message at all (empty preview, chat opens empty).
 * A ChatInfo is a REAL chat only when it carries last-message
 * evidence: preview text/media, or unread incoming. Rows built from
 * actual messages are always real (checked by the caller).
 */
internal fun isRealChatInfo(info: GatewayClient.ChatInfo): Boolean =
    info.unreadCount > 0 || chatInfoPreview(info).isNotEmpty()


internal object AyxThumbCache {
    private val cache = android.util.LruCache<String, ImageBitmap>(180)
    fun get(key: String): ImageBitmap? = cache.get(key)
    fun put(key: String, bmp: ImageBitmap) { cache.put(key, bmp) }
    fun peek(b64: String?): ImageBitmap? {
        if (b64.isNullOrEmpty()) return null
        return cache.get("${b64.length}:${b64.hashCode()}")
    }
    suspend fun decodeAsync(b64: String?): ImageBitmap? = withContext(Dispatchers.Default) {
        decodeThumb(b64)
    }
}


/**
 * Full-res chat-image viewer bitmaps, PROCESS-level (keyed by
 * mediaName). The viewer used to keep this cache in a `remember`
 * inside MediaPagerViewer, so EVERY open refetched + redecoded the
 * full image behind a black screen + spinner — even the same image
 * opened seconds earlier. Now a reopen is instant, no loading.
 */
internal object AyxViewerBitmapCache {
    private val cache = android.util.LruCache<String, ImageBitmap>(12)
    fun get(mediaName: String?): ImageBitmap? =
        if (mediaName.isNullOrBlank()) null else cache.get(mediaName)
    fun put(mediaName: String?, bmp: ImageBitmap?) {
        if (!mediaName.isNullOrBlank() && bmp != null) cache.put(mediaName, bmp)
    }
}


internal object AyxStatusBitmapCache {
    private val fullCache = android.util.LruCache<String, ImageBitmap>(18)
    private val coverCache = android.util.LruCache<String, ImageBitmap>(64)
    fun getFull(mediaName: String?): ImageBitmap? =
        if (mediaName.isNullOrBlank()) null else fullCache.get(mediaName)
    fun putFull(mediaName: String?, bmp: ImageBitmap?) {
        if (!mediaName.isNullOrBlank() && bmp != null) fullCache.put(mediaName, bmp)
    }
    fun getCover(key: String?): ImageBitmap? =
        if (key.isNullOrBlank()) null else coverCache.get(key)
    fun putCover(key: String?, bmp: ImageBitmap?) {
        if (!key.isNullOrBlank() && bmp != null) coverCache.put(key, bmp)
    }
}


internal suspend fun preloadStatusMedia(ctx: Context, s: GatewayClient.StatusItem) {
    withContext(Dispatchers.IO) {
        val coverKey = s.mediaName ?: s.id
        if (!coverKey.isNullOrBlank() && AyxStatusBitmapCache.getCover(coverKey) == null) {
            decodeThumb(s.thumb)?.let { AyxStatusBitmapCache.putCover(coverKey, it) }
        }
        val name = s.mediaName ?: return@withContext
        if (s.mediaType == "image") {
            if (AyxStatusBitmapCache.getFull(name) == null) {
                var full = StatusMediaCache.localBitmap(ctx, name)?.asImageBitmap()
                if (full == null && !name.startsWith(AyxSync.AYX_MEDIA_PREFIX)) {
                    val bytes = GatewayClient.mediaBytes(name)
                    if (bytes != null && bytes.isNotEmpty()) {
                        runCatching {
                            val target = StatusMediaCache.fileFor(ctx, name)
                            val tmp = File(StatusMediaCache.dir(ctx), target.name + ".tmp")
                            tmp.writeBytes(bytes)
                            tmp.renameTo(target)
                        }
                        full = MediaTools.decodeDisplayBitmap(bytes, 2048)?.asImageBitmap()
                    }
                }
                if (full != null) AyxStatusBitmapCache.putFull(name, full)
            }
        } else if (s.mediaType == "video") {
            if (AyxStatusBitmapCache.getCover(name) == null) {
                loadStatusCover(ctx, s)
            }
            if (AyxStatusBitmapCache.getFull(name) == null) {
                val file = StatusMediaCache.fileFor(ctx, name)
                val hq = if (file.isFile && file.length() > 0L) {
                    statusVideoFrame(1080) { setDataSource(file.absolutePath) }
                } else {
                    statusVideoFrame(1080) {
                        val headers = mutableMapOf<String, String>()
                        GatewayAuth.token()?.let { headers["X-Api-Token"] = it }
                        setDataSource(GatewayClient.mediaUrl(name), headers)
                    }
                }
                if (hq != null) {
                    val img = hq.asImageBitmap()
                    AyxStatusBitmapCache.putFull(name, img)
                    AyxStatusBitmapCache.putCover(name, img)
                }
            }
        }
    }
}


internal fun decodeThumb(b64: String?): ImageBitmap? {
    if (b64.isNullOrEmpty()) return null
    val key = "${b64.length}:${b64.hashCode()}"
    AyxThumbCache.get(key)?.let { return it }
    return runCatching {
        val by = Base64.decode(b64, Base64.DEFAULT)
        BitmapFactory.decodeByteArray(by, 0, by.size)?.asImageBitmap()?.also {
            AyxThumbCache.put(key, it)
        }
    }.getOrNull()
}


internal fun downloadMedia(scope: CoroutineScope, ctx: Context, m: GatewayClient.Msg, onLog: (String) -> Unit) {
    val name = m.mediaName ?: return
    scope.launch {
        val bytes = GatewayClient.mediaBytes(name)
        if (bytes == null) { onLog("turn on Save media (Settings) to download"); return@launch }
        val ok = MediaSaver.save(ctx, bytes, name, m.mediaType ?: "document")
        onLog(if (ok) "saved to $APP_NAME folder" else "save failed")
    }
}


// Chat-media fetch gate: group open used to fire a full download+decode
// for EVERY visible image bubble at once (black boxes + lag). At most 3
// gateway fetches run together; disk cache serves repeats instantly.
private val ayxPreviewFetchGate = Semaphore(3)


/** previewCache put with a hard cap so long group scrolls can't grow
 *  bitmap memory without bound (oldest entries evicted past ~120). */
internal fun putPreview(cache: MutableMap<String, ImageBitmap?>, name: String, bmp: ImageBitmap?) {
    cache[name] = bmp
    if (cache.size > 120) {
        val excess = cache.size - 120
        cache.keys.filter { it != name }.take(excess).forEach { cache.remove(it) }
    }
}


internal suspend fun loadPreview(ctx: Context, m: GatewayClient.Msg): ImageBitmap? {
    val name = m.mediaName ?: return null
    return withContext(Dispatchers.IO) {
        try {
            val file = StatusMediaCache.fileFor(ctx, name)
            val hasLocal = file.isFile && file.length() > 0L
            if (m.mediaType == "video") {
                // Local file first; network frame only as fallback.
                val local = if (hasLocal) statusVideoFrame(540) { setDataSource(file.absolutePath) } else null
                val bmp = local ?: ayxPreviewFetchGate.withPermit {
                    statusVideoFrame(540) {
                        val headers = HashMap<String, String>()
                        GatewayAuth.token()?.let { headers["X-Api-Token"] = it }
                        setDataSource(GatewayClient.mediaUrl(name), headers)
                    }
                }
                bmp?.asImageBitmap()
            } else {
                // Disk cache first (720px downsample: bubble shows ~280dp,
                // the old 1024px full decode was ~3x oversized).
                if (hasLocal) {
                    MediaTools.decodeDisplayBitmap(file, 720)?.asImageBitmap()?.let { return@withContext it }
                }
                ayxPreviewFetchGate.withPermit {
                    // Another bubble may have cached it while we waited.
                    if (file.isFile && file.length() > 0L) {
                        MediaTools.decodeDisplayBitmap(file, 720)?.asImageBitmap()?.let { return@withPermit it }
                    }
                    val bytes = GatewayClient.mediaBytes(name) ?: return@withPermit null
                    runCatching {
                        val tmp = File(StatusMediaCache.dir(ctx), file.name + ".tmp")
                        tmp.writeBytes(bytes)
                        tmp.renameTo(file)
                    }
                    MediaTools.decodeDisplayBitmap(bytes, 720)?.asImageBitmap()
                }
            }
        } catch (e: Exception) { null }
    }
}


/** Small covers for both the status list and quoted replies. */
internal suspend fun loadStatusCover(ctx: Context, s: GatewayClient.StatusItem): ImageBitmap? =
    withContext(Dispatchers.IO) {
        val coverKey = s.mediaName ?: s.id
        AyxStatusBitmapCache.getCover(coverKey)?.let { return@withContext it }
        decodeThumb(s.thumb)?.let {
            AyxStatusBitmapCache.putCover(coverKey, it)
            return@withContext it
        }
        val name = s.mediaName ?: return@withContext null
        if (s.mediaType != "image" && s.mediaType != "video") return@withContext null
        val file = StatusMediaCache.fileFor(ctx, name)
        repeat(3) { attempt ->
            val cover = if (s.mediaType == "video") {
                val local = if (file.isFile) statusVideoFrame { setDataSource(file.absolutePath) } else null
                local ?: statusVideoFrame {
                    val headers = mutableMapOf<String, String>()
                    GatewayAuth.token()?.let { headers["X-Api-Token"] = it }
                    setDataSource(GatewayClient.mediaUrl(name), headers)
                }
            } else {
                val local = if (file.isFile) decodeScaled(file.absolutePath, 256) else null
                local ?: GatewayClient.mediaBytes(name)?.let { bytes ->
                    val opts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                    BitmapFactory.decodeByteArray(bytes, 0, bytes.size, opts)
                    opts.inJustDecodeBounds = false
                    opts.inSampleSize = 1
                    while (maxOf(opts.outWidth, opts.outHeight) / opts.inSampleSize > 512) opts.inSampleSize *= 2
                    BitmapFactory.decodeByteArray(bytes, 0, bytes.size, opts)
                }
            }
            if (cover != null) {
                val img = cover.asImageBitmap()
                AyxStatusBitmapCache.putCover(coverKey, img)
                return@withContext img
            }
            if (attempt < 2) delay(1000L)
        }
        null
    }


private fun statusVideoFrame(maxEdge: Int = 256, source: MediaMetadataRetriever.() -> Unit): android.graphics.Bitmap? {
    val retriever = MediaMetadataRetriever()
    return try {
        retriever.source()
        if (android.os.Build.VERSION.SDK_INT >= 27) {
            retriever.getScaledFrameAtTime(0L, MediaMetadataRetriever.OPTION_CLOSEST_SYNC, maxEdge, maxEdge)
        } else {
            val frame = retriever.getFrameAtTime(0L, MediaMetadataRetriever.OPTION_CLOSEST_SYNC) ?: return null
            val scale = minOf(1f, maxEdge.toFloat() / maxOf(frame.width, frame.height))
            val scaled = android.graphics.Bitmap.createScaledBitmap(frame,
                (frame.width * scale).toInt().coerceAtLeast(1), (frame.height * scale).toInt().coerceAtLeast(1), true)
            if (frame !== scaled) frame.recycle()
            scaled
        }
    } catch (_: Exception) {
        null
    } finally {
        runCatching { retriever.release() }
    }
}


/** Pre-decodes the first unseen/leading media item for the top 12 status senders so StatusViewer opens crisp without thumb blur. */
internal suspend fun prewarmTopStatusBitmaps(ctx: Context, items: List<GatewayClient.StatusItem>) {
    withContext(Dispatchers.IO) {
        items.groupBy { it.sender }.values.take(12).forEach { grp ->
            val target = grp.firstOrNull { it.id != null && !StatusData.isSeen(it.id) } ?: grp.firstOrNull()
            val name = target?.mediaName ?: return@forEach
            if ((target.mediaType == "image" || target.mediaType == "video") && AyxStatusBitmapCache.getFull(name) == null) {
                runCatching { preloadStatusMedia(ctx, target) }
            }
        }
    }
}


internal fun shareMedia(scope: CoroutineScope, ctx: Context, m: GatewayClient.Msg, onLog: (String) -> Unit) {
    val name = m.mediaName ?: return
    scope.launch {
        val bytes = GatewayClient.mediaBytes(name)
        if (bytes == null) { onLog("turn on Save media to share"); return@launch }
        try {
            val uri = withContext(Dispatchers.IO) {
                val dir = File(ctx.cacheDir, "shared").apply { mkdirs() }
                val f = File(dir, name); f.writeBytes(bytes)
                FileProvider.getUriForFile(ctx, "${ctx.packageName}.fileprovider", f)
            }
            val mime = when (m.mediaType) { "image" -> "image/*"; "video" -> "video/*"; "audio" -> "audio/*"; else -> "*/*" }
            val send = Intent(Intent.ACTION_SEND).apply {
                type = mime; putExtra(Intent.EXTRA_STREAM, uri); addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            ctx.startActivity(Intent.createChooser(send, "Share via").addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        } catch (e: Exception) { onLog("share failed: ${e.message}") }
    }
}


internal fun decodeScaled(path: String, maxDim: Int): android.graphics.Bitmap? {
    return try {
        val o1 = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeFile(path, o1)
        var sample = 1
        val big = maxOf(o1.outWidth, o1.outHeight)
        while (big / sample > maxDim) sample *= 2
        val o2 = BitmapFactory.Options().apply { inSampleSize = sample }
        BitmapFactory.decodeFile(path, o2)
    } catch (e: Exception) { null }
}


data class DeviceContact(val name: String, val number: String)


private fun normNumber(raw: String): String {
    var d = raw.filter { it.isDigit() }
    if (d.length == 11 && d.startsWith("0")) d = "91" + d.substring(1)
    else if (d.length == 10) d = "91" + d
    return d
}


internal fun loadContactsCache(ctx: Context): List<DeviceContact> = runCatching {
    val f = File(ctx.filesDir, "wa_contacts_cache.json")
    if (!f.isFile || f.length() == 0L) return emptyList()
    val arr = org.json.JSONArray(f.readText())
    buildList(arr.length()) {
        for (i in 0 until arr.length()) {
            val o = arr.optJSONObject(i) ?: continue
            val n = o.optString("n")
            val p = o.optString("p")
            if (p.length >= 10) add(DeviceContact(n.ifBlank { p }, p))
        }
    }
}.getOrDefault(emptyList())


internal fun saveContactsCache(ctx: Context, list: List<DeviceContact>) {
    runCatching {
        val arr = org.json.JSONArray()
        for (c in list) arr.put(org.json.JSONObject().put("n", c.name).put("p", c.number))
        val tmp = File(ctx.filesDir, "wa_contacts_cache.json.tmp")
        tmp.writeText(arr.toString())
        tmp.renameTo(File(ctx.filesDir, "wa_contacts_cache.json"))
    }
}


internal fun loadDeviceContacts(ctx: Context): List<DeviceContact> {
    val out = ArrayList<DeviceContact>()
    val seen = HashSet<String>()
    try {
        val cur = ctx.contentResolver.query(
            ContactsContract.CommonDataKinds.Phone.CONTENT_URI,
            arrayOf(ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME, ContactsContract.CommonDataKinds.Phone.NUMBER),
            null, null, ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME + " ASC"
        )
        cur?.use { c ->
            val ni = c.getColumnIndex(ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME)
            val pi = c.getColumnIndex(ContactsContract.CommonDataKinds.Phone.NUMBER)
            while (c.moveToNext()) {
                val name = if (ni >= 0) (c.getString(ni) ?: "") else ""
                val raw = if (pi >= 0) (c.getString(pi) ?: "") else ""
                val num = normNumber(raw)
                if (num.length < 10) continue
                if (seen.add(num)) out.add(DeviceContact(name.ifBlank { num }, num))
            }
        }
    } catch (_: Exception) {}
    return out
}


internal fun queryName(ctx: Context, uri: Uri): String? =
    runCatching {
        ctx.contentResolver.query(uri, null, null, null, null)?.use { c ->
            val idx = c.getColumnIndex(OpenableColumns.DISPLAY_NAME)
            if (idx >= 0 && c.moveToFirst()) c.getString(idx) else null
        }
    }.getOrNull()


/** v271 Orion ThemeReveal (original code): tapping a theme card or a
 *  palette swatch grows a circle of the NEW theme's background from the
 *  tap point, washing the new theme over the old one. The theme change
 *  itself is applied only once the circle covers the screen, so there is
 *  no visible pop. */
// v273: Paytm-style theme reveal — the new theme applies IMMEDIATELY and
// is revealed through an expanding circular window from the tap point.
// The overlay is the OLD background with a hole punched in it (EvenOdd
// path), so the screen NEVER flashes a solid full-screen color the way
// the old growing-blob reveal did.
internal object AyxThemeReveal {
    class Reveal(val center: Offset, val oldColor: Color)
    val current = mutableStateOf<Reveal?>(null)
    fun show(center: Offset, oldColor: Color, onCovered: () -> Unit) {
        // Apply the theme change at once — the overlay hole reveals it.
        // A tap during a running reveal just restarts the window.
        onCovered()
        current.value = Reveal(center, oldColor)
    }
}


@Composable
internal fun AyxThemeRevealOverlay() {
    val reveal = AyxThemeReveal.current.value ?: return
    val progress = remember(reveal) { Animatable(0f) }
    LaunchedEffect(reveal) {
        progress.animateTo(1f, tween(550, easing = FastOutSlowInEasing))
        AyxThemeReveal.current.value = null
    }
    // v274: GPU-only circular reveal — the old background lives in a
    // circle that scales up from the tap point (RenderNode transform,
    // no redraw). The old per-frame EvenOdd path fill over the full
    // screen dropped frames on theme change.
    BoxWithConstraints(Modifier.fillMaxSize()) {
        val density = LocalDensity.current
        val maxRpx = with(density) { kotlin.math.hypot(maxWidth.toPx(), maxHeight.toPx()) }
        val dia = with(density) { (maxRpx * 2).toDp() }
        val scale = progress.value.coerceAtLeast(0.001f)
        Box(Modifier
            .size(dia)
            .offset { IntOffset((reveal.center.x - maxRpx).roundToInt(), (reveal.center.y - maxRpx).roundToInt()) }
            .graphicsLayer { scaleX = scale; scaleY = scale }
            .clip(CircleShape)
            .background(reveal.oldColor))
    }
}


/** Captures the center of the element (window coordinates) for the
 *  ThemeReveal. Returns the modifier to attach + a lambda reading the
 *  latest center at tap time. */
@Composable
internal fun rememberAyxTapCenter(): Pair<Modifier, () -> Offset> {
    var center by remember { mutableStateOf(Offset.Zero) }
    val modifier = Modifier.onGloballyPositioned { coords ->
        val size = coords.size
        center = coords.localToWindow(Offset(size.width / 2f, size.height / 2f))
    }
    return modifier to { center }
}


class OptMsg(

    val chat: String,

    val text: String,

    val ts: Long,

    val quotedText: String? = null,

    /** True when the message is queued, NOT sent — shown with a "Queued" banner, never faked as sent. */
    val queued: Boolean = false,
) {
    /** Gateway ne Sent confirm kiya — bubble par turant single tick,
     *  agle poll ka wait nahi (message gaya, tick late dikhta tha). */
    var sent by mutableStateOf(false)
}


/** Ek baar button tap ho gaya to wahi reply-button dobara nahi aayega.
 *  Local prefs me persist (restart ke baad bhi), gateway bhi buttonsUsed
 *  mark karta hai — dono me se ek bhi true ho to button hide. */
object UsedButtons {
    val used = androidx.compose.runtime.mutableStateListOf<String>()
    private var prefs: android.content.SharedPreferences? = null
    fun init(ctx: android.content.Context) {
        if (prefs != null) return
        prefs = ctx.applicationContext.getSharedPreferences("used_buttons", android.content.Context.MODE_PRIVATE)
        used.addAll(prefs?.getStringSet("ids", emptySet()) ?: emptySet())
    }
    fun isUsed(id: String?) = !id.isNullOrBlank() && used.contains(id)
    fun mark(id: String?) {
        if (id.isNullOrBlank() || used.contains(id)) return
        used.add(id)
        prefs?.edit()?.putStringSet("ids", used.takeLast(2000).toSet())?.apply()
    }
    fun unmark(id: String?) {
        if (id.isNullOrBlank()) return
        used.remove(id)
        prefs?.edit()?.putStringSet("ids", used.toSet())?.apply()
    }
}


/**
 * S4: Media (video/photo) currently uploading — shown in chat with a progress
 * indicator like WhatsApp, then replaced by the real message when done.
 */
class UploadingMedia(

    val chat: String,

    val uri: android.net.Uri,

    val type: String, // "video", "image", etc.

    val ts: Long = System.currentTimeMillis(),
)


// v182 (user): app-open send flag — process-level, NOT remember: the
// first GatewayApp composition in this process attempts the sync-state
// send whatever screen opens first (Home, chat detail, or Status).
// Set only on a successful post, so a failed first-open attempt retries
// on the next effect run instead of being lost.
@Volatile
internal var ayxAppOpenSendDone = false


// The empty state is shown after the first messages/chats fetch completes.
internal val ayxChatsFirstLoadDone = mutableStateOf(false)


// Seeded on Dispatchers.IO in initializeApplication (phase 1) before the
// first composition; GatewayApp reads this instead of touching disk.
@Volatile internal var ayxLocalPairedSeed = false

// Adaptive sync-quiet window: Node + Baileys history sync saturates CPU for
// the first 1-2 MINUTES after a cold start (user report 2026-12-13: "app
// start 1-2mins continuously lag, fir smooth"), not just the first 12s the
// old fixed boot-quiet covered. While the gateway's dataRev keeps moving,
// sync is still landing, so non-essential work (presence rotation, network
// DP fetch, status media prefetch, contacts sync, group-subject fetches,
// offscreen Status page composition) waits, and the poll data fetch is
// coalesced. Quiet ends once dataRev has been stable for 6s (and at least
// 20s after registration), capped at 150s from process start so normal
// live behaviour always resumes. Nothing is removed — it all still runs,
// just not on top of the frames the user is trying to scroll.
private val ayxProcessStartMs = android.os.SystemClock.elapsedRealtime()


internal object AyxStartupSyncGate {
    @Volatile private var lastDataRev: Int = Int.MIN_VALUE
    @Volatile private var lastDataRevChangeAt: Long = ayxProcessStartMs
    @Volatile private var registeredAt: Long = 0L

    fun noteStatus(dataRev: Int, registered: Boolean) {
        val now = android.os.SystemClock.elapsedRealtime()
        if (dataRev != lastDataRev) {
            lastDataRev = dataRev
            lastDataRevChangeAt = now
        }
        if (registered) {
            if (registeredAt == 0L) registeredAt = now
        } else if (registeredAt != 0L) {
            // Gateway dropped / restarting: its next sync burst gets a fresh
            // quiet window instead of competing with the UI again.
            registeredAt = 0L
            lastDataRevChangeAt = now
        }
    }

    fun quiet(): Boolean {
        val now = android.os.SystemClock.elapsedRealtime()
        val elapsed = now - ayxProcessStartMs
        if (elapsed >= 150_000L) return false
        if (elapsed < 12_000L) return true
        val regAt = registeredAt
        if (regAt == 0L) return true
        if (now - regAt < 20_000L) return true
        return now - lastDataRevChangeAt < 6_000L
    }
}

/** True while the Home/Status/Settings pager is moving. Non-urgent network
 * image loads wait for settle instead of competing with the swipe. */
internal object AyxInteractionGate {
    @Volatile var pagerScrolling: Boolean = false
}


internal fun ayxBootQuiet(): Boolean = AyxStartupSyncGate.quiet()


// v297: instant chat list from the local disk cache (ChatCache) — the
// chats NO LONGER reload from the network on every launch.
// ayxChatsCacheReady: the disk-cache read finished (empty or not).
// ayxCachedMessages / ayxCachedChats: the last good lists from disk;
// GatewayApp seeds its lists from these so the first frame already
// shows chats. ayxPollLoaded: the first live poll fetch finished —
// the cache must never overwrite live data that arrived first.
internal val ayxChatsCacheReady = mutableStateOf(false)

internal val ayxCachedMessages = mutableStateOf(listOf<GatewayClient.Msg>())

internal val ayxCachedChats = mutableStateOf(listOf<GatewayClient.ChatInfo>())

// Seeded on Dispatchers.IO in initializeApplication so the first composition
// never JSON-parses the status cache on the main thread.
internal val ayxCachedStatuses = mutableStateOf(listOf<GatewayClient.StatusItem>())

internal var ayxPollLoaded = false
