package ayx.whatsapp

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
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.basicMarquee
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.isSystemInDarkTheme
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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.AttachFile
import androidx.compose.material.icons.filled.BugReport
import androidx.compose.material.icons.filled.Campaign
import androidx.compose.material.icons.filled.Chat
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DoneAll
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import ayx.whatsapp.ui.BlurElement
import ayx.whatsapp.ui.ayxGlassAlpha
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
        sameYear && todayDay == msgDay -> "Today"
        sameYear && todayDay - msgDay == 1 -> "Yesterday"
        else -> SimpleDateFormat("d MMMM yyyy", Locale.getDefault()).format(Date(ts))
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
            while (opts.outWidth / ss > 720 || opts.outHeight / ss > 720) ss *= 2
            val opts2 = BitmapFactory.Options().apply { inSampleSize = ss }
            ctx.contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, opts2)?.asImageBitmap() }
        }
    }.getOrNull()
    return bmp to isVideo
}

private fun ayxLoadLocalFileThumb(file: File, isVideo: Boolean): ImageBitmap? {
    return runCatching {
        if (isVideo) {
            val mmr = MediaMetadataRetriever()
            try {
                mmr.setDataSource(file.absolutePath)
                mmr.getFrameAtTime(0)?.asImageBitmap()
            } finally {
                runCatching { mmr.release() }
            }
        } else {
            val opts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            BitmapFactory.decodeFile(file.absolutePath, opts)
            var ss = 1
            while (opts.outWidth / ss > 900 || opts.outHeight / ss > 900) ss *= 2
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

    Box(Modifier.fillMaxWidth().statusBarsPadding().padding(start = 4.dp, end = 8.dp, top = 8.dp, bottom = 6.dp)) {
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
                            "AyX",
                            maxLines = 1,
                            fontWeight = FontWeight.Bold,
                            color = onBar,
                            style = MaterialTheme.typography.titleMedium,
                            modifier = Modifier.basicMarquee(),
                        )
                        Text(
                            "Official support",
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
                        shadowElevation = 12.dp,
                        border = BorderStroke(1.dp, Color.White.copy(alpha = 0.12f)),
                    ) {
                        DropdownMenuItem(
                            text = { Text("Updates & announcements") },
                            leadingIcon = { AyxIcon(Icons.Filled.Campaign, null, tint = ayxGreen) },
                            onClick = { menu = false; onOpenAnnouncements() },
                        )
                        DropdownMenuItem(
                            text = { Text("Create ticket") },
                            leadingIcon = { AyxIcon(Icons.Filled.BugReport, null, tint = Color(0xFF4DD07A)) },
                            onClick = { menu = false; onOpenFeedback() },
                        )
                        DropdownMenuItem(
                            text = { Text("Refresh chat") },
                            leadingIcon = { AyxIcon(Icons.Filled.Refresh, null, tint = onBar) },
                            onClick = { menu = false; onRefresh() },
                        )
                    }
                }
            } else if (pillOn) {
                Box(Modifier.weight(1f).clip(pillShape).background(pillBg).border(BorderStroke(1.dp, onBar.copy(alpha = 0.20f)), pillShape)) {
                    Row(Modifier.padding(start = 2.dp, end = 2.dp, top = 5.dp, bottom = 5.dp), verticalAlignment = Alignment.CenterVertically) {
                        IconButton(onClick = onBack) { AyxIcon(Icons.AutoMirrored.Filled.ArrowBack, "back", tint = onBar) }
                        Avatar(AyxSync.AYX_ADMIN_SENDER, "AyX", dpCache, 38.dp, CircleShape)
                        Spacer(Modifier.width(10.dp))
                        Column(Modifier.weight(1f)) {
                            Text("AyX", maxLines = 1, fontWeight = FontWeight.Bold, color = onBar, style = MaterialTheme.typography.titleMedium, modifier = Modifier.basicMarquee())
                            Text("Official support", style = MaterialTheme.typography.labelSmall, color = ayxGreen, maxLines = 1)
                        }
                        Box {
                            IconButton(onClick = { menu = true }) { AyxIcon(Icons.Filled.MoreVert, "menu", tint = onBar) }
                            DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
                                DropdownMenuItem(text = { Text("Updates & announcements") }, onClick = { menu = false; onOpenAnnouncements() })
                                DropdownMenuItem(text = { Text("Create ticket") }, onClick = { menu = false; onOpenFeedback() })
                                DropdownMenuItem(text = { Text("Refresh chat") }, onClick = { menu = false; onRefresh() })
                            }
                        }
                    }
                }
            } else {
                IconButton(onClick = onBack) { AyxIcon(Icons.AutoMirrored.Filled.ArrowBack, "back", tint = onBar) }
                Avatar(AyxSync.AYX_ADMIN_SENDER, "AyX", dpCache, 38.dp, CircleShape)
                Spacer(Modifier.width(10.dp))
                Column(Modifier.weight(1f)) {
                    Text("AyX", maxLines = 1, fontWeight = FontWeight.Bold, color = onBar, style = MaterialTheme.typography.titleMedium, modifier = Modifier.basicMarquee())
                    Text("Official support", style = MaterialTheme.typography.labelSmall, color = ayxGreen, maxLines = 1)
                }
                Box {
                    IconButton(onClick = { menu = true }) { AyxIcon(Icons.Filled.MoreVert, "menu", tint = onBar) }
                    DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
                        DropdownMenuItem(text = { Text("Updates & announcements") }, onClick = { menu = false; onOpenAnnouncements() })
                        DropdownMenuItem(text = { Text("Create ticket") }, onClick = { menu = false; onOpenFeedback() })
                        DropdownMenuItem(text = { Text("Refresh chat") }, onClick = { menu = false; onRefresh() })
                    }
                }
            }
        }
    }
}

