package ayx.whatsapp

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
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material.icons.filled.AttachFile
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Collections
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.PhotoCamera
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Send
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.window.DialogWindowProvider
import androidx.core.content.ContextCompat
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

data class PickerMedia(
    val uri: Uri,
    val isVideo: Boolean,
    val durationMs: Long,
    val dateAdded: Long,
    val bucketId: String = "",
    val bucketName: String = "",
)

data class MediaAlbum(
    val id: String,
    val name: String,
    val count: Int,
    val coverUri: Uri,
    val isVideoOnly: Boolean = false,
)

data class MediaCatalog(
    val allItems: List<PickerMedia>,
    val albums: List<MediaAlbum>,
)

private fun fmtDur(ms: Long): String {
    val s = (ms / 1000L).coerceAtLeast(0L)
    return "${s / 60}:${(s % 60).toString().padStart(2, '0')}"
}

private suspend fun loadMediaCatalog(ctx: Context): MediaCatalog = withContext(Dispatchers.IO) {
    val out = ArrayList<PickerMedia>()
    runCatching {
        ctx.contentResolver.query(
            MediaStore.Images.Media.EXTERNAL_CONTENT_URI,
            arrayOf(
                MediaStore.MediaColumns._ID,
                MediaStore.MediaColumns.DATE_ADDED,
                MediaStore.MediaColumns.BUCKET_ID,
                MediaStore.MediaColumns.BUCKET_DISPLAY_NAME,
            ),
            null,
            null,
            "${MediaStore.MediaColumns.DATE_ADDED} DESC",
        )?.use { c ->
            val idCol = c.getColumnIndexOrThrow(MediaStore.MediaColumns._ID)
            val dateCol = c.getColumnIndexOrThrow(MediaStore.MediaColumns.DATE_ADDED)
            val bIdCol = c.getColumnIndex(MediaStore.MediaColumns.BUCKET_ID)
            val bNameCol = c.getColumnIndex(MediaStore.MediaColumns.BUCKET_DISPLAY_NAME)
            while (c.moveToNext() && out.size < 1200) {
                out += PickerMedia(
                    uri = ContentUris.withAppendedId(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, c.getLong(idCol)),
                    isVideo = false,
                    durationMs = 0L,
                    dateAdded = c.getLong(dateCol),
                    bucketId = if (bIdCol >= 0) c.getString(bIdCol).orEmpty() else "",
                    bucketName = if (bNameCol >= 0) c.getString(bNameCol).orEmpty().ifBlank { "Images" } else "Images",
                )
            }
        }
    }
    runCatching {
        ctx.contentResolver.query(
            MediaStore.Video.Media.EXTERNAL_CONTENT_URI,
            arrayOf(
                MediaStore.MediaColumns._ID,
                MediaStore.MediaColumns.DATE_ADDED,
                MediaStore.Video.Media.DURATION,
                MediaStore.MediaColumns.BUCKET_ID,
                MediaStore.MediaColumns.BUCKET_DISPLAY_NAME,
            ),
            null,
            null,
            "${MediaStore.MediaColumns.DATE_ADDED} DESC",
        )?.use { c ->
            val idCol = c.getColumnIndexOrThrow(MediaStore.MediaColumns._ID)
            val dateCol = c.getColumnIndexOrThrow(MediaStore.MediaColumns.DATE_ADDED)
            val durCol = c.getColumnIndexOrThrow(MediaStore.Video.Media.DURATION)
            val bIdCol = c.getColumnIndex(MediaStore.MediaColumns.BUCKET_ID)
            val bNameCol = c.getColumnIndex(MediaStore.MediaColumns.BUCKET_DISPLAY_NAME)
            var vCount = 0
            while (c.moveToNext() && vCount < 600) {
                vCount++
                out += PickerMedia(
                    uri = ContentUris.withAppendedId(MediaStore.Video.Media.EXTERNAL_CONTENT_URI, c.getLong(idCol)),
                    isVideo = true,
                    durationMs = c.getLong(durCol),
                    dateAdded = c.getLong(dateCol),
                    bucketId = if (bIdCol >= 0) c.getString(bIdCol).orEmpty() else "",
                    bucketName = if (bNameCol >= 0) c.getString(bNameCol).orEmpty().ifBlank { "Videos" } else "Videos",
                )
            }
        }
    }
    val sorted = out.sortedByDescending { it.dateAdded }
    val albums = ArrayList<MediaAlbum>()
    if (sorted.isNotEmpty()) {
        albums += MediaAlbum(id = "__all__", name = "All media", count = sorted.size, coverUri = sorted.first().uri)
    }
    val videos = sorted.filter { it.isVideo }
    if (videos.isNotEmpty()) {
        albums += MediaAlbum(id = "__videos__", name = "All videos", count = videos.size, coverUri = videos.first().uri, isVideoOnly = true)
    }
    val grouped = LinkedHashMap<String, MutableList<PickerMedia>>()
    for (item in sorted) {
        val key = item.bucketId.ifBlank { item.bucketName }
        if (key.isNotBlank()) grouped.getOrPut(key) { ArrayList() }.add(item)
    }
    grouped.entries
        .sortedByDescending { it.value.first().dateAdded }
        .forEach { (key, list) ->
            albums += MediaAlbum(
                id = key,
                name = list.first().bucketName.ifBlank { "Folder" },
                count = list.size,
                coverUri = list.first().uri,
            )
        }
    MediaCatalog(allItems = sorted, albums = albums)
}

