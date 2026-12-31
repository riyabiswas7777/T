package ayx.whatsapp

import ayx.whatsapp.core.ayxPress
import androidx.compose.runtime.saveable.rememberSaveable
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.foundation.clickable
import androidx.compose.runtime.key
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.flow.first
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.DonutLarge
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.DoneAll
import androidx.compose.material.icons.filled.Done
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Storage
import androidx.compose.material.icons.filled.DeleteSweep
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.PermMedia
import androidx.compose.material.icons.filled.RemoveRedEye
import androidx.compose.material.icons.filled.CloudOff
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONObject


@Composable
internal fun GeneralSettings(settings: GatewayClient.Settings, onToggle: (JSONObject) -> Unit, openProtection: () -> Unit) {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    var refreshTick by remember { mutableStateOf(0) }
    var confirmClearData by remember { mutableStateOf(false) }
    var busy by remember { mutableStateOf(false) }
    val mediaSize by produceState(0L, refreshTick) {
        value = withContext(Dispatchers.IO) { AppStorage.mediaSize(ctx) }
    }
    val cacheSize by produceState(0L, refreshTick) {
        value = withContext(Dispatchers.IO) { AppStorage.cacheSize(ctx) }
    }
    // Gated settings (owner order): toggle ON = DRAFT only, nothing
    // saved, no ads website. User selects contacts, taps Save (picker
    // Save or the Save button here) -> ads gate -> verification ke
    // baad hi setting save. Cancel/fail = purani value, saaf message.
    // Toggle OFF (saved ON) = direct save, no ads. Draft clears once
    // the saved settings value catches up (patch success).
    var draftAlwaysOnline by rememberSaveable { mutableStateOf(false) }
    var draftFreeze by rememberSaveable { mutableStateOf(false) }
    var draftHideStatus by rememberSaveable { mutableStateOf(false) }
    var draftOneTick by rememberSaveable { mutableStateOf(false) }
    var saveGateFeature by rememberSaveable { mutableStateOf("") }
    var saveGateRequest by rememberSaveable { mutableStateOf(0) }
    LaunchedEffect(settings.alwaysOnline) { if (settings.alwaysOnline) draftAlwaysOnline = false }
    LaunchedEffect(settings.stayOffline) { if (settings.stayOffline) draftFreeze = false }
    LaunchedEffect(settings.hideStatusRead) { if (settings.hideStatusRead) draftHideStatus = false }
    LaunchedEffect(settings.oneTickMode) { if (settings.oneTickMode) draftOneTick = false }
    // Prefetch gate config/cooldown on settings open so the Save tap
    // decision needs no network (cooldown/OFF = direct save).
    LaunchedEffect(Unit) { launch(Dispatchers.IO) { runCatching { AyxSync.prefetchAudienceAdGate(ctx) } } }

    SettingsGroup(Lang.t("Security")) {
        ActionRow(Icons.Filled.Lock, CAT_GENERAL, Lang.t("Application protection"), Lang.t("App passcode, fingerprint and face unlock"), openProtection)
        if (busy || (mediaSize == 0L && cacheSize == 0L && AyxUiPrefs.loadingShapesEnabled.value)) {
            Row(
                Modifier.fillMaxWidth().padding(vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                AyxLoadingIndicator(size = 20.dp)
                Text(Lang.t(if (busy) "Updating storage…" else "Loading shape active"), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
    SettingsGroup(Lang.t("Online & Privacy")) {
        SettingRow(Icons.Filled.Bolt, CAT_GENERAL, Lang.t("Always online"), Lang.t("Keep showing online"), settings.alwaysOnline) {
            onToggle(JSONObject().put("alwaysOnline", it))
        }
        var showAlwaysOnlineFor by remember { mutableStateOf(false) }
        if (settings.alwaysOnline)
        ActionRow(Icons.Filled.Bolt, CAT_GENERAL, if (settings.alwaysOnlineAll) Lang.t("Always online for everyone") else Lang.f("Always online for %s selected", settings.alwaysOnlineJids.size), null) { showAlwaysOnlineFor = true }
        if (showAlwaysOnlineFor) AudiencePickerDialog(
            title = Lang.t("Always online for"),
            settingName = Lang.t("Always online"),
            accentColor = AYX_RED,
            allLabel = Lang.t("Everyone"),
            guideKey = "always_online",
            feature = "always_online",
            guideIcon = Icons.Filled.Bolt,
            guideColor = CAT_GENERAL,
            guideLines = listOf(
                Lang.t("Select the people who will see you online."),
                Lang.t("If you don't select anyone, Everyone stays ON \u2014 everybody will see you online. People you don't select will not see you online."),
                Lang.t("Search and select \u2014 that's it. Keep Always online ON for this to work."),
            ),
            initialAll = settings.alwaysOnlineAll,
            initialJids = settings.alwaysOnlineJids,
            onDismiss = { showAlwaysOnlineFor = false },
            onSave = { all, jids ->
                showAlwaysOnlineFor = false
                onToggle(JSONObject().put("alwaysOnline", true).put("alwaysOnlineAll", all).put("alwaysOnlineJids", org.json.JSONArray(jids)))
            },
        )
        var showFreezeGuide by remember { mutableStateOf(false) }
        SettingRow(Icons.Filled.CloudOff, Color(0xFFFF7EB6), Lang.t("Freeze last seen"), Lang.t("Your last seen stays frozen and you never show online — everyone's last seen still shows to you"), settings.stayOffline) {
            if (it) showFreezeGuide = true
            onToggle(JSONObject().put("stayOffline", it))
        }
        if (showFreezeGuide) FreezeLastSeenGuideDialog { showFreezeGuide = false }
        if (settings.stayOffline) {
            var showFreezeFor by remember { mutableStateOf(false) }
            ActionRow(Icons.Filled.CloudOff, Color(0xFFFF7EB6), if (settings.freezeAll) Lang.t("Freeze for everyone") else Lang.f("Freeze for %s selected", settings.freezeJids.size), null) { showFreezeFor = true }
            if (showFreezeFor) AudiencePickerDialog(
                title = Lang.t("Freeze for"),
                settingName = Lang.t("Freeze last seen"),
                accentColor = AYX_RED,
                allLabel = Lang.t("Everyone"),
                guideKey = "freeze",
                feature = "freeze",
                guideIcon = Icons.Filled.CloudOff,
                guideColor = Color(0xFFFF7EB6),
                guideLines = listOf(
                    Lang.t("Select the people you want to freeze your last seen for \u2014 they will not see when you were last online, and you will never show as online to them."),
                    Lang.t("If you don't select anyone, Everyone stays ON \u2014 your last seen stays frozen for everybody. People you don't select will see your online and last seen as normal."),
                    Lang.t("Search and select \u2014 that's it. Keep Freeze Last Seen ON for this to work."),
                ),
                initialAll = settings.freezeAll,
                initialJids = settings.freezeJids,
                onDismiss = { showFreezeFor = false },
                onSave = { all, jids ->
                    showFreezeFor = false
                    onToggle(JSONObject().put("stayOffline", true).put("freezeAll", all).put("freezeJids", org.json.JSONArray(jids)))
                },
            )
        }
        SettingRow(Icons.Filled.RemoveRedEye, Color(0xFF82AAFF), Lang.t("Hide status view"), Lang.t("Don't show senders you saw their status"), settings.hideStatusRead) {
            onToggle(JSONObject().put("hideStatusRead", it))
        }
        if (settings.hideStatusRead) {
            var showHideStatusFor by remember { mutableStateOf(false) }
            ActionRow(Icons.Filled.RemoveRedEye, Color(0xFF82AAFF), if (settings.hideStatusAll) Lang.t("Hide status for everyone") else Lang.f("Hide status for %s selected", settings.hideStatusJids.size), null) { showHideStatusFor = true }
            if (showHideStatusFor) AudiencePickerDialog(
                title = Lang.t("Hide status for"),
                settingName = Lang.t("Hide status view"),
                accentColor = AYX_RED,
                allLabel = Lang.t("Everyone"),
                guideKey = "hide_status",
                feature = "hide_status",
                guideIcon = Icons.Filled.RemoveRedEye,
                guideColor = Color(0xFF82AAFF),
                guideLines = listOf(
                    Lang.t("Select the people who will not see that you viewed their status."),
                    Lang.t("If you don't select anyone, Everyone stays ON \u2014 nobody will see your status view. People you don't select will see your view as normal."),
                    Lang.t("Search and select \u2014 that's it. Keep Hide status view ON for this to work."),
                ),
                initialAll = settings.hideStatusAll,
                initialJids = settings.hideStatusJids,
                onDismiss = { showHideStatusFor = false },
                onSave = { all, jids ->
                    showHideStatusFor = false
                    onToggle(JSONObject().put("hideStatusRead", true).put("hideStatusAll", all).put("hideStatusJids", org.json.JSONArray(jids)))
                },
            )
        }
        LaunchedEffect(settings.oneTickMode) { ChatStyle.setOneTickMode(settings.oneTickMode) }
        SettingRow(Icons.Filled.Done, Color(0xFF4DD0C4), Lang.t("Single tick mode"), Lang.t("Everyone sees only one tick — no delivered or read ticks, even after you reply. You stay online as normal"), settings.oneTickMode) {
            OneTickGuidePending.pending = it
            onToggle(JSONObject().put("oneTickMode", it))
        }
        if (settings.oneTickMode) {
            var showOneTickFor by remember { mutableStateOf(false) }
            ActionRow(Icons.Filled.Done, Color(0xFF4DD0C4), if (settings.oneTickAll) Lang.t("Single tick for everyone") else Lang.f("Single tick for %s selected", settings.oneTickJids.size), null) { showOneTickFor = true }
            if (showOneTickFor) AudiencePickerDialog(
                title = Lang.t("Single tick for"),
                settingName = Lang.t("Single tick"),
                accentColor = AYX_RED,
                allLabel = Lang.t("Everyone"),
                guideKey = "single_tick",
                feature = "single_tick",
                guideIcon = Icons.Filled.Done,
                guideColor = Color(0xFF4DD0C4),
                guideLines = listOf(
                    Lang.t("Select the people who will see only 1 tick \u2014 delivered and read ticks will not show to them, even after you reply."),
                    Lang.t("If you don't select anyone, Everyone stays ON \u2014 everybody will see only 1 tick. People you don't select will see delivered and read ticks as normal."),
                    Lang.t("Search and select \u2014 that's it. Keep Single Tick Mode ON for this to work."),
                ),
                initialAll = settings.oneTickAll,
                initialJids = settings.oneTickJids,
                guideOnOpen = OneTickGuidePending.pending,
                guideDelayMs = 2000L,
                // Consume only when the guide actually shows; dismiss/
                // save before the 2s keeps it pending for the next open.
                onGuideShown = { OneTickGuidePending.pending = false },
                onDismiss = { showOneTickFor = false },
                onSave = { all, jids ->
                    showOneTickFor = false
                    onToggle(JSONObject().put("oneTickMode", true).put("oneTickAll", all).put("oneTickJids", org.json.JSONArray(jids)))
                },
            )
        }
        // --- Event Toasts (directly below Single tick mode, separate contact picker + backend ad gate on Save) ---
        UiDivider()
        val tTypingOn by AyxEventToastPrefs.typingEnabled
        val tTypingAll by AyxEventToastPrefs.typingAll
        val tTypingJids by AyxEventToastPrefs.typingJids
        var showTypingFor by remember { mutableStateOf(false) }
        SettingRow(Icons.Filled.Edit, Color(0xFF82AAFF), Lang.t("Typing toast"), Lang.t("Show a toast when someone starts typing or recording"), tTypingOn) {
            AyxEventToastPrefs.setTyping(it)
        }
        if (tTypingOn) {
            ActionRow(Icons.Filled.Edit, Color(0xFF82AAFF), if (tTypingAll) Lang.t("Typing toast for everyone") else Lang.f("Typing toast for %s selected", tTypingJids.size), null) { showTypingFor = true }
            if (showTypingFor) AudiencePickerDialog(
                title = Lang.t("Typing toast for"),
                settingName = Lang.t("Typing toast"),
                accentColor = AYX_RED,
                allLabel = Lang.t("Everyone"),
                guideKey = "toast_typing",
                feature = "toast_typing",
                guideIcon = Icons.Filled.Edit,
                guideColor = Color(0xFF82AAFF),
                guideLines = listOf(
                    Lang.t("Select contacts whose typing or recording alerts you want as a toast."),
                    Lang.t("Leave empty for Everyone. Tap Save to verify and apply separate contacts."),
                ),
                initialAll = tTypingAll,
                initialJids = tTypingJids,
                onDismiss = { showTypingFor = false },
                onSave = { all, jids -> showTypingFor = false; AyxEventToastPrefs.setTyping(true, all, jids) },
            )
        }

        val tStatusOn by AyxEventToastPrefs.statusEnabled
        val tStatusAll by AyxEventToastPrefs.statusAll
        val tStatusJids by AyxEventToastPrefs.statusJids
        var showStatusToastFor by remember { mutableStateOf(false) }
        SettingRow(Icons.Filled.DonutLarge, Color(0xFF25D366), Lang.t("Status upload toast"), Lang.t("Show a toast when a contact posts a new status"), tStatusOn) {
            AyxEventToastPrefs.setStatus(it)
        }
        if (tStatusOn) {
            ActionRow(Icons.Filled.DonutLarge, Color(0xFF25D366), if (tStatusAll) Lang.t("Status toast for everyone") else Lang.f("Status toast for %s selected", tStatusJids.size), null) { showStatusToastFor = true }
            if (showStatusToastFor) AudiencePickerDialog(
                title = Lang.t("Status toast for"),
                settingName = Lang.t("Status upload toast"),
                accentColor = AYX_RED,
                allLabel = Lang.t("Everyone"),
                guideKey = "toast_status",
                feature = "toast_status",
                guideIcon = Icons.Filled.DonutLarge,
                guideColor = Color(0xFF25D366),
                guideLines = listOf(
                    Lang.t("Select contacts whose new status uploads show a toast alert."),
                    Lang.t("Leave empty for Everyone. Tap Save to verify and apply separate contacts."),
                ),
                initialAll = tStatusAll,
                initialJids = tStatusJids,
                onDismiss = { showStatusToastFor = false },
                onSave = { all, jids -> showStatusToastFor = false; AyxEventToastPrefs.setStatus(true, all, jids) },
            )
        }

        val tOnlineOn by AyxEventToastPrefs.onlineEnabled
        val tOnlineAll by AyxEventToastPrefs.onlineAll
        val tOnlineJids by AyxEventToastPrefs.onlineJids
        var showOnlineToastFor by remember { mutableStateOf(false) }
        SettingRow(Icons.Filled.Bolt, Color(0xFFFFB26B), Lang.t("Online toast"), Lang.t("Show a toast when a contact comes online"), tOnlineOn) {
            AyxEventToastPrefs.setOnline(it)
        }
        if (tOnlineOn) {
            ActionRow(Icons.Filled.Bolt, Color(0xFFFFB26B), if (tOnlineAll) Lang.t("Online toast for everyone") else Lang.f("Online toast for %s selected", tOnlineJids.size), null) { showOnlineToastFor = true }
            if (showOnlineToastFor) AudiencePickerDialog(
                title = Lang.t("Online toast for"),
                settingName = Lang.t("Online toast"),
                accentColor = AYX_RED,
                allLabel = Lang.t("Everyone"),
                guideKey = "toast_online",
                feature = "toast_online",
                guideIcon = Icons.Filled.Bolt,
                guideColor = Color(0xFFFFB26B),
                guideLines = listOf(
                    Lang.t("Select contacts whose online status shows a toast alert."),
                    Lang.t("Leave empty for Everyone. Tap Save to verify and apply separate contacts."),
                ),
                initialAll = tOnlineAll,
                initialJids = tOnlineJids,
                onDismiss = { showOnlineToastFor = false },
                onSave = { all, jids -> showOnlineToastFor = false; AyxEventToastPrefs.setOnline(true, all, jids) },
            )
        }

        val tDeleteOn by AyxEventToastPrefs.deleteEnabled
        val tDeleteAll by AyxEventToastPrefs.deleteAll
        val tDeleteJids by AyxEventToastPrefs.deleteJids
        var showDeleteToastFor by remember { mutableStateOf(false) }
        SettingRow(Icons.Filled.Delete, Color(0xFFFF5A5A), Lang.t("Deleted message toast"), Lang.t("Show a toast when someone deletes a message"), tDeleteOn) {
            AyxEventToastPrefs.setDelete(it)
        }
        if (tDeleteOn) {
            ActionRow(Icons.Filled.Delete, Color(0xFFFF5A5A), if (tDeleteAll) Lang.t("Delete toast for everyone") else Lang.f("Delete toast for %s selected", tDeleteJids.size), null) { showDeleteToastFor = true }
            if (showDeleteToastFor) AudiencePickerDialog(
                title = Lang.t("Delete toast for"),
                settingName = Lang.t("Deleted message toast"),
                accentColor = AYX_RED,
                allLabel = Lang.t("Everyone"),
                guideKey = "toast_delete",
                feature = "toast_delete",
                guideIcon = Icons.Filled.Delete,
                guideColor = Color(0xFFFF5A5A),
                guideLines = listOf(
                    Lang.t("Select contacts whose deleted messages show a toast alert."),
                    Lang.t("Leave empty for Everyone. Tap Save to verify and apply separate contacts."),
                ),
                initialAll = tDeleteAll,
                initialJids = tDeleteJids,
                onDismiss = { showDeleteToastFor = false },
                onSave = { all, jids -> showDeleteToastFor = false; AyxEventToastPrefs.setDelete(true, all, jids) },
            )
        }
        // Settings Save button gate: ads website khulti hai sirf yaha
        // (Save tap) ya picker Save par — toggle/select par kabhi nahi.
        if (saveGateFeature.isNotEmpty()) AudienceAdGateHost(
            feature = saveGateFeature,
            title = when (saveGateFeature) {
                "always_online" -> Lang.t("Always online for")
                "freeze" -> Lang.t("Freeze for")
                "hide_status" -> Lang.t("Hide status for")
                else -> Lang.t("Single tick for")
            },
            settingName = when (saveGateFeature) {
                "always_online" -> Lang.t("Always online")
                "freeze" -> Lang.t("Freeze last seen")
                "hide_status" -> Lang.t("Hide status view")
                else -> Lang.t("Single tick")
            },
            accentColor = AYX_RED,
            startRequest = saveGateRequest,
            onSaveReady = {
                // Verification complete / cooldown / backend OFF:
                // ab asal setting + current audience save hoti hai.
                when (saveGateFeature) {
                    "always_online" -> onToggle(JSONObject().put("alwaysOnline", true).put("alwaysOnlineAll", settings.alwaysOnlineAll).put("alwaysOnlineJids", org.json.JSONArray(settings.alwaysOnlineJids)))
                    "freeze" -> onToggle(JSONObject().put("stayOffline", true).put("freezeAll", settings.freezeAll).put("freezeJids", org.json.JSONArray(settings.freezeJids)))
                    "hide_status" -> onToggle(JSONObject().put("hideStatusRead", true).put("hideStatusAll", settings.hideStatusAll).put("hideStatusJids", org.json.JSONArray(settings.hideStatusJids)))
                    else -> onToggle(JSONObject().put("oneTickMode", true).put("oneTickAll", settings.oneTickAll).put("oneTickJids", org.json.JSONArray(settings.oneTickJids)))
                }
                saveGateFeature = ""
            },
            onCancelled = {
                saveGateFeature = ""
                AyxToast.show(ctx, Lang.t("Setting not saved — tap Save to try again"), Toast.LENGTH_LONG)
            },
        )
    }
    SettingsGroup(Lang.t("Messages & Media")) {
        SettingRow(Icons.Filled.DoneAll, CAT_WALLPAPER, Lang.t("Auto-read messages"), Lang.t("Mark incoming chats as read"), settings.autoRead) { onToggle(JSONObject().put("autoRead", it)) }
        SettingRow(Icons.AutoMirrored.Filled.ArrowForward, CAT_AI, Lang.t("Forwarded tag"), Lang.t("Show the \"Forwarded\" label on forwarded messages"), ChatStyle.showForwardTag.value) { ChatStyle.setShowForwardTag(it) }
    }
    SettingsGroup(Lang.t("Background & battery")) {
        SettingRow(Icons.Filled.CloudOff, CAT_AI, Lang.t("Run in background"), Lang.t("Auto-restart the gateway after a reboot / app update. No notification is shown by this switch."), ChatStyle.runBackground.value) { ChatStyle.setRunBackground(it) }
        var keepAliveOn by remember { mutableStateOf(AyxKeepAlive.enabled(ctx)) }
        SettingRow(Icons.Filled.Notifications, WARN_AMBER, Lang.t("Keep connected (silent notification)"), Lang.t("Android freezes / kills background apps, which drops the connection. ON = a minimised, silent notification keeps it alive (the only reliable way). OFF = no notification, but the connection can drop in the background."), keepAliveOn) { keepAliveOn = it; AyxKeepAlive.setEnabled(ctx, it) }
        var showDiag by remember { mutableStateOf(false) }
        ActionRow(Icons.Filled.Info, CAT_GENERAL, Lang.t("Connection diagnostics"), Lang.t("Why did Android stop the app? Battery state, process-exit history and gateway status (copyable)")) { showDiag = true }
        if (showDiag) AyxDiagDialog { showDiag = false }
        ActionRow(Icons.Filled.Bolt, WARN_AMBER, Lang.t("Allow battery (no optimization)"), Lang.t("Keep the gateway alive in the background")) {
            runCatching {
                val i = Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS, Uri.parse("package:" + ctx.packageName)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                ctx.startActivity(i)
            }.onFailure { runCatching { ctx.startActivity(Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) } }
        }
        ActionRow(Icons.Filled.Settings, CAT_GENERAL, Lang.t("Allow app to open / autostart"), Lang.t("Open app settings to enable autostart & background")) {
            runCatching {
                ctx.startActivity(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:" + ctx.packageName)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
            }
        }
    }
    SettingsGroup(Lang.t("Storage & data")) {
        StorageRow(Icons.Filled.PermMedia, CAT_AUTOREPLY, Lang.t("Downloaded media"), AppStorage.fmtSize(mediaSize), enabled = !busy) {
            busy = true
            scope.launch {
                runCatching { GatewayClient.clearCache() }
                AppStorage.clearCacheLocal(ctx); refreshTick++; busy = false
                AyxToast.show(ctx, Lang.t("Media cache cleared"), Toast.LENGTH_SHORT)
            }
        }
        StorageRow(Icons.Filled.Storage, CAT_AI, Lang.t("Cache"), AppStorage.fmtSize(cacheSize), enabled = !busy) {
            AppStorage.clearCacheLocal(ctx); refreshTick++
            AyxToast.show(ctx, Lang.t("Cache cleared"), Toast.LENGTH_SHORT)
        }
        ActionRow(Icons.Filled.DeleteSweep, OK_GREEN, Lang.t("Clear cache"), Lang.t("Free space — keeps chats, settings and your login")) {
            busy = true
            scope.launch {
                runCatching { GatewayClient.clearCache() }
                AppStorage.clearCacheLocal(ctx); refreshTick++; busy = false
                AyxToast.show(ctx, Lang.t("Cache cleared"), Toast.LENGTH_SHORT)
            }
        }
        ActionRow(Icons.Filled.Delete, ERR_RED, Lang.t("Clear app data"), Lang.t("Removes everything local — you'll need to link again")) { confirmClearData = true }
    }

    if (confirmClearData) {
        AlertDialog(tonalElevation = 0.dp, 
            onDismissRequest = { confirmClearData = false },
            containerColor = dialogBg(),
            shape = uiShapeFor(24),
            icon = { AyxIcon(Icons.Filled.Delete, null, tint = ERR_RED) },
            title = { Text(Lang.t("Clear app data?")) },
            text = {
                Text(Lang.t("This removes WhatsAyX local data — chats, statuses, cached media, names, wallpaper, settings and the login/session. Your account is not deleted, but you'll need to link this device again with QR or pairing code. The app will restart."),
                    style = MaterialTheme.typography.bodyMedium)
            },
            confirmButton = {
                TextButton(onClick = {
                    confirmClearData = false
                    scope.launch {
                        runCatching { GatewayClient.clearData() }
                        AppStorage.clearDataLocal(ctx)
                        AyxToast.show(ctx, Lang.t("Data cleared — restarting"), Toast.LENGTH_SHORT)
                        delay(700)
                        val i = ctx.packageManager.getLaunchIntentForPackage(ctx.packageName)
                        i?.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK)
                        if (i != null) ctx.startActivity(i)
                        Runtime.getRuntime().exit(0)
                    }
                }) { Text(Lang.t("Clear Data"), color = ERR_RED) }
            },
            dismissButton = { TextButton(onClick = { confirmClearData = false }) { Text(Lang.t("Cancel")) } }
        )
    }
}


// storage category row: unified scalloped badge, title, size on the right + compact circular trash button on one crisp line
@Composable
private fun StorageRow(icon: androidx.compose.ui.graphics.vector.ImageVector, tint: Color, title: String, size: String, enabled: Boolean, onClean: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().padding(vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        AyxSettingsIconBadge(icon = icon, badgeShape = AyxBadgeShape.COOKIE_6, tone = 0, size = 40.dp)
        Text(
            Lang.t(title),
            Modifier.weight(1f),
            style = MaterialTheme.typography.bodyLarge,
            fontWeight = FontWeight.Medium,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        Text(
            size,
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
        )
        Surface(
            onClick = onClean,
            enabled = enabled,
            shape = CircleShape,
            color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.06f),
            modifier = Modifier.size(34.dp),
        ) {
            Box(contentAlignment = Alignment.Center) {
                AyxIcon(Icons.Filled.DeleteOutline, "clean", tint = tint, modifier = Modifier.size(17.dp))
            }
        }
    }
}


// tappable settings row (opens something) — same look as SettingRow but with a chevron
@OptIn(ExperimentalFoundationApi::class)
@Composable
internal fun ActionRow(icon: androidx.compose.ui.graphics.vector.ImageVector, tint: Color, title: String, desc: String?, onClick: () -> Unit) {
    val rowSrc = remember { MutableInteractionSource() }
    // Settings-search jump highlight, same as SettingRow. Prefix match
    // because audience rows carry a dynamic suffix ("Freeze for
    // everyone" / "Freeze for 3 selected") while search keys the base.
    val highlightKey = SettingsSearchHighlight.key
    val highlighted = highlightKey != null && (title == highlightKey ||
        (title.startsWith("$highlightKey ") && title.removePrefix("$highlightKey ")
            .let { it == "everyone" || it.matches(Regex("\\d+ selected")) }))
    val bringIntoView = remember { BringIntoViewRequester() }
    LaunchedEffect(highlighted) {
        if (highlighted) {
            delay(180L)
            runCatching { bringIntoView.bringIntoView() }
            delay(3200L)
            if (SettingsSearchHighlight.key == highlightKey) SettingsSearchHighlight.key = null
        }
    }
    Row(
        Modifier.fillMaxWidth()
            .bringIntoViewRequester(bringIntoView)
            .clip(uiShapeFor(14))
            .then(
                if (highlighted) Modifier
                    .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.18f))
                    .border(1.5.dp, MaterialTheme.colorScheme.primary, uiShapeFor(14))
                else Modifier,
            )
            .ayxPress(rowSrc, 0.985f)
            .clickable(interactionSource = rowSrc, indication = androidx.compose.foundation.LocalIndication.current, onClick = onClick)
            .padding(horizontal = 8.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        IconChip(icon, tint)
        Spacer(Modifier.width(14.dp))
        Column(Modifier.weight(1f)) {
            Text(Lang.t(title), style = MaterialTheme.typography.bodyLarge, maxLines = 1, overflow = TextOverflow.Ellipsis)
            if (desc != null) Text(Lang.t(desc), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        AyxIcon(Icons.AutoMirrored.Filled.KeyboardArrowRight, null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}


@Composable
private fun EmptyState(icon: androidx.compose.ui.graphics.vector.ImageVector, title: String, desc: String) {
    Column(Modifier.fillMaxWidth().padding(vertical = 26.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Box(Modifier.size(56.dp).clip(uiShapeFor(16)).background(MaterialTheme.colorScheme.onSurface.copy(alpha = 0.06f)), contentAlignment = Alignment.Center) {
            AyxIcon(icon, null, tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(26.dp))
        }
        Text(Lang.t(title), style = MaterialTheme.typography.titleSmall)
        Text(Lang.t(desc), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = TextAlign.Center)
    }
}


// v234: Broadcast — JSON-based bulk messaging with per-message timer.
// Unlimited. Messages are hidden from chat list
// (ChatFlags.hidden) — double-tap the WhatsAyX title to reveal.
// v289: the send loop lives in BroadcastService (foreground service) so
// sending survives Back / app-close. BroadcastItem + parseBroadcastJson
// moved to BroadcastService.kt.

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun BroadcastScreen(ctx: Context) {
    var jsonInput by remember { mutableStateOf("") }
    var messageText by remember { mutableStateOf("") }
    var timerSecs by remember { mutableStateOf(30) }
    var customTimer by remember { mutableStateOf("") }
    var showCustom by remember { mutableStateOf(false) }
    var errorMsg by remember { mutableStateOf<String?>(null) }
    var showPrompt by remember { mutableStateOf(false) }
    // v289: progress comes from the foreground service, so it keeps
    // updating on screen and survives the screen being closed.
    val progress by BroadcastState.progress.collectAsState()
    val sending = progress.sending
    val sentCount = progress.sent
    val failedCount = progress.failed
    val totalCount = progress.total
    // v289: upload a .json file instead of pasting.
    val filePicker = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        try {
            val text = ctx.contentResolver.openInputStream(uri)?.bufferedReader()?.readText().orEmpty()
            if (text.isBlank()) errorMsg = Lang.t("Could not read that file")
            else { jsonInput = text; errorMsg = null }
        } catch (e: Exception) {
            errorMsg = Lang.t("Could not read that file")
        }
    }

    // v289: English only — the AI asks for the numbers file first, then the
    // message (typed by the user), then outputs the JSON. The AI must also
    // always reply in English.
    val aiPrompt = remember {
        """You are a WhatsApp broadcast JSON builder. Always communicate in English — ask your questions in English and write any notes in English.

Follow these steps in this exact order:
Step 1: Ask me to share the phone numbers. Say: "Please share the numbers file (JSON, VCF, or any other file format with phone numbers)."
Step 2: After I send the numbers file, ask me: "What message should I send?"
Step 3: I will type the message myself.
Step 4: Build the broadcast JSON and output ONLY the JSON array. No extra text, no explanation.

Format (exactly like this):
[
  {"phone": "919876543210", "message": "Hello! This is my message."},
  {"phone": "918765432109", "message": "Hi! Another message."}
]
Rules:
- phone must include the country code (91 for India), without +
- Every entry must have both "phone" and "message"
- Use the same message I typed for every number
- Output ONLY the JSON array, no extra text"""
    }

    Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        // AI Prompt section
        StyledSurface(shape = uiShapeFor(16), color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f)) {
            Column(Modifier.padding(14.dp)) {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Text(Lang.t("AI Prompt"), fontWeight = FontWeight.SemiBold, style = MaterialTheme.typography.titleSmall)
                    TextButton(onClick = {
                        val cm = ctx.getSystemService(Context.CLIPBOARD_SERVICE) as android.content.ClipboardManager
                        cm.setPrimaryClip(android.content.ClipData.newPlainText("Broadcast Prompt", aiPrompt))
                        AyxToast.show(ctx, Lang.t("Prompt copied!"), android.widget.Toast.LENGTH_SHORT)
                    }) { Text(Lang.t("Copy")) }
                }
                Text(Lang.t("Copy this prompt and send it to any AI. The AI will first ask for your numbers file, then ask what message to send — type the message yourself and the AI will build the JSON. Then paste or upload the JSON here."),
                    style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                if (showPrompt) {
                    Spacer(Modifier.height(8.dp))
                    Text(aiPrompt, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.background(MaterialTheme.colorScheme.surface.copy(alpha = 0.5f), uiShapeFor(8)).padding(8.dp))
                }
                TextButton(onClick = { showPrompt = !showPrompt }) {
                    Text(if (showPrompt) Lang.t("Hide prompt") else Lang.t("Show prompt"))
                }
            }
        }

        // JSON input
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            Text(Lang.t("Paste JSON here:"), fontWeight = FontWeight.SemiBold, style = MaterialTheme.typography.titleSmall)
            TextButton(onClick = { filePicker.launch("*/*") }) { Text(Lang.t("Upload JSON file")) }
        }
        androidx.compose.foundation.layout.Box(
            Modifier.fillMaxWidth().height(180.dp)
                .background(MaterialTheme.colorScheme.surface, uiShapeFor(12))
                .padding(4.dp)
        ) {
            androidx.compose.foundation.text.BasicTextField(
                value = jsonInput,
                onValueChange = { jsonInput = it },
                modifier = Modifier.fillMaxSize().padding(8.dp),
                textStyle = MaterialTheme.typography.bodySmall.copy(color = MaterialTheme.colorScheme.onSurface),
            )
            if (jsonInput.isEmpty()) {
                Text(Lang.t("[\n  {\"phone\": \"919876543210\", \"message\": \"Hello\"},\n  ...\n]"),
                    style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f),
                    modifier = Modifier.padding(12.dp))
            }
        }

        // v289: type the message here — it goes to every number (same message to all),
        // overriding any per-entry message in the JSON.
        Text(Lang.t("Message (same for all numbers):"), fontWeight = FontWeight.SemiBold, style = MaterialTheme.typography.titleSmall)
        OutlinedTextField(
            value = messageText,
            onValueChange = { messageText = it },
            placeholder = { Text(Lang.t("Type the message to send to everyone…")) },
            modifier = Modifier.fillMaxWidth(),
            maxLines = 4
        )

        // Timer selector
        Text(Lang.t("Delay between messages:"), fontWeight = FontWeight.SemiBold, style = MaterialTheme.typography.titleSmall)
        val timers = listOf(10 to "10s", 30 to "30s", 60 to "1m", 120 to "2m", 300 to "5m", 600 to "10m", 1800 to "30m")
        androidx.compose.foundation.layout.FlowRow(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            timers.forEach { (secs, label) ->
                FilterChip(
                    selected = timerSecs == secs && !showCustom,
                    onClick = { timerSecs = secs; showCustom = false },
                    label = { Text(Lang.t(label)) }
                )
            }
            FilterChip(
                selected = showCustom,
                onClick = { showCustom = true },
                label = { Text(Lang.t("Custom")) }
            )
        }
        if (showCustom) {
            OutlinedTextField(
                value = customTimer,
                onValueChange = { customTimer = it.filter { c -> c.isDigit() } },
                label = { Text(Lang.t("Seconds")) },
                singleLine = true,
                keyboardOptions = androidx.compose.foundation.text.KeyboardOptions(keyboardType = androidx.compose.ui.text.input.KeyboardType.Number),
                modifier = Modifier.fillMaxWidth()
            )
        }

        errorMsg?.let {
            Text(Lang.t(it), color = ERR_RED, style = MaterialTheme.typography.bodySmall)
        }

        // Progress
        if (sending || totalCount > 0) {
            StyledSurface(shape = uiShapeFor(16), color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f)) {
                Column(Modifier.padding(14.dp)) {
                    if (sending) {
                        LinearProgressIndicator(modifier = Modifier.fillMaxWidth(), color = AYX_GREEN)
                        Spacer(Modifier.height(8.dp))
                    }
                    Text(Lang.f("Sent: %s / %s", sentCount, totalCount), style = MaterialTheme.typography.bodyMedium)
                    if (failedCount > 0) {
                        Text(Lang.f("Failed: %s", failedCount), color = ERR_RED, style = MaterialTheme.typography.bodyMedium)
                    }
                }
            }
        }

        // Send button
        Button(
            onClick = {
                errorMsg = null
                val items = buildBroadcastItems(jsonInput, messageText)
                val effectiveTimer = if (showCustom) (customTimer.toIntOrNull() ?: 0) else timerSecs
                when {
                    items.isEmpty() -> errorMsg = Lang.t("No valid entries found in JSON")
                    effectiveTimer <= 0 -> errorMsg = Lang.t("Please set a valid timer")
                    // v289: the send loop lives in a foreground service, so it
                    // keeps going after Back / app-close.
                    else -> BroadcastService.start(ctx, items, effectiveTimer)
                }
            },
            enabled = !sending && jsonInput.isNotBlank(),
            modifier = Modifier.fillMaxWidth()
        ) {
            Text(if (sending) Lang.t("Sending...") else Lang.t("Start Broadcast"))
        }

        Spacer(Modifier.height(8.dp))
        Text(Lang.t("Broadcast messages are hidden from the chat list. Double-tap the WhatsAyX title to reveal them."),
            style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}
