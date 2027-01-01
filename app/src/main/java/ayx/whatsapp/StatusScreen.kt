package ayx.whatsapp

import ayx.whatsapp.core.AyxMotion
import ayx.whatsapp.core.ayxPress
import ayx.whatsapp.ui.AyxFadeInListItem
import ayx.whatsapp.ui.safeBlur
import android.graphics.Bitmap
import android.os.Build
import android.provider.Settings
import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.key
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.animation.core.tween
import androidx.compose.animation.core.Animatable
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.platform.LocalHapticFeedback
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withTimeoutOrNull
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.PagerDefaults
import androidx.compose.foundation.pager.PagerSnapDistance
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.ui.geometry.Rect
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Group
import androidx.compose.material.icons.filled.Search
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.Language
import androidx.compose.material.icons.filled.Chat
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.alpha
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.LinkAnnotation
import androidx.compose.ui.text.TextLinkStyles
import androidx.compose.ui.text.withLink
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.window.Dialog
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.foundation.BorderStroke
import kotlinx.coroutines.delay


@OptIn(ExperimentalFoundationApi::class)
@Composable
internal fun ChatsWithStatus(rows: List<ChatRow>, statuses: List<GatewayClient.StatusItem>, dpCache: MutableMap<String, ImageBitmap?>, query: String, page: Int, topInset: androidx.compose.ui.unit.Dp, ayxSnippet: String, onPageChange: (Int) -> Unit, onLoadStatuses: () -> Unit, onOpenStatus: (GatewayClient.StatusItem) -> Unit, onToggleStatusReveal: () -> Unit, onToggleChatReveal: () -> Unit, onDelete: (String) -> Unit, onOpen: (String) -> Unit, chatListState: LazyListState, clearedUnread: Map<String, Long> = emptyMap(), updateBlur: Boolean = false, pickerOpen: Boolean = false, searchMode: Boolean = false, onSearchQuery: (String) -> Unit = {}, listPresence: Map<String, GatewayClient.Presence> = emptyMap(), beyondViewport: Int = 1, paused: Boolean = false, onPagerScrollingChange: (Boolean) -> Unit = {}, onPagerPositionChange: (Float) -> Unit = {}, onOpenMyStatusSheet: () -> Unit = {}, onAddStatus: () -> Unit = {}, statusListState: LazyListState = rememberLazyListState(), settingsListState: LazyListState = rememberLazyListState(), navStyle: String = "classic", settingsStatus: GatewayClient.Status = GatewayClient.Status(), onOpenSettingsPage: (String) -> Unit = {}, onOpenSettingsSearch: () -> Unit = {}) {
    val navTabs = AyxNaviSettings.tabs()
    val pageCount = navTabs.size
    val statusPg = navTabs.indexOf("status").coerceAtLeast(0)
    val groupListState = rememberLazyListState()
    val communityListState = rememberLazyListState()
    val clampedPage = page.coerceIn(0, pageCount - 1)
    val pager = rememberPagerState(initialPage = clampedPage) { pageCount }
    // content scrolls BEHIND the glass header (topInset) and the floating bottom nav (bottom)
    val contentPad = androidx.compose.foundation.layout.PaddingValues(top = topInset + 6.dp, bottom = 168.dp)
    // v161: the chat-list search box lives HERE (a light-blur pill under
    // the unchanged glass header) instead of replacing the header title.
    val homeSearchFocus = remember { FocusRequester() }
    LaunchedEffect(searchMode) { if (searchMode) { delay(350); runCatching { homeSearchFocus.requestFocus() } } }
    // bottom-nav tap (page) ↔ swipe (pager) stay in sync without canceling user fling mid-swipe.
    val latestClamped by rememberUpdatedState(clampedPage)
    val latestOnPageChange by rememberUpdatedState(onPageChange)
    val latestOnPagerScrollingChange by rememberUpdatedState(onPagerScrollingChange)
    val latestOnPagerPositionChange by rememberUpdatedState(onPagerPositionChange)
    LaunchedEffect(pager, pageCount) {
        // Continuous position for the floating Navi indicator. This is
        // deliberately separate from the settled-page callback below:
        // the indicator must track the finger, not jump after settle.
        snapshotFlow {
            (pager.currentPage + pager.currentPageOffsetFraction)
                .coerceIn(0f, (pageCount - 1).coerceAtLeast(0).toFloat())
        }.collect { position -> latestOnPagerPositionChange(position) }
    }
    LaunchedEffect(pager) {
        snapshotFlow { pager.isScrollInProgress }
            .distinctUntilChanged()
            .collect { scrolling ->
                AyxInteractionGate.pagerScrolling = scrolling
                latestOnPagerScrollingChange(scrolling)
            }
    }
    DisposableEffect(Unit) {
        onDispose {
            AyxInteractionGate.pagerScrolling = false
            latestOnPagerScrollingChange(false)
        }
    }
    // Programmatic page target (tab tap / Settings Back). While one is
    // pending, a pager settle on some OTHER page must not overwrite it:
    // Back tapped while the pager was still settling into Settings set
    // page=0, the settle then reported page=2 back up, and the Back was
    // lost — the user had to wait 1-2s and press Back again.
    val pendingPageTarget = remember { mutableStateOf<Int?>(null) }
    LaunchedEffect(pager) {
        snapshotFlow { if (!pager.isScrollInProgress) pager.currentPage else -1 }
            .filter { it >= 0 }
            .distinctUntilChanged()
            .collect { settled ->
                val pending = pendingPageTarget.value
                if (pending != null) {
                    if (settled == pending) pendingPageTarget.value = null
                    // else: stale settle from before the tap — ignore it,
                    // the effect below drives the pager to the target.
                } else if (settled != latestClamped) latestOnPageChange(settled)
            }
    }
    LaunchedEffect(clampedPage, pageCount) {
        if (pager.currentPage >= pageCount) {
            pager.scrollToPage(pageCount - 1)
        } else if (pager.currentPage != clampedPage) {
            pendingPageTarget.value = clampedPage
            // If a swipe/settle is still running, wait for it to finish
            // instead of silently dropping the navigation (old bug).
            if (pager.isScrollInProgress) {
                withTimeoutOrNull(900L) {
                    snapshotFlow { pager.isScrollInProgress }.first { !it }
                }
            }
            if (latestClamped == clampedPage && pager.currentPage != clampedPage) {
                pager.animateScrollToPage(
                    page = clampedPage,
                    animationSpec = tween(280, easing = AyxMotion.EaseOutStrong),
                )
            }
            if (pager.currentPage == clampedPage) pendingPageTarget.value = null
        }
    }
    LaunchedEffect(pager, paused) {
        snapshotFlow { (pager.settledPage == statusPg && !pager.isScrollInProgress && !paused) }
            .distinctUntilChanged()
            .collect { active ->
                if (active) {
                    // Let swipe-settle finish cleanly at 120Hz before kicking off network/IO sync.
                    delay(300L)
                    while (pager.settledPage == statusPg && !pager.isScrollInProgress && !paused) {
                        onLoadStatuses()
                        delay(5000)
                    }
                }
            }
    }
    // v156: while the update dialog is up, blur ONLY this content pager
    // (chats + status pages). The floating glass header is a sibling overlay in
    // GatewayApp, outside this pager, so it stays perfectly sharp.
    val updateBlurDp by animateDpAsState(if (updateBlur) 18.dp else 0.dp, label = "updateblur")
    val homePagerFling = PagerDefaults.flingBehavior(
        state = pager,
        pagerSnapDistance = PagerSnapDistance.atMost(1),
        snapAnimationSpec = spring(dampingRatio = Spring.DampingRatioNoBouncy, stiffness = Spring.StiffnessMedium),
    )
    HorizontalPager(
        state = pager,
        beyondViewportPageCount = beyondViewport,
        flingBehavior = homePagerFling,
        modifier = Modifier.fillMaxSize().clipToBounds().then(if (updateBlurDp > 0.dp) Modifier.safeBlur(updateBlurDp) else Modifier),
    ) { pg ->
        Box(Modifier.fillMaxSize().clipToBounds()) {
            if (pg == 0) {
                if (searchMode) {
                    Column(Modifier.fillMaxSize()) {
                        // Light-blur search pill: translucent fill (the
                        // app's glass treatment) — the header above it is
                        // the original one, untouched (v161).
                        val siteTag = remember { runCatching { NodeBridge.nativeVault(null, 3) }.getOrDefault("") }
                        val siteHit = siteTag.isNotEmpty() && query.contains(siteTag, ignoreCase = true)
                        if (AyxHeaderSettings.floating.value) { if (siteHit) Spacer(Modifier.height(topInset + 6.dp)) } else Box(Modifier.fillMaxWidth().padding(top = topInset + 6.dp, start = 12.dp, end = 12.dp, bottom = 6.dp)) {
                            if (TextAnimSettings.enabled.value) {
                                AnimatedOutlinedField(query, onSearchQuery, placeholderText = Lang.t("Search chats"),
                                    singleLine = true, shape = uiShapeFor(24),
                                    containerColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.55f),
                                    borderColor = Color.Transparent, focusedBorderColor = Color.Transparent,
                                    leadingIcon = { AyxIcon(Icons.Filled.Search, null, tint = IOS_BLUE) },
                                    modifier = Modifier.fillMaxWidth().focusRequester(homeSearchFocus))
                            } else {
                                OutlinedTextField(query, onSearchQuery, placeholder = { Text(Lang.t("Search chats")) },
                                    leadingIcon = { AyxIcon(Icons.Filled.Search, null, tint = IOS_BLUE) }, singleLine = true, shape = uiShapeFor(24),
                                    colors = OutlinedTextFieldDefaults.colors(focusedBorderColor = Color.Transparent, unfocusedBorderColor = Color.Transparent,
                                        focusedContainerColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.55f), unfocusedContainerColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.55f)),
                                    modifier = Modifier.fillMaxWidth().focusRequester(homeSearchFocus))
                            }
                        }
                        if (siteHit) {
                            val ctx = LocalContext.current
                            val cfgVer2 = AyxSync.configVersion.value
                            val webUrl = remember(cfgVer2) { AyxSync.appConfig(ctx)?.links?.website.orEmpty() }
                            val webHost = remember(webUrl) { webUrl.removePrefix("https://").removePrefix("http://").trimEnd('/') }
                            Row(Modifier.fillMaxWidth().padding(start = 12.dp, end = 12.dp, bottom = 6.dp)
                                .clip(uiShapeFor(14))
                                .background(MaterialTheme.colorScheme.surface.copy(alpha = 0.55f))
                                .clickable { if (webUrl.isNotBlank()) runCatching { openUrl(ctx, webUrl) } }
                                .padding(horizontal = 12.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically) {
                                AyxIcon(Icons.Filled.Language, null, tint = AYX_GREEN, modifier = Modifier.size(22.dp))
                                Spacer(Modifier.width(12.dp))
                                Column(Modifier.weight(1f)) {
                                    Text(Lang.f("%s — Apps & Digital Experiences", siteTag.uppercase()), style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    Text(Lang.f("%s — Visit website", webHost.ifBlank { siteTag }), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                }
                                AyxIcon(Icons.AutoMirrored.Filled.ArrowForward, null, tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(18.dp))
                            }
                        }
                        Box(Modifier.weight(1f)) {
                            ChatList(rows, dpCache, query, androidx.compose.foundation.layout.PaddingValues(top = if (AyxHeaderSettings.floating.value && !siteHit) topInset + 6.dp else 6.dp, bottom = 168.dp), ayxSnippet, onToggleChatReveal, onDelete, onOpen, chatListState, clearedUnread, listPresence)
                        }
                    }
                } else ChatList(rows, dpCache, query, contentPad, ayxSnippet, onToggleChatReveal, onDelete, onOpen, chatListState, clearedUnread, listPresence)
            }
            else if (navTabs.getOrNull(pg) == "group" || navTabs.getOrNull(pg) == "community") {
                // Group tab: sirf group chats (personal/community nahi).
                // Community tab: sirf community (announcement + uske groups).
                val isComm = navTabs[pg] == "community"
                val tabRows = rows.filter { if (isComm) it.inCommunity else it.isGroup && !it.inCommunity }
                ChatList(tabRows, dpCache, query, contentPad, ayxSnippet, onToggleChatReveal, onDelete, onOpen,
                    if (isComm) communityListState else groupListState, clearedUnread, listPresence)
            }
            else if (pg == statusPg) {
                // v286 (user order 2026-11-15 23:59 IST): while the New Story
                // picker is open, BLUR the status list behind it — but NOT
                // the "WhatsAyX" header, which lives outside this pager and
                // stays bright and sharp (the picker Dialog now has no dim).
                // Same conditional-blur pattern as updateBlur (an unconditional
                // .blur(0.dp) still routes the list through the blur layer).
                val pickerBlur by animateDpAsState(if (pickerOpen) 18.dp else 0.dp, tween(210), label = "pickerBlur")
                Box(Modifier.fillMaxSize().then(if (pickerBlur > 0.5.dp) Modifier.safeBlur(pickerBlur) else Modifier)) {
                    StatusScreen(statuses, contentPad, onOpenStatus, dpCache, onToggleStatusReveal, onOpenMyStatusSheet, onAddStatus, statusListState, searchQuery = if (searchMode) query else "")
                }
            } else {
                SettingsHome(
                    status = settingsStatus,
                    contentPadding = androidx.compose.foundation.layout.PaddingValues(top = topInset + 20.dp, bottom = 24.dp),
                    listState = settingsListState,
                    onOpenSearch = onOpenSettingsSearch,
                    onOpen = onOpenSettingsPage,
                )
            }
        }
    }
}


