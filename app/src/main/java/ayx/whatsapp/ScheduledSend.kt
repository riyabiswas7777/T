package ayx.whatsapp

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.os.Build
import android.util.Log
import androidx.work.BackoffPolicy
import androidx.work.CoroutineWorker
import androidx.work.ExistingWorkPolicy
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import androidx.work.workDataOf
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.UUID
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.delay
import org.json.JSONArray
import org.json.JSONObject

/**
 * Scheduled message + scheduled status (Raju order 2026-12-23).
 *
 * Design, exact as ordered: type the message, LONG-PRESS the send
 * button, pick date + time, and it goes out at that time. Status is
 * the same: long-press the status send button, pick date + time, the
 * (already baked) status file uploads then. Normal tap-send is
 * untouched.
 *
 * Survival: items persist in SharedPreferences (media copied into
 * filesDir/scheduled), a WorkManager one-time job with the delay is
 * the durable fallback (survives app kill + reboot), and an exact
 * AlarmManager alarm fires the same worker on time when the exact
 * alarm permission allows it. Both paths race into [atomicClaim] —
 * only one wins, so nothing ever sends twice. On boot the alarms are
 * re-armed by [ScheduledSendReceiver].
 */
object ScheduledSend {
    private const val TAG = "ScheduledSend"
    private const val PREFS = "ayx_scheduled_send"
    private const val KEY_ITEMS = "items_v1"
    private val lock = Any()

    enum class Kind { MESSAGE, STATUS }
    enum class State { PENDING, PROCESSING, SENT, FAILED, CANCELLED }

    data class Item(
        val id: String,
        val kind: Kind,
        val at: Long,
        val jid: String = "",
        val text: String = "",
        val quotedId: String = "",
        val caption: String = "",
        val audience: String = "all",
        val jids: List<String> = emptyList(),
        val mediaPath: String = "",
        val mediaType: String = "",
        val songTitle: String = "",
        val songArtist: String = "",
        val state: State = State.PENDING,
        val error: String = "",
        val createdAt: Long = System.currentTimeMillis(),
    )

    // ---------------------------------------------------------- persistence

    private fun prefs(ctx: Context) = ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    private fun toJson(t: Item): JSONObject = JSONObject()
        .put("id", t.id).put("kind", t.kind.name).put("at", t.at)
        .put("jid", t.jid).put("text", t.text).put("quotedId", t.quotedId)
        .put("caption", t.caption).put("audience", t.audience)
        .put("jids", JSONArray(t.jids))
        .put("mediaPath", t.mediaPath).put("mediaType", t.mediaType)
        .put("songTitle", t.songTitle).put("songArtist", t.songArtist)
        .put("state", t.state.name).put("error", t.error).put("createdAt", t.createdAt)

    private fun fromJson(o: JSONObject): Item? = try {
        val arr = o.optJSONArray("jids")
        Item(
            id = o.getString("id"),
            kind = Kind.valueOf(o.optString("kind", "MESSAGE")),
            at = o.optLong("at", 0L),
            jid = o.optString("jid", ""),
            text = o.optString("text", ""),
            quotedId = o.optString("quotedId", ""),
            caption = o.optString("caption", ""),
            audience = o.optString("audience", "all"),
            jids = if (arr == null) emptyList() else (0 until arr.length()).map { arr.optString(it) },
            mediaPath = o.optString("mediaPath", ""),
            mediaType = o.optString("mediaType", ""),
            songTitle = o.optString("songTitle", ""),
            songArtist = o.optString("songArtist", ""),
            state = State.valueOf(o.optString("state", "PENDING")),
            error = o.optString("error", ""),
            createdAt = o.optLong("createdAt", 0L),
        )
    } catch (_: Exception) { null }

    private fun readAll(ctx: Context): MutableMap<String, Item> {
        val map = mutableMapOf<String, Item>()
        try {
            val jo = JSONObject(prefs(ctx).getString(KEY_ITEMS, "{}") ?: "{}")
            val keys = jo.keys()
            while (keys.hasNext()) {
                val k = keys.next()
                jo.optJSONObject(k)?.let { fromJson(it) }?.let { map[k] = it }
            }
        } catch (_: Exception) { /* corrupt store: start fresh, never crash */ }
        return map
    }

