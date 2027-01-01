package ayx.whatsapp

import ayx.whatsapp.ui.ayxDialogAlpha
import android.content.Context
import android.net.Uri
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.ui.zIndex
import android.provider.Settings
import java.io.File
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.foundation.Canvas
import androidx.compose.animation.expandVertically
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.flow.first
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.Group
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Block
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Crop
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Wallpaper
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.Checklist
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.automirrored.filled.Reply
import androidx.compose.material.icons.filled.Storage
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.Translate
import androidx.compose.material.icons.filled.NotificationsOff
import androidx.compose.material.icons.filled.PersonAdd
import androidx.compose.material.icons.filled.InsertDriveFile
import androidx.compose.material.icons.filled.Link
import androidx.compose.material.icons.filled.Phone
import android.content.Intent
import android.provider.ContactsContract
import androidx.compose.material.icons.filled.Chat
import androidx.compose.material.icons.filled.PlayArrow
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
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.foundation.basicMarquee
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext


/** Pending scheduled messages/statuses with cancel (long-press send on an empty box). */
@Composable
internal fun ScheduledListDialog(onDismiss: () -> Unit) {
    val ctx = LocalContext.current
    var items by remember { mutableStateOf(ScheduledSend.pending(ctx)) }
    var onlineItems by remember { mutableStateOf(PendingOnlineSendStore.list(ctx)) }
    AlertDialog(tonalElevation = 0.dp,
        onDismissRequest = onDismiss,
        containerColor = dialogBg().copy(alpha = ayxDialogAlpha()),
        shape = uiShapeFor(24),
        title = { Text(Lang.t("Scheduled")) },
        text = {
            if (items.isEmpty() && onlineItems.isEmpty()) {
                Text(Lang.t("Nothing scheduled. Type a message and long-press the send button for Schedule, Send when online, or AI Editor."))
            } else {
                Column(Modifier.verticalScroll(rememberScrollState())) {
                    onlineItems.forEach { oItem ->
                        Row(Modifier.fillMaxWidth().padding(vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                            Column(Modifier.weight(1f)) {
                                Text(oItem.text.take(60), style = MaterialTheme.typography.bodyMedium, maxLines = 2, overflow = TextOverflow.Ellipsis)
                                Text(Lang.t("Waiting until contact comes online"), style = MaterialTheme.typography.bodySmall, color = AYX_GREEN)
                            }
                            TextButton(onClick = {
                                PendingOnlineSendStore.remove(ctx, oItem.id)
                                onlineItems = PendingOnlineSendStore.list(ctx)
                            }) { Text(Lang.t("Cancel")) }
                        }
                    }
                    items.forEach { item ->
                        Row(Modifier.fillMaxWidth().padding(vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                            Column(Modifier.weight(1f)) {
                                Text(
                                    if (item.kind == ScheduledSend.Kind.MESSAGE) item.text.take(60)
                                    else Lang.t("Status") + if (item.caption.isNotBlank()) ": " + item.caption.take(40) else "",
                                    style = MaterialTheme.typography.bodyMedium, maxLines = 2,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                Text(ScheduledSend.formatAt(item.at), style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            TextButton(onClick = {
                                ScheduledSend.cancel(ctx, item.id)
                                items = ScheduledSend.pending(ctx)
                            }) { Text(Lang.t("Cancel")) }
                        }
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text(Lang.t("Close")) } },
    )
}


// First-time language picker for message translation — saved as the default
@Composable
internal fun TranslateLangDialog(onDismiss: () -> Unit, onPick: (String) -> Unit) {
    val langs = MessageTranslator.popular
    Dialog(onDismissRequest = onDismiss) {
        StyledSurface(shape = uiShapeFor(24), color = dialogBg(), tonalElevation = 0.dp, shadowElevation = 0.dp,
            modifier = Modifier.fillMaxWidth().fillMaxHeight(0.82f)) {
            Column(Modifier.padding(vertical = 8.dp)) {
                Text(Lang.t("Translate messages to…"), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(start = 18.dp, end = 18.dp, top = 10.dp))
                Text(Lang.t("Saved as your default - change it later in Settings > UI > Translate Message. No API key; model (~30 MB) downloads once."), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(start = 18.dp, end = 18.dp, bottom = 8.dp))
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.3f))
                LazyColumn(Modifier.weight(1f)) {
                    items(langs) { l ->
                        Row(Modifier.fillMaxWidth().clickable { onPick(l) }.padding(horizontal = 18.dp, vertical = 13.dp), verticalAlignment = Alignment.CenterVertically) {
                            AyxIcon(Icons.Filled.Translate, null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(20.dp))
                            Spacer(Modifier.width(16.dp))
                            Text(l, style = MaterialTheme.typography.bodyLarge)
                        }
                    }
                }
            }
        }
    }
}


// App font picker — each name rendered in its own font; tap to apply app-wide
@Composable
private fun FontPickerDialog(ctx: Context, current: String, onDismiss: () -> Unit, onPick: (String) -> Unit) {
    Dialog(onDismissRequest = onDismiss) {
        StyledSurface(shape = uiShapeFor(24), color = dialogBg(), tonalElevation = 0.dp, shadowElevation = 0.dp,
            modifier = Modifier.fillMaxWidth().fillMaxHeight(0.8f)) {
            Column(Modifier.padding(vertical = 8.dp)) {
                Text(Lang.t("App font"), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(horizontal = 18.dp, vertical = 10.dp))
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.3f))
                LazyColumn(Modifier.weight(1f)) {
                    items(FontStore.fonts.keys.toList()) { name ->
                        val fam = FontStore.family(ctx, name)
                        Row(Modifier.fillMaxWidth().clickable { onPick(name) }.padding(horizontal = 18.dp, vertical = 14.dp), verticalAlignment = Alignment.CenterVertically) {
                            Text(name, Modifier.weight(1f), fontFamily = fam, style = MaterialTheme.typography.bodyLarge)
                            if (name == current) AyxIcon(Icons.Filled.CheckCircle, "selected", tint = AYX_GREEN)
                        }
                    }
                }
            }
        }
    }
}


// ===== Message long-press action sheet: iOS frosted reactions + actions with right-aligned icons =====
@Composable
internal fun MessageActionSheet(
    m: GatewayClient.Msg,
    anchor: androidx.compose.ui.geometry.Rect? = null,
    isPinned: Boolean = false,
    isFavSticker: Boolean = false,
    onToggleFavSticker: (() -> Unit)? = null,
    previewCache: MutableMap<String, ImageBitmap?>? = null,
    onDismiss: () -> Unit,
    onReact: (String) -> Unit,
    onPinToggle: () -> Unit,
    onEdit: () -> Unit,
    onInfo: () -> Unit,
    onReply: () -> Unit,
    onForward: () -> Unit,
    onCopy: () -> Unit,
    onSelect: () -> Unit,
    onDeleteEveryone: () -> Unit,
    onDeleteMe: () -> Unit,
    // Translate on/off (Raju order): text message par menu me auto add.
    onTranslate: (() -> Unit)? = null,
    translateOn: Boolean = false,
) {
    val dark = MaterialTheme.colorScheme.surface.luminance() < 0.5f
    val spec = bubbleSpec(m.fromMe, dark)
    val ctx = LocalContext.current
    val mediaName = m.mediaName
    LaunchedEffect(mediaName) {
        if (mediaName != null && previewCache != null && !previewCache.containsKey(mediaName)) {
            putPreview(previewCache, mediaName, loadPreview(ctx, m))
        }
    }
    val copyPreview = (mediaName?.let { previewCache?.get(it) }) ?: remember(m.thumb) { decodeThumb(m.thumb) }
    val stickerLocalFile = remember(mediaName) {
        if (m.mediaType == "sticker" && mediaName != null) StatusMediaCache.fileFor(ctx, mediaName).takeIf { it.isFile && it.length() > 0L }
        else null
    }
    val showMedia = (copyPreview != null || stickerLocalFile != null) && m.mediaType != null && m.mediaType != "audio" && !m.deleted

    val canEdit = m.fromMe && m.text.isNotBlank() && !m.deleted
    val canCopy = m.text.isNotBlank() && !m.deleted
    val actions = buildList {
        if (onToggleFavSticker != null) {
            add(IosMenuAction(if (isFavSticker) "Remove sticker" else "Save sticker", IosGlyph.SAVE, onClick = onToggleFavSticker))
        }
        if (!m.deleted) add(IosMenuAction("Reply", IosGlyph.REPLY, onClick = onReply))
        if (!m.deleted) add(IosMenuAction(if (isPinned) "Unpin" else "Pin", if (isPinned) IosGlyph.UNPIN else IosGlyph.PIN, onClick = onPinToggle))
        if (!m.deleted) add(IosMenuAction("Forward", IosGlyph.FORWARD, onClick = onForward))
        if (canCopy) add(IosMenuAction("Copy", IosGlyph.COPY, onClick = onCopy))
        if (onTranslate != null && m.text.isNotBlank() && !m.deleted) add(
            IosMenuAction(
                if (translateOn) "Translate off" else "Translate",
                IosGlyph.VIEW,
                accentTint = if (translateOn) AYX_GREEN else null,
                materialIcon = Icons.Filled.Translate,
                onClick = onTranslate,
            )
        )
        if (canEdit) add(IosMenuAction("Edit", IosGlyph.EDIT, onClick = onEdit))
        add(IosMenuAction("Select", IosGlyph.SELECT, onClick = onSelect))
        add(IosMenuAction("Message info", IosGlyph.INFO, onClick = onInfo))
        if (m.fromMe && !m.deleted) add(IosMenuAction("Delete for everyone", IosGlyph.DELETE, destructive = true, onClick = onDeleteEveryone))
        add(IosMenuAction("Delete for me", IosGlyph.DELETE, destructive = true, onClick = onDeleteMe))
    }

    // iOS message menu (plugin wala): chat message long-press pe hamesha
    // yahi dikhta hai — reaction pill upar, message float, Liquid Glass
    // menu neeche. Purana plain centered style message pe remove hai;
    // Appearance Long press setting home/status ko control karti hai.
    IosContextOverlay(
        anchor = anchor,
        anchored = anchor != null,
        pluginStyle = true,
        alignEnd = m.fromMe,
        headerLabel = fmt(m.ts).ifBlank { null },
        actions = actions,
        onDismiss = onDismiss,
        menuWidth = 238.dp,
        showTopPill = !m.deleted,
        topPill = { _ ->
            IosQuickReactionCapsule(
                selectedEmoji = m.reaction,
                onReact = onReact,
            )
        },
        preview = { _ ->
            if (m.mediaType == "sticker" && !m.deleted && showMedia) {
                Box(Modifier.size(164.dp), contentAlignment = Alignment.Center) {
                    AnimatedStickerImage(file = stickerLocalFile, fallbackBitmap = copyPreview, modifier = Modifier.fillMaxSize())
                }
            } else Surface(color = spec.first, shape = spec.third, shadowElevation = 0.dp, modifier = Modifier.widthIn(max = 300.dp)) {
                Column(Modifier.clip(spec.third)) {
                    // Video long-press: image jaisa preview, auto loop play.
                    if (m.mediaType == "video" && !m.deleted && mediaName != null) {
                        Box(Modifier.width(260.dp).heightIn(min = 180.dp, max = 320.dp).background(Color.Black)) {
                            if (copyPreview != null) Image(copyPreview, null, Modifier.matchParentSize(), contentScale = ContentScale.Crop)
                            ExoVideoPlayer(
                                uri = Uri.parse(StatusMediaCache.localUri(ctx, mediaName) ?: GatewayClient.mediaUrl(mediaName)),
                                headers = buildMap { GatewayAuth.token()?.let { put("X-Api-Token", it) } },
                                modifier = Modifier.matchParentSize(),
                                autoPlay = true,
                                looping = true,
                            )
                        }
                    } else if (showMedia) {
                        Image(copyPreview!!, "message media", Modifier.widthIn(min = 200.dp, max = 300.dp).heightIn(max = 260.dp), contentScale = ContentScale.Crop)
                    }
                    // Voice note long-press: [audio] nahi, play wala preview.
                    if (m.mediaType == "audio" && !m.deleted) {
                        Column(Modifier.widthIn(min = 240.dp, max = 300.dp).padding(horizontal = 12.dp, vertical = 10.dp)) {
                            Text(Lang.t("Voice note"), color = spec.second, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold)
                            if (mediaName != null) AudioPlayer(GatewayClient.mediaUrl(mediaName), spec.second)
                        }
                    }
                    val preview = when {
                        m.deleted -> "This message was deleted"
                        m.text.isNotBlank() -> m.text
                        showMedia || m.mediaType == "audio" || m.mediaType == "video" -> ""
                        m.mediaType == "sticker" -> "Sticker"
                        m.mediaType == "image" -> "Photo"
                        m.mediaType == "document" -> "Document"
                        m.mediaType != null -> m.mediaType.replaceFirstChar { it.uppercase() }
                        else -> ""
                    }
                    if (preview.isNotBlank()) {
                        Text(
                            preview,
                            color = spec.second,
                            style = MaterialTheme.typography.bodyLarge,
                            maxLines = 10,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                        )
                    }
                }
            }
        },
    )
}


// ===== Polished edit dialog: icon, prefilled, char counter, clear, disabled-when-unchanged =====
@Composable
internal fun EditMessageDialog(m: GatewayClient.Msg, onDismiss: () -> Unit, onSave: (String) -> Unit) {
    var newText by remember(m.id) { mutableStateOf(m.text) }
    AlertDialog(tonalElevation = 0.dp, 
        onDismissRequest = onDismiss,
        containerColor = dialogBg(),
        shape = uiShapeFor(24),
        icon = { AyxIcon(Icons.Filled.Edit, null, tint = AYX_GREEN) },
        title = { Text(Lang.t("Edit message")) },
        text = {
            Column {
                OutlinedTextField(
                    newText, { newText = it }, modifier = Modifier.fillMaxWidth(),
                    placeholder = { Text(Lang.t("Message")) }, shape = uiShapeFor(14), maxLines = 6,
                    trailingIcon = { if (newText.isNotEmpty()) IconButton(onClick = { newText = "" }) { AyxIcon(Icons.Filled.Clear, "clear") } }
                )
                Text(Lang.f("%s chars", newText.length), style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.align(Alignment.End).padding(top = 4.dp, end = 4.dp))
            }
        },
        confirmButton = { TextButton(onClick = { onSave(newText.trim()) }, enabled = newText.isNotBlank() && newText.trim() != m.text) { Text(Lang.t("Save changes"), color = AYX_GREEN) } },
        dismissButton = { TextButton(onClick = onDismiss) { Text(Lang.t("Cancel")) } }
    )
}


// ===== Message info: timestamp + delivery/read state =====
@Composable
internal fun MessageInfoDialog(m: GatewayClient.Msg, onDismiss: () -> Unit) {
    val statusText = when {
        !m.fromMe -> Lang.t("Received")
        m.status >= 4 -> Lang.t("Read")
        m.status == 3 -> Lang.t("Delivered")
        m.status == 2 -> Lang.t("Sent")
        else -> Lang.t("Pending")
    }
    // Original app dialog style: round glass box, app spacing, theme button.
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
                            .background(AYX_GREEN.copy(alpha = 0.16f)),
                        contentAlignment = Alignment.Center,
                    ) { AyxIcon(Icons.Filled.Info, null, tint = AYX_GREEN) }
                    Spacer(Modifier.width(12.dp))
                    Text(
                        Lang.t("Message info"),
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                    )
                }
                Spacer(Modifier.height(16.dp))
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    InfoRow("Direction", if (m.fromMe) "Sent by you" else "Received")
                    InfoRow("Status", statusText)
                    InfoRow("Time", fmt(m.ts))
                    if (m.edited) InfoRow("Edited", "Yes")
                    if (m.forwarded) InfoRow("Forwarded", "Yes")
                    m.mediaType?.let { InfoRow("Type", it) }
                }
                Spacer(Modifier.height(20.dp))
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                    FilledTonalButton(onClick = onDismiss) { Text(Lang.t("Close")) }
                }
            }
        }
    }
}