@Composable
private fun MediaThumbImage(uri: Uri, modifier: Modifier = Modifier, px: Int = 256) {
    val ctx = LocalContext.current
    var thumb by remember(uri) { mutableStateOf<ImageBitmap?>(null) }
    LaunchedEffect(uri) {
        thumb = withContext(Dispatchers.IO) {
            runCatching {
                if (Build.VERSION.SDK_INT >= 29) {
                    ctx.contentResolver.loadThumbnail(uri, Size(px, px), null)?.asImageBitmap()
                } else {
                    val opts = BitmapFactory.Options().apply { inSampleSize = 4 }
                    ctx.contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, opts)?.asImageBitmap() }
                }
            }.getOrNull()
        }
    }
    if (thumb != null) {
        Image(thumb!!, null, modifier = modifier, contentScale = ContentScale.Crop)
    } else {
        Box(modifier.background(MaterialTheme.colorScheme.surfaceContainerHigh))
    }
}

@Composable
private fun MediaGridCell(
    item: PickerMedia,
    selectedIndex: Int, // 0 = unselected, 1..N = selected order
    onTap: () -> Unit,
    onToggleSelect: () -> Unit,
    singlePickMode: Boolean,
) {
    val src = remember { MutableInteractionSource() }
    val pressed by src.collectIsPressedAsState()
    val imgScale by animateFloatAsState(
        targetValue = when {
            pressed -> 0.93f
            selectedIndex > 0 -> 0.92f
            else -> 1f
        },
        animationSpec = spring(dampingRatio = 0.72f, stiffness = 500f),
        label = "cellSc",
    )
    val badgeScale by animateFloatAsState(
        targetValue = if (selectedIndex > 0) 1.04f else 1f,
        animationSpec = spring(dampingRatio = 0.58f, stiffness = 540f),
        label = "badgeSc",
    )
    val accent = MaterialTheme.colorScheme.primary

    Box(
        Modifier
            .aspectRatio(1f)
            .clip(RoundedCornerShape(if (selectedIndex > 0) 10.dp else 4.dp))
            .background(Color(0xFF1A1D22))
            .clickable(interactionSource = src, indication = null, onClick = onTap),
    ) {
        MediaThumbImage(
            uri = item.uri,
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer {
                    scaleX = imgScale
                    scaleY = imgScale
                }
                .clip(RoundedCornerShape(if (selectedIndex > 0) 10.dp else 4.dp)),
        )
        if (selectedIndex > 0) {
            Box(
                Modifier
                    .fillMaxSize()
                    .border(2.dp, accent, RoundedCornerShape(10.dp)),
            )
        }
        // Top-left video duration badge
        if (item.isVideo) {
            Box(
                Modifier
                    .align(Alignment.TopStart)
                    .padding(5.dp)
                    .clip(RoundedCornerShape(6.dp))
                    .background(Color.Black.copy(alpha = 0.62f))
                    .padding(horizontal = 6.dp, vertical = 2.dp),
            ) {
                Text(
                    fmtDur(item.durationMs),
                    color = Color.White,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                )
            }
        }
        // Top-right selection ring (spring bounce on select)
        Box(
            Modifier
                .align(Alignment.TopEnd)
                .padding(5.dp)
                .size(26.dp)
                .graphicsLayer {
                    scaleX = badgeScale
                    scaleY = badgeScale
                }
                .clip(CircleShape)
                .background(if (selectedIndex > 0) accent else Color.Black.copy(alpha = 0.28f))
                .border(1.8.dp, if (selectedIndex > 0) accent else Color.White.copy(alpha = 0.92f), CircleShape)
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = if (singlePickMode) onTap else onToggleSelect,
                ),
            contentAlignment = Alignment.Center,
        ) {
            if (selectedIndex > 0) {
                if (singlePickMode) {
                    AyxIcon(Icons.Filled.Check, null, tint = Color.White, modifier = Modifier.size(15.dp))
                } else {
                    Text(
                        selectedIndex.toString(),
                        color = MaterialTheme.colorScheme.onPrimary,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                    )
                }
            }
        }
    }
}

