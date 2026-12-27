package ayx.whatsapp

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.ImageDecoder
import android.graphics.Movie
import android.graphics.Paint
import android.graphics.Rect
import android.graphics.RectF
import android.graphics.Typeface
import android.graphics.drawable.AnimatedImageDrawable
import android.graphics.drawable.Drawable
import android.net.Uri
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.util.Log
import android.util.LruCache
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.layout.ContentScale
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.io.File
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sin

private const val TAG = "AnimatedWebP"

// ---------------------------------------------------------------------------
// Little-endian container helpers
// ---------------------------------------------------------------------------

private fun le16(v: Int, out: ByteArrayOutputStream) {
    out.write(v and 0xFF)
    out.write((v shr 8) and 0xFF)
}

private fun le24(v: Int, out: ByteArrayOutputStream) {
    out.write(v and 0xFF)
    out.write((v shr 8) and 0xFF)
    out.write((v shr 16) and 0xFF)
}

private fun le32(v: Int, out: ByteArrayOutputStream) {
    out.write(v and 0xFF)
    out.write((v shr 8) and 0xFF)
    out.write((v shr 16) and 0xFF)
    out.write((v shr 24) and 0xFF)
}

private fun le24At(b: ByteArray, off: Int): Int =
    (b[off].toInt() and 0xFF) or
        ((b[off + 1].toInt() and 0xFF) shl 8) or
        ((b[off + 2].toInt() and 0xFF) shl 16)

private fun le32At(b: ByteArray, off: Int): Int =
    (b[off].toInt() and 0xFF) or
        ((b[off + 1].toInt() and 0xFF) shl 8) or
        ((b[off + 2].toInt() and 0xFF) shl 16) or
        ((b[off + 3].toInt() and 0xFF) shl 24)

private fun writeChunk(out: ByteArrayOutputStream, tag: String, data: ByteArray) {
    out.write(tag.toByteArray(Charsets.US_ASCII))
    le32(data.size, out)
    out.write(data)
    if (data.size % 2 == 1) out.write(0)
}

private fun tagAt(b: ByteArray, off: Int): String =
    String(b, off, 4, Charsets.US_ASCII)

internal fun extractFrameChunk(webp: ByteArray): ByteArray? {
    if (webp.size < 12) return null
    if (tagAt(webp, 0) != "RIFF" || tagAt(webp, 8) != "WEBP") return null
    var off = 12
    var alphChunk: ByteArray? = null
    while (off + 8 <= webp.size) {
        val tag = tagAt(webp, off)
        val size = le32At(webp, off + 4)
        if (size < 0 || off + 8 + size > webp.size) return null
        when (tag) {
            "ALPH" -> {
                alphChunk = webp.copyOfRange(off, off + 8 + size)
            }
            "VP8L" -> {
                return webp.copyOfRange(off, off + 8 + size)
            }
            "VP8 " -> {
                val vp8 = webp.copyOfRange(off, off + 8 + size)
                val al = alphChunk ?: return vp8
                val out = ByteArrayOutputStream(al.size + 1 + vp8.size)
                out.write(al)
                // Intermediate ALPH chunk before VP8 inside ANMF must stay 2-byte aligned per RIFF spec
                if (al.size % 2 == 1) out.write(0)
                out.write(vp8)
                return out.toByteArray()
            }
        }
        off += 8 + size + (size and 1)
    }
    return null
}

// ---------------------------------------------------------------------------
// Animated WebP muxer & strict spec validator
// ---------------------------------------------------------------------------

private fun isValidFramePayload(f: ByteArray): Boolean {
    if (f.size < 9) return false
    var off = 0
    if (tagAt(f, 0) == "ALPH") {
        val alSz = le32At(f, 4)
        if (alSz < 0) return false
        off = 8 + alSz + (alSz and 1)
        if (off + 9 > f.size) return false
    }
    val tag = tagAt(f, off)
    if (tag != "VP8 " && tag != "VP8L") return false
    val sz = le32At(f, off + 4)
    return sz > 0 && (off + 8 + sz == f.size || off + 8 + sz + 1 == f.size)
}

