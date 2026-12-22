package ayx.whatsapp

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.PorterDuff
import android.graphics.PorterDuffColorFilter
import android.graphics.RadialGradient
import android.graphics.RectF
import android.graphics.Shader
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin

/**
 * WhatsApp-grade original animated character sticker packs ("Mochi" bird mascot &
 * "Paws" pink kitty mascot) rendered on Canvas with bold cel ink outlines, soft
 * gradients, expressive animations, and uniform pure-white die-cut sticker halos.
 */
data class MascotStickerSpec(
    val id: String,
    val packId: String, // "mochi" or "paws"
    val label: String,
)

object AyxMascotCatalog {
    val mochi: List<MascotStickerSpec> = listOf(
        MascotStickerSpec("mochi_party", "mochi", "Party"),
        MascotStickerSpec("mochi_laugh", "mochi", "Haha"),
        MascotStickerSpec("mochi_love", "mochi", "Love"),
        MascotStickerSpec("mochi_cool", "mochi", "Cool"),
        MascotStickerSpec("mochi_shy", "mochi", "Shy"),
        MascotStickerSpec("mochi_sip", "mochi", "Tea"),
        MascotStickerSpec("mochi_hype", "mochi", "Hype"),
        MascotStickerSpec("mochi_cry", "mochi", "Sob"),
        MascotStickerSpec("mochi_sleep", "mochi", "Sleepy"),
        MascotStickerSpec("mochi_shock", "mochi", "OMG"),
        MascotStickerSpec("mochi_ok", "mochi", "GG"),
        MascotStickerSpec("mochi_angry", "mochi", "Grump"),
    )

    val paws: List<MascotStickerSpec> = listOf(
        MascotStickerSpec("paws_party", "paws", "Peek"),
        MascotStickerSpec("paws_love", "paws", "Heart"),
        MascotStickerSpec("paws_wink", "paws", "Wink"),
        MascotStickerSpec("paws_coffee", "paws", "Latte"),
        MascotStickerSpec("paws_music", "paws", "Vibe"),
        MascotStickerSpec("paws_cry", "paws", "Plz"),
        MascotStickerSpec("paws_mad", "paws", "Hmph"),
        MascotStickerSpec("paws_gn", "paws", "Night"),
    )

    val all: List<MascotStickerSpec> = mochi + paws
    fun byId(id: String): MascotStickerSpec? = all.firstOrNull { it.id == id }
}

internal fun renderMascotStickerWebP(spec: MascotStickerSpec): ByteArray? =
    renderAnimatedCanvasWebP(frameCount = 10, delayMs = 85, sizePx = 512) { canvas, dim, t ->
        drawDieCutSticker(canvas, dim) { fg, s ->
            if (spec.packId == "mochi") drawMochiSticker(fg, s, spec.id, t)
            else drawPawsSticker(fg, s, spec.id, t)
        }
    }

// ---------------------------------------------------------------------------
// Two-Pass WhatsApp Die-Cut White Sticker Halo + Drop Shadow Compositor
// ---------------------------------------------------------------------------

private fun drawDieCutSticker(
    target: Canvas,
    sizePx: Int,
    drawArt: (Canvas, Float) -> Unit,
) {
    val fg = Bitmap.createBitmap(sizePx, sizePx, Bitmap.Config.ARGB_8888)
    drawArt(Canvas(fg), sizePx.toFloat())

    val haloR = sizePx * 0.024f
    val shadowPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        colorFilter = PorterDuffColorFilter(Color.argb(46, 0, 0, 0), PorterDuff.Mode.SRC_IN)
    }
    target.drawBitmap(fg, 0f, haloR * 0.45f, shadowPaint)

    val whitePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        colorFilter = PorterDuffColorFilter(Color.WHITE, PorterDuff.Mode.SRC_IN)
    }
    for (ring in listOf(0.55f, 1.0f)) {
        val rr = haloR * ring
        for (k in 0 until 16) {
            val ang = (k * 2.0 * PI / 16.0).toFloat()
            target.drawBitmap(fg, cos(ang) * rr, sin(ang) * rr, whitePaint)
        }
    }
    target.drawBitmap(fg, 0f, 0f, null)
    fg.recycle()
}

// ---------------------------------------------------------------------------
// Shared Vector Painting Utilities
// ---------------------------------------------------------------------------

private fun inkPaint(w: Float, color: Int = 0xFF1D1A26.toInt()) = Paint(Paint.ANTI_ALIAS_FLAG).apply {
    style = Paint.Style.STROKE
    strokeWidth = w
    strokeCap = Paint.Cap.ROUND
    strokeJoin = Paint.Join.ROUND
    this.color = color
}

private fun fillPaint(color: Int = Color.WHITE) = Paint(Paint.ANTI_ALIAS_FLAG).apply {
    style = Paint.Style.FILL
    this.color = color
}

