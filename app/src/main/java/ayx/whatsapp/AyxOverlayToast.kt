package ayx.whatsapp

import android.content.Context
import android.graphics.Bitmap
import android.os.Handler
import android.os.Looper
import android.widget.Toast

/**
 * Zero-permission default Android Toast wrapper — no SYSTEM_ALERT_WINDOW, no Settings toggle.
 * Delegates straight to android.widget.Toast so toasts appear cleanly both inside and outside the app.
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
        openChatJid: String? = null,
        accountId: String = "1",
        durationMs: Long = 2800L,
    ) {
        val text = when {
            title.isNotBlank() && title != "WhatsAyX" && body.isNotBlank() -> "$title $body"
            body.isNotBlank() -> body
            else -> title.ifBlank { "WhatsAyX" }
        }
        val dur = if (durationMs >= 3200L) Toast.LENGTH_LONG else Toast.LENGTH_SHORT
        val appCtx = ctx.applicationContext
        handler.post {
            runCatching { Toast.makeText(appCtx, text, dur).show() }
        }
    }
}
