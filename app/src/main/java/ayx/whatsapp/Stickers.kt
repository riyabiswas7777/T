package ayx.whatsapp

import android.content.Context
import android.graphics.BitmapFactory
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.EmojiEmotions
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.io.FileInputStream
import java.security.MessageDigest

// ---------------------------------------------------------------------------
// Sticker Models: Official WhatsApp Synced + Custom + Animated Mascots
// ---------------------------------------------------------------------------

data class WaSavedSticker(
    val key: String,       // mediaName or file hash
    val fileName: String,  // local file in files/stickers/fav/ or StatusMediaCache
    val isFav: Boolean,
    val mediaName: String? = null,
)

data class CustomStickerItem(
    val id: String,
    val filePath: String,
)

// ---------------------------------------------------------------------------
// Persistent Disk Store: Mascot Packs + Favorites + Recents + Custom
// ---------------------------------------------------------------------------

object StickerStore {
    private const val PREF = "ayx_stickers_v2"
    private const val KEY_RECENTS = "recents"
    private const val KEY_FAVS = "favorites"
    private const val KEY_CUSTOM = "custom_items"
    private const val MAX_RECENTS = 24
    private const val MAX_CUSTOM = 24

    val version = mutableIntStateOf(0)

    private val hashCache = java.util.concurrent.ConcurrentHashMap<String, String>()
    private val failedMedia = java.util.concurrent.ConcurrentHashMap<String, Long>()
    private const val FAILED_TTL_MS = 5L * 60L * 1000L

    fun isMediaFailed(name: String): Boolean {
        val t = failedMedia[name] ?: return false
        if (System.currentTimeMillis() - t > FAILED_TTL_MS) {
            failedMedia.remove(name)
            return false
        }
        return true
    }
    fun markMediaFailed(name: String) { failedMedia[name] = System.currentTimeMillis() }
    fun clearMediaFailed(name: String) { failedMedia.remove(name) }

    private fun rootDir(ctx: Context): File = File(ctx.filesDir, "stickers").apply { if (!exists()) mkdirs() }
    private fun packDir(ctx: Context): File {
        // Purge broken ANMF=0x05 packs_v2 cache automatically once
        val oldDir = File(rootDir(ctx), "packs_v2")
        if (oldDir.exists()) runCatching { oldDir.deleteRecursively() }
        return File(rootDir(ctx), "packs_v3").apply { if (!exists()) mkdirs() }
    }
    private fun favDir(ctx: Context): File = File(rootDir(ctx), "fav").apply { if (!exists()) mkdirs() }
    private fun customDir(ctx: Context): File = File(rootDir(ctx), "custom").apply { if (!exists()) mkdirs() }

    fun mascotFile(ctx: Context, id: String): File = File(packDir(ctx), "$id.webp")

    /** Returns fast cached SHA-1 hex digest of a local sticker file's bytes for deduplication. */
    fun fileSha1Hex(f: File): String? {
        if (!f.isFile || f.length() == 0L) return null
        val cacheKey = "${f.absolutePath}:${f.length()}:${f.lastModified()}"
        hashCache[cacheKey]?.let { return it }
        val h = runCatching {
            val md = MessageDigest.getInstance("SHA-1")
            FileInputStream(f).use { inp ->
                val buf = ByteArray(8192)
                while (true) {
                    val n = inp.read(buf)
                    if (n <= 0) break
                    md.update(buf, 0, n)
                }
            }
            md.digest().joinToString("") { "%02x".format(it) }.take(16)
        }.getOrNull() ?: return null
        if (hashCache.size > 600) hashCache.clear()
        hashCache[cacheKey] = h
        return h
    }

    /** Generates & caches an animated mascot WebP sticker on disk. */
    suspend fun ensureMascotStickerFile(ctx: Context, spec: MascotStickerSpec): File? = withContext(Dispatchers.Default) {
        val f = mascotFile(ctx, spec.id)
        if (f.isFile && f.length() > 64L) return@withContext f
        val bytes = renderMascotStickerWebP(spec) ?: return@withContext null
        withContext(Dispatchers.IO) {
            runCatching {
                val tmp = File(packDir(ctx), f.name + ".tmp")
                tmp.writeBytes(bytes)
                tmp.renameTo(f)
            }
        }
        if (f.isFile && f.length() > 64L) f else null
    }

    // ---- Favorites (Starred WhatsApp stickers) ----

