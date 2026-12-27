package ayx.whatsapp

import android.content.Context
import android.content.Intent
import android.content.SharedPreferences
import android.media.AudioAttributes
import android.media.AudioManager
import android.media.MediaPlayer
import android.media.SoundPool
import android.net.Uri
import android.provider.OpenableColumns
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.content.FileProvider
import java.io.File
import java.io.FileOutputStream
import java.util.concurrent.atomic.AtomicLong

/**
 * Sound engine + Settings -> General -> Sounds store for ALL 3 slots:
 *  - "recv": in-chat incoming message sound
 *  - "send": outgoing message / voice / sticker send sound
 *  - "notif": background notification bar sound (versioned channel id for Android O+–17)
 */
object AyxSoundEffects {
    private const val PREF = "ayx_sound_prefs_v1"
    private const val MAX_SOUND_BYTES = 5L * 1024L * 1024L

    val sendEnabled = mutableStateOf(true)
    val sendCustomName = mutableStateOf("")
    val sendCustomPath = mutableStateOf("")

    val recvEnabled = mutableStateOf(true)
    val recvCustomName = mutableStateOf("")
    val recvCustomPath = mutableStateOf("")

    val notifEnabled = mutableStateOf(true)
    val notifCustomName = mutableStateOf("")
    val notifCustomPath = mutableStateOf("")
    val notifChannelRev = mutableIntStateOf(2)

    private var prefs: SharedPreferences? = null
    @Volatile private var pool: SoundPool? = null
    @Volatile private var sendSoundId: Int = 0
    @Volatile private var recvSoundId: Int = 0
    @Volatile private var sendReady: Boolean = false
    @Volatile private var recvReady: Boolean = false
    @Volatile private var pendingSend: Boolean = false
    @Volatile private var pendingRecv: Boolean = false
    @Volatile private var previewPlayer: MediaPlayer? = null
    private val lastRecvPlayAt = AtomicLong(0L)

    fun init(ctx: Context) {
        if (prefs != null) return
        val p = ctx.applicationContext.getSharedPreferences(PREF, Context.MODE_PRIVATE)
        prefs = p
        sendEnabled.value = p.getBoolean("sendEnabled", true)
        sendCustomName.value = p.getString("sendCustomName", "") ?: ""
        sendCustomPath.value = p.getString("sendCustomPath", "") ?: ""
        recvEnabled.value = p.getBoolean("recvEnabled", true)
        recvCustomName.value = p.getString("recvCustomName", "") ?: ""
        recvCustomPath.value = p.getString("recvCustomPath", "") ?: ""
        notifEnabled.value = p.getBoolean("notifEnabled", true)
        notifCustomName.value = p.getString("notifCustomName", "") ?: ""
        notifCustomPath.value = p.getString("notifCustomPath", "") ?: ""
        notifChannelRev.intValue = p.getInt("notifChannelRev", 2).coerceAtLeast(2)
    }

    private fun save() {
        prefs?.edit()
            ?.putBoolean("sendEnabled", sendEnabled.value)
            ?.putString("sendCustomName", sendCustomName.value)
            ?.putString("sendCustomPath", sendCustomPath.value)
            ?.putBoolean("recvEnabled", recvEnabled.value)
            ?.putString("recvCustomName", recvCustomName.value)
            ?.putString("recvCustomPath", recvCustomPath.value)
            ?.putBoolean("notifEnabled", notifEnabled.value)
            ?.putString("notifCustomName", notifCustomName.value)
            ?.putString("notifCustomPath", notifCustomPath.value)
            ?.putInt("notifChannelRev", notifChannelRev.intValue)
            ?.apply()
    }

    fun isEnabled(slot: String): Boolean = when (slot) {
        "send" -> sendEnabled.value
        "recv" -> recvEnabled.value
        else -> notifEnabled.value
    }

    fun hasCustom(slot: String): Boolean {
        val path = when (slot) {
            "send" -> sendCustomPath.value
            "recv" -> recvCustomPath.value
            else -> notifCustomPath.value
        }
        return path.isNotBlank() && File(path).let { it.isFile && it.length() > 0L }
    }

    fun notifChannelId(ctx: Context): String {
        init(ctx)
        return "messages_v${notifChannelRev.intValue}"
    }

