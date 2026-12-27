package ayx.whatsapp

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.drawable.Drawable
import android.net.Uri
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material.icons.filled.SystemUpdate
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

object AyxWhatsNewPrefs {
    private const val PREF = "ayx_session_meta"
    private const val KEY_SEEN_VER = "last_seen_version_code"

    /** Returns true if the installed app was upgraded since the user last saw the preview. */
    fun shouldShowAfterUpdate(ctx: Context): Boolean {
        val prefs = ctx.getSharedPreferences(PREF, Context.MODE_PRIVATE)
        val cur = BuildConfig.VERSION_CODE
        val prev = prefs.getInt(KEY_SEEN_VER, -1)
        if (prev < 0) {
            // Track fresh installs without interrupting first onboarding; next update shows preview.
            prefs.edit().putInt(KEY_SEEN_VER, cur).apply()
            return false
        }
        return cur > prev
    }

    fun markSeen(ctx: Context) {
        ctx.getSharedPreferences(PREF, Context.MODE_PRIVATE)
            .edit()
            .putInt(KEY_SEEN_VER, BuildConfig.VERSION_CODE)
            .apply()
    }
}

private fun drawableToImageBitmap(d: Drawable, sizePx: Int = 160): ImageBitmap {
    val bmp = Bitmap.createBitmap(sizePx, sizePx, Bitmap.Config.ARGB_8888)
    val canvas = Canvas(bmp)
    d.setBounds(0, 0, sizePx, sizePx)
    d.draw(canvas)
    return bmp.asImageBitmap()
}

@Composable
internal fun ActiveAppIconTile(sizeDp: Int = 64) {
    val ctx = LocalContext.current
    val iconBmp = remember(ctx) {
        runCatching {
            val d = ctx.packageManager.getApplicationIcon(ctx.packageName)
            drawableToImageBitmap(d, 192)
        }.getOrNull()
    }
    Box(
        Modifier
            .size(sizeDp.dp)
            .clip(RoundedCornerShape((sizeDp * 0.28f).dp))
            .background(MaterialTheme.colorScheme.surfaceContainerHigh)
            .border(1.dp, MaterialTheme.colorScheme.onSurface.copy(alpha = 0.12f), RoundedCornerShape((sizeDp * 0.28f).dp)),
        contentAlignment = Alignment.Center,
    ) {
        if (iconBmp != null) {
            Image(iconBmp, contentDescription = "WhatsAyX", modifier = Modifier.size(sizeDp.dp))
        } else {
            AyxIcon(Icons.Filled.SystemUpdate, null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size((sizeDp * 0.52f).dp))
        }
    }
}

private fun highlightIconFor(key: String): ImageVector = when (key.lowercase()) {
    "speed", "fast", "perf" -> Icons.Filled.Speed
    "security", "shield", "lock" -> Icons.Filled.Security
    "theme", "ui", "style", "palette" -> Icons.Filled.Palette
    "update", "download" -> Icons.Filled.SystemUpdate
    else -> Icons.Filled.AutoAwesome
}

/**
 * Default local highlights shown when backend /v1/release doesn't supply custom cards yet.
 */
private fun defaultHighlights(): List<AyxUpdate.Highlight> = listOf(
    AyxUpdate.Highlight("50+ Smooth Motion Styles", "Zero-lag chat animations with velocity-glide curves", "speed"),
    AyxUpdate.Highlight("60+ Bubble Styles & Color UX", "Live dual-bubble preview with rich curated palettes", "palette"),
    AyxUpdate.Highlight("Reliable Offline Scheduling", "Messages & statuses stay queued until exact delivery time", "security"),
    AyxUpdate.Highlight("Animated Telegram Stickers", "Hardware-decoded WebM sticker import with hidden bot token", "spark"),
)

/**
 * Post-update "What's New" preview dialog showing the app's active launcher icon,
 * version pill, and rich highlight cards (either from backend /v1/release or local defaults).
 */
