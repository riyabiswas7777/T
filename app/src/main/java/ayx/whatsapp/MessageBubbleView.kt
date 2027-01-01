package ayx.whatsapp

import ayx.whatsapp.ui.ayxDialogAlpha
import ayx.whatsapp.ui.safeBlur
import android.content.Context
import androidx.compose.ui.zIndex
import android.content.Intent
import android.net.Uri
import android.provider.Settings
import android.widget.Toast
import java.io.File
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.runtime.key
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.awaitHorizontalTouchSlopOrCancellation
import androidx.compose.foundation.gestures.horizontalDrag
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.core.tween
import androidx.compose.animation.core.Animatable
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.flow.first
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.foundation.layout.offset
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.IntOffset
import kotlin.math.roundToInt
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Block
import androidx.compose.material.icons.filled.Sync
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Crop
import androidx.compose.material.icons.filled.Animation
import androidx.compose.material.icons.filled.OpenInNew
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.EmojiEmotions
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Wallpaper
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Checklist
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.RadioButtonUnchecked
import androidx.compose.material.icons.automirrored.filled.Reply
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.Translate
import androidx.compose.material.icons.filled.Subtitles
import androidx.compose.material.icons.filled.Memory
import androidx.compose.material.icons.filled.Language
import androidx.compose.material.icons.filled.Chat
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale



/** M3 expressive download badge — media ke upar right side me. */
@Composable
internal fun AyxM3DownloadBadge(busy: Boolean, modifier: Modifier = Modifier, size: androidx.compose.ui.unit.Dp = 46.dp) {
    Box(
        modifier.size(size)
            .clip(ayxBadgeShape(AyxBadgeShape.COOKIE_9))
            .background(Color.White.copy(alpha = 0.92f)),
        contentAlignment = Alignment.Center,
    ) {
        if (busy) CircularProgressIndicator(Modifier.size(size * 0.48f), color = Color(0xFF121316), strokeWidth = 2.5.dp)
        else AyxIcon(Icons.Filled.Download, Lang.t("Tap to download"), tint = Color(0xFF121316), modifier = Modifier.size(size * 0.52f))
    }
}