    fun notifLikesChannelId(ctx: Context): String {
        init(ctx)
        return "ayx_status_likes_v${notifChannelRev.intValue}"
    }

    /** Returns null when notification sound is OFF, FileProvider URI for custom file, or built-in res/raw URI. */
    fun notifSoundUri(ctx: Context): Uri? {
        init(ctx)
        if (!notifEnabled.value) return null
        val path = notifCustomPath.value
        if (path.isNotBlank()) {
            val f = File(path)
            if (f.isFile && f.length() > 0L) {
                val uri = runCatching {
                    FileProvider.getUriForFile(ctx, "${ctx.packageName}.fileprovider", f)
                }.getOrNull()
                if (uri != null) {
                    runCatching {
                        ctx.grantUriPermission("com.android.systemui", uri, Intent.FLAG_GRANT_READ_URI_PERMISSION)
                    }
                    return uri
                }
            }
        }
        return Uri.parse("android.resource://${ctx.packageName}/${R.raw.ayx_notification_sound}")
    }

    fun setSlotEnabled(ctx: Context, slot: String, on: Boolean) {
        init(ctx)
        when (slot) {
            "send" -> sendEnabled.value = on
            "recv" -> recvEnabled.value = on
            else -> {
                val oldRev = notifChannelRev.intValue
                notifEnabled.value = on
                notifChannelRev.intValue = oldRev + 1
                save()
                NotificationHelper.rebuildSoundChannels(ctx, oldRev)
                return
            }
        }
        save()
    }

    fun resetToDefault(ctx: Context, slot: String) {
        init(ctx)
        val oldPath = when (slot) {
            "send" -> sendCustomPath.value.also { sendCustomPath.value = ""; sendCustomName.value = "" }
            "recv" -> recvCustomPath.value.also { recvCustomPath.value = ""; recvCustomName.value = "" }
            else -> notifCustomPath.value.also { notifCustomPath.value = ""; notifCustomName.value = "" }
        }
        if (oldPath.isNotBlank()) runCatching { File(oldPath).delete() }
        if (slot == "notif") {
            val oldRev = notifChannelRev.intValue
            notifChannelRev.intValue = oldRev + 1
            save()
            NotificationHelper.rebuildSoundChannels(ctx, oldRev)
        } else {
            save()
            reloadSlot(ctx, slot)
        }
    }

    private fun queryDisplayName(ctx: Context, uri: Uri): String {
        runCatching {
            ctx.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { c ->
                if (c.moveToFirst()) return c.getString(0)?.takeIf { it.isNotBlank() } ?: "custom_sound"
            }
        }
        return "custom_sound"
    }

    /** Copies picked audio file URI into internal filesDir/sounds/ and activates it immediately. */
    fun importCustomSound(ctx: Context, slot: String, uri: Uri): Pair<Boolean, String> {
        init(ctx)
        val appCtx = ctx.applicationContext
        val name = queryDisplayName(appCtx, uri)
        val ext = name.substringAfterLast('.', "mp3").lowercase().filter { it.isLetterOrDigit() }.ifBlank { "mp3" }
        val dir = File(appCtx.filesDir, "sounds").apply { mkdirs() }
        val dst = File(dir, "${slot}_${System.currentTimeMillis()}.$ext")
        return try {
            var total = 0L
            val ok = appCtx.contentResolver.openInputStream(uri)?.use { inp ->
                FileOutputStream(dst).use { out ->
                    val buf = ByteArray(32 * 1024)
                    while (true) {
                        val n = inp.read(buf)
                        if (n < 0) break
                        total += n
                        if (total > MAX_SOUND_BYTES) {
                            dst.delete()
                            return false to "Audio file too large (max 5 MB)"
                        }
                        out.write(buf, 0, n)
                    }
                }
                true
            } ?: false
            if (!ok || total <= 0L) {
                dst.delete()
                return false to "Could not read audio file"
            }
            val oldPath = when (slot) {
                "send" -> sendCustomPath.value.also { sendCustomPath.value = dst.absolutePath; sendCustomName.value = name; sendEnabled.value = true }
                "recv" -> recvCustomPath.value.also { recvCustomPath.value = dst.absolutePath; recvCustomName.value = name; recvEnabled.value = true }
                else -> notifCustomPath.value.also { notifCustomPath.value = dst.absolutePath; notifCustomName.value = name; notifEnabled.value = true }
            }
            if (oldPath.isNotBlank() && oldPath != dst.absolutePath) runCatching { File(oldPath).delete() }
            if (slot == "notif") {
                val oldRev = notifChannelRev.intValue
                notifChannelRev.intValue = oldRev + 1
                save()
                NotificationHelper.rebuildSoundChannels(appCtx, oldRev)
            } else {
                save()
                reloadSlot(appCtx, slot)
            }
            true to name
        } catch (e: Exception) {
            runCatching { dst.delete() }
            false to (e.message ?: "Import failed")
        }
    }