    private fun writeAll(ctx: Context, map: Map<String, Item>) {
        val out = JSONObject()
        for ((k, v) in map) out.put(k, toJson(v))
        prefs(ctx).edit().putString(KEY_ITEMS, out.toString()).commit()
    }

    private fun mutate(ctx: Context, fn: (MutableMap<String, Item>) -> Unit) {
        synchronized(lock) {
            val map = readAll(ctx)
            fn(map)
            writeAll(ctx, map)
        }
    }

    fun pending(ctx: Context): List<Item> = synchronized(lock) {
        readAll(ctx).values.filter { it.state == State.PENDING }.sortedBy { it.at }
    }

    fun get(ctx: Context, id: String): Item? = synchronized(lock) { readAll(ctx)[id] }

    private fun update(ctx: Context, id: String, fn: (Item) -> Item) =
        mutate(ctx) { m -> m[id]?.let { m[id] = fn(it) } }

    /** PENDING -> PROCESSING, exactly one winner. False = do not send. */
    fun atomicClaim(ctx: Context, id: String): Boolean {
        synchronized(lock) {
            val map = readAll(ctx)
            val cur = map[id] ?: return false
            if (cur.state != State.PENDING) return false
            map[id] = cur.copy(state = State.PROCESSING)
            writeAll(ctx, map)
            return true
        }
    }

    private fun releaseClaim(ctx: Context, id: String) =
        update(ctx, id) { if (it.state == State.PROCESSING) it.copy(state = State.PENDING) else it }

    // ---------------------------------------------------------- scheduling

    fun formatAt(at: Long): String =
        SimpleDateFormat("d MMM yyyy, h:mm a", Locale.US).format(Date(at))

