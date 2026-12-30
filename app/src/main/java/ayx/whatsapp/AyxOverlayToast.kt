package ayx.whatsapp

import android.content.Context
import android.graphics.Bitmap
import android.os.Handler
import android.os.Looper
import android.widget.Toast

/**
 * Zero-permission event toast helper:
 * - Foreground: native Android Toast.makeText (zero in-app pill, zero tap action).
 * - Background: Android 11-17 blocks background Toast.makeText, so post a silent,
 *   auto-dismissing high-priority heads-up banner on CHANNEL_EVENTS so online / typing /
 *   status / delete alerts actually show on the default launcher & outside the app.
 */
object AyxOverlayToast {
    private val handler = Handler(Looper.getMainLooper())

    fun isEnabled(ctx: Context): Boolean = true
    fun setEnabled(ctx: Context, on: Boolean) {}
    fun hasPermission(ctx: Context): Boolean = true
    fun dismiss() {}

    fun show(
        ctx: Context,
        title: String,
        body: String,
        dp: Bitmap? = null,
        cover: Bitmap? = null,
        openChatJid: String? = null,
        accountId: String = "1",
        durationMs: Long = 2800L,
    ) {
        val text = when {
            title.isNotBlank() && title != "WhatsAyX" && body.isNotBlank() -> "$title $body"
            body.isNotBlank() -> body
            else -> title.ifBlank { "WhatsAyX" }
        }
        val appCtx = ctx.applicationContext
        if (AyxAppState.isForeground) {
            val dur = if (durationMs >= 3200L) Toast.LENGTH_LONG else Toast.LENGTH_SHORT
            handler.post {
                runCatching { Toast.makeText(appCtx, text, dur).show() }
            }
        } else {
            runCatching {
                NotificationHelper.postEventHeadsUp(
                    ctx = appCtx,
                    title = title.ifBlank { "WhatsAyX" },
                    body = body.ifBlank { text },
                    dp = dp,
                    cover = cover,
                    timeoutMs = durationMs.coerceIn(2500L, 4500L),
                )
            }
        }
    }
}
