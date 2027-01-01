package ayx.whatsapp

import ayx.whatsapp.core.ayxPress
import ayx.whatsapp.ui.AyxAnimatedScreen
import android.app.Activity
import android.content.Context
import android.provider.Settings
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.foundation.clickable
import androidx.compose.runtime.key
import androidx.compose.ui.unit.sp
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.ui.draw.clipToBounds
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.flow.first
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.SupportAgent
import androidx.compose.material.icons.filled.SystemUpdate
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Group
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Sync
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.RecordVoiceOver
import androidx.compose.material.icons.filled.Animation
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.RoundedCorner
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Wallpaper
import androidx.compose.material.icons.filled.BlurOn
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.QrCode2
import androidx.compose.material.icons.filled.RadioButtonUnchecked
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.DoneAll
import androidx.compose.material.icons.filled.Done
import androidx.compose.material.icons.filled.Storage
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.Memory
import androidx.compose.material.icons.filled.RemoveRedEye
import androidx.compose.material.icons.filled.CloudOff
import androidx.compose.material.icons.filled.Language
import androidx.compose.material.icons.filled.Translate
import androidx.compose.material.icons.filled.Chat
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.RepeatMode
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.foundation.BorderStroke
import androidx.compose.material3.Icon
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONObject


@Composable
internal fun SettingsScreen(status: GatewayClient.Status, settings: GatewayClient.Settings, page: String, onPage: (String) -> Unit, wallpaperVersion: Int, topInset: Dp = 0.dp,
    onToggle: (JSONObject) -> Unit, onRules: (List<GatewayClient.Rule>) -> Unit, onLogout: () -> Unit, ctx: Context,
    onApiSaved: (GatewayClient.Settings) -> Unit, onSaveName: (String) -> Unit,
    onPickWallpaper: () -> Unit, onRemoveWallpaper: () -> Unit, onPickPhoto: () -> Unit,
    dpCache: MutableMap<String, ImageBitmap?>, messages: List<GatewayClient.Msg>,
    onOpenAyxChat: () -> Unit = {},
    onOpenSearch: () -> Unit = {},
    settingsListState: LazyListState = rememberLazyListState()) {
    LaunchedEffect(page) { AyxSync.refreshConfigAsync(ctx) }
    // back arrow + title live in the top app bar; sub-pages have no second arrow
    // v190 (A): no inner AnimatedContent here — the outer AyxAnimatedScreen
    // already animates on settingsPage (its key includes it), so a second
    // fade stacked on top made every settings open stutter. One transition.
    when (page) {
            "general" -> SettingsSubPage(topInset) { GeneralSettings(settings, onToggle, openProtection = { onPage("protection") }) }
            "sound" -> SettingsSubPage(topInset) { SoundSettingsPage() }
            "partnertrack" -> SettingsSubPage(topInset) { PartnerTrackerPage(onOpenPicker = { PartnerTrackerStore.pickerOpen.value = true }) }
            "protection" -> SettingsSubPage(topInset) { ProtectionSettings() }
            "font" -> SettingsSubPage(topInset) { FontSettings(ctx) }
            "emoji" -> SettingsSubPage(topInset) { EmojiSettings(ctx) }
            "broadcast" -> SettingsSubPage(topInset) { BroadcastScreen(ctx) }
            "apiconfig" -> SettingsSubPage(topInset) { AiApiSettings(settings, onApiSaved, onToggle) }
            "ai" -> SettingsSubPage(topInset) { AiSettings(settings, onToggle, messages, dpCache, onOpenApi = { onPage("apiconfig") }, onOpenImageAi = { onPage("imageai") }, onOpenMemory = { onPage("aimemory") }, onOpenVoiceText = { onPage("voicetotext") }) }
            "imageai" -> SettingsSubPage(topInset) { ImageAiSettings(settings, onToggle, ctx) }
            "voicetotext" -> SettingsSubPage(topInset) { VoiceToTextSettings() }
            "aimemory" -> AiMemoryScreen(topInset)   // has its OWN scroll — must NOT be wrapped in SettingsSubPage
            "chat" -> SettingsSubPage(topInset) { ChatSettings(onOpenWallpaper = { onPage("wallpaper") }, onOpenGlassBubbles = { onPage("glassbubbles") }, onOpenAppearance = { onPage("appearance") }) }
            "wallpaper" -> SettingsSubPage(topInset) { WallpaperSettings(ctx, wallpaperVersion, onPickWallpaper, onRemoveWallpaper) }
            "glassbubbles" -> SettingsSubPage(topInset) { GlassBubblesSettingsPage() }
            "appearance" -> SettingsSubPage(topInset) { AppearanceSettings(onOpenTextAnim = { onPage("textanim") }, onOpenMsgMotion = { onPage("msgmotion") }, onOpenIconStyle = { onPage("iconstyle") }, onOpenBlurAnim = { onPage("bluranim") }, onOpenStyleBlur = { onPage("styleblur") }, onOpenFont = { onPage("font") }, onOpenEmoji = { onPage("emoji") }, onOpenLookFeel = { onPage("lookfeel") }, onOpenTextFolder = { onPage("textfolder") }, onOpenIconsFolder = { onPage("iconsfolder") }) }
            "textfolder" -> SettingsSubPage(topInset) { AyxTextStyleFolderPage(onOpenTextAnim = { onPage("textanim") }, onOpenMsgMotion = { onPage("msgmotion") }, onOpenFont = { onPage("font") }, onOpenEmoji = { onPage("emoji") }) }
            "iconsfolder" -> SettingsSubPage(topInset) { AyxAppIconsFolderPage(onOpenIconStyle = { onPage("iconstyle") }) }
            "ui" -> SettingsSubPage(topInset) { AyxUiFoldersHome(onOpen = onPage) }
            "uilayout" -> SettingsSubPage(topInset) { AyxUiSettingsScreen() }
            "gestures" -> AyxGesturesSettingsPage(topInset = topInset)
            "composer" -> AyxComposerSettingsPage(topInset = topInset)
            "chatstyle" -> AyxChatStyleSettingsPage(topInset = topInset)
            "translatemsg" -> SettingsSubPage(topInset) { TranslateMessageSettingsPage() }
            "voice" -> SettingsSubPage(topInset) { AyxVoiceHubPage(onOpenVoiceToText = { onPage("voicetotext") }, onOpenVoiceTextApi = { onPage("voicetextapi") }) }
            "voicetextapi" -> SettingsSubPage(topInset) { AyxVoiceToTextSettingsPage() }
            "language" -> SettingsSubPage(topInset) { LanguageSettingsPage() }
            "styleblur" -> SettingsSubPage(topInset) { StyleBlurSettingsPage() }
            "lookfeel" -> SettingsSubPage(topInset) { LookFeelScreen(onOpenFont = { onPage("font") }) }
            "bluranim" -> SettingsSubPage(topInset) { BlurAnimationSettingsPage(onOpenAnimStyle = { onPage("animstyle") }) }
            "animstyle" -> SettingsSubPage(topInset) { AnimationStyleSettingsPage() }
            "textanim" -> SettingsSubPage(topInset) { TextAnimationSettings() }
            "msgmotion" -> SettingsSubPage(topInset) { MessageMotionSettingsPage() }
            "iconstyle" -> SettingsSubPage(topInset) { IconStyleSettingsPage() }
            "feedback" -> if (!AyxSync.feedbackUnavailable.value && AyxSync.feedbackEnabled(ctx)) SettingsSubPage(topInset) { FeedbackTicketScreen(onTicketCreated = onOpenAyxChat, onOpenExistingChat = onOpenAyxChat) }
                else SettingsHome(status, contentPadding = PaddingValues(top = topInset + 20.dp, bottom = 24.dp), listState = settingsListState, onOpenSearch = onOpenSearch) { onPage(it) }
            "about" -> SettingsSubPage(topInset) { AboutSettings(ctx, onLogout) }
            "sync" -> SettingsSubPage(topInset) { DriveBackupSection() }
            "updates" -> SettingsSubPage(topInset) { UpdatesSettingsPage() }
            "support" -> SettingsSubPage(topInset) { SupportSettings(ctx) }
            else -> SettingsHome(status, contentPadding = PaddingValues(top = topInset + 20.dp, bottom = 24.dp), listState = settingsListState, onOpenSearch = onOpenSearch) { onPage(it) }
    }
}