@Composable
fun AyxWhatsNewDialog(
    info: AyxUpdate.Info? = null,
    onDismiss: () -> Unit,
) {
    val scheme = MaterialTheme.colorScheme
    val versionLabel = info?.versionName?.ifBlank { BuildConfig.VERSION_NAME } ?: BuildConfig.VERSION_NAME
    val highlights = remember(info) {
        when {
            info != null && info.highlights.isNotEmpty() -> info.highlights
            info != null && info.changelog.isNotBlank() -> {
                info.changelog.lines()
                    .map { it.trim().removePrefix("•").removePrefix("-").trim() }
                    .filter { it.isNotBlank() }
                    .take(6)
                    .map { line -> AyxUpdate.Highlight(line) }
            }
            else -> defaultHighlights()
        }
    }

    var shown by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { shown = true }
    val scale by animateFloatAsState(
        targetValue = if (shown) 1f else 0.9f,
        animationSpec = spring(dampingRatio = 0.78f, stiffness = Spring.StiffnessMediumLow),
        label = "wnScale",
    )
    val alpha by animateFloatAsState(if (shown) 1f else 0f, tween(220), label = "wnAlpha")

    val wnBg = AyxCustomThemeStore.settingsUiColorOrNull() ?: dialogBg()
    val wnTxt = AyxCustomThemeStore.settingsTextColorOrNull() ?: scheme.onSurface
    val wnSub = wnTxt.copy(alpha = 0.68f)
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 420.dp)
                .padding(horizontal = 20.dp)
                .graphicsLayer {
                    scaleX = scale; scaleY = scale
                    this.alpha = alpha
                },
            shape = RoundedCornerShape(26.dp),
            color = wnBg,
            border = BorderStroke(1.dp, wnTxt.copy(alpha = 0.08f)),
            tonalElevation = 0.dp,
        ) {
            Column(
                Modifier
                    .padding(horizontal = 22.dp, vertical = 24.dp)
                    .verticalScroll(rememberScrollState()),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Box(
                        Modifier
                            .size(96.dp)
                            .background(Brush.radialGradient(listOf(scheme.primary.copy(alpha = 0.24f), Color.Transparent)), CircleShape),
                    )
                    ActiveAppIconTile(68)
                }
                Text(
                    Lang.t("What's New"),
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.Bold,
                    color = wnTxt,
                    textAlign = TextAlign.Center,
                )
                Surface(shape = CircleShape, color = scheme.primaryContainer) {
                    Text(
                        "WhatsAyX v$versionLabel",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = scheme.onPrimaryContainer,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp),
                    )
                }
                Column(
                    Modifier
                        .fillMaxWidth()
                        .heightIn(max = 310.dp)
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    highlights.forEach { hl ->
                        Row(
                            Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(18.dp))
                                .background(wnTxt.copy(alpha = 0.06f))
                                .padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            Box(
                                Modifier
                                    .size(36.dp)
                                    .clip(CircleShape)
                                    .background(scheme.primary.copy(alpha = 0.14f)),
                                contentAlignment = Alignment.Center,
                            ) {
                                AyxIcon(highlightIconFor(hl.icon), null, tint = scheme.primary, modifier = Modifier.size(18.dp))
                            }
                            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(1.dp)) {
                                Text(Lang.t(hl.title), style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold, color = wnTxt)
                                if (hl.desc.isNotBlank()) {
                                    Text(Lang.t(hl.desc), style = MaterialTheme.typography.bodySmall, color = wnSub)
                                }
                            }
                        }
                    }
                }
                Button(
                    onClick = onDismiss,
                    shape = RoundedCornerShape(24.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = scheme.primary, contentColor = scheme.onPrimary),
                    modifier = Modifier.fillMaxWidth().height(48.dp),
                ) {
                    Text(Lang.t("Awesome, got it"), fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}

/**
 * Settings -> Updates sub-page right beneath Sync: checks backend GET /v1/release,
 * previews latest release highlights with active app icon, and lets user download or preview What's New.
 */
@Composable
fun UpdatesSettingsPage() {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    val scheme = MaterialTheme.colorScheme
    var loading by remember { mutableStateOf(true) }
    var remote by remember { mutableStateOf<AyxUpdate.Info?>(null) }
    var error by remember { mutableStateOf("") }
    var showPreview by remember { mutableStateOf(false) }

    fun checkNow() {
        loading = true
        error = ""
        scope.launch {
            val res = withContext(Dispatchers.IO) { AyxUpdate.fetch() }
            loading = false
            remote = res
            if (res == null) error = "Could not reach release server. Check your connection and try again."
        }
    }

    LaunchedEffect(Unit) { checkNow() }

    val installedCode = BuildConfig.VERSION_CODE
    val installedName = BuildConfig.VERSION_NAME
    val info = remote
    val hasNewer = info != null && info.versionCode > installedCode

    val updCardBg = AyxCustomThemeStore.settingsUiColorOrNull() ?: scheme.surfaceContainer
    val updCardTxt = AyxCustomThemeStore.settingsTextColorOrNull() ?: scheme.onSurface
    val updBorder = BorderStroke(1.dp, updCardTxt.copy(alpha = 0.08f))

    Surface(
        shape = RoundedCornerShape(26.dp),
        color = updCardBg,
        border = updBorder,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(
            Modifier.fillMaxWidth().padding(20.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            ActiveAppIconTile(72)
            Text("WhatsAyX", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold, color = updCardTxt)
            Surface(shape = CircleShape, color = updCardTxt.copy(alpha = 0.07f)) {
                Text(
                    "Installed: v$installedName ($installedCode)",
                    style = MaterialTheme.typography.labelMedium,
                    color = updCardTxt.copy(alpha = 0.68f),
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp),
                )
            }
            if (loading) {
                Row(
                    Modifier.padding(top = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    AyxLoadingIndicator(size = 24.dp)
                    Text(Lang.t("Checking backend for latest release…"), style = MaterialTheme.typography.bodySmall, color = scheme.onSurfaceVariant)
                }
            } else if (info != null) {
                Row(
                    Modifier.padding(top = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    AyxIcon(
                        if (hasNewer) Icons.Filled.SystemUpdate else Icons.Filled.CheckCircle,
                        null,
                        tint = if (hasNewer) AYX_GREEN else scheme.primary,
                        modifier = Modifier.size(18.dp),
                    )
                    Text(
                        if (hasNewer) "Update available: v${info.versionName} (${info.versionCode})"
                        else "Up to date · Latest release v${info.versionName}",
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = if (hasNewer) AYX_GREEN else scheme.onSurface,
                    )
                }
                if (info.releasedAt.isNotBlank()) {
                    Text(
                        "Released: ${info.releasedAt}",
                        style = MaterialTheme.typography.labelSmall,
                        color = scheme.onSurfaceVariant,
                    )
                }
            } else if (error.isNotBlank()) {
                Text(Lang.t(error), style = MaterialTheme.typography.bodySmall, color = scheme.error, textAlign = TextAlign.Center)
            }
        }
    }

    // Targeted per-user gateway update pushed from Admin Panel ("Update pending" card).
    val gwPending = AyxGatewayConfig.pendingUpdate.value
    val gwApplying = AyxGatewayConfig.applying.value
    if (gwPending != null) {
        Surface(
            shape = RoundedCornerShape(26.dp),
            color = updCardBg,
            border = BorderStroke(1.dp, AYX_GREEN.copy(alpha = 0.45f)),
            modifier = Modifier.fillMaxWidth(),
        ) {
            Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Box(
                        Modifier.size(40.dp).clip(RoundedCornerShape(12.dp)).background(AYX_GREEN.copy(alpha = 0.16f)),
                        contentAlignment = Alignment.Center,
                    ) {
                        AyxIcon(Icons.Filled.SystemUpdate, null, tint = AYX_GREEN, modifier = Modifier.size(22.dp))
                    }
                    Column(Modifier.weight(1f)) {
                        Text(Lang.t("Gateway update pending"), style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, color = updCardTxt)
                        Text(
                            if (gwPending.waVersionLabel.isNotBlank()) "Config v${gwPending.configVersion} · WA ${gwPending.waVersionLabel}"
                            else "Config v${gwPending.configVersion}",
                            style = MaterialTheme.typography.labelSmall,
                            color = AYX_GREEN,
                            fontWeight = FontWeight.SemiBold,
                        )
                    }
                }
                if (gwPending.note.isNotBlank()) {
                    Text(gwPending.note, style = MaterialTheme.typography.bodySmall, color = updCardTxt.copy(alpha = 0.72f))
                }
                Button(
                    onClick = {
                        scope.launch {
                            val ok = withContext(Dispatchers.IO) { AyxGatewayConfig.applyPending(ctx) }
                            if (ok) {
                                withContext(Dispatchers.IO) { GatewayClient.reconnect() }
                                AyxToast.show(ctx, Lang.t("Gateway updated & reconnecting"), android.widget.Toast.LENGTH_SHORT)
                            } else {
                                AyxToast.show(ctx, Lang.t("Gateway update failed — retry"), android.widget.Toast.LENGTH_SHORT)
                            }
                        }
                    },
                    enabled = !gwApplying,
                    shape = CircleShape,
                    colors = ButtonDefaults.buttonColors(containerColor = AYX_GREEN, contentColor = Color.White),
                    modifier = Modifier.fillMaxWidth().height(46.dp),
                ) {
                    Text(if (gwApplying) Lang.t("Applying…") else Lang.t("Apply update"), fontWeight = FontWeight.Bold)
                }
            }
        }
    }

    if (info != null && (info.highlights.isNotEmpty() || info.changelog.isNotBlank())) {
        SettingsGroup(Lang.t("Latest release notes")) {
            Column(Modifier.padding(vertical = 8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                if (info.highlights.isNotEmpty()) {
                    info.highlights.forEach { hl ->
                        Row(
                            Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(scheme.surfaceContainerHigh).padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            AyxIcon(highlightIconFor(hl.icon), null, tint = scheme.primary, modifier = Modifier.size(20.dp))
                            Column(Modifier.weight(1f)) {
                                Text(hl.title, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
                                if (hl.desc.isNotBlank()) Text(hl.desc, style = MaterialTheme.typography.bodySmall, color = scheme.onSurfaceVariant)
                            }
                        }
                    }
                } else {
                    Text(info.changelog, style = MaterialTheme.typography.bodyMedium, color = scheme.onSurface)
                }
            }
        }
    }

    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        OutlinedButton(
            onClick = { checkNow() },
            enabled = !loading,
            shape = uiShapeFor(22),
            modifier = Modifier.weight(1f).height(46.dp),
        ) {
            AyxIcon(Icons.Filled.Refresh, null, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(6.dp))
            Text(Lang.t("Check again"))
        }
        if (hasNewer && info != null) {
            Button(
                onClick = {
                    runCatching {
                        ctx.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(info.apkUrl)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
                    }
                },
                shape = uiShapeFor(22),
                colors = ButtonDefaults.buttonColors(containerColor = AYX_GREEN, contentColor = Color.White),
                modifier = Modifier.weight(1f).height(46.dp),
            ) {
                AyxIcon(Icons.Filled.Download, null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Text(Lang.t("Download"), fontWeight = FontWeight.Bold)
            }
        }
    }

    TextButton(
        onClick = { showPreview = true },
        modifier = Modifier.fillMaxWidth(),
    ) {
        Text(Lang.t("Preview What's New dialog"))
    }

    if (showPreview) {
        AyxWhatsNewDialog(info = info, onDismiss = { showPreview = false })
    }
}

/**
 * Dialog shown when Admin Panel pushes a targeted gateway update specifically to this user.
 * Dismissing keeps it visible as "Gateway update pending" inside Settings -> Updates.
 */
@Composable
fun AyxGatewayUpdateDialog(
    pending: AyxGatewayConfig.PendingGatewayUpdate,
    onLater: () -> Unit,
) {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    val scheme = MaterialTheme.colorScheme
    val applying = AyxGatewayConfig.applying.value
    val cardBg = AyxCustomThemeStore.settingsUiColorOrNull() ?: dialogBg()
    val cardTxt = AyxCustomThemeStore.settingsTextColorOrNull() ?: scheme.onSurface
    val cardSub = cardTxt.copy(alpha = 0.68f)

    Dialog(
        onDismissRequest = onLater,
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        Surface(
            shape = RoundedCornerShape(26.dp),
            color = cardBg,
            border = BorderStroke(1.dp, AYX_GREEN.copy(alpha = 0.35f)),
            tonalElevation = 0.dp,
            modifier = Modifier.fillMaxWidth().widthIn(max = 420.dp).padding(horizontal = 22.dp),
        ) {
            Column(
                Modifier.padding(22.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Box(
                    Modifier.size(56.dp).clip(CircleShape).background(AYX_GREEN.copy(alpha = 0.16f)),
                    contentAlignment = Alignment.Center,
                ) {
                    AyxIcon(Icons.Filled.SystemUpdate, null, tint = AYX_GREEN, modifier = Modifier.size(28.dp))
                }
                Text(Lang.t("Gateway update pending"), style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold, color = cardTxt, textAlign = TextAlign.Center)
                Surface(shape = CircleShape, color = cardTxt.copy(alpha = 0.08f)) {
                    Text(
                        if (pending.waVersionLabel.isNotBlank()) "Config v${pending.configVersion} · WA ${pending.waVersionLabel}"
                        else "Config v${pending.configVersion}",
                        style = MaterialTheme.typography.labelMedium,
                        color = AYX_GREEN,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp),
                    )
                }
                Text(
                    pending.note.ifBlank { Lang.t("A targeted WhatsApp connection update was pushed for your device. Tap Update now to apply and reconnect.") },
                    style = MaterialTheme.typography.bodySmall,
                    color = cardSub,
                    textAlign = TextAlign.Center,
                )
                Button(
                    onClick = {
                        scope.launch {
                            val ok = withContext(Dispatchers.IO) { AyxGatewayConfig.applyPending(ctx) }
                            if (ok) {
                                withContext(Dispatchers.IO) { GatewayClient.reconnect() }
                                AyxToast.show(ctx, Lang.t("Gateway updated & reconnecting"), android.widget.Toast.LENGTH_SHORT)
                            } else {
                                AyxToast.show(ctx, Lang.t("Gateway update failed — retry"), android.widget.Toast.LENGTH_SHORT)
                            }
                        }
                    },
                    enabled = !applying,
                    shape = CircleShape,
                    colors = ButtonDefaults.buttonColors(containerColor = AYX_GREEN, contentColor = Color.White),
                    modifier = Modifier.fillMaxWidth().height(48.dp),
                ) {
                    Text(if (applying) Lang.t("Applying…") else Lang.t("Update now"), fontWeight = FontWeight.Bold)
                }
                TextButton(onClick = onLater, enabled = !applying) {
                    Text(Lang.t("Later"), color = cardSub)
                }
            }
        }
    }
}