    private fun sha1Hex(bytes: ByteArray): String =
        MessageDigest.getInstance("SHA-1").digest(bytes).joinToString("") { "%02x".format(it) }.take(16)

    private fun readJsonArr(ctx: Context, key: String): JSONArray {
        val raw = ctx.getSharedPreferences(PREF, Context.MODE_PRIVATE).getString(key, "[]") ?: "[]"
        return runCatching { JSONArray(raw) }.getOrDefault(JSONArray())
    }

    private fun writeJsonArr(ctx: Context, key: String, arr: JSONArray) {
        ctx.getSharedPreferences(PREF, Context.MODE_PRIVATE).edit().putString(key, arr.toString()).apply()
        version.intValue++
    }

    fun favoriteList(ctx: Context): List<WaSavedSticker> {
        val arr = readJsonArr(ctx, KEY_FAVS)
        val out = ArrayList<WaSavedSticker>(arr.length())
        for (i in 0 until arr.length()) {
            val o = arr.optJSONObject(i) ?: continue
            val fn = o.optString("file")
            if (fn.isBlank()) continue
            val f = File(favDir(ctx), fn)
            if (f.isFile && f.length() > 0L) {
                out.add(WaSavedSticker(key = o.optString("key", fn), fileName = f.absolutePath, isFav = true, mediaName = o.optString("mediaName").ifBlank { null }))
            }
        }
        return out
    }

    fun isMessageFavorited(ctx: Context, mediaName: String?): Boolean {
        if (mediaName.isNullOrBlank()) return false
        val arr = readJsonArr(ctx, KEY_FAVS)
        for (i in 0 until arr.length()) {
            val o = arr.optJSONObject(i) ?: continue
            if (o.optString("mediaName") == mediaName || o.optString("key") == mediaName) return true
        }
        return false
    }

    suspend fun toggleFavoriteFromChat(ctx: Context, m: GatewayClient.Msg): Boolean = withContext(Dispatchers.IO) {
        val mn = m.mediaName ?: return@withContext false
        val arr = readJsonArr(ctx, KEY_FAVS)
        val newArr = JSONArray()
        var removed = false
        for (i in 0 until arr.length()) {
            val o = arr.optJSONObject(i) ?: continue
            if (o.optString("mediaName") == mn || o.optString("key") == mn) {
                runCatching { File(favDir(ctx), o.optString("file")).delete() }
                removed = true
            } else {
                newArr.put(o)
            }
        }
        if (removed) {
            writeJsonArr(ctx, KEY_FAVS, newArr)
            return@withContext false
        }
        val src = StatusMediaCache.fileFor(ctx, mn)
        val bytes = if (src.isFile && src.length() > 0L) runCatching { src.readBytes() }.getOrNull()
        else GatewayClient.mediaBytes(mn)
        if (bytes == null || bytes.isEmpty()) return@withContext false
        val hash = sha1Hex(bytes)
        for (i in 0 until arr.length()) {
            val o = arr.optJSONObject(i) ?: continue
            if (o.optString("hash") == hash) {
                o.put("mediaName", mn)
                writeJsonArr(ctx, KEY_FAVS, arr)
                return@withContext true
            }
        }
        val fn = "fav_$hash.webp"
        val dest = File(favDir(ctx), fn)
        val tmp = File(favDir(ctx), "$fn.tmp")
        tmp.writeBytes(bytes)
        tmp.renameTo(dest)
        val item = JSONObject().put("key", mn).put("mediaName", mn).put("hash", hash).put("file", fn)
        val prepended = JSONArray().apply {
            put(item)
            for (i in 0 until arr.length()) put(arr.optJSONObject(i))
        }
        writeJsonArr(ctx, KEY_FAVS, prepended)
        true
    }

    // ---- Custom Stickers ----

    fun customList(ctx: Context): List<CustomStickerItem> {
        val arr = readJsonArr(ctx, KEY_CUSTOM)
        val out = ArrayList<CustomStickerItem>(arr.length())
        for (i in 0 until arr.length()) {
            val o = arr.optJSONObject(i) ?: continue
            val fn = o.optString("file")
            if (fn.isBlank()) continue
            val f = File(customDir(ctx), fn)
            if (f.isFile && f.length() > 0L) {
                out.add(CustomStickerItem(o.optString("id", fn), f.absolutePath))
            }
        }
        return out
    }

