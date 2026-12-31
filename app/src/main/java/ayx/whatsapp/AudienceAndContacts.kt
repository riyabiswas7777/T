package ayx.whatsapp

import ayx.whatsapp.core.AyxMotion
import androidx.compose.runtime.saveable.listSaver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.foundation.gestures.detectTapGestures
import android.content.Intent
import android.net.Uri
import android.provider.Settings
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.key
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.unit.sp
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.togetherWith
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.animation.core.Animatable
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withTimeoutOrNull
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Search
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Checklist
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.ButtonDefaults
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext


@Composable
internal fun ContactPickerHost(content: PickerContent) {
    val layer = remember { mutableStateOf<PickerContent?>(null) }
    CompositionLocalProvider(LocalPickerLayer provides layer) {
        Box(Modifier.fillMaxSize()) {
            Box(if (layer.value == null) Modifier.fillMaxSize() else Modifier.fillMaxSize().clearAndSetSemantics {}) {
                content()
            }
            layer.value?.invoke()
        }
    }
}


@Composable
internal fun ActivityContactPicker(onBack: () -> Unit, content: PickerContent) {
    val layer = LocalPickerLayer.current
    val latestContent by rememberUpdatedState(content)
    val latestBack by rememberUpdatedState(onBack)
    DisposableEffect(layer) {
        val picker: PickerContent = {
            BackHandler { latestBack() }
            // Entrance crossfade+rise over the settings screen: the
            // picker used to pop in over a blank/black first frame
            // (user: "halka black screen hota ha"). Fading the opaque
            // picker in over the live settings removes the flash.
            val enter = remember { Animatable(0f) }
            LaunchedEffect(Unit) {
                if (LookFeelStore.disableAnimations.value) enter.snapTo(1f)
                else enter.animateTo(1f, tween(220, easing = CubicBezierEasing(0.22f, 1f, 0.36f, 1f)))
            }
            Box(
                Modifier.fillMaxSize()
                    .graphicsLayer {
                        alpha = enter.value
                        translationY = (1f - enter.value) * 28f
                    }
                    .pointerInput(Unit) { detectTapGestures { } }
            ) {
                latestContent()
            }
        }
        layer.value = picker
        onDispose { if (layer.value === picker) layer.value = null }
    }
}


