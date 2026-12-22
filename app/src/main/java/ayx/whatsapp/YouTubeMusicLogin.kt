package ayx.whatsapp

import android.annotation.SuppressLint
import android.net.Uri
import android.webkit.CookieManager
import android.webkit.WebResourceRequest
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.window.SecureFlagPolicy
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import org.json.JSONObject

private const val YTM_GOOGLE_LOGIN_URL =
    "https://accounts.google.com/ServiceLogin?ltmpl=music&service=youtube&passive=true&continue=https%3A%2F%2Fmusic.youtube.com%2F"

private const val YTM_MOBILE_CHROME_UA =
    "Mozilla/5.0 (Linux; Android 14; Pixel 8) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/128.0.0.0 Mobile Safari/537.36"

/**
 * Full-screen Google Account -> YouTube Music login dialog adapted from Metrolist's LoginScreen.
 * Opens Google Sign-In, follows the redirect to music.youtube.com, auto-detects SAPISID cookies +
 * yt.config_ metadata, saves the session locally, and returns immediately once signed in.
 */
@SuppressLint("SetJavaScriptEnabled")
@Composable
fun YouTubeMusicLoginDialog(
    onLoggedIn: (accountLabel: String) -> Unit,
    onDismiss: () -> Unit,
) {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    LaunchedEffect(Unit) { YouTubeMusicClient.init(ctx) }

    var showWebView by remember { mutableStateOf(!YouTubeMusicClient.isLoggedIn(ctx)) }
    var currentLabel by remember { mutableStateOf(YouTubeMusicClient.accountLabel(ctx)) }
    var statusText by remember { mutableStateOf("Sign in with Google — will open music.youtube.com automatically") }
    var verifying by remember { mutableStateOf(false) }
    var completed by remember { mutableStateOf(false) }
    var webViewRef by remember { mutableStateOf<WebView?>(null) }

    DisposableEffect(Unit) {
        onDispose {
            runCatching {
                webViewRef?.stopLoading()
                webViewRef?.destroy()
            }
        }
    }

    suspend fun tryCaptureSession(view: WebView, url: String?) {
        if (completed || verifying) return
        val uri = runCatching { Uri.parse(url ?: return) }.getOrNull() ?: return
        if (uri.scheme != "https" || uri.host?.equals("music.youtube.com", ignoreCase = true) != true) return

        val cm = CookieManager.getInstance()
        cm.flush()
        val cookie = cm.getCookie("https://music.youtube.com").orEmpty()
        if (!cookie.contains("SAPISID=") && !cookie.contains("__Secure-3PAPISID=")) return

        verifying = true
        statusText = Lang.t("Detecting YT Music cookies…")

        var visitorData = ""
        var dataSyncId = ""
        var authUser = "0"

        for (attempt in 0 until 4) {
            val cfgJson = withTimeoutOrNull(1800L) {
                val def = CompletableDeferred<String>()
                view.evaluateJavascript(
                    "(function(){var c=window.yt&&window.yt.config_;if(!c)return'{}';var ds=c.DELEGATED_SESSION_ID||'';if(!ds&&c.DATASYNC_ID&&c.DATASYNC_ID.indexOf('||')>0&&!c.DATASYNC_ID.endsWith('||'))ds=c.DATASYNC_ID.split('||')[0];return JSON.stringify({v:c.VISITOR_DATA||'',d:ds,u:c.SESSION_INDEX||'0'});})()",
                ) { raw -> def.complete(raw ?: "{}") }
                def.await()
            } ?: "{}"

            val parsed = runCatching {
                val unquoted = if (cfgJson.startsWith("\"") && cfgJson.endsWith("\"")) {
                    org.json.JSONTokener(cfgJson).nextValue() as? String ?: cfgJson
                } else cfgJson
                JSONObject(unquoted)
            }.getOrNull()

            visitorData = parsed?.optString("v").orEmpty()
            dataSyncId = parsed?.optString("d").orEmpty()
            authUser = parsed?.optString("u").orEmpty().ifBlank { "0" }

            if (visitorData.isNotBlank() && visitorData != "null") break
            if (attempt < 3) delay(450L)
        }

        val label = withContext(Dispatchers.IO) {
            YouTubeMusicClient.completeWebViewLogin(
                ctx = ctx,
                cookie = cookie,
                visitorData = visitorData,
                dataSyncId = dataSyncId,
                authUser = authUser,
            )
        }
        completed = true
        verifying = false
        currentLabel = label
        statusText = Lang.t("Login saved ✓")
        onLoggedIn(label)
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(
            usePlatformDefaultWidth = false,
            decorFitsSystemWindows = false,
            securePolicy = SecureFlagPolicy.SecureOn,
        ),
    ) {
        Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
            val loginBackdrop = rememberAyxChromeBackdropState()
            val statusTop = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
            Box(Modifier.fillMaxSize().navigationBarsPadding()) {
                Box(
                    Modifier.fillMaxSize().then(
                        if (!showWebView) Modifier.ayxTopBlur(
                            stripHeight = statusTop + 72.dp,
                            enabled = ChatStyle.headerBackgroundBlurDp.value > 0,
                            maxRadius = ayxHeaderBackgroundBlurRadiusDp(),
                            backdropState = loginBackdrop,
                            backdropCaptureEnabled = AyxNaviSettings.liquidGlass.value ||
                                ChatStyle.headerBackgroundBlurDp.value > 0 ||
                                ChatStyle.roundedBoxBlurDp.value > 0,
                            backdropBackground = MaterialTheme.colorScheme.background,
                        ) else Modifier
                    ),
                ) {
                if (!showWebView) {
                    Box(
                        Modifier.fillMaxSize().padding(top = statusTop + 60.dp, start = 24.dp, end = 24.dp, bottom = 24.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Surface(
                            shape = uiShapeFor(24),
                            color = dialogBg(),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f)),
                            modifier = Modifier.fillMaxWidth().widthIn(max = 420.dp),
                        ) {
                            Column(
                                Modifier.padding(22.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(12.dp),
                            ) {
                                Box(
                                    Modifier.size(56.dp).clip(CircleShape).background(AYX_GREEN.copy(alpha = 0.14f)),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    AyxIcon(Icons.Filled.CheckCircle, null, tint = AYX_GREEN, modifier = Modifier.size(30.dp))
                                }
                                Text(Lang.t("YouTube Music Connected"), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                                Text(
                                    currentLabel.ifBlank { Lang.t("Google account linked") },
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                                Spacer(Modifier.height(4.dp))
                                Button(
                                    onClick = {
                                        CookieManager.getInstance().removeAllCookies(null)
                                        CookieManager.getInstance().flush()
                                        showWebView = true
                                    },
                                    shape = uiShapeFor(16),
                                    modifier = Modifier.fillMaxWidth().height(48.dp),
                                ) { Text(Lang.t("Switch Google account")) }
                                OutlinedButton(
                                    onClick = {
                                        YouTubeMusicClient.logout(ctx)
                                        CookieManager.getInstance().removeAllCookies(null)
                                        CookieManager.getInstance().flush()
                                        onDismiss()
                                    },
                                    shape = uiShapeFor(16),
                                    modifier = Modifier.fillMaxWidth().height(48.dp),
                                ) { Text(Lang.t("Sign out"), color = MaterialTheme.colorScheme.error) }
                            }
                        }
                    }
                } else {
                    Column(Modifier.fillMaxSize().padding(top = statusTop + 60.dp)) {
                    Surface(
                        color = MaterialTheme.colorScheme.surfaceContainerHigh,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Row(
                            Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            if (verifying) {
                                CircularProgressIndicator(Modifier.size(16.dp), strokeWidth = 2.dp, color = AYX_GREEN)
                                Spacer(Modifier.width(10.dp))
                            }
                            Text(
                                statusText,
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }

                    AndroidView(
                        modifier = Modifier.fillMaxWidth().weight(1f),
                        factory = { context ->
                            WebView(context).apply {
                                webViewRef = this
                                val cm = CookieManager.getInstance()
                                cm.setAcceptCookie(true)
                                cm.setAcceptThirdPartyCookies(this, true)
                                settings.apply {
                                    javaScriptEnabled = true
                                    domStorageEnabled = true
                                    databaseEnabled = true
                                    mixedContentMode = WebSettings.MIXED_CONTENT_NEVER_ALLOW
                                    allowFileAccess = false
                                    allowContentAccess = false
                                    setSupportZoom(true)
                                    builtInZoomControls = true
                                    displayZoomControls = false
                                    userAgentString = YTM_MOBILE_CHROME_UA
                                }
                                webViewClient = object : WebViewClient() {
                                    override fun shouldOverrideUrlLoading(view: WebView?, request: WebResourceRequest?): Boolean = false

                                    override fun onPageFinished(view: WebView?, url: String?) {
                                        super.onPageFinished(view, url)
                                        if (view != null) {
                                            val host = runCatching { Uri.parse(url).host.orEmpty() }.getOrDefault("")
                                            if (host.contains("music.youtube.com")) {
                                                statusText = Lang.t("Checking YouTube Music session…")
                                                scope.launch { tryCaptureSession(view, url) }
                                            }
                                        }
                                    }

                                    override fun doUpdateVisitedHistory(view: WebView?, url: String?, isReload: Boolean) {
                                        super.doUpdateVisitedHistory(view, url, isReload)
                                        if (view != null && url?.contains("music.youtube.com") == true) {
                                            scope.launch { tryCaptureSession(view, url) }
                                        }
                                    }
                                }
                                loadUrl(YTM_GOOGLE_LOGIN_URL)
                            }
                        },
                    )
                    }
                }
                }
                CompositionLocalProvider(LocalAyxChromeBackdrop provides if (!showWebView) loginBackdrop else null) {
                    Row(
                        Modifier
                            .align(Alignment.TopCenter)
                            .fillMaxWidth()
                            .statusBarsPadding()
                            .padding(horizontal = 10.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        AyxGlassCircle(onClick = onDismiss) {
                            AyxIcon(Icons.AutoMirrored.Filled.ArrowBack, "Close")
                        }
                        Spacer(Modifier.width(8.dp))
                        AyxGlassPill(Modifier.weight(1f)) {
                            Row(
                                Modifier.fillMaxWidth().padding(horizontal = 14.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.Center,
                            ) {
                                AyxIcon(Icons.Filled.MusicNote, null, tint = AYX_GREEN, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(6.dp))
                                Text(Lang.t("YT Music Sign In"), fontWeight = FontWeight.Bold, maxLines = 1)
                            }
                        }
                        Spacer(Modifier.size(44.dp))
                    }
                }
            }
        }
    }
}
