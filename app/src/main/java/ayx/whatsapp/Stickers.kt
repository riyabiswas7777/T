package ayx.whatsapp

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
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
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.net.HttpURLConnection
import java.net.URL
import java.security.MessageDigest
import kotlin.math.PI
import kotlin.math.sin

// ---------------------------------------------------------------------------
// Sticker Models: Official WhatsApp / WhatsApp Web Style
// ---------------------------------------------------------------------------

data class NotoStickerSpec(
    val hex: String,
    val emoji: String,
    val label: String,
    val animStyle: String = "bounce",
)

data class WaSavedSticker(
    val key: String,       // mediaName or file hash
    val fileName: String,  // local file in files/stickers/fav/ or MediaCache
    val isFav: Boolean,
    val mediaName: String? = null,
)

data class CustomStickerItem(
    val id: String,
    val filePath: String,
)

object OfficialStickerCatalog {
    val reactions = listOf(
        NotoStickerSpec("1f602", "\uD83D\uDE02", "Laugh", "bounce"),
        NotoStickerSpec("1f923", "\uD83E\uDD23", "ROFL", "wobble"),
        NotoStickerSpec("1f62d", "\uD83D\uDE2D", "Cry", "bounce"),
        NotoStickerSpec("1f60d", "\uD83D\uDE0D", "Love Eyes", "pulse"),
        NotoStickerSpec("1f970", "\uD83E\uDD70", "Hearts", "pulse"),
        NotoStickerSpec("1f60e", "\uD83D\uDE0E", "Cool", "wobble"),
        NotoStickerSpec("1f97a", "\uD83E\uDD7A", "Please", "bounce"),
        NotoStickerSpec("1f618", "\uD83D\uDE18", "Kiss", "pulse"),
        NotoStickerSpec("1f92f", "\uD83E\uDD2F", "Mind Blown", "pulse"),
        NotoStickerSpec("1f631", "\uD83D\uDE31", "OMG", "wobble"),
        NotoStickerSpec("1f621", "\uD83D\uDE21", "Angry", "wobble"),
        NotoStickerSpec("1f914", "\uD83E\uDD14", "Think", "wobble"),
        NotoStickerSpec("1f440", "\uD83D\uDC40", "Eyes", "wobble"),
        NotoStickerSpec("1f480", "\uD83D\uDC80", "Dead", "bounce"),
        NotoStickerSpec("1f605", "\uD83D\uDE05", "Sweat", "bounce"),
        NotoStickerSpec("1f917", "\uD83E\uDD17", "Hug", "pulse"),
    )

    val love = listOf(
        NotoStickerSpec("2764", "\u2764\uFE0F", "Heart", "pulse"),
        NotoStickerSpec("1f496", "\uD83D\uDC96", "Sparkle Heart", "pulse"),
        NotoStickerSpec("1f498", "\uD83D\uDC98", "Cupid", "pulse"),
        NotoStickerSpec("1f48b", "\uD83D\uDC8B", "Kiss Mark", "pulse"),
        NotoStickerSpec("1f494", "\uD83D\uDC94", "Heartbreak", "wobble"),
        NotoStickerSpec("1f339", "\uD83C\uDF39", "Rose", "wobble"),
        NotoStickerSpec("1f60a", "\uD83D\uDE0A", "Blush", "bounce"),
        NotoStickerSpec("1f91e", "\uD83E\uDD1E", "Fingers", "bounce"),
    )

    val party = listOf(
        NotoStickerSpec("1f525", "\uD83D\uDD25", "Fire", "pulse"),
        NotoStickerSpec("1f389", "\uD83C\uDF89", "Party", "wobble"),
        NotoStickerSpec("1f973", "\uD83E\uDD73", "Celebrate", "bounce"),
        NotoStickerSpec("1f44d", "\uD83D\uDC4D", "Thumbs Up", "bounce"),
        NotoStickerSpec("1f44f", "\uD83D\uDC4F", "Clap", "bounce"),
        NotoStickerSpec("1f64f", "\uD83D\uDE4F", "Namaste", "pulse"),
        NotoStickerSpec("1f4af", "\uD83D\uDCAF", "100", "pulse"),
        NotoStickerSpec("2728", "\u2728", "Sparkles", "pulse"),
        NotoStickerSpec("1f382", "\uD83C\uDF82", "Birthday", "bounce"),
        NotoStickerSpec("1f942", "\uD83E\uDD42", "Cheers", "wobble"),
        NotoStickerSpec("1f680", "\uD83D\uDE80", "Rocket", "bounce"),
        NotoStickerSpec("1f4aa", "\uD83D\uDCAA", "Strong", "bounce"),
    )