fun muxAnimatedWebP(
    frames: List<ByteArray>,
    width: Int,
    height: Int,
    frameDurationMs: Int,
    loopCount: Int = 0,
): ByteArray? {
    if (frames.isEmpty() || width <= 0 || height <= 0 || frameDurationMs <= 0) return null
    for (f in frames) {
        if (!isValidFramePayload(f)) return null
    }
    val body = ByteArrayOutputStream()
    body.write("WEBP".toByteArray(Charsets.US_ASCII))

    val vp8x = ByteArrayOutputStream()
    vp8x.write(0x12) // animation (0x02) + alpha (0x10)
    vp8x.write(0)
    vp8x.write(0)
    vp8x.write(0)
    le24(width - 1, vp8x)
    le24(height - 1, vp8x)
    writeChunk(body, "VP8X", vp8x.toByteArray())

    val anim = ByteArrayOutputStream()
    anim.write(0); anim.write(0); anim.write(0); anim.write(0)
    le16(loopCount, anim)
    writeChunk(body, "ANIM", anim.toByteArray())

    for (f in frames) {
        val anmf = ByteArrayOutputStream()
        le24(0, anmf)
        le24(0, anmf)
        le24(width - 1, anmf)
        le24(height - 1, anmf)
        le24(frameDurationMs, anmf)
        // WebP §4.7 ANMF flags: bit 0 = dispose to bg (0x01), bit 1 = no-blend (0x02), bits 2..7 = 0
        anmf.write(0x03)
        anmf.write(f)
        writeChunk(body, "ANMF", anmf.toByteArray())
    }

    val out = ByteArrayOutputStream()
    out.write("RIFF".toByteArray(Charsets.US_ASCII))
    le32(body.size(), out)
    out.write(body.toByteArray())
    return out.toByteArray()
}

fun validateAnimatedWebP(
    bytes: ByteArray,
    expectedFrames: Int,
    canvasWidth: Int,
    canvasHeight: Int,
): Boolean {
    if (bytes.size < 12 || expectedFrames <= 0 || canvasWidth <= 0 || canvasHeight <= 0) return false
    if (tagAt(bytes, 0) != "RIFF" || tagAt(bytes, 8) != "WEBP") return false
    if (le32At(bytes, 4) + 8 != bytes.size) return false

    var off = 12
    var chunkIndex = 0
    var seenVp8x = false
    var seenAnim = false
    var anmfCount = 0
    while (off + 8 <= bytes.size) {
        val tag = tagAt(bytes, off)
        val size = le32At(bytes, off + 4)
        if (size < 0 || off + 8 + size > bytes.size) return false
        val dataOff = off + 8
        when (tag) {
            "VP8X" -> {
                if (chunkIndex != 0 || size != 10) return false
                val flags = bytes[dataOff].toInt() and 0xFF
                if (flags and 0x12 != 0x12) return false
                if (bytes[dataOff + 1].toInt() != 0 || bytes[dataOff + 2].toInt() != 0 || bytes[dataOff + 3].toInt() != 0) return false
                if (le24At(bytes, dataOff + 4) + 1 != canvasWidth) return false
                if (le24At(bytes, dataOff + 7) + 1 != canvasHeight) return false
                seenVp8x = true
            }
            "ANIM" -> {
                if (!seenVp8x || size != 6) return false
                seenAnim = true
            }
            "ANMF" -> {
                if (!seenVp8x || !seenAnim || size < 25) return false
                val frameX = le24At(bytes, dataOff)
                val frameY = le24At(bytes, dataOff + 3)
                val frameW = le24At(bytes, dataOff + 6) + 1
                val frameH = le24At(bytes, dataOff + 9) + 1
                val duration = le24At(bytes, dataOff + 12)
                val flags = bytes[dataOff + 15].toInt() and 0xFF
                if (frameX != 0 || frameY != 0) return false
                if (frameW != canvasWidth || frameH != canvasHeight) return false
                if (duration <= 0 || flags and 0xFC != 0) return false
                var subOff = dataOff + 16
                val endOff = dataOff + size
                if (subOff + 8 <= endOff && tagAt(bytes, subOff) == "ALPH") {
                    val alSize = le32At(bytes, subOff + 4)
                    if (alSize < 0 || subOff + 8 + alSize > endOff) return false
                    subOff += 8 + alSize + (alSize and 1)
                }
                if (subOff + 8 > endOff) return false
                val subTag = tagAt(bytes, subOff)
                if (subTag != "VP8 " && subTag != "VP8L") return false
                val subSize = le32At(bytes, subOff + 4)
                if (subSize < 1) return false
                if (subOff + 8 + subSize != endOff && subOff + 8 + subSize + 1 != endOff) return false
                if (!validateFrameBitstream(bytes, subOff, subSize, canvasWidth, canvasHeight)) return false
                anmfCount++
            }
        }
        off += 8 + size + (size and 1)
        chunkIndex++
    }
    if (off != bytes.size) return false
    return seenVp8x && seenAnim && anmfCount == expectedFrames
}

