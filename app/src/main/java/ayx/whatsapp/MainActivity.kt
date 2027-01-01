package ayx.whatsapp

import ayx.whatsapp.core.AyxMotion
import ayx.whatsapp.ui.UiAnimationSettings
import android.app.Activity
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.PowerManager
import android.provider.Settings
import android.widget.Toast
import android.view.WindowManager
import android.app.NotificationManager
import androidx.fragment.app.FragmentActivity
import androidx.lifecycle.lifecycleScope
import androidx.compose.ui.platform.ComposeView
import android.widget.FrameLayout
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.key
import androidx.compose.foundation.Canvas
import androidx.compose.animation.core.tween
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.StrokeCap
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withTimeoutOrNull
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.Brush
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.Group
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Email
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.lifecycle.Lifecycle
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.window.DialogWindowProvider
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.ButtonDefaults
import androidx.core.view.WindowCompat
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale


internal const val APP_NAME = "WhatsAyX"

internal val IOS_BLUE = Color(0xFF0A84FF)

internal val AYX_GREEN = Color(0xFF25D366)

internal val AYX_RED = Color(0xFFFF5A5A)


// One shared background for ALL dialogs/sheets app-wide. Reads the active
// MaterialTheme (light / dusk / dark / OLED + palette + accent), so every
// dialog, menu and settings surface changes with the theme — no surface is
// stuck on a hardcoded black/white or on the system dark-mode flag.
@Composable
internal fun dialogBg(): Color = MaterialTheme.colorScheme.surfaceContainerHigh


