package ayx.whatsapp

import ayx.whatsapp.core.ayxPress
import ayx.whatsapp.ui.AyxFadeInListItem
import ayx.whatsapp.ui.ayxDialogAlpha
import ayx.whatsapp.ui.safeBlur
import android.provider.Settings
import android.widget.Toast
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.Image
import androidx.compose.ui.res.painterResource
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.key
import androidx.compose.ui.unit.sp
import androidx.compose.animation.expandHorizontally
import androidx.compose.animation.shrinkHorizontally
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.core.tween
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.platform.LocalHapticFeedback
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.flow.first
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Group
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Crop
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material.icons.filled.PushPin
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.NotificationsOff
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Done
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.Chat
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.luminance
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.graphics.Shape
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.ButtonDefaults
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext


// ===== In-app forward picker: search + multi-select recent chats, then Forward =====
@OptIn(ExperimentalFoundationApi::class)
@Composable
internal fun ForwardPicker(messages: List<GatewayClient.Msg>, dpCache: MutableMap<String, ImageBitmap?>, onDismiss: () -> Unit, onForward: (List<String>) -> Unit, title: String = Lang.t("Forward to"), action: String = Lang.t("Forward to")) {
    var query by remember { mutableStateOf("") }
    val selected = remember { mutableStateListOf<String>() }
    // recent chats derived from message log (exclude status broadcast)
    val chats = remember(messages) {
        messages.filter { it.chat != "status@broadcast" }
            .groupBy { it.chat }.entries
            .map { it.key to it.value.maxOf { m -> m.ts } }
            .sortedByDescending { it.second }
            .map { it.first }
    }
    val filtered = chats.filter { query.isBlank() || chatTitleOf(messages, it).contains(query, true) || it.contains(query) }
    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        StyledSurface(shape = uiShapeFor(24), color = dialogBg().copy(alpha = ayxDialogAlpha()),
            modifier = Modifier.fillMaxWidth(0.94f).fillMaxHeight(0.8f)) {
            Column(Modifier.fillMaxSize().padding(16.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    AyxIcon(Icons.AutoMirrored.Filled.ArrowForward, null, tint = AYX_GREEN)
                    Spacer(Modifier.width(10.dp))
                    Text(Lang.t(title), style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                    Spacer(Modifier.weight(1f))
                    IconButton(onClick = onDismiss) { AyxIcon(Icons.Filled.Close, "close") }
                }
                Spacer(Modifier.height(10.dp))
                if (TextAnimSettings.enabled.value) {
                    AnimatedOutlinedField(query, { query = it }, placeholderText = Lang.t("Search chats"), singleLine = true,
                        shape = uiShapeFor(24), leadingIcon = { AyxIcon(Icons.Filled.Search, null) }, modifier = Modifier.fillMaxWidth())
                } else {
                    OutlinedTextField(query, { query = it }, placeholder = { Text(Lang.t("Search chats")) }, singleLine = true,
                        leadingIcon = { AyxIcon(Icons.Filled.Search, null) }, shape = uiShapeFor(24), modifier = Modifier.fillMaxWidth())
                }
                Spacer(Modifier.height(8.dp))
                LazyColumn(Modifier.weight(1f)) {
                    itemsIndexed(filtered, key = { _, jid -> jid }) { _, jid ->
                        val name = chatTitleOf(messages, jid)
                        val isSel = jid in selected
                        Row(Modifier.fillMaxWidth().clip(uiShapeFor(14))
                            .clickable { if (isSel) selected.remove(jid) else selected.add(jid) }
                            .padding(horizontal = 6.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                            Avatar(jid, name, dpCache, 44.dp)
                            Spacer(Modifier.width(12.dp))
                            Text(name, Modifier.weight(1f), style = MaterialTheme.typography.bodyLarge, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            if (isSel) Box(Modifier.size(24.dp).clip(CircleShape).background(AYX_GREEN), contentAlignment = Alignment.Center) {
                                AyxIcon(Icons.Filled.Done, null, tint = Color.White, modifier = Modifier.size(16.dp))
                            } else Box(Modifier.size(24.dp).clip(CircleShape).border(2.dp, MaterialTheme.colorScheme.outline, CircleShape))
                        }
                    }
                }
                Button(onClick = { onForward(selected.toList()) }, enabled = selected.isNotEmpty(),
                    modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = AYX_GREEN)) {
                    AyxIcon(Icons.AutoMirrored.Filled.ArrowForward, null, modifier = Modifier.size(18.dp)); Spacer(Modifier.width(8.dp))
                    Text(if (selected.isEmpty()) Lang.t("Select chats") else Lang.f("%s %s", action, selected.size))
                }
            }
        }
    }
}


// resolve a chat's display title from its message log
internal fun chatTitleOf(messages: List<GatewayClient.Msg>, jid: String): String {
    if (jid == AyxSync.AYX_ADMIN_SENDER) return Lang.t("AyX")
    val msgs = messages.filter { it.chat == jid }
    return if (msgs.isNotEmpty()) chatTitle(msgs) else (ContactStore.nameFor(jid) ?: jid.substringBefore("@"))
}


@Composable
internal fun AyxDockFab(
    onClick: () -> Unit,
    contentDescription: String,
    size: androidx.compose.ui.unit.Dp = 56.dp,
    accentTint: Boolean = false,
    pressedScale: Float = 0.91f,
    label: String? = null,
    expanded: Boolean = false,
    content: @Composable () -> Unit,
) {
    val src = remember { MutableInteractionSource() }
    val scheme = MaterialTheme.colorScheme
    val dark = scheme.surface.luminance() < 0.5f
    val baseFill = if (accentTint) {
        if (dark) lerp(Color(0xFF102419), AYX_GREEN, 0.24f).copy(alpha = 0.94f)
        else lerp(scheme.primaryContainer, AYX_GREEN, 0.22f)
    } else {
        if (dark) lerp(scheme.surfaceContainerHigh, Color(0xFF20242A), 0.72f).copy(alpha = 0.93f)
        else scheme.surfaceContainerHigh.copy(alpha = 0.96f)
    }
    // Flat hairline only — no rim/sheen glow around the navigation FAB.
    val rimColor = scheme.onSurface.copy(alpha = 0.10f)
    val iconTint = if (accentTint && dark) Color(0xFF4ADE80)
        else if (accentTint) Color(0xFF128C7E)
        else if (dark) Color.White.copy(alpha = 0.96f)
        else scheme.onSurface
    val liquid = AyxNaviSettings.liquidGlass.value
    val fabShape = RoundedCornerShape(size / 2)
    val showLabel = !label.isNullOrBlank() && expanded
    val hPad by animateDpAsState(
        targetValue = if (showLabel) 16.dp else 0.dp,
        animationSpec = tween(120, easing = FastOutSlowInEasing),
        label = "fabHPad",
    )
    Box(
        modifier = Modifier
            .ayxPress(src, pressedScale)
            .height(size)
            .widthIn(min = size)
            // Liquid Glass ON: Home + / Status + / text-status FAB glass. OFF: solid surface.
            .then(if (liquid) Modifier.ayxGlass(fabShape, headerGate = false) else Modifier.clip(fabShape).background(baseFill).border(1.dp, rimColor, fabShape))
            .then(if (liquid && accentTint) Modifier.background(AYX_GREEN.copy(alpha = 0.18f)) else Modifier)
            .clickable(interactionSource = src, indication = null, onClickLabel = contentDescription, onClick = onClick)
            .padding(horizontal = hPad.coerceAtLeast(0.dp)),
        contentAlignment = Alignment.Center,
    ) {
        CompositionLocalProvider(LocalContentColor provides iconTint) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.Center) {
                content()
                AnimatedVisibility(
                    visible = showLabel,
                    enter = fadeIn(tween(90)) + expandHorizontally(tween(120), expandFrom = Alignment.Start),
                    exit = fadeOut(tween(70)) + shrinkHorizontally(tween(100), shrinkTowards = Alignment.Start),
                ) {
                    Text(
                        label.orEmpty(),
                        color = iconTint,
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        modifier = Modifier.padding(start = 8.dp),
                    )
                }
            }
        }
    }
}