    /** True when an exact alarm can be armed (else WorkManager timing). */
    fun canExact(ctx: Context): Boolean {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S) return true
        val am = ctx.getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: return false
        return runCatching { am.canScheduleExactAlarms() }.getOrDefault(false)
    }

    fun scheduleMessage(ctx: Context, jid: String, text: String, quotedId: String, at: Long): Item {
        val item = Item(
            id = UUID.randomUUID().toString(), kind = Kind.MESSAGE,
            at = at, jid = jid, text = text, quotedId = quotedId,
        )
        mutate(ctx) { it[item.id] = item }
        arm(ctx, item)
        return item
    }

    /**
     * Schedule a baked status file. The file is COPIED into
     * filesDir/scheduled so cache cleaning / temp deletion can never
     * lose it before its time. Returns null when the copy fails.
     */
    fun scheduleStatusFile(
        ctx: Context, src: File, mediaType: String, caption: String,
        audience: String, jids: List<String>, songTitle: String, songArtist: String, at: Long,
    ): Item? {
        val id = UUID.randomUUID().toString()
        val dir = File(ctx.filesDir, "scheduled").apply { mkdirs() }
        val ext = src.extension.ifBlank { if (mediaType == "image") "jpg" else "mp4" }
        val dest = File(dir, "$id.$ext")
        val copied = runCatching { src.copyTo(dest, overwrite = true); dest.length() > 0L }
            .getOrDefault(false)
        if (!copied) return null
        val item = Item(
            id = id, kind = Kind.STATUS, at = at, caption = caption,
            audience = audience, jids = jids, mediaPath = dest.absolutePath,
            mediaType = mediaType, songTitle = songTitle, songArtist = songArtist,
        )
        mutate(ctx) { it[item.id] = item }
        arm(ctx, item)
        return item
    }

    fun cancel(ctx: Context, id: String) {
        val item = get(ctx, id) ?: return
        update(ctx, id) { it.copy(state = State.CANCELLED) }
        runCatching { WorkManager.getInstance(ctx).cancelUniqueWork(workName(id)) }
        runCatching {
            val am = ctx.getSystemService(Context.ALARM_SERVICE) as? AlarmManager
            am?.cancel(alarmPendingIntent(ctx, id))
        }
        if (item.mediaPath.isNotBlank()) runCatching { File(item.mediaPath).delete() }
    }

    private fun workName(id: String) = "scheduled-send-$id"

    private fun alarmPendingIntent(ctx: Context, id: String): PendingIntent {
        val intent = Intent(ctx, ScheduledSendReceiver::class.java)
            .setAction(ScheduledSendReceiver.ACTION_FIRE)
            .putExtra("itemId", id)
        return PendingIntent.getBroadcast(
            ctx, id.hashCode(), intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
    }

    /** WorkManager delay (durable) + exact alarm (on time) for one item. */
    fun arm(ctx: Context, item: Item) {
        val delayMs = (item.at - System.currentTimeMillis()).coerceAtLeast(0L)
        val req = OneTimeWorkRequestBuilder<ScheduledSendWorker>()
            .setInitialDelay(delayMs, TimeUnit.MILLISECONDS)
            .setBackoffCriteria(BackoffPolicy.EXPONENTIAL, 30L, TimeUnit.SECONDS)
            .setInputData(workDataOf("itemId" to item.id))
            .addTag("scheduled-send")
            .build()
        WorkManager.getInstance(ctx).enqueueUniqueWork(
            workName(item.id), ExistingWorkPolicy.REPLACE, req,
        )
        val am = ctx.getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: return
        val pi = alarmPendingIntent(ctx, item.id)
        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M && canExact(ctx)) {
                am.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, item.at, pi)
            } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
                am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, item.at, pi)
            } else {
                am.set(AlarmManager.RTC_WAKEUP, item.at, pi)
            }
        } catch (e: Exception) {
            Log.w(TAG, "alarm arm failed (WorkManager fallback stays): ${e.message}")
        }
    }

    /** Re-arm everything pending (boot / app update / app open). */
    fun rearmAll(ctx: Context) {
        pending(ctx).forEach { runCatching { arm(ctx, it) } }
    }

    fun enqueueFireNow(ctx: Context, id: String) {
        val req = OneTimeWorkRequestBuilder<ScheduledSendWorker>()
            .setBackoffCriteria(BackoffPolicy.EXPONENTIAL, 30L, TimeUnit.SECONDS)
            .setInputData(workDataOf("itemId" to id))
            .addTag("scheduled-send")
            .build()
        // REPLACE: the delayed fallback for this item is superseded by
        // firing now; atomicClaim still prevents any double send.
        WorkManager.getInstance(ctx).enqueueUniqueWork(
            workName(id), ExistingWorkPolicy.REPLACE, req,
        )
    }

    private fun isTransientError(err: String): Boolean {
        val e = err.lowercase(Locale.US)
        return e.isBlank() ||
            e.contains("connect") || e.contains("reconnect") ||
            e.contains("timeout") || e.contains("timed out") ||
            e.contains("socket") || e.contains("closed") ||
            e.contains("offline") || e.contains("network") ||
            e.contains("busy") || e.contains("econn") ||
            e.contains("409") || e.contains("503")
    }

    // ---------------------------------------------------------- fire worker

    class ScheduledSendWorker(ctx: Context, params: WorkerParameters) : CoroutineWorker(ctx, params) {
        override suspend fun doWork(): Result {
            val id = inputData.getString("itemId") ?: return Result.failure()
            val ctx = applicationContext
            GatewayAuth.init(ctx)
            val item = get(ctx, id) ?: return Result.success()
            if (item.state != State.PENDING) return Result.success()
            // Fired early (alarm/clock skew): re-arm for exact target time instead of sending early.
            val waitMs = item.at - System.currentTimeMillis()
            if (waitMs > 15_000L) {
                arm(ctx, item)
                return Result.success()
            }
            if (!atomicClaim(ctx, id)) return Result.success()

            // Wake NodeService in background and WAIT until the WhatsApp socket is truly "open"
            // (never send prematurely while only registered=true or connection=close!).
            runCatching { NodeService.start(ctx) }
            var socketOpen = false
            var needRelogin = false
            repeat(24) {
                val st = runCatching { GatewayClient.status() }.getOrNull()
                if (st != null && st.needRelogin) {
                    needRelogin = true
                    return@repeat
                }
                if (st != null && st.registered && st.connection == "open") {
                    socketOpen = true
                    return@repeat
                }
                delay(2500L)
            }
            if (needRelogin) {
                update(ctx, id) { it.copy(state = State.FAILED, error = "Session expired — scan QR again, then reschedule.") }
                Reschedule.notifySimple(
                    ctx,
                    if (item.kind == Kind.MESSAGE) "Scheduled message failed" else "Scheduled status failed",
                    "Session expired — scan QR again, then reschedule.",
                    tag = "scheduled_$id",
                )
                return Result.failure()
            }
            if (!socketOpen) {
                // Keep queued cleanly offline and retry automatically via WorkManager backoff (no false failure!).
                releaseClaim(ctx, id)
                return if (runAttemptCount < 12) Result.retry() else {
                    arm(ctx, item.copy(at = System.currentTimeMillis() + 5 * 60_000L))
                    Result.success()
                }
            }

            val ok: Boolean
            val error: String
            when (item.kind) {
                Kind.MESSAGE -> {
                    val outcome = runCatching {
                        GatewayClient.sendTextReliable(
                            item.jid, item.text,
                            quotedId = item.quotedId.ifBlank { null },
                            clientMsgId = "sched-${item.id}",
                        )
                    }.getOrNull()
                    when (outcome) {
                        is GatewayClient.SendOutcome.Sent -> { ok = true; error = "" }
                        is GatewayClient.SendOutcome.Queued -> {
                            // Keep offline inside SendQueue so it delivers seamlessly on reconnect.
                            SendQueue.enqueue(ctx, item.jid, item.text,
                                item.quotedId.ifBlank { null }, "sched-${item.id}")
                            ok = true; error = ""
                        }
                        is GatewayClient.SendOutcome.NeedRelogin -> {
                            ok = false; error = "Session expired — scan QR again, then reschedule."
                        }
                        null -> { ok = false; error = "connection error" }
                    }
                }
                Kind.STATUS -> {
                    val file = File(item.mediaPath)
                    if (!file.exists() || file.length() == 0L) {
                        ok = false; error = "Scheduled status file is missing."
                    } else {
                        // cleanupFile=false so a transient failure NEVER deletes the scheduled file before retry!
                        val res = runCatching {
                            GatewayClient.postStatusFile(
                                item.mediaType, file, item.caption, item.audience,
                                item.jids, item.songTitle, item.songArtist,
                                cleanupFile = false,
                            )
                        }.getOrNull()
                        ok = res?.first == true
                        error = if (ok) "" else (res?.second ?: "Status upload connection error")
                        if (ok) runCatching { file.delete() }
                    }
                }
            }
            return if (ok) {
                update(ctx, id) { it.copy(state = State.SENT, error = "") }
                Reschedule.notifySimple(
                    ctx,
                    if (item.kind == Kind.MESSAGE) "Scheduled message sent" else "Scheduled status uploaded",
                    if (item.kind == Kind.MESSAGE) item.text.take(80) else item.caption.ifBlank { "Status" },
                    tag = "scheduled_$id",
                )
                Result.success()
            } else if (isTransientError(error) && runAttemptCount < 10) {
                releaseClaim(ctx, id)
                Result.retry()
            } else if (!isTransientError(error) && runAttemptCount < 3) {
                releaseClaim(ctx, id)
                Result.retry()
            } else {
                update(ctx, id) { it.copy(state = State.FAILED, error = error) }
                Reschedule.notifySimple(
                    ctx,
                    if (item.kind == Kind.MESSAGE) "Scheduled message failed" else "Scheduled status failed",
                    error, tag = "scheduled_$id",
                )
                Result.failure()
            }
        }
    }
}

/** Exact-alarm fire + boot re-arm for [ScheduledSend]. */
class ScheduledSendReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent?) {
        val ctx = context.applicationContext
        when (intent?.action) {
            ACTION_FIRE -> {
                // Immediately wake NodeService so the WhatsApp socket connects in parallel with WorkManager.
                runCatching { NodeService.start(ctx) }
                intent.getStringExtra("itemId")?.let {
                    ScheduledSend.enqueueFireNow(ctx, it)
                }
            }
            Intent.ACTION_BOOT_COMPLETED, Intent.ACTION_MY_PACKAGE_REPLACED,
            "android.intent.action.QUICKBOOT_POWERON" -> ScheduledSend.rearmAll(ctx)
        }
    }

    companion object {
        const val ACTION_FIRE = "ayx.whatsapp.ACTION_SCHEDULED_FIRE"
    }
}
