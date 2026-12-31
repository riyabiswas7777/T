package ayx.whatsapp

import ayx.whatsapp.core.AyxAnim

import android.content.Context
import android.graphics.BitmapFactory
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.provider.OpenableColumns
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.spring
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.basicMarquee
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
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.BugReport
import androidx.compose.material.icons.filled.Campaign
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DoneAll
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.SupportAgent
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.SmallFloatingActionButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInWindow
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

private data class AyxTimelineBubble(
    val key: String,
    val fromMe: Boolean,
    val text: String,
    val ts: Long,
    val statusQuote: String? = null,
    val msgId: String? = null,
    val mediaUrl: String? = null,
    val mediaThumbUrl: String? = null,
    val isVideo: Boolean = false,
)

private val ayxGreen = Color(0xFF25D366)

private fun ayxDayLabel(ts: Long): String {
    if (ts <= 0L) return ""
    val now = Calendar.getInstance()
    val cal = Calendar.getInstance().apply { timeInMillis = ts }
    val sameYear = now.get(Calendar.YEAR) == cal.get(Calendar.YEAR)
    val todayDay = now.get(Calendar.DAY_OF_YEAR)
    val msgDay = cal.get(Calendar.DAY_OF_YEAR)
    return when {
        sameYear && todayDay == msgDay -> Lang.t("Today")
        sameYear && todayDay - msgDay == 1 -> Lang.t("Yesterday")
        else -> SimpleDateFormat(Lang.t("d MMMM yyyy"), Locale.getDefault()).format(Date(ts))
    }
}

private fun ayxDayBucket(ts: Long): Int {
    if (ts <= 0L) return 0
    val cal = Calendar.getInstance().apply { timeInMillis = ts }
    return cal.get(Calendar.YEAR) * 1000 + cal.get(Calendar.DAY_OF_YEAR)
}

private fun ayxUriFileName(ctx: Context, uri: Uri): String {
    return runCatching {
        ctx.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { c ->
            if (c.moveToFirst()) c.getString(0) else null
        }
    }.getOrNull()?.takeIf { it.isNotBlank() } ?: uri.lastPathSegment?.substringAfterLast('/') ?: "Attachment"
}

private fun ayxLoadLocalUriThumb(ctx: Context, uri: Uri): Pair<ImageBitmap?, Boolean> {
    val mime = ctx.contentResolver.getType(uri)?.lowercase(Locale.US) ?: ""
    val name = ayxUriFileName(ctx, uri).lowercase(Locale.US)
    val isVideo = mime.startsWith("video/") || name.endsWith(".mp4") || name.endsWith(".webm") || name.endsWith(".mov")
    val bmp = runCatching {
        if (isVideo) {
            val mmr = MediaMetadataRetriever()
            try {
                mmr.setDataSource(ctx, uri)
                mmr.getFrameAtTime(0)?.asImageBitmap()
            } finally {
                runCatching { mmr.release() }
            }
        } else {
            val opts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            ctx.contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, opts) }
            var ss = 1
            while (opts.outWidth / ss > 520 || opts.outHeight / ss > 520) ss *= 2
            val opts2 = BitmapFactory.Options().apply { inSampleSize = ss }
            ctx.contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, opts2)?.asImageBitmap() }
        }
    }.getOrNull()
    return bmp to isVideo
}

/** Magic-byte video sniff (MP4/MOV ftyp box, WebM EBML) for cached rows that predate media_mime. */
private fun ayxSniffIsVideo(file: File): Boolean = runCatching {
    file.inputStream().use { input ->
        val head = ByteArray(12)
        val n = input.read(head)
        if (n < 8) return false
        val ftyp = String(head, 4, 4, Charsets.US_ASCII) == "ftyp"
        val ebml = head[0] == 0x1A.toByte() && head[1] == 0x45.toByte() &&
            head[2] == 0xDF.toByte() && head[3] == 0xA3.toByte()
        ftyp || ebml
    }
}.getOrDefault(false)

private fun ayxLoadLocalFileThumb(file: File, isVideo: Boolean, maxEdge: Int = 480): ImageBitmap? {
    return runCatching {
        if (isVideo) {
            val mmr = MediaMetadataRetriever()
            try {
                mmr.setDataSource(file.absolutePath)
                // v8.55: frame-at-0 returns null on some MP4s; walk a few
                // timestamps (and the scaled variant) before giving up.
                var bmp: android.graphics.Bitmap? = null
                for (tUs in longArrayOf(0L, 300_000L, 1_000_000L, 2_000_000L)) {
                    bmp = runCatching {
                        mmr.getFrameAtTime(tUs, MediaMetadataRetriever.OPTION_CLOSEST_SYNC)
                    }.getOrNull()
                    if (bmp != null) break
                }
                if (bmp == null) {
                    bmp = runCatching {
                        mmr.getScaledFrameAtTime(0, MediaMetadataRetriever.OPTION_CLOSEST_SYNC, maxEdge, maxEdge)
                    }.getOrNull()
                }
                bmp?.asImageBitmap()
            } finally {
                runCatching { mmr.release() }
            }
        } else {
            val opts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            BitmapFactory.decodeFile(file.absolutePath, opts)
            var ss = 1
            while (opts.outWidth / ss > maxEdge || opts.outHeight / ss > maxEdge) ss *= 2
            BitmapFactory.decodeFile(file.absolutePath, BitmapFactory.Options().apply { inSampleSize = ss })?.asImageBitmap()
        }
    }.getOrNull()
}

private fun ayxCleanStatusQuotePrefix(body: String, statusText: String?): String {
    if (statusText.isNullOrBlank()) return body
    val prefix = "[Status: \"${statusText.take(120)}\"]"
    return if (body.startsWith(prefix)) body.removePrefix(prefix).trimStart('\n', ' ') else body
}

