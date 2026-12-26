package ayx.whatsapp

import android.os.Build
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.BlurredEdgeTreatment
import androidx.compose.ui.draw.blur
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.pow
import kotlin.math.sin

internal fun Modifier.ayxSafeBlur(radius: Dp): Modifier =
    if (radius.value > 0.25f && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
        this.blur(radius, BlurredEdgeTreatment.Unbounded)
    } else {
        this
    }

/** Tight Alight Motion S-curve cubic approximation. */
private fun amSCurve(t: Float): Float {
    val x = t.coerceIn(0f, 1f)
    return if (x < 0.5f) {
        16f * x * x * x * x * x
    } else {
        1f - (-2f * x + 2f).pow(3.2f) / 2f
    }.coerceIn(0f, 1f)
}

/** Alight Motion overshoot spring-back curve. */
private fun amBackOut(t: Float, overshoot: Float = 1.70158f): Float {
    val x = t.coerceIn(0f, 1f) - 1f
    return (1f + (overshoot + 1f) * x * x * x + overshoot * x * x).coerceIn(0f, 1.38f)
}

/** Gravity bounce curve (peaks -> settles cleanly to 1.0). */
private fun amBounceOut(t: Float): Float {
    val x = t.coerceIn(0f, 1f)
    val n1 = 7.5625f
    val d1 = 2.75f
    return when {
        x < 1f / d1 -> n1 * x * x
        x < 2f / d1 -> { val u = x - 1.5f / d1; n1 * u * u + 0.75f }
        x < 2.5f / d1 -> { val u = x - 2.25f / d1; n1 * u * u + 0.9375f }
        else -> { val u = x - 2.625f / d1; n1 * u * u + 0.984375f }
    }
}

private val MATRIX_GLYPHS = charArrayOf('A', 'X', '9', '7', 'Z', 'K', '3', 'Q', 'M', '4', 'V', 'R', '8')

private fun decodeScrambleWord(word: String, wp: Float, wordIdx: Int): String {
    if (wp >= 0.96f) return word
    val out = StringBuilder(word.length)
    val revealedCount = (wp * (word.length + 0.4f)).toInt().coerceIn(0, word.length)
    val stepBucket = (wp * 14f).toInt()
    for (i in word.indices) {
        if (i < revealedCount || !word[i].isLetterOrDigit()) {
            out.append(word[i])
        } else {
            val idx = abs(i * 7 + wordIdx * 13 + stepBucket * 5) % MATRIX_GLYPHS.size
            out.append(MATRIX_GLYPHS[idx])
        }
    }
    return out.toString()
}

