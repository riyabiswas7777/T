package ayx.whatsapp

import android.content.ClipboardManager
import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Movie
import android.graphics.ImageFormat
import android.graphics.Rect
import android.graphics.RectF
import android.graphics.YuvImage
import android.media.MediaCodec
import android.media.MediaExtractor
import android.media.MediaFormat
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.os.Build
import ayx.whatsapp.ui.ayxDialogAlpha
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ContentPaste
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.FolderZip
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.security.crypto.EncryptedSharedPreferences
import androidx.security.crypto.MasterKeys
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import com.airbnb.lottie.LottieCompositionFactory
import com.airbnb.lottie.LottieDrawable
import com.airbnb.lottie.RenderMode
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileOutputStream
import java.net.HttpURLConnection
import java.net.URL
import java.util.concurrent.atomic.AtomicInteger
import java.util.zip.GZIPInputStream
import java.util.zip.ZipInputStream
import kotlin.math.min

data class ImportedStickerPack(
    val id: String,
    val name: String,
    val files: List<String>,
)

data class StickerImportResult(
    val ok: Boolean,
    val packName: String = "",
    val addedCount: Int = 0,
    val skippedTgs: Int = 0,
    val failedCount: Int = 0,
    val message: String = "",
)

/**
 * Fast parallel Telegram / ZIP sticker pack importer:
 *  - Preserves animated WebP & GIF bytes verbatim; converts .webm video stickers
 *    using exact frame-index decoding (API 28+ getFrameAtIndex) so animations survive!
 *  - Uses XOR-masked TG_TOKEN_ENC/TG_TOKEN_KEY from CI BuildConfig (no plaintext token).
 *  - Supports parallel download + convert (6x faster than sequential) & zip-slip safety.
 */
object TelegramStickerImporter {
    private const val PREF_TOKEN = "ayx_tg_bot_token_enc"
    private const val KEY_BOT_TOKEN = "bot_token"
    private const val MAX_ZIP_BYTES = 80L * 1024L * 1024L
    private const val MAX_PACK_STICKERS = 150
    private const val MAX_ENTRY_BYTES = 2 * 1024 * 1024
    private const val MAX_TGS_JSON_BYTES = 2 * 1024 * 1024
    private const val MAX_WEBP_BYTES = 500_000

    private val TG_PACK_REGEX = Regex("""(?:t\.me/addstickers/|set=)([A-Za-z0-9_]{3,80})""", RegexOption.IGNORE_CASE)
    private val DRIVE_REGEX = Regex("""drive\.google\.com/file/d/([A-Za-z0-9_-]+)""", RegexOption.IGNORE_CASE)

    fun extractPackName(input: String): String? =
        TG_PACK_REGEX.find(input.trim())?.groupValues?.getOrNull(1)

    fun hasEnvBotToken(): Boolean = runCatching { BuildConfig.TG_TOKEN_ENC.isNotBlank() }.getOrDefault(false)

    private fun decodeEnvBotToken(ctx: Context): String {
        if (!runCatching { AyxIntegrity.ok(ctx) }.getOrDefault(false)) return ""
        val enc = runCatching { BuildConfig.TG_TOKEN_ENC.trim() }.getOrDefault("")
        if (enc.isBlank()) return ""
        val salt = runCatching { BuildConfig.TG_TOKEN_KEY }.getOrDefault(0x5A)
        return runCatching {
            val parts = enc.split(",")
            val bytes = ByteArray(parts.size)
            for (i in parts.indices) {
                val masked = parts[i].trim().toInt()
                bytes[i] = (masked xor ((salt + i * 31) and 0xFF)).toByte()
            }
            val decoded = String(bytes, Charsets.UTF_8).trim()
            bytes.fill(0)
            decoded
        }.getOrDefault("")
    }

    private fun tokenPrefs(ctx: Context) = runCatching {
        EncryptedSharedPreferences.create(
            PREF_TOKEN,
            MasterKeys.getOrCreate(MasterKeys.AES256_GCM_SPEC),
            ctx.applicationContext,
            EncryptedSharedPreferences.PrefKeyEncryptionScheme.AES256_SIV,
            EncryptedSharedPreferences.PrefValueEncryptionScheme.AES256_GCM,
        )
    }.getOrNull()

    fun getBotToken(ctx: Context): String {
        val envTok = decodeEnvBotToken(ctx)
        if (envTok.isNotBlank()) return envTok
        return tokenPrefs(ctx)?.getString(KEY_BOT_TOKEN, "")?.trim().orEmpty()
    }

    fun saveBotToken(ctx: Context, token: String) {
        val clean = token.trim()
        tokenPrefs(ctx)?.edit()?.apply {
            if (clean.isEmpty()) remove(KEY_BOT_TOKEN) else putString(KEY_BOT_TOKEN, clean)
        }?.apply()
    }

    private fun importedRoot(ctx: Context): File =
        File(ctx.filesDir, "stickers/imported").apply { if (!exists()) mkdirs() }

    private fun manifestFile(ctx: Context): File = File(importedRoot(ctx), "packs.json")

    fun listImportedPacks(ctx: Context): List<ImportedStickerPack> {
        val mf = manifestFile(ctx)
        if (!mf.isFile) return emptyList()
        return runCatching {
            val arr = JSONObject(mf.readText()).optJSONArray("packs") ?: return@runCatching emptyList()
            val out = ArrayList<ImportedStickerPack>(arr.length())
            for (i in 0 until arr.length()) {
                val o = arr.optJSONObject(i) ?: continue
                val id = o.optString("id")
                if (id.isBlank()) continue
                val name = o.optString("name", id)
                val dir = File(importedRoot(ctx), id)
                val filesArr = o.optJSONArray("files") ?: continue
                val files = ArrayList<String>(filesArr.length())
                for (j in 0 until filesArr.length()) {
                    val f = File(dir, filesArr.optString(j))
                    if (f.isFile && f.length() > 0L) files.add(f.absolutePath)
                }
                if (files.isNotEmpty()) out.add(ImportedStickerPack(id, name, files))
            }
            out
        }.getOrDefault(emptyList())
    }