/**
 * Header matching ChatGlassHeader's exact layout/glass style for AyX Support Chat.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun AyxSupportChatHeader(
    dpCache: MutableMap<String, ImageBitmap?>,
    onBack: () -> Unit,
    onOpenAnnouncements: () -> Unit,
    onOpenFeedback: () -> Unit,
    onRefresh: () -> Unit,
) {
    val onBar = MaterialTheme.colorScheme.onSurface
    var menu by remember { mutableStateOf(false) }
    val pillOn = ChatStyle.headerPillEnabled.value
    val pillShape = uiShapeFor(24)
    val pillBg = MaterialTheme.colorScheme.surface.copy(alpha = ChatStyle.headerAlpha())

    Box(Modifier.fillMaxWidth().ayxHeaderOffBand().statusBarsPadding().padding(start = 4.dp, end = 8.dp, top = 8.dp, bottom = 6.dp)) {
        Row(Modifier.padding(start = 2.dp, end = 2.dp, top = 5.dp, bottom = 5.dp), verticalAlignment = Alignment.CenterVertically) {
            if (AyxHeaderSettings.floating.value) {
                AyxGlassCircle(onClick = onBack) { AyxIcon(Icons.AutoMirrored.Filled.ArrowBack, "back", tint = onBar) }
                Spacer(Modifier.width(8.dp))
                Row(
                    Modifier
                        .weight(1f)
                        .height(44.dp)
                        .ayxGlass(RoundedCornerShape(24.dp))
                        .padding(horizontal = 3.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Avatar(AyxSync.AYX_ADMIN_SENDER, "AyX", dpCache, 38.dp, CircleShape)
                    Spacer(Modifier.width(8.dp))
                    Column(Modifier.weight(1f)) {
                        Text(
                            Lang.t("AyX"),
                            maxLines = 1,
                            fontWeight = FontWeight.Bold,
                            color = onBar,
                            style = MaterialTheme.typography.titleMedium,
                            modifier = Modifier.basicMarquee(),
                        )
                        Text(
                            Lang.t("Official support"),
                            style = MaterialTheme.typography.labelSmall,
                            color = ayxGreen,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
                Spacer(Modifier.width(8.dp))
                Box {
                    AyxGlassCircle(onClick = { menu = true }) { AyxIcon(Icons.Filled.MoreVert, "menu", tint = onBar) }
                    DropdownMenu(
                        expanded = menu,
                        onDismissRequest = { menu = false },
                        shape = RoundedCornerShape(22.dp),
                        containerColor = MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.94f),
                        tonalElevation = 0.dp,
                        shadowElevation = 0.dp,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.onSurface.copy(alpha = 0.10f)),
                    ) {
                        DropdownMenuItem(
                            text = { Text(Lang.t("Updates & announcements")) },
                            leadingIcon = { AyxIcon(Icons.Filled.Campaign, null, tint = ayxGreen) },
                            onClick = { menu = false; onOpenAnnouncements() },
                        )
                        if (!AyxSync.feedbackUnavailable.value) DropdownMenuItem(
                            text = { Text(Lang.t("Create ticket")) },
                            leadingIcon = { AyxIcon(Icons.Filled.BugReport, null, tint = Color(0xFF4DD07A)) },
                            onClick = { menu = false; onOpenFeedback() },
                        )
                        DropdownMenuItem(
                            text = { Text(Lang.t("Refresh chat")) },
                            leadingIcon = { AyxIcon(Icons.Filled.Refresh, null, tint = onBar) },
                            onClick = { menu = false; onRefresh() },
                        )
                    }
                }
            } else if (pillOn) {
                val headerMod = if (AyxNaviSettings.liquidGlass.value) Modifier.weight(1f).ayxGlass(pillShape)
                else Modifier.weight(1f).clip(pillShape).background(pillBg).border(BorderStroke(1.dp, onBar.copy(alpha = 0.20f)), pillShape)
                Box(headerMod) {
                    Row(Modifier.padding(start = 2.dp, end = 2.dp, top = 5.dp, bottom = 5.dp), verticalAlignment = Alignment.CenterVertically) {
                        IconButton(onClick = onBack) { AyxIcon(Icons.AutoMirrored.Filled.ArrowBack, "back", tint = onBar) }
                        Avatar(AyxSync.AYX_ADMIN_SENDER, "AyX", dpCache, 38.dp, CircleShape)
                        Spacer(Modifier.width(10.dp))
                        Column(Modifier.weight(1f)) {
                            Text(Lang.t("AyX"), maxLines = 1, fontWeight = FontWeight.Bold, color = onBar, style = MaterialTheme.typography.titleMedium, modifier = Modifier.basicMarquee())
                            Text(Lang.t("Official support"), style = MaterialTheme.typography.labelSmall, color = ayxGreen, maxLines = 1)
                        }
                        Box {
                            IconButton(onClick = { menu = true }) { AyxIcon(Icons.Filled.MoreVert, "menu", tint = onBar) }
                            DropdownMenu(expanded = menu, onDismissRequest = { menu = false }, shape = RoundedCornerShape(22.dp), containerColor = MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.94f), tonalElevation = 0.dp, shadowElevation = 0.dp, border = BorderStroke(1.dp, MaterialTheme.colorScheme.onSurface.copy(alpha = 0.10f))) {
                                DropdownMenuItem(text = { Text(Lang.t("Updates & announcements")) }, onClick = { menu = false; onOpenAnnouncements() })
                                DropdownMenuItem(text = { Text(Lang.t("Create ticket")) }, onClick = { menu = false; onOpenFeedback() })
                                DropdownMenuItem(text = { Text(Lang.t("Refresh chat")) }, onClick = { menu = false; onRefresh() })
                            }
                        }
                    }
                }
            } else {
                IconButton(onClick = onBack) { AyxIcon(Icons.AutoMirrored.Filled.ArrowBack, "back", tint = onBar) }
                Avatar(AyxSync.AYX_ADMIN_SENDER, "AyX", dpCache, 38.dp, CircleShape)
                Spacer(Modifier.width(10.dp))
                Column(Modifier.weight(1f)) {
                    Text(Lang.t("AyX"), maxLines = 1, fontWeight = FontWeight.Bold, color = onBar, style = MaterialTheme.typography.titleMedium, modifier = Modifier.basicMarquee())
                    Text(Lang.t("Official support"), style = MaterialTheme.typography.labelSmall, color = ayxGreen, maxLines = 1)
                }
                Box {
                    IconButton(onClick = { menu = true }) { AyxIcon(Icons.Filled.MoreVert, "menu", tint = onBar) }
                    DropdownMenu(expanded = menu, onDismissRequest = { menu = false }, shape = RoundedCornerShape(22.dp), containerColor = MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.94f), tonalElevation = 0.dp, shadowElevation = 0.dp, border = BorderStroke(1.dp, MaterialTheme.colorScheme.onSurface.copy(alpha = 0.10f))) {
                        DropdownMenuItem(text = { Text(Lang.t("Updates & announcements")) }, onClick = { menu = false; onOpenAnnouncements() })
                        DropdownMenuItem(text = { Text(Lang.t("Create ticket")) }, onClick = { menu = false; onOpenFeedback() })
                        DropdownMenuItem(text = { Text(Lang.t("Refresh chat")) }, onClick = { menu = false; onRefresh() })
                    }
                }
            }
        }
    }
}

/**
 * Full-screen AyX official support chat matching ChatDetail's smooth scrolling, wallpaper, bubbles, and exact composer.
 */
