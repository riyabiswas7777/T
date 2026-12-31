package ayx.whatsapp

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.widget.Toast
import java.io.File
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.Canvas
import androidx.compose.animation.AnimatedContent
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.Path
import kotlinx.coroutines.flow.first
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.graphics.Brush
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.Language
import androidx.compose.material.icons.filled.Chat
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.foundation.BorderStroke
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import org.json.JSONObject


internal fun openUrl(ctx: Context, url: String) {
    // v230: wa.me links — show toast with number (deep link not implemented yet)
    val waMeRegex = Regex("""wa\.me/(\d+)""", RegexOption.IGNORE_CASE)
    val waMatch = waMeRegex.find(url)
    if (waMatch != null) {
        val number = waMatch.groupValues[1]
        AyxToast.show(ctx, Lang.t("Chat: ") + number, android.widget.Toast.LENGTH_SHORT)
        return
    }
    val finalUrl = normalizeWebUrl(url)
    val intent = Intent(Intent.ACTION_VIEW, Uri.parse(finalUrl)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    if (runCatching { ctx.startActivity(intent) }.isFailure) {
        runCatching {
            ctx.startActivity(Intent.createChooser(intent, "Open link").addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        }.onFailure {
            AyxToast.show(ctx, Lang.t("No browser found to open link"), android.widget.Toast.LENGTH_SHORT)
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
            AyxToast.show(ctx, Lang.t("No email app found"), Toast.LENGTH_SHORT)
        }
    }
}


// Light string hiding for developer identity + links: decoded at runtime, so a decompile/`strings`
// pass on the APK does not reveal them in plaintext. Not encryption — just keeps casual re-mods away.
// ===== Support Development: all addresses/links come from backend app_config
// (cached on device); QR codes are generated at runtime. =====
@Composable
internal fun SupportSettings(ctx: Context) {
    LaunchedEffect(Unit) { AyxSync.refreshConfigAsync(ctx) }
    val clip = LocalClipboardManager.current
    fun copy(v: String) { clip.setText(AnnotatedString(v)); AyxToast.show(ctx, Lang.t("Copied"), Toast.LENGTH_SHORT) }

    // Backend-driven support details only (app_config.support, cached on
    // device). Nothing bundled: empty backend = empty state, no crash.
    val cfgVer = AyxSync.configVersion.value
    val backendCfg = remember(cfgVer) { AyxSync.appConfig(ctx) }
    val backendSupport = backendCfg?.support
    if (backendSupport == null || (backendSupport.upiId.isEmpty() && backendSupport.crypto.isEmpty() && backendSupport.binanceUrl.isEmpty())) {
        Surface(shape = RoundedCornerShape(24.dp), color = MaterialTheme.colorScheme.surfaceContainer, modifier = Modifier.fillMaxWidth()) {
            Column(Modifier.padding(24.dp).fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Icon(Icons.Filled.Favorite, null, tint = Color(0xFFFF4F81), modifier = Modifier.size(34.dp))
                Text(Lang.t("Support options are not available right now."), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = TextAlign.Center)
            }
        }
        return
    }
    // Modern Hero Card
    Surface(
        shape = RoundedCornerShape(28.dp),
        color = Color.Transparent,
        modifier = Modifier
            .fillMaxWidth()
            .background(Brush.linearGradient(listOf(Color(0xFF1A1B2E), Color(0xFF2B1830), Color(0xFF121822))), RoundedCornerShape(28.dp))
            .border(1.dp, Color.White.copy(alpha = 0.12f), RoundedCornerShape(28.dp)),
    ) {
        Column(Modifier.fillMaxWidth().padding(20.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Box(Modifier.size(48.dp).clip(CircleShape).background(Color(0xFFFF4F81).copy(alpha = 0.22f)), contentAlignment = Alignment.Center) {
                    Icon(Icons.Filled.Favorite, null, tint = Color(0xFFFF4F81), modifier = Modifier.size(26.dp))
                }
                Column(Modifier.weight(1f)) {
                    Text(Lang.t("Support WhatsAyX"), style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold, color = Color.White)
                    Text(Lang.t("Keep development fast, clean & free"), style = MaterialTheme.typography.bodySmall, color = Color.White.copy(alpha = 0.72f))
                }
            }
            Text(
                backendSupport.note.replace(Regex(Lang.t("(?i)binance\\s*:\\s*https?://\\S+")), "").trim()
                    .ifEmpty { Lang.t("Every contribution helps cover servers, faster releases and new features.") },
                style = MaterialTheme.typography.bodyMedium,
                color = Color.White.copy(alpha = 0.86f),
            )
        }
    }
    if (backendSupport.upiId.isNotEmpty()) {
        Text(Lang.t("INDIA · UPI"), style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary, modifier = Modifier.padding(start = 8.dp, top = 8.dp))
        val upiUri = "upi://pay?pa=${backendSupport.upiId}&pn=${android.net.Uri.encode(backendSupport.upiName.ifEmpty { "AyX" })}&cu=INR"
        val qrBmp = remember(cfgVer) { AyxSync.configImageBitmap(ctx, "qr") }
        PayCard(Lang.t("UPI Instant Pay"), Lang.t("Scan QR or tap below to pay"), upiUri, backendSupport.upiId,
            actionLabel = Lang.t("Open UPI App"), onAction = { openUrl(ctx, upiUri) },
            onCopy = { copy(backendSupport.upiId) }, qrOverride = qrBmp)
    }
    if (backendSupport.crypto.isNotEmpty()) {
        Text(Lang.t("GLOBAL · CRYPTO"), style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary, modifier = Modifier.padding(start = 8.dp, top = 8.dp))
        backendSupport.crypto.forEach { c ->
            PayCard(c.label, Lang.t("Tap to copy wallet address"), c.address, c.address, onCopy = { copy(c.address) })
        }
    }
    if (backendSupport.binanceUrl.isNotEmpty()) {
        LinkRowSlot({ BinanceGlyph(22.dp) }, "Binance Pay", "Instant global transfer via Binance") {
            openUrl(ctx, backendSupport.binanceUrl)
        }
    }
    val footer = backendCfg?.about?.subtitle.orEmpty()
    if (footer.isNotEmpty()) {
        Spacer(Modifier.height(8.dp))
        Text(footer,
            style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth().padding(vertical = 6.dp))
    }
}


@Composable
private fun PayCard(title: String, subtitle: String, qrContent: String, address: String,
                    actionLabel: String? = null, onAction: (() -> Unit)? = null, onCopy: () -> Unit,
                    qrOverride: ImageBitmap? = null) {
    val qr = qrOverride ?: remember(qrContent) { QrGen.make(qrContent) }
    var copied by remember { mutableStateOf(false) }
    Surface(
        shape = RoundedCornerShape(26.dp),
        color = MaterialTheme.colorScheme.surfaceContainer,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.onSurface.copy(alpha = 0.08f)),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(Modifier.padding(18.dp).fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
                Text(Lang.t(title), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                Text(Lang.t(subtitle), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Box(Modifier.clip(RoundedCornerShape(20.dp)).background(Color.White).padding(12.dp)) {
                if (qr != null) Image(qr, "qr", Modifier.size(196.dp), filterQuality = FilterQuality.None)
                else Box(Modifier.size(196.dp), contentAlignment = Alignment.Center) { CircularProgressIndicator() }
            }
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.06f),
                modifier = Modifier.fillMaxWidth().clickable { copied = true; onCopy() },
            ) {
                Row(Modifier.padding(start = 14.dp, end = 6.dp, top = 8.dp, bottom = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text(address, style = MaterialTheme.typography.bodySmall, modifier = Modifier.weight(1f), maxLines = 3, fontFamily = androidx.compose.ui.text.font.FontFamily.Monospace)
                    IconButton(onClick = { copied = true; onCopy() }) {
                        Icon(if (copied) Icons.Filled.Check else Icons.Filled.ContentCopy, "copy", tint = if (copied) AYX_GREEN else MaterialTheme.colorScheme.primary)
                    }
                }
            }
            if (actionLabel != null && onAction != null) {
                Button(onClick = onAction, shape = CircleShape, modifier = Modifier.fillMaxWidth().height(48.dp), colors = ButtonDefaults.buttonColors(containerColor = AYX_GREEN)) {
                    Icon(Icons.AutoMirrored.Filled.Send, null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text(actionLabel, fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}


@Composable
internal fun LinkRow(icon: androidx.compose.ui.graphics.vector.ImageVector, tint: Color, title: String, sub: String?, onClick: () -> Unit) {
    StyledSurface(onClick = onClick, shape = uiShapeFor(16), color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.38f), modifier = Modifier.fillMaxWidth()) {
        Row(Modifier.padding(14.dp).fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            IconChip(icon, tint)
            Spacer(Modifier.width(14.dp))
            Column(Modifier.weight(1f)) {
                Text(Lang.t(title), style = MaterialTheme.typography.bodyLarge)
                if (sub != null) Text(Lang.t(sub), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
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
                Text(Lang.t(title), style = MaterialTheme.typography.bodyLarge)
                if (sub != null) Text(Lang.t(sub), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            AyxIcon(Icons.AutoMirrored.Filled.KeyboardArrowRight, null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}


// Binance mark: yellow diamond cluster (center + 4 corners), simplified.
@Composable
private fun BinanceGlyph(size: androidx.compose.ui.unit.Dp) {
    val yellow = Color(0xFFF0B90B)
    Canvas(Modifier.size(size)) {
        val s = this.size.minDimension
        fun diamond(cx: Float, cy: Float, r: Float) {
            val path = androidx.compose.ui.graphics.Path().apply {
                moveTo(cx, cy - r); lineTo(cx + r, cy); lineTo(cx, cy + r); lineTo(cx - r, cy); close()
            }
            drawPath(path, yellow)
        }
        diamond(s * 0.50f, s * 0.50f, s * 0.20f)
        diamond(s * 0.50f, s * 0.13f, s * 0.13f)
        diamond(s * 0.50f, s * 0.87f, s * 0.13f)
        diamond(s * 0.13f, s * 0.50f, s * 0.13f)
        diamond(s * 0.87f, s * 0.50f, s * 0.13f)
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
internal fun AboutSettings(ctx: Context, onLogout: () -> Unit) {
    LaunchedEffect(Unit) { AyxSync.refreshConfigAsync(ctx) }
    val ver = remember { runCatching { ctx.packageManager.getPackageInfo(ctx.packageName, 0).versionName }.getOrNull() ?: "" }
    var confirm by remember { mutableStateOf(false) }
    val cfgVer = AyxSync.configVersion.value
    val backendCfg = remember(cfgVer) { AyxSync.appConfig(ctx) }
    val art = remember(cfgVer) { AyxSync.configImageBitmap(ctx, "about") }

    StyledSurface(shape = uiShapeFor(20), color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.38f), modifier = Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            // Title + subtitle are original in-app (update with the app);
            // backend about.title/subtitle are ignored on purpose.
            // Greeting below stays backend-driven.
            Text(Lang.t("AyX WhatsApp"), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            Text(Lang.t("built by imayx · Raju"), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text(Lang.f("Version %s", ver), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            // Body stays original in-app (backend about.body ignored on purpose).
            Text(Lang.t("The WhatsApp gateway runs on your phone. See Privacy Policy below for the data AyX and optional services receive."),
                style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }

    // Profile photo backend se: app_config.dp_url (admin DP), na ho to
    // about_url photo. Dono cached image, cfgVer badalne par refresh.
    val dpBmp = remember(cfgVer) { AyxSync.adminAvatarImageBitmap(ctx) }
    val profileBmp = dpBmp ?: art
    // Cover (about_url) hamesha full-width dikhega jab backend se aaya ho —
    // DP set ho ya na ho. Pehle dpBmp null hone par cover band ho jata tha,
    // isliye sirf about photo set hone par cover gayab lagta tha.
    if (art != null) Image(art, null, Modifier.fillMaxWidth().clip(uiShapeFor(20)), contentScale = ContentScale.FillWidth)
    val greeting = backendCfg?.about?.greeting.orEmpty()
    if (greeting.isNotEmpty() || profileBmp != null) {
        StyledSurface(shape = uiShapeFor(20), color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.38f), modifier = Modifier.fillMaxWidth()) {
            Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                if (profileBmp != null) {
                    Image(profileBmp, null, Modifier.size(56.dp).clip(CircleShape), contentScale = ContentScale.Crop)
                    Spacer(Modifier.width(14.dp))
                }
                if (greeting.isNotEmpty())
                    Text(greeting, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
            }
        }
    }

    // Dynamic links: backend only; empty = button gone.
    val links = backendCfg?.links
    val igUrl = links?.instagram.orEmpty()
    val tgUrl = links?.telegram.orEmpty()
    val webLink = links?.website.orEmpty()
    val privacyLink = links?.privacyPolicy ?: ""
    if (igUrl.isNotEmpty() || tgUrl.isNotEmpty() || webLink.isNotEmpty()) {
        Text(Lang.t("CONNECT"), style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary, modifier = Modifier.padding(start = 6.dp))
        if (igUrl.isNotEmpty())
            LinkRowSlot({ InstagramGlyph(21.dp) }, "Instagram", "Follow on Instagram") { openUrl(ctx, igUrl) }
        if (tgUrl.isNotEmpty())
            LinkRowSlot({ TelegramGlyph(21.dp) }, "Telegram", "Join on Telegram") { openUrl(ctx, tgUrl) }
        if (webLink.isNotEmpty())
            LinkRow(Icons.Filled.Language, CAT_WALLPAPER, Lang.t("Website"), Lang.t("Personal site")) { openUrl(ctx, webLink) }
    }

    if (privacyLink.isNotEmpty()) {
        Text(Lang.t("LEGAL"), style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary, modifier = Modifier.padding(start = 6.dp))
        LinkRow(Icons.Filled.Shield, AYX_GREEN, Lang.t("Privacy Policy"), Lang.t("How your data is handled")) {
            openUrl(ctx, privacyLink)
        }
    }

    Text(Lang.t("ACCOUNT"), style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary, modifier = Modifier.padding(start = 6.dp))
    OutlinedButton(onClick = { confirm = true }, modifier = Modifier.fillMaxWidth(),
        colors = ButtonDefaults.outlinedButtonColors(contentColor = ERR_RED),
        border = androidx.compose.foundation.BorderStroke(1.dp, ERR_RED.copy(alpha = 0.6f))) {
        AyxIcon(Icons.AutoMirrored.Filled.Logout, null); Spacer(Modifier.width(8.dp)); Text(Lang.t("Unlink / reset"))
    }
    if (confirm) {
        AlertDialog(tonalElevation = 0.dp, onDismissRequest = { confirm = false },
            containerColor = dialogBg(),
            icon = { AyxIcon(Icons.AutoMirrored.Filled.Logout, null, tint = ERR_RED) },
            title = { Text(Lang.t("Unlink this device?")) },
            text = { Text(Lang.t("This logs out the WhatsApp session and clears local data (chats, statuses, media cache). You'll need to link again with QR or pairing code.")) },
            confirmButton = { TextButton(onClick = { confirm = false; onLogout() }) { Text(Lang.t("Unlink"), color = ERR_RED) } },
            dismissButton = { TextButton(onClick = { confirm = false }) { Text(Lang.t("Cancel")) } })
    }
}


@Composable
private fun ToggleRow(label: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
        Text(Lang.t(label), Modifier.weight(1f))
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
internal fun ensureActiveGateway(ctx: Context) {
    if (AccountStore.activeId() == "2") Gateway2Service.start(ctx) else NodeRuntime.ensureStarted(ctx)
}


/** v291: [authDir] is the account's auth dir ("auth" or "auth2") — the
 * paired-session check must look at the ACTIVE account's creds, not
 * always account 1's, or a paired account 2 would be shown the QR screen
 * (and an unpaired account 1 would show "Restoring…" forever). */
internal fun localPairedSession(ctx: Context, authDir: String = "auth"): Boolean = runCatching {
    val dir = File(ctx.noBackupFilesDir, authDir)
    listOf("creds.json", "creds.json.bak").any { name ->
        runCatching {
            val creds = JSONObject(File(dir, name).readText())
            !creds.optJSONObject("me")?.optString("id").isNullOrBlank() &&
                (creds.optString("pairingCode").isNullOrBlank() || !creds.isNull("account") || creds.optBoolean("registered"))
        }.getOrDefault(false)
    }
}.getOrDefault(false)


@Composable
internal fun RestoringScreen(
    gatewayDown: Boolean = false,
    lastError: String? = null,
    remoteNote: String? = null,
    ipv4Only: Boolean = false,
    onRetry: () -> Unit = {},
    onRestart: () -> Unit = {},
    onWebsiteLogin: () -> Unit = {},
    webLoginUrl: String = "",
    onShareLoginLink: () -> Unit = {},
    onCopyLoginLink: () -> Unit = {},
) {
    // 10s me QR/gateway nahi aaya to website login URL seedha
    // screen par — tap karke website se login kar sakte ho.
    var showWebLogin by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { delay(10_000L); showWebLogin = true }
    val errText = lastError.orEmpty()
    val errHint = when {
        errText.contains("408") -> "WhatsApp connection timed out. Switch Wi-Fi/mobile data or tap Retry to pull the latest server fix and reconnect."
        errText.contains("403") -> "WhatsApp rejected this session (403). Tap Retry first, or link this device again."
        errText.contains("401") || errText.contains("440") -> "This linked session was closed or replaced. Link the device again with QR or code."
        errText.isNotBlank() -> "Temporary connection drop. You can wait, retry now, or link this device again."
        else -> null
    }
    // v296: solid background — without it the chat list behind shows
    // through during the restoring -> home AnimatedContent flip and the
    // "Restoring your session…" text overlaps the "No chats yet" empty
    // state.
    Column(
        Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Spacer(Modifier.height(52.dp))
        Text(APP_NAME, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
        Spacer(Modifier.height(8.dp))
        Text(Lang.t("Connecting to WhatsApp…"), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Spacer(Modifier.height(36.dp))
        AyxLoadingIndicator(size = 44.dp, color = MaterialTheme.colorScheme.onBackground)
        Spacer(Modifier.height(22.dp))
        if (lastError != null) {
            Text(
                Lang.f("Last connection error: %s", lastError),
                color = MaterialTheme.colorScheme.onSurface,
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.SemiBold,
                textAlign = TextAlign.Center,
            )
            if (ipv4Only) {
                Spacer(Modifier.height(6.dp))
                Text(
                    Lang.t("IPv4 fallback active"),
                    color = AYX_GREEN,
                    style = MaterialTheme.typography.labelSmall,
                )
            }
            if (errHint != null) {
                Spacer(Modifier.height(8.dp))
                Text(
                    Lang.t(errHint),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    style = MaterialTheme.typography.bodySmall,
                    textAlign = TextAlign.Center,
                )
            }
        }
        if (!remoteNote.isNullOrBlank()) {
            Spacer(Modifier.height(10.dp))
            Text(
                remoteNote,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                style = MaterialTheme.typography.bodySmall,
                textAlign = TextAlign.Center,
            )
        }
        if (gatewayDown) {
            Spacer(Modifier.height(16.dp))
            Text(Lang.t("The gateway isn't responding."), color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodySmall)
            Spacer(Modifier.height(12.dp))
            Button(onClick = onRestart) { Text(Lang.t("Restart app")) }
        }
        if (lastError != null || gatewayDown) {
            Spacer(Modifier.height(20.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
                Button(onClick = onRetry) { Text(Lang.t("Retry now")) }
                // Gateway atka ho to Link again seedha website login
                // kholta hai (imayx.in/login/secure) — wahi existing
                // secure-login flow, session clear nahi hota.
                OutlinedButton(onClick = onWebsiteLogin) { Text(Lang.t("Link again")) }
            }
        }
        if (showWebLogin) {
            Spacer(Modifier.height(20.dp))
            Text(
                Lang.t("QR not showing? Login from the website:"),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                style = MaterialTheme.typography.bodySmall,
                textAlign = TextAlign.Center,
            )
            Spacer(Modifier.height(6.dp))
            Text(
                webLoginUrl.ifBlank { "https://imayx.in/login/secure" },
                color = AYX_GREEN,
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.SemiBold,
                textAlign = TextAlign.Center,
                textDecoration = TextDecoration.Underline,
                modifier = Modifier.clickable { onWebsiteLogin() }.padding(8.dp),
            )
            Button(onClick = onWebsiteLogin) { Text(Lang.t("Link via imayx.in (fallback)")) }
            Spacer(Modifier.height(8.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(onClick = onShareLoginLink) { Text(Lang.t("Share login link")) }
                OutlinedButton(onClick = onCopyLoginLink) { Text(Lang.t("Copy link")) }
            }
        }
        Spacer(Modifier.height(30.dp))
    }
}
