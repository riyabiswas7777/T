package ayx.whatsapp

import android.graphics.BitmapFactory
import android.os.Build
import android.util.Base64
import android.view.Gravity
import android.view.WindowManager
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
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
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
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
                        Text("Viewed by" + " " + viewers.size, color = Color.White, fontWeight = FontWeight.Medium, style = MaterialTheme.typography.titleLarge, modifier = Modifier.weight(1f))
                        Box {
                            IconButton(onClick = { menu = true }) { AyxIcon(Icons.Filled.MoreVert, "more", tint = Color.White) }
                            DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
                                DropdownMenuItem(text = { Text("Refresh") }, onClick = { menu = false; reload++ })
                            }
                        }
                    }
                    if (loading) {
                        Box(Modifier.fillMaxWidth().padding(36.dp), contentAlignment = Alignment.Center) { CircularProgressIndicator(color = Color.White) }
                    } else if (viewers.isEmpty()) {
                        Text("No views yet", color = Color.White.copy(alpha = 0.6f), modifier = Modifier.padding(24.dp))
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

/** Circular status thumbnail preview shared across My Status row, MyStatusSheet, and Repost dialog. */
@Composable
fun StatusThumbCircle(
    st: GatewayClient.StatusItem,
    size: androidx.compose.ui.unit.Dp = 48.dp,
    modifier: Modifier = Modifier,
) {
    val ctx = LocalContext.current
    val thumbKey = st.id ?: st.mediaName ?: st.thumb ?: st.text
    var bmp by remember(thumbKey) {
        mutableStateOf(
            st.thumb?.let { b64 ->
                runCatching {
                    val raw = Base64.decode(b64, Base64.DEFAULT)
                    BitmapFactory.decodeByteArray(raw, 0, raw.size)?.asImageBitmap()
                }.getOrNull()
            }
        )
    }
    LaunchedEffect(st.mediaName, st.mediaType) {
        val mn = st.mediaName
        if (bmp == null && !mn.isNullOrBlank()) {
            bmp = withContext(Dispatchers.IO) {
                StatusMediaCache.localBitmap(ctx, mn)?.asImageBitmap()
            }
        }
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
                    st.text.trim().ifBlank { "Aa" },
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
    val sorted = remember(mine) { mine.sortedByDescending { it.ts } }
    var viewersForId by remember { mutableStateOf<String?>(null) }
    var confirmDeleteId by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(Unit) {
        runCatching { GatewayClient.syncStatusUploadsFromGateway() }
        while (true) {
            delay(1500)
            val list = GatewayClient.statusUploads.value
            if (list.any { it.state == "pending" }) {
                runCatching { GatewayClient.syncStatusUploadsFromGateway() }
            }
        }
    }

    val activeUploads = remember(uploads) {
        val cutoff = System.currentTimeMillis() - 90_000L
        uploads.filter { it.state == "pending" || (it.state == "error" && it.updatedAt > cutoff) }
    }
    val totalViews = remember(sorted) { sorted.sumOf { it.viewCount } }

    Dialog(
        onDismissRequest = onClose,
        properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false),
    ) {
        val win = (LocalView.current.parent as? DialogWindowProvider)?.window
        SideEffect {
            win?.let { w ->
                w.setGravity(Gravity.BOTTOM)
                w.setLayout(WindowManager.LayoutParams.MATCH_PARENT, WindowManager.LayoutParams.MATCH_PARENT)
                w.setDimAmount(0.45f)
                if (Build.VERSION.SDK_INT >= 31) {
                    w.addFlags(WindowManager.LayoutParams.FLAG_BLUR_BEHIND)
                    w.attributes = w.attributes.apply { blurBehindRadius = 40 }
                }
            }
        }
        Surface(
            modifier = Modifier.fillMaxSize(),
            color = Color(0xFF0E1418),
        ) {
            Column(Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding()) {
                // Top bar
                Row(
                    Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 8.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    IconButton(onClick = onClose) {
                        AyxIcon(Icons.AutoMirrored.Filled.ArrowBack, "Back", tint = Color.White)
                    }
                    Column(Modifier.weight(1f)) {
                        Text(
                            "My status",
                            color = Color.White,
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.SemiBold,
                        )
                        Text(
                            "${sorted.size} uploaded · $totalViews ${if (totalViews == 1) "view" else "views"}",
                            color = Color.White.copy(alpha = 0.65f),
                            style = MaterialTheme.typography.labelMedium,
                        )
                    }
                    Surface(
                        shape = CircleShape,
                        color = Color(0xFF25D366).copy(alpha = 0.18f),
                        border = BorderStroke(1.dp, Color(0xFF25D366).copy(alpha = 0.55f)),
                        modifier = Modifier
                            .clip(CircleShape)
                            .clickable { onClose(); onAddStatus() },
                    ) {
                        Row(
                            Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            AyxIcon(Icons.Filled.Add, null, tint = Color(0xFF25D366), modifier = Modifier.size(16.dp))
                            Text("Add", color = Color(0xFF25D366), style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold)
                        }
                    }
                    Spacer(Modifier.width(6.dp))
                }
                HorizontalDivider(color = Color.White.copy(alpha = 0.08f))

                LazyColumn(
                    Modifier.fillMaxWidth().weight(1f),
                    contentPadding = PaddingValues(vertical = 8.dp),
                ) {
                    if (activeUploads.isNotEmpty()) {
                        items(activeUploads, key = { "up:" + it.uploadId }) { up ->
                            val isErr = up.state == "error"
                            Surface(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 14.dp, vertical = 5.dp),
                                shape = RoundedCornerShape(16.dp),
                                color = if (isErr) Color(0xFF2B1414) else Color(0xFF15251E),
                                border = BorderStroke(
                                    1.dp,
                                    if (isErr) Color(0xFFFF5252).copy(alpha = 0.45f) else Color(0xFF25D366).copy(alpha = 0.4f),
                                ),
                            ) {
                                Row(
                                    Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                                ) {
                                    if (isErr) {
                                        AyxIcon(Icons.Filled.ErrorOutline, null, tint = Color(0xFFFF6B6B), modifier = Modifier.size(26.dp))
                                    } else {
                                        CircularProgressIndicator(
                                            color = Color(0xFF25D366),
                                            strokeWidth = 2.5.dp,
                                            modifier = Modifier.size(26.dp),
                                        )
                                    }
                                    Column(Modifier.weight(1f)) {
                                        val sizeStr = formatUploadBytes(up.bytes)
                                        val titleStr = when {
                                            isErr -> "Failed to upload ${up.type}"
                                            up.stage == "sending" -> "Delivering ${up.type} to ${if (up.recipients > 0) "${up.recipients} contacts" else "contacts"}…"
                                            else -> "Uploading ${up.type}…"
                                        }
                                        Text(titleStr, color = Color.White, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium)
                                        val detail = listOfNotNull(
                                            sizeStr.takeIf { it.isNotBlank() },
                                            up.caption.takeIf { it.isNotBlank() },
                                            if (isErr) up.error.take(90).takeIf { it.isNotBlank() } else null,
                                        ).joinToString(" · ")
                                        if (detail.isNotBlank()) {
                                            Text(
                                                detail,
                                                color = if (isErr) Color(0xFFFF9E9E) else Color.White.copy(alpha = 0.65f),
                                                style = MaterialTheme.typography.bodySmall,
                                                maxLines = 2,
                                                overflow = TextOverflow.Ellipsis,
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }

                    if (sorted.isEmpty() && activeUploads.isEmpty()) {
                        item {
                            Column(
                                Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 28.dp, vertical = 64.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(12.dp),
                            ) {
                                Surface(
                                    modifier = Modifier.size(64.dp),
                                    shape = CircleShape,
                                    color = Color(0xFF25D366).copy(alpha = 0.14f),
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        AyxIcon(Icons.Filled.CloudUpload, null, tint = Color(0xFF25D366), modifier = Modifier.size(30.dp))
                                    }
                                }
                                Text("No status updates yet", color = Color.White, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                                Text(
                                    "Your uploaded photo, video, voice, and text statuses will appear here with view counts.",
                                    color = Color.White.copy(alpha = 0.6f),
                                    style = MaterialTheme.typography.bodySmall,
                                )
                                Button(
                                    onClick = { onClose(); onAddStatus() },
                                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF25D366), contentColor = Color.Black),
                                    shape = RoundedCornerShape(24.dp),
                                ) {
                                    Text("Upload status", fontWeight = FontWeight.Bold)
                                }
                            }
                        }
                    } else {
                        items(sorted, key = { it.id ?: (it.ts.toString() + it.text.hashCode()) }) { st ->
                            var rowMenu by remember { mutableStateOf(false) }
                            val typeBadge = when {
                                st.mediaType == "video" -> "Video"
                                st.mediaType == "audio" -> "Voice"
                                st.mediaName != null -> "Photo"
                                else -> "Text"
                            }
                            Row(
                                Modifier
                                    .fillMaxWidth()
                                    .clickable {
                                        onClose()
                                        onOpenStatus(st)
                                    }
                                    .padding(horizontal = 16.dp, vertical = 12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                StatusThumbCircle(st, size = 50.dp)
                                Spacer(Modifier.width(14.dp))
                                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        Text(
                                            when {
                                                st.deleted -> "Deleted"
                                                st.viewCount == 1 -> "1 view"
                                                else -> "${st.viewCount} views"
                                            },
                                            color = if (st.deleted) Color(0xFFFF7B7B) else Color.White,
                                            style = MaterialTheme.typography.titleMedium,
                                            fontWeight = FontWeight.Medium,
                                            maxLines = 1,
                                        )
                                        Surface(
                                            shape = RoundedCornerShape(6.dp),
                                            color = Color.White.copy(alpha = 0.08f),
                                        ) {
                                            Text(
                                                typeBadge,
                                                color = Color.White.copy(alpha = 0.72f),
                                                style = MaterialTheme.typography.labelSmall,
                                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                                            )
                                        }
                                    }
                                    val timeStr = viewTime(st.ts).ifBlank { "Just now" }
                                    val sub = if (st.text.isNotBlank() && st.mediaName != null) "$timeStr · ${st.text}" else if (st.text.isNotBlank()) "$timeStr · ${st.text}" else timeStr
                                    Text(
                                        sub,
                                        color = Color.White.copy(alpha = 0.58f),
                                        style = MaterialTheme.typography.bodyMedium,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }
                                if (st.viewCount > 0 && !st.deleted) {
                                    IconButton(onClick = { if (st.id != null) viewersForId = st.id }) {
                                        AyxIcon(Icons.Filled.Visibility, "Viewers", tint = Color(0xFF25D366), modifier = Modifier.size(19.dp))
                                    }
                                }
                                Box {
                                    IconButton(onClick = { rowMenu = true }) {
                                        AyxIcon(Icons.Filled.MoreVert, "More", tint = Color.White.copy(alpha = 0.75f))
                                    }
                                    DropdownMenu(expanded = rowMenu, onDismissRequest = { rowMenu = false }) {
                                        if (st.id != null) {
                                            DropdownMenuItem(
                                                text = { Text("Viewed by (${st.viewCount})") },
                                                onClick = { rowMenu = false; viewersForId = st.id },
                                            )
                                        }
                                        if (st.id != null && !st.deleted) {
                                            DropdownMenuItem(
                                                text = { Text("Forward") },
                                                onClick = { rowMenu = false; onClose(); onForwardStatus(st.id!!) },
                                            )
                                        }
                                        if (st.mediaName != null) {
                                            DropdownMenuItem(
                                                text = { Text("Save") },
                                                onClick = { rowMenu = false; onDownloadStatus(st) },
                                            )
                                        }
                                        if (st.id != null && !st.deleted) {
                                            DropdownMenuItem(
                                                text = { Text("Delete", color = Color(0xFFFF5252)) },
                                                onClick = { rowMenu = false; confirmDeleteId = st.id },
                                            )
                                        }
                                    }
                                }
                            }
                            HorizontalDivider(color = Color.White.copy(alpha = 0.05f), modifier = Modifier.padding(start = 80.dp))
                        }
                    }
                }
            }
        }

        viewersForId?.let { sid ->
            StatusViewersSheet(listOf(sid), dpCache, onClose = { viewersForId = null; onRefresh() })
        }
        confirmDeleteId?.let { did ->
            AlertDialog(
                onDismissRequest = { confirmDeleteId = null },
                containerColor = Color(0xFF161D22),
                title = { Text("Delete status?", color = Color.White) },
                text = { Text("This status will be deleted from WhatsApp and WhatsAyX.", color = Color.White.copy(alpha = 0.75f)) },
                confirmButton = {
                    TextButton(onClick = { confirmDeleteId = null; onDeleteStatus(did) }) {
                        Text("Delete", color = Color(0xFFFF5252), fontWeight = FontWeight.Bold)
                    }
                },
                dismissButton = {
                    TextButton(onClick = { confirmDeleteId = null }) {
                        Text("Cancel", color = Color.White.copy(alpha = 0.8f))
                    }
                },
            )
        }
    }
}
