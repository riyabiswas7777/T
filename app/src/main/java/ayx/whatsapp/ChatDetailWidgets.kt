package ayx.whatsapp

import ayx.whatsapp.core.AyxAnim
import ayx.whatsapp.ui.BlurElement
import ayx.whatsapp.ui.ayxGlassAlpha
import android.content.Context
import android.graphics.BitmapFactory
import android.net.Uri
import android.widget.Toast
import android.media.MediaMetadataRetriever
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.ui.unit.sp
import androidx.compose.animation.expandVertically
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.core.tween
import kotlinx.coroutines.flow.first
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Block
import androidx.compose.material.icons.filled.InsertDriveFile
import androidx.compose.material.icons.filled.Crop
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.automirrored.filled.Reply
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.RepeatMode
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.foundation.BorderStroke
import kotlinx.coroutines.launch
import androidx.compose.ui.focus.FocusManager
import androidx.compose.ui.platform.SoftwareKeyboardController
import kotlinx.coroutines.CoroutineScope

@Composable
internal fun ChatDetailBlockedAndReplyBanners(
    isBlocked: Boolean,
    replyTo: GatewayClient.Msg?,
    composerReadOnly: Boolean,
    onUnblock: () -> Unit,
    onClearReply: () -> Unit,
) {
        AnimatedVisibility(visible = isBlocked, enter = AyxAnim.slideBottomEnter, exit = AyxAnim.slideBottomExit) {
            Row(Modifier.fillMaxWidth().padding(start = 12.dp, end = 12.dp, top = 4.dp, bottom = 2.dp)
                .clip(uiShapeFor(16)).background(MaterialTheme.colorScheme.errorContainer.copy(alpha = ayxGlassAlpha(0.92f, BlurElement.BOTTOM_SHEET)))
                .padding(start = 14.dp, end = 6.dp, top = 6.dp, bottom = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                AyxIcon(Icons.Filled.Block, null, tint = MaterialTheme.colorScheme.onErrorContainer, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text(Lang.t("This contact is blocked"), style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onErrorContainer, modifier = Modifier.weight(1f))
                TextButton(onClick = onUnblock) { Text(Lang.t("Unblock")) }
            }
        }
        // v177 (user): the swipe-reply preview is a SMOOTH BLURRED ROUNDED
        // BOX — the composer card's own frosted language (rounded clip +
        // translucent surface) — instead of a bare row floating over the
        // list. Reply logic, the swipe gesture and send behaviour are
        // untouched; only this container is restyled. The enter/exit
        // animation runs on the last shown reply so the box fades out
        // smoothly instead of vanishing the frame replyTo clears.
        var lastReply by remember { mutableStateOf<GatewayClient.Msg?>(null) }
        LaunchedEffect(replyTo) { if (replyTo != null) lastReply = replyTo }
        AnimatedVisibility(visible = replyTo != null && !composerReadOnly, enter = AyxAnim.slideBottomEnter, exit = AyxAnim.slideBottomExit) {
            lastReply?.let { rt ->
                Row(Modifier.fillMaxWidth().padding(start = 12.dp, end = 12.dp, top = 4.dp, bottom = 2.dp)
                    .clip(uiShapeFor(16)).background(MaterialTheme.colorScheme.surface.copy(alpha = ayxGlassAlpha(0.90f, BlurElement.BOTTOM_SHEET)))
                    .padding(start = 12.dp, end = 6.dp, top = 8.dp, bottom = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                    Box(Modifier.width(3.dp).height(34.dp).background(IOS_BLUE, uiShapeFor(2)))
                    Spacer(Modifier.width(8.dp))
                    Column(Modifier.weight(1f)) {
                        Text(if (rt.fromMe) Lang.t("You") else rt.name.ifBlank { Lang.t("Reply") }, style = MaterialTheme.typography.labelMedium, color = IOS_BLUE, maxLines = 1)
                        Text(rt.text.ifBlank { Lang.t("\uD83D\uDCCE media") }, style = MaterialTheme.typography.bodySmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                    IconButton(onClick = { onClearReply() }) { AyxIcon(Icons.Filled.Close, "cancel reply") }
                }
            }
        }
}

@Composable
internal fun ChatDetailPendingMediaPreview(
    ctx: Context,
    pendingBatch: List<Pair<Uri, String>>,
    pendingMedia: Pair<Uri, String>?,
    stagedPreviewIdx: Int?,
    chatFocusManager: FocusManager,
    keyboardController: SoftwareKeyboardController?,
    onSetStagedPreviewIdx: (Int?) -> Unit,
    onClearPendingBatch: () -> Unit,
    onRemovePendingBatchAt: (Int) -> Unit,
    onClearPendingMedia: () -> Unit,
) {
            if (pendingBatch.isNotEmpty()) {
                Row(Modifier.padding(start = 12.dp, top = 12.dp, end = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                    Row(Modifier.weight(1f).horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        pendingBatch.forEachIndexed { idx, (buri, btype) ->
                            BatchThumb(buri, btype) {
                                chatFocusManager.clearFocus(force = true)
                                keyboardController?.hide()
                                onSetStagedPreviewIdx(idx)
                            }
                        }
                    }
                    Spacer(Modifier.width(8.dp))
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        IconButton(onClick = onClearPendingBatch, modifier = Modifier.size(28.dp).background(Color.Black.copy(alpha = 0.55f), CircleShape)) { AyxIcon(Icons.Filled.Close, "clear batch", tint = Color.White, modifier = Modifier.size(16.dp)) }
                        Text(Lang.f("%s items", pendingBatch.size), style = MaterialTheme.typography.labelSmall)
                    }
                }
            }
            pendingMedia?.let { pm ->
                val puri = pm.first; val pmtype = pm.second
                val canPreview = pmtype == "image" || pmtype == "video"
                Box(
                    Modifier
                        .padding(start = 12.dp, top = 12.dp, end = 12.dp)
                        .size(if (pmtype == "video") 138.dp else 130.dp)
                        .clip(RoundedCornerShape(18.dp))
                        .background(MaterialTheme.colorScheme.surfaceVariant)
                        .border(1.dp, Color.White.copy(alpha = 0.14f), RoundedCornerShape(18.dp))
                        .clickable(enabled = canPreview) {
                            chatFocusManager.clearFocus(force = true)
                            keyboardController?.hide()
                            onSetStagedPreviewIdx(0)
                        },
                    contentAlignment = Alignment.Center,
                ) {
                    if (canPreview) {
                        val pbmp = remember(puri) {
                            runCatching {
                                if (pmtype == "image") {
                                    val o = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                                    ctx.contentResolver.openInputStream(puri)?.use { BitmapFactory.decodeStream(it, null, o) }
                                    var ss = 1
                                    while (o.outWidth / ss > 700 || o.outHeight / ss > 700) ss *= 2
                                    val o2 = BitmapFactory.Options().apply { inSampleSize = ss }
                                    ctx.contentResolver.openInputStream(puri)?.use { BitmapFactory.decodeStream(it, null, o2)?.asImageBitmap() }
                                } else {
                                    val mmr = android.media.MediaMetadataRetriever()
                                    try { mmr.setDataSource(ctx, puri); mmr.getFrameAtTime(0)?.asImageBitmap() } finally { runCatching { mmr.release() } }
                                }
                            }.getOrNull()
                        }
                        if (pbmp != null) Image(pbmp, null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
                        if (pmtype == "video") {
                            Box(
                                Modifier
                                    .size(46.dp)
                                    .clip(CircleShape)
                                    .background(Color.Black.copy(alpha = 0.62f))
                                    .border(1.dp, Color.White.copy(alpha = 0.35f), CircleShape),
                                contentAlignment = Alignment.Center,
                            ) {
                                AyxIcon(Icons.Filled.PlayArrow, "play", tint = Color.White, modifier = Modifier.size(28.dp))
                            }
                        }
                        Surface(
                            shape = CircleShape,
                            color = Color.Black.copy(alpha = 0.66f),
                            border = BorderStroke(0.8.dp, Color.White.copy(alpha = 0.22f)),
                            modifier = Modifier.align(Alignment.BottomStart).padding(7.dp),
                        ) {
                            Row(
                                Modifier.padding(horizontal = 9.dp, vertical = 4.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp),
                            ) {
                                AyxIcon(
                                    if (pmtype == "video") Icons.Filled.PlayArrow else androidx.compose.material.icons.Icons.Filled.Visibility,
                                    null,
                                    tint = Color.White,
                                    modifier = Modifier.size(13.dp),
                                )
                                Text(
                                    if (pmtype == "video") Lang.t("Play") else Lang.t("Preview"),
                                    color = Color.White,
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.SemiBold,
                                )
                            }
                        }
                    } else {
                        Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.padding(6.dp)) {
                            AyxIcon(Icons.Filled.InsertDriveFile, null, Modifier.size(34.dp), tint = MaterialTheme.colorScheme.primary)
                            Text(queryName(ctx, puri) ?: pmtype, style = MaterialTheme.typography.labelSmall, maxLines = 2, overflow = TextOverflow.Ellipsis, textAlign = TextAlign.Center)
                        }
                    }
                    IconButton(
                        onClick = onClearPendingMedia,
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .padding(6.dp)
                            .size(28.dp)
                            .background(Color.Black.copy(alpha = 0.62f), CircleShape)
                            .border(0.8.dp, Color.White.copy(alpha = 0.24f), CircleShape),
                    ) { AyxIcon(Icons.Filled.Close, "remove", tint = Color.White, modifier = Modifier.size(15.dp)) }
                }
            }
            val previewList = if (pendingBatch.isNotEmpty()) pendingBatch else listOfNotNull(pendingMedia)
            val openPreviewAt = stagedPreviewIdx
            if (openPreviewAt != null && previewList.isNotEmpty()) {
                AyxStagedMediaPreviewDialog(
                    items = previewList,
                    initialIndex = openPreviewAt,
                    onRemoveAt = { idx ->
                        if (pendingBatch.isNotEmpty()) onRemovePendingBatchAt(idx)
                        else onClearPendingMedia()
                    },
                    onDismiss = { onSetStagedPreviewIdx(null) },
                )
            }
}

@Composable
internal fun ChatDetailComposerBody(
    ctx: Context,
    expanded: Boolean,
    recordingAudio: Boolean,
    voiceStagedDraft: Boolean,
    pendingMedia: Pair<Uri, String>?,
    viewOnce: Boolean,
    recElapsedMs: Long,
    recLevels: List<Float>,
    voiceRecorder: ChatVoiceRecorder,
    transScope: CoroutineScope,
    onCancelRecording: () -> Unit,
    onVoiceDraftStopped: () -> Unit,
    onVoiceDraftSent: () -> Unit,
    onToggleViewOnce: () -> Unit,
    onSendVoiceNote: (RecordedVoiceNote) -> Unit,
    scrollChatToBottom: () -> Unit,
    plusButton: @Composable () -> Unit,
    stickerButton: @Composable () -> Unit,
    textField: @Composable (Modifier) -> Unit,
    sendButton: @Composable () -> Unit,
) {
            if (expanded && !recordingAudio && !voiceStagedDraft) {
                // expanded (Claude-style): attachment on top → text → [+] [sticker] ........ [send/mic]
                textField(Modifier.fillMaxWidth())
                Row(Modifier.fillMaxWidth().padding(start = 6.dp, end = 8.dp, bottom = 6.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    plusButton()
                    stickerButton()
                    Spacer(Modifier.weight(1f))
                    if (pendingMedia?.second == "image" || pendingMedia?.second == "video") {
                        Row(
                            Modifier.padding(end = 4.dp)
                                .clip(RoundedCornerShape(18.dp))
                                .background(if (viewOnce) AYX_GREEN.copy(alpha = 0.16f) else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f))
                                .border(1.dp, if (viewOnce) AYX_GREEN else MaterialTheme.colorScheme.onSurface.copy(alpha = 0.22f), RoundedCornerShape(18.dp))
                                .clickable { onToggleViewOnce() }
                                .padding(horizontal = 10.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(5.dp),
                        ) {
                            Box(
                                Modifier.size(20.dp)
                                    .clip(CircleShape)
                                    .background(if (viewOnce) AYX_GREEN else Color.Transparent)
                                    .border(1.5.dp, if (viewOnce) AYX_GREEN else MaterialTheme.colorScheme.onSurfaceVariant, CircleShape),
                                contentAlignment = Alignment.Center,
                            ) {
                                Text("1", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold,
                                    color = if (viewOnce) Color.White else MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            if (viewOnce) Text(Lang.t("View once"), style = MaterialTheme.typography.labelSmall, color = AYX_GREEN, fontWeight = FontWeight.SemiBold)
                        }
                    }
                    sendButton()
                }
            } else {
                // Single-row layout keeps sendButton/Mic mounted in place across idle <-> hold-recording <-> staged draft!
                val recSec = (recElapsedMs / 1000L).toInt().coerceAtLeast(0)
                val pulseInf = rememberInfiniteTransition(label = "recPulse")
                val dotAlpha by pulseInf.animateFloat(
                    initialValue = 0.35f, targetValue = 1f,
                    animationSpec = infiniteRepeatable(tween(520), RepeatMode.Reverse),
                    label = "recDotAlpha",
                )
                Row(
                    Modifier.fillMaxWidth().padding(horizontal = 6.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    if (recordingAudio || voiceStagedDraft) {
                        IconButton(
                            onClick = {
                                onCancelRecording()
                            },
                            modifier = Modifier.size(44.dp).ayxLiquidGlassButton(CircleShape),
                        ) {
                            AyxIcon(Icons.Filled.DeleteOutline, Lang.t("Cancel"), tint = Color(0xFFFF5252), modifier = Modifier.size(22.dp))
                        }
                        Box(
                            Modifier.size(9.dp).clip(CircleShape)
                                .background(
                                    if (recordingAudio) Color(0xFFFF3B30).copy(alpha = dotAlpha)
                                    else Color(0xFFF5A623),
                                )
                        )
                        Text(
                            "%d:%02d".format(recSec / 60, recSec % 60),
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold,
                            modifier = Modifier.padding(horizontal = 4.dp),
                        )
                        Row(
                            Modifier.weight(1f).height(26.dp).padding(horizontal = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(2.dp),
                        ) {
                            val bars = if (recLevels.isEmpty()) listOf(0.2f) else recLevels.takeLast(24)
                            bars.forEach { lv ->
                                Box(
                                    Modifier.weight(1f, fill = false)
                                        .width(3.dp)
                                        .height((6f + 20f * lv).dp)
                                        .clip(RoundedCornerShape(2.dp))
                                        .background((if (recordingAudio) Color(0xFFFF3B30) else MaterialTheme.colorScheme.primary).copy(alpha = 0.88f))
                                )
                            }
                        }
                    } else {
                        plusButton()
                        stickerButton()
                        textField(Modifier.weight(1f))
                    }
                    sendButton()
                    if (voiceStagedDraft && !recordingAudio) {
                        FilledIconButton(
                            onClick = {
                                onVoiceDraftStopped()
                                transScope.launch {
                                    val vn = voiceRecorder.stop()
                                    onVoiceDraftSent()
                                    if (vn == null) {
                                        AyxToast.show(ctx, Lang.t("Recording too short"), Toast.LENGTH_SHORT)
                                    } else {
                                        AyxSoundEffects.playSend(ctx)
                                        onSendVoiceNote(vn)
                                        scrollChatToBottom()
                                    }
                                }
                            },
                            modifier = Modifier.size(46.dp).ayxLiquidGlassButton(CircleShape, AYX_GREEN),
                            colors = IconButtonDefaults.filledIconButtonColors(
                                containerColor = if (AyxNaviSettings.liquidGlass.value) Color.Transparent else AYX_GREEN,
                                contentColor = Color.White,
                            ),
                        ) {
                            AyxIcon(Icons.AutoMirrored.Filled.Send, Lang.t("Send"), tint = Color.White, modifier = Modifier.size(22.dp))
                        }
                    }
                }
            }
}

@Composable
internal fun ChatDetailStickerDrawer(
    ctx: Context,
    visible: Boolean,
    rows: List<GatewayClient.Msg>,
    globalStickerMessages: List<GatewayClient.Msg>,
    replyToId: String?,
    onSendStickerWebP: (ByteArray, Boolean, String?) -> Unit,
    onClearReply: () -> Unit,
    scrollChatToBottom: () -> Unit,
    onAddCustom: () -> Unit,
    onPickTelegramZip: () -> Unit,
    onClose: () -> Unit,
) {
        AnimatedVisibility(
            visible = visible,
            enter = fadeIn(tween(150)) + expandVertically(tween(200)),
            exit = fadeOut(tween(120)) + shrinkVertically(tween(180)),
        ) {
            StickerPickerDrawer(
                chatMessages = rows,
                globalStickerMessages = globalStickerMessages,
                onSendWebP = { bytes, isAnim, recTok ->
                    val qId = replyToId
                    onSendStickerWebP(bytes, isAnim, qId)
                    onClearReply()
                    if (!recTok.isNullOrBlank()) StickerStore.recordRecent(ctx, recTok)
                    scrollChatToBottom()
                },
                onAddCustom = onAddCustom,
                onPickTelegramZip = onPickTelegramZip,
                onClose = { onClose() },
                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
            )
        }
}

@Composable
internal fun ChatDetailSendDialogs(
    ctx: Context,
    chat: String,
    input: String,
    replyTo: GatewayClient.Msg?,
    freezeLastSeenOn: Boolean,
    showSendOptions: Boolean,
    showAiEditor: Boolean,
    onClearDraft: () -> Unit,
    onApplyAiText: (String) -> Unit,
    onSendImOnline: (String, String) -> Unit,
    onOpenAiSettings: () -> Unit,
    onShowAiEditor: (Boolean) -> Unit,
    onDismissSendOptions: () -> Unit,
) {
    if (showSendOptions) {
        SendActionLongPressDialog(
            freezeLastSeenOn = freezeLastSeenOn,
            onSchedule = {
                val text = input.trim()
                val quoted = replyTo?.id ?: ""
                pickScheduleDateTime(ctx) { at ->
                    ScheduledSend.scheduleMessage(ctx, chat, text, quoted, at)
                    onClearDraft()
                    AyxToast.show(ctx, Lang.f("Scheduled for %s", ScheduledSend.formatAt(at)), Toast.LENGTH_LONG)
                }
            },
            onSendWhenOnline = {
                val text = input.trim()
                val quoted = replyTo?.id ?: ""
                if (text.isNotEmpty()) {
                    PendingOnlineSendStore.add(ctx, chat, text, quoted)
                    onClearDraft()
                    AyxToast.show(ctx, Lang.t("Queued — will send automatically when contact comes online"), Toast.LENGTH_LONG)
                }
            },
            onSendImOnline = {
                val text = input.trim()
                val quoted = replyTo?.id ?: ""
                if (text.isNotEmpty()) {
                    onSendImOnline(text, quoted)
                    onClearDraft()
                }
            },
            onAiEditor = { onShowAiEditor(true) },
            onDismiss = { onDismissSendOptions() },
        )
    }
    if (showAiEditor) {
        AiEditorDialog(
            initialText = input.trim(),
            onApply = onApplyAiText,
            onOpenAiSettings = onOpenAiSettings,
            onDismiss = { onShowAiEditor(false) },
        )
    }
}