@Composable
internal fun Avatar(jid: String, name: String, cache: MutableMap<String, ImageBitmap?>, size: androidx.compose.ui.unit.Dp, shape: Shape = CircleShape, retry: Boolean = false) {
    if (jid == AyxSync.AYX_ADMIN_SENDER) {
        val navCtx = LocalContext.current
        val cfgVer = AyxSync.configVersion.value
        val adminBmp = remember(navCtx, cfgVer) { AyxSync.adminAvatarImageBitmap(navCtx) }
        Box(Modifier.size(size).clip(shape).background(Color.Black), contentAlignment = Alignment.Center) {
            if (adminBmp != null) {
                Image(adminBmp, "AyX", Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
            } else {
                Text(Lang.t("A"), color = AYX_GREEN, fontWeight = FontWeight.Bold,
                    style = MaterialTheme.typography.titleMedium)
            }
        }
        return
    }
    val normJid = ChatPhotos.normalize(jid)
    val port = GatewayClient.activePort
    val dp = cache[normJid] ?: ChatPhotos.peek(port, normJid)
    // Cached DP + recent disk check: no effect/IO at all on scroll-back.
    val needsLoad = dp == null || ChatPhotos.refreshCheckDue(port, normJid)
    LaunchedEffect(port, normJid, needsLoad) {
        if (!needsLoad) return@LaunchedEffect
        val epoch = ChatPhotos.generation
        if (dp == null) {
            suspend fun load(): ImageBitmap? {
                // Disk first (instant, no gateway load). A network DP fetch
                // during boot competes with Baileys history sync for the
                // gateway and CPU — every visible row was firing one.
                // Missing DPs fetch after the boot-quiet window instead;
                // the placeholder shows meanwhile.
                val disk = withContext(Dispatchers.IO) { ChatPhotos.read(port, normJid) }
                val bytes = disk ?: run {
                    // Boot-quiet wait cap 8s: sync burst me dataRev badalta
                    // rehta hai aur quiet 150s tak true reh sakta tha —
                    // fresh login par sab DP W placeholder atke rehte the
                    // (2026-12-31). Own DP (retry=true) turant fetch.
                    var waited = 0L
                    while (!retry && (ayxBootQuiet() || AyxInteractionGate.pagerScrolling) && waited < 8000L) { delay(120L); waited += 120L }
                    GatewayClient.dpBytesOn(port, normJid)
                } ?: return null
                return withContext(Dispatchers.Default) { ChatPhotos.decode(port, normJid, bytes, epoch) }
            }
            var image = load()
            if (image == null) {
                // Always retry with backoff, not only retry=true call sites:
                // right after a fresh link the gateway DP queries time out
                // during history sync, and a single failed load left the
                // grey placeholder stuck on every row until app restart
                // (2026-12-31). LaunchedEffect does not rerun on recompose.
                // gateway negative-cache (15m) expire hone tak retry, warna W atka rehta tha
                for (wait in longArrayOf(3000, 8000, 20000, 45000, 90000, 180000, 300000)) {
                    delay(wait)
                    image = load()
                    if (image != null) break
                }
            }
            if (image != null && epoch == ChatPhotos.generation) cache[normJid] = image
        } else if (withContext(Dispatchers.IO) { ChatPhotos.shouldRefresh(port, normJid) }) {
            while (ayxBootQuiet() || AyxInteractionGate.pagerScrolling) delay(120L)
            val bytes = GatewayClient.dpBytesOn(port, normJid, fresh = true)
            if (bytes != null) {
                val updated = withContext(Dispatchers.Default) { ChatPhotos.decode(port, normJid, bytes, epoch) }
                if (updated != null && epoch == ChatPhotos.generation) cache[normJid] = updated
            }
        }
    }
    Box(Modifier.size(size).clip(shape).background(Color.Black), contentAlignment = Alignment.Center) {
        if (dp != null) Image(dp, "dp", Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
        else {
            // Raju order 2026-12-31: jiska DP nahi, uske liye 4 alag
            // placeholder DP — contact (jid) ke hisaab se stable alag-alag,
            // circle crop perfect (square center-cropped assets).
            val ph = when ((normJid.hashCode() and Int.MAX_VALUE) % 4) {
                0 -> R.drawable.dp_placeholder_1
                1 -> R.drawable.dp_placeholder_2
                2 -> R.drawable.dp_placeholder_3
                else -> R.drawable.dp_placeholder_4
            }
            Image(painterResource(ph), "dp", Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
        }
    }
}


// full-screen profile-photo preview with a download button (opened by tapping a chat avatar)
@Composable
internal fun ProfilePhotoViewer(jid: String, name: String, onDownload: () -> Unit, onClose: () -> Unit) {
    // Cached avatar bitmap shows on the first frame — no black screen
    // + spinner while the full DP loads (dpBytes is disk-first, the
    // decode is the wait). Full-res swaps in when ready.
    val placeholder = remember(jid) { ChatPhotos.peek(GatewayClient.activePort, jid) }
    var full by remember(jid) { mutableStateOf<ImageBitmap?>(null) }
    var loading by remember(jid) { mutableStateOf(true) }
    LaunchedEffect(jid) {
        loading = true
        val bytes = GatewayClient.dpBytes(jid)
        full = bytes?.let { withContext(Dispatchers.Default) { MediaTools.decodeDisplayBitmap(it, 1440)?.asImageBitmap() } }
        loading = false
    }
    var closeAction by remember { mutableStateOf<() -> Unit>({ onClose() }) }
    Dialog(onDismissRequest = { closeAction() }, properties = DialogProperties(usePlatformDefaultWidth = false)) {
      ViewerZoomBlur(onExitFinished = onClose) { requestClose, _ ->
        SideEffect { closeAction = requestClose }
        Box(Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.96f))) {
            // v144: tapping the photo no longer closes the viewer — close
            // is Back / the top-bar arrow. The photo is pinch-zoomable.
            val zoom = remember(jid) { ViewerZoom() }
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                when {
                    full != null -> Image(full!!, "profile photo", Modifier.fillMaxWidth().aspectRatio(1f).viewerGestures(zoom, doubleTap = true), contentScale = ContentScale.Fit)
                    placeholder != null -> Image(placeholder, "profile photo", Modifier.fillMaxWidth().aspectRatio(1f).viewerGestures(zoom, doubleTap = true), contentScale = ContentScale.Fit)
                    loading -> CircularProgressIndicator(color = Color.White)
                    else -> Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        AyxIcon(Icons.Filled.Person, null, tint = Color.White.copy(alpha = 0.6f), modifier = Modifier.size(72.dp))
                        Spacer(Modifier.height(10.dp)); Text(Lang.t("No profile photo"), color = Color.White.copy(alpha = 0.7f))
                    }
                }
            }
            // top bar: name + close
            Row(Modifier.fillMaxWidth().statusBarsPadding().padding(horizontal = 8.dp, vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = requestClose) { AyxIcon(Icons.AutoMirrored.Filled.ArrowBack, "close", tint = Color.White) }
                Spacer(Modifier.width(4.dp))
                Text(name, color = Color.White, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            // download FAB
            if (full != null) FloatingActionButton(onClick = onDownload, containerColor = AYX_GREEN,
                modifier = Modifier.align(Alignment.BottomEnd).navigationBarsPadding().padding(20.dp)) {
                AyxIcon(Icons.Filled.Download, "download", tint = Color.White)
            }
        }
    }
    }
}


// Discoverable "show hidden" row — so hidden chats/statuses can always be brought back.
@Composable
private fun HiddenReveal(label: String, revealed: Boolean, onClick: () -> Unit) {
    Row(Modifier.fillMaxWidth().clickable { onClick() }.padding(horizontal = 16.dp, vertical = 12.dp), verticalAlignment = Alignment.CenterVertically) {
        AyxIcon(if (revealed) Icons.Filled.VisibilityOff else Icons.Filled.Visibility, null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(20.dp))
        Spacer(Modifier.width(14.dp))
        Text(Lang.t(label), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.primary)
    }
    HorizontalDivider()
}


// One chat-list row: message-derived chats carry their messages (title +
// preview come from them); gateway-only chats (no messages yet) carry
// just their ChatInfo. Neither source may drop a chat the other knows.
internal data class ChatRow(val jid: String, val msgs: List<GatewayClient.Msg>, val info: GatewayClient.ChatInfo?) {
    val lastMsg = msgs.maxByOrNull { it.ts }
    val lastTs = maxOf(lastMsg?.ts ?: 0L, info?.lastTs ?: 0L)
    val isGroup: Boolean get() = jid.endsWith("@g.us")
    val isCommunity: Boolean get() = info?.isCommunity == true || info?.isCommunityAnnounce == true
    val inCommunity: Boolean get() = isCommunity || !info?.linkedParent.isNullOrBlank()
}


// Title for a row: with messages, the existing rules (group subject, never
// sender name); without messages, the gateway's chat name / contact name.
internal fun chatTitleOfRow(row: ChatRow): String {
    if (row.jid == AyxSync.AYX_ADMIN_SENDER) return Lang.t("AyX")
    if (row.info?.isSelf == true) return Lang.t("Rani")
    // v8.57: name order — saved contact (inside chatTitle) -> verified
    // business name -> gateway name -> pushname -> number.
    val bestInfoName = when {
        isUsableWaName(row.info?.verifiedName) -> row.info!!.verifiedName.trim()
        isUsableWaName(row.info?.name) -> row.info!!.name.trim()
        else -> row.info?.name
    }
    if (row.msgs.isNotEmpty()) return chatTitle(row.msgs, bestInfoName, row.info?.chatName)
    val jid = row.jid
    if (row.isGroup) {
        GroupNameStore.nameFor(jid)?.let { if (it.isNotBlank()) return it }
        if (!row.info?.chatName.isNullOrBlank()) return row.info!!.chatName
        if (!row.info?.name.isNullOrBlank()) return row.info!!.name
        return Lang.t("Group")
    }
    ContactStore.nameFor(jid)?.let { if (it.isNotBlank()) return it }
    if (isUsableWaName(row.info?.verifiedName)) return row.info!!.verifiedName.trim()
    if (isUsableWaName(row.info?.name)) return row.info!!.name.trim()
    return when {
        jid.endsWith("@lid") -> Lang.t("Unknown contact")
        else -> { val n = jid.substringBefore("@").filter { it.isDigit() }; if (n.isNotBlank()) "+$n" else "Unknown" }
    }
}


/** v178: process-stable entrance-cascade key for the home chat list.
 * ChatList used to mint a fresh mountKey per mount, so the staggered
 * cascade (fade + 32px slide) replayed over the whole list every time
 * Home re-entered composition — back from a chat, back from Settings,
 * and (before the pager's beyondViewportPageCount = 1) every tab switch
 * — i.e. exactly while the user was trying to scroll, which read as a
 * scroll "lock". A stable key plays the cascade once per process (cold
 * start); later mounts render instantly (the seen-set blocks re-animation)
 * and genuinely new chats still pop in on first appearance (their keys
 * are unseen). Poll refreshes and scroll-back were already safe. */
internal object HomeCascadeKey { val key: Long = System.nanoTime(); val at: Long = System.currentTimeMillis() }


@Composable
internal fun rememberHomeRows(
    messages: List<GatewayClient.Msg>,
    chats: List<GatewayClient.ChatInfo>,
    tailMsgs: Map<String, GatewayClient.Msg> = emptyMap(),
): List<ChatRow> {
    // MERGED chat list: union of message-derived chats + gateway /chats + opened-chat latest message tail.
    val listCtx = LocalContext.current
    val ayxVer = AyxSync.messagesVersion.value
    val supportData by produceState(emptyList<AyxSync.UserMessageItem>() to 0, listCtx, ayxVer) {
        value = withContext(Dispatchers.IO) {
            val tickets = AyxSync.cachedMessages(listCtx)
            tickets to AyxSync.unreadReplyCount(listCtx, tickets)
        }
    }
    val (ayxTickets, ayxUnread) = supportData
    // groupBy + merge + sort over every chat/message ran on the MAIN
    // thread on every poll — visible as scroll jank on old phones.
    // Compute on Default; produceState keeps the previous rows on
    // screen until the new ones land (no blank/flicker).
    val prevRows = remember { arrayOfNulls<List<ChatRow>>(1) }
    val homeRows by produceState(prevRows[0] ?: emptyList(), messages, chats, tailMsgs, ayxTickets, ayxUnread) {
        value = withContext(Dispatchers.Default) {
        val byJid = LinkedHashMap<String, ChatRow>()
        for ((jid, msgs) in messages.groupBy { it.chat }) {
            if (jid == "status@broadcast") continue
            byJid[jid] = ChatRow(jid, msgs, null)
        }
        for ((jid, tail) in tailMsgs) {
            if (jid == "status@broadcast") continue
            val cur = byJid[jid]
            if (cur == null) {
                byJid[jid] = ChatRow(jid, listOf(tail), null)
            } else if ((cur.lastMsg?.ts ?: 0L) < tail.ts && (tail.id == null || cur.msgs.none { it.id == tail.id })) {
                byJid[jid] = cur.copy(msgs = cur.msgs + tail)
            }
        }
        for (info in chats) {
            if (info.jid == "status@broadcast") continue
            val cur = byJid[info.jid]
            byJid[info.jid] = if (cur == null) ChatRow(info.jid, emptyList(), info) else cur.copy(info = info)
        }
        if (ayxTickets.isNotEmpty() && !byJid.containsKey(AyxSync.AYX_ADMIN_SENDER)) {
            val synth = ArrayList<GatewayClient.Msg>(ayxTickets.size * 2)
            for (tk in ayxTickets) {
                val rawBody = tk.body.trim()
                val cleanBody = if (rawBody.startsWith("[Status:") && '\n' in rawBody) {
                    rawBody.substringAfter('\n').trim().ifBlank { rawBody }
                } else rawBody
                val txt = cleanBody.ifBlank { if (tk.mediaUrl != null) "[media]" else "" }
                val mt = when {
                    tk.mediaMime?.startsWith("video/") == true || tk.mediaMime == "video" -> "video"
                    tk.mediaUrl != null -> "image"
                    else -> null
                }
                // v8.57: backend direction decides ownership here too (same
                // rule as the chat screen, v8.55) — admin-started rows
                // (direction 'out') are AyX messages, NOT the user's own, so
                // the list preview must not prefix them with "You: ".
                // Tick status for own rows: server-synced = delivered (3);
                // admin read/replied/closed = read (4).
                val ownStatus = when (tk.status.lowercase()) {
                    "read", "replied", "closed", "seen" -> 4
                    else -> 3
                }
                synth.add(GatewayClient.Msg(AyxSync.AYX_ADMIN_SENDER, "AyX", tk.direction != "out", txt, tk.createdAt, mediaType = mt, id = tk.id, status = ownStatus))
                for (rep in tk.replies) {
                    synth.add(GatewayClient.Msg(AyxSync.AYX_ADMIN_SENDER, "AyX", false, rep.body, rep.createdAt, id = rep.id))
                }
            }
            val latestSynth = synth.maxByOrNull { it.ts }
            byJid[AyxSync.AYX_ADMIN_SENDER] = ChatRow(
                jid = AyxSync.AYX_ADMIN_SENDER,
                msgs = synth,
                info = GatewayClient.ChatInfo(
                    jid = AyxSync.AYX_ADMIN_SENDER,
                    name = Lang.t("AyX"),
                    chatName = Lang.t("AyX"),
                    lastTs = latestSynth?.ts ?: 0L,
                    lastText = latestSynth?.text ?: "",
                    lastFromMe = latestSynth?.fromMe ?: false,
                    lastMediaType = latestSynth?.mediaType ?: "",
                    archived = false,
                    muted = false,
                    unreadCount = ayxUnread,
                ),
            )
        }
        // Ghost/empty chats filter (QR-login bug): info-only rows with
        // no messages and no last-message evidence never show — name/
        // group rows the user never talked in, chat opens empty. A row
        // appears the moment a real message/preview/unread lands.
        // Pinned chats and the AyX admin row always stay.
        byJid.values.filter { row ->
            row.msgs.isNotEmpty() || row.jid == AyxSync.AYX_ADMIN_SENDER ||
                PinnedStore.isChatPinned(row.jid) ||
                (row.info?.let { isRealChatInfo(it) } == true)
        }.sortedByDescending { it.lastTs }
        }
        prevRows[0] = value
    }
    return homeRows
}


@OptIn(ExperimentalFoundationApi::class)
@Composable
internal fun ChatList(rows: List<ChatRow>, dpCache: MutableMap<String, ImageBitmap?>, query: String, contentPad: androidx.compose.foundation.layout.PaddingValues, ayxSnippet: String, onToggleReveal: () -> Unit, onDelete: (String) -> Unit, onOpen: (String) -> Unit, listState: LazyListState, clearedUnread: Map<String, Long> = emptyMap(), listPresence: Map<String, GatewayClient.Presence> = emptyMap()) {
    val ctx = LocalContext.current
    val homeHaptics = LocalHapticFeedback.current
    val chatPinVer = PinnedStore.chatPinsVersion.intValue
    val hasHidden by remember(rows) { derivedStateOf { rows.any { ChatFlags.hidden[it.jid] == true } } }
    val groups by remember(rows, query, chatPinVer) {
        derivedStateOf {
            rows.filter { row ->
                (ChatFlags.reveal || ChatFlags.hidden[row.jid] != true) &&
                    (query.isBlank() || row.jid.contains(query) || chatTitleOfRow(row).contains(query, true))
            }.let { filtered ->
                // Pinned snapshot once per sort: reading the snapshot map
                // inside the comparator cost a map lookup per comparison
                // (1346 chats = ~14k lookups per poll on old phones).
                val pinned = PinnedStore.pinnedChats.toMap()
                filtered.sortedWith(
                    compareByDescending<ChatRow> { pinned.containsKey(it.jid) }
                        .thenByDescending { it.lastTs }
                        .thenByDescending { pinned[it.jid] ?: 0L },
                )
            }
        }
    }
    // v265: NO entrance stagger on the home list. The index*35ms cascade
    // (v178) left rows invisible for up to 350ms + 250ms fade while the
    // user scrolled on open — the list read as locked/stuck on down/up
    // scroll. The key stays PROCESS-STABLE (same key -> seen-set), so
    // poll refreshes and scroll-back never re-animate; rows just render
    // instantly now, and genuinely new chats still get the delay-free
    // first-appearance fade (graphicsLayer-only, layout never moves).
    val homeMountKey = HomeCascadeKey.key
    // Fetch Baileys group subjects for groups that have none yet. Re-runs
    // when the visible rows change, but
    // getGroupName throttles to 1 attempt / 60s per group.
    val homeScope = rememberCoroutineScope()
    LaunchedEffect(groups) {
        // Group subjects wait until history sync settles; launching one
        // coroutine per group on every poll-driven list change during sync
        // was pure startup load. Capped per pass after that.
        while (ayxBootQuiet()) delay(500L)
        var launched = 0
        for (e in groups) {
            if (launched >= 12) break
            val jid = e.jid
            if (jid.endsWith("@g.us") && e.msgs.none { !it.chatName.isNullOrBlank() } && GroupNameStore.nameFor(jid) == null) {
                launched++
                homeScope.launch { runCatching { GatewayClient.getGroupName(jid) } }
            }
        }
    }
    // long-press a chat → blur the list behind + iOS floating preview & frosted action card
    var menuChat by remember { mutableStateOf<String?>(null) }
    var menuChatAnchor by remember { mutableStateOf<androidx.compose.ui.geometry.Rect?>(null) }
    var mutePick by remember { mutableStateOf<String?>(null) }
    val chatMenuShown = menuChat != null
    DisposableEffect(chatMenuShown) {
        if (chatMenuShown) IosSelectionSettings.homeContextMenuCount.intValue++
        onDispose {
            if (chatMenuShown && IosSelectionSettings.homeContextMenuCount.intValue > 0) {
                IosSelectionSettings.homeContextMenuCount.intValue--
            }
        }
    }

    val blurDp by animateDpAsState(
        targetValue = if (chatMenuShown && IosSelectionSettings.enabled.value) 12.dp else 0.dp,
        animationSpec = tween(160),
        label = "chatListBlur",
    )
    LazyColumn(
        state = listState,
        modifier = Modifier
            .fillMaxSize()
            .clipToBounds()
            .motionBlur(listState)
            .then(if (blurDp.value >= 0.5f) Modifier.safeBlur(blurDp) else Modifier),
        contentPadding = contentPad,
    ) {
        // v296: show "No chats yet" ONLY after the first chats fetch has
        // completed (ayxChatsFirstLoadDone). During restore / first load
        // groups is empty because nothing has loaded yet — the empty text
        // would flash over the loading state (screenshot 2: an account
        // WITH chats showing the empty screen). While loading this slot
        // stays blank; once chats load, the list shows them.
        if (groups.isEmpty() && !hasHidden && ayxChatsFirstLoadDone.value) {
            item {
                Box(Modifier.fillMaxWidth().padding(top = 48.dp), contentAlignment = Alignment.Center) {
                    Text(Lang.t("No chats yet.\nIncoming messages will appear here."), style = MaterialTheme.typography.bodyMedium)
                }
            }
        } else {
            itemsIndexed(groups, key = { _, e -> e.jid }, contentType = { _, _ -> "chat" }) { itemIndex, entry ->
            val name = chatTitleOfRow(entry)
            val ui = LocalUiStyle.current
            val rowCard = if (ui.isDefault) Modifier
                else Modifier.padding(horizontal = 12.dp, vertical = 4.dp)
                    .ayxStyled(androidx.compose.foundation.shape.RoundedCornerShape(ui.cardCorner), MaterialTheme.colorScheme.surfaceVariant)
            // v265: delay 0, always — the stagger made rows invisible
            // while the user scrolled on open (scroll "lock"). First
            // appearance still fades in (graphicsLayer-only, seen-set),
            // but nothing ever waits before appearing.
            AyxFadeInListItem(key = "$homeMountKey:${entry.jid}", index = itemIndex, delayMs = 0) {
            val rowCoords = remember(entry.jid) { arrayOfNulls<LayoutCoordinates>(1) }
            val rowPressSource = remember(entry.jid) { MutableInteractionSource() }
            val rowContent: @Composable () -> Unit = {
            Row(
                Modifier.fillMaxWidth()
                    .onGloballyPositioned { rowCoords[0] = it }
                    .then(rowCard)
                    .ayxPress(rowPressSource, pressedScale = 0.985f)
                    .combinedClickable(
                        interactionSource = rowPressSource,
                        indication = null,
                        onClick = { onOpen(entry.jid) },
                        onLongClick = {
                            homeHaptics.performHapticFeedback(HapticFeedbackType.LongPress)
                            menuChatAnchor = rowCoords[0]?.takeIf { c -> c.isAttached }?.boundsInWindow()
                            menuChat = entry.jid
                        },
                    )
                    .padding(horizontal = 14.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Avatar(entry.jid, name, dpCache, 50.dp)
                Spacer(Modifier.width(12.dp))
                Column(Modifier.weight(1f)) {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Row(Modifier.weight(1f), verticalAlignment = Alignment.CenterVertically) {
                            Text(name, style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f, false))
                            if (ChatFlags.isMuted(entry.jid) || entry.info?.muted == true) { Spacer(Modifier.width(5.dp)); AyxIcon(Icons.Filled.NotificationsOff, "muted", modifier = Modifier.size(15.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant) }
                            // v278: presence next to the name (1:1 chats only) —
                            // online / typing / recording in green, last seen in grey.
                            // No presence data yet → nothing, like original WhatsApp.
                            if (!entry.isGroup) {
                                listPresence[entry.jid]?.let { pr ->
                                    val ptxt = when (pr.state) {
                                        "composing" -> "typing..."
                                        "recording" -> "recording..."
                                        else -> if (pr.online) "online" else if (pr.lastSeen > 0) "last seen " + fmt(pr.lastSeen * 1000) else ""
                                    }
                                    if (ptxt.isNotEmpty()) {
                                        Spacer(Modifier.width(5.dp))
                                        Text(ptxt, style = MaterialTheme.typography.labelSmall, maxLines = 1,
                                            color = if (pr.state == "composing" || pr.state == "recording" || pr.online) AYX_GREEN else MaterialTheme.colorScheme.onSurfaceVariant)
                                    }
                                }
                            }
                        }
                        val isPinnedChat = PinnedStore.isChatPinned(entry.jid)
                        if (entry.lastTs > 0 || isPinnedChat) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                if (isPinnedChat) {
                                    AyxIcon(
                                        Icons.Filled.PushPin,
                                        "pinned chat",
                                        modifier = Modifier.size(13.dp).graphicsLayer { rotationZ = 45f },
                                        tint = AYX_GREEN,
                                    )
                                    if (entry.lastTs > 0) Spacer(Modifier.width(4.dp))
                                }
                                if (entry.lastTs > 0) {
                                    entry.lastMsg?.takeIf { it.fromMe }?.let { lm ->
                                        MsgTicks(lm.status, MaterialTheme.colorScheme.onSurfaceVariant)
                                        Spacer(Modifier.width(3.dp))
                                    }
                                    Text(fmt(entry.lastTs), style = MaterialTheme.typography.labelSmall)
                                }
                            }
                        }
                    }
                    // Unread badge (WhatsApp-style). 1:1 chats: Baileys
                    // unreadCount is a real server-maintained count — pass
                    // it through. GROUPS (BUG FIX): that same value is only
                    // an "any unread" flag for groups — it caps at 1 no
                    // matter how many messages are pending — so a group's
                    // badge is counted locally instead: this row's incoming
                    // messages newer than the persisted read marker
                    // (GroupReadStore, written on every open). The server
                    // value stays as a floor, and a zero from the server
                    // (read elsewhere / marked read) is always honoured.
                    // Locally cleared the moment the chat was opened
                    // (clearedUnread) so the badge drops instantly — a
                    // message that arrived AFTER the mark-read still shows.
                    val serverUnread = entry.info?.unreadCount ?: 0
                    val unread = if (entry.isGroup) {
                        val marker = maxOf(clearedUnread[entry.jid] ?: 0L, GroupReadStore.marker(entry.jid))
                        when {
                            entry.lastTs > 0 && marker >= entry.lastTs -> 0
                            serverUnread <= 0 -> 0
                            marker > 0 -> maxOf(serverUnread, entry.msgs.count { m -> !m.fromMe && m.ts > marker })
                            else -> serverUnread
                        }
                    } else if (maxOf(clearedUnread[entry.jid] ?: 0L, GroupReadStore.marker(entry.jid)) >= entry.lastTs && entry.lastTs > 0) 0 else serverUnread
                    val msgPrev = entry.lastMsg?.let { chatPreview(it, entry.isGroup) }
                    val infoPrev = entry.info?.let { chatInfoPreview(it) }?.takeIf { it.isNotEmpty() }
                    val preview = when {
                        entry.lastMsg != null && infoPrev != null && (entry.info?.lastTs ?: 0L) > entry.lastMsg.ts -> infoPrev
                        msgPrev != null -> msgPrev
                        infoPrev != null -> infoPrev
                        else -> ""
                    }
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        Text(preview, style = MaterialTheme.typography.bodySmall,
                            maxLines = 1, overflow = TextOverflow.Ellipsis,
                            color = if (unread > 0) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant,
                            fontWeight = if (unread > 0) FontWeight.SemiBold else FontWeight.Normal,
                            modifier = Modifier.weight(1f))
                        if (unread > 0) {
                            Spacer(Modifier.width(6.dp))
                            val mutedRow = ChatFlags.isMuted(entry.jid) || entry.info?.muted == true
                            Box(Modifier.size(20.dp).clip(CircleShape)
                                .background(if (mutedRow) MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.45f) else AYX_GREEN),
                                contentAlignment = Alignment.Center) {
                                Text(if (unread > 99) "99+" else unread.toString(), color = Color.White,
                                    style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }
            }
            }
            rowContent()
            }
            // // HIDDEN
        }
        }
    }

    menuChat?.let { jid ->
        val row = rows.find { it.jid == jid }
        val cname = row?.let { chatTitleOfRow(it) } ?: jid.substringBefore("@")
        val clast = row?.lastMsg
        val cprev = clast?.let { chatPreview(it, jid.endsWith("@g.us")) } ?: ""
        val pinnedChat = PinnedStore.isChatPinned(jid)
        ChatActionSheet(
            name = cname, jid = jid, preview = cprev, lastTs = row?.lastTs ?: 0L, dpCache = dpCache,
            anchor = menuChatAnchor,
            pinned = pinnedChat,
            pinnedCount = PinnedStore.pinnedChatCount(),
            muted = ChatFlags.isMuted(jid),
            hidden = ChatFlags.hidden[jid] == true,
            locked = ChatFlags.locked[jid] == true,
            onDismiss = { menuChat = null },
            onTogglePin = {
                val res = PinnedStore.togglePinChat(jid)
                when (res) {
                    PinnedStore.PinChatResult.PINNED -> AyxToast.show(ctx, Lang.f("Chat pinned (%s/%s)", PinnedStore.pinnedChatCount(), PinnedStore.MAX_PINNED_CHATS), Toast.LENGTH_SHORT)
                    PinnedStore.PinChatResult.UNPINNED -> AyxToast.show(ctx, Lang.t("Chat unpinned"), Toast.LENGTH_SHORT)
                    PinnedStore.PinChatResult.LIMIT_REACHED -> AyxToast.show(ctx, Lang.t("Only 5 chats can be pinned. Unpin another chat first."), Toast.LENGTH_SHORT)
                }
                menuChat = null
            },
            onMute = { menuChat = null; mutePick = jid },
            onUnmute = { ChatFlags.unmute(jid); menuChat = null },
            onHide = { ChatFlags.toggleHidden(jid); menuChat = null },
            onLock = { ChatFlags.toggleLocked(jid); menuChat = null },
            onDelete = { menuChat = null; onDelete(jid) },
        )
    }
    mutePick?.let { jid ->
        MuteTimerDialog(onDismiss = { mutePick = null }, onPick = { ms -> ChatFlags.muteFor(jid, ms); mutePick = null })
    }
}


// Chat long-press action sheet (home screen) — same iOS frosted UI with pin (max 5), mute, hide, lock, delete
@Composable
private fun ChatActionSheet(
    name: String,
    jid: String,
    preview: String,
    lastTs: Long,
    dpCache: MutableMap<String, ImageBitmap?>,
    anchor: androidx.compose.ui.geometry.Rect? = null,
    pinned: Boolean,
    pinnedCount: Int,
    muted: Boolean,
    hidden: Boolean,
    locked: Boolean,
    onDismiss: () -> Unit,
    onTogglePin: () -> Unit,
    onMute: () -> Unit,
    onUnmute: () -> Unit,
    onHide: () -> Unit,
    onLock: () -> Unit,
    onDelete: () -> Unit,
) {
    val cardBg = MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.94f)
    val borderCol = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.10f)
    val pinLabel = when {
        pinned -> "Unpin chat"
        pinnedCount >= PinnedStore.MAX_PINNED_CHATS -> "Pin chat (${pinnedCount}/5)"
        else -> "Pin chat"
    }
    val actions = listOf(
        IosMenuAction(pinLabel, if (pinned) IosGlyph.UNPIN else IosGlyph.PIN, onClick = onTogglePin),
        IosMenuAction(if (muted) "Unmute chat" else "Mute chat", if (muted) IosGlyph.UNMUTE else IosGlyph.MUTE, onClick = if (muted) onUnmute else onMute),
        IosMenuAction(if (hidden) "Unhide chat" else "Hide chat", if (hidden) IosGlyph.UNHIDE else IosGlyph.HIDE, onClick = onHide),
        IosMenuAction(if (locked) "Unlock chat" else "Lock chat", if (locked) IosGlyph.UNLOCK else IosGlyph.LOCK, onClick = onLock),
        IosMenuAction("Delete chat", IosGlyph.DELETE, destructive = true, onClick = onDelete),
    )
    val headerText = buildString {
        if (lastTs > 0L) append(fmt(lastTs))
        if (pinned || lastTs <= 0L) {
            if (isNotEmpty()) append(" · ")
            append("Pinned $pinnedCount/${PinnedStore.MAX_PINNED_CHATS}")
        }
    }
    IosContextOverlay(
        anchor = anchor,
        alignEnd = false,
        headerLabel = headerText,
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
                    Avatar(jid, name, dpCache, 48.dp)
                    Spacer(Modifier.width(12.dp))
                    Column(Modifier.weight(1f)) {
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                            Text(name, style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f, false))
                            if (pinned || lastTs > 0L) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    if (pinned) {
                                        AyxIcon(Icons.Filled.PushPin, "pinned", modifier = Modifier.size(12.dp).graphicsLayer { rotationZ = 45f }, tint = AYX_GREEN)
                                        if (lastTs > 0L) Spacer(Modifier.width(4.dp))
                                    }
                                    if (lastTs > 0L) Text(fmt(lastTs), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                            }
                        }
                        if (preview.isNotBlank()) {
                            Text(preview, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                    }
                }
            }
        },
    )
}


