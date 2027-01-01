package ayx.whatsapp

import ayx.whatsapp.ui.AyxAnimatedScreen
import android.provider.Settings
import java.io.File
import android.app.KeyguardManager
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.runtime.key
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import kotlinx.coroutines.flow.first
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.blur
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import androidx.compose.foundation.layout.PaddingValues

@OptIn(ExperimentalMaterial3Api::class, ExperimentalFoundationApi::class)
@Composable
internal fun GatewayAppState.GatewayAppRoutes(pad: PaddingValues, linkState: String) {
            AyxAnimatedScreen<String>(
                targetState = "$screen|$settingsPage|$linkState",
                instantWhen = { from, to ->
                    // Sirf Settings HOME (pager page) <-> chats instant
                    // hai, pager khud slide karta hai. Sub-screens
                    // instant NAHI (owner 2026-12-17 video: "setting
                    // mein general wala - no animation") — wo neeche
                    // iOS push/pop se khulte/band hote hain.
                    (from.startsWith("chats|") && to.startsWith("settings|home")) ||
                        (from.startsWith("settings|home") && to.startsWith("chats|"))
                },
                backwardsWhen = { from, to ->
                    // Back direction har style me: settings sub-page
                    // se parent/home, kisi screen se chats wapas.
                    val fromPage = from.split("|").getOrNull(1) ?: "home"
                    val toPage = to.split("|").getOrNull(1) ?: "home"
                    (to.startsWith("chats|") && !from.startsWith("chats|")) ||
                        (from.startsWith("settings|") && toPage == "home" && fromPage != "home") ||
                        (from.startsWith("settings|") && settingsParent(fromPage) == toPage)
                },
            ) { slot ->
            val slotParts = slot.split("|")
            val slotScreen = slotParts.getOrNull(0) ?: "chats"
            val slotPage = slotParts.getOrNull(1) ?: "home"
            val slotLink = slotParts.getOrNull(2) ?: "main"
            when {
                slotScreen == "ayxupdates" -> Box(
                    Modifier.fillMaxSize().ayxEdgeBlurs(
                        topStripHeight = WindowInsets.statusBars.asPaddingValues().calculateTopPadding() + 78.dp,
                        topEnabled = ChatStyle.headerBackgroundBlurDp.value > 0 && !introVisible,
                        topMaxRadius = ayxHeaderBackgroundBlurRadiusDp(),
                        backdropState = if (!introVisible) homeBackdrop else null,
                        backdropCaptureEnabled = !introVisible &&
                            (ChatStyle.headerBackgroundBlurDp.value > 0 ||
                                ChatStyle.roundedBoxBlurDp.value > 0 ||
                                AyxNaviSettings.liquidGlass.value),
                        backdropBackground = MaterialTheme.colorScheme.background,
                        freezeCapture = screen != "ayxupdates",
                    ),
                ) {
                    AyxAnnouncementsScreen(
                        annVersion = ayxAnnVer,
                        onPhoneClick = { num -> openChat = num + "@s.whatsapp.net"; screen = "chats" },
                        onOpenSupportChat = { openChat = AyxSync.AYX_ADMIN_SENDER; screen = "chats" },
                        topPadding = pad.calculateTopPadding() + 8.dp,
                        bottomPadding = pad.calculateBottomPadding() + 24.dp,
                    )
                }
                slotLink == "restoring" -> Box(Modifier.padding(pad)) {
                    LaunchedEffect(status.consecutive408, status.consecutive403) {
                        if (status.consecutive408 >= 2 || status.consecutive403 >= 1) {
                            withContext(Dispatchers.IO) {
                                runCatching { AyxGatewayConfig.sync(ctx, force = true) }
                            }
                        }
                    }
                    RestoringScreen(
                        gatewayDown = gatewayDownLong,
                        lastError = status.lastError,
                        remoteNote = status.remoteNote,
                        ipv4Only = status.ipv4Only,
                        onRetry = {
                            scope.launch {
                                val applied = withContext(Dispatchers.IO) {
                                    runCatching { AyxGatewayConfig.sync(ctx, force = true) }.getOrDefault(false)
                                }
                                val ok = GatewayClient.reconnect()
                                notify(
                                    if (applied) Lang.t("Applied latest server config & reconnecting…")
                                    else if (ok) Lang.t("Reconnecting…")
                                    else Lang.t("Could not reach gateway yet — retrying.")
                                )
                            }
                        },
                        onRestart = { SessionBackup.restartApp(ctx) },
                        onWebsiteLogin = websiteLoginAction,
                        onShareLoginLink = shareLoginLinkAction,
                        onCopyLoginLink = copyLoginLinkAction,
                        webLoginUrl = webLoginUrl,
                    )
                }
                // v204: website pairing portal (opt-in). webPairOpen shows the
                // portal screen; otherwise the default in-app QR. The existing
                // status poll flips status.registered on pair and the whole
                // branch unmounts to Home — no extra navigation needed.
                slotLink == "link" -> if (webPairOpen) Box(Modifier.padding(pad)) { WebsitePairScreen(
                    token = ayxInstallPrefs(ctx, "ayx_install").getString("access_token", null),
                    prefillNumber = ayxOwnPhoneE164(ctx) ?: "",
                    doPost = { p, b -> ayxInstallPost(p, ayxInstallPrefs(ctx, "ayx_install").getString("access_token", null), b) },
                    doGet = { p -> ayxInstallGet(p, ayxInstallPrefs(ctx, "ayx_install").getString("access_token", null)) },
                    doPair = { n, dn -> GatewayClient.pair(n, dn) },
                    getQrBytes = { GatewayClient.qrBytes() },
                    isRegistered = { GatewayClient.status().registered },
                    notify = { s -> notify(s) },
                    onBack = { webPairOpen = false }) } else Box(Modifier.padding(pad)) { LinkScreen(qr, status.pairingCode, needsRelink = status.needRelogin,
                    onPair = { n -> scope.launch { try { notify(Lang.t("code: ") + GatewayClient.pair(n)) } catch (e: Exception) { notify(Lang.f("pair error: %s", e.message)) } } },
                    onRefreshQr = { scope.launch { if (GatewayClient.reconnect(refreshQrOnly = true)) qr = null } },
                    onReset = { scope.launch {
                        if (GatewayClient.logout(onlyIfExpired = true)) {
                            withContext(Dispatchers.IO) { WebsiteLoginImport.cleanupAfterLogout(ctx) }
                            myJid = null
                            ChatCache.clear(ctx)
                            SessionMigration.purgePublic(ctx)
                        } else {
                            notify(Lang.t("Logout failed — gateway not responding, session not cleared"))
                        }
                    } },
                    onWebsitePair = { webPairOpen = true },
                    onWebsiteLogin = websiteLoginAction,
                        onShareLoginLink = shareLoginLinkAction,
                        onCopyLoginLink = copyLoginLinkAction,
                    webLoginUrl = webLoginUrl,
                    // v292: second-account link screen only — account 1 is
                    // linked (saved number), so there is an original account
                    // to go back to. First-time setup (active == "1", no
                    // saved number) gets no back button; back exits as before.
                    onBack = if (AccountStore.activeId() == "2" && AccountStore.numberFor("1") != null) ({ switchAccount("1") }) else null) }
                slotScreen == "settings" -> settingsPageState.SaveableStateProvider(slotPage) {
                    // Same header treatment as Home: the settings content
                    // records full-screen into the shared backdrop and the
                    // original top edge-blur strip runs over it, so every
                    // settings page (General, Appearance, AI, ...) gets the
                    // identical glass pill + header blur as Home. Blur
                    // radius/mask untouched — same values as the Home box.
                    // Content scrolls under the header; each page takes
                    // topInset as its first spacer instead of an outer pad.
                    // Exact Home top strip: same height, same
                    // header-background radius, same mask. No
                    // settings-only deep radius (user order: jo Home
                    // pe hai wahi har jagah).
                    val roundSet = AyxUiPrefs.roundActiveFor("settings")
                    val setCorner = AyxUiPrefs.cornerDp.intValue.dp
                    val setDark = MaterialTheme.colorScheme.surface.luminance() < 0.5f
                    val setTopH = WindowInsets.statusBars.asPaddingValues().calculateTopPadding() + 68.dp
                    val onSubSettings = slotPage != "home"
                    val activeSetBackdrop = if (!introVisible) (if (onSubSettings) settingsSubBackdrop else homeBackdrop) else null
                    Box(
                        Modifier
                            .fillMaxSize()
                            .background(if (roundSet) AyxUiPrefs.frameBg(setDark) else MaterialTheme.colorScheme.background)
                            .ayxEdgeBlurs(
                                topStripHeight = WindowInsets.statusBars.asPaddingValues().calculateTopPadding() + 78.dp,
                                topEnabled = !roundSet && ChatStyle.headerBackgroundBlurDp.value > 0 && !introVisible,
                                topMaxRadius = ayxHeaderBackgroundBlurRadiusDp(),
                                backdropState = activeSetBackdrop,
                                backdropCaptureEnabled = !roundSet && !introVisible &&
                                    (ChatStyle.headerBackgroundBlurDp.value > 0 ||
                                        ChatStyle.roundedBoxBlurDp.value > 0 ||
                                        AyxNaviSettings.liquidGlass.value),
                                backdropBackground = MaterialTheme.colorScheme.background,
                                freezeCapture = settingsSearchMode || screen != "settings" || slotPage != settingsPage,
                                sharedBackdrop = !onSubSettings,
                            ),
                    ) {
                    Box(
                        Modifier
                            .fillMaxSize()
                            .then(
                                if (roundSet) Modifier
                                    .padding(top = setTopH)
                                    .clip(RoundedCornerShape(topStart = setCorner, topEnd = setCorner))
                                    .background(if (setDark) AyxUiPrefs.activePalette().sheet else MaterialTheme.colorScheme.background)
                                else Modifier
                            )
                            .padding(bottom = pad.calculateBottomPadding())
                    ) {
                        SettingsScreen(status, settings, page = slotPage, onPage = { settingsPage = it }, wallpaperVersion = wallpaperVersion,
                            topInset = if (roundSet) 6.dp else pad.calculateTopPadding(),
                            settingsListState = homeSettingsListState,
                            onApiSaved = { settings = it },
                            onToggle = { patch -> scope.launch { runCatching { GatewayClient.patchSettings(patch) }.onSuccess { settings = it }.onFailure { notify(Lang.t("save failed: ") + (it.message ?: Lang.t("gateway busy"))) } } },
                            onRules = { r -> scope.launch { runCatching { GatewayClient.setRules(r) }.onSuccess { settings = it }.onFailure { notify(Lang.t("save failed: ") + (it.message ?: Lang.t("gateway busy"))) } } },
                            onLogout = { scope.launch {
                                if (GatewayClient.logout()) {
                                    withContext(Dispatchers.IO) { WebsiteLoginImport.cleanupAfterLogout(ctx) }
                                    myJid = null
                                    ChatCache.clear(ctx)
                                    SessionMigration.purgePublic(ctx)
                                    notify(Lang.t("logged out"))
                                } else {
                                    notify(Lang.t("Logout failed — gateway not responding, session not cleared"))
                                }
                            } }, ctx = ctx,
                            onPickWallpaper = { launchWallpaperPicker("image/*") },
                            onRemoveWallpaper = { File(ctx.filesDir, "wallpaper.jpg").delete(); loadWallpaper(); wallpaperVersion++; notify(Lang.t("wallpaper removed")) },
                            onPickPhoto = { launchProfilePicPicker("image/*") },
                            onSaveName = { n -> scope.launch { runCatching { GatewayClient.setProfileName(n) }.onSuccess { persistProfileMeta(name = n); notify(Lang.t("name updated")) }.onFailure { notify(Lang.f("name: %s", it.message)) } } },
                            dpCache = dpCache,
                            messages = messages,
                            onOpenAyxChat = { openChat = AyxSync.AYX_ADMIN_SENDER; settingsPage = "home"; screen = "chats" },
                            onOpenSearch = { settingsSearchMode = true })
                    }
                    }
                }
                slotScreen == "newchat" -> {
                    val roundNew = AyxUiPrefs.roundActiveFor("newchat")
                    val newCorner = AyxUiPrefs.cornerDp.intValue.dp
                    val newDark = MaterialTheme.colorScheme.surface.luminance() < 0.5f
                    val newTopH = WindowInsets.statusBars.asPaddingValues().calculateTopPadding() + 68.dp
                    Box(
                        Modifier
                            .fillMaxSize()
                            .then(if (roundNew) Modifier.background(AyxUiPrefs.frameBg(newDark)) else Modifier)
                            .ayxEdgeBlurs(
                                topStripHeight = WindowInsets.statusBars.asPaddingValues().calculateTopPadding() + 78.dp,
                                topEnabled = !roundNew && ChatStyle.headerBackgroundBlurDp.value > 0 && !introVisible,
                                topMaxRadius = ayxHeaderBackgroundBlurRadiusDp(),
                                backdropState = if (!introVisible) newChatBackdrop else null,
                                backdropCaptureEnabled = !roundNew && !introVisible &&
                                    (ChatStyle.headerBackgroundBlurDp.value > 0 ||
                                        ChatStyle.roundedBoxBlurDp.value > 0 ||
                                        AyxNaviSettings.liquidGlass.value),
                                backdropBackground = MaterialTheme.colorScheme.background,
                                freezeCapture = screen != "newchat",
                            ),
                    ) {
                        Box(
                            Modifier
                                .fillMaxSize()
                                .then(
                                    if (roundNew) Modifier
                                        .padding(top = newTopH)
                                        .clip(RoundedCornerShape(topStart = newCorner, topEnd = newCorner))
                                        .background(if (newDark) AyxUiPrefs.activePalette().sheet else MaterialTheme.colorScheme.background)
                                    else Modifier
                                )
                        ) {
                            NewChatScreen(
                                deviceContacts, contactsLoading, dpCache,
                                onPickNumber = { num ->
                                    newChatSearchMode = false
                                    newChatSearchQuery = ""
                                    openChat = num + "@s.whatsapp.net"
                                    screen = "chats"
                                },
                                searchQuery = newChatSearchQuery,
                                topPadding = if (roundNew) 10.dp else pad.calculateTopPadding(),
                                bottomPadding = pad.calculateBottomPadding() + 20.dp,
                            )
                        }
                    }
                }
                slotScreen == "profile" -> Box(
                    Modifier.fillMaxSize().ayxEdgeBlurs(
                        topStripHeight = WindowInsets.statusBars.asPaddingValues().calculateTopPadding() + 78.dp,
                        topEnabled = ChatStyle.headerBackgroundBlurDp.value > 0 && !introVisible,
                        topMaxRadius = ayxHeaderBackgroundBlurRadiusDp(),
                        backdropState = if (!introVisible) homeBackdrop else null,
                        backdropCaptureEnabled = !introVisible &&
                            (ChatStyle.headerBackgroundBlurDp.value > 0 ||
                                ChatStyle.roundedBoxBlurDp.value > 0 ||
                                AyxNaviSettings.liquidGlass.value),
                        backdropBackground = MaterialTheme.colorScheme.background,
                        freezeCapture = screen != "profile",
                    ),
                ) {
                    LaunchedEffect(Unit) {
                        val info = GatewayClient.getMeInfo()
                        if (info != null) {
                            if (info.hasDp != null) profileHasDp = info.hasDp
                            // Blank About bhi persist: remote clear/expire
                            // local me reflect ho, purana note wapas na aaye.
                            persistProfileMeta(
                                name = info.name.trim().takeIf { it.isNotBlank() },
                                note = info.about.trim(),
                            )
                        }
                    }
                    ProfileScreen(
                        myJid = myJid,
                        savedName = savedProfileName,
                        savedNote = savedProfileAbout,
                        dpUploading = profileDpUploading,
                        dpVersion = profileDpVersion,
                        hasDp = profileHasDp,
                        dpCache = dpCache,
                        topPadding = pad.calculateTopPadding(),
                        bottomPadding = pad.calculateBottomPadding() + 20.dp,
                        onPickPhoto = { launchProfilePicPicker("image/*") },
                        onRemovePhoto = { removeProfileDp() },
                        onSaveName = { n -> scope.launch { runCatching { GatewayClient.setProfileName(n) }.onSuccess { persistProfileMeta(name = n); notify(Lang.t("name updated")) }.onFailure { notify(Lang.f("name: %s", it.message)) } } },
                        onSaveNote = { bio ->
                            scope.launch {
                                runCatching { GatewayClient.setProfileBio(bio) }
                                    .onSuccess { synced ->
                                        // Sirf asal sync par persist + success
                                        // toast. Pehle fail par bhi local save
                                        // ho jata tha — app me note dikhta,
                                        // WhatsApp par nahi.
                                        if (synced) {
                                            persistProfileMeta(note = bio)
                                            notify(if (bio.isBlank()) Lang.t("Note cleared") else Lang.t("Note updated"))
                                        } else {
                                            notify(Lang.t("Note sync nahi hua, dobara try karo"))
                                        }
                                    }
                                    .onFailure {
                                        notify(Lang.f("Note sync nahi hua: %s", it.message ?: Lang.t("error")))
                                    }
                            }
                        },
                    )
                }
                else -> {
                    val homeTopBlurH = WindowInsets.statusBars.asPaddingValues().calculateTopPadding() + 78.dp
                    val homeBotBlurH = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding() + 98.dp
                    // Three independent Style Blur strengths: header
                    // background (original full-width progressive top
                    // gradient, matching the individual chat header's
                    // status-bar inset + 78.dp coverage), rounded box
                    // (the pills themselves, sampled from this capture)
                    // and navigation (capsule + original mirrored bottom
                    // gradient). Capture runs
                    // when ANY visible effect needs it; each effect can be
                    // Off without disabling the others. Top stays enabled
                    // on Settings so its name header has the same blur;
                    // bottom/Navi hide there. Recording pauses while a
                    // chat covers Home. backdropBackground is the opaque
                    // Scaffold background: drawn outside this recording,
                    // and without it inside, the blurred strip/pill slice
                    // stayed semi-transparent and sharp chat
                    // names/messages/DPs bled through the header.
                    val roundHome = AyxUiPrefs.roundActiveFor("home")
                    val homeCorner = AyxUiPrefs.cornerDp.intValue.dp
                    val homeDark = MaterialTheme.colorScheme.surface.luminance() < 0.5f
                    val homeTopH = WindowInsets.statusBars.asPaddingValues().calculateTopPadding() + 68.dp
                    Box(
                        Modifier
                            .fillMaxSize()
                            .then(if (roundHome) Modifier.background(AyxUiPrefs.frameBg(homeDark)) else Modifier)
                            .ayxEdgeBlurs(
                                topStripHeight = homeTopBlurH,
                                topEnabled = !roundHome && ChatStyle.headerBackgroundBlurDp.value > 0 && !introVisible,
                                topMaxRadius = ayxHeaderBackgroundBlurRadiusDp(),
                                bottomStripHeight = homeBotBlurH,
                                bottomEnabled = !roundHome && ChatStyle.navigationBlurDp.value > 0 && !introVisible,
                                bottomOverlayEnabled = !settingsApproaching,
                                bottomMaxRadius = ayxNavigationBlurRadiusDp(),
                                bottomCenterFromBottom = if (activeNaviStyle == "new") {
                                    homeBotBlurH - 66.5.dp
                                } else {
                                    homeBotBlurH - 69.dp
                                },
                                bottomBoxEdgeOffset = if (activeNaviStyle == "new") 19.5.dp else 17.dp,
                                backdropState = if (!introVisible) homeBackdrop else null,
                                backdropCaptureEnabled = !roundHome && !introVisible &&
                                    (ChatStyle.headerBackgroundBlurDp.value > 0 ||
                                        ChatStyle.roundedBoxBlurDp.value > 0 ||
                                        ChatStyle.navigationBlurDp.value > 0 ||
                                        AyxNaviSettings.liquidGlass.value),
                                backdropBackground = MaterialTheme.colorScheme.background,
                                freezeCapture = homeCaptureFrozen || openChat != null || settingsSearchMode || screen == "settings" || slotScreen != "chats",
                                sharedBackdrop = true,
                            ),
                    ) {
                    Box(
                        Modifier
                            .fillMaxSize()
                            .then(
                                if (roundHome) Modifier
                                    .padding(top = homeTopH)
                                    .clip(RoundedCornerShape(topStart = homeCorner, topEnd = homeCorner))
                                    .background(if (homeDark) AyxUiPrefs.activePalette().sheet else MaterialTheme.colorScheme.background)
                                else Modifier
                            )
                    ) {
                    ChatsWithStatus(homeRows, allStatuses, dpCache, searchQuery, chatsPage, topInset = if (roundHome) 6.dp else pad.calculateTopPadding(),
                    ayxSnippet = ayxSnippet,
                    navStyle = activeNaviStyle,
                    settingsStatus = status,
                    onOpenSettingsPage = { sub ->
                        settingsPage = sub
                        screen = "settings"
                    },
                    onOpenSettingsSearch = { settingsSearchMode = true },
                    listPresence = listPresence,
                    beyondViewport = if (bootQuietDone) 1 else 0,
                    paused = openChat != null,
                    onPagerScrollingChange = { homePagerScrolling = it },
                    onPagerPositionChange = { homePagerPosition.floatValue = it },
                    searchMode = searchMode,
                    onSearchQuery = { searchQuery = it },
                    chatListState = homeChatListState,
                    statusListState = homeStatusListState,
                    settingsListState = homeSettingsListState,
                    updateBlur = updateBlur,
                    pickerOpen = statusPickerOpen,
                    onPageChange = { chatsPage = it },
                    onLoadStatuses = {
                        val now = System.currentTimeMillis()
                        if (now - lastStatusesFetchAt >= 2800L) {
                            lastStatusesFetchAt = now
                            AyxSync.foregroundSync(ctx)
                            scope.launch {
                                val fresh = GatewayClient.getStatuses()
                                statuses = withContext(Dispatchers.Default) {
                                    if (fresh.isNotEmpty()) StatusData.merge(fresh) else StatusData.load()
                                }
                                StatusMediaCache.prefetch(ctx, statuses)
                                launch { prewarmTopStatusBitmaps(ctx, statuses) }
                            }
                        }
                    },
                    onOpenStatus = { st ->
                        // v290: clear any status-reply preview target — a tap
                        // on the status list opens the sender's first unseen
                        // (existing behaviour), not a stale preview id.
                        storyStatusId = null
                        if (StatusFlags.isLocked(st.sender)) {
                            val km = ctx.getSystemService(KeyguardManager::class.java)
                            if (km != null && km.isKeyguardSecure) { pendingStatusOpen = st.sender; launchStatusUnlock(km.createConfirmDeviceCredentialIntent("Unlock status", "Verify to view this status")) }
                            else storyView = st.sender
                        } else storyView = st.sender
                    },
                    onOpenMyStatusSheet = { showMyStatusSheet = true },
                    onAddStatus = { ensureContacts(); statusPickerOpen = true },
                    onToggleStatusReveal = {
                        if (StatusFlags.reveal) StatusFlags.reveal = false
                        else {
                            val km = ctx.getSystemService(KeyguardManager::class.java)
                            if (km != null && km.isKeyguardSecure) launchStatusRevealUnlock(km.createConfirmDeviceCredentialIntent("Show hidden statuses", "Verify to reveal"))
                            else StatusFlags.reveal = true
                        }
                    },
                    onToggleChatReveal = {
                        if (ChatFlags.reveal) ChatFlags.reveal = false
                        else {
                            val km = ctx.getSystemService(KeyguardManager::class.java)
                            if (km != null && km.isKeyguardSecure) launchRevealUnlock(km.createConfirmDeviceCredentialIntent("Show hidden chats", "Verify to reveal"))
                            else ChatFlags.reveal = true
                        }
                    },
                    onDelete = { jid ->
                        if (jid == AyxSync.AYX_ADMIN_SENDER) {
                            notify(Lang.t("AyX support chat cannot be deleted"))
                        } else {
                            PinnedStore.unpinChat(jid)
                            PinnedStore.unpinAllMessages(jid)
                            DeletedMsgs.clearChat(ctx, jid)
                            messages = messages.filterNot { it.chat == jid }
                            chats = chats.filterNot { it.jid == jid }
                            scope.launch {
                                GatewayClient.deleteChat(jid)
                                messages = GatewayClient.getMessages()
                                chats = GatewayClient.getChats()
                            }
                        }
                    },
                    clearedUnread = clearedUnread,
                    onOpen = { jid ->
                        if (ChatFlags.locked[jid] == true) {
                            val km = ctx.getSystemService(KeyguardManager::class.java)
                            if (km != null && km.isKeyguardSecure) {
                                pendingLockOpen = jid
                                launchUnlock(km.createConfirmDeviceCredentialIntent("Unlock chat", "Verify to open this chat"))
                            } else openChat = jid
                        } else openChat = jid
                    })
                    }
                    }
                }
            }
            }
            // Settings search results: tap a result to jump straight to
            // that settings page.
            // Device-settings style: ONE single search screen. The
            // overlay is full-size and opaque from the very top (the
            // old top padding left a gap where the Settings title /
            // content showed behind the search pill = "double
            // screen"), and it appears instantly with no fade/slide
            // revealing the page underneath.
            AnimatedVisibility(
                visible = settingsSearchMode && (settingsApproaching || screen == "settings"),
                enter = EnterTransition.None,
                exit = ExitTransition.None,
                modifier = Modifier.fillMaxSize(),
            ) {
                val kb = LocalSoftwareKeyboardController.current
                Box(
                    Modifier.fillMaxSize().ayxEdgeBlurs(
                        topStripHeight = WindowInsets.statusBars.asPaddingValues().calculateTopPadding() + 78.dp,
                        topEnabled = ChatStyle.headerBackgroundBlurDp.value > 0 && !introVisible,
                        topMaxRadius = ayxHeaderBackgroundBlurRadiusDp(),
                        backdropState = if (!introVisible) homeBackdrop else null,
                        backdropCaptureEnabled = !introVisible &&
                            (ChatStyle.headerBackgroundBlurDp.value > 0 ||
                                ChatStyle.roundedBoxBlurDp.value > 0 ||
                                AyxNaviSettings.liquidGlass.value),
                        backdropBackground = MaterialTheme.colorScheme.background,
                    ),
                ) {
                SettingsSearchResults(
                    settingsSearchQuery,
                    topInset = pad.calculateTopPadding() + 8.dp,
                ) { page, highlight ->
                    kb?.hide()
                    settingsSearchJump = true
                    settingsSearchMode = false
                    settingsSearchQuery = ""
                    // Tap a result -> straight to that setting, with
                    // the exact row highlighted ("ye raha") like
                    // Android device settings.
                    SettingsSearchHighlight.key = highlight
                    settingsPage = page
                    screen = "settings"
                }
                }
            }
}