private fun drawHeart(c: Canvas, cx: Float, cy: Float, r: Float, fillColor: Int, inkW: Float, rotDeg: Float = 0f) {
    c.save()
    c.translate(cx, cy)
    c.rotate(rotDeg)
    val path = Path().apply {
        moveTo(0f, r * 0.85f)
        cubicTo(-r * 1.25f, r * 0.1f, -r * 1.15f, -r * 0.85f, 0f, -r * 0.25f)
        cubicTo(r * 1.15f, -r * 0.85f, r * 1.25f, r * 0.1f, 0f, r * 0.85f)
        close()
    }
    val grad = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        shader = LinearGradient(0f, -r * 0.7f, 0f, r * 0.85f, fillColor, darken(fillColor, 0.78f), Shader.TileMode.CLAMP)
    }
    c.drawPath(path, grad)
    c.drawPath(path, inkPaint(inkW))
    // glossy highlight
    c.drawOval(RectF(-r * 0.56f, -r * 0.44f, -r * 0.22f, -r * 0.20f), fillPaint(Color.argb(145, 255, 255, 255)))
    c.restore()
}

private fun drawStarSparkle(c: Canvas, cx: Float, cy: Float, r: Float, color: Int, inkW: Float = 0f, rotDeg: Float = 0f) {
    c.save()
    c.translate(cx, cy)
    c.rotate(rotDeg)
    val p = Path().apply {
        moveTo(0f, -r)
        quadTo(0f, 0f, r, 0f)
        quadTo(0f, 0f, 0f, r)
        quadTo(0f, 0f, -r, 0f)
        quadTo(0f, 0f, 0f, -r)
        close()
    }
    c.drawPath(p, fillPaint(color))
    if (inkW > 0f) c.drawPath(p, inkPaint(inkW))
    c.restore()
}

private fun drawPartyHat(c: Canvas, cx: Float, baseY: Float, s: Float, rotDeg: Float = -10f, stripeColor: Int = 0xFF3FA9F5.toInt(), accentColor: Int = 0xFFFF6B6B.toInt()) {
    val w = s * 0.18f
    val h = s * 0.21f
    val ink = s * 0.013f
    c.save()
    c.translate(cx, baseY)
    c.rotate(rotDeg)
    val cone = Path().apply {
        moveTo(-w * 0.5f, 0f)
        lineTo(0f, -h)
        lineTo(w * 0.5f, 0f)
        quadTo(0f, h * 0.11f, -w * 0.5f, 0f)
        close()
    }
    c.save()
    c.clipPath(cone)
    c.drawRect(-w, -h * 1.1f, w, h * 0.2f, fillPaint(stripeColor))
    c.drawCircle(-w * 0.14f, -h * 0.35f, s * 0.022f, fillPaint(0xFFFFD166.toInt()))
    c.drawCircle(w * 0.16f, -h * 0.25f, s * 0.018f, fillPaint(accentColor))
    c.drawCircle(0f, -h * 0.62f, s * 0.017f, fillPaint(Color.WHITE))
    c.restore()
    c.drawPath(cone, inkPaint(ink))
    // Pom-pom
    c.drawCircle(0f, -h, s * 0.032f, fillPaint(accentColor))
    c.drawCircle(0f, -h, s * 0.032f, inkPaint(ink * 0.85f))
    c.restore()
}

private fun darken(argb: Int, factor: Float): Int {
    val a = (argb ushr 24) and 0xFF
    val r = (((argb ushr 16) and 0xFF) * factor).toInt().coerceIn(0, 255)
    val g = (((argb ushr 8) and 0xFF) * factor).toInt().coerceIn(0, 255)
    val b = ((argb and 0xFF) * factor).toInt().coerceIn(0, 255)
    return (a shl 24) or (r shl 16) or (g shl 8) or b
}

// ---------------------------------------------------------------------------
// PACK 1: MOCHI (Chubby White/Cream Cloud Bird — Cuppy Style)
// ---------------------------------------------------------------------------