private fun validateFrameBitstream(
    bytes: ByteArray,
    subOff: Int,
    subSize: Int,
    canvasWidth: Int,
    canvasHeight: Int,
): Boolean {
    if (subSize < 10 || subOff + 8 + subSize > bytes.size) return false
    val tag = tagAt(bytes, subOff)
    val payloadOff = subOff + 8
    if (tag == "VP8L") {
        val v = le32At(bytes, payloadOff + 1)
        val w = (v and 0x3FFF) + 1
        val h = ((v shr 14) and 0x3FFF) + 1
        return w == canvasWidth && h == canvasHeight
    }
    if (tag != "VP8 ") return false
    if (bytes[payloadOff].toInt() and 0x01 != 0) return false
    if ((bytes[payloadOff + 3].toInt() and 0xFF) != 0x9D ||
        (bytes[payloadOff + 4].toInt() and 0xFF) != 0x01 ||
        (bytes[payloadOff + 5].toInt() and 0xFF) != 0x2A
    ) return false
    val w = (bytes[payloadOff + 6].toInt() and 0xFF) or ((bytes[payloadOff + 7].toInt() and 0x3F) shl 8)
    val h = (bytes[payloadOff + 8].toInt() and 0xFF) or ((bytes[payloadOff + 9].toInt() and 0x3F) shl 8)
    return w == canvasWidth && h == canvasHeight
}

fun countAnimatedWebPFrames(bytes: ByteArray): Int {
    if (bytes.size < 12) return -1
    if (tagAt(bytes, 0) != "RIFF" || tagAt(bytes, 8) != "WEBP") return -1
    var off = 12
    var anmf = 0
    var hasVp8x = false
    var hasAnim = false
    while (off + 8 <= bytes.size) {
        val tag = tagAt(bytes, off)
        val size = le32At(bytes, off + 4)
        if (size < 0 || off + 8 + size > bytes.size) return -1
        when (tag) {
            "VP8X" -> hasVp8x = true
            "ANIM" -> hasAnim = true
            "ANMF" -> anmf++
        }
        off += 8 + size + (size and 1)
    }
    return if (hasVp8x && hasAnim && anmf > 0) anmf else -1
}

internal fun compressWebP(bmp: Bitmap, quality: Int, out: ByteArrayOutputStream, lossy: Boolean = false): Boolean {
    return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
        bmp.compress(
            if (lossy) Bitmap.CompressFormat.WEBP_LOSSY else Bitmap.CompressFormat.WEBP_LOSSLESS,
            quality,
            out,
        )
    } else {
        @Suppress("DEPRECATION")
        bmp.compress(Bitmap.CompressFormat.WEBP, quality, out)
    }
}

/**
 * Renders a multi-frame procedural Canvas animation into a strict 512x512 WhatsApp-ready
 * animated WebP (VP8X + ANIM + ANMF flags=0x03), preferring lossless VP8L and falling
 * back cleanly to 512x512 lossy+alpha (ALPH + VP8) to always stay under 500 KB
 * without ever shrinking below WhatsApp's mandatory 512x512 canvas size.
 */