// category accent colors (subtle, per-category)
internal val CAT_GENERAL = Color(0xFFB69DF8)

internal val CAT_AUTOREPLY = Color(0xFFFFB26B)

internal val CAT_AI = Color(0xFF82AAFF)

internal val CAT_WALLPAPER = Color(0xFF4DD0C4)

private val CAT_APPEARANCE = Color(0xFFFF7EB6)

private val CAT_ABOUT = Color(0xFF6BA8FF)

private val CAT_SUPPORT = Color(0xFF4DD07A)

internal val OK_GREEN = Color(0xFF4DD07A)

internal val WARN_AMBER = Color(0xFFFFC24D)

internal val ERR_RED = Color(0xFFFF5A5A)



private data class SettingsSearchEntry(

    val page: String, val title: String, val desc: String, val keywords: String,

    val icon: androidx.compose.ui.graphics.vector.ImageVector, val tint: Color,

    // Exact setting row to highlight on the target page (device
    // settings "ye raha" line); null for plain page entries.
    val highlight: String? = null,
)


/** Row title to highlight after a settings-search jump. */
internal object SettingsSearchHighlight {
    var key by mutableStateOf<String?>(null)
}


@Composable
internal fun SettingsSearchResults(query: String, topInset: Dp = 0.dp, onOpen: (String, String?) -> Unit) {
    val entries = listOf(
        // Single settings first, device-settings style: searching
        // "freeze"/"last"/"tick" shows the setting itself, tap opens
        // its page directly.
        SettingsSearchEntry("general", "Freeze last seen", "General · Your last seen stays frozen, never show online", "freeze last seen offline hide", Icons.Filled.CloudOff, Color(0xFFFF7EB6), highlight = "Freeze last seen"),
        SettingsSearchEntry("general", "Single tick mode", "General · Everyone sees only one tick", "single tick one tick delivered read receipt", Icons.Filled.Done, Color(0xFF4DD0C4), highlight = "Single tick mode"),
        SettingsSearchEntry("general", "Always online", "General · Stay online all the time", "always online presence", Icons.Filled.Bolt, CAT_GENERAL, highlight = "Always online"),
        SettingsSearchEntry("general", "Always online for", "General · Who can see you online", "always online for selected people show online hide", Icons.Filled.Bolt, CAT_GENERAL, highlight = "Always online for"),
        SettingsSearchEntry("general", "Freeze for", "General · Who your last seen stays frozen for", "freeze for selected people last seen hide", Icons.Filled.CloudOff, Color(0xFFFF7EB6), highlight = "Freeze for"),
        SettingsSearchEntry("general", "Single tick for", "General · Who sees only one tick", "single tick for selected people one tick delivered read", Icons.Filled.Done, Color(0xFF4DD0C4), highlight = "Single tick for"),
        SettingsSearchEntry("general", "Hide status view", "General · View status without showing seen", "hide status view seen", Icons.Filled.RemoveRedEye, Color(0xFF82AAFF), highlight = "Hide status view"),
        SettingsSearchEntry("general", "Hide status for", "General · Who won't see your status view", "hide status for selected people seen", Icons.Filled.RemoveRedEye, Color(0xFF82AAFF), highlight = "Hide status for"),
        SettingsSearchEntry("general", "Auto-read messages", "General · Mark messages read automatically", "auto read blue tick", Icons.Filled.DoneAll, CAT_WALLPAPER, highlight = "Auto-read messages"),
        SettingsSearchEntry("general", "Run in background", "General · Auto-restart gateway after reboot", "background battery restart gateway", Icons.Filled.CloudOff, CAT_AI, highlight = "Run in background"),
        SettingsSearchEntry("general", "General", "Online, privacy and messages", "online privacy messages", Icons.Filled.Tune, CAT_GENERAL),
        SettingsSearchEntry("protection", "Application protection", "App passcode, fingerprint and face unlock", "passcode fingerprint lock pin", Icons.Filled.Lock, CAT_GENERAL),
        SettingsSearchEntry("ui", "UI", "Interface, Gestures, Message Box, Chat Style & Voice", "ui round frame header navigation bar gestures composer chat style voice", Icons.Filled.RoundedCorner, CAT_AUTOREPLY),
        SettingsSearchEntry("uilayout", "Interface & Layout", "Round frame, theme palette, header & nav bar", "interface layout round frame corner theme palette header nav", Icons.Filled.RoundedCorner, CAT_AUTOREPLY),
        SettingsSearchEntry("gestures", "Gestures", "Swipes, double-tap, edge sensitivity & haptics", "gestures swipe reply back double tap haptics pinch zoom", Icons.Filled.Tune, CAT_WALLPAPER),
        SettingsSearchEntry("composer", "Message Box & Sending", "Enter key, buttons, multiline & drafts", "message box sending composer enter mic camera attach draft", Icons.Filled.Chat, CAT_AI),
        SettingsSearchEntry("chatstyle", "Chat Style", "Bubble roundness, spacing, avatars, timestamps & ticks", "chat style bubble spacing avatar timestamp ticks date pill", Icons.Filled.Palette, CAT_APPEARANCE),
        SettingsSearchEntry("translatemsg", "Translate Message", "UI · Double-tap any message, on-device ML Kit, no API key", "translate message double tap language hindi english offline ml kit no api key", Icons.Filled.Translate, Color(0xFF4DD0C4)),
        SettingsSearchEntry("voice", "Voice", "Voice features and Voice to Text model", "voice speech transcript whisper", Icons.Filled.Tune, Color(0xFF25D366)),
        SettingsSearchEntry("voicetotext", "Voice to Text · No API Key", "tinyasr on-device model, Roman text", "voice to text tinyasr no api key roman hindi transcribe model download", Icons.Filled.RecordVoiceOver, Color(0xFF25D366)),
        SettingsSearchEntry("voicetextapi", "Voice to Text · API Key", "Whisper Tiny model, API key needed", "voice to text whisper api key transcribe model download 40mb", Icons.Filled.Download, Color(0xFF25D366)),
        SettingsSearchEntry("textfolder", "Text & Fonts", "Text animation, message motion, font & emoji", "text font emoji animation motion", Icons.Filled.Animation, CAT_APPEARANCE),
        SettingsSearchEntry("iconsfolder", "Icons & App Icon", "In-app icon style and launcher icon", "icon style app icon launcher", Icons.Filled.Palette, CAT_APPEARANCE),
        SettingsSearchEntry("ai", "AI Assistant", "AI replies, groups and language", "ai reply gemini groq language", Icons.Filled.AutoAwesome, CAT_AI),
        SettingsSearchEntry("apiconfig", "AI API", "API keys and providers", "api key provider gemini groq openrouter", Icons.Filled.AutoAwesome, CAT_AI),
        SettingsSearchEntry("imageai", "Image AI", "AI image editing", "image edit ai photo", Icons.Filled.AutoAwesome, CAT_AI),
        SettingsSearchEntry("aimemory", "AI Memory", "What the AI remembers", "memory remember ai", Icons.Filled.AutoAwesome, CAT_AI),
        SettingsSearchEntry("chat", "Chat", "Wallpaper, bubble style and header", "wallpaper bubble header type box", Icons.Filled.Chat, CAT_WALLPAPER),
        SettingsSearchEntry("wallpaper", "Wallpaper", "Chat background", "wallpaper background photo", Icons.Filled.Wallpaper, CAT_WALLPAPER),
        SettingsSearchEntry("glassbubbles", "Glass Bubbles", "Bubble glass style", "glass bubble style", Icons.Filled.Chat, CAT_WALLPAPER),
        SettingsSearchEntry("appearance", "Group tab", "Appearance · Navigation bar me alag Group tab", "group tab navigation bar groups", Icons.Filled.Group, CAT_APPEARANCE, highlight = "Group tab"),
        SettingsSearchEntry("appearance", "Community tab", "Appearance · Navigation bar me alag Community tab", "community tab navigation bar communities", Icons.Filled.Groups, CAT_APPEARANCE, highlight = "Community tab"),
        SettingsSearchEntry("appearance", "Navigation bar", "Appearance · Group, Community, Status, Settings tabs", "navigation bar navi tabs group community", Icons.Filled.Group, CAT_APPEARANCE, highlight = "Group tab"),
        SettingsSearchEntry("ai", "Human-like presence", "AI Assistant · Read, online + type, reply, offline", "human presence typing online ai reply", Icons.Filled.Bolt, Color(0xFF4DD0C4), highlight = "Human-like presence"),
        SettingsSearchEntry("language", "Language", "App language and live preview", "language bhasha russian indonesian polish hindi arabic spanish preview", Icons.Filled.Language, Color(0xFF4DD07A)),
        SettingsSearchEntry("appearance", "Appearance", "Theme, palette, font, long press, motion blur and swipe", "theme palette font colour color dark long press ios selection menu motion blur scroll swipe actions", Icons.Filled.Palette, CAT_APPEARANCE),
        SettingsSearchEntry("styleblur", "Style Blur", "Header, navigation and rounded box blur", "blur header navigation rounded box frost", Icons.Filled.BlurOn, CAT_APPEARANCE),
        SettingsSearchEntry("bluranim", "Blur Animation", "Blur motion settings", "blur animation motion", Icons.Filled.Animation, CAT_APPEARANCE),
        SettingsSearchEntry("lookfeel", "Look & Feel", "Animations and motion", "animation motion look feel", Icons.Filled.Animation, CAT_APPEARANCE),
        SettingsSearchEntry("textanim", "Text Animation", "Typing animation", "text animation typing", Icons.Filled.Animation, CAT_APPEARANCE),
        SettingsSearchEntry("msgmotion", "Message Motion", "Message entrance motion", "message motion animation", Icons.Filled.Animation, CAT_APPEARANCE),
        SettingsSearchEntry("iconstyle", "Icon Style", "App icon and icon pack", "icon style pack app icon", Icons.Filled.Palette, CAT_APPEARANCE),
        SettingsSearchEntry("font", "Font", "App font", "font text typeface", Icons.Filled.Palette, CAT_APPEARANCE),
        SettingsSearchEntry("emoji", "Emoji", "Emoji style", "emoji style", Icons.Filled.Palette, CAT_APPEARANCE),
        SettingsSearchEntry("sync", "Sync", "Drive backup of API keys & prompts", "drive backup sync google", Icons.Filled.Sync, CAT_AI),
        SettingsSearchEntry("updates", "Updates", "Check latest release and What's New preview", "update release changelog version whats new", Icons.Filled.SystemUpdate, AYX_GREEN),
        SettingsSearchEntry("broadcast", "Broadcast", "Send bulk messages via JSON with timer", "broadcast bulk json timer", Icons.Filled.Share, CAT_AUTOREPLY),
        SettingsSearchEntry("feedback", "Feedback", "Send screenshot or report an issue to AyX", "feedback bug report screenshot support ticket", Icons.Filled.SupportAgent, CAT_SUPPORT),
        SettingsSearchEntry("about", "About", "App information and reset", "about version reset unlink logout", Icons.Filled.Info, CAT_ABOUT),
        SettingsSearchEntry("support", "Support Development", "Donate via UPI or crypto to support AyX", "donate upi crypto support", Icons.Filled.Favorite, CAT_SUPPORT),
    )
    val q = query.trim().lowercase()
    val filtered = if (q.isEmpty()) entries else entries.filter {
        it.title.lowercase().contains(q) || it.desc.lowercase().contains(q) || it.keywords.contains(q)
    }
    // Opaque single screen: covers the settings page completely and
    // consumes touches so nothing behind it can be tapped through.
    Box(
        Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)
            .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) {},
    ) {
        if (filtered.isEmpty()) {
            Box(Modifier.fillMaxSize().padding(top = topInset), contentAlignment = Alignment.Center) {
                Text(Lang.t("No settings found"), color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        } else {
            Column(
                Modifier.fillMaxSize().verticalScroll(rememberScrollState())
                    .padding(start = 16.dp, end = 16.dp, top = maxOf(topInset, WindowInsets.statusBars.asPaddingValues().calculateTopPadding() + 68.dp), bottom = 8.dp),
            ) {
                StyledSurface(shape = RoundedCornerShape(28.dp), color = MaterialTheme.colorScheme.surfaceContainer, modifier = Modifier.fillMaxWidth()) {
                    Column(Modifier.padding(vertical = 4.dp, horizontal = 12.dp)) {
                        filtered.forEachIndexed { i, e ->
                            if (i > 0) UiDivider()
                            SettingsHomeRow(e.icon, e.tint, e.title, e.desc) { onOpen(e.page, e.highlight) }
                        }
                    }
                }
                Spacer(Modifier.height(24.dp))
            }
        }
    }
}


private data class AyxSettingsItem(

    val page: String,

    val icon: androidx.compose.ui.graphics.vector.ImageVector,

    val badgeShape: AyxBadgeShape,

    val tone: Int,

    val title: String,

    val desc: String,
)


@Composable
internal fun SettingsHome(
    status: GatewayClient.Status,
    contentPadding: androidx.compose.foundation.layout.PaddingValues = androidx.compose.foundation.layout.PaddingValues(0.dp),
    listState: LazyListState = rememberLazyListState(),
    onOpenSearch: () -> Unit = {},
    onOpen: (String) -> Unit,
) {
    val ctx = LocalContext.current
    val dark = MaterialTheme.colorScheme.surface.luminance() < 0.5f
    val rowBg = if (dark) Color(0xFF141518) else MaterialTheme.colorScheme.surfaceContainer
    // feedbackEnabled() pehli baar app_config.json file read + JSON parse
    // karta hai — composition (main thread) me mat karo, Settings khulte
    // hi frame rukta tha. IO par check, tab tak pichli known state.
    val cfgVer = AyxSync.configVersion.value
    val feedbackOff = AyxSync.feedbackUnavailable.value
    var showFeedback by remember { mutableStateOf(cfgVer >= 0 && !feedbackOff) }
    LaunchedEffect(cfgVer, feedbackOff) {
        showFeedback = withContext(Dispatchers.IO) {
            cfgVer >= 0 && !feedbackOff && AyxSync.feedbackEnabled(ctx)
        }
    }
    val langName = Lang.languages.firstOrNull { it.first == Lang.code.value }?.second ?: "English"

    // Exact AyX M3E Settings list: original WhatsAyX names, AyX scalloped icon badges,
    // 2dp segmented gaps, no profile photo in header.
    val items = remember(showFeedback, langName) {
        buildList {
            add(AyxSettingsItem("general", Icons.Filled.Tune, AyxBadgeShape.CLOVER_4, 0, "General", "Online, privacy and messages"))
            add(AyxSettingsItem("ui", Icons.Filled.RoundedCorner, AyxBadgeShape.COOKIE_6, 1, "UI", "Round frame, theme palette, header & nav bar"))
            add(AyxSettingsItem("ai", Icons.Filled.AutoAwesome, AyxBadgeShape.COOKIE_12, 2, "AI Assistant", "AI replies, groups and language"))
            add(AyxSettingsItem("chat", Icons.Filled.Chat, AyxBadgeShape.PENTAGON, 0, "Chat", "Wallpaper, bubble style and header"))
            add(AyxSettingsItem("appearance", Icons.Filled.Palette, AyxBadgeShape.COOKIE_9, 2, "Appearance", "Theme, palette and font"))
            add(AyxSettingsItem("sound", Icons.Filled.Notifications, AyxBadgeShape.COOKIE_4, 0, "Sound", "Custom received, send & notification sounds"))
            add(AyxSettingsItem("partnertrack", Icons.Filled.Favorite, AyxBadgeShape.FLOWER, 1, "Track my partner", "Online arrival & departure times"))
            add(AyxSettingsItem("language", Icons.Filled.Language, AyxBadgeShape.SUNNY, 1, "Language", langName))
            add(AyxSettingsItem("sync", Icons.Filled.Sync, AyxBadgeShape.COOKIE_4, 2, "Sync", "Drive backup of API keys & prompts"))
            add(AyxSettingsItem("updates", Icons.Filled.SystemUpdate, AyxBadgeShape.COOKIE_9, 0, "Updates", "Latest release and What's New preview"))
            add(AyxSettingsItem("broadcast", Icons.Filled.Share, AyxBadgeShape.SOFT_BURST, 0, "Broadcast", "Send bulk messages via JSON with timer"))
            if (showFeedback) {
                add(AyxSettingsItem("feedback", Icons.Filled.SupportAgent, AyxBadgeShape.FLOWER, 2, "Feedback", "Send screenshot or report an issue to AyX"))
            }
            add(AyxSettingsItem("about", Icons.Filled.Info, AyxBadgeShape.COOKIE_6, 1, "About", "App information and reset"))
            add(AyxSettingsItem("support", Icons.Filled.Favorite, AyxBadgeShape.COOKIE_12, 0, "Support Development", "Donate via UPI or crypto to support AyX"))
        }
    }

    val cardsMode = AyxUiPrefs.settingsHomeLayout.value == "cards"
    val (cardsSpin, cardsReduce) = rememberAyxSettingsCardsSpin(listState, cardsMode)
    // Hoisted LazyListState preserves scroll offset when returning from any sub-page.
    val homeHeaderClear = if (AyxUiPrefs.roundActiveFor("settings")) 10.dp else maxOf(contentPadding.calculateTopPadding(), WindowInsets.statusBars.asPaddingValues().calculateTopPadding() + 72.dp) + 4.dp
    LazyColumn(
        state = listState,
        modifier = Modifier.fillMaxSize().padding(top = homeHeaderClear).clipToBounds().motionBlur(listState),
        contentPadding = PaddingValues(
            top = 4.dp,
            bottom = contentPadding.calculateBottomPadding().coerceAtLeast(24.dp),
            start = 16.dp,
            end = 16.dp,
        ),
        verticalArrangement = Arrangement.spacedBy(if (cardsMode) 8.dp else 2.dp),
    ) {
        // Header search icon handles search — no duplicate search pill above General.
        if (cardsMode) {
            ayxSettingsCardsItems(
                spin = cardsSpin,
                reduce = cardsReduce,
                showFeedback = showFeedback,
                langName = langName,
                onOpen = onOpen,
            )
        } else {
            // AyX Material 3 Expressive segmented settings rows (2dp gap, 24dp outer corners, scalloped icon badges).
            itemsIndexed(items, key = { _, it -> "xrow_${it.page}" }) { idx, item ->
                val rSrc = remember { MutableInteractionSource() }
                val rShape = ayxSegmentedRowShape(idx, items.size)
                Row(
                    Modifier
                        .fillMaxWidth()
                        .clip(rShape)
                        .background(rowBg)
                        .ayxPress(rSrc, 0.988f)
                        .clickable(interactionSource = rSrc, indication = androidx.compose.foundation.LocalIndication.current) { onOpen(item.page) }
                        .padding(horizontal = 16.dp, vertical = 11.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    AyxSettingsIconBadge(icon = item.icon, badgeShape = item.badgeShape, tone = item.tone, size = 44.dp)
                    Spacer(Modifier.width(16.dp))
                    Text(
                        Lang.t(item.title),
                        style = MaterialTheme.typography.bodyLarge,
                        fontWeight = FontWeight.Medium,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f),
                    )
                }
            }
        }
        // Bottom section matching AyX's "Account" group — live gateway connection status.
        item(key = "status_hdr") {
            Text(
                Lang.t("Connection"),
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.padding(start = 8.dp, top = 18.dp, bottom = 8.dp),
            )
        }
        item(key = "status") {
            Box(Modifier.clip(RoundedCornerShape(24.dp))) { StatusCard(status) }
        }
    }
}


@Composable
private fun SettingsHomeRow(icon: androidx.compose.ui.graphics.vector.ImageVector, tint: Color, title: String, desc: String, onClick: () -> Unit) {
    val rowSrc = remember { MutableInteractionSource() }
    Row(
        Modifier.fillMaxWidth()
            .clip(uiShapeFor(12))
            .ayxPress(rowSrc, 0.985f)
            .clickable(interactionSource = rowSrc, indication = androidx.compose.foundation.LocalIndication.current, onClick = onClick)
            .padding(vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        IconChip(icon, tint)
        Spacer(Modifier.width(14.dp))
        Column(Modifier.weight(1f)) {
            Text(Lang.t(title), style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.SemiBold)
            Text(Lang.t(desc), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        AyxIcon(Icons.AutoMirrored.Filled.KeyboardArrowRight, null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}


/**
 * Language page (v8.74): live app Preview at the top + modern vertical
 * searchable Language list below (no horizontal slider or carousel).
 */
@Composable
private fun LanguageSettingsPage() {
    val currentCode = Lang.code.value
    val englishNames = remember {
        mapOf(
            "en" to "English", "ru" to "Russian", "es" to "Spanish", "id" to "Indonesian",
            "ar" to "Arabic", "pl" to "Polish", "de" to "German", "fa" to "Persian",
            "pt" to "Portuguese", "hi" to "Hindi", "ur" to "Urdu", "bn" to "Bengali",
            "tr" to "Turkish", "fr" to "French", "it" to "Italian", "zh" to "Chinese",
            "ro" to "Romanian", "nl" to "Dutch",
        )
    }
    var query by remember { mutableStateOf("") }
    val dark = MaterialTheme.colorScheme.surface.luminance() < 0.5f
    val liquid = AyxNaviSettings.liquidGlass.value
    val filtered = remember(query) {
        val q = query.trim().lowercase()
        if (q.isEmpty()) Lang.languages
        else Lang.languages.filter { (code, nativeName) ->
            nativeName.lowercase().contains(q) ||
                (englishNames[code]?.lowercase()?.contains(q) == true) ||
                code.lowercase().contains(q)
        }
    }

    // ---- Live Preview Card ----
    SettingsGroup(Lang.t("Preview")) {
        val previewShape = RoundedCornerShape(22.dp)
        Column(
            Modifier.fillMaxWidth()
                .padding(vertical = 8.dp)
                .clip(previewShape)
                .then(
                    if (liquid) Modifier.ayxGlass(previewShape, headerGate = false, cornerDp = 22.dp)
                    else Modifier
                        .background(if (dark) Color(0xFF101318) else MaterialTheme.colorScheme.surfaceContainerLowest)
                        .border(1.dp, MaterialTheme.colorScheme.onSurface.copy(alpha = 0.08f), previewShape)
                )
                .padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            // Mini Floating Header
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Box(
                    Modifier.size(28.dp).clip(CircleShape)
                        .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.16f)),
                    contentAlignment = Alignment.Center,
                ) {
                    AyxIcon(Icons.Filled.Language, null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(16.dp))
                }
                Box(
                    Modifier.weight(1f).height(30.dp).clip(RoundedCornerShape(15.dp))
                        .background(MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.72f))
                        .padding(horizontal = 12.dp),
                    contentAlignment = Alignment.CenterStart,
                ) {
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                        Text(APP_NAME, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
                        Text(
                            Lang.languages.firstOrNull { it.first == currentCode }?.second ?: "English",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.primary,
                            maxLines = 1,
                        )
                    }
                }
                Box(
                    Modifier.size(28.dp).clip(CircleShape)
                        .background(MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.72f)),
                    contentAlignment = Alignment.Center,
                ) {
                    if (AyxUiPrefs.loadingShapesEnabled.value) {
                        AyxLoadingIndicator(size = 16.dp, color = MaterialTheme.colorScheme.primary)
                    } else {
                        AyxIcon(Icons.Filled.Search, null, tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(15.dp))
                    }
                }
            }
            // Mini Sample Chat Preview
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.45f),
            ) {
                Column(Modifier.fillMaxWidth().padding(10.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Box(
                            Modifier.size(28.dp).clip(CircleShape).background(AYX_GREEN.copy(alpha = 0.22f)),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text("A", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold, color = AYX_GREEN)
                        }
                        Column(Modifier.weight(1f)) {
                            Text("AyX", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold)
                            Text(Lang.t("online"), style = MaterialTheme.typography.labelSmall, color = AYX_GREEN)
                        }
                        Text(Lang.t("typing…"), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
                    }
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf("General", "Appearance", "Notifications").forEach { itemKey ->
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = MaterialTheme.colorScheme.surface.copy(alpha = 0.72f),
                                modifier = Modifier.weight(1f),
                            ) {
                                Text(
                                    Lang.t(itemKey),
                                    style = MaterialTheme.typography.labelSmall,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    textAlign = TextAlign.Center,
                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 5.dp),
                                )
                            }
                        }
                    }
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Box(
                            Modifier.weight(1f).clip(RoundedCornerShape(16.dp))
                                .background(MaterialTheme.colorScheme.surface.copy(alpha = 0.75f))
                                .padding(horizontal = 12.dp, vertical = 7.dp),
                        ) {
                            Text(Lang.t("message"), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        Box(
                            Modifier.size(28.dp).clip(CircleShape).background(MaterialTheme.colorScheme.primary),
                            contentAlignment = Alignment.Center,
                        ) {
                            AyxIcon(Icons.AutoMirrored.Filled.Send, null, tint = Color.White, modifier = Modifier.size(14.dp))
                        }
                    }
                }
            }
            // Mini Bottom Navigation Preview
            Row(
                Modifier.fillMaxWidth()
                    .clip(RoundedCornerShape(16.dp))
                    .background(MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.65f))
                    .padding(vertical = 6.dp, horizontal = 8.dp),
                horizontalArrangement = Arrangement.SpaceEvenly,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                listOf("home", "status", "settings").forEachIndexed { i, navKey ->
                    Text(
                        Lang.t(navKey),
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = if (i == 2) FontWeight.Bold else FontWeight.Medium,
                        color = if (i == 2) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
    }

    // ---- Vertical Language List ----
    SettingsGroup(Lang.t("language")) {
        OutlinedTextField(
            value = query,
            onValueChange = { query = it },
            placeholder = { Text(Lang.t("Search")) },
            leadingIcon = { AyxIcon(Icons.Filled.Search, null, modifier = Modifier.size(18.dp)) },
            trailingIcon = {
                if (query.isNotEmpty()) {
                    IconButton(onClick = { query = "" }) {
                        AyxIcon(Icons.Filled.Close, null, modifier = Modifier.size(16.dp))
                    }
                }
            },
            singleLine = true,
            shape = uiShapeFor(18),
            colors = OutlinedTextFieldDefaults.colors(
                focusedBorderColor = Color.Transparent,
                unfocusedBorderColor = Color.Transparent,
                focusedContainerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                unfocusedContainerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f),
            ),
            modifier = Modifier.fillMaxWidth().padding(vertical = 6.dp),
        )
        filtered.forEachIndexed { idx, (code, nativeName) ->
            val selected = code == currentCode
            val eng = englishNames[code] ?: code.uppercase()
            val rowSrc = remember(code) { MutableInteractionSource() }
            if (idx > 0) UiDivider()
            Row(
                Modifier.fillMaxWidth()
                    .clip(uiShapeFor(14))
                    .ayxPress(rowSrc, 0.985f)
                    .background(
                        if (selected) MaterialTheme.colorScheme.primary.copy(alpha = 0.12f)
                        else Color.Transparent
                    )
                    .clickable(interactionSource = rowSrc, indication = androidx.compose.foundation.LocalIndication.current) {
                        Lang.set(code)
                    }
                    .padding(horizontal = 10.dp, vertical = 11.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Box(
                    Modifier.size(36.dp).clip(RoundedCornerShape(11.dp))
                        .background(
                            if (selected) MaterialTheme.colorScheme.primary.copy(alpha = 0.20f)
                            else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f)
                        ),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        code.uppercase(),
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold,
                        color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Column(Modifier.weight(1f)) {
                    Text(
                        nativeName,
                        style = MaterialTheme.typography.bodyLarge,
                        fontWeight = if (selected) FontWeight.Bold else FontWeight.SemiBold,
                        color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
                    )
                    if (eng != nativeName) {
                        Text(
                            eng,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
                if (selected) {
                    AyxIcon(Icons.Filled.CheckCircle, "selected", tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(22.dp))
                } else {
                    AyxIcon(Icons.Filled.RadioButtonUnchecked, null, tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.35f), modifier = Modifier.size(22.dp))
                }
            }
        }
    }
}


@Composable
private fun StatusCard(status: GatewayClient.Status) {
    var liveStatus by remember { mutableStateOf(status) }
    LaunchedEffect(status) { liveStatus = status }
    LaunchedEffect(Unit) {
        // Pehla status caller se mila hua hai; turant dobara poll
        // Settings ke first frame se takrata tha.
        while (true) {
            delay(1500)
            runCatching { GatewayClient.status() }.getOrNull()?.let { liveStatus = it }
        }
    }
    // ONLINE sirf asal open socket par. Pehle 3.5s graceReconnect har
    // Settings entry par Connected/ONLINE dikha deta tha — banned/review
    // account (403 loop) par bhi (1 Jan 2027). Grace hata diya.
    val connected = liveStatus.registered && liveStatus.connection == "open" && !liveStatus.accountRestricted
    val restricted = liveStatus.accountRestricted && !connected
    // creds.json read+parse IO par, sirf jab engine unreachable ho;
    // pehle har recomposition (1.5s poll) par main thread file padhta tha.
    val statusCtx = LocalContext.current
    var locallyPaired by remember { mutableStateOf(false) }
    LaunchedEffect(liveStatus.reachable, liveStatus.registered) {
        locallyPaired = if (liveStatus.reachable || liveStatus.registered) false
            else withContext(Dispatchers.IO) {
                localPairedSession(statusCtx, AccountStore.active().authDir)
            }
    }
    // v298: honest status — "Reconnecting…" used to show for a dead session
    // (needRelogin) and while a QR was waiting, which is how the app got
    // stuck on it. The title now says what is actually true.
    val title = when {
        connected -> "Connected"
        restricted -> "Account in review"
        liveStatus.needRelogin -> "Session expired"
        liveStatus.hasQr -> "Scan QR to link"
        liveStatus.registered -> "Reconnecting…"
        !liveStatus.reachable && locallyPaired -> "Linked · engine starting…"
        else -> "Not linked"
    }
    // Save queued while the gateway boots (extraction after an update):
    // patchSettings waits/retries, so say so instead of looking dead.
    val saveWaiting = GatewayClient.saveWaiting.collectAsState().value
    val is403Repeat = !connected && liveStatus.registered && (restricted || liveStatus.consecutive403 >= 3 || liveStatus.lastError?.contains("403") == true)
    val subtitle = when {
        saveWaiting && !liveStatus.reachable -> "Engine starting… · save queued"
        liveStatus.needRelogin -> "Scan the QR again to link"
        liveStatus.hasQr -> "Engine up · waiting for QR scan"
        restricted -> "WhatsApp restricted this account (403) · check the WhatsApp app"
        is403Repeat -> "Connection Failure (403) · tap Reconnect or Relink"
        else -> "Engine " + (if (liveStatus.reachable) "up" else "down") + " · " + liveStatus.connection + " · linked " + (if (liveStatus.registered) "yes" else "no")
    }
    val dot = when { connected -> OK_GREEN; restricted -> ERR_RED; liveStatus.needRelogin -> ERR_RED; liveStatus.hasQr -> WARN_AMBER; liveStatus.connection == "connecting" -> WARN_AMBER; else -> ERR_RED }
    val badgeText = when {
        connected -> "ONLINE"
        restricted -> "RESTRICTED"
        liveStatus.needRelogin -> "EXPIRED"
        liveStatus.hasQr -> "QR READY"
        liveStatus.registered -> "SYNCING"
        else -> "OFFLINE"
    }
    val statusIcon = when {
        connected -> Icons.Filled.CheckCircle
        restricted -> Icons.Filled.CloudOff
        liveStatus.hasQr -> Icons.Filled.QrCode2
        liveStatus.needRelogin -> Icons.Filled.CloudOff
        liveStatus.registered -> Icons.Filled.Sync
        else -> Icons.Filled.CloudOff
    }
    val isDarkCard = MaterialTheme.colorScheme.surface.luminance() < 0.5f
    val cardBg = AyxCustomThemeStore.settingsUiColorOrNull() ?: if (isDarkCard) Color(0xFF141518) else MaterialTheme.colorScheme.surfaceContainer
    val cardText = AyxCustomThemeStore.settingsTextColorOrNull() ?: MaterialTheme.colorScheme.onSurface
    val badgeShape = remember { ayxBadgeShape(AyxBadgeShape.COOKIE_9) }
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    var reconnecting by remember { mutableStateOf(false) }
    var relinking by remember { mutableStateOf(false) }
    Surface(
        shape = RoundedCornerShape(28.dp),
        color = cardBg,
        border = BorderStroke(1.dp, dot.copy(alpha = if (connected) 0.20f else 0.34f)),
        tonalElevation = 0.dp,
        shadowElevation = 0.dp,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 14.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(
                Modifier.size(44.dp).background(dot.copy(alpha = 0.16f), badgeShape),
                contentAlignment = Alignment.Center,
            ) {
                AyxIcon(statusIcon, null, tint = dot, modifier = Modifier.size(22.dp))
            }
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(Lang.t(title), fontWeight = FontWeight.SemiBold, color = cardText, style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f, fill = false))
                    Box(
                        Modifier
                            .clip(CircleShape)
                            .background(dot.copy(alpha = 0.16f))
                            .border(0.6.dp, dot.copy(alpha = 0.42f), CircleShape)
                            .padding(horizontal = 8.dp, vertical = 2.dp),
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                            Box(Modifier.size(6.dp).clip(CircleShape).background(dot))
                            Text(badgeText, color = dot, fontSize = 9.5.sp, fontWeight = FontWeight.Bold, letterSpacing = 0.5.sp, maxLines = 1, softWrap = false)
                        }
                    }
                }
                Spacer(Modifier.height(2.dp))
                Text(
                    Lang.t(subtitle),
                    style = MaterialTheme.typography.bodySmall,
                    color = cardText.copy(alpha = 0.68f),
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            if (!connected && (liveStatus.needRelogin || is403Repeat) && liveStatus.reachable) {
                Spacer(Modifier.width(8.dp))
                Surface(
                    onClick = {
                        if (!relinking) {
                            relinking = true
                            scope.launch {
                                try {
                                    if (GatewayClient.logout()) {
                                        withContext(Dispatchers.IO) { WebsiteLoginImport.cleanupAfterLogout(ctx) }
                                        ChatCache.clear(ctx)
                                        SessionMigration.purgePublic(ctx)
                                    } else {
                                        AyxToast.show(ctx, Lang.t("Logout failed — gateway not responding, session not cleared"), android.widget.Toast.LENGTH_SHORT)
                                    }
                                } catch (_: Exception) {}
                                relinking = false
                            }
                        }
                    },
                    shape = CircleShape,
                    color = ERR_RED.copy(alpha = 0.16f),
                    border = BorderStroke(0.8.dp, ERR_RED.copy(alpha = 0.4f)),
                ) {
                    Text(
                        if (relinking) "..." else Lang.t("Relink"),
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = ERR_RED,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
                    )
                }
            }
            if (!connected && liveStatus.registered && liveStatus.reachable && !liveStatus.needRelogin && !liveStatus.hasQr) {
                Spacer(Modifier.width(8.dp))
                Button(
                    onClick = {
                        reconnecting = true
                        scope.launch {
                            try {
                                GatewayClient.reconnect()
                            } catch (_: Exception) {}
                            reconnecting = false
                        }
                    },
                    enabled = !reconnecting,
                    shape = CircleShape,
                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 7.dp),
                ) {
                    Text(if (reconnecting) "..." else Lang.t("Reconnect"), style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold)
                }
            }
        }
    }
}


