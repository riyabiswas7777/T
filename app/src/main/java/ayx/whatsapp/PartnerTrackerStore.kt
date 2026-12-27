package ayx.whatsapp

import android.content.Context
import android.content.SharedPreferences
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.AccessTime
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.DonutLarge
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.PersonAdd
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import org.json.JSONArray
import org.json.JSONObject
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * General -> Track my partner (STRICTLY separate contacts only — OFF by default).
 * Caches every 1-second online flash, last-seen snapshot, online/offline session duration,
 * status upload timestamps, and "viewed my status" timestamps locally on-device.
 */
object PartnerTrackerStore {
    private const val PREF = "ayx_partner_tracker_v1"

    data class OnlineSession(
        val startMs: Long,
        val endMs: Long, // 0L if still online
    ) {
        val durationMs: Long
            get() = if (endMs > startMs) endMs - startMs
            else (System.currentTimeMillis() - startMs).coerceAtLeast(0L)
    }

    data class StatusEvent(val id: String, val ts: Long, val mediaType: String)
    data class ViewEvent(val statusId: String, val ts: Long)

    data class PartnerRecord(
        val jid: String,
        val displayName: String = "",
        val onlineNow: Boolean = false,
        val currentStartMs: Long = 0L,
        val lastSeenSec: Long = 0L,
        val lastSeenCachedAt: Long = 0L,
        val sessions: List<OnlineSession> = emptyList(),
        val statusUploads: List<StatusEvent> = emptyList(),
        val statusViewsOfMe: List<ViewEvent> = emptyList(),
    )

    val enabled = mutableStateOf(false)
    val trackedJids = mutableStateOf<List<String>>(emptyList())
    val records = mutableStateOf<Map<String, PartnerRecord>>(emptyMap())
    val infoShown = mutableStateOf(false)

    private var prefs: SharedPreferences? = null
    private val lock = Any()

    fun init(ctx: Context) {
        if (prefs != null) return
        val p = ctx.applicationContext.getSharedPreferences(PREF, Context.MODE_PRIVATE)
        prefs = p
        enabled.value = p.getBoolean("enabled", false)
        infoShown.value = p.getBoolean("infoShown", false)
        trackedJids.value = p.getStringSet("jids", emptySet()).orEmpty().toList()
        records.value = loadRecords(p.getString("records_json", "{}") ?: "{}")
    }

    private fun loadRecords(raw: String): Map<String, PartnerRecord> = runCatching {
        val obj = JSONObject(raw)
        val out = LinkedHashMap<String, PartnerRecord>()
        val keys = obj.keys()
        while (keys.hasNext()) {
            val k = keys.next()
            val o = obj.optJSONObject(k) ?: continue
            val sessArr = o.optJSONArray("sessions") ?: JSONArray()
            val sessions = (0 until sessArr.length()).mapNotNull { i ->
                val so = sessArr.optJSONObject(i) ?: return@mapNotNull null
                OnlineSession(so.optLong("s", 0L), so.optLong("e", 0L))
            }
            val upArr = o.optJSONArray("uploads") ?: JSONArray()
            val uploads = (0 until upArr.length()).mapNotNull { i ->
                val uo = upArr.optJSONObject(i) ?: return@mapNotNull null
                StatusEvent(uo.optString("id"), uo.optLong("ts", 0L), uo.optString("type", "status"))
            }
            val vwArr = o.optJSONArray("views") ?: JSONArray()
            val views = (0 until vwArr.length()).mapNotNull { i ->
                val vo = vwArr.optJSONObject(i) ?: return@mapNotNull null
                ViewEvent(vo.optString("sid"), vo.optLong("ts", 0L))
            }
            out[k] = PartnerRecord(
                jid = k,
                displayName = o.optString("name", ""),
                onlineNow = o.optBoolean("onlineNow", false),
                currentStartMs = o.optLong("curStart", 0L),
                lastSeenSec = o.optLong("lastSeen", 0L),
                lastSeenCachedAt = o.optLong("lsAt", 0L),
                sessions = sessions,
                statusUploads = uploads,
                statusViewsOfMe = views,
            )
        }
        out
    }.getOrDefault(emptyMap())