    @Synchronized
    fun preload(ctx: Context) {
        init(ctx)
        if (pool != null) return
        val appCtx = ctx.applicationContext
        val attrs = AudioAttributes.Builder()
            .setUsage(AudioAttributes.USAGE_MEDIA)
            .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
            .build()
        val sp = SoundPool.Builder()
            .setMaxStreams(4)
            .setAudioAttributes(attrs)
            .build()
        sp.setOnLoadCompleteListener { loadedPool, sampleId, status ->
            if (status != 0) return@setOnLoadCompleteListener
            if (sampleId == sendSoundId) {
                sendReady = true
                if (pendingSend) {
                    pendingSend = false
                    runCatching { loadedPool.play(sampleId, 1.0f, 1.0f, 2, 0, 1f) }
                }
            } else if (sampleId == recvSoundId) {
                recvReady = true
                if (pendingRecv) {
                    pendingRecv = false
                    runCatching { loadedPool.play(sampleId, 1.0f, 1.0f, 2, 0, 1f) }
                }
            }
        }
        pool = sp
        sendSoundId = loadSample(sp, appCtx, "send", R.raw.ayx_msg_send)
        recvSoundId = loadSample(sp, appCtx, "recv", R.raw.ayx_msg_received)
    }

    private fun loadSample(sp: SoundPool, ctx: Context, slot: String, fallbackRaw: Int): Int {
        val custom = when (slot) {
            "send" -> sendCustomPath.value
            else -> recvCustomPath.value
        }
        if (custom.isNotBlank() && File(custom).let { it.isFile && it.length() > 0L }) {
            val id = runCatching { sp.load(custom, 1) }.getOrDefault(0)
            if (id != 0) return id
        }
        return runCatching { sp.load(ctx, fallbackRaw, 1) }.getOrDefault(0)
    }

    @Synchronized
    private fun reloadSlot(ctx: Context, slot: String) {
        val appCtx = ctx.applicationContext
        val sp = pool ?: run { preload(appCtx); return }
        if (slot == "send") {
            if (sendSoundId != 0) runCatching { sp.unload(sendSoundId) }
            sendReady = false
            sendSoundId = loadSample(sp, appCtx, "send", R.raw.ayx_msg_send)
        } else if (slot == "recv") {
            if (recvSoundId != 0) runCatching { sp.unload(recvSoundId) }
            recvReady = false
            recvSoundId = loadSample(sp, appCtx, "recv", R.raw.ayx_msg_received)
        }
    }

    private fun isRingerNormal(ctx: Context): Boolean = runCatching {
        val am = ctx.getSystemService(Context.AUDIO_SERVICE) as? AudioManager
        am == null || am.ringerMode == AudioManager.RINGER_MODE_NORMAL
    }.getOrDefault(true)

    fun playSend(ctx: Context) {
        init(ctx)
        if (!sendEnabled.value || !isRingerNormal(ctx)) return
        preload(ctx)
        val sp = pool ?: return
        val sid = sendSoundId
        if (sid != 0 && sendReady) {
            runCatching { sp.play(sid, 1.0f, 1.0f, 2, 0, 1f) }
        } else if (sid != 0) {
            pendingSend = true
        }
    }

    fun playReceived(ctx: Context) {
        init(ctx)
        if (!recvEnabled.value || !isRingerNormal(ctx)) return
        val now = System.currentTimeMillis()
        val prev = lastRecvPlayAt.get()
        if (now - prev < 220L) return
        if (!lastRecvPlayAt.compareAndSet(prev, now)) return
        preload(ctx)
        val sp = pool ?: return
        val rid = recvSoundId
        if (rid != 0 && recvReady) {
            runCatching { sp.play(rid, 1.0f, 1.0f, 2, 0, 1f) }
        } else if (rid != 0) {
            pendingRecv = true
        }
    }