    suspend fun addCustomFromUri(ctx: Context, uriString: String): Boolean = withContext(Dispatchers.IO) {
        val bytes = uriToStickerWebP(ctx, uriString) ?: return@withContext false
        val hash = sha1Hex(bytes)
        val fn = "cus_$hash.webp"
        val dest = File(customDir(ctx), fn)
        val tmp = File(customDir(ctx), "$fn.tmp")
        tmp.writeBytes(bytes)
        tmp.renameTo(dest)
        val arr = readJsonArr(ctx, KEY_CUSTOM)
        val out = JSONArray()
        out.put(JSONObject().put("id", hash).put("file", fn))
        for (i in 0 until arr.length()) {
            val o = arr.optJSONObject(i) ?: continue
            if (o.optString("id") != hash && out.length() < MAX_CUSTOM) out.put(o)
        }
        writeJsonArr(ctx, KEY_CUSTOM, out)
        true
    }

    fun removeCustom(ctx: Context, id: String) {
        val arr = readJsonArr(ctx, KEY_CUSTOM)
        val out = JSONArray()
        for (i in 0 until arr.length()) {
            val o = arr.optJSONObject(i) ?: continue
            if (o.optString("id") == id) runCatching { File(customDir(ctx), o.optString("file")).delete() }
            else out.put(o)
        }
        writeJsonArr(ctx, KEY_CUSTOM, out)
    }

    // ---- Recents ("pack:<id>" | "file:<path>") ----

    private fun tokenContentHash(ctx: Context, token: String): String? = when {
        token.startsWith("pack:") -> {
            val id = token.removePrefix("pack:")
            fileSha1Hex(mascotFile(ctx, id)) ?: token
        }
        token.startsWith("file:") -> {
            val f = File(token.removePrefix("file:"))
            fileSha1Hex(f) ?: token
        }
        else -> token
    }

    fun recentTokens(ctx: Context): List<String> {
        val arr = readJsonArr(ctx, KEY_RECENTS)
        val out = ArrayList<String>(arr.length())
        val seenHashes = HashSet<String>()
        for (i in 0 until arr.length()) {
            val t = arr.optString(i)
            if (t.isBlank() || t.startsWith("noto:")) continue
            if (t.startsWith("file:")) {
                val f = File(t.removePrefix("file:"))
                if (!f.isFile || f.length() == 0L) continue
            }
            val h = tokenContentHash(ctx, t) ?: t
            if (seenHashes.add(h)) out.add(t)
        }
        return out
    }

    fun recordRecent(ctx: Context, token: String) {
        if (token.isBlank() || token.startsWith("noto:")) return
        val newHash = tokenContentHash(ctx, token)
        val arr = readJsonArr(ctx, KEY_RECENTS)
        val out = JSONArray().apply { put(token) }
        val seenHashes = HashSet<String>().apply { if (newHash != null) add(newHash) }
        for (i in 0 until arr.length()) {
            val t = arr.optString(i)
            if (t.isBlank() || t == token || t.startsWith("noto:")) continue
            val h = tokenContentHash(ctx, t) ?: t
            if (seenHashes.add(h) && out.length() < MAX_RECENTS) out.put(t)
        }
        writeJsonArr(ctx, KEY_RECENTS, out)
    }
}

private fun isWebpFile(f: File): Boolean = runCatching {
    if (!f.isFile || f.length() < 16L) return@runCatching false
    if (f.name.endsWith(".webp", ignoreCase = true)) return@runCatching true
    FileInputStream(f).use { inp ->
        val hdr = ByteArray(12)
        inp.read(hdr) == 12 &&
            String(hdr, 0, 4, Charsets.US_ASCII) == "RIFF" &&
            String(hdr, 8, 4, Charsets.US_ASCII) == "WEBP"
    }
}.getOrDefault(false)

// ---------------------------------------------------------------------------
// WhatsApp / WhatsApp Web Style Sticker Picker Drawer
// ---------------------------------------------------------------------------