    private fun persistRecords(map: Map<String, PartnerRecord>) {
        val obj = JSONObject()
        for ((k, r) in map) {
            val o = JSONObject()
                .put("name", r.displayName)
                .put("onlineNow", r.onlineNow)
                .put("curStart", r.currentStartMs)
                .put("lastSeen", r.lastSeenSec)
                .put("lsAt", r.lastSeenCachedAt)
            val sa = JSONArray()
            r.sessions.take(50).forEach { s -> sa.put(JSONObject().put("s", s.startMs).put("e", s.endMs)) }
            o.put("sessions", sa)
            val ua = JSONArray()
            r.statusUploads.take(30).forEach { u -> ua.put(JSONObject().put("id", u.id).put("ts", u.ts).put("type", u.mediaType)) }
            o.put("uploads", ua)
            val va = JSONArray()
            r.statusViewsOfMe.take(30).forEach { v -> va.put(JSONObject().put("sid", v.statusId).put("ts", v.ts)) }
            o.put("views", va)
            obj.put(k, o)
        }
        prefs?.edit()?.putString("records_json", obj.toString())?.apply()
    }

    fun setEnabled(ctx: Context, on: Boolean) {
        init(ctx)
        enabled.value = on
        prefs?.edit()?.putBoolean("enabled", on)?.apply()
    }

    fun markInfoShown(ctx: Context) {
        init(ctx)
        infoShown.value = true
        prefs?.edit()?.putBoolean("infoShown", true)?.apply()
    }

    fun saveTrackedJids(ctx: Context, jids: List<String>) {
        init(ctx)
        val clean = jids.distinct().take(25)
        trackedJids.value = clean
        prefs?.edit()?.putStringSet("jids", clean.toSet())?.apply()
    }

    fun clearHistory(ctx: Context, jid: String? = null) {
        init(ctx)
        synchronized(lock) {
            val next = if (jid == null) emptyMap() else records.value - jid
            persistRecords(next)
            AyxSync.runOnMain { records.value = next }
        }
    }

    private fun digitsOf(j: String): String =
        j.substringBefore("@").substringBefore(":").filter { it.isDigit() }

    private fun matchTrackedKey(rawJid: String): String? {
        if (!enabled.value) return null
        val list = trackedJids.value
        if (list.isEmpty()) return null
        if (rawJid in list) return rawJid
        val d = digitsOf(rawJid)
        if (d.length >= 7 && !rawJid.endsWith("@lid")) {
            return list.firstOrNull { !it.endsWith("@lid") && digitsOf(it) == d }
        }
        return null
    }

    /** Captures even a 1-second online or last-seen flash and persists immediately. */
    fun onPresenceSample(ctx: Context, rawJid: String, presence: GatewayClient.Presence) {
        init(ctx)
        val key = matchTrackedKey(rawJid) ?: return
        val now = System.currentTimeMillis()
        synchronized(lock) {
            val map = records.value.toMutableMap()
            val cur = map[key] ?: PartnerRecord(jid = key)
            val resolvedName = ContactStore.nameFor(key)?.takeIf { it.isNotBlank() } ?: cur.displayName
            var sessions = cur.sessions
            var onlineNow = cur.onlineNow
            var curStart = cur.currentStartMs
            var lastSeen = cur.lastSeenSec
            var lsAt = cur.lastSeenCachedAt
            var changed = false

            if (presence.lastSeen > 0L && presence.lastSeen >= lastSeen) {
                if (presence.lastSeen != lastSeen || lsAt == 0L) {
                    lastSeen = presence.lastSeen
                    lsAt = now
                    changed = true
                }
            }
            if (presence.online && !onlineNow) {
                onlineNow = true
                curStart = now
                sessions = (listOf(OnlineSession(now, 0L)) + sessions).take(50)
                changed = true
            } else if (!presence.online && onlineNow) {
                onlineNow = false
                val start = if (curStart > 0L) curStart else now
                curStart = 0L
                val updated = sessions.toMutableList()
                if (updated.isNotEmpty() && updated[0].endMs == 0L) {
                    updated[0] = updated[0].copy(endMs = now)
                } else {
                    updated.add(0, OnlineSession(start, now))
                }
                sessions = updated.take(50)
                if (lastSeen <= 0L || now / 1000L > lastSeen) {
                    lastSeen = now / 1000L
                    lsAt = now
                }
                changed = true
            }
            if (resolvedName != cur.displayName) changed = true
            if (changed) {
                map[key] = cur.copy(
                    displayName = resolvedName,
                    onlineNow = onlineNow,
                    currentStartMs = curStart,
                    lastSeenSec = lastSeen,
                    lastSeenCachedAt = lsAt,
                    sessions = sessions,
                )
                persistRecords(map)
                AyxSync.runOnMain { records.value = map }
            }
        }
    }

