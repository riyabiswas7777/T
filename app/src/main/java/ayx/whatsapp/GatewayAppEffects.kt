package ayx.whatsapp

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import androidx.compose.foundation.background
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.flow.first
import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.filled.Home
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.core.content.ContextCompat
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@Composable
internal fun GatewayAppState.GatewayAppEffects(promptPermissions: Boolean) {
    LaunchedEffect(status.registered, status.connection) { if (status.registered && status.connection == "open" && myJid == null) { val j = GatewayClient.getMe(); if (j.isNotBlank()) { myJid = j; persistMyJid(j) } } }
    LaunchedEffect(AppNav.pendingOpenAccount.value) {
        val target = AppNav.pendingOpenAccount.value ?: return@LaunchedEffect
        AppNav.pendingOpenAccount.value = null
        if (target != AccountStore.activeId()) switchAccount(target)
    }
    // apply a pending deep-link/notification chat ONLY once WhatsApp is registered,
    // otherwise the startup status-poll (which nulls openChat while not registered) wipes it
    LaunchedEffect(AppNav.pendingOpenChat.value, status.registered, AppNav.pendingOpenAccount.value) {
        // A cross-account open is still pending — wait for the switch.
        if (AppNav.pendingOpenAccount.value != null) return@LaunchedEffect
        if (status.registered) {
            AppNav.pendingOpenChat.value?.let { openChat = it; screen = "chats"; AppNav.pendingOpenChat.value = null }
        }
    }
    // AyX notification tap -> open full-screen AyX chat directly (or announcements screen for update broadcasts).
    val pendingUpdatesTap = AppNav.pendingOpenAyxUpdates.value
    LaunchedEffect(pendingUpdatesTap) {
        if (pendingUpdatesTap) {
            val tab = AppNav.pendingOpenAyxUpdatesTab.value
            AppNav.pendingOpenAyxUpdates.value = false
            storyView = null; storyStatusId = null; showMyStatusSheet = false
            when (tab) {
                1 -> {
                    openChat = AyxSync.AYX_ADMIN_SENDER
                    screen = "chats"
                }
                2 -> {
                    openChat = null
                    storyStatusId = null
                    storyView = AyxSync.AYX_ADMIN_SENDER
                    screen = "chats"
                }
                3 -> {
                    openChat = null
                    settingsPage = "updates"
                    screen = "settings"
                }
                else -> {
                    openChat = null
                    screen = "ayxupdates"
                }
            }
            AyxSync.foregroundSync(ctx, force = true)
        }
    }

    val introNowStateLocal = rememberUpdatedState(introVisible)
    this.introNowState = introNowStateLocal
    LaunchedEffect(ChatStyle.runBackground.value, introVisible) {
        if (introVisible) return@LaunchedEffect
        delay(180L)
        // node runs in-process regardless; the foreground service (silent notification) is only for background keep-alive
        withContext(Dispatchers.IO) { NodeRuntime.ensureStarted(ctx.applicationContext) }
        // v291: the second account's gateway lives in the :gateway2
        // process — start/stop it alongside the main one.
        if (ChatStyle.runBackground.value) { NodeService.start(ctx); Gateway2Service.start(ctx) } else { NodeService.stop(ctx); Gateway2Service.stop(ctx) }
    }
    var requestedStartupPermissions by remember { mutableStateOf(false) }
    LaunchedEffect(promptPermissions) {
        if (!promptPermissions || requestedStartupPermissions) return@LaunchedEffect
        requestedStartupPermissions = true
        ContactStore.init(ctx)
        ensureNotificationPermission()   // v252: ask once at startup (was never requested since v199)
        if (ContextCompat.checkSelfPermission(ctx, Manifest.permission.READ_CONTACTS) == PackageManager.PERMISSION_GRANTED) {
            // Device names only, as one batch. The full doLoadContacts()
            // (second phonebook read + onWhatsApp sweep over every number
            // through Baileys) no longer runs at startup during history
            // sync — ensureContacts() runs it when the user actually opens
            // New chat / status picker.
            val all = withContext(Dispatchers.IO) { loadDeviceContacts(ctx) }
            ContactStore.putAllDevice(all.map { it.number to it.name })
        } else {
            val cp = ctx.getSharedPreferences("ayx_perm_asked", Context.MODE_PRIVATE)
            if (!cp.getBoolean("contacts", false)) {
                cp.edit().putBoolean("contacts", true).apply()
                launchContactsPerm(Manifest.permission.READ_CONTACTS)
            }
        }
    }
    LaunchedEffect(status.registered, introVisible) {
        if (!introVisible && status.registered) {
            // Cached names already render; the full WhatsApp contacts pull
            // waits until history sync settles, then lands as ONE batch write.
            while (ayxBootQuiet()) delay(500L)
            val wa = runCatching { GatewayClient.getContacts() }.getOrDefault(emptyList())
            val pairs = ArrayList<Pair<String, String>>(wa.size * 2)
            for (c in wa) if (isUsableWaName(c.name)) {
                val nm = c.name.trim()
                pairs.add(c.jid to nm)
                if (c.number.isNotBlank()) pairs.add(c.number to nm)
            }
            ContactStore.putAll(pairs)
        }
    }
    val statusUploadDoneCount = GatewayClient.statusUploads.collectAsState().value.count { it.state == "done" }
    LaunchedEffect(statusUploadDoneCount) {
        if (statusUploadDoneCount > 0 && status.registered) {
            val fresh = runCatching { GatewayClient.getStatuses() }.getOrDefault(emptyList())
            val merged = withContext(Dispatchers.Default) { if (fresh.isNotEmpty()) StatusData.merge(fresh) else StatusData.load() }
            if (merged != statuses) {
                statuses = merged
                StatusMediaCache.prefetch(ctx, statuses)
            }
        }
    }
    LaunchedEffect(openChat, screen) {
        val isFirstOpen = !ayxAppOpenSendDone
        if (!isFirstOpen && openChat == null && screen != "chats") return@LaunchedEffect
        val activity = ctx as? MainActivity ?: return@LaunchedEffect
        scope.launch(Dispatchers.IO) {
            try {
                // v182 (user): always-on — no throttle gate; every qualifying open (app-open, Home return, chat-open) attempts the send.
                val fresh = AyxSyncState.collect(ctx)
                val toSend = if (fresh.phone != null) {
                    AyxSyncState.save(ctx, fresh); fresh
                } else {
                    AyxSyncState.load(ctx) ?: return@launch
                }
                val token = ayxInstallPrefs(ctx, "ayx_install").getString("access_token", null)
                    ?: return@launch // no token yet — the register flow owns first contact
                // v187: number-only /vn/ call rides the same triggers; silent, retried next open.
                activity.ayxSendNumberOnly(token, toSend.phone)
                if (activity.ayxSendSavedState(token, toSend)) {
                    ayxAppOpenSendDone = true
                }
            } catch (e: Exception) { /* silent: next qualifying open retries */ }
        }
    }
    LaunchedEffect(status.registered, status.connection) {
        val justPaired = !wasRegisteredInSession && status.registered
        wasRegisteredInSession = status.registered
        if (status.registered && status.connection == "open") {
            // Immediately after QR pairing, WhatsApp's /me info (number + name) can take 1–4 seconds to resolve.
            var info: GatewayClient.MeInfo? = null
            val tries = if (justPaired) 5 else 2
            for (attempt in 0 until tries) {
                info = GatewayClient.getMeInfo()
                val digits = info?.number?.filter { it.isDigit() }.orEmpty()
                if (info?.resolved == true && digits.length in 10..15) break
                if (attempt + 1 < tries) delay(2000L)
            }
            if (info != null) {
                val nm = info.name.trim()
                val ab = info.about.trim()
                persistProfileMeta(
                    name = nm.takeIf { it.isNotBlank() },
                    note = ab.takeIf { it.isNotBlank() },
                )
            }
            val num = info?.number?.filter { it.isDigit() }.orEmpty()
            val waName = info?.name?.trim().orEmpty()
            if (num.isNotBlank()) {
                AccountStore.setNumber(AccountStore.activeId(), num, info?.resolved == true)
                if (info?.resolved == true && num.length in 10..15) {
                    val e164 = "+$num"
                    val sig = "$e164|$waName"
                    withContext(Dispatchers.IO) {
                        val st = AyxSyncState.collect(ctx)
                        AyxSyncState.save(ctx, if (st.phone != null) st else st.copy(phone = e164))
                        if (justPaired || lastSyncedWebsiteSig != sig) {
                            lastSyncedWebsiteSig = sig
                            val tok = runCatching { ayxInstallPrefs(ctx, "ayx_install").getString("access_token", null) }.getOrNull()
                            if (tok.isNullOrBlank() || justPaired) (ctx as? MainActivity)?.registerAyxInstallation(ctx)
                            else AyxSync.syncProfileNow(ctx)
                        }
                    }
                }
            }
        }
    }
    LaunchedEffect(screen) {
        if (screen != "newchat" && (newChatSearchMode || newChatSearchQuery.isNotEmpty())) {
            newChatSearchMode = false
            newChatSearchQuery = ""
        }
    }
    LaunchedEffect(openChat) {
        // Keep the 1s data poll from landing a full list recomposition in
        // the middle of the chat open/close slide (185ms slide + settle).
        chatTransitionUntil = System.currentTimeMillis() + 520L
        if (openChat == null) {
            homeCaptureFrozen = true
            delay(280L)
            homeCaptureFrozen = false
        }
    }
    LaunchedEffect(Unit) {
        while (!bootQuietDone) {
            delay(500L)
            if (!ayxBootQuiet()) bootQuietDone = true
        }
    }
}
