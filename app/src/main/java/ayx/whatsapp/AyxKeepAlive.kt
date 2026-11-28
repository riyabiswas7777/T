package ayx.whatsapp

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.pm.ServiceInfo
import android.os.Build
import androidx.core.app.NotificationCompat

/**
 * v312: OPTIONAL silent foreground notification. Android freezes / kills a
 * background app that has no foreground service, which drops the WhatsApp
 * connection (the "Reconnecting..." the user sees). This is the only reliable
 * way to stay connected. It is OFF by default (user order: no persistent
 * notification); Settings > Background & battery turns it on. The channel is
 * IMPORTANCE_MIN: no sound, no pop-up, no status-bar icon on most devices.
 */
object AyxKeepAlive {
    private const val PREFS = "ayx_keepalive"
    private const val CHANNEL = "ayx_keepalive"
    private const val NOTIF_ID = 7311
    @Volatile private var inForeground = false

    fun enabled(ctx: Context): Boolean =
        runCatching { ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getBoolean("on", false) }.getOrDefault(false)

    fun setEnabled(ctx: Context, on: Boolean) {
        ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().putBoolean("on", on).apply()
        NodeService.start(ctx)   // onStartCommand -> sync(): enters / leaves the foreground
    }

    /** First thing in NodeService.onStartCommand. */
    fun sync(svc: Service) {
        if (enabled(svc)) {
            runCatching {
                val nm = svc.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && nm.getNotificationChannel(CHANNEL) == null) {
                    val ch = NotificationChannel(CHANNEL, "Connection (silent)", NotificationManager.IMPORTANCE_MIN)
                    ch.setShowBadge(false); ch.setSound(null, null); ch.enableVibration(false)
                    ch.description = "Keeps WhatsAyX connected in the background. Hide it from system notification settings if you like."
                    nm.createNotificationChannel(ch)
                }
                val iconId = svc.resources.getIdentifier("ic_notification", "drawable", svc.packageName)
                val open = svc.packageManager.getLaunchIntentForPackage(svc.packageName)?.let {
                    PendingIntent.getActivity(svc, 0, it, PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)
                }
                val n: Notification = NotificationCompat.Builder(svc, CHANNEL)
                    .setSmallIcon(if (iconId != 0) iconId else android.R.drawable.ic_dialog_info)
                    .setContentTitle("WhatsAyX is connected")
                    .setOngoing(true)
                    .setPriority(NotificationCompat.PRIORITY_MIN)
                    .setCategory(NotificationCompat.CATEGORY_SERVICE)
                    .setVisibility(NotificationCompat.VISIBILITY_SECRET)
                    .setContentIntent(open)
                    .build()
                if (Build.VERSION.SDK_INT >= 34) svc.startForeground(NOTIF_ID, n, ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE)
                else svc.startForeground(NOTIF_ID, n)
                inForeground = true
            }
        } else if (inForeground) {
            runCatching { svc.stopForeground(Service.STOP_FOREGROUND_REMOVE) }
            inForeground = false
        }
    }
}