    fun onStatusUploaded(ctx: Context, st: GatewayClient.StatusItem) {
        init(ctx)
        if (st.mine || st.deleted) return
        val id = st.id ?: return
        val key = matchTrackedKey(st.sender) ?: return
        synchronized(lock) {
            val map = records.value.toMutableMap()
            val cur = map[key] ?: PartnerRecord(jid = key)
            if (cur.statusUploads.any { it.id == id }) return
            val nm = ContactStore.nameFor(key)?.takeIf { it.isNotBlank() } ?: st.name.ifBlank { cur.displayName }
            val next = (listOf(StatusEvent(id, if (st.ts > 0L) st.ts else System.currentTimeMillis(), st.mediaType ?: "text")) + cur.statusUploads).take(30)
            map[key] = cur.copy(displayName = nm, statusUploads = next)
            persistRecords(map)
            AyxSync.runOnMain { records.value = map }
        }
    }

    fun onMyStatusViewed(ctx: Context, viewerJid: String, statusId: String, ts: Long) {
        init(ctx)
        val key = matchTrackedKey(viewerJid) ?: return
        synchronized(lock) {
            val map = records.value.toMutableMap()
            val cur = map[key] ?: PartnerRecord(jid = key)
            if (cur.statusViewsOfMe.any { it.statusId == statusId }) return
            val nm = ContactStore.nameFor(key)?.takeIf { it.isNotBlank() } ?: cur.displayName
            val next = (listOf(ViewEvent(statusId, if (ts > 0L) ts else System.currentTimeMillis())) + cur.statusViewsOfMe).take(30)
            map[key] = cur.copy(displayName = nm, statusViewsOfMe = next)
            persistRecords(map)
            AyxSync.runOnMain { records.value = map }
        }
    }
}

private fun fmtPartnerTime(ms: Long): String {
    if (ms <= 0L) return "—"
    return SimpleDateFormat("dd MMM, h:mm:ss a", Locale.getDefault()).format(Date(ms))
}

private fun fmtDuration(ms: Long): String {
    val sec = (ms / 1000L).coerceAtLeast(1L)
    val h = sec / 3600L
    val m = (sec % 3600L) / 60L
    val s = sec % 60L
    return when {
        h > 0 -> "${h}h ${m}m"
        m > 0 -> "${m}m ${s}s"
        else -> "${s}s"
    }
}

/**
 * Settings -> General -> Track my partner section (strictly separate contacts only).
 */
