package ayx.whatsapp

import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.Check
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp

/**
 * Settings → Appearance screen.
 *
 * Shows the four styles as selectable cards with live mini previews.
 * Selection applies immediately via [ThemeStore.setAppearanceStyle] and
 * persists across restarts (SharedPreferences).
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AyxAppearanceScreen(onBack: () -> Unit) {
    var previewId by remember { mutableStateOf(ThemeStore.appearanceStyle) }
    val activeTheme = ayxThemeById(ThemeStore.appearanceStyle)
    val ctx = LocalContext.current
    var currentIconId by remember { mutableStateOf(AppIconManager.getCurrentIcon(ctx).id) }

    val statusTop = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
    val navBottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
    val headerBackdrop = rememberAyxChromeBackdropState()

    Box(Modifier.fillMaxSize().background(activeTheme.colors.background)) {
        Box(
            Modifier.fillMaxSize().ayxTopBlur(
                stripHeight = statusTop + 78.dp,
                enabled = ChatStyle.headerBackgroundBlurDp.value > 0,
                maxRadius = ayxHeaderBackgroundBlurRadiusDp(),
                backdropState = headerBackdrop,
                backdropCaptureEnabled = ChatStyle.headerBackgroundBlurDp.value > 0 ||
                    ChatStyle.roundedBoxBlurDp.value > 0 ||
                    AyxNaviSettings.liquidGlass.value,
                backdropBackground = activeTheme.colors.background,
            ),
        ) {
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(
                top = statusTop + 72.dp,
                bottom = navBottom + 24.dp,
                start = 16.dp,
                end = 16.dp,
            ),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            item { Spacer(Modifier.height(4.dp)) }
            // v298: App Icon picker — 3-column grid above the theme cards.
            item {
                Text(
                    Lang.t("App Icon"),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = activeTheme.colors.onSurface,
                )
                Text(
                    Lang.t("Shown on your home screen"),
                    style = MaterialTheme.typography.bodySmall,
                    color = activeTheme.colors.textSecondary,
                )
                Spacer(Modifier.height(10.dp))
            }
            items(AppIconManager.ICONS.chunked(3)) { row ->
                Row(
                    Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    row.forEach { icon ->
                        AppIconCell(
                            icon = icon,
                            selected = currentIconId == icon.id,
                            activeTheme = activeTheme,
                            modifier = Modifier.weight(1f),
                            onClick = {
                                currentIconId = icon.id
                                AppIconManager.setIcon(ctx, icon.id)
                            },
                        )
                    }
                    // keep the last row's cells the same width as a full row
                    repeat(3 - row.size) { Spacer(Modifier.weight(1f)) }
                }
            }
            item { Spacer(Modifier.height(8.dp)) }
            items(AyxThemes) { theme ->
                val selected = previewId == theme.id
                val borderWidth by animateDpAsState(
                    if (selected) 2.dp else 0.dp, tween(200), label = "sel-border"
                )
                AyxCard(
                    modifier = Modifier
                        .fillMaxWidth()
                        .border(
                            borderWidth,
                            activeTheme.colors.primary,
                            RoundedCornerShape(activeTheme.shapes.cardCorner)
                        ),
                    onClick = {
                        previewId = theme.id
                        ThemeStore.appearanceStyle = (theme.id)
                    },
                ) {
                    Column(Modifier.padding(14.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            ThemeMiniPreview(theme, Modifier.weight(1f))
                            if (selected) {
                                Box(
                                    Modifier
                                        .size(28.dp)
                                        .clip(CircleShape)
                                        .background(activeTheme.colors.primary),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    AyxIcon(
                                        Icons.Default.Check, "Selected",
                                        tint = activeTheme.colors.onPrimary,
                                        modifier = Modifier.size(18.dp),
                                    )
                                }
                            }
                        }
                        Spacer(Modifier.height(10.dp))
                        Text(
                            theme.name,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = activeTheme.colors.onSurface,
                        )
                        Text(
                            theme.description,
                            style = MaterialTheme.typography.bodySmall,
                            color = activeTheme.colors.textSecondary,
                        )
                    }
                }
            }
            item {
                Spacer(Modifier.height(4.dp))
                AyxButton(
                    text = Lang.t("Restore Default Appearance"),
                    onClick = {
                        previewId = "neumorphism"
                        ThemeStore.appearanceStyle = ("neumorphism")
                    },
                    modifier = Modifier.fillMaxWidth(),
                )
                Spacer(Modifier.height(24.dp))
            }
        }
        }
        CompositionLocalProvider(LocalAyxChromeBackdrop provides headerBackdrop) {
            AyxFloatingHeader(
                leading = {
                    AyxGlassCircle(onClick = onBack) {
                        AyxIcon(Icons.Default.ArrowBack, "Back", tint = activeTheme.colors.onSurface)
                    }
                },
                center = {
                    Text(
                        Lang.t("Appearance"),
                        fontWeight = FontWeight.Bold,
                        color = activeTheme.colors.onSurface,
                        maxLines = 1,
                    )
                },
                trailing = { Spacer(Modifier.size(44.dp)) },
            )
        }
    }
}

/**
 * Mini live preview: chat row + bubbles + composer in the given theme's tokens.
 */
