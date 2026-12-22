package ayx.whatsapp

// v280: in-app status media picker — Nagram XF story-recorder style
// bottom-sheet gallery (its GalleryListView), reimplemented in ORIGINAL
// Compose code. Photos + videos mixed in one recents grid (no tabs, like
// Nagram), 3 columns, square thumbs, 4dp radius, video duration badge.
// Tap one item -> it opens straight in the StatusEditor (single pick;
// stories take one media). The Android system picker stays as a fallback
// when media permission is denied. No download icon, no 24h element —
// neither exists in this UI.
// v282: background follows the app theme (colorScheme, not hardcoded dark)
// so it changes with the theme.
// v283: camera button is a 56dp circular FAB at the BOTTOM-right of the
// sheet (user order 2026-11-15 — "upar nhi, niche rakh"; Nagram puts its
// controls at the bottom: shutter, gallery thumb, check FAB). It opens
// the SYSTEM default camera — CAMERA RULE stands: no in-app camera, ever.

import android.Manifest
import android.content.ContentUris
import android.content.Context
import android.content.pm.PackageManager
import android.graphics.BitmapFactory
import android.net.Uri
import android.os.Build
import android.provider.MediaStore
import android.util.Size
import android.view.Gravity
import android.view.WindowManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.PhotoCamera
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.window.DialogWindowProvider
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.IconButtonDefaults

data class PickerMedia(val uri: Uri, val isVideo: Boolean, val durationMs: Long, val dateAdded: Long)

private fun fmtDur(ms: Long): String {
    val s = (ms / 1000L).coerceAtLeast(0L)
    return "${s / 60}:${(s % 60).toString().padStart(2, '0')}"
}

private suspend fun loadRecentMedia(ctx: Context): List<PickerMedia> = withContext(Dispatchers.IO) {
    val out = ArrayList<PickerMedia>()
    runCatching {
        // Images.
        ctx.contentResolver.query(
            MediaStore.Images.Media.EXTERNAL_CONTENT_URI,
            arrayOf(MediaStore.MediaColumns._ID, MediaStore.MediaColumns.DATE_ADDED),
            null, null, "${MediaStore.MediaColumns.DATE_ADDED} DESC"
        )?.use { c ->
            val idCol = c.getColumnIndexOrThrow(MediaStore.MediaColumns._ID)
            val dateCol = c.getColumnIndexOrThrow(MediaStore.MediaColumns.DATE_ADDED)
            while (c.moveToNext()) {
                out += PickerMedia(
                    ContentUris.withAppendedId(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, c.getLong(idCol)),
                    false, 0L, c.getLong(dateCol)
                )
            }
        }
    }
    runCatching {
        // Videos.
        ctx.contentResolver.query(
            MediaStore.Video.Media.EXTERNAL_CONTENT_URI,
            arrayOf(MediaStore.MediaColumns._ID, MediaStore.MediaColumns.DATE_ADDED, MediaStore.Video.Media.DURATION),
            null, null, "${MediaStore.MediaColumns.DATE_ADDED} DESC"
        )?.use { c ->
            val idCol = c.getColumnIndexOrThrow(MediaStore.MediaColumns._ID)
            val dateCol = c.getColumnIndexOrThrow(MediaStore.MediaColumns.DATE_ADDED)
            val durCol = c.getColumnIndexOrThrow(MediaStore.Video.Media.DURATION)
            while (c.moveToNext()) {
                out += PickerMedia(
                    ContentUris.withAppendedId(MediaStore.Video.Media.EXTERNAL_CONTENT_URI, c.getLong(idCol)),
                    true, c.getLong(durCol), c.getLong(dateCol)
                )
            }
        }
    }
    out.sortedByDescending { it.dateAdded }.take(300)
}