/** v178: process-stable entrance-cascade key for the status list — same
 * bug class as HomeCascadeKey: a fresh key per StatusScreen mount replayed
 * the cascade over a scrolled status list on every tab re-entry. */
private object StatusCascadeKey { val key: Long = System.nanoTime(); val at: Long = System.currentTimeMillis() }


@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun StatusScreen(statuses: List<GatewayClient.StatusItem>, contentPad: androidx.compose.foundation.layout.PaddingValues, onOpen: (GatewayClient.StatusItem) -> Unit, dpCache: MutableMap<String, ImageBitmap?>, onToggleReveal: () -> Unit, onOpenMyStatusSheet: () -> Unit = {}, onAddStatus: () -> Unit = {}, listState: LazyListState = rememberLazyListState(), searchQuery: String = "") {
    val version = StatusData.seenVersion.value            // recompose + reorder the moment a status is viewed
    val uploads by GatewayClient.statusUploads.collectAsState()
    val pendingUploads = uploads.filter { it.state == "pending" }
    val statusMountKey = StatusCascadeKey.key
    val revealStatus = StatusFlags.reveal
    fun statusStaggerMs(@Suppress("UNUSED_PARAMETER") index: Int): Int = 0
    val mine = remember(statuses) { statuses.filter { it.mine && !it.deleted }.sortedByDescending { it.ts } }
    val totalMyViews = remember(mine) { mine.sumOf { it.viewCount } }
    val others = remember(statuses) { statuses.filter { !it.mine } }
    val (unread, read, muted) = remember(others, version, revealStatus, StatusFlags.hidden.toMap(), StatusFlags.muted.toMap()) {
        val groups = others.groupBy { it.sender }.entries.filter { it.key == AyxSync.AYX_ADMIN_SENDER || revealStatus || !StatusFlags.isHidden(it.key) }
        val active = groups.filter { it.key == AyxSync.AYX_ADMIN_SENDER || !StatusFlags.isMuted(it.key) }
        val u = active.filter { !StatusData.groupSeen(it.value) }.sortedByDescending { e -> e.value.maxOf { it.ts } }
        val r = active.filter { StatusData.groupSeen(it.value) }.sortedByDescending { e -> e.value.maxOf { it.ts } }
        val m = groups.filter { it.key != AyxSync.AYX_ADMIN_SENDER && StatusFlags.isMuted(it.key) }.sortedByDescending { e -> e.value.maxOf { it.ts } }
        Triple(u, r, m)
    }
    val groups = unread + read + muted
    // Status search (header search on the Status tab): filter sender
    // groups by display name / saved contact name / number. The query
    // used to reach only the chat list, so typing a name here did
    // nothing at all.
    val statusSearchQ = searchQuery.trim()
    fun statusMatches(entry: Map.Entry<String, List<GatewayClient.StatusItem>>): Boolean {
        if (statusSearchQ.isEmpty()) return true
        val latest = entry.value.maxByOrNull { it.ts }
        val displayName = if (entry.key == AyxSync.AYX_ADMIN_SENDER) "AyX"
            else ContactStore.nameFor(entry.key) ?: latest?.name.orEmpty()
        return displayName.contains(statusSearchQ, ignoreCase = true) ||
            entry.key.substringBefore("@").contains(statusSearchQ)
    }
    val fUnread = remember(unread, statusSearchQ) { unread.filter { statusMatches(it) } }
    val fRead = remember(read, statusSearchQ) { read.filter { statusMatches(it) } }
    val fMuted = remember(muted, statusSearchQ) { muted.filter { statusMatches(it) } }

    val statusHaptics = LocalHapticFeedback.current
    var menuSender by remember { mutableStateOf<String?>(null) }
    var menuAnchor by remember { mutableStateOf<androidx.compose.ui.geometry.Rect?>(null) }
    var myStatusMenuAnchor by remember { mutableStateOf<androidx.compose.ui.geometry.Rect?>(null) }
    var showMyStatusMenu by remember { mutableStateOf(false) }
    val statusMenuShown = menuSender != null || showMyStatusMenu
    DisposableEffect(statusMenuShown) {
        if (statusMenuShown) IosSelectionSettings.homeContextMenuCount.intValue++
        onDispose {
            if (statusMenuShown && IosSelectionSettings.homeContextMenuCount.intValue > 0) {
                IosSelectionSettings.homeContextMenuCount.intValue--
            }
        }
    }

    val statusBlurDp by animateDpAsState(
        targetValue = if (statusMenuShown && IosSelectionSettings.enabled.value) 12.dp else 0.dp,
        animationSpec = tween(160),
        label = "statusListBlur",
    )
    LazyColumn(
        Modifier
            .fillMaxSize()
            .clipToBounds()
            .motionBlur(listState)
            .then(if (statusBlurDp.value >= 0.5f) Modifier.safeBlur(statusBlurDp) else Modifier),
        state = listState,
        contentPadding = contentPad,
    ) {
        // While searching by name, only matching senders show.
        if (statusSearchQ.isEmpty()) item {
            Text(if (StatusFlags.reveal) Lang.t("My Status · showing hidden") else Lang.t("My Status"),
                style = MaterialTheme.typography.labelMedium, color = IOS_BLUE,
                modifier = Modifier.combinedClickable(interactionSource = remember { MutableInteractionSource() }, indication = null,
                    onClick = {}, onLongClick = onToggleReveal).padding(start = 14.dp, top = 12.dp, bottom = 2.dp))
            if (mine.isEmpty() && pendingUploads.isEmpty()) {
                Row(
                    Modifier
                        .fillMaxWidth()
                        .clickable { onAddStatus() }
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Box(contentAlignment = Alignment.BottomEnd) {
                        Box(Modifier.size(50.dp).clip(CircleShape).background(AYX_GREEN.copy(alpha = 0.14f)), contentAlignment = Alignment.Center) {
                            AyxIcon(Icons.Filled.Add, "add status", tint = AYX_GREEN, modifier = Modifier.size(24.dp))
                        }
                    }
                    Spacer(Modifier.width(12.dp))
                    Column(Modifier.weight(1f)) {
                        Text(Lang.t("My Status"), style = MaterialTheme.typography.bodyLarge, maxLines = 1)
                        Text(Lang.t("Tap to add status update (0 uploaded)"), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            } else {
                val st = mine.firstOrNull()
                val activeUp = pendingUploads.firstOrNull()
                val myRowCoords = remember { arrayOfNulls<LayoutCoordinates>(1) }
                Row(
                    Modifier
                        .fillMaxWidth()
                        .onGloballyPositioned { myRowCoords[0] = it }
                        .combinedClickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null,
                            onClick = { onOpenMyStatusSheet() },
                            onLongClick = {
                                statusHaptics.performHapticFeedback(HapticFeedbackType.LongPress)
                                myStatusMenuAnchor = myRowCoords[0]?.takeIf { c -> c.isAttached }?.boundsInWindow()
                                showMyStatusMenu = true
                            },
                        )
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Box(Modifier.size(54.dp), contentAlignment = Alignment.Center) {
                        if (st != null) {
                            Box(
                                Modifier
                                    .size(52.dp)
                                    .border(2.dp, AYX_GREEN, CircleShape)
                                    .padding(3.dp)
                                    .clip(CircleShape)
                                    .clickable { onAddStatus() },
                                contentAlignment = Alignment.Center,
                            ) {
                                StatusThumbCircle(st, size = 44.dp)
                            }
                        } else {
                            Box(Modifier.size(50.dp).clip(CircleShape).background(AYX_GREEN.copy(alpha = 0.16f)), contentAlignment = Alignment.Center) {
                                CircularProgressIndicator(color = AYX_GREEN, strokeWidth = 2.5.dp, modifier = Modifier.size(24.dp))
                            }
                        }
                        Box(
                            Modifier
                                .align(Alignment.BottomEnd)
                                .size(20.dp)
                                // Liquid Glass ON: Status + badge glass (green halka), size same.
                                .then(
                                    if (AyxNaviSettings.liquidGlass.value)
                                        Modifier.ayxGlass(CircleShape, headerGate = false, sliceBackdrop = false, refractionK = 0f).background(AYX_GREEN.copy(alpha = 0.35f))
                                    else Modifier.clip(CircleShape).background(AYX_GREEN)
                                        .border(1.5.dp, MaterialTheme.colorScheme.surface, CircleShape)
                                )
                                .clickable { onAddStatus() },
                            contentAlignment = Alignment.Center,
                        ) {
                            AyxIcon(Icons.Filled.Add, "add", tint = Color.White, modifier = Modifier.size(13.dp))
                        }
                    }
                    Spacer(Modifier.width(12.dp))
                    Column(Modifier.weight(1f)) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text(Lang.t("My Status"), style = MaterialTheme.typography.bodyLarge, maxLines = 1)
                            Surface(
                                shape = CircleShape,
                                color = if (AyxNaviSettings.liquidGlass.value) Color.Transparent else AYX_GREEN.copy(alpha = 0.16f),
                                modifier = if (AyxNaviSettings.liquidGlass.value) Modifier.ayxGlass(CircleShape, headerGate = false, sliceBackdrop = false, refractionK = 0f) else Modifier,
                            ) {
                                Text(
                                    Lang.f("%s uploaded", mine.size),
                                    color = AYX_GREEN,
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.SemiBold,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
                                )
                            }
                        }
                        if (activeUp != null) {
                            Text(
                                formatUploadProgressHeadline(activeUp),
                                style = MaterialTheme.typography.bodySmall,
                                color = AYX_GREEN,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Spacer(Modifier.height(4.dp))
                            if (activeUp.progress > 0) {
                                LinearProgressIndicator(
                                    progress = { (activeUp.progress / 100f).coerceIn(0.02f, 1f) },
                                    color = AYX_GREEN,
                                    trackColor = AYX_GREEN.copy(alpha = 0.18f),
                                    modifier = Modifier.fillMaxWidth().height(3.dp).clip(CircleShape),
                                )
                            } else {
                                LinearProgressIndicator(
                                    color = AYX_GREEN,
                                    trackColor = AYX_GREEN.copy(alpha = 0.18f),
                                    modifier = Modifier.fillMaxWidth().height(3.dp).clip(CircleShape),
                                )
                            }
                        } else if (st != null) {
                            val delCount = mine.count { it.deleted }
                            val sub = buildString {
                                append("$totalMyViews ${if (totalMyViews == 1) "view" else "views"}")
                                append(" · ")
                                append(fmt(st.ts))
                                if (delCount > 0) append(" · $delCount deleted")
                            }
                            Text(Lang.t(sub),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                    AyxIcon(Icons.AutoMirrored.Filled.KeyboardArrowRight, "View uploads", tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(20.dp))
                }
            }
        }
        if (fUnread.isNotEmpty()) itemsIndexed(fUnread.toList(), key = { _, e -> "u:" + e.key }, contentType = { _, _ -> "status" }) { idx, entry ->
            AyxFadeInListItem(key = "$statusMountKey:u:${entry.key}", index = idx, delayMs = statusStaggerMs(idx)) {
                StatusRow(entry.key, entry.value, seen = false, dpCache = dpCache, onOpen = onOpen, onLongPress = { s, rect ->
                    statusHaptics.performHapticFeedback(HapticFeedbackType.LongPress)
                    menuAnchor = rect
                    menuSender = s
                })
            }
        }
        if (fRead.isNotEmpty()) item { StatusSectionHeader(Lang.t("Viewed updates")) }
        itemsIndexed(fRead.toList(), key = { _, e -> "v:" + e.key }, contentType = { _, _ -> "status" }) { idx, entry ->
            AyxFadeInListItem(key = "$statusMountKey:v:${entry.key}", index = unread.size + idx, delayMs = statusStaggerMs(unread.size + idx)) {
                StatusRow(entry.key, entry.value, seen = true, dpCache = dpCache, onOpen = onOpen, onLongPress = { s, rect ->
                    statusHaptics.performHapticFeedback(HapticFeedbackType.LongPress)
                    menuAnchor = rect
                    menuSender = s
                })
            }
        }
        if (fMuted.isNotEmpty()) item { StatusSectionHeader(Lang.t("Muted updates")) }
        itemsIndexed(fMuted.toList(), key = { _, e -> "m:" + e.key }, contentType = { _, _ -> "status" }) { idx, entry ->
            AyxFadeInListItem(key = "$statusMountKey:m:${entry.key}", index = unread.size + read.size + idx, delayMs = statusStaggerMs(unread.size + read.size + idx)) {
                StatusRow(entry.key, entry.value, seen = StatusData.groupSeen(entry.value), dpCache = dpCache, onOpen = onOpen, onLongPress = { s, rect ->
                    statusHaptics.performHapticFeedback(HapticFeedbackType.LongPress)
                    menuAnchor = rect
                    menuSender = s
                })
            }
        }
        if (fUnread.isEmpty() && fRead.isEmpty() && fMuted.isEmpty()) item { Box(Modifier.fillMaxWidth().padding(24.dp), contentAlignment = Alignment.Center) { Text(if (statusSearchQ.isNotEmpty()) Lang.t("No status found") else Lang.t("No recent updates"), color = MaterialTheme.colorScheme.onSurfaceVariant) } }
    }

    if (showMyStatusMenu) {
        val stLatest = mine.firstOrNull()
        val cardBg = MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.94f)
        val borderCol = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.10f)
        val myActions = buildList {
            if (stLatest != null) add(IosMenuAction("Open latest status", IosGlyph.VIEW, onClick = { showMyStatusMenu = false; onOpen(stLatest) }))
            add(IosMenuAction("Manage My Status", IosGlyph.INFO, onClick = { showMyStatusMenu = false; onOpenMyStatusSheet() }))
            add(IosMenuAction("Add new status", IosGlyph.EDIT, onClick = { showMyStatusMenu = false; onAddStatus() }))
        }
        IosContextOverlay(
            anchor = myStatusMenuAnchor,
            alignEnd = false,
            headerLabel = "${mine.size} uploaded · $totalMyViews ${if (totalMyViews == 1) "view" else "views"}",
            actions = myActions,
            onDismiss = { showMyStatusMenu = false },
            menuWidth = 236.dp,
            preview = { _ ->
                Surface(shape = RoundedCornerShape(18.dp), color = cardBg, shadowElevation = 0.dp, border = BorderStroke(0.75.dp, borderCol), modifier = Modifier.fillMaxWidth()) {
                    Row(Modifier.padding(horizontal = 14.dp, vertical = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                        if (stLatest != null) StatusThumbCircle(stLatest, size = 48.dp)
                        Spacer(Modifier.width(12.dp))
                        Column(Modifier.weight(1f)) {
                            Text(Lang.t("My Status"), style = MaterialTheme.typography.titleSmall)
                            Text(
                                Lang.f("%s uploaded · %s %s", mine.size, totalMyViews, if (totalMyViews == 1) Lang.t("view") else Lang.t("views")),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                }
            },
        )
    }

    menuSender?.let { sender ->
        val senderList = groups.find { it.key == sender }?.value ?: others.filter { it.sender == sender }
        if (senderList.isNotEmpty()) {
            StatusActionSheet(
                sender = sender,
                list = senderList,
                seen = StatusData.groupSeen(senderList),
                dpCache = dpCache,
                anchor = menuAnchor,
                onDismiss = { menuSender = null },
                onOpen = { st -> menuSender = null; onOpen(st) },
            )
        } else {
            menuSender = null
        }
    }
}


@Composable
private fun StatusTimeRow(list: List<GatewayClient.StatusItem>, ts: Long) {
    val allDeleted = list.all { it.deleted }
    val delCount = list.count { it.deleted }
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(
            if (allDeleted) fmt(ts) else list.size.toString() + Lang.t(" update(s) · ") + fmt(ts),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f, fill = false),
        )
        if (delCount > 0) {
            Text(
                if (allDeleted) Lang.t("· Deleted") else Lang.f("· %s deleted", delCount),
                style = MaterialTheme.typography.labelSmall,
                color = AYX_RED,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
            )
        }
    }
}


@Composable
private fun StatusSectionHeader(text: String) {
    Text(text, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.padding(start = 14.dp, top = 10.dp, bottom = 2.dp))
}


// status list row with a WhatsApp-style seen/unseen ring + iOS long-press menu (matches chat & home long-press)
@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun StatusRow(
    sender: String,
    list: List<GatewayClient.StatusItem>,
    seen: Boolean,
    dpCache: MutableMap<String, ImageBitmap?>,
    onOpen: (GatewayClient.StatusItem) -> Unit,
    onLongPress: (String, androidx.compose.ui.geometry.Rect?) -> Unit = { _, _ -> },
) {
    val latest = list.maxByOrNull { it.ts } ?: list.first()
    val isAdmin = sender == AyxSync.AYX_ADMIN_SENDER
    val rowCoords = remember(sender) { arrayOfNulls<LayoutCoordinates>(1) }
    val rowPressSource = remember(sender) { MutableInteractionSource() }
    Row(
        Modifier.fillMaxWidth()
            .onGloballyPositioned { rowCoords[0] = it }
            .ayxPress(rowPressSource, pressedScale = 0.985f)
            .combinedClickable(
                interactionSource = rowPressSource,
                indication = null,
                onClick = { onOpen(latest) },
                onLongClick = if (isAdmin) null else ({ onLongPress(sender, rowCoords[0]?.takeIf { c -> c.isAttached }?.boundsInWindow()) }),
            )
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        val ring = if (seen) MaterialTheme.colorScheme.outline.copy(alpha = 0.45f) else AYX_GREEN
        Box(Modifier.size(54.dp).border(2.dp, ring, CircleShape).padding(3.dp), contentAlignment = Alignment.Center) {
            Avatar(sender, latest.name, dpCache, 46.dp)
        }
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(if (isAdmin) Lang.t("AyX") else (ContactStore.nameFor(sender) ?: latest.name.ifBlank { Lang.t("Status") }), style = MaterialTheme.typography.bodyLarge, maxLines = 1, overflow = TextOverflow.Ellipsis)
            StatusTimeRow(list, latest.ts)
        }
        if (!isAdmin && StatusFlags.isMuted(sender)) AyxIcon(Icons.Filled.VisibilityOff, "muted", tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(16.dp))
        if (!isAdmin && StatusFlags.isLocked(sender)) { Spacer(Modifier.width(6.dp)); AyxIcon(Icons.Filled.Lock, "locked", tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(16.dp)) }
    }
}


@Composable
private fun StatusActionSheet(
    sender: String,
    list: List<GatewayClient.StatusItem>,
    seen: Boolean,
    dpCache: MutableMap<String, ImageBitmap?>,
    anchor: androidx.compose.ui.geometry.Rect? = null,
    onDismiss: () -> Unit,
    onOpen: (GatewayClient.StatusItem) -> Unit,
) {
    val latest = list.maxByOrNull { it.ts } ?: list.first()
    val displayName = ContactStore.nameFor(sender) ?: latest.name.ifBlank { "Status" }
    val cardBg = MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.94f)
    val borderCol = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.10f)
    val muted = StatusFlags.isMuted(sender)
    val hidden = StatusFlags.isHidden(sender)
    val locked = StatusFlags.isLocked(sender)

    val actions = listOf(
        IosMenuAction("Open status", IosGlyph.VIEW, onClick = { onOpen(latest) }),
        IosMenuAction(if (muted) "Unmute status" else "Mute status", if (muted) IosGlyph.UNMUTE else IosGlyph.MUTE, onClick = { StatusFlags.toggleMuted(sender); onDismiss() }),
        IosMenuAction(if (hidden) "Unhide status" else "Hide status", if (hidden) IosGlyph.UNHIDE else IosGlyph.HIDE, onClick = { StatusFlags.toggleHidden(sender); onDismiss() }),
        IosMenuAction(if (locked) "Unlock status" else "Lock status", if (locked) IosGlyph.UNLOCK else IosGlyph.LOCK, onClick = { StatusFlags.toggleLocked(sender); onDismiss() }),
    )

    IosContextOverlay(
        anchor = anchor,
        alignEnd = false,
        headerLabel = "${list.size} update(s) · ${fmt(latest.ts)}",
        actions = actions,
        onDismiss = onDismiss,
        menuWidth = 236.dp,
        preview = { _ ->
            Surface(
                shape = RoundedCornerShape(18.dp),
                color = cardBg,
                shadowElevation = 0.dp,
                tonalElevation = 0.dp,
                border = BorderStroke(0.75.dp, borderCol),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Row(Modifier.padding(horizontal = 14.dp, vertical = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                    val ring = if (seen) MaterialTheme.colorScheme.outline.copy(alpha = 0.45f) else AYX_GREEN
                    Box(Modifier.size(54.dp).border(2.dp, ring, CircleShape).padding(3.dp), contentAlignment = Alignment.Center) {
                        Avatar(sender, latest.name, dpCache, 46.dp)
                    }
                    Spacer(Modifier.width(12.dp))
                    Column(Modifier.weight(1f)) {
                        Text(displayName, style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        StatusTimeRow(list, latest.ts)
                    }
                    if (muted) AyxIcon(Icons.Filled.VisibilityOff, "muted", tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(16.dp))
                    if (locked) { Spacer(Modifier.width(6.dp)); AyxIcon(Icons.Filled.Lock, "locked", tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(16.dp)) }
                }
            }
        },
    )
}



private val LINK_TEXT_REGEX = Regex("""\+?91\d{10}|\b\d{10}\b|https?://\S+|www\.\S+|(?<![@/\w.])(?:[a-z0-9-]+\.)+(?:in|com|org|net|edu|gov|io|app|dev|co|me|xyz|info|biz|tv|cc|gg|ly|be|gl|to|sh|ai|cloud|tech|site|online|store|live|link|pro|top|us|uk)(?::\d{2,5})?(?:/\S*)?""", RegexOption.IGNORE_CASE)

private val LINK_PHONE_REGEX = Regex("""\+?91\d{10}|\b\d{10}\b""")

private val LINK_WAME_REGEX = Regex(""".*wa\.me/(\d+).*""", RegexOption.IGNORE_CASE)


@Composable
internal fun LinkText(text: String, color: Color, onPhoneClick: ((String) -> Unit)? = null) {
    val ctx = LocalContext.current
    val annotated = remember(text) {
        buildAnnotatedString {
            // v225: URLs (full & bare domains like imayx.in) + phone numbers (91..., +91..., 10-digit)
            var last = 0
            for (mt in LINK_TEXT_REGEX.findAll(text)) {
                if (mt.range.first > last) append(text.substring(last, mt.range.first))
                val raw = mt.value
                if (raw.matches(LINK_PHONE_REGEX)) {
                    // v227: Phone number — tappable, OPENS CHAT (not just toast)
                    val number = raw.replace("+", "").replace(" ", "").replace("-", "")
                    // Normalize to full international format
                    val fullNumber = when {
                        number.length == 10 -> "91$number"
                        number.startsWith("91") && number.length == 12 -> number
                        else -> number
                    }
                    withLink(LinkAnnotation.Clickable(
                        tag = "phone:$fullNumber",
                        styles = TextLinkStyles(SpanStyle(color = Color(0xFF4EA1FF), textDecoration = TextDecoration.Underline))
                    ) {
                        // v227: Actually open the chat via callback, fallback to toast
                        if (onPhoneClick != null) {
                            onPhoneClick(fullNumber)
                        } else {
                            AyxToast.show(ctx, Lang.f("Chat: %s", fullNumber), android.widget.Toast.LENGTH_SHORT)
                        }
                    }) {
                        append(raw)
                    }
                } else {
                    // v233: wa.me links — open chat via onPhoneClick (like number tap)
                    val waMeCheck = LINK_WAME_REGEX.find(raw)
                    if (waMeCheck != null) {
                        val rawNum = waMeCheck.groupValues[1]
                        val fullNumber = if (rawNum.length == 10) "91" + rawNum else rawNum
                        withLink(LinkAnnotation.Clickable(
                            tag = "wame:$fullNumber",
                            styles = TextLinkStyles(SpanStyle(color = Color(0xFF4EA1FF), textDecoration = TextDecoration.Underline))
                        ) {
                            // v233: Open chat via callback (same as number tap)
                            if (onPhoneClick != null) {
                                onPhoneClick(fullNumber)
                            } else {
                                AyxToast.show(ctx, Lang.t("Chat: ") + fullNumber, android.widget.Toast.LENGTH_SHORT)
                            }
                        }) {
                            append(raw)
                        }
                    } else {
                        val url = normalizeWebUrl(raw)
                        withLink(LinkAnnotation.Url(url, TextLinkStyles(SpanStyle(color = Color(0xFF4EA1FF), textDecoration = TextDecoration.Underline)))) {
                            append(raw)
                        }
                    }
                }
                last = mt.range.last + 1
            }
            if (last < text.length) append(text.substring(last))
        }
    }
    Text(annotated, color = color)
}



@OptIn(ExperimentalLayoutApi::class)
/**
 * One synced lyrics line in a non-Reveal style (see [LyricsStyleStore]):
 * the editor-side twin of MediaTools.drawComposite's whole-line styles.
 * Words enter staggered with the style's transform over ~450 ms from the
 * line's start — the same entrance window the send-time bake uses — in
 * the same UPPERCASE heavy type as Reveal, so only the motion differs.
 * Text Motion (8) is the exception: it renders per CHARACTER on
 * TextAnim's own easing family. Blur (6) and Text Motion both use a
 * word/char-count-NORMALIZED stagger, so the entrance always completes —
 * the active line always ends fully sharp (see the BLUR branch).
 * Letters (9, v169) is the other exception: NO entrance window — the
 * line's letters appear one by one across the line's OWN window
 * ([lineEndMs] = the next line's start, or the trim end for the last
 * line), tracking the singing itself. [lineEndMs] is only read by that
 * branch; every other style ignores it.
 *
 * v169 colors (user): the active line is COLORED — the lyric accent
 * 0xFFFF4848 (MediaTools.LYRIC_ACCENT, the bake matches) — instead of
 * plain white, and no shadow is drawn behind the text anywhere.
 *
 * v173: (a) the colour is now the pick from LyricsStyleStore (the
 * double-tap dialog's colour row; Default = the same accent, and the
 * bake reads the same store, so preview ⇄ post still agree).
 * (b) SMOOTHING — [posMs] reaches this composable in coarse player-poll
 * steps (~90 ms), so every ramp derived from it stepped visibly (the
 * Blur radius jumped ~2 dp at a time). A per-line Animatable chases the
 * position with a 170 ms LinearOutSlowIn tween; the renderers below
 * derive their progress from the SMOOTHED position ([dPos]), so blur
 * and glides interpolate on every frame. The chase is re-keyed on the
 * line, so a new line starts from its own position — never an
 * animated rewind.
 * (c) Letters letters now ENTER with Text Motion's glide (below)
 * instead of popping in flat — preview only, the bake is untouched.
 */
@Composable
internal fun StyledLyricLine(text: String, lineStart: Long, posMs: Long, style: Int, scale: Float, modifier: Modifier = Modifier, lineEndMs: Long = 0L) {
    RenderKineticLyricLine(
        text = text,
        lineStart = lineStart,
        posMs = posMs,
        style = style,
        scale = scale,
        modifier = modifier,
        lineEndMs = lineEndMs,
    )
}


/**
 * ONE frozen PixelCopy snapshot of a window region, downscaled 6× (the
 * caller blurs it into a frosted backdrop). PixelCopy is used because
 * the status media renders on a SurfaceView, OUTSIDE the Compose
 * canvas — a live backdrop blur of it is impossible, but PixelCopy
 * DOES capture SurfaceView pixels. Any failure returns null and the
 * caller falls back to its translucent scrim alone — never a crash.
 * Shared by the editor's bottom sheet and top bar backdrops.
 */
internal suspend fun captureWindowRegion(win: android.view.Window, r: androidx.compose.ui.geometry.Rect): android.graphics.Bitmap? {
    val src = android.graphics.Rect(r.left.toInt(), r.top.toInt(), r.right.toInt(), r.bottom.toInt())
    if (src.width() < 10 || src.height() < 10) return null
    return kotlinx.coroutines.suspendCancellableCoroutine { cont ->
        try {
            val b = android.graphics.Bitmap.createBitmap(
                (src.width() / 6).coerceAtLeast(1), (src.height() / 6).coerceAtLeast(1),
                android.graphics.Bitmap.Config.ARGB_8888)
            android.view.PixelCopy.request(win, src, b,
                android.view.PixelCopy.OnPixelCopyFinishedListener { res ->
                    // onCancellation: if the coroutine is cancelled and
                    // the resume loses the race, bitmap b is never
                    // delivered — recycle it instead of orphaning it.
                    // It never runs when the value IS delivered, so no
                    // use-after-recycle. (See Build #460.)
                    if (cont.isActive) cont.resume(if (res == android.view.PixelCopy.SUCCESS) b else null,
                        onCancellation = { runCatching { b.recycle() } })
                },
                android.os.Handler(android.os.Looper.getMainLooper()))
        } catch (e: Exception) { if (cont.isActive) cont.resume(null, onCancellation = {}) }
    }
}


/**
 * Background tint of the editor's caption field: brighter while the
 * keyboard is up. The IME inset is read in THIS leaf scope on purpose —
 * it used to be read once at the top of StatusEditor's content tree,
 * which made every frame of the keyboard animation recompose the whole
 * editor (media, header, sheet, lyrics, trimmer) and the keyboard
 * visibly lagged / opened late. Scoped here, an inset change
 * re-evaluates only this color.
 */
@Composable
internal fun CaptionFieldTint(): Color {
    val imeUp = WindowInsets.ime.getBottom(LocalDensity.current) > 0
    return Color.White.copy(alpha = if (imeUp) 0.13f else 0.07f)
}


internal object StatusDraftExtras {
    var recentChats: List<Pair<String, String>> = emptyList()
}