@Composable
fun PartnerTrackerSection(
    onOpenPicker: () -> Unit,
    onOpenDashboard: () -> Unit,
) {
    val ctx = LocalContext.current
    val on by PartnerTrackerStore.enabled
    val tracked by PartnerTrackerStore.trackedJids
    var showInfo by remember { mutableStateOf(false) }

    SettingsGroup(Lang.t("Track my partner")) {
        Row(
            Modifier.fillMaxWidth().padding(vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f).padding(end = 12.dp)) {
                PartnerIconChip(Icons.Filled.Favorite, Color(0xFFFF4F81))
                Spacer(Modifier.width(12.dp))
                Column {
                    Text(Lang.t("Track my partner"), style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.Medium)
                    Text(
                        Lang.t("Separate contacts only · logs online times, last seen & status activity"),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            Switch(
                checked = on,
                onCheckedChange = { wantOn ->
                    if (wantOn && !PartnerTrackerStore.infoShown.value) {
                        showInfo = true
                    }
                    PartnerTrackerStore.setEnabled(ctx, wantOn)
                },
            )
        }
        if (on) {
            UiDivider()
            PartnerActionRow(
                Icons.Filled.PersonAdd,
                Color(0xFFFF4F81),
                if (tracked.isEmpty()) Lang.t("Select contacts to track (required)") else Lang.f("Tracking %s contact(s)", tracked.size),
                Lang.t("Pick 1 or up to 7 contacts together — ads apply per selection change"),
            ) { onOpenPicker() }
            if (tracked.isNotEmpty()) {
                PartnerActionRow(
                    Icons.Filled.AccessTime,
                    Color(0xFF4DD0C4),
                    Lang.t("View tracking activity"),
                    Lang.t("Online sessions, duration, cached last seen & status uploads/views"),
                ) { onOpenDashboard() }
            }
        }
    }

    if (showInfo) {
        AlertDialog(
            onDismissRequest = { showInfo = false; PartnerTrackerStore.markInfoShown(ctx) },
            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
            tonalElevation = 0.dp,
            icon = { AyxIcon(Icons.Filled.Info, null, tint = Color(0xFFFF4F81)) },
            title = { Text(Lang.t("How Partner Tracking works"), fontWeight = FontWeight.Bold) },
            text = {
                Text(
                    Lang.t("• Only selected contacts are tracked (never Everyone).\n") +
                        Lang.t("• Online tracking only works for contacts whose Last Seen is visible to you.\n") +
                        Lang.t("• Even a 1-second online or last-seen flash is cached and saved on your device.\n") +
                        Lang.t("• Tracks online sessions, exact duration, status uploads & when they view your status.\n") +
                        Lang.t("• Selecting 1–7 contacts saves in one ad verification; changing contacts requires verifying again."),
                    style = MaterialTheme.typography.bodySmall,
                )
            },
            confirmButton = {
                TextButton(onClick = { showInfo = false; PartnerTrackerStore.markInfoShown(ctx) }) {
                    Text(Lang.t("Got it"))
                }
            },
        )
    }
}

/**
 * Rounded-header separate contact picker strictly for Track my partner (1..7 batch, NO Everyone option).
 */
@Composable
fun PartnerContactPickerDialog(
    initialJids: List<String>,
    onDismiss: () -> Unit,
    onSaveRequest: (List<String>) -> Unit,
) {
    val ctx = LocalContext.current
    var picked by remember { mutableStateOf(initialJids.toSet()) }
    var chats by remember { mutableStateOf<List<GatewayClient.ChatInfo>>(emptyList()) }
    var loaded by remember { mutableStateOf(false) }
    var query by remember { mutableStateOf("") }
    var searchOpen by remember { mutableStateOf(false) }
    val dpCache = remember { mutableStateMapOf<String, ImageBitmap?>() }
    val dark = MaterialTheme.colorScheme.surface.luminance() < 0.5f
    val corner = AyxUiPrefs.cornerDp.intValue.coerceAtLeast(24).dp
    val accent = Color(0xFFFF4F81)

    LaunchedEffect(Unit) {
        val fresh = GatewayClient.getChats()
            .filter { it.jid.endsWith("@s.whatsapp.net") || it.jid.endsWith("@lid") }
            .sortedByDescending { it.lastTs }
        chats = fresh
        loaded = true
    }
    val shown = chats.filter {
        query.isBlank() ||
            (ContactStore.nameFor(it.jid) ?: it.name).contains(query, true) ||
            it.jid.substringBefore("@").contains(query)
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false),
    ) {
        Column(
            Modifier.fillMaxSize().background(AyxUiPrefs.frameBg(dark)).statusBarsPadding().navigationBarsPadding(),
        ) {
            // Matching original rounded header style
            Row(
                Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                AyxGlassCircle(onClick = onDismiss) {
                    AyxIcon(Icons.AutoMirrored.Filled.ArrowBack, "back")
                }
                Spacer(Modifier.width(10.dp))
                Column(Modifier.weight(1f)) {
                    Text(Lang.t("Track my partner"), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = Color.White, maxLines = 1)
                    Text(
                        if (picked.isEmpty()) Lang.t("Select 1 to 7 contacts") else Lang.f("%s selected (1 ad batch)", picked.size),
                        style = MaterialTheme.typography.labelSmall,
                        color = Color.White.copy(alpha = 0.68f),
                    )
                }
                AyxGlassCircle(onClick = { searchOpen = !searchOpen; if (!searchOpen) query = "" }) {
                    AyxIcon(Icons.Filled.Search, "search")
                }
            }
            // Rounded top sheet body
            Surface(
                shape = RoundedCornerShape(topStart = corner, topEnd = corner),
                color = MaterialTheme.colorScheme.background,
                modifier = Modifier.fillMaxSize(),
            ) {
                Box(Modifier.fillMaxSize()) {
                    Column(Modifier.fillMaxSize()) {
                        if (searchOpen) {
                            OutlinedTextField(
                                value = query,
                                onValueChange = { query = it },
                                placeholder = { Text(Lang.t("Search contacts…")) },
                                singleLine = true,
                                shape = RoundedCornerShape(16.dp),
                                modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 10.dp),
                            )
                        }
                        if (!loaded) {
                            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                                CircularProgressIndicator(color = accent)
                            }
                        } else {
                            LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(top = 8.dp, bottom = 92.dp)) {
                                items(shown, key = { it.jid }) { c ->
                                    val label = ContactStore.nameFor(c.jid)?.takeIf { it.isNotBlank() }
                                        ?: c.name.ifBlank { c.jid.substringBefore("@") }
                                    val isSel = c.jid in picked
                                    Row(
                                        Modifier
                                            .fillMaxWidth()
                                            .clickable {
                                                picked = when {
                                                    isSel -> picked - c.jid
                                                    picked.size >= 7 -> {
                                                        AyxToast.show(ctx, Lang.t("Max 7 contacts per selection"), android.widget.Toast.LENGTH_SHORT)
                                                        picked
                                                    }
                                                    else -> picked + c.jid
                                                }
                                            }
                                            .padding(horizontal = 16.dp, vertical = 10.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                    ) {
                                        Avatar(c.jid, label, dpCache, 44.dp)
                                        Spacer(Modifier.width(12.dp))
                                        Column(Modifier.weight(1f)) {
                                            Text(label, style = MaterialTheme.typography.bodyLarge, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                            if (!c.jid.endsWith("@lid")) {
                                                Text("+${c.jid.substringBefore('@')}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                            }
                                        }
                                        Box(
                                            Modifier.size(24.dp).clip(CircleShape)
                                                .background(if (isSel) accent else Color.Transparent)
                                                .border(1.5.dp, if (isSel) accent else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.55f), CircleShape),
                                            contentAlignment = Alignment.Center,
                                        ) {
                                            if (isSel) Icon(Icons.Filled.Check, null, tint = Color.White, modifier = Modifier.size(15.dp))
                                        }
                                    }
                                }
                            }
                        }
                    }
                    Button(
                        onClick = { if (picked.isNotEmpty()) onSaveRequest(picked.toList()) },
                        enabled = picked.isNotEmpty(),
                        shape = CircleShape,
                        colors = ButtonDefaults.buttonColors(containerColor = accent, contentColor = Color.White),
                        modifier = Modifier.align(Alignment.BottomCenter).padding(horizontal = 20.dp, vertical = 16.dp).fillMaxWidth().height(52.dp),
                    ) {
                        Icon(Icons.Filled.Check, null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text(
                            if (picked.isEmpty()) Lang.t("Select at least 1 contact") else Lang.f("Save %s contact(s)", picked.size),
                            fontWeight = FontWeight.Bold,
                        )
                    }
                }
            }
        }
    }
}

/** Rounded-header dashboard displaying every tracked contact's cached sessions, last seen & status activity. */
@Composable
fun PartnerTrackerDashboardDialog(onClose: () -> Unit) {
    val ctx = LocalContext.current
    val tracked by PartnerTrackerStore.trackedJids
    val recMap by PartnerTrackerStore.records
    val dpCache = remember { mutableStateMapOf<String, ImageBitmap?>() }
    val dark = MaterialTheme.colorScheme.surface.luminance() < 0.5f
    val corner = AyxUiPrefs.cornerDp.intValue.coerceAtLeast(24).dp
    val accent = Color(0xFFFF4F81)

    Dialog(
        onDismissRequest = onClose,
        properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false),
    ) {
        Column(
            Modifier.fillMaxSize().background(AyxUiPrefs.frameBg(dark)).statusBarsPadding().navigationBarsPadding(),
        ) {
            Row(
                Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                AyxGlassCircle(onClick = onClose) {
                    AyxIcon(Icons.AutoMirrored.Filled.ArrowBack, "back")
                }
                Spacer(Modifier.width(10.dp))
                Column(Modifier.weight(1f)) {
                    Text(Lang.t("Partner Activity"), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = Color.White)
                    Text(Lang.t("Cached online sessions, last seen & statuses"), style = MaterialTheme.typography.labelSmall, color = Color.White.copy(alpha = 0.68f))
                }
                if (recMap.isNotEmpty()) {
                    TextButton(onClick = { PartnerTrackerStore.clearHistory(ctx) }) {
                        Text(Lang.t("Clear"), color = Color(0xFFFF6961))
                    }
                }
            }
            Surface(
                shape = RoundedCornerShape(topStart = corner, topEnd = corner),
                color = MaterialTheme.colorScheme.background,
                modifier = Modifier.fillMaxSize(),
            ) {
                LazyColumn(
                    Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    if (tracked.isEmpty()) {
                        item {
                            Text(Lang.t("No contacts selected yet."), color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(16.dp))
                        }
                    }
                    items(tracked, key = { it }) { jid ->
                        val r = recMap[jid] ?: PartnerTrackerStore.PartnerRecord(jid = jid)
                        val title = ContactStore.nameFor(jid)?.takeIf { it.isNotBlank() }
                            ?: r.displayName.ifBlank { if (jid.endsWith("@lid")) "Tracked contact" else "+${jid.substringBefore('@')}" }
                        val todayStart = java.util.Calendar.getInstance().apply {
                            set(java.util.Calendar.HOUR_OF_DAY, 0); set(java.util.Calendar.MINUTE, 0)
                            set(java.util.Calendar.SECOND, 0); set(java.util.Calendar.MILLISECOND, 0)
                        }.timeInMillis
                        val todayMs = r.sessions.filter { it.startMs >= todayStart }.sumOf { it.durationMs }

                        Surface(
                            shape = RoundedCornerShape(22.dp),
                            color = MaterialTheme.colorScheme.surfaceContainer,
                            border = BorderStroke(1.dp, if (r.onlineNow) Color(0xFF25D366).copy(alpha = 0.45f) else MaterialTheme.colorScheme.onSurface.copy(alpha = 0.08f)),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Avatar(jid, title, dpCache, 44.dp)
                                    Spacer(Modifier.width(12.dp))
                                    Column(Modifier.weight(1f)) {
                                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                            Text(title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                            if (r.onlineNow) {
                                                Box(Modifier.size(8.dp).clip(CircleShape).background(Color(0xFF25D366)))
                                                Text("ONLINE", color = Color(0xFF25D366), fontSize = 10.sp, fontWeight = FontWeight.Bold)
                                            }
                                        }
                                        Text(
                                            when {
                                                r.onlineNow && r.currentStartMs > 0L -> "Active now · ${fmtDuration(System.currentTimeMillis() - r.currentStartMs)}"
                                                r.lastSeenSec > 0L -> "Cached last seen: ${fmtPartnerTime(r.lastSeenSec * 1000L)}"
                                                else -> "Waiting for visible last seen / online signal…"
                                            },
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                    }
                                    OutlinedButton(
                                        onClick = { PartnerTrackerStore.clearHistory(ctx, jid) },
                                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                                        shape = CircleShape,
                                    ) {
                                        Icon(Icons.Filled.DeleteOutline, null, modifier = Modifier.size(16.dp))
                                    }
                                }
                                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    MiniStatPill(Lang.t("Today online"), if (todayMs > 0L) fmtDuration(todayMs) else "0s", accent, Modifier.weight(1f))
                                    MiniStatPill(Lang.t("Statuses"), "${r.statusUploads.size}", Color(0xFF25D366), Modifier.weight(1f))
                                    MiniStatPill(Lang.t("Viewed mine"), "${r.statusViewsOfMe.size}", Color(0xFF4DD0C4), Modifier.weight(1f))
                                }
                                if (r.sessions.isNotEmpty()) {
                                    HorizontalDivider(color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.08f))
                                    Text(Lang.t("Recent online sessions"), style = MaterialTheme.typography.labelMedium, color = accent, fontWeight = FontWeight.SemiBold)
                                    r.sessions.take(5).forEach { s ->
                                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                            Text(fmtPartnerTime(s.startMs), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurface)
                                            Text(
                                                if (s.endMs == 0L) "Now · ${fmtDuration(s.durationMs)}" else fmtDuration(s.durationMs),
                                                style = MaterialTheme.typography.labelSmall,
                                                fontWeight = FontWeight.SemiBold,
                                                color = if (s.endMs == 0L) Color(0xFF25D366) else MaterialTheme.colorScheme.onSurfaceVariant,
                                            )
                                        }
                                    }
                                }
                                if (r.statusUploads.isNotEmpty() || r.statusViewsOfMe.isNotEmpty()) {
                                    HorizontalDivider(color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.08f))
                                    r.statusUploads.firstOrNull()?.let { u ->
                                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                            Icon(Icons.Filled.DonutLarge, null, tint = Color(0xFF25D366), modifier = Modifier.size(14.dp))
                                            Text("Last status upload: ${fmtPartnerTime(u.ts)} (${u.mediaType})", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                        }
                                    }
                                    r.statusViewsOfMe.firstOrNull()?.let { v ->
                                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                            Icon(Icons.Filled.Visibility, null, tint = Color(0xFF4DD0C4), modifier = Modifier.size(14.dp))
                                            Text("Last viewed my status: ${fmtPartnerTime(v.ts)}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun PartnerIconChip(icon: androidx.compose.ui.graphics.vector.ImageVector, tint: Color) {
    Box(
        Modifier.size(38.dp).clip(RoundedCornerShape(12.dp)).background(tint.copy(alpha = 0.16f)),
        contentAlignment = Alignment.Center,
    ) {
        Icon(icon, null, tint = tint, modifier = Modifier.size(20.dp))
    }
}

@Composable
private fun PartnerActionRow(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    tint: Color,
    title: String,
    subtitle: String? = null,
    onClick: () -> Unit,
) {
    Row(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).clickable(onClick = onClick).padding(vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        PartnerIconChip(icon, tint)
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.Medium)
            if (!subtitle.isNullOrBlank()) {
                Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}

@Composable
private fun MiniStatPill(label: String, value: String, color: Color, modifier: Modifier) {
    Column(
        modifier.clip(RoundedCornerShape(14.dp)).background(color.copy(alpha = 0.12f)).padding(horizontal = 10.dp, vertical = 7.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(value, color = color, fontWeight = FontWeight.Bold, fontSize = 13.sp, maxLines = 1)
        Text(label, color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 10.sp, maxLines = 1)
    }
}