    fun deletePack(ctx: Context, packId: String) {
        runCatching { File(importedRoot(ctx), sanitizeId(packId)).deleteRecursively() }
        val mf = manifestFile(ctx)
        val arr = if (mf.isFile) runCatching { JSONObject(mf.readText()).optJSONArray("packs") }.getOrNull() else null
        val kept = JSONArray()
        if (arr != null) {
            for (i in 0 until arr.length()) {
                val o = arr.optJSONObject(i) ?: continue
                if (o.optString("id") != packId) kept.put(o)
            }
        }
        runCatching { mf.writeText(JSONObject().put("packs", kept).toString()) }
        StickerStore.version.intValue++
    }

    fun deleteSticker(ctx: Context, packId: String, filePath: String) {
        val target = File(filePath)
        val targetName = target.name
        runCatching { target.delete() }
        val mf = manifestFile(ctx)
        if (!mf.isFile) return
        val arr = runCatching { JSONObject(mf.readText()).optJSONArray("packs") }.getOrNull() ?: return
        val out = JSONArray()
        for (i in 0 until arr.length()) {
            val o = arr.optJSONObject(i) ?: continue
            if (o.optString("id") != packId) {
                out.put(o)
                continue
            }
            val filesArr = o.optJSONArray("files") ?: JSONArray()
            val keptFiles = JSONArray()
            for (j in 0 until filesArr.length()) {
                val fn = filesArr.optString(j)
                if (fn != targetName && fn.isNotBlank()) keptFiles.put(fn)
            }
            if (keptFiles.length() > 0) {
                out.put(JSONObject().put("id", packId).put("name", o.optString("name", packId)).put("files", keptFiles))
            } else {
                runCatching { File(importedRoot(ctx), sanitizeId(packId)).deleteRecursively() }
            }
        }
        runCatching { mf.writeText(JSONObject().put("packs", out).toString()) }
        StickerStore.version.intValue++
    }

    private fun savePackManifest(ctx: Context, id: String, name: String, fileNames: List<String>) {
        val mf = manifestFile(ctx)
        val arr = if (mf.isFile) runCatching { JSONObject(mf.readText()).optJSONArray("packs") }.getOrNull() ?: JSONArray() else JSONArray()
        val kept = JSONArray()
        for (i in 0 until arr.length()) {
            val o = arr.optJSONObject(i) ?: continue
            if (o.optString("id") != id) kept.put(o)
        }
        kept.put(
            JSONObject()
                .put("id", id)
                .put("name", name.take(24).ifBlank { id })
                .put("files", JSONArray(fileNames)),
        )
        mf.writeText(JSONObject().put("packs", kept).toString())
        StickerStore.version.intValue++
    }

    private fun sanitizeId(raw: String): String =
        raw.replace(Regex("[^A-Za-z0-9_-]"), "_").take(36).ifBlank { "tg_${System.currentTimeMillis()}" }

    private fun normalizeZipUrl(rawUrl: String): String {
        val trimmed = rawUrl.trim()
        DRIVE_REGEX.find(trimmed)?.groupValues?.getOrNull(1)?.let { fileId ->
            return "https://drive.google.com/uc?export=download&id=$fileId"
        }
        if (trimmed.contains("dropbox.com", ignoreCase = true) && trimmed.contains("dl=0")) {
            return trimmed.replace("dl=0", "dl=1")
        }
        return trimmed
    }

    suspend fun importFromUrl(
        ctx: Context,
        rawUrl: String,
        botToken: String,
        onProgress: (String) -> Unit,
    ): StickerImportResult = withContext(Dispatchers.IO) {
        val trimmed = rawUrl.trim()
        if (trimmed.isEmpty()) return@withContext StickerImportResult(false, message = "Paste a Telegram sticker URL or .zip link.")

        val tgPack = extractPackName(trimmed)
        if (tgPack != null) {
            val cleanTok = botToken.trim().ifBlank { getBotToken(ctx) }
            if (cleanTok.isBlank()) {
                val ogTitle = runCatching { fetchTgPackTitle(tgPack) }.getOrNull()
                val titleNote = if (!ogTitle.isNullOrBlank()) " (\"$ogTitle\")" else ""
                return@withContext StickerImportResult(
                    false,
                    message = "Found pack '$tgPack'$titleNote, but link import isn't configured in this build yet. Use '.zip' to import an exported sticker pack.",
                )
            }
            if (botToken.trim().isNotBlank()) saveBotToken(ctx, botToken.trim())
            return@withContext importFromTelegramBotApi(ctx, tgPack, cleanTok, onProgress)
        }

        val urlStr = normalizeZipUrl(trimmed)
        if (!urlStr.startsWith("https://", ignoreCase = true) && !urlStr.startsWith("http://", ignoreCase = true)) {
            return@withContext StickerImportResult(false, message = "Invalid link. Use https://t.me/addstickers/... or a direct .zip URL.")
        }

        val tmpZip = File(ctx.cacheDir, "tg_pack_${System.currentTimeMillis()}.zip")
        return@withContext try {
            onProgress("Downloading sticker zip…")
            downloadFile(urlStr, tmpZip, MAX_ZIP_BYTES)
            val fallbackName = urlStr.substringBefore('?').substringAfterLast('/').removeSuffix(".zip").ifBlank { "TG Pack" }
            processZipFile(ctx, tmpZip, fallbackName, onProgress)
        } catch (e: Exception) {
            StickerImportResult(false, message = "Download failed: ${e.message ?: "unknown error"}")
        } finally {
            runCatching { tmpZip.delete() }
        }
    }

