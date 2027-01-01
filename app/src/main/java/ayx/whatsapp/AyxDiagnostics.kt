package ayx.whatsapp

import android.app.ActivityManager
import android.app.usage.UsageStatsManager
import android.content.Context
import android.os.Build
import android.os.PowerManager
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.HealthAndSafety
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Diagnostics collector & modern card dialog with one-tap "Send report to AyX"
 * (sends straight to the AyX admin support inbox via AyxSync.sendCrashLogSilently).
 */
object AyxDiagnostics {
    data class Snapshot(
        val rawReport: String,
        val batteryOk: Boolean,
        val bgRestricted: Boolean,
        val standby: String,
        val keepAlive: Boolean,
        val exits: String,
        val connection: String,
        val msgs: Int,
        val chats: Int,
        val contacts: Int,
        val statuses: Int,
        val closes: Int,
        val uptimeMin: Long,
        val dpErr: String,
        val presenceKnown: Int,
    )

    private fun reasonName(r: Int): String = when (r) {
        1 -> "EXIT_SELF (app stopped itself)"
        2 -> "SIGNALED (terminated by a signal)"
        3 -> "LOW_MEMORY (Android needed RAM)"
        4 -> "CRASH"
        5 -> "CRASH_NATIVE (native crash)"
        6 -> "ANR (app not responding)"
        7 -> "INITIALIZATION_FAILURE"
        8 -> "PERMISSION_CHANGE"
        9 -> "EXCESSIVE_RESOURCE_USAGE"
        10 -> "USER_REQUESTED (Android recorded a stop request)"
        11 -> "USER_STOPPED"
        12 -> "DEPENDENCY_DIED"
        13 -> "OTHER"
        14 -> "FREEZER (cached app frozen by Android)"
        15 -> "PACKAGE_STATE_CHANGE"
        16 -> "PACKAGE_UPDATED"
        else -> if (r == 0) "UNKNOWN" else "code $r"
    }

    private fun importanceName(i: Int): String = when {
        i <= 100 -> "foreground"
        i <= 125 -> "foreground service"
        i <= 200 -> "visible"
        i <= 300 -> "service"
        i <= 400 -> "cached"
        else -> "gone ($i)"
    }

    private fun bucketName(b: Int): String = when (b) {
        5 -> "EXEMPTED"
        10 -> "ACTIVE"
        20 -> "WORKING_SET"
        30 -> "FREQUENT"
        40 -> "RARE"
        45 -> "RESTRICTED"
        50 -> "NEVER"
        else -> b.toString()
    }

