package ayx.whatsapp

import android.Manifest
import ayx.whatsapp.ui.AyxAnimatedScreen
import ayx.whatsapp.ui.AyxFadeInListItem
import ayx.whatsapp.ui.BlurElement
import ayx.whatsapp.ui.AnimationStyle
import ayx.whatsapp.ui.UiAnimationSettings
import ayx.whatsapp.ui.ayxDialogAlpha
import ayx.whatsapp.ui.ayxGlassAlpha
import ayx.whatsapp.ui.ayxMenuAlpha
import ayx.whatsapp.ui.ayxBlurBackground
import android.app.Activity
import android.content.Context
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.ui.zIndex
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.BitmapFactory
import android.graphics.Bitmap
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.PowerManager
import android.provider.MediaStore
import android.provider.OpenableColumns
import android.provider.Settings
import android.widget.Toast
import android.util.Base64
import android.view.WindowManager
import android.view.animation.PathInterpolator
import android.media.MediaMetadataRetriever
import android.media.MediaPlayer
import java.io.FileOutputStream
import java.io.File
import android.app.KeyguardManager
import android.app.NotificationManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.compose.animation.AnimatedVisibility
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.activity.result.PickVisualMediaRequest
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.key
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.systemGestureExclusion
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.Canvas
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.snapshots.SnapshotStateList
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.ui.BiasAlignment
import androidx.compose.ui.unit.sp
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.togetherWith
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.expandVertically
import androidx.compose.animation.shrinkVertically
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearOutSlowInEasing
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.graphics.StrokeCap
import kotlinx.coroutines.withTimeoutOrNull
import kotlinx.coroutines.withTimeout
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.foundation.gestures.calculatePan
import androidx.compose.foundation.gestures.calculateCentroid
import androidx.compose.ui.unit.IntSize
import androidx.media3.exoplayer.ExoPlayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.unit.IntOffset
import kotlin.math.pow
import kotlin.math.roundToInt
import android.provider.ContactsContract
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.AttachFile
import androidx.compose.material.icons.filled.PhotoCamera
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.DonutLarge
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Block
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.StarBorder
import androidx.compose.material.icons.filled.InsertDriveFile
import androidx.compose.material.icons.filled.CloudDownload
import androidx.compose.material.icons.filled.CloudUpload
import androidx.compose.material.icons.filled.FontDownload
import androidx.compose.material.icons.filled.TouchApp
import androidx.compose.material.icons.filled.MotionPhotosOff
import androidx.compose.material.icons.filled.Compress
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.Sync
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Crop
import androidx.compose.material.icons.filled.ContentCut
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.Animation
import androidx.compose.material.icons.filled.ArrowDownward
import androidx.compose.material.icons.filled.BlurLinear
import androidx.compose.material.icons.filled.Category
import androidx.compose.material.icons.filled.FlashOn
import androidx.compose.material.icons.filled.FormatShapes
import androidx.compose.material.icons.filled.Gesture
import androidx.compose.material.icons.filled.Grain
import androidx.compose.material.icons.filled.RotateRight
import androidx.compose.material.icons.filled.SelectAll
import androidx.compose.material.icons.filled.OpenInNew
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material.icons.filled.Timeline
import androidx.compose.material.icons.filled.Vibration
import androidx.compose.material.icons.filled.WaterDrop
import androidx.compose.material.icons.filled.ZoomIn
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInWindow
import androidx.compose.material.icons.filled.EmojiEmotions
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Email
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.filled.QuestionAnswer
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Wallpaper
import androidx.compose.material.icons.filled.BlurOn
import androidx.compose.material.icons.filled.Layers
import androidx.compose.material.icons.filled.MotionPhotosOn
import androidx.compose.material.icons.filled.SwapHoriz
import androidx.compose.material.icons.filled.ViewCarousel
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.VideoFile
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material.icons.filled.PushPin
import androidx.compose.ui.res.painterResource
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.LockOpen
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.NotificationsOff
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Checklist
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.QrCode2
import androidx.compose.material.icons.filled.RadioButtonUnchecked
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.DoneAll
import androidx.compose.material.icons.filled.Done
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.automirrored.filled.Reply
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Storage
import androidx.compose.material.icons.filled.DeleteSweep
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material.icons.filled.Repeat
import androidx.compose.material.icons.filled.PermMedia
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.Videocam
import androidx.compose.material.icons.filled.TextFields
import androidx.compose.material.icons.filled.Translate
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.Terminal
import androidx.compose.material.icons.filled.Memory
import androidx.compose.material.icons.filled.RemoveRedEye
import androidx.compose.material.icons.filled.CloudOff
import androidx.compose.material.icons.filled.Language
import androidx.compose.material.icons.filled.Chat
import androidx.compose.material.icons.filled.ChatBubbleOutline
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Public
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.VolumeOff
import androidx.compose.material.icons.filled.VolumeUp
import androidx.compose.material3.*
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.material3.pulltorefresh.rememberPullToRefreshState
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.luminance
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.foundation.basicMarquee
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.LinkAnnotation
import androidx.compose.ui.text.TextLinkStyles
import androidx.compose.ui.text.withLink
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.animation.animateContentSize
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.window.DialogWindowProvider
import androidx.compose.ui.window.PopupProperties
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.core.content.ContextCompat
import androidx.core.content.FileProvider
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

private const val APP_NAME = "WhatsAyX"
internal val IOS_BLUE = Color(0xFF0A84FF)
private val AYX_GREEN = Color(0xFF25D366)
private val AYX_RED = Color(0xFFFF5A5A)

// One shared background for ALL dialogs/sheets app-wide. Follows the active theme:
// black in dark / amoled, white in light. (A hair off pure values so there's a faint edge.)
@Composable
internal fun dialogBg(): Color {
    val dark = MaterialTheme.colorScheme.surface.luminance() < 0.5f
    return if (dark) Color(0xFF0A0A0A) else Color(0xFFFFFFFF)
}

private const val PRIVACY_TEXT = """WA Gateway runs entirely on your device. It does not collect, sell, or send your chats, contacts, or personal data to us or any third party.

1. Local only. Your WhatsApp session, messages, and media stay on your phone. There is no server owned by us.

2. WhatsApp. The app connects to WhatsApp's own servers to work as a linked device, exactly like WhatsApp Web.

3. AI auto-reply (optional). If you turn on AI reply, only the incoming message text is sent to the AI provider you configure (e.g. Groq) to generate a reply. This uses your own API key and is your choice. Keep it off if you don't want it.

4. Media and history. Saved media and message logs are stored only inside this app on your device. Unlink/reset or clearing app data removes them.

5. No tracking. No analytics, no ads, no telemetry.

6. Your responsibility. This is an unofficial WhatsApp tool. WhatsApp may restrict or ban accounts that use automation. Do not use it for spam. Use at your own risk.

By continuing you agree to use this app responsibly and accept these terms."""

class MainActivity : ComponentActivity() {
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

    private fun handleDeepLink(intent: Intent?) {
        intent?.getStringExtra("openChat")?.let { AppNav.pendingOpenChat.value = it }
        // v291: a tapped notification carries its account — when it is not
        // the active account, the app switches to it in-process first.
        intent?.getStringExtra(NotificationHelper.EXTRA_OPEN_ACCOUNT)?.let { AppNav.pendingOpenAccount.value = it }
        if (intent?.getBooleanExtra(NotificationHelper.EXTRA_OPEN_AYX_UPDATES, false) == true) {
            AppNav.pendingOpenAyxUpdatesTab.value = intent.getIntExtra(NotificationHelper.EXTRA_OPEN_AYX_TAB, 0)
            AppNav.pendingOpenAyxUpdates.value = true
        }
        intent?.data?.let { uri ->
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
            val phone = ayxOwnPhoneE164(ctx) ?: return
            val json = org.json.JSONObject().apply {
                put("phone_number", phone)
                put("device_name", device)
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
                        hbCode == 200 -> { ayxSyncInstallProfile(ctx, savedToken, device); AyxSync.foregroundSync(ctx); return@synchronized }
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
                    val errMsg = "HTTP " + code + if (errCode != null) " (" + errCode + ")" else ""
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
        if (!AyxIntegrity.ok(this)) return
        handleDeepLink(intent)
        registerAyxInstallation(this)
    }

    override fun onResume() {
        super.onResume()
        // Foreground pulse: keep the panel's last-seen honest during real
        // use, not only at cold start (60s throttle inside the helper).
        if (AyxIntegrity.ok(this)) {
            ayxForegroundHeartbeat()
            AyxSync.foregroundSync(this)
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
        super.onStop()
        // v308: force-flush the chat cache when leaving, so a quick kill
        // never leaves a stale cache (restart shows the latest data).
        ChatCache.forceNextSave()
        CoroutineScope(Dispatchers.IO).launch {
            runCatching { GatewayClient.setForeground(false, NodeRuntime.PORT) }
            if (AccountStore.accounts().size >= 2) runCatching { GatewayClient.setForeground(false, NodeRuntime.PORT2) }
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        // v304: Orion-store system splash — installSplashScreen() BEFORE
        // super.onCreate() so the OS hands over at the first frame. The
        // system splash now SHOWS the animated icon (teal blob springs
        // open, AyX X pops in, 900ms, hardware-accelerated on the
        // RenderThread). Hold only until the local chat cache is ready
        // (capped at 950ms, min 650ms so the icon animation is visible)
        // so the first frame after the splash is the chat list, never a
        // skeleton — and the splash never blocks startup on Node or
        // network. Exit is the Orion M3 motion: icon scales 1.6x over
        // 320ms on the M3 emphasized easing, view fades to 0 over 320ms.
        installSplashScreen().apply {
            val t0 = android.os.SystemClock.elapsedRealtime()
            setKeepOnScreenCondition {
                val elapsed = android.os.SystemClock.elapsedRealtime() - t0
                (!ayxChatsCacheReady.value && elapsed < 850) || elapsed < 550
            }
            setOnExitAnimationListener { p ->
                try {
                    val interp = PathInterpolator(0.2f, 0f, 0f, 1f)
                    val icon = p.iconView
                    if (icon != null) {
                        icon.animate().scaleX(1.65f).scaleY(1.65f).alpha(0f)
                            .setDuration(380).setInterpolator(interp).start()
                    } else {
                        p.view.animate().scaleX(1.35f).scaleY(1.35f)
                            .setDuration(380).setInterpolator(interp).start()
                    }
                    p.view.animate().withLayer().alpha(0f).setDuration(380).setInterpolator(interp)
                        .withEndAction { runCatching { p.remove() } }.start()
                } catch (t: Throwable) {
                    runCatching { p.remove() }
                }
            }
        }
        // v306: NO enableEdgeToEdge() call and NO window-background drop
        // here — both were v304 additions and are reverted together with
        // the rest of the v304 header/inset cluster (see the Scaffold in
        // GatewayApp): that cluster is what broke the home header on cold
        // restarts (user report 2026-11-19 — correct right after the
        // update, ruined after restarting the app). Window/startup
        // behaviour is exactly v303's again.
        super.onCreate(savedInstanceState)
        // v147: from here on, any crash is saved as a report file and the
        // user is offered a one-tap email report on the next launch.
        CrashReporter.install(applicationContext)
        // v292: "AyX running" foreground notice removed on user order —
        // delete the leftover channel(s) so the row disappears from
        // Settings > Notifications. One-time cleanup; harmless if the
        // channels are already gone.
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            runCatching {
                val nm = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
                nm.deleteNotificationChannel("wagw_engine")
                nm.deleteNotificationChannel("wagw_engine_min")
            }
        }
        // v192 anti-mod guard (user spec 2026-10-27, supersedes the old
        // dead-block-screen branch): a re-signed/modded build closes
        // immediately and opens imayx.in in the browser — no dialog,
        // no delay, no block screen. The gateway is never started
        // (NodeService and NodeRuntime are gated on the same verdict).
        // Debuggable builds always pass, so AndroidIDE test builds
        // can never lock.
        NodeBridge.nativeInit(applicationContext)
        AyxHere.init(applicationContext)
        if (!AyxIntegrity.enforceAtStartup(this)) return

        handleDeepLink(intent)
        // Stamp the foreground-heartbeat throttle so this launch's register
        // run and the first onResume don't double-fire a heartbeat.
        lastAyxPulseMs = android.os.SystemClock.elapsedRealtime()
        registerAyxInstallation(this)
        AyxUpdatesWorker.enqueue(applicationContext)

        // v147: pick up any crash report the previous run left behind, and
        // run the light update check off the main thread (fail-open: any
        // error simply means no update dialog).
        pendingCrashReport.value = CrashReporter.pending(applicationContext)
        Thread {
            runCatching {
                val info = AyxUpdate.fetch()
                if (info != null && info.versionCode > AyxUpdate.installedVersionCode(this)) {
                    pendingUpdateInfo.value = info
                }
            }
        }.start()

        // D: Battery optimization exemption — ask once per launch until granted,
        // so Doze can't silently kill the Node gateway socket. The manual
        // settings button ("Allow battery (no optimization)") stays as-is.
        window.decorView.postDelayed({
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
        }, 1500)

        // v295: launch must be FAST — the first frame is the chat list,
        // not a splash. Only the stores the first frame actually reads
        // (theme / look & feel / font / UI style / chat style / emoji /
        // lyrics style / account / icon style / animation style) init
        // here on the main thread. The rest used to init here too — ~9
        // more SharedPreferences files read + parsed on the main thread
        // before setContent, which is a real chunk of the black freeze
        // between the system splash and the first frame (video 1: the
        // ~0.5s black frame after the logo). They now init on a
        // background thread below: all of them read from in-memory maps
        // / state with safe defaults, so the first composition is
        // correct and they fill in within milliseconds. (LyricsStyle,
        // ChatStyle, EmojiStore and AccountStore stay on the main thread
        // on purpose — lyrics is LOCKED, chat style drives the LOCKED
        // header, emoji drives message rendering, and the gateway port
        // below is picked from the account store.)
        ThemeStore.init(applicationContext)
        LookFeelStore.init(applicationContext)
        FontStore.init(applicationContext)
        UiStyleStore.init(applicationContext)
        ChatStyle.init(applicationContext)
        GlassBubblesStore.init(applicationContext)
        AyxHeaderSettings.init(applicationContext)
        EmojiStore.init(applicationContext)
        LyricsStyleStore.init(applicationContext)
        IconStyleSettings.init(applicationContext)
        ayx.whatsapp.ui.UiAnimationSettings.init(applicationContext)
        // v290 (Feature 4/5): multi-account store — which WhatsApp account
        // is active (auth dir / data dir) + the saved number per account.
        AccountStore.init(applicationContext)
        // v295: the non-first-frame stores init off the main thread (see
        // above). Order inside the thread is irrelevant — each init is
        // idempotent and none of them is read before it lands.
        Thread {
            StatusData.init(applicationContext)
            StatusFlags.init(applicationContext)
            SetName.init(applicationContext)
            GroupNameStore.init(applicationContext)
            GroupReadStore.init(applicationContext)
            TextAnimSettings.init(applicationContext)
            MessageMotionSettings.init(applicationContext)
            IosSelectionSettings.init(applicationContext)
            TranslateStore.init(applicationContext)
        }.start()
        // v291: point the gateway client at the ACTIVE account's port
        // (account 1 → 8765 main process, account 2 → 8766 :gateway2).
        // The client is re-pointed again on every in-process switch.
        GatewayClient.setGatewayPort(GatewayClient.portForAccount(AccountStore.activeId()))
        // v297: load the local chat cache on a background thread DURING the
        // splash (never the main thread, never the network). The first
        // frame already shows the cached chats; the poll later replaces
        // them with live data and re-saves the cache. The splash exits
        // the moment the cache is ready — the Node/gateway poll NEVER
        // gates it. Runs here (not in GatewayApp) so it also runs when
        // the PrivacyGate shows first and GatewayApp never composes.
        // v302: the forced 700ms minimum hold is gone. It existed so
        // the old Compose splash animation could play, but the Orion
        // SYSTEM splash now carries the launch animation (900ms,
        // hardware-accelerated) — holding the Compose splash another
        // 700ms after the cache was already ready was pure startup lag.
        // v304: ContactStore.init + NodeRuntime.ensureStarted run here
        // too (same background thread, before the cache load) so the
        // first frame already has contact names and the gateway is
        // already booting — the splash cap (950ms) still bounds this,
        // and all three calls are idempotent / safe off the main thread.
        // GatewayClient.initDpCacheDir points the disk DP cache at the
        // app cache dir (see GatewayClient.dpBytesOn).
        Thread {
            ContactStore.init(applicationContext)
            NodeRuntime.ensureStarted(applicationContext)
            GatewayClient.initDpCacheDir(applicationContext.cacheDir)
            val (msgs, ch) = ChatCache.load(applicationContext, AccountStore.activeId())
            ayxCachedMessages.value = msgs
            ayxCachedChats.value = ch
            if (msgs.isNotEmpty() || ch.isNotEmpty()) ayxChatsFirstLoadDone.value = true
            ayxChatsCacheReady.value = true
            ayxSplashReady.value = true
        }.start()
        setContent {
            val sysDark = isSystemInDarkTheme()
            val mode = ThemeStore.mode.value
            // v270 Look & feel: theme = light | dusk | dark | oled, or
            // "system" (follows the OS). "dark" is a real mode again.
            val theme = when (mode) {
                "light", "dusk", "dark", "oled" -> mode
                else -> if (sysDark) "dark" else "light"
            }
            val dark = theme != "light"
            val appCtx = LocalContext.current
            val palette = LookFeelStore.currentPalette()
            val accent = if (ThemeStore.accent.value == "palette")
                LookFeelStore.palettePrimary(dark) else ThemeStore.accentColor()
            val scheme = lookFeelScheme(
                theme = theme,
                palette = palette,
                materialYou = LookFeelStore.materialYou.value,
                accent = accent,
                ctx = appCtx,
                dark = dark,
            )
            // v270: Boost / Smooth motion prefers the display's max refresh
            // rate; reading these states here subscribes the root so the
            // SideEffect below re-runs when they change.
            val perfHigh = LookFeelStore.resolvedPerf(appCtx) == "boost" || LookFeelStore.smoothMotion.value
            val appTypo = FontStore.typographyFor(FontStore.appFamily(LocalContext.current))
            CompositionLocalProvider(LocalUiStyle provides rememberUiStyle()) {
                MaterialTheme(colorScheme = scheme, typography = appTypo, shapes = rememberUiShapes()) {
                val view = LocalView.current
                val barColor = MaterialTheme.colorScheme.surface
                SideEffect {
                    val window = (view.context as Activity).window
                    WindowCompat.setDecorFitsSystemWindows(window, false)
                    window.statusBarColor = android.graphics.Color.TRANSPARENT
                    window.navigationBarColor = android.graphics.Color.TRANSPARENT
                    if (Build.VERSION.SDK_INT >= 29) { window.isStatusBarContrastEnforced = false; window.isNavigationBarContrastEnforced = false }
                    WindowCompat.getInsetsController(window, view).isAppearanceLightStatusBars = !dark
                    // v270 Look & feel: Boost / Smooth motion prefers the
                    // display's max refresh rate; 0 = no preference.
                    try {
                        val attrs = window.attributes
                        attrs.preferredRefreshRate = if (perfHigh) {
                            val dm = view.context.getSystemService(Context.DISPLAY_SERVICE) as? android.hardware.display.DisplayManager
                            dm?.getDisplay(android.view.Display.DEFAULT_DISPLAY)?.supportedModes?.maxOfOrNull { it.refreshRate } ?: 0f
                        } else 0f
                        window.attributes = attrs
                    } catch (_: Exception) { }
                }
                // v304: the Compose splash overlay is GONE — the Orion
                // SYSTEM splash (installSplashScreen, 900ms icon + M3
                // exit) is the only splash now. The old Compose overlay
                // duplicated it: a second brand screen + a 250ms
                // crossfade that held the first frame behind an alpha
                // ramp. GatewayApp renders directly at full alpha, so
                // the first frame after the system splash is the chat
                // list itself. (ayxSplashReady is still set by the
                // onCreate cache thread but no longer read anywhere —
                // harmless, kept so the thread's contract is unchanged.)
                Box(Modifier.fillMaxSize()) {
                    Surface(Modifier.fillMaxSize()) {
                        val ctx = LocalContext.current
                        val prefs = remember { ctx.getSharedPreferences("wagw", Context.MODE_PRIVATE) }
                        var agreed by remember { mutableStateOf(prefs.getBoolean("privacy_agreed", false)) }
                        if (!agreed) PrivacyGate { prefs.edit().putBoolean("privacy_agreed", true).apply(); agreed = true }
                        else GatewayApp(updateBlur = pendingUpdateInfo.value != null)
                    }
                    // v271 Orion ThemeReveal — washes the new theme in from
                    // the tap point on theme / palette changes.
                    AyxThemeRevealOverlay()
                    // v147: the update dialog wins over the crash dialog —
                    // a forced update locks the app until it is installed.
                    val upd = pendingUpdateInfo.value
                    if (upd != null) {
                        AyxUpdateDialog(info = upd, onLater = { pendingUpdateInfo.value = null })
                    } else {
                        pendingCrashReport.value?.let { report ->
                            CrashReportDialog(
                                report = report,
                                onDone = {
                                    CrashReporter.clear(applicationContext)
                                    pendingCrashReport.value = null
                                },
                            )
                        }
                    }
                }
            }
            }
        }
    }
}

/**
 * v147: shown once when the previous run left a crash report behind.
 * "Send crash report" opens the user's mail app addressed to
 * raju@imayx.in with the subject and the full report (crash location,
 * device model, Android + app version, stack trace) already filled in —
 * the user only taps Send there. Either button deletes the saved report,
 * so one crash is only ever offered once.
 */
@Composable
private fun CrashReportDialog(report: String, onDone: () -> Unit) {
    val ctx = LocalContext.current
    AlertDialog(
        onDismissRequest = onDone,
        title = { Text("App crashed") },
        text = {
            Text(
                "WhatsAyX crashed the last time it ran. Please send the crash report so the " +
                    "problem can be found and fixed. It includes where the app crashed, your " +
                    "device model and Android version."
            )
        },
        confirmButton = {
            TextButton(onClick = {
                // v247: Open Gmail DIRECTLY (user order) — no chooser.
                // Falls back to chooser if Gmail not installed.
                val gmailIntent = Intent(Intent.ACTION_SEND).apply {
                    type = "message/rfc822"
                    setPackage("com.google.android.gm")
                    putExtra(Intent.EXTRA_EMAIL, arrayOf("raju@imayx.in"))
                    putExtra(Intent.EXTRA_SUBJECT, CrashReporter.subject(report))
                    putExtra(Intent.EXTRA_TEXT, report)
                }
                val gmailAvailable = runCatching { gmailIntent.resolveActivity(ctx.packageManager) != null }.getOrDefault(false)
                if (gmailAvailable) {
                    runCatching { ctx.startActivity(gmailIntent) }
                    onDone()
                } else {
                    // Fallback: generic chooser
                    val intent = Intent(Intent.ACTION_SEND).apply {
                        type = "message/rfc822"
                        putExtra(Intent.EXTRA_EMAIL, arrayOf("raju@imayx.in"))
                        putExtra(Intent.EXTRA_SUBJECT, CrashReporter.subject(report))
                        putExtra(Intent.EXTRA_TEXT, report)
                    }
                    val canSend = runCatching { intent.resolveActivity(ctx.packageManager) != null }.getOrDefault(false)
                    if (!canSend) {
                        Toast.makeText(ctx, "No mail app found — open a mail app to send the report", Toast.LENGTH_LONG).show()
                    } else {
                        runCatching { ctx.startActivity(Intent.createChooser(intent, "Send crash report")) }
                        onDone()
                    }
                }
            }) { Text("Send crash report") }
        },
        dismissButton = { TextButton(onClick = onDone) { Text("Not now") } },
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
                shape = RoundedCornerShape(30.dp),
                color = dialogBg(),   // v311: opaque — the translucent card let the blurred list show through the text
                border = BorderStroke(1.dp, scheme.primary.copy(alpha = 0.22f)),
                shadowElevation = 24.dp,
            ) {
                Column(
                    Modifier.padding(horizontal = 26.dp, vertical = 28.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    // Gradient badge with a soft glow and a gentle pulse.
                    Box(contentAlignment = Alignment.Center) {
                        // Soft ROUND light behind the badge (radial fade — round by construction).
                        Box(Modifier.size(104.dp).background(Brush.radialGradient(listOf(scheme.primary.copy(alpha = 0.38f), Color.Transparent)), CircleShape))
                        // Rounded-box tile: gradient fill + hand-drawn glyph.
                        Box(
                            Modifier.size(64.dp).graphicsLayer { scaleX = badgeScale; scaleY = badgeScale }
                                .background(Brush.linearGradient(listOf(scheme.primary, scheme.tertiary)), RoundedCornerShape(20.dp)),
                            contentAlignment = Alignment.Center,
                        ) {
                            AyxDownloadGlyph(34.dp, scheme.onPrimary, ring = true)
                        }
                    }
                    Spacer(Modifier.height(18.dp))
                    Text("Update available", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold, color = scheme.onSurface, textAlign = TextAlign.Center)
                    Spacer(Modifier.height(6.dp))
                    Text("WhatsAyX ${info.versionName} is ready to download.", style = MaterialTheme.typography.bodyMedium, color = scheme.onSurfaceVariant, textAlign = TextAlign.Center)
                    Spacer(Modifier.height(10.dp))
                    Surface(shape = RoundedCornerShape(50), color = scheme.primaryContainer) {
                        Text("v${info.versionName}", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold, color = scheme.onPrimaryContainer, modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp))
                    }
                    if (info.changelog.isNotBlank()) {
                        Spacer(Modifier.height(18.dp))
                        Surface(Modifier.fillMaxWidth(), shape = RoundedCornerShape(18.dp), color = scheme.surfaceVariant.copy(alpha = 0.55f)) {
                            Column(Modifier.padding(16.dp)) {
                                Text("What's new", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold, color = scheme.primary)
                                Spacer(Modifier.height(5.dp))
                                Text(info.changelog, style = MaterialTheme.typography.bodyMedium, color = scheme.onSurface)
                            }
                        }
                    }
                    if (info.force) {
                        Spacer(Modifier.height(14.dp))
                        Text("Please update to continue using the app.", style = MaterialTheme.typography.bodySmall, color = scheme.onSurfaceVariant, textAlign = TextAlign.Center)
                    }
                    Spacer(Modifier.height(22.dp))
                    Button(
                        onClick = { runCatching { ctx.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(info.apkUrl))) } },
                        modifier = Modifier.fillMaxWidth().height(54.dp),
                        shape = RoundedCornerShape(18.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = scheme.primary, contentColor = scheme.onPrimary),
                        elevation = ButtonDefaults.buttonElevation(defaultElevation = 6.dp),
                    ) {
                        AyxDownloadGlyph(20.dp, scheme.onPrimary, ring = false)
                        Spacer(Modifier.width(8.dp))
                        Text("Download", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                    }
                    if (!info.force) {
                        Spacer(Modifier.height(6.dp))
                        TextButton(onClick = onLater) { Text("Later", color = scheme.onSurfaceVariant) }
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

private val timeFmt = SimpleDateFormat("h:mm a", Locale.getDefault())
private fun fmt(ts: Long) = if (ts > 0) timeFmt.format(Date(ts)).lowercase(Locale.getDefault()) else ""

object ChatFlags {
    val hidden = androidx.compose.runtime.mutableStateMapOf<String, Boolean>()
    val locked = androidx.compose.runtime.mutableStateMapOf<String, Boolean>()
    // chat jid -> epoch millis until which the chat is muted (Long.MAX_VALUE = permanently)
    val muteUntil = androidx.compose.runtime.mutableStateMapOf<String, Long>()
    const val MUTE_FOREVER = Long.MAX_VALUE
    var reveal by androidx.compose.runtime.mutableStateOf(false)
    var prefs: android.content.SharedPreferences? = null
    private fun save() {
        prefs?.edit()
            ?.putStringSet("hidden", hidden.keys.toSet())
            ?.putStringSet("locked", locked.keys.toSet())
            ?.putStringSet("mute", muteUntil.entries.map { it.key + "|" + it.value }.toSet())
            ?.apply()
    }
    fun loadMutes() { prefs?.getStringSet("mute", emptySet())?.forEach { val i = it.lastIndexOf('|'); if (i > 0) muteUntil[it.substring(0, i)] = it.substring(i + 1).toLongOrNull() ?: 0L } }
    // load from prefs on demand (e.g. the background service checking mute before posting a notification)
    fun ensure(ctx: android.content.Context) {
        if (prefs != null) return
        val p = ctx.getSharedPreferences("wagw", android.content.Context.MODE_PRIVATE)
        prefs = p
        p.getStringSet("hidden", emptySet())?.forEach { hidden[it] = true }
        p.getStringSet("locked", emptySet())?.forEach { locked[it] = true }
        loadMutes()
    }
    fun toggleHidden(jid: String) { if (hidden[jid] == true) hidden.remove(jid) else hidden[jid] = true; save() }
    fun toggleLocked(jid: String) { if (locked[jid] == true) locked.remove(jid) else locked[jid] = true; save() }
    fun muteFor(jid: String, millis: Long) { muteUntil[jid] = if (millis >= MUTE_FOREVER) MUTE_FOREVER else System.currentTimeMillis() + millis; save() }
    fun unmute(jid: String) { muteUntil.remove(jid); save() }
    fun isMuted(jid: String): Boolean { val u = muteUntil[jid] ?: return false; if (u == MUTE_FOREVER) return true; if (u > System.currentTimeMillis()) return true; muteUntil.remove(jid); return false }
}

// per-status-sender flags — same idea as ChatFlags but for the Status tab (long-press = mute / hide / lock)
object StatusFlags {
    val muted = androidx.compose.runtime.mutableStateMapOf<String, Boolean>()
    val hidden = androidx.compose.runtime.mutableStateMapOf<String, Boolean>()
    val locked = androidx.compose.runtime.mutableStateMapOf<String, Boolean>()
    var reveal by androidx.compose.runtime.mutableStateOf(false)
    private var prefs: android.content.SharedPreferences? = null
    // status senders come in several jid shapes (…@s.whatsapp.net, …:12@…, lid) — key by the digits only so a flag sticks
    fun keyOf(sender: String): String = sender.substringBefore("@").substringBefore(":").filter { it.isDigit() }.ifBlank { sender }
    fun init(ctx: Context) {
        if (prefs != null) return
        prefs = ctx.getSharedPreferences("statusflags", Context.MODE_PRIVATE)
        prefs?.getStringSet("muted", emptySet())?.forEach { muted[it] = true }
        prefs?.getStringSet("hidden", emptySet())?.forEach { hidden[it] = true }
        prefs?.getStringSet("locked", emptySet())?.forEach { locked[it] = true }
    }
    private fun save() { prefs?.edit()?.putStringSet("muted", muted.keys.toSet())?.putStringSet("hidden", hidden.keys.toSet())?.putStringSet("locked", locked.keys.toSet())?.apply() }
    fun isMuted(sender: String) = muted[keyOf(sender)] == true
    fun isHidden(sender: String) = hidden[keyOf(sender)] == true
    fun isLocked(sender: String) = locked[keyOf(sender)] == true
    fun toggleMuted(sender: String) { val k = keyOf(sender); if (muted[k] == true) muted.remove(k) else muted[k] = true; save() }
    fun toggleHidden(sender: String) { val k = keyOf(sender); if (hidden[k] == true) hidden.remove(k) else hidden[k] = true; save() }
    fun toggleLocked(sender: String) { val k = keyOf(sender); if (locked[k] == true) locked.remove(k) else locked[k] = true; save() }
}

// Message translation: mode (off / manual double-tap / auto-all) + target language, persisted.
// cache holds msgId -> translated text so a translated bubble shows its translation under the original.
object TranslateStore {
    var mode by androidx.compose.runtime.mutableStateOf("manual")   // off | manual | auto
    var lang by androidx.compose.runtime.mutableStateOf("English")
    var configured by androidx.compose.runtime.mutableStateOf(false)   // user picked a language at least once
    val cache = androidx.compose.runtime.mutableStateMapOf<String, String>()
    private var prefs: android.content.SharedPreferences? = null
    fun init(ctx: Context) {
        if (prefs != null) return
        val p = ctx.getSharedPreferences("translate", Context.MODE_PRIVATE)
        prefs = p
        mode = p.getString("mode", "manual") ?: "manual"
        lang = p.getString("lang", "English") ?: "English"
        configured = p.getBoolean("configured", false)
    }
    private fun save() { prefs?.edit()?.putString("mode", mode)?.putString("lang", lang)?.putBoolean("configured", configured)?.apply() }
    fun chooseMode(m: String) { mode = m; save() }
    fun chooseLang(l: String) { lang = l; configured = true; save() }
    fun enabled() = mode != "off"
}


private fun isUsableWaName(name: String?): Boolean {
    val s = name?.trim() ?: return false
    if (s.isEmpty() || s == "~" || s == "Unknown" || s == "Unknown contact" || s == "Group") return false
    val phoneLike = s.all { it.isDigit() || it == '+' || it == ' ' || it == '-' || it == '(' || it == ')' }
    if (phoneLike && s.count { it.isDigit() } >= 6) return false
    return true
}

private fun syncPushNamesIntoStore(msgs: List<GatewayClient.Msg>, chats: List<GatewayClient.ChatInfo>) {
    for (m in msgs) {
        if (m.fromMe || !isUsableWaName(m.name)) continue
        val clean = m.name.trim()
        if (m.chat.endsWith("@g.us")) {
            val s = m.sender?.trim().orEmpty()
            if (s.isNotEmpty() && !s.endsWith("@g.us")) ContactStore.put(s, clean)
        } else {
            ContactStore.put(m.chat, clean)
        }
    }
    for (c in chats) {
        if (c.jid.endsWith("@g.us") || !isUsableWaName(c.name)) continue
        ContactStore.put(c.jid, c.name.trim())
    }
}

private fun chatTitle(msgs: List<GatewayClient.Msg>, infoName: String? = null, infoChatName: String? = null): String {
    val chat = msgs.firstOrNull()?.chat ?: return "Unknown"
    if (chat.endsWith("@g.us")) {
        // GROUP: the title is the GROUP SUBJECT — never the last sender's
        // name. (Baileys' pushName on a group message is the sender's name,
        // and ContactStore/SetName match by digit number, so both old paths
        // could put a person's name on a group row.) Sources in order:
        // user alias (GroupNameStore) -> Baileys subject (chatName on any
        // message, or GroupNameStore cache) -> "Group" fallback.
        GroupNameStore.nameFor(chat)?.let { if (it.isNotBlank()) return it }
        if (!infoChatName.isNullOrBlank()) return infoChatName
        if (!infoName.isNullOrBlank()) return infoName
        msgs.firstOrNull { !it.chatName.isNullOrBlank() }?.chatName?.let { return it }
        return "Group"
    }
    ContactStore.nameFor(chat)?.let { if (it.isNotBlank()) return it }
    if (isUsableWaName(infoName)) return infoName!!.trim()
    msgs.firstOrNull { !it.fromMe && isUsableWaName(it.name) }?.let { return it.name.trim() }
    return when {
        chat.endsWith("@lid") -> "Unknown contact"   // hidden WhatsApp id, not a phone number
        else -> { val n = chat.substringBefore("@").filter { it.isDigit() }; if (n.isNotBlank()) "+" + n else "Unknown" }
    }
}

/**
 * v178: header title for the OPEN chat (ChatGlassHeader's `name`).
 * The old path fed chatTitle() ONLY the global 200-message poll feed —
 * but that feed carries just the newest 200 messages across ALL chats,
 * while the chat screen's own bubbles come from per-chat paged history
 * (getChatMessages). So a chat whose messages had aged out of the poll
 * feed hit chatTitle's empty-list early return ("Unknown") even though
 * its bubbles rendered fine and its DP loaded fine (Avatar/dpCache are
 * keyed by JID alone, independent of messages) — exactly the reported
 * screenshot: real photo + "Unknown". The home row never showed this
 * because chatTitleOfRow falls back to the gateway ChatInfo name when
 * its message list is empty. This helper mirrors the row's resolution
 * for the header: ContactStore (device + WhatsApp + alias) -> gateway
 * ChatInfo name -> incoming push name from whatever feed messages exist
 * -> phone digits -> "Unknown" only when the id genuinely carries no
 * digits and no name anywhere. Groups keep chatTitle's subject rules,
 * plus the ChatInfo subject fallback the row already uses. chatTitle
 * and chatTitleOfRow themselves are untouched.
 */
private fun chatHeaderTitle(jid: String, feedMsgs: List<GatewayClient.Msg>, chats: List<GatewayClient.ChatInfo>): String {
    if (jid.endsWith("@g.us")) {
        GroupNameStore.nameFor(jid)?.let { if (it.isNotBlank()) return it }
        chats.firstOrNull { it.jid == jid }?.let { info ->
            if (!info.chatName.isNullOrBlank()) return info.chatName
            if (!info.name.isNullOrBlank()) return info.name
        }
        feedMsgs.firstOrNull { !it.chatName.isNullOrBlank() }?.chatName?.let { return it }
        return "Group"
    }
    ContactStore.nameFor(jid)?.let { if (it.isNotBlank()) return it }
    chats.firstOrNull { it.jid == jid }?.let { info ->
        if (isUsableWaName(info.name)) return info.name.trim()
    }
    feedMsgs.firstOrNull { !it.fromMe && isUsableWaName(it.name) }?.let { return it.name.trim() }
    if (jid.endsWith("@lid")) return "Unknown contact"
    val n = jid.substringBefore("@").filter { it.isDigit() }
    return if (n.isNotBlank()) "+$n" else "Unknown"
}

/** Display name of a group message's sender (for the "Sender: text" preview). */
private fun groupSenderName(m: GatewayClient.Msg): String {
    if (!m.sender.isNullOrBlank()) {
        ContactStore.nameFor(m.sender)?.let { if (it.isNotBlank()) return it }
        if (isUsableWaName(m.name)) return m.name.trim()
        val n = m.sender.substringBefore("@").filter { it.isDigit() }
        if (n.isNotBlank()) return "+$n"
    }
    if (isUsableWaName(m.name)) return m.name.trim()
    return "Someone"
}

/**
 * One-line preview for a chat-list row / action sheet.
 * Never blank when a last message exists: text -> media placeholder ->
 * "[message]". Group rows prefix the sender ("Sender: text"); own messages
 * prefix "You: "; 1:1 incoming messages have no prefix.
 * v306: a stored opaque blob (older builds could save one as Msg.text) is
 * NOT text — it falls through to the media placeholder like blank text.
 */
private fun chatPreview(m: GatewayClient.Msg, isGroup: Boolean): String {
    val body = when {
        m.deleted -> "deleted"
        m.text.isNotBlank() && !GatewayClient.isOpaqueBlobText(m.text) -> m.text
        m.mediaType != null -> if (m.mediaType == "sticker") "Sticker" else "[${m.mediaType}]"
        m.mediaName != null -> "[media]"
        else -> "[message]"
    }
    return when {
        m.fromMe -> "You: $body"
        isGroup -> "${groupSenderName(m)}: $body"
        else -> body
    }
}

private fun decodeThumb(b64: String?): ImageBitmap? = b64?.let {
    runCatching { val by = Base64.decode(it, Base64.DEFAULT); BitmapFactory.decodeByteArray(by, 0, by.size)?.asImageBitmap() }.getOrNull()
}

private fun downloadMedia(scope: CoroutineScope, ctx: Context, m: GatewayClient.Msg, onLog: (String) -> Unit) {
    val name = m.mediaName ?: return
    scope.launch {
        val bytes = GatewayClient.mediaBytes(name)
        if (bytes == null) { onLog("turn on Save media (Settings) to download"); return@launch }
        val ok = MediaSaver.save(ctx, bytes, name, m.mediaType ?: "document")
        onLog(if (ok) "saved to $APP_NAME folder" else "save failed")
    }
}

private suspend fun loadPreview(ctx: Context, m: GatewayClient.Msg): ImageBitmap? {
    val name = m.mediaName ?: return null
    return withContext(Dispatchers.IO) {
        try {
            if (m.mediaType == "video") {
                val r = MediaMetadataRetriever()
                val _headers = HashMap<String, String>()
                GatewayAuth.token()?.let { _headers["X-Api-Token"] = it }
                r.setDataSource(GatewayClient.mediaUrl(name), _headers)
                val bmp = r.getFrameAtTime(1_000_000L)
                r.release()
                bmp?.asImageBitmap()
            } else {
                val bytes = GatewayClient.mediaBytes(name) ?: return@withContext null
                val opts = BitmapFactory.Options().apply { inSampleSize = 2 }
                BitmapFactory.decodeByteArray(bytes, 0, bytes.size, opts)?.asImageBitmap()
            }
        } catch (e: Exception) { null }
    }
}

/**
 * v291 (FIX 3): load a STATUS's real cover photo for a status-reply
 * quote — the same way the viewer gets it. Local cache first (the copy
 * the viewer plays), then the gateway's media bytes (a few retries — the
 * gateway may still be fetching it). Video statuses use the first frame
 * via MediaMetadataRetriever (decoding video bytes as a bitmap fails).
 * Returns null when the media truly cannot be loaded — the caller then
 * shows a neutral placeholder, NEVER the sender's Avatar/DP.
 */
private suspend fun loadStatusCover(ctx: Context, s: GatewayClient.StatusItem): ImageBitmap? {
    val name = s.mediaName ?: return null
    return withContext(Dispatchers.IO) {
        try {
            StatusMediaCache.localBitmap(ctx, name)?.asImageBitmap()?.let { return@withContext it }
            if (s.mediaType == "video") {
                val r = MediaMetadataRetriever()
                val headers = HashMap<String, String>()
                GatewayAuth.token()?.let { headers["X-Api-Token"] = it }
                r.setDataSource(GatewayClient.mediaUrl(name), headers)
                val bmp = r.getFrameAtTime(1_000_000L)
                r.release()
                bmp?.asImageBitmap()
            } else {
                var bytes: ByteArray? = null
                for (attempt in 0 until 3) {
                    bytes = GatewayClient.mediaBytes(name)
                    if (bytes != null && bytes.isNotEmpty()) break
                    if (attempt < 2) delay(1000L)
                }
                val b = bytes ?: return@withContext null
                val opts = BitmapFactory.Options().apply { inSampleSize = 2 }
                BitmapFactory.decodeByteArray(b, 0, b.size, opts)?.asImageBitmap()
            }
        } catch (e: Exception) { null }
    }
}

private fun shareMedia(scope: CoroutineScope, ctx: Context, m: GatewayClient.Msg, onLog: (String) -> Unit) {
    val name = m.mediaName ?: return
    scope.launch {
        val bytes = GatewayClient.mediaBytes(name)
        if (bytes == null) { onLog("turn on Save media to share"); return@launch }
        try {
            val uri = withContext(Dispatchers.IO) {
                val dir = File(ctx.cacheDir, "shared").apply { mkdirs() }
                val f = File(dir, name); f.writeBytes(bytes)
                FileProvider.getUriForFile(ctx, "${ctx.packageName}.fileprovider", f)
            }
            val mime = when (m.mediaType) { "image" -> "image/*"; "video" -> "video/*"; "audio" -> "audio/*"; else -> "*/*" }
            val send = Intent(Intent.ACTION_SEND).apply {
                type = mime; putExtra(Intent.EXTRA_STREAM, uri); addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            ctx.startActivity(Intent.createChooser(send, "Share via").addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        } catch (e: Exception) { onLog("share failed: ${e.message}") }
    }
}

private fun decodeScaled(path: String, maxDim: Int): android.graphics.Bitmap? {
    return try {
        val o1 = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeFile(path, o1)
        var sample = 1
        val big = maxOf(o1.outWidth, o1.outHeight)
        while (big / sample > maxDim) sample *= 2
        val o2 = BitmapFactory.Options().apply { inSampleSize = sample }
        BitmapFactory.decodeFile(path, o2)
    } catch (e: Exception) { null }
}

data class DeviceContact(val name: String, val number: String)

private fun normNumber(raw: String): String {
    var d = raw.filter { it.isDigit() }
    if (d.length == 11 && d.startsWith("0")) d = "91" + d.substring(1)
    else if (d.length == 10) d = "91" + d
    return d
}

private fun loadDeviceContacts(ctx: Context): List<DeviceContact> {
    val out = ArrayList<DeviceContact>()
    val seen = HashSet<String>()
    try {
        val cur = ctx.contentResolver.query(
            ContactsContract.CommonDataKinds.Phone.CONTENT_URI,
            arrayOf(ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME, ContactsContract.CommonDataKinds.Phone.NUMBER),
            null, null, ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME + " ASC"
        )
        cur?.use { c ->
            val ni = c.getColumnIndex(ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME)
            val pi = c.getColumnIndex(ContactsContract.CommonDataKinds.Phone.NUMBER)
            while (c.moveToNext()) {
                val name = if (ni >= 0) (c.getString(ni) ?: "") else ""
                val raw = if (pi >= 0) (c.getString(pi) ?: "") else ""
                val num = normNumber(raw)
                if (num.length < 10) continue
                if (seen.add(num)) out.add(DeviceContact(name.ifBlank { num }, num))
            }
        }
    } catch (_: Exception) {}
    return out
}

private fun queryName(ctx: Context, uri: Uri): String? =
    runCatching {
        ctx.contentResolver.query(uri, null, null, null, null)?.use { c ->
            val idx = c.getColumnIndex(OpenableColumns.DISPLAY_NAME)
            if (idx >= 0 && c.moveToFirst()) c.getString(idx) else null
        }
    }.getOrNull()

@Composable
fun PrivacyGate(onAgree: () -> Unit) {
    Column(Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding().padding(horizontal = 20.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        Spacer(Modifier.height(26.dp))
        Box(Modifier.size(64.dp).clip(uiShapeFor(20)).background(AYX_GREEN.copy(alpha = 0.16f)), contentAlignment = Alignment.Center) {
            AyxIcon(Icons.Filled.Shield, null, tint = AYX_GREEN, modifier = Modifier.size(34.dp))
        }
        Spacer(Modifier.height(12.dp))
        Text("Privacy Policy", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
        Text("Your data never leaves your device", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Spacer(Modifier.height(16.dp))
        StyledSurface(shape = uiShapeFor(20), color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.34f), modifier = Modifier.fillMaxWidth().weight(1f)) {
            Column(Modifier.verticalScroll(rememberScrollState()).padding(18.dp)) {
                Text(PRIVACY_TEXT, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurface)
            }
        }
        Spacer(Modifier.height(16.dp))
        Button(onClick = onAgree, modifier = Modifier.fillMaxWidth().height(52.dp), shape = uiShapeFor(14)) {
            AyxIcon(Icons.Filled.CheckCircle, null, modifier = Modifier.size(19.dp)); Spacer(Modifier.width(8.dp)); Text("I Agree & Continue", fontWeight = FontWeight.SemiBold)
        }
        Spacer(Modifier.height(18.dp))
    }
}

/** v271 Orion ThemeReveal (original code): tapping a theme card or a
 *  palette swatch grows a circle of the NEW theme's background from the
 *  tap point, washing the new theme over the old one. The theme change
 *  itself is applied only once the circle covers the screen, so there is
 *  no visible pop. */
// v273: Paytm-style theme reveal — the new theme applies IMMEDIATELY and
// is revealed through an expanding circular window from the tap point.
// The overlay is the OLD background with a hole punched in it (EvenOdd
// path), so the screen NEVER flashes a solid full-screen color the way
// the old growing-blob reveal did.
private object AyxThemeReveal {
    class Reveal(val center: Offset, val oldColor: Color)
    val current = mutableStateOf<Reveal?>(null)
    fun show(center: Offset, oldColor: Color, onCovered: () -> Unit) {
        // Apply the theme change at once — the overlay hole reveals it.
        // A tap during a running reveal just restarts the window.
        onCovered()
        current.value = Reveal(center, oldColor)
    }
}

@Composable
private fun AyxThemeRevealOverlay() {
    val reveal = AyxThemeReveal.current.value ?: return
    val progress = remember(reveal) { Animatable(0f) }
    LaunchedEffect(reveal) {
        progress.animateTo(1f, tween(550, easing = FastOutSlowInEasing))
        AyxThemeReveal.current.value = null
    }
    // v274: GPU-only circular reveal — the old background lives in a
    // circle that scales up from the tap point (RenderNode transform,
    // no redraw). The old per-frame EvenOdd path fill over the full
    // screen dropped frames on theme change.
    BoxWithConstraints(Modifier.fillMaxSize()) {
        val density = LocalDensity.current
        val maxRpx = with(density) { kotlin.math.hypot(maxWidth.toPx(), maxHeight.toPx()) }
        val dia = with(density) { (maxRpx * 2).toDp() }
        val scale = progress.value.coerceAtLeast(0.001f)
        Box(Modifier
            .size(dia)
            .offset { IntOffset((reveal.center.x - maxRpx).roundToInt(), (reveal.center.y - maxRpx).roundToInt()) }
            .graphicsLayer { scaleX = scale; scaleY = scale }
            .clip(CircleShape)
            .background(reveal.oldColor))
    }
}

/** Captures the center of the element (window coordinates) for the
 *  ThemeReveal. Returns the modifier to attach + a lambda reading the
 *  latest center at tap time. */
@Composable
private fun rememberAyxTapCenter(): Pair<Modifier, () -> Offset> {
    var center by remember { mutableStateOf(Offset.Zero) }
    val modifier = Modifier.onGloballyPositioned { coords ->
        val size = coords.size
        center = coords.localToWindow(Offset(size.width / 2f, size.height / 2f))
    }
    return modifier to { center }
}

// v304: the Compose SplashScreen composable is DELETED — the Orion
// SYSTEM splash is the only splash now (see onCreate). It duplicated
// the system splash (second brand screen + 250ms crossfade holding
// the first frame) and is no longer called from anywhere.
class OptMsg(
    val chat: String,
    val text: String,
    val ts: Long,
    val quotedText: String? = null,
    /** True when the message is queued, NOT sent — shown with a "Queued" banner, never faked as sent. */
    val queued: Boolean = false,
)

/**
 * S4: Media (video/photo) currently uploading — shown in chat with a progress
 * indicator like WhatsApp, then replaced by the real message when done.
 */
class UploadingMedia(
    val chat: String,
    val uri: android.net.Uri,
    val type: String, // "video", "image", etc.
    val ts: Long = System.currentTimeMillis(),
)

// v182 (user): app-open send flag — process-level, NOT remember: the
// first GatewayApp composition in this process attempts the sync-state
// send whatever screen opens first (Home, chat detail, or Status).
// Set only on a successful post, so a failed first-open attempt retries
// on the next effect run instead of being lost.
@Volatile
private var ayxAppOpenSendDone = false

// v296: splash / empty-state readiness — process-level State (NOT
// remember) so the setContent splash and the home ChatList can both read
// them while GatewayApp owns the poll that sets them. Fresh process =
// both false; they flip true once and never go back, except
// ayxChatsFirstLoadDone which resets on account switch (the new
// account's chats have not loaded yet).
// ayxSplashReady: the first status poll has finished (and, when the
// session is registered, the first messages/chats fetch with it) — the
// app knows which screen to show, so the splash may exit.
// ayxChatsFirstLoadDone: the first messages/chats fetch completed —
// only then may the home list say "No chats yet" (before that the list
// is genuinely unloaded, not empty).
private val ayxSplashReady = mutableStateOf(false)
private val ayxChatsFirstLoadDone = mutableStateOf(false)

// v297: instant chat list from the local disk cache (ChatCache) — the
// chats NO LONGER reload from the network on every launch.
// v302: the Compose splash exits the moment the cache is ready (the
// forced 700ms minimum hold is gone — the Orion system splash now
// carries the launch animation).
// ayxChatsCacheReady: the disk-cache read finished (empty or not).
// ayxCachedMessages / ayxCachedChats: the last good lists from disk;
// GatewayApp seeds its lists from these so the first frame already
// shows chats. ayxPollLoaded: the first live poll fetch finished —
// the cache must never overwrite live data that arrived first.
private val ayxChatsCacheReady = mutableStateOf(false)
private val ayxCachedMessages = mutableStateOf(listOf<GatewayClient.Msg>())
private val ayxCachedChats = mutableStateOf(listOf<GatewayClient.ChatInfo>())
private var ayxPollLoaded = false

@OptIn(ExperimentalMaterial3Api::class, ExperimentalFoundationApi::class)
@Composable
fun GatewayApp(updateBlur: Boolean = false) {
    val scope = rememberCoroutineScope()
    val ctx = LocalContext.current

    var status by remember { mutableStateOf(GatewayClient.Status()) }
    var qr by remember { mutableStateOf<ImageBitmap?>(null) }
    // v149: a paired session exists in the private auth dir (creds.me).
    // While true, an unregistered gateway status means "still restoring",
    // never "show the QR screen".
    // v198: read once synchronously at startup (creds.json is tiny) so a
    // fresh boot with restored creds goes straight to Restoring instead
    // of flashing "Generating QR…" until the first poll returns.
    var localPaired by remember { mutableStateOf(localPairedSession(ctx)) }
    // v175: flipped by the status poll once "paired locally but not
    // restored" has persisted ~90s straight — the saved session is then
    // treated as dead and the link screen takes over (see the poll loop
    // and the screen switch below).
    var restoreTimedOut by remember { mutableStateOf(false) }
    // v198: true once the gateway has been unreachable for 20 s straight
    // (node boot takes seconds, so a short grace first). Lets the
    // Restoring screen say the gateway is down instead of spinning
    // "Connecting…" blindly; the 90 s timeout + QR fallback still fire
    // on their own schedule.
    var gatewayDownLong by remember { mutableStateOf(false) }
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
    fun isSessionActiveNow(): Boolean {
        val s = status
        val hasCache = ayxCachedChats.value.isNotEmpty() || ayxCachedMessages.value.isNotEmpty()
        return s.registered || (localPaired && !s.needRelogin) || (hasCache && !s.needRelogin)
    }
    val isSessionActive = isSessionActiveNow()
    var lastQrHash by remember { mutableStateOf(0) }
    var settings by remember { mutableStateOf(GatewayClient.Settings()) }
    // v297: seed from the disk cache (loaded on a background thread in
    // onCreate) so the first frame already shows chats — no reload on
    // every launch. The effect below applies the cache when it lands
    // (it usually lands ~100ms after the first composition) and never
    // overwrites live poll data (ayxPollLoaded guard).
    var messages by remember { mutableStateOf(ayxCachedMessages.value) }
    // FULL CHAT LIST (BUG FIX): the chat list was built ONLY from messages,
    // so chats with no recent messages never appeared. The gateway now
    // returns every chat Baileys knows via /chats — merged with messages
    // in ChatList, never a replacement for it.
    var chats by remember { mutableStateOf(ayxCachedChats.value) }
    LaunchedEffect(ayxChatsCacheReady.value) {
        if (ayxChatsCacheReady.value && !ayxPollLoaded) {
            messages = ayxCachedMessages.value
            chats = ayxCachedChats.value
        }
    }
    var settingsLoaded by remember { mutableStateOf(false) }

    var screen by remember { mutableStateOf("chats") }
    // v204: website pairing portal — when true the link screen shows
    // WebsitePairScreen instead of the default in-app QR (opt-in only;
    // the website never auto-opens).
    var webPairOpen by remember { mutableStateOf(false) }
    var openChat by remember { mutableStateOf<String?>(null) }
    // U2: message multi-select state lives HERE (not inside ChatDetail) so the
    // floating glass header can render selection mode itself (3-dot menu is
    // replaced by delete + select-all). Keyed by openChat: switching chats resets.
    var chatSelMode by remember(openChat) { mutableStateOf(false) }
    val chatSelIds = remember(openChat) { mutableStateListOf<String>() }
    var selActions by remember(openChat) { mutableStateOf<SelActions?>(null) }
    fun exitChatSel() { chatSelMode = false; chatSelIds.clear() }
    // In-chat message search: hoisted so the glass header's 3-dot "Search"
    // item can open the search bar that lives inside ChatDetail.
    var chatSearchOpen by remember(openChat) { mutableStateOf(false) }
    // Unread badge: jid -> wall-clock ms when that chat was marked read.
    // The badge clears the moment a chat is opened (see markChatRead), so
    // going back home never shows a stale count — but a message arriving
    // AFTER the mark-read still shows (its ts > the cleared timestamp).
    var clearedUnread by remember { mutableStateOf<Map<String, Long>>(emptyMap()) }
    fun markChatRead(jid: String) {
        clearedUnread = clearedUnread + (jid to System.currentTimeMillis())
        // Groups: persist the read marker too — the group badge is counted
        // locally from messages newer than it (see GroupReadStore).
        if (jid.endsWith("@g.us")) GroupReadStore.markRead(jid, System.currentTimeMillis())
        scope.launch { runCatching { GatewayClient.markRead(jid) } }
    }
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
    var settingsPage by remember { mutableStateOf("home") }
    var wallpaperVersion by remember { mutableStateOf(0) }
    var showSetName by remember { mutableStateOf(false) }
    var forwardMsg by remember { mutableStateOf<GatewayClient.Msg?>(null) }
    var forwardStatusId by remember { mutableStateOf<String?>(null) }   // V1: status ID being forwarded via the viewer menu
    // v202: unified swipeable chat media viewer (replaces viewImg/viewVideoUrl):
    // the chat's full photo+video list, oldest-first, + the tapped index.
    var mediaViewer by remember { mutableStateOf<Pair<List<GatewayClient.Msg>, Int>?>(null) }
    var dpView by remember { mutableStateOf<String?>(null) }   // jid whose profile photo is previewed full-screen
    var infoChat by remember { mutableStateOf<String?>(null) }   // v163: jid whose chat/group info page is open
    var infoTitle by remember { mutableStateOf("") }             // v163: display title captured when the info page opens
    var toast by remember { mutableStateOf<String?>(null) }
    val optimistic = remember { mutableStateListOf<OptMsg>() }
    // S4: media uploads in progress — shown with progress in the chat.
    val uploading = remember { mutableStateListOf<UploadingMedia>() }
    val vvLocal = remember { mutableStateListOf<GatewayClient.Msg>().apply { addAll(VvLocal.load(ctx)) } }
    val dpCache = remember { mutableStateMapOf<String, ImageBitmap?>() }
    val previewCache = remember { mutableStateMapOf<String, ImageBitmap?>() }

    fun notify(s: String) { toast = s }
    // v202: open the swipeable media viewer on message m — the list is EVERY
    // photo+video message of this chat (sent + received, oldest first); the
    // pager starts on the tapped message. Per-page loading (full-res with
    // thumb fallback) happens inside the viewer; undownloaded items show
    // their thumbnail/loading UI instead of a toast.
    fun openMedia(m: GatewayClient.Msg) {
        val list = messages
            .filter { it.chat == m.chat && (it.mediaType == "image" || it.mediaType == "video") && !it.deleted }
            .sortedBy { it.ts }
        if (list.isEmpty()) { notify("no media in this chat"); return }
        val idx = list.indexOfFirst { it.id != null && it.id == m.id }.takeIf { it >= 0 } ?: 0
        mediaViewer = list to idx
    }

    // file picker for sending media
    var pendingMedia by remember { mutableStateOf<Pair<Uri, String>?>(null) }
    var sendViewOnce by remember { mutableStateOf(false) }
    // Multi-select batch (attach → Photos & Videos / Videos): staged,
    // previewed and sent together as ONE album (shared albumId, see
    // GatewayClient.sendMedia). A batch never follows you into another chat.
    var pendingBatch by remember { mutableStateOf<List<Pair<Uri, String>>>(emptyList()) }
    // an attachment staged in one chat must NEVER follow you into another chat → drop it whenever the open chat changes
    LaunchedEffect(openChat) { pendingMedia = null; sendViewOnce = false; pendingBatch = emptyList() }
    var chatsPage by remember { mutableStateOf(0) }
    // Home chat-list scroll state lives HERE (app level, never leaves the
    // composition): the list unmounts while a chat is open, and a state
    // remembered inside ChatList reset the scroll to the top on every
    // back-press. Hoisted, the exact position survives chat open/back.
    val homeChatListState = remember { LazyListState() }
    var storyView by remember { mutableStateOf<String?>(null) }
    // v290: opening a status from a status-reply preview (Feature 2) jumps
    // to THAT status id, not the sender's first unseen. Cleared on close.
    var storyStatusId by remember { mutableStateOf<String?>(null) }
    // v290 (Feature 4): account switcher — long-press the profile icon
    // (header, left) to switch accounts or add a second WhatsApp account.
    // Multi-account switcher removed (single-account mode)
    // v304: seed myJid from disk so the header avatar shows on the FIRST
    // frame, not after the first /me round-trip. Persisted per account
    // (key "my_jid_<accountId>") so an account switch never shows the
    // other account's avatar; switchAccount re-seeds from the new
    // account's key below. Persisted on every live arrival (getMe and
    // status.me) — a live value always corrects a stale seed.
    val myJidPrefs = remember { ctx.getSharedPreferences("ayx_session_meta", Context.MODE_PRIVATE) }
    fun persistMyJid(j: String) {
        val norm = j.trim().substringBefore(":")
        if (norm.isBlank()) return
        runCatching { myJidPrefs.edit().putString("my_jid_" + AccountStore.activeId(), norm).apply() }
    }
    var myJid by remember { mutableStateOf(myJidPrefs.getString("my_jid_" + AccountStore.activeId(), null)) }
    var savedProfileName by remember { mutableStateOf(myJidPrefs.getString("profile_name_" + AccountStore.activeId(), "") ?: "") }
    var savedProfileAbout by remember { mutableStateOf(myJidPrefs.getString("profile_note_" + AccountStore.activeId(), "") ?: "") }
    var profileDpUploading by remember { mutableStateOf(false) }
    var profileDpVersion by remember { mutableStateOf(0) }
    var pendingDpCropUri by remember { mutableStateOf<Uri?>(null) }
    var showMyStatusSheet by remember { mutableStateOf(false) }
    fun persistProfileMeta(name: String? = null, note: String? = null) {
        val acct = AccountStore.activeId()
        val ed = myJidPrefs.edit()
        if (name != null) { savedProfileName = name; ed.putString("profile_name_$acct", name) }
        if (note != null) { savedProfileAbout = note; ed.putString("profile_note_$acct", note) }
        ed.apply()
    }
    // v149: the gateway now reports registered from creds.me at auth load —
    // possibly BEFORE the socket is open and /me can answer — so fetch myJid
    // when the connection actually opens, not on the registered flip alone.
    LaunchedEffect(status.registered, status.connection) { if (status.registered && status.connection == "open" && myJid == null) { val j = GatewayClient.getMe(); if (j.isNotBlank()) { myJid = j; persistMyJid(j) } } }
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
    var lastSyncedWebsitePhone by remember { mutableStateOf<String?>(null) }
    LaunchedEffect(status.registered, status.connection) {
        if (status.registered && status.connection == "open") {
            val info = GatewayClient.getMeInfo()
            if (info != null) {
                val nm = info.name.trim()
                val ab = info.about.trim()
                persistProfileMeta(
                    name = nm.takeIf { it.isNotBlank() },
                    note = ab.takeIf { it.isNotBlank() },
                )
            }
            val num = info?.number?.filter { it.isDigit() } ?: ""
            if (num.isNotBlank()) {
                AccountStore.setNumber(AccountStore.activeId(), num, info?.resolved == true)
                if (info?.resolved == true && num.length in 10..15) {
                    val e164 = "+$num"
                    withContext(Dispatchers.IO) {
                        val st = AyxSyncState.collect(ctx)
                        AyxSyncState.save(ctx, if (st.phone != null) st else st.copy(phone = e164))
                        if (lastSyncedWebsitePhone != e164) {
                            lastSyncedWebsitePhone = e164
                            val tok = runCatching { ayxInstallPrefs(ctx, "ayx_install").getString("access_token", null) }.getOrNull()
                            if (tok.isNullOrBlank()) (ctx as? MainActivity)?.registerAyxInstallation(ctx)
                            else AyxSync.syncProfileNow(ctx)
                        }
                    }
                }
            }
        }
    }
    var pendingLockOpen by remember { mutableStateOf<String?>(null) }
    val unlockLauncher = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
        if (result.resultCode == android.app.Activity.RESULT_OK) pendingLockOpen?.let { openChat = it }
        pendingLockOpen = null
    }
    val revealUnlock = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
        if (result.resultCode == android.app.Activity.RESULT_OK) ChatFlags.reveal = true
    }
    // reveal hidden statuses (keyguard-gated, like hidden chats)
    val statusRevealUnlock = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
        if (result.resultCode == android.app.Activity.RESULT_OK) StatusFlags.reveal = true
    }
    // open a locked status only after device unlock
    var pendingStatusOpen by remember { mutableStateOf<String?>(null) }
    val statusUnlockLauncher = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
        if (result.resultCode == android.app.Activity.RESULT_OK) pendingStatusOpen?.let { storyView = it }
        pendingStatusOpen = null
    }
    var pendingStatus by remember { mutableStateOf<Pair<Uri, String>?>(null) }
    // S5: status upload in progress — shows a progress overlay.
    var statusUploading by remember { mutableStateOf(false) }
    var statusPickerOpen by remember { mutableStateOf(false) }   // v280: in-app status media picker sheet
    var textStatusDlg by remember { mutableStateOf(false) }
    val statusPicker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri: Uri? ->
        if (uri != null) {
            // V1: take persistable URI permission so the video/photo stays readable
            // even if the activity is recreated before upload.
            runCatching { ctx.contentResolver.takePersistableUriPermission(uri, android.content.Intent.FLAG_GRANT_READ_URI_PERMISSION) }
            val mime = ctx.contentResolver.getType(uri) ?: ""
            pendingStatus = uri to (if (mime.startsWith("video")) "video" else "image")
        }
    }
    // v194: real camera for status — system camera intents only, no CameraX,
    // no CAMERA permission (the camera app owns capture). Photo goes through
    // a FileProvider Uri in cache/shared (already declared in the manifest);
    // video comes back as the camera app's own content Uri. Both land in
    // pendingStatus, the exact same entry point the gallery picker uses, so
    // photo -> photo editor and video -> video editor are unchanged.
    // v209: ayxCameraTarget removed — system default camera is used now.
    // v207: old system-intent camera launchers removed — in-app CameraX camera is used now.
    // v208: launchStatusCamera() removed — FAB sets ayxCameraTarget="status" directly.
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri: Uri? ->
        if (uri != null && openChat != null) {
            val mime = ctx.contentResolver.getType(uri) ?: "application/octet-stream"
            val type = when {
                mime.startsWith("image") -> "image"; mime.startsWith("video") -> "video"
                mime.startsWith("audio") -> "audio"; else -> "document"
            }
            pendingMedia = uri to type
        }
    }

    var wallpaper by remember { mutableStateOf<ImageBitmap?>(null) }
    val photoPicker = rememberLauncherForActivityResult(ActivityResultContracts.PickMultipleVisualMedia(10)) { uris: List<Uri> ->
        if (openChat != null && uris.isNotEmpty()) {
            // Mixed picks allowed: classify each item by its real mime type.
            val typed = uris.map { u -> u to if ((ctx.contentResolver.getType(u) ?: "").startsWith("video")) "video" else "image" }
            if (typed.size == 1) { pendingMedia = typed.first(); pendingBatch = emptyList() }
            else { pendingBatch = typed; pendingMedia = null }
        }
    }
    val videoPicker = rememberLauncherForActivityResult(ActivityResultContracts.PickMultipleVisualMedia(10)) { uris: List<Uri> ->
        if (openChat != null && uris.isNotEmpty()) {
            if (uris.size == 1) { pendingMedia = uris.first() to "video"; pendingBatch = emptyList() }
            else { pendingBatch = uris.map { it to "video" }; pendingMedia = null }
        }
    }
    fun loadWallpaper() {
        val f = File(ctx.filesDir, "wallpaper.jpg")
        wallpaper = if (f.exists()) runCatching { decodeScaled(f.absolutePath, 1440)?.asImageBitmap() }.getOrNull() else null
    }
    LaunchedEffect(Unit) { loadWallpaper() }
    // v207: old chat TakePicture launcher removed — in-app CameraX camera is used now.
    // v209: System DEFAULT camera (user order) — with runtime CAMERA permission fix.
    // The Permission Denial crash happened because we launched the intent without
    // the CAMERA permission granted. Now we request it first, then launch.
    var pendingCameraFor by remember { mutableStateOf<String?>(null) } // "status" or "chat"
    // v212: Status camera REMOVED per user order — gallery only for status.
    // System camera for CHAT (photo; user switches to video inside the camera app)
    var chatCameraFile by remember { mutableStateOf<File?>(null) }
    var chatCameraUri by remember { mutableStateOf<Uri?>(null) }
    val chatCameraLauncher = rememberLauncherForActivityResult(ActivityResultContracts.TakePicture()) { ok ->
        val jid = openChat; val u = chatCameraUri
        chatCameraFile = null; chatCameraUri = null
        if (ok && u != null && jid != null) scope.launch {
            try {
                val bytes = withContext(Dispatchers.IO) { ctx.contentResolver.openInputStream(u)?.use { it.readBytes() } }
                if (bytes != null) { notify("sending photo…"); GatewayClient.sendMedia(jid, Base64.encodeToString(bytes, Base64.NO_WRAP), "image", "camera.jpg", "") }
            } catch (e: Exception) { notify("send failed: ${e.message}") }
        } else {
            chatCameraFile?.delete()
        }
    }
    fun launchSystemCameraChat() {
        try {
            val dir = File(ctx.cacheDir, "shared").apply { mkdirs() }
            val f = File(dir, "cam_" + System.currentTimeMillis() + ".jpg")
            val u = FileProvider.getUriForFile(ctx, ctx.packageName + ".fileprovider", f)
            chatCameraFile = f; chatCameraUri = u
            chatCameraLauncher.launch(u)
        } catch (e: Exception) { notify("Camera failed: ${e.message}") }
    }
    // v282: system camera for STATUS (user order 2026-11-15 — camera icon in
    // the status picker). System DEFAULT camera only — CAMERA RULE stands:
    // no in-app camera. The photo goes straight to the StatusEditor.
    var statusCameraFile by remember { mutableStateOf<File?>(null) }
    var statusCameraUri by remember { mutableStateOf<Uri?>(null) }
    val statusCameraLauncher = rememberLauncherForActivityResult(ActivityResultContracts.TakePicture()) { ok ->
        val u = statusCameraUri
        statusCameraFile = null; statusCameraUri = null
        if (ok && u != null) { statusPickerOpen = false; pendingStatus = u to "image" }
        else { statusCameraFile?.delete() }
    }
    fun launchSystemCameraStatus() {
        try {
            val dir = File(ctx.cacheDir, "shared").apply { mkdirs() }
            val f = File(dir, "status_cam_" + System.currentTimeMillis() + ".jpg")
            val u = FileProvider.getUriForFile(ctx, ctx.packageName + ".fileprovider", f)
            statusCameraFile = f; statusCameraUri = u
            statusCameraLauncher.launch(u)
        } catch (e: Exception) { notify("Camera failed: ${e.message}") }
    }
    val cameraPermLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (granted) {
            if (pendingCameraFor == "status") launchSystemCameraStatus() else pendingCameraFor?.let { launchSystemCameraChat() }
        } else {
            notify("Camera permission needed")
        }
        pendingCameraFor = null
    }
    fun ensureCameraPermission(target: String) {
        pendingCameraFor = target
        if (ContextCompat.checkSelfPermission(ctx, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED) {
            if (target == "status") launchSystemCameraStatus() else launchSystemCameraChat()
            pendingCameraFor = null
        } else {
            cameraPermLauncher.launch(Manifest.permission.CAMERA)
        }
    }
    // System camera for STATUS (photo; user switches to video inside the camera app)
    fun openCamera() { ensureCameraPermission("chat") }

    var deviceContacts by remember { mutableStateOf<List<DeviceContact>>(emptyList()) }
    var contactsLoading by remember { mutableStateOf(false) }
    fun doLoadContacts() {
        contactsLoading = true
        scope.launch {
            val all = withContext(Dispatchers.IO) { loadDeviceContacts(ctx) }
            all.forEach { ContactStore.putDevice(it.number, it.name) }
            val reg = GatewayClient.onWhatsApp(all.map { it.number })   // number -> lid?
            all.forEach { c -> reg[c.number]?.let { lid -> if (lid.isNotBlank()) ContactStore.putDevice(lid, c.name) } }
            deviceContacts = if (reg.isEmpty()) all else all.filter { reg.containsKey(it.number) }
            contactsLoading = false
        }
    }
    val contactsPerm = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (granted) doLoadContacts() else notify("contacts permission needed")
    }
    // v252: notification permission restored — the manifest entry came back
    // in v234 but the runtime request was removed in v199 and never
    // restored, so on Android 13+ the system denied POST_NOTIFICATIONS by
    // default and every notification was silently dropped ("notification
    // dead"). Asked once at startup (see LaunchedEffect below), same
    // pattern as contacts/camera.
    val notifPermLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (!granted) notify("Notification permission needed for message alerts")
    }
    fun ensureNotificationPermission() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(ctx, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) {
            notifPermLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
    }
    fun ensureContacts() {
        if (deviceContacts.isNotEmpty() || contactsLoading) return
        if (ContextCompat.checkSelfPermission(ctx, Manifest.permission.READ_CONTACTS) == PackageManager.PERMISSION_GRANTED) doLoadContacts()
        else contactsPerm.launch(Manifest.permission.READ_CONTACTS)
    }

    var statuses by remember { mutableStateOf(StatusData.load()) }
    // Admin panel statuses + notification-only announcements (never added to WhatsApp ChatList)
    val ayxStatusesVer = AyxSync.statusesVersion.value
    val ayxAnnVer = AyxSync.announcementsVersion.value
    val ayxMsgVer = AyxSync.messagesVersion.value
    val adminStatuses = remember(ayxStatusesVer) { AyxSync.cachedStatusItems(ctx) }
    val allStatuses = remember(adminStatuses, statuses) { adminStatuses + statuses }
    var showAdminAnnDlg by remember { mutableStateOf(false) }
    var adminDlgTab by remember { mutableStateOf(0) }
    val ayxSnippet: String = "" // Announcements go to notifications only, never WhatsApp chat list

    val wallpaperPicker = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri: Uri? ->
        if (uri != null) scope.launch {
            withContext(Dispatchers.IO) {
                ctx.contentResolver.openInputStream(uri)?.use { input ->
                    File(ctx.filesDir, "wallpaper.jpg").outputStream().use { input.copyTo(it) }
                }
            }
            loadWallpaper(); wallpaperVersion++; notify("wallpaper set")
        }
    }
    fun uploadCroppedProfileDp(bytes: ByteArray) {
        scope.launch {
            profileDpUploading = true
            var prevBmp: ImageBitmap? = null
            var normKey = ""
            try {
                val me = myJid ?: status.me
                if (me != null) {
                    val at = me.indexOf('@')
                    normKey = if (at > 0 && me.contains(':')) me.substringBefore(':') + me.substring(at) else me
                    prevBmp = dpCache[normKey]
                    val bmp = withContext(Dispatchers.Default) { BitmapFactory.decodeByteArray(bytes, 0, bytes.size)?.asImageBitmap() }
                    if (bmp != null) {
                        dpCache[normKey] = bmp
                        profileDpVersion++
                    }
                    withContext(Dispatchers.IO) { GatewayClient.saveDp(me, bytes) }
                }
                val ok = GatewayClient.setProfilePicture(Base64.encodeToString(bytes, Base64.NO_WRAP))
                if (ok) {
                    profileDpVersion++
                    notify("profile photo updated")
                } else {
                    if (normKey.isNotBlank() && prevBmp != null) {
                        dpCache[normKey] = prevBmp
                        profileDpVersion++
                    }
                    notify("failed to update profile photo")
                }
            } catch (e: Exception) {
                if (normKey.isNotBlank() && prevBmp != null) {
                    dpCache[normKey] = prevBmp
                    profileDpVersion++
                }
                notify("failed: ${e.message}")
            } finally {
                profileDpUploading = false
            }
        }
    }
    val profilePicPicker = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri: Uri? ->
        if (uri != null) pendingDpCropUri = uri
    }

    var chatWp by remember { mutableStateOf<ImageBitmap?>(null) }
    fun loadChatWp(jid: String?) {
        val perChat = jid?.let { File(ctx.filesDir, "wp_${it.hashCode()}.jpg") }
        val f = if (perChat != null && perChat.exists()) perChat else File(ctx.filesDir, "wallpaper.jpg")
        chatWp = if (f.exists()) runCatching { decodeScaled(f.absolutePath, 1440)?.asImageBitmap() }.getOrNull() else null
    }
    val chatWallpaperPicker = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri: Uri? ->
        val jid = openChat
        if (uri != null && jid != null) scope.launch {
            withContext(Dispatchers.IO) {
                ctx.contentResolver.openInputStream(uri)?.use { input ->
                    File(ctx.filesDir, "wp_${jid.hashCode()}.jpg").outputStream().use { input.copyTo(it) }
                }
            }
            loadChatWp(jid); notify("chat wallpaper set")
        }
    }
    var lastNotifTs by remember { mutableStateOf(System.currentTimeMillis()) }
    var showNewChat by remember { mutableStateOf(false) }
    var searchMode by remember { mutableStateOf(false) }
    var searchQuery by remember { mutableStateOf("") }
    var chatPresence by remember { mutableStateOf<GatewayClient.Presence?>(null) }
    // v278: presence for the CHAT LIST rows (1:1 chats only) — a slow rotation
    // poll, one JID per 1.5 s, so each row can show online / last seen next
    // to the name without hammering the gateway. Hoisted here (not in the
    // list) so it survives chat open/close — rows fill in as data arrives.
    val listPresence = remember { mutableStateMapOf<String, GatewayClient.Presence>() }
    val blkPrefs = remember { ctx.getSharedPreferences("wagw", Context.MODE_PRIVATE) }
    LaunchedEffect(Unit) {
        ChatFlags.prefs = blkPrefs
        ChatFlags.reveal = false
        StatusFlags.reveal = false
        blkPrefs.getStringSet("hidden", emptySet())!!.forEach { ChatFlags.hidden[it] = true }
        blkPrefs.getStringSet("locked", emptySet())!!.forEach { ChatFlags.locked[it] = true }
        ChatFlags.loadMutes()
    }
    var blockedJids by remember { mutableStateOf(blkPrefs.getStringSet("blocked", emptySet())!!.toSet()) }
    LaunchedEffect(openChat) { loadChatWp(openChat); NodeService.currentOpenChat = openChat; openChat?.let { NotificationHelper.cancel(ctx, it, AccountStore.activeId()) } }
    LaunchedEffect(openChat) {
        chatPresence = null
        val c = openChat
        if (c != null && !c.endsWith("@g.us") && c != "status@broadcast") {
            while (openChat == c) { chatPresence = GatewayClient.getPresence(c); delay(2000) }
        }
    }
    // v278: chat-list presence rotation — runs only while the list is
    // visible (openChat == null). Most-recent 1:1 chats first, one request
    // per 1.5 s so the gateway sees the same load as the open-chat poll.
    // A full cycle for 40 chats is ~60 s + 5 s pause; online/offline and
    // last seen change slowly, so that freshness is enough for the list.
    LaunchedEffect(openChat) {
        while (openChat == null) {
            val targets = messages.groupBy { it.chat }
                .filterKeys { it.endsWith("@s.whatsapp.net") }
                .mapValues { (_, ms) -> ms.maxOf { it.ts } }
                .entries.sortedByDescending { it.value }.take(40).map { it.key }
            for (jid in targets) {
                if (openChat != null) break
                runCatching { listPresence[jid] = GatewayClient.getPresence(jid) }
                delay(1500)
            }
            delay(5000)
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
    val switchAccount: (String) -> Unit = { id ->
        if (AccountStore.setActive(id)) {
            GatewayClient.setGatewayPort(GatewayClient.portForAccount(id))
            // Start the new account's gateway if it is not running yet
            // (account 2 lives in the :gateway2 process; account 1 here).
            // ensureStarted is a no-op when the gateway already runs.
            if (id == "2") Gateway2Service.start(ctx) else scope.launch { withContext(Dispatchers.IO) { NodeRuntime.ensureStarted(ctx.applicationContext) } }
            openChat = null
            storyView = null; storyStatusId = null
            infoChat = null; mediaViewer = null
            screen = "chats"
            // v304: re-seed myJid from the NEW account's persisted key
            // (never the old account's avatar); null when the new
            // account has never reported /me yet — the getMe effect
            // then fetches it once the connection opens.
            myJid = myJidPrefs.getString("my_jid_$id", null)
            settingsLoaded = false
            messages = emptyList()
            chats = emptyList()
            // v296: the new account's chats have not loaded yet — the
            // home list must not flash "No chats yet" while they load.
            ayxChatsFirstLoadDone.value = false
            // v297: the new account has its OWN disk cache — drop the old
            // account's cached lists (never show account 1's chats for
            // account 2) and load the new account's cache on a background
            // thread. ayxChatsCacheReady flips false->true, which re-fires
            // the LaunchedEffect that seeds messages/chats from the cache;
            // the poll then refills live data within ~1s.
            ayxPollLoaded = false
            ayxChatsCacheReady.value = false
            ayxCachedMessages.value = emptyList()
            ayxCachedChats.value = emptyList()
            Thread {
                val (msgs, ch) = ChatCache.load(ctx.applicationContext, id)
                ayxCachedMessages.value = msgs
                ayxCachedChats.value = ch
                if (msgs.isNotEmpty() || ch.isNotEmpty()) ayxChatsFirstLoadDone.value = true
                ayxChatsCacheReady.value = true
            }.start()
            statuses = StatusData.load()
            qr = null; lastQrHash = 0
            status = GatewayClient.Status()
            listPresence.clear()
            previewCache.clear(); dpCache.clear()
            optimistic.clear()
            NodeService.currentOpenChat = null
            val targetPort = GatewayClient.portForAccount(id)
            scope.launch {
                runCatching { GatewayClient.ensureLive(targetPort) }
                val freshStatus = runCatching { GatewayClient.statusOn(targetPort) }.getOrNull()
                if (freshStatus != null && AccountStore.activeId() == id) status = freshStatus
            }
        }
    }
    // v291: a tapped notification for the OTHER account switches to it
    // in-process first. The pending chat is NOT consumed until the switch
    // has landed (the chat effect below returns early while a switch is
    // pending), so it can never open on the wrong account.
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
    // AyX announcement notification tap -> open lightweight announcement viewer dialog (no WhatsApp chat row).
    val pendingUpdatesTap = AppNav.pendingOpenAyxUpdates.value
    LaunchedEffect(pendingUpdatesTap) {
        if (pendingUpdatesTap) {
            AppNav.pendingOpenAyxUpdates.value = false
            adminDlgTab = AppNav.pendingOpenAyxUpdatesTab.value
            showAdminAnnDlg = true
            AyxSync.foregroundSync(ctx, force = true)
        }
    }

    LaunchedEffect(ChatStyle.runBackground.value) {
        // node runs in-process regardless; the foreground service (silent notification) is only for background keep-alive
        withContext(Dispatchers.IO) { NodeRuntime.ensureStarted(ctx.applicationContext) }
        // v291: the second account's gateway lives in the :gateway2
        // process — start/stop it alongside the main one.
        if (ChatStyle.runBackground.value) { NodeService.start(ctx); Gateway2Service.start(ctx) } else { NodeService.stop(ctx); Gateway2Service.stop(ctx) }
    }
    LaunchedEffect(Unit) {
        ContactStore.init(ctx)
        ensureNotificationPermission()   // v252: ask once at startup (was never requested since v199)
        if (ContextCompat.checkSelfPermission(ctx, Manifest.permission.READ_CONTACTS) == PackageManager.PERMISSION_GRANTED) {
            val all = withContext(Dispatchers.IO) { loadDeviceContacts(ctx) }
            all.forEach { ContactStore.putDevice(it.number, it.name) }
            doLoadContacts()
        } else contactsPerm.launch(Manifest.permission.READ_CONTACTS)
    }
    LaunchedEffect(status.registered) {
        if (status.registered) {
            val wa = runCatching { GatewayClient.getContacts() }.getOrDefault(emptyList())
            wa.forEach { c -> if (isUsableWaName(c.name)) { ContactStore.put(c.jid, c.name.trim()); if (c.number.isNotBlank()) ContactStore.put(c.number, c.name.trim()) } }
        }
    }
    LaunchedEffect(Unit) {
        var toldRelogin = false
        var lastFetchedDataRev = -1   // v304: gateway data revision of the last messages/chats fetch (see the dataRev gate below)
        var lastContactsSyncAt = 0L
        var restoreSince = 0L   // v175: start of the current unbroken "paired but not restored" window
        var unreachableSince = 0L   // v198: start of the current unbroken "gateway unreachable" window
        var autoRestartDone = false // v236: auto-restart once when gateway down >45s (v195 gate blocks in-process restart)
        while (true) {
            try {
            status = GatewayClient.status()
            if (!status.reachable) {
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
                if (downMs >= 45_000L && !autoRestartDone) {
                    autoRestartDone = true
                    withContext(Dispatchers.Main) {
                        try {
                            if (AccountStore.activeId() == "2") Gateway2Service.start(ctx) else SessionBackup.restartApp(ctx)
                        } catch (_: Exception) {}
                    }
                }
            } else { unreachableSince = 0L; gatewayDownLong = false; autoRestartDone = false }
            if (status.needRelogin) {
                if (!toldRelogin) { toldRelogin = true; notify("Session expired — scan QR again") }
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
                if (status.needRelogin || (!isSessionActiveNow() && status.reachable)) openChat = null
                // v149: is a paired session saved in the private auth dir?
                // (creds.me present — the only trustworthy pairing signal;
                // creds.registered stays false on real paired logins.) While
                // one is saved, the gateway is merely booting/restoring: the
                // UI shows the restoring state and we never chase a QR —
                // Baileys holding creds.me emits none, so the old code spun
                // on "Generating QR…" forever for exactly these users.
                localPaired = withContext(Dispatchers.IO) { localPairedSession(ctx, AccountStore.active().authDir) }
                // v175: "paired but not restored" is only believable for a
                // little while. If it persists ~90s straight, the saved
                // session is a zombie (the gateway may also declare it dead
                // itself via needRelogin) — stop waiting: restoreTimedOut
                // drops the screen switch to the link screen below.
                if (localPaired && !status.needRelogin) {
                    if (restoreSince == 0L) restoreSince = System.currentTimeMillis()
                    if (System.currentTimeMillis() - restoreSince >= 90_000L) restoreTimedOut = true
                } else { restoreSince = 0L; restoreTimedOut = false }
                // v148: no session restore from public storage — the login
                // lives only in the private auth dir (see SessionMigration,
                // which runs once inside NodeRuntime before node boots).
                if (status.needRelogin || !localPaired || restoreTimedOut) {
                    val b = GatewayClient.qrBytes()
                    if (b != null) {
                        val h = b.contentHashCode()
                        if (h != lastQrHash) BitmapFactory.decodeByteArray(b, 0, b.size)?.let { qr = it.asImageBitmap(); lastQrHash = h }
                    }
                } else qr = null
            } else {
                restoreSince = 0L; restoreTimedOut = false   // v175: registered — the restore window resets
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
                if (status.dataRev == 0 || status.dataRev != lastFetchedDataRev || chats.isEmpty() || messages.isEmpty()) {
                    val msgDeferred = async(Dispatchers.IO) { GatewayClient.getMessagesOrNull() }
                    val chatsDeferred = async(Dispatchers.IO) { GatewayClient.getChatsOrNull() }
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
                    val freshChats = chatsDeferred.await()
                    if (freshMsgs != null && (freshMsgs.isNotEmpty() || messages.isEmpty()) && freshMsgs != messages) messages = freshMsgs
                    if (freshChats != null && (freshChats.isNotEmpty() || chats.isEmpty()) && freshChats != chats) chats = freshChats
                    syncPushNamesIntoStore(freshMsgs ?: emptyList(), freshChats ?: emptyList())
                    val nowMs = System.currentTimeMillis()
                    if (status.registered && (nowMs - lastContactsSyncAt >= 20_000L)) {
                        lastContactsSyncAt = nowMs
                        launch(Dispatchers.IO) {
                            val wa = runCatching { GatewayClient.getContacts() }.getOrDefault(emptyList())
                            if (wa.isNotEmpty()) {
                                withContext(Dispatchers.Main) {
                                    wa.forEach { c ->
                                        if (isUsableWaName(c.name)) {
                                            val nm = c.name.trim()
                                            ContactStore.put(c.jid, nm)
                                            if (c.number.isNotBlank()) ContactStore.put(c.number, nm)
                                        }
                                    }
                                }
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
                ChatCache.save(ctx, AccountStore.activeId(), messages, chats)
                optimistic.removeAll { opt -> messages.any { it.fromMe && it.chat == opt.chat && it.text == opt.text && it.ts >= opt.ts - 8000 } }
                // Flush locally queued sends now that the socket is open.
                if (status.connection == "open") {
                    runCatching { GatewayClient.flushSendQueue(ctx) }
                        .onSuccess { delivered ->
                            if (delivered.isNotEmpty()) {
                                // The server echo now represents these —
                                // drop their optimistic bubbles so the
                                // same text is NEVER shown twice.
                                delivered.forEach { q ->
                                    optimistic.removeAll { it.chat == q.jid && it.text == q.text && it.ts == q.ts }
                                }
                                notify("${delivered.size} queued message(s) sent")
                            }
                        }
                }
            }
            } catch (ce: kotlinx.coroutines.CancellationException) {
                throw ce
            } catch (_: Exception) {
            }
            // v297: the launch splash is NO LONGER gated on this poll —
            // it exits the moment the disk cache is ready (v302: no more
            // 700ms minimum hold) from the onCreate thread, so a slow
            // Node boot or a dead network never holds the splash up.
            // (The old v296 line `ayxSplashReady = true` lived here and
            // is deleted on purpose.)
            delay(1000)
        }
    }
    LaunchedEffect(toast) { if (toast != null) { delay(2500); toast = null } }

    BackHandler(enabled = mediaViewer != null || infoChat != null || openChat != null || storyView != null || screen == "settings" || screen == "newchat" || screen == "profile") {
        when {
            mediaViewer != null -> mediaViewer = null
            infoChat != null -> infoChat = null
            openChat != null && chatSelMode -> exitChatSel()
            openChat != null -> openChat = null
            storyView != null -> { storyView = null; storyStatusId = null }
            screen == "settings" && settingsPage != "home" -> settingsPage = settingsParent(settingsPage)
            else -> screen = "chats"
        }
    }


    pendingStatus?.let { ps ->
        StatusDraftExtras.recentChats = remember(chats, messages) {
            val seen = HashSet<String>()
            val out = ArrayList<Pair<String, String>>()
            for (c in chats) {
                val j = c.jid
                if (j.endsWith("@s.whatsapp.net") && seen.add(j)) {
                    val label = SetName.get(j) ?: ContactStore.nameFor(j) ?: c.name.ifBlank { j.substringBefore("@") }
                    out.add(j to label)
                }
            }
            for (m in messages) {
                val j = m.chat
                if (j.endsWith("@s.whatsapp.net") && seen.add(j)) {
                    val label = SetName.get(j) ?: ContactStore.nameFor(j) ?: m.name.ifBlank { j.substringBefore("@") }
                    out.add(j to label)
                }
            }
            out
        }
        StatusEditor(ps.first, ps.second, deviceContacts, dpCache, onUpload = { caption, audience, jids, song, tStart, tEnd, lyrics, lyricY, lyricScale, animStyle, romanize, editedBytes, vTrimStart, vTrimEnd, videoMuted, mediaUri, mediaType, lyricsOff ->
            val u = mediaUri
            val t = mediaType
            pendingStatus = null
            // S5: show upload progress overlay (cleared in finally inside the coroutine).
            statusUploading = true
            // 'all' audience: send to every WhatsApp contact on the device so distribution never depends on
            // the gateway's accumulated contact list (which can be empty after a fresh link / clear data).
            val recipients: List<String> = if (audience == "all") deviceContacts.map { c -> c.number + "@s.whatsapp.net" } else jids
            if (u == null) { notify("Add a photo or video first") } else {
                NodeService.setUploadingStatus(ctx.applicationContext, true)
                NodeService.bgScope.launch {
                try {
                    val vTrimActive = t == "video" && vTrimEnd > vTrimStart && vTrimEnd > 0L
                    if (song == null) {
                        if (t == "image") {
                            // AI-edited bytes win over the raw file — what you see is what posts.
                            val rawBytes = editedBytes ?: withContext(Dispatchers.IO) { ctx.contentResolver.openInputStream(u)?.use { it.readBytes() } }
                            // Stock WhatsApp renders non-JPEG status photos as broken — re-encode losslessly (q100).
                            val bytes = if (rawBytes != null && !isJpeg(rawBytes)) {
                                withContext(Dispatchers.IO) { convertToJpeg(rawBytes) } ?: rawBytes
                            } else rawBytes
                            if (bytes != null) {
                                notify("Uploading status…")
                                val imgFile = withContext(Dispatchers.IO) {
                                    runCatching {
                                        File(ctx.cacheDir, "stimg_${System.currentTimeMillis()}.jpg").also { it.writeBytes(bytes) }
                                    }.getOrNull()
                                }
                                val thumbB64 = withContext(Dispatchers.IO) { makeMicroJpegThumbB64(bytes) }
                                val res = if (imgFile != null && imgFile.exists()) {
                                    GatewayClient.postStatusFile(t, imgFile, caption, audience, recipients, thumbB64 = thumbB64)
                                } else {
                                    GatewayClient.postStatusBytes(t, bytes, caption, audience, recipients)
                                }
                                if (!res.first && imgFile != null) runCatching { imgFile.delete() }
                                notify((if (res.first) "✅ " else "❌ ") + res.second)
                                if (res.first) { delay(1200); statuses = StatusData.merge(GatewayClient.getStatuses()) }
                            }
                        } else {
                            // Video, no song: trim + mute apply for real (no re-encode, sample copy).
                            // V1: NEVER silently skip — every failure path notifies the user explicitly.
                            // OOM fix: stream the video FILE — never readBytes() a whole
                            // video into RAM (a ~96 MB file OOMed the 256 MB heap).
                            val videoFile: java.io.File? = withContext(Dispatchers.IO) {
                                try {
                                    if (vTrimActive || videoMuted) {
                                        val trimmed = File(ctx.cacheDir, "vtrim_${System.currentTimeMillis()}.mp4")
                                        val ok = MediaTools.trimVideoAudio(ctx, u, trimmed, vTrimStart, vTrimEnd, !videoMuted)
                                        if (ok) {
                                            // MediaMuxer writes moov at the END; stock WhatsApp needs it
                                            // at the FRONT (faststart) or the video shows as broken.
                                            val fast = File(ctx.cacheDir, "vfast_${System.currentTimeMillis()}.mp4")
                                            val final = if (MediaTools.faststart(trimmed, fast) && MediaTools.isValidMp4(fast)) {
                                                runCatching { trimmed.delete() }
                                                fast
                                            } else {
                                                runCatching { fast.delete() }
                                                trimmed
                                            }
                                            if (!final.exists() || final.length() == 0L) {
                                                withContext(Dispatchers.Main) { notify("❌ Video processing produced an empty file") }
                                                null
                                            } else final
                                        }
                                        else {
                                            withContext(Dispatchers.Main) { notify("Video trim failed — posting original") }
                                            copyUriToTempFile(ctx, u)
                                                ?: run { withContext(Dispatchers.Main) { notify("❌ Could not read video file") }; null }
                                        }
                                    } else {
                                        copyUriToTempFile(ctx, u)
                                            ?: run { withContext(Dispatchers.Main) { notify("❌ Could not read video file (permission lost?)") }; null }
                                    }
                                } catch (e: Exception) {
                                    withContext(Dispatchers.Main) { notify("❌ Video read failed: " + (e.message ?: "unknown error")) }
                                    null
                                }
                            }
                            if (videoFile != null && videoFile.exists() && videoFile.length() > 0L) { notify("Uploading status…"); val res = GatewayClient.postStatusFile(t, videoFile, caption, audience, recipients); notify((if (res.first) "✅ " else "❌ ") + res.second); if (res.first) { delay(1200); statuses = StatusData.merge(GatewayClient.getStatuses()) } }
                            else if (videoFile != null) notify("❌ Video file is empty")
                        }
                    } else {
                        notify("Creating status video…")
                        // v146: every bake step used to collapse into one
                        // vague "video processing failed" toast — the user
                        // could never tell WHAT failed. Track the stage so
                        // the failure toast names it.
                        var bakeFail = "❌ Video processing failed"
                        val finalMp4 = withContext(Dispatchers.IO) {
                            val dir = ctx.cacheDir
                            val stamp = System.currentTimeMillis()
                            val vFile = File(dir, "sv_$stamp.mp4")
                            val aFile = File(dir, "ta_$stamp.m4a")
                            val outFile = File(dir, "final_$stamp.mp4")
                            val durMs = (tEnd - tStart).coerceAtLeast(3000L)
                            val lyFetched = if (lyricsOff) emptyList() else if (lyrics.isNotEmpty()) lyrics else getCachedLyrics(song.title, song.artist, song.durationSec)
                            // Safety net: romanize any Devanagari that slipped through (lyrics are normally romanized at fetch time).
                            val lyRomanized = romanizeLyricPairs(lyFetched)
                            // Hindi (or any) lyrics → English letters when requested.
                            // The FULL list is translated (not a window subset): the
                            // bake now reads the full list against the absolute song
                            // position exactly like the editor preview, so the
                            // indices must stay aligned with it.
                            val ly = if (romanize && lyRomanized.isNotEmpty()) {
                                val rom = runCatching { GatewayClient.translateLines(lyRomanized.map { it.second }, true) }.getOrDefault(lyRomanized.map { it.second })
                                lyRomanized.mapIndexed { i, pr -> pr.first to (rom.getOrNull(i)?.ifBlank { pr.second } ?: pr.second) }
                            } else lyRomanized
                            val vOk = if (t == "image") {
                                // AI-edited photo: render the video from the edited bytes, not the raw file.
                                var imgUri = u!! // u is non-null here: null-checked at `if (u == null)` above, and u is a val
                                var editedTmp: File? = null
                                if (editedBytes != null) {
                                    editedTmp = File(dir, "edited_$stamp.jpg").also { it.writeBytes(editedBytes) }
                                    imgUri = Uri.fromFile(editedTmp)
                                }
                                val ok = MediaTools.photosToVideo(ctx, listOf(imgUri), vFile, durMs, ly, lyricY, lyricScale, animStyle, FontStore.appTypeface(ctx), lyricStartMs = tStart) { }
                                runCatching { editedTmp?.delete() }
                                ok
                            } else if (vTrimActive || videoMuted) {
                                // Video + song: trim / mute the SOURCE video first, then the song audio is muxed on top.
                                val trimmed = File(dir, "vtrim_$stamp.mp4")
                                if (MediaTools.trimVideoAudio(ctx, u, trimmed, vTrimStart, vTrimEnd, !videoMuted)) {
                                    trimmed.inputStream().use { inp -> FileOutputStream(vFile).use { inp.copyTo(it) } }
                                    runCatching { trimmed.delete() }
                                    true
                                } else runCatching { ctx.contentResolver.openInputStream(u)?.use { inp -> FileOutputStream(vFile).use { inp.copyTo(it) } }; true }.getOrDefault(false)
                            } else runCatching { ctx.contentResolver.openInputStream(u)?.use { inp -> FileOutputStream(vFile).use { inp.copyTo(it) } }; true }.getOrDefault(false)
                            if (!vOk) { bakeFail = "❌ Video bake failed (photo/video encode)"; return@withContext null }
                            notify("Preparing audio…")
                            // song audio; if it fails, fall back to a silent AAC track so the MP4 always has audio (WhatsApp needs it)
                            val haveSong = song != null && MediaTools.downloadAndTrimAudio(song.url, aFile, tStart, tEnd) && aFile.length() > 0
                            val audioSrc = if (haveSong) aFile else File(dir, "sil_$stamp.m4a").also { MediaTools.makeSilentAac(durMs, it) }
                            notify("Finalizing video…")
                            val muxTmp = File(dir, "mux_$stamp.mp4")
                            if (!MediaTools.muxVideoAudio(vFile, audioSrc, muxTmp)) { bakeFail = "❌ Audio mix failed (mux)"; return@withContext null }
                            // move moov atom to front (faststart) so WhatsApp can play it; fall back to raw mux if it fails
                            if (!MediaTools.faststart(muxTmp, outFile)) runCatching { muxTmp.copyTo(outFile, overwrite = true) }
                            if (!MediaTools.isValidMp4(outFile)) { bakeFail = "❌ Baked video came out invalid"; return@withContext null }
                            runCatching { vFile.delete(); aFile.delete(); muxTmp.delete(); File(dir, "sil_$stamp.m4a").delete() }
                            outFile
                        }
                        if (finalMp4 != null && finalMp4.exists()) {
                            notify("Uploading…")
                            // OOM fix: stream the file — never readBytes() a
                            // whole video into RAM (a ~96 MB bake OOMed).
                            val res = withContext(Dispatchers.IO) { GatewayClient.postStatusFile("video", finalMp4, caption, audience, recipients, song?.title ?: "", song?.artist ?: "") }
                            notify((if (res.first) "✅ " else "❌ ") + res.second)
                            runCatching { finalMp4.delete() }
                            if (res.first) { delay(1200); statuses = StatusData.merge(GatewayClient.getStatuses()) }
                        } else notify(bakeFail)
                    }
                } catch (e: Exception) { notify("failed: " + e.message) }
                finally {
                    statusUploading = false
                    NodeService.setUploadingStatus(ctx.applicationContext, false)
                }
            }
            }
        }, onCancel = { pendingStatus = null })
    }
    // v280: in-app status media picker (Nagram XF story-gallery style).
    // The system picker stays as the fallback when media access is denied.
    // v281: moved OUT of the pendingStatus?.let above — inside it the sheet
    // only composed when a status was already picked, so the FAB tap (which
    // sets statusPickerOpen while pendingStatus is null) never opened it.
    if (statusPickerOpen) AyxStatusPickerSheet(
        onPick = { uri, type -> statusPickerOpen = false; pendingStatus = uri to type },
        onDismiss = { statusPickerOpen = false },
        onSystemPicker = { statusPickerOpen = false; statusPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageAndVideo)) },
        onCamera = { ensureCameraPermission("status") },
    )
    // S5: status upload progress overlay.
    if (statusUploading) {
        Box(Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.6f)), contentAlignment = Alignment.Center) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                CircularProgressIndicator(color = Color.White, modifier = Modifier.size(48.dp))
                Spacer(Modifier.height(12.dp))
                Text("Uploading status…", color = Color.White, style = MaterialTheme.typography.bodyLarge)
            }
        }
    }

    if (textStatusDlg) {
        var vtext by remember { mutableStateOf("") }
        val bgColors = remember { listOf(0xFF128C7E, 0xFF075E54, 0xFF1F7AEC, 0xFF7E57C2, 0xFFEF5350, 0xFFFF7043, 0xFF5C6BC0, 0xFF26A69A, 0xFF8D6E63, 0xFF000000) }
        var bgIdx by remember { mutableStateOf(0) }
        fun hex(c: Long): String = "#" + (c and 0xFFFFFFL).toString(16).padStart(6, '0').uppercase()
        AlertDialog(
            onDismissRequest = { textStatusDlg = false },
            containerColor = dialogBg().copy(alpha = ayxDialogAlpha()),
            shape = uiShapeFor(24),
            icon = { AyxIcon(Icons.Filled.TextFields, null, tint = AYX_GREEN) },
            title = { Text("Text status") },
            text = {
                Column {
                    // live preview on the chosen background colour
                    Box(Modifier.fillMaxWidth().height(150.dp).clip(uiShapeFor(16)).background(Color(bgColors[bgIdx])), contentAlignment = Alignment.Center) {
                        Text(vtext.ifBlank { "Type your status…" }, color = Color.White, textAlign = TextAlign.Center, fontWeight = FontWeight.SemiBold,
                            style = MaterialTheme.typography.titleMedium, maxLines = 6, overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(18.dp))
                    }
                    Spacer(Modifier.height(12.dp))
                    if (TextAnimSettings.enabled.value) {
                        AnimatedOutlinedField(vtext, { vtext = it }, placeholderText = "Type your status…", modifier = Modifier.fillMaxWidth(), shape = uiShapeFor(14), maxLines = 4)
                    } else {
                        OutlinedTextField(vtext, { vtext = it }, placeholder = { Text("Type your status…") }, modifier = Modifier.fillMaxWidth(), shape = uiShapeFor(14), maxLines = 4)
                    }
                    Spacer(Modifier.height(10.dp))
                    Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        bgColors.forEachIndexed { i, c ->
                            Box(Modifier.size(34.dp).clip(CircleShape).background(Color(c))
                                .border(if (i == bgIdx) 3.dp else 1.dp, if (i == bgIdx) MaterialTheme.colorScheme.primary else Color.White.copy(alpha = 0.35f), CircleShape)
                                .clickable { bgIdx = i })
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(enabled = vtext.isNotBlank(), onClick = {
                    val t = vtext.trim(); textStatusDlg = false
                    if (t.isNotEmpty()) scope.launch {
                        notify("Posting text status…")
                        val res = GatewayClient.postTextStatus(t, hex(bgColors[bgIdx]), "all", emptyList())
                        notify((if (res.first) "✅ " else "❌ ") + res.second)
                        if (res.first) { delay(1200); statuses = StatusData.merge(GatewayClient.getStatuses()) }
                    }
                }) { Text("Post", color = AYX_GREEN) }
            },
            dismissButton = { TextButton(onClick = { textStatusDlg = false }) { Text("Cancel") } }
        )
    }

    if (showAdminAnnDlg) {
        AyxUpdatesDialog(
            ctx = ctx,
            annVersion = ayxAnnVer,
            msgVersion = ayxMsgVer,
            initialTab = adminDlgTab,
            onTabChange = { adminDlgTab = it },
            onPhoneClick = { jid -> showAdminAnnDlg = false; openChat = jid; screen = "chats" },
            onNotify = { notify(it) },
            onClose = { showAdminAnnDlg = false },
        )
    }


    // v163: chat/group info page (header name tap / menu → Info). Rendered
    // below the media viewers in z-order so a gallery tap can open the
    // full image/video viewer on top of it, exactly like from a bubble.
    // v165: the sheet lifts itself above the Scaffold via zIndex(50f) in
    // its root (this emission precedes the Scaffold — see ChatInfoSheet).
    infoChat?.let { ij ->
        ChatInfoSheet(
            jid = ij,
            title = infoTitle,
            isGroup = ij.endsWith("@g.us"),
            dpCache = dpCache,
            previewCache = previewCache,
            onClose = { infoChat = null },
            onAvatarClick = { dpView = ij },
            onOpenMedia = { openMedia(it) },
            onNotify = { notify(it) },
        )
    }

    // v202: swipeable chat media viewer — left/right swipes through ALL
    // photo+video messages of the chat (oldest first, sent + received).
    // Pinch/pan are kept per page; a horizontal drag swipes the pager ONLY
    // when the current image is at minimum zoom (see pagedViewerGestures) —
    // zoomed-in drags pan the image, like WhatsApp. Back (system / top-bar
    // arrow) closes; single-tap still does nothing (v144 behavior kept).
    mediaViewer?.let { (mediaList, startIdx) ->
        BackHandler { mediaViewer = null }
        ForceLightSystemBarIcons()
        MediaPagerViewer(
            mediaList = mediaList,
            startIndex = startIdx,
            title = chatTitleOf(messages, mediaList.first().chat),
            onClose = { mediaViewer = null },
            onDownload = { msg -> downloadMedia(scope, ctx, msg) { s -> notify(s) } },
            onShare = { msg -> shareMedia(scope, ctx, msg) { s -> notify(s) } },
            onForward = { msg -> if (msg.id == null) notify("can't forward this") else { mediaViewer = null; forwardMsg = msg } },
        )
    }
    // Status viewer — wrapped in the chosen page-transition animation so the
    // Animation Style setting visibly applies when opening/closing a status.
    // K: zIndex wrapper — the status overlay must be drawn ABOVE the Scaffold / floating Home-Status bar.
    // State-driven variant (targetState): each animation slot renders the
    // sender OF ITS OWN slot. The old screenKey version read the live
    // storyView in both slots during a transition → two StatusViewers (two
    // video players) stacked, the hidden one playing/ghosting behind.
    val downloadStatusItem: (GatewayClient.StatusItem) -> Unit = { st ->
        val name = st.mediaName
        if (name != null) scope.launch {
            val cachedBytes = runCatching {
                StatusMediaCache.fileFor(ctx, name).takeIf { it.exists() && it.length() > 0L }?.readBytes()
            }.getOrNull()
            val bytes = cachedBytes ?: GatewayClient.mediaBytes(name)
            if (bytes == null) notify("turn on Save media (Settings) to download")
            else {
                val ok = MediaSaver.save(ctx, bytes, name, st.mediaType ?: "document")
                notify(if (ok) "saved to $APP_NAME folder" else "save failed")
            }
        }
    }
    val deleteStatusItem: (String) -> Unit = { id ->
        scope.launch {
            // SD1: go through StatusDl (server revoke + local tombstone).
            val (_, msg) = StatusDl.deleteEverywhere(id)
            notify(msg)
            statuses = StatusData.merge(GatewayClient.getStatuses())
        }
    }
    Box(Modifier.zIndex(100f)) {
    AyxAnimatedScreen(targetState = storyView) { shownSender ->
        shownSender?.let { sender ->
            StatusViewer(
                statuses = allStatuses,
                startSender = sender,
                dpCache = dpCache,
                onDownload = downloadStatusItem,
                onDeleteStatus = deleteStatusItem,
                onReply = { senderJid, statusItem, text ->
                    scope.launch {
                        when (GatewayClient.sendStatusReply(senderJid, statusItem.id, text, senderJid, statusItem.text, statusItem.mediaType)) {
                            is GatewayClient.SendOutcome.Sent -> notify("Reply sent")
                            is GatewayClient.SendOutcome.Queued -> {
                                statusItem.id?.let { qid -> SendQueue.enqueue(ctx, senderJid, text, qid) }
                                notify("Reply queued — will send when reconnected")
                            }
                            is GatewayClient.SendOutcome.NeedRelogin -> notify("Session expired — scan QR again")
                        }
                    }
                },
                onSeen = { st ->
                    // V3: viewing marks the status as READ. The local seen-mark
                    // always applies (app's own "Viewed" bucket); the network
                    // receipt respects the "Hide status view" privacy setting.
                    if (!st.id.isNullOrBlank()) {
                        StatusData.markSeen(st.id)
                        if (st.sender != AyxSync.AYX_ADMIN_SENDER && !settings.hideStatusRead) {
                            scope.launch { GatewayClient.markStatusRead(st.id!!, st.sender) }
                        }
                    }
                },
                onForwardStatus = { id -> forwardStatusId = id },
                // v282 (Nagram): tap the viewer header opens that person's chat.
                onOpenChat = { jid -> storyView = null; storyStatusId = null; openChat = jid; screen = "chats" },
                onRefreshStatuses = { scope.launch { statuses = StatusData.merge(GatewayClient.getStatuses()) } },
                onOpenAyxUpdates = { storyView = null; storyStatusId = null; adminDlgTab = 1; showAdminAnnDlg = true },
                onClose = { storyView = null; storyStatusId = null },
                startStatusId = storyStatusId
            )
        }
    }
    }
    if (showMyStatusSheet) {
        MyStatusSheet(
            mine = statuses.filter { it.mine },
            dpCache = dpCache,
            onOpenStatus = { st ->
                storyStatusId = st.id
                storyView = st.sender
            },
            onAddStatus = {
                ensureContacts()
                statusPickerOpen = true
            },
            onForwardStatus = { id -> forwardStatusId = id },
            onDownloadStatus = downloadStatusItem,
            onDeleteStatus = deleteStatusItem,
            onRefresh = { scope.launch { statuses = StatusData.merge(GatewayClient.getStatuses()) } },
            onClose = { showMyStatusSheet = false },
        )
    }
    pendingDpCropUri?.let { dpUri ->
        PhotoCropDialog(
            ctx = ctx,
            uri = dpUri,
            initialRatioIdx = 1,
            maxEdgePx = 720,
            onApply = { bytes ->
                pendingDpCropUri = null
                uploadCroppedProfileDp(bytes)
            },
            onCancel = { pendingDpCropUri = null },
        )
    }
    // profile-photo viewer (tap a contact avatar in a chat) — preview full DP + download
    dpView?.let { jid ->
        val nm = chatTitleOf(messages, jid)
        ProfilePhotoViewer(jid, nm,
            onDownload = {
                scope.launch {
                    val bytes = GatewayClient.dpBytes(jid)
                    if (bytes == null) notify("no profile photo to download")
                    else {
                        val ok = MediaSaver.save(ctx, bytes, "dp_" + jid.substringBefore("@").filter { it.isDigit() } + ".jpg", "image")
                        notify(if (ok) "photo saved to $APP_NAME folder" else "save failed")
                    }
                }
            },
            onClose = { dpView = null })
    }

    // v178: the header title no longer depends on the global poll feed
    // alone (see chatHeaderTitle) — a chat aged out of the feed showed
    // "Unknown" while its bubbles and DP rendered fine.
    val chatName = openChat?.let { c -> chatHeaderTitle(c, messages.filter { it.chat == c }, chats) }
    // Opening a group with no cached subject yet: fetch the Baileys group
    // name so the chat header shows the group name, not "Group".
    LaunchedEffect(openChat) {
        val c = openChat
        if (c != null && c.endsWith("@g.us") && GroupNameStore.nameFor(c) == null) {
            runCatching { GatewayClient.getGroupName(c) }
        }
    }
    val title = when {
        !isSessionActive && localPaired && !status.needRelogin && !restoreTimedOut -> "Connecting…"
        !isSessionActive -> "Link device"
        openChat != null -> chatName ?: "Chat"
        screen == "settings" -> if (settingsPage == "home") "Settings" else settingsTitle(settingsPage)
        screen == "newchat" -> "New chat"
        screen == "profile" -> "Profile"
        else -> APP_NAME
    }

    if (showNewChat) {
        var num by remember { mutableStateOf("91") }
        var cts by remember { mutableStateOf(listOf<GatewayClient.Contact>()) }
        var csearch by remember { mutableStateOf("") }
        LaunchedEffect(Unit) { cts = GatewayClient.getContacts() }
        Dialog(onDismissRequest = { showNewChat = false }) {
            StyledSurface(shape = uiShapeFor(16), color = dialogBg()) {
                Column(Modifier.padding(16.dp).fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("New chat", style = MaterialTheme.typography.titleLarge)
                    OutlinedTextField(num, { num = it.filter(Char::isDigit) }, label = { Text("Number with country code") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone), modifier = Modifier.fillMaxWidth())
                    Button(onClick = { if (num.length in 8..15) { openChat = num + "@s.whatsapp.net"; showNewChat = false } },
                        enabled = num.length in 8..15, modifier = Modifier.fillMaxWidth()) { Text("Start with number") }
                    HorizontalDivider()
                    OutlinedTextField(csearch, { csearch = it }, label = { Text("Search contacts") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    val filtered = cts.filter { it.name.contains(csearch, true) || it.number.contains(csearch) }
                    if (cts.isEmpty()) Text("No contacts synced yet (they sync from WhatsApp over time).", style = MaterialTheme.typography.bodySmall)
                    Column(Modifier.heightIn(max = 320.dp).verticalScroll(rememberScrollState())) {
                        filtered.take(80).forEach { c ->
                            Row(Modifier.fillMaxWidth().clickable { openChat = c.jid; showNewChat = false }.padding(vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                                Column {
                                    Text(c.name.ifBlank { "+" + c.number }, style = MaterialTheme.typography.bodyLarge)
                                    if (c.name.isNotBlank()) Text("+" + c.number, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                            }
                        }
                    }
                    TextButton(onClick = { showNewChat = false }, modifier = Modifier.align(Alignment.End)) { Text("Cancel") }
                }
            }
        }
    }

    // v209: In-app CameraX camera REMOVED per user — back to system default camera.

    Scaffold(
        // v306: NO contentWindowInsets override — the Scaffold default,
        // exactly as v303. v304 set it to 0 as part of its header
        // "overlap fix"; that whole cluster is reverted in this build
        // (see the topBar below).
        floatingActionButton = {
            if (isSessionActive && openChat == null && screen == "chats") {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                    modifier = Modifier.padding(bottom = 0.dp),
                ) {
                    AnimatedVisibility(
                        visible = chatsPage == 1,
                        enter = fadeIn(tween(180)) + scaleIn(tween(200), initialScale = 0.72f) + slideInVertically(tween(200)) { it / 2 },
                        exit = fadeOut(tween(140)) + scaleOut(tween(140), targetScale = 0.72f) + slideOutVertically(tween(140)) { it / 2 },
                    ) {
                        AyxDockFab(
                            onClick = { ensureContacts(); textStatusDlg = true },
                            contentDescription = "Text status",
                            size = 46.dp,
                            pressedScale = 0.90f,
                        ) { AyxIcon(Icons.Filled.Edit, "text status", modifier = Modifier.size(20.dp)) }
                    }
                    AyxDockFab(
                        onClick = {
                            ensureContacts()
                            if (chatsPage == 1) statusPickerOpen = true
                            else screen = "newchat"
                        },
                        contentDescription = if (chatsPage == 1) "Add status" else "New chat",
                        accentTint = chatsPage == 1,
                    ) {
                        AyxIcon(
                            Icons.Filled.Add,
                            if (chatsPage == 1) "add status" else "new chat",
                            modifier = Modifier.size(27.dp),
                        )
                    }
                }
            }
        },
        bottomBar = {},   // Home/Status nav is a FLOATING rounded glass bar overlaid on the content (see below)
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
            if (openChat == null) {
            if (AyxHeaderSettings.floating.value) {
                // v310: floating glass header — avatar | title pill | search + settings.
                AyxFloatingHeader(
                    leading = {
                        if (screen == "settings" || screen == "newchat" || screen == "profile")
                            AyxGlassCircle(onClick = { if (screen == "settings" && settingsPage != "home") settingsPage = settingsParent(settingsPage) else screen = "chats" }) {
                                AyxIcon(Icons.AutoMirrored.Filled.ArrowBack, "back")
                            }
                        else if (isSessionActive && myJid != null)
                            Box(Modifier.size(44.dp).clip(CircleShape).clickable { screen = "profile" }) { Avatar(myJid!!, "Me", dpCache, 44.dp, retry = true) }
                        else Spacer(Modifier.size(1.dp))
                    },
                    center = {
                        // title = default (double-tap / long-press on it still reveals hidden chats)
                        val titleC: @Composable () -> Unit = {
                            Text(title, fontWeight = FontWeight.Bold, maxLines = 1, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis, modifier = Modifier.combinedClickable(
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
                            if (chatsPage == 1) {
                                if (StatusFlags.reveal) StatusFlags.reveal = false
                                else {
                                    val km = ctx.getSystemService(KeyguardManager::class.java)
                                    if (km != null && km.isKeyguardSecure) statusRevealUnlock.launch(km.createConfirmDeviceCredentialIntent("Show hidden statuses", "Verify to reveal"))
                                    else StatusFlags.reveal = true
                                }
                            } else {
                                if (ChatFlags.reveal) ChatFlags.reveal = false
                                else {
                                    val km = ctx.getSystemService(KeyguardManager::class.java)
                                    if (km != null && km.isKeyguardSecure) revealUnlock.launch(km.createConfirmDeviceCredentialIntent("Show hidden chats", "Verify to reveal"))
                                    else ChatFlags.reveal = true
                                }
                            }
                        },
                        onLongClick = {}))
                        }
                        if (screen == "chats" && isSessionActive) {
                            // v312: tap the search icon -> the title fades out and the search field
                            // grows in place (AnimatedContent); close puts the title back.
                            AnimatedContent(
                                targetState = searchMode,
                                transitionSpec = { (fadeIn(tween(220)) + scaleIn(tween(220), initialScale = 0.92f)) togetherWith fadeOut(tween(150)) },
                                label = "headerSearch",
                            ) { inSearch ->
                                if (inSearch) {
                                    val searchFr = remember { FocusRequester() }
                                    LaunchedEffect(Unit) { delay(120); runCatching { searchFr.requestFocus() } }
                                    androidx.compose.foundation.text.BasicTextField(
                                        value = searchQuery, onValueChange = { searchQuery = it }, singleLine = true,
                                        textStyle = MaterialTheme.typography.bodyLarge.copy(color = MaterialTheme.colorScheme.onSurface),
                                        cursorBrush = androidx.compose.ui.graphics.SolidColor(MaterialTheme.colorScheme.primary),
                                        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp).focusRequester(searchFr),
                                        decorationBox = { inner ->
                                            Row(verticalAlignment = Alignment.CenterVertically) {
                                                AyxIcon(Icons.Filled.Search, "search", tint = MaterialTheme.colorScheme.onSurface)
                                                Spacer(Modifier.width(10.dp))
                                                Box(Modifier.weight(1f)) {
                                                    if (searchQuery.isEmpty()) Text("Search chats", color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1)
                                                    inner()
                                                }
                                            }
                                        },
                                    )
                                } else titleC()
                            }
                        } else titleC()
                    },
                    trailing = {
                        if (isSessionActive && screen == "chats") {
                            if (searchMode) {
                                AyxGlassCircle(onClick = { searchMode = false; searchQuery = "" }) { AyxIcon(Icons.Filled.Close, "close") }
                            } else {
                                AyxGlassCircle(onClick = { searchMode = true }) { AyxIcon(Icons.Filled.Search, "search") }
                                AyxGlassCircle(onClick = { settingsPage = "home"; screen = "settings" }) { AyxIcon(Icons.Filled.Settings, "settings") }
                            }
                        }
                    },
                    transparent = screen != "chats",
                )
            } else {
            Surface(color = MaterialTheme.colorScheme.surfaceContainer.copy(alpha = 0.50f), shadowElevation = 6.dp, tonalElevation = 0.dp,
                border = BorderStroke(1.dp, Color.White.copy(alpha = 0.28f)),
                shape = RoundedCornerShape(bottomStart = 26.dp, bottomEnd = 26.dp), modifier = Modifier.fillMaxWidth().offset(y = (-4).dp)) {
            Box {
            Box(Modifier.matchParentSize().background(Brush.linearGradient(listOf(Color.White.copy(alpha = 0.14f), Color.Transparent, Color.White.copy(alpha = 0.03f)))))
            CenterAlignedTopAppBar(
                colors = TopAppBarDefaults.centerAlignedTopAppBarColors(containerColor = Color.Transparent),
                title = {
                    // v161: searching no longer replaces this header — the
                    // original title stays, and the search box floats under
                    // it as a light-blur pill (see ChatsWithStatus).
                    if (openChat != null) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Avatar(openChat!!, chatName ?: "?", dpCache, 38.dp, CircleShape)
                            Spacer(Modifier.width(9.dp))
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                Text(title, maxLines = 1, fontWeight = FontWeight.Bold, style = MaterialTheme.typography.titleMedium, modifier = Modifier.widthIn(max = 190.dp).basicMarquee())
                                val sub = chatPresence?.let { pr ->
                                    when (pr.state) {
                                        "composing" -> "typing..."
                                        "recording" -> "recording..."
                                        else -> if (pr.online) "online" else if (pr.lastSeen > 0) "last seen " + fmt(pr.lastSeen * 1000) else ""
                                    }
                                } ?: ""
                                // v276: typing/recording shows in green, like official WhatsApp.
                                val subColor = if (chatPresence?.state == "composing" || chatPresence?.state == "recording") AYX_GREEN else MaterialTheme.colorScheme.onSurfaceVariant
                                if (sub.isNotEmpty()) Text(sub, style = MaterialTheme.typography.labelSmall, color = subColor)
                            }
                        }
                    } else Text(title, fontWeight = FontWeight.Bold, modifier = Modifier.combinedClickable(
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
                            if (chatsPage == 1) {
                                if (StatusFlags.reveal) StatusFlags.reveal = false
                                else {
                                    val km = ctx.getSystemService(KeyguardManager::class.java)
                                    if (km != null && km.isKeyguardSecure) statusRevealUnlock.launch(km.createConfirmDeviceCredentialIntent("Show hidden statuses", "Verify to reveal"))
                                    else StatusFlags.reveal = true
                                }
                            } else {
                                if (ChatFlags.reveal) ChatFlags.reveal = false
                                else {
                                    val km = ctx.getSystemService(KeyguardManager::class.java)
                                    if (km != null && km.isKeyguardSecure) revealUnlock.launch(km.createConfirmDeviceCredentialIntent("Show hidden chats", "Verify to reveal"))
                                    else ChatFlags.reveal = true
                                }
                            }
                        },
                        onLongClick = {}))
                },
                navigationIcon = {
                    if (openChat != null || screen == "settings" || screen == "newchat" || screen == "profile")
                        IconButton(onClick = { if (openChat != null) openChat = null else if (screen == "settings" && settingsPage != "home") settingsPage = settingsParent(settingsPage) else screen = "chats" },
                            modifier = Modifier.padding(start = 6.dp).clip(CircleShape).background(MaterialTheme.colorScheme.onSurface.copy(alpha = 0.06f))) {
                            AyxIcon(Icons.AutoMirrored.Filled.ArrowBack, "back")
                        }
                    else if (isSessionActive && myJid != null)
                        Box(Modifier.padding(start = 10.dp).clip(CircleShape).clickable { screen = "profile" }) { Avatar(myJid!!, "Me", dpCache, 34.dp) }
                },
                actions = {
                    if (isSessionActive && openChat == null && screen == "chats") {
                        if (searchMode) {
                            IconButton(onClick = { searchMode = false; searchQuery = "" }) { AyxIcon(Icons.Filled.Close, "close") }
                        } else {
                            Row(Modifier.padding(end = 4.dp).clip(uiShapeFor(22)).background(MaterialTheme.colorScheme.onSurface.copy(alpha = 0.06f))) {
                                IconButton(onClick = { searchMode = true }) { AyxIcon(Icons.Filled.Search, "search") }
                                IconButton(onClick = { settingsPage = "home"; screen = "settings" }) { AyxIcon(Icons.Filled.Settings, "settings") }
                            }
                        }
                    }
                    if (openChat != null) {
                        var menu by remember { mutableStateOf(false) }
                        val ocb = openChat
                        val isBlocked = ocb != null && ocb in blockedJids
                        Row(Modifier.padding(end = 4.dp).clip(uiShapeFor(22)).background(MaterialTheme.colorScheme.onSurface.copy(alpha = 0.06f))) {
                            IconButton(onClick = { showSetName = true }) { AyxIcon(Icons.Filled.Edit, "set name") }
                            IconButton(onClick = { menu = true }) { AyxIcon(Icons.Filled.MoreVert, "menu") }
                        }
                        DropdownMenu(expanded = menu, onDismissRequest = { menu = false }, containerColor = MaterialTheme.colorScheme.surface.copy(alpha = ayxMenuAlpha())) {
                            DropdownMenuItem(text = { Text("Change wallpaper") }, onClick = { menu = false; chatWallpaperPicker.launch("image/*") })
                            if (!isBlocked) DropdownMenuItem(text = { Text("Block contact") }, onClick = {
                                menu = false
                                val c = openChat
                                if (c != null) scope.launch { runCatching { GatewayClient.blockChat(c, true) }.onSuccess { notify("blocked"); blockedJids = blockedJids + c; blkPrefs.edit().putStringSet("blocked", blockedJids).apply() }.onFailure { notify("failed: ${it.message}") } }
                            })
                            if (isBlocked) DropdownMenuItem(text = { Text("Unblock contact") }, onClick = {
                                menu = false
                                val c = openChat
                                if (c != null) scope.launch { runCatching { GatewayClient.blockChat(c, false) }.onSuccess { notify("unblocked"); blockedJids = blockedJids - c; blkPrefs.edit().putStringSet("blocked", blockedJids).apply() }.onFailure { notify("failed: ${it.message}") } }
                            })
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
        val homeBlur by animateDpAsState(if (textStatusDlg || showSetName) 16.dp else 0.dp, label = "homeblur")
        // v271: blur ONLY while a dialog is actually up — an unconditional
        // .blur(0.dp) still routes the home content through the blur
        // render path on every remount (same class as the v268 fixes).
        Box(Modifier.fillMaxSize().then(if (homeBlur > 0.dp) Modifier.blur(homeBlur) else Modifier)) {
        if (openChat != null && isSessionActive) {
            val ocChat = openChat!!
            // ===== Edge-to-edge chat: wallpaper + messages full-bleed, floating glass header on top =====
            // isChat = fade-only: a scale transition here lays old + new
            // chat out together (overlapping bubbles, ghost input text).
            // v271: same slot-state hazard as the home list — render from
            // the slot's chat id, not the live openChat, so a direct chat
            // switch never double-attaches one chat's list state.
            AyxAnimatedScreen<String>(targetState = "chat|${openChat!!}", isChat = true) { slot ->
            val slotChat = slot.removePrefix("chat|")
            ChatDetail(
                chat = slotChat,
                messages = messages.filter { it.chat == slotChat } + vvLocal.filter { it.chat == slotChat },
                optimistic = optimistic.filter { it.chat == slotChat },
                uploading = uploading.filter { it.chat == slotChat },
                // Send stays enabled when disconnected — the message is
                // queued (banner + retry) instead of being blocked or
                // faked as sent. Only a logged-out session blocks sends
                // (LinkScreen takes over then).
                canSend = true,
                pendingMedia = pendingMedia,
                onClearPendingMedia = { pendingMedia = null; sendViewOnce = false },
                viewOnce = sendViewOnce,
                onToggleViewOnce = { sendViewOnce = !sendViewOnce },
                pendingBatch = pendingBatch,
                onClearPendingBatch = { pendingBatch = emptyList() },
                onSendBatch = { caption ->
                    val batch = pendingBatch
                    val mjid = openChat
                    pendingBatch = emptyList()
                    if (mjid != null && batch.isNotEmpty()) scope.launch {
                        // One albumId for the whole batch → the chat shows ONE
                        // grouped album bubble, not N separate bubbles.
                        val albumId = if (batch.size > 1) "alb-" + System.currentTimeMillis().toString(36) + "-" + batch.size else ""
                        var sentAny = false
                        for ((idx, item) in batch.withIndex()) {
                            val (buri, btype) = item
                            val up = UploadingMedia(mjid, buri, btype)
                            uploading.add(up)
                            try {
                                // OOM fix: stream the file — never readBytes()
                                // a whole video into RAM (128 MB alloc OOM).
                                val input = withContext(Dispatchers.IO) { ctx.contentResolver.openInputStream(buri) }
                                if (input == null) { notify("can't read file") }
                                else {
                                    // Caption rides on the FIRST item only (WhatsApp album style).
                                    GatewayClient.sendMediaStream(mjid, input, btype, queryName(ctx, buri) ?: "file", if (idx == 0) caption else "", albumId, batch.size)
                                    sentAny = true
                                }
                            } catch (e: Exception) { notify("send failed: " + e.message) }
                            finally { uploading.remove(up) }
                        }
                        if (sentAny) { notify("sent"); runCatching { messages = GatewayClient.getMessages() } }
                    }
                },
                onSend = { text ->
                    val pmSend = pendingMedia
                    if (pmSend != null) {
                        val muri = pmSend.first; val mtypeSend = pmSend.second
                        val mjid = openChat; val mcap = text.trim()
                        val voSend = (mtypeSend == "image" || mtypeSend == "video") && sendViewOnce
                        pendingMedia = null; sendViewOnce = false
                        if (mjid != null) scope.launch {
                            try {
                                // OOM fix: stream the file — never readBytes()
                                // a whole video into RAM (128 MB alloc OOM).
                                val input = withContext(Dispatchers.IO) { ctx.contentResolver.openInputStream(muri) }
                                if (input == null) { notify("can't read file"); return@launch }
                                // S4: show uploading progress in chat (WhatsApp-style).
                                val up = UploadingMedia(mjid, muri, mtypeSend)
                                uploading.add(up)
                                try {
                                    // images/videos go as real inline media (original bytes, no re-compression = high quality by default); other files as documents
                                    GatewayClient.sendMediaStream(mjid, input, mtypeSend, queryName(ctx, muri) ?: "file", mcap, viewOnce = voSend)
                                    notify(if (voSend) "sent (view once)" else "sent")
                                    runCatching { messages = GatewayClient.getMessages() }
                                } finally {
                                    uploading.remove(up)
                                }
                            } catch (e: Exception) { notify("send failed: " + e.message) }
                        }
                    } else if (SarvamTts.isVvCommand(text)) {
                        val speakText = SarvamTts.extractText(text)
                        val ts = System.currentTimeMillis()
                        // 1) keep ".vv <text>" locally only (never sent)
                        vvLocal.add(GatewayClient.Msg(slotChat, "", true, text.trim(), ts))
                        VvLocal.add(ctx, slotChat, text.trim(), ts)
                        // 2) gateway makes the voice + sends ONLY the voice note
                        scope.launch {
                            try {
                                notify("Voice bana raha hai...")
                                GatewayClient.sendVoice(slotChat, speakText)
                                notify("Voice bheja gaya")
                            } catch (e: Exception) { notify("VV error: " + e.message) }
                        }
                    } else {
                    val ts = System.currentTimeMillis()
                    val opt = OptMsg(slotChat, text, ts)
                    optimistic.add(opt)
                    scope.launch {
                        // Make sure the ACTIVE account's gateway is up
                        // before sending (v291: account 2 lives in the
                        // :gateway2 process — starting its node here would
                        // be a second nativeStart and kill the app).
                        withContext(Dispatchers.IO) { ensureActiveGateway(ctx.applicationContext) }
                        // ONE stable id for this send: shared by the retry
                        // attempts AND the later queue flush, so the
                        // gateway dedupes instead of delivering twice.
                        val mid = GatewayClient.newClientMsgId()
                        when (val r = GatewayClient.sendTextReliable(slotChat, text, clientMsgId = mid)) {
                            is GatewayClient.SendOutcome.Sent -> {
                                // Don't wait for the next poll cycle — pull messages NOW so the
                                // optimistic bubble swaps to the real one (with ticks) in ~1s
                                // instead of lingering until the poll loop's next getMessages().
                                runCatching { messages = GatewayClient.getMessages() }
                            }
                            is GatewayClient.SendOutcome.Queued -> {
                                optimistic.remove(opt)
                                SendQueue.enqueue(ctx, slotChat, text, null, mid)
                                // Keep the message visible but marked
                                // queued — never fake it as sent.
                                optimistic.add(OptMsg(slotChat, text, ts, queued = true))
                                notify("Connecting… message queued — will send when reconnected")
                            }
                            is GatewayClient.SendOutcome.NeedRelogin -> {
                                optimistic.remove(opt)
                                notify("Session expired — scan QR again")
                            }
                        }
                    }
                    }
                },
                onMedia = { openMedia(it) },
                onShare = { shareMedia(scope, ctx, it) { s -> notify(s) } },
                onDownload = { downloadMedia(scope, ctx, it) { s -> notify(s) } },
                onReact = { m, e -> scope.launch { m.id?.let { GatewayClient.react(m.chat, it, e, m.fromMe) } } },
                onDeleteMsg = { m, everyone ->
                    DeletedMsgs.remove(ctx, m.chat, m.id, m.ts, m.text)
                    messages = messages.filterNot { x ->
                        if (m.id != null) x.id == m.id
                        else (x.chat == m.chat && x.text == m.text && kotlin.math.abs(x.ts - m.ts) < 6000L)
                    }
                    scope.launch {
                        GatewayClient.deleteMessage(m.chat, m.id, m.text, m.ts, everyone, m.fromMe)
                        messages = GatewayClient.getMessages()
                        chats = GatewayClient.getChats()
                    }
                },
                onAttach = { picker.launch("*/*") },
                onPickChatPhoto = { photoPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageAndVideo)) },
                onPickChatVideo = { videoPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.VideoOnly)) },
                onCamera = { openCamera() },
                onReplySend = { text, qid, qtext ->
                    val ts = System.currentTimeMillis()
                    val opt = OptMsg(slotChat, text, ts, qtext)
                    optimistic.add(opt)
                    scope.launch {
                        // v291: ensure the ACTIVE account's gateway (see onSend above).
                        withContext(Dispatchers.IO) { ensureActiveGateway(ctx.applicationContext) }
                        val mid = GatewayClient.newClientMsgId()
                        when (val r = GatewayClient.sendTextReliable(slotChat, text, qid, clientMsgId = mid)) {
                            is GatewayClient.SendOutcome.Sent -> {
                                // Immediate refresh — see onSend above.
                                runCatching { messages = GatewayClient.getMessages() }
                            }
                            is GatewayClient.SendOutcome.Queued -> {
                                optimistic.remove(opt)
                                SendQueue.enqueue(ctx, slotChat, text, qid, mid)
                                optimistic.add(OptMsg(slotChat, text, ts, qtext, queued = true))
                                notify("Connecting… message queued — will send when reconnected")
                            }
                            is GatewayClient.SendOutcome.NeedRelogin -> {
                                optimistic.remove(opt)
                                notify("Session expired — scan QR again")
                            }
                        }
                    }
                },
                onEditMsg = { m, txt ->
                    val mid = m.id
                    if (mid == null) notify("can't edit this message")
                    else scope.launch {
                        runCatching { GatewayClient.editMessage(m.chat, mid, txt) }
                            .onSuccess { r -> if (r.optBoolean("ok", false)) { notify("edited"); messages = GatewayClient.getMessages() } else notify("edit failed: " + r.optString("error", "too old?")) }
                            .onFailure { notify("edit error: ${it.message}") }
                    }
                },
                onForward = { m -> if (m.id == null) notify("can't forward this") else forwardMsg = m },
                onAvatarClick = { jid -> dpView = jid },
                previewCache = previewCache,
                dpCache = dpCache,
                wallpaper = chatWp,
                queuedCount = optimistic.count { it.chat == slotChat && it.queued },
                onRetryQueued = { scope.launch {
                    val delivered = GatewayClient.flushSendQueue(ctx)
                    delivered.forEach { q -> optimistic.removeAll { it.chat == q.jid && it.text == q.text && it.ts == q.ts } }
                    notify(if (delivered.isNotEmpty()) "${delivered.size} queued message(s) sent" else "Still connecting… will retry automatically")
                } },
                // U2: selection state lives in the parent so the glass header renders selection mode.
                selMode = chatSelMode,
                onSelModeChange = { chatSelMode = it },
                selIds = chatSelIds,
                onExitSel = { exitChatSel() },
                onSelectionActions = { selActions = it },
                searchOpen = chatSearchOpen,
                onSearchOpenChange = { chatSearchOpen = it },
                presence = chatPresence,
                // v290 (Feature 2): status-reply preview — a quoted message
                // whose id matches a status shows its cover photo; tapping
                // it opens that exact status in the viewer.
                statuses = statuses,
                onOpenStatus = { st -> storyStatusId = st.id; storyView = st.sender },
            )
            }
            val ocBlocked = ocChat in blockedJids
            ChatGlassHeader(
                jid = ocChat,
                name = title,
                presence = chatPresence,
                dpCache = dpCache,
                isBlocked = ocBlocked,
                onBack = { markChatRead(ocChat); openChat = null },
                onEdit = { showSetName = true },
                onWallpaper = { chatWallpaperPicker.launch("image/*") },
                onBlock = { scope.launch { runCatching { GatewayClient.blockChat(ocChat, true) }.onSuccess { notify("blocked"); blockedJids = blockedJids + ocChat; blkPrefs.edit().putStringSet("blocked", blockedJids).apply() }.onFailure { notify("failed: ${it.message}") } } },
                onUnblock = { scope.launch { runCatching { GatewayClient.blockChat(ocChat, false) }.onSuccess { notify("unblocked"); blockedJids = blockedJids - ocChat; blkPrefs.edit().putStringSet("blocked", blockedJids).apply() }.onFailure { notify("failed: ${it.message}") } } },
                onAvatarClick = { dpView = ocChat },
                onInfo = { infoChat = ocChat; infoTitle = title },
                onSearch = { chatSearchOpen = true },
                // U2: selection mode renders inside the header (3-dot replaced by delete + select-all).
                selCount = if (chatSelMode) chatSelIds.size else 0,
                onExitSel = { exitChatSel() },
                onDeleteSel = { selActions?.deleteSelected?.invoke() },
                onSelectAll = { selActions?.selectAll?.invoke() },
            )
        } else {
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
            // v297: cached home — a locally paired session WITH cached
            // chats shows the home list immediately, before the first
            // poll reports registered. The poll corrects this within ~1s
            // if the session is actually dead (needRelogin -> "link").
            // Without a cache the restoring/link states are unchanged.
            // v304: first branch is isSessionActive (registered, paired,
            // or cached — see above). The restoring branch is KEPT: a
            // paired session whose gateway hasn't reported yet must still
            // show Restoring, never the QR screen (v149/v175).
            val linkState = when {
                isSessionActive -> "main"
                !status.registered && localPaired && !status.needRelogin && !restoreTimedOut -> "restoring"
                !status.registered -> "link"
                else -> "main"
            }
            AyxAnimatedScreen<String>(targetState = "$screen|$settingsPage|$linkState", instantWhenTarget = { it.startsWith("chats|") }) { slot ->
            val slotParts = slot.split("|")
            val slotScreen = slotParts.getOrNull(0) ?: "chats"
            val slotPage = slotParts.getOrNull(1) ?: "home"
            val slotLink = slotParts.getOrNull(2) ?: "main"
            when {
                // AyX Group system channel — independent of WhatsApp link state.
                // v149: a paired session is saved on this device and the
                // gateway has not finished restoring it (and has NOT declared
                // it dead via needRelogin) — restoring state, never the QR
                // screen: no QR exists for this user, so LinkScreen could
                // only spin on "Generating QR…" (the v148 lockup).
                // v175: unless that restoring drags past ~90s — then the
                // session is a zombie (restoreTimedOut) and the link screen
                // below is the honest outcome after all.
                slotLink == "restoring" -> Box(Modifier.padding(pad)) { RestoringScreen(
                    // v297: a reset also wipes the local chat cache — a
                    // fresh login must never see the old account's chats.
                    onReset = { scope.launch { GatewayClient.logout(); ChatCache.clear(ctx); SessionMigration.purgePublic(ctx); notify("reset") } },
                    gatewayDown = gatewayDownLong,
                    lastError = status.lastError,
                    onRestart = { SessionBackup.restartApp(ctx) }) }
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
                    onBack = { webPairOpen = false }) } else Box(Modifier.padding(pad)) { LinkScreen(qr, status.pairingCode, zombieGateway = restoreTimedOut && !status.reachable,
                    onPair = { n -> scope.launch { try { notify("code: " + GatewayClient.pair(n)) } catch (e: Exception) { notify("pair error: ${e.message}") } } },
                    onReset = { scope.launch { GatewayClient.logout(); ChatCache.clear(ctx); SessionMigration.purgePublic(ctx); notify("reset") } },
                    onWebsitePair = { webPairOpen = true },
                    // v292: second-account link screen only — account 1 is
                    // linked (saved number), so there is an original account
                    // to go back to. First-time setup (active == "1", no
                    // saved number) gets no back button; back exits as before.
                    onBack = if (AccountStore.activeId() == "2" && AccountStore.numberFor("1") != null) ({ switchAccount("1") }) else null) }
                slotScreen == "settings" -> Box(Modifier.padding(pad)) { SettingsScreen(status, settings, page = slotPage, onPage = { settingsPage = it }, wallpaperVersion = wallpaperVersion,
                    onToggle = { patch -> scope.launch { runCatching { GatewayClient.patchSettings(patch) }.onSuccess { settings = it }.onFailure { notify("save failed: " + (it.message ?: "gateway busy")) } } },
                    onRules = { r -> scope.launch { runCatching { GatewayClient.setRules(r) }.onSuccess { settings = it }.onFailure { notify("save failed: " + (it.message ?: "gateway busy")) } } },
                    onLogout = { scope.launch { GatewayClient.logout(); ChatCache.clear(ctx); SessionMigration.purgePublic(ctx); notify("logged out") } }, ctx = ctx,
                    onPickWallpaper = { wallpaperPicker.launch("image/*") },
                    onRemoveWallpaper = { File(ctx.filesDir, "wallpaper.jpg").delete(); loadWallpaper(); wallpaperVersion++; notify("wallpaper removed") },
                    onPickPhoto = { profilePicPicker.launch("image/*") },
                    onSaveName = { n -> scope.launch { runCatching { GatewayClient.setProfileName(n) }.onSuccess { persistProfileMeta(name = n); notify("name updated") }.onFailure { notify("name: ${it.message}") } } },
                    dpCache = dpCache,
                    messages = messages) }
                slotScreen == "newchat" -> Box(Modifier.padding(pad)) { NewChatScreen(deviceContacts, contactsLoading, dpCache,
                    onPickNumber = { num -> openChat = num + "@s.whatsapp.net"; screen = "chats" }) }
                slotScreen == "profile" -> Box(Modifier.padding(pad)) {
                    LaunchedEffect(Unit) {
                        val info = GatewayClient.getMeInfo()
                        if (info != null) {
                            persistProfileMeta(
                                name = info.name.trim().takeIf { it.isNotBlank() },
                                note = info.about.trim().takeIf { it.isNotBlank() },
                            )
                        }
                    }
                    ProfileScreen(
                        myJid = myJid,
                        savedName = savedProfileName,
                        savedNote = savedProfileAbout,
                        dpUploading = profileDpUploading,
                        dpVersion = profileDpVersion,
                        dpCache = dpCache,
                        onPickPhoto = { profilePicPicker.launch("image/*") },
                        onSaveName = { n -> scope.launch { runCatching { GatewayClient.setProfileName(n) }.onSuccess { persistProfileMeta(name = n); notify("name updated") }.onFailure { notify("name: ${it.message}") } } },
                        onSaveNote = { bio -> scope.launch { runCatching { GatewayClient.setProfileBio(bio) }.onSuccess { persistProfileMeta(note = bio); notify(if (bio.isBlank()) "note cleared" else "note updated") }.onFailure { notify("note: ${it.message}") } } },
                    )
                }
                else -> {
                    val homeTopBlurH = WindowInsets.statusBars.asPaddingValues().calculateTopPadding() + 78.dp
                    Box(Modifier.fillMaxSize().ayxTopBlur(homeTopBlurH, AyxHeaderSettings.floating.value && AyxHeaderSettings.scrollBlur.value, AyxHeaderSettings.radiusDp())) {
                    ChatsWithStatus(messages, chats, allStatuses, dpCache, searchQuery, chatsPage, topInset = pad.calculateTopPadding(),
                    ayxSnippet = ayxSnippet,
                    listPresence = listPresence,
                    searchMode = searchMode,
                    onSearchQuery = { searchQuery = it },
                    chatListState = homeChatListState,
                    updateBlur = updateBlur,
                    pickerOpen = statusPickerOpen,
                    onPageChange = { chatsPage = it },
                    onLoadStatuses = {
                        AyxSync.foregroundSync(ctx)
                        scope.launch { val fresh = GatewayClient.getStatuses(); statuses = if (fresh.isNotEmpty()) StatusData.merge(fresh) else StatusData.load(); StatusMediaCache.prefetch(ctx, statuses) }
                    },
                    onOpenStatus = { st ->
                        // v290: clear any status-reply preview target — a tap
                        // on the status list opens the sender's first unseen
                        // (existing behaviour), not a stale preview id.
                        storyStatusId = null
                        if (StatusFlags.isLocked(st.sender)) {
                            val km = ctx.getSystemService(KeyguardManager::class.java)
                            if (km != null && km.isKeyguardSecure) { pendingStatusOpen = st.sender; statusUnlockLauncher.launch(km.createConfirmDeviceCredentialIntent("Unlock status", "Verify to view this status")) }
                            else storyView = st.sender
                        } else storyView = st.sender
                    },
                    onOpenMyStatusSheet = { showMyStatusSheet = true },
                    onAddStatus = { ensureContacts(); statusPickerOpen = true },
                    onToggleStatusReveal = {
                        if (StatusFlags.reveal) StatusFlags.reveal = false
                        else {
                            val km = ctx.getSystemService(KeyguardManager::class.java)
                            if (km != null && km.isKeyguardSecure) statusRevealUnlock.launch(km.createConfirmDeviceCredentialIntent("Show hidden statuses", "Verify to reveal"))
                            else StatusFlags.reveal = true
                        }
                    },
                    onToggleChatReveal = {
                        if (ChatFlags.reveal) ChatFlags.reveal = false
                        else {
                            val km = ctx.getSystemService(KeyguardManager::class.java)
                            if (km != null && km.isKeyguardSecure) revealUnlock.launch(km.createConfirmDeviceCredentialIntent("Show hidden chats", "Verify to reveal"))
                            else ChatFlags.reveal = true
                        }
                    },
                    onDelete = { jid ->
                        DeletedMsgs.clearChat(ctx, jid)
                        messages = messages.filterNot { it.chat == jid }
                        chats = chats.filterNot { it.jid == jid }
                        scope.launch {
                            GatewayClient.deleteChat(jid)
                            messages = GatewayClient.getMessages()
                            chats = GatewayClient.getChats()
                        }
                    },
                    clearedUnread = clearedUnread,
                    onOpen = { jid ->
                        if (ChatFlags.locked[jid] == true) {
                            val km = ctx.getSystemService(KeyguardManager::class.java)
                            if (km != null && km.isKeyguardSecure) {
                                pendingLockOpen = jid
                                unlockLauncher.launch(km.createConfirmDeviceCredentialIntent("Unlock chat", "Verify to open this chat"))
                            } else openChat = jid
                        } else openChat = jid
                    })
                    }
                }
            }
            }
        }
        }
            // Floating rounded glass Home/Status navigation — overlaid so the list scrolls behind it.
            if (isSessionActive && openChat == null && screen == "chats") {
                val selC = MaterialTheme.colorScheme.primary; val dimC = MaterialTheme.colorScheme.onSurfaceVariant
                StyledSurface(shape = uiShapeFor(30), color = MaterialTheme.colorScheme.surface.copy(alpha = ayxGlassAlpha(0.92f, BlurElement.NAVIGATION)),
                    tonalElevation = 0.dp, shadowElevation = 14.dp, border = androidx.compose.foundation.BorderStroke(1.dp, MaterialTheme.colorScheme.onSurface.copy(alpha = 0.08f)),
                    modifier = Modifier.align(Alignment.BottomCenter).navigationBarsPadding().padding(bottom = 12.dp)) {
                    Row(Modifier.padding(horizontal = 6.dp).height(60.dp), verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.width(104.dp).fillMaxHeight().clip(uiShapeFor(24)).clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) { chatsPage = 0 }, horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
                            AyxIcon(Icons.Filled.Home, "Home", tint = if (chatsPage == 0) selC else dimC, modifier = Modifier.size(22.dp))
                            Spacer(Modifier.height(2.dp)); Text("Home", color = if (chatsPage == 0) selC else dimC, style = MaterialTheme.typography.labelSmall, fontWeight = if (chatsPage == 0) FontWeight.SemiBold else FontWeight.Normal)
                        }
                        Column(Modifier.width(104.dp).fillMaxHeight().clip(uiShapeFor(24)).clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) { chatsPage = 1 }, horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
                            AyxIcon(Icons.Filled.DonutLarge, "Status", tint = if (chatsPage == 1) selC else dimC, modifier = Modifier.size(22.dp))
                            Spacer(Modifier.height(2.dp)); Text("Status", color = if (chatsPage == 1) selC else dimC, style = MaterialTheme.typography.labelSmall, fontWeight = if (chatsPage == 1) FontWeight.SemiBold else FontWeight.Normal)
                        }
                    }
                }
            }
            toast?.let {
                Surface(color = MaterialTheme.colorScheme.inverseSurface, shape = uiShapeFor(8),
                    modifier = Modifier.align(Alignment.BottomCenter).padding(bottom = 90.dp)) {
                    Text(it, Modifier.padding(12.dp, 8.dp), color = MaterialTheme.colorScheme.inverseOnSurface)
                }
            }
            if (showSetName && openChat != null) {
                val jidForName = openChat!!
                // Groups use GroupNameStore (full-JID key): SetName matches
                // by digit number, which could alias a group to a person.
                val isGroupName = jidForName.endsWith("@g.us")
                val saved = if (isGroupName) GroupNameStore.nameFor(jidForName) ?: "" else SetName.get(jidForName) ?: ""
                var nameInput by remember(jidForName) { mutableStateOf(saved) }
                AlertDialog(
                    onDismissRequest = { showSetName = false },
                    containerColor = dialogBg().copy(alpha = ayxDialogAlpha()),
                    shape = uiShapeFor(24),
                    icon = { AyxIcon(Icons.Filled.Edit, null, tint = AYX_GREEN) },
                    title = { Text("Set name") },
                    text = {
                        Column {
                            Text("Shows only in AyX (chats, status, groups). Real WhatsApp contact name stays unchanged.",
                                style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Spacer(Modifier.height(12.dp))
                            OutlinedTextField(nameInput, { nameInput = it }, singleLine = true,
                                placeholder = { Text("Custom name") }, shape = uiShapeFor(14),
                                trailingIcon = { if (nameInput.isNotEmpty()) IconButton(onClick = { nameInput = "" }) { AyxIcon(Icons.Filled.Clear, "clear") } },
                                modifier = Modifier.fillMaxWidth())
                        }
                    },
                    confirmButton = { TextButton(onClick = { if (isGroupName) GroupNameStore.setAlias(jidForName, nameInput) else SetName.set(jidForName, nameInput); showSetName = false; notify("name saved") }, enabled = nameInput.isNotBlank() && nameInput != saved) { Text("Save", color = AYX_GREEN) } },
                    dismissButton = {
                        Row {
                            if (saved.isNotEmpty()) TextButton(onClick = { if (isGroupName) GroupNameStore.clearAlias(jidForName) else SetName.clear(jidForName); showSetName = false; notify("name removed") }) { Text("Remove", color = AYX_RED) }
                            TextButton(onClick = { showSetName = false }) { Text("Cancel") }
                        }
                    }
                )
            }
            forwardMsg?.let { fm ->
                ForwardPicker(
                    messages = messages,
                    dpCache = dpCache,
                    onDismiss = { forwardMsg = null },
                    onForward = { targets ->
                        val mid = fm.id
                        forwardMsg = null
                        if (mid != null && targets.isNotEmpty()) {
                            notify("forwarding…")
                            scope.launch {
                                runCatching { GatewayClient.forward(mid, targets) }
                                    .onSuccess { r ->
                                        notify(if (r.optBoolean("ok", false)) "forwarded to ${r.optInt("sent", targets.size)}" else "forward failed: " + r.optString("error", ""))
                                        messages = GatewayClient.getMessages()
                                    }
                                    .onFailure { notify("forward error: ${it.message}") }
                            }
                        }
                    }
                )
            }
            // V1: forward a status (from the viewer's 3-dot menu) to any chats.
            forwardStatusId?.let { sid ->
                ForwardPicker(
                    messages = messages,
                    dpCache = dpCache,
                    onDismiss = { forwardStatusId = null },
                    onForward = { targets ->
                        forwardStatusId = null
                        if (targets.isNotEmpty()) {
                            notify("forwarding…")
                            scope.launch {
                                runCatching { GatewayClient.forward(sid, targets) }
                                    .onSuccess { r ->
                                        notify(if (r.optBoolean("ok", false)) "forwarded to ${r.optInt("sent", targets.size)}" else "forward failed: " + r.optString("error", ""))
                                        messages = GatewayClient.getMessages()
                                    }
                                    .onFailure { notify("forward error: ${it.message}") }
                            }
                        }
                    },
                    title = "Forward status to",
                    action = "Forward"
                )
            }
        }
    }
}

// ===== In-app forward picker: search + multi-select recent chats, then Forward =====
@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun ForwardPicker(messages: List<GatewayClient.Msg>, dpCache: MutableMap<String, ImageBitmap?>, onDismiss: () -> Unit, onForward: (List<String>) -> Unit, title: String = "Forward to", action: String = "Forward to") {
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
                    Text(title, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                    Spacer(Modifier.weight(1f))
                    IconButton(onClick = onDismiss) { AyxIcon(Icons.Filled.Close, "close") }
                }
                Spacer(Modifier.height(10.dp))
                if (TextAnimSettings.enabled.value) {
                    AnimatedOutlinedField(query, { query = it }, placeholderText = "Search chats", singleLine = true,
                        shape = uiShapeFor(24), leadingIcon = { AyxIcon(Icons.Filled.Search, null) }, modifier = Modifier.fillMaxWidth())
                } else {
                    OutlinedTextField(query, { query = it }, placeholder = { Text("Search chats") }, singleLine = true,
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
                    Text(if (selected.isEmpty()) "Select chats" else "$action ${selected.size}")
                }
            }
        }
    }
}

// resolve a chat's display title from its message log
private fun chatTitleOf(messages: List<GatewayClient.Msg>, jid: String): String {
    val msgs = messages.filter { it.chat == jid }
    return if (msgs.isNotEmpty()) chatTitle(msgs) else (ContactStore.nameFor(jid) ?: jid.substringBefore("@"))
}

@Composable
private fun AyxDockFab(
    onClick: () -> Unit,
    contentDescription: String,
    size: androidx.compose.ui.unit.Dp = 56.dp,
    accentTint: Boolean = false,
    pressedScale: Float = 0.91f,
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
    val rimBrush = Brush.linearGradient(
        if (dark) listOf(
            (if (accentTint) AYX_GREEN else Color.White).copy(alpha = if (accentTint) 0.58f else 0.34f),
            Color.White.copy(alpha = 0.08f),
        ) else listOf(
            Color.White.copy(alpha = 0.90f),
            (if (accentTint) AYX_GREEN else scheme.outline).copy(alpha = 0.26f),
        )
    )
    val sheenBrush = Brush.linearGradient(
        listOf(
            Color.White.copy(alpha = if (dark) 0.14f else 0.30f),
            Color.Transparent,
            Color.Black.copy(alpha = if (dark) 0.14f else 0.04f),
        )
    )
    val iconTint = if (accentTint && dark) Color(0xFF4ADE80)
        else if (accentTint) Color(0xFF128C7E)
        else if (dark) Color.White.copy(alpha = 0.96f)
        else scheme.onSurface
    Box(
        modifier = Modifier
            .ayxPress(src, pressedScale)
            .size(size)
            .shadow(if (size >= 52.dp) 12.dp else 8.dp, CircleShape, clip = false)
            .clip(CircleShape)
            .background(baseFill)
            .background(sheenBrush)
            .border(1.dp, rimBrush, CircleShape)
            .clickable(interactionSource = src, indication = null, onClickLabel = contentDescription, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        CompositionLocalProvider(LocalContentColor provides iconTint) {
            content()
        }
    }
}

@Composable
internal fun Avatar(jid: String, name: String, cache: MutableMap<String, ImageBitmap?>, size: androidx.compose.ui.unit.Dp, shape: Shape = CircleShape, retry: Boolean = false) {
    if (jid == AyxSync.AYX_ADMIN_SENDER) {
        val navCtx = LocalContext.current
        val adminBmp = remember(navCtx) { AyxSync.adminAvatarImageBitmap(navCtx) }
        Box(Modifier.size(size).clip(shape).background(Color.Black), contentAlignment = Alignment.Center) {
            if (adminBmp != null) {
                Image(adminBmp, "AyX", Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
            } else {
                Image(painterResource(R.drawable.ayx_updates_avatar), "AyX", Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
            }
        }
        return
    }
    // Normalize: strip device suffix (e.g. "123:45@s.whatsapp.net" -> "123@s.whatsapp.net")
    // which the gateway's /dp endpoint may not handle.
    val normJid = jid.substringBefore(":").let { base ->
        val atIdx = jid.indexOf("@")
        if (atIdx > 0 && jid.contains(":")) base + jid.substring(atIdx) else jid
    }
    LaunchedEffect(normJid) {
        // v216: Don't permanently cache failed loads — if DP fetch failed (rate limit,
        // network), retry on next composition instead of showing initial forever.
        // Only cache successful decodes; null means "not yet loaded".
        // v217: Semaphore limits concurrent DP fetches to 3 — prevents WhatsApp rate-limiting
        // when many DPs are requested at once (e.g. scrolling lists).
        if (cache[normJid] == null) {
            // v220: Small stagger to avoid hammering WhatsApp (no semaphore — was blocking scroll)
            delay((0..500).random().toLong())
            var b = GatewayClient.dpBytes(normJid)
                ?: jid.takeIf { it != normJid }?.let { GatewayClient.dpBytes(it) }
            // v311: own picture (header / profile) — the gateway may not be open yet when
            // this first runs; keep asking a few times instead of showing the letter forever.
            if (b == null && retry) {
                for (wait in longArrayOf(2000, 4000, 8000, 15000)) {
                    delay(wait)
                    b = GatewayClient.dpBytes(normJid)
                    if (b != null) break
                }
            }
            // v180: the decode used to run on Main (LaunchedEffect resumes
            // on Main after the IO await), so a fast fling queued a
            // full-size decode per newly visible row on the UI thread and
            // the scroll stalled in bursts. Decode on Default instead;
            // the cache write below still happens on Main. No downscale:
            // rows share this cache at different display sizes, so a
            // 50dp-baked bitmap could blur larger uses.
            val decoded = b?.let { bytes -> withContext(Dispatchers.Default) { BitmapFactory.decodeByteArray(bytes, 0, bytes.size)?.asImageBitmap() } }
            if (decoded != null) cache[normJid] = decoded
            // v216: if decoded is null, leave cache empty so next composition retries
        }
        // Own DP (retry=true): refresh from gateway in background so changes made on
        // original WhatsApp show up in WhatsAyX instead of staying stale for 7 days.
        if (retry) {
            val freshBytes = GatewayClient.dpBytes(normJid, fresh = true)
            if (freshBytes != null) {
                val decoded = withContext(Dispatchers.Default) { BitmapFactory.decodeByteArray(freshBytes, 0, freshBytes.size)?.asImageBitmap() }
                if (decoded != null) cache[normJid] = decoded
            }
        }
    }
    val dp = cache[normJid]
    Box(Modifier.size(size).clip(shape).background(if (dp != null) MaterialTheme.colorScheme.primaryContainer else Color.Black), contentAlignment = Alignment.Center) {
        if (dp != null) Image(dp, "dp", Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
        else Image(painterResource(R.drawable.ic_default_dp), "no dp", Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
    }
}

// full-screen profile-photo preview with a download button (opened by tapping a chat avatar)
@Composable
private fun ProfilePhotoViewer(jid: String, name: String, onDownload: () -> Unit, onClose: () -> Unit) {
    var full by remember(jid) { mutableStateOf<ImageBitmap?>(null) }
    var loading by remember(jid) { mutableStateOf(true) }
    LaunchedEffect(jid) {
        loading = true
        val bytes = GatewayClient.dpBytes(jid)
        full = bytes?.let { runCatching { BitmapFactory.decodeByteArray(it, 0, it.size)?.asImageBitmap() }.getOrNull() }
        loading = false
    }
    Dialog(onDismissRequest = onClose, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Box(Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.96f))) {
            // v144: tapping the photo no longer closes the viewer — close
            // is Back / the top-bar arrow. The photo is pinch-zoomable.
            val zoom = remember(jid) { ViewerZoom() }
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                when {
                    full != null -> Image(full!!, "profile photo", Modifier.fillMaxWidth().aspectRatio(1f).viewerGestures(zoom, doubleTap = true), contentScale = ContentScale.Fit)
                    loading -> CircularProgressIndicator(color = Color.White)
                    else -> Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        AyxIcon(Icons.Filled.Person, null, tint = Color.White.copy(alpha = 0.6f), modifier = Modifier.size(72.dp))
                        Spacer(Modifier.height(10.dp)); Text("No profile photo", color = Color.White.copy(alpha = 0.7f))
                    }
                }
            }
            // top bar: name + close
            Row(Modifier.fillMaxWidth().statusBarsPadding().padding(horizontal = 8.dp, vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = onClose) { AyxIcon(Icons.AutoMirrored.Filled.ArrowBack, "close", tint = Color.White) }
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

// Discoverable "show hidden" row — so hidden chats/statuses can always be brought back.
@Composable
private fun HiddenReveal(label: String, revealed: Boolean, onClick: () -> Unit) {
    Row(Modifier.fillMaxWidth().clickable { onClick() }.padding(horizontal = 16.dp, vertical = 12.dp), verticalAlignment = Alignment.CenterVertically) {
        AyxIcon(if (revealed) Icons.Filled.VisibilityOff else Icons.Filled.Visibility, null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(20.dp))
        Spacer(Modifier.width(14.dp))
        Text(label, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.primary)
    }
    HorizontalDivider()
}

// One chat-list row: message-derived chats carry their messages (title +
// preview come from them); gateway-only chats (no messages yet) carry
// just their ChatInfo. Neither source may drop a chat the other knows.
private data class ChatRow(val jid: String, val msgs: List<GatewayClient.Msg>, val info: GatewayClient.ChatInfo?) {
    val lastTs: Long get() = maxOf(msgs.maxOfOrNull { it.ts } ?: 0L, info?.lastTs ?: 0L)
    val lastMsg: GatewayClient.Msg? get() = msgs.maxByOrNull { it.ts }
    val isGroup: Boolean get() = jid.endsWith("@g.us")
}

// Title for a row: with messages, the existing rules (group subject, never
// sender name); without messages, the gateway's chat name / contact name.
private fun chatTitleOfRow(row: ChatRow): String {
    if (row.msgs.isNotEmpty()) return chatTitle(row.msgs, row.info?.name, row.info?.chatName)
    val jid = row.jid
    if (row.isGroup) {
        GroupNameStore.nameFor(jid)?.let { if (it.isNotBlank()) return it }
        if (!row.info?.chatName.isNullOrBlank()) return row.info!!.chatName
        if (!row.info?.name.isNullOrBlank()) return row.info!!.name
        return "Group"
    }
    ContactStore.nameFor(jid)?.let { if (it.isNotBlank()) return it }
    if (isUsableWaName(row.info?.name)) return row.info!!.name.trim()
    return when {
        jid.endsWith("@lid") -> "Unknown contact"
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
private object HomeCascadeKey { val key: Long = System.nanoTime(); val at: Long = System.currentTimeMillis() }

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun ChatList(messages: List<GatewayClient.Msg>, chats: List<GatewayClient.ChatInfo> = emptyList(), dpCache: MutableMap<String, ImageBitmap?>, query: String, contentPad: androidx.compose.foundation.layout.PaddingValues, ayxSnippet: String, onToggleReveal: () -> Unit, onDelete: (String) -> Unit, onOpen: (String) -> Unit, listState: LazyListState, clearedUnread: Map<String, Long> = emptyMap(), listPresence: Map<String, GatewayClient.Presence> = emptyMap()) {
    // MERGED chat list (BUG FIX: rows used to come ONLY from messages, so
    // chats with no recent messages never appeared — fewer chats than the
    // original WhatsApp). Union of message-derived chats + gateway /chats.
    val rows = remember(messages, chats) {
        val byJid = LinkedHashMap<String, ChatRow>()
        for ((jid, msgs) in messages.groupBy { it.chat }) {
            if (jid == "status@broadcast") continue
            byJid[jid] = ChatRow(jid, msgs, null)
        }
        for (info in chats) {
            if (info.jid == "status@broadcast") continue
            val cur = byJid[info.jid]
            byJid[info.jid] = if (cur == null) ChatRow(info.jid, emptyList(), info) else cur.copy(info = info)
        }
        byJid.values.toList()
    }
    val allKeys = rows.map { it.jid }.toSet()
    val hiddenCount = allKeys.count { ChatFlags.hidden[it] == true }
    val groups = rows
        .filter { ChatFlags.reveal || ChatFlags.hidden[it.jid] != true }
        .filter { query.isBlank() || chatTitleOfRow(it).contains(query, true) || it.jid.contains(query) }
        .sortedByDescending { it.lastTs }
    // v265: NO entrance stagger on the home list. The index*35ms cascade
    // (v178) left rows invisible for up to 350ms + 250ms fade while the
    // user scrolled on open — the list read as locked/stuck on down/up
    // scroll. The key stays PROCESS-STABLE (same key -> seen-set), so
    // poll refreshes and scroll-back never re-animate; rows just render
    // instantly now, and genuinely new chats still get the delay-free
    // first-appearance fade (graphicsLayer-only, layout never moves).
    val homeMountKey = HomeCascadeKey.key
    // Fetch Baileys group subjects for groups that have none yet. Re-runs
    // when the poll brings new messages (messages.size in the key), but
    // getGroupName throttles to 1 attempt / 60s per group.
    val homeScope = rememberCoroutineScope()
    LaunchedEffect(groups.map { it.jid }, messages.size) {
        for (e in groups) {
            val jid = e.jid
            if (jid.endsWith("@g.us") && e.msgs.none { !it.chatName.isNullOrBlank() } && GroupNameStore.nameFor(jid) == null) {
                homeScope.launch { runCatching { GatewayClient.getGroupName(jid) } }
            }
        }
    }
    // long-press a chat → blur the list behind + a floating action sheet (iOS/WhatsApp style)
    var menuChat by remember { mutableStateOf<String?>(null) }
    var mutePick by remember { mutableStateOf<String?>(null) }
    val blurDp by animateDpAsState(if (menuChat != null || mutePick != null) 18.dp else 0.dp, label = "homeblur")

    // v268: blur ONLY when actually blurring (long-press menu open).
    // An unconditional .blur(0.dp) still routes the scrolling list
    // through the blur render path on every remount — cheap insurance
    // against the remount scroll stutter/lock after Settings/Profile back.
    LazyColumn(state = listState, modifier = Modifier.fillMaxSize().then(if (blurDp > 0.dp) Modifier.blur(blurDp) else Modifier), contentPadding = contentPad) {
        // v296: show "No chats yet" ONLY after the first chats fetch has
        // completed (ayxChatsFirstLoadDone). During restore / first load
        // groups is empty because nothing has loaded yet — the empty text
        // would flash over the loading state (screenshot 2: an account
        // WITH chats showing the empty screen). While loading this slot
        // stays blank; once chats load, the list shows them.
        if (groups.isEmpty() && hiddenCount == 0 && ayxChatsFirstLoadDone.value) {
            item {
                Box(Modifier.fillMaxWidth().padding(top = 48.dp), contentAlignment = Alignment.Center) {
                    Text("No chats yet.\nIncoming messages will appear here.", style = MaterialTheme.typography.bodyMedium)
                }
            }
        } else {
            itemsIndexed(groups, key = { _, e -> e.jid }) { itemIndex, entry ->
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
            Row(Modifier.fillMaxWidth().then(rowCard).combinedClickable(interactionSource = remember { MutableInteractionSource() }, indication = null, onClick = { onOpen(entry.jid) }, onLongClick = { menuChat = entry.jid }).padding(horizontal = 14.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically) {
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
                        // No-message chats have no time yet — show nothing,
                        // never a 1970 epoch date.
                        if (entry.lastTs > 0) Text(fmt(entry.lastTs), style = MaterialTheme.typography.labelSmall)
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
                    } else if ((clearedUnread[entry.jid] ?: 0L) >= entry.lastTs && entry.lastTs > 0) 0 else serverUnread
                    // No-message chats have an honestly empty preview —
                    // never a fake "[message]".
                    val preview = entry.lastMsg?.let { chatPreview(it, entry.isGroup) } ?: ""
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
            // // HIDDEN
        }
        }
    }

    menuChat?.let { jid ->
        val row = rows.find { it.jid == jid }
        val cname = row?.let { chatTitleOfRow(it) } ?: jid.substringBefore("@")
        val clast = row?.lastMsg
        val cprev = clast?.let { chatPreview(it, jid.endsWith("@g.us")) } ?: ""
        ChatActionSheet(
            name = cname, jid = jid, preview = cprev, dpCache = dpCache,
            muted = ChatFlags.isMuted(jid),
            hidden = ChatFlags.hidden[jid] == true,
            locked = ChatFlags.locked[jid] == true,
            onDismiss = { menuChat = null },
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

// Chat long-press action sheet (home screen) — mute (timed), hide, lock, delete
@Composable
private fun ChatActionSheet(name: String, jid: String, preview: String, dpCache: MutableMap<String, ImageBitmap?>,
    muted: Boolean, hidden: Boolean, locked: Boolean, onDismiss: () -> Unit,
    onMute: () -> Unit, onUnmute: () -> Unit, onHide: () -> Unit, onLock: () -> Unit, onDelete: () -> Unit) {
    val onSurf = MaterialTheme.colorScheme.onSurface
    // Full-screen blurred-backdrop menu: the chat itself floats above its action box.
    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Box(Modifier.fillMaxSize().clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) { onDismiss() }, contentAlignment = Alignment.Center) {
            Column(Modifier.fillMaxWidth().padding(horizontal = 18.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(12.dp)) {
                StyledSurface(shape = uiShapeFor(20), color = dialogBg().copy(alpha = 0.98f), shadowElevation = 10.dp,
                    border = androidx.compose.foundation.BorderStroke(1.dp, onSurf.copy(alpha = 0.08f)), modifier = Modifier.fillMaxWidth()) {
                    Row(Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                        Avatar(jid, name, dpCache, 48.dp)
                        Spacer(Modifier.width(12.dp))
                        Column(Modifier.weight(1f)) {
                            Text(name, style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            if (preview.isNotBlank()) Text(preview, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                    }
                }
                StyledSurface(shape = uiShapeFor(20), color = dialogBg().copy(alpha = 0.98f), shadowElevation = 12.dp,
                    border = androidx.compose.foundation.BorderStroke(1.dp, onSurf.copy(alpha = 0.08f)), modifier = Modifier.fillMaxWidth()) {
                    Column(Modifier.padding(vertical = 6.dp)) {
                        if (muted) ActionSheetItem(Icons.Filled.Notifications, "Unmute chat", AYX_GREEN, onUnmute)
                        else ActionSheetItem(Icons.Filled.NotificationsOff, "Mute chat", AYX_GREEN, onMute)
                        ActionSheetItem(if (hidden) Icons.Filled.Visibility else Icons.Filled.VisibilityOff, if (hidden) "Unhide chat" else "Hide chat", AYX_GREEN, onHide)
                        ActionSheetItem(if (locked) Icons.Filled.LockOpen else Icons.Filled.Lock, if (locked) "Unlock chat" else "Lock chat", AYX_GREEN, onLock)
                        HorizontalDivider(color = onSurf.copy(alpha = 0.08f))
                        ActionSheetItem(Icons.Filled.Delete, "Delete chat", AYX_RED, onDelete, destructive = true)
                    }
                }
            }
        }
    }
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
            tonalElevation = 6.dp, shadowElevation = 12.dp,
            modifier = Modifier.fillMaxWidth().border(1.dp, onSurf.copy(alpha = 0.10f), uiShapeFor(24))) {
            Column(Modifier.padding(vertical = 8.dp)) {
                Text("Mute for…", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.padding(horizontal = 18.dp, vertical = 10.dp))
                HorizontalDivider(color = onSurf.copy(alpha = 0.08f))
                opts.forEach { (label, ms) ->
                    Row(Modifier.fillMaxWidth().clickable { onPick(ms) }.padding(horizontal = 18.dp, vertical = 13.dp), verticalAlignment = Alignment.CenterVertically) {
                        AyxIcon(if (ms >= ChatFlags.MUTE_FOREVER) Icons.Filled.NotificationsOff else Icons.Filled.Schedule, null, tint = AYX_GREEN, modifier = Modifier.size(20.dp))
                        Spacer(Modifier.width(16.dp))
                        Text(label, style = MaterialTheme.typography.bodyLarge)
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
private fun groupChatRows(rows: List<GatewayClient.Msg>): List<List<GatewayClient.Msg>> {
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
private fun groupRowKey(g: List<GatewayClient.Msg>): String {
    val first = g.first()
    val base = first.id ?: "opt-${first.ts}-${first.text.hashCode()}"
    return if (g.size > 1) "grp-$base" else base
}

/** One staged item in the multi-select batch preview strip (composer). */
@Composable
private fun BatchThumb(uri: android.net.Uri, type: String) {
    val ctx = LocalContext.current
    val bmp = remember(uri) {
        runCatching {
            if (type == "image") {
                val o = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                ctx.contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, o) }
                var ss = 1
                while (o.outWidth / ss > 300 || o.outHeight / ss > 300) ss *= 2
                val o2 = BitmapFactory.Options().apply { inSampleSize = ss }
                ctx.contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, o2)?.asImageBitmap() }
            } else {
                val mmr = android.media.MediaMetadataRetriever()
                try { mmr.setDataSource(ctx, uri); mmr.getFrameAtTime(0)?.asImageBitmap() } finally { runCatching { mmr.release() } }
            }
        }.getOrNull()
    }
    Box(Modifier.size(56.dp).clip(uiShapeFor(10)).background(MaterialTheme.colorScheme.surfaceVariant), contentAlignment = Alignment.Center) {
        if (bmp != null) Image(bmp, null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
        else if (type != "video") AyxIcon(Icons.Filled.Image, null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
        if (type == "video") AyxIcon(Icons.Filled.PlayArrow, "video", tint = Color.White, modifier = Modifier.size(22.dp).background(Color.Black.copy(alpha = 0.5f), CircleShape))
    }
}

// v203: per-chat reading position — open-at-last-seen instead of always
// jumping to the bottom. Stored as "msgId|ts" in the ayx_chatpos prefs,
// keyed by chat JID. Written on chat leave, read on chat open.
// Read-marking / unread-count logic is untouched.
private fun saveChatPos(ctx: Context, chat: String, msgId: String?, ts: Long) {
    ctx.getSharedPreferences("ayx_chatpos", Context.MODE_PRIVATE).edit()
        .putString(chat, "${msgId.orEmpty()}|$ts").apply()
}
private fun loadChatPos(ctx: Context, chat: String): Pair<String, Long>? {
    val s = ctx.getSharedPreferences("ayx_chatpos", Context.MODE_PRIVATE).getString(chat, null) ?: return null
    val i = s.lastIndexOf('|')
    if (i < 0) return null
    return s.substring(0, i) to (s.substring(i + 1).toLongOrNull() ?: 0L)
}

/** U2: actions ChatDetail hands up so the glass header can drive selection mode. */
private data class SelActions(val selectAll: () -> Unit, val deleteSelected: () -> Unit)

// Animated 3-dot typing bubble — shown above the composer (left side) while the other side is composing.
@Composable
private fun TypingDotsBubble() {
    val transition = rememberInfiniteTransition(label = "typingDots")
    Row(
        Modifier.padding(top = 2.dp, bottom = 2.dp)
            .clip(RoundedCornerShape(18.dp))
            .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.92f))
            .padding(horizontal = 13.dp, vertical = 10.dp),
        horizontalArrangement = Arrangement.spacedBy(5.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        repeat(3) { i ->
            val phase by transition.animateFloat(
                initialValue = 0f, targetValue = 1f,
                animationSpec = infiniteRepeatable(
                    animation = tween(520, delayMillis = i * 150, easing = FastOutSlowInEasing),
                    repeatMode = RepeatMode.Reverse
                ), label = "typingDot$i"
            )
            val dotScale = 0.78f + 0.28f * phase
            val dotOffsetY = (-3f * phase).dp
            val dotAlpha = 0.38f + 0.62f * phase
            Box(
                Modifier.offset(y = dotOffsetY)
                    .size(7.dp)
                    .graphicsLayer(scaleX = dotScale, scaleY = dotScale)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = dotAlpha))
            )
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun ChatDetail(
    chat: String,
    messages: List<GatewayClient.Msg>,
    optimistic: List<OptMsg>,
    uploading: List<UploadingMedia> = emptyList(),
    canSend: Boolean,
    onSend: (String) -> Unit,
    onMedia: (GatewayClient.Msg) -> Unit,
    onShare: (GatewayClient.Msg) -> Unit,
    onDownload: (GatewayClient.Msg) -> Unit,
    onReact: (GatewayClient.Msg, String) -> Unit,
    onDeleteMsg: (GatewayClient.Msg, Boolean) -> Unit,
    onAttach: () -> Unit,
    onPickChatPhoto: () -> Unit,
    onPickChatVideo: () -> Unit,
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
) {
    val clipboard = LocalClipboardManager.current
    val ctx = LocalContext.current
    // v290 (Feature 2): status-reply preview lookup — a quoted message id
    // that matches a status id means the reply is to that status. Rebuilt
    // only when the status list changes.
    val statusById = remember(statuses) { statuses.mapNotNull { s -> s.id?.let { it to s } }.toMap() }
    // Keyed by chat: each chat gets its own composer state. An unkeyed
    // remember let one chat's typed text ghost into another chat during
    // the screen-switch transition ("garbled leftover text").
    var input by remember(chat) { mutableStateOf("") }
    // Text Animation: bridge between the composer field and the send button (burst target + trigger).
    val textAnimBus = remember { TextAnimBus() }
    var attachMenu by remember { mutableStateOf(false) }
    var replyTo by remember { mutableStateOf<GatewayClient.Msg?>(null) }
    var reactMsg by remember { mutableStateOf<GatewayClient.Msg?>(null) }
    // iOS-style selection: window bounds of the long-pressed bubble, captured
    // at press time so the action sheet can float its copy at the message's
    // own position (see MessageActionSheet).
    var reactAnchor by remember { mutableStateOf<androidx.compose.ui.geometry.Rect?>(null) }
    var editMsg by remember { mutableStateOf<GatewayClient.Msg?>(null) }
    var infoMsg by remember { mutableStateOf<GatewayClient.Msg?>(null) }
    // multi-select state: long-press → "Select" enters a mode where tapping bubbles toggles them.
    // U2: selMode/selIds are hoisted (parent params) so the glass header renders selection mode.
    // blur the chat behind the long-press action sheet (iOS-style selection;
    // part of that effect, so it only applies while the setting is on)
    val menuBlur by animateDpAsState(if (IosSelectionSettings.enabled.value && reactMsg != null) 18.dp else 0.dp, label = "msgblur")
    // message translation (double-tap). Ask the target language once, then translate directly.
    val transScope = rememberCoroutineScope()
    var askTransFor by remember { mutableStateOf<GatewayClient.Msg?>(null) }
    fun runTranslate(m: GatewayClient.Msg) {
        val id = m.id ?: return
        if (m.text.isBlank()) return
        transScope.launch {
            val romanize = TranslateStore.lang.contains("roman", true)
            val t = GatewayClient.translate(m.text, TranslateStore.lang, romanize)
            if (t != null) TranslateStore.cache[id] = t
            else Toast.makeText(ctx, "Translate failed — check your Groq key", Toast.LENGTH_SHORT).show()
        }
    }
    fun onTranslateMsg(m: GatewayClient.Msg) {
        val id = m.id ?: return
        if (TranslateStore.mode == "off" || m.text.isBlank()) return
        if (TranslateStore.cache.containsKey(id)) { TranslateStore.cache.remove(id); return }   // toggle off
        if (!TranslateStore.configured) { askTransFor = m; return }                               // ask once
        runTranslate(m)
    }
    askTransFor?.let { m ->
        TranslateLangDialog(onDismiss = { askTransFor = null }, onPick = { lang ->
            TranslateStore.chooseLang(lang); askTransFor = null; runTranslate(m)
        })
    }
    // Per-chat paged history (BUG FIX: rows used to come ONLY from the
    // global 200-message poll feed — scrolling up hit a hard end and
    // "stopped" because older messages were never loaded. The open chat
    // now pages its own history from the gateway, 200 at a time).
    var pagedMsgs by remember(chat) { mutableStateOf<List<GatewayClient.Msg>>(emptyList()) }
    var deletedIds by remember(chat) { mutableStateOf<Set<String>>(emptySet()) }
    val doDeleteMsg: (GatewayClient.Msg, Boolean) -> Unit = { m, everyone ->
        DeletedMsgs.remove(ctx, m.chat, m.id, m.ts, m.text)
        m.id?.let { deletedIds = deletedIds + it }
        pagedMsgs = pagedMsgs.filterNot { x ->
            if (m.id != null) x.id == m.id
            else (x.chat == m.chat && x.text == m.text && kotlin.math.abs(x.ts - m.ts) < 6000L)
        }
        onDeleteMsg(m, everyone)
    }
    reactMsg?.let { rm ->
        MessageActionSheet(
            m = rm,
            anchor = reactAnchor,
            previewCache = previewCache,
            onDismiss = { reactMsg = null },
            onReact = { e -> onReact(rm, e); reactMsg = null },
            onEdit = { editMsg = rm; reactMsg = null },
            onInfo = { infoMsg = rm; reactMsg = null },
            onReply = { replyTo = rm; reactMsg = null },
            onForward = { onForward(rm); reactMsg = null },
            onCopy = { clipboard.setText(AnnotatedString(rm.text)); reactMsg = null },
            onSelect = { onSelModeChange(true); rm.id?.let { if (it !in selIds) selIds.add(it) }; reactMsg = null },
            onDeleteEveryone = { doDeleteMsg(rm, true); reactMsg = null },
            onDeleteMe = { doDeleteMsg(rm, false); reactMsg = null },
        )
    }
    editMsg?.let { em -> EditMessageDialog(em, onDismiss = { editMsg = null }, onSave = { txt -> onEditMsg(em, txt); editMsg = null }) }
    infoMsg?.let { im -> MessageInfoDialog(im) { infoMsg = null } }
    var hasMoreHistory by remember(chat) { mutableStateOf(true) }
    var loadingOlder by remember(chat) { mutableStateOf(false) }
    // v203: gates the open-at-last-seen scroll — it must resolve against the
    // full initial window, not the poll-only rows of the first composition.
    var initialPageDone by remember(chat) { mutableStateOf(false) }
    // Initial page: newest 200 of THIS chat. If the gateway has nothing
    // (offline / old build), the global poll feed still shows what it has.
    LaunchedEffect(chat) {
        val fresh = GatewayClient.getChatMessages(chat, limit = 200)
        if (fresh.isNotEmpty()) { pagedMsgs = fresh.filterNot { it.id != null && it.id in deletedIds }; hasMoreHistory = fresh.size >= 200 }
        initialPageDone = true
    }
    // Merge paged history + live poll messages for this chat (new arrivals
    // while the chat is open), deduped by Baileys id — never shown twice.
    val serverMsgs = remember(pagedMsgs, messages, deletedIds) {
        val byId = LinkedHashMap<String, GatewayClient.Msg>()
        val noId = mutableListOf<GatewayClient.Msg>()
        for (m in pagedMsgs + messages) {
            val id = m.id
            if (id != null) {
                if (id !in deletedIds) byId[id] = m
            } else noId.add(m)
        }
        (byId.values + noId).sortedByDescending { it.ts }
    }
    // newest first (reverseLayout shows newest at bottom, opens there, no jump)
    // 1:1 optimistic-vs-echo dedupe (DISPLAY guard): an optimistic bubble
    // is dropped when a server fromMe message with the same text and a
    // timestamp in [opt-8s, opt+2min] exists — each echo covers exactly
    // ONE optimistic, so sending the same text twice keeps both bubbles.
    // Without this, a late echo (or a flushed queued send) showed the
    // same text twice, stacked/overlapping with the optimistic bubble.
    val keptDeleted = remember(chat, serverMsgs, deletedIds) {
        val liveIds = serverMsgs.mapNotNull { it.id }.toSet()
        DeletedMsgs.getForChat(ctx, chat)
            .filter { it.id !in liveIds && it.id !in deletedIds }
    }
    val rows = remember(serverMsgs, optimistic, keptDeleted) {
        val echoes = serverMsgs.filter { it.fromMe }.toMutableList()
        val liveOptimistic = optimistic.filterNot { opt ->
            val idx = echoes.indexOfFirst { e ->
                e.text == opt.text && e.ts >= opt.ts - 8000 && e.ts <= opt.ts + 120_000
            }
            if (idx >= 0) { echoes.removeAt(idx); true } else false
        }
        (serverMsgs + keptDeleted + liveOptimistic.map { GatewayClient.Msg(chat, "", true, it.text, it.ts, quotedText = it.quotedText) }).sortedByDescending { it.ts }
    }
    // Display grouping: batch media collapses into ONE album group (see
    // groupChatRows). Search / quote-jump still index into `rows` —
    // jumpToRow translates a row index into the display-group index.
    val displayGroups = remember(rows) { groupChatRows(rows) }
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
    // No auto-scroll-to-bottom anywhere: a new message arriving while the
    // user is scrolled up reading history must not hijack their scroll.
    LaunchedEffect(listState, chat) {
        snapshotFlow { listState.layoutInfo.visibleItemsInfo.lastOrNull()?.index ?: 0 }
            .collect { lastVisible ->
                if (!hasMoreHistory || loadingOlder || rows.isEmpty()) return@collect
                if (lastVisible >= rows.size - 5) {
                    loadingOlder = true
                    val before = rows.minOf { it.ts }   // oldest currently shown
                    val older = GatewayClient.getChatMessages(chat, before = before, limit = 200)
                    val fresh = older.filter { o -> o.id == null || pagedMsgs.none { it.id == o.id } }
                    if (fresh.isNotEmpty()) pagedMsgs = (pagedMsgs + fresh).sortedByDescending { it.ts }
                    if (older.size < 200) hasMoreHistory = false
                    loadingOlder = false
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
    // clear the floating header: status bar + header card height, so the top message is never hidden
    val topClear = WindowInsets.statusBars.asPaddingValues().calculateTopPadding() + 78.dp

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
        jumpScope.launch { listState.animateScrollToItem(0) }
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
        target.id?.let { highlightId = it }
        // Scroll to the DISPLAY item (album group or single) holding the target.
        val dIdx = displayGroups.indexOfFirst { g -> g.any { it.id != null && it.id == target.id } }
        jumpScope.launch { listState.animateScrollToItem(1 + uploading.size + (if (dIdx >= 0) dIdx else rowIdx)) }
    }
    fun jumpToMsgId(id: String) {
        val idx = rows.indexOfFirst { it.id == id }
        if (idx >= 0) jumpToRow(idx) else pendingJumpId = id
    }
    fun onQuoteTap(m: GatewayClient.Msg) {
        val qid = m.quotedId
        if (!qid.isNullOrBlank()) { jumpToMsgId(qid); return }
        // Messages received before the gateway sent quoted ids: fall back to
        // the nearest OLDER message whose text matches the quote preview.
        val qt = m.quotedText
        val cand = if (!qt.isNullOrBlank())
            rows.filter { it.id != null && it.id != m.id && it.text == qt && it.ts <= m.ts }.maxByOrNull { it.ts }
                ?: rows.firstOrNull { it.id != null && it.id != m.id && it.text == qt }
        else null
        if (cand?.id != null) jumpToRow(rows.indexOfFirst { it.id == cand.id })
        else Toast.makeText(ctx, "Original message not available", Toast.LENGTH_SHORT).show()
    }
    // Quote-jump target not loaded yet: page older history in (same fetch the
    // scroll-pagination uses) until it appears — or history runs out → toast.
    LaunchedEffect(pendingJumpId, rows, hasMoreHistory) {
        val target = pendingJumpId ?: return@LaunchedEffect
        val idx = rows.indexOfFirst { it.id == target }
        if (idx >= 0) { jumpToRow(idx); pendingJumpId = null; return@LaunchedEffect }
        if (!hasMoreHistory) {
            Toast.makeText(ctx, "Original message not available", Toast.LENGTH_SHORT).show()
            pendingJumpId = null
            return@LaunchedEffect
        }
        if (!loadingOlder) {
            loadingOlder = true
            val before = rows.minOfOrNull { it.ts } ?: 0
            val older = GatewayClient.getChatMessages(chat, before = before, limit = 200)
            val fresh = older.filter { o -> o.id == null || pagedMsgs.none { it.id == o.id } }
            if (fresh.isNotEmpty()) pagedMsgs = (pagedMsgs + fresh).sortedByDescending { it.ts }
            if (older.size < 200 || fresh.isEmpty()) hasMoreHistory = false
            loadingOlder = false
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
            val romanize = TranslateStore.lang.contains("roman", true)
            rows.filter { !it.fromMe && it.id != null && it.text.isNotBlank() && !TranslateStore.cache.containsKey(it.id) }
                .take(30).forEach { m ->
                    val t = GatewayClient.translate(m.text, TranslateStore.lang, romanize)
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
        val (savedId, savedTs) = loadChatPos(ctx, chat) ?: return@LaunchedEffect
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
        val itemIdx = 1 + uploading.size + dIdx
        val total = 1 + uploading.size + displayGroups.size
        if (itemIdx in 0 until total) listState.scrollToItem(itemIdx)
    }

    Box(Modifier.fillMaxSize()) {
      Box(Modifier.fillMaxSize().ayxTopBlur(topClear, AyxHeaderSettings.floating.value && AyxHeaderSettings.scrollBlur.value, AyxHeaderSettings.radiusDp()).blur(menuBlur)) {
        wallpaper?.let { Image(it, null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop) }
        // full-bleed column; only bottom (nav bar + keyboard) is inset, top stays under the floating header
        Column(Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.ime.union(WindowInsets.navigationBars))) {
        if (searchOpen) {
            // In-chat search bar: sits under the floating glass header (topClear),
            // WhatsApp style — query + match counter + older/newer navigation.
            Row(Modifier.fillMaxWidth().padding(top = topClear, start = 4.dp, end = 4.dp, bottom = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.weight(1f)) {
                    if (TextAnimSettings.enabled.value) {
                        AnimatedOutlinedField(searchQuery, { searchQuery = it }, placeholderText = "Search messages",
                            singleLine = true, shape = uiShapeFor(24),
                            containerColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.55f),
                            borderColor = Color.Transparent, focusedBorderColor = Color.Transparent,
                            leadingIcon = { AyxIcon(Icons.Filled.Search, null, tint = IOS_BLUE) },
                            modifier = Modifier.fillMaxWidth())
                    } else {
                        OutlinedTextField(searchQuery, { searchQuery = it }, placeholder = { Text("Search messages") },
                            leadingIcon = { AyxIcon(Icons.Filled.Search, null, tint = IOS_BLUE) }, singleLine = true, shape = uiShapeFor(24),
                            colors = OutlinedTextFieldDefaults.colors(focusedBorderColor = Color.Transparent, unfocusedBorderColor = Color.Transparent,
                                focusedContainerColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.55f), unfocusedContainerColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.55f)),
                            modifier = Modifier.fillMaxWidth())
                    }
                }
                if (searchQuery.isNotBlank()) {
                    Text(if (searchMatches.isEmpty()) "0/0" else "${searchPos + 1}/${searchMatches.size}",
                        style = MaterialTheme.typography.labelMedium, modifier = Modifier.padding(horizontal = 6.dp))
                    IconButton(onClick = { if (searchPos < searchMatches.size - 1) { searchPos++; jumpToRow(searchMatches[searchPos]) } },
                        enabled = searchPos < searchMatches.size - 1) { AyxIcon(Icons.Filled.KeyboardArrowUp, "older match") }
                    IconButton(onClick = { if (searchPos > 0) { searchPos--; jumpToRow(searchMatches[searchPos]) } },
                        enabled = searchPos > 0) { AyxIcon(Icons.Filled.KeyboardArrowDown, "newer match") }
                }
                IconButton(onClick = { onSearchOpenChange(false); searchQuery = ""; searchPos = 0 }) { AyxIcon(Icons.Filled.Close, "close search") }
            }
        }
        // v203: list wrapped in a Box so the scroll-to-latest FAB can float
        // bottom-end above the composer. Layout otherwise unchanged.
        Box(Modifier.weight(1f).fillMaxWidth()) {
        LazyColumn(state = listState, reverseLayout = true, modifier = Modifier.fillMaxSize().padding(horizontal = 8.dp),
            contentPadding = PaddingValues(top = if (searchOpen) 8.dp else topClear, bottom = 80.dp),
            verticalArrangement = Arrangement.spacedBy(3.dp)) {
            item { Spacer(Modifier.height(6.dp)) }
            // S4: uploading media (video/photo) — WhatsApp-style progress bubble.
            items(uploading, key = { it.ts }) { up ->
                Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.CenterEnd) {
                    // Uploading bubble: thumbnail + circular progress overlay.
                    Box(Modifier.width(200.dp).clip(RoundedCornerShape(12.dp)).background(MaterialTheme.colorScheme.surfaceVariant)) {
                        // Thumbnail (video: first frame via coil? use placeholder + icon for now)
                        Box(Modifier.fillMaxWidth().height(140.dp).background(Color.Black.copy(alpha = 0.7f)), contentAlignment = Alignment.Center) {
                            AyxIcon(
                                if (up.type == "video") Icons.Filled.Videocam else Icons.Filled.Image,
                                "uploading", tint = Color.White.copy(alpha = 0.7f), modifier = Modifier.size(40.dp)
                            )
                        }
                        // Progress overlay.
                        Box(Modifier.fillMaxWidth().height(140.dp).background(Color.Black.copy(alpha = 0.4f)), contentAlignment = Alignment.Center) {
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                CircularProgressIndicator(color = Color.White, modifier = Modifier.size(36.dp), strokeWidth = 3.dp)
                                Spacer(Modifier.height(8.dp))
                                Text("Uploading…", color = Color.White, style = MaterialTheme.typography.labelMedium)
                            }
                        }
                    }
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
            itemsIndexed(displayGroups, key = { _, g -> groupRowKey(g) }) { itemIndex, g ->
                val first = g.first()
                val motionKey = groupRowKey(g)
                var itemBounds by remember { mutableStateOf<androidx.compose.ui.geometry.Rect?>(null) }
                val bubble: @Composable () -> Unit = {
                    Box(Modifier.fillMaxWidth().onGloballyPositioned { itemBounds = it.boundsInWindow() }) {
                        if (g.size == 1) {
                            val m = first
                            MessageBubble(m, previewCache, dpCache, onMedia, onShare, onDownload,
                                onReply = { replyTo = it }, onAvatarClick = onAvatarClick,
                                highlighted = highlightId != null && m.id == highlightId,
                                onQuoteTap = { onQuoteTap(it) },
                                statusForQuote = { qid -> statusById[qid] },
                                onOpenStatus = onOpenStatus,
                                glarePhase = { listState.firstVisibleItemIndex * 0.35f + listState.firstVisibleItemScrollOffset * 0.004f },
                                selMode = selMode, selected = m.id != null && m.id in selIds,
                                onToggleSelect = { mm -> mm.id?.let { if (it in selIds) selIds.remove(it) else selIds.add(it); if (selIds.isEmpty()) onExitSel() } },
                                onTranslate = { onTranslateMsg(it) },
                                onLongClick = { reactAnchor = itemBounds; reactMsg = it },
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
                                highlighted = highlightId != null && g.any { it.id == highlightId },
                                selMode = selMode,
                                isSelected = { mm -> mm.id != null && mm.id in selIds },
                                onToggleSelect = { mm -> mm.id?.let { if (it in selIds) selIds.remove(it) else selIds.add(it); if (selIds.isEmpty()) onExitSel() } },
                                onLongClick = { reactAnchor = itemBounds; reactMsg = it })
                        }
                    }
                }
                // Message Motion ON → the bubble enters with the motion
                // effect (Settings → Appearance → Message Motion) INSTEAD
                // of the generic scroll fade-in; OFF → stock fade-in,
                // exactly as before.
                if (MessageMotionSettings.enabled.value) {
                    MessageMotionItem(chatKey = chat, motionKey = motionKey, fromMe = first.fromMe, isAudio = g.size == 1 && first.mediaType == "audio", text = g.firstOrNull { it.text.isNotBlank() }?.text ?: "") { bubble() }
                } else {
                    AyxFadeInListItem(key = motionKey, index = itemIndex) { bubble() }
                }
            }
        }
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
            SmallFloatingActionButton(
                onClick = { jumpScope.launch { listState.animateScrollToItem(0) } },
                containerColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.92f),
                contentColor = MaterialTheme.colorScheme.onSurface
            ) { AyxIcon(Icons.Filled.KeyboardArrowDown, "jump to latest") }
        }
        Column(Modifier.align(Alignment.BottomCenter).fillMaxWidth()) {
        // v177 (user): the swipe-reply preview is a SMOOTH BLURRED ROUNDED
        // BOX — the composer card's own frosted language (rounded clip +
        // translucent surface) — instead of a bare row floating over the
        // list. Reply logic, the swipe gesture and send behaviour are
        // untouched; only this container is restyled. The enter/exit
        // animation runs on the last shown reply so the box fades out
        // smoothly instead of vanishing the frame replyTo clears.
        var lastReply by remember { mutableStateOf<GatewayClient.Msg?>(null) }
        LaunchedEffect(replyTo) { if (replyTo != null) lastReply = replyTo }
        AnimatedVisibility(visible = replyTo != null, enter = AyxAnim.slideBottomEnter, exit = AyxAnim.slideBottomExit) {
            lastReply?.let { rt ->
                Row(Modifier.fillMaxWidth().padding(start = 12.dp, end = 12.dp, top = 4.dp, bottom = 2.dp)
                    .clip(uiShapeFor(16)).background(MaterialTheme.colorScheme.surface.copy(alpha = ayxGlassAlpha(0.90f, BlurElement.BOTTOM_SHEET)))
                    .padding(start = 12.dp, end = 6.dp, top = 8.dp, bottom = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                    Box(Modifier.width(3.dp).height(34.dp).background(IOS_BLUE, uiShapeFor(2)))
                    Spacer(Modifier.width(8.dp))
                    Column(Modifier.weight(1f)) {
                        Text(if (rt.fromMe) "You" else rt.name.ifBlank { "Reply" }, style = MaterialTheme.typography.labelMedium, color = IOS_BLUE, maxLines = 1)
                        Text(rt.text.ifBlank { "\uD83D\uDCCE media" }, style = MaterialTheme.typography.bodySmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                    IconButton(onClick = { replyTo = null }) { AyxIcon(Icons.Filled.Close, "cancel reply") }
                }
            }
        }
        // ===== Composer: ONE rounded floating card (Claude-style). The attachment preview lives INSIDE it and the box grows as you type =====
        val hasMedia = pendingMedia != null || pendingBatch.isNotEmpty()
        val expanded = hasMedia || input.contains('\n') || input.length > 26
        val fieldFocus = remember { FocusRequester() }
        var fieldHadFocus by remember { mutableStateOf(false) }
        LaunchedEffect(expanded) { if (fieldHadFocus) runCatching { fieldFocus.requestFocus() } }   // keep the keyboard when the layout switches
        var playPreview by remember(pendingMedia) { mutableStateOf(false) }
        val plusButton: @Composable () -> Unit = {
            Box {
                // v190 (C): the old default DropdownMenu was focusable, so
                // opening it stole focus from the text field -> keyboard
                // hid -> window resized -> menu repositioned, every tap
                // (the "disco dance"). focusable=false keeps the keyboard
                // open and the menu opens beside it in one clean step;
                // BackHandler restores menu-first back (a non-focusable
                // popup does not consume back by itself). Icon pinned to
                // 48dp button / 24dp glyph like the send button, so icon
                // -pack bitmaps cannot render it at a stray size.
                BackHandler(enabled = attachMenu) { attachMenu = false }
                IconButton(onClick = { attachMenu = true }, modifier = Modifier.size(48.dp)) { AyxIcon(Icons.Filled.Add, "add", modifier = Modifier.size(24.dp)) }
                DropdownMenu(expanded = attachMenu, onDismissRequest = { attachMenu = false }, properties = PopupProperties(focusable = false), containerColor = MaterialTheme.colorScheme.surface.copy(alpha = ayxMenuAlpha())) {
                    DropdownMenuItem(text = { Text("Camera") }, leadingIcon = { AyxIcon(Icons.Filled.PhotoCamera, null) }, onClick = { attachMenu = false; onCamera() })
                    DropdownMenuItem(text = { Text("Photos & Videos") }, leadingIcon = { AyxIcon(Icons.Filled.Image, null) }, onClick = { attachMenu = false; onPickChatPhoto() })
                    DropdownMenuItem(text = { Text("Videos") }, leadingIcon = { AyxIcon(Icons.Filled.VideoFile, null) }, onClick = { attachMenu = false; onPickChatVideo() })
                    DropdownMenuItem(text = { Text("Files") }, leadingIcon = { AyxIcon(Icons.Filled.AttachFile, null) }, onClick = { attachMenu = false; onAttach() })
                }
            }
        }
        val sendButton: @Composable () -> Unit = {
            FilledIconButton(onClick = {
                // Text Animation: fire the send-burst BEFORE the text is cleared below.
                if (TextAnimSettings.enabled.value && (input.isNotBlank() || pendingMedia != null || pendingBatch.isNotEmpty())) textAnimBus.fireSend()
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
            }, enabled = (input.isNotBlank() || pendingMedia != null || pendingBatch.isNotEmpty()) && canSend,
                modifier = Modifier.onGloballyPositioned { lc ->
                    textAnimBus.sendTargetWindow = lc.positionInWindow() + Offset(lc.size.width / 2f, lc.size.height / 2f)
                }) { AyxIcon(Icons.AutoMirrored.Filled.Send, "send") }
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
                    onFocusChanged = { fieldHadFocus = it.isFocused },
                    bus = textAnimBus,
                    textStyle = composerTextStyle,
                )
            } else {
                OutlinedTextField(input, { input = it }, placeholder = { Text("Message", style = composerTextStyle) }, textStyle = composerTextStyle, maxLines = if (expanded) 8 else 4,
                    colors = OutlinedTextFieldDefaults.colors(focusedBorderColor = Color.Transparent, unfocusedBorderColor = Color.Transparent,
                        focusedContainerColor = Color.Transparent, unfocusedContainerColor = Color.Transparent),
                    modifier = mod.focusRequester(fieldFocus).onFocusChanged { fieldHadFocus = it.isFocused })
            }
        }
        // Queued banner: makes it unmistakable that these messages are NOT
        // sent yet (they will go out when the connection is back). Never
        // show a queued message as sent — that was the original bug.
        if (queuedCount > 0) {
            Row(Modifier.fillMaxWidth().padding(horizontal = 8.dp).clip(RoundedCornerShape(12.dp))
                .background(MaterialTheme.colorScheme.errorContainer).padding(horizontal = 12.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically) {
                Text("⏳ $queuedCount message(s) queued — will send when reconnected", style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onErrorContainer, modifier = Modifier.weight(1f))
                TextButton(onClick = onRetryQueued) { Text("Retry now") }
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
        Column(Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 6.dp).animateContentSize()
            .clip(RoundedCornerShape(28.dp))
            .background(MaterialTheme.colorScheme.surface.copy(alpha = inputAlpha))
            .then(if (inputAlpha < 0.95f) Modifier.border(1.dp, Color.White.copy(alpha = 0.14f), RoundedCornerShape(28.dp)) else Modifier)) {
            if (pendingBatch.isNotEmpty()) {
                // Batch preview: every staged item as a thumbnail strip —
                // what you see is exactly what sends as one album.
                Row(Modifier.padding(start = 12.dp, top = 12.dp, end = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                    Row(Modifier.weight(1f).horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        pendingBatch.forEach { (buri, btype) -> BatchThumb(buri, btype) }
                    }
                    Spacer(Modifier.width(8.dp))
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        IconButton(onClick = onClearPendingBatch, modifier = Modifier.size(28.dp).background(Color.Black.copy(alpha = 0.55f), CircleShape)) { AyxIcon(Icons.Filled.Close, "clear batch", tint = Color.White, modifier = Modifier.size(16.dp)) }
                        Text("${pendingBatch.size} items", style = MaterialTheme.typography.labelSmall)
                    }
                }
            }
            pendingMedia?.let { pm ->
                val puri = pm.first; val pmtype = pm.second
                val bigPlay = playPreview && pmtype == "video"
                Box(Modifier.padding(start = 12.dp, top = 12.dp, end = 12.dp)
                    .then(if (bigPlay) Modifier.fillMaxWidth().height(260.dp) else Modifier.size(104.dp))
                    .clip(uiShapeFor(18)).background(if (bigPlay) Color.Black else MaterialTheme.colorScheme.surfaceVariant)
                    .clickable(enabled = pmtype == "video") { playPreview = !playPreview },
                    contentAlignment = Alignment.Center) {
                    if (bigPlay) {
                        // inline video playback right inside the type box (tap again to stop)
                        ExoVideoPlayer(
                            uri = puri,
                            modifier = Modifier.fillMaxSize(),
                            autoPlay = true,
                            looping = true,
                        )
                    } else if (pmtype == "image" || pmtype == "video") {
                        // thumbnail only is decoded (down-sampled); the ORIGINAL bytes are what get sent → full quality
                        val pbmp = remember(puri) {
                            runCatching {
                                if (pmtype == "image") {
                                    val o = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                                    ctx.contentResolver.openInputStream(puri)?.use { BitmapFactory.decodeStream(it, null, o) }
                                    var ss = 1
                                    while (o.outWidth / ss > 700 || o.outHeight / ss > 700) ss *= 2
                                    val o2 = BitmapFactory.Options().apply { inSampleSize = ss }
                                    ctx.contentResolver.openInputStream(puri)?.use { BitmapFactory.decodeStream(it, null, o2)?.asImageBitmap() }
                                } else {
                                    val mmr = android.media.MediaMetadataRetriever()
                                    try { mmr.setDataSource(ctx, puri); mmr.getFrameAtTime(0)?.asImageBitmap() } finally { runCatching { mmr.release() } }
                                }
                            }.getOrNull()
                        }
                        if (pbmp != null) Image(pbmp, null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
                        if (pmtype == "video") AyxIcon(Icons.Filled.PlayArrow, "play", tint = Color.White, modifier = Modifier.size(38.dp).background(Color.Black.copy(alpha = 0.5f), CircleShape))
                    } else {
                        Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.padding(6.dp)) {
                            AyxIcon(Icons.Filled.InsertDriveFile, null, Modifier.size(34.dp), tint = MaterialTheme.colorScheme.primary)
                            Text(queryName(ctx, puri) ?: pmtype, style = MaterialTheme.typography.labelSmall, maxLines = 2, overflow = TextOverflow.Ellipsis, textAlign = TextAlign.Center)
                        }
                    }
                    IconButton(onClick = onClearPendingMedia, modifier = Modifier.align(Alignment.TopEnd).padding(4.dp).size(28.dp)
                        .background(Color.Black.copy(alpha = 0.55f), CircleShape)) { AyxIcon(Icons.Filled.Close, "remove", tint = Color.White, modifier = Modifier.size(16.dp)) }
                }
            }
            if (expanded) {
                // expanded (Claude-style): attachment on top → text → [+] ........ [send]
                textField(Modifier.fillMaxWidth())
                Row(Modifier.fillMaxWidth().padding(start = 6.dp, end = 8.dp, bottom = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                    plusButton()
                    Spacer(Modifier.weight(1f))
                    if (pendingMedia?.second == "image" || pendingMedia?.second == "video") {
                        Row(
                            Modifier.padding(end = 8.dp)
                                .clip(RoundedCornerShape(18.dp))
                                .background(if (viewOnce) AYX_GREEN.copy(alpha = 0.16f) else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f))
                                .border(1.dp, if (viewOnce) AYX_GREEN else MaterialTheme.colorScheme.onSurface.copy(alpha = 0.22f), RoundedCornerShape(18.dp))
                                .clickable { onToggleViewOnce() }
                                .padding(horizontal = 10.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(5.dp),
                        ) {
                            Box(
                                Modifier.size(20.dp)
                                    .clip(CircleShape)
                                    .background(if (viewOnce) AYX_GREEN else Color.Transparent)
                                    .border(1.5.dp, if (viewOnce) AYX_GREEN else MaterialTheme.colorScheme.onSurfaceVariant, CircleShape),
                                contentAlignment = Alignment.Center,
                            ) {
                                Text("1", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold,
                                    color = if (viewOnce) Color.White else MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            if (viewOnce) Text("View once", style = MaterialTheme.typography.labelSmall, color = AYX_GREEN, fontWeight = FontWeight.SemiBold)
                        }
                    }
                    sendButton()
                }
            } else {
                Row(Modifier.fillMaxWidth().padding(horizontal = 6.dp, vertical = 4.dp), verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                    plusButton(); textField(Modifier.weight(1f)); sendButton()
                }
            }
        }
        } // end floating bottom composer Column
        } // end v203 list Box
        }
      }
    }
}

// First-time language picker for message translation — saved as the default
@Composable
private fun TranslateLangDialog(onDismiss: () -> Unit, onPick: (String) -> Unit) {
    val langs = listOf("English", "Hindi", "Roman Hindi (Hinglish)", "Bangla", "Roman Bangla", "Spanish", "French", "Arabic", "Urdu", "Tamil", "Telugu")
    var custom by remember { mutableStateOf("") }
    Dialog(onDismissRequest = onDismiss) {
        StyledSurface(shape = uiShapeFor(24), color = dialogBg(), tonalElevation = 6.dp, shadowElevation = 12.dp,
            modifier = Modifier.fillMaxWidth().fillMaxHeight(0.82f)) {
            Column(Modifier.padding(vertical = 8.dp)) {
                Text("Translate messages to…", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(start = 18.dp, end = 18.dp, top = 10.dp))
                Text("Saved as your default — change it later in Settings → General.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(start = 18.dp, end = 18.dp, bottom = 8.dp))
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.3f))
                LazyColumn(Modifier.weight(1f)) {
                    items(langs) { l ->
                        Row(Modifier.fillMaxWidth().clickable { onPick(l) }.padding(horizontal = 18.dp, vertical = 13.dp), verticalAlignment = Alignment.CenterVertically) {
                            AyxIcon(Icons.Filled.Translate, null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(20.dp))
                            Spacer(Modifier.width(16.dp))
                            Text(l, style = MaterialTheme.typography.bodyLarge)
                        }
                    }
                }
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.3f))
                Row(Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                    OutlinedTextField(custom, { custom = it }, label = { Text("Other language") }, singleLine = true, shape = uiShapeFor(14), modifier = Modifier.weight(1f))
                    Spacer(Modifier.width(8.dp))
                    FilledTonalButton(onClick = { if (custom.isNotBlank()) onPick(custom.trim()) }, enabled = custom.isNotBlank()) { Text("Use") }
                }
            }
        }
    }
}

// App font picker — each name rendered in its own font; tap to apply app-wide
@Composable
private fun FontPickerDialog(ctx: Context, current: String, onDismiss: () -> Unit, onPick: (String) -> Unit) {
    Dialog(onDismissRequest = onDismiss) {
        StyledSurface(shape = uiShapeFor(24), color = dialogBg(), tonalElevation = 6.dp, shadowElevation = 12.dp,
            modifier = Modifier.fillMaxWidth().fillMaxHeight(0.8f)) {
            Column(Modifier.padding(vertical = 8.dp)) {
                Text("App font", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(horizontal = 18.dp, vertical = 10.dp))
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.3f))
                LazyColumn(Modifier.weight(1f)) {
                    items(FontStore.fonts.keys.toList()) { name ->
                        val fam = FontStore.family(ctx, name)
                        Row(Modifier.fillMaxWidth().clickable { onPick(name) }.padding(horizontal = 18.dp, vertical = 14.dp), verticalAlignment = Alignment.CenterVertically) {
                            Text(name, Modifier.weight(1f), fontFamily = fam, style = MaterialTheme.typography.bodyLarge)
                            if (name == current) AyxIcon(Icons.Filled.CheckCircle, "selected", tint = AYX_GREEN)
                        }
                    }
                }
            }
        }
    }
}

// ===== Message long-press action sheet: dark glass, reactions + actions with icons =====
// iOS-style selection (IosSelectionSettings, default ON): the chat behind
// blurs (ChatDetail's menuBlur), the pressed message's copy floats AT the
// message's own on-screen position over the blur (the anchor), the reaction
// pill sits directly above it and the action box below — all popping in
// with a short staggered scale/fade (260 ms; the reference plugin runs
// 250 ms at x1 speed). Setting OFF → the plain centered sheet: no anchor,
// no pop, no blur, exactly as before this change.
@Composable
private fun MessageActionSheet(
    m: GatewayClient.Msg,
    anchor: androidx.compose.ui.geometry.Rect? = null,
    previewCache: MutableMap<String, ImageBitmap?>? = null,
    onDismiss: () -> Unit,
    onReact: (String) -> Unit,
    onEdit: () -> Unit,
    onInfo: () -> Unit,
    onReply: () -> Unit,
    onForward: () -> Unit,
    onCopy: () -> Unit,
    onSelect: () -> Unit,
    onDeleteEveryone: () -> Unit,
    onDeleteMe: () -> Unit,
) {
    val onSurf = MaterialTheme.colorScheme.onSurface
    val dark = isSystemInDarkTheme()
    val spec = bubbleSpec(m.fromMe, dark)
    val side = if (m.fromMe) Alignment.End else Alignment.Start
    val ios = IosSelectionSettings.enabled.value
    val anchored = ios && anchor != null
    // pop-in progress, staggered pill → copy → menu
    var shown by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { shown = true }
    val popRaw by animateFloatAsState(if (shown) 1f else 0f, animationSpec = tween(durationMillis = 260, easing = FastOutSlowInEasing), label = "iosPop")
    val pop = if (ios) popRaw else 1f
    fun stag(start: Float, end: Float): Float = ((pop - start) / (end - start)).coerceIn(0f, 1f)
    val pillP = stag(0f, 0.55f)
    val copyP = stag(0.12f, 0.78f)
    val menuP = stag(0.3f, 1f)
    val originX = if (m.fromMe) 1f else 0f
    // media thumbnail for the floating copy — the bubble's own preview pipeline
    val ctx = LocalContext.current
    val mediaName = m.mediaName
    LaunchedEffect(mediaName) { if (mediaName != null && previewCache != null && !previewCache.containsKey(mediaName)) previewCache[mediaName] = loadPreview(ctx, m) }
    val copyPreview = (mediaName?.let { previewCache?.get(it) }) ?: remember(m.thumb) { decodeThumb(m.thumb) }
    val showMedia = copyPreview != null && m.mediaType != null && m.mediaType != "audio" && !m.deleted
    // vertical lift: a top spacer sized so the copy lands where the real
    // bubble sits (anchor top − status bar − pill height − the 10.dp gap)
    val density = LocalDensity.current
    // start from the pill's known height (42.dp emoji + 8.dp padding) so the
    // spacer is right on frame one; onGloballyPositioned corrects it live
    var pillHPx by remember { mutableStateOf(with(density) { 50.dp.roundToPx() }) }
    val liftSpacer = if (anchored && anchor != null) {
        val want = with(density) { anchor.top.toDp() } -
            with(density) { WindowInsets.statusBars.getTop(this).toDp() } -
            with(density) { pillHPx.toDp() } - 10.dp
        want.coerceAtLeast(4.dp)
    } else {
        0.dp
    }
    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Box(Modifier.fillMaxSize().clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) { onDismiss() }, contentAlignment = if (anchored) Alignment.TopCenter else Alignment.Center) {
            Column(Modifier.fillMaxWidth().statusBarsPadding().navigationBarsPadding().padding(horizontal = 16.dp).verticalScroll(rememberScrollState()),
                horizontalAlignment = side) {
                if (anchored) Spacer(Modifier.height(liftSpacer))
                // reaction pill
                StyledSurface(shape = uiShapeFor(28), color = dialogBg().copy(alpha = 0.98f), shadowElevation = 10.dp,
                    border = androidx.compose.foundation.BorderStroke(1.dp, onSurf.copy(alpha = 0.08f)),
                    modifier = Modifier.onGloballyPositioned { pillHPx = it.size.height }
                        .graphicsLayer { scaleX = 0.7f + 0.3f * pillP; scaleY = 0.7f + 0.3f * pillP; alpha = pillP; transformOrigin = androidx.compose.ui.graphics.TransformOrigin(originX, 1f) }) {
                    Row(Modifier.padding(horizontal = 6.dp, vertical = 4.dp), horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                        listOf("👍", "❤️", "😂", "😮", "😢", "🙏").forEach { e ->
                            Box(Modifier.size(42.dp).clip(CircleShape).clickable { onReact(e) }, contentAlignment = Alignment.Center) {
                                Text(e, style = MaterialTheme.typography.headlineSmall)
                            }
                        }
                    }
                }
                Spacer(Modifier.height(10.dp))
                // floating copy of the long-pressed message — now with the
                // media thumbnail, like the real bubble (it was text-only)
                Surface(color = spec.first, shape = spec.third, shadowElevation = 8.dp,
                    modifier = Modifier.widthIn(max = 300.dp)
                        .graphicsLayer { scaleX = 0.92f + 0.08f * copyP; scaleY = 0.92f + 0.08f * copyP; alpha = copyP; transformOrigin = androidx.compose.ui.graphics.TransformOrigin(originX, 0.5f) }) {
                    Column(Modifier.clip(spec.third)) {
                        if (showMedia) {
                            if (m.mediaType == "sticker") {
                                Image(copyPreview!!, "sticker", Modifier.size(160.dp).align(Alignment.CenterHorizontally), contentScale = ContentScale.Fit)
                            } else {
                                Image(copyPreview!!, "message media", Modifier.widthIn(min = 200.dp, max = 300.dp).heightIn(max = 260.dp), contentScale = ContentScale.Crop)
                            }
                        }
                        val preview = when { m.deleted -> "This message was deleted"; m.text.isNotBlank() -> m.text; showMedia -> ""; m.mediaType == "sticker" -> "Sticker"; m.mediaType != null -> "[${m.mediaType}]"; else -> "" }
                        if (preview.isNotBlank()) {
                            Text(preview, color = spec.second, style = MaterialTheme.typography.bodyLarge, maxLines = 10, overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp))
                        }
                    }
                }
                Spacer(Modifier.height(10.dp))
                // action box — same side as the message
                StyledSurface(shape = uiShapeFor(20), color = dialogBg().copy(alpha = 0.98f), shadowElevation = 12.dp,
                    border = androidx.compose.foundation.BorderStroke(1.dp, onSurf.copy(alpha = 0.08f)),
                    modifier = Modifier.widthIn(min = 230.dp, max = 300.dp)
                        .graphicsLayer { scaleX = 0.75f + 0.25f * menuP; scaleY = 0.75f + 0.25f * menuP; alpha = menuP; transformOrigin = androidx.compose.ui.graphics.TransformOrigin(originX, 0f) }) {
                    Column(Modifier.padding(vertical = 6.dp)) {
                        val canEdit = m.fromMe && m.text.isNotBlank() && !m.deleted
                        val canCopy = m.text.isNotBlank() && !m.deleted
                        if (canEdit) ActionSheetItem(Icons.Filled.Edit, "Edit message", AYX_GREEN, onEdit)
                        ActionSheetItem(Icons.Filled.Info, "Message info", AYX_GREEN, onInfo)
                        if (!m.deleted) ActionSheetItem(Icons.AutoMirrored.Filled.Reply, "Reply", AYX_GREEN, onReply)
                        if (!m.deleted) ActionSheetItem(Icons.AutoMirrored.Filled.ArrowForward, "Forward", AYX_GREEN, onForward)
                        if (canCopy) ActionSheetItem(Icons.Filled.ContentCopy, "Copy", AYX_GREEN, onCopy)
                        ActionSheetItem(Icons.Filled.Checklist, "Select", AYX_GREEN, onSelect)
                        HorizontalDivider(color = onSurf.copy(alpha = 0.08f))
                        if (m.fromMe && !m.deleted) ActionSheetItem(Icons.Filled.Delete, "Delete for everyone", AYX_RED, onDeleteEveryone, destructive = true)
                        ActionSheetItem(Icons.Filled.DeleteOutline, "Delete for me", AYX_RED, onDeleteMe, destructive = true)
                    }
                }
            }
        }
    }
}

@Composable
private fun ActionSheetItem(icon: androidx.compose.ui.graphics.vector.ImageVector, label: String, tint: Color, onClick: () -> Unit, destructive: Boolean = false) {
    Row(Modifier.fillMaxWidth().clickable { onClick() }.padding(horizontal = 18.dp, vertical = 13.dp), verticalAlignment = Alignment.CenterVertically) {
        AyxIcon(icon, null, tint = tint, modifier = Modifier.size(22.dp))
        Spacer(Modifier.width(18.dp))
        Text(label, style = MaterialTheme.typography.bodyLarge, color = if (destructive) tint else MaterialTheme.colorScheme.onSurface)
    }
}

// ===== Polished edit dialog: icon, prefilled, char counter, clear, disabled-when-unchanged =====
@Composable
private fun EditMessageDialog(m: GatewayClient.Msg, onDismiss: () -> Unit, onSave: (String) -> Unit) {
    var newText by remember(m.id) { mutableStateOf(m.text) }
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = dialogBg(),
        shape = uiShapeFor(24),
        icon = { AyxIcon(Icons.Filled.Edit, null, tint = AYX_GREEN) },
        title = { Text("Edit message") },
        text = {
            Column {
                OutlinedTextField(
                    newText, { newText = it }, modifier = Modifier.fillMaxWidth(),
                    placeholder = { Text("Message") }, shape = uiShapeFor(14), maxLines = 6,
                    trailingIcon = { if (newText.isNotEmpty()) IconButton(onClick = { newText = "" }) { AyxIcon(Icons.Filled.Clear, "clear") } }
                )
                Text("${newText.length} chars", style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.align(Alignment.End).padding(top = 4.dp, end = 4.dp))
            }
        },
        confirmButton = { TextButton(onClick = { onSave(newText.trim()) }, enabled = newText.isNotBlank() && newText.trim() != m.text) { Text("Save changes", color = AYX_GREEN) } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}

// ===== Message info: timestamp + delivery/read state =====
@Composable
private fun MessageInfoDialog(m: GatewayClient.Msg, onDismiss: () -> Unit) {
    val statusText = when {
        !m.fromMe -> "Received"
        m.status >= 4 -> "Read"
        m.status == 3 -> "Delivered"
        m.status == 2 -> "Sent"
        else -> "Pending"
    }
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = dialogBg(),
        shape = uiShapeFor(24),
        icon = { AyxIcon(Icons.Filled.Info, null, tint = AYX_GREEN) },
        title = { Text("Message info") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                InfoRow("Direction", if (m.fromMe) "Sent by you" else "Received")
                InfoRow("Status", statusText)
                InfoRow("Time", fmt(m.ts))
                if (m.edited) InfoRow("Edited", "Yes")
                if (m.forwarded) InfoRow("Forwarded", "Yes")
                m.mediaType?.let { InfoRow("Type", it) }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text("Close") } }
    )
}

@Composable
private fun InfoRow(k: String, v: String) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        Text(k, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(v, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium)
    }
}

// v184 (user): small rounded semi-transparent pill behind DP + name +
// menu ONLY — back arrow stays outside the pill. Replaces the v183
// fully-transparent strip per the user's newest spec (OFF = v183 look).
/**
 * Chat header (v185): NO back arrow — the rounded pill spans the full
 * strip to the LEFT EDGE, wrapping ONLY the profile picture, name and
 * three-dot menu. Pill = dark translucent surface whose alpha comes
 * from the "Chat header blur" setting (ChatStyle.headerAlpha(), driven
 * by headerBlurDp: higher blur = more see-through), rounded shape
 * uiShapeFor(24), NO border, NO shadow. Exiting a chat relies on the
 * system back gesture/button (the screen-level BackHandler already
 * closes the chat). Notifications / bubbles / status bar are never
 * inside the pill and are not moved by this change. Toggleable via the
 * "Header pill" Settings row (ChatStyle.headerPillEnabled, default ON);
 * OFF removes the pill background (v183 transparent appearance).
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun ChatGlassHeader(
    jid: String,
    name: String,
    presence: GatewayClient.Presence?,
    dpCache: MutableMap<String, ImageBitmap?>,
    isBlocked: Boolean,
    onBack: () -> Unit,
    onEdit: () -> Unit,
    onWallpaper: () -> Unit,
    onBlock: () -> Unit,
    onUnblock: () -> Unit,
    onAvatarClick: () -> Unit,
    /** v163: opens the chat/group info page (name column + menu → Info). */
    onInfo: () -> Unit = {},
    /** Opens the in-chat message search bar (state hoisted to the parent). */
    onSearch: () -> Unit = {},
    /** U2: >0 while messages are selected — the 3-dot menu is REPLACED by delete + select-all. */
    selCount: Int = 0,
    onExitSel: () -> Unit = {},
    onDeleteSel: () -> Unit = {},
    onSelectAll: () -> Unit = {},
) {
    val dark = isSystemInDarkTheme()
    // v188 (user CORRECTION — supersedes v186/v187): ONE single rounded
    // box containing, in order: back arrow + DP + name/presence + 3-dot
    // menu — ALL inside the same box (v187's arrow-OUTSIDE layout was
    // wrong). Strip start padding 4dp, end 8dp, top 8dp, bottom 6dp,
    // statusBarsPadding unchanged; pill inner Row padding 2/2/5/5.
    // Box = dark translucent surface, alpha from the "Chat header blur"
    // setting via ChatStyle.headerAlpha() (v185 wiring kept) —
    // headerBlurDp is a state read here in composition, so a blur change
    // recomposes the header instantly. Rounded uiShapeFor(24), thin 1dp
    // subtle border (v187: image-2 look — low-alpha light outline),
    // NO shadow. OFF (toggle) = the v183 transparent look exactly
    // (no box; exit via system back — BackHandler covers it).
    val onBar = MaterialTheme.colorScheme.onSurface
    var menu by remember { mutableStateOf(false) }
    val pillOn = ChatStyle.headerPillEnabled.value
    val pillShape = uiShapeFor(24)
    val pillBg = MaterialTheme.colorScheme.surface.copy(alpha = ChatStyle.headerAlpha())

    // ONE header strip: single box (arrow + DP + name + menu) or transparent identity (v188: 4dp).
    // U2: in selection mode the header itself becomes the selection bar — close + count + select-all + delete
    // (the 3-dot menu is hidden until selection is cleared). Selection content has NO pill.
    Box(Modifier.fillMaxWidth().statusBarsPadding().padding(start = 4.dp, end = 8.dp, top = 8.dp, bottom = 6.dp)) {
        Row(Modifier.padding(start = 2.dp, end = 2.dp, top = 5.dp, bottom = 5.dp), verticalAlignment = Alignment.CenterVertically) {
            if (selCount > 0) {
                IconButton(onClick = onExitSel) { AyxIcon(Icons.Filled.Close, "Cancel", tint = onBar) }
                Text("%1\$d selected".format(selCount), maxLines = 1, fontWeight = FontWeight.Bold, color = onBar,
                    style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f).padding(start = 4.dp))
                IconButton(onClick = onSelectAll) { AyxIcon(Icons.Filled.Checklist, "Select all", tint = onBar) }
                IconButton(onClick = onDeleteSel) { AyxIcon(Icons.Filled.Delete, "Delete", tint = AYX_RED) }
            } else {
                if (AyxHeaderSettings.floating.value) {
                    // v310: floating glass chat header — back | avatar+name pill | menu.
                    AyxGlassCircle(onClick = onBack) { AyxIcon(Icons.AutoMirrored.Filled.ArrowBack, "back", tint = onBar) }
                    Spacer(Modifier.width(8.dp))
                    Row(Modifier.weight(1f).height(44.dp).ayxGlass(RoundedCornerShape(24.dp)).padding(horizontal = 3.dp), verticalAlignment = Alignment.CenterVertically) {
                        Box(Modifier.clip(CircleShape).clickable { onAvatarClick() }) { Avatar(jid, name, dpCache, 38.dp, CircleShape) }
                        Spacer(Modifier.width(8.dp))
                        Column(Modifier.weight(1f).clickable { onInfo() }) {
                                val pres = presence?.let { pr -> when (pr.state) { "composing" -> "typing..."; "recording" -> "recording..."; else -> if (pr.online) "online" else if (pr.lastSeen > 0) "last seen " + fmt(pr.lastSeen * 1000) else "" } } ?: ""
                                val presColor = if (presence?.state == "composing" || presence?.state == "recording" || presence?.online == true) AYX_GREEN else onBar.copy(alpha = 0.72f)
                                Text(name, maxLines = 1, fontWeight = FontWeight.Bold, color = onBar,
                                    style = MaterialTheme.typography.titleMedium, modifier = Modifier.basicMarquee())
                                if (pres.isNotEmpty()) {
                                    Text(pres, style = MaterialTheme.typography.labelSmall, color = presColor, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                }
                            }
                    }
                    Spacer(Modifier.width(8.dp))
                    Box {
                        AyxGlassCircle(onClick = { menu = true }) { AyxIcon(Icons.Filled.MoreVert, "menu", tint = onBar) }
                        DropdownMenu(
                            expanded = menu,
                            onDismissRequest = { menu = false },
                            shape = RoundedCornerShape(22.dp),
                            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.94f),
                            tonalElevation = 0.dp,
                            shadowElevation = 12.dp,
                            border = BorderStroke(1.dp, Color.White.copy(alpha = 0.12f)),
                        ) {
                            DropdownMenuItem(text = { Text("Info") }, leadingIcon = { AyxIcon(Icons.Filled.Info, null, tint = IOS_BLUE) }, onClick = { menu = false; onInfo() })
                            DropdownMenuItem(text = { Text("Search") }, leadingIcon = { AyxIcon(Icons.Filled.Search, null, tint = MaterialTheme.colorScheme.onSurface) }, onClick = { menu = false; onSearch() })
                            DropdownMenuItem(text = { Text("Set name") }, leadingIcon = { AyxIcon(Icons.Filled.Edit, null, tint = MaterialTheme.colorScheme.onSurface) }, onClick = { menu = false; onEdit() })
                            DropdownMenuItem(text = { Text("Change wallpaper") }, leadingIcon = { AyxIcon(Icons.Filled.Wallpaper, null, tint = CAT_WALLPAPER) }, onClick = { menu = false; onWallpaper() })
                            if (!isBlocked) DropdownMenuItem(text = { Text("Block contact", color = AYX_RED) }, leadingIcon = { AyxIcon(Icons.Filled.Block, null, tint = AYX_RED) }, onClick = { menu = false; onBlock() })
                            else DropdownMenuItem(text = { Text("Unblock contact", color = AYX_GREEN) }, leadingIcon = { AyxIcon(Icons.Filled.CheckCircle, null, tint = AYX_GREEN) }, onClick = { menu = false; onUnblock() })
                        }
                    }
                } else if (pillOn) {
                    Box(Modifier.weight(1f).clip(pillShape).background(pillBg).border(BorderStroke(1.dp, onBar.copy(alpha = 0.20f)), pillShape)) {
                        Row(Modifier.padding(start = 2.dp, end = 2.dp, top = 5.dp, bottom = 5.dp), verticalAlignment = Alignment.CenterVertically) {
                            IconButton(onClick = onBack) { AyxIcon(Icons.AutoMirrored.Filled.ArrowBack, "back", tint = onBar) }
                            Box(Modifier.clip(CircleShape).clickable { onAvatarClick() }) { Avatar(jid, name, dpCache, 38.dp, CircleShape) }
                            Spacer(Modifier.width(10.dp))
                            Column(Modifier.weight(1f).clickable { onInfo() }) {
                                val pres = presence?.let { pr -> when (pr.state) { "composing" -> "typing..."; "recording" -> "recording..."; else -> if (pr.online) "online" else if (pr.lastSeen > 0) "last seen " + fmt(pr.lastSeen * 1000) else "" } } ?: ""
                                val presColor = if (presence?.state == "composing" || presence?.state == "recording" || presence?.online == true) AYX_GREEN else onBar.copy(alpha = 0.72f)
                                Text(name, maxLines = 1, fontWeight = FontWeight.Bold, color = onBar,
                                    style = MaterialTheme.typography.titleMedium, modifier = Modifier.basicMarquee())
                                if (pres.isNotEmpty()) {
                                    Text(pres, style = MaterialTheme.typography.labelSmall, color = presColor, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                }
                            }
                            Box {
                                IconButton(onClick = { menu = true }) { AyxIcon(Icons.Filled.MoreVert, "menu", tint = onBar) }
                                DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
                                    DropdownMenuItem(text = { Text("Info") }, onClick = { menu = false; onInfo() })
                                    DropdownMenuItem(text = { Text("Search") }, leadingIcon = { AyxIcon(Icons.Filled.Search, null) }, onClick = { menu = false; onSearch() })
                                    DropdownMenuItem(text = { Text("Set name") }, leadingIcon = { AyxIcon(Icons.Filled.Edit, null) }, onClick = { menu = false; onEdit() })
                                    DropdownMenuItem(text = { Text("Change wallpaper") }, onClick = { menu = false; onWallpaper() })
                                    if (!isBlocked) DropdownMenuItem(text = { Text("Block contact") }, onClick = { menu = false; onBlock() })
                                    else DropdownMenuItem(text = { Text("Unblock contact") }, onClick = { menu = false; onUnblock() })
                                }
                            }
                        }
                    }
                } else {
                    Box(Modifier.clip(CircleShape).clickable { onAvatarClick() }) { Avatar(jid, name, dpCache, 38.dp, CircleShape) }
                    Spacer(Modifier.width(10.dp))
                    Column(Modifier.weight(1f).clickable { onInfo() }) {
                        // v279: presence next to the name, same line (see pill branch above).
                        val pres = presence?.let { pr -> when (pr.state) { "composing" -> "typing..."; "recording" -> "recording..."; else -> if (pr.online) "online" else if (pr.lastSeen > 0) "last seen " + fmt(pr.lastSeen * 1000) else "" } } ?: ""
                        val presColor = if (presence?.state == "composing" || presence?.state == "recording") AYX_GREEN else onBar.copy(alpha = 0.7f)
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(name, maxLines = 1, fontWeight = FontWeight.Bold, color = onBar,
                                style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f, false).basicMarquee())
                            if (pres.isNotEmpty()) {
                                Spacer(Modifier.width(6.dp))
                                Text(pres, style = MaterialTheme.typography.labelSmall, color = presColor, maxLines = 1)
                            }
                        }
                    }
                    Box {
                        IconButton(onClick = { menu = true }) { AyxIcon(Icons.Filled.MoreVert, "menu", tint = onBar) }
                        DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
                            DropdownMenuItem(text = { Text("Info") }, onClick = { menu = false; onInfo() })
                            DropdownMenuItem(text = { Text("Search") }, leadingIcon = { AyxIcon(Icons.Filled.Search, null) }, onClick = { menu = false; onSearch() })
                            DropdownMenuItem(text = { Text("Set name") }, leadingIcon = { AyxIcon(Icons.Filled.Edit, null) }, onClick = { menu = false; onEdit() })
                            DropdownMenuItem(text = { Text("Change wallpaper") }, onClick = { menu = false; onWallpaper() })
                            if (!isBlocked) DropdownMenuItem(text = { Text("Block contact") }, onClick = { menu = false; onBlock() })
                            else DropdownMenuItem(text = { Text("Unblock contact") }, onClick = { menu = false; onUnblock() })
                        }
                    }
                }
            }
        }
    }
}

/**
 * v163 — chat / group info page (chat header name tap, or header menu →
 * Info). Shows the chat's identity, its on-device storage, and the
 * per-chat media gallery.
 *
 * MEDIA MODEL (verified in code): every downloaded media file lives in
 * the gateway media dir — AppStorage.mediaDir(ctx) = filesDir/media,
 * the same dir NodeRuntime exports as WAGW_MEDIA_DIR — named
 * "<msgId>.<ext>" (Msg.mediaName). The gateway prunes that dir itself
 * (300 MB cap, files older than 25 h), so a message whose file is gone
 * is a NORMAL state here: bubbles fall back to the embedded thumbnail
 * and GET /media/<name> re-downloads on demand. The gallery therefore
 * enumerates the chat's messages (paged via getChatMessages) and keeps
 * mediaType image/video/audio — stickers are EXCLUDED by spec — while
 * storage counts only files that actually exist on disk.
 *
 * "Clear photos & videos" deletes ONLY this chat's image/video files
 * (plus their in-memory previewCache entries). Message records, voice
 * files and sticker files are never touched; cleared bubbles render
 * exactly like pruned/never-downloaded media (thumbnail, re-download
 * on open).
 *
 * MEMBER COUNT (v164): the gateway's /groupname now also returns
 * `participants` (captured from the same groupMetadata call as the
 * subject, cached alongside it). The group subtitle shows
 * "N members" when the count is known and falls back to "Group"
 * when it isn't (0).
 */
@Composable
private fun ChatInfoSheet(
    jid: String,
    title: String,
    isGroup: Boolean,
    dpCache: MutableMap<String, ImageBitmap?>,
    previewCache: MutableMap<String, ImageBitmap?>,
    onClose: () -> Unit,
    onAvatarClick: () -> Unit,
    onOpenMedia: (GatewayClient.Msg) -> Unit,
    onNotify: (String) -> Unit,
) {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    var media by remember(jid) { mutableStateOf<List<GatewayClient.Msg>>(emptyList()) }
    var loading by remember(jid) { mutableStateOf(true) }
    var reloadTick by remember(jid) { mutableStateOf(0) }
    var pvFileCount by remember(jid) { mutableStateOf(0) }
    var pvBytes by remember(jid) { mutableStateOf(0L) }
    var voiceFileCount by remember(jid) { mutableStateOf(0) }
    var voiceBytes by remember(jid) { mutableStateOf(0L) }
    var confirmClear by remember(jid) { mutableStateOf(false) }
    var confirmDeleteContact by remember(jid) { mutableStateOf(false) }
    // v164: group member count (0 = unknown → subtitle stays "Group")
    var memberCount by remember(jid) { mutableStateOf(0) }

    LaunchedEffect(jid) {
        if (isGroup) memberCount = runCatching { GatewayClient.getGroupMemberCount(jid) }.getOrDefault(0)
    }

    LaunchedEffect(jid, reloadTick) {
        loading = true
        val acc = ArrayList<GatewayClient.Msg>()
        withContext(Dispatchers.IO) {
            var before = 0L
            while (true) {
                val page = runCatching { GatewayClient.getChatMessages(jid, before, 500) }.getOrDefault(emptyList())
                if (page.isEmpty()) break
                acc += page
                // Bound the scan: the gateway log is finite, but a huge
                // group history must not page forever on the info page.
                if (page.size < 500 || acc.size >= 6000) break
                val nb = page.minOf { it.ts }
                if (nb <= 0L || nb == before) break
                before = nb
            }
        }
        val filtered = acc.filter {
            it.mediaName != null && !it.deleted &&
                (it.mediaType == "image" || it.mediaType == "video" || it.mediaType == "audio")
        }.distinctBy { it.mediaName }.sortedByDescending { it.ts }
        media = filtered
        val dir = AppStorage.mediaDir(ctx)
        withContext(Dispatchers.IO) {
            var c = 0; var b = 0L; var vc = 0; var vb = 0L
            for (m in filtered) {
                val f = File(dir, m.mediaName!!)
                if (f.exists()) {
                    if (m.mediaType == "audio") { vc++; vb += f.length() } else { c++; b += f.length() }
                }
            }
            pvFileCount = c; pvBytes = b; voiceFileCount = vc; voiceBytes = vb
        }
        loading = false
    }

    val pv = media.filter { it.mediaType == "image" || it.mediaType == "video" }
    val voice = media.filter { it.mediaType == "audio" }
    val subtitle = when {
        isGroup -> if (memberCount > 0) "$memberCount members" else "Group"
        jid.endsWith("@s.whatsapp.net") -> "+" + jid.substringBefore("@").substringBefore(":")
        else -> ""
    }

    val doClear: () -> Unit = {
        scope.launch {
            val dir = AppStorage.mediaDir(ctx)
            var n = 0; var freed = 0L
            val names = ArrayList<String>()
            withContext(Dispatchers.IO) {
                for (m in pv) {
                    val name = m.mediaName ?: continue
                    val f = File(dir, name)
                    if (f.exists()) {
                        val len = f.length()
                        if (f.delete()) { n++; freed += len; names.add(name) }
                    }
                }
            }
            names.forEach { previewCache.remove(it) }
            confirmClear = false
            onNotify("Cleared $n photos & videos · ${AppStorage.fmtSize(freed)} freed")
            reloadTick++
        }
    }

    // v165 ROOT-CAUSE FIX: this page is emitted BEFORE the Scaffold in
    // GatewayApp, so without a zIndex the Scaffold (drawn later, opaque,
    // touch-consuming) paints OVER the page — both entry points set the
    // state correctly but the page sat buried and untouchable under the
    // chat. Every other pre-Scaffold overlay lifts itself (viewers via
    // fullscreenOverlay zIndex 100f, status viewer via zIndex(100f)).
    // zIndex(50f) puts the page above the Scaffold but still below the
    // media viewers (100f), so gallery taps keep opening them on top;
    // the tap blocker stops touches leaking to the chat underneath.
    Box(Modifier.fillMaxSize().zIndex(50f).background(MaterialTheme.colorScheme.background).pointerInput(Unit) { detectTapGestures { } }) {
        LazyColumn(Modifier.fillMaxSize().statusBarsPadding()) {
            item {
                Row(Modifier.fillMaxWidth().padding(horizontal = 4.dp, vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                    IconButton(onClick = onClose) { AyxIcon(Icons.AutoMirrored.Filled.ArrowBack, "back") }
                    Text(if (isGroup) "Group info" else "Chat info", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                }
            }
            item {
                Column(Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 8.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                    Box(Modifier.clip(CircleShape).clickable { onAvatarClick() }) { Avatar(jid, title, dpCache, 96.dp, CircleShape) }
                    Spacer(Modifier.height(12.dp))
                    Text(title, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.SemiBold, textAlign = TextAlign.Center)
                    if (subtitle.isNotEmpty()) Text(subtitle, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
            item {
                Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 10.dp)) {
                    Text("Storage", style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.primary)
                    Spacer(Modifier.height(8.dp))
                    InfoRow("Photos & videos", if (pvFileCount > 0) "$pvFileCount · ${AppStorage.fmtSize(pvBytes)}" else "0")
                    Spacer(Modifier.height(6.dp))
                    InfoRow("Voice messages", if (voiceFileCount > 0) "$voiceFileCount · ${AppStorage.fmtSize(voiceBytes)}" else "0")
                    Spacer(Modifier.height(12.dp))
                    OutlinedButton(onClick = { confirmClear = true }, enabled = pvFileCount > 0, modifier = Modifier.fillMaxWidth()) {
                        Text("Clear photos & videos")
                    }
                    Text(
                        "Only this chat's saved photos and videos are deleted. Messages, voice notes and stickers stay.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(top = 6.dp),
                    )
                    if (!isGroup) {
                        Spacer(Modifier.height(10.dp))
                        OutlinedButton(
                            onClick = { confirmDeleteContact = true },
                            colors = ButtonDefaults.outlinedButtonColors(contentColor = AYX_RED),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Text("Delete contact")
                        }
                    }
                }
            }
            item {
                Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text("Media, links, and docs", style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.primary, modifier = Modifier.weight(1f))
                    if (!loading) Text("${pv.size + voice.size}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
            if (loading) {
                item {
                    Box(Modifier.fillMaxWidth().padding(28.dp), contentAlignment = Alignment.Center) { CircularProgressIndicator() }
                }
            } else if (pv.isEmpty() && voice.isEmpty()) {
                item {
                    Text("No media in this chat yet", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp))
                }
            }
            items(pv.chunked(3)) { rowMsgs ->
                Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 2.dp), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    for (m in rowMsgs) {
                        InfoGalleryCell(m, previewCache, Modifier.weight(1f)) { onOpenMedia(m) }
                    }
                    repeat(3 - rowMsgs.size) { Spacer(Modifier.weight(1f)) }
                }
            }
            if (voice.isNotEmpty()) {
                item {
                    Text("Voice messages", style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.primary, modifier = Modifier.padding(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 4.dp))
                }
                items(voice) { m ->
                    Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp)) {
                        if (isGroup && !m.fromMe) {
                            Text(groupSenderName(m), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Box(Modifier.weight(1f)) { AudioPlayer(GatewayClient.mediaUrl(m.mediaName!!), MaterialTheme.colorScheme.onSurface) }
                            Spacer(Modifier.width(8.dp))
                            Text(fmt(m.ts), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }
            }
            item { Spacer(Modifier.height(32.dp)) }
        }
    }
    if (confirmClear) {
        AlertDialog(
            onDismissRequest = { confirmClear = false },
            title = { Text("Clear photos & videos?") },
            text = { Text("Delete $pvFileCount photos & videos (${AppStorage.fmtSize(pvBytes)}) saved for this chat? Messages, voice notes and stickers are not touched. Deleted media can be downloaded again from the chat.") },
            confirmButton = { TextButton(onClick = doClear) { Text("Clear") } },
            dismissButton = { TextButton(onClick = { confirmClear = false }) { Text("Cancel") } },
        )
    }
    if (confirmDeleteContact) {
        AlertDialog(
            onDismissRequest = { confirmDeleteContact = false },
            title = { Text("Delete contact?") },
            text = { Text("Removes this contact and its chat from your WhatsApp and from this app.") },
            confirmButton = {
                TextButton(onClick = {
                    confirmDeleteContact = false
                    scope.launch {
                        GatewayClient.deleteContact(jid)
                        GatewayClient.deleteChat(jid)
                        ContactStore.remove(jid)
                        DeletedMsgs.clearChat(ctx, jid)
                        onNotify("Contact deleted")
                        onClose()
                    }
                }) { Text("Delete", color = AYX_RED) }
            },
            dismissButton = { TextButton(onClick = { confirmDeleteContact = false }) { Text("Cancel") } },
        )
    }
}

/** One photo/video tile of the info page gallery: same preview pipeline
 * as chat bubbles (shared previewCache, embedded-thumb fallback); video
 * tiles carry a play badge. Tapping opens the parent media viewer. */
@Composable
private fun InfoGalleryCell(m: GatewayClient.Msg, previewCache: MutableMap<String, ImageBitmap?>, modifier: Modifier = Modifier, onClick: () -> Unit) {
    val ctx = LocalContext.current
    val name = m.mediaName ?: return
    var bmp by remember(name) { mutableStateOf(previewCache[name] ?: decodeThumb(m.thumb)) }
    LaunchedEffect(name) {
        if (!previewCache.containsKey(name)) {
            val p = loadPreview(ctx, m)
            if (p != null) { previewCache[name] = p; bmp = p }
        }
    }
    Box(modifier.aspectRatio(1f).clip(uiShapeFor(8)).background(MaterialTheme.colorScheme.surfaceVariant).clickable { onClick() }) {
        if (bmp != null) Image(bmp!!, null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
        if (m.mediaType == "video") {
            Box(Modifier.align(Alignment.BottomStart).padding(4.dp).size(20.dp).clip(CircleShape).background(Color.Black.copy(alpha = 0.55f)), contentAlignment = Alignment.Center) {
                AyxIcon(Icons.Filled.PlayArrow, "video", tint = Color.White, modifier = Modifier.size(14.dp))
            }
        }
    }
}

/**
 * v163 — "Wavy" voice-note progress line (Settings → Appearance →
 * Voice note style): the status styles' Wavy renderer adapted to the
 * bubble — a faint full wave in the unplayed tint, the bright wave in
 * the played tint up to the progress point, same continuous
 * clock-driven phase and animated fill edge as WavyProgress. Playback
 * is untouched; this only draws the line.
 */
@Composable
private fun VoiceNoteWave(progress: Float, tint: Color, modifier: Modifier = Modifier) {
    val phase by rememberInfiniteTransition(label = "voicewavephase").animateFloat(
        initialValue = 0f, targetValue = 6.28318f,
        animationSpec = infiniteRepeatable(tween(3400, easing = LinearEasing), RepeatMode.Restart),
        label = "voicewavephase"
    )
    val animFrac by animateFloatAsState(progress.coerceIn(0f, 1f), animationSpec = tween(140, easing = LinearEasing), label = "voicewavefrac")
    val wave = remember { Path() }
    Canvas(modifier) {
        val w = size.width
        val midY = size.height / 2f
        val amp = size.height * 0.30f
        val waveLen = 34.dp.toPx().coerceAtLeast(1f)
        val trackW = 2.dp.toPx()
        fun buildWave(x0: Float, x1: Float) {
            wave.rewind()
            var x = x0
            wave.moveTo(x, midY + amp * kotlin.math.sin((x / waveLen) * 6.28318f + phase))
            while (x < x1) {
                x = minOf(x + waveLen / 24f, x1)
                wave.lineTo(x, midY + amp * kotlin.math.sin((x / waveLen) * 6.28318f + phase))
            }
        }
        // faint full wave track (unplayed)
        buildWave(0f, w)
        drawPath(wave, tint.copy(alpha = 0.3f), style = Stroke(width = trackW, cap = StrokeCap.Round))
        if (animFrac > 0f) {
            val fx = (animFrac * w).coerceIn(0f, w)
            buildWave(0f, fx)
            drawPath(wave, tint, style = Stroke(width = 2.5.dp.toPx(), cap = StrokeCap.Round))
        }
    }
}

@Composable
private fun AudioPlayer(url: String, tint: Color, holdPause: Boolean = false, autoPlay: Boolean = false) {
    val ctx = androidx.compose.ui.platform.LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    var playing by remember(url) { mutableStateOf(false) }
    var progress by remember(url) { mutableStateOf(0f) }
    var posMs by remember(url) { mutableStateOf(0) }
    var durMs by remember(url) { mutableStateOf(0) }
    var ready by remember(url) { mutableStateOf(false) }
    var wantPlay by remember(url) { mutableStateOf(autoPlay) }   // tapped before prepare finished → auto-start
    var retried by remember(url) { mutableStateOf(false) }
    val player = remember(url) { MediaPlayer() }
    // v146: never keep sounding in the background — this player had NO
    // lifecycle pause at all (unlike every other player in the app), so
    // an audio status kept playing after the user left the app.
    PauseOnBackground(player) { playing = false }
    // v146: the status viewer's hold-to-pause drives [holdPause] — pause
    // while held, resume on release only if it was playing when the
    // hold began.
    var resumeAfterHold by remember(url) { mutableStateOf(false) }
    LaunchedEffect(holdPause) {
        if (holdPause) {
            if (playing) { resumeAfterHold = true; runCatching { player.pause() }; playing = false }
        } else if (resumeAfterHold) {
            resumeAfterHold = false
            if (ready) { runCatching { player.start() }; playing = true }
        }
    }
    DisposableEffect(url) {
        runCatching {
            player.setAudioAttributes(android.media.AudioAttributes.Builder().setUsage(android.media.AudioAttributes.USAGE_MEDIA).build())
            val _ah = HashMap<String, String>()
            GatewayAuth.token()?.let { _ah["X-Api-Token"] = it }
            player.setDataSource(ctx, android.net.Uri.parse(url), _ah)
            // v158: the prepared callback is async — if the user tapped
            // play and left before prepare landed, PauseOnBackground's
            // ON_PAUSE pause already fired (on a not-yet-playing
            // player) and this start would sound in the background.
            // Start only while the activity is RESUMED right now.
            player.setOnPreparedListener {
                ready = true
                runCatching { durMs = player.duration.coerceAtLeast(0) }
                if (wantPlay && lifecycleOwner.lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED)) {
                    runCatching { player.start(); playing = true }
                }
            }
            player.setOnCompletionListener { playing = false; progress = 0f; posMs = 0 }
            player.setOnErrorListener { mp, _, _ ->
                ready = false; playing = false
                if (!retried) { retried = true; runCatching { mp.reset(); val _ah2 = HashMap<String, String>(); GatewayAuth.token()?.let { _ah2["X-Api-Token"] = it }; mp.setDataSource(ctx, android.net.Uri.parse(url), _ah2); mp.prepareAsync() } }
                true
            }
            player.prepareAsync()
        }
        onDispose { runCatching { if (player.isPlaying) player.stop() }; runCatching { player.release() } }
    }
    LaunchedEffect(playing) {
        while (playing) {
            runCatching {
                if (player.duration > 0) {
                    durMs = player.duration
                    posMs = player.currentPosition
                    progress = posMs.toFloat() / durMs
                }
            }
            delay(150)
        }
    }
    fun fmtDur(ms: Int): String {
        val s = (ms / 1000).coerceAtLeast(0)
        return "%d:%02d".format(s / 60, s % 60)
    }
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.widthIn(min = 210.dp)) {
        Box(Modifier.size(38.dp).background(tint.copy(alpha = 0.22f), CircleShape).clickable {
            if (playing) { runCatching { player.pause() }; playing = false }
            else if (ready) { runCatching { player.start(); playing = true } }
            else { wantPlay = true }   // not prepared yet → start automatically once ready
        }, contentAlignment = Alignment.Center) {
            if (!ready && wantPlay) CircularProgressIndicator(Modifier.size(20.dp), color = tint, strokeWidth = 2.dp)
            else AyxIcon(if (playing) Icons.Filled.Pause else Icons.Filled.PlayArrow, "play", tint = tint, modifier = Modifier.size(24.dp))
        }
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
            if (ThemeStore.voiceNoteStyle.value == "wavy") {
                VoiceNoteWave(progress = progress, tint = tint, modifier = Modifier.fillMaxWidth().height(16.dp))
            } else {
                LinearProgressIndicator(progress = { progress }, modifier = Modifier.fillMaxWidth().height(4.dp).clip(RoundedCornerShape(99.dp)), color = tint, trackColor = tint.copy(alpha = 0.28f))
            }
            if (durMs > 0) {
                Text(
                    if (playing || posMs > 0) "${fmtDur(posMs)} / ${fmtDur(durMs)}" else fmtDur(durMs),
                    style = MaterialTheme.typography.labelSmall,
                    color = tint.copy(alpha = 0.72f),
                )
            }
        }
    }
}

// K: full-screen viewers are drawn as an overlay INSIDE the (edge-to-edge) activity window instead of a Dialog.
// Some phones lay Dialog windows out inside the system-bar area (status/nav bar zones stayed see-through and the
// Home/Status bar peeked out underneath). The activity window itself already draws behind both bars, so an
// opaque black top-z Box covers everything. The tap blocker stops touches reaching the screen underneath.
private fun Modifier.fullscreenOverlay(): Modifier =
    this.fillMaxSize().zIndex(100f).background(Color.Black).pointerInput(Unit) { detectTapGestures { } }

// light (white) status/nav bar icons while a black viewer is open; previous look restored on close
@Composable
private fun ForceLightSystemBarIcons() {
    val view = LocalView.current
    DisposableEffect(view) {
        var c: Context? = view.context
        while (c is android.content.ContextWrapper && c !is Activity) c = c.baseContext
        val win = (c as? Activity)?.window
        val ctl = win?.let { WindowCompat.getInsetsController(it, view) }
        val prevStatus = ctl?.isAppearanceLightStatusBars ?: false
        val prevNav = ctl?.isAppearanceLightNavigationBars ?: false
        ctl?.isAppearanceLightStatusBars = false
        ctl?.isAppearanceLightNavigationBars = false
        onDispose {
            ctl?.isAppearanceLightStatusBars = prevStatus
            ctl?.isAppearanceLightNavigationBars = prevNav
        }
    }
}

@Composable
private fun ViewerRoundBtn(onClick: () -> Unit, content: @Composable () -> Unit) {
    Box(Modifier.size(40.dp).clip(CircleShape).background(Color.White.copy(alpha = 0.14f)).clickable(onClick = onClick), contentAlignment = Alignment.Center) { content() }
}

// J: header of the full-screen photo/video viewer — one rounded frosted box that starts at the very top of the
// screen (behind the notification bar) and holds round back / download / share / 3-dot buttons + the chat name.
@Composable
private fun ViewerTopBar(
    title: String,
    caption: String,
    onBack: () -> Unit,
    onDownload: () -> Unit,
    onShare: () -> Unit,
    onForward: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val ctx = LocalContext.current
    var menu by remember { mutableStateOf(false) }
    val shape = RoundedCornerShape(bottomStart = 28.dp, bottomEnd = 28.dp)
    Box(
        modifier.fillMaxWidth()
            .clip(shape)
            .background(Color.Black.copy(alpha = 0.58f))
            .border(0.5.dp, Color.White.copy(alpha = 0.10f), shape)
            .statusBarsPadding()
            .padding(horizontal = 10.dp, vertical = 8.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            ViewerRoundBtn(onBack) { AyxIcon(Icons.AutoMirrored.Filled.ArrowBack, "back", tint = Color.White) }
            Spacer(Modifier.width(10.dp))
            Text(title, color = Color.White, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
            ViewerRoundBtn(onDownload) { AyxIcon(Icons.Filled.Download, "download", tint = Color.White) }
            Spacer(Modifier.width(8.dp))
            ViewerRoundBtn(onShare) { AyxIcon(Icons.Filled.Share, "share", tint = Color.White) }
            Spacer(Modifier.width(8.dp))
            Box {
                ViewerRoundBtn({ menu = true }) { AyxIcon(Icons.Filled.MoreVert, "menu", tint = Color.White) }
                DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
                    DropdownMenuItem(text = { Text("Forward") }, onClick = { menu = false; onForward() })
                    if (caption.isNotBlank()) DropdownMenuItem(text = { Text("Copy caption") }, onClick = {
                        menu = false
                        runCatching {
                            val cm = ctx.getSystemService(Context.CLIPBOARD_SERVICE) as android.content.ClipboardManager
                            cm.setPrimaryClip(android.content.ClipData.newPlainText("caption", caption))
                            Toast.makeText(ctx, "Copied", Toast.LENGTH_SHORT).show()
                        }
                    })
                    DropdownMenuItem(text = { Text("Download") }, onClick = { menu = false; onDownload() })
                    DropdownMenuItem(text = { Text("Share") }, onClick = { menu = false; onShare() })
                }
            }
        }
    }
}

// delivery ticks for sent messages: clock -> single -> double -> blue double (read)
@Composable
private fun MsgTicks(status: Int, base: Color) {
    val c = base.copy(alpha = 0.75f)
    when {
        status <= 1 -> AyxIcon(Icons.Filled.Schedule, "sending", modifier = Modifier.size(12.dp), tint = base.copy(alpha = 0.55f))
        status == 2 -> AyxIcon(Icons.Filled.Done, "sent", modifier = Modifier.size(15.dp), tint = c)
        status == 3 -> AyxIcon(Icons.Filled.DoneAll, "delivered", modifier = Modifier.size(15.dp), tint = c)
        else -> AyxIcon(Icons.Filled.DoneAll, "read", modifier = Modifier.size(15.dp), tint = Color(0xFF34B7F1))
    }
}

// bubble color/text/shape for the selected chat bubble style (reads ChatStyle live)
internal fun bubbleSpec(fromMe: Boolean, dark: Boolean): Triple<Color, Color, Shape> {
    val recvGrey = if (dark) Color(0xFF2C2C2E) else Color(0xFFE9E9EB)
    val recvText = if (dark) Color.White else Color.Black
    val base = styleSpec(fromMe, dark, recvGrey, recvText)
    // custom color override (keeps the style's shape); 0 = follow the style default
    val custom = if (fromMe) ChatStyle.sentColor.value else ChatStyle.recvColor.value
    if (custom != 0) return Triple(Color(custom), ChatStyle.textOn(custom), base.third)
    return base
}

// v272: style is a parameter (default = current) so the Chat Settings
// preview cards can draw EVERY style's real shape/colors without
// touching the live chat rendering path (bubbleSpec unchanged).
private fun styleSpec(fromMe: Boolean, dark: Boolean, recvGrey: Color, recvText: Color, style: String = ChatStyle.bubbleStyle.value): Triple<Color, Color, Shape> {
    return when (style) {
        "whatsapp" ->
            if (fromMe) Triple(if (dark) Color(0xFF005C4B) else Color(0xFFD9FDD3), if (dark) Color.White else Color.Black, RoundedCornerShape(8.dp, 8.dp, 2.dp, 8.dp))
            else Triple(if (dark) Color(0xFF202C33) else Color.White, recvText, RoundedCornerShape(8.dp, 8.dp, 8.dp, 2.dp))
        "material" ->
            if (fromMe) Triple(ThemeStore.accentColor(), Color.Black, uiShapeFor(14))
            else Triple(if (dark) Color(0xFF2A2A2E) else Color(0xFFE7E0EC), recvText, uiShapeFor(14))
        "rounded" ->
            if (fromMe) Triple(IOS_BLUE, Color.White, uiShapeFor(22))
            else Triple(recvGrey, recvText, uiShapeFor(22))
        "compact" ->
            if (fromMe) Triple(IOS_BLUE, Color.White, uiShapeFor(9))
            else Triple(recvGrey, recvText, uiShapeFor(9))
        "gb" ->
            if (fromMe) Triple(Color(0xFF128C7E), Color.White, RoundedCornerShape(14.dp, 14.dp, 4.dp, 14.dp))
            else Triple(if (dark) Color(0xFF1F2C34) else Color(0xFFEAEAEA), recvText, RoundedCornerShape(14.dp, 14.dp, 14.dp, 4.dp))
        // v190 (E): iOS-family additions — same iOS colors as the default,
        // shape-only variants, so they sit in the iOS family, not a new theme.
        "iosround" ->
            if (fromMe) Triple(IOS_BLUE, Color.White, RoundedCornerShape(24.dp, 24.dp, 8.dp, 24.dp))
            else Triple(recvGrey, recvText, RoundedCornerShape(24.dp, 24.dp, 24.dp, 8.dp))
        "iostail" ->
            if (fromMe) Triple(IOS_BLUE, Color.White, RoundedCornerShape(18.dp, 18.dp, 2.dp, 18.dp))
            else Triple(recvGrey, recvText, RoundedCornerShape(18.dp, 18.dp, 18.dp, 2.dp))
        else ->
            if (fromMe) Triple(IOS_BLUE, Color.White, RoundedCornerShape(18.dp, 18.dp, 5.dp, 18.dp))
            else Triple(recvGrey, recvText, RoundedCornerShape(18.dp, 18.dp, 18.dp, 5.dp))
    }
}

/** WhatsApp-style inline time + double-tick, bottom-right of the bubble. */
@Composable
private fun BubbleTimeTicks(m: GatewayClient.Msg, textColor: Color, modifier: Modifier = Modifier) {
    Row(modifier, verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(fmt(m.ts), style = MaterialTheme.typography.labelSmall,
            color = if (m.fromMe) Color.White.copy(alpha = 0.7f) else textColor.copy(alpha = 0.6f))
        if (m.fromMe && !m.deleted) MsgTicks(m.status, textColor)
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun MessageBubble(m: GatewayClient.Msg, previewCache: MutableMap<String, ImageBitmap?>, dpCache: MutableMap<String, ImageBitmap?>, onMedia: (GatewayClient.Msg) -> Unit, onShare: (GatewayClient.Msg) -> Unit, onDownload: (GatewayClient.Msg) -> Unit, onReply: (GatewayClient.Msg) -> Unit, onAvatarClick: (String) -> Unit, selMode: Boolean = false, selected: Boolean = false, onToggleSelect: (GatewayClient.Msg) -> Unit = {}, onTranslate: (GatewayClient.Msg) -> Unit = {}, onLongClick: (GatewayClient.Msg) -> Unit, highlighted: Boolean = false, onQuoteTap: (GatewayClient.Msg) -> Unit = {}, onPhoneClick: ((String) -> Unit)? = null,
    /** v290 (Feature 2): status-reply preview — resolves a quoted id to a
     * status (null when the quote is a normal message), and opens a status
     * in the viewer when its preview is tapped. */
    statusForQuote: (String) -> GatewayClient.StatusItem? = { null },
    onOpenStatus: (GatewayClient.StatusItem) -> Unit = {},
    glarePhase: () -> Float = { 0f }) {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    val dark = isSystemInDarkTheme()
    val spec = bubbleSpec(m.fromMe, dark)
    val bubbleColor = spec.first
    val textColor = spec.second
    val shape = spec.third
    val isVideo = m.mediaType == "video"
    val hasMedia = m.mediaType != null

    val name = m.mediaName
    LaunchedEffect(name) { if (name != null && !previewCache.containsKey(name)) previewCache[name] = loadPreview(ctx, m) }
    val preview = (name?.let { previewCache[it] }) ?: remember(m.thumb) { decodeThumb(m.thumb) }
    val isStickerMsg = m.mediaType == "sticker"

    var swipeX by remember(m.id) { mutableStateOf(0f) }
    Row(Modifier.fillMaxWidth()
        .background(when {
            highlighted -> AYX_GREEN.copy(alpha = 0.30f)
            selMode && selected -> AYX_GREEN.copy(alpha = 0.14f)
            else -> Color.Transparent
        })
        .then(if (selMode) Modifier.clickable { onToggleSelect(m) } else Modifier)
        .padding(vertical = 1.dp)
        .pointerInput(m.id, selMode) {
            if (!selMode) detectHorizontalDragGestures(
                onDragEnd = { if (swipeX > 55f) onReply(m); swipeX = 0f },
                onDragCancel = { swipeX = 0f },
                onHorizontalDrag = { _, amt -> swipeX = (swipeX + amt).coerceIn(0f, 130f) }
            )
        }
        .offset { IntOffset(swipeX.roundToInt(), 0) },
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = if (m.fromMe) Arrangement.End else Arrangement.Start) {
        if (selMode) {
            AyxIcon(if (selected) Icons.Filled.CheckCircle else Icons.Filled.RadioButtonUnchecked, null,
                tint = if (selected) AYX_GREEN else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f),
                modifier = Modifier.padding(start = 4.dp, end = 6.dp).size(22.dp))
        }
        if (!m.fromMe && m.chat.endsWith("@g.us") && !m.sender.isNullOrBlank()) {
            Box(Modifier.clip(CircleShape).clickable { onAvatarClick(m.sender!!) }) { Avatar(m.sender!!, m.name.ifBlank { "?" }, dpCache, 30.dp) }
            Spacer(Modifier.width(6.dp))
        }
        val useGlass = GlassBubblesStore.isActiveFor(m.fromMe)
        val bubbleMod = Modifier
            .widthIn(max = 290.dp)
            .then(
                if (useGlass) Modifier.ayxGlassBubble(shape, bubbleColor, m.fromMe, dark, MaterialTheme.colorScheme.primary, glarePhase)
                else Modifier
            )
            .combinedClickable(interactionSource = remember { MutableInteractionSource() }, indication = null, onClick = { if (selMode) onToggleSelect(m) }, onDoubleClick = { if (!selMode) onTranslate(m) }, onLongClick = { if (!selMode) onLongClick(m) })
        Surface(color = if (useGlass) Color.Transparent else bubbleColor, shape = shape, modifier = bubbleMod) {
            Column(Modifier.padding(4.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                if (m.forwarded && !m.deleted && ChatStyle.showForwardTag.value) {
                    Row(Modifier.padding(start = 8.dp, end = 8.dp, top = 2.dp), verticalAlignment = Alignment.CenterVertically) {
                        AyxIcon(Icons.AutoMirrored.Filled.ArrowForward, null, modifier = Modifier.size(13.dp),
                            tint = if (m.fromMe) Color.White.copy(alpha = 0.7f) else textColor.copy(alpha = 0.55f))
                        Spacer(Modifier.width(4.dp))
                        Text("Forwarded", style = MaterialTheme.typography.labelSmall, fontStyle = FontStyle.Italic,
                            color = if (m.fromMe) Color.White.copy(alpha = 0.7f) else textColor.copy(alpha = 0.55f))
                    }
                }
                if (!m.quotedText.isNullOrBlank()) {
                    // v290 (Feature 2): a reply to a STATUS shows that
                    // status's cover photo as a thumbnail on the side of
                    // the quote block; tapping it opens the status in the
                    // viewer. A normal quoted message keeps the old
                    // behaviour (tap jumps to the original message).
                    val quotedStatus = m.quotedId?.let { statusForQuote(it) }
                    Row(Modifier.clickable(enabled = !selMode) { if (quotedStatus != null) onOpenStatus(quotedStatus) else onQuoteTap(m) }.padding(horizontal = 6.dp, vertical = 2.dp), verticalAlignment = Alignment.CenterVertically) {
                        Box(Modifier.width(3.dp).height(30.dp).background(if (m.fromMe) Color.White.copy(alpha = 0.7f) else IOS_BLUE, uiShapeFor(2)))
                        Spacer(Modifier.width(6.dp))
                        if (quotedStatus != null) {
                            // v291 (FIX 3): the STATUS COVER PHOTO, never the
                            // sender's DP. Thumb (base64) when present;
                            // otherwise the real status media, loaded the
                            // same way the viewer loads it (local cache,
                            // then gateway with retries). If it truly cannot
                            // load, a neutral image icon — never the Avatar.
                            val coverKey = quotedStatus.id ?: quotedStatus.mediaName ?: quotedStatus.thumb
                            var stCover by remember(coverKey) { mutableStateOf(decodeThumb(quotedStatus.thumb)) }
                            LaunchedEffect(coverKey) {
                                if (stCover == null) stCover = loadStatusCover(ctx, quotedStatus)
                            }
                            val cover = stCover
                            if (cover != null) {
                                Image(cover, "status", Modifier.size(40.dp).clip(uiShapeFor(8)), contentScale = ContentScale.Crop)
                            } else {
                                Box(Modifier.size(40.dp).clip(uiShapeFor(8)).background(MaterialTheme.colorScheme.surfaceVariant), contentAlignment = Alignment.Center) {
                                    AyxIcon(Icons.Filled.Image, null, tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f), modifier = Modifier.size(22.dp))
                                }
                            }
                            Spacer(Modifier.width(6.dp))
                        }
                        Text(m.quotedText!!, style = MaterialTheme.typography.bodySmall,
                            color = if (m.fromMe) Color.White.copy(alpha = 0.85f) else MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 2, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f, false))
                    }
                }
                if (!m.fromMe && m.chat.endsWith("@g.us") && !m.name.isNullOrBlank()) {
                    Text(SetName.get(m.sender ?: "") ?: m.name, style = MaterialTheme.typography.labelMedium, color = IOS_BLUE,
                        modifier = Modifier.padding(horizontal = 8.dp))
                }
                if (isStickerMsg && preview != null) {
                    // Incoming sticker (WebP) — rendered as a STATIC IMAGE,
                    // Fit (never Crop: stickers have transparency + padding).
                    Box(Modifier.clip(uiShapeFor(14)).clickable { onMedia(m) }, contentAlignment = Alignment.Center) {
                        Image(preview, "sticker", Modifier.size(180.dp), contentScale = ContentScale.Fit)
                    }
                } else if (isStickerMsg) {
                    // Sticker bytes could not be decoded — placeholder, never
                    // a blank bubble and never a crash.
                    Box(Modifier.size(150.dp).clip(uiShapeFor(14)).background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)),
                        contentAlignment = Alignment.Center) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            AyxIcon(Icons.Filled.EmojiEmotions, null, tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(44.dp))
                            Text("Sticker", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                } else if (hasMedia && preview != null) {
                    Box(Modifier.clip(uiShapeFor(14)).clickable { onMedia(m) }, contentAlignment = Alignment.Center) {
                        Image(preview, "media", Modifier.widthIn(min = 220.dp, max = 280.dp).heightIn(max = 340.dp), contentScale = ContentScale.Crop)
                        if (isVideo) Box(Modifier.size(52.dp).background(Color.Black.copy(alpha = 0.5f), CircleShape), contentAlignment = Alignment.Center) {
                            AyxIcon(Icons.Filled.PlayArrow, "play", tint = Color.White, modifier = Modifier.size(34.dp))
                        }
                    }
                }
                Column(Modifier.padding(horizontal = 8.dp, vertical = 4.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    if (m.mediaType == "audio") {
                        if (m.mediaName != null) AudioPlayer(GatewayClient.mediaUrl(m.mediaName!!), textColor)
                        else Text("Voice message (enable Save media)", color = textColor, style = MaterialTheme.typography.bodySmall)
                    }
                    // U3: deleted placeholder — WhatsApp style italic gray with blocked icon.
                    if (m.deleted) {
                        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(vertical = 4.dp)) {
                            AyxIcon(Icons.Filled.Block, null, modifier = Modifier.size(16.dp), tint = textColor.copy(alpha = 0.55f))
                            Spacer(Modifier.width(6.dp))
                            Text("This message was deleted", color = textColor.copy(alpha = 0.6f),
                                style = MaterialTheme.typography.bodyMedium, fontStyle = FontStyle.Italic)
                        }
                    }
                    // WhatsApp style: time + ticks inline at the bottom-right of the message text.
                    if (m.text.isNotBlank()) {
                        Row(verticalAlignment = Alignment.Bottom) {
                            Box(Modifier.weight(1f, fill = false)) { LinkText(m.text, textColor, onPhoneClick = onPhoneClick) }
                            BubbleTimeTicks(m, textColor, Modifier.padding(start = 6.dp, top = 2.dp))
                        }
                    } else {
                        if (hasMedia && preview == null && m.mediaType != "audio" && m.mediaType != "sticker") Text("[${m.mediaType}]", color = textColor, style = MaterialTheme.typography.bodySmall)
                        // Media without caption: time + ticks right-aligned under the media.
                        if (hasMedia) Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                            BubbleTimeTicks(m, textColor)
                        }
                    }
                    // translated text (double-tap) shown under the original with a translate icon
                    val tr = m.id?.let { TranslateStore.cache[it] }
                    if (!tr.isNullOrBlank()) {
                        Box(Modifier.padding(top = 3.dp).fillMaxWidth().height(1.dp).background((if (m.fromMe) Color.White else textColor).copy(alpha = 0.2f)))
                        Row(Modifier.padding(top = 3.dp), verticalAlignment = Alignment.Top) {
                            AyxIcon(Icons.Filled.Translate, "translated", modifier = Modifier.size(13.dp).padding(top = 2.dp), tint = if (m.fromMe) Color.White.copy(alpha = 0.8f) else IOS_BLUE)
                            Spacer(Modifier.width(4.dp))
                            Text(tr, color = textColor.copy(alpha = 0.92f), style = MaterialTheme.typography.bodyMedium, fontStyle = FontStyle.Italic)
                        }
                    }
                    // v221: Interactive business template buttons (like official WhatsApp).
                    // URL buttons open links, quick-reply sends the text, call buttons dial.
                    if (m.buttons.isNotEmpty()) {
                        Column(Modifier.fillMaxWidth().padding(top = 4.dp)) {
                            m.buttons.forEachIndexed { bi, btn ->
                                if (bi > 0) HorizontalDivider(
                                    color = (if (m.fromMe) Color.White else textColor).copy(alpha = 0.2f),
                                    thickness = 0.5.dp,
                                    modifier = Modifier.padding(horizontal = 4.dp)
                                )
                                Row(
                                    Modifier.fillMaxWidth()
                                        .clickable(enabled = !selMode) {
                                            when (btn.type) {
                                                "url" -> btn.url?.let { openUrl(ctx, it) }
                                                "call" -> btn.phone?.let {
                                                    try {
                                                        ctx.startActivity(android.content.Intent(
                                                            android.content.Intent.ACTION_DIAL,
                                                            android.net.Uri.parse("tel:$it")
                                                        ))
                                                    } catch (_: Exception) {}
                                                }
                                                else -> {
                                                    // v224: Quick reply — SEND the button text as a message (not just toast)
                                                    if (btn.text.isNotBlank()) {
                                                        scope.launch {
                                                            try {
                                                                GatewayClient.send(m.chat, btn.text)
                                                            } catch (_: Exception) {
                                                                android.widget.Toast.makeText(ctx, "Send failed", android.widget.Toast.LENGTH_SHORT).show()
                                                            }
                                                        }
                                                    }
                                                }
                                            }
                                        }
                                        .padding(vertical = 8.dp, horizontal = 8.dp),
                                    horizontalArrangement = Arrangement.Center,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    when (btn.type) {
                                        "url" -> AyxIcon(
                                            Icons.Filled.OpenInNew, null,
                                            modifier = Modifier.size(16.dp),
                                            tint = IOS_BLUE
                                        )
                                        "call" -> AyxIcon(
                                            Icons.Filled.Call, null,
                                            modifier = Modifier.size(16.dp),
                                            tint = IOS_BLUE
                                        )
                                        else -> AyxIcon(
                                            Icons.AutoMirrored.Filled.Reply, null,
                                            modifier = Modifier.size(16.dp),
                                            tint = IOS_BLUE
                                        )
                                    }
                                    Spacer(Modifier.width(6.dp))
                                    Text(
                                        btn.text,
                                        color = IOS_BLUE,
                                        style = MaterialTheme.typography.bodyMedium,
                                        fontWeight = FontWeight.Medium
                                    )
                                }
                            }
                        }
                    }
                    if (!m.reaction.isNullOrBlank()) {
                        Surface(shape = CircleShape, color = if (m.fromMe) Color.White.copy(alpha = 0.25f) else Color.Black.copy(alpha = 0.15f)) {
                            Text(m.reaction, modifier = Modifier.padding(horizontal = 6.dp, vertical = 1.dp))
                        }
                    }
                    // Footer: edited marker + media actions (deleted bubbles show the placeholder above, no footer).
                    val showFooter = (m.edited || m.mediaName != null) && !m.deleted
                    if (showFooter) Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                        if (m.edited) Text("edited", style = MaterialTheme.typography.labelSmall, fontStyle = FontStyle.Italic,
                            color = if (m.fromMe) Color.White.copy(alpha = 0.6f) else textColor.copy(alpha = 0.55f))
                        if (m.mediaName != null) {
                            IconButton(onClick = { onDownload(m) }, modifier = Modifier.size(22.dp)) {
                                AyxIcon(Icons.Filled.Download, "download", modifier = Modifier.size(15.dp), tint = if (m.fromMe) Color.White else textColor)
                            }
                            IconButton(onClick = { onShare(m) }, modifier = Modifier.size(22.dp)) {
                                AyxIcon(Icons.Filled.Share, "share", modifier = Modifier.size(15.dp), tint = if (m.fromMe) Color.White else textColor)
                            }
                        }
                    }
                }
            }
        }
    }
}

/** One album grid cell: media thumbnail (+ video badge, "+N" overflow,
 *  selection check). Tap → full viewer for THIS item (or select in
 *  selection mode); long-press → the item's action sheet. */
@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun AlbumCell(
    item: GatewayClient.Msg,
    previewCache: MutableMap<String, ImageBitmap?>,
    plusCount: Int,
    selected: Boolean,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
) {
    val ctx = LocalContext.current
    val name = item.mediaName
    LaunchedEffect(name) { if (name != null && !previewCache.containsKey(name)) previewCache[name] = loadPreview(ctx, item) }
    val preview = (name?.let { previewCache[it] }) ?: remember(item.thumb) { decodeThumb(item.thumb) }
    Box(modifier.clip(uiShapeFor(8)).background(Color.Black.copy(alpha = 0.25f))
        .combinedClickable(interactionSource = remember { MutableInteractionSource() }, indication = null, onClick = onClick, onLongClick = onLongClick),
        contentAlignment = Alignment.Center) {
        if (preview != null) Image(preview, "media", Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
        else AyxIcon(Icons.Filled.Image, null, tint = Color.White.copy(alpha = 0.7f))
        if (item.mediaType == "video") Box(Modifier.size(34.dp).background(Color.Black.copy(alpha = 0.5f), CircleShape), contentAlignment = Alignment.Center) {
            AyxIcon(Icons.Filled.PlayArrow, "play", tint = Color.White, modifier = Modifier.size(22.dp))
        }
        if (plusCount > 0) {
            Box(Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.55f)), contentAlignment = Alignment.Center) {
                Text("+$plusCount", color = Color.White, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
            }
        }
        if (selected) {
            Box(Modifier.fillMaxSize().background(AYX_GREEN.copy(alpha = 0.35f)), contentAlignment = Alignment.TopEnd) {
                AyxIcon(Icons.Filled.CheckCircle, "selected", tint = AYX_GREEN, modifier = Modifier.padding(4.dp).size(20.dp).background(Color.White, CircleShape))
            }
        }
    }
}

/**
 * WhatsApp-style album bubble for one batch of media messages. [msgs] are
 * newest-first (chat rows order); the grid lays them out in send order:
 * 2 = side-by-side, 3 = one wide + a pair, 4+ = 2×2 grid with "+N" on the
 * last visible cell when the batch is bigger. The batch caption (carried
 * by the first-sent item) shows under the grid; time/ticks come from the
 * newest item, like WhatsApp.
 */
@Composable
private fun AlbumBubble(
    msgs: List<GatewayClient.Msg>,
    previewCache: MutableMap<String, ImageBitmap?>,
    dpCache: MutableMap<String, ImageBitmap?>,
    onMedia: (GatewayClient.Msg) -> Unit,
    highlighted: Boolean = false,
    selMode: Boolean = false,
    isSelected: (GatewayClient.Msg) -> Boolean = { false },
    onToggleSelect: (GatewayClient.Msg) -> Unit = {},
    onLongClick: (GatewayClient.Msg) -> Unit = {},
) {
    val dark = isSystemInDarkTheme()
    val newest = msgs.first()
    val spec = bubbleSpec(newest.fromMe, dark)
    val chrono = msgs.reversed()   // send order for the grid
    val caption = chrono.firstOrNull { it.text.isNotBlank() }?.text ?: ""
    val cellTap: (GatewayClient.Msg) -> Unit = { item -> if (selMode) onToggleSelect(item) else onMedia(item) }
    Row(Modifier.fillMaxWidth()
        .background(if (highlighted) AYX_GREEN.copy(alpha = 0.30f) else Color.Transparent)
        .padding(vertical = 1.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = if (newest.fromMe) Arrangement.End else Arrangement.Start) {
        if (!newest.fromMe && newest.chat.endsWith("@g.us") && !newest.sender.isNullOrBlank()) {
            Box(Modifier.clip(CircleShape)) { Avatar(newest.sender!!, newest.name.ifBlank { "?" }, dpCache, 30.dp) }
            Spacer(Modifier.width(6.dp))
        }
        Surface(color = spec.first, shape = spec.third, modifier = Modifier.widthIn(max = 290.dp)) {
            Column(Modifier.padding(4.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                if (!newest.fromMe && newest.chat.endsWith("@g.us") && newest.name.isNotBlank()) {
                    Text(SetName.get(newest.sender ?: "") ?: newest.name, style = MaterialTheme.typography.labelMedium, color = IOS_BLUE,
                        modifier = Modifier.padding(horizontal = 8.dp))
                }
                val shown = chrono.take(4)
                val extra = chrono.size - shown.size
                when {
                    chrono.size == 2 -> Row(horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                        AlbumCell(shown[0], previewCache, 0, selMode && isSelected(shown[0]), Modifier.weight(1f).height(190.dp),
                            onClick = { cellTap(shown[0]) }, onLongClick = { if (!selMode) onLongClick(shown[0]) })
                        AlbumCell(shown[1], previewCache, 0, selMode && isSelected(shown[1]), Modifier.weight(1f).height(190.dp),
                            onClick = { cellTap(shown[1]) }, onLongClick = { if (!selMode) onLongClick(shown[1]) })
                    }
                    chrono.size == 3 -> Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        AlbumCell(shown[0], previewCache, 0, selMode && isSelected(shown[0]), Modifier.fillMaxWidth().height(150.dp),
                            onClick = { cellTap(shown[0]) }, onLongClick = { if (!selMode) onLongClick(shown[0]) })
                        Row(horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                            AlbumCell(shown[1], previewCache, 0, selMode && isSelected(shown[1]), Modifier.weight(1f).height(105.dp),
                                onClick = { cellTap(shown[1]) }, onLongClick = { if (!selMode) onLongClick(shown[1]) })
                            AlbumCell(shown[2], previewCache, 0, selMode && isSelected(shown[2]), Modifier.weight(1f).height(105.dp),
                                onClick = { cellTap(shown[2]) }, onLongClick = { if (!selMode) onLongClick(shown[2]) })
                        }
                    }
                    else -> Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Row(horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                            AlbumCell(shown[0], previewCache, 0, selMode && isSelected(shown[0]), Modifier.weight(1f).height(130.dp),
                                onClick = { cellTap(shown[0]) }, onLongClick = { if (!selMode) onLongClick(shown[0]) })
                            AlbumCell(shown[1], previewCache, 0, selMode && isSelected(shown[1]), Modifier.weight(1f).height(130.dp),
                                onClick = { cellTap(shown[1]) }, onLongClick = { if (!selMode) onLongClick(shown[1]) })
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                            AlbumCell(shown[2], previewCache, 0, selMode && isSelected(shown[2]), Modifier.weight(1f).height(130.dp),
                                onClick = { cellTap(shown[2]) }, onLongClick = { if (!selMode) onLongClick(shown[2]) })
                            AlbumCell(shown[3], previewCache, extra, selMode && isSelected(shown[3]), Modifier.weight(1f).height(130.dp),
                                onClick = { cellTap(shown[3]) }, onLongClick = { if (!selMode) onLongClick(shown[3]) })
                        }
                    }
                }
                Column(Modifier.padding(horizontal = 8.dp, vertical = 4.dp)) {
                    if (caption.isNotBlank()) {
                        Row(verticalAlignment = Alignment.Bottom) {
                            Box(Modifier.weight(1f, fill = false)) { LinkText(caption, spec.second) }
                            BubbleTimeTicks(newest, spec.second, Modifier.padding(start = 6.dp, top = 2.dp))
                        }
                    } else {
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) { BubbleTimeTicks(newest, spec.second) }
                    }
                }
            }
        }
    }
}

// sub-page title shown in the top app bar (single source of the back arrow)
private fun settingsTitle(page: String): String = when (page) {
    "general" -> "General"; "autoreply" -> "Auto-reply"; "ai" -> "AI Assistant"; "chat" -> "Chat Settings"
    "imageai" -> "Image AI"; "aimemory" -> "AI Memory"; "voice" -> "AI Voice"; "font" -> "App font"; "emoji" -> "Emoji"
    "wallpaper" -> "Chat Wallpaper"; "glassbubbles" -> "Glass Bubbles"; "appearance" -> "Appearance"; "bluranim" -> "Blur & Animation"; "textanim" -> "Text Animation"; "msgmotion" -> "Message Motion"; "iconstyle" -> "Icon Style"; "about" -> "About"; "sync" -> "Sync"; "support" -> "Support Development"; "broadcast" -> "Broadcast"; else -> "Settings"
}
// parent page for nested back (Wallpaper & Glass Bubbles under Chat Settings; Image AI / AI Memory / Voice under AI Assistant; Font / Emoji / Text Animation / Message Motion / Icon Style / Blur & Animation under Appearance)
private fun settingsParent(page: String): String = when (page) { "wallpaper", "glassbubbles" -> "chat"; "imageai" -> "ai"; "aimemory" -> "ai"; "font" -> "appearance"; "emoji" -> "appearance"; "textanim" -> "appearance"; "msgmotion" -> "appearance"; "iconstyle" -> "appearance"; "bluranim" -> "appearance"; else -> "home" }

@Composable
private fun SettingsScreen(status: GatewayClient.Status, settings: GatewayClient.Settings, page: String, onPage: (String) -> Unit, wallpaperVersion: Int,
    onToggle: (JSONObject) -> Unit, onRules: (List<GatewayClient.Rule>) -> Unit, onLogout: () -> Unit, ctx: Context,
    onSaveName: (String) -> Unit,
    onPickWallpaper: () -> Unit, onRemoveWallpaper: () -> Unit, onPickPhoto: () -> Unit,
    dpCache: MutableMap<String, ImageBitmap?>, messages: List<GatewayClient.Msg>) {
    // back arrow + title live in the top app bar; sub-pages have no second arrow
    // v190 (A): no inner AnimatedContent here — the outer AyxAnimatedScreen
    // already animates on settingsPage (its key includes it), so a second
    // fade stacked on top made every settings open stutter. One transition.
    when (page) {
            "general" -> SettingsSubPage { GeneralSettings(settings, onToggle) }
            "font" -> SettingsSubPage { FontSettings(ctx) }
            "emoji" -> SettingsSubPage { EmojiSettings(ctx) }
            "autoreply" -> SettingsSubPage { AutoReplySection(settings, onToggle, onRules) }
            "broadcast" -> SettingsSubPage { BroadcastScreen(ctx) }
            "ai" -> SettingsSubPage { AiSettings(settings, onToggle, messages, dpCache, onOpenImageAi = { onPage("imageai") }, onOpenMemory = { onPage("aimemory") }) }
            "imageai" -> SettingsSubPage { ImageAiSettings(settings, onToggle, ctx) }
            "aimemory" -> AiMemoryScreen()   // has its OWN scroll — must NOT be wrapped in SettingsSubPage
            "voice" -> VoicePickerScreen(settings, onToggle, ctx)
            "chat" -> SettingsSubPage { ChatSettings(onOpenWallpaper = { onPage("wallpaper") }, onOpenGlassBubbles = { onPage("glassbubbles") }) }
            "wallpaper" -> SettingsSubPage { WallpaperSettings(ctx, wallpaperVersion, onPickWallpaper, onRemoveWallpaper) }
            "glassbubbles" -> SettingsSubPage { GlassBubblesSettingsPage() }
            "appearance" -> SettingsSubPage { AppearanceSettings(onOpenTextAnim = { onPage("textanim") }, onOpenMsgMotion = { onPage("msgmotion") }, onOpenIconStyle = { onPage("iconstyle") }, onOpenBlurAnim = { onPage("bluranim") }, onOpenFont = { onPage("font") }, onOpenEmoji = { onPage("emoji") }, onOpenLookFeel = { onPage("lookfeel") }) }
            "lookfeel" -> SettingsSubPage { LookFeelScreen(onOpenFont = { onPage("font") }) }
            "bluranim" -> SettingsSubPage { BlurAnimationSettingsPage() }
            "textanim" -> SettingsSubPage { TextAnimationSettings() }
            "msgmotion" -> SettingsSubPage { MessageMotionSettingsPage() }
            "iconstyle" -> SettingsSubPage { IconStyleSettingsPage() }
            "about" -> SettingsSubPage { AboutSettings(ctx, onLogout) }
            "sync" -> SettingsSubPage { DriveBackupSection() }
            "support" -> SettingsSubPage { SupportSettings(ctx) }
            else -> SettingsHome(status) { onPage(it) }
    }
}

// category accent colors (subtle, per-category)
private val CAT_GENERAL = Color(0xFFB69DF8)
private val CAT_AUTOREPLY = Color(0xFFFFB26B)
private val CAT_AI = Color(0xFF82AAFF)
private val CAT_WALLPAPER = Color(0xFF4DD0C4)
private val CAT_APPEARANCE = Color(0xFFFF7EB6)
private val CAT_ABOUT = Color(0xFF6BA8FF)
private val CAT_SUPPORT = Color(0xFF4DD07A)
private val OK_GREEN = Color(0xFF4DD07A)
private val WARN_AMBER = Color(0xFFFFC24D)
private val ERR_RED = Color(0xFFFF5A5A)

@Composable
private fun SettingsHome(status: GatewayClient.Status, onOpen: (String) -> Unit) {
    // v271 Orion-style home: big hero title + one section of icon rows
    // (Orion's settings home), instead of ten separate cards.
    // The page glides in (fade + 16dp rise) on open.
    val density = LocalDensity.current
    val enter = remember { Animatable(0f) }
    LaunchedEffect(Unit) { enter.animateTo(1f, tween(350, easing = FastOutSlowInEasing)) }
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 16.dp).graphicsLayer { alpha = enter.value; translationY = (1f - enter.value) * with(density) { 16.dp.toPx() } }, verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Spacer(Modifier.height(4.dp))
        Row(Modifier.fillMaxWidth().padding(start = 8.dp, top = 16.dp, bottom = 6.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(72.dp).clip(RoundedCornerShape(24.dp)).background(MaterialTheme.colorScheme.primary.copy(alpha = 0.14f)), contentAlignment = Alignment.Center) {
                AyxIcon(Icons.Filled.Settings, null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(36.dp))
            }
            Spacer(Modifier.width(16.dp))
            Column(Modifier.weight(1f)) {
                Text("Settings", style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold)
                Text("Everything about AyX, in one place", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        StatusCard(status)
        Spacer(Modifier.height(2.dp))
        StyledSurface(shape = RoundedCornerShape(28.dp), color = MaterialTheme.colorScheme.surfaceContainer, modifier = Modifier.fillMaxWidth()) {
            Column(Modifier.padding(vertical = 4.dp, horizontal = 12.dp)) {
                SettingsHomeRow(Icons.Filled.Tune, CAT_GENERAL, "General", "Online, privacy and messages") { onOpen("general") }
                UiDivider()
                SettingsHomeRow(Icons.Filled.QuestionAnswer, CAT_AUTOREPLY, "Auto-reply", "Keyword rules and automatic replies") { onOpen("autoreply") }
                UiDivider()
                SettingsHomeRow(Icons.Filled.AutoAwesome, CAT_AI, "AI Assistant", "AI replies, groups and language") { onOpen("ai") }
                UiDivider()
                SettingsHomeRow(Icons.Filled.GraphicEq, Color(0xFF4DD0C4), "AI Voice", "Voice reply, voice notes & voice artists") { onOpen("voice") }
                UiDivider()
                SettingsHomeRow(Icons.Filled.Chat, CAT_WALLPAPER, "Chat", "Wallpaper, bubble style and header") { onOpen("chat") }
                UiDivider()
                SettingsHomeRow(Icons.Filled.Palette, CAT_APPEARANCE, "Appearance", "Theme, palette and font") { onOpen("appearance") }
                UiDivider()
                SettingsHomeRow(Icons.Filled.Sync, CAT_AI, "Sync", "Drive backup of API keys & prompts") { onOpen("sync") }
                UiDivider()
                SettingsHomeRow(Icons.Filled.Share, CAT_AUTOREPLY, "Broadcast", "Send bulk messages via JSON with timer") { onOpen("broadcast") }
                UiDivider()
                SettingsHomeRow(Icons.Filled.Info, CAT_ABOUT, "About", "App information and reset") { onOpen("about") }
                UiDivider()
                SettingsHomeRow(Icons.Filled.Favorite, CAT_SUPPORT, "Support Development", "Donate via UPI or crypto to support AyX") { onOpen("support") }
            }
        }
        Spacer(Modifier.height(16.dp))
    }
}

@Composable
private fun SettingsHomeRow(icon: androidx.compose.ui.graphics.vector.ImageVector, tint: Color, title: String, desc: String, onClick: () -> Unit) {
    Row(Modifier.fillMaxWidth().clip(uiShapeFor(12)).clickable(onClick = onClick).padding(vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
        IconChip(icon, tint)
        Spacer(Modifier.width(14.dp))
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.SemiBold)
            Text(desc, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        AyxIcon(Icons.AutoMirrored.Filled.KeyboardArrowRight, null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
private fun StatusCard(status: GatewayClient.Status) {
    var liveStatus by remember { mutableStateOf(status) }
    LaunchedEffect(status) { liveStatus = status }
    LaunchedEffect(Unit) {
        while (true) {
            runCatching { GatewayClient.status() }.getOrNull()?.let { liveStatus = it }
            delay(1500)
        }
    }
    val rawConnected = liveStatus.registered && liveStatus.connection == "open"
    var graceReconnect by remember { mutableStateOf(false) }
    LaunchedEffect(rawConnected, liveStatus.needRelogin, liveStatus.hasQr) {
        if (rawConnected || liveStatus.needRelogin || liveStatus.hasQr || !liveStatus.registered) {
            graceReconnect = false
        } else {
            graceReconnect = true
            delay(3500)
            graceReconnect = false
        }
    }
    val connected = rawConnected || graceReconnect
    // v298: honest status — "Reconnecting…" used to show for a dead session
    // (needRelogin) and while a QR was waiting, which is how the app got
    // stuck on it. The title now says what is actually true.
    val title = when {
        connected -> "Connected"
        liveStatus.needRelogin -> "Session expired"
        liveStatus.hasQr -> "Scan QR to link"
        liveStatus.registered -> "Reconnecting…"
        else -> "Not linked"
    }
    val subtitle = when {
        liveStatus.needRelogin -> "Scan the QR again to link"
        liveStatus.hasQr -> "Engine up · waiting for QR scan"
        graceReconnect -> "Engine up · connected · linked yes"
        else -> "Engine " + (if (liveStatus.reachable) "up" else "down") + " · " + liveStatus.connection + " · linked " + (if (liveStatus.registered) "yes" else "no")
    }
    val dot = when { connected -> OK_GREEN; liveStatus.needRelogin -> ERR_RED; liveStatus.hasQr -> WARN_AMBER; liveStatus.connection == "connecting" -> WARN_AMBER; else -> ERR_RED }
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    var reconnecting by remember { mutableStateOf(false) }
    var relinking by remember { mutableStateOf(false) }
    StyledSurface(shape = RoundedCornerShape(28.dp), color = MaterialTheme.colorScheme.surfaceContainer, modifier = Modifier.fillMaxWidth()) {
        Row(Modifier.padding(16.dp).fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            PulseDot(dot)
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(title, fontWeight = FontWeight.SemiBold, style = MaterialTheme.typography.titleMedium)
                Text(subtitle,
                    style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            // v298: dead session — "Relink" runs the app's existing unlink
            // flow (GatewayClient.logout wipes the dead auth, same as About
            // → "Unlink / reset"); the status poll then flips the app to
            // the link/QR screen on its own. No "Reconnect" here: retrying
            // a dead session is exactly what kept it stuck.
            if (!connected && liveStatus.needRelogin && liveStatus.reachable) {
                Spacer(Modifier.width(8.dp))
                Button(
                    onClick = {
                        relinking = true
                        scope.launch {
                            try {
                                GatewayClient.logout()
                                ChatCache.clear(ctx)
                                SessionMigration.purgePublic(ctx)
                            } catch (_: Exception) {}
                            relinking = false
                        }
                    },
                    enabled = !relinking,
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp)
                ) {
                    Text(if (relinking) "..." else "Relink", style = MaterialTheme.typography.bodySmall)
                }
            }
            // v223: Manual reconnect button when stuck in "Reconnecting..."
            // (not when the session is dead or a QR is waiting).
            if (!connected && liveStatus.registered && liveStatus.reachable && !liveStatus.needRelogin && !liveStatus.hasQr) {
                Spacer(Modifier.width(8.dp))
                Button(
                    onClick = {
                        reconnecting = true
                        scope.launch {
                            try {
                                GatewayClient.reconnect()
                            } catch (_: Exception) {}
                            reconnecting = false
                        }
                    },
                    enabled = !reconnecting,
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp)
                ) {
                    Text(if (reconnecting) "..." else "Reconnect", style = MaterialTheme.typography.bodySmall)
                }
            }
        }
    }
}

@Composable
private fun PulseDot(color: Color) {
    val t = rememberInfiniteTransition(label = "dot")
    val a by t.animateFloat(0.4f, 1f, infiniteRepeatable(tween(950), repeatMode = RepeatMode.Reverse), label = "a")
    Box(Modifier.size(20.dp), contentAlignment = Alignment.Center) {
        Box(Modifier.size(20.dp).clip(CircleShape).background(color.copy(alpha = a * 0.22f)))
        Box(Modifier.size(10.dp).clip(CircleShape).background(color.copy(alpha = a)))
    }
}

@Composable
private fun IconChip(icon: androidx.compose.ui.graphics.vector.ImageVector, tint: Color) {
    // v271 Orion row icon: 44dp box, 24dp icon.
    Box(Modifier.size(44.dp).clip(uiShapeFor(12)).background(tint.copy(alpha = 0.16f)), contentAlignment = Alignment.Center) {
        AyxIcon(icon, null, tint = tint, modifier = Modifier.size(24.dp))
    }
}

@Composable
private fun SettingsSubPage(content: @Composable ColumnScope.() -> Unit) {
    // title + the single back arrow are provided by the top app bar
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 16.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
        Spacer(Modifier.height(6.dp))
        content()
        Spacer(Modifier.height(20.dp))
    }
}

@Composable
internal fun SettingsGroup(title: String, content: @Composable ColumnScope.() -> Unit) {
    // v271 Orion-style section: 28dp container, solid surfaceContainer,
    // title in titleSmall semibold (not uppercase) in the accent tone.
    // One edit here upgrades every settings page at once.
    val compact = LookFeelStore.compactMode.value
    Column(verticalArrangement = Arrangement.spacedBy(if (compact) 3.dp else 6.dp)) {
        Text(title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.primary, modifier = Modifier.padding(start = 16.dp, top = 8.dp, bottom = 4.dp))
        StyledSurface(shape = RoundedCornerShape(28.dp), color = MaterialTheme.colorScheme.surfaceContainer, modifier = Modifier.fillMaxWidth()) {
            Column(Modifier.padding(vertical = if (compact) 2.dp else 4.dp, horizontal = 12.dp), content = content)
        }
    }
}

@Composable
private fun SettingRow(icon: androidx.compose.ui.graphics.vector.ImageVector, tint: Color, title: String, desc: String?, checked: Boolean, onChange: (Boolean) -> Unit) {
    Row(Modifier.fillMaxWidth().padding(vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
        IconChip(icon, tint)
        Spacer(Modifier.width(14.dp))
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.bodyLarge)
            if (desc != null) Text(desc, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Switch(checked = checked, onCheckedChange = onChange)
    }
}

// Dedicated Font & Emoji page (opened from General) — tap a font to apply it app-wide; upload custom fonts; pick an emoji style.
@Composable
private fun FontSettings(ctx: Context) {
    var current by remember { mutableStateOf(FontStore.appFont) }
    val scope = rememberCoroutineScope()
    val fontPicker = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        if (uri != null) {
            val name = FontStore.addCustomFont(ctx, uri)
            if (name != null) { FontStore.chooseFont(name); current = name; Toast.makeText(ctx, "Font added: $name", Toast.LENGTH_SHORT).show() }
            else Toast.makeText(ctx, "Couldn't load that font", Toast.LENGTH_SHORT).show()
        }
    }
    SettingsGroup("Preview") {
        Column(Modifier.fillMaxWidth().padding(vertical = 8.dp)) {
            Text("The quick brown fox 123 😀🎉❤️", fontFamily = FontStore.family(ctx, current), style = MaterialTheme.typography.titleLarge)
            Spacer(Modifier.height(4.dp))
            Text("Tap any font below — it applies across the whole app instantly.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
    SettingsGroup("App font") {
        // v270: Space Grotesk (Orion's default font) — downloads once.
        if (SpaceGroteskFont.NAME !in FontStore.fonts) {
            val dlState = SpaceGroteskFont.state.value
            Row(Modifier.fillMaxWidth().clip(uiShapeFor(12)).clickable {
                if (dlState != "downloading") {
                    SpaceGroteskFont.ensure(ctx) { ok -> if (ok) { FontStore.chooseFont(SpaceGroteskFont.NAME); current = SpaceGroteskFont.NAME } }
                }
            }.padding(horizontal = 6.dp, vertical = 14.dp), verticalAlignment = Alignment.CenterVertically) {
                Text(SpaceGroteskFont.NAME, Modifier.weight(1f), style = MaterialTheme.typography.bodyLarge)
                Text(when (dlState) { "downloading" -> "Downloading…"; "failed" -> "Tap to retry"; else -> "Tap to download" },
                    style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        FontStore.fonts.keys.forEach { name ->
            val fam = FontStore.family(ctx, name)
            Row(Modifier.fillMaxWidth().clip(uiShapeFor(12)).clickable { FontStore.chooseFont(name); current = name }.padding(horizontal = 6.dp, vertical = 14.dp), verticalAlignment = Alignment.CenterVertically) {
                Text(name, Modifier.weight(1f), fontFamily = fam, style = MaterialTheme.typography.bodyLarge)
                if (name == current) AyxIcon(Icons.Filled.CheckCircle, "selected", tint = AYX_GREEN)
            }
        }
        Spacer(Modifier.height(6.dp))
        OutlinedButton(onClick = { fontPicker.launch("*/*") }, modifier = Modifier.fillMaxWidth()) {
            AyxIcon(Icons.Filled.Add, null, modifier = Modifier.size(18.dp)); Spacer(Modifier.width(8.dp)); Text("Upload custom font (.ttf / .otf)")
        }
    }
}

// Dedicated Emoji page — download an emoji style and apply it app-wide (instantly).
@Composable
private fun EmojiSettings(ctx: Context) {
    val scope = rememberCoroutineScope()
    SettingsGroup("Preview") {
        Column(Modifier.fillMaxWidth().padding(vertical = 8.dp)) {
            Text("😀 😂 ❤️ 👍 🙏 🎉 🔥 ✨ 😎 🥳", style = MaterialTheme.typography.headlineSmall)
            Spacer(Modifier.height(4.dp))
            Text("Pick a style — it downloads once, then applies across the whole app.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
    SettingsGroup("Emoji style") {
        EmojiStylePicker(ctx, scope)
    }
}

@Composable
private fun EmojiStylePicker(ctx: Context, scope: CoroutineScope) {
    var selected by remember { mutableStateOf(EmojiStore.selected) }
    var downloading by remember { mutableStateOf<String?>(null) }
    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(2.dp)) {
        EmojiStyleRow("System default", "Your phone's built-in emoji", selected == EmojiStore.SYSTEM, true, false) {
            EmojiStore.choose(EmojiStore.SYSTEM); selected = EmojiStore.SYSTEM
            Toast.makeText(ctx, "System emoji restored", Toast.LENGTH_SHORT).show()
        }
        EmojiStore.styles.forEach { st ->
            val have = EmojiStore.isDownloaded(ctx, st.key)
            EmojiStyleRow(st.name, if (have) "Downloaded · tap to apply" else "Tap to download & apply", selected == st.name, have, downloading == st.name) {
                if (downloading != null) return@EmojiStyleRow
                if (have) {
                    EmojiStore.choose(st.name); selected = st.name
                    if (EmojiStore.activeFont(ctx) == null) Toast.makeText(ctx, "Couldn't load this emoji font — re-download it", Toast.LENGTH_LONG).show() else
                    Toast.makeText(ctx, "${st.name} emoji applied", Toast.LENGTH_SHORT).show()
                } else {
                    downloading = st.name
                    scope.launch {
                        val err = EmojiStore.download(ctx, st)
                        downloading = null
                        if (err == null) { EmojiStore.choose(st.name); selected = st.name; Toast.makeText(ctx, "${st.name} downloaded & applied", Toast.LENGTH_LONG).show() }
                        else Toast.makeText(ctx, "Download failed: $err", Toast.LENGTH_LONG).show()
                    }
                }
            }
        }
        Text("Saved to Download/WhatsAyX/fonts/emoji · applies instantly (Android 10+).", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(top = 4.dp, start = 2.dp))
    }
}

@Composable
private fun EmojiStyleRow(name: String, sub: String, selectedNow: Boolean, downloaded: Boolean, loading: Boolean, onClick: () -> Unit) {
    Row(Modifier.fillMaxWidth().clip(uiShapeFor(12)).clickable(enabled = !loading) { onClick() }.padding(horizontal = 8.dp, vertical = 12.dp), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text(name, style = MaterialTheme.typography.bodyLarge)
            Text(sub, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        when {
            loading -> CircularProgressIndicator(Modifier.size(22.dp), color = AYX_GREEN, strokeWidth = 2.5.dp)
            selectedNow -> AyxIcon(Icons.Filled.CheckCircle, "selected", tint = AYX_GREEN)
            downloaded -> AyxIcon(Icons.Filled.CheckCircle, "downloaded", tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.35f))
            else -> AyxIcon(Icons.Filled.Download, "download", tint = IOS_BLUE)
        }
    }
}

@Composable
private fun GeneralSettings(settings: GatewayClient.Settings, onToggle: (JSONObject) -> Unit) {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    var refreshTick by remember { mutableStateOf(0) }
    var confirmClearData by remember { mutableStateOf(false) }
    var busy by remember { mutableStateOf(false) }
    val mediaSize = remember(refreshTick) { AppStorage.mediaSize(ctx) }
    val cacheSize = remember(refreshTick) { AppStorage.cacheSize(ctx) }

    SettingsGroup("Online & Privacy") {
        SettingRow(Icons.Filled.Bolt, CAT_GENERAL, "Always online", "Keep showing online", settings.alwaysOnline) { onToggle(JSONObject().put("alwaysOnline", it)) }
        SettingRow(Icons.Filled.CloudOff, Color(0xFFFF7EB6), "Freeze last seen", "Never broadcast online (overrides Always online)", settings.stayOffline) { onToggle(JSONObject().put("stayOffline", it)) }
        SettingRow(Icons.Filled.Bolt, Color(0xFF4DD0C4), "Human-like presence", "For each AI reply: read it, come online + type, reply, then go back offline", settings.aiPresenceFlow) { onToggle(JSONObject().put("aiPresenceFlow", it)) }
        SettingRow(Icons.Filled.RemoveRedEye, Color(0xFF82AAFF), "Hide status view", "Don't show senders you saw their status", settings.hideStatusRead) { onToggle(JSONObject().put("hideStatusRead", it)) }
    }
    SettingsGroup("Messages & Media") {
        SettingRow(Icons.Filled.DoneAll, CAT_WALLPAPER, "Auto-read messages", "Mark incoming chats as read", settings.autoRead) { onToggle(JSONObject().put("autoRead", it)) }
        SettingRow(Icons.Filled.PermMedia, CAT_AUTOREPLY, "Save media", "Download incoming photos/videos (needed for view, deleted media)", settings.saveMedia) { onToggle(JSONObject().put("saveMedia", it)) }
        SettingRow(Icons.AutoMirrored.Filled.ArrowForward, CAT_AI, "Forwarded tag", "Show the \"Forwarded\" label on forwarded messages", ChatStyle.showForwardTag.value) { ChatStyle.setShowForwardTag(it) }
    }
    SettingsGroup("Background & battery") {
        SettingRow(Icons.Filled.CloudOff, CAT_AI, "Run in background", "Auto-restart the gateway after a reboot / app update. No notification is shown by this switch.", ChatStyle.runBackground.value) { ChatStyle.setRunBackground(it) }
        var keepAliveOn by remember { mutableStateOf(AyxKeepAlive.enabled(ctx)) }
        SettingRow(Icons.Filled.Notifications, WARN_AMBER, "Keep connected (silent notification)", "Android freezes / kills background apps, which drops the connection. ON = a minimised, silent notification keeps it alive (the only reliable way). OFF = no notification, but the connection can drop in the background.", keepAliveOn) { keepAliveOn = it; AyxKeepAlive.setEnabled(ctx, it) }
        var showDiag by remember { mutableStateOf(false) }
        ActionRow(Icons.Filled.Info, CAT_GENERAL, "Connection diagnostics", "Why did Android stop the app? Battery state, process-exit history and gateway status (copyable)") { showDiag = true }
        if (showDiag) AyxDiagDialog { showDiag = false }
        ActionRow(Icons.Filled.Bolt, WARN_AMBER, "Allow battery (no optimization)", "Keep the gateway alive in the background") {
            runCatching {
                val i = Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS, Uri.parse("package:" + ctx.packageName)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                ctx.startActivity(i)
            }.onFailure { runCatching { ctx.startActivity(Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) } }
        }
        ActionRow(Icons.Filled.Settings, CAT_GENERAL, "Allow app to open / autostart", "Open app settings to enable autostart & background") {
            runCatching {
                ctx.startActivity(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:" + ctx.packageName)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
            }
        }
    }
    SettingsGroup("Storage & data") {
        StorageRow(Icons.Filled.PermMedia, CAT_AUTOREPLY, "Downloaded media", AppStorage.fmtSize(mediaSize), enabled = !busy) {
            busy = true
            scope.launch {
                runCatching { GatewayClient.clearCache() }
                AppStorage.clearCacheLocal(ctx); refreshTick++; busy = false
                Toast.makeText(ctx, "Media cache cleared", Toast.LENGTH_SHORT).show()
            }
        }
        StorageRow(Icons.Filled.Storage, CAT_AI, "Cache", AppStorage.fmtSize(cacheSize), enabled = !busy) {
            AppStorage.clearCacheLocal(ctx); refreshTick++
            Toast.makeText(ctx, "Cache cleared", Toast.LENGTH_SHORT).show()
        }
        ActionRow(Icons.Filled.DeleteSweep, OK_GREEN, "Clear cache", "Free space — keeps chats, settings and your login") {
            busy = true
            scope.launch {
                runCatching { GatewayClient.clearCache() }
                AppStorage.clearCacheLocal(ctx); refreshTick++; busy = false
                Toast.makeText(ctx, "Cache cleared", Toast.LENGTH_SHORT).show()
            }
        }
        ActionRow(Icons.Filled.Delete, ERR_RED, "Clear app data", "Removes everything local — you'll need to link again") { confirmClearData = true }
    }

    if (confirmClearData) {
        AlertDialog(
            onDismissRequest = { confirmClearData = false },
            containerColor = dialogBg(),
            shape = uiShapeFor(24),
            icon = { AyxIcon(Icons.Filled.Delete, null, tint = ERR_RED) },
            title = { Text("Clear app data?") },
            text = {
                Text("This removes WhatsAyX local data — chats, statuses, cached media, names, wallpaper, settings and the login/session. Your account is not deleted, but you'll need to link this device again with QR or pairing code. The app will restart.",
                    style = MaterialTheme.typography.bodyMedium)
            },
            confirmButton = {
                TextButton(onClick = {
                    confirmClearData = false
                    scope.launch {
                        runCatching { GatewayClient.clearData() }
                        AppStorage.clearDataLocal(ctx)
                        Toast.makeText(ctx, "Data cleared — restarting", Toast.LENGTH_SHORT).show()
                        delay(700)
                        val i = ctx.packageManager.getLaunchIntentForPackage(ctx.packageName)
                        i?.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK)
                        if (i != null) ctx.startActivity(i)
                        Runtime.getRuntime().exit(0)
                    }
                }) { Text("Clear Data", color = ERR_RED) }
            },
            dismissButton = { TextButton(onClick = { confirmClearData = false }) { Text("Cancel") } }
        )
    }
}

// storage category row: icon, title, size on the right + a trash button
@Composable
private fun StorageRow(icon: androidx.compose.ui.graphics.vector.ImageVector, tint: Color, title: String, size: String, enabled: Boolean, onClean: () -> Unit) {
    Row(Modifier.fillMaxWidth().padding(vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
        IconChip(icon, tint)
        Spacer(Modifier.width(14.dp))
        Text(title, Modifier.weight(1f), style = MaterialTheme.typography.bodyLarge)
        Text(size, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        IconButton(onClick = onClean, enabled = enabled) { AyxIcon(Icons.Filled.DeleteOutline, "clean", tint = MaterialTheme.colorScheme.onSurfaceVariant) }
    }
}

// tappable settings row (opens something) — same look as SettingRow but with a chevron
@Composable
private fun ActionRow(icon: androidx.compose.ui.graphics.vector.ImageVector, tint: Color, title: String, desc: String?, onClick: () -> Unit) {
    Row(Modifier.fillMaxWidth().clip(uiShapeFor(14)).clickable { onClick() }.padding(vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
        IconChip(icon, tint)
        Spacer(Modifier.width(14.dp))
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.bodyLarge)
            if (desc != null) Text(desc, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        AyxIcon(Icons.AutoMirrored.Filled.KeyboardArrowRight, null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
private fun EmptyState(icon: androidx.compose.ui.graphics.vector.ImageVector, title: String, desc: String) {
    Column(Modifier.fillMaxWidth().padding(vertical = 26.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Box(Modifier.size(56.dp).clip(uiShapeFor(16)).background(MaterialTheme.colorScheme.onSurface.copy(alpha = 0.06f)), contentAlignment = Alignment.Center) {
            AyxIcon(icon, null, tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(26.dp))
        }
        Text(title, style = MaterialTheme.typography.titleSmall)
        Text(desc, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = TextAlign.Center)
    }
}

// v234: Broadcast — JSON-based bulk messaging with per-message timer.
// Unlimited. Messages are hidden from chat list
// (ChatFlags.hidden) — double-tap the WhatsAyX title to reveal.
// v289: the send loop lives in BroadcastService (foreground service) so
// sending survives Back / app-close. BroadcastItem + parseBroadcastJson
// moved to BroadcastService.kt.

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun BroadcastScreen(ctx: Context) {
    var jsonInput by remember { mutableStateOf("") }
    var messageText by remember { mutableStateOf("") }
    var timerSecs by remember { mutableStateOf(30) }
    var customTimer by remember { mutableStateOf("") }
    var showCustom by remember { mutableStateOf(false) }
    var errorMsg by remember { mutableStateOf<String?>(null) }
    var showPrompt by remember { mutableStateOf(false) }
    // v289: progress comes from the foreground service, so it keeps
    // updating on screen and survives the screen being closed.
    val progress by BroadcastState.progress.collectAsState()
    val sending = progress.sending
    val sentCount = progress.sent
    val failedCount = progress.failed
    val totalCount = progress.total
    // v289: upload a .json file instead of pasting.
    val filePicker = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        try {
            val text = ctx.contentResolver.openInputStream(uri)?.bufferedReader()?.readText().orEmpty()
            if (text.isBlank()) errorMsg = "Could not read that file"
            else { jsonInput = text; errorMsg = null }
        } catch (e: Exception) {
            errorMsg = "Could not read that file"
        }
    }

    // v289: English only — the AI asks for the numbers file first, then the
    // message (typed by the user), then outputs the JSON. The AI must also
    // always reply in English.
    val aiPrompt = remember {
        """You are a WhatsApp broadcast JSON builder. Always communicate in English — ask your questions in English and write any notes in English.

Follow these steps in this exact order:
Step 1: Ask me to share the phone numbers. Say: "Please share the numbers file (JSON, VCF, or any other file format with phone numbers)."
Step 2: After I send the numbers file, ask me: "What message should I send?"
Step 3: I will type the message myself.
Step 4: Build the broadcast JSON and output ONLY the JSON array. No extra text, no explanation.

Format (exactly like this):
[
  {"phone": "919876543210", "message": "Hello! This is my message."},
  {"phone": "918765432109", "message": "Hi! Another message."}
]
Rules:
- phone must include the country code (91 for India), without +
- Every entry must have both "phone" and "message"
- Use the same message I typed for every number
- Output ONLY the JSON array, no extra text"""
    }

    Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        // AI Prompt section
        StyledSurface(shape = uiShapeFor(16), color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f)) {
            Column(Modifier.padding(14.dp)) {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Text("AI Prompt", fontWeight = FontWeight.SemiBold, style = MaterialTheme.typography.titleSmall)
                    TextButton(onClick = {
                        val cm = ctx.getSystemService(Context.CLIPBOARD_SERVICE) as android.content.ClipboardManager
                        cm.setPrimaryClip(android.content.ClipData.newPlainText("Broadcast Prompt", aiPrompt))
                        android.widget.Toast.makeText(ctx, "Prompt copied!", android.widget.Toast.LENGTH_SHORT).show()
                    }) { Text("Copy") }
                }
                Text("Copy this prompt and send it to any AI. The AI will first ask for your numbers file, then ask what message to send — type the message yourself and the AI will build the JSON. Then paste or upload the JSON here.",
                    style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                if (showPrompt) {
                    Spacer(Modifier.height(8.dp))
                    Text(aiPrompt, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.background(MaterialTheme.colorScheme.surface.copy(alpha = 0.5f), uiShapeFor(8)).padding(8.dp))
                }
                TextButton(onClick = { showPrompt = !showPrompt }) {
                    Text(if (showPrompt) "Hide prompt" else "Show prompt")
                }
            }
        }

        // JSON input
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            Text("Paste JSON here:", fontWeight = FontWeight.SemiBold, style = MaterialTheme.typography.titleSmall)
            TextButton(onClick = { filePicker.launch("*/*") }) { Text("Upload JSON file") }
        }
        androidx.compose.foundation.layout.Box(
            Modifier.fillMaxWidth().height(180.dp)
                .background(MaterialTheme.colorScheme.surface, uiShapeFor(12))
                .padding(4.dp)
        ) {
            androidx.compose.foundation.text.BasicTextField(
                value = jsonInput,
                onValueChange = { jsonInput = it },
                modifier = Modifier.fillMaxSize().padding(8.dp),
                textStyle = MaterialTheme.typography.bodySmall.copy(color = MaterialTheme.colorScheme.onSurface),
            )
            if (jsonInput.isEmpty()) {
                Text("[\n  {\"phone\": \"919876543210\", \"message\": \"Hello\"},\n  ...\n]",
                    style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f),
                    modifier = Modifier.padding(12.dp))
            }
        }

        // v289: type the message here — it goes to every number (same message to all),
        // overriding any per-entry message in the JSON.
        Text("Message (same for all numbers):", fontWeight = FontWeight.SemiBold, style = MaterialTheme.typography.titleSmall)
        OutlinedTextField(
            value = messageText,
            onValueChange = { messageText = it },
            placeholder = { Text("Type the message to send to everyone…") },
            modifier = Modifier.fillMaxWidth(),
            maxLines = 4
        )

        // Timer selector
        Text("Delay between messages:", fontWeight = FontWeight.SemiBold, style = MaterialTheme.typography.titleSmall)
        val timers = listOf(10 to "10s", 30 to "30s", 60 to "1m", 120 to "2m", 300 to "5m", 600 to "10m", 1800 to "30m")
        androidx.compose.foundation.layout.FlowRow(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            timers.forEach { (secs, label) ->
                FilterChip(
                    selected = timerSecs == secs && !showCustom,
                    onClick = { timerSecs = secs; showCustom = false },
                    label = { Text(label) }
                )
            }
            FilterChip(
                selected = showCustom,
                onClick = { showCustom = true },
                label = { Text("Custom") }
            )
        }
        if (showCustom) {
            OutlinedTextField(
                value = customTimer,
                onValueChange = { customTimer = it.filter { c -> c.isDigit() } },
                label = { Text("Seconds") },
                singleLine = true,
                keyboardOptions = androidx.compose.foundation.text.KeyboardOptions(keyboardType = androidx.compose.ui.text.input.KeyboardType.Number),
                modifier = Modifier.fillMaxWidth()
            )
        }

        errorMsg?.let {
            Text(it, color = ERR_RED, style = MaterialTheme.typography.bodySmall)
        }

        // Progress
        if (sending || totalCount > 0) {
            StyledSurface(shape = uiShapeFor(16), color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f)) {
                Column(Modifier.padding(14.dp)) {
                    if (sending) {
                        LinearProgressIndicator(modifier = Modifier.fillMaxWidth(), color = AYX_GREEN)
                        Spacer(Modifier.height(8.dp))
                    }
                    Text("Sent: $sentCount / $totalCount", style = MaterialTheme.typography.bodyMedium)
                    if (failedCount > 0) {
                        Text("Failed: $failedCount", color = ERR_RED, style = MaterialTheme.typography.bodyMedium)
                    }
                }
            }
        }

        // Send button
        Button(
            onClick = {
                errorMsg = null
                val items = buildBroadcastItems(jsonInput, messageText)
                val effectiveTimer = if (showCustom) (customTimer.toIntOrNull() ?: 0) else timerSecs
                when {
                    items.isEmpty() -> errorMsg = "No valid entries found in JSON"
                    effectiveTimer <= 0 -> errorMsg = "Please set a valid timer"
                    // v289: the send loop lives in a foreground service, so it
                    // keeps going after Back / app-close.
                    else -> BroadcastService.start(ctx, items, effectiveTimer)
                }
            },
            enabled = !sending && jsonInput.isNotBlank(),
            modifier = Modifier.fillMaxWidth()
        ) {
            Text(if (sending) "Sending..." else "Start Broadcast")
        }

        Spacer(Modifier.height(8.dp))
        Text("Broadcast messages are hidden from the chat list. Double-tap the WhatsAyX title to reveal them.",
            style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

// v289: parseBroadcastJson + buildBroadcastItems moved to BroadcastService.kt.

@Composable
private fun AutoReplySection(settings: GatewayClient.Settings, onToggle: (JSONObject) -> Unit, onRules: (List<GatewayClient.Rule>) -> Unit) {
    var match by remember { mutableStateOf("") }
    var reply by remember { mutableStateOf("") }
    var mode by remember { mutableStateOf("contains") }
    SettingsGroup("Automatic replies") {
        SettingRow(Icons.Filled.QuestionAnswer, CAT_AUTOREPLY, "Auto-reply enabled", "Reply automatically to incoming messages", settings.autoReplyEnabled) { onToggle(JSONObject().put("autoReplyEnabled", it)) }
    }
    Text("RULES", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary, modifier = Modifier.padding(start = 6.dp))
    if (settings.rules.isEmpty()) {
        EmptyState(Icons.Filled.QuestionAnswer, "No auto-reply rules", "Create a keyword rule to automatically respond to messages.")
    } else {
        settings.rules.forEachIndexed { i, r ->
            StyledSurface(shape = uiShapeFor(16), color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.38f), modifier = Modifier.fillMaxWidth()) {
                Row(Modifier.padding(14.dp).fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(r.match, style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f, false))
                            Spacer(Modifier.width(8.dp))
                            Surface(shape = uiShapeFor(8), color = CAT_AUTOREPLY.copy(alpha = 0.18f)) {
                                Text(r.mode, style = MaterialTheme.typography.labelSmall, color = CAT_AUTOREPLY, modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp))
                            }
                        }
                        Text("→ " + r.reply, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 2, overflow = TextOverflow.Ellipsis)
                    }
                    IconButton(onClick = { onRules(settings.rules.toMutableList().also { it.removeAt(i) }) }) { AyxIcon(Icons.Filled.Delete, "delete", tint = ERR_RED) }
                }
            }
        }
    }
    StyledSurface(shape = uiShapeFor(20), color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.38f), modifier = Modifier.fillMaxWidth()) {
        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text("New rule", style = MaterialTheme.typography.titleSmall)
            OutlinedTextField(match, { match = it }, label = { Text("If message contains…") }, singleLine = true, shape = uiShapeFor(14), modifier = Modifier.fillMaxWidth())
            OutlinedTextField(reply, { reply = it }, label = { Text("Reply with…") }, shape = uiShapeFor(14), modifier = Modifier.fillMaxWidth())
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf("contains", "exact", "starts").forEach { md ->
                    FilterChip(selected = mode == md, onClick = { mode = md }, label = { Text(md) })
                }
            }
            Button(onClick = { if (match.isNotBlank() && reply.isNotBlank()) { onRules(settings.rules + GatewayClient.Rule(match.trim(), reply.trim(), mode)); match = ""; reply = "" } },
                enabled = match.isNotBlank() && reply.isNotBlank(), modifier = Modifier.fillMaxWidth()) { Text("Add rule") }
        }
    }
}

@Composable
private fun AiSettings(settings: GatewayClient.Settings, onToggle: (JSONObject) -> Unit, messages: List<GatewayClient.Msg>, dpCache: MutableMap<String, ImageBitmap?>, onOpenImageAi: () -> Unit, onOpenMemory: () -> Unit) {
    val ctx = LocalContext.current
    var showExcludePicker by remember { mutableStateOf(false) }
    fun setExcludes(list: List<String>) { onToggle(JSONObject().put("aiExcludeJids", org.json.JSONArray(list.distinct()))) }

    Text("Powered by Groq AI", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.primary, modifier = Modifier.padding(start = 6.dp))

    // MAIN box — the three reply types + group
    SettingsGroup("Replies") {
        SettingRow(Icons.Filled.AutoAwesome, CAT_AI, "AI reply (master)", "Master switch — OFF stops ALL AI replies (text, image, voice, groups). Keyword rules still work", settings.aiReplyEnabled) { onToggle(JSONObject().put("aiReplyEnabled", it)) }
        SettingRow(Icons.Filled.Image, Color(0xFFFFB26B), "Image reply", "AI looks at incoming images (vision) then swipe-replies", settings.aiReplyImage) { onToggle(JSONObject().put("aiReplyImage", it)) }
        SettingRow(Icons.Filled.QuestionAnswer, Color(0xFFB69DF8), "Group AI reply", "Answer greetings/questions in groups (max 10/day); /ai works anytime", settings.groupAiEnabled) { onToggle(JSONObject().put("groupAiEnabled", it)) }
        Text("Image replies come as a swipe-left quote on the exact message. Voice note reply is now in \"AI Voice\" settings.",
            style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(start = 2.dp, top = 2.dp, bottom = 6.dp))
    }

    // Image AI + AI Memory — each opens its own page
    SettingsGroup("AI tools") {
        ActionRow(Icons.Filled.Image, Color(0xFFFFB26B), "Image AI", "Vision provider, auto-fallback, OCR & API keys") { onOpenImageAi() }
        ActionRow(Icons.Filled.Memory, CAT_AI, "AI Memory", "Har contact ki chat history, naam & language") { onOpenMemory() }
    }

    // Chat Forward — send real conversation context to the AI (cf.kt)
    ChatForwardSettings(settings, onToggle)

    // Custom commands
    SettingsGroup("Commands") {
        SettingRow(Icons.Filled.Terminal, Color(0xFFB69DF8), "Enable /create, /prompt & /voice", "/create <text> → image · /prompt on an image → its prompt · /voice <text> → voice note", settings.aiCommandsEnabled) { onToggle(JSONObject().put("aiCommandsEnabled", it)) }
    }

    // Reply language — pick ONE language so the AI stops mixing Hindi/Bangla
    SettingsGroup("Reply language") {
        Text("Pick one language — the AI replies only in it (stops Hindi/Bangla mixing). \"Auto\" mirrors the sender's language.",
            style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(vertical = 4.dp))
        LanguageSelector(settings.aiLangMode) {
            onToggle(JSONObject().put("aiLangMode", it))
            Toast.makeText(ctx, "Reply language: " + it, Toast.LENGTH_SHORT).show()
        }
        if (settings.aiLangMode == "custom") {
            var lang by remember(settings.aiReplyLang) { mutableStateOf(settings.aiReplyLang) }
            Spacer(Modifier.height(8.dp))
            OutlinedTextField(lang, { lang = it }, placeholder = { Text("e.g. Reply only in Roman Bangla, English letters") },
                shape = uiShapeFor(14), modifier = Modifier.fillMaxWidth())
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                FilledTonalButton(onClick = { onToggle(JSONObject().put("aiReplyLang", lang.trim())); Toast.makeText(ctx, "Language saved", Toast.LENGTH_SHORT).show() }) { Text("Save") }
            }
        }
        // v215: First-time AI language selector as WhatsApp Business-style message template (user order).
        // NOT a dialog — looks like the business template messages (e.g. Airtel bank).
        // Shows once: English, Bangla, Hindi + "More languages". After selection, never shows again.
        val langCtx = LocalContext.current
        val langPrefs = remember { langCtx.getSharedPreferences("ayx_ai_lang", Context.MODE_PRIVATE) }
        var showLangWelcome by remember { mutableStateOf(!langPrefs.getBoolean("done", false)) }
        var showMoreLangs by remember { mutableStateOf(false) }
        fun pickLang(label: String, value: String) {
            onToggle(JSONObject().put("aiReplyLang", value))
            langPrefs.edit().putBoolean("done", true).apply()
            showLangWelcome = false
            showMoreLangs = false
            Toast.makeText(langCtx, "AI will reply in $label", Toast.LENGTH_SHORT).show()
        }
        if (showLangWelcome && !showMoreLangs) {
            // v220: Heyo/WhatsApp Business template style — like official business API messages.
            // Light card, header + body + footer, divider-separated buttons.
            Card(
                shape = uiShapeFor(12),
                colors = CardDefaults.cardColors(containerColor = Color(0xFFF0F2F5)),
                elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
                modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp)
            ) {
                Column(Modifier.fillMaxWidth()) {
                    // Body
                    Column(Modifier.padding(12.dp)) {
                        Text(
                            "Welcome to AI Reply",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            color = Color(0xFF111B21)
                        )
                        Spacer(Modifier.height(4.dp))
                        Text(
                            "Please select your preferred language for AI replies. You can change this anytime in settings.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = Color(0xFF111B21)
                        )
                        Spacer(Modifier.height(4.dp))
                        Text(
                            "AyX Business",
                            style = MaterialTheme.typography.bodySmall,
                            color = Color(0xFF667781)
                        )
                    }
                    // Buttons — WhatsApp Business style (blue, centered, dividers)
                    listOf("English", "Bangla", "Hindi").forEachIndexed { i, label ->
                        if (i > 0) HorizontalDivider(color = Color(0xFFD1D7DB), thickness = 0.5.dp)
                        else HorizontalDivider(color = Color(0xFFD1D7DB), thickness = 0.5.dp)
                        Row(
                            Modifier.fillMaxWidth()
                                .clickable { pickLang(label, label) }
                                .padding(vertical = 10.dp),
                            horizontalArrangement = Arrangement.Center
                        ) {
                            Text(
                                label,
                                color = Color(0xFF00A884),
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.Normal
                            )
                        }
                    }
                    HorizontalDivider(color = Color(0xFFD1D7DB), thickness = 0.5.dp)
                    Row(
                        Modifier.fillMaxWidth()
                            .clickable { showMoreLangs = true }
                            .padding(vertical = 10.dp),
                        horizontalArrangement = Arrangement.Center
                    ) {
                        Text(
                            "More languages",
                            color = Color(0xFF00A884),
                            style = MaterialTheme.typography.bodyMedium
                        )
                    }
                }
            }
        }
        if (showMoreLangs) {
            // v220: More languages — Heyo business template style.
            Card(
                shape = uiShapeFor(12),
                colors = CardDefaults.cardColors(containerColor = Color(0xFFF0F2F5)),
                elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
                modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp)
            ) {
                Column(Modifier.fillMaxWidth()) {
                    Column(Modifier.padding(12.dp)) {
                        Text(
                            "Select Language",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            color = Color(0xFF111B21)
                        )
                        Spacer(Modifier.height(2.dp))
                        Text(
                            "AyX Business",
                            style = MaterialTheme.typography.bodySmall,
                            color = Color(0xFF667781)
                        )
                    }
                    listOf("Spanish", "French", "German", "Arabic", "Portuguese", "Russian",
                        "Japanese", "Korean", "Chinese", "Turkish", "Urdu", "Tamil", "Telugu").forEach { lang ->
                        HorizontalDivider(color = Color(0xFFD1D7DB), thickness = 0.5.dp)
                        Row(
                            Modifier.fillMaxWidth()
                                .clickable { pickLang(lang, lang) }
                                .padding(vertical = 10.dp),
                            horizontalArrangement = Arrangement.Center
                        ) {
                            Text(lang, color = Color(0xFF00A884), style = MaterialTheme.typography.bodyMedium)
                        }
                    }
                    HorizontalDivider(color = Color(0xFFD1D7DB), thickness = 0.5.dp)
                    Row(
                        Modifier.fillMaxWidth()
                            .clickable { showMoreLangs = false }
                            .padding(vertical = 10.dp),
                        horizontalArrangement = Arrangement.Center
                    ) {
                        Text("Back", color = Color(0xFF667781), style = MaterialTheme.typography.bodyMedium)
                    }
                }
            }
        }
    }

    // v217: Template image setting deferred (compile issue) — TLS + DP fixes only

    // Exclude list — chats where NO auto-reply / AI reply is sent ("reply nothing to this person")
    SettingsGroup("Don't reply to these chats") {
        if (settings.aiExcludeJids.isEmpty()) {
            Text("Add chats here to stop AI (and keyword auto-reply) from replying to them.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(vertical = 8.dp))
        } else {
            settings.aiExcludeJids.forEach { jid ->
                Row(Modifier.fillMaxWidth().padding(vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                    Avatar(jid, chatTitleOf(messages, jid), dpCache, 38.dp)
                    Spacer(Modifier.width(12.dp))
                    Text(chatTitleOf(messages, jid), Modifier.weight(1f), style = MaterialTheme.typography.bodyLarge, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    IconButton(onClick = { setExcludes(settings.aiExcludeJids - jid) }) { AyxIcon(Icons.Filled.Close, "remove", tint = AYX_RED) }
                }
            }
        }
        ActionRow(Icons.Filled.Add, CAT_AI, "Add chat to exclude", "Pick chats AI must not reply to") { showExcludePicker = true }
    }

    if (showExcludePicker) {
        ForwardPicker(messages, dpCache, onDismiss = { showExcludePicker = false },
            onForward = { sel -> setExcludes(settings.aiExcludeJids + sel); showExcludePicker = false },
            title = "Exclude chats", action = "Exclude")
    }

    var url by remember { mutableStateOf(settings.aiApiUrl) }
    var key by remember { mutableStateOf(settings.aiApiKey) }
    var model by remember { mutableStateOf(settings.aiModel) }
    var sys by remember { mutableStateOf(settings.aiSystemPrompt) }
    var showKey by remember { mutableStateOf(false) }
    fun saveApi() {
        onToggle(JSONObject().put("aiApiUrl", url.trim()).put("aiApiKey", key.trim()).put("aiModel", model.trim())
            .put("aiSystemPrompt", sys))
        // v168: keep the app-side encrypted copy (AiKeyStore) in sync for the
        // features that call the AI directly (Reschedule, lyrics fallback) —
        // the gateway returns only a mask since v167. save() itself ignores
        // blanks and masks, so an untouched (masked) field can't corrupt it.
        AiKeyStore.save(ctx, key)
        Toast.makeText(ctx, "AI settings saved", Toast.LENGTH_SHORT).show()
    }
    StyledSurface(shape = uiShapeFor(20), color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.38f), modifier = Modifier.fillMaxWidth()) {
        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            // header row: title left, Save button on the right
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text("API configuration (text/voice)", style = MaterialTheme.typography.titleSmall, modifier = Modifier.weight(1f))
                FilledTonalButton(onClick = { saveApi() }) { Text("Save") }
            }
            LinkRow(Icons.Filled.Language, Color(0xFF4DD07A), "Get Groq key", "console.groq.com → tap to create key") { openUrl(ctx, "https://console.groq.com/keys") }
            OutlinedTextField(url, { url = it }, label = { Text("API URL (text/voice)") }, singleLine = true, shape = uiShapeFor(14), modifier = Modifier.fillMaxWidth())
            OutlinedTextField(key, { key = it }, label = { Text("API key") }, singleLine = true, shape = uiShapeFor(14),
                visualTransformation = if (showKey) VisualTransformation.None else PasswordVisualTransformation(),
                trailingIcon = { IconButton(onClick = { showKey = !showKey }) { AyxIcon(if (showKey) Icons.Filled.VisibilityOff else Icons.Filled.Visibility, "toggle key") } },
                modifier = Modifier.fillMaxWidth())
            // v168: explicit key removal. Since v167 a blank field on save
            // means "keep the stored key", so removal needs its own signal:
            // "aiApiKeyClear": true tells the gateway to wipe the stored key,
            // and the app-side encrypted copy (AiKeyStore) is wiped with it.
            if (key.isNotBlank()) {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                    TextButton(onClick = {
                        onToggle(JSONObject().put("aiApiKey", "").put("aiApiKeyClear", true))
                        AiKeyStore.clear(ctx)
                        key = ""
                        Toast.makeText(ctx, "API key removed", Toast.LENGTH_SHORT).show()
                    }) { Text("Remove key", color = AYX_RED) }
                }
            }
            OutlinedTextField(model, { model = it }, label = { Text("Model (text)") }, singleLine = true, shape = uiShapeFor(14), modifier = Modifier.fillMaxWidth())
            OutlinedTextField(sys, { sys = it }, label = { Text("System prompt (optional)") }, shape = uiShapeFor(14), modifier = Modifier.fillMaxWidth())
        }
    }

    // AI Lyrics — multiple API configs with automatic failover (tried IN ORDER).
    SettingsGroup("AI Lyrics") {
        AiLyricsSettings(settings, onToggle)
    }

    // AI image edit (OpenRouter) — client-side key used by the status editor's AI Edit.
    SettingsGroup("AI image edit") {
        AiSettingsFields(ctx, dark = false, onSaved = {})
    }
}

/**
 * v171 — "Drive Backup" section (v173: moved out of Settings → AI
 * Assistant into its own top-level Settings → Sync page, directly
 * above About — same composable, same wiring). WhatsApp-style: add a Google account
 * ONCE and backups go straight to an "AyX Backup" folder in that
 * account's Drive — no folder picking, ever (this replaces v170's SAF
 * folder picker; backups left in a manually picked folder are simply
 * superseded). Backs up SETTINGS ONLY — API keys + custom prompts,
 * AES-256-GCM encrypted on-device, key file kept beside the backup in
 * Drive (no password, by the user's choice). Login/session data is
 * never part of it. All heavy work runs on IO via [DriveBackup]; this
 * composable only holds display state. Sign-in failures land as calm
 * status-line notes, never crashes (see [GoogleDriveAuth]).
 */
@Composable
private fun DriveBackupSection() {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    var status by remember { mutableStateOf(DriveBackup.status(ctx)) }
    var busy by remember { mutableStateOf(false) }
    var note by remember { mutableStateOf<String?>(null) }
    var sessionNote by remember { mutableStateOf<String?>(null) }
    var restorePeek by remember { mutableStateOf<DriveBackup.Peek?>(null) }
    var accountOpen by remember { mutableStateOf(false) }

    fun refresh() { status = DriveBackup.status(ctx) }

    val signInLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) { result ->
        runCatching { GoogleDriveAuth.accountFromResult(result.data) }
            .onSuccess { email ->
                DriveBackup.setAccount(ctx, email)
                note = if (GoogleDriveAuth.hasDrivePermission(ctx))
                    "Google account added — backups now go straight to your Drive."
                else
                    "Account added, but Drive access wasn't allowed — tap “Google account” and allow Drive."
            }
            .onFailure { note = it.message ?: "Sign-in failed — please try again." }
        refresh()
    }

    fun launchSignIn() {
        val problem = GoogleDriveAuth.playServicesProblem(ctx)
        if (problem != null) {
            note = problem
            return
        }
        runCatching { signInLauncher.launch(GoogleDriveAuth.client(ctx).signInIntent) }
            .onFailure { note = GoogleDriveAuth.MSG_SETUP_PENDING }
    }

    /** Backup/Restore gate: signed out → explain, then start sign-in. */
    fun needsSignIn(): Boolean {
        if (status.accountEmail == null) {
            note = "Add your Google account first — one sign-in, then backups go straight to Drive."
            launchSignIn()
            return true
        }
        // Account recorded but Drive scope missing (or the Play-services
        // sign-in state is gone while the stored email lingers): the old
        // code let Backup taps fall through to a "sign in again" message
        // while tapping "Google account" only opened the account dialog
        // (Sign out / Switch / Cancel — no re-consent) — a stuck loop
        // with no way to re-allow Drive. Re-run sign-in instead, so the
        // consent screen (with the Drive scope) appears again.
        if (!GoogleDriveAuth.hasDrivePermission(ctx)) {
            note = "Drive access wasn't allowed — sign in again and allow Drive access."
            launchSignIn()
            return true
        }
        return false
    }

    SettingsGroup("Drive Backup") {
        ActionRow(
            Icons.Filled.Person, CAT_AI, "Google account",
            status.accountEmail?.let { "$it — backups go to this account's Drive" }
                ?: "Add your Gmail once — no folders to manage"
        ) {
            if (status.accountEmail == null) launchSignIn() else accountOpen = true
        }

        SettingRow(
            Icons.Filled.Sync, CAT_AI, "Auto-sync backup",
            "Quietly re-backup whenever a key or prompt changes",
            status.autoSync
        ) { DriveBackup.setAutoSync(ctx, it); refresh() }

        ActionRow(
            Icons.Filled.CloudUpload, CAT_AI, "Backup now",
            "Encrypted backup of API keys & prompts — never login data"
        ) {
            if (!busy && !needsSignIn()) {
                busy = true
                scope.launch {
                    note = runCatching { withContext(Dispatchers.IO) { DriveBackup.backupNow(ctx) } }
                        .getOrElse { it.message ?: "Backup failed" }
                    busy = false
                    refresh()
                }
            }
        }

        ActionRow(
            Icons.Filled.CloudDownload, CAT_AI, "Restore from Drive",
            "Read the backup from Drive and apply it here"
        ) {
            if (!busy && !needsSignIn()) {
                busy = true
                scope.launch {
                    val peek = runCatching { withContext(Dispatchers.IO) { DriveBackup.peekBackup(ctx) } }
                    peek.onSuccess { restorePeek = it }
                        .onFailure { note = it.message ?: "Restore failed" }
                    busy = false
                    refresh()
                }
            }
        }

        // v191c: SESSION backup — tap-gated only, encrypted, own file pair.
        // Never auto-syncs (unlike the settings backup above): a login copy
        // must never leave the phone without an explicit tap.
        ActionRow(
            Icons.Filled.CloudUpload, CAT_AI, "Backup session",
            "Encrypted copy of your WhatsApp login — restore it on a new phone without a QR scan"
        ) {
            if (!busy && !needsSignIn()) {
                busy = true
                scope.launch {
                    val result = runCatching { withContext(Dispatchers.IO) { SessionBackup.backupSession(ctx) } }
                    sessionNote = result.getOrElse { it.message ?: "Session backup failed" }
                    busy = false
                    refresh()
                }
            }
        }


        val statusLine = when {
            busy -> "Working…"
            note != null -> note
            status.lastError != null -> "Last attempt failed: ${status.lastError}"
            status.lastBackupAt > 0L ->
                "Last backup: " + SimpleDateFormat("d MMM yyyy, h:mm a", Locale.US).format(Date(status.lastBackupAt))
            status.accountEmail == null -> "One sign-in and backups save themselves to Drive — no folders, ever."
            else -> "The backup and its key file stay together in the “AyX Backup” folder in your Drive."
        }
        Text(
            statusLine ?: "",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(start = 2.dp, top = 6.dp, bottom = 8.dp),
        )
        Text(
            sessionNote ?: SessionBackup.statusLine(ctx),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(start = 2.dp, bottom = 8.dp),
        )
    }

    if (accountOpen) {
        val email = status.accountEmail ?: ""
        AlertDialog(
            onDismissRequest = { accountOpen = false },
            containerColor = dialogBg(),
            shape = uiShapeFor(24),
            title = { Text("Google account") },
            text = {
                Text(
                    "Backups go to the “AyX Backup” folder in $email's Drive. " +
                        "Switch to move future backups to another account. Signing out stops " +
                        "Drive backup on this phone — backups already in Drive stay there."
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    accountOpen = false
                    GoogleDriveAuth.signOut(ctx) {
                        DriveBackup.clearAccount(ctx)
                        note = "Signed out of Google on this phone."
                        refresh()
                    }
                }) { Text("Sign out", color = AYX_RED) }
            },
            dismissButton = {
                Row {
                    TextButton(onClick = {
                        accountOpen = false
                        GoogleDriveAuth.signOut(ctx) {
                            DriveBackup.clearAccount(ctx)
                            refresh()
                            launchSignIn()
                        }
                    }) { Text("Switch account") }
                    TextButton(onClick = { accountOpen = false }) { Text("Cancel") }
                }
            },
        )
    }

    if (restorePeek != null) {
        val peek = restorePeek!!
        val whenText = if (peek.createdAt > 0L)
            SimpleDateFormat("d MMM yyyy, h:mm a", Locale.US).format(Date(peek.createdAt))
        else "an unknown date"
        AlertDialog(
            onDismissRequest = { restorePeek = null },
            containerColor = dialogBg(),
            shape = uiShapeFor(24),
            title = { Text("Restore settings?") },
            text = {
                Text(
                    "This will replace the current API keys & prompts with the backup from $whenText " +
                        "(AyX v${peek.appVersion}, ${peek.fieldCount} settings). Your chats and login are not touched."
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    restorePeek = null
                    if (!busy) {
                        busy = true
                        scope.launch {
                            note = runCatching { withContext(Dispatchers.IO) { DriveBackup.restore(ctx) } }
                                .getOrElse { it.message ?: "Restore failed" }
                            busy = false
                            refresh()
                        }
                    }
                }) { Text("Restore") }
            },
            dismissButton = { TextButton(onClick = { restorePeek = null }) { Text("Cancel") } },
        )
    }
}

/** AI Lyrics — multiple OpenAI-compatible API configs with automatic failover (tried IN ORDER). */
@Composable
private fun AiLyricsSettings(settings: GatewayClient.Settings, onToggle: (JSONObject) -> Unit) {
    val ctx = LocalContext.current
    var apis by remember(settings.aiLyricsApis) { mutableStateOf(settings.aiLyricsApis) }
    var dlgPrefill by remember { mutableStateOf<GatewayClient.LyricApi?>(null) }
    var migrated by remember { mutableStateOf(false) }

    // One-time migration: the old single key (saved via GroqKeyDialog / API configuration) becomes
    // the first "Groq" entry, so the visible list always matches the actual try order.
    LaunchedEffect(settings.aiLyricsApis, settings.aiApiKey) {
        if (!migrated && settings.aiLyricsApis.isEmpty() && settings.aiApiKey.isNotBlank()) {
            migrated = true
            val entry = GatewayClient.LyricApi("Groq",
                settings.aiApiUrl.ifBlank { Env.GROQ_CHAT_URL },
                settings.aiApiKey, settings.aiModel.ifBlank { "openai/gpt-oss-20b" })
            val arr = org.json.JSONArray().put(lyricApiJson(entry))
            onToggle(JSONObject().put("aiLyricsApis", arr))
        }
    }

    fun save(list: List<GatewayClient.LyricApi>) {
        apis = list
        val arr = org.json.JSONArray()
        list.forEach { arr.put(lyricApiJson(it)) }
        onToggle(JSONObject().put("aiLyricsApis", arr))
        Toast.makeText(ctx, "AI Lyrics APIs saved", Toast.LENGTH_SHORT).show()
    }

    Text("Lyrics translate tries these IN ORDER — if the first fails, the next is tried automatically. Add Groq, OpenRouter and/or Agent Router keys.",
        style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.padding(vertical = 4.dp))
    if (apis.isEmpty()) {
        Text("No API added yet — translation will ask you to add one.",
            style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(vertical = 8.dp))
    } else {
        apis.forEachIndexed { i, api ->
            Row(Modifier.fillMaxWidth().padding(vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text("${i + 1}. ${api.name.ifBlank { "API" }}", style = MaterialTheme.typography.bodyLarge,
                        maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text(api.url.ifBlank { "no URL set" }, style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text("model: ${api.model.ifBlank { "—" }} · key: ${if (api.key.isNotBlank()) "•••••• set" else "MISSING"}",
                        style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                IconButton(onClick = { save(apis.filterIndexed { j, _ -> j != i }) }) { AyxIcon(Icons.Filled.Delete, "remove", tint = AYX_RED) }
            }
            if (i < apis.size - 1) HorizontalDivider(color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.08f))
        }
    }
    Spacer(Modifier.height(4.dp))
    // Quick-add with sensible defaults. Agent Router keeps an EMPTY url — the user fills in its endpoint.
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        AssistChip(onClick = { dlgPrefill = GatewayClient.LyricApi("Groq", Env.GROQ_CHAT_URL, "", "openai/gpt-oss-20b") },
            label = { Text("+ Groq") })
        AssistChip(onClick = { dlgPrefill = GatewayClient.LyricApi("OpenRouter", Env.OPENROUTER_CHAT_URL, "", "openai/gpt-oss-20b") },
            label = { Text("+ OpenRouter") })
        AssistChip(onClick = { dlgPrefill = GatewayClient.LyricApi("Agent Router", "", "", "") },
            label = { Text("+ Agent Router") })
    }
    TextButton(onClick = { dlgPrefill = GatewayClient.LyricApi("", "", "", "") }) { Text("+ Add custom API", color = Color.White) }

    dlgPrefill?.let { pre ->
        AiLyricApiDialog(pre, onDismiss = { dlgPrefill = null }, onSave = { entry -> save(apis + entry); dlgPrefill = null })
    }
}

private fun lyricApiJson(a: GatewayClient.LyricApi): JSONObject =
    JSONObject().put("name", a.name).put("url", a.url).put("key", a.key).put("model", a.model)

/** Add dialog for one AI Lyrics API config. Agent Router is treated as a generic
 * OpenAI-compatible chat-completions endpoint — the user pastes its URL. */
@Composable
private fun AiLyricApiDialog(prefill: GatewayClient.LyricApi, onDismiss: () -> Unit, onSave: (GatewayClient.LyricApi) -> Unit) {
    var name by remember { mutableStateOf(prefill.name) }
    var url by remember { mutableStateOf(prefill.url) }
    var key by remember { mutableStateOf(prefill.key) }
    var model by remember { mutableStateOf(prefill.model) }
    var showKey by remember { mutableStateOf(false) }
    var err by remember { mutableStateOf<String?>(null) }
    @Composable
    fun DarkField(label: String, value: String, onV: (String) -> Unit, pwd: Boolean = false) {
        OutlinedTextField(value, onV, label = { Text(label, color = Color.White.copy(alpha = 0.6f)) }, singleLine = true,
            visualTransformation = if (pwd && !showKey) PasswordVisualTransformation() else VisualTransformation.None,
            trailingIcon = if (pwd) { { IconButton(onClick = { showKey = !showKey }) { Text(if (showKey) "Hide" else "Show", color = Color.White.copy(alpha = 0.7f)) } } } else null,
            colors = OutlinedTextFieldDefaults.colors(focusedTextColor = Color.White, unfocusedTextColor = Color.White, cursorColor = Color.White,
                focusedBorderColor = Color.White.copy(alpha = 0.4f), unfocusedBorderColor = Color.White.copy(alpha = 0.2f),
                focusedLabelColor = Color.White.copy(alpha = 0.7f), unfocusedLabelColor = Color.White.copy(alpha = 0.5f)),
            modifier = Modifier.fillMaxWidth())
    }
    Dialog(onDismissRequest = onDismiss) {
        Surface(shape = uiShapeFor(18), color = Color(0xFF161616)) {
            Column(Modifier.padding(18.dp).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("Add AI Lyrics API", color = Color.White, style = MaterialTheme.typography.titleMedium)
                if (prefill.name == "Agent Router") Text("Agent Router ka OpenAI-compatible chat-completions URL yahan paste karo (uske endpoint ka pata nahi — koi bhi .../chat/completions jaisa URL chalega).",
                    color = Color.White.copy(alpha = 0.6f), style = MaterialTheme.typography.bodySmall)
                DarkField("Display name", name, { name = it })
                DarkField("Base URL (chat completions)", url, { url = it })
                DarkField("API key", key, { key = it }, pwd = true)
                DarkField("Model", model, { model = it })
                if (err != null) Text(err!!, color = Color(0xFFFF8A80), style = MaterialTheme.typography.bodySmall)
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End, verticalAlignment = Alignment.CenterVertically) {
                    TextButton(onClick = onDismiss) { Text("Cancel", color = Color.White.copy(alpha = 0.7f)) }
                    Spacer(Modifier.size(8.dp))
                    Button(onClick = {
                        if (url.isBlank() || key.isBlank()) { err = "URL and API key are required."; return@Button }
                        onSave(GatewayClient.LyricApi(name.trim().ifBlank { "API" }, url.trim(), key.trim(), model.trim()))
                    }) { Text("Save") }
                }
            }
        }
    }
}

// format the /visiontest result into a readable message for the dialog
private fun fmtVisionTest(r: JSONObject): String {
    val sb = StringBuilder()
    if (r.optBoolean("ok", false)) {
        sb.append("✅ Working!\nVia: ").append(r.optString("via")).append("\n\nAI ne image me dekha:\n\"").append(r.optString("text")).append("\"")
    } else {
        sb.append("❌ ").append(r.optString("error", "Image AI test failed"))
    }
    val rep = r.optJSONArray("report")
    if (rep != null && rep.length() > 0) {
        sb.append("\n\nDetails:")
        for (i in 0 until rep.length()) {
            val o = rep.optJSONObject(i) ?: continue
            sb.append("\n• ").append(o.optString("host")).append(" · ").append(o.optString("model")).append(" → ")
            if (o.optBoolean("ok")) sb.append("OK")
            else sb.append("HTTP ").append(o.optInt("status")).append(" ").append(o.optString("err", "").take(90))
        }
    }
    return sb.toString()
}

// IMAGE AI — its own page: dedicated vision provider + automatic fallback + on-device OCR + key links
@Composable
private fun ImageAiSettings(settings: GatewayClient.Settings, onToggle: (JSONObject) -> Unit, ctx: Context) {
    val scope = rememberCoroutineScope()
    var vision by remember { mutableStateOf(settings.aiVisionModel) }
    var visionUrl by remember { mutableStateOf(settings.aiVisionApiUrl) }
    var visionKey by remember { mutableStateOf(settings.aiVisionApiKey) }
    var vision2 by remember { mutableStateOf(settings.aiVisionModel2) }
    var vision2Url by remember { mutableStateOf(settings.aiVisionApiUrl2) }
    var vision2Key by remember { mutableStateOf(settings.aiVisionApiKey2) }
    var showKey by remember { mutableStateOf(false) }
    var testing by remember { mutableStateOf(false) }
    var testResult by remember { mutableStateOf<String?>(null) }
    fun saveVision() {
        onToggle(JSONObject()
            .put("aiVisionModel", vision.trim()).put("aiVisionApiUrl", visionUrl.trim()).put("aiVisionApiKey", visionKey.trim())
            .put("aiVisionModel2", vision2.trim()).put("aiVisionApiUrl2", vision2Url.trim()).put("aiVisionApiKey2", vision2Key.trim()))
        Toast.makeText(ctx, "Image AI saved", Toast.LENGTH_SHORT).show()
    }
    StyledSurface(shape = uiShapeFor(20), color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.38f), modifier = Modifier.fillMaxWidth()) {
        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text("Image AI", style = MaterialTheme.typography.titleSmall, modifier = Modifier.weight(1f))
                FilledTonalButton(onClick = { saveVision() }) { Text("Save") }
            }
            Text("Images now work without any API key (free). Add your Gemini/OpenRouter key below to use it first; otherwise the free one is used automatically.",
                style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)

            SettingRow(Icons.Filled.Image, Color(0xFF4DD07A), "Free image AI (no key)", "Understands images without an API key — default ON", settings.aiImageFree) { onToggle(JSONObject().put("aiImageFree", it)) }

            // Self-test: tap to see if the AI can actually SEE an image (and the exact error if not)
            Button(onClick = {
                testing = true
                scope.launch { val r = GatewayClient.visionTest(); testResult = fmtVisionTest(r); testing = false }
            }, enabled = !testing, modifier = Modifier.fillMaxWidth()) {
                Text(if (testing) "Testing… (thoda ruk)" else "Test Image AI")
            }
            Text("Tap Save first, then Test. This shows whether the AI can see the image (and what the error is).",
                style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)

            Text("PROVIDER 1", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
            LinkRow(Icons.Filled.Language, Color(0xFF4DD07A), "Get Gemini key", "aistudio.google.com → tap to create key") { openUrl(ctx, "https://aistudio.google.com/apikey") }
            FilledTonalButton(onClick = {
                visionUrl = Env.GEMINI_CHAT_URL
                vision = "gemini-flash-latest, gemini-3-flash, gemini-2.5-flash, gemini-2.0-flash"
                Toast.makeText(ctx, "Gemini filled — paste your key and Save", Toast.LENGTH_LONG).show()
            }) { Text("Use Gemini (free)") }
            OutlinedTextField(vision, { vision = it }, label = { Text("Vision model(s) — comma se multiple") }, singleLine = true, shape = uiShapeFor(14), modifier = Modifier.fillMaxWidth())
            OutlinedTextField(visionUrl, { visionUrl = it }, label = { Text("Vision API URL") }, singleLine = true, shape = uiShapeFor(14), modifier = Modifier.fillMaxWidth())
            OutlinedTextField(visionKey, { visionKey = it }, label = { Text("Vision API key") }, singleLine = true, shape = uiShapeFor(14),
                visualTransformation = if (showKey) VisualTransformation.None else PasswordVisualTransformation(),
                trailingIcon = { IconButton(onClick = { showKey = !showKey }) { AyxIcon(if (showKey) Icons.Filled.VisibilityOff else Icons.Filled.Visibility, "toggle key") } },
                modifier = Modifier.fillMaxWidth())

            HorizontalDivider(color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.08f))
            Text("PROVIDER 2 — fallback (jab pehla down ho)", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
            LinkRow(Icons.Filled.Language, Color(0xFFFFB26B), "Get OpenRouter key", "openrouter.ai → tap to create key") { openUrl(ctx, "https://openrouter.ai/keys") }
            FilledTonalButton(onClick = {
                vision2Url = Env.OPENROUTER_CHAT_URL
                vision2 = "google/gemini-2.0-flash-exp:free, qwen/qwen2.5-vl-72b-instruct:free, meta-llama/llama-3.2-11b-vision-instruct:free"
                Toast.makeText(ctx, "OpenRouter filled — paste your key and Save", Toast.LENGTH_LONG).show()
            }) { Text("Use OpenRouter (free)") }
            OutlinedTextField(vision2, { vision2 = it }, label = { Text("Fallback model(s) — comma se multiple") }, singleLine = true, shape = uiShapeFor(14), modifier = Modifier.fillMaxWidth())
            OutlinedTextField(vision2Url, { vision2Url = it }, label = { Text("Fallback API URL") }, singleLine = true, shape = uiShapeFor(14), modifier = Modifier.fillMaxWidth())
            OutlinedTextField(vision2Key, { vision2Key = it }, label = { Text("Fallback API key") }, singleLine = true, shape = uiShapeFor(14),
                visualTransformation = if (showKey) VisualTransformation.None else PasswordVisualTransformation(), modifier = Modifier.fillMaxWidth())

            HorizontalDivider(color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.08f))
            SettingRow(Icons.Filled.TextFields, Color(0xFF80DEEA), "Read image text on phone", "Offline & unlimited. Screenshot/text image ka reply tab bhi jab vision API down ho.", settings.aiImageOcr) { onToggle(JSONObject().put("aiImageOcr", it)) }

            FilledTonalButton(onClick = { saveVision() }, modifier = Modifier.align(Alignment.End)) { Text("Save") }
        }
    }

    if (testResult != null) {
        AlertDialog(
            onDismissRequest = { testResult = null },
            containerColor = dialogBg(),
            title = { Text("Image AI test") },
            text = { Text(testResult ?: "", style = MaterialTheme.typography.bodySmall) },
            confirmButton = { TextButton(onClick = { testResult = null }) { Text("OK") } }
        )
    }
}

@Composable
private fun WallpaperSettings(ctx: Context, version: Int, onPickWallpaper: () -> Unit, onRemoveWallpaper: () -> Unit) {
    // decode keyed on `version` so the preview refreshes instantly after set/remove (no leave & reopen)
    val wp = remember(version) { runCatching { val f = File(ctx.filesDir, "wallpaper.jpg"); if (f.exists()) BitmapFactory.decodeFile(f.absolutePath)?.asImageBitmap() else null }.getOrNull() }
    Text("PREVIEW", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary, modifier = Modifier.padding(start = 6.dp))
    Box(Modifier.fillMaxWidth().height(200.dp).clip(uiShapeFor(20)).background(if (wp == null) Color(0xFF0E1621) else Color.Black)) {
        if (wp != null) Image(wp, null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
        Column(Modifier.fillMaxSize().padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Surface(shape = uiShapeFor(14), color = Color(0xFF2C2C2E)) {
                Text("Hey! 👋", color = Color.White, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp))
            }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                Surface(shape = uiShapeFor(14), color = IOS_BLUE) {
                    Text("This is your wallpaper", color = Color.White, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp))
                }
            }
        }
    }
    Button(onClick = onPickWallpaper, modifier = Modifier.fillMaxWidth()) { Text("Set wallpaper from gallery") }
    OutlinedButton(onClick = onRemoveWallpaper, modifier = Modifier.fillMaxWidth()) { Text("Remove wallpaper") }
    Text("Wallpaper shows behind all chats and applies immediately.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
}

@Composable
private fun ChatSettings(onOpenWallpaper: () -> Unit, onOpenGlassBubbles: () -> Unit) {
    val dark = isSystemInDarkTheme()

    SettingsGroup("Wallpaper") {
        Row(Modifier.fillMaxWidth().clip(uiShapeFor(14)).clickable { onOpenWallpaper() }.padding(vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
            IconChip(Icons.Filled.Wallpaper, CAT_WALLPAPER)
            Spacer(Modifier.width(14.dp))
            Column(Modifier.weight(1f)) {
                Text("Chat Wallpaper", style = MaterialTheme.typography.bodyLarge)
                Text("Set or remove chat background", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            AyxIcon(Icons.AutoMirrored.Filled.KeyboardArrowRight, null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }

    SettingsGroup("Glass Bubbles") {
        Row(Modifier.fillMaxWidth().clip(uiShapeFor(14)).clickable { onOpenGlassBubbles() }.padding(vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
            IconChip(Icons.Filled.AutoAwesome, Color(0xFF38BDF8))
            Spacer(Modifier.width(14.dp))
            Column(Modifier.weight(1f)) {
                Text("Glass Bubbles", style = MaterialTheme.typography.bodyLarge)
                Text(GlassBubblesStore.shortSummary(), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            AyxIcon(Icons.AutoMirrored.Filled.KeyboardArrowRight, null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }

    SettingsGroup("Bubble style") {
        // live preview
        Column(Modifier.padding(vertical = 10.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            val inSpec = bubbleSpec(false, dark)
            val outSpec = bubbleSpec(true, dark)
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.Start) {
                Surface(color = inSpec.first, shape = inSpec.third) { Text("Hey! 👋", color = inSpec.second, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp)) }
            }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                Surface(color = outSpec.first, shape = outSpec.third) { Text("Looks great 🎉", color = outSpec.second, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp)) }
            }
        }
        // v272: every style shows its REAL bubbles (shape + colors) in a
        // preview card instead of a plain text chip — no more guessing
        // what "iOS Tail" vs "GB style" looks like before tapping it.
        val recvGrey = if (dark) Color(0xFF2C2C2E) else Color(0xFFE9E9EB)
        val recvText = if (dark) Color.White else Color.Black
        Column(Modifier.padding(bottom = 8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            ChatStyle.bubbleStyles.chunked(2).forEach { row ->
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    row.forEach { (k, lbl) ->
                        val isSel = ChatStyle.bubbleStyle.value == k
                        val sent = styleSpec(true, dark, recvGrey, recvText, k)
                        val recv = styleSpec(false, dark, recvGrey, recvText, k)
                        Surface(
                            modifier = Modifier.weight(1f).clickable { ChatStyle.setBubble(k) },
                            shape = RoundedCornerShape(18.dp),
                            color = if (isSel) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f) else MaterialTheme.colorScheme.surface,
                            border = androidx.compose.foundation.BorderStroke(if (isSel) 2.dp else 1.dp, if (isSel) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline.copy(alpha = 0.35f))
                        ) {
                            Box {
                                Column(Modifier.padding(horizontal = 10.dp, vertical = 10.dp)) {
                                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                                        Surface(color = recv.first, shape = recv.third) { Text("Hey", color = recv.second, style = MaterialTheme.typography.labelSmall, modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)) }
                                        Spacer(Modifier.weight(1f))
                                        Surface(color = sent.first, shape = sent.third) { Text("Hi", color = sent.second, style = MaterialTheme.typography.labelSmall, modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)) }
                                    }
                                    Spacer(Modifier.height(6.dp))
                                    Text(lbl, style = MaterialTheme.typography.labelLarge, fontWeight = if (isSel) FontWeight.SemiBold else FontWeight.Normal, color = if (isSel) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface)
                                }
                                if (isSel) Box(Modifier.align(Alignment.TopEnd).padding(6.dp).size(20.dp).clip(CircleShape).background(MaterialTheme.colorScheme.primary), contentAlignment = Alignment.Center) {
                                    AyxIcon(Icons.Filled.Done, "selected", tint = MaterialTheme.colorScheme.onPrimary, modifier = Modifier.size(12.dp))
                                }
                            }
                        }
                    }
                    if (row.size == 1) Spacer(Modifier.weight(1f))
                }
            }
        }
    }

    SettingsGroup("Bubble color") {
        Text("Sent (right side)", style = MaterialTheme.typography.labelLarge, modifier = Modifier.padding(top = 10.dp, start = 2.dp))
        // v275: live bubble preview — the picked color as a real bubble
        // in the current style, right where you pick it.
        Row(Modifier.fillMaxWidth().padding(vertical = 6.dp), horizontalArrangement = Arrangement.End) {
            val spec = bubbleSpec(true, dark)
            Surface(color = spec.first, shape = spec.third) { Text("Hi", color = spec.second, style = MaterialTheme.typography.labelSmall, modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)) }
        }
        BubbleColorRow(ChatStyle.sentColor.value) { ChatStyle.setSentColor(it) }
        Text("Received (left side)", style = MaterialTheme.typography.labelLarge, modifier = Modifier.padding(top = 10.dp, start = 2.dp))
        Row(Modifier.fillMaxWidth().padding(vertical = 6.dp), horizontalArrangement = Arrangement.Start) {
            val spec = bubbleSpec(false, dark)
            Surface(color = spec.first, shape = spec.third) { Text("Hey", color = spec.second, style = MaterialTheme.typography.labelSmall, modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)) }
        }
        BubbleColorRow(ChatStyle.recvColor.value) { ChatStyle.setRecvColor(it) }
        Spacer(Modifier.height(4.dp))
    }

    SettingsGroup("Header pill transparency (Chat & Home)") {
        // Live preview of BOTH Chat header pill (Supriya) & Home header pill (WhatsAyX)
        Box(Modifier.fillMaxWidth().padding(top = 10.dp).clip(RoundedCornerShape(16.dp)).background(Color(0xFF111B21))) {
            Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Hey, kya haal hai?", color = Color.White.copy(alpha = 0.9f), style = MaterialTheme.typography.bodyMedium)
                Text("Kal 5 baje milte hain", color = Color.White.copy(alpha = 0.75f), style = MaterialTheme.typography.bodyMedium)
                Text("Photo bhej diya maine", color = Color.White.copy(alpha = 0.6f), style = MaterialTheme.typography.bodyMedium)
                Text("Ok, done", color = Color.White.copy(alpha = 0.45f), style = MaterialTheme.typography.bodyMedium)
            }
            Column(Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                val pillAlpha = ChatStyle.headerAlpha()
                Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(24.dp)).background(Color.Black.copy(alpha = pillAlpha)).border(1.dp, Color.White.copy(alpha = 0.12f), RoundedCornerShape(24.dp)).padding(horizontal = 12.dp, vertical = 7.dp), verticalAlignment = Alignment.CenterVertically) {
                    Box(Modifier.size(30.dp).clip(CircleShape).background(Color(0xFF128C7E)), contentAlignment = Alignment.Center) {
                        Text("S", color = Color.White, fontWeight = FontWeight.Bold, style = MaterialTheme.typography.bodySmall)
                    }
                    Spacer(Modifier.width(10.dp))
                    Column(Modifier.weight(1f)) {
                        Text("Supriya", color = Color.White, fontWeight = FontWeight.SemiBold, style = MaterialTheme.typography.bodyMedium)
                        Text(if (ChatStyle.headerBlurDp.value == 0) "Solid pill" else "Pill frost ${ChatStyle.headerBlurDp.value}dp", color = Color.White.copy(alpha = 0.7f), style = MaterialTheme.typography.labelSmall)
                    }
                    Box(Modifier.size(8.dp).clip(CircleShape).background(Color(0xFF4ADE80)))
                }
                Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(24.dp)).background(Color.Black.copy(alpha = pillAlpha)).border(1.dp, Color.White.copy(alpha = 0.12f), RoundedCornerShape(24.dp)).padding(horizontal = 14.dp, vertical = 7.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text("WhatsAyX", color = Color.White, fontWeight = FontWeight.Bold, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
                    Text("Home header", color = Color.White.copy(alpha = 0.65f), style = MaterialTheme.typography.labelSmall)
                }
            }
        }
        Text("Controls only the floating header pill (Supriya / WhatsAyX). Higher = more transparent.", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(start = 4.dp, top = 6.dp))
        Column(Modifier.padding(vertical = 8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            ChatStyle.blurSteps.chunked(4).forEach { row ->
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    row.forEach { dp ->
                        FilterChip(selected = ChatStyle.headerBlurDp.value == dp, onClick = { ChatStyle.setHeaderBlur(dp) },
                            label = { Text(if (dp == 0) "Off" else dp.toString() + "dp") }, modifier = Modifier.weight(1f))
                    }
                    repeat(4 - row.size) { Spacer(Modifier.weight(1f)) }
                }
            }
        }
    }

    SettingsGroup("Top status bar & scroll blur") {
        // Live preview of the notification bar + progressive blur over scrolled content
        val previewRadius = if (ChatStyle.scrollBlurDp.value <= 0) 0.dp else (ChatStyle.scrollBlurDp.value + 6).dp
        Box(Modifier.fillMaxWidth().padding(top = 10.dp).height(116.dp).clip(RoundedCornerShape(16.dp)).background(Color(0xFF0E1621))) {
            Box(Modifier.fillMaxSize().ayxTopBlur(54.dp, previewRadius.value > 0f, previewRadius)) {
                Column(Modifier.fillMaxSize().padding(horizontal = 14.dp, vertical = 10.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Ki kori... 9:07 am", color = Color.White.copy(alpha = 0.92f), style = MaterialTheme.typography.bodyMedium)
                    Text("Suye achi tui · 9:08 am", color = Color.White.copy(alpha = 0.85f), style = MaterialTheme.typography.bodyMedium)
                    Text("Bose achi · 9:08 am", color = Color.White.copy(alpha = 0.78f), style = MaterialTheme.typography.bodyMedium)
                }
            }
            // Simulated status bar icons on top
            Row(Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                Text("1:11", color = Color.White, fontWeight = FontWeight.SemiBold, style = MaterialTheme.typography.labelMedium, modifier = Modifier.weight(1f))
                Text(if (ChatStyle.scrollBlurDp.value == 0) "Blur Off" else "5G · ${ChatStyle.scrollBlurDp.value}dp", color = Color.White.copy(alpha = 0.9f), style = MaterialTheme.typography.labelSmall)
            }
        }
        Text("Controls only the blur behind the status bar & top scroll area (Home, Chats, Status).", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(start = 4.dp, top = 6.dp))
        Column(Modifier.padding(vertical = 8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            ChatStyle.blurSteps.chunked(4).forEach { row ->
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    row.forEach { dp ->
                        FilterChip(selected = ChatStyle.scrollBlurDp.value == dp, onClick = { ChatStyle.setScrollBlurDp(dp) },
                            label = { Text(if (dp == 0) "Off" else dp.toString() + "dp") }, modifier = Modifier.weight(1f))
                    }
                    repeat(4 - row.size) { Spacer(Modifier.weight(1f)) }
                }
            }
        }
    }

    SettingsGroup("Chat input box transparency") {
        val previewInputAlpha = ChatStyle.inputBarAlphaFloat()
        Box(
            Modifier.fillMaxWidth().padding(top = 10.dp).clip(RoundedCornerShape(16.dp))
                .background(Brush.linearGradient(listOf(Color(0xFF0E1B2A), Color(0xFF1A2A3A), Color(0xFF0F2420))))
                .padding(12.dp)
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                    Surface(shape = RoundedCornerShape(16.dp), color = IOS_BLUE.copy(alpha = 0.85f)) {
                        Text("Type box preview ✨", color = Color.White, style = MaterialTheme.typography.bodySmall, modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp))
                    }
                }
                Row(
                    Modifier.fillMaxWidth().clip(RoundedCornerShape(24.dp))
                        .background(MaterialTheme.colorScheme.surface.copy(alpha = previewInputAlpha))
                        .then(if (previewInputAlpha < 0.95f) Modifier.border(1.dp, Color.White.copy(alpha = 0.16f), RoundedCornerShape(24.dp)) else Modifier)
                        .padding(horizontal = 12.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    AyxIcon(Icons.Filled.Add, null, tint = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.85f), modifier = Modifier.size(20.dp))
                    Spacer(Modifier.width(10.dp))
                    Text("Message (${ChatStyle.inputBarAlphaPct.value}%)", color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.65f), style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
                    Box(Modifier.size(28.dp).clip(CircleShape).background(IOS_BLUE.copy(alpha = 0.85f)), contentAlignment = Alignment.Center) {
                        AyxIcon(Icons.AutoMirrored.Filled.Send, null, tint = Color.White, modifier = Modifier.size(15.dp))
                    }
                }
            }
        }
        Column(Modifier.padding(vertical = 8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text("Type box opacity", style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
                Text("${ChatStyle.inputBarAlphaPct.value}%", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
            }
            Slider(
                value = ChatStyle.inputBarAlphaPct.value.toFloat(),
                onValueChange = { ChatStyle.setInputBarAlphaPct(it.toInt()) },
                valueRange = 10f..100f,
            )
            val steps = listOf(15, 30, 50, 70, 90, 100)
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                steps.forEach { pct ->
                    FilterChip(
                        selected = ChatStyle.inputBarAlphaPct.value == pct,
                        onClick = { ChatStyle.setInputBarAlphaPct(pct) },
                        label = { Text(if (pct == 100) "Solid" else "$pct%") },
                        modifier = Modifier.weight(1f),
                    )
                }
            }
        }
    }

    SettingsGroup("Header pill") {
        UiToggleRow(
            icon = Icons.Filled.BlurOn,
            tint = Color(0xFF82AAFF),
            title = "Rounded header pill",
            desc = "Subtle dark glass pill behind the profile picture, name and menu. Applies instantly.",
            checked = ChatStyle.headerPillEnabled.value,
            onChange = { ChatStyle.setHeaderPillEnabled(it) },
        )
    }

    SettingsGroup("Floating header") {
        UiToggleRow(
            icon = Icons.Filled.BlurOn,
            tint = Color(0xFF82AAFF),
            title = "Floating glass header",
            desc = "Profile picture, a search pill and round + / settings buttons float on top (home, chat, settings). OFF = the old header.",
            checked = AyxHeaderSettings.floating.value,
            onChange = { AyxHeaderSettings.setFloating(it) },
        )
        UiToggleRow(
            icon = Icons.Filled.BlurOn,
            tint = Color(0xFF82AAFF),
            title = "Blur content under header",
            desc = "Chats and messages blur progressively as they scroll up under the header (Android 12+).",
            checked = AyxHeaderSettings.scrollBlur.value,
            onChange = { AyxHeaderSettings.setScrollBlur(it) },
        )
        Text("Blur strength follows \"Top status bar & scroll blur\" and header pill transparency follows \"Header pill transparency\" above.",
            style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }

    SettingsGroup("Message menu") {
        UiToggleRow(
            icon = Icons.Filled.Gesture,
            tint = Color(0xFF82AAFF),
            title = "iOS-style selection",
            desc = "Long-press a message: blurred chat, message floats in place, pop-in menu",
            checked = IosSelectionSettings.enabled.value,
            onChange = { IosSelectionSettings.setEnabled(it) },
        )
    }
}

// v275: 5 per row — 3 even rows, no ragged last row with empty slots.
// The live bubble preview sits above each grid (at the call site).
@Composable
private fun BubbleColorRow(selected: Int, onPick: (Int) -> Unit) {
    Column(Modifier.fillMaxWidth().padding(vertical = 6.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        ChatStyle.bubblePalette.chunked(5).forEach { row ->
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                row.forEach { argb ->
                    val isSel = selected == argb
                    val ring = if (isSel) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline.copy(alpha = 0.4f)
                    val pop by animateFloatAsState(if (isSel) 1.12f else 1f,
                        animationSpec = spring(dampingRatio = 0.55f, stiffness = 320f), label = "bubbleSwatchPop")
                    Box(
                        Modifier.size(44.dp).graphicsLayer { scaleX = pop; scaleY = pop }.clip(CircleShape)
                            .background(if (argb == 0) MaterialTheme.colorScheme.surfaceVariant else Color(argb))
                            .border(if (isSel) 3.dp else 1.dp, ring, CircleShape)
                            .clickable { onPick(argb) },
                        contentAlignment = Alignment.Center
                    ) {
                        if (argb == 0) Text("A", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        else if (isSel) AyxIcon(Icons.Filled.Done, "selected", tint = ChatStyle.textOn(argb), modifier = Modifier.size(18.dp))
                    }
                }
                repeat(5 - row.size) { Spacer(Modifier.size(44.dp)) }
            }
        }
    }
}

private fun themeModeLabel(mode: String): String = when (mode) {
    "system" -> "System"
    "light" -> "Light"
    "dusk" -> "Dusk"
    "dark" -> "Dark"
    "amoled" -> "OLED"
    else -> mode.replaceFirstChar { it.uppercase() }
}

// v270 Look & feel — Orion-style settings page (original Compose code;
// design values reimplemented from Orion's public design, no Orion code).
// Theme cards with live mini previews, palette swatches, Material You,
// font, performance modes, motion & feel toggles.
@Composable
private fun LookFeelScreen(onOpenFont: () -> Unit) {
    val ctx = LocalContext.current
    val view = LocalView.current
    // v271 Orion: the page glides in (fade + 16dp rise) on open.
    val density = LocalDensity.current
    val enter = remember { Animatable(0f) }
    LaunchedEffect(Unit) { enter.animateTo(1f, tween(350, easing = FastOutSlowInEasing)) }
    val sysDark = isSystemInDarkTheme()
    val mode = ThemeStore.mode.value
    val palette = LookFeelStore.currentPalette()
    val calm = LookFeelStore.isCalm(ctx)
    val namedAccent = ThemeStore.accent.value != "palette"
    // Effective theme (system resolves to the OS theme for highlighting).
    val effectiveTheme = if (mode == "system") (if (sysDark) "dark" else "light") else mode

    fun schemeFor(themeKey: String): ColorScheme {
        val dark = themeKey != "light"
        val acc = if (namedAccent) ThemeStore.accentColor()
        else (if (dark) palette.dark else palette.light).primary
        return lookFeelScheme(themeKey, palette, false, acc, ctx, dark)
    }

    // Hero: slow-spinning decorative ring + title.
    val inf = rememberInfiniteTransition(label = "lookfeelHero")
    val spin by inf.animateFloat(0f, 360f, infiniteRepeatable(tween(40000, easing = LinearEasing), RepeatMode.Restart), label = "lookfeelSpin")
    Column(Modifier.fillMaxWidth().graphicsLayer { alpha = enter.value; translationY = (1f - enter.value) * with(density) { 16.dp.toPx() } }, verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Row(Modifier.fillMaxWidth().padding(top = 4.dp, bottom = 6.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(contentAlignment = Alignment.Center, modifier = Modifier.size(64.dp)) {
                Box(Modifier.size(56.dp).graphicsLayer { rotationZ = spin }
                    .border(2.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.35f), CircleShape))
                AyxIcon(Icons.Filled.Palette, null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(30.dp))
            }
            Spacer(Modifier.width(14.dp))
            Column(Modifier.weight(1f)) {
                Text("Look & feel", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
                Text("Theme, palette, font, motion and performance", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }

        SettingsGroup("Theme") {
            // 4 live-preview cards (Orion's Light / Dusk / Dark / OLED).
            Row(Modifier.fillMaxWidth().padding(vertical = 10.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf("light" to "Light", "dusk" to "Dusk", "dark" to "Dark", "oled" to "OLED").forEach { (key, label) ->
                    val sel = effectiveTheme == key
                    val scheme = schemeFor(key)
                    // v273 fix: old background read in @Composable scope —
                    // MaterialTheme.colorScheme inside the clickable lambda
                    // is a @Composable call outside @Composable context.
                    val oldBg = MaterialTheme.colorScheme.background
                    val (tapMod, tapCenter) = rememberAyxTapCenter()
                    val radius by animateDpAsState(if (sel) 24.dp else 14.dp, label = "themeCardRadius")
                    Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                        Box(
                            Modifier.fillMaxWidth().aspectRatio(0.62f)
                                .clip(RoundedCornerShape(radius))
                                .background(scheme.surfaceContainer)
                                .border(if (sel) 3.dp else 1.dp, if (sel) scheme.primary else scheme.outline.copy(alpha = 0.4f), RoundedCornerShape(radius))
                                .then(tapMod)
                                .clickable { lookFeelHaptic(view); AyxThemeReveal.show(tapCenter(), oldBg) { ThemeStore.setMode(key) } }
                                .padding(8.dp),
                        ) {
                            // Live miniature drawn from the real scheme.
                            Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Box(Modifier.fillMaxWidth().height(10.dp).clip(RoundedCornerShape(4.dp)).background(scheme.surfaceContainerHigh))
                                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                    Box(Modifier.size(16.dp).clip(RoundedCornerShape(4.dp)).background(scheme.primaryContainer))
                                    Box(Modifier.size(16.dp).clip(RoundedCornerShape(4.dp)).background(scheme.tertiaryContainer))
                                }
                                Box(Modifier.fillMaxWidth(0.7f).height(6.dp).clip(RoundedCornerShape(3.dp)).background(scheme.onSurface.copy(alpha = 0.5f)))
                                Box(Modifier.fillMaxWidth(0.5f).height(6.dp).clip(RoundedCornerShape(3.dp)).background(scheme.onSurface.copy(alpha = 0.3f)))
                                Spacer(Modifier.weight(1f))
                                Box(Modifier.fillMaxWidth().height(14.dp).clip(RoundedCornerShape(7.dp)).background(scheme.primary))
                            }
                            if (sel) {
                                Box(Modifier.size(18.dp).align(Alignment.TopEnd).clip(CircleShape).background(scheme.primary), contentAlignment = Alignment.Center) {
                                    AyxIcon(Icons.Filled.Check, "selected", tint = scheme.onPrimary, modifier = Modifier.size(12.dp))
                                }
                            }
                        }
                        Spacer(Modifier.height(8.dp))
                        Text(label, style = MaterialTheme.typography.labelLarge,
                            fontWeight = if (sel) FontWeight.SemiBold else FontWeight.Normal,
                            color = if (sel) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
            SettingRow(Icons.Filled.AutoAwesome, Color(0xFFA855F7), "Follow system", "Match the phone's light / dark setting", mode == "system") {
                if (it) ThemeStore.setMode("system") else ThemeStore.setMode(if (sysDark) "dark" else "light")
            }
        }

        SettingsGroup("Palette") {
            Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(vertical = 10.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                AYX_PALETTES.forEach { p ->
                    val sel = palette.id == p.id
                    val roles = p.dark
                    val (tapMod, tapCenter) = rememberAyxTapCenter()
                    // v271 Orion: the selected swatch morphs toward the
                    // 9-sided cookie (scale pop + cookie outline) instead
                    // of just gaining a border; the check badge pops in.
                    val selPop by animateFloatAsState(if (sel) 1.08f else 1f,
                        animationSpec = spring(dampingRatio = 0.55f, stiffness = 320f), label = "paletteSelPop")
                    val badgePop by animateFloatAsState(if (sel) 1f else 0f,
                        animationSpec = spring(dampingRatio = 0.55f, stiffness = 320f), label = "paletteBadgePop")
                    val newBg = when (effectiveTheme) {
                        "light" -> p.light.background
                        "dusk" -> p.duskBackground
                        "oled" -> Color.Black
                        else -> p.dark.background
                    }
                    // v273 fix: same as the theme cards — old background
                    // captured here, not inside the clickable lambda.
                    val oldBg = MaterialTheme.colorScheme.background
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Box(Modifier.size(60.dp).clip(CircleShape).background(roles.primary)
                            .graphicsLayer { scaleX = selPop; scaleY = selPop }
                            .then(tapMod)
                            .clickable { lookFeelHaptic(view); AyxThemeReveal.show(tapCenter(), oldBg) { LookFeelStore.setPalette(p.id) } }
                        ) {
                            // 3-field swatch: primary top, container bottom-left, tertiary bottom-right.
                            Column(Modifier.fillMaxSize()) {
                                Spacer(Modifier.weight(1f))
                                Row(Modifier.fillMaxWidth().weight(1f)) {
                                    Box(Modifier.weight(1f).fillMaxHeight().background(roles.primaryContainer))
                                    Box(Modifier.weight(1f).fillMaxHeight().background(roles.tertiary))
                                }
                            }
                            if (sel) {
                                // v271 fix #626: extension funs CANNOT be
                                // called fully-qualified (the receiver must be
                                // explicit there) — import translate instead,
                                // same as Stroke above.
                                val primary = MaterialTheme.colorScheme.primary
                                Canvas(Modifier.matchParentSize()) {
                                    val s = size.minDimension - 6.dp.toPx()
                                    translate(3.dp.toPx(), 3.dp.toPx()) {
                                        drawPath(ayxCookiePath(s), color = primary,
                                            style = androidx.compose.ui.graphics.drawscope.Stroke(width = 3.dp.toPx()))
                                    }
                                }
                                Box(Modifier.size(24.dp).align(Alignment.BottomEnd).clip(CircleShape).background(MaterialTheme.colorScheme.surface)
                                    .graphicsLayer { scaleX = badgePop; scaleY = badgePop }, contentAlignment = Alignment.Center) {
                                    AyxIcon(Icons.Filled.Check, "selected", tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(16.dp))
                                }
                            }
                        }
                        Spacer(Modifier.height(8.dp))
                        Text(p.name, style = MaterialTheme.typography.labelLarge,
                            fontWeight = if (sel) FontWeight.SemiBold else FontWeight.Normal,
                            color = if (sel) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
            Text("Picking a palette turns Material You off.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(bottom = 6.dp))
        }

        SettingsGroup("Color & type") {
            SettingRow(Icons.Filled.AutoAwesome, Color(0xFFA855F7), "Material You", "Dynamic wallpaper colors (Android 12+)", LookFeelStore.materialYou.value) {
                if (it && Build.VERSION.SDK_INT < Build.VERSION_CODES.S) {
                    Toast.makeText(ctx, "Material You needs Android 12+", Toast.LENGTH_SHORT).show()
                } else LookFeelStore.setMaterialYou(it)
            }
        }

        SettingsGroup("Performance") {
            val perf = LookFeelStore.perfMode.value
            val resolved = LookFeelStore.resolvedPerf(ctx)
            Text(
                if (perf == "auto") "Auto picks ${resolved.replaceFirstChar { it.uppercase() }} for this phone. Lite stops decorative motion, Boost keeps more images ready."
                else "Lite stops decorative motion, Boost keeps more images ready. Image changes apply after a restart.",
                style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(vertical = 4.dp),
            )
            SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth().padding(vertical = 6.dp)) {
                listOf("auto" to "Auto", "lite" to "Lite", "balanced" to "Balanced", "boost" to "Boost").forEachIndexed { i, (id, label) ->
                    SegmentedButton(
                        selected = perf == id,
                        onClick = { lookFeelHaptic(view); LookFeelStore.setPerfMode(id) },
                        shape = SegmentedButtonDefaults.itemShape(index = i, count = 4),
                        label = { Text(label, maxLines = 1) },
                    )
                }
            }
        }

        SettingsGroup("Motion & feel") {
            SettingRow(Icons.Filled.TouchApp, Color(0xFF4DD0C4), "Haptic feedback", "Tactile taps on buttons and toggles", LookFeelStore.haptic.value) { LookFeelStore.setHaptic(it) }
            UiDivider()
            SettingRow(Icons.Filled.Speed, Color(0xFF82AAFF), "Smooth motion", "Prefer high refresh rate scrolling", LookFeelStore.smoothMotion.value) { LookFeelStore.setSmoothMotion(it) }
            UiDivider()
            SettingRow(Icons.Filled.MotionPhotosOff, Color(0xFFFF7EB6), "Disable animations", "Every transition snaps instantly", LookFeelStore.disableAnimations.value) { LookFeelStore.setDisableAnimations(it) }
            UiDivider()
            SettingRow(Icons.Filled.Compress, Color(0xFFFFB26B), "Compact mode", "Smaller rows with denser spacing", LookFeelStore.compactMode.value) { LookFeelStore.setCompactMode(it) }
        }
        Spacer(Modifier.height(16.dp))
    }
}

// Settings → Appearance → Status style: renderer for the status viewer's
// top progress segments. Stored in ThemeStore (persisted); "squiggly" is
// the default so the shipped look is unchanged until the user switches.
private val STATUS_STYLES = listOf(
    "default" to "Default", "wavy" to "Wavy", "squiggly" to "Squiggly"
)

@Composable
private fun StatusStyleGrid() {
    val current = ThemeStore.statusProgressStyle.value
    Column(Modifier.padding(vertical = 10.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        for (row in STATUS_STYLES.chunked(2)) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                for ((k, lbl) in row) {
                    val sel = current == k
                    StyledSurface(
                        onClick = { ThemeStore.setStatusProgressStyle(k) },
                        shape = uiShapeFor(16),
                        color = if (sel) MaterialTheme.colorScheme.primary.copy(alpha = 0.14f)
                        else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.38f),
                        modifier = Modifier.weight(1f),
                    ) {
                        Row(Modifier.padding(horizontal = 14.dp, vertical = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                            Box(Modifier.size(10.dp).clip(CircleShape)
                                .background(if (sel) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline.copy(alpha = 0.5f)))
                            Spacer(Modifier.width(10.dp))
                            Text(lbl, style = MaterialTheme.typography.bodyLarge,
                                fontWeight = if (sel) FontWeight.SemiBold else FontWeight.Normal,
                                color = if (sel) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface)
                        }
                    }
                }
                // Keep the grid aligned when the row has one item.
                if (row.size == 1) Spacer(Modifier.weight(1f))
            }
        }
    }
}

// Settings → Appearance → Voice note style: renderer for the progress
// line in voice message bubbles. Stored in ThemeStore (persisted) next
// to Status style; "default" is the shipped straight line.
private val VOICE_NOTE_STYLES = listOf(
    "default" to "Default", "wavy" to "Wavy"
)

@Composable
private fun VoiceNoteStyleGrid() {
    val current = ThemeStore.voiceNoteStyle.value
    Column(Modifier.padding(vertical = 10.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        for (row in VOICE_NOTE_STYLES.chunked(2)) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                for ((k, lbl) in row) {
                    val sel = current == k
                    StyledSurface(
                        onClick = { ThemeStore.setVoiceNoteStyle(k) },
                        shape = uiShapeFor(16),
                        color = if (sel) MaterialTheme.colorScheme.primary.copy(alpha = 0.14f)
                        else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.38f),
                        modifier = Modifier.weight(1f),
                    ) {
                        Row(Modifier.padding(horizontal = 14.dp, vertical = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                            Box(Modifier.size(10.dp).clip(CircleShape)
                                .background(if (sel) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline.copy(alpha = 0.5f)))
                            Spacer(Modifier.width(10.dp))
                            Text(lbl, style = MaterialTheme.typography.bodyLarge,
                                fontWeight = if (sel) FontWeight.SemiBold else FontWeight.Normal,
                                color = if (sel) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface)
                        }
                    }
                }
                // Keep the grid aligned when the row has one item.
                if (row.size == 1) Spacer(Modifier.weight(1f))
            }
        }
    }
}

@Composable
private fun AppearanceSettings(onOpenTextAnim: () -> Unit, onOpenMsgMotion: () -> Unit, onOpenIconStyle: () -> Unit, onOpenBlurAnim: () -> Unit, onOpenFont: () -> Unit, onOpenEmoji: () -> Unit, onOpenLookFeel: () -> Unit) {
    val ctx = LocalContext.current
    // v271 (user): the old Accent Color page is gone — palettes on the
    // Look & feel page are the only accent now. Theme + palette live on
    // the Look & feel page (Orion-style cards); this row opens it.
    SettingsGroup("Look & feel") {
        UiNavRow(
            icon = Icons.Filled.Palette,
            tint = Color(0xFFA855F7),
            title = "Look & feel",
            desc = "Theme, palette, font, motion and performance",
            value = "${LookFeelStore.currentPalette().name} · ${themeModeLabel(ThemeStore.mode.value)}",
            onClick = onOpenLookFeel,
        )
    }
    SettingsGroup("Effects") {
        UiNavRow(
            icon = Icons.Filled.BlurOn,
            tint = Color(0xFF8B7CFF),
            title = "Blur & Animation",
            desc = "Material blur, animation style and motion",
            value = if (UiAnimationSettings.materialBlurEnabled.value) "Blur on" else "Blur off",
            onClick = onOpenBlurAnim,
        )
    }

    SettingsGroup("Text") {
        UiNavRow(
            icon = Icons.Filled.Animation,
            tint = Color(0xFF82AAFF),
            title = "Text Animation",
            desc = "Typing, delete and cursor effects",
            value = if (TextAnimSettings.enabled.value) "On" else "Off",
            onClick = onOpenTextAnim,
        )
        UiDivider()
        UiNavRow(
            icon = Icons.Filled.MotionPhotosOn,
            tint = Color(0xFFE88BD0),
            title = "Message Motion",
            desc = "Entrance animation for chat messages",
            value = if (MessageMotionSettings.enabled.value) "On" else "Off",
            onClick = onOpenMsgMotion,
        )
    }

    // v190 (H): App font + Emoji + Message translation moved here from
    // General — same rows, same stores/keys, only the location changed.
    SettingsGroup("Font & Emoji") {
        ActionRow(Icons.Filled.TextFields, CAT_GENERAL, "App font", "Current: ${FontStore.appFont}  ·  preview, pick or upload .ttf/.otf") { onOpenFont() }
        ActionRow(Icons.Filled.EmojiEmotions, CAT_GENERAL, "Emoji", "Current: ${EmojiStore.selected}  ·  download & apply emoji style") { onOpenEmoji() }
    }

    SettingsGroup("Message translation") {
        Text("Double-tap any message in a chat to translate it. Pick how it works:",
            style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(vertical = 4.dp))
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf("off" to "Off", "manual" to "Double-tap", "auto" to "Auto (all)").forEach { (k, lbl) ->
                FilterChip(selected = TranslateStore.mode == k, onClick = { TranslateStore.chooseMode(k) }, label = { Text(lbl) })
            }
        }
        var tlang by remember { mutableStateOf(TranslateStore.lang) }
        Spacer(Modifier.height(8.dp))
        OutlinedTextField(tlang, { tlang = it }, label = { Text("Translate to") }, singleLine = true,
            placeholder = { Text("e.g. English, Hindi, Roman Hindi, Bangla") }, shape = uiShapeFor(14), modifier = Modifier.fillMaxWidth())
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
            FilledTonalButton(onClick = { TranslateStore.chooseLang(tlang.trim().ifBlank { "English" }); Toast.makeText(ctx, "Translate language saved", Toast.LENGTH_SHORT).show() }) { Text("Save") }
        }
    }

    SettingsGroup("Icons") {
        UiNavRow(
            icon = Icons.Filled.Category,
            tint = Color(0xFF82AAFF),
            title = "Icon Style",
            desc = "Icons across chats, composer and menus",
            value = IconPackRegistry.nameOf(IconStyleSettings.style.value),
            onClick = onOpenIconStyle,
        )
    }

    // v299: App Icon picker — the v298 picker lived in the orphaned
    // AyxAppearanceScreen (never called), so it never appeared in the app.
    // Now reachable here, right after the in-app icon style.
    SettingsGroup("App Icon") {
        AppIconPicker()
    }

    SettingsGroup("Status") {
        Text(
            "Status style",
            style = MaterialTheme.typography.bodyLarge,
            modifier = Modifier.padding(top = 4.dp),
        )
        Text(
            "Progress bar shown on top of the status viewer",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        StatusStyleGrid()
        Text(
            "Voice note style",
            style = MaterialTheme.typography.bodyLarge,
            modifier = Modifier.padding(top = 14.dp),
        )
        Text(
            "Progress line shown in voice message bubbles",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        VoiceNoteStyleGrid()
    }

}

// Settings → Appearance → Blur & Animation (opened from the Appearance
// page). Everything below moved verbatim from the Appearance page — same
// UiAnimationSettings prefs keys, same chooser dialogs, no behavior change.
@Composable
private fun BlurAnimationSettingsPage() {
    val blurEnabled by UiAnimationSettings.materialBlurEnabled
    val blurElements by UiAnimationSettings.blurElements
    val animStyle by UiAnimationSettings.animationStyle
    val motionBlur by UiAnimationSettings.motionBlurEnabled
    val scrollAnim by UiAnimationSettings.scrollAnimationEnabled
    var showElementsDialog by remember { mutableStateOf(false) }
    var showStyleDialog by remember { mutableStateOf(false) }
    SettingsGroup("Blur") {
        UiToggleRow(
            icon = Icons.Filled.BlurOn,
            tint = Color(0xFF8B7CFF),
            title = "Material Blur Effects",
            desc = "Apply a background blur effect to navigation and menus",
            checked = blurEnabled,
            onChange = { UiAnimationSettings.setMaterialBlur(it) },
        )
        UiDivider()
        UiNavRow(
            icon = Icons.Filled.Layers,
            tint = Color(0xFF6EC3E8),
            title = "Elements to have blur effect",
            desc = "Choose which UI elements use the blur effect",
            value = if (blurElements.isEmpty()) "None"
            else blurElements.sortedBy { it.ordinal }.joinToString(", ") { it.label },
            onClick = { showElementsDialog = true },
        )
    }
    SettingsGroup("Animation") {
        UiNavRow(
            icon = Icons.Filled.SwapHoriz,
            tint = Color(0xFF4DD0C4),
            title = "Animation Style",
            desc = animStyle.subtitle,
            value = animStyle.label,
            onClick = { showStyleDialog = true },
        )
        UiDivider()
        UiToggleRow(
            icon = Icons.Filled.MotionPhotosOn,
            tint = Color(0xFFE88BD0),
            title = "Motion Blur in Animation",
            desc = "Apply dynamic motion blur during zoom page transitions",
            checked = motionBlur,
            onChange = { UiAnimationSettings.setMotionBlur(it) },
        )
        UiDivider()
        UiToggleRow(
            icon = Icons.Filled.ViewCarousel,
            tint = Color(0xFF6EA8FF),
            title = "Scroll Animation",
            desc = "Fade-in animation for list items as you scroll",
            checked = scrollAnim,
            onChange = { UiAnimationSettings.setScrollAnimation(it) },
        )
    }

    if (showElementsDialog) {
        var draft by remember { mutableStateOf(blurElements) }
        AlertDialog(
            onDismissRequest = { showElementsDialog = false },
            containerColor = dialogBg().copy(alpha = ayxDialogAlpha()),
            titleContentColor = MaterialTheme.colorScheme.onSurface,
            textContentColor = MaterialTheme.colorScheme.onSurface,
            title = { Text("Elements to have blur effect") },
            text = {
                Column {
                    BlurElement.entries.forEach { element ->
                        Row(
                            Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(10.dp))
                                .clickable {
                                    draft = if (draft.contains(element)) draft - element
                                    else draft + element
                                }
                                .padding(vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Checkbox(
                                checked = draft.contains(element),
                                onCheckedChange = {
                                    draft = if (it) draft + element else draft - element
                                },
                            )
                            Text(element.label, style = MaterialTheme.typography.bodyLarge)
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    BlurElement.entries.forEach { element ->
                        val want = draft.contains(element)
                        val has = UiAnimationSettings.blurElements.value.contains(element)
                        if (want != has) UiAnimationSettings.toggleBlurElement(element)
                    }
                    showElementsDialog = false
                }) { Text("Done") }
            },
            dismissButton = {
                TextButton(onClick = { showElementsDialog = false }) { Text("Cancel") }
            },
        )
    }

    if (showStyleDialog) {
        var draft by remember { mutableStateOf(animStyle) }
        AlertDialog(
            onDismissRequest = { showStyleDialog = false },
            containerColor = dialogBg(),   // v311: opaque, readable (was see-through over the settings text)
            titleContentColor = MaterialTheme.colorScheme.onSurface,
            textContentColor = MaterialTheme.colorScheme.onSurface,
            title = { Text("Animation Style") },
            text = {
                Column(Modifier.verticalScroll(rememberScrollState())) {
                    AnimationStyle.entries.forEach { style ->
                        Row(
                            Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(10.dp))
                                .clickable { draft = style }
                                .padding(vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            RadioButton(
                                selected = draft == style,
                                onClick = { draft = style },
                            )
                            Column {
                                Text(style.label, style = MaterialTheme.typography.bodyLarge)
                                Text(
                                    style.subtitle,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    UiAnimationSettings.setAnimationStyle(draft)
                    showStyleDialog = false
                }) { Text("Done") }
            },
            dismissButton = {
                TextButton(onClick = { showStyleDialog = false }) { Text("Cancel") }
            },
        )
    }
}

// Representative icons shown as the live preview strip on the Icon Style
// page: (Material vector, AyX slot name) pairs. A pack card renders the
// pack's own glyph for each slot it covers; slots the pack doesn't cover
// show the Material vector even in the preview (no fake coverage).
private val ICON_STYLE_PREVIEW: List<Pair<androidx.compose.ui.graphics.vector.ImageVector, String>> = listOf(
    Icons.AutoMirrored.Filled.ArrowBack to "back",
    Icons.AutoMirrored.Filled.Reply to "reply",
    Icons.AutoMirrored.Filled.ArrowForward to "forward",
    Icons.Filled.DoneAll to "seen",
    Icons.Filled.Mic to "mic",
    Icons.Filled.AttachFile to "attach",
    Icons.Filled.Delete to "delete",
)

// Settings → Appearance → Icon Style (opened from the Appearance page).
// One card per style — Default plus every pack in IconPackRegistry — each
// with a preview strip of its REAL icons; tapping a card writes straight
// into IconStyleSettings, so the whole app (and this page's own chrome)
// re-renders in the picked style immediately.
@Composable
private fun IconStyleSettingsPage() {
    val cur by IconStyleSettings.style
    SettingsGroup("Icon style") {
        Column(Modifier.padding(vertical = 6.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            IconStyleCard(
                styleId = IconStyleSettings.DEFAULT,
                name = "Default",
                desc = "The app's original Material icons",
                selected = cur == IconStyleSettings.DEFAULT,
                onClick = { IconStyleSettings.setStyle(IconStyleSettings.DEFAULT) },
            )
            IconPackRegistry.styles.forEach { pack ->
                IconStyleCard(
                    styleId = pack.id,
                    name = pack.displayName,
                    desc = "${pack.description} · ${pack.glyphs.size} icons themed · pack by ${pack.author}",
                    selected = cur == pack.id,
                    onClick = { IconStyleSettings.setStyle(pack.id) },
                )
            }
        }
    }
    Text(
        "Every pack covers a different set of icons. Icons a pack doesn't cover keep their original Material look in that style.",
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.padding(start = 6.dp, top = 2.dp),
    )
}

@Composable
private fun IconStyleCard(styleId: Int, name: String, desc: String, selected: Boolean, onClick: () -> Unit) {
    val tint = MaterialTheme.colorScheme.onSurface
    StyledSurface(
        onClick = onClick,
        shape = uiShapeFor(16),
        color = if (selected) MaterialTheme.colorScheme.primary.copy(alpha = 0.14f)
        else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.38f),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(Modifier.padding(14.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    name,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.weight(1f),
                )
                if (selected) {
                    Box(
                        Modifier.size(26.dp).clip(CircleShape).background(MaterialTheme.colorScheme.primary),
                        contentAlignment = Alignment.Center,
                    ) {
                        AyxIcon(Icons.Filled.Check, "Selected", tint = Color.White, modifier = Modifier.size(16.dp))
                    }
                }
            }
            Spacer(Modifier.height(4.dp))
            Text(desc, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Spacer(Modifier.height(12.dp))
            // Preview strip — this card always shows ITS OWN style: a pack
            // card renders the pack's actual glyphs for the slots it
            // covers (slots it doesn't cover show the Material vector,
            // exactly like in the app), and the Default card renders raw
            // Material icons (bypassing AyxIcon on purpose, so an active
            // pack style can't leak into it).
            val pack = IconPackRegistry.pack(styleId)
            Row(horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                ICON_STYLE_PREVIEW.forEach { (vector, slot) ->
                    if (pack != null && PackGlyphStore.bitmap(pack, slot) != null) {
                        PackGlyph(pack, slot, null, modifier = Modifier.size(24.dp), tint = tint)
                    } else {
                        Icon(vector, null, tint = tint, modifier = Modifier.size(24.dp))
                    }
                }
            }
        }
    }
}

private class TextAnimSelSpec(
    val title: String,
    val options: List<String>,
    val current: Int,
    val apply: (Int) -> Unit,
)

// Settings → Appearance → Text Animation (opened from the Appearance page).
// Every row writes straight into TextAnimSettings, so changes apply live to
// the chat composer and to the preview above.
@Composable
private fun TextAnimationSettings() {
    val cfg = TextAnimSettings
    val enabled by cfg.enabled
    val speed by cfg.speed
    val curve by cfg.curve
    val blur by cfg.blur
    val slide by cfg.slide
    val scaleA by cfg.scale
    val rotateA by cfg.rotate
    val delFade by cfg.deleteFade
    // v213: delScatter removed — scatter effect deleted.
    val style by cfg.burstStyle
    val amount by cfg.burstAmount
    val sendBurst by cfg.sendBurst
    val cursor by cfg.cursor
    val pace by cfg.cursorPace
    val blink by cfg.blink
    val liquidCursor by cfg.liquidCursor
    val liquidSelection by cfg.liquidSelection
    val shape by cfg.cursorShape
    val ccolor by cfg.cursorColor
    val trail by cfg.cursorTrail
    val haptic by cfg.haptic
    var openSel by remember { mutableStateOf<String?>(null) }

    SettingsGroup("Preview") {
        Column(Modifier.padding(vertical = 8.dp)) {
            TextAnimPreview()
        }
    }
    SettingsGroup("Text animation") {
        UiToggleRow(
            icon = Icons.Filled.Animation, tint = Color(0xFF82AAFF),
            title = "Text animation",
            desc = "Animate typing, deleting and the cursor in the message box",
            checked = enabled, onChange = { cfg.setEnabled(it) },
        )
    }
    SettingsGroup("Appearance") {
        UiNavRow(
            icon = Icons.Filled.Speed, tint = Color(0xFF4DD0C4),
            title = "Speed", desc = "How fast new letters animate in",
            value = cfg.SPEED_LABELS[speed], onClick = { openSel = "speed" },
        )
        UiDivider()
        UiNavRow(
            icon = Icons.Filled.Timeline, tint = Color(0xFF82AAFF),
            title = "Curve", desc = "Easing curve for letter animations",
            value = cfg.CURVE_LABELS[curve], onClick = { openSel = "curve" },
        )
        UiDivider()
        UiToggleRow(
            icon = Icons.Filled.BlurOn, tint = Color(0xFF8B7CFF),
            title = "From blur", desc = "Letters sharpen in from a blur",
            checked = blur, onChange = { cfg.setBlur(it) },
        )
        UiDivider()
        UiToggleRow(
            icon = Icons.Filled.ArrowDownward, tint = Color(0xFF6EC3E8),
            title = "Slide from above", desc = "Letters drop in from above",
            checked = slide, onChange = { cfg.setSlide(it) },
        )
        UiDivider()
        UiToggleRow(
            icon = Icons.Filled.ZoomIn, tint = Color(0xFF4DD07A),
            title = "Grow from a point", desc = "Letters scale up as they appear",
            checked = scaleA, onChange = { cfg.setScale(it) },
        )
        UiDivider()
        UiToggleRow(
            icon = Icons.Filled.RotateRight, tint = Color(0xFFFFB26B),
            title = "Rotate in", desc = "Letters rotate into place",
            checked = rotateA, onChange = { cfg.setRotate(it) },
        )
    }
    SettingsGroup("Deletion") {
        UiToggleRow(
            icon = Icons.Filled.VisibilityOff, tint = Color(0xFFB69DF8),
            title = "Fade out", desc = "Deleted letters fade away as ghosts",
            checked = delFade, onChange = { cfg.setDeleteFade(it) },
        )
        UiDivider()
        // v213: Scatter effect REMOVED per user order — too big/obtrusive, plain text only.
        UiToggleRow(
            icon = Icons.AutoMirrored.Filled.Send, tint = Color(0xFF4DD0C4),
            title = "Burst into send button", desc = "On send, the text flies into the send button",
            checked = sendBurst, onChange = { cfg.setSendBurst(it) },
        )
    }
    SettingsGroup("Cursor") {
        UiToggleRow(
            icon = Icons.Filled.Gesture, tint = Color(0xFF82AAFF),
            title = "Smooth cursor", desc = "The cursor glides instead of jumping",
            checked = cursor, onChange = { cfg.setCursor(it) },
        )
        UiDivider()
        UiNavRow(
            icon = Icons.Filled.Speed, tint = Color(0xFF4DD0C4),
            title = "Cursor speed", desc = "How fast the cursor glides",
            value = cfg.PACE_LABELS[pace], onClick = { openSel = "pace" },
        )
        UiDivider()
        UiNavRow(
            icon = Icons.Filled.FormatShapes, tint = Color(0xFFFFB26B),
            title = "Cursor shape", desc = "Shape of the typing cursor",
            value = cfg.SHAPE_LABELS[shape], onClick = { openSel = "shape" },
        )
        UiDivider()
        UiNavRow(
            icon = Icons.Filled.Palette, tint = Color(0xFFFF7EB6),
            title = "Cursor color", desc = "Color of the typing cursor",
            value = cfg.COLOR_LABELS[ccolor], onClick = { openSel = "ccolor" },
        )
        UiDivider()
        UiToggleRow(
            icon = Icons.Filled.FlashOn, tint = Color(0xFFFFD54F),
            title = "Soft blinking", desc = "Cursor gently fades in and out when idle",
            checked = blink, onChange = { cfg.setBlink(it) },
        )
        UiDivider()
        UiToggleRow(
            icon = Icons.Filled.WaterDrop, tint = Color(0xFF4DD0E1),
            title = "Liquid cursor", desc = "Cursor stretches while it moves",
            checked = liquidCursor, onChange = { cfg.setLiquidCursor(it) },
        )
        UiDivider()
        UiToggleRow(
            icon = Icons.Filled.SelectAll, tint = Color(0xFF8B7CFF),
            title = "Liquid selection", desc = "Animated highlight when selecting text",
            checked = liquidSelection, onChange = { cfg.setLiquidSelection(it) },
        )
        UiDivider()
        UiToggleRow(
            icon = Icons.Filled.BlurLinear, tint = Color(0xFF6EC3E8),
            title = "Cursor trail", desc = "Fading trail when the cursor jumps",
            checked = trail, onChange = { cfg.setCursorTrail(it) },
        )
    }
    SettingsGroup("Feedback") {
        UiToggleRow(
            icon = Icons.Filled.Vibration, tint = Color(0xFF4DD07A),
            title = "Haptic feedback", desc = "Tiny vibration while typing",
            checked = haptic, onChange = { cfg.setHaptic(it) },
        )
    }

    val spec: TextAnimSelSpec? = when (openSel) {
        "speed" -> TextAnimSelSpec("Speed", cfg.SPEED_LABELS, speed) { cfg.setSpeed(it) }
        "curve" -> TextAnimSelSpec("Curve", cfg.CURVE_LABELS, curve) { cfg.setCurve(it) }
        "style" -> TextAnimSelSpec("Scatter into", cfg.STYLE_LABELS, style) { cfg.setBurstStyle(it) }
        "amount" -> TextAnimSelSpec("Particle amount", cfg.AMOUNT_LABELS, amount) { cfg.setBurstAmount(it) }
        "pace" -> TextAnimSelSpec("Cursor speed", cfg.PACE_LABELS, pace) { cfg.setCursorPace(it) }
        "shape" -> TextAnimSelSpec("Cursor shape", cfg.SHAPE_LABELS, shape) { cfg.setCursorShape(it) }
        "ccolor" -> TextAnimSelSpec("Cursor color", cfg.COLOR_LABELS, ccolor) { cfg.setCursorColor(it) }
        else -> null
    }
    if (spec != null) {
        var draft by remember(openSel) { mutableStateOf(spec.current) }
        AlertDialog(
            onDismissRequest = { openSel = null },
            containerColor = dialogBg().copy(alpha = ayxDialogAlpha()),
            titleContentColor = MaterialTheme.colorScheme.onSurface,
            textContentColor = MaterialTheme.colorScheme.onSurface,
            title = { Text(spec.title) },
            text = {
                Column {
                    spec.options.forEachIndexed { i, lbl ->
                        Row(
                            Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(10.dp))
                                .clickable { draft = i }
                                .padding(vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            RadioButton(
                                selected = draft == i,
                                onClick = { draft = i },
                            )
                            Text(lbl, style = MaterialTheme.typography.bodyLarge)
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    spec.apply(draft)
                    openSel = null
                }) { Text("Done") }
            },
            dismissButton = {
                TextButton(onClick = { openSel = null }) { Text("Cancel") }
            },
        )
    }
}

// Settings → Appearance → Message Motion (opened from the Appearance page).
// Groups mirror the feature's own layout: Incoming / My messages / Chat
// opening / Scrolling. Every row writes straight into MessageMotionSettings,
// so changes apply live to the chat and to the preview above.
@Composable
private fun MessageMotionSettingsPage() {
    val cfg = MessageMotionSettings
    val enabled by cfg.enabled
    val inStyle by cfg.inStyle
    val inSpeed by cfg.inSpeed
    val outStyle by cfg.outStyle
    val outSpeed by cfg.outSpeed
    val cascade by cfg.cascade
    val scrollStyle by cfg.scrollStyle
    val scrollSpeed by cfg.scrollSpeed
    var openSel by remember { mutableStateOf<String?>(null) }

    SettingsGroup("Preview") {
        Column(Modifier.padding(vertical = 8.dp)) {
            MessageMotionPreview()
        }
    }
    SettingsGroup("Message motion") {
        UiToggleRow(
            icon = Icons.Filled.MotionPhotosOn, tint = Color(0xFFE88BD0),
            title = "Message motion",
            desc = "Animate chat messages as they appear",
            checked = enabled, onChange = { cfg.setEnabled(it) },
        )
    }
    SettingsGroup("Incoming") {
        UiNavRow(
            icon = Icons.Filled.Animation, tint = Color(0xFF82AAFF),
            title = "Effect", desc = "How messages from others appear",
            value = cfg.STYLE_LABELS[inStyle], onClick = { openSel = "in_style" },
        )
        UiDivider()
        UiNavRow(
            icon = Icons.Filled.Speed, tint = Color(0xFF4DD0C4),
            title = "Speed", desc = "Animation speed for incoming messages",
            value = cfg.SPEED_LABELS[inSpeed], onClick = { openSel = "in_speed" },
        )
    }
    SettingsGroup("My messages") {
        UiNavRow(
            icon = Icons.AutoMirrored.Filled.Send, tint = Color(0xFF4DD0C4),
            title = "Effect", desc = "How your sent messages appear",
            value = cfg.STYLE_LABELS[outStyle], onClick = { openSel = "out_style" },
        )
        UiDivider()
        UiNavRow(
            icon = Icons.Filled.Speed, tint = Color(0xFF6EA8FF),
            title = "Speed", desc = "Animation speed for your messages",
            value = cfg.SPEED_LABELS[outSpeed], onClick = { openSel = "out_speed" },
        )
    }
    SettingsGroup("Chat opening") {
        UiToggleRow(
            icon = Icons.Filled.Layers, tint = Color(0xFF6EC3E8),
            title = "Wave on open",
            desc = "Messages appear one by one from bottom to top",
            checked = cascade, onChange = { cfg.setCascade(it) },
        )
    }
    SettingsGroup("Scrolling") {
        UiNavRow(
            icon = Icons.Filled.SwapHoriz, tint = Color(0xFF4DD0C4),
            title = "Effect", desc = "How messages appear while scrolling",
            value = cfg.STYLE_LABELS[scrollStyle], onClick = { openSel = "scroll_style" },
        )
        UiDivider()
        UiNavRow(
            icon = Icons.Filled.Speed, tint = Color(0xFFFFB26B),
            title = "Speed", desc = "Animation speed while scrolling",
            value = cfg.SPEED_LABELS[scrollSpeed], onClick = { openSel = "scroll_speed" },
        )
    }
    Text("Voice messages keep their usual behavior.", style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(start = 6.dp, top = 2.dp))

    val spec: TextAnimSelSpec? = when (openSel) {
        "in_style" -> TextAnimSelSpec("Incoming effect", cfg.STYLE_LABELS, inStyle) { cfg.setInStyle(it) }
        "in_speed" -> TextAnimSelSpec("Incoming speed", cfg.SPEED_LABELS, inSpeed) { cfg.setInSpeed(it) }
        "out_style" -> TextAnimSelSpec("My messages effect", cfg.STYLE_LABELS, outStyle) { cfg.setOutStyle(it) }
        "out_speed" -> TextAnimSelSpec("My messages speed", cfg.SPEED_LABELS, outSpeed) { cfg.setOutSpeed(it) }
        "scroll_style" -> TextAnimSelSpec("Scrolling effect", cfg.STYLE_LABELS, scrollStyle) { cfg.setScrollStyle(it) }
        "scroll_speed" -> TextAnimSelSpec("Scrolling speed", cfg.SPEED_LABELS, scrollSpeed) { cfg.setScrollSpeed(it) }
        else -> null
    }
    if (spec != null) {
        var draft by remember(openSel) { mutableStateOf(spec.current) }
        AlertDialog(
            onDismissRequest = { openSel = null },
            containerColor = dialogBg().copy(alpha = ayxDialogAlpha()),
            titleContentColor = MaterialTheme.colorScheme.onSurface,
            textContentColor = MaterialTheme.colorScheme.onSurface,
            title = { Text(spec.title) },
            text = {
                Column {
                    spec.options.forEachIndexed { i, lbl ->
                        Row(
                            Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(10.dp))
                                .clickable { draft = i }
                                .padding(vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            RadioButton(
                                selected = draft == i,
                                onClick = { draft = i },
                            )
                            Text(lbl, style = MaterialTheme.typography.bodyLarge)
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    spec.apply(draft)
                    openSel = null
                }) { Text("Done") }
            },
            dismissButton = {
                TextButton(onClick = { openSel = null }) { Text("Cancel") }
            },
        )
    }
}

@Composable
private fun UiToggleRow(
    icon: ImageVector,
    tint: Color,
    title: String,
    desc: String,
    checked: Boolean,
    onChange: (Boolean) -> Unit,
) {
    Row(
        Modifier.fillMaxWidth().padding(vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            Modifier.size(44.dp).clip(uiShapeFor(12))
                .background(tint.copy(alpha = 0.16f)),
            contentAlignment = Alignment.Center,
        ) {
            AyxIcon(icon, null, tint = tint, modifier = Modifier.size(24.dp))
        }
        Spacer(Modifier.width(14.dp))
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.bodyLarge)
            Text(desc, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Switch(checked = checked, onCheckedChange = onChange)
    }
}

@Composable
private fun UiNavRow(
    icon: ImageVector,
    tint: Color,
    title: String,
    desc: String,
    value: String,
    onClick: () -> Unit,
) {
    Row(
        Modifier.fillMaxWidth().clip(uiShapeFor(12)).clickable(onClick = onClick)
            .padding(vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            Modifier.size(44.dp).clip(uiShapeFor(12))
                .background(tint.copy(alpha = 0.16f)),
            contentAlignment = Alignment.Center,
        ) {
            AyxIcon(icon, null, tint = tint, modifier = Modifier.size(24.dp))
        }
        Spacer(Modifier.width(14.dp))
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.bodyLarge)
            Text(
                "$desc · $value",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        AyxIcon(
            Icons.AutoMirrored.Filled.KeyboardArrowRight, null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun UiDivider() {
    // v271 Orion: no hairlines between settings rows — rows are
    // separated by a 2dp gap of the section container behind them.
    Spacer(Modifier.height(2.dp))
}

private fun normalizeWebUrl(raw: String): String {
    val trimmed = raw.trim().trimEnd('.', ',', '!', '?', ')', ']', '"', '\'', ';')
    return when {
        trimmed.startsWith("http://", ignoreCase = true) || trimmed.startsWith("https://", ignoreCase = true) -> trimmed
        trimmed.contains("://") || trimmed.startsWith("mailto:", ignoreCase = true) || trimmed.startsWith("upi:", ignoreCase = true) -> trimmed
        else -> "https://$trimmed"
    }
}

private fun openUrl(ctx: Context, url: String) {
    // v230: wa.me links — show toast with number (deep link not implemented yet)
    val waMeRegex = Regex("""wa\.me/(\d+)""", RegexOption.IGNORE_CASE)
    val waMatch = waMeRegex.find(url)
    if (waMatch != null) {
        val number = waMatch.groupValues[1]
        android.widget.Toast.makeText(ctx, "Chat: " + number, android.widget.Toast.LENGTH_SHORT).show()
        return
    }
    val finalUrl = normalizeWebUrl(url)
    val intent = Intent(Intent.ACTION_VIEW, Uri.parse(finalUrl)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    if (runCatching { ctx.startActivity(intent) }.isFailure) {
        runCatching {
            ctx.startActivity(Intent.createChooser(intent, "Open link").addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        }.onFailure {
            android.widget.Toast.makeText(ctx, "No browser found to open link", android.widget.Toast.LENGTH_SHORT).show()
        }
    }
}

private fun openMail(ctx: Context, email: String) {
    val uri = Uri.parse("mailto:$email")
    val gmail = Intent(Intent.ACTION_SENDTO, uri).apply {
        setPackage("com.google.android.gm")
        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    }
    if (runCatching { gmail.resolveActivity(ctx.packageManager) != null }.getOrDefault(false)) {
        if (runCatching { ctx.startActivity(gmail) }.isSuccess) return
    }
    val generic = Intent(Intent.ACTION_SENDTO, uri).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    if (runCatching { generic.resolveActivity(ctx.packageManager) != null }.getOrDefault(false)) {
        runCatching { ctx.startActivity(generic) }
    } else {
        runCatching {
            ctx.startActivity(Intent.createChooser(Intent(Intent.ACTION_SENDTO, uri), "Open email app").addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        }.onFailure {
            Toast.makeText(ctx, "No email app found", Toast.LENGTH_SHORT).show()
        }
    }
}

// Light string hiding for developer identity + links: decoded at runtime, so a decompile/`strings`
// pass on the APK does not reveal them in plaintext. Not encryption — just keeps casual re-mods away.
// ===== Support Development: UPI (India) + crypto (other countries). All addresses/links are AES-encrypted
// (see AyxHere) and QR codes are generated at runtime, so nothing is plainly visible in a decompile/re-mod.
// and QR codes are generated at runtime, so nothing is plainly visible in a decompile/re-mod. =====
@Composable
private fun SupportSettings(ctx: Context) {
    val clip = LocalClipboardManager.current
    fun copy(v: String) { clip.setText(AnnotatedString(v)); Toast.makeText(ctx, "Copied", Toast.LENGTH_SHORT).show() }

    val bep20  = AyxHere.bep20
    val trc20  = AyxHere.trc20
    val erc20  = AyxHere.erc20
    val binUrl = AyxHere.binanceUrl

    Text("Your support keeps AyX free and updated ❤️", style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(start = 6.dp))

    Text("SUPPORT · INDIA (UPI)", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary, modifier = Modifier.padding(start = 6.dp))
    val upiId = "rajib@revolut"
    val upiUri = "upi://pay?pa=$upiId&pn=Raju&cu=INR"
    PayCard("UPI", "India — scan or tap to pay", upiUri, upiId,
        actionLabel = "Open UPI App",
        onAction = { openUrl(ctx, upiUri) },
        onCopy = { copy(upiId) })

    Text("SUPPORT · OTHER COUNTRIES (USDT)", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary, modifier = Modifier.padding(start = 6.dp))
    PayCard("USDT · BEP20", "BNB Smart Chain (BSC)", bep20, bep20, onCopy = { copy(bep20) })
    PayCard("USDT · TRC20", "Tron network", trc20, trc20, onCopy = { copy(trc20) })
    PayCard("USDT · ERC20", "Ethereum network", erc20, erc20, onCopy = { copy(erc20) })

    StyledSurface(onClick = { openUrl(ctx, binUrl) }, shape = uiShapeFor(16), color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.38f), modifier = Modifier.fillMaxWidth()) {
        Row(Modifier.padding(14.dp).fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            IconChip(Icons.Filled.Bolt, WARN_AMBER)
            Spacer(Modifier.width(14.dp))
            Column(Modifier.weight(1f)) {
                Text("Binance — Pay directly", style = MaterialTheme.typography.bodyLarge)
                Text("Opens the Binance app to pay instantly", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            AyxIcon(Icons.AutoMirrored.Filled.KeyboardArrowRight, null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }

    Spacer(Modifier.height(8.dp))
    Text(AyxHere.builtBy,
        style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant,
        textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth().padding(vertical = 6.dp))
}

@Composable
private fun PayCard(title: String, subtitle: String, qrContent: String, address: String,
                    actionLabel: String? = null, onAction: (() -> Unit)? = null, onCopy: () -> Unit) {
    val qr = remember(qrContent) { QrGen.make(qrContent) }
    StyledSurface(shape = uiShapeFor(22), color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.42f), modifier = Modifier.fillMaxWidth()) {
        Column(Modifier.padding(18.dp).fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
                Text(title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Box(Modifier.clip(uiShapeFor(18)).background(Color.White).padding(12.dp)) {
                if (qr != null) Image(qr, "qr", Modifier.size(200.dp), filterQuality = FilterQuality.None)
                else Box(Modifier.size(200.dp), contentAlignment = Alignment.Center) { CircularProgressIndicator() }
            }
            StyledSurface(shape = uiShapeFor(16), color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.06f), modifier = Modifier.fillMaxWidth()) {
                Row(Modifier.padding(start = 14.dp, end = 4.dp, top = 8.dp, bottom = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text(address, style = MaterialTheme.typography.bodySmall, modifier = Modifier.weight(1f), maxLines = 3, fontFamily = androidx.compose.ui.text.font.FontFamily.Monospace)
                    IconButton(onClick = onCopy) { AyxIcon(Icons.Filled.ContentCopy, "copy", tint = MaterialTheme.colorScheme.primary) }
                }
            }
            if (actionLabel != null && onAction != null) {
                Button(onClick = onAction, modifier = Modifier.fillMaxWidth(), colors = ButtonDefaults.buttonColors(containerColor = AYX_GREEN)) {
                    AyxIcon(Icons.AutoMirrored.Filled.Send, null, modifier = Modifier.size(18.dp)); Spacer(Modifier.width(8.dp)); Text(actionLabel)
                }
            }
        }
    }
}

@Composable
private fun LinkRow(icon: androidx.compose.ui.graphics.vector.ImageVector, tint: Color, title: String, sub: String?, onClick: () -> Unit) {
    StyledSurface(onClick = onClick, shape = uiShapeFor(16), color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.38f), modifier = Modifier.fillMaxWidth()) {
        Row(Modifier.padding(14.dp).fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            IconChip(icon, tint)
            Spacer(Modifier.width(14.dp))
            Column(Modifier.weight(1f)) {
                Text(title, style = MaterialTheme.typography.bodyLarge)
                if (sub != null) Text(sub, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            AyxIcon(Icons.AutoMirrored.Filled.KeyboardArrowRight, null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

// Like LinkRow, but the leading icon is any composable (used for the real brand glyphs below).
@Composable
private fun LinkRowSlot(leading: @Composable () -> Unit, title: String, sub: String?, onClick: () -> Unit) {
    StyledSurface(onClick = onClick, shape = uiShapeFor(16), color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.38f), modifier = Modifier.fillMaxWidth()) {
        Row(Modifier.padding(14.dp).fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(40.dp).clip(uiShapeFor(12)).background(MaterialTheme.colorScheme.onSurface.copy(alpha = 0.06f)), contentAlignment = Alignment.Center) { leading() }
            Spacer(Modifier.width(14.dp))
            Column(Modifier.weight(1f)) {
                Text(title, style = MaterialTheme.typography.bodyLarge)
                if (sub != null) Text(sub, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            AyxIcon(Icons.AutoMirrored.Filled.KeyboardArrowRight, null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

// The real Instagram mark: rounded-square + lens + corner dot, in the brand gradient.
@Composable
private fun InstagramGlyph(size: androidx.compose.ui.unit.Dp) {
    val grad = Brush.linearGradient(listOf(Color(0xFFFEDA77), Color(0xFFF58529), Color(0xFFDD2A7B), Color(0xFF8134AF), Color(0xFF515BD4)))
    Canvas(Modifier.size(size)) {
        val s = this.size.minDimension
        val sw = s * 0.095f
        val pad = sw / 2f + s * 0.05f
        val rr = s * 0.30f
        drawRoundRect(brush = grad, topLeft = Offset(pad, pad), size = Size(s - 2f * pad, s - 2f * pad), cornerRadius = CornerRadius(rr, rr), style = Stroke(sw))
        drawCircle(brush = grad, radius = s * 0.19f, center = Offset(s / 2f, s / 2f), style = Stroke(sw))
        drawCircle(brush = grad, radius = s * 0.05f, center = Offset(s * 0.71f, s * 0.29f))
    }
}

// The real Telegram mark: blue disc with a white paper plane.
@Composable
private fun TelegramGlyph(size: androidx.compose.ui.unit.Dp) {
    val tg = Brush.linearGradient(listOf(Color(0xFF2AABEE), Color(0xFF229ED9)))
    Canvas(Modifier.size(size)) {
        val s = this.size.minDimension
        drawCircle(brush = tg, radius = s / 2f, center = Offset(s / 2f, s / 2f))
        val body = androidx.compose.ui.graphics.Path().apply {
            moveTo(s * 0.22f, s * 0.49f)
            lineTo(s * 0.79f, s * 0.27f)
            lineTo(s * 0.645f, s * 0.75f)
            lineTo(s * 0.47f, s * 0.585f)
            close()
        }
        drawPath(body, Color.White)
        val fold = androidx.compose.ui.graphics.Path().apply {
            moveTo(s * 0.47f, s * 0.585f)
            lineTo(s * 0.645f, s * 0.75f)
            lineTo(s * 0.44f, s * 0.67f)
            close()
        }
        drawPath(fold, Color(0xFFC8E6F7))
    }
}

@Composable
private fun AboutSettings(ctx: Context, onLogout: () -> Unit) {
    val ver = remember { runCatching { ctx.packageManager.getPackageInfo(ctx.packageName, 0).versionName }.getOrNull() ?: "" }
    var confirm by remember { mutableStateOf(false) }
    var showPrivacy by remember { mutableStateOf(false) }
    val artId = remember { ctx.resources.getIdentifier("about_art", "drawable", ctx.packageName) }
    val art = remember(artId) { if (artId != 0) runCatching { BitmapFactory.decodeResource(ctx.resources, artId)?.asImageBitmap() }.getOrNull() else null }

    StyledSurface(shape = uiShapeFor(20), color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.38f), modifier = Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(APP_NAME, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            Text("Version" + " " + ver, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text("Runs locally on your device. No data is collected. AI reply (if enabled) sends message text only to the API you configure.",
                style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }

    if (art != null) Image(art, null, Modifier.fillMaxWidth().clip(uiShapeFor(20)), contentScale = ContentScale.FillWidth)

    StyledSurface(shape = uiShapeFor(20), color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.38f), modifier = Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text(AyxHere.aboutHey, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
        }
    }

    Text("CONNECT", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary, modifier = Modifier.padding(start = 6.dp))
    LinkRowSlot({ InstagramGlyph(21.dp) }, AyxHere.igLabel, "Instagram") { openUrl(ctx, AyxHere.igUrl) }
    LinkRowSlot({ TelegramGlyph(21.dp) }, AyxHere.tgLabel, "Telegram") { openUrl(ctx, AyxHere.tgUrl) }

    LinkRow(Icons.Filled.Email, IOS_BLUE, "suppy@imayx.in", "Email") { openMail(ctx, "suppy@imayx.in") }
    LinkRow(Icons.Filled.Language, CAT_WALLPAPER, "Website", "Personal site") { openUrl(ctx, AyxHere.webUrl) }

    Text("LEGAL", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary, modifier = Modifier.padding(start = 6.dp))
    LinkRow(Icons.Filled.Shield, AYX_GREEN, "Privacy Policy", "How your data is handled") { showPrivacy = true }

    Text("ACCOUNT", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary, modifier = Modifier.padding(start = 6.dp))
    OutlinedButton(onClick = { confirm = true }, modifier = Modifier.fillMaxWidth(),
        colors = ButtonDefaults.outlinedButtonColors(contentColor = ERR_RED),
        border = androidx.compose.foundation.BorderStroke(1.dp, ERR_RED.copy(alpha = 0.6f))) {
        AyxIcon(Icons.AutoMirrored.Filled.Logout, null); Spacer(Modifier.width(8.dp)); Text("Unlink / reset")
    }
    if (showPrivacy) {
        AlertDialog(onDismissRequest = { showPrivacy = false },
            containerColor = dialogBg(),
            shape = uiShapeFor(22),
            icon = { AyxIcon(Icons.Filled.Shield, null, tint = AYX_GREEN) },
            title = { Text("Privacy Policy") },
            text = { Column(Modifier.heightIn(max = 420.dp).verticalScroll(rememberScrollState())) { Text(PRIVACY_TEXT, style = MaterialTheme.typography.bodySmall) } },
            confirmButton = { TextButton(onClick = { showPrivacy = false }) { Text("Close", color = AYX_GREEN) } })
    }
    if (confirm) {
        AlertDialog(onDismissRequest = { confirm = false },
            containerColor = dialogBg(),
            icon = { AyxIcon(Icons.AutoMirrored.Filled.Logout, null, tint = ERR_RED) },
            title = { Text("Unlink this device?") },
            text = { Text("This logs out the WhatsApp session and clears local data (chats, statuses, media cache). You'll need to link again with QR or pairing code.") },
            confirmButton = { TextButton(onClick = { confirm = false; onLogout() }) { Text("Unlink", color = ERR_RED) } },
            dismissButton = { TextButton(onClick = { confirm = false }) { Text("Cancel") } })
    }
}

@Composable
private fun ToggleRow(label: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
        Text(label, Modifier.weight(1f))
        Switch(checked = checked, onCheckedChange = onChange)
    }
}

/**
 * v149: does the private auth dir hold a PAIRED session? The only honest
 * signal is creds.me (modern Baileys leaves creds.registered=false even on
 * fully paired logins — trusting that field was the v148 lockup). Blocking
 * file IO — call from Dispatchers.IO. Never throws.
 */
/** v291: ensure the ACTIVE account's gateway is running before a send or a
 * recovery attempt. Account 1 lives in the main process (NodeRuntime);
 * account 2 lives in the :gateway2 process (Gateway2Service). Never
 * starts the wrong account's gateway — starting account 2's node in the
 * main process would be a second nativeStart and SIGABRT the app. */
private fun ensureActiveGateway(ctx: Context) {
    if (AccountStore.activeId() == "2") Gateway2Service.start(ctx) else NodeRuntime.ensureStarted(ctx)
}

/** v291: [authDir] is the account's auth dir ("auth" or "auth2") — the
 * paired-session check must look at the ACTIVE account's creds, not
 * always account 1's, or a paired account 2 would be shown the QR screen
 * (and an unpaired account 1 would show "Restoring…" forever). */
private fun localPairedSession(ctx: Context, authDir: String = "auth"): Boolean = runCatching {
    val creds = File(ctx.noBackupFilesDir, "$authDir/creds.json")
    if (!creds.isFile || creds.length() == 0L) return false
    val me = JSONObject(creds.readText()).optJSONObject("me")
    !me?.optString("id").isNullOrBlank()
}.getOrDefault(false)

/**
 * v149: shown while a paired session exists locally but the gateway has
 * not finished restoring it. Deliberately has NO QR card and NO pairing
 * UI — for this user no QR exists. The escape hatch (full logout/reset)
 * covers a session the server has silently killed without the gateway
 * raising needRelogin.
 */
@Composable
private fun RestoringScreen(onReset: () -> Unit, gatewayDown: Boolean = false, lastError: String? = null, onRestart: () -> Unit = {}) {
    // v296: solid background — without it the chat list behind shows
    // through during the restoring -> home AnimatedContent flip and the
    // "Restoring your session…" text overlaps the "No chats yet" empty
    // state (screenshot 1). The restoring text and the empty-state text
    // must never be visible at the same time.
    Column(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background).verticalScroll(rememberScrollState()).padding(horizontal = 22.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        Spacer(Modifier.height(44.dp))
        Text(APP_NAME, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
        Spacer(Modifier.height(8.dp))
        Text("Restoring your session…", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Spacer(Modifier.height(36.dp))
        CircularProgressIndicator(color = AYX_GREEN, strokeWidth = 3.dp)
        Spacer(Modifier.height(20.dp))
        Text("Your WhatsApp login is saved on this device — no QR needed.\nConnecting to WhatsApp…", color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodySmall)
        // v198: "Connecting…" while the gateway itself is down is a lie
        // by omission — after the 20 s grace, say so and offer the one
        // recovery that works (fresh process). The 90 s timeout + QR
        // fallback still fire on their own schedule.
        if (gatewayDown) {
            Spacer(Modifier.height(16.dp))
            Text("The gateway isn't responding.", color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodySmall)
            Spacer(Modifier.height(12.dp))
            Button(onClick = onRestart) { Text("Restart app") }
        }
        // v198: surface the gateway's own last error (e.g. 440/401) so
        // "stuck at Connecting" stops being a black box.
        if (lastError != null) {
            Spacer(Modifier.height(16.dp))
            Text("Last connection error: $lastError", color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodySmall)
        }
        Spacer(Modifier.height(30.dp))
        TextButton(onClick = onReset) { Text("Taking too long? Log out and link again") }
        Spacer(Modifier.height(30.dp))
    }
}

@Composable
private fun LinkScreen(qr: ImageBitmap?, pairingCode: String?, onPair: (String) -> Unit, onReset: () -> Unit, zombieGateway: Boolean = false, onWebsitePair: () -> Unit = {}, onBack: (() -> Unit)? = null) {
    // v201: the Drive session-restore button lived here until v200; per user
    // order it is removed from the QR/link screen — session restore now
    // lives only in Settings → Sync. Nothing on this screen touches
    // Google/Drive anymore.
    val ctx = LocalContext.current

    // v292: second-account link screen only (onBack != null) — a visible
    // back button AND the system back press both return to the original
    // account (account 1's chats). Never exits the app from here. On
    // first-time setup onBack is null: no account to return to, back
    // exits as before.
    if (onBack != null) BackHandler { onBack() }

    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 22.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        if (onBack != null) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = onBack) { AyxIcon(Icons.AutoMirrored.Filled.ArrowBack, "back") }
            }
        }
        Spacer(Modifier.height(44.dp))
        Box(Modifier.size(76.dp).clip(uiShapeFor(22)).background(Brush.linearGradient(listOf(AYX_GREEN, IOS_BLUE))), contentAlignment = Alignment.Center) {
            AyxIcon(Icons.Filled.QrCode2, null, tint = Color.White, modifier = Modifier.size(40.dp))
        }
        Spacer(Modifier.height(16.dp))
        Text(APP_NAME, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
        Text("Link your WhatsApp to get started", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Spacer(Modifier.height(24.dp))
        // QR card (scan this from WhatsApp on your phone)
        StyledSurface(shape = uiShapeFor(26), color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.40f), modifier = Modifier.fillMaxWidth()) {
            Box(Modifier.padding(18.dp), contentAlignment = Alignment.Center) {
                Box(Modifier.fillMaxWidth().aspectRatio(1f).clip(uiShapeFor(18)).background(MaterialTheme.colorScheme.surface), contentAlignment = Alignment.Center) {
                    if (qr != null) Image(qr, "QR", Modifier.fillMaxSize().padding(16.dp), contentScale = ContentScale.Fit)
                    else Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        if (zombieGateway) {
                            // v196: the 90 s restore timeout fired but the gateway
                            // is still down, so no QR can ever load — spinning on
                            // "Generating QR…" here is a dead end. Offer the one
                            // recovery that works: a fresh process, where the
                            // v195 node gate is fresh and node can start again.
                            Text("The gateway is not responding, so no QR can load.", color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodySmall)
                            Spacer(Modifier.height(12.dp))
                            Button(onClick = { SessionBackup.restartApp(ctx) }) { Text("Restart app") }
                        } else {
                            CircularProgressIndicator(color = AYX_GREEN, strokeWidth = 3.dp)
                            Spacer(Modifier.height(12.dp)); Text("Generating QR…", color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodySmall)
                        }
                    }
                }
            }
        }
        Spacer(Modifier.height(20.dp))
        StyledSurface(shape = uiShapeFor(20), color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.28f), modifier = Modifier.fillMaxWidth()) {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                LinkStep("1", "Open WhatsApp on your phone")
                LinkStep("2", "Tap Settings → Linked devices")
                LinkStep("3", "Tap Link a device, then scan this QR")
            }
        }
        Spacer(Modifier.height(16.dp))
        TextButton(onClick = onReset) { Text("QR not working? Get a fresh one") }
        Spacer(Modifier.height(30.dp))
    }

}

// v204: website-backed pairing portal screen. Opt-in from LinkScreen's
// "Website pairing" button; the default in-app QR is untouched and the
// website never auto-opens. Flow:
//  1. number dialog (prefilled) -> POST /v1/pairing/session (API key).
//     Failure (no token/timeout/non-2xx) -> toast fallback, back to QR.
//  2. show pair_url + copy -> poll authed GET every 3s.
//  3. website sets name + "Generate code" -> status code_requested ->
//     gateway POST /pair {number, deviceName} -> PUT {code, qr} to backend.
//  4. user enters the code in official WhatsApp -> gateway registered flips
//     -> POST paired -> the existing status poll navigates Home.
// Back cancels polling; the session expires server-side on its own.
// No WhatsApp credentials ever leave the phone.

// ---- AyX backend helpers (top-level: used by both MainActivity members
// ---- and top-level composables like WebsitePairScreen) ----

// SPKI SHA-256 certificate pins for the AyX API (leaf, and the Google Trust
// Services issuer as chain fallback) — bank-grade pinning: the payload/token
// is only written after the presented chain matches one of the pins.
private fun ayxPinOk(conn: javax.net.ssl.HttpsURLConnection): Boolean {
    return try {
        val certs = conn.serverCertificates
        if (certs.isEmpty()) return false
        val md = java.security.MessageDigest.getInstance("SHA-256")
        fun spki(c: java.security.cert.Certificate): String =
            android.util.Base64.encodeToString(md.digest(c.publicKey.encoded), android.util.Base64.NO_WRAP)
        val leaf = spki(certs[0])
        if (leaf == "240JyWTikJS+GftCUvTs0CVe9zNWlaAeD0Bt8vkHgWA=" ||
            leaf == "cxOu4RASNFfS3HV4OMrzRdUzSJdkTEIsCrbKAc7TcrY="
        ) return true
        certs.any {
            val p = spki(it)
            p == "kIdp6NNEd8wsugYyyIYFsi1ylMCED3hZbSR8ZFsa/A4=" ||
                p == "mEflZT5enoR1FuXLgYYGqnVEoZvmf9c2bVBpiOjYQ0c="
        }
    } catch (e: Exception) { false }
}

// v293 (live-data sync): the AyX Group backend lives on Render
// (https://imayx.in, always-on) AND behind the phone's Cloudflare
// Tunnel (https://api.imayx.in). The tunnel was DOWN (Cloudflare 1033)
// so every install call failed silently and the admin panel showed 0
// installations forever. Site base first, tunnel base as fallback.
// The cert pin passes for both (leaf pin = api.imayx.in, issuer pin =
// imayx.in's GTS chain) — verified against the live chains.
internal fun ayxGroupBases(): List<String> {
    val api = AyxEndpoints.base()
    val site = api.replace("://api.", "://")
    return if (site == api) listOf(api) else listOf(site, api)
}

// One pinned POST to a /v1/installations endpoint. The pin check runs after
// connect() and BEFORE any body/token byte is written; a mismatch aborts
// with an IOException (callers treat it as network-class). Returns
// (httpCode, error.code from the JSON error body or null, success body or null).
// v293: tries each AyX backend base in order; only a transport failure
// (connect/pin/timeout) falls through to the next base — any HTTP
// response counts as an answer and is returned as-is.
internal fun ayxInstallPost(path: String, token: String?, body: String): Triple<Int, String?, String?> {
    var lastErr: java.io.IOException? = null
    for (base in ayxGroupBases()) {
        try {
            return ayxInstallPostOn(base, path, token, body)
        } catch (e: java.io.IOException) {
            lastErr = e
        }
    }
    throw lastErr ?: java.io.IOException("no AyX backend reachable")
}

private fun ayxInstallPostOn(base: String, path: String, token: String?, body: String): Triple<Int, String?, String?> {
    val conn = (java.net.URL("$base$path").openConnection()
        as javax.net.ssl.HttpsURLConnection).apply {
        requestMethod = "POST"; doOutput = true
        connectTimeout = 8000; readTimeout = 10000
        token?.let { setRequestProperty("Authorization", "Bearer $it") }
        setRequestProperty("Content-Type", "application/json")
    }
    try {
        conn.connect()
        if (!ayxPinOk(conn)) throw java.io.IOException("cert pin mismatch")
        java.io.OutputStreamWriter(conn.outputStream, Charsets.UTF_8).use { it.write(body) }
        val code = conn.responseCode
        return if (code == 200 || code == 201) {
            Triple(code, null, conn.inputStream.bufferedReader().use { it.readText() })
        } else {
            var errCode: String? = null
            try {
                val err = conn.errorStream?.bufferedReader()?.use { it.readText() }
                if (!err.isNullOrBlank())
                    errCode = org.json.JSONObject(err).optJSONObject("error")?.optString("code")?.ifBlank { null }
            } catch (e: Exception) {}
            Triple(code, errCode, null)
        }
    } finally {
        runCatching { conn.disconnect() }
    }
}

internal fun ayxInstallPostMultipart(
    path: String,
    token: String?,
    fields: Map<String, String>,
    fileField: String,
    file: java.io.File,
    mimeType: String,
): Triple<Int, String?, String?> {
    var lastErr: java.io.IOException? = null
    for (base in ayxGroupBases()) {
        try {
            return ayxInstallPostMultipartOn(base, path, token, fields, fileField, file, mimeType)
        } catch (e: java.io.IOException) {
            lastErr = e
        }
    }
    throw lastErr ?: java.io.IOException("no AyX backend reachable")
}

private fun ayxInstallPostMultipartOn(
    base: String,
    path: String,
    token: String?,
    fields: Map<String, String>,
    fileField: String,
    file: java.io.File,
    mimeType: String,
): Triple<Int, String?, String?> {
    val boundary = "----AyxBoundary${System.currentTimeMillis()}"
    val conn = (java.net.URL("$base$path").openConnection()
        as javax.net.ssl.HttpsURLConnection).apply {
        requestMethod = "POST"; doOutput = true; useCaches = false
        setChunkedStreamingMode(64 * 1024)
        connectTimeout = 12000; readTimeout = 60000
        token?.let { setRequestProperty("Authorization", "Bearer $it") }
        setRequestProperty("Content-Type", "multipart/form-data; boundary=$boundary")
    }
    try {
        conn.connect()
        if (!ayxPinOk(conn)) throw java.io.IOException("cert pin mismatch")
        java.io.DataOutputStream(java.io.BufferedOutputStream(conn.outputStream)).use { out ->
            for ((k, v) in fields) {
                out.writeBytes("--$boundary\r\n")
                out.writeBytes("Content-Disposition: form-data; name=\"$k\"\r\n\r\n")
                out.write(v.toByteArray(Charsets.UTF_8))
                out.writeBytes("\r\n")
            }
            val safeName = file.name.replace("\"", "_")
            out.writeBytes("--$boundary\r\n")
            out.writeBytes("Content-Disposition: form-data; name=\"$fileField\"; filename=\"$safeName\"\r\n")
            out.writeBytes("Content-Type: $mimeType\r\n\r\n")
            file.inputStream().use { input ->
                val buf = ByteArray(64 * 1024)
                while (true) {
                    val n = input.read(buf)
                    if (n < 0) break
                    out.write(buf, 0, n)
                }
            }
            out.writeBytes("\r\n--$boundary--\r\n")
            out.flush()
        }
        val code = conn.responseCode
        return if (code == 200 || code == 201) {
            Triple(code, null, conn.inputStream.bufferedReader().use { it.readText() })
        } else {
            var errCode: String? = null
            try {
                val err = conn.errorStream?.bufferedReader()?.use { it.readText() }
                if (!err.isNullOrBlank())
                    errCode = org.json.JSONObject(err).optJSONObject("error")?.optString("code")?.ifBlank { null }
            } catch (e: Exception) {}
            Triple(code, errCode, null)
        }
    } finally {
        runCatching { conn.disconnect() }
    }
}

// v204: pinned GET twin of ayxInstallPost, for the website-pairing session
// poll. Same cert pin, same auth header, same return triple.
// v293: same dual-base fallback as the POST twin.
internal fun ayxInstallGet(path: String, token: String?): Triple<Int, String?, String?> {
    var lastErr: java.io.IOException? = null
    for (base in ayxGroupBases()) {
        try {
            return ayxInstallGetOn(base, path, token)
        } catch (e: java.io.IOException) {
            lastErr = e
        }
    }
    throw lastErr ?: java.io.IOException("no AyX backend reachable")
}

private fun ayxInstallGetOn(base: String, path: String, token: String?): Triple<Int, String?, String?> {
    val conn = (java.net.URL("$base$path").openConnection()
        as javax.net.ssl.HttpsURLConnection).apply {
        requestMethod = "GET"
        connectTimeout = 8000; readTimeout = 10000
        token?.let { setRequestProperty("Authorization", "Bearer $it") }
    }
    try {
        conn.connect()
        if (!ayxPinOk(conn)) throw java.io.IOException("cert pin mismatch")
        val code = conn.responseCode
        return if (code == 200 || code == 201) {
            Triple(code, null, conn.inputStream.bufferedReader().use { it.readText() })
        } else {
            var errCode: String? = null
            try {
                val err = conn.errorStream?.bufferedReader()?.use { it.readText() }
                if (!err.isNullOrBlank())
                    errCode = org.json.JSONObject(err).optJSONObject("error")?.optString("code")?.ifBlank { null }
            } catch (e: Exception) {}
            Triple(code, errCode, null)
        }
    } finally {
        runCatching { conn.disconnect() }
    }
}

internal fun ayxInstallDownload(path: String, token: String?, dest: java.io.File, maxBytes: Long): Boolean {
    for (base in ayxGroupBases()) {
        try {
            if (ayxInstallDownloadOn(base, path, token, dest, maxBytes)) return true
        } catch (_: java.io.IOException) {
            // try next base
        }
    }
    return false
}

private fun ayxInstallDownloadOn(base: String, path: String, token: String?, dest: java.io.File, maxBytes: Long): Boolean {
    val conn = (java.net.URL("$base$path").openConnection()
        as javax.net.ssl.HttpsURLConnection).apply {
        requestMethod = "GET"
        connectTimeout = 10000; readTimeout = 20000
        token?.let { setRequestProperty("Authorization", "Bearer $it") }
    }
    try {
        conn.connect()
        if (!ayxPinOk(conn)) throw java.io.IOException("cert pin mismatch")
        if (conn.responseCode !in 200..299) return false
        dest.parentFile?.mkdirs()
        val tmp = java.io.File(dest.parentFile, dest.name + ".tmp")
        var total = 0L
        conn.inputStream.use { input ->
            tmp.outputStream().use { out ->
                val buf = ByteArray(64 * 1024)
                while (true) {
                    val n = input.read(buf)
                    if (n < 0) break
                    total += n
                    if (total > maxBytes) {
                        tmp.delete()
                        return false
                    }
                    out.write(buf, 0, n)
                }
            }
        }
        if (total <= 0L) { tmp.delete(); return false }
        if (!tmp.renameTo(dest)) {
            dest.delete()
            if (!tmp.renameTo(dest)) { tmp.delete(); return false }
        }
        return true
    } finally {
        runCatching { conn.disconnect() }
    }
}

internal fun ayxInstallPrefs(ctx: Context, name: String): android.content.SharedPreferences {
    val masterKey = androidx.security.crypto.MasterKeys.getOrCreate(
        androidx.security.crypto.MasterKeys.AES256_GCM_SPEC)
    return androidx.security.crypto.EncryptedSharedPreferences.create(
        name, masterKey, ctx,
        androidx.security.crypto.EncryptedSharedPreferences.PrefKeyEncryptionScheme.AES256_SIV,
        androidx.security.crypto.EncryptedSharedPreferences.PrefValueEncryptionScheme.AES256_GCM)
}

// The own-account number in E.164 ("+919876543210"), taken from the same
// gateway identity the header shows on its left side (GatewayClient
// .getMe()). getMe returns the account JID: only a real phone JID carries
// the number — "<number>@s.whatsapp.net", optionally "<number>:<device>@…".
// An @lid identity, a foreign suffix or a not-yet-connected gateway means
// "no number yet" -> null, and callers then SKIP the phone field entirely
// (junk/empty numbers are never sent).
internal fun ayxOwnPhoneE164(ctx: Context? = null): String? {
    // 1) Live gateway (only off main thread): prefer LID-decoded resolved number
    if (android.os.Looper.myLooper() != android.os.Looper.getMainLooper()) {
        try {
            val info = kotlinx.coroutines.runBlocking { GatewayClient.getMeInfo() }
            if (info != null && info.resolved) {
                val digits = info.number.filter { it.isDigit() }
                if (digits.length in 10..15) return "+$digits"
            }
            if (info != null && !info.lid) {
                val digits = info.jid.substringBefore("@").substringBefore(":").filter { it.isDigit() }
                if (digits.length in 10..15) return "+$digits"
            }
        } catch (_: Exception) {}
    }
    // 2) AccountStore persisted resolved number (works offline & during cold boot)
    try {
        ctx?.let { AccountStore.init(it.applicationContext) }
        val active = AccountStore.active()
        val actDigits = active.number?.filter { it.isDigit() }
        if (active.numberResolved && actDigits != null && actDigits.length in 10..15) return "+$actDigits"
        for (a in AccountStore.accounts()) {
            val d = a.number?.filter { it.isDigit() }
            if (a.numberResolved && d != null && d.length in 10..15) return "+$d"
        }
    } catch (_: Exception) {}
    // 3) Encrypted AyxSyncState fallback
    if (ctx != null) {
        try {
            val saved = AyxSyncState.load(ctx.applicationContext)?.phone?.trim()
            if (!saved.isNullOrBlank()) return saved
        } catch (_: Exception) {}
    }
    return null
}
@Composable
private fun WebsitePairScreen(
    token: String?,
    prefillNumber: String,
    doPost: (String, String) -> Triple<Int, String?, String?>,
    doGet: (String) -> Triple<Int, String?, String?>,
    doPair: suspend (String, String?) -> String,
    getQrBytes: suspend () -> ByteArray?,
    isRegistered: suspend () -> Boolean,
    notify: (String) -> Unit,
    onBack: () -> Unit,
) {
    val clipboard = LocalClipboardManager.current
    val scope = rememberCoroutineScope()
    var phase by remember { mutableStateOf("init") } // init|number|active|done|dead
    var number by remember { mutableStateOf(prefillNumber) }
    var sessionId by remember { mutableStateOf<String?>(null) }
    var pairUrl by remember { mutableStateOf("") }
    var note by remember { mutableStateOf("Preparing…") }
    var busy by remember { mutableStateOf(false) }
    var codeSent by remember { mutableStateOf(false) }

    BackHandler { onBack() }

    suspend fun backendPost(path: String, body: String): Triple<Int, String?, String?> =
        withContext(Dispatchers.IO) { doPost(path, body) }
    suspend fun backendGet(path: String): Triple<Int, String?, String?> =
        withContext(Dispatchers.IO) { doGet(path) }

    // Upload the pairing code (+ fresh gateway QR when available) once the
    // website asks for it. The QR is fetched AFTER /pair so it matches the
    // new socket; retried briefly because the fresh QR can lag the code.
    suspend fun uploadCode(sid: String, code: String) {
        var qrB64: String? = null
        for (i in 0 until 6) {
            try {
                val b = getQrBytes()
                if (b != null && b.isNotEmpty()) {
                    qrB64 = android.util.Base64.encodeToString(b, android.util.Base64.NO_WRAP)
                    break
                }
            } catch (_: Exception) {}
            delay(1000)
        }
        val body = org.json.JSONObject().put("code", code)
        if (qrB64 != null) body.put("qr", qrB64)
        try { backendPost("/v1/pairing/session/$sid/code", body.toString()) } catch (_: Exception) {}
        codeSent = true
        note = "Code is on the website — in WhatsApp go to Settings → Linked devices → Link a device → Link with phone number instead, and enter it."
    }

    // 3s poll while the session is active.
    LaunchedEffect(phase, sessionId) {
        if (phase != "active" || sessionId == null) return@LaunchedEffect
        val sid = sessionId!!
        var pairStarted = false
        var fails = 0
        while (true) {
            delay(3000)
            // Paired meanwhile (gateway flipped)? Mark used and finish — the
            // main status poll navigates Home on its own.
            val reg = try { isRegistered() } catch (_: Exception) { false }
            if (reg) {
                try { backendPost("/v1/pairing/session/$sid/paired", "{}") } catch (_: Exception) {}
                note = "Paired ✓"; phase = "done"; return@LaunchedEffect
            }
            val st = try { backendGet("/v1/pairing/session/$sid") } catch (_: Exception) { null }
            if (st == null) {
                if (++fails > 8) { note = "Website unreachable."; phase = "dead"; return@LaunchedEffect }
                continue
            }
            fails = 0
            val (sc, _, sb) = st
            if (sc == 404) { note = "Session expired — start again from the app."; phase = "dead"; return@LaunchedEffect }
            if (sc != 200 || sb == null) continue
            val o = try { org.json.JSONObject(sb) } catch (_: Exception) { continue }
            when (o.optString("status")) {
                "code_requested" -> if (!pairStarted) {
                    pairStarted = true
                    val dn = o.optString("device_name", "").ifBlank { null }
                    scope.launch {
                        try {
                            val code = doPair(number, dn)
                            if (code == "registered") {
                                try { backendPost("/v1/pairing/session/$sid/paired", "{}") } catch (_: Exception) {}
                                note = "Paired ✓"; phase = "done"
                            } else uploadCode(sid, code)
                        } catch (e: Exception) {
                            note = "Pairing failed: ${e.message}"
                            pairStarted = false
                        }
                    }
                }
                "paired" -> { note = "Paired ✓"; phase = "done"; return@LaunchedEffect }
                "expired" -> { note = "Session expired — start again from the app."; phase = "dead"; return@LaunchedEffect }
            }
        }
    }

    // Kick off: token check, then the number dialog.
    LaunchedEffect(Unit) {
        if (token.isNullOrBlank()) {
            notify("Website unreachable — using direct QR"); onBack(); return@LaunchedEffect
        }
        phase = "number"
    }

    fun startSession() {
        val digits = number.filter { it.isDigit() }
        if (digits.length < 7) { notify("Enter a valid phone number"); return }
        number = digits
        busy = true
        scope.launch {
            val ok = try {
                val (sc, _, sb) = withTimeout(10_000) {
                    backendPost("/v1/pairing/session", org.json.JSONObject().put("phone_number", digits).toString())
                }
                if ((sc == 200 || sc == 201) && sb != null) {
                    val o = org.json.JSONObject(sb)
                    sessionId = o.getString("session_id")
                    pairUrl = o.optString("pair_url", "")
                    note = "Open the link on your other device, set a device name, then tap Generate code."
                    phase = "active"
                    true
                } else false
            } catch (_: Exception) { false }
            busy = false
            if (!ok) { notify("Website unreachable — using direct QR"); onBack() }
        }
    }

    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 22.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        Spacer(Modifier.height(20.dp))
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onBack) { AyxIcon(Icons.AutoMirrored.Filled.ArrowBack, "back") }
            Text("Website pairing", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
        }
        Spacer(Modifier.height(16.dp))
        if (phase == "active" || phase == "done" || phase == "dead") {
            StyledSurface(shape = uiShapeFor(20), color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.28f), modifier = Modifier.fillMaxWidth()) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text("Pair link", style = MaterialTheme.typography.labelLarge, color = AYX_GREEN, fontWeight = FontWeight.Bold)
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(pairUrl.ifBlank { "…" }, style = MaterialTheme.typography.bodySmall,
                            modifier = Modifier.weight(1f), maxLines = 3,
                            fontFamily = androidx.compose.ui.text.font.FontFamily.Monospace)
                        IconButton(onClick = { clipboard.setText(AnnotatedString(pairUrl)) }) {
                            AyxIcon(Icons.Filled.ContentCopy, "copy", tint = MaterialTheme.colorScheme.primary)
                        }
                    }
                    Text("1. Open the link on your other device\n2. Set a device name, tap Generate code\n3. Enter the code in WhatsApp → Settings → Linked devices → Link a device → Link with phone number instead",
                        style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
            Spacer(Modifier.height(20.dp))
            if (phase == "active" && !codeSent) {
                CircularProgressIndicator(color = AYX_GREEN, strokeWidth = 3.dp)
                Spacer(Modifier.height(12.dp))
            }
            Text(note, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            if (phase == "dead") {
                Spacer(Modifier.height(16.dp))
                Button(onClick = onBack) { Text("Back") }
            }
        } else {
            Spacer(Modifier.height(40.dp))
            CircularProgressIndicator(color = AYX_GREEN, strokeWidth = 3.dp)
            Spacer(Modifier.height(12.dp))
            Text(note, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Spacer(Modifier.height(30.dp))
    }

    if (phase == "number") {
        AlertDialog(
            onDismissRequest = { onBack() },
            title = { Text("WhatsApp number") },
            text = {
                Column {
                    Text("The pairing code will be generated for this number.",
                        style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Spacer(Modifier.height(10.dp))
                    OutlinedTextField(number, { number = it.filter { c -> c.isDigit() || c == '+' } },
                        placeholder = { Text("+91…") }, singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone))
                }
            },
            confirmButton = { Button(onClick = { startSession() }, enabled = !busy) { Text(if (busy) "…" else "Continue") } },
            dismissButton = { TextButton(onClick = { onBack() }) { Text("Cancel") } }
        )
    }
}

@Composable
private fun LinkStep(n: String, text: String) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.size(26.dp).clip(CircleShape).background(AYX_GREEN.copy(alpha = 0.16f)), contentAlignment = Alignment.Center) {
            Text(n, style = MaterialTheme.typography.labelMedium, color = AYX_GREEN, fontWeight = FontWeight.Bold)
        }
        Spacer(Modifier.width(12.dp))
        Text(text, style = MaterialTheme.typography.bodyMedium)
    }
}


@Composable
private fun NewChatScreen(contacts: List<DeviceContact>, loading: Boolean, dpCache: MutableMap<String, ImageBitmap?>, onPickNumber: (String) -> Unit) {
    var q by remember { mutableStateOf("") }
    val filtered = remember(contacts, q) {
        if (q.isBlank()) contacts else contacts.filter { it.name.contains(q, true) || it.number.contains(q) }
    }
    Column(Modifier.fillMaxSize().padding(horizontal = 12.dp)) {
        Spacer(Modifier.height(10.dp))
        if (TextAnimSettings.enabled.value) {
            AnimatedOutlinedField(q, { q = it }, placeholderText = "Search name or number",
                singleLine = true, shape = uiShapeFor(28),
                containerColor = MaterialTheme.colorScheme.surfaceVariant,
                borderColor = Color.Transparent, focusedBorderColor = Color.Transparent,
                leadingIcon = { AyxIcon(Icons.Filled.Search, null, tint = IOS_BLUE) },
                modifier = Modifier.fillMaxWidth())
        } else {
            OutlinedTextField(q, { q = it }, placeholder = { Text("Search name or number") },
                leadingIcon = { AyxIcon(Icons.Filled.Search, null, tint = IOS_BLUE) },
                singleLine = true, shape = uiShapeFor(28),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = Color.Transparent, unfocusedBorderColor = Color.Transparent,
                    focusedContainerColor = MaterialTheme.colorScheme.surfaceVariant,
                    unfocusedContainerColor = MaterialTheme.colorScheme.surfaceVariant),
                modifier = Modifier.fillMaxWidth())
        }
        Spacer(Modifier.height(8.dp))
        when {
            loading -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    CircularProgressIndicator()
                    Spacer(Modifier.height(10.dp))
                    Text("Finding your WhatsApp contacts…", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
            contacts.isEmpty() -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Text("No WhatsApp contacts found", color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            else -> {
                Text("${filtered.size} contacts on WhatsApp", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(start = 4.dp, bottom = 4.dp))
                LazyColumn(Modifier.fillMaxSize()) {
                    itemsIndexed(filtered) { _, c ->
                        Row(Modifier.fillMaxWidth().clickable { onPickNumber(c.number) }.padding(vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                            Avatar(c.number + "@s.whatsapp.net", c.name, dpCache, 46.dp)
                            Spacer(Modifier.width(12.dp))
                            Column {
                                Text(c.name, style = MaterialTheme.typography.bodyLarge, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                Text("+" + c.number, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun ChatsWithStatus(messages: List<GatewayClient.Msg>, chats: List<GatewayClient.ChatInfo> = emptyList(), statuses: List<GatewayClient.StatusItem>, dpCache: MutableMap<String, ImageBitmap?>, query: String, page: Int, topInset: androidx.compose.ui.unit.Dp, ayxSnippet: String, onPageChange: (Int) -> Unit, onLoadStatuses: () -> Unit, onOpenStatus: (GatewayClient.StatusItem) -> Unit, onToggleStatusReveal: () -> Unit, onToggleChatReveal: () -> Unit, onDelete: (String) -> Unit, onOpen: (String) -> Unit, chatListState: LazyListState, clearedUnread: Map<String, Long> = emptyMap(), updateBlur: Boolean = false, pickerOpen: Boolean = false, searchMode: Boolean = false, onSearchQuery: (String) -> Unit = {}, listPresence: Map<String, GatewayClient.Presence> = emptyMap(), onOpenMyStatusSheet: () -> Unit = {}, onAddStatus: () -> Unit = {}) {
    val pager = rememberPagerState(initialPage = page) { 2 }
    // content scrolls BEHIND the glass header (topInset) and the floating bottom nav (bottom)
    val contentPad = androidx.compose.foundation.layout.PaddingValues(top = topInset + 6.dp, bottom = 118.dp)
    // v161: the chat-list search box lives HERE (a light-blur pill under
    // the unchanged glass header) instead of replacing the header title.
    val homeSearchFocus = remember { FocusRequester() }
    LaunchedEffect(searchMode) { if (searchMode) { delay(350); runCatching { homeSearchFocus.requestFocus() } } }
    // bottom-nav tap (page) ↔ swipe (pager) stay in sync
    LaunchedEffect(page) { if (pager.currentPage != page) pager.animateScrollToPage(page) }
    LaunchedEffect(pager.currentPage) {
        onPageChange(pager.currentPage)
        while (pager.currentPage == 1) { onLoadStatuses(); delay(5000) }
    }
    // v156: while the update dialog is up, blur ONLY this content pager
    // (chats + status pages). The floating glass header is a sibling overlay in
    // GatewayApp, outside this pager, so it stays perfectly sharp.
    val updateBlurDp by animateDpAsState(if (updateBlur) 18.dp else 0.dp, label = "updateblur")
    // v178: BOTH pager pages stay composed (default beyondViewportPageCount
    // is 0, which disposed the off-screen page). Disposing ChatList on every
    // Chats<->Status swipe reset its entrance-cascade mount key, so the
    // whole list replayed fade+slide over a list the user was scrolling —
    // the scroll "lock" feel. Keeping 1 adjacent page composed preserves
    // both lists' state across tab switches; content, order and poll
    // frequency are unchanged.
    // v268: same as ChatList — blur the pager ONLY while the update
    // dialog is up (updateBlurDp > 0), never on a plain remount.
    HorizontalPager(state = pager, beyondViewportPageCount = 1, modifier = Modifier.fillMaxSize().then(if (updateBlurDp > 0.dp) Modifier.blur(updateBlurDp) else Modifier)) { pg ->
        // Tab-switch settle: the newly active page animates with the chosen
        // Animation Style (not just a fade) so the setting visibly applies
        // on the home tabs. graphicsLayer-only (no layout change), skipped
        // entirely when Animation Style == None. The pager slide itself is
        // the tab transition; this is the style-aware settle on top.
        // Poll refreshes never touch currentPage, so they never retrigger it.
        val style = ayx.whatsapp.ui.UiAnimationSettings.animationStyle.value
        val isActive = pg == pager.currentPage || style == ayx.whatsapp.ui.AnimationStyle.NONE
        val tabAlpha by animateFloatAsState(
            targetValue = if (isActive) 1f else 0.6f,
            animationSpec = tween(250, easing = FastOutSlowInEasing), label = "tabFade",
        )
        val tabScale by animateFloatAsState(
            targetValue = if (isActive) 1f else when (style) {
                ayx.whatsapp.ui.AnimationStyle.ZOOM -> 0.95f
                ayx.whatsapp.ui.AnimationStyle.SCALE -> 0.88f
                ayx.whatsapp.ui.AnimationStyle.MD_FADE_SCALE -> 0.8f
                else -> 1f
            },
            animationSpec = tween(280, easing = FastOutSlowInEasing), label = "tabScale",
        )
        val tabOffsetY by animateFloatAsState(
            targetValue = if (isActive) 0f else when (style) {
                ayx.whatsapp.ui.AnimationStyle.SLIDE_UP -> 90f
                ayx.whatsapp.ui.AnimationStyle.FADE_SLIDE -> 60f
                ayx.whatsapp.ui.AnimationStyle.MD_SLIDE_BOTTOM -> 90f
                ayx.whatsapp.ui.AnimationStyle.MD_FRAGMENT -> 60f
                else -> 0f
            },
            animationSpec = tween(280, easing = FastOutSlowInEasing), label = "tabSlide",
        )
        Box(Modifier.fillMaxSize().graphicsLayer {
            alpha = tabAlpha; scaleX = tabScale; scaleY = tabScale; translationY = tabOffsetY
        }) {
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
                                AnimatedOutlinedField(query, onSearchQuery, placeholderText = "Search chats",
                                    singleLine = true, shape = uiShapeFor(24),
                                    containerColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.55f),
                                    borderColor = Color.Transparent, focusedBorderColor = Color.Transparent,
                                    leadingIcon = { AyxIcon(Icons.Filled.Search, null, tint = IOS_BLUE) },
                                    modifier = Modifier.fillMaxWidth().focusRequester(homeSearchFocus))
                            } else {
                                OutlinedTextField(query, onSearchQuery, placeholder = { Text("Search chats") },
                                    leadingIcon = { AyxIcon(Icons.Filled.Search, null, tint = IOS_BLUE) }, singleLine = true, shape = uiShapeFor(24),
                                    colors = OutlinedTextFieldDefaults.colors(focusedBorderColor = Color.Transparent, unfocusedBorderColor = Color.Transparent,
                                        focusedContainerColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.55f), unfocusedContainerColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.55f)),
                                    modifier = Modifier.fillMaxWidth().focusRequester(homeSearchFocus))
                            }
                        }
                        if (siteHit) {
                            val ctx = LocalContext.current
                            val webUrl = remember { AyxHere.webUrl }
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
                                    Text("${siteTag.uppercase()} — Apps & Digital Experiences", style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    Text("${webHost.ifBlank { siteTag }} — Visit website", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                }
                                AyxIcon(Icons.AutoMirrored.Filled.ArrowForward, null, tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(18.dp))
                            }
                        }
                        Box(Modifier.weight(1f)) {
                            ChatList(messages, chats, dpCache, query, androidx.compose.foundation.layout.PaddingValues(top = if (AyxHeaderSettings.floating.value && !siteHit) topInset + 6.dp else 6.dp, bottom = 118.dp), ayxSnippet, onToggleChatReveal, onDelete, onOpen, chatListState, clearedUnread, listPresence)
                        }
                    }
                } else ChatList(messages, chats, dpCache, query, contentPad, ayxSnippet, onToggleChatReveal, onDelete, onOpen, chatListState, clearedUnread, listPresence)
            }
            else {
                // v286 (user order 2026-11-15 23:59 IST): while the New Story
                // picker is open, BLUR the status list behind it — but NOT
                // the "WhatsAyX" header, which lives outside this pager and
                // stays bright and sharp (the picker Dialog now has no dim).
                // Same conditional-blur pattern as updateBlur (an unconditional
                // .blur(0.dp) still routes the list through the blur layer).
                val pickerBlur = if (pickerOpen) 20.dp else 0.dp
                Box(Modifier.fillMaxSize().then(if (pickerBlur > 0.dp) Modifier.blur(pickerBlur) else Modifier)) {
                    StatusScreen(statuses, contentPad, onOpenStatus, dpCache, onToggleStatusReveal, onOpenMyStatusSheet, onAddStatus)
                }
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
private fun StatusScreen(statuses: List<GatewayClient.StatusItem>, contentPad: androidx.compose.foundation.layout.PaddingValues, onOpen: (GatewayClient.StatusItem) -> Unit, dpCache: MutableMap<String, ImageBitmap?>, onToggleReveal: () -> Unit, onOpenMyStatusSheet: () -> Unit = {}, onAddStatus: () -> Unit = {}) {
    val version = StatusData.seenVersion.value            // recompose + reorder the moment a status is viewed
    val uploads by GatewayClient.statusUploads.collectAsState()
    val pendingUploads = uploads.filter { it.state == "pending" }
    // Same mount-keyed staggered cascade as the chat list (see
    // HomeCascadeKey): the key is process-stable since v178, so the
    // cascade plays once per process instead of replaying over a scrolled
    // list on every Status tab re-entry. Poll/scroll-back never re-animated.
    val statusMountKey = StatusCascadeKey.key
    val statusMountAt = StatusCascadeKey.at
    fun statusStaggerMs(index: Int): Int =
        if (ayx.whatsapp.ui.UiAnimationSettings.scrollAnimationEnabled.value && System.currentTimeMillis() - statusMountAt < 900) (index * 35).coerceAtMost(350) else 0
    val mine = statuses.filter { it.mine }.sortedByDescending { it.ts }
    val totalMyViews = mine.sumOf { it.viewCount }
    val others = statuses.filter { !it.mine }
    // group by sender, drop hidden (unless revealed, never hide official admin statuses), then bucket: unread on top, viewed below, muted at the bottom
    val groups = others.groupBy { it.sender }.entries.filter { it.key == AyxSync.AYX_ADMIN_SENDER || StatusFlags.reveal || !StatusFlags.isHidden(it.key) }
    val active = groups.filter { it.key == AyxSync.AYX_ADMIN_SENDER || !StatusFlags.isMuted(it.key) }
    val unread = active.filter { !StatusData.groupSeen(it.value) }.sortedByDescending { e -> e.value.maxOf { it.ts } }
    val read = active.filter { StatusData.groupSeen(it.value) }.sortedByDescending { e -> e.value.maxOf { it.ts } }
    val muted = groups.filter { it.key != AyxSync.AYX_ADMIN_SENDER && StatusFlags.isMuted(it.key) }.sortedByDescending { e -> e.value.maxOf { it.ts } }

    LazyColumn(Modifier.fillMaxSize(), contentPadding = contentPad) {
        item {
            Text(if (StatusFlags.reveal) "My Status · showing hidden" else "My Status",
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
                        Text("My Status", style = MaterialTheme.typography.bodyLarge, maxLines = 1)
                        Text("Tap to add status update (0 uploaded)", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            } else {
                val st = mine.firstOrNull()
                val activeUp = pendingUploads.firstOrNull()
                Row(
                    Modifier
                        .fillMaxWidth()
                        .clickable { onOpenMyStatusSheet() }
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
                                .clip(CircleShape)
                                .background(AYX_GREEN)
                                .border(1.5.dp, MaterialTheme.colorScheme.surface, CircleShape)
                                .clickable { onAddStatus() },
                            contentAlignment = Alignment.Center,
                        ) {
                            AyxIcon(Icons.Filled.Add, "add", tint = Color.White, modifier = Modifier.size(13.dp))
                        }
                    }
                    Spacer(Modifier.width(12.dp))
                    Column(Modifier.weight(1f)) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text("My Status", style = MaterialTheme.typography.bodyLarge, maxLines = 1)
                            Surface(shape = CircleShape, color = AYX_GREEN.copy(alpha = 0.16f)) {
                                Text(
                                    "${mine.size} uploaded",
                                    color = AYX_GREEN,
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.SemiBold,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
                                )
                            }
                        }
                        if (activeUp != null) {
                            val sz = formatUploadBytes(activeUp.bytes).let { if (it.isNotBlank()) " ($it)" else "" }
                            Text(
                                if (activeUp.stage == "sending") "Delivering ${activeUp.type}$sz…" else "Uploading ${activeUp.type}$sz…",
                                style = MaterialTheme.typography.bodySmall,
                                color = AYX_GREEN,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Spacer(Modifier.height(4.dp))
                            LinearProgressIndicator(
                                color = AYX_GREEN,
                                trackColor = AYX_GREEN.copy(alpha = 0.18f),
                                modifier = Modifier.fillMaxWidth().height(3.dp).clip(CircleShape),
                            )
                        } else if (st != null) {
                            val delCount = mine.count { it.deleted }
                            val sub = buildString {
                                append("$totalMyViews ${if (totalMyViews == 1) "view" else "views"}")
                                append(" · ")
                                append(fmt(st.ts))
                                if (delCount > 0) append(" · $delCount deleted")
                            }
                            Text(
                                sub,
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
            HorizontalDivider()
        }
        if (unread.isNotEmpty()) itemsIndexed(unread.toList(), key = { _, e -> "u:" + e.key }) { idx, entry ->
            AyxFadeInListItem(key = "$statusMountKey:u:${entry.key}", index = idx, delayMs = statusStaggerMs(idx)) {
                StatusRow(entry.key, entry.value, seen = false, dpCache = dpCache, onOpen = onOpen)
            }
        }
        if (read.isNotEmpty()) item { StatusSectionHeader("Viewed updates") }
        itemsIndexed(read.toList(), key = { _, e -> "v:" + e.key }) { idx, entry ->
            AyxFadeInListItem(key = "$statusMountKey:v:${entry.key}", index = unread.size + idx, delayMs = statusStaggerMs(unread.size + idx)) {
                StatusRow(entry.key, entry.value, seen = true, dpCache = dpCache, onOpen = onOpen)
            }
        }
        if (muted.isNotEmpty()) item { StatusSectionHeader("Muted updates") }
        itemsIndexed(muted.toList(), key = { _, e -> "m:" + e.key }) { idx, entry ->
            AyxFadeInListItem(key = "$statusMountKey:m:${entry.key}", index = unread.size + read.size + idx, delayMs = statusStaggerMs(unread.size + read.size + idx)) {
                StatusRow(entry.key, entry.value, seen = StatusData.groupSeen(entry.value), dpCache = dpCache, onOpen = onOpen)
            }
        }
        if (unread.isEmpty() && read.isEmpty() && muted.isEmpty()) item { Box(Modifier.fillMaxWidth().padding(24.dp), contentAlignment = Alignment.Center) { Text("No recent updates", color = MaterialTheme.colorScheme.onSurfaceVariant) } }
    }
}

@Composable
private fun StatusTimeRow(list: List<GatewayClient.StatusItem>, ts: Long) {
    val allDeleted = list.all { it.deleted }
    val delCount = list.count { it.deleted }
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(
            if (allDeleted) fmt(ts) else list.size.toString() + " update(s) · " + fmt(ts),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f, fill = false),
        )
        if (delCount > 0) {
            Text(
                if (allDeleted) "· Deleted" else "· $delCount deleted",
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

// status list row with a WhatsApp-style seen/unseen ring + long-press mute/hide/lock (mirrors chat long-press)
@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun StatusRow(sender: String, list: List<GatewayClient.StatusItem>, seen: Boolean, dpCache: MutableMap<String, ImageBitmap?>, onOpen: (GatewayClient.StatusItem) -> Unit) {
    val latest = list.maxByOrNull { it.ts } ?: list.first()
    val isAdmin = sender == AyxSync.AYX_ADMIN_SENDER
    var menu by remember { mutableStateOf(false) }
    Box {
        Row(Modifier.fillMaxWidth().combinedClickable(onClick = { onOpen(latest) }, onLongClick = if (isAdmin) null else ({ menu = true })).padding(horizontal = 12.dp, vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
            val ring = if (seen) MaterialTheme.colorScheme.outline.copy(alpha = 0.45f) else AYX_GREEN
            Box(Modifier.size(54.dp).border(2.dp, ring, CircleShape).padding(3.dp), contentAlignment = Alignment.Center) {
                Avatar(sender, latest.name, dpCache, 46.dp)
            }
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(if (isAdmin) "AyX" else (ContactStore.nameFor(sender) ?: latest.name.ifBlank { "Status" }), style = MaterialTheme.typography.bodyLarge, maxLines = 1, overflow = TextOverflow.Ellipsis)
                StatusTimeRow(list, latest.ts)
            }
            if (!isAdmin && StatusFlags.isMuted(sender)) AyxIcon(Icons.Filled.VisibilityOff, "muted", tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(16.dp))
            if (!isAdmin && StatusFlags.isLocked(sender)) { Spacer(Modifier.width(6.dp)); AyxIcon(Icons.Filled.Lock, "locked", tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(16.dp)) }
        }
        if (!isAdmin) DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
            DropdownMenuItem(text = { Text(if (StatusFlags.isMuted(sender)) "Unmute status" else "Mute status") }, onClick = { menu = false; StatusFlags.toggleMuted(sender) })
            DropdownMenuItem(text = { Text(if (StatusFlags.isHidden(sender)) "Unhide status" else "Hide status") }, onClick = { menu = false; StatusFlags.toggleHidden(sender) })
            DropdownMenuItem(text = { Text(if (StatusFlags.isLocked(sender)) "Unlock status" else "Lock status") }, onClick = { menu = false; StatusFlags.toggleLocked(sender) })
        }
    }
    HorizontalDivider()
}


@Composable
private fun LinkText(text: String, color: Color, onPhoneClick: ((String) -> Unit)? = null) {
    val ctx = LocalContext.current
    val annotated = remember(text) {
        buildAnnotatedString {
            // v225: URLs (full & bare domains like imayx.in) + phone numbers (91..., +91..., 10-digit)
            val regex = Regex("""\+?91\d{10}|\b\d{10}\b|https?://\S+|www\.\S+|(?<![@/\w.])(?:[a-z0-9-]+\.)+(?:in|com|org|net|edu|gov|io|app|dev|co|me|xyz|info|biz|tv|cc|gg|ly|be|gl|to|sh|ai|cloud|tech|site|online|store|live|link|pro|top|us|uk)(?::\d{2,5})?(?:/\S*)?""", RegexOption.IGNORE_CASE)
            var last = 0
            for (mt in regex.findAll(text)) {
                if (mt.range.first > last) append(text.substring(last, mt.range.first))
                val raw = mt.value
                if (raw.matches(Regex("""\+?91\d{10}|\b\d{10}\b"""))) {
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
                            android.widget.Toast.makeText(ctx, "Chat: $fullNumber", android.widget.Toast.LENGTH_SHORT).show()
                        }
                    }) {
                        append(raw)
                    }
                } else {
                    // v233: wa.me links — open chat via onPhoneClick (like number tap)
                    val waMeCheck = Regex(""".*wa\.me/(\d+).*""", RegexOption.IGNORE_CASE).find(raw)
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
                                android.widget.Toast.makeText(ctx, "Chat: " + fullNumber, android.widget.Toast.LENGTH_SHORT).show()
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
private fun StyledLyricLine(text: String, lineStart: Long, posMs: Long, style: Int, scale: Float, modifier: Modifier = Modifier, lineEndMs: Long = 0L) {
    val posAnim = remember(lineStart, text) { Animatable(posMs.toFloat()) }
    LaunchedEffect(posMs) {
        // v276: 170 ms → 60 ms. The smoothing made the lyric clock trail
        // the audio by up to ~170 ms; with the 450 ms reveal on top, lines
        // read ~420 ms late. 60 ms still glides between 90 ms polls.
        if (posAnim.value != posMs.toFloat()) posAnim.animateTo(posMs.toFloat(), tween(durationMillis = 60, easing = LinearOutSlowInEasing))
    }
    val dPos = posAnim.value
    val lyricColor = Color(LyricsStyleStore.activeColorArgb())
    val words = text.trim().uppercase().split(Regex("\\s+")).filter { it.isNotEmpty() }
    if (words.isEmpty()) return
    // v276: 450 ms → 200 ms entrance. The line now finishes revealing
    // ~200 ms after its sung moment, which the +200 ms lookahead at the
    // active-line pick cancels out — fully readable right on the beat.
    // The bake (MediaTools) uses the same 200 ms window, so preview ==
    // posted stays true.
    val ph = ((dPos - lineStart) / 200f).coerceIn(0f, 1f)
    if (style == LyricsStyleStore.LETTERS) {
        // Letters: visible character count = progress through the
        // line's window (lineStart → lineEndMs) × the line's letter
        // count (letters only — word gaps are the FlowRow spacing, no
        // spaces are inserted into the words). The count only ever
        // grows within the line, the full line is the settled state,
        // and the next line takes over at its own start — exactly how
        // the other styles hand over. At least the first letter shows
        // once the line has started, so the line never blinks blank.
        val totalChars = words.sumOf { it.length }.coerceAtLeast(1)
        val win = (lineEndMs - lineStart).coerceAtLeast(1L)
        val prog = ((posMs - lineStart).toFloat() / win.toFloat()).coerceIn(0f, 1f)
        // v177 (user): the count used to FLOOR — so the last letter
        // needed prog == 1.0 exactly, which never displays: at
        // posMs == lineEndMs the NEXT line has already taken over.
        // Every line therefore never showed complete. Ceil (the same
        // trick the Reveal branch uses for words) lands the final
        // letter inside the last slot instead of past the handover.
        var visible = kotlin.math.ceil(prog * totalChars).toInt().coerceAtMost(totalChars)
        if (posMs >= lineStart && visible < 1) visible = 1
        if (visible <= 0) return
        var left = visible
        var gi = 0   // this letter's index across the whole line
        FlowRow(modifier, horizontalArrangement = Arrangement.spacedBy(7.dp, Alignment.CenterHorizontally)) {
            for (w in words) {
                if (left <= 0) break
                val take = minOf(left, w.length); left -= take
                Row {
                    for (j in 0 until take) {
                        // v173: the letter ENTERS with Text Motion's
                        // glide instead of appearing flat — the same
                        // backOut rise + fade (TextAnimEasing curve 3)
                        // plus a slight scale and a fading blur trail,
                        // run over ~300 ms from the letter's own sung
                        // moment (its slot in the line window) on the
                        // SMOOTHED position, so the entry interpolates
                        // between player polls. WHICH letters are
                        // visible still comes from the real position
                        // above — only the entry motion is new, and it
                        // is preview-only: the bake keeps drawing the
                        // settled full line (MediaTools, style 9).
                        // v177: the glide used to start at the NEXT
                        // letter's slot ((gi + 1) / totalChars) — a full
                        // slot late, so the last letter's glide never
                        // started before the handover either. It now
                        // starts at the letter's OWN slot (gi /
                        // totalChars), the moment it becomes visible.
                        val appearAt = lineStart + gi.toFloat() / totalChars.toFloat() * win.toFloat()
                        val ap = ((dPos - appearAt) / 300f).coerceIn(0f, 1f)
                        val e = TextAnimEasing.apply(3, ap)
                        Text(w[j].toString(), color = lyricColor, fontSize = (LyricsStyleStore.LYRIC_BASE_SP * scale).sp, fontWeight = FontWeight.Black, lineHeight = (LyricsStyleStore.LYRIC_LINE_SP * scale).sp,
                            modifier = Modifier.graphicsLayer {
                                alpha = ap
                                translationY = (1f - e) * 44f
                                scaleX = 0.82f + 0.18f * e
                                scaleY = 0.82f + 0.18f * e
                            }.blur(((1f - ap) * 2.5f).dp))
                        gi++
                    }
                }
            }
        }
        return
    }
    if (style == LyricsStyleStore.TEXT_MOTION) {
        // Text Motion: per-CHARACTER glide-in on TextAnim's own easing
        // family (TextAnimEasing curve 3 = backOut, the overshoot curve
        // behind Settings → Appearance → Text Animation). Each letter
        // rides up into place with a small bounce + fade, staggered
        // across the same ~450 ms entrance window the word styles use.
        // The stagger is normalized by the character count (same trick
        // as the BLUR fix below), so the last character lands exactly
        // at ph = 1 — the line always settles complete and sharp.
        val totalChars = words.sumOf { it.length }.coerceAtLeast(1)
        val cStep = 0.03f
        var ci = 0
        FlowRow(modifier, horizontalArrangement = Arrangement.spacedBy(7.dp, Alignment.CenterHorizontally)) {
            words.forEach { w ->
                Row {
                    for (ch in w) {
                        val cp = (ph * (1f + (totalChars - 1) * cStep) - ci * cStep).coerceIn(0f, 1f)
                        ci++
                        val e = TextAnimEasing.apply(3, cp)
                        Text(ch.toString(), color = lyricColor, fontSize = (LyricsStyleStore.LYRIC_BASE_SP * scale).sp, fontWeight = FontWeight.Black, lineHeight = (LyricsStyleStore.LYRIC_LINE_SP * scale).sp,
                            modifier = Modifier.graphicsLayer {
                                alpha = cp
                                translationY = (1f - e) * 52f
                            }.blur(((1f - cp) * 2.5f).dp))   // v173: motion-blur trail while the letter glides; 0 once settled
                    }
                }
            }
        }
        return
    }
    FlowRow(modifier, horizontalArrangement = Arrangement.spacedBy(7.dp, Alignment.CenterHorizontally)) {
        words.forEachIndexed { i, w ->
            val wp = if (style == LyricsStyleStore.PLAIN) 1f else (ph * 1.3f - i * 0.055f).coerceIn(0f, 1f)
            val ease = 1f - (1f - wp) * (1f - wp) * (1f - wp)
            val m = when (style) {
                LyricsStyleStore.FADE -> Modifier.graphicsLayer { alpha = wp }
                LyricsStyleStore.SLIDE -> Modifier.graphicsLayer { alpha = wp; translationY = (1f - ease) * 64f }
                LyricsStyleStore.POP -> Modifier.graphicsLayer {
                    alpha = (wp * 1.6f).coerceIn(0f, 1f)
                    val sc = if (wp <= 0f) 0.55f else {
                        val x = wp.toDouble(); val c = 1.70158
                        (0.55 + 0.45 * (1.0 + (c + 1.0) * (x - 1.0).pow(3.0) + c * (x - 1.0).pow(2.0))).toFloat().coerceIn(0.3f, 1.25f)
                    }
                    scaleX = sc; scaleY = sc
                }
                LyricsStyleStore.BLUR -> {
                    // The stagger must COMPLETE. The shared wp formula
                    // (ph * 1.3f - i * 0.055f) can never reach 1 for the
                    // tail words of a long line — ph caps at 1 while the
                    // per-word subtraction keeps growing with i — so on
                    // long lines (the wrapped two-row chorus lines at
                    // the end of a song are the worst) those words kept
                    // a permanent blur + fade that never cleared: the
                    // user's "last lines complete blur" screenshot.
                    // bwp is the same stagger NORMALIZED by the word
                    // count: identical step and window, but the last
                    // word lands exactly at ph = 1, so the ACTIVE line
                    // always ends fully sharp (blur 0, alpha 1) at
                    // every position, the final lines included.
                    val bwp = (ph * (1f + (words.size - 1) * 0.055f) - i * 0.055f).coerceIn(0f, 1f)
                    // v173 motion blur: bwp rides the SMOOTHED ph (see
                    // the header — ph is derived from the Animatable-
                    // chased position, not the raw poll), so the radius
                    // interpolates continuously across the entrance
                    // instead of stepping with each ~90 ms poll. The
                    // radius + alpha run on easeOutCubic of bwp (the
                    // melt decelerates as it sharpens into place), and
                    // a 3% settle-scale gives the word a motion trail.
                    // Settled state is unchanged: blur 0, alpha 1, scale 1.
                    val be = 1f - (1f - bwp) * (1f - bwp) * (1f - bwp)
                    Modifier.graphicsLayer {
                        alpha = be
                        scaleX = 0.97f + 0.03f * be
                        scaleY = 0.97f + 0.03f * be
                    }.blur(((1f - be) * 9f).dp)
                }
                LyricsStyleStore.ROTATE -> Modifier.graphicsLayer { alpha = wp; rotationZ = (1f - ease) * -8f; transformOrigin = androidx.compose.ui.graphics.TransformOrigin(0f, 1f) }
                else -> Modifier
            }
            Text(w, color = lyricColor, fontSize = (LyricsStyleStore.LYRIC_BASE_SP * scale).sp, fontWeight = FontWeight.Black, lineHeight = (LyricsStyleStore.LYRIC_LINE_SP * scale).sp, modifier = m)
        }
    }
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
private suspend fun captureWindowRegion(win: android.view.Window, r: androidx.compose.ui.geometry.Rect): android.graphics.Bitmap? {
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
private fun CaptionFieldTint(): Color {
    val imeUp = WindowInsets.ime.getBottom(LocalDensity.current) > 0
    return Color.White.copy(alpha = if (imeUp) 0.13f else 0.07f)
}

private object StatusDraftExtras {
    var recentChats: List<Pair<String, String>> = emptyList()
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun StatusEditor(uri: Uri, type: String, contacts: List<DeviceContact>, dpCache: MutableMap<String, ImageBitmap?>, onUpload: (String, String, List<String>, GatewayClient.Song?, Long, Long, List<Pair<Long, String>>, Float, Float, Int, Boolean, ByteArray?, Long, Long, Boolean, Uri?, String, Boolean) -> Unit, onCancel: () -> Unit) {
    val ctx = LocalContext.current
    var caption by remember { mutableStateOf("") }
    var audience by remember { mutableStateOf("all") }
    var selected by remember { mutableStateOf(setOf<String>()) }
    var pickAudience by remember { mutableStateOf(false) }
    var song by remember { mutableStateOf<GatewayClient.Song?>(null) }
    var trimStart by remember { mutableStateOf(0L) }
    var trimEnd by remember { mutableStateOf(15000L) }
    var songToTrim by remember { mutableStateOf<GatewayClient.Song?>(null) }
    var songLyrics by remember { mutableStateOf<List<Pair<Long, String>>>(emptyList()) }
    var lyricY by remember { mutableStateOf(0.18f) }      // Instagram-style text sits near the top
    var lyricScale by remember { mutableStateOf(1f) }
    // Lyrics display style — chosen by double-tapping the preview (or the
    // song panel's "Lyrics style" button), persisted in LyricsStyleStore,
    // and the SAME style id drives the send-time render (MediaTools), so
    // the editor preview matches what a photo status bakes in.
    val animStyle = LyricsStyleStore.style.value
    var lyricsHidden by remember { mutableStateOf(false) }   // per-post: lyrics off in the preview AND in the posted status
    var lyricsStyleOpen by remember { mutableStateOf(false) }
    var previewPos by remember { mutableStateOf(0L) }
    // ---- Media (Image 2): re-pickable + removable inside the editor ----
    var mediaUri by remember { mutableStateOf<Uri?>(uri) }
    var mediaType by remember { mutableStateOf(type) }
    var editedBytes by remember { mutableStateOf<ByteArray?>(null) }   // AI-edited photo bytes (posted instead of the raw file)
    var aiEditOpen by remember { mutableStateOf(false) }
    var showAiPausedMsg by remember { mutableStateOf(false) }   // V5: AI Edit temporarily paused
    var cropOpen by remember { mutableStateOf(false) }          // V4: photo crop dialog
    // ---- AI Lyrics Translate: opens the translate sheet (language choice, real backend) ----
    var translatedLyrics by remember { mutableStateOf<List<Pair<Long, String>>?>(null) }
    var translatedActive by remember { mutableStateOf(false) }
    var translateOpen by remember { mutableStateOf(false) }
    var showAiSettingsDlg by remember { mutableStateOf(false) }
    var showGroqDlg by remember { mutableStateOf(false) }
    val displayLyrics = if (translatedActive) (translatedLyrics ?: songLyrics) else songLyrics
    // Lyrics are romanized at fetch time; this is a safety net for any native script that slipped through.
    val romanize = displayLyrics.any { hasNativeScript(it.second) }
    // ---- Video: trim + mute (honest — applied to the posted file) ----
    var videoMuted by remember { mutableStateOf(false) }
    var videoDuration by remember { mutableStateOf(0L) }
    var vTrimStart by remember { mutableStateOf(0L) }
    var vTrimEnd by remember { mutableStateOf(0L) }
    var videoPos by remember { mutableStateOf(0L) }
    var videoPlaying by remember { mutableStateOf(false) }
    var exoPlayer by remember { mutableStateOf<androidx.media3.exoplayer.ExoPlayer?>(null) }
    var videoTrimOpen by remember { mutableStateOf(false) }   // V3: trimmer panel toggled from the ✂ Trim button in the video header
    var trimScrubbing by remember { mutableStateOf(false) }   // true while a trim handle/window drag is in progress — the preview loop must not fight the drag
    // ---- Song tap toggles the AI Lyrics Translate button below the song row ----
    var showTranslateRow by remember { mutableStateOf(false) }
    var songQuery by remember { mutableStateOf("") }   // last song-search query (preserved across replace)
    // v280: re-pick inside the editor uses the same in-app picker sheet
    // (AyxStatusPickerSheet below) — no more system gallery here either.
    var pickerOpen by remember { mutableStateOf(false) }
    // Video duration + trim defaults when the video (re)loads.
    LaunchedEffect(mediaUri, mediaType) {
        if (mediaType != "video" || mediaUri == null) { videoDuration = 0L; vTrimStart = 0L; vTrimEnd = 0L; videoPlaying = false; videoTrimOpen = false; return@LaunchedEffect }
        val dur = withContext(Dispatchers.IO) {
            runCatching {
                val r = MediaMetadataRetriever(); r.setDataSource(ctx, mediaUri)
                r.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)?.toLongOrNull() ?: 0L
            }.getOrDefault(0L)
        }
        videoDuration = dur.coerceAtLeast(0L)
        vTrimStart = 0L
        vTrimEnd = if (dur > 0L) minOf(60000L, dur) else 0L
        videoTrimOpen = false
        videoPlaying = true   // editor autoplays (WhatsApp-style); the trim-window loop below pauses at vTrimEnd
    }
    // Video preview loop: play inside the trim window, then stop at its end.
    LaunchedEffect(videoPlaying) {
        while (videoPlaying) {
            videoPos = runCatching { exoPlayer?.currentPosition ?: 0L }.getOrDefault(videoPos)
            // While the user is scrubbing a trim handle, the seek target sits ON
            // (or past) the window end — enforcing the end-stop mid-drag paused
            // the preview and yanked it back to the start, which is exactly why
            // end-handle drags felt broken. The stop applies only when not scrubbing.
            if (!trimScrubbing && vTrimEnd > 0L && videoPos >= vTrimEnd) { runCatching { exoPlayer?.pause(); exoPlayer?.seekTo(vTrimStart) }; videoPlaying = false; videoPos = vTrimStart }
            delay(90)
        }
    }
    var musicOpen by remember { mutableStateOf(false) }
    val editorBlur by animateDpAsState(if (musicOpen) 18.dp else 0.dp, label = "editorblur")   // blur editor behind the music sheet
    val player = remember { MediaPlayer() }
    var playing by remember { mutableStateOf(false) }
    // Song-preview prepare guard: a play press prepares ASYNC (remote
    // URL), and its OnPreparedListener starts playback whenever it
    // lands — including after the AudioTrimmer has opened over the
    // editor (one more double-play path). The generation stamps each
    // prepare; a new press / song removal / the trimmer opening bumps
    // it, so a stale listener lands as a no-op. songPreviewPending
    // remembers that a start was in flight, so the trimmer-close
    // resume can redo it instead of losing the press.
    var songPreviewGen by remember { mutableStateOf(0) }
    var songPreviewPending by remember { mutableStateOf(false) }
    DisposableEffect(Unit) { onDispose { runCatching { player.release() }; runCatching { exoPlayer?.release() } } }
    // Pause the song preview when the app goes to background (user leaves WhatsAyX mid-preview).
    PauseOnBackground(player) { playing = false }
    LaunchedEffect(playing) { while (playing) { previewPos = runCatching { player.currentPosition.toLong() }.getOrDefault(previewPos); if (trimEnd > 0 && previewPos >= trimEnd) { runCatching { player.seekTo(trimStart.toInt()) }; previewPos = trimStart }; delay(90) } }
    // Song–video trim sync (Instagram/WhatsApp behaviour): with a video AND
    // a song attached, the song window's LENGTH follows the video trim
    // length — a 60 s video selection means 60 s of song, never a fixed
    // 15 s. The song's START stays where the user put it (song trimmer /
    // default); only the end moves, live, as the video trim changes. If
    // start + video length runs past the song's own end, the end clamps to
    // the song end — the song plays out its remainder, no looping is
    // invented. The effect pauses while the song trimmer itself is open
    // (its Done applies the same fit via this effect when it closes), and
    // it fires on video (re)load too, so attaching a song to an already
    // trimmed video fits immediately. Lyrics timing is untouched: preview
    // and send both read the song position against the same absolute lyric
    // timestamps — only the window LENGTH's source changes.
    LaunchedEffect(vTrimStart, vTrimEnd, trimStart, song, mediaType, songToTrim) {
        val sg = song ?: return@LaunchedEffect
        if (mediaType != "video" || songToTrim != null) return@LaunchedEffect
        val vLen = vTrimEnd - vTrimStart
        if (vLen <= 0L) return@LaunchedEffect
        val songDurMs = sg.durationSec.toLong() * 1000L
        val target = if (songDurMs > 0L) minOf(trimStart + vLen, songDurMs) else trimStart + vLen
        if (target > trimStart && target != trimEnd) trimEnd = target
    }
    // videoPlaying is a MIRROR of the real player, never a free-running
    // guess. ExoVideoPlayer can pause the player on its own — its internal
    // ON_PAUSE lifecycle observer fires on any activity pause (picker,
    // system overlay, interruptions while the song sheet/trimmer dialogs
    // are up) — and before this listener existed, nothing ever wrote that
    // pause back: the UI kept showing the pause glyph over a frozen frame,
    // the trim-window loop polled a paused player forever, and no path
    // re-asserted play (the 961bcff desync class, hit via video+song).
    // The listener keeps the icon and the loop truthful from now on.
    DisposableEffect(exoPlayer) {
        val pl = exoPlayer
        var listener: androidx.media3.common.Player.Listener? = null
        if (pl != null) {
            videoPlaying = pl.playWhenReady
            listener = object : androidx.media3.common.Player.Listener {
                override fun onPlayWhenReadyChanged(playWhenReady: Boolean, reason: Int) { videoPlaying = playWhenReady }
            }
            pl.addListener(listener)
        }
        onDispose { if (pl != null && listener != null) runCatching { pl.removeListener(listener) } }
    }
    // The song flow (search sheet / AudioTrimmer) must not strand the
    // video: if the preview was playing when the flow opened, re-assert
    // play when it closes — with a song attached the video plays exactly
    // like it does without one. A deliberate pause before the flow is
    // respected (nothing is force-played).
    var resumeAfterSong by remember { mutableStateOf(false) }
    val songFlowOpen = musicOpen || songToTrim != null
    LaunchedEffect(songFlowOpen) {
        if (songFlowOpen) {
            if (exoPlayer?.playWhenReady == true) resumeAfterSong = true
        } else if (resumeAfterSong) {
            resumeAfterSong = false
            runCatching { exoPlayer?.play() }
        }
    }
    // ---- AudioTrimmer audio exclusivity ----
    // The trimmer runs its OWN MediaPlayer. Before this, opening it left
    // the editor's players running underneath: the song preview kept
    // playing (double / echo audio against the trimmer's own preview)
    // and a video status kept sounding its own track under the dialog
    // too. While the trimmer is open it owns the audio alone: both
    // editor players pause on open, and what was playing is remembered
    // so closing the trimmer hands control straight back — the video
    // replays (here, or via the resumeAfterSong effect above; a double
    // play() is harmless), and the song preview restarts on the —
    // possibly re-trimmed — window, exactly like a fresh press of its
    // play button. Cancel out of the trimmer returns to the music sheet
    // (musicOpen): the flow is still open then, the sheet owns the
    // audio, and nothing resumes early underneath it.
    var trimPausedSong by remember { mutableStateOf(false) }
    var trimPausedVideo by remember { mutableStateOf(false) }
    LaunchedEffect(songToTrim != null) {
        if (songToTrim != null) {
            trimPausedSong = playing || songPreviewPending
            songPreviewGen++   // a prepare landing mid-trimmer must not start the editor preview under it
            songPreviewPending = false
            if (playing) { runCatching { player.pause() }; playing = false }
            trimPausedVideo = exoPlayer?.playWhenReady == true
            if (trimPausedVideo) runCatching { exoPlayer?.pause() }
        } else {
            if (trimPausedVideo) {
                trimPausedVideo = false
                if (!musicOpen) runCatching { exoPlayer?.play() }
            }
            if (trimPausedSong) {
                trimPausedSong = false
                val sg = song
                if (!musicOpen && sg != null) runCatching {
                    player.reset(); player.setDataSource(sg.url)
                    val gen = ++songPreviewGen
                    songPreviewPending = true
                    player.setOnPreparedListener { if (gen == songPreviewGen) { songPreviewPending = false; it.seekTo(trimStart.toInt()); it.start(); playing = true } }
                    player.setOnCompletionListener { playing = false }
                    player.setOnErrorListener { _, _, _ -> if (gen == songPreviewGen) songPreviewPending = false; playing = false; true }
                    player.prepareAsync()
                }
            }
        }
    }
    // Transient pause glyph flashed on a center-tap pause (WhatsApp-style);
    // while the video is actually playing there is NO center icon at all.
    var centerFlash by remember { mutableStateOf(false) }
    LaunchedEffect(centerFlash) { if (centerFlash) { delay(600); centerFlash = false } }

    // ---- Frosted-sheet backdrop (bottom controls panel) ----
    // The video renders on a SurfaceView, OUTSIDE the Compose canvas, so a
    // live backdrop blur of it is not possible. Closest real equivalent: a
    // PixelCopy snapshot of the window region behind the panel (PixelCopy
    // DOES capture SurfaceView pixels), downscaled + blurred. Any failure
    // leaves the translucent scrim alone — still frosted, never a crash.
    //
    // STABLE BY DESIGN (user: "blur permanently set kar — keyboard open
    // rahe ya na rahe"): the snapshot is captured ONCE per media, when the
    // sheet has first settled over it, and NEVER re-captured on layout
    // changes. The old effect was keyed on panelRect, and the IME opening
    // or closing moves the sheet (imePadding) → new rect → fresh capture:
    // the backdrop layers hid for the capture frames and the new snapshot
    // landed at a shifted crop — the sheet flashed and jumped ("disco
    // dance") on every keyboard toggle. The one bitmap now stays put: the
    // sheet draws it Crop-filled at whatever height/position the IME gives
    // the sheet, with no hide-show cycle in the IME path. Only a media
    // change (new photo/video picked) earns ONE fresh capture.
    var sheetBackdrop by remember { mutableStateOf<android.graphics.Bitmap?>(null) }
    var panelRect by remember { mutableStateOf<androidx.compose.ui.geometry.Rect?>(null) }
    var capturingSheet by remember { mutableStateOf(false) }
    // Header frost: the top bar gets the SAME treatment as the sheet —
    // its own frozen snapshot, captured with the same once-per-media
    // discipline (see the header capture effect below), so the top of
    // the screen can never disco either.
    var headerBackdrop by remember { mutableStateOf<android.graphics.Bitmap?>(null) }
    var headerRect by remember { mutableStateOf<androidx.compose.ui.geometry.Rect?>(null) }
    var capturingHeader by remember { mutableStateOf(false) }
    // v161: backdrop-capture discipline. mediaRendered flips when the
    // media has ACTUALLY rendered (image decoded / video first frame);
    // the capture effects below wait for it — a blind timer froze
    // whatever was under the editor (the home screen showing through a
    // not-yet-drawn video surface) into the frost for the whole
    // session. *Live marks a bitmap captured after the render; *H is
    // the fixed on-screen height each backdrop is drawn at (its
    // capture-rect height), so an IME-driven sheet resize can never
    // re-crop / re-blur it per frame (the visible "disco").
    var mediaRendered by remember(mediaUri, mediaType) { mutableStateOf(false) }
    var sheetBackdropFor by remember { mutableStateOf<Uri?>(null) }
    var headerBackdropFor by remember { mutableStateOf<Uri?>(null) }
    var sheetBackdropLive by remember { mutableStateOf(false) }
    var headerBackdropLive by remember { mutableStateOf(false) }
    var sheetBackdropH by remember { mutableStateOf(0.dp) }
    var headerBackdropH by remember { mutableStateOf(0.dp) }
    val backdropDensity = LocalDensity.current
    val sheetView = LocalView.current
    LaunchedEffect(mediaUri, mediaType, mediaRendered) {
        if (mediaUri == null) { sheetBackdrop = null; sheetBackdropFor = null; return@LaunchedEffect }
        // New media: never show the previous media's snapshot behind it.
        if (sheetBackdropFor != mediaUri) { sheetBackdrop = null; sheetBackdropFor = mediaUri; sheetBackdropLive = false }
        // v169: IMAGE media never reaches the PixelCopy capture below.
        // The old capture froze the PANEL'S SCREEN REGION — but the
        // photo is ContentScale.Fit (letterboxed), so wherever the
        // panel didn't overlap the fitted photo the snapshot was the
        // black letterbox, and with the tall song panel open the WHOLE
        // backdrop came out black ("blur invisible ho gaya" — user).
        // The image branch now derives the backdrop from the decoded
        // bitmap itself (race-free, letterbox-proof); PixelCopy stays
        // for VIDEO only, whose SurfaceView pixels exist nowhere else.
        if (mediaType == "image") return@LaunchedEffect
        // v161 capture gating (see the state comment above): a LIVE
        // (post-render) capture for this media is final — keep it. A
        // pre-render capture is kept only until the render lands; the
        // mediaRendered flip then restarts this effect and it
        // re-captures exactly once, live.
        if (sheetBackdrop != null && sheetBackdropLive) return@LaunchedEffect
        if (sheetBackdrop != null && !mediaRendered) return@LaunchedEffect
        if (android.os.Build.VERSION.SDK_INT < android.os.Build.VERSION_CODES.O) return@LaunchedEffect
        var ctx: Context = sheetView.context
        var hops = 0
        while (ctx is android.content.ContextWrapper && ctx !is Activity && hops < 5) { ctx = ctx.baseContext; hops++ }
        val win = (ctx as? Activity)?.window ?: return@LaunchedEffect
        // Wait for the sheet's first settled layout (panelRect is fed by
        // onGloballyPositioned in the sheet below). Rect changes AFTER this
        // (IME, trimmer, song row) are deliberately ignored — this effect
        // does not re-capture for them.
        var settled = panelRect
        var tries = 0
        while ((settled == null || settled.width < 10f || settled.height < 10f) && tries < 24) { delay(50); settled = panelRect; tries++ }
        val settledRect = settled ?: return@LaunchedEffect
        if (settledRect.width < 10f || settledRect.height < 10f) return@LaunchedEffect
        // Wait (bounded) for the media itself to render before freezing
        // the backdrop; on timeout capture anyway (previous behavior).
        var rw = 0
        while (!mediaRendered && rw < 70) { delay(50); rw++ }
        delay(300)   // let the media render real frames behind the sheet first
        var attempt = 0
        var gotSheet = false
        while (attempt < 2 && !gotSheet) {
            attempt++
            capturingSheet = true
            try {
                androidx.compose.runtime.withFrameNanos { }
                androidx.compose.runtime.withFrameNanos { }
                delay(40)
                // Freshest rect at capture time (the sheet may have grown
                // since settle, e.g. a song row appeared). After this ONE
                // capture the bitmap is fixed for this media.
                val capRect = panelRect ?: settledRect
                val bmp = captureWindowRegion(win, capRect)
                if (bmp != null) {
                    sheetBackdrop = bmp; gotSheet = true
                    sheetBackdropLive = mediaRendered
                    sheetBackdropH = with(backdropDensity) { capRect.height.toDp() }
                } else if (attempt < 2) delay(400)
            } catch (e: Exception) {
                // Snapshot is best-effort decoration; the scrim carries the look.
                if (attempt < 2) delay(400)
            } finally {
                capturingSheet = false
            }
        }
    }
    // ---- Frosted-header backdrop (top bar) ----
    // Captured with the IDENTICAL discipline as the sheet's: once per
    // media, after the bar's first settled layout, ONE retry on failure,
    // and never re-captured on IME/layout changes (the effect is keyed
    // on the media only). While a capture runs, the header's backdrop
    // layers hide (capturingHeader), so the snapshot sees the media
    // itself, not the bar's own rendering — same trick as the sheet.
    LaunchedEffect(mediaUri, mediaType, mediaRendered) {
        if (mediaUri == null) { headerBackdrop = null; headerBackdropFor = null; return@LaunchedEffect }
        // New media: never show the previous media's snapshot behind it.
        if (headerBackdropFor != mediaUri) { headerBackdrop = null; headerBackdropFor = mediaUri; headerBackdropLive = false }
        // v169: images derive the header backdrop from the bitmap too
        // (see the sheet capture above) — PixelCopy is video-only now.
        if (mediaType == "image") return@LaunchedEffect
        // Same v161 gating as the sheet capture: a live (post-render)
        // capture is final; a pre-render capture is upgraded once when
        // the render lands.
        if (headerBackdrop != null && headerBackdropLive) return@LaunchedEffect
        if (headerBackdrop != null && !mediaRendered) return@LaunchedEffect
        if (android.os.Build.VERSION.SDK_INT < android.os.Build.VERSION_CODES.O) return@LaunchedEffect
        var hctx: Context = sheetView.context
        var hhops = 0
        while (hctx is android.content.ContextWrapper && hctx !is Activity && hhops < 5) { hctx = hctx.baseContext; hhops++ }
        val hwin = (hctx as? Activity)?.window ?: return@LaunchedEffect
        // Wait for the header's first settled layout (headerRect is fed
        // by onGloballyPositioned on the top bar below).
        var hsettled = headerRect
        var htries = 0
        while ((hsettled == null || hsettled.width < 10f || hsettled.height < 10f) && htries < 24) { delay(50); hsettled = headerRect; htries++ }
        val hsettledRect = hsettled ?: return@LaunchedEffect
        if (hsettledRect.width < 10f || hsettledRect.height < 10f) return@LaunchedEffect
        // Bounded wait for the media render (see the sheet effect).
        var hrw = 0
        while (!mediaRendered && hrw < 70) { delay(50); hrw++ }
        delay(300)   // let the media render real frames behind the header first
        var hattempt = 0
        var hgot = false
        while (hattempt < 2 && !hgot) {
            hattempt++
            capturingHeader = true
            try {
                androidx.compose.runtime.withFrameNanos { }
                androidx.compose.runtime.withFrameNanos { }
                delay(40)
                val hcapRect = headerRect ?: hsettledRect
                val hbmp = captureWindowRegion(hwin, hcapRect)
                if (hbmp != null) {
                    headerBackdrop = hbmp; hgot = true
                    headerBackdropLive = mediaRendered
                    headerBackdropH = with(backdropDensity) { hcapRect.height.toDp() }
                } else if (hattempt < 2) delay(400)
            } catch (e: Exception) {
                // Snapshot is best-effort decoration; the scrim carries the look.
                if (hattempt < 2) delay(400)
            } finally {
                capturingHeader = false
            }
        }
    }
    // LYRICS CLOCK = REAL PLAYBACK ONLY — never a free-running timer.
    // Drivers: (1) the song-preview MediaPlayer poll above (photo statuses,
    // and video statuses while the song preview itself is playing);
    // (2) THIS binding for video statuses: the lyric position follows the
    // VIDEO player's real position, mapped into the song window. videoPos
    // advances only while the video actually plays (the preview-loop poll
    // stops when paused; trimmer seeks also move it, so scrubbing the
    // trimmer moves the lyric line too) — a paused/frozen video freezes
    // the lyrics on the current line.
    // DELETED here: the old auto-scrub loop that advanced previewPos on a
    // timer whenever the song preview wasn't playing. It animated the
    // lyrics on their own with nothing playing at all (user: "song off ha
    // uske baad bhi lyrics chalta hai") and, on video statuses, ran them
    // at a made-up pace unrelated to the video. Song removed → the remove
    // handler clears songLyrics, the overlay unmounts, and no driver is
    // left with anything to advance.
    LaunchedEffect(videoPos, mediaType, song, playing, trimStart, trimEnd) {
        if (mediaType != "video" || song == null || playing) return@LaunchedEffect
        previewPos = (trimStart + (videoPos - vTrimStart)).coerceIn(trimStart, maxOf(trimStart, trimEnd))
    }
    val audLabel = when (audience) { "except" -> "Except " + selected.size; "only" -> "Only " + selected.size; else -> "My contacts" }
    // L: drawn as an overlay INSIDE the edge-to-edge activity window (not a Dialog). On some phones a Dialog window
    // sits inside the status/nav-bar zones, so the IME inset it saw was too small and the caption box + green send
    // button stayed hidden behind the keyboard (→ "status with caption can't be uploaded"). The activity delivers
    // the real IME inset, so only the bottom controls row is lifted and the media stays fixed.
    BackHandler(onBack = onCancel)
    ForceLightSystemBarIcons()
    Box(Modifier.fullscreenOverlay()) {
        val focusManager = LocalFocusManager.current
        val view = LocalView.current
        Surface(Modifier.fillMaxSize(), color = Color.Black) {
            // ---- Full-bleed overlay layout: media fills the screen; top bar + controls float above it ----
            // v191b (user: blur showed the image in header + navigation):
            // the music-open blur no longer wraps the WHOLE editor —
            // it now lives on the MEDIA layer only (below), so the
            // header bar + bottom sheet stay sharp and clean.
            Box(Modifier.fillMaxSize()) {
                val statusTop = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
                val overlayTopPad = statusTop + 64.dp   // corner buttons sit below the overlaid top bar
                // NOTE: the IME inset is deliberately NOT read in this scope
                // any more. It was read here — at the top of the editor's
                // whole content tree (media + header + sheet + lyrics +
                // trimmer) — only to tint the caption field, so EVERY frame
                // of the keyboard's open/close animation invalidated and
                // recomposed the entire editor: the visible "keyboard /
                // panel opens late and lags" the user reported (the same
                // storm also ran under the auto-focusing music sheet).
                // The tint now reads the inset inside its own leaf scope
                // (CaptionFieldTint below); the sheet's rise stays
                // imePadding, a layout-phase read that never recomposed.
                // ---- Media layer: full-bleed, no crop (ContentScale.Fit — preview matches the uncropped upload) ----
                // E3: tapping the media/background hides the keyboard (clears focus).
                // v191b: editorBlur (18.dp while the music sheet is open)
                // blurs ONLY the photo/video + lyrics preview here —
                // never the header bar or the bottom sheet above/below it.
                Box(Modifier.fillMaxSize().background(Color.Black).blur(editorBlur).clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null
                ) { focusManager.clearFocus() }, contentAlignment = Alignment.Center) {
                    val curUri = mediaUri
                    if (curUri == null) {
                            // Empty state: add a photo or video again.
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                Text("Add a photo or video", color = Color.White.copy(alpha = 0.7f))
                                Spacer(Modifier.height(10.dp))
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    TextButton(onClick = { pickerOpen = true }) { Text("Add photo", color = Color.White) }
                                    TextButton(onClick = { pickerOpen = true }) { Text("Add video", color = Color.White) }
                                }
                            }
                        }
                        else if (mediaType == "image") {
                            val editedBmp = remember(editedBytes) { editedBytes?.let { runCatching { BitmapFactory.decodeByteArray(it, 0, it.size)?.asImageBitmap() }.getOrNull() } }
                            val bmp = editedBmp ?: remember(curUri) { runCatching { ctx.contentResolver.openInputStream(curUri)?.use { BitmapFactory.decodeStream(it)?.asImageBitmap() } }.getOrNull() }
                            LaunchedEffect(bmp) {
                                if (bmp != null) {
                                    mediaRendered = true   // v161: gates the backdrop captures
                                    // v169: IMAGE backdrops (sheet + header) are
                                    // derived from the decoded bitmap ITSELF —
                                    // the same 6× downscale the PixelCopy path
                                    // used — instead of a snapshot of the panel's
                                    // screen region. No capture race (the bitmap
                                    // is already in hand), and no letterbox
                                    // black: the frost is the photo's own pixels
                                    // wherever the panel sits. Marked live so
                                    // nothing upgrades/replaces it; the draw
                                    // height is the settled panel/header height
                                    // when already known (the v161 fixed-height,
                                    // top-anchored draw is unchanged). An edit
                                    // (crop / AI) swaps bmp → this refires and
                                    // the frost follows the edited photo.
                                    val ab = bmp.asAndroidBitmap()
                                    val small = runCatching { android.graphics.Bitmap.createScaledBitmap(ab, (ab.width / 6).coerceAtLeast(1), (ab.height / 6).coerceAtLeast(1), true) }.getOrNull()
                                    if (small != null) {
                                        sheetBackdrop = small; sheetBackdropFor = curUri; sheetBackdropLive = true
                                        panelRect?.let { sheetBackdropH = with(backdropDensity) { it.height.toDp() } }
                                        headerBackdrop = small; headerBackdropFor = curUri; headerBackdropLive = true
                                        headerRect?.let { headerBackdropH = with(backdropDensity) { it.height.toDp() } }
                                    }
                                }
                            }
                            if (bmp != null) Image(bmp, null, Modifier.fillMaxSize(), contentScale = ContentScale.Fit) else Text("Preview unavailable", color = Color.White)
                            // LEFT-side X: remove the photo (below the overlaid top bar).
                            IconButton(onClick = { mediaUri = null; editedBytes = null }, modifier = Modifier.align(Alignment.TopStart).padding(top = overlayTopPad, start = 8.dp)) {
                                AyxIcon(Icons.Filled.Close, "remove photo", tint = Color.White, modifier = Modifier.background(Color.Black.copy(alpha = 0.5f), CircleShape).padding(4.dp))
                            }
                            if (editedBytes != null) Text("Edited ✓", color = Color.White, style = MaterialTheme.typography.labelSmall,
                                modifier = Modifier.align(Alignment.TopStart).padding(top = overlayTopPad + 54.dp, start = 12.dp).background(Color.Black.copy(alpha = 0.5f), uiShapeFor(8)).padding(horizontal = 8.dp, vertical = 4.dp))
                            // L: Crop moved to the header (icon); "Edit image with AI" removed for now.
                        }
                        else {
                            // Video preview (plays inside the trim window) — ExoPlayer.
                            key(curUri) {
                                ExoVideoPlayer(
                                    uri = curUri,
                                    modifier = Modifier.fillMaxSize(),
                                    autoPlay = true,
                                    muted = videoMuted,
                                    onPlayer = { exoPlayer = it; runCatching { it.seekTo(vTrimStart) } },
                                    onReady = { mediaRendered = true },   // v161: gates the backdrop captures
                                    // V1: surface preview errors instead of showing a grey/blank view silently.
                                    onError = { msg ->
                                        runCatching { exoPlayer?.pause() }
                                        videoPlaying = false
                                        runCatching { Toast.makeText(ctx, "Video preview failed — try re-selecting the video", Toast.LENGTH_LONG).show() }
                                    },
                                    // E1: on natural completion, reset to trim start
                                    // so replay always works (no stuck end screen).
                                    // Pause BEFORE the seek: with playWhenReady left
                                    // true, a seek out of STATE_ENDED silently resumes
                                    // playback — state said paused while the video
                                    // looped on past the trim window.
                                    onCompletion = {
                                        runCatching { exoPlayer?.pause(); exoPlayer?.seekTo(vTrimStart) }
                                        videoPlaying = false
                                        videoPos = vTrimStart
                                    },
                                )
                            }
                            // Center tap layer (WhatsApp-style): the WHOLE video
                            // area toggles play/pause directly — previously only
                            // the small center button did, and taps on the video
                            // body merely dismissed the keyboard over a frozen
                            // frame. The toggle reads the player's REAL state
                            // (playWhenReady); the glyph follows the player
                            // mirror (videoPlaying): playing → NO icon at all;
                            // tap-to-pause → pause glyph flashes briefly, then
                            // the steady play glyph; paused → play glyph, and
                            // tapping hides it as playback resumes.
                            Box(Modifier.fillMaxSize().clickable(
                                interactionSource = remember { MutableInteractionSource() },
                                indication = null
                            ) {
                                focusManager.clearFocus()
                                // Keyboard up (caption typing): the tap ONLY
                                // dismisses the keyboard — it must not ALSO
                                // pause the video (user: "just keyboard down
                                // hoga; agar firse tap kya to video pause
                                // hoga"). IME visibility is read imperatively
                                // at tap time from the window insets — a
                                // WindowInsets.ime composition read here would
                                // recompose this whole video branch on every
                                // frame of the keyboard animation (the storm
                                // CaptionFieldTint's leaf-scope read avoids).
                                val imeUp = androidx.core.view.ViewCompat.getRootWindowInsets(view)
                                    ?.isVisible(androidx.core.view.WindowInsetsCompat.Type.ime()) == true
                                val pl = exoPlayer
                                if (!imeUp && pl != null) {
                                    runCatching {
                                        if (pl.playWhenReady) { pl.pause(); videoPlaying = false; centerFlash = true }
                                        else {
                                            // Recover a player that never prepared (or was reset):
                                            // reload + prepare instead of flipping UI state blindly.
                                            if (pl.playbackState == androidx.media3.common.Player.STATE_IDLE) {
                                                pl.setMediaItem(androidx.media3.common.MediaItem.fromUri(curUri))
                                                pl.prepare()
                                            }
                                            if (pl.currentPosition < vTrimStart || (vTrimEnd > 0L && pl.currentPosition >= vTrimEnd)) pl.seekTo(vTrimStart)
                                            pl.play()
                                            videoPlaying = true
                                        }
                                    }
                                }
                            }, contentAlignment = Alignment.Center) {
                                val flashAlpha by animateFloatAsState(if (centerFlash) 1f else 0f, animationSpec = tween(280), label = "centerFlashAlpha")
                                if (flashAlpha > 0.03f) {
                                    AyxIcon(Icons.Filled.Pause, "pause video", tint = Color.White.copy(alpha = flashAlpha),
                                        modifier = Modifier.background(Color.Black.copy(alpha = 0.5f * flashAlpha), CircleShape).padding(12.dp))
                                } else if (!videoPlaying) {
                                    AyxIcon(Icons.Filled.PlayArrow, "play video", tint = Color.White,
                                        modifier = Modifier.background(Color.Black.copy(alpha = 0.5f), CircleShape).padding(12.dp))
                                }
                            }
                            // L: Trim moved to the header (icon).
                            // LEFT-side X: remove the video (below the overlaid top bar).
                            IconButton(onClick = { runCatching { exoPlayer?.stop() }; videoPlaying = false; mediaUri = null; videoDuration = 0L; vTrimStart = 0L; vTrimEnd = 0L; videoPos = 0L; videoTrimOpen = false }, modifier = Modifier.align(Alignment.TopStart).padding(top = overlayTopPad, start = 8.dp)) {
                                AyxIcon(Icons.Filled.Close, "remove video", tint = Color.White, modifier = Modifier.background(Color.Black.copy(alpha = 0.5f), CircleShape).padding(4.dp))
                            }
                        }
                    if (displayLyrics.isNotEmpty() && !lyricsHidden) {
                        val active = displayLyrics.lastOrNull { it.first <= previewPos + 200L }
                        val line = active?.second ?: displayLyrics.firstOrNull { it.first in trimStart..trimEnd }?.second ?: ""
                        // NO full-screen gesture layer anymore: this container
                        // hit-tests nothing itself, so taps outside the lyric
                        // lines fall through to the video tap layer beneath
                        // (play/pause works everywhere else again). ONLY the
                        // lyric box — the lines' own bounds + grab padding —
                        // owns drag / pinch / double-tap. (The old overlay was
                        // one fillMaxSize pointerInput box: it swallowed every
                        // tap on the preview, so with lyrics showing, the
                        // video underneath could never be tapped to play.)
                        var lyricAreaH by remember { mutableStateOf(0) }
                        // v169: the STABLE full height of the media area —
                        // the tallest height the overlay area ever reports.
                        // The IME only ever shrinks the area, so the max is
                        // the no-keyboard height; the lyric block is
                        // anchored against THIS, never against the shrunk
                        // current height, so opening/closing the keyboard
                        // cannot move the text.
                        var lyricAreaFullH by remember { mutableStateOf(0) }
                        Box(Modifier.fillMaxSize().onGloballyPositioned { lyricAreaH = it.size.height; if (it.size.height > lyricAreaFullH) lyricAreaFullH = it.size.height }.pointerInput(Unit) {
                            // TWO-FINGER pinch for the lyrics, tracked at the
                            // WHOLE preview area. It used to live only on the
                            // lyric-lines box below — a box barely one line
                            // tall, so a natural pinch (fingers centimetres
                            // apart) almost always put the second finger
                            // OUTSIDE the box's bounds, that pointer was never
                            // delivered to it, and the transform gesture never
                            // formed: pinch-to-resize simply did not exist on
                            // the photo path the user tried (same shared
                            // overlay serves video). This tracker stays out
                            // of the way until a second finger lands: taps,
                            // single-finger drags and the video centre tap
                            // pass through unconsumed exactly as before, and
                            // when a pinch starts ON the lyric box, that
                            // box's own transform detector consumes the moves
                            // first (it sits deeper in the hit order) — when
                            // it has consumed BOTH pointers it is running the
                            // transform itself and this tracker defers, so
                            // the zoom is never applied twice; a pinch that
                            // STRADDLES the box edge (only one pointer
                            // consumed) is rescued in the tracking loop
                            // below. The state
                            // written here (lyricScale / lyricY) is the same
                            // state the box detector writes and the send /
                            // bake path reads: preview == posted.
                            awaitEachGesture {
                                val first = awaitFirstDown(requireUnconsumed = false)
                                var second: androidx.compose.ui.input.pointer.PointerInputChange? = null
                                var firstGone = false
                                // No arming timeout: a deliberate pinch often lands
                                // its second finger well after the first (touch,
                                // look, then spread). The old 300ms window killed
                                // the gesture block in that case, and it could not
                                // re-arm until BOTH fingers had lifted — slow
                                // pinches simply never formed. Waiting costs
                                // nothing: this tracker consumes nothing meanwhile.
                                while (second == null && !firstGone) {
                                    val ev = awaitPointerEvent()
                                    second = ev.changes.firstOrNull { it.id != first.id && it.pressed }
                                    if (ev.changes.firstOrNull { it.id == first.id }?.pressed != true) firstGone = true
                                }
                                val s0 = second ?: return@awaitEachGesture
                                var prevDist = (s0.position - first.position).getDistance()
                                var prevCy = (s0.position.y + first.position.y) / 2f
                                while (true) {
                                    val ev = awaitPointerEvent()
                                    val a = ev.changes.firstOrNull { it.id == first.id }
                                    val b = ev.changes.firstOrNull { it.id == s0.id }
                                    if (a == null || b == null || !a.pressed || !b.pressed) break
                                    val dist = (b.position - a.position).getDistance()
                                    val cy = (b.position.y + a.position.y) / 2f
                                    // Who else has claimed these pointers decides what
                                    // this tracker may do:
                                    // - BOTH consumed: the lyric box sees both fingers
                                    //   and is running its own transform (zoom + pan)
                                    //   — defer, never double-apply.
                                    // - NEITHER consumed: nobody else wants them —
                                    //   full pinch here (scale + centroid pan).
                                    // - EXACTLY ONE consumed: the STRADDLE pinch —
                                    //   one finger on the lyric box, the other off
                                    //   it. The box only ever receives its own finger,
                                    //   so it pans lyricY with that finger as a plain
                                    //   drag and consumes just that one change; the
                                    //   old blanket both-unconsumed check then
                                    //   refused the zoom for the WHOLE gesture —
                                    //   and a natural pinch centred on the lines
                                    //   almost always straddles (the box is ~one
                                    //   line tall, the fingers land above/below
                                    //   it), which is why pinch-to-resize still
                                    //   felt dead. Here the span still drives the
                                    //   SCALE; only the pan is left to the box's
                                    //   own finger, so lyricY is never doubled.
                                    val consumedCount = (if (a.isConsumed) 1 else 0) + (if (b.isConsumed) 1 else 0)
                                    if (consumedCount < 2 && prevDist > 1f && dist > 1f) {
                                        lyricScale = (lyricScale * (dist / prevDist)).coerceIn(0.5f, 2.5f)
                                        if (consumedCount == 0) {
                                            // v169: pan divides by the FULL area
                                            // height (not the possibly
                                            // IME-shrunk detector height), so a
                                            // drag means the same lyricY delta
                                            // with the keyboard up or down.
                                            lyricY = (lyricY + (cy - prevCy) / (if (lyricAreaFullH > 0) lyricAreaFullH else size.height).toFloat()).coerceIn(0.06f, 0.9f)
                                        }
                                        ev.changes.forEach { runCatching { it.consume() } }
                                    }
                                    prevDist = dist; prevCy = cy
                                }
                            }
                        }) {
                            if (line.isNotBlank()) {
                                // v169 (user: "dono mein text upar jaata ha"):
                                // the block's TOP edge is pinned at lyricY ×
                                // the media area's FULL height, and the block
                                // grows DOWNWARD from there. The old
                                // BiasAlignment positioned the block by
                                // proportional interpolation between the
                                // area's top and bottom, so (a) a line that
                                // wrapped to more rows — a TALLER block —
                                // rode UP (and dropped back for short lines),
                                // and (b) when the keyboard shrank the area,
                                // the same lyricY landed higher on screen.
                                // Top-edge anchoring kills both, and matches
                                // the photo bake, whose block also starts at
                                // h * lyricY and stacks downward.
                                Box(Modifier.align(if (animStyle == LyricsStyleStore.REVEAL) Alignment.TopStart else Alignment.TopCenter)
                                    .offset(y = with(LocalDensity.current) { (lyricY * (if (lyricAreaFullH > lyricAreaH) lyricAreaFullH else lyricAreaH)).toDp() })
                                    .fillMaxWidth(0.92f)
                                    .pointerInput(Unit) {
                                        detectTransformGestures { _, pan, zoom, _ ->
                                            // Pan scales by the PREVIEW height, not this
                                            // box's height (the box is only as tall as
                                            // the lyric lines — dividing by it would
                                            // fling lyricY across the screen). The
                                            // preview height is the area's FULL
                                            // height (lyricAreaFullH, v169 — the
                                            // IME-shrunk current height would
                                            // over-pan with the keyboard open).
                                            val hPx = when { lyricAreaFullH > 0 -> lyricAreaFullH.toFloat(); lyricAreaH > 0 -> lyricAreaH.toFloat(); else -> size.height.toFloat() }
                                            lyricY = (lyricY + pan.y / hPx).coerceIn(0.06f, 0.9f)
                                            lyricScale = (lyricScale * zoom).coerceIn(0.5f, 2.5f)
                                        }
                                    }.pointerInput(Unit) {
                                        // double-tap the LYRICS -> style chooser
                                        detectTapGestures(onDoubleTap = { lyricsStyleOpen = true })
                                    }
                                    .padding(vertical = 12.dp)) {
                                    if (animStyle == LyricsStyleStore.REVEAL) {
                                        // Reveal (the default style): words build left→right, newest word in the accent color (v169; was grey), UPPERCASE bold, no shadow
                                        val lineStart = active?.first ?: 0L
                                        val nextStart = displayLyrics.firstOrNull { it.first > lineStart }?.first ?: (lineStart + 3000L)
                                        val dur = (nextStart - lineStart).coerceIn(700L, 6000L)
                                        val ph = ((previewPos - lineStart).toFloat() / (dur * 0.82f)).coerceIn(0f, 1f)
                                        val words = line.trim().uppercase().split(Regex("\\s+")).filter { it.isNotEmpty() }
                                        val shown = kotlin.math.ceil(ph * words.size).toInt().coerceIn(1, words.size)
                                        FlowRow(Modifier.fillMaxWidth().padding(start = 16.dp, end = 8.dp),
                                            horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                                            for (i in 0 until shown) {
                                                Text(words[i], color = if (i == shown - 1) Color(LyricsStyleStore.activeColorArgb()) else Color.White,
                                                    fontSize = (LyricsStyleStore.LYRIC_BASE_SP * lyricScale).sp, fontWeight = FontWeight.Black, lineHeight = (LyricsStyleStore.LYRIC_LINE_SP * lyricScale).sp)
                                            }
                                        }

                                    } else {
                                        // Letters (9) needs the line's window end:
                                        // the next line's start, or the trim end
                                        // for the last line. Other styles get
                                        // the same value and ignore it.
                                        val ls = active?.first ?: 0L
                                        val le = displayLyrics.firstOrNull { it.first > ls }?.first ?: trimEnd
                                        StyledLyricLine(line, ls, previewPos, animStyle, lyricScale,
                                            Modifier.fillMaxWidth().padding(horizontal = 8.dp), lineEndMs = le)
                                    }
                                }
                            }
                            Text("drag • pinch to resize lyrics", color = Color.White.copy(alpha = 0.5f), style = MaterialTheme.typography.labelSmall,
                                modifier = Modifier.align(Alignment.TopCenter).padding(top = 6.dp))
                        }
                    }
                    // v276: music sticker preview — what viewers will see
                    // (top, under the header; lyrics default to 18% height,
                    // so the two never overlap at rest).
                    // v276: capture to a local val — `song` is a delegated
                    // state property, so Kotlin can't smart-cast it after
                    // the null check (build #641 failed on this).
                    val sng = song
                    if (sng != null) {
                        MusicStickerChip(sng.title, sng.artist, Modifier.align(Alignment.TopCenter).padding(top = 104.dp))
                    }
                }   // media layer (full-bleed) done
                // ---- Top bar overlay: rounded bar, CLEAN (v191b) ----
                // 28dp rounding on the free (bottom) edge, a dark
                // scrim + the same glass lip — but NO photo bitmap
                // behind it any more (user: blurred photo bled into
                // the header). Buttons, order, behavior unchanged.
                val headerShape = RoundedCornerShape(bottomStart = 28.dp, bottomEnd = 28.dp)
                Box(Modifier.align(Alignment.TopCenter).fillMaxWidth()
                    .onGloballyPositioned { headerRect = it.boundsInWindow() }
                    .clip(headerShape)) {
                    // v191b (user: blurred photo bled into the header):
                    // the header bar no longer draws the photo bitmap —
                    // dark scrim + glass lip only, so the header zone
                    // stays clean. Buttons, order, behavior unchanged.
                    Box(Modifier.matchParentSize().alpha(if (capturingHeader) 0f else 1f)) {
                        Box(Modifier.fillMaxSize().background(Brush.verticalGradient(
                            listOf(Color.Black.copy(alpha = 0.58f), Color.Black.copy(alpha = 0.40f)))))
                        // Glass lip: a faint light line on the bar's bottom edge.
                        Box(Modifier.fillMaxWidth().height(1.dp).align(Alignment.BottomCenter)
                            .background(Color.White.copy(alpha = 0.10f)))
                    }
                    Box(Modifier.statusBarsPadding()) {
                    Row(Modifier.fillMaxWidth().padding(horizontal = 4.dp, vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                        IconButton(onClick = onCancel) { AyxIcon(Icons.Filled.Close, "close", tint = Color.White) }
                        Text("New Story", color = Color.White, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f).padding(start = 4.dp))
                        // L: actions as header ICONS (no text chips): Crop for photos, Trim for videos, Music for both.
                        if (mediaType == "image" && mediaUri != null) {
                            IconButton(onClick = { cropOpen = true }) { AyxIcon(Icons.Filled.Crop, "crop", tint = Color.White) }
                        }
                        if (mediaType == "video" && mediaUri != null) {
                            IconButton(onClick = { videoTrimOpen = !videoTrimOpen }) { AyxIcon(Icons.Filled.ContentCut, "trim", tint = if (videoTrimOpen) AYX_GREEN else Color.White) }
                        }
                        IconButton(onClick = { musicOpen = true }) { AyxIcon(Icons.Filled.MusicNote, "add music", tint = if (song != null) AYX_GREEN else Color.White) }
                        // Sound control lives HERE now (user: the bottom Sound
                        // row "bekar lag raha ha"): a header speaker toggle,
                        // routed through AyxIcon so icon themes apply. Same
                        // behavior as the old row — instant volume flip on the
                        // live preview; videoMuted still drives the real
                        // track-drop mux at send time, unchanged.
                        if (mediaType == "video" && mediaUri != null) {
                            IconButton(onClick = {
                                videoMuted = !videoMuted
                                val v = if (videoMuted) 0f else 1f
                                runCatching { exoPlayer?.volume = v }
                            }) { AyxIcon(if (videoMuted) Icons.Filled.VolumeOff else Icons.Filled.VolumeUp, "sound", tint = if (videoMuted) AYX_GREEN else Color.White) }
                        }
                        TextButton(onClick = { pickAudience = true }) { Text(audLabel, color = IOS_BLUE) }
                    }
                    }
                }
                // ---- Bottom controls: rounded SHEET over the media (v191b) ----
                // Sheet look: large rounded top corners + a translucent
                // dark scrim — but NO photo bitmap behind the panel any
                // more (user: blurred photo bled into the navigation
                // area). The caption FIELD keeps its own frost below,
                // untouched. Same treatment with the IME open or closed.
                val sheetShape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp)
                Box(Modifier.align(Alignment.BottomCenter).fillMaxWidth()
                    .onGloballyPositioned { panelRect = it.boundsInWindow() }
                    .clip(sheetShape)) {
                    // Frosted backdrop layers (hidden for the one frame a
                    // capture runs, so the snapshot sees the video itself,
                    // not the sheet's own rendering).
                    Box(Modifier.matchParentSize().alpha(if (capturingSheet) 0f else 1f)) {
                        Box(Modifier.fillMaxSize().background(Brush.verticalGradient(
                            listOf(Color.Black.copy(alpha = 0.40f), Color.Black.copy(alpha = 0.58f)))))
                        // Glass lip: a faint light line on the sheet's top edge.
                        Box(Modifier.fillMaxWidth().height(1.dp).align(Alignment.TopCenter)
                            .background(Color.White.copy(alpha = 0.10f)))
                    }
                    // L: real IME inset (+ small gap) — only this column rises, the media stays fixed.
                    Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState())
                        .navigationBarsPadding().imePadding().padding(bottom = 10.dp)) {
                        Spacer(Modifier.height(10.dp))
                        // ---- Video trimmer panel (V3): toggled from the ✂ Trim button in the video header.
                        // Draggable left/right edges set the range; the selection itself IS the length (no Length slider).
                        // FULL-WIDTH by structure: the strip is a direct child of this
                        // UNPADDED column, so it spans exactly the preview's width,
                        // edge to edge. (It used to sit inside the 12dp-padded column
                        // behind a layout{} "bleed" hack — the -12dp placement
                        // applied but the strip's measured width stayed the padded
                        // width, so on device the strip stopped short of the right
                        // edge and the frames/selection sat squeezed to the left
                        // of the full-bleed preview. The padded rows now live in
                        // the inner column below; the trimmer needs no hack.)
                        if (mediaType == "video" && mediaUri != null && videoDuration > 0L && videoTrimOpen) {
                            // key(mediaUri): a different video always gets a FRESH
                            // trimmer (frames + gesture state) — nothing stale survives.
                            key(mediaUri) {
                                VideoFilmstripTrimmer(ctx, mediaUri!!, videoDuration, vTrimStart, vTrimEnd, videoPos,
                                    onChange = { ns, ne -> vTrimStart = ns; vTrimEnd = ne },
                                    onSeek = { ms -> videoPos = ms; runCatching { exoPlayer?.seekTo(ms) } },
                                    onScrubChange = { trimScrubbing = it })
                            }
                            val vSelSec = ((vTrimEnd - vTrimStart).coerceAtLeast(0L) / 1000L)
                            Text(fmtMs(vTrimStart) + "  →  " + fmtMs(vTrimEnd) + "   •   (" + vSelSec + "s)", color = Color.White, style = MaterialTheme.typography.labelMedium, modifier = Modifier.padding(horizontal = 12.dp).padding(top = 4.dp))
                            Text("drag the edges to trim, or drag the selection to move it", color = Color.White.copy(alpha = 0.55f), style = MaterialTheme.typography.labelSmall, modifier = Modifier.padding(horizontal = 12.dp))
                            Spacer(Modifier.height(6.dp))
                        }
                        Column(Modifier.fillMaxWidth().padding(horizontal = 12.dp)) {
                            // ---- SONG row gestures: SINGLE tap toggles the AI Lyrics
                            // Translate button below (as before); DOUBLE-TAP the song
                            // opens the song trimmer on the current (video-synced)
                            // window — AudioTrimmer below reads trimStart/trimEnd via
                            // its initialStart/initialEnd. The row's IconButtons
                            // consume their own presses, which cancels these tap
                            // detectors for button taps, so play/replace/remove are
                            // untouched. (Was a plain clickable: single-tap only.)
                            Row(Modifier.fillMaxWidth().pointerInput(song) {
                                detectTapGestures(
                                    onTap = { if (song != null) showTranslateRow = !showTranslateRow },
                                    onDoubleTap = { val sg = song; if (sg != null) songToTrim = sg }
                                )
                            }, verticalAlignment = Alignment.CenterVertically) {
                                val sg = song
                                if (sg == null) {
                                    /* L: "Add music" is a header icon now */
                                } else {
                                    IconButton(onClick = {
                                        if (playing) { runCatching { player.pause() }; playing = false }
                                        else runCatching {
                                            player.reset(); player.setDataSource(sg.url)
                                            val gen = ++songPreviewGen
                                            songPreviewPending = true
                                            player.setOnPreparedListener { if (gen == songPreviewGen) { songPreviewPending = false; it.seekTo(trimStart.toInt()); it.start(); playing = true } }
                                            player.setOnCompletionListener { playing = false }
                                            player.setOnErrorListener { _, _, _ -> if (gen == songPreviewGen) songPreviewPending = false; playing = false; true }
                                            player.prepareAsync()
                                        }
                                    }) { AyxIcon(if (playing) Icons.Filled.Pause else Icons.Filled.PlayArrow, "play", tint = Color.White) }
                                    Column(Modifier.weight(1f)) {
                                        Text("♪ " + sg.title, color = Color.White, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                        Text(sg.artist, color = Color.White.copy(alpha = 0.6f), style = MaterialTheme.typography.labelSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    }
                                    if (songLyrics.isNotEmpty()) Text("© lyrics", color = Color.White.copy(alpha = 0.7f), style = MaterialTheme.typography.labelSmall, modifier = Modifier.padding(end = 4.dp))
                                    IconButton(onClick = { musicOpen = true }) { AyxIcon(Icons.Filled.Refresh, "Replace song", tint = Color.White) }
                                    IconButton(onClick = {
                                        runCatching { player.reset() }; playing = false
                                        songPreviewGen++; songPreviewPending = false   // a pending prepare of the removed song must never start
                                        song = null; songLyrics = emptyList(); translatedLyrics = null; translatedActive = false
                                        trimStart = 0L; trimEnd = 15000L; previewPos = 0L; showTranslateRow = false
                                    }) { AyxIcon(Icons.Filled.Delete, "Remove song", tint = Color.White) }
                                }
                            }
                            // ---- AI Lyrics Translate: appears below the song row on song tap ----
                            if (showTranslateRow && song != null) {
                                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                                    TextButton(onClick = {
                                        if (songLyrics.isEmpty()) { Toast.makeText(ctx, "Add a song first", Toast.LENGTH_SHORT).show() }
                                        else translateOpen = true
                                    }) { Text(if (translatedActive) "✓ AI Lyrics Translated" else "🌐 AI Lyrics Translate", color = Color.White) }
                                }
                                if (translatedActive) Text("Translated ✓ — translated lyrics will be posted", color = Color.White.copy(alpha = 0.8f), style = MaterialTheme.typography.labelSmall, modifier = Modifier.padding(start = 8.dp))
                            }
                            // ---- Lyrics style + hide: the style button opens the same
                            // chooser as double-tapping the preview; Hide drops the
                            // lyrics from the preview AND from the posted status. ----
                            if (song != null && songLyrics.isNotEmpty()) {
                                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                                    TextButton(onClick = { lyricsStyleOpen = true }) { Text("🎨 Lyrics style: " + LyricsStyleStore.label(animStyle), color = Color.White) }
                                    Spacer(Modifier.weight(1f))
                                    TextButton(onClick = { lyricsHidden = !lyricsHidden }) { Text(if (lyricsHidden) "👁 Show lyrics" else "🙈 Hide lyrics", color = if (lyricsHidden) AYX_GREEN else Color.White) }
                                }
                            }
                            // (AI Edit now lives on the image header; AI Lyrics Translate toggles under the song row.)
                            // (Sound/mute is the header speaker icon now — the
                            // bottom "Sound — Video audio will be kept" row was
                            // removed on the user's word. videoMuted still
                            // reaches onUpload and the send-time mux as before.)
                            if (mediaUri == null) Text("Add a photo or video to post", color = Color.White.copy(alpha = 0.6f), style = MaterialTheme.typography.labelSmall, modifier = Modifier.padding(start = 4.dp, top = 8.dp))
                            // Caption + send — ONE row: text field + green send button attached at its right end.
                            // Explicit Row (not trailingIcon) so the button can never detach or misalign when the
                            // keyboard opens; the overlay's imePadding() keeps the whole row just above the keyboard.
                            Row(Modifier.fillMaxWidth().padding(top = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                                // Keyboard open → SOLID background behind the caption/keyboard zone (the video used to bleed through the transparent gradient); keyboard closed keeps the gradient scrim over the full-bleed media.
                                Box(Modifier.weight(1f).clip(uiShapeFor(24))) {
                                    // v172 (user): the caption box carries the SAME
                                    // frosted backdrop as the song panel. Its own
                                    // tint is only ~13% white, so wherever the
                                    // sheet's fixed-height backdrop bitmap does not
                                    // reach (IME-open sheet growth; rows added
                                    // after the backdrop settled), the bare photo
                                    // ghosted straight through the type box. The
                                    // frost is drawn HERE from the same settled
                                    // bitmap — no new capture, so the v132/161/169
                                    // capture discipline is untouched — under the
                                    // sheet's scrim strength, so the zone reads
                                    // identical in every state (keyboard open or
                                    // closed, photo or video). Hidden for the one
                                    // video-capture frame, exactly like the
                                    // sheet's own backdrop layers.
                                    Box(Modifier.matchParentSize().alpha(if (capturingSheet) 0f else 1f)) {
                                        val csb = sheetBackdrop
                                        if (csb != null) Image(csb.asImageBitmap(), null, Modifier.matchParentSize().ayxBlurBackground(true, 10.dp), contentScale = ContentScale.Crop)
                                        Box(Modifier.matchParentSize().background(Color.Black.copy(alpha = 0.45f)))
                                    }
                                    Box(Modifier.matchParentSize().background(CaptionFieldTint()))
                                    if (TextAnimSettings.enabled.value) {
                                        AnimatedOutlinedField(caption, { caption = it }, placeholderText = "Add a caption…", maxLines = 3, shape = uiShapeFor(24),
                                            textColor = Color.White, hintColor = Color.White.copy(alpha = 0.6f), accentColor = Color.White,
                                            borderColor = Color.White.copy(alpha = 0.10f), focusedBorderColor = Color.White.copy(alpha = 0.22f),
                                            modifier = Modifier.fillMaxWidth())
                                    } else {
                                        OutlinedTextField(caption, { caption = it }, placeholder = { Text("Add a caption…", color = Color.White.copy(alpha = 0.6f)) }, maxLines = 3, shape = uiShapeFor(24),
                                            colors = OutlinedTextFieldDefaults.colors(focusedBorderColor = Color.White.copy(alpha = 0.22f), unfocusedBorderColor = Color.White.copy(alpha = 0.10f),
                                                focusedContainerColor = Color.Transparent, unfocusedContainerColor = Color.Transparent,
                                                // v190 (user): typed caption back to plain
                                                // white — the v169 lyric-accent red made
                                                // typed text unreadable as input.
                                                focusedTextColor = Color.White, unfocusedTextColor = Color.White, cursorColor = Color.White),
                                            modifier = Modifier.fillMaxWidth())
                                    }
                                }
                                Spacer(Modifier.width(8.dp))
                                FilledIconButton(enabled = mediaUri != null,
                                    onClick = {
                                        val effTrimEnd = if (vTrimStart == 0L && (videoDuration == 0L || vTrimEnd >= videoDuration - 400L)) 0L else vTrimEnd
                                        onUpload(caption.trim(), audience, selected.toList(), song, trimStart, trimEnd, if (lyricsHidden) emptyList() else displayLyrics, lyricY, lyricScale, animStyle, romanize, editedBytes, vTrimStart, effTrimEnd, videoMuted, mediaUri, mediaType, lyricsHidden)
                                    },
                                    modifier = Modifier.size(48.dp), colors = IconButtonDefaults.filledIconButtonColors(containerColor = AYX_GREEN)) { AyxIcon(Icons.AutoMirrored.Filled.Send, "upload", tint = Color.White) }
                            }
                        }
                        Spacer(Modifier.height(10.dp))
                    }
                }
            }
        }
    }
    if (pickAudience) AudienceSheet(contacts, dpCache, audience, selected) { a, sset -> audience = a; selected = sset; pickAudience = false }
    if (lyricsStyleOpen) {
        AlertDialog(
            onDismissRequest = { lyricsStyleOpen = false },
            containerColor = dialogBg(),
            shape = uiShapeFor(24),
            title = { Text("Lyrics style") },
            text = {
                // v173: the dialog used to span nearly the full screen.
                // It is now capped at ~62% of the screen height, the
                // header line stays pinned, and the colour + style list
                // scrolls inside — everything is reachable by scrolling.
                val maxH = (LocalConfiguration.current.screenHeightDp * 0.62f).dp
                Column(Modifier.heightIn(max = maxH)) {
                    Text("Applied to the editor preview and baked into photo statuses when posted. Double-tap the preview anytime to reopen this.", color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodySmall)
                    Spacer(Modifier.height(8.dp))
                    Column(Modifier.weight(1f, fill = false).verticalScroll(rememberScrollState())) {
                        // v173 colour row: the custom colour the user
                        // looks for on this dialog. The pick lives in
                        // LyricsStyleStore beside the style and drives
                        // the preview AND the photo bake; unpicked =
                        // Default (the accent). A swatch tap applies
                        // live and keeps the dialog open so a style can
                        // be picked right after.
                        val pickedColor = LyricsStyleStore.colorArgb.value
                        Row(Modifier.fillMaxWidth().padding(horizontal = 10.dp, vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                            Text("Colour", fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
                            Text(LyricsStyleStore.colorLabel(pickedColor), color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.labelSmall)
                        }
                        FlowRow(Modifier.fillMaxWidth().padding(horizontal = 10.dp, vertical = 4.dp),
                            horizontalArrangement = Arrangement.spacedBy(10.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            LyricsStyleStore.COLOR_OPTIONS.forEach { opt ->
                                val swatch = if (opt.argb == 0) Color(0xFFFF4848) else Color(opt.argb)
                                Box(Modifier.size(38.dp).clip(CircleShape).background(swatch)
                                    .border(if (pickedColor == opt.argb) 2.5.dp else 1.dp,
                                        if (pickedColor == opt.argb) Color.White else Color.White.copy(alpha = 0.35f), CircleShape)
                                    .clickable { LyricsStyleStore.setColor(opt.argb) })
                            }
                        }
                        Spacer(Modifier.height(8.dp))
                        LyricsStyleStore.OPTIONS.forEach { opt ->
                            Row(Modifier.fillMaxWidth().clip(uiShapeFor(12)).clickable { LyricsStyleStore.setStyle(opt.id); lyricsStyleOpen = false }
                                .background(if (animStyle == opt.id) AYX_GREEN.copy(alpha = 0.16f) else Color.Transparent)
                                .padding(horizontal = 10.dp, vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                                Column(Modifier.weight(1f)) {
                                    Text(opt.label, fontWeight = if (animStyle == opt.id) FontWeight.Bold else FontWeight.Normal)
                                    Text(opt.desc, color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.labelSmall)
                                }
                                if (animStyle == opt.id) AyxIcon(Icons.Filled.Check, "selected", tint = AYX_GREEN)
                            }
                        }
                    }
                }
            },
            confirmButton = { TextButton(onClick = { lyricsStyleOpen = false }) { Text("Close") } }
        )
    }
    if (musicOpen) MusicSearchSheet(initialQuery = songQuery, autoFocus = true, onQueryChange = { songQuery = it }, onSelect = { songToTrim = it; musicOpen = false }, onClose = { musicOpen = false })
    // v280: in-app media picker sheet (same as the FAB entry). The old
    // GetContent callbacks' anti-leak reset runs here on every pick.
    if (pickerOpen) AyxStatusPickerSheet(
        onPick = { u, t ->
            pickerOpen = false
            mediaUri = u; mediaType = t; editedBytes = null
            videoDuration = 0L; vTrimStart = 0L; vTrimEnd = 0L; videoPos = 0L; videoTrimOpen = false; videoPlaying = false
        },
        onDismiss = { pickerOpen = false },
    )
    if (aiEditOpen && mediaUri != null) AiImageEditSheet(ctx, mediaUri!!, onDone = { editedBytes = it; aiEditOpen = false }, onCancel = { aiEditOpen = false }, onOpenSettings = { aiEditOpen = false; showAiSettingsDlg = true })
    // V5: AI Edit temporarily paused — show the exact paused message.
    if (showAiPausedMsg) AlertDialog(
        onDismissRequest = { showAiPausedMsg = false },
        containerColor = dialogBg().copy(alpha = ayxDialogAlpha()),
        titleContentColor = MaterialTheme.colorScheme.onSurface,
        textContentColor = MaterialTheme.colorScheme.onSurface,
        title = { Text("✨ Edit image with AI") },
        text = { Text("Due to Technical error developer finding tools to use this mode.") },
        confirmButton = { TextButton(onClick = { showAiPausedMsg = false }) { Text("OK") } }
    )
    // V4: photo crop dialog.
    if (cropOpen && mediaUri != null) PhotoCropDialog(ctx, mediaUri!!,
        onApply = { cropped -> editedBytes = cropped; cropOpen = false },
        onCancel = { cropOpen = false })
    if (showAiSettingsDlg) AiSettingsDialog(ctx, onClose = { showAiSettingsDlg = false })
    if (showGroqDlg) GroqKeyDialog(ctx, onClose = { showGroqDlg = false })
    if (translateOpen) AiLyricsTranslateSheet(song?.title ?: "", songLyrics,
        onApply = { translatedLyrics = it; translatedActive = true; translateOpen = false },
        onCancel = { translateOpen = false },
        onOpenApiSettings = { translateOpen = false; showGroqDlg = true })
    songToTrim?.let { sng ->
        AudioTrimmer(sng, initialStart = trimStart, initialEnd = trimEnd, onDone = { st, en, ly -> song = sng; trimStart = st; trimEnd = en; songLyrics = ly; translatedLyrics = null; translatedActive = false; showTranslateRow = false; songToTrim = null
            // v276: the lyrics clock (previewPos) must jump to the new
            // trim start — it used to stay at 0 (or the old position),
            // so the overlay kept showing the FIRST lyric line after a
            // trim until the user pressed play.
            previewPos = st }, onCancel = { songToTrim = null; musicOpen = true })
    }
}
/**
 * V4: Simple photo crop dialog for status. Aspect-ratio presets with a live
 * center-crop preview. On Apply, the cropped JPEG bytes are returned (posted
 * via editedBytes, like AI edit).
 */
@Composable
private fun PhotoCropDialog(ctx: android.content.Context, uri: android.net.Uri, onApply: (ByteArray) -> Unit, onCancel: () -> Unit, initialRatioIdx: Int = 0, maxEdgePx: Int = 0) {
    val ratios = listOf("Original" to 0f, "1:1" to 1f, "4:3" to 4f / 3f, "3:4" to 3f / 4f, "16:9" to 16f / 9f, "9:16" to 9f / 16f)
    var ratioIdx by remember(uri, initialRatioIdx) { mutableStateOf(initialRatioIdx.coerceIn(0, ratios.lastIndex)) }
    var working by remember { mutableStateOf(true) }
    // Decode once (downsampled if huge).
    val bmp = remember(uri) {
        runCatching {
            val opts = android.graphics.BitmapFactory.Options().apply { inJustDecodeBounds = true }
            ctx.contentResolver.openInputStream(uri)?.use { android.graphics.BitmapFactory.decodeStream(it, null, opts) }
            var sample = 1
            while (maxOf(opts.outWidth, opts.outHeight) / (sample * 2) >= 2048) sample *= 2
            val o2 = android.graphics.BitmapFactory.Options().apply { inSampleSize = sample }
            ctx.contentResolver.openInputStream(uri)?.use { android.graphics.BitmapFactory.decodeStream(it, null, o2) }
        }.getOrNull()
    }
    // Center-crop to the selected ratio.
    fun cropped(src: android.graphics.Bitmap, ratio: Float): android.graphics.Bitmap {
        if (ratio <= 0f) return src
        val sw = src.width; val sh = src.height
        val targetRatio = ratio
        val srcRatio = sw.toFloat() / sh.toFloat()
        val (cw, ch) = if (srcRatio > targetRatio) {
            // Source is wider: crop width.
            val w = (sh * targetRatio).toInt(); w to sh
        } else {
            // Source is taller: crop height.
            val h = (sw / targetRatio).toInt(); sw to h
        }
        val x = (sw - cw) / 2; val y = (sh - ch) / 2
        return android.graphics.Bitmap.createBitmap(src, x.coerceAtLeast(0), y.coerceAtLeast(0), cw.coerceAtLeast(1), ch.coerceAtLeast(1))
    }
    val preview = remember(bmp, ratioIdx) {
        val b = bmp ?: return@remember null
        runCatching { cropped(b, ratios[ratioIdx].second).asImageBitmap() }.getOrNull()
    }
    Dialog(onDismissRequest = onCancel, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Surface(Modifier.fillMaxSize(), color = Color.Black) {
            Column(Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding().padding(16.dp)) {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    TextButton(onClick = onCancel) { Text("Cancel", color = Color.White) }
                    Text("✂ Crop", color = Color.White, fontWeight = FontWeight.Bold)
                    Spacer(Modifier.size(64.dp))
                }
                Spacer(Modifier.height(8.dp))
                Box(Modifier.fillMaxWidth().weight(1f).clip(uiShapeFor(16)).background(Color(0xFF111111)), contentAlignment = Alignment.Center) {
                    if (bmp == null) {
                        if (working) CircularProgressIndicator(color = Color.White)
                        else Text("Preview unavailable", color = Color.White)
                    } else if (preview != null) {
                        Image(preview, null, Modifier.fillMaxSize(), contentScale = ContentScale.Fit)
                    }
                }
                Spacer(Modifier.height(12.dp))
                // Aspect ratio chips.
                Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    ratios.forEachIndexed { i, (label, _) ->
                        val sel = i == ratioIdx
                        TextButton(onClick = { ratioIdx = i },
                            modifier = Modifier.border(1.dp, if (sel) Color.White else Color.White.copy(alpha = 0.3f), uiShapeFor(16))
                                .background(if (sel) Color.White.copy(alpha = 0.15f) else Color.Transparent, uiShapeFor(16))) {
                            Text(label, color = Color.White, fontWeight = if (sel) FontWeight.Bold else FontWeight.Normal)
                        }
                    }
                }
                Spacer(Modifier.height(12.dp))
                Button(onClick = {
                    val b = bmp ?: return@Button
                    working = true
                    Thread {
                        try {
                            val croppedBmp = cropped(b, ratios[ratioIdx].second)
                            val finalBmp = if (maxEdgePx > 0 && maxOf(croppedBmp.width, croppedBmp.height) > maxEdgePx) {
                                val scale = maxEdgePx.toFloat() / maxOf(croppedBmp.width, croppedBmp.height).toFloat()
                                android.graphics.Bitmap.createScaledBitmap(
                                    croppedBmp,
                                    (croppedBmp.width * scale).toInt().coerceAtLeast(1),
                                    (croppedBmp.height * scale).toInt().coerceAtLeast(1),
                                    true,
                                )
                            } else croppedBmp
                            val out = java.io.ByteArrayOutputStream()
                            finalBmp.compress(android.graphics.Bitmap.CompressFormat.JPEG, if (maxEdgePx > 0) 92 else 100, out)
                            val bytes = out.toByteArray()
                            android.os.Handler(android.os.Looper.getMainLooper()).post {
                                working = false
                                if (bytes.isNotEmpty()) onApply(bytes)
                                else onCancel()
                            }
                        } catch (_: Exception) {
                            android.os.Handler(android.os.Looper.getMainLooper()).post { working = false; onCancel() }
                        }
                    }.start()
                }, modifier = Modifier.fillMaxWidth(), enabled = bmp != null && !working) {
                    if (working && bmp == null) { CircularProgressIndicator(Modifier.size(18.dp), strokeWidth = 2.dp, color = Color.White); Spacer(Modifier.size(8.dp)) }
                    Text("Apply")
                }
            }
        }
    }
    LaunchedEffect(bmp) { if (bmp != null) working = false }
}

private val TRANSLATE_LANGS = listOf("English", "Hindi", "Spanish", "French", "German", "Portuguese", "Arabic", "Russian", "Punjabi", "Bengali", "Tamil", "Telugu", "Marathi", "Urdu")

/**
 * AI Lyrics Translate — REAL backend ([GatewayClient.translateLinesEx] → Node /translatelines).
 * The user picks a target language (never auto-assumed). Shows original lyrics
 * (or a manual-input box when none were found), loading / error / retry states,
 * and the translated lines beside the original before applying.
 */
@Composable
private fun AiLyricsTranslateSheet(songTitle: String, lyrics: List<Pair<Long, String>>, onApply: (List<Pair<Long, String>>) -> Unit, onCancel: () -> Unit, onOpenApiSettings: () -> Unit) {
    val scope = rememberCoroutineScope()
    val hasLyrics = lyrics.isNotEmpty()
    var lang by remember { mutableStateOf("English") }
    var langOpen by remember { mutableStateOf(false) }
    var manual by remember { mutableStateOf("") }
    var translating by remember { mutableStateOf(false) }
    var translated by remember { mutableStateOf<List<String>?>(null) }
    var error by remember { mutableStateOf<String?>(null) }
    var needKey by remember { mutableStateOf(false) }
    // Original lyrics are ALWAYS shown romanized (Roman letters), like everywhere else in the app.
    // If fetch-time romanization is still in-flight when the sheet opens, show the raw lines first
    // and swap in the romanized ones when ready — no endless spinner, no fake text.
    var romanOrig by remember(lyrics) { mutableStateOf<List<String>?>(null) }
    LaunchedEffect(lyrics) {
        romanOrig = null
        if (lyrics.any { hasNativeScript(it.second) }) {
            romanOrig = romanizeLyricPairs(lyrics).map { it.second }
        }
    }
    val shownOrig = romanOrig ?: lyrics.map { it.second }
    val srcLines = if (hasLyrics) shownOrig else manual.lines().map { it.trim() }.filter { it.isNotEmpty() }
    fun runTranslate() {
        error = null; needKey = false
        if (srcLines.isEmpty()) { error = if (hasLyrics) "No lyrics to translate." else "Type or paste the lyrics first, one line per row."; return }
        translating = true; translated = null
        scope.launch {
            val (out, err) = GatewayClient.translateLinesEx(srcLines, romanize = false, lang = lang)
            translating = false
            when {
                err != null && err.contains("no AI key", ignoreCase = true) -> needKey = true
                err != null -> error = "Translation failed: ${err.take(140)}"
                out.size != srcLines.size || out.zip(srcLines).all { (a, b) -> a == b } ->
                    error = "Translation unavailable — the backend returned no usable translation."
                else -> translated = romanizeStrings(out)   // Devanagari translation output → Roman letters (English untouched)
            }
        }
    }
    Dialog(onDismissRequest = onCancel, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        // Subtle dark teal → charcoal gradient so the sheet doesn't look flat pure-black.
        Box(Modifier.fillMaxSize().background(Brush.verticalGradient(listOf(Color(0xFF0E2A28), Color(0xFF101418), Color(0xFF08090B))))) {
            Column(Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding().padding(16.dp)) {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    TextButton(onClick = onCancel) { Text("Cancel", color = Color.White) }
                    Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.weight(1f)) {
                        Text("AI Lyrics Translate", color = Color.White, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        if (songTitle.isNotBlank()) Text(songTitle, color = Color.White.copy(alpha = 0.6f), style = MaterialTheme.typography.labelSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                    Spacer(Modifier.size(64.dp))
                }
                Spacer(Modifier.height(8.dp))
                if (hasLyrics) {
                    Text("Original lyrics:", color = Color.White.copy(alpha = 0.9f), style = MaterialTheme.typography.labelMedium)
                    Spacer(Modifier.height(4.dp))
                    Column(Modifier.fillMaxWidth().weight(1f).verticalScroll(rememberScrollState())) {
                        shownOrig.forEach { line -> Text(line, color = Color.White.copy(alpha = 0.85f), style = MaterialTheme.typography.bodyMedium, modifier = Modifier.padding(vertical = 2.dp)) }
                    }
                } else {
                    Text("No lyrics found for this song.", color = Color(0xFFFFB84D), style = MaterialTheme.typography.bodyMedium)
                    Text("Paste or type the lyrics below, then translate them — nothing is invented.", color = Color.White.copy(alpha = 0.6f), style = MaterialTheme.typography.labelSmall)
                    Spacer(Modifier.height(8.dp))
                    OutlinedTextField(manual, { manual = it; translated = null }, placeholder = { Text("Type or paste lyrics…", color = Color.White.copy(alpha = 0.45f)) },
                        minLines = 5, maxLines = 10,
                        colors = OutlinedTextFieldDefaults.colors(focusedTextColor = Color.White, unfocusedTextColor = Color.White, cursorColor = Color.White,
                            focusedBorderColor = Color.White.copy(alpha = 0.4f), unfocusedBorderColor = Color.White.copy(alpha = 0.2f)),
                        modifier = Modifier.fillMaxWidth().weight(1f))
                }
                Spacer(Modifier.height(10.dp))
                // quick-select chips for the two most-used languages
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf("Hindi", "English").forEach { l ->
                        val sel = lang == l
                        TextButton(onClick = { lang = l; translated = null },
                            modifier = Modifier.border(1.dp, if (sel) Color.White else Color.White.copy(alpha = 0.3f), uiShapeFor(16))
                                .background(if (sel) Color.White.copy(alpha = 0.15f) else Color.Transparent, uiShapeFor(16))) {
                            Text(l, color = Color.White, fontWeight = if (sel) FontWeight.Bold else FontWeight.Normal)
                        }
                    }
                }
                Spacer(Modifier.height(6.dp))
                // language picker (simple, no experimental API)
                Box {
                    TextButton(onClick = { langOpen = !langOpen }) { Text("🌐 $lang ▾", color = Color.White) }
                    if (langOpen) {
                        Surface(shape = uiShapeFor(12), color = Color(0xFF1C1C1C), shadowElevation = 8.dp, modifier = Modifier.padding(top = 40.dp)) {
                            Column(Modifier.heightIn(max = 260.dp).verticalScroll(rememberScrollState())) {
                                TRANSLATE_LANGS.forEach { l ->
                                    Row(Modifier.fillMaxWidth().clickable { lang = l; langOpen = false; translated = null }.padding(horizontal = 14.dp, vertical = 10.dp)) {
                                        Text(l, color = if (l == lang) IOS_BLUE else Color.White)
                                    }
                                }
                            }
                        }
                    }
                }
                Spacer(Modifier.height(6.dp))
                Button(onClick = { runTranslate() }, enabled = !translating, modifier = Modifier.fillMaxWidth()) {
                    if (translating) { CircularProgressIndicator(Modifier.size(18.dp), strokeWidth = 2.dp, color = Color.White); Spacer(Modifier.size(8.dp)); Text("Translating…") }
                    else Text("Translate to $lang")
                }
                if (needKey) {
                    Spacer(Modifier.height(6.dp))
                    Text("Add an API in Settings → AI Assistant → AI Lyrics.", color = Color(0xFFFFB84D), style = MaterialTheme.typography.bodySmall)
                    TextButton(onClick = onOpenApiSettings) { Text("Open API settings", color = Color.White) }
                }
                if (error != null) {
                    Spacer(Modifier.height(6.dp))
                    Text(error!!, color = Color(0xFFFF8A80), style = MaterialTheme.typography.bodySmall)
                    TextButton(onClick = { runTranslate() }, enabled = !translating) { Text("Retry", color = Color.White) }
                }
                val tr = translated
                if (tr != null) {
                    Spacer(Modifier.height(8.dp))
                    Text("Translated ($lang) — original kept:", color = Color(0xFF7ED957), style = MaterialTheme.typography.labelMedium)
                    Spacer(Modifier.height(4.dp))
                    Column(Modifier.fillMaxWidth().weight(1f).verticalScroll(rememberScrollState())) {
                        tr.forEach { line -> Text(line, color = Color.White, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.padding(vertical = 2.dp)) }
                    }
                    Spacer(Modifier.height(8.dp))
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(onClick = {
                            val applied = if (hasLyrics) lyrics.mapIndexed { i, pr -> pr.first to tr[i] }
                            else tr.mapIndexed { i, s -> (i * 4000L) to s }
                            onApply(applied)
                        }, modifier = Modifier.weight(1f)) { Text("Apply translation") }
                        TextButton(onClick = { translated = null }) { Text("Discard", color = Color.White.copy(alpha = 0.7f)) }
                    }
                }
            }
        }
    }
}

/** In-context API-key entry for translation (Groq-compatible). Saves via [GatewayClient.patchSettings]; the full page lives in Settings → AI Assistant. */
@Composable
private fun GroqKeyDialog(ctx: Context, onClose: () -> Unit) {
    val scope = rememberCoroutineScope()
    var url by remember { mutableStateOf(Env.GROQ_CHAT_URL) }
    var key by remember { mutableStateOf("") }
    var model by remember { mutableStateOf("openai/gpt-oss-20b") }
    var showKey by remember { mutableStateOf(false) }
    var saving by remember { mutableStateOf(false) }
    var err by remember { mutableStateOf<String?>(null) }
    Dialog(onDismissRequest = onClose) {
        Surface(shape = uiShapeFor(18), color = Color(0xFF161616)) {
            Column(Modifier.padding(18.dp).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("API settings", color = Color.White, style = MaterialTheme.typography.titleMedium)
                Text("Translation uses your own AI key (also saved to Settings → AI Assistant → AI Lyrics, where you can add backup APIs for automatic failover). It is stored on this device and sent only to your API URL.",
                    color = Color.White.copy(alpha = 0.6f), style = MaterialTheme.typography.bodySmall)
                OutlinedTextField(url, { url = it }, label = { Text("API URL", color = Color.White.copy(alpha = 0.6f)) }, singleLine = true,
                    colors = OutlinedTextFieldDefaults.colors(focusedTextColor = Color.White, unfocusedTextColor = Color.White, cursorColor = Color.White,
                        focusedBorderColor = Color.White.copy(alpha = 0.4f), unfocusedBorderColor = Color.White.copy(alpha = 0.2f),
                        focusedLabelColor = Color.White.copy(alpha = 0.7f), unfocusedLabelColor = Color.White.copy(alpha = 0.5f)),
                    modifier = Modifier.fillMaxWidth())
                OutlinedTextField(key, { key = it }, label = { Text("API key", color = Color.White.copy(alpha = 0.6f)) }, singleLine = true,
                    visualTransformation = if (showKey) VisualTransformation.None else PasswordVisualTransformation(),
                    trailingIcon = { TextButton(onClick = { showKey = !showKey }) { Text(if (showKey) "Hide" else "Show", color = IOS_BLUE) } },
                    colors = OutlinedTextFieldDefaults.colors(focusedTextColor = Color.White, unfocusedTextColor = Color.White, cursorColor = Color.White,
                        focusedBorderColor = Color.White.copy(alpha = 0.4f), unfocusedBorderColor = Color.White.copy(alpha = 0.2f),
                        focusedLabelColor = Color.White.copy(alpha = 0.7f), unfocusedLabelColor = Color.White.copy(alpha = 0.5f)),
                    modifier = Modifier.fillMaxWidth())
                OutlinedTextField(model, { model = it }, label = { Text("Model", color = Color.White.copy(alpha = 0.6f)) }, singleLine = true,
                    colors = OutlinedTextFieldDefaults.colors(focusedTextColor = Color.White, unfocusedTextColor = Color.White, cursorColor = Color.White,
                        focusedBorderColor = Color.White.copy(alpha = 0.4f), unfocusedBorderColor = Color.White.copy(alpha = 0.2f),
                        focusedLabelColor = Color.White.copy(alpha = 0.7f), unfocusedLabelColor = Color.White.copy(alpha = 0.5f)),
                    modifier = Modifier.fillMaxWidth())
                if (err != null) Text(err!!, color = Color(0xFFFF8A80), style = MaterialTheme.typography.bodySmall)
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End, verticalAlignment = Alignment.CenterVertically) {
                    TextButton(onClick = onClose) { Text("Cancel", color = Color.White.copy(alpha = 0.7f)) }
                    Spacer(Modifier.size(8.dp))
                    Button(onClick = {
                        if (key.isBlank()) { err = "Paste your API key first."; return@Button }
                        err = null; saving = true
                        scope.launch {
                            val ok = runCatching {
                                // Keep the main AI-reply keys as before, AND upsert this key as the
                                // first "Groq" entry in the AI Lyrics failover list.
                                val cur = runCatching { GatewayClient.getSettings() }.getOrNull()
                                val list = (cur?.aiLyricsApis ?: emptyList()).toMutableList()
                                val entry = GatewayClient.LyricApi("Groq", url.trim(), key.trim(), model.trim())
                                val idx = list.indexOfFirst { it.name.equals("Groq", ignoreCase = true) }
                                if (idx >= 0) list[idx] = entry else list.add(0, entry)
                                val arr = org.json.JSONArray()
                                list.forEach { arr.put(lyricApiJson(it)) }
                                GatewayClient.patchSettings(JSONObject().put("aiApiUrl", url.trim()).put("aiApiKey", key.trim()).put("aiModel", model.trim()).put("aiLyricsApis", arr))
                            }.isSuccess
                            saving = false
                            if (ok) {
                                // v168: this dialog writes a REAL aiApiKey to the
                                // gateway — mirror it into the app-side encrypted
                                // copy (AiKeyStore) for direct AI calls.
                                AiKeyStore.save(ctx, key.trim())
                                Toast.makeText(ctx, "API settings saved", Toast.LENGTH_SHORT).show(); onClose()
                            }
                            else err = "Could not reach the gateway — is AyX connected?"
                        }
                    }, enabled = !saving) { Text(if (saving) "Saving…" else "Save") }
                }
            }
        }
    }
}

/** Manual lyrics entry (used when the provider has no lyrics for a song). */
@Composable
private fun ManualLyricsDialog(onDone: (List<String>) -> Unit, onCancel: () -> Unit) {
    var text by remember { mutableStateOf("") }
    Dialog(onDismissRequest = onCancel) {
        Surface(shape = uiShapeFor(18), color = Color(0xFF161616)) {
            Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("Enter lyrics manually", color = Color.White, style = MaterialTheme.typography.titleMedium)
                Text("One line per row — they will be used for this status exactly as typed.",
                    color = Color.White.copy(alpha = 0.6f), style = MaterialTheme.typography.bodySmall)
                OutlinedTextField(text, { text = it }, placeholder = { Text("Type or paste lyrics…", color = Color.White.copy(alpha = 0.45f)) },
                    minLines = 6, maxLines = 12,
                    colors = OutlinedTextFieldDefaults.colors(focusedTextColor = Color.White, unfocusedTextColor = Color.White, cursorColor = Color.White,
                        focusedBorderColor = Color.White.copy(alpha = 0.4f), unfocusedBorderColor = Color.White.copy(alpha = 0.2f)),
                    modifier = Modifier.fillMaxWidth())
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                    TextButton(onClick = onCancel) { Text("Cancel", color = Color.White.copy(alpha = 0.7f)) }
                    Spacer(Modifier.size(8.dp))
                    Button(onClick = {
                        val lines = text.lines().map { it.trim() }.filter { it.isNotEmpty() }
                        if (lines.isNotEmpty()) onDone(lines)
                    }, enabled = text.isNotBlank()) { Text("Use these lyrics") }
                }
            }
        }
    }
}

@Composable
private fun FullScreenContactPicker(
    title: String,
    subtitle: String,
    infoBanner: String? = null,
    contacts: List<DeviceContact>,
    dpCache: MutableMap<String, ImageBitmap?>,
    initialSelected: Set<String>,
    accentColor: Color,
    onBack: () -> Unit,
    onDone: (Set<String>) -> Unit,
) {
    var sel by remember { mutableStateOf(initialSelected) }
    var searchOpen by remember { mutableStateOf(false) }
    var q by remember { mutableStateOf("") }

    // Recent chats (people you talked with) FIRST, then remaining saved contacts
    val allEntries = remember(contacts, StatusDraftExtras.recentChats) {
        val seen = HashSet<String>()
        val list = ArrayList<Triple<String, String, Boolean>>() // jid, name, isRecent
        val recentByDigits = HashMap<String, String>()
        for ((rj, rname) in StatusDraftExtras.recentChats) {
            val dig = rj.substringBefore("@")
            if (dig.length >= 7) {
                recentByDigits[dig] = rj
                if (dig.length > 10) recentByDigits[dig.takeLast(10)] = rj
            }
            if (seen.add(rj)) list.add(Triple(rj, rname, true))
        }
        for (c in contacts) {
            val rawD = c.number.filter { it.isDigit() }.trimStart('0')
            if (rawD.length < 7) continue
            val matched = recentByDigits[rawD] ?: recentByDigits[rawD.takeLast(10)]
            val jid = matched ?: (if (rawD.length == 10) "91$rawD@s.whatsapp.net" else "$rawD@s.whatsapp.net")
            if (seen.add(jid)) list.add(Triple(jid, c.name, false))
        }
        list
    }
    val filtered = remember(allEntries, q) {
        if (q.isBlank()) allEntries else allEntries.filter {
            it.second.contains(q, true) || it.first.substringBefore("@").contains(q)
        }
    }
    val recentFiltered = remember(filtered) { filtered.filter { it.third } }
    val otherFiltered = remember(filtered) { filtered.filter { !it.third } }

    BackHandler { onBack() }
    Box(
        Modifier.fillMaxSize().zIndex(120f).background(MaterialTheme.colorScheme.background)
            .windowInsetsPadding(WindowInsets.statusBars.union(WindowInsets.navigationBars))
            .pointerInput(Unit) { detectTapGestures { } }
    ) {
        Column(Modifier.fillMaxSize()) {
            // Home-style top bar with search + select-all
            Row(
                Modifier.fillMaxWidth().padding(horizontal = 6.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                IconButton(onClick = onBack) {
                    AyxIcon(Icons.AutoMirrored.Filled.ArrowBack, "back")
                }
                if (searchOpen) {
                    OutlinedTextField(
                        q,
                        { q = it },
                        placeholder = { Text("Search chats & contacts") },
                        singleLine = true,
                        shape = RoundedCornerShape(24.dp),
                        modifier = Modifier.weight(1f),
                    )
                    IconButton(onClick = { searchOpen = false; q = "" }) {
                        AyxIcon(Icons.Filled.Close, "close search")
                    }
                } else {
                    Column(Modifier.weight(1f).padding(start = 4.dp)) {
                        Text(title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Text(
                            if (sel.isEmpty()) subtitle else "${sel.size} selected",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    IconButton(onClick = { searchOpen = true }) {
                        AyxIcon(Icons.Filled.Search, "search")
                    }
                    IconButton(onClick = {
                        val allJids = filtered.map { it.first }.toSet()
                        sel = if (allJids.isNotEmpty() && allJids.all { it in sel }) sel - allJids else sel + allJids
                    }) {
                        AyxIcon(Icons.Filled.Checklist, "select all")
                    }
                }
            }
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.25f))
            if (infoBanner != null) {
                Text(
                    infoBanner,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 10.dp),
                )
            }
            LazyColumn(Modifier.weight(1f).fillMaxWidth(), contentPadding = PaddingValues(bottom = 88.dp)) {
                if (recentFiltered.isNotEmpty()) {
                    item {
                        Text(
                            "Recent chats",
                            style = MaterialTheme.typography.labelMedium,
                            color = accentColor,
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                        )
                    }
                    itemsIndexed(recentFiltered) { _, (jid, name, _) ->
                        val isSel = jid in sel
                        Row(
                            Modifier.fillMaxWidth()
                                .clickable { sel = if (isSel) sel - jid else sel + jid }
                                .padding(horizontal = 16.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Avatar(jid, name, dpCache, 44.dp)
                            Spacer(Modifier.width(14.dp))
                            Column(Modifier.weight(1f)) {
                                Text(name, style = MaterialTheme.typography.bodyLarge, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                Text(jid.substringBefore("@"), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            Box(
                                Modifier.size(24.dp).clip(CircleShape)
                                    .background(if (isSel) accentColor else Color.Transparent)
                                    .border(1.5.dp, if (isSel) accentColor else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.55f), CircleShape),
                                contentAlignment = Alignment.Center,
                            ) {
                                if (isSel) AyxIcon(Icons.Filled.Check, null, tint = Color.White, modifier = Modifier.size(15.dp))
                            }
                        }
                    }
                }
                if (otherFiltered.isNotEmpty()) {
                    item {
                        Text(
                            "Saved contacts",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                        )
                    }
                    itemsIndexed(otherFiltered) { _, (jid, name, _) ->
                        val isSel = jid in sel
                        Row(
                            Modifier.fillMaxWidth()
                                .clickable { sel = if (isSel) sel - jid else sel + jid }
                                .padding(horizontal = 16.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Avatar(jid, name, dpCache, 44.dp)
                            Spacer(Modifier.width(14.dp))
                            Column(Modifier.weight(1f)) {
                                Text(name, style = MaterialTheme.typography.bodyLarge, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                Text(jid.substringBefore("@"), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            Box(
                                Modifier.size(24.dp).clip(CircleShape)
                                    .background(if (isSel) accentColor else Color.Transparent)
                                    .border(1.5.dp, if (isSel) accentColor else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.55f), CircleShape),
                                contentAlignment = Alignment.Center,
                            ) {
                                if (isSel) AyxIcon(Icons.Filled.Check, null, tint = Color.White, modifier = Modifier.size(15.dp))
                            }
                        }
                    }
                }
            }
        }
        FloatingActionButton(
            onClick = { onDone(sel) },
            containerColor = accentColor,
            contentColor = Color.White,
            shape = RoundedCornerShape(16.dp),
            modifier = Modifier.align(Alignment.BottomEnd).padding(18.dp),
        ) {
            AyxIcon(Icons.Filled.Check, "done")
        }
    }
}

@Composable
private fun AudienceSheet(contacts: List<DeviceContact>, dpCache: MutableMap<String, ImageBitmap?>, audienceIn: String, selectedIn: Set<String>, onDone: (String, Set<String>) -> Unit) {
    var aud by remember { mutableStateOf(audienceIn) }
    var sel by remember { mutableStateOf(selectedIn) }
    var fullPickerMode by remember { mutableStateOf<String?>(null) }

    if (fullPickerMode != null) {
        val mode = fullPickerMode!!
        val pickerTitle = if (mode == "except") "Hide status from…" else "Only share with…"
        val pickerAccent = if (mode == "except") AYX_RED else AYX_GREEN
        FullScreenContactPicker(
            title = pickerTitle,
            subtitle = if (mode == "except") "0 contacts excluded" else "0 contacts",
            contacts = contacts,
            dpCache = dpCache,
            initialSelected = sel,
            accentColor = pickerAccent,
            onBack = { fullPickerMode = null },
            onDone = { picked ->
                aud = mode
                sel = picked
                fullPickerMode = null
                onDone(mode, picked)
            },
        )
        return
    }

    Dialog(onDismissRequest = { onDone(aud, sel) }) {
        StyledSurface(shape = uiShapeFor(22), color = dialogBg()) {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text("Choose audience", fontWeight = FontWeight.Bold, style = MaterialTheme.typography.titleMedium, modifier = Modifier.padding(bottom = 4.dp))
                AudRadio("My contacts", aud == "all") { aud = "all"; onDone("all", emptySet()) }
                Row(
                    Modifier.fillMaxWidth().clickable { fullPickerMode = "except" }.padding(vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    RadioButton(selected = aud == "except", onClick = { fullPickerMode = "except" })
                    Spacer(Modifier.width(6.dp))
                    Column(Modifier.weight(1f)) {
                        Text("My contacts except…")
                        Text(if (aud == "except" && sel.isNotEmpty()) "${sel.size} excluded · Edit >" else "Select people >", style = MaterialTheme.typography.bodySmall, color = AYX_GREEN)
                    }
                }
                Row(
                    Modifier.fillMaxWidth().clickable { fullPickerMode = "only" }.padding(vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    RadioButton(selected = aud == "only", onClick = { fullPickerMode = "only" })
                    Spacer(Modifier.width(6.dp))
                    Column(Modifier.weight(1f)) {
                        Text("Only share with…")
                        Text(if (aud == "only" && sel.isNotEmpty()) "${sel.size} included · Edit >" else "Select people >", style = MaterialTheme.typography.bodySmall, color = AYX_GREEN)
                    }
                }
                Button(onClick = { onDone(aud, sel) }, modifier = Modifier.fillMaxWidth().padding(top = 8.dp)) { Text("Done") }
            }
        }
    }
}

@Composable
private fun AudRadio(label: String, selected: Boolean, onClick: () -> Unit) {
    Row(Modifier.fillMaxWidth().clickable(onClick = onClick).padding(vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
        RadioButton(selected = selected, onClick = onClick)
        Spacer(Modifier.width(6.dp))
        Text(label)
    }
}


/**
 * Pinch-zoom state for the full-screen media viewers (v144: chat image
 * viewer, profile photo viewer, status viewer). One instance per viewed
 * item — created via remember(...) keyed on the item, so switching
 * photos/statuses always starts unzoomed.
 *
 * [touchedAt] is the last transform-gesture activity (pinch or pan): the
 * status viewer's tap zones consult it (plus [zoomed]) so the tap that
 * ends a pinch never also navigates to the next/previous status.
 */
private class ViewerZoom {
    var scale by mutableStateOf(1f)
    var offset by mutableStateOf(Offset.Zero)
    var touchedAt by mutableStateOf(0L)
    val zoomed: Boolean get() = scale > 1.01f
    fun reset() { scale = 1f; offset = Offset.Zero }
    /** Status tap zones: swallow the tap while zoomed, or when it is the
     *  release of a pinch/pan that just happened. */
    fun blocksNav(): Boolean = zoomed || System.currentTimeMillis() - touchedAt < 400L
}

/**
 * Pinch-to-zoom + pan (plus an optional double-tap zoom toggle) for one
 * media element, rendered through a graphicsLayer. The zoom is anchored
 * on the pinch centroid — the content point under the fingers stays
 * put — and the pan is clamped so the media can't be dragged off into
 * the void. Plain single taps are left alone entirely: closing a viewer
 * is Back-only (v144, user request).
 */
private fun Modifier.viewerGestures(zoom: ViewerZoom, doubleTap: Boolean): Modifier {
    var m = this.pointerInput(zoom) {
        detectTransformGestures { centroid, pan, gestureZoom, _ ->
            val old = zoom.scale
            val new = (old * gestureZoom).coerceIn(1f, 5f)
            zoom.touchedAt = System.currentTimeMillis()
            if (new <= 1f) {
                zoom.scale = 1f
                zoom.offset = Offset.Zero
            } else {
                // screen(p) = centre + offset + scale*(p - centre); keep
                // the content point under the pinch centroid fixed.
                val cx = size.width / 2f
                val cy = size.height / 2f
                val ratio = new / old
                val maxX = size.width * (new - 1f) / 2f
                val maxY = size.height * (new - 1f) / 2f
                zoom.scale = new
                zoom.offset = Offset(
                    ((centroid.x - cx) * (1f - ratio) + zoom.offset.x * ratio + pan.x).coerceIn(-maxX, maxX),
                    ((centroid.y - cy) * (1f - ratio) + zoom.offset.y * ratio + pan.y).coerceIn(-maxY, maxY),
                )
            }
        }
    }
    if (doubleTap) {
        m = m.pointerInput(zoom) {
            detectTapGestures(onDoubleTap = { tap ->
                zoom.touchedAt = System.currentTimeMillis()
                if (zoom.zoomed) {
                    zoom.reset()
                } else {
                    zoom.scale = 2.5f
                    // bring the double-tapped point to the centre
                    val maxX = size.width * (zoom.scale - 1f) / 2f
                    val maxY = size.height * (zoom.scale - 1f) / 2f
                    zoom.offset = Offset(
                        ((size.width / 2f - tap.x) * zoom.scale).coerceIn(-maxX, maxX),
                        ((size.height / 2f - tap.y) * zoom.scale).coerceIn(-maxY, maxY),
                    )
                }
            })
        }
    }
    return m.graphicsLayer {
        scaleX = zoom.scale
        scaleY = zoom.scale
        translationX = zoom.offset.x
        translationY = zoom.offset.y
    }
}

/**
 * v202: pinch-zoom + pan for ONE page of the swipeable media viewer.
 * Same zoom math as [viewerGestures], but gesture CONSUMPTION is conditional:
 * a single-finger drag is consumed (pans the image) ONLY while zoomed in;
 * at minimum zoom it is left unconsumed so the HorizontalPager wins the
 * drag and swipes to the next/previous media. Pinch (2+ fingers) is always
 * consumed, so pinch-to-zoom works from minimum zoom too. This is what
 * makes "swipe = next photo" and "drag = pan" coexist like WhatsApp.
 */
private fun Modifier.pagedViewerGestures(zoom: ViewerZoom): Modifier {
    var m = this.pointerInput(zoom) {
        detectTapGestures(onDoubleTap = { tap ->
            zoom.touchedAt = System.currentTimeMillis()
            if (zoom.zoomed) {
                zoom.reset()
            } else {
                zoom.scale = 2.5f
                val maxX = size.width * (zoom.scale - 1f) / 2f
                val maxY = size.height * (zoom.scale - 1f) / 2f
                zoom.offset = Offset(
                    ((size.width / 2f - tap.x) * zoom.scale).coerceIn(-maxX, maxX),
                    ((size.height / 2f - tap.y) * zoom.scale).coerceIn(-maxY, maxY),
                )
            }
        })
    }
    m = m.pointerInput(zoom) {
        awaitEachGesture {
            awaitFirstDown(requireUnconsumed = false)
            var pastTouchSlop = false
            var slopPan = Offset.Zero
            var slopZoom = 1f
            val touchSlop = viewConfiguration.touchSlop
            do {
                val event = awaitPointerEvent()
                if (event.changes.any { it.isConsumed }) break
                val pressed = event.changes.filter { it.pressed }
                if (pressed.size >= 2) {
                    val zoomChange = event.calculateZoom()
                    val panChange = event.calculatePan()
                    if (!pastTouchSlop) {
                        slopZoom *= zoomChange
                        slopPan += panChange
                        if (slopPan.getDistance() > touchSlop || kotlin.math.abs(slopZoom - 1f) > 0.02f) pastTouchSlop = true
                    }
                    if (pastTouchSlop) {
                        event.changes.forEach { it.consume() }
                        zoom.touchedAt = System.currentTimeMillis()
                        applyPagedZoom(zoom, event.calculateCentroid(useCurrent = false), panChange, zoomChange, size)
                    }
                } else if (pressed.size == 1) {
                    val c = pressed[0]
                    val drag = c.position - c.previousPosition
                    if (!pastTouchSlop) {
                        slopPan += drag
                        if (slopPan.getDistance() > touchSlop) pastTouchSlop = true
                    }
                    if (pastTouchSlop && zoom.zoomed) {
                        c.consume()
                        zoom.touchedAt = System.currentTimeMillis()
                        val sc = zoom.scale
                        val maxX = size.width * (sc - 1f) / 2f
                        val maxY = size.height * (sc - 1f) / 2f
                        zoom.offset = Offset(
                            (zoom.offset.x + drag.x).coerceIn(-maxX, maxX),
                            (zoom.offset.y + drag.y).coerceIn(-maxY, maxY),
                        )
                    }
                    // NOT zoomed: the drag is deliberately left unconsumed so
                    // the pager's scrollable wins it and swipes pages.
                }
            } while (event.changes.any { it.pressed })
        }
    }
    return m.graphicsLayer {
        scaleX = zoom.scale
        scaleY = zoom.scale
        translationX = zoom.offset.x
        translationY = zoom.offset.y
    }
}

/** Pinch math shared with [viewerGestures]: zoom anchored on the pinch centroid, pan clamped. */
private fun applyPagedZoom(zoom: ViewerZoom, centroid: Offset, pan: Offset, gestureZoom: Float, size: IntSize) {
    val old = zoom.scale
    val new = (old * gestureZoom).coerceIn(1f, 5f)
    if (new <= 1f) {
        zoom.scale = 1f
        zoom.offset = Offset.Zero
    } else {
        val cx = size.width / 2f
        val cy = size.height / 2f
        val ratio = new / old
        val maxX = size.width * (new - 1f) / 2f
        val maxY = size.height * (new - 1f) / 2f
        zoom.scale = new
        zoom.offset = Offset(
            ((centroid.x - cx) * (1f - ratio) + zoom.offset.x * ratio + pan.x).coerceIn(-maxX, maxX),
            ((centroid.y - cy) * (1f - ratio) + zoom.offset.y * ratio + pan.y).coerceIn(-maxY, maxY),
        )
    }
}

/**
 * v202: the swipeable chat media viewer. One HorizontalPager over the chat's
 * photo+video messages (oldest first); the top bar (title/caption/download/
 * share/forward) always binds to the CURRENT page's message. No wrap-around:
 * the pager clamps at both ends. Back closes the whole viewer.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun MediaPagerViewer(
    mediaList: List<GatewayClient.Msg>,
    startIndex: Int,
    title: String,
    onClose: () -> Unit,
    onDownload: (GatewayClient.Msg) -> Unit,
    onShare: (GatewayClient.Msg) -> Unit,
    onForward: (GatewayClient.Msg) -> Unit,
) {
    val pager = rememberPagerState(
        initialPage = startIndex.coerceIn(0, (mediaList.size - 1).coerceAtLeast(0))
    ) { mediaList.size }
    // Full-res bitmaps, loaded per page on demand (thumb shows meanwhile).
    // Capped: a long swipe session must not pile up bitmaps.
    val imgCache = remember { mutableStateMapOf<String, ImageBitmap?>() }
    val curMsg = mediaList.getOrNull(pager.currentPage)
    Box(Modifier.fullscreenOverlay()) {
        HorizontalPager(state = pager, beyondViewportPageCount = 1, modifier = Modifier.fillMaxSize()) { pg ->
            val msg = mediaList[pg]
            if (msg.mediaType == "video") {
                PagerVideoPage(msg = msg, isCurrent = pg == pager.currentPage)
            } else {
                PagerImagePage(msg = msg, imgCache = imgCache)
            }
        }
        ViewerTopBar(
            title = title,
            caption = curMsg?.text ?: "",
            onBack = onClose,
            onDownload = { curMsg?.let(onDownload) },
            onShare = { curMsg?.let(onShare) },
            onForward = { curMsg?.let(onForward) },
            modifier = Modifier.align(Alignment.TopCenter),
        )
    }
}

/** One image page: thumb (or spinner) immediately, full-res swapped in when loaded. */
@Composable
private fun PagerImagePage(msg: GatewayClient.Msg, imgCache: MutableMap<String, ImageBitmap?>) {
    val key = msg.id ?: "${msg.chat}:${msg.ts}:${msg.mediaName}"
    val zoom = remember(key) { ViewerZoom() }
    val thumb = remember(key) { decodeThumb(msg.thumb) }
    val full = imgCache[key]
    LaunchedEffect(key) {
        if (!imgCache.containsKey(key) && msg.mediaName != null) {
            val bytes = GatewayClient.mediaBytes(msg.mediaName)
            val bmp = bytes?.let { runCatching { BitmapFactory.decodeByteArray(it, 0, it.size)?.asImageBitmap() }.getOrNull() }
            imgCache[key] = bmp ?: thumb
            while (imgCache.size > 12) {
                val eldest = imgCache.keys.firstOrNull() ?: break
                if (eldest == key) break
                imgCache.remove(eldest)
            }
        }
    }
    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        val show = full ?: thumb
        if (show != null) {
            Image(show, "image", Modifier.fillMaxSize().pagedViewerGestures(zoom), contentScale = ContentScale.Fit)
        } else if (msg.mediaName == null) {
            Text("turn on Save media to view full image", color = Color.White.copy(alpha = 0.7f))
        } else {
            CircularProgressIndicator(color = Color.White)
        }
    }
}

/**
 * One video page: its own ExoPlayer, released when the page leaves the
 * composition. Playback follows the pager — the newly current page plays,
 * a page that stopped being current pauses. (ExoVideoPlayer only reads
 * autoPlay at load time, so the play/pause is driven here via onPlayer.)
 */
@Composable
private fun PagerVideoPage(msg: GatewayClient.Msg, isCurrent: Boolean) {
    val lifecycleOwner = LocalLifecycleOwner.current
    val url = remember(msg.id, msg.mediaName) { msg.mediaName?.let { GatewayClient.mediaUrl(it) } }
    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        if (url != null) {
            var player by remember { mutableStateOf<ExoPlayer?>(null) }
            ExoVideoPlayer(
                uri = Uri.parse(url),
                headers = buildMap { GatewayAuth.token()?.let { put("X-Api-Token", it) } },
                modifier = Modifier.fillMaxWidth(),
                autoPlay = isCurrent,
                showController = true,
                onPlayer = { player = it },
            )
            LaunchedEffect(isCurrent, player) {
                val p = player ?: return@LaunchedEffect
                if (isCurrent) {
                    if (lifecycleOwner.lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED)) runCatching { p.play() }
                } else {
                    runCatching { p.pause() }
                }
            }
        } else {
            Text("turn on Save media to play video", color = Color.White.copy(alpha = 0.7f))
        }
    }
}

@Composable
/**
 * One status progress segment drawn as a SQUIGGLY (wavy) track, after
 * the music-player style the user picked: a faint sine wave for the
 * unwatched part, the same wave in bright white up to the progress
 * point. While the segment is in its loading state, a bright chunk of
 * wave sweeps across instead (the previous shimmer's timing).
 * v146 polish (user: the styles "didn't look good"): the playhead tick
 * at the progress point is GONE — the bright wave simply ends there —
 * and the wave phase runs on a continuous frame-rate clock instead of
 * being derived from [frac] (the frac-derived phase advanced in the
 * viewer's 40/80 ms steps and visibly juddered). The fill edge is
 * animated between progress updates for the same reason, the stroke
 * is one consistent width for track and fill, and the sine is sampled
 * twice as densely so the curve is smooth, not polygonal.
 */
private fun SquigglyProgress(frac: Float, loading: Boolean, modifier: Modifier = Modifier) {
    var sweep = -1f
    if (loading) {
        val s by rememberInfiniteTransition(label = "squigsweep").animateFloat(
            initialValue = -0.45f, targetValue = 1.1f,
            animationSpec = infiniteRepeatable(tween(1100, easing = LinearEasing), RepeatMode.Restart),
            label = "squigsweep"
        )
        sweep = s
    }
    val phase by rememberInfiniteTransition(label = "squigphase").animateFloat(
        initialValue = 0f, targetValue = 6.28318f,
        animationSpec = infiniteRepeatable(tween(2600, easing = LinearEasing), RepeatMode.Restart),
        label = "squigphase"
    )
    val animFrac by animateFloatAsState(frac.coerceIn(0f, 1f), animationSpec = tween(140, easing = LinearEasing), label = "squigfrac")
    val wave = remember { Path() }
    Canvas(modifier) {
        val w = size.width
        val midY = size.height / 2f
        val amp = size.height * 0.24f
        val waveLen = 13.dp.toPx().coerceAtLeast(1f)
        val trackW = 2.dp.toPx()
        fun buildWave(x0: Float, x1: Float) {
            wave.rewind()
            var x = x0
            wave.moveTo(x, midY + amp * kotlin.math.sin((x / waveLen) * 6.28318f + phase))
            while (x < x1) {
                x = minOf(x + waveLen / 12f, x1)
                wave.lineTo(x, midY + amp * kotlin.math.sin((x / waveLen) * 6.28318f + phase))
            }
        }
        // faint full track
        buildWave(0f, w)
        drawPath(wave, Color.White.copy(alpha = 0.35f), style = Stroke(width = trackW, cap = StrokeCap.Round))
        if (loading) {
            val x0 = (sweep * w).coerceIn(0f, w)
            val x1 = ((sweep + 0.45f) * w).coerceIn(0f, w)
            if (x1 > x0) {
                buildWave(x0, x1)
                drawPath(wave, Color.White, style = Stroke(width = trackW, cap = StrokeCap.Round))
            }
        } else if (animFrac > 0f) {
            val fx = (animFrac * w).coerceIn(0f, w)
            buildWave(0f, fx)
            drawPath(wave, Color.White, style = Stroke(width = trackW, cap = StrokeCap.Round))
        }
    }
}

@Composable
/**
 * "Wavy" status progress segment (Settings → Appearance → Status style):
 * the same contract as SquigglyProgress — faint full track, bright wave
 * up to the progress point, a sweeping bright chunk while loading — but
 * drawn as one long, gentle sine wave instead of the squiggly's tight
 * music-player wave. Same v146 polish: no playhead tick, continuous
 * clock-driven phase, animated fill edge, one consistent stroke width,
 * denser sine sampling.
 */
private fun WavyProgress(frac: Float, loading: Boolean, modifier: Modifier = Modifier) {
    var sweep = -1f
    if (loading) {
        val s by rememberInfiniteTransition(label = "wavysweep").animateFloat(
            initialValue = -0.45f, targetValue = 1.1f,
            animationSpec = infiniteRepeatable(tween(1100, easing = LinearEasing), RepeatMode.Restart),
            label = "wavysweep"
        )
        sweep = s
    }
    val phase by rememberInfiniteTransition(label = "wavyphase").animateFloat(
        initialValue = 0f, targetValue = 6.28318f,
        animationSpec = infiniteRepeatable(tween(3400, easing = LinearEasing), RepeatMode.Restart),
        label = "wavyphase"
    )
    val animFrac by animateFloatAsState(frac.coerceIn(0f, 1f), animationSpec = tween(140, easing = LinearEasing), label = "wavyfrac")
    val wave = remember { Path() }
    Canvas(modifier) {
        val w = size.width
        val midY = size.height / 2f
        val amp = size.height * 0.30f
        val waveLen = 34.dp.toPx().coerceAtLeast(1f)
        val trackW = 2.dp.toPx()
        fun buildWave(x0: Float, x1: Float) {
            wave.rewind()
            var x = x0
            wave.moveTo(x, midY + amp * kotlin.math.sin((x / waveLen) * 6.28318f + phase))
            while (x < x1) {
                x = minOf(x + waveLen / 24f, x1)
                wave.lineTo(x, midY + amp * kotlin.math.sin((x / waveLen) * 6.28318f + phase))
            }
        }
        // faint full track
        buildWave(0f, w)
        drawPath(wave, Color.White.copy(alpha = 0.35f), style = Stroke(width = trackW, cap = StrokeCap.Round))
        if (loading) {
            val x0 = (sweep * w).coerceIn(0f, w)
            val x1 = ((sweep + 0.45f) * w).coerceIn(0f, w)
            if (x1 > x0) {
                buildWave(x0, x1)
                drawPath(wave, Color.White, style = Stroke(width = trackW, cap = StrokeCap.Round))
            }
        } else if (animFrac > 0f) {
            val fx = (animFrac * w).coerceIn(0f, w)
            buildWave(0f, fx)
            drawPath(wave, Color.White, style = Stroke(width = trackW, cap = StrokeCap.Round))
        }
    }
}

@Composable
/**
 * "Default" status progress segment: the classic straight segmented
 * bar — a faint rounded track with a bright fill up to the progress
 * point. While loading, a bright chunk sweeps across (same timing as
 * the wave styles) instead of a fill.
 */
private fun DefaultProgress(frac: Float, loading: Boolean, modifier: Modifier = Modifier) {
    var sweep = -1f
    if (loading) {
        val s by rememberInfiniteTransition(label = "defsweep").animateFloat(
            initialValue = -0.45f, targetValue = 1.1f,
            animationSpec = infiniteRepeatable(tween(1100, easing = LinearEasing), RepeatMode.Restart),
            label = "defsweep"
        )
        sweep = s
    }
    Canvas(modifier) {
        val w = size.width
        val barH = 3.dp.toPx()
        val y = (size.height - barH) / 2f
        val corner = CornerRadius(barH / 2f, barH / 2f)
        // faint full track
        drawRoundRect(Color.White.copy(alpha = 0.35f), topLeft = Offset(0f, y), size = Size(w, barH), cornerRadius = corner)
        if (loading) {
            val x0 = (sweep * w).coerceIn(0f, w)
            val x1 = ((sweep + 0.45f) * w).coerceIn(0f, w)
            if (x1 > x0) drawRoundRect(Color.White, topLeft = Offset(x0, y), size = Size(x1 - x0, barH), cornerRadius = corner)
        } else if (frac > 0f) {
            val fx = (frac * w).coerceIn(0f, w)
            drawRoundRect(Color.White, topLeft = Offset(0f, y), size = Size(fx, barH), cornerRadius = corner)
        }
    }
}

private val STATUS_URL_RE = Regex(
    """https?://[^\s]+|www\.[^\s]+|(?<![@/\w.])(?:[a-z0-9-]+\.)+(?:in|com|org|net|edu|gov|io|app|dev|co|me|xyz|info|biz|tv|cc|gg|ly|be|gl|to|sh|ai|cloud|tech|site|online|store|live|link|pro|top|us|uk)(?::\d{2,5})?(?:/[^\s]*)?""",
    RegexOption.IGNORE_CASE,
)

/** Status text with URLs annotated (href stored in the "URL" annotation,
 * trailing sentence punctuation excluded from the link itself). */
private fun buildStatusLinks(raw: String): AnnotatedString = buildAnnotatedString {
    var last = 0
    for (m in STATUS_URL_RE.findAll(raw)) {
        append(raw.substring(last, m.range.first))
        val full = m.value
        val href = full.trimEnd('.', ',', '!', '?', ')', ']', '"', '\'', ';')
        val tail = full.substring(href.length)
        if (href.isNotEmpty()) {
            pushStringAnnotation("URL", normalizeWebUrl(href))
            withStyle(SpanStyle(color = Color(0xFF6EC1FF), textDecoration = TextDecoration.Underline)) { append(href) }
            pop()
        }
        append(tail)
        last = m.range.last + 1
    }
    append(raw.substring(last))
}

@Composable
private fun AyxUpdatesDialog(
    ctx: Context,
    annVersion: Int,
    msgVersion: Int,
    initialTab: Int,
    onTabChange: (Int) -> Unit,
    onPhoneClick: (String) -> Unit,
    onNotify: (String) -> Unit,
    onClose: () -> Unit,
) {
    val annList = remember(annVersion) { AyxSync.cachedAnnouncements(ctx) }
    val msgList = remember(msgVersion) { AyxSync.cachedMessages(ctx) }
    val scope = rememberCoroutineScope()
    var tab by remember(initialTab) { mutableStateOf(initialTab) }
    var draft by remember { mutableStateOf("") }
    var attachedUri by remember { mutableStateOf<Uri?>(null) }
    var sending by remember { mutableStateOf(false) }
    var loadingMsgs by remember { mutableStateOf(false) }

    val mediaPicker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri: Uri? ->
        if (uri != null) attachedUri = uri
    }

    LaunchedEffect(Unit) {
        loadingMsgs = true
        withContext(Dispatchers.IO) {
            AyxSync.syncNow(ctx)
            AyxSync.refreshMessages(ctx)
        }
        loadingMsgs = false
    }

    val totalReplies = remember(msgList) { msgList.sumOf { it.replies.size } }

    Dialog(
        onDismissRequest = onClose,
        properties = androidx.compose.ui.window.DialogProperties(usePlatformDefaultWidth = false),
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 24.dp)
                .heightIn(min = 280.dp, max = 640.dp),
            shape = uiShapeFor(24),
            color = dialogBg(),
            border = androidx.compose.foundation.BorderStroke(1.dp, MaterialTheme.colorScheme.onSurface.copy(alpha = 0.08f)),
            tonalElevation = 8.dp,
            shadowElevation = 16.dp,
        ) {
            Column(Modifier.fillMaxWidth()) {
                // Header
                Row(
                    Modifier
                        .fillMaxWidth()
                        .background(AYX_GREEN.copy(alpha = 0.12f))
                        .padding(horizontal = 18.dp, vertical = 14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    val dpCache = remember { mutableStateMapOf<String, ImageBitmap?>() }
                    Avatar(AyxSync.AYX_ADMIN_SENDER, "AyX", dpCache, 42.dp)
                    Spacer(Modifier.width(12.dp))
                    Column(Modifier.weight(1f)) {
                        Text(
                            "AyX",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                        )
                        Text(
                            "Official updates & direct support",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    IconButton(onClick = onClose) {
                        AyxIcon(Icons.Filled.Close, "Close")
                    }
                }

                // Segmented tabs: Announcements / Messages
                Row(
                    Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 10.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    val tabs = listOf(
                        "Updates (${annList.size})",
                        if (totalReplies > 0) "Messages ($totalReplies)" else "Messages",
                    )
                    tabs.forEachIndexed { idx, label ->
                        val active = tab == idx
                        Surface(
                            modifier = Modifier
                                .weight(1f)
                                .clip(uiShapeFor(14))
                                .clickable { tab = idx; onTabChange(idx) },
                            color = if (active) AYX_GREEN else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                            shape = uiShapeFor(14),
                        ) {
                            Box(Modifier.padding(vertical = 9.dp), contentAlignment = Alignment.Center) {
                                Text(
                                    label,
                                    color = if (active) Color.Black else MaterialTheme.colorScheme.onSurface,
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = if (active) FontWeight.Bold else FontWeight.Medium,
                                )
                            }
                        }
                    }
                }

                HorizontalDivider(color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.08f))

                if (tab == 0) {
                    // Announcements tab
                    Column(
                        Modifier
                            .weight(1f, fill = false)
                            .fillMaxWidth()
                            .heightIn(max = 430.dp)
                            .verticalScroll(rememberScrollState())
                            .padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        if (annList.isEmpty()) {
                            Box(
                                Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 36.dp),
                                contentAlignment = Alignment.Center,
                            ) {
                                Text(
                                    "No announcements yet.",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        } else {
                            annList.take(20).forEach { a ->
                                Surface(
                                    modifier = Modifier.fillMaxWidth(),
                                    shape = uiShapeFor(16),
                                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.36f),
                                    border = androidx.compose.foundation.BorderStroke(
                                        1.dp,
                                        MaterialTheme.colorScheme.onSurface.copy(alpha = 0.07f),
                                    ),
                                ) {
                                    Column(
                                        Modifier.padding(14.dp),
                                        verticalArrangement = Arrangement.spacedBy(8.dp),
                                    ) {
                                        Row(
                                            Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically,
                                        ) {
                                            Surface(
                                                shape = uiShapeFor(8),
                                                color = AYX_GREEN.copy(alpha = 0.18f),
                                            ) {
                                                Text(
                                                    "ANNOUNCEMENT",
                                                    color = AYX_GREEN,
                                                    style = MaterialTheme.typography.labelSmall,
                                                    fontWeight = FontWeight.Bold,
                                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                                                )
                                            }
                                            if (a.publishedAt > 0L) {
                                                Text(
                                                    statusTimeLabel(a.publishedAt),
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                )
                                            }
                                        }
                                        val displayTitle = when {
                                            a.title.isBlank() || a.title.equals("Admin", ignoreCase = true) -> "AyX Update"
                                            else -> a.title
                                        }
                                        Text(
                                            displayTitle,
                                            style = MaterialTheme.typography.titleSmall,
                                            fontWeight = FontWeight.Bold,
                                        )
                                        if (a.body.isNotBlank()) {
                                            LinkText(
                                                text = a.body,
                                                color = MaterialTheme.colorScheme.onSurface,
                                                onPhoneClick = onPhoneClick,
                                            )
                                        }
                                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                                            TextButton(
                                                onClick = { tab = 1; onTabChange(1) },
                                                contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 10.dp, vertical = 2.dp),
                                            ) {
                                                AyxIcon(Icons.AutoMirrored.Filled.Reply, null, modifier = Modifier.size(16.dp), tint = AYX_GREEN)
                                                Spacer(Modifier.width(5.dp))
                                                Text("Message AyX", color = AYX_GREEN, style = MaterialTheme.typography.labelMedium)
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                } else {
                    // Messages + Admin replies tab
                    Column(
                        Modifier
                            .weight(1f, fill = false)
                            .fillMaxWidth()
                            .heightIn(max = 440.dp),
                    ) {
                        Column(
                            Modifier
                                .weight(1f, fill = false)
                                .fillMaxWidth()
                                .verticalScroll(rememberScrollState())
                                .padding(horizontal = 16.dp, vertical = 12.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            if (loadingMsgs && msgList.isEmpty()) {
                                Box(Modifier.fillMaxWidth().padding(28.dp), contentAlignment = Alignment.Center) {
                                    CircularProgressIndicator(modifier = Modifier.size(26.dp), color = AYX_GREEN)
                                }
                            } else if (msgList.isEmpty()) {
                                Box(Modifier.fillMaxWidth().padding(28.dp), contentAlignment = Alignment.Center) {
                                    Text(
                                        "Send a message, photo, or video to AyX. Replies from the admin panel appear right here.",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        textAlign = TextAlign.Center,
                                    )
                                }
                            } else {
                                msgList.forEach { m ->
                                    // Outgoing user message
                                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                                        Surface(
                                            shape = uiShapeFor(16),
                                            color = AYX_GREEN.copy(alpha = 0.20f),
                                            modifier = Modifier.widthIn(max = 280.dp),
                                        ) {
                                            Column(Modifier.padding(11.dp), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                                                if (!m.statusText.isNullOrBlank()) {
                                                    Surface(
                                                        shape = uiShapeFor(8),
                                                        color = Color.Black.copy(alpha = 0.25f),
                                                    ) {
                                                        Text(
                                                            "Status: ${m.statusText}",
                                                            style = MaterialTheme.typography.labelSmall,
                                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                            maxLines = 2,
                                                            overflow = TextOverflow.Ellipsis,
                                                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                                        )
                                                    }
                                                }
                                                if (!m.mediaUrl.isNullOrBlank()) {
                                                    val isVid = (m.mediaMime ?: "").startsWith("video/")
                                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                                        AyxIcon(
                                                            if (isVid) Icons.Filled.Videocam else Icons.Filled.Image,
                                                            null,
                                                            tint = AYX_GREEN,
                                                            modifier = Modifier.size(16.dp),
                                                        )
                                                        Spacer(Modifier.width(6.dp))
                                                        Text(
                                                            if (isVid) "Video attachment" else "Image attachment",
                                                            style = MaterialTheme.typography.labelSmall,
                                                            color = AYX_GREEN,
                                                        )
                                                    }
                                                }
                                                if (m.body.isNotBlank()) {
                                                    LinkText(
                                                        text = m.body,
                                                        color = MaterialTheme.colorScheme.onSurface,
                                                        onPhoneClick = onPhoneClick,
                                                    )
                                                }
                                                if (m.createdAt > 0L) {
                                                    Text(
                                                        statusTimeLabel(m.createdAt),
                                                        style = MaterialTheme.typography.labelSmall,
                                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                        modifier = Modifier.align(Alignment.End),
                                                    )
                                                }
                                            }
                                        }
                                    }
                                    // Incoming admin replies
                                    m.replies.forEach { r ->
                                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.Start) {
                                            Surface(
                                                shape = uiShapeFor(16),
                                                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                                                modifier = Modifier.widthIn(max = 280.dp),
                                            ) {
                                                Column(Modifier.padding(11.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                                    Text(
                                                        "AyX",
                                                        style = MaterialTheme.typography.labelSmall,
                                                        color = AYX_GREEN,
                                                        fontWeight = FontWeight.Bold,
                                                    )
                                                    LinkText(
                                                        text = r.body,
                                                        color = MaterialTheme.colorScheme.onSurface,
                                                        onPhoneClick = onPhoneClick,
                                                    )
                                                    if (r.createdAt > 0L) {
                                                        Text(
                                                            statusTimeLabel(r.createdAt),
                                                            style = MaterialTheme.typography.labelSmall,
                                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                            modifier = Modifier.align(Alignment.End),
                                                        )
                                                    }
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }

                        HorizontalDivider(color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.08f))

                        if (attachedUri != null) {
                            Row(
                                Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 14.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Surface(
                                    shape = uiShapeFor(10),
                                    color = AYX_GREEN.copy(alpha = 0.16f),
                                ) {
                                    Row(
                                        Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                    ) {
                                        val isVid = (ctx.contentResolver.getType(attachedUri!!) ?: "").startsWith("video/")
                                        AyxIcon(
                                            if (isVid) Icons.Filled.Videocam else Icons.Filled.Image,
                                            null,
                                            tint = AYX_GREEN,
                                            modifier = Modifier.size(16.dp),
                                        )
                                        Spacer(Modifier.width(6.dp))
                                        Text(
                                            if (isVid) "Video attached" else "Image attached",
                                            style = MaterialTheme.typography.labelMedium,
                                            color = AYX_GREEN,
                                        )
                                        Spacer(Modifier.width(6.dp))
                                        AyxIcon(
                                            Icons.Filled.Close,
                                            "Remove",
                                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                            modifier = Modifier.size(16.dp).clickable { attachedUri = null },
                                        )
                                    }
                                }
                            }
                        }

                        Row(
                            Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            IconButton(
                                onClick = {
                                    mediaPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageAndVideo))
                                },
                                enabled = !sending,
                            ) {
                                AyxIcon(Icons.Filled.AttachFile, "Attach media", tint = AYX_GREEN)
                            }
                            OutlinedTextField(
                                value = draft,
                                onValueChange = { draft = it },
                                placeholder = { Text("Write to AyX…", style = MaterialTheme.typography.bodySmall) },
                                maxLines = 3,
                                shape = uiShapeFor(18),
                                modifier = Modifier.weight(1f),
                            )
                            FilledIconButton(
                                onClick = {
                                    if (sending || (draft.isBlank() && attachedUri == null)) return@FilledIconButton
                                    val txt = draft.trim()
                                    val uri = attachedUri
                                    sending = true
                                    scope.launch {
                                        val res = withContext(Dispatchers.IO) {
                                            AyxSync.sendUserMessage(ctx, txt, kind = "feedback", mediaUri = uri)
                                        }
                                        sending = false
                                        if (res.first) {
                                            draft = ""
                                            attachedUri = null
                                            onNotify("Sent to AyX")
                                        } else {
                                            onNotify(res.second)
                                        }
                                    }
                                },
                                enabled = !sending && (draft.isNotBlank() || attachedUri != null),
                            ) {
                                if (sending) {
                                    CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp, color = Color.White)
                                } else {
                                    AyxIcon(Icons.AutoMirrored.Filled.Send, "Send")
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

/**
 * Status caption / text-status body with tappable links (v146). A tap
 * on a URL opens it in the browser / starts downloads; a tap anywhere else reports its
 * x-fraction via [onNavTap] so the caller can reproduce the viewer's
 * prev/next tap zones (the text itself sits above those zones, so it
 * must forward plain taps itself); a long press anywhere — including
 * starting on a link — reports via [onHoldChange] (hold-to-pause wins
 * over the link: the link only ever fires on a clean tap).
 */
@Composable
private fun StatusLinkText(
    text: String,
    style: androidx.compose.ui.text.TextStyle,
    color: Color,
    fontWeight: FontWeight? = null,
    textAlign: TextAlign = TextAlign.Center,
    maxLines: Int = Int.MAX_VALUE,
    onNavTap: (Float) -> Unit,
    onHoldChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
    onOverflowChange: (Boolean) -> Unit = {},
) {
    val ctx = LocalContext.current
    val annotated = remember(text) { buildStatusLinks(text) }
    var layout by remember { mutableStateOf<TextLayoutResult?>(null) }
    Text(
        text = annotated,
        color = color,
        style = style,
        fontWeight = fontWeight,
        textAlign = textAlign,
        maxLines = maxLines,
        overflow = TextOverflow.Ellipsis,
        onTextLayout = { layout = it; onOverflowChange(it.hasVisualOverflow) },
        modifier = modifier.pointerInput(annotated) {
            detectTapGestures(
                onTap = { pos ->
                    val l = layout
                    val url = if (l != null) {
                        val off = l.getOffsetForPosition(pos)
                        annotated.getStringAnnotations("URL", off, off).firstOrNull()?.item
                            ?: if (off > 0 && runCatching { l.getBoundingBox(off - 1).contains(pos) }.getOrDefault(false)) {
                                annotated.getStringAnnotations("URL", off - 1, off - 1).firstOrNull()?.item
                            } else null
                    } else null
                    if (url != null) openUrl(ctx, url)
                    else onNavTap(if (size.width > 0) pos.x / size.width.toFloat() else 1f)
                },
                onLongPress = { onHoldChange(true) },
                onPress = { tryAwaitRelease(); onHoldChange(false) },
            )
        },
    )
}

/**
 * Upload time of the CURRENT status item, for the viewer header (under
 * the name): "12:48 pm" for today; older items get a day prefix —
 * "Yesterday, 9:15 am" / "Mon, 9:15 am" / "21 Oct, 9:15 am" — the same
 * day labels StatusView.viewTime uses. Explicit Locale.US "h:mm a" so
 * the AM/PM marker ALWAYS renders, whatever the device locale is (a
 * getDefault() pattern can silently drop it).
 */
private fun statusTimeLabel(ts: Long): String {
    if (ts <= 0L) return ""
    val time = SimpleDateFormat("h:mm a", Locale.US).format(Date(ts)).lowercase(Locale.US)
    fun midnight(millis: Long): Long {
        val c = java.util.Calendar.getInstance()
        c.timeInMillis = millis
        c.set(java.util.Calendar.HOUR_OF_DAY, 0); c.set(java.util.Calendar.MINUTE, 0)
        c.set(java.util.Calendar.SECOND, 0); c.set(java.util.Calendar.MILLISECOND, 0)
        return c.timeInMillis
    }
    val dayDiff = ((midnight(System.currentTimeMillis()) - midnight(ts)) / 86_400_000L).toInt()
    return when {
        dayDiff <= 0 -> time
        dayDiff == 1 -> "Yesterday, $time"
        dayDiff < 7 -> SimpleDateFormat("EEE", Locale.US).format(Date(ts)) + ", " + time
        else -> SimpleDateFormat("d MMM", Locale.US).format(Date(ts)) + ", " + time
    }
}

// v276: official-WhatsApp-style music sticker — ♪ title — artist chip
// over the status media. Same chip in the editor preview (what viewers
// will see) and in the viewer. Tap in the viewer just names the song
// (v1 — no in-viewer audio player yet).
@Composable
private fun MusicStickerChip(title: String, artist: String, modifier: Modifier = Modifier, onClick: (() -> Unit)? = null) {
    Row(
        modifier.clip(RoundedCornerShape(20.dp)).background(Color.Black.copy(alpha = 0.55f))
            .then(if (onClick != null) Modifier.clickable(
                interactionSource = remember { MutableInteractionSource() }, indication = null
            ) { onClick() } else Modifier)
            .padding(horizontal = 12.dp, vertical = 7.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        AyxIcon(Icons.Filled.MusicNote, "music", tint = Color.White, modifier = Modifier.size(16.dp))
        Spacer(Modifier.width(6.dp))
        Text(
            (title + if (artist.isNotBlank()) " — " + artist else "").trim(),
            color = Color.White, style = MaterialTheme.typography.labelMedium, maxLines = 1, overflow = TextOverflow.Ellipsis
        )
    }
}

private data class RepostTarget(
    val senderJid: String,
    val senderName: String,
    val item: GatewayClient.StatusItem,
    val isAdmin: Boolean,
)

@Composable
private fun StatusViewer(statuses: List<GatewayClient.StatusItem>, startSender: String, dpCache: MutableMap<String, ImageBitmap?>, onDownload: (GatewayClient.StatusItem) -> Unit, onDeleteStatus: (String) -> Unit, onReply: (String, GatewayClient.StatusItem, String) -> Unit, onSeen: (GatewayClient.StatusItem) -> Unit, onForwardStatus: (String) -> Unit = {}, onOpenChat: ((String) -> Unit)? = null, onRefreshStatuses: () -> Unit = {}, onOpenAyxUpdates: () -> Unit = {}, onClose: () -> Unit, startStatusId: String? = null) {
    val groups = remember(statuses) {
        statuses.groupBy { it.sender }.entries
            .sortedWith(compareByDescending<Map.Entry<String, List<GatewayClient.StatusItem>>> { e -> e.value.any { it.mine } }.thenByDescending { e -> e.value.maxOf { it.ts } })
            .map { it.key to it.value.sortedBy { s -> s.ts } }
    }
    if (groups.isEmpty()) { LaunchedEffect(Unit) { onClose() }; return }
    val target = startSender.substringBefore("@").substringBefore(":").filter { it.isDigit() }
    val startGroup = (groups.indexOfFirst { it.first == startSender }.takeIf { it >= 0 }
        ?: if (target.isNotEmpty()) groups.indexOfFirst { g -> g.first.substringBefore("@").substringBefore(":").filter { it.isDigit() } == target } else -1).coerceAtLeast(0)
    var si by remember { mutableStateOf(startGroup) }
    // BUG3 fix: reopening a contact starts at their first UNSEEN status, not
    // always at the first one. Uses StatusData's persistent seen-set — the
    // same one that buckets the list into "Viewed updates". Null-id items
    // count as seen here (same rule as StatusData.groupSeen, since they can
    // never be marked); if everything is viewed, fall back to 0 (replay).
    var ii by remember(startGroup, startStatusId) {
        val startItems = groups.getOrNull(startGroup)?.second ?: emptyList()
        // v290: opening from a status-reply preview jumps to THAT status,
        // not the first unseen one. Falls back to first-unseen when the id
        // is not in this sender's group (e.g. it expired).
        val targetIdx = startStatusId?.let { id -> startItems.indexOfFirst { it.id == id } } ?: -1
        val firstUnseen = startItems.indexOfFirst { it.id != null && !StatusData.isSeen(it.id) }
        mutableStateOf(if (targetIdx >= 0) targetIdx else if (firstUnseen >= 0) firstUnseen else 0)
    }
    val group = groups.getOrNull(si) ?: run { LaunchedEffect(Unit) { onClose() }; return }
    val items = group.second
    val st = items.getOrNull(ii) ?: run { LaunchedEffect(Unit) { onClose() }; return }
    fun goNext() { if (ii < items.size - 1) ii++ else if (si < groups.size - 1) { si++; ii = 0 } else onClose() }
    fun goPrev() { if (ii > 0) ii-- else if (si > 0) { si--; ii = 0 } }
    // v158 SKIP FIX: several advance triggers live in LONG-LIVED
    // callbacks that capture the goNext of the composition that created
    // them — the tap zones' pointerInput(Unit) gesture detectors (never
    // re-keyed), StatusLinkText's pointerInput(annotated) when two
    // items share a text, and the video player's remember{} listener.
    // A frozen capture freezes the OPENING group's `items`, so `ii` was
    // compared against the opening group's size: opened on a 1-item
    // contact, EVERY tap/auto-advance after the first status jumped
    // straight to the next person (and on a group shorter than the
    // opener, ii ran off the end and closed the viewer). All triggers
    // below route through this rememberUpdatedState handle, which
    // always invokes the CURRENT composition's goNext.
    val goNextLive by rememberUpdatedState { goNext() }
    // send a "seen" receipt for each status actually viewed (gated by the Hide-status-view setting upstream)
    LaunchedEffect(st.id, si, ii) { if (!st.mine && !st.id.isNullOrBlank()) onSeen(st) }
    var replyText by remember { mutableStateOf("") }
    // v282 (Nagram): mute toggle for video statuses — ExoPlayer volume 0/1.
    var muted by remember { mutableStateOf(false) }
    val keyboard = LocalSoftwareKeyboardController.current
    val focusManager = LocalFocusManager.current
    val imeVisible = WindowInsets.ime.getBottom(LocalDensity.current) > 0
    // BUG2a: moving to another status/person (tap, auto-advance, video end)
    // must drop the reply keyboard — it used to stay open over the next
    // status. The draft text itself is kept; only the keyboard/focus goes.
    // v282: mute also resets per item.
    LaunchedEffect(si, ii) { keyboard?.hide(); focusManager.clearFocus(); muted = false }
    var progress by remember(si, ii) { mutableStateOf(0f) }
    var videoReady by remember(st.mediaName, si, ii) { mutableStateOf(false) }   // video prepared → drive bar from real position
    var exoPlayer by remember(st.mediaName, si, ii) { mutableStateOf<androidx.media3.exoplayer.ExoPlayer?>(null) }
    // v146: hold-to-pause — true while the user's finger is held down
    // anywhere on the viewer (long press in the tap zones / link text).
    // Pauses playback + the progress countdown and hides all chrome.
    var held by remember { mutableStateOf(false) }
    // v158 BACKGROUND-PLAY FIX: foreground gate for every playback
    // START in this viewer. v146's pauses (ExoVideoPlayer's ON_PAUSE
    // observer, AudioPlayer's PauseOnBackground) only fire AT the
    // pause instant — an async prepare or a background recomposition
    // completing afterwards could still call play() with no UI on
    // screen, and the NodeService foreground service keeps the process
    // alive after a recents-swipe, so the sound never died. Every
    // start path below is now conditioned on this flag, and the
    // play-driver effect pauses the moment it drops.
    val lifecycleOwner = LocalLifecycleOwner.current
    var foreground by remember { mutableStateOf(lifecycleOwner.lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED)) }
    DisposableEffect(lifecycleOwner) {
        val obs = LifecycleEventObserver { _, e ->
            when (e) {
                Lifecycle.Event.ON_RESUME -> foreground = true
                Lifecycle.Event.ON_PAUSE -> foreground = false
                else -> {}
            }
        }
        lifecycleOwner.lifecycle.addObserver(obs)
        onDispose { lifecycleOwner.lifecycle.removeObserver(obs) }
    }
    // BUG1 hardening: when this viewer leaves the composition (close, back,
    // person switch), stop the current video outright — playback must never
    // continue behind the status list or the next person's status, even if
    // an outer transition keeps the outgoing screen alive a few frames.
    // v146: stop AND release, here at the viewer level too — the viewer's
    // own effect used to only stop() and leave release to the child's
    // dispose; a status (video / image+song) could keep sounding after
    // the viewer was gone. The viewer owns this reference, so the viewer
    // kills it on every exit path.
    DisposableEffect(exoPlayer) {
        val pl = exoPlayer
        onDispose { runCatching { pl?.stop() }; runCatching { pl?.release() } }
    }
    DisposableEffect(Unit) {
        onDispose {
            runCatching { exoPlayer?.stop() }
            runCatching { exoPlayer?.release() }
        }
    }
    var confirmDelete by remember { mutableStateOf<String?>(null) }
    var showViewers by remember { mutableStateOf(false) }
    val myMine = items.first().mine
    val isAdminStatus = group.first == AyxSync.AYX_ADMIN_SENDER
    // v259: local status-media cache (StatusMediaCache) — the viewer
    // reads deleted statuses from the prefetched file on this device.
    val ctx = LocalContext.current
    // viewers sheet open → blur the status behind it (like the rest of the UI) and freeze playback
    val statusBlur by animateDpAsState(if (showViewers && st.mediaType != "video") 18.dp else 0.dp, label = "statusblur")

    var bmp by remember(st.mediaName, si, ii) { mutableStateOf<ImageBitmap?>(null) }
    var imgLoading by remember(st.mediaName, si, ii) { mutableStateOf(st.mediaName != null && st.mediaType != "video") }
    var reloadKey by remember(st.mediaName, si, ii) { mutableStateOf(0) }
    var fullLoaded by remember(st.mediaName, si, ii) { mutableStateOf(false) }
    val viewerScope = rememberCoroutineScope()
    var videoError by remember(st.mediaName, si, ii, reloadKey) { mutableStateOf(false) }
    var captionExpanded by remember(si, ii) { mutableStateOf(false) }
    var captionOverflow by remember(si, ii) { mutableStateOf(false) }
    // Snapshot locked when Repost icon is tapped so background status updates/switches can never swap it.
    var repostTarget by remember { mutableStateOf<RepostTarget?>(null) }
    var repostCaption by remember { mutableStateOf("") }
    var repostBusy by remember { mutableStateOf(false) }
    val likedState = remember { mutableStateMapOf<String, Boolean>() }
    var adminMediaUri by remember(si, ii) { mutableStateOf<Uri?>(null) }
    var adminSending by remember { mutableStateOf(false) }
    val adminMediaPicker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri: Uri? ->
        if (uri != null) adminMediaUri = uri
    }
    // v144: pinch-zoom for this status's image/video (fresh per item).
    // The tap zones below consult it so zooming never navigates.
    val zoom = remember(si, ii) { ViewerZoom() }
    LaunchedEffect(st.mediaName, si, ii, reloadKey) {
        val name = st.mediaName
        if (name != null && st.mediaType != "video") {
            // show thumbnail instantly so the viewer is never blank/"…"
            if (bmp == null) bmp = decodeThumb(st.thumb)
            imgLoading = true
            // v259: deleted statuses play from the local prefetch cache —
            // the gateway copy is gone after a revoke, so the local file
            // is the only copy left. Fall back to the gateway for live
            // statuses whose media was never prefetched.
            var full: ImageBitmap? = StatusMediaCache.localBitmap(ctx, name)?.asImageBitmap()
            // full media may still be downloading on the gateway (it re-downloads from the raw msg) — retry a few times
            var tries = 0
            while (full == null && tries < 5) {
                val bytes = GatewayClient.mediaBytes(name)
                full = bytes?.let { runCatching { BitmapFactory.decodeByteArray(it, 0, it.size)?.asImageBitmap() }.getOrNull() }
                if (full == null) delay(700)
                tries++
            }
            if (full != null) { bmp = full; fullLoaded = true }
            imgLoading = false
        } else { bmp = null; imgLoading = false }
    }
    LaunchedEffect(si, ii, replyText.isBlank(), imgLoading) {
        if (replyText.isNotBlank()) return@LaunchedEffect
        if (st.mediaType == "video" || st.mediaType == "audio") return@LaunchedEffect   // voice/video: let it play, don't auto-advance
        if (imgLoading && bmp == null) return@LaunchedEffect   // wait for media before counting down
        progress = 0f
        // v282 (Nagram): a photo stays 10s, not 5s (IMAGE_LIVE_TIME).
        val dur = 10000L; val step = 40L; var elapsed = 0L
        while (elapsed < dur) {
            delay(step)
            if (showViewers || held || captionExpanded || repostTarget != null || repostBusy || adminMediaUri != null || adminSending) continue
            elapsed += step; progress = (elapsed.toFloat() / dur).coerceIn(0f, 1f)
            if (replyText.isNotBlank()) return@LaunchedEffect
        }
        goNextLive()
    }
    LaunchedEffect(st.mediaName, si, ii, reloadKey, videoReady) {
        if (st.mediaType == "video" && st.mediaName != null && !videoReady) {
            delay(12_000L)
            if (!videoReady) videoError = true
        }
    }
    // video: drive the top bar from REAL playback position so it never looks stuck
    LaunchedEffect(exoPlayer, videoReady, si, ii) {
        val pl = exoPlayer ?: return@LaunchedEffect
        while (true) {
            val d = runCatching { pl.duration }.getOrDefault(0L)
            if (d > 0) progress = (runCatching { pl.currentPosition }.getOrDefault(0L).toFloat() / d).coerceIn(0f, 1f)
            delay(80)
        }
    }

    // video: pause while the viewers sheet is open, the user is
    // holding (v146 hold-to-pause), reading expanded caption, reposting, or backgrounded
    LaunchedEffect(showViewers, held, exoPlayer, videoReady, foreground, captionExpanded, repostTarget, repostBusy, adminMediaUri, adminSending) {
        val pl = exoPlayer ?: return@LaunchedEffect
        if (showViewers || held || !foreground || captionExpanded || repostTarget != null || repostBusy || adminMediaUri != null || adminSending) runCatching { pl.pause() }
        else if (videoReady) runCatching { pl.play() }
    }
    // v282 (Nagram): mute toggle drives the video player's volume.
    LaunchedEffect(muted, exoPlayer) { exoPlayer?.let { runCatching { it.volume = if (muted) 0f else 1f } } }

    // K: overlay inside the activity window (not a Dialog) so it truly covers the status bar + nav bar zones.
    BackHandler(onBack = onClose)
    ForceLightSystemBarIcons()
    // v282 (Nagram): swipe down closes the viewer; swipe up on my own
    // status opens the viewers sheet. Both gated on !zoomed so a zoomed
    // pan never closes anything.
    val onCloseLive by rememberUpdatedState { onClose() }
    Box(Modifier.fullscreenOverlay()) {
        Surface(Modifier.fillMaxSize(), color = Color.Black) {
            Box(Modifier.fillMaxSize().blur(statusBlur).pointerInput(myMine) {
                var dyAcc = 0f
                detectVerticalDragGestures(onDragEnd = {
                    if (dyAcc < -80f && myMine && !zoom.zoomed) showViewers = true
                    else if (dyAcc > 100f && !zoom.zoomed) onCloseLive()
                    dyAcc = 0f
                }) { _, dy -> dyAcc += dy }
            }) {
                // v146: a deleted status is NO LONGER a dead tombstone
                // screen. The media was downloaded to this device when
                // the status arrived (and StatusData.merge preserves its
                // linkage onto the tombstone), so deleted items render
                // through the SAME chain as live ones below — the header
                // keeps the "· Status Deleted" label next to the time.
                // The empty placeholder screen is gone from this path.
                if (st.mediaType == "audio" && st.mediaName != null) {
                    // voice status → same bubble/glass style & waveform player as chat voice notes
                    val darkSt = isSystemInDarkTheme()
                    val stSpec = bubbleSpec(st.mine, darkSt)
                    val stGlass = GlassBubblesStore.isActiveFor(st.mine)
                    val stShape = stSpec.third
                    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.padding(24.dp)) {
                            AyxIcon(Icons.Filled.GraphicEq, null, tint = Color.White.copy(alpha = 0.85f), modifier = Modifier.size(48.dp))
                            Spacer(Modifier.height(16.dp))
                            Surface(
                                color = if (stGlass) Color.Transparent else stSpec.first,
                                shape = stShape,
                                modifier = Modifier.widthIn(min = 240.dp, max = 300.dp).then(
                                    if (stGlass) Modifier.ayxGlassBubble(stShape, stSpec.first, st.mine, darkSt, MaterialTheme.colorScheme.primary)
                                    else Modifier
                                ),
                            ) {
                                Box(Modifier.padding(horizontal = 12.dp, vertical = 10.dp)) {
                                    AudioPlayer(StatusMediaCache.localUri(ctx, st.mediaName) ?: GatewayClient.mediaUrl(st.mediaName!!), if (stGlass) Color.White else stSpec.second, holdPause = held, autoPlay = true)
                                }
                            }
                        }
                    }
                } else if (st.mediaType == "video" && st.mediaName != null) {
                    key(si, ii, st.mediaName, reloadKey) {
                        val vThumb = remember(st.thumb) { decodeThumb(st.thumb) }
                        if (!videoError) {
                            Box(Modifier.fillMaxSize().viewerGestures(zoom, doubleTap = false)) {
                                ExoVideoPlayer(
                                    uri = Uri.parse(StatusMediaCache.localUri(ctx, st.mediaName) ?: GatewayClient.mediaUrl(st.mediaName!!)),
                                    headers = buildMap { GatewayAuth.token()?.let { put("X-Api-Token", it) } },
                                    modifier = Modifier.fillMaxSize(),
                                    autoPlay = true,
                                    onPlayer = { exoPlayer = it },
                                    onReady = { videoReady = true; videoError = false },
                                    onCompletion = { goNextLive() },
                                    onError = { videoError = true },
                                )
                            }
                        }
                        if (!videoReady && !videoError) {
                            if (vThumb != null) {
                                Image(vThumb, null, Modifier.fillMaxSize().blur(12.dp), contentScale = ContentScale.Fit, alpha = 0.65f)
                            }
                            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                                CircularProgressIndicator(color = Color.White.copy(alpha = 0.7f))
                            }
                        }
                    }
                } else if (bmp != null) {
                    Image(bmp!!, null, Modifier.fillMaxSize().viewerGestures(zoom, doubleTap = false), contentScale = ContentScale.Fit)
                    if (imgLoading) CircularProgressIndicator(Modifier.align(Alignment.Center), color = Color.White.copy(alpha = 0.7f))
                    // only a blurry thumbnail loaded (full media was deleted) → tap to re-download, like chat media.
                    // v146: not offered for a deleted status (the local copy on screen IS the copy — re-download
                    // can't bring back what the sender revoked) and never while the user is holding (chrome hidden).
                    else if (!fullLoaded && st.mediaName != null && !st.deleted && !held) {
                        Box(Modifier.align(Alignment.Center).clip(CircleShape).background(Color.Black.copy(alpha = 0.55f))
                            .clickable { reloadKey++ }.padding(horizontal = 18.dp, vertical = 12.dp), contentAlignment = Alignment.Center) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                AyxIcon(Icons.Filled.Download, null, tint = Color.White); Spacer(Modifier.width(8.dp)); Text("Tap to load", color = Color.White)
                            }
                        }
                    }
                } else if (imgLoading) {
                    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { CircularProgressIndicator(color = Color.White) }
                } else if (st.mediaName != null && st.mediaType != "video") {
                    // media missing (not downloaded yet) → tap to download instead of a blank screen
                    Box(Modifier.fillMaxSize().clickable { reloadKey++ }, contentAlignment = Alignment.Center) {
                        if (!held) Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            AyxIcon(Icons.Filled.Download, null, tint = Color.White, modifier = Modifier.size(44.dp))
                            Spacer(Modifier.height(8.dp)); Text("Tap to download", color = Color.White)
                        }
                    }
                } else {
                    // text status → its chosen background colour fills the
                    // screen (WhatsApp-style); the TEXT itself renders in
                    // the overlay layer above the tap zones (StatusLinkText)
                    // so links in it stay tappable and holds register.
                    val tbg = st.bg?.let { runCatching { Color(android.graphics.Color.parseColor(it)) }.getOrNull() } ?: Color(0xFF128C7E)
                    Box(Modifier.fillMaxSize().background(tbg))
                }
                // BUG2b: while the reply keyboard is up, a tap on the status
                // dismisses ONLY the keyboard — it must not also navigate.
                // v144: while the media is zoomed (or a pinch/pan just
                // ended), taps are swallowed too — they belong to the zoom.
                // v146: the zones use detectTapGestures (was clickable) so a
                // LONG PRESS anywhere starts hold-to-pause and the release
                // ends it; a hold never also fires the tap (navigation), and
                // taps keep the exact old behaviour via zoneTap.
                fun zoneTap(right: Boolean) {
                    if (imeVisible) { keyboard?.hide(); focusManager.clearFocus() }
                    else if (!zoom.blocksNav()) { if (right) goNext() else goPrev() }
                }
                // v158: the zones below keep ONE gesture detector for the
                // viewer's whole life (pointerInput(Unit)) — it must call
                // the CURRENT zoneTap, never its first-composition
                // capture (see the skip fix at goNextLive). The link
                // texts route through the same live handle.
                // v282 (Nagram): tap zones split 1/3 left (prev) / 2/3 right
                // (next) — was 1 : 1.6 (boundary 0.385).
                val zoneTapLive by rememberUpdatedState { right: Boolean -> zoneTap(right) }
                Row(Modifier.fillMaxSize()) {
                    Box(Modifier.weight(1f).fillMaxHeight().pointerInput(Unit) {
                        detectTapGestures(
                            onTap = { zoneTapLive(false) },
                            onLongPress = { held = true },
                            onPress = { tryAwaitRelease(); held = false },
                        )
                    })
                    Box(Modifier.weight(2f).fillMaxHeight().pointerInput(Unit) {
                        detectTapGestures(
                            onTap = { zoneTapLive(true) },
                            onLongPress = { held = true },
                            onPress = { tryAwaitRelease(); held = false },
                        )
                    })
                }
                // v146: text-status body, rendered ABOVE the tap zones so
                // its links are tappable and its holds register (the zones
                // would otherwise swallow every touch over the text). Plain
                // taps forward to the same zone logic by x-fraction
                // (zone weights 1 : 2 → boundary at 1/3).
                if (st.mediaType == null && st.mediaName == null) {
                    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        Column(
                            Modifier
                                .fillMaxWidth()
                                .heightIn(max = 520.dp)
                                .verticalScroll(rememberScrollState()),
                            horizontalAlignment = Alignment.CenterHorizontally,
                        ) {
                            StatusLinkText(
                                text = st.text.ifBlank { " " },
                                style = MaterialTheme.typography.headlineSmall,
                                color = Color.White,
                                fontWeight = FontWeight.SemiBold,
                                onNavTap = { f -> zoneTapLive(f >= 1f / 3f) },
                                onHoldChange = { held = it },
                                modifier = Modifier.padding(28.dp),
                            )
                        }
                    }
                }
                if (st.mediaType == "video" && videoError && !held) {
                    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        Surface(
                            shape = RoundedCornerShape(18.dp),
                            color = Color.Black.copy(alpha = 0.75f),
                            border = androidx.compose.foundation.BorderStroke(1.dp, Color.White.copy(alpha = 0.16f)),
                        ) {
                            Column(
                                Modifier.padding(horizontal = 22.dp, vertical = 16.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                Text("Video couldn't load", color = Color.White, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium)
                                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                    TextButton(onClick = { videoReady = false; videoError = false; reloadKey++ }) {
                                        Text("Retry", color = Color(0xFF25D366), fontWeight = FontWeight.Bold)
                                    }
                                    TextButton(onClick = { goNextLive() }) {
                                        Text("Next", color = Color.White.copy(alpha = 0.85f))
                                    }
                                }
                            }
                        }
                    }
                }
                // v146: while held, the chrome (header + bottom stack)
                // stays COMPOSED but invisible and touch-dead. Removing
                // it mid-hold would orphan the very press that started
                // the hold (a hold can start on the caption's own text)
                // — its release would never be reported and the hold
                // would stick on forever.
                val chromeGone = if (held) Modifier.alpha(0f).pointerInput("chromeBlock") {
                    awaitPointerEventScope { while (true) { awaitPointerEvent().changes.forEach { it.consume() } } }
                } else Modifier
                // J: header block = solid black from the very top (notification bar) down to the user row.
                Column(Modifier.fillMaxWidth().background(Color.Black).statusBarsPadding().padding(8.dp).then(chromeGone)) {
                    // v146 (user order): the progress line must NEVER flash
                    // into its loading sweep when a status opens. The old
                    // rule made EVERY video open sweep (!videoReady) and
                    // every thumb-less image sweep until its bytes landed.
                    // Now the line is determinate from the first frame —
                    // the segment holds at the current fraction (0 until
                    // playback/display starts; the centre spinner carries
                    // the "still loading" feedback instead). The sweep
                    // survives ONLY as the audio style's playing motion,
                    // which is a playing state, not a load gate.
                    val activeLoading = st.mediaType == "audio"
                    // Progress segments — renderer picked by Settings →
                    // Appearance → Status style (Default / Wavy / Squiggly;
                    // Squiggly is the shipped look and stays the default).
                    // Every renderer shares the same contract: the watched
                    // fraction is bright, the rest faint, and a loading
                    // segment sweeps a bright chunk (1100ms timing).
                    // Segmentation, fill fractions and the tap/hold zones
                    // around this row are unchanged — only drawing differs.
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                        items.indices.forEach { idx ->
                            val fillFrac: Float = when {
                                idx < ii -> 1f
                                idx == ii && !activeLoading -> progress.coerceIn(0f, 1f)
                                else -> 0f
                            }
                            val segMod = Modifier.weight(1f).height(10.dp)
                            when (ThemeStore.statusProgressStyle.value) {
                                "default" -> DefaultProgress(
                                    frac = fillFrac,
                                    loading = idx == ii && activeLoading,
                                    modifier = segMod
                                )
                                "wavy" -> WavyProgress(
                                    frac = fillFrac,
                                    loading = idx == ii && activeLoading,
                                    modifier = segMod
                                )
                                else -> SquigglyProgress(
                                    frac = fillFrac,
                                    loading = idx == ii && activeLoading,
                                    modifier = segMod
                                )
                            }
                        }
                    }
                    Spacer(Modifier.height(8.dp))
                    // v282 (Nagram): header geometry — avatar 32dp, name
                    // 14sp bold, time 12sp white; tap the avatar/name opens
                    // that person's chat (own/admin statuses: no-op); mute toggle
                    // for video statuses sits before the ⋮ menu.
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Row(Modifier.weight(1f).clickable(interactionSource = remember { MutableInteractionSource() }, indication = null, enabled = !myMine && !isAdminStatus && onOpenChat != null) { onOpenChat?.invoke(group.first) }, verticalAlignment = Alignment.CenterVertically) {
                            Avatar(group.first, group.first.substringBefore("@"), dpCache, 32.dp)
                            Spacer(Modifier.width(10.dp))
                            // Name + THIS item's upload time under it (per-item:
                            // st changes as the viewer advances, so the time
                            // follows the item on screen, not the first one).
                            Column(Modifier.weight(1f)) {
                                Text(
                                    when {
                                        items.first().mine -> "My Status"
                                        isAdminStatus -> "AyX"
                                        else -> ContactStore.nameFor(group.first) ?: items.first().name.ifBlank { "Status" }
                                    },
                                    color = Color.White,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 14.sp,
                                    maxLines = 1,
                                    overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis,
                                )
                                val timeLabel = statusTimeLabel(st.ts)
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    if (timeLabel.isNotBlank()) Text(timeLabel, color = Color.White.copy(alpha = 0.85f), style = MaterialTheme.typography.labelMedium, maxLines = 1)
                                    if (st.deleted) {
                                        Surface(
                                            shape = CircleShape,
                                            color = Color(0xFFE53935).copy(alpha = 0.24f),
                                            border = androidx.compose.foundation.BorderStroke(0.75.dp, Color(0xFFFF6B6B).copy(alpha = 0.72f)),
                                        ) {
                                            Text(
                                                "Deleted",
                                                color = Color(0xFFFF8A80),
                                                style = MaterialTheme.typography.labelSmall,
                                                fontWeight = FontWeight.SemiBold,
                                                maxLines = 1,
                                                modifier = Modifier.padding(horizontal = 7.dp, vertical = 1.dp),
                                            )
                                        }
                                    }
                                }
                            }
                        }
                        if (st.mediaType == "video") IconButton(onClick = { muted = !muted }) { AyxIcon(if (muted) Icons.Filled.VolumeOff else Icons.Filled.VolumeUp, "mute", tint = Color.White) }
                        // V1/V2: 3-dot menu replaces the X button and inline actions.
                        var viewerMenu by remember { mutableStateOf(false) }
                        val vctx = LocalContext.current
                        Box {
                            IconButton(onClick = { viewerMenu = true }) { AyxIcon(Icons.Filled.MoreVert, "menu", tint = Color.White) }
                            DropdownMenu(expanded = viewerMenu, onDismissRequest = { viewerMenu = false }) {
                                if (myMine) {
                                    // V1: My Status menu (SD2: a tombstone offers
                                    // neither Forward nor Delete — it's already gone)
                                    if (st.id != null && !st.deleted) DropdownMenuItem(
                                        text = { Text("Forward status to anyone") },
                                        onClick = { viewerMenu = false; onForwardStatus(st.id!!) }
                                    )
                                    if (st.mediaName != null) DropdownMenuItem(
                                        text = { Text("Save") },
                                        onClick = { viewerMenu = false; onDownload(st) }
                                    )
                                    if (st.id != null && !st.deleted) DropdownMenuItem(
                                        text = { Text("Delete") },
                                        onClick = { viewerMenu = false; confirmDelete = st.id }
                                    )
                                } else {
                                    // V2: other users' status menu
                                    if (st.mediaName != null) DropdownMenuItem(
                                        text = { Text("Download") },
                                        onClick = { viewerMenu = false; onDownload(st) }
                                    )
                                    if (isAdminStatus) DropdownMenuItem(
                                        text = { Text("Updates & messages") },
                                        onClick = { viewerMenu = false; onOpenAyxUpdates() }
                                    )
                                    if (!isAdminStatus) DropdownMenuItem(
                                        text = { Text(if (StatusFlags.isMuted(group.first)) "Unmute status" else "Mute status") },
                                        onClick = {
                                            viewerMenu = false
                                            StatusFlags.toggleMuted(group.first)
                                            Toast.makeText(vctx, if (StatusFlags.isMuted(group.first)) "Status muted" else "Status unmuted", Toast.LENGTH_SHORT).show()
                                        }
                                    )
                                }
                            }
                        }
                    }
                }
                // V4: bottom stack — caption in a rounded blur box ABOVE the
                // reply input (others) / "Viewed by" (mine). Both mine and others.
                // v146: chrome — invisible + touch-dead while held (chromeGone above).
                // v291 (FIX 4): the whole stack rides a little higher
                // (vertical 16.dp, was 10.dp) so the caption sits clearly
                // above the reply pill.
                Column(
                    Modifier.align(Alignment.BottomCenter).fillMaxWidth()
                        .navigationBarsPadding().imePadding().padding(horizontal = 10.dp, vertical = 16.dp).then(chromeGone),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    // v276: music sticker — above the caption, like official WhatsApp.
                    if (st.songTitle.isNotBlank()) {
                        MusicStickerChip(st.songTitle, st.songArtist, Modifier.padding(horizontal = 6.dp)) {
                            Toast.makeText(ctx, "♪ " + st.songTitle + if (st.songArtist.isNotBlank()) " — " + st.songArtist else "", Toast.LENGTH_SHORT).show()
                        }
                        Spacer(Modifier.height(10.dp))
                    }
                    if (st.text.isNotBlank() && st.mediaType != null) {
                        Box(
                            Modifier.fillMaxWidth().padding(horizontal = 6.dp)
                                .clip(RoundedCornerShape(18.dp))
                                .background(Color.Black.copy(alpha = if (captionExpanded) 0.72f else 0.48f))
                                .padding(horizontal = 16.dp, vertical = 12.dp),
                        ) {
                            if (captionExpanded) {
                                Column(Modifier.fillMaxWidth()) {
                                    Column(
                                        Modifier
                                            .fillMaxWidth()
                                            .heightIn(max = 300.dp)
                                            .verticalScroll(rememberScrollState()),
                                    ) {
                                        StatusLinkText(
                                            text = st.text,
                                            style = MaterialTheme.typography.bodyLarge.copy(fontSize = 17.sp),
                                            color = Color.White,
                                            textAlign = TextAlign.Start,
                                            maxLines = Int.MAX_VALUE,
                                            onNavTap = { f -> zoneTapLive(f >= 1f / 3f) },
                                            onHoldChange = { held = it },
                                            modifier = Modifier.fillMaxWidth(),
                                        )
                                    }
                                    Spacer(Modifier.height(6.dp))
                                    Text(
                                        "less",
                                        color = Color(0xFF25D366),
                                        style = MaterialTheme.typography.labelLarge,
                                        fontWeight = FontWeight.Bold,
                                        modifier = Modifier
                                            .align(Alignment.End)
                                            .clip(RoundedCornerShape(8.dp))
                                            .clickable { captionExpanded = false }
                                            .padding(horizontal = 8.dp, vertical = 2.dp),
                                    )
                                }
                            } else {
                                Row(
                                    Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.Bottom,
                                ) {
                                    Box(Modifier.weight(1f), contentAlignment = Alignment.Center) {
                                        StatusLinkText(
                                            text = st.text,
                                            style = MaterialTheme.typography.bodyLarge.copy(fontSize = 17.sp),
                                            color = Color.White,
                                            maxLines = 5,
                                            onNavTap = { f -> zoneTapLive(f >= 1f / 3f) },
                                            onHoldChange = { held = it },
                                            onOverflowChange = { captionOverflow = it },
                                        )
                                    }
                                    if (captionOverflow) {
                                        Spacer(Modifier.width(8.dp))
                                        Text(
                                            "more",
                                            color = Color(0xFF25D366),
                                            style = MaterialTheme.typography.labelLarge,
                                            fontWeight = FontWeight.Bold,
                                            modifier = Modifier
                                                .clip(RoundedCornerShape(8.dp))
                                                .background(Color.White.copy(alpha = 0.14f))
                                                .clickable { captionExpanded = true }
                                                .padding(horizontal = 8.dp, vertical = 3.dp),
                                        )
                                    }
                                }
                            }
                        }
                        Spacer(Modifier.height(14.dp))
                    }
                    if (myMine) {
                        Column(
                            Modifier.clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) { showViewers = true },
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            AyxIcon(Icons.Filled.KeyboardArrowUp, null, tint = Color.White)
                            Text(if (st.viewCount > 0) "Viewed by ${st.viewCount}" else "Viewed by", color = Color.White, style = MaterialTheme.typography.labelMedium)
                        }
                    } else if (!isAdminStatus) {
                        val isLiked = st.id?.let { likedState[it] } ?: st.likedByMe
                        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            if (TextAnimSettings.enabled.value) {
                                AnimatedOutlinedField(replyText, { replyText = it }, placeholderText = "Reply to status…", singleLine = true, shape = uiShapeFor(26),
                                    textColor = Color.White, hintColor = Color.White.copy(alpha = 0.6f), accentColor = Color.White,
                                    borderColor = Color.White.copy(alpha = 0.25f), focusedBorderColor = Color.White.copy(alpha = 0.4f),
                                    containerColor = Color.Black.copy(alpha = 0.4f),
                                    modifier = Modifier.weight(1f))
                            } else {
                                OutlinedTextField(replyText, { replyText = it }, placeholder = { Text("Reply to status…", color = Color.White.copy(alpha = 0.6f)) }, singleLine = true, shape = uiShapeFor(26),
                                    colors = OutlinedTextFieldDefaults.colors(focusedBorderColor = Color.White.copy(alpha = 0.4f), unfocusedBorderColor = Color.White.copy(alpha = 0.25f),
                                        focusedContainerColor = Color.Black.copy(alpha = 0.4f), unfocusedContainerColor = Color.Black.copy(alpha = 0.4f),
                                        focusedTextColor = Color.White, unfocusedTextColor = Color.White, cursorColor = Color.White),
                                    modifier = Modifier.weight(1f))
                            }
                            val lockRepost: () -> Unit = {
                                val snapItem = st
                                if (!snapItem.deleted) {
                                    val snapSender = group.first
                                    val snapName = ContactStore.nameFor(snapSender) ?: items.first().name.ifBlank { snapSender.substringBefore("@") }
                                    repostCaption = snapItem.text
                                    repostTarget = RepostTarget(snapSender, snapName, snapItem, false)
                                }
                            }
                            if (replyText.isNotBlank()) {
                                FilledIconButton(onClick = { onReply(group.first, st, replyText.trim()); replyText = "" }) {
                                    AyxIcon(Icons.AutoMirrored.Filled.Send, "send")
                                }
                            } else {
                                Surface(
                                    modifier = Modifier
                                        .size(46.dp)
                                        .clip(CircleShape)
                                        .clickable(onClick = lockRepost),
                                    shape = CircleShape,
                                    color = Color.Black.copy(alpha = 0.48f),
                                    border = androidx.compose.foundation.BorderStroke(1.dp, Color.White.copy(alpha = 0.22f)),
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        AyxIcon(Icons.Filled.Repeat, "Repost status", tint = Color.White, modifier = Modifier.size(21.dp))
                                    }
                                }
                                Surface(
                                    modifier = Modifier
                                        .size(46.dp)
                                        .clip(CircleShape)
                                        .clickable {
                                            val sid = st.id ?: return@clickable
                                            val nextLiked = !isLiked
                                            likedState[sid] = nextLiked
                                            StatusData.setLiked(sid, nextLiked, if (nextLiked) "💚" else "")
                                            viewerScope.launch {
                                                val (ok, err) = GatewayClient.reactStatus(sid, group.first, if (nextLiked) "💚" else "")
                                                if (ok) {
                                                    Toast.makeText(ctx, if (nextLiked) "Liked status 💚" else "Like removed", Toast.LENGTH_SHORT).show()
                                                    onRefreshStatuses()
                                                } else {
                                                    likedState[sid] = !nextLiked
                                                    StatusData.setLiked(sid, !nextLiked, if (!nextLiked) "💚" else "")
                                                    Toast.makeText(ctx, err.ifBlank { "Couldn't send like" }, Toast.LENGTH_SHORT).show()
                                                }
                                            }
                                        },
                                    shape = CircleShape,
                                    color = Color.Black.copy(alpha = 0.48f),
                                    border = androidx.compose.foundation.BorderStroke(
                                        1.dp,
                                        if (isLiked) Color(0xFF25D366).copy(alpha = 0.7f) else Color.White.copy(alpha = 0.22f),
                                    ),
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        AyxIcon(
                                            if (isLiked) Icons.Filled.Favorite else Icons.Filled.FavoriteBorder,
                                            "Like status",
                                            tint = if (isLiked) Color(0xFF25D366) else Color.White,
                                            modifier = Modifier.size(21.dp),
                                        )
                                    }
                                }
                            }
                        }
                    } else {
                        // Admin AyX status: reply text + optional image/video upload + repost
                        if (adminMediaUri != null) {
                            val isVid = (ctx.contentResolver.getType(adminMediaUri!!) ?: "").startsWith("video/")
                            Surface(
                                shape = RoundedCornerShape(14.dp),
                                color = Color.Black.copy(alpha = 0.65f),
                                border = androidx.compose.foundation.BorderStroke(1.dp, Color(0xFF25D366).copy(alpha = 0.5f)),
                            ) {
                                Row(
                                    Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    AyxIcon(if (isVid) Icons.Filled.Videocam else Icons.Filled.Image, null, tint = Color(0xFF25D366), modifier = Modifier.size(16.dp))
                                    Text(if (isVid) "Video ready to send" else "Image ready to send", color = Color.White, style = MaterialTheme.typography.labelMedium)
                                    AyxIcon(Icons.Filled.Close, "Remove", tint = Color.White.copy(alpha = 0.75f), modifier = Modifier.size(16.dp).clickable { adminMediaUri = null })
                                }
                            }
                        }
                        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Surface(
                                modifier = Modifier
                                    .size(46.dp)
                                    .clip(CircleShape)
                                    .clickable(enabled = !adminSending) {
                                        adminMediaPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageAndVideo))
                                    },
                                shape = CircleShape,
                                color = Color.Black.copy(alpha = 0.48f),
                                border = androidx.compose.foundation.BorderStroke(1.dp, Color.White.copy(alpha = 0.22f)),
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    AyxIcon(Icons.Filled.AttachFile, "Attach photo or video", tint = Color.White, modifier = Modifier.size(21.dp))
                                }
                            }
                            if (TextAnimSettings.enabled.value) {
                                AnimatedOutlinedField(replyText, { replyText = it }, placeholderText = "Reply to AyX…", singleLine = true, shape = uiShapeFor(26),
                                    textColor = Color.White, hintColor = Color.White.copy(alpha = 0.6f), accentColor = Color.White,
                                    borderColor = Color.White.copy(alpha = 0.25f), focusedBorderColor = Color.White.copy(alpha = 0.4f),
                                    containerColor = Color.Black.copy(alpha = 0.4f),
                                    modifier = Modifier.weight(1f))
                            } else {
                                OutlinedTextField(replyText, { replyText = it }, placeholder = { Text("Reply to AyX…", color = Color.White.copy(alpha = 0.6f)) }, singleLine = true, shape = uiShapeFor(26),
                                    colors = OutlinedTextFieldDefaults.colors(focusedBorderColor = Color.White.copy(alpha = 0.4f), unfocusedBorderColor = Color.White.copy(alpha = 0.25f),
                                        focusedContainerColor = Color.Black.copy(alpha = 0.4f), unfocusedContainerColor = Color.Black.copy(alpha = 0.4f),
                                        focusedTextColor = Color.White, unfocusedTextColor = Color.White, cursorColor = Color.White),
                                    modifier = Modifier.weight(1f))
                            }
                            if (replyText.isNotBlank() || adminMediaUri != null) {
                                FilledIconButton(
                                    onClick = {
                                        if (adminSending) return@FilledIconButton
                                        val txt = replyText.trim()
                                        val uri = adminMediaUri
                                        adminSending = true
                                        viewerScope.launch {
                                            val res = withContext(Dispatchers.IO) {
                                                AyxSync.sendUserMessage(ctx, txt, kind = "feedback", mediaUri = uri, statusId = st.id, statusText = st.text)
                                            }
                                            adminSending = false
                                            if (res.first) {
                                                replyText = ""
                                                adminMediaUri = null
                                                Toast.makeText(ctx, "✅ Reply sent to AyX", Toast.LENGTH_SHORT).show()
                                            } else {
                                                Toast.makeText(ctx, res.second, Toast.LENGTH_SHORT).show()
                                            }
                                        }
                                    },
                                    enabled = !adminSending,
                                ) {
                                    if (adminSending) CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp, color = Color.White)
                                    else AyxIcon(Icons.AutoMirrored.Filled.Send, "send")
                                }
                            } else {
                                Surface(
                                    modifier = Modifier
                                        .size(46.dp)
                                        .clip(CircleShape)
                                        .clickable {
                                            val snapItem = st
                                            if (!snapItem.deleted) {
                                                repostCaption = snapItem.text
                                                repostTarget = RepostTarget(group.first, "AyX", snapItem, true)
                                            }
                                        },
                                    shape = CircleShape,
                                    color = Color.Black.copy(alpha = 0.48f),
                                    border = androidx.compose.foundation.BorderStroke(1.dp, Color.White.copy(alpha = 0.22f)),
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        AyxIcon(Icons.Filled.Repeat, "Repost status", tint = Color.White, modifier = Modifier.size(21.dp))
                                    }
                                }
                            }
                        }
                    }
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
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 20.dp),
                            shape = uiShapeFor(26),
                            color = dialogBg(),
                            border = androidx.compose.foundation.BorderStroke(1.dp, MaterialTheme.colorScheme.onSurface.copy(alpha = 0.10f)),
                            tonalElevation = 10.dp,
                            shadowElevation = 20.dp,
                        ) {
                            Column(Modifier.fillMaxWidth()) {
                                Row(
                                    Modifier
                                        .fillMaxWidth()
                                        .background(AYX_GREEN.copy(alpha = 0.12f))
                                        .padding(horizontal = 18.dp, vertical = 14.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Surface(
                                        modifier = Modifier.size(40.dp),
                                        shape = CircleShape,
                                        color = AYX_GREEN.copy(alpha = 0.20f),
                                    ) {
                                        Box(contentAlignment = Alignment.Center) {
                                            AyxIcon(Icons.Filled.Repeat, null, tint = AYX_GREEN, modifier = Modifier.size(20.dp))
                                        }
                                    }
                                    Spacer(Modifier.width(12.dp))
                                    Column(Modifier.weight(1f)) {
                                        Text("Repost to My Status", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                                        Text("Posts to your WhatsApp status contacts", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    }
                                    IconButton(enabled = !repostBusy, onClick = { repostTarget = null }) {
                                        AyxIcon(Icons.Filled.Close, "Close")
                                    }
                                }
                                Column(
                                    Modifier.padding(horizontal = 18.dp, vertical = 16.dp),
                                    verticalArrangement = Arrangement.spacedBy(12.dp),
                                ) {
                                    // Visual confirmation card of the exact status snapshot locked on tap
                                    Surface(
                                        shape = uiShapeFor(16),
                                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.36f),
                                        border = androidx.compose.foundation.BorderStroke(1.dp, MaterialTheme.colorScheme.onSurface.copy(alpha = 0.08f)),
                                        modifier = Modifier.fillMaxWidth(),
                                    ) {
                                        Row(
                                            Modifier.padding(12.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                                        ) {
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
                                        placeholder = { Text(if (snapItem.mediaName != null) "Add a caption (optional)…" else "Edit status text…") },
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
                                        OutlinedButton(
                                            enabled = !repostBusy,
                                            onClick = { repostTarget = null },
                                            shape = uiShapeFor(24),
                                            modifier = Modifier.weight(1f).height(46.dp),
                                        ) { Text("Cancel") }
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
                                                        Toast.makeText(ctx, "✅ Reposted to your status", Toast.LENGTH_SHORT).show()
                                                        onRefreshStatuses()
                                                    } else {
                                                        Toast.makeText(ctx, "❌ " + res.second.ifBlank { "Repost failed" }, Toast.LENGTH_SHORT).show()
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
                                            Text(if (repostBusy) "Posting…" else "Repost", fontWeight = FontWeight.Bold)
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
                            tonalElevation = 10.dp,
                            shadowElevation = 20.dp,
                        ) {
                            Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                                    Surface(Modifier.size(40.dp), shape = CircleShape, color = Color(0xFFFF3B30).copy(alpha = 0.15f)) {
                                        Box(contentAlignment = Alignment.Center) {
                                            AyxIcon(Icons.Filled.Delete, null, tint = Color(0xFFFF3B30), modifier = Modifier.size(20.dp))
                                        }
                                    }
                                    Column {
                                        Text("Delete status?", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                                        Text("This deletes it from WhatsApp and WhatsAyX.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    }
                                }
                                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                    OutlinedButton(onClick = { confirmDelete = null }, shape = uiShapeFor(24), modifier = Modifier.weight(1f).height(44.dp)) {
                                        Text("Cancel")
                                    }
                                    Button(
                                        onClick = { confirmDelete = null; onDeleteStatus(id); onClose() },
                                        shape = uiShapeFor(24),
                                        colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFFF3B30), contentColor = Color.White),
                                        modifier = Modifier.weight(1f).height(44.dp),
                                    ) { Text("Delete", fontWeight = FontWeight.Bold) }
                                }
                            }
                        }
                    }
                }
                if (showViewers) StatusViewersSheet(listOfNotNull(st.id).ifEmpty { items.filter { it.mine }.mapNotNull { it.id } }, dpCache, onClose = { showViewers = false })
            }
        }
    }
}


@Composable
private fun ProfileScreen(
    myJid: String?,
    savedName: String,
    savedNote: String,
    dpUploading: Boolean,
    dpVersion: Int,
    dpCache: MutableMap<String, ImageBitmap?>,
    onPickPhoto: () -> Unit,
    onSaveName: (String) -> Unit,
    onSaveNote: (String) -> Unit,
) {
    var name by remember { mutableStateOf(savedName) }
    var noteDraft by remember { mutableStateOf(savedNote) }
    var showNoteDlg by remember { mutableStateOf(false) }
    LaunchedEffect(savedName) {
        if (name.isBlank() && savedName.isNotBlank()) name = savedName
    }
    LaunchedEffect(savedNote) { noteDraft = savedNote }
    val number = myJid?.substringBefore("@")?.let { if (it.isNotEmpty() && it.all(Char::isDigit)) "+$it" else it } ?: ""
    val isDark = MaterialTheme.colorScheme.surface.luminance() < 0.5f
    val noteBubbleBg = if (isDark) Color(0xFF2B2D31) else MaterialTheme.colorScheme.surfaceVariant
    val noteBubbleBorder = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.08f)

    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(20.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        Spacer(Modifier.height(10.dp))
        // Instagram Notes style floating bubble with two trailing thought circles over the DP avatar
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Box(contentAlignment = Alignment.TopCenter) {
                Surface(
                    shape = RoundedCornerShape(22.dp),
                    color = noteBubbleBg,
                    border = androidx.compose.foundation.BorderStroke(1.dp, noteBubbleBorder),
                    shadowElevation = 6.dp,
                    modifier = Modifier
                        .widthIn(min = 96.dp, max = 230.dp)
                        .clip(RoundedCornerShape(22.dp))
                        .clickable { noteDraft = savedNote; showNoteDlg = true },
                ) {
                    Text(
                        text = savedNote.ifBlank { "Note…" },
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = if (savedNote.isNotBlank()) FontWeight.Medium else FontWeight.Normal,
                        color = if (savedNote.isNotBlank()) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.72f),
                        textAlign = TextAlign.Center,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 9.dp),
                    )
                }
            }
            // Thought dots overlapping the top-left of the avatar
            Box(Modifier.width(126.dp).height(12.dp)) {
                Box(
                    Modifier
                        .offset(x = 24.dp, y = (-3).dp)
                        .size(13.dp)
                        .clip(CircleShape)
                        .background(noteBubbleBg)
                        .border(0.75.dp, noteBubbleBorder, CircleShape),
                )
                Box(
                    Modifier
                        .offset(x = 34.dp, y = 7.dp)
                        .size(7.dp)
                        .clip(CircleShape)
                        .background(noteBubbleBg)
                        .border(0.75.dp, noteBubbleBorder, CircleShape),
                )
            }
            Box(contentAlignment = Alignment.BottomEnd) {
                Box(Modifier.size(126.dp).clip(CircleShape).clickable(enabled = !dpUploading) { onPickPhoto() }) {
                    key(myJid, dpVersion) {
                        if (myJid != null) Avatar(myJid, savedName.ifBlank { "Me" }, dpCache, 126.dp, retry = true)
                        else Image(painterResource(R.drawable.ic_default_dp), "no dp", Modifier.size(126.dp).clip(CircleShape), contentScale = ContentScale.Crop)
                    }
                    if (dpUploading) {
                        Box(
                            Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.45f)),
                            contentAlignment = Alignment.Center,
                        ) {
                            CircularProgressIndicator(color = AYX_GREEN, strokeWidth = 3.dp, modifier = Modifier.size(34.dp))
                        }
                    }
                }
                Box(
                    Modifier
                        .size(38.dp)
                        .clip(CircleShape)
                        .background(AYX_GREEN)
                        .border(3.dp, MaterialTheme.colorScheme.surface, CircleShape)
                        .clickable(enabled = !dpUploading) { onPickPhoto() },
                    contentAlignment = Alignment.Center,
                ) {
                    AyxIcon(Icons.Filled.PhotoCamera, "change photo", tint = Color.White, modifier = Modifier.size(19.dp))
                }
            }
        }
        Spacer(Modifier.height(14.dp))
        Text(
            text = savedName.ifBlank { "Your name" },
            style = MaterialTheme.typography.titleLarge,
            fontWeight = FontWeight.Bold,
            color = if (savedName.isNotBlank()) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        Spacer(Modifier.height(6.dp))
        if (number.isNotBlank()) {
            Surface(shape = uiShapeFor(20), color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.40f)) {
                Text(number, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp), color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        Spacer(Modifier.height(22.dp))
        StyledSurface(shape = uiShapeFor(20), color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.34f), modifier = Modifier.fillMaxWidth()) {
            Column(Modifier.padding(16.dp)) {
                Text("DISPLAY NAME", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
                Spacer(Modifier.height(6.dp))
                OutlinedTextField(name, { name = it }, placeholder = { Text("Your name") }, singleLine = true, shape = uiShapeFor(14), modifier = Modifier.fillMaxWidth(),
                    colors = OutlinedTextFieldDefaults.colors(focusedBorderColor = AYX_GREEN, unfocusedBorderColor = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.12f)))
                Text("Shows on your WhatsApp profile.", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(top = 6.dp))
            }
        }
        Spacer(Modifier.height(16.dp))
        val nameChanged = name.trim().isNotBlank() && name.trim() != savedName.trim()
        Button(onClick = { if (name.isNotBlank()) onSaveName(name.trim()) }, enabled = nameChanged, modifier = Modifier.fillMaxWidth().height(50.dp), shape = uiShapeFor(14)) {
            AyxIcon(Icons.Filled.CheckCircle, null, modifier = Modifier.size(18.dp)); Spacer(Modifier.width(8.dp)); Text("Save name")
        }
        Spacer(Modifier.height(12.dp))
        TextButton(onClick = { noteDraft = savedNote; showNoteDlg = true }) {
            AyxIcon(Icons.Filled.Edit, null, modifier = Modifier.size(16.dp), tint = AYX_GREEN)
            Spacer(Modifier.width(6.dp))
            Text(if (savedNote.isBlank()) "Add a note / About" else "Edit note / About", color = AYX_GREEN)
        }
    }

    if (showNoteDlg) {
        Dialog(onDismissRequest = { showNoteDlg = false }, properties = DialogProperties(usePlatformDefaultWidth = false)) {
            Surface(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp),
                shape = uiShapeFor(24),
                color = dialogBg(),
                border = androidx.compose.foundation.BorderStroke(1.dp, MaterialTheme.colorScheme.onSurface.copy(alpha = 0.10f)),
                tonalElevation = 10.dp,
                shadowElevation = 18.dp,
            ) {
                Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        Surface(Modifier.size(38.dp), shape = CircleShape, color = AYX_GREEN.copy(alpha = 0.16f)) {
                            Box(contentAlignment = Alignment.Center) {
                                AyxIcon(Icons.Filled.Edit, null, tint = AYX_GREEN, modifier = Modifier.size(18.dp))
                            }
                        }
                        Column(Modifier.weight(1f)) {
                            Text("Your Note", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                            Text("Syncs to your WhatsApp About", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        Text("${noteDraft.length}/139", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    OutlinedTextField(
                        value = noteDraft,
                        onValueChange = { if (it.length <= 139) noteDraft = it },
                        placeholder = { Text("Share a quick note…") },
                        maxLines = 3,
                        shape = uiShapeFor(16),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = AYX_GREEN,
                            unfocusedBorderColor = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.14f),
                        ),
                        modifier = Modifier.fillMaxWidth(),
                    )
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        if (savedNote.isNotBlank()) {
                            TextButton(onClick = { showNoteDlg = false; onSaveNote("") }) {
                                Text("Clear", color = AYX_RED)
                            }
                        }
                        Spacer(Modifier.weight(1f))
                        TextButton(onClick = { showNoteDlg = false }) { Text("Cancel") }
                        Button(
                            onClick = { showNoteDlg = false; onSaveNote(noteDraft.trim()) },
                            shape = uiShapeFor(20),
                            colors = ButtonDefaults.buttonColors(containerColor = AYX_GREEN, contentColor = Color.White),
                        ) { Text("Save", fontWeight = FontWeight.Bold) }
                    }
                }
            }
        }
    }
}


@Composable
@OptIn(ExperimentalMaterial3Api::class)
private fun MusicSearchSheet(initialQuery: String = "", autoFocus: Boolean = false, onQueryChange: (String) -> Unit = {}, onSelect: (GatewayClient.Song) -> Unit, onClose: () -> Unit) {
    var q by remember { mutableStateOf(initialQuery) }
    val qState = rememberUpdatedState(q)
    var results by remember { mutableStateOf<List<GatewayClient.Song>>(emptyList()) }
    var loading by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf("") }
    var previewUrl by remember { mutableStateOf<String?>(null) }
    val player = remember { MediaPlayer() }
    val lyricsAvail = remember { mutableStateMapOf<String, Boolean>() }
    // Pause the song preview when the app goes to background (user leaves WhatsAyX mid-preview).
    PauseOnBackground(player) { previewUrl = null }
    val searchFocus = remember { FocusRequester() }
    // "Replace song" opens the search directly — focus the field immediately.
    LaunchedEffect(autoFocus) { if (autoFocus) { kotlinx.coroutines.delay(350); runCatching { searchFocus.requestFocus() } } }
    // ---- multi-provider search (JioSaavn full / iTunes preview / Spotify search-only; Deezer removed in v161) ----
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    val musicPrefs = remember { ctx.getSharedPreferences("ayx_music", android.content.Context.MODE_PRIVATE) }
    // v191 favourites: starred songs, persisted in the same "ayx_music"
    // prefs as the provider choice (mirrors its putString pattern).
    // One entry per line, "title|artist" — the same key the picker
    // already uses for song identity. Titles are not sensitive, so
    // plain prefs (not encrypted) is fine.
    fun loadFavourites(): MutableList<Pair<String, String>> =
        (musicPrefs.getString("favourites", "") ?: "").lines()
            .mapNotNull { line -> val i = line.lastIndexOf("|"); if (i > 0) line.substring(0, i) to line.substring(i + 1) else null }
            .toMutableList()
    var favourites by remember { mutableStateOf(loadFavourites()) }
    fun saveFavourites() {
        runCatching { musicPrefs.edit().putString("favourites", favourites.joinToString("\n") { it.first + "|" + it.second }).apply() }
    }
    fun isFav(sg: GatewayClient.Song) = favourites.any { it.first == sg.title && it.second == sg.artist }
    // v192: Saved songs page state (own screen, opened from the icon
    // beside the Spotify chip).
    var showSaved by remember { mutableStateOf(false) }
    // v192: Saved page opens — if Drive is signed in and this phone
    // has no favourites yet, adopt Drive's saved list (first-run
    // restore). A non-empty local list always wins, so a debounced
    // upload can never resurrect a song the user just unstarred.
    LaunchedEffect(showSaved) {
        if (!showSaved) return@LaunchedEffect
        if (favourites.isNotEmpty()) return@LaunchedEffect
        if (GoogleDriveAuth.signedInAccount(ctx) == null) return@LaunchedEffect
        scope.launch {
            val remote = withContext(Dispatchers.IO) { SavedSongsDrive.download(ctx) }
            if (!remote.isNullOrEmpty()) { favourites = remote.toMutableList(); saveFavourites() }
        }
    }
    var provider by remember {
        // A persisted provider that no longer exists (Deezer, removed in
        // v161) must not strand the picker on a dead tab — fall back to JioSaavn.
        val savedProv = musicPrefs.getString("provider", MusicProviders.SAAVN) ?: MusicProviders.SAAVN
        mutableStateOf(if (MusicProviders.PROVIDERS.any { it.first == savedProv }) savedProv else MusicProviders.SAAVN)
    }
    // v162 one-time cleanup: delete the leftover encrypted prefs file that
    // held the removed Spotify Client ID/Secret (free route needs no keys).
    LaunchedEffect(Unit) { MusicProviders.wipeLegacySpotifyKeys(ctx) }
    // Spotify rows carry no audio URL; resolved audio (JioSaavn match → iTunes
    // preview) is cached per song so preview + apply share one resolution.
    val resolvedSongs = remember { mutableStateMapOf<String, GatewayClient.Song>() }
    var resolvingKey by remember { mutableStateOf<String?>(null) }
    // v255: cover-art cache for song rows (URL -> bitmap). No image
    // library in the app — small hand-rolled loader following the
    // dpCache pattern: IO download + decode, memory cache only.
    val coverCache = remember { mutableStateMapOf<String, ImageBitmap?>() }
    suspend fun loadCoverBitmap(url: String): ImageBitmap? = withContext(Dispatchers.IO) {
        runCatching {
            val conn = (java.net.URL(url).openConnection() as java.net.HttpURLConnection).apply {
                connectTimeout = 10_000
                readTimeout = 15_000
                instanceFollowRedirects = true
                setRequestProperty("User-Agent", "Mozilla/5.0 (Linux; Android 14) AppleWebKit/537.36")
            }
            if (conn.responseCode !in 200..299) return@runCatching null
            val out = java.io.ByteArrayOutputStream()
            val buf = ByteArray(16 * 1024)
            var total = 0
            conn.inputStream.use { input ->
                while (true) {
                    val n = input.read(buf)
                    if (n <= 0) break
                    total += n
                    if (total > 2 * 1024 * 1024) return@runCatching null
                    out.write(buf, 0, n)
                }
            }
            val bytes = out.toByteArray()
            BitmapFactory.decodeByteArray(bytes, 0, bytes.size)?.asImageBitmap()
        }.getOrNull()
    }
    // v257: resolved cover URLs for catalog rows (title|artist -> image
    // URL; null = looked up, none found). Bitmaps live in coverCache.
    val coverUrlCache = remember { mutableStateMapOf<String, String?>() }
    // v257: pull-to-refresh state — fresh trending songs + reshuffled
    // Popular order. Standard Material3 pull-to-refresh animation.
    var trending by remember { mutableStateOf<List<GatewayClient.Song>>(emptyList()) }
    var popularOrder by remember { mutableStateOf(PopularSongs.LIST) }
    var isRefreshing by remember { mutableStateOf(false) }
    val pullRefreshState = rememberPullToRefreshState()
    fun doRefresh() {
        if (isRefreshing) return
        isRefreshing = true
        scope.launch {
            if (q.trim().length >= 2) {
                val r = MusicProviders.search(provider, q.trim(), ctx)
                results = r.first; error = r.second
            } else {
                val fresh = runCatching { MusicProviders.getTrendingSongs() }.getOrNull()
                if (!fresh.isNullOrEmpty()) trending = fresh
                else popularOrder = PopularSongs.LIST.shuffled()
            }
            isRefreshing = false
        }
    }
    // v256: resolveFavAudio + toggleFav moved HERE from above the
    // provider declaration — Kotlin local declarations are only
    // visible AFTER their declaration point, so a helper that needs
    // provider + resolvedSongs (and the toggleFav that calls it)
    // must live after those declarations. v255 had them before,
    // which broke the build (unresolved references).
    // v255: effective audio URL for a favourited song — mirrors
    // selectSong's resolution (JioSaavn rows already carry the full
    // track; Spotify resolves it through the JioSaavn matcher),
    // falling back to the row's own URL.
    // v276: iTunes is gone — no more resolveItunesFullAudio branch.
    suspend fun resolveFavAudio(sg: GatewayClient.Song): String? {
        val key = sg.title + "|" + sg.artist
        resolvedSongs[key]?.url?.takeIf { it.isNotBlank() }?.let { return it }
        if (provider == MusicProviders.SAAVN && sg.url.isNotBlank()) return sg.url
        val r = if (provider == MusicProviders.SPOTIFY) MusicProviders.resolveSpotifyAudio(ctx, sg)
            else MusicProviders.resolveFullAudio(ctx, sg)
        return r?.url?.takeIf { it.isNotBlank() } ?: sg.url.takeIf { it.isNotBlank() }
    }
    fun toggleFav(sg: GatewayClient.Song) {
        val wasFav = isFav(sg)
        favourites = if (wasFav) (favourites - (sg.title to sg.artist)).toMutableList()
            else (listOf(sg.title to sg.artist) + favourites).toMutableList()
        saveFavourites()
        // v192: debounced Drive upload of the saved-songs list
        // (silent when Drive is not signed in).
        SavedSongsDrive.onFavouritesChanged(ctx, favourites)
        // v255: favouriting ALSO saves the song audio itself to Drive
        // (AyX Backup folder, "Title - Artist.m4a"). Silent when
        // Drive is not signed in or the audio can't be resolved.
        if (!wasFav) {
            scope.launch(Dispatchers.IO) {
                val url = resolveFavAudio(sg)
                if (!url.isNullOrBlank()) {
                    runCatching { SavedSongsDrive.saveSongAudio(ctx, sg.title, sg.artist, url) }
                }
            }
        }
    }
    fun playPreview(url: String) {
        runCatching {
            player.reset(); player.setDataSource(url)
            player.setOnPreparedListener { p -> if (previewUrl == url) runCatching { p.start() } }
            player.setOnErrorListener { _, _, _ -> previewUrl = null; true }
            player.prepareAsync(); previewUrl = url
        }
    }
    fun previewSong(sg: GatewayClient.Song) {
        val key = sg.title + "|" + sg.artist
        val eff = resolvedSongs[key] ?: sg
        if (eff.url.isNotBlank()) {
            if (previewUrl == eff.url) { runCatching { player.pause() }; previewUrl = null } else playPreview(eff.url)
            return
        }
        if (resolvingKey != null) return
        resolvingKey = key
        scope.launch {
            val r = MusicProviders.resolveSpotifyAudio(ctx, sg)
            resolvingKey = null
            if (r != null) { resolvedSongs[key] = r; playPreview(r.url) }
            else Toast.makeText(ctx, "Couldn't find audio for this song", Toast.LENGTH_LONG).show()
        }
    }
    fun selectSong(sg: GatewayClient.Song) {
        val key = sg.title + "|" + sg.artist
        val cached = resolvedSongs[key]
        if (cached != null) { runCatching { player.stop() }; onSelect(cached); return }
        // JioSaavn rows already carry the full-length song — apply directly.
        if (provider == MusicProviders.SAAVN) { runCatching { player.stop() }; onSelect(sg); return }
        if (resolvingKey != null) return
        resolvingKey = key
        scope.launch {
            // Spotify rows have no audio URL at all; they resolve the
            // FULL song on JioSaavn before applying (v160). Spotify
            // keeps its "couldn't find audio" toast; other rows fall
            // back to applying themselves.
            // v276: iTunes is gone — no more resolveItunesFullAudio.
            val r = if (provider == MusicProviders.SPOTIFY) MusicProviders.resolveSpotifyAudio(ctx, sg)
                    else MusicProviders.resolveFullAudio(ctx, sg)
            resolvingKey = null
            if (r != null) { resolvedSongs[key] = r; runCatching { player.stop() }; onSelect(r) }
            else if (provider == MusicProviders.SPOTIFY) Toast.makeText(ctx, "Couldn't find audio for this song", Toast.LENGTH_LONG).show()
            else { runCatching { player.stop() }; onSelect(sg) }
        }
    }
    // v191: popular + favourite rows carry title+artist only (no audio
    // URL) — resolve them through the EXISTING JioSaavn matcher
    // (resolveFullAudio), the same path iTunes rows use on apply.
    // No new audio pipeline; the provider tab is irrelevant here.
    fun selectCatalogSong(sg: GatewayClient.Song) {
        val key = sg.title + "|" + sg.artist
        val cached = resolvedSongs[key]
        if (cached != null) { runCatching { player.stop() }; onSelect(cached); return }
        if (resolvingKey != null) return
        resolvingKey = key
        scope.launch {
            val r = MusicProviders.resolveFullAudio(ctx, sg)
            resolvingKey = null
            if (r != null) { resolvedSongs[key] = r; runCatching { player.stop() }; onSelect(r) }
            else Toast.makeText(ctx, "Couldn't find audio for this song", Toast.LENGTH_LONG).show()
        }
    }
    // v257: shared cover tile (picker rows + Saved page). The cover
    // photo IS the play/pause control (v255); catalog rows with no
    // artwork resolve it once per title+artist and cache the URL.
    @Composable
    fun CoverTile(sg: GatewayClient.Song) {
        val sKey = sg.title + "|" + sg.artist
        val effUrl = (resolvedSongs[sKey] ?: sg).url
        val isPlaying = previewUrl != null && previewUrl == effUrl
        val coverUrl = sg.image ?: coverUrlCache[sKey]
        if (sg.image.isNullOrBlank() && !coverUrlCache.containsKey(sKey)) {
            LaunchedEffect(sKey) { coverUrlCache[sKey] = MusicProviders.resolveCoverArt(sg.title, sg.artist) }
        }
        val coverBmp = coverUrl?.let { coverCache[it] }
        if (!coverUrl.isNullOrBlank() && !coverCache.containsKey(coverUrl)) {
            LaunchedEffect(coverUrl) { coverCache[coverUrl] = loadCoverBitmap(coverUrl) }
        }
        Box(
            Modifier.size(48.dp)
                .clip(uiShapeFor(8))
                .background(MaterialTheme.colorScheme.surfaceVariant)
                .then(if (isPlaying) Modifier.border(2.dp, IOS_BLUE, uiShapeFor(8)) else Modifier)
                .clickable { previewSong(sg) },
            contentAlignment = Alignment.Center
        ) {
            if (coverBmp != null) {
                Image(coverBmp, contentDescription = "cover", contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
            } else {
                AyxIcon(Icons.Filled.MusicNote, "no cover", tint = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            if (resolvingKey == sKey) {
                CircularProgressIndicator(Modifier.size(18.dp), strokeWidth = 2.dp, color = IOS_BLUE)
            }
        }
    }
    // v191: shared song row. Search rows keep the existing "© lyrics"
    // indicator; popular/favourite rows hide it (their lyrics probe
    // never runs — the probe below still covers search results only).
    // The star toggles the Favourites section; the row tap is the
    // caller's existing select flow, unchanged.
    @Composable
    fun SongRow(sg: GatewayClient.Song, showLyrics: Boolean, onTap: () -> Unit) {
        Row(Modifier.fillMaxWidth().clickable { onTap() }.padding(vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
            val sKey = sg.title + "|" + sg.artist
            val effUrl = (resolvedSongs[sKey] ?: sg).url
            // v255: NO play/pause icon — the cover photo IS the
            // play/pause control (CoverTile). Playing row: blue
            // border + blue title.
            val isPlaying = previewUrl != null && previewUrl == effUrl
            CoverTile(sg)
            Spacer(Modifier.width(10.dp))
            Column(Modifier.weight(1f)) {
                Text(sg.title, maxLines = 1, overflow = TextOverflow.Ellipsis, color = if (isPlaying) IOS_BLUE else Color.Unspecified)
                Text(sg.artist, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            if (showLyrics) {
                when (lyricsAvail[sg.title + "|" + sg.artist]) {
                    true -> Text("© lyrics", color = IOS_BLUE, style = MaterialTheme.typography.labelSmall, modifier = Modifier.padding(end = 4.dp))
                    null -> CircularProgressIndicator(Modifier.size(12.dp), strokeWidth = 1.5.dp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    else -> {}
                }
            }
            IconButton(onClick = { toggleFav(sg) }) {
                AyxIcon(if (isFav(sg)) Icons.Filled.Star else Icons.Filled.StarBorder, "favourite", tint = if (isFav(sg)) IOS_BLUE else MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Text("Use", color = IOS_BLUE, modifier = Modifier.padding(horizontal = 6.dp))
        }
    }
    // v192: Saved songs — its OWN screen (separate Dialog), not another
    // picker section. Lists the ★ favourites; tap a row to use it
    // (same catalog select flow), star button unstarring removes it
    // (and debounced-uploads the new list via toggleFav).
    @Composable
    fun SavedSongsPage() {
        Dialog(onDismissRequest = { showSaved = false }, properties = DialogProperties(usePlatformDefaultWidth = false)) {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.BottomCenter) {
                Surface(shape = RoundedCornerShape(topStart = 26.dp, topEnd = 26.dp), color = dialogBg(),
                    tonalElevation = 3.dp, shadowElevation = 16.dp,
                    modifier = Modifier.fillMaxWidth().fillMaxHeight(0.92f)) {
                    Column(Modifier.fillMaxSize().navigationBarsPadding().padding(horizontal = 14.dp)) {
                        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                            Column(Modifier.weight(1f)) {
                                Text("Saved songs", fontWeight = FontWeight.Bold, style = MaterialTheme.typography.titleMedium)
                                Text("tap a song to use it", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            IconButton(onClick = { showSaved = false }) { AyxIcon(Icons.Filled.Close, "close") }
                        }
                        Spacer(Modifier.height(8.dp))
                        if (favourites.isEmpty()) {
                            Text("No saved songs yet — tap ★ on any song to save it.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(vertical = 8.dp))
                        } else {
                            LazyColumn(Modifier.fillMaxSize()) {
                                items(favourites) { fav ->
                                    val sg = GatewayClient.Song(fav.first, fav.second, null, "", 0)
                                    Row(Modifier.fillMaxWidth().clickable { showSaved = false; selectCatalogSong(sg) }.padding(vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                                        CoverTile(sg)
                                        Spacer(Modifier.width(10.dp))
                                        Column(Modifier.weight(1f)) {
                                            Text(sg.title, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                            Text(sg.artist, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                        }
                                        IconButton(onClick = { toggleFav(sg) }) {
                                            AyxIcon(Icons.Filled.Star, "remove from saved", tint = IOS_BLUE)
                                        }
                                        Text("Use", color = IOS_BLUE, modifier = Modifier.padding(horizontal = 6.dp))
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
    DisposableEffect(Unit) { onDispose { runCatching { player.release() }; onQueryChange(qState.value) } }
    LaunchedEffect(q, provider) {
        val query = q.trim()
        // Spotify search is free-route only inside MusicProviders —
        // no keys, no login, no gate here (v162).
        if (query.length >= 2) { loading = true; delay(450); val r = MusicProviders.search(provider, query, ctx); results = r.first; error = r.second; loading = false }
        else { results = emptyList(); error = ""; loading = false }   // v191: no default search — picker shows Favourites + Popular instead
    }
    // check lyrics availability for the visible songs (cached, throttled)
    // v192-probe (user-approved 2026-10-27): probe with the SAME duration-gated
    // criteria the trimmer fetch uses. The old loose no-duration query could match
    // a different cut, so the badge said yes and the trimmer then said "not found".
    LaunchedEffect(results) {
        for (sg in results.take(14)) {
            val key = sg.title + "|" + sg.artist
            if (!lyricsAvail.containsKey(key)) {
                // LyricsCache first — no network for songs already fetched.
                // No usable duration: never badge on an un-gated loose query.
                lyricsAvail[key] = if (sg.durationSec > 0) {
                    LyricsCache.get(sg.title, sg.artist, sg.durationSec)?.isNotEmpty()
                        ?: runCatching { GatewayClient.getLyrics(sg.title, sg.artist, sg.durationSec).isNotEmpty() }.getOrDefault(false)
                } else {
                    false
                }
                delay(60)
            }
        }
    }
    // Full-screen bottom sheet. Back dismisses (Dialog). Swipe DOWN on the handle dismisses → reveals the editor.
    Dialog(onDismissRequest = { runCatching { player.stop() }; onClose() }, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.BottomCenter) {
            Surface(shape = RoundedCornerShape(topStart = 26.dp, topEnd = 26.dp), color = dialogBg(),
                tonalElevation = 3.dp, shadowElevation = 16.dp,
                modifier = Modifier.fillMaxWidth().fillMaxHeight(0.92f)) {
                Column(Modifier.fillMaxSize().navigationBarsPadding().padding(horizontal = 14.dp)) {
                    // drag handle + title — swipe DOWN here to close
                    Column(Modifier.fillMaxWidth().pointerInput(Unit) {
                        var acc = 0f
                        detectVerticalDragGestures(onDragEnd = { if (acc > 120f) { runCatching { player.stop() }; onClose() }; acc = 0f }) { _, dy -> acc += dy }
                    }) {
                        Box(Modifier.fillMaxWidth().padding(vertical = 10.dp), contentAlignment = Alignment.Center) {
                            Box(Modifier.size(width = 42.dp, height = 5.dp).clip(uiShapeFor(3)).background(MaterialTheme.colorScheme.onSurface.copy(alpha = 0.25f)))
                        }
                        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                            Column(Modifier.weight(1f)) {
                                Text("Add music", fontWeight = FontWeight.Bold, style = MaterialTheme.typography.titleMedium)
                                Text("tap cover to preview, tap song to use", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            IconButton(onClick = { runCatching { player.stop() }; onClose() }) { AyxIcon(Icons.Filled.Close, "close") }
                        }
                        Spacer(Modifier.height(8.dp))
                        // Provider selector — persisted; results below always come from the picked provider.
                        Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            MusicProviders.PROVIDERS.forEach { p ->
                                FilterChip(selected = provider == p.first, onClick = {
                                    if (provider != p.first) {
                                        provider = p.first
                                        runCatching { musicPrefs.edit().putString("provider", p.first).apply() }
                                        runCatching { player.stop() }; previewUrl = null
                                    }
                                }, label = { Text(p.second) })
                            }
                            // v192: saved-songs page (own screen) — icon beside the Spotify chip.
                            IconButton(onClick = { showSaved = true }) { AyxIcon(Icons.Filled.Bookmark, "Saved songs", tint = MaterialTheme.colorScheme.primary) }
                        }
                        Spacer(Modifier.height(8.dp))
                        OutlinedTextField(q, { q = it }, placeholder = { Text("Search songs…") }, leadingIcon = { AyxIcon(Icons.Filled.Search, null) }, singleLine = true, shape = uiShapeFor(16), modifier = Modifier.fillMaxWidth().focusRequester(searchFocus))
                        if (provider == MusicProviders.SPOTIFY) {
                            Text("Spotify search is free — songs are matched to audio on JioSaavn.",
                                style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(vertical = 8.dp))
                        }
                        if (loading) LinearProgressIndicator(Modifier.fillMaxWidth().padding(top = 6.dp))
                        // v161: a failed search shows its REAL reason in EVERY
                        // state — the Suggested (default) list used to fail
                        // silently, so a broken provider (e.g. Spotify's
                        // rate limit) looked like a dead, empty tab.
                        if (!loading && results.isEmpty() && error.isNotBlank()) {
                            Text("No songs (" + error.take(120) + ")", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error, modifier = Modifier.padding(vertical = 8.dp))
                        } else if (!loading && results.isEmpty() && q.trim().length >= 2) {
                            Text("No results", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error, modifier = Modifier.padding(vertical = 8.dp))
                        }
                    }
                    Spacer(Modifier.height(6.dp))
                    // v257: pull down to refresh — standard Material3
                    // pull-to-refresh animation; refresh brings new
                    // songs (search re-runs, or fresh Trending).
                    PullToRefreshBox(
                        isRefreshing = isRefreshing,
                        onRefresh = { doRefresh() },
                        state = pullRefreshState,
                        modifier = Modifier.fillMaxSize()
                    ) {
                        LazyColumn(Modifier.fillMaxSize()) {
                            if (q.trim().length < 2) {
                                // v257: fresh trending songs (from the
                                // last pull-to-refresh) on top, then the
                                // Popular list. Favourites live only in
                                // the Saved page (bookmark icon).
                                if (trending.isNotEmpty()) {
                                    item { Text("Trending", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary, modifier = Modifier.padding(top = 8.dp, start = 2.dp)) }
                                    items(trending) { sg ->
                                        SongRow(sg, showLyrics = false, onTap = { runCatching { player.stop() }; onSelect(sg) })
                                    }
                                }
                                item { Text("Popular", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary, modifier = Modifier.padding(top = 8.dp, start = 2.dp)) }
                                items(popularOrder) { entry ->
                                    val sg = GatewayClient.Song(entry.first, entry.second, null, "", 0)
                                    SongRow(sg, showLyrics = false, onTap = { selectCatalogSong(sg) })
                                }
                            } else {
                                itemsIndexed(results) { _, sg ->
                                    SongRow(sg, showLyrics = true, onTap = { selectSong(sg) })
                                }
                            }
                        }
                    }
            }
        }
    }
    }
    // v192: Saved songs page renders above the picker while open.
    if (showSaved) SavedSongsPage()
}

// v272: REAL waveform amplitudes — decodes the audio file (MediaExtractor
// + MediaCodec) and returns RMS per bucket, normalized to 0.18..1. Runs
// off the UI thread with a 20s guard; ANY failure returns null and the
// trimmer keeps the seeded fallback bars, so a bad URL can never break
// trimming. Codec/extractor are always released (try/finally).
private suspend fun ayxWaveformBars(url: String, count: Int): FloatArray? = withContext(Dispatchers.IO) {
    var extractor: android.media.MediaExtractor? = null
    var codec: android.media.MediaCodec? = null
    try {
        extractor = android.media.MediaExtractor()
        extractor.setDataSource(url)
        var track = -1
        var format: android.media.MediaFormat? = null
        for (i in 0 until extractor.trackCount) {
            val f = extractor.getTrackFormat(i)
            if ((f.getString(android.media.MediaFormat.KEY_MIME) ?: "").startsWith("audio/")) { track = i; format = f; break }
        }
        if (track < 0 || format == null) return@withContext null
        val mime = format.getString(android.media.MediaFormat.KEY_MIME) ?: return@withContext null
        val durationUs = try { format.getLong(android.media.MediaFormat.KEY_DURATION) } catch (_: Exception) { 0L }
        if (durationUs <= 0L) return@withContext null
        extractor.selectTrack(track)
        codec = android.media.MediaCodec.createDecoderByType(mime)
        codec.configure(format, null, null, 0)
        codec.start()
        val buckets = DoubleArray(count)
        val bucketSamples = LongArray(count)
        val info = android.media.MediaCodec.BufferInfo()
        val deadline = android.os.SystemClock.uptimeMillis() + 20000L
        var inputEos = false
        var outputEos = false
        while (!outputEos && android.os.SystemClock.uptimeMillis() < deadline) {
            if (!inputEos) {
                val inIdx = codec.dequeueInputBuffer(10000L)
                if (inIdx >= 0) {
                    val inBuf = codec.getInputBuffer(inIdx)
                    if (inBuf == null) { codec.queueInputBuffer(inIdx, 0, 0, 0, android.media.MediaCodec.BUFFER_FLAG_END_OF_STREAM); inputEos = true }
                    else {
                        val n = extractor.readSampleData(inBuf, 0)
                        if (n < 0) { codec.queueInputBuffer(inIdx, 0, 0, 0, android.media.MediaCodec.BUFFER_FLAG_END_OF_STREAM); inputEos = true }
                        else { codec.queueInputBuffer(inIdx, 0, n, extractor.sampleTime, 0); extractor.advance() }
                    }
                }
            }
            val outIdx = codec.dequeueOutputBuffer(info, 10000L)
            if (outIdx >= 0) {
                val outBuf = codec.getOutputBuffer(outIdx)
                if (outBuf != null && info.size > 0) {
                    val bi = ((info.presentationTimeUs.toDouble() / durationUs) * count).toInt().coerceIn(0, count - 1)
                    outBuf.order(java.nio.ByteOrder.LITTLE_ENDIAN)
                    val samples = info.size / 2
                    var sum = 0.0
                    var s = 0
                    while (s < samples) {
                        val v = outBuf.getShort(info.offset + s * 2).toDouble() / 32768.0
                        sum += v * v
                        s++
                    }
                    buckets[bi] += sum
                    bucketSamples[bi] += samples.toLong()
                }
                codec.releaseOutputBuffer(outIdx, false)
                if (info.flags and android.media.MediaCodec.BUFFER_FLAG_END_OF_STREAM != 0) outputEos = true
            }
        }
        if (bucketSamples.sum() == 0L) return@withContext null
        val rms = DoubleArray(count) { i -> if (bucketSamples[i] > 0) kotlin.math.sqrt(buckets[i] / bucketSamples[i]) else 0.0 }
        val peak = rms.maxOrNull() ?: 0.0
        if (peak <= 0.0) return@withContext null
        FloatArray(count) { i -> (0.18f + 0.82f * (rms[i] / peak)).toFloat().coerceIn(0.12f, 1f) }
    } catch (_: Exception) {
        null
    } finally {
        runCatching { codec?.stop() }
        runCatching { codec?.release() }
        runCatching { extractor?.release() }
    }
}

@Composable
private fun AudioTrimmer(song: GatewayClient.Song, initialStart: Long = 0L, initialEnd: Long = 0L, onDone: (Long, Long, List<Pair<Long, String>>) -> Unit, onCancel: () -> Unit) {
    val player = remember { MediaPlayer() }
    val scope = rememberCoroutineScope()
    var durationMs by remember { mutableStateOf(0L) }
    var ready by remember { mutableStateOf(false) }
    var startMs by remember { mutableStateOf(initialStart) }
    var endMs by remember { mutableStateOf(if (initialEnd > initialStart) initialEnd else 15000L) }
    var posMs by remember { mutableStateOf(0L) }
    var playing by remember { mutableStateOf(false) }
    // Pause the preview when the app goes to background (user leaves WhatsAyX mid-preview).
    PauseOnBackground(player) { playing = false }
    var lyrics by remember { mutableStateOf<List<Pair<Long, String>>>(emptyList()) }
    var lyricsLoaded by remember { mutableStateOf(false) }
    var lyricsAttempt by remember { mutableStateOf(0) }
    // v166: the duration the current lyrics were fetched with. Starts at the
    // catalog METADATA duration (fast first paint); the refresh effect below
    // swaps in the MEASURED file duration once the player is prepared. Since
    // v160 the applied song can be another catalog's file (chimera copy in
    // MusicProviders), whose nominal metadata duration sits 1–2s off the real
    // file — inside the rescale's >=3s dead zone, so drift went uncorrected.
    // Feeding the true duration makes the gateway pick the lrclib release
    // that matches the actual file. (The getLyrics machinery itself is
    // unchanged — it always accepted a duration; it now receives the true one.)
    var lyricsFetchDurSec by remember { mutableStateOf(song.durationSec) }
    var manualOpen by remember { mutableStateOf(false) }
    // v272: the waveform is REAL now — decoded amplitudes from the file
    // (ayxWaveformBars); the seeded random bars are only the first-paint
    // fallback until the decode lands.
    val fakeBars = remember(song.url) { val r = java.util.Random(song.url.hashCode().toLong()); FloatArray(64) { 0.22f + r.nextFloat() * 0.78f } }
    var realBars by remember { mutableStateOf<FloatArray?>(null) }
    LaunchedEffect(song.url) {
        realBars = null
        realBars = ayxWaveformBars(song.url, 64)
    }
    val bars = realBars ?: fakeBars
    DisposableEffect(Unit) {
        runCatching {
            player.setDataSource(song.url)
            player.setOnPreparedListener { durationMs = it.duration.toLong().coerceAtLeast(1000L); startMs = initialStart.coerceIn(0L, (durationMs - 1000L).coerceAtLeast(0L)); endMs = (if (initialEnd > initialStart) minOf(initialEnd, durationMs) else minOf(15000L, durationMs)).coerceIn(startMs + 500L, durationMs); ready = true }
            player.setOnCompletionListener { playing = false }
            player.setOnErrorListener { _, _, _ -> true }
            player.prepareAsync()
        }
        onDispose { runCatching { player.release() } }
    }
    LaunchedEffect(lyricsAttempt, lyricsFetchDurSec) {
        // Silent refresh: while a better-keyed fetch is in flight, keep the
        // current lines on screen (spinner only when there is nothing yet);
        // the new list replaces them the moment it lands.
        if (lyrics.isEmpty()) lyricsLoaded = false
        // Cached lyrics: re-selecting an already-fetched song (e.g. tapping
        // "replace" and picking the same song) loads instantly — no spinner,
        // no refetch. A different song misses the cache and fetches normally.
        val fetchedLyrics = getCachedLyrics(song.title, song.artist, lyricsFetchDurSec)
        // v172: an empty result must never WIPE lyrics already on screen.
        // The v166 measured-duration refresh re-runs this effect with a
        // different duration key, and that pick can come back empty for a
        // song whose first fetch succeeded (the gateway ranks candidates
        // by closest duration and can land on a lyrics-less one) — the old
        // unconditional assignment blanked the list to "Lyrics not found"
        // and handed EMPTY lyrics to the editor on Done, even though the
        // picker had shown "© lyrics" for the song. A non-empty refresh
        // still swaps in (better sync); an empty one keeps what is shown.
        if (fetchedLyrics.isNotEmpty() || lyrics.isEmpty()) lyrics = fetchedLyrics
        lyricsLoaded = true
    }
    // v166: ONE measured-duration lyrics refresh per song load. Fires only
    // once the player is prepared; if prepare fails (ready never set,
    // durationMs stays 0) the metadata-duration fetch above simply stands —
    // exactly the pre-v166 behavior. The >=1s gap requirement against the
    // duration the current lyrics were fetched with prevents a refetch when
    // the metadata was already right, and because lyricsFetchDurSec is then
    // equal to the measured value, this can never fire twice for one load.
    LaunchedEffect(ready) {
        if (!ready) return@LaunchedEffect
        val measuredSec = (durationMs / 1000L).toInt()
        if (measuredSec > 0 && kotlin.math.abs(measuredSec - lyricsFetchDurSec) >= 1) lyricsFetchDurSec = measuredSec
    }
    LaunchedEffect(playing) {
        while (playing) {
            posMs = runCatching { player.currentPosition.toLong() }.getOrDefault(posMs)
            if (posMs >= endMs) { runCatching { player.seekTo(startMs.toInt()) }; posMs = startMs }
            delay(80)
        }
    }
    // Karaoke shows re-anchored lyrics so the highlighted line matches the audio actually
    // playing (untimed lyrics are fabricated from song start; playback starts at startMs).
    val karaokeLyrics = remember(lyrics, startMs) { reanchorUntimedLyrics(lyrics, startMs) }
    val curLyric = karaokeLyrics.indexOfLast { it.first <= posMs }
    Dialog(onDismissRequest = onCancel, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        // v273: the trimmer sits on a soft vertical gradient instead of a
        // flat black slab.
        Surface(Modifier.fillMaxSize().background(Brush.verticalGradient(listOf(Color(0xFF1C1C22), Color(0xFF0A0A0A), Color(0xFF0A0A0A)))), color = Color.Transparent) {
            Column(Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding().padding(16.dp)) {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    IconButton(onClick = onCancel) { AyxIcon(Icons.Filled.Close, "close", tint = Color.White) }
                    Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(song.title, color = Color.White, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Text(song.artist, color = Color.White.copy(alpha = 0.6f), style = MaterialTheme.typography.labelSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                    TextButton(onClick = { runCatching { player.stop() }; onDone(startMs, endMs, reanchorUntimedLyrics(lyrics, startMs)) }, enabled = ready) { Text("Done", color = IOS_BLUE, fontWeight = FontWeight.Bold) }
                }
                Box(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                    if (!lyricsLoaded) CircularProgressIndicator(color = Color.White)
                    else if (lyrics.isEmpty()) Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.padding(horizontal = 16.dp)) {
                        Text("Lyrics not found", color = Color.White.copy(alpha = 0.85f), fontWeight = FontWeight.Bold, style = MaterialTheme.typography.titleMedium)
                        Spacer(Modifier.height(4.dp))
                        Text("The lyrics provider has no lyrics for this song.", color = Color.White.copy(alpha = 0.5f), style = MaterialTheme.typography.labelSmall, textAlign = TextAlign.Center)
                        Spacer(Modifier.height(10.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            TextButton(onClick = { lyricsAttempt++ }) { Text("Retry", color = IOS_BLUE) }
                            TextButton(onClick = { manualOpen = true }) { Text("Enter lyrics manually", color = IOS_BLUE) }
                        }
                    }
                    else Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        for (off in -2..2) {
                            val idx = curLyric + off
                            if (idx in karaokeLyrics.indices) Text(karaokeLyrics[idx].second,
                                color = if (off == 0) Color.White else Color.White.copy(alpha = 0.3f),
                                fontWeight = if (off == 0) FontWeight.Bold else FontWeight.Normal,
                                style = if (off == 0) MaterialTheme.typography.titleLarge else MaterialTheme.typography.bodyMedium,
                                textAlign = TextAlign.Center, maxLines = 2, overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.padding(vertical = 5.dp, horizontal = 8.dp))
                        }
                    }
                }
                Row(Modifier.fillMaxWidth().padding(vertical = 6.dp), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    IconButton(onClick = { if (playing) { runCatching { player.pause() }; playing = false } else runCatching { player.seekTo(startMs.toInt()); posMs = startMs; player.start(); playing = true } }, enabled = ready) {
                        AyxIcon(if (playing) Icons.Filled.Pause else Icons.Filled.PlayArrow, "play", tint = IOS_BLUE)
                    }
                    Text(fmtMs(posMs) + " / " + fmtMs(durationMs), color = Color.White, style = MaterialTheme.typography.labelMedium)
                }
                // v272: edge handles ON — the song trimmer can resize the
                // window from its edges now, not just slide it around.
                WaveformTrimmer(bars, durationMs, startMs, endMs, posMs, edgeHandles = true) { ns, ne ->
                    startMs = ns; endMs = ne
                    // The preview FOLLOWS the window the moment it moves:
                    // seek the player onto the new window start and put
                    // the playhead there with it — playing or paused.
                    // (Before this, the player kept sounding from
                    // wherever it happened to be: a window dragged ahead
                    // of the playhead played out-of-window audio until
                    // it drifted past the end, and the new trim point
                    // only took effect after a manual pause→play cycle
                    // — the user's report.) The poll loop above still
                    // loops playback inside the window at its end.
                    if (ready) { runCatching { player.seekTo(ns.toInt()) }; posMs = ns }
                }
                Spacer(Modifier.height(12.dp))
                if (durationMs > 6000L) {
                    val selLen = (endMs - startMs).coerceIn(1000L, durationMs)
                    val maxLen = minOf(60000L, durationMs)
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        Text("Length", color = Color.White.copy(alpha = 0.7f), style = MaterialTheme.typography.labelMedium)
                        Slider(value = selLen.toFloat().coerceIn(5000f, maxLen.toFloat()), onValueChange = { nl ->
                            val newLen = nl.toLong().coerceIn(5000L, maxLen)
                            endMs = (startMs + newLen).coerceAtMost(durationMs)
                            if (endMs - startMs < newLen) startMs = (endMs - newLen).coerceAtLeast(0L)
                            // Same follow rule as the waveform: a length
                            // change can move the window start, and the
                            // preview/playhead goes with it immediately.
                            if (ready) { runCatching { player.seekTo(startMs.toInt()) }; posMs = startMs }
                        }, valueRange = 5000f..maxLen.toFloat(), modifier = Modifier.weight(1f).padding(horizontal = 10.dp),
                        colors = SliderDefaults.colors(thumbColor = IOS_BLUE, activeTrackColor = IOS_BLUE, inactiveTrackColor = Color.White.copy(alpha = 0.25f)))
                        Text(fmtMs(selLen), color = Color.White, style = MaterialTheme.typography.labelMedium)
                    }
                }
                Text(fmtMs(startMs) + "  →  " + fmtMs(endMs) + "   •   drag edges to trim, swipe to move", color = Color.White.copy(alpha = 0.55f), style = MaterialTheme.typography.labelSmall, modifier = Modifier.padding(top = 4.dp))
            }
        }
        if (manualOpen) ManualLyricsDialog(
            onDone = { lines ->
                val base = lines.mapIndexed { i, s -> (i * 4000L) to s }
                lyrics = base
                // Manually entered Devanagari is romanized too (best effort, never blocks).
                scope.launch { lyrics = romanizeLyricPairs(base) }
                manualOpen = false
            },
            onCancel = { manualOpen = false })
    }
}

/**
 * WhatsApp-style VIDEO trimmer: filmstrip of real frame thumbnails, two
 * draggable edge handles, dimmed unselected regions, moving playhead.
 * Replaces the waveform UI for VIDEO only (the song trimmer keeps the
 * waveform). Trim semantics are unchanged — [onChange] reports start/end ms
 * exactly like the waveform did, and the send-time trim is untouched.
 *
 * Gesture model (rewritten after device testing of the first version):
 * the drag target is chosen from the EXACT down position and the down is
 * consumed immediately, so (a) no touch-slop offset can mis-pick a handle,
 * (b) the parent column's vertical scroll can never steal a mixed-axis drag,
 * and (c) values track the finger 1:1 from the TOTAL displacement since the
 * down — no per-event deltas to lose or truncate. The container carries
 * [systemGestureExclusion] so an edge-starting handle drag is never stolen
 * by Android's gesture-navigation Back. [onScrubChange] tells the host a
 * drag is live so its playback loop doesn't fight the seek targets.
 */
@Composable
private fun VideoFilmstripTrimmer(
    ctx: android.content.Context,
    uri: Uri,
    durationMs: Long,
    startMs: Long,
    endMs: Long,
    posMs: Long,
    onChange: (Long, Long) -> Unit,
    onSeek: (Long) -> Unit,
    onScrubChange: (Boolean) -> Unit = {},
) {
    // Frame thumbnails spread across the whole duration, decoded once per
    // video on IO (MediaMetadataRetriever is slow — never on the UI thread).
    val frames = remember(uri, durationMs) { mutableStateOf<List<ImageBitmap>>(emptyList()) }
    LaunchedEffect(uri, durationMs) {
        if (durationMs <= 0L) return@LaunchedEffect
        val list = withContext(Dispatchers.IO) {
            runCatching {
                val mmr = MediaMetadataRetriever()
                try {
                    mmr.setDataSource(ctx, uri)
                    val n = 14
                    val out = ArrayList<ImageBitmap>(n)
                    for (i in 0 until n) {
                        val tUs = durationMs * 1000L * i / (n - 1)
                        val f = mmr.getFrameAtTime(tUs, MediaMetadataRetriever.OPTION_CLOSEST_SYNC)
                        if (f != null) {
                            val targetW = 120
                            val targetH = (targetW * f.height / f.width.coerceAtLeast(1)).coerceIn(40, 200)
                            out.add(android.graphics.Bitmap.createScaledBitmap(f, targetW, targetH, false).asImageBitmap())
                        }
                    }
                    out
                } finally { runCatching { mmr.release() } }
            }.getOrDefault(emptyList())
        }
        frames.value = list
    }
    val curStart by rememberUpdatedState(startMs)
    val curEnd by rememberUpdatedState(endMs)
    val curChange by rememberUpdatedState(onChange)
    val curSeek by rememberUpdatedState(onSeek)
    val curScrub by rememberUpdatedState(onScrubChange)
    val grabPx = with(LocalDensity.current) { 24.dp.toPx() }
    // systemGestureExclusion: the strip's bounds are excluded from Android's
    // edge gesture zones — dragging a handle that sits at the screen edge can
    // no longer be hijacked into a Back navigation.
    Box(Modifier.fillMaxWidth().height(72.dp).systemGestureExclusion().clip(RoundedCornerShape(10.dp)).background(Color(0xFF1C1C1E))) {
        // Filmstrip of real frames.
        Row(Modifier.fillMaxSize()) {
            val fs = frames.value
            if (fs.isEmpty()) {
                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Text("Loading frames…", color = Color.White.copy(alpha = 0.6f), style = MaterialTheme.typography.labelSmall)
                }
            } else {
                fs.forEach { img -> Image(img, null, Modifier.weight(1f).fillMaxSize(), contentScale = ContentScale.Crop) }
            }
        }
        // Overlay: dimmed unselected regions, selection frame + white grip
        // handles, moving playhead — plus ALL drag handling. Target picking
        // uses the exact down position: within the grab zone of an edge =
        // resize that edge (nearer edge wins when both are in range); anywhere
        // else (inside OR outside the selection) = move the whole window by
        // the finger delta — no dead zones anywhere on the strip.
        Canvas(Modifier.fillMaxSize().pointerInput(uri, durationMs) {
            val w = size.width.toFloat().coerceAtLeast(1f)
            if (durationMs <= 0L) return@pointerInput
            awaitEachGesture {
                val down = awaitFirstDown(requireUnconsumed = false)
                val startX = curStart.toFloat() / durationMs * w
                val endX = curEnd.toFloat() / durationMs * w
                val dStart = kotlin.math.abs(down.position.x - startX)
                val dEnd = kotlin.math.abs(down.position.x - endX)
                val mode = when {
                    dStart <= grabPx && dStart <= dEnd -> 1   // left edge
                    dEnd <= grabPx -> 2                        // right edge
                    else -> 3                                  // move window
                }
                // Claim the gesture NOW: every change from here on is consumed,
                // so the parent vertical scroll (and any other ancestor handler)
                // can never take this drag over mid-flight.
                down.consume()
                val startAtDown = curStart
                val endAtDown = curEnd
                val downX: Float = down.position.x
                val minLen = 1000L
                curScrub(true)
                try {
                    while (true) {
                        val event = awaitPointerEvent()
                        val change = event.changes.firstOrNull { it.id == down.id } ?: break
                        if (change.previousPressed && !change.pressed) { change.consume(); break }  // up or canceled (inlined changedToUpOrCanceled — that import does not resolve on this classpath)
                        val totalDx: Float = change.position.x - downX
                        if (totalDx != 0f) {
                            change.consume()
                            // 1:1 mapping from TOTAL displacement — immune to
                            // dropped/coalesced events and per-event truncation.
                            val dMs: Long = (totalDx / w * durationMs).toLong()
                            when (mode) {
                                1 -> { val ns = (startAtDown + dMs).coerceIn(0L, (endAtDown - minLen).coerceAtLeast(0L)); curChange(ns, endAtDown); curSeek(ns) }
                                // Seek a hair BEFORE the end: landing exactly on it
                                // (or on the media end) reads as "window finished"
                                // to the player and yanks the preview back mid-drag.
                                2 -> { val ne = (endAtDown + dMs).coerceIn((startAtDown + minLen).coerceAtMost(durationMs), durationMs); curChange(startAtDown, ne); curSeek((ne - 400L).coerceAtLeast(startAtDown)) }
                                else -> { val len = (endAtDown - startAtDown).coerceAtLeast(minLen); val ns = (startAtDown + dMs).coerceIn(0L, (durationMs - len).coerceAtLeast(0L)); curChange(ns, ns + len); curSeek(ns) }
                            }
                        }
                    }
                } finally {
                    curScrub(false)
                }
            }
        }) {
            if (durationMs > 0) {
                val selStartX = startMs.toFloat() / durationMs * size.width
                val selEndX = endMs.toFloat() / durationMs * size.width
                drawRect(Color.Black.copy(alpha = 0.55f), topLeft = Offset(0f, 0f), size = Size(selStartX.coerceAtLeast(0f), size.height))
                drawRect(Color.Black.copy(alpha = 0.55f), topLeft = Offset(selEndX, 0f), size = Size((size.width - selEndX).coerceAtLeast(0f), size.height))
                drawRoundRect(Color.White, topLeft = Offset(selStartX, 0f), size = Size((selEndX - selStartX).coerceAtLeast(2f), size.height), cornerRadius = CornerRadius(10f, 10f), style = Stroke(width = 3f))
                val hw = 14f
                for (hx in listOf(selStartX, selEndX)) {
                    drawRoundRect(Color.White, topLeft = Offset(hx - hw / 2f, 0f), size = Size(hw, size.height), cornerRadius = CornerRadius(7f, 7f))
                    for (dy in listOf(0.38f, 0.5f, 0.62f)) drawCircle(Color(0xFF1C1C1E), radius = 2.4f, center = Offset(hx, size.height * dy))
                }
                if (posMs in 0..durationMs) {
                    val px = posMs.toFloat() / durationMs * size.width
                    drawRect(Color.White, topLeft = Offset(px - 1.5f, 0f), size = Size(3f, size.height))
                }
            }
        }
    }
}

@Composable
private fun WaveformTrimmer(bars: FloatArray, durationMs: Long, startMs: Long, endMs: Long, posMs: Long, edgeHandles: Boolean = false, onChange: (Long, Long) -> Unit) {
    val selLen = (endMs - startMs).coerceAtLeast(1000L)
    val curStart by rememberUpdatedState(startMs)
    val curLen by rememberUpdatedState(selLen)
    val grabPx = with(LocalDensity.current) { 30.dp.toPx() }
    Column(Modifier.fillMaxWidth()) {
        Canvas(Modifier.fillMaxWidth().height(88.dp).clip(RoundedCornerShape(14.dp)).background(Color(0xFF1C1C1E)).pointerInput(durationMs, edgeHandles) {
            val w = size.width.toFloat().coerceAtLeast(1f)
            var accS = 0L
            var accE = 0L
            var mode = 0   // 0 = move whole window, 1 = drag LEFT edge, 2 = drag RIGHT edge
            detectHorizontalDragGestures(
                onDragStart = { off ->
                    accS = curStart; accE = curStart + curLen; mode = 0
                    if (edgeHandles && durationMs > 0) {
                        val sx = curStart.toFloat() / durationMs * w
                        val ex = (curStart + curLen).toFloat() / durationMs * w
                        mode = when {
                            kotlin.math.abs(off.x - sx) <= grabPx -> 1
                            kotlin.math.abs(off.x - ex) <= grabPx -> 2
                            else -> 0
                        }
                    }
                },
                onHorizontalDrag = { _, dragAmount ->
                    if (durationMs <= 0) return@detectHorizontalDragGestures
                    val dMs = (dragAmount / w * durationMs).toLong()
                    val minLen = 1000L
                    when (mode) {
                        1 -> { accS = (accS + dMs).coerceIn(0L, (accE - minLen).coerceAtLeast(0L)); onChange(accS, accE) }
                        2 -> { accE = (accE + dMs).coerceIn((accS + minLen).coerceAtMost(durationMs), durationMs); onChange(accS, accE) }
                        else -> {
                            val len = (accE - accS).coerceAtLeast(minLen)
                            accS = (accS + dMs).coerceIn(0L, (durationMs - len).coerceAtLeast(0L))
                            accE = accS + len
                            onChange(accS, accE)
                        }
                    }
                }
            )
        }) {
            val n = bars.size
            val barW = size.width / n
            val selStartX = if (durationMs > 0) startMs.toFloat() / durationMs * size.width else 0f
            val selEndX = if (durationMs > 0) endMs.toFloat() / durationMs * size.width else size.width
            // Instagram-style: GREY bars outside, BRIGHT WHITE bars inside the window.
            for (i in 0 until n) {
                val bx = i * barW
                val h = bars[i] * size.height
                val inSel = bx + barW / 2 in selStartX..selEndX
                drawRoundRect(if (inSel) Color.White else Color(0xFF8E8E93),
                    topLeft = androidx.compose.ui.geometry.Offset(bx + 1f, (size.height - h) / 2f),
                    size = androidx.compose.ui.geometry.Size((barW - 2f).coerceAtLeast(1f), h),
                    cornerRadius = CornerRadius(3f, 3f))
            }
            // Dim outside the selection.
            drawRect(Color.Black.copy(alpha = 0.45f), topLeft = androidx.compose.ui.geometry.Offset(0f, 0f), size = androidx.compose.ui.geometry.Size(selStartX.coerceAtLeast(0f), size.height))
            drawRect(Color.Black.copy(alpha = 0.45f), topLeft = androidx.compose.ui.geometry.Offset(selEndX, 0f), size = androidx.compose.ui.geometry.Size((size.width - selEndX).coerceAtLeast(0f), size.height))
            // Rounded selection window: WHITE border, subtle white fill.
            // V3 (edgeHandles): LEFT and RIGHT edges are draggable handles (the selection itself sets the length);
            // otherwise the window has a fixed length and you swipe the waveform to move it.
            drawRoundRect(Color.White.copy(alpha = 0.08f), topLeft = androidx.compose.ui.geometry.Offset(selStartX, 0f),
                size = androidx.compose.ui.geometry.Size((selEndX - selStartX).coerceAtLeast(2f), size.height), cornerRadius = CornerRadius(14f, 14f))
            drawRoundRect(Color.White, topLeft = androidx.compose.ui.geometry.Offset(selStartX, 0f),
                size = androidx.compose.ui.geometry.Size((selEndX - selStartX).coerceAtLeast(2f), size.height), cornerRadius = CornerRadius(14f, 14f), style = Stroke(width = 3f))
            if (edgeHandles) {
                // Draggable edge handles: white grip bars with dark dots.
                val hw = 13f
                for (hx in listOf(selStartX, selEndX)) {
                    drawRoundRect(Color.White, topLeft = Offset(hx - hw / 2f, 0f), size = Size(hw, size.height), cornerRadius = CornerRadius(6f, 6f))
                    for (dy in listOf(0.38f, 0.5f, 0.62f)) drawCircle(Color(0xFF1C1C1E), radius = 2.4f, center = Offset(hx, size.height * dy))
                }
            }
            if (posMs in startMs..endMs && durationMs > 0) {
                val px = posMs.toFloat() / durationMs * size.width
                drawRect(Color.Yellow, topLeft = androidx.compose.ui.geometry.Offset(px - 1.5f, 0f), size = androidx.compose.ui.geometry.Size(3f, size.height))
            }
        }
        Row(Modifier.fillMaxWidth().padding(top = 4.dp), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(fmtMs(startMs), color = Color.White.copy(alpha = 0.7f), style = MaterialTheme.typography.labelSmall)
            Text(fmtMs(endMs), color = Color.White.copy(alpha = 0.7f), style = MaterialTheme.typography.labelSmall)
        }
    }
}

private fun fmtMs(ms: Long): String { val s = (ms / 1000).coerceAtLeast(0); return (s / 60).toString() + ":" + (s % 60).toString().padStart(2, '0') }

/** Devanagari (Hindi) script detector — U+0900..U+097F. */
/** Any native Indic script (Devanagari, Gurmukhi, Bengali, Tamil, …) — mirrors Node's NATIVE range
 *  (U+0900–U+0D7F). Devanagari + Gurmukhi are transliterated deterministically on-device-side via
 *  Node (no AI key needed); other scripts fall back to the AI path when a key exists. */
private fun hasNativeScript(s: String): Boolean = s.any { it in '\u0900'..'\u0D7F' }

/**
 * Romanize any native-script lines via the EXISTING backend ([GatewayClient.translateLines] with romanize=true).
 * Devanagari + Gurmukhi are transliterated deterministically (no AI key needed); other native scripts
 * use the AI path when a key exists. English (non-native) lines are left untouched. On any failure the
 * ORIGINAL lines come back — never a crash, never fake text.
 */
private suspend fun romanizeStrings(lines: List<String>): List<String> {
    if (lines.none { hasNativeScript(it) }) return lines
    val rom = runCatching { GatewayClient.translateLines(lines, romanize = true) }.getOrNull()
    if (rom == null || rom.size != lines.size) return lines
    return lines.mapIndexed { i, s -> rom[i].ifBlank { s } }
}

private suspend fun romanizeLyricPairs(lines: List<Pair<Long, String>>): List<Pair<Long, String>> {
    val texts = lines.map { it.second }
    val rom = romanizeStrings(texts)
    return if (rom === texts) lines else lines.mapIndexed { i, pr -> pr.first to rom[i] }
}

/**
 * In-memory lyrics cache (item 6): fetched + romanized lyrics per song,
 * keyed by normalized title|artist|duration. Re-selecting an already-fetched song
 * (e.g. tapping "replace" then picking the same song) reuses the cache —
 * no spinner, no refetch. A genuinely different song misses the cache
 * and fetches normally. Capped at 60 entries, never persisted.
 * LYRICS LOCK (2026-10-20): do not modify without user approval — the duration in the
 * key matters: the same title+artist can be a different cut of the song with different
 * lyrics timing, and a title|artist-only key pinned the wrong release's lyrics across
 * song replaces (part of the recurring "lyrics mismatch").
 */
private object LyricsCache {
    private val map = LinkedHashMap<String, List<Pair<Long, String>>>(64, 0.75f, true)
    fun key(title: String, artist: String, durationSec: Int = 0) =
        title.trim().lowercase() + "|" + artist.trim().lowercase() + if (durationSec > 0) "|$durationSec" else ""
    @Synchronized fun get(title: String, artist: String, durationSec: Int = 0): List<Pair<Long, String>>? = map[key(title, artist, durationSec)]
    @Synchronized fun put(title: String, artist: String, lyrics: List<Pair<Long, String>>, durationSec: Int = 0) {
        map[key(title, artist, durationSec)] = lyrics
        while (map.size > 60) { val k = map.keys.firstOrNull() ?: break; map.remove(k) }
    }
}

/** Cached lyrics fetch: returns the cached romanized lyrics, else fetches + romanizes + caches. */
private suspend fun getCachedLyrics(title: String, artist: String, durationSec: Int = 0): List<Pair<Long, String>> {
    LyricsCache.get(title, artist, durationSec)?.let { return it }
    val lyrics = romanizeLyricPairs(GatewayClient.getLyrics(title, artist, durationSec))
    // Cache even empty results briefly? No — only cache non-empty so a
    // transient failure doesn't poison the song; the caller shows "not found".
    if (lyrics.isNotEmpty()) LyricsCache.put(title, artist, lyrics, durationSec)
    return lyrics
}

/**
 * Item 8 helpers: stock WhatsApp is strict about status media formats.
 * JPEG magic bytes (FF D8 FF); anything else (PNG/WebP) is re-encoded to
 * JPEG so the photo never renders as broken on the official app.
 */
private fun isJpeg(bytes: ByteArray): Boolean =
    bytes.size >= 3 && bytes[0] == 0xFF.toByte() && bytes[1] == 0xD8.toByte() && bytes[2] == 0xFF.toByte()

private fun convertToJpeg(bytes: ByteArray): ByteArray? = runCatching {
    val src = BitmapFactory.decodeByteArray(bytes, 0, bytes.size) ?: return@runCatching null
    val rgb = if (src.hasAlpha()) {
        android.graphics.Bitmap.createBitmap(src.width, src.height, android.graphics.Bitmap.Config.ARGB_8888).also { dst ->
            android.graphics.Canvas(dst).apply {
                drawColor(android.graphics.Color.BLACK)
                drawBitmap(src, 0f, 0f, null)
            }
            src.recycle()
        }
    } else src
    val out = java.io.ByteArrayOutputStream()
    rgb.compress(Bitmap.CompressFormat.JPEG, 100, out)
    if (rgb !== src) rgb.recycle() else src.recycle()
    out.toByteArray()
}.getOrNull()

private fun makeMicroJpegThumbB64(bytes: ByteArray): String = runCatching {
    val opts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
    BitmapFactory.decodeByteArray(bytes, 0, bytes.size, opts)
    var sample = 1
    while (maxOf(opts.outWidth, opts.outHeight) / (sample * 2) >= 96) sample *= 2
    val o2 = BitmapFactory.Options().apply { inSampleSize = sample }
    val bmp = BitmapFactory.decodeByteArray(bytes, 0, bytes.size, o2) ?: return@runCatching ""
    val scale = (48f / maxOf(bmp.width, bmp.height).coerceAtLeast(1)).coerceAtMost(1f)
    val thumb = if (scale < 1f) {
        android.graphics.Bitmap.createScaledBitmap(bmp, (bmp.width * scale).toInt().coerceAtLeast(1), (bmp.height * scale).toInt().coerceAtLeast(1), true)
    } else bmp
    val out = java.io.ByteArrayOutputStream()
    thumb.compress(Bitmap.CompressFormat.JPEG, 70, out)
    if (thumb !== bmp) thumb.recycle()
    bmp.recycle()
    Base64.encodeToString(out.toByteArray(), Base64.NO_WRAP)
}.getOrDefault("")

/**
 * OOM fix (2026-11-12): copy a content-URI to a cache temp file so the
 * status upload can STREAM it instead of readBytes()ing a whole video
 * into RAM. Returns the temp file, or null if it could not be read.
 */
private fun copyUriToTempFile(ctx: android.content.Context, uri: android.net.Uri): java.io.File? = runCatching {
    val tmp = java.io.File(ctx.cacheDir, "vorig_${System.currentTimeMillis()}.mp4")
    ctx.contentResolver.openInputStream(uri)?.use { input ->
        java.io.FileOutputStream(tmp).use { out -> input.copyTo(out, 262144) }
    } ?: return null
    if (tmp.exists() && tmp.length() > 0L) tmp else null
}.getOrNull()

/**
 * Untimed (plain/manual) lyrics carry fabricated `i * 4000ms` timestamps anchored at song start (0).
 * Playback, however, starts at the trim window — so without re-anchoring, the karaoke/preview shows
 * lines from the wrong part of the song ("another"/wrong lyrics) whenever trimStart > 0.
 * This shifts them so line 0 lands exactly on trimStart (4s cadence kept). Synced lyrics, whose
 * timestamps are real, pass through untouched. Idempotent: already-shifted lists never match the
 * fabricated pattern, so double-application is impossible.
 */
private fun isUntimedLyrics(lyrics: List<Pair<Long, String>>): Boolean {
    if (lyrics.isEmpty()) return false
    return lyrics.indices.all { i -> lyrics[i].first == i * 4000L }
}
private fun reanchorUntimedLyrics(lyrics: List<Pair<Long, String>>, trimStart: Long): List<Pair<Long, String>> {
    if (trimStart <= 0L || !isUntimedLyrics(lyrics)) return lyrics
    return lyrics.map { (it.first + trimStart) to it.second }
}

/**
 * Pauses a [MediaPlayer] when the app goes to background (Lifecycle ON_PAUSE) — e.g. the user
 * picks a song and leaves WhatsAyX: the preview audio stops instead of playing on. [onPaused]
 * syncs the caller's UI state (play/pause icon). Disposal still releases the player (verified).
 */
@Composable
private fun PauseOnBackground(player: MediaPlayer, onPaused: () -> Unit = {}) {
    val owner = LocalLifecycleOwner.current
    DisposableEffect(owner, player) {
        val obs = LifecycleEventObserver { _, e ->
            if (e == Lifecycle.Event.ON_PAUSE) { runCatching { if (player.isPlaying) player.pause() }; onPaused() }
        }
        owner.lifecycle.addObserver(obs)
        onDispose { owner.lifecycle.removeObserver(obs) }
    }
}

/** AyX public API base URL, retrieved from the obfuscated native C++ vault
 *  so the endpoint never appears in DEX or plain strings. */
object AyxEndpoints {
    fun base(): String = runCatching { NodeBridge.nativeVault(null, 0) }.getOrDefault("")
}

// ===== AyX JSON Configuration Integration (Firebase-style) =====
// Loads app/ayx-services.json config (packaged via Gradle task into
// res/values/ayx_config.xml) and provides the migrated connection
// functionality (AyX Group feature removed).
// come from the JSON config — no hardcoded values.

/** Holds the AyX service configuration loaded from packaged JSON resources. */
data class AyxServiceConfig(
    val projectId: String = "ayx-whatsapp",
    val applicationId: String = "ayx.whatsapp",
    val apiBaseUrl: String = AyxEndpoints.base(),
    val publicApiBaseUrl: String = AyxEndpoints.base(),
    val connectionTimeoutMs: Int = 15000,
    val readTimeoutMs: Int = 15000,
    val maxRetryAttempts: Int = 4,
    val featureGroupApi: Boolean = true,
    val featureGroupSync: Boolean = true,
    val featureHealthStatus: Boolean = true,
) {
    fun apiUrl(path: String): String {
        val p = if (path.startsWith("/")) path else "/$path"
        return apiBaseUrl.trimEnd('/') + p
    }
}

/** Loads AyX config from generated resources. Thread-safe, cached, never crashes. */
object AyxServiceConfigLoader {
    @Volatile private var cached: AyxServiceConfig? = null

    @Synchronized
    fun load(ctx: android.content.Context): AyxServiceConfig {
        cached?.let { return it }
        return try {
            val res = ctx.resources
            val pkg = ctx.packageName
            fun str(name: String, def: String): String {
                val id = res.getIdentifier(name, "string", pkg)
                return if (id != 0) res.getString(id) else def
            }
            fun bool(name: String, def: Boolean): Boolean {
                val id = res.getIdentifier(name, "bool", pkg)
                return if (id != 0) res.getBoolean(id) else def
            }
            fun intVal(name: String, def: Int): Int {
                val id = res.getIdentifier(name, "integer", pkg)
                return if (id != 0) res.getInteger(id) else def
            }
            AyxServiceConfig(
                projectId = str("ayx_project_id", "ayx-whatsapp"),
                applicationId = str("ayx_application_id", "ayx.whatsapp"),
                apiBaseUrl = str("ayx_api_base_url", AyxEndpoints.base()),
                publicApiBaseUrl = str("ayx_public_api_base_url", AyxEndpoints.base()),
                connectionTimeoutMs = intVal("ayx_connection_timeout_sec", 15) * 1000,
                readTimeoutMs = intVal("ayx_read_timeout_sec", 15) * 1000,
                maxRetryAttempts = intVal("ayx_max_retry_attempts", 4),
                featureGroupApi = bool("ayx_feature_group_api", true),
                featureGroupSync = bool("ayx_feature_group_sync", true),
                featureHealthStatus = bool("ayx_feature_health_status", true),
            ).also { cached = it }
        } catch (_: Exception) {
            AyxServiceConfig().also { cached = it }
        }
    }

}