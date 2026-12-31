package ayx.whatsapp

import android.content.Context
import android.provider.Settings
import android.util.Base64
import java.io.File
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.runtime.key
import androidx.compose.foundation.Canvas
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.ui.graphics.StrokeCap
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withTimeout
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.Brush
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Group
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.QrCode2
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.RepeatMode
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.ButtonDefaults
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONObject


@Composable
internal fun LinkScreen(qr: ImageBitmap?, pairingCode: String?, onPair: (String) -> Unit, onReset: () -> Unit, onRefreshQr: () -> Unit, needsRelink: Boolean = false, onWebsitePair: () -> Unit = {}, onWebsiteLogin: () -> Unit = {}, webLoginUrl: String = "", onBack: (() -> Unit)? = null) {
    var qrTimedOut by remember { mutableStateOf(false) }
    LaunchedEffect(qr == null) {
        if (qr == null) { delay(10000L); qrTimedOut = true } else qrTimedOut = false
    }
    if (onBack != null) BackHandler { onBack() }

    val scheme = MaterialTheme.colorScheme
    val isDark = scheme.surface.luminance() < 0.5f
    val accent = AYX_GREEN
    val cardBg = if (isDark) Color(0xFF0E1014) else scheme.surfaceContainerLow
    val cardBorder = if (isDark) Color.White.copy(alpha = 0.09f) else scheme.outlineVariant.copy(alpha = 0.45f)
    val badgeShape = remember { ayxBadgeShape(AyxBadgeShape.COOKIE_9) }
    val inf = androidx.compose.animation.core.rememberInfiniteTransition(label = "qrScan")
    val badgeRot by inf.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = androidx.compose.animation.core.infiniteRepeatable(
            tween(18000, easing = LinearEasing),
            androidx.compose.animation.core.RepeatMode.Restart,
        ),
        label = "qrBadgeRot",
    )
    val scanY by inf.animateFloat(
        initialValue = 0.08f,
        targetValue = 0.92f,
        animationSpec = androidx.compose.animation.core.infiniteRepeatable(
            tween(2500, easing = CubicBezierEasing(0.45f, 0.05f, 0.55f, 0.95f)),
            androidx.compose.animation.core.RepeatMode.Reverse,
        ),
        label = "qrLaserY",
    )
    val dotPulse by inf.animateFloat(
        initialValue = 0.45f,
        targetValue = 1f,
        animationSpec = androidx.compose.animation.core.infiniteRepeatable(
            tween(900, easing = CubicBezierEasing(0.4f, 0f, 0.6f, 1f)),
            androidx.compose.animation.core.RepeatMode.Reverse,
        ),
        label = "qrDotPulse",
    )
    val statusColor = when {
        needsRelink -> Color(0xFFFF6B6B)
        qr != null -> accent
        qrTimedOut -> Color(0xFFFFB020)
        else -> accent
    }
    val statusLabel = when {
        needsRelink -> "Please login again"
        qr != null -> Lang.t("Ready to scan")
        qrTimedOut -> Lang.t("Taking longer than usual")
        else -> Lang.t("Generating QR…")
    }

    Box(
        Modifier
            .fillMaxSize()
            .background(if (isDark) Color(0xFF000000) else scheme.background),
    ) {
        Column(
            Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Spacer(Modifier.height(if (onBack != null) 10.dp else 28.dp))
            if (onBack != null) {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Surface(
                        onClick = onBack,
                        shape = CircleShape,
                        color = cardBg,
                        border = androidx.compose.foundation.BorderStroke(1.dp, cardBorder),
                        modifier = Modifier.size(42.dp),
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            AyxIcon(Icons.AutoMirrored.Filled.ArrowBack, "back", modifier = Modifier.size(20.dp))
                        }
                    }
                }
                Spacer(Modifier.height(10.dp))
            }

            // Rotating expressive cookie emblem framing the QR mark
            Box(Modifier.size(76.dp), contentAlignment = Alignment.Center) {
                Box(
                    Modifier
                        .fillMaxSize()
                        .graphicsLayer { rotationZ = badgeRot }
                        .clip(badgeShape)
                        .background(
                            Brush.linearGradient(
                                listOf(accent.copy(alpha = 0.28f), IOS_BLUE.copy(alpha = 0.24f)),
                            ),
                        )
                        .border(1.dp, accent.copy(alpha = 0.40f), badgeShape),
                )
                AyxIcon(
                    Icons.Filled.QrCode2,
                    null,
                    tint = if (isDark) Color.White else accent,
                    modifier = Modifier.size(34.dp),
                )
            }

            Spacer(Modifier.height(14.dp))
            Text(
                APP_NAME,
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.Bold,
                color = scheme.onBackground,
            )
            Spacer(Modifier.height(4.dp))
            Text(
                Lang.t("Link your WhatsApp to get started"),
                style = MaterialTheme.typography.bodyMedium,
                color = scheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
            )

            Spacer(Modifier.height(14.dp))
            // Live status pill
            Surface(
                shape = CircleShape,
                color = statusColor.copy(alpha = if (isDark) 0.14f else 0.12f),
                border = androidx.compose.foundation.BorderStroke(1.dp, statusColor.copy(alpha = 0.34f)),
            ) {
                Row(
                    Modifier.padding(horizontal = 14.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Box(
                        Modifier
                            .size(8.dp)
                            .graphicsLayer { alpha = if (qr != null) 1f else dotPulse }
                            .clip(CircleShape)
                            .background(statusColor),
                    )
                    Text(
                        statusLabel,
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = statusColor,
                    )
                }
            }

            Spacer(Modifier.height(20.dp))

            // Elevated glass QR card with corner scan brackets & smooth laser sweep
            Surface(
                shape = RoundedCornerShape(28.dp),
                color = cardBg,
                border = androidx.compose.foundation.BorderStroke(1.dp, if (qr != null && !needsRelink) accent.copy(alpha = 0.32f) else cardBorder),
                shadowElevation = 0.dp,
                modifier = Modifier.fillMaxWidth().widthIn(max = 360.dp),
            ) {
                Box(Modifier.padding(18.dp), contentAlignment = Alignment.Center) {
                    Box(
                        Modifier
                            .fillMaxWidth()
                            .aspectRatio(1f)
                            .clip(RoundedCornerShape(22.dp))
                            .background(if (qr != null) Color.White else if (isDark) Color(0xFF15181E) else scheme.surface),
                        contentAlignment = Alignment.Center,
                    ) {
                        // Unlink state me bhi fresh QR dikhao: pehle
                        // needsRelink QR chhupa deta tha, user ke paas
                        // scan karne ko kuch tha hi nahi.
                        if (qr != null) {
                            Image(
                                qr,
                                "QR",
                                Modifier.fillMaxSize().padding(18.dp),
                                contentScale = ContentScale.Fit,
                            )
                        } else {
                            Column(
                                Modifier.padding(horizontal = 24.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(12.dp),
                            ) {
                                if (needsRelink) {
                                    Box(
                                        Modifier.size(54.dp).clip(CircleShape).background(Color(0xFFFF6B6B).copy(alpha = 0.14f)),
                                        contentAlignment = Alignment.Center,
                                    ) {
                                        AyxIcon(Icons.Filled.Refresh, null, tint = Color(0xFFFF6B6B), modifier = Modifier.size(26.dp))
                                    }
                                    Text(
                                        "Please login again",
                                        color = scheme.onSurfaceVariant,
                                        style = MaterialTheme.typography.bodySmall,
                                        textAlign = TextAlign.Center,
                                    )
                                } else {
                                    AyxLoadingIndicator(size = 46.dp, color = accent)
                                    Text(
                                        Lang.t("Generating QR…"),
                                        color = scheme.onSurfaceVariant,
                                        style = MaterialTheme.typography.bodyMedium,
                                        fontWeight = FontWeight.Medium,
                                    )
                                }
                            }
                        }

                        // Corner scan brackets + gentle laser sweep overlay
                        androidx.compose.foundation.Canvas(Modifier.fillMaxSize().padding(8.dp)) {
                            val w = size.width
                            val h = size.height
                            val arm = w * 0.11f
                            val strokePx = 3.2.dp.toPx()
                            val inset = strokePx * 0.5f
                            val brkColor = if (needsRelink) Color(0xFFFF6B6B).copy(alpha = 0.7f) else accent
                            val cap = StrokeCap.Round
                            // Top-left
                            drawLine(brkColor, androidx.compose.ui.geometry.Offset(inset, arm), androidx.compose.ui.geometry.Offset(inset, inset), strokePx, cap)
                            drawLine(brkColor, androidx.compose.ui.geometry.Offset(inset, inset), androidx.compose.ui.geometry.Offset(arm, inset), strokePx, cap)
                            // Top-right
                            drawLine(brkColor, androidx.compose.ui.geometry.Offset(w - arm, inset), androidx.compose.ui.geometry.Offset(w - inset, inset), strokePx, cap)
                            drawLine(brkColor, androidx.compose.ui.geometry.Offset(w - inset, inset), androidx.compose.ui.geometry.Offset(w - inset, arm), strokePx, cap)
                            // Bottom-left
                            drawLine(brkColor, androidx.compose.ui.geometry.Offset(inset, h - arm), androidx.compose.ui.geometry.Offset(inset, h - inset), strokePx, cap)
                            drawLine(brkColor, androidx.compose.ui.geometry.Offset(inset, h - inset), androidx.compose.ui.geometry.Offset(arm, h - inset), strokePx, cap)
                            // Bottom-right
                            drawLine(brkColor, androidx.compose.ui.geometry.Offset(w - arm, h - inset), androidx.compose.ui.geometry.Offset(w - inset, h - inset), strokePx, cap)
                            drawLine(brkColor, androidx.compose.ui.geometry.Offset(w - inset, h - arm), androidx.compose.ui.geometry.Offset(w - inset, h - inset), strokePx, cap)

                            if (qr != null) {
                                val ly = h * scanY
                                drawRect(
                                    brush = Brush.verticalGradient(
                                        colorStops = arrayOf(
                                            0f to Color.Transparent,
                                            0.5f to accent.copy(alpha = 0.24f),
                                            1f to Color.Transparent,
                                        ),
                                        startY = ly - 22.dp.toPx(),
                                        endY = ly + 22.dp.toPx(),
                                    ),
                                    topLeft = androidx.compose.ui.geometry.Offset(14.dp.toPx(), (ly - 22.dp.toPx()).coerceAtLeast(0f)),
                                    size = androidx.compose.ui.geometry.Size((w - 28.dp.toPx()).coerceAtLeast(0f), 44.dp.toPx()),
                                )
                                drawLine(
                                    color = accent.copy(alpha = 0.85f),
                                    start = androidx.compose.ui.geometry.Offset(16.dp.toPx(), ly),
                                    end = androidx.compose.ui.geometry.Offset(w - 16.dp.toPx(), ly),
                                    strokeWidth = 2.dp.toPx(),
                                    cap = StrokeCap.Round,
                                )
                            }
                        }
                    }
                }
            }

            Spacer(Modifier.height(14.dp))

            // Numbered 3-step guide card
            Surface(
                shape = RoundedCornerShape(20.dp),
                color = cardBg,
                border = androidx.compose.foundation.BorderStroke(1.dp, cardBorder),
                modifier = Modifier.fillMaxWidth().widthIn(max = 360.dp),
            ) {
                Column(Modifier.padding(horizontal = 14.dp, vertical = 12.dp)) {
                    LinkStep("1", Lang.t("Open WhatsApp on your phone"))
                    Box(Modifier.fillMaxWidth().padding(start = 38.dp, top = 8.dp, bottom = 8.dp).height(0.7.dp).background(cardBorder))
                    LinkStep("2", Lang.t("Tap Settings → Linked devices"))
                    Box(Modifier.fillMaxWidth().padding(start = 38.dp, top = 8.dp, bottom = 8.dp).height(0.7.dp).background(cardBorder))
                    LinkStep("3", Lang.t("Tap Link a device, then scan this QR"))
                }
            }

            Spacer(Modifier.height(14.dp))

            // Primary action pill button
            Button(
                onClick = if (needsRelink) onReset else onRefreshQr,
                shape = CircleShape,
                colors = androidx.compose.material3.ButtonDefaults.buttonColors(
                    containerColor = accent,
                    contentColor = Color(0xFF04140B),
                ),
                modifier = Modifier.fillMaxWidth().widthIn(max = 360.dp).height(48.dp),
            ) {
                AyxIcon(Icons.Filled.Refresh, null, tint = Color(0xFF04140B), modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text(
                    if (needsRelink) Lang.t("Link this device again") else Lang.t("Get a fresh QR code"),
                    fontWeight = FontWeight.Bold,
                )
            }

            Spacer(Modifier.height(8.dp))

            // Secondary imayx.in login fallback pill button (always visible above fold)
            OutlinedButton(
                onClick = onWebsiteLogin,
                shape = CircleShape,
                border = androidx.compose.foundation.BorderStroke(1.dp, cardBorder),
                modifier = Modifier.fillMaxWidth().widthIn(max = 360.dp).height(46.dp),
            ) {
                Text(
                    Lang.t("Link via imayx.in (fallback)"),
                    fontWeight = FontWeight.SemiBold,
                    color = scheme.onBackground,
                )
            }
            // Unlink state me website URL hamesha screen par (fresh
            // QR ke sath dono milein); warna 10s QR na aaye tab.
            if (needsRelink || (qr == null && qrTimedOut)) {
                Spacer(Modifier.height(10.dp))
                Text(
                    Lang.t("QR not showing? Login from the website:"),
                    color = scheme.onSurfaceVariant,
                    style = MaterialTheme.typography.bodySmall,
                    textAlign = TextAlign.Center,
                )
                Text(
                    webLoginUrl.ifBlank { "https://imayx.in/login/secure" },
                    color = accent,
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.SemiBold,
                    textAlign = TextAlign.Center,
                    textDecoration = TextDecoration.Underline,
                    modifier = Modifier.clickable { onWebsiteLogin() }.padding(8.dp),
                )
            }

            Spacer(Modifier.height(20.dp))
        }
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

// Delegated to AyxTransportSecurity (shared SPKI pins + TLS 1.2+/1.3 + HMAC proof).
private fun ayxPinOk(conn: javax.net.ssl.HttpsURLConnection): Boolean =
    AyxTransportSecurity.pinOk(conn)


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


/** Pinned PUT twin of ayxInstallPost (FCM token registration, v8.54). */
internal fun ayxInstallPut(path: String, token: String?, body: String): Triple<Int, String?, String?> {
    var lastErr: java.io.IOException? = null
    for (base in ayxGroupBases()) {
        try {
            return ayxInstallPutOn(base, path, token, body)
        } catch (e: java.io.IOException) {
            lastErr = e
        }
    }
    throw lastErr ?: java.io.IOException("no AyX backend reachable")
}


private fun ayxInstallPutOn(base: String, path: String, token: String?, body: String): Triple<Int, String?, String?> {
    if (!AyxTransportSecurity.requireHttpsBase(base)) throw java.io.IOException("insecure base url")
    AyxTransportSecurity.assertIntegrityAllowed()
    val bodyBytes = body.toByteArray(Charsets.UTF_8)
    val conn = (java.net.URL("$base$path").openConnection()
        as? javax.net.ssl.HttpsURLConnection ?: throw java.io.IOException("https required")).apply {
        requestMethod = "PUT"; doOutput = true
        setFixedLengthStreamingMode(bodyBytes.size)
        connectTimeout = 8000; readTimeout = 10000
        AyxTransportSecurity.harden(this)
        token?.let { setRequestProperty("Authorization", "Bearer $it") }
        setRequestProperty("Content-Type", "application/json")
        AyxTransportSecurity.signRequest(this, "PUT", path, token, bodyBytes = bodyBytes)
    }
    try {
        conn.connect()
        if (!ayxPinOk(conn)) throw java.io.IOException("cert pin mismatch")
        conn.outputStream.use { it.write(bodyBytes) }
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


private fun ayxInstallPostOn(base: String, path: String, token: String?, body: String): Triple<Int, String?, String?> {
    if (!AyxTransportSecurity.requireHttpsBase(base)) throw java.io.IOException("insecure base url")
    AyxTransportSecurity.assertIntegrityAllowed()
    val bodyBytes = body.toByteArray(Charsets.UTF_8)
    val conn = (java.net.URL("$base$path").openConnection()
        as? javax.net.ssl.HttpsURLConnection ?: throw java.io.IOException("https required")).apply {
        requestMethod = "POST"; doOutput = true
        setFixedLengthStreamingMode(bodyBytes.size)
        connectTimeout = 8000; readTimeout = 10000
        AyxTransportSecurity.harden(this)
        token?.let { setRequestProperty("Authorization", "Bearer $it") }
        setRequestProperty("Content-Type", "application/json")
        AyxTransportSecurity.signRequest(this, "POST", path, token, bodyBytes = bodyBytes)
    }
    try {
        conn.connect()
        if (!ayxPinOk(conn)) throw java.io.IOException("cert pin mismatch")
        conn.outputStream.use { it.write(bodyBytes) }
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
    val headerBuf = java.io.ByteArrayOutputStream()
    for ((k, v) in fields) {
        val safeKey = k.replace("\"", "_")
        headerBuf.write("--$boundary\r\n".toByteArray(Charsets.UTF_8))
        headerBuf.write("Content-Disposition: form-data; name=\"$safeKey\"\r\n\r\n".toByteArray(Charsets.UTF_8))
        headerBuf.write(v.toByteArray(Charsets.UTF_8))
        headerBuf.write("\r\n".toByteArray(Charsets.UTF_8))
    }
    val safeName = file.name.replace("\"", "_")
    val safeMime = mimeType.ifBlank { "application/octet-stream" }
    headerBuf.write("--$boundary\r\n".toByteArray(Charsets.UTF_8))
    headerBuf.write("Content-Disposition: form-data; name=\"$fileField\"; filename=\"$safeName\"\r\n".toByteArray(Charsets.UTF_8))
    headerBuf.write("Content-Type: $safeMime\r\n\r\n".toByteArray(Charsets.UTF_8))
    val prefixBytes = headerBuf.toByteArray()
    val suffixBytes = "\r\n--$boundary--\r\n".toByteArray(Charsets.UTF_8)
    val totalBytes = prefixBytes.size.toLong() + file.length() + suffixBytes.size.toLong()

    if (!AyxTransportSecurity.requireHttpsBase(base)) throw java.io.IOException("insecure base url")
    AyxTransportSecurity.assertIntegrityAllowed()
    val fileSha = AyxTransportSecurity.sha256Hex(file)
    val conn = (java.net.URL("$base$path").openConnection()
        as? javax.net.ssl.HttpsURLConnection ?: throw java.io.IOException("https required")).apply {
        requestMethod = "POST"; doOutput = true
        setFixedLengthStreamingMode(totalBytes)
        connectTimeout = 12000; readTimeout = 60000
        AyxTransportSecurity.harden(this)
        token?.let { setRequestProperty("Authorization", "Bearer $it") }
        setRequestProperty("Content-Type", "multipart/form-data; boundary=$boundary")
        setRequestProperty("Content-Length", totalBytes.toString())
        AyxTransportSecurity.signRequest(this, "POST", path, token, precomputedBodySha256 = fileSha)
    }
    try {
        conn.connect()
        if (!ayxPinOk(conn)) throw java.io.IOException("cert pin mismatch")
        java.io.BufferedOutputStream(conn.outputStream).use { out ->
            out.write(prefixBytes)
            file.inputStream().use { input ->
                val buf = ByteArray(64 * 1024)
                while (true) {
                    val n = input.read(buf)
                    if (n < 0) break
                    out.write(buf, 0, n)
                }
            }
            out.write(suffixBytes)
            out.flush()
        }
        val code = conn.responseCode
        return if (code == 200 || code == 201) {
            Triple(code, null, conn.inputStream.bufferedReader().use { it.readText() })
        } else {
            var errCode: String? = null
            var errMsg: String? = null
            try {
                val err = conn.errorStream?.bufferedReader()?.use { it.readText() }
                if (!err.isNullOrBlank()) {
                    val eo = org.json.JSONObject(err).optJSONObject("error")
                    errCode = eo?.optString("code")?.ifBlank { null }
                    errMsg = eo?.optString("message")?.ifBlank { null }
                }
            } catch (e: Exception) {}
            Triple(code, errCode, errMsg)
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
    var firstAnswer: Triple<Int, String?, String?>? = null
    for (base in ayxGroupBases()) {
        try {
            val ans = ayxInstallGetOn(base, path, token)
            // 5xx/530 = origin down, jawab nahi — dusra base try karo
            // (poll 0/3 atka rehta tha). Asal 4xx jawab waisa hi rakho.
            if (ans.first !in listOf(502, 503, 504, 530)) return ans
            if (firstAnswer == null) firstAnswer = ans
        } catch (e: java.io.IOException) {
            lastErr = e
        }
    }
    return firstAnswer ?: throw (lastErr ?: java.io.IOException("no AyX backend reachable"))
}


private fun ayxInstallGetOn(base: String, path: String, token: String?): Triple<Int, String?, String?> {
    if (!AyxTransportSecurity.requireHttpsBase(base)) throw java.io.IOException("insecure base url")
    AyxTransportSecurity.assertIntegrityAllowed()
    val conn = (java.net.URL("$base$path").openConnection()
        as? javax.net.ssl.HttpsURLConnection ?: throw java.io.IOException("https required")).apply {
        requestMethod = "GET"
        connectTimeout = 8000; readTimeout = 10000
        AyxTransportSecurity.harden(this)
        token?.let { setRequestProperty("Authorization", "Bearer $it") }
        AyxTransportSecurity.signRequest(this, "GET", path, token)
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
    if (!AyxTransportSecurity.requireHttpsBase(base)) throw java.io.IOException("insecure base url")
    AyxTransportSecurity.assertIntegrityAllowed()
    val conn = (java.net.URL("$base$path").openConnection()
        as? javax.net.ssl.HttpsURLConnection ?: throw java.io.IOException("https required")).apply {
        requestMethod = "GET"
        connectTimeout = 10000; readTimeout = 20000
        AyxTransportSecurity.harden(this)
        token?.let { setRequestProperty("Authorization", "Bearer $it") }
        AyxTransportSecurity.signRequest(this, "GET", path, token)
    }
    try {
        conn.connect()
        if (!ayxPinOk(conn)) throw java.io.IOException("cert pin mismatch")
        if (conn.responseCode !in 200..299) return false
        if (conn.contentLengthLong > maxBytes) return false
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


// The own-account WhatsApp profile (push) name from the gateway identity.
// The AyX backend stores it as the installation's automatic display label
// in the admin panel. Null when the gateway has no name yet — callers skip
// the field instead of sending junk.
internal fun ayxOwnWhatsAppName(): String? {
    if (android.os.Looper.myLooper() == android.os.Looper.getMainLooper()) return null
    return try {
        val info = kotlinx.coroutines.runBlocking { GatewayClient.getMeInfo() }
        info?.name?.trim()?.takeIf { it.isNotBlank() }?.take(120)
    } catch (_: Exception) {
        null
    }
}

@Composable
internal fun WebsitePairScreen(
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
            notify(Lang.t("Website unreachable — using direct QR")); onBack(); return@LaunchedEffect
        }
        phase = "number"
    }

    fun startSession() {
        val digits = number.filter { it.isDigit() }
        if (digits.length < 7) { notify(Lang.t("Enter a valid phone number")); return }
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
            if (!ok) { notify(Lang.t("Website unreachable — using direct QR")); onBack() }
        }
    }

    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 22.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        Spacer(Modifier.height(20.dp))
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onBack) { AyxIcon(Icons.AutoMirrored.Filled.ArrowBack, "back") }
            Text(Lang.t("Website pairing"), style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
        }
        Spacer(Modifier.height(16.dp))
        if (phase == "active" || phase == "done" || phase == "dead") {
            StyledSurface(shape = uiShapeFor(20), color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.28f), modifier = Modifier.fillMaxWidth()) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text(Lang.t("Pair link"), style = MaterialTheme.typography.labelLarge, color = AYX_GREEN, fontWeight = FontWeight.Bold)
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(pairUrl.ifBlank { "…" }, style = MaterialTheme.typography.bodySmall,
                            modifier = Modifier.weight(1f), maxLines = 3,
                            fontFamily = androidx.compose.ui.text.font.FontFamily.Monospace)
                        IconButton(onClick = { clipboard.setText(AnnotatedString(pairUrl)) }) {
                            AyxIcon(Icons.Filled.ContentCopy, "copy", tint = MaterialTheme.colorScheme.primary)
                        }
                    }
                    Text(Lang.t("1. Open the link on your other device\n2. Set a device name, tap Generate code\n3. Enter the code in WhatsApp → Settings → Linked devices → Link a device → Link with phone number instead"),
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
                Button(onClick = onBack) { Text(Lang.t("Back")) }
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
        AlertDialog(tonalElevation = 0.dp, 
            onDismissRequest = { onBack() },
            containerColor = dialogBg(),
            shape = uiShapeFor(24),
            title = { Text(Lang.t("WhatsApp number")) },
            text = {
                Column {
                    Text(Lang.t("The pairing code will be generated for this number."),
                        style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Spacer(Modifier.height(10.dp))
                    OutlinedTextField(number, { number = it.filter { c -> c.isDigit() || c == '+' } },
                        placeholder = { Text("+91…") }, singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone))
                }
            },
            confirmButton = { Button(onClick = { startSession() }, enabled = !busy) { Text(if (busy) "…" else Lang.t("Continue")) } },
            dismissButton = { TextButton(onClick = { onBack() }) { Text(Lang.t("Cancel")) } }
        )
    }
}


@Composable
private fun LinkStep(n: String, text: String) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(
            Modifier
                .size(26.dp)
                .clip(RoundedCornerShape(9.dp))
                .background(AYX_GREEN.copy(alpha = 0.16f))
                .border(0.8.dp, AYX_GREEN.copy(alpha = 0.35f), RoundedCornerShape(9.dp)),
            contentAlignment = Alignment.Center,
        ) {
            Text(n, style = MaterialTheme.typography.labelMedium, color = AYX_GREEN, fontWeight = FontWeight.Bold)
        }
        Spacer(Modifier.width(12.dp))
        Text(text, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurface)
    }
}



@Composable
internal fun NewChatScreen(
    contacts: List<DeviceContact>,
    loading: Boolean,
    dpCache: MutableMap<String, ImageBitmap?>,
    onPickNumber: (String) -> Unit,
    searchQuery: String = "",
    topPadding: androidx.compose.ui.unit.Dp = 0.dp,
    bottomPadding: androidx.compose.ui.unit.Dp = 0.dp,
) {
    val filtered = remember(contacts, searchQuery) {
        if (searchQuery.isBlank()) contacts
        else contacts.filter { it.name.contains(searchQuery, true) || it.number.contains(searchQuery) }
    }
    Box(Modifier.fillMaxSize().padding(horizontal = 12.dp)) {
        when {
            loading && contacts.isEmpty() -> Box(Modifier.fillMaxSize().padding(top = topPadding), contentAlignment = Alignment.Center) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    CircularProgressIndicator()
                    Spacer(Modifier.height(10.dp))
                    Text(Lang.t("Finding your WhatsApp contacts…"), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
            contacts.isEmpty() -> Box(Modifier.fillMaxSize().padding(top = topPadding), contentAlignment = Alignment.Center) {
                Text(Lang.t("No WhatsApp contacts found"), color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            else -> {
                LazyColumn(
                    Modifier.fillMaxSize(),
                    contentPadding = androidx.compose.foundation.layout.PaddingValues(
                        top = topPadding + 6.dp,
                        bottom = bottomPadding,
                    ),
                ) {
                    item(key = "_contacts_count") {
                        Text(
                            Lang.f("%s contacts on WhatsApp", filtered.size),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(start = 4.dp, bottom = 6.dp),
                        )
                    }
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
