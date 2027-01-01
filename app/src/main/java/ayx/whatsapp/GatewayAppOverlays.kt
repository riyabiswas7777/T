package ayx.whatsapp

import ayx.whatsapp.ui.UiAnimationSettings
import ayx.whatsapp.ui.ayxDialogAlpha
import ayx.whatsapp.ui.ayxTransitionFor
import ayx.whatsapp.ui.safeBlur
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.ui.zIndex
import android.net.Uri
import android.provider.Settings
import android.widget.Toast
import android.util.Base64
import java.io.FileOutputStream
import java.io.File
import androidx.activity.compose.BackHandler
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.clickable
import androidx.activity.result.PickVisualMediaRequest
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.togetherWith
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.flow.first
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.foundation.layout.offset
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.unit.IntOffset
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Group
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Animation
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.automirrored.filled.Reply
import androidx.compose.material.icons.filled.TextFields
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONObject

@OptIn(ExperimentalMaterial3Api::class, ExperimentalFoundationApi::class)
@Composable
internal fun GatewayAppState.GatewayAppOverlays() {
    LaunchedEffect(toast) { if (toast != null) { delay(2500); toast = null } }

    BackHandler(enabled = mediaViewer != null || infoChat != null || openChat != null || storyView != null || screen == "settings" || screen == "newchat" || screen == "profile" || screen == "ayxupdates" || (screen == "chats" && chatsPage == settingsPageIdx && AyxNaviSettings.naviStyle.value == "new")) {
        when {
            mediaViewer != null -> mediaViewer = null
            infoChat != null -> infoChat = null
            openChat != null && chatSelMode -> exitChatSel()
            openChat != null -> openChat = null
            storyView != null -> { storyView = null; storyStatusId = null }
            screen == "settings" && settingsPage != "home" -> {
                val parent = settingsParent(settingsPage)
                if (parent == "home" && AyxNaviSettings.naviStyle.value == "new") {
                    settingsPage = "home"
                    chatsPage = settingsPageIdx
                    homePagerPosition.floatValue = settingsPageIdx.toFloat()
                    screen = "chats"
                } else {
                    settingsPage = parent
                }
            }
            screen == "chats" && chatsPage == settingsPageIdx && AyxNaviSettings.naviStyle.value == "new" -> {
                chatsPage = preSettingsTab.coerceIn(0, statusPageIdx)
            }
            screen == "newchat" && newChatSearchMode -> {
                newChatSearchMode = false
                newChatSearchQuery = ""
            }
            else -> screen = "chats"
        }
    }


    pendingStatus?.let { ps ->
        StatusDraftExtras.recentChats = remember(chats, messages) {
            val seen = HashSet<String>()
            val out = ArrayList<Pair<String, String>>()
            for (c in chats) {
                val j = c.jid
                if (j.endsWith("@s.whatsapp.net") && seen.add(j)) {
                    val label = SetName.get(j) ?: ContactStore.nameFor(j) ?: c.name.ifBlank { j.substringBefore("@") }
                    out.add(j to label)
                }
            }
            for (m in messages) {
                val j = m.chat
                if (j.endsWith("@s.whatsapp.net") && seen.add(j)) {
                    val label = SetName.get(j) ?: ContactStore.nameFor(j) ?: m.name.ifBlank { j.substringBefore("@") }
                    out.add(j to label)
                }
            }
            out
        }
        StatusEditor(ps.first, ps.second, deviceContacts, dpCache, onUpload = { caption, audience, jids, song, tStart, tEnd, lyrics, lyricY, lyricScale, animStyle, romanize, editedBytes, vTrimStart, vTrimEnd, videoMuted, mediaUri, mediaType, lyricsOff, scheduleAt ->
            val u = mediaUri
            val t = mediaType
            val isScheduled = scheduleAt > 0L
            pendingStatus = null
            statusReturnToPicker = false
            // Only show active upload progress overlay for immediate uploads — NOT local scheduling!
            if (!isScheduled) statusUploading = true
            // 'all' audience: send to every WhatsApp contact on the device so distribution never depends on
            // the gateway's accumulated contact list (which can be empty after a fresh link / clear data).
            val recipients: List<String> = if (audience == "all") deviceContacts.map { c -> c.number + "@s.whatsapp.net" } else jids
            if (u == null) { notify(Lang.t("Add a photo or video first")) } else {
                if (!isScheduled) NodeService.setUploadingStatus(ctx.applicationContext, true)
                NodeService.bgScope.launch {
                try {
                    val vTrimActive = t == "video" && vTrimEnd > vTrimStart && vTrimEnd > 0L
                    if (song == null) {
                        if (t == "image") {
                            // AI-edited bytes win over the raw file — what you see is what posts.
                            val rawBytes = editedBytes ?: withContext(Dispatchers.IO) { ctx.contentResolver.openInputStream(u)?.use { it.readBytes() } }
                            // Stock WhatsApp renders non-JPEG status photos as broken — re-encode losslessly (q100).
                            val bytes = if (rawBytes != null && !isJpeg(rawBytes)) {
                                withContext(Dispatchers.IO) { convertToJpeg(rawBytes) } ?: rawBytes
                            } else rawBytes
                            if (bytes != null) {
                                notify(Lang.t("Uploading status…"))
                                val imgFile = withContext(Dispatchers.IO) {
                                    runCatching {
                                        File(ctx.cacheDir, "stimg_${System.currentTimeMillis()}.jpg").also { it.writeBytes(bytes) }
                                    }.getOrNull()
                                }
                                val thumbB64 = withContext(Dispatchers.IO) { makeMicroJpegThumbB64(bytes) }
                                val res = if (scheduleAt > 0L) {
                                    // Scheduled status: bake is done, copy the
                                    // final file into the schedule store; the
                                    // worker uploads it at the picked time.
                                    val src = imgFile?.takeIf { it.exists() } ?: withContext(Dispatchers.IO) {
                                        runCatching { File(ctx.cacheDir, "stimg_${System.currentTimeMillis()}.jpg").also { it.writeBytes(bytes) } }.getOrNull()
                                    }
                                    val item = src?.let { ScheduledSend.scheduleStatusFile(ctx, it, t, caption, audience, recipients, "", "", scheduleAt) }
                                    if (src != null) runCatching { src.delete() }
                                    (item != null) to if (item != null) Lang.f("Status scheduled for %s", ScheduledSend.formatAt(scheduleAt)) else Lang.t("Could not schedule status")
                                } else if (imgFile != null && imgFile.exists()) {
                                    GatewayClient.postStatusFile(t, imgFile, caption, audience, recipients, thumbB64 = thumbB64)
                                } else {
                                    GatewayClient.postStatusBytes(t, bytes, caption, audience, recipients)
                                }
                                if (!res.first && imgFile != null) runCatching { imgFile.delete() }
                                notify((if (res.first) "✅ " else "❌ ") + res.second)
                                if (res.first) { delay(1200); statuses = StatusData.merge(GatewayClient.getStatuses()) }
                            }
                        } else {
                            // Video, no song: trim + mute apply for real (no re-encode, sample copy).
                            // V1: NEVER silently skip — every failure path notifies the user explicitly.
                            // OOM fix: stream the video FILE — never readBytes() a whole
                            // video into RAM (a ~96 MB file OOMed the 256 MB heap).
                            val videoFile: java.io.File? = withContext(Dispatchers.IO) {
                                try {
                                    if (vTrimActive || videoMuted) {
                                        val trimmed = File(ctx.cacheDir, "vtrim_${System.currentTimeMillis()}.mp4")
                                        val ok = MediaTools.trimVideoAudio(ctx, u, trimmed, vTrimStart, vTrimEnd, !videoMuted)
                                        if (ok) {
                                            // MediaMuxer writes moov at the END; stock WhatsApp needs it
                                            // at the FRONT (faststart) or the video shows as broken.
                                            val fast = File(ctx.cacheDir, "vfast_${System.currentTimeMillis()}.mp4")
                                            val final = if (MediaTools.faststart(trimmed, fast) && MediaTools.isValidMp4(fast)) {
                                                runCatching { trimmed.delete() }
                                                fast
                                            } else {
                                                runCatching { fast.delete() }
                                                trimmed
                                            }
                                            if (!final.exists() || final.length() == 0L) {
                                                withContext(Dispatchers.Main) { notify(Lang.t("❌ Video processing produced an empty file")) }
                                                null
                                            } else final
                                        }
                                        else {
                                            withContext(Dispatchers.Main) { notify(Lang.t("Video trim failed — posting original")) }
                                            copyUriToTempFile(ctx, u)
                                                ?: run { withContext(Dispatchers.Main) { notify(Lang.t("❌ Could not read video file")) }; null }
                                        }
                                    } else {
                                        copyUriToTempFile(ctx, u)
                                            ?: run { withContext(Dispatchers.Main) { notify(Lang.t("❌ Could not read video file (permission lost?)")) }; null }
                                    }
                                } catch (e: Exception) {
                                    withContext(Dispatchers.Main) { notify(Lang.t("❌ Video read failed: ") + (e.message ?: Lang.t("unknown error"))) }
                                    null
                                }
                            }
                            if (videoFile != null && videoFile.exists() && videoFile.length() > 0L) {
                                if (scheduleAt > 0L) {
                                    val item = ScheduledSend.scheduleStatusFile(ctx, videoFile, t, caption, audience, recipients, "", "", scheduleAt)
                                    runCatching { videoFile.delete() }
                                    notify(if (item != null) "✅ " + Lang.f("Status scheduled for %s", ScheduledSend.formatAt(scheduleAt)) else "❌ " + Lang.t("Could not schedule status"))
                                } else { notify(Lang.t("Uploading status…")); val res = GatewayClient.postStatusFile(t, videoFile, caption, audience, recipients); notify((if (res.first) "✅ " else "❌ ") + res.second); if (res.first) { delay(1200); statuses = StatusData.merge(GatewayClient.getStatuses()) } }
                            }
                            else if (videoFile != null) notify(Lang.t("❌ Video file is empty"))
                        }
                    } else {
                        notify(Lang.t("Creating status video…"))
                        // v146: every bake step used to collapse into one
                        // vague "video processing failed" toast — the user
                        // could never tell WHAT failed. Track the stage so
                        // the failure toast names it.
                        var bakeFail = "❌ Video processing failed"
                        val finalMp4 = withContext(Dispatchers.IO) {
                            val dir = ctx.cacheDir
                            val stamp = System.currentTimeMillis()
                            val vFile = File(dir, "sv_$stamp.mp4")
                            val aFile = File(dir, "ta_$stamp.m4a")
                            val outFile = File(dir, "final_$stamp.mp4")
                            val durMs = (tEnd - tStart).coerceAtLeast(3000L)
                            val lyFetched = if (lyricsOff) emptyList() else if (lyrics.isNotEmpty()) lyrics else getSongLyrics(song, song.durationSec)
                            // Safety net: romanize any Devanagari that slipped through (lyrics are normally romanized at fetch time).
                            val lyRomanized = romanizeLyricPairs(lyFetched)
                            // Hindi (or any) lyrics → English letters when requested.
                            // The FULL list is translated (not a window subset): the
                            // bake now reads the full list against the absolute song
                            // position exactly like the editor preview, so the
                            // indices must stay aligned with it.
                            val ly = if (romanize && lyRomanized.isNotEmpty()) {
                                val rom = runCatching { GatewayClient.translateLines(lyRomanized.map { it.second }, true) }.getOrDefault(lyRomanized.map { it.second })
                                lyRomanized.mapIndexed { i, pr -> pr.first to (rom.getOrNull(i)?.ifBlank { pr.second } ?: pr.second) }
                            } else lyRomanized
                            val vOk = if (t == "image") {
                                // AI-edited photo: render the video from the edited bytes, not the raw file.
                                var imgUri = u!! // u is non-null here: null-checked at `if (u == null)` above, and u is a val
                                var editedTmp: File? = null
                                if (editedBytes != null) {
                                    editedTmp = File(dir, "edited_$stamp.jpg").also { it.writeBytes(editedBytes) }
                                    imgUri = Uri.fromFile(editedTmp)
                                }
                                val ok = MediaTools.photosToVideo(ctx, listOf(imgUri), vFile, durMs, ly, lyricY, lyricScale, animStyle, FontStore.appTypeface(ctx), lyricStartMs = tStart) { }
                                runCatching { editedTmp?.delete() }
                                ok
                            } else if (vTrimActive || videoMuted) {
                                // Video + song: trim / mute the SOURCE video first, then the song audio is muxed on top.
                                val trimmed = File(dir, "vtrim_$stamp.mp4")
                                if (MediaTools.trimVideoAudio(ctx, u, trimmed, vTrimStart, vTrimEnd, !videoMuted)) {
                                    trimmed.inputStream().use { inp -> FileOutputStream(vFile).use { inp.copyTo(it) } }
                                    runCatching { trimmed.delete() }
                                    true
                                } else runCatching { ctx.contentResolver.openInputStream(u)?.use { inp -> FileOutputStream(vFile).use { inp.copyTo(it) } }; true }.getOrDefault(false)
                            } else runCatching { ctx.contentResolver.openInputStream(u)?.use { inp -> FileOutputStream(vFile).use { inp.copyTo(it) } }; true }.getOrDefault(false)
                            if (!vOk) { bakeFail = "❌ Video bake failed (photo/video encode)"; return@withContext null }
                            notify(Lang.t("Preparing audio…"))
                            // song audio; if it fails, fall back to a silent AAC track so the MP4 always has audio (WhatsApp needs it)
                            val resolvedSong = if (song != null && YouTubeMusicClient.isYtMusicUrl(song.url)) {
                                YouTubeMusicClient.resolveSongForUse(ctx, song)
                            } else song
                            val haveSong = resolvedSong != null && MediaTools.downloadAndTrimAudio(resolvedSong.url, aFile, tStart, tEnd) && aFile.length() > 0
                            val audioSrc = if (haveSong) aFile else File(dir, "sil_$stamp.m4a").also { MediaTools.makeSilentAac(durMs, it) }
                            notify(Lang.t("Finalizing video…"))
                            val muxTmp = File(dir, "mux_$stamp.mp4")
                            if (!MediaTools.muxVideoAudio(vFile, audioSrc, muxTmp)) { bakeFail = "❌ Audio mix failed (mux)"; return@withContext null }
                            // move moov atom to front (faststart) so WhatsApp can play it; fall back to raw mux if it fails
                            if (!MediaTools.faststart(muxTmp, outFile)) runCatching { muxTmp.copyTo(outFile, overwrite = true) }
                            if (!MediaTools.isValidMp4(outFile)) { bakeFail = "❌ Baked video came out invalid"; return@withContext null }
                            runCatching { vFile.delete(); aFile.delete(); muxTmp.delete(); File(dir, "sil_$stamp.m4a").delete() }
                            outFile
                        }
                        if (finalMp4 != null && finalMp4.exists() && scheduleAt > 0L) {
                            val item = ScheduledSend.scheduleStatusFile(ctx, finalMp4, "video", caption, audience, recipients, song?.title ?: "", song?.artist ?: "", scheduleAt)
                            runCatching { finalMp4.delete() }
                            notify(if (item != null) "✅ " + Lang.f("Status scheduled for %s", ScheduledSend.formatAt(scheduleAt)) else "❌ " + Lang.t("Could not schedule status"))
                        } else if (finalMp4 != null && finalMp4.exists()) {
                            notify(Lang.t("Uploading…"))
                            // OOM fix: stream the file — never readBytes() a
                            // whole video into RAM (a ~96 MB bake OOMed).
                            val res = withContext(Dispatchers.IO) { GatewayClient.postStatusFile("video", finalMp4, caption, audience, recipients, song?.title ?: "", song?.artist ?: "") }
                            notify((if (res.first) "✅ " else "❌ ") + res.second)
                            runCatching { finalMp4.delete() }
                            if (res.first) { delay(1200); statuses = StatusData.merge(GatewayClient.getStatuses()) }
                        } else notify(bakeFail)
                    }
                } catch (e: Exception) { notify(Lang.t("failed: ") + e.message) }
                finally {
                    statusUploading = false
                    NodeService.setUploadingStatus(ctx.applicationContext, false)
                }
            }
            }
        }, onCancel = { pendingStatus = null; if (statusReturnToPicker) { statusReturnToPicker = false; statusPickerOpen = true } })
    }
    // v280: in-app status media picker (Nagram XF story-gallery style).
    // The system picker stays as the fallback when media access is denied.
    // v281: moved OUT of the pendingStatus?.let above — inside it the sheet
    // only composed when a status was already picked, so the FAB tap (which
    // sets statusPickerOpen while pendingStatus is null) never opened it.
    if (statusPickerOpen) AyxStatusPickerSheet(
        onPick = { uri, type -> statusPickerOpen = false; statusReturnToPicker = true; pendingStatus = uri to type },
        onDismiss = { statusPickerOpen = false },
        onSystemPicker = { statusPickerOpen = false; launchStatusPicker(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageAndVideo)) },
        onCamera = { statusPickerOpen = false; ensureCameraPermission("status") },
    )
    // Chat media add: same WhatsApp-style sheet (Recents grid + preview).
    if (chatMediaPickerOpen) AyxStatusPickerSheet(
        onPick = { uri, _ -> chatMediaPickerOpen = false; stagePicked(listOf(uri)) },
        onDismiss = { chatMediaPickerOpen = false },
        onCamera = { chatMediaPickerOpen = false; ensureCameraPermission("chat") },
        title = "Recents",
        chatMode = true,
    )
    // S5: status upload progress overlay.
    if (statusUploading) {
        Box(Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.6f)), contentAlignment = Alignment.Center) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                CircularProgressIndicator(color = Color.White, modifier = Modifier.size(48.dp))
                Spacer(Modifier.height(12.dp))
                Text(Lang.t("Uploading status…"), color = Color.White, style = MaterialTheme.typography.bodyLarge)
            }
        }
    }

    if (textStatusDlg) {
        var vtext by remember { mutableStateOf("") }
        val bgColors = remember { listOf(0xFF128C7E, 0xFF075E54, 0xFF1F7AEC, 0xFF7E57C2, 0xFFEF5350, 0xFFFF7043, 0xFF5C6BC0, 0xFF26A69A, 0xFF8D6E63, 0xFF000000) }
        var bgIdx by remember { mutableStateOf(0) }
        fun hex(c: Long): String = "#" + (c and 0xFFFFFFL).toString(16).padStart(6, '0').uppercase()
        AlertDialog(tonalElevation = 0.dp, 
            onDismissRequest = { textStatusDlg = false },
            containerColor = dialogBg().copy(alpha = ayxDialogAlpha()),
            shape = uiShapeFor(24),
            icon = { AyxIcon(Icons.Filled.TextFields, null, tint = AYX_GREEN) },
            title = { Text(Lang.t("Text status")) },
            text = {
                Column {
                    // live preview on the chosen background colour
                    Box(Modifier.fillMaxWidth().height(150.dp).clip(uiShapeFor(16)).background(Color(bgColors[bgIdx])), contentAlignment = Alignment.Center) {
                        Text(vtext.ifBlank { Lang.t("Type your status…") }, color = Color.White, textAlign = TextAlign.Center, fontWeight = FontWeight.SemiBold,
                            style = MaterialTheme.typography.titleMedium, maxLines = 6, overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(18.dp))
                    }
                    Spacer(Modifier.height(12.dp))
                    if (TextAnimSettings.enabled.value) {
                        AnimatedOutlinedField(vtext, { vtext = it }, placeholderText = Lang.t(Lang.t("Type your status…")), modifier = Modifier.fillMaxWidth(), shape = uiShapeFor(14), maxLines = 4)
                    } else {
                        OutlinedTextField(vtext, { vtext = it }, placeholder = { Text(Lang.t("Type your status…")) }, modifier = Modifier.fillMaxWidth(), shape = uiShapeFor(14), maxLines = 4)
                    }
                    Spacer(Modifier.height(10.dp))
                    Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        bgColors.forEachIndexed { i, c ->
                            Box(Modifier.size(34.dp).clip(CircleShape).background(Color(c))
                                .border(if (i == bgIdx) 3.dp else 1.dp, if (i == bgIdx) MaterialTheme.colorScheme.primary else Color.White.copy(alpha = 0.35f), CircleShape)
                                .clickable { bgIdx = i })
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(enabled = vtext.isNotBlank(), onClick = {
                    val t = vtext.trim(); textStatusDlg = false
                    if (t.isNotEmpty()) scope.launch {
                        notify(Lang.t("Posting text status…"))
                        val res = GatewayClient.postTextStatus(t, hex(bgColors[bgIdx]), "all", emptyList())
                        notify((if (res.first) "✅ " else "❌ ") + res.second)
                        if (res.first) { delay(1200); statuses = StatusData.merge(GatewayClient.getStatuses()) }
                    }
                }) { Text(Lang.t("Post"), color = AYX_GREEN) }
            },
            dismissButton = { TextButton(onClick = { textStatusDlg = false }) { Text(Lang.t("Cancel")) } }
        )
    }


    // v163: chat/group info page (header name tap / menu → Info). Rendered
    // below the media viewers in z-order so a gallery tap can open the
    // full image/video viewer on top of it, exactly like from a bubble.
    // v165: the sheet lifts itself above the Scaffold via zIndex(50f) in
    // its root (this emission precedes the Scaffold — see ChatInfoSheet).
    AnimatedContent(
        targetState = infoChat,
        transitionSpec = {
            val tx = if (LookFeelStore.disableAnimations.value)
                EnterTransition.None togetherWith ExitTransition.None
            else ayxTransitionFor(
                UiAnimationSettings.animationStyle.value,
                backwards = targetState == null && initialState != null,
            )
            tx.using(SizeTransform(clip = true) { _, _ -> snap() })
        },
        modifier = Modifier.zIndex(50f),
        label = "infoOverlay",
    ) { ij ->
        if (ij != null) {
            val pres = listPresence[ij]
            val pText = when {
                pres?.online == true -> "online"
                (pres?.lastSeen ?: 0L) > 0L -> "seen " + fmt(pres!!.lastSeen)
                else -> ""
            }
            ChatInfoSheet(
                jid = ij,
                title = infoTitle,
                isGroup = ij.endsWith("@g.us"),
                dpCache = dpCache,
                previewCache = previewCache,
                onClose = { infoChat = null },
                onAvatarClick = { dpView = ij },
                onOpenMedia = { openMedia(it) },
                onNotify = { notify(it) },
                lastStatus = pText,
                allChats = chats,
                onOpenChat = { openChat = it },
            )
        }
    }

    // v202: swipeable chat media viewer — left/right swipes through ALL
    // photo+video messages of the chat (oldest first, sent + received).
    // Pinch/pan are kept per page; a horizontal drag swipes the pager ONLY
    // when the current image is at minimum zoom (see pagedViewerGestures) —
    // zoomed-in drags pan the image, like WhatsApp. Back (system / top-bar
    // arrow) closes; single-tap still does nothing (v144 behavior kept).
    mediaViewer?.let { (mediaList, startIdx) ->
        ForceLightSystemBarIcons()
        MediaPagerViewer(
            mediaList = mediaList,
            startIndex = startIdx,
            title = chatTitleOf(messages, mediaList.first().chat),
            previewCache = previewCache,
            onClose = { mediaViewer = null },
            onDownload = { msg -> downloadMedia(scope, ctx, msg) { s -> notify(s) } },
            onShare = { msg -> shareMedia(scope, ctx, msg) { s -> notify(s) } },
            onForward = { msg -> if (msg.id == null) notify(Lang.t("can't forward this")) else { mediaViewer = null; forwardMsg = msg } },
        )
    }
    // Status viewer — wrapped in the chosen page-transition animation so the
    // Animation Style setting visibly applies when opening/closing a status.
    // K: zIndex wrapper — the status overlay must be drawn ABOVE the Scaffold / floating Home-Status bar.
    // State-driven variant (targetState): each animation slot renders the
    // sender OF ITS OWN slot. The old screenKey version read the live
    // storyView in both slots during a transition → two StatusViewers (two
    // video players) stacked, the hidden one playing/ghosting behind.
    val downloadStatusItem: (GatewayClient.StatusItem) -> Unit = { st ->
        val name = st.mediaName
        if (name != null) scope.launch {
            val cachedBytes = runCatching {
                StatusMediaCache.fileFor(ctx, name).takeIf { it.exists() && it.length() > 0L }?.readBytes()
            }.getOrNull()
            val bytes = cachedBytes ?: GatewayClient.mediaBytes(name)
            if (bytes == null) notify(Lang.t("turn on Save media (Settings) to download"))
            else {
                val ok = MediaSaver.save(ctx, bytes, name, st.mediaType ?: "document")
                notify(if (ok) Lang.f("saved to %s folder", APP_NAME) else Lang.t("save failed"))
            }
        }
    }
    val deleteStatusItem: (String) -> Unit = { id ->
        scope.launch {
            // SD1: go through StatusDl (server revoke + local tombstone).
            val (_, msg) = StatusDl.deleteEverywhere(id)
            notify(msg)
            statuses = StatusData.merge(GatewayClient.getStatuses())
        }
    }
    // Only reset swipe offset when OPENING a chat/status — NEVER when closing,
    // otherwise the outgoing slot snaps back to translationX=0 and flashes double-screen!
    LaunchedEffect(openChat) {
        if (openChat != null) {
            chatExitedBySwipe = false
            chatSwipeBack.floatValue = 0f
        }
    }
    LaunchedEffect(storyView) {
        if (storyView != null) {
            statusExitedBySwipe = false
            statusSwipeBack.floatValue = 0f
        }
    }

    // Interactive dim scrim behind StatusViewer during right-swipe-back
    if (storyView != null && !statusExitedBySwipe && statusSwipeBack.floatValue > 0.001f && statusSwipeBack.floatValue < 0.999f) {
        Box(
            Modifier.fillMaxSize().zIndex(99f).graphicsLayer {
                alpha = ((1f - statusSwipeBack.floatValue) * 0.42f).coerceIn(0f, 0.42f)
            }.background(Color.Black),
        )
    }
    Box(Modifier.zIndex(100f)) {
    AnimatedContent(
        targetState = storyView,
        transitionSpec = {
            if (LookFeelStore.disableAnimations.value || (targetState == null && statusExitedBySwipe))
                EnterTransition.None togetherWith ExitTransition.None
            else {
                // Selected Animation Style hi status open/back par bhi
                // (pehle hardcoded scale tha, style badalne par status
                // alag feel hota tha). GPU-only, zero blur realloc lag.
                ayxTransitionFor(
                    UiAnimationSettings.animationStyle.value,
                    backwards = targetState == null && initialState != null,
                ).using(SizeTransform(clip = true) { _, _ -> snap() })
            }
        },
        label = "storyViewerOverlay",
    ) { shownSender ->
        if (shownSender == null) {
            Box(Modifier.fillMaxSize())
        } else {
            val sender = shownSender
            StatusViewer(
                onNotify = ::notify,
                statuses = allStatuses,
                startSender = sender,
                dpCache = dpCache,
                onDownload = downloadStatusItem,
                onDeleteStatus = deleteStatusItem,
                onReply = { senderJid, statusItem, text, complete ->
                    scope.launch {
                        val accepted = when (GatewayClient.sendStatusReply(senderJid, statusItem.id, text, senderJid, statusItem.text, statusItem.mediaType)) {
                            is GatewayClient.SendOutcome.Sent -> { notify(Lang.t("Reply sent")); true }
                            is GatewayClient.SendOutcome.Queued -> {
                                statusItem.id?.let { qid -> SendQueue.enqueue(ctx, senderJid, text, qid) }
                                notify(Lang.t("Reply queued — will send when reconnected"))
                                true
                            }
                            is GatewayClient.SendOutcome.NeedRelogin -> { notify(Lang.t("Session expired — scan QR again")); false }
                        }
                        complete(accepted)
                    }
                },
                onSeen = { st ->
                    // V3: viewing marks the status as READ. The local seen-mark
                    // always applies (app's own "Viewed" bucket); the network
                    // receipt respects the "Hide status view" privacy setting.
                    if (!st.id.isNullOrBlank()) {
                        StatusData.markSeen(st.id)
                        if (st.sender != AyxSync.AYX_ADMIN_SENDER && !(settings.hideStatusRead && (settings.hideStatusAll || settings.hideStatusJids.contains(st.sender)))) {
                            scope.launch { GatewayClient.markStatusRead(st.id!!, st.sender) }
                        }
                    }
                },
                onForwardStatus = { id -> forwardStatusId = id },
                // v282 (Nagram): tap the viewer header opens that person's chat.
                onOpenChat = { jid -> storyView = null; storyStatusId = null; openChat = jid; screen = "chats" },
                onRefreshStatuses = { scope.launch { statuses = StatusData.merge(GatewayClient.getStatuses()) } },
                onOpenAyxChat = { storyView = null; storyStatusId = null; openChat = AyxSync.AYX_ADMIN_SENDER; screen = "chats" },
                onOpenAyxUpdates = { storyView = null; storyStatusId = null; openChat = null; screen = "ayxupdates" },
                onClose = { storyView = null; storyStatusId = null },
                startStatusId = storyStatusId,
                swipeBackProgress = statusSwipeBack,
                onSwipeDismiss = {
                    // Keep statusSwipeBack at 1f so the exiting composition stays fully off-screen!
                    statusSwipeBack.floatValue = 1f
                    statusExitedBySwipe = true
                    storyView = null
                    storyStatusId = null
                },
            )
        }
    }
    }
    LaunchedEffect(toast) {
        val message = toast ?: return@LaunchedEffect
        android.widget.Toast.makeText(ctx.applicationContext, message, android.widget.Toast.LENGTH_SHORT).show()
        toast = null
    }
    if (PartnerTrackerStore.pickerOpen.value) {
        Box(Modifier.fillMaxSize().zIndex(145f)) {
            PartnerContactPickerOverlay(
                initialJids = PartnerTrackerStore.trackedJids.value,
                onDismiss = { PartnerTrackerStore.pickerOpen.value = false },
                onSaveRequest = { sel ->
                    PartnerTrackerStore.pickerOpen.value = false
                    if (sel.toSet() != PartnerTrackerStore.trackedJids.value.toSet()) {
                        PartnerTrackerStore.pendingGateJids.value = sel
                        PartnerTrackerStore.gateRequestSeq.value++
                    } else {
                        AyxToast.show(ctx, Lang.t("Partner selection unchanged"), Toast.LENGTH_SHORT)
                    }
                },
            )
        }
    }
    if (PartnerTrackerStore.gateRequestSeq.value > 0) {
        AudienceAdGateHost(
            feature = "partner_track",
            title = Lang.t("Track my partner"),
            settingName = Lang.t("Track my partner"),
            accentColor = Color(0xFFFF4F81),
            startRequest = PartnerTrackerStore.gateRequestSeq.value,
            onSaveReady = {
                PartnerTrackerStore.saveTrackedJids(ctx, PartnerTrackerStore.pendingGateJids.value)
                PartnerTrackerStore.pendingGateJids.value = emptyList()
                PartnerTrackerStore.gateRequestSeq.value = 0
                AyxToast.show(ctx, Lang.t("Partner tracking saved"), Toast.LENGTH_SHORT)
            },
            onCancelled = {
                PartnerTrackerStore.pendingGateJids.value = emptyList()
                PartnerTrackerStore.gateRequestSeq.value = 0
                AyxToast.show(ctx, Lang.t("Not saved — complete verification to update contacts"), Toast.LENGTH_SHORT)
            },
        )
    }
    if (showMyStatusSheet) {
        MyStatusSheet(
            mine = statuses.filter { it.mine },
            dpCache = dpCache,
            onOpenStatus = { st ->
                storyStatusId = st.id
                storyView = st.sender
            },
            onAddStatus = {
                ensureContacts()
                statusPickerOpen = true
            },
            onForwardStatus = { id -> forwardStatusId = id },
            onDownloadStatus = downloadStatusItem,
            onDeleteStatus = deleteStatusItem,
            onRefresh = { scope.launch { statuses = StatusData.merge(GatewayClient.getStatuses()) } },
            onClose = { showMyStatusSheet = false },
        )
    }
    pendingDpCropUri?.let { dpUri ->
        PhotoCropDialog(
            ctx = ctx,
            uri = dpUri,
            initialRatioIdx = 1,
            maxEdgePx = 720,
            onApply = { bytes ->
                pendingDpCropUri = null
                uploadCroppedProfileDp(bytes)
            },
            onCancel = { pendingDpCropUri = null },
        )
    }
    // profile-photo viewer (tap a contact avatar in a chat) — preview full DP + download
    dpView?.let { jid ->
        val nm = chatTitleOf(messages, jid)
        ProfilePhotoViewer(jid, nm,
            onDownload = {
                scope.launch {
                    val bytes = GatewayClient.dpBytes(jid)
                    if (bytes == null) notify(Lang.t("no profile photo to download"))
                    else {
                        val ok = MediaSaver.save(ctx, bytes, "dp_" + jid.substringBefore("@").filter { it.isDigit() } + ".jpg", "image")
                        notify(if (ok) Lang.f("photo saved to %s folder", APP_NAME) else Lang.t("save failed"))
                    }
                }
            },
            onClose = { dpView = null })
    }

    // Opening a group with no cached subject yet: fetch the Baileys group
    // name so the chat header shows the group name, not "Group".
    LaunchedEffect(openChat) {
        val c = openChat
        if (c != null && c.endsWith("@g.us") && GroupNameStore.nameFor(c) == null) {
            runCatching { GatewayClient.getGroupName(c) }
        }
    }

    if (showNewChat) {
        var num by remember { mutableStateOf("91") }
        var cts by remember { mutableStateOf(listOf<GatewayClient.Contact>()) }
        var csearch by remember { mutableStateOf("") }
        LaunchedEffect(Unit) { cts = GatewayClient.getContacts() }
        Dialog(onDismissRequest = { showNewChat = false }) {
            StyledSurface(shape = uiShapeFor(16), color = dialogBg()) {
                Column(Modifier.padding(16.dp).fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(Lang.t("New chat"), style = MaterialTheme.typography.titleLarge)
                    OutlinedTextField(num, { num = it.filter(Char::isDigit) }, label = { Text(Lang.t("Number with country code")) },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone), modifier = Modifier.fillMaxWidth())
                    Button(onClick = { if (num.length in 8..15) { openChat = num + "@s.whatsapp.net"; showNewChat = false } },
                        enabled = num.length in 8..15, modifier = Modifier.fillMaxWidth()) { Text(Lang.t("Start with number")) }
                    HorizontalDivider()
                    OutlinedTextField(csearch, { csearch = it }, label = { Text(Lang.t("Search contacts")) }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    val filtered = cts.filter { it.name.contains(csearch, true) || it.number.contains(csearch) }
                    if (cts.isEmpty()) Text(Lang.t("No contacts synced yet (they sync from WhatsApp over time)."), style = MaterialTheme.typography.bodySmall)
                    Column(Modifier.heightIn(max = 320.dp).verticalScroll(rememberScrollState())) {
                        filtered.take(80).forEach { c ->
                            Row(Modifier.fillMaxWidth().clickable { openChat = c.jid; showNewChat = false }.padding(vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                                Column {
                                    Text(c.name.ifBlank { "+" + c.number }, style = MaterialTheme.typography.bodyLarge)
                                    if (c.name.isNotBlank()) Text("+" + c.number, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                            }
                        }
                    }
                    TextButton(onClick = { showNewChat = false }, modifier = Modifier.align(Alignment.End)) { Text(Lang.t("Cancel")) }
                }
            }
        }
    }

    // v209: In-app CameraX camera REMOVED per user — back to system default camera.

    // Persistent Home + instant chat overlay (zIndex 25f: above Scaffold at 0f, below Info/Story/Media viewers at 50f+).
    // Keeping Scaffold (Home + ChatsWithStatus + Settings) mounted behind openChat eliminates the full Home
    // teardown/re-inflation stutter on every chat open and Back press.
    // Blur runs permanently, including during the chat slide — no
    // pause/resume flicker. Lag is handled inside ayxEdgeBlurs
    // (quarter-resolution strips, cached pill slices).
    // Interactive dim scrim behind ChatDetail during right-swipe-back
    if (activeOverlayChat != null && !chatExitedBySwipe && chatSwipeBack.floatValue > 0.001f && chatSwipeBack.floatValue < 0.999f) {
        Box(
            Modifier.fillMaxSize().zIndex(24f).graphicsLayer {
                alpha = ((1f - chatSwipeBack.floatValue) * 0.36f).coerceIn(0f, 0.36f)
            }.background(Color.Black),
        )
    }
    AnimatedContent(
        targetState = activeOverlayChat,
        transitionSpec = {
            if (LookFeelStore.disableAnimations.value || (targetState == null && chatExitedBySwipe))
                EnterTransition.None togetherWith ExitTransition.None
            else ayxTransitionFor(
                UiAnimationSettings.animationStyle.value,
                backwards = targetState == null && initialState != null,
            ).using(SizeTransform(clip = true) { _, _ -> snap() })
        },
        modifier = Modifier.fillMaxSize().zIndex(25f),
        label = "openChatOverlay",
    ) { slotChat ->
        if (slotChat == null) {
            Box(Modifier.fillMaxSize())
        } else {
            val swipeDensity = LocalDensity.current
            CompositionLocalProvider(LocalAyxChromeBackdrop provides chatBackdrop) {
            Box(
                Modifier.fillMaxSize().graphicsLayer {
                    // Lock any exiting slot after swipe-back strictly off-screen at 1f (zero double-screen flash).
                    val frac = if (slotChat == activeOverlayChat && !chatExitedBySwipe) chatSwipeBack.floatValue else 1f
                    translationX = frac * size.width
                },
            ) {
                if (chatSwipeBack.floatValue > 0.001f) {
                    Box(
                        Modifier.width(16.dp).fillMaxHeight()
                            .offset { IntOffset(-with(swipeDensity) { 16.dp.roundToPx() }, 0) }
                            .background(Brush.horizontalGradient(listOf(Color.Transparent, Color.Black.copy(alpha = 0.28f)))),
                    )
                }
                var slotMenuOpen by remember(slotChat) { mutableStateOf(false) }
                val chatMenuBlur by animateDpAsState(
                    targetValue = if (slotMenuOpen) 14.dp else 0.dp,
                    animationSpec = tween(170, easing = CubicBezierEasing(0.2f, 0f, 0f, 1f)),
                    label = "chatMenuBlur",
                )
                Box(
                    Modifier
                        .fillMaxSize()
                        .background(MaterialTheme.colorScheme.background)
                        .then(if (chatMenuBlur.value >= 0.5f) Modifier.safeBlur(chatMenuBlur) else Modifier),
                ) {
                Box(Modifier.fillMaxSize().clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) {})
                if (slotChat == AyxSync.AYX_ADMIN_SENDER) {
                    AyxSupportChatScreen(
                        dpCache = dpCache,
                        previewCache = previewCache,
                        wallpaper = chatWp,
                        msgVersion = ayxMsgVer,
                        onBack = { markChatRead(AyxSync.AYX_ADMIN_SENDER); openChat = null },
                        onPhoneClick = { num -> openChat = num + "@s.whatsapp.net"; screen = "chats" },
                        onOpenAnnouncements = { openChat = null; screen = "ayxupdates" },
                        onOpenFeedback = { openChat = null; settingsPage = "feedback"; screen = "settings" },
                        onNotify = { notify(it) },
                    )
                } else {
                    var pinJumpTarget by remember(slotChat) { mutableStateOf<Pair<String, Int>?>(null) }
                    val slotMessages by remember(slotChat) {
                        derivedStateOf { messages.filter { it.chat == slotChat } }
                    }
                    val slotChatTitle by remember(slotChat) {
                        derivedStateOf {
                            chatHeaderTitle(slotChat, slotMessages, chats)
                        }
                    }
                    val slotOptimistic by remember(slotChat) {
                        derivedStateOf { optimistic.filter { it.chat == slotChat } }
                    }
                    val slotUploading by remember(slotChat) {
                        derivedStateOf {
                            uploading.filter { up ->
                                up.chat == slotChat && !slotMessages.any { m ->
                                    m.fromMe && m.mediaType == up.type &&
                                        m.ts >= up.ts - 5_000L && (m.ts - up.ts) < 90_000L
                                }
                            }
                        }
                    }
                    val slotQueued by remember(slotChat) {
                        derivedStateOf { slotOptimistic.count { it.queued } }
                    }
                    val slotInfo = chats.firstOrNull { it.jid == slotChat }
                    val allStickerPool = remember(messages) {
                        messages.filter { it.mediaType == "sticker" && !it.deleted && !it.mediaName.isNullOrBlank() }
                    }
                    var chatHeaderHeightPx by remember(slotChat) { mutableIntStateOf(0) }
                    ChatDetail(
                        historyRev = status.historyRev,
                        chat = slotChat,
                        measuredHeaderHeightPx = chatHeaderHeightPx,
                        announceReadOnly = slotInfo?.let { it.announceOnly && !it.groupCanSend } == true,
                        announceNotice = if (slotInfo?.isCommunityAnnounce == true)
                            Lang.t("You can reply to announcements, but only community admins can send them.")
                        else Lang.t("Only admins can send messages"),
                        messages = slotMessages,
                        globalStickerMessages = allStickerPool,
                        optimistic = slotOptimistic,
                        uploading = slotUploading,
                        canSend = true,
                        isBlocked = slotChat in blockedJids,
                        onUnblock = { scope.launch { runCatching { GatewayClient.blockChat(slotChat, false) }.onSuccess { notify(Lang.t("unblocked")); blockedJids = blockedJids - slotChat; blkPrefs.edit().putStringSet("blocked", blockedJids).apply() }.onFailure { notify(Lang.f("failed: %s", it.message)) } } },
                        pendingMedia = pendingMedia,
                        onClearPendingMedia = { pendingMedia = null; sendViewOnce = false },
                        viewOnce = sendViewOnce,
                        onToggleViewOnce = { sendViewOnce = !sendViewOnce },
                        pendingBatch = pendingBatch,
                        onClearPendingBatch = { pendingBatch = emptyList() },
                        onRemovePendingBatchAt = { idx -> pendingBatch = pendingBatch.filterIndexed { i, _ -> i != idx } },
                        onSendBatch = { caption ->
                            val mjid = slotChat
                            val batch = if (pendingBatch.any { item -> uploading.any { it.chat == mjid && it.uri == item.first } }) emptyList() else pendingBatch
                            pendingBatch = emptyList()
                            if (batch.isNotEmpty()) scope.launch {
                                val albumId = if (batch.size > 1) "alb-" + System.currentTimeMillis().toString(36) + "-" + batch.size else ""
                                // Kitna bhi bada batch: sequential queue, ek
                                // fail ho to baki rukte nahi, har ek ka
                                // uploading bubble finally me hamesha hate.
                                var sentCount = 0
                                var failCount = 0
                                for ((idx, item) in batch.withIndex()) {
                                    val (buri, btype) = item
                                    val up = UploadingMedia(mjid, buri, btype)
                                    uploading.add(up)
                                    try {
                                        val input = withContext(Dispatchers.IO) { ctx.contentResolver.openInputStream(buri) }
                                        if (input == null) { failCount++ }
                                        else {
                                            val (bThumb, bW, bH) = withContext(Dispatchers.IO) { MediaTools.sendThumbnail(ctx, buri, btype) }
                                            GatewayClient.sendMediaStream(mjid, input, btype, queryName(ctx, buri) ?: "file", if (idx == 0) caption else "", albumId, batch.size, thumbB64 = bThumb, mediaWidth = bW, mediaHeight = bH)
                                            sentCount++
                                            uploading.remove(up)
                                        }
                                    } catch (e: Exception) { failCount++ }
                                    finally { uploading.remove(up) }
                                }
                                if (sentCount > 0) runCatching { messages = GatewayClient.getMessages() }
                                notify(when {
                                    failCount == 0 -> Lang.t("sent")
                                    sentCount == 0 -> Lang.t("send failed — try again")
                                    else -> Lang.f("%s sent, %s failed", sentCount, failCount)
                                })
                            }
                        },
                        onSend = { text ->
                            val pmSend = pendingMedia
                            if (pmSend != null && uploading.any { it.chat == slotChat && it.uri == pmSend.first }) {
                                pendingMedia = null; sendViewOnce = false
                            } else if (pmSend != null) {
                                val muri = pmSend.first; val mtypeSend = pmSend.second
                                val mjid = slotChat; val mcap = text.trim()
                                val voSend = (mtypeSend == "image" || mtypeSend == "video") && sendViewOnce
                                pendingMedia = null; sendViewOnce = false
                                scope.launch {
                                    try {
                                        val input = withContext(Dispatchers.IO) { ctx.contentResolver.openInputStream(muri) }
                                        if (input == null) { notify(Lang.t("can't read file")); return@launch }
                                        val up = UploadingMedia(mjid, muri, mtypeSend)
                                        uploading.add(up)
                                        try {
                                            val (mThumb, mW, mH) = withContext(Dispatchers.IO) { MediaTools.sendThumbnail(ctx, muri, mtypeSend) }
                                            GatewayClient.sendMediaStream(mjid, input, mtypeSend, queryName(ctx, muri) ?: "file", mcap, viewOnce = voSend, thumbB64 = mThumb, mediaWidth = mW, mediaHeight = mH)
                                            uploading.remove(up)
                                            notify(if (voSend) Lang.t("sent (view once)") else Lang.t("sent"))
                                            runCatching { messages = GatewayClient.getMessages() }
                                        } finally {
                                            uploading.remove(up)
                                        }
                                    } catch (e: Exception) { notify(Lang.t("send failed: ") + e.message) }
                                }
                            } else {
                                val ts = System.currentTimeMillis()
                                val opt = OptMsg(slotChat, text, ts)
                                optimistic.add(opt)
                                scope.launch {
                                    withContext(Dispatchers.IO) { ensureActiveGateway(ctx.applicationContext) }
                                    val mid = GatewayClient.newClientMsgId()
                                    when (GatewayClient.sendTextReliable(slotChat, text, clientMsgId = mid)) {
                                        is GatewayClient.SendOutcome.Sent -> { opt.sent = true }
                                        is GatewayClient.SendOutcome.Queued -> {
                                            optimistic.remove(opt)
                                            SendQueue.enqueue(ctx, slotChat, text, null, mid)
                                            optimistic.add(OptMsg(slotChat, text, ts, queued = true))
                                            notify(Lang.t("Connecting… message queued — will send when reconnected"))
                                        }
                                        is GatewayClient.SendOutcome.NeedRelogin -> {
                                            optimistic.remove(opt)
                                            notify(Lang.t("Session expired — scan QR again"))
                                        }
                                    }
                                }
                            }
                        },
                        onMedia = { openMedia(it) },
                        onShare = { shareMedia(scope, ctx, it) { s -> notify(s) } },
                        onDownload = { downloadMedia(scope, ctx, it) { s -> notify(s) } },
                        onReact = { m, e ->
                            // Optimistic: show the emoji on the message
                            // instantly (gateway echo is unreliable for
                            // own reactions); gateway now also persists
                            // it + bumps dataRev so it survives refetch.
                            if (m.id != null) messages = messages.map { x -> if (x.id == m.id) x.copy(reaction = e.ifBlank { null }) else x }
                            scope.launch { m.id?.let { GatewayClient.react(m.chat, it, e, m.fromMe) } }
                        },
                        onDeleteMsg = { m, everyone ->
                            PinnedStore.unpinMessage(m.chat, PinnedStore.stablePinId(m))
                            DeletedMsgs.remove(ctx, m.chat, m.id, m.ts, m.text)
                            messages = messages.filterNot { x ->
                                if (m.id != null) x.id == m.id
                                else (x.chat == m.chat && x.text == m.text && kotlin.math.abs(x.ts - m.ts) < 6000L)
                            }
                            scope.launch {
                                GatewayClient.deleteMessage(m.chat, m.id, m.text, m.ts, everyone, m.fromMe)
                                messages = GatewayClient.getMessages()
                                chats = GatewayClient.getChats()
                            }
                        },
                        onAttach = { launchPicker("*/*") },
                        onPickChatPhoto = { chatMediaPickerOpen = true },
                        onPickChatVideo = { chatMediaPickerOpen = true },
                        onPickChatMediaBatch = { uris -> stagePicked(uris) },
                        onAddCustomSticker = { launchCustomStickerPicker("image/*") },
                        onPickTelegramZip = { launchTelegramStickerZipPicker(arrayOf("application/zip", "application/x-zip-compressed", "application/octet-stream")) },
                        onSendStickerWebP = { bytes, isAnim, quotedId ->
                            val sjid = slotChat
                            scope.launch {
                                try {
                                    withContext(Dispatchers.IO) { ensureActiveGateway(ctx.applicationContext) }
                                    val b64 = withContext(Dispatchers.Default) { Base64.encodeToString(bytes, Base64.NO_WRAP) }
                                    val cid = GatewayClient.newClientMsgId()
                                    AyxSoundEffects.playSend(ctx)
                                    val sentId = GatewayClient.sendSticker(sjid, b64, clientMsgId = cid, quotedId = quotedId, isAnimated = isAnim)
                                    if (sentId != null) {
                                        withContext(Dispatchers.IO) {
                                            runCatching {
                                                val f = StatusMediaCache.fileFor(ctx, "$sentId.webp")
                                                val tmp = File(StatusMediaCache.dir(ctx), f.name + ".tmp")
                                                tmp.writeBytes(bytes)
                                                tmp.renameTo(f)
                                            }
                                        }
                                    }
                                    runCatching { messages = GatewayClient.getMessages() }
                                } catch (e: Exception) {
                                    notify(Lang.t("send failed: ") + (e.message ?: "sticker error"))
                                }
                            }
                        },
                        onSendVoiceNote = { vn ->
                            val vjid = slotChat
                            scope.launch {
                                val up = UploadingMedia(vjid, Uri.fromFile(vn.file), "audio")
                                uploading.add(up)
                                try {
                                    withContext(Dispatchers.IO) { ensureActiveGateway(ctx.applicationContext) }
                                    val stream = withContext(Dispatchers.IO) { java.io.FileInputStream(vn.file) }
                                    GatewayClient.sendMediaStream(
                                        jid = vjid,
                                        input = stream,
                                        type = "ptt",
                                        filename = "voice_${System.currentTimeMillis()}.${vn.mimeExt}",
                                        caption = "",
                                        ptt = true,
                                        seconds = vn.durationSec,
                                        waveformB64 = vn.waveformB64,
                                    )
                                    uploading.remove(up)
                                    runCatching { messages = GatewayClient.getMessages() }
                                    notify(Lang.t("sent"))
                                } catch (e: Exception) {
                                    notify(Lang.t("send failed: ") + (e.message ?: "voice error"))
                                } finally {
                                    uploading.remove(up)
                                    withContext(Dispatchers.IO) { runCatching { vn.file.delete() } }
                                }
                            }
                        },
                        onCamera = { openCamera() },
                        onReplySend = { text, qid, qtext ->
                            val ts = System.currentTimeMillis()
                            val opt = OptMsg(slotChat, text, ts, qtext)
                            optimistic.add(opt)
                            scope.launch {
                                withContext(Dispatchers.IO) { ensureActiveGateway(ctx.applicationContext) }
                                val mid = GatewayClient.newClientMsgId()
                                when (GatewayClient.sendTextReliable(slotChat, text, qid, clientMsgId = mid)) {
                                    is GatewayClient.SendOutcome.Sent -> { opt.sent = true }
                                    is GatewayClient.SendOutcome.Queued -> {
                                        optimistic.remove(opt)
                                        SendQueue.enqueue(ctx, slotChat, text, qid, mid)
                                        optimistic.add(OptMsg(slotChat, text, ts, qtext, queued = true))
                                        notify(Lang.t("Connecting… message queued — will send when reconnected"))
                                    }
                                    is GatewayClient.SendOutcome.NeedRelogin -> {
                                        optimistic.remove(opt)
                                        notify(Lang.t("Session expired — scan QR again"))
                                    }
                                }
                            }
                        },
                        onButtonOptimistic = { text, qtext ->
                            optimistic.add(OptMsg(slotChat, text, System.currentTimeMillis(), qtext.ifBlank { null }))
                        },
                        onEditMsg = { m, txt ->
                            val mid = m.id
                            if (mid == null) notify(Lang.t("can't edit this message"))
                            else scope.launch {
                                runCatching { GatewayClient.editMessage(m.chat, mid, txt) }
                                    .onSuccess { r -> if (r.optBoolean("ok", false)) { notify(Lang.t("edited")); messages = GatewayClient.getMessages() } else notify(Lang.t("edit failed: ") + r.optString("error", Lang.t("too old?"))) }
                                    .onFailure { notify(Lang.f("edit error: %s", it.message)) }
                            }
                        },
                        onForward = { m -> if (m.id == null) notify(Lang.t("can't forward this")) else forwardMsg = m },
                        onAvatarClick = { jid -> dpView = jid },
                        previewCache = previewCache,
                        dpCache = dpCache,
                        wallpaper = chatWp,
                        queuedCount = slotQueued,
                        onRetryQueued = {
                            scope.launch {
                                val delivered = GatewayClient.flushSendQueue(ctx)
                                delivered.forEach { q -> optimistic.removeAll { it.chat == q.jid && it.text == q.text && it.ts == q.ts } }
                                notify(if (delivered.isNotEmpty()) Lang.f("%s queued message(s) sent", delivered.size) else Lang.t("Still connecting… will retry automatically"))
                            }
                        },
                        selMode = chatSelMode,
                        onSelModeChange = { chatSelMode = it },
                        selIds = chatSelIds,
                        onExitSel = { exitChatSel() },
                        onSelectionActions = { selActions = it },
                        searchOpen = chatSearchOpen,
                        onSearchOpenChange = { chatSearchOpen = it },
                        presence = chatPresence,
                        statuses = statuses,
                        onOpenStatus = { st -> storyStatusId = st.id; storyView = st.sender },
                        pinJumpTarget = pinJumpTarget,
                        onLatestMsg = { lm ->
                            val prev = chatTailMsgs[slotChat]
                            if (prev == null || lm.ts >= prev.ts) chatTailMsgs[slotChat] = lm
                        },
                        freezeLastSeenOn = settings.stayOffline,
                        onSendImOnline = { text, qid ->
                            val sjid = slotChat
                            scope.launch {
                                try {
                                    withContext(Dispatchers.IO) {
                                        ensureActiveGateway(ctx.applicationContext)
                                        GatewayClient.patchSettings(JSONObject().put("stayOffline", false))
                                        delay(400L)
                                        GatewayClient.sendTextReliable(sjid, text, quotedId = qid.ifBlank { null })
                                        delay(1500L)
                                    }
                                    notify(Lang.t("Sent while online"))
                                } catch (e: Exception) {
                                    notify(Lang.t("send failed: ") + (e.message ?: "error"))
                                } finally {
                                    withContext(Dispatchers.IO) {
                                        runCatching { GatewayClient.patchSettings(JSONObject().put("stayOffline", true)) }
                                    }
                                }
                            }
                        },
                        onOpenAiSettings = { openChat = null; settingsPage = "apiconfig"; screen = "settings" },
                        swipeBackProgress = chatSwipeBack,
                        onSwipeExitToHome = {
                            markChatRead(slotChat)
                            // Keep chatSwipeBack at 1f so the exiting composition stays off-screen (zero double-screen flash!).
                            chatSwipeBack.floatValue = 1f
                            chatExitedBySwipe = true
                            openChat = null
                        },
                        onContextMenuOpen = { slotMenuOpen = it },
                    )
                    val ocBlocked = slotChat in blockedJids
                    ChatGlassHeader(
                        jid = slotChat,
                        name = slotChatTitle,
                        presence = chatPresence,
                        dpCache = dpCache,
                        isBlocked = ocBlocked,
                        onHeaderHeightPx = { h -> if (h > 0 && h != chatHeaderHeightPx) chatHeaderHeightPx = h },
                        onBack = { markChatRead(slotChat); openChat = null },
                        onEdit = { showSetName = true },
                        onWallpaper = { launchChatWallpaperPicker("image/*") },
                        onBlock = { scope.launch { runCatching { GatewayClient.blockChat(slotChat, true) }.onSuccess { notify(Lang.t("blocked")); blockedJids = blockedJids + slotChat; blkPrefs.edit().putStringSet("blocked", blockedJids).apply() }.onFailure { notify(Lang.f("failed: %s", it.message)) } } },
                        onUnblock = { scope.launch { runCatching { GatewayClient.blockChat(slotChat, false) }.onSuccess { notify(Lang.t("unblocked")); blockedJids = blockedJids - slotChat; blkPrefs.edit().putStringSet("blocked", blockedJids).apply() }.onFailure { notify(Lang.f("failed: %s", it.message)) } } },
                        onAvatarClick = { dpView = slotChat },
                        onInfo = { infoChat = slotChat; infoTitle = slotChatTitle },
                        onSearch = { chatSearchOpen = true },
                        onJumpPinned = { msgId -> pinJumpTarget = msgId to ((pinJumpTarget?.second ?: 0) + 1) },
                        selCount = if (chatSelMode) chatSelIds.size else 0,
                        onExitSel = { exitChatSel() },
                        onDeleteSel = { selActions?.deleteSelected?.invoke() },
                        onSelectAll = { selActions?.selectAll?.invoke() },
                    )
                }
            }
            }
            }
        }
    }
}