@Composable
fun AyxSupportChatScreen(
    dpCache: MutableMap<String, ImageBitmap?>,
    previewCache: MutableMap<String, ImageBitmap?>,
    wallpaper: ImageBitmap?,
    msgVersion: Int,
    onBack: () -> Unit,
    onPhoneClick: (String) -> Unit,
    onOpenAnnouncements: () -> Unit,
    onOpenFeedback: () -> Unit,
    onNotify: (String) -> Unit,
) {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    val dark = MaterialTheme.colorScheme.surface.luminance() < 0.5f
    val listState = rememberLazyListState()
    val localFiles = remember { mutableStateMapOf<String, File>() }

    var draft by remember { mutableStateOf("") }
    // Status message-button prefill: auto-type, user presses send.
    val pendingDraft = AyxSync.pendingChatDraft.value
    LaunchedEffect(pendingDraft) {
        if (!pendingDraft.isNullOrEmpty()) {
            draft = pendingDraft
            AyxSync.pendingChatDraft.value = null
        }
    }
    var attachedUri by remember { mutableStateOf<Uri?>(null) }
    var sending by remember { mutableStateOf(false) }
    var previewMedia by remember { mutableStateOf<Pair<File, Boolean>?>(null) }

    val textAnimBus = remember { TextAnimBus() }
    val fieldFocus = remember { FocusRequester() }
    var fieldHadFocus by remember { mutableStateOf(false) }

    val picker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) attachedUri = uri
    }

    var timeline by remember { mutableStateOf<List<AyxTimelineBubble>>(emptyList()) }
    LaunchedEffect(msgVersion) {
        timeline = withContext(Dispatchers.IO) {
        val raw = AyxSync.cachedMessages(ctx)
        val out = ArrayList<AyxTimelineBubble>(raw.size * 2)
        for (m in raw) {
            val cleanBody = ayxCleanStatusQuotePrefix(m.body, m.statusText)
            val isVid = m.mediaMime?.startsWith("video/") == true || m.mediaMime == "video"
            out.add(
                AyxTimelineBubble(
                    key = "u:${m.id}",
                    // v8.55: backend direction decides the side — 'out' rows are
                    // admin-written (panel Message button) and must render LEFT
                    // as AyX bubbles, not as the user's own messages.
                    fromMe = m.direction != "out",
                    text = cleanBody,
                    ts = m.createdAt,
                    statusQuote = m.statusText?.takeIf { it.isNotBlank() },
                    msgId = m.id,
                    mediaUrl = m.mediaUrl,
                    mediaThumbUrl = m.mediaThumbUrl,
                    isVideo = isVid,
                ),
            )
            for (r in m.replies) {
                out.add(
                    AyxTimelineBubble(
                        key = "a:${r.id}",
                        fromMe = false,
                        text = r.body,
                        ts = r.createdAt,
                    ),
                )
            }
        }
        out.sortedByDescending { it.ts }
        }
    }

    // Live config on open + while open: feedback OFF must flip the
    // composer to "Currently unavailable" without an app restart.
    LaunchedEffect(Unit) {
        withContext(Dispatchers.IO) {
            AyxSync.refreshConfigNow(ctx)
            AyxSync.markMessagesRead(ctx)
            NotificationHelper.cancelUpdates(ctx)
        }
        while (true) {
            delay(6_000L)
            withContext(Dispatchers.IO) { AyxSync.foregroundSync(ctx, force = true) }
        }
    }
    LaunchedEffect(msgVersion) {
        withContext(Dispatchers.IO) {
            AyxSync.markMessagesRead(ctx)
            NotificationHelper.cancelUpdates(ctx)
        }
    }

    BackHandler(onBack = onBack)

    val topClear = WindowInsets.statusBars.asPaddingValues().calculateTopPadding() + 78.dp
    // Composer bottom-blur anchor (same geometry as ChatDetail): 64dp
    // card + 6dp padding over the ime/nav inset → message text center
    // line at inset+38dp, card bottom edge 32dp below it.
    val composerBottomInset = WindowInsets.ime.union(WindowInsets.navigationBars)
        .asPaddingValues().calculateBottomPadding()
    val accentColor = MaterialTheme.colorScheme.primary
    val glareLambda: () -> Float = { listState.firstVisibleItemIndex * 0.35f + listState.firstVisibleItemScrollOffset * 0.004f }

    Box(Modifier.fillMaxSize()) {
        Box(
            Modifier.fillMaxSize().ayxEdgeBlurs(
                topStripHeight = topClear,
                topEnabled = ChatStyle.headerBackgroundBlurDp.value > 0,
                topMaxRadius = ayxHeaderBackgroundBlurRadiusDp(),
                // Header text center line: header Box top padding 8 +
                // Row vertical padding 5 + 44dp pill/2 = status+35.
                topCenterFromTop = WindowInsets.statusBars.asPaddingValues()
                    .calculateTopPadding() + 35.dp,
                // Composer bottom gradient, same as ChatDetail/Navi.
                // No blur under the type box in chat (user order).
                bottomStripHeight = 0.dp,
                bottomEnabled = false,
                bottomMaxRadius = ayxNavigationBlurRadiusDp(),
                bottomCenterFromBottom = composerBottomInset + 38.dp,
                bottomBoxEdgeOffset = 32.dp,
                backdropState = LocalAyxChromeBackdrop.current,
                backdropCaptureEnabled = ChatStyle.headerBackgroundBlurDp.value > 0 ||
                    ChatStyle.roundedBoxBlurDp.value > 0 ||
                    ChatStyle.navigationBlurDp.value > 0 ||
                    AyxNaviSettings.liquidGlass.value,
                backdropBackground = MaterialTheme.colorScheme.background,
            ),
        ) {
            wallpaper?.let { Image(it, null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop) }
            Column(Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.ime.union(WindowInsets.navigationBars))) {
                Box(Modifier.weight(1f).fillMaxWidth().clipToBounds()) {
                    if (timeline.isEmpty()) {
                        Box(Modifier.fillMaxSize().padding(top = topClear, bottom = 80.dp, start = 24.dp, end = 24.dp), contentAlignment = Alignment.Center) {
                            StyledSurface(
                                shape = uiShapeFor(22),
                                color = MaterialTheme.colorScheme.surface.copy(alpha = 0.85f),
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.onSurface.copy(alpha = 0.10f)),
                            ) {
                                Column(
                                    Modifier.padding(horizontal = 22.dp, vertical = 18.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    Avatar(AyxSync.AYX_ADMIN_SENDER, "AyX", dpCache, 54.dp, CircleShape)
                                    Text(Lang.t("AyX Support"), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                                    Text(
                                        Lang.t("Send a message, screenshot, or video here. Admin replies arrive directly in this chat."),
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                            }
                        }
                    } else {
                        LazyColumn(
                            state = listState,
                            reverseLayout = true,
                            modifier = Modifier.fillMaxSize().padding(horizontal = 8.dp),
                            contentPadding = PaddingValues(top = topClear, bottom = 80.dp),
                            verticalArrangement = Arrangement.spacedBy(3.dp),
                        ) {
                            item(key = "_pad", contentType = "spacer") { Spacer(Modifier.height(6.dp)) }
                            itemsIndexed(
                                items = timeline,
                                key = { _, item -> item.key },
                                contentType = { _, item -> if (item.mediaUrl != null) "media" else "text" },
                            ) { index, item ->
                                val nextItem = timeline.getOrNull(index + 1)
                                val showDay = nextItem == null || ayxDayBucket(nextItem.ts) != ayxDayBucket(item.ts)
                                Column(Modifier.fillMaxWidth()) {
                                    if (showDay && item.ts > 0L) {
                                        Box(Modifier.fillMaxWidth().padding(vertical = 8.dp), contentAlignment = Alignment.Center) {
                                            TelegramDatePill(label = ayxDayLabel(item.ts), floating = false)
                                        }
                                    }
                                    AyxChatBubbleItem(
                                        item = item,
                                        dark = dark,
                                        accentColor = accentColor,
                                        previewCache = previewCache,
                                        localFiles = localFiles,
                                        glarePhase = glareLambda,
                                        onPhoneClick = onPhoneClick,
                                        onOpenMedia = { f, isVid -> previewMedia = f to isVid },
                                    )
                                }
                            }
                        }
                        TelegramScrollDatePillOverlay(
                            listState = listState,
                            baseIndex = { 1 },
                            resolveTs = { idx -> timeline.getOrNull(idx)?.ts ?: 0L },
                            modifier = Modifier.align(Alignment.TopCenter).padding(top = topClear + 4.dp),
                        )
                    }

                    val showJumpLatest by remember(listState) { derivedStateOf { listState.firstVisibleItemIndex > 2 } }
                    androidx.compose.animation.AnimatedVisibility(
                        visible = showJumpLatest,
                        enter = AyxAnim.fabEnter,
                        exit = AyxAnim.fabExit,
                        modifier = Modifier.align(Alignment.BottomEnd).padding(end = 14.dp, bottom = 84.dp),
                    ) {
                        SmallFloatingActionButton(
                            onClick = { scope.launch { listState.animateScrollToItem(0) } },
                            containerColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.92f),
                            contentColor = MaterialTheme.colorScheme.onSurface,
                        ) { AyxIcon(Icons.Filled.KeyboardArrowDown, "jump to latest") }
                    }

                }
            }
        }

        Box(
            Modifier.align(Alignment.BottomCenter).fillMaxWidth()
                .windowInsetsPadding(WindowInsets.ime.union(WindowInsets.navigationBars)),
        ) {
        // Composer sibling of the blurred container (like the
        // header): inside the recording the bottom blur overlay
        // drew over the type box and hid it.
        // Feedback OFF (live backend config) -> unavailable bar.
        if (AyxSync.feedbackUnavailable.value) {
            Box(
                Modifier.align(Alignment.BottomCenter).fillMaxWidth()
                    .padding(horizontal = 8.dp, vertical = 6.dp)
                    .clip(RoundedCornerShape(28.dp))
                    .background(MaterialTheme.colorScheme.surface.copy(alpha = 0.92f))
                    .padding(horizontal = 18.dp, vertical = 16.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    Lang.t("Currently unavailable"),
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    fontWeight = FontWeight.SemiBold,
                )
            }
        } else Column(Modifier.align(Alignment.BottomCenter).fillMaxWidth()) {
            val hasMedia = attachedUri != null
            val expanded = hasMedia || draft.contains('\n') || draft.length > 26
            LaunchedEffect(expanded) { if (fieldHadFocus) runCatching { fieldFocus.requestFocus() } }

            val inputAlpha = ChatStyle.inputBarAlphaFloat()
            val plusButton: @Composable () -> Unit = {
                IconButton(
                    onClick = { picker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageAndVideo)) },
                    enabled = !sending,
                    // v338: + icon Liquid Glass ON par glass, type box bhi glass.
                    modifier = Modifier.size(48.dp).ayxLiquidGlassButton(CircleShape),
                ) {
                    AyxIcon(Icons.Filled.Add, "add", modifier = Modifier.size(24.dp))
                }
            }
            val sendButton: @Composable () -> Unit = {
                val canSend = !sending && (draft.isNotBlank() || attachedUri != null)
                FilledIconButton(
                    onClick = {
                        if (!canSend) return@FilledIconButton
                        if (TextAnimSettings.enabled.value) textAnimBus.fireSend()
                        val txt = draft.trim()
                        val uri = attachedUri
                        sending = true
                        scope.launch {
                            val res = withContext(Dispatchers.IO) {
                                AyxSync.sendUserMessage(ctx, txt, kind = "feedback", mediaUri = uri)
                            }
                            sending = false
                            if (res.first) {
                                draft = ""
                                attachedUri = null
                                runCatching { listState.animateScrollToItem(0) }
                            } else if (res.second != "feedback_unavailable") {
                                onNotify(res.second)
                            }
                            // feedback_unavailable: unavailable bar
                            // shows via AyxSync.feedbackUnavailable.
                        }
                    },
                    enabled = canSend,
                    modifier = Modifier.size(48.dp).ayxLiquidGlassButton(CircleShape, MaterialTheme.colorScheme.primary)
                        .onGloballyPositioned { lc ->
                            textAnimBus.sendTargetWindow = lc.positionInWindow() + Offset(lc.size.width / 2f, lc.size.height / 2f)
                        },
                    colors = if (AyxNaviSettings.liquidGlass.value) IconButtonDefaults.filledIconButtonColors(
                        containerColor = Color.Transparent,
                        contentColor = Color.White,
                        disabledContainerColor = Color.Transparent,
                        disabledContentColor = Color.White.copy(alpha = 0.5f),
                    ) else IconButtonDefaults.filledIconButtonColors(),
                ) {
                    if (sending) {
                        CircularProgressIndicator(Modifier.size(18.dp), strokeWidth = 2.dp, color = Color.White)
                    } else {
                        AyxIcon(Icons.AutoMirrored.Filled.Send, "send")
                    }
                }
            }
            val composerTextStyle = MaterialTheme.typography.bodyLarge.copy(fontSize = 19.sp)
            val textField: @Composable (Modifier) -> Unit = { mod ->
                if (TextAnimSettings.enabled.value) {
                    AnimatedComposerField(
                        value = draft,
                        onValueChange = { if (it.length <= 2000) draft = it },
                        modifier = mod,
                        maxLines = if (expanded) 8 else 4,
                        focusRequester = fieldFocus,
                        onFocusChanged = { fieldHadFocus = it.isFocused },
                        bus = textAnimBus,
                        textStyle = composerTextStyle,
                    )
                } else {
                    OutlinedTextField(
                        value = draft,
                        onValueChange = { if (it.length <= 2000) draft = it },
                        placeholder = { Text(Lang.t("Message"), style = composerTextStyle) },
                        textStyle = composerTextStyle,
                        maxLines = if (expanded) 8 else 4,
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = Color.Transparent,
                            unfocusedBorderColor = Color.Transparent,
                            focusedContainerColor = Color.Transparent,
                            unfocusedContainerColor = Color.Transparent,
                        ),
                        modifier = mod.focusRequester(fieldFocus).onFocusChanged { fieldHadFocus = it.isFocused },
                    )
                }
            }

            Column(
                Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 8.dp, vertical = 6.dp)
                    .animateContentSize()
                    // Type box bhi real glass (user order 2026-12-22):
                    // wahi ek material jo header/nav ka hai.
                    .then(
                        if (AyxNaviSettings.liquidGlass.value)
                            Modifier.ayxGlass(RoundedCornerShape(28.dp), headerGate = false, cornerDp = 28.dp)
                        else Modifier.clip(RoundedCornerShape(28.dp))
                            .background(MaterialTheme.colorScheme.surface.copy(alpha = inputAlpha))
                            .then(if (inputAlpha < 0.95f) Modifier.border(1.dp, Color.White.copy(alpha = 0.14f), RoundedCornerShape(28.dp)) else Modifier)
                    ),
            ) {
                attachedUri?.let { uri ->
                    var thumbState by remember(uri) { mutableStateOf<Pair<ImageBitmap?, Boolean>>(null to false) }
                    LaunchedEffect(uri) {
                        thumbState = withContext(Dispatchers.IO) { ayxLoadLocalUriThumb(ctx, uri) }
                    }
                    val (thumb, isVid) = thumbState
                    Box(
                        Modifier
                            .padding(start = 12.dp, top = 12.dp, end = 12.dp)
                            .size(104.dp)
                            .clip(uiShapeFor(18))
                            .background(MaterialTheme.colorScheme.surfaceVariant),
                        contentAlignment = Alignment.Center,
                    ) {
                        if (thumb != null) Image(thumb, null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
                        else AyxIcon(Icons.Filled.Image, null, tint = ayxGreen, modifier = Modifier.size(32.dp))
                        if (isVid) {
                            AyxIcon(Icons.Filled.PlayArrow, "play", tint = Color.White, modifier = Modifier.size(38.dp).background(Color.Black.copy(alpha = 0.5f), CircleShape))
                        }
                        IconButton(
                            onClick = { attachedUri = null },
                            enabled = !sending,
                            modifier = Modifier.align(Alignment.TopEnd).padding(4.dp).size(28.dp).background(Color.Black.copy(alpha = 0.55f), CircleShape),
                        ) { AyxIcon(Icons.Filled.Close, "remove", tint = Color.White, modifier = Modifier.size(16.dp)) }
                    }
                }
                if (expanded) {
                    textField(Modifier.fillMaxWidth())
                    Row(Modifier.fillMaxWidth().padding(start = 6.dp, end = 8.dp, bottom = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                        plusButton()
                        Spacer(Modifier.weight(1f))
                        sendButton()
                    }
                } else {
                    Row(
                        Modifier.fillMaxWidth().padding(horizontal = 6.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(2.dp),
                    ) {
                        plusButton()
                        textField(Modifier.weight(1f))
                        sendButton()
                    }
                }
            }
        }
        }

        AyxSupportChatHeader(
            dpCache = dpCache,
            onBack = onBack,
            onOpenAnnouncements = onOpenAnnouncements,
            onOpenFeedback = onOpenFeedback,
            onRefresh = {
                scope.launch {
                    withContext(Dispatchers.IO) { AyxSync.foregroundSync(ctx) }
                    onNotify("Synced")
                }
            },
        )
    }

    previewMedia?.let { (file, isVid) ->
        Dialog(onDismissRequest = { previewMedia = null }, properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false)) {
            Box(Modifier.fillMaxSize().background(Color.Black)) {
                if (isVid) {
                    ExoVideoPlayer(
                        uri = Uri.fromFile(file),
                        headers = emptyMap(),
                        modifier = Modifier.fillMaxSize(),
                        autoPlay = true,
                    )
                } else {
                    var bmp by remember(file.absolutePath) { mutableStateOf<ImageBitmap?>(null) }
                    LaunchedEffect(file.absolutePath) {
                        bmp = withContext(Dispatchers.IO) { ayxLoadLocalFileThumb(file, false, maxEdge = 1600) }
                    }
                    bmp?.let { Image(it, null, Modifier.fillMaxSize(), contentScale = ContentScale.Fit) }
                }
                IconButton(
                    onClick = { previewMedia = null },
                    modifier = Modifier.align(Alignment.TopStart).statusBarsPadding().padding(12.dp)
                        .background(Color.Black.copy(alpha = 0.55f), CircleShape),
                ) {
                    AyxIcon(Icons.AutoMirrored.Filled.ArrowBack, "Close", tint = Color.White)
                }
            }
        }
    }
}