@Composable
internal fun ContactPickerLayout(
    title: String, subtitle: String, onBack: () -> Unit,
    searchOpen: Boolean, query: String, searchHint: String,
    onSearch: () -> Unit, onQuery: (String) -> Unit, onSelectAll: () -> Unit,
    content: androidx.compose.foundation.lazy.LazyListScope.() -> Unit,
) {
    val backdrop = rememberAyxChromeBackdropState()
    val statusInset = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
    val reduced = LookFeelStore.disableAnimations.value || AyxMotion.isReducedMotion(LocalContext.current)
    val background = MaterialTheme.colorScheme.background
    Box(Modifier.fillMaxSize()) {
        // Exact Home/Settings/Search header-blur structure (user order:
        // jo Home pe hai wahi har jagah, notification bar tak): the
        // ayxEdgeBlurs recorder sits on a full-size Box wrapping the
        // content — NOT on the LazyColumn itself — with the identical
        // status-inset + 78dp strip, radius, gradient mask and opaque
        // backdrop background as the Home box. The floating header
        // below samples this same backdrop, so the pill/circles frost
        // identically and the strip runs smooth through the status
        // bar with no cutoff, line, glow or shadow.
        Box(
            Modifier.fillMaxSize().ayxEdgeBlurs(
                topStripHeight = statusInset + 78.dp,
                topEnabled = ChatStyle.headerBackgroundBlurDp.value > 0,
                topMaxRadius = ayxHeaderBackgroundBlurRadiusDp(),
                backdropState = backdrop, backdropBackground = background,
                backdropCaptureEnabled = ChatStyle.headerBackgroundBlurDp.value > 0 || ChatStyle.roundedBoxBlurDp.value > 0 || AyxNaviSettings.liquidGlass.value,
            ),
        ) {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(top = statusInset + 64.dp, bottom = 88.dp),
                content = content,
            )
        }
        CompositionLocalProvider(LocalAyxChromeBackdrop provides backdrop) {
            AyxFloatingHeader(
                homeChrome = true,
                leading = { AyxGlassCircle(onClick = onBack) { AyxIcon(Icons.AutoMirrored.Filled.ArrowBack, "Back") } },
                center = {
                    AnimatedContent(
                        targetState = searchOpen,
                        contentAlignment = Alignment.Center,
                        transitionSpec = {
                            // SizeTransform snap: the pill keeps its exact
                            // size while title <-> search field crossfade,
                            // so the header never stops/resizes mid-way.
                            (if (reduced) EnterTransition.None togetherWith ExitTransition.None
                            else (fadeIn(tween(200)) + scaleIn(tween(200), initialScale = 0.96f)) togetherWith fadeOut(tween(140)))
                                .using(SizeTransform(clip = false) { _, _ -> snap() })
                        },
                        label = "pickerHeaderSearch",
                    ) { inSearch ->
                        if (inSearch) {
                            val focus = remember { FocusRequester() }
                            LaunchedEffect(Unit) { focus.requestFocus() }
                            androidx.compose.foundation.text.BasicTextField(
                                value = query, onValueChange = onQuery, singleLine = true,
                                textStyle = MaterialTheme.typography.bodyLarge.copy(color = MaterialTheme.colorScheme.onSurface),
                                modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp).focusRequester(focus),
                                decorationBox = { field -> Box {
                                    if (query.isEmpty()) Text(searchHint, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    field()
                                } },
                            )
                        } else Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text(Lang.t(title), style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Text(Lang.t(subtitle), style = MaterialTheme.typography.labelSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                    }
                },
                trailing = {
                    AyxGlassCircle(onClick = onSearch) {
                        AyxIcon(if (searchOpen) Icons.Filled.Close else Icons.Filled.Search, if (searchOpen) "Close search" else "Search")
                    }
                    // Fixed 44dp slot: the checklist fades/scales in place
                    // instead of expand/shrink, so the centre pill width
                    // never changes and the header does not stop/jump
                    // when search opens (user bug report).
                    val checklistP by androidx.compose.animation.core.animateFloatAsState(
                        targetValue = if (searchOpen) 0f else 1f,
                        animationSpec = if (reduced) snap() else tween(180),
                        label = "pickerChecklist",
                    )
                    Box(Modifier.size(44.dp), contentAlignment = Alignment.Center) {
                        if (checklistP > 0.01f) {
                            AyxGlassCircle(
                                onClick = onSelectAll,
                                enabled = !searchOpen,
                                modifier = Modifier.graphicsLayer {
                                    alpha = checklistP
                                    val sc = 0.85f + 0.15f * checklistP
                                    scaleX = sc; scaleY = sc
                                },
                            ) { AyxIcon(Icons.Filled.Checklist, "Select all") }
                        }
                    }
                },
            )
        }
    }
}


// Last audience-picker chat list, kept across opens so the picker
// never opens on a blank/black list while chats reload.
private var audienceChatsCache: List<GatewayClient.ChatInfo> = emptyList()


/**
 * Single tick guide pending flag — PROCESS-level, deliberately NOT a
 * `remember` inside GeneralSettings. The old remember flag was lost
 * whenever the Settings composition was disposed/rebuilt between the
 * ON toggle and opening the picker (settings refresh / page slot
 * change / back-and-re-enter), so the picker opened with
 * guideOnOpen=false and no dialog ever showed (owner bug report:
 * Freeze/Always-online guides show, Single tick shows none).
 * Set on the ON toggle, cleared on OFF and once the guide has
 * actually been shown in the picker — closing the picker before the
 * 2s delay keeps it pending, so the next open still shows it.
 */
internal object OneTickGuidePending {
    var pending by mutableStateOf(false)
}


/**
 * Audience ad gate host — the ONLY place the ads website opens, and
 * only when [startRequest] increments (a Save tap: picker Save or the
 * Settings Save button). Toggle ON / contact select never reach here.
 * Backend approval (or cached OFF / cooldown direct-save) calls
 * [onSaveReady] — the caller saves the setting only then. Cancel /
 * failure calls [onCancelled] with nothing saved, old value intact.
 * Per-feature verification + cooldown lock live in AyxSync as before.
 */
@Composable
internal fun AudienceAdGateHost(
    feature: String,
    title: String,
    settingName: String,
    accentColor: Color,
    startRequest: Int,
    onSaveReady: () -> Unit,
    onCancelled: () -> Unit = {},
    onActiveChange: (Boolean) -> Unit = {},
) {
    val ctx = LocalContext.current
    var gatePhase by rememberSaveable { mutableStateOf("none") } // none|waiting|verified|error
    var gateClientKey by rememberSaveable { mutableStateOf("") }
    var gateWatchUrl by rememberSaveable { mutableStateOf("") }
    var gateStepsCompleted by rememberSaveable { mutableStateOf(0) }
    var gateCurrentStep by rememberSaveable { mutableStateOf(1) }
    var gateTotalSteps by rememberSaveable { mutableStateOf(3) }
    var gateError by rememberSaveable { mutableStateOf("") }
    var gateCanRetryCheck by rememberSaveable { mutableStateOf(false) }
    var gateNotifiedClientKey by rememberSaveable { mutableStateOf("") }
    var gateConfirmCode by rememberSaveable { mutableStateOf("") }
    var gateNotifyBody by rememberSaveable { mutableStateOf("") }
    var gateSkipReason by rememberSaveable { mutableStateOf("") }
    var gatePollTick by remember { mutableStateOf(0) }
    var handledRequest by rememberSaveable { mutableStateOf(0) }

    fun closeGate() {
        gatePhase = "none"; gateClientKey = ""; gateWatchUrl = ""
        gateStepsCompleted = 0; gateCurrentStep = 1; gateTotalSteps = 3
        gateError = ""; gateCanRetryCheck = false; gateConfirmCode = ""
        gateNotifyBody = ""; gateSkipReason = ""
    }
    fun openGateBrowser(url: String): Boolean = try {
        ctx.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url))); true
    } catch (_: Exception) { false }

    // Save tap: INSTANT, synchronous, no network before ACTION_VIEW.
    // AyxSync.audienceGateLaunch decides from prefetched/cached config:
    // OFF / all-zero / in-cooldown = direct save, no browser, no
    // notification. Otherwise browser opens now, polling waits for
    // backend approval; selection/setting saves only on approval.
    fun startSaveFlow() {
        if (gatePhase != "none") return
        when (val launch = AyxSync.audienceGateLaunch(ctx, feature)) {
            is AyxSync.AudienceGateLaunch.DirectSave -> onSaveReady()
            is AyxSync.AudienceGateLaunch.Unavailable -> {
                gateError = Lang.t("Ad verification could not start. Restart the app once and save again — your setting was not saved.")
                gateCanRetryCheck = false; gatePhase = "error"
            }
            is AyxSync.AudienceGateLaunch.OpenBrowser -> {
                gateClientKey = launch.clientKey; gateWatchUrl = launch.watchUrl
                gateConfirmCode = ""; gateNotifyBody = ""; gateSkipReason = ""
                gateStepsCompleted = 0; gateCurrentStep = 1
                gateTotalSteps = launch.totalSteps; gatePhase = "waiting"
                if (!openGateBrowser(launch.watchUrl)) {
                    gateError = Lang.t("The browser did not open. Enable a browser app and try again — your setting was not saved.")
                    gateCanRetryCheck = false; gatePhase = "error"
                }
            }
        }
    }
    LaunchedEffect(startRequest) {
        if (startRequest > 0 && startRequest != handledRequest) {
            handledRequest = startRequest; startSaveFlow()
        }
    }
    LaunchedEffect(gatePhase) { onActiveChange(gatePhase != "none") }

    // Returning from browser: check verdict immediately.
    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME && gatePhase == "waiting") gatePollTick += 1
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    // Poll backend verdict while user watches in browser. Save ONLY on
    // approval; expiry/deadline = retry UI, nothing saved.
    LaunchedEffect(gatePhase, gateClientKey, gatePollTick) {
        if (gatePhase != "waiting" || gateClientKey.isEmpty()) return@LaunchedEffect
        val deadline = System.currentTimeMillis() + 31 * 60 * 1000L
        while (System.currentTimeMillis() < deadline) {
            val verdict = withTimeoutOrNull(9000L) {
                withContext(Dispatchers.IO) { AyxSync.audienceAdClientKeyVerdict(ctx, gateClientKey) }
            }
            if (gatePhase != "waiting") return@LaunchedEffect
            // Failed poll (completed=null, steps=0 default) progress
            // reset kar deta tha — screen 0/3 par atki dikhti thi
            // chahe backend par step complete ho (2026-12-20).
            // Sirf asal jawab par hi progress badlo, peeche kabhi nahi.
            if (verdict != null && verdict.completed != null) {
                gateStepsCompleted = maxOf(gateStepsCompleted, verdict.stepsCompleted)
                gateCurrentStep = verdict.currentStep
                if (verdict.totalSteps > 0) gateTotalSteps = verdict.totalSteps
                if (verdict.completed == true) {
                    gateConfirmCode = verdict.confirmCode ?: ""
                    gateNotifyBody = verdict.notifyBody ?: ""
                    gateSkipReason = verdict.skipReason ?: ""
                    gatePhase = "verified"; return@LaunchedEffect
                }
                if (verdict.expired) {
                    gateError = Lang.t("The ad session expired. Save again and complete the ads — your setting was not saved.")
                    gateCanRetryCheck = false; gatePhase = "error"; return@LaunchedEffect
                }
            }
            delay(1200L)
        }
        if (gatePhase == "waiting") {
            gateError = Lang.t("Ad verification is not complete yet. Finish the step in your browser and tap Retry check, or restart the ads.")
            gateCanRetryCheck = true; gatePhase = "error"
        }
    }

    // Approved: "Setting unlocked" notification, then caller saves.
    // Cooldown/disabled skip = already verified: no notification again.
    LaunchedEffect(gatePhase, gateClientKey) {
        if (gatePhase != "verified") return@LaunchedEffect
        if (gateSkipReason.isEmpty() &&
            gateNotifiedClientKey != gateClientKey &&
            AyxSync.markAudienceAdNotified(ctx, gateConfirmCode.ifEmpty { gateClientKey })
        ) {
            gateNotifiedClientKey = gateClientKey
            runCatching {
                NotificationHelper.notifyUpdate(
                    ctx,
                    "ad_verified_$gateClientKey",
                    if (gateConfirmCode.isNotEmpty()) "Setting unlocked \u2022 Code $gateConfirmCode" else "Setting unlocked",
                    gateNotifyBody.ifBlank { "Your $settingName setting is unlocked and saved." },
                )
            }
        }
        delay(if (gateConfirmCode.isNotEmpty()) 2800L else 1400L)
        if (gatePhase == "verified") { closeGate(); onSaveReady() }
    }

    if (gatePhase != "none") {
        AudienceAdGateDialog(
            title = title, accentColor = accentColor, phase = gatePhase,
            stepsCompleted = gateStepsCompleted, currentStep = gateCurrentStep,
            totalSteps = gateTotalSteps, error = gateError,
            canRetryCheck = gateCanRetryCheck, confirmCode = gateConfirmCode,
            notifyBody = gateNotifyBody,
            onOpenBrowser = {
                if (gateWatchUrl.isNotEmpty() && !openGateBrowser(gateWatchUrl)) {
                    gateError = Lang.t("The browser did not open. Enable a browser app and try again — your setting was not saved.")
                    gateCanRetryCheck = false; gatePhase = "error"
                }
            },
            onRetryCheck = { gatePhase = "waiting" },
            onRestart = { closeGate(); startSaveFlow() },
            onCancel = { closeGate(); onCancelled() },
        )
    }
}