internal fun renderAnimatedCanvasWebP(
    frameCount: Int = 10,
    delayMs: Int = 85,
    sizePx: Int = 512,
    drawFrame: (Canvas, Int, Float) -> Unit,
): ByteArray? {
    val totalMs = frameCount * delayMs
    // Always preserve exact sizePx (512x512 for WhatsApp compatibility)
    val attempts = listOf(
        Triple(frameCount, false, 90),
        Triple(minOf(frameCount, 8), false, 80),
        Triple(frameCount, true, 86),
        Triple(minOf(frameCount, 8), true, 82),
        Triple(minOf(frameCount, 8), true, 72),
        Triple(minOf(frameCount, 6), true, 68),
    )
    for ((count, lossy, quality) in attempts) {
        val stepDelay = (totalMs / count.coerceAtLeast(1)).coerceIn(30, 500)
        val frames = ArrayList<ByteArray>(count)
        for (i in 0 until count) {
            val t = i.toFloat() / count.coerceAtLeast(1)
            val bmp = Bitmap.createBitmap(sizePx, sizePx, Bitmap.Config.ARGB_8888)
            val c = Canvas(bmp)
            drawFrame(c, sizePx, t)
            val out = ByteArrayOutputStream()
            val ok = compressWebP(bmp, quality, out, lossy = lossy)
            if (ok) extractFrameChunk(out.toByteArray())?.let { frames.add(it) }
            bmp.recycle()
        }
        if (frames.size < 2) continue
        val muxed = muxAnimatedWebP(frames, sizePx, sizePx, stepDelay) ?: continue
        if (muxed.size <= 480_000 && validateAnimatedWebP(muxed, frames.size, sizePx, sizePx)) {
            return muxed
        }
    }
    return null
}

// ---------------------------------------------------------------------------
// Gallery Photo / Animated GIF / Animated WebP -> WhatsApp Sticker WebP
// ---------------------------------------------------------------------------

/**
 * Converts a user-picked image, animated GIF, or WebP URI into a valid
 * WhatsApp WebP sticker (keeping animation for GIFs & animated WebPs!).
 */
fun uriToStickerWebP(ctx: Context, uriString: String): ByteArray? = runCatching {
    val uri = Uri.parse(uriString)
    val raw = ctx.contentResolver.openInputStream(uri)?.use { it.readBytes() } ?: return@runCatching null
    if (raw.isEmpty()) return@runCatching null

    // 1) Already a WebP file (animated or static)
    if (raw.size >= 12 && tagAt(raw, 0) == "RIFF" && tagAt(raw, 8) == "WEBP") {
        if (countAnimatedWebPFrames(raw) > 1 && raw.size <= 1_000_000) {
            return@runCatching raw
        }
        if (raw.size <= 500_000) {
            val opts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            BitmapFactory.decodeByteArray(raw, 0, raw.size, opts)
            if (opts.outWidth == 512 && opts.outHeight == 512) return@runCatching raw
        }
    }

    // 2) Animated GIF -> mux 8 evenly spaced frames into animated WebP
    val hdr = if (raw.size >= 6) String(raw, 0, 6, Charsets.US_ASCII) else ""
    if (hdr == "GIF87a" || hdr == "GIF89a") {
        @Suppress("DEPRECATION")
        val movie = Movie.decodeByteArray(raw, 0, raw.size)
        if (movie != null && movie.duration() > 0 && movie.width() > 0 && movie.height() > 0) {
            val dur = movie.duration().coerceAtLeast(400)
            for ((count, canvasSz) in listOf(8 to 512, 6 to 384, 4 to 384)) {
                val frames = ArrayList<ByteArray>(count)
                val stepMs = (dur / count).coerceIn(50, 220)
                val scale = min(canvasSz.toFloat() / movie.width(), canvasSz.toFloat() / movie.height())
                val dx = (canvasSz - movie.width() * scale) / 2f
                val dy = (canvasSz - movie.height() * scale) / 2f
                for (i in 0 until count) {
                    val tMs = (i * dur) / count
                    movie.setTime(tMs)
                    val bmp = Bitmap.createBitmap(canvasSz, canvasSz, Bitmap.Config.ARGB_8888)
                    val c = Canvas(bmp)
                    c.save()
                    c.translate(dx, dy)
                    c.scale(scale, scale)
                    movie.draw(c, 0f, 0f)
                    c.restore()
                    val out = ByteArrayOutputStream()
                    if (compressWebP(bmp, 90, out)) extractFrameChunk(out.toByteArray())?.let { frames.add(it) }
                    bmp.recycle()
                }
                if (frames.size >= 2) {
                    val muxed = muxAnimatedWebP(frames, canvasSz, canvasSz, stepMs)
                    if (muxed != null && muxed.size <= 500_000 && validateAnimatedWebP(muxed, frames.size, canvasSz, canvasSz)) {
                        return@runCatching muxed
                    }
                }
            }
        }
    }

    // 3) Static photo fallback -> Fit inside 512x512 transparent WebP
    val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
    BitmapFactory.decodeByteArray(raw, 0, raw.size, bounds)
    if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return@runCatching null
    var sample = 1
    while (bounds.outWidth / sample > 512 || bounds.outHeight / sample > 512) sample *= 2
    val opts = BitmapFactory.Options().apply { inSampleSize = sample }
    val bmp = BitmapFactory.decodeByteArray(raw, 0, raw.size, opts) ?: return@runCatching null
    val out = Bitmap.createBitmap(512, 512, Bitmap.Config.ARGB_8888)
    val c = Canvas(out)
    val scale = min(512f / bmp.width, 512f / bmp.height)
    val dw = bmp.width * scale
    val dh = bmp.height * scale
    c.drawBitmap(
        bmp,
        Rect(0, 0, bmp.width, bmp.height),
        RectF((512f - dw) / 2f, (512f - dh) / 2f, (512f + dw) / 2f, (512f + dh) / 2f),
        null,
    )
    bmp.recycle()
    val baos = ByteArrayOutputStream()
    compressWebP(out, 90, baos)
    out.recycle()
    baos.toByteArray()
}.getOrNull()