@Composable
private fun ThemeMiniPreview(theme: AyxTheme, modifier: Modifier = Modifier) {
    val bubbleShape = RoundedCornerShape(theme.shapes.bubbleCorner)
    Column(
        modifier
            .clip(RoundedCornerShape(theme.shapes.cardCorner))
            .background(theme.colors.background)
            .padding(10.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        // chat row
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                Modifier
                    .size(30.dp)
                    .clip(CircleShape)
                    .background(theme.colors.surfaceVariant)
            )
            Spacer(Modifier.width(8.dp))
            Column(Modifier.weight(1f)) {
                Box(
                    Modifier
                        .fillMaxWidth(0.5f)
                        .height(8.dp)
                        .clip(RoundedCornerShape(4.dp))
                        .background(theme.colors.onSurface.copy(alpha = 0.75f))
                )
                Spacer(Modifier.height(4.dp))
                Box(
                    Modifier
                        .fillMaxWidth(0.7f)
                        .height(7.dp)
                        .clip(RoundedCornerShape(4.dp))
                        .background(theme.colors.textSecondary.copy(alpha = 0.5f))
                )
            }
        }
        // received bubble
        Box(
            Modifier
                .clip(bubbleShape)
                .background(theme.colors.bubbleReceived)
                .padding(horizontal = 10.dp, vertical = 7.dp)
        ) {
            Box(
                Modifier
                    .width(90.dp)
                    .height(8.dp)
                    .clip(RoundedCornerShape(4.dp))
                    .background(theme.colors.onBubbleReceived.copy(alpha = 0.8f))
            )
        }
        // sent bubble
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
            Box(
                Modifier
                    .clip(bubbleShape)
                    .background(theme.colors.bubbleSent)
                    .padding(horizontal = 10.dp, vertical = 7.dp)
            ) {
                Box(
                    Modifier
                        .width(70.dp)
                        .height(8.dp)
                        .clip(RoundedCornerShape(4.dp))
                        .background(theme.colors.onBubbleSent.copy(alpha = 0.8f))
                )
            }
        }
        // composer
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                Modifier
                    .weight(1f)
                    .height(28.dp)
                    .clip(RoundedCornerShape(theme.shapes.cornerFull))
                    .background(theme.colors.inputBackground)
                    .border(
                        1.dp,
                        theme.colors.border.copy(alpha = 0.6f),
                        RoundedCornerShape(theme.shapes.cornerFull)
                    )
            )
            Spacer(Modifier.width(6.dp))
            Box(
                Modifier
                    .size(28.dp)
                    .clip(CircleShape)
                    .background(theme.colors.primary)
            )
        }
        // nav hint
        Row(
            Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceEvenly,
        ) {
            repeat(4) { i ->
                Box(
                    Modifier
                        .size(10.dp)
                        .clip(CircleShape)
                        .background(
                            if (i == 0) theme.colors.primary
                            else theme.colors.textDisabled.copy(alpha = 0.4f)
                        )
                )
            }
        }
    }
}

/**
 * One cell of the App Icon picker grid: preview image + name below.
 * Selected cell gets the primary border + check badge, like the theme cards.
 */
