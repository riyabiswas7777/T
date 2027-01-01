package ayx.whatsapp

import android.content.Context
import android.graphics.BitmapFactory
import android.os.Build
import android.widget.Toast
import androidx.compose.foundation.background
import kotlinx.coroutines.flow.first
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Block
import androidx.compose.material.icons.filled.Sync
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Chat
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.draw.blur
import androidx.compose.ui.graphics.asImageBitmap
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONObject

internal suspend fun GatewayAppState.runGatewayAppSyncLoop() = coroutineScope {
        while (introNowState.value) delay(60L)
        delay(160L)
        var toldRelogin = false
        var lastFetchedDataRev = -1   // v304: gateway data revision of the last messages/chats fetch (see the dataRev gate below)
        var lastContactsSyncAt = 0L
        var lastDataFetchAt = 0L
        var lastFullFetchAt = 0L
        var lastStatusFetchAt = 0L
        var lastCacheSaveAt = 0L
        var lastQueueFlushAt = 0L
        var prevConnection = ""
        var unreachableSince = 0L   // v198: start of the current unbroken "gateway unreachable" window
        var autoRestartDone = false // v236: auto-restart once when gateway down >45s (v195 gate blocks in-process restart)
        while (true) {
            try {
            val freshStatus = GatewayClient.status()
            // Block list gateway se sync: official WhatsApp se block/unblock
            // kiya ho to bhi banner yahan dikhe/hate. Purana gateway
            // (blockedKnown=false) local list nahi chhedta.
            if (freshStatus.reachable && freshStatus.blockedKnown) {
                val gwBlocked = freshStatus.blocked.toSet()
                if (gwBlocked != blockedJids) {
                    blockedJids = gwBlocked
                    blkPrefs.edit().putStringSet("blocked", gwBlocked).apply()
                }
            }
            AyxStartupSyncGate.noteStatus(freshStatus.dataRev, freshStatus.registered)
            if (freshStatus != status) status = freshStatus
            AyxKeepAlive.updateStatusText(null, when {
                status.accountRestricted -> "Account in review — not connected"
                status.connection == "open" && status.registered -> "Connected"
                status.needRelogin -> "Please login again"
                else -> "Reconnecting…"
            })
            if (!status.reachable && NodeRuntime.isNodeDead()) {
                // Node mar chuka hai: is process me QR kabhi nahi aayega,
                // website import bhi bind nahi hoga (video bug: Connecting
                // atka, Login done ke baad bhi Not linked OFFLINE).
                // WebLoginGuard ke peeche 45s/10min wait hi asal wajah tha.
                // Session/claim disk par safe hai, fresh process auto
                // bind karega. 8s grace, 2min me ek hi restart.
                if (unreachableSince == 0L) unreachableSince = System.currentTimeMillis()
                val deadMs = System.currentTimeMillis() - unreachableSince
                gatewayDownLong = deadMs >= 8_000L
                val recPrefs = ctx.getSharedPreferences("ayx_gateway_recovery", Context.MODE_PRIVATE)
                if (deadMs >= 8_000L && !autoRestartDone &&
                    System.currentTimeMillis() - recPrefs.getLong("last_auto_restart_at", 0L) >= 120_000L) {
                    autoRestartDone = true
                    recPrefs.edit().putLong("last_auto_restart_at", System.currentTimeMillis()).apply()
                    withContext(Dispatchers.Main) {
                        try {
                            if (AccountStore.activeId() == "2") Gateway2Service.start(ctx) else SessionBackup.restartApp(ctx)
                        } catch (_: Exception) {}
                    }
                }
            } else if (!status.reachable && (NodeRuntime.isBooting() || WebLoginGuard.active())) {
                // Fresh install extraction chal raha hai — gateway dead
                // nahi hai. Down-timer shuru hi mat karo, warna 45s par
                // auto-restart extraction ko beech me maar ke har boot
                // par zero se extraction wala loop bana deta tha.
                unreachableSince = 0L
                gatewayDownLong = false
            } else if (!status.reachable) {
                if (unreachableSince == 0L) unreachableSince = System.currentTimeMillis()
                val downMs = System.currentTimeMillis() - unreachableSince
                gatewayDownLong = downMs >= 20_000L
                // Gateway down (Node dead / still starting) — ask the
                // ACTIVE account's gateway to start. v195: if Node already
                // ran and exited in THIS process, ensureStarted() is a
                // deliberate no-op (a second nativeStart in one process
                // asserts and kills the app); revival then needs a fresh
                // process (app relaunch / restart alarm), so this loop just
                // keeps reporting unreachable until then. For account 2 the
                // start is re-delivered to the :gateway2 process, whose
                // own guard kills a dead-node process so it restarts fresh.
                withContext(Dispatchers.IO) { ensureActiveGateway(ctx.applicationContext) }
                // v236: if gateway down >45s, the v195 gate is blocking — auto-restart
                // the app ONCE (fresh process). Prevents the stuck "gateway isn't
                // responding" screen. Reset when gateway recovers.
                // v291: for account 2 the restart is the :gateway2 service,
                // not the main app — restarting the main app cannot revive
                // a gateway that lives in another process.
                // Persisted guard: autoRestartDone memory me tha, har
                // restart par reset — gateway phir 45s down, phir
                // restart, loop kabhi band nahi hota tha. Ab last
                // auto-restart disk par hai: 10 min me dusra nahi,
                // gateway ek baar reachable hote hi guard saaf.
                val recPrefs = ctx.getSharedPreferences("ayx_gateway_recovery", Context.MODE_PRIVATE)
                val lastAutoRestart = recPrefs.getLong("last_auto_restart_at", 0L)
                if (downMs >= 45_000L && !autoRestartDone && !WebLoginGuard.active() && System.currentTimeMillis() - lastAutoRestart >= 600_000L) {
                    autoRestartDone = true
                    recPrefs.edit().putLong("last_auto_restart_at", System.currentTimeMillis()).apply()
                    withContext(Dispatchers.Main) {
                        try {
                            if (AccountStore.activeId() == "2") Gateway2Service.start(ctx) else SessionBackup.restartApp(ctx)
                        } catch (_: Exception) {}
                    }
                }
            } else {
                unreachableSince = 0L; gatewayDownLong = false; autoRestartDone = false
                ctx.getSharedPreferences("ayx_gateway_recovery", Context.MODE_PRIVATE)
                    .edit().remove("last_auto_restart_at").apply()
            }
            if (status.needRelogin) {
                if (!toldRelogin) { toldRelogin = true; notify("Please login again") }
            } else toldRelogin = false
            if (!status.registered) {
                settingsLoaded = false
                // v304: the gateway dropped (or never came up) — its
                // dataRev restarts at 1 on the next boot, so forget the
                // last fetched rev: the next registration must fetch
                // fresh instead of trusting a rev that may collide with
                // the new process's numbering.
                lastFetchedDataRev = -1
                // v304: only kick out of an open chat when the session is
                // truly dead (needRelogin) or truly unlinked (gateway up
                // and answering, but no pairing and no cache). A transient
                // "not registered yet" during boot/restore — with cached
                // content — must NOT close the chat the user is reading.
                // (Uses isSessionActiveNow(), the live value: the plain
                // isSessionActive val would be a stale closure here.)
                if (openChat != AyxSync.AYX_ADMIN_SENDER && (status.needRelogin || (!isSessionActiveNow() && status.reachable))) openChat = null
                // v149: is a paired session saved in the private auth dir?
                // (creds.me present — the only trustworthy pairing signal;
                // creds.registered stays false on real paired logins.) While
                // one is saved, the gateway is merely booting/restoring: the
                // UI shows the restoring state and we never chase a QR —
                // Baileys holding creds.me emits none, so the old code spun
                // on "Generating QR…" forever for exactly these users.
                localPaired = withContext(Dispatchers.IO) { localPairedSession(ctx, AccountStore.active().authDir) }
                // needRelogin par bhi fresh QR fetch karo: purana gate
                // QR band karke unlink screen ko khali kar deta tha.
                if (status.hasQr) {
                    val b = GatewayClient.qrBytes()
                    if (b != null) {
                        val h = b.contentHashCode()
                        if (qr == null || h != lastQrHash) BitmapFactory.decodeByteArray(b, 0, b.size)?.let { qr = it.asImageBitmap(); lastQrHash = h }
                    } // fetch fail par purana QR rakho (flicker/gayab na ho), agla poll fresh layega
                } else qr = null
            } else {
                localPaired = true
                qr = null; lastQrHash = 0
                if (!settingsLoaded) {
                    runCatching { GatewayClient.getSettings() }.onSuccess {
                        settings = it
                        settingsLoaded = true
                        // keep the download-link auto-reply fed from the encrypted AyxHere store (single source of truth)
                        runCatching { GatewayClient.patchSettings(JSONObject().put("ayxDownloadUrl", AyxHere.githubReleases).put("ayxShareMsg", AyxHere.shareMsg)) }
                    }
                }
                // v148: the session is NEVER copied out of the private auth
                // dir — the old Download/WhatsAyX/session backup is abolished.
                // v304: dataRev gate — fetch messages/chats ONLY when the
                // gateway's data actually changed (its /status dataRev
                // moved), or the revision is unknown (0 = gateway
                // predates dataRev), or a list is empty (self-heal after
                // a failed fetch / genuinely empty account). The status
                // poll already runs every second; re-fetching + re-parsing
                // both lists every second was the restart lag. The
                // v302 assign-only-on-change check stays inside the gate;
                // the cache save, optimistic cleanup and send-queue flush
                // below stay OUTSIDE it (they run every cycle).
                // Messages + full chat list fetched IN PARALLEL (they were serial,
                // doubling the poll cycle and delaying tick updates after sends).
                // Chat-list failure must never kill the poll; the last good list persists.
                // Sync-quiet coalescing: during the 1-2 min history sync
                // dataRev moves every second, and every fetch assigns new
                // lists -> home-rows rebuild + chat-list recompose + blur
                // redraw on top of Node/Baileys CPU. While sync is landing,
                // fetch data at most once per 5s (latest rev is picked up
                // next cycle; nothing is lost). The moment dataRev is
                // stable, normal 1s live behaviour resumes.
                // Open chat = live priority: boot-quiet / transition gate
                // kabhi message ko notification se peeche nahi rakhega.
                val interactionBusy = openChat == null && (homePagerScrolling ||
                    System.currentTimeMillis() < chatTransitionUntil)
                val fetchDue = !interactionBusy &&
                    (openChat != null || !ayxBootQuiet() || chats.isEmpty() || messages.isEmpty() || statuses.isEmpty() ||
                    System.currentTimeMillis() - lastDataFetchAt >= 3_000L)
                if (fetchDue && (status.dataRev == 0 || status.dataRev != lastFetchedDataRev || chats.isEmpty() || messages.isEmpty())) {
                    lastDataFetchAt = System.currentTimeMillis()
                    // Incremental: full 2000-message feed har second parse
                    // karna hi chat delay tha (notification pehle, chat
                    // baad me). Recent window merge karo, full sirf 30s me ek baar.
                    val nowFetch = System.currentTimeMillis()
                    val incremental = messages.isNotEmpty() && chats.isNotEmpty() &&
                        nowFetch - lastFullFetchAt < 30_000L
                    if (!incremental) lastFullFetchAt = nowFetch
                    val sinceTs = if (incremental) minOf(messages.maxOfOrNull { it.ts } ?: 0L, nowFetch) - 120_000L else 0L
                    val msgDeferred = async(Dispatchers.IO) {
                        if (incremental) GatewayClient.getMessagesSinceOrNull(sinceTs)
                        else GatewayClient.getMessagesOrNull()
                    }
                    val chatsDeferred = async(Dispatchers.IO) { GatewayClient.getChatsOrNull() }
                    // Statuses are NOT part of every dataRev fetch any more:
                    // on the Status page they refresh on open + every 5s
                    // there; from Home, at most every 20s during sync and
                    // every 10s after. Fetching + merging + persisting the
                    // full status list every second was pure startup load.
                    val statusFetchDue = status.registered && (chatsPage == statusPageIdx ||
                        System.currentTimeMillis() - lastStatusFetchAt >= if (statuses.isEmpty()) 3_000L else if (ayxBootQuiet()) 10_000L else 10_000L)
                    if (statusFetchDue) lastStatusFetchAt = System.currentTimeMillis()
                    val statusesDeferred = if (statusFetchDue) async(Dispatchers.IO) { runCatching { GatewayClient.getStatuses() }.getOrNull() } else null
                    // v302: assign ONLY when the fetched data actually changed.
                    // The poll runs every second; the old code replaced both
                    // lists with brand-new instances on every cycle even when
                    // the content was identical, which forced remember() to
                    // rebuild the whole merged/sorted chat list and the
                    // LazyColumn to recompose every second — the restart lag
                    // and the "reload" feel. Msg/ChatInfo are data classes,
                    // so structural equality is a real content check; an
                    // unchanged fetch now skips the assignment entirely and
                    // the UI stays put while sync continues in the background.
                    // v308: a FAILED fetch (null) keeps the last good list and
                    // does NOT mark this dataRev as fetched, so the next cycle
                    // retries — live messages can no longer be lost to one
                    // timeout. An empty list is only accepted when the cache
                    // is also empty (genuinely no data).
                    val freshMsgs = msgDeferred.await()
                    if (freshMsgs != null && (freshMsgs.isNotEmpty() || messages.isEmpty())) {
                        val mergedMsgs = if (incremental && freshMsgs.isNotEmpty()) {
                            val byId = LinkedHashMap<String, GatewayClient.Msg>()
                            for (m in messages) byId[m.id ?: (m.chat + "|" + m.ts + "|" + m.text)] = m
                            for (m in freshMsgs) {
                                val k = m.id ?: (m.chat + "|" + m.ts + "|" + m.text)
                                val prev = byId[k]
                                byId[k] = if (prev != null && prev.deleted && !m.deleted) m.copy(deleted = true) else m
                            }
                            byId.values.sortedByDescending { it.ts }.take(2000)
                        } else freshMsgs
                        if (mergedMsgs != messages) {
                            if (!toastMsgSeeded) {
                                toastMsgSeeded = true
                                for (m in mergedMsgs) if (m.deleted && m.id != null) toastSeenDeletedIds.add(m.id)
                            } else if (AyxEventToastPrefs.deleteEnabled.value) {
                                val newlyDel = mergedMsgs.firstOrNull { m ->
                                    m.deleted && !m.fromMe && m.id != null && toastSeenDeletedIds.add(m.id) &&
                                        NotificationHelper.EventDedupe.markDeletedNew(m.id) &&
                                        AyxEventToastPrefs.matches(AyxEventToastPrefs.deleteAll.value, AyxEventToastPrefs.deleteJids.value, m.chat)
                                }
                                if (newlyDel != null) {
                                    val sender = ContactStore.nameFor(newlyDel.sender ?: newlyDel.chat)?.takeIf { it.isNotBlank() }
                                        ?: newlyDel.name.takeIf { it.isNotBlank() }
                                        ?: newlyDel.chat.substringBefore("@")
                                    AyxToast.show(ctx, Lang.f("%s deleted a message", sender), Toast.LENGTH_SHORT)
                                }
                            }
                            messages = mergedMsgs
                            ChatCache.seedMemoryFromGlobal(AccountStore.activeId(), mergedMsgs)
                        }
                    }
                    // Messages pehle assign (upar), chats/status baad me —
                    // heavy chat-list parse open chat ko delay nahi karega.
                    val freshChats = chatsDeferred.await()
                    val freshStatuses = statusesDeferred?.await()
                    if (freshChats != null && (freshChats.isNotEmpty() || chats.isEmpty()) && freshChats != chats) chats = freshChats
                    if (freshStatuses != null) {
                        // Merge + JSON persist off the main thread.
                        val mergedStatuses = withContext(Dispatchers.Default) {
                            if (freshStatuses.isNotEmpty()) StatusData.merge(freshStatuses) else StatusData.load()
                        }
                        if (mergedStatuses != statuses) {
                            if (!toastStatusSeeded) {
                                toastStatusSeeded = true
                                for (st in mergedStatuses) st.id?.let {
                                    toastSeenStatusIds.add(it)
                                    NotificationHelper.EventDedupe.seedStatus(it)
                                }
                            } else if (AyxEventToastPrefs.statusEnabled.value) {
                                // No foreground gate: outside the app this must
                                // still show (heads-up via notifyToastEvent).
                                // EventDedupe.markStatusNew below stops the
                                // NodeService background loop double-firing.
                                val newestSt = mergedStatuses.firstOrNull { st ->
                                    !st.mine && !st.deleted && st.id != null &&
                                        toastSeenStatusIds.add(st.id) &&
                                        NotificationHelper.EventDedupe.markStatusNew(st.id) &&
                                        AyxEventToastPrefs.matches(AyxEventToastPrefs.statusAll.value, AyxEventToastPrefs.statusJids.value, st.sender)
                                }
                                if (newestSt != null) {
                                    val nm = ContactStore.nameFor(newestSt.sender)?.takeIf { it.isNotBlank() }
                                        ?: newestSt.name.takeIf { it.isNotBlank() }
                                        ?: newestSt.sender.substringBefore("@")
                                    if (AyxAppState.isForeground) {
                                        AyxToast.show(ctx, Lang.f("%s posted a new status", nm), Toast.LENGTH_SHORT)
                                    } else {
                                        NotificationHelper.notifyToastEvent(ctx, nm, Lang.t("posted a new status"), accountId = AccountStore.activeId())
                                    }
                                }
                            }
                            statuses = mergedStatuses
                            // Boot-quiet: status media downloads wait; the
                            // Status page load prefetches when opened.
                            if (!ayxBootQuiet()) {
                                StatusMediaCache.prefetch(ctx, statuses)
                                launch { prewarmTopStatusBitmaps(ctx, statuses) }
                            }
                        }
                    }
                    syncPushNamesIntoStore(freshMsgs ?: emptyList(), freshChats ?: emptyList())
                    val nowMs = System.currentTimeMillis()
                    if (status.registered && !ayxBootQuiet() && (nowMs - lastContactsSyncAt >= 60_000L)) {
                        lastContactsSyncAt = nowMs
                        launch(Dispatchers.IO) {
                            val wa = runCatching { GatewayClient.getContacts() }.getOrDefault(emptyList())
                            if (wa.isNotEmpty()) {
                                val pairs = ArrayList<Pair<String, String>>(wa.size * 2)
                                for (c in wa) if (isUsableWaName(c.name)) {
                                    val nm = c.name.trim()
                                    pairs.add(c.jid to nm)
                                    if (c.number.isNotBlank()) pairs.add(c.number to nm)
                                }
                                ContactStore.putAll(pairs)
                            }
                        }
                    }
                    if (freshMsgs != null && freshChats != null) lastFetchedDataRev = status.dataRev
                }
                // v296: first chats fetch done — the home list is now
                // loaded for real, so "No chats yet" may show if it is
                // genuinely empty.
                ayxChatsFirstLoadDone.value = true
                // v297: first LIVE fetch done — the disk cache must never
                // overwrite this from now on. Persist the fresh lists
                // to the disk cache (throttled + off-main-thread inside
                // ChatCache.save) so the next cold start renders
                // instantly from disk instead of re-fetching.
                ayxPollLoaded = true
                val pollNow = System.currentTimeMillis()
                if (pollNow - lastCacheSaveAt >= 15_000L) {
                    lastCacheSaveAt = pollNow
                    ChatCache.save(ctx, AccountStore.activeId(), messages, chats)
                }
                if (optimistic.isNotEmpty()) {
                    optimistic.removeAll { opt -> messages.any { it.fromMe && it.chat == opt.chat && it.text == opt.text && it.ts >= opt.ts - 8000 } }
                }
                // Flush locally queued sends now that the socket is open.
                // Socket close->open transition par TURANT flush (throttle
                // nahi) — pehle reconnect ke baad bhi 3s tak message ruka
                // rehta tha. Steady state me throttled hi rakho.
                val justOpened = status.connection == "open" && prevConnection != "open"
                prevConnection = status.connection
                if (status.connection == "open" && (justOpened || pollNow - lastQueueFlushAt >= if (ayxBootQuiet()) 8_000L else 3_000L)) {
                    lastQueueFlushAt = pollNow
                    runCatching { GatewayClient.flushSendQueue(ctx) }
                        .onSuccess { delivered ->
                            if (delivered.isNotEmpty()) {
                                // The server echo now represents these —
                                // drop their optimistic bubbles so the
                                // same text is NEVER shown twice.
                                delivered.forEach { q ->
                                    optimistic.removeAll { it.chat == q.jid && it.text == q.text && it.ts == q.ts }
                                }
                                notify(Lang.f("%s queued message(s) sent", delivered.size))
                            }
                        }
                }
            }
            } catch (ce: kotlinx.coroutines.CancellationException) {
                throw ce
            } catch (_: Exception) {
            }
            delay(if (openChat != null) 300L else if (Build.VERSION.SDK_INT <= 30) 1500L else 1000L)
        }
}
