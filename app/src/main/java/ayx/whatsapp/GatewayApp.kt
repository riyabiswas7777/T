package ayx.whatsapp

import ayx.whatsapp.core.ayxPressClick
import android.Manifest
import ayx.whatsapp.ui.ayxGlassAlpha
import ayx.whatsapp.ui.safeBlur
import android.content.Context
import androidx.compose.ui.zIndex
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.provider.MediaStore
import android.provider.Settings
import android.widget.Toast
import java.io.File
import android.app.KeyguardManager
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.key
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.togetherWith
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.animation.core.Animatable
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.flow.first
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.ui.graphics.graphicsLayer
import kotlin.math.roundToInt
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Group
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Search
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.material.icons.filled.Edit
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
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.foundation.BorderStroke
import androidx.core.content.ContextCompat
import androidx.core.content.FileProvider
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext



@OptIn(ExperimentalMaterial3Api::class, ExperimentalFoundationApi::class)
@Composable
fun GatewayApp(updateBlur: Boolean = false, promptPermissions: Boolean = true, introVisible: Boolean = false) {
    val scope = rememberCoroutineScope()
    val ctx = LocalContext.current

    val myJidPrefs = remember { ctx.getSharedPreferences("ayx_session_meta", Context.MODE_PRIVATE) }
    val blkPrefs = remember { ctx.getSharedPreferences("wagw", Context.MODE_PRIVATE) }
    val st = remember {
        GatewayAppState(
            initMyJid = myJidPrefs.getString("my_jid_" + AccountStore.activeId(), null),
            initProfileName = myJidPrefs.getString("profile_name_" + AccountStore.activeId(), "") ?: "",
            initProfileAbout = myJidPrefs.getString("profile_note_" + AccountStore.activeId(), "") ?: "",
            initBlockedJids = blkPrefs.getStringSet("blocked", emptySet())!!.toSet(),
        )
    }
    st.ctx = ctx
    st.scope = scope
    st.myJidPrefs = myJidPrefs
    st.blkPrefs = blkPrefs
    st.introVisible = introVisible
    st.updateBlur = updateBlur
    val homeBackdrop = rememberAyxChromeBackdropState()
    val settingsSubBackdrop = rememberAyxChromeBackdropState()
    val chatBackdrop = rememberAyxChromeBackdropState()
    st.homeBackdrop = homeBackdrop
    st.settingsSubBackdrop = settingsSubBackdrop
    st.chatBackdrop = chatBackdrop
    val settingsPageState = androidx.compose.runtime.saveable.rememberSaveableStateHolder()
    st.settingsPageState = settingsPageState
    val dpCache = remember(ChatPhotos.generation) { mutableStateMapOf<String, ImageBitmap?>() }
    st.dpCache = dpCache
    val chatSelModeState = remember(st.openChat) { mutableStateOf(false) }
    val chatSelIds = remember(st.openChat) { mutableStateListOf<String>() }
    val selActionsState = remember(st.openChat) { mutableStateOf<SelActions?>(null) }
    val chatSearchOpenState = remember(st.openChat) { mutableStateOf(false) }
    st.chatSelModeState = chatSelModeState
    st.chatSelIds = chatSelIds
    st.selActionsState = selActionsState
    st.chatSearchOpenState = chatSearchOpenState
    with(st) {
    // v149: a paired session exists in the private auth dir (creds.me).
    // While true, an unregistered gateway status means "still restoring",
    // never "show the QR screen".
    // v198: read once synchronously at startup (creds.json is tiny) so a
    // fresh boot with restored creds goes straight to Restoring instead
    // of flashing "Generating QR…" until the first poll returns.
    // Allow a short startup grace period before offering a gateway restart.
    // v304: the session is "active" for UI purposes when the gateway says
    // registered, OR a local pairing exists and the gateway has NOT
    // declared it dead, OR cached content exists and the gateway has NOT
    // declared it dead. The old code gated the header / FAB / nav on
    // status.registered alone, so a restart showed "Link device" /
    // "Connecting…" and hid the FAB/nav until the first poll — even
    // though the cached chats were already on screen. needRelogin is
    // the only hard "dead" signal. isSessionActiveNow() reads the LIVE
    // state (for the poll loop, where a plain val would be a stale
    // closure); isSessionActive is the composition snapshot of it.
    val isSessionActive = isSessionActiveNow()
    // v297: seed from the disk cache (loaded on a background thread in
    // onCreate) so the first frame already shows chats — no reload on
    // every launch. The effect below applies the cache when it lands
    // (it usually lands ~100ms after the first composition) and never
    // overwrites live poll data (ayxPollLoaded guard).
    // FULL CHAT LIST (BUG FIX): the chat list was built ONLY from messages,
    // so chats with no recent messages never appeared. The gateway now
    // returns every chat Baileys knows via /chats — merged with messages
    // in ChatList, never a replacement for it.
    LaunchedEffect(ayxChatsCacheReady.value) {
        if (ayxChatsCacheReady.value && !ayxPollLoaded) {
            messages = ayxCachedMessages.value
            chats = ayxCachedChats.value
        }
    }

    // v204: website pairing portal — when true the link screen shows
    // WebsitePairScreen instead of the default in-app QR (opt-in only;
    // the website never auto-opens).
    // U2: message multi-select state lives HERE (not inside ChatDetail) so the
    // floating glass header can render selection mode itself (3-dot menu is
    // replaced by delete + select-all). Keyed by openChat: switching chats resets.
    // In-chat message search: hoisted so the glass header's 3-dot "Search"
    // item can open the search bar that lives inside ChatDetail.
    // Unread badge: jid -> wall-clock ms when that chat was marked read.
    // The badge clears the moment a chat is opened (see markChatRead), so
    // going back home never shows a stale count — but a message arriving
    // AFTER the mark-read still shows (its ts > the cleared timestamp).
    // Opening a chat marks it read (covers every open path: tap, locked-chat
    // unlock, new-chat, deep-link). Closing also re-marks (onBack) for
    // messages that arrived while inside the chat.
    LaunchedEffect(openChat) { openChat?.let { markChatRead(it) } }
    // v178/v179: home sync-state refresh. Fires when Home becomes the
    // visible screen: cold start onto Home, back from a chat, back from
    // Settings / new-chat / profile. It does NOT fire on Chats<->Status
    // tab swipes (screen/openChat unchanged) and never touches the
    // session — only the sync-state prefs + one pinned /profile post.
    // v182 (user): app-open send — the FIRST composition in the process
    // attempts the send whatever screen opens first (Home, chat detail,
    // or Status); after that, every return to Home attempts it again.
    // v184 (user): chat-open send — opening a chat (openChat non-null)
    // attempts the send too, after the chat's data loads. The live /me
    // read inside collect() supplies the linked number when the gateway
    // is up; otherwise the saved fallback + retry-on-next-open applies
    // (no separate data-loaded callback exists to hook — loadChatWp is
    // wallpaper-only, and the effect attempt plus retry is the faithful
    // form). Old login vs new login does not matter: the only gate is
    // token presence below.
    // No throttle: every qualifying open sends.
    // It refreshes the saved state; if the gateway is offline the fresh
    // read comes back empty, so the last SAVED state is sent instead
    // (retry from storage, not from a live gateway that isn't there).
    // If nothing was ever saved, stay silent — the next qualifying open
    // retries. No button or screen is added. The existing onResume
    // heartbeat remains the connected-path backstop.
    // v179 scope note: the three helpers below are MainActivity members
    // (internal since v179); GatewayApp is a top-level composable, so
    // the hosting activity is resolved here with a safe cast — a
    // non-MainActivity host simply skips the effect.
    // v202: unified swipeable chat media viewer (replaces viewImg/viewVideoUrl):
    // the chat's full photo+video list, oldest-first, + the tapped index.
    // S4: media uploads in progress — shown with progress in the chat.

    // v202: open the swipeable media viewer on message m — the list is EVERY
    // photo+video message of this chat (sent + received, oldest first); the
    // pager starts on the tapped message. Per-page loading (full-res with
    // thumb fallback) happens inside the viewer; undownloaded items show
    // their thumbnail/loading UI instead of a toast.

    // file picker for sending media
    // Multi-select batch (attach → Photos & Videos / Videos): staged,
    // previewed and sent together as ONE album (shared albumId, see
    // GatewayClient.sendMedia). A batch never follows you into another chat.
    // an attachment staged in one chat must NEVER follow you into another chat → drop it whenever the open chat changes
    LaunchedEffect(openChat) { pendingMedia = null; sendViewOnce = false; pendingBatch = emptyList() }
    // Group/Community tab ON/OFF (Appearance) se page index badalta hai:
    // Home, [Group], [Community], Status, Settings.
    val navTabs = AyxNaviSettings.tabs()
        st.navTabs = navTabs
    val statusPageIdx = navTabs.indexOf("status").coerceAtLeast(0)
        st.statusPageIdx = statusPageIdx
    val settingsPageIdx = navTabs.indexOf("settings").coerceAtLeast(0)
        st.settingsPageIdx = settingsPageIdx
    // Continuous pager position for the floating Navi. ChatsWithStatus
    // writes currentPage + offsetFraction here; the Navi reads it only in
    // layout/draw phase, so swipe tracking does not recompose the app.
    // Settings is "approaching" once the pager crosses halfway to page 2 (or
    // the tab was tapped). Navi + FAB hide from THIS signal, not the settled
    // page — the settled page only flips after the swipe lands, which left
    // the navigation bar sitting on the Settings page (user screenshot).
    // derivedStateOf: recomposes only on the threshold crossing, never per
    // swipe frame.
    // Visual truth is the continuous pager position, never the
    // committed page: chatsPage stays 2 until settle, which kept the
    // Settings header/Navi state locked on while the user was already
    // swiping back to Status (the recorded delay). Crossing halfway in
    // either direction flips this immediately; derivedStateOf still
    // recomposes only on the crossing, never per swipe frame.
    val settingsApproaching by remember(settingsPageIdx) {
        derivedStateOf {
            AyxNaviSettings.naviStyle.value == "new" &&
                homePagerPosition.floatValue >= settingsPageIdx - 0.5f
        }
    }
        st.settingsApproaching = settingsApproaching
    val activeNaviStyle = AyxNaviSettings.naviStyle.value
        st.activeNaviStyle = activeNaviStyle
    LaunchedEffect(activeNaviStyle, settingsPageIdx) {
        if (chatsPage > settingsPageIdx) chatsPage = settingsPageIdx
    }
    LaunchedEffect(chatsPage, settingsPageIdx) {
        if (chatsPage < settingsPageIdx) preSettingsTab = chatsPage
    }
    // Offscreen Status page composes only after history sync settles (or the
    // user actually opens Status). The old code flipped this 550ms after the
    // intro, composing the whole Status page during the sync burst.
    // Home header/Navi blur NEVER switches off for a chat. The old
    // keep-alive flag was set from LaunchedEffect, so on the very frame
    // openChat flipped it was still false: hdrBackdrop went null and
    // ayxEdgeBlurs hit its !needRecord early-return, disposing the
    // backdrop (clear()) and shifting the remember slots. Next frame
    // the flag landed, fresh empty layers re-recorded — header pill +
    // Navi blur gayab, fir wapas (user video). Same on Back after the
    // settled chat had torn the capture down. Now the Home chrome
    // stays composed with its backdrop bound the whole time; the chat
    // overlay (opaque, zIndex 25) simply covers/reveals it during the
    // slide, so header + navigation bar are visible every frame until
    // covered and the instant Back uncovers them. No flicker.
    // Home backdrop capture frozen while a chat is open / sliding:
    // Home is static behind the chat, re-recording it full-screen
    // every frame alongside the chat's own capture was the jank.
    // freezeCapture derives synchronously from openChat at the call
    // site (frozen from the first open frame); this flag only extends
    // the freeze through the Back slide.
    // Home + Status scroll states live HERE (app level) so positions persist across chat/settings navigation
    // and feed scroll-reactive header / navi pill compacting & motion blur.
    val tailSnapshot by remember { derivedStateOf { chatTailMsgs.toMap() } }
    val homeRows = rememberHomeRows(messages, chats, tailSnapshot)
        st.homeRows = homeRows
    // v290: opening a status from a status-reply preview (Feature 2) jumps
    // to THAT status id, not the sender's first unseen. Cleared on close.
    // v290 (Feature 4): account switcher — long-press the profile icon
    // (header, left) to switch accounts or add a second WhatsApp account.
    // Multi-account switcher removed (single-account mode)
    // v304: seed myJid from disk so the header avatar shows on the FIRST
    // frame, not after the first /me round-trip. Persisted per account
    // (key "my_jid_<accountId>") so an account switch never shows the
    // other account's avatar; switchAccount re-seeds from the new
    // account's key below. Persisted on every live arrival (getMe and
    // status.me) — a live value always corrects a stale seed.
    // Asal DP hai ya nahi (gateway /me hasDp) — Remove DP button
    // sirf tab, removed DP par button dikh raha tha (2026-12-22).
    // v149: the gateway now reports registered from creds.me at auth load —
    // possibly BEFORE the socket is open and /me can answer — so fetch myJid
    // when the connection actually opens, not on the registered flip alone.
    // v304: status.me is the same identity from the poll — when it arrives
    // (or changes, e.g. after a switch), it corrects a stale seed and
    // persists it. Only a non-blank, different value writes.
    LaunchedEffect(status.me) {
        val m = status.me?.trim()?.substringBefore(":").orEmpty()
        if (m.isNotBlank() && m != myJid) { myJid = m; persistMyJid(m) }
    }
    // v290 (Feature 5): save ONLY the logged-in account's phone number
    // (LID-decoded by the gateway). Runs for the current account on every
    // login/open and for a newly added account after it pairs. The number
    // is the only profile detail ever saved — no name/photo/about.
    // AccountStore.setNumber dedupes, so re-running is harmless.
    // reveal hidden statuses (keyguard-gated, like hidden chats)
    // open a locked status only after device unlock
    // S5: status upload in progress — shows a progress overlay.
    // v194: real camera for status — system camera intents only, no CameraX,
    // no CAMERA permission (the camera app owns capture). Photo goes through
    // a FileProvider Uri in cache/shared (already declared in the manifest);
    // video comes back as the camera app's own content Uri. Both land in
    // pendingStatus, the exact same entry point the gallery picker uses, so
    // photo -> photo editor and video -> video editor are unchanged.
    // v209: ayxCameraTarget removed — system default camera is used now.
    // v207: old system-intent camera launchers removed — in-app CameraX camera is used now.
    // v208: launchStatusCamera() removed — FAB sets ayxCameraTarget="status" directly.
    // Attach picker bhi multi: kitni bhi file/image/video ek sath
    // (2026-12-19 user order — 10 wala cap kahin nahi).

    // Google photo picker wapas (user order) — maxItems system limit ke
    // andar hi rakho: PickMultipleVisualMedia(999) limit se zyada tha,
    // 19 Dec crash hua tha. Unlimited ke liye folder wala rasta alag hai.
    val googlePickLimit = remember {
        if (android.os.Build.VERSION.SDK_INT >= 33)
            runCatching { MediaStore.getPickImagesMaxLimit() }.getOrDefault(50).coerceIn(2, 100)
        else 50
    }
        st.googlePickLimit = googlePickLimit
        st.rememberAndBindGatewayLaunchers()
    LaunchedEffect(Unit) { loadWallpaper() }
    // v207: old chat TakePicture launcher removed — in-app CameraX camera is used now.
    // v209: System DEFAULT camera (user order) — with runtime CAMERA permission fix.
    // The Permission Denial crash happened because we launched the intent without
    // the CAMERA permission granted. Now we request it first, then launch.
    // v212: Status camera REMOVED per user order — gallery only for status.
    // System camera for CHAT (photo; user switches to video inside the camera app)
    // v282: system camera for STATUS (user order 2026-11-15 — camera icon in
    // the status picker). System DEFAULT camera only — CAMERA RULE stands:
    // no in-app camera. The photo goes straight to the StatusEditor.
    // System camera for STATUS (photo; user switches to video inside the camera app)

    // Load cached contacts immediately on startup and preload silently if permission granted.
    LaunchedEffect(Unit) {
        val cached = withContext(Dispatchers.IO) { loadContactsCache(ctx) }
        if (cached.isNotEmpty() && deviceContacts.isEmpty()) deviceContacts = cached
        if (ContextCompat.checkSelfPermission(ctx, Manifest.permission.READ_CONTACTS) == PackageManager.PERMISSION_GRANTED) {
            val all = withContext(Dispatchers.IO) { loadDeviceContacts(ctx) }
            if (all.isNotEmpty()) {
                ContactStore.putAllDevice(all.map { it.number to it.name })
                if (deviceContacts.isEmpty()) deviceContacts = all
                withContext(Dispatchers.IO) { saveContactsCache(ctx, all) }
            }
        }
    }
    // v252: notification permission restored — the manifest entry came back
    // in v234 but the runtime request was removed in v199 and never
    // restored, so on Android 13+ the system denied POST_NOTIFICATIONS by
    // default and every notification was silently dropped ("notification
    // dead"). Asked once at startup (see LaunchedEffect below), same
    // pattern as contacts/camera.

    // Admin panel statuses + notification-only announcements (never added to WhatsApp ChatList)
    val ayxStatusesVer = AyxSync.statusesVersion.value
    val ayxAnnVer = AyxSync.announcementsVersion.value
        st.ayxAnnVer = ayxAnnVer
    val ayxMsgVer = AyxSync.messagesVersion.value
        st.ayxMsgVer = ayxMsgVer
    // File read + JSON parse off the main thread (was in composition).
    val adminStatuses by produceState(emptyList<GatewayClient.StatusItem>(), ayxStatusesVer) {
        value = withContext(Dispatchers.IO) { AyxSync.cachedStatusItems(ctx) }
    }
    val allStatuses = remember(adminStatuses, statuses) { adminStatuses + statuses }
        st.allStatuses = allStatuses
    val ayxSnippet: String = "" // AyX messages now appear in ChatList directly as normal chat rows
        st.ayxSnippet = ayxSnippet


    // v278: presence for the CHAT LIST rows (1:1 chats only) — a slow rotation
    // poll, one JID per 1.5 s, so each row can show online / last seen next
    // to the name without hammering the gateway. Hoisted here (not in the
    // list) so it survives chat open/close — rows fill in as data arrives.
    // Saved last seen for everyone, loaded once at start (gateway keeps it
    // on disk) — rows show it instantly after restart/update, the slow
    // rotation poll below only refreshes it. Retries briefly because the
    // gateway may still be booting on a cold start.
    LaunchedEffect(Unit) {
        repeat(10) {
            val saved = runCatching { GatewayClient.getPresences() }.getOrDefault(emptyMap())
            if (saved.isNotEmpty()) {
                for ((jid, pr) in saved) if (listPresence[jid] == null) listPresence[jid] = pr
                return@LaunchedEffect
            }
            delay(1500)
        }
    }
    // Auto-flush "Send when online" queued messages the moment a target contact is observed online.
    val onlineSnapshot = listPresence.entries.filter { it.value.online }.map { it.key }.toSet()
    val pendingOnlineVer = PendingOnlineSendStore.version.intValue
    LaunchedEffect(onlineSnapshot, pendingOnlineVer) {
        if (onlineSnapshot.isEmpty()) return@LaunchedEffect
        val ready = withContext(Dispatchers.IO) { PendingOnlineSendStore.popMatching(ctx, onlineSnapshot) }
        for (item in ready) {
            scope.launch(Dispatchers.IO) {
                runCatching {
                    ensureActiveGateway(ctx.applicationContext)
                    GatewayClient.sendTextReliable(item.jid, item.text, quotedId = item.quotedId.ifBlank { null })
                    withContext(Dispatchers.Main) { notify(Lang.t("Sent queued message (contact came online)")) }
                }
            }
        }
    }
    LaunchedEffect(Unit) {
        PinnedStore.init(ctx)
        ChatFlags.prefs = blkPrefs
        ChatFlags.reveal = false
        StatusFlags.reveal = false
        blkPrefs.getStringSet("hidden", emptySet())!!.forEach { ChatFlags.hidden[it] = true }
        blkPrefs.getStringSet("locked", emptySet())!!.forEach { ChatFlags.locked[it] = true }
        ChatFlags.loadMutes()
    }
    LaunchedEffect(openChat) { loadChatWp(openChat); NodeService.currentOpenChat = openChat; openChat?.let { NotificationHelper.cancel(ctx, it, AccountStore.activeId()) } }
    LaunchedEffect(openChat) {
        chatPresence = null
        val c = openChat
        if (c != null && !c.endsWith("@g.us") && c != "status@broadcast" && c != AyxSync.AYX_ADMIN_SENDER) {
            delay(120L)   // fast initial presence check on open
            while (openChat == c) {
                val next = GatewayClient.getPresence(c)
                chatPresence = next
                listPresence[c] = next
                PartnerTrackerStore.onPresenceSample(ctx, c, next)
                maybeFirePresenceToast(c, next)
                delay(1200)
            }
        }
    }
    // Fast bulk presence sync: keeps Home & recent 1:1 chats live via one lightweight
    // GET /presences?sub=... call (2.5s on Home, 5s while inside a chat — never stops!).
    LaunchedEffect(Unit) {
        while (true) {
            while (ayxBootQuiet()) delay(700L)
            val targets = messages.groupBy { it.chat }
                .filterKeys { it.endsWith("@s.whatsapp.net") }
                .mapValues { (_, ms) -> ms.maxOf { it.ts } }
                .entries.sortedByDescending { it.value }.take(25).map { it.key }
            runCatching {
                val map = GatewayClient.getPresences(targets)
                for ((jid, next) in map) {
                    listPresence[jid] = next
                    PartnerTrackerStore.onPresenceSample(ctx, jid, next)
                    maybeFirePresenceToast(jid, next)
                }
            }
            delay(if (openChat == null) 2500L else 5000L)
        }
    }
    // v291 (FIX 2): IN-PROCESS account switch — the user never ordered
    // the app to stop (2026-11-17 00:54 IST), so switching/adding an
    // account must NEVER kill or restart the app process. Both gateways
    // are already live (account 1 :8765 main process, account 2 :8766
    // :gateway2), so switching just re-points GatewayClient at the other
    // gateway and resets every active-account UI state; the continuous
    // poll loops refill chats/messages/statuses/settings from the new
    // gateway within ~1 s, and the QR screen appears by itself when the
    // new account is not paired yet. No Toast, no overlay, no restart —
    // the app never vanishes to the home screen.
    // v291: a tapped notification for the OTHER account switches to it
    // in-process first. The pending chat is NOT consumed until the switch
    // has landed (the chat effect below returns early while a switch is
    // pending), so it can never open on the wrong account.
        st.GatewayAppEffects(promptPermissions = promptPermissions)
        LaunchedEffect(Unit) { st.runGatewayAppSyncLoop() }
    val inSettingsTab = screen == "settings" || (screen == "chats" && AyxNaviSettings.naviStyle.value == "new" && chatsPage == settingsPageIdx)
    val homeTitle = when {
        screen == "ayxupdates" -> "AyX Announcements"
        !isSessionActive && !status.hasQr && !status.needRelogin -> "Connecting…"
        !isSessionActive -> "Link device"
        inSettingsTab -> if (screen == "settings" && settingsPage != "home") settingsTitle(settingsPage) else "Settings"
        screen == "newchat" -> "New chat"
        screen == "profile" -> "Profile"
        else -> APP_NAME
    }
    val activeOverlayChat = openChat?.takeIf { it == AyxSync.AYX_ADMIN_SENDER || isSessionActive }
        st.inSettingsTab = inSettingsTab
        st.homeTitle = homeTitle
        st.activeOverlayChat = activeOverlayChat
        st.GatewayAppOverlays()

    val isStatusFabPage by remember(statusPageIdx) {
        derivedStateOf { homePagerPosition.floatValue.roundToInt() == statusPageIdx }
    }
        st.isStatusFabPage = isStatusFabPage
    val activeScrollBusy by remember(statusPageIdx) {
        derivedStateOf {
            isSessionActive && openChat == null && screen == "chats" &&
                AyxNaviSettings.scrollMotion.value && !LookFeelStore.disableAnimations.value &&
                ((!isStatusFabPage && homeChatListState.isScrollInProgress) ||
                 (isStatusFabPage && homeStatusListState.isScrollInProgress))
        }
    }
        st.activeScrollBusy = activeScrollBusy
    val scrollCompactState = animateFloatAsState(
        targetValue = if (activeScrollBusy) 1f else 0f,
        animationSpec = spring(dampingRatio = Spring.DampingRatioNoBouncy, stiffness = Spring.StiffnessMedium),
        label = "homeChromeCompact",
    )
        st.scrollCompactState = scrollCompactState

    LaunchedEffect(isStatusFabPage, screen, openChat, activeScrollBusy) {
        if (!isStatusFabPage || screen != "chats" || openChat != null || activeScrollBusy) {
            statusFabMenuOpen = false
        }
    }
    val fabBackdrop = if (!introVisible && isSessionActive && screen == "chats") homeBackdrop else null
        st.fabBackdrop = fabBackdrop
    val homeContextBlur by animateDpAsState(
        targetValue = if (IosSelectionSettings.homeContextMenuCount.intValue > 0 && IosSelectionSettings.enabled.value) 14.dp else 0.dp,
        animationSpec = tween(170, easing = CubicBezierEasing(0.2f, 0f, 0f, 1f)),
        label = "homeContextBlur",
    )
    Scaffold(
        modifier = Modifier
            .graphicsLayer {
                val chatP = if (activeOverlayChat != null && chatSwipeBack.floatValue > 0.001f) 1f - chatSwipeBack.floatValue else 0f
                val stP = if (storyView != null && statusSwipeBack.floatValue > 0.001f) 1f - statusSwipeBack.floatValue else 0f
                val parallax = maxOf(chatP, stP)
                translationX = -parallax * size.width * 0.28f
            }
            .then(if (homeContextBlur.value >= 0.5f) Modifier.safeBlur(homeContextBlur) else Modifier),
        floatingActionButton = {},
        bottomBar = {},   // Home/Status nav + AyX-paired FAB are rendered together at bottom (see below)
        topBar = {
            // v307 (ROOT CAUSE of the "separated header" the user kept
            // reporting): the v8.30 bar's ONLY container was this sheet,
            // filled with the PAGE BACKGROUND colour at a reduced alpha —
            // ayxGlassAlpha(0.80) = 0.50 with his persisted Blur setting,
            // and StyledSurface's glassmorphism branch (his persisted
            // UiStyle) multiplies the face alpha by 0.55 again → ~0.27 of
            // a colour IDENTICAL to the page behind it. On his black
            // theme the sheet is therefore invisible at rest: what
            // remains visible is exactly his screenshots — a bare avatar,
            // a bare centred title, and the actions row's OWN 0.06 pill.
            // v303/v306 "restored" this same fill faithfully, which is
            // why the revert changed nothing on his device; the v304
            // cluster was never the cause. The fix keeps the v8.30
            // geometry (full width, bottom 26dp corners, -4dp offset,
            // TopAppBar content untouched) and renders the sheet through
            // a plain Surface with FIXED parameters — no persisted
            // UiStyle, blur setting or theme can make the pill invisible
            // again.
            //
            // v307 STYLE (user order 2026-11-19, from the exteraGram
            // BlurBGMessage plugin he sent; spec extracted from its
            // dex): frosted glass on THIS PILL ONLY (not chat bubbles,
            // not the locked in-chat header) = theme tint at ~50% over
            // the backdrop + a 1dp white ~28% (0x48) iOS-style outline.
            // Applied here as: surfaceContainer tint at alpha 0.50, the
            // app glass branch's diagonal sheen (white 0.14 → clear →
            // white 0.03), and a 1dp Color.White @ 0.28 border, in both
            // light and dark themes. HONEST LIMIT: the app has NO true
            // backdrop-blur sampler (StyledSurface's glass is alpha +
            // sheen; BlurHelper blurs a caller-provided background
            // layer, and a Scaffold topBar has none) — so the live list
            // behind the pill is tinted, not blur-sampled. A real
            // backdrop blur needs a new dependency (e.g. Haze); flagged
            // in the v307 report, not silently faked.
            // Settings header transition: ONE continuous pager-driven
            // progress is the visual source of truth (Home=0, Status=1,
            // Settings=2). The old boolean + separate timed
            // AnimatedContents waited for settle, so the Settings title
            // and back icon lingered after Status content had returned
            // (recorded delay). Now avatar/back, titles and actions all
            // read the same progress in graphicsLayer lambdas: finger
            // tracking, immediate reverse, no second animation chasing
            // the pager. Committed page state remains for logic only.
            val headerInSettings = inSettingsTab || settingsApproaching
            val headerTitle = if (headerInSettings) {
                if (screen == "settings" && settingsPage != "home") settingsTitle(settingsPage) else "Settings"
            } else homeTitle
            // Stable title layers: never a mutable shared value that
            // could make both transition layers read "Settings".
            val homeTitleText = when {
                screen == "ayxupdates" -> "AyX Announcements"
                !isSessionActive && !status.hasQr && !status.needRelogin -> "Connecting…"
                !isSessionActive -> "Link device"
                screen == "newchat" -> "New chat"
                screen == "profile" -> "Profile"
                else -> APP_NAME
            }
            val settingsTitleText =
                if (screen == "settings" && settingsPage != "home") settingsTitle(settingsPage)
                else "Settings"
            val pagerSettingsMode =
                screen == "chats" && AyxNaviSettings.naviStyle.value == "new"
            // Non-pager Settings (Classic / nested pages) animates the
            // same progress value; the pager path never touches it.
            val settingsAnim = remember {
                Animatable(if (screen == "settings") 1f else 0f)
            }
            // DP-in-header bug (video 2026-12-17): reopening the app
            // straight into Settings > General snapped progress to the
            // stale pager position (0), so the avatar layer faded in
            // next to the back button for the 200ms animation. Only a
            // real chats -> settings entry starts from the pager; a
            // restored/already-settings entry is settled at 1.
            var prevHeaderScreen by remember { mutableStateOf<String?>(null) }
            LaunchedEffect(screen, AyxNaviSettings.naviStyle.value) {
                val fromScreen = prevHeaderScreen
                prevHeaderScreen = screen
                when (screen) {
                    "settings" -> {
                        if (fromScreen == null || fromScreen == "settings") {
                            settingsAnim.snapTo(1f)
                        } else {
                            // Start from wherever the pager actually is, then
                            // finish together with the screen transition.
                            settingsAnim.snapTo(
                                (homePagerPosition.floatValue - (settingsPageIdx - 1)).coerceIn(0f, 1f),
                            )
                        }
                        settingsAnim.animateTo(
                            1f,
                            tween(200, easing = CubicBezierEasing(0.22f, 1f, 0.36f, 1f)),
                        )
                    }
                    // Pager position is the truth in New style; Classic
                    // has no Settings page, so animate the progress back.
                    "chats" -> if (AyxNaviSettings.naviStyle.value != "new") {
                        settingsAnim.animateTo(
                            0f,
                            tween(200, easing = CubicBezierEasing(0.22f, 1f, 0.36f, 1f)),
                        )
                    }
                    else -> settingsAnim.animateTo(
                        0f,
                        tween(200, easing = CubicBezierEasing(0.22f, 1f, 0.36f, 1f)),
                    )
                }
            }
            // Committed Settings (sub-page, ya pager page 2 settled)
            // par progress hamesha 1: pager remount par position
            // stale/0 report ho sakti hai, aur sirf usi par bharosa
            // karne se General se back aane par avatar (DP) layer
            // back button ke paas wapas aa jata tha — pichla fix
            // sirf screen=="settings" entry snap karta tha, chats
            // pager par return wala path miss tha. Swipe ke time
            // (homePagerScrolling) finger tracking as-is rehta hai.
            val committedSettings = screen == "settings" ||
                (screen == "chats" && chatsPage == settingsPageIdx && !homePagerScrolling)
            val settingsProgress: () -> Float = {
                when {
                    committedSettings -> 1f
                    pagerSettingsMode ->
                        (homePagerPosition.floatValue - (settingsPageIdx - 1)).coerceIn(0f, 1f)
                    else -> settingsAnim.value
                }
            }
            // Lightweight reversible easing on the pager timeline itself
            // (smoothstep): no time-based lag, reverse is exact.
            fun easedSettingsProgress(): Float {
                val p = settingsProgress().coerceIn(0f, 1f)
                return p * p * (3f - 2f * p)
            }
            val otherBackScreen =
                screen == "newchat" || screen == "profile" || screen == "ayxupdates"
            // Click/semantics dominance flips once at halfway; the
            // visuals themselves stay continuous.
            val settingsDominant by remember(screen, AyxNaviSettings.naviStyle.value, committedSettings) {
                derivedStateOf { settingsProgress() >= 0.5f }
            }
            // Header layers: at rest only the visible layer is composed.
            // Both title/avatar/action layers used to stay in the tree at
            // alpha 0 forever, so every header frame recorded two glass
            // layers + two texts — the visible "text lag" while swiping
            // Home <-> Settings. During the swipe both still crossfade.
            val headerHomeLayerVisible by remember(screen, AyxNaviSettings.naviStyle.value, committedSettings) {
                derivedStateOf { settingsProgress() < 0.999f }
            }
            val headerSettingsLayerVisible by remember(screen, AyxNaviSettings.naviStyle.value, committedSettings) {
                derivedStateOf { settingsProgress() > 0.001f }
            }
            // Leading slot layers follow the same rule: at rest in
            // Settings the avatar is not composed at all (no DP ghost
            // next to back, no extra glass layer per frame); at rest
            // on Home the back circle is not composed.
            val headerAvatarVisible by remember(screen, AyxNaviSettings.naviStyle.value, committedSettings) {
                derivedStateOf { settingsProgress() < 0.999f }
            }
            val headerBackVisible by remember(screen, AyxNaviSettings.naviStyle.value, committedSettings) {
                derivedStateOf { settingsProgress() > 0.001f }
            }
            val headerCompactActive by remember {
                derivedStateOf {
                    screen == "chats" && chatsPage < settingsPageIdx && scrollCompactState.value > 0.001f
                }
            }
            Box(
                // No permanent graphicsLayer at rest: it could cache the
                // header's first sharp/empty backdrop draw, unlike the
                // chat header overlay. Compact animation is unchanged
                // while scrolling; the layer is dropped when settled.
                if (headerCompactActive) {
                    Modifier.graphicsLayer {
                        val p = scrollCompactState.value
                        val hs = 1f - p * 0.045f
                        scaleX = hs
                        scaleY = hs
                        translationY = -p * 3f
                    }
                } else Modifier,
            ) {
            if (!isSessionActive) {
                // Link device / Connecting: bada pill header nahi —
                // saaf chhota header, bas title. Simple original style.
                Row(
                    Modifier.fillMaxWidth()
                        .windowInsetsPadding(WindowInsets.statusBars)
                        .padding(horizontal = 20.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        homeTitleText,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onBackground,
                        maxLines = 1,
                    )
                }
            } else if (AyxHeaderSettings.floating.value) {
                // v310: floating glass header — avatar | title pill | search + settings.
                // Settings pages share the Home header exactly: same
                // glass pill/circles sampled from the same backdrop
                // capture (settings content records into homeBackdrop
                // below), so the pill frosts identically on every
                // settings page, not just Home/Status.
                // Never null for an open chat: dropping the backdrop for
                // even one frame made the glass pill vanish and return
                // (see homeCaptureFrozen note). The chat overlay covers
                // this header; it does not need to unbind.
                // Dedicated backdrop for Settings sub-pages (General, Appearance, About, Track my partner, Style Blur):
                // keeps full 5dp Header Background Blur working everywhere WITHOUT sampling SettingsHome's bright Bento cards!
                LaunchedEffect(settingsPage, screen) {
                    if (screen == "settings" && settingsPage != "home") {
                        settingsSubBackdrop.version.intValue++
                    }
                }
                val hdrBackdrop = if (!introVisible) {
                    if (screen == "settings" && settingsPage != "home") settingsSubBackdrop else homeBackdrop
                } else null
                CompositionLocalProvider(
                    LocalAyxChromeBackdrop provides hdrBackdrop,
                ) {
                AyxFloatingHeader(
                    homeChrome = true,
                    screenKind = when (screen) {
                        "newchat" -> "newchat"
                        "settings" -> "settings"
                        else -> "home"
                    },
                    leading = {
                        // Fixed 44dp slot: avatar and back icon crossfade
                        // + scale on the SAME progress. No layout jump, no
                        // duplicated avatar, no empty slot; only the
                        // dominant layer is clickable/accessible.
                        Box(Modifier.size(44.dp), contentAlignment = Alignment.Center) {
                            if (isSessionActive && myJid != null && !otherBackScreen && headerAvatarVisible) {
                                Box(
                                    Modifier.size(44.dp)
                                        .graphicsLayer {
                                            val p = if (otherBackScreen) 1f else easedSettingsProgress()
                                            alpha = 1f - p
                                            val sc = 1f - 0.16f * p
                                            scaleX = sc
                                            scaleY = sc
                                            translationX = -6.dp.toPx() * p
                                        }
                                        .then(
                                            if (settingsDominant || otherBackScreen) {
                                                Modifier.clearAndSetSemantics {}
                                            } else Modifier,
                                        )
                                        .clip(CircleShape)
                                        .then(
                                            if (!settingsDominant && !otherBackScreen) {
                                                Modifier.ayxPressClick(pressedScale = 0.93f, onClick = { screen = "profile" })
                                            } else Modifier,
                                        ),
                                ) {
                                    Avatar(myJid!!, "Me", dpCache, 44.dp, retry = true)
                                }
                            }
                            if (headerBackVisible || otherBackScreen) Box(
                                Modifier.size(44.dp)
                                    .graphicsLayer {
                                        val p = if (otherBackScreen) 1f else easedSettingsProgress()
                                        alpha = p
                                        val sc = 0.84f + 0.16f * p
                                        scaleX = sc
                                        scaleY = sc
                                        translationX = 6.dp.toPx() * (1f - p)
                                    }
                                    .then(
                                        if (!settingsDominant && !otherBackScreen) {
                                            Modifier.clearAndSetSemantics {}
                                        } else Modifier,
                                    ),
                                contentAlignment = Alignment.Center,
                            ) {
                                AyxGlassCircle(homeChrome = true, enabled = settingsDominant || otherBackScreen, onClick = {
                                    if (settingsDominant || otherBackScreen) {
                                        if (screen == "newchat" && newChatSearchMode) {
                                            newChatSearchMode = false
                                            newChatSearchQuery = ""
                                        } else if (screen == "settings" && settingsPage != "home") {
                                            val parent = settingsParent(settingsPage)
                                            if (parent == "home" && AyxNaviSettings.naviStyle.value == "new") {
                                                settingsPage = "home"
                                                chatsPage = settingsPageIdx
                                                homePagerPosition.floatValue = settingsPageIdx.toFloat()
                                                screen = "chats"
                                            } else {
                                                settingsPage = parent
                                            }
                                        } else if (screen == "chats" && (chatsPage == settingsPageIdx || settingsApproaching)) {
                                            chatsPage = preSettingsTab.coerceIn(0, statusPageIdx)
                                        } else {
                                            screen = "chats"
                                        }
                                    }
                                }) {
                                    AyxIcon(Icons.AutoMirrored.Filled.ArrowBack, "back")
                                }
                            }
                        }
                    },
                    center = {
                        // title = default (double-tap / long-press on it still reveals hidden chats)
                        val titleC: @Composable () -> Unit = {
                            Text(homeTitleText, fontWeight = FontWeight.Bold, color = AyxCustomThemeStore.headerTextColorOrNull() ?: Color.Unspecified, maxLines = 1, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis, modifier = Modifier.combinedClickable(
                        interactionSource = remember { MutableInteractionSource() }, indication = null,
                        onClick = {},
                        // v289: double-tap the WhatsAyX title to reveal hidden
                        // (broadcast) chats. Double-tap is ONLY for this
                        // broadcast reveal — chat names have no double-tap
                        // action.
                        // v290 (Feature 3): the title has NO long-press any
                        // more. The old title long-press toggled the same
                        // global reveal, so a long press ALSO showed the
                        // broadcast — the user wants long press to ONLY
                        // reveal a single chat (Unhide/Unlock via the chat
                        // row's long-press menu) and the broadcast to show
                        // ONLY on double-tap. So: long press = per-chat
                        // reveal only, double tap = broadcast only.
                        onDoubleClick = {
                            if (chatsPage == statusPageIdx) {
                                if (StatusFlags.reveal) StatusFlags.reveal = false
                                else {
                                    val km = ctx.getSystemService(KeyguardManager::class.java)
                                    if (km != null && km.isKeyguardSecure) launchStatusRevealUnlock(km.createConfirmDeviceCredentialIntent("Show hidden statuses", "Verify to reveal"))
                                    else StatusFlags.reveal = true
                                }
                            } else {
                                if (ChatFlags.reveal) ChatFlags.reveal = false
                                else {
                                    val km = ctx.getSystemService(KeyguardManager::class.java)
                                    if (km != null && km.isKeyguardSecure) launchRevealUnlock(km.createConfirmDeviceCredentialIntent("Show hidden chats", "Verify to reveal"))
                                    else ChatFlags.reveal = true
                                }
                            }
                        },
                        onLongClick = {}))
                        }
                        // Vertically sliding crossfade inside the same
                        // capsule, both layers stable and independent.
                        Box(contentAlignment = Alignment.Center) {
                            if (headerHomeLayerVisible) Box(
                                Modifier
                                    .graphicsLayer {
                                        val p = easedSettingsProgress()
                                        // Sharper crossfade: the old linear
                                        // alpha kept both titles ghosting
                                        // over each other for most of the
                                        // swipe (read as text lag).
                                        alpha = ((0.65f - p) / 0.65f).coerceIn(0f, 1f)
                                        translationY = -6.dp.toPx() * p
                                    }
                                    .then(
                                        if (settingsDominant) Modifier.clearAndSetSemantics {}
                                        else Modifier,
                                    ),
                                contentAlignment = Alignment.Center,
                            ) {
                                if ((screen == "chats" || screen == "newchat") && isSessionActive) {
                                    val isNewChatPg = screen == "newchat"
                                    val activeSearch = if (isNewChatPg) newChatSearchMode else searchMode
                                    val activeQuery = if (isNewChatPg) newChatSearchQuery else searchQuery
                                    val activeHint = when {
                                        isNewChatPg -> Lang.t("Search name or number")
                                        chatsPage == statusPageIdx -> Lang.t("Search status")
                                        else -> Lang.t("Search chats")
                                    }
                                    // v312: tap the search icon -> the title fades out and the search field
                                    // grows in place (AnimatedContent); close puts the title back.
                                    AnimatedContent(
                                        targetState = activeSearch,
                                        transitionSpec = { (fadeIn(tween(260, easing = CubicBezierEasing(0.1878f, 0.0023f, 0.5399f, 0.9629f))) + slideInHorizontally(tween(260, easing = CubicBezierEasing(0.1878f, 0.0023f, 0.5399f, 0.9629f))) { (it * 0.12f).toInt() }) togetherWith (fadeOut(tween(160)) + slideOutHorizontally(tween(160)) { -(it * 0.12f).toInt() }) },
                                        label = "headerSearch",
                                    ) { inSearch ->
                                        if (inSearch) {
                                            val searchFr = remember { FocusRequester() }
                                            LaunchedEffect(isNewChatPg) { delay(120); runCatching { searchFr.requestFocus() } }
                                            androidx.compose.foundation.text.BasicTextField(
                                                value = activeQuery,
                                                onValueChange = { if (isNewChatPg) newChatSearchQuery = it else searchQuery = it },
                                                singleLine = true,
                                                textStyle = MaterialTheme.typography.bodyLarge.copy(color = MaterialTheme.colorScheme.onSurface),
                                                cursorBrush = androidx.compose.ui.graphics.SolidColor(MaterialTheme.colorScheme.primary),
                                                modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp).focusRequester(searchFr),
                                                decorationBox = { inner ->
                                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                                        AyxIcon(Icons.Filled.Search, "search", tint = MaterialTheme.colorScheme.onSurface)
                                                        Spacer(Modifier.width(10.dp))
                                                        Box(Modifier.weight(1f)) {
                                                            if (activeQuery.isEmpty()) Text(activeHint, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1)
                                                            inner()
                                                        }
                                                    }
                                                },
                                            )
                                        } else titleC()
                                    }
                                } else titleC()
                            }
                            if (headerSettingsLayerVisible) Box(
                                Modifier
                                    .graphicsLayer {
                                        val p = easedSettingsProgress()
                                        alpha = ((p - 0.35f) / 0.65f).coerceIn(0f, 1f)
                                        translationY = 6.dp.toPx() * (1f - p)
                                    }
                                    .then(
                                        if (!settingsDominant) Modifier.clearAndSetSemantics {}
                                        else Modifier,
                                    ),
                                contentAlignment = Alignment.Center,
                            ) {
                                // Settings search: same in-pill field +
                                // animation as Home search.
                                AnimatedContent(
                                    targetState = settingsSearchMode,
                                    transitionSpec = { (fadeIn(tween(260, easing = CubicBezierEasing(0.1878f, 0.0023f, 0.5399f, 0.9629f))) + slideInHorizontally(tween(260, easing = CubicBezierEasing(0.1878f, 0.0023f, 0.5399f, 0.9629f))) { (it * 0.12f).toInt() }) togetherWith (fadeOut(tween(160)) + slideOutHorizontally(tween(160)) { -(it * 0.12f).toInt() }) },
                                    label = "settingsHeaderSearch",
                                ) { inSearch ->
                                    if (inSearch) {
                                        val searchFr = remember { FocusRequester() }
                                        LaunchedEffect(Unit) { delay(120); runCatching { searchFr.requestFocus() } }
                                        androidx.compose.foundation.text.BasicTextField(
                                            value = settingsSearchQuery, onValueChange = { settingsSearchQuery = it }, singleLine = true,
                                            textStyle = MaterialTheme.typography.bodyLarge.copy(color = MaterialTheme.colorScheme.onSurface),
                                            cursorBrush = androidx.compose.ui.graphics.SolidColor(MaterialTheme.colorScheme.primary),
                                            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp).focusRequester(searchFr),
                                            decorationBox = { inner ->
                                                Row(verticalAlignment = Alignment.CenterVertically) {
                                                    AyxIcon(Icons.Filled.Search, "search", tint = MaterialTheme.colorScheme.onSurface)
                                                    Spacer(Modifier.width(10.dp))
                                                    Box(Modifier.weight(1f)) {
                                                        if (settingsSearchQuery.isEmpty()) Text(Lang.t("Search settings"), color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1)
                                                        inner()
                                                    }
                                                }
                                            },
                                        )
                                    } else {
                                        AnimatedContent(
                                            targetState = settingsTitleText,
                                            transitionSpec = {
                                                val ease = CubicBezierEasing(0.18f, 0f, 0.2f, 1f)
                                                ((slideInHorizontally(tween(240, easing = ease)) { (it * 0.28f).toInt() } +
                                                    fadeIn(tween(200, easing = ease)) +
                                                    scaleIn(tween(240, easing = ease), initialScale = 0.94f)) togetherWith
                                                    (slideOutHorizontally(tween(180, easing = ease)) { -(it * 0.24f).toInt() } +
                                                        fadeOut(tween(140, easing = ease)) +
                                                        scaleOut(tween(160, easing = ease), targetScale = 0.96f)))
                                                    .using(SizeTransform(clip = false))
                                            },
                                            label = "settingsTitle",
                                        ) { title ->
                                            // GPU-only motion inside the glass pill (no per-frame RenderEffect blur lag or text clipping).
                                            Text(Lang.t(title),
                                                fontWeight = FontWeight.Bold,
                                                maxLines = 1,
                                                overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis,
                                                modifier = Modifier.padding(horizontal = 4.dp),
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    },
                    trailing = {
                        // Actions fade/scale on the same progress; the slot
                        // width never collapses, so the title capsule does
                        // not jump. Reverse swipe restores them instantly.
                        // Settings gets the SAME search circle in the SAME
                        // slot/style as Home, crossfading on the same
                        // progress (user order).
                        Box(
                            Modifier.size(
                                width = if (AyxNaviSettings.naviStyle.value == "new" || otherBackScreen) 44.dp else 96.dp,
                                height = 44.dp,
                            ),
                            contentAlignment = Alignment.CenterEnd,
                        ) {
                        Box(
                            Modifier
                                .graphicsLayer {
                                    val p = easedSettingsProgress()
                                    alpha = 1f - p
                                    val sc = 0.84f + 0.16f * (1f - p)
                                    scaleX = sc
                                    scaleY = sc
                                }
                                .then(
                                    if (settingsDominant) Modifier.clearAndSetSemantics {}
                                    else Modifier,
                                ),
                        ) {
                            if (isSessionActive && screen == "newchat") {
                                if (newChatSearchMode) {
                                    AyxGlassCircle(homeChrome = true, enabled = !settingsDominant, onClick = {
                                        newChatSearchMode = false; newChatSearchQuery = ""
                                    }) { AyxIcon(Icons.Filled.Close, "close") }
                                } else if (AyxUiPrefs.showHeaderSearch.value) {
                                    AyxGlassCircle(homeChrome = true, enabled = !settingsDominant, onClick = {
                                        newChatSearchMode = true
                                    }) { AyxIcon(Icons.Filled.Search, "search") }
                                }
                            } else if (isSessionActive && (screen == "chats" || screen == "settings")) {
                                Row(
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    // Trailing actions belong to the Home layer:
                                    // clickable only while Settings is NOT
                                    // dominant (the old condition was the
                                    // back-button one, which left search dead
                                    // on Home).
                                    val trailingEnabled = !settingsDominant && !otherBackScreen
                                    if (searchMode && screen == "chats") {
                                        AyxGlassCircle(homeChrome = true, enabled = trailingEnabled, onClick = {
                                            if (!settingsDominant) { searchMode = false; searchQuery = "" }
                                        }) { AyxIcon(Icons.Filled.Close, "close") }
                                    } else if (AyxNaviSettings.naviStyle.value == "new") {
                                        // In New Navi style, Settings moves into the bottom Navi bar and Search covers its right-end slot cleanly.
                                        if (AyxUiPrefs.showHeaderSearch.value) {
                                            AyxGlassCircle(homeChrome = true, enabled = trailingEnabled, onClick = {
                                                if (!settingsDominant) searchMode = true
                                            }) { AyxIcon(Icons.Filled.Search, "search") }
                                        }
                                    } else {
                                        if (AyxUiPrefs.showHeaderSearch.value) {
                                            AyxGlassCircle(homeChrome = true, enabled = trailingEnabled, onClick = {
                                                if (!settingsDominant) searchMode = true
                                            }) { AyxIcon(Icons.Filled.Search, "search") }
                                        }
                                        AyxGlassCircle(homeChrome = true, enabled = trailingEnabled, onClick = {
                                            if (!settingsDominant) { settingsPage = "home"; screen = "settings" }
                                        }) { AyxIcon(Icons.Filled.Settings, "settings") }
                                    }
                                }
                            } else {
                                Spacer(
                                    Modifier.size(
                                        width = if (AyxNaviSettings.naviStyle.value == "new" || otherBackScreen) 44.dp else 96.dp,
                                        height = 44.dp,
                                    ),
                                )
                            }
                        }
                        Box(
                            Modifier
                                .graphicsLayer {
                                    val p = easedSettingsProgress()
                                    alpha = p
                                    val sc = 0.84f + 0.16f * p
                                    scaleX = sc
                                    scaleY = sc
                                }
                                .then(
                                    if (!settingsDominant) Modifier.clearAndSetSemantics {}
                                    else Modifier,
                                ),
                        ) {
                            if (settingsSearchMode) {
                                AyxGlassCircle(homeChrome = true, enabled = settingsDominant, onClick = {
                                    if (settingsDominant) { settingsSearchMode = false; settingsSearchQuery = "" }
                                }) { AyxIcon(Icons.Filled.Close, "close") }
                            } else {
                                AyxGlassCircle(homeChrome = true, enabled = settingsDominant, onClick = {
                                    if (settingsDominant) settingsSearchMode = true
                                }) { AyxIcon(Icons.Filled.Search, "search settings") }
                            }
                        }
                        }
                    },
                    transparent = false,
                )
                }
            } else {
            val flatGlassMod = if (AyxNaviSettings.liquidGlass.value) {
                Modifier.fillMaxWidth().offset(y = (-4).dp)
                    .ayxGlass(RoundedCornerShape(bottomStart = 26.dp, bottomEnd = 26.dp), homeChrome = true, cornerDp = 26.dp)
            } else Modifier.fillMaxWidth().offset(y = (-4).dp)
            Surface(color = if (AyxNaviSettings.liquidGlass.value) Color.Transparent else MaterialTheme.colorScheme.surfaceContainer.copy(alpha = if (ChatStyle.headerBackgroundBlurDp.value > 0 && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) 0.42f else 0.96f), shadowElevation = 0.dp, tonalElevation = 0.dp,
                border = if (AyxNaviSettings.liquidGlass.value) null else BorderStroke(1.dp, MaterialTheme.colorScheme.onSurface.copy(alpha = 0.10f)),
                shape = RoundedCornerShape(bottomStart = 26.dp, bottomEnd = 26.dp), modifier = flatGlassMod) {
            Box {
            CenterAlignedTopAppBar(
                colors = TopAppBarDefaults.centerAlignedTopAppBarColors(containerColor = Color.Transparent),
                title = {
                    // Settings search field in the title slot, same
                    // animation as the floating header / Home search.
                    AnimatedContent(
                        targetState = (headerInSettings && settingsSearchMode) || (screen == "newchat" && isSessionActive && newChatSearchMode),
                        transitionSpec = { (fadeIn(tween(260, easing = CubicBezierEasing(0.1878f, 0.0023f, 0.5399f, 0.9629f))) + slideInHorizontally(tween(260, easing = CubicBezierEasing(0.1878f, 0.0023f, 0.5399f, 0.9629f))) { (it * 0.12f).toInt() }) togetherWith (fadeOut(tween(160)) + slideOutHorizontally(tween(160)) { -(it * 0.12f).toInt() }) },
                        label = "flatSettingsHeaderSearch",
                    ) { inSearch ->
                    if (inSearch) {
                        val isNewChatSrch = screen == "newchat"
                        val srchVal = if (isNewChatSrch) newChatSearchQuery else settingsSearchQuery
                        val srchHint = if (isNewChatSrch) Lang.t("Search name or number") else Lang.t("Search settings")
                        val searchFr = remember { FocusRequester() }
                        LaunchedEffect(isNewChatSrch) { delay(120); runCatching { searchFr.requestFocus() } }
                        androidx.compose.foundation.text.BasicTextField(
                            value = srchVal,
                            onValueChange = { if (isNewChatSrch) newChatSearchQuery = it else settingsSearchQuery = it },
                            singleLine = true,
                            textStyle = MaterialTheme.typography.bodyLarge.copy(color = MaterialTheme.colorScheme.onSurface),
                            cursorBrush = androidx.compose.ui.graphics.SolidColor(MaterialTheme.colorScheme.primary),
                            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp).focusRequester(searchFr),
                            decorationBox = { inner ->
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    AyxIcon(Icons.Filled.Search, "search", tint = MaterialTheme.colorScheme.onSurface)
                                    Spacer(Modifier.width(10.dp))
                                    Box(Modifier.weight(1f)) {
                                        if (srchVal.isEmpty()) Text(srchHint, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1)
                                        inner()
                                    }
                                }
                            },
                        )
                    } else
                    Text(headerTitle, fontWeight = FontWeight.Bold, modifier = Modifier.combinedClickable(
                        interactionSource = remember { MutableInteractionSource() }, indication = null,
                        onClick = {},
                        onDoubleClick = {
                            if (chatsPage == statusPageIdx) {
                                if (StatusFlags.reveal) StatusFlags.reveal = false
                                else {
                                    val km = ctx.getSystemService(KeyguardManager::class.java)
                                    if (km != null && km.isKeyguardSecure) launchStatusRevealUnlock(km.createConfirmDeviceCredentialIntent(Lang.t("Show hidden statuses"), Lang.t("Verify to reveal")))
                                    else StatusFlags.reveal = true
                                }
                            } else {
                                if (ChatFlags.reveal) ChatFlags.reveal = false
                                else {
                                    val km = ctx.getSystemService(KeyguardManager::class.java)
                                    if (km != null && km.isKeyguardSecure) launchRevealUnlock(km.createConfirmDeviceCredentialIntent(Lang.t("Show hidden chats"), Lang.t("Verify to reveal")))
                                    else ChatFlags.reveal = true
                                }
                            }
                        },
                        onLongClick = {}))
                    }
                },
                navigationIcon = {
                    if (headerInSettings || screen == "newchat" || screen == "profile" || screen == "ayxupdates")
                        IconButton(onClick = {
                            if (screen == "newchat" && newChatSearchMode) {
                                newChatSearchMode = false
                                newChatSearchQuery = ""
                            } else if (screen == "settings" && settingsPage != "home") {
                                val parent = settingsParent(settingsPage)
                                if (parent == "home" && AyxNaviSettings.naviStyle.value == "new") {
                                    settingsPage = "home"
                                    chatsPage = settingsPageIdx
                                    homePagerPosition.floatValue = settingsPageIdx.toFloat()
                                    screen = "chats"
                                } else {
                                    settingsPage = parent
                                }
                            } else if (screen == "chats" && (chatsPage == settingsPageIdx || settingsApproaching)) {
                                chatsPage = preSettingsTab.coerceIn(0, statusPageIdx)
                            } else {
                                screen = "chats"
                            }
                        },
                            modifier = Modifier.padding(start = 6.dp).clip(CircleShape).background(MaterialTheme.colorScheme.onSurface.copy(alpha = 0.06f))) {
                            AyxIcon(Icons.AutoMirrored.Filled.ArrowBack, "back")
                        }
                    else if (isSessionActive && myJid != null)
                        Box(Modifier.padding(start = 10.dp).clip(CircleShape).ayxPressClick(pressedScale = 0.93f, onClick = { screen = "profile" })) { Avatar(myJid!!, "Me", dpCache, 34.dp) }
                },
                actions = {
                    // Settings pages: same search slot as Home in flat
                    // mode too (was missing — only chats had actions).
                    if (isSessionActive && headerInSettings) {
                        if (settingsSearchMode) {
                            IconButton(onClick = { settingsSearchMode = false; settingsSearchQuery = "" }) { AyxIcon(Icons.Filled.Close, "close") }
                        } else {
                            IconButton(onClick = { settingsSearchMode = true }) { AyxIcon(Icons.Filled.Search, "search settings") }
                        }
                    } else if (isSessionActive && screen == "newchat") {
                        if (newChatSearchMode) {
                            IconButton(onClick = { newChatSearchMode = false; newChatSearchQuery = "" }) { AyxIcon(Icons.Filled.Close, "close") }
                        } else {
                            IconButton(onClick = { newChatSearchMode = true }) { AyxIcon(Icons.Filled.Search, "search") }
                        }
                    } else if (isSessionActive && screen == "chats" && !settingsApproaching) {
                        if (searchMode) {
                            IconButton(onClick = { searchMode = false; searchQuery = "" }) { AyxIcon(Icons.Filled.Close, "close") }
                        } else if (AyxNaviSettings.naviStyle.value == "new") {
                            IconButton(onClick = { searchMode = true }) { AyxIcon(Icons.Filled.Search, "search") }
                        } else {
                            Row(Modifier.padding(end = 4.dp).clip(uiShapeFor(22)).background(MaterialTheme.colorScheme.onSurface.copy(alpha = 0.06f))) {
                                IconButton(onClick = { searchMode = true }) { AyxIcon(Icons.Filled.Search, "search") }
                                IconButton(onClick = { settingsPage = "home"; screen = "settings" }) { AyxIcon(Icons.Filled.Settings, "settings") }
                            }
                        }
                    }
                }
            )
            }
            }
            }
            }
        }
    ) { pad ->
        val homeBlur by animateDpAsState(if (textStatusDlg || (showSetName && openChat == null)) 16.dp else 0.dp, label = "homeblur")
        Box(Modifier.fillMaxSize().then(if (homeBlur > 0.dp) Modifier.safeBlur(homeBlur) else Modifier)) {
        Box(Modifier.fillMaxSize().consumeWindowInsets(pad)) {
            // chatsPage intentionally NOT in the key: the HorizontalPager
            // already animates Chats<->Status swipes. Including it made
            // every pager swipe ALSO run a full-screen scale+fade
            // AnimatedContent transition on top — double animation =
            // flicker/jump on the Chats + Status lists.
            // v268: returning to the home chat list is instant — the
            // full-screen scale+fade ran on every Settings/Profile back
            // and the list inside the animating container dropped the
            // first scroll gestures (scroll "lock"). Other screens still
            // animate in normally.
            // v271 ROOT CAUSE (user: Profile/Settings back ke baad home
            // list scroll nahi hoti; chat open+back se fix ho jati hai):
            // this call used the () -> Unit overload, whose lambda IGNORED
            // the AnimatedContent slot state and read the LIVE `screen`.
            // AnimatedContent composes BOTH slots during a target change,
            // so both rendered ChatsWithStatus — TWO ChatList LazyColumns
            // attached to the one hoisted homeChatListState, which is
            // unsupported: the outgoing layout's detach left the shared
            // state's scroll machinery bound to a dead layout (drags dead,
            // taps alive). Render from the SLOT state instead: each slot
            // draws only its own screen, so exactly one ChatList is ever
            // attached. The key also carries the link state, so the
            // restoring/link -> home flip gets its own slot too.
            // Website QR login fallback (existing secure-login flow):
            // code generate, browser me imayx.in/login/secure kholo,
            // background me claim poll karo — login done pe auth gateway
            // me import, existing status poll Home le jayega. LinkScreen
            // aur RestoringScreen (gateway atka ho to Link again) dono
            // yahi action use karte hain.
            // Code persisted hai: website login ke beech app restart
            // ho jaye to wahi code resume hota hai, claim kho nahi
            // jata (server claim ek hi baar serve karta hai).
            st.GatewayAppWebLogin()
            val linkState = when {
                isSessionActive -> "main"
                status.needRelogin || status.hasQr -> "link"
                else -> "restoring"
            }
            // Settings sub-page <-> settings home is INSTANT both ways:
            // animating it composed BOTH heavy SettingsScreens (each with
            // its own full-screen edge-blur backdrop capture) at once,
            // which made Back from a settings page land 1-2s late.
            st.GatewayAppRoutes(pad = pad, linkState = linkState)
            }
            LaunchedEffect(screen, settingsPage) {
                if (settingsSearchJump) { delay(120L); settingsSearchJump = false }
            }
            // Floating rounded glass Home/Status(/Settings) navigation — overlaid on Home/Status only
            // (never rendered inside Settings screens) and smoothly compacted via GPU-only scroll state.
            var ytLoginOpen by remember { mutableStateOf(false) }
            // Settings page par navigation bar nahi (user order): hide from
            // the pager halfway point, not after settle.
            // openChat is NOT part of this condition any more: the old
            // fade/slide exit made the navigation bar vanish in place
            // the frame a chat opened (before the slide covered it) and
            // fade back late on Back (user video). The bar now stays
            // fully composed under the opaque chat overlay — the slide
            // covers it frame by frame on open and reveals it frame by
            // frame on Back, visible every frame until covered.
            // Media sheet (status/chat) khulte hi Home/Status/Settings
            // bottom nav + FAB hide — sheet device navigation bar ke just
            // upar se shuru hota hai, beech me pill nahi aata. Back par
            // sheet band (pickerOpen=false) aur nav wapas aa jata hai.
            val mediaSheetOpen = statusPickerOpen || chatMediaPickerOpen
            val showFloatingNavi = isSessionActive && screen == "chats" &&
                !settingsApproaching && AyxUiPrefs.showNavBar.value && !mediaSheetOpen
            val showFloatingFab = isSessionActive && screen == "chats" &&
                !settingsApproaching && !AyxUiPrefs.embedActionInNavBar() && !mediaSheetOpen
            var navBarWidthPx by remember { mutableIntStateOf(0) }
            val fabDensity = LocalDensity.current
            BoxWithConstraints(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .padding(bottom = 12.dp)
                    .then(if (openChat != null) Modifier.clearAndSetSemantics {} else Modifier),
            ) {
                val containerW = maxWidth
                val fabSize = 50.dp
                val fabGap = 10.dp
                val navW = if (navBarWidthPx > 0) with(fabDensity) { navBarWidthPx.toDp() } else 254.dp
                val navScrollMode = AyxUiPrefs.ayxNavScroll.value
                val fitScale = ((containerW - 16.dp) / (navW + fabGap + fabSize)).coerceIn(0.80f, 1f)
                // Nav bar centered at rest; shifts left just enough to pair cleanly with the 50dp FAB (10dp gap).
                AnimatedVisibility(
                    visible = showFloatingNavi,
                    enter = fadeIn(tween(180, easing = CubicBezierEasing(0.05f, 0.7f, 0.1f, 1f))),
                    exit = fadeOut(tween(140, easing = CubicBezierEasing(0.2f, 0f, 0f, 1f))),
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .graphicsLayer {
                            val p = if (screen == "chats" && !settingsApproaching) scrollCompactState.value else 0f
                            if (navScrollMode == "hide") {
                                translationY = p * 96.dp.toPx()
                                alpha = (1f - p * 1.15f).coerceIn(0f, 1f)
                            } else if (showFloatingFab) {
                                val pairScale = 1f - p * (1f - fitScale)
                                scaleX = pairScale
                                scaleY = 1f - p * (if (navScrollMode == "collapse") 0.10f else 0.03f)
                                translationX = -p * ((fabSize + fabGap) * 0.5f * fitScale).toPx()
                                if (navScrollMode == "collapse") translationY = p * 4.dp.toPx()
                            } else {
                                val sc = 1f - p * (if (navScrollMode == "collapse") 0.14f else 0.05f)
                                scaleX = sc; scaleY = sc
                                if (navScrollMode == "collapse") alpha = 1f - p * 0.10f
                            }
                        },
                ) {
                    CompositionLocalProvider(LocalAyxChromeBackdrop provides (if (!introVisible) homeBackdrop else null)) {
                        AyxFloatingNaviBar(
                            chatsPage = chatsPage,
                            selectedTab = chatsPage.coerceIn(0, settingsPageIdx),
                            onSelectPage = { p -> chatsPage = p; screen = "chats" },
                            onOpenSettings = {
                                preSettingsTab = chatsPage.coerceIn(0, 1)
                                chatsPage = settingsPageIdx
                                screen = "chats"
                            },
                            onStatusLongPress = { ytLoginOpen = true },
                            compactProgress = { if (screen == "chats" && !settingsApproaching) scrollCompactState.value else 0f },
                            pagerPositionState = homePagerPosition,
                            onNewChatClick = { ensureContacts(); screen = "newchat" },
                            onStatusTextClick = { statusFabMenuOpen = false; ensureContacts(); textStatusDlg = true },
                            onStatusCameraClick = { statusFabMenuOpen = false; ensureContacts(); statusPickerOpen = true },
                            statusMenuExpanded = statusFabMenuOpen,
                            onToggleStatusMenu = { statusFabMenuOpen = !statusFabMenuOpen },
                            externalMotion = true,
                            modifier = Modifier.onGloballyPositioned {
                                if (it.size.width > 0 && it.size.width != navBarWidthPx) navBarWidthPx = it.size.width
                            },
                        )
                    }
                }
                // Floating AyX FAB anchored at BottomEnd inside the same container as the nav bar:
                // - At rest: extended pill 10dp above the nav bar right side.
                // - On scroll: collapses smoothly to a constant 50dp circle and docks exactly 10dp right of the nav bar
                //   for ANY tab count (3 tabs hugs tight; adding Group/Community shifts it outward automatically).
                AnimatedVisibility(
                    visible = showFloatingFab,
                    enter = fadeIn(tween(180, easing = CubicBezierEasing(0.05f, 0.7f, 0.1f, 1f))),
                    exit = fadeOut(tween(140, easing = CubicBezierEasing(0.2f, 0f, 0f, 1f))),
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .graphicsLayer {
                            val p = scrollCompactState.value
                            val navOn = AyxUiPrefs.showNavBar.value
                            val restEnd = 16.dp
                            val dockedEnd = if (navOn && navScrollMode != "hide") {
                                ((containerW - (navW + fabGap + fabSize) * fitScale) * 0.5f).coerceAtLeast(8.dp)
                            } else 16.dp
                            val endPad = restEnd + (dockedEnd - restEnd) * p
                            translationX = -endPad.toPx()
                            val restY = if (navOn) -74.dp else -6.dp
                            val dockedY = -7.dp
                            translationY = (restY + (dockedY - restY) * p).toPx()
                        },
                ) {
                    CompositionLocalProvider(LocalAyxChromeBackdrop provides fabBackdrop) {
                        val isStatusPg = isStatusFabPage
                        val fabCollapsed = activeScrollBusy || (isStatusPg && statusFabMenuOpen)
                        Column(
                            horizontalAlignment = Alignment.End,
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            AnimatedVisibility(
                                visible = isStatusPg && statusFabMenuOpen,
                                enter = fadeIn(tween(110)) + scaleIn(tween(130), initialScale = 0.75f) + slideInVertically(tween(130)) { it / 2 },
                                exit = fadeOut(tween(80)) + scaleOut(tween(90), targetScale = 0.75f) + slideOutVertically(tween(90)) { it / 2 },
                            ) {
                                Column(verticalArrangement = Arrangement.spacedBy(10.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                                    AyxDockFab(
                                        onClick = { statusFabMenuOpen = false; ensureContacts(); textStatusDlg = true },
                                        contentDescription = Lang.t("Text status"),
                                        size = fabSize,
                                        pressedScale = 0.90f,
                                    ) { AyxIcon(Icons.Filled.Edit, "text status", modifier = Modifier.size(22.dp)) }
                                    AyxDockFab(
                                        onClick = { statusFabMenuOpen = false; ensureContacts(); statusPickerOpen = true },
                                        contentDescription = Lang.t("Camera status"),
                                        size = fabSize,
                                        accentTint = true,
                                        pressedScale = 0.90f,
                                    ) { AyxIcon(Icons.Filled.CameraAlt, "camera status", modifier = Modifier.size(22.dp)) }
                                }
                            }
                            AyxDockFab(
                                onClick = {
                                    if (isStatusPg) {
                                        statusFabMenuOpen = !statusFabMenuOpen
                                    } else {
                                        ensureContacts()
                                        screen = "newchat"
                                    }
                                },
                                size = fabSize,
                                contentDescription = if (isStatusPg) Lang.t("Status options") else Lang.t("New chat"),
                                accentTint = isStatusPg,
                                label = if (isStatusPg) Lang.t("Status") else Lang.t("New chat"),
                                expanded = !fabCollapsed && !LookFeelStore.disableAnimations.value,
                            ) {
                                AyxIcon(
                                    when {
                                        isStatusPg && statusFabMenuOpen -> Icons.Filled.Close
                                        isStatusPg -> Icons.Filled.CameraAlt
                                        else -> Icons.Filled.Add
                                    },
                                    if (isStatusPg) "status actions" else "new chat",
                                    modifier = Modifier.size(22.dp),
                                )
                            }
                        }
                    }
                }
            }
            if (ytLoginOpen) {
                YouTubeMusicLoginDialog(
                    onLoggedIn = { label ->
                        ytLoginOpen = false
                        notify(Lang.f("YT Music signed in (%s)", label))
                    },
                    onDismiss = { ytLoginOpen = false }
                )
            }
            st.GatewayAppDialogs()
        }
    }
    }
}
