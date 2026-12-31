package ayx.whatsapp

import android.app.Activity
import android.content.Intent
import android.net.Uri
import android.util.Base64
import java.io.File
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import kotlinx.coroutines.flow.first
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@Composable
internal fun GatewayAppState.rememberAndBindGatewayLaunchers() {
    val unlockLauncher = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
        if (result.resultCode == android.app.Activity.RESULT_OK) pendingLockOpen?.let { openChat = it }
        pendingLockOpen = null
    }
        this.launchUnlock = { unlockLauncher.launch(it) }

    val revealUnlock = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
        if (result.resultCode == android.app.Activity.RESULT_OK) ChatFlags.reveal = true
    }
        this.launchRevealUnlock = { revealUnlock.launch(it) }

    val statusRevealUnlock = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
        if (result.resultCode == android.app.Activity.RESULT_OK) StatusFlags.reveal = true
    }
        this.launchStatusRevealUnlock = { statusRevealUnlock.launch(it) }

    val statusUnlockLauncher = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
        if (result.resultCode == android.app.Activity.RESULT_OK) pendingStatusOpen?.let { storyView = it }
        pendingStatusOpen = null
    }
        this.launchStatusUnlock = { statusUnlockLauncher.launch(it) }

    val statusPicker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri: Uri? ->
        if (uri != null) {
            // V1: take persistable URI permission so the video/photo stays readable
            // even if the activity is recreated before upload.
            runCatching { ctx.contentResolver.takePersistableUriPermission(uri, android.content.Intent.FLAG_GRANT_READ_URI_PERMISSION) }
            val mime = ctx.contentResolver.getType(uri) ?: ""
            pendingStatus = uri to (if (mime.startsWith("video")) "video" else "image")
        }
    }
        this.launchStatusPicker = { statusPicker.launch(it) }

    val picker = rememberLauncherForActivityResult(ActivityResultContracts.GetMultipleContents()) { uris: List<Uri> ->
        if (uris.isNotEmpty() && openChat != null) {
            val typed = uris.map { uri ->
                val mime = ctx.contentResolver.getType(uri) ?: "application/octet-stream"
                uri to when {
                    mime.startsWith("image") -> "image"; mime.startsWith("video") -> "video"
                    mime.startsWith("audio") -> "audio"; else -> "document"
                }
            }
            if (typed.size == 1) { pendingMedia = typed.first(); pendingBatch = emptyList() }
            else { pendingBatch = typed; pendingMedia = null }
        }
    }
        this.launchPicker = { picker.launch(it) }

    val photoPicker = rememberLauncherForActivityResult(ActivityResultContracts.PickMultipleVisualMedia(this.googlePickLimit)) { uris: List<Uri> -> stagePicked(uris) }
        this.launchPhotoPicker = { photoPicker.launch(it) }

    val videoPicker = rememberLauncherForActivityResult(ActivityResultContracts.PickMultipleVisualMedia(this.googlePickLimit)) { uris: List<Uri> -> stagePicked(uris, forceVideo = true) }
        this.launchVideoPicker = { videoPicker.launch(it) }

    val customStickerPicker = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri: Uri? ->
        if (uri != null) {
            scope.launch {
                val added = StickerStore.addCustomFromUri(ctx, uri.toString())
                notify(if (added) Lang.t("Sticker saved") else Lang.t("Could not convert image to sticker"))
            }
        }
    }
        this.launchCustomStickerPicker = { customStickerPicker.launch(it) }

    val telegramStickerZipPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri: Uri? ->
        if (uri != null) {
            notify(Lang.t("Importing sticker zip…"))
            scope.launch {
                val res = TelegramStickerImporter.importFromZipUri(ctx, uri) { /* silent bg */ }
                notify(res.message)
            }
        }
    }
        this.launchTelegramStickerZipPicker = { telegramStickerZipPicker.launch(it) }

    val chatCameraLauncher = rememberLauncherForActivityResult(ActivityResultContracts.TakePicture()) { ok ->
        val jid = openChat; val u = chatCameraUri
        chatCameraFile = null; chatCameraUri = null
        if (ok && u != null && jid != null) scope.launch {
            try {
                val bytes = withContext(Dispatchers.IO) { ctx.contentResolver.openInputStream(u)?.use { it.readBytes() } }
                if (bytes != null) { notify(Lang.t("sending photo…")); GatewayClient.sendMedia(jid, Base64.encodeToString(bytes, Base64.NO_WRAP), "image", "camera.jpg", "") }
            } catch (e: Exception) { notify(Lang.f("send failed: %s", e.message)) }
        } else {
            chatCameraFile?.delete()
        }
    }
        this.launchChatCamera = { chatCameraLauncher.launch(it) }

    val statusCameraLauncher = rememberLauncherForActivityResult(ActivityResultContracts.TakePicture()) { ok ->
        val u = statusCameraUri
        statusCameraFile = null; statusCameraUri = null
        if (ok && u != null) { statusPickerOpen = false; pendingStatus = u to "image" }
        else { statusCameraFile?.delete() }
    }
        this.launchStatusCamera = { statusCameraLauncher.launch(it) }

    val cameraPermLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (granted) {
            if (pendingCameraFor == "status") launchSystemCameraStatus() else pendingCameraFor?.let { launchSystemCameraChat() }
        } else {
            notify(Lang.t("Camera permission needed"))
        }
        pendingCameraFor = null
    }
        this.launchCameraPerm = { cameraPermLauncher.launch(it) }

    val contactsPerm = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (granted) doLoadContacts() else notify(Lang.t("contacts permission needed"))
    }
        this.launchContactsPerm = { contactsPerm.launch(it) }

    val notifPermLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (!granted) notify(Lang.t("Notification permission needed for message alerts"))
    }
        this.launchNotifPerm = { notifPermLauncher.launch(it) }

    val wallpaperPicker = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri: Uri? ->
        if (uri != null) scope.launch {
            withContext(Dispatchers.IO) {
                ctx.contentResolver.openInputStream(uri)?.use { input ->
                    File(ctx.filesDir, "wallpaper.jpg").outputStream().use { input.copyTo(it) }
                }
            }
            loadWallpaper(); wallpaperVersion++; notify(Lang.t("wallpaper set"))
        }
    }
        this.launchWallpaperPicker = { wallpaperPicker.launch(it) }

    val profilePicPicker = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri: Uri? ->
        if (uri != null) pendingDpCropUri = uri
    }
        this.launchProfilePicPicker = { profilePicPicker.launch(it) }

    val chatWallpaperPicker = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri: Uri? ->
        val jid = openChat
        if (uri != null && jid != null) scope.launch {
            withContext(Dispatchers.IO) {
                ctx.contentResolver.openInputStream(uri)?.use { input ->
                    File(ctx.filesDir, "wp_${jid.hashCode()}.jpg").outputStream().use { input.copyTo(it) }
                }
            }
            loadChatWp(jid); notify(Lang.t("chat wallpaper set"))
        }
    }
        this.launchChatWallpaperPicker = { chatWallpaperPicker.launch(it) }
}
