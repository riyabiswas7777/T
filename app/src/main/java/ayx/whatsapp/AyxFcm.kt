package ayx.whatsapp

import android.content.Context
import android.util.Log
import com.google.firebase.messaging.FirebaseMessaging
import com.google.firebase.messaging.FirebaseMessagingService
import com.google.firebase.messaging.RemoteMessage
import org.json.JSONObject

/**
 * FCM push wiring (v8.54): the AyX backend (imayx.in) sends pushes for
 * admin support replies, new statuses and announcements. The device
 * token is registered with PUT /v1/installations/push-token over the
 * same pinned install channel as registration (ayxInstallPut).
 *
 * Foreground pushes only nudge AyxSync: the sync path posts the actual
 * notification (deduped by its notified-id stores), so a push plus the
 * next poll never double-notify. Statuses do not notify via sync, so
 * the status push posts its own notification. Background / killed-app
 * pushes carry a notification payload and are displayed by FCM itself
 * on the ayx_updates channel; tapping lands in MainActivity with the
 * data fields as extras (handled in handleDeepLink).
 */
object AyxFcm {
    private const val TAG = "AyxFcm"

    /** Fetch the current FCM token and register it with the backend. Safe to call often. */
    fun registerCurrent(ctx: Context) {
        if (!AyxPrivacy.accepted(ctx)) return
        val appCtx = ctx.applicationContext
        NotificationHelper.ensureUpdatesChannel(appCtx)
        runCatching {
            FirebaseMessaging.getInstance().token.addOnSuccessListener { token ->
                if (!token.isNullOrBlank()) registerToken(appCtx, token)
            }
        }.onFailure { Log.w(TAG, "FCM token fetch failed: ${it.message}") }
    }

    fun registerToken(ctx: Context, fcmToken: String) {
        if (!AyxPrivacy.accepted(ctx)) return
        Thread {
            try {
                val access = ayxInstallPrefs(ctx, "ayx_install").getString("access_token", null)
                if (access.isNullOrBlank()) {
                    // Registration has not produced a token yet; the next
                    // registerAyxInstallation success calls registerCurrent.
                    Log.i(TAG, "No AyX access token yet; FCM registration deferred")
                    return@Thread
                }
                val body = JSONObject().put("fcm_token", fcmToken).toString()
                val (code, errCode, _) = ayxInstallPut("/v1/installations/push-token", access, body)
                if (code == 200) Log.i(TAG, "FCM token registered")
                else Log.w(TAG, "FCM token register rejected: HTTP $code ($errCode)")
            } catch (e: Exception) {
                Log.w(TAG, "FCM token register failed: ${e.message}")
            }
        }.start()
    }
}

class AyxFcmService : FirebaseMessagingService() {
    override fun onNewToken(token: String) {
        AyxFcm.registerToken(applicationContext, token)
    }

    override fun onMessageReceived(message: RemoteMessage) {
        val ctx = applicationContext
        NotificationHelper.ensureUpdatesChannel(ctx)
        val type = message.data["type"]
        val title = message.notification?.title ?: message.data["title"] ?: "AyX"
        val body = message.notification?.body ?: message.data["body"] ?: ""
        when (type) {
            "status" -> {
                val sid = message.data["status_id"]?.takeIf { it.isNotBlank() } ?: "latest"
                NotificationHelper.notifyUpdate(
                    ctx, "status_$sid", title, body.ifBlank { "New status posted" })
                AyxSync.foregroundSync(ctx, force = true)
            }
            "support_reply", "announcement" -> {
                // Sync posts the deduped notification for these.
                AyxSync.foregroundSync(ctx, force = true)
            }
            else -> {
                if (body.isNotBlank()) {
                    NotificationHelper.notifyUpdate(
                        ctx, "fcm_${message.messageId ?: System.currentTimeMillis()}", title, body)
                }
            }
        }
    }
}