@Composable
private fun AyxChatBubbleItem(
    item: AyxTimelineBubble,
    dark: Boolean,
    accentColor: Color,
    previewCache: MutableMap<String, ImageBitmap?>,
    localFiles: MutableMap<String, File>,
    glarePhase: () -> Float,
    onPhoneClick: (String) -> Unit,
    onOpenMedia: (File, Boolean) -> Unit,
) {
    val ctx = LocalContext.current
    val spec = bubbleSpec(item.fromMe, dark)
    val useGlass = GlassBubblesStore.isActiveFor(item.fromMe)
    val bubbleShape = spec.third

    val cacheKey = item.msgId?.let { "ayx:$it" }
    var mediaFile by remember(item.msgId) { mutableStateOf(item.msgId?.let { localFiles[it] }) }
    var mediaThumb by remember(item.msgId) { mutableStateOf(cacheKey?.let { previewCache[it] }) }
    var mediaLoading by remember(item.msgId) { mutableStateOf(!item.mediaUrl.isNullOrBlank() && mediaThumb == null) }
    var retryTick by remember(item.msgId) { mutableStateOf(0) }
    var videoState by remember(item.msgId) { mutableStateOf(item.isVideo) }

    LaunchedEffect(item.msgId, item.mediaUrl, retryTick) {
        val mid = item.msgId ?: return@LaunchedEffect
        val murl = item.mediaUrl ?: return@LaunchedEffect
        val key = "ayx:$mid"
        if (retryTick == 0 && previewCache[key] != null && localFiles[mid] != null) {
            mediaThumb = previewCache[key]
            mediaFile = localFiles[mid]
            mediaLoading = false
            return@LaunchedEffect
        }
        mediaLoading = mediaThumb == null
        // v8.55: server poster first — it renders even when the original is
        // still downloading or local video frame extraction fails.
        if (mediaThumb == null && !item.mediaThumbUrl.isNullOrBlank()) {
            val tf = withContext(Dispatchers.IO) { AyxSync.ensureMessageThumbLocal(ctx, mid, item.mediaThumbUrl) }
            if (tf != null) {
                val bmp = withContext(Dispatchers.IO) { ayxLoadLocalFileThumb(tf, false, maxEdge = 480) }
                if (bmp != null) {
                    previewCache[key] = bmp
                    mediaThumb = bmp
                }
            }
        }
        val f = withContext(Dispatchers.IO) { AyxSync.ensureMessageMediaLocal(ctx, mid, murl, item.isVideo) }
        if (f != null) {
            localFiles[mid] = f
            mediaFile = f
            // v8.55: sniff the file when the cached row has no mime, so a
            // video is never decoded (and rejected) as an image.
            val vid = item.isVideo || withContext(Dispatchers.IO) { ayxSniffIsVideo(f) }
            videoState = vid
            if (mediaThumb == null) {
                val bmp = withContext(Dispatchers.IO) { ayxLoadLocalFileThumb(f, vid, maxEdge = 480) }
                if (bmp != null) {
                    previewCache[key] = bmp
                    mediaThumb = bmp
                }
            }
        }
        mediaLoading = false
    }

    Row(
        Modifier.fillMaxWidth().padding(vertical = 1.dp),
        horizontalArrangement = if (item.fromMe) Arrangement.End else Arrangement.Start,
    ) {
        Surface(
            color = if (useGlass) Color.Transparent else spec.first,
            shape = bubbleShape,
            modifier = Modifier
                .widthIn(min = 84.dp, max = 300.dp)
                .then(
                    if (useGlass) Modifier.ayxGlassBubble(bubbleShape, spec.first, item.fromMe, dark, accentColor, glarePhase)
                    else Modifier
                ),
        ) {
            Column(Modifier.padding(horizontal = 12.dp, vertical = 8.dp), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                if (!item.fromMe) {
                    Text(
                        Lang.t("AyX"),
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = ayxGreen,
                    )
                }
                if (!item.statusQuote.isNullOrBlank()) {
                    Row(
                        Modifier
                            .fillMaxWidth()
                            .clip(uiShapeFor(10))
                            .background(Color.Black.copy(alpha = 0.16f))
                            .padding(horizontal = 8.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Box(Modifier.width(3.dp).height(26.dp).background(ayxGreen, uiShapeFor(2)))
                        Spacer(Modifier.width(8.dp))
                        Column(Modifier.weight(1f)) {
                            Text(Lang.t("Status"), style = MaterialTheme.typography.labelSmall, color = ayxGreen, fontWeight = FontWeight.SemiBold)
                            Text(item.statusQuote, style = MaterialTheme.typography.bodySmall, color = spec.second.copy(alpha = 0.85f), maxLines = 2, overflow = TextOverflow.Ellipsis)
                        }
                    }
                }
                if (!item.mediaUrl.isNullOrBlank()) {
                    Box(
                        Modifier
                            .widthIn(min = 210.dp, max = 276.dp)
                            .fillMaxWidth()
                            .height(190.dp)
                            .clip(uiShapeFor(12))
                            .background(Color.Black.copy(alpha = 0.25f))
                            .clickable(enabled = mediaFile != null || mediaThumb != null || !mediaLoading) {
                                val f = mediaFile
                                if (f != null) onOpenMedia(f, videoState)
                                else {
                                    // Poster-only or failed state: tap retries the download.
                                    mediaLoading = mediaThumb == null
                                    retryTick++
                                }
                            },
                        contentAlignment = Alignment.Center,
                    ) {
                        val bmp = mediaThumb
                        when {
                            bmp != null -> {
                                Image(bmp, null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
                                if (videoState) {
                                    Box(
                                        Modifier.size(44.dp).clip(CircleShape).background(Color.Black.copy(alpha = 0.55f)),
                                        contentAlignment = Alignment.Center,
                                    ) {
                                        AyxIcon(Icons.Filled.PlayArrow, "Play", tint = Color.White, modifier = Modifier.size(28.dp))
                                    }
                                }
                            }
                            mediaLoading -> CircularProgressIndicator(Modifier.size(24.dp), color = Color.White, strokeWidth = 2.dp)
                            else -> Text(Lang.t("Media unavailable"), style = MaterialTheme.typography.labelSmall, color = Color.White.copy(alpha = 0.75f))
                        }
                    }
                }
                if (item.text.isNotBlank()) {
                    ExpandableChatText(item.text, spec.second, onPhoneClick = onPhoneClick)
                }
                Row(Modifier.align(Alignment.End), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(
                        fmt(item.ts),
                        style = MaterialTheme.typography.labelSmall,
                        color = if (item.fromMe) Color.White.copy(alpha = 0.74f) else spec.second.copy(alpha = 0.62f),
                    )
                    if (item.fromMe) {
                        AyxIcon(Icons.Filled.DoneAll, "Sent", tint = Color.White.copy(alpha = 0.78f), modifier = Modifier.size(14.dp))
                    }
                }
            }
        }
    }
}

/**
 * Redesigned Settings -> Feedback ticket submission screen: category tag chips,
 * framed issue editor, crisp screenshot/video preview, and direct AyX support chat handoff.
 */
@Composable
fun FeedbackTicketScreen(
    onTicketCreated: () -> Unit,
    @Suppress("UNUSED_PARAMETER") onOpenExistingChat: () -> Unit = {},
) {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    LaunchedEffect(Unit) { withContext(Dispatchers.IO) { AyxSync.refreshConfigNow(ctx) } }

    val categories = remember { listOf("Bug", "UI / Design", "Crash", "Feature", "Other") }
    var selectedCategory by remember { mutableStateOf("Bug") }
    var issue by remember { mutableStateOf("") }
    var mediaUri by remember { mutableStateOf<Uri?>(null) }
    var busy by remember { mutableStateOf(false) }
    var errorMsg by remember { mutableStateOf("") }

    val picker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) {
            mediaUri = uri
            errorMsg = ""
        }
    }

    val fbCardBg = AyxCustomThemeStore.settingsUiColorOrNull() ?: MaterialTheme.colorScheme.surfaceContainer
    val fbCardTxt = AyxCustomThemeStore.settingsTextColorOrNull() ?: MaterialTheme.colorScheme.onSurface
    val fbBorder = BorderStroke(1.dp, fbCardTxt.copy(alpha = 0.08f))

    if (AyxSync.feedbackUnavailable.value) {
        Surface(shape = RoundedCornerShape(26.dp), color = fbCardBg, border = fbBorder, modifier = Modifier.fillMaxWidth()) {
            Text(Lang.t("Currently unavailable"), modifier = Modifier.padding(22.dp),
                style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold,
                color = fbCardTxt.copy(alpha = 0.72f))
        }
        return
    }

    // Modern Hero Banner matching app Settings-card style
    Surface(
        shape = RoundedCornerShape(26.dp),
        color = fbCardBg,
        border = fbBorder,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Row(
            Modifier
                .fillMaxWidth()
                .background(
                    Brush.linearGradient(
                        listOf(
                            ayxGreen.copy(alpha = 0.14f),
                            MaterialTheme.colorScheme.primary.copy(alpha = 0.06f),
                            Color.Transparent,
                        ),
                    ),
                )
                .padding(18.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Box(
                Modifier
                    .size(54.dp)
                    .clip(ayxBadgeShape(AyxBadgeShape.FLOWER))
                    .background(ayxGreen.copy(alpha = 0.20f)),
                contentAlignment = Alignment.Center,
            ) {
                AyxIcon(Icons.Filled.SupportAgent, null, tint = ayxGreen, modifier = Modifier.size(28.dp))
            }
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Text(Lang.t("AyX Help & Feedback"), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = fbCardTxt)
                Text(
                    Lang.t("Share a bug, glitch, or idea. Your ticket opens directly in AyX support chat."),
                    style = MaterialTheme.typography.bodySmall,
                    color = fbCardTxt.copy(alpha = 0.68f),
                )
                Row(
                    Modifier.padding(top = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Box(Modifier.size(7.dp).clip(CircleShape).background(ayxGreen))
                    Text(
                        Lang.f("WhatsAyX v%s · Direct support", BuildConfig.VERSION_NAME),
                        style = MaterialTheme.typography.labelSmall,
                        color = ayxGreen,
                        fontWeight = FontWeight.SemiBold,
                    )
                }
            }
        }
    }

    // Topic chips
    Surface(
        shape = RoundedCornerShape(26.dp),
        color = fbCardBg,
        border = fbBorder,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text(
                Lang.t("TOPIC"),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.primary,
                fontWeight = FontWeight.SemiBold,
            )
            androidx.compose.foundation.lazy.LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                itemsIndexed(categories) { _, cat ->
                    val sel = selectedCategory == cat
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = if (sel) ayxGreen else MaterialTheme.colorScheme.surfaceContainerHigh,
                        border = BorderStroke(1.dp, if (sel) ayxGreen else MaterialTheme.colorScheme.onSurface.copy(alpha = 0.08f)),
                        modifier = Modifier.clickable(enabled = !busy) { selectedCategory = cat },
                    ) {
                        Text(
                            Lang.t(cat),
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = if (sel) FontWeight.Bold else FontWeight.Medium,
                            color = if (sel) Color.White else MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                        )
                    }
                }
            }

            Spacer(Modifier.height(2.dp))
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text(
                    Lang.t("DETAILS"),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.primary,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.weight(1f),
                )
                Surface(shape = CircleShape, color = MaterialTheme.colorScheme.surfaceContainerHigh) {
                    Text(
                        Lang.f("%s/2000", issue.length),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(horizontal = 9.dp, vertical = 3.dp),
                    )
                }
            }

            Box(
                Modifier
                    .fillMaxWidth()
                    .clip(uiShapeFor(18))
                    .background(MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.55f))
                    .border(
                        1.2.dp,
                        if (issue.isNotBlank()) ayxGreen.copy(alpha = 0.5f) else MaterialTheme.colorScheme.onSurface.copy(alpha = 0.08f),
                        uiShapeFor(18),
                    )
                    .padding(horizontal = 14.dp, vertical = 14.dp),
            ) {
                BasicTextField(
                    value = issue,
                    onValueChange = {
                        if (it.length <= 2000) {
                            issue = it
                            errorMsg = ""
                        }
                    },
                    textStyle = MaterialTheme.typography.bodyLarge.copy(color = MaterialTheme.colorScheme.onSurface),
                    cursorBrush = SolidColor(ayxGreen),
                    minLines = 4,
                    maxLines = 8,
                    modifier = Modifier.fillMaxWidth(),
                    decorationBox = { inner ->
                        Box {
                            if (issue.isEmpty()) {
                                Text(
                                    Lang.t("What happened? Include steps or what you expected…"),
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            inner()
                        }
                    },
                )
            }
        }
    }

    // Attachment card
    Surface(
        shape = RoundedCornerShape(26.dp),
        color = fbCardBg,
        border = fbBorder,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text(
                Lang.t("SCREENSHOT OR VIDEO (OPTIONAL)"),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.primary,
                fontWeight = FontWeight.SemiBold,
            )

            val currentUri = mediaUri
            if (currentUri == null) {
                Row(
                    Modifier
                        .fillMaxWidth()
                        .clip(uiShapeFor(18))
                        .background(MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.55f))
                        .border(1.dp, ayxGreen.copy(alpha = 0.25f), uiShapeFor(18))
                        .clickable(enabled = !busy) {
                            picker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageAndVideo))
                        }
                        .padding(horizontal = 14.dp, vertical = 16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Box(
                        Modifier
                            .size(44.dp)
                            .clip(ayxBadgeShape(AyxBadgeShape.COOKIE_6))
                            .background(ayxGreen.copy(alpha = 0.16f)),
                        contentAlignment = Alignment.Center,
                    ) {
                        AyxIcon(Icons.Filled.Image, null, tint = ayxGreen, modifier = Modifier.size(22.dp))
                    }
                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(Lang.t("Add screenshot or screen recording"), style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
                        Text(Lang.t("PNG, JPG, WebP or MP4 · up to 25 MB"), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            } else {
                var thumbState by remember(currentUri) { mutableStateOf<Pair<ImageBitmap?, Boolean>>(null to false) }
                var fileName by remember(currentUri) { mutableStateOf("") }
                LaunchedEffect(currentUri) {
                    thumbState = withContext(Dispatchers.IO) { ayxLoadLocalUriThumb(ctx, currentUri) }
                    fileName = withContext(Dispatchers.IO) { ayxUriFileName(ctx, currentUri) }
                }
                val (thumb, isVid) = thumbState
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Box(
                        Modifier
                            .fillMaxWidth()
                            .height(180.dp)
                            .clip(uiShapeFor(18))
                            .background(MaterialTheme.colorScheme.surfaceContainerHigh),
                        contentAlignment = Alignment.Center,
                    ) {
                        if (thumb != null) Image(thumb, null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
                        else AyxIcon(Icons.Filled.Image, null, tint = ayxGreen, modifier = Modifier.size(34.dp))
                        if (isVid) {
                            Box(
                                Modifier.size(46.dp).clip(CircleShape).background(Color.Black.copy(alpha = 0.58f)),
                                contentAlignment = Alignment.Center,
                            ) {
                                AyxIcon(Icons.Filled.PlayArrow, null, tint = Color.White, modifier = Modifier.size(28.dp))
                            }
                        }
                    }
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(fileName, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
                        OutlinedButton(onClick = { picker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageAndVideo)) }, enabled = !busy, shape = uiShapeFor(18)) {
                            Text(Lang.t("Replace"))
                        }
                        OutlinedButton(onClick = { mediaUri = null }, enabled = !busy, shape = uiShapeFor(18)) {
                            Text(Lang.t("Remove"))
                        }
                    }
                }
            }
        }
    }

    if (errorMsg.isNotBlank()) {
        StyledSurface(
            shape = uiShapeFor(16),
            color = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.45f),
            modifier = Modifier.fillMaxWidth(),
        ) {
            Text(
                errorMsg,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.error,
                modifier = Modifier.padding(14.dp),
            )
        }
    }

    val canSubmit = !busy && (issue.isNotBlank() || mediaUri != null)
    Button(
        onClick = {
            busy = true
            errorMsg = ""
            val bodyRaw = issue.trim()
            val txt = if (bodyRaw.isNotBlank()) "[$selectedCategory] $bodyRaw" else "[$selectedCategory] Attached screenshot/video"
            val uri = mediaUri
            scope.launch {
                val res = withContext(Dispatchers.IO) {
                    AyxSync.sendUserMessage(ctx, body = txt, kind = if (selectedCategory == "Feature") "feature" else "bug", mediaUri = uri)
                }
                busy = false
                if (res.first) {
                    issue = ""
                    mediaUri = null
                    AyxToast.show(ctx, Lang.t("Ticket created"), Toast.LENGTH_SHORT)
                    onTicketCreated()
                } else if (res.second == "feedback_unavailable") {
                    errorMsg = Lang.t("Currently unavailable")
                } else {
                    errorMsg = res.second
                    AyxToast.show(ctx, res.second, Toast.LENGTH_SHORT)
                }
            }
        },
        enabled = canSubmit,
        shape = uiShapeFor(28),
        colors = ButtonDefaults.buttonColors(
            containerColor = ayxGreen,
            contentColor = Color.White,
            disabledContainerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
            disabledContentColor = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.42f),
        ),
        modifier = Modifier.fillMaxWidth().height(54.dp),
    ) {
        if (busy) {
            AyxLoadingIndicator(size = 20.dp, color = Color.White)
            Spacer(Modifier.width(10.dp))
            Text(Lang.t("Submitting ticket…"), fontWeight = FontWeight.Bold)
        } else {
            Text(Lang.t("Submit ticket"), fontWeight = FontWeight.Bold, fontSize = 15.sp)
        }
    }
}