/**
 * Renders ALL 54+ kinetic & Alight Motion lyrics styles cleanly in live compose previews
 * (StatusEditor + LyricsStyleChooserDialog).
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun RenderKineticLyricLine(
    text: String,
    lineStart: Long,
    posMs: Long,
    style: Int,
    scale: Float,
    modifier: Modifier = Modifier,
    lineEndMs: Long = 0L,
) {
    val posAnim = remember(lineStart, text) { Animatable(posMs.toFloat()) }
    LaunchedEffect(posMs) {
        if (posAnim.value != posMs.toFloat()) {
            posAnim.animateTo(posMs.toFloat(), tween(durationMillis = 60, easing = LinearOutSlowInEasing))
        }
    }
    val dPos = posAnim.value
    val words = remember(text) { text.trim().uppercase().split(Regex("\\s+")).filter { it.isNotEmpty() } }
    if (words.isEmpty()) return

    val picked = LyricsStyleStore.colorArgb.value
    val baseAccent = Color(LyricsStyleStore.activeColorArgb())
    val candyPalette = picked == 0 && style in 10..12
    val lyricColor = when {
        candyPalette -> Color(0xFF90B3FD)
        style == LyricsStyleStore.AM_CYBER_GLITCH && picked == 0 -> Color(0xFF39F6E8)
        style == LyricsStyleStore.AM_VAPORWAVE_HORIZON && picked == 0 -> Color(0xFFFF79C6)
        style == LyricsStyleStore.AM_GOLD_FOIL_GLIDE && picked == 0 -> Color(0xFFF7D16C)
        else -> baseAccent
    }
    val ph = ((dPos - lineStart) / 240f).coerceIn(0f, 1f)
    val lineElapsedMs = (dPos - lineStart).coerceAtLeast(0f)
    val baseSp = LyricsStyleStore.LYRIC_BASE_SP * scale
    val lineSp = LyricsStyleStore.LYRIC_LINE_SP * scale
    val lineWin = (lineEndMs - lineStart).coerceAtLeast(1L)
    val winProg = ((dPos - lineStart) / lineWin.toFloat()).coerceIn(0f, 1f)

    // Character-level modes: 8 TextMotion, 9 Letters, 11 CandyLetters, 20 Domino, 21 RibbonWave,
    // 29 ShutterOpen, 37 MatrixDecode, 38 TerminalCursor, 49 OrbitCarousel, 50 AcousticEQ
    val isCharMode = style == LyricsStyleStore.TEXT_MOTION ||
        style == LyricsStyleStore.LETTERS ||
        style == LyricsStyleStore.CANDY_LETTERS ||
        style == LyricsStyleStore.AM_DOMINO_TUMBLER ||
        style == LyricsStyleStore.AM_WAVE_RIBBON ||
        style == LyricsStyleStore.AM_SHUTTER_OPEN ||
        style == LyricsStyleStore.AM_ORBIT_CAROUSEL ||
        style == LyricsStyleStore.AM_ACOUSTIC_EQ

    if (style == LyricsStyleStore.LETTERS) {
        val totalChars = words.sumOf { it.length }.coerceAtLeast(1)
        val shownChars = kotlin.math.ceil(winProg * totalChars).toInt().coerceIn(1, totalChars)
        var left = shownChars
        val visible = ArrayList<String>(words.size)
        for (w in words) {
            if (left <= 0) break
            val take = minOf(w.length, left)
            visible.add(w.substring(0, take))
            left -= take
        }
        FlowRow(modifier, horizontalArrangement = Arrangement.spacedBy(7.dp, Alignment.CenterHorizontally)) {
            visible.forEachIndexed { wi, sub ->
                Row {
                    sub.forEachIndexed { ci, ch ->
                        val stepDur = (lineWin / totalChars.coerceAtLeast(1)).coerceIn(30L, 180L).toFloat()
                        val charIndex = visible.take(wi).sumOf { it.length } + ci
                        val cp = ((lineElapsedMs - charIndex * (lineWin.toFloat() / totalChars)) / stepDur).coerceIn(0f, 1f)
                        val e = 1f - (1f - cp).pow(3)
                        Text(
                            ch.toString(),
                            color = lyricColor,
                            fontSize = baseSp.sp,
                            fontWeight = FontWeight.Black,
                            lineHeight = lineSp.sp,
                            modifier = if (cp < 0.99f) Modifier.graphicsLayer {
                                alpha = (cp * 2f).coerceIn(0f, 1f)
                                val sc = 0.42f + 0.58f * e
                                scaleX = sc; scaleY = sc
                                translationY = (1f - e) * 28f
                            } else Modifier,
                        )
                    }
                }
            }
        }
        return
    }

    if (isCharMode) {
        val totalChars = words.sumOf { it.length }.coerceAtLeast(1)
        val waveTime = lineElapsedMs / 1000f
        var globalIdx = 0
        FlowRow(
            modifier,
            horizontalArrangement = Arrangement.spacedBy(if (style == LyricsStyleStore.AM_WAVE_RIBBON) 8.dp else 7.dp, Alignment.CenterHorizontally),
        ) {
            words.forEach { w ->
                Row {
                    w.forEach { ch ->
                        val idx = globalIdx++
                        val delayUnit = (0.36f / totalChars.coerceAtLeast(4))
                        val cp = (ph * (1f + totalChars * delayUnit) - idx * delayUnit).coerceIn(0f, 1f)
                        val mod = when (style) {
                            LyricsStyleStore.CANDY_LETTERS -> {
                                val back = amBackOut(cp, 1.9f)
                                Modifier.graphicsLayer {
                                    alpha = (cp * 2f).coerceIn(0f, 1f)
                                    val sc = (0.3f + 0.7f * back).coerceIn(0.25f, 1.35f)
                                    scaleX = sc; scaleY = sc
                                    translationY = (1f - back) * 32f
                                }
                            }
                            LyricsStyleStore.AM_DOMINO_TUMBLER -> {
                                val e = amSCurve(cp)
                                Modifier.graphicsLayer {
                                    cameraDistance = 12f * density
                                    alpha = (cp * 1.8f).coerceIn(0f, 1f)
                                    rotationX = (1f - e) * 88f
                                    translationY = (1f - e) * 18f
                                }
                            }
                            LyricsStyleStore.AM_WAVE_RIBBON -> {
                                val e = amSCurve(cp)
                                val bob = sin(waveTime * 5.2f + idx * 0.55f) * 7f
                                Modifier.graphicsLayer {
                                    alpha = e
                                    translationY = bob + (1f - e) * 26f
                                    rotationZ = cos(waveTime * 5.2f + idx * 0.55f) * 4.5f
                                }
                            }
                            LyricsStyleStore.AM_SHUTTER_OPEN -> {
                                val b = amBackOut(cp, 1.4f)
                                Modifier.graphicsLayer {
                                    alpha = (cp * 2.1f).coerceIn(0f, 1f)
                                    scaleY = b.coerceIn(0.05f, 1.25f)
                                    scaleX = 1.15f - 0.15f * cp
                                }
                            }
                            LyricsStyleStore.AM_ORBIT_CAROUSEL -> {
                                val e = amSCurve(cp)
                                val ang = (1f - e) * PI.toFloat() * 0.55f
                                Modifier.graphicsLayer {
                                    cameraDistance = 10f * density
                                    alpha = e
                                    translationX = sin(ang) * 42f
                                    translationY = (1f - cos(ang)) * 34f
                                    rotationY = (1f - e) * -55f
                                }
                            }
                            LyricsStyleStore.AM_ACOUSTIC_EQ -> {
                                val e = amSCurve(cp)
                                val eq = abs(sin(waveTime * 7.4f + idx * 0.72f))
                                Modifier.graphicsLayer {
                                    alpha = e
                                    scaleY = 0.88f + eq * 0.24f
                                    translationY = -eq * 9f + (1f - e) * 20f
                                    transformOrigin = TransformOrigin(0.5f, 1f)
                                }
                            }
                            else -> { // TEXT_MOTION enhanced
                                val e = amSCurve(cp)
                                val trail = (1f - e)
                                Modifier.graphicsLayer {
                                    alpha = e
                                    translationY = trail * 34f
                                    val sc = 0.86f + 0.14f * amBackOut(cp, 1.1f)
                                    scaleX = sc; scaleY = sc
                                }.ayxSafeBlur((trail * 5f).dp)
                            }
                        }
                        Text(
                            ch.toString(),
                            color = lyricColor,
                            fontSize = baseSp.sp,
                            fontWeight = FontWeight.Black,
                            lineHeight = lineSp.sp,
                            modifier = mod,
                        )
                    }
                }
            }
        }
        return
    }

    // Whole-line / word-level Alight Motion engine across all remaining presets (with optional frosted outer wrapper)
    val outerSpacing = when (style) {
        LyricsStyleStore.CANDY_BOUNCE -> (4f + (1f - amBounceOut(ph)) * 12f).dp
        LyricsStyleStore.AM_ACCORDION_SPREAD -> (5f + (1f - amSCurve(ph)) * 18f).dp
        else -> 7.dp
    }
    val containerMod = when (style) {
        LyricsStyleStore.AM_FILM_SUBTITLE -> modifier
            .background(Color(0xFF0A0D14).copy(alpha = 0.76f), RoundedCornerShape(16.dp))
            .border(1.dp, Color.White.copy(alpha = 0.16f), RoundedCornerShape(16.dp))
            .padding(horizontal = 14.dp, vertical = 6.dp)
        else -> modifier
    }
    val waveSec = lineElapsedMs / 1000f

    FlowRow(containerMod, horizontalArrangement = Arrangement.spacedBy(outerSpacing, Alignment.CenterHorizontally)) {
        words.forEachIndexed { i, rawWord ->
            val normStep = 0.055f
            val wp = (ph * (1f + (words.size - 1) * normStep) - i * normStep).coerceIn(0f, 1f)
            val ease = 1f - (1f - wp).pow(3)
            val scCurve = amSCurve(wp)
            val back = amBackOut(wp, 1.85f)
            val bounce = amBounceOut(wp)

            val wordText = when {
                style == LyricsStyleStore.AM_TYPEMATRIX_DECODE -> decodeScrambleWord(rawWord, wp, i)
                style == LyricsStyleStore.AM_TERMINAL_CURSOR && i == words.lastIndex ->
                    rawWord + if (((lineElapsedMs.toLong() / 240L) % 2L) == 0L) " ▌" else " "
                else -> rawWord
            }

            // Per-word styling & multi-layer VFX wrappers
            val textStyle: TextStyle = when (style) {
                LyricsStyleStore.AM_NEON_BLOOM, LyricsStyleStore.AM_VAPORWAVE_HORIZON -> TextStyle(
                    fontSize = baseSp.sp,
                    fontWeight = FontWeight.Black,
                    lineHeight = lineSp.sp,
                    shadow = Shadow(color = lyricColor.copy(alpha = 0.85f), offset = Offset.Zero, blurRadius = 22f * scale),
                )
                LyricsStyleStore.AM_GOLD_FOIL_GLIDE -> {
                    val shift = (waveSec * 220f) % 420f
                    TextStyle(
                        fontSize = baseSp.sp,
                        fontWeight = FontWeight.Black,
                        lineHeight = lineSp.sp,
                        brush = Brush.linearGradient(
                            colors = listOf(lyricColor, Color(0xFFFFF5C0), lyricColor),
                            start = Offset(shift - 140f, 0f),
                            end = Offset(shift + 140f, 80f),
                        ),
                        shadow = Shadow(color = Color(0x66FFE082), offset = Offset(0f, 2f), blurRadius = 10f),
                    )
                }
                LyricsStyleStore.AM_LASER_WIPE -> {
                    val beam = (amSCurve(ph) * 440f) - 60f
                    TextStyle(
                        fontSize = baseSp.sp,
                        fontWeight = FontWeight.Black,
                        lineHeight = lineSp.sp,
                        brush = Brush.linearGradient(
                            colors = listOf(lyricColor, Color.White, lyricColor),
                            start = Offset(beam, 0f),
                            end = Offset(beam + 120f, 20f),
                        ),
                    )
                }
                LyricsStyleStore.AM_ITALIC_WHIP -> TextStyle(
                    fontSize = baseSp.sp,
                    fontWeight = FontWeight.Black,
                    fontStyle = FontStyle.Italic,
                    lineHeight = lineSp.sp,
                )
                LyricsStyleStore.AM_TERMINAL_CURSOR -> TextStyle(
                    fontSize = (baseSp * 0.94f).sp,
                    fontWeight = FontWeight.Bold,
                    fontFamily = FontFamily.Monospace,
                    lineHeight = lineSp.sp,
                )
                else -> TextStyle(
                    fontSize = baseSp.sp,
                    fontWeight = FontWeight.Black,
                    lineHeight = lineSp.sp,
                )
            }

            val m: Modifier = when (style) {
                LyricsStyleStore.BLUR -> Modifier.graphicsLayer {
                    alpha = ease
                    scaleX = 0.97f + 0.03f * ease
                    scaleY = 0.97f + 0.03f * ease
                }.ayxSafeBlur(((1f - ease) * 9f).dp)

                LyricsStyleStore.CANDY_POP -> Modifier.graphicsLayer {
                    alpha = (wp * 1.6f).coerceIn(0f, 1f)
                    val sc = if (wp <= 0f) 0.35f else (0.52f + 0.48f * back).coerceIn(0.35f, 1.32f)
                    scaleX = sc; scaleY = sc
                }

                LyricsStyleStore.CANDY_BOUNCE -> Modifier.graphicsLayer {
                    alpha = (wp * 1.8f).coerceIn(0f, 1f)
                    val sc = 0.72f + 0.28f * bounce
                    scaleX = sc; scaleY = sc
                    translationY = (1f - bounce) * -18f
                }

                LyricsStyleStore.AM_S_CURVE_SNAP -> Modifier.graphicsLayer {
                    alpha = scCurve
                    translationY = (1f - scCurve) * 44f
                    val sc = 0.84f + 0.16f * amBackOut(wp, 1.3f)
                    scaleX = sc; scaleY = sc
                }.ayxSafeBlur(((1f - scCurve) * 6f).dp)

                LyricsStyleStore.AM_VELOCITY_SLAM -> Modifier.graphicsLayer {
                    cameraDistance = 14f * density
                    alpha = (wp * 2.2f).coerceIn(0f, 1f)
                    val sc = 1.95f - 0.95f * amBounceOut(wp)
                    scaleX = sc; scaleY = sc
                }.ayxSafeBlur(((1f - wp) * 7f).dp)

                LyricsStyleStore.AM_MOTION_BLUR_WHIP -> Modifier.graphicsLayer {
                    alpha = scCurve
                    translationX = (1f - scCurve) * 110f
                    scaleX = 1.24f - 0.24f * scCurve
                }.ayxSafeBlur(((1f - scCurve) * 10f).dp)

                LyricsStyleStore.AM_ELASTIC_OVERSHOOT -> Modifier.graphicsLayer {
                    alpha = (wp * 2f).coerceIn(0f, 1f)
                    scaleX = (0.45f + 0.55f * back).coerceIn(0.35f, 1.35f)
                    scaleY = (1.42f - 0.42f * back).coerceIn(0.75f, 1.45f)
                }

                LyricsStyleStore.AM_NULL_SPIN_WHIP -> Modifier.graphicsLayer {
                    alpha = scCurve
                    rotationZ = (1f - amBackOut(wp, 1.5f)) * -38f
                    val sc = 0.6f + 0.4f * scCurve
                    scaleX = sc; scaleY = sc
                }

                LyricsStyleStore.AM_CARD_FLIP_3D -> Modifier.graphicsLayer {
                    cameraDistance = 12f * density
                    alpha = (wp * 1.9f).coerceIn(0f, 1f)
                    rotationX = (1f - scCurve) * 86f
                    translationY = (1f - scCurve) * 16f
                }

                LyricsStyleStore.AM_SWIVEL_DOOR_3D -> Modifier.graphicsLayer {
                    cameraDistance = 12f * density
                    transformOrigin = TransformOrigin(0f, 0.5f)
                    alpha = (wp * 1.9f).coerceIn(0f, 1f)
                    rotationY = (1f - scCurve) * -76f
                }

                LyricsStyleStore.AM_PENDULUM_DROP -> {
                    val damp = (1f - wp) * sin(wp * 3.5f * PI.toFloat())
                    Modifier.graphicsLayer {
                        transformOrigin = TransformOrigin(0.5f, 0f)
                        alpha = (wp * 2f).coerceIn(0f, 1f)
                        rotationZ = damp * 22f
                    }
                }

                LyricsStyleStore.AM_VHS_TRACKING -> {
                    val jitter = if (wp < 0.9f) sin(waveSec * 42f + i * 3.1f) * (1f - wp) * 14f else 0f
                    Modifier.graphicsLayer {
                        alpha = (0.55f + 0.45f * wp)
                        translationX = jitter
                        scaleY = if (wp < 0.4f) 1.15f else 1f
                    }
                }

                LyricsStyleStore.AM_CYBER_GLITCH -> {
                    val snap = if (wp < 0.85f) (((waveSec * 28f).toInt() + i) % 3 - 1) * (1f - wp) * 16f else 0f
                    Modifier.graphicsLayer {
                        alpha = if (wp < 0.3f && ((waveSec * 20f).toInt() % 2 == 0)) 0.35f else 1f
                        translationX = snap
                        translationY = snap * -0.4f
                    }
                }

                LyricsStyleStore.AM_NEON_BLOOM -> {
                    val pulse = 1f + sin(waveSec * 4.5f + i) * 0.04f
                    Modifier.graphicsLayer {
                        alpha = scCurve
                        scaleX = pulse * (0.85f + 0.15f * scCurve)
                        scaleY = pulse * (0.85f + 0.15f * scCurve)
                    }
                }

                LyricsStyleStore.AM_LASER_WIPE -> Modifier.graphicsLayer {
                    alpha = scCurve
                    translationX = (1f - scCurve) * -28f
                }

                LyricsStyleStore.AM_RUBBER_BAND -> Modifier.graphicsLayer {
                    alpha = (wp * 2f).coerceIn(0f, 1f)
                    scaleX = 1.65f - 0.65f * amBounceOut(wp)
                    scaleY = 0.72f + 0.28f * amBounceOut(wp)
                }

                LyricsStyleStore.AM_SPIRAL_VORTEX -> {
                    val dist = (1f - scCurve) * 48f
                    val ang = (1f - scCurve) * 2.6f
                    Modifier.graphicsLayer {
                        alpha = scCurve
                        translationX = cos(ang + i) * dist
                        translationY = sin(ang + i) * dist
                        rotationZ = (1f - scCurve) * 45f
                    }
                }

                LyricsStyleStore.AM_STOMP_IMPACT -> {
                    val shake = if (wp in 0.45f..0.85f) sin(wp * 45f) * (0.85f - wp) * 16f else 0f
                    Modifier.graphicsLayer {
                        alpha = (wp * 2.5f).coerceIn(0f, 1f)
                        translationY = (1f - bounce) * -48f + shake
                        val sc = 1.25f - 0.25f * bounce
                        scaleX = sc; scaleY = sc
                    }
                }

                LyricsStyleStore.AM_LIQUID_RISE -> Modifier.graphicsLayer {
                    alpha = scCurve
                    translationY = (1f - scCurve) * 40f + sin(waveSec * 3.8f + i) * 3.5f
                }.ayxSafeBlur(((1f - scCurve) * 6f).dp)

                LyricsStyleStore.AM_SMOKE_DISSOLVE -> Modifier.graphicsLayer {
                    alpha = ease
                    val sc = 1.28f - 0.28f * ease
                    scaleX = sc; scaleY = sc
                }.ayxSafeBlur(((1f - ease) * 12f).dp)

                LyricsStyleStore.AM_SPARKLE_STROBE -> {
                    val flash = if (wp < 0.7f && ((wp * 10f).toInt() % 2 == 0)) 0.35f else 1f
                    Modifier.graphicsLayer {
                        alpha = flash * (0.4f + 0.6f * wp)
                        val sc = 0.88f + 0.12f * back
                        scaleX = sc; scaleY = sc
                    }
                }

                LyricsStyleStore.AM_TYPEMATRIX_DECODE, LyricsStyleStore.AM_TERMINAL_CURSOR -> Modifier.graphicsLayer {
                    alpha = (wp * 2.2f).coerceIn(0f, 1f)
                    translationY = (1f - ease) * 10f
                }

                LyricsStyleStore.AM_SPLIT_CURTAINS -> Modifier.graphicsLayer {
                    alpha = scCurve
                    translationX = (if (i % 2 == 0) -1f else 1f) * (1f - scCurve) * 56f
                }

                LyricsStyleStore.AM_STAIRCASE_LIFT -> Modifier.graphicsLayer {
                    alpha = scCurve
                    translationX = (1f - scCurve) * -28f
                    translationY = (1f - scCurve) * 34f
                }

                LyricsStyleStore.AM_SHOCKWAVE_RING -> Modifier.graphicsLayer {
                    alpha = scCurve
                    val ring = 1f + sin(wp * PI.toFloat()) * 0.16f
                    scaleX = ring; scaleY = ring
                }

                LyricsStyleStore.AM_FILM_SUBTITLE -> Modifier.graphicsLayer {
                    alpha = ease
                    translationY = (1f - ease) * 16f
                }

                LyricsStyleStore.AM_FROSTED_PILL_POP -> Modifier
                    .background(Color(0xFF0E131D).copy(alpha = 0.82f), RoundedCornerShape(12.dp))
                    .border(1.dp, lyricColor.copy(alpha = 0.50f), RoundedCornerShape(12.dp))
                    .padding(horizontal = 9.dp, vertical = 3.dp)
                    .graphicsLayer {
                        alpha = (wp * 1.8f).coerceIn(0f, 1f)
                        val sc = 0.68f + 0.32f * back
                        scaleX = sc; scaleY = sc
                    }

                LyricsStyleStore.AM_VAPORWAVE_HORIZON -> Modifier.graphicsLayer {
                    cameraDistance = 10f * density
                    alpha = scCurve
                    rotationX = 18f * (1f - scCurve)
                    rotationZ = -4f + 4f * scCurve
                    translationY = (1f - scCurve) * 32f
                }

                LyricsStyleStore.AM_ITALIC_WHIP -> Modifier.graphicsLayer {
                    alpha = scCurve
                    translationX = (1f - scCurve) * 70f
                    rotationZ = (1f - scCurve) * -10f
                }

                LyricsStyleStore.AM_KINETIC_ZOOM_OUT -> Modifier.graphicsLayer {
                    alpha = (wp * 1.9f).coerceIn(0f, 1f)
                    val sc = 1.8f - 0.8f * scCurve
                    scaleX = sc; scaleY = sc
                }

                LyricsStyleStore.AM_MAGNETIC_PULL -> {
                    val dirX = if (i % 2 == 0) -1f else 1f
                    val dirY = if (i % 3 == 0) -1f else 1f
                    Modifier.graphicsLayer {
                        alpha = scCurve
                        translationX = dirX * (1f - scCurve) * 44f
                        translationY = dirY * (1f - scCurve) * 36f
                        rotationZ = dirX * (1f - scCurve) * 14f
                    }
                }

                LyricsStyleStore.AM_DROP_RICOCHET -> Modifier.graphicsLayer {
                    alpha = (wp * 2.2f).coerceIn(0f, 1f)
                    translationY = (1f - bounce) * -54f
                }

                LyricsStyleStore.AM_ORIGAMI_FOLD -> Modifier.graphicsLayer {
                    cameraDistance = 12f * density
                    alpha = scCurve
                    rotationX = (1f - scCurve) * 65f
                    rotationY = (1f - scCurve) * -45f
                }

                LyricsStyleStore.AM_HALOGEN_FLICKER -> {
                    val fl = if (wp < 0.72f) if (((waveSec * 36f).toInt() + i) % 3 == 0) 0.18f else 1f else 1f
                    Modifier.graphicsLayer {
                        alpha = fl
                        scaleX = 0.94f + 0.06f * wp
                        scaleY = 0.94f + 0.06f * wp
                    }
                }

                LyricsStyleStore.AM_HEARTBEAT_PULSE -> {
                    val thump = 1f + (abs(sin(waveSec * 5.2f)) * 0.11f)
                    Modifier.graphicsLayer {
                        alpha = ease
                        scaleX = thump; scaleY = thump
                    }
                }

                LyricsStyleStore.AM_SPEED_RAMP_ROLL -> Modifier.graphicsLayer {
                    alpha = scCurve
                    translationY = (1f - scCurve) * 52f
                    scaleY = 0.85f + 0.15f * scCurve
                }

                LyricsStyleStore.AM_INK_BLEED -> Modifier.graphicsLayer {
                    alpha = ease
                    val sc = 0.75f + 0.25f * ease
                    scaleX = sc; scaleY = sc
                }.ayxSafeBlur(((1f - ease) * 8f).dp)

                LyricsStyleStore.AM_GRAVITY_FLOAT -> Modifier.graphicsLayer {
                    alpha = ease
                    translationY = (1f - ease) * 28f + sin(waveSec * 2.4f + i * 0.8f) * 6f
                    rotationZ = sin(waveSec * 1.8f + i) * 3.2f
                }

                else -> Modifier.graphicsLayer {
                    alpha = scCurve
                    translationY = (1f - scCurve) * 30f
                }
            }

            // Dual/echo layers for Chromatic Split, Prism, Mirror Echo, Ghost Wipe, Shockwave
            if (style == LyricsStyleStore.AM_CHROMATIC_SPLIT ||
                style == LyricsStyleStore.AM_PRISM_SHIFT ||
                style == LyricsStyleStore.AM_MIRROR_ECHO ||
                style == LyricsStyleStore.AM_GHOST_WIPE ||
                style == LyricsStyleStore.AM_SHOCKWAVE_RING
            ) {
                val sep = (1f - scCurve) * 14f + 1.5f
                Box(m) {
                    val echo1 = if (style == LyricsStyleStore.AM_CHROMATIC_SPLIT || style == LyricsStyleStore.AM_PRISM_SHIFT) Color(0xFF00F0FF) else lyricColor.copy(alpha = 0.42f)
                    val echo2 = if (style == LyricsStyleStore.AM_CHROMATIC_SPLIT || style == LyricsStyleStore.AM_PRISM_SHIFT) Color(0xFFFF2A85) else lyricColor.copy(alpha = 0.30f)
                    val dx1 = when (style) {
                        LyricsStyleStore.AM_MIRROR_ECHO -> 0f
                        LyricsStyleStore.AM_GHOST_WIPE -> -(1f - scCurve) * 28f
                        else -> -sep
                    }
                    val dy1 = when (style) {
                        LyricsStyleStore.AM_MIRROR_ECHO -> (1f - scCurve) * 24f + 5f
                        else -> 0f
                    }
                    Text(
                        wordText,
                        color = echo1.copy(alpha = (0.72f * (1f - scCurve * 0.5f)).coerceIn(0.2f, 0.8f)),
                        style = textStyle,
                        modifier = Modifier.graphicsLayer {
                            translationX = dx1
                            translationY = dy1
                            if (style == LyricsStyleStore.AM_SHOCKWAVE_RING) {
                                val r = 1f + (1f - scCurve) * 0.35f
                                scaleX = r; scaleY = r
                            }
                        },
                    )
                    Text(
                        wordText,
                        color = echo2.copy(alpha = (0.68f * (1f - scCurve * 0.5f)).coerceIn(0.18f, 0.8f)),
                        style = textStyle,
                        modifier = Modifier.graphicsLayer {
                            translationX = if (style == LyricsStyleStore.AM_GHOST_WIPE) (1f - scCurve) * 28f else if (style == LyricsStyleStore.AM_MIRROR_ECHO) 0f else sep
                            translationY = if (style == LyricsStyleStore.AM_MIRROR_ECHO) -(1f - scCurve) * 20f - 4f else 0f
                        },
                    )
                    Text(wordText, color = lyricColor, style = textStyle)
                }
            } else {
                Text(
                    text = wordText,
                    color = if (style == LyricsStyleStore.AM_GOLD_FOIL_GLIDE || style == LyricsStyleStore.AM_LASER_WIPE) Color.Unspecified else lyricColor,
                    style = textStyle,
                    modifier = m,
                )
            }
        }
    }
}
