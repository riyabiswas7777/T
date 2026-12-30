package ayx.whatsapp

import android.content.Context
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Done
import androidx.compose.material.icons.filled.Forum
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlin.math.PI
import kotlin.math.absoluteValue
import kotlin.math.sin

/**
 * Clean full-bleed first-launch walkthrough:
 * - No card boxes, no colored glow halos
 * - Minimal top bar with Back arrow and step header
 * - Animated wavy progress track
 * - Large centered dual-layer monochrome scalloped emblem
 * - Centered step counter, title, and concise body
 * - Dual bottom pill buttons (Skip/Back + Next/Get started)
 */
internal object AyxOnboarding {
    private const val KEY = "onboarding_seen_v1"

    fun seen(ctx: Context): Boolean =
        ctx.getSharedPreferences("wagw", Context.MODE_PRIVATE).getBoolean(KEY, false)

    fun markSeen(ctx: Context) {
        ctx.getSharedPreferences("wagw", Context.MODE_PRIVATE).edit().putBoolean(KEY, true).apply()
    }
}

private data class OnboardPage(
    val header: String,
    val icon: ImageVector,
    val outerShape: AyxBadgeShape,
    val innerShape: AyxBadgeShape,
    val title: String,
    val body: String,
    val useAppLogo: Boolean = false,
)

private val onboardPages = listOf(
    OnboardPage(
        header = "Welcome to WhatsAyX",
        icon = Icons.Filled.Forum,
        outerShape = AyxBadgeShape.COOKIE_12,
        innerShape = AyxBadgeShape.COOKIE_9,
        title = "One smooth app",
        body = "Linked via official web.whatsapp.com. Customize your chats, status, privacy, and controls in one clean interface.",
        useAppLogo = true,
    ),
    OnboardPage(
        header = "Original media",
        icon = Icons.Filled.PhotoLibrary,
        outerShape = AyxBadgeShape.FLOWER,
        innerShape = AyxBadgeShape.COOKIE_6,
        title = "Full quality uploads",
        body = "Share photos, videos, and status updates in crisp quality. Preview photos and play videos before sending.",
    ),
    OnboardPage(
        header = "Privacy controls",
        icon = Icons.Filled.VisibilityOff,
        outerShape = AyxBadgeShape.COOKIE_9,
        innerShape = AyxBadgeShape.CLOVER_4,
        title = "Freeze last seen",
        body = "Keep your last seen frozen and stay hidden online, while still viewing online status for your contacts.",
    ),
    OnboardPage(
        header = "Read receipts",
        icon = Icons.Filled.Done,
        outerShape = AyxBadgeShape.COOKIE_12,
        innerShape = AyxBadgeShape.PENTAGON,
        title = "Single tick mode",
        body = "Show only one tick across messages even after opening chats and replying — no unwanted double or blue ticks.",
    ),
    OnboardPage(
        header = "Built for speed",
        icon = Icons.Filled.Search,
        outerShape = AyxBadgeShape.SUNNY,
        innerShape = AyxBadgeShape.COOKIE_9,
        title = "Find anything fast",
        body = "Redesigned Status, Settings search, expressive motion, and clean navigation built to feel effortless every day.",
    ),
)

@Composable
private fun WavyStepProgress(
    progress: Float,
    wavePhase: Float,
    activeColor: Color,
    trackColor: Color,
    modifier: Modifier = Modifier,
) {
    Canvas(modifier = modifier.height(16.dp)) {
        val w = size.width
        val cy = size.height * 0.5f
        val strokePx = 2.6.dp.toPx()
        val p = progress.coerceIn(0.04f, 1f)
        val splitX = w * p
        val amp = 3.2.dp.toPx()
        val wavelength = 30.dp.toPx()

        // Active wavy segment
        val path = Path()
        val steps = (splitX / 2.5f).toInt().coerceAtLeast(16)
        for (i in 0..steps) {
            val x = (splitX * i / steps).coerceAtMost(splitX)
            val y = cy + sin((x / wavelength) * (2f * PI.toFloat()) - wavePhase) * amp
            if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
        }
        drawPath(
            path = path,
            color = activeColor,
            style = Stroke(width = strokePx, cap = StrokeCap.Round, join = StrokeJoin.Round),
        )

        // Flat remaining track + end dot
        val trackStart = (splitX + 6.dp.toPx()).coerceAtMost(w)
        if (trackStart < w - 2.dp.toPx()) {
            drawLine(
                color = trackColor,
                start = Offset(trackStart, cy),
                end = Offset(w, cy),
                strokeWidth = strokePx,
                cap = StrokeCap.Round,
            )
        }
        drawCircle(
            color = activeColor,
            radius = 2.2.dp.toPx(),
            center = Offset(w - 2.dp.toPx(), cy),
        )
    }
}

