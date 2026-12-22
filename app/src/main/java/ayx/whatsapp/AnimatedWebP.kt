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

private fun extractFrameChunk(webp: ByteArray): ByteArray? {
    if (webp.size < 12) return null
    if (tagAt(webp, 0) != "RIFF" || tagAt(webp, 8) != "WEBP") return null
    var off = 12
    while (off + 8 <= webp.size) {
        val tag = tagAt(webp, off)
        val size = le32At(webp, off + 4)
        if (size < 0 || off + 8 + size > webp.size) return null
        if (tag == "VP8 " || tag == "VP8L") {
            return webp.copyOfRange(off, off + 8 + size)
        }
        off += 8 + size + (size and 1)
    }
    return null
}

// ---------------------------------------------------------------------------
// Animated WebP muxer & strict spec validator
// ---------------------------------------------------------------------------

fun muxAnimatedWebP(
    frames: List<ByteArray>,
    width: Int,
    height: Int,
    frameDurationMs: Int,
    loopCount: Int = 0,
): ByteArray? {
    if (frames.isEmpty() || width <= 0 || height <= 0 || frameDurationMs <= 0) return null
    for (f in frames) {
        if (f.size < 9) return null
        val tag = tagAt(f, 0)
        if (tag != "VP8 " && tag != "VP8L") return null
        val sz = le32At(f, 4)
        if (sz + 8 != f.size && sz + 8 + 1 != f.size) return null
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
        anmf.write(0x05) // dispose to bg (0x01) + no-blend (0x04)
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
                if (duration <= 0 || flags and 0x03 > 1 || flags and 0xF8 != 0) return false
                val subOff = dataOff + 16
                val subTag = tagAt(bytes, subOff)
                if (subTag != "VP8 " && subTag != "VP8L") return false
                val subSize = le32At(bytes, subOff + 4)
                if (subSize < 1) return false
                if (size != 16 + 8 + subSize && size != 16 + 8 + subSize + 1) return false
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

private fun compressWebP(bmp: Bitmap, quality: Int, out: ByteArrayOutputStream): Boolean {
    return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
        bmp.compress(Bitmap.CompressFormat.WEBP_LOSSLESS, quality, out)
    } else {
        @Suppress("DEPRECATION")
        bmp.compress(Bitmap.CompressFormat.WEBP, quality, out)
    }
}

// ---------------------------------------------------------------------------
// Offline animated Emoji WebP generator (clean fallback when CDN offline)
// ---------------------------------------------------------------------------

fun renderStaticEmojiWebP(emoji: String, sizePx: Int = 512): ByteArray? = runCatching {
    val bmp = Bitmap.createBitmap(sizePx, sizePx, Bitmap.Config.ARGB_8888)
    val canvas = Canvas(bmp)
    val p = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        textSize = sizePx * 0.68f
        textAlign = Paint.Align.CENTER
        typeface = Typeface.DEFAULT
    }
    val fm = p.fontMetrics
    val cy = sizePx / 2f - (fm.ascent + fm.descent) / 2f
    canvas.drawText(emoji, sizePx / 2f, cy, p)
    val out = ByteArrayOutputStream()
    compressWebP(bmp, 90, out)
    bmp.recycle()
    out.toByteArray()
}.getOrNull()