    val allSpecs: List<NotoStickerSpec> = reactions + love + party
    fun byHex(hex: String): NotoStickerSpec? = allSpecs.firstOrNull { it.hex == hex }
}

// ---------------------------------------------------------------------------
// Persistent Disk Store: Noto WebP Cache + Favorites + Recents + Custom
// ---------------------------------------------------------------------------

object StickerStore {
    private const val PREF = "ayx_stickers_v2"
    private const val KEY_RECENTS = "recents"
    private const val KEY_FAVS = "favorites"
    private const val KEY_CUSTOM = "custom_items"
    private const val MAX_RECENTS = 24
    private const val MAX_CUSTOM = 24

    val version = mutableIntStateOf(0)

    private fun rootDir(ctx: Context): File = File(ctx.filesDir, "stickers").apply { if (!exists()) mkdirs() }
    private fun notoDir(ctx: Context): File = File(rootDir(ctx), "noto").apply { if (!exists()) mkdirs() }
    private fun favDir(ctx: Context): File = File(rootDir(ctx), "fav").apply { if (!exists()) mkdirs() }
    private fun customDir(ctx: Context): File = File(rootDir(ctx), "custom").apply { if (!exists()) mkdirs() }

    fun notoFile(ctx: Context, hex: String): File = File(notoDir(ctx), "$hex.webp")