@Composable
fun OnboardingGate(onDone: () -> Unit) {
    val scheme = MaterialTheme.colorScheme
    val dark = scheme.surface.luminance() < 0.5f
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    val pager = rememberPagerState(pageCount = { onboardPages.size })
    val last = onboardPages.lastIndex

    LaunchedEffect(Unit) {
        withContext(Dispatchers.IO) {
            runCatching { NodeRuntime.ensureStarted(ctx.applicationContext) }
        }
        AyxSync.refreshConfigAsync(ctx)
    }

    val inf = rememberInfiniteTransition(label = "onbMotion")
    val spin by inf.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(tween(24000, easing = LinearEasing), RepeatMode.Restart),
        label = "onbSpin",
    )
    val wavePhase by inf.animateFloat(
        initialValue = 0f,
        targetValue = (2f * PI).toFloat(),
        animationSpec = infiniteRepeatable(tween(1800, easing = LinearEasing), RepeatMode.Restart),
        label = "onbWave",
    )

    val pageBg = if (dark) Color(0xFF141517) else Color(0xFFF6F7F8)
    val fg = if (dark) Color(0xFFF5F5F7) else Color(0xFF141517)
    val subFg = if (dark) Color(0xFFA7ABB2) else Color(0xFF5A5E66)
    val outerLayerCol = if (dark) Color(0xFFD5D7DB) else Color(0xFFD8DBE0)
    val innerLayerCol = if (dark) Color(0xFFFFFFFF) else Color(0xFFFFFFFF)
    val glyphCol = Color(0xFF151618)
    val trackCol = if (dark) Color(0xFF3E4045) else Color(0xFFD4D7DC)
    val backBtnBg = if (dark) Color(0xFF282A2E) else Color(0xFFE6E8EC)
    val nextBtnBg = if (dark) Color(0xFFFFFFFF) else Color(0xFF141517)
    val nextBtnFg = if (dark) Color(0xFF141517) else Color(0xFFFFFFFF)

    val smoothProgress by animateFloatAsState(
        targetValue = ((pager.currentPage + 1f + pager.currentPageOffsetFraction) / onboardPages.size.toFloat())
            .coerceIn(0.06f, 1f),
        animationSpec = spring(dampingRatio = 0.88f, stiffness = 320f),
        label = "onbProg",
    )

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(pageBg)
            .safeDrawingPadding(),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        // Minimal top header (<-  Step title)
        Row(
            modifier = Modifier
                .widthIn(max = 520.dp)
                .fillMaxWidth()
                .padding(horizontal = 8.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IconButton(
                onClick = {
                    if (pager.currentPage > 0) {
                        scope.launch {
                            pager.animateScrollToPage(
                                pager.currentPage - 1,
                                animationSpec = spring(dampingRatio = 0.86f, stiffness = 320f),
                            )
                        }
                    } else {
                        onDone()
                    }
                },
            ) {
                AyxIcon(Icons.AutoMirrored.Filled.ArrowBack, "back", tint = fg)
            }
            Spacer(Modifier.width(4.dp))
            AnimatedContent(
                targetState = onboardPages[pager.currentPage].header,
                transitionSpec = { fadeIn(tween(180)) togetherWith fadeOut(tween(140)) },
                label = "onbHeader",
            ) { hdr ->
                Text(
                    Lang.t(hdr),
                    color = fg,
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Medium,
                    maxLines = 1,
                )
            }
        }

        // Wavy Material 3 style progress bar
        WavyStepProgress(
            progress = smoothProgress,
            wavePhase = wavePhase,
            activeColor = fg,
            trackColor = trackCol,
            modifier = Modifier
                .widthIn(max = 520.dp)
                .fillMaxWidth()
                .padding(horizontal = 20.dp),
        )

        // Full-bleed borderless pager (NO box, NO glow light)
        HorizontalPager(
            state = pager,
            modifier = Modifier
                .weight(1f)
                .widthIn(max = 520.dp)
                .fillMaxWidth(),
        ) { page ->
            val item = onboardPages[page]
            val offset = (pager.currentPage - page) + pager.currentPageOffsetFraction
            val dist = offset.absoluteValue.coerceIn(0f, 1f)
            val outerShape = remember(item.outerShape) { ayxBadgeShape(item.outerShape) }
            val innerShape = remember(item.innerShape) { ayxBadgeShape(item.innerShape) }

            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 28.dp)
                    .graphicsLayer {
                        alpha = 1f - 0.5f * dist
                        translationX = offset * -24f
                    },
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center,
            ) {
                // Huge dual-layer monochrome scalloped emblem
                Box(
                    modifier = Modifier.size(256.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .graphicsLayer {
                                val sc = 1f - 0.14f * dist
                                scaleX = sc
                                scaleY = sc
                                rotationZ = spin + offset * -26f
                            }
                            .clip(outerShape)
                            .background(outerLayerCol),
                    )
                    Box(
                        modifier = Modifier
                            .size(152.dp)
                            .graphicsLayer {
                                val sc = 1f - 0.10f * dist
                                scaleX = sc
                                scaleY = sc
                                rotationZ = -spin * 0.7f + offset * 22f
                            }
                            .clip(innerShape)
                            .background(innerLayerCol),
                    )
                    if (item.useAppLogo) {
                        Image(
                            painter = painterResource(R.drawable.ic_preview_ayx_green),
                            contentDescription = "WhatsAyX",
                            contentScale = ContentScale.Crop,
                            modifier = Modifier
                                .size(66.dp)
                                .clip(CircleShape),
                        )
                    } else {
                        AyxIcon(
                            item.icon,
                            null,
                            tint = glyphCol,
                            modifier = Modifier.size(48.dp),
                        )
                    }
                }

                Spacer(Modifier.height(34.dp))

                Text(
                    "${Lang.t("Step")} ${page + 1} ${Lang.t("of")} ${onboardPages.size}",
                    color = subFg,
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Medium,
                    textAlign = TextAlign.Center,
                )
                Spacer(Modifier.height(10.dp))
                Text(
                    Lang.t(item.title),
                    modifier = Modifier.semantics { heading() },
                    color = fg,
                    fontSize = 28.sp,
                    fontWeight = FontWeight.SemiBold,
                    textAlign = TextAlign.Center,
                )
                Spacer(Modifier.height(12.dp))
                Text(
                    Lang.t(item.body),
                    color = subFg,
                    style = MaterialTheme.typography.bodyMedium.copy(lineHeight = 22.sp),
                    textAlign = TextAlign.Center,
                )
            }
        }

        // Bottom dual 50/50 pill buttons (Back/Skip | Next/Get started)
        Row(
            modifier = Modifier
                .widthIn(max = 520.dp)
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 22.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            val backSrc = remember { MutableInteractionSource() }
            val backPressed by backSrc.collectIsPressedAsState()
            val backScale by animateFloatAsState(if (backPressed) 0.96f else 1f, spring(0.7f, 500f), label = "bkSc")
            Box(
                modifier = Modifier
                    .weight(1f)
                    .height(52.dp)
                    .graphicsLayer { scaleX = backScale; scaleY = backScale }
                    .clip(CircleShape)
                    .background(backBtnBg)
                    .clickable(interactionSource = backSrc, indication = null) {
                        if (pager.currentPage > 0) {
                            scope.launch {
                                pager.animateScrollToPage(
                                    pager.currentPage - 1,
                                    animationSpec = spring(dampingRatio = 0.86f, stiffness = 320f),
                                )
                            }
                        } else {
                            onDone()
                        }
                    },
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    if (pager.currentPage > 0) Lang.t("Back") else Lang.t("Skip"),
                    color = if (pager.currentPage > 0) fg else subFg,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Medium,
                )
            }

            val nextSrc = remember { MutableInteractionSource() }
            val nextPressed by nextSrc.collectIsPressedAsState()
            val nextScale by animateFloatAsState(if (nextPressed) 0.96f else 1f, spring(0.7f, 500f), label = "nxSc")
            Box(
                modifier = Modifier
                    .weight(1f)
                    .height(52.dp)
                    .graphicsLayer { scaleX = nextScale; scaleY = nextScale }
                    .clip(CircleShape)
                    .background(nextBtnBg)
                    .clickable(interactionSource = nextSrc, indication = null) {
                        if (pager.currentPage < last) {
                            scope.launch {
                                pager.animateScrollToPage(
                                    pager.currentPage + 1,
                                    animationSpec = spring(dampingRatio = 0.86f, stiffness = 320f),
                                )
                            }
                        } else {
                            onDone()
                        }
                    },
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    if (pager.currentPage < last) Lang.t("Next") else Lang.t("Get started"),
                    color = nextBtnFg,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                )
            }
        }
    }
}