/**
 * Full-screen AyX official announcements view (replaces modal popup).
 */
@Composable
fun AyxAnnouncementsScreen(
    annVersion: Int,
    onPhoneClick: (String) -> Unit,
    onOpenSupportChat: () -> Unit,
    topPadding: Dp = 6.dp,
    bottomPadding: Dp = 24.dp,
) {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    var anns by remember { mutableStateOf<List<AyxSync.AdminAnnouncement>>(emptyList()) }
    LaunchedEffect(annVersion) {
        anns = withContext(Dispatchers.IO) { AyxSync.cachedAnnouncements(ctx) }
    }

    LaunchedEffect(Unit) {
        withContext(Dispatchers.IO) {
            AyxSync.foregroundSync(ctx)
            NotificationHelper.cancelUpdates(ctx)
        }
    }

    val annCardBg = AyxCustomThemeStore.settingsUiColorOrNull() ?: MaterialTheme.colorScheme.surfaceContainer
    val annCardTxt = AyxCustomThemeStore.settingsTextColorOrNull() ?: MaterialTheme.colorScheme.onSurface
    val annBorder = BorderStroke(1.dp, annCardTxt.copy(alpha = 0.08f))

    LazyColumn(
        Modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp),
        contentPadding = PaddingValues(top = topPadding, bottom = bottomPadding),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item(key = "ann_header_card") {
            Surface(
                shape = RoundedCornerShape(26.dp),
                color = annCardBg,
                border = annBorder,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    Box(
                        Modifier.size(44.dp).clip(RoundedCornerShape(14.dp)).background(ayxGreen.copy(alpha = 0.16f)),
                        contentAlignment = Alignment.Center,
                    ) {
                        AyxIcon(Icons.Filled.Campaign, null, tint = ayxGreen)
                    }
                    Column(Modifier.weight(1f)) {
                        Text(Lang.t("AyX Announcements"), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = annCardTxt)
                        Text(Lang.t("Official updates and notices"), style = MaterialTheme.typography.bodySmall, color = annCardTxt.copy(alpha = 0.68f))
                    }
                    OutlinedButton(onClick = onOpenSupportChat, shape = CircleShape) {
                        Text(Lang.t("Chat"))
                    }
                }
            }
        }

        if (anns.isEmpty()) {
            item(key = "ann_empty") {
                Box(Modifier.fillMaxWidth().padding(vertical = 48.dp), contentAlignment = Alignment.Center) {
                    Surface(shape = RoundedCornerShape(26.dp), color = annCardBg, border = annBorder, modifier = Modifier.fillMaxWidth()) {
                        Column(Modifier.padding(24.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text(Lang.t("No announcements yet"), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold, color = annCardTxt)
                            Text(Lang.t("Updates from AyX will appear here and in notifications."), style = MaterialTheme.typography.bodySmall, color = annCardTxt.copy(alpha = 0.68f))
                            Spacer(Modifier.height(4.dp))
                            OutlinedButton(shape = CircleShape, onClick = { scope.launch { withContext(Dispatchers.IO) { AyxSync.foregroundSync(ctx) } } }) {
                                Text(Lang.t("Refresh"))
                            }
                        }
                    }
                }
            }
        } else {
            itemsIndexed(anns, key = { _, a -> a.id }) { _, a ->
                Surface(shape = RoundedCornerShape(26.dp), color = annCardBg, border = annBorder, modifier = Modifier.fillMaxWidth()) {
                    Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                            Text(a.title.ifBlank { Lang.t("AyX Update") }, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, color = annCardTxt, modifier = Modifier.weight(1f))
                            val ts = a.publishedAt.takeIf { it > 0L } ?: a.createdAt
                            if (ts > 0L) Text(viewTime(ts), style = MaterialTheme.typography.labelSmall, color = annCardTxt.copy(alpha = 0.62f))
                        }
                        if (a.body.isNotBlank()) {
                            LinkText(a.body, annCardTxt, onPhoneClick = onPhoneClick)
                        }
                    }
                }
            }
        }
    }
}