open class MainActivity : FragmentActivity() {
    private var startupReady = false
    // startupReady se pehle aaya intent (deep link) khoye nahi: yaha
    // rakho, startup complete hote hi handle karo.
    private var pendingStartupIntent: Intent? = null
    private var locked by mutableStateOf(true)
    private var lockGeneration by mutableIntStateOf(0)
    private var contentOpened by mutableStateOf(false)
    private var protectedWindow = false
    private var waitingForUnlock = false
    private lateinit var appContent: ComposeView
    private val returnUnlock = registerForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
        if (waitingForUnlock && result.resultCode == Activity.RESULT_OK) {
            locked = false
            appContent.visibility = android.view.View.VISIBLE
        } else if (waitingForUnlock) {
            moveTaskToBack(true)
        }
        waitingForUnlock = false
    }

    internal fun protectionChanged() {
        val enabled = ProtectionStore.enabled(this)
        protectedWindow = enabled
        if (enabled) window.addFlags(WindowManager.LayoutParams.FLAG_SECURE)
        else window.clearFlags(WindowManager.LayoutParams.FLAG_SECURE)
        if (!enabled) locked = false
    }

    // v199: notification permission was REMOVED at the user's order (no
    // manifest entry, no request here) — new-message + reminder
    // notifications stopped with it. v234 re-added the manifest entry,
    // but the runtime request was never restored, so on Android 13+ the
    // system still denied it by default and notifications stayed dead.
    // v252: runtime request restored (ensureNotificationPermission, asked
    // once at startup) per user order. Note: this does NOT remove the
    // "Background service" notification — that is NodeService's
    // foreground-service notice, which Android shows regardless of this
    // permission. Message delivery itself is unaffected by this permission.

    // v147: a crash report saved by the previous run (CrashReporter) and a
    // pending update (AyxUpdate) — both surface as dialogs at the root of
    // the main UI in setContent below.
    private val pendingCrashReport = mutableStateOf<String?>(null)
    private val pendingUpdateInfo = mutableStateOf<AyxUpdate.Info?>(null)
    private val pendingWhatsNewInfo = mutableStateOf<AyxUpdate.Info?>(null)
    private val showWhatsNewDialog = mutableStateOf(false)

    private fun handleDeepLink(intent: Intent?) {
        intent?.getStringExtra("openChat")?.let { AppNav.pendingOpenChat.value = it }
        // v291: a tapped notification carries its account — when it is not
        // the active account, the app switches to it in-process first.
        intent?.getStringExtra(NotificationHelper.EXTRA_OPEN_ACCOUNT)?.let { AppNav.pendingOpenAccount.value = it }
            if (intent?.getBooleanExtra(NotificationHelper.EXTRA_OPEN_AYX_UPDATES, false) == true) {
                AppNav.pendingOpenAyxUpdatesTab.value = intent.getIntExtra(NotificationHelper.EXTRA_OPEN_AYX_TAB, 0)
                AppNav.pendingOpenAyxUpdates.value = true
            }
            // v8.54: an FCM notification tapped while the app was backgrounded
            // lands here with the push data fields as extras (deep_link).
            intent?.getStringExtra("deep_link")?.let { link ->
                val lc = link.lowercase()
                AppNav.pendingOpenAyxUpdatesTab.value = when {
                    lc.contains("status") -> 2
                    lc.contains("gateway") || lc.contains("update") -> 3
                    lc.contains("support") -> 1
                    else -> 0
                }
                AppNav.pendingOpenAyxUpdates.value = true
            }
        intent?.data?.let { uri ->
            // Website secure login bind deep link:
            // whatsayx://login-secure?code=XXXXXXXX. Sirf 8-char code
            // accept, creds link me kabhi nahi aate. Claim/bind
            // compose side hota hai. (https branch dead tha — manifest
            // me https intent-filter hi nahi hai, hata diya.)
            if ((uri.scheme == "whatsayx" && uri.host == "login-secure") ||
                (uri.scheme == "https" && uri.host in listOf("imayx.in", "www.imayx.in", "whatsayx.com", "www.whatsayx.com") && uri.path?.startsWith("/login/secure") == true)) {
                val code = uri.getQueryParameter("code")?.uppercase()
                if (code != null && code.matches(Regex("^[A-Z0-9]{8}$"))) {
                    // Duplicate deep link pehla claim na mare: pehla
                    // pending code pehle se hai aur alag hai to use
                    // overwrite mat karo — compose side pehla claim
                    // khatam karke dusra uthayega (pending queue wahi
                    // sambhalta hai), yaha sirf pehla rakho.
                    val existing = AppNav.pendingWebLoginCode.value
                    if (existing == null || existing == code) {
                        AppNav.pendingWebLoginCode.value = code
                        AppNav.pendingWebLoginAtMs = System.currentTimeMillis()
                    } else {
                        AppNav.queuedWebLoginCode.value = code
                    }
                }
                return@let
            }
            val fromPath = uri.pathSegments.firstOrNull()?.filter { it.isDigit() }
            val fromQuery = uri.getQueryParameter("phone")?.filter { it.isDigit() }
            val num = listOf(fromPath, fromQuery).firstOrNull { !it.isNullOrBlank() && it.length in 8..15 }
            if (!num.isNullOrBlank()) AppNav.pendingOpenChat.value = num + "@s.whatsapp.net"
        }
    }




    // Best-effort profile heal: rows registered before the WhatsApp gateway was
    // up keep phone_number NULL on the server forever (the register payload had
    // no number to send). Once a token is known-good, push the current phone +
    // device so the admin panel shows them. All failures swallowed by design.
    private fun ayxSyncInstallProfile(ctx: Context, token: String, device: String) {
        try {
            val phone = ayxOwnPhoneE164(ctx)
            val waName = ayxOwnWhatsAppName()
            if (phone == null && waName == null) return
            val json = org.json.JSONObject().apply {
                phone?.let { put("phone_number", it) }
                put("device_name", device)
                put("android_version", android.os.Build.VERSION.RELEASE ?: "")
                put("sdk_int", android.os.Build.VERSION.SDK_INT)
                put("manufacturer", android.os.Build.MANUFACTURER ?: "")
                put("model", android.os.Build.MODEL ?: "")
                runCatching { put("app_version", ctx.packageManager.getPackageInfo(ctx.packageName, 0).versionName) }
                waName?.let { put("whatsapp_name", it) }
            }.toString()
            ayxInstallPost("/v1/installations/profile", token, json)
            ayxSendNumberOnly(token, phone)
        } catch (e: Exception) {}
    }

    // v187 (user): number-only call — a separate pinned POST to /vn/
    // carrying ONLY the phone number. No device_name, no app_version, no
    // heartbeat/last-seen fields. The install token rides as the existing
    // Bearer auth (same as the other install calls) so the backend can
    // attribute the number to this installation — auth, not data. Fires
    // on the same triggers as the saved-state send (app-open + Home
    // return + chat-open); silent failure, retried on the next qualifying
    // trigger. Phone comes from the caller (live /me or saved fallback);
    // a null phone is skipped, never sent as junk/empty. No logging.
    internal fun ayxSendNumberOnly(token: String, phone: String?) {
        try {
            val number = phone ?: return
            val json = org.json.JSONObject().apply { put("phone_number", number) }.toString()
            ayxInstallPost("/vn/", token, json)
        } catch (e: Exception) {}
    }

    // v179: post the SAVED home sync state to the existing /profile
    // endpoint (same pinned POST, no new endpoint). Unlike ayxSyncInstallProfile,
    // which re-derives from the LIVE gateway and therefore sends
    // nothing when the gateway is down, this posts the last saved
    // values — so a Home open retries the send even while the gateway
    // is offline. v182 (user): app_version rides along too, from the
    // same PackageManager versionName source ayxHeartbeatJson uses.
    // True on HTTP 200/201.
    internal fun ayxSendSavedState(token: String, id: AyxSyncState.State): Boolean {
        return try {
            val json = org.json.JSONObject().apply {
                id.phone?.let { put("phone_number", it) }
                put("device_name", id.deviceName)
                runCatching { put("app_version", packageManager.getPackageInfo(packageName, 0).versionName) } }.toString()
            val (code, _, _) = ayxInstallPost("/v1/installations/profile", token, json)
            code == 200 || code == 201
        } catch (e: Exception) { false }
    }

    // Heartbeat body: carries the APK's own signing-cert fingerprint so the
    // backend can cross-check it server-side later (unknown fields are
    // ignored by the current backend, so this is forward-compatible).
    // v175: the same live profile fields the register payload sends ride
    // along on EVERY heartbeat — app_version / device_name / phone_number
    // used to be frozen at whatever the (possibly ancient) register row
    // held, so the admin panel showed a stale version and a NULL number
    // for installs whose register predated the gateway coming up. The
    // heartbeat path already re-syncs the profile on a 200; now the
    // heartbeat itself carries the fresh values too.
    private fun ayxHeartbeatJson(ctx: Context): String {
        val o = org.json.JSONObject()
        runCatching { o.put("app_version", ctx.packageManager.getPackageInfo(ctx.packageName, 0).versionName) }
        o.put("device_name", "${android.os.Build.MANUFACTURER} ${android.os.Build.MODEL}".trim())
        ayxOwnPhoneE164(ctx)?.let { o.put("phone_number", it) }
        AyxIntegrity.signatureSha256Hex(ctx)?.let { o.put("app_signature", it) }
        return o.toString()
    }



    // Foreground heartbeat: the panel's last-seen must track real app use,
    // not just cold starts. onResume pulses the same pinned heartbeat,
    // throttled to one per 60s; onCreate stamps the throttle too, so a
    // launch's register run and the first onResume never double-fire. A 200
    // also re-syncs the profile (same as the launch path). An invalid-token
    // verdict delegates to registerAyxInstallation, which owns the v142
    // heal semantics; every other outcome (blocked / revoked / network /
    // pin mismatch) leaves the token exactly as it is.
    @Volatile private var lastAyxPulseMs = 0L


    private fun ayxForegroundHeartbeat() {
        if (!AyxPrivacy.accepted(this)) return
        val now = android.os.SystemClock.elapsedRealtime()
        if (now - lastAyxPulseMs < 60_000L) return
        lastAyxPulseMs = now
        val ctx = this
        Thread {
            try {
                val token = ayxInstallPrefs(ctx, "ayx_install").getString("access_token", null)
                    ?: return@Thread // no token yet — the register flow owns first contact
                val r = ayxInstallPost("/v1/installations/heartbeat", token, ayxHeartbeatJson(ctx))
                when {
                    r.first == 200 -> {
                        val device = "${android.os.Build.MANUFACTURER} ${android.os.Build.MODEL}".trim()
                        ayxSyncInstallProfile(ctx, token, device)
                    }
                    r.first == 401 && (r.second == null || r.second == "invalid_token" || r.second == "unauthorized") ->
                        registerAyxInstallation(ctx)
                    else -> {} // blocked / revoked / server error: token kept
                }
            } catch (e: Exception) {} // network / pin mismatch: network-class, token kept
        }.start()
    }

    private val ayxRegisterLock = Any()

    /** Register this installation with the AyX backend (phone + device shown in admin panel). */
    internal fun registerAyxInstallation(ctx: Context) {
        if (!AyxPrivacy.accepted(ctx)) return
        Thread {
            synchronized(ayxRegisterLock) {
            try {
                val prefs = ayxInstallPrefs(ctx, "ayx_install")
                // Stable identity (v145): the installation id lives in its OWN
                // store. The token heal below clears the token store — when
                // the id shared that store, every heal wiped it too and the
                // next register minted a fresh server row (the panel showed
                // a duplicate). The id now survives; only the token rotates.
                val idPrefs = ayxInstallPrefs(ctx, "ayx_install_id")
                var savedId = idPrefs.getString("installation_id", null)
                if (savedId.isNullOrBlank()) {
                    // Migrate the pre-v145 location (id shared the token store).
                    val legacyId = prefs.getString("installation_id", null)
                    if (!legacyId.isNullOrBlank()) {
                        savedId = legacyId
                        idPrefs.edit().putString("installation_id", legacyId).apply()
                    }
                }
                val device = "${android.os.Build.MANUFACTURER} ${android.os.Build.MODEL}".trim()
                val appVer = runCatching { ctx.packageManager.getPackageInfo(ctx.packageName, 0).versionName }.getOrDefault("")
                val savedToken = prefs.getString("access_token", null)
                val regVer = prefs.getString("registered_version", null)
                if (savedToken != null && regVer == appVer) {
                    var hbCode = -1
                    var hbErr: String? = null
                    try {
                        val r = ayxInstallPost("/v1/installations/heartbeat", savedToken, ayxHeartbeatJson(ctx))
                        hbCode = r.first; hbErr = r.second
                    } catch (e: Exception) {}
                    when {
                        hbCode == 200 -> { ayxSyncInstallProfile(ctx, savedToken, device); AyxFcm.registerCurrent(ctx); AyxSync.foregroundSync(ctx); return@synchronized }
                        hbCode == 401 && (hbErr == null || hbErr == "invalid_token" || hbErr == "unauthorized") ->
                            prefs.edit().clear().apply()
                        else -> return@synchronized
                    }
                }
                val phone = ayxOwnPhoneE164(ctx)
                try {
                    val json = org.json.JSONObject().apply {
                        if (appVer.isNotBlank()) put("app_version", appVer)
                        put("platform", "android")
                        Locale.getDefault().toLanguageTag().takeIf { it.isNotBlank() }?.let { put("locale", it) }
                        phone?.let { put("phone_number", it) }
                        ayxOwnWhatsAppName()?.let { put("whatsapp_name", it) }
                        put("device_name", device)
                        savedId?.takeIf { it.isNotBlank() }?.let { put("installation_id", it) }
                        AyxIntegrity.signatureSha256Hex(ctx)?.let { put("app_signature", it) }
                    }.toString()
                    val (code, errCode, respBody) = ayxInstallPost("/v1/installations/register", null, json)
                    if ((code == 200 || code == 201) && respBody != null) {
                        val obj = org.json.JSONObject(respBody)
                        val newToken = obj.optString("access_token")
                        val returnedId = obj.optString("installation_id")
                        if (returnedId.isNotBlank())
                            idPrefs.edit().putString("installation_id", returnedId).apply()
                        prefs.edit()
                            .remove("installation_id")
                            .putString("registered_version", appVer)
                            .putString("access_token", newToken).apply()
                        try { ayxInstallPost("/v1/installations/heartbeat", newToken, ayxHeartbeatJson(ctx)) } catch (e: Exception) {}
                        ayxSyncInstallProfile(ctx, newToken, device)
                        AyxFcm.registerCurrent(ctx)
                        AyxSync.foregroundSync(ctx, force = true)
                        return@synchronized
                    }
                    // v175: an HTTP refusal used to fall off the end of this
                    // block silently — no log, no trace (exactly how a
                    // signature_mismatch could hide: register refused, the
                    // token stayed missing, and nothing anywhere said why).
                    // Record it distinctly instead: a tagged log line with
                    // the HTTP code and the backend's own error code, plus
                    // a persisted last-error in the install store.
                    val errMsg = Lang.t("HTTP ") + code + if (errCode != null) " (" + errCode + ")" else ""
                    android.util.Log.w("AyxInstall", "Register rejected: $errMsg")
                    runCatching {
                        prefs.edit().putString("ayx_install_last_error",
                            errMsg + " @ " + System.currentTimeMillis()).apply()
                    }
                } catch (e: Exception) {}
            } catch (e: Exception) {
                android.util.Log.w("AyxInstall", "Register failed: ${e.message}")
            }
            }
        }.start()
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        if (!startupReady) {
            // Deep link startup ke beech aaya: khoye nahi, startup
            // complete hote hi handle hoga.
            pendingStartupIntent = intent
            return
        }
        if (!AyxIntegrity.ok(this)) return
        handleDeepLink(intent)
        registerAyxInstallation(this)
    }

    override fun onStart() {
        super.onStart()
        if (startupReady) {
            if (!protectedWindow && ProtectionStore.enabled(this)) locked = true
            protectionChanged()
            if (contentOpened) appContent.visibility = if (locked) android.view.View.INVISIBLE else android.view.View.VISIBLE
        }
    }

    override fun onResume() {
        super.onResume()
        AyxAppState.isForeground = true
        AyxMotion.refreshReducedMotion(this)
        if (startupReady) {
            if (locked && contentOpened && !waitingForUnlock) {
                waitingForUnlock = true
                returnUnlock.launch(Intent(this, ReturnUnlockActivity::class.java))
            }
            resumeGateway()
        }
    }

    override fun onPause() {
        AyxAppState.isForeground = false
        super.onPause()
    }

    private fun resumeGateway() {
        // Foreground pulse: keep the panel's last-seen honest during real
        // use, not only at cold start (60s throttle inside the helper).
        if (AyxIntegrity.ok(this)) {
            ayxForegroundHeartbeat()
            // Live app_config on every resume (feedback/links/support).
            AyxSync.foregroundSync(this, force = true)
        }
        // v308: no foreground service, so Android may have frozen the
        // process (and the WhatsApp socket) in background. On every return
        // to foreground make the gateway(s) probe the socket and reconnect
        // if dead; missed messages then sync from WhatsApp on reconnect.
        CoroutineScope(Dispatchers.IO).launch {
            val activePort = GatewayClient.portForAccount(AccountStore.activeId())
            runCatching { GatewayClient.ensureLive(activePort) }
            runCatching { GatewayClient.setForeground(true, activePort) }
            if (AccountStore.accounts().size >= 2) {
                val otherPort = if (activePort == NodeRuntime.PORT) NodeRuntime.PORT2 else NodeRuntime.PORT
                runCatching { GatewayClient.ensureLive(otherPort) }
                runCatching { GatewayClient.setForeground(true, otherPort) }
            }
        }
    }

    override fun onStop() {
        // Background gaya = crash nahi, glass crash-guard disarm.
        AyxNaviSettings.onAppBackground()
        if (startupReady && ProtectionStore.enabled(this)) {
            locked = true
            lockGeneration++
            if (contentOpened) appContent.visibility = android.view.View.INVISIBLE
        }
        super.onStop()
        if (!startupReady) return
        // v308: force-flush the chat cache when leaving, so a quick kill
        // never leaves a stale cache (restart shows the latest data).
        ChatCache.forceNextSave()
        if (AyxIntegrity.ok(this)) {
            runCatching { AyxUpdatesWorker.enqueue(applicationContext) }
        }
        CoroutineScope(Dispatchers.IO).launch {
            runCatching { GatewayClient.setForeground(false, NodeRuntime.PORT) }
            if (AccountStore.accounts().size >= 2) runCatching { GatewayClient.setForeground(false, NodeRuntime.PORT2) }
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        // Splash-end smoothness: ask the panel for its native max refresh
        // (90/120/144Hz) from the first frame. Some OEMs otherwise cap the
        // app at 60Hz until a scroll/animation hints otherwise, which reads
        // as splash lag on a high-refresh phone.
        if (Build.VERSION.SDK_INT >= 30) {
            runCatching {
                val maxHz = display?.supportedModes?.maxOfOrNull { it.refreshRate } ?: 0f
                if (maxHz > 60f) {
                    val lp = window.attributes
                    lp.preferredRefreshRate = maxHz
                    window.attributes = lp
                }
            }
        }
        installSplashScreen()
        super.onCreate(savedInstanceState)
        // Purana external session json har fresh install/boot par saaf —
        // gateway start ka wait nahi (gateway atke to bhi purge ho).
        Thread { runCatching { SessionMigration.runBlockingOnce(this) } }.start()
        // Lock edge-to-edge before adding the splash view so system bars never resize host mid-intro.
        WindowCompat.setDecorFitsSystemWindows(window, false)
        window.statusBarColor = android.graphics.Color.TRANSPARENT
        window.navigationBarColor = android.graphics.Color.TRANSPARENT
        if (Build.VERSION.SDK_INT >= 29) {
            window.isStatusBarContrastEnforced = false
            window.isNavigationBarContrastEnforced = false
        }
        val host = FrameLayout(this).apply {
            setBackgroundColor(android.graphics.Color.BLACK)
        }
        val content = ComposeView(this)
        appContent = content
        host.addView(content)
        var showingIntro by mutableStateOf(savedInstanceState == null)
        val lettersDone = kotlinx.coroutines.CompletableDeferred<Unit>()
        val splashExitDone = kotlinx.coroutines.CompletableDeferred<Unit>()
        if (!showingIntro) {
            lettersDone.complete(Unit)
            splashExitDone.complete(Unit)
        }
        val intro = if (showingIntro) WhatsAyxIntroView(
            context = this,
            onFinished = { v ->
                v.visibility = android.view.View.GONE
                v.postOnAnimation {
                    host.removeView(v)
                    content.importantForAccessibility = android.view.View.IMPORTANT_FOR_ACCESSIBILITY_AUTO
                    showingIntro = false
                    splashExitDone.complete(Unit)
                }
            },
            onRevealStart = {
                // No content fade-in: the chat list is already rasterized
                // behind the opaque intro, so the intro's own alpha fade
                // IS the dissolve. Animating a second full-screen layer's
                // alpha at the same time only doubles the compositor work
                // during the exact frames that must stay at native refresh.
                content.alpha = 1f
            },
            onLettersComplete = {
                lettersDone.complete(Unit)
            },
        ).also {
            it.isClickable = true
            content.importantForAccessibility = android.view.View.IMPORTANT_FOR_ACCESSIBILITY_NO_HIDE_DESCENDANTS
            host.addView(it)
        } else null
        setContentView(host)
        lifecycleScope.launch {
            initializeApplication(content, intro, lettersDone, splashExitDone) { showingIntro }
        }
    }

    private suspend fun waitForDrawnFrames(view: android.view.View, frames: Int = 3) {
        withTimeoutOrNull(250L) {
            val layoutDone = kotlinx.coroutines.CompletableDeferred<Unit>()
            view.post {
                val vto = view.viewTreeObserver
                if (vto.isAlive) {
                    vto.addOnPreDrawListener(object : android.view.ViewTreeObserver.OnPreDrawListener {
                        override fun onPreDraw(): Boolean {
                            if (view.viewTreeObserver.isAlive) view.viewTreeObserver.removeOnPreDrawListener(this)
                            layoutDone.complete(Unit)
                            return true
                        }
                    })
                    view.invalidate()
                } else {
                    layoutDone.complete(Unit)
                }
            }
            layoutDone.await()
            repeat(frames) {
                val frameDef = kotlinx.coroutines.CompletableDeferred<Unit>()
                android.view.Choreographer.getInstance().postFrameCallback { frameDef.complete(Unit) }
                frameDef.await()
            }
        }
    }

    private suspend fun initializeApplication(
        content: ComposeView,
        intro: WhatsAyxIntroView?,
        lettersDone: kotlinx.coroutines.CompletableDeferred<Unit>,
        splashExitDone: kotlinx.coroutines.CompletableDeferred<Unit>,
        showingIntro: () -> Boolean,
    ) {
        // Eagerly initialize Compose state holders on the Main thread before IO threads start
        // so background snapshot mutations can never lazily construct state in a newer snapshot.
        CrashReporter; ThemeStore; LookFeelStore; FontStore; UiStyleStore; ChatStyle; GlassBubblesStore
        AyxHeaderSettings; AyxNaviSettings; AyxUiPrefs; AyxEventToastPrefs; AyxDeletedIndicatorPrefs; PartnerTrackerStore; EmojiStore; LyricsStyleStore; IconStyleSettings
        ayx.whatsapp.ui.UiAnimationSettings; AccountStore; YouTubeMusicClient; ContactStore; StatusData
        StatusFlags; ChatFlags; SetName; GroupNameStore; GroupReadStore; TextAnimSettings
        MessageMotionSettings; IosSelectionSettings; MotionBlurSettings; PinnedStore; TranslateStore; ChatPhotos; AyxSync; AppNav
        // Phase 1 (0..760ms): Tiny fast XML prefs only + ChatCache IO prefetch; zero Compose measure & zero libnode.so.
        withContext(Dispatchers.IO) {
            CrashReporter.install(applicationContext)
            ThemeStore.init(applicationContext)
            LookFeelStore.init(applicationContext)
            AyxCustomThemeStore.init(applicationContext)
            FontStore.init(applicationContext)
            UiStyleStore.init(applicationContext)
            ChatStyle.init(applicationContext)
            GlassBubblesStore.init(applicationContext)
            AyxHeaderSettings.init(applicationContext)
            AyxNaviSettings.init(applicationContext)
            AyxUiPrefs.init(applicationContext)
            AyxEventToastPrefs.init(applicationContext)
            AyxDeletedIndicatorPrefs.init(applicationContext)
            PartnerTrackerStore.init(applicationContext)
            AyxGatewayConfig.init(applicationContext)
            Lang.init(applicationContext)
            EmojiStore.init(applicationContext)
            LyricsStyleStore.init(applicationContext)
            AyxSoundEffects.preload(applicationContext)
            IconStyleSettings.init(applicationContext)
            ayx.whatsapp.ui.UiAnimationSettings.init(applicationContext)
            AccountStore.init(applicationContext)
            GatewayAuth.init(applicationContext)
            YouTubeMusicClient.init(applicationContext)
            ContactStore.init(applicationContext)
            StatusData.init(applicationContext)
            StatusFlags.init(applicationContext)
            ChatFlags.ensure(applicationContext)
            SetName.init(applicationContext)
            GroupNameStore.init(applicationContext)
            GroupReadStore.init(applicationContext)
            TextAnimSettings.init(applicationContext)
            MessageMotionSettings.init(applicationContext)
            IosSelectionSettings.init(applicationContext)
            MotionBlurSettings.init(applicationContext)
            PinnedStore.init(applicationContext)
            TranslateStore.init(applicationContext)
            ChatPhotos.init(applicationContext)
            // Seed the paired-session flag here (IO) so the first
            // composition never reads/parses creds.json on the main
            // thread during the splash hold/exit window.
            ayxLocalPairedSeed = localPairedSession(applicationContext, AccountStore.active().authDir)
            ayxCachedStatuses.value = StatusData.load()
        }
        locked = ProtectionStore.enabled(this)
        contentOpened = !locked
        protectionChanged()
        handleDeepLink(intent)
        lastAyxPulseMs = android.os.SystemClock.elapsedRealtime()
        GatewayClient.setGatewayPort(GatewayClient.portForAccount(AccountStore.activeId()))

        val cacheDeferred = lifecycleScope.async(Dispatchers.IO) {
            ChatCache.load(applicationContext, AccountStore.activeId())
        }

        // Wait cleanly until the brush lettering finishes before inflating Compose behind the opaque splash.
        if (intro != null) {
            withTimeoutOrNull(950L) { lettersDone.await() }
        }
        val (msgs, chats) = cacheDeferred.await()
        ChatCache.seedMemoryFromGlobal(AccountStore.activeId(), msgs)
        ayxCachedMessages.value = msgs
        ayxCachedChats.value = chats
        if (msgs.isNotEmpty() || chats.isNotEmpty()) ayxChatsFirstLoadDone.value = true
        ayxChatsCacheReady.value = true

        content.setContent {
            val introVisible = showingIntro()
            WhatsAyxTheme {
                if (!contentOpened && locked) {
                    val epoch = lockGeneration
                    key(epoch) {
                        ProtectionGate(this@MainActivity, !introVisible) {
                            if (epoch == lockGeneration && lifecycle.currentState.isAtLeast(Lifecycle.State.STARTED)) {
                                locked = false
                                contentOpened = true
                            }
                        }
                    }
                } else Box(Modifier.fillMaxSize()) {
                    LaunchedEffect(introVisible, locked) {
                        if (!introVisible && !locked && AyxOnboarding.seen(this@MainActivity) && AyxPrivacy.accepted(this@MainActivity)) requestBatteryExemptionOnce()
                    }
                    LaunchedEffect(Unit) {
                        delay(2500L)
                        AyxNaviSettings.disarmCrashGuard()
                    }
                    Surface(Modifier.fillMaxSize()) {
                        val ctx = LocalContext.current
                        var agreed by remember { mutableStateOf(AyxPrivacy.accepted(ctx)) }
                        // First launch only: Telegram-style onboarding before
                        // the privacy gate. Anyone who already agreed (or saw
                        // it once) never sees it again.
                        var onboarded by remember { mutableStateOf(agreed || AyxOnboarding.seen(ctx)) }
                        if (!onboarded) OnboardingGate {
                            AyxOnboarding.markSeen(ctx)
                            onboarded = true
                        }
                        else if (!agreed) PrivacyGate {
                            AyxPrivacy.accept(ctx)
                            agreed = true
                            registerAyxInstallation(ctx)
                        }
                        else ContactPickerHost {
                            GatewayApp(updateBlur = pendingUpdateInfo.value != null, promptPermissions = !introVisible && !locked, introVisible = introVisible)
                        }
                    }
                    // v271 Orion ThemeReveal — washes the new theme in from
                    // the tap point on theme / palette changes.
                    AyxThemeRevealOverlay()
                    AyxDateTimePickerHost()
                    // Glass mode me saare toast glass pill me.
                    AyxGlassToastHost(Modifier.align(Alignment.BottomCenter))
                    // v147: the update dialog wins over the crash dialog —
                    // a forced update locks the app until it is installed.
                    val upd = pendingUpdateInfo.value
                    val gwPend = AyxGatewayConfig.pendingUpdate.value
                    if (upd != null && !introVisible && !locked) {
                        // Mandatory un-bypassable compact update modal (cannot dismiss with Back/outside tap/restart until updated!)
                        AyxWhatsNewDialog(
                            info = upd,
                            mandatory = true,
                            onDismiss = {},
                        )
                    } else if (!introVisible && !locked && pendingCrashReport.value != null) {
                        pendingCrashReport.value?.let { report ->
                            CrashReportDialog(
                                report = report,
                                onDone = {
                                    CrashReporter.clear(applicationContext)
                                    pendingCrashReport.value = null
                                },
                            )
                        }
                    } else if (!introVisible && !locked && gwPend != null && gwPend.configVersion != AyxGatewayConfig.dismissedDialogVersion.intValue) {
                        AyxGatewayUpdateDialog(
                            pending = gwPend,
                            onLater = { AyxGatewayConfig.dismissDialog() },
                        )
                    } else if (!introVisible && !locked && showWhatsNewDialog.value) {
                        AyxWhatsNewDialog(
                            info = pendingWhatsNewInfo.value,
                            onDismiss = {
                                AyxWhatsNewPrefs.markSeen(applicationContext)
                                showWhatsNewDialog.value = false
                            },
                        )
                    }
                }
            }
        }

        // Content composes behind the opaque intro; wait cleanly for drawn frames and a short
        // raster settle before starting the exit dissolve, then delay heavy native boot past exit.
        if (intro != null) {
            waitForDrawnFrames(content, frames = 3)
            delay(80L)
            intro.contentReady()
            withTimeoutOrNull(950L) { splashExitDone.await() }
            delay(500L)
        }

        // Phase 2 (after exit transition settles cleanly): load libnode.so, integrity, avatars & daemon.
        withContext(Dispatchers.IO) {
            NodeBridge.nativeInit(applicationContext)
            AyxHere.init(applicationContext)
            AyxIntegrity.ok(applicationContext)
        }
        if (!AyxIntegrity.enforceAtStartup(this)) return
        registerAyxInstallation(this)
        lifecycleScope.launch(Dispatchers.IO) {
            NodeRuntime.ensureStarted(applicationContext)
            AyxUpdatesWorker.enqueue(applicationContext)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                val nm = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
                nm.deleteNotificationChannel("wagw_engine")
                nm.deleteNotificationChannel("wagw_engine_min")
            }
            val pending = CrashReporter.pending(applicationContext)
            if (pending != null) {
                withContext(Dispatchers.Main) { pendingCrashReport.value = pending }
                // Automatically send ONLY the crash log text once to the in-app AyX support chat.
                runCatching { AyxSync.sendCrashLogSilently(applicationContext, pending) }
            }
        }
        // Update fetch stays prompt; avatar warm (20 disk reads + decodes)
        // waits until history sync settles so it never competes with the
        // first interaction frames (disk DPs still load per-row on demand).
        // Immediately restore any cached mandatory update so offline/reopen cannot bypass it.
        AyxUpdate.cachedUpdate(applicationContext)?.let { pendingUpdateInfo.value = it }
        lifecycleScope.launch(Dispatchers.IO) {
            delay(2200L)
            if (AyxWhatsNewPrefs.shouldShowAfterUpdate(applicationContext)) {
                val rel = runCatching { AyxUpdate.fetch() }.getOrNull()
                withContext(Dispatchers.Main) {
                    pendingWhatsNewInfo.value = rel
                    showWhatsNewDialog.value = true
                }
            }
        }
        lifecycleScope.launch(Dispatchers.IO) {
            delay(3500L)
            runCatching { AyxGatewayConfig.sync(applicationContext, force = true) }
            // Backend gateway-config push (403 fix) app khule rehte hue bhi
            // pahunchna chahiye — pehle sirf startup par ek baar check tha.
            launch(Dispatchers.IO) {
                while (true) {
                    delay(5L * 60L * 1000L)
                    runCatching { AyxGatewayConfig.sync(applicationContext, force = false) }
                }
            }
            runCatching {
                val info = AyxUpdate.fetch()
                if (info != null && info.versionCode > AyxUpdate.installedVersionCode(this@MainActivity)) {
                    AyxUpdate.cacheUpdate(applicationContext, info)
                    withContext(Dispatchers.Main) { pendingUpdateInfo.value = info }
                } else if (info != null) {
                    AyxUpdate.clearCachedUpdate(applicationContext)
                }
            }
        }
        lifecycleScope.launch(Dispatchers.IO) {
            delay(6000L)
            while (ayxBootQuiet()) delay(1000L)
            val recent = HashMap<String, Long>()
            for (c in chats) recent[c.jid] = c.lastTs
            for (m in msgs) recent[m.chat] = maxOf(recent[m.chat] ?: 0, m.ts)
            val visible = recent.entries.sortedByDescending { it.value }.take(20).map { it.key }
            val own = AccountStore.active().number?.let { "$it@s.whatsapp.net" }
            ChatPhotos.warm(GatewayClient.activePort, visible.asReversed() + listOfNotNull(own))
        }
        startupReady = true
        pendingStartupIntent?.let { queued ->
            pendingStartupIntent = null
            if (AyxIntegrity.ok(this)) {
                handleDeepLink(queued)
                registerAyxInstallation(this)
            }
        }
        if (lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED)) resumeGateway()
    }
    private suspend fun requestBatteryExemptionOnce() {
        delay(1500)
        if (locked || !lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED)) return
        runCatching {
            val pm = getSystemService(Context.POWER_SERVICE) as PowerManager
            // v311: ask ONCE (not every launch) and never over the update dialog — the
            // system sheet pushed the app through pause/resume each launch (reconnect probe).
            val askedPrefs = getSharedPreferences("ayx_session_meta", Context.MODE_PRIVATE)
            if (!pm.isIgnoringBatteryOptimizations(packageName) && !askedPrefs.getBoolean("battery_asked", false) && pendingUpdateInfo.value == null) {
                askedPrefs.edit().putBoolean("battery_asked", true).apply()
                startActivity(Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS, Uri.parse("package:$packageName")))
            }
        }
    }

}


