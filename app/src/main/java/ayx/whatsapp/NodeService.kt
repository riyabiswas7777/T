package ayx.whatsapp

import android.app.Service
import android.content.Context
import android.content.Intent
import android.net.wifi.WifiManager
import android.os.Build
import android.os.PowerManager
import android.util.Log
import android.os.IBinder
import android.graphics.BitmapFactory
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.delay
import java.net.HttpURLConnection
import java.net.URL
import org.json.JSONObject

/** v292: plain background service keeping the node process (and the WhatsApp socket) alive while the app runs. The "AyX running" foreground notice was removed on user order — no persistent notification anymore, so the gateway lives only while the app process lives.
 *
 * v306: FOREGROUND service again (user report 2026-11-19: notifications
 * only arrived after opening the app). The v292 design could not work on
 * modern Android: a plain background service dies with the process (swipe
 * / Doze / OEM cleaner), and on Android 12+ a dead background service
 * cannot restart itself — startService from the background throws, so the
 * START_STICKY / onDestroy / alarm paths below were best-effort at best
 * and the gateway stayed dead until the next manual app open. A
 * foreground service is the only normal-Android mechanism that keeps the
 * process (Node socket + the notification poll loop below) alive; the
 * notice is the quietest Android allows (IMPORTANCE_LOW, no sound, no
 * badge — see NotificationHelper.gatewayNotification).
 *
 * v307: plain background service AGAIN — final user decision 2026-11-19
 * 22:44 IST ("Dono hata de"): BOTH persistent notices removed, with the
 * delay trade-off explained and accepted. So v292's lifecycle is back,
 * but the alive-path is new: notifications are EVENT-DRIVEN (gateway
 * /events stream, see startNotifPolling) and instant while this process
 * lives. If the process is killed, notifications wait for the next app
 * open — that is the accepted consequence of this decision, not a bug.
 *
 * v317: foreground service AGAIN — user approval 2026-12-04 for 24hr
 * non-stop stability, with ONE silent notice (IMPORTANCE_MIN,
 * NotificationHelper.gatewayNotification, id 7301). The v307 order is
 * superseded: two notices never come back, but one quiet notice is what
 * keeps lmkd and the cached-binder kill away. */
class NodeService : Service() {
    private val errHandler = kotlinx.coroutines.CoroutineExceptionHandler { _, e ->
        Log.e(TAG, "uncaught service coroutine error: ${e.message}", e)
    }
    private val scope = CoroutineScope(Dispatchers.IO + SupervisorJob() + errHandler)
    override fun onBind(intent: Intent?): IBinder? = null

    // F2: keep CPU + WiFi alive while the Node socket runs. Without these,
    // Doze/screen-off can pause Node's keepalive timers, leaving a zombie
    // socket that still reports "open". WAKE_LOCK permission is in the manifest.
    private var wakeLock: PowerManager.WakeLock? = null
    private var wifiLock: WifiManager.WifiLock? = null

    override fun onCreate() {
        super.onCreate()
        ChatPhotos.init(applicationContext)
        SetName.init(applicationContext)
        ContactStore.init(applicationContext)
        GroupNameStore.init(applicationContext)
        AyxEventToastPrefs.init(applicationContext)
        AyxDeletedIndicatorPrefs.init(applicationContext)
        PartnerTrackerStore.init(applicationContext)
        scope.launch { ContactStore.ensureDeviceContactsLoaded(applicationContext) }
        runningInstance = this
        // Token pehle init: stream/poll request bina auth jaake 401
        // na khaye (token init race).
        GatewayAuth.init(applicationContext)
        NodeBridge.nativeInit(applicationContext)
        AyxHere.init(applicationContext)
        // v147: make sure gateway-process crashes are captured too, even
        // when the process was started by the service before any UI ran.
        CrashReporter.install(applicationContext)
        acquireLocks()
    }