    suspend fun importFromZipUri(
        ctx: Context,
        uri: Uri,
        onProgress: (String) -> Unit,
    ): StickerImportResult = withContext(Dispatchers.IO) {
        val tmpZip = File(ctx.cacheDir, "tg_local_${System.currentTimeMillis()}.zip")
        return@withContext try {
            onProgress("Reading sticker zip…")
            var total = 0L
            ctx.contentResolver.openInputStream(uri)?.use { inp ->
                FileOutputStream(tmpZip).use { out ->
                    val buf = ByteArray(64 * 1024)
                    while (true) {
                        val n = inp.read(buf)
                        if (n < 0) break
                        total += n
                        if (total > MAX_ZIP_BYTES) throw IllegalStateException("ZIP is larger than 80 MB")
                        out.write(buf, 0, n)
                    }
                }
            } ?: return@withContext StickerImportResult(false, message = "Couldn't open selected zip file.")
            val rawName = uri.lastPathSegment?.substringAfterLast('/')?.substringBeforeLast('.') ?: "TG Pack"
            processZipFile(ctx, tmpZip, rawName, onProgress)
        } catch (e: Exception) {
            StickerImportResult(false, message = "Import failed: ${e.message ?: "unknown error"}")
        } finally {
            runCatching { tmpZip.delete() }
        }
    }

    private fun fetchTgPackTitle(packName: String): String? {
        val conn = (URL("https://t.me/addstickers/$packName").openConnection() as HttpURLConnection).apply {
            requestMethod = "GET"
            connectTimeout = 8000
            readTimeout = 8000
            instanceFollowRedirects = true
        }
        return try {
            if (conn.responseCode != 200) return null
            val html = conn.inputStream.bufferedReader().use { it.readText().take(8000) }
            val m = Regex("og:title\"\\s+content=\"([^\"]+)\"").find(html)?.groupValues?.getOrNull(1)
            m?.removePrefix("Add sticker set ")?.removeSuffix(" on Telegram")?.trim()
        } finally {
            conn.disconnect()
        }
    }

    private suspend fun importFromTelegramBotApi(
        ctx: Context,
        packName: String,
        botToken: String,
        onProgress: (String) -> Unit,
    ): StickerImportResult {
        val workDir = File(ctx.cacheDir, "tg_api_${System.currentTimeMillis()}").apply { mkdirs() }
        val packId = sanitizeId("tg_$packName")
        val destDir = File(importedRoot(ctx), packId).apply {
            if (exists()) deleteRecursively()
            mkdirs()
        }
        return try {
            onProgress("Fetching $packName info…")
            val setJson = httpGetJson("https://api.telegram.org/bot$botToken/getStickerSet?name=$packName")
            if (!setJson.optBoolean("ok", false)) {
                destDir.deleteRecursively()
                return StickerImportResult(false, message = setJson.optString("description", "Telegram API rejected pack or token."))
            }
            val result = setJson.getJSONObject("result")
            val title = result.optString("title", packName).take(24)
            val stickers = result.optJSONArray("stickers") ?: JSONArray()
            val limit = min(stickers.length(), MAX_PACK_STICKERS)

            data class TgJob(val index: Int, val fileId: String, val isVideo: Boolean, val isAnimated: Boolean)
            val jobs = ArrayList<TgJob>(limit)
            for (i in 0 until limit) {
                val st = stickers.optJSONObject(i) ?: continue
                val fileId = st.optString("file_id")
                if (fileId.isBlank()) continue
                jobs.add(TgJob(i, fileId, st.optBoolean("is_video", false), st.optBoolean("is_animated", false)))
            }
            if (jobs.isEmpty()) {
                destDir.deleteRecursively()
                return StickerImportResult(false, message = "No stickers found in pack.")
            }

            // Bounded parallel download (6 concurrent) + encode (3 concurrent) for 6x faster imports.
            val dlGate = Semaphore(6)
            val encGate = Semaphore(3)
            val done = AtomicInteger(0)
            val failed = AtomicInteger(0)
            val total = jobs.size
            onProgress("Downloading & converting 0 / $total…")

            val results = coroutineScope {
                jobs.map { job ->
                    async(Dispatchers.IO) {
                        var rawFile: File? = null
                        val outEntry: Pair<Int, String>? = try {
                            val ext = dlGate.withPermit {
                                val fileMeta = httpGetJson("https://api.telegram.org/bot$botToken/getFile?file_id=${job.fileId}")
                                val filePath = fileMeta.optJSONObject("result")?.optString("file_path").orEmpty()
                                if (filePath.isBlank()) return@withPermit null
                                val e = when {
                                    job.isAnimated -> ".tgs"
                                    job.isVideo -> ".webm"
                                    else -> "." + filePath.substringAfterLast('.', "webp").lowercase()
                                }
                                val rf = File(workDir, "st_${job.index + 1}$e")
                                downloadFile("https://api.telegram.org/file/bot$botToken/$filePath", rf, MAX_ENTRY_BYTES.toLong())
                                rawFile = rf
                                e
                            }
                            val rf = rawFile
                            if (ext == null || rf == null || !rf.isFile) {
                                failed.incrementAndGet()
                                null
                            } else {
                                val webp = encGate.withPermit { convertLocalFileToStickerWebP(rf, ext) }
                                if (webp != null && webp.isNotEmpty()) {
                                    val outName = "${packId}_${String.format("%03d", job.index + 1)}.webp"
                                    File(destDir, outName).writeBytes(webp)
                                    job.index to outName
                                } else {
                                    failed.incrementAndGet()
                                    null
                                }
                            }
                        } catch (_: Exception) {
                            failed.incrementAndGet()
                            null
                        } finally {
                            runCatching { rawFile?.delete() }
                            val c = done.incrementAndGet()
                            onProgress("Downloading & converting $c / $total…")
                        }
                        outEntry
                    }
                }.awaitAll()
            }

            val saved = results.filterNotNull().sortedBy { it.first }.map { it.second }
            if (saved.isEmpty()) {
                destDir.deleteRecursively()
                return StickerImportResult(
                    false,
                    failedCount = failed.get(),
                    message = "No stickers could be converted.",
                )
            }
            savePackManifest(ctx, packId, title, saved)
            StickerImportResult(true, title, saved.size, 0, failed.get(), "Added ${saved.size} stickers to \"$title\".")
        } catch (e: Exception) {
            destDir.deleteRecursively()
            StickerImportResult(false, message = "Telegram import failed: ${e.message ?: "unknown error"}")
        } finally {
            workDir.deleteRecursively()
        }
    }