@Composable
private fun AppIconCell(
    icon: AppIcon,
    selected: Boolean,
    activeTheme: AyxTheme,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
) {
    val borderWidth by animateDpAsState(
        if (selected) 2.dp else 0.dp, tween(200), label = "icon-sel-border"
    )
    Column(
        modifier
            .clip(RoundedCornerShape(16.dp))
            .border(
                borderWidth,
                activeTheme.colors.primary,
                RoundedCornerShape(16.dp),
            )
            .clickable(onClick = onClick)
            .padding(10.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box(Modifier.size(64.dp)) {
            Image(
                painter = painterResource(icon.previewRes),
                contentDescription = icon.name,
                modifier = Modifier
                    .fillMaxSize()
                    .clip(RoundedCornerShape(16.dp)),
                contentScale = ContentScale.Crop,
            )
            if (selected) {
                Box(
                    Modifier
                        .size(22.dp)
                        .clip(CircleShape)
                        .background(activeTheme.colors.primary)
                        .align(Alignment.TopEnd),
                    contentAlignment = Alignment.Center,
                ) {
                    AyxIcon(
                        Icons.Default.Check, "Selected",
                        tint = activeTheme.colors.onPrimary,
                        modifier = Modifier.size(14.dp),
                    )
                }
            }
        }
        Spacer(Modifier.height(6.dp))
        Text(
            icon.name,
            style = MaterialTheme.typography.bodySmall,
            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
            color = activeTheme.colors.onSurface,
            textAlign = TextAlign.Center,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

/**
 * v299: Public, Material-themed App Icon picker — the v298 picker lived in
 * the orphaned [AyxAppearanceScreen] (defined but never called), so it never
 * appeared in the app. This is the same picker (subtitle + 3-column grid of
 * [AppIconCellMaterial]) rebuilt on MaterialTheme.colorScheme so it renders
 * correctly inside MainActivity's Appearance hub (which is Material-themed,
 * not AyxTheme). The "App Icon" section title comes from the wrapping
 * SettingsGroup("App Icon"), so it is not rendered again here (the Settings
 * "Status" group follows the same pattern: group title outside, description
 * + grid inside).
 *
 * Reuses [AppIconManager] (ICONS, getCurrentIcon, setIcon) — no change to
 * the manager or the manifest aliases.
 */
@Composable
fun AppIconPicker() {
    val ctx = LocalContext.current
    var currentIconId by remember { mutableStateOf(AppIconManager.getCurrentIcon(ctx).id) }
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text(
            Lang.t("Shown on your home screen"),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        for (row in AppIconManager.ICONS.chunked(3)) {
            Row(
                Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                row.forEach { icon ->
                    AppIconCellMaterial(
                        icon = icon,
                        selected = currentIconId == icon.id,
                        modifier = Modifier.weight(1f),
                        onClick = {
                            currentIconId = icon.id
                            AppIconManager.setIcon(ctx, icon.id)
                        },
                    )
                }
                // keep the last row's cells the same width as a full row
                repeat(3 - row.size) { Spacer(Modifier.weight(1f)) }
            }
        }
    }
}

/**
 * One cell of the App Icon picker grid (Material-themed twin of [AppIconCell]):
 * preview image + name below. Selected cell gets the primary border + check
 * badge. Uses MaterialTheme.colorScheme — the AyxTheme version is for the
 * orphaned AyxAppearanceScreen only.
 */
@Composable
private fun AppIconCellMaterial(
    icon: AppIcon,
    selected: Boolean,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
) {
    val borderWidth by animateDpAsState(
        if (selected) 2.dp else 0.dp, tween(200), label = "icon-sel-border"
    )
    Column(
        modifier
            .clip(RoundedCornerShape(16.dp))
            .border(
                borderWidth,
                MaterialTheme.colorScheme.primary,
                RoundedCornerShape(16.dp),
            )
            .clickable(onClick = onClick)
            .padding(10.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box(Modifier.size(64.dp)) {
            Image(
                painter = painterResource(icon.previewRes),
                contentDescription = icon.name,
                modifier = Modifier
                    .fillMaxSize()
                    .clip(RoundedCornerShape(16.dp)),
                contentScale = ContentScale.Crop,
            )
            if (selected) {
                Box(
                    Modifier
                        .size(22.dp)
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.primary)
                        .align(Alignment.TopEnd),
                    contentAlignment = Alignment.Center,
                ) {
                    AyxIcon(
                        Icons.Default.Check, "Selected",
                        tint = MaterialTheme.colorScheme.onPrimary,
                        modifier = Modifier.size(14.dp),
                    )
                }
            }
        }
        Spacer(Modifier.height(6.dp))
        Text(
            icon.name,
            style = MaterialTheme.typography.bodySmall,
            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
            color = MaterialTheme.colorScheme.onSurface,
            textAlign = TextAlign.Center,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}