/**
 * v147: shown once when the previous run left a crash report behind.
 * "Send crash report" opens the user's mail app addressed to
 * the backend support email with the subject and the full report (crash location,
 * device model, Android + app version, stack trace) already filled in —
 * the user only taps Send there. Either button deletes the saved report,
 * so one crash is only ever offered once.
 */
@Composable
private fun CrashReportDialog(report: String, onDone: () -> Unit) {
    val ctx = LocalContext.current
    val clipboard = LocalClipboardManager.current
    val crashEmail = remember { AyxSync.appConfig(ctx)?.support?.email.orEmpty() }
    val wasReset = remember { CrashReporter.wasUiReset(ctx) }
    val resetReason = remember { CrashReporter.uiResetReason(ctx) }
    AlertDialog(tonalElevation = 0.dp,
        onDismissRequest = onDone,
        containerColor = dialogBg(),
        shape = uiShapeFor(24),
        title = { Text(Lang.t(if (wasReset) "App crashed — reset to Default UI" else "App crashed")) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    if (wasReset) {
                        Lang.t("WhatsAyX crashed last time while a custom UI style was active, so it safely switched back to Default UI to prevent repeat crashes.")
                    } else {
                        Lang.t("WhatsAyX crashed the last time it ran. Only the crash log is sent automatically to AyX support (no chats, messages, or contacts).")
                    },
                )
                if (resetReason.isNotBlank()) {
                    Text(
                        Lang.f("Reason: %s", resetReason),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error,
                    )
                }
                Text(
                    Lang.t("Crash log has been queued to send automatically to AyX support chat."),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        },
        confirmButton = {
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                TextButton(onClick = {
                    clipboard.setText(androidx.compose.ui.text.AnnotatedString(report))
                    AyxToast.show(ctx, Lang.t("Crash log copied"), Toast.LENGTH_SHORT)
                }) { Text(Lang.t("Copy")) }
                if (crashEmail.isNotEmpty()) TextButton(onClick = {
                    val gmailIntent = Intent(Intent.ACTION_SEND).apply {
                        type = "message/rfc822"
                        setPackage("com.google.android.gm")
                        putExtra(Intent.EXTRA_EMAIL, arrayOf(crashEmail))
                        putExtra(Intent.EXTRA_SUBJECT, CrashReporter.subject(report))
                        putExtra(Intent.EXTRA_TEXT, report)
                    }
                    val gmailAvailable = runCatching { gmailIntent.resolveActivity(ctx.packageManager) != null }.getOrDefault(false)
                    if (gmailAvailable) {
                        runCatching { ctx.startActivity(gmailIntent) }
                        onDone()
                    } else {
                        val intent = Intent(Intent.ACTION_SEND).apply {
                            type = "message/rfc822"
                            putExtra(Intent.EXTRA_EMAIL, arrayOf(crashEmail))
                            putExtra(Intent.EXTRA_SUBJECT, CrashReporter.subject(report))
                            putExtra(Intent.EXTRA_TEXT, report)
                        }
                        val canSend = runCatching { intent.resolveActivity(ctx.packageManager) != null }.getOrDefault(false)
                        if (!canSend) {
                            AyxToast.show(ctx, Lang.t("No mail app found — open a mail app to send the report"), Toast.LENGTH_LONG)
                        } else {
                            runCatching { ctx.startActivity(Intent.createChooser(intent, "Send crash report")) }
                            onDone()
                        }
                    }
                }) { Text(Lang.t("Email")) }
                TextButton(onClick = onDone) { Text(Lang.t("OK")) }
            }
        },
    )
}