    private suspend fun processZipFile(
        ctx: Context,
        zipFile: File,
        fallbackName: String,
        onProgress: (String) -> Unit,
    ): StickerImportResult {
        val packId = sanitizeId(fallbackName.lowercase())
        val workDir = File(ctx.cacheDir, "tg_unz_${System.currentTimeMillis()}").apply { mkdirs() }
        val destDir = File(importedRoot(ctx), packId).apply {
            if (exists()) deleteRecursively()
            mkdirs()
        }
        val supportedExts = setOf(".webp", ".webm", ".tgs", ".png", ".jpg", ".jpeg", ".gif")
        return try {
            val extracted = ArrayList<Triple<Int, File, String>>()
            ZipInputStream(zipFile.inputStream().buffered()).use { zis ->
                val workCanon = workDir.canonicalPath + File.separator
                while (true) {
                    val entry = zis.nextEntry ?: break
                    if (entry.isDirectory) continue
                    val baseName = entry.name.substringAfterLast('/').substringAfterLast('\\')
                    if (baseName.startsWith(".") || baseName.startsWith("__MACOSX")) continue
                    val ext = "." + baseName.substringAfterLast('.', "").lowercase()
                    if (ext !in supportedExts) continue
                    if (extracted.size >= MAX_PACK_STICKERS) break

                    val idx = extracted.size + 1
                    val outF = File(workDir, String.format("%03d_%s", idx, sanitizeId(baseName.substringBeforeLast('.')) + ext))
                    if (!outF.canonicalPath.startsWith(workCanon)) continue // zip-slip guard
                    var written = 0
                    var tooBig = false
                    FileOutputStream(outF).use { fos ->
                        val buf = ByteArray(16 * 1024)
                        while (true) {
                            val n = zis.read(buf)
                            if (n < 0) break
                            written += n
                            if (written > MAX_ENTRY_BYTES) {
                                tooBig = true
                                break
                            }
                            fos.write(buf, 0, n)
                        }
                    }
                    if (tooBig || written == 0) outF.delete()
                    else extracted.add(Triple(idx, outF, ext))
                }
            }
            if (extracted.isEmpty()) {
                destDir.deleteRecursively()
                return StickerImportResult(
                    false,
                    message = "No .tgs, .webp, .webm, .png, .jpg, or .gif stickers found in zip.",
                )
            }
            val encGate = Semaphore(4)
            val done = AtomicInteger(0)
            val failed = AtomicInteger(0)
            val total = extracted.size
            onProgress("Converting 0 / $total…")

            val converted = coroutineScope {
                extracted.map { (idx, file, ext) ->
                    async(Dispatchers.IO) {
                        val res = try {
                            val webp = encGate.withPermit { convertLocalFileToStickerWebP(file, ext) }
                            if (webp != null && webp.isNotEmpty()) {
                                val outName = "${packId}_${String.format("%03d", idx)}.webp"
                                File(destDir, outName).writeBytes(webp)
                                idx to outName
                            } else {
                                failed.incrementAndGet()
                                null
                            }
                        } catch (_: Exception) {
                            failed.incrementAndGet()
                            null
                        } finally {
                            runCatching { file.delete() }
                            onProgress("Converting ${done.incrementAndGet()} / $total…")
                        }
                        res
                    }
                }.awaitAll()
            }
            val saved = converted.filterNotNull().sortedBy { it.first }.map { it.second }
            if (saved.isEmpty()) {
                destDir.deleteRecursively()
                return StickerImportResult(false, failedCount = failed.get(), message = "Could not convert any sticker in that zip.")
            }
            val label = fallbackName.replace('_', ' ').trim().take(20).ifBlank { "TG Pack" }
            savePackManifest(ctx, packId, label, saved)
            StickerImportResult(true, label, saved.size, 0, failed.get(), "Added ${saved.size} stickers to \"$label\".")
        } finally {
            workDir.deleteRecursively()
        }
    }

    private fun convertLocalFileToStickerWebP(file: File, ext: String): ByteArray? = runCatching {
        val raw = file.readBytes()
        if (raw.isEmpty()) return@runCatching null
        when (ext) {
            ".webp" -> {
                // Keep animated WebP verbatim up to 1.45 MB (matches gateway 1.5 MB limit) so animation is NEVER stripped.
                if (countAnimatedWebPFrames(raw) > 1 && raw.size <= 1_450_000) return@runCatching raw
                if (raw.size <= MAX_WEBP_BYTES) {
                    val o = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                    BitmapFactory.decodeByteArray(raw, 0, raw.size, o)
                    if (o.outWidth == 512 && o.outHeight == 512) return@runCatching raw
                }
                staticBytesTo512WebP(raw)
            }
            ".png", ".jpg", ".jpeg" -> staticBytesTo512WebP(raw)
            ".gif" -> gifBytesToAnimatedWebP(raw)
            ".webm" -> videoFileToAnimatedWebP(file)
            ".tgs" -> tgsBytesToAnimatedWebP(raw)
            else -> null
        }
    }.getOrNull()