    /** Ensures a cached animated Noto WebP file exists (downloads Google Noto 512.webp, offline animated fallback). */
    suspend fun ensureNotoStickerFile(ctx: Context, spec: NotoStickerSpec): File? = withContext(Dispatchers.IO) {
        val f = notoFile(ctx, spec.hex)
        if (f.isFile && f.length() > 64L) return@withContext f
        val downloaded = runCatching {
            val url = URL("https://fonts.gstatic.com/s/e/notoemoji/latest/${spec.hex}/512.webp")
            val c = (url.openConnection() as HttpURLConnection).apply {
                connectTimeout = 5000
                readTimeout = 8000
            }
            if (c.responseCode in 200..299) {
                val b = c.inputStream.use { it.readBytes() }
                if (b.size in 128..1_200_000 && b.size >= 12 &&
                    String(b, 0, 4, Charsets.US_ASCII) == "RIFF" &&
                    String(b, 8, 4, Charsets.US_ASCII) == "WEBP"
                ) b else null
            } else null
        }.getOrNull()
        val finalBytes = downloaded ?: renderAnimatedEmojiWebP(spec.emoji, spec.animStyle)
            ?: renderStaticEmojiWebP(spec.emoji)
            ?: return@withContext null
        runCatching {
            val tmp = File(notoDir(ctx), f.name + ".tmp")
            tmp.writeBytes(finalBytes)
            tmp.renameTo(f)
        }
        if (f.isFile && f.length() > 0L) f else null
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
        // Avoid duplicating identical bytes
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

    fun removeFavoriteByKey(ctx: Context, key: String) {
        val arr = readJsonArr(ctx, KEY_FAVS)
        val out = JSONArray()
        for (i in 0 until arr.length()) {
            val o = arr.optJSONObject(i) ?: continue
            if (o.optString("key") == key) {
                runCatching { File(favDir(ctx), o.optString("file")).delete() }
            } else out.put(o)
        }
        writeJsonArr(ctx, KEY_FAVS, out)
    }

    // ---- Custom Stickers ----

    fun customList(ctx: Context): List<CustomStickerItem> {
        val arr = readJsonArr(ctx, KEY_CUSTOM)
        val out = ArrayList<CustomStickerItem>(arr.length())
        for (i in 0 until arr.length()) {
            val o = arr.optJSONObject(i) ?: continue
            val p = o.optString("path")
            if (p.isNotBlank() && File(p).let { it.isFile && it.length() > 0L }) {
                out.add(CustomStickerItem(o.optString("id", p), p))
            }
        }
        return out
    }

    suspend fun addCustomFromUri(ctx: Context, uri: String): CustomStickerItem? = withContext(Dispatchers.IO) {
        val bytes = uriToStickerWebP(ctx, uri) ?: return@withContext null
        val id = "c_" + System.currentTimeMillis()
        val f = File(customDir(ctx), "$id.webp")
        val tmp = File(customDir(ctx), "$id.tmp")
        tmp.writeBytes(bytes)
        tmp.renameTo(f)
        val arr = readJsonArr(ctx, KEY_CUSTOM)
        val out = JSONArray().apply {
            put(JSONObject().put("id", id).put("path", f.absolutePath))
            for (i in 0 until arr.length().coerceAtMost(MAX_CUSTOM - 1)) {
                arr.optJSONObject(i)?.let { put(it) }
            }
        }
        writeJsonArr(ctx, KEY_CUSTOM, out)
        CustomStickerItem(id, f.absolutePath)
    }

    fun removeCustom(ctx: Context, id: String) {
        val arr = readJsonArr(ctx, KEY_CUSTOM)
        val out = JSONArray()
        for (i in 0 until arr.length()) {
            val o = arr.optJSONObject(i) ?: continue
            if (o.optString("id") == id) runCatching { File(o.optString("path")).delete() }
            else out.put(o)
        }
        writeJsonArr(ctx, KEY_CUSTOM, out)
    }

    // ---- Recents ----

    fun recordRecent(ctx: Context, token: String) {
        val arr = readJsonArr(ctx, KEY_RECENTS)
        val out = JSONArray().apply { put(token) }
        for (i in 0 until arr.length()) {
            val s = arr.optString(i)
            if (s.isNotBlank() && s != token && out.length() < MAX_RECENTS) out.put(s)
        }
        writeJsonArr(ctx, KEY_RECENTS, out)
    }

    fun recents(ctx: Context): List<String> {
        val arr = readJsonArr(ctx, KEY_RECENTS)
        return (0 until arr.length()).mapNotNull { arr.optString(it).takeIf { s -> s.isNotBlank() } }
    }
}

// ---------------------------------------------------------------------------
// WhatsApp-style Sticker Picker Drawer
// ---------------------------------------------------------------------------

@Composable
fun StickerPickerDrawer(
    chatMessages: List<GatewayClient.Msg>,
    onSendWebP: (bytes: ByteArray, isAnimated: Boolean, recentToken: String?) -> Unit,
    onAddCustom: () -> Unit,
    onClose: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    val storeVer = StickerStore.version.intValue

    // Tabs: 0 = Recent, 1 = WA Saved & Chat Stickers, 2 = Reactions, 3 = Love, 4 = Party, 5 = Custom
    var tab by remember { mutableIntStateOf(1) }

    val favs = remember(storeVer) { StickerStore.favoriteList(ctx) }
    val customItems = remember(storeVer) { StickerStore.customList(ctx) }
    val recentTokens = remember(storeVer) { StickerStore.recents(ctx) }

    // Collect unique cached WhatsApp stickers from this chat + recent chats
    val waChatStickers = remember(chatMessages, storeVer) {
        val seenNames = HashSet<String>()
        val favKeys = favs.mapNotNullTo(HashSet()) { it.mediaName ?: it.key }
        val collected = ArrayList<WaSavedSticker>()
        for (m in chatMessages) {
            if (m.mediaType != "sticker" || m.deleted) continue
            val mn = m.mediaName ?: continue
            if (!seenNames.add(mn) || mn in favKeys) continue
            val f = StatusMediaCache.fileFor(ctx, mn)
            if (f.isFile && f.length() > 0L) {
                collected.add(WaSavedSticker(key = mn, fileName = f.absolutePath, isFav = false, mediaName = mn))
            }
        }
        favs + collected
    }

    LaunchedEffect(Unit) {
        if (recentTokens.isNotEmpty() && tab == 1 && waChatStickers.isEmpty()) tab = 0
        else if (waChatStickers.isEmpty()) tab = 2
    }

    val dark = MaterialTheme.colorScheme.background.luminance() < 0.5f
    val liquid = AyxNaviSettings.liquidGlass.value
    val drawerShape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp)

    var busyKey by remember { mutableStateOf<String?>(null) }

    fun sendFileSticker(file: File, token: String?) {
        if (busyKey != null) return
        busyKey = file.absolutePath
        scope.launch {
            try {
                val bytes = withContext(Dispatchers.IO) { runCatching { file.readBytes() }.getOrNull() }
                if (bytes != null && bytes.isNotEmpty()) {
                    val anim = countAnimatedWebPFrames(bytes) > 1
                    onSendWebP(bytes, anim, token)
                }
            } finally {
                busyKey = null
            }
        }
    }