    fun preview(ctx: Context, slot: String) {
        init(ctx)
        val appCtx = ctx.applicationContext
        runCatching { previewPlayer?.stop(); previewPlayer?.release(); previewPlayer = null }
        if (!isEnabled(slot)) {
            AyxToast.show(appCtx, Lang.t("Sound is OFF"), Toast.LENGTH_SHORT)
            return
        }
        when (slot) {
            "send" -> {
                preload(appCtx)
                val sp = pool ?: return
                if (sendSoundId != 0 && sendReady) runCatching { sp.play(sendSoundId, 1f, 1f, 2, 0, 1f) }
                else pendingSend = true
            }
            "recv" -> {
                preload(appCtx)
                val sp = pool ?: return
                if (recvSoundId != 0 && recvReady) runCatching { sp.play(recvSoundId, 1f, 1f, 2, 0, 1f) }
                else pendingRecv = true
            }
            else -> {
                val uri = notifSoundUri(appCtx) ?: return
                runCatching {
                    val mp = MediaPlayer().apply {
                        setAudioAttributes(
                            AudioAttributes.Builder()
                                .setUsage(AudioAttributes.USAGE_MEDIA)
                                .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
                                .build(),
                        )
                        setDataSource(appCtx, uri)
                        setOnCompletionListener { runCatching { it.release() }; if (previewPlayer === it) previewPlayer = null }
                        prepare()
                        start()
                    }
                    previewPlayer = mp
                }
            }
        }
    }
}

/**
 * Dedicated Settings -> Sound page (moved out of General, placed right beneath Appearance).
 * Clean tonal hero summary + 3 sleek audio slot cards:
 *  - Message received sound
 *  - Message send sound
 *  - Notification sound
 */
@Composable
fun SoundSettingsPage() {
    val ctx = LocalContext.current
    LaunchedEffect(Unit) { AyxSoundEffects.init(ctx) }
    var pickingSlot by remember { mutableStateOf<String?>(null) }
    val audioPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        val slot = pickingSlot
        pickingSlot = null
        if (uri != null && slot != null) {
            val (ok, msg) = AyxSoundEffects.importCustomSound(ctx, slot, uri)
            AyxToast.show(ctx, if (ok) Lang.f("Sound set: %s", msg) else Lang.t(msg), Toast.LENGTH_SHORT)
        }
    }

    val recvOn = AyxSoundEffects.recvEnabled.value
    val sendOn = AyxSoundEffects.sendEnabled.value
    val notifOn = AyxSoundEffects.notifEnabled.value
    val activeCount = listOf(recvOn, sendOn, notifOn).count { it }
    val cardBg = AyxCustomThemeStore.settingsUiColorOrNull() ?: MaterialTheme.colorScheme.surfaceContainer
    val cardTxt = AyxCustomThemeStore.settingsTextColorOrNull() ?: MaterialTheme.colorScheme.onSurface
    val cardSub = cardTxt.copy(alpha = 0.66f)
    val borderCol = cardTxt.copy(alpha = 0.08f)

    Surface(
        shape = RoundedCornerShape(26.dp),
        color = cardBg,
        border = BorderStroke(1.dp, borderCol),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Box(
                    Modifier
                        .size(46.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.16f)),
                    contentAlignment = Alignment.Center,
                ) {
                    AyxIcon(Icons.Filled.Notifications, null, tint = MaterialTheme.colorScheme.primary)
                }
                Column(Modifier.weight(1f)) {
                    Text(Lang.t("Sound & Alerts"), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = cardTxt)
                    Text(
                        Lang.f("%s/3 sounds active · pick custom MP3/WAV/OGG or mute", activeCount),
                        style = MaterialTheme.typography.bodySmall,
                        color = cardSub,
                    )
                }
            }
        }
    }

    SoundSlotCard(
        title = Lang.t("Message received sound"),
        subtitle = Lang.t("Plays inside chat when a new message arrives"),
        enabled = recvOn,
        customName = AyxSoundEffects.recvCustomName.value,
        hasCustom = AyxSoundEffects.hasCustom("recv"),
        cardBg = cardBg,
        cardTxt = cardTxt,
        cardSub = cardSub,
        borderCol = borderCol,
        onToggle = { AyxSoundEffects.setSlotEnabled(ctx, "recv", it) },
        onPick = { pickingSlot = "recv"; audioPicker.launch(arrayOf("audio/*")) },
        onPreview = { AyxSoundEffects.preview(ctx, "recv") },
        onReset = {
            AyxSoundEffects.resetToDefault(ctx, "recv")
            AyxToast.show(ctx, Lang.t("Restored default received sound"), Toast.LENGTH_SHORT)
        },
    )

    SoundSlotCard(
        title = Lang.t("Message send sound"),
        subtitle = Lang.t("Plays when you send text, voice notes or stickers"),
        enabled = sendOn,
        customName = AyxSoundEffects.sendCustomName.value,
        hasCustom = AyxSoundEffects.hasCustom("send"),
        cardBg = cardBg,
        cardTxt = cardTxt,
        cardSub = cardSub,
        borderCol = borderCol,
        onToggle = { AyxSoundEffects.setSlotEnabled(ctx, "send", it) },
        onPick = { pickingSlot = "send"; audioPicker.launch(arrayOf("audio/*")) },
        onPreview = { AyxSoundEffects.preview(ctx, "send") },
        onReset = {
            AyxSoundEffects.resetToDefault(ctx, "send")
            AyxToast.show(ctx, Lang.t("Restored default send sound"), Toast.LENGTH_SHORT)
        },
    )

    SoundSlotCard(
        title = Lang.t("Notification sound"),
        subtitle = Lang.t("Used for message & status-like notifications in background"),
        enabled = notifOn,
        customName = AyxSoundEffects.notifCustomName.value,
        hasCustom = AyxSoundEffects.hasCustom("notif"),
        cardBg = cardBg,
        cardTxt = cardTxt,
        cardSub = cardSub,
        borderCol = borderCol,
        onToggle = { AyxSoundEffects.setSlotEnabled(ctx, "notif", it) },
        onPick = { pickingSlot = "notif"; audioPicker.launch(arrayOf("audio/*")) },
        onPreview = { AyxSoundEffects.preview(ctx, "notif") },
        onReset = {
            AyxSoundEffects.resetToDefault(ctx, "notif")
            AyxToast.show(ctx, Lang.t("Restored default notification sound"), Toast.LENGTH_SHORT)
        },
    )
}

