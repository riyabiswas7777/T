package ayx.whatsapp

import ayx.whatsapp.core.AyxAnim
import ayx.whatsapp.core.AyxMotion
import android.Manifest
import ayx.whatsapp.ui.AyxFadeInListItem
import ayx.whatsapp.ui.safeBlur
import android.content.Context
import android.content.pm.PackageManager
import android.net.Uri
import android.provider.Settings
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.compose.animation.AnimatedVisibility
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.key
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.awaitHorizontalTouchSlopOrCancellation
import androidx.compose.foundation.gestures.horizontalDrag
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.snapshots.SnapshotStateList
import androidx.compose.ui.unit.sp
import androidx.compose.animation.expandVertically
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.tween
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.platform.LocalHapticFeedback
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.flow.first
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.foundation.layout.offset
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Crop
import androidx.compose.material.icons.filled.Animation
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInWindow
import androidx.compose.material.icons.filled.EmojiEmotions
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Mic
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
import androidx.compose.ui.graphics.luminance
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.unit.dp
import androidx.compose.animation.animateContentSize
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.animation.core.spring
import androidx.core.content.ContextCompat
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext


@OptIn(ExperimentalFoundationApi::class)
@Composable
internal fun ChatDetail(
    historyRev: Int,
    chat: String,
    measuredHeaderHeightPx: Int = 0,
    /** Announcement group + main admin nahi: type box hide, notice dikhe. */
    announceReadOnly: Boolean = false,
    announceNotice: String = Lang.t("Only admins can send messages"),
    messages: List<GatewayClient.Msg>,
    globalStickerMessages: List<GatewayClient.Msg> = emptyList(),
    optimistic: List<OptMsg>,
    uploading: List<UploadingMedia> = emptyList(),
    canSend: Boolean,
    isBlocked: Boolean = false,
    onUnblock: () -> Unit = {},
    onSend: (String) -> Unit,
    onMedia: (GatewayClient.Msg) -> Unit,
    onShare: (GatewayClient.Msg) -> Unit,
    onDownload: (GatewayClient.Msg) -> Unit,
    onReact: (GatewayClient.Msg, String) -> Unit,
    onDeleteMsg: (GatewayClient.Msg, Boolean) -> Unit,
    onAttach: () -> Unit,
    onPickChatPhoto: () -> Unit,
    onPickChatVideo: () -> Unit,
    onPickChatMediaBatch: (List<android.net.Uri>) -> Unit = {},
    onAddCustomSticker: () -> Unit = {},
    onPickTelegramZip: () -> Unit = {},
    onSendStickerWebP: (ByteArray, Boolean, String?) -> Unit = { _, _, _ -> },
    onSendVoiceNote: (RecordedVoiceNote) -> Unit = {},
    onCamera: () -> Unit,
    onReplySend: (String, String, String) -> Unit,
    onEditMsg: (GatewayClient.Msg, String) -> Unit,
    onForward: (GatewayClient.Msg) -> Unit,
    onAvatarClick: (String) -> Unit,
    previewCache: MutableMap<String, ImageBitmap?>,
    dpCache: MutableMap<String, ImageBitmap?>,
    wallpaper: ImageBitmap?,
    pendingMedia: Pair<android.net.Uri, String>?,
    onClearPendingMedia: () -> Unit,
    viewOnce: Boolean = false,
    onToggleViewOnce: () -> Unit = {},
    pendingBatch: List<Pair<android.net.Uri, String>> = emptyList(),
    onClearPendingBatch: () -> Unit = {},
    onRemovePendingBatchAt: (Int) -> Unit = {},
    onSendBatch: (String) -> Unit = {},
    /** Queued (not yet sent) messages in this chat — shown as a banner, never faked as sent. */
    queuedCount: Int = 0,
    onRetryQueued: () -> Unit = {},
    /** U2: selection state is hoisted to the parent so ChatGlassHeader renders it. */
    selMode: Boolean,
    onSelModeChange: (Boolean) -> Unit,
    selIds: SnapshotStateList<String>,
    onExitSel: () -> Unit,
    onSelectionActions: (SelActions) -> Unit = {},
    /** In-chat message search bar visibility (hoisted — opened from the glass header's 3-dot "Search"). */
    searchOpen: Boolean = false,
    onSearchOpenChange: (Boolean) -> Unit = {},
    /** v278: presence of the open chat — drives the typing bubble above the composer. */
    presence: GatewayClient.Presence? = null,
    /** v290 (Feature 2): statuses for the status-reply preview — a quoted
     * message whose id matches a status shows that status's cover photo
     * in the quote block; tapping it opens the status in the viewer. */
    statuses: List<GatewayClient.StatusItem> = emptyList(),
    onOpenStatus: (GatewayClient.StatusItem) -> Unit = {},
    pinJumpTarget: Pair<String, Int>? = null,
    onLatestMsg: (GatewayClient.Msg) -> Unit = {},
    onButtonOptimistic: (String, String) -> Unit = { _, _ -> },
    freezeLastSeenOn: Boolean = false,
    onSendImOnline: (String, String) -> Unit = { _, _ -> },
    onOpenAiSettings: () -> Unit = {},
    swipeBackProgress: androidx.compose.runtime.MutableFloatState? = null,
    onSwipeExitToHome: () -> Unit = {},
    onContextMenuOpen: (Boolean) -> Unit = {},
) {
    val clipboard = LocalClipboardManager.current
    val ctx = LocalContext.current
    val msgHaptics = LocalHapticFeedback.current
    // v290 (Feature 2): status-reply preview lookup — a quoted message id
    // that matches a status id means the reply is to that status. Rebuilt
    // only when the status list changes.
    // Lazy: only quoted status-replies need this map, so chat open does not
    // pay to build it (and status-list updates do not rebuild it) unless a
    // visible bubble actually asks.
    val statusById by remember(statuses) {
        lazy { statuses.mapNotNull { s -> s.id?.let { it to s } }.toMap() }
    }
    // Keyed by chat: each chat gets its own composer state. An unkeyed
    // remember let one chat's typed text ghost into another chat during
    // the screen-switch transition ("garbled leftover text").
    var input by remember(chat) { mutableStateOf("") }
    // Announcement pehchan chat khulte hi fresh metadata se pakki karo
    // (chat-row purani ho sakti hai). Admin hu to type box normal.
    var fetchedReadOnly by remember(chat) { mutableStateOf<Boolean?>(null) }
    var fetchedNotice by remember(chat) { mutableStateOf<String?>(null) }
    LaunchedEffect(chat) {
        if (chat.endsWith("@g.us")) {
            val gi = GatewayClient.getGroupInfo(chat)
            if (gi.known) {
                fetchedReadOnly = gi.announceOnly && !gi.groupCanSend
                fetchedNotice = if (gi.isCommunityAnnounce)
                    Lang.t("You can reply to announcements, but only community admins can send them.")
                else Lang.t("Only admins can send messages")
            }
        }
    }
    val composerReadOnly = fetchedReadOnly ?: announceReadOnly
    val composerNotice = fetchedNotice ?: announceNotice
    // Text Animation: bridge between the composer field and the send button (burst target + trigger).
    val textAnimBus = remember { TextAnimBus() }
    var attachMenu by remember { mutableStateOf(false) }
    var stickerPickerOpen by remember(chat) { mutableStateOf(false) }
    val voiceRecorder = remember(chat) { ChatVoiceRecorder(ctx) }
    var recordingAudio by remember(chat) { mutableStateOf(false) }
    var voiceStagedDraft by remember(chat) { mutableStateOf(false) }
    var recElapsedMs by remember(chat) { mutableStateOf(0L) }
    val recLevels = remember { mutableStateListOf<Float>() }
    var pendingVoiceAfterPerm by remember(chat) { mutableStateOf(false) }
    val keyboardController = LocalSoftwareKeyboardController.current
    val chatFocusManager = LocalFocusManager.current
    val recordAudioPermLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (granted && pendingVoiceAfterPerm) {
            pendingVoiceAfterPerm = false
            stickerPickerOpen = false
            keyboardController?.hide()
            chatFocusManager.clearFocus()
            AyxToast.show(ctx, Lang.t("Mic ready — hold mic button to record"), Toast.LENGTH_SHORT)
        } else {
            pendingVoiceAfterPerm = false
            if (!granted) AyxToast.show(ctx, Lang.t("Microphone permission needed"), Toast.LENGTH_SHORT)
        }
    }
    LaunchedEffect(recordingAudio) {
        if (!recordingAudio) return@LaunchedEffect
        if (!voiceRecorder.hasDraft && !voiceStagedDraft && recElapsedMs == 0L) {
            recLevels.clear()
        }
        while (recordingAudio) {
            recElapsedMs = voiceRecorder.elapsedMs()
            recLevels.add(voiceRecorder.sampleLevel())
            if (recLevels.size > 28) recLevels.removeAt(0)
            delay(60L)
        }
    }
    DisposableEffect(chat) {
        onDispose {
            recordingAudio = false
            voiceStagedDraft = false
            recElapsedMs = 0L
            voiceRecorder.cancel()
        }
    }
    var replyTo by remember { mutableStateOf<GatewayClient.Msg?>(null) }
    var showScheduledList by remember { mutableStateOf(false) }
    var showSendOptions by remember { mutableStateOf(false) }
    var showAiEditor by remember { mutableStateOf(false) }
    if (showScheduledList) ScheduledListDialog { showScheduledList = false }
    var reactMsg by remember { mutableStateOf<GatewayClient.Msg?>(null) }
    // iOS-style selection: window bounds of the long-pressed bubble, captured
    // at press time so the action sheet can float its copy at the message's
    // own position (see MessageActionSheet).
    var reactAnchor by remember { mutableStateOf<androidx.compose.ui.geometry.Rect?>(null) }
    var editMsg by remember { mutableStateOf<GatewayClient.Msg?>(null) }
    var infoMsg by remember { mutableStateOf<GatewayClient.Msg?>(null) }
    // multi-select state: long-press → "Select" enters a mode where tapping bubbles toggles them.
    // U2: selMode/selIds are hoisted (parent params) so the glass header renders selection mode.
    // Blur strictly the message list behind the long-press popup so header + type box stay crisp & visible.
    val isContextMenuOpen = reactMsg != null
    val listMenuBlur by animateDpAsState(
        targetValue = if (isContextMenuOpen) 12.dp else 0.dp,
        animationSpec = tween(160, easing = CubicBezierEasing(0.2f, 0f, 0f, 1f)),
        label = "chatListMenuBlur",
    )
    LaunchedEffect(isContextMenuOpen) { onContextMenuOpen(isContextMenuOpen) }
    DisposableEffect(Unit) { onDispose { onContextMenuOpen(false) } }
    // message translation (double-tap). Ask the target language once, then translate directly.
    val transScope = rememberCoroutineScope()
    var askTransFor by remember { mutableStateOf<GatewayClient.Msg?>(null) }
    fun runTranslate(m: GatewayClient.Msg) {
        val id = m.id ?: return
        if (m.text.isBlank()) return
        transScope.launch {
            // ML Kit on-device, no API key. First use downloads the
            // ~30 MB language model, then it works offline.
            MessageTranslator.ensureInit(ctx)
            val (code, _) = MessageTranslator.resolve(TranslateStore.lang)
            if (code !in MessageTranslator.downloadedCodes())
                AyxToast.show(ctx, Lang.t("Downloading language model (~30 MB)…"), Toast.LENGTH_SHORT)
            val t = MessageTranslator.translate(m.text, TranslateStore.lang)
            if (t != null) TranslateStore.cache[id] = t
            else AyxToast.show(ctx, Lang.t("Translation failed. Check internet for the first model download."), Toast.LENGTH_SHORT)
        }
    }
    fun onTranslateMsg(m: GatewayClient.Msg, force: Boolean = false) {
        val id = m.id ?: return
        // force = long-press menu se explicit tap: Settings mode off ho
        // tab bhi translate on/off hoga.
        if ((!force && TranslateStore.mode == "off") || m.text.isBlank()) return
        if (TranslateStore.cache.containsKey(id)) { TranslateStore.cache.remove(id); return }   // toggle off
        if (!TranslateStore.configured) { askTransFor = m; return }                               // ask once
        runTranslate(m)
    }
    askTransFor?.let { m ->
        TranslateLangDialog(onDismiss = { askTransFor = null }, onPick = { lang ->
            TranslateStore.chooseLang(lang); askTransFor = null; runTranslate(m)
        })
    }
    // Per-chat paged history + instant memory/disk cache: opening any chat
    // renders cached bubbles on Frame 0 instead of staring at a blank wallpaper.
    val acctId = remember(chat) { AccountStore.activeId() }
    var pagedMsgs by remember(chat) { mutableStateOf(ChatCache.peekChatMemory(acctId, chat)) }
    var deletedIds by remember(chat) { mutableStateOf<Set<String>>(emptySet()) }
    val deletingIds = remember(chat) { mutableStateMapOf<String, Boolean>() }
    val deleteFxScope = rememberCoroutineScope()
    val finalizeDeleteMsg: (GatewayClient.Msg, Boolean) -> Unit = { m, everyone ->
        DeletedMsgs.remove(ctx, m.chat, m.id, m.ts, m.text)
        PinnedStore.unpinMessage(m.chat, PinnedStore.stablePinId(m))
        m.id?.let { deletedIds = deletedIds + it; deletingIds.remove(it) }
        pagedMsgs = pagedMsgs.filterNot { x ->
            if (m.id != null) x.id == m.id
            else (x.chat == m.chat && x.text == m.text && kotlin.math.abs(x.ts - m.ts) < 6000L)
        }
        onDeleteMsg(m, everyone)
    }
    val doDeleteMsg: (GatewayClient.Msg, Boolean) -> Unit = { m, everyone ->
        val mid = m.id
        if (mid != null && !AyxMotion.isReducedMotion(ctx) && !deletingIds.containsKey(mid)) {
            deletingIds[mid] = true
            deleteFxScope.launch {
                delay(430L)
                finalizeDeleteMsg(m, everyone)
            }
        } else {
            finalizeDeleteMsg(m, everyone)
        }
    }
    reactMsg?.let { rm ->
        val favSt = remember(rm.mediaName, StickerStore.version.intValue) {
            rm.mediaType == "sticker" && StickerStore.isMessageFavorited(ctx, rm.mediaName)
        }
        MessageActionSheet(
            m = rm,
            anchor = reactAnchor,
            isPinned = PinnedStore.isMessagePinned(chat, rm),
            isFavSticker = favSt,
            onToggleFavSticker = if (rm.mediaType == "sticker" && !rm.deleted && rm.mediaName != null) {
                {
                    transScope.launch {
                        val added = StickerStore.toggleFavoriteFromChat(ctx, rm)
                        AyxToast.show(ctx, if (added) Lang.t("Added to favorite stickers") else Lang.t("Removed from favorites"), Toast.LENGTH_SHORT)
                    }
                    reactMsg = null
                }
            } else null,
            previewCache = previewCache,
            onDismiss = { reactMsg = null },
            onReact = { e -> onReact(rm, e); reactMsg = null },
            onPinToggle = {
                val sName = if (rm.fromMe) "You" else (rm.sender?.let { SetName.get(it) ?: ContactStore.nameFor(it) }
                    ?: SetName.get(chat) ?: ContactStore.nameFor(chat) ?: rm.name)
                val added = PinnedStore.togglePinMessage(chat, rm, sName)
                AyxToast.show(ctx, if (added) Lang.t("Message pinned") else Lang.t("Message unpinned"), Toast.LENGTH_SHORT)
                reactMsg = null
            },
            onEdit = { editMsg = rm; reactMsg = null },
            onInfo = { infoMsg = rm; reactMsg = null },
            onReply = { replyTo = rm; reactMsg = null },
            onForward = { onForward(rm); reactMsg = null },
            onCopy = { clipboard.setText(AnnotatedString(rm.text)); reactMsg = null },
            onSelect = { onSelModeChange(true); rm.id?.let { if (it !in selIds) selIds.add(it) }; reactMsg = null },
            onDeleteEveryone = { doDeleteMsg(rm, true); reactMsg = null },
            onDeleteMe = { doDeleteMsg(rm, false); reactMsg = null },
            onTranslate = if (rm.text.isNotBlank() && !rm.deleted) {
                { onTranslateMsg(rm, force = true); reactMsg = null }
            } else null,
            translateOn = rm.id?.let { TranslateStore.cache.containsKey(it) } == true,
        )
    }
    editMsg?.let { em -> EditMessageDialog(em, onDismiss = { editMsg = null }, onSave = { txt -> onEditMsg(em, txt); editMsg = null }) }
    infoMsg?.let { im -> MessageInfoDialog(im) { infoMsg = null } }
    var hasMoreHistory by remember(chat) { mutableStateOf(true) }
    var loadingOlder by remember(chat) { mutableStateOf(false) }
    // v203: gates the open-at-last-seen scroll — it must resolve against the
    // full initial window, not the poll-only rows of the first composition.
    var initialPageDone by remember(chat) { mutableStateOf(pagedMsgs.isNotEmpty()) }
    // Initial page: seed immediately from disk cache on IO if memory missed,
    // wait for the open slide to land cleanly, then refresh newest 200 from gateway.
    LaunchedEffect(chat) {
        if (pagedMsgs.isEmpty()) {
            val disk = withContext(Dispatchers.IO) { ChatCache.loadChatDisk(ctx, acctId, chat) }
            if (disk.isNotEmpty()) {
                pagedMsgs = disk.filterNot { it.id != null && it.id in deletedIds }
                hasMoreHistory = true
                disk.maxByOrNull { it.ts }?.let(onLatestMsg)
                initialPageDone = true
            }
        }
        // Cached bubbles render frame 0; the 200-message refresh lands after
        // the 185ms open slide + settle instead of mid-slide. Empty chats
        // fetch almost immediately so the spinner does not linger.
        delay(if (pagedMsgs.isNotEmpty() || messages.isNotEmpty()) 340L else 40L)
        val fresh = GatewayClient.getChatMessages(chat, limit = 2000)
        if (fresh.isNotEmpty()) {
            val prevDeleted = pagedMsgs.filter { it.deleted && it.id != null }.mapNotNullTo(HashSet()) { it.id }
            val mergedFresh = if (prevDeleted.isEmpty()) fresh else fresh.map { if (it.id in prevDeleted && !it.deleted) it.copy(deleted = true) else it }
            ChatCache.saveChatDisk(ctx, acctId, chat, mergedFresh)
            pagedMsgs = mergedFresh.filterNot { it.id != null && it.id in deletedIds }
            hasMoreHistory = true
            mergedFresh.maxByOrNull { it.ts }?.let(onLatestMsg)
        }
        initialPageDone = true
    }
    // Observe history for the entire time the conversation is open. Reading
    // this page only reads the gateway store and cannot trigger a fetch loop.
    LaunchedEffect(chat, initialPageDone, historyRev) {
        if (initialPageDone && historyRev > 0) {
            val fresh = GatewayClient.getChatMessages(chat, localOnly = true)
            if (fresh.isNotEmpty()) {
                val ids = fresh.mapNotNullTo(HashSet()) { it.id }
                pagedMsgs = (fresh + pagedMsgs.filter { it.id != null && it.id !in ids })
                    .filterNot { it.id != null && it.id in deletedIds }
                    .sortedByDescending { it.ts }
                hasMoreHistory = true
            }
        }
    }
    // Merge paged history + live poll messages for this chat (new arrivals
    // while the chat is open), deduped by Baileys id — never shown twice.
    val serverMsgs = remember(pagedMsgs, messages, deletedIds) {
        val byId = LinkedHashMap<String, GatewayClient.Msg>(pagedMsgs.size + messages.size)
        val noId = mutableListOf<GatewayClient.Msg>()
        for (m in pagedMsgs) {
            val id = m.id
            if (id != null) {
                if (id !in deletedIds) byId[id] = m
            } else noId.add(m)
        }
        for (m in messages) {
            val id = m.id
            if (id != null) {
                if (id !in deletedIds) {
                    val prev = byId[id]
                    byId[id] = if (prev != null && prev.deleted && !m.deleted) m.copy(deleted = true) else m
                }
            } else noId.add(m)
        }
        // Ghost duplicate guard: ek hi interactive jawab do id se aa
        // sakta hai (gateway stored entry + WA echo / history re-sync).
        // Same chat, fromMe, same text+quoted, 5s ke andar = ek hi
        // bubble — buttons wala rakho. Jo bheja hi nahi, wo nahi dikhega.
        val deduped = ArrayList<GatewayClient.Msg>()
        for (m in (byId.values + noId).sortedByDescending { it.ts }) {
            // Media duplicate: mediaName = "<msgId>.<ext>" hai, isliye do
            // copy (echo + history re-sync, alag id) ka naam kabhi match
            // nahi hota. Asli pehchan thumb hai: dono copy ka
            // jpegThumbnail byte-identical hota hai. LEKIN window sirf
            // same-timestamp (<=2s) rakho: echo/history copy ka
            // messageTimestamp ek hi second hota hai, jabki wahi photo
            // dobara bhejna (normal ke baad HD, ya ulta) legit naya
            // message hai — purana 2-min window usi ko duplicate samajh
            // ke chhupa deta tha (normal bheja, chat me show hi nahi).
            // Sab show ho, double kabhi nahi — dono ek sath.
            fun mediaDup(e: GatewayClient.Msg): Boolean {
                if (m.mediaName == null || e.mediaName == null) return false
                if (e.mediaType != m.mediaType || e.text != m.text) return false
                if (kotlin.math.abs(e.ts - m.ts) > 2_000L) return false
                if (e.mediaName == m.mediaName) return true
                val t1 = m.thumb; val t2 = e.thumb
                if (!t1.isNullOrEmpty() && t1 == t2) return true
                // Ek copy thumb-less aaye to same-second wala same
                // type/caption bhi duplicate hai — legit album same
                // albumId se bacha hai.
                if ((t1.isNullOrEmpty() || t2.isNullOrEmpty()) &&
                    kotlin.math.abs(e.ts - m.ts) <= 1_500L &&
                    !(m.albumId != null && e.albumId == m.albumId)) return true
                return false
            }
            var dupIdx = -1
            for (i in deduped.indices) {
                val e = deduped[i]
                if (e.ts - m.ts > 120_000L) break  // newest-first: aage aur purane
                if (e.chat == m.chat && e.fromMe == m.fromMe &&
                    (if (m.fromMe) e.sender == m.sender || e.sender == null || m.sender == null else e.sender == m.sender) &&
                    (mediaDup(e) ||
                    (m.fromMe && kotlin.math.abs(e.ts - m.ts) <= 10_000L &&
                        m.text.isNotBlank() && e.text == m.text &&
                        (e.quotedText ?: "") == (m.quotedText ?: "") &&
                        (e.buttons.isNotEmpty() || m.buttons.isNotEmpty())))) { dupIdx = i; break }
            }
            if (dupIdx >= 0) {
                if (deduped[dupIdx].buttons.isEmpty() && m.buttons.isNotEmpty()) deduped[dupIdx] = m
            } else deduped.add(m)
        }
        deduped
    }
    // newest first (reverseLayout shows newest at bottom, opens there, no jump)
    // 1:1 optimistic-vs-echo dedupe (DISPLAY guard): an optimistic bubble
    // is dropped when a server fromMe message with the same text and a
    // timestamp in [opt-8s, opt+2min] exists — each echo covers exactly
    // ONE optimistic, so sending the same text twice keeps both bubbles.
    // Without this, a late echo (or a flushed queued send) showed the
    // same text twice, stacked/overlapping with the optimistic bubble.
    val keptDeleted by produceState<List<GatewayClient.Msg>>(emptyList(), chat, serverMsgs, deletedIds) {
        val liveIds = serverMsgs.mapNotNull { it.id }.toSet()
        value = withContext(Dispatchers.IO) {
            DeletedMsgs.getForChat(ctx, chat)
                .filter { it.id !in liveIds && it.id !in deletedIds }
        }
    }
    val rows = remember(serverMsgs, optimistic, keptDeleted) {
        if (optimistic.isEmpty() && keptDeleted.isEmpty()) {
            // Common case: serverMsgs is already newest-first — no re-sort
            // of the whole history on the main thread during chat open.
            serverMsgs
        } else {
            val echoes = serverMsgs.filter { it.fromMe }.toMutableList()
            val liveOptimistic = optimistic.filterNot { opt ->
                val idx = echoes.indexOfFirst { e ->
                    e.text == opt.text && e.ts >= opt.ts - 8000 && e.ts <= opt.ts + 120_000
                }
                if (idx >= 0) { echoes.removeAt(idx); true } else false
            }
            (serverMsgs + keptDeleted + liveOptimistic.map { GatewayClient.Msg(chat, "", true, it.text, it.ts, quotedText = it.quotedText, status = if (it.sent) 2 else 0) }).sortedByDescending { it.ts }
        }
    }
    // Display grouping: batch media collapses into ONE album group (see
    // groupChatRows). Search / quote-jump still index into `rows` —
    // jumpToRow translates a row index into the display-group index.
    val displayGroups = remember(rows) { groupChatRows(rows) }
    // First-frame window: only the newest groups compose during the open
    // slide; the full history joins ~300ms later (reverseLayout indices at
    // the bottom never shift, older groups append above). This removes the
    // remaining slight stop on chat open without changing scroll behaviour.
    var initialWindowExpanded by remember(chat) { mutableStateOf(false) }
    LaunchedEffect(chat) {
        delay(300L)
        initialWindowExpanded = true
    }
    val visibleDisplayGroups = if (initialWindowExpanded) displayGroups else displayGroups.take(48)
    // U2: hand selection actions up so the glass header drives them.
    LaunchedEffect(rows) {
        onSelectionActions(SelActions(
            selectAll = { selIds.clear(); rows.forEach { it.id?.let { id -> if (id !in selIds) selIds.add(id) } } },
            deleteSelected = {
                rows.filter { it.id != null && it.id in selIds }.forEach { doDeleteMsg(it, it.fromMe) }
                onExitSel()
            }
        ))
    }
    // Keyed by chat: an unkeyed list state let one chat's scroll position
    // leak into the next chat opened in the same composition.
    val listState = remember(chat) { LazyListState() }
    // Message Motion: stamp this chat as freshly opened BEFORE the rows
    // below compose, so the open-cascade can stagger them bottom-up.
    remember(chat) { MessageMotionTracker.chatOpened(chat) }
    // Message Motion "always": leaving the chat ends its motion session
    // (seen-set dropped), so reopening replays the cascade and messages
    // animate on every visit — not just the first one ever.
    DisposableEffect(chat) {
        onDispose {
            MessageMotionTracker.chatClosed(chat)
            // v203: remember the newest visible message so reopening lands
            // where he pressed back instead of jumping to the bottom.
            // The spacer (index 0) and uploading bubbles carry no message —
            // skip them and take the newest visible display group.
            val base = 1 + uploading.size
            val gIdx = listState.layoutInfo.visibleItemsInfo
                .filter { it.index >= base }
                .minOfOrNull { it.index }
                ?.let { it - base }
            val m = gIdx?.let { displayGroups.getOrNull(it)?.firstOrNull() }
            if (m != null) saveChatPos(ctx, chat, m.id, m.ts)
        }
    }
    // Load older history when the user scrolls near the OLD end (highest
    // index — reverseLayout puts the oldest messages there). Older pages
    // are APPENDED at the end, so visible indices never shift and the
    // scroll NEVER jumps or resets. Poll refreshes only merge by id.
    // (New-message auto-scroll to latest lives below, user order.)
    val rowsLive by rememberUpdatedState(rows)
    val pagedLive by rememberUpdatedState(pagedMsgs)
    val hasMoreLive by rememberUpdatedState(hasMoreHistory)
    val loadingOlderLive by rememberUpdatedState(loadingOlder)
    LaunchedEffect(listState, chat) {
        snapshotFlow {
            val li = listState.layoutInfo
            (li.visibleItemsInfo.lastOrNull()?.index ?: 0) to li.totalItemsCount
        }.collect { (lastVisible, totalItems) ->
            val curRows = rowsLive
            if (!hasMoreLive || loadingOlderLive || curRows.isEmpty() || totalItems <= 0) return@collect
            if (lastVisible >= (totalItems - 6).coerceAtLeast(1)) {
                loadingOlder = true
                try {
                    // Scroll up = ALL older messages, page after page,
                    // until truly exhausted. A partial/empty page does
                    // NOT mean history ended: the gateway answers from
                    // local store first and fetches older from WhatsApp
                    // on demand, so keep probing while new messages keep
                    // landing; only repeated no-new pages end it.
                    var tries = 0
                    var oldest = curRows.minOf { it.ts }
                    while (true) {
                        val before = oldest
                        val older = GatewayClient.getChatMessages(chat, before = before, limit = 2000)
                        val curPaged = pagedLive
                        val merged = withContext(Dispatchers.Default) {
                            val existingIds = curPaged.mapNotNullTo(HashSet(curPaged.size)) { it.id }
                            val fresh = older.filter { o -> o.id == null || o.id !in existingIds }
                            if (fresh.isEmpty()) null else (curPaged + fresh).sortedByDescending { it.ts }
                        }
                        if (merged != null) {
                            pagedMsgs = merged
                            val newOldest = merged.minOf { it.ts }
                            if (newOldest >= oldest) {
                                if (++tries >= 4) { hasMoreHistory = false; break }
                                delay(2500L)
                                continue
                            }
                            oldest = newOldest
                            tries = 0
                            // Full page: more may follow immediately.
                            // Partial page with new rows: WhatsApp fetch
                            // may still land more — probe again shortly
                            // instead of declaring history over.
                            if (older.size >= 2000) continue
                            delay(1500L)
                            continue
                        }
                        if (++tries >= 4) { hasMoreHistory = false; break }
                        delay(2500L)
                    }
                } finally {
                    loadingOlder = false
                }
            }
        }
    }
    // Message Motion: mirror the list's scroll state into the tracker so
    // rows first composed mid-scroll use the Scroll style (Settings →
    // Appearance → Message Motion). Plain writes — no recomposition.
    LaunchedEffect(listState, chat) {
        snapshotFlow { listState.isScrollInProgress }
            .collect { MessageMotionTracker.setScrolling(chat, it) }
    }
    // clear the floating header (+ pinned message bar when active): status bar + header card height
    val hasPinnedMsgs = PinnedStore.pinnedMessages(chat).isNotEmpty()
    val pinnedClear = if (hasPinnedMsgs) 60.dp else 0.dp
    val topClear = WindowInsets.statusBars.asPaddingValues().calculateTopPadding() + 78.dp + pinnedClear
    // Composer bottom-blur anchor: card is 64dp (56dp field + 4+4 row
    // padding) with 6dp vertical padding over the ime/nav inset, so the
    // message text center line sits inset+38dp above the screen bottom
    // and the card bottom edge 32dp below that line.
    val composerBottomInset = WindowInsets.ime.union(WindowInsets.navigationBars)
        .asPaddingValues().calculateBottomPadding()

    // ===== In-chat message search + quote-tap jump (ONE shared scroll/highlight helper) =====
    val jumpScope = rememberCoroutineScope()
    // v269 (user order): typing in the composer while scrolled up reading
    // history smoothly brings the list back down to the latest message, and
    // sending does the same so the sent bubble is visible. reverseLayout
    // puts the newest message at index 0 (spacer), so scrolling to 0 is
    // scrolling to the bottom. Incoming messages still never hijack the
    // scroll (see the no-auto-scroll note above) — only the user's own
    // typing/send does.
    fun scrollChatToBottom() {
        jumpScope.launch {
            // Deep in history a straight animate-to-0 crawls through every
            // bubble (looks locked/laggy) — hop near the bottom first,
            // then animate the last stretch smoothly.
            if (listState.firstVisibleItemIndex > 24) listState.scrollToItem(16)
            listState.animateScrollToItem(0)
        }
    }
    var prevInputEmpty by remember(chat) { mutableStateOf(true) }
    LaunchedEffect(input) {
        if (input.isNotEmpty() && prevInputEmpty) scrollChatToBottom()
        prevInputEmpty = input.isEmpty()
    }
    var searchQuery by remember(chat) { mutableStateOf("") }
    var searchPos by remember(chat) { mutableStateOf(0) }
    var highlightId by remember(chat) { mutableStateOf<String?>(null) }
    var pendingJumpId by remember(chat) { mutableStateOf<String?>(null) }
    // Matches over the LOADED rows only (initial page + paged history + live
    // feed), newest first — same order as rows. As older pages load, matches
    // grow on their own because rows is a remember key.
    val searchMatches = remember(rows, searchQuery) {
        val q = searchQuery.trim()
        if (q.isBlank()) emptyList() else rows.indices.filter { rows[it].text.contains(q, ignoreCase = true) }
    }
    fun jumpToRow(rowIdx: Int) {
        val target = rows.getOrNull(rowIdx) ?: return
        val targetKey = target.id ?: PinnedStore.stablePinId(target)
        highlightId = targetKey
        val dIdx = displayGroups.indexOfFirst { g -> g.any { (it.id != null && it.id == target.id) || PinnedStore.stablePinId(it) == targetKey } }
        if (dIdx >= 48) initialWindowExpanded = true
        val itemIdx = 1 + uploading.size + (if (dIdx >= 0) dIdx else rowIdx)
        val li = listState.layoutInfo
        // If target is already comfortably visible (neither buried under composer nor clipped under header),
        // flash highlight without jerking the scroll position down/away.
        val clearlyVisible = li.visibleItemsInfo.any { info ->
            info.index == itemIdx &&
                info.offset >= 80 &&
                (info.offset + info.size) <= (li.viewportEndOffset - 120)
        }
        if (clearlyVisible) return
        // Anchor ~2 items newer so in reverseLayout the jumped message lands in comfortable view above composer.
        val maxIdx = (li.totalItemsCount - 1).coerceAtLeast(0)
        val anchorIdx = (itemIdx - 2).coerceIn(0, maxIdx)
        jumpScope.launch {
            val cur = listState.firstVisibleItemIndex
            val dist = kotlin.math.abs(anchorIdx - cur)
            if (dist > 14) {
                val preJump = if (anchorIdx > cur) anchorIdx - 10 else anchorIdx + 10
                listState.scrollToItem(preJump.coerceIn(0, maxIdx))
            }
            listState.animateScrollToItem(anchorIdx)
        }
    }
    fun jumpToMsgId(id: String) {
        val idx = rows.indexOfFirst { it.id == id || PinnedStore.stablePinId(it) == id }
        if (idx >= 0) jumpToRow(idx) else pendingJumpId = id
    }
    LaunchedEffect(pinJumpTarget) {
        val req = pinJumpTarget ?: return@LaunchedEffect
        jumpToMsgId(req.first)
    }
    fun onQuoteTap(m: GatewayClient.Msg) {
        val qid = m.quotedId
        if (!qid.isNullOrBlank()) { jumpToMsgId(qid); return }
        val qt = m.quotedText
        val cand = if (!qt.isNullOrBlank())
            rows.filter { it.id != null && it.id != m.id && it.text == qt && it.ts <= m.ts }.maxByOrNull { it.ts }
                ?: rows.firstOrNull { it.id != null && it.id != m.id && it.text == qt }
        else null
        if (cand?.id != null) jumpToRow(rows.indexOfFirst { it.id == cand.id })
        else AyxToast.show(ctx, Lang.t("Original message not available"), Toast.LENGTH_SHORT)
    }
    LaunchedEffect(pendingJumpId, rows, hasMoreHistory) {
        val target = pendingJumpId ?: return@LaunchedEffect
        val idx = rows.indexOfFirst { it.id == target || PinnedStore.stablePinId(it) == target }
        if (idx >= 0) { jumpToRow(idx); pendingJumpId = null; return@LaunchedEffect }
        if (!hasMoreHistory) {
            AyxToast.show(ctx, Lang.t("Original message not available"), Toast.LENGTH_SHORT)
            pendingJumpId = null
            return@LaunchedEffect
        }
        if (!loadingOlder) {
            loadingOlder = true
            try {
                val before = rows.minOfOrNull { it.ts } ?: 0
                val older = GatewayClient.getChatMessages(chat, before = before, limit = 2000)
                val merged = withContext(Dispatchers.Default) {
                    val existingIds = pagedMsgs.mapNotNullTo(HashSet(pagedMsgs.size)) { it.id }
                    val fresh = older.filter { o -> o.id == null || o.id !in existingIds }
                    if (fresh.isEmpty()) null else (pagedMsgs + fresh).sortedByDescending { it.ts }
                }
                if (merged != null) pagedMsgs = merged
                if (merged == null && older.isEmpty()) hasMoreHistory = false
            } finally {
                loadingOlder = false
            }
        }
    }
    // Jump flash-highlight fades after ~1.6s.
    LaunchedEffect(highlightId) {
        if (highlightId != null) { delay(1600); highlightId = null }
    }
    // New query → land on the newest match straight away.
    LaunchedEffect(searchQuery) {
        searchPos = 0
        if (searchOpen && searchQuery.isNotBlank()) {
            val first = rows.indices.firstOrNull { rows[it].text.contains(searchQuery.trim(), ignoreCase = true) }
            if (first != null) jumpToRow(first)
        }
    }

    // auto-translate: when mode is Auto, translate incoming messages automatically
    LaunchedEffect(rows.size, TranslateStore.mode, TranslateStore.lang) {
        if (TranslateStore.mode == "auto") {
            MessageTranslator.ensureInit(ctx)
            rows.filter { !it.fromMe && it.id != null && it.text.isNotBlank() && !TranslateStore.cache.containsKey(it.id) }
                .take(30).forEach { m ->
                    val t = MessageTranslator.translate(m.text, TranslateStore.lang)
                    if (t != null) TranslateStore.cache[m.id!!] = t
                }
        }
    }

    // v203: open at last-seen position (where he pressed back) instead of
    // always jumping to the bottom. Waits for the initial history page so
    // the target resolves against the full loaded window; runs once.
    // rows is newest-first; reverseLayout puts index 0 (newest) at the
    // bottom, so scrolling to the saved message leaves the NEWER messages
    // below it — he scrolls down to read them.
    var posRestored by remember(chat) { mutableStateOf(false) }
    LaunchedEffect(chat, rows, initialPageDone) {
        if (!initialPageDone || posRestored || rows.isEmpty()) return@LaunchedEffect
        posRestored = true
        val (savedId, savedTs) = withContext(Dispatchers.IO) { loadChatPos(ctx, chat) } ?: return@LaunchedEffect
        // 1. exact id; 2. ts fallback — newest message at-or-before the saved ts.
        var rowIdx = if (savedId.isNotEmpty()) rows.indexOfFirst { it.id == savedId } else -1
        if (rowIdx < 0 && savedTs > 0) {
            rowIdx = rows.indexOfFirst { it.ts <= savedTs }
            // Saved position older than the loaded window (deep history /
            // pruned): clamp to the nearest loaded message (the oldest).
            if (rowIdx < 0) rowIdx = rows.size - 1
        }
        if (rowIdx < 0) return@LaunchedEffect  // first open → bottom (current behavior)
        val target = rows[rowIdx]
        val dIdx = displayGroups.indexOfFirst { g -> g.any { it.id != null && it.id == target.id } }
        if (dIdx < 0) return@LaunchedEffect
        if (dIdx >= 48 && !initialWindowExpanded) {
            initialWindowExpanded = true
            delay(32L)   // let the expanded list compose before scrolling into it
        }
        val itemIdx = 1 + uploading.size + dIdx
        val total = 1 + uploading.size + displayGroups.size
        if (itemIdx in 0 until total) listState.scrollToItem(itemIdx)
    }
    // New message while the chat is open -> smoothly scroll to the latest
    // (user order; previously incoming messages never moved the list, so
    // it felt locked and the new bubble stayed hidden below). Only a
    // genuinely newer newest-message triggers it — initial load, older
    // paging and the saved-position restore never do.
    var prevNewestTs by remember(chat) { mutableStateOf(0L) }
    LaunchedEffect(rows.firstOrNull()?.id, rows.firstOrNull()?.ts) {
        val newest = rows.firstOrNull() ?: return@LaunchedEffect
        val prev = prevNewestTs
        prevNewestTs = newest.ts
        if (prev == 0L || !initialPageDone || !posRestored) return@LaunchedEffect
        if (newest.ts > prev) scrollChatToBottom()
    }

    val roundChat = AyxUiPrefs.roundActiveFor("chat")
    val chatDark = MaterialTheme.colorScheme.surface.luminance() < 0.5f
    val chatSheetCorner = AyxUiPrefs.cornerDp.intValue.dp
    val chatDensity = LocalDensity.current
    val fallbackRoundTop = WindowInsets.statusBars.asPaddingValues().calculateTopPadding() + 72.dp + (if (hasPinnedMsgs) 66.dp else 0.dp)
    val roundSheetTop = if (measuredHeaderHeightPx > 0) with(chatDensity) { measuredHeaderHeightPx.toDp() } + 2.dp else fallbackRoundTop
    val swipeExitScope = rememberCoroutineScope()
    val localBackSwipe = remember(chat) { mutableFloatStateOf(0f) }
    val backSwipeState = swipeBackProgress ?: localBackSwipe
    val screenWidthPx = LocalConfiguration.current.screenWidthDp.let { with(chatDensity) { it.dp.toPx() } }.coerceAtLeast(360f)
    Box(
        Modifier.fillMaxSize()
            .then(if (roundChat) Modifier.background(AyxUiPrefs.frameBg(chatDark)) else Modifier)
            .pointerInput(chat, selMode, searchOpen, stickerPickerOpen, recordingAudio) {
                if (!selMode && !searchOpen && !stickerPickerOpen && !recordingAudio) {
                    awaitEachGesture {
                        val down = awaitFirstDown(requireUnconsumed = false)
                        var overSlop = 0f
                        val drag = awaitHorizontalTouchSlopOrCancellation(down.id) { change, over ->
                            // Interactive RIGHT swipe (> 0) drags Chat rightward revealing live Home underneath!
                            // LEFT swipe (< 0) stays unconsumed for MessageBubble reply arrow.
                            if (over > 0f) {
                                overSlop = over
                                change.consume()
                            }
                        }
                        if (drag != null && overSlop > 0f) {
                            var accPx = (backSwipeState.floatValue * screenWidthPx + overSlop).coerceIn(0f, screenWidthPx)
                            backSwipeState.floatValue = (accPx / screenWidthPx).coerceIn(0f, 1f)
                            val finished = horizontalDrag(drag.id) { change ->
                                val amt = change.position.x - change.previousPosition.x
                                if (accPx > 0f || amt > 0f) {
                                    change.consume()
                                    accPx = (accPx + amt).coerceIn(0f, screenWidthPx)
                                    backSwipeState.floatValue = (accPx / screenWidthPx).coerceIn(0f, 1f)
                                }
                            }
                            val finalFrac = backSwipeState.floatValue
                            if (finished && finalFrac >= 0.28f) {
                                swipeExitScope.launch {
                                    androidx.compose.animation.core.animate(
                                        initialValue = finalFrac,
                                        targetValue = 1f,
                                        animationSpec = tween(170, easing = CubicBezierEasing(0.22f, 1f, 0.36f, 1f)),
                                    ) { v, _ -> backSwipeState.floatValue = v }
                                    onSwipeExitToHome()
                                }
                            } else {
                                swipeExitScope.launch {
                                    androidx.compose.animation.core.animate(
                                        initialValue = finalFrac,
                                        targetValue = 0f,
                                        animationSpec = spring(dampingRatio = 0.85f, stiffness = 420f),
                                    ) { v, _ -> backSwipeState.floatValue = v }
                                }
                            }
                        }
                    }
                }
            },
    ) {
      Box(
          Modifier
              .fillMaxSize()
              .then(
                  if (roundChat) Modifier
                      .padding(top = roundSheetTop)
                      .clip(RoundedCornerShape(topStart = chatSheetCorner, topEnd = chatSheetCorner))
                      .background(if (chatDark) AyxUiPrefs.activePalette().sheet else MaterialTheme.colorScheme.background)
                  else Modifier
              )
              .ayxEdgeBlurs(
                  topStripHeight = topClear,
                  topEnabled = !roundChat && ChatStyle.headerBackgroundBlurDp.value > 0,
                  topMaxRadius = ayxHeaderBackgroundBlurRadiusDp(),
                  topCenterFromTop = WindowInsets.statusBars.asPaddingValues()
                      .calculateTopPadding() + 35.dp,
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
        // full-bleed column; only bottom (nav bar + keyboard) is inset, top stays under the floating header
        Column(Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.ime.union(WindowInsets.navigationBars))) {
        if (searchOpen) {
            // In-chat search bar: sits under the floating glass header (topClear),
            // WhatsApp style — query + match counter + older/newer navigation.
            Row(Modifier.fillMaxWidth().padding(top = topClear, start = 4.dp, end = 4.dp, bottom = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.weight(1f)) {
                    if (TextAnimSettings.enabled.value) {
                        AnimatedOutlinedField(searchQuery, { searchQuery = it }, placeholderText = Lang.t("Search messages"),
                            singleLine = true, shape = uiShapeFor(24),
                            containerColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.55f),
                            borderColor = Color.Transparent, focusedBorderColor = Color.Transparent,
                            leadingIcon = { AyxIcon(Icons.Filled.Search, null, tint = IOS_BLUE) },
                            modifier = Modifier.fillMaxWidth())
                    } else {
                        OutlinedTextField(searchQuery, { searchQuery = it }, placeholder = { Text(Lang.t("Search messages")) },
                            leadingIcon = { AyxIcon(Icons.Filled.Search, null, tint = IOS_BLUE) }, singleLine = true, shape = uiShapeFor(24),
                            colors = OutlinedTextFieldDefaults.colors(focusedBorderColor = Color.Transparent, unfocusedBorderColor = Color.Transparent,
                                focusedContainerColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.55f), unfocusedContainerColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.55f)),
                            modifier = Modifier.fillMaxWidth())
                    }
                }
                if (searchQuery.isNotBlank()) {
                    Text(if (searchMatches.isEmpty()) "0/0" else Lang.f("%s/%s", searchPos + 1, searchMatches.size),
                        style = MaterialTheme.typography.labelMedium, modifier = Modifier.padding(horizontal = 6.dp))
                    IconButton(onClick = { if (searchPos < searchMatches.size - 1) { searchPos++; jumpToRow(searchMatches[searchPos]) } },
                        enabled = searchPos < searchMatches.size - 1) { AyxIcon(Icons.Filled.KeyboardArrowUp, "older match") }
                    IconButton(onClick = { if (searchPos > 0) { searchPos--; jumpToRow(searchMatches[searchPos]) } },
                        enabled = searchPos > 0) { AyxIcon(Icons.Filled.KeyboardArrowDown, "newer match") }
                }
                IconButton(onClick = { onSearchOpenChange(false); searchQuery = ""; searchPos = 0 }) { AyxIcon(Icons.Filled.Close, "close search") }
            }
        }
        // v203: list wrapped in a Box so the scroll-to-latest FAB and Telegram
        // floating scroll date pill can float cleanly over the list without
        // recomposing ChatDetail or message bubbles during scroll.
        Box(
            Modifier
                .weight(1f)
                .fillMaxWidth()
                .then(if (listMenuBlur.value >= 0.5f) Modifier.safeBlur(listMenuBlur) else Modifier),
        ) {
        if (rows.isEmpty() && !initialPageDone) {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                CircularProgressIndicator(color = AYX_GREEN, strokeWidth = 2.5.dp, modifier = Modifier.size(26.dp))
            }
        }
        val stickerDrawerShown = stickerPickerOpen && !composerReadOnly && !recordingAudio && !voiceStagedDraft
        val extraDrawerPad by animateDpAsState(
            targetValue = if (stickerDrawerShown) 326.dp else 0.dp,
            animationSpec = tween(200, easing = AyxMotion.EaseOutStrong),
            label = "stickerDrawerChatPad",
        )
        val extraReplyPad by animateDpAsState(
            targetValue = if (replyTo != null && !composerReadOnly) 58.dp else 0.dp,
            animationSpec = tween(160, easing = AyxMotion.EaseOutStrong),
            label = "replyBannerChatPad",
        )
        LaunchedEffect(stickerDrawerShown) {
            if (stickerDrawerShown && listState.firstVisibleItemIndex <= 3) {
                delay(40L)
                scrollChatToBottom()
            }
        }
        LazyColumn(state = listState, reverseLayout = true, modifier = Modifier.fillMaxSize().motionBlur(listState).padding(horizontal = 8.dp),
            contentPadding = PaddingValues(top = if (searchOpen || roundChat) 10.dp else topClear, bottom = 80.dp + extraDrawerPad + extraReplyPad),
            verticalArrangement = Arrangement.spacedBy(3.dp)) {
            item(key = "_pad", contentType = "spacer") { Spacer(Modifier.height(6.dp)) }
            // S4: uploading media (video/photo/audio) — AyX wavy progress ring + real thumbnail preview.
            items(uploading, key = { it.ts }, contentType = { "uploading" }) { up ->
                Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.CenterEnd) {
                    AyxMediaUploadBubble(uri = up.uri, mediaType = up.type)
                }
            }
            // STABLE keys (never the list index): index-based keys made
            // every poll insert shift all keys below it, so Compose
            // recycled the WRONG bubble compositions — text landing in
            // the wrong bubble / bubbles stacked on each other.
            // Server messages key by Baileys id (unique, survives edits);
            // optimistic ones (no id yet) by ts + text hash.
            // NO animateItem(): placement animation on every 3s poll
            // reorder made the whole list slide/jump constantly.
            itemsIndexed(
                visibleDisplayGroups,
                key = { _, g -> groupRowKey(g) },
                contentType = { _, g -> if (g.size > 1) "album" else (g.first().mediaType ?: "text") },
            ) { itemIndex, g ->
                val first = g.first()
                val olderMsg = displayGroups.getOrNull(itemIndex + 1)?.firstOrNull()
                val showDayHeader = first.ts > 0L && (olderMsg == null || telegramDayBucket(first.ts) != telegramDayBucket(olderMsg.ts))
                val motionKey = groupRowKey(g)
                val coordsHolder = remember { arrayOfNulls<androidx.compose.ui.layout.LayoutCoordinates>(1) }
                val bubble: @Composable () -> Unit = {
                    Box(Modifier.fillMaxWidth().onGloballyPositioned { coordsHolder[0] = it }) {
                        if (g.size == 1) {
                            val m = first
                            MessageBubble(m, previewCache, dpCache, onMedia, onShare, onDownload,
                                onReply = { replyTo = it }, onAvatarClick = onAvatarClick,
                                highlighted = highlightId != null && (m.id == highlightId || PinnedStore.stablePinId(m) == highlightId),
                                onQuoteTap = { onQuoteTap(it) },
                                statusForQuote = { qid -> statusById[qid] },
                                onOpenStatus = onOpenStatus,
                                onButtonOptimistic = onButtonOptimistic,
                                glarePhase = { listState.firstVisibleItemIndex * 0.35f + listState.firstVisibleItemScrollOffset * 0.004f },
                                selMode = selMode, selected = m.id != null && m.id in selIds,
                                onToggleSelect = { mm -> mm.id?.let { if (it in selIds) selIds.remove(it) else selIds.add(it); if (selIds.isEmpty()) onExitSel() } },
                                onTranslate = { onTranslateMsg(it) },
                                onLongClick = { msgHaptics.performHapticFeedback(HapticFeedbackType.LongPress); reactAnchor = coordsHolder[0]?.takeIf { c -> c.isAttached }?.boundsInWindow(); reactMsg = it },
                                onPhoneClick = { number ->
                                    try {
                                        AppNav.pendingOpenChat.value = number + "@s.whatsapp.net"
                                    } catch (e: Exception) {
                                        // Silently fail — AppNav not available
                                    }
                                })
                        } else {
                            AlbumBubble(msgs = g, previewCache = previewCache, dpCache = dpCache,
                                onMedia = onMedia,
                                highlighted = highlightId != null && g.any { it.id == highlightId || PinnedStore.stablePinId(it) == highlightId },
                                selMode = selMode,
                                isSelected = { mm -> mm.id != null && mm.id in selIds },
                                onToggleSelect = { mm -> mm.id?.let { if (it in selIds) selIds.remove(it) else selIds.add(it); if (selIds.isEmpty()) onExitSel() } },
                                onLongClick = { msgHaptics.performHapticFeedback(HapticFeedbackType.LongPress); reactAnchor = coordsHolder[0]?.takeIf { c -> c.isAttached }?.boundsInWindow(); reactMsg = it })
                        }
                    }
                }
                Column(Modifier.fillMaxWidth()) {
                    if (showDayHeader) {
                        Box(Modifier.fillMaxWidth().padding(vertical = 8.dp), contentAlignment = Alignment.Center) {
                            TelegramDatePill(label = telegramDateLabel(first.ts), floating = false)
                        }
                    }
                    // Message Motion ON → the bubble enters with the motion
                    // effect (Settings → Appearance → Message Motion) INSTEAD
                    // of the generic scroll fade-in; OFF → stock fade-in,
                    // exactly as before.
                    val isDeletingRow = g.any { it.id != null && deletingIds[it.id] == true }
                    val dustTint = if (first.fromMe) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                    AyxDeleteDustBox(deleting = isDeletingRow, tint = dustTint, fromMe = first.fromMe) {
                        if (MessageMotionSettings.enabled.value) {
                            MessageMotionItem(chatKey = chat, motionKey = motionKey, fromMe = first.fromMe, isAudio = g.size == 1 && first.mediaType == "audio", text = g.firstOrNull { it.text.isNotBlank() }?.text ?: "") { bubble() }
                        } else {
                            AyxFadeInListItem(key = motionKey, index = itemIndex) { bubble() }
                        }
                    }
                }
            }
        }
        // Telegram-style floating scroll date pill ("December 12") while scrolling up/down
        TelegramScrollDatePillOverlay(
            listState = listState,
            baseIndex = { 1 + uploading.size },
            resolveTs = { idx -> displayGroups.getOrNull(idx)?.firstOrNull()?.ts ?: 0L },
            modifier = Modifier
                .align(Alignment.TopCenter)
                .padding(top = if (searchOpen) 8.dp else topClear + 4.dp),
        )
        // v203: floating jump-to-latest arrow — visible only when scrolled up
        // past the newest messages. reverseLayout: index 0 = newest = bottom,
        // so firstVisibleItemIndex > 2 means he scrolled up; tap animates to
        // the latest message (index 0). Keyed on listState (which is
        // chat-keyed) so a chat switch never reads a stale list.
        val showJumpLatest by remember(listState) { derivedStateOf { listState.firstVisibleItemIndex > 2 } }
        androidx.compose.animation.AnimatedVisibility(
            visible = showJumpLatest,
            enter = AyxAnim.fabEnter, exit = AyxAnim.fabExit,
            modifier = Modifier.align(Alignment.BottomEnd).padding(end = 14.dp, bottom = 84.dp)
        ) {
            // FAB nahi: uski elevation/surface ka box glass circle ke
            // andar dikhta tha (user screenshot "wo box kya ha").
            // Sirf arrow icon, saaf glass circle me, koi box/shadow nahi.
            // Recorded list ke andar hai isliye slice band (recursive
            // draw = kick), tint+rim wala wahi glass material.
            Box(
                Modifier.size(40.dp)
                    .then(
                        if (AyxNaviSettings.liquidGlass.value)
                            Modifier.ayxGlass(CircleShape, headerGate = false, sliceBackdrop = false, refractionK = 0f)
                        else Modifier.clip(CircleShape)
                            .background(MaterialTheme.colorScheme.surface.copy(alpha = 0.92f))
                            .border(1.dp, MaterialTheme.colorScheme.onSurface.copy(alpha = 0.10f), CircleShape)
                    )
                    .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) {
                        jumpScope.launch { listState.animateScrollToItem(0) }
                    },
                contentAlignment = Alignment.Center,
            ) {
                AyxIcon(
                    Icons.Filled.KeyboardArrowDown, "jump to latest",
                    tint = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.size(24.dp),
                )
            }
        }
        } // end v203 list Box
        }
      }
        // Composer is a SIBLING of the blurred container (like the
        // header): inside the recording, the bottom navigation-blur
        // overlay drew OVER the type box and hid it (user video).
        // Blur stays behind it; the card itself is always sharp.
        Column(
            Modifier.align(Alignment.BottomCenter).fillMaxWidth()
                .windowInsetsPadding(WindowInsets.ime.union(WindowInsets.navigationBars)),
        ) {
        // Blocked banner type box ke upar — kahin se bhi block ho
        // (WhatsAyX ya official), gateway sync se yahan dikhta hai.
        ChatDetailBlockedAndReplyBanners(
            isBlocked = isBlocked, replyTo = replyTo, composerReadOnly = composerReadOnly,
            onUnblock = onUnblock, onClearReply = { replyTo = null },
        )
        // ===== Composer: ONE rounded floating card (Claude-style). The attachment preview lives INSIDE it and the box grows as you type =====
        BackHandler(enabled = stickerPickerOpen || recordingAudio || voiceStagedDraft) {
            if (recordingAudio || voiceStagedDraft) {
                recordingAudio = false
                voiceStagedDraft = false
                recElapsedMs = 0L
                recLevels.clear()
                voiceRecorder.cancel()
            } else {
                stickerPickerOpen = false
            }
        }
        val hasMedia = pendingMedia != null || pendingBatch.isNotEmpty()
        val hasSendPayload = input.isNotBlank() || hasMedia
        val expanded = hasMedia || input.contains('\n') || input.length > 26
        val fieldFocus = remember { FocusRequester() }
        var fieldHadFocus by remember { mutableStateOf(false) }
        var stagedPreviewIdx by remember(pendingMedia, pendingBatch.size) { mutableStateOf<Int?>(null) }
        // Only preserve focus while typing multi-line text — NEVER auto-open keyboard after staging media.
        LaunchedEffect(expanded) {
            if (fieldHadFocus && !hasMedia && !attachMenu && stagedPreviewIdx == null) {
                runCatching { fieldFocus.requestFocus() }
            }
        }
        LaunchedEffect(pendingMedia, pendingBatch.size) {
            if (pendingMedia != null || pendingBatch.isNotEmpty()) {
                fieldHadFocus = false
                chatFocusManager.clearFocus(force = true)
                keyboardController?.hide()
            }
        }
        var playPreview by remember(pendingMedia) { mutableStateOf(false) }
        val plusButton: @Composable () -> Unit = {
            Box {
                BackHandler(enabled = attachMenu) { attachMenu = false }
                IconButton(
                    onClick = {
                        fieldHadFocus = false
                        chatFocusManager.clearFocus(force = true)
                        keyboardController?.hide()
                        attachMenu = true
                    },
                    modifier = Modifier.size(44.dp).ayxLiquidGlassButton(CircleShape),
                ) { AyxIcon(Icons.Filled.Add, "add", modifier = Modifier.size(22.dp)) }
                if (attachMenu) {
                    AyxChatAttachSheet(
                        onDismiss = { attachMenu = false },
                        onCamera = { attachMenu = false; onCamera() },
                        onAttachFiles = { attachMenu = false; onAttach() },
                        onOpenScheduled = { attachMenu = false; showScheduledList = true },
                        onPickMediaBatch = { uris ->
                            attachMenu = false
                            fieldHadFocus = false
                            chatFocusManager.clearFocus(force = true)
                            keyboardController?.hide()
                            onPickChatMediaBatch(uris)
                        },
                        onFallbackSystemGallery = {
                            attachMenu = false
                            fieldHadFocus = false
                            chatFocusManager.clearFocus(force = true)
                            keyboardController?.hide()
                            onPickChatPhoto()
                        },
                    )
                }
            }
        }
        val stickerButton: @Composable () -> Unit = {
            IconButton(
                onClick = {
                    val next = !stickerPickerOpen
                    stickerPickerOpen = next
                    if (next) {
                        keyboardController?.hide()
                        chatFocusManager.clearFocus()
                    }
                },
                modifier = Modifier.size(44.dp).ayxLiquidGlassButton(CircleShape),
            ) {
                AyxIcon(
                    Icons.Filled.EmojiEmotions,
                    Lang.t("Stickers"),
                    tint = if (stickerPickerOpen) MaterialTheme.colorScheme.primary else LocalContentColor.current,
                    modifier = Modifier.size(22.dp),
                )
            }
        }
        val sendButton: @Composable () -> Unit = {
            val doSend: () -> Unit = {
                // Text Animation: fire the send-burst BEFORE the text is cleared below.
                if (TextAnimSettings.enabled.value && (input.isNotBlank() || pendingMedia != null || pendingBatch.isNotEmpty())) {
                    textAnimBus.fireSend()
                }
                if (input.isNotBlank() || pendingMedia != null || pendingBatch.isNotEmpty()) {
                    AyxSoundEffects.playSend(ctx)
                }
                if (pendingBatch.isNotEmpty()) {
                    onSendBatch(input.trim()); input = ""; replyTo = null   // whole batch + caption, one album
                } else if (pendingMedia != null) {
                    onSend(input.trim()); input = ""; replyTo = null   // caption is optional when an attachment is staged
                } else if (input.isNotBlank()) {
                    val rt = replyTo
                    if (rt?.id != null) onReplySend(input.trim(), rt.id!!, rt.text) else onSend(input.trim())
                    input = ""; replyTo = null
                }
                // v269: sending while scrolled up smoothly returns to the
                // latest message so the sent bubble is visible.
                scrollChatToBottom()
            }
            // Persistent hold-to-record Mic button when empty or appending onto a staged voice draft;
            // long-press Send schedules text messages cleanly without colliding with voice hold-to-record.
            val holdMicModifier = Modifier
                .size(46.dp)
                .pointerInput(canSend, voiceStagedDraft) {
                    awaitEachGesture {
                        awaitFirstDown(requireUnconsumed = false)
                        if (!canSend) {
                            while (true) {
                                if (awaitPointerEvent().changes.all { !it.pressed }) break
                            }
                            AyxToast.show(ctx, Lang.t("Cannot send in this chat right now"), Toast.LENGTH_SHORT)
                            return@awaitEachGesture
                        }
                        if (ContextCompat.checkSelfPermission(ctx, Manifest.permission.RECORD_AUDIO) != PackageManager.PERMISSION_GRANTED) {
                            while (true) {
                                if (awaitPointerEvent().changes.all { !it.pressed }) break
                            }
                            pendingVoiceAfterPerm = true
                            recordAudioPermLauncher.launch(Manifest.permission.RECORD_AUDIO)
                            return@awaitEachGesture
                        }
                        var stillPressed = true
                        var startedRec = false
                        val isAppend = voiceStagedDraft || voiceRecorder.hasDraft
                        val armJob = transScope.launch {
                            kotlinx.coroutines.delay(145L)
                            if (stillPressed) {
                                stickerPickerOpen = false
                                keyboardController?.hide()
                                chatFocusManager.clearFocus()
                                if (voiceRecorder.start(append = isAppend)) {
                                    startedRec = true
                                    msgHaptics.performHapticFeedback(HapticFeedbackType.LongPress)
                                    recordingAudio = true
                                    voiceStagedDraft = false
                                } else {
                                    AyxToast.show(ctx, Lang.t("Could not start microphone"), Toast.LENGTH_SHORT)
                                }
                            }
                        }
                        try {
                            while (true) {
                                val ev = awaitPointerEvent()
                                if (ev.changes.all { !it.pressed }) break
                            }
                        } finally {
                            stillPressed = false
                            armJob.cancel()
                            if (startedRec) {
                                recordingAudio = false
                                transScope.launch {
                                    val hasOk = voiceRecorder.pauseSegment()
                                    recElapsedMs = voiceRecorder.elapsedMs()
                                    if (hasOk && recElapsedMs >= 300L) {
                                        voiceStagedDraft = true
                                    } else {
                                        voiceRecorder.cancel()
                                        voiceStagedDraft = false
                                        recElapsedMs = 0L
                                        recLevels.clear()
                                        AyxToast.show(ctx, Lang.t("Recording too short"), Toast.LENGTH_SHORT)
                                    }
                                }
                            } else {
                                AyxToast.show(
                                    ctx,
                                    Lang.t(if (voiceStagedDraft) "Hold mic to add more, or tap Send" else "Hold mic to record voice note"),
                                    Toast.LENGTH_SHORT,
                                )
                            }
                        }
                    }
                }
            Box(Modifier.size(46.dp)) {
                val activeAccent = if (recordingAudio) Color(0xFFFF3B30) else MaterialTheme.colorScheme.primary
                FilledIconButton(onClick = { if (hasSendPayload && canSend) doSend() }, enabled = canSend,
                    modifier = Modifier.size(46.dp).ayxLiquidGlassButton(CircleShape, activeAccent)
                        .onGloballyPositioned { lc ->
                            textAnimBus.sendTargetWindow = lc.positionInWindow() + Offset(lc.size.width / 2f, lc.size.height / 2f)
                        },
                    colors = if (AyxNaviSettings.liquidGlass.value) IconButtonDefaults.filledIconButtonColors(
                        containerColor = Color.Transparent,
                        contentColor = Color.White,
                        disabledContainerColor = Color.Transparent,
                        disabledContentColor = Color.White.copy(alpha = 0.5f),
                    ) else IconButtonDefaults.filledIconButtonColors(
                        containerColor = if (recordingAudio) Color(0xFFFF3B30) else MaterialTheme.colorScheme.primary,
                    )) {
                    AyxIcon(
                        if (hasSendPayload) Icons.AutoMirrored.Filled.Send else Icons.Filled.Mic,
                        if (hasSendPayload) "send" else Lang.t("Hold to record voice message"),
                        modifier = Modifier.size(22.dp),
                    )
                }
                if (hasSendPayload) {
                    Box(Modifier.matchParentSize().combinedClickable(
                        interactionSource = remember { MutableInteractionSource() }, indication = null,
                        onClick = { if (canSend) doSend() },
                        onLongClick = {
                            when {
                                pendingMedia != null || pendingBatch.isNotEmpty() ->
                                    AyxToast.show(ctx, Lang.t("Send options work for text messages. Send media now, or clear it first."), Toast.LENGTH_LONG)
                                !canSend -> AyxToast.show(ctx, Lang.t("Cannot send in this chat right now"), Toast.LENGTH_SHORT)
                                else -> showSendOptions = true
                            }
                        },
                    ))
                } else {
                    Box(holdMicModifier)
                }
            }
        }
        // Composer text size: default bodyLarge is 16sp - user asked for a bigger type box (+3sp).
        val composerTextStyle = MaterialTheme.typography.bodyLarge.copy(fontSize = 19.sp)
        val textField: @Composable (Modifier) -> Unit = { mod ->
            if (TextAnimSettings.enabled.value) {
                // Text Animation field: same slot/visuals, animated typing/delete/caret inside.
                AnimatedComposerField(
                    value = input,
                    onValueChange = { input = it },
                    modifier = mod,
                    maxLines = if (expanded) 8 else 4,
                    focusRequester = fieldFocus,
                    onFocusChanged = {
                        fieldHadFocus = it.isFocused
                        if (it.isFocused) stickerPickerOpen = false
                    },
                    bus = textAnimBus,
                    textStyle = composerTextStyle,
                )
            } else {
                OutlinedTextField(input, { input = it }, placeholder = { Text(Lang.t("message"), style = composerTextStyle) }, textStyle = composerTextStyle, maxLines = if (expanded) 8 else 4,
                    colors = OutlinedTextFieldDefaults.colors(focusedBorderColor = Color.Transparent, unfocusedBorderColor = Color.Transparent,
                        focusedContainerColor = Color.Transparent, unfocusedContainerColor = Color.Transparent),
                    modifier = mod.focusRequester(fieldFocus).onFocusChanged {
                        fieldHadFocus = it.isFocused
                        if (it.isFocused) stickerPickerOpen = false
                    })
            }
        }
        // Queued banner: makes it unmistakable that these messages are NOT
        // sent yet (they will go out when the connection is back). Never
        // show a queued message as sent — that was the original bug.
        if (queuedCount > 0) {
            Row(Modifier.fillMaxWidth().padding(horizontal = 8.dp).clip(RoundedCornerShape(12.dp))
                .background(MaterialTheme.colorScheme.errorContainer).padding(horizontal = 12.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically) {
                Text(Lang.f("⏳ %s message(s) queued — will send when reconnected", queuedCount), style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onErrorContainer, modifier = Modifier.weight(1f))
                TextButton(onClick = onRetryQueued) { Text(Lang.t("Retry now")) }
            }
        }
        // v278: typing bubble above the type box, left side — shows while the
        // other side is composing. Animated 3-dot bubble; recording stays
        // header-only (it already shows "recording..." there).
        AnimatedVisibility(
            visible = presence?.state == "composing",
            enter = fadeIn(tween(180)) + expandVertically(tween(200)),
            exit = fadeOut(tween(150)) + shrinkVertically(tween(180)),
        ) {
            Row(Modifier.fillMaxWidth().padding(start = 12.dp, end = 12.dp, bottom = 2.dp)) {
                TypingDotsBubble()
            }
        }
        val inputAlpha = ChatStyle.inputBarAlphaFloat()
        if (composerReadOnly) {
            // Original WhatsApp jaisa: type box hide, neeche sirf line.
            Box(Modifier.fillMaxWidth().background(MaterialTheme.colorScheme.surface.copy(alpha = 0.92f))
                .padding(horizontal = 16.dp, vertical = 14.dp), contentAlignment = Alignment.Center) {
                Text(composerNotice, style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = TextAlign.Center)
            }
        } else Column(Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 6.dp).animateContentSize()
            // Type box bhi real glass (user order 2026-12-22, purana
            // type-box-glass-nahi rule khatm): wahi ek material jo
            // header/nav ka hai, + aur send button bhi wahi.
            // Chat type box bhi poora repo glass, refraction samet.
            .then(
                if (AyxNaviSettings.liquidGlass.value)
                    Modifier.ayxGlass(
                        RoundedCornerShape(28.dp),
                        headerGate = false,
                        refractionK = if (hasMedia || expanded) 0f else 0.45f,
                        cornerDp = 28.dp,
                    )
                else Modifier.clip(RoundedCornerShape(28.dp))
                    .background(MaterialTheme.colorScheme.surface.copy(alpha = inputAlpha))
                    .then(if (inputAlpha < 0.95f) Modifier.border(1.dp, Color.White.copy(alpha = 0.14f), RoundedCornerShape(28.dp)) else Modifier)
            )) {
            ChatDetailPendingMediaPreview(
                ctx = ctx, pendingBatch = pendingBatch, pendingMedia = pendingMedia,
                stagedPreviewIdx = stagedPreviewIdx, chatFocusManager = chatFocusManager,
                keyboardController = keyboardController, onSetStagedPreviewIdx = { stagedPreviewIdx = it },
                onClearPendingBatch = onClearPendingBatch, onRemovePendingBatchAt = onRemovePendingBatchAt,
                onClearPendingMedia = onClearPendingMedia,
            )
            ChatDetailComposerBody(
                ctx = ctx, expanded = expanded, recordingAudio = recordingAudio, voiceStagedDraft = voiceStagedDraft,
                pendingMedia = pendingMedia, viewOnce = viewOnce, recElapsedMs = recElapsedMs, recLevels = recLevels,
                voiceRecorder = voiceRecorder, transScope = transScope,
                onCancelRecording = { recordingAudio = false; voiceStagedDraft = false; recElapsedMs = 0L; recLevels.clear(); voiceRecorder.cancel() },
                onVoiceDraftStopped = { voiceStagedDraft = false },
                onVoiceDraftSent = { recElapsedMs = 0L; recLevels.clear() },
                onToggleViewOnce = onToggleViewOnce, onSendVoiceNote = onSendVoiceNote,
                scrollChatToBottom = { scrollChatToBottom() },
                plusButton = { plusButton() }, stickerButton = { stickerButton() },
                textField = { m -> textField(m) }, sendButton = { sendButton() },
            )
        }
        ChatDetailStickerDrawer(
            ctx = ctx, visible = stickerPickerOpen && !composerReadOnly && !recordingAudio && !voiceStagedDraft,
            rows = rows, globalStickerMessages = globalStickerMessages, replyToId = replyTo?.id,
            onSendStickerWebP = onSendStickerWebP, onClearReply = { replyTo = null },
            scrollChatToBottom = { scrollChatToBottom() }, onAddCustom = onAddCustomSticker,
            onPickTelegramZip = onPickTelegramZip, onClose = { stickerPickerOpen = false },
        )
        } // end floating bottom composer Column
    }
    ChatDetailSendDialogs(
        ctx = ctx, chat = chat, input = input, replyTo = replyTo, freezeLastSeenOn = freezeLastSeenOn,
        showSendOptions = showSendOptions, showAiEditor = showAiEditor,
        onClearDraft = { input = ""; replyTo = null }, onApplyAiText = { updated -> input = updated },
        onSendImOnline = onSendImOnline, onOpenAiSettings = onOpenAiSettings,
        onShowAiEditor = { showAiEditor = it }, onDismissSendOptions = { showSendOptions = false },
    )
}


/**
 * Schedule date+time picker (long-press send): date dialog, then time
 * dialog. Past times are rejected with a clear English message; when
 * the exact-alarm permission is off the user is told timing may slip
 * a little (WorkManager fallback still fires it).
 */
internal fun pickScheduleDateTime(ctx: Context, onPick: (Long) -> Unit) {
    AyxPickerRequests.pickDateTime(
        initialMillis = System.currentTimeMillis() + 5 * 60_000L,
        title = "Schedule",
        minFutureMs = 30_000L,
    ) { at ->
        if (!ScheduledSend.canExact(ctx)) {
            AyxToast.show(ctx, Lang.t("Exact alarm permission is off, so it may send a few minutes late. Allow \"Alarms & reminders\" for WhatsAyX in system settings for exact timing."), Toast.LENGTH_LONG)
        }
        onPick(at)
    }
}