/**
 * Full-screen gallery picker with frosted translucent album dropdown ("All media v"),
 * 3-column tight grid, top-left video duration badges, top-right circular selection rings,
 * and smooth spring animations. Used for Status upload AND expanded Chat media picking.
 */
@Composable
fun AyxStatusPickerSheet(
    onPick: (Uri, String) -> Unit,
    onDismiss: () -> Unit,
    onSystemPicker: (() -> Unit)? = null,
    onCamera: (() -> Unit)? = null,
) {
    AyxMediaGalleryDialog(
        multiSelect = false,
        onPickSingle = { uri, type -> onPick(uri, type) },
        onPickMultiple = { uris ->
            uris.firstOrNull()?.let { u ->
                onPick(u, "image")
            }
        },
        onDismiss = onDismiss,
        onSystemPicker = onSystemPicker,
        onCamera = onCamera,
    )
}

@Composable
fun AyxMediaGalleryDialog(
    multiSelect: Boolean,
    onPickSingle: ((Uri, String) -> Unit)? = null,
    onPickMultiple: ((List<Uri>) -> Unit)? = null,
    onDismiss: () -> Unit,
    onSystemPicker: (() -> Unit)? = null,
    onCamera: (() -> Unit)? = null,
) {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    var catalog by remember { mutableStateOf<MediaCatalog?>(null) }
    var activeAlbumId by remember { mutableStateOf("__all__") }
    var albumMenuOpen by remember { mutableStateOf(false) }
    var searchOpen by remember { mutableStateOf(false) }
    var searchQuery by remember { mutableStateOf("") }
    var overflowOpen by remember { mutableStateOf(false) }
    var permDenied by remember { mutableStateOf(false) }
    var loadTick by remember { mutableIntStateOf(0) }
    val selected = remember { mutableStateListOf<Uri>() }

    val entryAnim = remember { Animatable(0f) }
    LaunchedEffect(Unit) {
        entryAnim.animateTo(1f, tween(260, easing = FastOutSlowInEasing))
    }
    fun closeAnimated() {
        scope.launch {
            entryAnim.animateTo(0f, tween(190, easing = FastOutSlowInEasing))
            onDismiss()
        }
    }

    val perms = if (Build.VERSION.SDK_INT >= 33) {
        arrayOf(Manifest.permission.READ_MEDIA_IMAGES, Manifest.permission.READ_MEDIA_VIDEO)
    } else {
        arrayOf(Manifest.permission.READ_EXTERNAL_STORAGE)
    }
    val permLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { res ->
        if (res.values.any { it }) {
            permDenied = false
            loadTick++
        } else {
            permDenied = true
        }
    }
    LaunchedEffect(loadTick) {
        val granted = perms.any { ContextCompat.checkSelfPermission(ctx, it) == PackageManager.PERMISSION_GRANTED }
        if (granted) {
            catalog = loadMediaCatalog(ctx)
        } else if (loadTick == 0) {
            permLauncher.launch(perms)
        } else {
            permDenied = true
        }
    }

    val activeAlbum = catalog?.albums?.firstOrNull { it.id == activeAlbumId } ?: catalog?.albums?.firstOrNull()
    val visibleItems = remember(catalog, activeAlbumId) {
        val all = catalog?.allItems.orEmpty()
        when (activeAlbumId) {
            "__all__" -> all
            "__videos__" -> all.filter { it.isVideo }
            else -> all.filter { (it.bucketId.ifBlank { it.bucketName }) == activeAlbumId }
        }
    }
    val filteredAlbums = remember(catalog, searchQuery) {
        val q = searchQuery.trim().lowercase()
        catalog?.albums.orEmpty().filter { q.isEmpty() || it.name.lowercase().contains(q) }
    }
    val dropArrowRot by animateFloatAsState(if (albumMenuOpen) 180f else 0f, tween(200), label = "arrowRot")

    Dialog(
        onDismissRequest = { if (albumMenuOpen) albumMenuOpen = false else closeAnimated() },
        properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false),
    ) {
        val win = (LocalView.current.parent as? DialogWindowProvider)?.window
        SideEffect {
            win?.let { w ->
                w.setGravity(Gravity.FILL)
                w.setLayout(WindowManager.LayoutParams.MATCH_PARENT, WindowManager.LayoutParams.MATCH_PARENT)
                w.setDimAmount(0f)
            }
        }
        Box(
            Modifier
                .fillMaxSize()
                .graphicsLayer {
                    val p = entryAnim.value
                    alpha = p
                    translationY = (1f - p) * 64f
                }
                .background(Color(0xFF0E1014))
                .statusBarsPadding()
                .navigationBarsPadding(),
        ) {
            Column(Modifier.fillMaxSize()) {
                // Header bar: <-  All media v    Search  Menu
                Row(
                    Modifier
                        .fillMaxWidth()
                        .height(58.dp)
                        .padding(horizontal = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    IconButton(onClick = { if (albumMenuOpen) albumMenuOpen = false else closeAnimated() }) {
                        AyxIcon(Icons.Filled.ArrowBack, "back", tint = Color.White)
                    }
                    Row(
                        Modifier
                            .clip(RoundedCornerShape(16.dp))
                            .clickable { if (catalog != null) albumMenuOpen = !albumMenuOpen }
                            .padding(horizontal = 8.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            activeAlbum?.name ?: Lang.t("All media"),
                            color = Color.White,
                            fontSize = 19.sp,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Spacer(Modifier.width(2.dp))
                        AyxIcon(
                            Icons.Filled.ArrowDropDown,
                            null,
                            tint = Color.White.copy(alpha = 0.85f),
                            modifier = Modifier.size(22.dp).graphicsLayer { rotationZ = dropArrowRot },
                        )
                    }
                    Spacer(Modifier.weight(1f))
                    IconButton(onClick = {
                        searchOpen = !searchOpen
                        if (!searchOpen) searchQuery = ""
                        if (searchOpen) albumMenuOpen = true
                    }) {
                        AyxIcon(Icons.Filled.Search, "search", tint = Color.White)
                    }
                    Box {
                        IconButton(onClick = { overflowOpen = true }) {
                            AyxIcon(Icons.Filled.MoreVert, "more", tint = Color.White)
                        }
                        DropdownMenu(
                            expanded = overflowOpen,
                            onDismissRequest = { overflowOpen = false },
                            shape = RoundedCornerShape(18.dp),
                            containerColor = Color(0xFF1F2229),
                        ) {
                            if (onCamera != null) {
                                DropdownMenuItem(
                                    text = { Text(Lang.t("Camera"), color = Color.White) },
                                    leadingIcon = { AyxIcon(Icons.Filled.PhotoCamera, null, tint = Color.White) },
                                    onClick = { overflowOpen = false; onCamera() },
                                )
                            }
                            if (onSystemPicker != null) {
                                DropdownMenuItem(
                                    text = { Text(Lang.t("System gallery"), color = Color.White) },
                                    leadingIcon = { AyxIcon(Icons.Filled.Collections, null, tint = Color.White) },
                                    onClick = { overflowOpen = false; onSystemPicker() },
                                )
                            }
                        }
                    }
                }

                // Grid area
                Box(Modifier.weight(1f).fillMaxWidth()) {
                    when {
                        permDenied -> Column(
                            Modifier.fillMaxSize().padding(28.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.Center,
                        ) {
                            Text(Lang.t("Photos & videos need media access"), color = Color.White, fontWeight = FontWeight.Bold)
                            Spacer(Modifier.height(10.dp))
                            TextButton(onClick = { permLauncher.launch(perms) }) {
                                Text(Lang.t("Allow access"), color = MaterialTheme.colorScheme.primary)
                            }
                            if (onSystemPicker != null) {
                                TextButton(onClick = onSystemPicker) {
                                    Text(Lang.t("Use system gallery instead"), color = Color.White.copy(alpha = 0.72f))
                                }
                            }
                        }
                        catalog == null -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                            CircularProgressIndicator(color = Color.White)
                        }
                        visibleItems.isEmpty() -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                            Text(Lang.t("No photos or videos yet"), color = Color.White.copy(alpha = 0.65f))
                        }
                        else -> LazyVerticalGrid(
                            columns = GridCells.Fixed(3),
                            modifier = Modifier.fillMaxSize(),
                            contentPadding = PaddingValues(start = 2.dp, end = 2.dp, top = 2.dp, bottom = 92.dp),
                            horizontalArrangement = Arrangement.spacedBy(2.dp),
                            verticalArrangement = Arrangement.spacedBy(2.dp),
                        ) {
                            items(visibleItems, key = { it.uri.toString() }) { item ->
                                val selIdx = if (multiSelect) selected.indexOf(item.uri) + 1 else 0
                                MediaGridCell(
                                    item = item,
                                    selectedIndex = selIdx,
                                    singlePickMode = !multiSelect,
                                    onTap = {
                                        if (multiSelect) {
                                            if (selected.contains(item.uri)) selected.remove(item.uri)
                                            else if (selected.size < 50) selected.add(item.uri)
                                        } else {
                                            onPickSingle?.invoke(item.uri, if (item.isVideo) "video" else "image")
                                        }
                                    },
                                    onToggleSelect = {
                                        if (selected.contains(item.uri)) selected.remove(item.uri)
                                        else if (selected.size < 50) selected.add(item.uri)
                                    },
                                )
                            }
                        }
                    }

                    // Bottom-right Camera FAB (single pick) or Send(N) Pill (multi-select)
                    if (!multiSelect && onCamera != null) {
                        FilledIconButton(
                            onClick = onCamera,
                            modifier = Modifier.align(Alignment.BottomEnd).padding(18.dp).size(56.dp),
                            shape = CircleShape,
                            colors = IconButtonDefaults.filledIconButtonColors(
                                containerColor = MaterialTheme.colorScheme.primary,
                                contentColor = MaterialTheme.colorScheme.onPrimary,
                            ),
                        ) {
                            AyxIcon(Icons.Filled.PhotoCamera, "camera", modifier = Modifier.size(24.dp))
                        }
                    }

                    androidx.compose.animation.AnimatedVisibility(
                        visible = multiSelect && selected.isNotEmpty(),
                        enter = slideInVertically(spring(0.72f, 440f)) { it } + fadeIn(tween(180)),
                        exit = slideOutVertically(tween(160)) { it } + fadeOut(tween(140)),
                        modifier = Modifier.align(Alignment.BottomEnd).padding(18.dp),
                    ) {
                        Surface(
                            onClick = {
                                val batch = selected.toList()
                                onPickMultiple?.invoke(batch)
                                closeAnimated()
                            },
                            shape = CircleShape,
                            color = MaterialTheme.colorScheme.primary,
                            shadowElevation = 10.dp,
                        ) {
                            Row(
                                Modifier.padding(horizontal = 20.dp, vertical = 14.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                Text(
                                    "${Lang.t("Send")} (${selected.size})",
                                    color = MaterialTheme.colorScheme.onPrimary,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 15.sp,
                                )
                                AyxIcon(Icons.Filled.Send, "send", tint = MaterialTheme.colorScheme.onPrimary, modifier = Modifier.size(18.dp))
                            }
                        }
                    }
                }
            }

            // Frosted Glass Album Dropdown Overlay (anchored neatly under "All media v")
            androidx.compose.animation.AnimatedVisibility(
                visible = albumMenuOpen,
                enter = fadeIn(tween(170)) + scaleIn(
                    animationSpec = spring(dampingRatio = 0.78f, stiffness = 460f),
                    initialScale = 0.90f,
                    transformOrigin = TransformOrigin(0.22f, 0f),
                ),
                exit = fadeOut(tween(140)) + scaleOut(
                    animationSpec = tween(140),
                    targetScale = 0.92f,
                    transformOrigin = TransformOrigin(0.22f, 0f),
                ),
                modifier = Modifier.fillMaxSize(),
            ) {
                Box(
                    Modifier
                        .fillMaxSize()
                        .background(Color.Black.copy(alpha = 0.34f))
                        .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) { albumMenuOpen = false },
                ) {
                    Surface(
                        shape = RoundedCornerShape(24.dp),
                        color = Color(0xEC1B1D23),
                        border = BorderStroke(1.dp, Color.White.copy(alpha = 0.12f)),
                        shadowElevation = 22.dp,
                        modifier = Modifier
                            .padding(start = 52.dp, end = 72.dp, top = 54.dp, bottom = 28.dp)
                            .fillMaxWidth()
                            .heightIn(max = 620.dp)
                            .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) {},
                    ) {
                        Column(Modifier.fillMaxWidth()) {
                            if (searchOpen) {
                                OutlinedTextField(
                                    value = searchQuery,
                                    onValueChange = { searchQuery = it },
                                    placeholder = { Text("Search albums…", color = Color.White.copy(alpha = 0.5f)) },
                                    singleLine = true,
                                    shape = RoundedCornerShape(16.dp),
                                    modifier = Modifier.fillMaxWidth().padding(10.dp),
                                )
                            }
                            LazyColumn(
                                contentPadding = PaddingValues(vertical = 8.dp),
                            ) {
                                items(filteredAlbums, key = { it.id }) { album ->
                                    val isSel = album.id == activeAlbumId
                                    Row(
                                        Modifier
                                            .fillMaxWidth()
                                            .clickable {
                                                activeAlbumId = album.id
                                                albumMenuOpen = false
                                            }
                                            .padding(horizontal = 14.dp, vertical = 8.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                                    ) {
                                        MediaThumbImage(
                                            uri = album.coverUri,
                                            px = 140,
                                            modifier = Modifier.size(44.dp).clip(RoundedCornerShape(10.dp)),
                                        )
                                        Text(
                                            album.name,
                                            color = Color.White,
                                            fontSize = 16.sp,
                                            fontWeight = if (isSel) FontWeight.Bold else FontWeight.Medium,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                            modifier = Modifier.weight(1f),
                                        )
                                        if (isSel) {
                                            AyxIcon(Icons.Filled.Check, null, tint = Color.White, modifier = Modifier.size(20.dp))
                                        } else {
                                            Text(
                                                album.count.toString(),
                                                color = Color.White.copy(alpha = 0.60f),
                                                fontSize = 14.sp,
                                                fontWeight = FontWeight.Medium,
                                            )
                                        }
                                    }
                                    if (album.id == "__videos__") {
                                        Box(
                                            Modifier
                                                .fillMaxWidth()
                                                .padding(vertical = 4.dp)
                                                .height(0.8.dp)
                                                .background(Color.White.copy(alpha = 0.10f)),
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

/**
 * Smooth dark rounded Chat Attachment Sheet matching the floating-pill dock layout:
 * - Shows recent 3-column media grid with top-left duration badges & multi-select circular rings
 * - Floating dark pill dock bar at bottom (Camera, Files, Gallery [expand full album picker], Scheduled)
 * - Selecting 1+ items morphs the dock cleanly into Send (N)
 * - Drag up to expand to full album gallery; drag down to dismiss
 */
@Composable
fun AyxChatAttachSheet(
    onDismiss: () -> Unit,
    onCamera: () -> Unit,
    onAttachFiles: () -> Unit,
    onOpenScheduled: () -> Unit,
    onPickMediaBatch: (List<Uri>) -> Unit,
    onFallbackSystemGallery: () -> Unit,
) {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    var catalog by remember { mutableStateOf<MediaCatalog?>(null) }
    var permDenied by remember { mutableStateOf(false) }
    var fullGalleryOpen by remember { mutableStateOf(false) }
    var loadTick by remember { mutableIntStateOf(0) }
    val selected = remember { mutableStateListOf<Uri>() }

    val perms = if (Build.VERSION.SDK_INT >= 33) {
        arrayOf(Manifest.permission.READ_MEDIA_IMAGES, Manifest.permission.READ_MEDIA_VIDEO)
    } else {
        arrayOf(Manifest.permission.READ_EXTERNAL_STORAGE)
    }
    val permLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { res ->
        if (res.values.any { it }) {
            permDenied = false
            loadTick++
        } else {
            permDenied = true
        }
    }
    LaunchedEffect(loadTick) {
        val granted = perms.any { ContextCompat.checkSelfPermission(ctx, it) == PackageManager.PERMISSION_GRANTED }
        if (granted) {
            catalog = loadMediaCatalog(ctx)
        } else if (loadTick == 0) {
            permLauncher.launch(perms)
        } else {
            permDenied = true
        }
    }

    val sheetOffset = remember { Animatable(0f) }
    val entryFrac = remember { Animatable(1f) }
    var sheetHeightPx by remember { mutableIntStateOf(0) }
    LaunchedEffect(Unit) {
        entryFrac.animateTo(0f, tween(270, easing = FastOutSlowInEasing))
    }
    fun closeAnimated() {
        scope.launch {
            entryFrac.animateTo(1f, tween(200, easing = FastOutSlowInEasing))
            onDismiss()
        }
    }

    if (fullGalleryOpen) {
        AyxMediaGalleryDialog(
            multiSelect = true,
            onPickMultiple = { uris ->
                fullGalleryOpen = false
                onPickMediaBatch(uris)
                onDismiss()
            },
            onDismiss = { fullGalleryOpen = false },
            onSystemPicker = {
                fullGalleryOpen = false
                onFallbackSystemGallery()
                onDismiss()
            },
            onCamera = {
                fullGalleryOpen = false
                onCamera()
                onDismiss()
            },
        )
        return
    }

    Dialog(
        onDismissRequest = { closeAnimated() },
        properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false),
    ) {
        val win = (LocalView.current.parent as? DialogWindowProvider)?.window
        SideEffect {
            win?.let { w ->
                w.setGravity(Gravity.BOTTOM)
                w.setLayout(WindowManager.LayoutParams.MATCH_PARENT, WindowManager.LayoutParams.MATCH_PARENT)
                w.setDimAmount(0.28f)
            }
        }
        Box(
            Modifier
                .fillMaxSize()
                .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) { closeAnimated() },
            contentAlignment = Alignment.BottomCenter,
        ) {
            Surface(
                shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
                color = Color(0xFF14161B),
                border = BorderStroke(1.dp, Color.White.copy(alpha = 0.08f)),
                modifier = Modifier
                    .fillMaxWidth()
                    .fillMaxHeight(0.60f)
                    .onSizeChanged { sheetHeightPx = it.height }
                    .graphicsLayer { translationY = sheetOffset.value + entryFrac.value * sheetHeightPx }
                    .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) {},
            ) {
                Box(Modifier.fillMaxSize().navigationBarsPadding()) {
                    Column(Modifier.fillMaxSize()) {
                        // Drag handle (drag up = full album gallery, drag down = dismiss)
                        Box(
                            Modifier
                                .fillMaxWidth()
                                .pointerInput(Unit) {
                                    detectVerticalDragGestures(
                                        onVerticalDrag = { _, drag ->
                                            scope.launch {
                                                sheetOffset.snapTo((sheetOffset.value + drag).coerceIn(-160f, 520f))
                                            }
                                        },
                                        onDragEnd = {
                                            scope.launch {
                                                when {
                                                    sheetOffset.value < -90f -> {
                                                        sheetOffset.snapTo(0f)
                                                        fullGalleryOpen = true
                                                    }
                                                    sheetOffset.value > 150f -> closeAnimated()
                                                    else -> sheetOffset.animateTo(0f, spring(stiffness = Spring.StiffnessMediumLow))
                                                }
                                            }
                                        },
                                        onDragCancel = {
                                            scope.launch { sheetOffset.animateTo(0f, spring(stiffness = Spring.StiffnessMediumLow)) }
                                        },
                                    )
                                }
                                .padding(top = 10.dp, bottom = 8.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            Box(
                                Modifier
                                    .size(width = 38.dp, height = 4.dp)
                                    .clip(RoundedCornerShape(2.dp))
                                    .background(Color.White.copy(alpha = 0.35f)),
                            )
                        }

                        // 3-column media grid
                        Box(Modifier.weight(1f).fillMaxWidth()) {
                            when {
                                permDenied -> Column(
                                    Modifier.fillMaxSize().padding(24.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.Center,
                                ) {
                                    Text(Lang.t("Photos & videos need media access"), color = Color.White, fontWeight = FontWeight.SemiBold)
                                    Spacer(Modifier.height(8.dp))
                                    TextButton(onClick = { permLauncher.launch(perms) }) {
                                        Text(Lang.t("Allow access"), color = MaterialTheme.colorScheme.primary)
                                    }
                                    TextButton(onClick = { closeAnimated(); onFallbackSystemGallery() }) {
                                        Text(Lang.t("Use system gallery instead"), color = Color.White.copy(alpha = 0.7f))
                                    }
                                }
                                catalog == null -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                                    CircularProgressIndicator(color = Color.White)
                                }
                                catalog!!.allItems.isEmpty() -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                                    Text(Lang.t("No photos or videos yet"), color = Color.White.copy(alpha = 0.6f))
                                }
                                else -> LazyVerticalGrid(
                                    columns = GridCells.Fixed(3),
                                    modifier = Modifier.fillMaxSize(),
                                    contentPadding = PaddingValues(start = 6.dp, end = 6.dp, top = 2.dp, bottom = 84.dp),
                                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                                    verticalArrangement = Arrangement.spacedBy(4.dp),
                                ) {
                                    items(catalog!!.allItems.take(90), key = { it.uri.toString() }) { item ->
                                        val idx = selected.indexOf(item.uri) + 1
                                        MediaGridCell(
                                            item = item,
                                            selectedIndex = idx,
                                            singlePickMode = false,
                                            onTap = {
                                                if (selected.contains(item.uri)) selected.remove(item.uri)
                                                else if (selected.size < 50) selected.add(item.uri)
                                            },
                                            onToggleSelect = {
                                                if (selected.contains(item.uri)) selected.remove(item.uri)
                                                else if (selected.size < 50) selected.add(item.uri)
                                            },
                                        )
                                    }
                                }
                            }
                        }
                    }

                    // Floating bottom dark pill dock (morphs into Send(N) when items selected!)
                    AnimatedContent(
                        targetState = selected.isNotEmpty(),
                        transitionSpec = {
                            (fadeIn(tween(180)) + scaleIn(spring(0.75f, 440f), initialScale = 0.90f)) togetherWith
                                (fadeOut(tween(120)) + scaleOut(tween(120), targetScale = 0.92f))
                        },
                        label = "attachDock",
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .padding(horizontal = 20.dp, vertical = 14.dp),
                    ) { hasSel ->
                        if (hasSel) {
                            Surface(
                                shape = CircleShape,
                                color = Color(0xEC1B1D24),
                                border = BorderStroke(1.dp, Color.White.copy(alpha = 0.14f)),
                                shadowElevation = 16.dp,
                            ) {
                                Row(
                                    Modifier.padding(horizontal = 8.dp, vertical = 7.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    IconButton(onClick = { selected.clear() }, modifier = Modifier.size(40.dp)) {
                                        AyxIcon(Icons.Filled.Close, "clear", tint = Color.White, modifier = Modifier.size(20.dp))
                                    }
                                    Surface(
                                        onClick = {
                                            val batch = selected.toList()
                                            onPickMediaBatch(batch)
                                            onDismiss()
                                        },
                                        shape = CircleShape,
                                        color = MaterialTheme.colorScheme.primary,
                                    ) {
                                        Row(
                                            Modifier.padding(horizontal = 20.dp, vertical = 10.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                                        ) {
                                            Text(
                                                "${Lang.t("Send")} (${selected.size})",
                                                color = MaterialTheme.colorScheme.onPrimary,
                                                fontWeight = FontWeight.Bold,
                                            )
                                            AyxIcon(Icons.Filled.Send, "send", tint = MaterialTheme.colorScheme.onPrimary, modifier = Modifier.size(18.dp))
                                        }
                                    }
                                }
                            }
                        } else {
                            Surface(
                                shape = CircleShape,
                                color = Color(0xEC1B1D24),
                                border = BorderStroke(1.dp, Color.White.copy(alpha = 0.14f)),
                                shadowElevation = 16.dp,
                            ) {
                                Row(
                                    Modifier.padding(horizontal = 10.dp, vertical = 7.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                                ) {
                                    IconButton(onClick = { closeAnimated(); onCamera() }, modifier = Modifier.size(42.dp)) {
                                        AyxIcon(Icons.Filled.PhotoCamera, "camera", tint = Color.White.copy(alpha = 0.85f), modifier = Modifier.size(21.dp))
                                    }
                                    IconButton(onClick = { closeAnimated(); onAttachFiles() }, modifier = Modifier.size(42.dp)) {
                                        AyxIcon(Icons.Filled.AttachFile, "files", tint = Color.White.copy(alpha = 0.85f), modifier = Modifier.size(21.dp))
                                    }
                                    Surface(
                                        onClick = { fullGalleryOpen = true },
                                        shape = CircleShape,
                                        color = Color.White.copy(alpha = 0.14f),
                                    ) {
                                        Row(
                                            Modifier.padding(horizontal = 16.dp, vertical = 9.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                                        ) {
                                            AyxIcon(Icons.Filled.Collections, "gallery", tint = Color.White, modifier = Modifier.size(19.dp))
                                            Text(Lang.t("Gallery"), color = Color.White, fontWeight = FontWeight.SemiBold, fontSize = 14.sp)
                                        }
                                    }
                                    IconButton(onClick = { closeAnimated(); onOpenScheduled() }, modifier = Modifier.size(42.dp)) {
                                        AyxIcon(Icons.Filled.Schedule, "schedule", tint = Color.White.copy(alpha = 0.85f), modifier = Modifier.size(21.dp))
                                    }
                                    IconButton(onClick = { fullGalleryOpen = true }, modifier = Modifier.size(42.dp)) {
                                        AyxIcon(Icons.Filled.ExpandLess, "expand", tint = Color.White.copy(alpha = 0.85f), modifier = Modifier.size(22.dp))
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