// Mute duration picker — 5m / 10m / 30m / 1h / 2h / 3h / permanently
@Composable
private fun MuteTimerDialog(onDismiss: () -> Unit, onPick: (Long) -> Unit) {
    val onSurf = MaterialTheme.colorScheme.onSurface
    val opts = listOf(
        "5 minutes" to 5 * 60_000L, "10 minutes" to 10 * 60_000L, "30 minutes" to 30 * 60_000L,
        "1 hour" to 60 * 60_000L, "2 hours" to 2 * 60 * 60_000L, "3 hours" to 3 * 60 * 60_000L,
        "Permanently" to ChatFlags.MUTE_FOREVER,
    )
    Dialog(onDismissRequest = onDismiss) {
        StyledSurface(shape = uiShapeFor(24), color = dialogBg().copy(alpha = 0.97f),
            tonalElevation = 0.dp, shadowElevation = 0.dp,
            modifier = Modifier.fillMaxWidth().border(1.dp, onSurf.copy(alpha = 0.10f), uiShapeFor(24))) {
            Column(Modifier.padding(vertical = 8.dp)) {
                Text(Lang.t("Mute for…"), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.padding(horizontal = 18.dp, vertical = 10.dp))
                HorizontalDivider(color = onSurf.copy(alpha = 0.08f))
                opts.forEach { (label, ms) ->
                    Row(Modifier.fillMaxWidth().clickable { onPick(ms) }.padding(horizontal = 18.dp, vertical = 13.dp), verticalAlignment = Alignment.CenterVertically) {
                        AyxIcon(if (ms >= ChatFlags.MUTE_FOREVER) Icons.Filled.NotificationsOff else Icons.Filled.Schedule, null, tint = AYX_GREEN, modifier = Modifier.size(20.dp))
                        Spacer(Modifier.width(16.dp))
                        Text(Lang.t(label), style = MaterialTheme.typography.bodyLarge)
                    }
                }
            }
        }
    }
}