fun renderAnimatedEmojiWebP(
    emoji: String,
    animStyle: String = "bounce",
    sizePx: Int = 512,
): ByteArray? {
    val presets = listOf(8 to sizePx, 6 to sizePx, 6 to 384, 4 to 384)
    for ((frameCount, canvasSize) in presets) {
        val frames = ArrayList<ByteArray>(frameCount)
        for (i in 0 until frameCount) {
            val phase = i.toFloat() / frameCount.coerceAtLeast(1)
            val rad = (phase * 2.0 * PI).toFloat()
            val bmp = Bitmap.createBitmap(canvasSize, canvasSize, Bitmap.Config.ARGB_8888)
            val c = Canvas(bmp)
            c.save()
            c.translate(canvasSize / 2f, canvasSize / 2f)
            when (animStyle) {
                "pulse" -> {
                    val s = 0.88f + 0.14f * ((sin(rad) + 1f) * 0.5f)
                    c.scale(s, s)
                    c.rotate(4f * cos(rad))
                }
                "wobble" -> {
                    val rot = 12f * sin(rad)
                    val s = 0.94f + 0.06f * cos(rad * 2f)
                    c.rotate(rot)
                    c.scale(s, s)
                }
                else -> { // bounce
                    val dy = -canvasSize * 0.06f * kotlin.math.abs(sin(rad))
                    val sx = 1f + 0.07f * cos(rad * 2f)
                    val sy = 1f - 0.07f * cos(rad * 2f)
                    c.translate(0f, dy)
                    c.scale(sx, sy)
                }
            }
            val p = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                textSize = canvasSize * 0.64f
                textAlign = Paint.Align.CENTER
            }
            val fm = p.fontMetrics
            val y = -(fm.ascent + fm.descent) / 2f
            c.drawText(emoji, 0f, y, p)
            c.restore()
            val out = ByteArrayOutputStream()
            val ok = compressWebP(bmp, 90, out)
            if (ok) extractFrameChunk(out.toByteArray())?.let { frames.add(it) }
            bmp.recycle()
        }
        if (frames.size < 2) continue
        val muxed = muxAnimatedWebP(frames, canvasSize, canvasSize, 95) ?: continue
        if (muxed.size <= 500_000 && validateAnimatedWebP(muxed, frames.size, canvasSize, canvasSize)) {
            return muxed
        }
    }
    return renderStaticEmojiWebP(emoji, sizePx)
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

/**
 * Renders an animated or static WebP/GIF sticker directly onto Compose Canvas
 * (transparent background, hardware-friendly, Liquid Glass compatible).
 */
@Composable
fun AnimatedStickerImage(
    file: File?,
    fallbackBitmap: ImageBitmap? = null,
    modifier: Modifier = Modifier,
    paused: Boolean = false,
    contentDescription: String = "sticker",
) {
    val path = file?.absolutePath
    val exists = file != null && file.isFile && file.length() > 0L
    val sig = if (exists) "${file!!.length()}:${file.lastModified()}" else ""

    var drawable by remember(path, sig) { mutableStateOf<Drawable?>(null) }
    LaunchedEffect(path, sig) {
        drawable = if (exists && Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            withContext(Dispatchers.IO) {
                runCatching { ImageDecoder.decodeDrawable(ImageDecoder.createSource(file!!)) }.getOrNull()
            }
        } else null
    }

    val d = drawable
    if (d != null) {
        var tick by remember(d) { mutableIntStateOf(0) }
        val mainHandler = remember { Handler(Looper.getMainLooper()) }
        DisposableEffect(d, paused) {
            val isAnim = Build.VERSION.SDK_INT >= Build.VERSION_CODES.P && d is AnimatedImageDrawable
            val cb = object : Drawable.Callback {
                override fun invalidateDrawable(who: Drawable) {
                    tick++
                }
                override fun scheduleDrawable(who: Drawable, what: Runnable, `when`: Long) {
                    mainHandler.postAtTime(what, who, `when`)
                }
                override fun unscheduleDrawable(who: Drawable, what: Runnable) {
                    mainHandler.removeCallbacks(what, who)
                }
            }
            if (isAnim) {
                @Suppress("NewApi")
                val anim = d as AnimatedImageDrawable
                anim.repeatCount = AnimatedImageDrawable.REPEAT_INFINITE
                anim.callback = cb
                if (!paused) runCatching { anim.start() } else runCatching { anim.stop() }
            }
            onDispose {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P && d is AnimatedImageDrawable) {
                    runCatching { d.stop() }
                    d.callback = null
                    mainHandler.removeCallbacksAndMessages(d)
                }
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
    } else if (fallbackBitmap != null) {
        Image(fallbackBitmap, contentDescription, modifier, contentScale = ContentScale.Fit)
    } else {
        Box(modifier)
    }
}