@Composable
private fun InfoRow(k: String, v: String) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        Text(k, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(v, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium)
    }
}


// v184 (user): small rounded semi-transparent pill behind DP + name +
// menu ONLY — back arrow stays outside the pill. Replaces the v183
// fully-transparent strip per the user's newest spec (OFF = v183 look).
/**
 * Chat header (v185): NO back arrow — the rounded pill spans the full
 * strip to the LEFT EDGE, wrapping ONLY the profile picture, name and
 * three-dot menu. Pill = dark translucent surface whose alpha comes
 * from the "Chat header blur" setting (ChatStyle.headerAlpha(), driven
 * by headerBlurDp: higher blur = more see-through), rounded shape
 * uiShapeFor(24), NO border, NO shadow. Exiting a chat relies on the
 * system back gesture/button (the screen-level BackHandler already
 * closes the chat). Notifications / bubbles / status bar are never
 * inside the pill and are not moved by this change. Toggleable via the
 * "Header pill" Settings row (ChatStyle.headerPillEnabled, default ON);
 * OFF removes the pill background (v183 transparent appearance).
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
internal fun ChatGlassHeader(
    jid: String,
    name: String,
    presence: GatewayClient.Presence?,
    dpCache: MutableMap<String, ImageBitmap?>,
    isBlocked: Boolean,
    onBack: () -> Unit,
    onEdit: () -> Unit,
    onWallpaper: () -> Unit,
    onBlock: () -> Unit,
    onUnblock: () -> Unit,
    onAvatarClick: () -> Unit,
    /** v163: opens the chat/group info page (name column + menu → Info). */
    onInfo: () -> Unit = {},
    /** Opens the in-chat message search bar (state hoisted to the parent). */
    onSearch: () -> Unit = {},
    onJumpPinned: (String) -> Unit = {},
    /** U2: >0 while messages are selected — the 3-dot menu is REPLACED by delete + select-all. */
    selCount: Int = 0,
    onExitSel: () -> Unit = {},
    onDeleteSel: () -> Unit = {},
    onSelectAll: () -> Unit = {},
    onHeaderHeightPx: (Int) -> Unit = {},
) {
    val dark = MaterialTheme.colorScheme.surface.luminance() < 0.5f
    val onBar = AyxCustomThemeStore.headerTextColorOrNull() ?: MaterialTheme.colorScheme.onSurface
    var menu by remember { mutableStateOf(false) }
    val pillOn = ChatStyle.headerPillEnabled.value
    val pillShape = uiShapeFor(24)
    val pillBg = (AyxCustomThemeStore.headerColorOrNull() ?: MaterialTheme.colorScheme.surface).copy(alpha = ChatStyle.headerAlpha())

    val pinned = PinnedStore.pinnedMessages(jid)
    var activePinIdx by remember(jid) { mutableStateOf(0) }
    var showPinnedSheet by remember(jid) { mutableStateOf(false) }
    LaunchedEffect(pinned.size) {
        if (activePinIdx >= pinned.size) activePinIdx = 0
    }

    val roundChatHdr = AyxUiPrefs.roundActiveFor("chat")
    // Image 1 & 2: edge-to-edge solid dark top frame wrapping status bar, header, and pinned bar.
    Column(
        Modifier
            .fillMaxWidth()
            .onGloballyPositioned { onHeaderHeightPx(it.size.height) }
            .then(if (roundChatHdr) Modifier.background(AyxUiPrefs.frameBg(dark)) else Modifier.ayxHeaderOffBand())
            .statusBarsPadding()
            .padding(start = 4.dp, end = 8.dp, top = if (roundChatHdr) 4.dp else 8.dp, bottom = if (roundChatHdr) 8.dp else 6.dp)
    ) {
    Box(Modifier.fillMaxWidth()) {
        Row(Modifier.padding(start = 2.dp, end = 2.dp, top = 5.dp, bottom = 5.dp), verticalAlignment = Alignment.CenterVertically) {
            if (selCount > 0) {
                if (AyxHeaderSettings.floating.value) {
                    AyxGlassCircle(onClick = onExitSel) { AyxIcon(Icons.Filled.Close, "Cancel", tint = onBar) }
                    Spacer(Modifier.width(8.dp))
                    Box(Modifier.weight(1f).height(44.dp).ayxGlass(RoundedCornerShape(24.dp)).padding(horizontal = 14.dp), contentAlignment = Alignment.CenterStart) {
                        Text(Lang.t("%1\$d selected").format(selCount), maxLines = 1, fontWeight = FontWeight.Bold, color = onBar,
                            style = MaterialTheme.typography.titleMedium)
                    }
                    Spacer(Modifier.width(8.dp))
                    AyxGlassCircle(onClick = onSelectAll) { AyxIcon(Icons.Filled.Checklist, "Select all", tint = onBar) }
                    Spacer(Modifier.width(8.dp))
                    AyxGlassCircle(onClick = onDeleteSel) { AyxIcon(Icons.Filled.Delete, "Delete", tint = AYX_RED) }
                } else {
                    IconButton(onClick = onExitSel) { AyxIcon(Icons.Filled.Close, "Cancel", tint = onBar) }
                    Text(Lang.t("%1\$d selected").format(selCount), maxLines = 1, fontWeight = FontWeight.Bold, color = onBar,
                        style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f).padding(start = 4.dp))
                    IconButton(onClick = onSelectAll) { AyxIcon(Icons.Filled.Checklist, "Select all", tint = onBar) }
                    IconButton(onClick = onDeleteSel) { AyxIcon(Icons.Filled.Delete, "Delete", tint = AYX_RED) }
                }
            } else {
                if (AyxUiPrefs.roundActiveFor("chat")) {
                    // Exact Image 1 & 2 edge-to-edge header inside solid black frame.
                    Row(
                        Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 2.dp, vertical = 2.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        IconButton(onClick = onBack) { AyxIcon(Icons.AutoMirrored.Filled.ArrowBack, "back", tint = onBar) }
                        Box(Modifier.clip(CircleShape).clickable { onAvatarClick() }) { Avatar(jid, name, dpCache, 38.dp, CircleShape) }
                        Spacer(Modifier.width(10.dp))
                        Column(Modifier.weight(1f).clickable { onInfo() }) {
                            val pres = presence?.let { pr -> when (pr.state) { "composing" -> "typing..."; "recording" -> "recording..."; else -> if (pr.online) "online" else if (pr.lastSeen > 0) "last seen " + fmt(pr.lastSeen * 1000) else "" } } ?: ""
                            val presColor = if (presence?.state == "composing" || presence?.state == "recording" || presence?.online == true) AYX_GREEN else onBar.copy(alpha = 0.70f)
                            Text(name, maxLines = 1, fontWeight = FontWeight.Bold, color = onBar,
                                style = MaterialTheme.typography.titleMedium, modifier = Modifier.basicMarquee())
                            if (AyxUiPrefs.showHeaderSubtitle.value && pres.isNotEmpty()) {
                                Text(pres, style = MaterialTheme.typography.labelSmall, color = presColor, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            }
                        }
                        Box {
                            IconButton(onClick = { menu = true }) { AyxIcon(Icons.Filled.MoreVert, "menu", tint = onBar) }
                            DropdownMenu(
                                expanded = menu,
                                onDismissRequest = { menu = false },
                                shape = RoundedCornerShape(18.dp),
                                containerColor = Color(0xDC242329),
                                tonalElevation = 0.dp,
                                shadowElevation = 10.dp,
                                border = BorderStroke(0.8.dp, Color.White.copy(alpha = 0.14f)),
                            ) {
                                DropdownMenuItem(text = { Text(Lang.t("Info"), color = Color.White, fontWeight = FontWeight.Medium) }, leadingIcon = { Icon(Icons.Filled.Info, null, tint = Color.White.copy(alpha = 0.88f), modifier = Modifier.size(20.dp)) }, onClick = { menu = false; onInfo() })
                                DropdownMenuItem(text = { Text(Lang.t("Search"), color = Color.White, fontWeight = FontWeight.Medium) }, leadingIcon = { Icon(Icons.Filled.Search, null, tint = Color.White.copy(alpha = 0.88f), modifier = Modifier.size(20.dp)) }, onClick = { menu = false; onSearch() })
                                DropdownMenuItem(text = { Text(Lang.t("Set name"), color = Color.White, fontWeight = FontWeight.Medium) }, leadingIcon = { Icon(Icons.Filled.Edit, null, tint = Color.White.copy(alpha = 0.88f), modifier = Modifier.size(20.dp)) }, onClick = { menu = false; onEdit() })
                                DropdownMenuItem(text = { Text(Lang.t("Change wallpaper"), color = Color.White, fontWeight = FontWeight.Medium) }, leadingIcon = { Icon(Icons.Filled.Wallpaper, null, tint = Color.White.copy(alpha = 0.88f), modifier = Modifier.size(20.dp)) }, onClick = { menu = false; onWallpaper() })
                                if (!isBlocked) DropdownMenuItem(text = { Text(Lang.t("Block contact"), color = Color(0xFFFF6961), fontWeight = FontWeight.Medium) }, leadingIcon = { Icon(Icons.Filled.Block, null, tint = Color(0xFFFF6961), modifier = Modifier.size(20.dp)) }, onClick = { menu = false; onBlock() })
                                else DropdownMenuItem(text = { Text(Lang.t("Unblock contact"), color = AYX_GREEN, fontWeight = FontWeight.Medium) }, leadingIcon = { Icon(Icons.Filled.CheckCircle, null, tint = AYX_GREEN, modifier = Modifier.size(20.dp)) }, onClick = { menu = false; onUnblock() })
                            }
                        }
                    }
                } else if (AyxHeaderSettings.floating.value) {
                    // v310: floating glass chat header — back | avatar+name pill | menu.
                    AyxGlassCircle(onClick = onBack) { AyxIcon(Icons.AutoMirrored.Filled.ArrowBack, "back", tint = onBar) }
                    Spacer(Modifier.width(8.dp))
                    Row(Modifier.weight(1f).height(44.dp).ayxGlass(RoundedCornerShape(24.dp)).padding(horizontal = 3.dp), verticalAlignment = Alignment.CenterVertically) {
                        Box(Modifier.clip(CircleShape).clickable { onAvatarClick() }) { Avatar(jid, name, dpCache, 38.dp, CircleShape) }
                        Spacer(Modifier.width(8.dp))
                        Column(Modifier.weight(1f).clickable { onInfo() }) {
                                val pres = presence?.let { pr -> when (pr.state) { "composing" -> "typing..."; "recording" -> "recording..."; else -> if (pr.online) "online" else if (pr.lastSeen > 0) "last seen " + fmt(pr.lastSeen * 1000) else "" } } ?: ""
                                val presColor = if (presence?.state == "composing" || presence?.state == "recording" || presence?.online == true) AYX_GREEN else onBar.copy(alpha = 0.72f)
                                Text(name, maxLines = 1, fontWeight = FontWeight.Bold, color = onBar,
                                    style = MaterialTheme.typography.titleMedium, modifier = Modifier.basicMarquee())
                                if (pres.isNotEmpty()) {
                                    Text(pres, style = MaterialTheme.typography.labelSmall, color = presColor, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                }
                            }
                    }
                    Spacer(Modifier.width(8.dp))
                    Box {
                        AyxGlassCircle(onClick = { menu = true }) { AyxIcon(Icons.Filled.MoreVert, "menu", tint = onBar) }
                        DropdownMenu(
                            expanded = menu,
                            onDismissRequest = { menu = false },
                            shape = RoundedCornerShape(18.dp),
                            containerColor = Color(0xDC242329),
                            tonalElevation = 0.dp,
                            shadowElevation = 10.dp,
                            border = BorderStroke(0.8.dp, Color.White.copy(alpha = 0.14f)),
                        ) {
                            DropdownMenuItem(text = { Text(Lang.t("Info"), color = Color.White, fontWeight = FontWeight.Medium) }, leadingIcon = { Icon(Icons.Filled.Info, null, tint = Color.White.copy(alpha = 0.88f), modifier = Modifier.size(20.dp)) }, onClick = { menu = false; onInfo() })
                            DropdownMenuItem(text = { Text(Lang.t("Search"), color = Color.White, fontWeight = FontWeight.Medium) }, leadingIcon = { Icon(Icons.Filled.Search, null, tint = Color.White.copy(alpha = 0.88f), modifier = Modifier.size(20.dp)) }, onClick = { menu = false; onSearch() })
                            DropdownMenuItem(text = { Text(Lang.t("Set name"), color = Color.White, fontWeight = FontWeight.Medium) }, leadingIcon = { Icon(Icons.Filled.Edit, null, tint = Color.White.copy(alpha = 0.88f), modifier = Modifier.size(20.dp)) }, onClick = { menu = false; onEdit() })
                            DropdownMenuItem(text = { Text(Lang.t("Change wallpaper"), color = Color.White, fontWeight = FontWeight.Medium) }, leadingIcon = { Icon(Icons.Filled.Wallpaper, null, tint = Color.White.copy(alpha = 0.88f), modifier = Modifier.size(20.dp)) }, onClick = { menu = false; onWallpaper() })
                            if (!isBlocked) DropdownMenuItem(text = { Text(Lang.t("Block contact"), color = Color(0xFFFF6961), fontWeight = FontWeight.Medium) }, leadingIcon = { Icon(Icons.Filled.Block, null, tint = Color(0xFFFF6961), modifier = Modifier.size(20.dp)) }, onClick = { menu = false; onBlock() })
                            else DropdownMenuItem(text = { Text(Lang.t("Unblock contact"), color = AYX_GREEN, fontWeight = FontWeight.Medium) }, leadingIcon = { Icon(Icons.Filled.CheckCircle, null, tint = AYX_GREEN, modifier = Modifier.size(20.dp)) }, onClick = { menu = false; onUnblock() })
                        }
                    }
                } else if (pillOn) {
                    val chatPillMod = if (AyxNaviSettings.liquidGlass.value) Modifier.weight(1f).ayxGlass(pillShape)
                    else Modifier.weight(1f).clip(pillShape).background(pillBg).border(BorderStroke(1.dp, onBar.copy(alpha = 0.20f)), pillShape)
                    Box(chatPillMod) {
                        Row(Modifier.padding(start = 2.dp, end = 2.dp, top = 5.dp, bottom = 5.dp), verticalAlignment = Alignment.CenterVertically) {
                            IconButton(onClick = onBack) { AyxIcon(Icons.AutoMirrored.Filled.ArrowBack, "back", tint = onBar) }
                            Box(Modifier.clip(CircleShape).clickable { onAvatarClick() }) { Avatar(jid, name, dpCache, 38.dp, CircleShape) }
                            Spacer(Modifier.width(10.dp))
                            Column(Modifier.weight(1f).clickable { onInfo() }) {
                                val pres = presence?.let { pr -> when (pr.state) { "composing" -> "typing..."; "recording" -> "recording..."; else -> if (pr.online) "online" else if (pr.lastSeen > 0) "last seen " + fmt(pr.lastSeen * 1000) else "" } } ?: ""
                                val presColor = if (presence?.state == "composing" || presence?.state == "recording" || presence?.online == true) AYX_GREEN else onBar.copy(alpha = 0.72f)
                                Text(name, maxLines = 1, fontWeight = FontWeight.Bold, color = onBar,
                                    style = MaterialTheme.typography.titleMedium, modifier = Modifier.basicMarquee())
                                if (pres.isNotEmpty()) {
                                    Text(pres, style = MaterialTheme.typography.labelSmall, color = presColor, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                }
                            }
                            Box {
                                IconButton(onClick = { menu = true }) { AyxIcon(Icons.Filled.MoreVert, "menu", tint = onBar) }
                                DropdownMenu(expanded = menu, onDismissRequest = { menu = false }, shape = RoundedCornerShape(18.dp), containerColor = Color(0xDC242329), tonalElevation = 0.dp, shadowElevation = 10.dp, border = BorderStroke(0.8.dp, Color.White.copy(alpha = 0.14f))) {
                                    DropdownMenuItem(text = { Text(Lang.t("Info"), color = Color.White, fontWeight = FontWeight.Medium) }, leadingIcon = { Icon(Icons.Filled.Info, null, tint = Color.White.copy(alpha = 0.88f), modifier = Modifier.size(20.dp)) }, onClick = { menu = false; onInfo() })
                                    DropdownMenuItem(text = { Text(Lang.t("Search"), color = Color.White, fontWeight = FontWeight.Medium) }, leadingIcon = { Icon(Icons.Filled.Search, null, tint = Color.White.copy(alpha = 0.88f), modifier = Modifier.size(20.dp)) }, onClick = { menu = false; onSearch() })
                                    DropdownMenuItem(text = { Text(Lang.t("Set name"), color = Color.White, fontWeight = FontWeight.Medium) }, leadingIcon = { Icon(Icons.Filled.Edit, null, tint = Color.White.copy(alpha = 0.88f), modifier = Modifier.size(20.dp)) }, onClick = { menu = false; onEdit() })
                                    DropdownMenuItem(text = { Text(Lang.t("Change wallpaper"), color = Color.White, fontWeight = FontWeight.Medium) }, leadingIcon = { Icon(Icons.Filled.Wallpaper, null, tint = Color.White.copy(alpha = 0.88f), modifier = Modifier.size(20.dp)) }, onClick = { menu = false; onWallpaper() })
                                    if (!isBlocked) DropdownMenuItem(text = { Text(Lang.t("Block contact"), color = Color(0xFFFF6961), fontWeight = FontWeight.Medium) }, leadingIcon = { Icon(Icons.Filled.Block, null, tint = Color(0xFFFF6961), modifier = Modifier.size(20.dp)) }, onClick = { menu = false; onBlock() })
                                    else DropdownMenuItem(text = { Text(Lang.t("Unblock contact"), color = AYX_GREEN, fontWeight = FontWeight.Medium) }, leadingIcon = { Icon(Icons.Filled.CheckCircle, null, tint = AYX_GREEN, modifier = Modifier.size(20.dp)) }, onClick = { menu = false; onUnblock() })
                                }
                            }
                        }
                    }
                } else {
                    Box(Modifier.clip(CircleShape).clickable { onAvatarClick() }) { Avatar(jid, name, dpCache, 38.dp, CircleShape) }
                    Spacer(Modifier.width(10.dp))
                    Column(Modifier.weight(1f).clickable { onInfo() }) {
                        // v279: presence next to the name, same line (see pill branch above).
                        val pres = presence?.let { pr -> when (pr.state) { "composing" -> "typing..."; "recording" -> "recording..."; else -> if (pr.online) "online" else if (pr.lastSeen > 0) "last seen " + fmt(pr.lastSeen * 1000) else "" } } ?: ""
                        val presColor = if (presence?.state == "composing" || presence?.state == "recording") AYX_GREEN else onBar.copy(alpha = 0.7f)
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(name, maxLines = 1, fontWeight = FontWeight.Bold, color = onBar,
                                style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f, false).basicMarquee())
                            if (pres.isNotEmpty()) {
                                Spacer(Modifier.width(6.dp))
                                Text(pres, style = MaterialTheme.typography.labelSmall, color = presColor, maxLines = 1)
                            }
                        }
                    }
                    Box {
                        IconButton(onClick = { menu = true }) { AyxIcon(Icons.Filled.MoreVert, "menu", tint = onBar) }
                        DropdownMenu(expanded = menu, onDismissRequest = { menu = false }, shape = RoundedCornerShape(18.dp), containerColor = Color(0xDC242329), tonalElevation = 0.dp, shadowElevation = 10.dp, border = BorderStroke(0.8.dp, Color.White.copy(alpha = 0.14f))) {
                            DropdownMenuItem(text = { Text(Lang.t("Info"), color = Color.White, fontWeight = FontWeight.Medium) }, leadingIcon = { Icon(Icons.Filled.Info, null, tint = Color.White.copy(alpha = 0.88f), modifier = Modifier.size(20.dp)) }, onClick = { menu = false; onInfo() })
                            DropdownMenuItem(text = { Text(Lang.t("Search"), color = Color.White, fontWeight = FontWeight.Medium) }, leadingIcon = { Icon(Icons.Filled.Search, null, tint = Color.White.copy(alpha = 0.88f), modifier = Modifier.size(20.dp)) }, onClick = { menu = false; onSearch() })
                            DropdownMenuItem(text = { Text(Lang.t("Set name"), color = Color.White, fontWeight = FontWeight.Medium) }, leadingIcon = { Icon(Icons.Filled.Edit, null, tint = Color.White.copy(alpha = 0.88f), modifier = Modifier.size(20.dp)) }, onClick = { menu = false; onEdit() })
                            DropdownMenuItem(text = { Text(Lang.t("Change wallpaper"), color = Color.White, fontWeight = FontWeight.Medium) }, leadingIcon = { Icon(Icons.Filled.Wallpaper, null, tint = Color.White.copy(alpha = 0.88f), modifier = Modifier.size(20.dp)) }, onClick = { menu = false; onWallpaper() })
                            if (!isBlocked) DropdownMenuItem(text = { Text(Lang.t("Block contact"), color = Color(0xFFFF6961), fontWeight = FontWeight.Medium) }, leadingIcon = { Icon(Icons.Filled.Block, null, tint = Color(0xFFFF6961), modifier = Modifier.size(20.dp)) }, onClick = { menu = false; onBlock() })
                            else DropdownMenuItem(text = { Text(Lang.t("Unblock contact"), color = AYX_GREEN, fontWeight = FontWeight.Medium) }, leadingIcon = { Icon(Icons.Filled.CheckCircle, null, tint = AYX_GREEN, modifier = Modifier.size(20.dp)) }, onClick = { menu = false; onUnblock() })
                        }
                    }
                }
            }
        }
    }
    AnimatedVisibility(
        visible = pinned.isNotEmpty() && selCount == 0,
        enter = fadeIn(tween(180)) + expandVertically(tween(200)),
        exit = fadeOut(tween(150)) + shrinkVertically(tween(180)),
    ) {
        TelegramPinnedBar(
            pinned = pinned,
            activeIndex = activePinIdx,
            onJumpActive = {
                if (pinned.isNotEmpty()) {
                    val idx = activePinIdx.coerceIn(0, pinned.lastIndex)
                    onJumpPinned(pinned[idx].msgId)
                    activePinIdx = (idx + 1) % pinned.size
                }
            },
            onOpenAllPinned = { showPinnedSheet = true },
            modifier = Modifier.padding(start = 4.dp, top = 6.dp),
        )
    }
    }
    if (showPinnedSheet) {
        TelegramPinnedMessagesSheet(
            pinned = pinned,
            onJump = { onJumpPinned(it.msgId) },
            onUnpinOne = { PinnedStore.unpinMessage(jid, it.msgId) },
            onUnpinAll = { PinnedStore.unpinAllMessages(jid) },
            onDismiss = { showPinnedSheet = false },
        )
    }
}