/** Full-width Save button shown while a gated setting change is unsaved. */
@Composable
private fun PendingSettingSaveButton(onClick: () -> Unit) {
    Button(
        onClick = onClick,
        shape = RoundedCornerShape(16.dp),
        colors = ButtonDefaults.buttonColors(containerColor = AYX_RED),
        modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 6.dp).height(48.dp),
    ) { Text(Lang.t("Save"), fontWeight = FontWeight.Bold) }
    Text(
        Lang.t("Not saved yet — tap Save to verify and apply this setting."),
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.padding(horizontal = 16.dp, vertical = 2.dp),
    )
}


@Composable
internal fun AudiencePickerDialog(
    title: String,
    allLabel: String,
    guideKey: String,
    // Ad-session feature key: "freeze" | "always_online" | "single_tick".
    feature: String,
    guideIcon: androidx.compose.ui.graphics.vector.ImageVector,
    guideColor: Color,
    guideLines: List<String>,
    initialAll: Boolean,
    initialJids: List<String>,
    // Guide timing (owner 2026-12-17, Single tick): guideOnOpen=false
    // = no guide this open; guideDelayMs>0 = show that long after the
    // picker opens. Defaults keep Freeze/Always-online behaviour
    // (guide immediately, every open) unchanged.
    guideOnOpen: Boolean = true,
    guideDelayMs: Long = 0L,
    // Fired the moment the guide becomes visible (Single tick uses it
    // to consume OneTickGuidePending exactly once).
    onGuideShown: () -> Unit = {},
    accentColor: Color = AYX_GREEN,
    settingName: String = title,
    onDismiss: () -> Unit,
    onSave: (Boolean, List<String>) -> Unit,
) {
    // Everyone is the default ON state (user order): no selection =
    // Everyone. Selecting people switches to only-selected; clearing
    // the last selection returns to Everyone automatically.
    // Saveable so rotation during the ad gate cannot lose the selection
    // (a lost selection would silently save as Everyone).
    var picked by rememberSaveable(
        stateSaver = listSaver<Set<String>, String>(save = { it.toList() }, restore = { it.toSet() }),
    ) { mutableStateOf(if (initialAll) emptySet() else initialJids.toSet()) }
    val all = picked.isEmpty()
    val ctx = LocalContext.current
    // Save tap only: increments saveRequest -> AudienceAdGateHost opens
    // the ads website (or direct-saves in cooldown/backend OFF).
    // Selecting contacts / opening this picker never opens ads.
    var savingDone by remember { mutableStateOf(false) }
    var saveRequest by rememberSaveable { mutableStateOf(0) }
    var gateActive by rememberSaveable { mutableStateOf(false) }
    fun doSave() {
        if (savingDone) return
        savingDone = true
        onSave(picked.isEmpty(), picked.toList())
    }
    var searchOpen by remember { mutableStateOf(false) }
    var query by remember { mutableStateOf("") }
    var chats by remember { mutableStateOf(audienceChatsCache) }
    var chatsLoaded by remember { mutableStateOf(audienceChatsCache.isNotEmpty()) }
    val dpCache = remember { mutableStateMapOf<String, ImageBitmap?>() }
    LaunchedEffect(Unit) {
        // Prefetch audience_ads config + cooldown state now (picker
        // open), so the save tap later needs zero network.
        launch(Dispatchers.IO) { runCatching { AyxSync.prefetchAudienceAdGate(ctx) } }
        val fresh = GatewayClient.getChats()
            .filter { it.jid.endsWith("@s.whatsapp.net") || it.jid.endsWith("@lid") }
            .sortedByDescending { it.lastTs }
        if (fresh.isNotEmpty()) { chats = fresh; audienceChatsCache = fresh }
        chatsLoaded = true
    }
    // Guide dialog: Freeze/Always-online = immediately, every open
    // (existing behaviour). Single tick passes guideOnOpen only when
    // the mode was just switched ON in Settings, with a 2s delay —
    // normal picker opens show no guide (owner order 2026-12-17).
    var showGuide by remember { mutableStateOf(guideOnOpen && guideDelayMs <= 0L) } // remember, not saveable: saveable restored dismissed=false on next picker open
    // Keyed on guideOnOpen, NOT Unit: if the pending flag flips true
    // after this picker already composed (settings refresh landing
    // late), the old Unit effect never re-ran and the guide was lost.
    LaunchedEffect(guideOnOpen, guideDelayMs) {
        if (guideOnOpen) {
            if (guideDelayMs > 0L) delay(guideDelayMs)
            showGuide = true
            onGuideShown()
        }
    }
    val shown = chats.filter {
        // Ghost/empty chats (no last message) hide here too, same as
        // the home list — already-selected people stay visible so
        // they can still be unselected.
        (it.jid in picked || isRealChatInfo(it)) &&
        // Search matches the DISPLAYED name too (saved contact name),
        // not just the raw gateway pushname.
        (query.isBlank() || chatInfoDisplayName(it).contains(query, true) ||
            it.name.contains(query, true) || it.chatName.contains(query, true) ||
            it.verifiedName.contains(query, true) || it.jid.substringBefore('@').contains(query))
    }

    ActivityContactPicker(onDismiss) {
        Box(
            Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)
                .navigationBarsPadding(),
        ) {
            ContactPickerLayout(
                title = title, subtitle = if (all) allLabel else Lang.f("%s selected", picked.size), onBack = onDismiss,
                searchOpen = searchOpen, query = query, searchHint = Lang.t("Search chats"),
                onSearch = { searchOpen = !searchOpen; if (!searchOpen) query = "" },
                onQuery = { query = it },
                onSelectAll = {
                    val visible = shown.map { it.jid }.toSet()
                    picked = if (visible.isNotEmpty() && picked.containsAll(visible)) picked - visible else picked + visible
                },
            ) {
                run {
                    item(key = "divider") {
                        HorizontalDivider(
                            color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.25f),
                            modifier = Modifier.padding(top = 6.dp),
                        )
                    }
                    item(key = "recent-header") {
                        Text(
                            Lang.t("Recent chats"),
                            style = MaterialTheme.typography.labelMedium,
                            color = accentColor,
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                        )
                    }
                    if (shown.isEmpty()) {
                        item(key = "empty") {
                            if (!chatsLoaded) {
                                Box(
                                    Modifier.fillMaxWidth().padding(vertical = 36.dp),
                                    contentAlignment = Alignment.Center,
                                ) { CircularProgressIndicator(color = accentColor) }
                            } else {
                                Text(
                                    Lang.t("No chats found"),
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
                                )
                            }
                        }
                    }
                    itemsIndexed(shown, key = { _, c -> c.jid }) { _, c ->
                        // Same name as the home chat list (saved contact
                        // name first) — raw gateway name alone caused the
                        // picker-vs-chat-list name mismatch.
                        val label = chatInfoDisplayName(c)
                        val isSel = c.jid in picked
                        Row(
                            Modifier.fillMaxWidth()
                                .clickable { picked = if (isSel) picked - c.jid else picked + c.jid }
                                .padding(horizontal = 16.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Avatar(c.jid, label, dpCache, 44.dp)
                            Spacer(Modifier.width(14.dp))
                            Column(Modifier.weight(1f)) {
                                Text(Lang.t(label), style = MaterialTheme.typography.bodyLarge, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                Text(
                                    c.jid.substringBefore('@'),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                )
                            }
                            Box(
                                Modifier.size(24.dp).clip(CircleShape)
                                    .background(if (isSel) accentColor else Color.Transparent)
                                    .border(1.5.dp, if (isSel) accentColor else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.55f), CircleShape),
                                contentAlignment = Alignment.Center,
                            ) {
                                if (isSel) AyxIcon(Icons.Filled.Check, null, tint = Color.White, modifier = Modifier.size(15.dp))
                            }
                        }
                    }
                }
            }
            ExtendedFloatingActionButton(
                onClick = { saveRequest++ },
                icon = { AyxIcon(Icons.Filled.Check, "save") },
                text = { Text(Lang.t("Save"), fontWeight = FontWeight.Bold) },
                containerColor = accentColor,
                contentColor = Color.White,
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier.align(Alignment.BottomEnd).padding(18.dp),
            )
        }
    }
    AudienceAdGateHost(
        feature = feature, title = title, settingName = settingName,
        accentColor = accentColor, startRequest = saveRequest,
        onSaveReady = { doSave() },
        onCancelled = {
            AyxToast.show(ctx, Lang.t("Setting not saved — tap Save to try again"), Toast.LENGTH_LONG)
        },
        onActiveChange = { gateActive = it },
    )
    if (showGuide && !gateActive) AudienceGuideDialog(
        icon = guideIcon,
        color = guideColor,
        title = title,
        lines = guideLines,
        onDismiss = { showGuide = false },
    )
}


