package ayx.whatsapp

import android.content.Context
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.Done
import androidx.compose.material.icons.filled.Forum
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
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
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlin.math.absoluteValue

/**
 * First-launch step guide featuring rotating expressive scalloped cookie emblems
 * (6-lobed rotating badge + 12-lobed counter-rotating outer ring), the real
 * WhatsAyX logo on the Welcome step, smooth swipe cards, elongated pill
 * indicators, and high-contrast tactile CTA buttons.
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
    val tag: String,
    val icon: ImageVector,
    val shape: AyxBadgeShape,
    val title: String,
    val body: String,
    val useAppLogo: Boolean = false,
)

private val onboardPages = listOf(
    OnboardPage(
        "Welcome",
        Icons.Filled.Forum,
        AyxBadgeShape.COOKIE_6,
        "Welcome to WhatsAyX",
        "An official WhatsApp Web linked device through web.whatsapp.com. " +
            "Customize your chats, status, privacy and controls in one smooth app.",
        useAppLogo = true,
    ),
    OnboardPage(
        "Media",
        Icons.Filled.PhotoLibrary,
        AyxBadgeShape.CLOVER_4,
        "Original Quality",
        "Upload status, photos and videos in original high quality. " +
            "Preview photos and play videos right before sending.",
    ),
    OnboardPage(
        "Privacy",
        Icons.Filled.VisibilityOff,
        AyxBadgeShape.FLOWER,
        "Freeze Last Seen",
        "Your last seen stays frozen for everyone and you never show online, " +
            "while your contacts' last seen still stays visible to you.",
    ),
    OnboardPage(
        "Receipts",
        Icons.Filled.Done,
        AyxBadgeShape.PENTAGON,
        "Single Tick Mode",
        "Show only one tick across messages even after opening chats and replying — " +
            "no unwanted double ticks or blue read receipts.",
    ),
    OnboardPage(
        "Speed",
        Icons.Filled.Search,
        AyxBadgeShape.SUNNY,
        "Find Anything Fast",
        "Redesigned Status, Settings search, expressive animations and instant glass navigation " +
            "built to feel effortless every day.",
    ),
)

@Composable
fun OnboardingGate(onDone: () -> Unit) {
    val scheme = MaterialTheme.colorScheme
    val dark = scheme.surface.luminance() < 0.5f
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    val pager = rememberPagerState(pageCount = { onboardPages.size })
    val last = onboardPages.lastIndex

    // Pre-warm Node runtime & sync config while user swipes onboarding.
    LaunchedEffect(Unit) {
        withContext(Dispatchers.IO) {
            runCatching { NodeRuntime.ensureStarted(ctx.applicationContext) }
        }
        AyxSync.refreshConfigAsync(ctx)
    }

    val inf = rememberInfiniteTransition(label = "onbCookie")
    val cookieSpin by inf.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(tween(18000, easing = LinearEasing), RepeatMode.Restart),
        label = "onbSpin",
    )
    val haloBreath by inf.animateFloat(
        initialValue = 0.94f,
        targetValue = 1.05f,
        animationSpec = infiniteRepeatable(tween(2400), RepeatMode.Reverse),
        label = "onbBreath",
    )

    val pageBg = if (dark) Color(0xFF000000) else Color(0xFFF6F7F9)
    val cardBg = if (dark) Color(0xFF121418) else Color(0xFFFFFFFF)
    val heroBg = if (dark) Color(0xFF1A1E24) else Color(0xFFE7EBF0)
    val txtCol = if (dark) Color(0xFFF3F4F6) else Color(0xFF141518)
    val subCol = txtCol.copy(alpha = 0.68f)
    val badgeFill = if (dark) Color(0xFF202825) else Color(0xFFFFFFFF)
    val accent = AYX_GREEN
    val ctaBg = if (dark) Color.White else Color(0xFF141518)
    val ctaFg = if (dark) Color(0xFF141518) else Color.White
    val outerRingShape = remember { ayxBadgeShape(AyxBadgeShape.COOKIE_12) }

    Box(
        Modifier.fillMaxSize().background(pageBg).safeDrawingPadding(),
        contentAlignment = Alignment.Center,
    ) {
        Column(
            Modifier.widthIn(max = 460.dp).fillMaxSize().padding(horizontal = 20.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            // Top step pill + Skip pill
            Row(
                Modifier.fillMaxWidth().padding(top = 12.dp, bottom = 14.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Surface(
                    shape = CircleShape,
                    color = cardBg,
                    border = BorderStroke(1.dp, txtCol.copy(alpha = 0.08f)),
                ) {
                    Text(
                        "${Lang.t("Step")} ${pager.currentPage + 1} / ${onboardPages.size}",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = subCol,
                        modifier = Modifier.padding(horizontal = 13.dp, vertical = 6.dp),
                    )
                }
                Spacer(Modifier.weight(1f))
                if (pager.currentPage < last) {
                    Surface(
                        onClick = onDone,
                        shape = CircleShape,
                        color = cardBg,
                        border = BorderStroke(1.dp, txtCol.copy(alpha = 0.08f)),
                    ) {
                        Text(
                            Lang.t("Skip"),
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.SemiBold,
                            color = txtCol,
                            modifier = Modifier.padding(horizontal = 15.dp, vertical = 6.dp),
                        )
                    }
                }
            }

            // Expressive step guide swipe cards
            HorizontalPager(
                state = pager,
                pageSpacing = 14.dp,
                modifier = Modifier.weight(1f).fillMaxWidth(),
            ) { page ->
                val item = onboardPages[page]
                val offset = (pager.currentPage - page) + pager.currentPageOffsetFraction
                val dist = offset.absoluteValue.coerceIn(0f, 1f)
                val badgeShape = remember(item.shape) { ayxBadgeShape(item.shape) }

                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Surface(
                        shape = RoundedCornerShape(30.dp),
                        color = cardBg,
                        border = BorderStroke(1.dp, txtCol.copy(alpha = 0.08f)),
                        modifier = Modifier
                            .fillMaxWidth()
                            .graphicsLayer {
                                val sc = 1f - 0.06f * dist
                                scaleX = sc
                                scaleY = sc
                                alpha = 1f - 0.35f * dist
                            },
                    ) {
                        Column(
                            Modifier
                                .fillMaxWidth()
                                .verticalScroll(rememberScrollState()),
                        ) {
                            // Showcase hero panel with rotating scalloped cookie emblem
                            Box(
                                Modifier
                                    .fillMaxWidth()
                                    .padding(10.dp)
                                    .height(256.dp)
                                    .clip(RoundedCornerShape(24.dp))
                                    .background(
                                        Brush.radialGradient(
                                            colors = listOf(
                                                accent.copy(alpha = if (dark) 0.16f else 0.14f),
                                                heroBg,
                                            ),
                                        ),
                                    ),
                                contentAlignment = Alignment.Center,
                            ) {
                                // Step tag badge top-left
                                Surface(
                                    shape = CircleShape,
                                    color = if (dark) Color(0xFF0E1014).copy(alpha = 0.86f) else Color.White.copy(alpha = 0.90f),
                                    border = BorderStroke(1.dp, txtCol.copy(alpha = 0.08f)),
                                    modifier = Modifier.align(Alignment.TopStart).padding(14.dp),
                                ) {
                                    Text(
                                        Lang.t(item.tag),
                                        color = txtCol,
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = FontWeight.SemiBold,
                                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp),
                                    )
                                }

                                // Outer counter-rotating 12-lobed cookie ring
                                Box(
                                    Modifier
                                        .size(168.dp)
                                        .graphicsLayer {
                                            scaleX = haloBreath * (1f - 0.12f * dist)
                                            scaleY = haloBreath * (1f - 0.12f * dist)
                                            rotationZ = -cookieSpin * 0.6f + offset * 24f
                                        }
                                        .border(1.5.dp, accent.copy(alpha = 0.32f), outerRingShape),
                                )

                                // Rotating 6-lobed/step scalloped cookie container
                                Box(
                                    Modifier
                                        .size(126.dp)
                                        .graphicsLayer {
                                            val sc = 1f - 0.14f * dist
                                            scaleX = sc
                                            scaleY = sc
                                            rotationZ = cookieSpin + offset * -20f
                                        }
                                        .clip(badgeShape)
                                        .background(badgeFill)
                                        .border(1.5.dp, accent.copy(alpha = 0.45f), badgeShape),
                                )

                                // Upright app logo (Welcome) or crisp icon inside cookie badge
                                if (item.useAppLogo) {
                                    Image(
                                        painter = painterResource(R.drawable.ic_preview_ayx_green),
                                        contentDescription = "WhatsAyX",
                                        contentScale = ContentScale.Crop,
                                        modifier = Modifier
                                            .size(72.dp)
                                            .clip(CircleShape),
                                    )
                                } else {
                                    AyxIcon(
                                        item.icon,
                                        null,
                                        tint = if (dark) Color.White else Color(0xFF141518),
                                        modifier = Modifier.size(48.dp),
                                    )
                                }
                            }

                            Column(
                                Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 24.dp, vertical = 22.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                Text(
                                    Lang.t(item.title),
                                    modifier = Modifier.semantics { heading() },
                                    style = MaterialTheme.typography.headlineSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = txtCol,
                                    textAlign = TextAlign.Center,
                                )
                                Text(
                                    Lang.t(item.body),
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = subCol,
                                    textAlign = TextAlign.Center,
                                )
                            }
                        }
                    }
                }
            }

            // Elongated pill page indicators
            Row(
                Modifier.fillMaxWidth().padding(vertical = 18.dp),
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                onboardPages.forEachIndexed { i, _ ->
                    val active = i == pager.currentPage
                    val dotW by animateDpAsState(
                        targetValue = if (active) 28.dp else 8.dp,
                        animationSpec = spring(dampingRatio = 0.72f, stiffness = 400f),
                        label = "onbDotW",
                    )
                    val dotCol by animateColorAsState(
                        targetValue = if (active) ctaBg else txtCol.copy(alpha = 0.24f),
                        animationSpec = tween(220),
                        label = "onbDotC",
                    )
                    Box(Modifier.height(8.dp).width(dotW).clip(CircleShape).background(dotCol))
                    if (i < last) Spacer(Modifier.width(7.dp))
                }
            }

            // High-contrast full-width pill CTA button
            val src = remember { MutableInteractionSource() }
            val pressed by src.collectIsPressedAsState()
            val scale by animateFloatAsState(
                targetValue = if (pressed) 0.965f else 1f,
                animationSpec = spring(dampingRatio = 0.65f, stiffness = 480f),
                label = "onbBtnScale",
            )
            Box(
                Modifier
                    .padding(bottom = 24.dp)
                    .fillMaxWidth()
                    .height(54.dp)
                    .graphicsLayer { scaleX = scale; scaleY = scale }
                    .clip(CircleShape)
                    .background(ctaBg)
                    .clickable(interactionSource = src, indication = null) {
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
                Row(verticalAlignment = Alignment.CenterVertically) {
                    AnimatedContent(
                        targetState = pager.currentPage < last,
                        transitionSpec = {
                            (slideInHorizontally(tween(220)) { it / 2 } + fadeIn(tween(220)))
                                .togetherWith(slideOutHorizontally(tween(170)) { -it / 2 } + fadeOut(tween(170)))
                        },
                        label = "onbBtnLbl",
                    ) { hasNext ->
                        Text(
                            if (hasNext) Lang.t("Next") else Lang.t("Get started"),
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = ctaFg,
                        )
                    }
                    if (pager.currentPage < last) {
                        Spacer(Modifier.width(8.dp))
                        AyxIcon(
                            Icons.AutoMirrored.Filled.ArrowForward,
                            null,
                            tint = ctaFg,
                            modifier = Modifier.size(19.dp),
                        )
                    }
                }
            }
        }
    }
}