@Composable
fun AyxStatusPickerSheet(
    onPick: (Uri, String) -> Unit,
    onDismiss: () -> Unit,
    onSystemPicker: (() -> Unit)? = null,
    onCamera: (() -> Unit)? = null,
) {
    val ctx = LocalContext.current
    var items by remember { mutableStateOf<List<PickerMedia>?>(null) }
    var permDenied by remember { mutableStateOf(false) }
    var loadTick by remember { mutableStateOf(0) }
    val perms = if (Build.VERSION.SDK_INT >= 33) {
        arrayOf(Manifest.permission.READ_MEDIA_IMAGES, Manifest.permission.READ_MEDIA_VIDEO)
    } else {
        arrayOf(Manifest.permission.READ_EXTERNAL_STORAGE)
    }
    val permLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { res ->
        if (res.values.all { it }) { permDenied = false; loadTick++ } else permDenied = true
    }
    LaunchedEffect(loadTick) {
        val granted = perms.all { ContextCompat.checkSelfPermission(ctx, it) == PackageManager.PERMISSION_GRANTED }
        if (granted) {
            items = loadRecentMedia(ctx)
        } else if (loadTick == 0) {
            permLauncher.launch(perms)
        } else {
            permDenied = true
        }
    }
    // v285 (user order 2026-11-15, 4th repeat): the ModalBottomSheet kept
    // anchoring to the TOP of the screen (up by the header) in every build
    // v280–v284. Replaced with the bottom-gravity Dialog pattern already
    // proven by StatusViewersSheet — the box now sits at the BOTTOM,
    // covering the nav bar fully, and never reaches the header.
    // v286 (user order 2026-11-15 23:59 IST): interactive drag + taller sheet.
    // Height 0.55f -> 0.62f so the top edge reaches the "Joy ( Alipur ) Wh"
    // row. The drag is no longer a blind >120px threshold: the sheet FOLLOWS
    // the finger down from the handle/title (graphicsLayer translationY),
    // and only closes on a firm drag (>150px on release); a light drag
    // springs back to 0 instead of closing.
    val sheetOffset = remember { Animatable(0f) }
    val dragScope = rememberCoroutineScope()
    // v8.57 (user: "smoothly niche se upar aayga, directly nhi"): the sheet
    // used to appear instantly. entryFrac starts at 1 (sheet fully below
    // its resting spot by its own height) and animates to 0 on open;
    // close() animates back to 1 before dismissing so it slides down too.
    val entryFrac = remember { Animatable(1f) }
    var sheetHeightPx by remember { mutableStateOf(0) }
    LaunchedEffect(Unit) {
        entryFrac.animateTo(0f, tween(durationMillis = 280, easing = FastOutSlowInEasing))
    }
    fun close() {
        dragScope.launch {
            entryFrac.animateTo(1f, tween(durationMillis = 220, easing = FastOutSlowInEasing))
            onDismiss()
        }
    }
    val dragHandle = Modifier.pointerInput(Unit) {
        detectVerticalDragGestures(
            onDragStart = { },
            onVerticalDrag = { _, dragAmount ->
                dragScope.launch {
                    sheetOffset.snapTo((sheetOffset.value + dragAmount).coerceAtLeast(0f))
                }
            },
            onDragEnd = {
                dragScope.launch {
                    if (sheetOffset.value > 150f) close()
                    else sheetOffset.animateTo(0f, spring(stiffness = Spring.StiffnessMediumLow))
                }
            },
            onDragCancel = {
                dragScope.launch { sheetOffset.animateTo(0f, spring(stiffness = Spring.StiffnessMediumLow)) }
            },
        )
    }
    Dialog(
        onDismissRequest = { close() },
        properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false),
    ) {
        val win = (LocalView.current.parent as? DialogWindowProvider)?.window
        SideEffect {
            win?.let { w ->
                w.setGravity(Gravity.BOTTOM)
                w.setLayout(WindowManager.LayoutParams.MATCH_PARENT, WindowManager.LayoutParams.MATCH_PARENT)
                w.setDimAmount(0.0f)   // v286: no dim — the background list is
                // blurred instead (see ChatsWithStatus pickerOpen), so the
                // "WhatsAyX" header stays bright and sharp, never dimmed.
            }
        }
        Box(
            Modifier.fillMaxSize()
                .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) { close() },
            contentAlignment = Alignment.BottomCenter,
        ) {
            Surface(
                Modifier.fillMaxWidth().fillMaxHeight(0.62f)
                    .onSizeChanged { sheetHeightPx = it.height }
                    .graphicsLayer { translationY = sheetOffset.value + entryFrac.value * sheetHeightPx }
                    .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) { },
                shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp),
                color = MaterialTheme.colorScheme.surface,
            ) {
                Column(Modifier.fillMaxSize().navigationBarsPadding()) {
                    // Handle + title share one drag zone: dragging down from
                    // either moves the sheet with the finger (v286).
                    Column(Modifier.fillMaxWidth().then(dragHandle)) {
                        Box(Modifier.fillMaxWidth().padding(top = 8.dp, bottom = 2.dp), contentAlignment = Alignment.Center) {
                            Box(Modifier.size(width = 36.dp, height = 4.dp).clip(RoundedCornerShape(2.dp)).background(MaterialTheme.colorScheme.onSurface.copy(alpha = 0.4f)))
                        }
                        Row(
                            Modifier.fillMaxWidth().padding(start = 16.dp, end = 12.dp, top = 6.dp, bottom = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(Lang.t("New Story"), color = MaterialTheme.colorScheme.onSurface, fontWeight = FontWeight.Bold, fontSize = 18.sp, modifier = Modifier.weight(1f))
                            Box(
                                Modifier
                                    .size(34.dp)
                                    .clip(RoundedCornerShape(50))
                                    .background(MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.72f))
                                    .clickable { close() },
                                contentAlignment = Alignment.Center,
                            ) {
                                AyxIcon(Icons.Filled.Close, "close", tint = MaterialTheme.colorScheme.onSurface, modifier = Modifier.size(18.dp))
                            }
                        }
                    }
            // v283 (user order 2026-11-15): the camera button lives at the
            // BOTTOM of the sheet (Nagram puts its controls at the bottom —
            // shutter, gallery thumb, check FAB), never in the top bar.
            Box(Modifier.weight(1f)) {
            when {
                permDenied -> Column(Modifier.fillMaxSize().padding(24.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
                    Text(Lang.t("Photos & videos need media access"), color = MaterialTheme.colorScheme.onSurface, fontWeight = FontWeight.Bold)
                    Spacer(Modifier.height(8.dp))
                    Text(Lang.t("Allow access to pick a photo or video for your status."), color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.7f))
                    Spacer(Modifier.height(16.dp))
                    TextButton(onClick = { permLauncher.launch(perms) }) { Text(Lang.t("Allow access"), color = MaterialTheme.colorScheme.onSurface) }
                    if (onSystemPicker != null) TextButton(onClick = onSystemPicker) { Text(Lang.t("Use system gallery instead"), color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.7f)) }
                }
                items == null -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator(color = MaterialTheme.colorScheme.onSurface)
                }
                items!!.isEmpty() -> Box(Modifier.fillMaxSize().padding(24.dp), contentAlignment = Alignment.Center) {
                    Text(Lang.t("No photos or videos yet"), color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.7f))
                }
                else -> LazyVerticalGrid(
                    columns = GridCells.Fixed(3),
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = androidx.compose.foundation.layout.PaddingValues(start = 2.dp, top = 2.dp, end = 2.dp, bottom = 80.dp),
                    horizontalArrangement = Arrangement.spacedBy(2.dp),
                    verticalArrangement = Arrangement.spacedBy(2.dp),
                ) {
                    items(items!!, key = { it.uri.toString() }) { item ->
                        PickerCell(item) { onPick(item.uri, if (item.isVideo) "video" else "image") }
                    }
                }
            }
            if (onCamera != null) FilledIconButton(
                onClick = onCamera,
                modifier = Modifier.align(Alignment.BottomEnd).navigationBarsPadding().padding(16.dp).size(56.dp),
                shape = CircleShape,
                colors = IconButtonDefaults.filledIconButtonColors(containerColor = MaterialTheme.colorScheme.primary, contentColor = MaterialTheme.colorScheme.onPrimary)
            ) { AyxIcon(Icons.Filled.PhotoCamera, "camera", modifier = Modifier.size(24.dp)) }
            }
                }
            }
        }
    }
}