// ---------------------------------------------------------------------------
// Live Animated Sticker Renderer (Compose Canvas + Android 9+ AnimatedImageDrawable)
// ---------------------------------------------------------------------------

private val stickerThumbCache = LruCache<String, ImageBitmap>(80)

/**
 * Renders an animated or static WebP/GIF sticker directly onto Compose Canvas
 * (transparent background, hardware-friendly, Liquid Glass compatible).
 *
 * Uses [ImageDecoder.setTargetSize] to downscale decoding to [targetSizePx]
 * (8x less memory/CPU for 74dp picker tiles) and caches static thumbnails in
 * [stickerThumbCache] so scrolling and freshly sent stickers never flicker or lag.
 */
@Composable
fun AnimatedStickerImage(
    file: File?,
    fallbackBitmap: ImageBitmap? = null,
    modifier: Modifier = Modifier,
    paused: Boolean = false,
    targetSizePx: Int = 512,
    contentDescription: String = "sticker",
) {
    val path = file?.absolutePath
    val exists = file != null && file.isFile && file.length() > 0L
    val sig = if (exists) "${file!!.length()}:${file.lastModified()}" else ""
    val maxPx = targetSizePx.coerceIn(64, 512)
    val cacheKey = if (exists) "$path|$sig|$maxPx" else ""

    var drawable by remember(cacheKey) { mutableStateOf<Drawable?>(null) }
    var cachedStatic by remember(cacheKey) {
        mutableStateOf(if (cacheKey.isNotEmpty()) stickerThumbCache.get(cacheKey) else null)
    }
    LaunchedEffect(cacheKey) {
        if (!exists) {
            drawable = null
            return@LaunchedEffect
        }
        val f = file!!
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            val decoded = withContext(Dispatchers.IO) {
                runCatching {
                    val src = ImageDecoder.createSource(f)
                    ImageDecoder.decodeDrawable(src) { decoder, info, _ ->
                        val iw = info.size.width
                        val ih = info.size.height
                        if (iw > maxPx || ih > maxPx) {
                            val sc = min(maxPx.toFloat() / iw, maxPx.toFloat() / ih)
                            decoder.setTargetSize(
                                (iw * sc).roundToInt().coerceAtLeast(1),
                                (ih * sc).roundToInt().coerceAtLeast(1),
                            )
                        }
                    }
                }.getOrNull()
            }
            drawable = decoded
            // Cache first static/non-animated frame so re-entry into viewport is instant.
            if (decoded != null && decoded !is AnimatedImageDrawable && cachedStatic == null) {
                val bmp = withContext(Dispatchers.IO) {
                    runCatching {
                        val iw = decoded.intrinsicWidth.coerceIn(1, maxPx)
                        val ih = decoded.intrinsicHeight.coerceIn(1, maxPx)
                        val out = Bitmap.createBitmap(iw, ih, Bitmap.Config.ARGB_8888)
                        val c = Canvas(out)
                        decoded.setBounds(0, 0, iw, ih)
                        decoded.draw(c)
                        out.asImageBitmap()
                    }.getOrNull()
                }
                if (bmp != null) {
                    stickerThumbCache.put(cacheKey, bmp)
                    cachedStatic = bmp
                }
            }
        } else if (cachedStatic == null) {
            val bmp = withContext(Dispatchers.IO) {
                runCatching {
                    val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                    BitmapFactory.decodeFile(f.absolutePath, bounds)
                    var sample = 1
                    while (bounds.outWidth / sample > maxPx || bounds.outHeight / sample > maxPx) sample *= 2
                    BitmapFactory.decodeFile(f.absolutePath, BitmapFactory.Options().apply { inSampleSize = sample })?.asImageBitmap()
                }.getOrNull()
            }
            if (bmp != null) {
                stickerThumbCache.put(cacheKey, bmp)
                cachedStatic = bmp
            }
        }
    }

    val d = drawable
    if (d != null) {
        val isAnim = Build.VERSION.SDK_INT >= Build.VERSION_CODES.P && d is AnimatedImageDrawable
        if (isAnim) {
            var tick by remember(d) { mutableIntStateOf(0) }
            val mainHandler = remember { Handler(Looper.getMainLooper()) }
            val minFrameMs = if (maxPx <= 220) 45L else 16L
            val lastTickMs = remember(d) { LongArray(1) }
            DisposableEffect(d, paused) {
                val cb = object : Drawable.Callback {
                    override fun invalidateDrawable(who: Drawable) {
                        val now = android.os.SystemClock.uptimeMillis()
                        if (now - lastTickMs[0] >= minFrameMs) {
                            lastTickMs[0] = now
                            tick++
                        }
                    }
                    override fun scheduleDrawable(who: Drawable, what: Runnable, `when`: Long) {
                        mainHandler.postAtTime(what, who, `when`)
                    }
                    override fun unscheduleDrawable(who: Drawable, what: Runnable) {
                        mainHandler.removeCallbacks(what, who)
                    }
                }
                @Suppress("NewApi")
                val anim = d as AnimatedImageDrawable
                anim.repeatCount = AnimatedImageDrawable.REPEAT_INFINITE
                anim.callback = cb
                if (!paused) runCatching { anim.start() } else runCatching { anim.stop() }
                onDispose {
                    runCatching { anim.stop() }
                    anim.callback = null
                    mainHandler.removeCallbacksAndMessages(d)
                }
            }
            Canvas(modifier) {
                @Suppress("UNUSED_VARIABLE")
                val frameRead = tick
                val cw = size.width
                val ch = size.height
                if (cw < 1f || ch < 1f) return@Canvas
                val iw = d.intrinsicWidth.takeIf { it > 0 }?.toFloat() ?: cw
                val ih = d.intrinsicHeight.takeIf { it > 0 }?.toFloat() ?: ch
                val s = min(cw / iw, ch / ih)
                val dw = (iw * s).roundToInt().coerceAtLeast(1)
                val dh = (ih * s).roundToInt().coerceAtLeast(1)
                val left = ((cw - dw) / 2f).roundToInt()
                val top = ((ch - dh) / 2f).roundToInt()
                runCatching {
                    d.setBounds(left, top, left + dw, top + dh)
                    drawIntoCanvas { canvas -> d.draw(canvas.nativeCanvas) }
                }
            }
        } else if (cachedStatic != null) {
            Image(cachedStatic!!, contentDescription, modifier, contentScale = ContentScale.Fit)
        } else {
            Canvas(modifier) {
                val cw = size.width
                val ch = size.height
                if (cw < 1f || ch < 1f) return@Canvas
                val iw = d.intrinsicWidth.takeIf { it > 0 }?.toFloat() ?: cw
                val ih = d.intrinsicHeight.takeIf { it > 0 }?.toFloat() ?: ch
                val s = min(cw / iw, ch / ih)
                val dw = (iw * s).roundToInt().coerceAtLeast(1)
                val dh = (ih * s).roundToInt().coerceAtLeast(1)
                val left = ((cw - dw) / 2f).roundToInt()
                val top = ((ch - dh) / 2f).roundToInt()
                runCatching {
                    d.setBounds(left, top, left + dw, top + dh)
                    drawIntoCanvas { canvas -> d.draw(canvas.nativeCanvas) }
                }
            }
        }
    } else if (cachedStatic != null) {
        Image(cachedStatic!!, contentDescription, modifier, contentScale = ContentScale.Fit)
    } else if (fallbackBitmap != null) {
        Image(fallbackBitmap, contentDescription, modifier, contentScale = ContentScale.Fit)
    } else {
        Box(modifier)
    }
}