/**
 * Full-screen audience save ad gate, instant browser open (owner
 * order 2026-12-17): ads run on imayx.in/watch/ in the external
 * browser (active steps only — zero durations skipped — server
 * verified); this screen only waits, shows backend step progress
 * ("Step X of Y" from the server), and can reopen the browser.
 * Back/close aborts with NO save. Backend approval shows the secure
 * code ("verified"), sends the notification and only then saves;
 * expiry/failure lands on "error" with retry-check / restart / cancel.
 */
@Composable
private fun AudienceAdGateDialog(
    title: String,
    accentColor: Color,
    phase: String,
    stepsCompleted: Int,
    currentStep: Int,
    totalSteps: Int,
    error: String,
    canRetryCheck: Boolean,
    confirmCode: String,
    notifyBody: String = "",
    onOpenBrowser: () -> Unit,
    onRetryCheck: () -> Unit,
    onRestart: () -> Unit,
    onCancel: () -> Unit,
) {
    Dialog(
        // "verified" is the brief post-approval confirmation (notification
        // already sent, save imminent) and is not cancellable; every
        // earlier phase aborts with no save.
        onDismissRequest = { if (phase != "verified") onCancel() },
        properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false),
    ) {
        val gateDark = MaterialTheme.colorScheme.surface.luminance() < 0.5f
        val gateCorner = AyxUiPrefs.cornerDp.intValue.coerceAtLeast(24).dp
        val gateHeaderTxt = AyxCustomThemeStore.headerTextColorOrNull() ?: MaterialTheme.colorScheme.onSurface
        val gateCardBg = AyxCustomThemeStore.settingsUiColorOrNull() ?: MaterialTheme.colorScheme.surfaceContainer
        val gateCardTxt = AyxCustomThemeStore.settingsTextColorOrNull() ?: MaterialTheme.colorScheme.onSurface
        val gateCardSub = gateCardTxt.copy(alpha = 0.68f)
        val gateBorder = BorderStroke(1.dp, gateCardTxt.copy(alpha = 0.08f))
        val gateTileBg = if (gateDark) gateCardTxt.copy(alpha = 0.07f) else Color.Black.copy(alpha = 0.05f)
        EdgeToEdgeDialogWindow(AyxUiPrefs.frameBg(gateDark))
        Column(Modifier.fillMaxSize().background(AyxUiPrefs.frameBg(gateDark)).statusBarsPadding().navigationBarsPadding()) {
            Row(
                Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                if (phase != "verified") {
                    AyxGlassCircle(onClick = onCancel) {
                        AyxIcon(Icons.Filled.Close, "Close", tint = gateHeaderTxt)
                    }
                } else {
                    Spacer(Modifier.size(44.dp))
                }
                Spacer(Modifier.width(10.dp))
                Column(Modifier.weight(1f)) {
                    Text(
                        when (phase) {
                            "waiting" -> Lang.f("Step %s of %s", currentStep.coerceIn(1, totalSteps.coerceAtLeast(1)), totalSteps.coerceAtLeast(1))
                            "verified" -> Lang.t("Setting unlocked")
                            else -> Lang.t("Verification incomplete")
                        },
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = gateHeaderTxt,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(Lang.t(title),
                        style = MaterialTheme.typography.labelSmall,
                        color = gateHeaderTxt.copy(alpha = 0.68f),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                if (phase == "waiting") {
                    Surface(shape = CircleShape, color = gateTileBg, border = gateBorder) {
                        Text(
                            Lang.f("%s/%s done", stepsCompleted, totalSteps.coerceAtLeast(1)),
                            color = gateHeaderTxt,
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.SemiBold,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                        )
                    }
                }
            }
            Surface(
                shape = RoundedCornerShape(topStart = gateCorner, topEnd = gateCorner),
                color = MaterialTheme.colorScheme.background,
                modifier = Modifier.fillMaxSize(),
            ) {
                Box(Modifier.fillMaxSize().padding(horizontal = 18.dp, vertical = 20.dp), contentAlignment = Alignment.Center) {
                    Surface(
                        shape = RoundedCornerShape(26.dp),
                        color = gateCardBg,
                        border = gateBorder,
                        modifier = Modifier.fillMaxWidth().widthIn(max = 420.dp),
                    ) {
                        when (phase) {
                            "waiting" -> {
                                Column(
                                    Modifier.fillMaxWidth().padding(22.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                ) {
                                    Box(
                                        Modifier.size(64.dp).clip(CircleShape).background(accentColor.copy(alpha = 0.14f)),
                                        contentAlignment = Alignment.Center,
                                    ) {
                                        CircularProgressIndicator(color = accentColor, strokeWidth = 3.dp, modifier = Modifier.size(30.dp))
                                    }
                                    Spacer(Modifier.height(16.dp))
                                    Text(
                                        Lang.t("Complete verification in browser"),
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.Bold,
                                        color = gateCardTxt,
                                        textAlign = TextAlign.Center,
                                    )
                                    Spacer(Modifier.height(6.dp))
                                    Text(
                                        Lang.f("Finish %s short step(s) in the opened browser tab. This screen saves automatically once approved.", totalSteps.coerceAtLeast(1)),
                                        style = MaterialTheme.typography.bodySmall,
                                        color = gateCardSub,
                                        textAlign = TextAlign.Center,
                                    )
                                    Spacer(Modifier.height(20.dp))
                                    val steps = totalSteps.coerceAtLeast(1)
                                    Row(
                                        Modifier.fillMaxWidth().padding(horizontal = 8.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                    ) {
                                        for (n in 1..steps) {
                                            val done = n <= stepsCompleted
                                            val isCur = n == currentStep.coerceIn(1, steps) && !done
                                            Box(
                                                Modifier.size(34.dp).clip(CircleShape)
                                                    .background(
                                                        when {
                                                            done -> accentColor
                                                            isCur -> accentColor.copy(alpha = 0.20f)
                                                            else -> gateTileBg
                                                        },
                                                    )
                                                    .border(
                                                        width = 1.dp,
                                                        color = if (done || isCur) accentColor else gateCardTxt.copy(alpha = 0.14f),
                                                        shape = CircleShape,
                                                    ),
                                                contentAlignment = Alignment.Center,
                                            ) {
                                                if (done) {
                                                    AyxIcon(Icons.Filled.Check, null, tint = Color.White, modifier = Modifier.size(16.dp))
                                                } else {
                                                    Text(
                                                        Lang.f("%s", n),
                                                        style = MaterialTheme.typography.labelMedium,
                                                        fontWeight = FontWeight.Bold,
                                                        color = if (isCur) accentColor else gateCardSub,
                                                    )
                                                }
                                            }
                                            if (n < steps) {
                                                Box(
                                                    Modifier.weight(1f).height(2.dp).padding(horizontal = 6.dp)
                                                        .clip(CircleShape)
                                                        .background(if (n <= stepsCompleted) accentColor else gateCardTxt.copy(alpha = 0.14f)),
                                                )
                                            }
                                        }
                                    }
                                    Spacer(Modifier.height(22.dp))
                                    Button(
                                        onClick = onOpenBrowser,
                                        shape = CircleShape,
                                        colors = ButtonDefaults.buttonColors(containerColor = accentColor, contentColor = Color.White),
                                        modifier = Modifier.fillMaxWidth().height(50.dp),
                                    ) { Text(Lang.t("Open browser again"), fontWeight = FontWeight.SemiBold) }
                                    Spacer(Modifier.height(10.dp))
                                    OutlinedButton(
                                        onClick = onCancel,
                                        shape = CircleShape,
                                        border = BorderStroke(1.dp, gateCardTxt.copy(alpha = 0.18f)),
                                        modifier = Modifier.fillMaxWidth().height(48.dp),
                                    ) { Text(Lang.t("Cancel"), color = gateCardTxt) }
                                }
                            }
                            "verified" -> {
                                Column(
                                    Modifier.fillMaxWidth().padding(22.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                ) {
                                    Box(
                                        Modifier.size(64.dp).clip(CircleShape).background(accentColor.copy(alpha = 0.14f)),
                                        contentAlignment = Alignment.Center,
                                    ) {
                                        AyxIcon(Icons.Filled.CheckCircle, null, tint = accentColor, modifier = Modifier.size(34.dp))
                                    }
                                    Spacer(Modifier.height(16.dp))
                                    Text(
                                        Lang.t("Setting unlocked"),
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.Bold,
                                        color = gateCardTxt,
                                    )
                                    Spacer(Modifier.height(6.dp))
                                    Text(
                                        notifyBody.ifBlank { Lang.t("Server approved. Saving your setting…") },
                                        style = MaterialTheme.typography.bodySmall,
                                        color = gateCardSub,
                                        textAlign = TextAlign.Center,
                                    )
                                    if (confirmCode.isNotEmpty()) {
                                        Spacer(Modifier.height(18.dp))
                                        Surface(shape = RoundedCornerShape(18.dp), color = gateTileBg, modifier = Modifier.fillMaxWidth()) {
                                            Column(Modifier.padding(14.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                                                Text(Lang.t("YOUR SECURE CODE"), style = MaterialTheme.typography.labelSmall, color = gateCardSub)
                                                Text(confirmCode, style = MaterialTheme.typography.headlineLarge, fontWeight = FontWeight.Bold, letterSpacing = 5.sp, color = gateCardTxt)
                                            }
                                        }
                                        Spacer(Modifier.height(8.dp))
                                        Text(
                                            Lang.t("Same code is shown on the browser page — verification is complete."),
                                            style = MaterialTheme.typography.labelSmall,
                                            color = gateCardSub,
                                            textAlign = TextAlign.Center,
                                        )
                                    }
                                }
                            }
                            else -> {
                                Column(
                                    Modifier.fillMaxWidth().padding(22.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                ) {
                                    Box(
                                        Modifier.size(60.dp).clip(CircleShape).background(Color(0xFFFF6961).copy(alpha = 0.14f)),
                                        contentAlignment = Alignment.Center,
                                    ) {
                                        AyxIcon(Icons.Filled.Info, null, tint = Color(0xFFFF6961), modifier = Modifier.size(30.dp))
                                    }
                                    Spacer(Modifier.height(14.dp))
                                    Text(
                                        Lang.t("Verification incomplete"),
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.Bold,
                                        color = gateCardTxt,
                                    )
                                    Spacer(Modifier.height(6.dp))
                                    Text(
                                        error.ifBlank { Lang.t("Ad verification could not be completed. Your setting has not been saved.") },
                                        style = MaterialTheme.typography.bodySmall,
                                        color = gateCardSub,
                                        textAlign = TextAlign.Center,
                                    )
                                    Spacer(Modifier.height(20.dp))
                                    if (canRetryCheck) {
                                        Button(
                                            onClick = onRetryCheck,
                                            shape = CircleShape,
                                            colors = ButtonDefaults.buttonColors(containerColor = accentColor, contentColor = Color.White),
                                            modifier = Modifier.fillMaxWidth().height(50.dp),
                                        ) { Text(Lang.t("Retry check"), fontWeight = FontWeight.SemiBold) }
                                        Spacer(Modifier.height(10.dp))
                                    }
                                    Button(
                                        onClick = onRestart,
                                        shape = CircleShape,
                                        colors = ButtonDefaults.buttonColors(containerColor = accentColor, contentColor = Color.White),
                                        modifier = Modifier.fillMaxWidth().height(50.dp),
                                    ) { Text(Lang.t("Restart ads"), fontWeight = FontWeight.SemiBold) }
                                    Spacer(Modifier.height(10.dp))
                                    OutlinedButton(
                                        onClick = onCancel,
                                        shape = CircleShape,
                                        border = BorderStroke(1.dp, gateCardTxt.copy(alpha = 0.18f)),
                                        modifier = Modifier.fillMaxWidth().height(48.dp),
                                    ) { Text(Lang.t("Cancel"), color = gateCardTxt) }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
