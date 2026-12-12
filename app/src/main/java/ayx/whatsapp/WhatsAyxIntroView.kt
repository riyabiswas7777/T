package ayx.whatsapp

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RadialGradient
import android.graphics.Rect
import android.graphics.RectF
import android.graphics.Shader
import android.os.SystemClock
import android.view.View
import android.view.animation.PathInterpolator
import androidx.core.graphics.PathParser
import kotlin.math.PI
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.sin

/**
 * Motion-graphics splash view for WhatsAyX:
 * - Atmospheric radial emerald bloom
 * - Fluid cubic-eased cursive write-on with glowing nib trail
 * - Expanding emerald halo shockwave & rotated 4-point diamond starburst glints
 * - Frame-synced GPU depth-fade handoff into already-rasterized app content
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
        private const val CACHE_SCALE = 1.5f
        private const val LETTERS_DONE_MS = 760
        private const val HOLD_END_MS = 1040
    }

    private val ink = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.WHITE }
    private val bmpPaint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG).apply { color = Color.WHITE }
    private val glowPaint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
    private val ringPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        color = 0xFF25D366.toInt()
    }

    private val openingStroke = outline(R.string.intro_swoosh)
    private val letters = listOf(
        Letter(outline(R.string.intro_w), 105f, 230f, 95, 105),
        Letter(outline(R.string.intro_hat), 209f, 431f, 180, 235),
        Letter(outline(R.string.intro_s), 395f, 491f, 325, 115),
        Letter(outline(R.string.intro_a), 456f, 559f, 405, 120),
        Letter(outline(R.string.intro_y), 549f, 608f, 485, 120),
        Letter(outline(R.string.intro_x), 592f, 728f, 565, 155),
    )
    private val revealEndMs = letters.maxOf { it.start + it.duration }
    private val wordmark = Path().apply { letters.forEach { addPath(it.path) } }
    private val bounds = RectF().also { wordmark.computeBounds(it, true) }

    @Volatile private var wordmarkBmp: Bitmap? = null
    @Volatile private var wordmarkHaloBmp: Bitmap? = null
    @Volatile private var auroraBmp: Bitmap? = null
    @Volatile private var nibGlowBmp: Bitmap? = null
    @Volatile private var sparkleBmp: Bitmap? = null
    // Per-letter pre-baked bitmaps: the reveal draws bitmap blits with a
    // clip instead of re-rasterizing filled paths twice per active letter
    // per frame (the mid-reveal frame drops), and completed letters blit
    // too — no software-canvas path drawing on the main thread at the
    // letter-completion moments near the end of the reveal.
    @Volatile private var letterBmps: List<Bitmap>? = null
    @Volatile private var swooshBmp: Bitmap? = null

    private val cacheW = (WORDMARK_W * CACHE_SCALE).toInt()
    private val cacheH = (WORDMARK_H * CACHE_SCALE).toInt()
    private val bmpSrcRect = Rect(0, 0, cacheW, cacheH)
    private val bmpDstRect = RectF(0f, 0f, WORDMARK_W, WORDMARK_H)
    private val auroraDstRect = RectF()
    private val sparkleDstRect = RectF()

    private val sparkles = listOf(
        Sparkle(138f, 92f, 22f, 640, 280, 12f),
        Sparkle(288f, 58f, 27f, 670, 290, -18f),
        Sparkle(430f, 286f, 21f, 700, 270, 24f),
        Sparkle(531f, 72f, 28f, 720, 280, -14f),
        Sparkle(660f, 114f, 23f, 740, 260, 20f),
        Sparkle(384f, 64f, 18f, 760, 240, -25f),
        Sparkle(726f, 224f, 14f, 780, 220, 15f),
        Sparkle(212f, 298f, 19f, 790, 210, -16f),
    )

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
        setBackgroundColor(resources.getColor(R.color.ic_launcher_background, context.theme))
        importantForAccessibility = IMPORTANT_FOR_ACCESSIBILITY_NO
        Thread({
            val wBmp = Bitmap.createBitmap(cacheW, cacheH, Bitmap.Config.ARGB_8888)
            Canvas(wBmp).apply {
                scale(CACHE_SCALE, CACHE_SCALE)
                drawPath(wordmark, Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = Color.WHITE
                    style = Paint.Style.FILL
                })
            }

            // Subtle emerald luminous halo baked once off-thread for crisp completion breath.
            val haloBmp = Bitmap.createBitmap(cacheW, cacheH, Bitmap.Config.ARGB_8888)
            Canvas(haloBmp).apply {
                scale(CACHE_SCALE, CACHE_SCALE)
                drawPath(wordmark, Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = 0x3325D366
                    style = Paint.Style.STROKE
                    strokeWidth = 10f
                    strokeJoin = Paint.Join.ROUND
                    strokeCap = Paint.Cap.ROUND
                })
            }

            val aBmp = Bitmap.createBitmap(192, 192, Bitmap.Config.ARGB_8888)
            Canvas(aBmp).apply {
                val p = Paint(Paint.ANTI_ALIAS_FLAG)
                p.shader = RadialGradient(
                    96f, 96f, 96f,
                    intArrayOf(0x3625D366, 0x160D6E48, 0x00000000),
                    floatArrayOf(0f, 0.52f, 1f),
                    Shader.TileMode.CLAMP,
                )
                drawCircle(96f, 96f, 96f, p)
            }

            val nBmp = Bitmap.createBitmap(48, 48, Bitmap.Config.ARGB_8888)
            Canvas(nBmp).apply {
                val p = Paint(Paint.ANTI_ALIAS_FLAG)
                p.shader = RadialGradient(
                    24f, 24f, 24f,
                    intArrayOf(0xE8FFFFFF.toInt(), 0x7025D366, 0x00000000),
                    floatArrayOf(0f, 0.42f, 1f),
                    Shader.TileMode.CLAMP,
                )
                drawCircle(24f, 24f, 24f, p)
            }

            // Concave 4-point AE starburst diamond.
            val sBmp = Bitmap.createBitmap(64, 64, Bitmap.Config.ARGB_8888)
            Canvas(sBmp).apply {
                val c = 32f
                val r = 28f
                val star = Path().apply {
                    moveTo(c, c - r)
                    quadTo(c, c, c + r, c)
                    quadTo(c, c, c, c + r)
                    quadTo(c, c, c - r, c)
                    quadTo(c, c, c, c - r)
                    close()
                }
                drawPath(star, Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = 0xFFEAFFF2.toInt()
                    style = Paint.Style.FILL
                })
            }

            fun bakePath(path: Path): Bitmap {
                val b = Bitmap.createBitmap(cacheW, cacheH, Bitmap.Config.ARGB_8888)
                Canvas(b).apply {
                    scale(CACHE_SCALE, CACHE_SCALE)
                    drawPath(path, Paint(Paint.ANTI_ALIAS_FLAG).apply {
                        color = Color.WHITE
                        style = Paint.Style.FILL
                    })
                }
                return b
            }
            val lBmps = letters.map { bakePath(it.path) }
            val swBmp = bakePath(openingStroke)

            if (detached) {
                lBmps.forEach { it.recycle() }
                swBmp.recycle()
                wBmp.recycle()
                haloBmp.recycle()
                aBmp.recycle()
                nBmp.recycle()
                sBmp.recycle()
            } else {
                letterBmps = lBmps
                swooshBmp = swBmp
                wordmarkBmp = wBmp
                wordmarkHaloBmp = haloBmp
                auroraBmp = aBmp
                nibGlowBmp = nBmp
                sparkleBmp = sBmp
            }
        }, "ayx-intro-bake").start()
    }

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
        wordmarkBmp?.recycle(); wordmarkBmp = null
        wordmarkHaloBmp?.recycle(); wordmarkHaloBmp = null
        auroraBmp?.recycle(); auroraBmp = null
        nibGlowBmp?.recycle(); nibGlowBmp = null
        sparkleBmp?.recycle(); sparkleBmp = null
        letterBmps?.forEach { it.recycle() }; letterBmps = null
        swooshBmp?.recycle(); swooshBmp = null
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        val now = SystemClock.uptimeMillis()
        if (animStartMs < 0L) animStartMs = now
        val rawElapsed = (now - animStartMs).coerceAtLeast(0L).toInt()
        val elapsed = if (exiting) HOLD_END_MS else rawElapsed.coerceIn(0, HOLD_END_MS)

        val cx = if (centerX > 0f) centerX else width * 0.5f
        val cy = if (centerY > 0f) centerY else height * 0.5f
        val minDim = min(width, height).toFloat().coerceAtLeast(1f)
        val unit = minDim / 1080f

        // Smooth entrance opacity & subtle ease-in during write-on, then locked dead-center at 1.0f scale.
        val introAlpha = easeOutCubic(progress(elapsed, 0, 170))
        val settleT = easeOutCubic(progress(elapsed, 0, LETTERS_DONE_MS))
        val zoom = 0.94f + 0.06f * settleT

        // Atmospheric radial emerald glow pulsing gently behind the centered logo.
        auroraBmp?.let { ab ->
            // Breath keeps moving on raw time so the hold never looks frozen
            // while content finishes composing behind the intro.
            val breath = 0.58f + 0.42f * sin(PI * ((rawElapsed - 80).coerceAtLeast(0) % 1400) / 1400.0).toFloat()
            val rx = bounds.width() * unit * zoom * 0.92f
            val ry = bounds.height() * unit * zoom * 1.45f
            auroraDstRect.set(cx - rx, cy - ry, cx + rx, cy + ry)
            glowPaint.alpha = (255 * introAlpha * breath).toInt().coerceIn(0, 255)
            canvas.drawBitmap(ab, null, auroraDstRect, glowPaint)
        }

        // Subtle emerald pulse shockwave when the final 'X' stroke lands.
        val ringT = progress(elapsed, 640, 400)
        if (ringT > 0f && ringT < 1f) {
            val re = easeOutCubic(ringT)
            val rad = minDim * (0.20f + 0.28f * re)
            ringPaint.strokeWidth = (3.5f * (1f - re)).coerceAtLeast(0.8f) * unit
            ringPaint.alpha = (115 * (1f - re) * (1f - re)).toInt()
            canvas.drawCircle(cx, cy, rad, ringPaint)
        }

        val saved = canvas.save()
        canvas.translate(cx, cy)
        canvas.scale(unit * zoom, unit * zoom)
        canvas.translate(-bounds.centerX(), -bounds.centerY())

        val stageAlpha = (255 * introAlpha).toInt().coerceIn(0, 255)
        if (elapsed < revealEndMs) {
            drawOpeningStroke(canvas, elapsed, introAlpha)
            var done = 0
            while (done < letters.size && progress(elapsed, letters[done].start, letters[done].duration) >= 1f) {
                done++
            }
            if (done > 0) {
                val lb = letterBmps
                bmpPaint.alpha = stageAlpha
                if (lb != null) {
                    for (i in 0 until done) canvas.drawBitmap(lb[i], bmpSrcRect, bmpDstRect, bmpPaint)
                } else {
                    ink.alpha = stageAlpha
                    for (i in 0 until done) canvas.drawPath(letters[i].path, ink)
                }
            }
            for (i in done until letters.size) {
                drawActiveLetter(canvas, i, letters[i], elapsed, introAlpha)
            }
        } else {
            val finishPulse = if (rawElapsed <= HOLD_END_MS) {
                sin(PI * progress(elapsed, revealEndMs, 320)).toFloat().coerceAtLeast(0f)
            } else {
                // Waiting on content: gentle continuing halo pulse instead
                // of a dead static frame (reads as a freeze/stop).
                (0.35f + 0.30f * sin(PI * ((rawElapsed - HOLD_END_MS) % 900) / 900.0).toFloat()).coerceIn(0f, 1f)
            }
            wordmarkHaloBmp?.let { halo ->
                if (finishPulse > 0.02f) {
                    glowPaint.alpha = (190 * finishPulse).toInt().coerceIn(0, 255)
                    canvas.drawBitmap(halo, bmpSrcRect, bmpDstRect, glowPaint)
                }
            }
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
            if (elapsed >= LETTERS_DONE_MS && !lettersDispatched) {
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
            .scaleX(1.03f)
            .scaleY(1.03f)
            .setDuration(220L)
            .setInterpolator(PathInterpolator(0.22f, 1f, 0.36f, 1f))
            .withEndAction {
                visibility = GONE
                post { onFinished(this) }
            }
            .start()
    }

    private fun drawOpeningStroke(canvas: Canvas, elapsed: Int, introAlpha: Float) {
        if (elapsed >= 340) return
        val saved = canvas.save()
        val reveal = easeOutCubic(progress(elapsed, 20, 140))
        canvas.clipRect(90f, 0f, 90f + 205f * reveal, WORDMARK_H)
        val a = (255 * introAlpha * (1f - easeOutCubic(progress(elapsed, 210, 130)))).toInt()
        val sw = swooshBmp
        if (sw != null) {
            bmpPaint.alpha = a
            canvas.drawBitmap(sw, bmpSrcRect, bmpDstRect, bmpPaint)
        } else {
            ink.alpha = a
            canvas.drawPath(openingStroke, ink)
        }
        canvas.restoreToCount(saved)
    }

    private fun drawActiveLetter(canvas: Canvas, letterIdx: Int, letter: Letter, elapsed: Int, introAlpha: Float) {
        val t = progress(elapsed, letter.start, letter.duration)
        if (t <= 0f || t >= 1f) return
        val lift = (1f - t) * (1f - t)
        val e = easeOutCubic(t)
        val saved = canvas.save()
        canvas.translate(14f * lift, -20f * lift)
        canvas.scale(1f + .10f * lift, 1f + .10f * lift, letter.left, 180f)
        val span = letter.right - letter.left + 2f
        val edge = letter.left - 1f + span * e
        val lb = letterBmps?.getOrNull(letterIdx)
        canvas.clipRect(letter.left - 1f, 0f, edge + 24f * (1f - t), WORDMARK_H)
        if (lb != null) {
            bmpPaint.alpha = (102 * introAlpha * (1f - lift)).toInt()
            canvas.drawBitmap(lb, bmpSrcRect, bmpDstRect, bmpPaint)
        } else {
            ink.alpha = (102 * introAlpha * (1f - lift)).toInt()
            canvas.drawPath(letter.path, ink)
        }
        canvas.clipRect(letter.left - 1f, 0f, edge, WORDMARK_H)
        if (lb != null) {
            bmpPaint.alpha = (255 * introAlpha * (1f - lift)).toInt()
            canvas.drawBitmap(lb, bmpSrcRect, bmpDstRect, bmpPaint)
        } else {
            ink.alpha = (255 * introAlpha * (1f - lift)).toInt()
            canvas.drawPath(letter.path, ink)
        }
        canvas.restoreToCount(saved)

        nibGlowBmp?.let { nb ->
            val r = 22f * (0.65f + 0.35f * sin(PI * t).toFloat())
            sparkleDstRect.set(edge - r, 176f - r, edge + r, 176f + r)
            glowPaint.alpha = (175 * sin(PI * t)).toInt().coerceIn(0, 255)
            canvas.drawBitmap(nb, null, sparkleDstRect, glowPaint)
        }
    }

    private fun drawSparkle(canvas: Canvas, sparkle: Sparkle, elapsed: Int) {
        val t = progress(elapsed, sparkle.start, sparkle.duration)
        if (t <= 0f || t >= 1f) return
        val pulse = sin(PI * t).toFloat()
        val r = sparkle.radius * (0.4f + 0.6f * easeOutCubic(pulse))
        val sb = sparkleBmp
        if (sb != null) {
            val saved = canvas.save()
            canvas.rotate(sparkle.rotDeg * (t - 0.5f), sparkle.x, sparkle.y)
            sparkleDstRect.set(sparkle.x - r, sparkle.y - r, sparkle.x + r, sparkle.y + r)
            glowPaint.alpha = (235 * pulse).toInt().coerceIn(0, 255)
            canvas.drawBitmap(sb, null, sparkleDstRect, glowPaint)
            canvas.restoreToCount(saved)
        } else {
            ink.alpha = (220 * pulse).toInt()
            ink.strokeWidth = 2.4f
            canvas.drawLine(sparkle.x - r, sparkle.y, sparkle.x + r, sparkle.y, ink)
            canvas.drawLine(sparkle.x, sparkle.y - r, sparkle.x, sparkle.y + r, ink)
        }
    }

    private fun progress(time: Int, start: Int, duration: Int) =
        ((time - start).toFloat() / duration).coerceIn(0f, 1f)

    private fun easeOutCubic(t: Float): Float {
        val inv = 1f - t
        return 1f - inv * inv * inv
    }

    private fun easeOutExpo(t: Float): Float =
        if (t >= 1f) 1f else 1f - 2f.pow(-7f * t)

    private data class Letter(val path: Path, val left: Float, val right: Float, val start: Int, val duration: Int)
    private data class Sparkle(val x: Float, val y: Float, val radius: Float, val start: Int, val duration: Int, val rotDeg: Float)
}
