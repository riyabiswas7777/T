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
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.PersonAdd
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.window.DialogWindowProvider
import androidx.core.view.WindowCompat
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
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
import kotlinx.coroutines.delay
import org.json.JSONArray
import org.json.JSONObject
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

/**
 * General -> Track my partner (STRICTLY separate contacts only — OFF by default).
 * Caches every 1-second online flash, arrival/departure session & last-seen snapshot locally.
 */
object PartnerTrackerStore {
    private const val PREF = "ayx_partner_tracker_v1"
    private const val MAX_SESSIONS = 200

    data class OnlineSession(
        val startMs: Long,
        val endMs: Long, // 0L if still online
    ) {
        fun durationMs(nowMs: Long = System.currentTimeMillis()): Long =
            if (endMs > startMs) endMs - startMs
            else (nowMs - startMs).coerceAtLeast(0L)
    }

    data class PartnerRecord(
        val jid: String,
        val displayName: String = "",
        val onlineNow: Boolean = false,
        val currentStartMs: Long = 0L,
        val lastSeenSec: Long = 0L,
        val lastSeenCachedAt: Long = 0L,
        val sessions: List<OnlineSession> = emptyList(),
    )

    val enabled = mutableStateOf(false)
    val trackedJids = mutableStateOf<List<String>>(emptyList())
    val records = mutableStateOf<Map<String, PartnerRecord>>(emptyMap())
    val infoShown = mutableStateOf(false)
    val pickerOpen = mutableStateOf(false)
    val pendingGateJids = mutableStateOf<List<String>>(emptyList())
    val gateRequestSeq = mutableStateOf(0)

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
            }.take(MAX_SESSIONS)
            out[k] = PartnerRecord(
                jid = k,
                displayName = o.optString("name", ""),
                onlineNow = o.optBoolean("onlineNow", false),
                currentStartMs = o.optLong("curStart", 0L),
                lastSeenSec = o.optLong("lastSeen", 0L),
                lastSeenCachedAt = o.optLong("lsAt", 0L),
                sessions = sessions,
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
            r.sessions.take(MAX_SESSIONS).forEach { s ->
                sa.put(JSONObject().put("s", s.startMs).put("e", s.endMs))
            }
            o.put("sessions", sa)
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
                sessions = (listOf(OnlineSession(now, 0L)) + sessions).take(MAX_SESSIONS)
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
                sessions = updated.take(MAX_SESSIONS)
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
}

private fun fmtPartnerClock(ms: Long): String {
    if (ms <= 0L) return "—"
    return SimpleDateFormat("h:mm a", Locale.getDefault()).format(Date(ms)).lowercase(Locale.getDefault())
}

private fun fmtPartnerDateTime(ms: Long): String {
    if (ms <= 0L) return "—"
    return SimpleDateFormat("dd MMM, h:mm a", Locale.getDefault()).format(Date(ms))
}

private fun dayStartMs(offsetDays: Int = 0): Long {
    val c = Calendar.getInstance()
    c.add(Calendar.DAY_OF_YEAR, offsetDays)
    c.set(Calendar.HOUR_OF_DAY, 0)
    c.set(Calendar.MINUTE, 0)
    c.set(Calendar.SECOND, 0)
    c.set(Calendar.MILLISECOND, 0)
    return c.timeInMillis
}