@OptIn(ExperimentalFoundationApi::class, ExperimentalMaterial3Api::class)
@Composable
internal fun MessageBubble(m: GatewayClient.Msg, previewCache: MutableMap<String, ImageBitmap?>, dpCache: MutableMap<String, ImageBitmap?>, onMedia: (GatewayClient.Msg) -> Unit, onShare: (GatewayClient.Msg) -> Unit, onDownload: (GatewayClient.Msg) -> Unit, onReply: (GatewayClient.Msg) -> Unit, onAvatarClick: (String) -> Unit, selMode: Boolean = false, selected: Boolean = false, onToggleSelect: (GatewayClient.Msg) -> Unit = {}, onTranslate: (GatewayClient.Msg) -> Unit = {}, onLongClick: (GatewayClient.Msg) -> Unit, highlighted: Boolean = false, onQuoteTap: (GatewayClient.Msg) -> Unit = {}, onPhoneClick: ((String) -> Unit)? = null,
    /** v290 (Feature 2): status-reply preview — resolves a quoted id to a
     * status (null when the quote is a normal message), and opens a status
     * in the viewer when its preview is tapped. */
    statusForQuote: (String) -> GatewayClient.StatusItem? = { null },
    onOpenStatus: (GatewayClient.StatusItem) -> Unit = {},
    onButtonOptimistic: (String, String) -> Unit = { _, _ -> },
    glarePhase: () -> Float = { 0f }) {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    val dark = MaterialTheme.colorScheme.surface.luminance() < 0.5f
    val spec = bubbleSpec(m.fromMe, dark)
    val bubbleColor = spec.first
    val textColor = spec.second
    val shape = spec.third
    val isVideo = m.mediaType == "video"
    val hasMedia = m.mediaType != null

    val name = m.mediaName
    val thumbCached = remember(m.thumb) { AyxThumbCache.peek(m.thumb) }
    val thumbDecoded by produceState(thumbCached, m.thumb) {
        if (value == null && !m.thumb.isNullOrEmpty()) {
            value = AyxThumbCache.decodeAsync(m.thumb)
        }
    }
    var fetchedPreview by remember(name) { mutableStateOf(name?.let { previewCache[it] }) }
    LaunchedEffect(name) {
        if (name != null && fetchedPreview == null) {
            val existing = previewCache[name]
            if (existing != null) {
                fetchedPreview = existing
            } else {
                // No artificial delay: thumb shows instantly, full
                // preview loads behind the fetch gate (max 3 at once).
                val loaded = loadPreview(ctx, m)
                if (loaded != null) {
                    putPreview(previewCache, name, loaded)
                    fetchedPreview = loaded
                }
            }
        }
    }
    val preview = fetchedPreview ?: thumbDecoded
    val isStickerMsg = m.mediaType == "sticker" && !m.deleted
    var stickerFile by remember(name, isStickerMsg) {
        mutableStateOf(
            if (isStickerMsg && name != null) StatusMediaCache.fileFor(ctx, name).takeIf { it.isFile && it.length() > 0L }
            else null
        )
    }
    // Raju order: sticker bhi auto download nahi — tap par download.
    var stickerBusy by remember(name) { mutableStateOf(false) }
    fun downloadSticker() {
        if (!isStickerMsg || name == null || stickerFile != null || stickerBusy) return
        stickerBusy = true
        scope.launch {
            val f = StatusMediaCache.fileFor(ctx, name)
            if (f.isFile && f.length() > 0L) {
                stickerFile = f
            } else {
                val bytes = withContext(Dispatchers.IO) { GatewayClient.mediaBytes(name) }
                if (bytes != null && bytes.isNotEmpty()) {
                    withContext(Dispatchers.IO) {
                        runCatching {
                            val tmp = File(StatusMediaCache.dir(ctx), f.name + ".tmp")
                            tmp.writeBytes(bytes)
                            tmp.renameTo(f)
                        }
                    }
                    stickerFile = f
                } else {
                    AyxToast.show(ctx, Lang.t("Download failed — tap to retry"), Toast.LENGTH_SHORT)
                }
            }
            stickerBusy = false
        }
    }
    var showStickerDialog by remember(m.id, m.ts) { mutableStateOf(false) }

    val msgSwipeScope = rememberCoroutineScope()
    val msgHaptic = LocalHapticFeedback.current
    val swipeAnim = remember(m.id) { Animatable(0f) }
    var replyArmed by remember(m.id) { mutableStateOf(false) }
    val swipeProgress = (-swipeAnim.value / 72f).coerceIn(0f, 1f)
    val badgePop by animateFloatAsState(
        targetValue = if (replyArmed) 1.14f else if (swipeProgress > 0.08f) (0.45f + swipeProgress * 0.55f) else 0f,
        animationSpec = spring(dampingRatio = 0.58f, stiffness = 520f),
        label = "replyBadgePop",
    )
    val isDeletedVisual = m.deleted || remember(m.chat, m.id, m.deleted) { DeletedMsgs.isAntiDeleted(ctx, m.chat, m.id) }
    Box(Modifier.fillMaxWidth()) {
        // Crisp circular vector reply arrow on the RIGHT edge beside the pulled bubble (never dotted, never tucked under bubble).
        if (swipeAnim.value < -3f) {
            Surface(
                shape = CircleShape,
                color = if (replyArmed) MaterialTheme.colorScheme.primary else Color.White,
                shadowElevation = 3.dp,
                border = BorderStroke(0.5.dp, Color.Black.copy(alpha = 0.08f)),
                modifier = Modifier
                    .align(Alignment.CenterEnd)
                    .zIndex(2f)
                    .padding(end = 8.dp)
                    .size(32.dp)
                    .graphicsLayer {
                        scaleX = badgePop
                        scaleY = badgePop
                        alpha = (swipeProgress * 1.4f).coerceIn(0f, 1f)
                        translationX = (1f - swipeProgress) * 18.dp.toPx()
                    },
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.Reply,
                        contentDescription = "reply",
                        tint = if (replyArmed) MaterialTheme.colorScheme.onPrimary else Color(0xFF141518),
                        modifier = Modifier.size(18.dp),
                    )
                }
            }
        }
    Row(Modifier.fillMaxWidth()
        .background(when {
            highlighted -> AYX_GREEN.copy(alpha = 0.30f)
            selMode && selected -> AYX_GREEN.copy(alpha = 0.14f)
            else -> Color.Transparent
        })
        .then(if (selMode) Modifier.clickable { onToggleSelect(m) } else Modifier)
        .padding(vertical = 1.dp)
        .pointerInput(m.id, selMode) {
            if (!selMode) awaitEachGesture {
                val down = awaitFirstDown(requireUnconsumed = false)
                var overSlop = 0f
                val drag = awaitHorizontalTouchSlopOrCancellation(down.id) { change, over ->
                    // LEFT swipe (< 0): claim for reply arrow on RIGHT edge. RIGHT swipe (> 0): leave for ChatDetail swipe-back!
                    if (over < 0f) {
                        overSlop = over
                        change.consume()
                    }
                }
                if (drag != null && overSlop < 0f) {
                    val startNext = (swipeAnim.value + overSlop).coerceIn(-152f, 0f)
                    if (startNext <= -62f && !replyArmed) {
                        replyArmed = true
                        runCatching { msgHaptic.performHapticFeedback(HapticFeedbackType.TextHandleMove) }
                    }
                    msgSwipeScope.launch { swipeAnim.snapTo(startNext) }
                    val finished = horizontalDrag(drag.id) { change ->
                        val amt = change.position.x - change.previousPosition.x
                        if (amt < 0f || swipeAnim.value < 0f) {
                            change.consume()
                            // Smooth rubber-band past -110px so the bubble clears the 32dp badge cleanly.
                            val damped = if (swipeAnim.value < -110f && amt < 0f) amt * 0.35f else amt
                            val next = (swipeAnim.value + damped).coerceIn(-152f, 0f)
                            if (next <= -62f && !replyArmed) {
                                replyArmed = true
                                runCatching { msgHaptic.performHapticFeedback(HapticFeedbackType.TextHandleMove) }
                            } else if (next > -62f) {
                                replyArmed = false
                            }
                            msgSwipeScope.launch { swipeAnim.snapTo(next) }
                        }
                    }
                    if (finished && swipeAnim.value <= -62f) onReply(m)
                    replyArmed = false
                    msgSwipeScope.launch { swipeAnim.animateTo(0f, spring(dampingRatio = 0.72f, stiffness = 460f)) }
                }
            }
        }
        .offset { IntOffset(swipeAnim.value.roundToInt(), 0) },
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = if (m.fromMe) Arrangement.End else Arrangement.Start) {
        if (selMode) {
            AyxIcon(if (selected) Icons.Filled.CheckCircle else Icons.Filled.RadioButtonUnchecked, null,
                tint = if (selected) AYX_GREEN else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f),
                modifier = Modifier.padding(start = 4.dp, end = 6.dp).size(22.dp))
        }
        if (!m.fromMe && m.chat.endsWith("@g.us") && !m.sender.isNullOrBlank()) {
            Box(Modifier.clip(CircleShape).clickable { onAvatarClick(m.sender!!) }) { Avatar(m.sender!!, m.name.ifBlank { "?" }, dpCache, 30.dp) }
            Spacer(Modifier.width(6.dp))
        }
        if (isStickerMsg) {
            // WhatsApp / WhatsApp Web native sticker UI: NO colored or glass bubble card,
            // transparent animated WebP + tiny floating time/tick pill, never opens image viewer.
            Column(
                modifier = Modifier
                    .widthIn(max = 260.dp)
                    .combinedClickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        onClick = { if (selMode) onToggleSelect(m) else if (stickerFile == null && name != null) downloadSticker() else showStickerDialog = true },
                        onLongClick = { if (!selMode) onLongClick(m) },
                    ),
                horizontalAlignment = if (m.fromMe) Alignment.End else Alignment.Start,
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                if (!m.fromMe && m.chat.endsWith("@g.us") && !m.name.isNullOrBlank()) {
                    Surface(color = bubbleColor.copy(alpha = 0.85f), shape = RoundedCornerShape(10.dp)) {
                        Text(
                            SetName.get(m.sender ?: "") ?: m.name,
                            style = MaterialTheme.typography.labelSmall,
                            color = IOS_BLUE,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
                        )
                    }
                }
                if (!m.quotedText.isNullOrBlank()) {
                    Surface(color = bubbleColor.copy(alpha = 0.88f), shape = RoundedCornerShape(12.dp)) {
                        Row(
                            Modifier.clickable(enabled = !selMode) { onQuoteTap(m) }.padding(horizontal = 8.dp, vertical = 5.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Box(Modifier.width(3.dp).height(24.dp).background(if (m.fromMe) Color.White.copy(alpha = 0.7f) else IOS_BLUE, uiShapeFor(2)))
                            Spacer(Modifier.width(6.dp))
                            Text(
                                m.quotedText!!,
                                style = MaterialTheme.typography.bodySmall,
                                color = if (m.fromMe) Color.White.copy(alpha = 0.85f) else MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                }
                Box(Modifier.size(164.dp), contentAlignment = Alignment.Center) {
                    if (stickerFile != null || preview != null) {
                        AnimatedStickerImage(
                            file = stickerFile,
                            fallbackBitmap = preview,
                            targetSizePx = 384,
                            modifier = Modifier.fillMaxSize().then(if (stickerFile == null) Modifier.safeBlur(10.dp) else Modifier),
                        )
                    } else {
                        Box(
                            Modifier.size(92.dp).clip(CircleShape).background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f)),
                            contentAlignment = Alignment.Center,
                        ) {
                            AyxIcon(Icons.Filled.EmojiEmotions, Lang.t("Sticker"), tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(40.dp))
                        }
                    }
                    if (stickerFile == null && name != null) {
                        AyxM3DownloadBadge(stickerBusy, Modifier.align(Alignment.TopEnd).padding(4.dp), size = 40.dp)
                    }
                }
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    if (!m.reaction.isNullOrBlank()) {
                        Surface(shape = CircleShape, color = Color.Black.copy(alpha = 0.45f)) {
                            Text(m.reaction ?: "", modifier = Modifier.padding(horizontal = 6.dp, vertical = 1.dp))
                        }
                    }
                    Surface(
                        color = Color.Black.copy(alpha = 0.42f),
                        shape = RoundedCornerShape(10.dp),
                    ) {
                        BubbleTimeTicks(
                            m.copy(fromMe = m.fromMe),
                            Color.White,
                            Modifier.padding(horizontal = 7.dp, vertical = 2.dp),
                        )
                    }
                }
            }
        } else {
        val useGlass = GlassBubblesStore.isActiveFor(m.fromMe)
        val isVisualMediaBubble = hasMedia && (m.mediaType == "image" || isVideo)
        val bubbleMod = Modifier
            .then(if (isVisualMediaBubble) Modifier.widthIn(min = 248.dp, max = 264.dp) else Modifier.widthIn(max = 290.dp))
            .then(
                if (useGlass) Modifier.ayxGlassBubble(shape, bubbleColor, m.fromMe, dark, MaterialTheme.colorScheme.primary, glarePhase)
                else Modifier
            )
            .combinedClickable(interactionSource = remember { MutableInteractionSource() }, indication = null, onClick = { if (selMode) onToggleSelect(m) }, onDoubleClick = { if (!selMode) onTranslate(m) }, onLongClick = { if (!selMode) onLongClick(m) })
        Column(horizontalAlignment = if (m.fromMe) Alignment.End else Alignment.Start) {
        Surface(color = if (useGlass) Color.Transparent else bubbleColor, shape = shape, modifier = bubbleMod) {
            Column(Modifier.padding(4.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                if (m.forwarded && !m.deleted && ChatStyle.showForwardTag.value) {
                    Row(Modifier.padding(start = 8.dp, end = 8.dp, top = 2.dp), verticalAlignment = Alignment.CenterVertically) {
                        AyxIcon(Icons.AutoMirrored.Filled.ArrowForward, null, modifier = Modifier.size(13.dp),
                            tint = if (m.fromMe) Color.White.copy(alpha = 0.7f) else textColor.copy(alpha = 0.55f))
                        Spacer(Modifier.width(4.dp))
                        Text(Lang.t("Forwarded"), style = MaterialTheme.typography.labelSmall, fontStyle = FontStyle.Italic,
                            color = if (m.fromMe) Color.White.copy(alpha = 0.7f) else textColor.copy(alpha = 0.55f))
                    }
                }
                if (!m.quotedText.isNullOrBlank()) {
                    // v290 (Feature 2): a reply to a STATUS shows that
                    // status's cover photo as a thumbnail on the side of
                    // the quote block; tapping it opens the status in the
                    // viewer. A normal quoted message keeps the old
                    // behaviour (tap jumps to the original message).
                    val quotedStatus = m.quotedId?.let { statusForQuote(it) }
                    Row(Modifier.clickable(enabled = !selMode) { if (quotedStatus != null) onOpenStatus(quotedStatus) else onQuoteTap(m) }.padding(horizontal = 6.dp, vertical = 2.dp), verticalAlignment = Alignment.CenterVertically) {
                        Box(Modifier.width(3.dp).height(30.dp).background(if (m.fromMe) Color.White.copy(alpha = 0.7f) else IOS_BLUE, uiShapeFor(2)))
                        Spacer(Modifier.width(6.dp))
                        if (quotedStatus != null) {
                            // v291 (FIX 3): the STATUS COVER PHOTO, never the
                            // sender's DP. Thumb (base64) when present;
                            // otherwise the real status media, loaded the
                            // same way the viewer loads it (local cache,
                            // then gateway with retries). If it truly cannot
                            // load, a neutral image icon — never the Avatar.
                            var stCover by remember(quotedStatus.id, quotedStatus.mediaName, quotedStatus.thumb) { mutableStateOf<ImageBitmap?>(null) }
                            LaunchedEffect(quotedStatus.id, quotedStatus.mediaName, quotedStatus.thumb) {
                                stCover = loadStatusCover(ctx, quotedStatus)
                            }
                            val cover = stCover
                            if (cover != null) {
                                Image(cover, "status", Modifier.size(40.dp).clip(uiShapeFor(8)), contentScale = ContentScale.Crop)
                            } else {
                                Box(Modifier.size(40.dp).clip(uiShapeFor(8)).background(MaterialTheme.colorScheme.surfaceVariant), contentAlignment = Alignment.Center) {
                                    AyxIcon(Icons.Filled.Image, null, tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f), modifier = Modifier.size(22.dp))
                                }
                            }
                            Spacer(Modifier.width(6.dp))
                        }
                        Text(m.quotedText!!, style = MaterialTheme.typography.bodySmall,
                            color = if (m.fromMe) Color.White.copy(alpha = 0.85f) else MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 2, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f, false))
                    }
                }
                if (!m.fromMe && m.chat.endsWith("@g.us") && !m.name.isNullOrBlank()) {
                    Text(SetName.get(m.sender ?: "") ?: m.name, style = MaterialTheme.typography.labelMedium, color = IOS_BLUE,
                        modifier = Modifier.padding(horizontal = 8.dp))
                }
                if (hasMedia && preview != null) {
                    var imgShown by remember(name) { mutableStateOf(false) }
                    var localReady by remember(name) {
                        mutableStateOf(name != null && StatusMediaCache.fileFor(ctx, name).let { it.isFile && it.length() > 0L })
                    }
                    var dlBusy by remember(name) { mutableStateOf(false) }
                    LaunchedEffect(name) { imgShown = true }
                    val imgAlpha by animateFloatAsState(if (imgShown) 1f else 0f, tween(150), label = "ayxMediaIn")
                    Box(
                        Modifier.fillMaxWidth().clip(uiShapeFor(14)).clickable {
                            if (localReady || name == null) {
                                onMedia(m)
                            } else if (!dlBusy) {
                                dlBusy = true
                                scope.launch {
                                    val bytes = withContext(Dispatchers.IO) { GatewayClient.mediaBytes(name) }
                                    if (bytes != null && bytes.isNotEmpty()) {
                                        val ok = withContext(Dispatchers.IO) {
                                            runCatching {
                                                val dst = StatusMediaCache.fileFor(ctx, name)
                                                dst.parentFile?.mkdirs()
                                                dst.writeBytes(bytes)
                                                true
                                            }.getOrDefault(false)
                                        }
                                        if (ok) {
                                            localReady = true
                                            val bmp = withContext(Dispatchers.IO) { loadPreview(ctx, m) }
                                            if (bmp != null) { putPreview(previewCache, name, bmp); fetchedPreview = bmp }
                                        }
                                    } else {
                                        AyxToast.show(ctx, Lang.t("Download failed — tap to retry"), Toast.LENGTH_SHORT)
                                    }
                                    dlBusy = false
                                }
                            }
                        },
                        contentAlignment = Alignment.Center,
                    ) {
                        Image(
                            preview,
                            "media",
                            Modifier
                                .fillMaxWidth()
                                .heightIn(min = 160.dp, max = 330.dp)
                                .graphicsLayer { alpha = imgAlpha }
                                .then(if (!localReady) Modifier.safeBlur(14.dp) else Modifier),
                            contentScale = ContentScale.Crop,
                        )
                        if (!localReady) {
                            // Blur preview (thumbnail) + upar right side
                            // M3 download icon; download sirf tap par.
                            Box(Modifier.matchParentSize().background(Color.Black.copy(alpha = 0.18f)))
                            AyxM3DownloadBadge(dlBusy, Modifier.align(Alignment.TopEnd).padding(8.dp))
                            Surface(
                                shape = RoundedCornerShape(99.dp),
                                color = Color.Black.copy(alpha = 0.55f),
                                modifier = Modifier.align(Alignment.BottomStart).padding(8.dp),
                            ) {
                                Text(
                                    if (dlBusy) Lang.t("Downloading…") else Lang.t(if (isVideo) "Tap to download video" else "Tap to download"),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = Color.White,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                                )
                            }
                        } else if (isVideo) {
                            Box(Modifier.size(52.dp).background(Color.Black.copy(alpha = 0.5f), CircleShape), contentAlignment = Alignment.Center) {
                                AyxIcon(Icons.Filled.PlayArrow, "play", tint = Color.White, modifier = Modifier.size(34.dp))
                            }
                        }
                        if (localReady) {
                            Box(
                                Modifier.align(Alignment.BottomEnd).padding(8.dp)
                                    .size(34.dp).clip(CircleShape)
                                    .background(Color.Black.copy(alpha = 0.56f))
                                    .clickable { onDownload(m) },
                                contentAlignment = Alignment.Center,
                            ) {
                                AyxIcon(Icons.Filled.Download, "save", tint = Color.White, modifier = Modifier.size(18.dp))
                            }
                        }
                    }
                } else if (hasMedia && (m.mediaType == "image" || isVideo)) {
                    var dlBusy by remember(name) { mutableStateOf(false) }
                    Box(
                        Modifier.fillMaxWidth().aspectRatio(4f / 3f).clip(uiShapeFor(14))
                            .background(MaterialTheme.colorScheme.surfaceVariant)
                            .clickable {
                                if (name == null) { onMedia(m); return@clickable }
                                if (dlBusy) return@clickable
                                val f = StatusMediaCache.fileFor(ctx, name)
                                if (f.isFile && f.length() > 0L) { onMedia(m); return@clickable }
                                dlBusy = true
                                scope.launch {
                                    val bytes = withContext(Dispatchers.IO) { GatewayClient.mediaBytes(name) }
                                    if (bytes != null && bytes.isNotEmpty()) {
                                        val ok = withContext(Dispatchers.IO) {
                                            runCatching {
                                                f.parentFile?.mkdirs()
                                                f.writeBytes(bytes)
                                                true
                                            }.getOrDefault(false)
                                        }
                                        if (ok) {
                                            val bmp = withContext(Dispatchers.IO) { loadPreview(ctx, m) }
                                            if (bmp != null) { putPreview(previewCache, name, bmp); fetchedPreview = bmp }
                                        }
                                    } else {
                                        AyxToast.show(ctx, Lang.t("Download failed — tap to retry"), Toast.LENGTH_SHORT)
                                    }
                                    dlBusy = false
                                }
                            },
                        contentAlignment = Alignment.Center,
                    ) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            AyxIcon(
                                if (isVideo) Icons.Filled.PlayArrow else Icons.Filled.Image, null,
                                tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.55f),
                                modifier = Modifier.size(40.dp),
                            )
                            Text(
                                if (dlBusy) Lang.t("Downloading…") else Lang.t(if (isVideo) "Tap to download video" else "Tap to download"),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.8f),
                            )
                        }
                        AyxM3DownloadBadge(dlBusy, Modifier.align(Alignment.TopEnd).padding(8.dp))
                    }
                }
                Column(Modifier.padding(horizontal = 8.dp, vertical = 4.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    if (m.mediaType == "document") {
                        // Asli document bubble: file naam (text me aata hai)
                        // + tap par download/open. Image/video-as-document
                        // parse par hi image/video ban jata hai, yaha nahi aata.
                        Row(
                            Modifier.clip(uiShapeFor(10)).clickable { onDownload(m) }.padding(horizontal = 6.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            AyxIcon(Icons.Filled.Description, null, tint = textColor, modifier = Modifier.size(28.dp))
                            Spacer(Modifier.width(8.dp))
                            Text(Lang.t("Document — tap to download"), color = textColor, style = MaterialTheme.typography.bodySmall)
                        }
                    }
                    if (m.mediaType == "audio") {
                        if (m.mediaName != null) {
                            AudioPlayer(GatewayClient.mediaUrl(m.mediaName!!), textColor)
                            // Voice note -> text (2026-12-23): text icon
                            // UNDER the voice note; tap = transcript below.
                            // User's own API key only (chat translate key).
                            var transcript by remember(m.id, m.mediaName) { mutableStateOf<String?>(null) }
                            var transcribing by remember(m.id, m.mediaName) { mutableStateOf(false) }
                            Row(
                                Modifier.clip(uiShapeFor(10))
                                    .clickable(enabled = !transcribing) {
                                        if (transcript != null) { transcript = null }
                                        else {
                                            transcribing = true
                                            scope.launch {
                                                when (val r = VoiceTranscript.transcribe(ctx, m.mediaName!!)) {
                                                    is VoiceTranscript.Result.Ok -> transcript = r.text
                                                    is VoiceTranscript.Result.NoKey -> AyxToast.show(ctx, Lang.t("Settings → UI → Voice → Voice to Text · No API Key me model download karo, API key nahi lagegi."), Toast.LENGTH_LONG)
                                                    is VoiceTranscript.Result.Failed -> AyxToast.show(ctx, Lang.t(r.message), Toast.LENGTH_LONG)
                                                }
                                                transcribing = false
                                            }
                                        }
                                    }
                                    .padding(horizontal = 6.dp, vertical = 4.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                if (transcribing) CircularProgressIndicator(Modifier.size(16.dp), color = textColor, strokeWidth = 2.dp)
                                else AyxIcon(Icons.Filled.Subtitles, Lang.t("Voice note text"), tint = textColor.copy(alpha = 0.85f), modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text(
                                    if (transcribing) Lang.t("Converting to text…")
                                    else if (transcript != null) Lang.t("Hide text")
                                    else Lang.t("Voice note text"),
                                    color = textColor.copy(alpha = 0.85f),
                                    style = MaterialTheme.typography.labelMedium,
                                )
                            }
                            transcript?.let { t ->
                                Box(Modifier.padding(top = 2.dp).fillMaxWidth().height(1.dp).background(textColor.copy(alpha = 0.2f)))
                                val romanMain = remember(t) { RomanText.toRoman(t) }
                                val romanOn = run { TinyAsr.roman(ctx); TinyAsr.romanState.value }
                                if (romanMain != null) {
                                    Row(
                                        Modifier.fillMaxWidth().padding(top = 4.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                    ) {
                                        Text(
                                            if (romanOn) romanMain else t,
                                            color = textColor,
                                            style = MaterialTheme.typography.bodyMedium,
                                            modifier = Modifier.weight(1f),
                                        )
                                        Surface(
                                            shape = RoundedCornerShape(10.dp),
                                            color = if (romanOn) MaterialTheme.colorScheme.primary.copy(alpha = 0.24f) else textColor.copy(alpha = 0.12f),
                                            modifier = Modifier
                                                .padding(start = 6.dp)
                                                .clickable { TinyAsr.setRoman(ctx, !romanOn) },
                                        ) {
                                            Text(
                                                text = if (romanOn) "Roman" else "Orig",
                                                color = if (romanOn) MaterialTheme.colorScheme.primary else textColor.copy(alpha = 0.85f),
                                                style = MaterialTheme.typography.labelSmall,
                                                modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp),
                                            )
                                        }
                                    }
                                    if (romanOn) {
                                        Text(t, color = textColor.copy(alpha = 0.65f), style = MaterialTheme.typography.bodySmall,
                                            modifier = Modifier.padding(top = 2.dp))
                                    }
                                } else {
                                    Text(t, color = textColor, style = MaterialTheme.typography.bodyMedium,
                                        modifier = Modifier.padding(top = 4.dp))
                                }
                            }
                        }
                        else Text(Lang.t("Voice message (enable Save media)"), color = textColor, style = MaterialTheme.typography.bodySmall)
                    }
                    // Keep anti-delete content intact and show inline deleted tag next to timestamp;
                    // show placeholder only when there is truly no text or media to display.
                    if (m.deleted && m.text.isBlank() && !hasMedia) {
                        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(vertical = 4.dp)) {
                            AyxIcon(Icons.Filled.Block, null, modifier = Modifier.size(16.dp), tint = textColor.copy(alpha = 0.55f))
                            Spacer(Modifier.width(6.dp))
                            Text(Lang.t("This message was deleted"), color = textColor.copy(alpha = 0.6f),
                                style = MaterialTheme.typography.bodyMedium, fontStyle = FontStyle.Italic)
                        }
                    }
                    // WhatsApp style: time + ticks inline at the bottom-right of the message text.
                    if (m.text.isNotBlank()) {
                        Row(verticalAlignment = Alignment.Bottom) {
                            Box(Modifier.weight(1f, fill = false)) { ExpandableChatText(m.text, textColor, onPhoneClick = onPhoneClick) }
                            BubbleTimeTicks(m, textColor, Modifier.padding(start = 6.dp, top = 2.dp))
                        }
                    } else {
                        if (hasMedia && preview == null && m.mediaType != "audio" && m.mediaType != "sticker" && m.mediaType != "image" && !isVideo) Text(Lang.f("[%s]", m.mediaType), color = textColor, style = MaterialTheme.typography.bodySmall)
                        // Media without caption: time + ticks right-aligned under the media.
                        if (hasMedia) Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                            BubbleTimeTicks(m, textColor)
                        }
                    }
                    // translated text (double-tap) shown under the original with a translate icon
                    val tr = m.id?.let { TranslateStore.cache[it] }
                    if (!tr.isNullOrBlank()) {
                        Box(Modifier.padding(top = 3.dp).fillMaxWidth().height(1.dp).background((if (m.fromMe) Color.White else textColor).copy(alpha = 0.2f)))
                        Row(Modifier.padding(top = 3.dp), verticalAlignment = Alignment.Top) {
                            AyxIcon(Icons.Filled.Translate, "translated", modifier = Modifier.size(13.dp).padding(top = 2.dp), tint = if (m.fromMe) Color.White.copy(alpha = 0.8f) else IOS_BLUE)
                            Spacer(Modifier.width(4.dp))
                            Text(tr, color = textColor.copy(alpha = 0.92f), style = MaterialTheme.typography.bodyMedium, fontStyle = FontStyle.Italic)
                        }
                    }
                    // v221: Interactive business template buttons (like official WhatsApp).
                    // URL open, quick-reply send, call dial, Menu list sheet,
                    // View Flow form sheet, flow-response card.
                    if (m.buttons.isNotEmpty()) {
                        UsedButtons.init(ctx)
                        // Ek baar tap = used. Button REMOVE nahi hoga —
                        // official jaisa wahi rahega, grey/disabled.
                        val buttonsUsed = m.buttonsUsed || UsedButtons.isUsed(m.id)
                        var infoBtn by remember(m.id, m.ts) { mutableStateOf<GatewayClient.MsgButton?>(null) }
                        val listRows = m.buttons.filter { it.type == "list_row" }
                        val listBtn = m.buttons.firstOrNull { it.type == "list" }
                        val flowBtn = m.buttons.firstOrNull { it.type == "flow" }
                        val flowResp = m.buttons.firstOrNull { it.type == "flow_response" }
                        var showListRows by remember(m.id, m.ts) { mutableStateOf(false) }
                        var selectedRow by remember(m.id, m.ts) { mutableStateOf(-1) }
                        var sendingInteractive by remember(m.id, m.ts) { mutableStateOf(false) }
                        var showFlow by remember(m.id, m.ts) { mutableStateOf(false) }
                        var showFlowResp by remember(m.id, m.ts) { mutableStateOf(false) }
                        val flowParams = remember(flowBtn?.params) {
                            try { JSONObject(flowBtn?.params ?: "{}") } catch (_: Exception) { JSONObject() }
                        }
                        val flowData0 = remember(flowParams) {
                            flowParams.optJSONObject("flow_action_payload")?.optJSONObject("data") ?: JSONObject()
                        }
                        val flowDateKey = remember(flowData0, m.text) {
                            val keys = flowData0.keys().asSequence().toList()
                            keys.firstOrNull { it.contains("date", true) } ?: keys.firstOrNull() ?: "date"
                        }
                        val today = remember { java.util.Calendar.getInstance() }
                        // Unique key: same-second ke dusre flow bubble ka
                        // cleared date isme leak nahi hoga. Blank/invalid
                        // date = aaj ki date, Continue kabhi atka nahi.
                        var flowDate by remember(m.id, m.ts, m.text, flowBtn?.params) {
                            val raw = flowData0.optString(flowDateKey)
                            val valid = try {
                                java.text.SimpleDateFormat("yyyy-MM-dd", java.util.Locale.US).apply { isLenient = false }.parse(raw) != null
                            } catch (_: Exception) { false }
                            mutableStateOf(
                                if (valid) raw else String.format("%04d-%02d-%02d", today.get(java.util.Calendar.YEAR), today.get(java.util.Calendar.MONTH) + 1, today.get(java.util.Calendar.DAY_OF_MONTH))
                            )
                        }
                        fun flowDateLabel(): String {
                            val t = m.text.lowercase()
                            return when {
                                Lang.t("from date") in t -> Lang.t("Please Select From Date")
                                Lang.t("to date") in t -> Lang.t("Please Select To Date")
                                else -> Lang.t("Please Select Date")
                            }
                        }
                        fun flowDateDisplay(): String = try {
                            val d = java.text.SimpleDateFormat("yyyy-MM-dd", java.util.Locale.US).parse(flowDate)
                            java.text.SimpleDateFormat("dd MMM yyyy", java.util.Locale.US).format(d!!)
                        } catch (_: Exception) { flowDate }

                        // Menu bottom sheet: radio list + Send (official jaisa)
                        if (showListRows && listRows.isNotEmpty()) {
                            ModalBottomSheet(onDismissRequest = { showListRows = false }) {
                                Row(Modifier.fillMaxWidth().padding(horizontal = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                                    IconButton(onClick = { showListRows = false }) { AyxIcon(Icons.Filled.Close, "close") }
                                    Text(listBtn?.text ?: Lang.t("Menu"), style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f),
                                        textAlign = androidx.compose.ui.text.style.TextAlign.Center)
                                    Spacer(Modifier.width(48.dp))
                                }
                                HorizontalDivider(color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.12f), thickness = 0.5.dp)
                                Column(Modifier.fillMaxWidth().heightIn(max = 520.dp).verticalScroll(rememberScrollState())) {
                                    var lastSection = ""
                                    listRows.forEachIndexed { idx, row ->
                                        val sec = row.section ?: ""
                                        if (sec.isNotBlank() && sec != lastSection) {
                                            lastSection = sec
                                            Text(sec, style = MaterialTheme.typography.labelMedium, color = IOS_BLUE,
                                                modifier = Modifier.padding(start = 20.dp, top = 12.dp, bottom = 2.dp))
                                        }
                                        Row(
                                            Modifier.fillMaxWidth().clickable { selectedRow = idx }
                                                .padding(horizontal = 20.dp, vertical = 14.dp),
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Column(Modifier.weight(1f)) {
                                                Text(row.text, style = MaterialTheme.typography.bodyLarge)
                                                if (!row.desc.isNullOrBlank()) Text(row.desc, style = MaterialTheme.typography.bodySmall,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant)
                                            }
                                            RadioButton(selected = selectedRow == idx, onClick = { selectedRow = idx },
                                                colors = RadioButtonDefaults.colors(selectedColor = Color(0xFF25D366)))
                                        }
                                    }
                                }
                                Button(
                                    onClick = {
                                        val row = listRows.getOrNull(selectedRow) ?: return@Button
                                        if (sendingInteractive || buttonsUsed) return@Button
                                        sendingInteractive = true
                                        // Instant: used mark + optimistic bubble + sheet band,
                                        // send background me (3-5s wait khatam).
                                        UsedButtons.mark(m.id)
                                        onButtonOptimistic(row.text, m.text)
                                        showListRows = false
                                        scope.launch {
                                            try {
                                                GatewayClient.interactiveRespond(JSONObject()
                                                    .put("jid", m.chat).put("kind", "list")
                                                    .put("quotedId", m.id ?: "")
                                                    .put("classicList", listBtn?.params == "classic")
                                                    .put("rowId", row.id ?: "").put("rowTitle", row.text)
                                                    .put("rowDesc", row.desc ?: ""))
                                            } catch (_: Exception) {
                                                UsedButtons.unmark(m.id)
                                                AyxToast.show(ctx, Lang.t("Send failed"), Toast.LENGTH_SHORT)
                                            } finally { sendingInteractive = false }
                                        }
                                    },
                                    enabled = selectedRow >= 0 && !sendingInteractive,
                                    modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp).height(52.dp),
                                    shape = uiShapeFor(26),
                                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF25D366), contentColor = Color.Black)
                                ) { Text(Lang.t("Send"), fontWeight = FontWeight.SemiBold) }
                                Spacer(Modifier.height(16.dp))
                            }
                        }

                        // View Flow form sheet: date select + Continue
                        if (showFlow && flowBtn != null) {
                            ModalBottomSheet(onDismissRequest = { showFlow = false }) {
                                Row(Modifier.fillMaxWidth().padding(horizontal = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                                    IconButton(onClick = { showFlow = false }) { AyxIcon(Icons.Filled.Close, "close") }
                                    Text(m.name.ifBlank { Lang.t("View Flow") }, style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f),
                                        textAlign = androidx.compose.ui.text.style.TextAlign.Center)
                                    Spacer(Modifier.width(48.dp))
                                }
                                Column(Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 16.dp)) {
                                    // Clear X hata diya — tap par date clear
                                    // ho jata tha, Continue disable. Pura
                                    // field tap = date picker (overlay).
                                    Box(Modifier.fillMaxWidth()) {
                                        OutlinedTextField(
                                            value = flowDateDisplay(),
                                            onValueChange = {},
                                            readOnly = true,
                                            label = { Text(flowDateLabel()) },
                                            modifier = Modifier.fillMaxWidth(),
                                            shape = uiShapeFor(12)
                                        )
                                        Box(Modifier.matchParentSize().clickable {
                                            val cal = java.util.Calendar.getInstance()
                                            try {
                                                java.text.SimpleDateFormat("yyyy-MM-dd", java.util.Locale.US).parse(flowDate)?.let { cal.time = it }
                                            } catch (_: Exception) {}
                                            AyxPickerRequests.pickDate(
                                                year = cal.get(java.util.Calendar.YEAR),
                                                month0 = cal.get(java.util.Calendar.MONTH),
                                                day = cal.get(java.util.Calendar.DAY_OF_MONTH),
                                                title = flowDateLabel(),
                                            ) { y, mo, d ->
                                                flowDate = String.format("%04d-%02d-%02d", y, mo + 1, d)
                                            }
                                        })
                                    }
                                    Spacer(Modifier.height(24.dp))
                                    Button(
                                        onClick = {
                                            if (sendingInteractive || flowDate.isBlank() || buttonsUsed) return@Button
                                            sendingInteractive = true
                                            UsedButtons.mark(m.id)
                                            onButtonOptimistic("View Flow", m.text)
                                            showFlow = false
                                            scope.launch {
                                                try {
                                                    val data = JSONObject(flowData0.toString())
                                                    data.put(flowDateKey, flowDate)
                                                    // kuch flows date ko alag key se mangte hain — common aliases bhi
                                                    if (!data.has("date")) data.put("date", flowDate)
                                                    GatewayClient.interactiveRespond(JSONObject()
                                                        .put("jid", m.chat).put("kind", "flow")
                                                        .put("quotedId", m.id ?: "")
                                                        .put("flowToken", flowParams.optString("flow_token", flowBtn.id ?: ""))
                                                        .put("data", data))
                                                } catch (_: Exception) {
                                                    UsedButtons.unmark(m.id)
                                                    AyxToast.show(ctx, Lang.t("Send failed"), Toast.LENGTH_SHORT)
                                                } finally { sendingInteractive = false }
                                            }
                                        },
                                        enabled = flowDate.isNotBlank() && !sendingInteractive,
                                        modifier = Modifier.fillMaxWidth().height(52.dp),
                                        shape = uiShapeFor(26),
                                        colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF25D366), contentColor = Color.Black)
                                    ) { Text(Lang.t("Continue"), fontWeight = FontWeight.SemiBold) }
                                    Spacer(Modifier.height(16.dp))
                                }
                            }
                        }

                        if (showFlowResp && flowResp != null) {
                            AlertDialog(tonalElevation = 0.dp, onDismissRequest = { showFlowResp = false },
                                containerColor = dialogBg().copy(alpha = ayxDialogAlpha()), shape = uiShapeFor(24),
                                title = { Text(Lang.t("View Flow")) },
                                text = { Text(flowResp.desc ?: "", style = MaterialTheme.typography.bodyMedium) },
                                confirmButton = { TextButton(onClick = { showFlowResp = false }) { Text(Lang.t("OK")) } })
                        }

                        if (infoBtn != null) {
                            AlertDialog(tonalElevation = 0.dp, onDismissRequest = { infoBtn = null },
                                containerColor = dialogBg().copy(alpha = ayxDialogAlpha()), shape = uiShapeFor(24),
                                title = { Text(infoBtn!!.text) },
                                text = { Text(infoBtn!!.desc?.ifBlank { null } ?: infoBtn!!.text, style = MaterialTheme.typography.bodyMedium) },
                                confirmButton = { TextButton(onClick = { infoBtn = null }) { Text(Lang.t("OK")) } })
                        }

                        // Flow response card (official: icon + View Flow / Response sent / View response)
                        if (flowResp != null) {
                            Column(Modifier.fillMaxWidth().padding(top = 4.dp)) {
                                Row(Modifier.fillMaxWidth().padding(horizontal = 4.dp, vertical = 6.dp),
                                    verticalAlignment = Alignment.CenterVertically) {
                                    Box(Modifier.size(40.dp).background(Color(0xFF25D366).copy(alpha = 0.25f), CircleShape),
                                        contentAlignment = Alignment.Center) {
                                        AyxIcon(Icons.Filled.Description, null, modifier = Modifier.size(20.dp), tint = Color(0xFF25D366))
                                    }
                                    Spacer(Modifier.width(10.dp))
                                    Column {
                                        Text(Lang.t("View Flow"), color = textColor, style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.SemiBold)
                                        Text(Lang.t("Response sent"), color = textColor.copy(alpha = 0.75f), style = MaterialTheme.typography.bodyMedium)
                                    }
                                }
                                HorizontalDivider(color = (if (m.fromMe) Color.White else textColor).copy(alpha = 0.2f), thickness = 0.5.dp)
                                Row(Modifier.fillMaxWidth().clickable(enabled = !selMode) { showFlowResp = true }
                                    .padding(vertical = 8.dp), horizontalArrangement = Arrangement.Center) {
                                    Text(Lang.t("View response"), color = IOS_BLUE, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium)
                                }
                            }
                        }

                        Column(Modifier.fillMaxWidth().padding(top = 4.dp)) {
                            m.buttons.filter { it.type != "list_row" && it.type != "flow_response" }.forEachIndexed { bi, btn ->
                                val replyType = btn.type == "list" || btn.type == "flow" || btn.type == "quick_reply"
                                val btnDisabled = buttonsUsed && replyType
                                val btnColor = if (btnDisabled) textColor.copy(alpha = 0.38f) else IOS_BLUE
                                if (bi > 0) HorizontalDivider(
                                    color = (if (m.fromMe) Color.White else textColor).copy(alpha = 0.2f),
                                    thickness = 0.5.dp,
                                    modifier = Modifier.padding(horizontal = 4.dp)
                                )
                                Row(
                                    Modifier.fillMaxWidth()
                                        .clickable(enabled = !selMode && !btnDisabled) {
                                            when (btn.type) {
                                                "list" -> showListRows = true
                                                "flow" -> showFlow = true
                                                "url", "location" -> btn.url?.let { openUrl(ctx, it) } ?: run { infoBtn = btn }
                                                "call" -> btn.phone?.let {
                                                    try {
                                                        ctx.startActivity(Intent(Intent.ACTION_DIAL, Uri.parse("tel:$it")))
                                                    } catch (_: Exception) {}
                                                }
                                                "copy" -> {
                                                    val code = btn.desc?.ifBlank { null } ?: btn.text
                                                    val cm = ctx.getSystemService(android.content.Context.CLIPBOARD_SERVICE) as android.content.ClipboardManager
                                                    cm.setPrimaryClip(android.content.ClipData.newPlainText("code", code))
                                                    AyxToast.show(ctx, Lang.f("Copied: %s", code), Toast.LENGTH_SHORT)
                                                }
                                                "catalog", "payment", "info" -> infoBtn = btn
                                                else -> {
                                                    if (btn.text.isNotBlank() && !buttonsUsed) {
                                                        // Instant optimistic bubble, send background me
                                                        UsedButtons.mark(m.id)
                                                        onButtonOptimistic(btn.text, m.text)
                                                        scope.launch {
                                                            try {
                                                                GatewayClient.interactiveRespond(JSONObject()
                                                                    .put("jid", m.chat).put("kind", "quick_reply")
                                                                    .put("quotedId", m.id ?: "")
                                                                    .put("buttonId", btn.id ?: btn.text)
                                                                    .put("text", btn.text))
                                                            } catch (_: Exception) {
                                                                UsedButtons.unmark(m.id)
                                                                AyxToast.show(ctx, Lang.t("Send failed"), Toast.LENGTH_SHORT)
                                                            }
                                                        }
                                                    }
                                                }
                                            }
                                        }
                                        .padding(vertical = 8.dp, horizontal = 8.dp),
                                    horizontalArrangement = Arrangement.Center,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    AyxIcon(
                                        when (btn.type) {
                                            "list" -> Icons.Filled.Checklist
                                            "flow" -> Icons.Filled.Description
                                            "url", "location" -> Icons.Filled.OpenInNew
                                            "call" -> Icons.Filled.Call
                                            "copy" -> Icons.Filled.ContentCopy
                                            "catalog", "payment", "info" -> Icons.Filled.Info
                                            else -> Icons.AutoMirrored.Filled.Reply
                                        }, null,
                                        modifier = Modifier.size(16.dp),
                                        tint = btnColor
                                    )
                                    Spacer(Modifier.width(6.dp))
                                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                        Text(btn.text, color = btnColor,
                                            style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium)
                                        if ((btn.type == "catalog" || btn.type == "payment" || btn.type == "location") && !btn.desc.isNullOrBlank())
                                            Text(btn.desc, color = textColor.copy(alpha = 0.75f),
                                                style = MaterialTheme.typography.bodySmall, maxLines = 2,
                                                overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis)
                                    }
                                }
                            }
                        }
                    }
                    AnimatedVisibility(
                        visible = !m.reaction.isNullOrBlank(),
                        enter = scaleIn(spring(dampingRatio = 0.55f, stiffness = Spring.StiffnessMedium), initialScale = 0.3f) + fadeIn(tween(160)),
                        exit = androidx.compose.animation.scaleOut(tween(140), targetScale = 0.3f) + androidx.compose.animation.fadeOut(tween(140)),
                    ) {
                        Surface(shape = CircleShape, color = if (m.fromMe) Color.White.copy(alpha = 0.25f) else Color.Black.copy(alpha = 0.15f)) {
                            // key(): changing emoji re-pops with the same spring
                            androidx.compose.runtime.key(m.reaction) {
                                Text(m.reaction ?: "", modifier = Modifier.padding(horizontal = 6.dp, vertical = 1.dp))
                            }
                        }
                    }
                    // Footer: edited marker + media actions (deleted bubbles show the placeholder above, no footer).
                    val showFooter = (m.edited || m.mediaName != null) && !m.deleted
                    if (showFooter) Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                        if (m.edited) Text(Lang.t("edited"), style = MaterialTheme.typography.labelSmall, fontStyle = FontStyle.Italic,
                            color = if (m.fromMe) Color.White.copy(alpha = 0.6f) else textColor.copy(alpha = 0.55f))
                        if (m.mediaName != null) {
                            // Download button lives on the right corner of the image/video itself (no duplicate beside Share).
                            IconButton(onClick = { onShare(m) }, modifier = Modifier.size(22.dp)) {
                                AyxIcon(Icons.Filled.Share, "share", modifier = Modifier.size(15.dp), tint = if (m.fromMe) Color.White else textColor)
                            }
                        }
                    }
                }
            }
        }
        }
        }
    }
    if (showStickerDialog) {
        val isFav = remember(name, StickerStore.version.intValue) {
            StickerStore.isMessageFavorited(ctx, name)
        }
        Dialog(onDismissRequest = { showStickerDialog = false }) {
            StyledSurface(
                shape = uiShapeFor(24),
                color = dialogBg(),
                tonalElevation = 0.dp,
                shadowElevation = 0.dp,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(
                    Modifier.padding(20.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Box(Modifier.size(144.dp), contentAlignment = Alignment.Center) {
                        AnimatedStickerImage(file = stickerFile, fallbackBitmap = preview, modifier = Modifier.fillMaxSize())
                    }
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        if (name != null) {
                            Button(
                                onClick = {
                                    scope.launch {
                                        val added = StickerStore.toggleFavoriteFromChat(ctx, m)
                                        AyxToast.show(ctx, if (added) Lang.t("Added to favorite stickers") else Lang.t("Removed from favorites"), Toast.LENGTH_SHORT)
                                    }
                                    showStickerDialog = false
                                },
                                modifier = Modifier.weight(1f),
                                colors = ButtonDefaults.buttonColors(containerColor = if (isFav) MaterialTheme.colorScheme.surfaceVariant else AYX_GREEN),
                            ) {
                                Text(Lang.t(if (isFav) "Remove sticker" else "Save sticker"), maxLines = 1, overflow = TextOverflow.Ellipsis)
                            }
                        }
                        FilledTonalButton(
                            onClick = { showStickerDialog = false; onReply(m) },
                            modifier = Modifier.weight(1f),
                        ) {
                            Text(Lang.t("Reply"), maxLines = 1)
                        }
                    }
                    TextButton(onClick = { showStickerDialog = false }) { Text(Lang.t("Close")) }
                }
            }
        }
    }
    }
}