@Composable
private fun SoundSlotCard(
    title: String,
    subtitle: String,
    enabled: Boolean,
    customName: String,
    hasCustom: Boolean,
    cardBg: Color,
    cardTxt: Color,
    cardSub: Color,
    borderCol: Color,
    onToggle: (Boolean) -> Unit,
    onPick: () -> Unit,
    onPreview: () -> Unit,
    onReset: () -> Unit,
) {
    Surface(
        shape = RoundedCornerShape(24.dp),
        color = cardBg,
        border = BorderStroke(1.dp, borderCol),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(
            Modifier.fillMaxWidth().padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Row(
                Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Column(Modifier.weight(1f).padding(end = 12.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold, color = cardTxt)
                    Text(subtitle, style = MaterialTheme.typography.bodySmall, color = cardSub)
                }
                Switch(checked = enabled, onCheckedChange = onToggle)
            }
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = cardTxt.copy(alpha = 0.06f),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Row(
                    Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Text(
                        when {
                            !enabled -> Lang.t("Muted (OFF)")
                            hasCustom && customName.isNotBlank() -> Lang.f("Custom: %s", customName)
                            else -> Lang.t("Built-in default chime")
                        },
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Medium,
                        color = if (!enabled) cardSub else MaterialTheme.colorScheme.primary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f),
                    )
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(
                    onClick = onPick,
                    shape = CircleShape,
                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 6.dp),
                ) { Text(Lang.t("Choose audio"), style = MaterialTheme.typography.labelMedium) }
                OutlinedButton(
                    onClick = onPreview,
                    enabled = enabled,
                    shape = CircleShape,
                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 6.dp),
                ) { Text(Lang.t("Play"), style = MaterialTheme.typography.labelMedium) }
                if (hasCustom) {
                    TextButton(
                        onClick = onReset,
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                    ) { Text(Lang.t("Reset"), style = MaterialTheme.typography.labelMedium) }
                }
            }
        }
    }
}