// v290 (Feature 4): account switcher — long-press the profile icon (header,
// Single-account mode: AccountSwitcherDialog removed.

/**
 * Display grouping for the chat list: consecutive media messages that belong
 * to one batch collapse into ONE album group. Authoritative path: a shared
 * albumId (the gateway tags batch sends). Fallback for media that arrived
 * without an albumId (e.g. an album sent from the official app / another
 * device): same sender, image/video only, each neighbour ≤45s apart, total
 * span ≤3 min, at most 10 — the same visual clustering WhatsApp itself
 * does. Anything else stays a single-message group and renders as before.
 */
internal fun groupChatRows(rows: List<GatewayClient.Msg>): List<List<GatewayClient.Msg>> {
    fun eligible(m: GatewayClient.Msg) = (m.mediaType == "image" || m.mediaType == "video") && m.mediaName != null && !m.deleted && m.id != null
    fun senderKey(m: GatewayClient.Msg) = if (m.fromMe) "me" else (m.sender ?: m.name)
    fun canJoin(group: List<GatewayClient.Msg>, m: GatewayClient.Msg): Boolean {
        if (!eligible(m) || group.any { !eligible(it) }) return false
        val head = group.first()
        if (head.fromMe != m.fromMe || senderKey(head) != senderKey(m)) return false
        val ids = group.map { it.albumId } + m.albumId
        if (ids.any { it != null }) {
            // Album groups are exact: every member must carry the SAME id.
            val a = ids.firstOrNull { it != null } ?: return false
            return ids.all { it == a }
        }
        val gap = group.last().ts - m.ts
        if (gap < 0L || gap > 45_000L) return false
        if (head.ts - m.ts > 180_000L) return false
        return group.size < 10
    }
    val out = mutableListOf<MutableList<GatewayClient.Msg>>()
    for (m in rows) {
        val g = out.lastOrNull()
        if (g != null && canJoin(g, m)) g.add(m) else out.add(mutableListOf(m))
    }
    return out
}


/** Stable LazyColumn key for a display group: singles keep the historic
 *  per-message key; albums anchor on their newest item so the key survives
 *  older history pages joining the group. */
internal fun groupRowKey(g: List<GatewayClient.Msg>): String {
    val first = g.first()
    val base = first.id ?: "opt-${first.ts}-${first.text.hashCode()}"
    return if (g.size > 1) "grp-$base" else base
}
