package ayx.whatsapp

import android.Manifest
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.widget.Toast
import android.util.Base64
import java.io.File
import androidx.compose.foundation.background
import androidx.compose.runtime.key
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.flow.first
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.core.content.ContextCompat
import androidx.core.content.FileProvider
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

internal fun GatewayAppState.markChatRead(jid: String) {
    clearedUnread = clearedUnread + (jid to System.currentTimeMillis())
    if (jid == AyxSync.AYX_ADMIN_SENDER) {
        AyxSync.markMessagesRead(ctx)
        NotificationHelper.cancelUpdates(ctx)
        return
    }
    // Persist the read marker for EVERY chat (groups + 1:1) — in
    // single-tick mode the server never gets a read receipt, so its
    // unreadCount comes back after restart; the persisted marker is
    // what keeps the badge cleared and stops re-notification.
    GroupReadStore.markRead(jid, System.currentTimeMillis())
    scope.launch { runCatching { GatewayClient.markRead(jid) } }
}

internal fun GatewayAppState.notify(s: String) {
    AyxToast.show(ctx, s, android.widget.Toast.LENGTH_SHORT)
}

internal fun GatewayAppState.openMedia(m: GatewayClient.Msg) {
    val list = messages
        .filter { it.chat == m.chat && (it.mediaType == "image" || it.mediaType == "video") && !it.deleted }
        .sortedBy { it.ts }
    if (list.isEmpty()) { notify(Lang.t("no media in this chat")); return }
    val idx = list.indexOfFirst { it.id != null && it.id == m.id }.takeIf { it >= 0 } ?: 0
    mediaViewer = list to idx
}

internal fun GatewayAppState.persistMyJid(j: String) {
    val norm = j.trim().substringBefore(":")
    if (norm.isBlank()) return
    runCatching { myJidPrefs.edit().putString("my_jid_" + AccountStore.activeId(), norm).apply() }
}

internal fun GatewayAppState.persistProfileMeta(name: String? = null, note: String? = null) {
    val acct = AccountStore.activeId()
    val ed = myJidPrefs.edit()
    if (name != null) { savedProfileName = name; ed.putString("profile_name_$acct", name) }
    if (note != null) { savedProfileAbout = note; ed.putString("profile_note_$acct", note) }
    ed.apply()
}

internal fun GatewayAppState.stagePicked(uris: List<Uri>, forceVideo: Boolean = false) {
    if (openChat == null || uris.isEmpty()) return
    val typed = uris.map { u -> u to if (forceVideo || (ctx.contentResolver.getType(u) ?: "").startsWith("video")) "video" else "image" }
    if (typed.size == 1) { pendingMedia = typed.first(); pendingBatch = emptyList() }
    else { pendingBatch = typed; pendingMedia = null }
}

internal fun GatewayAppState.loadWallpaper() {
    // Decode on IO: this used to decode a 1440px JPEG on the MAIN
    // thread inside LaunchedEffect at first composition — a tens-of-ms
    // block landing exactly in the splash hold/exit window.
    scope.launch {
        val f = File(ctx.filesDir, "wallpaper.jpg")
        wallpaper = if (f.exists()) withContext(Dispatchers.IO) {
            runCatching { decodeScaled(f.absolutePath, 1440)?.asImageBitmap() }.getOrNull()
        } else null
    }
}

internal fun GatewayAppState.launchSystemCameraChat() {
    try {
        val dir = File(ctx.cacheDir, "shared").apply { mkdirs() }
        val f = File(dir, "cam_" + System.currentTimeMillis() + ".jpg")
        val u = FileProvider.getUriForFile(ctx, ctx.packageName + ".fileprovider", f)
        chatCameraFile = f; chatCameraUri = u
        launchChatCamera(u)
    } catch (e: Exception) { notify(Lang.f("Camera failed: %s", e.message)) }
}