/**
 * v163 — chat / group info page (chat header name tap, or header menu →
 * Info). Shows the chat's identity, its on-device storage, and the
 * per-chat media gallery.
 *
 * MEDIA MODEL (verified in code): every downloaded media file lives in
 * the gateway media dir — AppStorage.mediaDir(ctx) = filesDir/media,
 * the same dir NodeRuntime exports as WAGW_MEDIA_DIR — named
 * "<msgId>.<ext>" (Msg.mediaName). The gateway prunes that dir itself
 * (300 MB cap, files older than 25 h), so a message whose file is gone
 * is a NORMAL state here: bubbles fall back to the embedded thumbnail
 * and GET /media/<name> re-downloads on demand. The gallery therefore
 * enumerates the chat's messages (paged via getChatMessages) and keeps
 * mediaType image/video/audio — stickers are EXCLUDED by spec — while
 * storage counts only files that actually exist on disk.
 *
 * "Clear photos & videos" deletes ONLY this chat's image/video files
 * (plus their in-memory previewCache entries). Message records, voice
 * files and sticker files are never touched; cleared bubbles render
 * exactly like pruned/never-downloaded media (thumbnail, re-download
 * on open).
 *
 * MEMBER COUNT (v164): the gateway's /groupname now also returns
 * `participants` (captured from the same groupMetadata call as the
 * subject, cached alongside it). The group subtitle shows
 * "N members" when the count is known and falls back to "Group"
 * when it isn't (0).
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
internal fun ChatInfoSheet(
    jid: String,
    title: String,
    isGroup: Boolean,
    dpCache: MutableMap<String, ImageBitmap?>,
    previewCache: MutableMap<String, ImageBitmap?>,
    onClose: () -> Unit,
    onAvatarClick: () -> Unit,
    onOpenMedia: (GatewayClient.Msg) -> Unit,
    onNotify: (String) -> Unit,
    lastStatus: String = "",
    allChats: List<GatewayClient.ChatInfo> = emptyList(),
    onOpenChat: (String) -> Unit = {},
) {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    val mutePrefs = remember { ctx.getSharedPreferences("ayx_muted_chats_v1", Context.MODE_PRIVATE) }
    var isMuted by remember(jid) { mutableStateOf(mutePrefs.getBoolean(jid, false)) }
    var allMsgs by remember(jid) { mutableStateOf<List<GatewayClient.Msg>>(emptyList()) }
    var loading by remember(jid) { mutableStateOf(true) }
    var reloadTick by remember(jid) { mutableStateOf(0) }
    var pvFileCount by remember(jid) { mutableStateOf(0) }
    var pvBytes by remember(jid) { mutableStateOf(0L) }
    var activeTab by remember(jid) { mutableStateOf("media") } // "media" | "docs" | "links" | "groups"
    var menuOpen by remember(jid) { mutableStateOf(false) }
    var confirmClear by remember(jid) { mutableStateOf(false) }
    var confirmDeleteContact by remember(jid) { mutableStateOf(false) }
    var memberCount by remember(jid) { mutableStateOf(0) }

    LaunchedEffect(jid) {
        if (isGroup) memberCount = runCatching { GatewayClient.getGroupMemberCount(jid) }.getOrDefault(0)
    }

    LaunchedEffect(jid, reloadTick) {
        loading = true
        val acc = ArrayList<GatewayClient.Msg>()
        withContext(Dispatchers.IO) {
            var before = 0L
            while (true) {
                val page = runCatching { GatewayClient.getChatMessages(jid, before, 500) }.getOrDefault(emptyList())
                if (page.isEmpty()) break
                acc += page
                if (page.size < 500 || acc.size >= 4000) break
                val nb = page.minOf { it.ts }
                if (nb <= 0L || nb == before) break
                before = nb
            }
        }
        allMsgs = acc.filter { !it.deleted }.sortedByDescending { it.ts }
        val dir = AppStorage.mediaDir(ctx)
        withContext(Dispatchers.IO) {
            var c = 0; var b = 0L
            for (m in allMsgs) {
                val mn = m.mediaName ?: continue
                if (m.mediaType != "image" && m.mediaType != "video") continue
                val f = File(dir, mn)
                if (f.exists()) { c++; b += f.length() }
            }
            pvFileCount = c; pvBytes = b
        }
        loading = false
    }

    val pv = remember(allMsgs) {
        allMsgs.filter { it.mediaName != null && (it.mediaType == "image" || it.mediaType == "video") }
            .distinctBy { it.mediaName }
    }
    val docs = remember(allMsgs) {
        allMsgs.filter { it.mediaName != null && (it.mediaType == "document" || it.mediaType == "audio") }
            .distinctBy { it.mediaName }
    }
    val links = remember(allMsgs) {
        val urlRe = Regex("""https?://[^\s<>"]+""", RegexOption.IGNORE_CASE)
        allMsgs.flatMap { m -> urlRe.findAll(m.text).map { it.value } }.distinct().take(60)
    }
    // Sirf common groups (main + ye contact dono joined), saare mere
    // groups nahi. Gateway se participant match karke aata hai.
    var groupsList by remember(jid) { mutableStateOf<List<Pair<String, String>>>(emptyList()) }
    var groupsLoading by remember(jid) { mutableStateOf(!isGroup) }
    LaunchedEffect(jid) {
        if (!isGroup) {
            groupsList = runCatching { GatewayClient.getCommonGroups(jid) }.getOrDefault(emptyList())
            groupsLoading = false
        }
    }
    val savedInPhone = remember(jid) { !isGroup && ContactStore.isDeviceSaved(jid) }
    val clipboard = LocalClipboardManager.current

    val phoneRaw = if (!isGroup && jid.endsWith("@s.whatsapp.net")) "+" + jid.substringBefore("@").substringBefore(":") else ""
    val statusLine = when {
        isGroup -> if (memberCount > 0) "$memberCount members" else "Group"
        lastStatus.isNotBlank() && lastStatus != phoneRaw -> lastStatus
        else -> ""
    }

    fun toggleMute() {
        val next = !isMuted
        isMuted = next
        mutePrefs.edit().putBoolean(jid, next).apply()
        onNotify(if (next) Lang.t("Notifications muted") else Lang.t("Notifications enabled"))
    }

    fun openAddContact() {
        val digits = jid.substringBefore("@").substringBefore(":").filter { it.isDigit() }
        val intent = Intent(ContactsContract.Intents.Insert.ACTION).apply {
            type = ContactsContract.RawContacts.CONTENT_TYPE
            if (digits.isNotEmpty()) putExtra(ContactsContract.Intents.Insert.PHONE, "+$digits")
            putExtra(ContactsContract.Intents.Insert.NAME, title)
        }
        runCatching { ctx.startActivity(intent) }.onFailure {
            onNotify(Lang.t("Could not open contacts app"))
        }
    }

    val doClear: () -> Unit = {
        scope.launch {
            val dir = AppStorage.mediaDir(ctx)
            var n = 0; var freed = 0L
            val names = ArrayList<String>()
            withContext(Dispatchers.IO) {
                for (m in pv) {
                    val name = m.mediaName ?: continue
                    val f = File(dir, name)
                    if (f.exists()) {
                        val len = f.length()
                        if (f.delete()) { n++; freed += len; names.add(name) }
                    }
                }
            }
            names.forEach { previewCache.remove(it) }
            confirmClear = false
            onNotify("Cleared $n photos & videos · ${AppStorage.fmtSize(freed)} freed")
            reloadTick++
        }
    }

    val dark = MaterialTheme.colorScheme.surface.luminance() < 0.5f
    val cardBg = if (dark) Color(0xFF1A1C22) else MaterialTheme.colorScheme.surfaceContainer

    Box(Modifier.fillMaxSize().zIndex(50f).background(if (dark) Color(0xFF0E1014) else MaterialTheme.colorScheme.background).pointerInput(Unit) { detectTapGestures { } }) {
        LazyColumn(Modifier.fillMaxSize().statusBarsPadding()) {
            // Minimal top bar: back arrow + overflow menu (Clear photos / Delete contact)
            item(key = "pi_top") {
                Row(Modifier.fillMaxWidth().padding(horizontal = 6.dp, vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                    IconButton(onClick = onClose) { AyxIcon(Icons.AutoMirrored.Filled.ArrowBack, "back") }
                    Spacer(Modifier.weight(1f))
                    Box {
                        IconButton(onClick = { menuOpen = true }) { AyxIcon(Icons.Filled.MoreVert, "more") }
                        DropdownMenu(expanded = menuOpen, onDismissRequest = { menuOpen = false }, shape = RoundedCornerShape(18.dp), containerColor = dialogBg()) {
                            DropdownMenuItem(
                                text = { Text(Lang.t("Clear photos & videos")) },
                                leadingIcon = { AyxIcon(Icons.Filled.Storage, null) },
                                enabled = pvFileCount > 0,
                                onClick = { menuOpen = false; confirmClear = true },
                            )
                            if (!isGroup && savedInPhone) {
                                DropdownMenuItem(
                                    text = { Text(Lang.t("Delete contact"), color = AYX_RED) },
                                    leadingIcon = { AyxIcon(Icons.Filled.Delete, null, tint = AYX_RED) },
                                    onClick = { menuOpen = false; confirmDeleteContact = true },
                                )
                            }
                        }
                    }
                }
            }
            // Centered circular avatar + name + last seen status (Image 5)
            item(key = "pi_hero") {
                Column(Modifier.fillMaxWidth().padding(horizontal = 24.dp, vertical = 6.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                    Box(Modifier.clip(CircleShape).clickable { onAvatarClick() }) { Avatar(jid, title, dpCache, 98.dp, CircleShape) }
                    Spacer(Modifier.height(14.dp))
                    Text(
                        Lang.t(title), style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center,
                        modifier = Modifier.combinedClickable(onClick = {}, onLongClick = {
                            clipboard.setText(AnnotatedString(title)); onNotify(Lang.t("Name copied"))
                        }),
                    )
                    if (statusLine.isNotEmpty()) {
                        Spacer(Modifier.height(3.dp))
                        Text(
                            Lang.t(statusLine),
                            style = MaterialTheme.typography.bodyMedium,
                            color = if (statusLine.equals("online", ignoreCase = true)) AYX_GREEN else MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
            // 3 Action Tiles: Message · Mute · Add contact (NO Call, NO Video!)
            item(key = "pi_actions") {
                Row(
                    Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 14.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    @Composable
                    fun ActionTile(icon: androidx.compose.ui.graphics.vector.ImageVector, label: String, active: Boolean = false, onClick: () -> Unit) {
                        Surface(
                            onClick = onClick,
                            shape = RoundedCornerShape(20.dp),
                            color = if (active) MaterialTheme.colorScheme.primary.copy(alpha = 0.18f) else cardBg,
                            modifier = Modifier.weight(1f).height(58.dp),
                        ) {
                            Row(
                                Modifier.fillMaxSize().padding(horizontal = 12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                AyxSettingsIconBadge(icon, ayxShapeForKey(label), ayxToneForKey(label), size = 36.dp)
                                Text(
                                    Lang.t(label),
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.SemiBold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    color = if (active) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
                                )
                            }
                        }
                    }
                    ActionTile(Icons.Filled.Chat, "Message", onClick = onClose)
                    ActionTile(if (isMuted) Icons.Filled.NotificationsOff else Icons.Filled.Notifications, if (isMuted) "Unmute" else "Mute", active = isMuted, onClick = { toggleMute() })
                    if (!isGroup && !savedInPhone) {
                        ActionTile(Icons.Filled.PersonAdd, "Add contact", onClick = { openAddContact() })
                    }
                }
            }
            // Phone / Number info card (NO join date!)
            if (phoneRaw.isNotBlank()) {
                item(key = "pi_phone") {
                    Surface(
                        shape = RoundedCornerShape(22.dp),
                        color = cardBg,
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp)
                            .combinedClickable(onClick = {}, onLongClick = {
                                clipboard.setText(AnnotatedString(phoneRaw)); onNotify(Lang.t("Number copied"))
                            }),
                    ) {
                        Row(Modifier.padding(horizontal = 16.dp, vertical = 14.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                            AyxSettingsIconBadge(Icons.Filled.Phone, ayxShapeForKey("Phone"), ayxToneForKey("Phone"), size = 44.dp)
                            Column {
                                Text(phoneRaw, style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.Medium)
                                Text(Lang.t("Phone"), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                    }
                }
            }
            // Notifications card (live mute toggle)
            item(key = "pi_notif") {
                Surface(
                    onClick = { toggleMute() },
                    shape = RoundedCornerShape(22.dp),
                    color = cardBg,
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp),
                ) {
                    Row(Modifier.padding(horizontal = 16.dp, vertical = 14.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                        AyxSettingsIconBadge(if (isMuted) Icons.Filled.NotificationsOff else Icons.Filled.Notifications, ayxShapeForKey("Notifications"), ayxToneForKey("Notifications"), size = 44.dp)
                        Column(Modifier.weight(1f)) {
                            Text(Lang.t("Notifications"), style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.Medium)
                            Text(if (isMuted) Lang.t("Muted") else Lang.t("Enabled"), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }
            }
            // Segmented pill tabs: Media | Docs | Links | Groups (Image 5!)
            item(key = "pi_tabs") {
                Row(
                    Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 14.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    listOf("media" to "Media", "docs" to "Docs", "links" to "Links", "groups" to "Groups").forEach { (id, lbl) ->
                        val sel = activeTab == id
                        Surface(
                            onClick = { activeTab = id },
                            shape = CircleShape,
                            color = if (sel) MaterialTheme.colorScheme.surfaceContainerHighest else Color.Transparent,
                        ) {
                            Text(
                                Lang.t(lbl),
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = if (sel) FontWeight.SemiBold else FontWeight.Normal,
                                color = if (sel) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(horizontal = 16.dp, vertical = 9.dp),
                            )
                        }
                    }
                }
            }
            if (loading) {
                item(key = "pi_loading") {
                    Box(Modifier.fillMaxWidth().padding(42.dp), contentAlignment = Alignment.Center) { CircularProgressIndicator() }
                }
            } else {
                when (activeTab) {
                    "media" -> {
                        if (pv.isEmpty()) {
                            item(key = "pi_empty_media") {
                                ProfileEmptyState(Icons.Filled.Image, "No media to show", "Share photos and videos in this chat and access them on any of your devices.")
                            }
                        } else {
                            items(pv.chunked(3), key = { row -> "pm_${row.first().mediaName}" }) { rowMsgs ->
                                Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 2.dp), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                    for (m in rowMsgs) InfoGalleryCell(m, previewCache, Modifier.weight(1f)) { onOpenMedia(m) }
                                    repeat(3 - rowMsgs.size) { Spacer(Modifier.weight(1f)) }
                                }
                            }
                        }
                    }
                    "docs" -> {
                        if (docs.isEmpty()) {
                            item(key = "pi_empty_docs") {
                                ProfileEmptyState(Icons.Filled.InsertDriveFile, "No documents yet", "Shared files and voice notes will appear here.")
                            }
                        } else {
                            items(docs, key = { "pd_${it.mediaName}" }) { m ->
                                Surface(shape = RoundedCornerShape(16.dp), color = cardBg, modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp)) {
                                    if (m.mediaType == "audio" && m.mediaName != null) {
                                        Row(Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                                            Box(Modifier.weight(1f)) { AudioPlayer(GatewayClient.mediaUrl(m.mediaName), MaterialTheme.colorScheme.onSurface) }
                                            Spacer(Modifier.width(8.dp))
                                            Text(fmt(m.ts), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                        }
                                    } else {
                                        Row(Modifier.padding(12.dp).clickable { onOpenMedia(m) }, verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                            AyxIcon(Icons.Filled.InsertDriveFile, null, modifier = Modifier.size(22.dp))
                                            Text(m.text.ifBlank { m.mediaName ?: "Document" }, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
                                            Text(fmt(m.ts), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                        }
                                    }
                                }
                            }
                        }
                    }
                    "links" -> {
                        if (links.isEmpty()) {
                            item(key = "pi_empty_links") {
                                ProfileEmptyState(Icons.Filled.Link, "No links yet", "Links shared in this conversation will appear here.")
                            }
                        } else {
                            items(links, key = { "pl_$it" }) { url ->
                                Surface(
                                    onClick = { runCatching { ctx.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url))) } },
                                    shape = RoundedCornerShape(16.dp),
                                    color = cardBg,
                                    modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp),
                                ) {
                                    Row(Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                        AyxIcon(Icons.Filled.Link, null, tint = MaterialTheme.colorScheme.primary)
                                        Text(url, maxLines = 2, overflow = TextOverflow.Ellipsis, style = MaterialTheme.typography.bodySmall)
                                    }
                                }
                            }
                        }
                    }
                    "groups" -> {
                        if (groupsLoading) {
                            item(key = "pi_groups_loading") {
                                Box(Modifier.fillMaxWidth().padding(42.dp), contentAlignment = Alignment.Center) { CircularProgressIndicator() }
                            }
                        } else if (groupsList.isEmpty()) {
                            item(key = "pi_empty_groups") {
                                ProfileEmptyState(Icons.Filled.Group, "No common groups", "Groups where both of you are members appear here.")
                            }
                        } else {
                            items(groupsList, key = { "pg_${it.first}" }) { g ->
                                Surface(
                                    onClick = { onClose(); onOpenChat(g.first) },
                                    shape = RoundedCornerShape(22.dp),
                                    color = cardBg,
                                    modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp),
                                ) {
                                    Row(Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                                        Avatar(g.first, g.second, dpCache, 44.dp, CircleShape)
                                        Text(g.second, maxLines = 1, overflow = TextOverflow.Ellipsis, style = MaterialTheme.typography.bodyLarge)
                                    }
                                }
                            }
                        }
                    }
                }
            }
            item(key = "pi_bot") { Spacer(Modifier.height(36.dp)) }
        }
    }
    if (confirmClear) {
        AlertDialog(
            tonalElevation = 0.dp,
            onDismissRequest = { confirmClear = false },
            containerColor = dialogBg(),
            shape = uiShapeFor(24),
            title = { Text(Lang.t("Clear photos & videos?")) },
            text = { Text(Lang.f("Delete %s photos & videos (%s) saved for this chat? Messages, voice notes and stickers are not touched. Deleted media can be downloaded again from the chat.", pvFileCount, AppStorage.fmtSize(pvBytes))) },
            confirmButton = { TextButton(onClick = doClear) { Text(Lang.t("Clear")) } },
            dismissButton = { TextButton(onClick = { confirmClear = false }) { Text(Lang.t("Cancel")) } },
        )
    }
    if (confirmDeleteContact) {
        AlertDialog(
            tonalElevation = 0.dp,
            onDismissRequest = { confirmDeleteContact = false },
            containerColor = dialogBg(),
            shape = uiShapeFor(24),
            title = { Text(Lang.t("Delete contact?")) },
            text = { Text(Lang.t("Removes this contact and its chat from your WhatsApp and from this app.")) },
            confirmButton = {
                TextButton(onClick = {
                    confirmDeleteContact = false
                    scope.launch {
                        GatewayClient.deleteContact(jid)
                        GatewayClient.deleteChat(jid)
                        ContactStore.remove(jid)
                        DeletedMsgs.clearChat(ctx, jid)
                        onNotify("Contact deleted")
                        onClose()
                    }
                }) { Text(Lang.t("Delete"), color = AYX_RED) }
            },
            dismissButton = { TextButton(onClick = { confirmDeleteContact = false }) { Text(Lang.t("Cancel")) } },
        )
    }
}

@Composable
private fun ProfileEmptyState(icon: androidx.compose.ui.graphics.vector.ImageVector, title: String, subtitle: String) {
    Column(
        Modifier.fillMaxWidth().padding(horizontal = 32.dp, vertical = 42.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        AyxSettingsIconBadge(icon = icon, badgeShape = AyxBadgeShape.COOKIE_12, tone = 2, size = 96.dp)
        Text(Lang.t(title), style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center)
        Text(Lang.t(subtitle), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = TextAlign.Center)
    }
}


/** One photo/video tile of the info page gallery: same preview pipeline
 * as chat bubbles (shared previewCache, embedded-thumb fallback); video
 * tiles carry a play badge. Tapping opens the parent media viewer. */
