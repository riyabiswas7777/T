package ayx.whatsapp

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.graphics.Rect
import android.graphics.RectF
import android.os.SystemClock
import android.view.View
import android.view.animation.PathInterpolator
import androidx.core.graphics.PathParser
import kotlin.math.PI
import kotlin.math.min
import kotlin.math.sin

/**
 * Renders the WhatsAyX brush lettering, zoom, sparkles and smooth fade-out using
 * pre-baked ARGB_8888 wordmark bitmaps and true wall-clock timing anchored on first draw.
 */
internal class WhatsAyxIntroView(
    context: Context,
    private val onFinished: (View) -> Unit,
    private val onRevealStart: (() -> Unit)? = null,
    private val onHoldReached: (() -> Unit)? = null,
) : View(context) {
    companion object {
        private const val WORDMARK_W = 832f
        private const val WORDMARK_H = 352f
        private const val CACHE_SCALE = 1.5f
        private const val HOLD_END_MS = 1120
    }

    private val ink = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.WHITE }
    private val bmpPaint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG).apply { color = Color.WHITE }

    private val openingStroke = outline(R.string.intro_swoosh)
    private val letters = listOf(
        Letter(outline(R.string.intro_w), 105f, 230f, 110, 95),
        Letter(outline(R.string.intro_hat), 209f, 431f, 195, 245),
        Letter(outline(R.string.intro_s), 395f, 491f, 345, 115),
        Letter(outline(R.string.intro_a), 456f, 559f, 415, 120),
        Letter(outline(R.string.intro_y), 549f, 608f, 485, 115),
        Letter(outline(R.string.intro_x), 592f, 728f, 555, 145),
    )
    private val revealEndMs = letters.maxOf { it.start + it.duration }
    private val wordmark = Path().apply { letters.forEach { addPath(it.path) } }
    private val bounds = RectF().also { wordmark.computeBounds(it, true) }

    // Pre-baked ARGB_8888 bitmaps eliminate ALPHA_8 shader recompilation & per-frame path tessellation.
    @Volatile
    private var wordmarkBmp: Bitmap? = null
    private var completedBmp: Bitmap? = null
    private var completedCount = 0
    private val cacheW = (WORDMARK_W * CACHE_SCALE).toInt()
    private val cacheH = (WORDMARK_H * CACHE_SCALE).toInt()
    private val bmpSrcRect = Rect(0, 0, cacheW, cacheH)
    private val bmpDstRect = RectF(0f, 0f, WORDMARK_W, WORDMARK_H)

    private val sparkles = listOf(
        Sparkle(134f, 91f, 17f, 680, 220),
        Sparkle(288f, 57f, 21f, 705, 250),
        Sparkle(429f, 286f, 16f, 755, 220),
        Sparkle(531f, 73f, 23f, 785, 235),
        Sparkle(659f, 117f, 18f, 835, 215),
        Sparkle(384f, 65f, 14f, 865, 225),
        Sparkle(728f, 225f, 7f, 920, 170),
        Sparkle(211f, 299f, 13f, 925, 190),
    )

    private var animStartMs = -1L
    private var centerX = 0f
    private var centerY = 0f
    private var exiting = false
    private var holdDispatched = false
    @Volatile
    private var detached = false
    private var contentIsReady = false

    fun contentReady() {
        if (!contentIsReady) {
            contentIsReady = true
            postInvalidateOnAnimation()
        }
    }

    init {
        setBackgroundColor(resources.getColor(R.color.ic_launcher_background, context.theme))
        importantForAccessibility = IMPORTANT_FOR_ACCESSIBILITY_NO
        Thread({
            val bmp = Bitmap.createBitmap(cacheW, cacheH, Bitmap.Config.ARGB_8888)
            val c = Canvas(bmp)
            c.scale(CACHE_SCALE, CACHE_SCALE)
            val p = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.WHITE; style = Paint.Style.FILL }
            c.drawPath(wordmark, p)
            if (detached) {
                bmp.recycle()
            } else {
                wordmarkBmp = bmp
            }
        }, "ayx-intro-bake").start()
    }

    private fun outline(resource: Int): Path =
        requireNotNull(PathParser.createPathFromPathData(resources.getString(resource)))

    override fun onSizeChanged(w: Int, h: Int, oldw: Int, oldh: Int) {
        super.onSizeChanged(w, h, oldw, oldh)
        centerX = w * 0.5f
        centerY = h * 0.5f
        if (completedBmp == null && w > 0 && h > 0) {
            completedBmp = Bitmap.createBitmap(cacheW, cacheH, Bitmap.Config.ARGB_8888)
        }
    }

    override fun onDetachedFromWindow() {
        detached = true
        super.onDetachedFromWindow()
        animate().cancel()
        wordmarkBmp?.recycle()
        wordmarkBmp = null
        completedBmp?.recycle()
        completedBmp = null
    }

    private fun updateCompletedLettersCache(doneCount: Int) {
        val bmp = completedBmp ?: return
        if (doneCount <= completedCount) return
        val c = Canvas(bmp)
        c.scale(CACHE_SCALE, CACHE_SCALE)
        val p = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.WHITE; style = Paint.Style.FILL }
        for (i in completedCount until doneCount) {
            c.drawPath(letters[i].path, p)
        }
        completedCount = doneCount
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        val now = SystemClock.uptimeMillis()
        if (animStartMs < 0L) animStartMs = now
        val elapsed = if (exiting) HOLD_END_MS else (now - animStartMs).coerceIn(0L, HOLD_END_MS.toLong()).toInt()

        val unit = min(width, height) / 1080f
        val zoomTime = progress(elapsed, 640, 480)
        val zoom = 1f + .13f * zoomTime * zoomTime * zoomTime * (10f + zoomTime * (6f * zoomTime - 15f))

        val saved = canvas.save()
        canvas.translate(if (centerX > 0f) centerX else width * 0.5f, if (centerY > 0f) centerY else height * 0.5f)
        canvas.scale(unit * zoom, unit * zoom)
        canvas.translate(-bounds.centerX(), -bounds.centerY())

        if (elapsed < revealEndMs) {
            drawOpeningStroke(canvas, elapsed)
            var done = 0
            while (done < letters.size && progress(elapsed, letters[done].start, letters[done].duration) >= 1f) {
                done++
            }
            if (done > 0) {
                updateCompletedLettersCache(done)
                completedBmp?.let { bmp ->
                    bmpPaint.alpha = 255
                    canvas.drawBitmap(bmp, bmpSrcRect, bmpDstRect, bmpPaint)
                }
            }
            for (i in done until letters.size) {
                drawActiveLetter(canvas, letters[i], elapsed)
            }
        } else {
            val bmp = wordmarkBmp
            if (bmp != null) {
                bmpPaint.alpha = 255
                canvas.drawBitmap(bmp, bmpSrcRect, bmpDstRect, bmpPaint)
            } else {
                ink.alpha = 255
                canvas.drawPath(wordmark, ink)
            }
        }
        for (sparkle in sparkles) drawSparkle(canvas, sparkle, elapsed)
        canvas.restoreToCount(saved)

        if (!exiting) {
            if (elapsed >= HOLD_END_MS && !holdDispatched) {
                holdDispatched = true
                onHoldReached?.let { cb -> post { cb() } }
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
            .scaleX(1.06f)
            .scaleY(1.06f)
            .setDuration(240L)
            .setInterpolator(PathInterpolator(0.22f, 1f, 0.36f, 1f))
            .withLayer()
            .withEndAction { onFinished(this) }
            .start()
    }

    private fun drawOpeningStroke(canvas: Canvas, elapsed: Int) {
        if (elapsed >= 340) return
        val saved = canvas.save()
        val reveal = ease(progress(elapsed, 0, 130))
        canvas.clipRect(90f, 0f, 90f + 205f * reveal, WORDMARK_H)
        ink.alpha = (255 * (1f - ease(progress(elapsed, 240, 100)))).toInt()
        canvas.drawPath(openingStroke, ink)
        canvas.restoreToCount(saved)
    }

    private fun drawActiveLetter(canvas: Canvas, letter: Letter, elapsed: Int) {
        val t = progress(elapsed, letter.start, letter.duration)
        if (t <= 0f || t >= 1f) return
        val lift = (1f - t) * (1f - t)
        val saved = canvas.save()
        canvas.translate(17f * lift, -26f * lift)
        canvas.scale(1f + .12f * lift, 1f + .12f * lift, letter.left, 180f)
        val span = letter.right - letter.left + 2f
        val edge = letter.left - 1f + span * ease(t)
        canvas.clipRect(letter.left - 1f, 0f, edge + 28f * (1f - t), WORDMARK_H)
        ink.alpha = (102 * (1f - lift)).toInt()
        canvas.drawPath(letter.path, ink)
        canvas.clipRect(letter.left - 1f, 0f, edge, WORDMARK_H)
        ink.alpha = (255 * (1f - lift)).toInt()
        canvas.drawPath(letter.path, ink)
        canvas.restoreToCount(saved)
    }

    private fun drawSparkle(canvas: Canvas, sparkle: Sparkle, elapsed: Int) {
        val t = progress(elapsed, sparkle.start, sparkle.duration)
        if (t == 0f || t == 1f) return
        val pulse = sin(PI * t).toFloat()
        val r = sparkle.radius * pulse
        ink.alpha = (220 * pulse).toInt()
        ink.strokeWidth = 2.7f
        canvas.drawLine(sparkle.x - r, sparkle.y - r, sparkle.x + r, sparkle.y + r, ink)
        canvas.drawLine(sparkle.x - r, sparkle.y + r, sparkle.x + r, sparkle.y - r, ink)
    }

    private fun progress(time: Int, start: Int, duration: Int) =
        ((time - start).toFloat() / duration).coerceIn(0f, 1f)

    private fun ease(t: Float) = t * t * (3f - 2f * t)

    private data class Letter(val path: Path, val left: Float, val right: Float, val start: Int, val duration: Int)
    private data class Sparkle(val x: Float, val y: Float, val radius: Float, val start: Int, val duration: Int)
}
