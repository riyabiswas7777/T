package ayx.whatsapp

import android.os.Build
import ayx.whatsapp.ui.safeBlur
import android.view.Gravity
import android.view.WindowManager
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.CloudUpload
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.window.DialogWindowProvider
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

// "Today, 1:04 am" / "Yesterday, 11:43 pm" / "Mon, 11:43 pm" / "12 Oct, 11:43 pm" — WhatsApp style
internal fun viewTime(ts: Long): String {
    if (ts <= 0L) return ""
    val now = Calendar.getInstance()
    val c = Calendar.getInstance().apply { timeInMillis = ts }
    val time = SimpleDateFormat("h:mm a", Locale.getDefault()).format(Date(ts)).lowercase(Locale.getDefault())
    val dayDiff = ((now.apply { set(Calendar.HOUR_OF_DAY, 0); set(Calendar.MINUTE, 0); set(Calendar.SECOND, 0); set(Calendar.MILLISECOND, 0) }.timeInMillis -
        c.apply { set(Calendar.HOUR_OF_DAY, 0); set(Calendar.MINUTE, 0); set(Calendar.SECOND, 0); set(Calendar.MILLISECOND, 0) }.timeInMillis) / 86_400_000L).toInt()
    val day = when {
        dayDiff <= 0 -> "Today"
        dayDiff == 1 -> "Yesterday"
        dayDiff < 7 -> SimpleDateFormat("EEE", Locale.getDefault()).format(Date(ts))
        else -> SimpleDateFormat("d MMM", Locale.getDefault()).format(Date(ts))
    }
    return "$day, $time"
}

/**
 * WhatsApp-style bottom sheet listing who viewed the user's status: one row per PERSON (the gateway
 * merges @lid / phone-number / per-device ids), named from the device contacts first, then the
 * WhatsApp profile name — raw LID digits are never shown. The window behind is blurred (Android 12+)
 * on top of the Compose blur the status screen applies, and the status is paused while this is open.
 */
