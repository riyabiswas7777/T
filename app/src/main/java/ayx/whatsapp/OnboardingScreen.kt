package ayx.whatsapp

import android.content.Context
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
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
import androidx.compose.foundation.Canvas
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
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.Done
import androidx.compose.material.icons.filled.Forum
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.absoluteValue
import kotlin.math.cos
import kotlin.math.sin

/**
 * First-launch onboarding, Telegram intro style: swipe pages with a big
 * morphing icon (scale/rotate/fade driven by the pager offset, circle and
 * background glow colours lerp between pages while swiping, Telegram's
 * intro colour transition), a springy entrance pop when a page settles,
 * a gentle idle float with orbiting dots, staggered title/body rise,
 * animated dots and a premium gradient bottom button. Shown once,
 * before the privacy gate; existing users who already agreed never see it.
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
    val icon: ImageVector,
    val color: Color,
    val title: String,
    val body: String,
)

private val onboardPages = listOf(
    OnboardPage(
        Icons.Filled.Forum,
        Color(0xFF25D366),
        "WhatsAyX",
        "An official WhatsApp Web linked device through web.whatsapp.com. " +
            "WhatsApp sees a regular WhatsApp Web session, so there is zero ban risk on linking and normal use.",
    ),
    OnboardPage(
        Icons.Filled.PhotoLibrary,
        Color(0xFF2AABEE),
        "Original Quality",
        "Upload status, photos and videos in original high quality. " +
            "Keep the detail, share the moment — no blurry compression.",
    ),
    OnboardPage(
        Icons.Filled.VisibilityOff,
        Color(0xFF8774E1),
        "Freeze Last Seen",
        "Your last seen stays frozen for everyone and you never show online, " +
            "while contacts' last seen still shows to you.",
    ),
    OnboardPage(
        Icons.Filled.Done,
        Color(0xFF0FB5A8),
        "Single Tick Mode",
        "Everyone sees only one tick — on your messages and on their own messages to you. " +
            "Never two ticks, never blue, even after you open the chat and reply.",
    ),
    OnboardPage(
        Icons.Filled.Search,
        Color(0xFFF59E0B),
        "Find Anything Fast",
        "A brand new Status UI with name search, and Settings search that opens " +
            "any setting directly with a highlight.",
    ),
)

@Composable
fun OnboardingGate(onDone: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    val pager = rememberPagerState(pageCount = { onboardPages.size })
    val last = onboardPages.lastIndex

    // Same gateway pre-warm as the privacy gate, so onboarding + policy
    // time covers node extraction/boot and login opens without the wait.
    LaunchedEffect(Unit) {
        kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
            runCatching { NodeRuntime.ensureStarted(ctx.applicationContext) }
        }
        AyxSync.refreshConfigAsync(ctx)
    }

    // Circle/background colour morphs between pages while swiping, like
    // Telegram's intro icon colour transition.
    val scrollPos = pager.currentPage + pager.currentPageOffsetFraction
    val fromIdx = scrollPos.toInt().coerceIn(0, last)
    val toIdx = (fromIdx + 1).coerceAtMost(last)
    val morphColor = lerp(
        onboardPages[fromIdx].color,
        onboardPages[toIdx].color,
        (scrollPos - fromIdx).coerceIn(0f, 1f),
    )
    val buttonColor by animateColorAsState(
        targetValue = onboardPages[pager.currentPage].color,
        animationSpec = tween(350),
        label = "onboardButton",
    )

    // Idle motion: slow breathing float + orbiting dots, Telegram-sticker feel.
    val idle = rememberInfiniteTransition(label = "onboardIdle")
    val floatPhase by idle.animateFloat(
        initialValue = 0f,
        targetValue = (2 * Math.PI).toFloat(),
        animationSpec = infiniteRepeatable(tween(3600, easing = LinearEasing), RepeatMode.Restart),
        label = "onboardFloat",
    )
    val pulse by idle.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(2400, easing = FastOutSlowInEasing), RepeatMode.Reverse),
        label = "onboardPulse",
    )

    Box(
        Modifier.fillMaxSize().background(colors.background).safeDrawingPadding(),
        contentAlignment = Alignment.TopCenter,
    ) {
        // Soft radial glow in the page colour, morphing with the swipe —
        // the screen is never flat black like the old build.
        Canvas(Modifier.fillMaxSize()) {
            val centre = Offset(size.width / 2f, size.height * 0.40f)
            val radius = size.maxDimension * 0.72f
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        morphColor.copy(alpha = 0.20f),
                        morphColor.copy(alpha = 0.07f),
                        Color.Transparent,
                    ),
                    center = centre,
                    radius = radius,
                ),
                radius = radius,
                center = centre,
            )
            // Faint decorative rings drifting opposite the swipe (parallax).
            val drift = -pager.currentPageOffsetFraction * 26f
            listOf(0.16f to 0.14f, 0.86f to 0.24f, 0.78f to 0.68f, 0.12f to 0.74f)
                .forEachIndexed { i, (fx, fy) ->
                    val r = (14 + i * 9).dp.toPx() * (1f + 0.10f * pulse)
                    drawCircle(
                        color = morphColor.copy(alpha = 0.10f),
                        radius = r,
                        center = Offset(size.width * fx + drift, size.height * fy + sin(floatPhase + i) * 8f),
                    )
                }
        }

        Column(Modifier.widthIn(max = 600.dp).fillMaxSize()) {
            Row(Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp)) {
                Spacer(Modifier.weight(1f))
                if (pager.currentPage < last) {
                    Text(
                        Lang.t("Skip"),
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.SemiBold,
                        color = colors.onSurfaceVariant,
                        modifier = Modifier.clip(uiShapeFor(12))
                            .clickable { onDone() }
                            .padding(horizontal = 14.dp, vertical = 8.dp),
                    )
                }
            }

            HorizontalPager(state = pager, modifier = Modifier.weight(1f).fillMaxWidth()) { page ->
                val item = onboardPages[page]
                // Telegram-style icon morph: the icon scales, rotates and
                // fades with the swipe, text slides in behind it.
                val offset = (pager.currentPage - page) + pager.currentPageOffsetFraction
                val dist = offset.absoluteValue.coerceIn(0f, 1f)

                // Springy entrance pop each time this page becomes current.
                var entered by remember(page) { mutableStateOf(false) }
                LaunchedEffect(pager.currentPage) {
                    if (pager.currentPage == page) {
                        entered = false
                        delay(30)
                        entered = true
                    }
                }
                val pop by animateFloatAsState(
                    targetValue = if (entered) 1f else 0.72f,
                    animationSpec = spring(dampingRatio = 0.55f, stiffness = 260f),
                    label = "onboardPop",
                )
                val rise by animateFloatAsState(
                    targetValue = if (entered) 1f else 0f,
                    animationSpec = tween(520, easing = FastOutSlowInEasing),
                    label = "onboardRise",
                )

                Column(
                    Modifier.fillMaxSize().padding(horizontal = 36.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center,
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        // Pulsing halo rings behind the icon.
                        Box(
                            Modifier.size(196.dp)
                                .graphicsLayer {
                                    val s = (1f + 0.07f * pulse) * pop
                                    scaleX = s
                                    scaleY = s
                                    alpha = (1f - dist) * (0.55f + 0.45f * pulse)
                                    translationX = offset * size.width * 0.35f
                                }
                                .background(morphColor.copy(alpha = 0.08f), CircleShape),
                        )
                        Box(
                            Modifier.size(158.dp)
                                .graphicsLayer {
                                    val s = (1f - 0.30f * dist) * pop
                                    scaleX = s
                                    scaleY = s
                                    rotationZ = offset * -28f
                                    alpha = 1f - 0.55f * dist
                                    translationX = offset * size.width * 0.35f
                                    translationY = sin(floatPhase) * 7f * (1f - dist)
                                }
                                .background(morphColor.copy(alpha = 0.16f), CircleShape),
                            contentAlignment = Alignment.Center,
                        ) {
                            Box(
                                Modifier.size(114.dp)
                                    .shadow(18.dp, CircleShape, clip = false)
                                    .background(
                                        Brush.linearGradient(
                                            listOf(
                                                lerp(morphColor, Color.White, 0.22f),
                                                morphColor,
                                                lerp(morphColor, Color.Black, 0.14f),
                                            ),
                                        ),
                                        CircleShape,
                                    ),
                                contentAlignment = Alignment.Center,
                            ) {
                                AyxIcon(
                                    item.icon, null,
                                    tint = Color.White,
                                    modifier = Modifier.size(56.dp),
                                )
                            }
                        }
                        // Orbiting dots around the icon.
                        Canvas(
                            Modifier.size(196.dp).graphicsLayer {
                                alpha = 1f - dist
                                translationX = offset * size.width * 0.35f
                            },
                        ) {
                            val c = Offset(size.width / 2f, size.height / 2f)
                            val orbitR = size.width / 2f - 4.dp.toPx()
                            for (i in 0 until 3) {
                                val a = floatPhase * 0.55f + i * (2f * Math.PI.toFloat() / 3f)
                                drawCircle(
                                    color = morphColor.copy(alpha = 0.75f),
                                    radius = (3.5f + i).dp.toPx(),
                                    center = Offset(c.x + cos(a) * orbitR, c.y + sin(a) * orbitR),
                                )
                            }
                        }
                    }
                    Spacer(Modifier.height(42.dp))
                    Column(
                        Modifier.graphicsLayer {
                            alpha = (1f - dist) * rise
                            translationX = offset * size.width * 0.55f
                            translationY = (1f - rise) * 34f
                        },
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        Text(
                            item.title,
                            modifier = Modifier.semantics { heading() },
                            style = MaterialTheme.typography.headlineMedium,
                            fontWeight = FontWeight.Bold,
                            textAlign = TextAlign.Center,
                        )
                        Spacer(Modifier.height(14.dp))
                        Text(
                            item.body,
                            style = MaterialTheme.typography.bodyLarge,
                            color = colors.onSurfaceVariant,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.graphicsLayer {
                                alpha = rise
                                translationY = (1f - rise) * 22f
                            },
                        )
                    }
                }
            }

            // Animated dots: active dot stretches into a pill.
            Row(
                Modifier.fillMaxWidth().padding(vertical = 18.dp),
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                onboardPages.forEachIndexed { i, _ ->
                    val active = i == pager.currentPage
                    val dotWidth by animateDpAsState(
                        targetValue = if (active) 28.dp else 8.dp,
                        animationSpec = spring(dampingRatio = 0.7f, stiffness = 380f),
                        label = "onboardDot",
                    )
                    val dotColor by animateColorAsState(
                        targetValue = if (active) morphColor else colors.outlineVariant,
                        animationSpec = tween(300),
                        label = "onboardDotColor",
                    )
                    Box(
                        Modifier.height(8.dp).width(dotWidth)
                            .clip(CircleShape).background(dotColor),
                    )
                    if (i < last) Spacer(Modifier.width(7.dp))
                }
            }

            // Premium bottom button: colour-morphing gradient pill with a
            // soft coloured shadow, press squeeze and a nudging arrow.
            val interaction = remember { MutableInteractionSource() }
            val pressed by interaction.collectIsPressedAsState()
            val pressScale by animateFloatAsState(
                targetValue = if (pressed) 0.965f else 1f,
                animationSpec = spring(dampingRatio = 0.6f, stiffness = 500f),
                label = "onboardPress",
            )
            val arrowNudge = if (pager.currentPage < last) sin(floatPhase * 1.6f) * 3f else 0f
            Box(
                Modifier.padding(horizontal = 24.dp).padding(bottom = 28.dp)
                    .fillMaxWidth().height(58.dp)
                    .graphicsLayer { scaleX = pressScale; scaleY = pressScale }
                    .shadow(16.dp, RoundedCornerShape(29.dp), clip = false)
                    .clip(RoundedCornerShape(29.dp))
                    .background(
                        Brush.horizontalGradient(
                            listOf(
                                lerp(buttonColor, Color.White, 0.16f),
                                buttonColor,
                                lerp(buttonColor, Color.Black, 0.12f),
                            ),
                        ),
                    )
                    .clickable(interactionSource = interaction, indication = null) {
                        if (pager.currentPage < last) {
                            scope.launch {
                                pager.animateScrollToPage(
                                    pager.currentPage + 1,
                                    animationSpec = tween(460, easing = FastOutSlowInEasing),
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
                            (slideInHorizontally(tween(260)) { it / 2 } + fadeIn(tween(260)))
                                .togetherWith(slideOutHorizontally(tween(200)) { -it / 2 } + fadeOut(tween(200)))
                        },
                        label = "onboardButtonLabel",
                    ) { hasNext ->
                        Text(
                            if (hasNext) Lang.t("Next") else Lang.t("Start Messaging"),
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = Color.White,
                        )
                    }
                    if (pager.currentPage < last) {
                        Spacer(Modifier.width(8.dp))
                        AyxIcon(
                            Icons.AutoMirrored.Filled.ArrowForward, null,
                            tint = Color.White,
                            modifier = Modifier.size(20.dp).offset(x = arrowNudge.dp),
                        )
                    }
                }
            }
        }
    }
}