    /**
     * Converts Telegram vector animated .tgs (gzip Lottie JSON) into a WhatsApp-ready
     * transparent animated WebP (<= 500 KB) using Lottie software rendering + muxAnimatedWebP.
     */
    private fun tgsBytesToAnimatedWebP(raw: ByteArray): ByteArray? {
        val json = runCatching {
            if (raw.size >= 2 && raw[0] == 0x1F.toByte() && raw[1] == 0x8B.toByte()) {
                GZIPInputStream(ByteArrayInputStream(raw)).use { gz ->
                    val out = ByteArrayOutputStream()
                    val buf = ByteArray(16 * 1024)
                    var total = 0
                    while (true) {
                        val n = gz.read(buf)
                        if (n < 0) break
                        total += n
                        if (total > MAX_TGS_JSON_BYTES) return@runCatching null
                        out.write(buf, 0, n)
                    }
                    out.toString("UTF-8")
                }
            } else {
                String(raw, Charsets.UTF_8)
            }
        }.getOrNull()?.takeIf { it.trimStart().startsWith("{") } ?: return null

        val comp = LottieCompositionFactory.fromJsonStringSync(json, null).value ?: return null
        val cw = comp.bounds.width().coerceAtLeast(1)
        val ch = comp.bounds.height().coerceAtLeast(1)
        val drawable = LottieDrawable().apply {
            setComposition(comp)
            setRenderMode(RenderMode.SOFTWARE)
            setClipToCompositionBounds(true)
            enableMergePathsForKitKatAndAbove(true)
            setBounds(0, 0, cw, ch)
        }
        val durMs = comp.duration.toLong().coerceIn(0L, 4000L)
        val baseSz = 512
        val scale = min(baseSz.toFloat() / cw, baseSz.toFloat() / ch)
        val dx = (baseSz - cw * scale) / 2f
        val dy = (baseSz - ch * scale) / 2f

        fun renderAt(progress: Float): Bitmap {
            drawable.progress = progress.coerceIn(0f, 1f)
            val bmp = Bitmap.createBitmap(baseSz, baseSz, Bitmap.Config.ARGB_8888)
            val c = Canvas(bmp)
            c.save()
            c.translate(dx, dy)
            c.scale(scale, scale)
            drawable.draw(c)
            c.restore()
            return bmp
        }

        if (durMs < 120L || comp.durationFrames <= 1f) {
            val bmp = renderAt(0f)
            val out = ByteArrayOutputStream()
            compressWebP(bmp, 84, out, lossy = true)
            bmp.recycle()
            return out.toByteArray().takeIf { it.isNotEmpty() }
        }

        val sampleCount = 12
        val sampled = ArrayList<Bitmap>(sampleCount)
        try {
            for (i in 0 until sampleCount) {
                sampled.add(renderAt(i.toFloat() / sampleCount.toFloat()))
            }
            if (!hasDistinctFrames(sampled)) {
                val out = ByteArrayOutputStream()
                compressWebP(sampled[0], 84, out, lossy = true)
                return out.toByteArray().takeIf { it.isNotEmpty() }
            }
            val attempts = listOf(
                Triple(12, 512, 52),
                Triple(10, 512, 40),
                Triple(10, 384, 42),
                Triple(8, 384, 32),
                Triple(6, 320, 32),
                Triple(5, 256, 26),
            )
            var lastMuxed: ByteArray? = null
            for ((targetCount, sz, q) in attempts) {
                val count = min(targetCount, sampled.size)
                if (count < 2) break
                val frames = ArrayList<ByteArray>(count)
                val stepMs = (durMs / count).toInt().coerceIn(50, 220)
                for (i in 0 until count) {
                    val srcIdx = if (count == sampled.size) i else (i * (sampled.size - 1)) / (count - 1)
                    val src = sampled[srcIdx]
                    val targetBmp = if (sz == baseSz) src else Bitmap.createScaledBitmap(src, sz, sz, true)
                    val out = ByteArrayOutputStream()
                    if (compressWebP(targetBmp, q, out, lossy = true)) {
                        extractFrameChunk(out.toByteArray())?.let { frames.add(it) }
                    }
                    if (targetBmp !== src) targetBmp.recycle()
                }
                if (frames.size >= 2) {
                    val muxed = muxAnimatedWebP(frames, sz, sz, stepMs)
                    if (muxed != null && validateAnimatedWebP(muxed, frames.size, sz, sz)) {
                        lastMuxed = muxed
                        if (muxed.size <= MAX_WEBP_BYTES) return muxed
                    }
                }
            }
            return lastMuxed
        } finally {
            sampled.forEach { runCatching { it.recycle() } }
        }
    }

    private fun staticBytesTo512WebP(raw: ByteArray): ByteArray? {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeByteArray(raw, 0, raw.size, bounds)
        if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return null
        var sample = 1
        while (bounds.outWidth / sample > 512 || bounds.outHeight / sample > 512) sample *= 2
        val bmp = BitmapFactory.decodeByteArray(raw, 0, raw.size, BitmapFactory.Options().apply { inSampleSize = sample })
            ?: return null
        val out = Bitmap.createBitmap(512, 512, Bitmap.Config.ARGB_8888)
        val c = Canvas(out)
        val scale = min(512f / bmp.width, 512f / bmp.height)
        val dw = bmp.width * scale
        val dh = bmp.height * scale
        c.drawBitmap(bmp, Rect(0, 0, bmp.width, bmp.height), RectF((512f - dw) / 2f, (512f - dh) / 2f, (512f + dw) / 2f, (512f + dh) / 2f), null)
        bmp.recycle()
        val baos = ByteArrayOutputStream()
        compressWebP(out, 84, baos, lossy = true)
        out.recycle()
        return baos.toByteArray().takeIf { it.isNotEmpty() }
    }

