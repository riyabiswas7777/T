package ayx.whatsapp

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.BugReport
import androidx.compose.material.icons.filled.Chat
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Language
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.RoundedCorner
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Sync
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawOutline
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.flow.collectLatest

// Exact scroll & spring constants from XGram's XgramSettingsHome.kt (Image 6).
private const val TURN_PER_DP = 0.16f
private const val SPIN_OUT_STIFFNESS = 26f

/**
 * Pure-Compose port of XGram's Settings Cards bento grid (Image 6):
 *  - Alternating tonal monochrome cards (dark charcoal, slate, crisp stone)
 *  - Giant cropped M3E watermark shape in upper-right corner turning with page scroll
 *  - Tactile press spring (scale 0.95f, corner 28dp -> 18dp, watermark turn +24°)
 *  - Tall Appearance hero card with live theme dots
 *  - Original WhatsAyX section names, no profile photo in header
 */
@Composable
fun XgramSettingsCardsGrid(
    listState: LazyListState,
    showFeedback: Boolean,
    langName: String,
    onOpen: (String) -> Unit,
) {
    val spin = remember { Animatable(0f) }
    val ctx = LocalContext.current
    val reduce = AyxMotion.isReducedMotion(ctx)
    if (!reduce) {
        LaunchedEffect(listState) {
            snapshotFlow {
                listState.firstVisibleItemIndex * 180f + listState.firstVisibleItemScrollOffset * 0.45f
            }.collectLatest { px ->
                spin.animateTo(
                    targetValue = px * TURN_PER_DP,
                    animationSpec = spring(Spring.DampingRatioNoBouncy, SPIN_OUT_STIFFNESS),
                )
            }
        }
    }

    Column(
        Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        // Row 1: Tall Appearance hero card + General / UI stacked right column
        CardPairRow(196.dp) {
            BentoCard(
                icon = Icons.Filled.Palette,
                title = "Appearance",
                sub = "Theme, font, motion",
                badgeShape = XgramBadgeShape.COOKIE_9,
                tone = 1,
                spin = spin,
                reduce = reduce,
                modifier = Modifier.weight(1f).fillMaxHeight(),
                middle = { BentoThemeDots() },
                onClick = { onOpen("appearance") },
            )
            Column(
                Modifier.weight(1f).fillMaxHeight(),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                BentoCard(
                    icon = Icons.Filled.Tune,
                    title = "General",
                    sub = null,
                    badgeShape = XgramBadgeShape.CLOVER_4,
                    tone = 0,
                    spin = spin,
                    reduce = reduce,
                    modifier = Modifier.fillMaxWidth().heightIn(min = 94.dp),
                    onClick = { onOpen("general") },
                )
                BentoCard(
                    icon = Icons.Filled.RoundedCorner,
                    title = "UI",
                    sub = null,
                    badgeShape = XgramBadgeShape.COOKIE_6,
                    tone = 2,
                    spin = spin,
                    reduce = reduce,
                    modifier = Modifier.fillMaxWidth().weight(1f),
                    onClick = { onOpen("ui") },
                )
            }
        }
        // Row 2: Wide AI Assistant card
        BentoCard(
            icon = Icons.Filled.AutoAwesome,
            title = "AI Assistant",
            sub = "AI replies, groups and language",
            badgeShape = XgramBadgeShape.COOKIE_12,
            tone = 0,
            spin = spin,
            reduce = reduce,
            modifier = Modifier.fillMaxWidth().heightIn(min = 96.dp),
            onClick = { onOpen("ai") },
        )
        // Row 3: Chat | Language
        CardPairRow(94.dp) {
            BentoCard(
                icon = Icons.Filled.Chat,
                title = "Chat",
                sub = null,
                badgeShape = XgramBadgeShape.PENTAGON,
                tone = 2,
                spin = spin,
                reduce = reduce,
                modifier = Modifier.weight(1f).fillMaxHeight(),
                onClick = { onOpen("chat") },
            )
            BentoCard(
                icon = Icons.Filled.Language,
                title = "Language",
                sub = langName,
                badgeShape = XgramBadgeShape.SUNNY,
                tone = 1,
                spin = spin,
                reduce = reduce,
                modifier = Modifier.weight(1f).fillMaxHeight(),
                onClick = { onOpen("language") },
            )
        }
        // Row 4: Sync | Broadcast
        CardPairRow(94.dp) {
            BentoCard(
                icon = Icons.Filled.Sync,
                title = "Sync",
                sub = null,
                badgeShape = XgramBadgeShape.COOKIE_4,
                tone = 1,
                spin = spin,
                reduce = reduce,
                modifier = Modifier.weight(1f).fillMaxHeight(),
                onClick = { onOpen("sync") },
            )
            BentoCard(
                icon = Icons.Filled.Share,
                title = "Broadcast",
                sub = null,
                badgeShape = XgramBadgeShape.SOFT_BURST,
                tone = 2,
                spin = spin,
                reduce = reduce,
                modifier = Modifier.weight(1f).fillMaxHeight(),
                onClick = { onOpen("broadcast") },
            )
        }
        // Row 5: About | Support Development
        CardPairRow(94.dp) {
            BentoCard(
                icon = Icons.Filled.Info,
                title = "About",
                sub = null,
                badgeShape = XgramBadgeShape.COOKIE_6,
                tone = 0,
                spin = spin,
                reduce = reduce,
                modifier = Modifier.weight(1f).fillMaxHeight(),
                onClick = { onOpen("about") },
            )
            BentoCard(
                icon = Icons.Filled.Favorite,
                title = "Support Development",
                sub = null,
                badgeShape = XgramBadgeShape.COOKIE_12,
                tone = 2,
                spin = spin,
                reduce = reduce,
                modifier = Modifier.weight(1f).fillMaxHeight(),
                onClick = { onOpen("support") },
            )
        }
        if (showFeedback) {
            BentoCard(
                icon = Icons.Filled.BugReport,
                title = "Feedback",
                sub = "Upload screenshot and report an issue to AyX",
                badgeShape = XgramBadgeShape.CLOVER_4,
                tone = 0,
                spin = spin,
                reduce = reduce,
                modifier = Modifier.fillMaxWidth().heightIn(min = 88.dp),
                onClick = { onOpen("feedback") },
            )
        }
    }
}

