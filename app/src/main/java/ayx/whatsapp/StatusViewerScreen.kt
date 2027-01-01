package ayx.whatsapp

import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.ui.zIndex
import android.widget.Toast
import java.io.File
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.key
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.awaitHorizontalTouchSlopOrCancellation
import androidx.compose.foundation.gestures.horizontalDrag
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.tween
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.flow.first
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.unit.IntOffset
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Repeat
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.animation.core.spring
import androidx.compose.foundation.BorderStroke
import androidx.compose.material3.ButtonDefaults
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext


@OptIn(ExperimentalFoundationApi::class)
@Composable
internal fun StatusViewer(
    onNotify: (String) -> Unit,
    statuses: List<GatewayClient.StatusItem>,
    startSender: String,
    dpCache: MutableMap<String, ImageBitmap?>,
    onDownload: (GatewayClient.StatusItem) -> Unit,
    onDeleteStatus: (String) -> Unit,
    onReply: (String, GatewayClient.StatusItem, String, (Boolean) -> Unit) -> Unit,
    onSeen: (GatewayClient.StatusItem) -> Unit,
    onForwardStatus: (String) -> Unit = {},
    onOpenChat: ((String) -> Unit)? = null,
    onRefreshStatuses: () -> Unit = {},
    onOpenAyxChat: () -> Unit = {},
    onOpenAyxUpdates: () -> Unit = {},
    onClose: () -> Unit,
    startStatusId: String? = null,
    swipeBackProgress: androidx.compose.runtime.MutableFloatState? = null,
    onSwipeDismiss: (() -> Unit)? = null,
) {
    val groups = remember(statuses) {
        statuses.groupBy { it.sender }.entries
            .sortedWith(compareByDescending<Map.Entry<String, List<GatewayClient.StatusItem>>> { e -> e.value.any { it.mine } }.thenByDescending { e -> e.value.maxOf { it.ts } })
            .map { it.key to it.value.sortedBy { s -> s.ts } }
    }
    if (groups.isEmpty()) { LaunchedEffect(Unit) { onClose() }; return }
    val target = startSender.substringBefore("@").substringBefore(":").filter { it.isDigit() }
    val startGroup = (groups.indexOfFirst { it.first == startSender }.takeIf { it >= 0 }
        ?: if (target.isNotEmpty()) groups.indexOfFirst { g -> g.first.substringBefore("@").substringBefore(":").filter { it.isDigit() } == target } else -1).coerceAtLeast(0)
    val userPager = rememberPagerState(initialPage = startGroup) { groups.size }
    val pagerScope = rememberCoroutineScope()
    val ctx = LocalContext.current
    val selectedBySender = remember(startSender, startStatusId) { mutableStateMapOf<String, String>() }
    var held by remember { mutableStateOf(false) }
    var activePageBlocksSwipe by remember { mutableStateOf(false) }
    var confirmDelete by remember { mutableStateOf<String?>(null) }
    var viewersIds by remember { mutableStateOf<List<String>?>(null) }
    var repostTarget by remember { mutableStateOf<RepostTarget?>(null) }
    var repostCaption by remember { mutableStateOf("") }
    var repostBusy by remember { mutableStateOf(false) }
    val likedState = remember { mutableStateMapOf<String, Boolean>() }
    val viewerScope = rememberCoroutineScope()
    val modalOpen = viewersIds != null || repostTarget != null || repostBusy || confirmDelete != null

    // Keep neighboring 2 users' first unseen items pre-decoded in crisp HQ resolution before swipes occur.
    LaunchedEffect(userPager.currentPage, groups.size) {
        val pg = userPager.currentPage
        withContext(Dispatchers.IO) {
            listOfNotNull(pg, pg + 1, pg - 1, pg + 2).forEach { idx ->
                val grp = groups.getOrNull(idx)?.second ?: return@forEach
                val cand = grp.firstOrNull { it.id != null && !StatusData.isSeen(it.id) } ?: grp.firstOrNull()
                if (cand != null) runCatching { preloadStatusMedia(ctx, cand, allowNetwork = true) }
            }
        }
    }

    val stDensity = LocalDensity.current
    val stWidthPx = LocalConfiguration.current.screenWidthDp.let { with(stDensity) { it.dp.toPx() } }.coerceAtLeast(360f)
    val localStSwipe = remember { mutableFloatStateOf(0f) }
    val stSwipeState = swipeBackProgress ?: localStSwipe
    val edgeHandlePx = with(stDensity) { 38.dp.toPx() }

    ForceLightSystemBarIcons()
    val dismissSmoothly: () -> Unit = {
        pagerScope.launch {
            androidx.compose.animation.core.animate(
                stSwipeState.floatValue,
                1f,
                animationSpec = tween(185, easing = CubicBezierEasing(0.22f, 1f, 0.36f, 1f)),
            ) { v, _ -> stSwipeState.floatValue = v }
            (onSwipeDismiss ?: onClose).invoke()
        }
    }
    BackHandler {
        when {
            viewersIds != null -> viewersIds = null
            repostTarget != null -> if (!repostBusy) repostTarget = null
            confirmDelete != null -> confirmDelete = null
            else -> dismissSmoothly()
        }
    }

    Box(
        Modifier.fillMaxSize().zIndex(100f).graphicsLayer {
            translationX = stSwipeState.floatValue * size.width
        }.pointerInput(Unit) { detectTapGestures { } },
    ) {
        if (stSwipeState.floatValue > 0.001f) {
            Box(
                Modifier.width(16.dp).fillMaxHeight()
                    .offset { IntOffset(-with(stDensity) { 16.dp.roundToPx() }, 0) }
                    .background(Brush.horizontalGradient(listOf(Color.Transparent, Color.Black.copy(alpha = 0.34f)))),
            )
        }
        Box(
            Modifier.fillMaxSize().background(Color.Black)
                .pointerInput(modalOpen, activePageBlocksSwipe, held, userPager.currentPage) {
                    if (!modalOpen && !activePageBlocksSwipe && !held && userPager.currentPage == 0) {
                        awaitEachGesture {
                            val down = awaitFirstDown(requireUnconsumed = false)
                            var overSlop = 0f
                            val drag = awaitHorizontalTouchSlopOrCancellation(down.id) { change, over ->
                                // On the first user status, interactive RIGHT swipe pulls StatusViewer off-screen!
                                if (over > 0f) { overSlop = over; change.consume() }
                            }
                            if (drag != null && overSlop > 0f) {
                                var accPx = (stSwipeState.floatValue * stWidthPx + overSlop).coerceIn(0f, stWidthPx)
                                stSwipeState.floatValue = (accPx / stWidthPx).coerceIn(0f, 1f)
                                val finished = horizontalDrag(drag.id) { change ->
                                    val amt = change.position.x - change.previousPosition.x
                                    if (accPx > 0f || amt > 0f) {
                                        change.consume()
                                        accPx = (accPx + amt).coerceIn(0f, stWidthPx)
                                        stSwipeState.floatValue = (accPx / stWidthPx).coerceIn(0f, 1f)
                                    }
                                }
                                val f = stSwipeState.floatValue
                                if (finished && f >= 0.28f) {
                                    pagerScope.launch {
                                        androidx.compose.animation.core.animate(f, 1f, animationSpec = tween(170, easing = CubicBezierEasing(0.22f, 1f, 0.36f, 1f))) { v, _ ->
                                            stSwipeState.floatValue = v
                                        }
                                        (onSwipeDismiss ?: onClose).invoke()
                                    }
                                } else {
                                    pagerScope.launch {
                                        androidx.compose.animation.core.animate(f, 0f, animationSpec = spring(dampingRatio = 0.85f, stiffness = 420f)) { v, _ ->
                                            stSwipeState.floatValue = v
                                        }
                                    }
                                }
                            }
                        }
                    }
                },
        ) {
        HorizontalPager(
            state = userPager,
            beyondViewportPageCount = 1,
            userScrollEnabled = !modalOpen && !activePageBlocksSwipe && !held,
            key = { idx -> groups.getOrNull(idx)?.first ?: "empty_$idx" },
            modifier = Modifier.fillMaxSize(),
        ) { pg ->
            val group = groups.getOrNull(pg) ?: return@HorizontalPager
            val isTargetUser = pg == userPager.currentPage
            val isSettledUser = isTargetUser && kotlin.math.abs(userPager.currentPageOffsetFraction) < 0.08f
            StatusUserPage(
                group = group,
                initialStatusId = if (pg == startGroup) startStatusId else null,
                selectedBySender = selectedBySender,
                isTargetUser = isTargetUser,
                isSettledUser = isSettledUser,
                isPagerScrolling = userPager.isScrollInProgress,
                held = held,
                onHeldChange = { held = it },
                modalBlocking = modalOpen,
                likedState = likedState,
                dpCache = dpCache,
                onNotify = onNotify,
                onDownload = onDownload,
                onReply = onReply,
                onSeen = onSeen,
                onForwardStatus = onForwardStatus,
                onOpenChat = onOpenChat,
                onRefreshStatuses = onRefreshStatuses,
                onOpenAyxChat = onOpenAyxChat,
                onOpenAyxUpdates = onOpenAyxUpdates,
                onOpenViewers = { ids -> viewersIds = ids },
                onRequestDelete = { id -> confirmDelete = id },
                onOpenRepost = { rt -> repostCaption = rt.item.text; repostTarget = rt },
                onBlocksSwipeChange = { blocked -> if (isTargetUser) activePageBlocksSwipe = blocked },
                onSwitchUser = { delta ->
                    val nextPg = pg + delta
                    if (nextPg in groups.indices) pagerScope.launch { userPager.animateScrollToPage(nextPg) }
                    else if (delta > 0) onClose()
                },
                onClose = onClose,
            )
        }

        // Left-edge swipe-back handle when on user page > 0 (lets middle-screen swipes keep flipping users!)
        if (!modalOpen && !activePageBlocksSwipe && !held && userPager.currentPage > 0) {
            Box(
                Modifier.align(Alignment.CenterStart).width(36.dp).fillMaxHeight()
                    .pointerInput(userPager.currentPage) {
                        awaitEachGesture {
                            val down = awaitFirstDown(requireUnconsumed = false)
                            if (down.position.x <= edgeHandlePx) {
                                var overSlop = 0f
                                val drag = awaitHorizontalTouchSlopOrCancellation(down.id) { change, over ->
                                    if (over > 0f) { overSlop = over; change.consume() }
                                }
                                if (drag != null && overSlop > 0f) {
                                    var accPx = (stSwipeState.floatValue * stWidthPx + overSlop).coerceIn(0f, stWidthPx)
                                    stSwipeState.floatValue = (accPx / stWidthPx).coerceIn(0f, 1f)
                                    val finished = horizontalDrag(drag.id) { change ->
                                        val amt = change.position.x - change.previousPosition.x
                                        if (accPx > 0f || amt > 0f) {
                                            change.consume()
                                            accPx = (accPx + amt).coerceIn(0f, stWidthPx)
                                            stSwipeState.floatValue = (accPx / stWidthPx).coerceIn(0f, 1f)
                                        }
                                    }
                                    val f = stSwipeState.floatValue
                                    if (finished && f >= 0.28f) {
                                        pagerScope.launch {
                                            androidx.compose.animation.core.animate(f, 1f, animationSpec = tween(170, easing = CubicBezierEasing(0.22f, 1f, 0.36f, 1f))) { v, _ ->
                                                stSwipeState.floatValue = v
                                            }
                                            (onSwipeDismiss ?: onClose).invoke()
                                        }
                                    } else {
                                        pagerScope.launch {
                                            androidx.compose.animation.core.animate(f, 0f, animationSpec = spring(dampingRatio = 0.85f, stiffness = 420f)) { v, _ ->
                                                stSwipeState.floatValue = v
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    },
            )
        }

        repostTarget?.let { locked ->
            val snapItem = locked.item
            val typeLabel = when {
                snapItem.mediaType == "video" -> "Video status"
                snapItem.mediaType == "audio" -> "Voice status"
                snapItem.mediaName != null -> "Photo status"
                else -> "Text status"
            }
            Dialog(
                onDismissRequest = { if (!repostBusy) repostTarget = null },
                properties = DialogProperties(usePlatformDefaultWidth = false),
            ) {
                Surface(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp),
                    shape = uiShapeFor(26),
                    color = dialogBg(),
                    border = androidx.compose.foundation.BorderStroke(1.dp, MaterialTheme.colorScheme.onSurface.copy(alpha = 0.10f)),
                    tonalElevation = 0.dp,
                    shadowElevation = 0.dp,
                ) {
                    Column(Modifier.fillMaxWidth()) {
                        Row(
                            Modifier.fillMaxWidth().background(AYX_GREEN.copy(alpha = 0.12f)).padding(horizontal = 18.dp, vertical = 14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Surface(modifier = Modifier.size(40.dp), shape = CircleShape, color = AYX_GREEN.copy(alpha = 0.20f)) {
                                Box(contentAlignment = Alignment.Center) {
                                    AyxIcon(Icons.Filled.Repeat, null, tint = AYX_GREEN, modifier = Modifier.size(20.dp))
                                }
                            }
                            Spacer(Modifier.width(12.dp))
                            Column(Modifier.weight(1f)) {
                                Text(Lang.t("Repost to My Status"), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                                Text(Lang.t("Posts to your WhatsApp status contacts"), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            IconButton(enabled = !repostBusy, onClick = { repostTarget = null }) {
                                AyxIcon(Icons.Filled.Close, "Close")
                            }
                        }
                        Column(Modifier.padding(horizontal = 18.dp, vertical = 16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                            Surface(
                                shape = uiShapeFor(16),
                                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.36f),
                                border = androidx.compose.foundation.BorderStroke(1.dp, MaterialTheme.colorScheme.onSurface.copy(alpha = 0.08f)),
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Row(Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                                    StatusThumbCircle(snapItem, size = 46.dp)
                                    Column(Modifier.weight(1f)) {
                                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                            Text(locked.senderName, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                            Surface(shape = CircleShape, color = AYX_GREEN.copy(alpha = 0.16f)) {
                                                Text(typeLabel, color = AYX_GREEN, style = MaterialTheme.typography.labelSmall, modifier = Modifier.padding(horizontal = 7.dp, vertical = 1.dp))
                                            }
                                        }
                                        val previewText = snapItem.text.trim().ifBlank { "Ready to repost this status" }
                                        Text(previewText, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 2, overflow = TextOverflow.Ellipsis)
                                    }
                                }
                            }
                            OutlinedTextField(
                                value = repostCaption,
                                onValueChange = { repostCaption = it },
                                placeholder = { Text(if (snapItem.mediaName != null) Lang.t("Add a caption (optional)…") else Lang.t("Edit status text…")) },
                                maxLines = 4,
                                enabled = !repostBusy,
                                shape = uiShapeFor(16),
                                colors = OutlinedTextFieldDefaults.colors(
                                    focusedBorderColor = AYX_GREEN,
                                    unfocusedBorderColor = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.16f),
                                ),
                                modifier = Modifier.fillMaxWidth(),
                            )
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                OutlinedButton(enabled = !repostBusy, onClick = { repostTarget = null }, shape = uiShapeFor(24), modifier = Modifier.weight(1f).height(46.dp)) { Text(Lang.t("Cancel")) }
                                Button(
                                    enabled = !repostBusy && (snapItem.mediaName != null || repostCaption.isNotBlank()),
                                    onClick = {
                                        val cap = repostCaption
                                        repostBusy = true
                                        viewerScope.launch {
                                            val res: Pair<Boolean, String> = if (locked.isAdmin) {
                                                val mn = snapItem.mediaName
                                                if (mn != null) {
                                                    val src = StatusMediaCache.fileFor(ctx, mn)
                                                    if (!src.exists() || src.length() <= 0L) {
                                                        false to "Status media not downloaded yet"
                                                    } else {
                                                        val ext = if (snapItem.mediaType == "video") "mp4" else "jpg"
                                                        val tmp = withContext(Dispatchers.IO) {
                                                            File(ctx.cacheDir, "repost_${System.currentTimeMillis()}.$ext").also { src.copyTo(it, overwrite = true) }
                                                        }
                                                        GatewayClient.postStatusFile(snapItem.mediaType ?: "image", tmp, cap.trim(), "all", emptyList())
                                                    }
                                                } else {
                                                    GatewayClient.postTextStatus(cap.trim().ifBlank { snapItem.text }, snapItem.bg ?: "#000000", "all", emptyList())
                                                }
                                            } else {
                                                GatewayClient.repostStatus(
                                                    id = snapItem.id,
                                                    sender = locked.senderJid,
                                                    caption = cap,
                                                    mediaName = snapItem.mediaName,
                                                    mediaType = snapItem.mediaType,
                                                    text = snapItem.text,
                                                    bg = snapItem.bg,
                                                    songTitle = snapItem.songTitle,
                                                    songArtist = snapItem.songArtist,
                                                )
                                            }
                                            repostBusy = false
                                            repostTarget = null
                                            if (res.first) {
                                                AyxToast.show(ctx, Lang.t("✅ Reposted to your status"), Toast.LENGTH_SHORT)
                                                onRefreshStatuses()
                                            } else {
                                                AyxToast.show(ctx, "❌ " + res.second.ifBlank { Lang.t("Repost failed") }, Toast.LENGTH_SHORT)
                                            }
                                        }
                                    },
                                    shape = uiShapeFor(24),
                                    colors = ButtonDefaults.buttonColors(containerColor = AYX_GREEN, contentColor = Color.White),
                                    modifier = Modifier.weight(1f).height(46.dp),
                                ) {
                                    if (repostBusy) {
                                        CircularProgressIndicator(Modifier.size(18.dp), strokeWidth = 2.dp, color = Color.White)
                                        Spacer(Modifier.width(8.dp))
                                    }
                                    Text(if (repostBusy) Lang.t("Posting…") else Lang.t("Repost"), fontWeight = FontWeight.Bold)
                                }
                            }
                        }
                    }
                }
            }
        }
        confirmDelete?.let { id ->
            Dialog(onDismissRequest = { confirmDelete = null }, properties = DialogProperties(usePlatformDefaultWidth = false)) {
                Surface(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 24.dp),
                    shape = uiShapeFor(24),
                    color = dialogBg(),
                    border = androidx.compose.foundation.BorderStroke(1.dp, MaterialTheme.colorScheme.onSurface.copy(alpha = 0.10f)),
                    tonalElevation = 0.dp,
                    shadowElevation = 0.dp,
                ) {
                    Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                            Surface(Modifier.size(40.dp), shape = CircleShape, color = Color(0xFFFF3B30).copy(alpha = 0.15f)) {
                                Box(contentAlignment = Alignment.Center) {
                                    AyxIcon(Icons.Filled.Delete, null, tint = Color(0xFFFF3B30), modifier = Modifier.size(20.dp))
                                }
                            }
                            Column {
                                Text(Lang.t("Delete status?"), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                                Text(Lang.t("This deletes it from WhatsApp and WhatsAyX."), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            OutlinedButton(onClick = { confirmDelete = null }, shape = uiShapeFor(24), modifier = Modifier.weight(1f).height(44.dp)) {
                                Text(Lang.t("Cancel"))
                            }
                            Button(
                                onClick = { confirmDelete = null; onDeleteStatus(id); onClose() },
                                shape = uiShapeFor(24),
                                colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFFF3B30), contentColor = Color.White),
                                modifier = Modifier.weight(1f).height(44.dp),
                            ) { Text(Lang.t("Delete"), fontWeight = FontWeight.Bold) }
                        }
                    }
                }
            }
        }
        viewersIds?.let { ids ->
            StatusViewersSheet(ids, dpCache, onClose = { viewersIds = null })
        }
        }
    }
}
