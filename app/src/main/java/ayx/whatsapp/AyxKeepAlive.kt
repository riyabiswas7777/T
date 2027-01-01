package ayx.whatsapp

import android.app.Service
import android.content.Context
import android.content.pm.ServiceInfo
import android.os.Build

/**
 * v312: OPTIONAL silent foreground notification. Android freezes / kills a
 * background app that has no foreground service, which drops the WhatsApp
 * connection (the "Reconnecting..." the user sees). This is the only reliable
 * way to stay connected. It is OFF by default (user order: no persistent
 * notification); Settings > Background & battery turns it on. The channel is
 * IMPORTANCE_MIN: no sound, no pop-up, no status-bar icon on most devices.
 *
 * v317: 24hr stability — the gateway now runs as a foreground service with
 * ONE silent notice whenever "Run in background" is ON (NodeService calls
 * enterForeground() directly). The notice is the single
 * NotificationHelper.gatewayNotification on the gateway_min channel
 * (IMPORTANCE_MIN) — the same one the v307 design reserved for exactly
 * this. "Run in background" OFF is now the off-switch: the service stops
 * and the notice goes away. The Settings toggle still forces foreground
 * on top via sync().
 */
object AyxKeepAlive {
    private const val PREFS = "ayx_keepalive"
    /** v317: the ONE foreground notice id for the whole app (gateway service). */
    const val NOTIF_ID = 7301
    @Volatile private var inForeground = false
    /** Asal connection text — pehle notice hamesha "Connected" bolta tha,
     *  banned/review account par bhi. Poll loops ise update karte hain. */
    @Volatile var statusText: String = "Connecting…"
    @Volatile private var fgService: Service? = null
    fun updateStatusText(svc: Service?, text: String) {
        if (statusText == text) return
        statusText = text
        val target = svc ?: fgService
        if (target != null && inForeground) enterForeground(target)
    }

    fun enabled(ctx: Context): Boolean =
        runCatching { ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getBoolean("on", false) }.getOrDefault(false)

    fun setEnabled(ctx: Context, on: Boolean) {
        ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().putBoolean("on", on).apply()
        NodeService.start(ctx)   // onStartCommand -> sync(): enters / leaves the foreground
    }

    fun isForeground(): Boolean = inForeground

    /** v317: enter (or refresh) the single silent gateway foreground notice. */
    fun enterForeground(svc: Service) {
        fgService = svc
        runCatching {
            val text = if (NodeService.uploadInProgress) "Uploading status in background…"
            else statusText
            val n = NotificationHelper.gatewayNotification(svc, text)
            if (Build.VERSION.SDK_INT >= 34) svc.startForeground(NOTIF_ID, n, ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE)
            else svc.startForeground(NOTIF_ID, n)
            inForeground = true
        }
    }

    /** First thing in NodeService.onStartCommand (toggle path). */
    fun sync(svc: Service) {
        if (enabled(svc)) {
            enterForeground(svc)
        } else if (inForeground) {
            runCatching { svc.stopForeground(Service.STOP_FOREGROUND_REMOVE) }
            inForeground = false
        }
    }
}