internal fun GatewayAppState.launchSystemCameraStatus() {
    try {
        val dir = File(ctx.cacheDir, "shared").apply { mkdirs() }
        val f = File(dir, "status_cam_" + System.currentTimeMillis() + ".jpg")
        val u = FileProvider.getUriForFile(ctx, ctx.packageName + ".fileprovider", f)
        statusCameraFile = f; statusCameraUri = u
        launchStatusCamera(u)
    } catch (e: Exception) { notify(Lang.f("Camera failed: %s", e.message)) }
}

internal fun GatewayAppState.ensureCameraPermission(target: String) {
    pendingCameraFor = target
    if (ContextCompat.checkSelfPermission(ctx, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED) {
        if (target == "status") launchSystemCameraStatus() else launchSystemCameraChat()
        pendingCameraFor = null
    } else {
        launchCameraPerm(Manifest.permission.CAMERA)
    }
}

internal fun GatewayAppState.openCamera() { ensureCameraPermission("chat") }

internal fun GatewayAppState.doLoadContacts() {
    if (contactsLoading && deviceContacts.isEmpty()) return
    contactsLoading = deviceContacts.isEmpty()
    scope.launch {
        // Step 1: show local device contacts immediately (<150ms), never block UI on /onwhatsapp.
        val all = withContext(Dispatchers.IO) { loadDeviceContacts(ctx) }
        if (all.isNotEmpty()) {
            ContactStore.putAllDevice(all.map { it.number to it.name })
            if (deviceContacts.isEmpty() || deviceContacts.size < 3) deviceContacts = all
            withContext(Dispatchers.IO) { saveContactsCache(ctx, all) }
        }
        contactsLoading = false
        // Step 2: refine WhatsApp-registered list quietly in the background.
        if (all.isNotEmpty() && !contactsRefining) {
            contactsRefining = true
            try {
                val reg = withContext(Dispatchers.IO) {
                    runCatching { GatewayClient.onWhatsApp(all.map { it.number }) }.getOrDefault(emptyMap())
                }
                if (reg.isNotEmpty()) {
                    ContactStore.putAllDevice(all.mapNotNull { c ->
                        reg[c.number]?.takeIf { it.isNotBlank() }?.let { lid -> lid to c.name }
                    })
                    val filtered = all.filter { reg.containsKey(it.number) }
                    if (filtered.isNotEmpty()) {
                        deviceContacts = filtered
                        withContext(Dispatchers.IO) { saveContactsCache(ctx, filtered) }
                    }
                }
            } finally {
                contactsRefining = false
            }
        }
    }
}

internal fun GatewayAppState.ensureNotificationPermission() {
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
        ContextCompat.checkSelfPermission(ctx, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) {
        launchNotifPerm(Manifest.permission.POST_NOTIFICATIONS)
    }
}

internal fun GatewayAppState.ensureContacts() {
    if (deviceContacts.isNotEmpty() || contactsLoading) return
    if (ContextCompat.checkSelfPermission(ctx, Manifest.permission.READ_CONTACTS) == PackageManager.PERMISSION_GRANTED) doLoadContacts()
    else launchContactsPerm(Manifest.permission.READ_CONTACTS)
}

internal fun GatewayAppState.uploadCroppedProfileDp(bytes: ByteArray) {
    scope.launch {
        profileDpUploading = true
        var prevBmp: ImageBitmap? = null
        var normKey = ""
        try {
            val me = myJid ?: status.me
            if (me != null) {
                val at = me.indexOf('@')
                normKey = if (at > 0 && me.contains(':')) me.substringBefore(':') + me.substring(at) else me
                prevBmp = dpCache[normKey]
                val bmp = withContext(Dispatchers.Default) { MediaTools.decodeDisplayBitmap(bytes, 512)?.asImageBitmap() }
                if (bmp != null) {
                    dpCache[normKey] = bmp
                    profileDpVersion++
                }
            }
            val ok = GatewayClient.setProfilePicture(Base64.encodeToString(bytes, Base64.NO_WRAP))
            if (ok) {
                if (me != null) withContext(Dispatchers.IO) { GatewayClient.saveDp(me, bytes) }
                profileHasDp = true
                profileDpVersion++
                notify(Lang.t("profile photo updated"))
            } else {
                if (normKey.isNotBlank()) {
                    dpCache[normKey] = prevBmp
                    profileDpVersion++
                }
                notify(Lang.t("failed to update profile photo"))
            }
        } catch (e: Exception) {
            if (normKey.isNotBlank()) {
                dpCache[normKey] = prevBmp
                profileDpVersion++
            }
            notify(Lang.f("failed: %s", e.message))
        } finally {
            profileDpUploading = false
        }
    }
}

internal fun GatewayAppState.removeProfileDp() {
    scope.launch {
        profileDpUploading = true
        try {
            val ok = GatewayClient.removeProfilePicture()
            if (ok) {
                val me = myJid ?: status.me
                if (me != null) {
                    val at = me.indexOf('@')
                    val normKey = if (at > 0 && me.contains(':')) me.substringBefore(':') + me.substring(at) else me
                    dpCache.remove(normKey); dpCache.remove(me)
                    withContext(Dispatchers.IO) { GatewayClient.deleteDp(me); GatewayClient.deleteDp(normKey) }
                }
                profileHasDp = false
                profileDpVersion++
                notify(Lang.t("profile photo removed"))
            } else notify(Lang.t("failed to remove profile photo"))
        } catch (e: Exception) { notify(Lang.f("failed: %s", e.message)) }
        finally { profileDpUploading = false }
    }
}

internal fun GatewayAppState.loadChatWp(jid: String?) {
    val perChat = jid?.let { File(ctx.filesDir, "wp_${it.hashCode()}.jpg") }
    if (perChat == null || !perChat.exists()) {
        // Same file as the home wallpaper — reuse the already-decoded
        // bitmap instead of decoding the same 1440px JPEG a second
        // time on the main thread at startup.
        chatWp = wallpaper
        return
    }
    scope.launch {
        chatWp = withContext(Dispatchers.IO) {
            runCatching { decodeScaled(perChat.absolutePath, 1440)?.asImageBitmap() }.getOrNull()
        }
    }
}

internal fun GatewayAppState.resolveToastName(jid: String): String? {
    if (jid.endsWith("@g.us") || jid == "status@broadcast" || jid == AyxSync.AYX_ADMIN_SENDER) return null
    ContactStore.nameFor(jid)?.takeIf { it.isNotBlank() }?.let { return it }
    val ch = chats.firstOrNull { it.jid == jid }
    if (ch != null) {
        ContactStore.nameFor(ch.jid)?.takeIf { it.isNotBlank() }?.let { return it }
        val cn = ch.name.trim()
        if (cn.isNotBlank() && !(cn.all { it.isDigit() } && cn.length >= 13)) return cn
    }
    val mm = messages.firstOrNull { it.chat == jid || it.sender == jid }
    if (mm != null) {
        ContactStore.nameFor(mm.chat)?.takeIf { it.isNotBlank() }?.let { return it }
        val mn = mm.name.trim()
        if (mn.isNotBlank() && !(mn.all { it.isDigit() } && mn.length >= 13)) return mn
    }
    if (jid.endsWith("@lid")) return null
    val digits = jid.substringBefore("@").filter { it.isDigit() }
    return if (digits.isNotBlank()) "+$digits" else null
}

internal fun GatewayAppState.maybeFirePresenceToast(jid: String, next: GatewayClient.Presence) {
    if (jid.endsWith("@g.us") || jid == "status@broadcast" || jid == AyxSync.AYX_ADMIN_SENDER) return
    val name = resolveToastName(jid) ?: return
    val now = System.currentTimeMillis()
    val isTypingNow = next.state == "composing" || next.state == "recording"
    val wasTyping = toastTypingState[name] == true
    toastTypingState[name] = isTypingNow
    if (isTypingNow && !wasTyping && AyxEventToastPrefs.typingEnabled.value &&
        AyxEventToastPrefs.matches(AyxEventToastPrefs.typingAll.value, AyxEventToastPrefs.typingJids.value, jid)
    ) {
        if (now - (toastTypingAt[name] ?: 0L) >= 15_000L) {
            toastTypingAt[name] = now
            val body = Lang.f("is %s…", if (next.state == "recording") "recording" else "typing")
            if (AyxAppState.isForeground) {
                AyxToast.show(ctx, "$name $body", Toast.LENGTH_SHORT)
            } else {
                NotificationHelper.notifyToastEvent(ctx, name, body, openChatJid = jid, accountId = AccountStore.activeId())
            }
        }
    }
    val wasOnline = toastOnlineState[name] == true
    toastOnlineState[name] = next.online
    if (next.online && !wasOnline && AyxEventToastPrefs.onlineEnabled.value &&
        AyxEventToastPrefs.matches(AyxEventToastPrefs.onlineAll.value, AyxEventToastPrefs.onlineJids.value, jid)
    ) {
        if (now - (toastOnlineAt[name] ?: 0L) >= 30_000L) {
            toastOnlineAt[name] = now
            if (AyxAppState.isForeground) {
                AyxToast.show(ctx, Lang.f("%s is online", name), Toast.LENGTH_SHORT)
            } else {
                NotificationHelper.notifyToastEvent(ctx, name, Lang.t("is online now"), openChatJid = jid, accountId = AccountStore.activeId())
            }
        }
    }
}

internal fun GatewayAppState.switchAccount(id: String) {
    if (AccountStore.setActive(id)) {
        GatewayClient.setGatewayPort(GatewayClient.portForAccount(id))
        // Start the new account's gateway if it is not running yet
        // (account 2 lives in the :gateway2 process; account 1 here).
        // ensureStarted is a no-op when the gateway already runs.
        if (id == "2") Gateway2Service.start(ctx) else scope.launch { withContext(Dispatchers.IO) { NodeRuntime.ensureStarted(ctx.applicationContext) } }
        openChat = null
        storyView = null; storyStatusId = null
        infoChat = null; mediaViewer = null
        screen = "chats"
        // v304: re-seed myJid from the NEW account's persisted key
        // (never the old account's avatar); null when the new
        // account has never reported /me yet — the getMe effect
        // then fetches it once the connection opens.
        myJid = myJidPrefs.getString("my_jid_$id", null)
        settingsLoaded = false
        messages = emptyList()
        chats = emptyList()
        // v296: the new account's chats have not loaded yet — the
        // home list must not flash "No chats yet" while they load.
        ayxChatsFirstLoadDone.value = false
        // v297: the new account has its OWN disk cache — drop the old
        // account's cached lists (never show account 1's chats for
        // account 2) and load the new account's cache on a background
        // thread. ayxChatsCacheReady flips false->true, which re-fires
        // the LaunchedEffect that seeds messages/chats from the cache;
        // the poll then refills live data within ~1s.
        ayxPollLoaded = false
        ayxChatsCacheReady.value = false
        ayxCachedMessages.value = emptyList()
        ayxCachedChats.value = emptyList()
        scope.launch {
            val (msgs, ch) = withContext(Dispatchers.IO) { ChatCache.load(ctx.applicationContext, id) }
            if (AccountStore.activeId() == id && !ayxPollLoaded) {
                ayxCachedMessages.value = msgs
                ayxCachedChats.value = ch
                if (msgs.isNotEmpty() || ch.isNotEmpty()) ayxChatsFirstLoadDone.value = true
                ayxChatsCacheReady.value = true
            }
        }
        statuses = StatusData.load()
        qr = null; lastQrHash = 0
        status = GatewayClient.Status()
        listPresence.clear()
        previewCache.clear(); dpCache.clear()
        optimistic.clear()
        NodeService.currentOpenChat = null
        val targetPort = GatewayClient.portForAccount(id)
        scope.launch {
            runCatching { GatewayClient.ensureLive(targetPort) }
            val freshStatus = runCatching { GatewayClient.statusOn(targetPort) }.getOrNull()
            if (freshStatus != null && AccountStore.activeId() == id) status = freshStatus
        }
    }
}