private fun drawMochiSticker(c: Canvas, s: Float, id: String, t: Float) {
    val rad = (t * 2f * PI).toFloat()
    val sin1 = sin(rad)
    val sin2 = sin(rad * 2f)
    val cos1 = cos(rad)
    val ink = s * 0.016f

    val bodyBounceY = when (id) {
        "mochi_party", "mochi_hype", "mochi_laugh" -> -abs(sin1) * s * 0.042f
        "mochi_sleep" -> sin1 * s * 0.014f
        "mochi_angry", "mochi_shock" -> sin2 * s * 0.014f
        else -> -((sin1 + 1f) * 0.5f) * s * 0.022f
    }
    val stretchX = when (id) {
        "mochi_party", "mochi_laugh", "mochi_hype" -> 1f + cos(rad * 2f) * 0.045f
        "mochi_sleep" -> 1f + sin1 * 0.03f
        else -> 1f + cos1 * 0.02f
    }
    val stretchY = 2f - stretchX
    val tiltDeg = when (id) {
        "mochi_party" -> sin1 * 7f
        "mochi_shy" -> -5f + sin1 * 3f
        "mochi_ok", "mochi_cool" -> sin1 * 3.5f
        "mochi_cry" -> sin1 * 4f
        else -> 0f
    }

    // Back aura for Hype
    if (id == "mochi_hype") {
        val flameScale = 0.96f + 0.08f * sin2
        c.save()
        c.translate(s * 0.5f, s * 0.56f)
        c.scale(flameScale, flameScale)
        val fp = Path().apply {
            moveTo(-s * 0.30f, s * 0.20f)
            cubicTo(-s * 0.42f, 0f, -s * 0.34f, -s * 0.30f, -s * 0.14f, -s * 0.36f)
            cubicTo(-s * 0.05f, -s * 0.48f, s * 0.08f, -s * 0.45f, s * 0.16f, -s * 0.34f)
            cubicTo(s * 0.36f, -s * 0.28f, s * 0.42f, s * 0.02f, s * 0.30f, s * 0.20f)
            close()
        }
        val fGrad = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = LinearGradient(0f, -s * 0.46f, 0f, s * 0.22f, 0xFFFFEA00.toInt(), 0xFFFF5722.toInt(), Shader.TileMode.CLAMP)
        }
        c.drawPath(fp, fGrad)
        c.drawPath(fp, inkPaint(ink * 0.85f))
        c.restore()
    }

    c.save()
    c.translate(s * 0.5f, s * 0.58f + bodyBounceY)
    c.rotate(tiltDeg)
    c.scale(stretchX, stretchY)

    // Top fluffy feather tuft
    val tuftPath = Path().apply {
        moveTo(-s * 0.04f, -s * 0.26f)
        cubicTo(-s * 0.09f, -s * 0.38f, s * 0.02f, -s * 0.40f, s * 0.02f, -s * 0.27f)
        cubicTo(s * 0.06f, -s * 0.36f, s * 0.12f, -s * 0.32f, s * 0.05f, -s * 0.25f)
        close()
    }
    c.drawPath(tuftPath, fillPaint(0xFFF4F7FC.toInt()))
    c.drawPath(tuftPath, inkPaint(ink * 0.85f))

    // Cute orange webbed feet peeking at bottom
    val footC = 0xFFFF9F1C.toInt()
    val footWave = if (id == "mochi_party" || id == "mochi_hype") sin2 * s * 0.02f else 0f
    for (side in listOf(-1f, 1f)) {
        val fx = side * s * 0.12f
        val fy = s * 0.26f + (if (side < 0) footWave else -footWave)
        c.drawOval(RectF(fx - s * 0.055f, fy - s * 0.026f, fx + s * 0.055f, fy + s * 0.028f), fillPaint(footC))
        c.drawOval(RectF(fx - s * 0.055f, fy - s * 0.026f, fx + s * 0.055f, fy + s * 0.028f), inkPaint(ink * 0.85f))
    }

    // Chubby egg/cloud body
    val bodyW = s * 0.26f
    val bodyTop = -s * 0.28f
    val bodyBot = s * 0.27f
    val bodyPath = Path().apply {
        moveTo(0f, bodyTop)
        cubicTo(bodyW * 0.85f, bodyTop, bodyW * 1.12f, -s * 0.04f, bodyW * 1.02f, s * 0.14f)
        cubicTo(bodyW * 0.94f, bodyBot, -bodyW * 0.94f, bodyBot, -bodyW * 1.02f, s * 0.14f)
        cubicTo(-bodyW * 1.12f, -s * 0.04f, -bodyW * 0.85f, bodyTop, 0f, bodyTop)
        close()
    }
    val bodyShader = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        shader = RadialGradient(
            -s * 0.06f, -s * 0.10f, s * 0.36f,
            intArrayOf(Color.WHITE, 0xFFF7F9FD.toInt(), 0xFFDCE4F2.toInt()),
            floatArrayOf(0f, 0.70f, 1f),
            Shader.TileMode.CLAMP,
        )
    }
    c.drawPath(bodyPath, bodyShader)
    c.drawPath(bodyPath, inkPaint(ink))

    // Belly highlight patch
    c.drawOval(RectF(-s * 0.15f, -s * 0.02f, s * 0.15f, s * 0.21f), fillPaint(Color.argb(120, 255, 255, 255)))

    // Wings (expression-specific!)
    val wingPaint = fillPaint(0xFFF3F6FB.toInt())
    fun drawWing(side: Float, angle: Float, xOff: Float = 0f, yOff: Float = 0f) {
        c.save()
        c.translate(side * bodyW * 0.92f + xOff, s * 0.02f + yOff)
        c.rotate(angle)
        val wp = RectF(-s * 0.055f, -s * 0.03f, s * 0.055f, s * 0.14f)
        c.drawOval(wp, wingPaint)
        c.drawOval(wp, inkPaint(ink * 0.9f))
        c.restore()
    }
    when (id) {
        "mochi_party", "mochi_hype" -> {
            val flap = 42f + 22f * sin(rad * 2f)
            drawWing(-1f, 125f - flap, yOff = -s * 0.04f)
            drawWing(1f, -125f + flap, yOff = -s * 0.04f)
        }
        "mochi_shy" -> {
            // Wings up covering cheeks
            drawWing(-1f, -138f, xOff = s * 0.09f, yOff = -s * 0.08f)
            drawWing(1f, 138f, xOff = -s * 0.09f, yOff = -s * 0.08f)
        }
        "mochi_love" -> {
            drawWing(-1f, -46f, xOff = s * 0.06f, yOff = s * 0.03f)
            drawWing(1f, 46f, xOff = -s * 0.06f, yOff = s * 0.03f)
        }
        "mochi_ok" -> {
            drawWing(-1f, 18f)
            drawWing(1f, -130f + 12f * sin1, xOff = s * 0.02f, yOff = -s * 0.04f)
        }
        else -> {
            drawWing(-1f, 16f + 6f * sin1)
            drawWing(1f, -16f - 6f * sin1)
        }
    }

    // Cheeks
    val blushColor = when (id) {
        "mochi_shy", "mochi_love" -> Color.argb(190, 255, 115, 148)
        "mochi_angry" -> Color.argb(185, 255, 82, 82)
        else -> Color.argb(145, 255, 138, 165)
    }
    val blushR = s * 0.044f
    c.drawOval(RectF(-s * 0.165f - blushR, -s * 0.045f, -s * 0.165f + blushR, s * 0.012f), fillPaint(blushColor))
    c.drawOval(RectF(s * 0.165f - blushR, -s * 0.045f, s * 0.165f + blushR, s * 0.012f), fillPaint(blushColor))

    // Eyes & Eyebrows
    val eyeY = -s * 0.088f
    val eyeSpread = s * 0.105f
    val eyeFill = fillPaint(0xFF1D1A26.toInt())
    val shineFill = fillPaint(Color.WHITE)

    when (id) {
        "mochi_laugh" -> {
            for (side in listOf(-1f, 1f)) {
                val ex = side * eyeSpread
                val arc = Path().apply {
                    moveTo(ex - s * 0.04f, eyeY + s * 0.015f)
                    quadTo(ex, eyeY - s * 0.036f, ex + s * 0.04f, eyeY + s * 0.015f)
                }
                c.drawPath(arc, inkPaint(ink * 0.9f))
            }
            // Flying cyan laugh tears
            val tearDrop = abs(sin1) * s * 0.06f
            for (side in listOf(-1f, 1f)) {
                val tx = side * (eyeSpread + s * 0.085f + tearDrop)
                val ty = eyeY - s * 0.01f - sin1 * s * 0.02f
                c.drawCircle(tx, ty, s * 0.026f, fillPaint(0xFF38BDF8.toInt()))
                c.drawCircle(tx, ty, s * 0.026f, inkPaint(ink * 0.65f))
            }
        }
        "mochi_cry" -> {
            for (side in listOf(-1f, 1f)) {
                val ex = side * eyeSpread
                // waterfall streams
                val wy = eyeY + s * 0.02f
                val waveH = s * 0.18f + sin2 * s * 0.015f
                val stream = RectF(ex - s * 0.026f, wy, ex + s * 0.026f, wy + waveH)
                c.drawRoundRect(stream, s * 0.02f, s * 0.02f, fillPaint(0xFF60CFFF.toInt()))
                c.drawRoundRect(stream, s * 0.02f, s * 0.02f, inkPaint(ink * 0.6f))
                // squeezed shut X-shaped eyes
                val p = Path().apply {
                    moveTo(ex - s * 0.034f, eyeY - s * 0.025f)
                    lineTo(ex + side * s * 0.028f, eyeY)
                    lineTo(ex - s * 0.034f, eyeY + s * 0.025f)
                }
                c.drawPath(p, inkPaint(ink * 0.9f))
            }
        }
        "mochi_sleep" -> {
            for (side in listOf(-1f, 1f)) {
                val ex = side * eyeSpread
                val arc = Path().apply {
                    moveTo(ex - s * 0.04f, eyeY)
                    quadTo(ex, eyeY + s * 0.035f, ex + s * 0.04f, eyeY)
                }
                c.drawPath(arc, inkPaint(ink * 0.9f))
            }
        }
        "mochi_love" -> {
            val hs = s * 0.042f * (0.95f + 0.14f * abs(sin1))
            drawHeart(c, -eyeSpread, eyeY, hs, 0xFFFF3B6B.toInt(), ink * 0.55f, -8f)
            drawHeart(c, eyeSpread, eyeY, hs, 0xFFFF3B6B.toInt(), ink * 0.55f, 8f)
        }
        "mochi_shock" -> {
            for (side in listOf(-1f, 1f)) {
                val ex = side * eyeSpread
                c.drawCircle(ex, eyeY, s * 0.056f, fillPaint(Color.WHITE))
                c.drawCircle(ex, eyeY, s * 0.056f, inkPaint(ink * 0.85f))
                c.drawCircle(ex, eyeY, s * 0.020f, eyeFill)
            }
        }
        "mochi_ok" -> {
            // Left open shiny eye, right happy wink
            c.drawCircle(-eyeSpread, eyeY, s * 0.040f, eyeFill)
            c.drawCircle(-eyeSpread - s * 0.012f, eyeY - s * 0.014f, s * 0.014f, shineFill)
            val arc = Path().apply {
                moveTo(eyeSpread - s * 0.042f, eyeY + s * 0.012f)
                quadTo(eyeSpread, eyeY - s * 0.034f, eyeSpread + s * 0.042f, eyeY + s * 0.012f)
            }
            c.drawPath(arc, inkPaint(ink * 0.9f))
        }
        else -> {
            val blinkScaleY = if (id == "mochi_shy" && t > 0.72f) 0.25f else 1f
            for (side in listOf(-1f, 1f)) {
                val ex = side * eyeSpread
                c.save()
                c.translate(ex, eyeY)
                c.scale(1f, blinkScaleY)
                val r = if (id == "mochi_shy") s * 0.034f else s * 0.042f
                c.drawCircle(0f, 0f, r, eyeFill)
                c.drawCircle(-r * 0.28f, -r * 0.30f, r * 0.34f, shineFill)
                c.drawCircle(r * 0.30f, r * 0.25f, r * 0.16f, shineFill)
                c.restore()
                if (id == "mochi_angry") {
                    val brow = Path().apply {
                        moveTo(ex - side * s * 0.048f, eyeY - s * 0.068f)
                        lineTo(ex + side * s * 0.035f, eyeY - s * 0.034f)
                    }
                    c.drawPath(brow, inkPaint(ink * 0.95f))
                }
            }
        }
    }

    // Cool dark sunglasses overlay
    if (id == "mochi_cool") {
        val dropY = (sin1 * 0.5f + 0.5f) * s * 0.012f
        c.save()
        c.translate(0f, eyeY + dropY)
        val glassP = fillPaint(0xFF15171F.toInt())
        val frameP = inkPaint(ink * 0.8f, 0xFF0A0B0F.toInt())
        c.drawLine(-s * 0.035f, -s * 0.01f, s * 0.035f, -s * 0.01f, inkPaint(ink))
        for (side in listOf(-1f, 1f)) {
            val lr = RectF(side * eyeSpread - s * 0.072f, -s * 0.036f, side * eyeSpread + s * 0.072f, s * 0.044f)
            c.drawRoundRect(lr, s * 0.022f, s * 0.022f, glassP)
            c.drawRoundRect(lr, s * 0.022f, s * 0.022f, frameP)
            c.drawLine(lr.left + s * 0.02f, lr.bottom - s * 0.016f, lr.centerX() + s * 0.01f, lr.top + s * 0.014f, inkPaint(ink * 0.55f, Color.argb(180, 255, 255, 255)))
        }
        c.restore()
    }

    // Orange Beak
    val beakGrad = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        shader = LinearGradient(0f, -s * 0.04f, 0f, s * 0.08f, 0xFFFFB703.toInt(), 0xFFFB8500.toInt(), Shader.TileMode.CLAMP)
    }
    if (id == "mochi_laugh" || id == "mochi_party" || id == "mochi_hype" || id == "mochi_cry") {
        // Wide open happy/singing beak
        val openScale = if (id == "mochi_party" || id == "mochi_hype") 0.85f + 0.25f * abs(sin1) else 1f
        val bh = s * 0.068f * openScale
        val mouthRect = RectF(-s * 0.062f, -s * 0.026f, s * 0.062f, -s * 0.026f + bh * 1.45f)
        c.drawOval(mouthRect, fillPaint(0xFF6B1626.toInt()))
        c.drawOval(RectF(-s * 0.036f, mouthRect.centerY(), s * 0.036f, mouthRect.bottom - s * 0.008f), fillPaint(0xFFFF758F.toInt()))
        c.drawOval(mouthRect, inkPaint(ink * 0.85f))
        val topBeak = Path().apply {
            moveTo(-s * 0.068f, -s * 0.022f)
            quadTo(0f, -s * 0.072f, s * 0.068f, -s * 0.022f)
            quadTo(0f, -s * 0.008f, -s * 0.068f, -s * 0.022f)
            close()
        }
        c.drawPath(topBeak, beakGrad)
        c.drawPath(topBeak, inkPaint(ink * 0.85f))
    } else if (id == "mochi_shock") {
        val b = RectF(-s * 0.036f, -s * 0.034f, s * 0.036f, s * 0.040f)
        c.drawOval(b, fillPaint(0xFF751D2B.toInt()))
        c.drawOval(b, inkPaint(ink * 0.9f))
    } else {
        val beakPath = Path().apply {
            moveTo(-s * 0.056f, -s * 0.028f)
            quadTo(0f, -s * 0.064f, s * 0.056f, -s * 0.028f)
            quadTo(0f, s * 0.034f, -s * 0.056f, -s * 0.028f)
            close()
        }
        c.drawPath(beakPath, beakGrad)
        c.drawPath(beakPath, inkPaint(ink * 0.85f))
    }

    // Foreground Character Props attached to body
    when (id) {
        "mochi_party" -> drawPartyHat(c, -s * 0.04f, -s * 0.25f, s, rotDeg = -14f)
        "mochi_love" -> {
            val pulse = 1f + 0.14f * ((sin(rad * 2f) + 1f) * 0.5f)
            drawHeart(c, 0f, s * 0.11f, s * 0.11f * pulse, 0xFFFF2E63.toInt(), ink * 0.8f)
        }
        "mochi_sip" -> {
            // Cozy matcha/boba mug
            val mr = RectF(-s * 0.09f, s * 0.05f, s * 0.09f, s * 0.23f)
            c.drawArc(RectF(mr.right - s * 0.02f, mr.top + s * 0.03f, mr.right + s * 0.055f, mr.bottom - s * 0.04f), -90f, 180f, false, inkPaint(ink * 0.95f, 0xFF34D399.toInt()))
            c.drawRoundRect(mr, s * 0.03f, s * 0.03f, fillPaint(0xFF10B981.toInt()))
            c.drawRoundRect(mr, s * 0.03f, s * 0.03f, inkPaint(ink * 0.85f))
            c.drawOval(RectF(mr.left + s * 0.01f, mr.top - s * 0.015f, mr.right - s * 0.01f, mr.top + s * 0.025f), fillPaint(0xFFFEF3C7.toInt()))
        }
        "mochi_sleep" -> {
            // Pastel nightcap
            val cap = Path().apply {
                moveTo(-s * 0.20f, -s * 0.20f)
                cubicTo(-s * 0.10f, -s * 0.36f, s * 0.24f, -s * 0.34f, s * 0.28f, -s * 0.12f)
                quadTo(s * 0.14f, -s * 0.20f, -s * 0.20f, -s * 0.20f)
                close()
            }
            c.drawPath(cap, fillPaint(0xFF6366F1.toInt()))
            c.drawPath(cap, inkPaint(ink * 0.85f))
            c.drawCircle(s * 0.28f, -s * 0.10f, s * 0.035f, fillPaint(Color.WHITE))
            c.drawCircle(s * 0.28f, -s * 0.10f, s * 0.035f, inkPaint(ink * 0.8f))
        }
    }

    c.restore() // end body transform

    // Floating Outer Ambient Particles / Confetti / Steam / Zzz / Sparkles
    when (id) {
        "mochi_party" -> {
            val cols = intArrayOf(0xFFFF6B6B.toInt(), 0xFFFFD166.toInt(), 0xFF06D6A0.toInt(), 0xFF38BDF8.toInt())
            for (k in 0 until 6) {
                val a = (k * PI / 3.0 + rad * 0.5).toFloat()
                val dist = s * (0.33f + 0.04f * sin(rad + k))
                drawStarSparkle(c, s * 0.5f + cos(a) * dist, s * 0.45f + sin(a) * dist * 0.85f, s * 0.030f, cols[k % cols.size], ink * 0.35f, rotDeg = k * 30f + t * 90f)
            }
        }
        "mochi_love" -> {
            for (k in 0 until 3) {
                val ph = (t + k * 0.33f) % 1f
                val hx = s * (0.24f + k * 0.26f) + sin(ph * 6.28f) * s * 0.03f
                val hy = s * (0.36f - ph * 0.20f)
                drawHeart(c, hx, hy, s * 0.032f, 0xFFFF5C8A.toInt(), ink * 0.45f, sin(ph * 6f) * 14f)
            }
        }
        "mochi_sip" -> {
            // Animated curling steam above cup
            for (k in 0 until 2) {
                val ph = (t + k * 0.5f) % 1f
                val sx = s * (0.46f + k * 0.08f) + sin(ph * 6.28f) * s * 0.018f
                val sy = s * (0.58f - ph * 0.14f)
                val alpha = ((1f - ph) * 200f).toInt().coerceIn(20, 200)
                c.drawCircle(sx, sy, s * (0.018f + ph * 0.014f), fillPaint(Color.argb(alpha, 255, 255, 255)))
            }
        }
        "mochi_sleep" -> {
            val zp = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = 0xFF93C5FD.toInt()
                textSize = s * 0.075f
                isFakeBoldText = true
            }
            for (k in 0 until 2) {
                val ph = (t + k * 0.5f) % 1f
                zp.alpha = ((1f - ph) * 255f).toInt().coerceIn(30, 255)
                c.drawText(if (k == 0) "Z" else "z", s * (0.72f + k * 0.07f), s * (0.35f - ph * 0.12f), zp)
            }
        }
        "mochi_cool", "mochi_ok", "mochi_shock" -> {
            val pulse = 0.7f + 0.5f * abs(sin1)
            drawStarSparkle(c, s * 0.22f, s * 0.26f, s * 0.044f * pulse, 0xFFFFD166.toInt(), ink * 0.4f, rotDeg = t * 45f)
            drawStarSparkle(c, s * 0.79f, s * 0.29f, s * 0.036f * (1.4f - pulse * 0.4f), 0xFF38BDF8.toInt(), ink * 0.4f, rotDeg = -t * 45f)
        }
        "mochi_angry" -> {
            val puff = 0.8f + 0.35f * abs(sin2)
            c.drawCircle(s * 0.75f, s * 0.27f, s * 0.034f * puff, fillPaint(0xFFFF6B6B.toInt()))
            c.drawCircle(s * 0.75f, s * 0.27f, s * 0.034f * puff, inkPaint(ink * 0.5f))
        }
    }
}