    @androidx.annotation.RequiresApi(Build.VERSION_CODES.R)
    private fun updateCutoffMs(ctx: Context, list: List<android.app.ApplicationExitInfo>): Long {
        return runCatching {
            val prefs = ctx.getSharedPreferences("ayx_diag_prefs", Context.MODE_PRIVATE)
            val pi = ctx.packageManager.getPackageInfo(ctx.packageName, 0)
            val vc = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) pi.longVersionCode else @Suppress("DEPRECATION") pi.versionCode.toLong()
            val updatedAt = pi.lastUpdateTime
            val savedVc = prefs.getLong("since_vc", -1L)
            val savedUpdateAt = prefs.getLong("since_update_at", -1L)
            val savedCutoff = prefs.getLong("since_cutoff", 0L)
            if (savedVc != vc || savedUpdateAt != updatedAt || savedCutoff <= 0L) {
                val pkgExitMax = list
                    .filter { it.reason == android.app.ApplicationExitInfo.REASON_PACKAGE_UPDATED && it.timestamp <= updatedAt + 60_000L }
                    .maxOfOrNull { it.timestamp } ?: 0L
                val cutoff = maxOf(updatedAt, pkgExitMax)
                prefs.edit()
                    .putLong("since_vc", vc)
                    .putLong("since_update_at", updatedAt)
                    .putLong("since_cutoff", cutoff)
                    .apply()
                cutoff
            } else savedCutoff
        }.getOrDefault(0L)
    }

    private fun exitReasons(ctx: Context): String {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.R) return "(needs Android 11+)"
        return runCatching {
            val am = ctx.getSystemService(Context.ACTIVITY_SERVICE) as ActivityManager
            val list = am.getHistoricalProcessExitReasons(ctx.packageName, 0, 16)
            val cutoff = updateCutoffMs(ctx, list)
            val recent = list.filter { e ->
                e.timestamp > cutoff && e.reason != android.app.ApplicationExitInfo.REASON_PACKAGE_UPDATED
            }.take(8)
            if (recent.isEmpty()) "none recorded since last update"
            else {
                val f = SimpleDateFormat("dd MMM HH:mm:ss", Locale.getDefault())
                recent.joinToString("\n") { e ->
                    f.format(Date(e.timestamp)) + "  " + reasonName(e.reason) + "  [" + importanceName(e.importance) + "]" +
                        (e.description?.takeIf { it.isNotBlank() }?.let { "\n      " + it } ?: "")
                }
            }
        }.getOrElse { "unavailable: " + it.message }
    }

    suspend fun snapshot(ctx: Context): Snapshot = withContext(Dispatchers.IO) {
        val pm = ctx.getSystemService(Context.POWER_SERVICE) as PowerManager
        val batteryOk = runCatching { pm.isIgnoringBatteryOptimizations(ctx.packageName) }.getOrDefault(false)
        val am = ctx.getSystemService(Context.ACTIVITY_SERVICE) as ActivityManager
        val bgRestricted = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) runCatching { am.isBackgroundRestricted }.getOrDefault(false) else false
        val standby = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) runCatching {
            bucketName((ctx.getSystemService(Context.USAGE_STATS_SERVICE) as UsageStatsManager).appStandbyBucket)
        }.getOrDefault("?") else "N/A"
        val keepAlive = AyxKeepAlive.enabled(ctx)
        val exits = exitReasons(ctx)
        val diagStr = GatewayClient.diag()
        val o = runCatching { JSONObject(diagStr) }.getOrNull()

        val sb = StringBuilder()
        sb.append("[DIAGNOSTIC REPORT]\n")
        sb.append("WhatsAyX ").append(CrashReporter.versionCode(ctx)).append("  Android ").append(Build.VERSION.SDK_INT)
            .append("  ").append(Build.MANUFACTURER).append(' ').append(Build.MODEL).append("\n\n")
        sb.append("Battery optimisation ignored: ").append(batteryOk).append('\n')
        sb.append("Background restricted: ").append(bgRestricted).append('\n')
        sb.append("Standby bucket: ").append(standby).append('\n')
        sb.append("Keep connected (silent notification): ").append(if (keepAlive) "ON" else "OFF").append("\n\n")
        sb.append("Why the app process stopped (newest first):\n").append(exits).append("\n\n")
        sb.append("Gateway /diag:\n").append(diagStr)

        Snapshot(
            rawReport = sb.toString(),
            batteryOk = batteryOk,
            bgRestricted = bgRestricted,
            standby = standby,
            keepAlive = keepAlive,
            exits = exits,
            connection = o?.optString("connection", "unknown") ?: "unknown",
            msgs = o?.optInt("msgLog", 0) ?: 0,
            chats = o?.optInt("chats", 0) ?: 0,
            contacts = o?.optInt("contacts", 0) ?: 0,
            statuses = o?.optInt("statuses", 0) ?: 0,
            closes = o?.optInt("closes", 0) ?: 0,
            uptimeMin = (o?.optLong("uptimeSec", 0L) ?: 0L) / 60L,
            dpErr = o?.optString("dpErr", "")?.takeIf { it != "null" }.orEmpty(),
            presenceKnown = o?.optJSONObject("presence")?.optInt("known", 0) ?: 0,
        )
    }

    suspend fun report(ctx: Context): String = snapshot(ctx).rawReport

    /** Old diagnostic history delete: cutoff abhi ka set, purane exit records fir nahi dikhenge. */
    fun clearOld(ctx: Context) {
        runCatching {
            val prefs = ctx.getSharedPreferences("ayx_diag_prefs", Context.MODE_PRIVATE)
            val pi = ctx.packageManager.getPackageInfo(ctx.packageName, 0)
            val vc = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) pi.longVersionCode else @Suppress("DEPRECATION") pi.versionCode.toLong()
            prefs.edit()
                .putLong("since_vc", vc)
                .putLong("since_update_at", pi.lastUpdateTime)
                .putLong("since_cutoff", System.currentTimeMillis())
                .apply()
        }
    }
}