/** One album grid cell: media thumbnail (+ video badge, "+N" overflow,
 *  selection check). Tap → full viewer for THIS item (or select in
 *  selection mode); long-press → the item's action sheet. */
@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun AlbumCell(
    item: GatewayClient.Msg,
    previewCache: MutableMap<String, ImageBitmap?>,
    plusCount: Int,
    selected: Boolean,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
) {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    val name = item.mediaName
    var localReady by remember(name) {
        mutableStateOf(name != null && StatusMediaCache.fileFor(ctx, name).let { it.isFile && it.length() > 0L })
    }
    var dlBusy by remember(name) { mutableStateOf(false) }
    LaunchedEffect(name) {
        if (name != null && !previewCache.containsKey(name)) {
            putPreview(previewCache, name, loadPreview(ctx, item))
        }
    }
    val thumbCached = remember(item.thumb) { AyxThumbCache.peek(item.thumb) }
    val thumbDecoded by produceState(thumbCached, item.thumb) {
        if (value == null && !item.thumb.isNullOrEmpty()) {
            value = AyxThumbCache.decodeAsync(item.thumb)
        }
    }
    val preview = (name?.let { previewCache[it] }) ?: thumbDecoded
    Box(
        modifier.clip(uiShapeFor(8)).background(MaterialTheme.colorScheme.surfaceVariant)
            .combinedClickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = {
                    if (localReady || name == null) {
                        onClick()
                    } else if (!dlBusy) {
                        dlBusy = true
                        scope.launch {
                            val bytes = withContext(Dispatchers.IO) { GatewayClient.mediaBytes(name) }
                            if (bytes != null && bytes.isNotEmpty()) {
                                val ok = withContext(Dispatchers.IO) {
                                    runCatching {
                                        val dst = StatusMediaCache.fileFor(ctx, name)
                                        dst.parentFile?.mkdirs()
                                        dst.writeBytes(bytes)
                                        true
                                    }.getOrDefault(false)
                                }
                                if (ok) {
                                    localReady = true
                                    val bmp = withContext(Dispatchers.IO) { loadPreview(ctx, item) }
                                    if (bmp != null) putPreview(previewCache, name, bmp)
                                }
                            } else {
                                AyxToast.show(ctx, Lang.t("Download failed — tap to retry"), Toast.LENGTH_SHORT)
                            }
                            dlBusy = false
                        }
                    }
                },
                onLongClick = onLongClick,
            ),
        contentAlignment = Alignment.Center,
    ) {
        if (preview != null) {
            var cellShown by remember(name) { mutableStateOf(false) }
            LaunchedEffect(name) { cellShown = true }
            val cellAlpha by animateFloatAsState(if (cellShown) 1f else 0f, tween(150), label = "ayxCellIn")
            Image(
                preview,
                "media",
                Modifier.fillMaxSize().graphicsLayer { alpha = cellAlpha }.then(if (!localReady) Modifier.safeBlur(14.dp) else Modifier),
                contentScale = ContentScale.Crop,
            )
        } else {
            AyxIcon(Icons.Filled.Image, null, tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f))
        }
        if (!localReady && name != null && plusCount <= 0) {
            Box(Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.18f)))
            AyxM3DownloadBadge(dlBusy, Modifier.align(Alignment.TopEnd).padding(6.dp), size = 36.dp)
        } else if (item.mediaType == "video" && plusCount <= 0) {
            Box(Modifier.size(34.dp).background(Color.Black.copy(alpha = 0.5f), CircleShape), contentAlignment = Alignment.Center) {
                AyxIcon(Icons.Filled.PlayArrow, "play", tint = Color.White, modifier = Modifier.size(22.dp))
            }
        }
        if (plusCount > 0) {
            Box(Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.55f)), contentAlignment = Alignment.Center) {
                Text(Lang.f("+%s", plusCount), color = Color.White, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
            }
        }
        if (selected) {
            Box(Modifier.fillMaxSize().background(AYX_GREEN.copy(alpha = 0.35f)), contentAlignment = Alignment.TopEnd) {
                AyxIcon(Icons.Filled.CheckCircle, "selected", tint = AYX_GREEN, modifier = Modifier.padding(4.dp).size(20.dp).background(Color.White, CircleShape))
            }
        }
    }
}