@Composable
private fun CardPairRow(minHeight: Dp, content: @Composable RowScope.() -> Unit) {
    Row(
        Modifier.fillMaxWidth().height(IntrinsicSize.Max).heightIn(min = minHeight),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        content = content,
    )
}

@Composable
private fun BentoThemeDots() {
    val scheme = MaterialTheme.colorScheme
    Row(horizontalArrangement = Arrangement.spacedBy((-6).dp)) {
        listOf(Color.White, Color(0xFFCBCED3), scheme.primary).forEach { dot ->
            Box(
                Modifier
                    .size(26.dp)
                    .background(Color.Black.copy(alpha = 0.22f), CircleShape)
                    .padding(2.dp)
                    .background(dot, CircleShape),
            )
        }
    }
}

@Composable
private fun BentoCard(
    icon: ImageVector,
    title: String,
    sub: String?,
    badgeShape: XgramBadgeShape,
    tone: Int,
    spin: Animatable<Float, *>,
    reduce: Boolean,
    modifier: Modifier,
    middle: (@Composable () -> Unit)? = null,
    onClick: () -> Unit,
) {
    val dark = MaterialTheme.colorScheme.surface.luminance() < 0.5f
    val (container, content) = if (dark) {
        when (tone % 3) {
            1 -> Color(0xFF6B6D72) to Color(0xFFFFFFFF) // medium slate (Appearance / Language / Sync)
            2 -> Color(0xFFDADCDF) to Color(0xFF141517) // crisp stone (UI / Chat / Broadcast / Support)
            else -> Color(0xFF3E4044) to Color(0xFFF3F4F6) // charcoal (General / AI / About / Feedback)
        }
    } else {
        when (tone % 3) {
            1 -> Color(0xFFCFD4DC) to Color(0xFF15181C)
            2 -> Color(0xFF1F2227) to Color(0xFFFFFFFF)
            else -> Color(0xFFEAECEF) to Color(0xFF15181C)
        }
    }
    val tint = lerp(container, content, 0.14f)
    val backdrop = lerp(container, content, 0.10f)
    val shape = remember(badgeShape) { xgramBadgeShape(badgeShape) }
    val source = remember { MutableInteractionSource() }
    val pressed by source.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed) 0.95f else 1f,
        animationSpec = spring(dampingRatio = 0.72f, stiffness = 500f),
        label = "bentoScale",
    )
    val corner by animateDpAsState(
        targetValue = if (pressed) 18.dp else 28.dp,
        animationSpec = spring(dampingRatio = 0.75f, stiffness = 460f),
        label = "bentoCorner",
    )
    val turn by animateFloatAsState(
        targetValue = if (pressed) 24f else 0f,
        animationSpec = spring(dampingRatio = 0.7f, stiffness = 280f),
        label = "bentoTurn",
    )

    Box(
        modifier
            .graphicsLayer { scaleX = scale; scaleY = scale }
            .clip(RoundedCornerShape(corner.coerceAtLeast(0.dp)))
            .background(container)
            .drawWithCache {
                val d = 116.dp.toPx()
                val outline = shape.createOutline(Size(d, d), layoutDirection, this)
                val x = if (layoutDirection == LayoutDirection.Rtl) -d * 0.4f else size.width - d * 0.6f
                val y = -d * 0.38f
                onDrawBehind {
                    translate(x, y) {
                        rotate(if (reduce) 0f else spin.value + turn, Offset(d * 0.5f, d * 0.5f)) {
                            drawOutline(outline, backdrop)
                        }
                    }
                }
            }
            .clickable(interactionSource = source, indication = LocalIndication.current, role = Role.Button, onClick = onClick),
    ) {
        Column(
            Modifier
                .fillMaxWidth()
                .fillMaxHeight()
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.SpaceBetween,
        ) {
            Box(
                Modifier.size(40.dp).background(tint, shape),
                contentAlignment = Alignment.Center,
            ) {
                AyxIcon(icon, null, tint = content, modifier = Modifier.size(22.dp))
            }
            if (middle != null) {
                middle()
            }
            Column(Modifier.padding(top = 8.dp)) {
                Text(
                    Lang.t(title),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = content,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                if (!sub.isNullOrEmpty()) {
                    Text(
                        Lang.t(sub),
                        style = MaterialTheme.typography.bodySmall,
                        color = content.copy(alpha = 0.80f),
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
    }
}
