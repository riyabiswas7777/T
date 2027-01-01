package ayx.whatsapp

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.Settings
import java.io.File
import androidx.activity.result.PickVisualMediaRequest
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.graphics.ImageBitmap
import kotlinx.coroutines.CoroutineScope

internal class GatewayAppState(
    initMyJid: String?,
    initProfileName: String,
    initProfileAbout: String,
    initBlockedJids: Set<String>,
) {
    var status by mutableStateOf(GatewayClient.Status())
    var localPaired by mutableStateOf(ayxLocalPairedSeed) 
    var qr by mutableStateOf<ImageBitmap?>(null) 
    var gatewayDownLong by mutableStateOf(false) 
    var lastQrHash by mutableStateOf(0) 
    var settings by mutableStateOf(GatewayClient.Settings()) 
    var messages by mutableStateOf(ayxCachedMessages.value) 
    var chats by mutableStateOf(ayxCachedChats.value) 
    var settingsLoaded by mutableStateOf(false) 
    var screen by mutableStateOf("chats") 
    var webPairOpen by mutableStateOf(false) 
    var openChat by mutableStateOf<String?>(null) 
    var clearedUnread by mutableStateOf<Map<String, Long>>(emptyMap()) 
    var settingsPage by mutableStateOf("home") 
    var wallpaperVersion by mutableStateOf(0) 
    var showSetName by mutableStateOf(false) 
    var forwardMsg by mutableStateOf<GatewayClient.Msg?>(null) 
    var forwardStatusId by mutableStateOf<String?>(null) 
    var mediaViewer by mutableStateOf<Pair<List<GatewayClient.Msg>, Int>?>(null) 
    var dpView by mutableStateOf<String?>(null) 
    var infoChat by mutableStateOf<String?>(null) 
    var infoTitle by mutableStateOf("") 
    var toast by mutableStateOf<String?>(null) 
    val optimistic = mutableStateListOf<OptMsg>() 
    val uploading = mutableStateListOf<UploadingMedia>() 
    val previewCache = mutableStateMapOf<String, ImageBitmap?>() 
    var pendingMedia by mutableStateOf<Pair<Uri, String>?>(null) 
    var sendViewOnce by mutableStateOf(false) 
    var pendingBatch by mutableStateOf<List<Pair<Uri, String>>>(emptyList()) 
    var chatsPage by mutableStateOf(0) 
    val homePagerPosition = mutableFloatStateOf(0f) 
    var preSettingsTab by mutableStateOf(0) 
    var lastStatusesFetchAt by mutableStateOf(0L) 
    var bootQuietDone by mutableStateOf(!ayxBootQuiet()) 
    var homePagerScrolling by mutableStateOf(false) 
    var chatTransitionUntil by mutableStateOf(0L) 
    var homeCaptureFrozen by mutableStateOf(false) 
    val homeChatListState = LazyListState() 
    val homeStatusListState = LazyListState() 
    val homeSettingsListState = LazyListState() 
    val chatTailMsgs = mutableStateMapOf<String, GatewayClient.Msg>() 
    var storyView by mutableStateOf<String?>(null) 
    var storyStatusId by mutableStateOf<String?>(null) 
    var profileDpUploading by mutableStateOf(false) 
    var profileDpVersion by mutableStateOf(0) 
    var profileHasDp by mutableStateOf<Boolean?>(null) 
    var pendingDpCropUri by mutableStateOf<Uri?>(null) 
    var showMyStatusSheet by mutableStateOf(false) 
    var lastSyncedWebsiteSig by mutableStateOf<String?>(null) 
    var pendingLockOpen by mutableStateOf<String?>(null) 
    var pendingStatusOpen by mutableStateOf<String?>(null) 
    var pendingStatus by mutableStateOf<Pair<Uri, String>?>(null) 
    var statusUploading by mutableStateOf(false) 
    var statusPickerOpen by mutableStateOf(false) 
    var chatMediaPickerOpen by mutableStateOf(false)
    var statusReturnToPicker by mutableStateOf(false) // editor back = picker grid wapas 
    var textStatusDlg by mutableStateOf(false) 
    var wallpaper by mutableStateOf<ImageBitmap?>(null) 
    var pendingCameraFor by mutableStateOf<String?>(null) 
    var chatCameraFile by mutableStateOf<File?>(null) 
    var chatCameraUri by mutableStateOf<Uri?>(null) 
    var statusCameraFile by mutableStateOf<File?>(null) 
    var statusCameraUri by mutableStateOf<Uri?>(null) 
    var deviceContacts by mutableStateOf<List<DeviceContact>>(emptyList()) 
    var contactsLoading by mutableStateOf(false) 
    var contactsRefining by mutableStateOf(false) 
    var statuses by mutableStateOf(ayxCachedStatuses.value) 
    var chatWp by mutableStateOf<ImageBitmap?>(null) 
    var lastNotifTs by mutableStateOf(System.currentTimeMillis()) 
    var showNewChat by mutableStateOf(false) 
    var searchMode by mutableStateOf(false) 
    var searchQuery by mutableStateOf("") 
    var settingsSearchMode by mutableStateOf(false) 
    var settingsSearchJump by mutableStateOf(false) 
    var settingsSearchQuery by mutableStateOf("") 
    var newChatSearchMode by mutableStateOf(false) 
    var newChatSearchQuery by mutableStateOf("") 
    var chatPresence by mutableStateOf<GatewayClient.Presence?>(null) 
    val listPresence = mutableStateMapOf<String, GatewayClient.Presence>() 
    val toastTypingAt = HashMap<String, Long>() 
    val toastOnlineAt = HashMap<String, Long>() 
    val toastTypingState = HashMap<String, Boolean>() 
    val toastOnlineState = HashMap<String, Boolean>() 
    val toastSeenStatusIds = HashSet<String>() 
    val toastSeenDeletedIds = HashSet<String>() 
    var toastStatusSeeded by mutableStateOf(false) 
    var toastMsgSeeded by mutableStateOf(false) 
    var requestedStartupPermissions by mutableStateOf(false) 
    val chatSwipeBack = mutableFloatStateOf(0f) 
    val statusSwipeBack = mutableFloatStateOf(0f) 
    var chatExitedBySwipe by mutableStateOf(false) 
    var statusExitedBySwipe by mutableStateOf(false) 
    var statusFabMenuOpen by mutableStateOf(false) 

    var myJid by mutableStateOf<String?>(initMyJid)
    var savedProfileName by mutableStateOf(initProfileName)
    var savedProfileAbout by mutableStateOf(initProfileAbout)
    var wasRegisteredInSession by mutableStateOf(status.registered)
    var blockedJids by mutableStateOf(initBlockedJids)

    lateinit var ctx: Context
    lateinit var scope: CoroutineScope
    lateinit var myJidPrefs: android.content.SharedPreferences
    lateinit var blkPrefs: android.content.SharedPreferences
    lateinit var dpCache: MutableMap<String, ImageBitmap?>
    lateinit var homeBackdrop: AyxChromeBackdropState
    lateinit var settingsSubBackdrop: AyxChromeBackdropState
    lateinit var newChatBackdrop: AyxChromeBackdropState
    lateinit var chatBackdrop: AyxChromeBackdropState
    lateinit var settingsPageState: androidx.compose.runtime.saveable.SaveableStateHolder
    lateinit var homeRows: List<ChatRow>
    lateinit var allStatuses: List<GatewayClient.StatusItem>
    lateinit var chatSelIds: androidx.compose.runtime.snapshots.SnapshotStateList<String>
    lateinit var chatSelModeState: MutableState<Boolean>
    lateinit var selActionsState: MutableState<SelActions?>
    lateinit var chatSearchOpenState: MutableState<Boolean>
    lateinit var navTabs: List<String>
    var statusPageIdx: Int = 0
    var settingsPageIdx: Int = 0
    var activeNaviStyle: String = "default"
    var settingsApproaching: Boolean = false
    var inSettingsTab: Boolean = false
    var homeTitle: String = ""
    var activeOverlayChat: String? = null
    var fabBackdrop: AyxChromeBackdropState? = null
    var isStatusFabPage: Boolean = false
    var activeScrollBusy: Boolean = false
    lateinit var scrollCompactState: State<Float>
    var ayxAnnVer: Int = 0
    var ayxMsgVer: Int = 0
    var ayxSnippet: String = ""
    var introVisible: Boolean = false
    var updateBlur: Boolean = false
    lateinit var introNowState: State<Boolean>
    var googlePickLimit: Int = 20
    var webLoginUrl: String = ""
    var websiteLoginAction: () -> Unit = {}
    var shareLoginLinkAction: () -> Unit = {}
    var copyLoginLinkAction: () -> Unit = {}

    lateinit var launchUnlock: (Intent) -> Unit
    lateinit var launchRevealUnlock: (Intent) -> Unit
    lateinit var launchStatusRevealUnlock: (Intent) -> Unit
    lateinit var launchStatusUnlock: (Intent) -> Unit
    lateinit var launchStatusPicker: (PickVisualMediaRequest) -> Unit
    lateinit var launchPicker: (String) -> Unit
    lateinit var launchPhotoPicker: (PickVisualMediaRequest) -> Unit
    lateinit var launchVideoPicker: (PickVisualMediaRequest) -> Unit
    lateinit var launchCustomStickerPicker: (String) -> Unit
    lateinit var launchTelegramStickerZipPicker: (Array<String>) -> Unit
    lateinit var launchChatCamera: (Uri) -> Unit
    lateinit var launchStatusCamera: (Uri) -> Unit
    lateinit var launchCameraPerm: (String) -> Unit
    lateinit var launchContactsPerm: (String) -> Unit
    lateinit var launchNotifPerm: (String) -> Unit
    lateinit var launchWallpaperPicker: (String) -> Unit
    lateinit var launchProfilePicPicker: (String) -> Unit
    lateinit var launchChatWallpaperPicker: (String) -> Unit

    var chatSelMode: Boolean
        get() = chatSelModeState.value
        set(v) { chatSelModeState.value = v }
    var selActions: SelActions?
        get() = selActionsState.value
        set(v) { selActionsState.value = v }
    var chatSearchOpen: Boolean
        get() = chatSearchOpenState.value
        set(v) { chatSearchOpenState.value = v }
    val isSessionActive: Boolean
        get() = isSessionActiveNow()

    fun isSessionActiveNow(): Boolean {
        val s = status
        val hasCache = ayxCachedChats.value.isNotEmpty() || ayxCachedMessages.value.isNotEmpty()
        return !s.needRelogin && (s.registered || (!s.hasQr && (localPaired || (!s.reachable && hasCache))))
    }

    fun exitChatSel() {
        chatSelMode = false
        chatSelIds.clear()
    }
}