/**
 * WhatsApp-style album bubble for one batch of media messages. [msgs] are
 * newest-first (chat rows order); the grid lays them out in send order:
 * 2 = side-by-side, 3 = one wide + a pair, 4+ = 2×2 grid with "+N" on the
 * last visible cell when the batch is bigger. The batch caption (carried
 * by the first-sent item) shows under the grid; time/ticks come from the
 * newest item, like WhatsApp.
 */
@Composable
internal fun AlbumBubble(
    msgs: List<GatewayClient.Msg>,
    previewCache: MutableMap<String, ImageBitmap?>,
    dpCache: MutableMap<String, ImageBitmap?>,
    onMedia: (GatewayClient.Msg) -> Unit,
    highlighted: Boolean = false,
    selMode: Boolean = false,
    isSelected: (GatewayClient.Msg) -> Boolean = { false },
    onToggleSelect: (GatewayClient.Msg) -> Unit = {},
    onLongClick: (GatewayClient.Msg) -> Unit = {},
) {
    val dark = MaterialTheme.colorScheme.surface.luminance() < 0.5f
    val newest = msgs.first()
    val spec = bubbleSpec(newest.fromMe, dark)
    val chrono = msgs.reversed()   // send order for the grid
    val caption = chrono.firstOrNull { it.text.isNotBlank() }?.text ?: ""
    val cellTap: (GatewayClient.Msg) -> Unit = { item -> if (selMode) onToggleSelect(item) else onMedia(item) }
    Row(Modifier.fillMaxWidth()
        .background(if (highlighted) AYX_GREEN.copy(alpha = 0.30f) else Color.Transparent)
        .padding(vertical = 1.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = if (newest.fromMe) Arrangement.End else Arrangement.Start) {
        if (!newest.fromMe && newest.chat.endsWith("@g.us") && !newest.sender.isNullOrBlank()) {
            Box(Modifier.clip(CircleShape)) { Avatar(newest.sender!!, newest.name.ifBlank { "?" }, dpCache, 30.dp) }
            Spacer(Modifier.width(6.dp))
        }
        Surface(color = spec.first, shape = spec.third, modifier = Modifier.widthIn(max = 290.dp)) {
            Column(Modifier.padding(4.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                if (!newest.fromMe && newest.chat.endsWith("@g.us") && newest.name.isNotBlank()) {
                    Text(SetName.get(newest.sender ?: "") ?: newest.name, style = MaterialTheme.typography.labelMedium, color = IOS_BLUE,
                        modifier = Modifier.padding(horizontal = 8.dp))
                }
                val shown = chrono.take(4)
                val extra = chrono.size - shown.size
                when {
                    chrono.size == 2 -> Row(horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                        AlbumCell(shown[0], previewCache, 0, selMode && isSelected(shown[0]), Modifier.weight(1f).height(190.dp),
                            onClick = { cellTap(shown[0]) }, onLongClick = { if (!selMode) onLongClick(shown[0]) })
                        AlbumCell(shown[1], previewCache, 0, selMode && isSelected(shown[1]), Modifier.weight(1f).height(190.dp),
                            onClick = { cellTap(shown[1]) }, onLongClick = { if (!selMode) onLongClick(shown[1]) })
                    }
                    chrono.size == 3 -> Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        AlbumCell(shown[0], previewCache, 0, selMode && isSelected(shown[0]), Modifier.fillMaxWidth().height(150.dp),
                            onClick = { cellTap(shown[0]) }, onLongClick = { if (!selMode) onLongClick(shown[0]) })
                        Row(horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                            AlbumCell(shown[1], previewCache, 0, selMode && isSelected(shown[1]), Modifier.weight(1f).height(105.dp),
                                onClick = { cellTap(shown[1]) }, onLongClick = { if (!selMode) onLongClick(shown[1]) })
                            AlbumCell(shown[2], previewCache, 0, selMode && isSelected(shown[2]), Modifier.weight(1f).height(105.dp),
                                onClick = { cellTap(shown[2]) }, onLongClick = { if (!selMode) onLongClick(shown[2]) })
                        }
                    }
                    else -> Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Row(horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                            AlbumCell(shown[0], previewCache, 0, selMode && isSelected(shown[0]), Modifier.weight(1f).height(130.dp),
                                onClick = { cellTap(shown[0]) }, onLongClick = { if (!selMode) onLongClick(shown[0]) })
                            AlbumCell(shown[1], previewCache, 0, selMode && isSelected(shown[1]), Modifier.weight(1f).height(130.dp),
                                onClick = { cellTap(shown[1]) }, onLongClick = { if (!selMode) onLongClick(shown[1]) })
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                            AlbumCell(shown[2], previewCache, 0, selMode && isSelected(shown[2]), Modifier.weight(1f).height(130.dp),
                                onClick = { cellTap(shown[2]) }, onLongClick = { if (!selMode) onLongClick(shown[2]) })
                            AlbumCell(shown[3], previewCache, extra, selMode && isSelected(shown[3]), Modifier.weight(1f).height(130.dp),
                                onClick = { cellTap(shown[3]) }, onLongClick = { if (!selMode) onLongClick(shown[3]) })
                        }
                    }
                }
                Column(Modifier.padding(horizontal = 8.dp, vertical = 4.dp)) {
                    if (caption.isNotBlank()) {
                        Row(verticalAlignment = Alignment.Bottom) {
                            Box(Modifier.weight(1f, fill = false)) { LinkText(caption, spec.second) }
                            BubbleTimeTicks(newest, spec.second, Modifier.padding(start = 6.dp, top = 2.dp))
                        }
                    } else {
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) { BubbleTimeTicks(newest, spec.second) }
                    }
                }
            }
        }
    }
}