@Composable
fun StatusViewersSheet(statusIds: List<String>, dpCache: MutableMap<String, ImageBitmap?>, onClose: () -> Unit) {
    var viewers by remember { mutableStateOf<List<GatewayClient.StatusViewer>>(emptyList()) }
    var loading by remember { mutableStateOf(true) }
    var reload by remember { mutableStateOf(0) }
    var menu by remember { mutableStateOf(false) }
    LaunchedEffect(statusIds, reload) {
        loading = true
        viewers = GatewayClient.getStatusViewers(statusIds)
        loading = false
    }
    Dialog(onDismissRequest = onClose, properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false)) {
        val win = (LocalView.current.parent as? DialogWindowProvider)?.window
        SideEffect {
            win?.let { w ->
                w.setGravity(Gravity.BOTTOM)
                w.setLayout(WindowManager.LayoutParams.MATCH_PARENT, WindowManager.LayoutParams.MATCH_PARENT)
                w.setDimAmount(0.30f)
                if (Build.VERSION.SDK_INT >= 31) {
                    w.addFlags(WindowManager.LayoutParams.FLAG_BLUR_BEHIND)
                    w.attributes = w.attributes.apply { blurBehindRadius = 45 }   // blurs the video/photo window underneath
                }
            }
        }
        Box(Modifier.fillMaxSize().clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) { onClose() },
            contentAlignment = Alignment.BottomCenter) {
            Surface(
                Modifier.fillMaxWidth().fillMaxHeight(0.62f)
                    .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) { },
                shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp), color = Color(0xFF111A1F)
            ) {
                Column(Modifier.fillMaxSize().navigationBarsPadding()) {
                    Row(Modifier.fillMaxWidth().padding(start = 20.dp, end = 8.dp, top = 14.dp, bottom = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                        Text(Lang.t("Viewed by") + " " + viewers.size, color = Color.White, fontWeight = FontWeight.Medium, style = MaterialTheme.typography.titleLarge, modifier = Modifier.weight(1f))
                        Box {
                            IconButton(onClick = { menu = true }) { AyxIcon(Icons.Filled.MoreVert, "more", tint = Color.White) }
                            DropdownMenu(expanded = menu, onDismissRequest = { menu = false }, shape = RoundedCornerShape(22.dp), containerColor = MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.94f), tonalElevation = 0.dp, shadowElevation = 0.dp, border = BorderStroke(1.dp, MaterialTheme.colorScheme.onSurface.copy(alpha = 0.10f))) {
                                DropdownMenuItem(text = { Text(Lang.t("Refresh")) }, onClick = { menu = false; reload++ })
                            }
                        }
                    }
                    if (loading) {
                        Box(Modifier.fillMaxWidth().padding(36.dp), contentAlignment = Alignment.Center) { CircularProgressIndicator(color = Color.White) }
                    } else if (viewers.isEmpty()) {
                        Text(Lang.t("No views yet"), color = Color.White.copy(alpha = 0.6f), modifier = Modifier.padding(24.dp))
                    } else {
                        LazyColumn(Modifier.fillMaxSize()) {
                            items(viewers, key = { it.jid }) { v ->
                                val device = ContactStore.nameFor(v.jid) ?: v.lid.takeIf { it.isNotBlank() }?.let { ContactStore.nameFor(it) }
                                val name = when {
                                    !device.isNullOrBlank() -> device
                                    v.name.isNotBlank() -> v.name
                                    v.jid.endsWith("@s.whatsapp.net") -> "+" + v.jid.substringBefore("@").filter { it.isDigit() }
                                    else -> "Unknown contact"   // unresolved hidden id — don't show its digits
                                }
                                Row(Modifier.fillMaxWidth().padding(horizontal = 18.dp, vertical = 9.dp), verticalAlignment = Alignment.CenterVertically) {
                                    Box(Modifier.size(50.dp)) {
                                        Avatar(v.jid, name, dpCache, 50.dp, CircleShape)
                                        if (v.liked || v.reaction.isNotBlank()) {
                                            Box(
                                                Modifier.align(Alignment.BottomEnd).size(19.dp).background(Color(0xFF111A1F), CircleShape),
                                                contentAlignment = Alignment.Center,
                                            ) {
                                                AyxIcon(Icons.Filled.Favorite, "liked", tint = Color(0xFF25D366), modifier = Modifier.size(13.dp))
                                            }
                                        }
                                    }
                                    Spacer(Modifier.width(16.dp))
                                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                        Text(name, color = Color.White, style = MaterialTheme.typography.titleMedium, maxLines = 1)
                                        val t = viewTime(v.ts)
                                        if (t.isNotBlank()) Text(t, color = Color.White.copy(alpha = 0.55f), style = MaterialTheme.typography.bodyMedium)
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

internal fun formatUploadBytes(bytes: Long): String {
    if (bytes <= 0L) return ""
    val kb = bytes / 1024.0
    val mb = kb / 1024.0
    return when {
        mb >= 1.0 -> String.format(Locale.US, "%.1f MB", mb)
        kb >= 1.0 -> "${kb.toInt()} KB"
        else -> "$bytes B"
    }
}

internal fun formatUploadProgressHeadline(up: GatewayClient.StatusUploadInfo): String {
    val pct = up.progress.coerceIn(0, 100)
    val pctPart = if (pct > 0) " · $pct%" else ""
    val totalStr = formatUploadBytes(up.bytes)
    val sentStr = if (up.sentBytes in 1L until up.bytes) formatUploadBytes(up.sentBytes) else ""
    val sizePart = when {
        sentStr.isNotBlank() && totalStr.isNotBlank() -> " ($sentStr / $totalStr)"
        totalStr.isNotBlank() -> " ($totalStr)"
        else -> ""
    }
    val verb = if (up.stage == "sending") "Delivering" else "Uploading"
    return "$verb ${up.type}$pctPart$sizePart…"
}

/** Circular status thumbnail preview shared across My Status row, MyStatusSheet, and Repost dialog. */
@Composable
fun StatusThumbCircle(
    st: GatewayClient.StatusItem,
    size: androidx.compose.ui.unit.Dp = 48.dp,
    modifier: Modifier = Modifier,
) {
    val ctx = LocalContext.current
    var bmp by remember(st.id, st.mediaName, st.mediaType, st.thumb) { mutableStateOf<ImageBitmap?>(null) }
    LaunchedEffect(st.id, st.mediaName, st.mediaType, st.thumb) {
        bmp = loadStatusCover(ctx, st)
    }
    val bgColor = st.bg?.let { runCatching { Color(android.graphics.Color.parseColor(it)) }.getOrNull() }
        ?: Color(0xFF075E54)
    Box(
        modifier = modifier
            .size(size)
            .clip(CircleShape)
            .background(if (st.mediaName != null) Color(0xFF1F2C33) else bgColor),
        contentAlignment = Alignment.Center,
    ) {
        when {
            bmp != null -> {
                Image(bmp!!, contentDescription = null, modifier = Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
                if (st.mediaType == "video") {
                    Box(Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.25f)), contentAlignment = Alignment.Center) {
                        AyxIcon(Icons.Filled.PlayArrow, null, tint = Color.White, modifier = Modifier.size(size * 0.42f))
                    }
                }
            }
            st.mediaType == "audio" -> {
                AyxIcon(Icons.Filled.Mic, null, tint = Color.White, modifier = Modifier.size(size * 0.45f))
            }
            st.mediaType == "video" -> {
                AyxIcon(Icons.Filled.PlayArrow, null, tint = Color.White, modifier = Modifier.size(size * 0.45f))
            }
            st.mediaName != null -> {
                AyxIcon(Icons.Filled.Image, null, tint = Color.White.copy(alpha = 0.8f), modifier = Modifier.size(size * 0.45f))
            }
            else -> {
                Text(
                    st.text.trim().ifBlank { Lang.t("Aa") },
                    color = Color.White,
                    fontSize = 10.sp,
                    lineHeight = 12.sp,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(horizontal = 5.dp),
                )
            }
        }
    }
}

/**
 * WhatsApp-style "My status" sheet showing total uploaded statuses, live active uploads,
 * view count per status, and ⋮ quick actions (View viewers, Forward, Save, Delete).
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun MyStatusSheet(
    mine: List<GatewayClient.StatusItem>,
    dpCache: MutableMap<String, ImageBitmap?>,
    onOpenStatus: (GatewayClient.StatusItem) -> Unit,
    onAddStatus: () -> Unit,
    onForwardStatus: (String) -> Unit,
    onDownloadStatus: (GatewayClient.StatusItem) -> Unit,
    onDeleteStatus: (String) -> Unit,
    onRefresh: () -> Unit,
    onClose: () -> Unit,
) {
    val uploads by GatewayClient.statusUploads.collectAsState()
    val sorted = remember(mine) { mine.filter { !it.deleted }.sortedByDescending { it.ts } }
    var viewersForId by remember { mutableStateOf<String?>(null) }
    var confirmDeleteId by remember { mutableStateOf<String?>(null) }
    var menuStatus by remember { mutableStateOf<GatewayClient.StatusItem?>(null) }
    var menuAnchor by remember { mutableStateOf<Rect?>(null) }
    val sheetHaptics = LocalHapticFeedback.current
    val sheetBlurDp by animateDpAsState(
        targetValue = if (menuStatus != null && IosSelectionSettings.enabled.value) 14.dp else 0.dp,
        animationSpec = tween(170),
        label = "sheetBlurDp",
    )

    LaunchedEffect(Unit) {
        runCatching { GatewayClient.syncStatusUploadsFromGateway() }
        while (true) {
            val hasPending = GatewayClient.statusUploads.value.any { it.state == "pending" }
            delay(if (hasPending) 500 else 1500)
            if (GatewayClient.statusUploads.value.any { it.state == "pending" }) {
                runCatching { GatewayClient.syncStatusUploadsFromGateway() }
            }
        }
    }

    val activeUploads = remember(uploads) {
        val cutoff = System.currentTimeMillis() - 90_000L
        uploads.filter { it.state == "pending" || (it.state == "error" && it.updatedAt > cutoff) }
    }
    val totalViews = remember(sorted) { sorted.sumOf { it.viewCount } }

    val darkSheet = MaterialTheme.colorScheme.surface.luminance() < 0.5f
    Dialog(
        onDismissRequest = onClose,
        properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false),
    ) {
        val win = (LocalView.current.parent as? DialogWindowProvider)?.window
        val dialogView = LocalView.current
        SideEffect {
            win?.let { w ->
                w.setGravity(Gravity.BOTTOM)
                w.setLayout(WindowManager.LayoutParams.MATCH_PARENT, WindowManager.LayoutParams.MATCH_PARENT)
                w.setDimAmount(0f)
                w.setWindowAnimations(0)
                w.setBackgroundDrawableResource(android.R.color.transparent)
                w.statusBarColor = android.graphics.Color.TRANSPARENT
                w.navigationBarColor = android.graphics.Color.TRANSPARENT
                if (Build.VERSION.SDK_INT >= 29) {
                    w.isStatusBarContrastEnforced = false
                    w.isNavigationBarContrastEnforced = false
                }
                if (Build.VERSION.SDK_INT >= 31) {
                    w.clearFlags(WindowManager.LayoutParams.FLAG_BLUR_BEHIND)
                }
                androidx.core.view.WindowCompat.getInsetsController(w, dialogView).apply {
                    isAppearanceLightStatusBars = !darkSheet
                    isAppearanceLightNavigationBars = !darkSheet
                }
            }
        }
        val statusTopPad = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
        val navBottomPad = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
        val floatingHdr = AyxHeaderSettings.floating.value
        val headerHeight = statusTopPad + if (floatingHdr) 72.dp else 64.dp
        val blurEnabled = floatingHdr && ChatStyle.headerBackgroundBlurDp.value > 0
        val accentGreen = Color(0xFF25D366)
        val dividerColor = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.08f)
        val subtitleText = "${sorted.size} uploaded · $totalViews ${if (totalViews == 1) "view" else "views"}"

        // Header glass ke liye backdrop capture (baki screens jaisa):
        // pehle yahan provider/capture tha hi nahi, isliye My Status
        // header normal dark lagta tha — mismatch (user 2026-12-22).
        val sheetBackdrop = rememberAyxChromeBackdropState()
        Surface(
            modifier = Modifier.fillMaxSize(),
            color = MaterialTheme.colorScheme.background,
        ) {
            Box(Modifier.fillMaxSize()) {
                LazyColumn(
                    Modifier
                        .fillMaxSize()
                        .then(if (sheetBlurDp > 0.dp) Modifier.safeBlur(sheetBlurDp) else Modifier)
                        .ayxTopBlur(headerHeight, blurEnabled, ayxHeaderBackgroundBlurRadiusDp(), centerFromTop = statusTopPad + 30.dp, backdropState = sheetBackdrop, backdropCaptureEnabled = AyxNaviSettings.liquidGlass.value || ChatStyle.headerBackgroundBlurDp.value > 0 || ChatStyle.roundedBoxBlurDp.value > 0, backdropBackground = MaterialTheme.colorScheme.background),
                    contentPadding = PaddingValues(
                        top = headerHeight + 8.dp,
                        bottom = navBottomPad + 24.dp,
                    ),
                ) {
                    if (activeUploads.isNotEmpty()) {
                        item(key = "active_uploads_card") {
                            Column(
                                Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 16.dp, vertical = 6.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                activeUploads.forEach { up ->
                                    val isErr = up.state == "error"
                                    StyledSurface(
                                        modifier = Modifier.fillMaxWidth(),
                                        shape = uiShapeFor(22),
                                        color = if (isErr) MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.35f)
                                        else accentGreen.copy(alpha = 0.12f),
                                        border = BorderStroke(
                                            1.dp,
                                            if (isErr) MaterialTheme.colorScheme.error.copy(alpha = 0.45f)
                                            else accentGreen.copy(alpha = 0.38f),
                                        ),
                                    ) {
                                        Column(Modifier.padding(horizontal = 16.dp, vertical = 14.dp)) {
                                            Row(
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                                            ) {
                                                if (isErr) {
                                                    AyxIcon(Icons.Filled.ErrorOutline, null, tint = MaterialTheme.colorScheme.error, modifier = Modifier.size(26.dp))
                                                } else if (up.progress > 0) {
                                                    CircularProgressIndicator(
                                                        progress = { (up.progress / 100f).coerceIn(0.02f, 1f) },
                                                        color = accentGreen,
                                                        trackColor = accentGreen.copy(alpha = 0.20f),
                                                        strokeWidth = 2.5.dp,
                                                        modifier = Modifier.size(26.dp),
                                                    )
                                                } else {
                                                    CircularProgressIndicator(
                                                        color = accentGreen,
                                                        strokeWidth = 2.5.dp,
                                                        modifier = Modifier.size(26.dp),
                                                    )
                                                }
                                                Column(Modifier.weight(1f)) {
                                                    val sizeStr = formatUploadBytes(up.bytes)
                                                    val sentStr = if (up.sentBytes in 1L until up.bytes) formatUploadBytes(up.sentBytes) else ""
                                                    val bytesText = when {
                                                        sentStr.isNotBlank() && sizeStr.isNotBlank() -> "$sentStr / $sizeStr"
                                                        sizeStr.isNotBlank() -> sizeStr
                                                        else -> ""
                                                    }
                                                    val titleStr = when {
                                                        isErr -> "Failed to upload ${up.type}"
                                                        up.stage == "sending" -> "Delivering ${up.type} to ${if (up.recipients > 0) "${up.recipients} contacts" else "contacts"}…"
                                                        else -> "Uploading ${up.type}…"
                                                    }
                                                    Row(
                                                        verticalAlignment = Alignment.CenterVertically,
                                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                                    ) {
                                                        Text(
                                                            titleStr,
                                                            modifier = Modifier.weight(1f),
                                                            color = MaterialTheme.colorScheme.onSurface,
                                                            style = MaterialTheme.typography.bodyMedium,
                                                            fontWeight = FontWeight.SemiBold,
                                                            maxLines = 1,
                                                            overflow = TextOverflow.Ellipsis,
                                                        )
                                                        if (!isErr && up.progress > 0) {
                                                            Surface(
                                                                shape = CircleShape,
                                                                color = accentGreen.copy(alpha = 0.16f),
                                                            ) {
                                                                Text(
                                                                    Lang.f("%s%", up.progress),
                                                                    color = accentGreen,
                                                                    style = MaterialTheme.typography.labelSmall,
                                                                    fontWeight = FontWeight.Bold,
                                                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
                                                                )
                                                            }
                                                        }
                                                    }
                                                    val detail = listOfNotNull(
                                                        bytesText.takeIf { it.isNotBlank() },
                                                        up.caption.takeIf { it.isNotBlank() },
                                                        if (isErr) up.error.take(90).takeIf { it.isNotBlank() } else null,
                                                    ).joinToString(" · ")
                                                    if (detail.isNotBlank()) {
                                                        Text(
                                                            detail,
                                                            color = if (isErr) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant,
                                                            style = MaterialTheme.typography.bodySmall,
                                                            maxLines = 2,
                                                            overflow = TextOverflow.Ellipsis,
                                                        )
                                                    }
                                                }
                                            }
                                            if (!isErr) {
                                                Spacer(Modifier.height(10.dp))
                                                if (up.progress > 0) {
                                                    LinearProgressIndicator(
                                                        progress = { (up.progress / 100f).coerceIn(0.02f, 1f) },
                                                        color = accentGreen,
                                                        trackColor = accentGreen.copy(alpha = 0.18f),
                                                        modifier = Modifier.fillMaxWidth().height(4.dp).clip(CircleShape),
                                                    )
                                                } else {
                                                    LinearProgressIndicator(
                                                        color = accentGreen,
                                                        trackColor = accentGreen.copy(alpha = 0.18f),
                                                        modifier = Modifier.fillMaxWidth().height(4.dp).clip(CircleShape),
                                                    )
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }

                    if (sorted.isEmpty() && activeUploads.isEmpty()) {
                        item(key = "empty_card") {
                            StyledSurface(
                                shape = uiShapeFor(28),
                                color = MaterialTheme.colorScheme.surfaceContainer,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 16.dp, vertical = 18.dp),
                            ) {
                                Column(
                                    Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 24.dp, vertical = 40.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.spacedBy(12.dp),
                                ) {
                                    Surface(
                                        modifier = Modifier.size(64.dp),
                                        shape = CircleShape,
                                        color = accentGreen.copy(alpha = 0.14f),
                                    ) {
                                        Box(contentAlignment = Alignment.Center) {
                                            AyxIcon(Icons.Filled.CloudUpload, null, tint = accentGreen, modifier = Modifier.size(30.dp))
                                        }
                                    }
                                    Text(Lang.t("No status updates yet"), color = MaterialTheme.colorScheme.onSurface, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                                    Text(
                                        Lang.t("Your uploaded photo, video, voice, and text statuses will appear here with view counts."),
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        style = MaterialTheme.typography.bodySmall,
                                    )
                                    Button(
                                        onClick = { onClose(); onAddStatus() },
                                        colors = ButtonDefaults.buttonColors(containerColor = accentGreen, contentColor = Color.White),
                                        shape = uiShapeFor(24),
                                    ) {
                                        Text(Lang.t("Upload status"), fontWeight = FontWeight.Bold)
                                    }
                                }
                            }
                        }
                    } else if (sorted.isNotEmpty()) {
                        item(key = "status_summary_label") {
                            Text(
                                Lang.t("MY UPDATES"),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.primary,
                                fontWeight = FontWeight.SemiBold,
                                modifier = Modifier.padding(horizontal = 24.dp, vertical = 6.dp),
                            )
                        }
                        item(key = "status_list_card") {
                            StyledSurface(
                                shape = uiShapeFor(28),
                                color = MaterialTheme.colorScheme.surfaceContainer,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 16.dp, vertical = 4.dp),
                            ) {
                                Column(Modifier.padding(vertical = 4.dp)) {
                                    sorted.forEachIndexed { idx, st ->
                                        val rowCoords = remember(st.id ?: st.ts) { arrayOfNulls<androidx.compose.ui.layout.LayoutCoordinates>(1) }
                                        val typeBadge = when {
                                            st.mediaType == "video" -> "Video"
                                            st.mediaType == "audio" -> "Voice"
                                            st.mediaName != null -> "Photo"
                                            else -> "Text"
                                        }
                                        Row(
                                            Modifier
                                                .fillMaxWidth()
                                                .onGloballyPositioned { rowCoords[0] = it }
                                                .combinedClickable(
                                                    interactionSource = remember { MutableInteractionSource() },
                                                    indication = null,
                                                    onClick = {
                                                        onClose()
                                                        onOpenStatus(st)
                                                    },
                                                    onLongClick = {
                                                        sheetHaptics.performHapticFeedback(HapticFeedbackType.LongPress)
                                                        menuAnchor = rowCoords[0]?.takeIf { c -> c.isAttached }?.boundsInWindow()
                                                        menuStatus = st
                                                    },
                                                )
                                                .padding(horizontal = 14.dp, vertical = 12.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                        ) {
                                            StatusThumbCircle(st, size = 50.dp)
                                            Spacer(Modifier.width(14.dp))
                                            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                                    Text(
                                                        when {
                                                            st.deleted -> Lang.t("Deleted")
                                                            st.viewCount == 1 -> Lang.t("1 view")
                                                            else -> Lang.f("%s views", st.viewCount)
                                                        },
                                                        color = if (st.deleted) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurface,
                                                        style = MaterialTheme.typography.titleMedium,
                                                        fontWeight = FontWeight.SemiBold,
                                                        maxLines = 1,
                                                    )
                                                    Surface(
                                                        shape = uiShapeFor(8),
                                                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.7f),
                                                    ) {
                                                        Text(
                                                            typeBadge,
                                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                            style = MaterialTheme.typography.labelSmall,
                                                            modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp),
                                                        )
                                                    }
                                                }
                                                val timeStr = viewTime(st.ts).ifBlank { "Just now" }
                                                val sub = if (st.text.isNotBlank()) "$timeStr · ${st.text}" else timeStr
                                                Text(Lang.t(sub),
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                    style = MaterialTheme.typography.bodySmall,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis,
                                                )
                                            }
                                            if (st.viewCount > 0 && !st.deleted) {
                                                IconButton(onClick = { if (st.id != null) viewersForId = st.id }) {
                                                    AyxIcon(Icons.Filled.Visibility, "Viewers", tint = accentGreen, modifier = Modifier.size(19.dp))
                                                }
                                            }
                                            IconButton(onClick = {
                                                menuAnchor = rowCoords[0]?.takeIf { c -> c.isAttached }?.boundsInWindow()
                                                menuStatus = st
                                            }) {
                                                AyxIcon(Icons.Filled.MoreVert, "More", tint = MaterialTheme.colorScheme.onSurfaceVariant)
                                            }
                                        }
                                        if (idx < sorted.lastIndex) {
                                            HorizontalDivider(color = dividerColor, modifier = Modifier.padding(horizontal = 16.dp))
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                // Floating glass header matching MainActivity's app header style
                if (floatingHdr) {
                  CompositionLocalProvider(LocalAyxChromeBackdrop provides sheetBackdrop) {
                    AyxFloatingHeader(
                        leading = {
                            AyxGlassCircle(onClick = onClose) {
                                AyxIcon(Icons.AutoMirrored.Filled.ArrowBack, "Back")
                            }
                        },
                        center = {
                            Column(
                                Modifier.padding(horizontal = 14.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                            ) {
                                Text(
                                    Lang.t("My status"),
                                    color = MaterialTheme.colorScheme.onSurface,
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1,
                                )
                                Text(
                                    subtitleText,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    style = MaterialTheme.typography.labelSmall,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                        },
                        trailing = {
                            AyxGlassCircle(onClick = { onClose(); onAddStatus() }) {
                                AyxIcon(Icons.Filled.Add, "Add status", tint = accentGreen)
                            }
                        },
                    )
                  }
                } else {
                    Surface(
                        color = MaterialTheme.colorScheme.surfaceContainer.copy(alpha = 0.85f),
                        shape = RoundedCornerShape(bottomStart = 24.dp, bottomEnd = 24.dp),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.onSurface.copy(alpha = 0.12f)),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Row(
                            Modifier.fillMaxWidth().statusBarsPadding().padding(horizontal = 8.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            IconButton(onClick = onClose) {
                                AyxIcon(Icons.AutoMirrored.Filled.ArrowBack, "Back", tint = MaterialTheme.colorScheme.onSurface)
                            }
                            Column(Modifier.weight(1f)) {
                                Text(Lang.t("My status"), color = MaterialTheme.colorScheme.onSurface, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                                Text(subtitleText, color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.labelSmall)
                            }
                            IconButton(onClick = { onClose(); onAddStatus() }) {
                                AyxIcon(Icons.Filled.Add, "Add status", tint = accentGreen)
                            }
                        }
                    }
                }
            }
        }

        menuStatus?.let { st ->
            val cardBg = MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.94f)
            val borderCol = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.10f)
            val actions = buildList {
                add(IosMenuAction("Open status", IosGlyph.VIEW, onClick = { menuStatus = null; onClose(); onOpenStatus(st) }))
                if (st.id != null) add(IosMenuAction("Viewed by (${st.viewCount})", IosGlyph.INFO, onClick = { menuStatus = null; viewersForId = st.id }))
                if (st.id != null && !st.deleted) add(IosMenuAction("Forward", IosGlyph.FORWARD, onClick = { menuStatus = null; onClose(); onForwardStatus(st.id!!) }))
                if (st.mediaName != null) add(IosMenuAction("Save", IosGlyph.SAVE, onClick = { menuStatus = null; onDownloadStatus(st) }))
                if (st.id != null && !st.deleted) add(IosMenuAction("Delete", IosGlyph.DELETE, destructive = true, onClick = { menuStatus = null; confirmDeleteId = st.id }))
            }
            val timeStr = viewTime(st.ts).ifBlank { "Just now" }
            IosContextOverlay(
                anchor = menuAnchor,
                alignEnd = false,
                headerLabel = timeStr,
                actions = actions,
                onDismiss = { menuStatus = null },
                menuWidth = 236.dp,
                preview = { _ ->
                    Surface(
                        shape = RoundedCornerShape(18.dp),
                        color = cardBg,
                        shadowElevation = 0.dp,
                        border = BorderStroke(0.75.dp, borderCol),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Row(Modifier.padding(horizontal = 14.dp, vertical = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                            StatusThumbCircle(st, size = 48.dp)
                            Spacer(Modifier.width(12.dp))
                            Column(Modifier.weight(1f)) {
                                Text(
                                    when {
                                        st.deleted -> Lang.t("Deleted")
                                        st.viewCount == 1 -> Lang.t("1 view")
                                        else -> Lang.f("%s views", st.viewCount)
                                    },
                                    style = MaterialTheme.typography.titleSmall,
                                    color = if (st.deleted) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurface,
                                    maxLines = 1,
                                )
                                val sub = if (st.text.isNotBlank()) "$timeStr · ${st.text}" else timeStr
                                Text(Lang.t(sub), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            }
                        }
                    }
                },
            )
        }
        viewersForId?.let { sid ->
            StatusViewersSheet(listOf(sid), dpCache, onClose = { viewersForId = null; onRefresh() })
        }
        confirmDeleteId?.let { did ->
            AlertDialog(tonalElevation = 0.dp, 
                onDismissRequest = { confirmDeleteId = null },
                containerColor = dialogBg(),
                shape = uiShapeFor(24),
                title = { Text(Lang.t("Delete status?")) },
                text = { Text(Lang.t("This status will be deleted from WhatsApp and WhatsAyX."), color = MaterialTheme.colorScheme.onSurfaceVariant) },
                confirmButton = {
                    TextButton(onClick = { confirmDeleteId = null; onDeleteStatus(did) }) {
                        Text(Lang.t("Delete"), color = MaterialTheme.colorScheme.error, fontWeight = FontWeight.Bold)
                    }
                },
                dismissButton = {
                    TextButton(onClick = { confirmDeleteId = null }) {
                        Text(Lang.t("Cancel"))
                    }
                },
            )
        }
    }
}