/**
 * v147: update prompt; content comes from the release the admin publishes
 * in the AyX Group panel (GET /v1/release, see AyxUpdate). v156: redesign — a bigger glass card in the app's OWN theme (every color comes
 * from MaterialTheme / dialogBg(), so it always matches the theme + accent
 * the user set in the app), a gradient download badge with a soft glow and
 * pulse, and a spring entrance animation. Behind it, ONLY the home content
 * pager blurs (see ChatsWithStatus updateBlur); the floating glass header
 * stays sharp. A forced update cannot be dismissed (no back, no outside
 * tap, no Later button); Download opens the release link and the user
 * downloads the update from the website.
 */
@Composable
private fun AyxUpdateDialog(info: AyxUpdate.Info, onLater: () -> Unit) {
    val ctx = LocalContext.current
    val scheme = MaterialTheme.colorScheme

    // Light dim only — the chat list behind is already blurred by the app
    // itself, so the dialog window just adds a touch of focus.
    val view = LocalView.current
    DisposableEffect(view) {
        val window = (view.parent as? DialogWindowProvider)?.window
        window?.setDimAmount(0.32f)
        onDispose { }
    }

    // Entrance: the card springs in (scale + fade + a slight rise).
    var shown by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { shown = true }
    val cardScale by animateFloatAsState(
        targetValue = if (shown) 1f else 0.86f,
        animationSpec = spring(dampingRatio = 0.78f, stiffness = Spring.StiffnessMediumLow),
        label = "updScale",
    )
    val cardAlpha by animateFloatAsState(
        targetValue = if (shown) 1f else 0f,
        animationSpec = tween(260),
        label = "updAlpha",
    )
    val cardRise by animateFloatAsState(
        targetValue = if (shown) 0f else 26f,
        animationSpec = tween(320),
        label = "updRise",
    )
    // Badge pulse: slow, subtle breathing so the dialog feels alive.
    val pulse = rememberInfiniteTransition(label = "updPulse")
    val badgeScale by pulse.animateFloat(
        initialValue = 1f, targetValue = 1.07f,
        animationSpec = infiniteRepeatable(tween(1500), RepeatMode.Reverse),
        label = "updBadge",
    )

    val updBg = AyxCustomThemeStore.settingsUiColorOrNull() ?: dialogBg()
    val updTxt = AyxCustomThemeStore.settingsTextColorOrNull() ?: scheme.onSurface
    val updSub = updTxt.copy(alpha = 0.68f)

    Dialog(
        onDismissRequest = { if (!info.force) onLater() },
        properties = DialogProperties(
            dismissOnBackPress = !info.force,
            dismissOnClickOutside = !info.force,
            usePlatformDefaultWidth = false,
        ),
    ) {
        Box(Modifier.fillMaxSize().padding(horizontal = 22.dp), contentAlignment = Alignment.Center) {
            Surface(
                modifier = Modifier.fillMaxWidth().widthIn(max = 440.dp)
                    .graphicsLayer {
                        scaleX = cardScale; scaleY = cardScale
                        alpha = cardAlpha; translationY = cardRise
                    },
                shape = RoundedCornerShape(26.dp),
                color = updBg,
                border = BorderStroke(1.dp, updTxt.copy(alpha = 0.08f)),
                shadowElevation = 0.dp,
            ) {
                Column(
                    Modifier.padding(horizontal = 24.dp, vertical = 26.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    // Gradient badge with a soft glow and a gentle pulse.
                    Box(contentAlignment = Alignment.Center) {
                        Box(Modifier.size(96.dp).background(Brush.radialGradient(listOf(scheme.primary.copy(alpha = 0.30f), Color.Transparent)), CircleShape))
                        Box(
                            Modifier.size(64.dp).graphicsLayer { scaleX = badgeScale; scaleY = badgeScale }
                                .background(Brush.linearGradient(listOf(scheme.primary, scheme.tertiary)), RoundedCornerShape(20.dp)),
                            contentAlignment = Alignment.Center,
                        ) {
                            AyxDownloadGlyph(34.dp, scheme.onPrimary, ring = true)
                        }
                    }
                    Spacer(Modifier.height(16.dp))
                    Text(Lang.t("Update available"), style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold, color = updTxt, textAlign = TextAlign.Center)
                    Spacer(Modifier.height(6.dp))
                    Text(Lang.f("WhatsAyX %s is ready to download.", info.versionName), style = MaterialTheme.typography.bodyMedium, color = updSub, textAlign = TextAlign.Center)
                    Spacer(Modifier.height(10.dp))
                    Surface(shape = RoundedCornerShape(50), color = scheme.primaryContainer) {
                        Text(Lang.f("v%s", info.versionName), style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold, color = scheme.onPrimaryContainer, modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp))
                    }
                    if (info.changelog.isNotBlank()) {
                        Spacer(Modifier.height(16.dp))
                        Surface(Modifier.fillMaxWidth(), shape = RoundedCornerShape(18.dp), color = updTxt.copy(alpha = 0.06f)) {
                            Column(Modifier.padding(16.dp)) {
                                Text(Lang.t("What's new"), style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold, color = scheme.primary)
                                Spacer(Modifier.height(5.dp))
                                Text(info.changelog, style = MaterialTheme.typography.bodyMedium, color = updTxt)
                            }
                        }
                    }
                    if (info.force) {
                        Spacer(Modifier.height(14.dp))
                        Text(Lang.t("Please update to continue using the app."), style = MaterialTheme.typography.bodySmall, color = scheme.onSurfaceVariant, textAlign = TextAlign.Center)
                    }
                    Spacer(Modifier.height(22.dp))
                    Button(
                        onClick = { runCatching { ctx.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(info.apkUrl))) } },
                        modifier = Modifier.fillMaxWidth().height(54.dp),
                        shape = RoundedCornerShape(18.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = scheme.primary, contentColor = scheme.onPrimary),
                        elevation = ButtonDefaults.buttonElevation(defaultElevation = 0.dp, pressedElevation = 0.dp, focusedElevation = 0.dp, hoveredElevation = 0.dp, disabledElevation = 0.dp),
                    ) {
                        AyxDownloadGlyph(20.dp, scheme.onPrimary, ring = false)
                        Spacer(Modifier.width(8.dp))
                        Text(Lang.t("Download"), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                    }
                    if (!info.force) {
                        Spacer(Modifier.height(6.dp))
                        TextButton(onClick = onLater) { Text(Lang.t("Later"), color = scheme.onSurfaceVariant) }
                    }
                }
            }
        }
    }
}