private fun dayBucketLabel(ms: Long): String {
    val today = dayStartMs(0)
    val yesterday = dayStartMs(-1)
    return when {
        ms >= today -> Lang.t("Today")
        ms >= yesterday -> Lang.t("Yesterday")
        else -> SimpleDateFormat("dd MMM yyyy", Locale.getDefault()).format(Date(ms))
    }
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
 * Compact Settings -> General entry row that opens the dedicated Track my partner page.
 */
@Composable
fun PartnerTrackerSection(
    onOpenPage: () -> Unit,
) {
    val on by PartnerTrackerStore.enabled
    val tracked by PartnerTrackerStore.trackedJids

    SettingsGroup(Lang.t("Track my partner")) {
        PartnerActionRow(
            Icons.Filled.Favorite,
            Color(0xFFFF4F81),
            Lang.t("Track my partner"),
            when {
                !on -> Lang.t("Off · tap to configure & view online times")
                tracked.isEmpty() -> Lang.t("On · select 1–7 contacts to track")
                else -> Lang.f("Tracking %s contact(s) · view activity", tracked.size)
            },
        ) { onOpenPage() }
    }
}

/**
 * Unified Settings sub-page ("partnertrack"): uses the EXACT same header as General / Appearance / About
 * (zero Dialog window, zero status-bar bleed). Holds toggle, contact selector & live arrival/departure cards.
 */
@Composable
fun PartnerTrackerPage(
    onOpenPicker: () -> Unit,
) {
    val ctx = LocalContext.current
    val on by PartnerTrackerStore.enabled
    val tracked by PartnerTrackerStore.trackedJids
    val recMap by PartnerTrackerStore.records
    val dpCache = remember { mutableStateMapOf<String, ImageBitmap?>() }
    val expandedSessions = remember { mutableStateMapOf<String, Boolean>() }
    val dark = MaterialTheme.colorScheme.surface.luminance() < 0.5f
    val cardBg = AyxCustomThemeStore.settingsUiColorOrNull() ?: MaterialTheme.colorScheme.surfaceContainer
    val cardTxt = AyxCustomThemeStore.settingsTextColorOrNull() ?: MaterialTheme.colorScheme.onSurface
    val cardSub = cardTxt.copy(alpha = 0.66f)
    val tileBg = if (dark) cardTxt.copy(alpha = 0.06f) else Color.Black.copy(alpha = 0.045f)
    val borderCol = cardTxt.copy(alpha = 0.08f)
    val onlineGreen = Color(0xFF25D366)
    var showInfo by remember { mutableStateOf(false) }
    var nowMs by remember { mutableLongStateOf(System.currentTimeMillis()) }

    LaunchedEffect(Unit) {
        while (true) {
            delay(1000L)
            nowMs = System.currentTimeMillis()
        }
    }

    SettingsGroup(Lang.t("Controls")) {
        Row(
            Modifier.fillMaxWidth().padding(vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f).padding(end = 12.dp)) {
                PartnerIconChip(Icons.Filled.Favorite, Color(0xFFFF4F81))
                Spacer(Modifier.width(12.dp))
                Column {
                    Text(Lang.t("Enable partner tracking"), style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.Medium)
                    Text(
                        Lang.t("Separate contacts only · arrival, departure & duration"),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            Switch(
                checked = on,
                onCheckedChange = { wantOn ->
                    if (wantOn && !PartnerTrackerStore.infoShown.value) showInfo = true
                    PartnerTrackerStore.setEnabled(ctx, wantOn)
                },
            )
        }
        UiDivider()
        PartnerActionRow(
            Icons.Filled.PersonAdd,
            Color(0xFFFF4F81),
            if (tracked.isEmpty()) Lang.t("Select contacts to track (required)") else Lang.f("Tracked contacts (%s/7)", tracked.size),
            Lang.t("Pick 1 or up to 7 contacts together — ads apply per selection change"),
        ) { onOpenPicker() }
        if (recMap.isNotEmpty()) {
            UiDivider()
            PartnerActionRow(
                Icons.Filled.DeleteOutline,
                Color(0xFFFF6961),
                Lang.t("Clear all history"),
                Lang.t("Remove locally cached online sessions"),
            ) { PartnerTrackerStore.clearHistory(ctx) }
        }
    }

    if (on) {
        if (tracked.isEmpty()) {
            Surface(
                shape = RoundedCornerShape(24.dp),
                color = cardBg,
                border = BorderStroke(1.dp, borderCol),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(Modifier.padding(20.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(Lang.t("No contacts selected yet"), style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold, color = cardTxt)
                    Text(Lang.t("Tap Select contacts above to begin recording online arrival & departure times."), style = MaterialTheme.typography.bodySmall, color = cardSub)
                }
            }
        } else {
            tracked.forEach { jid ->
                val r = recMap[jid] ?: PartnerTrackerStore.PartnerRecord(jid = jid)
                val title = ContactStore.nameFor(jid)?.takeIf { it.isNotBlank() }
                    ?: r.displayName.ifBlank { if (jid.endsWith("@lid")) Lang.t("Tracked contact") else "+${jid.substringBefore('@')}" }
                val todayStart = dayStartMs(0)
                val todayMs = r.sessions.filter { it.startMs >= todayStart }.sumOf { it.durationMs(nowMs) }
                val lastSession = r.sessions.firstOrNull()
                val showAll = expandedSessions[jid] == true
                val visibleSessions = if (showAll) r.sessions else r.sessions.take(12)
                val grouped = visibleSessions.groupBy { dayBucketLabel(it.startMs) }

                Surface(
                    shape = RoundedCornerShape(24.dp),
                    color = cardBg,
                    border = BorderStroke(1.dp, if (r.onlineNow) onlineGreen.copy(alpha = 0.35f) else borderCol),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Avatar(jid, title, dpCache, 44.dp)
                            Spacer(Modifier.width(12.dp))
                            Column(Modifier.weight(1f)) {
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    Text(title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold, color = cardTxt, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    if (r.onlineNow) {
                                        Box(Modifier.size(7.dp).clip(CircleShape).background(onlineGreen))
                                        Text(Lang.t("Online"), color = onlineGreen, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
                                    }
                                }
                                Text(
                                    when {
                                        r.onlineNow && r.currentStartMs > 0L ->
                                            "${fmtPartnerClock(r.currentStartMs)} → ${Lang.t("Online now")} · ${fmtDuration(nowMs - r.currentStartMs)}"
                                        r.lastSeenSec > 0L ->
                                            Lang.f("Last seen %s", fmtPartnerDateTime(r.lastSeenSec * 1000L))
                                        else -> Lang.t("Waiting for visible online / last seen…")
                                    },
                                    style = MaterialTheme.typography.bodySmall,
                                    color = if (r.onlineNow) onlineGreen.copy(alpha = 0.90f) else cardSub,
                                )
                            }
                            Surface(
                                onClick = { PartnerTrackerStore.clearHistory(ctx, jid) },
                                shape = CircleShape,
                                color = tileBg,
                                border = BorderStroke(1.dp, borderCol),
                                modifier = Modifier.size(38.dp),
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(Icons.Filled.DeleteOutline, Lang.t("Clear history"), tint = cardSub, modifier = Modifier.size(18.dp))
                                }
                            }
                        }

                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            PartnerStatTile(Lang.t("Today online"), if (todayMs > 0L) fmtDuration(todayMs) else "0s", tileBg, if (r.onlineNow) onlineGreen else cardTxt, cardSub, Modifier.weight(1f))
                            PartnerStatTile(Lang.t("Sessions"), "${r.sessions.size}", tileBg, cardTxt, cardSub, Modifier.weight(1f))
                            PartnerStatTile(Lang.t("Last duration"), if (lastSession != null) fmtDuration(lastSession.durationMs(nowMs)) else "—", tileBg, cardTxt, cardSub, Modifier.weight(1f))
                        }

                        if (r.sessions.isEmpty()) {
                            Text(Lang.t("No online sessions recorded yet."), style = MaterialTheme.typography.bodySmall, color = cardSub)
                        } else {
                            HorizontalDivider(color = borderCol)
                            grouped.forEach { (dateLabel, list) ->
                                Text(dateLabel, style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.SemiBold, color = cardSub)
                                Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(tileBg)) {
                                    list.forEachIndexed { idx, s ->
                                        val isActive = s.endMs == 0L
                                        Row(
                                            Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 10.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                        ) {
                                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                                Box(Modifier.size(6.dp).clip(CircleShape).background(if (isActive) onlineGreen else cardSub.copy(alpha = 0.55f)))
                                                Text(
                                                    if (isActive) "${fmtPartnerClock(s.startMs)} → ${Lang.t("Online now")}"
                                                    else "${fmtPartnerClock(s.startMs)} → ${fmtPartnerClock(s.endMs)}",
                                                    style = MaterialTheme.typography.bodySmall,
                                                    fontWeight = FontWeight.Medium,
                                                    color = cardTxt,
                                                )
                                            }
                                            Text(
                                                fmtDuration(s.durationMs(nowMs)),
                                                style = MaterialTheme.typography.labelSmall,
                                                fontWeight = FontWeight.SemiBold,
                                                color = if (isActive) onlineGreen else cardSub,
                                            )
                                        }
                                        if (idx < list.lastIndex) {
                                            HorizontalDivider(color = borderCol, modifier = Modifier.padding(horizontal = 12.dp))
                                        }
                                    }
                                }
                            }
                            if (r.sessions.size > 12) {
                                TextButton(onClick = { expandedSessions[jid] = !showAll }, modifier = Modifier.align(Alignment.CenterHorizontally)) {
                                    Text(if (showAll) Lang.t("Show less") else Lang.f("Show all %s sessions", r.sessions.size), style = MaterialTheme.typography.labelMedium)
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showInfo) {
        AlertDialog(
            onDismissRequest = { showInfo = false; PartnerTrackerStore.markInfoShown(ctx) },
            containerColor = AyxCustomThemeStore.settingsUiColorOrNull() ?: MaterialTheme.colorScheme.surfaceContainerHigh,
            tonalElevation = 0.dp,
            icon = { AyxIcon(Icons.Filled.Info, null, tint = Color(0xFFFF4F81)) },
            title = { Text(Lang.t("How Partner Tracking works"), fontWeight = FontWeight.Bold) },
            text = {
                Text(
                    Lang.t("• Only selected contacts are tracked (never Everyone).\n") +
                        Lang.t("• Online tracking only works for contacts whose Last Seen is visible to you.\n") +
                        Lang.t("• Even a 1-second online or last-seen flash is cached and saved on your device.\n") +
                        Lang.t("• Shows exact arrival → departure times and duration for each session.\n") +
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
 * Root-window overlay contact picker (NO Dialog window — impossible for behind-screen text to peek into status bar).
 */
@Composable
fun PartnerContactPickerOverlay(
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
    val accent = MaterialTheme.colorScheme.primary
    val headerTxt = AyxCustomThemeStore.headerTextColorOrNull() ?: MaterialTheme.colorScheme.onSurface

    androidx.activity.compose.BackHandler(onBack = onDismiss)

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

    Box(Modifier.fillMaxSize().background(AyxUiPrefs.frameBg(dark)).clickable(enabled = true) {}) {
        Column(Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding()) {
            Row(
                Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                AyxGlassCircle(onClick = onDismiss) {
                    AyxIcon(Icons.AutoMirrored.Filled.ArrowBack, "back", tint = headerTxt)
                }
                Spacer(Modifier.width(10.dp))
                Column(Modifier.weight(1f)) {
                    Text(Lang.t("Select contacts"), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = headerTxt, maxLines = 1)
                    Text(
                        if (picked.isEmpty()) Lang.t("Track my partner · 1 to 7 contacts") else Lang.f("%s/7 selected (1 ad batch)", picked.size),
                        style = MaterialTheme.typography.labelSmall,
                        color = headerTxt.copy(alpha = 0.68f),
                    )
                }
                AyxGlassCircle(onClick = { searchOpen = !searchOpen; if (!searchOpen) query = "" }) {
                    AyxIcon(Icons.Filled.Search, "search", tint = headerTxt)
                }
            }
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
                            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { CircularProgressIndicator(color = accent) }
                        } else {
                            LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(top = 8.dp, bottom = 92.dp)) {
                                items(shown, key = { it.jid }) { c ->
                                    val label = ContactStore.nameFor(c.jid)?.takeIf { it.isNotBlank() }
                                        ?: c.name.ifBlank { c.jid.substringBefore("@") }
                                    val isSel = c.jid in picked
                                    Row(
                                        Modifier.fillMaxWidth()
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
                        colors = ButtonDefaults.buttonColors(containerColor = accent, contentColor = MaterialTheme.colorScheme.onPrimary),
                        modifier = Modifier.align(Alignment.BottomCenter).padding(horizontal = 20.dp, vertical = 16.dp).fillMaxWidth().height(52.dp),
                    ) {
                        Icon(Icons.Filled.Check, null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text(if (picked.isEmpty()) Lang.t("Select at least 1 contact") else Lang.f("Save %s contact(s)", picked.size), fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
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
    val accent = MaterialTheme.colorScheme.primary
    val headerTxt = AyxCustomThemeStore.headerTextColorOrNull() ?: MaterialTheme.colorScheme.onSurface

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
        EdgeToEdgeDialogWindow(AyxUiPrefs.frameBg(dark))
        Column(
            Modifier.fillMaxSize().background(AyxUiPrefs.frameBg(dark)).statusBarsPadding().navigationBarsPadding(),
        ) {
            Row(
                Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                AyxGlassCircle(onClick = onDismiss) {
                    AyxIcon(Icons.AutoMirrored.Filled.ArrowBack, "back", tint = headerTxt)
                }
                Spacer(Modifier.width(10.dp))
                Column(Modifier.weight(1f)) {
                    Text(Lang.t("Track my partner"), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = headerTxt, maxLines = 1)
                    Text(
                        if (picked.isEmpty()) Lang.t("Select 1 to 7 contacts") else Lang.f("%s selected (1 ad batch)", picked.size),
                        style = MaterialTheme.typography.labelSmall,
                        color = headerTxt.copy(alpha = 0.68f),
                    )
                }
                AyxGlassCircle(onClick = { searchOpen = !searchOpen; if (!searchOpen) query = "" }) {
                    AyxIcon(Icons.Filled.Search, "search", tint = headerTxt)
                }
            }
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
                        colors = ButtonDefaults.buttonColors(containerColor = accent, contentColor = MaterialTheme.colorScheme.onPrimary),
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

/**
 * Real-app Settings-card dashboard showing strictly online arrival -> departure sessions & durations.
 */
@Composable
fun PartnerTrackerDashboardDialog(onClose: () -> Unit) {
    val ctx = LocalContext.current
    val tracked by PartnerTrackerStore.trackedJids
    val recMap by PartnerTrackerStore.records
    val dpCache = remember { mutableStateMapOf<String, ImageBitmap?>() }
    val expandedSessions = remember { mutableStateMapOf<String, Boolean>() }
    val dark = MaterialTheme.colorScheme.surface.luminance() < 0.5f
    val corner = AyxUiPrefs.cornerDp.intValue.coerceAtLeast(24).dp
    val headerTxt = AyxCustomThemeStore.headerTextColorOrNull() ?: MaterialTheme.colorScheme.onSurface
    val cardBg = AyxCustomThemeStore.settingsUiColorOrNull() ?: MaterialTheme.colorScheme.surfaceContainer
    val cardTxt = AyxCustomThemeStore.settingsTextColorOrNull() ?: MaterialTheme.colorScheme.onSurface
    val cardSub = cardTxt.copy(alpha = 0.66f)
    val tileBg = if (dark) cardTxt.copy(alpha = 0.06f) else Color.Black.copy(alpha = 0.045f)
    val borderCol = cardTxt.copy(alpha = 0.08f)
    val onlineGreen = Color(0xFF25D366)

    var nowMs by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(Unit) {
        while (true) {
            delay(1000L)
            nowMs = System.currentTimeMillis()
        }
    }

    Dialog(
        onDismissRequest = onClose,
        properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false),
    ) {
        EdgeToEdgeDialogWindow(AyxUiPrefs.frameBg(dark))
        Column(
            Modifier.fillMaxSize().background(AyxUiPrefs.frameBg(dark)).statusBarsPadding().navigationBarsPadding(),
        ) {
            Row(
                Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                AyxGlassCircle(onClick = onClose) {
                    AyxIcon(Icons.AutoMirrored.Filled.ArrowBack, "back", tint = headerTxt)
                }
                Spacer(Modifier.width(10.dp))
                Column(Modifier.weight(1f)) {
                    Text(Lang.t("Partner Activity"), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = headerTxt)
                    Text(Lang.t("Online arrival & departure times"), style = MaterialTheme.typography.labelSmall, color = headerTxt.copy(alpha = 0.68f))
                }
                if (recMap.isNotEmpty()) {
                    TextButton(onClick = { PartnerTrackerStore.clearHistory(ctx) }) {
                        Text(Lang.t("Clear"), color = Color(0xFFFF6961), fontWeight = FontWeight.SemiBold)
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
                            Surface(
                                shape = RoundedCornerShape(26.dp),
                                color = cardBg,
                                border = BorderStroke(1.dp, borderCol),
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Column(
                                    Modifier.padding(24.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.spacedBy(6.dp),
                                ) {
                                    Text(Lang.t("No contacts selected yet"), style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold, color = cardTxt)
                                    Text(Lang.t("Select contacts in General → Track my partner to start recording online sessions."), style = MaterialTheme.typography.bodySmall, color = cardSub)
                                }
                            }
                        }
                    }
                    items(tracked, key = { it }) { jid ->
                        val r = recMap[jid] ?: PartnerTrackerStore.PartnerRecord(jid = jid)
                        val title = ContactStore.nameFor(jid)?.takeIf { it.isNotBlank() }
                            ?: r.displayName.ifBlank { if (jid.endsWith("@lid")) Lang.t("Tracked contact") else "+${jid.substringBefore('@')}" }
                        val todayStart = dayStartMs(0)
                        val todayMs = r.sessions.filter { it.startMs >= todayStart }.sumOf { it.durationMs(nowMs) }
                        val lastSession = r.sessions.firstOrNull()
                        val showAll = expandedSessions[jid] == true
                        val visibleSessions = if (showAll) r.sessions else r.sessions.take(12)
                        val grouped = visibleSessions.groupBy { dayBucketLabel(it.startMs) }

                        Surface(
                            shape = RoundedCornerShape(26.dp),
                            color = cardBg,
                            border = BorderStroke(1.dp, if (r.onlineNow) onlineGreen.copy(alpha = 0.35f) else borderCol),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                                // Contact header row + compact 38dp circular delete button
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Avatar(jid, title, dpCache, 44.dp)
                                    Spacer(Modifier.width(12.dp))
                                    Column(Modifier.weight(1f)) {
                                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                            Text(title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold, color = cardTxt, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                            if (r.onlineNow) {
                                                Box(Modifier.size(7.dp).clip(CircleShape).background(onlineGreen))
                                                Text(Lang.t("Online"), color = onlineGreen, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
                                            }
                                        }
                                        Text(
                                            when {
                                                r.onlineNow && r.currentStartMs > 0L ->
                                                    "${fmtPartnerClock(r.currentStartMs)} → ${Lang.t("Online now")} · ${fmtDuration(nowMs - r.currentStartMs)}"
                                                r.lastSeenSec > 0L ->
                                                    Lang.f("Last seen %s", fmtPartnerDateTime(r.lastSeenSec * 1000L))
                                                else -> Lang.t("Waiting for visible online / last seen…")
                                            },
                                            style = MaterialTheme.typography.bodySmall,
                                            color = if (r.onlineNow) onlineGreen.copy(alpha = 0.90f) else cardSub,
                                        )
                                    }
                                    Surface(
                                        onClick = { PartnerTrackerStore.clearHistory(ctx, jid) },
                                        shape = CircleShape,
                                        color = tileBg,
                                        border = BorderStroke(1.dp, borderCol),
                                        modifier = Modifier.size(38.dp),
                                    ) {
                                        Box(contentAlignment = Alignment.Center) {
                                            Icon(Icons.Filled.DeleteOutline, Lang.t("Clear history"), tint = cardSub, modifier = Modifier.size(18.dp))
                                        }
                                    }
                                }

                                // Clean monochrome summary tiles
                                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    PartnerStatTile(
                                        label = Lang.t("Today online"),
                                        value = if (todayMs > 0L) fmtDuration(todayMs) else "0s",
                                        bg = tileBg,
                                        valueColor = if (r.onlineNow) onlineGreen else cardTxt,
                                        labelColor = cardSub,
                                        modifier = Modifier.weight(1f),
                                    )
                                    PartnerStatTile(
                                        label = Lang.t("Sessions"),
                                        value = "${r.sessions.size}",
                                        bg = tileBg,
                                        valueColor = cardTxt,
                                        labelColor = cardSub,
                                        modifier = Modifier.weight(1f),
                                    )
                                    PartnerStatTile(
                                        label = Lang.t("Last duration"),
                                        value = if (lastSession != null) fmtDuration(lastSession.durationMs(nowMs)) else "—",
                                        bg = tileBg,
                                        valueColor = cardTxt,
                                        labelColor = cardSub,
                                        modifier = Modifier.weight(1f),
                                    )
                                }

                                // Arrival -> Departure timeline grouped by date
                                if (r.sessions.isEmpty()) {
                                    Text(
                                        Lang.t("No online sessions recorded yet."),
                                        style = MaterialTheme.typography.bodySmall,
                                        color = cardSub,
                                        modifier = Modifier.padding(top = 2.dp),
                                    )
                                } else {
                                    HorizontalDivider(color = borderCol)
                                    grouped.forEach { (dateLabel, list) ->
                                        Text(
                                            dateLabel,
                                            style = MaterialTheme.typography.labelSmall,
                                            fontWeight = FontWeight.SemiBold,
                                            color = cardSub,
                                            modifier = Modifier.padding(top = 2.dp),
                                        )
                                        Column(
                                            Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(tileBg),
                                        ) {
                                            list.forEachIndexed { idx, s ->
                                                val isActive = s.endMs == 0L
                                                Row(
                                                    Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 10.dp),
                                                    verticalAlignment = Alignment.CenterVertically,
                                                    horizontalArrangement = Arrangement.SpaceBetween,
                                                ) {
                                                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                                        Box(
                                                            Modifier.size(6.dp).clip(CircleShape)
                                                                .background(if (isActive) onlineGreen else cardSub.copy(alpha = 0.55f)),
                                                        )
                                                        Text(
                                                            if (isActive) "${fmtPartnerClock(s.startMs)} → ${Lang.t("Online now")}"
                                                            else "${fmtPartnerClock(s.startMs)} → ${fmtPartnerClock(s.endMs)}",
                                                            style = MaterialTheme.typography.bodySmall,
                                                            fontWeight = FontWeight.Medium,
                                                            color = cardTxt,
                                                        )
                                                    }
                                                    Text(
                                                        fmtDuration(s.durationMs(nowMs)),
                                                        style = MaterialTheme.typography.labelSmall,
                                                        fontWeight = FontWeight.SemiBold,
                                                        color = if (isActive) onlineGreen else cardSub,
                                                    )
                                                }
                                                if (idx < list.lastIndex) {
                                                    HorizontalDivider(color = borderCol, modifier = Modifier.padding(horizontal = 12.dp))
                                                }
                                            }
                                        }
                                    }
                                    if (r.sessions.size > 12) {
                                        TextButton(
                                            onClick = { expandedSessions[jid] = !showAll },
                                            modifier = Modifier.align(Alignment.CenterHorizontally),
                                        ) {
                                            Text(
                                                if (showAll) Lang.t("Show less") else Lang.f("Show all %s sessions", r.sessions.size),
                                                style = MaterialTheme.typography.labelMedium,
                                            )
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

/** Forces full-screen Compose Dialogs edge-to-edge with an opaque background so parent text never peeks behind status bar. */
@Composable
internal fun EdgeToEdgeDialogWindow(bgColor: Color) {
    val view = LocalView.current
    val argb = bgColor.toArgb()
    DisposableEffect(view, argb) {
        val window = (view.parent as? DialogWindowProvider)?.window
        if (window != null) {
            window.setLayout(
                android.view.ViewGroup.LayoutParams.MATCH_PARENT,
                android.view.ViewGroup.LayoutParams.MATCH_PARENT,
            )
            window.setDimAmount(0f)
            window.setBackgroundDrawable(android.graphics.drawable.ColorDrawable(argb))
            WindowCompat.setDecorFitsSystemWindows(window, false)
        }
        onDispose {}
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
private fun PartnerStatTile(
    label: String,
    value: String,
    bg: Color,
    valueColor: Color,
    labelColor: Color,
    modifier: Modifier,
) {
    Column(
        modifier.clip(RoundedCornerShape(16.dp)).background(bg).padding(horizontal = 10.dp, vertical = 9.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(value, color = valueColor, fontWeight = FontWeight.Bold, fontSize = 14.sp, maxLines = 1)
        Spacer(Modifier.height(1.dp))
        Text(label, color = labelColor, fontSize = 10.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}