@Composable
private fun PulseDot(color: Color) {
    val t = rememberInfiniteTransition(label = "dot")
    val a by t.animateFloat(0.4f, 1f, infiniteRepeatable(tween(950), repeatMode = RepeatMode.Reverse), label = "a")
    Box(Modifier.size(20.dp), contentAlignment = Alignment.Center) {
        Box(Modifier.size(20.dp).clip(CircleShape).background(color.copy(alpha = a * 0.22f)))
        Box(Modifier.size(10.dp).clip(CircleShape).background(color.copy(alpha = a)))
    }
}


@Composable
internal fun IconChip(icon: androidx.compose.ui.graphics.vector.ImageVector, tint: Color) {
    // Unified AyX M3E scalloped/polygon icon badge across all Settings pages (Image 4 style).
    AyxSettingsIconBadge(
        icon = icon,
        badgeShape = ayxShapeForKey(icon.name),
        tone = ayxToneForKey(icon.name),
        size = 44.dp,
    )
}


@Composable
private fun SettingsSubPage(topInset: Dp = 0.dp, content: @Composable ColumnScope.() -> Unit) {
    // title + the single back arrow are provided by the top app bar;
    // content scrolls under the glass header like Home, topInset keeps
    // the first item clear of the pill at rest.
    // Header clearance pakki: floating glass pill status bar ke neeche
    // 8dp + 44dp pill + 8dp = status+60dp tak jaati hai (Home jaisi hi).
    // topInset kabhi isse chhota aa jaye (insets consumed) to bhi pehla
    // card pill ke peeche overlap nahi hoga; scroll par content pill ke
    // neeche blur hoke guzrega, Home chat list jaisa hi.
    val headerClear = if (AyxUiPrefs.roundActiveFor("settings")) 10.dp else maxOf(topInset, WindowInsets.statusBars.asPaddingValues().calculateTopPadding() + 60.dp)
    // Scroll content flows UNDER the floating glass header so AyxHeader samples real blurred cards
    // identically to New chat / Home; Spacer keeps the first card clear of the pill at rest.
    Column(
        Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Spacer(Modifier.height(headerClear + 14.dp))
        content()
        Spacer(Modifier.height(20.dp))
    }
}


