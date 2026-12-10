package ayx.whatsapp

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.graphics.Shader
import android.view.View
import androidx.core.graphics.PathParser
import kotlin.math.PI
import kotlin.math.min
import kotlin.math.sin

/** Draws the brush lettering, sparkles and final zoom on the native canvas. */
internal class WhatsAyxIntroView(
    context: Context,
    private val onFinished: (View) -> Unit,
) : View(context) {
    private val ink = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.WHITE }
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
    private val viewOrigin = IntArray(2)
    private val rootOrigin = IntArray(2)
    private val sweepMatrix = Matrix()
    private val sweep = LinearGradient(
        -58f, 0f, 58f, -30f,
        intArrayOf(Color.TRANSPARENT, 0x704e5671, 0xbaffffff.toInt(), Color.TRANSPARENT),
        floatArrayOf(0f, .40f, .64f, 1f),
        Shader.TileMode.CLAMP,
    )
    private val sheen = Paint(Paint.ANTI_ALIAS_FLAG).apply { shader = sweep }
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
    private var firstDrawMs = -1L
    private var finished = false
    private var contentIsReady = false
    private var fadeStart = -1L

    fun contentReady() {
        if (!contentIsReady) {
            contentIsReady = true
            postInvalidateOnAnimation()
        }
    }

    init {
        setBackgroundColor(resources.getColor(R.color.ic_launcher_background, context.theme))
        importantForAccessibility = IMPORTANT_FOR_ACCESSIBILITY_NO
    }

    private fun outline(resource: Int): Path =
        requireNotNull(PathParser.createPathFromPathData(resources.getString(resource)))

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        val now = drawingTime
        if (firstDrawMs < 0) firstDrawMs = now
        val age = now - firstDrawMs
        if (contentIsReady && age >= 1850 && fadeStart < 0) fadeStart = now
        val elapsed = if (fadeStart >= 0) 1850 + (now - fadeStart).coerceAtMost(150).toInt()
                      else age.coerceAtMost(1850).toInt()
        val unit = min(width, height) / 1080f
        val zoomTime = progress(elapsed, 850, 1150)
        // Quintic easing starts and lands with zero velocity and acceleration.
        val zoom = 1f + .2f * zoomTime * zoomTime * zoomTime * (10f + zoomTime * (6f * zoomTime - 15f))
        val windowRoot = rootView
        windowRoot.getLocationInWindow(rootOrigin)
        getLocationInWindow(viewOrigin)
        val saved = canvas.save()
        canvas.translate(
            windowRoot.width * .5f + rootOrigin[0] - viewOrigin[0],
            windowRoot.height * .5f + rootOrigin[1] - viewOrigin[1],
        )
        canvas.scale(unit * zoom, unit * zoom)
        canvas.translate(-bounds.centerX(), -bounds.centerY())

        if (elapsed < revealEndMs) {
            drawOpeningStroke(canvas, elapsed)
            for (letter in letters) drawLetter(canvas, letter, elapsed)
        } else {
            ink.alpha = 255
            alpha = 1f - ease(progress(elapsed, 1850, 150))
            canvas.drawPath(wordmark, ink)
            val reflection = progress(elapsed, 950, 665)
            if (reflection > 0f && reflection < 1f) {
                val x = bounds.left - 120f + (bounds.width() + 240f) * ease(reflection)
                sweepMatrix.setTranslate(x, bounds.centerY())
                sweep.setLocalMatrix(sweepMatrix)
                canvas.drawPath(wordmark, sheen)
            }
        }
        for (sparkle in sparkles) drawSparkle(canvas, sparkle, elapsed)
        canvas.restoreToCount(saved)

        if (elapsed < 2000) {
            if (elapsed < 1850 || contentIsReady) postInvalidateOnAnimation()
        } else if (!finished) {
            finished = true
            post { onFinished(this) }
        }
    }

    private fun drawOpeningStroke(canvas: Canvas, elapsed: Int) {
        if (elapsed >= 455) return
        val saved = canvas.save()
        val reveal = ease(progress(elapsed, 0, 178))
        canvas.clipRect(90f, 0f, 90f + 205f * reveal, 352f)
        ink.alpha = (255 * (1f - ease(progress(elapsed, 330, 125)))).toInt()
        canvas.drawPath(openingStroke, ink)
        canvas.restoreToCount(saved)
    }

    private fun drawLetter(canvas: Canvas, letter: Letter, elapsed: Int) {
        val t = progress(elapsed, letter.start, letter.duration)
        if (t == 0f) return
        if (t == 1f) {
            ink.alpha = 255
            canvas.drawPath(letter.path, ink)
            return
        }
        // Each new cluster comes in slightly high and settles as the brush passes.
        val lift = (1f - t) * (1f - t)
        val saved = canvas.save()
        canvas.translate(17f * lift, -26f * lift)
        canvas.scale(1f + .12f * lift, 1f + .12f * lift, letter.left, 180f)
        val span = letter.right - letter.left + 2f
        val edge = letter.left - 1f + span * ease(t)
        // The faint leading edge in the footage precedes the solid white ink.
        canvas.clipRect(letter.left - 1f, 0f, edge + 28f * (1f - t), 352f)
        ink.alpha = (102 * (1f - lift)).toInt()
        canvas.drawPath(letter.path, ink)
        canvas.clipRect(letter.left - 1f, 0f, edge, 352f)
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
