package ayx.whatsapp

import ayx.whatsapp.core.AyxMotion
import ayx.whatsapp.ui.UiAnimationSettings
import ayx.whatsapp.ui.safeBlur
import androidx.compose.foundation.gestures.detectTapGestures
import android.content.Intent
import android.net.Uri
import android.widget.Toast
import java.io.File
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.activity.result.PickVisualMediaRequest
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.key
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.ui.unit.sp
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.togetherWith
import androidx.compose.animation.fadeIn
import androidx.compose.animation.core.tween
import androidx.compose.animation.core.Animatable
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.flow.first
import androidx.compose.ui.text.style.TextAlign
import androidx.media3.exoplayer.ExoPlayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.AttachFile
import androidx.compose.material.icons.filled.PhotoCamera
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.automirrored.filled.Reply
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material.icons.filled.Repeat
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.Videocam
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.Chat
import androidx.compose.material.icons.filled.VolumeOff
import androidx.compose.material.icons.filled.VolumeUp
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.focus.onFocusChanged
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
internal fun StatusUserPage(
    group: Pair<String, List<GatewayClient.StatusItem>>,
    initialStatusId: String?,
    selectedBySender: MutableMap<String, String>,
    isTargetUser: Boolean,
    isSettledUser: Boolean,
    isPagerScrolling: Boolean,
    held: Boolean,
    onHeldChange: (Boolean) -> Unit,
    modalBlocking: Boolean,
    likedState: MutableMap<String, Boolean>,
    dpCache: MutableMap<String, ImageBitmap?>,
    onNotify: (String) -> Unit,
    onDownload: (GatewayClient.StatusItem) -> Unit,
    onReply: (String, GatewayClient.StatusItem, String, (Boolean) -> Unit) -> Unit,
    onSeen: (GatewayClient.StatusItem) -> Unit,
    onForwardStatus: (String) -> Unit,
    onOpenChat: ((String) -> Unit)?,
    onRefreshStatuses: () -> Unit,
    onOpenAyxChat: () -> Unit,
    onOpenAyxUpdates: () -> Unit,
    onOpenViewers: (List<String>) -> Unit,
    onRequestDelete: (String) -> Unit,
    onOpenRepost: (RepostTarget) -> Unit,
    onBlocksSwipeChange: (Boolean) -> Unit,
    onSwitchUser: (Int) -> Unit,
    onClose: () -> Unit,
) {
    val sender = group.first
    val items = group.second
    if (items.isEmpty()) return
    fun itemIdOf(item: GatewayClient.StatusItem): String = item.id ?: item.ts.toString()
    val savedId = selectedBySender[sender]
    val ii = remember(items, savedId, initialStatusId) {
        val targetIdx = if (savedId != null) {
            items.indexOfFirst { itemIdOf(it) == savedId }.takeIf { it >= 0 }
        } else {
            items.indexOfFirst { initialStatusId != null && it.id == initialStatusId }.takeIf { it >= 0 }
                ?: items.indexOfFirst { it.id != null && !StatusData.isSeen(it.id) }.takeIf { it >= 0 }
        }
        targetIdx ?: 0
    }.coerceIn(0, items.lastIndex)
    val st = items[ii]
    val currentKey = sender to itemIdOf(st)

    LaunchedEffect(st.id, isSettledUser) {
        if (isSettledUser && !st.mine && !st.id.isNullOrBlank()) onSeen(st)
    }
    // Current status pin karo: list refresh (like/repost) par
    // first-unseen par jump karke next status auto nahi khulega
    // (user bug: like karte hi next status chala jata tha).
    LaunchedEffect(currentKey, isSettledUser) {
        if (isSettledUser) selectedBySender[sender] = itemIdOf(st)
    }
    fun navigateItem(forward: Boolean) {
        val nextIdx = if (forward) ii + 1 else ii - 1
        if (nextIdx in items.indices) {
            selectedBySender[sender] = itemIdOf(items[nextIdx])
        } else {
            onSwitchUser(if (forward) 1 else -1)
        }
    }

    var replyText by remember(currentKey) { mutableStateOf("") }
    var replyFocused by remember(currentKey) { mutableStateOf(false) }
    var replySending by remember(currentKey) { mutableStateOf(false) }
    var replyAccepted by remember(currentKey) { mutableStateOf(false) }
    var muted by remember(currentKey) { mutableStateOf(false) }
    val keyboard = LocalSoftwareKeyboardController.current
    val focusManager = LocalFocusManager.current
    val imeVisible = WindowInsets.ime.getBottom(LocalDensity.current) > 0
    var keyboardWasShown by remember(currentKey) { mutableStateOf(false) }
    fun dismissReply() { keyboard?.hide(); focusManager.clearFocus() }
    LaunchedEffect(imeVisible) {
        if (keyboardWasShown && !imeVisible) focusManager.clearFocus()
        keyboardWasShown = imeVisible
    }
    LaunchedEffect(replyAccepted) {
        if (replyAccepted) {
            replyText = ""
            dismissReply()
            replyAccepted = false
        }
    }

    var progress by remember(currentKey) { mutableStateOf(0f) }
    var videoReady by remember(st.mediaName, currentKey) { mutableStateOf(false) }
    var firstFrameReady by remember(st.mediaName, currentKey) { mutableStateOf(false) }
    var exoPlayer by remember(st.mediaName, currentKey) { mutableStateOf<androidx.media3.exoplayer.ExoPlayer?>(null) }
    val lifecycleOwner = LocalLifecycleOwner.current
    var foreground by remember { mutableStateOf(lifecycleOwner.lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED)) }
    DisposableEffect(lifecycleOwner) {
        val obs = LifecycleEventObserver { _, e ->
            when (e) {
                Lifecycle.Event.ON_RESUME -> foreground = true
                Lifecycle.Event.ON_PAUSE -> foreground = false
                else -> {}
            }
        }
        lifecycleOwner.lifecycle.addObserver(obs)
        onDispose { lifecycleOwner.lifecycle.removeObserver(obs) }
    }
    DisposableEffect(exoPlayer) {
        val pl = exoPlayer
        onDispose {
            // Synchronously detach surface & silence; ExoVideoPlayer handles deferred MediaCodec release.
            if (pl != null) {
                runCatching { pl.clearVideoSurface(); pl.volume = 0f; pl.playWhenReady = false; pl.pause() }
            }
        }
    }

    val myMine = items.first().mine
    val isAdminStatus = sender == AyxSync.AYX_ADMIN_SENDER
    val ctx = LocalContext.current

    val initialFullBmp = remember(st.mediaName, currentKey) { AyxStatusBitmapCache.getFull(st.mediaName) }
    val initialCoverBmp = remember(st.mediaName, st.thumb, currentKey) {
        AyxStatusBitmapCache.getCover(st.mediaName ?: st.id) ?: decodeThumb(st.thumb)
    }
    var bmp by remember(st.mediaName, currentKey) { mutableStateOf(initialFullBmp ?: initialCoverBmp) }
    var fullLoaded by remember(st.mediaName, currentKey) { mutableStateOf(initialFullBmp != null) }
    var imgLoading by remember(st.mediaName, currentKey) { mutableStateOf(st.mediaName != null && st.mediaType != "video" && initialFullBmp == null) }
    var reloadKey by remember(st.mediaName, currentKey) { mutableStateOf(0) }
    val viewerScope = rememberCoroutineScope()
    var videoError by remember(st.mediaName, currentKey, reloadKey) { mutableStateOf(false) }
    var captionExpanded by remember(currentKey) { mutableStateOf(false) }
    var captionOverflow by remember(currentKey) { mutableStateOf(false) }
    var adminMediaUri by remember(currentKey) { mutableStateOf<Uri?>(null) }
    var adminSending by remember { mutableStateOf(false) }
    val adminMediaPicker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri: Uri? ->
        if (uri != null) adminMediaUri = uri
    }
    val zoom = remember(currentKey) { ViewerZoom() }

    // Preload crisp full-resolution image OR 1080p video frame even while on beyondViewport neighbor page.
    LaunchedEffect(st.mediaName, currentKey, reloadKey) {
        val name = st.mediaName
        if (name != null && st.mediaType != "video") {
            AyxStatusBitmapCache.getFull(name)?.let {
                bmp = it; fullLoaded = true; imgLoading = false; return@LaunchedEffect
            }
            imgLoading = true
            var full: ImageBitmap? = StatusMediaCache.localBitmap(ctx, name)?.asImageBitmap()
            var tries = 0
            while (full == null && tries < 5) {
                val bytes = GatewayClient.mediaBytes(name)
                if (bytes != null && bytes.isNotEmpty()) {
                    if (!name.startsWith(AyxSync.AYX_MEDIA_PREFIX)) {
                        withContext(Dispatchers.IO) {
                            runCatching {
                                val tf = StatusMediaCache.fileFor(ctx, name)
                                val tmp = File(StatusMediaCache.dir(ctx), tf.name + ".tmp")
                                tmp.writeBytes(bytes)
                                tmp.renameTo(tf)
                            }
                        }
                    }
                    full = withContext(Dispatchers.Default) { MediaTools.decodeDisplayBitmap(bytes, 2048)?.asImageBitmap() }
                }
                if (full == null) delay(700)
                tries++
            }
            if (full != null) {
                AyxStatusBitmapCache.putFull(name, full)
                bmp = full
                fullLoaded = true
            }
            imgLoading = false
        } else { bmp = null; imgLoading = false }
    }

    LaunchedEffect(currentKey, ii, items.size, isTargetUser) {
        if (!isTargetUser) return@LaunchedEffect
        withContext(Dispatchers.IO) {
            listOfNotNull(items.getOrNull(ii + 1), items.getOrNull(ii - 1), items.getOrNull(ii + 2)).forEach { cand ->
                runCatching { preloadStatusMedia(ctx, cand) }
            }
        }
    }

    val editing = replyFocused || imeVisible || replySending || replyText.isNotBlank()
    val paused = !isSettledUser || isPagerScrolling || editing || !foreground || modalBlocking || held ||
        captionExpanded || adminMediaUri != null || adminSending
    val pausedNow by rememberUpdatedState(paused)

    SideEffect {
        onBlocksSwipeChange(editing || modalBlocking || captionExpanded || adminSending || adminMediaUri != null || zoom.blocksNav())
    }
    if (isTargetUser) {
        BackHandler(enabled = replyFocused || imeVisible || captionExpanded) {
            when {
                replyFocused || imeVisible -> dismissReply()
                captionExpanded -> captionExpanded = false
            }
        }
    }

    LaunchedEffect(currentKey, imgLoading && bmp == null, isSettledUser) {
        if (!isSettledUser || st.mediaType == "video" || st.mediaType == "audio" || (imgLoading && bmp == null)) return@LaunchedEffect
        var elapsed = (progress * 10_000L).toLong()
        while (elapsed < 10_000L) {
            delay(40L)
            if (pausedNow) continue
            elapsed += 40L
            progress = (elapsed / 10_000f).coerceAtMost(1f)
        }
        navigateItem(true)
    }
    LaunchedEffect(st.mediaName, currentKey, reloadKey, videoReady, isSettledUser) {
        if (isSettledUser && st.mediaType == "video" && st.mediaName != null && !videoReady) {
            delay(12_000L)
            if (!videoReady) videoError = true
        }
    }
    LaunchedEffect(exoPlayer, videoReady, currentKey) {
        val pl = exoPlayer ?: return@LaunchedEffect
        while (true) {
            val pos = runCatching { pl.currentPosition }.getOrDefault(0L)
            val d = runCatching { pl.duration }.getOrDefault(0L)
            if (pos > 150L && !firstFrameReady) firstFrameReady = true
            if (d > 0) progress = (pos.toFloat() / d).coerceIn(0f, 1f)
            delay(80)
        }
    }
    LaunchedEffect(paused, exoPlayer, videoReady) {
        val pl = exoPlayer ?: return@LaunchedEffect
        if (paused) pl.pause()
        else if (videoReady) pl.play()
    }
    LaunchedEffect(muted, exoPlayer) { exoPlayer?.let { runCatching { it.volume = if (muted) 0f else 1f } } }

    // Smooth subtle intra-user item motion blur only
    val itemBlurAnim = remember { Animatable(0f) }
    var prevItemKey by remember { mutableStateOf(currentKey) }
    LaunchedEffect(currentKey) {
        val switched = prevItemKey != currentKey
        prevItemKey = currentKey
        if (switched && isTargetUser && UiAnimationSettings.motionBlurEnabled.value && !LookFeelStore.disableAnimations.value) {
            itemBlurAnim.snapTo(3.2f)
            itemBlurAnim.animateTo(0f, tween(135, easing = AyxMotion.EaseOutStrong))
        } else if (itemBlurAnim.value != 0f) {
            itemBlurAnim.snapTo(0f)
        }
    }
    val itemMotionBlurDp = itemBlurAnim.value.dp
    val itemTextMotionBlurDp = (itemBlurAnim.value * 0.65f).dp
    val statusBackdrop = rememberStatusBackdropState()

    Surface(Modifier.fillMaxSize(), color = Color.Black) {
        Box(
            Modifier.fillMaxSize()
                .pointerInput(myMine, zoom, editing) {
                    if (editing) return@pointerInput
                    var dyAcc = 0f
                    detectVerticalDragGestures(onDragStart = { dyAcc = 0f }, onDragEnd = {
                        if (dyAcc < -80f && myMine && !zoom.zoomed) {
                            onOpenViewers(listOfNotNull(st.id).ifEmpty { items.filter { it.mine }.mapNotNull { it.id } })
                        } else if (dyAcc > 100f && !zoom.zoomed) {
                            onClose()
                        }
                        dyAcc = 0f
                    }) { _, dy -> dyAcc += dy }
                },
        ) {
            // v338: Liquid Glass ON par reply-box ke right wale button
            // media backdrop se glass bante hain, isliye recording tab
            // bhi chalegi jab caption blur nahi chahiye.
            Box(Modifier.fillMaxSize().ayxRecordMediaBackdrop(statusBackdrop, st.mediaType != "video" && st.text.isNotBlank())) {
                AnimatedContent(
                    targetState = currentKey to st,
                    contentKey = { it.first },
                    transitionSpec = {
                        // Incoming fades over full-opacity outgoing slot — zero black background dip or blink!
                        fadeIn(tween(115, easing = AyxMotion.EaseOutStrong)) togetherWith ExitTransition.None
                    },
                    label = "statusMediaXfade",
                ) { (slotKey, slotItem) ->
                    val isLiveSlot = slotKey == currentKey
                    val mediaMod = Modifier.fillMaxSize()
                        .then(if (isLiveSlot && itemMotionBlurDp > 0.4.dp) Modifier.safeBlur(itemMotionBlurDp) else Modifier)
                    Box(mediaMod) {
                        if (slotItem.mediaType == "audio" && slotItem.mediaName != null) {
                            val darkSt = MaterialTheme.colorScheme.surface.luminance() < 0.5f
                            val stSpec = bubbleSpec(slotItem.mine, darkSt)
                            val stGlass = GlassBubblesStore.isActiveFor(slotItem.mine)
                            val stShape = stSpec.third
                            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                                Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.padding(24.dp)) {
                                    AyxIcon(Icons.Filled.GraphicEq, null, tint = Color.White.copy(alpha = 0.85f), modifier = Modifier.size(48.dp))
                                    Spacer(Modifier.height(16.dp))
                                    Surface(
                                        color = if (stGlass) Color.Transparent else stSpec.first,
                                        shape = stShape,
                                        modifier = Modifier.widthIn(min = 240.dp, max = 300.dp).then(
                                            if (stGlass) Modifier.ayxGlassBubble(stShape, stSpec.first, slotItem.mine, darkSt, MaterialTheme.colorScheme.primary)
                                            else Modifier
                                        ),
                                    ) {
                                        Box(Modifier.padding(horizontal = 12.dp, vertical = 10.dp)) {
                                            if (isLiveSlot && isSettledUser) {
                                                AudioPlayer(StatusMediaCache.localUri(ctx, slotItem.mediaName) ?: GatewayClient.mediaUrl(slotItem.mediaName!!), if (stGlass) Color.White else stSpec.second, holdPause = paused, autoPlay = true)
                                            } else {
                                                Spacer(Modifier.height(36.dp))
                                            }
                                        }
                                    }
                                }
                            }
                        } else if (slotItem.mediaType == "video" && slotItem.mediaName != null) {
                            val vCover by produceState<ImageBitmap?>(
                                AyxStatusBitmapCache.getFull(slotItem.mediaName)
                                    ?: AyxStatusBitmapCache.getCover(slotItem.mediaName ?: slotItem.id)
                                    ?: decodeThumb(slotItem.thumb),
                                slotItem.mediaName, slotItem.thumb,
                            ) {
                                val mName = slotItem.mediaName
                                if (mName != null && AyxStatusBitmapCache.getFull(mName) == null) {
                                    preloadStatusMedia(ctx, slotItem)
                                }
                                val hq = AyxStatusBitmapCache.getFull(mName)
                                    ?: AyxStatusBitmapCache.getCover(mName ?: slotItem.id)
                                    ?: decodeThumb(slotItem.thumb)
                                if (hq != null) value = hq
                            }
                            if (isLiveSlot && isTargetUser) {
                                key(slotKey, slotItem.mediaName, reloadKey) {
                                    if (!videoError) {
                                        Box(Modifier.fillMaxSize().viewerGestures(zoom, doubleTap = false)) {
                                            ExoVideoPlayer(
                                                uri = Uri.parse(StatusMediaCache.localUri(ctx, slotItem.mediaName) ?: GatewayClient.mediaUrl(slotItem.mediaName!!)),
                                                headers = buildMap { GatewayAuth.token()?.let { put("X-Api-Token", it) } },
                                                modifier = Modifier.fillMaxSize(),
                                                autoPlay = false,
                                                looping = true,
                                                onPlayer = { exoPlayer = it },
                                                onReady = { videoReady = true; videoError = false },
                                                onFirstFrame = { firstFrameReady = true },
                                                onCompletion = {},
                                                onError = { videoError = true },
                                            )
                                        }
                                    }
                                    val showVideoSpin by produceState(false, slotKey, videoReady, isSettledUser) {
                                        value = false
                                        if (isSettledUser && !videoReady) { delay(320L); value = true }
                                    }
                                    // Keep 1080p frame covering the surface during swipe & until frame 0 renders -> zero blink!
                                    if (!videoError && (!firstFrameReady || isPagerScrolling)) {
                                        if (vCover != null) {
                                            Image(vCover!!, null, Modifier.fillMaxSize(), contentScale = ContentScale.Fit)
                                        }
                                        if (!videoReady && showVideoSpin) {
                                            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                                                CircularProgressIndicator(color = Color.White.copy(alpha = 0.72f), strokeWidth = 2.5.dp, modifier = Modifier.size(30.dp))
                                            }
                                        }
                                    }
                                }
                            } else if (vCover != null) {
                                Image(vCover!!, null, Modifier.fillMaxSize(), contentScale = ContentScale.Fit)
                            }
                        } else {
                            val slotBmp = if (isLiveSlot) bmp else (
                                AyxStatusBitmapCache.getFull(slotItem.mediaName)
                                    ?: AyxStatusBitmapCache.getCover(slotItem.mediaName ?: slotItem.id)
                                    ?: decodeThumb(slotItem.thumb)
                            )
                            if (slotBmp != null) {
                                Image(slotBmp, null, Modifier.fillMaxSize().then(if (isLiveSlot) Modifier.viewerGestures(zoom, doubleTap = false) else Modifier), contentScale = ContentScale.Fit)
                                if (isLiveSlot && !imgLoading && !fullLoaded && slotItem.mediaName != null && !slotItem.deleted && !held) {
                                    Box(Modifier.align(Alignment.Center).clip(CircleShape).background(Color.Black.copy(alpha = 0.55f))
                                        .clickable { reloadKey++ }.padding(horizontal = 18.dp, vertical = 12.dp), contentAlignment = Alignment.Center) {
                                        Row(verticalAlignment = Alignment.CenterVertically) {
                                            AyxIcon(Icons.Filled.Download, null, tint = Color.White); Spacer(Modifier.width(8.dp)); Text(Lang.t("Tap to load"), color = Color.White)
                                        }
                                    }
                                }
                            } else if (isLiveSlot && imgLoading) {
                                val showImgSpin by produceState(false, slotKey, imgLoading, isSettledUser) {
                                    value = false
                                    if (isSettledUser && imgLoading) { delay(220L); value = true }
                                }
                                if (showImgSpin) {
                                    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                                        CircularProgressIndicator(color = Color.White.copy(alpha = 0.78f), strokeWidth = 2.5.dp, modifier = Modifier.size(32.dp))
                                    }
                                }
                            } else if (isLiveSlot && slotItem.mediaName != null && slotItem.mediaType != "video") {
                                Box(Modifier.fillMaxSize().clickable { reloadKey++ }, contentAlignment = Alignment.Center) {
                                    if (!held) Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                        AyxIcon(Icons.Filled.Download, null, tint = Color.White, modifier = Modifier.size(44.dp))
                                        Spacer(Modifier.height(8.dp)); Text(Lang.t("Tap to download"), color = Color.White)
                                    }
                                }
                            } else {
                                val tbg = slotItem.bg?.let { runCatching { Color(android.graphics.Color.parseColor(it)) }.getOrNull() } ?: Color(0xFF128C7E)
                                Box(Modifier.fillMaxSize().background(tbg))
                            }
                        }
                    }
                }
            }
            fun zoneTap(right: Boolean) {
                if (replyFocused || imeVisible) dismissReply()
                else if (!editing && !isPagerScrolling && !zoom.blocksNav()) navigateItem(right)
            }
            val zoneTapLive by rememberUpdatedState { right: Boolean -> zoneTap(right) }
            Row(Modifier.fillMaxSize()) {
                Box(Modifier.weight(1f).fillMaxHeight().pointerInput(Unit) {
                    detectTapGestures(
                        onTap = { zoneTapLive(false) },
                        onLongPress = { onHeldChange(true) },
                        onPress = { tryAwaitRelease(); onHeldChange(false) },
                    )
                })
                Box(Modifier.weight(2f).fillMaxHeight().pointerInput(Unit) {
                    detectTapGestures(
                        onTap = { zoneTapLive(true) },
                        onLongPress = { onHeldChange(true) },
                        onPress = { tryAwaitRelease(); onHeldChange(false) },
                    )
                })
            }
            if (st.mediaType == null && st.mediaName == null) {
                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Column(
                        Modifier.fillMaxWidth().heightIn(max = 520.dp).verticalScroll(rememberScrollState()),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        StatusLinkText(
                            text = st.text.ifBlank { " " },
                            style = MaterialTheme.typography.headlineSmall,
                            color = Color.White,
                            fontWeight = FontWeight.SemiBold,
                            onNavTap = { f -> zoneTapLive(f >= 1f / 3f) },
                            onHoldChange = { onHeldChange(it) },
                            modifier = Modifier.padding(28.dp),
                        )
                    }
                }
            }
            if (st.mediaType == "video" && videoError && !held && isTargetUser) {
                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Surface(
                        shape = RoundedCornerShape(18.dp),
                        color = Color.Black.copy(alpha = 0.75f),
                        border = androidx.compose.foundation.BorderStroke(1.dp, Color.White.copy(alpha = 0.16f)),
                    ) {
                        Column(Modifier.padding(horizontal = 22.dp, vertical = 16.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Text(Lang.t("Video couldn't load"), color = Color.White, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium)
                            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                TextButton(onClick = { videoReady = false; firstFrameReady = false; videoError = false; reloadKey++ }) {
                                    Text(Lang.t("Retry"), color = Color(0xFF25D366), fontWeight = FontWeight.Bold)
                                }
                                TextButton(enabled = !editing, onClick = { navigateItem(true) }) {
                                    Text(Lang.t("Next"), color = Color.White.copy(alpha = 0.85f))
                                }
                            }
                        }
                    }
                }
            }
            val chromeGone = if (held) Modifier.alpha(0f).pointerInput("chromeBlock") {
                awaitPointerEventScope { while (true) { awaitPointerEvent().changes.forEach { it.consume() } } }
            } else Modifier
            // Status View header stays non-Liquid-Glass dark (user order: "All header pa add hoga only status view mein nhi hoga").
            Column(Modifier.fillMaxWidth().background(Color.Black).statusBarsPadding().displayCutoutPadding().padding(horizontal = 10.dp, vertical = 8.dp).then(chromeGone)) {
                val activeLoading = st.mediaType == "audio"
                val progStyle = ThemeStore.statusProgressStyle.value
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    SingleLineStatusProgress(
                        total = items.size,
                        currentIndex = ii,
                        currentFrac = progress,
                        loading = activeLoading,
                        style = progStyle,
                        modifier = Modifier.weight(1f).height(11.dp),
                    )
                    Surface(
                        shape = CircleShape,
                        color = Color.Black.copy(alpha = 0.42f),
                        border = BorderStroke(0.75.dp, Color.White.copy(alpha = 0.22f)),
                        modifier = Modifier.then(if (itemTextMotionBlurDp > 0.3.dp) Modifier.safeBlur(itemTextMotionBlurDp) else Modifier),
                    ) {
                        AnimatedContent(
                            targetState = "${ii + 1}/${items.size}",
                            transitionSpec = { fadeIn(tween(150)) togetherWith ExitTransition.None },
                            label = "statusCounterBlur",
                        ) { counterLabel ->
                            Text(
                                text = counterLabel,
                                color = Color.White,
                                fontSize = 10.sp,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1,
                                modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp),
                            )
                        }
                    }
                }
                Spacer(Modifier.height(8.dp))
                val viewerHeaderName = when {
                    items.first().mine -> "My Status"
                    isAdminStatus -> "AyX"
                    else -> ContactStore.nameFor(sender) ?: items.first().name.ifBlank { "Status" }
                }
                val timeLabel = statusTimeLabel(st.ts)
                val openViewerChat: () -> Unit = { if (isAdminStatus) onOpenAyxChat() else onOpenChat?.invoke(sender) }
                val chatTapEnabled = !myMine && (isAdminStatus || onOpenChat != null)
                var viewerMenu by remember { mutableStateOf(false) }
                val vctx = LocalContext.current
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    if (AyxHeaderSettings.floating.value) {
                        AyxDarkGlassCircle(onClick = onClose, size = 38.dp, statusState = null, allowLiquidGlass = false) {
                            AyxIcon(Icons.AutoMirrored.Filled.ArrowBack, "back", tint = Color.White, modifier = Modifier.size(19.dp))
                        }
                        Spacer(Modifier.width(8.dp))
                        Row(
                            Modifier
                                .weight(1f)
                                .height(42.dp)
                                .ayxDarkGlass(RoundedCornerShape(24.dp), statusState = null, allowLiquidGlass = false)
                                .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null, enabled = chatTapEnabled, onClick = openViewerChat)
                                .padding(horizontal = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Avatar(sender, sender.substringBefore("@"), dpCache, 32.dp)
                            Spacer(Modifier.width(8.dp))
                            Column(Modifier.weight(1f)) {
                                Text(viewerHeaderName, color = Color.White, fontWeight = FontWeight.Bold, fontSize = 14.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                AnimatedContent(
                                    targetState = timeLabel to st.deleted,
                                    transitionSpec = { fadeIn(tween(150)) togetherWith ExitTransition.None },
                                    label = "statusMetaBlurFloat",
                                    modifier = Modifier.then(if (itemTextMotionBlurDp > 0.3.dp) Modifier.safeBlur(itemTextMotionBlurDp) else Modifier),
                                ) { (tl, isDel) ->
                                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                        if (tl.isNotBlank()) Text(tl, color = Color.White.copy(alpha = 0.85f), style = MaterialTheme.typography.labelSmall, maxLines = 1)
                                        if (isDel) {
                                            Surface(
                                                shape = CircleShape,
                                                color = Color(0xFFE53935).copy(alpha = 0.24f),
                                                border = BorderStroke(0.75.dp, Color(0xFFFF6B6B).copy(alpha = 0.72f)),
                                            ) {
                                                Text(Lang.t("Deleted"), color = Color(0xFFFF8A80), style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.SemiBold, maxLines = 1, modifier = Modifier.padding(horizontal = 7.dp, vertical = 1.dp))
                                            }
                                        }
                                    }
                                }
                            }
                        }
                        Spacer(Modifier.width(8.dp))
                        if (st.mediaType == "video") {
                            AyxDarkGlassCircle(onClick = { muted = !muted }, size = 38.dp, statusState = null, allowLiquidGlass = false) {
                                AyxIcon(if (muted) Icons.Filled.VolumeOff else Icons.Filled.VolumeUp, "mute", tint = Color.White, modifier = Modifier.size(19.dp))
                            }
                            Spacer(Modifier.width(8.dp))
                        }
                    } else {
                        IconButton(onClick = onClose) { AyxIcon(Icons.AutoMirrored.Filled.ArrowBack, "back", tint = Color.White) }
                        Row(
                            Modifier.weight(1f).clickable(interactionSource = remember { MutableInteractionSource() }, indication = null, enabled = chatTapEnabled, onClick = openViewerChat),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Avatar(sender, sender.substringBefore("@"), dpCache, 32.dp)
                            Spacer(Modifier.width(10.dp))
                            Column(Modifier.weight(1f)) {
                                Text(viewerHeaderName, color = Color.White, fontWeight = FontWeight.Bold, fontSize = 14.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                AnimatedContent(
                                    targetState = timeLabel to st.deleted,
                                    transitionSpec = { fadeIn(tween(150)) togetherWith ExitTransition.None },
                                    label = "statusMetaBlurFlat",
                                    modifier = Modifier.then(if (itemTextMotionBlurDp > 0.3.dp) Modifier.safeBlur(itemTextMotionBlurDp) else Modifier),
                                ) { (tl, isDel) ->
                                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                        if (tl.isNotBlank()) Text(tl, color = Color.White.copy(alpha = 0.85f), style = MaterialTheme.typography.labelMedium, maxLines = 1)
                                        if (isDel) {
                                            Surface(
                                                shape = CircleShape,
                                                color = Color(0xFFE53935).copy(alpha = 0.24f),
                                                border = BorderStroke(0.75.dp, Color(0xFFFF6B6B).copy(alpha = 0.72f)),
                                            ) {
                                                Text(Lang.t("Deleted"), color = Color(0xFFFF8A80), style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.SemiBold, maxLines = 1, modifier = Modifier.padding(horizontal = 7.dp, vertical = 1.dp))
                                            }
                                        }
                                    }
                                }
                            }
                        }
                        if (st.mediaType == "video") IconButton(onClick = { muted = !muted }) { AyxIcon(if (muted) Icons.Filled.VolumeOff else Icons.Filled.VolumeUp, "mute", tint = Color.White) }
                    }
                    Box {
                        if (AyxHeaderSettings.floating.value) {
                            AyxDarkGlassCircle(onClick = { viewerMenu = true }, size = 38.dp, statusState = null, allowLiquidGlass = false) {
                                AyxIcon(Icons.Filled.MoreVert, "menu", tint = Color.White, modifier = Modifier.size(19.dp))
                            }
                        } else {
                            IconButton(onClick = { viewerMenu = true }) { AyxIcon(Icons.Filled.MoreVert, "menu", tint = Color.White) }
                        }
                        DropdownMenu(expanded = viewerMenu, onDismissRequest = { viewerMenu = false }, shape = RoundedCornerShape(22.dp), containerColor = MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.94f), tonalElevation = 0.dp, shadowElevation = 0.dp, border = BorderStroke(1.dp, MaterialTheme.colorScheme.onSurface.copy(alpha = 0.10f))) {
                            if (myMine) {
                                if (st.id != null && !st.deleted) DropdownMenuItem(text = { Text(Lang.t("Forward status to anyone")) }, onClick = { viewerMenu = false; onForwardStatus(st.id!!) })
                                if (st.mediaName != null) DropdownMenuItem(text = { Text(Lang.t("Save")) }, onClick = { viewerMenu = false; onDownload(st) })
                                if (st.id != null && !st.deleted) DropdownMenuItem(text = { Text(Lang.t("Delete")) }, onClick = { viewerMenu = false; onRequestDelete(st.id!!) })
                            } else {
                                if (st.mediaName != null) DropdownMenuItem(text = { Text(Lang.t("Download")) }, onClick = { viewerMenu = false; onDownload(st) })
                                if (isAdminStatus) {
                                    DropdownMenuItem(text = { Text(Lang.t("Chat with AyX")) }, onClick = { viewerMenu = false; onOpenAyxChat() })
                                    DropdownMenuItem(text = { Text(Lang.t("Announcements")) }, onClick = { viewerMenu = false; onOpenAyxUpdates() })
                                }
                                if (!isAdminStatus) DropdownMenuItem(
                                    text = { Text(if (StatusFlags.isMuted(sender)) Lang.t("Unmute status") else Lang.t("Mute status")) },
                                    onClick = {
                                        viewerMenu = false
                                        StatusFlags.toggleMuted(sender)
                                        AyxToast.show(vctx, if (StatusFlags.isMuted(sender)) Lang.t("Status muted") else Lang.t("Status unmuted"), Toast.LENGTH_SHORT)
                                    }
                                )
                            }
                        }
                    }
                }
            }
            Column(
                Modifier.align(Alignment.BottomCenter).fillMaxWidth()
                    .navigationBarsPadding().imePadding().padding(bottom = 16.dp).then(chromeGone),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                if (st.songTitle.isNotBlank()) {
                    MusicStickerChip(st.songTitle, st.songArtist, Modifier.padding(horizontal = 16.dp)) {
                        AyxToast.show(ctx, "♪ " + st.songTitle + if (st.songArtist.isNotBlank()) " — " + st.songArtist else "", Toast.LENGTH_SHORT)
                    }
                    Spacer(Modifier.height(10.dp))
                }
                if (st.text.isNotBlank() && st.mediaType != null) {
                    Box(
                        Modifier.fillMaxWidth()
                            .ayxCaptionGlassBlur(state = statusBackdrop, blurRadiusDp = 24.dp, tintAlpha = if (captionExpanded) 0.62f else 0.42f)
                            .padding(horizontal = 16.dp, vertical = 12.dp),
                    ) {
                        if (captionExpanded) {
                            Column(Modifier.fillMaxWidth()) {
                                Column(Modifier.fillMaxWidth().heightIn(max = 300.dp).verticalScroll(rememberScrollState())) {
                                    StatusLinkText(
                                        text = st.text,
                                        style = MaterialTheme.typography.bodyLarge.copy(fontSize = 17.sp),
                                        color = Color.White,
                                        textAlign = TextAlign.Start,
                                        maxLines = Int.MAX_VALUE,
                                        onNavTap = { f -> zoneTapLive(f >= 1f / 3f) },
                                        onHoldChange = { onHeldChange(it) },
                                        modifier = Modifier.fillMaxWidth(),
                                    )
                                }
                                Spacer(Modifier.height(6.dp))
                                Text(
                                    Lang.t("less"),
                                    color = Color(0xFF25D366),
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier.align(Alignment.End).clip(RoundedCornerShape(8.dp)).clickable { captionExpanded = false }.padding(horizontal = 8.dp, vertical = 2.dp),
                                )
                            }
                        } else {
                            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.Bottom) {
                                Box(Modifier.weight(1f), contentAlignment = Alignment.Center) {
                                    StatusLinkText(
                                        text = st.text,
                                        style = MaterialTheme.typography.bodyLarge.copy(fontSize = 17.sp),
                                        color = Color.White,
                                        maxLines = 5,
                                        onNavTap = { f -> zoneTapLive(f >= 1f / 3f) },
                                        onHoldChange = { onHeldChange(it) },
                                        onOverflowChange = { captionOverflow = it },
                                    )
                                }
                                if (captionOverflow) {
                                    Spacer(Modifier.width(8.dp))
                                    Text(
                                        Lang.t("more"),
                                        color = Color(0xFF25D366),
                                        style = MaterialTheme.typography.labelLarge,
                                        fontWeight = FontWeight.Bold,
                                        modifier = Modifier.clip(RoundedCornerShape(8.dp)).background(Color.White.copy(alpha = 0.14f)).clickable { captionExpanded = true }.padding(horizontal = 8.dp, vertical = 3.dp),
                                    )
                                }
                            }
                        }
                    }
                    Spacer(Modifier.height(14.dp))
                }
                if (myMine) {
                    Column(
                        Modifier.padding(horizontal = 12.dp).clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) {
                            onOpenViewers(listOfNotNull(st.id).ifEmpty { items.filter { it.mine }.mapNotNull { it.id } })
                        },
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        AyxIcon(Icons.Filled.KeyboardArrowUp, null, tint = Color.White)
                        Text(if (st.viewCount > 0) Lang.f("Viewed by %s", st.viewCount) else Lang.t("Viewed by"), color = Color.White, style = MaterialTheme.typography.labelMedium)
                    }
                } else if (!isAdminStatus) {
                    val isLiked = st.id?.let { likedState[it] } ?: st.likedByMe
                    Row(Modifier.fillMaxWidth().padding(horizontal = 10.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        if (TextAnimSettings.enabled.value) {
                            AnimatedOutlinedField(replyText, { if (!replySending && !adminSending) replyText = it }, placeholderText = Lang.t("Reply to status…"), singleLine = true, shape = uiShapeFor(26),
                                textColor = Color.White, hintColor = Color.White.copy(alpha = 0.6f), accentColor = Color.White,
                                borderColor = Color.White.copy(alpha = 0.25f),
                                focusedBorderColor = Color.White.copy(alpha = 0.4f),
                                containerColor = Color.Black.copy(alpha = 0.4f),
                                onFocusChanged = { replyFocused = it.isFocused },
                                modifier = Modifier.weight(1f))
                        } else {
                            OutlinedTextField(replyText, { if (!replySending && !adminSending) replyText = it }, placeholder = { Text(Lang.t("Reply to status…"), color = Color.White.copy(alpha = 0.6f)) }, singleLine = true, shape = uiShapeFor(26),
                                colors = OutlinedTextFieldDefaults.colors(
                                    focusedBorderColor = Color.White.copy(alpha = 0.4f),
                                    unfocusedBorderColor = Color.White.copy(alpha = 0.25f),
                                    focusedContainerColor = Color.Black.copy(alpha = 0.4f),
                                    unfocusedContainerColor = Color.Black.copy(alpha = 0.4f),
                                    focusedTextColor = Color.White, unfocusedTextColor = Color.White, cursorColor = Color.White),
                                modifier = Modifier.weight(1f)
                                    .onFocusChanged { replyFocused = it.isFocused })
                        }
                        val lockRepost: () -> Unit = {
                            val snapItem = st
                            if (!snapItem.deleted) {
                                val snapName = ContactStore.nameFor(sender) ?: items.first().name.ifBlank { sender.substringBefore("@") }
                                onOpenRepost(RepostTarget(sender, snapName, snapItem, false))
                            }
                        }
                        if (replyText.isNotBlank()) {
                            FilledIconButton(enabled = !replySending, onClick = {
                                replySending = true
                                onReply(sender, st, replyText.trim()) { accepted ->
                                    replySending = false
                                    replyAccepted = accepted
                                }
                            }) {
                                AyxIcon(Icons.AutoMirrored.Filled.Send, "send")
                            }
                        } else {
                            Surface(
                                modifier = Modifier.size(46.dp).clip(CircleShape)
                                    .clickable(onClick = lockRepost),
                                shape = CircleShape,
                                color = Color.Black.copy(alpha = 0.48f),
                                border = BorderStroke(1.dp, Color.White.copy(alpha = 0.22f)),
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    AyxIcon(Icons.Filled.Repeat, "Repost status", tint = Color.White, modifier = Modifier.size(21.dp))
                                }
                            }
                            Surface(
                                modifier = Modifier.size(46.dp).clip(CircleShape)
                                    .clickable {
                                    val sid = st.id ?: return@clickable
                                    // Like par yahi status ruke, next auto nahi.
                                    selectedBySender[sender] = itemIdOf(st)
                                    val nextLiked = !isLiked
                                    likedState[sid] = nextLiked
                                    StatusData.setLiked(sid, nextLiked, if (nextLiked) "💚" else "")
                                    viewerScope.launch {
                                        val (ok, err) = GatewayClient.reactStatus(sid, sender, if (nextLiked) "💚" else "")
                                        if (ok) {
                                            onNotify(if (nextLiked) "Liked status 💚" else "Like removed")
                                        } else {
                                            likedState[sid] = !nextLiked
                                            StatusData.setLiked(sid, !nextLiked, if (!nextLiked) "💚" else "")
                                            onNotify(err.ifBlank { "Couldn't send like" })
                                        }
                                    }
                                },
                                shape = CircleShape,
                                color = Color.Black.copy(alpha = 0.48f),
                                border = BorderStroke(
                                    1.dp,
                                    if (isLiked) Color(0xFF25D366).copy(alpha = 0.7f) else Color.White.copy(alpha = 0.22f),
                                ),
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    AyxIcon(
                                        if (isLiked) Icons.Filled.Favorite else Icons.Filled.FavoriteBorder,
                                        "Like status",
                                        tint = if (isLiked) Color(0xFF25D366) else Color.White,
                                        modifier = Modifier.size(21.dp),
                                    )
                                }
                            }
                        }
                    }
                } else {
                    if (adminMediaUri != null) {
                        val isVid = (ctx.contentResolver.getType(adminMediaUri!!) ?: "").startsWith("video/")
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = Color.Black.copy(alpha = 0.65f),
                            border = BorderStroke(1.dp, Color(0xFF25D366).copy(alpha = 0.5f)),
                        ) {
                            Row(Modifier.padding(horizontal = 12.dp, vertical = 6.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                AyxIcon(if (isVid) Icons.Filled.Videocam else Icons.Filled.Image, null, tint = Color(0xFF25D366), modifier = Modifier.size(16.dp))
                                Text(if (isVid) Lang.t("Video ready to send") else Lang.t("Image ready to send"), color = Color.White, style = MaterialTheme.typography.labelMedium)
                                AyxIcon(Icons.Filled.Close, "Remove", tint = Color.White.copy(alpha = 0.75f), modifier = Modifier.size(16.dp).clickable { adminMediaUri = null })
                            }
                        }
                    }
                    if (st.buttons.isNotEmpty()) {
                        Row(
                            Modifier.fillMaxWidth().padding(horizontal = 4.dp),
                            horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            st.buttons.forEach { btn ->
                                Button(
                                    onClick = {
                                        if (btn.type == "url") {
                                            runCatching {
                                                ctx.startActivity(
                                                    android.content.Intent(android.content.Intent.ACTION_VIEW, android.net.Uri.parse(btn.value))
                                                        .addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK)
                                                )
                                            }
                                        } else {
                                            AyxSync.pendingChatDraft.value = btn.value
                                            onOpenAyxChat()
                                        }
                                    },
                                    shape = RoundedCornerShape(50),
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = MaterialTheme.colorScheme.primary,
                                        contentColor = MaterialTheme.colorScheme.onPrimary,
                                    ),
                                    contentPadding = PaddingValues(horizontal = 22.dp, vertical = 10.dp),
                                ) {
                                    Text(btn.label, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold, maxLines = 1)
                                }
                            }
                        }
                        Spacer(Modifier.height(10.dp))
                    }
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Surface(
                            modifier = Modifier.size(46.dp).clip(CircleShape).clickable(enabled = !adminSending) {
                                adminMediaPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageAndVideo))
                            },
                            shape = CircleShape,
                            color = Color.Black.copy(alpha = 0.48f),
                            border = BorderStroke(1.dp, Color.White.copy(alpha = 0.22f)),
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                AyxIcon(Icons.Filled.AttachFile, "Attach photo or video", tint = Color.White, modifier = Modifier.size(21.dp))
                            }
                        }
                        if (TextAnimSettings.enabled.value) {
                            AnimatedOutlinedField(replyText, { if (!replySending && !adminSending) replyText = it }, placeholderText = Lang.t("Reply to AyX…"), singleLine = true, shape = uiShapeFor(26),
                                textColor = Color.White, hintColor = Color.White.copy(alpha = 0.6f), accentColor = Color.White,
                                borderColor = Color.White.copy(alpha = 0.25f), focusedBorderColor = Color.White.copy(alpha = 0.4f),
                                containerColor = Color.Black.copy(alpha = 0.4f),
                                onFocusChanged = { replyFocused = it.isFocused },
                                modifier = Modifier.weight(1f))
                        } else {
                            OutlinedTextField(replyText, { if (!replySending && !adminSending) replyText = it }, placeholder = { Text(Lang.t("Reply to AyX…"), color = Color.White.copy(alpha = 0.6f)) }, singleLine = true, shape = uiShapeFor(26),
                                colors = OutlinedTextFieldDefaults.colors(focusedBorderColor = Color.White.copy(alpha = 0.4f), unfocusedBorderColor = Color.White.copy(alpha = 0.25f),
                                    focusedContainerColor = Color.Black.copy(alpha = 0.4f), unfocusedContainerColor = Color.Black.copy(alpha = 0.4f),
                                    focusedTextColor = Color.White, unfocusedTextColor = Color.White, cursorColor = Color.White),
                                modifier = Modifier.weight(1f).onFocusChanged { replyFocused = it.isFocused })
                        }
                        if (replyText.isNotBlank() || adminMediaUri != null) {
                            FilledIconButton(
                                onClick = {
                                    if (adminSending) return@FilledIconButton
                                    val txt = replyText.trim()
                                    val uri = adminMediaUri
                                    adminSending = true
                                    viewerScope.launch {
                                        val res = withContext(Dispatchers.IO) {
                                            AyxSync.sendUserMessage(ctx, txt, kind = "feedback", mediaUri = uri, statusId = st.id, statusText = st.text)
                                        }
                                        adminSending = false
                                        if (res.first) {
                                            replyAccepted = true
                                            adminMediaUri = null
                                            AyxToast.show(ctx, Lang.t("✅ Reply sent · Tap AyX to open chat"), Toast.LENGTH_SHORT)
                                        } else {
                                            AyxToast.show(ctx, res.second, Toast.LENGTH_SHORT)
                                        }
                                    }
                                },
                                enabled = !adminSending,
                            ) {
                                if (adminSending) CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp, color = Color.White)
                                else AyxIcon(Icons.AutoMirrored.Filled.Send, "send")
                            }
                        } else {
                            Surface(
                                modifier = Modifier.size(46.dp).clip(CircleShape).clickable {
                                    val snapItem = st
                                    if (!snapItem.deleted) onOpenRepost(RepostTarget(sender, "AyX", snapItem, true))
                                },
                                shape = CircleShape,
                                color = Color.Black.copy(alpha = 0.48f),
                                border = BorderStroke(1.dp, Color.White.copy(alpha = 0.22f)),
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    AyxIcon(Icons.Filled.Repeat, "Repost status", tint = Color.White, modifier = Modifier.size(21.dp))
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
internal fun ProfileScreen(
    myJid: String?,
    savedName: String,
    @Suppress("UNUSED_PARAMETER") savedNote: String,
    dpUploading: Boolean,
    dpVersion: Int,
    hasDp: Boolean?,
    dpCache: MutableMap<String, ImageBitmap?>,
    onPickPhoto: () -> Unit,
    onRemovePhoto: () -> Unit,
    onSaveName: (String) -> Unit,
    @Suppress("UNUSED_PARAMETER") onSaveNote: (String) -> Unit,
    topPadding: androidx.compose.ui.unit.Dp = 0.dp,
    bottomPadding: androidx.compose.ui.unit.Dp = 0.dp,
) {
    var showNameDlg by remember { mutableStateOf(false) }
    var showRemoveDpDlg by remember { mutableStateOf(false) }
    var name by remember { mutableStateOf(savedName) }
    LaunchedEffect(savedName) {
        if (name.isBlank() && savedName.isNotBlank()) name = savedName
    }
    val number = myJid?.substringBefore("@")?.let { if (it.isNotEmpty() && it.all(Char::isDigit)) "+$it" else it } ?: ""

    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(start = 20.dp, end = 20.dp, top = topPadding + 28.dp, bottom = bottomPadding + 20.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        Spacer(Modifier.height(16.dp))
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Box(contentAlignment = Alignment.BottomEnd) {
                Box(Modifier.size(126.dp).clip(CircleShape).clickable(enabled = !dpUploading) { onPickPhoto() }) {
                    key(myJid, dpVersion) {
                        if (myJid != null) Avatar(myJid, savedName.ifBlank { "Me" }, dpCache, 126.dp, retry = true)
                        else Box(Modifier.size(126.dp).clip(CircleShape).background(Color.Black), contentAlignment = Alignment.Center) {
                            Text("W", color = AYX_GREEN, fontWeight = FontWeight.ExtraBold, fontSize = 60.sp)
                        }
                    }
                    if (dpUploading) {
                        Box(
                            Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.45f)),
                            contentAlignment = Alignment.Center,
                        ) {
                            CircularProgressIndicator(color = AYX_GREEN, strokeWidth = 3.dp, modifier = Modifier.size(34.dp))
                        }
                    }
                }
                Box(
                    Modifier
                        .size(38.dp)
                        .clip(CircleShape)
                        .background(AYX_GREEN)
                        .border(3.dp, MaterialTheme.colorScheme.surface, CircleShape)
                        .clickable(enabled = !dpUploading) { onPickPhoto() },
                    contentAlignment = Alignment.Center,
                ) {
                    AyxIcon(Icons.Filled.PhotoCamera, "change photo", tint = Color.White, modifier = Modifier.size(19.dp))
                }
            }
        }
        Spacer(Modifier.height(10.dp))
        // DP hai hi nahi (removed / kabhi nahi) to Remove button nahi.
        if (hasDp == true) TextButton(onClick = { showRemoveDpDlg = true }, enabled = !dpUploading) {
            AyxIcon(Icons.Filled.Delete, null, tint = AYX_RED, modifier = Modifier.size(16.dp))
            Spacer(Modifier.width(6.dp))
            Text(Lang.t("Remove DP"), color = AYX_RED)
        }
        // Naam par tap = name change (header name wala order).
        TextButton(onClick = { name = savedName; showNameDlg = true }) {
            Text(
                savedName.ifBlank { Lang.t("Your name") },
                style = MaterialTheme.typography.titleMedium,
                textAlign = TextAlign.Center,
                modifier = Modifier.weight(1f, fill = false),
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            Spacer(Modifier.width(6.dp))
            AyxIcon(Icons.Filled.Edit, "Edit name", modifier = Modifier.size(16.dp))
        }
        if (number.isNotBlank()) {
            Surface(shape = uiShapeFor(20), color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.40f)) {
                Text(number, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp), color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }

    }

    if (showNameDlg) {
        Dialog(onDismissRequest = { showNameDlg = false }, properties = DialogProperties(usePlatformDefaultWidth = false)) {
            Surface(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp),
                shape = uiShapeFor(24),
                color = dialogBg(),
                border = androidx.compose.foundation.BorderStroke(1.dp, MaterialTheme.colorScheme.onSurface.copy(alpha = 0.10f)),
            ) {
                Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text(Lang.t("Your name"), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    OutlinedTextField(name, { name = it }, placeholder = { Text(Lang.t("Your name")) }, singleLine = true, shape = uiShapeFor(14), modifier = Modifier.fillMaxWidth(),
                        colors = OutlinedTextFieldDefaults.colors(focusedBorderColor = AYX_GREEN, unfocusedBorderColor = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.12f)))
                    Text(Lang.t("Shows on your WhatsApp profile."), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                        TextButton(onClick = { showNameDlg = false }) { Text(Lang.t("Cancel")) }
                        Button(onClick = { if (name.isNotBlank()) { showNameDlg = false; onSaveName(name.trim()) } }, enabled = name.trim().isNotBlank() && name.trim() != savedName.trim(), shape = uiShapeFor(20),
                            colors = ButtonDefaults.buttonColors(containerColor = AYX_GREEN, contentColor = Color.White)) { Text(Lang.t("Save"), fontWeight = FontWeight.Bold) }
                    }
                }
            }
        }
    }
    if (showRemoveDpDlg) {
        Dialog(onDismissRequest = { showRemoveDpDlg = false }, properties = DialogProperties(usePlatformDefaultWidth = false)) {
            Surface(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp),
                shape = uiShapeFor(24),
                color = dialogBg(),
                border = androidx.compose.foundation.BorderStroke(1.dp, MaterialTheme.colorScheme.onSurface.copy(alpha = 0.10f)),
            ) {
                Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text(Lang.t("Remove DP?"), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    Text(Lang.t("Your profile photo will be removed from WhatsApp."), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                        TextButton(onClick = { showRemoveDpDlg = false }) { Text(Lang.t("Cancel")) }
                        Button(onClick = { showRemoveDpDlg = false; onRemovePhoto() }, shape = uiShapeFor(20),
                            colors = ButtonDefaults.buttonColors(containerColor = AYX_RED, contentColor = Color.White)) { Text(Lang.t("Remove"), fontWeight = FontWeight.Bold) }
                    }
                }
            }
        }
    }
}
