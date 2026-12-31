package ayx.whatsapp

import android.content.Context
import android.graphics.BitmapFactory
import android.util.AtomicFile
import android.util.LruCache
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import java.io.File

/** Small row thumbnails in memory, original profile pictures in private persistent storage. */
internal object ChatPhotos {
    private lateinit var directory: File
    private lateinit var legacy: File
    private lateinit var imported: File
    private val refreshAttempts = LruCache<String, Long>(512)
    // Last disk-stat check per DP: Avatar mounts on every scroll-back,
    // and a file stat per row per mount is pure IO churn on old phones.
    private val lastStatCheck = LruCache<String, Long>(512)
    private val nonAlnum = Regex("[^A-Za-z0-9]")
    var generation by mutableLongStateOf(0L)
        private set
    private val thumbnails = object : LruCache<String, ImageBitmap>(16 * 1024 * 1024) {
        override fun sizeOf(key: String, value: ImageBitmap) = value.width * value.height * 4
    }

    @Synchronized fun init(ctx: Context) {
        if (::directory.isInitialized) return
        directory = File(ctx.noBackupFilesDir, "chat-photos")
        legacy = File(ctx.cacheDir, "dp_cache")
        imported = File(directory, "previous")
        if (legacy.isDirectory && !imported.exists()) {
            directory.mkdirs()
            legacy.renameTo(imported)
        }
    }

    fun normalize(jid: String): String {
        val at = jid.indexOf('@')
        return if (at > 0) jid.substring(0, at).substringBefore(':') + jid.substring(at) else jid
    }

    private fun file(port: Int, jid: String): File {
        val name = android.util.Base64.encodeToString(normalize(jid).toByteArray(Charsets.UTF_8),
            android.util.Base64.URL_SAFE or android.util.Base64.NO_WRAP or android.util.Base64.NO_PADDING)
        return File(File(directory, port.toString()), "$name.jpg")
    }

    @Synchronized fun read(port: Int, jid: String): ByteArray? {
        if (!::directory.isInitialized || jid.isBlank()) return null
        val target = file(port, jid)
        runCatching { AtomicFile(target).openRead().use { it.readBytes() } }.getOrNull()?.takeIf { it.isNotEmpty() }?.let { return it }
        if (port != NodeRuntime.PORT) return null
        val oldName = normalize(jid).replace(nonAlnum, "_") + ".jpg"
        val old = File(imported, oldName).takeIf { it.isFile } ?: File(legacy, oldName)
        val bytes = runCatching { old.readBytes() }.getOrNull()?.takeIf { it.isNotEmpty() } ?: return null
        if (!isImage(bytes)) {
            old.delete()
            return null
        }
        if (write(port, jid, bytes, generation)) old.delete()
        return bytes
    }

    fun isImage(bytes: ByteArray): Boolean {
        val options = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeByteArray(bytes, 0, bytes.size, options)
        return options.outWidth > 0 && options.outHeight > 0
    }

    @Synchronized fun write(port: Int, jid: String, bytes: ByteArray, epoch: Long): Boolean {
        if (!::directory.isInitialized || bytes.isEmpty() || epoch != generation) return false
        val target = file(port, jid)
        return runCatching {
            target.parentFile?.mkdirs()
            val af = AtomicFile(target)
            val stream = af.startWrite()
            try {
                stream.write(bytes)
                af.finishWrite(stream)
            } catch (e: Exception) {
                af.failWrite(stream)
                throw e
            }
            true
        }.getOrDefault(false)
    }

    /** Cheap in-memory gate: false when this DP was stat-checked in the
     *  last 6h, so Avatar can skip the IO dispatch entirely on scroll. */
    fun refreshCheckDue(port: Int, jid: String): Boolean {
        val key = "$port/${normalize(jid)}"
        val last = lastStatCheck.get(key) ?: return true
        return System.currentTimeMillis() - last >= 6L * 60 * 60 * 1000
    }

    @Synchronized fun shouldRefresh(port: Int, jid: String): Boolean {
        if (!::directory.isInitialized) return false
        val now = System.currentTimeMillis()
        val key = "$port/${normalize(jid)}"
        lastStatCheck.put(key, now)
        val last = maxOf(file(port, jid).lastModified(), refreshAttempts.get(key) ?: 0L)
        if (now - last < 7L * 24 * 60 * 60 * 1000) return false
        refreshAttempts.put(key, now)
        return true
    }

    fun peek(port: Int, jid: String): ImageBitmap? = thumbnails.get("$port/${normalize(jid)}")

    fun decode(port: Int, jid: String, bytes: ByteArray, epoch: Long): ImageBitmap? {
        val opts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeByteArray(bytes, 0, bytes.size, opts)
        opts.inJustDecodeBounds = false
        // 256 cap: largest avatar slot is ~56dp (~170px @3x). The old
        // 512 cap decoded 4x the pixels per DP on old phones.
        while (maxOf(opts.outWidth, opts.outHeight) / opts.inSampleSize.coerceAtLeast(1) > 256)
            opts.inSampleSize = opts.inSampleSize.coerceAtLeast(1) * 2
        val image = BitmapFactory.decodeByteArray(bytes, 0, bytes.size, opts)?.asImageBitmap() ?: return null
        synchronized(this) {
            if (epoch != generation) return null
            thumbnails.put("$port/${normalize(jid)}", image)
        }
        return image
    }

    fun warm(port: Int, jids: Iterable<String>) {
        val epoch = generation
        for (jid in jids) if (peek(port, jid) == null) read(port, jid)?.let { decode(port, jid, it, epoch) }
    }

    /** Ek JID ki DP disk + memory se hatao (own DP remove par —
     * warna purani photo placeholder ki jagah wapas aa jati thi). */
    @Synchronized fun delete(port: Int, jid: String) {
        if (!::directory.isInitialized || jid.isBlank()) return
        thumbnails.remove("$port/${normalize(jid)}")
        runCatching { file(port, jid).delete() }
        runCatching { java.io.File(file(port, jid).path + ".bak").delete() }
        if (port == NodeRuntime.PORT) {
            val oldName = normalize(jid).replace(nonAlnum, "_") + ".jpg"
            runCatching { File(imported, oldName).delete() }
            runCatching { File(legacy, oldName).delete() }
        }
    }

    @Synchronized fun clear(ctx: Context) {
        init(ctx)
        generation++
        thumbnails.evictAll()
        refreshAttempts.evictAll()
        directory.deleteRecursively()
        legacy.deleteRecursively()
    }
}