    fun sendNotoSticker(spec: NotoStickerSpec) {
        if (busyKey != null) return
        busyKey = spec.hex
        scope.launch {
            try {
                val f = StickerStore.ensureNotoStickerFile(ctx, spec) ?: return@launch
                val bytes = withContext(Dispatchers.IO) { runCatching { f.readBytes() }.getOrNull() } ?: return@launch
                val anim = countAnimatedWebPFrames(bytes) > 1
                onSendWebP(bytes, anim, "noto:${spec.hex}")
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
                if (liquid) Modifier.ayxGlass(drawerShape, headerGate = false, cornerDp = 24.dp)
                else Modifier
                    .background(
                        if (dark) Color(0xFF12151B).copy(alpha = 0.96f)
                        else MaterialTheme.colorScheme.surfaceContainerHigh
                    )
                    .border(BorderStroke(0.7.dp, MaterialTheme.colorScheme.onSurface.copy(alpha = 0.10f)), drawerShape)
            )
    ) {
        // Tab bar row (Official WhatsApp-style category strip + close button)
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
                        Triple(2, null, "\uD83D\uDE02 Reactions"),
                        Triple(3, null, "\u2764\uFE0F Love"),
                        Triple(4, null, "\uD83C\uDF89 Party"),
                        Triple(5, Icons.Filled.Add, "Custom"),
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
                        if (icon != null) {
                            AyxIcon(
                                icon,
                                label,
                                tint = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(16.dp),
                            )
                        }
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

        // Content Grid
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
                            if (tok.startsWith("noto:")) {
                                val spec = OfficialStickerCatalog.byHex(tok.removePrefix("noto:"))
                                if (spec != null) {
                                    NotoStickerCell(spec, sending = busyKey == spec.hex) { sendNotoSticker(spec) }
                                }
                            } else if (tok.startsWith("file:")) {
                                val path = tok.removePrefix("file:")
                                val f = File(path)
                                if (f.isFile && f.length() > 0L) {
                                    FileStickerCell(f, sending = busyKey == path, onClick = { sendFileSticker(f, tok) })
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
                            FileStickerCell(
                                file = f,
                                sending = busyKey == item.fileName,
                                isFav = item.isFav,
                                onClick = { sendFileSticker(f, "file:${f.absolutePath}") },
                            )
                        }
                    }
                }
            }

            2, 3, 4 -> {
                val list = when (tab) {
                    2 -> OfficialStickerCatalog.reactions
                    3 -> OfficialStickerCatalog.love
                    else -> OfficialStickerCatalog.party
                }
                LazyVerticalGrid(
                    columns = GridCells.Fixed(4),
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(10.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    items(list, key = { it.hex }) { spec ->
                        NotoStickerCell(spec, sending = busyKey == spec.hex) { sendNotoSticker(spec) }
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
    sending: Boolean,
    isFav: Boolean = false,
    onClick: () -> Unit,
) {
    val thumb = remember(file.absolutePath) {
        runCatching { BitmapFactory.decodeFile(file.absolutePath)?.asImageBitmap() }.getOrNull()
    }
    Box(
        Modifier
            .size(74.dp)
            .clip(RoundedCornerShape(16.dp))
            .clickable(enabled = !sending, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        AnimatedStickerImage(
            file = file,
            fallbackBitmap = thumb,
            modifier = Modifier.fillMaxSize().padding(4.dp),
        )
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
private fun NotoStickerCell(
    spec: NotoStickerSpec,
    sending: Boolean,
    onClick: () -> Unit,
) {
    val ctx = LocalContext.current
    var file by remember(spec.hex) {
        val f = StickerStore.notoFile(ctx, spec.hex)
        mutableStateOf<File?>(if (f.isFile && f.length() > 64L) f else null)
    }
    LaunchedEffect(spec.hex) {
        if (file == null) {
            file = StickerStore.ensureNotoStickerFile(ctx, spec)
        }
    }
    val f = file
    Box(
        Modifier
            .size(74.dp)
            .clip(RoundedCornerShape(16.dp))
            .clickable(enabled = !sending, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        if (f != null && f.isFile && f.length() > 0L) {
            AnimatedStickerImage(file = f, modifier = Modifier.fillMaxSize().padding(6.dp))
        } else {
            // Instant animated emoji fallback while WebP downloads/renders on disk
            val inf = rememberInfiniteTransition(label = "notoFallback")
            val phase by inf.animateFloat(
                0f, 1f,
                infiniteRepeatable(tween(900, easing = LinearEasing), RepeatMode.Restart),
                label = "notoFallbackPhase",
            )
            val s = 0.92f + 0.10f * sin(phase * 2f * PI.toFloat())
            Text(
                spec.emoji,
                fontSize = 36.sp,
                modifier = Modifier.graphicsLayer { scaleX = s; scaleY = s },
            )
        }
        if (sending) {
            CircularProgressIndicator(Modifier.size(22.dp), strokeWidth = 2.dp)
        }
    }
}