@Composable
internal fun SettingsGroup(title: String, content: @Composable ColumnScope.() -> Unit) {
    // Unified AyX M3E section card across all Settings sub-pages.
    val compact = LookFeelStore.compactMode.value
    val dark = MaterialTheme.colorScheme.surface.luminance() < 0.5f
    val cardBg = if (dark) Color(0xFF141518) else MaterialTheme.colorScheme.surfaceContainer
    Column(
        verticalArrangement = Arrangement.spacedBy(if (compact) 4.dp else 6.dp),
    ) {
        Text(
            Lang.t(title),
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.padding(start = 12.dp, top = 10.dp, bottom = 2.dp),
        )
        Surface(
            shape = RoundedCornerShape(24.dp),
            color = cardBg,
            tonalElevation = 0.dp,
            shadowElevation = 0.dp,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Column(Modifier.padding(vertical = if (compact) 2.dp else 4.dp, horizontal = 12.dp), content = content)
        }
    }
}


@OptIn(ExperimentalFoundationApi::class)
@Composable
internal fun SettingRow(icon: androidx.compose.ui.graphics.vector.ImageVector, tint: Color, title: String, desc: String?, checked: Boolean, onChange: (Boolean) -> Unit) {
    val rowSrc = remember { MutableInteractionSource() }
    // Settings-search jump highlight: scroll this exact row into view
    // and mark it ("ye raha"), then clear after a few seconds.
    val highlighted = SettingsSearchHighlight.key == title
    val bringIntoView = remember { BringIntoViewRequester() }
    LaunchedEffect(highlighted) {
        if (highlighted) {
            delay(180L)
            runCatching { bringIntoView.bringIntoView() }
            delay(3200L)
            if (SettingsSearchHighlight.key == title) SettingsSearchHighlight.key = null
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
            .clickable(interactionSource = rowSrc, indication = androidx.compose.foundation.LocalIndication.current) { onChange(!checked) }
            .padding(horizontal = 8.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        IconChip(icon, tint)
        Spacer(Modifier.width(14.dp))
        Column(Modifier.weight(1f)) {
            Text(Lang.t(title), style = MaterialTheme.typography.bodyLarge)
            if (desc != null) Text(Lang.t(desc), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Switch(checked = checked, onCheckedChange = onChange)
    }
}


// Dedicated Font & Emoji page (opened from General) — tap a font to apply it app-wide; upload custom fonts; pick an emoji style.
@Composable
private fun FontSettings(ctx: Context) {
    var current by remember { mutableStateOf(FontStore.appFont) }
    val scope = rememberCoroutineScope()
    val fontPicker = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        if (uri != null) {
            val name = FontStore.addCustomFont(ctx, uri)
            if (name != null) { FontStore.chooseFont(name); current = name; AyxToast.show(ctx, Lang.f("Font added: %s", name), Toast.LENGTH_SHORT) }
            else AyxToast.show(ctx, Lang.t("Couldn't load that font"), Toast.LENGTH_SHORT)
        }
    }
    SettingsGroup(Lang.t("Preview")) {
        Column(Modifier.fillMaxWidth().padding(vertical = 8.dp)) {
            Text(Lang.t("The quick brown fox 123 😀🎉❤️"), fontFamily = FontStore.family(ctx, current), style = MaterialTheme.typography.titleLarge)
            Spacer(Modifier.height(4.dp))
            Text(Lang.t("Tap any font below — it applies across the whole app instantly."), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
    SettingsGroup(Lang.t("App font")) {
        // v270: Space Grotesk (Orion's default font) — downloads once.
        if (SpaceGroteskFont.NAME !in FontStore.fonts) {
            val dlState = SpaceGroteskFont.state.value
            Row(Modifier.fillMaxWidth().clip(uiShapeFor(12)).clickable {
                if (dlState != "downloading") {
                    SpaceGroteskFont.ensure(ctx) { ok -> if (ok) { FontStore.chooseFont(SpaceGroteskFont.NAME); current = SpaceGroteskFont.NAME } }
                }
            }.padding(horizontal = 6.dp, vertical = 14.dp), verticalAlignment = Alignment.CenterVertically) {
                Text(SpaceGroteskFont.NAME, Modifier.weight(1f), style = MaterialTheme.typography.bodyLarge)
                Text(when (dlState) { "downloading" -> Lang.t("Downloading…"); "failed" -> Lang.t("Tap to retry"); else -> Lang.t("Tap to download") },
                    style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        FontStore.fonts.keys.forEach { name ->
            val fam = FontStore.family(ctx, name)
            Row(Modifier.fillMaxWidth().clip(uiShapeFor(12)).clickable { FontStore.chooseFont(name); current = name }.padding(horizontal = 6.dp, vertical = 14.dp), verticalAlignment = Alignment.CenterVertically) {
                Text(name, Modifier.weight(1f), fontFamily = fam, style = MaterialTheme.typography.bodyLarge)
                if (name == current) AyxIcon(Icons.Filled.CheckCircle, "selected", tint = AYX_GREEN)
            }
        }
        Spacer(Modifier.height(6.dp))
        OutlinedButton(onClick = { fontPicker.launch("*/*") }, modifier = Modifier.fillMaxWidth()) {
            AyxIcon(Icons.Filled.Add, null, modifier = Modifier.size(18.dp)); Spacer(Modifier.width(8.dp)); Text(Lang.t("Upload custom font (.ttf / .otf)"))
        }
    }
}


// Dedicated Emoji page — download an emoji style and apply it app-wide (instantly).
@Composable
private fun EmojiSettings(ctx: Context) {
    val scope = rememberCoroutineScope()
    SettingsGroup(Lang.t("Preview")) {
        Column(Modifier.fillMaxWidth().padding(vertical = 8.dp)) {
            Text("😀 😂 ❤️ 👍 🙏 🎉 🔥 ✨ 😎 🥳", style = MaterialTheme.typography.headlineSmall)
            Spacer(Modifier.height(4.dp))
            Text(Lang.t("Pick a style — it downloads once, then applies across the whole app."), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
    SettingsGroup(Lang.t("Emoji style")) {
        EmojiStylePicker(ctx, scope)
    }
}


@Composable
private fun EmojiStylePicker(ctx: Context, scope: CoroutineScope) {
    var selected by remember { mutableStateOf(EmojiStore.selected) }
    var downloading by remember { mutableStateOf<String?>(null) }
    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(2.dp)) {
        EmojiStyleRow(Lang.t("System default"), Lang.t("Your phone's built-in emoji"), selected == EmojiStore.SYSTEM, true, false) {
            EmojiStore.choose(EmojiStore.SYSTEM); selected = EmojiStore.SYSTEM
            AyxToast.show(ctx, Lang.t("System emoji restored"), Toast.LENGTH_SHORT)
        }
        EmojiStore.styles.forEach { st ->
            val have = EmojiStore.isDownloaded(ctx, st.key)
            EmojiStyleRow(st.name, if (have) Lang.t("Downloaded · tap to apply") else Lang.t("Tap to download & apply"), selected == st.name, have, downloading == st.name) {
                if (downloading != null) return@EmojiStyleRow
                if (have) {
                    EmojiStore.choose(st.name); selected = st.name
                    if (EmojiStore.activeFont(ctx) == null) AyxToast.show(ctx, Lang.t("Couldn't load this emoji font — re-download it"), Toast.LENGTH_LONG) else
                    AyxToast.show(ctx, Lang.f("%s emoji applied", st.name), Toast.LENGTH_SHORT)
                } else {
                    downloading = st.name
                    scope.launch {
                        val err = EmojiStore.download(ctx, st)
                        downloading = null
                        if (err == null) { EmojiStore.choose(st.name); selected = st.name; AyxToast.show(ctx, Lang.f("%s downloaded & applied", st.name), Toast.LENGTH_LONG) }
                        else AyxToast.show(ctx, Lang.f("Download failed: %s", err), Toast.LENGTH_LONG)
                    }
                }
            }
        }
        Text(Lang.t("Saved inside WhatsAyX · applies instantly."), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(top = 4.dp, start = 2.dp))
    }
}


@Composable
private fun EmojiStyleRow(name: String, sub: String, selectedNow: Boolean, downloaded: Boolean, loading: Boolean, onClick: () -> Unit) {
    Row(Modifier.fillMaxWidth().clip(uiShapeFor(12)).clickable(enabled = !loading) { onClick() }.padding(horizontal = 8.dp, vertical = 12.dp), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text(name, style = MaterialTheme.typography.bodyLarge)
            Text(Lang.t(sub), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        when {
            loading -> CircularProgressIndicator(Modifier.size(22.dp), color = AYX_GREEN, strokeWidth = 2.5.dp)
            selectedNow -> AyxIcon(Icons.Filled.CheckCircle, "selected", tint = AYX_GREEN)
            downloaded -> AyxIcon(Icons.Filled.CheckCircle, "downloaded", tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.35f))
            else -> AyxIcon(Icons.Filled.Download, "download", tint = IOS_BLUE)
        }
    }
}


/** Guide shown when Single tick mode is switched ON (English). */
@Composable
private fun SingleTickGuideDialog(onDismiss: () -> Unit) {
    val ctx = LocalContext.current
    Dialog(onDismissRequest = onDismiss) {
        Surface(
            shape = uiShapeFor(28),
            color = dialogBg(),
            tonalElevation = 0.dp,
            shadowElevation = 0.dp,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.onSurface.copy(alpha = 0.08f)),
            modifier = Modifier.fillMaxWidth(),
        ) {
            Column(Modifier.padding(horizontal = 22.dp, vertical = 20.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        Modifier.size(40.dp).clip(CircleShape)
                            .background(Color(0xFF4DD0C4).copy(alpha = 0.16f)),
                        contentAlignment = Alignment.Center,
                    ) { AyxIcon(Icons.Filled.Done, null, tint = Color(0xFF4DD0C4)) }
                    Spacer(Modifier.width(12.dp))
                    Text(
                        Lang.t("Single Tick Mode ON"),
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                    )
                }
                Spacer(Modifier.height(14.dp))
                Column(
                    Modifier.heightIn(max = 420.dp).verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Text(
                        Lang.t("Everyone will see only 1 tick — delivered/read will not show. You stay online as normal."),
                        style = MaterialTheme.typography.bodyMedium,
                    )
                    Text(
                        Lang.t("Step 1 — Force stop original WhatsApp:"),
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                    )
                    Text(
                        Lang.t("1. Open phone Settings\n") +
                            Lang.t("2. Tap Apps → See all apps\n") +
                            Lang.t("3. Tap WhatsApp (the original one)\n") +
                            Lang.t("4. Tap Force Stop → OK"),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Text(
                        Lang.t("Step 2 — If double ticks still show, add a proxy inside original WhatsApp:"),
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                    )
                    Text(
                        Lang.t("1. Open original WhatsApp\n") +
                            Lang.t("2. Tap Settings (bottom right / ⋮ menu)\n") +
                            Lang.t("3. Tap Storage and data\n") +
                            Lang.t("4. Tap Proxy\n") +
                            Lang.t("5. Turn ON \"Use proxy\"\n") +
                            Lang.t("6. In Proxy host, type the address below\n") +
                            Lang.t("7. Tap Save\n") +
                            Lang.t("8. Original WhatsApp will go offline — it can no longer send delivered/read ticks\n") +
                            Lang.t("9. Force stop original WhatsApp again (Step 1)\n") +
                            Lang.t("10. Open WhatsAyX and test — only 1 tick should show"),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Row(
                        Modifier.fillMaxWidth().clip(uiShapeFor(16))
                            .background(MaterialTheme.colorScheme.onSurface.copy(alpha = 0.06f))
                            .padding(horizontal = 14.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            "1.1.1.1",
                            style = MaterialTheme.typography.bodyLarge,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.weight(1f),
                        )
                        FilledTonalButton(onClick = {
                            val cm = ctx.getSystemService(Context.CLIPBOARD_SERVICE) as android.content.ClipboardManager
                            cm.setPrimaryClip(android.content.ClipData.newPlainText("proxy", "1.1.1.1"))
                            AyxToast.show(ctx, Lang.t("Proxy host copied"), Toast.LENGTH_SHORT)
                        }) { Text(Lang.t("Copy")) }
                    }
                    Text(
                        Lang.t("Note: This is inside original WhatsApp's own settings — not your phone settings. If you open original WhatsApp again without the proxy, double ticks can come back. Keep the proxy ON and original WhatsApp closed while you want single tick."),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Spacer(Modifier.height(18.dp))
                Row(
                    Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    FilledTonalButton(onClick = onDismiss) { Text(Lang.t("Got it")) }
                }
            }
        }
    }
}


/** Same-style info dialog for the Freeze / Always online / Single tick
 *  audience pickers (user order: "sabka dialog same style mein hoga").
 *  Exact "Keep Freeze Last Seen ON" dialog structure: icon circle,
 *  bold title, body lines, Got it button. */
@Composable
internal fun AudienceGuideDialog(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    color: Color,
    title: String,
    lines: List<String>,
    onDismiss: () -> Unit,
) {
    Dialog(onDismissRequest = onDismiss) {
        Surface(
            shape = uiShapeFor(28),
            color = dialogBg(),
            tonalElevation = 0.dp,
            shadowElevation = 0.dp,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.onSurface.copy(alpha = 0.08f)),
            modifier = Modifier.fillMaxWidth(),
        ) {
            Column(Modifier.padding(horizontal = 22.dp, vertical = 20.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    AyxSettingsIconBadge(icon = icon, badgeShape = ayxShapeForKey(icon.name), tone = ayxToneForKey(icon.name), size = 44.dp)
                    Spacer(Modifier.width(12.dp))
                    Text(Lang.t(title),
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                    )
                }
                Spacer(Modifier.height(14.dp))
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    lines.forEachIndexed { i, line ->
                        Text(
                            line,
                            style = MaterialTheme.typography.bodyMedium,
                            color = if (i == 0) MaterialTheme.colorScheme.onSurface
                            else MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
                Spacer(Modifier.height(18.dp))
                Row(
                    Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    FilledTonalButton(onClick = onDismiss) { Text(Lang.t("Got it")) }
                }
            }
        }
    }
}


/** Guide shown when Freeze last seen is switched ON (English). */
@Composable
internal fun FreezeLastSeenGuideDialog(onDismiss: () -> Unit) {
    AudienceGuideDialog(
        icon = Icons.Filled.CloudOff,
        color = Color(0xFFFF7EB6),
        title = Lang.t("Keep Freeze Last Seen ON"),
        lines = listOf(
            "Your last seen is now frozen \u2014 nobody can see when you were last online, and you never show as online.",
            "Keep this setting ON: your last seen stays frozen only while Freeze Last Seen is ON. If you turn it OFF, your real last seen will start showing again.",
            "Everyone else's online and last seen will still show to you as normal \u2014 only your own presence is hidden.",
        ),
        onDismiss = onDismiss,
    )
}



/** Per-contact audience picker — Image 3 style full-screen picker
 *  ("Hide status from…" jaisa): top bar back + title + selected count,
 *  search icon, Everyone / Only selected people options, "Recent chats"
 *  list DP avatar + name + number + right circle select, bottom-right
 *  check FAB = Done. Logic/settings keys same, sirf UI badla. */
// Keep picker content in the same edge-to-edge Activity window as Home.
// A dialog or a padded settings/composer slot can start below the system bar.
internal typealias PickerContent = @Composable () -> Unit

internal val LocalPickerLayer = androidx.compose.runtime.staticCompositionLocalOf<androidx.compose.runtime.MutableState<PickerContent?>> {
    error("Contact picker requires the activity host")
}