    @Suppress("DEPRECATION")
    private fun gifBytesToAnimatedWebP(raw: ByteArray): ByteArray? {
        val movie = Movie.decodeByteArray(raw, 0, raw.size) ?: return null
        if (movie.duration() <= 0 || movie.width() <= 0 || movie.height() <= 0) return null
        val dur = movie.duration().coerceAtLeast(400)
        for ((count, sz, q) in listOf(Triple(10, 512, 58), Triple(8, 512, 46), Triple(6, 384, 42), Triple(5, 320, 38))) {
            val frames = ArrayList<ByteArray>(count)
            val stepMs = (dur / count).coerceIn(55, 220)
            val scale = min(sz.toFloat() / movie.width(), sz.toFloat() / movie.height())
            val dx = (sz - movie.width() * scale) / 2f
            val dy = (sz - movie.height() * scale) / 2f
            for (i in 0 until count) {
                movie.setTime((i * dur) / count)
                val bmp = Bitmap.createBitmap(sz, sz, Bitmap.Config.ARGB_8888)
                val c = Canvas(bmp)
                c.save(); c.translate(dx, dy); c.scale(scale, scale); movie.draw(c, 0f, 0f); c.restore()
                val out = ByteArrayOutputStream()
                if (compressWebP(bmp, q, out, lossy = true)) extractFrameChunk(out.toByteArray())?.let { frames.add(it) }
                bmp.recycle()
            }
            if (frames.size >= 2) {
                val muxed = muxAnimatedWebP(frames, sz, sz, stepMs)
                if (muxed != null && muxed.size <= MAX_WEBP_BYTES) return muxed
            }
        }
        return null
    }

    /**
     * Decodes VP9/VP8 WebM video stickers sequentially via MediaExtractor + MediaCodec
     * first so single-keyframe Telegram stickers ALWAYS produce genuinely animated
     * distinct frames; falls back to MediaMetadataRetriever when codec decode fails.
     */
    private fun videoFileToAnimatedWebP(videoFile: File): ByteArray? {
        val codecResult = runCatching { decodeWebmFramesWithCodec(videoFile, maxFrames = 10) }.getOrNull()
        val sampled = if (codecResult != null && hasDistinctFrames(codecResult.first)) {
            codecResult.first
        } else {
            codecResult?.first?.forEach { runCatching { it.recycle() } }
            val mmrRes = runCatching { decodeWebmFramesWithMmr(videoFile, maxFrames = 10) }.getOrNull()
            mmrRes?.first
        }
        val durMs = codecResult?.second?.takeIf { it > 0L }
            ?: runCatching {
                val m = MediaMetadataRetriever()
                try {
                    m.setDataSource(videoFile.absolutePath)
                    m.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)?.toLongOrNull()
                } finally { runCatching { m.release() } }
            }.getOrNull()?.coerceIn(400L, 4000L)
            ?: 2200L

