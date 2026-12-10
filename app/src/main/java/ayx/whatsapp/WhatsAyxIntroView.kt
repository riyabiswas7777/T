package ayx.whatsapp

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.Path
import android.graphics.Rect
import android.graphics.RectF
import android.graphics.Shader
import android.os.SystemClock
import android.view.View
import android.view.animation.PathInterpolator
import androidx.core.graphics.PathParser
import kotlin.math.PI
import kotlin.math.min
import kotlin.math.sin

/**
 * Renders the WhatsAyX brush lettering, sheen sweep, sparkles and exit transition without
 * per-frame GPU path re-tessellation or main-thread invalidation loops inside onDraw.
 */
internal class WhatsAyxIntroView(
    context: Context,
    private val onFinished: (View) -> Unit,
    private val onRevealStart: (() -> Unit)? = null,
) : View(context) {
    companion object {
        private const val WORDMARK_W = 832f
        private const val WORDMARK_H = 352f
        private const val CACHE_SCALE = 2f
        private const val HOLD_END_MS = 1650
    }

    private val ink = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.WHITE }
    private val bmpPaint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG).apply { color = Color.WHITE }
    private val sheenPaint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)

    private val openingStroke = outline(R.string.intro_swoosh)
    private val letters = listOf(
        Letter(outline(R.string.intro_w), 105f, 230f, 155, 125),
        Letter(outline(R.string.intro_hat), 209f, 431f, 268, 335),
        Letter(outline(R.string.intro_s), 395f, 491f, 473, 154),
        Letter(outline(R.string.intro_a), 456f, 559f, 560, 160),
        Letter(outline(R.string.intro_y), 549f, 608f, 655, 155),
        Letter(outline(R.string.intro_x), 592f, 728f, 746, 190),
    )
    private val revealEndMs = letters.maxOf { it.start + it.duration }
    private val wordmark = Path().apply { letters.forEach { addPath(it.path) } }
    private val bounds = RectF().also { wordmark.computeBounds(it, true) }

    // Pre-baked ALPHA_8 mask eliminates GPU vector path tessellation while zooming & shimmering.
    private var wordmarkMask: Bitmap? = null
    private var completedMask: Bitmap? = null
    private var completedCount = 0
    private val maskSrcRect = Rect(0, 0, (WORDMARK_W * CACHE_SCALE).toInt(), (WORDMARK_H * CACHE_SCALE).toInt())
    private val maskDstRect = RectF(0f, 0f, WORDMARK_W, WORDMARK_H)

    private val sweepMatrix = Matrix()
    private val sweep = LinearGradient(
        -58f, 0f, 58f, -30f,
        intArrayOf(Color.TRANSPARENT, 0x704e5671, 0xbaffffff.toInt(), Color.TRANSPARENT),
        floatArrayOf(0f, .40f, .64f, 1f),
        Shader.TileMode.CLAMP,
    )
    private val sparkles = listOf(
        Sparkle(134f, 91f, 17f, 965, 305),
        Sparkle(288f, 57f, 21f, 998, 360),
        Sparkle(429f, 286f, 16f, 1070, 312),
        Sparkle(531f, 73f, 23f, 1108, 333),
        Sparkle(659f, 117f, 18f, 1180, 295),
        Sparkle(384f, 65f, 14f, 1223, 319),
        Sparkle(728f, 225f, 7f, 1312, 225),
        Sparkle(211f, 299f, 13f, 1318, 306),
    )

    private var lastFrameMs = -1L
    private var animElapsedMs = 0L
    private var centerX = 0f
    private var centerY = 0f
    private var exiting = false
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
        sheenPaint.shader = sweep
    }

    private fun outline(resource: Int): Path =
        requireNotNull(PathParser.createPathFromPathData(resources.getString(resource)))

    override fun onSizeChanged(w: Int, h: Int, oldw: Int, oldh: Int) {
        super.onSizeChanged(w, h, oldw, oldh)
        centerX = w * 0.5f
        centerY = h * 0.5f
        if (wordmarkMask == null && w > 0 && h > 0) {
            wordmarkMask = bakeMask { c, p -> c.drawPath(wordmark, p) }
            completedMask = Bitmap.createBitmap(maskSrcRect.width(), maskSrcRect.height(), Bitmap.Config.ALPHA_8)
        }
    }

    override fun onDetachedFromWindow() {
        super.onDetachedFromWindow()
        animate().cancel()
        wordmarkMask?.recycle()
        wordmarkMask = null
        completedMask?.recycle()
        completedMask = null
    }

    private inline fun bakeMask(draw: (Canvas, Paint) -> Unit): Bitmap {
        val bmp = Bitmap.createBitmap(maskSrcRect.width(), maskSrcRect.height(), Bitmap.Config.ALPHA_8)
        val c = Canvas(bmp)
        c.scale(CACHE_SCALE, CACHE_SCALE)
        val p = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.WHITE; style = Paint.Style.FILL }
        draw(c, p)
        return bmp
    }

    private fun updateCompletedLettersCache(doneCount: Int) {
        val bmp = completedMask ?: return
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
        if (lastFrameMs < 0L) {
            lastFrameMs = now
        } else {
            // Clamp huge first-frame GC/init deltas so cursive strokes never visually skip.
            val delta = (now - lastFrameMs).coerceIn(0L, 34L)
            lastFrameMs = now
            animElapsedMs += delta
        }
        val elapsed = if (exiting) HOLD_END_MS else animElapsedMs.coerceAtMost(HOLD_END_MS.toLong()).toInt()

        val unit = min(width, height) / 1080f
        val zoomTime = progress(elapsed, 850, 800)
        val zoom = 1f + .16f * zoomTime * zoomTime * zoomTime * (10f + zoomTime * (6f * zoomTime - 15f))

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
                completedMask?.let { bmp ->
                    bmpPaint.alpha = 255
                    canvas.drawBitmap(bmp, maskSrcRect, maskDstRect, bmpPaint)
                }
            }
            for (i in done until letters.size) {
                drawActiveLetter(canvas, letters[i], elapsed)
            }
        } else {
            val mask = wordmarkMask
            if (mask != null) {
                bmpPaint.alpha = 255
                canvas.drawBitmap(mask, maskSrcRect, maskDstRect, bmpPaint)
                val reflection = progress(elapsed, 950, 620)
                if (reflection > 0f && reflection < 1f) {
                    val x = bounds.left - 120f + (bounds.width() + 240f) * ease(reflection)
                    sweepMatrix.setTranslate(x, bounds.centerY())
                    sweep.setLocalMatrix(sweepMatrix)
                    canvas.drawBitmap(mask, maskSrcRect, maskDstRect, sheenPaint)
                }
            } else {
                ink.alpha = 255
                canvas.drawPath(wordmark, ink)
            }
        }
        for (sparkle in sparkles) drawSparkle(canvas, sparkle, elapsed)
        canvas.restoreToCount(saved)

        if (!exiting) {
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
            .scaleX(1.09f)
            .scaleY(1.09f)
            .setDuration(360L)
            .setInterpolator(PathInterpolator(0.22f, 1f, 0.36f, 1f))
            .withLayer()
            .withEndAction { onFinished(this) }
            .start()
    }

    private fun drawOpeningStroke(canvas: Canvas, elapsed: Int) {
        if (elapsed >= 455) return
        val saved = canvas.save()
        val reveal = ease(progress(elapsed, 0, 178))
        canvas.clipRect(90f, 0f, 90f + 205f * reveal, WORDMARK_H)
        ink.alpha = (255 * (1f - ease(progress(elapsed, 330, 125)))).toInt()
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