@Composable
private fun PickerCell(item: PickerMedia, onPick: () -> Unit) {
    val ctx = LocalContext.current
    var thumb by remember(item.uri) { mutableStateOf<ImageBitmap?>(null) }
    LaunchedEffect(item.uri) {
        thumb = withContext(Dispatchers.IO) {
            runCatching {
                if (Build.VERSION.SDK_INT >= 29) {
                    ctx.contentResolver.loadThumbnail(item.uri, Size(256, 256), null)?.asImageBitmap()
                } else {
                    val opts = BitmapFactory.Options().apply { inSampleSize = 4 }
                    ctx.contentResolver.openInputStream(item.uri)?.use { BitmapFactory.decodeStream(it, null, opts)?.asImageBitmap() }
                }
            }.getOrNull()
        }
    }
    Box(
        Modifier.aspectRatio(1f).clip(RoundedCornerShape(4.dp))
            .background(MaterialTheme.colorScheme.surfaceVariant).clickable { onPick() }
    ) {
        if (thumb != null) Image(thumb!!, null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
        if (item.isVideo) {
            Row(
                Modifier.align(Alignment.BottomStart).fillMaxWidth()
                    .background(Color.Black.copy(alpha = 0.5f))
                    .padding(horizontal = 4.dp, vertical = 2.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                AyxIcon(Icons.Filled.PlayArrow, null, tint = Color.White, modifier = Modifier.size(12.dp))
                Spacer(Modifier.width(2.dp))
                Text(fmtDur(item.durationMs), color = Color.White, fontSize = 11.sp, maxLines = 1)
            }
        }
    }
}