private fun computeCollapsedChatText(text: String): String? {
    // Diagnostic / crash reports cut cleanly right after "since last update" line.
    val diagIdx = text.indexOf("since last update", ignoreCase = true)
    if (diagIdx >= 0 && text.length > diagIdx + 24) {
        val lineEnd = text.indexOf('\n', startIndex = diagIdx).let { if (it < 0) text.length else it }
        if (lineEnd < text.length - 12) return text.substring(0, lineEnd).trimEnd()
    }
    val lines = text.split('\n')
    if (lines.size > 10) {
        return lines.take(10).joinToString("\n").take(360).trimEnd()
    }
    if (text.length > 340) {
        val cut = text.lastIndexOf(' ', 340).let { if (it > 180) it else 340 }
        return text.substring(0, cut).trimEnd()
    }
    return null
}

/** Smooth expandable message text with "See more" / "See less" for long messages & diagnostic logs. */
@Composable
internal fun ExpandableChatText(
    text: String,
    color: Color,
    onPhoneClick: ((String) -> Unit)? = null,
) {
    val collapsed = remember(text) { computeCollapsedChatText(text) }
    var expanded by remember(text) { mutableStateOf(false) }
    if (collapsed == null) {
        LinkText(text, color, onPhoneClick = onPhoneClick)
    } else {
        Column(
            modifier = Modifier.animateContentSize(
                animationSpec = spring(dampingRatio = 0.85f, stiffness = 420f),
            ),
            verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            LinkText(if (expanded) text else "$collapsed…", color, onPhoneClick = onPhoneClick)
            Text(
                text = if (expanded) Lang.t("See less") else Lang.t("See more"),
                color = if (color.luminance() > 0.5f) Color(0xFF8CC5FF) else IOS_BLUE,
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier
                    .clip(RoundedCornerShape(8.dp))
                    .clickable { expanded = !expanded }
                    .padding(vertical = 2.dp, horizontal = 2.dp),
            )
        }
    }
}