    private fun acquireLocks() {
        try {
            if (wakeLock == null) {
                val pm = getSystemService(Context.POWER_SERVICE) as PowerManager
                wakeLock = pm.newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "AyXWhatsapp:NodeWakeLock")
                    .apply { setReferenceCounted(false) }
            }
            if (wakeLock?.isHeld == false) wakeLock?.acquire()
        } catch (e: Exception) {
            Log.w(TAG, "wakeLock acquire failed: ${e.message}")
        }
        try {
            if (wifiLock == null) {
                val wm = applicationContext.getSystemService(Context.WIFI_SERVICE) as WifiManager
                wifiLock = wm.createWifiLock(WifiManager.WIFI_MODE_FULL_HIGH_PERF, "AyXWhatsapp:NodeWifiLock")
                    .apply { setReferenceCounted(false) }
            }
            if (wifiLock?.isHeld == false) wifiLock?.acquire()
        } catch (e: Exception) {
            Log.w(TAG, "wifiLock acquire failed: ${e.message}")
        }
    }

    private fun releaseLocks() {
        try { if (wakeLock?.isHeld == true) wakeLock?.release() } catch (_: Exception) {}
        wakeLock = null
        try { if (wifiLock?.isHeld == true) wifiLock?.release() } catch (_: Exception) {}
        wifiLock = null
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        // v317: 24hr stability — the gateway runs as a foreground service
        // with ONE silent notice whenever "Run in background" is ON
        // (AyxKeepAlive.enterForeground: NotificationHelper
        // .gatewayNotification, id 7301, IMPORTANCE_MIN). A foreground
        // process is never "cached", so this stops both the lmkd SIGNALED
        // kills and the "excessive binder traffic while cached" kill.
        // Must run first: startForegroundService() requires startForeground
        // within 5 seconds. "Run in background" OFF remains the off-switch
        // (service stops, no notice). The Settings keep-alive toggle still
        // forces foreground on top via sync().
        val mustFg = intent?.getBooleanExtra(EXTRA_MUST_FOREGROUND, false) == true
        val keepAliveOn = AyxKeepAlive.enabled(this)
        if (runBackgroundOn()) {
            AyxKeepAlive.enterForeground(this)
        } else {
            AyxKeepAlive.sync(this)
            if (!keepAliveOn) {
                if (uploadInProgress) {
                    promoteUploadForeground()
                } else if (mustFg) {
                    // Honor startForegroundService() contract even if upload ended before onStartCommand ran.
                    promoteUploadForeground()
                    demoteForeground()
                } else {
                    demoteForeground()
                }
            }
        }
        // v317: the foreground service is back (see above) — the v307
        // "Dono hata de" order is superseded by the user's 2026-12-04
        // approval for 24hr non-stop stability with ONE silent notice.
        // While the process lives, the event-driven notification path is
        // instant; the foreground service is what keeps the process
        // living, so notifications no longer wait for the next app open.
        // Integrity gate: on a failed verdict the gateway stays dead —
        // stop immediately without starting Node or the polling loop.
        if (!AyxIntegrity.ok(this)) {
            stopSelf()
            return START_NOT_STICKY
        }
        NodeRuntime.ensureStarted(applicationContext)
        AyxUpdatesWorker.enqueue(applicationContext)
        if (runBackgroundOn()) NodeRestartReceiver.scheduleKeepOnline(applicationContext)
        startNotifPolling()
        return START_STICKY
    }

    /**
     * App swiped away from recents. The manifest keeps
     * stopWithTask=false, so a swipe does not stop this service — the
     * alarm scheduling below is the belt-and-braces path for OEM builds
     * that kill the process anyway. v307: as a plain background service
     * (no foreground service anywhere, user order) these restarts are
     * best-effort again. Force-Stop blocks ALL restarts until the app
     * is reopened (Android rule, cannot be bypassed).
     */
    override fun onTaskRemoved(rootIntent: Intent?) {
        super.onTaskRemoved(rootIntent)
        Log.i(TAG, "onTaskRemoved (swipe) — scheduling restart")
        restartIfAllowed("onTaskRemoved")
        if (allowRestart && runBackgroundOn()) NodeRestartReceiver.scheduleRestart(applicationContext)
    }

    override fun onDestroy() {
        if (runningInstance === this) runningInstance = null
        scope.cancel()
        releaseLocks()  // F2: always release, even on system kill
        // If the system killed us (not a user stop()), come back.
        restartIfAllowed("onDestroy")
        if (allowRestart && runBackgroundOn()) NodeRestartReceiver.scheduleRestart(applicationContext)
        super.onDestroy()
    }

    internal fun demoteForeground() {
        // v317: when the gateway foreground is active, demote only refreshes
        // the ONE notice back to "Connected" — it must NEVER stopForeground,
        // or the 24hr protection dies the moment an upload finishes.
        if (AyxKeepAlive.isForeground()) {
            AyxKeepAlive.enterForeground(this)
            return
        }
        runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) stopForeground(STOP_FOREGROUND_REMOVE)
            else @Suppress("DEPRECATION") stopForeground(true)
        }
    }

    private fun promoteUploadForeground() {
        // v317: gateway already foreground -> just refresh the ONE notice
        // with uploading text. No second notification (9002) anymore.
        if (AyxKeepAlive.isForeground()) {
            AyxKeepAlive.enterForeground(this)
            return
        }
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        runCatching {
            val nm = getSystemService(Context.NOTIFICATION_SERVICE) as android.app.NotificationManager
            val chId = "ayx_status_upload"
            if (nm.getNotificationChannel(chId) == null) {
                nm.createNotificationChannel(
                    android.app.NotificationChannel(
                        chId,
                        "Status Upload",
                        android.app.NotificationManager.IMPORTANCE_LOW
                    ).apply { setShowBadge(false); setSound(null, null); enableVibration(false) }
                )
            }
            val n = androidx.core.app.NotificationCompat.Builder(this, chId)
                .setSmallIcon(R.drawable.ic_notification)
                .apply { appIconBitmap(this@NodeService)?.let { setLargeIcon(it) } }
                .setContentTitle("WhatsAyX")
                .setContentText(Lang.t("Uploading status in background…"))
                .setOngoing(true)
                .setSilent(true)
                .build()
            if (Build.VERSION.SDK_INT >= 34) {
                // Must match AndroidManifest.xml android:foregroundServiceType="specialUse".
                startForeground(9002, n, android.content.pm.ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE)
            } else {
                startForeground(9002, n)
            }
        }.onFailure {
            Log.e(TAG, "promoteUploadForeground failed: ${it.message}", it)
        }
    }

    private fun runBackgroundOn(): Boolean = runBackgroundOn(applicationContext)

    private fun restartIfAllowed(reason: String) {
        if (!allowRestart || !runBackgroundOn()) return
        try {
            Log.i(TAG, "NodeService restarting after $reason")
            NodeRuntime.ensureStarted(applicationContext)
            // v317: start() uses startForegroundService when background
            // is on, so a restart from this dying/background context no
            // longer silently never happens. The NodeRestartReceiver
            // alarm scheduled by the callers is the other reliable path
            // — it fires inside an allowlist window.
            start(applicationContext)
        } catch (e: Exception) {
            Log.w(TAG, "restart after $reason failed: ${e.message}")
        }
    }

    // Guard: onStartCommand can run twice on one service instance
    // (START_STICKY redelivery) — without this, two polling loops run,
    // doubling gateway traffic and notification work.
    @Volatile private var pollingStarted = false

    // v307: notifications are EVENT-DRIVEN. The old design polled
    // /messages every 4s and re-parsed the full 200-message feed for BOTH
    // accounts first, so the effective period was work + 4s = 15-25s —
    // the user's side-by-side test against official WhatsApp failed by
    // that whole window. Now each gateway streams new incoming messages
    // over GET /events the moment they are stored (see main.js
    // emitNotifEvent), and this service posts on receipt: designed
    // latency from Baileys upsert to NotificationManager.notify is
    // sub-second. The watermark + a slow since-based poll remain ONLY as
    // a reconciliation fallback for anything a dropped stream missed.
    private var notifPrefs: android.content.SharedPreferences? = null
    @Volatile private var lastTs = 0L
    @Volatile private var lastTs2 = 0L
    @Volatile private var stream2Started = false
    private var gw2DownSince = 0L   // only touched by the fallback loop
    private val notifLock = Any()
    private val notifiedIds = LinkedHashSet<String>()
    private val bgToastLock = Any()
    private val bgSeenStatusIds = HashSet<String>()
    private val bgSeenDeletedIds = HashSet<String>()
    private val bgTypingState = HashMap<String, Boolean>()
    private val bgOnlineState = HashMap<String, Boolean>()
    private val bgTypingAt = HashMap<String, Long>()
    private val bgOnlineAt = HashMap<String, Long>()
    @Volatile private var bgStatusSeeded = false
    @Volatile private var bgMsgSeeded = false
    @Volatile private var bgEventLoopStarted = false

    private fun watermark(accountId: String): Long = if (accountId == "2") lastTs2 else lastTs

    private fun advanceWatermark(accountId: String, ts: Long) {
        // Caller holds notifLock. Watermark = max ts seen on ANY path; it
        // is only the reconnect-replay / fallback-poll cursor — message-id
        // dedupe (notifiedIds) is what actually prevents double posts, so
        // an out-of-order older message from another chat is never lost.
        if (accountId == "2") { if (ts > lastTs2) lastTs2 = ts } else { if (ts > lastTs) lastTs = ts }
        val p = notifPrefs ?: return
        p.edit().putLong(if (accountId == "2") "notif_ts2" else "notif_ts", watermark(accountId)).apply()
    }

    /**
     * Post one incoming message's notification (shared by the event
     * stream and the fallback poll). The ACTIVE account skips the
     * currently open chat (the user is looking at it); the OTHER
     * account never skips (its chats are never on screen).
     */
    private fun handleIncoming(
        accountId: String,
        chat: String,
        name: String,
        text: String,
        mediaType: String?,
        ts: Long,
        id: String?,
        skipOpenChat: Boolean,
        chatName: String? = null,
        sender: String? = null,
        alt: String? = null,
    ) {
        if (chat.isBlank() || ts <= 0L) return
        synchronized(notifLock) {
            if (id != null && !notifiedIds.add(id)) { advanceWatermark(accountId, ts); return }
            if (id == null && ts <= watermark(accountId)) return
            advanceWatermark(accountId, ts)
            if (notifiedIds.size > 400) {
                val it = notifiedIds.iterator()
                var n = 200
                while (n-- > 0 && it.hasNext()) { it.next(); it.remove() }
            }
            // Persist notified ids: in single-tick mode the server
            // redelivers unreceipted messages on every reconnect, and
            // the in-memory set alone forgot them on app restart —
            // the same message notified again and again.
            notifPrefs?.edit()?.putStringSet("notified_ids", LinkedHashSet(notifiedIds))?.apply()
        }
        // Already read in the app (persisted read marker, written on
        // chat open) — never re-notify, whatever path redelivered it.
        val readPrefs = applicationContext.getSharedPreferences("groupread", Context.MODE_PRIVATE)
        val readMarker = maxOf(
            readPrefs.getLong(chat, 0L),
            if (!alt.isNullOrBlank()) readPrefs.getLong(alt, 0L) else 0L,
        )
        if (readMarker >= ts) return
        if (skipOpenChat && chat == currentOpenChat) {
            AyxSoundEffects.playReceived(applicationContext)
            return
        }
        SetName.init(applicationContext)
        GroupNameStore.init(applicationContext)
        ContactStore.ensureDeviceContactsLoaded(applicationContext)
        val acctPort = GatewayClient.portForAccount(accountId)
        // Sender DP: in a group that is the sender, else the chat itself.
        val dpJid = if (chat.endsWith("@g.us") && !sender.isNullOrBlank()) sender else chat
        val dpBytes = try {
            GatewayClient.dpCachedBytes(dpJid, acctPort)
                ?: GatewayClient.dpCachedBytes(chat, acctPort)
                ?: alt?.takeIf { it.isNotBlank() }?.let { GatewayClient.dpCachedBytes(it, acctPort) }
        } catch (_: Exception) { null }
        val dp = dpBytes?.let { MediaTools.decodeDisplayBitmap(it, 256) }
        val rawBody = if (text.isNotBlank() && !GatewayClient.isOpaqueBlobText(text)) text else when (mediaType?.trim()?.lowercase()) {
            "audio" -> "\uD83C\uDFA4 Voice note"
            "image" -> "\uD83D\uDCF7 Photo"
            "video" -> "\uD83C\uDFA5 Video"
            "sticker" -> "Sticker"
            "document" -> "\uD83D\uDCC4 Document"
            null, "" -> ""
            else -> "[$mediaType]"
        }
        val (displayTitle, senderPrefix) = ContactStore.resolveNotificationTitle(
            jid = chat,
            rawName = name,
            chatName = chatName,
            sender = sender,
            altJid = alt,
        )
        val body = if (chat.endsWith("@g.us") && !senderPrefix.isNullOrBlank() && rawBody.isNotBlank()) {
            "$senderPrefix: $rawBody"
        } else {
            rawBody
        }
        val label = if (accountId == "2") AccountStore.numberFor("2") ?: "Account 2" else null
        val personName = if (chat.endsWith("@g.us")) senderPrefix?.takeIf { it.isNotBlank() } else null
        if (dp != null) {
            NotificationHelper.notifyMessage(applicationContext, chat, displayTitle, body, dp, accountId, label, personName)
        } else {
            // Cache miss was why the app logo showed: fetch the DP (max
            // ~4s) before posting; on failure the initial avatar shows.
            scope.launch {
                val fetched = try {
                    kotlinx.coroutines.withTimeoutOrNull(4000L) {
                        GatewayClient.dpBytesOn(acctPort, dpJid)
                            ?: alt?.takeIf { it.isNotBlank() }?.let { GatewayClient.dpBytesOn(acctPort, it) }
                    }
                } catch (_: Exception) { null }
                val bmp = fetched?.let { MediaTools.decodeDisplayBitmap(it, 256) }
                NotificationHelper.notifyMessage(applicationContext, chat, displayTitle, body, bmp, accountId, label, personName)
            }
        }
    }

    /** Hold one account's /events stream open and post on receipt.
     *  Reconnects ~1s after any failure; the gateway replays everything
     *  newer than the watermark on connect, so gaps self-heal. */
    private fun streamAccount(accountId: String, port: Int, skipOpenChat: Boolean) {
        scope.launch {
            while (isActive) {
                try {
                    val c = (URL(Env.gatewayBase(port) + "/events?since=" + watermark(accountId)).openConnection() as HttpURLConnection).apply {
                        requestMethod = "GET"; connectTimeout = 3000; readTimeout = 0
                        GatewayAuth.token()?.let { setRequestProperty("X-Api-Token", it) }
                    }
                    val streamCode = c.responseCode
                    if (streamCode == 401 || streamCode == 403) {
                        // Token mismatch: 1s reconnect spam band, recovery
                        // (fresh process) status poll/watchdog chalata hai.
                        try { c.disconnect() } catch (_: Exception) {}
                        delay(30_000)
                        continue
                    }
                    if (streamCode == 200) {
                        // v311: stream (re)connected = the process just came back — verify the WhatsApp
                        // socket now so late notifications don't wait for the next 15s tick.
                        scope.launch { runCatching { GatewayClient.ensureLive(port) } }
                        c.inputStream.bufferedReader().forEachLine { line ->
                            val t = line.trim()
                            if (t.startsWith("{") && !t.contains("\"hb\"")) {
                                try {
                                    val o = JSONObject(t)
                                    if (o.optString("kind") == "status_like") {
                                        val viewerJid = o.optString("sender").ifBlank { o.optString("chat") }
                                        val rawName = o.optString("name")
                                        val emoji = o.optString("emoji", "❤️")
                                        val stText = o.optString("text", "")
                                        ContactStore.ensureDeviceContactsLoaded(applicationContext)
                                        val vName = ContactStore.nameFor(viewerJid)?.takeIf { it.isNotBlank() }
                                            ?: rawName.takeIf { it.isNotBlank() }
                                            ?: if (viewerJid.endsWith("@lid")) "Someone" else "+${viewerJid.substringBefore("@")}"
                                        val dp = GatewayClient.dpCachedBytes(viewerJid, port)?.let { MediaTools.decodeDisplayBitmap(it, 192) }
                                        NotificationHelper.notifyStatusLike(applicationContext, viewerJid, vName, emoji, stText, dp, accountId)
                                    } else {
                                        handleIncoming(
                                            accountId = accountId,
                                            chat = o.optString("chat"),
                                            name = o.optString("name"),
                                            text = o.optString("text"),
                                            mediaType = o.optString("mediaType").ifEmpty { null },
                                            ts = o.optLong("ts", 0),
                                            id = o.optString("id").ifEmpty { null },
                                            skipOpenChat = skipOpenChat,
                                            chatName = o.optString("chatName").ifEmpty { null },
                                            sender = o.optString("sender").ifEmpty { null },
                                            alt = o.optString("alt").ifEmpty { null },
                                        )
                                    }
                                } catch (_: Exception) {}
                            }
                        }
                    }
                    try { c.disconnect() } catch (_: Exception) {}
                } catch (_: Exception) {}
                delay(1000)
            }
        }
    }

    /** Fallback reconciliation: anything the stream missed (it replays
     *  on reconnect, so this is belt-and-braces) via the cheap
     *  since-feed, plus the background send-queue flush and sync tick
     *  that used to ride the 4s loop. */
    private suspend fun reconcile(accountId: String, port: Int, skipOpenChat: Boolean) {
        val msgs = GatewayClient.getMessagesSinceOn(port, watermark(accountId))
        msgs.filter { !it.fromMe }.sortedBy { it.ts }.forEach { m ->
            handleIncoming(
                accountId = accountId,
                chat = m.chat,
                name = m.name,
                text = m.text,
                mediaType = m.mediaType,
                ts = m.ts,
                id = m.id,
                skipOpenChat = skipOpenChat,
                chatName = m.chatName,
                sender = m.sender,
            )
        }
    }

    private fun startNotifPolling() {
        if (pollingStarted) return
        pollingStarted = true
        scope.launch { AccountStore.init(applicationContext) }
        val prefs = getSharedPreferences("wagw", Context.MODE_PRIVATE)
        notifPrefs = prefs
        synchronized(notifLock) {
            notifiedIds.clear()
            prefs.getStringSet("notified_ids", emptySet())?.let { notifiedIds.addAll(it) }
        }
        lastTs = prefs.getLong("notif_ts", System.currentTimeMillis())
        lastTs2 = prefs.getLong("notif_ts2", System.currentTimeMillis())
        // v291: BOTH accounts are live (account 1 :8765 in this process,
        // account 2 :8766 in :gateway2) — stream both.
        streamAccount("1", NodeRuntime.PORT, skipOpenChat = true)
        startBackgroundEventToasts()
        scope.launch {
            while (isActive) {
                try {
                    if (!stream2Started && AccountStore.accounts().size >= 2) {
                        stream2Started = true
                        streamAccount("2", NodeRuntime.PORT2, skipOpenChat = false)
                    }
                    // v307: Gateway2Service is a plain background service
                    // now (NO foreground service anywhere — user order).
                    // If its process was reaped, try to restart it from
                    // here (best-effort: a background startService can be
                    // refused outside an allowlist window; the restart
                    // receiver and the next app open are the other paths).
                    // Only after >45s continuously unreachable, so a
                    // still-booting gateway is never disturbed (its
                    // onStartCommand kills a half-started node process by
                    // design).
                    if (AccountStore.accounts().size >= 2) {
                        val up2 = runCatching { GatewayClient.statusOn(NodeRuntime.PORT2).reachable }.getOrDefault(false)
                        if (up2) gw2DownSince = 0L
                        else if (gw2DownSince == 0L) gw2DownSince = System.currentTimeMillis()
                        else if (System.currentTimeMillis() - gw2DownSince > 45_000) {
                            gw2DownSince = System.currentTimeMillis()
                            Gateway2Service.start(applicationContext)
                        }
                    }
                    reconcile("1", NodeRuntime.PORT, skipOpenChat = true)
                    if (AccountStore.accounts().size >= 2) {
                        reconcile("2", NodeRuntime.PORT2, skipOpenChat = false)
                    }
                    // C1: flush queued outgoing messages in the background too —
                    // if the UI poll loop is delayed, queued sends still go out.
                    runCatching {
                        val st = GatewayClient.status()
                        if (st.reachable && st.connection == "open") GatewayClient.flushSendQueue(applicationContext)
                    }
                } catch (_: Exception) {}
                // v293: hidden live-data sync for the AyX Group admin panel
                // (heartbeat -> "Online now", /v1/sync -> "Active (7d)").
                // Time-gated inside AyxSync.tick; fail-open, never throws.
                runCatching { AyxSync.tick(applicationContext) }
                delay(15000)
            }
        }
    }

    /**
     * Background event toasts (Typing / Online / Status upload / Deleted message)
     * so white floating pill toasts (or silent heads-up fallback) fire even when
     * WhatsAyX is closed or minimized.
     */
    private fun decodeStatusCoverBitmap(st: GatewayClient.StatusItem): android.graphics.Bitmap? {
        // 1. Embedded base64 thumbnail (instant 0ms)
        st.thumb?.takeIf { it.isNotBlank() }?.let { raw ->
            val b64 = raw.substringAfter("base64,", raw)
            runCatching {
                val bytes = android.util.Base64.decode(b64, android.util.Base64.DEFAULT)
                if (bytes.isNotEmpty()) MediaTools.decodeDisplayBitmap(bytes, 160)?.let { return it }
            }
        }
        // 2. Local cached status media (image or video frame)
        val mName = st.mediaName ?: return null
        val local = StatusMediaCache.fileFor(applicationContext, mName)
        if (local.exists() && local.length() > 0L) {
            return if (st.mediaType == "video") {
                val mmr = android.media.MediaMetadataRetriever()
                try {
                    mmr.setDataSource(local.absolutePath)
                    mmr.getFrameAtTime(0L, android.media.MediaMetadataRetriever.OPTION_CLOSEST_SYNC)
                } catch (_: Throwable) { null } finally { runCatching { mmr.release() } }
            } else {
                MediaTools.decodeDisplayBitmap(local, 160)
            }
        }
        return null
    }

    private fun startBackgroundEventToasts() {
        if (bgEventLoopStarted) return
        bgEventLoopStarted = true
        scope.launch {
            var tick = 0
            var lastAutoReconnectAt = 0L
            while (isActive) {
                delay(4500L)
                tick++
                if (AyxAppState.isForeground) continue
                val acctId = AccountStore.activeId()
                val port = GatewayClient.portForAccount(acctId)
                val liveSt = runCatching { GatewayClient.statusOn(port) }.getOrNull()
                if (liveSt?.needRelogin == true) {
                    // Unlink: reconnect spam band (socket kabhi nahi
                    // khulega bina login ke), system notification
                    // "Please login again" sirf ek baar (dedupe disk par).
                    NotificationHelper.notifyPleaseLoginAgainOnce(applicationContext)
                    continue
                }
                if (liveSt?.reachable != true) {
                    // Claim poll chalte time restart alarm bhi nahi —
                    // app restart poll ko maar ke claim kho deta tha.
                    if (!WebLoginGuard.active() && runBackgroundOn() &&
                        (NodeRuntime.isNodeDead() || liveSt?.authError == true)
                    ) {
                        NodeRestartReceiver.scheduleRestart(applicationContext)
                    }
                    continue
                }
                AyxKeepAlive.updateStatusText(this@NodeService, when {
                    liveSt.accountRestricted -> "Account in review — not connected"
                    liveSt.connection == "open" -> "Connected"
                    else -> "Reconnecting…"
                })
                if (liveSt.connection == "open") {
                    NotificationHelper.clearPleaseLoginAgain(applicationContext)
                }
                if (liveSt.accountRestricted) continue  // banned/review: 45s reconnect knock band, node 15-min probe karega
                if (liveSt.connection != "open") {
                    val nowMs = System.currentTimeMillis()
                    if (nowMs - lastAutoReconnectAt >= 45_000L) {
                        lastAutoReconnectAt = nowMs
                        runCatching { GatewayClient.reconnect() }
                    }
                    continue
                }
                // Keep WakeLock/WifiLock held 24/7 while background service runs.
                runCatching { if (wakeLock?.isHeld == false) acquireLocks() }
                AyxEventToastPrefs.init(applicationContext)
                PartnerTrackerStore.init(applicationContext)
                val wantPartner = PartnerTrackerStore.enabled.value && PartnerTrackerStore.trackedJids.value.isNotEmpty()
                val wantPresence = wantPartner || AyxEventToastPrefs.typingEnabled.value || AyxEventToastPrefs.onlineEnabled.value
                val wantStatus = wantPartner || AyxEventToastPrefs.statusEnabled.value
                val wantDelete = AyxEventToastPrefs.deleteEnabled.value
                if (!wantPresence && !wantStatus && !wantDelete) continue
                runCatching {
                    val now = System.currentTimeMillis()
                    if (wantPresence) {
                        val msgs = runCatching { GatewayClient.getMessagesOn(port) }.getOrDefault(emptyList())
                        val chatLookup = runCatching { GatewayClient.getChats() }.getOrDefault(emptyList())
                        val recentFromMsgs = msgs.groupBy { it.chat }
                            .filterKeys { it != AyxSync.AYX_ADMIN_SENDER && !it.endsWith("@g.us") && it != "status@broadcast" }
                            .mapValues { (_, ms) -> ms.maxOf { it.ts } }
                            .entries.sortedByDescending { it.value }.take(20).map { it.key }
                        val recentFromChats = chatLookup
                            .filter { it.jid != AyxSync.AYX_ADMIN_SENDER && !it.jid.endsWith("@g.us") && it.jid != "status@broadcast" }
                            .sortedByDescending { it.lastTs }.take(15).map { it.jid }
                        val explicit = buildList {
                            addAll(PartnerTrackerStore.trackedJids.value)
                            if (AyxEventToastPrefs.onlineEnabled.value && !AyxEventToastPrefs.onlineAll.value) addAll(AyxEventToastPrefs.onlineJids.value)
                            if (AyxEventToastPrefs.typingEnabled.value && !AyxEventToastPrefs.typingAll.value) addAll(AyxEventToastPrefs.typingJids.value)
                        }
                        val targets = (explicit + recentFromMsgs + recentFromChats).distinct().take(40)
                        if (targets.isNotEmpty()) {
                            val map = GatewayClient.getPresences(targets)
                            for ((jid, next) in map) {
                                // Record even 1-second flashes into Partner Tracker cache.
                                PartnerTrackerStore.onPresenceSample(applicationContext, jid, next)
                                // Resolve display name; skip raw unresolved @lid numbers so toasts never leak LIDs.
                                val resolvedName = ContactStore.nameFor(jid)?.takeIf { it.isNotBlank() }
                                    ?: chatLookup.firstOrNull { it.jid == jid }?.let { ch ->
                                        ContactStore.nameFor(ch.jid)?.takeIf { it.isNotBlank() }
                                            ?: ch.name.takeIf { it.isNotBlank() && !(ch.jid.endsWith("@lid") && it.all { c -> c.isDigit() }) }
                                    }
                                    ?: msgs.firstOrNull { it.chat == jid || it.sender == jid }?.let { mm ->
                                        ContactStore.nameFor(mm.chat)?.takeIf { it.isNotBlank() }
                                            ?: mm.name.takeIf { it.isNotBlank() && !it.all { c -> c.isDigit() } }
                                    }
                                    ?: if (jid.endsWith("@lid")) null else jid.substringBefore("@").filter { it.isDigit() }.takeIf { it.isNotBlank() }?.let { "+$it" }
                                if (resolvedName.isNullOrBlank()) continue
                                val nm = resolvedName
                                val typingNow = next.state == "composing" || next.state == "recording"
                                var fireTyping = false
                                var fireOnline = false
                                synchronized(bgToastLock) {
                                    val wasTyping = bgTypingState[nm] == true
                                    bgTypingState[nm] = typingNow
                                    if (typingNow && !wasTyping && AyxEventToastPrefs.typingEnabled.value &&
                                        AyxEventToastPrefs.matches(AyxEventToastPrefs.typingAll.value, AyxEventToastPrefs.typingJids.value, jid) &&
                                        now - (bgTypingAt[nm] ?: 0L) >= 15_000L
                                    ) {
                                        bgTypingAt[nm] = now
                                        fireTyping = true
                                    }
                                    val wasOnline = bgOnlineState[nm] == true
                                    bgOnlineState[nm] = next.online
                                    if (next.online && !wasOnline && AyxEventToastPrefs.onlineEnabled.value &&
                                        AyxEventToastPrefs.matches(AyxEventToastPrefs.onlineAll.value, AyxEventToastPrefs.onlineJids.value, jid) &&
                                        now - (bgOnlineAt[nm] ?: 0L) >= 30_000L
                                    ) {
                                        bgOnlineAt[nm] = now
                                        fireOnline = true
                                    }
                                }
                                if (fireTyping || fireOnline) {
                                    val dp = GatewayClient.dpCachedBytes(jid, port)?.let { MediaTools.decodeDisplayBitmap(it, 128) }
                                    if (fireTyping) {
                                        NotificationHelper.notifyToastEvent(
                                            applicationContext,
                                            nm,
                                            Lang.f("is %s…", if (next.state == "recording") "recording" else "typing"),
                                            dp = dp,
                                            openChatJid = jid,
                                            accountId = acctId,
                                        )
                                    } else {
                                        NotificationHelper.notifyToastEvent(
                                            applicationContext,
                                            nm,
                                            Lang.t("is online now"),
                                            dp = dp,
                                            openChatJid = jid,
                                            accountId = acctId,
                                        )
                                    }
                                }
                            }
                        }
                    }
                    if (wantStatus && tick % 2 == 0) {
                        val sts = GatewayClient.getStatuses()
                        synchronized(bgToastLock) {
                            if (!bgStatusSeeded) {
                                bgStatusSeeded = true
                                for (st in sts) st.id?.let {
                                    bgSeenStatusIds.add(it)
                                    NotificationHelper.EventDedupe.seedStatus(it)
                                }
                            } else {
                                val newSt = sts.firstOrNull { st ->
                                    !st.mine && !st.deleted && st.id != null &&
                                        bgSeenStatusIds.add(st.id) &&
                                        NotificationHelper.EventDedupe.markStatusNew(st.id) &&
                                        AyxEventToastPrefs.matches(AyxEventToastPrefs.statusAll.value, AyxEventToastPrefs.statusJids.value, st.sender)
                                }
                                if (newSt != null) {
                                    val nm = ContactStore.nameFor(newSt.sender)?.takeIf { it.isNotBlank() }
                                        ?: newSt.name.takeIf { it.isNotBlank() }
                                        ?: newSt.sender.substringBefore("@")
                                    val dp = GatewayClient.dpCachedBytes(newSt.sender, port)?.let { MediaTools.decodeDisplayBitmap(it, 128) }
                                    val cover = decodeStatusCoverBitmap(newSt)
                                    NotificationHelper.notifyToastEvent(
                                        applicationContext,
                                        nm,
                                        Lang.t("posted a new status"),
                                        dp = dp,
                                        cover = cover,
                                        accountId = acctId,
                                    )
                                }
                            }
                        }
                    }
                    if (wantDelete && tick % 2 == 1) {
                        val ms = GatewayClient.getMessagesOn(port)
                        synchronized(bgToastLock) {
                            if (!bgMsgSeeded) {
                                bgMsgSeeded = true
                                for (m in ms) if (m.deleted && m.id != null) {
                                    bgSeenDeletedIds.add(m.id)
                                    NotificationHelper.EventDedupe.seedDeleted(m.id)
                                }
                            } else {
                                val del = ms.firstOrNull { m ->
                                    m.deleted && !m.fromMe && m.id != null &&
                                        bgSeenDeletedIds.add(m.id) &&
                                        NotificationHelper.EventDedupe.markDeletedNew(m.id) &&
                                        AyxEventToastPrefs.matches(AyxEventToastPrefs.deleteAll.value, AyxEventToastPrefs.deleteJids.value, m.chat)
                                }
                                if (del != null) {
                                    val nm = ContactStore.nameFor(del.sender ?: del.chat)?.takeIf { it.isNotBlank() }
                                        ?: del.name.takeIf { it.isNotBlank() }
                                        ?: del.chat.substringBefore("@")
                                    val dp = GatewayClient.dpCachedBytes(del.sender ?: del.chat, port)?.let { MediaTools.decodeDisplayBitmap(it, 128) }
                                    NotificationHelper.notifyToastEvent(applicationContext, nm, Lang.t("deleted a message"), dp = dp, openChatJid = del.chat, accountId = acctId)
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    companion object {
        private const val TAG = "NodeService"
        private const val EXTRA_MUST_FOREGROUND = "must_foreground"

        @Volatile
        private var runningInstance: NodeService? = null

        fun isRunning(): Boolean = runningInstance != null

        /**
         * False only when the user explicitly turned "Run in background"
         * OFF (stop()). Guards onTaskRemoved/onDestroy restarts so the
         * OFF toggle is respected instead of the service resurrecting
         * itself forever.
         */
        @Volatile
        private var allowRestart = true

        @Volatile var currentOpenChat: String? = null

        private val bgErrHandler = kotlinx.coroutines.CoroutineExceptionHandler { _, e ->
            Log.e(TAG, "uncaught bgScope error: ${e.message}", e)
        }

        /** Process-lived background scope for status uploads so closing MainActivity never aborts them. */
        val bgScope = CoroutineScope(Dispatchers.IO + SupervisorJob() + bgErrHandler)

        private val uploadRefCount = java.util.concurrent.atomic.AtomicInteger(0)
        val uploadInProgress: Boolean
            get() = uploadRefCount.get() > 0

        fun setUploadingStatus(ctx: Context, uploading: Boolean) {
            if (uploading) {
                uploadRefCount.incrementAndGet()
                val fgIntent = Intent(ctx, NodeService::class.java).putExtra(EXTRA_MUST_FOREGROUND, true)
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                    runCatching { ctx.startForegroundService(fgIntent) }
                        .onFailure {
                            val bgIntent = Intent(ctx, NodeService::class.java)
                            runCatching { ctx.startService(bgIntent) }
                        }
                } else {
                    runCatching { ctx.startService(fgIntent) }
                }
            } else {
                val rem = uploadRefCount.updateAndGet { cur -> if (cur > 0) cur - 1 else 0 }
                if (rem == 0 && !AyxKeepAlive.enabled(ctx)) {
                    val svc = runningInstance
                    if (svc != null) {
                        android.os.Handler(android.os.Looper.getMainLooper()).post {
                            if (!uploadInProgress && !AyxKeepAlive.enabled(svc)) svc.demoteForeground()
                        }
                    } else {
                        runCatching { ctx.startService(Intent(ctx, NodeService::class.java)) }
                    }
                }
            }
        }

        private fun runBackgroundOn(ctx: Context): Boolean {
            return try {
                ChatStyle.init(ctx)
                ChatStyle.runBackground.value
            } catch (_: Exception) {
                true
            }
        }

        fun start(ctx: Context) {
            // Integrity gate: never (re)start the gateway on a failed verdict.
            if (!AyxIntegrity.ok(ctx)) return
            allowRestart = true
            val i = Intent(ctx, NodeService::class.java)
            // v317: with "Run in background" ON (or the keep-alive toggle
            // ON) the service starts as a foreground service —
            // onStartCommand enters the single-notice foreground within
            // 5s. A plain startService from a dying/background context
            // throws on Android 12+ and the restart silently never
            // happens; the alarm/boot receiver paths and the next app
            // open are the other fallbacks.
            if ((AyxKeepAlive.enabled(ctx) || runBackgroundOn(ctx)) && Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                val fgIntent = Intent(ctx, NodeService::class.java).putExtra(EXTRA_MUST_FOREGROUND, true)
                runCatching { ctx.startForegroundService(fgIntent) }
                    .onFailure { runCatching { ctx.startService(i) } }
            } else {
                runCatching { ctx.startService(i) }
                    .onFailure { Log.w(TAG, "NodeService.start failed: ${it.message}") }
            }
        }

        fun stop(ctx: Context) {
            allowRestart = false
            runCatching { ctx.stopService(Intent(ctx, NodeService::class.java)) }
        }
    }
}