// ---------------------------------------------------------------------------
// PACK 2: PAWS (Pastel Pink Chubby Kitty — Official WhatsApp Style)
// ---------------------------------------------------------------------------

private fun drawPawsSticker(c: Canvas, s: Float, id: String, t: Float) {
    val rad = (t * 2f * PI).toFloat()
    val sin1 = sin(rad)
    val sin2 = sin(rad * 2f)
    val cos1 = cos(rad)
    val ink = s * 0.016f

    val bounceY = when (id) {
        "paws_party", "paws_music", "paws_wink" -> -abs(sin1) * s * 0.035f
        "paws_mad" -> sin2 * s * 0.014f
        else -> -((sin1 + 1f) * 0.5f) * s * 0.018f
    }
    val sx = 1f + cos(rad * 2f) * 0.035f
    val sy = 2f - sx

    c.save()
    c.translate(s * 0.5f, s * 0.58f + bounceY)
    c.scale(sx, sy)
    if (id == "paws_music") c.rotate(sin1 * 7f)

    // Swishing curved cat tail on left
    val tailWag = sin1 * s * 0.04f
    val tail = Path().apply {
        moveTo(-s * 0.21f, s * 0.14f)
        cubicTo(-s * 0.36f, s * 0.10f + tailWag, -s * 0.37f, -s * 0.08f + tailWag, -s * 0.28f, -s * 0.12f + tailWag)
    }
    c.drawPath(tail, inkPaint(s * 0.068f, 0xFF1D1A26.toInt()))
    c.drawPath(tail, inkPaint(s * 0.042f, 0xFFFF85AD.toInt()))

    // Pointy Cat Ears
    val furGrad = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        shader = RadialGradient(
            -s * 0.05f, -s * 0.12f, s * 0.35f,
            intArrayOf(0xFFFFB5CE.toInt(), 0xFFFF85AD.toInt(), 0xFFF46092.toInt()),
            floatArrayOf(0f, 0.72f, 1f),
            Shader.TileMode.CLAMP,
        )
    }
    for (side in listOf(-1f, 1f)) {
        val ear = Path().apply {
            moveTo(side * s * 0.08f, -s * 0.21f)
            lineTo(side * s * 0.23f, -s * 0.33f)
            lineTo(side * s * 0.25f, -s * 0.11f)
            close()
        }
        c.drawPath(ear, furGrad)
        c.drawPath(ear, inkPaint(ink))
        val innerEar = Path().apply {
            moveTo(side * s * 0.115f, -s * 0.21f)
            lineTo(side * s * 0.205f, -s * 0.285f)
            lineTo(side * s * 0.215f, -s * 0.145f)
            close()
        }
        c.drawPath(innerEar, fillPaint(0xFFFF5D8F.toInt()))
    }

    // Chubby rounded head & body silhouette
    val bodyRect = RectF(-s * 0.27f, -s * 0.24f, s * 0.27f, s * 0.25f)
    c.drawRoundRect(bodyRect, s * 0.25f, s * 0.23f, furGrad)
    c.drawRoundRect(bodyRect, s * 0.25f, s * 0.23f, inkPaint(ink))

    // Soft cream kitty muzzle/belly patch
    c.drawOval(RectF(-s * 0.13f, -s * 0.04f, s * 0.13f, s * 0.12f), fillPaint(0xFFFFF1F6.toInt()))

    // Eyes
    val eyeY = -s * 0.075f
    val eyeX = s * 0.115f
    when (id) {
        "paws_love", "paws_coffee", "paws_gn" -> {
            for (side in listOf(-1f, 1f)) {
                val ex = side * eyeX
                val p = Path().apply {
                    moveTo(ex - s * 0.036f, eyeY + s * 0.012f)
                    quadTo(ex, eyeY - s * 0.032f, ex + s * 0.036f, eyeY + s * 0.012f)
                }
                c.drawPath(p, inkPaint(ink * 0.9f))
            }
        }
        "paws_wink" -> {
            c.drawCircle(-eyeX, eyeY, s * 0.042f, fillPaint(0xFF1D1A26.toInt()))
            c.drawCircle(-eyeX - s * 0.012f, eyeY - s * 0.014f, s * 0.015f, fillPaint(Color.WHITE))
            val p = Path().apply {
                moveTo(eyeX - s * 0.036f, eyeY + s * 0.01f)
                quadTo(eyeX, eyeY - s * 0.03f, eyeX + s * 0.036f, eyeY + s * 0.01f)
            }
            c.drawPath(p, inkPaint(ink * 0.9f))
        }
        "paws_mad" -> {
            for (side in listOf(-1f, 1f)) {
                val ex = side * eyeX
                c.drawCircle(ex, eyeY, s * 0.036f, fillPaint(0xFF1D1A26.toInt()))
                c.drawCircle(ex - s * 0.01f, eyeY - s * 0.012f, s * 0.012f, fillPaint(Color.WHITE))
                val brow = Path().apply {
                    moveTo(ex - side * s * 0.045f, eyeY - s * 0.062f)
                    lineTo(ex + side * s * 0.035f, eyeY - s * 0.032f)
                }
                c.drawPath(brow, inkPaint(ink * 0.9f))
            }
        }
        else -> {
            // Big glossy anime kitty eyes
            for (side in listOf(-1f, 1f)) {
                val ex = side * eyeX
                c.drawCircle(ex, eyeY, s * 0.048f, fillPaint(0xFF1D1A26.toInt()))
                c.drawCircle(ex - s * 0.016f, eyeY - s * 0.016f, s * 0.018f, fillPaint(Color.WHITE))
                c.drawCircle(ex + s * 0.014f, eyeY + s * 0.016f, s * 0.010f, fillPaint(Color.WHITE))
            }
        }
    }

    // Tiny triangular pink nose & ":3" cat smile
    c.drawCircle(0f, -s * 0.018f, s * 0.018f, fillPaint(0xFFFF477E.toInt()))
    val smile = Path().apply {
        moveTo(-s * 0.045f, s * 0.016f)
        quadTo(-s * 0.022f, s * 0.042f, 0f, s * 0.010f)
        quadTo(s * 0.022f, s * 0.042f, s * 0.045f, s * 0.016f)
    }
    c.drawPath(smile, inkPaint(ink * 0.72f))

    // Cute whiskers
    for (side in listOf(-1f, 1f)) {
        val wx0 = side * s * 0.21f
        val wx1 = side * s * 0.30f
        c.drawLine(wx0, -s * 0.025f, wx1, -s * 0.040f, inkPaint(ink * 0.55f))
        c.drawLine(wx0, s * 0.010f, wx1, s * 0.018f, inkPaint(ink * 0.55f))
    }

    // Fluffy Pink Paws (Party Peek style & Props)
    fun drawPaw(px: Float, py: Float, r: Float = s * 0.056f) {
        c.drawOval(RectF(px - r, py - r * 0.8f, px + r, py + r * 0.8f), fillPaint(0xFFFFC2D6.toInt()))
        c.drawOval(RectF(px - r, py - r * 0.8f, px + r, py + r * 0.8f), inkPaint(ink * 0.85f))
    }
    when (id) {
        "paws_party" -> {
            drawPartyHat(c, 0f, -s * 0.22f, s * 1.1f, rotDeg = sin1 * 6f, stripeColor = 0xFF7C3AED.toInt(), accentColor = 0xFFFACC15.toInt())
            // Peeking over paws covering cheeks!
            drawPaw(-s * 0.11f, s * 0.04f + abs(sin1) * s * 0.015f)
            drawPaw(s * 0.11f, s * 0.04f + abs(sin1) * s * 0.015f)
        }
        "paws_love" -> {
            val ps = 1f + 0.14f * abs(sin1)
            drawHeart(c, 0f, s * 0.14f, s * 0.095f * ps, 0xFFFF2E63.toInt(), ink * 0.8f)
            drawPaw(-s * 0.12f, s * 0.12f)
            drawPaw(s * 0.12f, s * 0.12f)
        }
        "paws_coffee" -> {
            val mr = RectF(-s * 0.085f, s * 0.06f, s * 0.085f, s * 0.22f)
            c.drawRoundRect(mr, s * 0.03f, s * 0.03f, fillPaint(Color.WHITE))
            c.drawRoundRect(mr, s * 0.03f, s * 0.03f, inkPaint(ink * 0.85f))
            drawHeart(c, 0f, s * 0.14f, s * 0.03f, 0xFFFF5D8F.toInt(), 0f)
            drawPaw(-s * 0.11f, s * 0.13f)
            drawPaw(s * 0.11f, s * 0.13f)
        }
        "paws_music" -> {
            // Mint glowing headphones over ears
            c.drawArc(RectF(-s * 0.28f, -s * 0.29f, s * 0.28f, s * 0.04f), 195f, 150f, false, inkPaint(s * 0.032f, 0xFF06D6A0.toInt()))
            c.drawOval(RectF(-s * 0.30f, -s * 0.14f, -s * 0.21f, s * 0.02f), fillPaint(0xFF06D6A0.toInt()))
            c.drawOval(RectF(-s * 0.30f, -s * 0.14f, -s * 0.21f, s * 0.02f), inkPaint(ink * 0.85f))
            c.drawOval(RectF(s * 0.21f, -s * 0.14f, s * 0.30f, s * 0.02f), fillPaint(0xFF06D6A0.toInt()))
            c.drawOval(RectF(s * 0.21f, -s * 0.14f, s * 0.30f, s * 0.02f), inkPaint(ink * 0.85f))
            drawPaw(-s * 0.14f, s * 0.18f)
            drawPaw(s * 0.14f, s * 0.18f)
        }
        "paws_cry" -> {
            for (side in listOf(-1f, 1f)) {
                c.drawCircle(side * eyeX, eyeY + s * 0.05f + abs(sin1) * s * 0.03f, s * 0.024f, fillPaint(0xFF38BDF8.toInt()))
            }
            drawPaw(-s * 0.14f, s * 0.17f)
            drawPaw(s * 0.14f, s * 0.17f)
        }
        else -> {
            drawPaw(-s * 0.14f, s * 0.18f)
            drawPaw(s * 0.14f, s * 0.18f + (if (id == "paws_wink") -abs(sin1) * s * 0.06f else 0f))
        }
    }

    c.restore()

    // Outer ambient sparkles
    when (id) {
        "paws_wink" -> {
            drawStarSparkle(c, s * 0.20f, s * 0.26f, s * 0.045f, 0xFFFFD166.toInt(), ink * 0.35f, t * 60f)
            drawStarSparkle(c, s * 0.81f, s * 0.28f, s * 0.035f, 0xFFFF6B9D.toInt(), ink * 0.35f, -t * 60f)
        }
        "paws_gn" -> {
            drawStarSparkle(c, s * 0.77f, s * 0.24f, s * 0.042f, 0xFFFDE047.toInt(), ink * 0.35f, sin1 * 20f)
            drawStarSparkle(c, s * 0.22f, s * 0.30f, s * 0.028f, 0xFFA5B4FC.toInt(), ink * 0.3f, -sin1 * 20f)
        }
        "paws_coffee" -> {
            val ph = t
            val sy = s * (0.52f - ph * 0.12f)
            c.drawCircle(s * 0.5f + sin(ph * 6.28f) * s * 0.02f, sy, s * 0.018f, fillPaint(Color.argb(((1f - ph) * 190).toInt(), 255, 255, 255)))
        }
        "paws_music" -> {
            val np = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = 0xFF34D399.toInt()
                textSize = s * 0.095f
                isFakeBoldText = true
            }
            c.drawText("♪", s * 0.76f, s * (0.28f - abs(sin1) * 0.05f), np)
            c.drawText("♫", s * 0.17f, s * (0.32f - abs(cos1) * 0.05f), np)
        }
    }
}