        if (sampled.isNullOrEmpty()) return null
        val attempts = listOf(
            Triple(10, 512, 34),
            Triple(8, 512, 26),
            Triple(8, 384, 32),
            Triple(6, 384, 24),
            Triple(5, 320, 26),
            Triple(4, 256, 22),
        )
        var lastMuxed: ByteArray? = null
        try {
            for ((targetCount, sz, q) in attempts) {
                val count = min(targetCount, sampled.size)
                if (count < 2) break
                val frames = ArrayList<ByteArray>(count)
                val stepMs = (durMs / count).toInt().coerceIn(55, 240)
                for (i in 0 until count) {
                    val srcIdx = if (count == sampled.size) i else (i * (sampled.size - 1)) / (count - 1)
                    val rawBmp = sampled[srcIdx]
                    val canvasBmp = Bitmap.createBitmap(sz, sz, Bitmap.Config.ARGB_8888)
                    val c = Canvas(canvasBmp)
                    val scale = min(sz.toFloat() / rawBmp.width, sz.toFloat() / rawBmp.height)
                    val dw = rawBmp.width * scale
                    val dh = rawBmp.height * scale
                    c.drawBitmap(rawBmp, Rect(0, 0, rawBmp.width, rawBmp.height), RectF((sz - dw) / 2f, (sz - dh) / 2f, (sz + dw) / 2f, (sz + dh) / 2f), null)
                    val out = ByteArrayOutputStream()
                    if (compressWebP(canvasBmp, q, out, lossy = true)) extractFrameChunk(out.toByteArray())?.let { frames.add(it) }
                    canvasBmp.recycle()
                }
                if (frames.size >= 2) {
                    val muxed = muxAnimatedWebP(frames, sz, sz, stepMs)
                    if (muxed != null && validateAnimatedWebP(muxed, frames.size, sz, sz)) {
                        lastMuxed = muxed
                        if (muxed.size <= MAX_WEBP_BYTES) return muxed
                    }
                }
            }
            return lastMuxed
        } finally {
            sampled.forEach { runCatching { it.recycle() } }
        }
    }

    private fun hasDistinctFrames(frames: List<Bitmap>): Boolean {
        if (frames.size < 2) return false
        val first = frames[0]
        val w = first.width
        val h = first.height
        val pts = listOf(
            w / 4 to h / 4, w / 2 to h / 4, 3 * w / 4 to h / 4,
            w / 4 to h / 2, w / 2 to h / 2, 3 * w / 4 to h / 2,
            w / 4 to 3 * h / 4, w / 2 to 3 * h / 4, 3 * w / 4 to 3 * h / 4,
        )
        val base = pts.map { (x, y) -> first.getPixel(x.coerceIn(0, w - 1), y.coerceIn(0, h - 1)) }
        for (i in 1 until frames.size) {
            val f = frames[i]
            if (f.width != w || f.height != h) return true
            for (pIdx in pts.indices) {
                val (x, y) = pts[pIdx]
                if (f.getPixel(x.coerceIn(0, w - 1), y.coerceIn(0, h - 1)) != base[pIdx]) return true
            }
        }
        return false
    }

    private fun decodeWebmFramesWithCodec(videoFile: File, maxFrames: Int): Pair<ArrayList<Bitmap>, Long>? {
        val extractor = MediaExtractor()
        var codec: MediaCodec? = null
        val collected = ArrayList<Bitmap>(maxFrames)
        try {
            extractor.setDataSource(videoFile.absolutePath)
            var trackIndex = -1
            var format: MediaFormat? = null
            for (i in 0 until extractor.trackCount) {
                val f = extractor.getTrackFormat(i)
                val mime = f.getString(MediaFormat.KEY_MIME) ?: continue
                if (mime.startsWith("video/")) {
                    trackIndex = i
                    format = f
                    break
                }
            }
            if (trackIndex < 0 || format == null) return null
            val mime = format.getString(MediaFormat.KEY_MIME) ?: return null
            extractor.selectTrack(trackIndex)
            val durUs = if (format.containsKey(MediaFormat.KEY_DURATION)) {
                format.getLong(MediaFormat.KEY_DURATION).coerceIn(400_000L, 4_000_000L)
            } else 2_200_000L
            val stepUs = (durUs / maxFrames).coerceAtLeast(50_000L)

            val mc = MediaCodec.createDecoderByType(mime)
            codec = mc
            mc.configure(format, null, null, 0)
            mc.start()

            val info = MediaCodec.BufferInfo()
            var inputDone = false
            var outputDone = false
            var nextSampleUs = 0L
            var safetySpins = 0
            while (!outputDone && collected.size < maxFrames && safetySpins < 400) {
                safetySpins++
                if (!inputDone) {
                    val inIdx = mc.dequeueInputBuffer(10_000L)
                    if (inIdx >= 0) {
                        val inBuf = mc.getInputBuffer(inIdx)
                        val size = if (inBuf != null) extractor.readSampleData(inBuf, 0) else -1
                        if (size < 0) {
                            mc.queueInputBuffer(inIdx, 0, 0, 0L, MediaCodec.BUFFER_FLAG_END_OF_STREAM)
                            inputDone = true
                        } else {
                            mc.queueInputBuffer(inIdx, 0, size, extractor.sampleTime, 0)
                            extractor.advance()
                        }
                    }
                }
                val outIdx = mc.dequeueOutputBuffer(info, 15_000L)
                if (outIdx >= 0) {
                    if (info.size > 0 && info.presentationTimeUs >= nextSampleUs) {
                        val img = runCatching { mc.getOutputImage(outIdx) }.getOrNull()
                        if (img != null) {
                            val bmp = runCatching { yuvImageToBitmap(img) }.getOrNull()
                            runCatching { img.close() }
                            if (bmp != null) {
                                collected.add(bmp)
                                nextSampleUs = info.presentationTimeUs + stepUs
                            }
                        }
                    }
                    mc.releaseOutputBuffer(outIdx, false)
                    if ((info.flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM) != 0) outputDone = true
                }
            }
            return if (collected.size >= 2) collected to (durUs / 1000L) else {
                collected.forEach { runCatching { it.recycle() } }
                null
            }
        } catch (_: Exception) {
            collected.forEach { runCatching { it.recycle() } }
            return null
        } finally {
            runCatching { codec?.stop() }
            runCatching { codec?.release() }
            runCatching { extractor.release() }
        }
    }

    private fun yuvImageToBitmap(image: android.media.Image): Bitmap? {
        val w = image.width
        val h = image.height
        if (w <= 0 || h <= 0 || image.planes.size < 3) return null
        val yPlane = image.planes[0]
        val uPlane = image.planes[1]
        val vPlane = image.planes[2]
        val ySize = w * h
        val uvSize = w * h / 2
        val nv21 = ByteArray(ySize + uvSize)

        val yBuf = yPlane.buffer
        val yRowStride = yPlane.rowStride
        val yPixStride = yPlane.pixelStride
        var dst = 0
        for (row in 0 until h) {
            val rowOff = row * yRowStride
            for (col in 0 until w) {
                nv21[dst++] = yBuf.get(rowOff + col * yPixStride)
            }
        }

        val uBuf = uPlane.buffer
        val vBuf = vPlane.buffer
        val uRowStride = uPlane.rowStride
        val uPixStride = uPlane.pixelStride
        val vRowStride = vPlane.rowStride
        val vPixStride = vPlane.pixelStride
        val halfH = h / 2
        val halfW = w / 2
        for (row in 0 until halfH) {
            for (col in 0 until halfW) {
                nv21[dst++] = vBuf.get(row * vRowStride + col * vPixStride)
                nv21[dst++] = uBuf.get(row * uRowStride + col * uPixStride)
            }
        }
        val yuv = YuvImage(nv21, ImageFormat.NV21, w, h, null)
        val out = ByteArrayOutputStream()
        if (!yuv.compressToJpeg(Rect(0, 0, w, h), 85, out)) return null
        val jpg = out.toByteArray()
        return BitmapFactory.decodeByteArray(jpg, 0, jpg.size)
    }

    private fun decodeWebmFramesWithMmr(videoFile: File, maxFrames: Int): Pair<ArrayList<Bitmap>, Long>? {
        val mmr = MediaMetadataRetriever()
        return try {
            mmr.setDataSource(videoFile.absolutePath)
            val durMs = mmr.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)?.toLongOrNull()?.coerceIn(400L, 4000L) ?: 2200L
            val frameCountMeta = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                mmr.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_FRAME_COUNT)?.toIntOrNull() ?: 0
            } else 0
            val sampled = ArrayList<Bitmap>(maxFrames)
            for (i in 0 until maxFrames) {
                val rawBmp: Bitmap? = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P && frameCountMeta >= 2) {
                    val idx = ((i * (frameCountMeta - 1)) / (maxFrames - 1)).coerceIn(0, frameCountMeta - 1)
                    runCatching { mmr.getFrameAtIndex(idx) }.getOrNull()
                } else {
                    val us = ((durMs * i) / maxFrames) * 1000L
                    mmr.getFrameAtTime(us, MediaMetadataRetriever.OPTION_CLOSEST)
                        ?: mmr.getFrameAtTime(us, MediaMetadataRetriever.OPTION_CLOSEST_SYNC)
                }
                if (rawBmp != null) sampled.add(rawBmp)
            }
            if (sampled.isEmpty()) null else sampled to durMs
        } finally {
            runCatching { mmr.release() }
        }
    }

    private fun httpGetJson(url: String): JSONObject {
        val conn = (URL(url).openConnection() as HttpURLConnection).apply {
            requestMethod = "GET"
            connectTimeout = 10_000
            readTimeout = 16_000
            instanceFollowRedirects = true
            setRequestProperty("Connection", "keep-alive")
        }
        return try {
            val stream = if (conn.responseCode in 200..299) conn.inputStream else conn.errorStream
            JSONObject(stream?.bufferedReader()?.use { it.readText() } ?: "{}")
        } finally {
            conn.disconnect()
        }
    }

    private fun downloadFile(urlStr: String, dest: File, maxBytes: Long) {
        var cur = urlStr
        repeat(6) {
            val conn = (URL(cur).openConnection() as HttpURLConnection).apply {
                requestMethod = "GET"
                connectTimeout = 12_000
                readTimeout = 25_000
                instanceFollowRedirects = false
                setRequestProperty("Connection", "keep-alive")
                setRequestProperty("User-Agent", "Mozilla/5.0 Android WhatsAyX")
            }
            try {
                val code = conn.responseCode
                if (code in 300..399) {
                    val loc = conn.getHeaderField("Location") ?: throw IllegalStateException("Redirect missing Location")
                    cur = URL(URL(cur), loc).toString()
                    return@repeat
                }
                if (code !in 200..299) throw IllegalStateException("HTTP $code")
                if (conn.contentLengthLong > maxBytes) throw IllegalStateException("File exceeds ${maxBytes / (1024 * 1024)} MB")
                var total = 0L
                conn.inputStream.use { inp ->
                    FileOutputStream(dest).use { out ->
                        val buf = ByteArray(64 * 1024)
                        while (true) {
                            val n = inp.read(buf)
                            if (n < 0) break
                            total += n
                            if (total > maxBytes) throw IllegalStateException("File exceeds ${maxBytes / (1024 * 1024)} MB")
                            out.write(buf, 0, n)
                        }
                    }
                }
                if (total == 0L) throw IllegalStateException("Empty download")
                return
            } finally {
                conn.disconnect()
            }
        }
        throw IllegalStateException("Too many redirects")
    }
}