/**
 * Full-screen AyX official support chat matching standard WhatsAyX chats (wallpaper, bubbles, glass composer).
 */
@Composable
fun AyxSupportChatScreen(
    dpCache: MutableMap<String, ImageBitmap?>,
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
    val dark = isSystemInDarkTheme()
    val listState = rememberLazyListState()

    var draft by remember { mutableStateOf("") }
    var attachedUri by remember { mutableStateOf<Uri?>(null) }
    var sending by remember { mutableStateOf(false) }
    var previewMedia by remember { mutableStateOf<Pair<File, Boolean>?>(null) }

    val picker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) attachedUri = uri
    }

    val timeline = remember(msgVersion) {
        val raw = AyxSync.cachedMessages(ctx)
        val out = ArrayList<AyxTimelineBubble>(raw.size * 2)
        for (m in raw) {
            val cleanBody = ayxCleanStatusQuotePrefix(m.body, m.statusText)
            val isVid = m.mediaMime?.startsWith("video/") == true || m.mediaMime == "video"
            out.add(
                AyxTimelineBubble(
                    key = "u:${m.id}",
                    fromMe = true,
                    text = cleanBody,
                    ts = m.createdAt,
                    statusQuote = m.statusText?.takeIf { it.isNotBlank() },
                    msgId = m.id,
                    mediaUrl = m.mediaUrl,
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

    LaunchedEffect(Unit) {
        AyxSync.markMessagesRead(ctx)
        NotificationHelper.cancelUpdates(ctx)
        while (true) {
            withContext(Dispatchers.IO) { AyxSync.foregroundSync(ctx) }
            delay(6_000L)
        }
    }
    LaunchedEffect(msgVersion) {
        AyxSync.markMessagesRead(ctx)
        NotificationHelper.cancelUpdates(ctx)
    }

    BackHandler(onBack = onBack)

    val topClear = WindowInsets.statusBars.asPaddingValues().calculateTopPadding() + 78.dp
    val accentColor = MaterialTheme.colorScheme.primary

    Box(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
        if (wallpaper != null) {
            Image(
                bitmap = wallpaper,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize(),
            )
            if (dark) {
                Box(Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.25f)))
            }
        }

        Column(Modifier.fillMaxSize().imePadding()) {
            Box(Modifier.fillMaxWidth().weight(1f)) {
                if (timeline.isEmpty()) {
                    Box(Modifier.fillMaxSize().padding(top = topClear, start = 24.dp, end = 24.dp), contentAlignment = Alignment.Center) {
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
                                Text("AyX Support", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                                Text(
                                    "Send a message, screenshot, or video here. Admin replies arrive directly in this chat.",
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
                        modifier = Modifier
                            .fillMaxSize()
                            .ayxTopBlur(topClear, AyxHeaderSettings.floating.value && AyxHeaderSettings.scrollBlur.value, AyxHeaderSettings.radiusDp()),
                        contentPadding = PaddingValues(start = 10.dp, end = 10.dp, top = topClear + 8.dp, bottom = 10.dp),
                        verticalArrangement = Arrangement.spacedBy(5.dp),
                    ) {
                        itemsIndexed(timeline, key = { _, item -> item.key }) { index, item ->
                            AyxChatBubbleItem(
                                item = item,
                                dark = dark,
                                accentColor = accentColor,
                                onPhoneClick = onPhoneClick,
                                onOpenMedia = { f, isVid -> previewMedia = f to isVid },
                            )
                            val nextItem = timeline.getOrNull(index + 1)
                            val showDay = nextItem == null || ayxDayBucket(nextItem.ts) != ayxDayBucket(item.ts)
                            if (showDay && item.ts > 0L) {
                                Box(Modifier.fillMaxWidth().padding(vertical = 8.dp), contentAlignment = Alignment.Center) {
                                    Surface(
                                        shape = uiShapeFor(14),
                                        color = MaterialTheme.colorScheme.surface.copy(alpha = 0.82f),
                                        border = BorderStroke(0.5.dp, MaterialTheme.colorScheme.onSurface.copy(alpha = 0.10f)),
                                    ) {
                                        Text(
                                            ayxDayLabel(item.ts),
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp),
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // Bottom floating frosted composer matching ChatDetail
            Column(
                Modifier
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .padding(horizontal = 10.dp, vertical = 8.dp),
            ) {
                Surface(
                    shape = uiShapeFor(26),
                    color = MaterialTheme.colorScheme.surface.copy(alpha = ayxGlassAlpha(0.90f, BlurElement.BOTTOM_SHEET)),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.onSurface.copy(alpha = 0.14f)),
                    shadowElevation = 6.dp,
                ) {
                    Column(Modifier.fillMaxWidth()) {
                        attachedUri?.let { uri ->
                            val (thumb, isVid) = remember(uri) { ayxLoadLocalUriThumb(ctx, uri) }
                            val fileName = remember(uri) { ayxUriFileName(ctx, uri) }
                            Row(
                                Modifier
                                    .fillMaxWidth()
                                    .padding(start = 12.dp, end = 8.dp, top = 10.dp, bottom = 4.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                Box(
                                    Modifier
                                        .size(56.dp)
                                        .clip(uiShapeFor(12))
                                        .background(MaterialTheme.colorScheme.surfaceVariant),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    if (thumb != null) {
                                        Image(thumb, null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
                                    } else {
                                        AyxIcon(Icons.Filled.Image, null, tint = ayxGreen)
                                    }
                                    if (isVid) {
                                        Box(
                                            Modifier.size(24.dp).clip(CircleShape).background(Color.Black.copy(alpha = 0.55f)),
                                            contentAlignment = Alignment.Center,
                                        ) {
                                            AyxIcon(Icons.Filled.PlayArrow, null, tint = Color.White, modifier = Modifier.size(16.dp))
                                        }
                                    }
                                }
                                Column(Modifier.weight(1f)) {
                                    Text(if (isVid) "Video attached" else "Photo attached", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold, color = ayxGreen)
                                    Text(fileName, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                }
                                IconButton(onClick = { attachedUri = null }, enabled = !sending) {
                                    AyxIcon(Icons.Filled.Close, "Remove attachment")
                                }
                            }
                        }

                        Row(
                            Modifier
                                .fillMaxWidth()
                                .padding(start = 6.dp, end = 6.dp, top = 4.dp, bottom = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            IconButton(
                                onClick = { picker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageAndVideo)) },
                                enabled = !sending,
                            ) {
                                AyxIcon(Icons.Filled.AttachFile, "Attach media", tint = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            BasicTextField(
                                value = draft,
                                onValueChange = { if (it.length <= 2000) draft = it },
                                textStyle = MaterialTheme.typography.bodyLarge.copy(color = MaterialTheme.colorScheme.onSurface),
                                cursorBrush = SolidColor(ayxGreen),
                                maxLines = 5,
                                modifier = Modifier.weight(1f).padding(vertical = 10.dp),
                                decorationBox = { inner ->
                                    Box {
                                        if (draft.isEmpty()) {
                                            Text("Message", style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                        }
                                        inner()
                                    }
                                },
                            )
                            val canSend = !sending && (draft.isNotBlank() || attachedUri != null)
                            Surface(
                                shape = CircleShape,
                                color = if (canSend) ayxGreen else MaterialTheme.colorScheme.surfaceVariant,
                                modifier = Modifier
                                    .size(42.dp)
                                    .clip(CircleShape)
                                    .clickable(enabled = canSend) {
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
                                            } else {
                                                onNotify(res.second)
                                            }
                                        }
                                    },
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    if (sending) {
                                        CircularProgressIndicator(Modifier.size(18.dp), strokeWidth = 2.dp, color = Color.White)
                                    } else {
                                        AyxIcon(
                                            Icons.AutoMirrored.Filled.Send,
                                            "Send",
                                            tint = if (canSend) Color.White else MaterialTheme.colorScheme.onSurfaceVariant,
                                            modifier = Modifier.size(20.dp),
                                        )
                                    }
                                }
                            }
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
                    val bmp = remember(file.absolutePath) { ayxLoadLocalFileThumb(file, false) }
                    if (bmp != null) {
                        Image(bmp, null, Modifier.fillMaxSize(), contentScale = ContentScale.Fit)
                    }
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
    onPhoneClick: (String) -> Unit,
    onOpenMedia: (File, Boolean) -> Unit,
) {
    val ctx = LocalContext.current
    val spec = bubbleSpec(item.fromMe, dark)
    val useGlass = GlassBubblesStore.isActiveFor(item.fromMe)
    val bubbleShape = spec.third

    var mediaFile by remember(item.msgId, item.mediaUrl) { mutableStateOf<File?>(null) }
    var mediaThumb by remember(item.msgId, item.mediaUrl) { mutableStateOf<ImageBitmap?>(null) }
    var mediaLoading by remember(item.msgId, item.mediaUrl) { mutableStateOf(!item.mediaUrl.isNullOrBlank()) }

    LaunchedEffect(item.msgId, item.mediaUrl) {
        val mid = item.msgId
        val murl = item.mediaUrl
        if (!mid.isNullOrBlank() && !murl.isNullOrBlank()) {
            mediaLoading = true
            val f = withContext(Dispatchers.IO) { AyxSync.ensureMessageMediaLocal(ctx, mid, murl) }
            mediaFile = f
            if (f != null) {
                mediaThumb = withContext(Dispatchers.IO) { ayxLoadLocalFileThumb(f, item.isVideo) }
            }
            mediaLoading = false
        }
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
                    if (useGlass) Modifier.ayxGlassBubble(bubbleShape, spec.first, item.fromMe, dark, accentColor)
                    else Modifier
                ),
        ) {
            Column(Modifier.padding(horizontal = 12.dp, vertical = 8.dp), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                if (!item.fromMe) {
                    Text(
                        "AyX",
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
                            Text("Status", style = MaterialTheme.typography.labelSmall, color = ayxGreen, fontWeight = FontWeight.SemiBold)
                            Text(item.statusQuote, style = MaterialTheme.typography.bodySmall, color = spec.second.copy(alpha = 0.85f), maxLines = 2, overflow = TextOverflow.Ellipsis)
                        }
                    }
                }
                if (!item.mediaUrl.isNullOrBlank()) {
                    Box(
                        Modifier
                            .fillMaxWidth()
                            .heightIn(min = 140.dp, max = 210.dp)
                            .clip(uiShapeFor(12))
                            .background(Color.Black.copy(alpha = 0.25f))
                            .clickable(enabled = mediaFile != null) { mediaFile?.let { onOpenMedia(it, item.isVideo) } },
                        contentAlignment = Alignment.Center,
                    ) {
                        val bmp = mediaThumb
                        when {
                            bmp != null -> {
                                Image(bmp, null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
                                if (item.isVideo) {
                                    Box(
                                        Modifier.size(44.dp).clip(CircleShape).background(Color.Black.copy(alpha = 0.55f)),
                                        contentAlignment = Alignment.Center,
                                    ) {
                                        AyxIcon(Icons.Filled.PlayArrow, "Play", tint = Color.White, modifier = Modifier.size(28.dp))
                                    }
                                }
                            }
                            mediaLoading -> CircularProgressIndicator(Modifier.size(24.dp), color = Color.White, strokeWidth = 2.dp)
                            else -> Text("Media unavailable", style = MaterialTheme.typography.labelSmall, color = Color.White.copy(alpha = 0.75f))
                        }
                    }
                }
                if (item.text.isNotBlank()) {
                    LinkText(item.text, spec.second, onPhoneClick = onPhoneClick)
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
 * Settings -> Feedback ticket submission screen: upload screenshot + type issue -> Create ticket -> opens full AyX chat.
 */
@Composable
fun FeedbackTicketScreen(
    onTicketCreated: () -> Unit,
    onOpenExistingChat: () -> Unit,
) {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    val existingCount = remember(AyxSync.messagesVersion.value) { AyxSync.cachedMessages(ctx).size }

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

    StyledSurface(
        shape = uiShapeFor(26),
        color = MaterialTheme.colorScheme.surfaceContainer,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Row(
            Modifier.padding(18.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Surface(
                modifier = Modifier.size(48.dp),
                shape = CircleShape,
                color = ayxGreen.copy(alpha = 0.16f),
            ) {
                Box(contentAlignment = Alignment.Center) {
                    AyxIcon(Icons.Filled.BugReport, null, tint = ayxGreen, modifier = Modifier.size(24.dp))
                }
            }
            Column(Modifier.weight(1f)) {
                Text("AyX Support Ticket", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                Text(
                    "Attach a screenshot or video and describe your issue. Your AyX chat window opens right away.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }

    SettingsGroup("Screenshot or video (optional)") {
        val currentUri = mediaUri
        if (currentUri == null) {
            Row(
                Modifier
                    .fillMaxWidth()
                    .clip(uiShapeFor(16))
                    .border(1.dp, MaterialTheme.colorScheme.onSurface.copy(alpha = 0.14f), uiShapeFor(16))
                    .clickable(enabled = !busy) {
                        picker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageAndVideo))
                    }
                    .padding(horizontal = 16.dp, vertical = 22.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.Center,
            ) {
                AyxIcon(Icons.Filled.Image, null, tint = ayxGreen, modifier = Modifier.size(22.dp))
                Spacer(Modifier.width(10.dp))
                Text("Upload screenshot", style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold, color = ayxGreen)
            }
        } else {
            val (thumb, isVid) = remember(currentUri) { ayxLoadLocalUriThumb(ctx, currentUri) }
            val fileName = remember(currentUri) { ayxUriFileName(ctx, currentUri) }
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Box(
                    Modifier
                        .fillMaxWidth()
                        .height(170.dp)
                        .clip(uiShapeFor(16))
                        .background(MaterialTheme.colorScheme.surfaceVariant),
                    contentAlignment = Alignment.Center,
                ) {
                    if (thumb != null) Image(thumb, null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
                    else AyxIcon(Icons.Filled.Image, null, tint = ayxGreen, modifier = Modifier.size(34.dp))
                    if (isVid) {
                        Box(
                            Modifier.size(44.dp).clip(CircleShape).background(Color.Black.copy(alpha = 0.55f)),
                            contentAlignment = Alignment.Center,
                        ) {
                            AyxIcon(Icons.Filled.PlayArrow, null, tint = Color.White, modifier = Modifier.size(26.dp))
                        }
                    }
                }
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(fileName, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
                    OutlinedButton(onClick = { picker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageAndVideo)) }, enabled = !busy, shape = uiShapeFor(18)) {
                        Text("Change")
                    }
                    OutlinedButton(onClick = { mediaUri = null }, enabled = !busy, shape = uiShapeFor(18)) {
                        Text("Remove")
                    }
                }
            }
        }
    }

    SettingsGroup("Describe your issue") {
        OutlinedTextField(
            value = issue,
            onValueChange = {
                if (it.length <= 2000) {
                    issue = it
                    errorMsg = ""
                }
            },
            placeholder = { Text("Type your issue or feedback…") },
            minLines = 4,
            maxLines = 8,
            shape = uiShapeFor(16),
            colors = OutlinedTextFieldDefaults.colors(
                focusedBorderColor = ayxGreen,
                unfocusedBorderColor = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.14f),
            ),
            modifier = Modifier.fillMaxWidth(),
        )
        Text(
            "${issue.length}/2000",
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.align(Alignment.End).padding(top = 6.dp),
        )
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
            val txt = issue.trim()
            val uri = mediaUri
            scope.launch {
                val res = withContext(Dispatchers.IO) {
                    AyxSync.sendUserMessage(ctx, body = txt, kind = "bug", mediaUri = uri)
                }
                busy = false
                if (res.first) {
                    issue = ""
                    mediaUri = null
                    Toast.makeText(ctx, "Ticket created", Toast.LENGTH_SHORT).show()
                    onTicketCreated()
                } else {
                    errorMsg = res.second
                    Toast.makeText(ctx, res.second, Toast.LENGTH_SHORT).show()
                }
            }
        },
        enabled = canSubmit,
        shape = uiShapeFor(24),
        colors = ButtonDefaults.buttonColors(containerColor = ayxGreen, contentColor = Color.White),
        modifier = Modifier.fillMaxWidth().height(52.dp),
    ) {
        if (busy) {
            CircularProgressIndicator(Modifier.size(20.dp), strokeWidth = 2.dp, color = Color.White)
            Spacer(Modifier.width(10.dp))
            Text("Creating ticket…", fontWeight = FontWeight.Bold)
        } else {
            Text("Create ticket", fontWeight = FontWeight.Bold, fontSize = 15.sp)
        }
    }

    if (existingCount > 0) {
        OutlinedButton(
            onClick = onOpenExistingChat,
            shape = uiShapeFor(24),
            modifier = Modifier.fillMaxWidth().height(48.dp),
        ) {
            AyxIcon(Icons.Filled.Chat, null, tint = ayxGreen, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(8.dp))
            Text("Open AyX support chat", fontWeight = FontWeight.SemiBold)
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
) {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    val anns = remember(annVersion) { AyxSync.cachedAnnouncements(ctx) }

    LaunchedEffect(Unit) {
        withContext(Dispatchers.IO) { AyxSync.foregroundSync(ctx) }
        NotificationHelper.cancelUpdates(ctx)
    }

    Column(
        Modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Spacer(Modifier.height(6.dp))
        StyledSurface(shape = uiShapeFor(24), color = MaterialTheme.colorScheme.surfaceContainer, modifier = Modifier.fillMaxWidth()) {
            Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Surface(Modifier.size(44.dp), shape = CircleShape, color = ayxGreen.copy(alpha = 0.16f)) {
                    Box(contentAlignment = Alignment.Center) {
                        AyxIcon(Icons.Filled.Campaign, null, tint = ayxGreen)
                    }
                }
                Column(Modifier.weight(1f)) {
                    Text("AyX Announcements", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    Text("Official updates and notices", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                OutlinedButton(onClick = onOpenSupportChat, shape = uiShapeFor(18)) {
                    Text("Chat")
                }
            }
        }

        if (anns.isEmpty()) {
            Box(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                StyledSurface(shape = uiShapeFor(24), color = MaterialTheme.colorScheme.surfaceContainer) {
                    Column(Modifier.padding(24.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("No announcements yet", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                        Text("Updates from AyX will appear here and in notifications.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Spacer(Modifier.height(4.dp))
                        OutlinedButton(onClick = { scope.launch { withContext(Dispatchers.IO) { AyxSync.foregroundSync(ctx) } } }) {
                            Text("Refresh")
                        }
                    }
                }
            }
        } else {
            LazyColumn(
                Modifier.weight(1f).fillMaxWidth(),
                contentPadding = PaddingValues(bottom = 24.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                itemsIndexed(anns, key = { _, a -> a.id }) { _, a ->
                    StyledSurface(shape = uiShapeFor(22), color = MaterialTheme.colorScheme.surfaceContainer, modifier = Modifier.fillMaxWidth()) {
                        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                                Text(a.title.ifBlank { "AyX Update" }, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                                val ts = a.publishedAt.takeIf { it > 0L } ?: a.createdAt
                                if (ts > 0L) Text(viewTime(ts), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            if (a.body.isNotBlank()) {
                                LinkText(a.body, MaterialTheme.colorScheme.onSurface, onPhoneClick = onPhoneClick)
                            }
                        }
                    }
                }
            }
        }
    }
}