@Composable
fun StickerPickerDrawer(
    chatMessages: List<GatewayClient.Msg>,
    globalStickerMessages: List<GatewayClient.Msg> = emptyList(),
    onSendWebP: (bytes: ByteArray, isAnimated: Boolean, recentToken: String?) -> Unit,
    onAddCustom: () -> Unit,
    onClose: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    val storeVer = StickerStore.version.intValue
    val dark = MaterialTheme.colorScheme.background.luminance() < 0.5f
    val liquid = AyxNaviSettings.liquidGlass.value
    val drawerShape = RoundedCornerShape(24.dp)

    val recentTokens = remember(storeVer) { StickerStore.recentTokens(ctx) }
    val favs = remember(storeVer) { StickerStore.favoriteList(ctx) }
    val customItems = remember(storeVer) { StickerStore.customList(ctx) }

    var downloadRev by remember { mutableIntStateOf(0) }
    var retryTick by remember { mutableIntStateOf(0) }
    val failedNames = remember { mutableStateMapOf<String, Boolean>() }

    // Collect ALL unique WhatsApp stickers (deduplicated by content SHA-1 hash so
    // sending/receiving the same sticker multiple times never shows repeats).
    // Note: keep downloadRev out of the download-launcher key so completing one
    // batch never restarts downloading dead/404 stickers in a tight loop.
    val waChatStickers = remember(chatMessages, globalStickerMessages, favs, storeVer, downloadRev) {
        val seenNames = HashSet<String>()
        val seenHashes = HashSet<String>()
        val list = ArrayList<WaSavedSticker>()
        for (fav in favs) {
            val ff = File(fav.fileName)
            val fh = StickerStore.fileSha1Hex(ff)
            if (fh != null && !seenHashes.add(fh)) continue
            fav.mediaName?.let { seenNames.add(it) }
            seenNames.add(fav.key)
            list.add(fav)
        }
        val combinedMsgs = (chatMessages + globalStickerMessages)
            .filter { it.mediaType == "sticker" && !it.deleted && !it.mediaName.isNullOrBlank() }
            .sortedByDescending { it.ts }
        for (m in combinedMsgs) {
            val mn = m.mediaName ?: continue
            if (!seenNames.add(mn)) continue
            val f = StatusMediaCache.fileFor(ctx, mn)
            if (f.isFile && f.length() > 0L) {
                val fh = StickerStore.fileSha1Hex(f)
                if (fh != null && !seenHashes.add(fh)) continue
            }
            list.add(WaSavedSticker(key = mn, fileName = f.absolutePath, isFav = false, mediaName = mn))
        }
        // Fallback scan of StatusMediaCache for any unique WebP stickers from other/archived history
        StatusMediaCache.dir(ctx).listFiles()
            ?.filter { !it.name.endsWith(".tmp") && isWebpFile(it) }
            ?.sortedByDescending { it.lastModified() }
            ?.forEach { f ->
                if (list.size < 160 && seenNames.add(f.name)) {
                    val fh = StickerStore.fileSha1Hex(f)
                    if (fh == null || seenHashes.add(fh)) {
                        list.add(WaSavedSticker(key = f.name, fileName = f.absolutePath, isFav = false, mediaName = f.name))
                    }
                }
            }
        list
    }

    // Concurrent bounded sticker downloads with fast timeout + per-item failure tracking.
    // Prevents infinite spinners on expired/404 WhatsApp stickers and updates tiles as each arrives.
    val missingMediaNames = remember(waChatStickers, retryTick) {
        waChatStickers
            .mapNotNull { item ->
                val mn = item.mediaName ?: return@mapNotNull null
                val f = File(item.fileName)
                if (f.isFile && f.length() > 0L) null else mn
            }
            .distinct()
            .filter { !StickerStore.isMediaFailed(it) }
            .take(48)
    }
    LaunchedEffect(missingMediaNames, retryTick) {
        if (missingMediaNames.isEmpty()) return@LaunchedEffect
        val gate = Semaphore(4)
        withContext(Dispatchers.IO) {
            coroutineScope {
                missingMediaNames.map { mn ->
                    async {
                        gate.withPermit {
                            val f = StatusMediaCache.fileFor(ctx, mn)
                            if (f.isFile && f.length() > 0L) {
                                StickerStore.clearMediaFailed(mn)
                                withContext(Dispatchers.Main) {
                                    failedNames.remove(mn)
                                    downloadRev++
                                }
                                return@withPermit
                            }
                            val bytes = withTimeoutOrNull(12_000L) {
                                runCatching { GatewayClient.mediaBytes(mn) }.getOrNull()
                            }
                            if (bytes != null && bytes.isNotEmpty()) {
                                val saved = runCatching {
                                    val tmp = File(StatusMediaCache.dir(ctx), f.name + ".tmp")
                                    tmp.writeBytes(bytes)
                                    tmp.renameTo(f)
                                    true
                                }.getOrDefault(false)
                                if (saved) {
                                    StickerStore.clearMediaFailed(mn)
                                    withContext(Dispatchers.Main) {
                                        failedNames.remove(mn)
                                        downloadRev++
                                    }
                                    return@withPermit
                                }
                            }
                            StickerStore.markMediaFailed(mn)
                            withContext(Dispatchers.Main) {
                                failedNames[mn] = true
                            }
                        }
                    }
                }.awaitAll()
            }
        }
    }

    // Default to WhatsApp tab when user has WA stickers, else Mochi mascot pack
    var tab by remember {
        mutableIntStateOf(if (recentTokens.isNotEmpty()) 0 else if (waChatStickers.isNotEmpty()) 1 else 2)
    }
    var busyKey by remember { mutableStateOf<String?>(null) }

    fun sendFileSticker(file: File, token: String?, mediaName: String? = null) {
        if (busyKey != null) return
        busyKey = file.absolutePath
        scope.launch {
            try {
                val bytes = withContext(Dispatchers.IO) {
                    if (file.isFile && file.length() > 0L) {
                        runCatching { file.readBytes() }.getOrNull()
                    } else if (!mediaName.isNullOrBlank()) {
                        val dl = runCatching { GatewayClient.mediaBytes(mediaName) }.getOrNull()
                        if (dl != null && dl.isNotEmpty()) {
                            runCatching {
                                val tmp = File(StatusMediaCache.dir(ctx), file.name + ".tmp")
                                tmp.writeBytes(dl)
                                tmp.renameTo(file)
                            }
                            downloadRev++
                        }
                        dl
                    } else null
                }
                if (bytes != null && bytes.isNotEmpty()) {
                    val anim = countAnimatedWebPFrames(bytes) > 1
                    onSendWebP(bytes, anim, token)
                }
            } finally {
                busyKey = null
            }
        }
    }

    fun sendMascotSticker(spec: MascotStickerSpec) {
        if (busyKey != null) return
        busyKey = spec.id
        scope.launch {
            try {
                val f = StickerStore.ensureMascotStickerFile(ctx, spec) ?: return@launch
                val bytes = withContext(Dispatchers.IO) { runCatching { f.readBytes() }.getOrNull() } ?: return@launch
                val anim = countAnimatedWebPFrames(bytes) > 1
                onSendWebP(bytes, anim, "pack:${spec.id}")
            } finally {
                busyKey = null
            }
        }
    }

    Column(
        modifier
            .fillMaxWidth()
            .height(316.dp)
            .clip(drawerShape)
            .then(
                if (liquid) Modifier
                    .background(
                        if (dark) Color(0xFF0A0D14).copy(alpha = 0.88f)
                        else Color(0xFFF3F6FB).copy(alpha = 0.90f),
                        drawerShape,
                    )
                    .ayxGlass(drawerShape, headerGate = false, cornerDp = 24.dp, blurOverrideDp = 28)
                else Modifier
                    .background(
                        if (dark) Color(0xFF12151B).copy(alpha = 0.96f)
                        else MaterialTheme.colorScheme.surfaceContainerHigh
                    )
                    .border(BorderStroke(0.7.dp, MaterialTheme.colorScheme.onSurface.copy(alpha = 0.10f)), drawerShape)
            )
    ) {
        Row(
            Modifier
                .fillMaxWidth()
                .padding(horizontal = 10.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            LazyRow(
                Modifier.weight(1f),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                items(
                    listOf(
                        Triple(0, Icons.Filled.Schedule, "Recent"),
                        Triple(1, Icons.Filled.Star, "WhatsApp"),
                        Triple(2, Icons.Filled.EmojiEmotions, "Mochi"),
                        Triple(3, Icons.Filled.Favorite, "Paws"),
                        Triple(4, Icons.Filled.Add, "Custom"),
                    ),
                    key = { it.first },
                ) { (idx, icon, label) ->
                    val selected = tab == idx
                    Row(
                        Modifier
                            .clip(RoundedCornerShape(16.dp))
                            .background(
                                if (selected) MaterialTheme.colorScheme.primary.copy(alpha = 0.18f)
                                else Color.Transparent
                            )
                            .clickable { tab = idx }
                            .padding(horizontal = 11.dp, vertical = 7.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp),
                    ) {
                        AyxIcon(
                            icon,
                            label,
                            tint = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(16.dp),
                        )
                        Text(
                            Lang.t(label),
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                            color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
            IconButton(onClick = onClose, modifier = Modifier.size(34.dp)) {
                AyxIcon(Icons.Filled.Close, Lang.t("Close"), modifier = Modifier.size(18.dp))
            }
        }

        when (tab) {
            0 -> {
                if (recentTokens.isEmpty()) {
                    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            AyxIcon(Icons.Filled.Schedule, null, tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f), modifier = Modifier.size(36.dp))
                            Spacer(Modifier.height(6.dp))
                            Text(Lang.t("Recently used stickers appear here"), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                } else {
                    LazyVerticalGrid(
                        columns = GridCells.Fixed(4),
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(10.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        items(recentTokens, key = { it }) { tok ->
                            if (tok.startsWith("pack:")) {
                                val spec = AyxMascotCatalog.byId(tok.removePrefix("pack:"))
                                if (spec != null) {
                                    MascotStickerCell(spec, sending = busyKey == spec.id) { sendMascotSticker(spec) }
                                }
                            } else if (tok.startsWith("file:")) {
                                val path = tok.removePrefix("file:")
                                val f = File(path)
                                if (f.isFile && f.length() > 0L) {
                                    FileStickerCell(f, downloadRev = downloadRev, sending = busyKey == path, onClick = { sendFileSticker(f, tok) })
                                }
                            }
                        }
                    }
                }
            }

            1 -> {
                if (waChatStickers.isEmpty()) {
                    Box(Modifier.fillMaxSize().padding(20.dp), contentAlignment = Alignment.Center) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            AyxIcon(Icons.Filled.EmojiEmotions, null, tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.55f), modifier = Modifier.size(38.dp))
                            Text(
                                Lang.t("Tap or long-press any WhatsApp sticker to save it here"),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                } else {
                    LazyVerticalGrid(
                        columns = GridCells.Fixed(4),
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(10.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        items(waChatStickers, key = { it.key + ":" + it.isFav }) { item ->
                            val f = File(item.fileName)
                            val mn = item.mediaName
                            val isFailed = mn != null && !f.isFile && (failedNames[mn] == true || StickerStore.isMediaFailed(mn))
                            FileStickerCell(
                                file = f,
                                downloadRev = downloadRev,
                                sending = busyKey == item.fileName,
                                isFav = item.isFav,
                                failed = isFailed,
                                onRetry = {
                                    if (mn != null) {
                                        StickerStore.clearMediaFailed(mn)
                                        failedNames.remove(mn)
                                        retryTick++
                                    }
                                },
                                onClick = {
                                    if (isFailed && mn != null) {
                                        StickerStore.clearMediaFailed(mn)
                                        failedNames.remove(mn)
                                        retryTick++
                                    } else {
                                        sendFileSticker(f, "file:${f.absolutePath}", mediaName = mn)
                                    }
                                },
                            )
                        }
                    }
                }
            }

            2, 3 -> {
                val list = if (tab == 2) AyxMascotCatalog.mochi else AyxMascotCatalog.paws
                LazyVerticalGrid(
                    columns = GridCells.Fixed(4),
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(10.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    items(list, key = { it.id }) { spec ->
                        MascotStickerCell(spec, sending = busyKey == spec.id) { sendMascotSticker(spec) }
                    }
                }
            }

            else -> {
                LazyVerticalGrid(
                    columns = GridCells.Fixed(4),
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(10.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    item(key = "_add_custom") {
                        Box(
                            Modifier
                                .size(74.dp)
                                .clip(RoundedCornerShape(16.dp))
                                .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.12f))
                                .border(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.35f), RoundedCornerShape(16.dp))
                                .clickable { onAddCustom() },
                            contentAlignment = Alignment.Center,
                        ) {
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                AyxIcon(Icons.Filled.Add, "Create", tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(26.dp))
                                Text(Lang.t("Create"), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.SemiBold)
                            }
                        }
                    }
                    items(customItems, key = { it.id }) { cs ->
                        val f = File(cs.filePath)
                        Box(
                            Modifier
                                .size(74.dp)
                                .clip(RoundedCornerShape(16.dp))
                                .clickable { sendFileSticker(f, "file:${f.absolutePath}") },
                            contentAlignment = Alignment.Center,
                        ) {
                            AnimatedStickerImage(file = f, modifier = Modifier.fillMaxSize().padding(4.dp))
                            if (busyKey == cs.filePath) {
                                CircularProgressIndicator(Modifier.size(22.dp), strokeWidth = 2.dp)
                            }
                            Box(
                                Modifier
                                    .align(Alignment.TopEnd)
                                    .padding(2.dp)
                                    .size(20.dp)
                                    .clip(CircleShape)
                                    .background(Color.Black.copy(alpha = 0.55f))
                                    .clickable { StickerStore.removeCustom(ctx, cs.id) },
                                contentAlignment = Alignment.Center,
                            ) {
                                AyxIcon(Icons.Filled.Close, "remove", tint = Color.White, modifier = Modifier.size(12.dp))
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun FileStickerCell(
    file: File,
    downloadRev: Int = 0,
    sending: Boolean,
    isFav: Boolean = false,
    failed: Boolean = false,
    onRetry: () -> Unit = {},
    onClick: () -> Unit,
) {
    var readyFile by remember(file.absolutePath, downloadRev) {
        mutableStateOf(if (file.isFile && file.length() > 0L) file else null)
    }
    var thumb by remember(file.absolutePath, downloadRev) { mutableStateOf<ImageBitmap?>(null) }
    var decodeFailed by remember(file.absolutePath, downloadRev) { mutableStateOf(false) }
    LaunchedEffect(file.absolutePath, downloadRev) {
        val f = file.takeIf { it.isFile && it.length() > 0L }
        readyFile = f
        if (f != null && thumb == null) {
            val bmp = withContext(Dispatchers.IO) {
                runCatching { BitmapFactory.decodeFile(f.absolutePath)?.asImageBitmap() }.getOrNull()
            }
            thumb = bmp
            if (bmp == null && !isWebpFile(f)) decodeFailed = true
        }
    }
    val showRetry = (failed || decodeFailed) && readyFile == null
    Box(
        Modifier
            .size(74.dp)
            .clip(RoundedCornerShape(16.dp))
            .background(if (showRetry) MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.45f) else Color.Transparent)
            .clickable(enabled = !sending, onClick = if (showRetry) onRetry else onClick),
        contentAlignment = Alignment.Center,
    ) {
        if (readyFile != null || thumb != null) {
            AnimatedStickerImage(
                file = readyFile,
                fallbackBitmap = thumb,
                modifier = Modifier.fillMaxSize().padding(4.dp),
            )
        } else if (showRetry) {
            Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(2.dp)) {
                AyxIcon(Icons.Filled.Refresh, Lang.t("Retry"), tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.78f), modifier = Modifier.size(18.dp))
                Text(Lang.t("Retry"), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.72f))
            }
        } else {
            CircularProgressIndicator(Modifier.size(18.dp), strokeWidth = 1.8.dp)
        }
        if (isFav) {
            Box(
                Modifier
                    .align(Alignment.BottomEnd)
                    .padding(3.dp)
                    .size(16.dp)
                    .clip(CircleShape)
                    .background(Color.Black.copy(alpha = 0.55f)),
                contentAlignment = Alignment.Center,
            ) {
                AyxIcon(Icons.Filled.Star, null, tint = Color(0xFFFFD54F), modifier = Modifier.size(11.dp))
            }
        }
        if (sending) {
            CircularProgressIndicator(Modifier.size(22.dp), strokeWidth = 2.dp)
        }
    }
}

@Composable
private fun MascotStickerCell(
    spec: MascotStickerSpec,
    sending: Boolean,
    onClick: () -> Unit,
) {
    val ctx = LocalContext.current
    var file by remember(spec.id) {
        val f = StickerStore.mascotFile(ctx, spec.id)
        mutableStateOf<File?>(if (f.isFile && f.length() > 64L) f else null)
    }
    LaunchedEffect(spec.id) {
        if (file == null) {
            file = StickerStore.ensureMascotStickerFile(ctx, spec)
        }
    }
    val f = file
    Box(
        Modifier
            .size(74.dp)
            .clip(RoundedCornerShape(16.dp))
            .clickable(enabled = !sending && f != null, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        if (f != null && f.isFile && f.length() > 64L) {
            AnimatedStickerImage(file = f, modifier = Modifier.fillMaxSize().padding(3.dp))
        } else {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                CircularProgressIndicator(Modifier.size(18.dp), strokeWidth = 1.8.dp)
                Spacer(Modifier.height(3.dp))
                Text(spec.label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        if (sending) {
            CircularProgressIndicator(Modifier.size(22.dp), strokeWidth = 2.dp)
        }
    }
}