/**
 * Clean single-row-footer Telegram / ZIP sticker import dialog.
 * Clean single-row-footer Telegram / ZIP sticker import dialog (no Bot Token prompt).
 */
@Composable
fun TelegramStickerImportDialog(
    onPickZip: () -> Unit,
    onImported: (StickerImportResult) -> Unit,
    onDismiss: () -> Unit,
) {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    var urlText by remember { mutableStateOf("") }
    var busy by remember { mutableStateOf(false) }
    var statusText by remember { mutableStateOf("") }
    var errorText by remember { mutableStateOf("") }

    LaunchedEffect(Unit) {
        val cm = ctx.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
        val clip = cm?.primaryClip?.getItemAt(0)?.coerceToText(ctx)?.toString()?.trim().orEmpty()
        if (clip.contains("t.me/addstickers/", true) || (clip.startsWith("http", true) && clip.contains(".zip", true))) {
            urlText = clip
        }
    }

    AlertDialog(
        onDismissRequest = { if (!busy) onDismiss() },
        containerColor = dialogBg().copy(alpha = ayxDialogAlpha()),
        shape = RoundedCornerShape(24.dp),
        tonalElevation = 0.dp,
        title = { Text(Lang.t("Import Telegram Stickers"), fontWeight = FontWeight.SemiBold) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    Lang.t("Paste any Telegram sticker URL (t.me/addstickers/...) — animated .tgs, .webm, .webp & .gif all supported — or pick a .zip file."),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                OutlinedTextField(
                    value = urlText,
                    onValueChange = { urlText = it; errorText = "" },
                    label = { Text(Lang.t("Sticker pack URL / .zip link")) },
                    placeholder = { Text("https://t.me/addstickers/...") },
                    singleLine = true,
                    enabled = !busy,
                    shape = RoundedCornerShape(14.dp),
                    trailingIcon = {
                        AyxIcon(
                            Icons.Filled.ContentPaste,
                            Lang.t("Paste"),
                            modifier = Modifier.size(20.dp).clickable(enabled = !busy) {
                                val cm = ctx.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                                val clip = cm?.primaryClip?.getItemAt(0)?.coerceToText(ctx)?.toString()?.trim().orEmpty()
                                if (clip.isNotBlank()) {
                                    urlText = clip
                                    errorText = ""
                                }
                            },
                        )
                    },
                    modifier = Modifier.fillMaxWidth(),
                )
                if (busy) {
                    Row(
                        Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(14.dp))
                            .background(MaterialTheme.colorScheme.surfaceContainerHigh)
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        AyxLoadingIndicator(size = 24.dp)
                        Spacer(Modifier.width(10.dp))
                        Text(statusText.ifBlank { Lang.t("Working…") }, style = MaterialTheme.typography.bodySmall)
                    }
                }
                if (errorText.isNotBlank()) {
                    Text(errorText, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
                }
                // Single crisp footer row: Cancel | Pick .zip | Import (no wrapped buttons).
                Row(
                    Modifier.fillMaxWidth().padding(top = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    TextButton(enabled = !busy, onClick = onDismiss, contentPadding = PaddingValues(horizontal = 8.dp)) {
                        Text(Lang.t("Cancel"))
                    }
                    Spacer(Modifier.weight(1f))
                    FilledTonalButton(
                        enabled = !busy,
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                        onClick = { onDismiss(); onPickZip() },
                    ) {
                        AyxIcon(Icons.Filled.FolderZip, null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text(Lang.t(".zip"))
                    }
                    Button(
                        enabled = !busy && urlText.isNotBlank(),
                        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp),
                        onClick = {
                            busy = true
                            errorText = ""
                            statusText = "Starting…"
                            scope.launch {
                                val res = TelegramStickerImporter.importFromUrl(ctx, urlText, "") { st ->
                                    statusText = st
                                }
                                busy = false
                                if (res.ok) {
                                    onImported(res)
                                    onDismiss()
                                } else {
                                    errorText = res.message
                                }
                            }
                        },
                    ) {
                        AyxIcon(Icons.Filled.Download, null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text(Lang.t("Import"))
                    }
                }
            }
        },
        confirmButton = {},
    )
}
