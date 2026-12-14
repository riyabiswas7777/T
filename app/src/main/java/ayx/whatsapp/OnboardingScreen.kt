package ayx.whatsapp

import android.content.Context
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Done
import androidx.compose.material.icons.filled.Forum
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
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
import kotlinx.coroutines.launch
import kotlin.math.absoluteValue

/**
 * First-launch onboarding, Telegram intro style: swipe pages with a big
 * morphing icon (scale/rotate/fade driven by the pager offset, circle
 * colour lerps between pages while swiping), title, description, animated
 * dots and a full-width bottom button. Shown once, before the privacy
 * gate; existing users who already agreed never see it.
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

    Box(
        Modifier.fillMaxSize().background(colors.background).safeDrawingPadding(),
        contentAlignment = Alignment.TopCenter,
    ) {
        Column(Modifier.widthIn(max = 600.dp).fillMaxSize()) {
            Row(Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp)) {
                Spacer(Modifier.weight(1f))
                if (pager.currentPage < last) {
                    Text(
                        "Skip",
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
                Column(
                    Modifier.fillMaxSize().padding(horizontal = 36.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center,
                ) {
                    Box(
                        Modifier.size(148.dp)
                            .graphicsLayer {
                                val s = 1f - 0.35f * dist
                                scaleX = s
                                scaleY = s
                                rotationZ = offset * -28f
                                alpha = 1f - 0.55f * dist
                                translationX = offset * size.width * 0.35f
                            }
                            .background(morphColor.copy(alpha = 0.16f), CircleShape),
                        contentAlignment = Alignment.Center,
                    ) {
                        Box(
                            Modifier.size(108.dp).background(morphColor, CircleShape),
                            contentAlignment = Alignment.Center,
                        ) {
                            AyxIcon(
                                item.icon, null,
                                tint = Color.White,
                                modifier = Modifier.size(54.dp),
                            )
                        }
                    }
                    Spacer(Modifier.height(40.dp))
                    Column(
                        Modifier.graphicsLayer {
                            alpha = 1f - dist
                            translationX = offset * size.width * 0.55f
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
                        targetValue = if (active) 26.dp else 8.dp,
                        animationSpec = tween(300),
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

            Button(
                onClick = {
                    if (pager.currentPage < last) {
                        scope.launch {
                            pager.animateScrollToPage(
                                pager.currentPage + 1,
                                animationSpec = tween(420),
                            )
                        }
                    } else {
                        onDone()
                    }
                },
                modifier = Modifier.padding(horizontal = 24.dp).padding(bottom = 28.dp)
                    .fillMaxWidth().heightIn(min = 56.dp),
                shape = uiShapeFor(16),
                colors = ButtonDefaults.buttonColors(
                    containerColor = buttonColor,
                    contentColor = Color.White,
                ),
            ) {
                Text(
                    if (pager.currentPage < last) "Next" else "Start Messaging",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                )
            }
        }
    }
}