// sub-page title shown in the top app bar (single source of the back arrow)
internal fun settingsTitle(page: String): String = when (page) {
    "protection" -> "Application protection"; "general" -> "General"; "sound" -> "Sound"; "partnertrack" -> "Track my partner"; "ai" -> "AI Assistant"; "chat" -> "Chat Settings"
    "apiconfig" -> "API configuration"; "imageai" -> "Image AI"; "aimemory" -> "AI Memory"; "font" -> "App font"; "emoji" -> "Emoji"
    "wallpaper" -> "Chat Wallpaper"; "glassbubbles" -> "Glass Bubbles"; "appearance" -> "Appearance"; "ui" -> "UI"; "uilayout" -> "Interface & Layout"; "gestures" -> "Gestures"; "composer" -> "Message Box & Sending"; "chatstyle" -> "Chat Style"; "voice" -> "Voice"; "translatemsg" -> "Translate Message"; "voicetotext" -> "Voice to Text · No API Key"; "voicetextapi" -> "Voice to Text · API Key"; "textfolder" -> "Text & Fonts"; "iconsfolder" -> "Icons & App Icon"; "language" -> "Language"; "styleblur" -> "Style Blur"; "bluranim" -> "Blur & Animation"; "animstyle" -> "Animation Style"; "textanim" -> "Text Animation"; "msgmotion" -> "Message Motion"; "iconstyle" -> "Icon Style"; "feedback" -> "Feedback"; "about" -> "About"; "sync" -> "Sync"; "updates" -> "Updates"; "support" -> "Support Development"; "broadcast" -> "Broadcast"; else -> "Settings"
}

// parent page for nested back (Wallpaper & Glass Bubbles under Chat Settings; Image AI / AI Memory under AI Assistant; Font / Emoji / Text Animation / Message Motion / Icon Style / Blur & Animation under Appearance; UI directly under Settings Home)
internal fun settingsParent(page: String): String = when (page) { "protection" -> "general"; "wallpaper", "glassbubbles" -> "chat"; "apiconfig", "imageai" -> "ai"; "aimemory" -> "ai"; "uilayout", "gestures", "composer", "chatstyle", "voice" -> "ui"; "voicetotext", "voicetextapi" -> "voice"; "textfolder", "iconsfolder" -> "appearance"; "font", "emoji", "textanim", "msgmotion" -> "textfolder"; "iconstyle" -> "iconsfolder"; "bluranim" -> "appearance"; "animstyle" -> "bluranim"; "styleblur" -> "appearance"; "lookfeel" -> "appearance"; else -> "home" }
