package ayx.whatsapp

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.media.AudioAttributes
import android.net.Uri
import android.os.Build
import androidx.compose.runtime.mutableStateOf
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.app.RemoteInput
import androidx.core.app.Person
import androidx.core.graphics.drawable.IconCompat

private fun notifIcon(c: android.content.Context): Int = R.drawable.ic_notification

/** Consistent AyX accent for ALL notification cards so they look uniform. */
private const val NOTIF_COLOR = 0xFF25D366.toInt()

/** App icon as a Bitmap for notifications that have no sender photo (keeps card layout uniform).
 *  The launcher icon is an adaptive-icon XML, so decodeResource returns
 *  null; render the drawable to a canvas instead (works on Android 11). */
internal fun appIconBitmap(c: android.content.Context): Bitmap? = runCatching {
    val d = c.packageManager.getApplicationIcon(c.packageName)
    val size = 192
    val bmp = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
    val canvas = android.graphics.Canvas(bmp)
    d.setBounds(0, 0, size, size)
    d.draw(canvas)
    bmp
}.getOrNull()

object AppNav {
    val pendingOpenChat = mutableStateOf<String?>(null)
    @Volatile var activeForegroundChat: String? = null
    // v291: the account a tapped notification belongs to. When it is not
    // the active account, MainActivity switches to it in-process first;
    // the pending chat then opens once the new account is registered.
    val pendingOpenAccount = mutableStateOf<String?>(null)
    val pendingOpenAyxUpdates = mutableStateOf(false)
    val pendingOpenAyxUpdatesTab = mutableStateOf(0)
    // Website secure login deep link (whatsayx://login-secure?code=..):
    // sirf 8-char code, MainActivity claim poll/bind yahi se uthata hai.
    val pendingWebLoginCode = mutableStateOf<String?>(null)
    @Volatile var pendingWebLoginAtMs: Long = 0L
    // Duplicate deep link ka dusra code: pehla claim khatam hone ke
    // baad hi chalega, pehle wale ko beech me nahi marega.
    val queuedWebLoginCode = mutableStateOf<String?>(null)
}

/** Fallback avatar: coloured circle + initial, so a sender without a DP
 *  never shows the app logo in the notification. */
private fun initialAvatarBitmap(name: String): Bitmap {
    val size = 256
    val bmp = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
    val canvas = android.graphics.Canvas(bmp)
    val colors = intArrayOf(0xFF25D366.toInt(),0xFF128C7E.toInt(),0xFF34B7F1.toInt(),0xFF7C4DFF.toInt(),0xFFFF7043.toInt(),0xFFEC407A.toInt(),0xFF26A69A.toInt(),0xFF5C6BC0.toInt())
    val paint = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG)
    paint.color = colors[(name.hashCode() and Int.MAX_VALUE) % colors.size]
    canvas.drawCircle(size/2f, size/2f, size/2f, paint)
    val letter = name.trim().firstOrNull { it.isLetterOrDigit() }?.uppercase() ?: "?"
    paint.color = android.graphics.Color.WHITE
    paint.textSize = size * 0.44f
    paint.textAlign = android.graphics.Paint.Align.CENTER
    paint.typeface = android.graphics.Typeface.create(android.graphics.Typeface.DEFAULT, android.graphics.Typeface.BOLD)
    val fm = paint.fontMetrics
    canvas.drawText(letter, size/2f, size/2f - (fm.ascent + fm.descent)/2f, paint)
    return bmp
}

object NotificationHelper {
    // New channel id so Android O+ picks up custom notification bar sound cleanly instead of keeping old channel sound immutable.
    const val CHANNEL = "messages_v2"
    const val LEGACY_CHANNEL = "messages"
    const val KEY_REPLY = "key_reply"
    const val EXTRA_JID = "jid"
    // v291: which account a notification belongs to ("1" or "2"). The
    // reply goes to that account's gateway, and tapping the notification
    // switches to that account first when it is not active.
    const val EXTRA_ACCOUNT = "account"
    const val EXTRA_OPEN_ACCOUNT = "openAccount"

    /** AyX Group system channel — dedicated "AyX updates" announcements, NOT a chat. */
    const val CHANNEL_UPDATES = "ayx_updates"
    // v3: v2 channel was created silent (no sound, no vibration) — Android
    // never peeks a silent notification, so event toasts outside the app
    // went straight to the shade and the user saw nothing (2026-12-31).
    // Channel settings are locked at creation, hence the new id: HIGH
    // importance + a short vibration makes it peek like a toast, still
    // no sound.
    const val CHANNEL_EVENTS = "ayx_events_v3"
    const val EXTRA_OPEN_AYX_UPDATES = "open_ayx_updates"
    const val EXTRA_OPEN_AYX_TAB = "open_ayx_tab"