@Composable
private fun InfoGalleryCell(m: GatewayClient.Msg, previewCache: MutableMap<String, ImageBitmap?>, modifier: Modifier = Modifier, onClick: () -> Unit) {
    val ctx = LocalContext.current
    val name = m.mediaName ?: return
    var bmp by remember(name) { mutableStateOf(previewCache[name] ?: decodeThumb(m.thumb)) }
    LaunchedEffect(name) {
        if (!previewCache.containsKey(name)) {
            val p = loadPreview(ctx, m)
            if (p != null) { putPreview(previewCache, name, p); bmp = p }
        }
    }
    Box(modifier.aspectRatio(1f).clip(uiShapeFor(8)).background(MaterialTheme.colorScheme.surfaceVariant).clickable { onClick() }) {
        if (bmp != null) Image(bmp!!, null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
        if (m.mediaType == "video") {
            Box(Modifier.align(Alignment.BottomStart).padding(4.dp).size(20.dp).clip(CircleShape).background(Color.Black.copy(alpha = 0.55f)), contentAlignment = Alignment.Center) {
                AyxIcon(Icons.Filled.PlayArrow, "video", tint = Color.White, modifier = Modifier.size(14.dp))
            }
        }
    }
}


/**
 * v163 — "Wavy" voice-note progress line (Settings → Appearance →
 * Voice note style): the status styles' Wavy renderer adapted to the
 * bubble — a faint full wave in the unplayed tint, the bright wave in
 * the played tint up to the progress point, same continuous
 * clock-driven phase and animated fill edge as WavyProgress. Playback
 * is untouched; this only draws the line.
 */
@Composable
internal fun VoiceNoteWave(progress: Float, tint: Color, modifier: Modifier = Modifier, playing: Boolean = false) {
    var phase by remember { mutableFloatStateOf(0f) }
    LaunchedEffect(playing) {
        if (!playing) return@LaunchedEffect
        var lastNs = 0L
        while (playing) {
            androidx.compose.runtime.withFrameNanos { now ->
                if (lastNs != 0L) {
                    val dt = ((now - lastNs) / 1_000_000_000f).coerceIn(0f, 0.05f)
                    phase = (phase + dt * 3.4f) % 6.28318f
                }
                lastNs = now
            }
        }
    }
    val animFrac by animateFloatAsState(progress.coerceIn(0f, 1f), animationSpec = tween(90, easing = LinearEasing), label = "voicewavefrac")
    val wave = remember { Path() }
    Canvas(modifier) {
        val w = size.width
        val midY = size.height / 2f
        val amp = size.height * 0.30f
        val waveLen = 34.dp.toPx().coerceAtLeast(1f)
        val trackW = 2.dp.toPx()
        fun yAt(x: Float): Float = midY + amp * kotlin.math.sin((x / waveLen) * 6.28318f + phase)
        fun buildWave(x0: Float, x1: Float) {
            wave.rewind()
            var x = x0
            wave.moveTo(x, yAt(x))
            while (x < x1) {
                x = minOf(x + waveLen / 24f, x1)
                wave.lineTo(x, yAt(x))
            }
        }
        // faint full wave track (unplayed)
        buildWave(0f, w)
        drawPath(wave, tint.copy(alpha = 0.32f), style = Stroke(width = trackW, cap = StrokeCap.Round))
        if (animFrac > 0f || playing) {
            val fx = (animFrac * w).coerceIn(0f, w)
            if (fx > 0f) {
                buildWave(0f, fx)
                drawPath(wave, tint, style = Stroke(width = 2.5.dp.toPx(), cap = StrokeCap.Round))
            }
            drawCircle(
                color = tint,
                radius = 3.8.dp.toPx(),
                center = androidx.compose.ui.geometry.Offset(fx, yAt(fx)),
            )
        }
    }
}
