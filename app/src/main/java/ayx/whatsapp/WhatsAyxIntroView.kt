package ayx.whatsapp

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.graphics.PorterDuff
import android.graphics.PorterDuffXfermode
import android.graphics.RadialGradient
import android.graphics.Rect
import android.graphics.RectF
import android.graphics.Shader
import android.os.SystemClock
import android.view.View
import android.view.animation.PathInterpolator
import androidx.core.graphics.PathParser
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.sin

/**
 * Full-screen Material 3 Expressive splash view for WhatsAyX:
 * - Pure OLED #000000 canvas with subtle breathing emerald bloom
 * - Counter-rotating 12-lobed outer scalloped ring & spring-spinning 6-lobed cookie badge
 *   (matching the expressive scalloped loading shape geometry)
 * - Upright WhatsAyX emblem centered inside the rotating cookie badge
 * - Crisp pre-baked wordmark sliding softly below the emblem
 * - Zero main-thread path rasterization: every shape/logo/wordmark is pre-baked off-thread
 * - Frame-synced depth-fade reveal once startup content is ready
 */
internal class WhatsAyxIntroView(
    context: Context,
    private val onFinished: (View) -> Unit,
    private val onRevealStart: (() -> Unit)? = null,
    private val onLettersComplete: (() -> Unit)? = null,
) : View(context) {
    companion object {
        private const val WORDMARK_W = 832f
        private const val WORDMARK_H = 352f
        private const val CACHE_SCALE = 1.2f
        private const val COOKIE_BMP_PX = 512
        private const val LOGO_BMP_PX = 384
        private const val READY_DISPATCH_MS = 720
        private const val HOLD_END_MS = 1080
    }

    private val bmpPaint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
    private val glowPaint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
    private val ringPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        color = 0xFF25D366.toInt()
    }

    private val wordmark = Path().apply {
        listOf(
            R.string.intro_w,
            R.string.intro_hat,
            R.string.intro_s,
            R.string.intro_a,
            R.string.intro_y,
            R.string.intro_x,
        ).forEach { addPath(outline(it)) }
    }
    private val bounds = RectF().also { wordmark.computeBounds(it, true) }

    @Volatile private var cookie6Bmp: Bitmap? = null
    @Volatile private var cookie12RingBmp: Bitmap? = null
    @Volatile private var logoBmp: Bitmap? = null
    @Volatile private var wordmarkBmp: Bitmap? = null
    @Volatile private var auroraBmp: Bitmap? = null

    private val wordmarkCacheW = (WORDMARK_W * CACHE_SCALE).toInt()
    private val wordmarkCacheH = (WORDMARK_H * CACHE_SCALE).toInt()
    private val wordmarkSrc = Rect(0, 0, wordmarkCacheW, wordmarkCacheH)
    private val dstRect = RectF()

    private var animStartMs = -1L
    private var centerX = 0f
    private var centerY = 0f
    private var exiting = false
    private var lettersDispatched = false
    @Volatile private var detached = false
    private var contentIsReady = false

    fun contentReady() {
        if (!contentIsReady) {
            contentIsReady = true
            postInvalidateOnAnimation()
        }
    }

    init {
        setLayerType(LAYER_TYPE_HARDWARE, null)
        setBackgroundColor(Color.BLACK)
        importantForAccessibility = IMPORTANT_FOR_ACCESSIBILITY_NO
        val appRes = context.resources
        Thread({
            val c6 = bakeCookieBitmap(COOKIE_BMP_PX, lobes = 6, amp = 0.16f, fillColor = 0xFF142119.toInt(), strokeColor = 0x8825D366.toInt(), strokePx = 7f)
            val c12 = bakeCookieBitmap(COOKIE_BMP_PX, lobes = 12, amp = 0.10f, fillColor = 0x00000000, strokeColor = 0x3825D366, strokePx = 5f)
            val lg = bakeCircularLogo(appRes, R.drawable.ic_preview_ayx_green, LOGO_BMP_PX)

            val wBmp = Bitmap.createBitmap(wordmarkCacheW, wordmarkCacheH, Bitmap.Config.ARGB_8888)
            Canvas(wBmp).apply {
                scale(CACHE_SCALE, CACHE_SCALE)
                drawPath(wordmark, Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = Color.WHITE
                    style = Paint.Style.FILL
                })
            }

            val aBmp = Bitmap.createBitmap(224, 224, Bitmap.Config.ARGB_8888)
            Canvas(aBmp).apply {
                val p = Paint(Paint.ANTI_ALIAS_FLAG)
                p.shader = RadialGradient(
                    112f, 112f, 112f,
                    intArrayOf(0x4225D366, 0x1A0E7A4E, 0x00000000),
                    floatArrayOf(0f, 0.50f, 1f),
                    Shader.TileMode.CLAMP,
                )
                drawCircle(112f, 112f, 112f, p)
            }

            if (detached) {
                c6.recycle()
                c12.recycle()
                lg?.recycle()
                wBmp.recycle()
                aBmp.recycle()
            } else {
                cookie6Bmp = c6
                cookie12RingBmp = c12
                logoBmp = lg
                wordmarkBmp = wBmp
                auroraBmp = aBmp
            }
        }, "ayx-intro-bake").start()
    }

    private fun buildCookiePath(size: Float, lobes: Int, amp: Float): Path {
        val path = Path()
        val cx = size * 0.5f
        val cy = size * 0.5f
        val rMax = size * 0.46f
        val steps = 144
        for (i in 0 until steps) {
            val th = i * (2f * PI.toFloat() / steps)
            val r = rMax * ((1f - amp) + amp * (cos(lobes * th) + 1f) * 0.5f)
            val x = cx + r * cos(th)
            val y = cy + r * sin(th)
            if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
        }
        path.close()
        return path
    }

    private fun bakeCookieBitmap(
        px: Int,
        lobes: Int,
        amp: Float,
        fillColor: Int,
        strokeColor: Int,
        strokePx: Float,
    ): Bitmap {
        val bmp = Bitmap.createBitmap(px, px, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        val path = buildCookiePath(px.toFloat(), lobes, amp)
        if (Color.alpha(fillColor) > 0) {
            c.drawPath(
                path,
                Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    style = Paint.Style.FILL
                    shader = RadialGradient(
                        px * 0.35f, px * 0.28f, px * 0.72f,
                        intArrayOf(0xFF1F3829.toInt(), fillColor, 0xFF0A110D.toInt()),
                        floatArrayOf(0f, 0.55f, 1f),
                        Shader.TileMode.CLAMP,
                    )
                },
            )
        }
        if (Color.alpha(strokeColor) > 0) {
            c.drawPath(
                path,
                Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    style = Paint.Style.STROKE
                    color = strokeColor
                    this.strokeWidth = strokePx
                    strokeJoin = Paint.Join.ROUND
                },
            )
        }
        return bmp
    }

    private fun bakeCircularLogo(res: android.content.res.Resources, resId: Int, targetPx: Int): Bitmap? = runCatching {
        val boundsOpts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeResource(res, resId, boundsOpts)
        var sample = 1
        while (boundsOpts.outWidth / (sample * 2) >= targetPx && boundsOpts.outHeight / (sample * 2) >= targetPx) {
            sample *= 2
        }
        val raw = BitmapFactory.decodeResource(res, resId, BitmapFactory.Options().apply { inSampleSize = sample })
            ?: return null
        val out = Bitmap.createBitmap(targetPx, targetPx, Bitmap.Config.ARGB_8888)
        val c = Canvas(out)
        val p = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
        val r = targetPx * 0.5f
        c.drawCircle(r, r, r, p)
        p.xfermode = PorterDuffXfermode(PorterDuff.Mode.SRC_IN)
        c.drawBitmap(raw, null, RectF(0f, 0f, targetPx.toFloat(), targetPx.toFloat()), p)
        p.xfermode = null
        raw.recycle()
        out
    }.getOrNull()

    private fun outline(resource: Int): Path =
        requireNotNull(PathParser.createPathFromPathData(resources.getString(resource)))

    override fun onSizeChanged(w: Int, h: Int, oldw: Int, oldh: Int) {
        super.onSizeChanged(w, h, oldw, oldh)
        centerX = w * 0.5f
        centerY = h * 0.5f
    }

    override fun onDetachedFromWindow() {
        detached = true
        super.onDetachedFromWindow()
        animate().cancel()
        cookie6Bmp?.recycle(); cookie6Bmp = null
        cookie12RingBmp?.recycle(); cookie12RingBmp = null
        logoBmp?.recycle(); logoBmp = null
        wordmarkBmp?.recycle(); wordmarkBmp = null
        auroraBmp?.recycle(); auroraBmp = null
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        val now = SystemClock.uptimeMillis()
        if (animStartMs < 0L) animStartMs = now
        val rawElapsed = (now - animStartMs).coerceAtLeast(0L).toInt()
        val elapsed = if (exiting) HOLD_END_MS else rawElapsed.coerceIn(0, HOLD_END_MS)

        val cx = if (centerX > 0f) centerX else width * 0.5f
        val cy = (if (centerY > 0f) centerY else height * 0.5f) - min(width, height) * 0.04f
        val minDim = min(width, height).toFloat().coerceAtLeast(1f)
        val unit = minDim / 1080f

        val introAlpha = easeOutCubic(progress(elapsed, 0, 220))
        val popT = easeOutBack(progress(elapsed, 0, 620))
        val idleDrift = rawElapsed * 0.022f
        val cookieSpin = 60f * easeOutCubic(progress(elapsed, 40, 820)) + idleDrift
        val outerSpin = -cookieSpin * 0.55f

        // 1. Soft breathing atmospheric emerald bloom
        auroraBmp?.let { ab ->
            val breath = 0.60f + 0.40f * sin(PI * (rawElapsed % 1600) / 1600.0).toFloat()
            val rad = minDim * 0.44f
            dstRect.set(cx - rad, cy - rad, cx + rad, cy + rad)
            glowPaint.alpha = (255 * introAlpha * breath).toInt().coerceIn(0, 255)
            canvas.drawBitmap(ab, null, dstRect, glowPaint)
        }

        // 2. Subtle expanding emerald pulse ring
        val ringT = progress(elapsed, 480, 560)
        if (ringT > 0f && ringT < 1f) {
            val re = easeOutCubic(ringT)
            val rad = minDim * (0.18f + 0.24f * re)
            ringPaint.strokeWidth = (3.4f * (1f - re)).coerceAtLeast(0.8f) * unit
            ringPaint.alpha = (110 * (1f - re) * (1f - re)).toInt()
            canvas.drawCircle(cx, cy, rad, ringPaint)
        }

        // 3. Counter-rotating 12-lobed outer scalloped cookie halo
        cookie12RingBmp?.let { c12 ->
            val scale = (0.72f + 0.28f * easeOutCubic(progress(elapsed, 0, 560))).coerceAtLeast(0.1f)
            val half = minDim * 0.255f * scale
            val saved = canvas.save()
            canvas.rotate(outerSpin, cx, cy)
            dstRect.set(cx - half, cy - half, cx + half, cy + half)
            bmpPaint.alpha = (230 * introAlpha).toInt().coerceIn(0, 255)
            canvas.drawBitmap(c12, null, dstRect, bmpPaint)
            canvas.restoreToCount(saved)
        }

        // 4. Expressive spring-popping rotating 6-lobed cookie container
        cookie6Bmp?.let { c6 ->
            val scale = (0.56f + 0.44f * popT).coerceAtLeast(0.1f)
            val half = minDim * 0.195f * scale
            val saved = canvas.save()
            canvas.rotate(cookieSpin, cx, cy)
            dstRect.set(cx - half, cy - half, cx + half, cy + half)
            bmpPaint.alpha = (255 * introAlpha).toInt().coerceIn(0, 255)
            canvas.drawBitmap(c6, null, dstRect, bmpPaint)
            canvas.restoreToCount(saved)
        }

        // 5. Upright WhatsAyX emblem inside the rotating cookie badge
        logoBmp?.let { lg ->
            val scale = (0.58f + 0.42f * popT).coerceAtLeast(0.1f)
            val half = minDim * 0.118f * scale
            dstRect.set(cx - half, cy - half, cx + half, cy + half)
            bmpPaint.alpha = (255 * introAlpha).toInt().coerceIn(0, 255)
            canvas.drawBitmap(lg, null, dstRect, bmpPaint)
        }

        // 6. Crisp WhatsAyX wordmark gliding smoothly underneath
        val textT = easeOutCubic(progress(elapsed, 200, 480))
        wordmarkBmp?.let { wb ->
            val wmScale = (minDim * 0.44f) / bounds.width().coerceAtLeast(1f)
            val slideY = (1f - textT) * 28f * unit
            val wy = cy + minDim * 0.285f + slideY
            val saved = canvas.save()
            canvas.translate(cx, wy)
            canvas.scale(wmScale, wmScale)
            canvas.translate(-bounds.centerX(), -bounds.centerY())
            dstRect.set(0f, 0f, WORDMARK_W, WORDMARK_H)
            bmpPaint.alpha = (255 * textT).toInt().coerceIn(0, 255)
            canvas.drawBitmap(wb, wordmarkSrc, dstRect, bmpPaint)
            canvas.restoreToCount(saved)
        }

        if (!exiting) {
            if (elapsed >= READY_DISPATCH_MS && !lettersDispatched) {
                lettersDispatched = true
                onLettersComplete?.let { cb -> post { cb() } }
            }
            if (elapsed < HOLD_END_MS || !contentIsReady) {
                postInvalidateOnAnimation()
            } else {
                exiting = true
                post { startSmoothExit() }
            }
        }
    }

    private fun startSmoothExit() {
        onRevealStart?.invoke()
        animate()
            .alpha(0f)
            .scaleX(1.04f)
            .scaleY(1.04f)
            .setDuration(240L)
            .setInterpolator(PathInterpolator(0.22f, 1f, 0.36f, 1f))
            .withEndAction {
                visibility = GONE
                post { onFinished(this) }
            }
            .start()
    }

    private fun progress(time: Int, start: Int, duration: Int) =
        ((time - start).toFloat() / duration).coerceIn(0f, 1f)

    private fun easeOutCubic(t: Float): Float {
        val inv = 1f - t
        return 1f - inv * inv * inv
    }

    private fun easeOutBack(t: Float): Float {
        val c1 = 1.45f
        val c3 = c1 + 1f
        val u = t - 1f
        return (1f + c3 * u.pow(3) + c1 * u.pow(2)).coerceIn(0f, 1.12f)
    }
}