    /** v306: quiet channel for the gateway foreground-service notice. */
    const val CHANNEL_GATEWAY = "gateway"

    /**
     * v307: the ONE persistent notice for the whole app lives on this
     * channel at IMPORTANCE_MIN — no status-bar icon, no badge, no sound
     * or vibration, collapsed at the very bottom of the shade. A NEW
     * channel id is required: channel importance is locked at creation,
     * so the v306 "gateway" channel would stay IMPORTANCE_LOW forever on
     * devices that already created it. The old channel is left unused.
     */
    const val CHANNEL_GATEWAY_MIN = "gateway_min"

    fun ensureGatewayChannel(ctx: Context) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val mgr = ctx.getSystemService(NotificationManager::class.java)
            if (mgr.getNotificationChannel(CHANNEL_GATEWAY_MIN) == null) {
                val ch = NotificationChannel(CHANNEL_GATEWAY_MIN, "Background connection", NotificationManager.IMPORTANCE_MIN)
                ch.setShowBadge(false)
                ch.setSound(null, null)
                ch.enableVibration(false)
                mgr.createNotificationChannel(ch)
            }
        }
    }

    /**
     * v307: UNUSED by the gateway services — the user ordered BOTH
     * persistent notices removed ("Dono hata de", 2026-11-19) and
     * accepted the v292 trade-off, so NodeService and Gateway2Service
     * are plain background services and nothing calls this anymore.
     * Retained (with the gateway_min channel) only so reinstating a
     * foreground service later is a one-line change; it posts nothing
     * while uncalled.
     */
    fun gatewayNotification(ctx: Context, text: String): android.app.Notification {
        ensureGatewayChannel(ctx)
        val openIntent = Intent(ctx, MainActivity::class.java)
            .setFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_NEW_TASK)
        val openPending = PendingIntent.getActivity(ctx, 4200, openIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
        return NotificationCompat.Builder(ctx, CHANNEL_GATEWAY_MIN)
            .setSmallIcon(notifIcon(ctx))
            .apply { appIconBitmap(ctx)?.let { setLargeIcon(it) } }
            .setContentTitle("WhatsAyX")
            .setContentText(text)
            .setColor(NOTIF_COLOR)
            .setOngoing(true)
            .setContentIntent(openPending)
            .setPriority(NotificationCompat.PRIORITY_MIN)
            .build()
    }

    fun customSoundUri(ctx: Context): Uri? = AyxSoundEffects.notifSoundUri(ctx)

    fun rebuildSoundChannels(ctx: Context, oldRev: Int) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val mgr = ctx.getSystemService(NotificationManager::class.java) ?: return
            runCatching { mgr.deleteNotificationChannel("messages_v$oldRev") }
            runCatching { mgr.deleteNotificationChannel("ayx_status_likes_v$oldRev") }
            ensureChannel(ctx)
            ensureStatusLikesChannel(ctx)
        }
    }

    fun ensureChannel(ctx: Context) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val mgr = ctx.getSystemService(NotificationManager::class.java)
            runCatching { mgr.deleteNotificationChannel(LEGACY_CHANNEL) }
            val chId = AyxSoundEffects.notifChannelId(ctx)
            if (mgr.getNotificationChannel(chId) == null) {
                val ch = NotificationChannel(chId, "Messages", NotificationManager.IMPORTANCE_HIGH)
                val uri = customSoundUri(ctx)
                if (uri != null) {
                    val attrs = AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_NOTIFICATION_COMMUNICATION_INSTANT)
                        .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                        .build()
                    ch.setSound(uri, attrs)
                } else {
                    ch.setSound(null, null)
                }
                mgr.createNotificationChannel(ch)
            }
        }
    }

    fun ensureStatusLikesChannel(ctx: Context) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val mgr = ctx.getSystemService(NotificationManager::class.java)
            val chId = AyxSoundEffects.notifLikesChannelId(ctx)
            if (mgr.getNotificationChannel(chId) == null) {
                val ch = NotificationChannel(chId, "Status likes", NotificationManager.IMPORTANCE_HIGH)
                val uri = customSoundUri(ctx)
                if (uri != null) {
                    val attrs = AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_NOTIFICATION)
                        .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                        .build()
                    ch.setSound(uri, attrs)
                } else {
                    ch.setSound(null, null)
                }
                mgr.createNotificationChannel(ch)
            }
        }
    }

    private const val LOGIN_NOTICE_ID = 7302
    private const val LOGIN_NOTICE_PREFS = "ayx_login_notice"

    /**
     * Unlink (needRelogin) par system notification "Please login
     * again" — sirf EK baar. Dedupe disk par hai: bg loop / watchdog
     * har tick bulaye to bhi spam nahi hoga, process restart par bhi
     * dobara nahi jayega. Login wapas open hone par
     * [clearPleaseLoginAgain] flag + notification dono saaf karta hai,
     * taaki agli unlink par phir ek baar ja sake.
     */
    fun notifyPleaseLoginAgainOnce(ctx: Context) {
        try {
            val prefs = ctx.getSharedPreferences(LOGIN_NOTICE_PREFS, Context.MODE_PRIVATE)
            if (prefs.getBoolean("notified", false)) return
            // commit: process kill ho jaye to bhi dedupe yaad rahe.
            prefs.edit().putBoolean("notified", true).commit()
            ensureUpdatesChannel(ctx)
            val openIntent = Intent(ctx, MainActivity::class.java)
                .setFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_NEW_TASK)
            val openPending = PendingIntent.getActivity(ctx, LOGIN_NOTICE_ID, openIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
            val n = NotificationCompat.Builder(ctx, CHANNEL_UPDATES)
                .setSmallIcon(notifIcon(ctx))
                .apply { appIconBitmap(ctx)?.let { setLargeIcon(it) } }
                .setContentTitle("WhatsAyX")
                .setContentText("Please login again")
                .setColor(NOTIF_COLOR)
                .setAutoCancel(true)
                .setContentIntent(openPending)
                .setPriority(NotificationCompat.PRIORITY_HIGH)
                .build()
            NotificationManagerCompat.from(ctx).notify(LOGIN_NOTICE_ID, n)
        } catch (_: SecurityException) {
        } catch (_: Exception) {
        }
    }

    fun clearPleaseLoginAgain(ctx: Context) {
        try {
            val prefs = ctx.getSharedPreferences(LOGIN_NOTICE_PREFS, Context.MODE_PRIVATE)
            if (prefs.getBoolean("notified", false)) {
                prefs.edit().putBoolean("notified", false).apply()
                NotificationManagerCompat.from(ctx).cancel(LOGIN_NOTICE_ID)
            }
        } catch (_: Exception) {
        }
    }

    /** Status-bar notification (NOT a toast) when someone likes your status. */
    fun notifyStatusLike(
        ctx: Context,
        viewerJid: String,
        viewerName: String,
        emoji: String,
        statusCaption: String,
        dp: Bitmap?,
        accountId: String = "1",
    ) {
        ensureStatusLikesChannel(ctx)
        val id = ("status_like_${accountId}_$viewerJid").hashCode()
        val openIntent = Intent(ctx, MainActivity::class.java)
            .putExtra(EXTRA_OPEN_AYX_UPDATES, true)
            .putExtra(EXTRA_OPEN_AYX_TAB, 2)
            .putExtra(EXTRA_OPEN_ACCOUNT, accountId)
            .setFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_NEW_TASK)
        val openPending = PendingIntent.getActivity(
            ctx, id, openIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        val avatar = dp ?: initialAvatarBitmap(viewerName)
        val body = if (statusCaption.isNotBlank()) statusCaption else "Tap to view your status"
        val n = NotificationCompat.Builder(ctx, AyxSoundEffects.notifLikesChannelId(ctx))
            .setSmallIcon(notifIcon(ctx))
            .setContentTitle("$viewerName liked your status ${emoji.ifBlank { "❤️" }}")
            .setContentText(body)
            .setLargeIcon(avatar)
            .setColor(NOTIF_COLOR)
            .setAutoCancel(true)
            .setContentIntent(openPending)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .apply {
                if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) setSound(customSoundUri(ctx))
            }
            .build()
        try { NotificationManagerCompat.from(ctx).notify(id, n) } catch (_: SecurityException) {}
    }

    fun ensureUpdatesChannel(ctx: Context) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val mgr = ctx.getSystemService(NotificationManager::class.java)
            if (mgr.getNotificationChannel(CHANNEL_UPDATES) == null) {
                mgr.createNotificationChannel(NotificationChannel(CHANNEL_UPDATES, "AyX updates", NotificationManager.IMPORTANCE_HIGH))
            }
        }
    }

    fun ensureEventsChannel(ctx: Context) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val mgr = ctx.getSystemService(NotificationManager::class.java)
            // Old silent channel: remove so Settings shows only the live one.
            runCatching { mgr.deleteNotificationChannel("ayx_events_v2") }
            if (mgr.getNotificationChannel(CHANNEL_EVENTS) == null) {
                val ch = NotificationChannel(CHANNEL_EVENTS, "Activity toasts", NotificationManager.IMPORTANCE_HIGH)
                ch.setSound(null, null)
                // Vibration is what makes Android peek (heads-up) a silent
                // HIGH notification outside the app; without sound AND
                // vibration it never shows on screen.
                ch.enableVibration(true)
                ch.vibrationPattern = longArrayOf(0L, 30L)
                ch.setShowBadge(false)
                ch.lockscreenVisibility = android.app.Notification.VISIBILITY_PUBLIC
                mgr.createNotificationChannel(ch)
            }
        }
    }

    private const val EVENT_BANNER_BASE_ID = 7408

    /** Shared event dedupe so MainActivity & NodeService never double-notify one status/delete. */
    object EventDedupe {
        private const val MAX = 500
        private val lock = Any()
        private val statusIds = LinkedHashSet<String>()
        private val deletedIds = LinkedHashSet<String>()

        fun seedStatus(id: String) = synchronized(lock) {
            if (statusIds.size >= MAX) statusIds.iterator().let { if (it.hasNext()) { it.next(); it.remove() } }
            statusIds.add(id)
        }

        fun markStatusNew(id: String): Boolean = synchronized(lock) {
            if (statusIds.contains(id)) return@synchronized false
            if (statusIds.size >= MAX) statusIds.iterator().let { if (it.hasNext()) { it.next(); it.remove() } }
            statusIds.add(id)
        }

        fun seedDeleted(id: String) = synchronized(lock) {
            if (deletedIds.size >= MAX) deletedIds.iterator().let { if (it.hasNext()) { it.next(); it.remove() } }
            deletedIds.add(id)
        }

        fun markDeletedNew(id: String): Boolean = synchronized(lock) {
            if (deletedIds.contains(id)) return@synchronized false
            if (deletedIds.size >= MAX) deletedIds.iterator().let { if (it.hasNext()) { it.next(); it.remove() } }
            deletedIds.add(id)
        }
    }

    private fun clipRoundedBitmap(src: Bitmap, sizePx: Int, cornerPx: Float): Bitmap {
        val out = Bitmap.createBitmap(sizePx, sizePx, Bitmap.Config.ARGB_8888)
        val c = android.graphics.Canvas(out)
        val p = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG or android.graphics.Paint.FILTER_BITMAP_FLAG)
        val rect = android.graphics.RectF(0f, 0f, sizePx.toFloat(), sizePx.toFloat())
        c.drawRoundRect(rect, cornerPx, cornerPx, p)
        p.xfermode = android.graphics.PorterDuffXfermode(android.graphics.PorterDuff.Mode.SRC_IN)
        val scale = maxOf(sizePx.toFloat() / src.width.coerceAtLeast(1), sizePx.toFloat() / src.height.coerceAtLeast(1))
        val sw = src.width * scale
        val sh = src.height * scale
        val dst = android.graphics.RectF((sizePx - sw) * 0.5f, (sizePx - sh) * 0.5f, (sizePx + sw) * 0.5f, (sizePx + sh) * 0.5f)
        c.drawBitmap(src, null, dst, p)
        return out
    }

    private fun clipCircleBitmap(src: Bitmap, sizePx: Int): Bitmap =
        clipRoundedBitmap(src, sizePx, sizePx * 0.5f)

    /**
     * Zero-permission event toast (typing / online / status upload / deleted message).
     * Status layout: LEFT = rounded status cover image, RIGHT = circular user profile photo.
     */
    fun notifyToastEvent(
        ctx: Context,
        title: String,
        body: String,
        dp: Bitmap? = null,
        cover: Bitmap? = null,
        openChatJid: String? = null,
        accountId: String = "1",
        durationMs: Long = 3200L,
    ) {
        AyxOverlayToast.show(ctx, title, body, dp = dp, cover = cover, openChatJid = openChatJid, accountId = accountId, durationMs = durationMs)
    }

    /**
     * Persistent silent heads-up notification used when the app is in background
     * so Online / Typing / Status / Delete alerts STAY in the notification shade
     * until dismissed by the user (never auto-removed by setTimeoutAfter!).
     * Left = status cover image (when provided), Right = user profile photo (DP).
     */
    fun postEventHeadsUp(
        ctx: Context,
        title: String,
        body: String,
        dp: Bitmap? = null,
        cover: Bitmap? = null,
        timeoutMs: Long = 0L,
    ) {
        ensureEventsChannel(ctx)
        val kindKey = body.lowercase().take(10)
        val id = EVENT_BANNER_BASE_ID + (("$title|$kindKey").hashCode() and 0x0FFF)
        val density = ctx.resources.displayMetrics.density
        val coverBmp = cover?.let { runCatching { clipRoundedBitmap(it, (42f * density).toInt().coerceAtLeast(48), 9f * density) }.getOrNull() }
        val dpBmp = dp?.let { runCatching { clipCircleBitmap(it, (40f * density).toInt().coerceAtLeast(48)) }.getOrNull() }
        val builder = NotificationCompat.Builder(ctx, CHANNEL_EVENTS)
            .setSmallIcon(notifIcon(ctx))
            .setContentTitle(title)
            .setContentText(body)
            .setColor(NOTIF_COLOR)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setCategory(NotificationCompat.CATEGORY_STATUS)
            .setDefaults(0)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .setOnlyAlertOnce(false)
            .setAutoCancel(true)
            .apply { if (coverBmp == null && dpBmp == null) appIconBitmap(ctx)?.let { setLargeIcon(it) } }
        if (coverBmp != null || dpBmp != null) {
            val rv = android.widget.RemoteViews(ctx.packageName, R.layout.notif_activity_toast)
            rv.setTextViewText(R.id.notif_title_text, title)
            rv.setTextViewText(R.id.notif_body_text, body)
            if (coverBmp != null) {
                rv.setViewVisibility(R.id.notif_cover_left, android.view.View.VISIBLE)
                rv.setImageViewBitmap(R.id.notif_cover_left, coverBmp)
            } else {
                rv.setViewVisibility(R.id.notif_cover_left, android.view.View.GONE)
            }
            if (dpBmp != null) {
                rv.setViewVisibility(R.id.notif_dp_right, android.view.View.VISIBLE)
                rv.setImageViewBitmap(R.id.notif_dp_right, dpBmp)
            } else {
                rv.setViewVisibility(R.id.notif_dp_right, android.view.View.GONE)
            }
            builder
                .setStyle(NotificationCompat.DecoratedCustomViewStyle())
                .setCustomContentView(rv)
                .setCustomBigContentView(rv)
        }
        try {
            NotificationManagerCompat.from(ctx).notify(id, builder.build())
        } catch (_: SecurityException) {}
    }

    /** Notification for an admin-uploaded status — opens the AyX Status viewer directly (tab = 2). */
    fun notifyStatus(ctx: Context, statusId: String, title: String, body: String) {
        notifyUpdate(ctx, "status_$statusId", title, body, tab = 2)
    }

    /** Notification for a targeted gateway update pushed from Admin Panel — opens Settings -> Updates (tab = 3). */
    fun notifyGatewayUpdate(ctx: Context, configVersion: Int, note: String) {
        notifyUpdate(
            ctx,
            "gw_upd_$configVersion",
            "Gateway update pending",
            note.ifBlank { "A targeted WhatsApp gateway update is ready. Tap to apply." },
            tab = 3,
        )
    }

    /**
     * Post an "AyX updates" announcement notification.
     * Deliberately does NOT consult ChatFlags/StatusFlags: this is a system
     * channel, not a chat JID — it cannot be muted, blocked, hidden or deleted
     * by the user. Notification id is stable per announcement so re-delivery
     * updates the same notification instead of stacking duplicates.
     */
    fun notifyUpdate(
        ctx: Context,
        announcementId: String,
        title: String,
        body: String,
        tab: Int = if (announcementId.startsWith("reply_")) 1 else 0,
    ) {
        ensureUpdatesChannel(ctx)
        val id = ("ayx_update_" + announcementId).hashCode()
        val openIntent = Intent(ctx, MainActivity::class.java)
            .putExtra(EXTRA_OPEN_AYX_UPDATES, true)
            .putExtra(EXTRA_OPEN_AYX_TAB, tab)
            .setFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_NEW_TASK)
        val openPending = PendingIntent.getActivity(ctx, id, openIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
        val largeIcon = AyxSync.adminAvatarBitmap(ctx) ?: appIconBitmap(ctx)
        val n = NotificationCompat.Builder(ctx, CHANNEL_UPDATES)
            .setSmallIcon(notifIcon(ctx))
            .setContentTitle(title)
            .setContentText(body)
            .setStyle(NotificationCompat.BigTextStyle().bigText(body))
            .setColor(NOTIF_COLOR)
            .setAutoCancel(true)
            .setContentIntent(openPending)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .apply { largeIcon?.let { setLargeIcon(it) } }
            .build()
        try { NotificationManagerCompat.from(ctx).notify(id, n) } catch (_: SecurityException) {}
    }

    /**
     * v291: [accountId] is the account this message arrived on ("1" or
     * "2"). The notification id is namespaced per account (the same chat
     * JID can exist on both accounts — without namespacing, one account's
     * notification would overwrite the other's). The inline reply is
     * routed to that account's gateway, tapping the notification switches
     * to that account first, and [accountLabel] (e.g. the account's saved
     * number) shows as a subtext so the user can tell which account a
     * message is for. Account 1 keeps the exact old behaviour (same id,
     * no subtext).
     */
    fun notifyMessage(ctx: Context, jid: String, name: String, text: String, dp: Bitmap?, accountId: String = "1", accountLabel: String? = null, personName: String? = null) {
        ChatFlags.ensure(ctx)
        if (ChatFlags.isMuted(jid)) return   // chat muted (timed or permanent) → no notification
        ensureChannel(ctx)
        val id = if (accountId == "2") ("2:$jid").hashCode() else jid.hashCode()
        val remoteInput = RemoteInput.Builder(KEY_REPLY).setLabel("Reply").build()
        val replyIntent = Intent(ctx, ReplyReceiver::class.java).setPackage(ctx.packageName)
            .putExtra(EXTRA_JID, jid).putExtra(EXTRA_ACCOUNT, accountId)
        val replyPending = PendingIntent.getBroadcast(ctx, id, replyIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_MUTABLE)
        val replyAction = NotificationCompat.Action.Builder(notifIcon(ctx), "Reply", replyPending)
            .addRemoteInput(remoteInput).build()

        val openIntent = Intent(ctx, MainActivity::class.java)
            .putExtra("openChat", jid).putExtra(EXTRA_OPEN_ACCOUNT, accountId)
            .setFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_NEW_TASK)
        val openPending = PendingIntent.getActivity(ctx, id + 1, openIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)

        // Sender DP as the Person icon (MessagingStyle) + large icon.
        // No DP -> initial avatar, never the app logo.
        val avatar = dp ?: initialAvatarBitmap(personName ?: name)
        val person = Person.Builder()
            .setName(personName ?: name)
            .setKey(jid)
            .setIcon(IconCompat.createWithBitmap(avatar))
            .build()
        val bodyText = if (text.isBlank()) "\uD83D\uDCCE Media" else text
        val style = NotificationCompat.MessagingStyle(person)
            .addMessage(bodyText, System.currentTimeMillis(), person)
        if (personName != null && personName != name) {
            style.setConversationTitle(name)
            style.setGroupConversation(true)
        }
        val n = NotificationCompat.Builder(ctx, AyxSoundEffects.notifChannelId(ctx))
            .setSmallIcon(notifIcon(ctx))
            .setContentTitle(name)
            .setContentText(bodyText)
            .setStyle(style)
            .setLargeIcon(avatar)
            .setColor(NOTIF_COLOR)
            .setAutoCancel(true)
            .setContentIntent(openPending)
            .addAction(replyAction)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .apply {
                if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) setSound(customSoundUri(ctx))
                if (accountLabel != null) setSubText(accountLabel)
            }
            .build()
        try { NotificationManagerCompat.from(ctx).notify(id, n) } catch (_: SecurityException) {}
    }

    fun cancel(ctx: Context, jid: String, accountId: String = "1") {
        val id = if (accountId == "2") ("2:$jid").hashCode() else jid.hashCode()
        try { NotificationManagerCompat.from(ctx).cancel(id) } catch (_: Exception) {}
    }

    fun cancelUpdates(ctx: Context) {
        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                val mgr = ctx.getSystemService(NotificationManager::class.java) ?: return
                for (sbn in mgr.activeNotifications) {
                    if (sbn.notification.channelId == CHANNEL_UPDATES) {
                        mgr.cancel(sbn.tag, sbn.id)
                    }
                }
            }
        } catch (_: Exception) {}
    }
}