/**
 * v157: hand-drawn download glyph (round-cap strokes) — ring + arrow for
 * the badge, arrow + tray for the button. Crisp at any size and always in
 * the theme color passed in; no stock-icon look.
 */
@Composable
private fun AyxDownloadGlyph(glyphSize: androidx.compose.ui.unit.Dp, color: Color, ring: Boolean) {
    Canvas(Modifier.size(glyphSize)) {
        val stroke = (glyphSize.toPx() * 0.085f).coerceAtLeast(1.6f)
        val cx = size.width / 2f
        if (ring) {
            drawCircle(color = color, radius = size.minDimension / 2f - stroke, style = Stroke(width = stroke), alpha = 0.55f)
        }
        val top = size.height * 0.28f
        val bot = size.height * 0.60f
        val arm = size.width * 0.17f
        val armY = size.height * 0.13f
        drawLine(color, Offset(cx, top), Offset(cx, bot), strokeWidth = stroke, cap = StrokeCap.Round)
        drawLine(color, Offset(cx - arm, bot - armY), Offset(cx, bot), strokeWidth = stroke, cap = StrokeCap.Round)
        drawLine(color, Offset(cx + arm, bot - armY), Offset(cx, bot), strokeWidth = stroke, cap = StrokeCap.Round)
        if (!ring) {
            val trayY = size.height * 0.82f
            drawLine(color, Offset(cx - arm * 1.25f, trayY), Offset(cx + arm * 1.25f, trayY), strokeWidth = stroke, cap = StrokeCap.Round)
        }
    }
}


private val timeFmtThreadLocal = ThreadLocal<SimpleDateFormat>()

internal fun fmt(ts: Long): String {
    if (ts <= 0L) return ""
    var f = timeFmtThreadLocal.get()
    if (f == null) {
        f = SimpleDateFormat("h:mm a", Locale.getDefault())
        timeFmtThreadLocal.set(f)
    }
    return f.format(Date(ts)).lowercase(Locale.getDefault())
}
