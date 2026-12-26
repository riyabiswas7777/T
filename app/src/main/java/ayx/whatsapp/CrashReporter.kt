package ayx.whatsapp

import android.content.Context
import android.os.Build
import java.io.File
import java.io.PrintWriter
import java.io.StringWriter
import java.security.MessageDigest
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Crash reporter + automatic UI safe-mode recovery.
 *
 * When an uncaught exception occurs:
 *  1. Saves the plain-text crash log (stack trace, version, device, Android, thread).
 *  2. If any custom UI / round frame / glass / cards mode is enabled, resets UI prefs
 *     synchronously back to Default UI so the next launch never crash-loops, and marks
 *     a recovery flag so MainActivity explains why UI was reset.
 *  3. On next launch, MainActivity automatically sends ONLY the crash log text
 *     (deduplicated once per crash) to the in-app AyX support chat via AyxSync.
 */
object CrashReporter {
    private const val REPORT_FILE = "last_crash.txt"
    private const val PREF_RECOVERY = "ayx_crash_recovery"
    private const val KEY_UI_RESET = "ui_was_reset"
    private const val KEY_UI_RESET_REASON = "ui_reset_reason"
    private const val KEY_LAST_SENT_HASH = "last_auto_sent_hash"

    @Volatile private var installed = false

    fun install(ctx: Context) {
        if (installed) return
        installed = true
        val appCtx = ctx.applicationContext
        val previous = Thread.getDefaultUncaughtExceptionHandler()
        Thread.setDefaultUncaughtExceptionHandler { thread, error ->
            runCatching {
                val trace = error.stackTraceToString()
                val headline = trace.lineSequence().firstOrNull().orEmpty().take(180)
                val uiPrefs = appCtx.getSharedPreferences("ayx_ui_prefs_v1", Context.MODE_PRIVATE)
                val naviPrefs = appCtx.getSharedPreferences("ayxnavi", Context.MODE_PRIVATE)
                val customUiActive =
                    uiPrefs.getBoolean("roundUiEnabled", false) ||
                        (uiPrefs.getString("headerStyle", "default") ?: "default") != "default" ||
                        (uiPrefs.getString("navStyle", "default") ?: "default") != "default" ||
                        (uiPrefs.getString("settingsHomeLayout", "list") ?: "list") == "cards" ||
                        naviPrefs.getBoolean("liquidGlassNav", false)

                if (customUiActive) {
                    // Always reset back to safe Default UI on crash so users never get stuck in a crash loop.
                    uiPrefs.edit()
                        .putBoolean("roundUiEnabled", false)
                        .putString("headerStyle", "default")
                        .putString("navStyle", "default")
                        .putString("settingsHomeLayout", "list")
                        .commit()
                    if (naviPrefs.getBoolean("liquidGlassNav", false)) {
                        runCatching { AyxNaviSettings.clearGlassAfterCrash(appCtx) }
                    }
                    appCtx.getSharedPreferences(PREF_RECOVERY, Context.MODE_PRIVATE).edit()
                        .putBoolean(KEY_UI_RESET, true)
                        .putString(KEY_UI_RESET_REASON, headline.ifBlank { error.javaClass.simpleName })
                        .commit()
                }
            }
            runCatching { writeReport(appCtx, thread, error) }
            previous?.uncaughtException(thread, error)
        }
    }

    private fun writeReport(ctx: Context, thread: Thread, error: Throwable) {
        val sw = StringWriter()
        error.printStackTrace(PrintWriter(sw))
        val trace = sw.toString().trim()
        val firstLine = trace.lineSequence().firstOrNull().orEmpty()
        val text = buildString {
            appendLine("AyXWhatsapp crash report")
            appendLine("App version: ${versionName(ctx)} (${versionCode(ctx)})")
            appendLine("Device: ${Build.MANUFACTURER} ${Build.MODEL}")
            appendLine("Android: ${Build.VERSION.RELEASE} (SDK ${Build.VERSION.SDK_INT})")
            appendLine("Time: ${SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.US).format(Date())}")
            appendLine("Thread: ${thread.name}")
            appendLine("Crash: $firstLine")
            appendLine()
            appendLine(trace)
        }
        File(ctx.filesDir, REPORT_FILE).writeText(text)
    }

    fun pending(ctx: Context): String? = runCatching {
        val f = File(ctx.filesDir, REPORT_FILE)
        if (f.exists()) f.readText().ifBlank { null } else null
    }.getOrNull()

    fun clear(ctx: Context) {
        runCatching { File(ctx.filesDir, REPORT_FILE).delete() }
        clearUiReset(ctx)
    }

    fun wasUiReset(ctx: Context): Boolean =
        ctx.getSharedPreferences(PREF_RECOVERY, Context.MODE_PRIVATE).getBoolean(KEY_UI_RESET, false)

    fun uiResetReason(ctx: Context): String =
        ctx.getSharedPreferences(PREF_RECOVERY, Context.MODE_PRIVATE).getString(KEY_UI_RESET_REASON, "").orEmpty()

    fun clearUiReset(ctx: Context) {
        ctx.getSharedPreferences(PREF_RECOVERY, Context.MODE_PRIVATE).edit()
            .putBoolean(KEY_UI_RESET, false)
            .remove(KEY_UI_RESET_REASON)
            .apply()
    }

    private fun hashOf(text: String): String =
        MessageDigest.getInstance("SHA-256").digest(text.toByteArray(Charsets.UTF_8))
            .joinToString("") { "%02x".format(it) }.take(24)

    fun shouldAutoSend(ctx: Context, report: String): Boolean {
        val last = ctx.getSharedPreferences(PREF_RECOVERY, Context.MODE_PRIVATE).getString(KEY_LAST_SENT_HASH, null)
        return last != hashOf(report)
    }

    fun markAutoSent(ctx: Context, report: String) {
        ctx.getSharedPreferences(PREF_RECOVERY, Context.MODE_PRIVATE).edit()
            .putString(KEY_LAST_SENT_HASH, hashOf(report))
            .apply()
    }

    fun subject(report: String): String {
        val version = report.lineSequence()
            .firstOrNull { it.startsWith("App version:") }
            ?.removePrefix("App version:")?.trim().orEmpty()
        val crash = report.lineSequence()
            .firstOrNull { it.startsWith("Crash:") }
            ?.removePrefix("Crash:")?.trim().orEmpty()
        return "AyXWhatsapp crash — $version — $crash".take(140)
    }

    fun versionName(ctx: Context): String = runCatching {
        ctx.packageManager.getPackageInfo(ctx.packageName, 0).versionName ?: "?"
    }.getOrDefault("?")

    fun versionCode(ctx: Context): Int = runCatching {
        val pi = ctx.packageManager.getPackageInfo(ctx.packageName, 0)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) pi.longVersionCode.toInt()
        else @Suppress("DEPRECATION") pi.versionCode
    }.getOrDefault(-1)
}