@Composable
fun AyxDiagDialog(onClose: () -> Unit) {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    val clip = LocalClipboardManager.current
    var snap by remember { mutableStateOf<AyxDiagnostics.Snapshot?>(null) }
    var showRaw by remember { mutableStateOf(false) }
    var sendState by remember { mutableStateOf("idle") } // idle | sending | sent | failed

    LaunchedEffect(Unit) { snap = AyxDiagnostics.snapshot(ctx) }

    Dialog(
        onDismissRequest = onClose,
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        Surface(
            shape = RoundedCornerShape(28.dp),
            color = MaterialTheme.colorScheme.surfaceContainerHigh,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.onSurface.copy(alpha = 0.10f)),
            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
        ) {
            Column(Modifier.fillMaxWidth().padding(18.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        Modifier.size(40.dp).clip(CircleShape).background(Color(0xFF25D366).copy(alpha = 0.16f)),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(Icons.Filled.HealthAndSafety, null, tint = Color(0xFF25D366), modifier = Modifier.size(22.dp))
                    }
                    Spacer(Modifier.width(12.dp))
                    Column(Modifier.weight(1f)) {
                        Text(Lang.t("Connection Diagnostics"), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                        Text("WhatsAyX ${BuildConfig.VERSION_NAME} · Android ${Build.VERSION.RELEASE}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    IconButton(onClick = onClose) { Icon(Icons.Filled.Close, "Close") }
                }

                val s = snap
                if (s == null) {
                    Box(Modifier.fillMaxWidth().height(120.dp), contentAlignment = Alignment.Center) {
                        CircularProgressIndicator(color = Color(0xFF25D366))
                    }
                } else {
                    Column(Modifier.fillMaxWidth().heightIn(max = 380.dp).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            DiagChip("Battery", if (s.batteryOk) "Unrestricted" else "Limited", s.batteryOk, Modifier.weight(1f))
                            DiagChip("Background", if (!s.bgRestricted) "Allowed" else "Restricted", !s.bgRestricted, Modifier.weight(1f))
                        }
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            DiagChip("Standby", s.standby, s.standby == "EXEMPTED" || s.standby == "ACTIVE", Modifier.weight(1f))
                            DiagChip("Keep Alive", if (s.keepAlive) "ON" else "OFF", s.keepAlive, Modifier.weight(1f))
                        }
                        Surface(
                            shape = RoundedCornerShape(18.dp),
                            color = MaterialTheme.colorScheme.surfaceContainer,
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Text(Lang.t("Gateway Health"), style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.SemiBold)
                                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    DiagStat("Socket", s.connection.uppercase(), if (s.connection == "open") Color(0xFF25D366) else Color(0xFFFFB26B), Modifier.weight(1f))
                                    DiagStat("Uptime", "${s.uptimeMin}m", MaterialTheme.colorScheme.onSurface, Modifier.weight(1f))
                                    DiagStat("Closes", "${s.closes}", if (s.closes == 0) Color(0xFF25D366) else Color(0xFFFFB26B), Modifier.weight(1f))
                                }
                                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    DiagStat("Chats", "${s.chats}", MaterialTheme.colorScheme.onSurface, Modifier.weight(1f))
                                    DiagStat("Contacts", "${s.contacts}", MaterialTheme.colorScheme.onSurface, Modifier.weight(1f))
                                    DiagStat("Presence", "${s.presenceKnown}", Color(0xFF4DD0C4), Modifier.weight(1f))
                                }
                            }
                        }
                        Surface(
                            shape = RoundedCornerShape(18.dp),
                            color = MaterialTheme.colorScheme.surfaceContainer,
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Text(Lang.t("Process Exit History"), style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.SemiBold)
                                Text(s.exits, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                            TextButton(onClick = {
                                AyxDiagnostics.clearOld(ctx)
                                scope.launch { snap = AyxDiagnostics.snapshot(ctx) }
                                AyxToast.show(ctx, Lang.t("Old diagnostics deleted"), android.widget.Toast.LENGTH_SHORT)
                            }) {
                                Text(Lang.t("Delete old diagnostics"), color = Color(0xFFFF453A))
                            }
                            TextButton(onClick = { showRaw = !showRaw }) {
                                Text(if (showRaw) Lang.t("Hide raw JSON") else Lang.t("View raw JSON"))
                            }
                        }
                        if (showRaw) {
                            Surface(shape = RoundedCornerShape(14.dp), color = Color.Black.copy(alpha = 0.25f), modifier = Modifier.fillMaxWidth()) {
                                Text(s.rawReport, fontFamily = FontFamily.Monospace, fontSize = 10.sp, modifier = Modifier.padding(10.dp))
                            }
                        }
                    }

                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(
                            onClick = {
                                clip.setText(AnnotatedString(s.rawReport))
                                AyxToast.show(ctx, Lang.t("Diagnostics copied"), android.widget.Toast.LENGTH_SHORT)
                            },
                            shape = CircleShape,
                            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp),
                        ) {
                            Icon(Icons.Filled.ContentCopy, null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text(Lang.t("Copy"))
                        }
                        Button(
                            onClick = {
                                if (sendState == "sending" || sendState == "sent") return@Button
                                sendState = "sending"
                                scope.launch {
                                    val ok = withContext(Dispatchers.IO) {
                                        runCatching { AyxSync.sendCrashLogSilently(ctx, s.rawReport) }.getOrDefault(false)
                                    }
                                    sendState = if (ok) "sent" else "failed"
                                    AyxToast.show(
                                        ctx,
                                        if (ok) Lang.t("Report sent to AyX support") else Lang.t("Could not send report — check internet"),
                                        android.widget.Toast.LENGTH_SHORT,
                                    )
                                }
                            },
                            enabled = sendState != "sending",
                            shape = CircleShape,
                            colors = ButtonDefaults.buttonColors(
                                containerColor = when (sendState) {
                                    "sent" -> Color(0xFF25D366)
                                    "failed" -> Color(0xFFFF453A)
                                    else -> MaterialTheme.colorScheme.primary
                                },
                            ),
                            modifier = Modifier.weight(1f),
                            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp),
                        ) {
                            when (sendState) {
                                "sending" -> CircularProgressIndicator(Modifier.size(16.dp), strokeWidth = 2.dp, color = Color.White)
                                "sent" -> Icon(Icons.Filled.CheckCircle, null, modifier = Modifier.size(16.dp))
                                "failed" -> Icon(Icons.Filled.ErrorOutline, null, modifier = Modifier.size(16.dp))
                                else -> Icon(Icons.AutoMirrored.Filled.Send, null, modifier = Modifier.size(16.dp))
                            }
                            Spacer(Modifier.width(6.dp))
                            Text(
                                when (sendState) {
                                    "sending" -> Lang.t("Sending…")
                                    "sent" -> Lang.t("Sent to AyX")
                                    "failed" -> Lang.t("Retry send")
                                    else -> Lang.t("Send report to AyX")
                                },
                                maxLines = 1,
                                fontWeight = FontWeight.SemiBold,
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun DiagChip(label: String, value: String, good: Boolean, modifier: Modifier) {
    val c = if (good) Color(0xFF25D366) else Color(0xFFFFB26B)
    Column(
        modifier
            .clip(RoundedCornerShape(14.dp))
            .background(c.copy(alpha = 0.12f))
            .border(0.8.dp, c.copy(alpha = 0.28f), RoundedCornerShape(14.dp))
            .padding(horizontal = 10.dp, vertical = 8.dp),
    ) {
        Text(label, fontSize = 10.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(value, fontSize = 12.sp, fontWeight = FontWeight.Bold, color = c, maxLines = 1)
    }
}

@Composable
private fun DiagStat(label: String, value: String, color: Color, modifier: Modifier) {
    Column(modifier, horizontalAlignment = Alignment.CenterHorizontally) {
        Text(value, fontSize = 13.sp, fontWeight = FontWeight.Bold, color = color, maxLines = 1)
        Text(label, fontSize = 10.sp, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1)
    }
}
