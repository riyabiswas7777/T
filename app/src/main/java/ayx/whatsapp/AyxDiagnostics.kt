package ayx.whatsapp

import android.app.ActivityManager
import android.app.usage.UsageStatsManager
import android.content.Context
import android.os.Build
import android.os.PowerManager
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontFamily
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * v312: answers "why does the connection drop / why is the process killed?"
 * from facts the system keeps: process-exit history (Android 11+), battery
 * optimisation, background restriction, standby bucket, plus the gateway's own
 * /diag. Shown from Settings > Background & battery > Connection diagnostics.
 */
object AyxDiagnostics {
    private fun reasonName(r: Int): String = when (r) {
        1 -> "EXIT_SELF (app stopped itself)"
        2 -> "SIGNALED (killed by a signal - usually the phone's battery manager / lmkd)"
        3 -> "LOW_MEMORY (Android needed RAM)"
        4 -> "CRASH"
        5 -> "CRASH_NATIVE (native crash)"
        6 -> "ANR (app not responding)"
        7 -> "INITIALIZATION_FAILURE"
        8 -> "PERMISSION_CHANGE"
        9 -> "EXCESSIVE_RESOURCE_USAGE"
        10 -> "USER_REQUESTED (force-stop / swipe + phone cleaner)"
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
        40 -> "RARE (restricted background)"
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
            } else {
                savedCutoff
            }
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

    suspend fun report(ctx: Context): String = withContext(Dispatchers.IO) {
        val sb = StringBuilder()
        sb.append("WhatsAyX ").append(CrashReporter.versionCode(ctx)).append("  Android ").append(Build.VERSION.SDK_INT)
            .append("  ").append(Build.MANUFACTURER).append(' ').append(Build.MODEL).append("\n\n")
        val pm = ctx.getSystemService(Context.POWER_SERVICE) as PowerManager
        sb.append("Battery optimisation ignored: ").append(runCatching { pm.isIgnoringBatteryOptimizations(ctx.packageName) }.getOrDefault(false)).append('\n')
        val am = ctx.getSystemService(Context.ACTIVITY_SERVICE) as ActivityManager
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            sb.append("Background restricted: ").append(runCatching { am.isBackgroundRestricted }.getOrDefault(false)).append('\n')
            sb.append("Standby bucket: ").append(runCatching {
                bucketName((ctx.getSystemService(Context.USAGE_STATS_SERVICE) as UsageStatsManager).appStandbyBucket)
            }.getOrDefault("?")).append('\n')
        }
        sb.append("Keep connected (silent notification): ").append(if (AyxKeepAlive.enabled(ctx)) "ON" else "OFF").append("\n\n")
        sb.append("Why the app process stopped (newest first):\n").append(exitReasons(ctx)).append("\n\n")
        sb.append("Gateway /diag:\n").append(GatewayClient.diag()).append("\n\n")
        sb.append("How to read it:\n")
        sb.append("- FREEZER / SIGNALED / USER_REQUESTED while you did not touch the app = the phone's battery manager.\n")
        sb.append("  Fix: Allow battery (no optimization), Allow autostart / background activity, lock the app in Recents,\n")
        sb.append("  or turn ON \"Keep connected (silent notification)\".\n")
        sb.append("- LOW_MEMORY = Android needed RAM; same fixes.\n")
        sb.append("- CRASH / ANR = a bug: copy this text to the developer.\n")
        sb.toString()
    }
}

@Composable
fun AyxDiagDialog(onClose: () -> Unit) {
    val ctx = LocalContext.current
    var text by remember { mutableStateOf("Collecting...") }
    LaunchedEffect(Unit) { text = AyxDiagnostics.report(ctx) }
    val clip = LocalClipboardManager.current
    AlertDialog(
        onDismissRequest = onClose,
        containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
        title = { Text("Connection diagnostics") },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                Text(text, style = MaterialTheme.typography.bodySmall, fontFamily = FontFamily.Monospace)
            }
        },
        confirmButton = { TextButton(onClick = { clip.setText(AnnotatedString(text)) }) { Text("Copy") } },
        dismissButton = { TextButton(onClick = onClose) { Text("Close") } },
    )
}
